package com.domino1.marcador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun helpExamples(lang: String): List<String> = listOf(
    tx(lang, "{w}, apunta 25 a Casa", "{w}, add 25 to Home"),
    tx(lang, "{w}, 13 al equipo azul", "{w}, 13 to the blue team"),
    tx(lang, "{w}, 14 a Ana", "{w}, 14 to Ana"),
    tx(lang, "{w}, 20 a Casa y 10 a Visitante", "{w}, 20 to Home and 10 to Guest"),
    tx(lang, "{w}, agrégale (nombre de un botón) a Casa", "{w}, add (a button name) to Home"),
    tx(lang, "{w}, ¿cuántos puntos tiene Casa?", "{w}, how many points does Home have?"),
    tx(lang, "{w}, deshacer", "{w}, undo"),
    tx(lang, "{w}, nueva partida", "{w}, new game"),
)

@Composable
fun AssistantHelpList(lang: String, wake: String) {
    Text(tx(lang, "Toca el micrófono y di la palabra clave seguida de una orden. Ejemplos:", "Tap the microphone and say the wake word followed by a command. Examples:"), color = C.muted, fontSize = 12.sp)
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        helpExamples(lang).forEach { ex ->
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.input).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("“" + ex.replace("{w}", wake) + "”", color = C.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun AssistantHelpDialog(lang: String, wake: String, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(C.card).border(1.5.dp, C.primary.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tx(lang, "Asistente de voz", "Voice assistant"), color = C.primary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(top = 10.dp)) {
                AssistantHelpList(lang, wake)
            }
            Box(
                Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.primary).hClickable(onClick = onClose).padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(tx(lang, "Entendido", "Got it"), color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }
    }
}
