package com.googlebook.launcher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils

private val GooglebookDarkColorScheme = darkColorScheme(
    primary = GbPrimary,
    onPrimary = GbOnPrimary,
    primaryContainer = GbPrimaryContainer,
    onPrimaryContainer = GbOnPrimaryContainer,
    secondary = GbSecondary,
    onSecondary = GbOnSecondary,
    secondaryContainer = GbSecondaryContainer,
    onSecondaryContainer = GbOnSecondaryContainer,
    tertiary = GbTertiary,
    onTertiary = GbOnTertiary,
    tertiaryContainer = GbTertiaryContainer,
    onTertiaryContainer = GbOnTertiaryContainer,
    background = GbBackground,
    onBackground = GbOnSurface,
    surface = GbSurface,
    onSurface = GbOnSurface,
    surfaceVariant = GbSurfaceContainerHigh,
    onSurfaceVariant = GbOnSurfaceVariant,
    surfaceContainerLowest = GbSurfaceContainerLowest,
    surfaceContainerLow = GbSurfaceContainerLow,
    surfaceContainer = GbSurfaceContainer,
    surfaceContainerHigh = GbSurfaceContainerHigh,
    surfaceContainerHighest = GbSurfaceContainerHighest,
    outline = GbOutline,
    outlineVariant = GbOutlineVariant,
    error = GbError,
    onError = GbOnError
)

val GooglebookShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

object GbMotion {
    fun <T> expressiveSpatial() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> expressiveEffects() = spring<T>(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMedium
    )
}

@Composable
fun GooglebookTheme(
    useDynamicWallpaperColors: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var wallpaperEpoch by remember { mutableIntStateOf(0) }

    DisposableEffect(context, useDynamicWallpaperColors) {
        val wm = if (useDynamicWallpaperColors) {
            runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        } else null
        val listener = WallpaperManager.OnColorsChangedListener { _, _ ->
            wallpaperEpoch++
        }
        if (wm != null) {
            runCatching {
                wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
            }
        }
        onDispose {
            if (wm != null) {
                runCatching { wm.removeOnColorsChangedListener(listener) }
            }
        }
    }

    val colorScheme = remember(wallpaperEpoch, useDynamicWallpaperColors) {
        buildAdaptiveColorScheme(context, useDynamicWallpaperColors)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GooglebookTypography,
        shapes = GooglebookShapes,
        content = content
    )
}

private fun buildAdaptiveColorScheme(
    context: Context,
    useDynamicWallpaperColors: Boolean
): ColorScheme {
    if (!useDynamicWallpaperColors) return GooglebookDarkColorScheme

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = dynamicDarkColorScheme(context)
        return dynamic.copy(
            surfaceContainerLowest = GbSurfaceContainerLowest.copy(alpha = 0.85f),
            surfaceContainerLow = dynamic.surfaceContainerLow,
            surfaceContainer = dynamic.surfaceContainer,
            surfaceContainerHigh = dynamic.surfaceContainerHigh,
            surfaceContainerHighest = dynamic.surfaceContainerHighest
        )
    }

    // Android 11 (API 30): Derive full Material 3 Expressive dark tonal palette from WallpaperColors
    val wallpaperColors: WallpaperColors? = runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    }.getOrNull()

    val seedPrimary = wallpaperColors?.primaryColor?.toArgb() ?: return GooglebookDarkColorScheme
    val seedSecondary = wallpaperColors.secondaryColor?.toArgb() ?: seedPrimary
    val seedTertiary = wallpaperColors.tertiaryColor?.toArgb() ?: shiftHue(seedPrimary, 45f)

    val primary = toneForDarkRole(seedPrimary, targetLightness = 0.78f, minSat = 0.45f)
    val onPrimary = toneForDarkRole(seedPrimary, targetLightness = 0.16f, minSat = 0.55f)
    val primaryContainer = toneForDarkRole(seedPrimary, targetLightness = 0.30f, minSat = 0.50f)
    val onPrimaryContainer = toneForDarkRole(seedPrimary, targetLightness = 0.90f, minSat = 0.40f)

    val secondary = toneForDarkRole(seedSecondary, targetLightness = 0.80f, minSat = 0.32f)
    val onSecondary = toneForDarkRole(seedSecondary, targetLightness = 0.18f, minSat = 0.40f)
    val secondaryContainer = toneForDarkRole(seedSecondary, targetLightness = 0.28f, minSat = 0.35f)
    val onSecondaryContainer = toneForDarkRole(seedSecondary, targetLightness = 0.90f, minSat = 0.30f)

    val tertiary = toneForDarkRole(seedTertiary, targetLightness = 0.78f, minSat = 0.42f)
    val onTertiary = toneForDarkRole(seedTertiary, targetLightness = 0.18f, minSat = 0.48f)
    val tertiaryContainer = toneForDarkRole(seedTertiary, targetLightness = 0.30f, minSat = 0.44f)
    val onTertiaryContainer = toneForDarkRole(seedTertiary, targetLightness = 0.91f, minSat = 0.35f)

    return GooglebookDarkColorScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        surfaceContainerLowest = blendSurface(GbSurfaceContainerLowest, seedPrimary, 0.05f),
        surfaceContainerLow = blendSurface(GbSurfaceContainerLow, seedPrimary, 0.08f),
        surfaceContainer = blendSurface(GbSurfaceContainer, seedPrimary, 0.10f),
        surfaceContainerHigh = blendSurface(GbSurfaceContainerHigh, seedPrimary, 0.12f),
        surfaceContainerHighest = blendSurface(GbSurfaceContainerHighest, seedPrimary, 0.14f)
    )
}

private fun toneForDarkRole(argb: Int, targetLightness: Float, minSat: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceIn(minSat, 0.82f)
    hsl[2] = targetLightness
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun shiftHue(argb: Int, deltaDeg: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[0] = (hsl[0] + deltaDeg) % 360f
    return ColorUtils.HSLToColor(hsl)
}

private fun blendSurface(base: Color, tintArgb: Int, ratio: Float): Color {
    return Color(ColorUtils.blendARGB(base.toArgb(), tintArgb, ratio))
}

