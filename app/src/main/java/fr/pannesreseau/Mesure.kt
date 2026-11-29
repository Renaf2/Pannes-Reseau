package fr.pannesreseau

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import fr.pannesreseau.core.Conditions
import fr.pannesreseau.core.Etat
import fr.pannesreseau.core.debitMbps
import fr.pannesreseau.core.diagnostiquer
import fr.pannesreseau.core.mediane
import fr.pannesreseau.core.normaliserOperateur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class Mesure(
    val etat: Etat,
    val latenceMs: Long?,
    val debit: Double?,
    val transport: String,
    val operateurSim: String,
    val niveauSignal: Int?, // 0 (nul) à 4 (excellent)
)

private fun essai(url: String): Long? = runCatching {
    val debut = SystemClock.elapsedRealtime()
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 5_000
        c.readTimeout = 5_000
        c.useCaches = false
        c.instanceFollowRedirects = false // un portail captif ne compte pas
        check(c.responseCode == 204)
        SystemClock.elapsedRealtime() - debut
    } finally {
        c.disconnect()
    }
}.getOrNull()

fun transport(context: Context): String {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "aucun"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
        else -> "autre"
    }
}

/** Téléphonie de la carte SIM utilisée pour les données (téléphones double SIM). */
private fun telephonie(context: Context): TelephonyManager {
    val tel = context.getSystemService(TelephonyManager::class.java)
    val id = SubscriptionManager.getDefaultDataSubscriptionId()
    return if (id == SubscriptionManager.INVALID_SUBSCRIPTION_ID) tel
    else tel.createForSubscriptionId(id)
}

/**
 * Sans aucun réseau actif : vrai seulement si le téléphone devrait en avoir un.
 * Mode avion, données coupées, SIM absente ou restrictions d'économie : on ne conclut pas.
 */
fun coupureTotale(context: Context): Boolean {
    if (transport(context) != "aucun") return false
    val tel = telephonie(context)
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val avion = Settings.Global.getInt(
        context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    return !avion && tel.simState == TelephonyManager.SIM_STATE_READY && tel.isDataEnabled &&
        !context.getSystemService(PowerManager::class.java).isPowerSaveMode &&
        cm.restrictBackgroundStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
}

suspend fun conditions(context: Context): Conditions {
    val m = mesurer(context, serveurDebit = null)
    val tel = telephonie(context)
    return Conditions(
        modeAvion = Settings.Global.getInt(
            context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0,
        simPrete = tel.simState == TelephonyManager.SIM_STATE_READY,
        donneesActives = tel.isDataEnabled,
        operateurSim = m.operateurSim,
        transport = m.transport,
        etat = m.etat,
        coupureTotale = coupureTotale(context),
    )
}

/** serveurDebit : null pour ne pas mesurer le débit (test en arrière-plan). */
suspend fun mesurer(context: Context, serveurDebit: String?): Mesure = withContext(Dispatchers.IO) {
    // Deux hôtes différents : la panne d'un site n'est pas une panne du réseau
    val urls = listOf(
        "https://connectivitycheck.gstatic.com/generate_204",
        "https://cp.cloudflare.com/generate_204",
    )
    val latences = (urls + urls).map { essai(it) }
    val debit = serveurDebit?.let { serveur ->
        runCatching {
            val debut = SystemClock.elapsedRealtime()
            val octets = Http.telecharger("$serveur/octets.bin")
            debitMbps(octets, SystemClock.elapsedRealtime() - debut)
        }.getOrNull()
    }
    val tel = telephonie(context)
    Mesure(
        etat = diagnostiquer(latences),
        latenceMs = mediane(latences.filterNotNull()),
        debit = debit,
        transport = transport(context),
        operateurSim = normaliserOperateur(tel.simOperatorName.orEmpty()),
        niveauSignal = tel.signalStrength?.level,
    )
}
