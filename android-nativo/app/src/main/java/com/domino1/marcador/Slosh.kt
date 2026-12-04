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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val HN = 40
private const val NB = 4
private const val DN = 70

// Hielos del vaso (poligonos en pixeles de la imagen 810x1755)
private val ICE = arrayOf(
    floatArrayOf(156f, 1182f, 205f, 1110f, 240f, 1046f, 260f, 1042f, 305f, 1085f, 365f, 1145f, 415f, 1192f, 390f, 1235f, 345f, 1250f, 320f, 1270f, 300f, 1300f, 280f, 1330f, 260f, 1342f, 230f, 1290f, 190f, 1245f, 160f, 1200f),
    floatArrayOf(390f, 1265f, 385f, 1235f, 415f, 1185f, 507f, 1122f, 540f, 1085f, 570f, 1060f, 590f, 1095f, 615f, 1150f, 632f, 1190f, 647f, 1235f, 615f, 1265f, 590f, 1290f, 605f, 1330f, 540f, 1345f, 465f, 1342f, 420f, 1337f, 397f, 1315f),
    floatArrayOf(412f, 1015f, 440f, 1015f, 458f, 1110f, 445f, 1150f, 420f, 1150f),
    floatArrayOf(640f, 1110f, 690f, 1100f, 718f, 1150f, 710f, 1205f, 660f, 1215f, 636f, 1170f),
)

private val ICE_X = floatArrayOf(140f, 368f, 397f, 619f)
private val ICE_Y = floatArrayOf(1037f, 1044f, 1001f, 1084f)

private class SloshSim {
    var lvl = 0f
    var lv = 0f
    var lost = 0f
    var t = 0f
    val h = FloatArray(HN)
    val hv = FloatArray(HN)
    val ix = FloatArray(NB); val ixv = FloatArray(NB)
    val iy = FloatArray(NB); val iyv = FloatArray(NB)
    val ir = FloatArray(NB); val irv = FloatArray(NB)
    // chorros por los lados: [0]=izquierda, [1]=derecha
    val inten = FloatArray(2)
    val head = FloatArray(2)
    val tail = FloatArray(2)
    // salpicaduras: x, y, vx, vy, vida, radio
    val d = FloatArray(6 * DN)
    var puddle = 0f
    var flow = 0f
    var pcx = 0.5f
    val dome = FloatArray(2)
    var sway = 0f
}

private fun ptInPoly(x: Float, y: Float, p: FloatArray): Boolean {
    var c = false
    val n = p.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val xi = p[2 * i]; val yi = p[2 * i + 1]; val xj = p[2 * j]; val yj = p[2 * j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
        j = i
    }
    return c
}

private fun distPoly(x: Float, y: Float, p: FloatArray): Float {
    var best = 1e9f
    val n = p.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val ax = p[2 * j]; val ay = p[2 * j + 1]; val bx = p[2 * i]; val by = p[2 * i + 1]
        val dx = bx - ax; val dy = by - ay
        val l2 = dx * dx + dy * dy
        var tt = if (l2 > 0f) ((x - ax) * dx + (y - ay) * dy) / l2 else 0f
        tt = tt.coerceIn(0f, 1f)
        val qx = ax + tt * dx - x; val qy = ay + tt * dy - y
        best = min(best, sqrt(qx * qx + qy * qy))
        j = i
    }
    return best
}

private class Grid(val xs: FloatArray, val ys: FloatArray, val idx: IntArray, val wgt: FloatArray, val cx: FloatArray, val cy: FloatArray)

