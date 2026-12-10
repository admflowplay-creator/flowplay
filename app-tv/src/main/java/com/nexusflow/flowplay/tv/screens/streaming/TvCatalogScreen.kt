package com.nexusflow.flowplay.tv.screens.streaming

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.tv.theme.TvDimens

/**
 * Abas "Filmes", "Séries" e "Minha Lista" do Dock: título da aba, fileira "Todos" e uma
 * fileira por plataforma (Netflix, Max...), com os mesmos cards expansíveis da Início.
 */
@Composable
fun TvCatalogScreen(
    title: String,
    items: List<VideoItem>,
    state: FlowUiState,
    emptyMessage: String,
    onPlay: (VideoItem) -> Unit,
    onDetails: (VideoItem) -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val byProvider = state.providers
        .map { p -> p to items.filter { it.providerId == p.id } }
        .filter { (_, list) -> list.isNotEmpty() }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(FlowColors.Background),
        contentPadding = PaddingValues(top = TvDimens.TopBarHeight + 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "title") {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall,
                color = FlowColors.TextPrimary,
                modifier = Modifier.padding(horizontal = TvDimens.SafeH, vertical = 8.dp),
            )
        }
        if (items.isEmpty()) {
            item(key = "empty") {
                Text(
                    emptyMessage,
                    color = FlowColors.TextSecondary,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = TvDimens.SafeH, vertical = 16.dp),
                )
            }
            return@LazyColumn
        }
        item(key = "all") {
            ExpandingRow(
                title = "TODOS • ${items.size} ${if (items.size == 1) "TÍTULO" else "TÍTULOS"}",
                items = items,
                isInMyList = state::isInMyList,
                onPlay = onPlay,
                onToggleMyList = onToggleMyList,
                onDetails = onDetails,
            )
        }
        byProvider.forEach { (provider, list) ->
            item(key = "p-${provider.id}") {
                ExpandingRow(
                    title = "EM ${provider.name.uppercase()}",
                    items = list,
                    isInMyList = state::isInMyList,
                    onPlay = onPlay,
                    onToggleMyList = onToggleMyList,
                    onDetails = onDetails,
                )
            }
        }
    }
}
