package com.domino1.marcador

import org.json.JSONArray
import org.json.JSONObject

val PLAYER_COLORS = listOf(
    "#3B82F6", "#EF4444", "#22C55E", "#F59E0B", "#A855F7", "#EC4899", "#14B8A6", "#F97316",
    "#0EA5E9", "#6366F1", "#84CC16", "#EAB308", "#DC2626", "#DB2777", "#7C3AED", "#0891B2",
)

val BG_THEMES = listOf("scatter", "diagonal", "grid", "radial", "giant", "aurora", "stars", "embers", "mesa", "custom")

data class QuickButton(val id: String, val name: String, val points: Int, val color: String = "")

val QUICK_COLORS = listOf("", "#3B82F6", "#EF4444", "#F59E0B", "#A855F7", "#EC4899", "#14B8A6", "#F97316", "#0EA5E9", "#84CC16", "#EAB308", "#FFFFFF", "#1F2937")

data class CustomSound(val id: String, val name: String, val path: String)

data class Player(val id: String, val name: String, val color: String, val members: List<String> = emptyList())

data class ScoreEntry(
    val id: String,
    val playerId: String,
    val points: Int,
    val extra: Boolean = false,
    val tie: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val recovered: Boolean = false,
    val history: List<Int> = emptyList(),
    val by: String = "",
    val label: String = "",
)

data class PreviousGame(
    val id: String,
    val date: Long,
    val players: List<Player>,
    val entries: List<ScoreEntry>,
    val target: Int,
    val mesas: Int,
    val durationMs: Long = 0,
)

data class GameState(
    val players: List<Player>,
    val entries: List<ScoreEntry>,
    val target: Int,
    val previousGames: List<PreviousGame>,
    val mesas: Int,
    val lang: String,
    val bgTheme: String = "mesa",
    val customBgUri: String? = null,
    val bgFit: String = "fill",
    val textSize: String = "medium",
    val favoriteColors: List<String> = emptyList(),
    val savedPlayers: List<String> = emptyList(),
    val soundOn: Boolean = true,
    val tapSound: Boolean = true,
    val lowFx: Boolean = false,
    val welcomeSeen: Boolean = false,
    val teamSounds: Map<String, String> = emptyMap(),
    val customSounds: List<CustomSound> = emptyList(),
    val colorTheme: String = "classic",
    val voiceOn: Boolean = false,
    val wakeWord: String = "Dominó",
    val aiOn: Boolean = true,
    val timerOn: Boolean = false,
    val timerStart: Long = 0,
    val statsResetAt: Long = 0,
    val turnSeconds: Int = 0,
    val quickButtons: List<QuickButton> = emptyList(),
    val seriesBestOf: Int = 0,
    val seriesStart: Long = 0,
) {
    companion object {
        fun default(lang: String) = GameState(
            players = listOf(
                Player("p1", "Casa", PLAYER_COLORS[0]),
                Player("p2", "Visitante", PLAYER_COLORS[1]),
            ),
            entries = emptyList(),
            target = 200,
            previousGames = emptyList(),
            mesas = 0,
            lang = lang,
        )
    }
}

fun computeTotals(entries: List<ScoreEntry>): Map<String, Int> {
    val totals = HashMap<String, Int>()
    for (e in entries) {
        if (e.deleted) continue
        totals[e.playerId] = (totals[e.playerId] ?: 0) + e.points
    }
    return totals
}

// ---- JSON (mismo formato que la app anterior, para poder traer los datos guardados) ----

private fun Player.toJson(): JSONObject {
    val o = JSONObject().put("id", id).put("name", name).put("color", color)
    if (members.any { it.isNotBlank() }) o.put("members", JSONArray(members))
    return o
}

private fun ScoreEntry.toJson(): JSONObject {
    val o = JSONObject().put("id", id).put("playerId", playerId).put("points", points)
    if (extra) o.put("extra", true)
    if (tie) o.put("tie", true)
    if (edited) o.put("edited", true)
    if (deleted) o.put("deleted", true)
    if (recovered) o.put("recovered", true)
    if (history.isNotEmpty()) o.put("history", JSONArray(history))
    if (by.isNotBlank()) o.put("by", by)
    if (label.isNotBlank()) o.put("label", label)
    return o
}

private fun PreviousGame.toJson() = JSONObject()
    .put("id", id).put("date", date).put("target", target).put("mesas", mesas).put("durationMs", durationMs)
    .put("players", JSONArray(players.map { it.toJson() }))
    .put("entries", JSONArray(entries.map { it.toJson() }))

