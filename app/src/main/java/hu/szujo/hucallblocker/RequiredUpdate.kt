package hu.szujo.hucallblocker

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    private var remoteMinimum = prefs.getInt("remote_minimum", 0)
    private var playAvailable = prefs.getInt("build", 0)
    var requiredBuild by mutableStateOf(requiredVersion(BuildConfig.VERSION_CODE, remoteMinimum, playAvailable))
        private set
    var checking by mutableStateOf(false)
        private set
    private var remoteChecking = false
    private var playChecking = false
    private var launching = false
    private var automaticAttempted = false
    private var generation = 0
    private val handler = Handler(Looper.getMainLooper())
    private val retry = object : Runnable {
        override fun run() {
            if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                check()
                handler.postDelayed(this, 60000L)
            }
        }
    }
    var message by mutableStateOf("")
        private set
    var status by mutableStateOf("Még nincs ellenőrizve")
        private set
    private fun updateChecking() { checking = remoteChecking || playChecking }
    private fun recompute() {
        requiredBuild = requiredVersion(BuildConfig.VERSION_CODE, remoteMinimum, playAvailable)
    }
    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        launching = false
        if (requiredBuild > 0) message = "A folytatáshoz telepítsd a frissítést."
        check()
    }

    fun onResume() {
        handler.removeCallbacks(retry)
        check()
        handler.postDelayed(retry, 60000L)
    }

    fun check(manual: Boolean = false) {
        if (activity.isFinishing || activity.isDestroyed) return
        val current = generation
        if (!remoteChecking) {
            remoteChecking = true
            updateChecking()
            activity.lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { UpdatePolicy.fetch() } }
                if (current != generation) return@launch
                remoteChecking = false
                result.onSuccess { policy ->
                    remoteMinimum = policy.minimum
                    prefs.edit().putInt("remote_minimum", remoteMinimum).apply()
                    recompute()
                    status = if (requiredBuild > 0) "Frissítés szükséges"
                        else if (policy.latest > BuildConfig.VERSION_CODE) "Új kiadás előkészítés alatt"
                        else "A verzió naprakész"
                }.onFailure {
                    status = "A saját verzióellenőrzés nem elérhető; korábbi adatok használata."
                }
                updateChecking()
                if (manual && requiredBuild > 0 && !launching && !playChecking) openStore()
            }
        }
        if (playChecking || launching) return
        playChecking = true
        updateChecking()
        try {
            manager.appUpdateInfo.addOnCompleteListener(activity) { task ->
                if (current != generation) return@addOnCompleteListener
                playChecking = false
                updateChecking()
                if (!task.isSuccessful) {
                    message = "A Google Play ellenőrzése sikertelen."
                    if (manual && requiredBuild > 0) openStore()
                    return@addOnCompleteListener
                }
                val info = task.result ?: return@addOnCompleteListener
                val availability = info.updateAvailability()
                val inProgress = availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                if (inProgress || (availability == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.availableVersionCode() > BuildConfig.VERSION_CODE)) {
                    playAvailable = maxOf(info.availableVersionCode(), BuildConfig.VERSION_CODE + 1)
                    prefs.edit().putInt("build", playAvailable).apply()
                    recompute()
                    if (manual || inProgress || !automaticAttempted) {
                        automaticAttempted = true
                        val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                        if (info.isUpdateTypeAllowed(options)) {
                            launching = runCatching {
                                manager.startUpdateFlowForResult(info, launcher, options)
                            }.getOrDefault(false)
                        }
                        if (!launching) {
                            message = "A frissítés a Google Play Áruházban telepíthető."
                            if (manual) openStore()
                        }
                    }
                } else if (availability == UpdateAvailability.UPDATE_NOT_AVAILABLE) {
                    playAvailable = 0
                    prefs.edit().remove("build").apply()
                    recompute()
                    automaticAttempted = false
                    if (requiredBuild > 0) {
                        message = "A kiadás szükséges, de a Play még nem kínálja fel. Próbáld újra."
                        if (manual) openStore()
                    } else message = ""
                } else {
                    message = "A Google Play nem adott egyértelmű verzióinformációt."
                    if (manual && requiredBuild > 0) openStore()
                }
            }
        } catch (_: Exception) {
            playChecking = false
            updateChecking()
            message = "A Google Play ellenőrzése sikertelen."
            if (manual && requiredBuild > 0) openStore()
        }
    }

    fun onStop() {
        handler.removeCallbacks(retry)
        generation++
        remoteChecking = false
        playChecking = false
        updateChecking()
    }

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
                    Text("Szükséges kiadás", style = MaterialTheme.typography.labelMedium)
                    Text("Build ${update.requiredBuild}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(24.dp))
                Button(onClick = { update.check(true) }, enabled = !update.checking, modifier = Modifier.fillMaxWidth()) {
                    Text(if (update.checking) "Ellenőrzés…" else "Frissítés most")
                }
                TextButton(onClick = update::openStore) { Text("Google Play megnyitása") }
                if (update.message.isNotBlank()) Text(update.message, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text("A hívásvédelem és a mentett beállítások megmaradnak.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
