package com.lagersystem.interactivesystem.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

private fun buildColorScheme(primaryLight: Color, primaryDark: Color, darkTheme: Boolean): ColorScheme {
    return if (darkTheme) {
        darkColorScheme(
            primary = primaryDark,
            primaryContainer = primaryDark.copy(alpha = 0.25f),
            onPrimaryContainer = primaryDark,
            secondary = primaryDark,
            surfaceVariant = Color(0xFF2C3036)
        )
    } else {
        lightColorScheme(
            primary = primaryLight,
            primaryContainer = primaryLight.copy(alpha = 0.12f),
            onPrimaryContainer = primaryLight,
            secondary = primaryLight,
            surfaceVariant = Color(0xFFE8EEF5)
        )
    }
}

@Composable
fun InteractiveSystemTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorTheme: String = "DYNAMIC",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(darkTheme, colorTheme) {
        when {
            colorTheme == "DYNAMIC" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            colorTheme == "BLUE" -> buildColorScheme(Color(0xFF00639B), Color(0xFF91C1FF), darkTheme)
            colorTheme == "GREEN" -> buildColorScheme(Color(0xFF2D6A4F), Color(0xFF74C69D), darkTheme)
            colorTheme == "ORANGE" -> buildColorScheme(Color(0xFFD97706), Color(0xFFFBBF24), darkTheme)
            colorTheme == "PURPLE" -> buildColorScheme(Color(0xFF6750A4), Color(0xFFD0BCFF), darkTheme)
            colorTheme == "SLATE" -> buildColorScheme(Color(0xFF476072), Color(0xFF90AACB), darkTheme)
            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

fun resolveDarkTheme(preference: String, systemDarkTheme: Boolean): Boolean = when (preference) {
    "DARK" -> true
    "LIGHT" -> false
    else -> systemDarkTheme
}
