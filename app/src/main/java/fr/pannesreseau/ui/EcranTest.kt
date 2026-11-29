package fr.pannesreseau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.core.Etat

@Composable
fun EcranTest(vm: AppViewModel) = Page {
    var auto by remember { mutableStateOf(vm.depot.surveillance) }

    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Button({ vm.tester() }, Modifier.size(176.dp), enabled = !vm.testEnCours,
            shape = CircleShape) {
            if (vm.testEnCours) CircularProgressIndicator()
            else Text("Tester ma\nconnexion", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium)
        }
    }

    vm.mesure?.let { m ->
        Bloc {
            LigneStatut(
                when (m.etat) {
                    Etat.OK -> Statut.BON
                    Etat.LENT -> Statut.ATTENTION
                    Etat.PANNE -> Statut.GRAVE
                },
                m.etat.libelle, "Testé en ${m.transport}",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mesureur("Réactivité", m.latenceMs?.let { "$it ms" } ?: "—", Modifier.weight(1f))
            // pas de case vide quand le débit n'est pas mesurable
            m.debit?.let { Mesureur("Débit", "%.1f Mbit/s".format(it), Modifier.weight(1f)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mesureur("Carte SIM", court(m.operateurSim), Modifier.weight(1f))
            Mesureur("Signal mobile", m.niveauSignal?.let { "$it sur 4" } ?: "—",
                Modifier.weight(1f))
        }
    }

    Bloc {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Surveillance automatique", fontWeight = FontWeight.Medium)
                Discret("Détecte les coupures mobiles, environ toutes les 15 minutes. " +
                    "Aucune position GPS.")
            }
            Spacer(Modifier.width(12.dp))
            Switch(auto, { auto = it; vm.reglerSurveillance(it) })
        }
    }

    if (vm.tests.isNotEmpty()) {
        Bloc("Derniers tests") { vm.tests.take(5).forEach { Discret(it) } }
    }
}

@Composable
private fun Mesureur(nom: String, valeur: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp)) {
            Discret(nom)
            Text(valeur, style = MaterialTheme.typography.titleMedium)
        }
    }
}
