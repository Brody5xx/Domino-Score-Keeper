package com.domino1.marcador

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Clic con vibracion suave y, si se pide, un pequeno rebote al presionar. */
fun Modifier.hClickable(enabled: Boolean = true, bounce: Boolean = false, onClick: () -> Unit): Modifier = composed {
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(
        if (pressed && bounce) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "rebote",
    )
    this.graphicsLayer {
        scaleX = sc
        scaleY = sc
    }.clickable(interactionSource = src, indication = LocalIndication.current, enabled = enabled) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (tapSoundOn) TileSound.clack()
        onClick()
    }
}

fun hslToColor(h: Float, s: Float, l: Float): Color {
    val sat = s / 100f
    val li = l / 100f
    val c = (1 - abs(2 * li - 1)) * sat
    val x = c * (1 - abs((h / 60f) % 2 - 1))
    val m = li - c / 2
    val (r, g, b) = when ((h / 60f).toInt() % 6) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

fun colorToHex(c: Color): String = String.format("#%06X", c.toArgb() and 0xFFFFFF)

private const val SLICES = 36
private const val RINGS = 8

/** Rueda de colores: 36 tonos y 8 niveles. Toca o arrastra para elegir. */
@Composable
fun ColorWheel(current: Color, onPick: (String) -> Unit, modifier: Modifier = Modifier, wheelSize: Dp = 220.dp) {
    var sel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val ring = { i: Int -> i }
    fun cellColor(slice: Int, r: Int) = hslToColor(slice.toFloat() / SLICES * 360f, 22f + r * 10f, 96f - r * 6.3f)

    Canvas(
        modifier.size(wheelSize)
            .pointerInput(Unit) {
                fun pick(o: Offset) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = o.x - cx
                    val dy = o.y - cy
                    val rad = hypot(dx, dy)
                    val outer = size.width / 2f
                    val inner = outer * 0.2f
                    if (rad < inner || rad > outer) return
                    val ang = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f + 360f) % 360f
                    val slice = (ang / 360f * SLICES).toInt().coerceIn(0, SLICES - 1)
                    val r = ((rad - inner) / ((outer - inner) / RINGS)).toInt().coerceIn(0, RINGS - 1)
                    sel = slice to r
                    onPick(colorToHex(cellColor(slice, r)))
                }
                detectTapGestures { pick(it) }
            }
            .pointerInput(Unit) {
                fun pick(o: Offset) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = o.x - cx
                    val dy = o.y - cy
                    val rad = hypot(dx, dy)
                    val outer = size.width / 2f
                    val inner = outer * 0.2f
                    if (rad < inner || rad > outer) return
                    val ang = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f + 360f) % 360f
                    val slice = (ang / 360f * SLICES).toInt().coerceIn(0, SLICES - 1)
                    val r = ((rad - inner) / ((outer - inner) / RINGS)).toInt().coerceIn(0, RINGS - 1)
                    sel = slice to r
                    onPick(colorToHex(cellColor(slice, r)))
                }
                detectDragGestures(onDragStart = { pick(it) }) { change, _ -> pick(change.position) }
            },
    ) {
        val outer = size.width / 2f
        val inner = outer * 0.2f
        val rw = (outer - inner) / RINGS
        val center = Offset(outer, outer)
        val sweep = 360f / SLICES
        for (r in 0 until RINGS) {
            val mid = inner + (r + 0.5f) * rw
            for (s in 0 until SLICES) {
                drawArc(
                    color = cellColor(s, r), startAngle = -90f + s * sweep - 0.2f, sweepAngle = sweep + 0.4f, useCenter = false,
                    topLeft = Offset(center.x - mid, center.y - mid), size = Size(mid * 2, mid * 2),
                    style = Stroke(width = rw + 0.6f, cap = StrokeCap.Butt),
                )
            }
        }
        sel?.let { (s, r) ->
            val mid = inner + (r + 0.5f) * rw
            for ((w, col) in listOf(rw + 5f to Color.White, rw to cellColor(s, r))) {
                drawArc(
                    color = col, startAngle = -90f + s * sweep, sweepAngle = sweep, useCenter = false,
                    topLeft = Offset(center.x - mid, center.y - mid), size = Size(mid * 2, mid * 2),
                    style = Stroke(width = w, cap = StrokeCap.Butt),
                )
            }
        }
        drawCircle(Color.White, radius = inner * 0.92f, center = center)
        drawCircle(current, radius = inner * 0.55f, center = center)
    }
}

