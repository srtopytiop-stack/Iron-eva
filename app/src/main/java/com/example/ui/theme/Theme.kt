package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val ForgeDarkColorScheme = darkColorScheme(
    primary = ForgeEmber,
    onPrimary = ForgeTextPrimary,
    secondary = ForgeCyan,
    onSecondary = ForgeObsidian,
    tertiary = ForgeGold,
    onTertiary = ForgeObsidian,
    background = ForgeObsidian,
    onBackground = ForgeTextPrimary,
    surface = ForgeSurface,
    onSurface = ForgeTextPrimary,
    surfaceVariant = ForgeSteel,
    onSurfaceVariant = ForgeTextMuted,
    error = ForgeCrimson,
    onError = ForgeTextPrimary,
    outline = ForgeSteelBorder
)

@Composable
fun IronFistForgeTheme(
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val direction = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = ForgeDarkColorScheme,
            typography = buildTypography(isArabic),
            content = content
        )
    }
}
