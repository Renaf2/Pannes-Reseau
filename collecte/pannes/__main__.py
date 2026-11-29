"""python -m pannes publier [dossier] : collecte puis écrit les fichiers JSON
python -m pannes verifier          : teste chaque source réelle"""
import json
import logging
import os
import sys
from collections import Counter
from pathlib import Path

from . import collecte, config, operateurs, publication, sources, stockage


def verifier():
    echecs = 0

    def essai(nom, action):
        nonlocal echecs
        try:
            print(f"OK    {nom} : {action()}")
        except Exception as e:
            echecs += 1
            print(f"ÉCHEC {nom} : {type(e).__name__}: {e}")

    def operateur(nom, url):
        liste = operateurs.lire(nom, sources.telecharger(url))
        deps = Counter(s["departement"] for s in liste)
        sans = sum(1 for s in liste if s["lat"] is None)
        return (f"{len(liste)} sites, {len(deps)} départements, {sans} sans coordonnées\n"
                f"      exemple : {liste[0] if liste else '—'}")

    def arcep():
        url, jour = sources.derniere_ressource_arcep(
            json.loads(sources.telecharger(config.ARCEP_API)))
        return f"{len(sources.lire_arcep(sources.telecharger(url)))} sites, fichier du {jour or '?'}"

    for nom, url in config.FICHIERS_OPERATEURS.items():
        essai(nom, lambda: operateur(nom, url))
    essai("Arcep (secours)", arcep)
    essai("IODA", lambda: f"{len(sources.evenements_ioda())} événement(s) sur 24 h")
    return 1 if echecs else 0


def main():
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(name)s %(message)s")
    commande = sys.argv[1] if len(sys.argv) > 1 else ""
    if commande == "verifier":
        sys.exit(verifier())
    if commande != "publier":
        sys.exit(__doc__)
    dossier = Path(os.environ.get("DOSSIER", "donnees"))
    dossier.mkdir(parents=True, exist_ok=True)
    base = stockage.Base(str(dossier / "pannes.db"))
    collecte.collecter_sites(base)
    if config.IODA_ACTIF:
        collecte.collecter_ioda(base)
    base.purger()
    publication.publier(base, sys.argv[2] if len(sys.argv) > 2 else "site")
    for s in base.sources():
        print(s["nom"], "->", s["erreur"] or f"{s['nombre']} ({s['origine']})")


if __name__ == "__main__":
    main()
