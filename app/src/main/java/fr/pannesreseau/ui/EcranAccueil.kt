package fr.pannesreseau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.pannesreseau.Alerte
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.Jour
import fr.pannesreseau.Signalements
import fr.pannesreseau.core.DEPARTEMENTS
import java.text.DateFormat
import java.util.Date

fun jourEtHeure(secondes: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(secondes * 1000))

@Composable
fun EcranAccueil(vm: AppViewModel, choisirDepartement: () -> Unit) = Page {
    val ecran = vm.ecran
    val etat = ecran.etat

    if (vm.departement !in DEPARTEMENTS) {
        Bloc("Bienvenue") {
            Text("Choisissez votre département pour voir l'état des réseaux.")
            Button(choisirDepartement) { Text("Choisir mon département") }
        }
        return@Page
    }

    if (etat == null) {
        Bloc(if (ecran.chargement) "Chargement…" else "Données indisponibles") {
            if (ecran.chargement) {
                Text("Le premier chargement peut prendre quelques secondes.")
            } else {
                Text("Impossible d'obtenir les informations pour le moment. " +
                    "Vérifiez votre connexion, puis réessayez.")
                ecran.erreur?.let { Discret("Détail : $it") }
                Button({ vm.actualiser() }) { Text("Réessayer") }
            }
        }
    } else {
        val connus = etat.operateurs.filter { it.aJour }
        val total = connus.sumOf { it.sitesHs }
        val arcepSeul = vm.depot.urlDonnees.isEmpty()
        val releve = if (arcepSeul) DateFormat.getDateInstance(DateFormat.LONG)
            .format(Date(etat.genere * 1000)) else jourEtHeure(etat.genere)
        val tousConnus = connus.size == etat.operateurs.size
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(24.dp)) {
                Text(if (connus.isEmpty()) "—" else "$total",
                    style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        connus.isEmpty() -> "Données trop anciennes pour conclure"
                        total == 0 -> "Aucune antenne signalée en panne"
                        total == 1 -> "antenne mobile en panne ou en travaux"
                        else -> "antennes mobiles en panne ou en travaux"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Relevé du $releve" +
                        (if (!tousConnus && connus.isNotEmpty()) " · données partielles" else "") +
                        (if (ecran.horsLigne) " · copie enregistrée" else ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Bloc("Par opérateur") {
            etat.operateurs.forEach {
                LigneStatut(
                    when {
                        !it.aJour -> Statut.INCONNU
                        it.sitesHs == 0 -> Statut.BON
                        else -> Statut.ATTENTION
                    },
                    it.operateur,
                    when {
                        !it.aJour -> "Information indisponible"
                        it.sitesHs == 0 -> "Aucune antenne signalée"
                        else -> "${it.sitesHs} antenne(s) touchée(s)"
                    },
                )
            }
        }
    }

    BlocSignalements(ecran.alertes)

    if (etat != null && etat.iodaDisponible && etat.reseaux.isNotEmpty()) {
        Bloc("Coupures nationales détectées") {
            etat.reseaux.forEach {
                LigneStatut(Statut.GRAVE, "${it.operateur} · ${it.service}",
                    "Depuis le ${jourEtHeure(it.debut)}")
            }
        }
    }

    if (ecran.historique.any { it.releves > 0 }) Historique(ecran.historique)

    Discret(
        if (vm.depot.urlDonnees.isEmpty()) "Source : Arcep, « Sites indisponibles » (Licence Ouverte)."
        else "Sources : opérateurs, Arcep (Licence Ouverte), IODA (Georgia Tech)."
    )
}

@Composable
private fun BlocSignalements(alertes: List<Alerte>?) = Bloc("Signalés depuis 1 heure") {
    when {
        !Signalements.configures -> Discret("Les signalements ne sont pas encore activés.")
        alertes == null -> Discret("Signalements indisponibles pour le moment.")
        alertes.isEmpty() -> Discret("Aucun signalement reçu.")
        else -> alertes.forEach {
            val (statut, niveau) = when (it.niveau) {
                "majeure" -> Statut.GRAVE to "Panne majeure probable"
                "probable" -> Statut.ATTENTION to "Panne probable"
                else -> Statut.INCONNU to "Signalement isolé"
            }
            LigneStatut(statut, "${it.operateur} · " +
                if (it.service == "mobile") "mobile" else "internet fixe",
                "$niveau · ${it.appareils} appareil(s), ${it.confirmes} confirmé(s)")
        }
    }
}

@Composable
private fun Historique(jours: List<Jour>) = Bloc("Évolution sur 14 jours") {
    val maximum = jours.maxOf { it.sites.values.sum() }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom) {
        jours.forEach { j ->
            val hauteur = if (j.releves == 0) 0.02f
            else (j.sites.values.sum().toFloat() / maximum).coerceAtLeast(0.04f)
            Box(Modifier.weight(1f).fillMaxHeight(hauteur).background(
                if (j.releves == 0) MaterialTheme.colorScheme.outlineVariant
                else MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
    Discret("Antennes touchées par jour, maximum : $maximum. " +
        "Les traits gris sont des jours sans données.")
}
