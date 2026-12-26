package com.example.sahamatik_lig.util

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogHesapSilmeBinding
import com.example.sahamatik_lig.databinding.DialogKurtarmaEpostaBinding
import com.example.sahamatik_lig.databinding.DialogSifreDegistirBinding
import com.example.sahamatik_lig.model.KimlikDeposu
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.view.MainActivity

/**
 * Güvenlik ve Giriş alt ekranındaki (`GuvenlikAyarlariActivity`) şifre değiştirme,
 * kurtarma e-postası bağlama ve parmak izi uygulama kilidi işlemlerinin tamamını
 * Activity dışından yöneten yardımcı sınıf.
 *
 * Mimari ve Güvenlik Kuralları (GEMINI.md):
 * - Activity içinde hiçbir doğrulama, Firestore sorgusu veya AlertDialog kurulumu bulunmaz.
 * - Şifre değiştirme ve kurtarma e-postası bağlama işlemleri mutlaka **Mevcut Şifre**
 *   doğrulamasından geçer; rastgele düz metin şifre otomatik doldurulmaz.
 * - Kurtarma e-postası yalnızca yerel kayda değil, gerçek şifre sıfırlama bağlantısı
 *   gönderilebilmesi için Firebase Authentication servisine de bağlanır.
 */
object GuvenlikIslemleriYardimcisi {

    /**
     * Güvenlik ve Giriş ekranının anlık görünüm durumunu taşıyan veri modeli.
     */
    data class GuvenlikEkranDurumu(
        val kurtarmaEpostasiOzeti: String,
        val biyometrikAcikMi: Boolean
    )

    /**
     * Yerel oturum ve cihaz biyometrik desteğini kontrol ederek ekran durumunu üretir.
     */
    fun ekranDurumuOlustur(baglam: Context): GuvenlikEkranDurumu {
        val yerelOyuncu = OturumDeposu.yerelOyuncuGetir(baglam)
        val epostaOzeti = yerelOyuncu?.eposta?.takeIf { it.isNotBlank() }
            ?: baglam.getString(R.string.ayarlar_kurtarma_eposta_ekle)

        val cihazDestekli = BiyometrikYardimcisi.cihazDestekliyorMu(baglam)
        if (!cihazDestekli && OturumDeposu.biyometrikAktifMi(baglam)) {
            // Cihazdan ekran kilidi/parmak izi kaldırılmışsa bayrağı senkronize kapat
            OturumDeposu.biyometrikTercihiKaydet(baglam, false)
        }
        val biyometrikAcik = cihazDestekli && OturumDeposu.biyometrikAktifMi(baglam)

        return GuvenlikEkranDurumu(
            kurtarmaEpostasiOzeti = epostaOzeti,
            biyometrikAcikMi = biyometrikAcik
        )
    }

