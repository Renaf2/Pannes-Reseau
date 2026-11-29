package fr.pannesreseau

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.pannesreseau.core.DEPARTEMENTS
import fr.pannesreseau.core.Service
import fr.pannesreseau.core.Verdict
import fr.pannesreseau.core.verifierSignalement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

data class Ecran(
    val etat: EtatDepartement? = null,
    val sites: List<Site> = emptyList(),
    val historique: List<Jour> = emptyList(),
    /** null : signalements désactivés ou injoignables. */
    val alertes: List<Alerte>? = null,
    val chargement: Boolean = false,
    val horsLigne: Boolean = false,
    /** Détail technique quand aucune donnée n'a pu être obtenue. */
    val erreur: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val depot = Depot(application)

    var departement by mutableStateOf(depot.departement)
        private set
    var ecran by mutableStateOf(Ecran())
        private set
    var mesure by mutableStateOf<Mesure?>(null)
        private set
    var testEnCours by mutableStateOf(false)
        private set
    var tests by mutableStateOf(depot.historiqueTests())
        private set
    private var chargement: Job? = null

    init {
        actualiser()
        if (depot.file().isNotEmpty()) Envoi.planifier(application)
    }

    fun choisirDepartement(code: String) {
        departement = code
        depot.departement = code
        ecran = Ecran()
        actualiser()
    }

    fun actualiser() {
        chargement?.cancel()
        val dep = departement
        if (dep !in DEPARTEMENTS) return
        val donnees = depot.urlDonnees
        chargement = viewModelScope.launch {
            ecran = ecran.copy(chargement = true)
            // Les deux services sont indépendants : l'un peut échouer sans l'autre
            val officiel = async(Dispatchers.IO) { lireOfficiel(donnees, dep) }
            val communaute = async(Dispatchers.IO) {
                if (!Signalements.configures) null
                else try {
                    Signalements.alertes(getApplication(), dep)
                } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                    null
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
            ecran = officiel.await().copy(alertes = communaute.await())
        }
    }

    /** Données publiées si une adresse est renseignée, sinon fichier Arcep en direct. */
    private fun lireOfficiel(donnees: String, dep: String): Ecran = try {
        if (donnees.isEmpty()) {
            Arcep.charger(getApplication(), dep)
        } else {
            val texte = Http.lire("$donnees/d/$dep.json")
            decoder(texte, horsLigne = false).also { depot.mettreEnCache(dep, texte) }
        }
    } catch (e: Exception) {
        depot.cache(dep)?.takeIf { donnees.isNotEmpty() }
            ?.let { runCatching { decoder(it, true) }.getOrNull() }
            ?: Ecran(erreur = "${e.javaClass.simpleName} : ${e.message}".take(160))
    }

    private fun decoder(texte: String, horsLigne: Boolean) = Ecran(
        etat = lireEtat(texte), sites = lireSites(texte),
        historique = lireHistorique(texte), horsLigne = horsLigne,
    )

    var messageSignalement by mutableStateOf("")
        private set
    var verification by mutableStateOf(false)
        private set

    fun effacerMessage() { messageSignalement = "" }

    /** Teste le téléphone avant d'accepter le signalement. */
    fun signaler(operateur: String, service: Service, type: String) {
        if (verification) return
        verification = true
        messageSignalement = "Vérification de votre connexion…"
        val dep = departement
        viewModelScope.launch {
            try {
                val c = withContext(Dispatchers.IO) { conditions(getApplication()) }
                val verdict = verifierSignalement(service, type, operateur, c)
                if (verdict is Verdict.Refuse) {
                    messageSignalement = "Signalement non envoyé. ${verdict.raison}"
                } else {
                    val confirme = verdict == Verdict.Confirme
                    depot.ajouterSignalement(operateur, service.code, dep, type,
                        if (confirme) "verifie" else "utilisateur")
                    Envoi.planifier(getApplication())
                    messageSignalement =
                        (if (confirme) "Problème confirmé par le test. "
                        else "Enregistré sans confirmation par le test. ") +
                            "Il partira dès qu'une connexion est disponible."
                }
            } finally {
                verification = false
            }
        }
    }

    fun tester() {
        if (testEnCours) return
        testEnCours = true
        viewModelScope.launch {
            try {
                val m = withContext(Dispatchers.IO) { mesurer(getApplication(), depot.urlDonnees.ifEmpty { null }) }
                mesure = m
                val quand = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date())
                val debit = m.debit?.let { " · %.1f Mbit/s".format(it) } ?: ""
                depot.noterTest("$quand · ${m.transport} · ${m.etat.libelle}$debit")
                tests = depot.historiqueTests()
            } finally {
                testEnCours = false
            }
        }
    }

    fun reglerSurveillance(active: Boolean) {
        depot.surveillance = active
        Surveillance.regler(getApplication(), active)
    }
}
