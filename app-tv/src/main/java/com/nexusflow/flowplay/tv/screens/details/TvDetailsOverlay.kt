package com.nexusflow.flowplay.tv.screens.details

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.data.SampleStreams
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.Episode
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PreviewVideo
import com.nexusflow.flowplay.core.ui.HeroCarouselState
import com.nexusflow.flowplay.core.util.formatHoursMinutes
import com.nexusflow.flowplay.core.util.heroMetaLine
import com.nexusflow.flowplay.tv.components.TvChipButton
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import kotlinx.coroutines.delay

/**
 * Detalhes na mesma tela (sem navegar): painel flutuante sobre a home escurecida.
 * Voltar fecha; quem abriu devolve o foco ao card/botão de origem.
 * Séries: seletor de temporada + lista vertical de episódios (OK toca o episódio).
 */
@Composable
fun TvDetailsOverlay(
    item: VideoItem,
    inMyList: Boolean,
    providerName: String?,
    onPlay: () -> Unit,
    onToggleMyList: () -> Unit,
    onPlayEpisode: (Episode) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val playFocus = remember { FocusRequester() }
    var season by remember(item.id) { mutableIntStateOf(item.seasons.firstOrNull()?.number ?: 1) }
    val episodes = item.seasons.firstOrNull { it.number == season }?.episodes.orEmpty()

    LaunchedEffect(item.id) { runCatching { playFocus.requestFocus() } }

    Box(
        Modifier
            .fillMaxSize()
            .background(FlowColors.Background.copy(alpha = 0.82f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .widthIn(max = 980.dp)
                .fillMaxWidth(0.82f)
                .fillMaxHeight(0.9f)
                .clip(RoundedCornerShape(24.dp))
                .background(FlowColors.WarmSlate)
                .border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(24.dp))
                // O foco do D-pad não escapa para a home por baixo.
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
        ) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                item(key = "header") { DetailsHeader(item) }
                item(key = "actions") {
                    Column(Modifier.padding(horizontal = 40.dp)) {
                        Text(item.heroMetaLine(), color = FlowColors.TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryButton(
                                text = if (item.isSeries) "Assistir T1:E1" else "Assistir",
                                onClick = onPlay,
                                modifier = Modifier.focusRequester(playFocus),
                            )
                            TvChipButton(
                                if (inMyList) "Na Minha Lista" else "Minha Lista",
                                onClick = onToggleMyList,
                                leading = if (inMyList) Icons.Rounded.Check else Icons.Rounded.Add,
                                highlighted = true,
                            )
                            TvChipButton("Fechar", onClick = onClose, leading = Icons.Rounded.Close)
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            item.description,
                            color = FlowColors.TextPrimary,
                            fontSize = 17.sp,
                            lineHeight = 25.sp,
                            modifier = Modifier.widthIn(max = 760.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        InfoLine("Gêneros", item.tags.joinToString(", ").ifEmpty { item.genre.orEmpty() })
                        providerName?.let { InfoLine("Disponível em", it) }
                        item.ageRating?.let { InfoLine("Classificação", "$it anos") }
                    }
                }
                if (item.isSeries && item.seasons.isNotEmpty()) {
                    item(key = "seasons") {
                        Row(
                            Modifier.padding(start = 40.dp, end = 40.dp, top = 28.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Episódios", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(12.dp))
                            item.seasons.forEach { s ->
                                TvChipButton(
                                    "Temporada ${s.number}",
                                    onClick = { season = s.number },
                                    highlighted = s.number == season,
                                )
                            }
                        }
                    }
                    items(episodes, key = { it.id }) { ep ->
                        EpisodeRow(ep, onClick = { onPlayEpisode(ep) })
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsHeader(item: VideoItem) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(300.dp),
    ) {
        ArtworkImage(item.backdropUrl ?: item.posterUrl, item.id, Modifier.fillMaxSize())
        item.previewUrl?.let { url ->
            var ready by remember(item.id) { mutableStateOf(false) }
            LaunchedEffect(item.id) {
                delay(HeroCarouselState.PREVIEW_DELAY_MS)
                ready = true
            }
            if (ready) PreviewVideo(url, Modifier.fillMaxSize(), muted = true, startPositionMs = SampleStreams.PREVIEW_START_MS)
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to FlowColors.WarmSlate)),
        )
        Text(
            item.title.uppercase(),
            color = Color.White,
            fontSize = 40.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 40.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TvFocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(10.dp), focusedScale = 1.06f) { _ ->
        Row(
            Modifier
                .background(Color.White)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.tv.material3.Icon(Icons.Rounded.PlayArrow, null, tint = FlowColors.Background, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = FlowColors.Background, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.padding(top = 4.dp)) {
        Text("$label: ", color = FlowColors.TextTertiary, fontSize = 14.sp)
        Text(value, color = FlowColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EpisodeRow(ep: Episode, onClick: () -> Unit) {
    TvFocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        glow = false,
        modifier = Modifier
            .padding(horizontal = 32.dp, vertical = 6.dp)
            .fillMaxWidth(),
    ) { focused ->
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (focused) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${ep.number}",
                color = FlowColors.TextSecondary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.width(36.dp),
            )
            Box(
                Modifier
                    .width(176.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                ArtworkImage(ep.thumbnailUrl, ep.id, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ep.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(formatHoursMinutes(ep.durationMs), color = FlowColors.TextSecondary, fontSize = 14.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(ep.synopsis, color = FlowColors.TextSecondary, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2)
            }
        }
    }
}
