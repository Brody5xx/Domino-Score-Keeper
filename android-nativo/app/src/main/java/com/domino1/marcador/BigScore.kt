package com.domino1.marcador

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Marcador gigante para ver desde lejos. */
@Composable
fun BigScoreDialog(s: GameState, t: Str, onClose: () -> Unit) {
    val totals = computeTotals(s.entries)
    val groups = if (s.mesas > 0) s.players.chunked(2) else listOf(s.players.take(2))
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(C.bg).systemBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                groups.forEach { grp ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        grp.forEach { p ->
                            val total = totals[p.id] ?: 0
                            val col = parseColor(p.color)
                            val shown by animateIntAsState(total, tween(600), label = "big")
                            BoxWithConstraints(
                                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(24.dp)).background(col.copy(alpha = 0.16f))
                                    .border(2.dp, col, RoundedCornerShape(24.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val digits = maxOf(shown.toString().length, 2)
                                val size = (maxWidth.value / (digits * 0.62f)).coerceIn(40f, 170f)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        translatePlayerName(p.name, t), color = col, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                    )
                                    Text("$shown", color = C.fg, fontSize = size.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                    Text(
                                        if (total >= s.target) t.victory else t.remaining(s.target - total),
                                        color = if (total >= s.target) C.primary else C.muted, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(18.dp).size(44.dp).clip(RoundedCornerShape(14.dp)).background(C.card.copy(alpha = 0.85f)).hClickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Fi.X, null, tint = C.fg, modifier = Modifier.size(22.dp)) }
        }
    }
}
