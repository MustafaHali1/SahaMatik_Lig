package com.example.sahamatik_lig.model

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Uygulama genelindeki görünüm teması (Açık / Koyu / Sistem) ve dil (Türkçe / İngilizce / Arapça)
 * tercihlerini yöneten tek sorumluluklu depo sınıfı.
 *
 * Mimari Kural (GEMINI.md):
 * - Activity ve Fragment sınıfları doğrudan SharedPreferences veya AppCompatDelegate
 *   yapılandırması yapmaz; tüm tercihler bu sınıf üzerinden okunur ve uygulanır.
 */
object UygulamaAyarDeposu {

    private const val TERCIH_DOSYA_ADI = "SahamatikUygulamaAyarlari"
    private const val ANAHTAR_TEMA_KODU = "secili_tema_kodu"
    private const val ANAHTAR_DIL_KODU = "secili_dil_kodu"

    /**
     * Desteklenen görünüm teması seçenekleri.
     * Varsayılan olarak klasik SahaMatik krem-yeşil kimliğini korumak için [ACIK] seçilir.
     */
    enum class TemaSecenegi(val kod: String, val geceModuDegeri: Int) {
        ACIK("ACIK", AppCompatDelegate.MODE_NIGHT_NO),
        KOYU("KOYU", AppCompatDelegate.MODE_NIGHT_YES),
        SISTEM("SISTEM", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);

        companion object {
            fun koddanBul(kod: String?): TemaSecenegi {
                return entries.firstOrNull { it.kod == kod } ?: ACIK
            }
        }
    }

    /**
     * Desteklenen uygulama dilleri ve BCP-47 dil etiketleri.
     */
    enum class DilSecenegi(val dilKodu: String) {
        TURKCE("tr"),
        INGILIZCE("en"),
        ARAPCA("ar");

        companion object {
            fun koddanBul(kod: String?): DilSecenegi {
                val temiz = kod?.lowercase()?.take(2) ?: "tr"
                return entries.firstOrNull { it.dilKodu == temiz } ?: TURKCE
            }
        }
    }

    private fun tercihleriGetir(baglam: Context): SharedPreferences {
        return baglam.getSharedPreferences(TERCIH_DOSYA_ADI, Context.MODE_PRIVATE)
    }

    /**
     * Kayıtlı tema seçeneğini okur; kayıt yoksa varsayılan [TemaSecenegi.ACIK] döner.
     */
    fun seciliTemayiGetir(baglam: Context): TemaSecenegi {
        val kod = tercihleriGetir(baglam).getString(ANAHTAR_TEMA_KODU, TemaSecenegi.ACIK.kod)
        return TemaSecenegi.koddanBul(kod)
    }

    /**
     * Yeni tema tercihini kalıcı olarak kaydeder ve anında tüm ekranlara uygular.
     */
    fun temayiKaydetVeUygula(baglam: Context, tema: TemaSecenegi) {
        tercihleriGetir(baglam).edit().putString(ANAHTAR_TEMA_KODU, tema.kod).apply()
        AppCompatDelegate.setDefaultNightMode(tema.geceModuDegeri)
    }

    /**
     * Uygulama başlangıcında ([com.example.sahamatik_lig.SahaMatikApp]) kayıtlı temayı yükler.
     * Böylece ilk açılışta ekran yanıp sönmesi (theme flicker) yaşanmaz.
     */
    fun kayitliTemayiUygula(baglam: Context) {
        val tema = seciliTemayiGetir(baglam)
        AppCompatDelegate.setDefaultNightMode(tema.geceModuDegeri)
    }

    /**
     * Aktif uygulama dilini okur. Önce AppCompat yerel ayarına, boşsa yerel tercihe bakar.
     */
    fun seciliDiliGetir(baglam: Context): DilSecenegi {
        val aktifYereller = AppCompatDelegate.getApplicationLocales()
        if (!aktifYereller.isEmpty) {
            val etiket = aktifYereller.toLanguageTags()
            return DilSecenegi.koddanBul(etiket)
        }
        val kayitliKod = tercihleriGetir(baglam).getString(ANAHTAR_DIL_KODU, DilSecenegi.TURKCE.dilKodu)
        return DilSecenegi.koddanBul(kayitliKod)
    }

    /**
     * Seçilen dili kaydeder ve uygulamayı yeniden başlatmaya gerek kalmadan anında uygular.
     */
    fun diliKaydetVeUygula(baglam: Context, dil: DilSecenegi) {
        tercihleriGetir(baglam).edit().putString(ANAHTAR_DIL_KODU, dil.dilKodu).apply()
        val yeniYerelListesi = LocaleListCompat.forLanguageTags(dil.dilKodu)
        AppCompatDelegate.setApplicationLocales(yeniYerelListesi)
    }
}
