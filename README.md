# Pannes Réseau — sans serveur à louer

| Rôle | Hébergement gratuit |
|---|---|
| Données officielles (antennes, IODA) | GitHub Actions + GitHub Pages, **dépôt public** |
| Signalements des utilisateurs | Firebase, offre gratuite Spark (facultatif) |

Il faut un compte GitHub et un compte Firebase. Restez sur l'offre Spark : aucune carte bancaire à ajouter
au projet.

## Sans configuration
Tant qu'aucune adresse de données n'est renseignée, l'application lit directement le fichier Arcep du jour
(sans historique ni IODA). Cette lecture directe n'a pas été testée sur les données réelles.

## 1. Données officielles (GitHub)
1. Créer un dépôt **public** et y pousser ce dossier (y compris `.github`).
2. Settings → Pages → Source : **GitHub Actions**.
3. Actions → **Vérifier les sources** → Run workflow. Lire le journal : pour chaque source, OK ou ÉCHEC.
4. Actions → **Publier les données** → Run workflow.
5. Adresse des données : `https://VOTRE-NOM.github.io/VOTRE-DEPOT`
   (`sante.json` à cette adresse montre l'état des sources).

## 2. Signalements (Firebase)
Dans la console Firebase, sur un projet en offre Spark :
1. Ajouter une application **Android**, nom de paquet `fr.pannesreseau`
   (`google-services.json` n'est pas nécessaire).
2. Authentication → Méthode de connexion → activer **Anonyme**.
3. Firestore Database → Créer une base, mode **production**, région européenne.
4. Firestore → Règles : coller `firebase/firestore.rules` puis publier.
5. Firestore → Index → composite : collection `signalements`, `departement` croissant,
   `recu` décroissant.
   (Ou, avec Node : `cd firebase && npx firebase-tools deploy --only firestore --project VOTRE-ID`.)
6. Paramètres du projet : copier dans `gradle.properties` l'ID du projet (`FIREBASE_PROJET`),
   l'ID de l'application (`FIREBASE_APP_ID`) et la clé d'API Web (`FIREBASE_CLE_API`).
   Si la clé est absente, elle apparaît après l'activation d'Authentication.

Ces trois valeurs se retrouvent dans l'APK : la protection repose sur les règles Firestore.

## 3. Application
- Actions → **Construire** produit l'APK (artefact `PannesReseau-debug`), ou ouvrir dans Android Studio.
- Renseigner `URL_DONNEES` et les valeurs Firebase dans `gradle.properties` **avant** de construire.

## Limites du gratuit (relevées le 28/11/2026)
- Firestore : 50 000 lectures, 20 000 écritures par jour, 1 Gio, 10 Gio sortants par mois.
  Chaque consultation lit jusqu'à 200 documents : 250 consultations peuvent épuiser le quota
  d'une journée chargée. À surveiller dès que l'audience grandit.
- La suppression automatique (TTL) exige la facturation : les anciens signalements restent.
  Les supprimer à la main dans la console (au moins chaque mois).
- GitHub désactive les tâches planifiées d'un dépôt public après 60 jours sans activité :
  les réactiver dans l'onglet Actions.
- Les tâches planifiées GitHub peuvent être retardées : ce n'est pas du temps réel.
- L'historique est conservé dans le cache GitHub Actions, qui peut être perdu.
- Dépôt public : le code est visible de tous. Ne jamais y mettre de clé de compte de service.

## Sources et droits
CSV d'Orange, SFR, Bouygues, Free ; Arcep « Sites indisponibles » (Licence Ouverte) en secours ;
IODA, © Georgia Tech, sans conditions publiées (mettre `IODA=0` pour l'exclure).
Les CSV des opérateurs sont publics mais leur droit de rediffusion n'a pas été établi :
à vérifier, d'autant que cette solution les republie.

## État de vérification
- `collecte` (`python3 -m unittest`) et `core` : testés.
- Lecture Free testée sur un fichier réel de 2020 ; Orange, SFR, Bouygues sur jeux synthétiques.
- Jamais testés : sources en direct, workflows GitHub, règles et index Firebase.
- **Module `app` jamais compilé** (pas de SDK Android).

## Faux signalements
Avant d'accepter un signalement mobile, le téléphone est contrôlé : refus en mode avion, sans SIM,
données désactivées, autre opérateur que la SIM, ou coupure déclarée alors que le test réussit.
Une alerte demande 3 appareils dont 1 confirmé, ou 5 sans confirmation ; « majeure » exige 10 appareils
dont 1 confirmé. Ces contrôles ont lieu dans l'application : une application modifiée peut les contourner.
Une zone blanche ou un sous-sol ressemblent aussi à une panne.

## Limites de l'application
- Signalements anonymes : un acteur créant beaucoup de comptes anonymes peut fausser les alertes
  (plus de contrôle par adresse IP). Avant une large diffusion : activer **App Check**.
- Les utilisateurs connectés peuvent lire les signalements, dont l'identifiant anonyme et le
  département : à mentionner dans la politique de confidentialité.
- Les alertes portent sur l'heure de réception : une longue coupure apparaît après le retour du réseau.
- La surveillance dépend d'Android et du département choisi à la main.
- Avant le Play Store : politique de confidentialité (RGPD), formulaire « Sécurité des données », signature.
  Le Play Store lui-même demande des frais d'inscription : l'APK peut aussi être installé directement.