    /**
     * Mevcut şifre doğrulamalı, yeni şifre ve yeni şifre tekrar kontrollü şifre değiştirme
     * bulutunu açar. Başarılı olduğunda hem Firestore PBKDF2 özetini hem de varsa
     * Firebase Auth şifresini günceller.
     */
    fun sifreDegistirmeBulutuGoster(
        activity: AppCompatActivity,
        onGuncellendi: () -> Unit = {}
    ) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(activity, activity.getString(R.string.ayarlar_giris_yapilmamis), Toast.LENGTH_SHORT).show()
            return
        }

        val binding = DialogSifreDegistirBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(binding.root)
            .create()

        var sifrelerGorunurMu = false
        sifreAlanlariniMaskele(
            alanlar = listOf(binding.etMevcutSifre, binding.etYeniSifre, binding.etYeniSifreTekrar),
            gorunurMu = false
        )

        binding.btnSifreleriGosterGizle.setOnClickListener {
            sifrelerGorunurMu = !sifrelerGorunurMu
            sifreAlanlariniMaskele(
                alanlar = listOf(binding.etMevcutSifre, binding.etYeniSifre, binding.etYeniSifreTekrar),
                gorunurMu = sifrelerGorunurMu
            )
            binding.btnSifreleriGosterGizle.text = activity.getString(
                if (sifrelerGorunurMu) R.string.gizle else R.string.goster
            )
        }

        // Yeni şifre yazılırken 8 karakter + harf/rakam/sembol kurallarını canlı göster
        binding.etYeniSifre.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                binding.tvSifreHataMesaji.visibility = View.GONE
                val girilen = s?.toString()?.trim() ?: ""
                if (girilen.isEmpty()) {
                    binding.tvYeniSifreKuralDurumu.visibility = View.GONE
                    return
                }
                val sonuc = SifreYoneticisi.sifreDogrula(girilen)
                binding.tvYeniSifreKuralDurumu.visibility = View.VISIBLE
                binding.tvYeniSifreKuralDurumu.text = sonuc.mesaj
                val renk = if (sonuc.gecerliMi) R.color.successGreen else R.color.textSecondary
                binding.tvYeniSifreKuralDurumu.setTextColor(ContextCompat.getColor(activity, renk))
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnIptal.setOnClickListener { dialog.dismiss() }

        binding.btnKaydet.setOnClickListener {
            val mevcutSifre = binding.etMevcutSifre.text?.toString()?.trim() ?: ""
            val yeniSifre = binding.etYeniSifre.text?.toString()?.trim() ?: ""
            val yeniSifreTekrar = binding.etYeniSifreTekrar.text?.toString()?.trim() ?: ""

            when (SifreYoneticisi.sifreDegisiminiDenetle(mevcutSifre, yeniSifre, yeniSifreTekrar)) {
                SifreYoneticisi.SifreDegisimDurumu.MEVCUT_SIFRE_BOS -> {
                    hataSatiriniGoster(binding.tvSifreHataMesaji, activity.getString(R.string.mevcut_sifre_ipucu))
                    return@setOnClickListener
                }
                SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_KURALLARA_UYMADIGI_ICIN_GECERSIZ -> {
                    hataSatiriniGoster(binding.tvSifreHataMesaji, SifreYoneticisi.sifreDogrula(yeniSifre).mesaj)
                    return@setOnClickListener
                }
                SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_TEKRARI_UYUSMUYOR -> {
                    hataSatiriniGoster(binding.tvSifreHataMesaji, activity.getString(R.string.sifre_tekrar_uyusmuyor))
                    return@setOnClickListener
                }
                SifreYoneticisi.SifreDegisimDurumu.YENI_SIFRE_MEVCUTLA_AYNI -> {
                    hataSatiriniGoster(binding.tvSifreHataMesaji, activity.getString(R.string.yeni_sifre_eskisiyle_ayni))
                    return@setOnClickListener
                }
                SifreYoneticisi.SifreDegisimDurumu.MEVCUT_SIFRE_HATALI -> {
                    hataSatiriniGoster(binding.tvSifreHataMesaji, activity.getString(R.string.mevcut_sifre_hatali))
                    return@setOnClickListener
                }
                SifreYoneticisi.SifreDegisimDurumu.GECERLI -> Unit
            }

            // Çift tıklamayı önlemek için butonu kilitle
            binding.tvSifreHataMesaji.visibility = View.GONE
            binding.btnKaydet.isEnabled = false
            binding.btnKaydet.text = activity.getString(R.string.isleniyor)

            KimlikDeposu.mevcutSifreyiDogrula(yerel.username, mevcutSifre) { dogruMu, bulutOyuncu ->
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread

                    if (!dogruMu) {
                        binding.btnKaydet.isEnabled = true
                        binding.btnKaydet.text = activity.getString(R.string.kaydet)
                        hataSatiriniGoster(binding.tvSifreHataMesaji, activity.getString(R.string.mevcut_sifre_hatali))
                        return@runOnUiThread
                    }

                    KimlikDeposu.oyuncuSifreGuncelle(
                        username = yerel.username,
                        yeniSifre = yeniSifre,
                        onSuccess = {
                            val kayitliEposta = (bulutOyuncu?.eposta ?: "").ifBlank { yerel.eposta }
                            if (kayitliEposta.isNotBlank()) {
                                // Kurtarma e-postası varsa Firebase Auth şifresini de senkronize et
                                FirebaseAuthYardimcisi.aktifKullaniciSifresiniGuncelle(
                                    eposta = kayitliEposta,
                                    mevcutSifre = mevcutSifre,
                                    yeniSifre = yeniSifre
                                ) { guncelUid ->
                                    activity.runOnUiThread {
                                        if (guncelUid.isNotBlank() && yerel.uid.isBlank()) {
                                            OturumDeposu.oturumKaydet(
                                                baglam = activity,
                                                kullaniciAdi = yerel.username,
                                                isim = yerel.isim,
                                                mevki = yerel.mevki,
                                                formaNo = yerel.formaNo,
                                                profilFotoUri = yerel.profilFotoUri,
                                                sifreTanimliMi = true,
                                                uid = guncelUid,
                                                eposta = kayitliEposta
                                            )
                                        }
                                        dialog.dismiss()
                                        Toast.makeText(
                                            activity,
                                            activity.getString(R.string.ayarlar_sifre_guncellendi),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onGuncellendi()
                                    }
                                }
                            } else {
                                activity.runOnUiThread {
                                    dialog.dismiss()
                                    Toast.makeText(
                                        activity,
                                        activity.getString(R.string.ayarlar_sifre_guncellendi),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onGuncellendi()
                                }
                            }
                        },
                        onError = { hata ->
                            activity.runOnUiThread {
                                binding.btnKaydet.isEnabled = true
                                binding.btnKaydet.text = activity.getString(R.string.kaydet)
                                hataSatiriniGoster(
                                    binding.tvSifreHataMesaji,
                                    hata.localizedMessage ?: "Şifre güncellenemedi."
                                )
                            }
                        }
                    )
                }
            }
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Mevcut şifreyi doğrulayarak kurtarma e-postasını hem Firebase Authentication servisine
     * hem de Firestore/yerel oturuma bağlayan bulutu açar.
     */
    fun kurtarmaEpostasiBulutuGoster(
        activity: AppCompatActivity,
        onGuncellendi: () -> Unit = {}
    ) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(activity, activity.getString(R.string.ayarlar_giris_yapilmamis), Toast.LENGTH_SHORT).show()
            return
        }

        val binding = DialogKurtarmaEpostaBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(binding.root)
            .create()

        if (yerel.eposta.isNotBlank()) {
            binding.etKurtarmaEpostasi.setText(yerel.eposta)
            binding.etKurtarmaEpostasi.setSelection(yerel.eposta.length)
        }

        var sifreGorunurMu = false
        sifreAlanlariniMaskele(listOf(binding.etMevcutSifreDogrulama), gorunurMu = false)

        binding.btnSifreGosterGizle.setOnClickListener {
            sifreGorunurMu = !sifreGorunurMu
            sifreAlanlariniMaskele(listOf(binding.etMevcutSifreDogrulama), gorunurMu = sifreGorunurMu)
            binding.btnSifreGosterGizle.text = activity.getString(
                if (sifreGorunurMu) R.string.gizle else R.string.goster
            )
        }

        binding.btnIptal.setOnClickListener { dialog.dismiss() }

        binding.btnKaydet.setOnClickListener {
            val girilenEposta = binding.etKurtarmaEpostasi.text?.toString()?.trim()?.lowercase() ?: ""
            val mevcutSifre = binding.etMevcutSifreDogrulama.text?.toString()?.trim() ?: ""

            if (!FirebaseAuthYardimcisi.epostaGecerliMi(girilenEposta)) {
                hataSatiriniGoster(binding.tvEpostaHataMesaji, "Lütfen geçerli bir e-posta adresi girin.")
                return@setOnClickListener
            }

            if (mevcutSifre.isEmpty()) {
                hataSatiriniGoster(binding.tvEpostaHataMesaji, activity.getString(R.string.mevcut_sifre_ipucu))
                return@setOnClickListener
            }

            binding.tvEpostaHataMesaji.visibility = View.GONE
            binding.btnKaydet.isEnabled = false
            binding.btnKaydet.text = activity.getString(R.string.isleniyor)

            // 1. Önce kullanıcının mevcut şifresini doğrula
            KimlikDeposu.mevcutSifreyiDogrula(yerel.username, mevcutSifre) { dogruMu, bulutOyuncu ->
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread

                    if (!dogruMu) {
                        binding.btnKaydet.isEnabled = true
                        binding.btnKaydet.text = activity.getString(R.string.kaydet)
                        hataSatiriniGoster(binding.tvEpostaHataMesaji, activity.getString(R.string.mevcut_sifre_hatali))
                        return@runOnUiThread
                    }

                    // 2. Şifre sıfırlama e-postasının gerçekten çalışması için Firebase Auth kaydını oluştur/bağla
                    FirebaseAuthYardimcisi.epostaIleKayitVeyaBagla(
                        eposta = girilenEposta,
                        sifre = mevcutSifre,
                        onBasarili = { baglananUid ->
                            val kesinUid = baglananUid.ifBlank { bulutOyuncu?.uid ?: yerel.uid }

                            OturumDeposu.oturumKaydet(
                                baglam = activity,
                                kullaniciAdi = yerel.username,
                                isim = yerel.isim,
                                mevki = yerel.mevki,
                                formaNo = yerel.formaNo,
                                profilFotoUri = yerel.profilFotoUri,
                                sifreTanimliMi = true,
                                uid = kesinUid,
                                eposta = girilenEposta
                            )

                            KimlikDeposu.oyuncuKurtarmaEpostasiGuncelle(
                                username = yerel.username,
                                uid = kesinUid,
                                yeniEposta = girilenEposta,
                                onBasarili = {
                                    activity.runOnUiThread {
                                        dialog.dismiss()
                                        Toast.makeText(
                                            activity,
                                            activity.getString(R.string.ayarlar_eposta_guncellendi),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onGuncellendi()
                                    }
                                },
                                onHata = { hata ->
                                    activity.runOnUiThread {
                                        binding.btnKaydet.isEnabled = true
                                        binding.btnKaydet.text = activity.getString(R.string.kaydet)
                                        val mesaj = if (hata.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) {
                                            "Bu e-posta başka bir hesapla eşleşmiş veya oturum yetkisi uyuşmuyor. Farklı bir e-posta deneyin."
                                        } else {
                                            hata.localizedMessage ?: "Kurtarma e-postası kaydedilemedi."
                                        }
                                        hataSatiriniGoster(binding.tvEpostaHataMesaji, mesaj)
                                    }
                                }
                            )
                        },
                        onHata = { authHatasi ->
                            activity.runOnUiThread {
                                binding.btnKaydet.isEnabled = true
                                binding.btnKaydet.text = activity.getString(R.string.kaydet)
                                hataSatiriniGoster(binding.tvEpostaHataMesaji, authHatasi)
                            }
                        }
                    )
                }
            }
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Uygulama parmak izi kilidini hem açarken hem de kapatırken biyometrik doğrulama
     * isteyerek güvenli biçimde değiştirir.
     */
    fun biyometrikKilidiDegistir(
        activity: AppCompatActivity,
        onSonuc: (kesinDurum: Boolean) -> Unit
    ) {
        if (!BiyometrikYardimcisi.cihazDestekliyorMu(activity)) {
            OturumDeposu.biyometrikTercihiKaydet(activity, false)
            Toast.makeText(
                activity,
                activity.getString(R.string.biyometrik_cihazda_yok),
                Toast.LENGTH_LONG
            ).show()
            onSonuc(false)
            return
        }

        val mevcutDurum = OturumDeposu.biyometrikAktifMi(activity)
        val hedefDurum = !mevcutDurum

        BiyometrikYardimcisi.kimlikDogrula(
            activity = activity,
            baslik = activity.getString(R.string.ayarlar_biyometrik_baslik),
            altBaslik = activity.getString(R.string.uygulama_kilidi_aciklama),
            onBasarili = {
                OturumDeposu.biyometrikTercihiKaydet(activity, hedefDurum)
                if (hedefDurum) {
                    BiyometrikYardimcisi.oturumKilidiniDogrulandiIsaretle()
                } else {
                    BiyometrikYardimcisi.oturumKilidiniSifirla()
                }
                val mesajRes = if (hedefDurum) R.string.biyometrik_aktif_edildi else R.string.biyometrik_kapatildi
                Toast.makeText(activity, activity.getString(mesajRes), Toast.LENGTH_SHORT).show()
                onSonuc(hedefDurum)
            },
            onHata = {
                // Kullanıcı iptal ettiğinde veya doğrulama tamamlanmadığında mevcut durum korunur
                onSonuc(mevcutDurum)
            }
        )
    }

    /**
     * Google Play zorunluluğu olan uygulama içi kalıcı hesap silme akışını başlatır.
     * Önce mevcut şifre doğrulanır, ardından ortak onay bulutuyla son onay alınarak
     * Firestore ve Firebase Auth kayıtları temizlenir.
     */
    fun hesapSilmeAkisiBaslat(activity: AppCompatActivity) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(activity, activity.getString(R.string.ayarlar_giris_yapilmamis), Toast.LENGTH_SHORT).show()
            return
        }

        val binding = DialogHesapSilmeBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(binding.root)
            .create()

        sifreAlanlariniMaskele(listOf(binding.etSilmeMevcutSifre), gorunurMu = false)
        binding.btnIptal.setOnClickListener { dialog.dismiss() }

        binding.btnHesabiSilOnayla.setOnClickListener {
            val mevcutSifre = binding.etSilmeMevcutSifre.text?.toString()?.trim() ?: ""
            if (mevcutSifre.isEmpty()) {
                hataSatiriniGoster(binding.tvSilmeHataMesaji, activity.getString(R.string.mevcut_sifre_ipucu))
                return@setOnClickListener
            }

            binding.tvSilmeHataMesaji.visibility = View.GONE
            binding.btnHesabiSilOnayla.isEnabled = false
            binding.btnHesabiSilOnayla.text = activity.getString(R.string.isleniyor)

            KimlikDeposu.mevcutSifreyiDogrula(yerel.username, mevcutSifre) { dogruMu, bulutOyuncu ->
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread

                    if (!dogruMu) {
                        binding.btnHesabiSilOnayla.isEnabled = true
                        binding.btnHesabiSilOnayla.text = activity.getString(R.string.hesap_sil_onay_buton)
                        hataSatiriniGoster(binding.tvSilmeHataMesaji, activity.getString(R.string.mevcut_sifre_hatali))
                        return@runOnUiThread
                    }

                    dialog.dismiss()
                    OnayBulutuYardimcisi.tekliOnayGoster(
                        baglam = activity,
                        baslik = activity.getString(R.string.hesap_sil_son_baslik),
                        aciklama = activity.getString(R.string.hesap_sil_son_aciklama),
                        onayMetni = activity.getString(R.string.hesap_sil_onay_buton),
                        tehlikeliIslemMi = true,
                        onOnaylandi = {
                            val kesinUid = (bulutOyuncu?.uid ?: "").ifBlank { yerel.uid }
                            val kesinEposta = (bulutOyuncu?.eposta ?: "").ifBlank { yerel.eposta }

                            KimlikDeposu.hesabiKaliciSil(
                                username = yerel.username,
                                uid = kesinUid,
                                onBasarili = {
                                    FirebaseAuthYardimcisi.aktifKullaniciyiSil(
                                        eposta = kesinEposta,
                                        mevcutSifre = mevcutSifre,
                                        onBasarili = {
                                            activity.runOnUiThread {
                                                BiyometrikYardimcisi.oturumKilidiniSifirla()
                                                OturumDeposu.oturumTemizle(activity)
                                                Toast.makeText(
                                                    activity,
                                                    activity.getString(R.string.hesap_silindi_mesaji),
                                                    Toast.LENGTH_LONG
                                                ).show()
                                                val yonlendirme = Intent(activity, MainActivity::class.java).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                                }
                                                activity.startActivity(yonlendirme)
                                                activity.finish()
                                            }
                                        },
                                        onHata = { authHatasi ->
                                            activity.runOnUiThread {
                                                BiyometrikYardimcisi.oturumKilidiniSifirla()
                                                OturumDeposu.oturumTemizle(activity)
                                                Toast.makeText(activity, authHatasi, Toast.LENGTH_LONG).show()
                                                val yonlendirme = Intent(activity, MainActivity::class.java).apply {
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                                }
                                                activity.startActivity(yonlendirme)
                                                activity.finish()
                                            }
                                        }
                                    )
                                },
                                onHata = { hata ->
                                    activity.runOnUiThread {
                                        Toast.makeText(
                                            activity,
                                            hata.localizedMessage ?: "Hesap silinemedi.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Şifre giriş alanlarının görünürlüğünü yazı tipini ve imleç konumunu bozmadan günceller.
     */
    private fun sifreAlanlariniMaskele(alanlar: List<EditText>, gorunurMu: Boolean) {
        val girdiTipi = if (gorunurMu) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        alanlar.forEach { girdi ->
            val imlec = girdi.selectionEnd.coerceAtLeast(0)
            girdi.inputType = girdiTipi
            girdi.typeface = Typeface.DEFAULT
            val uzunluk = girdi.text?.length ?: 0
            girdi.setSelection(imlec.coerceAtMost(uzunluk))
        }
    }

    private fun hataSatiriniGoster(hedef: android.widget.TextView, mesaj: String) {
        hedef.text = mesaj
        hedef.visibility = View.VISIBLE
    }
}
