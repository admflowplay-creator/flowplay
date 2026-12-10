package com.nexusflow.flowplay.tv.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowWordmark
import com.nexusflow.flowplay.core.designsystem.rememberNowMillis
import com.nexusflow.flowplay.core.model.ChannelGroup
import com.nexusflow.flowplay.core.util.formatClock

/** Abas do Dock central: [ 🍿 Início • 🎬 Filmes • 📺 Séries • 📡 Canais • 🔖 Minha Lista ] */
enum class DockTab(val label: String, val icon: ImageVector) {
    HOME("Início", Icons.Rounded.Fastfood),
    MOVIES("Filmes", Icons.Rounded.Movie),
    SERIES("Séries", Icons.Rounded.Tv),
    CHANNELS("Canais", Icons.Rounded.Sensors),
    MY_LIST("Minha Lista", Icons.Rounded.Bookmark),
}

/** Fundo do Dock: Warm Slate a 65% (vidro fosco; a TV não tem blur real, o tom faz o papel). */
private val DockFill = Color(0xA6181620)
private val DockBorder = Color(0x29FFFFFF)

/**
 * Barra superior unificada (estilo Apple TV OS):
 * FLOW PLAY / NEXUS FLOW DIVISION ....... [ Dock de vidro ] ....... 🔍 👤 22:15
 *
 * D-pad: ◀ ▶ trocam de aba (o item focado vira a aba ativa), ▼ sai do Dock para o conteúdo
 * ([onDockExitDown]); quem volta ao Dock com ▲ é o conteúdo (ver TvHomeScreen).
 */
@Composable
fun TvTopBar(
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    dockRequesters: Map<DockTab, FocusRequester>,
    onDockExitDown: () -> Unit,
    avatarInitial: String,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        FlowWordmark(fontSize = 20.sp, showDivision = true, modifier = Modifier.align(Alignment.CenterStart))
        FlowDock(
            selected = selected,
            onSelect = onSelect,
            requesters = dockRequesters,
            onExitDown = onDockExitDown,
            modifier = Modifier.align(Alignment.Center),
        )
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvIconButton(Icons.Rounded.Search, "Buscar", onSearch, size = 40.dp)
            AvatarButton(avatarInitial, onProfile)
            val now = rememberNowMillis(15_000L)
            Text(
                formatClock(now),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun FlowDock(
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    requesters: Map<DockTab, FocusRequester>,
    onExitDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(DockFill)
            .border(1.dp, DockBorder, CircleShape)
            .padding(5.dp)
            .focusProperties {
                // ▼ sai para o conteúdo; ◀ ▶ nas pontas não "vazam" para logo/busca.
                onExit = {
                    when (requestedFocusDirection) {
                        FocusDirection.Down -> onExitDown()
                        FocusDirection.Left, FocusDirection.Right -> cancelFocusChange()
                        else -> Unit
                    }
                }
                // Ao entrar no Dock pelo D-pad (▲ do conteúdo), o foco cai na aba ativa.
                // (requestFocus direto em um item chega com direção Enter e não é redirecionado.)
                onEnter = {
                    if (requestedFocusDirection != FocusDirection.Enter) requesters[selected]?.requestFocus()
                }
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockTab.entries.forEach { tab ->
            DockItem(
                tab = tab,
                selected = tab == selected,
                onSelect = { onSelect(tab) },
                modifier = requesters[tab]?.let { Modifier.focusRequester(it) } ?: Modifier,
            )
        }
    }
}

/** Item do Dock: ativo = pílula Sunset → Magenta com texto branco; focado = anel branco + leve escala. */
@Composable
private fun DockItem(tab: DockTab, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "dock-scale")
    val textColor by animateColorAsState(
        when {
            selected || focused -> Color.White
            else -> FlowColors.TextSecondary
        },
        label = "dock-text",
    )
    Row(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
                // Estilo Apple TV: focar a aba já a seleciona.
                if (it.isFocused && !selected) onSelect()
            }
            .dpadClickable(onSelect)
            .focusable()
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clip(CircleShape)
            .then(
                when {
                    selected -> Modifier.background(FlowBrushes.SunsetMagenta)
                    focused -> Modifier.background(Color.White.copy(alpha = 0.14f))
                    else -> Modifier
                },
            )
            .then(if (focused) Modifier.border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape) else Modifier)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, null, tint = if (selected) Color.White else textColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            tab.label,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun AvatarButton(initial: String, onClick: () -> Unit) {
    TvFocusSurface(onClick = onClick, modifier = Modifier.size(40.dp), shape = CircleShape, focusedScale = 1.12f) { _ ->
        Box(
            Modifier
                .size(40.dp)
                .background(FlowBrushes.Kinetic),
            contentAlignment = Alignment.Center,
        ) { Text(initial, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/**
 * [ ★ Favoritos ] [ 📺 Canais Abertos ] [ ⚽ Esportes ] [ 🎬 Filmes ] [ 🎟 Séries & Variedades ] ...
 * O LazyRow mantém o foco dentro da linha ao navegar ◀ ▶ e ao voltar de outra linha.
 */
@Composable
fun GroupPillsRow(
    groups: List<ChannelGroup>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(groups, key = { it.id }) { group ->
            GroupPill(group, selected = group.id == selectedId, onClick = { onSelect(group.id) })
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = FlowColors.TextSecondary,
        letterSpacing = 1.2.sp,
        modifier = modifier,
    )
}
