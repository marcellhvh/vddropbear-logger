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
    val inputBg: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textDim: Color,
    val muted: Color,
    val accent: Color,
    val green: Color,
    val red: Color,
    val amber: Color,
    val purple: Color,
    val chipBg: Color,
    val chipBorder: Color
)

// Exact 1:1 tokens from webroot/index.html :root CSS variables
private val CyberVdColors = VdColors(
    bg = Color(0xFF090D14),
    card = Color(0xFF111824),          // --bg-elev
    cardAlt = Color(0xFF162031),       // --bg-elev-2
    inputBg = Color(0xFF0C121C),       // --bg-input
    border = Color(0x2494A3B8),        // rgba(148,163,184,0.14)
    borderStrong = Color(0x3D94A3B8),  // rgba(148,163,184,0.24)
    text = Color(0xFFE8EEF7),          // --text
    textDim = Color(0xFFA3B1C6),       // --text-dim
    muted = Color(0xFF6E7F98),         // --muted
    accent = Color(0xFF38BDF8),        // --cyan
    green = Color(0xFF34D399),         // --green
    red = Color(0xFFFB7185),           // --red
    amber = Color(0xFFFBBF24),         // --amber
    purple = Color(0xFFA78BFA),        // --violet
    chipBg = Color(0xFF162031),
    chipBorder = Color(0x2494A3B8)
)

private val CyberColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF061523),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF052016),
    tertiary = Color(0xFFA78BFA),
    background = Color(0xFF090D14),
    onBackground = Color(0xFFE8EEF7),
    surface = Color(0xFF111824),
    onSurface = Color(0xFFE8EEF7),
    surfaceVariant = Color(0xFF162031),
    onSurfaceVariant = Color(0xFFA3B1C6),
    error = Color(0xFFFB7185),
    onError = Color(0xFF2A0810),
    outline = Color(0x2494A3B8)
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
            inputBg = scheme.surfaceContainerHigh,
            border = scheme.outlineVariant,
            borderStrong = scheme.outline,
            text = scheme.onSurface,
            textDim = scheme.onSurfaceVariant,
            muted = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            accent = scheme.primary,
            green = Color(0xFF22C55E),
            red = scheme.error,
            amber = Color(0xFFEAB308),
            purple = scheme.tertiary,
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
