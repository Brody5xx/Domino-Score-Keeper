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
private fun SettingChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) C.primary.copy(alpha = 0.18f) else C.card)
            .border(1.5.dp, if (selected) C.primary else C.border, shape)
            .hClickable(onClick = onClick)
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

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    try {
                        val dir = File(ctx.filesDir, "fondos").apply { mkdirs() }
                        dir.listFiles()?.forEach { it.delete() }
                        val out = File(dir, "fondo_" + System.currentTimeMillis() + ".jpg")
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
        Column(Modifier.fillMaxSize().background(C.bg).systemBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(SETTINGS_TITLE[t.lang] ?: "Ajustes", color = C.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Box(Modifier.size(44.dp).hClickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, null, tint = C.muted, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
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
                Section(t["bgTitle"]) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BG_CHOICES.forEach { (id, key) ->
                            SettingChip(t[key], s.bgTheme == id) { vm.setBgTheme(id) }
                        }
                        SettingChip(
                            if (s.customBgUri != null) t["bgChangePhoto"] else t["bgPickPhoto"],
                            s.bgTheme == "custom" && s.customBgUri != null,
                        ) {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        if (s.customBgUri != null) {
                            SettingChip(t["bgRemovePhoto"], false) { vm.setCustomBg(null) }
                        }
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
                Spacer(Modifier.height(90.dp))
            }
        }
    }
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
            Icon(if (share) Icons.Filled.Share else Icons.Filled.Star, null, tint = C.muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = C.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
