package com.nexusflow.flowplay.mobile.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusflow.flowplay.core.designsystem.ArtworkImage
import com.nexusflow.flowplay.core.designsystem.LiveBadge
import com.nexusflow.flowplay.core.designsystem.rememberNowMillis
import com.nexusflow.flowplay.core.util.formatClock
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowWordmark
import com.nexusflow.flowplay.core.designsystem.ThinProgressBar
import com.nexusflow.flowplay.core.model.VideoItem
import com.nexusflow.flowplay.core.util.continueWatchingLine

/** Abas do Dock: [ 🍿 Início • 🎬 Filmes • 📺 Séries • 📡 Canais • 🔖 Minha Lista ] */
enum class MobileTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("inicio", "Início", Icons.Rounded.Fastfood),
    MOVIES("filmes", "Filmes", Icons.Rounded.Movie),
    SERIES("series", "Séries", Icons.Rounded.Tv),
    CHANNELS("canais", "Canais", Icons.Rounded.Sensors),
    MY_LIST("minha-lista", "Minha Lista", Icons.Rounded.Bookmark),
}

/** Topo: FLOW PLAY / NEXUS FLOW DIVISION ........ 🔍 👤 22:15 */
@Composable
fun MobileTopBar(
    avatarInitial: String,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowWordmark(fontSize = 17.sp, showDivision = true)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Buscar") }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(FlowBrushes.Kinetic)
                .clickable(onClickLabel = "Abrir perfil", onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) { Text(avatarInitial, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
        Spacer(Modifier.width(10.dp))
        Text(formatClock(rememberNowMillis(15_000L)), style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/**
 * Dock flutuante de vidro (versão celular, na base): cápsula Warm Slate 65% com borda fina;
 * a aba ativa ganha a pílula Sunset → Magenta com ícone e texto brancos.
 */
@Composable
fun MobileDockBar(selected: MobileTab?, onSelect: (MobileTab) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(18.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xA6181620))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .padding(5.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MobileTab.entries.forEach { tab ->
            val on = tab == selected
            Column(
                Modifier
                    .weight(if (on) 1.5f else 1f)
                    .clip(CircleShape)
                    .then(if (on) Modifier.background(FlowBrushes.SunsetMagenta) else Modifier)
                    .selectable(selected = on, role = Role.Tab) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(tab)
                    }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, null, tint = if (on) Color.White else FlowColors.TextSecondary, modifier = Modifier.size(20.dp))
                Text(
                    tab.label,
                    fontSize = 10.sp,
                    maxLines = 1,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) Color.White else FlowColors.TextSecondary,
                )
            }
        }
    }
}

/** Card de canal ao vivo: miniatura 16:9 com nº do canal e [ ● AO VIVO ], programa atual e progresso. */
@Composable
fun LiveChannelTile(channel: VideoItem, isWatching: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val now = rememberNowMillis()
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .then(if (isWatching) Modifier.border(2.dp, FlowBrushes.KineticHorizontal, RoundedCornerShape(10.dp)) else Modifier)
                .clickable(onClick = onClick),
        ) {
            ArtworkImage(channel.posterUrl, channel.id, Modifier.fillMaxSize(), contentDescription = channel.title)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
            )
            channel.channelNumber?.let { n ->
                Text(
                    "%03d".format(n),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            LiveBadge(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                text = if (isWatching) "VENDO" else "AO VIVO",
                compact = true,
            )
            Text(
                channel.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            channel.currentProgram?.title ?: channel.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        ThinProgressBar(channel.currentProgram?.progressAt(now) ?: 0f, fillBrush = FlowBrushes.KineticHorizontal)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun <T> HorizontalShelf(
    items: List<T>,
    key: (T) -> Any,
    itemContent: @Composable (T) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = key) { itemContent(it) }
    }
}

/** Card 16:9 com barra de progresso fina ("Continuar Assistindo"). */
@Composable
fun ContinueCard(item: VideoItem, onClick: () -> Unit, width: Dp = 168.dp) {
    Column(Modifier.width(width)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
        ) {
            ArtworkImage(item.backdropUrl, item.id, Modifier.fillMaxSize())
            ThinProgressBar(
                item.progressFraction,
                fillBrush = FlowBrushes.KineticHorizontal,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.hasProgress) {
            Text(
                item.continueWatchingLine(),
                style = MaterialTheme.typography.bodySmall,
                color = FlowColors.TextTertiary,
                maxLines = 1,
            )
        }
    }
}

/** Poster 2:3 (Minha Lista). */
@Composable
fun PosterTile(item: VideoItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        ArtworkImage(item.posterUrl, item.id, Modifier.fillMaxSize(), contentDescription = item.title)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))),
        )
        Text(
            item.title,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 2,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
        )
    }
}
