package com.nexusflow.flowplay.core.player

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Superfície de vídeo sem controles nativos (os controles são desenhados em Compose).
 *
 * - Não é focável: no Android TV o PlayerView roubaria o foco do D-pad.
 * - Ao sair da composição, solta o player; outra superfície (ex.: Tela de Pausa) pode assumir.
 */
@OptIn(UnstableApi::class)
@Composable
fun FlowVideoSurface(
    player: Player,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
) {
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                this.resizeMode = resizeMode
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
            view.resizeMode = resizeMode
        },
        onRelease = { view -> view.player = null },
        modifier = modifier,
    )
}
