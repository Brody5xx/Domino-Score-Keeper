package com.domino1.marcador

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.speech.tts.TextToSpeech
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.unit.dp

/** Voz: dice el marcador en voz alta. */
object Voice {
    private var tts: TextToSpeech? = null
    private var ready = false
    @Volatile var speaking = false
    @Volatile var suppressAuto = false

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { speaking = true }
                    override fun onDone(utteranceId: String?) { speaking = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { speaking = false }
                })
            }
        }
    }

    fun speak(text: String, lang: String) {
        val t = tts ?: return
        if (!ready) return
        try {
            val loc = when (lang) {
                "en" -> Locale.ENGLISH
                "pt" -> Locale("pt", "BR")
                "fr" -> Locale.FRENCH
                "it" -> Locale.ITALIAN
                else -> Locale("es", "US")
            }
            t.language = loc
            speaking = true
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "domino")
        } catch (_: Throwable) {}
    }

    /** Texto que se dice despues de anotar. */
    fun scoreText(s: GameState, t: Str, lastPlayerId: String): String {
        val totals = computeTotals(s.entries)
        val last = s.players.firstOrNull { it.id == lastPlayerId } ?: return ""
        val lastName = translatePlayerName(last.name, t)
        val lastTotal = totals[last.id] ?: 0
        val base = if (s.players.size == 2 && s.mesas == 0) {
            s.players.joinToString(". ") { translatePlayerName(it.name, t) + " " + (totals[it.id] ?: 0) }
        } else "$lastName $lastTotal"
        val win = when (s.lang) {
            "en" -> "$lastName wins the game!"
            "pt" -> "$lastName vence a partida!"
            "fr" -> "$lastName gagne la partie !"
            "it" -> "$lastName vince la partita!"
            else -> "¡$lastName gana la partida!"
        }
        return if (lastTotal >= s.target) "$base. $win" else base
    }
}

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

