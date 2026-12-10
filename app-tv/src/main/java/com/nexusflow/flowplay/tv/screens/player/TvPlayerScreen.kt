package com.nexusflow.flowplay.tv.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.LiveBadge
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowWatermark
import com.nexusflow.flowplay.core.designsystem.ThinProgressBar
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.core.util.formatTimecode
import com.nexusflow.flowplay.tv.components.ConfirmKeys
import kotlinx.coroutines.delay

/**
 * Player em tela cheia (VOD e canal ao vivo).
 * OK / Play-Pause = pausar (dispara a Tela de Pausa) • ◀ ▶ = -10s/+10s • Voltar = sair.
 */
@Composable
fun TvPlayerScreen(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    onExit: () -> Unit,
) {
    val item = state.nowPlaying
    val focusRequester = remember { FocusRequester() }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }

    // HUD completo (cabeçalho, marca e controles) some 3 s após a última tecla enquanto toca;
    // qualquer tecla ou pausa reexibe. O vídeo nunca é recriado: só a camada de HUD anima.
    LaunchedEffect(interactions, playerState.isPlaying) {
        controlsVisible = true
        if (playerState.isPlaying) {
            delay(3_000)
            controlsVisible = false
        }
    }
    // Recupera o foco ao abrir e quando a Tela de Pausa fecha.
    LaunchedEffect(state.pauseAd == null) {
        if (state.pauseAd == null) runCatching { focusRequester.requestFocus() }
    }

    BackHandler {
        if (item?.isLive != true) vm.stopPlayback()
        onExit()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                interactions++
                when (event.key) {
                    in ConfirmKeys, Key.MediaPlayPause -> { vm.togglePlayPause(); true }
                    Key.MediaPlay -> { if (!playerState.isPlaying) vm.togglePlayPause(); true }
                    Key.MediaPause -> { if (playerState.isPlaying) vm.togglePlayPause(); true }
                    Key.DirectionLeft, Key.MediaRewind -> { vm.seekBack(); true }
                    Key.DirectionRight, Key.MediaFastForward -> { vm.seekForward(); true }
                    Key.DirectionUp, Key.DirectionDown -> true // só reexibe os controles
                    else -> false
                }
            }
            .focusable(),
    ) {
        if (item != null) ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
        if (state.pauseAd == null) {
            FlowVideoSurface(vm.playerController.player, Modifier.fillMaxSize())
        }

        AnimatedVisibility(
            visible = controlsVisible && state.pauseAd == null,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.7f),
                            0.22f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.9f),
                        ),
                    ),
            ) {
                // Cabeçalho: voltar + título + marca d'água (somem junto com os controles).
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar", tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(
                        listOfNotNull(item?.title, item?.subtitle).joinToString(" • "),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    FlowWatermark()
                }

                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 56.dp, vertical = 40.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (playerState.isLive) {
                            LiveBadge()
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            item?.currentProgram?.title ?: item?.title.orEmpty(),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    ThinProgressBar(playerState.progress, height = 5.dp, fillBrush = FlowBrushes.KineticHorizontal)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Text(formatTimecode(playerState.positionMs), color = FlowColors.TextSecondary, fontSize = 14.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "OK pausa  •  ◀ ▶ 10s  •  Voltar sai",
                            color = FlowColors.TextTertiary,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (playerState.isLive) "AO VIVO" else formatTimecode(playerState.durationMs),
                            color = FlowColors.TextSecondary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}
