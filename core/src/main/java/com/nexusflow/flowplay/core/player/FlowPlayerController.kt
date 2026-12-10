package com.nexusflow.flowplay.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.nexusflow.flowplay.core.model.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val isLive: Boolean = false,
    val isAtLiveEdge: Boolean = true,
    val volume: Float = 1f,
    val subtitlesEnabled: Boolean = false,
    val errorMessage: String? = null,
) {
    val isMuted: Boolean get() = volume <= 0f
    val progress: Float get() = if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
}

/** Eventos discretos do player. `UserPaused` é o gatilho da Tela de Pausa com anúncio. */
sealed interface PlayerEvent {
    data object UserPaused : PlayerEvent
    data object UserResumed : PlayerEvent
    data object Ended : PlayerEvent
}

/**
 * Player central (Media3/ExoPlayer) compartilhado por TV e Mobile.
 *
 * Uma única instância vive no ViewModel com escopo de Activity, então a reprodução sobrevive
 * à troca de telas, à troca de modo e à rotação. Deve ser usado na main thread.
 */
@OptIn(UnstableApi::class)
class FlowPlayerController(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val exo: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setSeekBackIncrementMs(SEEK_STEP_MS)
        .setSeekForwardIncrementMs(SEEK_STEP_MS)
        .setHandleAudioBecomingNoisy(true)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .build()

    /** Exposto como [Player] para a camada de UI (PlayerView). */
    val player: Player get() = exo

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PlayerEvent> = _events.asSharedFlow()

    /** Quando true, a próxima pausa não dispara o anúncio (ex.: app indo para segundo plano). */
    private var silentPause = false
    private var subtitlesEnabled = false
    private var volumeBeforeMute = 1f
    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                when {
                    silentPause -> silentPause = false
                    playWhenReady -> _events.tryEmit(PlayerEvent.UserResumed)
                    hasActiveMedia() -> _events.tryEmit(PlayerEvent.UserPaused)
                }
            }
            sync()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            sync()
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            sync()
            if (playbackState == Player.STATE_ENDED) _events.tryEmit(PlayerEvent.Ended)
        }

        override fun onVolumeChanged(volume: Float) = sync()

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(errorMessage = error.errorCodeName) }
        }
    }

    init {
        exo.addListener(listener)
    }

    // ------------------------------------------------------------------ comandos

    fun load(item: VideoItem, autoPlay: Boolean = true) {
        val builder = MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setSubtitle(item.currentProgram?.title ?: item.subtitle)
                    .build(),
            )
        if (item.streamUrl.contains(".m3u8")) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        if (item.isLive) {
            builder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(LIVE_TARGET_OFFSET_MS).build(),
            )
        }
        val mediaItem = builder.build()

        _state.update { it.copy(errorMessage = null) }
        if (!item.isLive && item.progressMs > 0) exo.setMediaItem(mediaItem, item.progressMs)
        else exo.setMediaItem(mediaItem)
        exo.prepare()
        exo.playWhenReady = autoPlay
    }

    fun resume() {
        when (exo.playbackState) {
            Player.STATE_ENDED -> exo.seekToDefaultPosition()
            Player.STATE_IDLE -> exo.prepare()
        }
        exo.play()
    }

    /** @param showAd false para pausas técnicas (segundo plano, PiP fechado etc.). */
    fun pause(showAd: Boolean = true) {
        if (!exo.playWhenReady) return
        silentPause = !showAd
        exo.pause()
    }

    fun togglePlayPause() = if (exo.playWhenReady) pause() else resume()

    fun stop() {
        exo.stop()
        sync()
    }

    fun seekTo(positionMs: Long) = exo.seekTo(positionMs.coerceAtLeast(0))
    fun seekBack() = exo.seekBack()
    fun seekForward() = exo.seekForward()

    /** "Assistir do início": início da janela DVR (ao vivo) ou 0 (VOD). */
    fun watchFromStart() = exo.seekTo(0)

    /** "Assistir agora (ao vivo)": volta para a borda ao vivo. */
    fun goLive() = exo.seekToDefaultPosition()

    fun setVolume(volume: Float) {
        exo.volume = volume.coerceIn(0f, 1f)
    }

    fun toggleMute() {
        if (exo.volume > 0f) {
            volumeBeforeMute = exo.volume
            exo.volume = 0f
        } else {
            exo.volume = volumeBeforeMute.takeIf { it > 0f } ?: 1f
        }
    }

    fun toggleSubtitles() {
        subtitlesEnabled = !subtitlesEnabled
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .setPreferredTextLanguage(if (subtitlesEnabled) "pt" else null)
            .build()
        sync()
    }

    fun release() {
        stopTicker()
        exo.removeListener(listener)
        exo.release()
        scope.cancel()
    }

    // ------------------------------------------------------------------ interno

    private fun hasActiveMedia(): Boolean =
        exo.currentMediaItem != null &&
            (exo.playbackState == Player.STATE_READY || exo.playbackState == Player.STATE_BUFFERING)

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                sync()
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun sync() {
        val live = exo.isCurrentMediaItemLive
        val liveOffset = exo.currentLiveOffset
        _state.update {
            it.copy(
                isPlaying = exo.isPlaying,
                isBuffering = exo.playbackState == Player.STATE_BUFFERING,
                positionMs = exo.currentPosition.coerceAtLeast(0),
                durationMs = exo.duration.takeIf { d -> d != C.TIME_UNSET && d > 0 } ?: 0L,
                bufferedMs = exo.bufferedPosition,
                isLive = live,
                isAtLiveEdge = !live || liveOffset == C.TIME_UNSET || liveOffset < LIVE_EDGE_TOLERANCE_MS,
                volume = exo.volume,
                subtitlesEnabled = subtitlesEnabled,
                errorMessage = if (exo.playerError == null) null else it.errorMessage,
            )
        }
    }

    private companion object {
        const val SEEK_STEP_MS = 10_000L
        const val TICK_MS = 500L
        const val LIVE_TARGET_OFFSET_MS = 8_000L
        const val LIVE_EDGE_TOLERANCE_MS = 20_000L
    }
}
