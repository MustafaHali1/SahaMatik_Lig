package com.example.sahamatik_lig.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import com.example.sahamatik_lig.R
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Web sitesinden APK dağıtan kullanıcıların yeni sürümlerden haberdar olması için
 * Firestore `uygulamaAyar/genel` dokümanını okuyarak sürüm kontrolü yapan yardımcı sınıf.
 *
 * Beklenen Firestore doküman alanları (`uygulamaAyar/genel`):
 * - `sonSurumKodu` (`Long`): Karşılaştırılacak güncel `versionCode`
 * - `sonSurumAdi` (`String`): Kullanıcıya gösterilecek sürüm etiketi (ör. "1.1")
 * - `indirmeUrl` (`String`): Yeni APK indirme sayfası veya doğrudan APK bağlantısı
 * - `duyuruNotu` (`String`): Yenilik açıklaması
 * - `zorunluGuncellemeMi` (`Boolean`): `true` ise "Daha Sonra" butonu gizlenir
 */
object SurumKontrolYardimcisi {

    /** Aynı uygulama oturumunda kullanıcı "Daha Sonra" dediyse tekrar rahatsız etmemek için tutulur. */
    private var buOturumdaSorulduMu: Boolean = false

    /**
     * Saf Kotlin sürüm karşılaştırması: Sunucudaki sürüm kodu cihazdaki yüklü koddan büyükse `true` döner.
     */
    fun guncellemeGerekliMi(mevcutSurumKodu: Long, hedefSurumKodu: Long): Boolean {
        if (mevcutSurumKodu <= 0L || hedefSurumKodu <= 0L) return false
        return hedefSurumKodu > mevcutSurumKodu
    }

    /**
     * Yalnızca güvenli (`https://` veya `http://`) indirme adreslerini kabul eder.
     */
    fun indirmeAdresiGecerliMi(url: String): Boolean {
        val temiz = url.trim().lowercase()
        return temiz.startsWith("https://") || temiz.startsWith("http://")
    }

    /**
     * Arka planda Firestore `uygulamaAyar/genel` kaydını kontrol eder; yeni sürüm varsa
     * kullanıcıya oval güncelleme penceresini gösterir. Hata durumunda sessizce geçer.
     */
    fun guncellemeyiKontrolEt(activity: AppCompatActivity) {
        if (buOturumdaSorulduMu) return

        val mevcutSurumKodu = mevcutSurumKodunuAl(activity)
        FirebaseFirestore.getInstance()
            .collection("uygulamaAyar")
            .document("genel")
            .get()
            .addOnSuccessListener { belge ->
                if (!belge.exists() || activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener

                val hedefSurumKodu = belge.getLong("sonSurumKodu") ?: 0L
                val indirmeUrl = belge.getString("indirmeUrl")?.trim().orEmpty()
                if (!guncellemeGerekliMi(mevcutSurumKodu, hedefSurumKodu) || !indirmeAdresiGecerliMi(indirmeUrl)) {
                    return@addOnSuccessListener
                }

                val surumAdi = belge.getString("sonSurumAdi")?.takeIf { it.isNotBlank() }
                    ?: hedefSurumKodu.toString()
                val duyuruNotu = belge.getString("duyuruNotu")?.takeIf { it.isNotBlank() }
                    ?: activity.getString(R.string.guncelleme_varsayilan_not)
                val zorunluMu = belge.getBoolean("zorunluGuncellemeMi") ?: false

                buOturumdaSorulduMu = true
                guncellemeBulutunuGoster(activity, surumAdi, duyuruNotu, indirmeUrl, zorunluMu)
            }
    }

    private fun guncellemeBulutunuGoster(
        activity: AppCompatActivity,
        surumAdi: String,
        duyuruNotu: String,
        indirmeUrl: String,
        zorunluMu: Boolean
    ) {
        val builder = AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.guncelleme_baslik, surumAdi))
            .setMessage(duyuruNotu)
            .setCancelable(!zorunluMu)
            .setPositiveButton(activity.getString(R.string.guncelleme_buton)) { _, _ ->
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(indirmeUrl)))
                } catch (_: Exception) {
                    Toast.makeText(activity, activity.getString(R.string.ayarlar_gizlilik_acilamadi), Toast.LENGTH_SHORT).show()
                }
            }

        if (!zorunluMu) {
            builder.setNegativeButton(activity.getString(R.string.guncelleme_sonra), null)
        }

        builder.show()
    }

    private fun mevcutSurumKodunuAl(baglam: Context): Long {
        return try {
            val paketBilgisi = baglam.packageManager.getPackageInfo(baglam.packageName, 0)
            PackageInfoCompat.getLongVersionCode(paketBilgisi)
        } catch (_: Exception) {
            1L
        }
    }
}
