package fr.pannesreseau.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.core.DEPARTEMENTS
import fr.pannesreseau.core.chercherDepartements

enum class Onglet(val titre: String, val icone: ImageVector) {
    ACCUEIL("Accueil", Icons.Filled.Home),
    ANTENNES("Antennes", Icons.Filled.LocationOn),
    SIGNALER("Signaler", Icons.Filled.Warning),
    TEST("Test", Icons.Filled.PlayArrow),
}

@Composable
fun Application(vm: AppViewModel) {
    ThemePannes {
        var onglet by rememberSaveable { mutableStateOf(Onglet.ACCUEIL) }
        var choix by rememberSaveable { mutableStateOf(false) }
        var reglages by rememberSaveable { mutableStateOf(false) }
        BackHandler(reglages) { reglages = false }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                EnTete(
                    departement = vm.departement,
                    reglages = reglages,
                    choisir = { choix = true },
                    actualiser = { vm.actualiser() },
                    basculer = { reglages = !reglages },
                )
            },
            bottomBar = {
                BarreCapsule(onglet) { onglet = it; reglages = false }
            },
        ) { marges ->
            Column(Modifier.padding(marges).fillMaxSize()) {
                if (vm.ecran.chargement) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
                }
                if (reglages) EcranReglages(vm)
                else when (onglet) {
                    Onglet.ACCUEIL -> EcranAccueil(vm) { choix = true }
                    Onglet.ANTENNES -> EcranAntennes(vm) { choix = true }
                    Onglet.SIGNALER -> EcranSignaler(vm) { choix = true }
                    Onglet.TEST -> EcranTest(vm)
                }
            }
        }

        if (choix) {
            ChoixDepartement(
                fermer = { choix = false },
                choisir = { vm.choisirDepartement(it); choix = false },
            )
        }
    }
}

@Composable
private fun EnTete(
    departement: String, reglages: Boolean,
    choisir: () -> Unit, actualiser: () -> Unit, basculer: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
        Surface(onClick = choisir, shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DEPARTEMENTS[departement] ?: "Mon département",
                    Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Changer de département")
            }
        }
        }
        IconButton(actualiser) { Icon(Icons.Filled.Refresh, contentDescription = "Actualiser") }
        IconButton(basculer) {
            Icon(if (reglages) Icons.Filled.Close else Icons.Filled.Settings,
                contentDescription = if (reglages) "Fermer les réglages" else "Réglages")
        }
    }
}

/** Barre d'onglets flottante en forme de capsule. */
@Composable
private fun BarreCapsule(actif: Onglet, choisir: (Onglet) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 10.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp) {
            Row(Modifier.padding(6.dp)) {
                Onglet.entries.forEach { o ->
                    val choisi = o == actif
                    Surface(
                        onClick = { choisir(o) },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        color = if (choisi) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent,
                        contentColor = if (choisi) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Column(Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(o.icone, contentDescription = null)
                            Text(o.titre, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoixDepartement(fermer: () -> Unit, choisir: (String) -> Unit) {
    var saisie by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = fermer) {
        Column(Modifier.fillMaxHeight(0.85f).padding(horizontal = 20.dp)) {
            Text("Choisir un département", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(saisie, { saisie = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Nom ou numéro") }, singleLine = true, shape = CircleShape)
            LazyColumn {
                items(chercherDepartements(saisie)) { (code, nom) ->
                    Text("$nom ($code)",
                        Modifier.fillMaxWidth().clickable { choisir(code) }
                            .padding(horizontal = 8.dp, vertical = 16.dp))
                }
            }
        }
    }
}
