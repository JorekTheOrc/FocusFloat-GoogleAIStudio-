package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val FocusDarkColorScheme = darkColorScheme(
    primary = WorkIndigo,
    onPrimary = Color.White,
    primaryContainer = WorkIndigoSoftDark,
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = BreakEmerald,
    onSecondary = Color(0xFF04261B),
    secondaryContainer = BreakEmeraldSoftDark,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AlertCoral,
    onTertiary = Color.White,
    background = MidnightBg,
    onBackground = MidnightOnSurface,
    surface = MidnightSurface,
    onSurface = MidnightOnSurface,
    surfaceVariant = MidnightSurfaceContainer,
    onSurfaceVariant = MidnightOnSurfaceVariant,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceContainer,
    surfaceContainerHigh = MidnightSurfaceContainerHigh,
    outline = MidnightOutline,
    error = AlertRed,
)

private val FocusLightColorScheme = lightColorScheme(
    primary = WorkIndigoLight,
    onPrimary = Color.White,
    primaryContainer = WorkIndigoSoftLight,
    onPrimaryContainer = Color(0xFF14205C),
    secondary = BreakEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = BreakEmeraldSoftLight,
    onSecondaryContainer = Color(0xFF063D2A),
    tertiary = AlertCoral,
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = DaylightOnSurface,
    surface = DaylightSurface,
    onSurface = DaylightOnSurface,
    surfaceVariant = DaylightSurfaceContainer,
    onSurfaceVariant = DaylightOnSurfaceVariant,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightSurfaceContainer,
    surfaceContainerHigh = DaylightSurfaceContainerHigh,
    outline = DaylightOutline,
    error = AlertRed,
)

@Composable
fun FocusFloatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FocusDarkColorScheme
        else -> FocusLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusTypography,
        content = content,
    )
}
