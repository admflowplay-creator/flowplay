package com.nexusflow.flowplay.core.player

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.nexusflow.flowplay.core.R

/**
 * Prévia de vídeo do hero e do card focado.
 *
 * - Instância própria de ExoPlayer, criada quando entra na composição e liberada ao sair
 *   (só o slide/card ativo carrega vídeo).
 * - Começa transparente e só aparece depois do primeiro quadro: a arte por baixo
 *   continua visível durante o carregamento (nunca tela preta).
 * - Mudo por padrão; com som, não pede foco de áudio para não brigar com o player principal.
 */
@OptIn(UnstableApi::class)
@Composable
fun PreviewVideo(
    url: String,
    modifier: Modifier = Modifier,
    muted: Boolean = true,
    startPositionMs: Long = 0L,
    onFirstFrame: () -> Unit = {},
) {
    val context = LocalContext.current
    val firstFrame by rememberUpdatedState(onFirstFrame)
    var visible by remember(url) { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(600), label = "preview-alpha")

    val player = remember(url) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(url), startPositionMs)
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                visible = true
                firstFrame()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.flow_texture_player_view, null, false) as PlayerView).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                this.player = player
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
        onRelease = { view -> view.player = null },
        modifier = modifier.graphicsLayer { this.alpha = alpha },
    )
}
