package com.domino1.marcador

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

object C {
    val bg = Color(0xFF0F0F14)
    val card = Color(0xFF1C1C26)
    val surface = Color(0xFF16161E)
    val fg = Color(0xFFFFFFFF)
    val muted = Color(0xFF888899)
    val border = Color(0xFF2A2A38)
    val input = Color(0xFF2A2A38)
    val primary = Color(0xFF22C55E)
    val destructive = Color(0xFFEF4444)
}

fun parseColor(hex: String): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF3B82F6)
    }

private data class Tile(val x: Float, val y: Float, val rot: Float, val a: Int, val b: Int)

private val TILES = listOf(
    Tile(0.10f, 0.05f, -20f, 3, 5), Tile(0.78f, 0.04f, 15f, 6, 2), Tile(0.45f, 0.14f, 70f, 1, 4),
    Tile(0.92f, 0.22f, -50f, 5, 5), Tile(0.05f, 0.30f, 40f, 2, 6), Tile(0.55f, 0.38f, -15f, 4, 1),
    Tile(0.88f, 0.48f, 30f, 3, 3), Tile(0.15f, 0.56f, -60f, 6, 0), Tile(0.60f, 0.62f, 55f, 2, 5),
    Tile(0.95f, 0.72f, -25f, 1, 1), Tile(0.30f, 0.78f, 20f, 4, 6), Tile(0.75f, 0.88f, -40f, 5, 3),
    Tile(0.08f, 0.92f, 10f, 0, 2),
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

/** Fondo con fichas de domino muy suaves. */
@Composable
fun DominoBackground(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tw = size.width * 0.24f
            val th = tw * 0.5f
            val line = Color.White.copy(alpha = 0.07f)
            for (t in TILES) {
                val cx = size.width * t.x
                val cy = size.height * t.y
                rotate(degrees = t.rot, pivot = Offset(cx, cy)) {
                    val left = cx - tw / 2
                    val top = cy - th / 2
                    drawRoundRect(
                        color = line,
                        topLeft = Offset(left, top),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(th * 0.18f),
                        style = Stroke(width = 3f),
                    )
                    drawLine(line, Offset(cx, top), Offset(cx, top + th), strokeWidth = 3f)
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
