package com.domino1.marcador

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.sin

private fun L(lang: String, es: String, en: String) = tx(lang, es, en)

// ───────────── Estadisticas ─────────────

class TeamStat(val name: String, var color: String) {
    var games = 0; var wins = 0; var points = 0; var hands = 0; var best = 0
    var shutouts = 0; var streak = 0; var bestStreak = 0
}

class Record(val value: Int, val who: String, val date: Long)

class StatsResult(
    val teams: List<TeamStat>,
    val dominoBy: List<Pair<String, Int>>,
    val games: Int,
    val hands: Int,
    val bestHand: Record?,
    val biggestMargin: Record?,
    val longest: Int,
    val fastest: Record?,
)

private fun groupsOf(players: List<Player>, mesas: Int): List<List<Player>> =
    if (mesas > 0) players.chunked(2) else listOf(players)

fun computeStats(s: GameState, t: Str): StatsResult {
    val all = ArrayList<PreviousGame>(s.previousGames.filter { it.date > s.statsResetAt }.reversed())
    val curEntries = s.entries.filter { (it.id.take(13).toLongOrNull() ?: 0L) > s.statsResetAt }
    if (curEntries.isNotEmpty()) all.add(PreviousGame("cur", System.currentTimeMillis(), s.players, curEntries, s.target, s.mesas))
    val teams = LinkedHashMap<String, TeamStat>()
    val dom = HashMap<String, Int>()
    var games = 0; var hands = 0; var longest = 0
    var bestHand: Record? = null; var margin: Record? = null; var fastest: Record? = null
    for (g in all) {
        val totals = computeTotals(g.entries)
        for (grp in groupsOf(g.players, g.mesas)) {
            val ids = grp.map { it.id }.toSet()
            val ge = g.entries.filter { !it.deleted && it.playerId in ids }
            if (ge.isEmpty()) continue
            games++
            longest = max(longest, ge.size)
            val sorted = grp.sortedByDescending { totals[it.id] ?: 0 }
            val top = sorted.first()
            val topTotal = totals[top.id] ?: 0
            val won = topTotal >= g.target
            for (p in grp) {
                val nm = translatePlayerName(p.name, t).trim()
                val ts = teams.getOrPut(nm.lowercase()) { TeamStat(nm, p.color) }
                ts.color = p.color
                ts.games++
                val mine = ge.filter { it.playerId == p.id }
                ts.points += totals[p.id] ?: 0
                for (e in mine) {
                    if (e.points > 0) ts.hands++
                    if (e.points > ts.best) ts.best = e.points
                    if (e.points > (bestHand?.value ?: 0)) bestHand = Record(e.points, nm, g.date)
                    if (!e.tie && e.by.isNotBlank()) dom[e.by.trim()] = (dom[e.by.trim()] ?: 0) + 1
                }
                hands += mine.count { it.points > 0 }
                if (won) {
                    if (p.id == top.id) {
                        ts.wins++; ts.streak++; ts.bestStreak = max(ts.bestStreak, ts.streak)
                        if (grp.any { it.id != p.id && (totals[it.id] ?: 0) == 0 }) ts.shutouts++
                        val m = topTotal - (totals[sorted.getOrNull(1)?.id] ?: 0)
                        if (m > (margin?.value ?: -1)) margin = Record(m, nm, g.date)
                        val nHands = mine.size
                        if (fastest == null || nHands < fastest.value) fastest = Record(nHands, nm, g.date)
                    } else ts.streak = 0
                }
            }
        }
    }
    return StatsResult(
        teams.values.sortedByDescending { it.wins }, dom.entries.sortedByDescending { it.value }.map { it.key to it.value },
        games, hands, bestHand, margin, longest, fastest,
    )
}

// ───────────── Pantalla Historial ─────────────