/** Dibuja una tarjeta con el resultado y abre el menu de compartir. */
fun shareGameImage(ctx: Context, g: PreviousGame, t: Str, title: String) {
    try {
        val w = 1080
        val groups = if (g.mesas > 0) g.players.chunked(2) else listOf(g.players)
        val rows = g.players.size
        val h = 560 + rows * 190
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF171726.toInt(), 0xFF07070C.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.color = 0xFF22C55E.toInt()
        p.textSize = 78f
        c.drawText("DOMINO #1", w / 2f, 130f, p)
        p.color = 0xFFAAAABB.toInt()
        p.textSize = 38f
        p.typeface = Typeface.DEFAULT
        c.drawText(title, w / 2f, 195f, p)
        val date = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(g.date))
        c.drawText(date, w / 2f, 250f, p)
        val totals = computeTotals(g.entries)
        var y = 320f
        for (grp in groups) {
            val top = grp.maxOfOrNull { totals[it.id] ?: 0 } ?: 0
            for (pl in grp) {
                val total = totals[pl.id] ?: 0
                val col = android.graphics.Color.parseColor(pl.color)
                val rect = RectF(60f, y, w - 60f, y + 160f)
                p.color = (col and 0x00FFFFFF) or 0x33000000
                c.drawRoundRect(rect, 40f, 40f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.color = col
                c.drawRoundRect(rect, 40f, 40f, p)
                p.style = Paint.Style.FILL
                p.textAlign = Paint.Align.LEFT
                p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                p.color = col
                p.textSize = 54f
                val nm = translatePlayerName(pl.name, t).let { if (it.length > 16) it.take(15) + "…" else it }
                val won = total >= g.target && total == top
                c.drawText((if (won) "🏆 " else "") + nm, 100f, y + 80f, p)
                val mem = pl.members.filter { it.isNotBlank() }.joinToString(" y ")
                if (mem.isNotEmpty()) { p.textSize = 30f; p.color = 0xFFAAAABB.toInt(); p.typeface = Typeface.DEFAULT; c.drawText(mem, 100f, y + 128f, p) }
                p.textAlign = Paint.Align.RIGHT
                p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                p.color = if (won) 0xFF22C55E.toInt() else 0xFFFFFFFF.toInt()
                p.textSize = 100f
                c.drawText("$total", w - 100f, y + 112f, p)
                y += 190f
            }
        }
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT
        p.color = 0xFF888899.toInt()
        p.textSize = 34f
        val hands = g.entries.count { !it.deleted }
        val dur = if (g.durationMs > 0) "  ·  ⏱ " + formatDuration(g.durationMs) else ""
        c.drawText("${t.gameTarget}: ${g.target}  ·  $hands$dur", w / 2f, y + 50f, p)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "domino_resultado.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {}
}

fun tx(lang: String, es: String, en: String): String = when (lang) {
    "es" -> es
    "en" -> en
    else -> {
        val i = when (lang) { "pt" -> 0; "fr" -> 1; else -> 2 }
        TR[es]?.get(i) ?: if (lang == "fr") en else es
    }
}

/** Texto largo para el boton de dictar: puntos y lo que falta de cada equipo. */
fun dictateText(s: GameState, t: Str): String {
    val totals = computeTotals(s.entries)
    return s.players.joinToString(". ") { p ->
        val total = totals[p.id] ?: 0
        val name = translatePlayerName(p.name, t)
        val left = s.target - total
        if (total >= s.target) when (s.lang) {
            "en" -> "$name $total, winner"; "pt" -> "$name $total, venceu"; "fr" -> "$name $total, gagné"; "it" -> "$name $total, ha vinto"
            else -> "$name $total, ganó"
        } else when (s.lang) {
            "en" -> "$name $total, $left to go"; "pt" -> "$name $total, faltam $left"; "fr" -> "$name $total, encore $left"; "it" -> "$name $total, mancano $left"
            else -> "$name $total, faltan $left"
        }
    }
}

val VolumeIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "Volume", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathData {
                moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4f); lineTo(12f, 20f); lineTo(7f, 15f); lineTo(3f, 15f); close()
            },
            fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
        )
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathData {
                moveTo(15.5f, 8.5f); arcTo(5f, 5f, 0f, false, true, 15.5f, 15.5f)
            },
            stroke = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
            strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathData {
                moveTo(18.5f, 5.5f); arcTo(9f, 9f, 0f, false, true, 18.5f, 18.5f)
            },
            stroke = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
            strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }.build()
}

/** Pitido corto (cuenta regresiva) o largo (se acabo el tiempo). */
fun turnBeep(long: Boolean) {
    try {
        val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 90)
        tg.startTone(if (long) android.media.ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD else android.media.ToneGenerator.TONE_PROP_BEEP, if (long) 900 else 120)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ try { tg.release() } catch (_: Throwable) {} }, if (long) 1200L else 400L)
    } catch (_: Throwable) {}
}

fun turnLabel(ms: Long): String {
    val sec = ((ms + 999) / 1000).coerceAtLeast(0)
    return String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60)
}

/** Partidas ganadas en la serie actual por cada equipo (solo con 2 equipos y sin mesas). */
fun seriesWins(s: GameState): Map<String, Int> {
    val out = HashMap<String, Int>()
    for (g in s.previousGames) {
        if (g.date <= s.seriesStart || g.mesas > 0 || g.players.size != 2) continue
        val totals = computeTotals(g.entries)
        val top = g.players.maxByOrNull { totals[it.id] ?: 0 } ?: continue
        val tt = totals[top.id] ?: 0
        if (tt >= g.target && g.players.count { (totals[it.id] ?: 0) == tt } == 1) {
            val key = top.name.trim().lowercase()
            out[key] = (out[key] ?: 0) + 1
        }
    }
    return out
}

val MicIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder(
        name = "Mic", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathData {
                moveTo(9f, 5f); arcTo(3f, 3f, 0f, false, true, 15f, 5f); lineTo(15f, 11f)
                arcTo(3f, 3f, 0f, false, true, 9f, 11f); close()
            },
            fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
        )
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathData {
                moveTo(5f, 11f); arcTo(7f, 7f, 0f, false, false, 19f, 11f)
                moveTo(12f, 18f); lineTo(12f, 21f)
            },
            stroke = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black),
            strokeLineWidth = 2f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }.build()
}
