package com.domino1.marcador

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
        Triple("❓", tx(lang, "¿Quieres ver más?", "Want to see more?"), tx(lang, "Abre el Tutorial desde la pantalla principal y descubre todos los detalles paso a paso.", "Open the Tutorial from the main screen and discover every detail step by step.")),
    )
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val tr = rememberInfiniteTransition(label = "wl")
    val bob by tr.animateFloat(-1f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "wb")
    val prog = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, (pages.size - 1).toFloat())
    val accents = listOf(0xFFE0A57E, 0xFF4C8DFF, 0xFFFF5A5F, 0xFFFFC857, 0xFFFFF4E3).map { androidx.compose.ui.graphics.Color(it) }
    val tops = listOf(0xFF1B2433, 0xFF11265A, 0xFF4A1218, 0xFF3A2A0E, 0xFF1A1A2E).map { androidx.compose.ui.graphics.Color(it) }
    val lo = prog.toInt().coerceIn(0, pages.size - 2)
    val fr = (prog - lo).coerceIn(0f, 1f)
    val copper = androidx.compose.ui.graphics.lerp(accents[lo], accents[lo + 1], fr)
    val copperDark = androidx.compose.ui.graphics.lerp(copper, androidx.compose.ui.graphics.Color.Black, 0.28f)
    val topBg = androidx.compose.ui.graphics.lerp(tops[lo], tops[lo + 1], fr)
    val ivory = androidx.compose.ui.graphics.Color(0xFFFFF4E3)
    Box(
        Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(topBg, androidx.compose.ui.graphics.Color(0xFF241A17), androidx.compose.ui.graphics.Color(0xFF120D0B)),
            ),
        ),
    ) {
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(copper.copy(alpha = 0.22f), androidx.compose.ui.graphics.Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(540f, 300f), radius = 1100f,
                ),
            ),
        )
        val split = (prog - 3f).coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = split }.background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(androidx.compose.ui.graphics.Color(0xFF1F4FD8).copy(alpha = 0.55f), androidx.compose.ui.graphics.Color(0xFF12121C).copy(alpha = 0.25f), androidx.compose.ui.graphics.Color(0xFFD62839).copy(alpha = 0.55f)),
                ),
            ),
        )
        DominoBackground("embers", null)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_icon_art), contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    tx(lang, "Omitir", "Skip"), color = ivory, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(copper.copy(alpha = 0.18f)).border(1.dp, copper.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .hClickable(onClick = onDone).padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val off = ((pager.currentPage - i) + pager.currentPageOffsetFraction).let { kotlin.math.abs(it) }.coerceIn(0f, 1f)
                Column(
                    Modifier.fillMaxSize().graphicsLayer { alpha = 1f - off * 0.8f; scaleX = 1f - off * 0.12f; scaleY = 1f - off * 0.12f },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (i == 0) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_icon_art), contentDescription = null,
                            modifier = Modifier.size(190.dp).graphicsLayer { translationY = bob * 10f }.clip(RoundedCornerShape(40.dp)),
                        )
                    } else {
                        Box(
                            Modifier.size(150.dp).graphicsLayer { translationY = bob * 10f }.clip(CircleShape)
                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(copper.copy(alpha = 0.30f), copperDark.copy(alpha = 0.12f))))
                                .border(2.5.dp, copper, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            val ic = when (i) { 1 -> Fi.Plus; 2 -> MicIcon; 3 -> Fi.Trophy; else -> Fi.HelpCircle }
                            androidx.compose.material3.Icon(ic, null, tint = ivory, modifier = Modifier.size(76.dp))
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(androidx.compose.ui.graphics.Color(0xEB161C28))
                            .border(1.5.dp, copper.copy(alpha = 0.85f), RoundedCornerShape(24.dp)).padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(pages[i].second, color = ivory, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text(pages[i].third, color = androidx.compose.ui.graphics.Color(0xFFEADCCB), fontSize = 18.sp, textAlign = TextAlign.Center, lineHeight = 26.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                pages.indices.forEach { i ->
                    val w by animateFloatAsState(if (pager.currentPage == i) 26f else 8f, tween(250), label = "dot")
                    Box(Modifier.height(8.dp).width(w.dp).clip(CircleShape).background(if (pager.currentPage == i) copper else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f)))
                }
            }
            val last = pager.currentPage == pages.size - 1
            Box(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(copper, copperDark)))
                    .hClickable(bounce = true) { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (last) tx(lang, "Empezar", "Start") else tx(lang, "Siguiente", "Next"), color = androidx.compose.ui.graphics.Color(0xFF2A1A12), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
