package com.nexusflow.flowplay.tv.screens.streaming

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.data.SampleStreams
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.StreamingProvider
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PreviewVideo
import com.nexusflow.flowplay.core.util.compactMetaLine
import com.nexusflow.flowplay.tv.components.SectionTitle
import com.nexusflow.flowplay.tv.components.TvChipButton
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import com.nexusflow.flowplay.tv.components.dpadClickable
import com.nexusflow.flowplay.tv.theme.TvDimens
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ hubs de plataformas

/**
 * Hubs de originais/streamings (estilo Disney+): cards Warm Slate com wordmark branco.
 * Foco: borda Liquid Kinetic + onda de brilho no fundo. Selecionado: filete Kinetic na base.
 * Os nomes são tipográficos: logotipos oficiais exigem licença das marcas.
 */
@Composable
fun ProviderHubsRow(
    providers: List<StreamingProvider>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(providers, key = { it.id }) { p ->
            ProviderHubCard(p, selected = p.id == selectedId, onClick = { onSelect(p.id) })
        }
    }
}

@Composable
private fun ProviderHubCard(provider: StreamingProvider, selected: Boolean, onClick: () -> Unit) {
    TvFocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.08f,
        modifier = Modifier
            .width(190.dp)
            .height(96.dp),
    ) { focused ->
        Box(
            Modifier
                .fillMaxSize()
                .background(FlowColors.WarmSlate),
            contentAlignment = Alignment.Center,
        ) {
            if (focused) WaveGlow(Modifier.fillMaxSize())
            Text(
                provider.name,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
                color = Color.White,
                maxLines = 1,
            )
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(FlowBrushes.KineticHorizontal),
                )
            }
        }
    }
}

/** Onda de brilho Sunset → Magenta → Violet que atravessa o card focado. */
@Composable
private fun WaveGlow(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "wave")
    val shift by t.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "wave-shift",
    )
    Box(
        modifier.graphicsLayer { translationX = shift * size.width * 0.35f }.background(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.35f to FlowColors.SunsetAmber.copy(alpha = 0.18f),
                0.5f to FlowColors.VividMagenta.copy(alpha = 0.28f),
                0.65f to FlowColors.FlowViolet.copy(alpha = 0.2f),
                1f to Color.Transparent,
            ),
        ),
    )
}

/** "Filtrando por Netflix  [ ✕ Limpar filtro ]" */
@Composable
fun ProviderFilterBar(provider: StreamingProvider, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = TvDimens.SafeH), verticalAlignment = Alignment.CenterVertically) {
        Text("Filtrando por ", color = FlowColors.TextSecondary, fontSize = 16.sp)
        Text(provider.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(16.dp))
        TvChipButton("Limpar filtro", onClick = onClear, leading = Icons.Rounded.Close, highlighted = true)
    }
}

// ------------------------------------------------------------------ fileiras com prévia no foco

