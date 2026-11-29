package fr.pannesreseau.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Clair = lightColorScheme(
    primary = Color(0xFF00696B), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBEA), onPrimaryContainer = Color(0xFF00393A),
    background = Color(0xFFF4F7F7), onBackground = Color(0xFF181C1D),
    surface = Color.White, onSurface = Color(0xFF181C1D),
    surfaceVariant = Color(0xFFE6ECEC), onSurfaceVariant = Color(0xFF4A5556),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE9EEEE),
    surfaceContainerHighest = Color(0xFFE1E8E8),
    outline = Color(0xFF7A8687), outlineVariant = Color(0xFFDCE3E3),
    error = Color(0xFFB3261E),
)

private val Sombre = darkColorScheme(
    primary = Color(0xFF7DD5D6), onPrimary = Color(0xFF003738),
    primaryContainer = Color(0xFF004F51), onPrimaryContainer = Color(0xFFCDEBEA),
    background = Color(0xFF0F1414), onBackground = Color(0xFFE0E4E4),
    surface = Color(0xFF181F1F), onSurface = Color(0xFFE0E4E4),
    surfaceVariant = Color(0xFF263030), onSurfaceVariant = Color(0xFFB4C0C0),
    surfaceContainerLowest = Color(0xFF0F1414), surfaceContainerLow = Color(0xFF181F1F),
    surfaceContainer = Color(0xFF1C2424), surfaceContainerHigh = Color(0xFF263030),
    surfaceContainerHighest = Color(0xFF2F3A3A),
    outline = Color(0xFF899596), outlineVariant = Color(0xFF2F3A3A),
    error = Color(0xFFFFB4AB),
)

enum class Statut { BON, ATTENTION, GRAVE, INCONNU }

/** La couleur accompagne toujours un texte : elle n'est jamais la seule information. */
@Composable
fun couleur(statut: Statut): Color {
    val sombre = isSystemInDarkTheme()
    return when (statut) {
        Statut.BON -> if (sombre) Color(0xFF81C995) else Color(0xFF1E7D3A)
        Statut.ATTENTION -> if (sombre) Color(0xFFFFC266) else Color(0xFF9A5B00)
        Statut.GRAVE -> MaterialTheme.colorScheme.error
        Statut.INCONNU -> MaterialTheme.colorScheme.outline
    }
}

@Composable
fun ThemePannes(contenu: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Sombre else Clair,
    shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
    content = contenu,
)
