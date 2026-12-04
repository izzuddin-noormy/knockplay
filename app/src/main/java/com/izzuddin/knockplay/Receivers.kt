package com.izzuddin.knockplay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

/** Exists only so the user can grant "media access" (lets us see which app is playing). */
class MediaListener : NotificationListenerService()

/** Restarts knock control after a reboot or an app update, if it was on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Settings(context).enabled) {
            try {
                KnockService.start(context)
            } catch (e: Exception) {
                Log.w("KnockPlay", "Could not start after ${intent.action}", e)
            }
        }
    }
}

/** Quick Settings tile: swipe down and tap to switch knock control on or off. */
class KnockTileService : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        val s = Settings(this)
        val turnOn = !s.enabled
        s.enabled = turnOn
        try {
            if (turnOn) KnockService.start(this) else KnockService.stop(this)
        } catch (e: Exception) {
            Log.w("KnockPlay", "Tile toggle failed", e)
        }
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        t.state = if (Settings(this).enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}
