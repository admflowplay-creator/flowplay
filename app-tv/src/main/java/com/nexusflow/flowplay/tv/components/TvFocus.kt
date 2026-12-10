package com.nexusflow.flowplay.tv.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors

/** Teclas de "confirmar" do controle remoto (OK do D-pad, Enter de teclado/air-mouse). */
val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Clique por D-pad: dispara no KeyUp (como o leanback) e consome o KeyDown correspondente
 * para que ele não "vaze" para handlers de tela (ex.: play/pause do player).
 * Também aceita toque/mouse, já que alguns Fire TV e TVs têm air-mouse.
 */
fun Modifier.dpadClickable(onClick: () -> Unit): Modifier = this
    .onKeyEvent { event ->
        if (event.key !in ConfirmKeys) return@onKeyEvent false
        if (event.type == KeyEventType.KeyUp) onClick()
        true
    }
    .pointerInput(onClick) { detectTapGestures { onClick() } }

/**
 * Superfície focável padrão da 10-foot UI (manual "Focused State"): escala 1.06x, borda neon fina
 * Sunset → Magenta → Violet e glow
 * quando focada. Base de cards, pílulas e botões da TV.
 *
 * Ordem dos modificadores importa: onFocusChanged/onKeyEvent ANTES de focusable()
 * para observarem o nó de foco à direita.
 */
@Composable
fun TvFocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.06f,
    borderWidth: Dp = 2.dp,
    focusedBorder: Brush = FlowBrushes.FocusBorder,
    glow: Boolean = true,
    onFocusChange: (Boolean) -> Unit = {},
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val stableClick = remember { { currentOnClick() } } // chave estável para o pointerInput
    val scale by animateFloatAsState(
        targetValue = if (focused) focusedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "focus-scale",
    )
    val borderAlpha by animateFloatAsState(if (focused) 1f else 0f, label = "focus-border")
    val elevation by animateDpAsState(if (focused && glow) 20.dp else 0.dp, label = "focus-glow")

    Box(
        modifier
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, shape, clip = false, ambientColor = FlowColors.VividMagenta, spotColor = FlowColors.SunsetAmber)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .dpadClickable(stableClick)
            .focusable()
            .then(if (borderAlpha > 0.01f) Modifier.border(borderWidth, focusedBorder, shape) else Modifier)
            .clip(shape),
    ) {
        content(focused)
    }
}
