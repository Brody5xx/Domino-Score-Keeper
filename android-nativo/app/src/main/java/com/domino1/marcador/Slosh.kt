package com.domino1.marcador

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private class SloshSim {
    var ang = 0f      // inclinacion de la superficie (grados)
    var lvl = 0f      // sube/baja del nivel (px)
    var amp = 0f      // ondas en la superficie (px)
    var phase = 0f
    var tx = 0f       // el hielo se desplaza (px)
    var puddle = 0f   // liquido derramado (0..1)
    // gotas: x, y, vx, vy, vida, radio
    val d = FloatArray(6 * 36)
    var av = 0f; var lv = 0f; var xv = 0f; var ampv = 0f
    var t = 0f
    var side = 1f
    var cool = 0f
    val h = FloatArray(HN)   // altura de la superficie (campo de ondas)
    val hv = FloatArray(HN)
    var lost = 0f            // liquido que se salio (px)
    // hielos: desplazamiento x,y (px) y giro (grados)
    val ix = FloatArray(3); val ixv = FloatArray(3)
    val iy = FloatArray(3); val iyv = FloatArray(3)
    val ir = FloatArray(3); val irv = FloatArray(3)
}

private val ICE_CX = floatArrayOf(0.36f, 0.645f, 0.865f)
private val ICE_CY = floatArrayOf(0.655f, 0.685f, 0.645f)
private val ICE_R = floatArrayOf(0.17f, 0.16f, 0.075f)

private const val HN = 40

