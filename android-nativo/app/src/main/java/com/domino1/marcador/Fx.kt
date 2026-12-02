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

object Sfx {
    private var tg: android.media.ToneGenerator? = null
    private fun gen(): android.media.ToneGenerator? {
        if (tg == null) tg = try { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 60) } catch (e: Throwable) { null }
        return tg
    }
    fun add() { try { gen()?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 90) } catch (_: Throwable) {} }
    fun win() { try { gen()?.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 350) } catch (_: Throwable) {} }
    fun undo() { try { gen()?.startTone(android.media.ToneGenerator.TONE_PROP_NACK, 120) } catch (_: Throwable) {} }
}
