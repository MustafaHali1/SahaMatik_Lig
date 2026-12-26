package com.example.sahamatik_lig.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [RatingEngine] 7v7 oyuncu reyting ve Maçın Adamı hesaplama motorunun birim testleri.
 */
class RatingEngineTest {

    @Test
    fun `oyuna girmeyen oyuncu icin null donmeli`() {
        val puan = RatingEngine.puanHesapla(
            mevki = "Forvet",
            gol = 0,
            asist = 0,
            sari = 0,
            kirmizi = 0,
            takimYedigiGol = 2,
            takimSkor = 3,
            karsiSkor = 2,
            oyunaGirdiMi = false
        )
        assertNull(puan)
    }

    @Test
    fun `kaleci gol yemeden galibiyette yuksek puan almali`() {
        val puan = RatingEngine.puanHesapla(
            mevki = "Kaleci",
            gol = 0,
            asist = 0,
            sari = 0,
            kirmizi = 0,
            takimYedigiGol = 0,
            takimSkor = 2,
            karsiSkor = 0,
            oyunaGirdiMi = true
        )
        // 6.0 (taban) + 0.4 (galibiyet) + 1.0 (0 gol yeme) = 7.4
        assertEquals(7.4, puan!!, 0.01)
    }

    @Test
    fun `kirmizi kart goren oyuncudan iki puan dusulmeli`() {
        val puan = RatingEngine.puanHesapla(
            mevki = "Forvet",
            gol = 0,
            asist = 0,
            sari = 2,
            kirmizi = 1,
            takimYedigiGol = 1,
            takimSkor = 0,
            karsiSkor = 1,
            oyunaGirdiMi = true
        )
        // 6.0 (taban) - 2.0 (kırmızı kart; çift sarı ayrıca düşülmez) = 4.0
        assertEquals(4.0, puan!!, 0.01)
    }
}