/** Fondo del vaso: el liquido se mueve y puede rebosar; los hielos flotan como piezas rigidas aparte. */
@Composable
fun SloshBg() {
    val ctx = LocalContext.current
    val bmp = rememberBg()
    val sim = remember { SloshSim() }
    val shaderPaint = remember(bmp) { androidx.compose.ui.graphics.Paint().apply { shader = androidx.compose.ui.graphics.ImageShader(bmp) } }
    var tick by remember { mutableIntStateOf(0) }
    val tiltX = remember { floatArrayOf(0f) }
    val kick = remember { floatArrayOf(0f, 0f) }
    val iceBmp = arrayOf(
        ImageBitmap.imageResource(R.drawable.ice_0), ImageBitmap.imageResource(R.drawable.ice_1),
        ImageBitmap.imageResource(R.drawable.ice_2), ImageBitmap.imageResource(R.drawable.ice_3),
    )
    val bw0 = bmp.width.toFloat()
    val bh0 = bmp.height.toFloat()

    // malla fija y pesos de cada hielo en cada vertice (se calculan una sola vez)
    val grid = remember(bmp) {
        val xl = ArrayList<Float>()
        val cols = 46
        for (i in 0..cols) xl.add(0.105f + (0.962f - 0.105f) * i / cols)
        val yl = ArrayList<Float>()
        var yv = 0.352f
        while (yv < 0.49f) { yl.add(yv); yv += 0.014f }
        while (yv < 0.56f) { yl.add(yv); yv += 0.004f }
        while (yv < 0.775f) { yl.add(yv); yv += 0.008f }
        yl.add(0.775f)
        val nc = xl.size
        val nr = yl.size
        val w = FloatArray(0)
        val ind = IntArray((nr - 1) * (nc - 1) * 6)
        var q = 0
        for (j in 0 until nr - 1) for (i in 0 until nc - 1) {
            val a0 = j * nc + i
            ind[q++] = a0; ind[q++] = a0 + 1; ind[q++] = a0 + nc
            ind[q++] = a0 + 1; ind[q++] = a0 + nc + 1; ind[q++] = a0 + nc
        }
        val cx = FloatArray(NB); val cy = FloatArray(NB)
        for (k in 0 until NB) {
            var sx = 0f; var sy = 0f
            val n = ICE[k].size / 2
            for (p in 0 until n) { sx += ICE[k][2 * p]; sy += ICE[k][2 * p + 1] }
            cx[k] = sx / n; cy[k] = sy / n
        }
        Grid(xl.toFloatArray(), yl.toFloatArray(), ind, w, cx, cy)
    }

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
                val tn = (tiltX[0] / 9.81f).coerceIn(-1.2f, 1.2f)
                // superficie del liquido (ondas suaves que corren por el vaso)
                s.lv += ky * 14f
                for (i in 0 until HN) s.hv[i] += -kx * 48f * ((i.toFloat() / (HN - 1)) - 0.5f) * 2f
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
                        s.h[i] = (s.h[i] + s.hv[i] * dtt).coerceIn(-300f, 300f)
                        mean += s.h[i] - tn * ((i.toFloat() / (HN - 1)) - 0.5f) * 800f
                    }
                    mean /= HN
                    for (i in 0 until HN) s.h[i] -= mean * 0.5f
                }
                s.lv += (-10f * s.lvl - 2.4f * s.lv) * dt
                s.lvl = (s.lvl + s.lv * dt).coerceIn(-18f, 18f)
                // hielos: piezas rigidas que flotan, giran y se desplazan solas
                val tw = tiltX[0] / 9.81f
                for (k in 0 until NB) {
                    val hx = (grid.cx[k] / bw0 - 0.165f) / (0.905f - 0.165f)
                    val hi = (hx.coerceIn(0f, 1f) * (HN - 1)).toInt().coerceIn(0, HN - 1)
                    val tgx = (-tw * (70f + 10f * k)).coerceIn(-28f, 28f) + sin(s.t * (0.38f + 0.11f * k) + k * 1.9f) * 5f
                    val tgy = sin(s.t * 0.9f + k * 2.1f) * 4f - s.h[hi] * 0.22f
                    val tgr = sin(s.t * 0.6f + k * 1.7f) * 3f + tw * 6f
                    s.ixv[k] += kx * (15f - 2f * k)
                    s.iyv[k] += ky * 9f
                    s.irv[k] += kx * 3f
                    if (Random.nextFloat() < dt * 0.2f) { s.ixv[k] += (Random.nextFloat() - 0.5f) * 36f; s.irv[k] += (Random.nextFloat() - 0.5f) * 8f }
                    s.ixv[k] += (-7f * (s.ix[k] - tgx) - 2.0f * s.ixv[k]) * dt
                    s.iyv[k] += (-8f * (s.iy[k] - tgy) - 2.2f * s.iyv[k]) * dt
                    s.irv[k] += (-10f * (s.ir[k] - tgr) - 2.4f * s.irv[k]) * dt
                    s.ix[k] = (s.ix[k] + s.ixv[k] * dt).coerceIn(-34f, 34f)
                    s.iy[k] = (s.iy[k] + s.iyv[k] * dt).coerceIn(-30f, 30f)
                    s.ir[k] = (s.ir[k] + s.irv[k] * dt).coerceIn(-4f, 4f)
                }
                // los hielos chocan entre si y no se atraviesan
                fun collide(a: Int, b: Int, gap: Float) {
                    val o = s.ix[a] - s.ix[b] - gap
                    if (o > 0f) {
                        s.ix[a] -= o / 2f; s.ix[b] += o / 2f
                        val va = s.ixv[a]; val vb = s.ixv[b]
                        if (va > vb) {
                            val avg = (va + vb) / 2f
                            s.ixv[a] = avg - 0.35f * (va - vb) / 2f
                            s.ixv[b] = avg + 0.35f * (va - vb) / 2f
                            s.irv[a] -= 2.5f; s.irv[b] += 2.5f
                        }
                    }
                }
                collide(0, 1, 6f)
                collide(1, 3, 4f)
                s.ix[2] = 0.5f * (s.ix[0] + s.ix[1]); s.iy[2] = 0.5f * (s.iy[0] + s.iy[1]); s.ir[2] = s.ir[1]
                // rebosa por el borde: un chorro continuo que cae por fuera del vaso
                val crestR = -s.h[HN - 2]
                val crestL = -s.h[1]
                val thr = 135f
                for (side in 0..1) {
                    val crest = if (side == 1) crestR else crestL
                    val target = if (crest > thr && s.lost < 38f) ((crest - thr) / 40f).coerceIn(0.3f, 1f) else 0f
                    s.inten[side] += (target - s.inten[side]) * min(1f, dt * 6f)
                    val domeT = if (crest > 128f && s.lost < 38f) (0.2f + (crest - 135f) / 55f).coerceIn(0.15f, 1f) else 0f
                    s.dome[side] += (domeT - s.dome[side]) * min(1f, dt * (if (domeT > s.dome[side]) 7f else 4f))
                    if (s.head[side] > 0.35f && s.inten[side] > 0.1f && Random.nextFloat() < dt * 14f * s.inten[side]) {
                        val dv = if (side == 1) 1f else -1f
                        for (i in 0 until DN) {
                            val o = i * 6
                            if (s.d[o + 4] <= 0f) {
                                s.d[o] = (if (side == 1) 0.974f else 0.044f) + dv * 0.005f
                                s.d[o + 1] = 0.40f + Random.nextFloat() * 0.42f
                                s.d[o + 2] = dv * (0.01f + Random.nextFloat() * 0.07f)
                                s.d[o + 3] = 0.02f + Random.nextFloat() * 0.12f
                                s.d[o + 4] = 0.9f
                                s.d[o + 5] = 1f + Random.nextFloat() * 1.8f
                                break
                            }
                        }
                    }
                    if (s.inten[side] > 0.06f) {
                        s.head[side] = min(1f, s.head[side] + dt * 2.6f)
                        s.tail[side] = 0f
                        s.lost = min(40f, s.lost + dt * 9f * s.inten[side])
                        if (s.head[side] >= 1f) {
                            s.flow = min(1f, s.flow + dt * 2f)
                            s.puddle = min(1f, s.puddle + dt * 0.10f * s.inten[side])
                            s.pcx += ((if (side == 1) 0.70f else 0.30f) - s.pcx) * min(1f, dt * 1.5f)
                            if (Random.nextFloat() < dt * 60f * s.inten[side]) {
                                for (i in 0 until DN) {
                                    val o = i * 6
                                    if (s.d[o + 4] <= 0f) {
                                        s.d[o] = (if (side == 1) 0.974f else 0.044f) + (Random.nextFloat() - 0.5f) * 0.02f
                                        s.d[o + 1] = 0.826f
                                        s.d[o + 2] = (Random.nextFloat() - 0.5f) * 0.30f
                                        s.d[o + 3] = -(0.10f + Random.nextFloat() * 0.40f)
                                        s.d[o + 4] = 1f
                                        s.d[o + 5] = 1.2f + Random.nextFloat() * 2.8f
                                        break
                                    }
                                }
                            }
                        }
                    } else if (s.head[side] > 0f) {
                        s.tail[side] = min(s.head[side], s.tail[side] + dt * 2.2f)
                        if (s.tail[side] >= s.head[side]) { s.head[side] = 0f; s.tail[side] = 0f }
                    }
                }
                s.sway += ((-tw * 0.012f - kx * 0.002f).coerceIn(-0.03f, 0.03f) - s.sway) * min(1f, dt * 3f)
                s.lost = max(0f, s.lost - dt * 0.5f)
                s.puddle = max(0f, s.puddle - dt * 0.02f)
                for (i in 0 until DN) {
                    val o = i * 6
                    if (s.d[o + 4] > 0f) {
                        s.d[o + 3] += 1.6f * dt
                        s.d[o] += s.d[o + 2] * dt
                        s.d[o + 1] += s.d[o + 3] * dt
                        s.d[o + 4] -= dt * 1.4f
                        if (s.d[o + 1] > 0.845f) s.d[o + 4] = 0f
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
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") tick
            val s = sim
            val bw = bw0
            val bh = bh0
            val sc = max(size.width / bw, size.height / bh)
            val ox = (size.width - bw * sc) / 2f
            val oy = (size.height - bh * sc) / 2f
            fun px(fx: Float) = ox + fx * bw * sc
            fun py(fy: Float) = oy + fy * bh * sc
            val u = bw * sc / 1080f
            val Y0 = 0.505f
            val YB = 0.768f
            val u0 = bw / 1080f
            val nc = grid.xs.size
            val nr = grid.ys.size
            // altura (fraccion del alto) de la superficie del liquido en una columna
            fun surfFy(fx: Float): Float {
                val p = ((fx - 0.165f) / (0.905f - 0.165f)).coerceIn(0f, 1f) * (HN - 1)
                val i0 = p.toInt().coerceAtMost(HN - 2)
                val f = p - i0
                val f2 = f * f * (3f - 2f * f)
                val hI = s.h[i0] * (1f - f2) + s.h[i0 + 1] * f2
                val hB = if (hI < 0f) {
                    val c = -hI / 135f
                    -380f * (if (c < 1f) c * (0.355f + c * (2.05f - 1.405f * c)) else 1f + 0.12f * (1f - Math.exp((-(c - 1f) * 2f).toDouble()).toFloat()))
                } else 300f * Math.tanh((hI / 300f).toDouble()).toFloat()
                return 0.507f + (s.lvl + s.lost + hB) * u0 / bh
            }
            val pos = ArrayList<Offset>(nc * nr)
            val tex = ArrayList<Offset>(nc * nr)
            val colr = ArrayList<Color>(nc * nr)
            val sinK = FloatArray(NB) { sin(Math.toRadians(s.ir[it].toDouble())).toFloat() }
            val cosK = FloatArray(NB) { cos(Math.toRadians(s.ir[it].toDouble())).toFloat() }
            for (j in 0 until nr) {
                val fy = grid.ys[j]
                val by = fy * bh
                val k = ((YB - fy) / (YB - Y0)).coerceIn(0f, 1f)
                val wy = if (fy < Y0) 1f else k * k * (3f - 2f * k) * 0.6f + k * 0.4f
                for (i in 0 until nc) {
                    val fx = grid.xs[i]
                    val bx = fx * bw
                    val p = ((fx - 0.165f) / (0.905f - 0.165f)).coerceIn(0f, 1f) * (HN - 1)
                    val i0 = p.toInt().coerceAtMost(HN - 2)
                    val f = p - i0
                    val f2 = f * f * (3f - 2f * f)
                    val hI = s.h[i0] * (1f - f2) + s.h[i0 + 1] * f2
                    // el liquido que sube se acelera hacia el borde del vaso
                    val hB = if (hI < 0f) {
                        // el liquido llega exactamente al borde del vaso cuando se empieza a rebosar
                        val c = -hI / 135f
                        -380f * (if (c < 1f) c * (0.355f + c * (2.05f - 1.405f * c)) else 1f + 0.12f * (1f - Math.exp((-(c - 1f) * 2f).toDouble()).toFloat()))
                    } else 300f * Math.tanh((hI / 300f).toDouble()).toFloat()
                    val dsrf = s.lvl + s.lost + hB
                    val wyUse = if (dsrf > 0f && fy < Y0) {
                        // al bajar el liquido no se arrastra el borde del vaso
                        val k3 = ((fy - 0.43f) / 0.05f).coerceIn(0f, 1f)
                        k3 * k3 * (3f - 2f * k3)
                    } else wy
                    val dy = dsrf * u0 * wyUse
                    val dx = 0f
                    var texY = by - dy
                    if (dsrf < 0f && fy < YB) {
                        // liquido elevado: bajo la fina capa de la superficie se usa el cuerpo ambar del liquido
                        // (no la capa oscura de arriba) para que no se vea una tapa oscura ni se estire en rayas
                        val dF = -dsrf * u0 / bh
                        val g0 = (dF / 0.05f).coerceIn(0f, 1f)
                        val g = g0 * g0 * (3f - 2f * g0)
                        val ys = Y0 - dF
                        if (g > 0f && fy >= ys) {
                            val sd = fy - ys
                            val m = 0.022f
                            val lin = Y0 + sd
                            val nt = if (sd < m) lin else {
                                val w0 = ((sd - m) / 0.03f).coerceIn(0f, 1f)
                                val w = w0 * w0 * (3f - 2f * w0)
                                val body = 0.575f + (fy - (ys + m)).coerceAtLeast(0f) * (YB - 0.575f) / (YB - ys - m)
                                lin * (1f - w) + body * w
                            }
                            texY = ((texY / bh) * (1f - g) + nt * g) * bh
                        }
                    }
                    pos.add(Offset(ox + bx * sc, oy + by * sc))
                    tex.add(Offset((bx - dx).coerceIn(0f, bw - 1f), texY.coerceIn(0f, bh - 1f)))
                    colr.add(Color.White)
                }
            }
            val idxList = ArrayList<Int>(grid.idx.size)
            for (v in grid.idx) idxList.add(v)
            val clip = Path().apply {
                moveTo(px(0.115f), py(0.352f)); lineTo(px(0.96f), py(0.352f))
                lineTo(px(0.938f), py(0.772f)); lineTo(px(0.12f), py(0.772f)); close()
            }
            clipPath(clip) {
              if (!Perf.low) drawIntoCanvas { cv ->
                    cv.drawVertices(
                        androidx.compose.ui.graphics.Vertices(
                            androidx.compose.ui.graphics.VertexMode.Triangles, pos, tex, colr, idxList,
                        ),
                        androidx.compose.ui.graphics.BlendMode.Modulate, shaderPaint,
                    )
                }
            }
            // volumen extra del liquido elevado: un solo poligono ambar suave entre la superficie y el nivel normal
            if (!Perf.low) clipPath(clip) {
                val nt = 72
                var minY = 1f
                val ys2 = FloatArray(nt + 1)
                val xs2 = FloatArray(nt + 1)
                var any = false
                for (q in 0..nt) {
                    val fx = 0.115f + (0.96f - 0.115f) * q / nt
                    val fyS = surfFy(fx).coerceAtMost(0.507f)
                    xs2[q] = px(fx); ys2[q] = py(fyS)
                    if (fyS < 0.497f) any = true
                    if (fyS < minY) minY = fyS
                }
                if (any) {
                    val poly = Path().apply {
                        moveTo(xs2[0], ys2[0])
                        for (q in 1..nt) lineTo(xs2[q], ys2[q])
                        lineTo(xs2[nt], py(0.507f)); lineTo(xs2[0], py(0.507f)); close()
                    }
                    drawPath(
                        poly,
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color(0xFFD9822B).copy(alpha = 0.34f), Color(0xFFB4601A).copy(alpha = 0.24f), Color(0xFF8A430F).copy(alpha = 0.12f)),
                            startY = py(minY), endY = py(0.507f)),
                        blendMode = androidx.compose.ui.graphics.BlendMode.Plus,
                    )
                }
            }
            // hielos: piezas rigidas (imagenes aparte) que se mueven solas
            clipPath(clip) {
                for (k in 0 until NB) {
                    val sp = iceBmp[k]
                    withTransform({
                        translate(ox, oy)
                        scale(sc, sc, Offset.Zero)
                        translate(s.ix[k] * u0, s.iy[k] * u0)
                        rotate(s.ir[k], Offset(grid.cx[k], grid.cy[k]))
                    }) {
                        drawImage(sp, Offset(ICE_X[k], ICE_Y[k]))
                    }
                }
            }
            // brillo de la superficie: linea fina de luz que sigue el liquido (menisco) y reflejo suave debajo
            if (!Perf.low) clipPath(clip) {
                val ns = 48
                val top = Path(); val shine = Path()
                for (q in 0..ns) {
                    val fx = 0.115f + (0.96f - 0.115f) * q / ns
                    val p = ((fx - 0.165f) / (0.905f - 0.165f)).coerceIn(0f, 1f) * (HN - 1)
                    val i0 = p.toInt().coerceAtMost(HN - 2)
                    val f = p - i0
                    val f2 = f * f * (3f - 2f * f)
                    val hI = s.h[i0] * (1f - f2) + s.h[i0 + 1] * f2
                    val hB = if (hI < 0f) {
                        val c = -hI / 135f
                        -380f * (if (c < 1f) c * (0.355f + c * (2.05f - 1.405f * c)) else 1f + 0.12f * (1f - Math.exp((-(c - 1f) * 2f).toDouble()).toFloat()))
                    } else 300f * Math.tanh((hI / 300f).toDouble()).toFloat()
                    val fy = 0.507f + (s.lvl + s.lost + hB) * u0 / bh
                    val x = px(fx); val y = py(fy)
                    if (q == 0) { top.moveTo(x, y); shine.moveTo(x, y + 2.5f * u) } else { top.lineTo(x, y); shine.lineTo(x, y + 2.5f * u) }
                }
                drawPath(top, Color(0xFFFFE6B8).copy(alpha = 0.30f), style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))
                drawPath(shine, Color(0xFFFFB45E).copy(alpha = 0.13f), style = Stroke(width = 7f * u, cap = StrokeCap.Round))
            }
            // ---- rebose: el liquido sube sobre el labio, forma una cupula y cae por fuera del vaso ----
            for (side in 0..1) {
                val dirv = if (side == 1) 1f else -1f
                val dm = s.dome[side]
                val xin = if (side == 1) 0.936f else 0.118f
                val yb = 0.352f
                // cupula de liquido que asoma por encima del borde
                if (dm > 0.25f) {
                    val top = yb - 0.030f * dm
                    val xt = xin + dirv * 0.014f
                    val dome = Path().apply {
                        moveTo(px(xin - dirv * 0.085f), py(yb + 0.002f))
                        cubicTo(px(xin - dirv * 0.055f), py(yb - 0.002f * dm), px(xin - dirv * 0.022f), py(top + 0.004f * dm), px(xt), py(top))
                        cubicTo(px(xt + dirv * 0.012f), py(top + 0.002f), px(xt + dirv * 0.014f), py(yb - 0.01f * dm), px(xt + dirv * 0.012f), py(yb + 0.004f))
                        close()
                    }
                    drawPath(dome, Color(0xFFB8641F).copy(alpha = 0.35f * dm.coerceAtMost(1f)))
                    // abultamiento redondeado en el labio: liquido espeso que se estira antes de caer
                    val bx = xin + dirv * 0.020f
                    val bw2 = (0.030f + 0.014f * dm) * bw * sc
                    val bh2 = (0.006f + 0.011f * dm) * bh * sc
                    drawOval(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color(0xFFE88F2A).copy(alpha = 0.55f), Color(0xFF8A430F).copy(alpha = 0.30f)),
                            startY = py(yb) - bh2, endY = py(yb) + bh2),
                        topLeft = Offset(px(bx) - bw2 / 2f, py(yb - 0.004f) - bh2), size = androidx.compose.ui.geometry.Size(bw2, bh2 * 2f))
                    drawOval(Color(0xFFFFE9B8).copy(alpha = 0.7f), topLeft = Offset(px(bx) - bw2 * 0.28f, py(yb - 0.004f) - bh2 * 0.7f), size = androidx.compose.ui.geometry.Size(bw2 * 0.4f, bh2 * 0.4f))
                    val edge = Path().apply {
                        moveTo(px(xin - dirv * 0.085f), py(yb + 0.002f))
                        cubicTo(px(xin - dirv * 0.055f), py(yb - 0.002f * dm), px(xin - dirv * 0.022f), py(top + 0.004f * dm), px(xt), py(top))
                        cubicTo(px(xt + dirv * 0.012f), py(top + 0.002f), px(xt + dirv * 0.014f), py(yb - 0.01f * dm), px(xt + dirv * 0.012f), py(yb + 0.004f))
                    }
                    drawPath(edge, Color(0xFFFFE9C2).copy(alpha = 0.6f), style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))
                    drawPath(edge, Color(0xFFFFB35A).copy(alpha = 0.18f), style = Stroke(width = 4f * u, cap = StrokeCap.Round))
                }
                if (s.head[side] <= s.tail[side]) continue
                val xo = (if (side == 1) 0.962f else 0.044f)
                val xe = if (side == 1) 0.974f else xo
                val sw = s.sway * dirv
                val x0 = xin - dirv * 0.12f
                val yA = (surfFy(x0) + 0.004f).coerceAtMost(yb + 0.06f)
                val sx = xin + dirv * 0.013f
                val sy = yb - 0.029f * dm.coerceAtLeast(0.3f)
                // el chorro nace dentro del liquido, sube por la superficie, pasa sobre el labio y baja por fuera
                val prefix = Path().apply {
                    moveTo(px(x0), py(yA))
                    cubicTo(px(x0 + dirv * 0.04f), py(yA - (yA - sy) * 0.12f), px(xin - dirv * 0.012f), py(sy + 0.006f), px(sx), py(sy))
                }
                val pmPre = PathMeasure(); pmPre.setPath(prefix, false)
                val preLen = pmPre.length
                val path = Path().apply {
                    moveTo(px(x0), py(yA))
                    cubicTo(px(x0 + dirv * 0.04f), py(yA - (yA - sy) * 0.12f), px(xin - dirv * 0.012f), py(sy + 0.006f), px(sx), py(sy))
                    cubicTo(px(xin + dirv * 0.030f), py(yb - 0.034f * dm.coerceAtLeast(0.3f)), px(xo + dirv * 0.002f), py(0.330f), px(xo), py(0.375f))
                    cubicTo(px(xo), py(0.52f), px(xe + sw * 0.5f), py(0.68f), px(xe + sw), py(0.832f))
                }
                val pm = PathMeasure()
                pm.setPath(path, false)
                val len = pm.length
                val d0 = len * s.tail[side]
                val d1 = len * s.head[side]
                val wI = s.inten[side].coerceAtLeast(0.2f)
                // pelicula mojada sobre la pared exterior del vidrio
                val filmX0 = if (side == 1) xo - 0.016f else xo - 0.012f
                val fy1 = 0.34f + 0.49f * s.head[side]
                val inner = filmX0 + (if (side == 1) 0.002f else 0.030f)
                val outer = filmX0 + (if (side == 1) 0.030f else 0.002f)
                val film = Path().apply {
                    moveTo(px(inner), py(0.34f))
                    lineTo(px(outer), py(0.34f))
                    val steps = 24
                    for (q in 1..steps) {
                        val f = q.toFloat() / steps
                        val wv = 0.0016f * sin(f * 21f - s.t * 2.2f + side) * f
                        lineTo(px(outer + wv), py(0.34f + (fy1 - 0.34f) * f))
                    }
                    for (q in steps downTo 0) {
                        val f = q.toFloat() / steps
                        val wv = 0.0012f * sin(f * 17f - s.t * 1.8f + 2f * side) * f
                        lineTo(px(inner + wv), py(0.34f + (fy1 - 0.34f) * f))
                    }
                    close()
                }
                drawPath(film, androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0xFFD08030).copy(alpha = 0.34f * wI), Color(0xFF8A430F).copy(alpha = 0.18f * wI), Color.Transparent),
                    startY = py(0.34f), endY = py(fy1)))
                // brillo fino en el borde exterior de la pelicula (refleja la luz)
                val glint = Path().apply {
                    moveTo(px(outer - dirv * 0.004f), py(0.352f))
                    lineTo(px(outer - dirv * 0.004f + 0.0015f * sin(s.t * 1.5f)), py(0.34f + (fy1 - 0.34f) * 0.8f))
                }
                drawPath(glint, Color(0xFFFFEBC8).copy(alpha = 0.35f * wI), style = Stroke(width = 1.3f * u, cap = StrokeCap.Round))
                // gotas gordas que resbalan por el vidrio y dejan un rastro
                for (q in 0 until 3) {
                    val ph2 = (s.t * (0.10f + 0.03f * q) + q * 0.37f + side * 0.2f) % 1f
                    val yd = 0.37f + ph2 * (fy1 - 0.37f).coerceAtLeast(0f)
                    val xd = filmX0 + (if (side == 1) 0.010f + 0.007f * q else 0.012f + 0.006f * q) + 0.0012f * sin(ph2 * 9f + q)
                    val fade = (1f - ph2) * wI * s.head[side]
                    drawLine(Color(0xFFB8641F).copy(alpha = 0.22f * fade), Offset(px(xd), py(0.37f)), Offset(px(xd), py(yd)), strokeWidth = 1.6f * u)
                    drawCircle(Color(0xFFC77A2B).copy(alpha = 0.85f * fade), (2.2f + 0.5f * q) * u, Offset(px(xd), py(yd)))
                    drawCircle(Color(0xFFFFF0D2).copy(alpha = 0.7f * fade), 0.8f * u, Offset(px(xd) - 0.6f * u, py(yd) - 0.8f * u))
                }
                val n = 40
                fun ribbon(wf: Float, shift: Float, col: Color, dx: Float, swirl: Float = 0f) {
                    val lp = ArrayList<Offset>(n + 1)
                    val rp = ArrayList<Offset>(n + 1)
                    for (q in 0..n) {
                        val uu = q.toFloat() / n
                        val dd = d0 + (d1 - d0) * uu
                        val pp = pm.getPosition(dd)
                        val tg = pm.getTangent(dd)
                        val nx = -tg.y; val ny = tg.x
                        val along = dd / len
                        val wob = 1f + 0.16f * sin(along * 6f - s.t * 4.5f + shift) + 0.07f * sin(along * 13f - s.t * 7.5f + shift * 2f) + 0.06f * sin(along * 41f - s.t * 19f + shift)
                        // el chorro serpentea: ondas laterales que bajan y crecen hacia abajo
                        val lat = (sin(along * 4.5f - s.t * 4f + shift * 0.5f) + 0.4f * sin(along * 9f - s.t * 6.5f + shift)) * along.coerceAtLeast(0f).let { Math.pow(it.toDouble(), 0.9).toFloat() } * (5f + 10f * wI) * u * dirv * -1f
                        var wd = (9f + 28f * wI) * u * wf * wob * (1f - 0.12f * along)
                        run {
                            val ds = (dd / preLen).coerceIn(0f, 1f)
                            val sm0 = ds * ds * (3f - 2f * ds)
                            wd *= 0.5f + 0.5f * sm0
                            // sobre el labio el liquido forma una lamina mas ancha que se estrecha al caer
                            val lipBulge = 1f + 0.45f * Math.exp((-((along - preLen / len) * (along - preLen / len)) / 0.006).toDouble()).toFloat()
                            wd *= lipBulge
                        }
                        if (s.head[side] >= 0.999f && s.tail[side] <= 0.001f) {
                            val fl = ((along - 0.90f) / 0.10f).coerceIn(0f, 1f)
                            wd *= 1f + 1.4f * fl * fl
                        } else if (uu > 0.9f) wd *= sqrt((1f - (uu - 0.9f) / 0.1f).coerceIn(0f, 1f)) * 0.85f + 0.15f
                        if (uu < 0.05f) wd *= 0.55f + 9f * uu
                        val swo = if (swirl != 0f) swirl * sin(along * 16f - s.t * 7f + shift) * wd * 0.5f else 0f
                        lp.add(Offset(pp.x + lat + nx * (wd / 2f + swo) + dx * u, pp.y + ny * (wd / 2f + swo)))
                        rp.add(Offset(pp.x + lat - nx * (wd / 2f - swo) + dx * u, pp.y - ny * (wd / 2f - swo)))
                    }
                    val poly = Path()
                    poly.moveTo(lp[0].x, lp[0].y)
                    for (q in 1..n) poly.lineTo(lp[q].x, lp[q].y)
                    for (q in n downTo 0) poly.lineTo(rp[q].x, rp[q].y)
                    poly.close()
                    drawPath(poly, col)
                }
                // cuerpo compacto tipo gelatina: halo, borde oscuro, masa ambar, nucleo claro y brillos
                ribbon(1.6f, 0f, Color(0xFFE39A45).copy(alpha = 0.06f), 0f)
                ribbon(1.35f, 0f, Color(0xFFE39A45).copy(alpha = 0.10f), 0f)
                ribbon(1.18f, 0f, Color(0xFFD98A33).copy(alpha = 0.16f), 0f)
                ribbon(1.0f, 0f, Color(0xFF4A1F05).copy(alpha = 0.96f), 0f)
                ribbon(0.88f, 0.4f, Color(0xFF8A430F).copy(alpha = 0.97f), 0f)
                ribbon(0.66f, 1.1f, Color(0xFFC06E1F).copy(alpha = 0.97f), -0.5f * dirv)
                ribbon(0.38f, 1.9f, Color(0xFFE79B3E).copy(alpha = 0.95f), -1.2f * dirv)
                ribbon(0.16f, 2.6f, Color(0xFFFFE0A6).copy(alpha = 0.92f), -2.4f * dirv)
                // hebras que se cruzan dentro del chorro: da la sensacion de liquido espeso que gira
                ribbon(0.10f, 0.7f, Color(0xFFFFD08A).copy(alpha = 0.55f), 0f, 0.55f)
                ribbon(0.07f, 2.3f, Color(0xFF6B2E08).copy(alpha = 0.55f), 0f, -0.5f)
                ribbon(0.05f, 3.4f, Color(0xFFFFFFFF).copy(alpha = 0.8f), -3.2f * dirv)
                // destellos de luz que bajan por el chorro
                for (q in 0 until 4) {
                    val tq = (s.t * 0.7f + q * 0.25f) % 1f
                    val ddg = d0 + (d1 - d0) * (0.08f + 0.8f * tq)
                    val dd2 = (ddg + len * 0.035f).coerceAtMost(d1)
                    val g1 = pm.getPosition(ddg); val g2 = pm.getPosition(dd2)
                    val ga = sin(tq * 3.14159f) * wI.coerceAtMost(1f)
                    drawLine(Color(0xFFFFF4DC).copy(alpha = 0.75f * ga), Offset(g1.x - dirv * 2.5f * u, g1.y), Offset(g2.x - dirv * 2.5f * u, g2.y), strokeWidth = 2.2f * u, cap = StrokeCap.Round)
                }
                // burbujitas de aire que suben y bajan con el flujo
                for (q in 0 until 7) {
                    val tq = (s.t * 0.5f + q * 0.143f) % 1f
                    val ddb = d0 + (d1 - d0) * (0.12f + 0.8f * tq)
                    val pb = pm.getPosition(ddb); val tb = pm.getTangent(ddb)
                    val wl = (9f + 28f * wI) * u * 0.32f
                    val off = sin(q * 5.3f + s.t * 0.8f) * wl
                    val bx2 = pb.x - tb.y * off; val by2 = pb.y + tb.x * off
                    val br = (0.9f + 0.7f * ((q * 37) % 5) / 5f) * u
                    val ba = sin(tq * 3.14159f)
                    drawCircle(Color(0xFFFFE0A6).copy(alpha = 0.5f * ba), br, Offset(bx2, by2))
                    drawCircle(Color.White.copy(alpha = 0.7f * ba), br * 0.4f, Offset(bx2 - br * 0.3f, by2 - br * 0.3f))
                }
                // cabeza redondeada mientras el chorro baja (la gelatina se va estirando)
                if (s.head[side] < 1f) {
                    val pt = pm.getPosition(d1)
                    val rr = (6f + 11f * wI) * u
                    drawCircle(Color(0xFF4A1F05).copy(alpha = 0.95f), rr, pt)
                    drawCircle(Color(0xFFC06E1F).copy(alpha = 0.95f), rr * 0.78f, pt)
                    drawCircle(Color(0xFFFFE9C2).copy(alpha = 0.85f), rr * 0.25f, Offset(pt.x - rr * 0.3f, pt.y - rr * 0.35f))
                }
                // gotas que se despegan del chorro
                val ph = (s.t * 1.7f) % 1f
                for (q in 0 until 2) {
                    val tq = ((ph + q / 2f) % 1f)
                    val dd = d0 + (d1 - d0) * (0.25f + 0.7f * tq)
                    val pp = pm.getPosition(dd)
                    drawCircle(Color(0xFFC77A2B).copy(alpha = 0.9f * (1f - tq) * wI), (1.6f + 1.8f * wI) * u, Offset(pp.x + dirv * (4f + 10f * tq) * u, pp.y))
                }
            }
            // salpicaduras al caer en la mesa
            for (i in 0 until DN) {
                val o = i * 6
                if (s.d[o + 4] > 0f) {
                    val c = Offset(px(s.d[o]), py(s.d[o + 1]))
                    val r = s.d[o + 5] * u
                    val a = s.d[o + 4].coerceIn(0f, 1f)
                    drawCircle(Color(0xFFB9661F).copy(alpha = 0.9f * a), r, c)
                    drawCircle(Color(0xFFFFE2B0).copy(alpha = 0.6f * a), r * 0.35f, Offset(c.x - r * 0.3f, c.y - r * 0.3f))
                }
            }
            // pie del chorro: el liquido se abre en un charco que brilla donde cae
            for (side in 0..1) {
                if (s.head[side] >= 1f && s.inten[side] > 0.1f) {
                    val dirv = if (side == 1) 1f else -1f
                    val fx0 = (if (side == 1) 0.974f else 0.044f) + s.sway * dirv
                    val cxf = px(fx0); val cyf = py(0.834f)
                    val ww = (0.075f + 0.03f * s.inten[side]) * bw * sc
                    val hh = (0.006f + 0.004f * s.inten[side]) * bh * sc
                    drawOval(androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color(0xFFC06E1F).copy(alpha = 0.9f), Color(0xFF8A430F).copy(alpha = 0.5f), Color.Transparent),
                        center = Offset(cxf, cyf), radius = ww / 2f),
                        topLeft = Offset(cxf - ww / 2f, cyf - hh), size = androidx.compose.ui.geometry.Size(ww, hh * 2f))
                    drawOval(Color(0xFFFFE9C2).copy(alpha = 0.55f), topLeft = Offset(cxf - ww * 0.14f - dirv * ww * 0.05f, cyf - hh * 0.5f), size = androidx.compose.ui.geometry.Size(ww * 0.22f, hh * 0.5f))
                    for (q in 0 until 2) {
                        val rp = (s.t * 1.1f + q * 0.5f) % 1f
                        val rw = ww * (0.3f + 0.7f * rp)
                        drawOval(Color(0xFFFFE2B0).copy(alpha = 0.45f * (1f - rp)), topLeft = Offset(cxf - rw / 2f, cyf - hh * (0.3f + 0.7f * rp)), size = androidx.compose.ui.geometry.Size(rw, hh * 2f * (0.3f + 0.7f * rp)), style = Stroke(width = 1.3f * u))
                    }
                }
            }
            // corona de salpicadura donde el chorro golpea la mesa
            for (side in 0..1) {
                if (s.head[side] >= 1f && s.inten[side] > 0.1f) {
                    val dirv = if (side == 1) 1f else -1f
                    val cx0 = px((if (side == 1) 0.974f else 0.044f) + s.sway * dirv)
                    val cy0 = py(0.830f)
                    for (q in 0 until 7) {
                        val ph3 = (s.t * 2.2f + q * 0.143f) % 1f
                        val ang = (q - 3) / 3f
                        val ex = cx0 + ang * (6f + 26f * ph3) * u
                        val ey = cy0 - (14f * sin(ph3 * 3.14159f)) * u * s.inten[side]
                        val al = (1f - ph3) * s.inten[side]
                        drawCircle(Color(0xFFC77A2B).copy(alpha = 0.85f * al), (1.1f + 1.3f * (1f - ph3)) * u, Offset(ex, ey))
                        drawCircle(Color(0xFFFFE9C2).copy(alpha = 0.6f * al), 0.5f * u, Offset(ex - 0.4f * u, ey - 0.4f * u))
                    }
                }
            }
            // charco en la mesa
            if (s.puddle > 0.01f) {
                val pd = s.puddle.coerceAtMost(1f)
                val cxp = px(s.pcx)
                val cyp = py(0.836f)
                val wp = (0.45f + 0.55f * pd) * bw * sc
                val hp = (0.010f + 0.016f * pd) * bh * sc
                drawOval(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color(0xFFA2501A).copy(alpha = 0.75f * pd.coerceAtLeast(0.3f)), Color.Transparent),
                        center = Offset(cxp, cyp), radius = wp / 2f,
                    ),
                    topLeft = Offset(cxp - wp / 2f, cyp - hp), size = androidx.compose.ui.geometry.Size(wp, hp * 2f),
                )
                drawOval(Color(0xFFFFE2B0).copy(alpha = 0.2f * pd), topLeft = Offset(cxp - wp * 0.22f, cyp - hp * 0.35f), size = androidx.compose.ui.geometry.Size(wp * 0.3f, hp * 0.3f))
                drawOval(Color(0xFFFFC77A).copy(alpha = 0.22f * pd), topLeft = Offset(cxp - wp / 2f, cyp - hp), size = androidx.compose.ui.geometry.Size(wp, hp * 2f), style = Stroke(width = 1.5f * u))
                for (q in 0 until 2) {
                    val rp = ((s.t * 0.8f + q * 0.5f) % 1f)
                    val rw = wp * (0.15f + 0.4f * rp)
                    val rh = hp * (0.15f + 0.5f * rp)
                    val lx = if (s.pcx > 0.5f) px(0.974f) else px(0.044f)
                    if (s.head[0] > 0f || s.head[1] > 0f) drawOval(Color(0xFFFFE2B0).copy(alpha = 0.35f * (1f - rp) * pd), topLeft = Offset(lx - rw / 2f, cyp - rh), size = androidx.compose.ui.geometry.Size(rw, rh * 2f), style = Stroke(width = 1.4f * u))
                }
            }
        }
    }
}

@Composable
private fun rememberBg(): ImageBitmap = ImageBitmap.imageResource(R.drawable.bg_mesa)
