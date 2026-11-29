package fr.pannesreseau.core

val OPERATEURS = listOf("Orange", "SFR", "Bouygues Telecom", "Free", "Autre")

enum class Service(val code: String, val libelle: String) {
    MOBILE("mobile", "Mobile"),
    FIXE("fixe", "Internet fixe"),
}

enum class Etat(val libelle: String) {
    OK("Connexion normale"),
    LENT("Connexion lente ou instable"),
    PANNE("Pas d'accès à Internet"),
}

/** latences : une valeur en ms par essai, null si l'essai a échoué. */
fun diagnostiquer(latences: List<Long?>, seuilLentMs: Long = 800): Etat {
    val reussies = latences.filterNotNull()
    if (reussies.isEmpty()) return Etat.PANNE
    return if (reussies.size < latences.size || mediane(reussies)!! > seuilLentMs) Etat.LENT
    else Etat.OK
}

fun mediane(valeurs: List<Long>): Long? = valeurs.sorted().getOrNull(valeurs.size / 2)

/** Débit en mégabits par seconde. */
fun debitMbps(octets: Long, dureeMs: Long): Double? =
    if (octets <= 0 || dureeMs <= 0) null else octets * 8.0 / (dureeMs * 1000.0)

fun normaliserOperateur(nom: String): String {
    val n = nom.lowercase()
    return when {
        "orange" in n || "sosh" in n -> "Orange"
        "sfr" in n || "red by" in n -> "SFR"
        "bouyg" in n || "b&you" in n -> "Bouygues Telecom"
        "free" in n -> "Free"
        else -> "Autre"
    }
}

/** HTTPS obligatoire. */
fun adresseServeurValide(url: String): Boolean =
    url.matches(Regex("https://[A-Za-z0-9.-]+(:\\d{1,5})?(/[A-Za-z0-9._/-]*)?"))

enum class Suite { RETIRER, REESSAYER }

data class Recu(
    val operateur: String, val service: String, val appareil: String, val coupure: Boolean,
    /** Le téléphone a constaté lui-même le problème. */
    val confirme: Boolean = false,
)

data class Synthese(
    val operateur: String, val service: String, val appareils: Int,
    val coupures: Int, val niveau: String, val confirmes: Int,
)

/**
 * Compte des appareils distincts par opérateur et réseau. Sans aucune confirmation par un
 * téléphone, il faut 5 appareils pour une alerte, et elle ne devient jamais « majeure ».
 */
fun synthese(recus: List<Recu>): List<Synthese> =
    recus.groupBy { it.operateur to it.service }.map { (cle, liste) ->
        val appareils = liste.distinctBy { it.appareil }.size
        val confirmes = liste.filter { it.confirme }.distinctBy { it.appareil }.size
        Synthese(
            cle.first, cle.second, appareils,
            liste.filter { it.coupure }.distinctBy { it.appareil }.size,
            when {
                appareils >= 10 && confirmes >= 1 -> "majeure"
                appareils >= 5 || (appareils >= 3 && confirmes >= 1) -> "probable"
                else -> "isolee"
            },
            confirmes,
        )
    }.sortedByDescending { it.appareils }
