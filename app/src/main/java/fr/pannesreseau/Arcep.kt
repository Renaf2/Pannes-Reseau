package fr.pannesreseau

import android.content.Context
import fr.pannesreseau.core.OPERATEURS
import fr.pannesreseau.core.Ressource
import fr.pannesreseau.core.choisirRessource
import fr.pannesreseau.core.departementDe
import fr.pannesreseau.core.normaliserOperateur
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Lecture directe du fichier public de l'Arcep, sans aucun réglage.
 * Utilisée tant qu'aucune adresse de données publiées n'est renseignée.
 * Appels bloquants : à lancer hors du fil principal.
 */
object Arcep {
    private const val JEU = "https://www.data.gouv.fr/api/1/datasets/sites-indisponibles/"

    @Synchronized
    fun charger(context: Context, departement: String): Ecran {
        val dossier = context.filesDir
        val recent = dossier.listFiles { f -> f.name.startsWith("arcep-") }
            ?.maxByOrNull { it.lastModified() }
        if (recent != null && System.currentTimeMillis() - recent.lastModified() < 3 * 3_600_000) {
            runCatching { return lire(recent, departement, horsLigne = false) }
        }
        return try {
            val (url, jour) = derniereAdresse()
            val temporaire = File(dossier, "telechargement.tmp")
            temporaire.writeText(Http.lire(url))
            val ecran = lire(temporaire, departement, false, jour) // refusé si illisible
            val fichier = File(dossier, "arcep-$jour.geojson")
            dossier.listFiles { f -> f.name.startsWith("arcep-") }?.forEach { it.delete() }
            temporaire.renameTo(fichier)
            ecran
        } catch (e: Exception) {
            if (recent == null) throw e
            lire(recent, departement, horsLigne = true)
        }
    }

    private fun derniereAdresse(): Pair<String, String> {
        val a = JSONObject(Http.lire(JEU)).getJSONArray("resources")
        val ressources = List(a.length()) {
            val r = a.getJSONObject(it)
            Ressource(r.optString("title"), r.optString("url"), r.optString("format"),
                r.optString("last_modified"))
        }
        val (ressource, jour) = checkNotNull(choisirRessource(ressources)) {
            "aucun fichier daté dans le jeu Arcep"
        }
        return ressource.url to jour
    }

    private fun JSONObject.texte(cle: String) = if (isNull(cle)) "" else opt(cle).toString()

    private fun lire(
        fichier: File, departement: String, horsLigne: Boolean,
        jour: String = fichier.name.removePrefix("arcep-").removeSuffix(".geojson"),
    ): Ecran {
        val elements = JSONObject(fichier.readText()).getJSONArray("features")
        val sites = mutableListOf<Site>()
        val presents = mutableSetOf<String>()
        for (i in 0 until elements.length()) {
            val element = elements.getJSONObject(i)
            val p = element.getJSONObject("properties")
            val operateur = normaliserOperateur(p.texte("operateur"))
            if (operateur == "Autre") continue
            presents += operateur
            val dep = departementDe(p.texte("departement"), p.texte("code_insee"),
                p.texte("code_postal"))
            if (dep != departement) continue
            val coords = element.optJSONObject("geometry")?.optJSONArray("coordinates")
            fun etat(cle: String) = p.texte(cle).takeIf { it == "HS" || it == "OK" }
            sites += Site(
                operateur, p.texte("commune"),
                coords?.optDouble(1)?.takeUnless { it.isNaN() },
                coords?.optDouble(0)?.takeUnless { it.isNaN() },
                etat("voix"), etat("data"),
                p.texte("raison").ifEmpty { null }, p.texte("fin").ifEmpty { null },
            )
        }
        check(presents.isNotEmpty()) { "fichier Arcep sans opérateur reconnu" }
        val date = SimpleDateFormat("yyyyMMddHH", Locale.ROOT).parse("${jour}12")!!.time / 1000
        val aJour = System.currentTimeMillis() / 1000 - date < 2 * 86_400
        val resume = (OPERATEURS - "Autre").map { op ->
            ResumeOperateur(op, sites.count { it.operateur == op }, aJour && op in presents,
                date, "Arcep")
        }
        return Ecran(
            etat = EtatDepartement(date, resume, emptyList(), iodaDisponible = false),
            sites = sites.sortedBy { it.commune },
            horsLigne = horsLigne,
        )
    }
}
