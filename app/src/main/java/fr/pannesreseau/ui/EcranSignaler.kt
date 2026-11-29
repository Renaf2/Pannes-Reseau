package fr.pannesreseau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.Signalements
import fr.pannesreseau.core.DEPARTEMENTS
import fr.pannesreseau.core.OPERATEURS
import fr.pannesreseau.core.Service

@Composable
fun EcranSignaler(vm: AppViewModel, choisirDepartement: () -> Unit) = Page {
    var operateur by rememberSaveable { mutableStateOf(OPERATEURS.first()) }
    var service by rememberSaveable { mutableStateOf(Service.MOBILE) }
    var type by rememberSaveable { mutableStateOf("coupure") }

    Bloc("Votre opérateur") {
        Capsules(OPERATEURS, operateur, ::court) { operateur = it; vm.effacerMessage() }
    }
    Bloc("Quel réseau ?") {
        Segments(Service.entries.toList(), service, { it.libelle }) {
            service = it; vm.effacerMessage()
        }
    }
    Bloc("Quel problème ?") {
        Segments(listOf("coupure", "lenteur"), type,
            { if (it == "coupure") "Plus rien" else "Très lent" }) {
            type = it; vm.effacerMessage()
        }
    }

    val departementChoisi = vm.departement in DEPARTEMENTS
    Button(
        onClick = { vm.signaler(operateur, service, type) },
        modifier = Modifier.fillMaxWidth().height(56.dp),
        enabled = departementChoisi && !vm.verification && Signalements.configures,
    ) { Text(if (vm.verification) "Vérification…" else "Envoyer le signalement") }

    when {
        !Signalements.configures ->
            Discret("L'envoi n'est pas encore activé dans cette version (Firebase à configurer).")
        !departementChoisi ->
            TextButton(choisirDepartement) { Text("Choisissez d'abord votre département") }
        vm.messageSignalement.isNotEmpty() -> Bloc { Text(vm.messageSignalement) }
        else -> Discret("Votre connexion est vérifiée avant l'envoi.")
    }
}
