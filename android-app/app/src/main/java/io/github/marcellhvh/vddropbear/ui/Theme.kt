package io.github.marcellhvh.vddropbear.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.marcellhvh.vddropbear.data.ThemeMode

@Immutable
data class VdColors(
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val border: Color,
    val accent: Color,
    val green: Color,
    val red: Color,
    val amber: Color,
    val purple: Color,
    val textDim: Color,
    val chipBg: Color,
    val chipBorder: Color
)

private val CyberVdColors = VdColors(
    bg = Color(0xFF090D14),
    card = Color(0xFF101724),
    cardAlt = Color(0xFF151F30),
    border = Color(0xFF233044),
    accent = Color(0xFF38BDF8),
    green = Color(0xFF34D399),
    red = Color(0xFFFB7185),
    amber = Color(0xFFFBBF24),
    purple = Color(0xFFA78BFA),
    textDim = Color(0xFF94A3B8),
    chipBg = Color(0xFF182235),
    chipBorder = Color(0xFF2B3A54)
)

private val CyberColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF061523),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF052016),
    tertiary = Color(0xFFA78BFA),
    background = Color(0xFF090D14),
    onBackground = Color(0xFFE5EDF8),
    surface = Color(0xFF101724),
    onSurface = Color(0xFFE5EDF8),
    surfaceVariant = Color(0xFF151F30),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFFB7185),
    onError = Color(0xFF2A0810),
    outline = Color(0xFF233044)
)

val LocalVdColors = staticCompositionLocalOf { CyberVdColors }

@Composable
fun VdDropbearTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = when (mode) {
        ThemeMode.CYBER_DARK -> CyberColorScheme
        ThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (dark) darkColorScheme() else lightColorScheme()
            }
        }
    }

    val vdColors = if (mode == ThemeMode.CYBER_DARK) {
        CyberVdColors
    } else {
        VdColors(
            bg = scheme.background,
            card = scheme.surfaceContainerLow,
            cardAlt = scheme.surfaceContainer,
            border = scheme.outlineVariant,
            accent = scheme.primary,
            green = Color(0xFF22C55E),
            red = scheme.error,
            amber = Color(0xFFEAB308),
            purple = scheme.tertiary,
            textDim = scheme.onSurfaceVariant,
            chipBg = scheme.surfaceContainerHigh,
            chipBorder = scheme.outlineVariant
        )
    }

    CompositionLocalProvider(LocalVdColors provides vdColors) {
        MaterialTheme(
            colorScheme = scheme,
            content = content
        )
    }
}
