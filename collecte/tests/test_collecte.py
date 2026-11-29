import json
import tempfile
import threading
import time
import unittest
import urllib.request
from pathlib import Path

from pannes import collecte, config, geo, operateurs, publication, sources, stockage

DONNEES = Path(__file__).parent / "donnees"

ORANGE = ("Liste des antennes\nExtraction du jour\n"
          "Département;Commune;Latitude;Longitude;Service Voix / SMS 2G;Service de données 4G;"
          "Date et heure début panne ou maintenance antenne-relais pour le Service Voix / SMS\n"
          "75;PARIS;48,85;2,35;OK;HS;05/11/2026 08:30:00\n").encode("cp1250")
SFR = ("titre\ndate\n\nDepartement;code_insee_commune;Commune;X_WGS84_GPS;Y_WGS84_GPS;"
       "Voix/SMS;internet mobile\n2A;2A004;AJACCIO;41.9;8.7;HS;HS\n"
       + "Note de bas de page\n" * 8).encode()
BYTEL = ("Code SI;Commune;Code INSEE;Lat;Lon;2Gvoix;3Gvoix;3Gdata;4Gdata;5Gdata;voix;data;"
         "raison;détail;début;fin\nT1;SAINT-DENIS;97411;-20.88;55.45;OK;OK;OK;HS;;OK;HS;"
         "MAINT;;2026-11-20;2026-11-30 12:00\n").encode()


class Lecture(unittest.TestCase):
    def test_free_reel(self):
        s = operateurs.lire("Free", (DONNEES / "free_reel_2020.csv").read_bytes())
        self.assertGreater(len(s), 100)
        self.assertTrue(all(geo.valide(x["departement"]) and x["lat"] for x in s))
        self.assertTrue(all(x["data"] in ("HS", "OK", None) for x in s))

    def test_orange_synthetique(self):
        s, = operateurs.lire("Orange", ORANGE)
        self.assertEqual((s["departement"], s["voix"], s["data"], s["lat"], s["debut"]),
                         ("75", "OK", "HS", 48.85, "2026-11-05 08:30"))

    def test_sfr_ignore_les_notes(self):
        s, = operateurs.lire("SFR", SFR)
        self.assertEqual((s["departement"], s["commune"]), ("2A", "AJACCIO"))

    def test_bouygues_outre_mer(self):
        s, = operateurs.lire("Bouygues Telecom", BYTEL)
        self.assertEqual((s["departement"], s["raison"], s["data"], s["code"]),
                         ("974", "MAINT", "HS", "T1"))

    def test_page_html_refusee(self):
        with self.assertRaises(operateurs.FormatInconnu):
            operateurs.lire("SFR", b"<html><body>Maintenance</body></html>")

    def test_departements(self):
        self.assertEqual(geo.departement(cp="20000"), "2A")
        self.assertEqual(geo.departement(dpt="97", cp="97200"), "972")
        self.assertEqual(geo.departement(insee="1053"), "01")
        self.assertIsNone(geo.departement(dpt="99"))

    def test_arcep_choisit_le_plus_recent(self):
        jeu = {"resources": [
            {"title": "2026-11-26.geojson", "url": "b", "format": "geojson"},
            {"title": "2026-11-27.geojson", "url": "c", "format": "geojson"},
            {"title": "2025-01-01.geojson", "url": "a", "format": "geojson",
             "last_modified": "2027-01-01"}]}
        self.assertEqual(sources.derniere_ressource_arcep(jeu), ("c", "20261127"))

    def test_arcep_geojson(self):
        octets = json.dumps({"features": [{
            "properties": {"operateur": "Bouygues Telecom", "departement": "33",
                           "commune": "Bordeaux", "voix": "HS"},
            "geometry": {"coordinates": [-0.58, 44.84]}}]}).encode()
        s, = sources.lire_arcep(octets)
        self.assertEqual((s["lat"], s["lon"], s["voix"]), (44.84, -0.58, "HS"))

    def test_ioda(self):
        octets = json.dumps({"error": None, "data": [
            {"entity": {"code": "3215"}, "from": 100, "until": 10_000, "datasource": "bgp",
             "score": 5},
            {"entity": {"code": "15557"}, "from": 100, "until": 200, "datasource": "bgp"}]}).encode()
        a, b = sources.lire_ioda(octets, 10_000)
        self.assertEqual((a["operateur"], a["en_cours"], b["en_cours"]), ("Orange", True, False))


