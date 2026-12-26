package com.example.sahamatik_lig.util

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogFotoBuyutBinding
import com.example.sahamatik_lig.databinding.ViewOyuncuProfilIcerikBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.model.Oyuncu
import java.util.concurrent.atomic.AtomicInteger

/**
 * Hem alt navigasyondaki `Profilim` sekmesinin (`ProfilimFragment`) hem de kadrolardan açılan
 * `OyuncuDetailActivity` ekranının tüm veri yükleme, fotoğraf güncelleme, kariyer istatistiği
 * doğrulama ve geçmiş kartı çizim işlemlerini yöneten ortak yardımcı sınıf.
 *
 * Mimari Kural (GEMINI.md):
 * - Tekrar eden (DRY ihlali) profil çizim mantığını tek merkezde toplar.
 * - Activity ve Fragment sınıflarında sıfır veritabanı sorgusu ve sıfır iş mantığı bırakır.
 * - Açık ve Koyu temada yüksek kontrast için tüm dinamik satırlarda anlamsal renk tokenları kullanır.
 */
object ProfilIslemleriYardimcisi {

    /**
     * Alt menüdeki `Profilim` sekmesini yerel oturuma ve bulut verisine bağlar.
     * Aktif oturum yoksa kullanıcıya giriş / profil oluşturma kartını gösterir.
     */
    fun kendiProfilSekmesiniBagla(
        activity: AppCompatActivity,
        binding: ViewOyuncuProfilIcerikBinding,
        gorselSecici: ImagePickerHelper,
        onGirisIstendi: () -> Unit
    ) {
        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        if (yerel == null || yerel.username.isBlank()) {
            binding.layoutOturumYok.visibility = View.VISIBLE
            binding.scrollProfilIcerik.visibility = View.GONE
            binding.btnProfilGirisAc.setOnClickListener { onGirisIstendi() }
            return
        }

        binding.layoutOturumYok.visibility = View.GONE
        binding.scrollProfilIcerik.visibility = View.VISIBLE

        val temizKullaniciAdi = yerel.username.removePrefix("@")
        fotoSeciciyiBagla(activity, temizKullaniciAdi, binding, gorselSecici)

        // Önce yerel oturum verisiyle anında çiz, ardından Firestore kariyer verisiyle tazele
        oyuncuVerisiniEkranaCiz(
            activity = activity,
            binding = binding,
            isim = yerel.isim.ifBlank { temizKullaniciAdi },
            kullaniciAdi = temizKullaniciAdi,
            mevki = yerel.mevki.ifBlank { "Forvet" },
            takim = yerel.takimAdi,
            lig = "",
            toplamMac = yerel.toplamMac,
            toplamGol = yerel.toplamGol,
            toplamAsist = yerel.toplamAsist,
            toplamSari = yerel.toplamSari,
            toplamKirmizi = yerel.toplamKirmizi,
            toplamYedigiGol = yerel.toplamYedigiGol,
            gecmisMaclar = yerel.katildigiMaclar,
            gecmisLigler = yerel.katildigiLigler,
            profilFotoUri = yerel.profilFotoUri
        )

        buluttanKariyerVerisiniYukle(
            activity = activity,
            binding = binding,
            kullaniciAdi = temizKullaniciAdi,
            varsayilanIsim = yerel.isim.ifBlank { temizKullaniciAdi },
            varsayilanMevki = yerel.mevki.ifBlank { "Forvet" },
            varsayilanTakim = yerel.takimAdi,
            varsayilanLig = "",
            varsayilanFoto = yerel.profilFotoUri,
            yerelOturumuSenkronla = true
        )
    }

