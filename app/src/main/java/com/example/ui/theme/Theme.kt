package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalIsDarkTheme = compositionLocalOf { false }

private val SafePetLightColorScheme = lightColorScheme(
  primary = CoralPrimary,
  onPrimary = Color.White,
  primaryContainer = CoralPastelContainer,
  onPrimaryContainer = CoralDeepInk,
  secondary = MintSecondary,
  onSecondary = Color.White,
  secondaryContainer = MintPastelContainer,
  onSecondaryContainer = MintDeepInk,
  tertiary = HoneyTertiary,
  onTertiary = Color.White,
  tertiaryContainer = HoneyPastelContainer,
  onTertiaryContainer = HoneyDeepInk,
  error = RoseAbuse,
  onError = Color.White,
  errorContainer = RosePastelContainer,
  onErrorContainer = RoseDeepInk,
  background = CreamCanvas,
  onBackground = EspressoInk,
  surface = Color.White,
  onSurface = EspressoInk,
  surfaceVariant = WarmBlushSurface,
  onSurfaceVariant = WarmTaupe,
  surfaceContainerLowest = Color.White,
  surfaceContainerLow = CreamCanvas,
  surfaceContainer = WarmBlushSurface,
  surfaceContainerHigh = SoftOatContainer,
  outline = SoftClayOutline,
  outlineVariant = SoftClayOutline,
)

private val SafePetDarkColorScheme = darkColorScheme(
  primary = DarkCoralPrimary,
  onPrimary = CoralDeepInk,
  primaryContainer = CoralDeepInk,
  onPrimaryContainer = CoralPastelContainer,
  secondary = DarkMintSecondary,
  onSecondary = MintDeepInk,
  secondaryContainer = MintDeepInk,
  onSecondaryContainer = MintPastelContainer,
  tertiary = DarkHoneyTertiary,
  onTertiary = HoneyDeepInk,
  tertiaryContainer = HoneyDeepInk,
  onTertiaryContainer = HoneyPastelContainer,
  error = DarkRoseAbuse,
  onError = RoseDeepInk,
  errorContainer = RoseDeepInk,
  onErrorContainer = RosePastelContainer,
  background = DarkWarmBg,
  onBackground = CreamCanvas,
  surface = DarkWarmSurface,
  onSurface = CreamCanvas,
  surfaceVariant = DarkWarmSurfaceVariant,
  onSurfaceVariant = DarkWarmOnSurfaceVariant,
  surfaceContainerLowest = DarkWarmSurfaceLowest,
  surfaceContainerLow = DarkWarmSurfaceLow,
  surfaceContainer = DarkWarmSurfaceContainer,
  surfaceContainerHigh = DarkWarmSurfaceHigh,
  outline = DarkWarmOutline,
  outlineVariant = DarkWarmOutlineVariant,
)

val SafePetShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SafePetTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) SafePetDarkColorScheme else SafePetLightColorScheme

  CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = SafePetTypography,
      shapes = SafePetShapes,
      content = content,
    )
  }
}

