package com.domino1.marcador

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun teamPlayerNames(team: TournamentTeam?, index: Int, t: Str): Pair<String, String> {
    if (team == null) return "" to ""
    val i = if (index >= 0) index else 0
    val r1 = team.p1.trim().ifEmpty { "Jugador ${i * 2 + 1}" }
    val r2 = team.p2.trim().ifEmpty { "Jugador ${i * 2 + 2}" }
    return translatePlayerName(r1, t) to translatePlayerName(r2, t)
}

private fun addGroupText(t: Str, n: Int): String {
    val raw = t.f("addGroup", n)
    return if (n == 1) {
        raw.replace("parejas", "pareja").replace("pairs", "pair").replace("duplas", "dupla")
            .replace("paires", "paire").replace("coppiae", "coppia").replace("coppie", "coppia")
    } else raw.replace("coppiae", "coppie")
}

@Composable
fun TournamentScreen(vm: TournamentViewModel, t: Str, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsState()
    if (!s.started) TSetup(s, vm, t, modifier) else TBoard(s, vm, t, modifier)
}

// ───────── piezas pequenas ─────────

@Composable
private fun SmallField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    bold: Boolean = false,
    center: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(
            color = C.fg, fontSize = 15.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
        ),
        cursorBrush = SolidColor(C.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(C.input)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        decorationBox = { inner ->
            Box(contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = C.muted, fontSize = 15.sp)
                inner()
            }
        },
    )
}

@Composable
private fun BigButton(text: String, enabled: Boolean = true, color: Color = C.primary, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.height(50.dp).clip(shape)
            .background(if (enabled) color else C.border)
            .hClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Color.Black else C.muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun NumChip(text: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(width = 44.dp, height = 40.dp).clip(shape)
            .background(if (active) C.primary.copy(alpha = 0.18f) else C.card)
            .border(1.5.dp, if (active) C.primary else C.border, shape)
            .hClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (active) C.primary else C.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PLAYER_COLORS.forEach { hex ->
            val on = hex.equals(selected, ignoreCase = true)
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(parseColor(hex))
                    .border(if (on) 2.dp else 0.dp, Color.White, CircleShape)
                    .hClickable { onPick(hex) },
                contentAlignment = Alignment.Center,
            ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text.uppercase(), color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Hearts(total: Int, left: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(total) { i ->
            Text("♥", color = if (i < left) C.destructive else C.border, fontSize = 13.sp)
        }
    }
}

// ───────── Preparar torneo ─────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TSetup(s: TournamentState, vm: TournamentViewModel, t: Str, modifier: Modifier) {
    var groupName by remember { mutableStateOf("") }
    var groupColor by remember { mutableStateOf(PLAYER_COLORS[0]) }
    var groupPairs by remember { mutableStateOf(1) }
    var targetText by remember(s.target) { mutableStateOf(s.target.toString()) }
    val room = MAX_TEAMS - s.teams.size
    val feasible = allyPairingFeasible(s.teams)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text(t["tournamentSetup"], color = C.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        item { FieldLabel(t["groupTitle"]) }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card)
                    .border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallField(groupName, { if (it.length <= 24) groupName = it }, t["teamNamePlaceholder"], Modifier.fillMaxWidth(), bold = true)
                ColorRow(groupColor) { groupColor = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t["groupPairs"], color = C.fg, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.primary, RoundedCornerShape(12.dp)).hClickable { groupPairs = maxOf(1, groupPairs - 1) }, contentAlignment = Alignment.Center) {
                        Text("−", color = C.primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    SmallField(
                        groupPairs.toString(),
                        { v -> val d = v.filter(Char::isDigit); groupPairs = if (d.isEmpty()) 1 else d.toInt().coerceIn(1, 100) },
                        "1", Modifier.width(68.dp).padding(horizontal = 6.dp), KeyboardType.Number, bold = true, center = true,
                    )
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.primary, RoundedCornerShape(12.dp)).hClickable { groupPairs = minOf(100, groupPairs + 1) }, contentAlignment = Alignment.Center) {
                        Text("+", color = C.primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
                BigButton(
                    if (room <= 0) t["groupFull"] else addGroupText(t, minOf(groupPairs, room)),
                    enabled = room > 0, modifier = Modifier.fillMaxWidth(),
                ) {
                    vm.addTeamGroup(groupName, groupColor, minOf(groupPairs, room))
                    groupName = ""
                    groupPairs = 1
                }
            }
        }
        item { FieldLabel(t["livesCount"]) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..10).forEach { n -> NumChip("$n", s.lives == n) { vm.setLives(n) } }
            }
        }
        item { FieldLabel(t["matchTarget"]) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(100, 200).forEach { n -> NumChip("$n", s.target == n) { vm.setMatchTarget(n) } }
                SmallField(
                    targetText,
                    { v ->
                        val d = v.filter(Char::isDigit).take(4)
                        targetText = d
                        d.toIntOrNull()?.let { if (it > 0) vm.setMatchTarget(it) }
                    },
                    "200", Modifier.width(90.dp), KeyboardType.Number, bold = true, center = true,
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t["tournament"].uppercase() + " (${s.teams.size})", color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (s.teams.isNotEmpty()) {
                    Row(Modifier.hClickable { vm.clearTeams() }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Delete, null, tint = C.destructive, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(t["clearAllTeams"], color = C.destructive, fontSize = 13.sp)
                    }
                }
            }
        }
        itemsIndexed(s.teams, key = { _, tm -> tm.id }) { idx, team ->
            Column(
                Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card)
                    .border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(parseColor(team.color)))
                    SmallField(team.name, { vm.setTeamName(team.id, it) }, t["teamNamePlaceholder"], Modifier.weight(1f), bold = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallField(team.p1, { vm.setTeamPlayer(team.id, 1, it) }, translatePlayerName("Jugador ${idx * 2 + 1}", t), Modifier.weight(1f))
                    SmallField(team.p2, { vm.setTeamPlayer(team.id, 2, it) }, translatePlayerName("Jugador ${idx * 2 + 2}", t), Modifier.weight(1f))
                }
                ColorRow(team.color) { vm.setTeamColor(team.id, it) }
                Row(Modifier.hClickable { vm.removeTeam(team.id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Delete, null, tint = C.destructive, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t["removePair"], color = C.destructive, fontSize = 14.sp)
                }
            }
        }
        if (!feasible && s.teams.size >= MIN_TEAMS) {
            item { Text(t["startBlockedAllies"], color = C.destructive, fontSize = 13.sp) }
        }
        item {
            BigButton(t["startTournament"], enabled = feasible, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 30.dp)) {
                vm.startTournament()
            }
        }
    }
}

