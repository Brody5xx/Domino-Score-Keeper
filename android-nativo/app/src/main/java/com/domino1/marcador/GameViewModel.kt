package com.domino1.marcador

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

private class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("domino", Context.MODE_PRIVATE)
    private val defaultLang: String =
        if (Locale.getDefault().language == "en") "en" else "es"

    fun load(): GameState {
        val saved = prefs.getString("state", null)
        if (saved != null) {
            try {
                return parseState(JSONObject(saved), defaultLang)
            } catch (_: Exception) {
            }
        }
        val migrated = migrateFromOldApp()
        if (migrated != null) {
            save(migrated)
            return migrated
        }
        return GameState.default(defaultLang)
    }

    fun save(s: GameState) {
        prefs.edit().putString("state", s.toJson().toString()).apply()
    }

    // Si antes estaba instalada la app hecha con Expo, trae las partidas guardadas.
    private fun migrateFromOldApp(): GameState? {
        return try {
            val f = ctx.getDatabasePath("RKStorage")
            if (!f.exists()) return null
            val db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
            try {
                db.rawQuery(
                    "SELECT value FROM catalystLocalStorage WHERE key = ?",
                    arrayOf("domino_game_v3"),
                ).use { c ->
                    if (c.moveToFirst()) parseState(JSONObject(c.getString(0)), defaultLang) else null
                }
            } finally {
                db.close()
            }
        } catch (_: Exception) {
            null
        }
    }
}

class GameViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val _state = MutableStateFlow(store.load())
    val state: StateFlow<GameState> = _state

    private fun update(f: (GameState) -> GameState) {
        val next = f(_state.value)
        if (next !== _state.value) {
            _state.value = next
            store.save(next)
            DominoWidget.refresh(app)
        }
    }

    private val _undo = MutableStateFlow<GameState?>(null)
    val undoAvailable: StateFlow<GameState?> = _undo

    fun undoReset() {
        val snap = _undo.value ?: return
        update { cur -> cur.copy(entries = snap.entries, previousGames = snap.previousGames, timerStart = snap.timerStart) }
        _undo.value = null
    }

    fun clearUndo() { _undo.value = null }

    private fun newId() = System.currentTimeMillis().toString() + UUID.randomUUID().toString().take(6)

    fun addEntry(playerId: String, points: Int, extra: Boolean, tie: Boolean, by: String = "", label: String = "") = update { s ->
        s.copy(
            entries = s.entries + ScoreEntry(newId(), playerId, points, extra = extra, tie = tie, by = by, label = label),
            timerStart = if (s.entries.isEmpty() && s.timerStart == 0L) System.currentTimeMillis() else s.timerStart,
        )
    }

    fun editEntry(entryId: String, points: Int) = update { s ->
        s.copy(entries = s.entries.map { e ->
            if (e.id == entryId) e.copy(
                points = points, tie = points == 0, edited = true, history = e.history + e.points,
            ) else e
        })
    }

    fun editEntryFull(entryId: String, playerId: String, points: Int, extra: Boolean, by: String, label: String) = update { s ->
        s.copy(entries = s.entries.map { e ->
            if (e.id == entryId) e.copy(
                playerId = playerId, points = points, tie = points == 0, extra = if (points == 0) false else extra,
                by = if (points == 0) "" else by, label = label, edited = true,
                history = if (points != e.points) e.history + e.points else e.history,
            ) else e
        })
    }

    fun deleteEntry(entryId: String) = update { s ->
        s.copy(entries = s.entries.map { e ->
            if (e.id == entryId) e.copy(deleted = !e.deleted, recovered = e.deleted) else e
        })
    }

    fun setTarget(target: Int) = update { s -> if (target > 0) s.copy(target = target) else s }

    fun setPlayerName(playerId: String, name: String) = update { s ->
        val n = name.trim()
        if (n.isEmpty()) s else s.copy(players = s.players.map { if (it.id == playerId) it.copy(name = n) else it })
    }

    fun setPlayerMembers(playerId: String, members: List<String>) = update { s ->
        val clean = members.map { it.trim().take(20) }
        s.copy(players = s.players.map { if (it.id == playerId) it.copy(members = if (clean.all { m -> m.isEmpty() }) emptyList() else clean) else it })
    }

    fun setPlayerColor(playerId: String, color: String) = update { s ->
        s.copy(players = s.players.map { if (it.id == playerId) it.copy(color = color) else it })
    }

    fun setMesas(count: Int) = update { s ->
        val mesas = count.coerceIn(0, 20)
        if (mesas == s.mesas) return@update s
        if (mesas == 0) {
            val players = s.players.take(2)
            val kept = players.map { it.id }.toSet()
            return@update s.copy(players = players, entries = s.entries.filter { it.playerId in kept }, mesas = 0)
        }
        val wanted = mesas * 2
        var players = s.players
        if (wanted > players.size) {
            val extra = (players.size until wanted).map { i ->
                Player(
                    "p" + System.currentTimeMillis() + "_" + i,
                    "Jugador ${i + 1}",
                    PLAYER_COLORS[i % PLAYER_COLORS.size],
                )
            }
            players = players + extra
        } else if (wanted < players.size) {
            players = players.take(wanted)
        }
        val kept = players.map { it.id }.toSet()
        s.copy(players = players, entries = s.entries.filter { it.playerId in kept }, mesas = mesas)
    }

    fun restartMesa(index: Int) { _undo.value = _state.value; doRestartMesa(index) }

    private fun doRestartMesa(index: Int) = update { s ->
        val mesaPlayers = listOfNotNull(s.players.getOrNull(index * 2), s.players.getOrNull(index * 2 + 1))
        val ids = mesaPlayers.map { it.id }.toSet()
        val mesaEntries = s.entries.filter { it.playerId in ids }
        if (mesaEntries.isEmpty()) return@update s
        val saved = PreviousGame(newId(), System.currentTimeMillis(), mesaPlayers, mesaEntries, s.target, 1)
        val left = s.entries.filter { it.playerId !in ids }
        s.copy(
            entries = left,
            previousGames = (listOf(saved) + s.previousGames).take(200),
            timerStart = if (left.isEmpty()) 0L else s.timerStart,
        )
    }

    fun restartAll() { _undo.value = _state.value; doRestartAll() }

    private fun doRestartAll() = update { s ->
        if (s.entries.isEmpty()) return@update s
        val now = System.currentTimeMillis()
        val dur = if (s.timerStart > 0 && s.mesas == 0) now - s.timerStart else 0L
        val saved = PreviousGame(newId(), now, s.players, s.entries, s.target, s.mesas, dur)
        s.copy(entries = emptyList(), previousGames = (listOf(saved) + s.previousGames).take(200), timerStart = 0L)
    }

    fun deletePreviousGame(id: String) = update { s ->
        s.copy(previousGames = s.previousGames.filter { it.id != id })
    }

    fun clearPreviousGames() = update { s -> s.copy(previousGames = emptyList()) }

    fun setLang(lang: String) = update { s -> s.copy(lang = lang) }

    fun setBgTheme(theme: String) = update { s -> if (theme in BG_THEMES) s.copy(bgTheme = theme) else s }

    fun setColorTheme(id: String) = update { s -> if (id in PALETTES.keys) s.copy(colorTheme = id) else s }

    fun addQuickButton(name: String, points: Int, color: String = "") = update { s ->
        val n = name.trim().take(20)
        if (n.isEmpty() || points <= 0 || s.quickButtons.size >= 24) s
        else s.copy(quickButtons = s.quickButtons + QuickButton(newId(), n, points.coerceAtMost(9999), color))
    }

    fun editQuickButton(id: String, name: String, points: Int, color: String = "") = update { s ->
        val n = name.trim().take(20)
        if (n.isEmpty() || points <= 0) s
        else s.copy(quickButtons = s.quickButtons.map { if (it.id == id) it.copy(name = n, points = points.coerceAtMost(9999), color = color) else it })
    }

    fun removeQuickButton(id: String) = update { s -> s.copy(quickButtons = s.quickButtons.filter { it.id != id }) }

    fun setSeries(bestOf: Int) = update { s -> s.copy(seriesBestOf = bestOf, seriesStart = System.currentTimeMillis()) }

    fun newSeries() = update { s -> s.copy(seriesStart = System.currentTimeMillis()) }

    fun setTurnSeconds(sec: Int) = update { s -> s.copy(turnSeconds = sec.coerceIn(0, 3600)) }

    fun resetStats() = update { s -> s.copy(statsResetAt = System.currentTimeMillis()) }

    fun setWakeWord(w: String) = update { s -> s.copy(wakeWord = w.trim().take(20).ifBlank { "Dominó" }) }

    fun setAi(on: Boolean) = update { s -> s.copy(aiOn = on) }

    fun setVoice(on: Boolean) = update { s -> s.copy(voiceOn = on) }

    fun setTimer(on: Boolean) = update { s -> s.copy(timerOn = on) }

    fun exportJson(): String = _state.value.toJson().toString(2)

    /** Trae una copia de seguridad. Devuelve false si el archivo no sirve. */
    fun importJson(text: String): Boolean {
        return try {
            val o = JSONObject(text)
            if (o.optJSONArray("players") == null) return false
            var st = parseState(o, _state.value.lang)
            val bg = st.customBgUri
            if (bg != null && !java.io.File(bg).exists()) {
                st = st.copy(customBgUri = null, bgTheme = if (st.bgTheme == "custom") "scatter" else st.bgTheme)
            }
            val ok = st.customSounds.filter { java.io.File(it.path).exists() }
            st = st.copy(
                customSounds = ok,
                teamSounds = st.teamSounds.filterValues { v -> !v.startsWith("file:") || ok.any { "file:" + it.path == v } },
            )
            _state.value = st
            store.save(st)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun setBgFit(fit: String) = update { s -> s.copy(bgFit = fit) }

    fun setCustomBg(path: String?) = update { s ->
        s.copy(customBgUri = path, bgTheme = if (path != null) "custom" else if (s.bgTheme == "custom") "scatter" else s.bgTheme)
    }

    fun setTextSize(size: String) = update { s -> s.copy(textSize = size) }

    fun setTeamSound(playerId: String, event: String, spec: String?) = update { s ->
        val k = "$playerId:$event"
        s.copy(teamSounds = if (spec == null) s.teamSounds - k else s.teamSounds + (k to spec))
    }

    fun addCustomSound(name: String, path: String) = update { s ->
        val clean = name.trim().ifBlank { "Sonido" }.take(24)
        s.copy(customSounds = s.customSounds + CustomSound(newId(), clean, path))
    }

    fun removeCustomSound(id: String) = update { s ->
        val cs = s.customSounds.firstOrNull { it.id == id } ?: return@update s
        val spec = "file:" + cs.path
        try { java.io.File(cs.path).delete() } catch (_: Throwable) {}
        s.copy(customSounds = s.customSounds - cs, teamSounds = s.teamSounds.filterValues { it != spec })
    }

    fun setLowFx(on: Boolean) = update { s -> s.copy(lowFx = on) }

    fun setWelcomeSeen(seen: Boolean = true) = update { s -> s.copy(welcomeSeen = seen) }

    fun setTapSound(on: Boolean) = update { s -> s.copy(tapSound = on) }

    fun setSound(on: Boolean) = update { s -> s.copy(soundOn = on) }

    fun addSavedPlayers(names: List<String>) = update { s ->
        var list = s.savedPlayers
        names.map { it.trim() }.filter { it.isNotEmpty() }.forEach { n ->
            if (list.none { it.equals(n, true) }) list = (list + n).takeLast(40)
        }
        if (list == s.savedPlayers) s else s.copy(savedPlayers = list)
    }

    fun removeSavedPlayer(name: String) = update { s -> s.copy(savedPlayers = s.savedPlayers.filterNot { it.equals(name, true) }) }

    fun addFavoriteColor(hex: String) = update { s ->
        if (s.favoriteColors.any { it.equals(hex, true) }) s else s.copy(favoriteColors = (s.favoriteColors + hex).takeLast(24))
    }

    fun removeFavoriteColor(hex: String) = update { s -> s.copy(favoriteColors = s.favoriteColors.filterNot { it.equals(hex, true) }) }

    fun setPlayerCount(count: Int) = update { s ->
        val wanted = count.coerceIn(2, 8)
        if (wanted == s.players.size) return@update s
        var players = s.players
        if (wanted > players.size) {
            players = players + (players.size until wanted).map { i ->
                Player("p" + System.currentTimeMillis() + "_" + i, "Jugador ${i + 1}", PLAYER_COLORS[i % PLAYER_COLORS.size])
            }
        } else {
            players = players.take(wanted)
        }
        val kept = players.map { it.id }.toSet()
        s.copy(players = players, entries = s.entries.filter { it.playerId in kept }, mesas = 0)
    }
}
