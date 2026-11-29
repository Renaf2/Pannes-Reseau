package fr.pannesreseau.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerificationTest {
    private val base = Conditions(false, true, true, "Free", "aucun", Etat.PANNE, true)
    private fun mobile(c: Conditions, type: String = "coupure", op: String = "Free") =
        verifierSignalement(Service.MOBILE, type, op, c)

    @Test fun refus() {
        assertTrue(mobile(base.copy(modeAvion = true)) is Verdict.Refuse)
        assertTrue(mobile(base.copy(simPrete = false)) is Verdict.Refuse)
        assertTrue(mobile(base.copy(donneesActives = false)) is Verdict.Refuse)
        assertTrue(mobile(base, op = "SFR") is Verdict.Refuse)
        assertTrue(mobile(base.copy(transport = "mobile", etat = Etat.OK)) is Verdict.Refuse)
    }

    @Test fun confirmation() {
        assertEquals(Verdict.Confirme, mobile(base))
        assertEquals(Verdict.Confirme,
            mobile(base.copy(transport = "mobile", etat = Etat.LENT), "lenteur"))
        assertEquals(Verdict.NonVerifie, mobile(base.copy(transport = "Wi-Fi", etat = Etat.OK)))
        assertEquals(Verdict.NonVerifie, mobile(base.copy(coupureTotale = false)))
    }

    @Test fun fixe() {
        val avion = base.copy(modeAvion = true, transport = "Wi-Fi", etat = Etat.OK)
        assertEquals(Verdict.NonVerifie,
            verifierSignalement(Service.FIXE, "coupure", "Free", avion))
    }

    @Test fun alerteSansAucuneConfirmation() {
        fun recus(n: Int, confirmes: Int) =
            List(n) { Recu("Free", "mobile", "a$it", true, it < confirmes) }
        assertEquals("isolee", synthese(recus(4, 0)).single().niveau)
        assertEquals("probable", synthese(recus(3, 1)).single().niveau)
        assertEquals("probable", synthese(recus(5, 0)).single().niveau)
        assertEquals("probable", synthese(recus(12, 0)).single().niveau)
        assertEquals("majeure", synthese(recus(10, 2)).single().niveau)
    }
}
