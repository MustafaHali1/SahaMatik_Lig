package com.example.sahamatik_lig.util

import android.content.Context
import android.os.Build
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogSilmeOnayiBinding
import com.example.sahamatik_lig.model.OturumDeposu

/**
 * Cihaz içi parmak izi, yüz tanıma veya ekran kilidi doğrulamasını ve uygulama açılış
 * kilidini tüm Android sürümleriyle (API 24–36 ve MIUI/HyperOS dahil) uyumlu yöneten sınıf.
 *
 * Kritik Teknik Kural:
 * - Android 10 (API 29) ve altında `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` bayrağı
 *   `androidx.biometric:1.1.0` içinde desteklenmediğinden sürüme ve cihazda kayıtlı
 *   biyometrik sınıfına göre dinamik doğrulayıcı seçilir.
 * - `onAuthenticationFailed` (ilk yanlış parmak okutma) sırasında sistem penceresi açık
 *   kaldığından erken hata döndürülmez; yalnızca kullanıcı iptal ettiğinde veya kilitlendiğinde
 *   (`onAuthenticationError`) hata geri çağrısı tetiklenir.
 */
object BiyometrikYardimcisi {

    /** Uygulama süreci (process) boyunca açılış kilidinin doğrulanıp doğrulanmadığını tutar. */
    private var buOturumdaAcilisDogrulandiMi: Boolean = false

    /**
     * Cihazın desteklediği ve kullanıcının kayıt ettiği en uygun doğrulama modunu seçer.
     * Hiçbir biyometrik veya ekran kilidi kayıtlı değilse `null` döner.
     */
    private fun desteklenenDogrulamaTipiniBul(baglam: Context): Int? {
        val yonetici = BiometricManager.from(baglam)

        // 1) Android 11+ (API 30+): Güçlü biyometrik + Ekran kilidi (PIN/Desen)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val gucluVePin = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (yonetici.canAuthenticate(gucluVePin) == BiometricManager.BIOMETRIC_SUCCESS) {
                return gucluVePin
            }
        }

        // 2) Tüm API sürümleri: Kayıtlı parmak izi / yüz tanıma (BIOMETRIC_WEAK hem Strong hem Weak kapsar)
        val biyometrik = BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (yonetici.canAuthenticate(biyometrik) == BiometricManager.BIOMETRIC_SUCCESS) {
            return biyometrik
        }

        // 3) Android 11+ yalnızca ekran kilidi (PIN/Desen) varsa
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sadecePin = BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (yonetici.canAuthenticate(sadecePin) == BiometricManager.BIOMETRIC_SUCCESS) {
                return sadecePin
            }
        }

        return null
    }

    /**
     * Cihazda kullanılabilir bir parmak izi, yüz kilidi veya ekran kilidi olup olmadığını döndürür.
     */
    fun cihazDestekliyorMu(baglam: Context): Boolean {
        return desteklenenDogrulamaTipiniBul(baglam) != null
    }

    /**
     * Kullanıcıdan parmak izi veya cihaz ekran kilidi doğrulaması ister.
     */
    fun kimlikDogrula(
        activity: FragmentActivity,
        baslik: String = activity.getString(R.string.ayarlar_biyometrik_baslik),
        altBaslik: String = activity.getString(R.string.uygulama_kilidi_aciklama),
        onBasarili: () -> Unit,
        onHata: (String) -> Unit = {}
    ) {
        val secilenTip = desteklenenDogrulamaTipiniBul(activity)
        if (secilenTip == null) {
            onHata(activity.getString(R.string.biyometrik_cihazda_yok))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onBasarili()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onHata(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // Sistem biyometrik penceresi kullanıcıya tekrar deneme hakkı verir; burada kapatılmaz.
                }
            }
        )

        try {
            val olusturucu = BiometricPrompt.PromptInfo.Builder()
                .setTitle(baslik)
                .setSubtitle(altBaslik)
                .setAllowedAuthenticators(secilenTip)

            // DEVICE_CREDENTIAL içermeyen modlarda iptal butonu zorunludur
            val pinIceriyorMu = (secilenTip and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0
            if (!pinIceriyorMu) {
                olusturucu.setNegativeButtonText(activity.getString(R.string.vazgec))
            }

            prompt.authenticate(olusturucu.build())
        } catch (hata: Exception) {
            onHata(hata.localizedMessage ?: activity.getString(R.string.biyometrik_cihazda_yok))
        }
    }

    /**
     * Oturum kapatıldığında veya kilit sıfırlandığında doğrulama bayrağını temizler.
     */
    fun oturumKilidiniSifirla() {
        buOturumdaAcilisDogrulandiMi = false
    }

    /**
     * Kullanıcı ayarlar ekranında parmak izini az önce doğrulayarak kilidi aktif ettiğinde,
     * aynı oturum içinde ana ekrana dönerken tekrar kilit sorulmaması için oturumu doğrulanmış işaretler.
     */
    fun oturumKilidiniDogrulandiIsaretle() {
        buOturumdaAcilisDogrulandiMi = true
    }

    /**
     * Kullanıcı Ayarlar'dan "Uygulama Parmak İzi Kilidi"ni açmışsa, uygulama açılışında
     * kapatılamayan kilit kartını gösterir ve parmak izi doğrulaması ister.
     */
    fun uygulamaAcilisKilidiKontrolEt(
        activity: AppCompatActivity,
        onAcildi: () -> Unit = {}
    ) {
        if (buOturumdaAcilisDogrulandiMi) {
            onAcildi()
            return
        }
        if (!OturumDeposu.oturumVarMi(activity) || !OturumDeposu.biyometrikAktifMi(activity)) {
            onAcildi()
            return
        }
        if (!cihazDestekliyorMu(activity)) {
            // Kullanıcı telefon ayarlarından parmak izini sildiyse kilitte sıkışmaması için devre dışı bırakılır
            OturumDeposu.biyometrikTercihiKaydet(activity, false)
            onAcildi()
            return
        }

        val kilitBinding = DialogSilmeOnayiBinding.inflate(LayoutInflater.from(activity))
        val kilitDialog = AlertDialog.Builder(activity)
            .setView(kilitBinding.root)
            .setCancelable(false)
            .create()

        kilitBinding.tvOnayAdimEtiketi.text = activity.getString(R.string.marka_ust_baslik)
        kilitBinding.tvSilmeBaslik.text = activity.getString(R.string.uygulama_kilidi_baslik)
        kilitBinding.tvSilmeAciklama.text = activity.getString(R.string.uygulama_kilidi_aciklama)
        kilitBinding.btnSilIptal.text = activity.getString(R.string.vazgec)
        kilitBinding.btnSilOnay.text = activity.getString(R.string.uygulama_kilidi_ac_buton)
        kilitBinding.btnSilOnay.setBackgroundResource(R.drawable.bg_dialog_btn_primary)

        val dogrulamayiBaslat = {
            kimlikDogrula(
                activity = activity,
                baslik = activity.getString(R.string.uygulama_kilidi_baslik),
                altBaslik = activity.getString(R.string.uygulama_kilidi_aciklama),
                onBasarili = {
                    buOturumdaAcilisDogrulandiMi = true
                    kilitDialog.dismiss()
                    onAcildi()
                }
            )
        }

        kilitBinding.btnSilOnay.setOnClickListener { dogrulamayiBaslat() }
        kilitBinding.btnSilIptal.setOnClickListener { activity.finishAffinity() }

        kilitDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        kilitDialog.show()
        dogrulamayiBaslat()
    }
}