/** Fileira de pôsteres que expandem com prévia após 650 ms de foco. */
@Composable
fun ExpandingRow(
    title: String,
    items: List<VideoItem>,
    isInMyList: (VideoItem) -> Boolean,
    onPlay: (VideoItem) -> Unit,
    onToggleMyList: (VideoItem) -> Unit,
    onDetails: (VideoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionTitle(title, Modifier.padding(start = TvDimens.SafeH))
        LazyRow(
            // Espaço vertical para o card expandido (1.15x) não ser cortado.
            contentPadding = PaddingValues(horizontal = TvDimens.SafeH, vertical = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(items, key = { it.id }) { item ->
                ExpandingTitleCard(
                    item = item,
                    inMyList = isInMyList(item),
                    onPlay = { onPlay(item) },
                    onToggleMyList = { onToggleMyList(item) },
                    onDetails = { onDetails(item) },
                )
            }
        }
    }
}

private val CardShape = RoundedCornerShape(12.dp)

/**
 * Pôster 2:3 que, após 650 ms com foco, cresce (largura + scale 1.15, z-index e sombra funda)
 * e mostra: prévia muda (só neste card; liberada ao sair), ▶ / + / ⌄ e metadados compactos.
 * OK no card = Assistir; ▼ no card expandido leva às ações; ▲ volta ao card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpandingTitleCard(
    item: VideoItem,
    inMyList: Boolean,
    onPlay: () -> Unit,
    onToggleMyList: () -> Unit,
    onDetails: () -> Unit,
) {
    var within by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val cardFocus = remember { FocusRequester() }
    val actionsFocus = remember { FocusRequester() }
    val bring = remember { BringIntoViewRequester() }

    LaunchedEffect(within) {
        if (within) {
            delay(650)
            expanded = true
        } else {
            expanded = false
        }
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(260) // depois da animação de largura
            bring.bringIntoView()
        }
    }

    val width by animateDpAsState(if (expanded) 380.dp else 150.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "w")
    val scale by animateFloatAsState(
        when {
            expanded -> 1.15f
            within -> 1.06f
            else -> 1f
        },
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "s",
    )
    val elevation by animateDpAsState(if (expanded) 36.dp else if (within) 18.dp else 0.dp, label = "e")

    Box(
        Modifier
            .bringIntoViewRequester(bring)
            .zIndex(if (within) 2f else 0f)
            .width(width)
            .height(225.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, CardShape, clip = false, ambientColor = FlowColors.VividMagenta, spotColor = Color.Black)
            .onFocusChanged { within = it.hasFocus }
            .then(if (within) Modifier.border(2.dp, FlowBrushes.FocusBorder, CardShape) else Modifier)
            .clip(CardShape)
            .background(FlowColors.WarmSlate),
    ) {
        // Alvo de foco do card (OK = Assistir).
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(cardFocus)
                .onKeyEvent { e ->
                    if (expanded && e.key == Key.DirectionDown) {
                        if (e.type == KeyEventType.KeyDown) runCatching { actionsFocus.requestFocus() }
                        true
                    } else {
                        false
                    }
                }
                .dpadClickable(onPlay)
                .focusable(),
        ) {
            if (!expanded) {
                ArtworkImage(item.posterUrl, item.id, Modifier.fillMaxSize(), contentDescription = item.title)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))),
                )
                Text(
                    item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(122.dp),
                    ) {
                        ArtworkImage(item.backdropUrl ?: item.posterUrl, item.id, Modifier.fillMaxSize())
                        item.previewUrl?.let { url ->
                            PreviewVideo(url, Modifier.fillMaxSize(), muted = true, startPositionMs = SampleStreams.PREVIEW_START_MS)
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to FlowColors.WarmSlate)),
                        )
                        Text(
                            item.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.height(48.dp)) // linha de ações (desenhada por cima, focável)
                    Text(
                        item.compactMetaLine(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlowColors.TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.tags.take(3).joinToString("  •  "),
                        fontSize = 12.sp,
                        color = FlowColors.TextTertiary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }

        if (expanded) {
            Row(
                Modifier
                    .padding(start = 12.dp, top = 130.dp)
                    .onKeyEvent { e ->
                        if (e.key == Key.DirectionUp) {
                            if (e.type == KeyEventType.KeyDown) runCatching { cardFocus.requestFocus() }
                            true
                        } else {
                            false
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuickAction(Icons.Rounded.PlayArrow, "Assistir", primary = true, onClick = onPlay, modifier = Modifier.focusRequester(actionsFocus))
                QuickAction(
                    if (inMyList) Icons.Rounded.Check else Icons.Rounded.Add,
                    if (inMyList) "Remover da Minha Lista" else "Adicionar à Minha Lista",
                    onClick = onToggleMyList,
                )
                QuickAction(Icons.Rounded.KeyboardArrowDown, "Detalhes", onClick = onDetails)
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    TvFocusSurface(onClick = onClick, modifier = modifier.size(36.dp), shape = CircleShape, focusedScale = 1.15f, glow = false) { focused ->
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    when {
                        primary || focused -> Color.White
                        else -> Color.White.copy(alpha = 0.12f)
                    },
                )
                .then(if (!primary && !focused) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = if (primary || focused) FlowColors.Background else Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
