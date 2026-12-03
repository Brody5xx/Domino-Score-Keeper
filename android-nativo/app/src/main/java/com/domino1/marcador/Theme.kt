package com.domino1.marcador

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

class Palette(
    val bg: Color, val card: Color, val surface: Color, val border: Color, val input: Color,
    val primary: Color, val muted: Color = Color(0xFF888899),
    val fg: Color = Color(0xFFFFFFFF), val light: Boolean = false,
)

val PALETTES: Map<String, Palette> = linkedMapOf(
    "classic" to Palette(Color(0xFF0F0F14), Color(0xFF1C1C26), Color(0xFF16161E), Color(0xFF2A2A38), Color(0xFF2A2A38), Color(0xFF22C55E)),
    "amoled" to Palette(Color(0xFF000000), Color(0xFF121212), Color(0xFF0A0A0A), Color(0xFF242424), Color(0xFF242424), Color(0xFF22C55E)),
    "midnight" to Palette(Color(0xFF0A1020), Color(0xFF141C33), Color(0xFF0F1629), Color(0xFF232D4D), Color(0xFF232D4D), Color(0xFF38BDF8), Color(0xFF8892B0)),
    "neon" to Palette(Color(0xFF0B0612), Color(0xFF1A1028), Color(0xFF140C20), Color(0xFF2E1B47), Color(0xFF2E1B47), Color(0xFFE879F9), Color(0xFF9A8AB0)),
    "forest" to Palette(Color(0xFF08140D), Color(0xFF12251A), Color(0xFF0E1D14), Color(0xFF1E3A2A), Color(0xFF1E3A2A), Color(0xFF4ADE80), Color(0xFF7FA08C)),
    "light" to Palette(Color(0xFFF4F5F7), Color(0xFFFFFFFF), Color(0xFFEDEFF3), Color(0xFFD5D9E0), Color(0xFFE6E9EF), Color(0xFF16A34A), Color(0xFF6B7280), Color(0xFF111827), true),
    "sunset" to Palette(Color(0xFF140A0A), Color(0xFF261414), Color(0xFF1D0F0F), Color(0xFF3F2222), Color(0xFF3F2222), Color(0xFFFB923C), Color(0xFFA08888)),
)

object C {
    var pal by androidx.compose.runtime.mutableStateOf(PALETTES.getValue("classic"))
    val bg get() = pal.bg
    val card get() = pal.card
    val surface get() = pal.surface
    val fg get() = pal.fg
    val muted get() = pal.muted
    val border get() = pal.border
    val input get() = pal.input
    val primary get() = pal.primary
    val destructive = Color(0xFFEF4444)
}

fun parseColor(hex: String): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF3B82F6)
    }

private data class Tile(val x: Float, val y: Float, val rot: Float, val a: Int, val b: Int, val scale: Float = 1f)

private val SCATTER = listOf(
    Tile(0.10f, 0.05f, -20f, 3, 5), Tile(0.78f, 0.04f, 15f, 6, 2), Tile(0.45f, 0.14f, 70f, 1, 4),
    Tile(0.92f, 0.22f, -50f, 5, 5), Tile(0.05f, 0.30f, 40f, 2, 6), Tile(0.55f, 0.38f, -15f, 4, 1),
    Tile(0.88f, 0.48f, 30f, 3, 3), Tile(0.15f, 0.56f, -60f, 6, 0), Tile(0.60f, 0.62f, 55f, 2, 5),
    Tile(0.95f, 0.72f, -25f, 1, 1), Tile(0.30f, 0.78f, 20f, 4, 6), Tile(0.75f, 0.88f, -40f, 5, 3),
    Tile(0.08f, 0.92f, 10f, 0, 2),
)

private val DIAGONAL = (0 until 16).map { i ->
    Tile(((i * 0.29f) % 1.15f) - 0.05f, 0.02f + i * 0.062f, -35f, i % 7, (i + 3) % 7)
}

private val GRID = (0 until 7).flatMap { r ->
    (0 until 4).map { c ->
        Tile(0.10f + c * 0.27f + if (r % 2 == 1) 0.13f else 0f, 0.05f + r * 0.14f, if ((r + c) % 2 == 0) 0f else 90f, (r + c) % 7, (r * 2 + c) % 7)
    }
}

private val RADIAL: List<Tile> = listOf(0.18f to 6, 0.34f to 11, 0.50f to 16).flatMap { (radius, n) ->
    (0 until n).map { i ->
        val ang = (i.toFloat() / n) * 6.2831855f
        Tile(
            0.5f + radius * cos(ang), 0.5f + radius * 1.15f * sin(ang),
            Math.toDegrees(ang.toDouble()).toFloat() + 90f, (i + 1) % 7, (i * 3) % 7, 0.8f,
        )
    }
}

