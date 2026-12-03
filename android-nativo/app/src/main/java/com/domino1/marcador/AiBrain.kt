package com.domino1.marcador

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Cerebro de IA gratis (Pollinations). Entiende palabras mal dichas y conversa sobre la app. */
object AiBrain {
    private val history = ArrayList<Pair<String, String>>()

    fun reset() { history.clear() }

    fun remember(user: String, reply: String) {
        history.add(user to reply)
        while (history.size > 6) history.removeAt(0)
    }

    private fun colorName(hex: String, lang: String): String {
        val c = try { android.graphics.Color.parseColor(hex) } catch (_: Throwable) { return "" }
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c, hsv)
        val es = lang != "en"
        if (hsv[1] < 0.15f) return if (hsv[2] > 0.7f) (if (es) "blanco" else "white") else if (hsv[2] < 0.3f) (if (es) "negro" else "black") else (if (es) "gris" else "gray")
        val h = hsv[0]
        return when {
            h < 15 || h >= 345 -> if (es) "rojo" else "red"
            h < 40 -> if (es) "naranja" else "orange"
            h < 70 -> if (es) "amarillo" else "yellow"
            h < 165 -> if (es) "verde" else "green"
            h < 200 -> if (es) "cian" else "cyan"
            h < 255 -> if (es) "azul" else "blue"
            h < 290 -> if (es) "morado" else "purple"
            else -> if (es) "rosa" else "pink"
        }
    }

    private fun systemPrompt(s: GameState, t: Str): String {
        val totals = computeTotals(s.entries)
        val langName = when (s.lang) { "en" -> "English"; "pt" -> "Portuguese"; "fr" -> "French"; "it" -> "Italian"; else -> "Spanish" }
        val players = s.players.joinToString("\n") { p ->
            "- id=" + p.id + " name=" + translatePlayerName(p.name, t) + " color=" + colorName(p.color, s.lang) +
                (if (p.members.any { it.isNotBlank() }) " members=" + p.members.filter { it.isNotBlank() }.joinToString("/") else "") +
                " total=" + (totals[p.id] ?: 0)
        }
        val last = s.entries.filter { !it.deleted }.takeLast(5).joinToString(", ") { e ->
            (s.players.firstOrNull { it.id == e.playerId }?.let { translatePlayerName(it.name, t) } ?: "?") + " +" + e.points
        }
        val quick = if (s.quickButtons.isEmpty()) "none" else s.quickButtons.joinToString("; ") { "id=" + it.id + " name=" + it.name + " points=" + it.points }
        return "You are the voice assistant inside DOMINO #1, a domino score keeper app. The user speaks to you by voice; " +
            "speech recognition may contain mispronounced or misheard words, so infer the intended meaning generously " +
            "(teams can be referred to by name, color, member name or position like first/second). " +
            "Always write the reply in " + langName + ", short (max 2 sentences), friendly, easy to read aloud, no emojis or markdown.\n" +
            "Quick buttons (named bonus point buttons the user created): " + quick + "\n" +
            "Current game: target=" + s.target + " points. Teams/players:\n" + players + "\nRecent entries: " + (if (last.isEmpty()) "none" else last) + "\n" +
            "App features you can explain: add points with +/extra buttons and quick buttons, undo last, history and stats, " +
            "big score screen, turn timer, game timer, match series, tournaments, tables (mesas), color themes, custom backgrounds, " +
            "voice announcements, backup in settings, share game image, home-screen widget.\n" +
            "Players belong to teams: a member name like Randy refers to the team that lists him in members; adding points to a player means adding to that player's team (use the team id, and put the name the user said in who).\n" +
            "Reply ONLY with a JSON object: {\"actions\":[{\"action\":\"add|undo|target|rename\",\"team\":\"<team id>\",\"who\":\"<name as the user said it: team or member>\",\"button\":\"<quick button id or empty>\",\"points\":<number>,\"name\":\"<new name>\"}],\"reply\":\"<text to say>\"}.\n" +
            "actions may hold several actions when the user asks several things at once (e.g. points for two teams), or be empty when the user only asks a question or chats. " +
            "add = add points to a team (points positive integer). If the user names one of the quick buttons (even misheard, or with a verb like add/apply/give), add with button=<its id> and never ask how many points. " +
            "undo removes the last entry. target changes the game goal (points). rename renames a team (team, name). " +
            "For questions (scores, who is winning, how much is missing, who is in which team, how the app works) or casual chat, leave actions empty and answer in reply using the data above. " +
            "Teams may be identified by name, member name, color, or position (first/second/left/right). Numbers may be spoken as words. Fix obvious speech-recognition errors using the names in the data. " +
            "If something needed is unclear (e.g. which team), leave actions empty and ask one short question in reply. Never invent data. Examples: " +
            "User: add 14 to Randy -> {\"actions\":[{\"action\":\"add\",\"team\":\"<Randy's team id>\",\"who\":\"Randy\",\"points\":14}],\"reply\":\"\"}. " +
            "User: how many points does the blue team have -> {\"actions\":[],\"reply\":\"Blue team has 120 points, 80 to go.\"}"
    }

    fun ask(s: GameState, t: Str, text: String, cb: (JSONObject?) -> Unit) {
        val sys = systemPrompt(s, t)
        val hist = history.toList()
        Thread {
            var res: JSONObject? = null
            for (attempt in 0..1) {
            if (res != null) break
            try {
                val msgs = JSONArray()
                msgs.put(JSONObject().put("role", "system").put("content", sys))
                hist.forEach { (u, r) ->
                    msgs.put(JSONObject().put("role", "user").put("content", u))
                    msgs.put(JSONObject().put("role", "assistant").put("content", r))
                }
                msgs.put(JSONObject().put("role", "user").put("content", text))
                val body = JSONObject().put("model", "openai").put("temperature", 0.2).put("messages", msgs)
                    .put("response_format", JSONObject().put("type", "json_object"))
                val c = URL("https://text.pollinations.ai/openai").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 8000
                c.readTimeout = 20000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                if (c.responseCode in 200..299) {
                    val raw = c.inputStream.bufferedReader().readText()
                    val content = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                    val a = content.indexOf('{')
                    val b = content.lastIndexOf('}')
                    if (a >= 0 && b > a) res = JSONObject(content.substring(a, b + 1))
                }
                c.disconnect()
            } catch (_: Throwable) {}
            }
            Handler(Looper.getMainLooper()).post { cb(res) }
        }.start()
    }
}
