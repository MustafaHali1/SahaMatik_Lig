package com.example.sahamatik_lig.view

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ActivityOyuncuDetailBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Oyuncu
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.util.ProfilFotoHelper
import com.example.sahamatik_lig.util.RatingEngine

class OyuncuDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOyuncuDetailBinding
    private lateinit var imagePickerHelper: ImagePickerHelper
    private var aktifProfilFotoUri: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOyuncuDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val username = intent.getStringExtra("USERNAME") ?: ""
        val isim = intent.getStringExtra("ISIM") ?: ""
        val mevki = intent.getStringExtra("MEVKI") ?: "Forvet"
        val takimAdi = intent.getStringExtra("TAKIM_ADI") ?: ""
        val ligAdi = intent.getStringExtra("LIG_ADI") ?: ""
        val gelenOyuncu = intent.getSerializableExtra("OYUNCU") as? Oyuncu

        val aktifUsername = when {
            username.isNotEmpty() -> username
            gelenOyuncu?.username?.isNotEmpty() == true -> gelenOyuncu.username
            isim.isNotEmpty() -> isim
            gelenOyuncu?.isim?.isNotEmpty() == true -> gelenOyuncu.isim
            else -> "oyuncu"
        }.removePrefix("@")

        val aktifIsim = when {
            isim.isNotEmpty() -> isim
            gelenOyuncu?.isim?.isNotEmpty() == true -> gelenOyuncu.isim
            else -> aktifUsername
        }

        val aktifMevki = when {
            mevki.isNotEmpty() -> mevki
            gelenOyuncu?.mevki?.isNotEmpty() == true -> gelenOyuncu.mevki
            else -> "Forvet"
        }

        val aktifTakim = when {
            takimAdi.isNotEmpty() -> takimAdi
            gelenOyuncu?.takimAdi?.isNotEmpty() == true -> gelenOyuncu.takimAdi
            else -> ""
        }

        val aktifLig = when {
            ligAdi.isNotEmpty() -> ligAdi
            gelenOyuncu?.ligAdi?.isNotEmpty() == true -> gelenOyuncu.ligAdi
            else -> ""
        }

        aktifProfilFotoUri = gelenOyuncu?.profilFotoUri ?: ""
        val yerel = KadroRepository.yerelProfilGetir(this)
        if (yerel != null && yerel.username.removePrefix("@").equals(aktifUsername, ignoreCase = true) && yerel.profilFotoUri.isNotEmpty()) {
            aktifProfilFotoUri = yerel.profilFotoUri
        }

        // Yalnızca kendi profilini düzenleyebilir; başkasının (örn: Mahmud) profili salt okunurdur!
        val yerelKullaniciMi = yerel != null && (
            yerel.username.removePrefix("@").equals(aktifUsername, ignoreCase = true) ||
            yerel.isim.equals(aktifIsim, ignoreCase = true)
        )

        if (yerelKullaniciMi) {
            binding.btnFotoDegistir.visibility = View.VISIBLE
            // Kamera simgesini döndür
            val rotateCameraAnim = android.view.animation.RotateAnimation(
                0f, 360f,
                android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,
                android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f
            ).apply {
                duration = 2500
                repeatCount = android.view.animation.Animation.INFINITE
                interpolator = android.view.animation.LinearInterpolator()
            }
            binding.ivKameraIkon.startAnimation(rotateCameraAnim)

            // Yüz Doğrulamalı Fotoğraf Seçici Kurulumu (Yalnızca kendi profili için)
            imagePickerHelper = ImagePickerHelper(this) { selectedUri ->
                val base64 = ProfilFotoHelper.uriToBase64(this, selectedUri) ?: selectedUri.toString()
                aktifProfilFotoUri = base64

                val bmp = ProfilFotoHelper.gorselYukle(this, base64)
                if (bmp != null) {
                    binding.ivProfilFoto.visibility = View.VISIBLE
                    binding.ivProfilFoto.setImageBitmap(bmp)
                    binding.tvProfilHarf.visibility = View.GONE
                }

                // Cihazdaki yerel profil kullanıcısı ise yerel hafızaya kaydet
                val mevcutYerel = KadroRepository.yerelProfilGetir(this)
                if (mevcutYerel != null) {
                    KadroRepository.yerelProfilKaydet(
                        this,
                        mevcutYerel.username,
                        mevcutYerel.isim,
                        mevcutYerel.mevki,
                        mevcutYerel.formaNo,
                        profilFotoUri = base64
                    )
                }

                // Firestore oyuncu profillerine kaydet (Bulut üzerinden tüm telefonlara anında akar!)
                KadroRepository.oyuncuProfilFotoGuncelle(aktifUsername, base64)
                Toast.makeText(this, "Profil fotoğrafınız buluta kaydedildi!", Toast.LENGTH_SHORT).show()
            }

            binding.containerProfilFoto.setOnClickListener {
                imagePickerHelper.pickFaceImage()
            }
        } else {
            // Başkasının profilinde kamera rozeti gizlenir; fotoğrafa tıklanınca bulut şeklinde büyük açılır!
            binding.btnFotoDegistir.visibility = View.GONE
            binding.containerProfilFoto.isClickable = true
            binding.containerProfilFoto.isFocusable = true
            binding.containerProfilFoto.setOnClickListener {
                showBuyukFotoBulutDialog(aktifIsim, aktifUsername, aktifProfilFotoUri)
            }
        }

        // İlk Arayüzü Hızlıca Doldur
        arayuzuGuncelle(
            isim = aktifIsim,
            username = aktifUsername,
            mevki = aktifMevki,
            takim = aktifTakim,
            lig = aktifLig,
            toplamMac = gelenOyuncu?.toplamMac ?: 0,
            toplamGol = gelenOyuncu?.let { if (it.toplamGol > 0) it.toplamGol else it.gol } ?: 0,
            toplamSari = gelenOyuncu?.let { if (it.toplamSari > 0) it.toplamSari else it.sari } ?: 0,
            toplamKirmizi = gelenOyuncu?.let { if (it.toplamKirmizi > 0) it.toplamKirmizi else it.kirmizi } ?: 0,
            toplamYedigiGol = gelenOyuncu?.let { if (it.toplamYedigiGol > 0) it.toplamYedigiGol else it.yedigiGol } ?: 0,
            gecmisMaclar = gelenOyuncu?.katildigiMaclar ?: emptyList(),
            gecmisLigler = gelenOyuncu?.katildigiLigler ?: emptyList(),
            profilFotoUri = aktifProfilFotoUri
        )

        binding.btnGeri.setOnClickListener { finish() }

        // Firestore'dan Tam Kariyer Verilerini Çek
        KadroRepository.oyuncuProfiliGetir(aktifUsername) { kayitliOyuncu ->
            runOnUiThread {
                if (kayitliOyuncu != null) {
                    if (kayitliOyuncu.profilFotoUri.isNotEmpty()) {
                        aktifProfilFotoUri = kayitliOyuncu.profilFotoUri
                    }
                    arayuzuGuncelle(
                        isim = if (kayitliOyuncu.isim.isNotEmpty()) kayitliOyuncu.isim else aktifIsim,
                        username = kayitliOyuncu.username,
                        mevki = if (kayitliOyuncu.mevki.isNotEmpty()) kayitliOyuncu.mevki else aktifMevki,
                        takim = if (kayitliOyuncu.takimAdi.isNotEmpty()) kayitliOyuncu.takimAdi else aktifTakim,
                        lig = aktifLig,
                        toplamMac = kayitliOyuncu.toplamMac,
                        toplamGol = kayitliOyuncu.toplamGol,
                        toplamAsist = kayitliOyuncu.toplamAsist,
                        toplamSari = kayitliOyuncu.toplamSari,
                        toplamKirmizi = kayitliOyuncu.toplamKirmizi,
                        toplamYedigiGol = kayitliOyuncu.toplamYedigiGol,
                        gecmisMaclar = kayitliOyuncu.katildigiMaclar,
                        gecmisLigler = kayitliOyuncu.katildigiLigler,
                        profilFotoUri = aktifProfilFotoUri
                    )
                }
                // Profil belgesi Firestore'dan gecikmeli gelse veya boş olsa bile var olan kariyer asla ezilmez.
            }
        }
    }

    private fun arayuzuGuncelle(
        isim: String,
        username: String,
        mevki: String,
        takim: String,
        lig: String,
        toplamMac: Int,
        toplamGol: Int,
        toplamAsist: Int = 0,
        toplamSari: Int,
        toplamKirmizi: Int,
        toplamYedigiGol: Int = 0,
        gecmisMaclar: List<String>,
        gecmisLigler: List<String>,
        profilFotoUri: String = ""
    ) {
        binding.tvProfilIsim.text = isim
        binding.tvProfilUsername.text = "@${username.removePrefix("@")}"
        binding.tvProfilHarf.text = isim.firstOrNull()?.uppercase() ?: username.firstOrNull()?.uppercase() ?: "?"

        val bmp = ProfilFotoHelper.gorselYukle(this, profilFotoUri)
        if (bmp != null) {
            binding.ivProfilFoto.visibility = View.VISIBLE
            binding.ivProfilFoto.setImageBitmap(bmp)
            binding.tvProfilHarf.visibility = View.GONE
        } else {
            binding.ivProfilFoto.visibility = View.GONE
            binding.tvProfilHarf.visibility = View.VISIBLE
        }

        val mevkiEmoji = when (mevki.trim().lowercase()) {
            "kaleci" -> "Kaleci"
            "defans" -> "Defans"
            "orta saha" -> "Orta Saha"
            "forvet" -> "Forvet"
            else -> "$mevki"
        }
        binding.tvProfilMevki.text = mevkiEmoji

        val takimBilgi = when {
            takim.isNotEmpty() && lig.isNotEmpty() -> "• $takim ($lig)"
            takim.isNotEmpty() -> "• $takim"
            lig.isNotEmpty() -> "• $lig"
            else -> ""
        }
        binding.tvProfilTakim.text = takimBilgi
        binding.tvProfilTakim.visibility = if (takimBilgi.isNotEmpty()) View.VISIBLE else View.GONE

        // İstatistikler
        binding.tvToplamMac.text = toplamMac.toString()
        binding.tvToplamGol.text = toplamGol.toString()
        binding.tvToplamAsist.text = toplamAsist.toString()
        binding.tvToplamSari.text = toplamSari.toString()
        binding.tvToplamKirmizi.text = toplamKirmizi.toString()

        // Kaleciye Özel İstatistik (Yediği Gol)
        val isKaleci = mevki.trim().equals("kaleci", ignoreCase = true)
        if (isKaleci) {
            binding.llKaleciIstatistikleri.visibility = View.VISIBLE
            binding.tvToplamYedigiGol.text = toplamYedigiGol.toString()
        } else {
            binding.llKaleciIstatistikleri.visibility = View.GONE
        }

        // 1. LİGLER & TURNUVALAR (Sadece gerçek ligler, tekil maçlar filtrelenir)
        binding.containerLigler.removeAllViews()
        val gecerliLigler = gecmisLigler.filter { ligAdi ->
            ligAdi.isNotBlank() &&
            !ligAdi.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) &&
            !ligAdi.contains("halısaha", ignoreCase = true) &&
            !ligAdi.contains("halisaha", ignoreCase = true)
        }.distinct()

        // 2. NORMAL / TEKİL MAÇLAR LİSTESİ HAZIRLIĞI
        val hamMaclar = gecmisMaclar.filter { it.isNotBlank() }.distinct()
        val birlesikFormatlilar = hamMaclar.filter { it.contains("(") && it.contains(")") }
        val ciplakSkorlular = hamMaclar.filter { it.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) && !it.contains("(") }
        val sadeceBasliklar = hamMaclar.filter { !it.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) && !it.contains("(") }

        val eklenenler = mutableListOf<String>()
        eklenenler.addAll(birlesikFormatlilar)

        for (skor in ciplakSkorlular) {
            val baslik = sadeceBasliklar.firstOrNull()
            val formatli = if (baslik != null) "$baslik ($skor)" else skor
            val prefix = if (formatli.contains("(")) formatli.substringBefore("(") else formatli.substringBeforeLast("-").trim()
            val mevcutIndex = eklenenler.indexOfFirst { it.startsWith(prefix) }
            if (mevcutIndex != -1) {
                eklenenler[mevcutIndex] = formatli
            } else {
                eklenenler.add(formatli)
            }
        }

        for (b in sadeceBasliklar) {
            if (!eklenenler.any { it.startsWith("$b (") || it == b }) {
                eklenenler.add(b)
            }
        }

        val gecerliMaclar = eklenenler.distinct()

        // ESKİ SİSTEMDEN KALAN ŞİŞMELERİ SESSİZCE DÜZELTEN AKILLI SENKRONİZASYON (Gol, Asist ve Yediği Gol)
        val toplamGorev = gecerliLigler.size + gecerliMaclar.size
        val tamamlananGorev = java.util.concurrent.atomic.AtomicInteger(0)
        val gercekToplamGol = java.util.concurrent.atomic.AtomicInteger(0)
        val gercekToplamAsist = java.util.concurrent.atomic.AtomicInteger(0)
        val gercekToplamYedigiGol = java.util.concurrent.atomic.AtomicInteger(0)

        val selfHealKontrol = {
            if (tamamlananGorev.incrementAndGet() >= toplamGorev && toplamGorev > 0) {
                val hesaplananGol = gercekToplamGol.get()
                val hesaplananAsist = gercekToplamAsist.get()
                val hesaplananYedigi = gercekToplamYedigiGol.get()

                runOnUiThread {
                    val mevcutGol = binding.tvToplamGol.text.toString().toIntOrNull() ?: 0
                    val mevcutAsist = binding.tvToplamAsist.text.toString().toIntOrNull() ?: 0
                    val mevcutYedigi = binding.tvToplamYedigiGol.text.toString().toIntOrNull() ?: 0

                    var duzeltilecekGol: Int? = null
                    var duzeltilecekAsist: Int? = null
                    var duzeltilecekYedigi: Int? = null

                    if (mevcutGol != hesaplananGol) {
                        binding.tvToplamGol.text = hesaplananGol.toString()
                        duzeltilecekGol = hesaplananGol
                    }
                    if (mevcutAsist != hesaplananAsist) {
                        binding.tvToplamAsist.text = hesaplananAsist.toString()
                        duzeltilecekAsist = hesaplananAsist
                    }
                    if (isKaleci && mevcutYedigi != hesaplananYedigi) {
                        binding.tvToplamYedigiGol.text = hesaplananYedigi.toString()
                        duzeltilecekYedigi = hesaplananYedigi
                    }

                    if (duzeltilecekGol != null || duzeltilecekAsist != null || duzeltilecekYedigi != null) {
                        KadroRepository.oyuncuProfiliniDuzelt(
                            username = username,
                            netGol = duzeltilecekGol,
                            netAsist = duzeltilecekAsist,
                            netYedigiGol = duzeltilecekYedigi
                        )
                    }
                }
            }
        }

        // 1. LİGLERİ LİSTELE
        if (gecerliLigler.isEmpty()) {
            binding.tvLiglerBos.visibility = View.VISIBLE
            binding.containerLigler.addView(binding.tvLiglerBos)
        } else {
            binding.tvLiglerBos.visibility = View.GONE
            gecerliLigler.forEach { ligAdi ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setBackgroundResource(R.drawable.bg_lig_kart)
                    setPadding(32, 24, 32, 24)
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.bottomMargin = 14
                    layoutParams = lp
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }

                val badge = TextView(this).apply {
                    text = "LİG"
                    setTextColor(0xFF0F3D2E.toInt())
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }

                val title = TextView(this).apply {
                    text = ligAdi
                    setTextColor(0xFF16201C.toInt())
                    textSize = 13.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(24, 0, 16, 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val tvGolBadge = TextView(this).apply {
                    text = if (isKaleci) "..." else "..."
                    setTextColor(0xFF0F3D2E.toInt())
                    textSize = 12.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }

                val tvRatingBadge = TextView(this).apply {
                    visibility = View.GONE
                    setBackgroundResource(R.drawable.bg_rozet_rating)
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 11.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(16, 4, 16, 4)
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.marginStart = 14
                    layoutParams = lp
                }

                card.addView(badge)
                card.addView(title)
                card.addView(tvGolBadge)
                card.addView(tvRatingBadge)
                binding.containerLigler.addView(card)

                KadroRepository.oyuncununLigIstatistigi(ligAdi, username, isim) { ligGol, ligAsist, ligYedigi, ortRating ->
                    gercekToplamGol.addAndGet(ligGol)
                    gercekToplamAsist.addAndGet(ligAsist)
                    gercekToplamYedigiGol.addAndGet(ligYedigi)
                    runOnUiThread {
                        val parcalar = mutableListOf<String>()
                        if (isKaleci || ligYedigi > 0) {
                            parcalar.add("$ligYedigi Yedi")
                            if (ligGol > 0) parcalar.add("$ligGol Gol")
                            if (ligAsist > 0) parcalar.add("$ligAsist Asist")
                        } else {
                            parcalar.add("$ligGol Gol")
                            if (ligAsist > 0) parcalar.add("$ligAsist Asist")
                        }
                        tvGolBadge.text = parcalar.joinToString(" • ")

                        if (ortRating != null) {
                            tvRatingBadge.visibility = View.VISIBLE
                            tvRatingBadge.text = "★ ${RatingEngine.formatPuan(ortRating)} Ort."
                            (tvRatingBadge.background?.mutate() as? android.graphics.drawable.GradientDrawable)
                                ?.setColor(RatingEngine.getRenk(ortRating))
                        } else {
                            tvRatingBadge.visibility = View.GONE
                        }
                    }
                    selfHealKontrol()
                }
            }
        }

        // 2. NORMAL / TEKİL MAÇLARI LİSTELE
        binding.containerMaclar.removeAllViews()

        if (gecerliMaclar.isEmpty()) {
            binding.tvMaclarBos.visibility = View.VISIBLE
            binding.containerMaclar.addView(binding.tvMaclarBos)
        } else {
            binding.tvMaclarBos.visibility = View.GONE
            gecerliMaclar.forEach { macAdi ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setBackgroundResource(R.drawable.bg_lig_kart)
                    setPadding(32, 24, 32, 24)
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.bottomMargin = 14
                    layoutParams = lp
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }

                val badge = TextView(this).apply {
                    text = "MAÇ"
                    setTextColor(0xFF1E7A4D.toInt())
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }

                val title = TextView(this).apply {
                    text = macAdi
                    setTextColor(0xFF16201C.toInt())
                    textSize = 13.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(24, 0, 16, 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val tvGolBadge = TextView(this).apply {
                    text = if (isKaleci) "..." else "..."
                    setTextColor(0xFF1E7A4D.toInt())
                    textSize = 12.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }

                val tvRatingBadge = TextView(this).apply {
                    visibility = View.GONE
                    setBackgroundResource(R.drawable.bg_rozet_rating)
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 11.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(16, 4, 16, 4)
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.marginStart = 14
                    layoutParams = lp
                }

                card.addView(badge)
                card.addView(title)
                card.addView(tvGolBadge)
                card.addView(tvRatingBadge)
                binding.containerMaclar.addView(card)

                KadroRepository.oyuncununMacIstatistigi(macAdi, username, isim) { macGol, macAsist, macYedigi, macRating, isMotm ->
                    gercekToplamGol.addAndGet(macGol)
                    gercekToplamAsist.addAndGet(macAsist)
                    gercekToplamYedigiGol.addAndGet(macYedigi)
                    runOnUiThread {
                        val parcalar = mutableListOf<String>()
                        if (isKaleci || macYedigi > 0) {
                            parcalar.add("$macYedigi Yedi")
                            if (macGol > 0) parcalar.add("$macGol Gol")
                            if (macAsist > 0) parcalar.add("$macAsist Asist")
                        } else {
                            parcalar.add("$macGol Gol")
                            if (macAsist > 0) parcalar.add("$macAsist Asist")
                        }
                        tvGolBadge.text = parcalar.joinToString(" • ")

                        if (macRating != null) {
                            tvRatingBadge.visibility = View.VISIBLE
                            val prefix = if (isMotm) "👑 " else "★ "
                            tvRatingBadge.text = "$prefix${RatingEngine.formatPuan(macRating)}"
                            (tvRatingBadge.background?.mutate() as? android.graphics.drawable.GradientDrawable)
                                ?.setColor(RatingEngine.getRenk(macRating))
                        } else {
                            tvRatingBadge.visibility = View.GONE
                        }
                    }
                    selfHealKontrol()
                }
            }
        }
    }

    private fun showBuyukFotoBulutDialog(isim: String, username: String, fotoUri: String) {
        val dialogBinding = com.example.sahamatik_lig.databinding.DialogFotoBuyutBinding.inflate(layoutInflater)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.tvBulutFotoIsim.text = isim
        val cleanU = username.removePrefix("@")
        dialogBinding.tvBulutFotoUsername.text = "@$cleanU"

        val bmp = ProfilFotoHelper.gorselYukle(this, fotoUri)
        if (bmp != null) {
            dialogBinding.ivBulutBuyukFoto.visibility = View.VISIBLE
            dialogBinding.ivBulutBuyukFoto.setImageBitmap(bmp)
            dialogBinding.tvBulutBuyukHarf.visibility = View.GONE
        } else {
            dialogBinding.ivBulutBuyukFoto.visibility = View.GONE
            dialogBinding.tvBulutBuyukHarf.visibility = View.VISIBLE
            val harf = isim.firstOrNull()?.uppercase() ?: cleanU.firstOrNull()?.uppercase() ?: "?"
            dialogBinding.tvBulutBuyukHarf.text = harf
        }

        dialogBinding.btnBulutFotoKapat.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }
}