fun GameState.toJson(): JSONObject = JSONObject()
    .put("players", JSONArray(players.map { it.toJson() }))
    .put("entries", JSONArray(entries.map { it.toJson() }))
    .put("target", target)
    .put("mesas", mesas)
    .put("lang", lang)
    .put("bgTheme", bgTheme)
    .put("customBgUri", customBgUri ?: JSONObject.NULL)
    .put("bgFit", bgFit)
    .put("textSize", textSize)
    .put("favoriteColors", JSONArray(favoriteColors))
    .put("savedPlayers", JSONArray(savedPlayers))
    .put("soundOn", soundOn)
    .put("tapSound", tapSound)
    .put("lowFx", lowFx)
    .put("welcomeSeen", welcomeSeen)
    .put("colorTheme", colorTheme)
    .put("voiceOn", voiceOn)
    .put("wakeWord", wakeWord)
    .put("aiOn", aiOn)
    .put("timerOn", timerOn)
    .put("timerStart", timerStart)
    .put("statsResetAt", statsResetAt)
    .put("turnSeconds", turnSeconds)
    .put("seriesBestOf", seriesBestOf)
    .put("seriesStart", seriesStart)
    .put("quickButtons", JSONArray(quickButtons.map { JSONObject().put("id", it.id).put("name", it.name).put("points", it.points).put("color", it.color) }))
    .put("customSounds", JSONArray(customSounds.map { JSONObject().put("id", it.id).put("name", it.name).put("path", it.path) }))
    .put("teamSounds", JSONObject(teamSounds as Map<*, *>))
    .put("previousGames", JSONArray(previousGames.map { it.toJson() }))

private fun parsePlayer(o: JSONObject) = Player(
    o.optString("id"), o.optString("name"), o.optString("color", PLAYER_COLORS[0]),
    o.optJSONArray("members")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
)

private fun parseEntry(o: JSONObject): ScoreEntry {
    val h = o.optJSONArray("history")
    val hist = if (h == null) emptyList() else List(h.length()) { h.optInt(it) }
    return ScoreEntry(
        id = o.optString("id"),
        playerId = o.optString("playerId"),
        points = o.optInt("points"),
        extra = o.optBoolean("extra", false),
        tie = o.optBoolean("tie", false),
        edited = o.optBoolean("edited", false),
        deleted = o.optBoolean("deleted", false),
        recovered = o.optBoolean("recovered", false),
        history = hist,
        by = o.optString("by", ""),
        label = o.optString("label", ""),
    )
}

private fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val out = ArrayList<T>()
    for (i in 0 until length()) optJSONObject(i)?.let { out.add(f(it)) }
    return out
}

fun parseState(o: JSONObject, fallbackLang: String): GameState {
    val players = o.optJSONArray("players").mapObjects(::parsePlayer)
    return GameState(
        players = if (players.isEmpty()) GameState.default(fallbackLang).players else players,
        entries = o.optJSONArray("entries").mapObjects(::parseEntry),
        target = o.optInt("target", 200).coerceAtLeast(1),
        previousGames = o.optJSONArray("previousGames").mapObjects { g ->
            PreviousGame(
                id = g.optString("id"),
                date = g.optLong("date"),
                players = g.optJSONArray("players").mapObjects(::parsePlayer),
                entries = g.optJSONArray("entries").mapObjects(::parseEntry),
                target = g.optInt("target", 200),
                mesas = g.optInt("mesas", 0),
                durationMs = g.optLong("durationMs", 0),
            )
        },
        mesas = o.optInt("mesas", 0).coerceIn(0, 20),
        lang = o.optString("lang", fallbackLang),
        bgTheme = o.optString("bgTheme", "mesa").let { if (it in BG_THEMES) it else "mesa" },
        customBgUri = if (o.isNull("customBgUri")) null else o.optString("customBgUri").ifBlank { null },
        bgFit = o.optString("bgFit", "fill").let { if (it in listOf("fill", "fit", "rotate")) it else "fill" },
        textSize = o.optString("textSize", "medium").let { if (it in listOf("small", "medium", "large")) it else "medium" },
        soundOn = o.optBoolean("soundOn", true),
        tapSound = o.optBoolean("tapSound", true),
        lowFx = o.optBoolean("lowFx", false),
        welcomeSeen = o.optBoolean("welcomeSeen", false),
        colorTheme = o.optString("colorTheme", "classic").let { if (it in PALETTES.keys) it else "classic" },
        voiceOn = o.optBoolean("voiceOn", false),
        aiOn = o.optBoolean("aiOn", true),
        wakeWord = o.optString("wakeWord", "Dominó").ifBlank { "Dominó" },
        timerOn = o.optBoolean("timerOn", false),
        timerStart = o.optLong("timerStart", 0),
        statsResetAt = o.optLong("statsResetAt", 0),
        turnSeconds = o.optInt("turnSeconds", 0).coerceIn(0, 3600),
        seriesBestOf = o.optInt("seriesBestOf", 0).let { if (it in listOf(0, 3, 5, 7, 9)) it else 0 },
        seriesStart = o.optLong("seriesStart", 0),
        quickButtons = o.optJSONArray("quickButtons").mapObjects { QuickButton(it.optString("id"), it.optString("name"), it.optInt("points"), it.optString("color")) }.filter { it.name.isNotBlank() && it.points > 0 },
        customSounds = o.optJSONArray("customSounds")?.let { a ->
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { CustomSound(it.optString("id"), it.optString("name"), it.optString("path")) } }
        } ?: emptyList(),
        teamSounds = o.optJSONObject("teamSounds")?.let { j -> j.keys().asSequence().associateWith { j.optString(it) } } ?: emptyMap(),
        savedPlayers = (o.optJSONArray("savedPlayers")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()).filter { it.isNotBlank() }.take(40),
        favoriteColors = (o.optJSONArray("favoriteColors")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()).filter { it.startsWith("#") }.take(24),
    )
}
