package com.edro08.vistra.ui.viewer.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

data class VideoPlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isMuted: Boolean = false,
    val isLooping: Boolean = false,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val aspectRatio: Float? = null,
)

/**
 * Lifecycle-safe wrapper around Jetpack Media3 [ExoPlayer] backed exclusively by
 * Android 15's native hardware decoders (offline-only, local `file://` URIs).
 * All `androidx.media3.*` usage in Vistra is isolated inside `ui.viewer.video`.
 */
class VideoPlayerController(
    context: Context,
) {
    private val appContext = context.applicationContext

    private var _exoPlayer: ExoPlayer? = null
    internal val exoPlayer: ExoPlayer? get() = _exoPlayer

    private val _state = MutableStateFlow(VideoPlaybackState())
    val state: StateFlow<VideoPlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = _exoPlayer
            val dur = p?.duration?.takeIf { it > 0L && it != C.TIME_UNSET }
            val pos = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = dur ?: it.durationMs,
                    positionMs = pos,
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                if (ratio.isFinite() && ratio > 0f) {
                    _state.update { it.copy(aspectRatio = ratio) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    hasError = true,
                    errorMessage = error.errorCodeName,
                )
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        _exoPlayer?.let { return it }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                player.addListener(playerListener)
                _exoPlayer = player
            }
    }

    fun prepareAndPlay(
        filePath: String,
        loopDefault: Boolean,
        muteDefault: Boolean,
    ) {
        val current = _state.value
        if (current.activePath == filePath && _exoPlayer != null && !current.hasError) {
            _exoPlayer?.playWhenReady = true
            return
        }

        val player = ensurePlayer()
        val file = File(filePath)
        val uri = Uri.fromFile(file)

        player.repeatMode = if (loopDefault) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.volume = if (muteDefault) 0f else 1f
        player.setMediaItem(Media3Item.fromUri(uri))
        player.prepare()
        player.playWhenReady = true

        _state.value = VideoPlaybackState(
            activePath = filePath,
            isPlaying = false,
            isBuffering = true,
            isEnded = false,
            positionMs = 0L,
            durationMs = 0L,
            isMuted = muteDefault,
            isLooping = loopDefault,
            hasError = false,
            errorMessage = null,
            aspectRatio = null,
        )
    }

    fun togglePlayPause() {
        val player = _exoPlayer ?: return
        if (_state.value.hasError) return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.playWhenReady = true
            _state.update { it.copy(isEnded = false, positionMs = 0L) }
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun toggleMute() {
        val player = _exoPlayer ?: return
        val nextMuted = !_state.value.isMuted
        player.volume = if (nextMuted) 0f else 1f
        _state.update { it.copy(isMuted = nextMuted) }
    }

    fun toggleLoop() {
        val player = _exoPlayer ?: return
        val nextLoop = !_state.value.isLooping
        player.repeatMode = if (nextLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _state.update { it.copy(isLooping = nextLoop) }
    }

    fun seekTo(positionMs: Long) {
        val player = _exoPlayer ?: return
        val maxDur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
        val clamped = if (maxDur > 0L) positionMs.coerceIn(0L, maxDur) else positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped, isEnded = false) }
    }

    fun seekBy(deltaMs: Long) {
        val player = _exoPlayer ?: return
        val currentPos = player.currentPosition.coerceAtLeast(0L)
        seekTo(currentPos + deltaMs)
    }

    fun syncPosition() {
        val player = _exoPlayer ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
        _state.update {
            if (it.positionMs == pos && it.durationMs == dur) it
            else it.copy(positionMs = pos, durationMs = dur)
        }
    }

    fun pause() {
        _exoPlayer?.pause()
    }

    fun pauseIfActive(filePath: String) {
        if (_state.value.activePath == filePath) {
            _exoPlayer?.pause()
        }
    }

    fun stopAndClear() {
        val player = _exoPlayer ?: return
        player.pause()
        player.stop()
        player.clearMediaItems()
        _state.value = VideoPlaybackState()
    }

    fun release() {
        val player = _exoPlayer ?: return
        _exoPlayer = null
        player.removeListener(playerListener)
        player.release()
        _state.value = VideoPlaybackState()
    }
}
