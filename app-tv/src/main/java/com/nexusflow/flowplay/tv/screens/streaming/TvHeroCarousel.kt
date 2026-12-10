package com.nexusflow.flowplay.tv.screens.streaming

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.data.SampleStreams
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.player.PreviewVideo
import com.nexusflow.flowplay.core.ui.HeroCarouselState
import com.nexusflow.flowplay.core.util.heroMetaLine
import com.nexusflow.flowplay.tv.components.TvFocusSurface
import com.nexusflow.flowplay.tv.theme.TvDimens
import kotlinx.coroutines.delay

/**
 * Camada de fundo do carrossel: backdrop de cada slide em crossfade e, só no slide ativo,
 * a prévia muda que entra 1,5 s depois por cima da imagem (nunca tela preta).
 */
@Composable
fun TvHeroBackdrop(
    slides: List<VideoItem>,
    state: HeroCarouselState,
    showPreview: Boolean,
    modifier: Modifier = Modifier,
) {
    Crossfade(targetState = state.index, animationSpec = tween(900), modifier = modifier, label = "hero-slide") { i ->
        val item = slides.getOrNull(i) ?: return@Crossfade
        Box(Modifier.fillMaxSize()) {
            ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
            val url = item.previewUrl
            if (showPreview && i == state.index && url != null) {
                var ready by remember(i) { mutableStateOf(false) }
                LaunchedEffect(i) {
                    delay(HeroCarouselState.PREVIEW_DELAY_MS)
                    ready = true
                }
                if (ready) {
                    PreviewVideo(
                        url = url,
                        muted = state.muted,
                        startPositionMs = SampleStreams.PREVIEW_START_MS,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/**
 * Conteúdo do hero (rola com a home): selo, título, metadados, sinopse, ▶ Assistir / + Detalhes,
 * botão de som, setas ‹ › e pílulas com a barra de 15 s.
 * D-pad: ◀ no "Assistir" volta um slide; ▶ no botão de som avança.
 */
@Composable
fun TvHeroContent(
    slides: List<VideoItem>,
    state: HeroCarouselState,
    height: Dp,
    onPlay: (VideoItem) -> Unit,
    onDetails: (VideoItem) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = slides.getOrNull(state.index) ?: return
    // 0 = Assistir, 1 = Detalhes, 2 = Som
    var focusedSlot by remember { mutableIntStateOf(-1) }

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .onFocusChanged { onFocusChange(it.hasFocus) }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when {
                    e.key == Key.DirectionLeft && focusedSlot == 0 -> { state.previous(); true }
                    e.key == Key.DirectionRight && focusedSlot == 2 -> { state.next(); true }
                    else -> false
                }
            },
    ) {
        // Setas discretas nas laterais (indicação visual; no D-pad, ◀ ▶ nas pontas dos botões).
        SideArrow(left = true, Modifier.align(Alignment.CenterStart).padding(start = 12.dp))
        SideArrow(left = false, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))

        Column(
            Modifier
                .fillMaxSize()
                .padding(start = TvDimens.SafeH, end = TvDimens.SafeH, bottom = 6.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            AnimatedContent(
                targetState = item,
                transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(300)) },
                contentKey = { it.id },
                label = "hero-copy",
            ) { slide ->
                Column {
                    slide.badge?.let { HeroBadge(it) }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        slide.title.uppercase(),
                        fontSize = 46.sp,
                        lineHeight = 48.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(slide.heroMetaLine(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = FlowColors.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        slide.description,
                        fontSize = 16.sp,
                        lineHeight = 23.sp,
                        color = FlowColors.TextPrimary,
                        maxLines = 3,
                        modifier = Modifier.widthIn(max = 600.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HeroButton(
                    text = "Assistir",
                    icon = { c -> Icon(Icons.Rounded.PlayArrow, null, tint = c, modifier = Modifier.size(24.dp)) },
                    primary = true,
                    onClick = { onPlay(item) },
                    onFocused = { if (it) focusedSlot = 0 },
                )
                Spacer(Modifier.width(14.dp))
                HeroButton(
                    text = "Detalhes",
                    icon = { c -> Icon(Icons.Rounded.Add, null, tint = c, modifier = Modifier.size(22.dp)) },
                    primary = false,
                    onClick = { onDetails(item) },
                    onFocused = { if (it) focusedSlot = 1 },
                )
                Spacer(Modifier.weight(1f))
                MuteButton(
                    muted = state.muted,
                    onClick = { state.muted = !state.muted },
                    onFocused = { if (it) focusedSlot = 2 },
                )
            }
            Spacer(Modifier.height(18.dp))
            HeroPills(
                count = slides.size,
                active = state.index,
                progress = state.progress,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun HeroBadge(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.2.sp,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(FlowBrushes.KineticHorizontal)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun HeroButton(
    text: String,
    icon: @Composable (Color) -> Unit,
    primary: Boolean,
    onClick: () -> Unit,
    onFocused: (Boolean) -> Unit,
) {
    TvFocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.06f,
        onFocusChange = onFocused,
    ) { focused ->
        val content = if (primary || focused) FlowColors.Background else Color.White
        Row(
            Modifier
                .background(
                    when {
                        primary || focused -> Color.White
                        else -> Color.White.copy(alpha = 0.16f)
                    },
                )
                .then(if (!primary && !focused) Modifier.background(FlowBrushes.Glass) else Modifier)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon(content)
            Spacer(Modifier.width(8.dp))
            Text(text, color = content, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MuteButton(muted: Boolean, onClick: () -> Unit, onFocused: (Boolean) -> Unit) {
    TvFocusSurface(onClick = onClick, shape = CircleShape, focusedScale = 1.12f, onFocusChange = onFocused) { focused ->
        Box(
            Modifier
                .size(48.dp)
                .background(if (focused) Color.White else Color.Black.copy(alpha = 0.45f))
                .background(if (focused) Brush.linearGradient(listOf(Color.White, Color.White)) else FlowBrushes.Glass),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (muted) "Ativar som da prévia" else "Silenciar prévia",
                tint = if (focused) FlowColors.Background else Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SideArrow(left: Boolean, modifier: Modifier) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (left) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(26.dp),
        )
    }
}

/** Pílulas na base; a ativa é mais larga e mostra o progresso dos 15 s. */
@Composable
fun HeroPills(count: Int, active: Int, progress: Float, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == active) 40.dp else 8.dp, label = "pill")
            Box(
                Modifier
                    .width(width)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (i == active) 0.25f else 0.4f)),
            ) {
                if (i == active) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(FlowBrushes.KineticHorizontal),
                    )
                }
            }
        }
    }
}