    /**
     * Takım kadrosundan veya sıralamadan seçilen bir oyuncunun detay ekranını (`OyuncuDetailActivity`)
     * Intent verilerine göre kurar; kendi profili ise fotoğraf düzenlemeye izin verir, başkasının
     * profili ise salt okunur modda büyük fotoğraf önizlemesi açar.
     */
    fun oyuncuDetayEkraniniBagla(
        activity: AppCompatActivity,
        intent: Intent,
        binding: ViewOyuncuProfilIcerikBinding,
        gorselSecici: ImagePickerHelper
    ) {
        binding.layoutOturumYok.visibility = View.GONE
        binding.scrollProfilIcerik.visibility = View.VISIBLE

        val intentUsername = intent.getStringExtra("USERNAME") ?: ""
        val intentIsim = intent.getStringExtra("ISIM") ?: ""
        val intentMevki = intent.getStringExtra("MEVKI") ?: ""
        val intentTakim = intent.getStringExtra("TAKIM_ADI") ?: ""
        val intentLig = intent.getStringExtra("LIG_ADI") ?: ""
        val gelenOyuncu = VeriTasimaYardimcisi.intenttenOku(intent, "OYUNCU", Oyuncu::class.java)

        val aktifKullaniciAdi = when {
            intentUsername.isNotEmpty() -> intentUsername
            !gelenOyuncu?.username.isNullOrEmpty() -> gelenOyuncu!!.username
            intentIsim.isNotEmpty() -> intentIsim
            !gelenOyuncu?.isim.isNullOrEmpty() -> gelenOyuncu!!.isim
            else -> "oyuncu"
        }.removePrefix("@")

        val aktifIsim = when {
            intentIsim.isNotEmpty() -> intentIsim
            !gelenOyuncu?.isim.isNullOrEmpty() -> gelenOyuncu!!.isim
            else -> aktifKullaniciAdi
        }

        val aktifMevki = when {
            intentMevki.isNotEmpty() -> intentMevki
            !gelenOyuncu?.mevki.isNullOrEmpty() -> gelenOyuncu!!.mevki
            else -> "Forvet"
        }

        val aktifTakim = when {
            intentTakim.isNotEmpty() -> intentTakim
            !gelenOyuncu?.takimAdi.isNullOrEmpty() -> gelenOyuncu!!.takimAdi
            else -> ""
        }

        val aktifLig = when {
            intentLig.isNotEmpty() -> intentLig
            !gelenOyuncu?.ligAdi.isNullOrEmpty() -> gelenOyuncu!!.ligAdi
            else -> ""
        }

        val yerel = OturumDeposu.yerelOyuncuGetir(activity)
        val kendiProfiliMi = yerel != null && (
            yerel.username.removePrefix("@").equals(aktifKullaniciAdi, ignoreCase = true) ||
                yerel.isim.equals(aktifIsim, ignoreCase = true)
            )

        var baslangicFoto = gelenOyuncu?.profilFotoUri ?: ""
        if (kendiProfiliMi && yerel.profilFotoUri.isNotEmpty()) {
            baslangicFoto = yerel.profilFotoUri
        }

        // Buluttan güncel fotoğraf gelirse büyütme penceresinde de güncel halini göstermek için saklanır
        var guncelFotoReferansi = baslangicFoto

        if (kendiProfiliMi) {
            fotoSeciciyiBagla(activity, aktifKullaniciAdi, binding, gorselSecici)
        } else {
            binding.btnFotoDegistir.visibility = View.GONE
            binding.containerProfilFoto.setOnClickListener {
                buyukFotoBulutuGoster(activity, aktifIsim, aktifKullaniciAdi, guncelFotoReferansi)
            }
        }

        oyuncuVerisiniEkranaCiz(
            activity = activity,
            binding = binding,
            isim = aktifIsim,
            kullaniciAdi = aktifKullaniciAdi,
            mevki = aktifMevki,
            takim = aktifTakim,
            lig = aktifLig,
            toplamMac = gelenOyuncu?.toplamMac ?: 0,
            toplamGol = gelenOyuncu?.let { if (it.toplamGol > 0) it.toplamGol else it.gol } ?: 0,
            toplamAsist = gelenOyuncu?.let { if (it.toplamAsist > 0) it.toplamAsist else it.asist } ?: 0,
            toplamSari = gelenOyuncu?.let { if (it.toplamSari > 0) it.toplamSari else it.sari } ?: 0,
            toplamKirmizi = gelenOyuncu?.let { if (it.toplamKirmizi > 0) it.toplamKirmizi else it.kirmizi } ?: 0,
            toplamYedigiGol = gelenOyuncu?.let { if (it.toplamYedigiGol > 0) it.toplamYedigiGol else it.yedigiGol } ?: 0,
            gecmisMaclar = gelenOyuncu?.katildigiMaclar ?: emptyList(),
            gecmisLigler = gelenOyuncu?.katildigiLigler ?: emptyList(),
            profilFotoUri = baslangicFoto
        )

        buluttanKariyerVerisiniYukle(
            activity = activity,
            binding = binding,
            kullaniciAdi = aktifKullaniciAdi,
            varsayilanIsim = aktifIsim,
            varsayilanMevki = aktifMevki,
            varsayilanTakim = aktifTakim,
            varsayilanLig = aktifLig,
            varsayilanFoto = baslangicFoto,
            yerelOturumuSenkronla = kendiProfiliMi,
            onFotoGuncellendi = { yeniFoto -> guncelFotoReferansi = yeniFoto }
        )
    }

