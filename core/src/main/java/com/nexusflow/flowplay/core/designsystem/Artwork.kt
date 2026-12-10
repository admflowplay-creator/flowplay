package com.nexusflow.flowplay.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * Arte de capa/poster/backdrop. Sem URL (ou enquanto carrega) mostra um gradiente
 * determinístico derivado do id, então a UI nunca fica "buraco preto".
 */
@Composable
fun ArtworkImage(
    url: String?,
    seed: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    @DrawableRes res: Int? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val brush = remember(seed) { placeholderBrush(seed) }
    Box(modifier.background(brush)) {
        when {
            res != null -> Image(
                painter = painterResource(res),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.matchParentSizeCompat(),
            )
            url != null -> AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.matchParentSizeCompat(),
            )
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxWidth().fillMaxHeight()

private val PlaceholderPalette = listOf(FlowColors.SunsetAmber, FlowColors.VividMagenta, FlowColors.FlowViolet)

/** Placeholder na paleta Liquid Kinetic: cor da marca escurecida → Obsidian. */
private fun placeholderBrush(seed: String): Brush {
    val h = seed.hashCode() and 0x7fffffff
    val c1 = lerp(PlaceholderPalette[h % 3], FlowColors.WarmSlate, 0.45f)
    val c2 = lerp(PlaceholderPalette[(h / 3) % 3], FlowColors.ObsidianBlack, 0.82f)
    return Brush.linearGradient(listOf(c1, c2))
}

// ------------------------------------------------------------------ badges

@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    text: String = "AO VIVO",
    compact: Boolean = false,
) {
    val pulse = rememberInfiniteTransition(label = "live-pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "dot",
    )
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(FlowColors.LiveRed)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 6.dp else 8.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(Color.White),
        )
        Spacer(Modifier.width(6.dp))
        FlowText(
            text,
            FlowType.Label.copy(fontSize = if (compact) 10.sp else 13.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
        )
    }
}

@Composable
fun PillBadge(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White,
    leading: ImageVector? = null,
    compact: Boolean = false,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(if (compact) 5.dp else 8.dp))
            .background(background)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 2.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Image(leading, null, colorFilter = ColorFilter.tint(contentColor), modifier = Modifier.size(if (compact) 12.dp else 16.dp))
            Spacer(Modifier.width(6.dp))
        }
        FlowText(
            text,
            FlowType.Label.copy(fontSize = if (compact) 10.sp else 12.sp, fontWeight = FontWeight.Bold),
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** Barra de progresso fina (base dos cards 16:9, EPG, timeline da pausa). */
@Composable
fun ThinProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
    track: Color = Color.White.copy(alpha = 0.25f),
    fill: Color = Color.White,
    /** Se informado, substitui [fill] (ex.: FlowBrushes.KineticHorizontal). */
    fillBrush: Brush? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .then(if (fillBrush != null) Modifier.background(fillBrush) else Modifier.background(fill)),
        )
    }
}
