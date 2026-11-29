package fr.pannesreseau

import android.content.Context
import androidx.work.*
import fr.pannesreseau.core.DEPARTEMENTS
import fr.pannesreseau.core.Etat
import fr.pannesreseau.core.Service
import fr.pannesreseau.core.Suite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Envoie la file d'attente dès qu'un réseau est disponible. */
class Envoi(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val depot = Depot(applicationContext)
        if (!Signalements.configures) return@withContext Result.success()
        var aReessayer = false
        for (s in depot.file()) {
            val id = s.getString("id")
            if (s.optLong("fin", s.getLong("observe")) < System.currentTimeMillis() / 1000 - 86_000) {
                depot.retirer(id) // trop ancien
                continue
            }
            if (Signalements.envoyer(applicationContext, s) == Suite.RETIRER) depot.retirer(id)
            else aReessayer = true
        }
        if (aReessayer) Result.retry() else Result.success()
    }

    companion object {
        fun planifier(context: Context) {
            val travail = OneTimeWorkRequestBuilder<Envoi>()
                .setConstraints(Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("envoi", ExistingWorkPolicy.REPLACE, travail)
        }
    }
}

/**
 * Teste les données mobiles environ toutes les 15 minutes. Une coupure est signalée
 * au retour du réseau, datée de sa première observation. Le Wi-Fi est ignoré.
 */
class Surveillance(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val depot = Depot(applicationContext)
        val departement = depot.departement
        if (departement !in DEPARTEMENTS) return Result.success()
        val reseau = transport(applicationContext)
        // Coupure totale (plus aucun réseau) ou réseau mobile présent sans Internet
        val totale = coupureTotale(applicationContext)
        if (reseau != "mobile" && !totale) return Result.success()

        val m = mesurer(applicationContext, serveurDebit = null)
        val maintenant = System.currentTimeMillis() / 1000
        var enCours = depot.coupure?.split('|')

        // Pas revue depuis longtemps (Wi-Fi, téléphone éteint) : on la clôt à sa dernière observation
        val ancienne = enCours
        if (ancienne != null && maintenant - ancienne[3].toLong() > 45 * 60) {
            signalerCoupure(depot, ancienne, ancienne[3].toLong())
            enCours = null
        }

        if (m.etat == Etat.PANNE) {
            val debut = enCours?.get(2) ?: maintenant.toString()
            depot.coupure = "${m.operateurSim}|$departement|$debut|$maintenant"
        } else if (reseau == "mobile") {
            enCours?.let { signalerCoupure(depot, it, maintenant) }
            depot.coupure = null
        }
        return Result.success()
    }

    /** champs : opérateur, département, début, dernière observation. */
    private fun signalerCoupure(depot: Depot, champs: List<String>, fin: Long) {
        depot.ajouterSignalement(champs[0], Service.MOBILE.code, champs[1], "coupure",
            "test_auto", champs[2].toLong(), fin)
        depot.coupure = null
        Envoi.planifier(applicationContext)
    }

    companion object {
        fun regler(context: Context, active: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (active) {
                wm.enqueueUniquePeriodicWork(
                    "surveillance", ExistingPeriodicWorkPolicy.UPDATE,
                    PeriodicWorkRequestBuilder<Surveillance>(15, TimeUnit.MINUTES).build(),
                )
            } else {
                wm.cancelUniqueWork("surveillance")
                Depot(context).coupure = null
            }
        }
    }
}
