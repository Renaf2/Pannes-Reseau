package fr.pannesreseau.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogiqueTest {
    @Test fun diagnostic() {
        assertEquals(Etat.PANNE, diagnostiquer(listOf(null, null)))
        assertEquals(Etat.OK, diagnostiquer(listOf(40L, 50L, 60L)))
        assertEquals(Etat.LENT, diagnostiquer(listOf(40L, null, 60L)))
        assertEquals(Etat.LENT, diagnostiquer(listOf(900L, 950L)))
    }

    @Test fun debit() {
        assertEquals(8.0, debitMbps(1_000_000, 1000)!!, 0.001)
        assertNull(debitMbps(0, 10))
    }

    @Test fun operateurs() {
        assertEquals("Orange", normaliserOperateur("Orange F"))
        assertEquals("Bouygues Telecom", normaliserOperateur("BOUYGTEL"))
        assertEquals("Autre", normaliserOperateur(""))
    }

    @Test fun adresses() {
        assertTrue(adresseServeurValide("https://pannes.example.org"))
        assertTrue(adresseServeurValide("https://nom.github.io/pannes"))
        assertFalse(adresseServeurValide("http://pannes.example.org"))
        assertFalse(adresseServeurValide("https://"))
    }

    @Test fun alertes() {
        val repete = List(5) { Recu("Free", "mobile", "a", true) }
        assertEquals("isolee", synthese(repete).single().niveau)
        assertEquals(1, synthese(repete).single().appareils)
        val trois = listOf("a", "b", "c").map { Recu("SFR", "fixe", it, false, true) }
        assertEquals("probable", synthese(trois).single().niveau)
        assertEquals("SFR", synthese(repete + trois).first().operateur)
    }

    @Test fun departements() {
        assertEquals(102, DEPARTEMENTS.size)
        assertEquals("2A", chercherDepartements("corse du").single().first)
        assertEquals("07", chercherDepartements("ardeche").single().first)
        assertTrue(chercherDepartements("97").size >= 6)
    }
}
