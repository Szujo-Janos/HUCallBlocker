package hu.szujo.hucallblocker

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

internal class RequiredUpdate(private val activity: ComponentActivity) {
    private val manager by lazy { AppUpdateManagerFactory.create(activity) }
    private val prefs = activity.getSharedPreferences("required_update", 0)
    var requiredBuild by mutableStateOf(prefs.getInt("build", 0).takeIf { it > BuildConfig.VERSION_CODE } ?: 0)
        private set
    var checking by mutableStateOf(false)
        private set
    private var launching = false
    private var automaticAttempted = false
    var message by mutableStateOf("")
        private set

    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        launching = false
        if (requiredBuild > 0) message = "A folytatáshoz telepítsd a frissítést."
        check()
    }

    private fun rememberBuild(build: Int) {
        requiredBuild = build
        prefs.edit().putInt("build", build).apply()
    }

    fun check(manual: Boolean = false) {
        if (checking || launching || activity.isFinishing || activity.isDestroyed) return
        checking = true
        message = ""
        try {
            manager.appUpdateInfo.addOnCompleteListener(activity) { task ->
                checking = false
                if (!task.isSuccessful) {
                    if (requiredBuild > 0) message = "A frissítés ellenőrzése sikertelen. Próbáld újra."
                    return@addOnCompleteListener
                }
                val info = task.result ?: return@addOnCompleteListener
                val availability = info.updateAvailability()
                val inProgress = availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                if (inProgress || (availability == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.availableVersionCode() > BuildConfig.VERSION_CODE)) {
                    rememberBuild(maxOf(requiredBuild, info.availableVersionCode(), BuildConfig.VERSION_CODE + 1))
                    if (manual || inProgress || !automaticAttempted) {
                        automaticAttempted = true
                        val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                        if (info.isUpdateTypeAllowed(options)) {
                            launching = runCatching {
                                manager.startUpdateFlowForResult(info, launcher, options)
                            }.getOrDefault(false)
                            if (!launching) message = "A frissítés nem indítható. Nyisd meg a Google Play Áruházat."
                        } else {
                            message = "A frissítés a Google Play Áruházban telepíthető."
                        }
                    }
                } else if (availability == UpdateAvailability.UPDATE_NOT_AVAILABLE) {
                    rememberBuild(0)
                    automaticAttempted = false
                }
            }
        } catch (_: Exception) {
            checking = false
            if (requiredBuild > 0) message = "A frissítés ellenőrzése sikertelen. Próbáld újra."
        }
    }

    // Activity-scoped task listeners are removed on stop.
    fun onStop() { checking = false }

    fun openStore() {
        val id = activity.packageName
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))) }
            .recoverCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))) }
            .onFailure { message = "A Google Play Áruház nem nyitható meg." }
    }
}

@Composable
internal fun RequiredUpdateScreen(update: RequiredUpdate) {
    ShieldTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.SystemUpdate, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("Frissítés szükséges", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text("A HU Call Blocker új verziója elérhető. A folytatáshoz frissítsd az alkalmazást.", textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                DetailCard {
                    Text("Telepített verzió", style = MaterialTheme.typography.labelMedium)
                    Text("${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.titleLarge)
                    HorizontalDivider()
                    Text("Elérhető kiadás", style = MaterialTheme.typography.labelMedium)
                    Text("Build ${update.requiredBuild}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(24.dp))
                Button(onClick = { update.check(true) }, enabled = !update.checking, modifier = Modifier.fillMaxWidth()) {
                    Text(if (update.checking) "Ellenőrzés…" else "Frissítés most")
                }
                TextButton(onClick = update::openStore) { Text("Google Play megnyitása") }
                if (update.message.isNotBlank()) Text(update.message, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text("A mentett beállítások megmaradnak.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
