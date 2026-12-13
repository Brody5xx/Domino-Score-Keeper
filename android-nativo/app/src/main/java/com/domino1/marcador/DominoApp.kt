package com.domino1.marcador

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun lastWinners(s: GameState): Set<String> {
    val groups: List<List<Player>> = when {
        s.mesas > 0 -> (0 until s.mesas).map {
            listOfNotNull(s.players.getOrNull(it * 2), s.players.getOrNull(it * 2 + 1))
        }
        s.players.size == 2 -> listOf(s.players)
        else -> emptyList()
    }
    val out = HashSet<String>()
    for (g in groups) {
        val ids = g.map { it.id }.toSet()
        val e = s.entries.lastOrNull { !it.deleted && !it.tie && it.playerId in ids }
        if (e != null) out.add(e.playerId)
    }
    return out
}

@Composable
fun DominoApp(vm: GameViewModel, tvm: TournamentViewModel) {
    val real by vm.state.collectAsState()
    val ts by tvm.state.collectAsState()
    var tutStep by remember { mutableStateOf<Int?>(null) }
    val tournamentOn = ts.active && tutStep == null
    val demo = remember(real.lang) { tutorialDemoState(real.lang) }
    val s = if (tutStep != null) demo.copy(lang = real.lang, bgTheme = real.bgTheme, customBgUri = real.customBgUri, bgFit = real.bgFit, textSize = real.textSize) else real
    val t = remember(s.lang) { strings(s.lang) }
    val totals = remember(s.entries) { computeTotals(s.entries) }
    val glow = remember(s.players, s.entries, s.mesas) { lastWinners(s) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val undoSnap by vm.undoAvailable.collectAsState()
    LaunchedEffect(undoSnap) {
        if (undoSnap != null) {
            kotlinx.coroutines.delay(7000)
            vm.clearUndo()
        }
    }
    var turnOwner by remember { mutableStateOf<String?>(null) }
    var turnEnd by remember { mutableStateOf(0L) }
    var turnNow by remember { mutableStateOf(0L) }
    var turnExpired by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(s.entries.size, s.turnSeconds) { turnOwner = null; turnExpired = null }
    LaunchedEffect(turnOwner, turnEnd) {
        if (turnOwner != null) {
            var lastBeep = -1L
            while (true) {
                val now = android.os.SystemClock.elapsedRealtime()
                turnNow = now
                val left = turnEnd - now
                if (left <= 0) {
                    turnExpired = turnOwner
                    turnOwner = null
                    if (real.soundOn) turnBeep(true)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    break
                }
                val secsLeft = (left + 999) / 1000
                if (secsLeft <= 5 && secsLeft != lastBeep) {
                    lastBeep = secsLeft
                    if (real.soundOn) turnBeep(false)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                kotlinx.coroutines.delay(100)
            }
        }
    }
    var confetti by remember { mutableStateOf(false) }
    val winCount = s.players.count { (totals[it.id] ?: 0) >= s.target }
    var prevWinCount by remember { mutableStateOf(winCount) }
    LaunchedEffect(winCount) {
        if (winCount > prevWinCount && tutStep == null) {
            confetti = true
            kotlinx.coroutines.delay(3800)
            confetti = false
        }
        prevWinCount = winCount
    }
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    var voiceSize by remember { mutableStateOf(s.entries.size) }
    LaunchedEffect(s.entries.size) {
        val e = s.entries.lastOrNull()
        if (s.entries.size > voiceSize && e != null && !e.deleted && s.voiceOn && !Voice.suppressAuto && tutStep == null) {
            Voice.speak(Voice.scoreText(s, t, e.playerId), s.lang)
        }
        voiceSize = s.entries.size
    }
    var recordPts by remember { mutableStateOf<Int?>(null) }
    var prevSize by remember { mutableStateOf(s.entries.size) }
    LaunchedEffect(s.entries.size) {
        recordPts = null
        val e = s.entries.lastOrNull()
        if (s.entries.size > prevSize && e != null && !e.deleted && tutStep == null && s.previousGames.isNotEmpty() && e.points > bestHandBefore(s)) {
            recordPts = e.points
            kotlinx.coroutines.delay(3200)
            recordPts = null
        }
        prevSize = s.entries.size
    }
    var comment by remember { mutableStateOf<String?>(null) }
    var prevCommentSize by remember { mutableStateOf(s.entries.size) }
    LaunchedEffect(s.entries.size) {
        val e = s.entries.lastOrNull()
        if (s.entries.size > prevCommentSize && e != null && !e.deleted && tutStep == null && recordPts == null) {
            val before = computeTotals(s.entries.dropLast(1))
            val after = computeTotals(s.entries)
            val me = e.playerId
            val b = before[me] ?: 0
            val a = after[me] ?: 0
            val others = (if (s.mesas > 0) s.players.drop(s.players.indexOfFirst { it.id == me } / 2 * 2).take(2) else s.players).filter { it.id != me }
            val bestOther = others.maxOfOrNull { after[it.id] ?: 0 } ?: 0
            val bestOtherBefore = others.maxOfOrNull { before[it.id] ?: 0 } ?: 0
            val remBefore = s.target - b
            val remAfter = s.target - a
            val msg = when {
                a >= s.target -> null
                bestOtherBefore - b >= 50 && a > bestOther -> tx(s.lang, "¡Remontada!", "What a comeback!")
                remAfter in 1..20 && remBefore > 20 -> tx(s.lang, "¡Faltan {n}!", "{n} to go!").replace("{n}", remAfter.toString())
                a > 0 && a == bestOther && b != bestOtherBefore -> tx(s.lang, "¡Empate!", "All tied!")
                e.points >= 40 -> tx(s.lang, "¡Qué mano!", "Great hand!")
                else -> null
            }
            if (msg != null) {
                comment = msg
                kotlinx.coroutines.delay(2600)
                comment = null
            }
        }
        prevCommentSize = s.entries.size
    }
    val listState = rememberLazyListState()
    var glowMesa by remember { mutableStateOf(-1) }
    var glowTick by remember { mutableStateOf(0) }
    val glowAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(glowTick) {
        if (glowTick > 0) {
            glowAlpha.snapTo(0f)
            glowAlpha.animateTo(1f, tween(320))
            glowAlpha.animateTo(0.35f, tween(520))
            glowAlpha.animateTo(1f, tween(520))
            kotlinx.coroutines.delay(600)
            glowAlpha.animateTo(0f, tween(700))
            glowMesa = -1
        }
    }

    var addFor by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ScoreEntry?>(null) }
    var renameFor by remember { mutableStateOf<String?>(null) }
    var restartMesaIdx by remember { mutableStateOf<Int?>(null) }
    var showRestart by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showBig by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    // ── Asistente de voz ──
    val sNow by androidx.compose.runtime.rememberUpdatedState(s)
    var pendingPts by remember { mutableStateOf(0) }
    var pendingQuick by remember { mutableStateOf<QuickButton?>(null) }
    var pendingConfirm by remember { mutableStateOf(false) }
    var showAssistHelp by remember { mutableStateOf(false) }
    val assistant = remember {
        VoiceAssistant(appCtx, { sNow.lang }, { sNow.wakeWord }, {
            val st = sNow
            val tt = strings(st.lang)
            st.players.flatMap { listOf(translatePlayerName(it.name, tt)) + it.members } + st.quickButtons.map { it.name }
        }) { text, done ->
            val cs = sNow
            val ct = strings(cs.lang)
            fun addFor(p: Player, pts: Int, qb: QuickButton? = null, who: String = ""): String {
                if (qb != null) vm.addEntry(p.id, pts, true, false, "", qb.name)
                else vm.addEntry(p.id, pts, extra = false, tie = false)
                pendingPts = 0
                pendingQuick = null
                val nm = who.ifBlank { translatePlayerName(p.name, ct) }
                return (if (qb != null) qb.name + ". " else "") + tx(cs.lang, "{n} puntos más para {who}", "{n} more points for {who}")
                    .replace("{n}", pts.toString()).replace("{who}", nm)
            }
            fun undoLast(): String {
                val last = cs.entries.lastOrNull { !it.deleted }
                return if (last != null) { vm.deleteEntry(last.id); tx(cs.lang, "Anotación borrada", "Entry removed") }
                else tx(cs.lang, "No hay anotaciones", "No entries")
            }
            val normText = normalizeText(text)
            if (pendingConfirm) {
                pendingConfirm = false
                val yes = normText.split(" ").any { it in setOf("si", "yes", "oui", "sim", "claro", "dale", "ok", "okay", "vale", "confirmo", "seguro", "sure") }
                if (yes) { vm.restartAll(); done(tx(cs.lang, "Partida nueva", "New game"), false) }
                else done(tx(cs.lang, "Cancelado", "Cancelled"), false)
                return@VoiceAssistant
            }
            if (listOf("nueva partida", "new game", "nouvelle partie", "nuova partita", "nova partida", "empezar de nuevo", "reiniciar").any { normText.contains(it) }) {
                pendingConfirm = true
                done(tx(cs.lang, "¿Empezar una partida nueva? Di sí para confirmar", "Start a new game? Say yes to confirm"), true)
                return@VoiceAssistant
            }
            val pq = pendingQuick
            if (pq != null) {
                val tm = findTeam(normText, cs, ct)
                if (tm != null) { done(addFor(tm.first, pq.points, pq, tm.third), false); return@VoiceAssistant }
            } else if (pendingPts > 0) {
                val tm = findTeam(normText, cs, ct)
                if (tm != null) { done(addFor(tm.first, pendingPts, null, tm.third), false); return@VoiceAssistant }
            }
            val quick = cs.quickButtons.firstOrNull { q ->
                val n = normalizeText(q.name)
                n.isNotEmpty() && (" $normText ").contains(" $n ")
            }
            if (quick != null) {
                val tm = findTeam(normText, cs, ct)
                if (tm != null) { val m = addFor(tm.first, quick.points, quick, tm.third); AiBrain.remember(text, m); done(m, false); return@VoiceAssistant }
            }
            val r = parseCommand(text, cs, ct)
            val simple = teamsMentioned(normText, cs, ct) <= 1 && Regex("\\d+").findAll(normText).count() <= 1 && !(" " + normText + " ").contains(" y ") && !(" " + normText + " ").contains(" and ")
            if (r.kind == CMD_ADD && (simple || !cs.aiOn)) { val m = addFor(cs.players.first { it.id == r.playerId }, r.pts, null, r.who); AiBrain.remember(text, m); done(m, false); return@VoiceAssistant }
            if (r.kind == CMD_UNDO) { val m = undoLast(); AiBrain.remember(text, m); done(m, false); return@VoiceAssistant }
            fun offline() {
                when (r.kind) {
                    else -> if (quick != null) { pendingQuick = quick; done(tx(cs.lang, "¿A qué equipo?", "Which team?"), true) } else when (r.kind) {
                    CMD_NEED_TEAM -> { pendingPts = r.pts; done(tx(cs.lang, "¿A qué equipo?", "Which team?"), true) }
                    CMD_SCORE -> done(dictateText(cs, ct), false)
                    else -> { pendingPts = 0; done(tx(cs.lang, "No entendí", "I did not understand"), false) }
                    }
                }
            }
            if (!cs.aiOn) { offline(); return@VoiceAssistant }
            AiBrain.ask(cs, ct, text) { o ->
                if (o == null) { offline(); return@ask }
                pendingPts = 0
                pendingQuick = null
                val reply = o.optString("reply", "")
                val acts = o.optJSONArray("actions") ?: org.json.JSONArray().put(o)
                val parts = ArrayList<String>()
                var keep = false
                var unclear = false
                for (k in 0 until acts.length()) {
                    val a = acts.optJSONObject(k) ?: continue
                    val qbAi = cs.quickButtons.firstOrNull { it.id == a.optString("button") }
                    val team = cs.players.firstOrNull { it.id == a.optString("team") }
                    val pts = a.optInt("points", 0)
                    when (a.optString("action")) {
                        "add" -> if (team != null && (qbAi != null || pts in 1..999)) parts.add(addFor(team, qbAi?.points ?: pts, qbAi, a.optString("who"))) else unclear = true
                        "undo" -> parts.add(undoLast())
                        "target" -> if (pts in 10..9999) { vm.setTarget(pts); parts.add(reply.ifBlank { pts.toString() }) }
                        "rename" -> {
                            val nn = a.optString("name").trim()
                            if (team != null && nn.isNotEmpty()) { vm.setPlayerName(team.id, nn); parts.add(reply.ifBlank { nn }) }
                        }
                    }
                }
                val msg = if (parts.isNotEmpty()) parts.joinToString(". ")
                else { keep = true; reply.ifBlank { if (unclear) tx(cs.lang, "¿A qué equipo?", "Which team?") else tx(cs.lang, "No entendí", "I did not understand") } }
                AiBrain.remember(text, msg)
                done(msg, keep)
            }
        }
    }
    var prevWin3 by remember { mutableStateOf(winCount) }
    LaunchedEffect(winCount) {
        if (winCount > prevWin3 && tutStep == null && real.soundOn && System.currentTimeMillis() - Sfx.lastWinAt > 2000) {
            val w = glow.firstOrNull()
            if (w != null) Sfx.play(Sfx.spec(real, w, "win"))
        }
        prevWin3 = winCount
    }
    var prevWin2 by remember { mutableStateOf(winCount) }
    LaunchedEffect(winCount) {
        if (winCount > prevWin2 && assistant.active && tutStep == null) {
            kotlinx.coroutines.delay(2300)
            val names = glow.mapNotNull { id -> s.players.firstOrNull { it.id == id } }.joinToString(" / ") { translatePlayerName(it.name, t) }
            if (names.isNotBlank()) Voice.speak(tx(s.lang, "{who} ganó la partida", "{who} won the game").replace("{who}", names), s.lang)
        }
        prevWin2 = winCount
    }
    val micPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { ok -> if (ok) assistant.start() }
    val assistLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(assistLifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) assistant.stop()
        }
        assistLifecycle.addObserver(obs)
        onDispose { assistLifecycle.removeObserver(obs); assistant.stop() }
    }
    val micPulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "mic")
    val micScale by micPulse.animateFloat(
        1f, 1.18f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "micScale",
    )

    fun partnerOf(id: String): Player? {
        val i = s.players.indexOfFirst { it.id == id }
        if (i < 0) return null
        return s.players.getOrNull(if (i % 2 == 0) i + 1 else i - 1)
    }

    fun turnLabelFor(id: String): String? =
        if (s.turnSeconds > 0 && tutStep == null) {
            if (turnOwner == id) turnLabel(turnEnd - turnNow) else if (turnExpired == id) "0:00" else turnLabel(s.turnSeconds * 1000L)
        } else null

    fun turnPhaseFor(id: String): Int = when {
        turnExpired == id -> 3
        turnOwner == id -> if (turnEnd - turnNow <= 10_000) 2 else 1
        else -> 0
    }

    fun turnClick(id: String) {
        if (turnExpired == id) turnExpired = null
        else if (turnOwner == id) turnOwner = null
        else {
            turnExpired = null
            turnOwner = id
            turnEnd = android.os.SystemClock.elapsedRealtime() + s.turnSeconds * 1000L
            turnNow = android.os.SystemClock.elapsedRealtime()
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    @Composable
    fun card(p: Player, modifier: Modifier) {
        val list = s.entries.withIndex().filter { it.value.playerId == p.id }
        PlayerCard(
            player = p,
            name = translatePlayerName(p.name, t),
            total = totals[p.id] ?: 0,
            target = s.target,
            entries = list.map { it.index to it.value }.let { l -> l.mapIndexed { n, pair -> (n + 1) to pair.second } },
            glow = p.id in glow,
            leading = run {
                val mine = totals[p.id] ?: 0
                val group = if (s.mesas > 0) {
                    val i = s.players.indexOfFirst { it.id == p.id } / 2
                    s.players.drop(i * 2).take(2)
                } else s.players
                val others = group.filter { it.id != p.id }.map { totals[it.id] ?: 0 }
                mine > 0 && others.isNotEmpty() && others.all { mine > it } && mine < s.target
            },
            t = t,
            modifier = modifier,
            turnLabel = turnLabelFor(p.id),
            turnPhase = turnPhaseFor(p.id),
            onTurn = { turnClick(p.id) },
            onRename = { renameFor = p.id },
            onAdd = { addFor = p.id },
            onEdit = { editing = it },
            onDelete = {
                vm.deleteEntry(it.id)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
        )
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        DominoBackground(s.bgTheme, s.customBgUri, s.bgFit)
        if (confetti && tutStep == null) Box(Modifier.fillMaxSize().zIndex(6f)) { if (!Perf.low) FallingDominoes(); Confetti() }
        androidx.compose.animation.AnimatedVisibility(
            visible = recordPts != null && tutStep == null,
            enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 8.dp).zIndex(7f),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(C.card).border(1.5.dp, Color(0xFFFBBF24), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Fi.Star, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text((if (s.lang == "en" || s.lang == "fr") "New record! Best hand +" else "¡Nuevo récord! Mejor mano +") + (recordPts ?: 0), color = Color(0xFFFBBF24), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = comment != null && recordPts == null && tutStep == null,
            enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.5f)) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 8.dp).zIndex(7f),
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(20.dp)).background(C.card).border(1.5.dp, C.primary, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
            ) { Text(comment ?: "", color = C.primary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = (assistant.failed || assistant.thinking || assistant.commandMode || assistant.reply.isNotBlank()) && assistant.active.or(assistant.failed) && tutStep == null,
            enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 70.dp, start = 24.dp, end = 24.dp).zIndex(7f),
        ) {
            val line = when {
                assistant.failed -> tx(s.lang, "Micrófono o reconocimiento de voz no disponible", "Microphone or speech recognition unavailable")
                assistant.thinking -> tx(s.lang, "Pensando…", "Thinking…")
                assistant.reply.isNotBlank() -> assistant.reply
                assistant.commandMode -> tx(s.lang, "Te escucho…", "Listening…")
                else -> ""
            }
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(C.card)
                    .border(1.5.dp, if (assistant.failed) C.destructive else C.primary, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (assistant.thinking || assistant.commandMode) MicWave(C.primary)
                else Icon(MicIcon, null, tint = if (assistant.failed) C.destructive else C.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(line, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (assistant.heard.isNotBlank() && !assistant.failed) Text("“" + assistant.heard + "”", color = C.muted, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = undoSnap != null && tutStep == null,
            enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 16.dp).zIndex(5f),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(C.card).border(1.dp, C.primary, RoundedCornerShape(14.dp))
                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Fi.RotateCcw, null, tint = C.muted, modifier = Modifier.size(18.dp))
                TextButton(onClick = { vm.undoReset(); if (real.soundOn) Sfx.undo(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) {
                    Text(t["undo"].uppercase(), color = C.primary, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 640.dp).fillMaxSize().systemBarsPadding().imePadding()) {
            // ── Barra de arriba: metas ──
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (tournamentOn) {
                    Icon(Fi.Trophy, null, tint = C.primary, modifier = Modifier.size(22.dp))
                    Text(t["tournamentMode"], color = C.primary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                } else {
                    val isCustom = s.target != 100 && s.target != 200
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (s.timerOn && s.timerStart > 0 && s.mesas == 0) {
                            var now by remember { mutableStateOf(System.currentTimeMillis()) }
                            LaunchedEffect(s.timerStart) {
                                while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
                            }
                            Text(
                                formatDuration(now - s.timerStart), color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TargetChip("100", s.target == 100) { vm.setTarget(100) }
                            TargetChip("200", s.target == 200, Modifier.tutTag("chip200")) { vm.setTarget(200) }
                            TargetChip(if (isCustom) s.target.toString() else "...", isCustom, Modifier.tutTag("chipCustom")) { showCustom = true }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.tutTag("speak").size(38.dp).clip(RoundedCornerShape(10.dp)).background(C.card)
                        .border(1.dp, C.border, RoundedCornerShape(10.dp))
                        .hClickable { Voice.speak(dictateText(s, t), s.lang) },
                    contentAlignment = Alignment.Center,
                ) { Icon(VolumeIcon, null, tint = C.primary, modifier = Modifier.size(20.dp)) }
                Box(
                    Modifier.tutTag("mic").size(38.dp)
                        .graphicsLayer { if (assistant.active) { scaleX = micScale; scaleY = micScale } }
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (assistant.active) C.primary.copy(alpha = 0.18f) else C.card)
                        .border(if (assistant.active) 2.dp else 1.dp, if (assistant.active) C.primary else C.border, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (assistant.active) assistant.stop()
                                    else if (androidx.core.content.ContextCompat.checkSelfPermission(appCtx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) { turnBeep(false); assistant.start() }
                                    else micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                                },
                                onLongPress = { showAssistHelp = true },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(MicIcon, null, tint = if (assistant.active) C.primary else C.muted, modifier = Modifier.size(20.dp)) }
                Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(t["tournamentShort"], color = C.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
                    Box(
                        Modifier.tutTag("trophy").size(38.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (tournamentOn) C.primary.copy(alpha = 0.10f) else C.card)
                            .border(1.dp, if (tournamentOn) C.primary else C.border, RoundedCornerShape(10.dp))
                            .hClickable { tvm.setActive(!ts.active) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Fi.Trophy, null, tint = if (tournamentOn) C.primary else C.muted, modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.width(2.dp))
                Box(
                    Modifier.tutTag("settings").size(38.dp).clip(RoundedCornerShape(10.dp)).background(C.card)
                        .border(1.dp, C.border, RoundedCornerShape(10.dp))
                        .hClickable { showSettings = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Fi.Settings, null, tint = C.muted, modifier = Modifier.size(20.dp)) }
            }

            if (s.seriesBestOf > 0 && s.mesas == 0 && s.players.size == 2 && !tournamentOn) {
                val wins = remember(s.previousGames, s.seriesStart) { seriesWins(s) }
                val need = s.seriesBestOf / 2 + 1
                val a = s.players[0]
                val b = s.players[1]
                val wa = wins[a.name.trim().lowercase()] ?: 0
                val wb = wins[b.name.trim().lowercase()] ?: 0
                val champ = if (wa >= need) a else if (wb >= need) b else null
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
                        .background(Color(0x66000000)).border(1.dp, if (champ != null) Color(0xFFFBBF24) else C.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (champ != null) {
                        Icon(Fi.Trophy, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tx(s.lang, "¡Campeón de la serie: ", "Series champion: ") + translatePlayerName(champ.name, t) + "!",
                            color = parseColor(champ.color), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(C.primary).hClickable { vm.newSeries() }.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(tx(s.lang, "Nueva serie", "New series"), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    } else {
                        Text(tx(s.lang, "Serie · mejor de {n}", "Series · best of {n}").replace("{n}", s.seriesBestOf.toString()), color = C.muted, fontSize = 12.sp, maxLines = 1)
                        Spacer(Modifier.width(10.dp))
                        Text(translatePlayerName(a.name, t), color = parseColor(a.color), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(6.dp))
                        Text("$wa – $wb", color = C.fg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Spacer(Modifier.width(6.dp))
                        Text(translatePlayerName(b.name, t), color = parseColor(b.color), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    }
                }
            }
            if (tournamentOn) {
                TournamentScreen(tvm, t, Modifier.weight(1f).fillMaxWidth())
            } else {
            if (s.mesas > 0 || s.players.size > 2) {
                SearchField(search, tx(s.lang, "Buscar mesa o jugador...", "Search table or player...")) { text ->
                    search = text
                    val q = normalizeText(text)
                    val n = text.trim().toIntOrNull()
                    var target = -1
                    if (s.mesas > 0 && n != null && n in 1..s.mesas) target = n - 1
                    else if (q.length >= 1 && n == null) {
                        val idx = s.players.indexOfFirst { p ->
                            (listOf(translatePlayerName(p.name, t)) + p.members).any { normalizeText(it).split(" ").any { w -> w.startsWith(q) } || normalizeText(it).contains(q) }
                        }
                        if (idx >= 0) target = idx / 2
                    }
                    if (target >= 0) {
                        if (s.mesas > 0) { glowMesa = target; glowTick++ }
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { listState.animateScrollToItem(target) }
                    }
                }
                val q0 = normalizeText(search)
                val n0 = search.trim().toIntOrNull()
                val found = search.isBlank() ||
                    (s.mesas > 0 && n0 != null && n0 in 1..s.mesas) ||
                    (n0 == null && s.players.any { p -> (listOf(translatePlayerName(p.name, t)) + p.members).any { normalizeText(it).contains(q0) } })
                if (!found) {
                    Text(
                        tx(s.lang, "No se encontró", "Not found"), color = C.muted, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).scrollbar(listState),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (s.mesas > 0) {
                    items(s.mesas) { i ->
                        Column(
                            Modifier.then(
                                if (glowMesa == i) Modifier.border(2.dp, C.primary.copy(alpha = glowAlpha.value), RoundedCornerShape(16.dp)).padding(4.dp)
                                else Modifier
                            ),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            val rot = remember { androidx.compose.animation.core.Animatable(0f) }
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 4.dp).zIndex(2f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    t.mesaLabel(i + 1).uppercase(), color = C.muted,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                                )
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape)
                                        .border(1.dp, C.destructive, CircleShape)
                                        .hClickable {
                                            scope.launch { rot.snapTo(0f); rot.animateTo(-360f, tween(550)) }
                                            restartMesaIdx = i
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Fi.RotateCcw, null, tint = C.destructive, modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = rot.value })
                                }
                            }
                            PairRow(s.players.getOrNull(i * 2), s.players.getOrNull(i * 2 + 1)) { p, m -> card(p, m) }
                        }
                    }
                } else {
                    items(s.players.chunked(2)) { pair ->
                        PairRow(pair.getOrNull(0), pair.getOrNull(1)) { p, m -> card(p, m) }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (s.mesas == 0) {
                            Stepper(
                                word = t["playerSingular"], value = "${s.players.size}/8", wordFirst = true,
                                canMinus = s.players.size > 2, canPlus = s.players.size < 8,
                                onMinus = { vm.setPlayerCount(s.players.size - 1) },
                                onPlus = { vm.setPlayerCount(s.players.size + 1) },
                            )
                        }
                        Stepper(
                            word = t.mesaTitle, value = "${s.mesas}", wordFirst = false,
                            canMinus = s.mesas > 0, canPlus = s.mesas < 20,
                            onMinus = { vm.setMesas(if (s.mesas <= 2) 0 else s.mesas - 1) },
                            onPlus = { vm.setMesas(if (s.mesas == 0) 2 else s.mesas + 1) },
                        )
                    }
                }
            }

            // ── Botones de abajo ──
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.tutTag("history").height(42.dp).clip(RoundedCornerShape(12.dp))
                        .background(C.card).border(1.dp, C.border, RoundedCornerShape(12.dp))
                        .hClickable { showHistory = true }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Fi.Archive, null, tint = C.muted, modifier = Modifier.size(16.dp))
                    Text(t.previous, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (s.previousGames.isNotEmpty()) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(C.primary),
                            contentAlignment = Alignment.Center,
                        ) { Text("${s.previousGames.size}", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Row(
                    Modifier.weight(1f).tutTag("restart").height(42.dp).clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, C.destructive, RoundedCornerShape(12.dp))
                        .background(C.card)
                        .hClickable { showRestart = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Fi.RotateCcw, null, tint = C.destructive, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (s.mesas > 0) t.restartAll else t.restart,
                        color = C.destructive, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.border, RoundedCornerShape(12.dp))
                        .hClickable { tutStep = 0 },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Fi.HelpCircle, null, tint = C.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t["tutorialShowAgain"], color = C.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Row(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(12.dp)).border(1.5.dp, C.primary.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .hClickable { showBig = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Fi.Eye, null, tint = C.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tx(s.lang, "Marcador grande", "Big score"), color = C.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            }
        }

        // ───────── Ventanas ─────────
        val addPlayer = s.players.firstOrNull { it.id == addFor }
        if (addPlayer != null) {
            AddDialog(
                color = parseColor(addPlayer.color),
                name = translatePlayerName(addPlayer.name, t),
                hasPartner = partnerOf(addPlayer.id) != null,
                members = addPlayer.members,
                currentTotal = totals[addPlayer.id] ?: 0,
                target = s.target,
                t = t,
                onDismiss = { addFor = null },
                onAdd = { pts, extra, both, whoDid ->
                    val isTie = pts == 0
                    val useExtra = if (isTie) false else extra
                    vm.addEntry(addPlayer.id, pts, useExtra, isTie, if (isTie) "" else whoDid)
                    if (both) partnerOf(addPlayer.id)?.let { vm.addEntry(it.id, pts, useExtra, isTie) }
                    if (real.soundOn) {
                        val newTotal = (totals[addPlayer.id] ?: 0) + pts
                        val rivalTotal = partnerOf(addPlayer.id)?.let { totals[it.id] ?: 0 }
                        val won = pts > 0 && newTotal >= s.target && (totals[addPlayer.id] ?: 0) < s.target
                        val ev = when {
                            won && rivalTotal == 0 -> "shutout"
                            won -> "win"
                            else -> "add"
                        }
                        Sfx.play(Sfx.spec(real, addPlayer.id, ev))
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    addFor = null
                },
                quick = s.quickButtons,
                onCreateQuick = { n, v, c -> vm.addQuickButton(n, v, c) },
                onEditQuick = { id, n, v, c -> vm.editQuickButton(id, n, v, c) },
                onDeleteQuick = { id -> vm.removeQuickButton(id) },
                onQuick = { qb, both, whoDid ->
                    vm.addEntry(addPlayer.id, qb.points, true, false, whoDid, qb.name)
                    if (both) partnerOf(addPlayer.id)?.let { vm.addEntry(it.id, qb.points, true, false, "", qb.name) }
                    if (real.soundOn) {
                        val before = totals[addPlayer.id] ?: 0
                        val won = before + qb.points >= s.target && before < s.target
                        val rivalTotal = partnerOf(addPlayer.id)?.let { totals[it.id] ?: 0 }
                        Sfx.play(Sfx.spec(real, addPlayer.id, if (won && rivalTotal == 0) "shutout" else if (won) "win" else "add"))
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onTie = { both ->
                    vm.addEntry(addPlayer.id, 0, false, true)
                    if (both) partnerOf(addPlayer.id)?.let { vm.addEntry(it.id, 0, false, true) }
                    if (real.soundOn) Sfx.play(Sfx.spec(real, addPlayer.id, "add"))
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    addFor = null
                },
            )
        }

        editing?.let { e ->
            val ep = s.players.firstOrNull { it.id == e.playerId } ?: s.players.first()
            AddDialog(
                color = parseColor(ep.color),
                name = translatePlayerName(ep.name, t),
                hasPartner = false,
                members = ep.members,
                currentTotal = totals[ep.id] ?: 0,
                target = s.target,
                t = t,
                onDismiss = { editing = null },
                onAdd = { _, _, _, _ -> },
                quick = s.quickButtons,
                onCreateQuick = { n, v, c -> vm.addQuickButton(n, v, c) },
                onEditQuick = { id, n, v, c -> vm.editQuickButton(id, n, v, c) },
                onDeleteQuick = { id -> vm.removeQuickButton(id) },
                onQuick = { _, _, _ -> },
                onTie = { },
                edit = e,
                players = s.players,
                onSaveEdit = { pid, pts, ex, who, lab ->
                    vm.editEntryFull(e.id, pid, pts, ex, who, lab)
                    editing = null
                },
            )
        }

        if (showCustom) {
            NumberDialog(
                title = t.customTargetTitle, initial = "", confirmText = t.save, t = t,
                onDismiss = { showCustom = false },
                onConfirm = { v ->
                    if (v > 0) vm.setTarget(v)
                    showCustom = false
                },
            )
        }

        val renamePlayer = s.players.firstOrNull { it.id == renameFor }
        if (renamePlayer != null) {
            RenameDialog(
                initialName = translatePlayerName(renamePlayer.name, t),
                initialColor = renamePlayer.color,
                initialMembers = renamePlayer.members,
                favorites = s.favoriteColors,
                savedPlayers = s.savedPlayers,
                onRemoveSaved = { vm.removeSavedPlayer(it) },
                onAddFav = { vm.addFavoriteColor(it) },
                onRemoveFav = { vm.removeFavoriteColor(it) },
                t = t,
                onDismiss = { renameFor = null },
                onSave = { name, color, members ->
                    vm.setPlayerName(renamePlayer.id, name)
                    vm.setPlayerColor(renamePlayer.id, color)
                    vm.setPlayerMembers(renamePlayer.id, members)
                    vm.addSavedPlayers(members)
                    renameFor = null
                },
            )
        }

        if (!real.welcomeSeen && tutStep == null) {
            Box(Modifier.fillMaxSize().zIndex(20f)) { WelcomeScreen(real.lang) { vm.setWelcomeSeen() } }
        }
        if (showAssistHelp) AssistantHelpDialog(s.lang, s.wakeWord) { showAssistHelp = false }

        restartMesaIdx?.let { idx ->
            ConfirmDialog(
                title = t.restartMesaTitle(idx + 1), message = t.restartMesaMsg,
                confirmText = t.restartConfirm, t = t,
                onDismiss = { restartMesaIdx = null },
                onConfirm = {
                    vm.restartMesa(idx)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    restartMesaIdx = null
                },
            )
        }

        if (showRestart) {
            ConfirmDialog(
                title = t.restartTitle, message = t.restartMsg, confirmText = t.restartConfirm, t = t,
                onDismiss = { showRestart = false },
                onConfirm = {
                    vm.restartAll()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showRestart = false
                },
            )
        }

        if (showBig) {
            BigScoreDialog(s, t, ::turnLabelFor, ::turnPhaseFor, ::turnClick) { showBig = false }
        }

        if (showHistory) {
            HistoryDialog(s, t, vm) { showHistory = false }
        }

        if (showSettings) {
            SettingsDialog(s, t, vm, onTutorial = { showSettings = false; tutStep = 0 }) { showSettings = false }
        }

        tutStep?.let { st ->
            TutorialOverlay(st, t, onStep = { tutStep = it }, onClose = { tutStep = null })
        }
    }
}

@Composable
private fun PairRow(a: Player?, b: Player?, card: @Composable (Player, Modifier) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (a != null) card(a, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
        if (b != null) card(b, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun TargetChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val color = if (selected) C.primary else Color(0xFF9A9AAA)
    Box(
        modifier.height(38.dp)
            .clip(shape)
            .background(if (selected) C.primary.copy(alpha = 0.15f) else Color.Transparent)
            .border(1.5.dp, color, shape)
            .hClickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) C.primary else Color(0xFF9A9AAA), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SearchField(value: String, placeholder: String, onChange: (String) -> Unit) {
    Row(
        Modifier.tutTag("search").fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(C.card).border(1.dp, C.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Fi.Search, null, tint = C.muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = C.fg, fontSize = 16.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(C.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, color = C.muted, fontSize = 16.sp)
                inner()
            },
        )
    }
}

private fun Modifier.dashedBorder(): Modifier = this.drawBehind {
    val sw = 1.5.dp.toPx()
    drawRoundRect(
        color = Color(0xFF4A4A5A),
        topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2),
        size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
        cornerRadius = CornerRadius(12.dp.toPx()),
        style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
    )
}

@Composable
private fun PulseDot(color: Color) {
    val tr = rememberInfiniteTransition(label = "pulso")
    val p by tr.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "p",
    )
    Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(10.dp)
                .graphicsLayer {
                    val sc = 1f + 1.4f * p
                    scaleX = sc
                    scaleY = sc
                    alpha = 0.55f * (1f - p)
                }
                .background(color, CircleShape),
        )
        Box(Modifier.size(9.dp).background(color, CircleShape))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerCard(
    player: Player,
    name: String,
    total: Int,
    target: Int,
    entries: List<Pair<Int, ScoreEntry>>,
    glow: Boolean,
    leading: Boolean,
    t: Str,
    modifier: Modifier,
    turnLabel: String?,
    turnPhase: Int,
    onTurn: () -> Unit,
    onRename: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (ScoreEntry) -> Unit,
    onDelete: (ScoreEntry) -> Unit,
) {
    val color = parseColor(player.color)
    val won = total >= target
    val shape = RoundedCornerShape(20.dp)
    val leadPulse = rememberInfiniteTransition(label = "lead")
    val leadA by leadPulse.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "leadA")
    val glowColor = if (C.pal.light) Color(0xFFFFC857) else Color.White
    val liftF by androidx.compose.animation.core.animateFloatAsState(
        if (leading) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 160f), label = "lift",
    )
    val bob by leadPulse.animateFloat(
        -1f, 1f,
        infiniteRepeatable(tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    val spin by leadPulse.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    val fall by leadPulse.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = androidx.compose.animation.core.LinearEasing)), label = "fall")
    Column(
        modifier
            .graphicsLayer {
                translationY = (if (Perf.low) -8f else -8f - 4f * bob) * density * liftF
                scaleX = 1f + 0.02f * liftF
                scaleY = 1f + 0.02f * liftF
            }
            .drawBehind {
                if (!Perf.low && liftF > 0.01f) {
                    val cr = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx())
                    for (i in 1..6) {
                        val grow = i * 3.5f
                        drawRoundRect(
                            glowColor.copy(alpha = 0.075f * (7 - i) / 6f * leadA * liftF),
                            topLeft = Offset(-grow / 2, -grow / 2),
                            size = androidx.compose.ui.geometry.Size(size.width + grow, size.height + grow),
                            cornerRadius = cr,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = grow),
                        )
                    }
                }
            }
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color(0xB3000000))))
            .then(
                if (leading && Perf.low) {
                    Modifier.border(2.dp, (if (C.pal.light) Color(0xFFFFB300) else Color.White).copy(alpha = 0.85f), shape)
                } else if (leading) {
                    val hot = if (C.pal.light) Color(0xFFFFB300) else Color.White
                    val stops = (0..16).map { i ->
                        val c = kotlin.math.cos(6.2831855f * (i / 16f - spin))
                        val k = kotlin.math.max(0f, c).let { it * it * it * it }
                        (i / 16f) to androidx.compose.ui.graphics.lerp(color.copy(alpha = 0.6f), hot, k)
                    }
                    Modifier.border(2.5.dp, androidx.compose.ui.graphics.Brush.sweepGradient(*stops.toTypedArray()), shape)
                } else Modifier.border(1.5.dp, color.copy(alpha = 0.85f), shape),
            )
            .drawWithContent {
                drawContent()
                if (!Perf.low && liftF > 0.01f) {
                    val gold = Color(0xFFFFD54A)
                    // Destello diagonal que cruza la tarjeta de vez en cuando
                    val q = (fall * 3f) % 1f
                    if (q < 0.45f) {
                        val x0 = -size.width * 0.4f + (q / 0.45f) * size.width * 1.8f
                        val bw = size.width * 0.28f
                        val skew = size.height * 0.25f
                        val band = androidx.compose.ui.graphics.Path().apply {
                            moveTo(x0, 0f); lineTo(x0 + bw, 0f); lineTo(x0 + bw - skew, size.height); lineTo(x0 - skew, size.height); close()
                        }
                        drawPath(
                            band,
                            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(Color.Transparent, glowColor.copy(alpha = 0.20f * liftF), Color.Transparent),
                                startX = x0 - skew, endX = x0 + bw,
                            ),
                        )
                    }
                    // Chispas que recorren el borde de la tarjeta
                    val per = 2f * (size.width + size.height)
                    fun edge(tp: Float): Offset {
                        val d = ((tp % 1f) + 1f) % 1f * per
                        return when {
                            d < size.width -> Offset(d, 0f)
                            d < size.width + size.height -> Offset(size.width, d - size.width)
                            d < 2 * size.width + size.height -> Offset(size.width - (d - size.width - size.height), size.height)
                            else -> Offset(0f, size.height - (d - 2 * size.width - size.height))
                        }
                    }
                    for (k in 0 until 3) {
                        val head = spin + k / 3f
                        for (j in 0 until 7) {
                            val pt = edge(head - j * 0.006f)
                            val fa = (1f - j / 7f) * liftF
                            drawCircle(gold.copy(alpha = 0.9f * fa), radius = (4.5f - j * 0.5f).coerceAtLeast(1f), center = pt)
                        }
                        val hp = edge(head)
                        drawCircle(
                            androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * liftF), Color.Transparent), center = hp, radius = 22f),
                            radius = 22f, center = hp,
                        )
                    }
                    for (i in 0 until 10) {
                        val sx = (((i * 7919) % 1000) / 1000f * 0.8f + 0.1f) + 0.02f * kotlin.math.sin((fall * 6.2831855f * 2) + i)
                        val p = (fall * (0.7f + (i % 3) * 0.2f) + i * 0.1f) % 1f
                        val a = kotlin.math.sin(p * 3.1415927f) * liftF * (0.65f + 0.35f * kotlin.math.sin(p * 40f + i))
                        val r = 4f + (i % 3) * 2.5f
                        val c = Offset(sx * size.width, p * size.height)
                        val col = gold.copy(alpha = a.coerceIn(0f, 1f))
                        drawLine(col, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(col, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 1f)), radius = r * 0.28f, center = c)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.fillMaxWidth().background(color.copy(alpha = 0.12f)).hClickable(onClick = onRename), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 11.dp, bottom = if (player.members.any { it.isNotBlank() }) 2.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            if (glow) PulseDot(color)
            if (leading) Text("👑", fontSize = 14.sp)
            Text(
                name, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Fi.Edit2, null, tint = color, modifier = Modifier.size(12.dp).alpha(0.6f))
            if (turnLabel != null) {
                val pulse = rememberInfiniteTransition(label = "tp")
                val pa by pulse.animateFloat(1f, 0.35f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "tpa")
                val bg = when (turnPhase) { 1 -> color; 2 -> Color(0xFFF59E0B); 3 -> C.destructive; else -> color.copy(alpha = 0.16f) }
                val fg = when (turnPhase) { 0 -> color; 3 -> Color.White; else -> Color.Black }
                Box(
                    Modifier.alpha(if (turnPhase == 3) pa else 1f).clip(RoundedCornerShape(8.dp)).background(bg)
                        .border(1.dp, if (turnPhase == 0) color else Color.Transparent, RoundedCornerShape(8.dp))
                        .hClickable(onClick = onTurn).padding(horizontal = 7.dp, vertical = 3.dp),
                ) { Text(turnLabel, color = fg, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false) }
            }
            if (won) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(t.won, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        val memberNames = player.members.filter { it.isNotBlank() }
        if (memberNames.isNotEmpty()) {
            Text(
                memberNames.joinToString(" · "), color = color.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            )
        }
        }
        val shown by androidx.compose.animation.core.animateIntAsState(total, tween(450), label = "marcador")
        val pop = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(total) {
            pop.snapTo(1.12f)
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 400f))
        }
        Text(
            "$shown", color = if (won) color else C.fg, fontSize = 58.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 6.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
        Text(
            if (won) t.victory else t.remaining(maxOf(0, target - total)),
            color = C.muted, fontSize = 15.sp,
        )
        val spark = remember { androidx.compose.animation.core.Animatable(1f) }
        var prevTotal by remember { mutableStateOf(total) }
        LaunchedEffect(total) {
            if (total - prevTotal >= 25) {
                spark.snapTo(0f)
                spark.animateTo(1f, tween(750))
            }
            prevTotal = total
        }
        Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(52.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxSize()
                    .then(if (player.id == "p1") Modifier.tutTag("addCasa") else Modifier)
                    .clip(CircleShape)
                    .border(2.dp, color, CircleShape).hClickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Fi.Plus, null, tint = color, modifier = Modifier.size(26.dp)) }
            if (spark.value < 1f) {
                androidx.compose.foundation.Canvas(Modifier.requiredSize(120.dp)) {
                    val p = spark.value
                    val c = center
                    for (i in 0 until 14) {
                        val a = (i / 14f) * 6.2831855f + (i % 2) * 0.2f
                        val r0 = size.minDimension * (0.22f + 0.3f * p)
                        val r1 = r0 + size.minDimension * (0.10f + 0.06f * (i % 3)) * (1f - p)
                        drawLine(
                            (if (i % 3 == 0) Color(0xFFFBBF24) else color).copy(alpha = 1f - p),
                            Offset(c.x + kotlin.math.cos(a) * r0, c.y + kotlin.math.sin(a) * r0),
                            Offset(c.x + kotlin.math.cos(a) * r1, c.y + kotlin.math.sin(a) * r1),
                            strokeWidth = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                    }
                }
            }
        }

        if (entries.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x55000000)).padding(horizontal = 8.dp)) {
                entries.reversed().forEachIndexed { idx, (num, e) ->
                    val rowTag = when {
                        player.id == "p1" && idx == 0 -> "entryCasaFirst"
                        player.id == "p2" && e.deleted -> "entryVisitDeleted"
                        else -> null
                    }
                    val eyeTag = if (player.id == "p1" && e.edited) "eyeCasa" else null
                    EntryRow(num, e, color, t, rowTag, eyeTag, idx > 0, { onEdit(e) }, { onDelete(e) })
                }
            }
        }
    }
}

