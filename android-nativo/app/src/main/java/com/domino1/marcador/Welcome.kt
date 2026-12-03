package com.domino1.marcador

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeScreen(lang: String, onDone: () -> Unit) {
    val pages = listOf(
        Triple("🎲", tx(lang, "Bienvenido a DOMINO #1", "Welcome to DOMINO #1"), tx(lang, "Lleva el marcador de tus partidas de forma fácil y bonita.", "Keep score of your games in an easy, beautiful way.")),
        Triple("➕", tx(lang, "Anota rápido", "Score fast"), tx(lang, "Toca + para sumar puntos. Crea tus propios botones con los puntos que quieras.", "Tap + to add points. Create your own buttons with any points you like.")),
        Triple("🎤", tx(lang, "Habla con la app", "Talk to the app"), tx(lang, "Activa el micrófono y dile tus anotaciones por voz. Te entiende y te responde.", "Turn on the microphone and say your scores out loud. It understands and answers you.")),
        Triple("🏆", tx(lang, "Estadísticas y logros", "Stats and achievements"), tx(lang, "Mira tus récords y rachas, desbloquea logros y comparte tus resultados.", "See your records and streaks, unlock achievements and share your results.")),
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val tr = rememberInfiniteTransition(label = "wl")
    val bob by tr.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "wb")
    Box(Modifier.fillMaxSize().background(C.bg)) {
        DominoBackground("mesa", null)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    tx(lang, "Omitir", "Skip"), color = C.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).hClickable(onClick = onDone).padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val off = ((pager.currentPage - i) + pager.currentPageOffsetFraction).let { kotlin.math.abs(it) }.coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxSize().graphicsLayer { alpha = 1f - off * 0.8f; scaleX = 1f - off * 0.15f; scaleY = 1f - off * 0.15f },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.size(150.dp).graphicsLayer { translationY = bob * 10f }.clip(CircleShape)
                            .background(C.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { Text(pages[i].first, fontSize = 72.sp) }
                    Spacer(Modifier.height(28.dp))
                    Text(pages[i].second, color = C.fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(pages[i].third, color = C.muted, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 22.sp, modifier = Modifier.padding(horizontal = 12.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                pages.indices.forEach { i ->
                    val w by animateFloatAsState(if (pager.currentPage == i) 26f else 8f, tween(250), label = "dot")
                    Box(Modifier.height(8.dp).width(w.dp).clip(CircleShape).background(if (pager.currentPage == i) C.primary else C.border))
                }
            }
            val last = pager.currentPage == pages.size - 1
            Box(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(C.primary)
                    .hClickable(bounce = true) { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (last) tx(lang, "Empezar", "Start") else tx(lang, "Siguiente", "Next"), color = androidx.compose.ui.graphics.Color.Black, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
