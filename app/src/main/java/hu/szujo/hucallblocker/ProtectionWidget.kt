package hu.szujo.hucallblocker

import android.app.PendingIntent
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews

internal enum class WidgetKind(
    val provider: Class<out ProtectionWidget>,
    val layout: Int,
    val simpleLayout: Int,
    val title: String
) {
    MINI(MiniProtectionWidget::class.java, R.layout.widget_mini, R.layout.widget_simple_mini, "Mini · 1×1"),
    COMPACT(CompactProtectionWidget::class.java, R.layout.widget_compact, R.layout.widget_simple_compact, "Kompakt · 2×1"),
    RADAR(ProtectionWidget::class.java, R.layout.protection_widget, R.layout.widget_simple_radar, "Radar · 4×2"),
    DETAILED(DetailedProtectionWidget::class.java, R.layout.widget_detailed, R.layout.widget_simple_detailed, "Részletes · 4×3");

    fun component(context: Context) = ComponentName(context, provider)
}

internal fun widgetError(stage: String, e: RuntimeException) {
    // No phone numbers, widget IDs or intent contents in diagnostic messages.
    Log.w("HUWidget", "$stage: ${e.javaClass.simpleName}")
}

internal object WidgetDisplay {
    private const val SIMPLE = "simple_layout"
    fun simple(context: Context): Boolean = WidgetPinning.prefs(context)
        .getBoolean(SIMPLE, preferSimpleWidgets(Build.VERSION.SDK_INT, Build.MANUFACTURER))

    fun select(context: Context, enabled: Boolean) {
        WidgetPinning.prefs(context).edit().putBoolean(SIMPLE, enabled).apply()
        ProtectionWidget.refresh(context)
    }
}

private fun openApp(context: Context): Intent =
    (context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?: Intent(context, MainActivity::class.java))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

private data class WidgetData(
    val active: Boolean, val status: String, val shortStatus: String,
    val counts: BlockedCallStore.WidgetCounts?
) {
    companion object {
        fun read(context: Context, counters: Boolean): WidgetData {
            val counts = try {
                if (counters) BlockedCallStore.widgetCounts(context) else null
            } catch (e: RuntimeException) {
                widgetError("counts", e)
                null
            }
            return try {
                val roles = context.getSystemService(RoleManager::class.java)
                val held = roles != null && roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                    roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
                when {
                    !held -> WidgetData(false, "Engedély szükséges", "Engedély", counts)
                    SettingsStore.enabled(context) -> WidgetData(true, "Védelem aktív", "Aktív", counts)
                    SettingsStore.pauseUntil(context) > 0 -> WidgetData(false, "Időzített szünet", "Szünet", counts)
                    else -> WidgetData(false, "Védelem kikapcsolva", "Kikapcsolva", counts)
                }
            } catch (e: RuntimeException) {
                widgetError("status", e)
                WidgetData(false, "Állapot nem elérhető", "Megnyitás", counts)
            }
        }
    }

    fun render(context: Context, kind: WidgetKind, simple: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, if (simple) kind.simpleLayout else kind.layout)
        views.setTextViewText(R.id.widget_status, if (kind == WidgetKind.MINI || kind == WidgetKind.COMPACT)
            shortStatus else status)
        if (kind != WidgetKind.MINI) {
            views.setTextViewText(R.id.widget_screened, counts?.screened?.toString() ?: "–")
            views.setTextViewText(R.id.widget_blocked, counts?.blocked?.toString() ?: "–")
        }
        if (kind == WidgetKind.DETAILED) {
            val allowed = counts?.let { (it.screened - it.blocked).coerceAtLeast(0) }
            views.setTextViewText(R.id.widget_allowed, allowed?.toString() ?: "–")
        }
        val icon = if (active) R.drawable.widget_radar else R.drawable.widget_radar_idle
        if (simple) {
            // OEM launchers need only display a bounded bitmap, not parse our vector paths.
            try {
                val image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
                val drawable = checkNotNull(context.getDrawable(icon))
                drawable.setBounds(0, 0, image.width, image.height)
                drawable.draw(Canvas(image))
                views.setImageViewBitmap(R.id.widget_shield, image)
            } catch (e: RuntimeException) {
                widgetError("icon", e)
                views.setViewVisibility(R.id.widget_shield, android.view.View.GONE)
            }
        } else views.setImageViewResource(R.id.widget_shield, icon)
        views.setTextColor(R.id.widget_status, if (active) 0xFFB2FFDF.toInt() else 0xFFFFD6A0.toInt())
        val open = PendingIntent.getActivity(context, 2501,
            openApp(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_root, open)
        return views
    }
}

/** Receiver names stay stable so previously placed widgets survive the upgrade. */
open class ProtectionWidget : AppWidgetProvider() {
    internal open val kind: WidgetKind get() = WidgetKind.RADAR

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        publish(context, manager, kind, ids)

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) = publish(context, manager, kind, intArrayOf(appWidgetId))

    // AppWidgetProvider calls onUpdate after onRestored, including reassigned IDs.
    companion object {
        fun refresh(context: Context) {
            WidgetKind.entries.forEach { refresh(context, it) }
        }

        internal fun refresh(context: Context, kind: WidgetKind) {
            val ids = WidgetPinning.ids(context, kind) ?: return
            if (ids.isEmpty()) return
            try {
                publish(context, AppWidgetManager.getInstance(context), kind, ids)
            } catch (e: RuntimeException) {
                widgetError("refresh-$kind", e)
            }
        }

        private fun publish(context: Context, manager: AppWidgetManager, kind: WidgetKind, ids: IntArray) {
            if (ids.isEmpty()) return
            val data = WidgetData.read(context, kind != WidgetKind.MINI)
            val simple = WidgetDisplay.simple(context)
            val normal by lazy { data.render(context, kind, simple) }
            val fallback by lazy { data.render(context, kind, true) }
            for (id in ids) {
                if (id <= 0) continue
                try {
                    manager.updateAppWidget(id, normal)
                } catch (e: RuntimeException) {
                    widgetError("update-$kind", e)
                    // Remote launcher inflation is asynchronous. This catches only local
                    // build / IPC failures. The user can also switch all hosts to simple.
                    try {
                        manager.updateAppWidget(id, if (simple) minimal(context) else fallback)
                    } catch (second: RuntimeException) {
                        widgetError("fallback-$kind", second)
                    }
                }
            }
        }

        private fun minimal(context: Context) = RemoteViews(context.packageName, R.layout.widget_initial).apply {
            setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 2501,
                openApp(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }
}

class MiniProtectionWidget : ProtectionWidget() {
    internal override val kind get() = WidgetKind.MINI
}

class CompactProtectionWidget : ProtectionWidget() {
    internal override val kind get() = WidgetKind.COMPACT
}

class DetailedProtectionWidget : ProtectionWidget() {
    internal override val kind get() = WidgetKind.DETAILED
}
