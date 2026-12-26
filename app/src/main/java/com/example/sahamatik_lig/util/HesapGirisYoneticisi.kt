package com.example.sahamatik_lig.util

import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogProfilOlusturBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.model.Oyuncu

/**
 * Kullanıcı hesap girişi, zorunlu şifre belirleme, bulut–cihaz oturum senkronizasyonu
 * ve çıkış onay süreçlerini yöneten sınıf.
 *
 * Mimari Kural (GEMINI.md):
 * - Activity/Fragment sınıfları dialog veya oturum doğrulama mantığı barındırmaz;
 *   tüm akış bu yönetici üzerinden yürütülür.
 */
object HesapGirisYoneticisi {

    /**
     * Uygulama açılışında yerel oturumu bulut (Firestore) ile doğrular:
     * 1) Hesap Firestore'dan silinmişse cihazdaki yerel oturumu temizler ve [onHesapSilindi] çağırır.
     * 2) Hesap aktif ancak şifresi yoksa kapatılamayan zorunlu şifre belirleme penceresini açar.
     * 3) Ağ hatası durumunda çevrimdışı deneyimi bozmamak için yerel oturumu korur.
     */
    fun sifreEksikseZorunluBelirlet(
        activity: AppCompatActivity,
        onTamamlandi: () -> Unit = {},
        onHesapSilindi: () -> Unit = {}
    ) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity) ?: return
        if (yerel.username.isBlank()) return

        // Sunucudan hesabın silinip silinmediğini ve güncel şifre durumunu doğrula
        KadroRepository.hesapDurumunuDogrula(yerel.username) { durum ->
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread

                when (durum) {
                    is KadroRepository.HesapDurumSonucu.Silinmis -> {
                        // Buluttan silinen hesabın yerel oturumunu cihazdan temizle
                        BiyometrikYardimcisi.oturumKilidiniSifirla()
                        OturumDeposu.oturumTemizle(activity)
                        Toast.makeText(
                            activity,
                            "Hesabınız sunucudan kaldırıldığı için oturumunuz kapatıldı.",
                            Toast.LENGTH_LONG
                        ).show()
                        onHesapSilindi()
                    }
                    is KadroRepository.HesapDurumSonucu.AgHatasi -> {
                        // Çevrimdışı durumda yerel oturumu koru
                        if (OturumDeposu.sifreTanimliMi(activity)) {
                            onTamamlandi()
                        }
                    }
                    is KadroRepository.HesapDurumSonucu.Aktif -> {
                        val bulutOyuncu = durum.oyuncu
                        val bulutSifre = bulutOyuncu.sifre.trim()
                        if (bulutSifre.isNotEmpty()) {
                            // Eski kullanıcıda düz metin şifre kalmışsa açılışta sessizce PBKDF2 özetine yükselt
                            if (!SifreYoneticisi.ozetlenmisMi(bulutSifre)) {
                                KadroRepository.oyuncuSifreGuncelle(
                                    username = bulutOyuncu.username.ifEmpty { yerel.username },
                                    yeniSifre = bulutSifre
                                )
                            }
                            // Bulutta şifre varsa yerel oturumu güncel profil bilgileriyle senkronize et
                            OturumDeposu.oturumKaydet(
                                baglam = activity,
                                kullaniciAdi = bulutOyuncu.username.ifEmpty { yerel.username },
                                isim = bulutOyuncu.isim.ifEmpty { yerel.isim },
                                mevki = bulutOyuncu.mevki.ifEmpty { yerel.mevki },
                                formaNo = bulutOyuncu.formaNo,
                                profilFotoUri = bulutOyuncu.profilFotoUri.ifEmpty { yerel.profilFotoUri },
                                sifreTanimliMi = true,
                                uid = bulutOyuncu.uid.ifEmpty { yerel.uid },
                                eposta = bulutOyuncu.eposta.ifEmpty { yerel.eposta }
                            )
                            onTamamlandi()
                        } else {
                            // Bulutta şifre yoksa zorunlu şifre belirleme ekranını aç
                            zorunluSifreBelirlemeDialogAc(activity, bulutOyuncu, onTamamlandi)
                        }
                    }
                }
            }
        }
    }

    /**
     * Oyuncu detay ekranından çıkış yapılmak istendiğinde onay penceresi gösterir,
     * onaylanırsa yerel oturumu temizleyip ana ekrana yönlendirir.
     */
    fun cikisYapOnayiGoster(
        activity: AppCompatActivity,
        aktifKullaniciAdi: String,
        hedefEkran: Class<*>
    ) {
        val temizAd = aktifKullaniciAdi.removePrefix("@")
        OnayBulutuYardimcisi.tekliOnayGoster(
            baglam = activity,
            baslik = "Oturumu Kapat",
            aciklama = "Hesabınızdan çıkış yapmak istediğinize emin misiniz?\n\nDilediğiniz zaman @$temizAd kullanıcı adınız ve şifrenizle tekrar giriş yapabilirsiniz.",
            onayMetni = "Çıkış Yap",
            tehlikeliIslemMi = true,
            onOnaylandi = {
                BiyometrikYardimcisi.oturumKilidiniSifirla()
                FirebaseAuthYardimcisi.oturumuKapat()
                OturumDeposu.oturumTemizle(activity)
                Toast.makeText(activity, "Başarıyla çıkış yapıldı.", Toast.LENGTH_SHORT).show()
                val yonlendirme = android.content.Intent(activity, hedefEkran).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                activity.startActivity(yonlendirme)
                activity.finish()
            }
        )
    }

    private fun zorunluSifreBelirlemeDialogAc(
        activity: AppCompatActivity,
        mevcutOyuncu: Oyuncu,
        onTamamlandi: () -> Unit
    ) {
        val dialogBinding = DialogProfilOlusturBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()

        val temizUser = "@" + mevcutOyuncu.username.removePrefix("@").trim()

        // Sadece kullanıcı adı (salt okunur) ve şifre alanlarını göster (Anti-AI-Slop: emojisiz sade başlık)
        dialogBinding.tvDialogAnaBaslik.text = "Güvenlik Güncellemesi"
        dialogBinding.tvDialogAltBaslik.text =
            "Merhaba ${mevcutOyuncu.isim.ifEmpty { temizUser }}, hesabının güvenliği ve başka cihazlardan giriş yapabilmen için lütfen 8 karakterli şifreni belirle."

        dialogBinding.layoutKayitUstAlanlar.visibility = View.GONE
        dialogBinding.layoutKayitAltAlanlar.visibility = View.GONE
        dialogBinding.layoutEpostaAlani.visibility = View.GONE
        dialogBinding.btnSifremiUnuttum.visibility = View.GONE
        dialogBinding.btnModDegistir.visibility = View.GONE
        dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
        dialogBinding.layoutUsernameOneriler.visibility = View.GONE

        dialogBinding.etProfilUsername.setText(temizUser)
        dialogBinding.etProfilUsername.isEnabled = false
        dialogBinding.etProfilUsername.alpha = 0.75f

        dialogBinding.btnProfilKaydet.text = "Şifremi Kaydet & Devam Et"
        dialogBinding.btnProfilKaydet.alpha = 0.5f

        sifreGosterGizleBagla(dialogBinding)
        sifreOneriChipleriniDoldur(activity, dialogBinding)
        dialogBinding.btnYeniSifreUret.setOnClickListener {
            sifreOneriChipleriniDoldur(activity, dialogBinding)
        }

        dialogBinding.etProfilSifre.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                val girilen = s?.toString() ?: ""
                val sonuc = SifreYoneticisi.sifreDogrula(girilen)
                dialogBinding.tvSifreDurumUyari.text = sonuc.mesaj
                dialogBinding.tvSifreDurumUyari.setTextColor(
                    Color.parseColor(if (sonuc.gecerliMi) "#1E7A4D" else "#C0392B")
                )
                dialogBinding.btnProfilKaydet.alpha = if (sonuc.gecerliMi) 1.0f else 0.5f
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dialogBinding.btnProfilKaydet.setOnClickListener {
            val sifre = dialogBinding.etProfilSifre.text.toString().trim()
            val dogrulama = SifreYoneticisi.sifreDogrula(sifre)
            if (!dogrulama.gecerliMi) {
                Toast.makeText(activity, dogrulama.mesaj, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // Çift dokunuş kilidi
            dialogBinding.btnProfilKaydet.isEnabled = false
            dialogBinding.btnProfilKaydet.text = "Kaydediliyor..."

            KadroRepository.oyuncuSifreGuncelle(
                username = temizUser,
                yeniSifre = sifre,
                onSuccess = {
                    OturumDeposu.oturumKaydet(
                        baglam = activity,
                        kullaniciAdi = temizUser,
                        isim = mevcutOyuncu.isim,
                        mevki = mevcutOyuncu.mevki,
                        formaNo = mevcutOyuncu.formaNo,
                        profilFotoUri = mevcutOyuncu.profilFotoUri,
                        sifreTanimliMi = true,
                        uid = mevcutOyuncu.uid,
                        eposta = mevcutOyuncu.eposta
                    )
                    activity.runOnUiThread {
                        Toast.makeText(activity, "Şifreniz güvenle kaydedildi.", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                        onTamamlandi()
                    }
                },
                onError = {
                    activity.runOnUiThread {
                        dialogBinding.btnProfilKaydet.isEnabled = true
                        dialogBinding.btnProfilKaydet.text = "Şifremi Kaydet & Devam Et"
                        Toast.makeText(activity, "Şifre kaydedilemedi, tekrar deneyin.", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Yeni Profil Oluşturma ve "Zaten Hesabım Var" (Mevcut Hesaba Giriş) penceresini açar.
     */
    fun profilVeyaGirisDialogGoster(
        activity: AppCompatActivity,
        facePickerHelper: ImagePickerHelper,
        onFotoCallbackAta: ((Uri) -> Unit) -> Unit,
        onBasarili: (Oyuncu) -> Unit = {}
    ) {
        val dialogBinding = DialogProfilOlusturBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()

        var girisModuMu = false
        var secilenMevki = "Forvet"
        var usernameUygunMu = false

        fun mevkiSec(mevki: String) {
            val temizMevki = when (mevki.trim().lowercase()) {
                "kaleci" -> "Kaleci"
                "defans" -> "Defans"
                "orta saha", "ortasaha" -> "Orta Saha"
                else -> "Forvet"
            }
            secilenMevki = temizMevki
            val seciliBg = R.drawable.bg_mevki_secili
            val pasifBg = R.drawable.bg_dialog_input

            val butonlar = listOf(
                dialogBinding.btnMevkiKaleci to "Kaleci",
                dialogBinding.btnMevkiDefans to "Defans",
                dialogBinding.btnMevkiOrtaSaha to "Orta Saha",
                dialogBinding.btnMevkiForvet to "Forvet"
            )

            for ((btn, ad) in butonlar) {
                val seciliMi = temizMevki == ad
                btn.backgroundTintList = null
                btn.setBackgroundResource(if (seciliMi) seciliBg else pasifBg)
                btn.setTextColor(
                    androidx.core.content.ContextCompat.getColor(
                        activity,
                        if (seciliMi) R.color.white else R.color.textSecondary
                    )
                )
            }
        }

        dialogBinding.btnMevkiKaleci.setOnClickListener { mevkiSec("Kaleci") }
        dialogBinding.btnMevkiDefans.setOnClickListener { mevkiSec("Defans") }
        dialogBinding.btnMevkiOrtaSaha.setOnClickListener { mevkiSec("Orta Saha") }
        dialogBinding.btnMevkiForvet.setOnClickListener { mevkiSec("Forvet") }

        val mevcut = KadroRepository.yerelProfilGetir(activity)
        var secilenProfilFotoUri = mevcut?.profilFotoUri ?: ""

        if (secilenProfilFotoUri.isNotBlank()) {
            val bmp = ProfilFotoHelper.gorselYukle(activity, secilenProfilFotoUri)
            if (bmp != null) {
                dialogBinding.ivProfilFoto.visibility = View.VISIBLE
                dialogBinding.ivProfilFoto.setImageBitmap(bmp)
                dialogBinding.tvProfilHarf.visibility = View.GONE
            }
        }

        onFotoCallbackAta { uri ->
            val base64 = ProfilFotoHelper.uriToBase64(activity, uri) ?: uri.toString()
            secilenProfilFotoUri = base64
            val bmp = ProfilFotoHelper.gorselYukle(activity, base64)
            if (bmp != null) {
                dialogBinding.ivProfilFoto.visibility = View.VISIBLE
                dialogBinding.ivProfilFoto.setImageBitmap(bmp)
                dialogBinding.tvProfilHarf.visibility = View.GONE
            }
        }

        dialogBinding.containerProfilFotoSec.setOnClickListener {
            facePickerHelper.pickFaceImage()
        }

        if (mevcut != null) {
            dialogBinding.etProfilIsim.setText(mevcut.isim)
            dialogBinding.etProfilUsername.setText(mevcut.username)
            dialogBinding.etProfilFormaNo.setText(mevcut.formaNo.toString())
            if (mevcut.sifre.isNotEmpty()) {
                dialogBinding.etProfilSifre.setText(mevcut.sifre)
            }
            mevkiSec(mevcut.mevki)
            if (mevcut.isim.isNotEmpty() && secilenProfilFotoUri.isEmpty()) {
                dialogBinding.tvProfilHarf.text = mevcut.isim.take(1).uppercase()
            }
        } else {
            mevkiSec("Forvet")
        }

        // Şifre göster/gizle ve random 8 karakterli şifre önerileri
        sifreGosterGizleBagla(dialogBinding)
        sifreOneriChipleriniDoldur(activity, dialogBinding)
        dialogBinding.btnYeniSifreUret.setOnClickListener {
            sifreOneriChipleriniDoldur(activity, dialogBinding)
        }

        fun kaydetButonDurumuGuncelle() {
            val sifreMetin = dialogBinding.etProfilSifre.text?.toString() ?: ""
            val userMetin = dialogBinding.etProfilUsername.text?.toString()?.removePrefix("@")?.trim() ?: ""
            if (girisModuMu) {
                val aktif = userMetin.isNotEmpty() && sifreMetin.isNotEmpty()
                dialogBinding.btnProfilKaydet.alpha = if (aktif) 1.0f else 0.5f
            } else {
                val sifreTamam = SifreYoneticisi.sifreDogrula(sifreMetin).gecerliMi
                val aktif = userMetin.isNotEmpty() && usernameUygunMu && sifreTamam
                dialogBinding.btnProfilKaydet.alpha = if (aktif) 1.0f else 0.5f
            }
        }

        dialogBinding.etProfilSifre.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                val girilen = s?.toString() ?: ""
                if (girisModuMu) {
                    dialogBinding.tvSifreDurumUyari.text =
                        "Hesabınızın şifresini girin (Eski şifresiz hesapsa yeni 8 haneli şifrenizi belirleyin)."
                    dialogBinding.tvSifreDurumUyari.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textSecondary))
                } else {
                    val sonuc = SifreYoneticisi.sifreDogrula(girilen)
                    dialogBinding.tvSifreDurumUyari.text = sonuc.mesaj
                    dialogBinding.tvSifreDurumUyari.setTextColor(
                        Color.parseColor(if (sonuc.gecerliMi) "#1E7A4D" else "#C0392B")
                    )
                }
                kaydetButonDurumuGuncelle()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val handler = Handler(Looper.getMainLooper())
        var checkRunnable: Runnable? = null

        fun usernameKontrolEt(raw: String) {
            if (girisModuMu) {
                dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
                dialogBinding.layoutUsernameOneriler.visibility = View.GONE
                dialogBinding.containerOneriChipleri.removeAllViews()
                kaydetButonDurumuGuncelle()
                return
            }

            val clean = raw.removePrefix("@").lowercase().trim()
            if (clean.isEmpty()) {
                usernameUygunMu = false
                dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
                dialogBinding.layoutUsernameOneriler.visibility = View.GONE
                dialogBinding.containerOneriChipleri.removeAllViews()
                kaydetButonDurumuGuncelle()
                return
            }

            if (mevcut != null && clean == mevcut.username.removePrefix("@").lowercase().trim()) {
                usernameUygunMu = true
                dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
                dialogBinding.layoutUsernameOneriler.visibility = View.GONE
                dialogBinding.containerOneriChipleri.removeAllViews()
                kaydetButonDurumuGuncelle()
                return
            }

            KadroRepository.usernameMusaitMi(clean) { musait ->
                activity.runOnUiThread {
                    if (girisModuMu) return@runOnUiThread
                    usernameUygunMu = musait
                    if (musait) {
                        dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
                        dialogBinding.layoutUsernameOneriler.visibility = View.GONE
                        dialogBinding.containerOneriChipleri.removeAllViews()
                        kaydetButonDurumuGuncelle()
                    } else {
                        dialogBinding.tvUsernameDurumUyari.visibility = View.VISIBLE
                        dialogBinding.tvUsernameDurumUyari.text =
                            "@$clean kullanıcı adı alınmış! Bu hesap seninse alttaki 'Zaten hesabın var mı? Giriş Yap'a dokun."
                        dialogBinding.layoutUsernameOneriler.visibility = View.VISIBLE
                        kaydetButonDurumuGuncelle()

                        KadroRepository.usernameOnerileriUret(clean) { oneriler ->
                            activity.runOnUiThread {
                                if (girisModuMu) return@runOnUiThread
                                dialogBinding.containerOneriChipleri.removeAllViews()
                                for (oneri in oneriler) {
                                    val chip = TextView(activity).apply {
                                        text = oneri
                                        setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textDark))
                                        setBackgroundResource(R.drawable.bg_dialog_input)
                                        setPadding(24, 12, 24, 12)
                                        val lp = LinearLayout.LayoutParams(
                                            LinearLayout.LayoutParams.WRAP_CONTENT,
                                            LinearLayout.LayoutParams.WRAP_CONTENT
                                        ).apply {
                                            marginEnd = 12
                                        }
                                        layoutParams = lp
                                        textSize = 12f
                                        typeface = Typeface.DEFAULT_BOLD
                                        setOnClickListener {
                                            dialogBinding.etProfilUsername.setText(oneri)
                                            dialogBinding.etProfilUsername.setSelection(oneri.length)
                                        }
                                    }
                                    dialogBinding.containerOneriChipleri.addView(chip)
                                }
                            }
                        }
                    }
                }
            }
        }

        dialogBinding.etProfilUsername.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                checkRunnable?.let { handler.removeCallbacks(it) }
                checkRunnable = Runnable {
                    usernameKontrolEt(s?.toString() ?: "")
                }
                handler.postDelayed(checkRunnable!!, 350)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dialogBinding.etProfilIsim.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                val isim = s?.toString()?.trim() ?: ""
                if (isim.isNotEmpty()) {
                    dialogBinding.tvProfilHarf.text = isim.take(1).uppercase()
                } else {
                    dialogBinding.tvProfilHarf.text = ""
                }
                if (!girisModuMu && dialogBinding.etProfilUsername.text.isNullOrEmpty() && isim.isNotEmpty()) {
                    val otoUsername = "@${isim.lowercase().replace(" ", "")}"
                    dialogBinding.etProfilUsername.setText(otoUsername)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Mod değiştirme ("Zaten hesabın var mı? Giriş Yap" <-> "Yeni hesap mı açacaksın? Profil Oluştur")
        fun moduGuncelle() {
            if (girisModuMu) {
                dialogBinding.tvDialogAnaBaslik.text = activity.getString(R.string.giris_baslik)
                dialogBinding.tvDialogAltBaslik.text = activity.getString(R.string.giris_alt_baslik)
                dialogBinding.layoutKayitUstAlanlar.visibility = View.GONE
                dialogBinding.layoutKayitAltAlanlar.visibility = View.GONE
                dialogBinding.layoutEpostaAlani.visibility = View.GONE
                dialogBinding.btnSifremiUnuttum.visibility = View.VISIBLE
                dialogBinding.tvUsernameDurumUyari.visibility = View.GONE
                dialogBinding.layoutUsernameOneriler.visibility = View.GONE
                dialogBinding.layoutSifreOneriler.visibility = View.GONE
                dialogBinding.tvSifreDurumUyari.text = activity.getString(R.string.giris_sifre_not)
                dialogBinding.tvSifreDurumUyari.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textSecondary))
                dialogBinding.btnProfilKaydet.text = activity.getString(R.string.giris_baglan_buton)
                dialogBinding.btnModDegistir.text = activity.getString(R.string.giris_mod_kayit)
            } else {
                dialogBinding.tvDialogAnaBaslik.text = activity.getString(R.string.kayit_baslik)
                dialogBinding.tvDialogAltBaslik.text = activity.getString(R.string.kayit_alt_baslik)
                dialogBinding.layoutKayitUstAlanlar.visibility = View.VISIBLE
                dialogBinding.layoutKayitAltAlanlar.visibility = View.VISIBLE
                dialogBinding.layoutEpostaAlani.visibility = View.VISIBLE
                dialogBinding.btnSifremiUnuttum.visibility = View.GONE
                dialogBinding.layoutSifreOneriler.visibility = View.VISIBLE
                val mevcutSifre = dialogBinding.etProfilSifre.text?.toString() ?: ""
                val sonuc = SifreYoneticisi.sifreDogrula(mevcutSifre)
                dialogBinding.tvSifreDurumUyari.text = if (mevcutSifre.isEmpty()) {
                    activity.getString(R.string.kayit_sifre_kural)
                } else {
                    sonuc.mesaj
                }
                dialogBinding.tvSifreDurumUyari.setTextColor(
                    Color.parseColor(if (sonuc.gecerliMi) "#1E7A4D" else "#5B6660")
                )
                dialogBinding.btnProfilKaydet.text = activity.getString(R.string.kayit_olustur_buton)
                dialogBinding.btnModDegistir.text = activity.getString(R.string.kayit_mod_giris)
                usernameKontrolEt(dialogBinding.etProfilUsername.text?.toString() ?: "")
            }
            kaydetButonDurumuGuncelle()
        }

        dialogBinding.btnModDegistir.setOnClickListener {
            girisModuMu = !girisModuMu
            moduGuncelle()
        }

        dialogBinding.btnSifremiUnuttum.setOnClickListener {
            val girilenUser = dialogBinding.etProfilUsername.text?.toString()?.trim() ?: ""
            sifreSifirlamaSecenekleriGoster(
                activity = activity,
                girilenKullaniciAdi = girilenUser,
                anaGirisDialog = dialog,
                onGirisTamamlandi = onBasarili
            )
        }

        dialogBinding.btnProfilKaydet.setOnClickListener {
            var rawUsername = dialogBinding.etProfilUsername.text.toString().trim().lowercase().replace(" ", "")
            val girilenSifre = dialogBinding.etProfilSifre.text.toString().trim()

            if (girisModuMu) {
                // ─── MEVCUT HESABA GİRİŞ MODU ───────────────────────────────
                if (rawUsername.isEmpty()) {
                    Toast.makeText(activity, "Lütfen @kullanıcı adınızı girin", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!rawUsername.startsWith("@")) {
                    rawUsername = "@$rawUsername"
                }
                if (girilenSifre.isEmpty()) {
                    Toast.makeText(activity, "Lütfen şifrenizi girin", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                // Çift dokunuş kilidi
                dialogBinding.btnProfilKaydet.isEnabled = false
                dialogBinding.btnProfilKaydet.text = activity.getString(R.string.giris_yapiliyor)

                KadroRepository.mevcutHesabaGirisYap(
                    username = rawUsername,
                    girilenSifre = girilenSifre,
                    onSuccess = { bulunanOyuncu, yeniSifreTanimlandiMi ->
                        val kayitliUsername = if (bulunanOyuncu.username.startsWith("@")) {
                            bulunanOyuncu.username
                        } else {
                            "@${bulunanOyuncu.username}"
                        }
                        OturumDeposu.oturumKaydet(
                            baglam = activity,
                            kullaniciAdi = kayitliUsername,
                            isim = bulunanOyuncu.isim,
                            mevki = bulunanOyuncu.mevki,
                            formaNo = bulunanOyuncu.formaNo,
                            profilFotoUri = bulunanOyuncu.profilFotoUri,
                            sifreTanimliMi = true,
                            uid = bulunanOyuncu.uid,
                            eposta = bulunanOyuncu.eposta
                        )
                        activity.runOnUiThread {
                            val mesaj = if (yeniSifreTanimlandiMi) {
                                "Şifreniz tanımlandı. Hoş geldin ${bulunanOyuncu.isim}"
                            } else {
                                "Tekrar hoş geldin ${bulunanOyuncu.isim}"
                            }
                            Toast.makeText(activity, mesaj, Toast.LENGTH_SHORT).show()
                            onBasarili(bulunanOyuncu.copy(username = kayitliUsername, sifre = ""))
                            dialog.dismiss()
                        }
                    },
                    onError = { hataMesaji ->
                        activity.runOnUiThread {
                            dialogBinding.btnProfilKaydet.isEnabled = true
                            dialogBinding.btnProfilKaydet.text = activity.getString(R.string.giris_baglan_buton)
                            dialogBinding.tvSifreDurumUyari.text = hataMesaji
                            dialogBinding.tvSifreDurumUyari.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.deleteRed))
                            if (hataMesaji.contains("henüz şifre yok", ignoreCase = true)) {
                                dialogBinding.layoutSifreOneriler.visibility = View.VISIBLE
                            }
                            Toast.makeText(activity, hataMesaji, Toast.LENGTH_LONG).show()
                        }
                    }
                )
                return@setOnClickListener
            }

            // ─── YENİ PROFİL OLUŞTURMA MODU ──────────────────────────────────
            val isim = dialogBinding.etProfilIsim.text.toString().trim()
            val formaNo = dialogBinding.etProfilFormaNo.text.toString().trim().toIntOrNull() ?: 10

            if (isim.isEmpty()) {
                Toast.makeText(activity, "Lütfen adınızı ve soyadınızı girin", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (rawUsername.isEmpty()) {
                rawUsername = "@${isim.lowercase().replace(" ", "")}"
            } else if (!rawUsername.startsWith("@")) {
                rawUsername = "@$rawUsername"
            }

            val sifreDogrulama = SifreYoneticisi.sifreDogrula(girilenSifre)
            if (!sifreDogrulama.gecerliMi) {
                dialogBinding.tvSifreDurumUyari.text = sifreDogrulama.mesaj
                dialogBinding.tvSifreDurumUyari.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.deleteRed))
                Toast.makeText(activity, sifreDogrulama.mesaj, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val clean = rawUsername.removePrefix("@")
            val kendiKullaniciAdi = mevcut != null && clean == mevcut.username.removePrefix("@").lowercase().trim()
            val girilenEposta = dialogBinding.etProfilEposta.text?.toString()?.trim() ?: ""

            if (girilenEposta.isNotEmpty() && !FirebaseAuthYardimcisi.epostaGecerliMi(girilenEposta)) {
                Toast.makeText(activity, "Lütfen geçerli bir e-posta adresi girin veya boş bırakın.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            fun profiliTamamla(uid: String) {
                val yeniOyuncu = Oyuncu(
                    isim = isim,
                    username = rawUsername,
                    mevki = secilenMevki,
                    formaNo = formaNo,
                    profilFotoUri = secilenProfilFotoUri,
                    sifre = girilenSifre,
                    uid = uid,
                    eposta = girilenEposta
                )

                OturumDeposu.oturumKaydet(
                    baglam = activity,
                    kullaniciAdi = rawUsername,
                    isim = isim,
                    mevki = secilenMevki,
                    formaNo = formaNo,
                    profilFotoUri = secilenProfilFotoUri,
                    sifreTanimliMi = true,
                    uid = uid,
                    eposta = girilenEposta
                )

                KadroRepository.oyuncuProfiliKaydet(yeniOyuncu)

                onBasarili(yeniOyuncu)
                dialog.dismiss()

                Toast.makeText(activity, "Hoş geldin $isim! Profilin oluşturuldu", Toast.LENGTH_SHORT).show()
            }

            fun kaydetVeKapat() {
                dialogBinding.btnProfilKaydet.isEnabled = false
                dialogBinding.btnProfilKaydet.text = activity.getString(R.string.olusturuluyor)
                if (girilenEposta.isNotEmpty()) {
                    FirebaseAuthYardimcisi.epostaIleKayitVeyaBagla(
                        eposta = girilenEposta,
                        sifre = girilenSifre,
                        onBasarili = { uid ->
                            activity.runOnUiThread { profiliTamamla(uid) }
                        },
                        onHata = { hata ->
                            activity.runOnUiThread {
                                dialogBinding.btnProfilKaydet.isEnabled = true
                                dialogBinding.btnProfilKaydet.text = activity.getString(R.string.kayit_olustur_buton)
                                Toast.makeText(activity, hata, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                } else {
                    profiliTamamla(FirebaseAuthYardimcisi.aktifUidAl())
                }
            }

            if (kendiKullaniciAdi) {
                kaydetVeKapat()
            } else {
                KadroRepository.usernameMusaitMi(clean) { musait ->
                    activity.runOnUiThread {
                        if (musait) {
                            kaydetVeKapat()
                        } else {
                            Toast.makeText(
                                activity,
                                "Bu kullanıcı adı alınmış! Hesap seninse 'Giriş Yap'a dokun veya önerilen bir adı seç.",
                                Toast.LENGTH_LONG
                            ).show()
                            usernameKontrolEt(rawUsername)
                        }
                    }
                }
            }
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun sifreGosterGizleBagla(dialogBinding: DialogProfilOlusturBinding) {
        var sifreGorunurMu = false
        dialogBinding.btnSifreGosterGizle.setOnClickListener {
            sifreGorunurMu = !sifreGorunurMu
            if (sifreGorunurMu) {
                dialogBinding.etProfilSifre.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                dialogBinding.btnSifreGosterGizle.text = dialogBinding.root.context.getString(R.string.gizle)
            } else {
                dialogBinding.etProfilSifre.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                dialogBinding.btnSifreGosterGizle.text = dialogBinding.root.context.getString(R.string.goster)
            }
            dialogBinding.etProfilSifre.setSelection(dialogBinding.etProfilSifre.text?.length ?: 0)
        }
    }

    private fun sifreOneriChipleriniDoldur(
        activity: AppCompatActivity,
        dialogBinding: DialogProfilOlusturBinding
    ) {
        dialogBinding.containerSifreOneriChipleri.removeAllViews()
        val oneriler = SifreYoneticisi.rastgeleSifreOnerileriUret(3)
        for (sifreOneri in oneriler) {
            val chip = TextView(activity).apply {
                text = sifreOneri
                setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textDark))
                setBackgroundResource(R.drawable.bg_dialog_input)
                setPadding(24, 12, 24, 12)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = 12
                }
                layoutParams = lp
                textSize = 12.5f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setOnClickListener {
                    dialogBinding.etProfilSifre.inputType =
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    dialogBinding.btnSifreGosterGizle.text = "Gizle"
                    dialogBinding.etProfilSifre.setText(sifreOneri)
                    dialogBinding.etProfilSifre.setSelection(sifreOneri.length)
                }
            }
            dialogBinding.containerSifreOneriChipleri.addView(chip)
        }
    }

    /**
     * Giriş ekranında "Şifremi Unuttum" tıklandığında ücretsiz şifre sıfırlama
     * seçeneklerini (E-posta veya Parmak İzi / Ekran Kilidi) sunar.
     */
    private fun sifreSifirlamaSecenekleriGoster(
        activity: AppCompatActivity,
        girilenKullaniciAdi: String,
        anaGirisDialog: AlertDialog? = null,
        onGirisTamamlandi: (Oyuncu) -> Unit = {}
    ) {
        val secenekler = listOf(
            "E-posta ile Sıfırlama Bağlantısı Gönder",
            "Parmak İzi / Ekran Kilidi ile Sıfırla"
        )

        SecimBulutuYardimcisi.tekliSecimGoster(
            activity = activity,
            baslik = "Şifre Sıfırlama",
            secenekler = secenekler
        ) { secim ->
            when (secim) {
                0 -> epostaIleSifreSifirlamaDialogAc(activity, girilenKullaniciAdi)
                1 -> biyometrikIleSifreSifirla(activity, girilenKullaniciAdi, anaGirisDialog, onGirisTamamlandi)
            }
        }
    }

    /**
     * Kullanıcıdan kurtarma e-postasını alarak Firebase Auth üzerinden ücretsiz
     * şifre sıfırlama bağlantısı gönderir.
     */
    private fun epostaIleSifreSifirlamaDialogAc(
        activity: AppCompatActivity,
        girilenKullaniciAdi: String = ""
    ) {
        val temizUser = girilenKullaniciAdi.removePrefix("@").trim().lowercase()
        if (temizUser.isNotEmpty()) {
            KadroRepository.oyuncuProfiliGetir(temizUser) { oyuncu ->
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    val kayitliEposta = oyuncu?.eposta?.trim() ?: ""
                    if (oyuncu != null && kayitliEposta.isEmpty()) {
                        Toast.makeText(
                            activity,
                            "@$temizUser hesabına kayıtlı e-posta yok. Parmak İzi / Ekran Kilidi seçeneğini kullanın.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@runOnUiThread
                    }
                    epostaGirisPenceresiAc(activity, kayitliEposta)
                }
            }
        } else {
            epostaGirisPenceresiAc(activity, OturumDeposu.yerelOyuncuGetir(activity)?.eposta ?: "")
        }
    }

    private fun epostaGirisPenceresiAc(activity: AppCompatActivity, varsayilanEposta: String) {
        val epostaAlani = android.widget.EditText(activity).apply {
            hint = "Kayıtlı e-posta adresiniz"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setBackgroundResource(R.drawable.bg_dialog_input)
            setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textDark))
            setHintTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.ipucuMetin))
            setPadding(36, 28, 36, 28)
            if (varsayilanEposta.isNotBlank()) setText(varsayilanEposta)
        }

        lateinit var epostaDialog: AlertDialog
        val btnVazgec = android.widget.TextView(activity).apply {
            text = "Vazgeç"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textSecondary))
            setPadding(32, 24, 32, 24)
            setOnClickListener { epostaDialog.dismiss() }
        }
        val btnGonder = android.widget.TextView(activity).apply {
            text = "Bağlantı Gönder"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_dialog_btn_primary)
            setPadding(40, 24, 40, 24)
            setOnClickListener {
                val eposta = epostaAlani.text?.toString()?.trim() ?: ""
                epostaDialog.dismiss()
                FirebaseAuthYardimcisi.sifreSifirlamaEpostasiGonder(
                    eposta = eposta,
                    onBasarili = {
                        activity.runOnUiThread {
                            Toast.makeText(
                                activity,
                                "Şifre sıfırlama bağlantısı $eposta adresine gönderildi. Spam klasörünü de kontrol edin.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onHata = { hata ->
                        activity.runOnUiThread {
                            Toast.makeText(activity, hata, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
        val butonSatiri = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
            setPadding(0, 28, 0, 0)
            addView(btnVazgec)
            addView(btnGonder)
        }

        val icerik = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_dialog_card)
            setPadding(48, 42, 48, 36)
            addView(android.widget.TextView(activity).apply {
                text = "E-posta ile Şifre Sıfırla"
                textSize = 18f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.dialogTitle))
            })
            addView(android.widget.TextView(activity).apply {
                text = "Hesabınıza bağlı e-posta adresini girin. Sıfırlama bağlantısı ücretsiz olarak gönderilecektir."
                textSize = 13f
                setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.dialogText))
                setPadding(0, 12, 0, 24)
            })
            addView(epostaAlani)
            addView(butonSatiri)
        }

        epostaDialog = AlertDialog.Builder(activity)
            .setView(icerik)
            .create()
        epostaDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        epostaDialog.show()
    }

    /**
     * Cihaz içi parmak izi / yüz kilidi doğrulamasının ardından kullanıcının
     * mevcut hesabı için yeni 8 karakterli şifre belirlemesini sağlar.
     */
    private fun biyometrikIleSifreSifirla(
        activity: AppCompatActivity,
        girilenKullaniciAdi: String,
        anaGirisDialog: AlertDialog? = null,
        onGirisTamamlandi: (Oyuncu) -> Unit = {}
    ) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        val hedefKullaniciAdi = girilenKullaniciAdi.ifBlank { yerel?.username ?: "" }
            .removePrefix("@").trim().lowercase()

        if (hedefKullaniciAdi.isEmpty()) {
            // Kullanıcı henüz @username yazmadıysa doğrudan sor
            val userAlani = android.widget.EditText(activity).apply {
                hint = "@kullanıcı_adı"
                inputType = InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                setBackgroundResource(R.drawable.bg_dialog_input)
                setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textDark))
                setHintTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.ipucuMetin))
                setPadding(36, 28, 36, 28)
            }
            lateinit var sorDialog: AlertDialog
            val btnVazgec = android.widget.TextView(activity).apply {
                text = "Vazgeç"
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.textSecondary))
                setPadding(32, 24, 32, 24)
                setOnClickListener { sorDialog.dismiss() }
            }
            val btnDevam = android.widget.TextView(activity).apply {
                text = "Devam Et"
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.bg_dialog_btn_primary)
                setPadding(40, 24, 40, 24)
                setOnClickListener {
                    val yazilan = userAlani.text?.toString()?.trim() ?: ""
                    if (yazilan.isNotEmpty()) {
                        sorDialog.dismiss()
                        biyometrikIleSifreSifirla(activity, yazilan, anaGirisDialog, onGirisTamamlandi)
                    } else {
                        Toast.makeText(activity, "Lütfen @kullanıcı adınızı girin.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val butonSatiri = android.widget.LinearLayout(activity).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 28, 0, 0)
                addView(btnVazgec)
                addView(btnDevam)
            }
            val kutu = android.widget.LinearLayout(activity).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_dialog_card)
                setPadding(48, 42, 48, 36)
                addView(android.widget.TextView(activity).apply {
                    text = "Kullanıcı Adını Girin"
                    textSize = 18f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.dialogTitle))
                })
                addView(android.widget.TextView(activity).apply {
                    text = "Parmak izi / ekran kilidi ile şifresini sıfırlamak istediğiniz @kullanıcı adını yazın."
                    textSize = 13f
                    setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.dialogText))
                    setPadding(0, 12, 0, 24)
                })
                addView(userAlani)
                addView(butonSatiri)
            }
            sorDialog = AlertDialog.Builder(activity)
                .setView(kutu)
                .create()
            sorDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            sorDialog.show()
            return
        }

        BiyometrikYardimcisi.kimlikDogrula(
            activity = activity,
            baslik = "Şifre Sıfırlama Doğrulaması",
            altBaslik = "@$hedefKullaniciAdi hesabı için parmak izinizi doğrulayın.",
            onBasarili = {
                KadroRepository.oyuncuProfiliGetir(hedefKullaniciAdi) { oyuncu ->
                    activity.runOnUiThread {
                        if (oyuncu == null) {
                            Toast.makeText(activity, "@$hedefKullaniciAdi hesabı bulunamadı.", Toast.LENGTH_LONG).show()
                            return@runOnUiThread
                        }
                        val aktifUid = FirebaseAuthYardimcisi.aktifUidAl()
                        if (oyuncu.uid.isNotBlank() && aktifUid != oyuncu.uid) {
                            if (oyuncu.eposta.isNotBlank()) {
                                Toast.makeText(
                                    activity,
                                    "Bu hesap e-posta güvenliğiyle korunuyor. E-posta sıfırlama penceresi açılıyor.",
                                    Toast.LENGTH_LONG
                                ).show()
                                epostaGirisPenceresiAc(activity, oyuncu.eposta)
                            } else {
                                Toast.makeText(
                                    activity,
                                    "Bu hesap başka bir oturuma bağlı olduğu için yalnızca mevcut oturumdan şifre değiştirilebilir.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            return@runOnUiThread
                        }
                        zorunluSifreBelirlemeDialogAc(activity, oyuncu) {
                            Toast.makeText(activity, "Yeni şifreniz kaydedildi.", Toast.LENGTH_SHORT).show()
                            anaGirisDialog?.dismiss()
                            onGirisTamamlandi(oyuncu)
                        }
                    }
                }
            },
            onHata = { hata ->
                activity.runOnUiThread {
                    Toast.makeText(activity, hata, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
