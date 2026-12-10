package com.nexusflow.flowplay.mobile.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusflow.flowplay.core.data.SampleStreams
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.Episode
import com.nexusflow.flowplay.core.model.StreamingProvider
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PreviewVideo
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.HeroAutoRotation
import com.nexusflow.flowplay.core.ui.HeroCarouselState
import com.nexusflow.flowplay.core.ui.rememberHeroCarouselState
import com.nexusflow.flowplay.core.util.formatHoursMinutes
import com.nexusflow.flowplay.core.util.heroMetaLine
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import com.nexusflow.flowplay.mobile.components.ContinueCard
import com.nexusflow.flowplay.mobile.components.LiveChannelTile
import com.nexusflow.flowplay.mobile.components.HorizontalShelf
import com.nexusflow.flowplay.mobile.components.PosterTile
import com.nexusflow.flowplay.mobile.components.SectionHeader
import kotlinx.coroutines.delay

/**
 * Aba "Início" no celular: carrossel "Em Alta" (swipe + auto 15 s + prévia muda), hubs de
 * plataformas com filtro, "Continuar Assistindo", "Canais ao vivo • Agora na TV" e as fileiras
 * de títulos. Detalhes em bottom sheet (toque no card abre direto, sem hover); a rolagem da
 * home é preservada, pois os detalhes não navegam.
 */
