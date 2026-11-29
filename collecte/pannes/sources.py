"""Téléchargements et lecture des sources Arcep et IODA."""
import json
import re
import time
import urllib.parse
import urllib.request

from . import config, operateurs


def telecharger(url):
    req = urllib.request.Request(url, headers={"User-Agent": config.USER_AGENT})
    with urllib.request.urlopen(req, timeout=40) as rep:
        octets = rep.read(config.TAILLE_MAX + 1)
        if len(octets) > config.TAILLE_MAX:
            raise ValueError("fichier trop volumineux")
        if rep.length:  # connexion coupée avant la fin : liste partielle
            raise ValueError("téléchargement incomplet")
    return octets


def derniere_ressource_arcep(jeu):
    """Le jeu contient un fichier par jour : choisir le plus récent, d'après la date du nom."""
    candidats = []
    for r in jeu.get("resources", []):
        nom = f"{r.get('title', '')} {r.get('url', '')}"
        if "geojson" not in f"{r.get('format', '')} {nom}".lower():
            continue
        dates = re.findall(r"20\d\d-?[01]\d-?[0-3]\d", r.get("title") or "")
        dates = dates or re.findall(r"20\d\d-?[01]\d-?[0-3]\d", r.get("url") or "")
        jour = max((d.replace("-", "") for d in dates), default="")
        candidats.append((jour, r.get("last_modified") or r.get("created_at") or "", r["url"]))
    if not candidats:
        raise ValueError("aucun GeoJSON dans le jeu de données Arcep")
    jour, _, url = max(candidats)
    return url, jour


def lire_arcep(octets):
    sites = []
    for f in json.loads(octets, parse_constant=lambda _: None)["features"]:
        p = f.get("properties") or {}
        nom = str(p.get("operateur") or "")
        operateur = next((o for o in config.OPERATEURS if o.split()[0].lower() in nom.lower()), None)
        if not operateur:
            continue
        coords = (f.get("geometry") or {}).get("coordinates") or [None, None]
        cp = p.get("code_postal")
        if isinstance(cp, float):
            cp = int(cp)
        s = operateurs.site(operateur, {
            "cp": cp,
            **{k: p.get(k) for k in ("departement", "commune", "voix", "data", "raison",
                                     "detail", "debut", "fin", "voix2g", "voix3g",
                                     "voix4g", "data3g", "data4g", "data5g")},
            "insee": p.get("code_insee"), "lon": coords[0], "lat": coords[1],
        })
        if s:
            sites.append(s)
    return sites


def lire_ioda(octets, jusqua):
    """Événements de panne d'un ou plusieurs réseaux ; en cours s'il touche la fin de fenêtre."""
    enveloppe = json.loads(octets, parse_constant=lambda _: None)
    if enveloppe.get("error"):
        raise ValueError(str(enveloppe["error"]))
    evenements = []
    for e in enveloppe["data"]:
        entite = e.get("entity") or {}
        asn = int(entite.get("code", 0))
        if asn not in config.RESEAUX:
            continue
        operateur, service = config.RESEAUX[asn]
        evenements.append({
            "asn": asn, "operateur": operateur, "service": service,
            "debut": int(e["from"]), "fin": int(e["until"]), "signal": e.get("datasource"),
            "score": float(e.get("score") or 0), "en_cours": int(e["until"]) >= jusqua - 900,
        })
    return evenements


def evenements_ioda(maintenant=None):
    jusqua = int(maintenant or time.time())
    q = urllib.parse.urlencode({
        "entityType": "asn", "entityCode": ",".join(map(str, config.RESEAUX)),
        "from": jusqua - 86400, "until": jusqua, "format": "ioda",
    })
    return lire_ioda(telecharger(f"{config.IODA_API}/outages/events?{q}"), jusqua)