@Composable
fun HistoryDialog(s: GameState, t: Str, vm: GameViewModel, onClose: () -> Unit) {
    var deleteId by remember { mutableStateOf<String?>(null) }
    var clearAll by remember { mutableStateOf(false) }
    var resetStats by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    val lang = s.lang
    val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.88f).dp
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 14.dp).fillMaxWidth()
                .then(if (tab == 1) Modifier.height(maxH) else Modifier.heightIn(max = maxH))
                .clip(RoundedCornerShape(28.dp)).background(C.card)
                .border(1.dp, C.border, RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t.previousGamesTitle, color = C.fg, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).hClickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Fi.X, null, tint = C.muted, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.bg).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(L(lang, "Partidas", "Games"), L(lang, "Estadísticas", "Stats")).forEachIndexed { i, label ->
                    val sel = tab == i
                    val bg by androidx.compose.animation.animateColorAsState(if (sel) C.primary else Color.Transparent, tween(220), label = "tab")
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(11.dp)).background(bg).hClickable { tab = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = if (sel) Color.Black else C.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Crossfade(tab, label = "histTab", modifier = Modifier.weight(1f, fill = tab == 1)) { cur ->
                if (cur == 0) GamesTab(s, t) { deleteId = it } else StatsTab(s, t) { resetStats = true }
            }
            Spacer(Modifier.height(12.dp))
            if (tab == 0 && s.previousGames.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.5.dp, C.destructive, RoundedCornerShape(16.dp))
                        .hClickable { clearAll = true }.padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Fi.Trash2, null, tint = C.destructive, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(t.clearHistory, color = C.destructive, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(10.dp))
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.primary).hClickable(onClick = onClose).padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) { Text(L(lang, "Cerrar", "Close"), color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
    deleteId?.let { id ->
        ConfirmDialog(t.deleteGame, t.confirmDeleteGame, t.deleteConfirm, t, { deleteId = null }) {
            vm.deletePreviousGame(id)
            deleteId = null
        }
    }
    if (resetStats) {
        ConfirmDialog(
            L(lang, "¿Borrar estadísticas?", "Delete stats?"),
            L(lang, "Las estadísticas empiezan de cero. Tus partidas del historial se quedan guardadas.", "Stats start from zero. Your games in the history stay saved."),
            L(lang, "Sí, borrar", "Yes, delete"), t, { resetStats = false },
        ) { vm.resetStats(); resetStats = false }
    }
    if (clearAll) {
        ConfirmDialog(t.clearHistoryTitle, t.clearHistoryMsg, t.clearHistoryConfirm, t, { clearAll = false }) {
            vm.clearPreviousGames()
            clearAll = false
        }
    }
}

@Composable
private fun GamesTab(s: GameState, t: Str, onDelete: (String) -> Unit) {
    if (s.previousGames.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(vertical = 44.dp), contentAlignment = Alignment.Center) {
            Text(t.previousGamesEmpty, color = C.muted, fontSize = 16.sp)
        }
        return
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fmt = remember(s.lang) { SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()) }
    val ls = rememberLazyListState()
    LazyColumn(Modifier.fillMaxWidth().scrollbar(ls), state = ls) {
        if (s.entries.isNotEmpty()) item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(C.primary.copy(alpha = 0.15f)).border(1.dp, C.primary, RoundedCornerShape(14.dp))
                    .hClickable {
                        shareGameImage(ctx, PreviousGame("cur", System.currentTimeMillis(), s.players, s.entries, s.target, s.mesas, if (s.timerStart > 0 && s.mesas == 0) System.currentTimeMillis() - s.timerStart else 0L), t, L(s.lang, "Partida en curso", "Current game"))
                    }.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Fi.Share2, null, tint = C.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(L(s.lang, "Compartir la partida actual", "Share current game"), color = C.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        items(s.previousGames, key = { it.id }) { g ->
            GameCard(g, s.lang, t, fmt, { onDelete(g.id) }, Modifier.animateItem())
        }
    }
}

@Composable
private fun Chevron(open: Boolean, color: Color) {
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(260), label = "chev")
    Canvas(Modifier.size(24.dp).graphicsLayer { rotationZ = rot }) {
        val p = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.38f)
            lineTo(size.width * 0.5f, size.height * 0.64f)
            lineTo(size.width * 0.78f, size.height * 0.38f)
        }
        drawPath(p, color, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Tag(text: String, fg: Color, bg: Color, italic: Boolean = false) {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 9.dp, vertical = 4.dp)) {
        Text(text, color = fg, fontSize = 10.0.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameCard(g: PreviousGame, lang: String, t: Str, fmt: SimpleDateFormat, onDelete: () -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val totals = remember(g) { computeTotals(g.entries) }
    val liveHands = g.entries.count { !it.deleted }
    val topTotal = g.players.maxOfOrNull { totals[it.id] ?: 0 } ?: 0
    val winners = g.players.filter { (totals[it.id] ?: 0) >= g.target && (totals[it.id] ?: 0) == topTotal }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(modifier.fillMaxWidth().animateContentSize(tween(280))) {
        Column(Modifier.fillMaxWidth().hClickable { open = !open }.padding(vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fmt.format(Date(g.date)), color = C.fg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${t.gameTarget}: ${g.target}  ·  $liveHands " + L(lang, "jugadas", "plays") + (if (g.durationMs > 0) "  ·  " + formatDuration(g.durationMs) else ""),
                        color = C.muted, fontSize = 9.5.sp,
                    )
                }
                winners.firstOrNull()?.let { w ->
                    val wc = parseColor(w.color)
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(wc.copy(alpha = 0.16f)).border(1.5.dp, wc, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Fi.Trophy, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(translatePlayerName(w.name, t), color = wc, fontSize = 10.0.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Chevron(open, C.muted)
                Box(Modifier.size(36.dp).hClickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(Fi.Trash2, null, tint = C.destructive, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                g.players.forEach { p ->
                    val pc = parseColor(p.color)
                    val total = totals[p.id] ?: 0
                    val isW = winners.any { it.id == p.id }
                    Row(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(C.bg)
                            .border(1.dp, if (isW) pc.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(pc))
                        Spacer(Modifier.width(6.dp))
                        Text(translatePlayerName(p.name, t), color = pc, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("$total", color = C.fg, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        if (open) {
            val n = g.entries.size
            g.entries.reversed().forEachIndexed { ri, e ->
                val idx = n - ri
                val p = g.players.firstOrNull { it.id == e.playerId }
                val pc = p?.let { parseColor(it.color) } ?: C.muted
                var showHist by remember(e.id) { mutableStateOf(false) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.border))
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("#$idx", color = C.muted, fontSize = 9.5.sp, modifier = Modifier.width(34.dp))
                        Box(Modifier.size(9.dp).clip(CircleShape).background(pc))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            p?.let { translatePlayerName(it.name, t) } ?: "", color = pc, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            textDecoration = if (e.deleted) TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (e.edited) Tag(L(lang, "Editado", "Edited"), C.muted, C.bg, italic = true)
                            if (e.recovered && !e.deleted) Tag(t.recovered, C.primary, C.primary.copy(alpha = 0.16f))
                            if (e.label.isNotBlank()) Tag(e.label, C.primary, C.primary.copy(alpha = 0.16f))
                            else if (e.extra) Tag("Extras", C.primary, C.primary.copy(alpha = 0.16f))
                            if (e.tie) Tag(L(lang, "Empate", "Tie"), C.muted, C.bg)
                            if (e.deleted) Tag(L(lang, "Borrado", "Deleted"), C.destructive, C.destructive.copy(alpha = 0.14f))
                        }
                        Text(
                            "+${e.points}", color = if (e.deleted) C.muted else C.fg, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                            textDecoration = if (e.deleted) TextDecoration.LineThrough else null,
                        )
                        if (e.edited && e.history.isNotEmpty()) {
                            Box(Modifier.size(32.dp).hClickable { showHist = !showHist }, contentAlignment = Alignment.Center) {
                                Icon(Fi.Eye, null, tint = if (showHist) C.primary else C.muted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (showHist && e.history.isNotEmpty()) {
                        Text(
                            e.history.joinToString("  →  ") { "+$it" } + "  →  +${e.points}",
                            color = C.muted, fontSize = 9.5.sp, modifier = Modifier.padding(start = 34.dp, top = 6.dp),
                        )
                    }
                    if (e.by.isNotBlank()) {
                        Text(e.by, color = C.muted, fontSize = 9.5.sp, modifier = Modifier.padding(start = 34.dp, top = 2.dp))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.border))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).hClickable { shareGameImage(ctx, g, t, L(lang, "Resultado de la partida", "Game result")) }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Fi.Share2, null, tint = C.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(L(lang, "Compartir", "Share"), color = C.primary, fontSize = 10.0.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.border))
        }
    }
}

@Composable
private fun StatsTab(s: GameState, t: Str, onReset: () -> Unit) {
    val lang = s.lang
    val st = remember(s.previousGames, s.entries, s.players, s.lang, s.statsResetAt) { computeStats(s, t) }
    if (st.games == 0) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(L(lang, "Juega una partida y aquí verás tus estadísticas", "Play a game and your stats will show here"), color = C.muted, fontSize = 16.sp)
        }
        return
    }
    val fmt = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val sc = rememberScrollState()
    Column(Modifier.fillMaxSize().scrollbar(sc).verticalScroll(sc), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(st.games, L(lang, "Partidas", "Games"), Modifier.weight(1f))
            StatTile(st.hands, L(lang, "Manos", "Hands"), Modifier.weight(1f))
            StatTile(st.bestHand?.value ?: 0, L(lang, "Mejor mano", "Best hand"), Modifier.weight(1f))
        }
        st.teams.forEach { ts -> TeamCard(ts, lang) }
        val shareCtx = androidx.compose.ui.platform.LocalContext.current
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, C.primary, RoundedCornerShape(14.dp)).hClickable { shareStatsImage(shareCtx, st, lang) }.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(L(lang, "Compartir estadísticas", "Share stats"), color = C.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        if (st.dominoBy.isNotEmpty()) {
            Panel(L(lang, "Quién dominó más manos", "Who went out most")) {
                val mx = st.dominoBy.first().second.toFloat()
                st.dominoBy.take(8).forEachIndexed { i, (name, n) ->
                    val frac by animateFloatAsState(n / mx, tween(800), label = "dom")
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = C.muted, fontSize = 13.sp, modifier = Modifier.width(20.dp))
                        Text(name, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(90.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(C.surface)) {
                            Box(Modifier.fillMaxWidth(frac).height(14.dp).clip(RoundedCornerShape(7.dp)).background(if (i == 0) Color(0xFFFBBF24) else C.primary))
                        }
                        Text("$n", color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        Panel(L(lang, "Logros", "Achievements")) {
            val wins = st.teams.sumOf { it.wins }
            val streak = st.teams.maxOfOrNull { it.bestStreak } ?: 0
            val list = listOf(
                Triple("🏆", L(lang, "Primera victoria", "First win"), wins >= 1),
                Triple("🔥", L(lang, "Racha de 3", "3-win streak"), streak >= 3),
                Triple("💥", L(lang, "Mano de 50", "50-point hand"), (st.bestHand?.value ?: 0) >= 50),
                Triple("⚡", L(lang, "Victoria rápida", "Quick win"), (st.fastest?.value ?: 99) <= 5),
                Triple("🎲", L(lang, "10 partidas", "10 games"), st.games >= 10),
                Triple("🌟", L(lang, "50 partidas", "50 games"), st.games >= 50),
            )
            list.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (icon, name, ok) ->
                        val sc by animateFloatAsState(if (ok) 1f else 0.96f, tween(600), label = "ach")
                        Row(
                            Modifier.weight(1f).graphicsLayer { scaleX = sc; scaleY = sc }.clip(RoundedCornerShape(12.dp))
                                .background(if (ok) C.primary.copy(alpha = 0.16f) else C.surface)
                                .border(1.dp, if (ok) C.primary else C.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (ok) icon else "🔒", fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(name, color = if (ok) C.fg else C.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        }
                    }
                }
            }
        }
        Panel(L(lang, "Récords", "Records")) {
            st.bestHand?.let { RecordRow(Fi.Star, L(lang, "Mejor mano", "Best hand"), "+${it.value}  ·  ${it.who}  ·  ${fmt.format(Date(it.date))}") }
            st.biggestMargin?.let { RecordRow(Fi.Trophy, L(lang, "Mayor diferencia", "Biggest margin"), "${it.value}  ·  ${it.who}") }
            st.fastest?.let { RecordRow(Fi.Check, L(lang, "Victoria más rápida", "Fastest win"), "${it.value} " + L(lang, "anotaciones", "entries") + "  ·  ${it.who}") }
            RecordRow(Fi.Archive, L(lang, "Partida más larga", "Longest game"), "${st.longest} " + L(lang, "anotaciones", "entries"))
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, C.destructive, RoundedCornerShape(14.dp)).hClickable(onClick = onReset).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Fi.Trash2, null, tint = C.destructive, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(L(lang, "Borrar estadísticas", "Delete stats"), color = C.destructive, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(18.dp)).padding(14.dp)) {
        Text(title, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun RecordRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, color = C.muted, fontSize = 12.sp)
            Text(value, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatTile(value: Int, label: String, modifier: Modifier) {
    val v by animateIntAsState(value, tween(900), label = "tile")
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(16.dp)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$v", color = C.primary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = C.muted, fontSize = 12.sp)
    }
}

@Composable
private fun TeamCard(ts: TeamStat, lang: String) {
    val col = parseColor(ts.color)
    val rate = if (ts.games == 0) 0f else ts.wins.toFloat() / ts.games
    val frac by animateFloatAsState(rate, tween(900), label = "rate")
    val avg = if (ts.hands == 0) 0 else ts.points / ts.hands
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.card).border(1.5.dp, col.copy(alpha = 0.7f), RoundedCornerShape(18.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ts.name, color = col, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(rate * 100).toInt()}%", color = col, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.surface)) {
            Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(RoundedCornerShape(5.dp)).background(col))
        }
        Spacer(Modifier.height(10.dp))
        Row {
            MiniStat("${ts.wins}/${ts.games}", L(lang, "Victorias", "Wins"), Modifier.weight(1f))
            MiniStat("$avg", L(lang, "Prom. mano", "Avg hand"), Modifier.weight(1f))
            MiniStat("+${ts.best}", L(lang, "Mejor", "Best"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row {
            MiniStat("${ts.bestStreak}", L(lang, "Mejor racha", "Best streak"), Modifier.weight(1f))
            MiniStat("${ts.streak}", L(lang, "Racha actual", "Current streak"), Modifier.weight(1f))
            MiniStat("${ts.shutouts}", L(lang, "Sin anotar", "Shutouts"), Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = C.fg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = C.muted, fontSize = 11.sp, maxLines = 1)
    }
}

// ───────────── Confeti y aviso de record ─────────────

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(3600, easing = LinearEasing)) }
    val seeds = remember { List(90) { floatArrayOf(Math.random().toFloat(), Math.random().toFloat(), Math.random().toFloat(), Math.random().toFloat()) } }
    val colors = remember { listOf(Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF22C55E), Color(0xFFFBBF24), Color(0xFFA855F7), Color(0xFFEC4899)) }
    Canvas(modifier.fillMaxSize()) {
        val t = p.value
        seeds.forEachIndexed { i, sd ->
            val delay = sd[0] * 0.35f
            val tt = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (tt <= 0f) return@forEachIndexed
            val x = sd[1] * size.width + sin((tt * 6f + sd[2] * 6f).toDouble()).toFloat() * 26f
            val y = -30f + tt * (size.height + 60f) * (0.7f + sd[3] * 0.5f)
            val w = 10f + sd[2] * 10f
            val alpha = if (tt > 0.8f) (1f - tt) / 0.2f else 1f
            rotate(degrees = tt * 540f * (sd[3] + 0.5f), pivot = Offset(x, y)) {
                drawRect(colors[i % colors.size].copy(alpha = alpha), topLeft = Offset(x - w / 2, y - w / 4), size = Size(w, w / 2))
            }
        }
    }
}

fun bestHandBefore(s: GameState): Int {
    var b = 0
    for (g in s.previousGames) for (e in g.entries) if (!e.deleted && e.points > b) b = e.points
    for (e in s.entries.dropLast(1)) if (!e.deleted && e.points > b) b = e.points
    return b
}

fun shareStatsImage(ctx: android.content.Context, st: StatsResult, lang: String) {
    try {
        val teams = st.teams.take(8)
        val w = 1080
        val h = 420 + teams.size * 200
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF171726.toInt(), 0xFF07070C.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.textAlign = android.graphics.Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        p.color = 0xFF22C55E.toInt(); p.textSize = 78f
        c.drawText("DOMINO #1", w / 2f, 130f, p)
        p.color = 0xFFAAAABB.toInt(); p.textSize = 40f; p.typeface = android.graphics.Typeface.DEFAULT
        c.drawText(L(lang, "Estadísticas", "Stats") + "  ·  " + st.games + " " + L(lang, "partidas", "games") + "  ·  " + st.hands + " " + L(lang, "manos", "hands"), w / 2f, 205f, p)
        var y = 260f
        for (ts in teams) {
            val col = android.graphics.Color.parseColor(ts.color)
            val rate = if (ts.games == 0) 0 else ts.wins * 100 / ts.games
            val r = android.graphics.RectF(60f, y, w - 60f, y + 175f)
            p.style = android.graphics.Paint.Style.FILL
            p.color = (col and 0x00FFFFFF) or 0x33000000
            c.drawRoundRect(r, 40f, 40f, p)
            p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = 5f; p.color = col
            c.drawRoundRect(r, 40f, 40f, p)
            p.style = android.graphics.Paint.Style.FILL
            p.textAlign = android.graphics.Paint.Align.LEFT
            p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            p.color = col; p.textSize = 54f
            c.drawText(ts.name.let { if (it.length > 14) it.take(13) + "…" else it }, 100f, y + 72f, p)
            p.color = 0xFFAAAABB.toInt(); p.textSize = 34f; p.typeface = android.graphics.Typeface.DEFAULT
            c.drawText("${ts.wins}/${ts.games} " + L(lang, "victorias", "wins") + "  ·  " + L(lang, "mejor", "best") + " +${ts.best}  ·  " + L(lang, "racha", "streak") + " ${ts.bestStreak}", 100f, y + 132f, p)
            p.textAlign = android.graphics.Paint.Align.RIGHT
            p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            p.color = 0xFFFFFFFF.toInt(); p.textSize = 90f
            c.drawText("$rate%", w - 100f, y + 112f, p)
            y += 200f
        }
        val dir = java.io.File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = java.io.File(dir, "domino_estadisticas.png")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(android.content.Intent.createChooser(i, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {}
}

@Composable
fun FallingDominoes(modifier: Modifier = Modifier) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(4200, easing = LinearEasing)) }
    val seeds = remember { List(14) { floatArrayOf(Math.random().toFloat(), Math.random().toFloat(), Math.random().toFloat(), Math.random().toFloat()) } }
    Canvas(modifier.fillMaxSize()) {
        val t = p.value
        seeds.forEachIndexed { i, sd ->
            val delay = sd[0] * 0.4f
            val tt = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (tt <= 0f) return@forEachIndexed
            val w = 38f + sd[2] * 22f
            val h = w * 2f
            val x = sd[1] * size.width
            val y = -h + tt * (size.height + h * 2) * (0.75f + sd[3] * 0.4f)
            val alpha = if (tt > 0.85f) (1f - tt) / 0.15f else 1f
            rotate(degrees = tt * 360f * (if (i % 2 == 0) 1 else -1) * (0.5f + sd[3]), pivot = Offset(x, y)) {
                drawRoundRect(Color(0xFFF5F0E1).copy(alpha = alpha), Offset(x - w / 2, y - h / 2), Size(w, h), CornerRadius(w * 0.18f))
                drawLine(Color(0xFF2B2418).copy(alpha = alpha), Offset(x - w * 0.38f, y), Offset(x + w * 0.38f, y), strokeWidth = 3f)
                val pr = w * 0.07f
                val a = 1 + (i % 3) * 2
                for (k in 0 until a.coerceAtMost(3)) drawCircle(Color.Black.copy(alpha = alpha), pr, Offset(x - w * 0.18f + k * w * 0.18f, y - h * 0.25f))
                for (k in 0 until (1 + (i + 1) % 3).coerceAtMost(3)) drawCircle(Color.Black.copy(alpha = alpha), pr, Offset(x - w * 0.18f + k * w * 0.18f, y + h * 0.25f))
            }
        }
    }
}
