package com.example.sahamatik_lig.util

import com.example.sahamatik_lig.model.Lig
import com.example.sahamatik_lig.model.Oyuncu
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [YetkiKontrolu] güvenlik ve rol denetim kurallarının birim testleri.
 */
class YetkiKontroluTest {

    @Test
    fun `lig null ise asla yonetici yetkisi verilmemeli`() {
        assertFalse(YetkiKontrolu.ligYoneticisiMi(null, "cihaz_1", "@ahmet"))
    }

    @Test
    fun `olusturan alanlari bossa kimseye yetki verilmemeli`() {
        val bosLig = Lig(name = "Test Lig", olusturanId = "", olusturanKullaniciAdi = "")
        assertFalse(YetkiKontrolu.ligYoneticisiMi(bosLig, "cihaz_1", "@ahmet"))
    }

    @Test
    fun `kurucu kullanici adi eslesirse farkli cihazdan da yetkili olmali`() {
        val lig = Lig(name = "Pazar Ligi", olusturanId = "eski_cihaz", olusturanKullaniciAdi = "@Kaptan")
        assertTrue(YetkiKontrolu.ligYoneticisiMi(lig, "yeni_cihaz", "kaptan"))
    }

    @Test
    fun `firebase auth uid eslesirse farkli cihazdan da yetkili olmali`() {
        val lig = Lig(name = "Pazar Ligi", olusturanId = "eski_cihaz", olusturanUid = "uid_123")
        assertTrue(YetkiKontrolu.ligYoneticisiMi(lig, "yeni_cihaz", "", "uid_123"))
    }

    @Test
    fun `takimdan oyuncu cikarma yalnizca lig veya mac kurucusuna acik olmali`() {
        val lig = Lig(name = "Pazar Ligi", olusturanId = "kurucu_cihaz", olusturanKullaniciAdi = "@kurucu")
        val baskaOyuncu = Oyuncu(username = "@mehmet", isim = "Mehmet")
        val kendisi = Oyuncu(username = "@ali", isim = "Ali")

        assertFalse(YetkiKontrolu.oyuncuyuTakimdanCikarabilirMi(lig, baskaOyuncu, "ali_cihaz", "@ali"))
        assertFalse(YetkiKontrolu.oyuncuyuTakimdanCikarabilirMi(lig, kendisi, "ali_cihaz", "@ali"))
        assertTrue(YetkiKontrolu.oyuncuyuTakimdanCikarabilirMi(lig, baskaOyuncu, "kurucu_cihaz", "@kurucu"))
    }

    @Test
    fun `takim ekleme ve silme islemleri firebase auth uid ile dogrulanmali`() {
        val lig = Lig(name = "Kış Ligi", olusturanUid = "kurucu_uid_99")

        assertFalse(YetkiKontrolu.takimaOyuncuEkleyebilirMi(lig, "herhangi_cihaz", "@yabanci", "yabanci_uid"))
        assertTrue(YetkiKontrolu.takimaOyuncuEkleyebilirMi(lig, "yeni_cihaz", "", "kurucu_uid_99"))
        assertFalse(YetkiKontrolu.takimSilebilirMi(lig, "herhangi_cihaz", "@yabanci", "yabanci_uid"))
        assertTrue(YetkiKontrolu.takimSilebilirMi(lig, "yeni_cihaz", "", "kurucu_uid_99"))
    }

    @Test
    fun `rol kontrolu hakem ve oyuncu rollerini ayirt etmeli`() {
        val oyuncu = Oyuncu(username = "@ali", isim = "Ali")
        val hakemOyuncu = Oyuncu(username = "@veli", isim = "Veli", roller = listOf("OYUNCU", "HAKEM"))

        assertTrue(YetkiKontrolu.rolVarMi(oyuncu, "OYUNCU"))
        assertFalse(YetkiKontrolu.rolVarMi(oyuncu, "HAKEM"))
        assertTrue(YetkiKontrolu.rolVarMi(hakemOyuncu, "hakem"))
        assertFalse(YetkiKontrolu.rolVarMi(null, "OYUNCU"))
    }
}
