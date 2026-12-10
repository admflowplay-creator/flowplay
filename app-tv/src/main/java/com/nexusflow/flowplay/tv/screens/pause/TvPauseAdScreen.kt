package com.nexusflow.flowplay.tv.screens.pause

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.PauseAdLayout
import com.nexusflow.flowplay.core.designsystem.PauseAdMetrics
import com.nexusflow.flowplay.core.model.PauseAd
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.tv.components.ConfirmKeys
import com.nexusflow.flowplay.tv.components.TvFocusSurface

/**
 * TELA DE PAUSA COM ANÚNCIO IMERSIVO na TV (Imagem 3).
 *
 * Controle remoto:
 * - OK em [ ✕ Fechar anúncio ] (foco inicial)  → retoma na hora.
 * - OK em [ ▶ ] do mini-player                  → retoma na hora.
 * - Play / Play-Pause                           → retoma.   Voltar → fecha o anúncio e retoma.
 * - D-pad: ▼ ◀ vão para o ▶;  ▲ ▶ vão para o ✕. O foco fica preso na tela (não vaza para trás).
 *
 * Guarda de KeyUp: o OK que pausou o vídeo tem o KeyDown fora desta tela. Sem a guarda,
 * o KeyUp dele "clicaria" o ✕ focado e fecharia o anúncio no mesmo instante em que abriu.
 */
@Composable
fun TvPauseAdScreen(
    ad: PauseAd,
    item: VideoItem?,
    playerState: PlayerUiState,
    player: Player,
    onClose: () -> Unit,
    onResumeFromPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val closeFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var keyDownSeen by remember { mutableStateOf(false) }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnResume by rememberUpdatedState(onResumeFromPlayer)

    LaunchedEffect(ad.id) {
        keyDownSeen = false
        runCatching { closeFocus.requestFocus() }
    }

    PauseAdLayout(
        ad = ad,
        item = item,
        player = player,
        positionMs = playerState.positionMs,
        metrics = PauseAdMetrics.Tv,
        modifier = modifier
            .fillMaxSize()
            .background(FlowColors.Background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    keyDownSeen = true
                    when (event.key) {
                        Key.DirectionDown, Key.DirectionLeft -> { runCatching { playFocus.requestFocus() }; true }
                        Key.DirectionUp, Key.DirectionRight -> { runCatching { closeFocus.requestFocus() }; true }
                        in ConfirmKeys -> false // o botão focado trata (dpadClickable)
                        else -> true
                    }
                } else if (event.type == KeyEventType.KeyUp) {
                    when {
                        !keyDownSeen -> true // KeyUp órfão (do OK que pausou): ignora
                        event.key == Key.Back || event.key == Key.Escape -> { currentOnClose(); true }
                        event.key == Key.MediaPlay || event.key == Key.MediaPlayPause -> { currentOnResume(); true }
                        event.key in ConfirmKeys -> false
                        else -> true
                    }
                } else {
                    true
                }
            },
        closeButton = {
            TvFocusSurface(
                onClick = { currentOnClose() },
                shape = CircleShape,
                focusedScale = 1.06f,
                modifier = Modifier.focusRequester(closeFocus),
            ) { focused ->
                Row(
                    Modifier
                        .background(if (focused) Color.White else Color.Black.copy(alpha = 0.40f))
                        .border(1.dp, if (focused) Color.White else FlowColors.GlassBorder, CircleShape)
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val c = if (focused) FlowColors.Background else Color.White
                    Icon(Icons.Rounded.Close, null, tint = c, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Fechar anúncio", color = c, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        playButton = {
            TvFocusSurface(
                onClick = { currentOnResume() },
                shape = CircleShape,
                focusedScale = 1.14f,
                modifier = Modifier
                    .size(64.dp)
                    .focusRequester(playFocus),
            ) { focused ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (focused) Color.White else Color.White.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Continuar assistindo",
                        tint = if (focused) FlowColors.Background else Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        },
    )
}
