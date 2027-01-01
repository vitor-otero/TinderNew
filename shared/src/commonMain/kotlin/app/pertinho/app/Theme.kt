package app.pertinho.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF6A2C5B), onPrimary = Color.White,
    primaryContainer = Color(0xFFF6D9EC), onPrimaryContainer = Color(0xFF2E0A26),
    secondary = Color(0xFF9A5B00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB3), onSecondaryContainer = Color(0xFF2F1800),
    background = Color(0xFFFFF8F6), onBackground = Color(0xFF211A1D),
    surface = Color(0xFFFFF8F6), onSurface = Color(0xFF211A1D),
    surfaceVariant = Color(0xFFF1E3E8), onSurfaceVariant = Color(0xFF50434A),
    surfaceContainer = Color(0xFFF9EDF0), surfaceContainerLow = Color(0xFFFCF1F3), surfaceContainerHigh = Color(0xFFF3E7EA),
    outline = Color(0xFF82737A), outlineVariant = Color(0xFFD4C2CA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF2AFDB), onPrimary = Color(0xFF4A1440),
    primaryContainer = Color(0xFF652A57), onPrimaryContainer = Color(0xFFFFD8EF),
    secondary = Color(0xFFFFB95C), onSecondary = Color(0xFF4D2B00),
    secondaryContainer = Color(0xFF6D3F00), onSecondaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF191215), onBackground = Color(0xFFEEDFE4),
    surface = Color(0xFF191215), onSurface = Color(0xFFEEDFE4),
    surfaceVariant = Color(0xFF50434A), onSurfaceVariant = Color(0xFFD4C2CA),
    surfaceContainer = Color(0xFF261E22), surfaceContainerLow = Color(0xFF211A1D), surfaceContainerHigh = Color(0xFF31282C),
    outline = Color(0xFF9D8C94), outlineVariant = Color(0xFF50434A),
)

@Composable
fun PertinhoTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
