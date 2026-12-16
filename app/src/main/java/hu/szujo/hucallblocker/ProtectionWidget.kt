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
open class ProtectionWidget : AppWidgetProvider() {
    protected open val layoutId: Int get() = R.layout.protection_widget
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, manager, ids, layoutId)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val variants = listOf(
                ProtectionWidget::class.java to R.layout.protection_widget,
                MiniProtectionWidget::class.java to R.layout.widget_mini,
                CompactProtectionWidget::class.java to R.layout.widget_compact,
                DetailedProtectionWidget::class.java to R.layout.widget_detailed
            )
            for ((provider, layout) in variants) {
                update(context, manager, manager.getAppWidgetIds(ComponentName(context, provider)), layout)
            }
        }

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray, layout: Int) {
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
                val views = RemoteViews(context.packageName, layout)
                views.setTextViewText(R.id.widget_status, if (layout == R.layout.widget_mini) {
                    if (active) "Aktív" else if (!held) "Engedély" else "Szünet / ki"
                } else status)
                if (layout != R.layout.widget_mini) {
                    views.setTextViewText(R.id.widget_screened, counts.screened.toString())
                    views.setTextViewText(R.id.widget_blocked, counts.blocked.toString())
                }
                if (layout == R.layout.widget_detailed) {
                    views.setTextViewText(R.id.widget_allowed, (counts.screened - counts.blocked).coerceAtLeast(0).toString())
                }
                views.setImageViewResource(R.id.widget_shield, if (active) R.drawable.widget_radar else R.drawable.widget_radar_idle)
                views.setTextColor(R.id.widget_status, if (active) 0xFFB2FFDF.toInt() else 0xFFFFD6A0.toInt())
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}

class MiniProtectionWidget : ProtectionWidget() {
    override val layoutId: Int get() = R.layout.widget_mini
}

class CompactProtectionWidget : ProtectionWidget() {
    override val layoutId: Int get() = R.layout.widget_compact
}

class DetailedProtectionWidget : ProtectionWidget() {
    override val layoutId: Int get() = R.layout.widget_detailed
}
