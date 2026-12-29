package com.sparse.launcher

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingInfo(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean,
)

object NowPlayingStore {
    interface TransportHandler {
        fun togglePlayPause()
        fun skipNext()
        fun skipPrevious()
    }

    private val _nowPlaying = MutableStateFlow<NowPlayingInfo?>(null)
    val nowPlaying: StateFlow<NowPlayingInfo?> = _nowPlaying.asStateFlow()

    @Volatile
    private var transportHandler: TransportHandler? = null

    fun update(info: NowPlayingInfo?) { _nowPlaying.value = info }

    fun setTransportHandler(handler: TransportHandler?) {
        transportHandler = handler
    }

    fun togglePlayPause() { transportHandler?.togglePlayPause() }
    fun skipNext() { transportHandler?.skipNext() }
    fun skipPrevious() { transportHandler?.skipPrevious() }

    fun isListenerEnabled(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
}

