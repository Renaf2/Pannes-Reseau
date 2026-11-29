package fr.pannesreseau.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArcepTest {
    @Test fun ressourceLaPlusRecente() {
        val r = listOf(
            Ressource("2026-11-27.geojson", "b", "geojson", ""),
            Ressource("2026-11-28.geojson", "c", "geojson", ""),
            Ressource("2026-11-29.csv", "d", "csv", ""),
            Ressource("2025-01-01.geojson", "a", "geojson", "2027-01-01"),
        )
        val (choisie, jour) = choisirRessource(r)!!
        assertEquals("c", choisie.url)
        assertEquals("20261128", jour)
        assertNull(choisirRessource(emptyList()))
    }

    @Test fun dates() {
        assertEquals("21/11/2026", dateFrancaise("2026-11-21 14:00"))
        assertEquals("bientôt", dateFrancaise("bientôt"))
        assertEquals("Rétablissement annoncé le 21/11/2026 (date dépassée)",
            retablissement("2026-11-21", "2026-11-29"))
        assertEquals("Rétablissement prévu : 05/12/2026",
            retablissement("2026-12-05", "2026-11-29"))
    }

    @Test fun departements() {
        assertEquals("21", departementDe("21", "", ""))
        assertEquals("2A", departementDe("20", "", "20000.0"))
        assertEquals("974", departementDe("97", "97411", ""))
        assertEquals("01", departementDe("1", "", ""))
        assertNull(departementDe("99", "", ""))
    }
}
