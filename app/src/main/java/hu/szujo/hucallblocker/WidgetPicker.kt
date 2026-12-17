package hu.szujo.hucallblocker

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

@Composable
internal fun WidgetPicker(visible: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? ComponentActivity
    val owner = LocalLifecycleOwner.current
    var simple by remember { mutableStateOf(WidgetDisplay.simple(context)) }
    var selected by rememberSaveable { mutableStateOf(WidgetKind.MINI) }
    var token by rememberSaveable { mutableStateOf<String?>(null) }
    var before by rememberSaveable { mutableStateOf<IntArray?>(null) }
    var result by rememberSaveable { mutableStateOf<PinState?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }
    var retry by rememberSaveable { mutableStateOf(false) }

    fun request(kind: WidgetKind, withoutPreview: Boolean = false) {
        if (token != null) return
        close()
        help = false
        selected = kind
        retry = withoutPreview
        before = WidgetPinning.ids(context, kind)
        val attempt = WidgetPinning.newToken()
        result = WidgetPinning.request(activity, kind, attempt, !simple && !withoutPreview)
        if (result == PinState.SENT) token = attempt
    }

    // Only observe here. Do not spend the timeout while a system confirmation covers us.
    LaunchedEffect(token, owner) {
        val attempt = token ?: return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val start = SystemClock.elapsedRealtime()
            var previous = WidgetPinning.ids(context, selected)
            while (token == attempt) {
                delay(1200)
                val now = WidgetPinning.ids(context, selected)
                val stable = stableNewBinding(before, previous, now)
                val state = pinState(WidgetPinning.confirmed(context, attempt), stable,
                    SystemClock.elapsedRealtime() - start)
                previous = now
                if (state != PinState.SENT) {
                    if (stable) ProtectionWidget.refresh(context, selected)
                    token = null
                    result = state
                    return@repeatOnLifecycle
                }
            }
        }
    }

    if (visible) PolishedDialog(
        onDismissRequest = close, title = { Text("Widget kiválasztása") }, icon = Icons.Filled.Widgets,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (token != null) Text("Még várjuk a kezdőképernyő válaszát.")
                else {
                    Text("Válassz méretet, majd hagyd jóvá a hozzáadást, ha a telefon rákérdez.")
                    FeatureRow(Icons.Filled.Security, WidgetKind.MINI.title, "Pajzs és állapot",
                        onClick = { request(WidgetKind.MINI) })
                    FeatureRow(Icons.Filled.ViewCompact, WidgetKind.COMPACT.title, "Állapot és két számláló",
                        onClick = { request(WidgetKind.COMPACT) })
                    FeatureRow(Icons.Filled.Radar, WidgetKind.RADAR.title, "Átlátszó W3 elrendezés",
                        onClick = { request(WidgetKind.RADAR) })
                    FeatureRow(Icons.Filled.BarChart, WidgetKind.DETAILED.title, "Ellenőrzött, átengedett és blokkolt",
                        onClick = { request(WidgetKind.DETAILED) })
                }
                TextButton(onClick = { close(); token = null; result = null; help = true }) {
                    Text("Ellenőrzés és javítás")
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Bezárás") } }
    )
    if (token != null) {
        Text("A kérés elküldve. Várjuk a kezdőképernyő válaszát.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { token = null; result = null; help = true }) { Text("Kézi hozzáadás") }
    }

    val state = result
    if (!visible && (help || (state != null && state != PinState.SENT))) {
        fun dismiss() { help = false; result = null }
        PolishedDialog(
            onDismissRequest = { dismiss() },
            title = { Text(if (help) "Widgetek ellenőrzése" else selected.title) },
            icon = Icons.Filled.Widgets,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state != null) Text(state.explanation())
                    if (state == PinState.CONFIRMED || state == PinState.REGISTERED) {
                        Text("Nézd meg a többi kezdőoldalt is. Ha hibásan jelenik meg, itt újratöltheted.")
                    } else {
                        if (!help && !retry && !simple && state != PinState.UNSUPPORTED) {
                            TextButton(onClick = { request(selected, withoutPreview = true) }) {
                                Text("Újrapróbálás előnézet nélkül")
                            }
                        }
                        Text("Kézi hozzáadáshoz tartsd nyomva a kezdőképernyő üres részét, vagy húzd össze két ujjad. A Widgetek menüben keresd ezt az alkalmazást: " +
                            context.getString(R.string.app_name) + ". Húzd a widgetet egy üres helyre.")
                    }
                    WidgetChecks(context, simple) { simple = it }
                }
            },
            dismissButton = { TextButton(onClick = { dismiss() }) { Text("Bezárás") } },
            confirmButton = { Button(onClick = {
                val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(home) }.onSuccess { dismiss() }
                    .onFailure { android.widget.Toast.makeText(context,
                        "Használd a telefon Kezdőlap gombját.", android.widget.Toast.LENGTH_LONG).show() }
            }) { Text("Kezdőképernyő") } }
        )
    }
}

private fun PinState.explanation(): String = when (this) {
    PinState.UNSUPPORTED -> "A telefon kezdőképernyője most nem támogatja az appból indított hozzáadást."
    PinState.REJECTED -> "A rendszer nem fogadta el a kérést. Nézd meg, nincs-e zárolva a kezdőképernyő elrendezése."
    PinState.NOT_FOREGROUND -> "A kéréshez nyisd meg az alkalmazást feloldott képernyőn, majd próbáld újra."
    PinState.ERROR -> "A kérés elküldése közben rendszerhiba történt."
    PinState.SENT -> "Várjuk a kezdőképernyő válaszát."
    PinState.CONFIRMED -> "A kezdőképernyő visszaigazolta a kérést, az Android regisztrálta az új widgetet."
    PinState.REGISTERED -> "Az Android új widgetet jelez, de a kezdőképernyő nem igazolta vissza a kérést. Újabb hozzáadás előtt ellenőrizd a kezdőoldalakat."
    PinState.NOT_FOUND -> "A kezdőképernyő válaszolt, de az új widgetet nem sikerült azonosítani."
    PinState.NO_REPLY -> "Nem érkezett visszaigazolás. Ha már látod a widgetet, ne add hozzá újra."
}

@Composable
private fun WidgetChecks(context: Context, simple: Boolean, change: (Boolean) -> Unit) {
    var refreshCount by remember { mutableIntStateOf(0) }
    val report = remember(refreshCount) {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = runCatching { home.resolveActivity(context.packageManager)?.packageName }.getOrNull()
        val widgets = WidgetKind.entries.joinToString(" · ") { kind ->
            kind.title.substringBefore(" ·") + " " + (WidgetPinning.ids(context, kind)?.size ?: "?")
        }
        "Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "Kezdőképernyő: ${launcher ?: "ismeretlen"}\nRegisztrált widgetek\n$widgets"
    }
    HorizontalDivider()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Egyszerűsített megjelenítés", style = MaterialTheme.typography.titleSmall)
            Text("Betöltési hiba esetén kapcsold be. Az összes kihelyezett widgetre érvényes.",
                style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = simple, onCheckedChange = {
            WidgetDisplay.select(context, it)
            change(it)
            refreshCount++
        })
    }
    SelectionContainer { Text(report, style = MaterialTheme.typography.bodySmall) }
    OutlinedButton(onClick = { ProtectionWidget.refresh(context); refreshCount++ }) {
        Text("Widgetek újratöltése")
    }
    if (refreshCount > 0) Text("Frissítési kísérlet: $refreshCount", style = MaterialTheme.typography.bodySmall)
}
