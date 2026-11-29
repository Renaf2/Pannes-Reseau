import calendar
import json
import logging
import time

from . import config, operateurs, sources

journal = logging.getLogger("collecte")


def collecter_sites(base, telecharger=sources.telecharger):
    """Fichier de chaque opérateur ; en cas d'échec, secours sur le fichier Arcep du jour."""
    arcep = None
    for nom, url in config.FICHIERS_OPERATEURS.items():
        try:
            sites = operateurs.lire(nom, telecharger(url))
            avant = next((s["nombre"] for s in base.sources() if s["nom"] == nom), 0) or 0
            if not sites and avant > 20:
                raise ValueError("fichier vide alors qu'il ne l'était pas : ignoré")
            base.remplacer_sites(nom, sites)
            base.noter_source(nom, origine="opérateur", nombre=len(sites))
            continue
        except Exception as e:  # une source défaillante ne doit pas arrêter les autres
            erreur = f"{type(e).__name__}: {e}"[:300]
            journal.warning("%s : %s", nom, erreur)
        try:
            if arcep is None:
                url_jour, jour = sources.derniere_ressource_arcep(
                    json.loads(telecharger(config.ARCEP_API)))
                if not jour:
                    raise ValueError("date du fichier Arcep inconnue")
                date_arcep = min(time.time(),
                                 calendar.timegm(time.strptime(jour, "%Y%m%d")) + 12 * 3600)
                if time.time() - date_arcep > 2 * 86400:
                    raise ValueError(f"fichier Arcep trop ancien ({jour})")
                arcep = sources.lire_arcep(telecharger(url_jour))
            sites = [s for s in arcep if s["operateur"] == nom]
            if not sites:
                raise ValueError("opérateur absent du fichier Arcep")
            dernier = next((s["dernier_succes"] for s in base.sources() if s["nom"] == nom), None)
            if dernier and dernier > date_arcep:
                raise ValueError("fichier Arcep plus ancien que les données déjà reçues")
            base.remplacer_sites(nom, sites, date_arcep)
            # la donnée porte la date du fichier, pas celle du téléchargement
            base.noter_source(nom, origine="Arcep", nombre=len(sites), maintenant=date_arcep)
        except Exception as e:
            base.noter_source(nom, erreur=f"{erreur} | secours Arcep : {e}"[:500])


def collecter_ioda(base, lire=sources.evenements_ioda):
    try:
        evenements = lire()
        base.ecrire_cache("ioda", {"lu": int(time.time()), "evenements": evenements})
        base.noter_source("IODA", origine="IODA", nombre=len(evenements))
    except Exception as e:
        base.noter_source("IODA", erreur=f"{type(e).__name__}: {e}"[:300])
