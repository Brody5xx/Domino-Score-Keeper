package com.domino1.marcador

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import kotlin.math.PI
import kotlin.math.sin

/** Fondo del vaso: el liquido con el hielo se mueve cuando mueves el telefono. */
@Composable
fun SloshBg() {
    val ctx = LocalContext.current
    var ang by remember { mutableFloatStateOf(0f) }
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    val tiltX = remember { floatArrayOf(0f) }
    val tiltY = remember { floatArrayOf(0f) }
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
                tiltY[0] = y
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
        var a = 0f; var av = 0f
        var x = 0f; var xv = 0f
        var y = 0f; var yv = 0f
        var last = 0L
        var t = 0f
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = now
                t += dt
                if (Perf.low) { ang = 0f; tx = 0f; ty = 0f; return@withFrameNanos }
                val target = (-tiltX[0] / 9.81f * 14f).coerceIn(-9f, 9f) + sin(t * 1.3f) * 0.35f
                // empujon cuando sacudes el telefono
                av += -kick[0] * 5f; xv += -kick[0] * 14f; yv += kick[1] * 8f
                kick[0] = 0f; kick[1] = 0f
                val k = 38f; val c = 3.2f
                av += (-k * (a - target) - c * av) * dt
                a += av * dt
                xv += (-30f * x - 3.0f * xv) * dt
                x += xv * dt
                yv += (-34f * y - 3.4f * yv) * dt
                y += yv * dt
                ang = a.coerceIn(-14f, 14f)
                tx = x.coerceIn(-40f, 40f)
                ty = (y + sin(t * 2f * PI.toFloat() * 0.35f) * 1.2f).coerceIn(-26f, 26f)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.bg_mesa), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        // solo el liquido (con el hielo) se mueve; el vidrio queda quieto
        Box(
            Modifier.fillMaxSize().drawWithContent {
                clipRect(left = size.width * 0.075f, top = size.height * 0.47f, right = size.width * 0.925f, bottom = size.height * 0.755f) {
                    this@drawWithContent.drawContent()
                }
            },
        ) {
            Image(
                painter = painterResource(R.drawable.bg_mesa), contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.64f)
                    rotationZ = ang
                    translationX = tx
                    translationY = ty
                },
            )
        }
    }
}