class AvecBase(unittest.TestCase):
    def setUp(self):
        self.dossier = tempfile.TemporaryDirectory()
        self.base = stockage.Base(str(Path(self.dossier.name) / "t.db"))

    def tearDown(self):
        self.dossier.cleanup()

    def test_episodes_et_historique(self):
        sites = operateurs.lire("Orange", ORANGE)
        t = 1_800_000_000
        self.base.remplacer_sites("Orange", sites, t - 2 * 86400)
        self.base.remplacer_sites("Orange", sites, t - 86400)
        self.assertEqual(len(self.base.sites("75")), 1)
        self.base.remplacer_sites("Orange", [], t)
        self.assertEqual(self.base.sites("75"), [])
        h = self.base.historique("75", 3, t)
        self.assertEqual([j["sites"].get("Orange", 0) for j in h], [1, 1, 0])

    def test_collecte_une_panne_de_source_n_efface_rien(self):
        fichiers = {"Free": (DONNEES / "free_reel_2020.csv").read_bytes(),
                    "Orange": ORANGE, "SFR": SFR, "Bouygues Telecom": BYTEL}
        par_url = {config.FICHIERS_OPERATEURS[n]: f for n, f in fichiers.items()}
        collecte.collecter_sites(self.base, par_url.__getitem__)
        self.assertEqual(len(self.base.sites("75")) >= 1, True)

        def en_panne(url):
            raise OSError("injoignable")
        collecte.collecter_sites(self.base, en_panne)
        self.assertEqual(len(self.base.sites("2A")), 1)
        self.assertIn("injoignable", self.base.sources()[0]["erreur"])

    def test_publication(self):
        t0 = time.time()
        self.base.remplacer_sites("Orange", operateurs.lire("Orange", ORANGE), t0)
        sortie = Path(self.dossier.name) / "site"
        publication.publier(self.base, sortie, t0)
        self.assertEqual(len(list((sortie / "d").glob("*.json"))), 102)
        paris = json.loads((sortie / "d" / "75.json").read_text(encoding="utf-8"))
        self.assertEqual((len(paris["sites"]), len(paris["jours"])), (1, 14))

    def test_inconnu_different_de_zero(self):
        e = publication.etat(self.base, [], time.time())
        self.assertFalse(any(o["donnees_a_jour"] for o in e["operateurs"]))

    def test_meme_site_quelle_que_soit_la_source(self):
        s, = operateurs.lire("Bouygues Telecom", BYTEL)
        arcep = {**s, "code": "", "commune": "Saint Denis"}
        t = 1_800_000_000
        for i, version in enumerate((s, arcep, s)):
            self.base.remplacer_sites("Bouygues Telecom", [version], t + i)
        self.assertEqual(self.base.historique("974", 1, t + 5)[0]["sites"],
                         {"Bouygues Telecom": 1})

    def test_historique_sans_releve_et_apres_minuit(self):
        t = 1_800_000_000 // 86400 * 86400
        self.base.remplacer_sites("Orange", operateurs.lire("Orange", ORANGE), t - 600)
        self.base.noter_source("Orange", origine="x", nombre=1, maintenant=t - 600)
        avant, hier, auj = self.base.historique("75", 3, t + 60)
        self.assertEqual(avant["releves"], [])
        self.assertEqual((hier["sites"], auj["sites"]), ({"Orange": 1}, {"Orange": 1}))

    def test_secours_arcep_date_et_perime(self):
        def lecteur(jour):
            def lire(url):
                if url == config.ARCEP_API:
                    return json.dumps({"resources": [
                        {"title": f"{jour}.geojson", "url": "j", "format": "geojson"}]}).encode()
                if url == "j":
                    return json.dumps({"features": [{"properties": {
                        "operateur": "Free", "departement": "20", "code_postal": 20000.0,
                        "commune": "Ajaccio", "debut": float("nan")}}]}).encode()
                raise OSError("injoignable")
            return lire
        collecte.collecter_sites(self.base, lecteur("2020-01-01"))
        self.assertEqual(self.base.sites("2A"), [])
        hier = time.time() - 86400
        collecte.collecter_sites(self.base, lecteur(time.strftime("%Y-%m-%d", time.gmtime(hier))))
        self.assertEqual(len(self.base.sites("2A")), 1)
        free = next(s for s in self.base.sources() if s["nom"] == "Free")
        self.assertLess(free["dernier_succes"], time.time() - 3600)

    def test_telechargement_tronque(self):
        import socket
        ecoute = socket.create_server(("127.0.0.1", 0))

        def repondre():
            c, _ = ecoute.accept()
            c.recv(4096)
            c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\nabcd")
            c.close()
        threading.Thread(target=repondre, daemon=True).start()
        ancien = urllib.request._opener
        urllib.request.install_opener(urllib.request.build_opener(urllib.request.ProxyHandler({})))
        try:
            with self.assertRaises(ValueError):
                sources.telecharger(f"http://127.0.0.1:{ecoute.getsockname()[1]}/")
        finally:
            urllib.request._opener = ancien
            ecoute.close()


if __name__ == "__main__":
    unittest.main()
