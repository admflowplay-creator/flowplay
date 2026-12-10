package com.nexusflow.flowplay.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nexusflow.flowplay.core.designsystem.FlowBrushes
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.imageVector
import com.nexusflow.flowplay.core.model.ChannelGroup

/** Botão redondo de ícone (play/pause, volume, legendas, tela cheia, busca, perfil). */
@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    active: Boolean = false,
) {
    TvFocusSurface(onClick = onClick, modifier = modifier.size(size), shape = CircleShape, focusedScale = 1.12f) { focused ->
        Box(
            Modifier
                .size(size)
                .background(
                    when {
                        focused -> Color.White
                        active -> FlowColors.Magenta.copy(alpha = 0.25f)
                        else -> Color.White.copy(alpha = 0.10f)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (focused) FlowColors.Background else Color.White,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

/** Botão retangular translúcido com texto ("Assistir do início", "Assistir agora • ao vivo"). */
@Composable
fun TvChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    highlighted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    TvFocusSurface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(10.dp), focusedScale = 1.05f) { focused ->
        Row(
            Modifier
                .background(
                    when {
                        focused -> Color.White
                        highlighted -> Color.White.copy(alpha = 0.22f)
                        else -> Color.Black.copy(alpha = 0.45f)
                    },
                )
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val content = if (focused) FlowColors.Background else Color.White
            if (leading != null) {
                Icon(leading, null, tint = content, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = content, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            trailing?.invoke()
        }
    }
}

/**
 * Pill Button (Agrupamento), manual de marca: [ 🎟 HBO (8) ]
 * - Selecionada: vidro escuro + BORDA degradê Liquid Kinetic + ponto indicador.
 * - Focada (D-pad): preenchimento degradê, texto branco, escala 1.05x.
 */
@Composable
fun GroupPill(
    group: ChannelGroup,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        focusedScale = 1.05f,
        focusedBorder = SolidColor(Color.White.copy(alpha = 0.85f)),
    ) { focused ->
        Row(
            Modifier
                .then(
                    when {
                        focused -> Modifier.background(FlowBrushes.KineticHorizontal)
                        selected -> Modifier
                            .background(FlowColors.GlassFill)
                            .border(2.dp, FlowBrushes.KineticHorizontal, CircleShape)
                        else -> Modifier
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, FlowColors.GlassBorder, CircleShape)
                    },
                )
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val iconTint = when {
                focused -> Color.White
                selected -> FlowColors.SunsetAmber
                else -> FlowColors.MutedGray
            }
            Icon(group.icon.imageVector, null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                group.name,
                color = if (focused || selected) Color.White else FlowColors.TextSecondary,
                fontSize = 16.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            )
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (focused) Color.White else FlowColors.VividMagenta),
                )
            }
        }
    }
}
