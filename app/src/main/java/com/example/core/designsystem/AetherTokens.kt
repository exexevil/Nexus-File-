package com.example.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AccentPalette
import com.example.domain.AudioPlayerTheme
import com.example.domain.CardAppearance
import com.example.domain.GlobalThemeStyle

@Immutable
data class AetherDesignTokens(
  val background: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val surfaceGlass: Color,
  val primaryAccent: Color,
  val secondaryAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textDisabled: Color,
  val borderSubtle: Color,
  val success: Color,
  val warning: Color,
  val danger: Color,
  val cardCornerRadius: Dp,
  val pillCornerRadius: Dp,
  val spacingXs: Dp,
  val spacingSm: Dp,
  val spacingMd: Dp,
  val spacingLg: Dp,
  val spacingXl: Dp,
  val cardElevation: Dp,
  val iconSm: Dp,
  val iconMd: Dp,
  val iconLg: Dp,
  val animationDurationMs: Int,
  val glassAlpha: Float,
  val blurIntensityDp: Dp,
  val cardAppearance: CardAppearance,
  val performanceMode: Boolean,
)

@Immutable
data class AudioPlayerThemeTokens(
  val backgroundTop: Color,
  val backgroundBottom: Color,
  val surface: Color,
  val accent: Color,
  val secondaryAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val progressTrack: Color,
  val progressActive: Color,
  val buttonSurface: Color,
  val visualizerColor: Color,
  val artworkCornerRadius: Dp,
  val borderColor: Color,
)

object AetherTokenFactory {
  fun resolveGlobalTokens(
    themeStyle: GlobalThemeStyle,
    accentPalette: AccentPalette,
    cardAppearance: CardAppearance,
    glassIntensity: Float,
    cornerRadiusDp: Int,
    animationScale: Float,
    performanceMode: Boolean,
  ): AetherDesignTokens {
    val (bg, surf, elev) = when (themeStyle) {
      GlobalThemeStyle.DARK -> Triple(Color(0xFF0D111A), Color(0xFF141A26), Color(0xFF1C2434))
      GlobalThemeStyle.AMOLED -> Triple(Color(0xFF000000), Color(0xFF090C12), Color(0xFF121722))
      GlobalThemeStyle.GRAPHITE -> Triple(Color(0xFF15181E), Color(0xFF1E222B), Color(0xFF272C37))
    }

    val (primary, secondary) = when (accentPalette) {
      AccentPalette.COBALT -> Color(0xFF5B8CFF) to Color(0xFF47D1FF)
      AccentPalette.CYAN -> Color(0xFF2CE6FF) to Color(0xFF5A9CFF)
      AccentPalette.EMERALD -> Color(0xFF34D399) to Color(0xFF38BDF8)
      AccentPalette.AMBER -> Color(0xFFFBBF24) to Color(0xFFFB7185)
      AccentPalette.VIOLET -> Color(0xFFA78BFA) to Color(0xFF38BDF8)
    }

    val effectiveGlass = if (performanceMode) 0.92f else glassIntensity.coerceIn(0.25f, 0.95f)
    val effectiveAnimMs = if (performanceMode) 80 else (260 * animationScale.coerceIn(0.25f, 1.5f)).toInt()
    val effectiveBlur = if (performanceMode) 0.dp else (16.dp * (1f - effectiveGlass * 0.4f))

    return AetherDesignTokens(
      background = bg,
      surface = surf,
      surfaceElevated = elev,
      surfaceGlass = elev.copy(alpha = if (cardAppearance == CardAppearance.SOLID) 1f else effectiveGlass),
      primaryAccent = primary,
      secondaryAccent = secondary,
      textPrimary = Color(0xFFF3F6FC),
      textSecondary = Color(0xFF9AA6BC),
      textDisabled = Color(0xFF5A657A),
      borderSubtle = if (cardAppearance == CardAppearance.OUTLINED) primary.copy(alpha = 0.28f) else Color(0x22FFFFFF),
      success = Color(0xFF34D399),
      warning = Color(0xFFFBBF24),
      danger = Color(0xFFF87171),
      cardCornerRadius = cornerRadiusDp.coerceIn(10, 28).dp,
      pillCornerRadius = 999.dp,
      spacingXs = 4.dp,
      spacingSm = 8.dp,
      spacingMd = 16.dp,
      spacingLg = 24.dp,
      spacingXl = 32.dp,
      cardElevation = if (performanceMode || cardAppearance != CardAppearance.SOLID) 0.dp else 4.dp,
      iconSm = 18.dp,
      iconMd = 24.dp,
      iconLg = 32.dp,
      animationDurationMs = effectiveAnimMs,
      glassAlpha = effectiveGlass,
      blurIntensityDp = effectiveBlur,
      cardAppearance = cardAppearance,
      performanceMode = performanceMode,
    )
  }

