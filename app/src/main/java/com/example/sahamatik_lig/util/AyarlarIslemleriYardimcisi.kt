package com.example.sahamatik_lig.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.model.UygulamaAyarDeposu
import com.example.sahamatik_lig.view.GuvenlikAyarlariActivity
import com.example.sahamatik_lig.view.MainActivity

/**
 * Ana Ayarlar sekmesindeki (`AyarlarFragment`) dil, tema, güvenlik alt sayfası geçişi,
 * gizlilik politikası bağlantısı ve oturum kapatma akışlarını yöneten yardımcı sınıf.
 *
 * Mimari Kural (GEMINI.md):
 * - [com.example.sahamatik_lig.view.AyarlarFragment] içinde veritabanı, SharedPreferences
 *   veya AlertDialog kurulumu yer almaz.
 * - Hassas işlemler (şifre değiştirme, kurtarma e-postası, parmak izi kilidi, hesap silme)
 *   ana ayarlarda açıkta tutulmaz; [GuvenlikAyarlariActivity] alt ekranında toplanır.
 */
object AyarlarIslemleriYardimcisi {

    /** Gizlilik politikası sayfasının Firebase Hosting adresi. */
    const val GIZLILIK_POLITIKASI_URL = "https://sahamatik-196ac.web.app/gizlilik.html"

    /**
     * Ana Ayarlar ekranının çizilmesi için gereken metin ve oturum durumlarını taşır.
     */
    data class AyarlarEkranDurumu(
        val oturumAcikMi: Boolean,
        val oyuncuOzeti: String,
        val kullaniciAdiMetni: String,
        val seciliDilMetni: String,
        val seciliTemaMetni: String
    )

    /**
     * Mevcut dil, tema ve oturum verilerini okuyarak ekran durum modelini üretir.
     */
    fun ekranDurumuOlustur(baglam: Context): AyarlarEkranDurumu {
        val yerelOyuncu = OturumDeposu.yerelOyuncuGetir(baglam)

        val seciliDil = UygulamaAyarDeposu.seciliDiliGetir(baglam)
        val dilMetni = when (seciliDil) {
            UygulamaAyarDeposu.DilSecenegi.TURKCE -> baglam.getString(R.string.ayarlar_dil_turkce)
            UygulamaAyarDeposu.DilSecenegi.INGILIZCE -> baglam.getString(R.string.ayarlar_dil_ingilizce)
            UygulamaAyarDeposu.DilSecenegi.ARAPCA -> baglam.getString(R.string.ayarlar_dil_arapca)
        }

        val seciliTema = UygulamaAyarDeposu.seciliTemayiGetir(baglam)
        val temaMetni = when (seciliTema) {
            UygulamaAyarDeposu.TemaSecenegi.ACIK -> baglam.getString(R.string.ayarlar_tema_acik)
            UygulamaAyarDeposu.TemaSecenegi.KOYU -> baglam.getString(R.string.ayarlar_tema_koyu)
            UygulamaAyarDeposu.TemaSecenegi.SISTEM -> baglam.getString(R.string.ayarlar_tema_sistem)
        }

        if (yerelOyuncu == null || yerelOyuncu.username.isBlank()) {
            return AyarlarEkranDurumu(
                oturumAcikMi = false,
                oyuncuOzeti = baglam.getString(R.string.ayarlar_giris_yapilmamis),
                kullaniciAdiMetni = "",
                seciliDilMetni = dilMetni,
                seciliTemaMetni = temaMetni
            )
        }

        val oyuncuOzeti = "${yerelOyuncu.isim.ifBlank { yerelOyuncu.username }} • ${yerelOyuncu.mevki}"
        val kullaniciAdiMetni = if (yerelOyuncu.username.startsWith("@")) {
            yerelOyuncu.username
        } else {
            "@${yerelOyuncu.username}"
        }

        return AyarlarEkranDurumu(
            oturumAcikMi = true,
            oyuncuOzeti = oyuncuOzeti,
            kullaniciAdiMetni = kullaniciAdiMetni,
            seciliDilMetni = dilMetni,
            seciliTemaMetni = temaMetni
        )
    }

    /**
     * Türkçe, İngilizce ve Arapça arasında anında geçiş sağlayan oval seçim bulutunu açar.
     */
    fun dilSecimBulutuGoster(activity: AppCompatActivity, onGuncellendi: () -> Unit) {
        val diller = UygulamaAyarDeposu.DilSecenegi.entries
        val etiketler = listOf(
            activity.getString(R.string.ayarlar_dil_turkce),
            activity.getString(R.string.ayarlar_dil_ingilizce),
            activity.getString(R.string.ayarlar_dil_arapca)
        )
        val mevcutIndeks = diller.indexOf(UygulamaAyarDeposu.seciliDiliGetir(activity)).coerceAtLeast(0)

        SecimBulutuYardimcisi.tekliSecimGoster(
            activity = activity,
            baslik = activity.getString(R.string.ayarlar_dil_baslik),
            secenekler = etiketler,
            seciliIndeks = mevcutIndeks
        ) { secilenIndeks ->
            UygulamaAyarDeposu.diliKaydetVeUygula(activity, diller[secilenIndeks])
            onGuncellendi()
        }
    }

    /**
     * Açık, Koyu ve Sistem Varsayılanı oval tema seçim bulutunu açar.
     */
    fun temaSecimBulutuGoster(activity: AppCompatActivity, onGuncellendi: () -> Unit) {
        val temalar = UygulamaAyarDeposu.TemaSecenegi.entries
        val etiketler = listOf(
            activity.getString(R.string.ayarlar_tema_acik),
            activity.getString(R.string.ayarlar_tema_koyu),
            activity.getString(R.string.ayarlar_tema_sistem)
        )
        val mevcutIndeks = temalar.indexOf(UygulamaAyarDeposu.seciliTemayiGetir(activity)).coerceAtLeast(0)

        SecimBulutuYardimcisi.tekliSecimGoster(
            activity = activity,
            baslik = activity.getString(R.string.ayarlar_tema_baslik),
            secenekler = etiketler,
            seciliIndeks = mevcutIndeks
        ) { secilenIndeks ->
            UygulamaAyarDeposu.temayiKaydetVeUygula(activity, temalar[secilenIndeks])
            onGuncellendi()
        }
    }

    /**
     * Şifre, kurtarma e-postası, parmak izi kilidi ve hesap silmenin bulunduğu alt güvenlik ekranını açar.
     */
    fun guvenlikVeGirisEkraniAc(activity: AppCompatActivity) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(activity, activity.getString(R.string.ayarlar_giris_yapilmamis), Toast.LENGTH_SHORT).show()
            return
        }
        activity.startActivity(Intent(activity, GuvenlikAyarlariActivity::class.java))
    }

    /**
     * Gizlilik politikası ve KVKK aydınlatma metnini cihazın varsayılan tarayıcısında açar.
     */
    fun gizlilikPolitikasiniAc(activity: AppCompatActivity) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GIZLILIK_POLITIKASI_URL))
        try {
            activity.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                activity,
                activity.getString(R.string.ayarlar_gizlilik_acilamadi),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Ortak onay bulutu üzerinden oturumu kapatır ve ana ekrana yönlendirir.
     */
    fun oturumuKapat(activity: AppCompatActivity) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(activity, activity.getString(R.string.ayarlar_giris_yapilmamis), Toast.LENGTH_SHORT).show()
            return
        }
        HesapGirisYoneticisi.cikisYapOnayiGoster(
            activity = activity,
            aktifKullaniciAdi = yerel.username,
            hedefEkran = MainActivity::class.java
        )
    }
}
