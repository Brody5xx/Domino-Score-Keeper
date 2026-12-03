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
}

/** Fondo del vaso: el liquido se mueve dentro del vaso (el vidrio queda quieto) y si lo sacudes mucho se derrama un poco. */
@Composable
fun SloshBg() {
    val ctx = LocalContext.current
    val bmp = ImageBitmap_res()
    val sim = remember { SloshSim() }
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
                val target = (-tiltX[0] / 9.81f * 16f).coerceIn(-11f, 11f) + sin(s.t * 1.3f) * 0.4f
                s.av += -kx * 9f
                s.lv += ky * 14f
                s.xv += -kx * 30f
                s.ampv += abs(kx) * 18f + abs(ky) * 10f
                s.av += (-34f * (s.ang - target) - 2.4f * s.av) * dt
                s.ang = (s.ang + s.av * dt).coerceIn(-15f, 15f)
                s.lv += (-30f * s.lvl - 3f * s.lv) * dt
                s.lvl = (s.lvl + s.lv * dt).coerceIn(-22f, 22f)
                s.xv += (-26f * s.tx - 2.8f * s.xv) * dt
                s.tx = (s.tx + s.xv * dt).coerceIn(-34f, 34f)
                s.ampv += (-22f * s.amp - 2.2f * s.ampv) * dt
                s.amp = (s.amp + s.ampv * dt).coerceIn(-26f, 26f)
                s.phase += dt * 7f
                // derrame cuando se sacude fuerte
                val energy = abs(s.av) * 1.6f + abs(s.amp) + abs(s.lv) * 0.5f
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
            val u = bw * sc / 1080f // escala de "pixeles de diseno"
            // paredes interiores del vaso (inclinadas un poco hacia abajo)
            fun left(fy: Float) = 0.108f + (fy - 0.5f) * 0.02f
            fun right(fy: Float) = 0.925f - (fy - 0.5f) * 0.06f
            val topY = 0.50f
            val botY = 0.745f
            val cx = 0.5f
            val tan = kotlin.math.tan(Math.toRadians(s.ang.toDouble())).toFloat()
            fun surf(fx: Float): Float {
                val w = (fx - cx)
                val ripple = s.amp * sin((w * 9f + s.phase).toDouble()).toFloat() * (1f - abs(w) * 0.8f)
                return topY + (s.lvl * u + tan * w * 1080f * u + ripple * u) / (bh * sc)
            }
            // 1) interior oscuro (tapa el liquido original)
            val dark = Path().apply {
                moveTo(px(left(0.47f)), py(0.47f)); lineTo(px(right(0.47f)), py(0.47f))
                lineTo(px(right(botY)), py(botY)); lineTo(px(left(botY)), py(botY)); close()
            }
            clipPath(dark) {
                drawRect(Color(0xFF050302), topLeft = Offset(px(0f), py(0.45f)), size = androidx.compose.ui.geometry.Size(bw * sc, (botY - 0.45f) * bh * sc))
            }
            // 2) liquido con superficie inclinada/ondulada
            val n = 28
            val poly = Path()
            for (i in 0..n) {
                val fx = left(topY) + (right(topY) - left(topY)) * i / n
                val y = surf(fx).coerceIn(0.43f, 0.70f)
                if (i == 0) poly.moveTo(px(fx), py(y)) else poly.lineTo(px(fx), py(y))
            }
            poly.lineTo(px(right(botY)), py(botY)); poly.lineTo(px(left(botY)), py(botY)); poly.close()
            clipPath(poly) {
                // relleno hacia arriba con la franja de liquido
                drawImage(
                    bmp, srcOffset = IntOffset(0, (0.53f * bh).toInt()), srcSize = IntSize(bw.toInt(), (0.04f * bh).toInt()),
                    dstOffset = IntOffset(px(0f).toInt(), py(0.40f).toInt()), dstSize = IntSize((bw * sc).toInt(), ((0.57f - 0.40f) * bh * sc).toInt()),
                )
                // cuerpo con hielos (se desplaza)
                val srcTop = (0.53f * bh).toInt()
                val srcH = (0.235f * bh).toInt()
                drawImage(
                    bmp, srcOffset = IntOffset(0, srcTop), srcSize = IntSize(bw.toInt(), srcH),
                    dstOffset = IntOffset((px(0f) + s.tx * u).toInt(), (py(0.53f) + s.lvl * u * 0.5f).toInt()),
                    dstSize = IntSize((bw * sc).toInt(), (srcH * sc).toInt()),
                )
            }
            // 3) brillo de la superficie
            val line = Path()
            for (i in 0..n) {
                val fx = left(topY) + (right(topY) - left(topY)) * i / n
                val y = surf(fx).coerceIn(0.43f, 0.70f)
                if (i == 0) line.moveTo(px(fx), py(y)) else line.lineTo(px(fx), py(y))
            }
            drawPath(line, Color(0x66FFB45A), style = Stroke(width = 9f * u))
            drawPath(line, Color(0xCCFFD9A0), style = Stroke(width = 3f * u))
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