private val TinyStyle = TextStyle(lineHeight = 10.sp, platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false), lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both))

/** Fila que salta de linea (sin los problemas de FlowRow dentro de tarjetas de igual altura). */
@Composable
private fun SimpleFlow(modifier: Modifier, hGap: androidx.compose.ui.unit.Dp, vGap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content, modifier = modifier) { measurables, constraints ->
        val hg = hGap.roundToPx()
        val vg = vGap.roundToPx()
        val maxW = constraints.maxWidth
        val items = measurables.map { it.measure(androidx.compose.ui.unit.Constraints(maxWidth = if (maxW == androidx.compose.ui.unit.Constraints.Infinity) maxW else maxW)) }
        val lines = ArrayList<MutableList<androidx.compose.ui.layout.Placeable>>()
        var cur = ArrayList<androidx.compose.ui.layout.Placeable>()
        var curW = 0
        for (p in items) {
            val add = if (cur.isEmpty()) p.width else curW + hg + p.width
            if (cur.isNotEmpty() && maxW != androidx.compose.ui.unit.Constraints.Infinity && add > maxW) {
                lines.add(cur); cur = ArrayList(); curW = 0
            }
            curW = if (cur.isEmpty()) p.width else curW + hg + p.width
            cur.add(p)
        }
        if (cur.isNotEmpty()) lines.add(cur)
        val lineH = lines.map { l -> l.maxOf { it.height } }
        val widest = lines.maxOfOrNull { l -> l.sumOf { it.width } + hg * (l.size - 1) } ?: 0
        val width = if (maxW == androidx.compose.ui.unit.Constraints.Infinity) widest else maxW
        val height = lineH.sum() + vg * (lines.size - 1).coerceAtLeast(0)
        layout(width.coerceAtLeast(constraints.minWidth), height.coerceAtLeast(constraints.minHeight)) {
            var y = 0
            lines.forEachIndexed { li, l ->
                var x = 0
                l.forEach { p ->
                    p.placeRelative(x, y + (lineH[li] - p.height) / 2)
                    x += p.width + hg
                }
                y += lineH[li] + vg
            }
        }
    }
}

