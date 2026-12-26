package com.example.sahamatik_lig.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [UygulamaAyarDeposu] dil ve görünüm teması çözümleme mantığının birim testleri.
 */
class UygulamaAyarDeposuTest {

    @Test
    fun `bilinmeyen tema kodunda varsayilan acik tema donmeli`() {
        assertEquals(UygulamaAyarDeposu.TemaSecenegi.ACIK, UygulamaAyarDeposu.TemaSecenegi.koddanBul(null))
        assertEquals(UygulamaAyarDeposu.TemaSecenegi.KOYU, UygulamaAyarDeposu.TemaSecenegi.koddanBul("KOYU"))
        assertEquals(UygulamaAyarDeposu.TemaSecenegi.SISTEM, UygulamaAyarDeposu.TemaSecenegi.koddanBul("SISTEM"))
    }

    @Test
    fun `dil etiketleri dogru dil secenegine eslesmeli`() {
        assertEquals(UygulamaAyarDeposu.DilSecenegi.TURKCE, UygulamaAyarDeposu.DilSecenegi.koddanBul("tr-TR"))
        assertEquals(UygulamaAyarDeposu.DilSecenegi.INGILIZCE, UygulamaAyarDeposu.DilSecenegi.koddanBul("en-US"))
        assertEquals(UygulamaAyarDeposu.DilSecenegi.ARAPCA, UygulamaAyarDeposu.DilSecenegi.koddanBul("ar"))
        assertEquals(UygulamaAyarDeposu.DilSecenegi.TURKCE, UygulamaAyarDeposu.DilSecenegi.koddanBul("fr"))
    }
}
