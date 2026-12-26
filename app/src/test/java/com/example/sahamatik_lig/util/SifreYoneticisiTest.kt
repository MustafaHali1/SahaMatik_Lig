package com.example.sahamatik_lig.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SifreYoneticisi] sınıfının şifre kuralı doğrulama ve rastgele şifre üretme
 * davranışlarını Android cihaz/emülatör gerektirmeden doğrulayan birim testleri.
 */
class SifreYoneticisiTest {

    @Test
    fun `gecerli sifre tum kurallari saglamali`() {
        val sonuc = SifreYoneticisi.sifreDogrula("Saha2026!")
        assertTrue(sonuc.gecerliMi)
    }

    @Test
    fun `eksik karakterli sifre reddedilmeli`() {
        val kisa = SifreYoneticisi.sifreDogrula("Sa1!")
        val ozelYok = SifreYoneticisi.sifreDogrula("Saha2026")
        assertFalse(kisa.gecerliMi)
        assertFalse(ozelYok.gecerliMi)
    }

    @Test
    fun `rastgele uretilen sifreler 8 karakter ve kurallara uygun olmali`() {
        val oneriler = SifreYoneticisi.rastgeleSifreOnerileriUret(5)
        assertTrue(oneriler.size == 5)
        for (sifre in oneriler) {
            assertTrue(sifre.length == 8)
            assertTrue(SifreYoneticisi.sifreDogrula(sifre).gecerliMi)
        }
    }

    @Test
    fun `pbkdf2 ile ozetlenen sifre dogrulanmali ve farkli tuz uretmeli`() {
        val hamSifre = "Saha2026!"
        val ozet1 = SifreYoneticisi.sifreOzetle(hamSifre)
        val ozet2 = SifreYoneticisi.sifreOzetle(hamSifre)

        assertTrue(SifreYoneticisi.ozetlenmisMi(ozet1))
        assertFalse(ozet1 == ozet2) // Her seferinde farklı tuz üretilmeli
        assertTrue(SifreYoneticisi.sifreEslesiyorMu(hamSifre, ozet1))
        assertFalse(SifreYoneticisi.sifreEslesiyorMu("Yanlis1!", ozet1))
    }

    @Test
    fun `eski duz metin sifreler geriye donuk dogrulanmali`() {
        assertFalse(SifreYoneticisi.ozetlenmisMi("Eski123!"))
        assertTrue(SifreYoneticisi.sifreEslesiyorMu("Eski123!", "Eski123!"))
        assertFalse(SifreYoneticisi.sifreEslesiyorMu("Baska123!", "Eski123!"))
    }

    @Test
    fun `sifre degistirme formu mevcut sifre tekrar ve farklilik kurallarini denetlemeli`() {
        val kayitliOzet = SifreYoneticisi.sifreOzetle("EskiSifre1!")

        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.MEVCUT_SIFRE_BOS,
            SifreYoneticisi.sifreDegisiminiDenetle("", "YeniSifre2!", "YeniSifre2!", kayitliOzet)
        )
        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_KURALLARA_UYMADIGI_ICIN_GECERSIZ,
            SifreYoneticisi.sifreDegisiminiDenetle("EskiSifre1!", "zayif", "zayif", kayitliOzet)
        )
        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_TEKRARI_UYUSMUYOR,
            SifreYoneticisi.sifreDegisiminiDenetle("EskiSifre1!", "YeniSifre2!", "FarkliSifre2!", kayitliOzet)
        )
        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_MEVCUTLA_AYNI,
            SifreYoneticisi.sifreDegisiminiDenetle("EskiSifre1!", "EskiSifre1!", "EskiSifre1!", kayitliOzet)
        )
        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.MEVCUT_SIFRE_HATALI,
            SifreYoneticisi.sifreDegisiminiDenetle("YanlisEski1!", "YeniSifre2!", "YeniSifre2!", kayitliOzet)
        )
        assertEquals(
            SifreYoneticisi.SifreDegisimDurumu.GECERLI,
            SifreYoneticisi.sifreDegisiminiDenetle("EskiSifre1!", "YeniSifre2!", "YeniSifre2!", kayitliOzet)
        )
    }
}
