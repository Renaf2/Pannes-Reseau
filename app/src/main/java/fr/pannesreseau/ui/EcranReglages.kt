package fr.pannesreseau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.core.adresseServeurValide

@Composable
fun EcranReglages(vm: AppViewModel) = Page {
    var donnees by rememberSaveable { mutableStateOf(vm.depot.urlDonnees) }
    var message by remember { mutableStateOf("") }

    Bloc("Réglages avancés") {
        Text("Vous pouvez laisser ce champ vide : les données de l'Arcep sont alors lues " +
            "directement.")
        OutlinedTextField(donnees, { donnees = it.trim(); message = "" },
            Modifier.fillMaxWidth(), label = { Text("Adresse des données publiées") },
            placeholder = { Text("https://…") }, singleLine = true)
        Button(
            enabled = donnees.isEmpty() || adresseServeurValide(donnees),
            onClick = {
                vm.depot.urlDonnees = donnees
                vm.actualiser()
                message = "Enregistré."
            },
        ) { Text("Enregistrer") }
        if (message.isNotEmpty()) Discret(message)
    }
}
