package com.domino1.marcador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val GREEN = Color(0xFF22C55E)

/** Color propio del boton rapido, o null si usa el verde de siempre. */
fun quickCustom(hex: String): Color? = if (hex.isBlank()) null else runCatching { parseColor(hex) }.getOrNull()
fun quickBg(hex: String): Color = (quickCustom(hex) ?: GREEN).copy(alpha = 0.125f)
/** Borde del color elegido; si es muy oscuro se aclara para que se vea. */
fun quickBorder(hex: String): Color = quickCustom(hex)?.let { if (it.luminance() < 0.12f) androidx.compose.ui.graphics.lerp(it, Color.White, 0.55f) else it.copy(alpha = 1f) } ?: GREEN
/** Color de los puntos (+25): el color del boton, aclarado si es oscuro para que se lea sobre el fondo. */
fun quickText(hex: String, fallback: Color): Color = quickCustom(hex)?.let { if (it.luminance() < 0.2f) androidx.compose.ui.graphics.lerp(it, Color.White, 0.6f) else it.copy(alpha = 1f) } ?: fallback

/** Ventana bonita para crear o editar un boton rapido de puntos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickButtonDialog(
    lang: String,
    cancelText: String,
    saveText: String,
    initialName: String,
    initialPoints: String,
    initialColor: String = "",
    editing: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var pts by remember { mutableStateOf(initialPoints) }
    var color by remember { mutableStateOf(initialColor) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val value = pts.toIntOrNull() ?: 0
    val valid = name.isNotBlank() && value > 0
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.88f).clip(RoundedCornerShape(26.dp)).background(C.card)
                .border(1.5.dp, GREEN.copy(alpha = 0.6f), RoundedCornerShape(26.dp)),
        ) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(GREEN.copy(alpha = 0.25f), Color.Transparent))).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(GREEN), contentAlignment = Alignment.Center) {
                    Icon(if (editing) Fi.Edit2 else Fi.Plus, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (editing) tx(lang, "Editar botón", "Edit button") else tx(lang, "Nuevo botón rápido", "New quick button"),
                    color = C.fg, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                )
            }
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Vista previa
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(quickBg(color)).border(1.dp, quickBorder(color), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name.ifBlank { tx(lang, "Nombre", "Name") }, color = if (name.isBlank()) C.muted else C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        Text("+$value", color = quickText(color, GREEN), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(tx(lang, "Nombre", "Name"), color = C.muted, fontSize = 12.sp)
                BasicTextField(
                    value = name, onValueChange = { name = it.take(20) }, singleLine = true,
                    textStyle = TextStyle(color = C.fg, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(GREEN),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.bg).border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 13.dp)) {
                            if (name.isEmpty()) Text(tx(lang, "Nombre del botón", "Button name"), color = C.muted, fontSize = 18.sp)
                            inner()
                        }
                    },
                )
                Text(tx(lang, "Puntos", "Points"), color = C.muted, fontSize = 12.sp)
                BasicTextField(
                    value = pts, onValueChange = { v -> pts = v.filter { it.isDigit() }.take(4) }, singleLine = true,
                    textStyle = TextStyle(color = GREEN, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(GREEN),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.bg).border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            if (pts.isEmpty()) Text("0", color = C.muted, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            inner()
                        }
                    },
                )
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 20, 25, 50, 100).forEach { v ->
                        val sel = value == v
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(if (sel) GREEN else C.surface)
                                .border(1.dp, if (sel) GREEN else C.border, RoundedCornerShape(50))
                                .hClickable { pts = v.toString() }.padding(horizontal = 14.dp, vertical = 7.dp),
                        ) { Text("+$v", color = if (sel) Color.Black else C.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Text(tx(lang, "Color", "Color"), color = C.muted, fontSize = 12.sp)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QUICK_COLORS.forEach { hex ->
                        val sel = hex.equals(color, true)
                        val c = quickCustom(hex) ?: GREEN
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(if (hex.isBlank()) GREEN.copy(alpha = 0.3f) else c)
                                .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.25f), CircleShape)
                                .hClickable { color = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hex.isBlank()) Text("A", color = GREEN, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            if (sel && hex.isNotBlank()) Icon(Fi.Check, null, tint = if ((quickCustom(hex)?.luminance() ?: 0f) > 0.45f) Color(0xFF111111) else Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (editing) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, C.destructive, RoundedCornerShape(14.dp)).hClickable(onClick = onDelete).padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Fi.Trash2, null, tint = C.destructive, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tx(lang, "Borrar botón", "Delete button"), color = C.destructive, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(C.input).hClickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text(cancelText, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (valid) GREEN else GREEN.copy(alpha = 0.3f))
                        .hClickable(enabled = valid, bounce = true) { onSave(name, value, color) },
                    contentAlignment = Alignment.Center,
                ) { Text(saveText, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
            }
        }
    }
}