val InterFont = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.inter_regular, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(R.font.inter_medium, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(R.font.inter_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(R.font.inter_bold, androidx.compose.ui.text.font.FontWeight.Bold),
    androidx.compose.ui.text.font.Font(R.font.inter_extrabold, androidx.compose.ui.text.font.FontWeight.ExtraBold),
)

/** Sonidos: 8 melodias sintetizadas + archivos de audio elegidos por el usuario. */
object Sfx {
    val NAMES = listOf("Ding", "Pop", "Arpa", "Campana", "Magia", "Láser", "Fanfarria", "Victoria", "Aplauso")
    @Volatile var lastWinAt = 0L
    const val DEFAULT_ADD = "tone:0"
    const val DEFAULT_WIN = "tone:6"
    const val DEFAULT_SHUTOUT = "tone:7"

    // (frecuencia inicial, frecuencia final, milisegundos)
    private val MEL: List<List<Triple<Double, Double, Int>>> = listOf(
        listOf(Triple(1046.5, 1046.5, 240)),
        listOf(Triple(440.0, 440.0, 50), Triple(880.0, 880.0, 110)),
        listOf(Triple(523.25, 523.25, 90), Triple(659.25, 659.25, 90), Triple(783.99, 783.99, 90), Triple(1046.5, 1046.5, 220)),
        listOf(Triple(880.0, 880.0, 650)),
        listOf(Triple(783.99, 783.99, 70), Triple(987.77, 987.77, 70), Triple(1174.7, 1174.7, 70), Triple(1568.0, 1568.0, 320)),
        listOf(Triple(1800.0, 300.0, 260)),
        listOf(Triple(523.25, 523.25, 110), Triple(523.25, 523.25, 110), Triple(523.25, 523.25, 110), Triple(659.25, 659.25, 260), Triple(783.99, 783.99, 480)),
        listOf(Triple(523.25, 523.25, 100), Triple(659.25, 659.25, 100), Triple(783.99, 783.99, 100), Triple(1046.5, 1046.5, 100), Triple(783.99, 783.99, 90), Triple(1046.5, 1046.5, 620)),
    )
    private const val RATE = 22050
    private val cache = HashMap<Int, ShortArray>()
    private var last: android.media.AudioTrack? = null
    private var mp: android.media.MediaPlayer? = null

    private fun applause(): ShortArray {
        val n = (RATE * 2.4).toInt()
        val buf = FloatArray(n)
        val rnd = java.util.Random(5)
        val burst = (RATE * 0.035).toInt()
        for (c in 0 until 190) {
            var t0 = rnd.nextDouble() * 2.2
            val env = Math.sin(Math.PI * t0 / 2.2)
            if (rnd.nextDouble() > 0.25 + 0.75 * env) continue
            val st = (t0 * RATE).toInt()
            val amp = 0.25f + rnd.nextFloat() * 0.5f
            for (k in 0 until burst) {
                if (st + k >= n) break
                buf[st + k] += ((rnd.nextFloat() * 2f - 1f) * amp * Math.exp(-k / (RATE * 0.009)).toFloat())
            }
        }
        return ShortArray(n) { (buf[it].coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.7f).toInt().toShort() }
    }

    private fun synth(i: Int): ShortArray = cache.getOrPut(i) {
        if (i >= MEL.size) return@getOrPut applause()
        val out = ArrayList<Short>()
        var phase = 0.0
        for ((f0, f1, ms) in MEL[i]) {
            val n = RATE * ms / 1000
            for (k in 0 until n) {
                val p = k.toDouble() / n
                val f = f0 + (f1 - f0) * p
                phase += 2 * Math.PI * f / RATE
                val env = (if (k < 110) k / 110.0 else 1.0) * Math.exp(-3.2 * p)
                val v = (Math.sin(phase) + 0.3 * Math.sin(2 * phase)) * env * 0.55
                out.add((v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort())
            }
        }
        out.toShortArray()
    }

    private fun playTone(i: Int) {
        try {
            val data = synth(i.coerceIn(0, MEL.size))
            last?.release()
            val tr = android.media.AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_GAME)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    android.media.AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                .build()
            tr.write(data, 0, data.size)
            tr.play()
            last = tr
        } catch (_: Throwable) {
        }
    }

    private fun playFile(path: String) {
        try {
            mp?.release()
            val m = android.media.MediaPlayer()
            m.setDataSource(path)
            m.prepare()
            m.setOnCompletionListener { it.release(); if (mp === it) mp = null }
            m.start()
            mp = m
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try { if (mp === m) { m.release(); mp = null } } catch (_: Throwable) {}
            }, 8000)
        } catch (_: Throwable) {
        }
    }

    /** spec: "off", "tone:N" o "file:/ruta". */
    fun play(spec: String) {
        if (spec.startsWith("tone:") && spec.removePrefix("tone:").toIntOrNull() in listOf(6, 7, 8)) lastWinAt = System.currentTimeMillis()
        when {
            spec.startsWith("tone:") -> playTone(spec.removePrefix("tone:").toIntOrNull() ?: 0)
            spec.startsWith("file:") -> playFile(spec.removePrefix("file:"))
        }
    }

    fun undo() = playTone(1)

    fun spec(s: GameState, playerId: String, event: String): String =
        s.teamSounds["$playerId:$event"] ?: when (event) {
            "win" -> listOf("tone:6", "tone:7", "tone:8", "tone:4")[((playerId.removePrefix("p").toIntOrNull() ?: 1) - 1).coerceAtLeast(0) % 4]
            "shutout" -> DEFAULT_SHUTOUT
            else -> DEFAULT_ADD
        }

    fun label(spec: String, t: Str, s: GameState? = null): String = when {
        spec.startsWith("file:") -> s?.customSounds?.firstOrNull { "file:" + it.path == spec }?.name ?: t["sndMine"]
        spec == "off" -> t["sndOff"]
        spec.startsWith("tone:") -> NAMES.getOrElse(spec.removePrefix("tone:").toIntOrNull() ?: 0) { "Ding" }
        spec.startsWith("file:") -> t["sndMine"]
        else -> spec
    }
}

