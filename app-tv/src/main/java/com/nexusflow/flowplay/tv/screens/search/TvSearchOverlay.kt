package com.nexusflow.flowplay.tv.screens.search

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.ui.FlowUiState
import com.nexusflow.flowplay.core.ui.search
import com.nexusflow.flowplay.core.util.compactMetaLine
import com.nexusflow.flowplay.tv.components.SectionTitle
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import com.nexusflow.flowplay.tv.screens.live.LiveChannelCard
import com.nexusflow.flowplay.tv.theme.TvDimens

private val KeyRows = listOf("ABCDEFGHIJKLM", "NOPQRSTUVWXYZ", "1234567890")

/**
 * Busca da TV (🔍): teclado virtual navegável pelo D-pad (A–Z, 0–9, espaço, apagar, limpar)
 * e resultados em tempo real agrupados em "Filmes & Séries" e "Canais ao vivo".
 * ▼ do teclado desce para os resultados, ▲ volta; Voltar fecha. O foco fica preso no overlay.
 */
@Composable
fun TvSearchOverlay(
    state: FlowUiState,
    onOpenTitle: (VideoItem) -> Unit,
    onOpenChannel: (VideoItem) -> Unit,
    onClose: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, state) { state.search(query) }
    val firstKey = remember { FocusRequester() }

    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { firstKey.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(FlowColors.Background.copy(alpha = 0.97f))
            .background(Brush.verticalGradient(listOf(FlowColors.Violet.copy(alpha = 0.14f), Color.Transparent), endY = 500f))
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup(),
    ) {
        Column(Modifier.fillMaxSize().padding(top = 28.dp)) {
            // Campo (somente leitura: o teclado abaixo escreve nele).
            Row(
                Modifier
                    .padding(horizontal = TvDimens.SafeH)
                    .fillMaxWidth()
                    .background(FlowColors.WarmSlate, RoundedCornerShape(14.dp))
                    .border(1.dp, FlowBrushes.KineticHorizontal, RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = FlowColors.TextSecondary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Text(
                    if (query.isEmpty()) "Filmes, séries, canais, gêneros ou categorias" else "$query▏",
                    color = if (query.isEmpty()) FlowColors.TextTertiary else Color.White,
                    fontSize = 22.sp,
                    fontWeight = if (query.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                if (query.isNotBlank()) {
                    val n = results.titles.size + results.channels.size
                    Text("$n ${if (n == 1) "resultado" else "resultados"}", color = FlowColors.TextTertiary, fontSize = 15.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            VirtualKeyboard(
                firstKey = firstKey,
                onChar = { query += it },
                onSpace = { if (query.isNotEmpty() && !query.endsWith(' ')) query += " " },
                onBackspace = { query = query.dropLast(1) },
                onClear = { query = "" },
                modifier = Modifier.padding(horizontal = TvDimens.SafeH),
            )

            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    query.isBlank() -> {
                        item(key = "suggest") { TitleSection("EM ALTA AGORA", state.heroSlides, onOpenTitle) }
                    }
                    results.isEmpty -> item(key = "none") {
                        Text(
                            "Nada encontrado para “${query.trim()}”. Tente um gênero (ficção), uma plataforma (Max) ou uma categoria (esportes).",
                            color = FlowColors.TextSecondary,
                            fontSize = 17.sp,
                            modifier = Modifier.padding(horizontal = TvDimens.SafeH, vertical = 12.dp),
                        )
                    }
                    else -> {
                        if (results.titles.isNotEmpty()) {
                            item(key = "titles") { TitleSection("FILMES & SÉRIES • ${results.titles.size}", results.titles, onOpenTitle) }
                        }
                        if (results.channels.isNotEmpty()) {
                            item(key = "channels") {
                                Column {
                                    SectionTitle("CANAIS AO VIVO • ${results.channels.size}", Modifier.padding(start = TvDimens.SafeH))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    ) {
                                        items(results.channels, key = { it.id }) { ch ->
                                            LiveChannelCard(ch, isWatching = false, onClick = { onOpenChannel(ch) }, width = 240.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualKeyboard(
    firstKey: FocusRequester,
    onChar: (Char) -> Unit,
    onSpace: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KeyRows.forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { i, c ->
                    Key(
                        label = c.toString(),
                        onClick = { onChar(c.lowercaseChar()) },
                        modifier = if (r == 0 && i == 0) Modifier.focusRequester(firstKey) else Modifier,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key("Espaço", onSpace, icon = Icons.Rounded.SpaceBar, width = 172.dp)
            Key("Apagar", onBackspace, icon = Icons.AutoMirrored.Rounded.Backspace, width = 140.dp)
            Key("Limpar", onClear, icon = Icons.Rounded.Clear, width = 140.dp)
        }
    }
}

@Composable
private fun Key(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    width: androidx.compose.ui.unit.Dp = 46.dp,
) {
    TvFocusSurface(
        onClick = onClick,
        modifier = modifier
            .width(width)
            .height(44.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.12f,
        glow = false,
    ) { focused ->
        Row(
            Modifier
                .fillMaxSize()
                .then(if (focused) Modifier.background(FlowBrushes.SunsetMagenta) else Modifier.background(FlowColors.WarmSlate)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(label, color = Color.White, fontSize = if (icon != null) 14.sp else 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TitleSection(title: String, items: List<VideoItem>, onOpen: (VideoItem) -> Unit) {
    Column {
        SectionTitle(title, Modifier.padding(start = TvDimens.SafeH))
        LazyRow(
            contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(items, key = { it.id }) { item -> SearchPosterCard(item, onClick = { onOpen(item) }) }
        }
    }
}

/** Pôster 2:3 simples (sem prévia): resultados precisam ser leves para filtrar a cada tecla. */
@Composable
private fun SearchPosterCard(item: VideoItem, onClick: () -> Unit) {
    Column(Modifier.width(140.dp)) {
        TvFocusSurface(onClick = onClick, modifier = Modifier.width(140.dp).height(210.dp)) { _ ->
            ArtworkImage(item.posterUrl ?: item.backdropUrl, item.id, Modifier.fillMaxSize(), contentDescription = item.title)
        }
        Spacer(Modifier.height(8.dp))
        Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(item.compactMetaLine(), color = FlowColors.TextTertiary, fontSize = 12.sp, maxLines = 1)
    }
}
