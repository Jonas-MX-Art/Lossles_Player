package com.audiopuro.app.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audiopuro.app.data.db.TrackEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TransportState(
    val currentUri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false
)

class PlayerFacade(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onActiveUriChanged: (String) -> Unit
) {
    private val _state = MutableStateFlow(TransportState())
    val state = _state.asStateFlow()

    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = sync()
        override fun onPlaybackStateChanged(playbackState: Int) = sync()
        override fun onRepeatModeChanged(repeatMode: Int) { _state.update { it.copy(repeatMode = repeatMode) } }
        override fun onShuffleModeEnabledChanged(shuffle: Boolean) { _state.update { it.copy(shuffleEnabled = shuffle) } }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            sync()
            mediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let(onActiveUriChanged)
        }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, FlatPlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            runCatching {
                controller = f.get().apply { addListener(listener) }
                sync()
                startTicker()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playQueue(tracks: List<TrackEntity>, index: Int) {
        val c = controller ?: return
        if (index !in tracks.indices) return
        val items = tracks.map { t ->
            MediaItem.Builder()
                .setMediaId(t.uri)
                .setUri(Uri.parse(t.uri))
                .setMimeType(t.mimeType.ifBlank { null })
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .setAlbumTitle(t.album)
                        .build()
                )
                .build()
        }
        c.setMediaItems(items, index, 0L)
        c.prepare()
        c.play()
        onActiveUriChanged(tracks[index].uri)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) c.prepare()
            c.play()
        }
    }

    fun next() { controller?.let { if (it.hasNextMediaItem()) { it.seekToNextMediaItem(); it.play() } } }

    fun previous() {
        controller?.let {
            if (it.currentPosition > 3000L) it.seekTo(0L)
            else if (it.hasPreviousMediaItem()) { it.seekToPreviousMediaItem(); it.play() }
            else it.seekTo(0L)
        }
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    private fun sync() {
        val c = controller ?: return
        _state.update {
            it.copy(
                currentUri = c.currentMediaItem?.mediaId,
                isPlaying = c.isPlaying,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = c.duration.takeIf { d -> d > 0L } ?: 0L,
                repeatMode = c.repeatMode,
                shuffleEnabled = c.shuffleModeEnabled
            )
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.isPlaying) {
                        _state.update {
                            it.copy(
                                positionMs = c.currentPosition.coerceAtLeast(0L),
                                durationMs = c.duration.takeIf { d -> d > 0L } ?: it.durationMs
                            )
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    fun release() {
        tickerJob?.cancel()
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
    }
}