@Composable
fun StreamingHomeMobile(
    state: FlowUiState,
    onPlayTitle: (VideoItem) -> Unit,
    onPlay: (VideoItem) -> Unit,
    onPlayEpisode: (VideoItem, Episode) -> Unit,
    onSelectProvider: (String) -> Unit,
    onClearProvider: () -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    onOpenChannel: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slides = state.heroSlides
    val carousel = rememberHeroCarouselState(slides.size)
    val listState = rememberLazyListState()
    val heroOnScreen by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    val details = detailsId?.let { id -> (slides + state.movies + state.series + state.myList).firstOrNull { it.id == id } }
    val openDetails: (VideoItem) -> Unit = { detailsId = it.id }

    val filter = state.selectedProvider
    val movies = state.filtered(state.movies)
    val series = state.filtered(state.series)
    val myList = state.filtered(state.myList)

    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (slides.isNotEmpty()) {
            item(key = "hero") {
                MobileHeroCarousel(
                    slides = slides,
                    carousel = carousel,
                    active = heroOnScreen && details == null,
                    onPlay = onPlayTitle,
                    onDetails = openDetails,
                )
            }
        }
        item(key = "hubs") {
            ProviderHubs(state.providers, state.selectedProviderId, onSelectProvider)
        }
        if (filter != null) {
            item(key = "filter") { FilterChipRow(filter, onClearProvider) }
        }
        if (filter == null && state.continueWatching.isNotEmpty()) {
            item(key = "continue") {
                Column {
                    SectionHeader("Continuar Assistindo", Modifier.padding(top = 8.dp))
                    HorizontalShelf(state.continueWatching, key = { it.id }) { ContinueCard(it, onClick = { onPlay(it) }) }
                }
            }
        }
        if (filter == null && state.mostWatched.isNotEmpty()) {
            item(key = "live") {
                Column {
                    SectionHeader("Canais ao vivo • Agora na TV", Modifier.padding(top = 12.dp))
                    HorizontalShelf(state.mostWatched, key = { it.id }) {
                        LiveChannelTile(it, isWatching = false, onClick = { onOpenChannel(it) }, modifier = Modifier.width(196.dp))
                    }
                }
            }
        }
        listOf("Filmes Recentes" to movies, "Séries em Destaque" to series, "Minha Lista" to myList).forEach { (title, items) ->
            if (items.isNotEmpty()) {
                item(key = "row-$title") {
                    Column {
                        SectionHeader(title, Modifier.padding(top = 12.dp))
                        HorizontalShelf(items, key = { it.id }) {
                            PosterTile(it, onClick = { openDetails(it) }, modifier = Modifier.width(112.dp))
                        }
                    }
                }
            }
        }
        if (filter != null && movies.isEmpty() && series.isEmpty()) {
            item(key = "empty") {
                Text(
                    "Nenhum título de ${filter.name} no catálogo de demonstração.",
                    color = FlowColors.TextSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    if (details != null) {
        MobileDetailsSheet(
            item = details,
            inMyList = state.isInMyList(details),
            providerName = state.providerName(details),
            onPlay = {
                detailsId = null
                onPlayTitle(details)
            },
            onToggleMyList = { onToggleMyList(details) },
            onPlayEpisode = { ep ->
                detailsId = null
                onPlayEpisode(details, ep)
            },
            onDismiss = { detailsId = null },
        )
    }
}

// ------------------------------------------------------------------ hero carrossel

@Composable
private fun MobileHeroCarousel(
    slides: List<VideoItem>,
    carousel: HeroCarouselState,
    active: Boolean,
    onPlay: (VideoItem) -> Unit,
    onDetails: (VideoItem) -> Unit,
) {
    val pager = rememberPagerState { slides.size }
    // Sincroniza auto-rotação ⇄ swipe.
    LaunchedEffect(carousel.index) { if (pager.currentPage != carousel.index) pager.animateScrollToPage(carousel.index) }
    LaunchedEffect(pager.settledPage) { if (pager.settledPage != carousel.index) carousel.go(pager.settledPage) }
    HeroAutoRotation(carousel, paused = !active || pager.isScrollInProgress || !carousel.muted)

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val item = slides[page]
            Box(Modifier.fillMaxSize()) {
                ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
                val url = item.previewUrl
                if (active && page == carousel.index && url != null) {
                    var ready by remember(page) { mutableStateOf(false) }
                    LaunchedEffect(page) {
                        delay(HeroCarouselState.PREVIEW_DELAY_MS)
                        ready = true
                    }
                    if (ready) {
                        PreviewVideo(url, Modifier.fillMaxSize(), muted = carousel.muted, startPositionMs = SampleStreams.PREVIEW_START_MS)
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to FlowColors.Background.copy(alpha = 0.45f),
                                0.25f to Color.Transparent,
                                0.5f to Color.Transparent,
                                1f to FlowColors.Background,
                            ),
                        ),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
                ) {
                    item.badge?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(FlowBrushes.KineticHorizontal)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        item.title.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(item.heroMetaLine(), style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PillButton("Assistir", Icons.Rounded.PlayArrow, primary = true, onClick = { onPlay(item) })
                        PillButton("Detalhes", Icons.Rounded.Add, primary = false, onClick = { onDetails(item) })
                    }
                }
            }
        }

        // Som/Mudo no canto inferior direito.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 44.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, FlowColors.GlassBorder, CircleShape)
                .clickable { carousel.muted = !carousel.muted },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (carousel.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                if (carousel.muted) "Ativar som da prévia" else "Silenciar prévia",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            slides.indices.forEach { i ->
                val w by animateDpAsState(if (i == carousel.index) 32.dp else 7.dp, label = "pill")
                Box(
                    Modifier
                        .width(w)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = if (i == carousel.index) 0.25f else 0.45f))
                        .clickable { carousel.go(i) },
                ) {
                    if (i == carousel.index) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(carousel.progress)
                                .background(FlowBrushes.KineticHorizontal),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillButton(text: String, icon: ImageVector, primary: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) Color.White else Color.White.copy(alpha = 0.16f))
            .then(if (primary) Modifier else Modifier.background(FlowBrushes.Glass).border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(12.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (primary) FlowColors.Background else Color.White
        Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = c, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------ hubs

@Composable
private fun ProviderHubs(providers: List<StreamingProvider>, selectedId: String?, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(providers, key = { it.id }) { p ->
            val selected = p.id == selectedId
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .width(132.dp)
                    .height(64.dp)
                    .clip(shape)
                    .background(FlowColors.WarmSlate)
                    .then(if (selected) Modifier.border(2.dp, FlowBrushes.FocusBorder, shape) else Modifier.border(1.dp, FlowColors.GlassBorder, shape))
                    .clickable { onSelect(p.id) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) HubWave(Modifier.fillMaxSize())
                Text(p.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun HubWave(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "hub-wave")
    val shift by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "shift")
    Box(
        modifier
            .graphicsLayer { translationX = shift * size.width * 0.35f }
            .background(
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.4f to FlowColors.VividMagenta.copy(alpha = 0.28f),
                    0.6f to FlowColors.FlowViolet.copy(alpha = 0.2f),
                    1f to Color.Transparent,
                ),
            ),
    )
}

@Composable
private fun FilterChipRow(provider: StreamingProvider, onClear: () -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Filtrando por ", color = FlowColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Text(provider.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onClear)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Limpar filtro", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ------------------------------------------------------------------ detalhes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileDetailsSheet(
    item: VideoItem,
    inMyList: Boolean,
    providerName: String?,
    onPlay: () -> Unit,
    onToggleMyList: () -> Unit,
    onPlayEpisode: (Episode) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var season by remember(item.id) { mutableIntStateOf(item.seasons.firstOrNull()?.number ?: 1) }
    val episodes = item.seasons.firstOrNull { it.number == season }?.episodes.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = FlowColors.WarmSlate,
        dragHandle = null,
    ) {
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "header") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    ArtworkImage(item.backdropUrl ?: item.posterUrl, item.id, Modifier.fillMaxSize())
                    item.previewUrl?.let { url ->
                        var ready by remember(item.id) { mutableStateOf(false) }
                        LaunchedEffect(item.id) {
                            delay(HeroCarouselState.PREVIEW_DELAY_MS)
                            ready = true
                        }
                        if (ready) PreviewVideo(url, Modifier.fillMaxSize(), startPositionMs = SampleStreams.PREVIEW_START_MS)
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to FlowColors.WarmSlate)),
                    )
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Fechar", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
            item(key = "info") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(4.dp))
                    Text(item.heroMetaLine(), style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(if (item.isSeries) "Assistir T1:E1" else "Assistir", Icons.Rounded.PlayArrow, primary = true, onClick = onPlay)
                        PillButton(
                            if (inMyList) "Na Minha Lista" else "Minha Lista",
                            if (inMyList) Icons.Rounded.Check else Icons.Rounded.Add,
                            primary = false,
                            onClick = onToggleMyList,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(item.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    val genres = item.tags.joinToString(", ").ifEmpty { item.genre.orEmpty() }
                    if (genres.isNotBlank()) Text("Gêneros: $genres", style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary)
                    providerName?.let { Text("Disponível em: $it", style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary) }
                }
            }
            if (item.isSeries && item.seasons.isNotEmpty()) {
                item(key = "seasons") {
                    Column(Modifier.padding(top = 20.dp)) {
                        Text(
                            "Episódios",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(item.seasons, key = { it.number }) { s ->
                                val selected = s.number == season
                                Text(
                                    "Temporada ${s.number}",
                                    color = if (selected) FlowColors.Background else Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
                                        .clickable { season = s.number }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
                items(episodes, key = { it.id }) { ep ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPlayEpisode(ep) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${ep.number}", fontWeight = FontWeight.Black, color = FlowColors.TextSecondary, modifier = Modifier.width(24.dp))
                        Box(
                            Modifier
                                .width(124.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            ArtworkImage(ep.thumbnailUrl, ep.id, Modifier.fillMaxSize())
                            Icon(
                                Icons.Rounded.PlayArrow,
                                null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ep.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatHoursMinutes(ep.durationMs), style = MaterialTheme.typography.labelSmall, color = FlowColors.TextSecondary)
                            Text(ep.synopsis, style = MaterialTheme.typography.bodySmall, color = FlowColors.TextSecondary, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Abas "Filmes", "Séries" e "Minha Lista": grade de pôsteres; o toque abre os detalhes em
 * bottom sheet (mesmo fluxo da Início).
 */
@Composable
fun MobileTitleGrid(
    title: String,
    items: List<VideoItem>,
    state: FlowUiState,
    emptyMessage: String,
    onPlayTitle: (VideoItem) -> Unit,
    onPlayEpisode: (VideoItem, Episode) -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    val details = detailsId?.let { id -> (state.movies + state.series + state.myList).firstOrNull { it.id == id } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 108.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (items.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(emptyMessage, color = FlowColors.TextSecondary)
            }
        }
        gridItems(items, key = { it.id }) { PosterTile(it, onClick = { detailsId = it.id }) }
    }

    if (details != null) {
        MobileDetailsSheet(
            item = details,
            inMyList = state.isInMyList(details),
            providerName = state.providerName(details),
            onPlay = {
                detailsId = null
                onPlayTitle(details)
            },
            onToggleMyList = { onToggleMyList(details) },
            onPlayEpisode = { ep ->
                detailsId = null
                onPlayEpisode(details, ep)
            },
            onDismiss = { detailsId = null },
        )
    }
}
