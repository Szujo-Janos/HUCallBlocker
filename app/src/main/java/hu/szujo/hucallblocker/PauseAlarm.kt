package hu.szujo.hucallblocker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Az alarm csak a jelzést frissíti; a tényleges döntést mindig a határidő szabályozza. */
internal object PauseAlarm {
    fun sync(context: Context) {
        runCatching {
            val manager = context.getSystemService(AlarmManager::class.java)
            val pending = PendingIntent.getBroadcast(context, 2301,
                Intent(context, PauseEndedReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            manager.cancel(pending)
            val until = SettingsStore.pauseUntil(context)
            if (until > 0) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, until, pending)
        }
    }
}

class PauseEndedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        PauseAlarm.sync(context)
        runCatching { ProtectionNotification.sync(context) }
    }
}
