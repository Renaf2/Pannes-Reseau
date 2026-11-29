package fr.pannesreseau.core

/** État du téléphone au moment où l'utilisateur signale. */
data class Conditions(
    val modeAvion: Boolean,
    val simPrete: Boolean,
    val donneesActives: Boolean,
    val operateurSim: String,
    val transport: String, // "mobile", "Wi-Fi", "VPN", "aucun", "autre"
    val etat: Etat,
    /** Aucun réseau alors que le téléphone devrait en avoir un. */
    val coupureTotale: Boolean,
)

sealed interface Verdict {
    data class Refuse(val raison: String) : Verdict
    data object Confirme : Verdict
    data object NonVerifie : Verdict
}

fun verifierSignalement(
    service: Service, type: String, operateur: String, c: Conditions,
): Verdict {
    if (service == Service.FIXE) {
        // L'opérateur du Wi-Fi est inconnu : un Wi-Fi qui marche ne contredit rien
        return if (c.transport == "Wi-Fi" && c.etat == Etat.PANNE) Verdict.Confirme
        else Verdict.NonVerifie
    }
    if (c.modeAvion) return Verdict.Refuse("Le mode avion est activé : désactivez-le.")
    if (!c.simPrete) return Verdict.Refuse("Aucune carte SIM prête à l'emploi.")
    if (!c.donneesActives) return Verdict.Refuse("Les données mobiles sont désactivées : activez-les.")
    if (operateur != "Autre" && c.operateurSim != "Autre" && operateur != c.operateurSim) {
        return Verdict.Refuse("Votre carte SIM est chez ${c.operateurSim}, pas chez $operateur.")
    }
    return when (c.transport) {
        "mobile" -> when {
            c.etat == Etat.PANNE -> Verdict.Confirme
            c.etat == Etat.LENT && type == "lenteur" -> Verdict.Confirme
            c.etat == Etat.OK && type == "coupure" -> Verdict.Refuse(
                "Votre connexion mobile fonctionne : le test ne montre pas de coupure.")
            else -> Verdict.NonVerifie
        }
        "aucun" -> if (c.coupureTotale) Verdict.Confirme else Verdict.NonVerifie
        else -> Verdict.NonVerifie // en Wi-Fi, les données mobiles ne sont pas testées
    }
}
