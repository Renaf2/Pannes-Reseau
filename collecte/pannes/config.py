"""Réglages. Toute URL ou source se modifie ici ou par variable d'environnement."""
import os

OPERATEURS = ("Orange", "SFR", "Bouygues Telecom", "Free")

# Fichiers que les opérateurs publient chaque jour (URL relevées dans le dépôt Arcep historiquePannes)
FICHIERS_OPERATEURS = {
    "Free": "https://mobile.free.fr/account/antennes-relais-indisponibles.csv",
    "Orange": "https://couverture-mobile.orange.fr/mapV3/siteshs/data/"
              "Liste_des_antennes_provisoirement_hors_service.csv",
    "SFR": "https://static.s-sfr.fr/media/export-arcep/siteshorsservices.csv",
    "Bouygues Telecom": "https://www.bouyguestelecom.fr/static/com/assets/reseau/siteshs/"
                        "downloads/antennesindisponibles.csv",
}
# Secours : jeu de données Arcep (un fichier GeoJSON par jour)
ARCEP_API = "https://www.data.gouv.fr/api/1/datasets/sites-indisponibles/"

# IODA (Georgia Tech) : coupures larges détectées par réseau (AS). Pas de conditions publiées,
# données sous droit d'auteur : désactivable avec IODA=0.
IODA_API = "https://api.ioda.inetintel.cc.gatech.edu/v2"
IODA_ACTIF = os.environ.get("IODA", "1") == "1"
RESEAUX = {  # AS -> (opérateur, service)
    3215: ("Orange", "fixe"), 15557: ("SFR", "fixe"), 5410: ("Bouygues Telecom", "fixe"),
    12322: ("Free", "fixe"), 51207: ("Free", "mobile"),
}

USER_AGENT = os.environ.get("USER_AGENT", "PannesReseau/1.0")
PERIODE_SITES_S = 3 * 3600
PERIODE_IODA_S = 15 * 60
TAILLE_MAX = 20 * 1024 * 1024

