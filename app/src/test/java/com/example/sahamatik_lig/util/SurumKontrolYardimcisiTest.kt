package com.example.sahamatik_lig.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SurumKontrolYardimcisi] sürüm kodu karşılaştırma ve indirme adresi doğrulama birim testleri.
 */
class SurumKontrolYardimcisiTest {

    @Test
    fun `sunucu surum kodu buyukse guncelleme gerekli donmeli`() {
        assertTrue(SurumKontrolYardimcisi.guncellemeGerekliMi(1L, 2L))
        assertFalse(SurumKontrolYardimcisi.guncellemeGerekliMi(2L, 2L))
        assertFalse(SurumKontrolYardimcisi.guncellemeGerekliMi(3L, 2L))
        assertFalse(SurumKontrolYardimcisi.guncellemeGerekliMi(1L, 0L))
    }

    @Test
    fun `yalnizca http ve https indirme adresleri kabul edilmeli`() {
        assertTrue(SurumKontrolYardimcisi.indirmeAdresiGecerliMi("https://sahamatik-196ac.web.app"))
        assertTrue(SurumKontrolYardimcisi.indirmeAdresiGecerliMi("https://github.com/sahamatik/releases"))
        assertFalse(SurumKontrolYardimcisi.indirmeAdresiGecerliMi(""))
        assertFalse(SurumKontrolYardimcisi.indirmeAdresiGecerliMi("javascript:alert(1)"))
    }
}
