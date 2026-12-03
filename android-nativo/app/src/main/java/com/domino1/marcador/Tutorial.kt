package com.domino1.marcador

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Posiciones de los elementos que el tutorial senala. */
object TutorialRects {
    val map = mutableStateMapOf<String, Rect>()
}

fun Modifier.tutTag(key: String): Modifier = this.onGloballyPositioned { TutorialRects.map[key] = it.boundsInRoot() }

const val TUTORIAL_STEPS = 23

private fun stepTarget(step: Int): String? = when (step) {
    1 -> "chip200"
    2 -> "chipCustom"
    3 -> "addCasa"
    4 -> "mockInput"
    5 -> "mockExtras"
    6 -> "mockTie"
    7 -> "mockAdd"
    8 -> "entryCasaFirst"
    9 -> "eyeCasa"
    10 -> "entryVisitDeleted"
    11 -> "history"
    12 -> "restart"
    13, 14 -> "settings"
    15, 16, 17 -> "trophy"
    18 -> "mic"
    19 -> "search"
    else -> null
}

/** Datos de ejemplo que se ven mientras dura el tutorial (no tocan los datos reales). */
fun tutorialDemoState(lang: String): GameState {
    val base = GameState.default(lang)
    val now = System.currentTimeMillis()
    return base.copy(
        target = 200,
        entries = listOf(
            ScoreEntry("d1", "p1", 0, tie = true),
            ScoreEntry("d2", "p2", 25, deleted = true),
            ScoreEntry("d3", "p1", 55, edited = true, history = listOf(50)),
            ScoreEntry("d4", "p2", 30, extra = true),
        ),
        previousGames = emptyList(),
    )
}

@Composable
fun TutorialOverlay(step: Int, t: Str, onStep: (Int) -> Unit, onClose: () -> Unit) {
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val key = stepTarget(step)
    val rect = key?.let { TutorialRects.map[it] }
    val padPx = with(density) { 6.dp.toPx() }
    val last = step >= TUTORIAL_STEPS - 1

    Box(
        Modifier.fillMaxSize().onSizeChanged { size = it }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val dim = Color(0xE6000000)
            if (rect != null) {
                val hole = Rect(rect.left - padPx, rect.top - padPx, rect.right + padPx, rect.bottom + padPx)
                val path = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, this@Canvas.size.width, this@Canvas.size.height))
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(hole, CornerRadius(14.dp.toPx())))
                }
                clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(hole, CornerRadius(14.dp.toPx()))) }, ClipOp.Difference) {
                    drawRect(dim)
                }
                drawRoundRect(
                    color = C.primary, topLeft = Offset(hole.left, hole.top), size = Size(hole.width, hole.height),
                    cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(width = 2.5.dp.toPx()),
                )
            } else {
                drawRect(dim)
            }
        }

        // Ejemplo del panel de puntos (pasos 4 a 7)
        if (step in 4..7) TutAddPanelMock(t, Modifier.align(Alignment.Center))

        val below = rect == null || rect.center.y < size.height * 0.5f
        val offsetDp = if (rect == null) 0.dp else with(density) {
            if (below) (rect.bottom + padPx).toDp() + 14.dp else (size.height - rect.top + padPx).toDp() + 14.dp
        }
        Column(
            Modifier
                .align(if (rect == null) Alignment.Center else if (below) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(top = if (rect != null && below) offsetDp else 0.dp, bottom = if (rect != null && !below) offsetDp else 0.dp)
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)).background(C.card)
                .border(1.5.dp, C.primary, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tutText(step, t), color = C.fg, fontSize = 16.sp, lineHeight = 22.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${step + 1}/$TUTORIAL_STEPS", color = C.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (!last) {
                    Text(
                        t["tutorialSkip"], color = C.muted, fontSize = 14.sp,
                        modifier = Modifier.hClickable(onClick = onClose).padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                if (step > 0) {
                    Text(
                        t["tutorialBack"], color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.hClickable { onStep(step - 1) }.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(C.primary)
                        .hClickable { if (last) onClose() else onStep(step + 1) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    Text(if (last) t["tutorialDone"] else t["tutorialNext"], color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TutAddPanelMock(t: Str, modifier: Modifier) {
    Column(
        modifier.padding(horizontal = 36.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.card).padding(20.dp),
    ) {
        Row {
            Text(t.pointsFor + " ", color = C.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(t.defaultHome, color = Color(0xFF3B82F6), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(60.dp).tutTag("mockInput").clip(RoundedCornerShape(12.dp)).background(C.input),
            contentAlignment = Alignment.Center,
        ) { Text("0", color = C.muted, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = false, onCheckedChange = null, colors = CheckboxDefaults.colors(uncheckedColor = C.muted))
            Spacer(Modifier.width(10.dp))
            Text(t.forBoth, color = C.fg, fontSize = 16.sp)
        }
        Row(Modifier.padding(vertical = 4.dp).tutTag("mockExtras"), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = false, onCheckedChange = null, colors = CheckboxDefaults.colors(uncheckedColor = C.muted))
            Spacer(Modifier.width(10.dp))
            Text(t.extraToggle, color = C.fg, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(44.dp).tutTag("mockTie").clip(RoundedCornerShape(12.dp)).border(1.dp, C.border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(t.tie, color = C.fg, fontSize = 15.sp) }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(t.cancel, color = C.fg, fontSize = 15.sp, modifier = Modifier.padding(end = 18.dp))
            Box(
                Modifier.tutTag("mockAdd").clip(RoundedCornerShape(20.dp)).background(Color(0xFF3B82F6)).padding(horizontal = 22.dp, vertical = 10.dp),
            ) { Text(t.add, color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

private fun tutText(step: Int, t: Str): String = when (step) {
    18 -> tx(t.lang, "El micrófono activa el asistente: se queda escuchando hasta que digas la palabra clave.", "The microphone turns on the assistant: it keeps listening until you say the wake word.")
    19 -> tx(t.lang, "La búsqueda encuentra una mesa por su número o a un jugador por su nombre.", "Search finds a table by its number or a player by name.")
    20 -> tx(t.lang, "Di la palabra clave y una orden, por ejemplo: «anota 25 a Casa». También puedes preguntar por el marcador o por cualquier cosa de la app.", "Say the wake word and a command, for example: “add 25 to Home”. You can also ask about the score or anything in the app.")
    21 -> tx(t.lang, "En el panel de puntos, «Agregar botón» crea botones con los puntos que tú elijas. También puedes decir su nombre al asistente.", "In the points panel, “Add button” creates buttons with the points you choose. You can also say their name to the assistant.")
    22 -> t["tutStep18"]
    else -> t["tutStep$step"]
}
