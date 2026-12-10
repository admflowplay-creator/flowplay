package com.nexusflow.flowplay.tv.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowFonts

@Composable
fun FlowTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = FlowColors.PureWhite,
            onPrimary = FlowColors.ObsidianBlack,
            secondary = FlowColors.VividMagenta,
            onSecondary = FlowColors.PureWhite,
            tertiary = FlowColors.SunsetAmber,
            background = FlowColors.ObsidianBlack,
            onBackground = FlowColors.PureWhite,
            surface = FlowColors.WarmSlate,
            onSurface = FlowColors.PureWhite,
            surfaceVariant = FlowColors.SurfaceRaised,
            border = FlowColors.GlassBorder,
            error = FlowColors.LiveRed,
        ),
        typography = FlowTvTypography,
        content = content,
    )
}

/** Medidas da 10-foot UI (overscan seguro ~5% em 960x540dp). */
object TvDimens {
    val SafeH = 48.dp
    val TopBarHeight = 84.dp
}

/** Escala tipográfica do tv.material3 com Inter (UI) e Display (títulos). */
private val FlowTvTypography: Typography = Typography().let { t ->
    fun TextStyle.inter() = copy(fontFamily = FlowFonts.Inter)
    fun TextStyle.display() = copy(fontFamily = FlowFonts.Display)
    t.copy(
        displayLarge = t.displayLarge.display(),
        displayMedium = t.displayMedium.display(),
        displaySmall = t.displaySmall.display(),
        headlineLarge = t.headlineLarge.display(),
        headlineMedium = t.headlineMedium.display(),
        headlineSmall = t.headlineSmall.display(),
        titleLarge = t.titleLarge.inter(),
        titleMedium = t.titleMedium.inter(),
        titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(),
        bodyMedium = t.bodyMedium.inter(),
        bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(),
        labelMedium = t.labelMedium.inter(),
        labelSmall = t.labelSmall.inter(),
    )
}
