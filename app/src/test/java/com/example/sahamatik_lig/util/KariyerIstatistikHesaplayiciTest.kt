package com.example.sahamatik_lig.util

import com.example.sahamatik_lig.model.Oyuncu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [KariyerIstatistikHesaplayici] delta (fark) hesaplama motorunun birim testleri.
 * Aynı maç tekrar kaydedildiğinde istatistiklerin katlanmamasını doğrular.
 */
class KariyerIstatistikHesaplayiciTest {

    @Test
    fun `ilk kayitta tum degerler tam fark olarak donmeli`() {
        val oyuncu = Oyuncu(gol = 2, asist = 1, sari = 1, kirmizi = 0, yedigiGol = 0)
        val delta = KariyerIstatistikHesaplayici.farkHesapla(oyuncu, oncekiStats = null)

        assertEquals(2, delta.golFarki)
        assertEquals(1, delta.asistFarki)
        assertEquals(1, delta.sariFarki)
        assertFalse(delta.sifirMi)
    }

    @Test
    fun `degisiklik olmayan tekrar kayitta fark sifir olmali`() {
        val oyuncu = Oyuncu(gol = 2, asist = 1, sari = 0, kirmizi = 0, yedigiGol = 3)
        val onceki = mapOf("gol" to 2, "asist" to 1, "sari" to 0, "kirmizi" to 0, "yedigiGol" to 3)
        val delta = KariyerIstatistikHesaplayici.farkHesapla(oyuncu, onceki)

        assertTrue(delta.sifirMi)
    }
}
