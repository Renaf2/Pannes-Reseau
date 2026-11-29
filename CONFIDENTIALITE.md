# Confidentialité — Pannes réseau (bêta)

Application indépendante, sans publicité ni mesure d'audience ajoutée par ses auteurs.
Elle ne demande ni compte, ni nom, ni numéro de téléphone, ni position GPS.

## Ce qui est enregistré quand vous signalez un problème
Le signalement est stocké dans Google Firebase (Firestore) et contient : l'opérateur, le réseau
(mobile ou fixe), le département choisi, le type de problème, s'il a été confirmé par le test, les dates
d'observation et de réception, et un identifiant anonyme propre à l'installation.

La surveillance automatique, désactivée par défaut, envoie les mêmes informations sans autre action de
votre part lorsqu'elle détecte une coupure mobile.

Les autres utilisateurs de l'application peuvent lire les signalements récents de leur département.
Une personne techniquement avertie peut aussi lire ces données, y compris l'identifiant anonyme.

## Durée de conservation
L'application n'affiche que la dernière heure. Les signalements ne sont **pas** effacés automatiquement :
ils sont supprimés à la main par le responsable du projet, au moins une fois par mois.

## Services contactés
Ces services reçoivent votre adresse IP, comme tout site web :
- Google Firebase (signalements et identifiant anonyme) ;
- data.gouv.fr (antennes en panne, données de l'Arcep) ;
- OpenStreetMap (carte) ;
- Google et Cloudflare (adresses utilisées pour tester la connexion).

Si une adresse de données publiées est configurée, le serveur correspondant (GitHub Pages) est aussi contacté.

Ce qui reste sur le téléphone (département, historique des tests, réglages) est effacé en désinstallant
l'application.

## Vos demandes
Pour toute question ou demande de suppression, ouvrez un ticket dans l'onglet « Issues » de ce dépôt.
N'y publiez aucune information personnelle.
