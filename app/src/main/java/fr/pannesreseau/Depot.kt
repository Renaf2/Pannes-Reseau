package fr.pannesreseau

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Réglages, cache hors ligne et file d'attente des signalements. */
class Depot(context: Context) {
    private val p = context.applicationContext
        .getSharedPreferences("pannes", Context.MODE_PRIVATE)

    var departement: String
        get() = p.getString("departement", "") ?: ""
        set(v) = p.edit().putString("departement", v).apply()

    /** Adresse GitHub Pages des données officielles. */
    var urlDonnees: String
        get() = p.getString("donnees", null) ?: BuildConfig.URL_DONNEES
        set(v) = p.edit().putString("donnees", v.trimEnd('/')).apply()

    var surveillance: Boolean
        get() = p.getBoolean("surveillance", false)
        set(v) = p.edit().putBoolean("surveillance", v).apply()

    /** Coupure mobile en cours, pas encore signalée : « opérateur|département|début|dernière observation ». */
    var coupure: String?
        get() = p.getString("coupure", null)
        set(v) = p.edit().putString("coupure", v).apply()

    /** Identifiant aléatoire propre à l'installation, sans lien avec le téléphone. */
    val appareil: String
        get() = synchronized(VERROU) {
            p.getString("appareil", null) ?: UUID.randomUUID().toString()
                .also { p.edit().putString("appareil", it).commit() }
        }

    fun cache(cle: String): String? = p.getString("cache:$cle", null)
    fun mettreEnCache(cle: String, json: String) =
        p.edit().putString("cache:$cle", json).apply()

    fun ajouterSignalement(
        operateur: String, service: String, departement: String, type: String,
        source: String, observe: Long = System.currentTimeMillis() / 1000, fin: Long? = null,
    ) = synchronized(VERROU) {
        val s = JSONObject()
            .put("id", UUID.randomUUID().toString()).put("appareil", appareil)
            .put("operateur", operateur).put("service", service)
            .put("departement", departement).put("type", type)
            .put("source", source).put("observe", observe)
        if (fin != null) s.put("fin", fin)
        ecrireFile(file() + s)
    }

    fun file(): List<JSONObject> = synchronized(VERROU) {
        val a = JSONArray(p.getString("file", "[]"))
        List(a.length()) { a.getJSONObject(it) }
    }

    fun retirer(id: String) = synchronized(VERROU) {
        ecrireFile(file().filter { it.getString("id") != id })
    }

    private fun ecrireFile(liste: List<JSONObject>) {
        p.edit().putString("file", JSONArray(liste.takeLast(50)).toString()).commit()
    }

    fun historiqueTests(): List<String> =
        p.getString("tests", "")!!.split('\n').filter { it.isNotEmpty() }

    fun noterTest(ligne: String) =
        p.edit().putString("tests", (listOf(ligne) + historiqueTests()).take(20)
            .joinToString("\n")).apply()

    private companion object { val VERROU = Any() }
}
