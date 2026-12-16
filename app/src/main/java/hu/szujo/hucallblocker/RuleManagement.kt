package hu.szujo.hucallblocker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
internal fun RuleManagement(refresh: () -> Unit, openProfiles: () -> Unit, profilesOnly: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf(LocalRuleBackup.profiles(context)) }
    var preset by remember { mutableStateOf<ProfilePresets.Mode?>(null) }
    var showTravel by remember { mutableStateOf(false) }
    var travelCountries by remember { mutableStateOf(emptySet<String>()) }
    var presetError by remember { mutableStateOf(false) }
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

    if (!profilesOnly) {
        GroupHeading("Szabályok és mentések")
        HoneyQuickRow(listOf(
            HoneyAction(Icons.Filled.Tune, "Védelmi\nprofilok", "${profiles.size}/${LocalRuleBackup.slots.size}", openProfiles),
            HoneyAction(Icons.Filled.Save, "Mentés", null, if (!busy) ({ showExport = true }) else null),
            HoneyAction(Icons.Filled.FolderOpen, "Visszaállítás", null, if (!busy) ({ importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) else null)
        ))
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    if (profilesOnly) {
        Text("Kész profilok", style = MaterialTheme.typography.titleLarge)
        HoneyQuickRow(ProfilePresets.Mode.entries.map { mode ->
            val icon = when (mode) {
                ProfilePresets.Mode.STRICT -> Icons.Filled.Security
                ProfilePresets.Mode.TRAVEL -> Icons.Filled.Public
                else -> Icons.Filled.Shield
            }
            HoneyAction(icon, mode.label, null) {
                if (mode == ProfilePresets.Mode.TRAVEL) {
                    travelCountries = emptySet()
                    showTravel = true
                } else preset = mode
            }
        })
        ProfilePresets.Mode.entries.forEach { mode ->
            DetailCard {
                Text(mode.label, style = MaterialTheme.typography.titleMedium)
                Text(mode.description, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("Saját mentett profilok", style = MaterialTheme.typography.titleLarge)
        LocalRuleBackup.slots.forEach { slot ->
            val saved = profiles[slot]
            DetailCard {
                Text(slot, style = MaterialTheme.typography.titleMedium)
                Text(if (saved == null) "Még nincs mentve" else "${saved.countries.size} ország · ${saved.allowed.size} engedélyezett · ${saved.blocked.size} tiltott",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { pendingAction = slot to "save" }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Jelenlegi szabályok mentése")
                }
                if (saved != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { pendingAction = slot to "load" }, modifier = Modifier.weight(1f)) { Text("Alkalmazás") }
                        TextButton(onClick = { pendingAction = slot to "delete" }) { Text("Törlés") }
                    }
                }
            }
        }
    }
    if (showTravel) {
        CountrySelector(travelCountries, { iso, allowed ->
            travelCountries = if (allowed) travelCountries + iso else travelCountries - iso
        }) {
            showTravel = false
            if (travelCountries.isNotEmpty()) preset = ProfilePresets.Mode.TRAVEL
        }
    }
    preset?.let { mode ->
        val selection = if (mode == ProfilePresets.Mode.TRAVEL)
            "\nKiválasztott országok: " + travelCountries.sorted().joinToString(", ") { CountryDialing.name(it) ?: it }
        else ""
        PolishedDialog(onDismissRequest = { preset = null },
            title = { Text("${mode.label} profil alkalmazása?") },
            text = { Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(mode.description + selection)
                Text("A védelem kapcsolója, az időzített szünet és a saját mentett profilok nem változnak.")
                if (mode == ProfilePresets.Mode.STRICT && !ContactChecker.hasPermission(context)) {
                    HighlightMessage("Névjegyengedély nélkül a mentett névjegyek hívásai nem jutnak el a szűrőhöz.")
                }
            } },
            confirmButton = { Button(onClick = {
                val ok = runCatching {
                    val current = SettingsStore.snapshot(context)
                    SettingsStore.restoreRules(context, ProfilePresets.build(mode, current, travelCountries))
                    refresh()
                }.isSuccess
                preset = null
                if (!ok) presetError = true else message = "A profil alkalmazva."
            }) { Text("Alkalmazás") } },
            dismissButton = { TextButton(onClick = { preset = null }) { Text("Mégse") } })
    }
    if (presetError) PolishedDialog(onDismissRequest = { presetError = false },
        title = { Text("A profil nem alkalmazható") },
        text = { Text("A szabályok ellenőrzése sikertelen.") },
        confirmButton = { TextButton(onClick = { presetError = false }) { Text("Rendben") } })
    pendingAction?.let { (slot, action) ->
        PolishedDialog(onDismissRequest = { pendingAction = null },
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
                if (action == "load" && ok) message = "A profil alkalmazva."
                if (!ok) message = "A művelet nem sikerült."
            }) { Text("Rendben") } },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Mégse") } })
    }
    if (showExport) PolishedDialog(onDismissRequest = { showExport = false },
        title = { Text("Mentés fájlba") }, icon = Icons.Filled.Save,
        text = { Text("A fájl tartalmazhat telefonszámokat. Nincs titkosítva. Csak megbízható helyre mentsd; a helyet te választod ki. A hívásnapló nem kerül bele.") },
        confirmButton = { Button(onClick = { showExport = false; exportLauncher.launch("HUCallBlocker-mentes.json") }) { Text("Mentés") } },
        dismissButton = { TextButton(onClick = { showExport = false }) { Text("Mégse") } })
    backup?.let { imported ->
        PolishedDialog(onDismissRequest = { backup = null },
            title = { Text("Szabályok visszaállítása?") }, icon = Icons.Filled.FolderOpen,
            text = { Text("${imported.rules.countries.size} ország, ${imported.rules.allowed.size} engedélyezett és ${imported.rules.blocked.size} tiltott szám, ${imported.profiles.size} profil. A mentés felülírja a jelenlegi szabályokat és profilokat. A napló és a védelem kapcsolója nem változik.") },
            confirmButton = { Button(onClick = {
                val ok = runCatching { LocalRuleBackup.restore(context, imported); profiles = LocalRuleBackup.profiles(context); refresh() }.isSuccess
                backup = null
                message = if (ok) "A beállítások visszaállítása elkészült." else "A visszaállítás nem sikerült."
            }) { Text("Visszaállítás") } },
            dismissButton = { TextButton(onClick = { backup = null }) { Text("Mégse") } })
    }
    message?.let { PolishedDialog(onDismissRequest = { message = null }, title = { Text("Beállítások") },
        text = { Text(it) }, confirmButton = { TextButton(onClick = { message = null }) { Text("Rendben") } }) }
}

@Composable
internal fun ProfilesScreen(refresh: () -> Unit, back: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                Spacer(Modifier.width(8.dp))
                Text("Vissza")
            }
            PageHeading("Védelmi profilok", "Válaszd ki vagy mentsd el a szabályaidat")
            RuleManagement(refresh, {}, profilesOnly = true)
        }
    }
}
