package hu.szujo.hucallblocker

import android.app.PendingIntent
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Állapotjelzés és gyors megnyitás; a widget nem kapcsolja ki véletlen érintéssel a védelmet. */
class ProtectionWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ProtectionWidget::class.java))
            update(context, manager, ids)
        }

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val roles = context.getSystemService(RoleManager::class.java)
            val held = roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            val active = held && SettingsStore.enabled(context)
            val status = when {
                !held -> "Engedély szükséges"
                active -> "Védelem aktív"
                SettingsStore.pauseUntil(context) > 0 -> "Időzített szünet"
                else -> "Védelem kikapcsolva"
            }
            val open = PendingIntent.getActivity(context, 2501,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val counts = BlockedCallStore.widgetCounts(context)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.protection_widget)
                views.setTextViewText(R.id.widget_status, status)
                views.setTextViewText(R.id.widget_screened, counts.screened.toString())
                views.setTextViewText(R.id.widget_blocked, counts.blocked.toString())
                views.setImageViewResource(R.id.widget_shield, if (active) R.drawable.widget_orbit_shield else R.drawable.widget_orbit_shield_idle)
                views.setTextColor(R.id.widget_status, if (active) 0xFF14634C.toInt() else 0xFF874600.toInt())
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