    /**
     * Kendi profilini görüntüleyen kullanıcı için yüz doğrulamalı fotoğraf seçiciyi bağlar.
     */
    private fun fotoSeciciyiBagla(
        activity: AppCompatActivity,
        kullaniciAdi: String,
        binding: ViewOyuncuProfilIcerikBinding,
        gorselSecici: ImagePickerHelper
    ) {
        binding.btnFotoDegistir.visibility = View.VISIBLE
        binding.containerProfilFoto.setOnClickListener {
            gorselSecici.pickFaceImage { secilenUri: Uri ->
                val base64 = ProfilFotoHelper.uriToBase64(activity, secilenUri) ?: secilenUri.toString()
                val gorsel = ProfilFotoHelper.gorselYukle(activity, base64)
                if (gorsel != null) {
                    binding.ivProfilFoto.visibility = View.VISIBLE
                    binding.ivProfilFoto.setImageBitmap(gorsel)
                    binding.tvProfilHarf.visibility = View.GONE
                }

                val mevcutYerel = OturumDeposu.yerelOyuncuGetir(activity)
                if (mevcutYerel != null) {
                    OturumDeposu.oturumKaydet(
                        baglam = activity,
                        kullaniciAdi = mevcutYerel.username,
                        isim = mevcutYerel.isim,
                        mevki = mevcutYerel.mevki,
                        formaNo = mevcutYerel.formaNo,
                        profilFotoUri = base64,
                        sifreTanimliMi = OturumDeposu.sifreTanimliMi(activity),
                        uid = mevcutYerel.uid,
                        eposta = mevcutYerel.eposta
                    )
                }

                KadroRepository.oyuncuProfilFotoGuncelle(kullaniciAdi, base64)
                Toast.makeText(
                    activity,
                    activity.getString(R.string.profil_foto_kaydedildi),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * Firestore'dan oyuncunun tam kariyer kaydını çeker ve arayüzü günceller.
     */
    private fun buluttanKariyerVerisiniYukle(
        activity: AppCompatActivity,
        binding: ViewOyuncuProfilIcerikBinding,
        kullaniciAdi: String,
        varsayilanIsim: String,
        varsayilanMevki: String,
        varsayilanTakim: String,
        varsayilanLig: String,
        varsayilanFoto: String,
        yerelOturumuSenkronla: Boolean,
        onFotoGuncellendi: (String) -> Unit = {}
    ) {
        KadroRepository.oyuncuProfiliGetir(kullaniciAdi) { kayitliOyuncu ->
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed || kayitliOyuncu == null) {
                    return@runOnUiThread
                }

                val kesinFoto = kayitliOyuncu.profilFotoUri.ifBlank { varsayilanFoto }
                onFotoGuncellendi(kesinFoto)

                if (yerelOturumuSenkronla) {
                    val yerel = OturumDeposu.yerelOyuncuGetir(activity)
                    if (yerel != null && kesinFoto.isNotBlank() && yerel.profilFotoUri != kesinFoto) {
                        OturumDeposu.oturumKaydet(
                            baglam = activity,
                            kullaniciAdi = yerel.username,
                            isim = kayitliOyuncu.isim.ifBlank { yerel.isim },
                            mevki = kayitliOyuncu.mevki.ifBlank { yerel.mevki },
                            formaNo = kayitliOyuncu.formaNo,
                            profilFotoUri = kesinFoto,
                            sifreTanimliMi = OturumDeposu.sifreTanimliMi(activity),
                            uid = kayitliOyuncu.uid.ifBlank { yerel.uid },
                            eposta = kayitliOyuncu.eposta.ifBlank { yerel.eposta }
                        )
                    }
                }

                oyuncuVerisiniEkranaCiz(
                    activity = activity,
                    binding = binding,
                    isim = kayitliOyuncu.isim.ifBlank { varsayilanIsim },
                    kullaniciAdi = kayitliOyuncu.username.ifBlank { kullaniciAdi },
                    mevki = kayitliOyuncu.mevki.ifBlank { varsayilanMevki },
                    takim = kayitliOyuncu.takimAdi.ifBlank { varsayilanTakim },
                    lig = varsayilanLig,
                    toplamMac = kayitliOyuncu.toplamMac,
                    toplamGol = kayitliOyuncu.toplamGol,
                    toplamAsist = kayitliOyuncu.toplamAsist,
                    toplamSari = kayitliOyuncu.toplamSari,
                    toplamKirmizi = kayitliOyuncu.toplamKirmizi,
                    toplamYedigiGol = kayitliOyuncu.toplamYedigiGol,
                    gecmisMaclar = kayitliOyuncu.katildigiMaclar,
                    gecmisLigler = kayitliOyuncu.katildigiLigler,
                    profilFotoUri = kesinFoto
                )
            }
        }
    }

    /**
     * Oyuncu kimlik bilgilerini, kariyer sayaçlarını, lig/maç geçmişi kartlarını ve
     * tutarsız istatistikleri onaran doğrulama akışını ekrana çizer.
     */
    private fun oyuncuVerisiniEkranaCiz(
        activity: AppCompatActivity,
        binding: ViewOyuncuProfilIcerikBinding,
        isim: String,
        kullaniciAdi: String,
        mevki: String,
        takim: String,
        lig: String,
        toplamMac: Int,
        toplamGol: Int,
        toplamAsist: Int,
        toplamSari: Int,
        toplamKirmizi: Int,
        toplamYedigiGol: Int,
        gecmisMaclar: List<String>,
        gecmisLigler: List<String>,
        profilFotoUri: String
    ) {
        val temizKullanici = kullaniciAdi.removePrefix("@")
        binding.tvProfilIsim.text = isim
        binding.tvProfilUsername.text = "@$temizKullanici"
        binding.tvProfilHarf.text =
            isim.firstOrNull()?.uppercase() ?: temizKullanici.firstOrNull()?.uppercase() ?: "?"

        val bmp = ProfilFotoHelper.gorselYukle(activity, profilFotoUri)
        if (bmp != null) {
            binding.ivProfilFoto.visibility = View.VISIBLE
            binding.ivProfilFoto.setImageBitmap(bmp)
            binding.tvProfilHarf.visibility = View.GONE
        } else {
            binding.ivProfilFoto.visibility = View.GONE
            binding.tvProfilHarf.visibility = View.VISIBLE
        }

        binding.tvProfilMevki.text = mevkiMetniniYerellestir(activity, mevki)

        val takimBilgi = when {
            takim.isNotEmpty() && lig.isNotEmpty() -> "• $takim ($lig)"
            takim.isNotEmpty() -> "• $takim"
            lig.isNotEmpty() -> "• $lig"
            else -> ""
        }
        binding.tvProfilTakim.text = takimBilgi
        binding.tvProfilTakim.visibility = if (takimBilgi.isNotEmpty()) View.VISIBLE else View.GONE

        binding.tvToplamMac.text = toplamMac.toString()
        binding.tvToplamGol.text = toplamGol.toString()
        binding.tvToplamAsist.text = toplamAsist.toString()
        binding.tvToplamSari.text = toplamSari.toString()
        binding.tvToplamKirmizi.text = toplamKirmizi.toString()

        val kaleciMi = mevki.trim().equals("kaleci", ignoreCase = true)
        if (kaleciMi) {
            binding.llKaleciIstatistikleri.visibility = View.VISIBLE
            binding.tvToplamYedigiGol.text = toplamYedigiGol.toString()
        } else {
            binding.llKaleciIstatistikleri.visibility = View.GONE
        }

        // 1. Önce Firestore'daki tüm bitirilmiş maç ve ligleri tarayıp eksik geçmişi birleştir
        KadroRepository.oyuncununOynadigiOrganizasyonlariTara(temizKullanici, isim) { tarananLigler, tarananMaclar ->
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                val birlesikLigler = (gecmisLigler + tarananLigler).filter { ligAdi ->
                    ligAdi.isNotBlank() &&
                        !ligAdi.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) &&
                        !ligAdi.contains("halısaha", ignoreCase = true) &&
                        !ligAdi.contains("halisaha", ignoreCase = true)
                }.distinct()

                val birlesikMaclar = tekilMacGecmisiniBirlestir(tarananMaclar + gecmisMaclar)

                // Gerçek maç/lig kayıtlarıyla profil toplamlarını doğrulayan kendi-kendini-onarma sayacı
                val toplamGorev = birlesikLigler.size + birlesikMaclar.size
                val tamamlananGorev = AtomicInteger(0)
                val gercekToplamMac = AtomicInteger(0)
                val gercekToplamGol = AtomicInteger(0)
                val gercekToplamAsist = AtomicInteger(0)
                val gercekToplamSari = AtomicInteger(0)
                val gercekToplamKirmizi = AtomicInteger(0)
                val gercekToplamYedigiGol = AtomicInteger(0)

                val istatistikSenkronKontrol = {
                    if (tamamlananGorev.incrementAndGet() >= toplamGorev && toplamGorev > 0) {
                        val hesaplananMac = gercekToplamMac.get()
                        val hesaplananGol = gercekToplamGol.get()
                        val hesaplananAsist = gercekToplamAsist.get()
                        val hesaplananSari = gercekToplamSari.get()
                        val hesaplananKirmizi = gercekToplamKirmizi.get()
                        val hesaplananYedigi = gercekToplamYedigiGol.get()

                        activity.runOnUiThread {
                            if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread

                            val mevcutMac = binding.tvToplamMac.text.toString().toIntOrNull() ?: 0
                            val mevcutGol = binding.tvToplamGol.text.toString().toIntOrNull() ?: 0
                            val mevcutAsist = binding.tvToplamAsist.text.toString().toIntOrNull() ?: 0
                            val mevcutSari = binding.tvToplamSari.text.toString().toIntOrNull() ?: 0
                            val mevcutKirmizi = binding.tvToplamKirmizi.text.toString().toIntOrNull() ?: 0
                            val mevcutYedigi = binding.tvToplamYedigiGol.text.toString().toIntOrNull() ?: 0

                            var duzeltilecekMac: Int? = null
                            var duzeltilecekGol: Int? = null
                            var duzeltilecekAsist: Int? = null
                            var duzeltilecekSari: Int? = null
                            var duzeltilecekKirmizi: Int? = null
                            var duzeltilecekYedigi: Int? = null

                            if (mevcutMac != hesaplananMac) {
                                binding.tvToplamMac.text = hesaplananMac.toString()
                                duzeltilecekMac = hesaplananMac
                            }
                            if (mevcutGol != hesaplananGol) {
                                binding.tvToplamGol.text = hesaplananGol.toString()
                                duzeltilecekGol = hesaplananGol
                            }
                            if (mevcutAsist != hesaplananAsist) {
                                binding.tvToplamAsist.text = hesaplananAsist.toString()
                                duzeltilecekAsist = hesaplananAsist
                            }
                            if (mevcutSari != hesaplananSari) {
                                binding.tvToplamSari.text = hesaplananSari.toString()
                                duzeltilecekSari = hesaplananSari
                            }
                            if (mevcutKirmizi != hesaplananKirmizi) {
                                binding.tvToplamKirmizi.text = hesaplananKirmizi.toString()
                                duzeltilecekKirmizi = hesaplananKirmizi
                            }
                            if (kaleciMi && mevcutYedigi != hesaplananYedigi) {
                                binding.tvToplamYedigiGol.text = hesaplananYedigi.toString()
                                duzeltilecekYedigi = hesaplananYedigi
                            }

                            if (duzeltilecekMac != null || duzeltilecekGol != null || duzeltilecekAsist != null ||
                                duzeltilecekSari != null || duzeltilecekKirmizi != null || duzeltilecekYedigi != null
                            ) {
                                KadroRepository.oyuncuProfiliniDuzelt(
                                    username = temizKullanici,
                                    netMac = duzeltilecekMac,
                                    netGol = duzeltilecekGol,
                                    netAsist = duzeltilecekAsist,
                                    netSari = duzeltilecekSari,
                                    netKirmizi = duzeltilecekKirmizi,
                                    netYedigiGol = duzeltilecekYedigi
                                )
                            }
                        }
                    }
                }

                // Lig Kartlarını Çiz
                binding.containerLigler.removeAllViews()
                if (birlesikLigler.isEmpty()) {
                    binding.tvLiglerBos.visibility = View.VISIBLE
                    binding.containerLigler.addView(binding.tvLiglerBos)
                } else {
                    binding.tvLiglerBos.visibility = View.GONE
                    birlesikLigler.forEach { ligAdi ->
                        val satir = gecmisSatiriOlustur(
                            activity = activity,
                            rozetMetni = activity.getString(R.string.rozet_lig),
                            rozetRengi = ContextCompat.getColor(activity, R.color.accentGold),
                            baslikMetni = ligAdi
                        )
                        binding.containerLigler.addView(satir.kapsayici)

                        KadroRepository.oyuncununLigTamIstatistigi(ligAdi, temizKullanici, isim) { ist ->
                            gercekToplamMac.addAndGet(ist.macSayisi)
                            gercekToplamGol.addAndGet(ist.gol)
                            gercekToplamAsist.addAndGet(ist.asist)
                            gercekToplamSari.addAndGet(ist.sari)
                            gercekToplamKirmizi.addAndGet(ist.kirmizi)
                            gercekToplamYedigiGol.addAndGet(ist.yedigiGol)
                            activity.runOnUiThread {
                                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                                satir.istatistikMetni.text = kisaIstatistikOzetiUret(kaleciMi, ist.gol, ist.asist, ist.yedigiGol)
                                if (ist.puan != null) {
                                    satir.reytingRozeti.visibility = View.VISIBLE
                                    satir.reytingRozeti.text = RatingEngine.formatPuan(ist.puan)
                                    (satir.reytingRozeti.background?.mutate() as? GradientDrawable)
                                        ?.setColor(RatingEngine.getRenk(ist.puan))
                                } else {
                                    satir.reytingRozeti.visibility = View.GONE
                                }
                            }
                            istatistikSenkronKontrol()
                        }
                    }
                }

                // Tekil Maç Kartlarını Çiz
                binding.containerMaclar.removeAllViews()
                if (birlesikMaclar.isEmpty()) {
                    binding.tvMaclarBos.visibility = View.VISIBLE
                    binding.containerMaclar.addView(binding.tvMaclarBos)
                } else {
                    binding.tvMaclarBos.visibility = View.GONE
                    birlesikMaclar.forEach { macAdi ->
                        val satir = gecmisSatiriOlustur(
                            activity = activity,
                            rozetMetni = activity.getString(R.string.rozet_mac),
                            rozetRengi = ContextCompat.getColor(activity, R.color.successGreen),
                            baslikMetni = macAdi
                        )
                        binding.containerMaclar.addView(satir.kapsayici)

                        KadroRepository.oyuncununMacTamIstatistigi(macAdi, temizKullanici, isim) { ist ->
                            gercekToplamMac.addAndGet(ist.macSayisi)
                            gercekToplamGol.addAndGet(ist.gol)
                            gercekToplamAsist.addAndGet(ist.asist)
                            gercekToplamSari.addAndGet(ist.sari)
                            gercekToplamKirmizi.addAndGet(ist.kirmizi)
                            gercekToplamYedigiGol.addAndGet(ist.yedigiGol)
                            activity.runOnUiThread {
                                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                                satir.istatistikMetni.text = kisaIstatistikOzetiUret(kaleciMi, ist.gol, ist.asist, ist.yedigiGol)
                                if (ist.puan != null) {
                                    satir.reytingRozeti.visibility = View.VISIBLE
                                    val onEk = if (ist.macinAdamiMi) "MA • " else ""
                                    satir.reytingRozeti.text = "$onEk${RatingEngine.formatPuan(ist.puan)}"
                                    (satir.reytingRozeti.background?.mutate() as? GradientDrawable)
                                        ?.setColor(RatingEngine.getRenk(ist.puan))
                                } else {
                                    satir.reytingRozeti.visibility = View.GONE
                                }
                            }
                            istatistikSenkronKontrol()
                        }
                    }
                }
            }
        }
    }

