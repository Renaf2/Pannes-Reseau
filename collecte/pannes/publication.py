"""Écrit un fichier JSON statique par département, servi gratuitement par GitHub Pages."""
import json
import os
import time
from pathlib import Path

from . import config, geo

PERIME_S = 12 * 3600
IODA_PERIME_S = 3 * 3600
DEPARTEMENTS = [d for d in [f"{n:02d}" for n in range(1, 96)] + ["2A", "2B"]
                + [str(n) for n in range(971, 977)] if geo.valide(d) and d != "20"]


def etat(base, sites, maintenant):
    sources = {s["nom"]: s for s in base.sources()}
    cache = base.lire_cache("ioda") if config.IODA_ACTIF else None
    ioda_frais = bool(cache) and maintenant - cache["lu"] < IODA_PERIME_S
    resume = []
    for op in config.OPERATEURS:
        s = sources.get(op) or {}
        succes = s.get("dernier_succes")
        resume.append({
            "operateur": op,
            "sites_hs": sum(1 for x in sites if x["operateur"] == op),
            # inconnu n'est pas « zéro panne » : l'application doit le distinguer
            "donnees_a_jour": bool(succes) and maintenant - succes < PERIME_S,
            "maj": int(succes) if succes else None,
            "origine": s.get("origine"),
        })
    return {"genere": int(maintenant), "operateurs": resume,
            "reseaux_nationaux": [e for e in cache["evenements"] if e["en_cours"]]
            if ioda_frais else [],
            "ioda_disponible": ioda_frais}


def publier(base, sortie, maintenant=None):
    t = maintenant or time.time()
    dossier = Path(sortie)
    (dossier / "d").mkdir(parents=True, exist_ok=True)

    def ecrire(nom, objet):
        (dossier / nom).write_text(json.dumps(objet, ensure_ascii=False), encoding="utf-8")

    (dossier / "octets.bin").write_bytes(os.urandom(1_000_000))  # mesure de débit

    for dep in DEPARTEMENTS:
        sites = base.sites(dep)
        ecrire(f"d/{dep}.json", {"etat": etat(base, sites, t), "sites": sites,
                                 "jours": base.historique(dep, 14, t)})
    ecrire("sante.json", {"genere": int(t), "sources": base.sources()})