/** Fondo del vaso: el liquido se mueve dentro del vaso (el vidrio queda quieto) y si lo sacudes mucho se derrama un poco. */
@Composable
fun SloshBg() {
    val ctx = LocalContext.current
    val bmp = ImageBitmap_res()
    val sim = remember { SloshSim() }
    val shaderPaint = remember(bmp) { androidx.compose.ui.graphics.Paint().apply { shader = androidx.compose.ui.graphics.ImageShader(bmp) } }
    var tick by remember { mutableIntStateOf(0) }
    val tiltX = remember { floatArrayOf(0f) }
    val kick = remember { floatArrayOf(0f, 0f) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var px = 0f
        var py = 0f
        var first = true
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = e.values[0]
                val y = e.values[1]
                if (first) { px = x; py = y; first = false }
                tiltX[0] = x
                kick[0] += (x - px)
                kick[1] += (y - py)
                px = x
                py = y
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null && !Perf.low) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(l) }
    }

    val bw0 = bmp.width.toFloat()
    val bh0 = bmp.height.toFloat()
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (Perf.low) return@withFrameNanos
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = now
                val s = sim
                s.t += dt
                val kx = kick[0]; val ky = kick[1]
                kick[0] = 0f; kick[1] = 0f
                val tn = (-tiltX[0] / 9.81f * 0.8f).coerceIn(-1.1f, 1.1f)
                s.lv += ky * 14f
                s.xv += -kx * 20f
                for (i in 0 until HN) s.hv[i] += -kx * 38f * ((i.toFloat() / (HN - 1)) - 0.5f) * 2f
                val sub = 2
                val dtt = dt / sub
                for (q in 0 until sub) {
                    var mean = 0f
                    for (i in 0 until HN) {
                        val l = s.h[if (i == 0) 0 else i - 1]
                        val r = s.h[if (i == HN - 1) HN - 1 else i + 1]
                        val tg = tn * ((i.toFloat() / (HN - 1)) - 0.5f) * 800f
                        s.hv[i] += (110f * (l + r - 2f * s.h[i]) - 5f * (s.h[i] - tg) - 2.4f * s.hv[i]) * dtt
                    }
                    for (i in 0 until HN) {
                        s.h[i] = (s.h[i] + s.hv[i] * dtt).coerceIn(-250f, 250f)
                        mean += s.h[i] - tn * ((i.toFloat() / (HN - 1)) - 0.5f) * 800f
                    }
                    mean /= HN
                    for (i in 0 until HN) s.h[i] -= mean * 0.5f
                }
                s.lv += (-10f * s.lvl - 2.4f * s.lv) * dt
                s.lvl = (s.lvl + s.lv * dt).coerceIn(-18f, 18f)
                s.xv += (-9f * s.tx - 2.4f * s.xv) * dt
                s.tx = (s.tx + s.xv * dt).coerceIn(-30f, 30f)
                var mh = 0f
                for (i in 0 until HN) mh = max(mh, abs(s.hv[i]))
                // hielos: flotan, se balancean solos y se mueven con el vaso
                val tw = tiltX[0] / 9.81f
                for (k in 0 until 3) {
                    val tgx = (tw * (95f + 15f * k)).coerceIn(-36f, 36f) + sin(s.t * 0.45f + k * 1.3f) * 9f
                    val tgy = sin(s.t * 0.9f + k * 2.1f) * 7f - s.h[(HN * (0.25f + 0.25f * k)).toInt().coerceIn(0, HN - 1)] * 0.18f
                    val tgr = sin(s.t * 0.6f + k * 1.7f) * 3f - tw * 6f
                    s.ixv[k] += -kx * (15f - 2f * k)
                    s.iyv[k] += ky * 9f
                    s.irv[k] += -kx * 3f
                    if (Random.nextFloat() < dt * 0.3f) { s.ixv[k] += (Random.nextFloat() - 0.5f) * 60f; s.irv[k] += (Random.nextFloat() - 0.5f) * 16f }
                    s.ixv[k] += (-7f * (s.ix[k] - tgx) - 2.0f * s.ixv[k]) * dt
                    s.iyv[k] += (-8f * (s.iy[k] - tgy) - 2.2f * s.iyv[k]) * dt
                    s.irv[k] += (-10f * (s.ir[k] - tgr) - 2.4f * s.irv[k]) * dt
                    s.ix[k] = (s.ix[k] + s.ixv[k] * dt).coerceIn(-40f, 40f)
                    s.iy[k] = (s.iy[k] + s.iyv[k] * dt).coerceIn(-24f, 24f)
                    s.ir[k] = (s.ir[k] + s.irv[k] * dt).coerceIn(-9f, 9f)
                }
                // derrame: si el liquido se amontona contra una pared por una sacudida fuerte, se sale por el borde
                s.cool -= dt
                s.lost = max(0f, s.lost - dt * 0.5f)
                val crestR = -s.h[HN - 2]
                val crestL = -s.h[1]
                val crest = max(crestR, crestL)
                if (crest > 165f && s.lost < 28f && s.cool <= 0f) {
                    val right = crestR > crestL
                    val n = (((crest - 165f) / 35f).toInt() + 1).coerceAtMost(3)
                    s.cool = 0.025f
                    val ySp = 0.505f - crest * (bw0 / 1080f) / bh0 * 0.8f
                    for (q in 0 until n) for (i in 0 until 36) {
                        val o = i * 6
                        if (s.d[o + 4] <= 0f) {
                            s.d[o] = if (right) 0.94f else 0.095f
                            s.d[o + 1] = ySp
                            s.d[o + 2] = (if (right) 1f else -1f) * (0.10f + Random.nextFloat() * 0.22f)
                            s.d[o + 3] = -(0.55f + Random.nextFloat() * 0.25f)
                            s.d[o + 4] = 1f
                            s.d[o + 5] = 2.5f + Random.nextFloat() * 6f
                            s.lost = min(30f, s.lost + 0.5f)
                            break
                        }
                    }
                }
                s.puddle = max(0f, s.puddle - dt * 0.02f)
                for (i in 0 until 36) {
                    val o = i * 6
                    if (s.d[o + 4] > 0f) {
                        s.d[o + 3] += 2.4f * dt
                        s.d[o] += s.d[o + 2] * dt
                        s.d[o + 1] += s.d[o + 3] * dt
                        if (s.d[o + 1] > 0.80f) { s.d[o + 4] = 0f; s.puddle = min(1f, s.puddle + 0.012f) }
                    }
                }
                tick++
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.bg_mesa), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        if (!Perf.low) Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") tick
            val s = sim
            val bw = bmp.width.toFloat(); val bh = bmp.height.toFloat()
            val sc = max(size.width / bw, size.height / bh)
            val ox = (size.width - bw * sc) / 2f
            val oy = (size.height - bh * sc) / 2f
            fun px(fx: Float) = ox + fx * bw * sc
            fun py(fy: Float) = oy + fy * bh * sc
            val u = bw * sc / 1080f
            val Y0 = 0.505f
            val YB = 0.768f
            val u0 = bw / 1080f
            fun dispAt(fx: Float, fy: Float): Pair<Float, Float> {
                val p = ((fx - 0.165f) / (0.905f - 0.165f)).coerceIn(0f, 1f) * (HN - 1)
                val i0 = p.toInt().coerceAtMost(HN - 2)
                val f = p - i0
                val f2 = f * f * (3f - 2f * f)
                val hI = s.h[i0] * (1f - f2) + s.h[i0 + 1] * f2
                val dys = (s.lvl + s.lost + hI) * u0
                val k = ((YB - fy) / (YB - Y0)).coerceIn(0f, 1f)
                val wy = if (fy < Y0) {
                    val k2 = ((fy - 0.40f) / (Y0 - 0.40f)).coerceIn(0f, 1f)
                    k2 * k2 * (3f - 2f * k2)
                } else k * k * (3f - 2f * k) * 0.6f + k * 0.4f
                val el = ((fx - 0.165f) / 0.06f).coerceIn(0f, 1f)
                val er = ((0.905f - fx) / 0.05f).coerceIn(0f, 1f)
                val e0 = minOf(el, er)
                val e = e0 * e0 * (3f - 2f * e0)
                val dy = dys * wy
                var dx = 0f
                var dyi = 0f
                val fb = ((0.762f - fy) / 0.035f).coerceIn(0f, 1f)
                for (kk in 0 until 3) {
                    val ex = fx - ICE_CX[kk]
                    val ey = (fy - ICE_CY[kk]) * bh / bw
                    val d2 = (ex * ex + ey * ey) / (ICE_R[kk] * ICE_R[kk])
                    if (d2 < 4f) {
                        val w = Math.exp((-d2 * 1.3f).toDouble()).toFloat() * fb
                        val th = Math.toRadians(s.ir[kk].toDouble()).toFloat()
                        dx += (s.ix[kk] - th * ey * 1080f) * w
                        dyi += (s.iy[kk] + th * ex * 1080f) * w
                    }
                }
                return Pair(dx * u0 * e, dy + dyi * u0)
            }
            val xs = ArrayList<Float>()
            val cols = 46
            for (i in 0..cols) xs.add(0.105f + (0.962f - 0.105f) * i / cols)
            val ys = ArrayList<Float>()
            var yv = 0.30f
            while (yv < 0.485f) { ys.add(yv); yv += 0.02f }
            while (yv < 0.56f) { ys.add(yv); yv += 0.004f }
            while (yv < 0.775f) { ys.add(yv); yv += 0.012f }
            ys.add(0.775f)
            val pos = ArrayList<Offset>(xs.size * ys.size)
            val tex = ArrayList<Offset>(xs.size * ys.size)
            val colr = ArrayList<Color>(xs.size * ys.size)
            for (fyv in ys) for (fxv in xs) {
                val (dx, dy) = dispAt(fxv, fyv)
                val bx = fxv * bw
                val by = fyv * bh
                pos.add(Offset(ox + bx * sc, oy + by * sc))
                tex.add(Offset((bx - dx).coerceIn(0f, bw - 1f), (by - dy).coerceIn(0f, bh - 1f)))
                colr.add(Color.White)
            }
            val idx = ArrayList<Int>()
            val nc = xs.size
            for (j in 0 until ys.size - 1) for (i in 0 until nc - 1) {
                val a0 = j * nc + i
                idx.add(a0); idx.add(a0 + 1); idx.add(a0 + nc)
                idx.add(a0 + 1); idx.add(a0 + nc + 1); idx.add(a0 + nc)
            }
            val clip = Path().apply {
                moveTo(px(0.115f), py(0.31f)); lineTo(px(0.96f), py(0.31f))
                lineTo(px(0.938f), py(0.772f)); lineTo(px(0.12f), py(0.772f)); close()
            }
            clipPath(clip) {
                drawIntoCanvas { cv ->
                    cv.drawVertices(
                        androidx.compose.ui.graphics.Vertices(
                            androidx.compose.ui.graphics.VertexMode.Triangles, pos, tex, colr, idx,
                        ),
                        androidx.compose.ui.graphics.BlendMode.Modulate, shaderPaint,
                    )
                }
            }
            // 4) liquido que se sale por el borde
            for (i in 0 until 36) {
                val o = i * 6
                if (s.d[o + 4] > 0f) {
                    val c = Offset(px(s.d[o]), py(s.d[o + 1]))
                    val r = s.d[o + 5] * u
                    val tail = Offset(c.x - s.d[o + 2] * 0.02f * bw * sc * 4f, c.y - s.d[o + 3] * 0.02f * bh * sc * 4f)
                    drawLine(Color(0xFFB9661F), tail, c, strokeWidth = r * 2f, cap = androidx.compose.ui.graphics.StrokeCap.Round, alpha = 0.92f)
                    drawLine(Color(0xFFFFD9A0), Offset(tail.x - r * 0.3f, tail.y - r * 0.2f), Offset(c.x - r * 0.3f, c.y - r * 0.3f), strokeWidth = r * 0.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round, alpha = 0.55f)
                }
            }
            // 5) charco en la mesa
            if (s.puddle > 0.01f) {
                val p = s.puddle.coerceAtMost(1f)
                val cxp = px(0.5f)
                val cyp = py(0.805f)
                val wp = (0.5f + 0.45f * p) * bw * sc
                val hp = (0.014f + 0.02f * p) * bh * sc
                drawOval(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color(0xCC9A4A14).copy(alpha = 0.75f * p.coerceAtLeast(0.3f)), Color.Transparent),
                        center = Offset(cxp, cyp), radius = wp / 2f,
                    ),
                    topLeft = Offset(cxp - wp / 2f, cyp - hp), size = androidx.compose.ui.geometry.Size(wp, hp * 2f),
                )
                drawOval(Color(0xFFFFD9A0).copy(alpha = 0.18f * p), topLeft = Offset(cxp - wp * 0.25f, cyp - hp * 0.35f), size = androidx.compose.ui.geometry.Size(wp * 0.35f, hp * 0.35f))
            }
        }
    }
}

@Composable
private fun ImageBitmap_res() = ImageBitmap.imageResource(R.drawable.bg_mesa)
