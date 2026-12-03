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
}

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
                val tn = kotlin.math.tan(Math.toRadians((-tiltX[0] / 9.81f * 16f).coerceIn(-11f, 11f).toDouble())).toFloat()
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
                        s.h[i] = (s.h[i] + s.hv[i] * dtt).coerceIn(-62f, 62f)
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
                // derrame cuando se sacude fuerte
                val energy = mh / 3f + abs(s.lv) * 0.5f
                s.cool -= dt
                if (energy > 70f && s.cool <= 0f) {
                    s.cool = 0.07f
                    s.side = -s.side
                    for (i in 0 until 36) {
                        val o = i * 6
                        if (s.d[o + 4] <= 0f) {
                            s.d[o] = if (s.side > 0) 0.9f else 0.12f
                            s.d[o + 1] = 0.40f
                            s.d[o + 2] = s.side * (0.05f + Random.nextFloat() * 0.35f)
                            s.d[o + 3] = -(0.9f + Random.nextFloat() * 0.9f)
                            s.d[o + 4] = 1f
                            s.d[o + 5] = 4f + Random.nextFloat() * 7f
                            break
                        }
                    }
                    s.puddle = (s.puddle + 0.02f).coerceAtMost(1f)
                }
                s.puddle = max(0f, s.puddle - dt * 0.015f)
                for (i in 0 until 36) {
                    val o = i * 6
                    if (s.d[o + 4] > 0f) {
                        s.d[o + 3] += 3.2f * dt
                        s.d[o] += s.d[o + 2] * dt
                        s.d[o + 1] += s.d[o + 3] * dt
                        s.d[o + 4] -= dt * 0.45f
                        if (s.d[o + 1] > 0.80f) s.d[o + 4] = 0f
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
                val dys = (s.lvl + hI) * u0
                val k = ((YB - fy) / (YB - Y0)).coerceIn(0f, 1f)
                val wy = if (fy < Y0) 1f else k * k * (3f - 2f * k) * 0.6f + k * 0.4f
                val el = ((fx - 0.165f) / 0.06f).coerceIn(0f, 1f)
                val er = ((0.905f - fx) / 0.05f).coerceIn(0f, 1f)
                val e0 = minOf(el, er)
                val e = e0 * e0 * (3f - 2f * e0)
                val dy = dys * wy * (0.25f + 0.75f * e)
                val dx = s.tx * u0 * k * ((fy - 0.45f) / 0.1f).coerceIn(0f, 1f) * e
                return Pair(dx, dy)
            }
            val xs = ArrayList<Float>()
            val cols = 44
            for (i in 0..cols) xs.add(0.105f + (0.935f - 0.105f) * i / cols)
            val ys = ArrayList<Float>()
            var yv = 0.44f
            while (yv < 0.485f) { ys.add(yv); yv += 0.015f }
            while (yv < 0.56f) { ys.add(yv); yv += 0.004f }
            while (yv < 0.775f) { ys.add(yv); yv += 0.02f }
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
                moveTo(px(0.115f), py(0.44f)); lineTo(px(0.935f), py(0.44f))
                lineTo(px(0.915f), py(0.772f)); lineTo(px(0.12f), py(0.772f)); close()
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
            // 4) gotas derramadas
            for (i in 0 until 36) {
                val o = i * 6
                val life = s.d[o + 4]
                if (life > 0f) {
                    val c = Offset(px(s.d[o]), py(s.d[o + 1]))
                    val r = s.d[o + 5] * u * (0.6f + 0.4f * life)
                    drawCircle(Color(0xFFC8782A).copy(alpha = life.coerceIn(0f, 1f) * 0.9f), r, c)
                    drawCircle(Color.White.copy(alpha = life.coerceIn(0f, 1f) * 0.6f), r * 0.3f, Offset(c.x - r * 0.3f, c.y - r * 0.3f))
                }
            }
            // 5) charquito en la mesa
            if (s.puddle > 0.01f) {
                drawOval(
                    Color(0xFFB8651E).copy(alpha = 0.55f * s.puddle.coerceAtMost(1f)),
                    topLeft = Offset(px(0.20f), py(0.775f)),
                    size = androidx.compose.ui.geometry.Size((0.62f * bw * sc), 26f * u * (0.5f + s.puddle)),
                )
            }
        }
    }
}

@Composable
private fun ImageBitmap_res() = ImageBitmap.imageResource(R.drawable.bg_mesa)