private val GIANT = listOf(
    Tile(0.25f, 0.18f, -25f, 6, 4, 2.4f), Tile(0.80f, 0.52f, 30f, 5, 2, 2.4f), Tile(0.25f, 0.88f, -35f, 3, 6, 2.4f),
)

private val PIPS: Map<Int, List<Pair<Float, Float>>> = mapOf(
    0 to emptyList(),
    1 to listOf(0.5f to 0.5f),
    2 to listOf(0.25f to 0.25f, 0.75f to 0.75f),
    3 to listOf(0.25f to 0.25f, 0.5f to 0.5f, 0.75f to 0.75f),
    4 to listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.25f to 0.75f, 0.75f to 0.75f),
    5 to listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.5f to 0.5f, 0.25f to 0.75f, 0.75f to 0.75f),
    6 to listOf(0.25f to 0.2f, 0.75f to 0.2f, 0.25f to 0.5f, 0.75f to 0.5f, 0.25f to 0.8f, 0.75f to 0.8f),
)

/** Fondo: fichas de domino muy suaves (varios estilos) o la foto del usuario. */
@Composable
fun DominoBackground(theme: String, photoPath: String?, fit: String = "fill", modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier = modifier) {
        if (theme == "custom" && photoPath != null && photoPath.endsWith(".mp4") && java.io.File(photoPath).exists()) {
            VideoBg(photoPath, fit)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
            return@Box
        }
        if (theme == "custom" && photoPath != null) {
            val bmp by produceState<android.graphics.Bitmap?>(null, photoPath) {
                value = withContext(Dispatchers.IO) {
                    try {
                        val o = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(photoPath, o)
                    } catch (_: Throwable) {
                        null
                    }
                }
            }
            val b = bmp
            if (b != null) {
                Image(
                    bitmap = b.asImageBitmap(), contentDescription = null,
                    contentScale = if (fit == "fit") ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                return@Box
            }
        }
        if (theme == "mesa") {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.bg_mesa), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
            if (!Perf.low) AnimatedBg("embers")
            return@Box
        }
        if (theme == "aurora" || theme == "stars" || theme == "embers") {
            AnimatedBg(theme)
            return@Box
        }
        val tiles = when (theme) {
            "diagonal" -> DIAGONAL
            "grid" -> GRID
            "radial" -> RADIAL
            "giant" -> GIANT
            else -> SCATTER
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val line = (if (C.pal.light) Color.Black else Color.White).copy(alpha = 0.07f)
            for (t in tiles) {
                val tw = size.width * 0.24f * t.scale
                val th = tw * 0.5f
                val cx = size.width * t.x
                val cy = size.height * t.y
                val sw = 3f * t.scale.coerceAtMost(1.6f)
                rotate(degrees = t.rot, pivot = Offset(cx, cy)) {
                    val left = cx - tw / 2
                    val top = cy - th / 2
                    drawRoundRect(
                        color = line, topLeft = Offset(left, top), size = Size(tw, th),
                        cornerRadius = CornerRadius(th * 0.18f), style = Stroke(width = sw),
                    )
                    drawLine(line, Offset(cx, top), Offset(cx, top + th), strokeWidth = sw)
                    for ((half, value) in listOf(0 to t.a, 1 to t.b)) {
                        val hx = left + half * (tw / 2)
                        for ((px, py) in PIPS[value] ?: emptyList()) {
                            drawCircle(line, radius = th * 0.07f, center = Offset(hx + px * tw / 2, top + py * th))
                        }
                    }
                }
            }
        }
    }
}


