package hu.szujo.hucallblocker

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class QuickProtectionTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!roleHeld()) { updateTile(); return }
        // Kikapcsolás csak feloldott eszközön.
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }

    private fun roleHeld(): Boolean {
        val role = getSystemService(RoleManager::class.java)
        return role.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            role.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun toggle() {
        if (!roleHeld()) { updateTile(); return }
        SettingsStore.setEnabled(this, !SettingsStore.enabled(this))
        runCatching { ProtectionNotification.sync(this) }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val held = roleHeld()
        val active = held && SettingsStore.enabled(this)
        tile.label = getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_status_shield)
        tile.state = when { !held -> Tile.STATE_UNAVAILABLE; active -> Tile.STATE_ACTIVE; else -> Tile.STATE_INACTIVE }
        tile.subtitle = when { !held -> "Engedély szükséges"; active -> "Védelem aktív"; SettingsStore.pauseUntil(this) > 0 -> "Időzített szünet"; else -> "Kikapcsolva" }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching { requestListeningState(context, ComponentName(context, QuickProtectionTile::class.java)) }
        }
    }
}
