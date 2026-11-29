package fr.pannesreseau.core

// Règles de lecture du jeu Arcep « Sites indisponibles » (mêmes règles que collecte/pannes).

data class Ressource(val titre: String, val url: String, val format: String, val modifie: String)

/** Renvoie la ressource GeoJSON la plus récente et son jour (aaaammjj). */
fun choisirRessource(ressources: List<Ressource>): Pair<Ressource, String>? {
    val date = Regex("20\\d\\d-?[01]\\d-?[0-3]\\d")
    fun jour(r: Ressource) = (date.find(r.titre) ?: date.find(r.url))?.value?.replace("-", "")
    return ressources
        .filter { "geojson" in "${it.format} ${it.titre} ${it.url}".lowercase() }
        .mapNotNull { r -> jour(r)?.let { r to it } }
        .maxWithOrNull(compareBy<Pair<Ressource, String>> { it.second }.thenBy { it.first.modifie })
}

/** Le code INSEE prime (Corse, outre-mer), puis le département, puis le code postal. */
fun departementDe(departement: String, insee: String, codePostal: String): String? {
    val i = insee.trim().uppercase()
    if (i.matches(Regex("\\d{4,5}|2[AB]\\d{3}"))) {
        val c = i.padStart(5, '0')
        val d = if (c.startsWith("97")) c.take(3) else c.take(2)
        if (d in DEPARTEMENTS) return d
    }
    val d = departement.trim().uppercase().substringBefore('.')
    if (d.isNotEmpty() && d.padStart(2, '0') in DEPARTEMENTS) return d.padStart(2, '0')
    val cp = codePostal.trim().substringBefore('.')
    if (cp.matches(Regex("\\d{4,5}"))) {
        val c = cp.padStart(5, '0')
        val deduit = when {
            c.startsWith("97") -> c.take(3)
            c.startsWith("20") -> if (c < "20200") "2A" else "2B"
            else -> c.take(2)
        }
        if (deduit in DEPARTEMENTS) return deduit
    }
    return null
}

/** « 2026-11-21 14:00 » devient « 21/11/2026 » ; un autre format est laissé tel quel. */
fun dateFrancaise(texte: String): String {
    val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(texte) ?: return texte
    val (a, mois, j) = m.destructured
    return "$j/$mois/$a"
}

/** aujourdhui au format aaaa-mm-jj. */
fun retablissement(fin: String, aujourdhui: String): String {
    val depasse = Regex("^\\d{4}-\\d{2}-\\d{2}").find(fin)?.value?.let { it < aujourdhui } == true
    return if (depasse) "Rétablissement annoncé le ${dateFrancaise(fin)} (date dépassée)"
    else "Rétablissement prévu : ${dateFrancaise(fin)}"
}