  fun resolveAudioPlayerTheme(theme: AudioPlayerTheme): AudioPlayerThemeTokens {
    return when (theme) {
      AudioPlayerTheme.DARK_GLASS -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF10192D),
        backgroundBottom = Color(0xFF0A0D14),
        surface = Color(0xAA192338),
        accent = Color(0xFF5B8CFF),
        secondaryAccent = Color(0xFF47D1FF),
        textPrimary = Color(0xFFF5F8FF),
        textSecondary = Color(0xFF9EB0D1),
        progressTrack = Color(0x33FFFFFF),
        progressActive = Color(0xFF5B8CFF),
        buttonSurface = Color(0x335B8CFF),
        visualizerColor = Color(0xFF47D1FF),
        artworkCornerRadius = 28.dp,
        borderColor = Color(0x26FFFFFF),
      )
      AudioPlayerTheme.AMOLED -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF000000),
        backgroundBottom = Color(0xFF000000),
        surface = Color(0xFF0B0D12),
        accent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF818CF8),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF8E9BB0),
        progressTrack = Color(0x29FFFFFF),
        progressActive = Color(0xFF38BDF8),
        buttonSurface = Color(0xFF151923),
        visualizerColor = Color(0xFF38BDF8),
        artworkCornerRadius = 22.dp,
        borderColor = Color(0x1FFFFFFF),
      )
      AudioPlayerTheme.MINIMAL -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF14161B),
        backgroundBottom = Color(0xFF14161B),
        surface = Color(0xFF1E222A),
        accent = Color(0xFFE5E7EB),
        secondaryAccent = Color(0xFF9CA3AF),
        textPrimary = Color(0xFFF9FAFB),
        textSecondary = Color(0xFF9CA3AF),
        progressTrack = Color(0x26FFFFFF),
        progressActive = Color(0xFFF9FAFB),
        buttonSurface = Color(0xFF282D37),
        visualizerColor = Color(0xFFD1D5DB),
        artworkCornerRadius = 16.dp,
        borderColor = Color(0x18FFFFFF),
      )
      AudioPlayerTheme.ARTWORK_FOCUS -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF1F172A),
        backgroundBottom = Color(0xFF0B0B11),
        surface = Color(0x881B1829),
        accent = Color(0xFFF472B6),
        secondaryAccent = Color(0xFFA78BFA),
        textPrimary = Color(0xFFFFF7FB),
        textSecondary = Color(0xFFCBBAD8),
        progressTrack = Color(0x33FFFFFF),
        progressActive = Color(0xFFF472B6),
        buttonSurface = Color(0x40F472B6),
        visualizerColor = Color(0xFFA78BFA),
        artworkCornerRadius = 32.dp,
        borderColor = Color(0x30FFFFFF),
      )
      AudioPlayerTheme.NEON_GLASS -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF091B26),
        backgroundBottom = Color(0xFF0D081C),
        surface = Color(0x99112536),
        accent = Color(0xFF00F5D4),
        secondaryAccent = Color(0xFF7B61FF),
        textPrimary = Color(0xFFECFEFF),
        textSecondary = Color(0xFF8CD9E6),
        progressTrack = Color(0x2E00F5D4),
        progressActive = Color(0xFF00F5D4),
        buttonSurface = Color(0x3300F5D4),
        visualizerColor = Color(0xFF00F5D4),
        artworkCornerRadius = 26.dp,
        borderColor = Color(0x4400F5D4),
      )
      AudioPlayerTheme.WAVE -> AudioPlayerThemeTokens(
        backgroundTop = Color(0xFF0C2029),
        backgroundBottom = Color(0xFF0A121C),
        surface = Color(0xAA132A38),
        accent = Color(0xFF34D399),
        secondaryAccent = Color(0xFF22D3EE),
        textPrimary = Color(0xFFF0FDFA),
        textSecondary = Color(0xFF93C5C5),
        progressTrack = Color(0x3334D399),
        progressActive = Color(0xFF34D399),
        buttonSurface = Color(0x3334D399),
        visualizerColor = Color(0xFF22D3EE),
        artworkCornerRadius = 24.dp,
        borderColor = Color(0x3322D3EE),
      )
    }
  }
}

val LocalAetherTokens = staticCompositionLocalOf {
  AetherTokenFactory.resolveGlobalTokens(
    themeStyle = GlobalThemeStyle.DARK,
    accentPalette = AccentPalette.COBALT,
    cardAppearance = CardAppearance.GLASS,
    glassIntensity = 0.72f,
    cornerRadiusDp = 20,
    animationScale = 1.0f,
    performanceMode = false,
  )
}