// ───────── Tablero ─────────

@Composable
private fun HeaderAction(icon: @Composable () -> Unit, label: String, color: Color, onClick: () -> Unit) {
    Column(Modifier.width(66.dp).hClickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Text(label, color = color, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 12.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun TBoard(s: TournamentState, vm: TournamentViewModel, t: Str, modifier: Modifier) {
    val current = s.matches.filter { it.round == s.round }
    val resolved = current.count { it.bId != null && it.winnerId != null }
    val playable = current.count { it.bId != null }
    val anyResolved = resolved > 0
    val roundComplete = current.isNotEmpty() && current.all { it.winnerId != null }
    val champion = s.teams.find { it.id == s.championId }
    fun team(id: String?) = id?.let { i -> s.teams.find { it.id == i } }
    fun idx(id: String?) = s.teams.indexOfFirst { it.id == id }

    var playId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var swapSel by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var notFound by remember { mutableStateOf(false) }
    var highlight by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(highlight) {
        if (highlight != null) {
            delay(2200)
            highlight = null
        }
    }

    fun runSearch() {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return
        val found = current.indexOfFirst { m ->
            listOfNotNull(m.aId, m.bId).any { id ->
                val tm = team(id) ?: return@any false
                val (d1, d2) = teamPlayerNames(tm, idx(id), t)
                listOf(
                    translatePlayerName(tm.name, t), tm.name, tm.p1, tm.p2,
                    translatePlayerName(tm.p1, t), translatePlayerName(tm.p2, t), d1, d2,
                ).any { it.lowercase().contains(q) }
            }
        }
        if (found < 0) {
            notFound = true
            return
        }
        notFound = false
        highlight = current[found].id
        scope.launch { listState.animateScrollToItem(found) }
    }

    @Composable
    fun side(teamId: String, isWinner: Boolean, isLoser: Boolean, mod: Modifier) {
        val tm = team(teamId)
        if (tm == null) {
            Spacer(mod)
            return
        }
        val (p1, p2) = teamPlayerNames(tm, idx(teamId), t)
        val selected = swapSel == teamId
        val shape = RoundedCornerShape(12.dp)
        Column(
            mod.clip(shape)
                .background(if (isWinner) C.primary.copy(alpha = 0.12f) else Color.Transparent)
                .border(if (selected) 2.dp else if (editing) 1.dp else 0.dp, if (selected) C.primary else C.muted, shape)
                .hClickable(enabled = editing) {
                    if (swapSel == null) swapSel = teamId
                    else if (swapSel == teamId) swapSel = null
                    else {
                        vm.swapTeamSlots(swapSel!!, teamId)
                        swapSel = null
                    }
                }
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(parseColor(tm.color)))
            Text(
                translatePlayerName(tm.name, t), color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(if (isLoser) 0.45f else 1f).padding(top = 4.dp),
            )
            Text("$p1 · $p2", color = C.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Hearts(s.lives, tm.lives)
            if (isWinner) {
                Box(Modifier.padding(top = 4.dp).size(18.dp).clip(CircleShape).background(C.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(12.dp))
                }
            }
        }
    }

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(t.f("roundLabel", s.round), color = C.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(t.f("roundProgress", resolved, playable), color = C.muted, fontSize = 13.sp)
            }
            if (!anyResolved && s.championId == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderAction({ Text("←", color = C.destructive, fontSize = 18.sp, fontWeight = FontWeight.Bold) }, t["tournamentBack"], C.destructive) { vm.resetTournament() }
                    HeaderAction(
                        { Text(if (editing) "✓" else "⇄", color = if (editing) C.primary else C.muted, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                        if (editing) t["doneEditing"] else t["swapPairs"], if (editing) C.primary else C.muted,
                    ) { editing = !editing; swapSel = null }
                    if (!editing) {
                        HeaderAction({ Icon(Icons.Filled.Refresh, null, tint = C.muted, modifier = Modifier.size(18.dp)) }, t["shuffleTeams"], C.muted) { vm.regenerateRound() }
                    }
                }
            }
        }
        if (editing) Text(t["swapHint"], color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                .background(C.card).border(1.dp, if (notFound) C.destructive else C.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = if (notFound) C.destructive else C.muted, modifier = Modifier.size(18.dp).hClickable { runSearch() })
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query, onValueChange = { query = it; notFound = false }, singleLine = true,
                textStyle = TextStyle(color = C.fg, fontSize = 15.sp), cursorBrush = SolidColor(C.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(t["tournamentSearchPlaceholder"], color = C.muted, fontSize = 15.sp)
                    inner()
                },
            )
            if (query.isNotEmpty()) {
                Icon(Icons.Filled.Close, null, tint = C.muted, modifier = Modifier.size(18.dp).hClickable { query = ""; notFound = false })
            }
        }
        if (notFound) Text(t.searchNotFound, color = C.destructive, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))

        if (champion != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(16.dp))
                    .background(C.card).border(2.dp, parseColor(champion.color), RoundedCornerShape(16.dp)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("🏆", fontSize = 34.sp)
                Text(t["champion"], color = C.primary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(translatePlayerName(champion.name, t), color = C.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                val (c1, c2) = teamPlayerNames(champion, idx(champion.id), t)
                Text("$c1 · $c2", color = C.muted, fontSize = 14.sp)
                BigButton(t["newTournament"], modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) { vm.resetTournament() }
            }
        }

        LazyColumn(
            state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(current, key = { _, m -> m.id }) { _, m ->
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.animateItem().fillMaxWidth().clip(shape).background(C.card)
                        .border(if (highlight == m.id) 3.dp else 1.dp, if (highlight == m.id) C.primary else C.border, shape)
                        .padding(10.dp),
                ) {
                    if (m.bId == null) {
                        val a = team(m.aId)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(parseColor(a?.color ?: "#22C55E")))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (a != null) translatePlayerName(a.name, t) else "", color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                if (a != null) {
                                    val (b1, b2) = teamPlayerNames(a, idx(a.id), t)
                                    Text(t.f("byeRest", b1 + t["pairJoiner"] + b2), color = C.muted, fontSize = 12.sp)
                                }
                                Text(t["bye"] + " · " + t["byeAdvances"], color = C.primary, fontSize = 12.sp)
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            side(m.aId, m.winnerId == m.aId, m.winnerId == m.bId, Modifier.weight(1f))
                            Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
                                if (m.method == "points" || m.scoreA > 0 || m.scoreB > 0) {
                                    Text("${m.scoreA}-${m.scoreB}", color = C.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                } else Text(t["vs"], color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            side(m.bId, m.winnerId == m.bId, m.winnerId == m.aId, Modifier.weight(1f))
                        }
                        if (!editing) {
                            val done = m.winnerId != null
                            Box(
                                Modifier.padding(top = 10.dp).fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (done) C.input else C.primary).hClickable { playId = m.id },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (done) t["winnerIs"] + ": " + translatePlayerName(team(m.winnerId)?.name ?: "", t) else t["winnerIs"],
                                    color = if (done) C.muted else Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (roundComplete && s.championId == null) {
                item {
                    BigButton(t["nextRound"] + "  →", modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) { vm.nextRound() }
                }
            }
        }
    }

    val playMatch = current.find { it.id == playId && it.bId != null }
    if (playMatch != null) {
        PlayDialog(s, playMatch, vm, t) { playId = null }
    }
}

private val POINT_CHIPS = listOf(5, 10, 15, 25)

@Composable
private fun PlayDialog(s: TournamentState, m: TournamentMatch, vm: TournamentViewModel, t: Str, onClose: () -> Unit) {
    val a = s.teams.find { it.id == m.aId }
    val b = s.teams.find { it.id == m.bId }
    val aIdx = s.teams.indexOfFirst { it.id == m.aId }
    val bIdx = s.teams.indexOfFirst { it.id == m.bId }
    val resolved = m.winnerId != null
    fun nm(tm: TournamentTeam?) = translatePlayerName(tm?.name ?: "", t)

    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.card).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t["playMatch"], color = C.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.Close, null, tint = C.muted, modifier = Modifier.size(22.dp).hClickable(onClick = onClose))
            }
            Text("${nm(a)} ${t["vs"]} ${nm(b)}", color = C.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (resolved) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🏆", fontSize = 30.sp)
                    Text(t["winnerIs"] + ": " + nm(s.teams.find { it.id == m.winnerId }), color = C.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    BigButton(t["matchDone"], modifier = Modifier.fillMaxWidth()) { onClose() }
                    BigButton(t["undo"], color = C.input, modifier = Modifier.fillMaxWidth()) { vm.undoMatch(m.id) }
                }
            } else if (m.method == null) {
                Text(t["chooseMethod"], color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                BigButton(t["methodTap"], modifier = Modifier.fillMaxWidth()) { vm.setMatchMethod(m.id, "tap") }
                BigButton(t["methodPoints"], modifier = Modifier.fillMaxWidth()) { vm.setMatchMethod(m.id, "points") }
            } else if (m.method == "tap") {
                Text(t["tapWinnerHint"], color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                listOf(a to aIdx, b to bIdx).forEach { (tm, i) ->
                    if (tm != null) {
                        val (p1, p2) = teamPlayerNames(tm, i, t)
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).border(2.dp, parseColor(tm.color), shape)
                                .hClickable { vm.resolveMatch(m.id, tm.id) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(nm(tm), color = C.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(p1 + t["pairJoiner"] + p2, color = C.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Hearts(s.lives, tm.lives)
                        }
                    }
                }
                Text(t["chooseMethod"], color = C.muted, fontSize = 13.sp, modifier = Modifier.hClickable { vm.setMatchMethod(m.id, null) }.padding(6.dp))
            } else {
                Text(t.f("reachTarget", s.target), color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                listOf(Triple(a, "a", m.scoreA), Triple(b, "b", m.scoreB)).forEach { (tm, side, score) ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(parseColor(tm?.color ?: "#22C55E")))
                            Text(nm(tm), color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$score", color = C.primary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            POINT_CHIPS.forEach { p ->
                                Box(
                                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(C.primary.copy(alpha = 0.18f))
                                        .border(1.dp, C.primary, RoundedCornerShape(10.dp)).hClickable { vm.addMatchPoints(m.id, side, p) },
                                    contentAlignment = Alignment.Center,
                                ) { Text("+$p", color = C.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                            }
                            Box(
                                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(C.destructive.copy(alpha = 0.15f))
                                    .border(1.dp, C.destructive, RoundedCornerShape(10.dp)).hClickable { vm.addMatchPoints(m.id, side, -5) },
                                contentAlignment = Alignment.Center,
                            ) { Text("−5", color = C.destructive, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Text(t["chooseMethod"], color = C.muted, fontSize = 13.sp, modifier = Modifier.hClickable { vm.setMatchMethod(m.id, null) }.padding(6.dp))
            }
        }
    }
}
