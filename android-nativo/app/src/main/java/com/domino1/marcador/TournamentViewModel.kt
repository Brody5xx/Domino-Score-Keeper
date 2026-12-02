package com.domino1.marcador

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.util.UUID

const val MIN_TEAMS = 2
const val MAX_TEAMS = 100

private fun normName(s: String) = s.trim().lowercase()

// Dos equipos son "aliados" si comparten el mismo nombre (no vacio). Nunca se enfrentan entre si.
private fun sameTeamName(a: TournamentTeam, b: TournamentTeam): Boolean {
    val na = normName(a.name)
    val nb = normName(b.name)
    return na.isNotEmpty() && na == nb
}

private fun pairKey(a: String, b: String) = listOf(a, b).sorted().joinToString("|")

private typealias Pair2 = Pair<TournamentTeam, TournamentTeam?>

private fun findPairing(teams: List<TournamentTeam>, isValid: (TournamentTeam, TournamentTeam) -> Boolean): List<Pair2>? {
    if (teams.isEmpty()) return emptyList()
    if (teams.size == 1) return listOf(teams[0] to null)
    val first = teams[0]
    val rest = teams.drop(1)
    for (candidate in rest.shuffled()) {
        if (!isValid(first, candidate)) continue
        val remaining = rest.filter { it.id != candidate.id }
        val sub = findPairing(remaining, isValid)
        if (sub != null) return listOf(first to candidate as TournamentTeam?) + sub
    }
    return null
}

private fun newId(p: String) = p + System.currentTimeMillis() + UUID.randomUUID().toString().take(6)

private fun generateMatches(pool: List<TournamentTeam>, round: Int, avoid: Set<String>): List<TournamentMatch> {
    val shuffled = pool.shuffled()
    val pairing = findPairing(shuffled) { a, b -> !sameTeamName(a, b) && pairKey(a.id, b.id) !in avoid }
        ?: findPairing(shuffled) { a, b -> !sameTeamName(a, b) }
        ?: findPairing(shuffled) { _, _ -> true }
        ?: emptyList()
    return pairing.map { (a, b) ->
        TournamentMatch(newId("m"), round, a.id, b?.id, if (b == null) a.id else null, null)
    }
}

fun allyPairingFeasible(teams: List<TournamentTeam>): Boolean {
    val n = teams.size
    if (n < MIN_TEAMS) return false
    val counts = HashMap<String, Int>()
    for (t in teams) {
        val k = normName(t.name)
        if (k.isEmpty()) continue
        counts[k] = (counts[k] ?: 0) + 1
    }
    val max = counts.values.maxOrNull() ?: 0
    return max <= (n + 1) / 2
}

private fun makeTeam(index: Int, lives: Int) = TournamentTeam(
    id = newId("t"), name = "Equipo ${index + 1}",
    p1 = "Jugador ${index * 2 + 1}", p2 = "Jugador ${index * 2 + 2}",
    color = PLAYER_COLORS[index % PLAYER_COLORS.size], lives = lives,
)

private fun defaultTournament(): TournamentState {
    val lives = 3
    return TournamentState(lives = lives, teams = listOf(makeTeam(0, lives), makeTeam(1, lives)))
}

class TournamentViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("domino_torneo", android.content.Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<TournamentState> = _state

    private fun load(): TournamentState {
        prefs.getString("state", null)?.let {
            try {
                return parseTournament(JSONObject(it))
            } catch (_: Exception) {
            }
        }
        migrateFromOldApp()?.let { return it }
        return defaultTournament()
    }

    private fun migrateFromOldApp(): TournamentState? {
        return try {
            val f = getApplication<Application>().getDatabasePath("RKStorage")
            if (!f.exists()) return null
            val db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
            try {
                db.rawQuery("SELECT value FROM catalystLocalStorage WHERE key = ?", arrayOf("domino_tournament_v1"), null)
                    .use { c -> if (c.moveToFirst()) parseTournament(JSONObject(c.getString(0))) else null }
            } finally {
                db.close()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun update(f: (TournamentState) -> TournamentState) {
        val next = f(_state.value)
        if (next !== _state.value) {
            _state.value = next
            prefs.edit().putString("state", next.toJson().toString()).apply()
        }
    }

    fun setActive(a: Boolean) = update { it.copy(active = a) }

    fun setLives(n: Int) = update { s -> if (s.started) s else s.copy(lives = n.coerceIn(1, 10)) }

    fun setMatchTarget(n: Int) = update { s -> s.copy(target = n.coerceAtLeast(1)) }

    fun setTeamName(id: String, name: String) = update { s -> s.copy(teams = s.teams.map { if (it.id == id) it.copy(name = name) else it }) }

    fun setTeamPlayer(id: String, which: Int, name: String) = update { s ->
        s.copy(teams = s.teams.map { if (it.id == id) (if (which == 1) it.copy(p1 = name) else it.copy(p2 = name)) else it })
    }

    fun setTeamColor(id: String, color: String) = update { s -> s.copy(teams = s.teams.map { if (it.id == id) it.copy(color = color) else it }) }

    fun addTeamGroup(name: String, color: String, pairs: Int) = update { s ->
        val room = MAX_TEAMS - s.teams.size
        val n = pairs.coerceIn(0, maxOf(0, room))
        if (n <= 0) return@update s
        val base = s.teams.size
        val trimmed = name.trim()
        val added = (0 until n).map { i ->
            makeTeam(base + i, s.lives).copy(name = trimmed.ifEmpty { "Equipo ${base + i + 1}" }, color = color, p1 = "", p2 = "")
        }
        s.copy(teams = s.teams + added)
    }

    fun removeTeam(id: String) = update { s -> if (s.started) s else s.copy(teams = s.teams.filter { it.id != id }) }

    fun clearTeams() = update { s -> if (s.started) s else s.copy(teams = emptyList()) }

    fun startTournament() = update { s ->
        if (s.teams.size < MIN_TEAMS || !allyPairingFeasible(s.teams)) return@update s
        val teams = s.teams.map { it.copy(lives = s.lives, eliminated = false) }
        s.copy(teams = teams, started = true, round = 1, matches = generateMatches(teams, 1, emptySet()), championId = null)
    }

    private fun anyResolved(s: TournamentState) =
        s.matches.any { it.round == s.round && it.bId != null && it.winnerId != null }

    fun regenerateRound() = update { s ->
        if (!s.started || s.championId != null || anyResolved(s)) return@update s
        val survivors = s.teams.filter { !it.eliminated }
        val others = s.matches.filter { it.round != s.round }
        s.copy(matches = others + generateMatches(survivors, s.round, emptySet()))
    }

    fun swapTeamSlots(idA: String, idB: String) = update { s ->
        if (!s.started || idA == idB || anyResolved(s)) return@update s
        fun sw(id: String) = if (id == idA) idB else if (id == idB) idA else id
        s.copy(matches = s.matches.map { m ->
            if (m.round != s.round) m else {
                val a = sw(m.aId)
                val b = m.bId?.let { sw(it) }
                m.copy(aId = a, bId = b, winnerId = if (b == null) a else null)
            }
        })
    }

    fun setMatchMethod(matchId: String, method: String?) = update { s ->
        s.copy(matches = s.matches.map { if (it.id == matchId) it.copy(method = method) else it })
    }

    private fun applyResolution(s: TournamentState, matchId: String, winnerId: String, method: String?): TournamentState {
        val m = s.matches.find { it.id == matchId }
        if (m == null || m.winnerId != null || m.bId == null) return s
        val loserId = if (winnerId == m.aId) m.bId else m.aId
        val teams = s.teams.map { t ->
            if (t.id == loserId) {
                val lives = maxOf(0, t.lives - 1)
                t.copy(lives = lives, eliminated = lives <= 0)
            } else t
        }
        val matches = s.matches.map { if (it.id == matchId) it.copy(winnerId = winnerId, method = method ?: it.method) else it }
        val survivors = teams.filter { !it.eliminated }
        val champion = if (survivors.size == 1) survivors[0].id else s.championId
        return s.copy(teams = teams, matches = matches, championId = champion)
    }

    fun resolveMatch(matchId: String, winnerId: String) = update { s -> applyResolution(s, matchId, winnerId, "tap") }

    fun addMatchPoints(matchId: String, side: String, points: Int) = update { s ->
        val m = s.matches.find { it.id == matchId }
        if (m == null || m.winnerId != null) return@update s
        val a = if (side == "a") maxOf(0, m.scoreA + points) else m.scoreA
        val b = if (side == "b") maxOf(0, m.scoreB + points) else m.scoreB
        var next = s.copy(matches = s.matches.map { if (it.id == matchId) it.copy(scoreA = a, scoreB = b, method = "points") else it })
        if (a >= s.target) next = applyResolution(next, matchId, m.aId, "points")
        else if (b >= s.target) next = applyResolution(next, matchId, m.bId!!, "points")
        next
    }

    fun undoMatch(matchId: String) = update { s ->
        val m = s.matches.find { it.id == matchId }
        if (m == null || m.winnerId == null || m.bId == null) return@update s
        val loserId = if (m.winnerId == m.aId) m.bId else m.aId
        val teams = s.teams.map { t ->
            if (t.id == loserId) t.copy(lives = minOf(s.lives, t.lives + 1), eliminated = false) else t
        }
        val matches = s.matches.map { if (it.id == matchId) it.copy(winnerId = null, scoreA = 0, scoreB = 0, method = null) else it }
        val survivors = teams.filter { !it.eliminated }
        s.copy(teams = teams, matches = matches, championId = if (survivors.size == 1) survivors[0].id else null)
    }

    fun nextRound() = update { s ->
        if (!s.started || s.championId != null) return@update s
        val current = s.matches.filter { it.round == s.round }
        val complete = current.isNotEmpty() && current.all { it.winnerId != null }
        if (!complete) return@update s
        val survivors = s.teams.filter { !it.eliminated }
        if (survivors.size <= 1) return@update s.copy(championId = survivors.firstOrNull()?.id)
        val round = s.round + 1
        val prevPairs = current.filter { it.bId != null }.map { pairKey(it.aId, it.bId!!) }.toSet()
        s.copy(round = round, matches = s.matches + generateMatches(survivors, round, prevPairs))
    }

    fun resetTournament() = update { s ->
        s.copy(started = false, round = 0, matches = emptyList(), championId = null,
            teams = s.teams.map { it.copy(lives = s.lives, eliminated = false) })
    }
}
