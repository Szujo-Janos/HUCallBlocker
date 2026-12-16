package hu.szujo.hucallblocker

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.content.Context
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun QuickAccessSettings() {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var showQuick by remember { mutableStateOf(false) }
    GroupHeading("Gyors elérés")
    var showWidgets by remember { mutableStateOf(false) }
    var pinToken by rememberSaveable { mutableStateOf<String?>(null) }
    var pinProvider by rememberSaveable { mutableStateOf<String?>(null) }
    var pinBefore by rememberSaveable { mutableStateOf(intArrayOf()) }
    var manualHelp by rememberSaveable { mutableStateOf(false) }
    val manualInstructions = "Érintsd hosszan a kezdőképernyő üres részét, válaszd a Widgetek menüt, keresd meg a HU Call Blockert, majd húzd a kívánt widgetet a kezdőképernyőre."
    val addWidget: (Class<out ProtectionWidget>) -> Unit = { provider ->
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, provider)
        val token = WidgetPinning.newToken()
        pinBefore = manager.getAppWidgetIds(component)
        pinProvider = component.flattenToString()
        pinToken = token
    }
    LaunchedEffect(pinToken) {
        val token = pinToken ?: return@LaunchedEffect
        val component = ComponentName.unflattenFromString(pinProvider ?: "") ?: return@LaunchedEffect
        val prefs = context.getSharedPreferences(WidgetPinning.PREFS, Context.MODE_PRIVATE)
        val manager = AppWidgetManager.getInstance(context)
        // Allow the Compose dialog to close before asking the foreground launcher.
        delay(300)
        val alreadyRequested = prefs.getString("requested_token", null) == token
        if (!alreadyRequested) {
            val provider = when (component.className) {
                MiniProtectionWidget::class.java.name -> MiniProtectionWidget::class.java
                CompactProtectionWidget::class.java.name -> CompactProtectionWidget::class.java
                DetailedProtectionWidget::class.java.name -> DetailedProtectionWidget::class.java
                else -> ProtectionWidget::class.java
            }
            val requested = runCatching { WidgetPinning.request(context, provider, token) }.getOrDefault(false)
            if (!requested) {
                pinToken = null
                manualHelp = true
                return@LaunchedEffect
            }
            prefs.edit().putString("requested_token", token).apply()
        }
        repeat(30) {
            val confirmed = prefs.getString("confirmed_token", null) == token ||
                manager.getAppWidgetIds(component).any { it !in pinBefore }
            if (confirmed) {
                pinToken = null
                manualHelp = false
                message = "A widget hozzáadása sikerült."
                return@LaunchedEffect
            }
            delay(1000)
        }
        pinToken = null
        manualHelp = true
    }
    HoneyQuickRow(listOf(
        HoneyAction(Icons.Filled.Tune, "Gyorskapcsoló", null) { showQuick = true },
        HoneyAction(Icons.Filled.Widgets, "Widget", null) { showWidgets = true }
    ))
    if (showWidgets) PolishedDialog(onDismissRequest = { showWidgets = false },
        title = { Text("Widget kiválasztása") }, icon = Icons.Filled.Widgets,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FeatureRow(Icons.Filled.Security, "Mini · 1×1", "Pajzs és állapot", onClick = {
                    showWidgets = false; addWidget(MiniProtectionWidget::class.java)
                })
                FeatureRow(Icons.Filled.ViewCompact, "Kompakt · 2×1", "Állapot és két számláló", onClick = {
                    showWidgets = false; addWidget(CompactProtectionWidget::class.java)
                })
                FeatureRow(Icons.Filled.Radar, "Radar · 4×2", "Átlátszó W3 elrendezés", onClick = {
                    showWidgets = false; addWidget(ProtectionWidget::class.java)
                })
                FeatureRow(Icons.Filled.BarChart, "Részletes · 4×3", "Ellenőrzött, átengedett és blokkolt", onClick = {
                    showWidgets = false; addWidget(DetailedProtectionWidget::class.java)
                })
            }
        }, confirmButton = { TextButton(onClick = { showWidgets = false }) { Text("Bezárás") } })
    if (pinToken != null) {
        Text("A widget hozzáadásának jóváhagyása a kezdőképernyőn történik.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { pinToken = null; manualHelp = true }) { Text("Kézi hozzáadás") }
    }
    if (manualHelp) PolishedDialog(onDismissRequest = { manualHelp = false },
        title = { Text("Widget hozzáadása") }, icon = Icons.Filled.Widgets,
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Az automatikus hozzáadás nem kapott visszaigazolást. Ha a widget már megjelent, nincs további teendő.")
            Text(manualInstructions)
        } },
        dismissButton = { TextButton(onClick = { manualHelp = false }) { Text("Bezárás") } },
        confirmButton = { Button(onClick = {
            manualHelp = false
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }) { Text("Kezdőképernyő") } })
    if (showQuick) PolishedDialog(onDismissRequest = { showQuick = false },
        title = { Text("Gyorskapcsoló") }, icon = Icons.Filled.Tune,
        text = { DetailCard {
            Text("Hívásvédelem egy érintéssel", style = MaterialTheme.typography.titleMedium)
            Text("A telefon lehúzható gyorsbeállításai között közvetlenül kapcsolhatod a védelmet.")
            FeatureRow(Icons.Filled.Security, "HU Call Blocker", "Aktív / kikapcsolt védelem")
        } }, dismissButton = { TextButton(onClick = { showQuick = false }) { Text("Mégse") } },
        confirmButton = { Button(onClick = {
            showQuick = false
            if (Build.VERSION.SDK_INT >= 33) {
                val ok = runCatching {
                    val status = context.getSystemService(StatusBarManager::class.java)
                    status.requestAddTileService(
                        ComponentName(context, QuickProtectionTile::class.java),
                        context.getString(R.string.app_name),
                        Icon.createWithResource(context, R.drawable.ic_status_shield),
                        context.mainExecutor
                    ) { result ->
                        message = when (result) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "A HU Call Blocker csempe hozzáadva."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "A csempe már szerepel a gyorsbeállítások között."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "A csempe nem került hozzáadásra."
                            else -> "A csempe nem adható hozzá automatikusan. Használd a gyorsbeállítások szerkesztését."
                        }
                    }
                }.isSuccess
                if (!ok) message = "A gyorsbeállítások szerkesztőjében add hozzá a HU Call Blocker csempét."
            } else message = "Húzd le a gyorsbeállításokat, nyisd meg a szerkesztést, majd húzd a HU Call Blocker csempét az aktív csempék közé."
        }) { Text("Hozzáadás") } })
    message?.let {
        PolishedDialog(onDismissRequest = { message = null }, title = { Text("Gyors elérés") }, icon = Icons.Filled.Widgets,
            text = { Text(it) }, confirmButton = { Button(onClick = { message = null }) { Text("Rendben") } })
    }
}
