package fr.pannesreseau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Page défilante avec marges régulières. */
@Composable
fun Page(contenu: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    content = contenu,
)

@Composable
fun Bloc(titre: String? = null, contenu: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (titre != null) {
                Text(titre, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
            }
            contenu()
        }
    }
}

@Composable
fun Discret(texte: String, modifier: Modifier = Modifier) = Text(
    texte, modifier, style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun Pastille(statut: Statut) =
    Box(Modifier.size(12.dp).background(couleur(statut), CircleShape))

/** Ligne : pastille, titre, explication. */
@Composable
fun LigneStatut(statut: Statut, titre: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Pastille(statut)
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Discret(detail)
        }
    }
}

/** Sélecteur en capsule (choix unique parmi peu d'options). */
@Composable
fun <T> Segments(options: List<T>, choisi: T, libelle: (T) -> String, choisir: (T) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(4.dp)) {
            options.forEach { option ->
                val actif = option == choisi
                Surface(
                    onClick = { choisir(option) },
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = CircleShape,
                    color = if (actif) MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (actif) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(libelle(option), Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/**
 * Capsules sur une seule ligne, largeur répartie selon la longueur des libellés.
 * Avec une très grande police, elles passent à la ligne pour rester lisibles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Capsules(options: List<T>, choisi: T, libelle: (T) -> String, choisir: (T) -> Unit) {
    if (LocalDensity.current.fontScale > 1.15f) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach {
                Capsule(libelle(it), it == choisi, Modifier) { choisir(it) }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach {
                val texte = libelle(it)
                Capsule(texte, it == choisi, Modifier.weight(texte.length + 3f)) { choisir(it) }
            }
        }
    }
}

@Composable
private fun Capsule(texte: String, actif: Boolean, modifier: Modifier, clic: () -> Unit) {
    Surface(
        onClick = clic,
        modifier = modifier.heightIn(min = 44.dp),
        shape = CircleShape,
        color = if (actif) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (actif) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(texte, Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
        }
    }
}

fun court(operateur: String) = if (operateur == "Bouygues Telecom") "Bouygues" else operateur
