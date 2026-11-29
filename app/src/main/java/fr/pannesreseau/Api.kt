package fr.pannesreseau

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ResumeOperateur(
    val operateur: String, val sitesHs: Int, val aJour: Boolean,
    val maj: Long?, val origine: String?,
)
data class Alerte(
    val operateur: String, val service: String, val appareils: Int,
    val coupures: Int, val niveau: String, val confirmes: Int,
)
data class EvenementReseau(val operateur: String, val service: String, val debut: Long)
data class EtatDepartement(
    val genere: Long,
    val operateurs: List<ResumeOperateur>,
    val reseaux: List<EvenementReseau>,
    val iodaDisponible: Boolean,
)
data class Site(
    val operateur: String, val commune: String, val lat: Double?, val lon: Double?,
    val voix: String?, val data: String?, val raison: String?, val finPrevue: String?,
)
data class Jour(val jour: String, val sites: Map<String, Int>, val releves: Int)

private fun <T> JSONArray.liste(f: (JSONObject) -> T): List<T> =
    List(length()) { f(getJSONObject(it)) }

private fun JSONObject.texte(cle: String): String? = if (isNull(cle)) null else optString(cle)
private fun JSONObject.reel(cle: String): Double? = if (isNull(cle)) null else optDouble(cle)

fun lireEtat(json: String): EtatDepartement {
    val o = JSONObject(json).getJSONObject("etat")
    return EtatDepartement(
        genere = o.getLong("genere"),
        operateurs = o.getJSONArray("operateurs").liste {
            ResumeOperateur(
                it.getString("operateur"), it.getInt("sites_hs"),
                it.getBoolean("donnees_a_jour") &&
                    System.currentTimeMillis() / 1000 - o.getLong("genere") < 12 * 3600,
                if (it.isNull("maj")) null else it.getLong("maj"), it.texte("origine"),
            )
        },
        reseaux = o.getJSONArray("reseaux_nationaux").liste {
            EvenementReseau(it.getString("operateur"), it.getString("service"), it.getLong("debut"))
        },
        iodaDisponible = o.getBoolean("ioda_disponible") &&
            System.currentTimeMillis() / 1000 - o.getLong("genere") < 3 * 3600,
    )
}

fun lireSites(json: String): List<Site> = JSONObject(json).getJSONArray("sites").liste {
    Site(it.getString("operateur"), it.getString("commune"), it.reel("lat"), it.reel("lon"),
        it.texte("voix"), it.texte("data"), it.texte("raison"), it.texte("fin_prevue"))
}

fun lireHistorique(json: String): List<Jour> = JSONObject(json).getJSONArray("jours").liste {
    val s = it.getJSONObject("sites")
    Jour(it.getString("jour"), s.keys().asSequence().associateWith { k -> s.getInt(k) },
        it.getJSONArray("releves").length())
}

/** Appels bloquants : à lancer hors du fil principal. */
object Http {
    private fun ouvrir(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        useCaches = false
    }

    fun lire(url: String): String {
        val c = ouvrir(url)
        try {
            check(c.responseCode == 200) { "Erreur HTTP ${c.responseCode}" }
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Nombre d'octets reçus. */
    fun telecharger(url: String): Long {
        val c = ouvrir(url)
        try {
            check(c.responseCode == 200)
            val tampon = ByteArray(16_384)
            var total = 0L
            c.inputStream.use { flux ->
                while (true) {
                    val n = flux.read(tampon)
                    if (n < 0) break
                    total += n
                }
            }
            return total
        } finally {
            c.disconnect()
        }
    }
}
