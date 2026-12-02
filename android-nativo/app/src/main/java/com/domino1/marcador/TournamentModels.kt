package com.domino1.marcador

import org.json.JSONArray
import org.json.JSONObject

data class TournamentTeam(
    val id: String,
    val name: String,
    val p1: String,
    val p2: String,
    val color: String,
    val lives: Int,
    val eliminated: Boolean = false,
)

data class TournamentMatch(
    val id: String,
    val round: Int,
    val aId: String,
    val bId: String?, // null = descansa (bye)
    val winnerId: String?,
    val method: String?, // "tap" | "points" | null
    val scoreA: Int = 0,
    val scoreB: Int = 0,
)

data class TournamentState(
    val active: Boolean = false,
    val started: Boolean = false,
    val lives: Int = 3,
    val target: Int = 200,
    val teams: List<TournamentTeam> = emptyList(),
    val matches: List<TournamentMatch> = emptyList(),
    val round: Int = 0,
    val championId: String? = null,
)

fun TournamentState.toJson(): JSONObject = JSONObject()
    .put("active", active).put("started", started).put("lives", lives).put("target", target)
    .put("round", round).put("championId", championId ?: JSONObject.NULL)
    .put("teams", JSONArray(teams.map {
        JSONObject().put("id", it.id).put("name", it.name).put("p1", it.p1).put("p2", it.p2)
            .put("color", it.color).put("lives", it.lives).put("eliminated", it.eliminated)
    }))
    .put("matches", JSONArray(matches.map {
        JSONObject().put("id", it.id).put("round", it.round).put("aId", it.aId)
            .put("bId", it.bId ?: JSONObject.NULL).put("winnerId", it.winnerId ?: JSONObject.NULL)
            .put("method", it.method ?: JSONObject.NULL).put("scoreA", it.scoreA).put("scoreB", it.scoreB)
    }))

private fun JSONObject.strOrNull(k: String): String? =
    if (isNull(k) || !has(k)) null else optString(k).ifBlank { null }

fun parseTournament(o: JSONObject): TournamentState {
    val ts = o.optJSONArray("teams")
    val ms = o.optJSONArray("matches")
    val teams = if (ts == null) emptyList() else (0 until ts.length()).mapNotNull { i ->
        ts.optJSONObject(i)?.let {
            TournamentTeam(
                id = it.optString("id"), name = it.optString("name"),
                p1 = it.optString("p1"), p2 = it.optString("p2"),
                color = it.optString("color", PLAYER_COLORS[0]),
                lives = it.optInt("lives", 3), eliminated = it.optBoolean("eliminated", false),
            )
        }
    }
    val matches = if (ms == null) emptyList() else (0 until ms.length()).mapNotNull { i ->
        ms.optJSONObject(i)?.let {
            TournamentMatch(
                id = it.optString("id"), round = it.optInt("round"), aId = it.optString("aId"),
                bId = it.strOrNull("bId"), winnerId = it.strOrNull("winnerId"),
                method = it.strOrNull("method"), scoreA = it.optInt("scoreA"), scoreB = it.optInt("scoreB"),
            )
        }
    }
    return TournamentState(
        active = o.optBoolean("active", false), started = o.optBoolean("started", false),
        lives = o.optInt("lives", 3).coerceIn(1, 10), target = o.optInt("target", 200).coerceAtLeast(1),
        teams = teams, matches = matches, round = o.optInt("round", 0), championId = o.strOrNull("championId"),
    )
}
