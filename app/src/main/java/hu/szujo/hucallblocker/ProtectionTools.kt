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
    if (state.pauseUntil > 0) {
        val seconds = ((state.pauseUntil - now).coerceAtLeast(0L) + 999) / 1000
        val text = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        FeatureRow(Icons.Filled.Timer, "Időzített szünet", "Hátralévő idő: $text",
            trailing = { TextButton(onClick = resume) { Text("Folytatás") } })
    } else if (state.active) {
        FeatureRow(Icons.Filled.Timer, "Szüneteltetés", "15 perc, 1 óra, 4 óra vagy 24 óra",
            onClick = { dialog = "pause" })
    } else if (state.roleHeld) {
        FeatureRow(Icons.Filled.PlayArrow, "Védelem visszakapcsolása", "A korábbi szabályokkal",
            onClick = resume)
    }
    FeatureRow(Icons.Filled.Search, "Szűrés kipróbálása", "Ellenőrzés valódi hívás nélkül",
        onClick = { dialog = "test" })
    FeatureRow(Icons.Filled.Assessment, "Statisztika", "Ma: ${state.statistics.today} · Ebben a hónapban: ${state.statistics.month}",
        onClick = { dialog = "stats" })
    FeatureRow(Icons.Filled.VerifiedUser, "Védelmi ellenőrzés",
        if (state.active) "A hívásszűrés aktív" else "A védelem nem aktív",
        onClick = { dialog = "health" })

    when (dialog) {
        "pause" -> AlertDialog(onDismissRequest = { dialog = "" },
            title = { Text("Meddig szüneteljen a védelem?") },
            text = { Column {
                listOf(15 to "15 perc", 60 to "1 óra", 240 to "4 óra", 1440 to "24 óra").forEach { (minutes, label) ->
                    TextButton(onClick = { dialog = ""; pause(minutes) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
                Text("A határidő után a korábbi szabályok automatikusan érvényesülnek.",
                    style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Mégse") } })
        "test" -> ScreeningPreviewDialog(state) { dialog = "" }
        "stats" -> StatisticsDialog(state) { dialog = "" }
        "health" -> AlertDialog(onDismissRequest = { dialog = "" },
            title = { Text("Védelmi ellenőrzés") },
            text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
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
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Bezárás") } })
    }
}

@Composable
private fun ScreeningPreviewDialog(state: ScreenState, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var number by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Szűrés kipróbálása") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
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
    AlertDialog(onDismissRequest = dismiss, title = { Text("Védelmi statisztika") },
        text = { Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Összes tiltás: ${stats.total}", style = MaterialTheme.typography.headlineSmall)
            Text("Ma: ${stats.today} · Ebben a hónapban: ${stats.month}")
            Text("Utolsó 7 nap", style = MaterialTheme.typography.titleMedium)
            stats.week.forEach { (day, count) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(LocalDate.parse(day).format(DateTimeFormatter.ofPattern("MM. dd.")))
                    Text(count.toString())
                }
                LinearProgressIndicator(progress = { (count.toDouble() / max).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
            }
            Text("Leggyakoribb országok", style = MaterialTheme.typography.titleMedium)
            if (countries.isEmpty()) Text("Még nincs naplózott tiltás.")
            countries.forEach { Text("${it.key}: ${it.value}") }
            Text("Ismétlődő hívók", style = MaterialTheme.typography.titleMedium)
            if (repeated.isEmpty()) Text("Nincs ismétlődő hívó a naplóban.")
            repeated.forEach { Text("${it.key}: ${it.value}") }
            Text("Az összesített számláló a frissítéskor megmaradt naplóból indul. Az országok és az ismétlődő hívók az utolsó 100 bejegyzésből számolódnak. A napló törlése a statisztikát is törli.",
                style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = dismiss) { Text("Bezárás") } })
}
