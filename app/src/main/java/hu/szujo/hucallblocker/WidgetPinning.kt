package hu.szujo.hucallblocker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import java.util.UUID

internal object WidgetPinning {
    const val PREFS = "widget_pin_result"
    const val ACTION = "hu.szujo.hucallblocker.WIDGET_PINNED"
    private const val PENDING = "pending"
    private const val RESULT = "confirmed_token"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ids(context: Context, kind: WidgetKind): IntArray? = try {
        AppWidgetManager.getInstance(context).getAppWidgetIds(kind.component(context))
    } catch (e: RuntimeException) {
        widgetError("ids", e)
        null
    }

    fun confirmed(context: Context, token: String) = prefs(context).getString(RESULT, null) == token

    // Only the click handler calls this. Recomposition, resume and rotation never resend.
    fun request(activity: ComponentActivity?, kind: WidgetKind, token: String, preview: Boolean): PinState {
        if (activity == null || activity.isFinishing || activity.isDestroyed ||
            !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return PinState.NOT_FOREGROUND
        }
        val prefs = prefs(activity)
        var callback: PendingIntent? = null
        var sent = false
        return try {
            val manager = AppWidgetManager.getInstance(activity)
            if (!manager.isRequestPinAppWidgetSupported) return PinState.UNSUPPORTED
            val component = kind.component(activity)
            // Do not filter by getInstalledProvidersForPackage(). Some launchers rebuild
            // that list after an update. Let Android resolve the exact component instead.
            val result = Intent(activity, WidgetPinnedReceiver::class.java)
                .setAction(ACTION)
                .setData(Uri.parse("hucallblocker://widget-pin/$token"))
                .putExtra("kind", kind.name)
            callback = PendingIntent.getBroadcast(activity, 0, result,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
            val extras = if (preview) Bundle().apply {
                // Static preview only. Never pass live call counts to the chooser.
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                    RemoteViews(activity.packageName, kind.layout))
            } else null
            prefs.edit().putString(PENDING, token).remove(RESULT).apply()
            sent = manager.requestPinAppWidget(component, extras, callback)
            if (sent) PinState.SENT else PinState.REJECTED
        } catch (e: IllegalStateException) {
            widgetError("pin-state", e)
            PinState.NOT_FOREGROUND
        } catch (e: RuntimeException) {
            widgetError("pin", e)
            PinState.ERROR
        } finally {
            if (!sent) {
                callback?.cancel()
                if (prefs.getString(PENDING, null) == token) prefs.edit().remove(PENDING).apply()
            }
        }
    }

    fun newToken(): String = UUID.randomUUID().toString()

    fun confirm(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val token = intent.data?.lastPathSegment ?: return
        val kind = WidgetKind.entries.find { it.name == intent.getStringExtra("kind") } ?: return
        val prefs = prefs(context)
        // The success callback may be delivered before the host exposes the new ID.
        // Our immutable, explicit PendingIntent needs no launcher-provided extras.
        if (prefs.getString(PENDING, null) == token) {
            prefs.edit().putString(RESULT, token).remove(PENDING).apply()
        }
        ProtectionWidget.refresh(context, kind)
    }
}

class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = WidgetPinning.confirm(context, intent)
}