/** Video de fondo: se repite, sin sonido, recortado para llenar la pantalla (cualquier tamano). */
@Composable
private fun VideoBg(path: String, fit: String) {
    val mode = androidx.compose.runtime.remember(path) { arrayOf(fit) }
    val recrop = androidx.compose.runtime.remember(path) { arrayOfNulls<() -> Unit>(1) }
    mode[0] = fit
    androidx.compose.runtime.SideEffect { recrop[0]?.invoke() }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val holder = androidx.compose.runtime.remember(path) { arrayOfNulls<android.media.MediaPlayer>(1) }
    val vsize = androidx.compose.runtime.remember(path) { intArrayOf(0, 0) }
    val fixed = androidx.compose.runtime.remember(path) { booleanArrayOf(false) }
    androidx.compose.runtime.DisposableEffect(lifecycle, path) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            try {
                if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) holder[0]?.pause()
                if (e == androidx.lifecycle.Lifecycle.Event.ON_START) holder[0]?.start()
            } catch (_: Throwable) {}
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            try { holder[0]?.release() } catch (_: Throwable) {}
            holder[0] = null
        }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            val tv = android.view.TextureView(c)
            fun crop() {
                val w = tv.width.toFloat(); val h = tv.height.toFloat()
                val vw = vsize[0].toFloat(); val vh = vsize[1].toFloat()
                if (w <= 0f || h <= 0f || vw <= 0f || vh <= 0f) return
                val rot = mode[0] == "rotate"
                val dw = if (rot) vh else vw
                val dh = if (rot) vw else vh
                val sc = if (mode[0] == "fit") minOf(w / dw, h / dh) else maxOf(w / dw, h / dh)
                val m = android.graphics.Matrix()
                m.setScale(vw * sc / w, vh * sc / h, w / 2f, h / 2f)
                if (rot) m.postRotate(90f, w / 2f, h / 2f)
                tv.setTransform(m)
            }
            recrop[0] = { crop() }
            tv.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                    try {
                        try {
                            val r = android.media.MediaMetadataRetriever()
                            r.setDataSource(path)
                            val rw = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                            val rh = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                            val rot = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                            r.release()
                            if (rw > 0 && rh > 0) {
                                if (rot == 90 || rot == 270) { vsize[0] = rh; vsize[1] = rw } else { vsize[0] = rw; vsize[1] = rh }
                                fixed[0] = true
                                crop()
                            }
                        } catch (_: Throwable) {}
                        val mp = android.media.MediaPlayer()
                        mp.setDataSource(path)
                        mp.setSurface(android.view.Surface(st))
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                        mp.setOnVideoSizeChangedListener { _, vw, vh -> if (!fixed[0]) { vsize[0] = vw; vsize[1] = vh }; crop() }
                        mp.setOnPreparedListener { it.start() }
                        mp.setOnErrorListener { _, _, _ -> true }
                        mp.prepareAsync()
                        holder[0] = mp
                    } catch (_: Throwable) {}
                }
                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) { crop() }
                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                    try { holder[0]?.release() } catch (_: Throwable) {}
                    holder[0] = null
                    return true
                }
                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
            }
            tv
        },
    )
}

@Composable
private fun AnimatedBg(kind: String) {
    if (Perf.low) {
        BgCanvas(kind, 0.3f)
    } else {
        val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "bg")
        val t by tr.animateFloat(
            0f, 1f,
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(20000, easing = androidx.compose.animation.core.LinearEasing)),
            label = "bgt",
        )
        BgCanvas(kind, t)
    }
}

@Composable
private fun BgCanvas(kind: String, t: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val twoPi = (2 * Math.PI).toFloat()
        when (kind) {
            "aurora" -> {
                val cols = listOf(Color(0xFF22C55E), Color(0xFF3B82F6), Color(0xFFA855F7))
                cols.forEachIndexed { i, c ->
                    val ph = t * twoPi + i * 2.1f
                    val cx = w * (0.5f + 0.35f * kotlin.math.sin(ph))
                    val cy = h * (0.25f + 0.2f * i + 0.08f * kotlin.math.cos(ph * 1.3f))
                    drawCircle(
                        brush = androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.copy(alpha = 0.32f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.7f),
                        radius = w * 0.7f, center = Offset(cx, cy),
                    )
                }
            }
            "stars" -> {
                for (i in 0 until 70) {
                    val x = ((i * 7919) % 1000) / 1000f
                    val y = ((i * 6007) % 1000) / 1000f
                    val tw = 0.35f + 0.65f * (0.5f + 0.5f * kotlin.math.sin(t * twoPi * (1 + i % 3) + i))
                    drawCircle(Color.White.copy(alpha = 0.55f * tw), radius = (1.2f + (i % 4) * 0.7f), center = Offset(x * w, y * h))
                }
            }
            else -> {
                for (i in 0 until 40) {
                    val x = ((i * 7919) % 1000) / 1000f + 0.03f * kotlin.math.sin(t * twoPi * 2 + i)
                    val prog = (t * (1 + i % 3) + (i * 0.137f)) % 1f
                    val y = 1f - prog
                    val warm = if (i % 2 == 0) Color(0xFFF97316) else Color(0xFFFBBF24)
                    drawCircle(warm.copy(alpha = 0.65f * (1f - prog)), radius = 2f + (i % 4), center = Offset(x * w, y * h))
                }
            }
        }
    }
}
