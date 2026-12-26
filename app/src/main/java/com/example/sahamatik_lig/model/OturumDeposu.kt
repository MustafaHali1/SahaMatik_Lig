package com.example.sahamatik_lig.model

import android.content.Context
import android.content.SharedPreferences

/**
 * Cihaz içi (yerel) kullanıcı oturum bilgilerini yöneten tek sorumluluklu depo sınıfı.
 *
 * Güvenlik Kuralı (GEMINI.md):
 * - Activity ve Fragment sınıfları doğrudan SharedPreferences'a erişmez; tüm yerel oturum
 *   işlemleri bu sınıf üzerinden yürütülür.
 * - Düz metin şifre hiçbir zaman cihazda saklanmaz; yalnızca şifrenin tanımlı olup
 *   olmadığını belirten `sifre_tanimli_mi` bayrağı tutulur.
 */
object OturumDeposu {

    private const val TERCIH_DOSYA_ADI = "SahamatikUserPrefs"
    private const val ANAHTAR_PROFIL_VAR_MI = "kullanici_profil_var_mi"
    private const val ANAHTAR_KULLANICI_ADI = "profil_username"
    private const val ANAHTAR_ISIM = "profil_isim"
    private const val ANAHTAR_MEVKI = "profil_mevki"
    private const val ANAHTAR_FORMA_NO = "profil_forma_no"
    private const val ANAHTAR_FOTO_URI = "profil_foto_uri"
    private const val ANAHTAR_SIFRE_TANIMLI_MI = "profil_sifre_tanimli_mi"
    private const val ANAHTAR_ESKI_DUZ_SIFRE = "profil_sifre"
    private const val ANAHTAR_UID = "profil_uid"
    private const val ANAHTAR_EPOSTA = "profil_eposta"
    private const val ANAHTAR_BIYOMETRIK = "biyometrik_aktif_mi"

    /**
     * Uygulamaya özel SharedPreferences örneğini döndürür.
     */
    private fun tercihleriGetir(baglam: Context): SharedPreferences {
        return baglam.getSharedPreferences(TERCIH_DOSYA_ADI, Context.MODE_PRIVATE)
    }

    /**
     * Cihazda kayıtlı aktif bir oyuncu oturumu olup olmadığını kontrol eder.
     */
    fun oturumVarMi(baglam: Context): Boolean {
        return tercihleriGetir(baglam).getBoolean(ANAHTAR_PROFIL_VAR_MI, false)
    }

    /**
     * Cihazdaki yerel oturumda şifre tanımlanmış mı bilgisini döndürür.
     * Eski sürümden kalan düz metin şifre varsa onu da geçerli kabul edip temizler.
     */
    fun sifreTanimliMi(baglam: Context): Boolean {
        val tercihler = tercihleriGetir(baglam)
        if (tercihler.getBoolean(ANAHTAR_SIFRE_TANIMLI_MI, false)) {
            return true
        }
        // Eski sürümden kalan düz metin şifre varsa güvenlik için temizlenir ve bayrağa çevrilir
        val eskiSifre = tercihler.getString(ANAHTAR_ESKI_DUZ_SIFRE, "") ?: ""
        return if (eskiSifre.isNotBlank()) {
            tercihler.edit()
                .putBoolean(ANAHTAR_SIFRE_TANIMLI_MI, true)
                .remove(ANAHTAR_ESKI_DUZ_SIFRE)
                .apply()
            true
        } else {
            false
        }
    }

    /**
     * Giriş yapan veya yeni profil oluşturan oyuncunun oturum bilgilerini cihaza kaydeder.
     */
    fun oturumKaydet(
        baglam: Context,
        kullaniciAdi: String,
        isim: String,
        mevki: String,
        formaNo: Int,
        profilFotoUri: String = "",
        sifreTanimliMi: Boolean = false,
        uid: String = "",
        eposta: String = ""
    ) {
        val duzenleyici = tercihleriGetir(baglam).edit()
            .putBoolean(ANAHTAR_PROFIL_VAR_MI, true)
            .putString(ANAHTAR_KULLANICI_ADI, kullaniciAdi)
            .putString(ANAHTAR_ISIM, isim)
            .putString(ANAHTAR_MEVKI, mevki)
            .putInt(ANAHTAR_FORMA_NO, formaNo)
            .putString(ANAHTAR_FOTO_URI, profilFotoUri)
            // Eski sürümden kalma düz metin şifre varsa her kayıtta mutlaka silinir
            .remove(ANAHTAR_ESKI_DUZ_SIFRE)

        if (sifreTanimliMi) {
            duzenleyici.putBoolean(ANAHTAR_SIFRE_TANIMLI_MI, true)
        }
        if (uid.isNotBlank()) {
            duzenleyici.putString(ANAHTAR_UID, uid)
        }
        if (eposta.isNotBlank()) {
            duzenleyici.putString(ANAHTAR_EPOSTA, eposta)
        }
        duzenleyici.apply()
    }

    /**
     * Biyometrik doğrulama (parmak izi / yüz kilidi) tercihini kaydeder veya okur.
     */
    fun biyometrikAktifMi(baglam: Context): Boolean {
        return tercihleriGetir(baglam).getBoolean(ANAHTAR_BIYOMETRIK, false)
    }

    fun biyometrikTercihiKaydet(baglam: Context, aktif: Boolean) {
        tercihleriGetir(baglam).edit().putBoolean(ANAHTAR_BIYOMETRIK, aktif).apply()
    }

    /**
     * Cihazdaki tüm yerel oturum verilerini temizler (Çıkış yapma veya buluttan silinen hesap).
     */
    fun oturumTemizle(baglam: Context) {
        tercihleriGetir(baglam).edit().clear().apply()
    }

    /**
     * Cihazda kayıtlı yerel oyuncu profilini okur. Oturum yoksa null döndürür.
     */
    fun yerelOyuncuGetir(baglam: Context): Oyuncu? {
        val tercihler = tercihleriGetir(baglam)
        if (!tercihler.getBoolean(ANAHTAR_PROFIL_VAR_MI, false)) return null

        // Eğer eski sürümden kalma düz metin şifre varsa bellekten okurken bile temizle
        val eskiSifre = tercihler.getString(ANAHTAR_ESKI_DUZ_SIFRE, "") ?: ""
        if (eskiSifre.isNotBlank()) {
            tercihler.edit()
                .putBoolean(ANAHTAR_SIFRE_TANIMLI_MI, true)
                .remove(ANAHTAR_ESKI_DUZ_SIFRE)
                .apply()
        }

        return Oyuncu(
            username = tercihler.getString(ANAHTAR_KULLANICI_ADI, "") ?: "",
            isim = tercihler.getString(ANAHTAR_ISIM, "") ?: "",
            mevki = tercihler.getString(ANAHTAR_MEVKI, "Forvet") ?: "Forvet",
            formaNo = tercihler.getInt(ANAHTAR_FORMA_NO, 10),
            profilFotoUri = tercihler.getString(ANAHTAR_FOTO_URI, "") ?: "",
            sifre = "", // Güvenlik kuralı gereği düz metin şifre bellekte/yerelde tutulmaz
            uid = tercihler.getString(ANAHTAR_UID, "") ?: "",
            eposta = tercihler.getString(ANAHTAR_EPOSTA, "") ?: ""
        )
    }
}
