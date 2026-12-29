package com.sparse.launcher

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaListenerService : NotificationListenerService(),
    MediaSessionManager.OnActiveSessionsChangedListener {

    private var mediaSessionManager: MediaSessionManager? = null
    private val activeControllers = mutableListOf<Pair<MediaController, MediaController.Callback>>()
    private var currentController: MediaController? = null

    private val transportHandler = object : NowPlayingStore.TransportHandler {
        override fun togglePlayPause() {
            val ctrl = currentController ?: return
            runCatching {
                val state = ctrl.playbackState?.state
                if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                    ctrl.transportControls.pause()
                } else {
                    ctrl.transportControls.play()
                }
            }
        }

        override fun skipNext() {
            runCatching { currentController?.transportControls?.skipToNext() }
        }

        override fun skipPrevious() {
            runCatching { currentController?.transportControls?.skipToPrevious() }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        syncNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        syncNotifications()
    }

    override fun onListenerConnected() {
        syncNotifications()
        NowPlayingStore.setTransportHandler(transportHandler)
        try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            mediaSessionManager = msm
            val cn = ComponentName(this, MediaListenerService::class.java)
            msm.addOnActiveSessionsChangedListener(this, cn)
            onActiveSessionsChanged(msm.getActiveSessions(cn))
        } catch (_: Exception) {}
    }

    override fun onListenerDisconnected() {
        mediaSessionManager?.removeOnActiveSessionsChangedListener(this)
        clearCallbacks()
        currentController = null
        NowPlayingStore.setTransportHandler(null)
        NowPlayingStore.update(null)
        NotificationStore.clear()
    }

    override fun onActiveSessionsChanged(controllers: MutableList<MediaController>?) {
        clearCallbacks()
        controllers?.forEach { registerController(it) }
        syncNowPlaying()
    }

    private fun registerController(controller: MediaController) {
        val cb = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = syncNowPlaying()
            override fun onPlaybackStateChanged(state: PlaybackState?) = syncNowPlaying()
        }
        controller.registerCallback(cb)
        activeControllers += controller to cb
    }

    private fun clearCallbacks() {
        activeControllers.forEach { (ctrl, cb) ->
            try { ctrl.unregisterCallback(cb) } catch (_: Exception) {}
        }
        activeControllers.clear()
    }

    private fun syncNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val pkgs = active
            .asSequence()
            .filter { sbn ->
                sbn.packageName != packageName &&
                    !sbn.isOngoing &&
                    (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .map { it.packageName }
            .toSet()
        NotificationStore.replaceAll(pkgs)
    }

    private fun hasTitle(ctrl: MediaController): Boolean =
        !ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()

    private fun syncNowPlaying() {
        val ctrls = activeControllers.map { it.first }
        val playing = ctrls.firstOrNull { ctrl ->
            val state = ctrl.playbackState?.state
            (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) && hasTitle(ctrl)
        }
        val selected = playing
            ?: currentController?.takeIf { prev ->
                ctrls.any { it.sessionToken == prev.sessionToken } &&
                    prev.playbackState?.state == PlaybackState.STATE_PAUSED &&
                    hasTitle(prev)
            }
            ?: ctrls.firstOrNull { ctrl ->
                ctrl.playbackState?.state == PlaybackState.STATE_PAUSED && hasTitle(ctrl)
            }

        currentController = selected
        if (selected != null) {
            val meta = selected.metadata
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            if (title == null) {
                NowPlayingStore.update(null)
                return
            }
            val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: ""
            val state = selected.playbackState?.state
            val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            NowPlayingStore.update(NowPlayingInfo(title, artist, selected.packageName, isPlaying))
        } else {
            NowPlayingStore.update(null)
        }
    }
}

