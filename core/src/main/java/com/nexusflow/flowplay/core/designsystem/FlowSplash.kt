package com.nexusflow.flowplay.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * SPLASH SCREEN Flow Play (TV e Mobile): fitas "Liquid Kinetic" em movimento, símbolo, "FLOW PLAY",
 * "Uma Divisão Nexus Flow", tagline e barra de progresso fina em degradê.
 *
 * [onFinished] é chamado uma única vez ao fim de [durationMs]. O app troca para a home com fade.
 */
@Composable
fun FlowSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Int = 2_600,
    compact: Boolean = false,
    tagline: String = "Sinta o fluxo do entretenimento.",
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val intro = remember { Animatable(0f) }
    val loading = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { intro.animateTo(1f, tween(1_000, easing = FastOutSlowInEasing)) }
        loading.animateTo(1f, tween(durationMs, easing = LinearEasing))
        currentOnFinished()
    }

    val waves = rememberInfiniteTransition(label = "splash-waves")
    val phase by waves.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )

    Box(modifier.fillMaxSize().background(FlowColors.ObsidianBlack), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = intro.value }) {
            drawLiquidRibbons(phase)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                alpha = intro.value
                val s = 0.88f + 0.12f * intro.value
                scaleX = s
                scaleY = s
            },
        ) {
            FlowSymbol(size = if (compact) 104.dp else 140.dp)
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            BasicText(
                "FLOW PLAY",
                style = TextStyle(
                    fontFamily = FlowFonts.Display,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (compact) 34.sp else 44.sp,
                    letterSpacing = 2.sp,
                    color = FlowColors.PureWhite,
                ),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                "Uma Divisão Nexus Flow",
                style = TextStyle(fontFamily = FlowFonts.Inter, fontSize = if (compact) 13.sp else 15.sp, color = FlowColors.MutedGray),
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                tagline,
                style = TextStyle(fontFamily = FlowFonts.Inter, fontSize = 12.sp, color = FlowColors.MutedGray.copy(alpha = 0.75f)),
            )
        }

        ThinProgressBar(
            progress = loading.value,
            height = 3.dp,
            track = Color.White.copy(alpha = 0.12f),
            fillBrush = FlowBrushes.KineticHorizontal,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (compact) 64.dp else 72.dp)
                .width(if (compact) 160.dp else 240.dp),
        )
    }
}

/** Fitas senoidais sobrepostas, do canto esquerdo ao direito, no degradê Sunset → Magenta → Violet. */
private fun DrawScope.drawLiquidRibbons(phase: Float) {
    val w = size.width
    val h = size.height
    val brush = Brush.horizontalGradient(
        listOf(FlowColors.SunsetAmber, FlowColors.VividMagenta, FlowColors.FlowViolet, FlowColors.VividMagenta),
    )
    // (offset vertical, amplitude, frequência, defasagem, espessura, opacidade)
    val ribbons = listOf(
        floatArrayOf(0.50f, 0.10f, 1.2f, 0.0f, 2.5f, 0.55f),
        floatArrayOf(0.52f, 0.13f, 1.0f, 0.9f, 1.5f, 0.35f),
        floatArrayOf(0.48f, 0.08f, 1.5f, 2.1f, 1.2f, 0.30f),
        floatArrayOf(0.55f, 0.16f, 0.8f, 3.0f, 6.0f, 0.12f),
        floatArrayOf(0.46f, 0.12f, 1.1f, 4.2f, 10.0f, 0.07f),
    )
    for (r in ribbons) {
        val path = Path()
        val steps = 96
        for (i in 0..steps) {
            val x = w * i / steps
            val t = i.toFloat() / steps
            // Amplitude maior nas laterais e calma no centro, para não brigar com o logo.
            val envelope = 0.35f + 0.65f * (2 * (t - 0.5f)).let { it * it }
            val y = h * r[0] + h * r[1] * envelope * sin(2 * PI.toFloat() * r[2] * t + phase + r[3])
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, brush, alpha = r[5], style = Stroke(width = r[4].dp.toPx(), cap = StrokeCap.Round))
    }
}
