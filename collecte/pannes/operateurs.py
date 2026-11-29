"""Lecture tolérante des CSV publiés par les opérateurs.

Les formats diffèrent (séparateur, encodage, lignes avant l'en-tête, notes en fin de fichier)
et peuvent changer : l'en-tête est recherché, les colonnes sont reconnues par leur nom."""
import csv
import io
import re
import unicodedata

from . import geo


class FormatInconnu(ValueError):
    pass


def _norm(texte):
    t = unicodedata.normalize("NFKD", texte or "")
    t = "".join(c for c in t if not unicodedata.combining(c))
    return " ".join(t.lower().replace("’", "'").split()).strip('" ')


_VOIX = "date et heure debut panne ou maintenance antenne-relais pour le service voix / sms"
_DATA = "date et heure debut panne ou maintenance antenne-relais pour le service de donnees"
ALIAS = {
    "departement": ("departement", "dpt"),
    "cp": ("cp", "code postal", "code_postal"),
    "insee": ("code insee", "code_insee", "code_insee_commune"),
    "commune": ("commune", "localite"),
    "lat": ("latitude", "lat", "x_wgs84_gps"),
    "lon": ("longitude", "lon", "long", "y_wgs84_gps"),
    "voix": ("voix", "voix/sms"),
    "data": ("data", "internet mobile"),
    "voix2g": ("2gvoix", "service voix / sms 2g"),
    "voix3g": ("3gvoix", "service voix / sms 3g"),
    "voix4g": ("4gvoix", "service voix / sms 4g"),
    "data3g": ("3gdata", "service de donnees 3g"),
    "data4g": ("4gdata", "service de donnees 4g"),
    "data5g": ("5gdata", "service de donnees 5g"),
    "debut": ("debut", _VOIX),
    "debut2": (_DATA,),
    "fin": ("fin", "fin_prev", "date de retablissement prevue pour le service voix / sms"),
    "fin2": ("date de retablissement prevue pour le service de donnees",),
    "raison": ("raison",),
    "detail": ("detail",),
    "code": ("code si", "code_site"),
}
_CHAMP = {alias: champ for champ, noms in ALIAS.items() for alias in noms}


def decoder(octets):
    try:
        return octets.decode("utf-8-sig")
    except UnicodeDecodeError:
        return octets.decode("cp1250", errors="replace")


def _entete(lignes):
    for i, ligne in enumerate(lignes[:30]):
        for sep in (";", ",", "\t"):
            noms = [_norm(c) for c in next(csv.reader([ligne], delimiter=sep), [])]
            champs = [_CHAMP.get(n) for n in noms]
            if "commune" in champs and len([c for c in champs if c]) >= 3:
                return i, sep, champs
    raise FormatInconnu("en-tête introuvable")


def etat(*valeurs):
    v = {str(x or "").strip().upper() for x in valeurs}
    return "HS" if "HS" in v else "OK" if "OK" in v else None


def date_iso(texte):
    m = re.match(r"(\d{2})/(\d{2})/(\d{4})(?:\s+(\d{2}:\d{2}))?", texte or "")
    if not m:
        return (texte or "").strip() or None
    j, mois, a, heure = m.groups()
    return f"{a}-{mois}-{j}" + (f" {heure}" if heure else "")


def coordonnees(lat, lon):
    try:
        la, lo = float(str(lat).replace(",", ".")), float(str(lon).replace(",", "."))
    except ValueError:
        return None, None
    if -6 <= la <= 10 and 41 <= lo <= 52:  # colonnes inversées (métropole)
        la, lo = lo, la
    if not (-90 <= la <= 90 and -180 <= lo <= 180) or (la == 0 and lo == 0):
        return None, None
    return la, lo


def site(operateur, r):
    """Normalise un enregistrement (CSV ou GeoJSON) ; None s'il est inexploitable."""
    dep = geo.departement(r.get("departement"), r.get("insee"), r.get("cp"))
    commune = str(r.get("commune") or "").strip()
    if not dep or not commune:
        return None
    lat, lon = coordonnees(r.get("lat"), r.get("lon"))
    raison = str(r.get("raison") or "").strip().upper()
    return {
        "operateur": operateur, "departement": dep, "commune": commune,
        "code": str(r.get("code") or "").strip(), "lat": lat, "lon": lon,
        "voix": etat(r.get("voix")) or etat(r.get("voix2g"), r.get("voix3g"), r.get("voix4g")),
        "data": etat(r.get("data")) or etat(r.get("data3g"), r.get("data4g"), r.get("data5g")),
        "raison": raison if raison in ("INT", "MAINT") else None,
        "detail": str(r.get("detail") or "").strip()[:300] or None,
        "debut": date_iso(r.get("debut") or r.get("debut2")),
        "fin_prevue": date_iso(r.get("fin") or r.get("fin2")),
    }


def lire(operateur, octets):
    lignes = decoder(octets).splitlines()
    i, sep, champs = _entete(lignes)
    sites, rejets = [], 0
    for valeurs in csv.reader(io.StringIO("\n".join(lignes[i + 1:])), delimiter=sep):
        if not any(v.strip() for v in valeurs):
            continue
        r = {c: v.strip() for c, v in zip(champs, valeurs) if c and v.strip()}
        s = site(operateur, r)
        if s:
            sites.append(s)
        else:
            rejets += 1
    if rejets > max(15, len(sites)):
        raise FormatInconnu(f"{rejets} lignes illisibles pour {len(sites)} lisibles")
    return sites
