package com.nexusflow.flowplay.mobile.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import com.nexusflow.flowplay.core.designsystem.FlowColors
import com.nexusflow.flowplay.core.designsystem.FlowFonts

@Composable
fun FlowMobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = FlowColors.VividMagenta,
            onPrimary = FlowColors.PureWhite,
            primaryContainer = FlowColors.FlowViolet,
            onPrimaryContainer = FlowColors.PureWhite,
            secondary = FlowColors.SunsetAmber,
            onSecondary = FlowColors.PureWhite,
            secondaryContainer = FlowColors.SurfaceRaised,
            onSecondaryContainer = FlowColors.PureWhite,
            tertiary = FlowColors.FlowViolet,
            background = FlowColors.ObsidianBlack,
            onBackground = FlowColors.PureWhite,
            surface = FlowColors.ObsidianBlack,
            onSurface = FlowColors.PureWhite,
            surfaceVariant = FlowColors.WarmSlate,
            onSurfaceVariant = FlowColors.TextSecondary,
            surfaceContainer = FlowColors.WarmSlate,
            outline = FlowColors.GlassBorder,
            error = FlowColors.LiveRed,
        ),
        typography = FlowMobileTypography,
        content = content,
    )
}

/** Material 3 com Inter (UI & texto) e Display (títulos), conforme o manual de marca. */
private val FlowMobileTypography: Typography = Typography().let { t ->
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
