package fr.pannesreseau

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import fr.pannesreseau.core.Recu
import fr.pannesreseau.core.Suite
import fr.pannesreseau.core.synthese
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Date

/** Signalements partagés dans Firestore, avec authentification anonyme. */
object Signalements {
    val configures: Boolean
        get() = BuildConfig.FIREBASE_PROJET.isNotEmpty() &&
            BuildConfig.FIREBASE_APP_ID.isNotEmpty() && BuildConfig.FIREBASE_CLE_API.isNotEmpty()

    private var base: FirebaseFirestore? = null

    @Synchronized
    private fun base(context: Context): FirebaseFirestore {
        base?.let { return it }
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context.applicationContext,
                FirebaseOptions.Builder()
                    .setProjectId(BuildConfig.FIREBASE_PROJET)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_CLE_API)
                    .build(),
            )
        }
        return FirebaseFirestore.getInstance().also {
            // Pas de cache d'écriture : la file d'attente de l'application s'en charge
            it.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
            base = it
        }
    }

    private suspend fun identifiant(): String {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user!!.uid
    }

    suspend fun envoyer(context: Context, s: JSONObject): Suite = try {
        withTimeout(20_000) {
            val db = base(context)
            val operateur = s.getString("operateur")
            val service = s.getString("service")
            db.collection("signalements")
                .document("${identifiant()}_${operateur}_$service")
                .set(
                    mapOf(
                        "operateur" to operateur,
                        "service" to service,
                        "departement" to s.getString("departement"),
                        "type" to s.getString("type"),
                        "source" to s.getString("source"),
                        "observe" to Timestamp(Date(s.getLong("observe") * 1000)),
                        "recu" to FieldValue.serverTimestamp(),
                    )
                ).await()
        }
        Suite.RETIRER
    } catch (e: FirebaseFirestoreException) {
        // refusé par les règles (doublon récent ou valeur invalide) : inutile d'insister
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) Suite.RETIRER
        else Suite.REESSAYER
    } catch (e: Exception) {
        Suite.REESSAYER
    }

    /** Signalements reçus depuis une heure dans le département. */
    suspend fun alertes(context: Context, departement: String): List<Alerte> =
        withTimeout(15_000) {
            val db = base(context)
            identifiant()
            val depuis = Timestamp(Date(System.currentTimeMillis() - 3_600_000))
            val documents = db.collection("signalements")
                .whereEqualTo("departement", departement)
                .whereGreaterThan("recu", depuis)
                .orderBy("recu", Query.Direction.DESCENDING)
                .limit(200)
                .get(Source.SERVER).await()
            synthese(documents.map {
                Recu(it.getString("operateur").orEmpty(), it.getString("service").orEmpty(),
                    it.id.substringBefore('_'), it.getString("type") == "coupure",
                    it.getString("source") != "utilisateur")
            }).map { Alerte(it.operateur, it.service, it.appareils, it.coupures, it.niveau, it.confirmes) }
        }
}