@Composable
private fun EntryRow(
    num: Int,
    e: ScoreEntry,
    color: Color,
    t: Str,
    rowTag: String?,
    eyeTag: String?,
    showDivider: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    // El panel de numeros anteriores se cierra solo a los 10 segundos
    LaunchedEffect(open) {
        if (open) {
            kotlinx.coroutines.delay(10_000)
            open = false
        }
    }
    val appear = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
    val gray = Color(0xFF888888)
    androidx.compose.animation.AnimatedVisibility(
        visibleState = appear,
        enter = androidx.compose.animation.fadeIn(tween(300)) + androidx.compose.animation.expandVertically(tween(300)),
    ) {
        Column(Modifier.fillMaxWidth().then(if (rowTag != null) Modifier.tutTag(rowTag) else Modifier)) {
            if (showDivider) HorizontalDivider(color = C.muted.copy(alpha = 0.2f))
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SimpleFlow(Modifier.weight(1f), 6.dp, 2.dp) {
                    Text("$num", color = gray, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.widthIn(min = 16.dp))
                    if (e.extra || e.label.isNotBlank()) {
                        Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x2022C55E)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text(if (e.label.isNotBlank()) e.label else t.extraLabel, color = Color(0xFF22C55E), fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, style = TinyStyle)
                        }
                    }
                    if (e.tie || e.points == 0) {
                        Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x206B7280)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text(t.tieLabel, color = Color(0xFF9CA3AF), fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, style = TinyStyle)
                        }
                    }
                    if (e.edited) {
                        Row(
                            Modifier.then(if (eyeTag != null) Modifier.tutTag(eyeTag) else Modifier).hClickable { open = !open },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (open) Fi.EyeOff else Fi.Eye, null, tint = if (open) C.primary else gray, modifier = Modifier.size(10.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(t.edited, color = gray, fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, style = TinyStyle)
                        }
                    }
                    Text(
                        "+${e.points}", color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                        textDecoration = if (e.deleted) TextDecoration.LineThrough else null,
                        modifier = Modifier.alpha(if (e.deleted) 0.4f else 1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).hClickable(onClick = onEdit).padding(4.dp)) {
                        Icon(Fi.Edit2, null, tint = C.muted, modifier = Modifier.size(13.dp))
                    }
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).hClickable(onClick = onDelete).padding(4.dp)) {
                        Icon(
                            if (e.deleted) Fi.RotateCcw else Fi.Trash2, null,
                            tint = if (e.deleted) C.muted else C.destructive, modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = open && e.history.isNotEmpty(),
                enter = androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.expandVertically(tween(250)),
                exit = androidx.compose.animation.fadeOut(tween(200)) + androidx.compose.animation.shrinkVertically(tween(250)),
            ) {
                Text(
                    e.history.joinToString("  →  ") { "+$it" } + "  →  +${e.points}",
                    color = gray, fontSize = 11.sp,
                    modifier = Modifier.padding(start = 20.dp, end = 10.dp, bottom = 3.dp),
                )
            }
            if (e.by.isNotBlank()) {
                Text(
                    e.by, color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 20.dp, end = 10.dp, bottom = 3.dp).alpha(if (e.deleted) 0.4f else 1f),
                )
            }
            if (e.recovered && !e.deleted) {
                Box(
                    Modifier.padding(start = 20.dp, bottom = 3.dp).clip(RoundedCornerShape(4.dp))
                        .background(C.primary.copy(alpha = 0.125f)).padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(t.recovered, color = C.primary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, style = TinyStyle)
                }
            }
        }
    }
}

