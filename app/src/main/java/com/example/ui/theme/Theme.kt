package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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
  error = Color(0xFFF3A7C5),
  onError = RoseDeepInk,
  errorContainer = RoseDeepInk,
  onErrorContainer = RosePastelContainer,
  background = DarkWarmBg,
  onBackground = CreamCanvas,
  surface = DarkWarmSurface,
  onSurface = CreamCanvas,
  surfaceVariant = Color(0xFF382F2C),
  onSurfaceVariant = Color(0xFFD6C7C0),
  outline = Color(0xFF544742),
)

val SafePetShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SafePetTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  // Always honor SafePet's cohesive warm light pastel palette across all screens
  val colorScheme = if (darkTheme) SafePetDarkColorScheme else SafePetLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SafePetTypography,
    shapes = SafePetShapes,
    content = content,
  )
}
