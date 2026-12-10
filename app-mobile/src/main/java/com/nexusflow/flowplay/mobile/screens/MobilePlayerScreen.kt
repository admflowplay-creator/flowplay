package com.nexusflow.flowplay.mobile.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.LiveBadge
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowWatermark
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.core.util.formatTimecode
import kotlinx.coroutines.delay

/** Player em tela cheia no celular: paisagem + modo imersivo, toque mostra/oculta controles. */
@Composable
fun MobilePlayerScreen(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    onExit: () -> Unit,
) {
    val item = state.nowPlaying
    val activity = LocalContext.current.findActivity()
    var controlsVisible by remember { mutableStateOf(true) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity?.requestedOrientation = previous
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Pausou: o HUD volta.
    LaunchedEffect(playerState.isPlaying) { if (!playerState.isPlaying) controlsVisible = true }

    LaunchedEffect(controlsVisible, playerState.isPlaying, scrubbing) {
        if (controlsVisible && playerState.isPlaying && scrubbing == null) {
            // HUD completo (cabeçalho, marca e controles) some 3 s sem toque enquanto toca.
            delay(3_000)
            controlsVisible = false
        }
    }

    val exit = {
        if (item?.isLive != true) vm.stopPlayback()
        onExit()
    }
    BackHandler(onBack = exit)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { controlsVisible = !controlsVisible },
    ) {
        if (item != null) ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
        if (state.pauseAd == null) FlowVideoSurface(vm.playerController.player, Modifier.fillMaxSize())

        AnimatedVisibility(
            controlsVisible && state.pauseAd == null,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = exit) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar", tint = Color.White) }
                    if (playerState.isLive) LiveBadge(compact = true, modifier = Modifier.padding(end = 8.dp))
                    Text(
                        item?.currentProgram?.title ?: listOfNotNull(item?.title, item?.subtitle).joinToString(" • "),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    FlowWatermark(Modifier.padding(start = 12.dp, end = 4.dp), size = 28.dp)
                }

                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = vm::seekBack) { Icon(Icons.Rounded.Replay10, "Voltar 10 segundos", tint = Color.White, modifier = Modifier.size(36.dp)) }
                    IconButton(onClick = vm::togglePlayPause, modifier = Modifier.size(72.dp)) {
                        Icon(
                            if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (playerState.isPlaying) "Pausar" else "Reproduzir",
                            tint = Color.White,
                            modifier = Modifier.size(56.dp),
                        )
                    }
                    IconButton(onClick = vm::seekForward) { Icon(Icons.Rounded.Forward10, "Avançar 10 segundos", tint = Color.White, modifier = Modifier.size(36.dp)) }
                }

                if (!playerState.isLive && playerState.durationMs > 0) {
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Slider(
                            value = scrubbing ?: playerState.progress,
                            onValueChange = { scrubbing = it },
                            onValueChangeFinished = {
                                scrubbing?.let { vm.seekTo((it * playerState.durationMs).toLong()) }
                                scrubbing = null
                            },
                            colors = SliderDefaults.colors(thumbColor = FlowColors.Magenta, activeTrackColor = FlowColors.Magenta),
                        )
                        Row(Modifier.fillMaxWidth()) {
                            Text(formatTimecode(playerState.positionMs), color = FlowColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                            Box(Modifier.weight(1f))
                            Text(formatTimecode(playerState.durationMs), color = FlowColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