// ─────────────────── Ventanas ───────────────────

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.fg, unfocusedTextColor = C.fg,
    focusedBorderColor = C.primary, unfocusedBorderColor = C.border,
    cursorColor = C.primary,
    focusedContainerColor = C.input, unfocusedContainerColor = C.input,
)

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().hClickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked, onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = C.primary, uncheckedColor = C.muted),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = C.fg, fontSize = 16.sp)
    }
}

@Composable
private fun BoxCheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().hClickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                .background(if (checked) C.primary else Color.Transparent)
                .border(1.5.dp, if (checked) C.primary else C.border, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Fi.Check, null, tint = C.bg, modifier = Modifier.size(14.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(text, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AddDialog(
    color: Color,
    name: String,
    hasPartner: Boolean,
    members: List<String>,
    currentTotal: Int,
    target: Int,
    t: Str,
    onDismiss: () -> Unit,
    onAdd: (Int, Boolean, Boolean, String) -> Unit,
    quick: List<QuickButton>,
    onCreateQuick: (String, Int, String) -> Unit,
    onEditQuick: (String, String, Int, String) -> Unit,
    onDeleteQuick: (String) -> Unit,
    onQuick: (QuickButton, Boolean, String) -> Unit,
    onTie: (Boolean) -> Unit,
    edit: ScoreEntry? = null,
    players: List<Player> = emptyList(),
    onSaveEdit: (playerId: String, points: Int, extra: Boolean, who: String, label: String) -> Unit = { _, _, _, _, _ -> },
) {
    val isEdit = edit != null
    var text by remember { mutableStateOf(if (edit != null && edit.points > 0) edit.points.toString() else "") }
    var extra by remember { mutableStateOf(edit?.extra ?: false) }
    var both by remember { mutableStateOf(false) }
    var who by remember { mutableStateOf(edit?.by ?: "") }
    var label by remember { mutableStateOf(edit?.label ?: "") }
    var selPid by remember { mutableStateOf(edit?.playerId ?: "") }
    val selPlayer = players.firstOrNull { it.id == selPid }
    val shownColor = if (selPlayer != null) parseColor(selPlayer.color) else color
    val shownName = if (selPlayer != null) translatePlayerName(selPlayer.name, t) else name
    val shownMembers = selPlayer?.members ?: members
    var creating by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    val hapticFb = LocalHapticFeedback.current
    var qName by remember { mutableStateOf("") }
    var qPts by remember { mutableStateOf("") }
    var qColor by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun submit() {
        val v = text.toIntOrNull()
        if (isEdit) {
            val pv = if (text.isBlank()) 0 else text.toIntOrNull()
            if (pv != null && pv >= 0) onSaveEdit(selPid, pv, extra, who, label.trim().take(24)) else onDismiss()
        } else if (v != null && v >= 0) onAdd(v, extra, both, who) else onDismiss()
    }
    val pts = text.toIntOrNull()?.takeIf { it > 0 } ?: 0
    val left = target - (currentTotal + pts)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.fillMaxWidth(0.86f).clip(RoundedCornerShape(20.dp)).background(C.card)
                .border(1.dp, C.border, RoundedCornerShape(20.dp)).padding(24.dp),
        ) {
            val projected by androidx.compose.animation.core.animateIntAsState(currentTotal + pts, tween(250), label = "suma")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f)) {
                    Text((if (isEdit) t.editPoints + " — " else t.pointsFor + " "), color = C.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(shownName, color = shownColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pts > 0) {
                        Text("$currentTotal + $pts =", color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text("$projected", color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
            if (isEdit && players.size > 1) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    players.forEach { pl ->
                        val sel = selPid == pl.id
                        val pc = parseColor(pl.color)
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) pc.copy(alpha = 0.2f) else C.surface)
                                .border(1.5.dp, if (sel) pc else C.border, RoundedCornerShape(10.dp))
                                .hClickable { selPid = pl.id; who = "" }.padding(vertical = 9.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(translatePlayerName(pl.name, t), color = if (sel) pc else C.fg, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp, maxLines = 1) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = text,
                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) text = it },
                singleLine = true,
                textStyle = TextStyle(color = C.fg, fontSize = 28.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(C.fg),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.bg)
                            .border(1.dp, C.border, RoundedCornerShape(12.dp)).padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (text.isEmpty()) Text("0", color = C.muted, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
            if (!isEdit) Text(
                if (left <= 0) t["willWin"] else t.remaining(left),
                color = if (left <= 0) color else C.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            val names = shownMembers.filter { it.isNotBlank() }
            if (names.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(t["whoDominated"], color = C.muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEach { n ->
                        val sel = who == n
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) color.copy(alpha = 0.2f) else C.surface)
                                .border(1.5.dp, if (sel) color else C.border, RoundedCornerShape(10.dp))
                                .hClickable { who = if (sel) "" else n }.padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(n, color = if (sel) color else C.fg, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp, maxLines = 1) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (hasPartner && !isEdit) BoxCheckRow(t.forBoth, both) { both = it }
            BoxCheckRow(t.extraToggle, extra) { extra = it }
            if (isEdit) {
                Spacer(Modifier.height(12.dp))
                Text(tx(t.lang, "Nota", "Note"), color = C.muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = label, onValueChange = { if (it.length <= 24) label = it }, singleLine = true,
                    textStyle = TextStyle(color = C.fg, fontSize = 15.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(C.fg),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.bg).border(1.dp, C.border, RoundedCornerShape(10.dp)).padding(12.dp)) {
                            if (label.isEmpty()) Text(tx(t.lang, "Opcional", "Optional"), color = C.muted, fontSize = 15.sp)
                            inner()
                        }
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(tx(t.lang, "Botones rápidos", "Quick buttons"), color = C.muted, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quick.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { qb ->
                            Row(
                                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50)).background(quickBg(qb.color)).border(1.2.dp, quickBorder(qb.color), RoundedCornerShape(50))
                                    .combinedClickable(
                                        onClick = {
                                            if (isEdit) { text = qb.points.toString(); label = qb.name; extra = true }
                                            else {
                                                onQuick(qb, both, who)
                                                if (text.isBlank()) onDismiss()
                                            }
                                        },
                                        onLongClick = {
                                            hapticFb.performHapticFeedback(HapticFeedbackType.LongPress)
                                            editId = qb.id; qName = qb.name; qPts = qb.points.toString(); qColor = qb.color; creating = true
                                        },
                                    ).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(qb.name, color = C.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Spacer(Modifier.width(6.dp))
                                Text("+${qb.points}", color = quickText(qb.color, Color(0xFF22C55E)), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50)).border(1.dp, C.muted, RoundedCornerShape(50))
                        .hClickable(bounce = true) { editId = null; qName = ""; qPts = ""; qColor = ""; creating = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Fi.Plus, null, tint = C.muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tx(t.lang, "Agregar botón", "Add button"), color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            if (quick.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(tx(t.lang, "Mantén presionado un botón para editarlo o borrarlo", "Press and hold a button to edit or delete it"), color = C.muted.copy(alpha = 0.7f), fontSize = 11.sp)
            }
            if (creating) {
                QuickButtonDialog(
                    lang = t.lang, cancelText = t.cancel, saveText = t.save,
                    initialName = qName, initialPoints = qPts, initialColor = qColor, editing = editId != null,
                    onDismiss = { creating = false },
                    onSave = { n, v, c ->
                        val id = editId
                        if (id == null) onCreateQuick(n, v, c) else onEditQuick(id, n, v, c)
                        creating = false
                    },
                    onDelete = { editId?.let(onDeleteQuick); creating = false },
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, C.border, RoundedCornerShape(50))
                    .hClickable { if (isEdit) { text = ""; extra = false; label = ""; submit() } else onTie(both) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Fi.MinusCircle, null, tint = C.muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(t.tie, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(C.input).hClickable(onClick = onDismiss).padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t.cancel, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(shownColor).hClickable { submit() }.padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (isEdit) t.save else t.add, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun NumberDialog(
    title: String,
    initial: String,
    confirmText: String,
    t: Str,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun submit() {
        val v = text.toIntOrNull()
        if (v != null && v >= 0) onConfirm(v) else onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        title = { Text(title, color = C.fg, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) text = it },
                singleLine = true,
                textStyle = TextStyle(color = C.fg, fontSize = 28.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            Button(onClick = { submit() }, colors = ButtonDefaults.buttonColors(containerColor = C.primary, contentColor = Color.Black)) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel, color = C.fg) } },
    )
}

@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ColorSwatch(hex: String, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val sc by androidx.compose.animation.core.animateFloatAsState(if (selected) 1.12f else 1f, androidx.compose.animation.core.spring(0.5f, 500f), label = "sw")
    val col = parseColor(hex)
    Box(
        Modifier.size(40.dp).graphicsLayer { scaleX = sc; scaleY = sc }
            .clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(col.copy(alpha = 0.78f), col)))
            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.14f), CircleShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedVisibility(selected, enter = androidx.compose.animation.scaleIn(), exit = androidx.compose.animation.scaleOut()) {
            Icon(Fi.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DialogPanel(title: String, hint: String? = null, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.surface)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp)).padding(14.dp),
    ) {
        Text(title, color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (hint != null) Text(hint, color = C.muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RenameDialog(
    initialName: String,
    initialColor: String,
    initialMembers: List<String>,
    favorites: List<String>,
    savedPlayers: List<String>,
    onRemoveSaved: (String) -> Unit,
    onAddFav: (String) -> Unit,
    onRemoveFav: (String) -> Unit,
    t: Str,
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var m1 by remember { mutableStateOf(initialMembers.getOrElse(0) { "" }) }
    var m2 by remember { mutableStateOf(initialMembers.getOrElse(1) { "" }) }
    var color by remember { mutableStateOf(initialColor) }
    val accent by androidx.compose.animation.animateColorAsState(parseColor(color), tween(250), label = "acc")
    // arrastrar nombres guardados a los lugares de los jugadores
    var dragName by remember { mutableStateOf<String?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var slot1 by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var slot2 by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val hover = when {
        dragName == null -> 0
        slot1.contains(dragPos) -> 1
        slot2.contains(dragPos) -> 2
        else -> 0
    }
    val dropOn by androidx.compose.runtime.rememberUpdatedState<(Int, String) -> Unit> { slot, nm ->
        if (slot == 1) { if (nm.equals(m2, true)) m2 = m1; m1 = nm }
        else if (slot == 2) { if (nm.equals(m1, true)) m1 = m2; m2 = nm }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 24.dp).fillMaxWidth().heightIn(max = 760.dp)
                .clip(RoundedCornerShape(28.dp)).background(C.card)
                .border(1.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(28.dp)),
        ) {
            // Encabezado con el color elegido
            Row(
                Modifier.fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent)))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                    Icon(Fi.Edit2, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(t.renameTitle, color = C.fg, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text(name.ifBlank { "…" }, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = TextStyle(color = accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(name, color, listOf(m1, m2)) }),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                DialogPanel(t["membersTitle"]) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = m1, onValueChange = { if (it.length <= 20) m1 = it }, singleLine = true,
                            trailingIcon = if (m1.isNotBlank()) ({
                                Box(Modifier.size(32.dp).clip(CircleShape).hClickable { m1 = "" }, contentAlignment = Alignment.Center) {
                                    Icon(Fi.X, null, tint = C.muted, modifier = Modifier.size(16.dp))
                                }
                            }) else null,
                            shape = RoundedCornerShape(14.dp),
                            placeholder = { Text(t.defaultPlayer(1), color = C.muted, fontSize = 14.sp) },
                            textStyle = TextStyle(color = C.fg, fontSize = 16.sp), colors = fieldColors(),
                            modifier = Modifier.weight(1f).androidx_slot({ slot1 = it }, hover == 1, accent),
                        )
                        OutlinedTextField(
                            value = m2, onValueChange = { if (it.length <= 20) m2 = it }, singleLine = true,
                            trailingIcon = if (m2.isNotBlank()) ({
                                Box(Modifier.size(32.dp).clip(CircleShape).hClickable { m2 = "" }, contentAlignment = Alignment.Center) {
                                    Icon(Fi.X, null, tint = C.muted, modifier = Modifier.size(16.dp))
                                }
                            }) else null,
                            shape = RoundedCornerShape(14.dp),
                            placeholder = { Text(t.defaultPlayer(2), color = C.muted, fontSize = 14.sp) },
                            textStyle = TextStyle(color = C.fg, fontSize = 16.sp), colors = fieldColors(),
                            modifier = Modifier.weight(1f).androidx_slot({ slot2 = it }, hover == 2, accent),
                        )
                    }
                }
                DialogPanel(tx(t.lang, "Jugadores guardados", "Saved players")) {
                    if (savedPlayers.isEmpty()) {
                        Text(tx(t.lang, "Los nombres que escribas se guardan aquí para usarlos otra vez.", "Names you type are saved here so you can reuse them."), color = C.muted.copy(alpha = 0.8f), fontSize = 12.sp)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedPlayers.forEach { nm ->
                                val used = nm.equals(m1, true) || nm.equals(m2, true)
                                var origin by remember(nm) { mutableStateOf(Offset.Zero) }
                                var moved by remember(nm) { mutableStateOf(0f) }
                                val isDragged = dragName == nm
                                Box(
                                    Modifier.graphicsLayer { alpha = if (isDragged) 0.3f else 1f }
                                        .androidx_pos { origin = it }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (used) accent.copy(alpha = 0.22f) else C.input)
                                        .border(1.dp, if (used) accent else C.border, RoundedCornerShape(20.dp))
                                        .pointerInput(nm, m1, m2) {
                                            detectTapGestures(
                                                onTap = {
                                                    when {
                                                        nm.equals(m1, true) -> m1 = ""
                                                        nm.equals(m2, true) -> m2 = ""
                                                        m1.isBlank() -> m1 = nm
                                                        else -> m2 = nm
                                                    }
                                                },
                                            )
                                        }
                                        .pointerInput(nm) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { off -> moved = 0f; dragName = nm; dragPos = origin + off },
                                                onDrag = { _, amount -> dragPos += amount; moved += kotlin.math.abs(amount.x) + kotlin.math.abs(amount.y) },
                                                onDragEnd = {
                                                    val h = when { slot1.contains(dragPos) -> 1; slot2.contains(dragPos) -> 2; else -> 0 }
                                                    if (h != 0) dropOn(h, nm) else if (moved < 14f) onRemoveSaved(nm)
                                                    dragName = null
                                                },
                                                onDragCancel = { dragName = null },
                                            )
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) { Text(nm, color = if (used) accent else C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(tx(t.lang, "Toca para elegir · mantén y arrastra a un lugar · mantén sin mover para quitar", "Tap to choose · hold and drag to a spot · hold still to remove"), color = C.muted.copy(alpha = 0.6f), fontSize = 10.sp)
                    }
                }
                DialogPanel(t.pickColor) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PLAYER_COLORS.forEach { hex ->
                            ColorSwatch(hex, hex.equals(color, ignoreCase = true), { color = hex })
                        }
                    }
                }
                DialogPanel(t.colorWheelLabel, t.colorWheelHint) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ColorWheel(current = parseColor(color), onPick = { color = it }, wheelSize = 220.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    val isFav = favorites.any { it.equals(color, true) }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (isFav) C.card else accent.copy(alpha = 0.16f))
                            .border(1.dp, if (isFav) C.border else accent, RoundedCornerShape(14.dp))
                            .hClickable { if (!isFav) onAddFav(color) }
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Fi.Star, null, tint = if (isFav) C.muted else accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(t.saveFavoriteColor, color = if (isFav) C.muted else accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                DialogPanel(t.favoriteColors) {
                    if (favorites.isEmpty()) {
                        Text(t.noFavoriteColors, color = C.muted.copy(alpha = 0.7f), fontSize = 12.sp)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            favorites.forEach { hex ->
                                ColorSwatch(hex, hex.equals(color, true), { color = hex }, { onRemoveFav(hex) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(t.removeFavoriteColor + " (mantén presionado)", color = C.muted.copy(alpha = 0.6f), fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(C.input).hClickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text(t.cancel, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(accent)
                        .hClickable(bounce = true) { onSave(name, color, listOf(m1, m2)) },
                    contentAlignment = Alignment.Center,
                ) { Text(t.save, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
            }
        }
        // nombre que se va arrastrando con el dedo
        dragName?.let { dn ->
            Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset(dragPos.x.toInt() - 90, dragPos.y.toInt() - 110) }
                    .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f; shadowElevation = 24f }
                    .clip(RoundedCornerShape(20.dp)).background(accent)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) { Text(dn, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold) }
        }
      }
    }
}

private fun Modifier.androidx_slot(onRect: (androidx.compose.ui.geometry.Rect) -> Unit, active: Boolean, accent: Color): Modifier =
    this.onGloballyPositioned { onRect(it.boundsInRoot()) }
        .graphicsLayer { val z = if (active) 1.05f else 1f; scaleX = z; scaleY = z }
        .then(if (active) Modifier.border(2.dp, accent, RoundedCornerShape(14.dp)) else Modifier)

private fun Modifier.androidx_pos(onPos: (Offset) -> Unit): Modifier =
    this.onGloballyPositioned { onPos(it.positionInRoot()) }

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    t: Str,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        title = { Text(title, color = C.fg, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = C.muted, fontSize = 15.sp) },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = C.destructive, contentColor = Color.White)) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel, color = C.fg) } },
    )
}

@Composable
private fun Stepper(
    word: String, value: String, wordFirst: Boolean,
    canMinus: Boolean, canPlus: Boolean, onMinus: () -> Unit, onPlus: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().dashedBorder().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.height(42.dp).padding(horizontal = 14.dp).alpha(if (canMinus) 1f else 0.3f)
                .hClickable(enabled = canMinus, onClick = onMinus),
            contentAlignment = Alignment.Center,
        ) { Icon(Fi.Minus, null, tint = C.destructive, modifier = Modifier.size(18.dp)) }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (wordFirst) {
                Text(word, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Text(value, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text(value, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Text(word, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        Box(
            Modifier.height(42.dp).padding(horizontal = 14.dp).alpha(if (canPlus) 1f else 0.3f)
                .hClickable(enabled = canPlus, onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) { Icon(Fi.Plus, null, tint = C.primary, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun MicWave(color: Color) {
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "wave")
    Row(Modifier.height(18.dp).width(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(380, 520, 440, 600).forEachIndexed { i, ms ->
            val h by tr.animateFloat(
                0.25f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(ms), androidx.compose.animation.core.RepeatMode.Reverse, androidx.compose.animation.core.StartOffset(i * 90)),
                label = "w$i",
            )
            Box(Modifier.width(3.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}
