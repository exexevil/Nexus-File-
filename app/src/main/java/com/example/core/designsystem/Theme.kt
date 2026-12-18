package com.example.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.domain.AccentPalette
import com.example.domain.CardAppearance
import com.example.domain.GlobalThemeStyle

@Composable
fun AetherFilesTheme(
  themeStyle: GlobalThemeStyle = GlobalThemeStyle.DARK,
  accentPalette: AccentPalette = AccentPalette.COBALT,
  cardAppearance: CardAppearance = CardAppearance.GLASS,
  glassIntensity: Float = 0.72f,
  cornerRadiusDp: Int = 20,
  animationScale: Float = 1.0f,
  performanceMode: Boolean = false,
  content: @Composable () -> Unit,
) {
  val tokens = AetherTokenFactory.resolveGlobalTokens(
    themeStyle = themeStyle,
    accentPalette = accentPalette,
    cardAppearance = cardAppearance,
    glassIntensity = glassIntensity,
    cornerRadiusDp = cornerRadiusDp,
    animationScale = animationScale,
    performanceMode = performanceMode,
  )

  val colorScheme = darkColorScheme(
    primary = tokens.primaryAccent,
    onPrimary = tokens.background,
    primaryContainer = tokens.primaryAccent.copy(alpha = 0.22f),
    onPrimaryContainer = tokens.textPrimary,
    secondary = tokens.secondaryAccent,
    onSecondary = tokens.background,
    secondaryContainer = tokens.secondaryAccent.copy(alpha = 0.18f),
    onSecondaryContainer = tokens.textPrimary,
    tertiary = tokens.success,
    background = tokens.background,
    onBackground = tokens.textPrimary,
    surface = tokens.surface,
    onSurface = tokens.textPrimary,
    surfaceVariant = tokens.surfaceElevated,
    onSurfaceVariant = tokens.textSecondary,
    outline = tokens.borderSubtle,
    error = tokens.danger,
  )

  val shapes = Shapes(
    small = RoundedCornerShape((cornerRadiusDp / 2).coerceAtLeast(8).dp),
    medium = RoundedCornerShape(tokens.cardCornerRadius),
    large = RoundedCornerShape((cornerRadiusDp + 6).coerceAtMost(32).dp),
  )

  CompositionLocalProvider(LocalAetherTokens provides tokens) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AetherTypography,
      shapes = shapes,
      content = content,
    )
  }
}
