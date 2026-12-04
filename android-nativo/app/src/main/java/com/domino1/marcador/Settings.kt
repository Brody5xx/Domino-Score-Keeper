package com.domino1.marcador

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val PACKAGE = "com.domino1.marcador"

private val LANGS = listOf(
    Triple("es", "🇪🇸", "langEs"),
    Triple("en", "🇺🇸", "langEn"),
    Triple("pt", "🇧🇷", "langPt"),
    Triple("fr", "🇫🇷", "langFr"),
    Triple("it", "🇮🇹", "langIt"),
)

private val SETTINGS_TITLE = mapOf(
    "es" to "Ajustes", "en" to "Settings", "pt" to "Ajustes", "fr" to "Paramètres", "it" to "Impostazioni",
)

private val BG_CHOICES = listOf(
    "scatter" to "bgScatter", "diagonal" to "bgDiagonal", "grid" to "bgGrid",
    "radial" to "bgRadial", "giant" to "bgGiant",
)

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun SettingChip(text: String, selected: Boolean, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) C.primary.copy(alpha = 0.18f) else C.card)
            .border(1.5.dp, if (selected) C.primary else C.border, shape)
            .then(
                if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick) else Modifier.hClickable(onClick = onClick),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (selected) C.primary else C.fg, fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(
            title.uppercase(), color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp, modifier = Modifier.padding(bottom = 8.dp),
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(s: GameState, t: Str, vm: GameViewModel, onTutorial: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val scrollState = rememberScrollState()
    var soundPick by remember { mutableStateOf<Pair<String, String>?>(null) }
    var fileTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingFile by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var askName by remember { mutableStateOf(false) }
    var soundName by remember { mutableStateOf("") }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = fileTarget
        if (uri != null && target != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    try {
                        val dir = File(ctx.filesDir, "sonidos").apply { mkdirs() }
                        val out = File(dir, target.first + "_" + target.second + "_" + System.currentTimeMillis() + ".snd")
                        ctx.contentResolver.openInputStream(uri)?.use { input ->
                            out.outputStream().use { input.copyTo(it) }
                        }
                        if (out.length() > 0) out.absolutePath else null
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (path != null) {
                    vm.setTeamSound(target.first, target.second, "file:$path")
                    Sfx.play("file:$path")
                    var nm = "Sonido"
                    try {
                        ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) nm = c.getString(0).substringBeforeLast('.').take(24)
                        }
                    } catch (_: Throwable) {}
                    soundName = nm
                    askName = false
                    pendingFile = Triple(target.first, target.second, path)
                }
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try { ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportJson().toByteArray()) }; true } catch (_: Throwable) { false }
                }
                android.widget.Toast.makeText(ctx, if (ok) tx(s.lang, "Copia guardada", "Backup saved") else tx(s.lang, "No se pudo guardar", "Could not save"), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    try { ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes()) } } catch (_: Throwable) { null }
                }
                val ok = text != null && vm.importJson(text)
                android.widget.Toast.makeText(ctx, if (ok) tx(s.lang, "Copia restaurada", "Backup restored") else tx(s.lang, "Ese archivo no sirve", "Invalid file"), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    var askTurn by remember { mutableStateOf(false) }
    var turnText by remember { mutableStateOf("") }
    if (askTurn) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askTurn = false },
            containerColor = C.card,
            title = { Text(tx(s.lang, "Tiempo por turno (segundos)", "Turn time (seconds)"), color = C.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = turnText, onValueChange = { v -> turnText = v.filter { it.isDigit() }.take(4) }, singleLine = true,
                    placeholder = { Text("75", color = C.muted) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    textStyle = androidx.compose.ui.text.TextStyle(color = C.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = C.primary, unfocusedBorderColor = C.border, cursorColor = C.primary),
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val v = turnText.toIntOrNull()
                    if (v != null && v >= 5) vm.setTurnSeconds(v)
                    askTurn = false
                }) { Text(t.save, color = C.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { askTurn = false }) { Text(t.cancel, color = C.fg) } },
        )
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    try {
                        val dir = File(ctx.filesDir, "fondos").apply { mkdirs() }
                        dir.listFiles()?.forEach { it.delete() }
                        val isVideo = (ctx.contentResolver.getType(uri) ?: "").startsWith("video")
                        val out = File(dir, "fondo_" + System.currentTimeMillis() + (if (isVideo) ".mp4" else ".jpg"))
                        ctx.contentResolver.openInputStream(uri)?.use { input ->
                            out.outputStream().use { input.copyTo(it) }
                        }
                        if (out.length() > 0) out.absolutePath else null
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (path != null) vm.setCustomBg(path)
            }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        pendingFile?.let { (pid, ev, path) ->
            if (!askName) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { pendingFile = null },
                    containerColor = C.card,
                    title = { Text(t["sndAskTitle"], color = C.fg, fontWeight = FontWeight.Bold) },
                    text = { Text(t["sndAskMsg"], color = C.muted, fontSize = 15.sp) },
                    confirmButton = {
                        androidx.compose.material3.Button(
                            onClick = { askName = true },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.primary, contentColor = Color.Black),
                        ) { Text(t["sndYes"], fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingFile = null }) { Text(t["sndNo"], color = C.fg) } },
                )
            } else {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { pendingFile = null; askName = false },
                    containerColor = C.card,
                    title = { Text(t["sndNameTitle"], color = C.fg, fontWeight = FontWeight.Bold) },
                    text = {
                        androidx.compose.material3.OutlinedTextField(
                            value = soundName, onValueChange = { if (it.length <= 24) soundName = it }, singleLine = true,
                            label = { Text(t["sndNameHint"]) },
                            textStyle = androidx.compose.ui.text.TextStyle(color = C.fg, fontSize = 18.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.Button(
                            onClick = {
                                vm.addCustomSound(soundName, path)
                                pendingFile = null; askName = false
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.primary, contentColor = Color.Black),
                        ) { Text(t.save, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingFile = null; askName = false }) { Text(t.cancel, color = C.fg) } },
                )
            }
        }
        soundPick?.let { (pid, ev) ->
            SoundPickerDialog(
                s, t, pid, ev,
                onSet = { vm.setTeamSound(pid, ev, it) },
                onDelete = { vm.removeCustomSound(it) },
                onPickFile = { fileTarget = pid to ev; audioPicker.launch(arrayOf("audio/*")) },
                onClose = { soundPick = null },
            )
        }
        Column(Modifier.fillMaxSize().background(C.bg).systemBarsPadding().navigationBarsPadding().padding(start = 18.dp, end = 10.dp, bottom = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(SETTINGS_TITLE[t.lang] ?: "Ajustes", color = C.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Box(Modifier.size(44.dp).hClickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Fi.X, null, tint = C.muted, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f).scrollbar(scrollState).verticalScroll(scrollState).padding(end = 8.dp)) {
                Section(t["languageTitle"]) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LANGS.forEach { (code, flag, key) ->
                            SettingChip("$flag  ${t[key]}", s.lang == code) { vm.setLang(code) }
                        }
                    }
                }
                Section(t["textSizeTitle"]) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("small" to "textSizeSmall", "medium" to "textSizeMedium", "large" to "textSizeLarge").forEach { (v, k) ->
                            SettingChip(t[k], s.textSize == v) { vm.setTextSize(v) }
                        }
                    }
                }
                Section(t["soundTitle"]) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(t["soundOn"], s.soundOn) { vm.setSound(true) }
                        SettingChip(t["soundOff"], !s.soundOn) { vm.setSound(false) }
                    }
                }
                Section(t["teamSoundsTitle"]) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        s.players.forEach { p ->
                            val col = parseColor(p.color)
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card)
                                    .border(1.dp, C.border, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(col))
                                    Spacer(Modifier.width(8.dp))
                                    Text(translatePlayerName(p.name, t), color = col, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                }
                                listOf("add" to "evAdd", "win" to "evWin", "shutout" to "evShutout").forEach { (ev, key) ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.surface)
                                            .hClickable { soundPick = p.id to ev }.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(t[key], color = C.fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                        Text(Sfx.label(Sfx.spec(s, p.id, ev), t, s), color = C.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                Section(t["bgTitle"]) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BG_CHOICES.forEach { (id, key) ->
                            SettingChip(t[key], s.bgTheme == id) { vm.setBgTheme(id) }
                        }
                        SettingChip(tx(s.lang, "Ron y hielo", "Rum & ice"), s.bgTheme == "mesa") { vm.setBgTheme("mesa") }
                        SettingChip("Aurora", s.bgTheme == "aurora") { vm.setBgTheme("aurora") }
                        SettingChip(tx(s.lang, "Estrellas", "Stars"), s.bgTheme == "stars") { vm.setBgTheme("stars") }
                        SettingChip(tx(s.lang, "Brasas", "Embers"), s.bgTheme == "embers") { vm.setBgTheme("embers") }
                        SettingChip(
                            if (s.customBgUri != null) t["bgChangePhoto"] else t["bgPickPhoto"],
                            s.bgTheme == "custom" && s.customBgUri != null,
                        ) {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                        if (s.customBgUri != null) {
                            SettingChip(t["bgRemovePhoto"], false) { vm.setCustomBg(null) }
                        }
                    }
                    if (s.customBgUri != null && s.bgTheme == "custom") {
                        Spacer(Modifier.height(10.dp))
                        val isVid = s.customBgUri.endsWith(".mp4")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingChip(t["bgFitFill"], s.bgFit == "fill") { vm.setBgFit("fill") }
                            SettingChip(t["bgFitFit"], s.bgFit == "fit") { vm.setBgFit("fit") }
                            if (isVid) SettingChip(t["bgFitRotate"], s.bgFit == "rotate") { vm.setBgFit("rotate") }
                        }
                    }
                }
                Section(tx(s.lang, "Tema de color", "Color theme")) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "classic" to tx(s.lang, "Clásico", "Classic"), "amoled" to "AMOLED", "midnight" to tx(s.lang, "Medianoche", "Midnight"),
                            "light" to tx(s.lang, "Claro", "Light"), "neon" to tx(s.lang, "Neón", "Neon"), "forest" to tx(s.lang, "Bosque", "Forest"), "sunset" to tx(s.lang, "Atardecer", "Sunset"),
                        ).forEach { (id, label) -> SettingChip(label, s.colorTheme == id) { vm.setColorTheme(id) } }
                    }
                }
                Section(tx(s.lang, "Voz", "Voice")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Auto", "Auto"), s.voiceOn) { vm.setVoice(true); Voice.speak(tx(s.lang, "Voz automática", "Automatic voice"), s.lang) }
                        SettingChip(tx(s.lang, "Manual", "Manual"), !s.voiceOn) { vm.setVoice(false) }
                    }
                    Text(
                        if (s.voiceOn) tx(s.lang, "Dice el marcador al anotar.", "Says the score when scoring.")
                        else tx(s.lang, "Solo habla con el botón del altavoz.", "Only speaks with the speaker button."),
                        color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                    Row {
                    }
                }
                Section(tx(s.lang, "Temporal", "Temporary")) {
                    SettingChip(tx(s.lang, "Ver pantalla de bienvenida", "Show welcome screen"), false) { vm.setWelcomeSeen(false); onClose() }
                }
                Section(tx(s.lang, "Rendimiento", "Performance")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Efectos completos", "Full effects"), !s.lowFx) { vm.setLowFx(false) }
                        SettingChip(tx(s.lang, "Menos efectos", "Fewer effects"), s.lowFx) { vm.setLowFx(true) }
                    }
                    Text(tx(s.lang, "Menos efectos apaga fondos y luces animadas para ahorrar batería.", "Fewer effects turns off animated backgrounds and lights to save battery."), color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Section(tx(s.lang, "Sonido de fichas", "Tile sound")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Sí", "On"), s.tapSound) { vm.setTapSound(true) }
                        SettingChip(tx(s.lang, "No", "Off"), !s.tapSound) { vm.setTapSound(false) }
                    }
                }
                Section(tx(s.lang, "Asistente", "Assistant")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                        SettingChip(tx(s.lang, "IA activada", "AI on"), s.aiOn) { vm.setAi(true) }
                        SettingChip(tx(s.lang, "IA desactivada", "AI off"), !s.aiOn) { vm.setAi(false) }
                    }
                    Text(tx(s.lang, "Palabra clave", "Wake word"), color = C.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    var wake by remember(s.wakeWord) { mutableStateOf(s.wakeWord) }
                    androidx.compose.foundation.text.BasicTextField(
                        value = wake,
                        onValueChange = { wake = it.take(20); if (it.isNotBlank()) vm.setWakeWord(it) },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = C.fg, fontSize = 16.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.primary),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(C.card)
                            .border(1.dp, C.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    AssistantHelpList(s.lang, s.wakeWord)
                }
                Section(tx(s.lang, "Botones rápidos de puntos", "Quick point buttons")) {
                    s.quickButtons.forEach { qb ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(C.card).border(1.dp, C.border, RoundedCornerShape(12.dp)).padding(start = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.padding(end = 10.dp).size(14.dp).clip(CircleShape).background(quickCustom(qb.color) ?: Color(0xFF22C55E)))
                            Text(qb.name, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("+${qb.points}", color = C.primary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Box(Modifier.size(44.dp).hClickable { vm.removeQuickButton(qb.id) }, contentAlignment = Alignment.Center) {
                                Icon(Fi.Trash2, null, tint = C.destructive, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(
                        tx(s.lang, "Aquí puedes borrar tus botones. Para crear uno nuevo, abre el panel de anotar puntos (el +) y toca \"+ Agregar botón\", debajo de Extras.", "Here you can delete your buttons. To create a new one, open the scoring panel (the +) and tap \"+ Add button\", below Extras."),
                        color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Section(tx(s.lang, "Serie de partidas", "Match series")) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Sin serie", "No series"), s.seriesBestOf == 0) { vm.setSeries(0) }
                        listOf(3, 5, 7, 9).forEach { n ->
                            SettingChip(tx(s.lang, "Mejor de {n}", "Best of {n}").replace("{n}", n.toString()), s.seriesBestOf == n) { vm.setSeries(n) }
                        }
                        if (s.seriesBestOf > 0) SettingChip(tx(s.lang, "Nueva serie", "New series"), false) { vm.newSeries() }
                    }
                    Text(
                        tx(s.lang, "Cuenta las partidas ganadas por cada equipo. El primero en ganar la mayoría se lleva la serie. Solo con 2 equipos y sin mesas.", "Counts games won by each team. First to win the majority takes the series. Only with 2 teams and no tables."),
                        color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Section(tx(s.lang, "Tiempo por turno", "Turn time")) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = listOf(0 to tx(s.lang, "Sin tiempo", "No limit"), 30 to "30 s", 45 to "45 s", 60 to "1 min", 90 to "1:30", 120 to "2 min")
                        presets.forEach { (sec, label) -> SettingChip(label, s.turnSeconds == sec) { vm.setTurnSeconds(sec) } }
                        val isCustom = presets.none { it.first == s.turnSeconds }
                        SettingChip(if (isCustom) tx(s.lang, "Otro: ", "Custom: ") + s.turnSeconds + " s" else tx(s.lang, "Personalizado", "Custom"), isCustom) { askTurn = true }
                    }
                    Text(
                        if (s.turnSeconds > 0) tx(s.lang, "Toca el reloj junto al nombre del equipo para empezar. Si tocas el del otro equipo, el tiempo pasa a ese equipo.", "Tap the clock next to a team name to start. Tapping the other team's clock hands the time over.")
                        else tx(s.lang, "Sin límite de tiempo. Elige uno para que salga un reloj junto al nombre de cada equipo.", "No time limit. Pick one to show a clock next to each team name."),
                        color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Section(tx(s.lang, "Cronómetro de partida", "Game timer")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Mostrar", "Show"), s.timerOn) { vm.setTimer(true) }
                        SettingChip(tx(s.lang, "Ocultar", "Hide"), !s.timerOn) { vm.setTimer(false) }
                    }
                }
                Section(tx(s.lang, "Copia de seguridad", "Backup")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingChip(tx(s.lang, "Guardar copia", "Save backup"), false) { exporter.launch("domino1_copia.json") }
                        SettingChip(tx(s.lang, "Restaurar copia", "Restore backup"), false) { importer.launch(arrayOf("*/*")) }
                    }
                }
                Section(t["playerCountTitle"]) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (2..8).forEach { n ->
                            SettingChip("$n", s.mesas == 0 && s.players.size == n) { vm.setPlayerCount(n) }
                        }
                    }
                }
                Section(t.mesaTitle) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0..12).forEach { n ->
                            SettingChip("$n", s.mesas == n) { vm.setMesas(n) }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionButton(Modifier.weight(1f), t.shareApp, true) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, t.shareMsg + "\nhttps://play.google.com/store/apps/details?id=" + PACKAGE)
                        }
                        ctx.startActivity(Intent.createChooser(send, null))
                    }
                    ActionButton(Modifier.weight(1f), t.rateApp, false) {
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PACKAGE")))
                        } catch (_: Throwable) {
                            try {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE")))
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ActionButton(Modifier.fillMaxWidth(), t["tutorialShowAgain"], null) { onTutorial() }
                Spacer(Modifier.height(130.dp))
            }
        }
    }
}

