"""SQLite : épisodes de panne des sites (historique), état des sources."""
import json
import sqlite3
import time
import unicodedata

SCHEMA = """
CREATE TABLE IF NOT EXISTS episodes (
  cle TEXT NOT NULL, operateur TEXT NOT NULL, departement TEXT NOT NULL,
  donnees TEXT NOT NULL, premier_vu REAL NOT NULL, dernier_vu REAL NOT NULL, termine REAL);
CREATE UNIQUE INDEX IF NOT EXISTS ouvert ON episodes(cle) WHERE termine IS NULL;
CREATE INDEX IF NOT EXISTS par_dep ON episodes(departement, termine);
CREATE TABLE IF NOT EXISTS releves (
  operateur TEXT NOT NULL, jour INTEGER NOT NULL, PRIMARY KEY (operateur, jour));
CREATE TABLE IF NOT EXISTS sources (
  nom TEXT PRIMARY KEY, dernier_essai REAL, dernier_succes REAL, erreur TEXT,
  origine TEXT, nombre INTEGER);
CREATE TABLE IF NOT EXISTS cache (nom TEXT PRIMARY KEY, valeur TEXT);
"""


def cle_site(operateur, s):
    """Identique que le site vienne de l'opérateur ou du fichier Arcep (qui n'a pas de code)."""
    commune = unicodedata.normalize("NFKD", s["commune"]).encode("ascii", "ignore").decode()
    commune = " ".join(commune.upper().replace("-", " ").split())
    if s["lat"] is None:
        lieu = s["code"]
    else:
        lieu = f"{s['lat']:.3f}|{s['lon']:.3f}"
    return f"{operateur}|{s['departement']}|{commune}|{lieu}"


class Base:
    def __init__(self, chemin):
        self.chemin = chemin
        with self.connexion() as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.executescript(SCHEMA)

    def connexion(self):
        db = sqlite3.connect(self.chemin, timeout=15, factory=_Connexion)
        db.row_factory = sqlite3.Row
        return db

    # --- sites ---
    def remplacer_sites(self, operateur, sites, maintenant=None):
        """Ouvre, prolonge ou clôt les épisodes d'après la liste complète d'un opérateur."""
        t = maintenant or time.time()
        presents = {}
        for s in sites:
            presents[cle_site(operateur, s)] = s
        with self.connexion() as db:
            ouverts = {r["cle"] for r in db.execute(
                "SELECT cle FROM episodes WHERE operateur=? AND termine IS NULL", (operateur,))}
            db.execute("INSERT OR IGNORE INTO releves VALUES (?,?)", (operateur, int(t // 86400)))
            for cle, s in presents.items():
                if cle in ouverts:
                    db.execute("UPDATE episodes SET donnees=?, dernier_vu=? "
                               "WHERE cle=? AND termine IS NULL", (json.dumps(s), t, cle))
                else:
                    db.execute("INSERT INTO episodes VALUES (?,?,?,?,?,?,NULL)",
                               (cle, operateur, s["departement"], json.dumps(s), t, t))
            for cle in ouverts - presents.keys():
                db.execute("UPDATE episodes SET termine=? WHERE cle=? AND termine IS NULL", (t, cle))

    def sites(self, departement):
        with self.connexion() as db:
            lignes = db.execute(
                "SELECT donnees, premier_vu FROM episodes WHERE departement=? AND termine IS NULL "
                "ORDER BY operateur", (departement,)).fetchall()
        return [{**json.loads(r["donnees"]), "vu_depuis": int(r["premier_vu"])} for r in lignes]

    def historique(self, departement, jours, maintenant=None):
        """Sites distincts en panne par jour (UTC) et opérateurs pour lesquels on a un relevé."""
        t = maintenant or time.time()
        debut_jour = int(t // 86400) * 86400
        with self.connexion() as db:
            lignes = db.execute(
                "SELECT cle, operateur, premier_vu, dernier_vu, termine FROM episodes "
                "WHERE departement=? AND (termine IS NULL OR termine>?)",
                (departement, debut_jour - jours * 86400)).fetchall()
            releves = db.execute("SELECT operateur, jour FROM releves").fetchall()
            frais = {r["nom"] for r in db.execute(
                "SELECT nom FROM sources WHERE dernier_succes>?", (t - 12 * 3600,))}
        resultat = []
        for i in range(jours - 1, -1, -1):
            d = debut_jour - i * 86400
            connus = {r["operateur"] for r in releves if r["jour"] == d // 86400}
            if i == 0:
                connus |= frais  # juste après minuit, le dernier relevé reste valable
            cles = {}
            for r in lignes:
                ouvert = r["termine"] is None and r["operateur"] in frais
                dernier = t if ouvert else r["dernier_vu"]
                if r["operateur"] in connus and r["premier_vu"] < d + 86400 and dernier >= d:
                    cles.setdefault(r["operateur"], set()).add(r["cle"])
            resultat.append({"jour": time.strftime("%Y-%m-%d", time.gmtime(d)),
                             "sites": {o: len(c) for o, c in cles.items()},
                             "releves": sorted(connus)})
        return resultat

    def purger(self, maintenant=None):
        """Garde environ 90 jours d'historique pour que la base reste petite."""
        limite = (maintenant or time.time()) - 91 * 86400
        with self.connexion() as db:
            db.execute("DELETE FROM episodes WHERE termine<?", (limite,))
            db.execute("DELETE FROM releves WHERE jour<?", (int(limite // 86400),))

    # --- sources ---
    def noter_source(self, nom, erreur=None, origine=None, nombre=None, maintenant=None):
        t = maintenant or time.time()
        with self.connexion() as db:
            db.execute("INSERT OR IGNORE INTO sources(nom) VALUES (?)", (nom,))
            db.execute("UPDATE sources SET dernier_essai=?, erreur=? WHERE nom=?", (t, erreur, nom))
            if erreur is None:
                db.execute("UPDATE sources SET dernier_succes=?, origine=?, nombre=? WHERE nom=?",
                           (t, origine, nombre, nom))

    def sources(self):
        with self.connexion() as db:
            return [dict(r) for r in db.execute("SELECT * FROM sources ORDER BY nom")]

    def ecrire_cache(self, nom, valeur):
        with self.connexion() as db:
            db.execute("INSERT OR REPLACE INTO cache VALUES (?,?)", (nom, json.dumps(valeur)))

    def lire_cache(self, nom, defaut=None):
        with self.connexion() as db:
            r = db.execute("SELECT valeur FROM cache WHERE nom=?", (nom,)).fetchone()
        return json.loads(r["valeur"]) if r else defaut


class _Connexion(sqlite3.Connection):
    """`with` valide la transaction PUIS ferme la connexion."""

    def __exit__(self, *exc):
        try:
            return super().__exit__(*exc)
        finally:
            self.close()
