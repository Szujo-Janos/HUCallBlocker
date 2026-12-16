package hu.szujo.hucallblocker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal fun RuleManagement(refresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf(LocalRuleBackup.profiles(context)) }
    var showProfiles by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<Pair<String, String>?>(null) }
    var backup by remember { mutableStateOf<LocalRuleBackup.Backup?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = LocalRuleBackup.encode(context).toByteArray(Charsets.UTF_8)
                        require(bytes.size <= LocalRuleBackup.MAX_BYTES)
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    }.isSuccess
                }
                busy = false
                message = if (ok) "A szabályok és profilok mentése elkészült." else "Nem sikerült a mentés."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(4096)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                require(output.size() + n <= LocalRuleBackup.MAX_BYTES)
                                output.write(buffer, 0, n)
                            }
                            output.toByteArray()
                        }
                        LocalRuleBackup.decode(bytes.toString(Charsets.UTF_8))
                    }
                }
                busy = false
                result.onSuccess { backup = it }.onFailure { message = "A fájl nem érvényes HU Call Blocker-mentés, vagy túl nagy. A szabályok nem változtak." }
            }
        }
    }

    GroupHeading("Szabályok és mentések")
    FeatureRow(Icons.Filled.Tune, "Védelmi profilok", "${profiles.size}/3 mentett szabálykészlet",
        onClick = { showProfiles = true })
    FeatureRow(Icons.Filled.Save, "Beállítások mentése", "Szűrési szabályok és profilok JSON-fájlba",
        onClick = if (!busy) ({ showExport = true }) else null)
    FeatureRow(Icons.Filled.FolderOpen, "Beállítások visszaállítása", "Korábbi mentés betöltése",
        onClick = if (!busy) ({ importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) else null)
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

    if (showProfiles) AlertDialog(onDismissRequest = { showProfiles = false },
        title = { Text("Védelmi profilok") },
        text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mentsd el az aktuális szűrési szabályokat valamelyik profilba, majd válts közöttük. A nevek csak címkék, a szabályokat te állítod be.")
            LocalRuleBackup.slots.forEach { slot ->
                val saved = profiles[slot]
                Text(slot, style = MaterialTheme.typography.titleMedium)
                Text(if (saved == null) "Még nincs mentve" else "${saved.countries.size} ország · ${saved.allowed.size} engedélyezett · ${saved.blocked.size} tiltott",
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { pendingAction = slot to "save" }) { Text("Jelenlegi szabályok mentése") }
                if (saved != null) {
                    Row {
                        TextButton(onClick = { pendingAction = slot to "load" }) { Text("Alkalmazás") }
                        TextButton(onClick = { pendingAction = slot to "delete" }) { Text("Törlés") }
                    }
                }
                HorizontalDivider()
            }
        } },
        confirmButton = { TextButton(onClick = { showProfiles = false }) { Text("Bezárás") } })
    pendingAction?.let { (slot, action) ->
        AlertDialog(onDismissRequest = { pendingAction = null },
            title = { Text(when (action) { "save" -> "Profil mentése"; "load" -> "Profil alkalmazása"; else -> "Profil törlése" }) },
            text = { Text(when (action) {
                "save" -> "A jelenlegi szűrési szabályok a(z) $slot profilba kerülnek, a korábbi profil felülíródik."
                "load" -> "A(z) $slot profil felülírja az aktuális névjegy-, ország- és számlistás szabályokat. A védelem kapcsolója és időzített szünete nem változik."
                else -> "A(z) $slot mentett profil törlődik. A jelenlegi szabályok nem változnak."
            }) },
            confirmButton = { Button(onClick = {
                val ok = runCatching {
                    when (action) {
                        "save" -> LocalRuleBackup.saveProfile(context, slot)
                        "load" -> SettingsStore.restoreRules(context, checkNotNull(profiles[slot]))
                        else -> LocalRuleBackup.deleteProfile(context, slot)
                    }
                    profiles = LocalRuleBackup.profiles(context)
                    refresh()
                }.isSuccess
                pendingAction = null
                if (action == "load" && ok) showProfiles = false
                if (!ok) message = "A művelet nem sikerült."
            }) { Text("Rendben") } },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Mégse") } })
    }
    if (showExport) AlertDialog(onDismissRequest = { showExport = false },
        title = { Text("Mentés fájlba") },
        text = { Text("A fájl tartalmazhat telefonszámokat. Nincs titkosítva. Csak megbízható helyre mentsd; a helyet te választod ki. A hívásnapló nem kerül bele.") },
        confirmButton = { Button(onClick = { showExport = false; exportLauncher.launch("HUCallBlocker-mentes.json") }) { Text("Mentés") } },
        dismissButton = { TextButton(onClick = { showExport = false }) { Text("Mégse") } })
    backup?.let { imported ->
        AlertDialog(onDismissRequest = { backup = null },
            title = { Text("Szabályok visszaállítása?") },
            text = { Text("${imported.rules.countries.size} ország, ${imported.rules.allowed.size} engedélyezett és ${imported.rules.blocked.size} tiltott szám, ${imported.profiles.size} profil. A mentés felülírja a jelenlegi szabályokat és profilokat. A napló és a védelem kapcsolója nem változik.") },
            confirmButton = { Button(onClick = {
                val ok = runCatching { LocalRuleBackup.restore(context, imported); profiles = LocalRuleBackup.profiles(context); refresh() }.isSuccess
                backup = null
                message = if (ok) "A beállítások visszaállítása elkészült." else "A visszaállítás nem sikerült."
            }) { Text("Visszaállítás") } },
            dismissButton = { TextButton(onClick = { backup = null }) { Text("Mégse") } })
    }
    message?.let { AlertDialog(onDismissRequest = { message = null }, title = { Text("Beállítások") },
        text = { Text(it) }, confirmButton = { TextButton(onClick = { message = null }) { Text("Rendben") } }) }
}
