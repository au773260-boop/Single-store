package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val CraftStoreDarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = CobaltOnPrimaryDark,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = CobaltOnContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberOnContainerDark,
    background = StoreBackgroundDark,
    onBackground = StoreOnSurfaceDark,
    surface = StoreSurfaceDark,
    onSurface = StoreOnSurfaceDark,
    surfaceVariant = StoreSurfaceContainerDark,
    onSurfaceVariant = StoreOnSurfaceVariantDark,
    surfaceContainerLow = StoreSurfaceContainerLowDark,
    surfaceContainer = StoreSurfaceContainerDark,
    surfaceContainerHigh = StoreSurfaceContainerHighDark,
    outline = StoreOutlineDark,
    outlineVariant = StoreOutlineVariantDark,
    error = StoreErrorDark,
    onError = StoreOnErrorDark,
    errorContainer = StoreErrorContainerDark,
    onErrorContainer = StoreOnErrorContainerDark
)

private val CraftStoreLightColorScheme = lightColorScheme(
    primary = CobaltPrimaryLight,
    onPrimary = CobaltOnPrimaryLight,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = CobaltOnContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = EmeraldOnSecondaryLight,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = AmberOnTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberOnContainerLight,
    background = StoreBackgroundLight,
    onBackground = StoreOnSurfaceLight,
    surface = StoreSurfaceLight,
    onSurface = StoreOnSurfaceLight,
    surfaceVariant = StoreSurfaceContainerLight,
    onSurfaceVariant = StoreOnSurfaceVariantLight,
    surfaceContainerLow = StoreSurfaceContainerLowLight,
    surfaceContainer = StoreSurfaceContainerLight,
    surfaceContainerHigh = StoreSurfaceContainerHighLight,
    outline = StoreOutlineLight,
    outlineVariant = StoreOutlineVariantLight,
    error = StoreErrorLight,
    onError = StoreOnErrorLight,
    errorContainer = StoreErrorContainerLight,
    onErrorContainer = StoreOnErrorContainerLight
)

val CraftStoreShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CraftStoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> CraftStoreDarkColorScheme
        else -> CraftStoreLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CraftStoreShapes,
        content = content
    )
}
