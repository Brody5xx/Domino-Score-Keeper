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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
fun BigScoreDialog(
    s: GameState, t: Str,
    turnLabelOf: (String) -> String?, turnPhaseOf: (String) -> Int, onTurn: (String) -> Unit,
    onClose: () -> Unit,
) {
    val totals = computeTotals(s.entries)
    val groups = if (s.mesas > 0) s.players.chunked(2) else listOf(s.players.take(2))
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(C.bg).systemBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                groups.forEach { grp ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val best = grp.maxOfOrNull { totals[it.id] ?: 0 } ?: 0
                        grp.forEach { p ->
                            val total = totals[p.id] ?: 0
                            val col = parseColor(p.color)
                            val shown by animateIntAsState(total, tween(600), label = "big")
                            val frac by androidx.compose.animation.core.animateFloatAsState((total.toFloat() / s.target).coerceIn(0f, 1f), tween(700), label = "bigbar")
                            val shape = RoundedCornerShape(28.dp)
                            BoxWithConstraints(
                                Modifier.weight(1f).fillMaxSize().clip(shape)
                                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(col.copy(alpha = 0.34f), col.copy(alpha = 0.07f))))
                                    .border(2.5.dp, col, shape),
                                contentAlignment = Alignment.Center,
                            ) {
                                val digits = maxOf(shown.toString().length, 2)
                                val start = (maxWidth.value / (digits * 0.85f)).coerceIn(36f, 150f)
                                var fs by remember(digits, maxWidth) { mutableStateOf(start) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Row(
                                        Modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = 0.22f)).padding(horizontal = 16.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (total > 0 && total == best && grp.size > 1) {
                                            Icon(Fi.Trophy, null, tint = androidx.compose.ui.graphics.Color(0xFFFBBF24), modifier = Modifier.size(20.dp))
                                            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                                        }
                                        Text(
                                            translatePlayerName(p.name, t), color = col, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                        )
                                    }
                                    val tl = turnLabelOf(p.id)
                                    if (tl != null) {
                                        val ph = turnPhaseOf(p.id)
                                        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                                        Box(
                                            Modifier.clip(RoundedCornerShape(12.dp))
                                                .background(when (ph) { 1 -> col; 2 -> Color(0xFFF59E0B); 3 -> C.destructive; else -> col.copy(alpha = 0.18f) })
                                                .hClickable { onTurn(p.id) }.padding(horizontal = 16.dp, vertical = 6.dp),
                                        ) { Text(tl, color = when (ph) { 0 -> col; 3 -> Color.White; else -> Color.Black }, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
                                    }
                                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                                    Text(
                                        "$shown", color = if (total >= s.target) col else C.fg, fontSize = fs.sp, fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                                        onTextLayout = { r -> if (r.hasVisualOverflow && fs > 30f) fs *= 0.9f },
                                    )
                                    androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                                    Box(Modifier.fillMaxWidth(0.8f).height(10.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.35f))) {
                                        Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(RoundedCornerShape(50)).background(col))
                                    }
                                    androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                                    Text(
                                        if (total >= s.target) t.victory else t.remaining(s.target - total),
                                        color = if (total >= s.target) C.primary else C.muted, fontSize = 20.sp, fontWeight = FontWeight.Bold,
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
