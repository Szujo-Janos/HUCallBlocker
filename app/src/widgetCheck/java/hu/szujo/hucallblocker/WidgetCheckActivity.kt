package hu.szujo.hucallblocker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Separate package. It cannot register as a call screening service or read real calls. */
class WidgetCheckActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShieldTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("HU Widgetpróba", style = MaterialTheme.typography.headlineMedium)
                        Text("Külön tesztalkalmazás. A hívásvédelem a Playről telepített appban marad. Itt az „Engedély” felirat és a nulla értékek normálisak.")
                        var visible by rememberSaveable { mutableStateOf(false) }
                        Button(onClick = { visible = true }) { Text("Widget kiválasztása") }
                        WidgetPicker(visible, close = { visible = false })
                        Text("Kézi hozzáadáskor a HU Widgetpróba nevet keresd. A próba eltávolításával a tesztwidgetek is eltűnnek.")
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ProtectionWidget.refresh(this)
    }
}
