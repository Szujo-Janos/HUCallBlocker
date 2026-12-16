package hu.szujo.hucallblocker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import java.util.UUID

internal object WidgetPinning {
    const val PREFS = "widget_pin_result"
    const val ACTION = "hu.szujo.hucallblocker.WIDGET_PINNED"

    fun request(context: Context, provider: Class<out ProtectionWidget>, token: String): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val component = ComponentName(context, provider)
        if (manager.getInstalledProvidersForPackage(context.packageName, null).none { it.provider == component }) return false
        val intent = Intent(context, WidgetPinnedReceiver::class.java).setAction(ACTION)
            .setData(android.net.Uri.parse("hucallblocker://widget-pin/$token"))
            .putExtra("token", token).putExtra("provider", component.flattenToString())
        val callback = PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_MUTABLE)
        return try {
            manager.requestPinAppWidget(component, null, callback).also { if (!it) callback.cancel() }
        } catch (e: Exception) {
            callback.cancel()
            false
        }
    }

    fun newToken(): String = UUID.randomUUID().toString()
}

class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetPinning.ACTION) return
        val token = intent.getStringExtra("token") ?: return
        val provider = ComponentName.unflattenFromString(intent.getStringExtra("provider") ?: return) ?: return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val manager = AppWidgetManager.getInstance(context)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || manager.getAppWidgetInfo(id)?.provider != provider) return
        context.getSharedPreferences(WidgetPinning.PREFS, Context.MODE_PRIVATE).edit()
            .putString("confirmed_token", token).apply()
        ProtectionWidget.refresh(context)
    }
}
