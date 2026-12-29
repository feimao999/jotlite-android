package io.github.feimao999.jotlite.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.feimao999.jotlite.model.ThemeMode

data class JotExtraColors(
    val highlightBg: Color,
    val highlightFg: Color,
    val codeBg: Color,
    val codeBorder: Color,
    val tableHeaderBg: Color,
    val tableBorder: Color,
    val quoteBar: Color,
    val quoteBg: Color,
)

val LocalJotColors = staticCompositionLocalOf {
    JotExtraColors(
        highlightBg = Color(0xFFFEF08A),
        highlightFg = Color(0xFF1F2937),
        codeBg = Color(0xFFF3F4F6),
        codeBorder = Color(0xFFE5E7EB),
        tableHeaderBg = Color(0xFFF8FAFC),
        tableBorder = Color(0xFFE2E8F0),
        quoteBar = Color(0xFF3B82F6),
        quoteBg = Color(0xFFF8FAFC),
    )
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0B192C),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF273449),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFF87171),
)

private val OledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFF171717),
    outlineVariant = Color(0xFF262626),
)

@Composable
fun JotLiteTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.OLED -> true
    }

    val colorScheme = when {
        themeMode == ThemeMode.OLED -> OledColors
        useDark -> DarkColors
        else -> LightColors
    }

    val extra = if (useDark) {
        JotExtraColors(
            highlightBg = Color(0xFF854D0E),
            highlightFg = Color(0xFFFEF9C3),
            codeBg = Color(0xFF0F172A),
            codeBorder = Color(0xFF334155),
            tableHeaderBg = Color(0xFF1E293B),
            tableBorder = Color(0xFF334155),
            quoteBar = Color(0xFF60A5FA),
            quoteBg = Color(0xFF172033),
        )
    } else {
        JotExtraColors(
            highlightBg = Color(0xFFFEF08A),
            highlightFg = Color(0xFF111827),
            codeBg = Color(0xFFF3F4F6),
            codeBorder = Color(0xFFE5E7EB),
            tableHeaderBg = Color(0xFFF1F5F9),
            tableBorder = Color(0xFFCBD5E1),
            quoteBar = Color(0xFF2563EB),
            quoteBg = Color(0xFFF8FAFC),
        )
    }

    CompositionLocalProvider(LocalJotColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
