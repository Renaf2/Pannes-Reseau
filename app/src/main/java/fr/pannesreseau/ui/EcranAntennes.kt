package fr.pannesreseau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import fr.pannesreseau.AppViewModel
import fr.pannesreseau.Site
import fr.pannesreseau.core.DEPARTEMENTS
import fr.pannesreseau.core.OPERATEURS
import fr.pannesreseau.core.retablissement
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun touche(s: Site) = listOfNotNull(
    "appels".takeIf { s.voix == "HS" }, "internet mobile".takeIf { s.data == "HS" },
).joinToString(" et ").let { if (it.isEmpty()) "Service dégradé" else "Coupé : $it" }

private fun raison(s: Site) = when (s.raison) {
    "INT" -> "Incident"
    "MAINT" -> "Travaux de maintenance"
    else -> "Cause non précisée"
}

@Composable
fun EcranAntennes(vm: AppViewModel, choisirDepartement: () -> Unit) {
    if (vm.departement !in DEPARTEMENTS) {
        Page {
            Bloc("Choisissez votre département") {
                Text("La liste et la carte des antennes en panne s'afficheront ici.")
                Button(choisirDepartement) { Text("Choisir mon département") }
            }
        }
        return
    }
    var operateur by rememberSaveable { mutableStateOf("Tous") }
    var carte by rememberSaveable { mutableStateOf(false) }
    val aujourdhui = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
    val sites = vm.ecran.sites.filter { operateur == "Tous" || it.operateur == operateur }
    val etat = vm.ecran.etat
    val inconnus = etat?.operateurs.orEmpty()
        .filter { !it.aJour && (operateur == "Tous" || it.operateur == operateur) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segments(listOf(false, true), carte, { if (it) "Carte" else "Liste" }) { carte = it }
        Capsules(listOf("Tous") + (OPERATEURS - "Autre"), operateur, ::court) { operateur = it }
        if (inconnus.isNotEmpty()) {
            Discret("Information indisponible : " + inconnus.joinToString { court(it.operateur) })
        }
        if (carte) {
            Carte(sites, Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large))
            Discret("© les contributeurs d'OpenStreetMap")
        } else {
            LazyColumn(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)) {
                if (sites.isEmpty()) item {
                    Bloc {
                        Text(
                            when {
                                etat == null -> "Les données ne sont pas encore disponibles."
                                inconnus.isNotEmpty() -> "Aucune antenne à afficher. " +
                                    "Certaines informations manquent."
                                else -> "Aucune antenne signalée en panne."
                            }
                        )
                    }
                }
                items(sites) { s ->
                    Bloc {
                        LigneStatut(
                            if (s.raison == "MAINT") Statut.ATTENTION else Statut.GRAVE,
                            "${s.commune} · ${court(s.operateur)}",
                            "${touche(s)}\n${raison(s)}" +
                                (s.finPrevue?.let { "\n" + retablissement(it, aujourdhui) } ?: ""),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Carte(sites: List<Site>, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            Configuration.getInstance().userAgentValue = context.packageName
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true) // zoom à deux doigts
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(6.0)
                controller.setCenter(GeoPoint(46.6, 2.4))
                onResume()
            }
        },
        update = { vue ->
            // Ne recadre que lorsque la liste change, pas à chaque recomposition
            if (vue.tag != sites) {
                vue.tag = sites
                vue.overlays.clear()
                val points = sites.mapNotNull { s ->
                    if (s.lat == null || s.lon == null) return@mapNotNull null
                    GeoPoint(s.lat, s.lon).also { p ->
                        vue.overlays.add(Marker(vue).apply {
                            position = p
                            title = "${s.operateur} · ${s.commune}"
                            snippet = touche(s)
                        })
                    }
                }
                vue.post {
                    if (points.size > 1) {
                        vue.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), false, 64)
                    } else if (points.size == 1) {
                        vue.controller.setZoom(12.0)
                        vue.controller.setCenter(points[0])
                    }
                }
                vue.invalidate()
            }
        },
        onRelease = { it.onPause(); it.onDetach() },
    )
}
