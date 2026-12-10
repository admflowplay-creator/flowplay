package com.nexusflow.flowplay.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusflow.flowplay.core.R
import kotlinx.coroutines.delay

/**
 * Identidade visual oficial FLOW PLAY • Opção 03 "Liquid Kinetic".
 *
 * Paleta-base (fixa pela marca) + derivados de UI (vidro, texto, estados).
 */
object FlowColors {
    // ---- Paleta oficial ----
    val ObsidianBlack = Color(0xFF09090F)
    val SunsetAmber = Color(0xFFFF5500)
    val VividMagenta = Color(0xFFFF007A)
    val FlowViolet = Color(0xFF6800FF)
    val WarmSlate = Color(0xFF181620)
    val PureWhite = Color(0xFFFFFFFF)

    // ---- Papéis semânticos ----
    val Background = ObsidianBlack
    val Surface = WarmSlate
    val SurfaceRaised = Color(0xFF221F2C)
    val Magenta = VividMagenta // acento principal (foco, progresso, seleção)
    val Amber = SunsetAmber
    val Violet = FlowViolet

    // Vidro fosco (cápsula da chavinha, overlays do player, botões translúcidos)
    val GlassTop = Color(0x26FFFFFF)
    val GlassBottom = Color(0x0AFFFFFF)
    val GlassFill = Color(0xB3181620) // Warm Slate 70%
    val GlassBorder = Color(0x33FFFFFF)
    /** Borda de item selecionado (pílulas, abas). */
    val SelectedBorder = Color(0x99FF007A)
    /** Fundo do ícone do app (manual de marca). */
    val IconBackground = Color(0xFF0B0C12)

    val LiveRed = Color(0xFFFF2D3D)
    val FreeSignal = FlowViolet

    /** ColorMutedGray: texto secundário oficial. */
    val MutedGray = Color(0xFF8E8B9A)

    val TextPrimary = PureWhite
    /** Texto sobre imagem/vídeo (sinopse do hero, overlays): branco 80% lê melhor que cinza sólido. */
    val TextSecondary = Color(0xCCFFFFFF)
    val TextTertiary = MutedGray
    val Scrim = Color(0x99000000)
}

/** Degradês "Liquid Kinetic". */
object FlowBrushes {
    /** Sunset Amber → Vivid Magenta → Flow Violet (wordmark, seleção, barras de progresso). */
    val Kinetic: Brush = Brush.linearGradient(listOf(FlowColors.SunsetAmber, FlowColors.VividMagenta, FlowColors.FlowViolet))

    val KineticHorizontal: Brush =
        Brush.horizontalGradient(listOf(FlowColors.SunsetAmber, FlowColors.VividMagenta, FlowColors.FlowViolet))

    /** Glow do ícone ativo no Modo Claquete. */
    val SunsetMagenta: Brush = Brush.linearGradient(listOf(FlowColors.SunsetAmber, FlowColors.VividMagenta))

    /** Glow do ícone ativo no Modo TV. */
    val MagentaViolet: Brush = Brush.linearGradient(listOf(FlowColors.VividMagenta, FlowColors.FlowViolet))

    val Glass: Brush = Brush.verticalGradient(listOf(FlowColors.GlassTop, FlowColors.GlassBottom))

    /** GradientGlassBorder: borda de vidro com brilho sutil (cards, cápsula). */
    val GlassBorder: Brush = Brush.linearGradient(
        listOf(Color(0x59FFFFFF), Color(0x14FFFFFF), Color(0x40FF007A)),
    )

    /** Borda neon de foco (D-pad): Sunset → Magenta → Violet. */
    val FocusBorder: Brush = KineticHorizontal
}

/**
 * Tipografia oficial: Inter (UI & texto), fonte variável em res/font/inter.ttf (OFL).
 * Títulos ("Liquid Display") usam Inter ExtraBold/Black até a fonte display oficial ser entregue.
 * Em Android 7.x (sem eixos variáveis) todos os pesos caem para o Regular.
 */
object FlowFonts {
    @OptIn(ExperimentalTextApi::class)
    private fun inter(weight: FontWeight) = Font(
        resId = R.font.inter,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )

