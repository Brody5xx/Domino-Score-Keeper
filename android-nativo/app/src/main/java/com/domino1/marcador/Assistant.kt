package com.domino1.marcador

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.Normalizer

fun normalizeText(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

// ───────────── Numeros dichos con palabras ─────────────

private val NUM_WORDS: Map<String, Int> = HashMap<String, Int>().apply {
    fun many(vararg p: Pair<String, Int>) = p.forEach { put(it.first, it.second) }
    // español
    listOf("cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince",
        "dieciseis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiuno", "veintidos", "veintitres", "veinticuatro", "veinticinco",
        "veintiseis", "veintisiete", "veintiocho", "veintinueve").forEachIndexed { i, w -> put(w, i) }
    many("un" to 1, "una" to 1, "treinta" to 30, "cuarenta" to 40, "cincuenta" to 50, "sesenta" to 60, "setenta" to 70, "ochenta" to 80, "noventa" to 90,
        "cien" to 100, "ciento" to 100, "doscientos" to 200, "trescientos" to 300, "cuatrocientos" to 400, "quinientos" to 500,
        "seiscientos" to 600, "setecientos" to 700, "ochocientos" to 800, "novecientos" to 900)
    // english
    listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen",
        "sixteen", "seventeen", "eighteen", "nineteen", "twenty").forEachIndexed { i, w -> put(w, i) }
    many("thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
    // portugues
    many("um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "quatro" to 4, "dez" to 10, "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19,
        "vinte" to 20, "cem" to 100, "cento" to 100, "duzentos" to 200, "trezentos" to 300, "quatrocentos" to 400, "quinhentos" to 500,
        "seiscentos" to 600, "setecentos" to 700, "oitocentos" to 800, "novecentos" to 900, "cinquenta" to 50)
    // francais
    many("deux" to 2, "quatre" to 4, "cinq" to 5, "sept" to 7, "huit" to 8, "neuf" to 9, "dix" to 10, "douze" to 12, "treize" to 13, "quatorze" to 14,
        "seize" to 16, "vingt" to 20, "trente" to 30, "quarante" to 40, "cinquante" to 50, "soixante" to 60, "cent" to 100, "une" to 1)
    // italiano
    many("due" to 2, "tre" to 3, "quattro" to 4, "cinque" to 5, "sei" to 6, "sette" to 7, "otto" to 8, "dieci" to 10, "undici" to 11, "dodici" to 12,
        "tredici" to 13, "quattordici" to 14, "quindici" to 15, "sedici" to 16, "diciassette" to 17, "diciotto" to 18, "diciannove" to 19, "venti" to 20,
        "quaranta" to 40, "cinquanta" to 50, "sessanta" to 60, "settanta" to 70, "ottanta" to 80, "novanta" to 90)
}

private val JOINERS = setOf("y", "and", "e", "et")

/** Primer numero que aparece en el texto (cifras o palabras). 0 si no hay. */
fun extractNumber(norm: String): Int {
    Regex("\\d+").find(norm)?.let { return it.value.take(5).toIntOrNull() ?: 0 }
    val tk = norm.split(" ")
    var i = 0
    while (i < tk.size) {
        val w = tk[i]
        if (NUM_WORDS.containsKey(w) || w == "hundred") {
            var total = 0
            var cur = 0
            var j = i
            while (j < tk.size) {
                val x = tk[j]
                if (x == "hundred") cur = maxOf(cur, 1) * 100
                else if (NUM_WORDS.containsKey(x)) cur += NUM_WORDS.getValue(x)
                else if (x in JOINERS && j + 1 < tk.size && (NUM_WORDS.containsKey(tk[j + 1]) || tk[j + 1] == "hundred")) { /* sigue */ }
                else break
                j++
            }
            total += cur
            return total
        }
        i++
    }
    return 0
}

// ───────────── Interpretar el comando ─────────────

class Parsed(val kind: Int, val playerId: String? = null, val pts: Int = 0, val who: String = "")

const val CMD_NONE = 0
const val CMD_ADD = 1
const val CMD_NEED_TEAM = 2
const val CMD_UNDO = 3
const val CMD_SCORE = 4

/** Dos palabras casi iguales (1 letra de diferencia), para nombres mal pronunciados. */
fun closeWord(a: String, b: String): Boolean {
    if (a == b) return true
    if (a.length < 4 || b.length < 4) return false
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0; var j = 0; var diff = 0
    while (i < a.length && j < b.length) {
        if (a[i] == b[j]) { i++; j++ }
        else {
            diff++
            if (diff > 1) return false
            if (a.length > b.length) i++ else if (a.length < b.length) j++ else { i++; j++ }
        }
    }
    diff += (a.length - i) + (b.length - j)
    return diff <= 1
}

private fun hitsOf(p: Player, t: Str): List<String> = (listOf(translatePlayerName(p.name, t)) + p.members).filter { it.isNotBlank() }

/** Devuelve (equipo, texto sin el nombre, nombre que se dijo: equipo o jugador). */
fun findTeam(norm: String, s: GameState, t: Str): Triple<Player, String, String>? {
    var best: Triple<Player, String, String>? = null
    var bestLen = 0
    val padded = " $norm "
    val tokens = norm.split(" ").filter { it.isNotEmpty() }
    for (p in s.players) {
        for (c in hitsOf(p, t)) {
            val n = normalizeText(c)
            if (n.isEmpty()) continue
            if (padded.contains(" $n ") && n.length > bestLen) {
                bestLen = n.length
                best = Triple(p, padded.replace(" $n ", " ").trim(), c)
            }
        }
    }
    if (best != null) return best
    // nombre mal pronunciado: una palabra casi igual
    for (p in s.players) {
        for (c in hitsOf(p, t)) {
            val n = normalizeText(c)
            if (n.isEmpty() || n.contains(" ") || n.length < 4) continue
            val tk = tokens.firstOrNull { it != n && closeWord(it, n) && NUM_WORDS[it] == null }
            if (tk != null && n.length > bestLen) {
                bestLen = n.length
                best = Triple(p, (" " + norm + " ").replace(" $tk ", " ").trim(), c)
            }
        }
    }
    return best
}

/** Cuantos equipos distintos se nombran en la frase. */
fun teamsMentioned(norm: String, s: GameState, t: Str): Int {
    val padded = " $norm "
    return s.players.count { p -> hitsOf(p, t).any { val n = normalizeText(it); n.isNotEmpty() && padded.contains(" $n ") } }
}

fun parseCommand(text: String, s: GameState, t: Str): Parsed {
    val norm = normalizeText(text)
    if (norm.isEmpty()) return Parsed(CMD_NONE)
    val undoWords = listOf("deshac", "undo", "desfaz", "annul")
    val lastWords = listOf("ultim", "last", "derni")
    val delWords = listOf("borr", "quit", "elimin", "delet", "remov", "apag", "supprim", "cancel")
    if (undoWords.any { norm.contains(it) } || (lastWords.any { norm.contains(it) } && delWords.any { norm.contains(it) })) return Parsed(CMD_UNDO)
    val scoreWords = listOf("marcador", "score", "placar", "punteggio", "como van", "how are", "marque")
    if (scoreWords.any { norm.contains(it) }) return Parsed(CMD_SCORE)
    val team = findTeam(norm, s, t)
    val rest = team?.second ?: norm
    val pts = extractNumber(rest)
    if (pts <= 0) return Parsed(CMD_NONE)
    return if (team != null) Parsed(CMD_ADD, team.first.id, pts, team.third) else Parsed(CMD_NEED_TEAM, null, pts)
}

/** Busca la palabra clave (con tolerancia de 1 letra). Devuelve el texto que va despues, o null si no esta. */
fun afterWakeWord(text: String, wake: String): String? {
    val tk = normalizeText(text).split(" ").filter { it.isNotEmpty() }
    val wk = normalizeText(wake).split(" ").filter { it.isNotEmpty() }
    if (wk.isEmpty() || tk.size < wk.size) return null
    fun close(a: String, b: String): Boolean = if (b.length < 5) a == b else closeWord(a, b)
    for (start in 0..(tk.size - wk.size)) {
        if (wk.indices.all { close(tk[start + it], wk[it]) }) return tk.drop(start + wk.size).joinToString(" ")
    }
    return null
}

// ───────────── Asistente que escucha ─────────────

class VoiceAssistant(
    private val ctx: Context,
    private val getLang: () -> String,
    private val getWake: () -> String,
    private val getBias: () -> List<String> = { emptyList() },
    /** Recibe lo que se dijo despues de la palabra clave. Devuelve (respuesta, seguir escuchando comando). */
    private val onCommand: (String, (String, Boolean) -> Unit) -> Unit,
) {
    var active by mutableStateOf(false)
    var commandMode by mutableStateOf(false)
    var heard by mutableStateOf("")
    var reply by mutableStateOf("")
    var failed by mutableStateOf(false)
    var thinking by mutableStateOf(false)
    private var busy = false

    private val main = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null
    private var deadline = 0L
    private var errors = 0
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var muted = false

    private fun muteBeeps(on: Boolean) {
        try {
            if (on == muted) return
            val flag = if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, flag, 0)
            am.adjustStreamVolume(AudioManager.STREAM_SYSTEM, flag, 0)
            muted = on
        } catch (_: Throwable) {}
    }

    fun start() {
        if (active) return
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { failed = true; reply = "!"; return }
        failed = false
        active = true
        Voice.suppressAuto = true
        commandMode = false
        heard = ""
        reply = ""
        errors = 0
        muteBeeps(true)
        schedule(200)
    }

    fun stop() {
        active = false
        Voice.suppressAuto = false
        reply = ""
        heard = ""
        thinking = false
        busy = false
        commandMode = false
        main.removeCallbacksAndMessages(null)
        try { rec?.cancel(); rec?.destroy() } catch (_: Throwable) {}
        rec = null
        muteBeeps(false)
    }

    private fun schedule(delay: Long) {
        main.postDelayed({
            if (!active) return@postDelayed
            if (Voice.speaking || busy) { schedule(350); return@postDelayed }
            begin()
        }, delay)
    }

    private fun langTag() = when (getLang()) {
        "en" -> "en-US"; "pt" -> "pt-BR"; "fr" -> "fr-FR"; "it" -> "it-IT"; else -> "es-US"
    }

    private fun begin() {
        if (commandMode && System.currentTimeMillis() > deadline) commandMode = false
        try { rec?.cancel(); rec?.destroy() } catch (_: Throwable) {}
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                if (!active) return
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { failed = true; stop(); return }
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { errors = 0; schedule(80) }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> schedule(700)
                    else -> { errors++; if (errors > 12) { failed = true; stop() } else schedule(1200) }
                }
            }
            override fun onResults(results: Bundle?) {
                if (!active) return
                errors = 0
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                handle(list)
                if (active) schedule(60)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 6)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            // mas paciencia al hablar: no corta cuando haces una pausa corta
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (commandMode) 1800L else 1300L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (commandMode) 1500L else 1100L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 6000L)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                val bias = (listOf(getWake()) + getBias()).filter { it.isNotBlank() }.distinct().take(40)
                putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(bias))
            }
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        try { r.startListening(i) } catch (_: Throwable) { schedule(1000) }
    }

    private fun handle(options: List<String>) {
        if (options.isEmpty() || busy) return
        heard = options.first()
        val now = System.currentTimeMillis()
        if (commandMode && now > deadline) commandMode = false
        if (commandMode) {
            run(options.first())
            return
        }
        for (o in options) {
            val rest = afterWakeWord(o, getWake()) ?: continue
            if (rest.isBlank()) {
                commandMode = true
                deadline = now + 8000
                turnBeep(false)
                reply = ""
            } else {
                run(rest)
            }
            return
        }
    }

    private fun run(text: String) {
        busy = true
        thinking = true
        onCommand(text) { msg, keep ->
            busy = false
            thinking = false
            if (!active) return@onCommand
            reply = msg
            val mine = msg
            main.postDelayed({ if (reply == mine) { reply = ""; heard = "" } }, 3500)
            if (keep) {
                commandMode = true
                deadline = System.currentTimeMillis() + 9000
            } else commandMode = false
            if (msg.isNotBlank()) Voice.speak(msg, getLang())
        }
    }
}
