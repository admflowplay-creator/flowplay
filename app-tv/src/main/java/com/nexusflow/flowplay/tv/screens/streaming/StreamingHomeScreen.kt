package com.nexusflow.flowplay.tv.screens.streaming

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.ThinProgressBar
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.HeroAutoRotation
import com.nexusflow.flowplay.core.ui.rememberHeroCarouselState
import com.nexusflow.flowplay.core.util.continueWatchingLine
import com.nexusflow.flowplay.core.util.metadataLine
import com.nexusflow.flowplay.tv.components.SectionTitle
import com.nexusflow.flowplay.tv.screens.live.LiveChannelCard
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import com.nexusflow.flowplay.tv.theme.TvDimens

/**
 * Aba "Início" (home unificada, DNA Apple TV / Prime Video):
 * carrossel "Em Alta" (5 destaques, prévia muda) + hubs de plataformas + fileiras
 * "Continuar Assistindo", "Canais ao vivo • Agora na TV", "Filmes Recentes",
 * "Séries em Destaque" e "Minha Lista". Os detalhes abrem por cima, em TvHomeScreen.
 */
@Composable
fun StreamingHomeScreen(
    state: FlowUiState,
    detailsOpen: Boolean,
    onPlay: (VideoItem) -> Unit,
    onDetails: (VideoItem) -> Unit,
    onSelectProvider: (String) -> Unit,
    onClearProvider: () -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    onOpenChannel: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slides = state.heroSlides
    val carousel = rememberHeroCarouselState(slides.size)
    val listState = rememberLazyListState()
    var heroFocused by remember { mutableStateOf(false) }
    val heroOnScreen by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    // Pausa: foco no hero, detalhes abertos, som ligado ou hero fora da tela.
    HeroAutoRotation(carousel, paused = heroFocused || detailsOpen || !carousel.muted || !heroOnScreen)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(FlowColors.Background),
    ) {
        val screenHeight = maxHeight

        if (slides.isNotEmpty()) {
            TvHeroBackdrop(
                slides = slides,
                state = carousel,
                showPreview = heroOnScreen && !detailsOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(screenHeight * 0.85f),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(screenHeight * 0.85f)
                    .background(
                        Brush.horizontalGradient(
                            0f to FlowColors.Background.copy(alpha = 0.95f),
                            0.55f to Color.Transparent,
                        ),
                    ),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.30f to Color.Transparent,
                            0.72f to FlowColors.Background,
                        ),
                    ),
            )
        }

        val filter = state.selectedProvider
        val movies = state.filtered(state.movies)
        val series = state.filtered(state.series)
        val myList = state.filtered(state.myList)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = TvDimens.TopBarHeight, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (slides.isNotEmpty()) {
                item(key = "hero") {
                    TvHeroContent(
                        slides = slides,
                        state = carousel,
                        height = screenHeight * 0.66f - TvDimens.TopBarHeight,
                        onPlay = onPlay,
                        onDetails = onDetails,
                        onFocusChange = { heroFocused = it },
                    )
                }
            }
            item(key = "hubs") {
                ProviderHubsRow(state.providers, state.selectedProviderId, onSelect = onSelectProvider)
            }
            if (filter != null) {
                item(key = "filter") { ProviderFilterBar(filter, onClear = onClearProvider) }
            }
            if (filter == null && state.continueWatching.isNotEmpty()) {
                item(key = "continue") {
                    ContentRow("CONTINUAR ASSISTINDO", state.continueWatching) { item ->
                        LandscapeProgressCard(item, onClick = { onPlay(item) })
                    }
                }
            }
            if (filter == null && state.mostWatched.isNotEmpty()) {
                item(key = "live") {
                    Column {
                        SectionTitle("CANAIS AO VIVO • AGORA NA TV", Modifier.padding(start = TvDimens.SafeH))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            items(state.mostWatched, key = { it.id }) { ch ->
                                LiveChannelCard(ch, isWatching = false, onClick = { onOpenChannel(ch) }, width = 260.dp)
                            }
                        }
                    }
                }
            }
            val rows = listOf("FILMES RECENTES" to movies, "SÉRIES EM DESTAQUE" to series, "MINHA LISTA" to myList)
            rows.forEach { (title, items) ->
                if (items.isNotEmpty()) {
                    item(key = "row-$title") {
                        ExpandingRow(
                            title = title,
                            items = items,
                            isInMyList = state::isInMyList,
                            onPlay = onPlay,
                            onToggleMyList = onToggleMyList,
                            onDetails = onDetails,
                        )
                    }
                }
            }
            if (filter != null && movies.isEmpty() && series.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Nenhum título de ${filter.name} no catálogo de demonstração.",
                        color = FlowColors.TextSecondary,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = TvDimens.SafeH, vertical = 24.dp),
                    )
                }
            }
        }

    }
}

@Composable
private fun ContentRow(
    title: String,
    items: List<VideoItem>,
    card: @Composable (VideoItem) -> Unit,
) {
    Column {
        SectionTitle(title, Modifier.padding(start = TvDimens.SafeH))
        LazyRow(
            // padding vertical dá espaço para o card escalar 1.06x sem ser cortado.
            contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(items, key = { it.id }) { card(it) }
        }
    }
}

/** Card 16:9 com barra de progresso fina na base. */
@Composable
private fun LandscapeProgressCard(item: VideoItem, onClick: () -> Unit) {
    TvFocusSurface(
        onClick = onClick,
        modifier = Modifier
            .width(268.dp)
            .aspectRatio(16f / 9f),
    ) { _ ->
        ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            if (item.hasProgress) {
                Text(item.continueWatchingLine(), fontSize = 13.sp, color = FlowColors.TextSecondary, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                ThinProgressBar(item.progressFraction, fillBrush = FlowBrushes.KineticHorizontal)
            }
        }
    }
}