    val Inter: FontFamily = FontFamily(
        inter(FontWeight.Normal),
        inter(FontWeight.Medium),
        inter(FontWeight.SemiBold),
        inter(FontWeight.Bold),
        inter(FontWeight.ExtraBold),
        inter(FontWeight.Black),
    )

    /** Display "Liquid": geométrica, pesada e levemente aberta. */
    val Display: FontFamily = Inter
}

/** Escala tipográfica base (TV). O mobile reduz via `copy(fontSize = ...)`. */
object FlowType {
    val Display = TextStyle(fontFamily = FlowFonts.Display, color = FlowColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
    val Headline = TextStyle(fontFamily = FlowFonts.Display, color = FlowColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    val Title = TextStyle(fontFamily = FlowFonts.Inter, color = FlowColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontFamily = FlowFonts.Inter, color = FlowColors.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp)
    val Label = TextStyle(fontFamily = FlowFonts.Inter, color = FlowColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp)
    val Caption = TextStyle(fontFamily = FlowFonts.Inter, color = FlowColors.TextTertiary, fontSize = 12.sp, lineHeight = 16.sp)
}

/**
 * Texto neutro (só foundation) usado pelos componentes compartilhados, para o :core não
 * depender nem de androidx.tv.material3 nem de compose.material3.
 */
@Composable
fun FlowText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    textDecoration: TextDecoration? = null,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.merge(TextStyle(color = color, textDecoration = textDecoration)),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Símbolo "F + play" em degradê Liquid Kinetic (res/drawable/ic_flow_symbol). */
@Composable
fun FlowSymbol(modifier: Modifier = Modifier, size: Dp = 40.dp, contentDescription: String? = null) {
    Image(
        painter = painterResource(R.drawable.ic_flow_symbol),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
    )
}

/**
 * Logo principal: símbolo + "FLOW PLAY" (branco, display) + "NEXUS FLOW DIVISION" (Muted Gray, espaçado).
 * A altura total acompanha [fontSize] (no manual: 50dp na TV com fontSize ~26sp).
 */
@Composable
fun FlowWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    showDivision: Boolean = false,
    showSymbol: Boolean = true,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showSymbol) {
            // O vetor tem respiro interno; ampliar um pouco alinha o "F" à altura das letras.
            FlowSymbol(size = (fontSize.value * if (showDivision) 2.1f else 1.7f).dp)
            Spacer(Modifier.width((fontSize.value * 0.15f).dp))
        }
        Column(horizontalAlignment = Alignment.Start) {
            BasicText(
                text = "FLOW PLAY",
                maxLines = 1,
                style = TextStyle(
                    fontFamily = FlowFonts.Display,
                    color = FlowColors.PureWhite,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (fontSize.value * 0.02f).sp,
                ),
            )
            if (showDivision) {
                BasicText(
                    text = "NEXUS FLOW DIVISION",
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = FlowFonts.Inter,
                        color = FlowColors.MutedGray,
                        fontSize = (fontSize.value * 0.36f).sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (fontSize.value * 0.12f).sp,
                    ),
                )
            }
        }
    }
}

/** Watermark / Corner Brand para o overlay do player (canto superior direito). */
@Composable
fun FlowWatermark(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(FlowColors.IconBackground.copy(alpha = 0.55f))
            .border(1.dp, FlowColors.GlassBorder, RoundedCornerShape(size * 0.24f))
            .alpha(0.85f),
        contentAlignment = Alignment.Center,
    ) { FlowSymbol(size = size * 0.9f) }
}

/** Relógio que atualiza periodicamente (barra de progresso do EPG). */
@Composable
fun rememberNowMillis(refreshMs: Long = 30_000L): Long {
    val now by produceState(System.currentTimeMillis(), refreshMs) {
        while (true) {
            delay(refreshMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

/** Mantém o último valor não nulo (para animar a saída de overlays cujo estado já virou null). */
@Composable
fun <T : Any> rememberLatestNonNull(value: T?): T? {
    val holder = remember { arrayOfNulls<Any>(1) }
    if (value != null) holder[0] = value
    @Suppress("UNCHECKED_CAST")
    return holder[0] as T?
}