@Composable
private fun SoundPickerDialog(
    s: GameState, t: Str, playerId: String, event: String,
    onSet: (String?) -> Unit, onDelete: (String) -> Unit, onPickFile: () -> Unit, onClose: () -> Unit,
) {
    val current = Sfx.spec(s, playerId, event)
    var delId by remember { mutableStateOf<String?>(null) }
    delId?.let { id ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { delId = null },
            containerColor = C.card,
            title = { Text(t["sndDeleteTitle"], color = C.fg, fontWeight = FontWeight.Bold) },
            text = { Text(s.customSounds.firstOrNull { it.id == id }?.name ?: "", color = C.muted, fontSize = 15.sp) },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { onDelete(id); delId = null },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = C.destructive, contentColor = Color.White),
                ) { Text(t.deleteConfirm, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { delId = null }) { Text(t.cancel, color = C.fg) } },
        )
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        containerColor = C.card,
        title = {
            val p = s.players.firstOrNull { it.id == playerId }
            Text((p?.let { translatePlayerName(it.name, t) + " · " } ?: "") + t[when (event) { "win" -> "evWin"; "shutout" -> "evShutout"; else -> "evAdd" }], color = C.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            val sc = rememberScrollState()
            Column(Modifier.heightIn(max = 420.dp).scrollbar(sc).verticalScroll(sc).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val opts = listOf("default" to t["sndDefault"], "off" to t["sndOff"]) + Sfx.NAMES.mapIndexed { i, n -> "tone:$i" to n }
                opts.forEach { (spec, label) ->
                    val sel = if (spec == "default") s.teamSounds["$playerId:$event"] == null else current == spec && s.teamSounds["$playerId:$event"] != null
                    SettingChip(label, sel) {
                        if (spec == "default") {
                            onSet(null); Sfx.play(Sfx.spec(s.copy(teamSounds = s.teamSounds - "$playerId:$event"), playerId, event))
                        } else {
                            onSet(spec); Sfx.play(spec)
                        }
                    }
                }
                s.customSounds.forEach { cs ->
                    val spec = "file:" + cs.path
                    SettingChip(cs.name, s.teamSounds["$playerId:$event"] == spec, onLongClick = { delId = cs.id }) {
                        onSet(spec); Sfx.play(spec)
                    }
                }
                if (s.customSounds.isNotEmpty()) {
                    Text(t["sndDeleteHint"], color = C.muted.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                SettingChip(t["sndPick"], false) { onPickFile() }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text(t.close, color = C.primary, fontWeight = FontWeight.Bold) } },
    )
}

@Composable
private fun ActionButton(modifier: Modifier, text: String, share: Boolean?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.height(50.dp).clip(shape).background(C.card).border(1.5.dp, C.border, shape).hClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (share != null) {
            Icon(if (share) Fi.Share2 else Fi.Star, null, tint = C.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
