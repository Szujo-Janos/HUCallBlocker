package hu.szujo.hucallblocker

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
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
    FeatureRow(Icons.Filled.Tune, "Gyorskapcsoló hozzáadása", "Védelem a lehúzható vezérlőpanelen",
        onClick = { showQuick = true })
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
    FeatureRow(Icons.Filled.Widgets, "Widget hozzáadása", "Védelmi állapot a kezdőképernyőn",
        onClick = {
            val requested = runCatching {
                val manager = AppWidgetManager.getInstance(context)
                manager.isRequestPinAppWidgetSupported &&
                    manager.requestPinAppWidget(ComponentName(context, ProtectionWidget::class.java), null, null)
            }.getOrDefault(false)
            if (!requested) message = "Érintsd hosszan a kezdőképernyőt, válaszd a Widgetek menüt, majd a HU hívásvédelem widgetet."
        })
    message?.let {
        PolishedDialog(onDismissRequest = { message = null }, title = { Text("Gyors elérés") }, icon = Icons.Filled.Widgets,
            text = { Text(it) }, confirmButton = { Button(onClick = { message = null }) { Text("Rendben") } })
    }
}
