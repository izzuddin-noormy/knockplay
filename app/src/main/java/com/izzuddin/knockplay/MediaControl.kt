package com.izzuddin.knockplay

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat

/**
 * Sends media commands to whatever is playing (Spotify, YouTube, YouTube Music, ...).
 *
 * Preferred path: if "Media access" (notification listener) is granted we talk to the app's
 * MediaSession directly, which lets us target the app that is actually playing and do a proper
 * "previous track" (instead of just restarting the current one).
 * Fallback path: a system media key event, the same thing a Bluetooth headset button sends.
 * Both work while the phone is locked.
 */
object MediaControl {

    fun hasMediaAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun activeController(ctx: Context): MediaController? {
        if (!hasMediaAccess(ctx)) return null
        return try {
            val msm = ctx.getSystemService(MediaSessionManager::class.java)
            val sessions = msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java))
            sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull()
        } catch (e: SecurityException) {
            null
        }
    }

    /** "Spotify · Song title" or null. */
    fun nowPlaying(ctx: Context): String? {
        val c = activeController(ctx) ?: return null
        val app = appLabel(ctx, c.packageName)
        val title = c.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        val state = if (playing) "▶" else "⏸"
        return listOfNotNull(app, title).joinToString(" · ").let { "$state $it" }
    }

    fun appLabel(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        when (pkg) {
            "com.spotify.music" -> "Spotify"
            "com.google.android.youtube" -> "YouTube"
            "com.google.android.apps.youtube.music" -> "YouTube Music"
            else -> pkg
        }
    }

    fun perform(ctx: Context, action: KnockAction, handler: Handler) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val c = activeController(ctx)
        when (action) {
            KnockAction.PLAY_PAUSE -> {
                if (c != null) {
                    if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
                    else c.transportControls.play()
                } else key(am, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            KnockAction.NEXT -> {
                if (c != null) c.transportControls.skipToNext()
                else key(am, KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            KnockAction.PREVIOUS -> {
                if (c != null) {
                    // Most players restart the current track if you're > 3 s in. Jump to 0 first
                    // so "previous" really goes to the previous track.
                    if (positionMs(c) > 3000) {
                        c.transportControls.seekTo(0)
                        handler.postDelayed({ c.transportControls.skipToPrevious() }, 250)
                    } else c.transportControls.skipToPrevious()
                } else key(am, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            KnockAction.VOLUME_UP ->
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
            KnockAction.VOLUME_DOWN ->
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
            KnockAction.NONE -> Unit
        }
    }

    private fun positionMs(c: MediaController): Long {
        val s = c.playbackState ?: return 0
        if (s.state != PlaybackState.STATE_PLAYING) return s.position
        val elapsed = SystemClock.elapsedRealtime() - s.lastPositionUpdateTime
        return s.position + (elapsed * s.playbackSpeed).toLong()
    }

    private fun key(am: AudioManager, code: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}
