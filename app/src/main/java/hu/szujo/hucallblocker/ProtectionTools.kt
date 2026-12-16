package hu.szujo.hucallblocker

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ProtectionTools(
    state: ScreenState, pause: (Int) -> Unit, resume: () -> Unit,
    enableRole: () -> Unit, openFilter: () -> Unit, openOptions: () -> Unit,
    requestNotifications: () -> Unit, requestContacts: () -> Unit
) {
    var dialog by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.pauseUntil) {
        now = System.currentTimeMillis()
        if (state.pauseUntil > 0) while (now < state.pauseUntil) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.pauseUntil > 0) {
                val seconds = ((state.pauseUntil - now).coerceAtLeast(0L) + 999) / 1000
                val time = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                HomeActionTile(Icons.Filled.PlayArrow, "Védelem folytatása", time,
                    Modifier.weight(1f).fillMaxHeight(), resume)
            } else if (state.active) {
                HomeActionTile(Icons.Filled.Timer, "Szüneteltetés", "15 perc – 24 óra",
                    Modifier.weight(1f).fillMaxHeight()) { dialog = "pause" }
            } else if (state.roleHeld) {
                HomeActionTile(Icons.Filled.PlayArrow, "Védelem bekapcsolása", "Korábbi szabályokkal",
                    Modifier.weight(1f).fillMaxHeight(), resume)
            } else {
                HomeActionTile(Icons.Filled.Security, "Hívásvédelem", if (state.roleAvailable) "Engedélyezés" else "Nem támogatott",
                    Modifier.weight(1f).fillMaxHeight(), if (state.roleAvailable) enableRole else null)
            }
            HomeActionTile(Icons.Filled.Search, "Szűrés kipróbálása", "Telefonszám ellenőrzése",
                Modifier.weight(1f).fillMaxHeight()) { dialog = "test" }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeActionTile(Icons.Filled.Assessment, "Statisztika", "Ma: ${state.statistics.today} tiltás",
                Modifier.weight(1f).fillMaxHeight()) { dialog = "stats" }
            HomeActionTile(Icons.Filled.VerifiedUser, "Védelmi ellenőrzés",
                if (state.active) "Aktív védelem" else "Nem aktív",
                Modifier.weight(1f).fillMaxHeight()) { dialog = "health" }
        }
    }

    when (dialog) {
        "pause" -> PolishedDialog(onDismissRequest = { dialog = "" },
            title = { Text("Védelem szüneteltetése") }, icon = Icons.Filled.Timer,
            text = { Column {
                listOf(15 to "15 perc", 60 to "1 óra", 240 to "4 óra", 1440 to "24 óra").forEach { (minutes, label) ->
                    OutlinedButton(onClick = { dialog = ""; pause(minutes) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Timer, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(label) }
                }
                Text("A határidő után a korábbi szabályok automatikusan érvényesülnek.",
                    style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Mégse") } })
        "test" -> ScreeningPreviewDialog(state) { dialog = "" }
        "stats" -> StatisticsDialog(state) { dialog = "" }
        "health" -> PolishedDialog(onDismissRequest = { dialog = "" },
            title = { Text("Védelmi ellenőrzés") }, icon = Icons.Filled.VerifiedUser,
            text = { Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureRow(Icons.Filled.Security, "Hívásszűrés",
                    if (state.roleHeld) "Engedélyezve" else if (state.roleAvailable) "Engedély szükséges" else "Nem támogatott",
                    onClick = if (!state.roleHeld && state.roleAvailable) ({ dialog = ""; enableRole() }) else null)
                FeatureRow(Icons.Filled.Shield, "Szűrés állapota",
                    if (state.active) "Aktív" else if (state.pauseUntil > 0) "Időzített szünet" else "Nem aktív",
                    onClick = { dialog = ""; openFilter() })
                FeatureRow(Icons.Filled.Contacts, "Névjegyek",
                    if (state.contactsPermission) "Engedélyezve" else "A mentett számok nem jutnak a szűrőhöz",
                    onClick = if (!state.contactsPermission) ({ dialog = ""; requestContacts() }) else null)
                FeatureRow(Icons.Filled.NotificationsActive, "Értesítések",
                    if (state.notifyAllowed) "Engedélyezve" else "Opcionális, nincs engedélyezve",
                    onClick = if (!state.notifyAllowed) ({ dialog = ""; if (state.active) requestNotifications() else openOptions() }) else null)
                FeatureRow(Icons.Filled.Tune, "Szabályok",
                    "${state.blockedNumbers.size} tiltott szám · ${state.allowedNumbers.size} engedélyezett szám · ${state.allowedCountries.size} ország",
                    onClick = { dialog = ""; openFilter() })
            } },
            confirmButton = { Button(onClick = { dialog = "" }) { Text("Bezárás") } })
    }
}

@Composable
private fun ScreeningPreviewDialog(state: ScreenState, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var number by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    PolishedDialog(onDismissRequest = dismiss, title = { Text("Szűrés kipróbálása") }, icon = Icons.Filled.Search,
        text = { Column(Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = number, onValueChange = { number = it.take(50); result = null },
                enabled = !busy, singleLine = true, label = { Text("Telefonszám") },
                placeholder = { Text("+36 30 123 4567") }, modifier = Modifier.fillMaxWidth())
            Text("Nem indít hívást és nem menti a megadott számot. Az eredmény az alkalmazás szabályait mutatja; a telefon rendszerbeállításai ettől eltérhetnek.", style = MaterialTheme.typography.bodySmall)
            if (!state.contactsPermission) Text("Névjegyengedély nélkül a mentett névjegyek hívásait az Android nem adja át a szűrőnek.", style = MaterialTheme.typography.bodySmall)
            result?.let { HighlightMessage(it) }
        } },
        confirmButton = { Button(enabled = number.isNotBlank() && !busy, onClick = {
            val input = number
            busy = true
            scope.launch {
                result = withContext(Dispatchers.IO) {
                    when {
                        !state.roleHeld || !state.roleAvailable -> "A hívásszűrés nincs engedélyezve."
                        !SettingsStore.enabled(context) -> "Átengedve – a szűrés szünetel."
                        NumberRules.normalize(input) == null -> "Átengedve – nem egyértelmű számformátum."
                        else -> runCatching {
                            val evaluation = ScreeningEvaluator.evaluate(context, input)
                            if (evaluation.decision.block) {
                                "Blokkolva – ${evaluation.decision.reason?.label ?: "Tiltott szám"}. " +
                                    CountryDialing.label(input, evaluation.region, true)
                            } else "Átengedve – a jelenlegi szabályok alapján."
                        }.getOrElse { "A szűrés nem ellenőrizhető; hiba esetén a hívás átengedésre kerül." }
                    }
                }
                busy = false
            }
        }) { Text(if (busy) "Ellenőrzés…" else "Ellenőrzés") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Bezárás") } })
}

@Composable
private fun StatisticsDialog(state: ScreenState, dismiss: () -> Unit) {
    val stats = state.statistics
    val max = (stats.week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val countries = remember(state.calls) {
        state.calls.groupingBy { CountryDialing.label(it.number, it.countryIso, true) }.eachCount()
            .entries.sortedByDescending { it.value }.take(5)
    }
    val repeated = remember(state.calls) {
        state.calls.groupingBy { NumberRules.normalize(it.number) ?: it.number }.eachCount()
            .entries.filter { it.value > 1 }.sortedByDescending { it.value }.take(5)
    }
    PolishedDialog(onDismissRequest = dismiss, title = { Text("Védelmi statisztika") }, icon = Icons.Filled.Assessment,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Összes tiltás", style = MaterialTheme.typography.labelLarge)
                        Text(stats.total.toString(), style = MaterialTheme.typography.displaySmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Ma" to stats.today, "Ebben a hónapban" to stats.month).forEach { (label, value) ->
                        Surface(Modifier.weight(1f), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.padding(12.dp)) {
                                Text(value.toString(), style = MaterialTheme.typography.headlineSmall)
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                DetailCard {
                    Text("Utolsó 7 nap", style = MaterialTheme.typography.titleMedium)
                    if (stats.week.all { it.second == 0L }) {
                        Text("Az elmúlt 7 napban nem volt tiltás.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        stats.week.forEach { (day, count) ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(LocalDate.parse(day).format(DateTimeFormatter.ofPattern("MM. dd.")))
                                Text(count.toString(), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            }
                            if (count > 0) LinearProgressIndicator(
                                progress = { (count.toDouble() / max).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp))
                        }
                    }
                }
                DetailCard {
                    Text("Leggyakoribb országok", style = MaterialTheme.typography.titleMedium)
                    if (countries.isEmpty()) Text("Még nincs naplózott tiltás.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    countries.forEach { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(it.key, Modifier.weight(1f)); Text(it.value.toString())
                    } }
                }
                DetailCard {
                    Text("Ismétlődő hívók", style = MaterialTheme.typography.titleMedium)
                    if (repeated.isEmpty()) Text("Nincs ismétlődő hívó a naplóban.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    repeated.forEach { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(it.key, Modifier.weight(1f)); Text(it.value.toString())
                    } }
                }
                Text("Az összesített számláló a frissítéskor megmaradt naplóból indul. Az országok és az ismétlődő hívók az utolsó 100 bejegyzésből számolódnak. A napló törlése a statisztikát is törli.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, confirmButton = { Button(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text("Bezárás") } })
}
