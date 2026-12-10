package com.nexusflow.flowplay.mobile.screens

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.nexusflow.flowplay.core.util.channelHeaderLine
import com.nexusflow.flowplay.core.util.liveProgramTitle
import com.nexusflow.flowplay.core.util.liveTimeRange
import com.nexusflow.flowplay.core.util.upNextLine
import com.nexusflow.flowplay.mobile.components.LiveChannelTile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.ui.AspectRatioFrameLayout
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.LiveBadge
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.ThinProgressBar
import com.nexusflow.flowplay.core.designsystem.imageVector
import com.nexusflow.flowplay.core.designsystem.rememberNowMillis
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.FlowViewModel
import kotlinx.coroutines.delay

/**
 * Aba "Canais" no celular: player ao vivo fixo no topo, informações do programa
 * ("[● AO VIVO] TV GLOBO HD • Canal 005", "Jornal Nacional • Ao Vivo", horário, a seguir),
 * ações (Tela Cheia, Áudio / Legendas, Assistir do início), pílulas de categoria e a grade
 * "Agora na TV".
 */
@Composable
fun ChannelsMobile(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val channel = state.nowPlaying?.takeIf { it.isLive }
    val group = state.selectedGroup
    val now = rememberNowMillis()

    Column(modifier.fillMaxSize()) {
        InlineLivePlayer(
            channel = channel,
            playerState = playerState,
            vm = vm,
            showSurface = state.pauseAd == null,
            onFullscreen = onFullscreen,
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sempre presente (mesmo antes do canal sintonizar): inserir o item depois faria a grade
            // "ancorar" no item seguinte e abrir já rolada.
            item(key = "info", span = { GridItemSpan(maxLineSpan) }) {
                if (channel == null) {
                    Text("Sintonizando…", color = FlowColors.TextSecondary)
                } else {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LiveBadge(compact = true)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                channel.channelHeaderLine(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(channel.liveProgramTitle(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(channel.liveTimeRange() ?: "", style = MaterialTheme.typography.labelMedium, color = FlowColors.TextSecondary)
                            Spacer(Modifier.width(10.dp))
                            ThinProgressBar(
                                channel.currentProgram?.progressAt(now) ?: 0f,
                                Modifier.weight(1f),
                                fillBrush = FlowBrushes.KineticHorizontal,
                            )
                        }
                        channel.upNextLine()?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = FlowColors.TextTertiary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(
                                onClick = onFullscreen,
                                label = { Text("Tela Cheia") },
                                leadingIcon = { Icon(Icons.Rounded.Fullscreen, null, Modifier.size(18.dp)) },
                            )
                            AssistChip(
                                onClick = vm::toggleSubtitles,
                                label = { Text("Áudio / Legendas") },
                                leadingIcon = { Icon(Icons.Rounded.Subtitles, null, Modifier.size(18.dp)) },
                                colors = if (playerState.subtitlesEnabled) {
                                    AssistChipDefaults.assistChipColors(containerColor = FlowColors.Magenta, labelColor = Color.White)
                                } else {
                                    AssistChipDefaults.assistChipColors()
                                },
                            )
                            AssistChip(
                                onClick = vm::watchFromStart,
                                label = { Text("Assistir do início") },
                                leadingIcon = { Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(18.dp)) },
                            )
                            if (!playerState.isAtLiveEdge) {
                                AssistChip(
                                    onClick = vm::goLive,
                                    label = { Text("Voltar ao vivo") },
                                    colors = AssistChipDefaults.assistChipColors(containerColor = FlowColors.LiveRed, labelColor = Color.White),
                                )
                            }
                        }
                    }
                }
            }
            item(key = "pills", span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.channelGroups, key = { it.id }) { g ->
                        val on = g.id == state.selectedGroupId
                        FilterChip(
                            selected = on,
                            onClick = { vm.selectGroup(g.id) },
                            label = { Text(g.name) },
                            leadingIcon = { Icon(g.icon.imageVector, null, Modifier.size(16.dp)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FlowColors.Magenta,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                            ),
                        )
                    }
                }
            }
            item(key = "grid-title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Agora na TV" + (group?.let { " • ${it.name}" } ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (group?.channels.isNullOrEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text("Nenhum canal nesta categoria ainda.", color = FlowColors.TextSecondary)
                }
            }
            gridItems(group?.channels ?: emptyList(), key = { "ch-${it.id}" }) { ch ->
                LiveChannelTile(ch, isWatching = ch.id == channel?.id, onClick = { vm.play(ch) })
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun InlineLivePlayer(
    channel: VideoItem?,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    showSurface: Boolean,
    onFullscreen: () -> Unit,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(controlsVisible, playerState.isPlaying) {
        if (controlsVisible && playerState.isPlaying) {
            delay(3_500)
            controlsVisible = false
        }
    }
    val now = rememberNowMillis()

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .clickable { controlsVisible = !controlsVisible },
    ) {
        if (channel != null) ArtworkImage(channel.backdropUrl, channel.id, Modifier.fillMaxSize())
        if (showSurface) {
            FlowVideoSurface(vm.playerController.player, Modifier.fillMaxSize(), AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
        }

        AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.3f to Color.Transparent,
                            0.6f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.8f),
                        ),
                    ),
            ) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveBadge(compact = true)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        channel?.title?.uppercase() ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                ) {
                    ThinProgressBar(
                        channel?.currentProgram?.progressAt(now) ?: 0f,
                        Modifier.padding(horizontal = 8.dp),
                        fillBrush = FlowBrushes.KineticHorizontal,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = vm::togglePlayPause) {
                            Icon(
                                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (playerState.isPlaying) "Pausar" else "Reproduzir",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = vm::toggleMute) {
                            Icon(
                                if (playerState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                "Volume",
                                tint = Color.White,
                            )
                        }
                        Slider(
                            value = playerState.volume,
                            onValueChange = vm::setVolume,
                            modifier = Modifier.width(96.dp),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = vm::toggleSubtitles) {
                            Icon(
                                Icons.Rounded.Subtitles,
                                "Legendas",
                                tint = if (playerState.subtitlesEnabled) FlowColors.Magenta else Color.White,
                            )
                        }
                        IconButton(onClick = onFullscreen) { Icon(Icons.Rounded.Fullscreen, "Tela cheia", tint = Color.White) }
                    }
                }
            }
        }
    }
}

