package com.example.sahamatik_lig.view

import androidx.appcompat.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.ArrayAdapter
import android.widget.Toast
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sahamatik_lig.adapter.OyuncuAramaAdapter
import com.example.sahamatik_lig.databinding.ActivityTakimDetailBinding
import com.example.sahamatik_lig.databinding.DialogOyuncuAraSecBinding
import com.example.sahamatik_lig.databinding.DialogSilmeOnayiBinding
import com.example.sahamatik_lig.databinding.ItemOyuncuRosterBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Oyuncu
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.google.firebase.firestore.ListenerRegistration
import java.io.ByteArrayOutputStream
import android.util.Base64

class TakimDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTakimDetailBinding
    private var takimAdi: String = ""
    private var ligAdi: String = ""
    private var firestoreListener: ListenerRegistration? = null
    private lateinit var imagePicker: ImagePickerHelper
    private var mevcutOyuncular: List<Oyuncu> = emptyList()
    private var aktifLig: com.example.sahamatik_lig.model.Lig? = null
    private var macBitirildiMi: Boolean = false

    /**
     * Kadro ekleme/çıkarma işleminin açık olup olmadığını döndürür:
     * Yalnızca lig/maç kurucusu düzenleyebilir ve maç bitirilmemiş olmalıdır.
     */
    private fun kadroDuzenlenebilirMi(): Boolean {
        return com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(this, aktifLig) && !macBitirildiMi
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTakimDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        takimAdi = intent.getStringExtra("TAKIM_ADI") ?: ""
        ligAdi = intent.getStringExtra("LIG_ADI") ?: ""
        macBitirildiMi = intent.getBooleanExtra("MAC_BITIRILDI_MI", false)

        imagePicker = ImagePickerHelper(this) { uri ->
            binding.ivTakimLogo.setImageURI(uri)
            ImagePickerHelper.uriKaydet(this, "logo_${ligAdi}_$takimAdi", uri.toString())
            logoFirestoreKaydet(uri)
        }

        binding.tvTakimAdi.text = takimAdi
        binding.tvLigAdi.text = ligAdi

        ImagePickerHelper.uriGetir(this, "logo_${ligAdi}_$takimAdi")?.let { uri ->
            binding.ivTakimLogo.setImageURI(uri)
        }

        // Yönetici / Kurucu Kontrolü: Bilgi gelene kadar ekleme/düzenleme butonları gizli kalır
        binding.btnOyuncuEkle.visibility = View.GONE
        binding.btnLogoKameraBadge.visibility = View.GONE
        binding.tvLogoDegistirIpucu.visibility = View.GONE

        KadroRepository.ligGetir(ligAdi) { lig ->
            aktifLig = lig
            val isYonetici = com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(this, lig)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                binding.btnOyuncuEkle.visibility = if (kadroDuzenlenebilirMi()) View.VISIBLE else View.GONE
                if (isYonetici) {
                    binding.btnLogoKameraBadge.visibility = View.VISIBLE
                    binding.tvLogoDegistirIpucu.visibility = View.VISIBLE
                    binding.containerTakimLogo.setOnClickListener { imagePicker.pickImage() }
                    binding.ivTakimLogo.setOnClickListener { imagePicker.pickImage() }
                    binding.btnLogoKameraBadge.setOnClickListener { imagePicker.pickImage() }
                } else {
                    binding.btnLogoKameraBadge.visibility = View.GONE
                    binding.tvLogoDegistirIpucu.visibility = View.GONE
                    binding.containerTakimLogo.setOnClickListener {
                        showBuyukLogoBulutDialog(takimAdi, ligAdi)
                    }
                    binding.ivTakimLogo.setOnClickListener {
                        showBuyukLogoBulutDialog(takimAdi, ligAdi)
                    }
                }
                // Yetki durumu netleşince kadrodaki silme ikonlarını güncelle
                kadroListesiniCiz(mevcutOyuncular)
            }
            // Tekil maç bitirilmişse doğrudan kadro sayfası açılsa bile ekleme/çıkarma kilitlenir
            if (!macBitirildiMi && lig?.formatTipi == "TEKIL_MAC") {
                KadroRepository.macSonuclariYukle(ligAdi, onResult = { sonuclar ->
                    if (sonuclar.any { it.macBitirildiMi }) {
                        macBitirildiMi = true
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            binding.btnOyuncuEkle.visibility = View.GONE
                            kadroListesiniCiz(mevcutOyuncular)
                        }
                    }
                })
            }
        }

        binding.btnGeri.setOnClickListener { finish() }

        canliKadroTakibiBaslat()

        binding.btnOyuncuEkle.setOnClickListener {
            // Bu ligdeki TÜM takımların oyuncularını çek ve hariç tut (Aynı oyuncu iki takıma eklenemez)
            KadroRepository.ligdekiTumOyuncular(ligAdi) { tumTakimlarOyuncular ->
                val ligdekiTumUsernameler = (tumTakimlarOyuncular.values.flatten() + mevcutOyuncular).map {
                    (if (it.username.isNotEmpty()) it.username else it.isim).removePrefix("@").lowercase().trim()
                }.toSet()

                runOnUiThread {
                    showOyuncuAraSecDialog(haricTutulanUsernameler = ligdekiTumUsernameler) { secilenOyuncu ->
                        KadroRepository.takimaOyuncuEkleKontrollu(
                            ligAdi = ligAdi,
                            takimAdi = takimAdi,
                            oyuncu = secilenOyuncu,
                            maxKontenjan = 10,
                            onSuccess = {
                                if (!isFinishing && !isDestroyed) {
                                    Toast.makeText(this, "${secilenOyuncu.isim} (${secilenOyuncu.username}) kadroya eklendi!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onLimitDolu = {
                                if (!isFinishing && !isDestroyed) {
                                    Toast.makeText(this, "$takimAdi takımı 10 kişilik maksimum kontenjana ulaştı!", Toast.LENGTH_LONG).show()
                                }
                            },
                            onError = { e ->
                                if (!isFinishing && !isDestroyed) {
                                    Toast.makeText(this, e.message ?: "Oyuncu eklenemedi", Toast.LENGTH_LONG).show()
                                }
                            }
                        )
                    }
                }
            }
        }

        binding.btnTakimDavetLinki.setOnClickListener {
            KadroRepository.davetLinkiPaylas(this, ligAdi, takimAdi)
        }
    }

    private fun logoFirestoreKaydet(uri: Uri) {
        try {
            val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream)
            } ?: run {
                Toast.makeText(this, "Logo okunamadı.", Toast.LENGTH_SHORT).show()
                return
            }
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 50, baos)
            val base64String = Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT)
            KadroRepository.takimLogosuGuncelle(
                ligAdi, takimAdi, "logoBase64",
                mapOf("logoBase64" to base64String)
            )
            Toast.makeText(this, "Logo güncellendi.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Logo kaydedilemedi.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun canliKadroTakibiBaslat() {
        firestoreListener = KadroRepository.takimOyunculariniCanliDinle(
            ligAdi = ligAdi,
            takimAdi = takimAdi,
            onUpdate = { oyuncular ->
                mevcutOyuncular = oyuncular
                kadroListesiniCiz(oyuncular)
            },
            onError = { e -> Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show() }
        )
    }

    private fun kadroListesiniCiz(oyuncular: List<Oyuncu>) {
        binding.containerKaleciler.removeAllViews()
        binding.containerDefanslar.removeAllViews()
        binding.containerOrtaSaha.removeAllViews()
        binding.containerForvet.removeAllViews()

        for (oyuncu in oyuncular) {
            val hedefContainer = when (oyuncu.mevki.trim()) {
                "Kaleci" -> binding.containerKaleciler
                "Defans" -> binding.containerDefanslar
                "Orta Saha" -> binding.containerOrtaSaha
                "Forvet" -> binding.containerForvet
                else -> binding.containerOrtaSaha
            }

            val itemBinding = ItemOyuncuRosterBinding.inflate(layoutInflater, hedefContainer, false)
            itemBinding.tvOyuncuIsim.text = oyuncu.isim
            itemBinding.tvOyuncuHarf.text = oyuncu.isim.firstOrNull()?.uppercase() ?: "?"

            // Kisa tiklama - OyuncuDetailActivity'ye git
            itemBinding.root.setOnClickListener {
                val intent = Intent(this, OyuncuDetailActivity::class.java).apply {
                    putExtra("OYUNCU", oyuncu)
                    putExtra("USERNAME", oyuncu.username)
                    putExtra("ISIM", oyuncu.isim)
                    putExtra("MEVKI", oyuncu.mevki)
                    putExtra("TAKIM_ADI", takimAdi)
                    putExtra("LIG_ADI", ligAdi)
                }
                startActivity(intent)
            }

            // Yetki ve Maç Kilidi Kontrolü: Yalnızca yönetici ve bitmemiş maçlarda kadrodan çıkarabilir
            val cikarabilirMi = kadroDuzenlenebilirMi()

            itemBinding.ivOyuncuSil.setImageResource(com.example.sahamatik_lig.R.drawable.ic_sil_vektor)
            itemBinding.ivOyuncuSil.visibility = if (cikarabilirMi) View.VISIBLE else View.GONE
            itemBinding.ivOyuncuSil.setOnClickListener {
                if (cikarabilirMi) {
                    showOyuncuSilDialog(oyuncu)
                }
            }

            hedefContainer.addView(itemBinding.root)
        }
    }

    // Oyuncu bilgi dialogu — Ortak Tasarımlı
    private fun showOyuncuBilgisiDialog(oyuncu: Oyuncu) {
        val dialogBinding = com.example.sahamatik_lig.databinding.DialogOyuncuBilgiBinding.inflate(layoutInflater)

        dialogBinding.tvOyuncuIsim.text = oyuncu.isim
        dialogBinding.tvOyuncuMevki.text = "${oyuncu.mevki} • $takimAdi"
        dialogBinding.tvOyuncuHarf.text = oyuncu.isim.firstOrNull()?.uppercase() ?: "?"
        dialogBinding.tvGolSayisi.text = oyuncu.gol.toString()
        dialogBinding.tvSariSayisi.text = oyuncu.sari.toString()
        dialogBinding.tvKirmiziSayisi.text = oyuncu.kirmizi.toString()

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.btnKapat.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showOyuncuSilDialog(oyuncu: Oyuncu) {
        val yerelAd = com.example.sahamatik_lig.model.OturumDeposu.yerelOyuncuGetir(this)?.username ?: ""
        val kendiSatiriMi = com.example.sahamatik_lig.util.YetkiKontrolu.kendiProfiliMi(oyuncu, yerelAd)
        val yoneticiMi = com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(this, aktifLig)

        val silmeIslemi = {
            KadroRepository.oyuncuSil(
                ligAdi, takimAdi, oyuncu.id,
                onSuccess = {
                    if (!isFinishing && !isDestroyed) {
                        val bilgi = if (kendiSatiriMi && !yoneticiMi) {
                            "$takimAdi kadrosundan ayrıldınız."
                        } else {
                            "${oyuncu.isim} kadrodan çıkarıldı."
                        }
                        Toast.makeText(this, bilgi, Toast.LENGTH_SHORT).show()
                    }
                },
                onError = { e ->
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Silme başarısız: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        if (kendiSatiriMi && !yoneticiMi) {
            // Normal oyuncu yalnızca kendi kaydını (takımdan ayrılma) onaylar
            com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
                baglam = this,
                baslik = "Takımdan Ayrıl",
                aciklama = "$takimAdi kadrosundan ayrılmak istediğinize emin misiniz?",
                onayMetni = "Takımdan Ayrıl",
                tehlikeliIslemMi = true,
                onOnaylandi = silmeIslemi
            )
        } else {
            // Yönetici başka bir oyuncuyu silerken kazara dokunuşu önlemek için 2 aşamalı onay alınır
            com.example.sahamatik_lig.util.OnayBulutuYardimcisi.ikiliOnayGoster(
                baglam = this,
                ilkBaslik = "Oyuncuyu Kadrodan Çıkar",
                ilkAciklama = "${oyuncu.isim} isimli oyuncuyu $takimAdi kadrosundan çıkarmak üzeresiniz.",
                sonBaslik = "Son Onay: ${oyuncu.isim}",
                sonAciklama = "${oyuncu.isim} kadrodan kalıcı olarak silinsin mi? Bu işlem geri alınamaz.",
                sonOnayMetni = "Kadrodan Sil",
                onKesinOnaylandi = silmeIslemi
            )
        }
    }

    // ─── INSTAGRAM TARZI OYUNCU ARA VE SEÇ DİYALOĞU ───────────────────────────

    private fun showOyuncuAraSecDialog(
        haricTutulanUsernameler: Set<String> = emptySet(),
        onSecildi: (Oyuncu) -> Unit
    ) {
        com.example.sahamatik_lig.util.OyuncuSecimDialogYardimcisi.goster(
            activity = this,
            haricTutulanUsernameler = haricTutulanUsernameler,
            onSecildi = onSecildi
        )
    }

    private fun showBuyukLogoBulutDialog(takim: String, lig: String) {
        val dialogBinding = com.example.sahamatik_lig.databinding.DialogLogoBuyutBinding.inflate(layoutInflater)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.tvBulutTakimAdi.text = takim
        dialogBinding.tvBulutLigAdi.text = lig

        val localUri = ImagePickerHelper.uriGetir(this, "logo_${lig}_$takim")
        val currentDrawable = binding.ivTakimLogo.drawable

        if (localUri != null) {
            dialogBinding.ivBulutBuyukLogo.visibility = View.VISIBLE
            dialogBinding.ivBulutBuyukLogo.setImageURI(localUri)
            dialogBinding.tvBulutLogoHarf.visibility = View.GONE
        } else if (currentDrawable != null) {
            dialogBinding.ivBulutBuyukLogo.visibility = View.VISIBLE
            dialogBinding.ivBulutBuyukLogo.setImageDrawable(currentDrawable)
            dialogBinding.tvBulutLogoHarf.visibility = View.GONE
        } else {
            dialogBinding.ivBulutBuyukLogo.visibility = View.GONE
            dialogBinding.tvBulutLogoHarf.visibility = View.VISIBLE
            val harf = takim.firstOrNull()?.uppercase() ?: "T"
            dialogBinding.tvBulutLogoHarf.text = harf
        }

        dialogBinding.btnBulutLogoKapat.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    override fun onDestroy() {
        super.onDestroy()
        firestoreListener?.remove()
    }
}
