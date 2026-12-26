package com.example.sahamatik_lig.util

import com.example.sahamatik_lig.model.Mac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ElemeMotoru] grup aşaması sonrası eleme turu üretim kurallarını doğrulayan birim testleri.
 */
class ElemeMotoruTest {

    @Test
    fun `3 gruplu turnuvada ilk 2 ve en iyi 2 ucuncu ceyrek finale cikar`() {
        val gruplar = linkedMapOf(
            "A Grubu" to listOf("A1", "A2", "A3"),
            "B Grubu" to listOf("B1", "B2", "B3"),
            "C Grubu" to listOf("C1", "C2", "C3")
        )
        val maclar = listOf(
            // A Grubu: A1 (6p), A2 (3p), A3 (0p, av -4)
            Mac(1, 1, "A1", "A2", 2, 0, true),
            Mac(2, 1, "A1", "A3", 3, 0, true),
            Mac(3, 1, "A2", "A3", 2, 1, true),
            // B Grubu: B1 (6p), B2 (3p), B3 (0p, av -2 -> en iyi ucunculerden biri)
            Mac(4, 1, "B1", "B2", 1, 0, true),
            Mac(5, 1, "B1", "B3", 2, 1, true),
            Mac(6, 1, "B2", "B3", 2, 1, true),
            // C Grubu: C1 (6p), C2 (3p), C3 (0p, av -2 -> en iyi ucunculerden biri)
            Mac(7, 1, "C1", "C2", 2, 1, true),
            Mac(8, 1, "C1", "C3", 1, 0, true),
            Mac(9, 1, "C2", "C3", 2, 1, true)
        )

        val ceyrekFinal = ElemeMotoru.secilenElemeTurunuUret(gruplar, maclar, hedefTurTakimSayisi = 8)
        assertEquals(4, ceyrekFinal.size)
        assertTrue(ceyrekFinal.all { it.hafta == ElemeMotoru.HAFTA_CEYREK_FINAL })

        val cikanTakimlar = ceyrekFinal.flatMap { listOf(it.takim1, it.takim2) }.toSet()
        assertEquals(setOf("A1", "A2", "B1", "B2", "B3", "C1", "C2", "C3"), cikanTakimlar)
    }

    @Test
    fun `2 gruplu 6 takimli turnuvada ilk 2 takimlar yari finale ve ardindan finale cikar`() {
        val gruplar = linkedMapOf(
            "A Grubu" to listOf("A1", "A2", "A3"),
            "B Grubu" to listOf("B1", "B2", "B3")
        )
        val grupMaclari = listOf(
            Mac(1, 1, "A1", "A2", 2, 0, true),
            Mac(2, 1, "A1", "A3", 2, 0, true),
            Mac(3, 1, "A2", "A3", 1, 0, true),
            Mac(4, 1, "B1", "B2", 3, 1, true),
            Mac(5, 1, "B1", "B3", 2, 0, true),
            Mac(6, 1, "B2", "B3", 2, 0, true)
        )

        val yariFinal = ElemeMotoru.secilenElemeTurunuUret(gruplar, grupMaclari, hedefTurTakimSayisi = 4)
        assertEquals(2, yariFinal.size)
        assertTrue(yariFinal.all { it.hafta == ElemeMotoru.HAFTA_YARI_FINAL })

        // Yarı final maçlarını oynanmış olarak işaretle -> Final üretilmeli
        val oynanmisYariFinaller = yariFinal.mapIndexed { idx, mac ->
            mac.copy(skor1 = 2 + idx, skor2 = 1, isOynandi = true)
        }
        val finalTuru = ElemeMotoru.sonrakiElemeTurunuUret(gruplar, grupMaclari + oynanmisYariFinaller)
        assertEquals(1, finalTuru.size)
        assertEquals(ElemeMotoru.HAFTA_FINAL, finalTuru.first().hafta)
    }
}
