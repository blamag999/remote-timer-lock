package io.github.blamag999.remotetimerlock

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

class MediaPauseAccess : NotificationListenerService()

internal fun Context.pauseActiveMedia() {
    val manager = getSystemService(MediaSessionManager::class.java)
    val listener = ComponentName(this, MediaPauseAccess::class.java)
    val sessions = try {
        manager.getActiveSessions(listener)
    } catch (_: SecurityException) {
        return
    }
    for (session in sessions) {
        val state = session.playbackState ?: continue
        if (state.state == PlaybackState.STATE_PLAYING &&
            state.actions and (PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE) != 0L) {
            runCatching { session.transportControls.pause() }
        }
    }
}