    /**
     * Dinamik oluşturulan lig veya tekil maç satırı bileşenlerini taşır.
     */
    private data class GecmisSatirGorunumu(
        val kapsayici: LinearLayout,
        val istatistikMetni: TextView,
        val reytingRozeti: TextView
    )

    /**
     * Açık ve Koyu temayla uyumlu, `bg_ortak_kart` yüzeyli geçmiş satırı üretir.
     */
    private fun gecmisSatiriOlustur(
        activity: AppCompatActivity,
        rozetMetni: String,
        rozetRengi: Int,
        baslikMetni: String
    ): GecmisSatirGorunumu {
        val yogunluk = activity.resources.displayMetrics.density
        val dp8 = (8 * yogunluk).toInt()
        val dp12 = (12 * yogunluk).toInt()
        val dp16 = (16 * yogunluk).toInt()

        val kapsayici = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.bg_ortak_kart)
            setPadding(dp16, dp12, dp16, dp12)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = dp8
            layoutParams = lp
            gravity = Gravity.CENTER_VERTICAL
        }

        val rozet = TextView(activity).apply {
            text = rozetMetni
            setTextColor(rozetRengi)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
        }

        val baslik = TextView(activity).apply {
            text = baslikMetni
            setTextColor(ContextCompat.getColor(activity, R.color.textDark))
            textSize = 13.5f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp12, 0, dp8, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val istatistik = TextView(activity).apply {
            text = "..."
            setTextColor(ContextCompat.getColor(activity, R.color.textSecondary))
            textSize = 12.5f
            setTypeface(typeface, Typeface.BOLD)
        }

        val reyting = TextView(activity).apply {
            visibility = View.GONE
            setBackgroundResource(R.drawable.bg_rozet_rating)
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp8, (2 * yogunluk).toInt(), dp8, (2 * yogunluk).toInt())
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginStart = dp8
            layoutParams = lp
        }

        kapsayici.addView(rozet)
        kapsayici.addView(baslik)
        kapsayici.addView(istatistik)
        kapsayici.addView(reyting)

        return GecmisSatirGorunumu(kapsayici, istatistik, reyting)
    }

    private fun mevkiMetniniYerellestir(activity: AppCompatActivity, mevki: String): String {
        return when (mevki.trim().lowercase()) {
            "kaleci" -> activity.getString(R.string.mevki_kaleci)
            "defans" -> activity.getString(R.string.mevki_defans)
            "orta saha" -> activity.getString(R.string.mevki_orta_saha)
            "forvet" -> activity.getString(R.string.mevki_forvet)
            else -> mevki
        }
    }

    private fun kisaIstatistikOzetiUret(
        kaleciMi: Boolean,
        gol: Int,
        asist: Int,
        yedigiGol: Int
    ): String {
        val parcalar = mutableListOf<String>()
        if (kaleciMi || yedigiGol > 0) {
            parcalar.add("$yedigiGol Yedi")
            if (gol > 0) parcalar.add("$gol Gol")
            if (asist > 0) parcalar.add("$asist Asist")
        } else {
            parcalar.add("$gol Gol")
            if (asist > 0) parcalar.add("$asist Asist")
        }
        return parcalar.joinToString(" • ")
    }

    private fun tekilMacGecmisiniBirlestir(gecmisMaclar: List<String>): List<String> {
        val hamMaclar = gecmisMaclar.filter { it.isNotBlank() }.distinct()
        val birlesikFormatlilar = hamMaclar.filter { it.contains("(") && it.contains(")") }
        val ciplakSkorlular = hamMaclar.filter { it.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) && !it.contains("(") }
        val sadeceBasliklar = hamMaclar.filter { !it.matches(Regex(".*\\d+\\s*-\\s*\\d+.*")) && !it.contains("(") }

        val eklenenler = mutableListOf<String>()
        val gorulenMacAdlari = mutableSetOf<String>()
        for (birlesik in birlesikFormatlilar) {
            val macAdiAnahtar = birlesik.substringBefore("(").trim().lowercase()
            if (gorulenMacAdlari.add(macAdiAnahtar)) {
                eklenenler.add(birlesik)
            }
        }

        for (skor in ciplakSkorlular) {
            val baslik = sadeceBasliklar.firstOrNull()
            val formatli = if (baslik != null) "$baslik ($skor)" else skor
            val onEk = if (formatli.contains("(")) {
                formatli.substringBefore("(")
            } else {
                formatli.substringBeforeLast("-").trim()
            }
            val mevcutIndeks = eklenenler.indexOfFirst { it.startsWith(onEk) }
            if (mevcutIndeks != -1) {
                eklenenler[mevcutIndeks] = formatli
            } else {
                eklenenler.add(formatli)
            }
        }

        for (baslik in sadeceBasliklar) {
            if (!eklenenler.any { it.startsWith("$baslik (") || it == baslik }) {
                eklenenler.add(baslik)
            }
        }
        return eklenenler.distinct()
    }

    /**
     * Başka bir oyuncunun profil fotoğrafına dokunulduğunda büyük boy önizleme bulutunu açar.
     */
    private fun buyukFotoBulutuGoster(
        activity: AppCompatActivity,
        isim: String,
        kullaniciAdi: String,
        fotoUri: String
    ) {
        val dialogBinding = DialogFotoBuyutBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(dialogBinding.root)
            .create()

        val temizKullanici = kullaniciAdi.removePrefix("@")
        dialogBinding.tvBulutFotoIsim.text = isim
        dialogBinding.tvBulutFotoUsername.text = "@$temizKullanici"

        val bmp = ProfilFotoHelper.gorselYukle(activity, fotoUri)
        if (bmp != null) {
            dialogBinding.ivBulutBuyukFoto.visibility = View.VISIBLE
            dialogBinding.ivBulutBuyukFoto.setImageBitmap(bmp)
            dialogBinding.tvBulutBuyukHarf.visibility = View.GONE
        } else {
            dialogBinding.ivBulutBuyukFoto.visibility = View.GONE
            dialogBinding.tvBulutBuyukHarf.visibility = View.VISIBLE
            dialogBinding.tvBulutBuyukHarf.text =
                isim.firstOrNull()?.uppercase() ?: temizKullanici.firstOrNull()?.uppercase() ?: "?"
        }

        dialogBinding.btnBulutFotoKapat.setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }
}
