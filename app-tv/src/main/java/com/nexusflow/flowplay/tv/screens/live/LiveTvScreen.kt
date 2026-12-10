package com.nexusflow.flowplay.tv.screens.live

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.LiveBadge
import com.nexusflow.flowplay.core.designsystem.PillBadge
import com.nexusflow.flowplay.core.designsystem.ThinProgressBar
import com.nexusflow.flowplay.core.designsystem.rememberNowMillis
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.FlowVideoSurface
import com.nexusflow.flowplay.core.player.PlayerUiState
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.FlowViewModel
import com.nexusflow.flowplay.core.util.channelHeaderLine
import com.nexusflow.flowplay.core.util.liveProgramTitle
import com.nexusflow.flowplay.core.util.liveTimeRange
import com.nexusflow.flowplay.core.util.upNextLine
import com.nexusflow.flowplay.tv.components.GroupPillsRow
import com.nexusflow.flowplay.tv.components.SectionTitle
import com.nexusflow.flowplay.tv.components.TvChipButton
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import com.nexusflow.flowplay.tv.components.TvIconButton
import com.nexusflow.flowplay.tv.theme.TvDimens

private const val GRID_COLUMNS = 4

/**
 * Aba "Canais" do Dock (Ao Vivo / TV Guide):
 * player ativo (~45% da tela) com informações na base, pílulas de categoria e a grade
 * "Agora na TV". Selecionar um canal da grade troca o que toca no player.
 */
@Composable
fun TvChannelsScreen(
    state: FlowUiState,
    playerState: PlayerUiState,
    vm: FlowViewModel,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val channel = state.nowPlaying?.takeIf { it.isLive }
    val playerHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    val group = state.selectedGroup
    val rows = (group?.channels ?: emptyList()).chunked(GRID_COLUMNS)

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(FlowColors.Background),
        contentPadding = PaddingValues(top = TvDimens.TopBarHeight, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "player") {
            LivePlayerPanel(
                channel = channel,
                playerState = playerState,
                player = vm.playerController.player,
                // Com a Tela de Pausa aberta, a superfície de vídeo pertence a ela (PiP do anúncio).
                showSurface = state.pauseAd == null,
                vm = vm,
                onFullscreen = onFullscreen,
                modifier = Modifier
                    .padding(horizontal = TvDimens.SafeH)
                    .fillMaxWidth()
                    .height(playerHeight),
            )
        }
        item(key = "pills") {
            GroupPillsRow(
                groups = state.channelGroups,
                selectedId = state.selectedGroupId,
                onSelect = vm::selectGroup,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 6.dp),
            )
        }
        item(key = "grid-title") {
            SectionTitle(
                "AGORA NA TV" + (group?.let { " • ${it.name.uppercase()} • ${it.count} ${if (it.count == 1) "CANAL" else "CANAIS"}" } ?: ""),
                Modifier.padding(start = TvDimens.SafeH),
            )
        }
        if (rows.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Nenhum canal nesta categoria ainda.",
                    color = FlowColors.TextSecondary,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = TvDimens.SafeH),
                )
            }
        }
        items(rows, key = { row -> "row-${group?.id}-${row.first().id}" }) { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = TvDimens.SafeH, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                row.forEach { ch ->
                    LiveChannelCard(
                        channel = ch,
                        isWatching = ch.id == channel?.id,
                        onClick = { vm.play(ch) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LivePlayerPanel(
    channel: VideoItem?,
    playerState: PlayerUiState,
    player: Player,
    showSurface: Boolean,
    vm: FlowViewModel,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = rememberNowMillis()
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black),
    ) {
        if (channel != null) ArtworkImage(channel.backdropUrl, channel.id, Modifier.fillMaxSize())
        if (showSurface) {
            FlowVideoSurface(player, Modifier.fillMaxSize(), resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
        }
        // Leitura à esquerda e na base.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.6f to Color.Transparent),
                )
                .background(
                    Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f)),
                ),
        )

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 22.dp),
        ) {
            // [ ● AO VIVO ] TV GLOBO HD • Canal 005
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge()
                Spacer(Modifier.width(12.dp))
                Text(
                    channel?.channelHeaderLine() ?: "Selecione um canal",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(10.dp))
            // Jornal Nacional • Ao Vivo
            Text(
                channel?.liveProgramTitle() ?: "",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                maxLines = 1,
            )
            Spacer(Modifier.height(10.dp))
            // 20:30 – 21:30 ━━━━━━━━──────
            Row(Modifier.widthIn(max = 560.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    channel?.liveTimeRange() ?: "",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FlowColors.TextSecondary,
                )
                Spacer(Modifier.width(14.dp))
                ThinProgressBar(
                    channel?.currentProgram?.progressAt(now) ?: 0f,
                    modifier = Modifier.weight(1f),
                    height = 4.dp,
                    fillBrush = FlowBrushes.KineticHorizontal,
                )
            }
            channel?.upNextLine()?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 14.sp, color = FlowColors.TextTertiary, maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Pausar abre a Tela de Pausa imersiva (Pause Ad) também ao vivo.
                TvIconButton(
                    if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playerState.isPlaying) "Pausar" else "Reproduzir",
                    vm::togglePlayPause,
                )
                TvIconButton(
                    if (playerState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    "Volume",
                    vm::toggleMute,
                )
                TvChipButton("Tela Cheia", onClick = onFullscreen, leading = Icons.Rounded.Fullscreen)
                TvChipButton(
                    "Áudio / Legendas",
                    onClick = vm::toggleSubtitles,
                    leading = Icons.Rounded.Subtitles,
                    highlighted = playerState.subtitlesEnabled,
                )
                TvChipButton("Assistir do início", onClick = vm::watchFromStart, leading = Icons.Rounded.SkipPrevious)
                if (!playerState.isAtLiveEdge) {
                    TvChipButton(
                        text = "Voltar ao vivo",
                        onClick = vm::goLive,
                        highlighted = true,
                        trailing = {
                            Box(
                                Modifier
                                    .padding(start = 8.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(FlowColors.LiveRed),
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * Card de canal ao vivo (fileira da Início e grade da aba Canais):
 * miniatura 16:9 com nº do canal e [ ● AO VIVO ], nome do canal, programa atual e progresso.
 * A miniatura é estática (posterUrl): rodar N streams numa TV de entrada não é viável.
 */
@Composable
fun LiveChannelCard(
    channel: VideoItem,
    isWatching: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
) {
    val now = rememberNowMillis()
    val shape = RoundedCornerShape(12.dp)
    Column(if (width != null) modifier.width(width) else modifier) {
        TvFocusSurface(
            onClick = onClick,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) { _ ->
            ArtworkImage(channel.posterUrl, channel.id, Modifier.fillMaxSize(), contentDescription = channel.title)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
            )
            channel.channelNumber?.let { n ->
                Text(
                    "%03d".format(n),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (channel.isFreeSignal) PillBadge("Aberto", FlowColors.FreeSignal, compact = true)
                LiveBadge(compact = true)
            }
            Text(
                channel.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )
            if (isWatching) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .border(2.dp, Color.White.copy(alpha = 0.8f), shape),
                )
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.RadioButtonChecked, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Você está assistindo", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            channel.currentProgram?.title ?: channel.title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        ThinProgressBar(channel.currentProgram?.progressAt(now) ?: 0f, fillBrush = FlowBrushes.KineticHorizontal)
    }
}
