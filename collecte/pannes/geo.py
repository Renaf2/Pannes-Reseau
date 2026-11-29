import re

DEPARTEMENT = re.compile(r"0[1-9]|1[0-9]|2[AB1-9]|[3-8][0-9]|9[0-5]|97[1-6]")


def valide(d):
    return isinstance(d, str) and bool(DEPARTEMENT.fullmatch(d))


def departement(dpt="", insee="", cp=""):
    """Déduit le département ; le code INSEE prime pour la Corse et l'outre-mer."""
    insee, cp, dpt = (str(v or "").strip().upper() for v in (insee, cp, dpt))
    if re.fullmatch(r"(\d{4,5}|2[AB]\d{3})", insee):
        insee = insee.zfill(5)
        d = insee[:3] if insee.startswith("97") else insee[:2]
        if valide(d):
            return d
    if dpt:
        d = dpt.split(".")[0].zfill(2)
        if valide(d):
            return d
    if re.fullmatch(r"\d{4,5}", cp):
        cp = cp.zfill(5)
        if cp.startswith("97"):
            d = cp[:3]
        elif cp.startswith("20"):  # codes postaux corses
            d = "2A" if cp < "20200" else "2B"
        else:
            d = cp[:2]
        if valide(d):
            return d
    return None