/** Barra de desplazamiento visible (para listas con scroll normal). */
fun Modifier.scrollbar(state: androidx.compose.foundation.ScrollState): Modifier = composed {
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (state.isScrollInProgress) 0.9f else 0.45f, androidx.compose.animation.core.tween(300), label = "barra",
    )
    this.drawWithContent {
        drawContent()
        val max = state.maxValue
        if (max > 0) {
            val h = size.height
            val thumb = (h * h / (h + max)).coerceAtLeast(40f)
            val y = (h - thumb) * state.value / max
            drawRoundRect(
                Color(0xFF22C55E).copy(alpha = alpha), Offset(size.width - 7.dp.toPx(), y), Size(5.dp.toPx(), thumb),
                androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            )
        }
    }
}

/** Barra de desplazamiento para LazyColumn. */
fun Modifier.scrollbar(state: androidx.compose.foundation.lazy.LazyListState): Modifier = composed {
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (state.isScrollInProgress) 0.9f else 0.45f, androidx.compose.animation.core.tween(300), label = "barraL",
    )
    this.drawWithContent {
        drawContent()
        val info = state.layoutInfo
        val total = info.totalItemsCount
        val vis = info.visibleItemsInfo
        if (total > 0 && vis.isNotEmpty()) {
            val h = size.height
            val avg = vis.sumOf { it.size }.toFloat() / vis.size
            val contentH = avg * total
            val first = vis.first()
            val scrolled = first.index * avg - first.offset
            if (contentH > h + 1) {
                val thumb = (h * h / contentH).coerceIn(40f, h)
                val y = ((h - thumb) * (scrolled / (contentH - h).coerceAtLeast(1f))).coerceIn(0f, h - thumb)
                drawRoundRect(
                    Color(0xFF22C55E).copy(alpha = alpha), Offset(size.width - 7.dp.toPx(), y), Size(5.dp.toPx(), thumb),
                    androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                )
            }
        }
    }
}

@Volatile var tapSoundOn: Boolean = true

/** Sonido corto de ficha de domino al tocar botones. */
object TileSound {
    private const val RATE = 22050
    private val data: ShortArray by lazy {
        val n = RATE * 85 / 1000
        val rnd = java.util.Random(11)
        ShortArray(n) { k ->
            val t = k.toDouble() / RATE
            val body = Math.sin(2 * Math.PI * 190 * t) * Math.exp(-t * 55) + 0.6 * Math.sin(2 * Math.PI * 410 * t) * Math.exp(-t * 90)
            val click = (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 420)
            ((body * 0.5 + click * 0.7) * Short.MAX_VALUE * 0.6).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
    private var last: android.media.AudioTrack? = null

    fun clack() {
        try {
            last?.release()
            val tr = android.media.AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_GAME)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    android.media.AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                .build()
            tr.write(data, 0, data.size)
            tr.play()
            last = tr
        } catch (_: Throwable) {}
    }
}

object Perf {
    var low by androidx.compose.runtime.mutableStateOf(false)
}
