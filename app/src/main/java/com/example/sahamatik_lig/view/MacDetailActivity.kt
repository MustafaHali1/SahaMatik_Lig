package com.example.sahamatik_lig.view

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.adapter.OyuncuAramaAdapter
import com.example.sahamatik_lig.databinding.ActivityMacDetailBinding
import com.example.sahamatik_lig.databinding.BottomSheetOyuncuOlayBinding
import com.example.sahamatik_lig.databinding.DialogOyuncuAraSecBinding
import com.example.sahamatik_lig.databinding.DialogOyuncuBulutBinding
import com.example.sahamatik_lig.databinding.ItemSahaOyuncuBinding
import com.example.sahamatik_lig.databinding.ItemYedekOyuncuBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Oyuncu
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.util.ProfilFotoHelper
import com.google.android.material.bottomsheet.BottomSheetDialog

/**
 * MacDetailActivity — Sofascore Tarzı Sade ve Hızlı Halı Saha Maç Yönetimi.
 *
 * Özellikler:
 *  - 7 Oyuncu Sahada (Mevkilerine göre dinamik diziliş)
 *  - Diğer tüm oyuncular "Y. Kulübesi" (Yedekler) bölümünde
 *  - Oyuncuya dokunulduğunda "Bulut Mini Kartı" açılır (Ekran kapanmaz/kesilmez)
 *  - Gol, kart veya oyuncu değişikliğinde dakika SORULMAZ, anında uygulanır!
 *  - Kurucu/Yönetici Kilidi: Sadece maçı oluşturan cihaz olay ekleyebilir/değişiklik yapabilir
 *  - Maçtan çıkışta skor Firestore'a kaydedilir ve oyuncu kariyer istatistikleri güncellenir
 */
class MacDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMacDetailBinding

    // Maç Bilgileri
    private var evTakim: String = ""
    private var depTakim: String = ""
    private var ligAdi: String = ""
    private var formatTipi: String = ""
    private var macId: Int = -1
    private var hafta: Int = 1
    private var ligOlusturanId: String = ""
    private var aktifLig: com.example.sahamatik_lig.model.Lig? = null
    private var macDahaOnceKaydedildiMi: Boolean = false
    private var macBitirildiMi: Boolean = false
    private val oncekiOyuncuStats = mutableMapOf<String, Map<String, Int>>()
    private val oyunaGirenAnahtarlar = mutableSetOf<String>()
    private var macinAdamiKey: String = ""

    // Skorlar
    private var evSkor: Int = 0
    private var depSkor: Int = 0
    private val MAX_SKOR_LIMIT = 30

    // Kadrolar (Sahadaki 7 kişi + Kulübedeki yedekler)
    private val evSahadakiler = mutableListOf<Oyuncu>()
    private val evYedekler = mutableListOf<Oyuncu>()

    private val depSahadakiler = mutableListOf<Oyuncu>()
    private val depYedekler = mutableListOf<Oyuncu>()

    // Hangi takımın kadrosu görüntüleniyor (true: Ev Sahibi, false: Deplasman)
    private var isEvSecili: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMacDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Intent verilerini al
        evTakim    = intent.getStringExtra("EV_TAKIM")    ?: ""
        depTakim   = intent.getStringExtra("DEP_TAKIM")   ?: ""
        ligAdi     = intent.getStringExtra("LIG_ADI")     ?: ""
        formatTipi = intent.getStringExtra("FORMAT_TIPI") ?: ""
        macId      = intent.getIntExtra("MAC_ID", -1)
        hafta      = intent.getIntExtra("HAFTA", 1)
        evSkor     = intent.getIntExtra("EV_SKOR", 0)
        depSkor    = intent.getIntExtra("DEP_SKOR", 0)

        // Başlıklar ve Logolar
        binding.tvEvAdi.text = evTakim
        binding.tvDepAdi.text = depTakim
        binding.tvHaftaLabel.text = if (hafta > 1) {
            getString(com.example.sahamatik_lig.R.string.mac_hafta_detayi_baslik, hafta)
        } else {
            getString(com.example.sahamatik_lig.R.string.mac_detayi_baslik)
        }
        binding.btnTabEv.text = "$evTakim"
        binding.btnTabDep.text = "$depTakim"

        ImagePickerHelper.uriGetir(this, "logo_${ligAdi}_$evTakim")?.let { binding.ivEvLogo.setImageURI(it) }
        ImagePickerHelper.uriGetir(this, "logo_${ligAdi}_$depTakim")?.let { binding.ivDepLogo.setImageURI(it) }

        // Takım isimlerine veya logolarına tıklandığında TakimDetailActivity'ye git
        val evDetayAc = {
            if (evTakim.isNotEmpty()) {
                val intent = Intent(this, TakimDetailActivity::class.java).apply {
                    putExtra("TAKIM_ADI", evTakim)
                    putExtra("LIG_ADI", ligAdi)
                    putExtra("MAC_BITIRILDI_MI", macBitirildiMi)
                }
                startActivity(intent)
            }
        }
        binding.ivEvLogo.setOnClickListener { evDetayAc() }
        binding.tvEvAdi.setOnClickListener { evDetayAc() }

        val depDetayAc = {
            if (depTakim.isNotEmpty()) {
                val intent = Intent(this, TakimDetailActivity::class.java).apply {
                    putExtra("TAKIM_ADI", depTakim)
                    putExtra("LIG_ADI", ligAdi)
                    putExtra("MAC_BITIRILDI_MI", macBitirildiMi)
                }
                startActivity(intent)
            }
        }
        binding.ivDepLogo.setOnClickListener { depDetayAc() }
        binding.tvDepAdi.setOnClickListener { depDetayAc() }

        skorGuncelle()

        // Kaydedilmiş maç skoru ve oyuncu istatistikleri varsa Firestore'dan al ve güncelle
        if (ligAdi.isNotEmpty() && macId != -1) {
            KadroRepository.macSonuclariYukle(ligAdi, onResult = { sonuclar ->
                val kayitli = sonuclar.find { it.macId == macId }
                if (kayitli != null && kayitli.isOynandi) {
                    macDahaOnceKaydedildiMi = kayitli.kariyereIslendiMi
                    macBitirildiMi = kayitli.macBitirildiMi
                    macinAdamiKey = kayitli.macinAdamiUsername.removePrefix("@").lowercase().trim()
                    oncekiOyuncuStats.clear()
                    kayitli.oyuncuIstatistikleri.forEach { (u, stats) ->
                        val clean = u.removePrefix("@").lowercase().trim()
                        val oyunaGirdiVal = (stats["oyunaGirdi"] ?: -1L).toInt()
                        if (oyunaGirdiVal == 1) {
                            oyunaGirenAnahtarlar.add(clean)
                        }
                        oncekiOyuncuStats[clean] = mapOf(
                            "gol" to (stats["gol"] ?: 0L).toInt(),
                            "asist" to (stats["asist"] ?: 0L).toInt(),
                            "sari" to (stats["sari"] ?: 0L).toInt(),
                            "kirmizi" to (stats["kirmizi"] ?: 0L).toInt(),
                            "yedigiGol" to (stats["yedigiGol"] ?: 0L).toInt(),
                            "isYedek" to (stats["isYedek"] ?: -1L).toInt(),
                            "oyunaGirdi" to oyunaGirdiVal,
                            "rating" to (stats["rating"] ?: 0L).toInt()
                        )
                    }
                    runOnUiThread {
                        evSkor = kayitli.skor1
                        depSkor = kayitli.skor2
                        skorGuncelle()
                        binding.layoutKadroEklemeButonlari.visibility = if (duzenlenebilirMi()) View.VISIBLE else View.GONE
                        // Kaydedilmiş kadro dizilişi ve istatistikleri hemen sahaya yansıt
                        ilkKadroYuklendiMi = false
                        kadrolariYukle()
                    }
                }
            })
        }

        // Kurucu / Yetkili ve Format kontrolü için lig bilgisini yükle
        if (ligAdi.isNotEmpty()) {
            KadroRepository.ligGetir(ligAdi) { lig ->
                if (lig != null) {
                    aktifLig = lig
                    ligOlusturanId = lig.olusturanId
                    if (formatTipi.isEmpty()) {
                        formatTipi = lig.formatTipi
                    }
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            binding.layoutKadroEklemeButonlari.visibility = if (duzenlenebilirMi()) View.VISIBLE else View.GONE
                        }
                    }
                }
            }
        }

        // Takım Sekme Butonları
        binding.btnTabEv.setOnClickListener {
            if (!isEvSecili) {
                isEvSecili = true
                takimSekmesiGuncelle()
            }
        }

        binding.btnTabDep.setOnClickListener {
            if (isEvSecili) {
                isEvSecili = false
                takimSekmesiGuncelle()
            }
        }

        // Kaptan / Yönetici Butonları (Maç Kurulduktan Sonra da Kadro Ekleme & Link Paylaşma)
        binding.btnMacOyuncuEkle.setOnClickListener {
            val hedefTakim = if (isEvSecili) evTakim else depTakim
            val macMevcutUsernameler = (evSahadakiler + evYedekler + depSahadakiler + depYedekler).map {
                (if (it.username.isNotEmpty()) it.username else it.isim).removePrefix("@").lowercase().trim()
            }.toSet()

            val acVeEkle = { engellenenler: Set<String> ->
                showOyuncuAraSecDialog(haricTutulanUsernameler = engellenenler) { secilenOyuncu ->
                    KadroRepository.takimaOyuncuEkleKontrollu(
                        ligAdi = ligAdi,
                        takimAdi = hedefTakim,
                        oyuncu = secilenOyuncu,
                        maxKontenjan = 10,
                        onSuccess = {
                            Toast.makeText(this, "${secilenOyuncu.isim} kadroya eklendi!", Toast.LENGTH_SHORT).show()
                            kadrolariYukle()
                        },
                        onLimitDolu = {
                            Toast.makeText(this, "Takım kontenjanı dolu (Maksimum 10 oyuncu)!", Toast.LENGTH_LONG).show()
                        },
                        onError = { e ->
                            Toast.makeText(this, e.message ?: "Ekleme başarısız", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }

            if (formatTipi != "TEKIL_MAC") {
                KadroRepository.ligdekiTumOyuncular(ligAdi) { tumTakimlarOyuncular ->
                    val ligdekiTumUsernameler = tumTakimlarOyuncular.values.flatten().map {
                        (if (it.username.isNotEmpty()) it.username else it.isim).removePrefix("@").lowercase().trim()
                    }.toSet()
                    runOnUiThread {
                        acVeEkle(macMevcutUsernameler + ligdekiTumUsernameler)
                    }
                }
            } else {
                acVeEkle(macMevcutUsernameler)
            }
        }

        binding.btnMacDavetLinki.setOnClickListener {
            val hedefTakim = if (isEvSecili) evTakim else depTakim
            KadroRepository.davetLinkiPaylas(this, ligAdi, hedefTakim)
        }

        // Geri Tuşları: Çıkış alert mesajı göster
        binding.tvBack.setOnClickListener { showCikisKayitDialog() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showCikisKayitDialog()
            }
        })

        // Kadroları Firestore'dan Çek
        kadrolariYukle()
    }

    override fun onResume() {
        super.onResume()
        ImagePickerHelper.uriGetir(this, "logo_${ligAdi}_$evTakim")?.let { binding.ivEvLogo.setImageURI(it) }
        ImagePickerHelper.uriGetir(this, "logo_${ligAdi}_$depTakim")?.let { binding.ivDepLogo.setImageURI(it) }
        kadrolariYukle()
    }

    // ─── SKOR ─────────────────────────────────────────────────────────────────

    private fun skorGuncelle() {
        binding.tvEvSkor.text = evSkor.toString()
        binding.tvDepSkor.text = depSkor.toString()
    }

    // ─── KADROLAR VE 7 KİŞİLİK HALI SAHA AYRIMI ───────────────────────────────

    private var ilkKadroYuklendiMi = false

    private fun kadrolariYukle() {
        KadroRepository.takimOyunculariniGetir(ligAdi, evTakim) { evTum ->
            if (!ilkKadroYuklendiMi) {
                ayristirKadro(evTum, evSahadakiler, evYedekler)
            } else {
                kadroyuKoruVeGuncelle(evTum, evSahadakiler, evYedekler)
            }

            KadroRepository.takimOyunculariniGetir(ligAdi, depTakim) { depTum ->
                if (!ilkKadroYuklendiMi) {
                    ayristirKadro(depTum, depSahadakiler, depYedekler)
                    ilkKadroYuklendiMi = true
                } else {
                    kadroyuKoruVeGuncelle(depTum, depSahadakiler, depYedekler)
                }

                skorlariOyuncularaGoreSenkronizeEt()

                runOnUiThread {
                    takimSekmesiGuncelle()
                }
            }
        }
    }

    private fun kaleciYedigiGolleriSenkronizeEt(): Boolean {
        var degisti = false

        // Ev sahibi kalecileri -> Deplasman skoru (depSkor) kadar gol yemiş olmalı
        val evTum = evSahadakiler + evYedekler
        val evKaleciler = evTum.filter { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
        val evYedigiToplam = evTum.sumOf { it.yedigiGol }
        if (depSkor > evYedigiToplam && evKaleciler.isNotEmpty()) {
            val fark = depSkor - evYedigiToplam
            val hedefKaleci = evSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) && it.kirmizi == 0 }
                ?: evSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
                ?: evKaleciler.first()
            hedefKaleci.yedigiGol += fark
            val hedefLig = if (hedefKaleci.ligAdi.isNotBlank()) hedefKaleci.ligAdi else ligAdi
            if (hedefKaleci.id.isNotBlank()) {
                KadroRepository.oyuncuGuncelle(
                    ligAdi = hedefLig,
                    takimAdi = evTakim,
                    oyuncuId = hedefKaleci.id,
                    guncellenenVeri = mapOf("yedigiGol" to hedefKaleci.yedigiGol)
                )
            }
            degisti = true
        }

        // Deplasman kalecileri -> Ev sahibi skoru (evSkor) kadar gol yemiş olmalı
        val depTum = depSahadakiler + depYedekler
        val depKaleciler = depTum.filter { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
        val depYedigiToplam = depTum.sumOf { it.yedigiGol }
        if (evSkor > depYedigiToplam && depKaleciler.isNotEmpty()) {
            val fark = evSkor - depYedigiToplam
            val hedefKaleci = depSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) && it.kirmizi == 0 }
                ?: depSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
                ?: depKaleciler.first()
            hedefKaleci.yedigiGol += fark
            val hedefLig = if (hedefKaleci.ligAdi.isNotBlank()) hedefKaleci.ligAdi else ligAdi
            if (hedefKaleci.id.isNotBlank()) {
                KadroRepository.oyuncuGuncelle(
                    ligAdi = hedefLig,
                    takimAdi = depTakim,
                    oyuncuId = hedefKaleci.id,
                    guncellenenVeri = mapOf("yedigiGol" to hedefKaleci.yedigiGol)
                )
            }
            degisti = true
        }

        return degisti
    }

    private fun skorlariOyuncularaGoreSenkronizeEt() {
        val evOyuncuGol = (evSahadakiler + evYedekler).sumOf { it.gol }
        val depOyuncuGol = (depSahadakiler + depYedekler).sumOf { it.gol }
        var degisti = false
        if (evOyuncuGol > evSkor) {
            evSkor = evOyuncuGol
            degisti = true
        }
        if (depOyuncuGol > depSkor) {
            depSkor = depOyuncuGol
            degisti = true
        }
        if (kaleciYedigiGolleriSenkronizeEt()) {
            degisti = true
        }
        if (degisti) {
            runOnUiThread {
                skorGuncelle()
            }
            araKaydetMacDurumu()
        }
    }

    private fun oyuncuEslesiyorMu(o1: Oyuncu, o2: Oyuncu): Boolean {
        // 1. Önce Firestore benzersiz id kontrolü
        if (o1.id.isNotEmpty() && o2.id.isNotEmpty()) {
            return o1.id == o2.id
        }
        // 2. Kullanıcı adı (@username) kontrolü
        val u1 = o1.username.removePrefix("@").lowercase().trim()
        val u2 = o2.username.removePrefix("@").lowercase().trim()
        if (u1.isNotEmpty() && u2.isNotEmpty()) {
            return u1 == u2
        }
        // 3. İsim eşleşiyorsa; kadroda aynı isimli farklı oyuncuları (örn: iki Burak) ayırt etmek için forma no veya mevki kontrolü
        if (o1.isim.trim().equals(o2.isim.trim(), ignoreCase = true)) {
            if (o1.formaNo > 0 && o2.formaNo > 0) {
                return o1.formaNo == o2.formaNo
            }
            if (o1.mevki.isNotBlank() && o2.mevki.isNotBlank()) {
                return o1.mevki.trim().equals(o2.mevki.trim(), ignoreCase = true)
            }
            return true
        }
        return false
    }

    private fun oyuncuAnahtar(oyuncu: Oyuncu): String {
        val u = oyuncu.username.removePrefix("@").lowercase().trim()
        if (u.isNotEmpty() && !u.startsWith("null")) return u
        if (oyuncu.id.isNotEmpty()) return oyuncu.id
        val cleanName = oyuncu.isim.lowercase().replace(" ", "_").trim()
        return if (oyuncu.formaNo > 0) "${cleanName}_${oyuncu.formaNo}" else "${cleanName}_${oyuncu.mevki.lowercase().trim()}"
    }

    private fun oyuncuIstatistikBul(oyuncu: Oyuncu): Map<String, Int>? {
        val k1 = oyuncuAnahtar(oyuncu)
        if (oncekiOyuncuStats.containsKey(k1)) return oncekiOyuncuStats[k1]

        val u = oyuncu.username.removePrefix("@").lowercase().trim()
        if (u.isNotEmpty() && oncekiOyuncuStats.containsKey(u)) return oncekiOyuncuStats[u]

        if (oyuncu.id.isNotEmpty() && oncekiOyuncuStats.containsKey(oyuncu.id)) return oncekiOyuncuStats[oyuncu.id]

        val nameNo = "${oyuncu.isim.lowercase().replace(" ", "_").trim()}_${oyuncu.formaNo}"
        if (oncekiOyuncuStats.containsKey(nameNo)) return oncekiOyuncuStats[nameNo]

        val nameMevki = "${oyuncu.isim.lowercase().replace(" ", "_").trim()}_${oyuncu.mevki.lowercase().trim()}"
        if (oncekiOyuncuStats.containsKey(nameMevki)) return oncekiOyuncuStats[nameMevki]

        val justName = oyuncu.isim.lowercase().trim()
        if (oncekiOyuncuStats.containsKey(justName)) return oncekiOyuncuStats[justName]

        return null
    }

    private fun kadroyuKoruVeGuncelle(
        firestoreOyuncular: List<Oyuncu>,
        sahadakiler: MutableList<Oyuncu>,
        yedekler: MutableList<Oyuncu>
    ) {
        val yerel = KadroRepository.yerelProfilGetir(this)

        // 1. Sahadaki oyuncuların mevkisini/fotoğrafını güncelle, AMA sahadaki yerini ve maç istatistiklerini (gol, kart) koru!
        for (i in sahadakiler.indices) {
            val mevcut = sahadakiler[i]
            val fs = firestoreOyuncular.find { oyuncuEslesiyorMu(it, mevcut) }
            var foto = fs?.profilFotoUri ?: mevcut.profilFotoUri
            if (foto.isBlank() && yerel != null && yerel.profilFotoUri.isNotBlank()) {
                val cleanMevcut = (if (mevcut.username.isNotEmpty()) mevcut.username else mevcut.isim).removePrefix("@").lowercase().trim()
                val cleanYerel = yerel.username.removePrefix("@").lowercase().trim()
                if (cleanMevcut == cleanYerel || mevcut.isim.equals(yerel.isim, ignoreCase = true)) {
                    foto = yerel.profilFotoUri
                }
            }
            sahadakiler[i] = mevcut.copy(
                profilFotoUri = foto,
                isim = fs?.isim ?: mevcut.isim,
                mevki = fs?.mevki ?: mevcut.mevki
            )
        }

        // 2. Kulübedeki oyuncuların mevkisini/fotoğrafını güncelle, kulübedeki yerini koru!
        for (i in yedekler.indices) {
            val mevcut = yedekler[i]
            val fs = firestoreOyuncular.find { oyuncuEslesiyorMu(it, mevcut) }
            var foto = fs?.profilFotoUri ?: mevcut.profilFotoUri
            if (foto.isBlank() && yerel != null && yerel.profilFotoUri.isNotBlank()) {
                val cleanMevcut = (if (mevcut.username.isNotEmpty()) mevcut.username else mevcut.isim).removePrefix("@").lowercase().trim()
                val cleanYerel = yerel.username.removePrefix("@").lowercase().trim()
                if (cleanMevcut == cleanYerel || mevcut.isim.equals(yerel.isim, ignoreCase = true)) {
                    foto = yerel.profilFotoUri
                }
            }
            yedekler[i] = mevcut.copy(
                profilFotoUri = foto,
                isim = fs?.isim ?: mevcut.isim,
                mevki = fs?.mevki ?: mevcut.mevki
            )
        }

        // 3. Yeni eklenen oyuncu varsa (ne sahada ne kulübede)
        for (fs in firestoreOyuncular) {
            val sahadaVar = sahadakiler.any { oyuncuEslesiyorMu(it, fs) }
            val yedekteVar = yedekler.any { oyuncuEslesiyorMu(it, fs) }
            if (!sahadaVar && !yedekteVar) {
                var foto = fs.profilFotoUri
                if (foto.isBlank() && yerel != null && yerel.profilFotoUri.isNotBlank()) {
                    val cleanFs = (if (fs.username.isNotEmpty()) fs.username else fs.isim).removePrefix("@").lowercase().trim()
                    val cleanYerel = yerel.username.removePrefix("@").lowercase().trim()
                    if (cleanFs == cleanYerel || fs.isim.equals(yerel.isim, ignoreCase = true)) {
                        foto = yerel.profilFotoUri
                    }
                }
                val yeni = fs.copy(profilFotoUri = foto, gol = 0, asist = 0, sari = 0, kirmizi = 0)
                val isKaleci = yeni.mevki.trim().equals("Kaleci", ignoreCase = true)
                val sahadaKaleciVarMi = sahadakiler.any { it.kirmizi == 0 && it.mevki.trim().equals("Kaleci", ignoreCase = true) }

                // Eğer yeni oyuncu Kaleciyse ve sahada zaten aktif bir kaleci varsa veya saha 7 kişiyse doğrudan yedeğe at
                if (isKaleci && sahadaKaleciVarMi) {
                    yedekler.add(yeni)
                } else if (sahadakiler.size < 7) {
                    sahadakiler.add(yeni)
                    oyuncuyuOyunaGirdiIsaretle(yeni)
                } else {
                    yedekler.add(yeni)
                }
            }
        }

        for (s in sahadakiler) {
            oyuncuyuOyunaGirdiIsaretle(s)
        }

        // 4. Firestore'dan tamamen silinen oyuncu varsa temizle
        sahadakiler.removeAll { s -> !firestoreOyuncular.any { oyuncuEslesiyorMu(it, s) } }
        yedekler.removeAll { y -> !firestoreOyuncular.any { oyuncuEslesiyorMu(it, y) } }

        // Fotoğrafı eksik olanlar için asenkron profil sorgusu
        for (oyuncu in (sahadakiler + yedekler)) {
            if (oyuncu.profilFotoUri.isBlank()) {
                val rawUsername = if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim
                KadroRepository.oyuncuProfiliGetir(rawUsername) { profil ->
                    if (profil != null && profil.profilFotoUri.isNotBlank()) {
                        val sIndex = sahadakiler.indexOfFirst { oyuncuEslesiyorMu(it, oyuncu) }
                        if (sIndex != -1) {
                            sahadakiler[sIndex] = sahadakiler[sIndex].copy(profilFotoUri = profil.profilFotoUri)
                            runOnUiThread { takimSekmesiGuncelle() }
                        } else {
                            val yIndex = yedekler.indexOfFirst { oyuncuEslesiyorMu(it, oyuncu) }
                            if (yIndex != -1) {
                                yedekler[yIndex] = yedekler[yIndex].copy(profilFotoUri = profil.profilFotoUri)
                                runOnUiThread { takimSekmesiGuncelle() }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun oyuncuyuOyunaGirdiIsaretle(oyuncu: Oyuncu) {
        oyunaGirenAnahtarlar.add(oyuncuAnahtar(oyuncu))
        val u = oyuncu.username.removePrefix("@").lowercase().trim()
        if (u.isNotEmpty()) oyunaGirenAnahtarlar.add(u)
    }

    private fun oyuncuOyunaGirdiMi(oyuncu: Oyuncu, sahadaMi: Boolean): Boolean {
        if (sahadaMi) return true
        val k = oyuncuAnahtar(oyuncu)
        if (oyunaGirenAnahtarlar.contains(k)) return true
        val u = oyuncu.username.removePrefix("@").lowercase().trim()
        if (u.isNotEmpty() && oyunaGirenAnahtarlar.contains(u)) return true
        val stat = oyuncuIstatistikBul(oyuncu)
        if (stat?.get("oyunaGirdi") == 1) return true
        if (oyuncu.gol > 0 || oyuncu.asist > 0 || oyuncu.sari > 0 || oyuncu.kirmizi > 0 || oyuncu.yedigiGol > 0) return true
        return false
    }

    private fun ayristirKadro(
        tumOyuncular: List<Oyuncu>,
        sahadakiler: MutableList<Oyuncu>,
        yedekler: MutableList<Oyuncu>
    ) {
        sahadakiler.clear()
        yedekler.clear()

        if (tumOyuncular.isEmpty()) return

        val yerel = KadroRepository.yerelProfilGetir(this)

        // Maç içi istatistikleri ve profil fotoğraflarını ayarla
        val hazirlananOyuncular = tumOyuncular.map { oyuncu ->
            val macStat = oyuncuIstatistikBul(oyuncu)

            // Eğer fotoğrafı boşsa ve yerel kullanıcı ile eşleşiyorsa yerel profilin fotoğrafını eşle
            var guncelFoto = oyuncu.profilFotoUri
            if (guncelFoto.isBlank() && yerel != null && yerel.profilFotoUri.isNotBlank()) {
                val cleanMevcut = (if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim).removePrefix("@").lowercase().trim()
                val cleanYerel = yerel.username.removePrefix("@").lowercase().trim()
                if (cleanMevcut == cleanYerel || oyuncu.isim.equals(yerel.isim, ignoreCase = true)) {
                    guncelFoto = yerel.profilFotoUri
                }
            }

            val bazOyuncu = if (guncelFoto != oyuncu.profilFotoUri) oyuncu.copy(profilFotoUri = guncelFoto) else oyuncu

            if (macStat != null) {
                bazOyuncu.copy(
                    gol = macStat["gol"] ?: bazOyuncu.gol,
                    asist = macStat["asist"] ?: bazOyuncu.asist,
                    sari = macStat["sari"] ?: bazOyuncu.sari,
                    kirmizi = macStat["kirmizi"] ?: bazOyuncu.kirmizi,
                    yedigiGol = macStat["yedigiGol"] ?: bazOyuncu.yedigiGol
                )
            } else {
                bazOyuncu
            }
        }

        val kayitliKonumVar = hazirlananOyuncular.any { oyuncu ->
            val stat = oyuncuIstatistikBul(oyuncu)
            stat != null && stat["isYedek"] != null && stat["isYedek"] != -1
        }

        if (kayitliKonumVar) {
            for (oyuncu in hazirlananOyuncular) {
                val stat = oyuncuIstatistikBul(oyuncu)
                val isYedekVal = stat?.get("isYedek") ?: 0
                if (isYedekVal == 1) {
                    yedekler.add(oyuncu)
                    if (stat?.get("oyunaGirdi") == 1) {
                        oyuncuyuOyunaGirdiIsaretle(oyuncu)
                    }
                } else {
                    sahadakiler.add(oyuncu)
                    oyuncuyuOyunaGirdiIsaretle(oyuncu)
                }
            }
        } else {
            // 1 Kaleci (varsa ilk kaleciyi sahaya al)
            val kaleciler = hazirlananOyuncular.filter { it.mevki.trim().equals("Kaleci", ignoreCase = true) }.toMutableList()
            val digerOyuncular = hazirlananOyuncular.filter { !it.mevki.trim().equals("Kaleci", ignoreCase = true) }.toMutableList()

            if (kaleciler.isNotEmpty()) {
                val ilkKaleci = kaleciler.removeAt(0)
                sahadakiler.add(ilkKaleci)
                oyuncuyuOyunaGirdiIsaretle(ilkKaleci)
            }

            // Kalan saha içi oyuncularını ilk 7 kişi sahada olacak şekilde ekle (sabit 2-2-2 yok, neyse o)
            val havuz = digerOyuncular.toMutableList()
            while (sahadakiler.size < 7 && havuz.isNotEmpty()) {
                val sOyuncu = havuz.removeAt(0)
                sahadakiler.add(sOyuncu)
                oyuncuyuOyunaGirdiIsaretle(sOyuncu)
            }

            // Kalan tüm oyuncular (ve varsa 2. veya diğer kaleciler) doğrudan kulübeye
            yedekler.addAll(havuz)
            yedekler.addAll(kaleciler)
        }

        // Fotoğrafı eksik olan kayıtlı oyuncular için Firestore'daki ana profil koleksiyonundan fotoğrafı sorgula
        for (oyuncu in (sahadakiler + yedekler)) {
            if (oyuncu.profilFotoUri.isBlank()) {
                val rawUsername = if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim
                KadroRepository.oyuncuProfiliGetir(rawUsername) { profil ->
                    if (profil != null && profil.profilFotoUri.isNotBlank()) {
                        val sIndex = sahadakiler.indexOfFirst { oyuncuEslesiyorMu(it, oyuncu) }
                        if (sIndex != -1) {
                            sahadakiler[sIndex] = sahadakiler[sIndex].copy(profilFotoUri = profil.profilFotoUri)
                            runOnUiThread { takimSekmesiGuncelle() }
                        } else {
                            val yIndex = yedekler.indexOfFirst { oyuncuEslesiyorMu(it, oyuncu) }
                            if (yIndex != -1) {
                                yedekler[yIndex] = yedekler[yIndex].copy(profilFotoUri = profil.profilFotoUri)
                                runOnUiThread { takimSekmesiGuncelle() }
                            }
                        }
                    }
                }
            }
        }
    }

    // ─── SEKME VE SAHA ÇİZİMİ ─────────────────────────────────────────────────

    private fun takimSekmesiGuncelle() {
        val aktifTakimAdi = if (isEvSecili) evTakim else depTakim
        val sahadakiler = if (isEvSecili) evSahadakiler else depSahadakiler
        val yedekler = if (isEvSecili) evYedekler else depYedekler

        val seciliMetinRenk = androidx.core.content.ContextCompat.getColor(this, R.color.textDark)
        val pasifMetinRenk = androidx.core.content.ContextCompat.getColor(this, R.color.textLight)
        if (isEvSecili) {
            binding.btnTabEv.setBackgroundResource(R.drawable.bg_lig_kart)
            binding.btnTabEv.setTextColor(seciliMetinRenk)
            binding.btnTabDep.setBackgroundColor(Color.TRANSPARENT)
            binding.btnTabDep.setTextColor(pasifMetinRenk)
        } else {
            binding.btnTabDep.setBackgroundResource(R.drawable.bg_lig_kart)
            binding.btnTabDep.setTextColor(seciliMetinRenk)
            binding.btnTabEv.setBackgroundColor(Color.TRANSPARENT)
            binding.btnTabEv.setTextColor(pasifMetinRenk)
        }

        binding.tvSeciliTakimBaslik.text = getString(com.example.sahamatik_lig.R.string.yedi_kisilik_kadro_baslik, aktifTakimAdi)

        binding.layoutKadroEklemeButonlari.visibility = if (duzenlenebilirMi()) View.VISIBLE else View.GONE

        sahayiCiz(sahadakiler, isEvSahibi = isEvSecili)
        kulubeyiCiz(yedekler, isEvSahibi = isEvSecili)
    }

    private fun sahayiCiz(oyuncular: List<Oyuncu>, isEvSahibi: Boolean) {
        binding.rowForvet.removeAllViews()
        binding.rowOrtaSaha.removeAllViews()
        binding.rowDefans.removeAllViews()
        binding.rowKaleci.removeAllViews()

        if (oyuncular.isEmpty()) {
            binding.tvSahaBosUyari.visibility = View.VISIBLE
            return
        }
        binding.tvSahaBosUyari.visibility = View.GONE

        val kaleciler = mutableListOf<Oyuncu>()
        val defanslar = mutableListOf<Oyuncu>()
        val ortasahalar = mutableListOf<Oyuncu>()
        val forvetler = mutableListOf<Oyuncu>()

        for (oyuncu in oyuncular) {
            when (mevkiKategorisiBul(oyuncu.mevki)) {
                "KAL" -> kaleciler.add(oyuncu)
                "DEF" -> defanslar.add(oyuncu)
                "FOR" -> forvetler.add(oyuncu)
                else -> ortasahalar.add(oyuncu)
            }
        }

        var formaSayac = 1
        for (o in forvetler) ekleSahaOyuncuView(binding.rowForvet, o, formaSayac++, isEvSahibi, isSahada = true)
        for (o in ortasahalar) ekleSahaOyuncuView(binding.rowOrtaSaha, o, formaSayac++, isEvSahibi, isSahada = true)
        for (o in defanslar) ekleSahaOyuncuView(binding.rowDefans, o, formaSayac++, isEvSahibi, isSahada = true)
        for (o in kaleciler) ekleSahaOyuncuView(binding.rowKaleci, o, 1, isEvSahibi, isSahada = true)

        binding.tvDizilisBilgi.text = "${kaleciler.size}-${defanslar.size}-${ortasahalar.size}-${forvetler.size}"
    }

    /**
     * Türkçe, Arapça, İngilizce ve kısa mevki adlarını ortak kategoriye (`KAL`, `DEF`, `ORT`, `FOR`) eşler.
     */
    private fun mevkiKategorisiBul(mevki: String): String {
        val m = mevki.trim().lowercase()
        return when {
            m == "kaleci" || m == "kal" || m == "goalkeeper" || m == "gk" || m.contains("حارس") -> "KAL"
            m == "defans" || m == "def" || m == "defender" || m.contains("مدافع") -> "DEF"
            m == "forvet" || m == "for" || m == "forward" || m.contains("مهاجم") -> "FOR"
            else -> "ORT"
        }
    }

    private fun fotoYukleVeyaEskiYontem(
        profilFotoUri: String,
        cardInner: androidx.cardview.widget.CardView,
        ivFoto: ImageView,
        tvNo: TextView,
        formaNo: String,
        formaRenk: String
    ) {
        val bitmap = ProfilFotoHelper.gorselYukle(this, profilFotoUri)
        if (bitmap != null) {
            cardInner.setCardBackgroundColor(Color.TRANSPARENT)
            ivFoto.setImageBitmap(bitmap)
            ivFoto.visibility = View.VISIBLE
            tvNo.visibility = View.GONE
        } else {
            // ESKİ YÖNTEM: Fotoğrafı olmayanlar için forma renginde yuvarlak içinde numara
            cardInner.setCardBackgroundColor(Color.parseColor(formaRenk))
            ivFoto.visibility = View.GONE
            tvNo.visibility = View.VISIBLE
            tvNo.text = formaNo
            tvNo.setTextColor(Color.WHITE)
            tvNo.background = null
        }
    }

    private fun ekleSahaOyuncuView(
        parentRow: LinearLayout,
        oyuncu: Oyuncu,
        varsayilanNo: Int,
        isEvSahibi: Boolean,
        isSahada: Boolean
    ) {
        val itemBinding = ItemSahaOyuncuBinding.inflate(layoutInflater, parentRow, false)

        val formaNo = if (oyuncu.formaNo > 0) oyuncu.formaNo.toString() else varsayilanNo.toString()
        val formaRenk = if (oyuncu.kirmizi > 0) {
            "#4A4A4A"
        } else if (isEvSahibi) {
            "#2E7D4F"
        } else {
            "#C0392B"
        }

        // Dış border rengi (Takım rengi)
        itemBinding.cardAvatarBorder.setCardBackgroundColor(Color.parseColor(formaRenk))

        // Yüz fotoğrafı veya forma numarası (eski yöntem)
        fotoYukleVeyaEskiYontem(
            profilFotoUri = oyuncu.profilFotoUri,
            cardInner = itemBinding.cardInnerAvatar,
            ivFoto = itemBinding.ivOyuncuFoto,
            tvNo = itemBinding.tvFormaNo,
            formaNo = formaNo,
            formaRenk = formaRenk
        )

        // Sahada sade ve kalabalık olmayan isim: Sadece numara ve ilk isim (Örn: "10. Yiğit")
        val ilkIsim = oyuncu.isim.trim().split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: oyuncu.isim
        itemBinding.tvOyuncuAdi.text = "$formaNo. $ilkIsim"
        itemBinding.tvOyuncuMevki.text = oyuncu.mevki.take(3).uppercase()

        // 1. Gol rozeti (Sağ Alt: Futbol topu ikonu + varsa gol sayısı)
        if (oyuncu.gol > 0) {
            itemBinding.layoutRozetGol.visibility = View.VISIBLE
            if (oyuncu.gol > 1) {
                itemBinding.tvRozetGol.visibility = View.VISIBLE
                itemBinding.tvRozetGol.text = "${oyuncu.gol}"
            } else {
                itemBinding.tvRozetGol.visibility = View.GONE
            }
        } else {
            itemBinding.layoutRozetGol.visibility = View.GONE
        }

        // 2. Asist rozeti (Sol Alt: Krampon ikonu + varsa asist sayısı)
        if (oyuncu.asist > 0) {
            itemBinding.layoutRozetAsist.visibility = View.VISIBLE
            if (oyuncu.asist > 1) {
                itemBinding.tvRozetAsist.visibility = View.VISIBLE
                itemBinding.tvRozetAsist.text = "${oyuncu.asist}"
            } else {
                itemBinding.tvRozetAsist.visibility = View.GONE
            }
        } else {
            itemBinding.layoutRozetAsist.visibility = View.GONE
        }

        // 3. Kart rozetleri (Sol Üst: Tek Sarı, 2. Sarıdan Kırmızı veya Doğrudan Kırmızı)
        if (oyuncu.kirmizi > 0 && oyuncu.sari > 0) {
            // 2. Sarıdan Kırmızı (Çift Kart Katmanlı)
            itemBinding.layoutRozetKart.visibility = View.VISIBLE
            itemBinding.viewKartSari.visibility = View.VISIBLE
            itemBinding.viewKartKirmizi.visibility = View.VISIBLE
        } else if (oyuncu.kirmizi > 0) {
            // Doğrudan Tek Kırmızı Kart
            itemBinding.layoutRozetKart.visibility = View.VISIBLE
            itemBinding.viewKartSari.visibility = View.GONE
            itemBinding.viewKartKirmizi.visibility = View.VISIBLE
        } else if (oyuncu.sari > 0) {
            // Tek Sarı Kart
            itemBinding.layoutRozetKart.visibility = View.VISIBLE
            itemBinding.viewKartSari.visibility = View.VISIBLE
            itemBinding.viewKartKirmizi.visibility = View.GONE
        } else {
            itemBinding.layoutRozetKart.visibility = View.GONE
        }

        // 4. Reyting rozeti (Sağ Üst: Maç kaydedilmişse gösterilir)
        ratingRozetiBagla(itemBinding.tvRozetRating, oyuncu, isEvSahibi, isSahada = true)

        itemBinding.root.setOnClickListener {
            showOyuncuBulutDialog(oyuncu, isEvSahibi, isSahada = isSahada)
        }

        parentRow.addView(itemBinding.root)
    }

    private fun ratingRozetiBagla(
        tvRating: TextView,
        oyuncu: Oyuncu,
        isEvSahibi: Boolean,
        isSahada: Boolean
    ) {
        if (!macDahaOnceKaydedildiMi) {
            tvRating.visibility = View.GONE
            return
        }

        val stat = oyuncuIstatistikBul(oyuncu)
        val kayitliRatingInt = stat?.get("rating") ?: 0
        val oyunaGirdiMi = oyuncuOyunaGirdiMi(oyuncu, isSahada)

        val puan: Double? = if (kayitliRatingInt > 0) {
            kayitliRatingInt / 10.0
        } else {
            val tSkor = if (isEvSahibi) evSkor else depSkor
            val kSkor = if (isEvSahibi) depSkor else evSkor
            com.example.sahamatik_lig.util.RatingEngine.puanHesapla(
                mevki = oyuncu.mevki,
                gol = oyuncu.gol,
                asist = oyuncu.asist,
                sari = oyuncu.sari,
                kirmizi = oyuncu.kirmizi,
                takimYedigiGol = kSkor,
                takimSkor = tSkor,
                karsiSkor = kSkor,
                oyunaGirdiMi = oyunaGirdiMi
            )
        }

        if (puan == null) {
            tvRating.visibility = View.GONE
            return
        }

        val key = oyuncuAnahtar(oyuncu)
        val u = oyuncu.username.removePrefix("@").lowercase().trim()
        val isMotm = macinAdamiKey.isNotEmpty() && (macinAdamiKey == key || (u.isNotEmpty() && macinAdamiKey == u))

        val puanText = com.example.sahamatik_lig.util.RatingEngine.formatPuan(puan)
        tvRating.text = if (isMotm) "MA $puanText" else puanText
        tvRating.visibility = View.VISIBLE

        val bg = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.bg_rozet_rating)?.mutate() as? android.graphics.drawable.GradientDrawable
        if (bg != null) {
            bg.setColor(com.example.sahamatik_lig.util.RatingEngine.getRenk(puan))
            tvRating.background = bg
        }
    }

    private fun kulubeyiCiz(yedekler: List<Oyuncu>, isEvSahibi: Boolean) {
        binding.containerYedekler.removeAllViews()
        binding.tvYedekSayisi.text = getString(com.example.sahamatik_lig.R.string.yedek_oyuncu_sayisi, yedekler.size)

        if (yedekler.isEmpty()) {
            binding.tvYedekYok.visibility = View.VISIBLE
            return
        }
        binding.tvYedekYok.visibility = View.GONE

        var sayac = 12
        for (oyuncu in yedekler) {
            val itemBinding = ItemYedekOyuncuBinding.inflate(layoutInflater, binding.containerYedekler, false)

            val no = if (oyuncu.formaNo > 0) oyuncu.formaNo.toString() else (sayac++).toString()
            val avatarRenk = if (oyuncu.kirmizi > 0) "#4A4A4A" else if (isEvSahibi) "#2E7D4F" else "#C0392B"
            itemBinding.cardYedekBorder.setCardBackgroundColor(Color.parseColor(avatarRenk))

            fotoYukleVeyaEskiYontem(
                profilFotoUri = oyuncu.profilFotoUri,
                cardInner = itemBinding.cardInnerYedek,
                ivFoto = itemBinding.ivYedekFoto,
                tvNo = itemBinding.tvYedekNo,
                formaNo = no,
                formaRenk = avatarRenk
            )

            val ilkIsim = oyuncu.isim.trim().split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: oyuncu.isim
            itemBinding.tvYedekIsim.text = "$no. $ilkIsim"
            itemBinding.tvYedekMevki.text = oyuncu.mevki.take(3).uppercase()

            // Yedek Gol Rozeti (Sağ Alt: G veya G2)
            if (oyuncu.gol > 0) {
                itemBinding.tvYedekRozetGol.visibility = View.VISIBLE
                itemBinding.tvYedekRozetGol.text = if (oyuncu.gol == 1) "G" else "G${oyuncu.gol}"
            } else {
                itemBinding.tvYedekRozetGol.visibility = View.GONE
            }

            // Yedek Asist Rozeti (Sol Alt)
            if (oyuncu.asist > 0) {
                itemBinding.tvYedekRozetAsist.visibility = View.VISIBLE
                itemBinding.tvYedekRozetAsist.text = if (oyuncu.asist == 1) "A" else "A ${oyuncu.asist}"
            } else {
                itemBinding.tvYedekRozetAsist.visibility = View.GONE
            }

            // Yedek Kart Rozetleri (Sol Üst)
            if (oyuncu.kirmizi > 0 && oyuncu.sari > 0) {
                itemBinding.layoutYedekRozetKart.visibility = View.VISIBLE
                itemBinding.viewYedekKartSari.visibility = View.VISIBLE
                itemBinding.viewYedekKartKirmizi.visibility = View.VISIBLE
            } else if (oyuncu.kirmizi > 0) {
                itemBinding.layoutYedekRozetKart.visibility = View.VISIBLE
                itemBinding.viewYedekKartSari.visibility = View.GONE
                itemBinding.viewYedekKartKirmizi.visibility = View.VISIBLE
            } else if (oyuncu.sari > 0) {
                itemBinding.layoutYedekRozetKart.visibility = View.VISIBLE
                itemBinding.viewYedekKartSari.visibility = View.VISIBLE
                itemBinding.viewYedekKartKirmizi.visibility = View.GONE
            } else {
                itemBinding.layoutYedekRozetKart.visibility = View.GONE
            }

            // Yedek Reyting Rozeti (Sağ Üst: Oyuna girip çıkmışsa gösterilir)
            ratingRozetiBagla(itemBinding.tvYedekRozetRating, oyuncu, isEvSahibi, isSahada = false)

            itemBinding.root.setOnClickListener {
                showOyuncuBulutDialog(oyuncu, isEvSahibi, isSahada = false)
            }

            binding.containerYedekler.addView(itemBinding.root)
        }
    }

    // ─── BULUT MİNİ KART: OYUNCU İŞLEM & DETAY PENCERESİ ────────────────────────

    private fun showOyuncuBulutDialog(oyuncu: Oyuncu, isEvSahibi: Boolean, isSahada: Boolean) {
        val dialogBinding = DialogOyuncuBulutBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        // Mevki rozeti
        val mevkiIcon = when (oyuncu.mevki.trim()) {
            "Kaleci" -> "Kaleci"
            "Defans" -> "Defans"
            "Orta Saha" -> "Orta Saha"
            "Forvet" -> "Forvet"
            else -> oyuncu.mevki
        }
        dialogBinding.tvBulutMevki.text = mevkiIcon

        // Avatar baş harfi / Yüz fotoğrafı
        val ilkHarf = oyuncu.isim.trim().take(1).uppercase()
        dialogBinding.tvBulutHarf.text = if (ilkHarf.isNotEmpty()) ilkHarf else "O"

        val bulutBitmap = ProfilFotoHelper.gorselYukle(this, oyuncu.profilFotoUri)
        if (bulutBitmap != null) {
            dialogBinding.ivBulutFoto.setImageBitmap(bulutBitmap)
            dialogBinding.ivBulutFoto.visibility = View.VISIBLE
            dialogBinding.tvBulutHarf.visibility = View.GONE
        } else {
            dialogBinding.ivBulutFoto.visibility = View.GONE
            dialogBinding.tvBulutHarf.visibility = View.VISIBLE
        }

        // İsim ve Username
        dialogBinding.tvBulutIsim.text = oyuncu.isim
        val rawUsername = if (oyuncu.username.isNotEmpty()) oyuncu.username else "@${oyuncu.isim.lowercase().replace(" ", "")}"
        val formattedUsername = if (rawUsername.startsWith("@")) rawUsername else "@$rawUsername"
        dialogBinding.tvBulutUsername.text = formattedUsername

        val takimAdi = if (isEvSahibi) evTakim else depTakim
        val durumStr = if (isSahada) "Sahada" else "Yedek Kulübesinde"
        dialogBinding.tvBulutTakim.text = "$takimAdi • $durumStr"

        // Maç içi istatistikler
        dialogBinding.tvBulutMacGol.text = oyuncu.gol.toString()
        dialogBinding.tvBulutMacAsist.text = oyuncu.asist.toString()
        dialogBinding.tvBulutMacSari.text = oyuncu.sari.toString()
        dialogBinding.tvBulutMacKirmizi.text = oyuncu.kirmizi.toString()

        // Kariyer istatistiklerini getir
        dialogBinding.tvBulutKariyerOzet.text = " Kariyer yükleniyor..."
        KadroRepository.oyuncuProfiliGetir(formattedUsername) { profil ->
            runOnUiThread {
                if (profil != null) {
                    dialogBinding.tvBulutKariyerOzet.text = "Kariyer: ${profil.toplamMac} Maç • ${profil.toplamGol} Gol • ${profil.toplamAsist} Asist • ${profil.toplamSari} Sarı • ${profil.toplamKirmizi} Kırmızı"
                } else {
                    dialogBinding.tvBulutKariyerOzet.text = "Kariyer: 0 Maç • 0 Gol • 0 Asist"
                }
            }
        }

        // Yönetici / Kurucu Yetki Kontrolü (İzleyiciler ve bitmiş maçlarda düzenleme butonları gizlenir)
        dialogBinding.layoutBulutYoneticiButonlari.visibility = if (duzenlenebilirMi()) View.VISIBLE else View.GONE

        // İhraç edilmişse uyarı verip butonları pasifleştir
        if (oyuncu.kirmizi > 0) {
            dialogBinding.btnBulutGolEkle.visibility = View.GONE
            dialogBinding.btnBulutSariKart.isEnabled = false
            dialogBinding.btnBulutKirmiziKart.isEnabled = false
            dialogBinding.btnBulutDegistir.isEnabled = false
            dialogBinding.btnBulutDegistir.alpha = 0.5f
            dialogBinding.btnBulutSariKart.alpha = 0.5f
            dialogBinding.btnBulutKirmiziKart.alpha = 0.5f
        } else {
            if (isSahada) {
                dialogBinding.btnBulutGolEkle.visibility = View.VISIBLE
                dialogBinding.btnBulutDegistir.text = " Değiştir"
            } else {
                dialogBinding.btnBulutGolEkle.visibility = View.GONE
                dialogBinding.btnBulutDegistir.text = " Oyuna Gir"
            }

            val yeterliOyuncuVar = sahadaYeterliOyuncuVarMi()
            if (!yeterliOyuncuVar) {
                dialogBinding.btnBulutGolEkle.alpha = 0.5f
                dialogBinding.btnBulutSariKart.alpha = 0.5f
                dialogBinding.btnBulutKirmiziKart.alpha = 0.5f
            }

            // Buton Aksiyonları (Sahada en az 7'şer oyuncu kuralı)
            dialogBinding.btnBulutGolEkle.setOnClickListener {
                if (!sahadaYeterliOyuncuVarMi()) {
                    Toast.makeText(
                        this,
                        "Sahada her iki takımın da en az 7 oyuncusu olmadan hiçbir eylem yapılamaz!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                val anlikSkor = if (isEvSahibi) evSkor else depSkor
                if (anlikSkor >= MAX_SKOR_LIMIT) {
                    Toast.makeText(this, "Maksimum skor sınırına ($MAX_SKOR_LIMIT) ulaşıldı!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    return@setOnClickListener
                }
                dialog.dismiss()
                golEkle(oyuncu, isEvSahibi)
            }

            dialogBinding.btnBulutSariKart.setOnClickListener {
                if (!sahadaYeterliOyuncuVarMi()) {
                    Toast.makeText(
                        this,
                        "Sahada her iki takımın da en az 7 oyuncusu olmadan kart verilemez!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                dialog.dismiss()
                sariKartEkle(oyuncu, isEvSahibi)
            }

            dialogBinding.btnBulutKirmiziKart.setOnClickListener {
                if (!sahadaYeterliOyuncuVarMi()) {
                    Toast.makeText(
                        this,
                        "Sahada her iki takımın da en az 7 oyuncusu olmadan kart verilemez!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                dialog.dismiss()
                kirmiziKartEkle(oyuncu, isEvSahibi)
            }

            dialogBinding.btnBulutDegistir.setOnClickListener {
                dialog.dismiss()
                showOyuncuDegisiklikDialog(oyuncu, isEvSahibi, isSahada)
            }
        }

        // Tam Profili Gör (OyuncuDetailActivity açılır)
        dialogBinding.btnBulutTamProfil.setOnClickListener {
            dialog.dismiss()
            val intent = Intent(this, OyuncuDetailActivity::class.java).apply {
                val aktarilacakOyuncu = oyuncu.copy(
                    username = formattedUsername,
                    takimAdi = takimAdi,
                    ligAdi = ligAdi
                )
                putExtra("OYUNCU", aktarilacakOyuncu)
            }
            startActivity(intent)
        }

        // X işareti açılırken dönsün
        dialogBinding.btnBulutKapat.rotation = 0f
        dialogBinding.btnBulutKapat.animate()
            .rotation(360f)
            .setDuration(450)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()

        dialogBinding.btnBulutKapat.setOnClickListener {
            dialogBinding.btnBulutKapat.animate()
                .rotationBy(180f)
                .setDuration(180)
                .withEndAction { dialog.dismiss() }
                .start()
        }

        // ─── 7 OYUNCU KONTROLÜ ────────────────────────────────────────────────────
        // Sahada 7 oyuncu yokken (kadro henüz kurulmamışken) gol/kart işlemi yapılamaz
        val sahadakilerBu = if (isEvSahibi) evSahadakiler else depSahadakiler
        val toplamSahada = sahadakilerBu.size
        if (toplamSahada < 7) {
            dialogBinding.btnBulutGolEkle.visibility = View.GONE
            dialogBinding.btnBulutSariKart.isEnabled = false
            dialogBinding.btnBulutSariKart.alpha = 0.4f
            dialogBinding.btnBulutKirmiziKart.isEnabled = false
            dialogBinding.btnBulutKirmiziKart.alpha = 0.4f
            dialogBinding.tvBulutKariyerOzet.text =
                "Gol/kart eklemek için önce 7 oyuncuyu sahaya alın! (Şu an: $toplamSahada/7)"
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    // ─── ARA KAYIT: Her gol/kart/asist/değişiklikten sonra maç durumu Firestore'a yazılır ───
    // Böylece APK güncellenip uygulama kapansa bile maç sıfırlanmaz!
    private fun araKaydetMacDurumu() {
        if (macId == -1 || ligAdi.isEmpty() || macBitirildiMi) return

        val evOyuncuGol = (evSahadakiler + evYedekler).sumOf { it.gol }
        val depOyuncuGol = (depSahadakiler + depYedekler).sumOf { it.gol }
        if (evOyuncuGol > evSkor) evSkor = evOyuncuGol
        if (depOyuncuGol > depSkor) depSkor = depOyuncuGol
        kaleciYedigiGolleriSenkronizeEt()
        skorGuncelle()

        val tumOyuncular = evSahadakiler + evYedekler + depSahadakiler + depYedekler

        val guncelOyuncuStats = mutableMapOf<String, Map<String, Int>>()
        for (oyuncu in tumOyuncular) {
            val key = oyuncuAnahtar(oyuncu)
            val isYedek = if (evYedekler.any { oyuncuEslesiyorMu(it, oyuncu) } ||
                depYedekler.any { oyuncuEslesiyorMu(it, oyuncu) }) 1 else 0
            val sahadaMi = isYedek == 0
            val oyunaGirdi = if (oyuncuOyunaGirdiMi(oyuncu, sahadaMi)) 1 else 0
            val mevcutRating = oyuncuIstatistikBul(oyuncu)?.get("rating") ?: 0
            val statsMap = mapOf(
                "gol"        to oyuncu.gol,
                "asist"      to oyuncu.asist,
                "sari"       to oyuncu.sari,
                "kirmizi"    to oyuncu.kirmizi,
                "yedigiGol"  to oyuncu.yedigiGol,
                "isYedek"    to isYedek,
                "oyunaGirdi" to oyunaGirdi,
                "rating"     to mevcutRating
            )
            guncelOyuncuStats[key] = statsMap
            val u = oyuncu.username.removePrefix("@").lowercase().trim()
            if (u.isNotEmpty() && u != key) {
                guncelOyuncuStats[u] = statsMap
            }
        }

        // Maç durumunu kaydet (ara kayıt henüz kariyere işlenmediyse kariyereIslendiMi = false kalır)
        KadroRepository.macKaydet(
            ligAdi  = ligAdi,
            macId   = macId,
            takim1  = evTakim,
            takim2  = depTakim,
            hafta   = hafta,
            skor1   = evSkor,
            skor2   = depSkor,
            olaylar = emptyList(),
            oyuncuIstatistikleri = guncelOyuncuStats,
            macinAdamiUsername = macinAdamiKey,
            macBitirildiMi = macBitirildiMi,
            kariyereIslendiMi = macDahaOnceKaydedildiMi
        )
    }

    // ─── DOĞRUDAN OLAY UYGULAMALARI (DAKİKASIZ, ANINDA) ────────────────────────
    
    private fun sahadaYeterliOyuncuVarMi(): Boolean {
        return evSahadakiler.size >= 7 && depSahadakiler.size >= 7
    }

    private fun golEkle(oyuncu: Oyuncu, isEvSahibi: Boolean) {
        if (!sahadaYeterliOyuncuVarMi()) {
            Toast.makeText(
                this,
                "Sahada her iki takımın da en az 7 oyuncusu olmadan eylem yapılamaz!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val takimAdi = if (isEvSahibi) evTakim else depTakim

        if (isEvSahibi) evSkor++ else depSkor++
        skorGuncelle()

        oyuncu.gol++
        KadroRepository.oyuncuGuncelle(
            ligAdi = oyuncu.ligAdi,
            takimAdi = takimAdi,
            oyuncuId = oyuncu.id,
            guncellenenVeri = mapOf("gol" to oyuncu.gol)
        )

        takimSekmesiGuncelle()

        // Karşı takımın kalesindeki aktif kalecinin yediği gol sayısını artır
        val karsiSahadakiler = if (isEvSahibi) depSahadakiler else evSahadakiler
        val karsiTakimAdi = if (isEvSahibi) depTakim else evTakim
        val karsiKaleci = karsiSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) && it.kirmizi == 0 }
        if (karsiKaleci != null) {
            karsiKaleci.yedigiGol++
            val hedefLig = if (karsiKaleci.ligAdi.isNotBlank()) karsiKaleci.ligAdi else ligAdi
            KadroRepository.oyuncuGuncelle(
                ligAdi = hedefLig,
                takimAdi = karsiTakimAdi,
                oyuncuId = karsiKaleci.id,
                guncellenenVeri = mapOf("yedigiGol" to karsiKaleci.yedigiGol)
            )
        }

        araKaydetMacDurumu()

        // Gol atıldığında dönen top kutlaması göster, ardından asist sor
        showGolKutlamaAnimasyonu(golAtanOyuncu = oyuncu, isEvSahibi = isEvSahibi)
    }

    private fun showGolKutlamaAnimasyonu(golAtanOyuncu: Oyuncu, isEvSahibi: Boolean) {
        val dialogBinding = com.example.sahamatik_lig.databinding.DialogGolKutlamaBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()

        dialogBinding.tvGolAtanIsim.text = golAtanOyuncu.isim
        dialogBinding.tvKutlamaSkor.text = "$evTakim $evSkor - $depSkor $depTakim"

        // ⚽ Gol topu 720 derece dönsün
        val rotateAnim = android.view.animation.RotateAnimation(
            0f, 720f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 1100
            interpolator = android.view.animation.DecelerateInterpolator()
        }
        dialogBinding.ivKutlamaTop.startAnimation(rotateAnim)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (!isFinishing && !isDestroyed) {
                dialog.dismiss()
                showAsistSecimDialog(golAtanOyuncu = golAtanOyuncu, isEvSahibi = isEvSahibi)
            }
        }, 1200)
    }

    private fun showAsistSecimDialog(golAtanOyuncu: Oyuncu, isEvSahibi: Boolean) {
        val takimAdi = if (isEvSahibi) evTakim else depTakim
        val sahadakiler = if (isEvSahibi) evSahadakiler else depSahadakiler

        // Sadece o an SAHADA olan, kırmızı kart görmemiş ve gol atan hariç takım arkadaşları asist yapabilir!
        val takimArkadaslari = sahadakiler.filter {
            !oyuncuEslesiyorMu(it, golAtanOyuncu) && it.kirmizi == 0
        }

        val secenekler = mutableListOf(getString(com.example.sahamatik_lig.R.string.asist_yok_bireysel))
        for (arkadas in takimArkadaslari) {
            secenekler.add("${arkadas.isim} (${arkadas.mevki})")
        }

        com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
            activity = this,
            baslik = getString(com.example.sahamatik_lig.R.string.asisti_kim_yapti),
            secenekler = secenekler
        ) { index ->
            if (index == 0) {
                Toast.makeText(this, "GOL: ${golAtanOyuncu.isim}", Toast.LENGTH_SHORT).show()
            } else {
                val asistYapan = takimArkadaslari[index - 1]
                asistYapan.asist++
                KadroRepository.oyuncuGuncelle(
                    ligAdi = asistYapan.ligAdi,
                    takimAdi = takimAdi,
                    oyuncuId = asistYapan.id,
                    guncellenenVeri = mapOf("asist" to asistYapan.asist)
                )

                Toast.makeText(
                    this,
                    "GOL: ${golAtanOyuncu.isim}\nASİST: ${asistYapan.isim}",
                    Toast.LENGTH_LONG
                ).show()
                takimSekmesiGuncelle()
                araKaydetMacDurumu()
            }
        }
    }

    private fun sariKartEkle(oyuncu: Oyuncu, isEvSahibi: Boolean) {
        if (!sahadaYeterliOyuncuVarMi()) {
            Toast.makeText(
                this,
                "Sahada her iki takımın da en az 7 oyuncusu olmadan kart verilemez!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val takimAdi = if (isEvSahibi) evTakim else depTakim

        // Zaten 2 sarı veya 1 kırmızı kartı varsa tekrar verilemez!
        if (oyuncu.kirmizi >= 1 || oyuncu.sari >= 2) {
            Toast.makeText(this, "${oyuncu.isim} zaten ihraç edilmiş durumda!", Toast.LENGTH_SHORT).show()
            return
        }

        if (oyuncu.sari == 1) {
            // İkinci sarı kart -> Tam olarak 2 Sarı ve Otomatik 1 Kırmızı Kart!
            oyuncu.sari = 2
            oyuncu.kirmizi = 1

            KadroRepository.oyuncuGuncelle(
                ligAdi = oyuncu.ligAdi,
                takimAdi = takimAdi,
                oyuncuId = oyuncu.id,
                guncellenenVeri = mapOf("sari" to oyuncu.sari, "kirmizi" to oyuncu.kirmizi)
            )

            Toast.makeText(this, " İkinci sarı kart! ${oyuncu.isim} ihraç edildi!", Toast.LENGTH_LONG).show()
        } else {
            oyuncu.sari = 1
            KadroRepository.oyuncuGuncelle(
                ligAdi = oyuncu.ligAdi,
                takimAdi = takimAdi,
                oyuncuId = oyuncu.id,
                guncellenenVeri = mapOf("sari" to oyuncu.sari)
            )

            Toast.makeText(this, "Sarı kart: ${oyuncu.isim}", Toast.LENGTH_SHORT).show()
        }

        takimSekmesiGuncelle()
        araKaydetMacDurumu()
    }

    private fun kirmiziKartEkle(oyuncu: Oyuncu, isEvSahibi: Boolean) {
        if (!sahadaYeterliOyuncuVarMi()) {
            Toast.makeText(
                this,
                "Sahada her iki takımın da en az 7 oyuncusu olmadan kart verilemez!\n($evTakim: ${evSahadakiler.size}, $depTakim: ${depSahadakiler.size})",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val takimAdi = if (isEvSahibi) evTakim else depTakim

        if (oyuncu.kirmizi >= 1) {
            Toast.makeText(this, "${oyuncu.isim} zaten kırmızı kart görmüş!", Toast.LENGTH_SHORT).show()
            return
        }

        oyuncu.kirmizi = 1
        KadroRepository.oyuncuGuncelle(
            ligAdi = oyuncu.ligAdi,
            takimAdi = takimAdi,
            oyuncuId = oyuncu.id,
            guncellenenVeri = mapOf("kirmizi" to oyuncu.kirmizi)
        )

        Toast.makeText(this, " Doğrudan kırmızı kart! ${oyuncu.isim} ihraç edildi.", Toast.LENGTH_LONG).show()
        takimSekmesiGuncelle()
        araKaydetMacDurumu()
    }

    // ─── OYUNCU DEĞİŞİKLİĞİ (DAKİKA SORMAZ, SEÇİLDİĞİ AN YER DEĞİŞİR) ──────────

    private fun showOyuncuDegisiklikDialog(secilenOyuncu: Oyuncu, isEvSahibi: Boolean, isSahada: Boolean) {
        if (secilenOyuncu.kirmizi > 0) {
            Toast.makeText(this, "İhraç edilmiş oyuncu oyuna giremez veya değiştirilemez!", Toast.LENGTH_SHORT).show()
            return
        }

        val sahadakiler = if (isEvSahibi) evSahadakiler else depSahadakiler
        val yedekler = if (isEvSahibi) evYedekler else depYedekler

        // Kırmızı kart görmemiş uygun oyuncular
        val uygunYedekler = yedekler.filter { it.kirmizi == 0 }
        val uygunSahadakiler = sahadakiler.filter { it.kirmizi == 0 }

        val isKaleci = secilenOyuncu.mevki.trim().equals("Kaleci", ignoreCase = true)

        if (isSahada) {
            // SAHADAKİ OYUNCU ÇIKMAK İSTİYOR
            if (uygunYedekler.isEmpty()) {
                Toast.makeText(this, "Kulübede oyuna girebilecek uygun yedek bulunmuyor!", Toast.LENGTH_SHORT).show()
                return
            }

            if (isKaleci) {
                // Kaleci yerine öncelikle yedek kaleciler aranır
                val yedekKaleciler = uygunYedekler.filter { it.mevki.trim().equals("Kaleci", ignoreCase = true) }

                if (yedekKaleciler.isNotEmpty()) {
                    val kaleciIsimleri = yedekKaleciler.map { "${it.isim} (Kaleci)" }

                    com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
                        activity = this,
                        baslik = "Kaleci Değişikliği",
                        secenekler = kaleciIsimleri
                    ) { index ->
                        degisikligiGerceklestir(cikan = secilenOyuncu, giren = yedekKaleciler[index], isEvSahibi = isEvSahibi)
                    }
                    return
                } else {
                    com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
                        baglam = this,
                        baslik = "Yedek Kaleci Yok",
                        aciklama = "Kulübede başka Kaleci bulunmuyor. Sahadaki başka bir mevki oyuncusu kaleye geçsin mi?",
                        onayMetni = "Evet, Yedek Seç",
                        onOnaylandi = {
                            val yedekIsimleri = uygunYedekler.map { "${it.isim} (${it.mevki})" }
                            com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
                                activity = this,
                                baslik = "Kaleye Geçecek Oyuncuyu Seçin",
                                secenekler = yedekIsimleri
                            ) { index ->
                                degisikligiGerceklestir(cikan = secilenOyuncu, giren = uygunYedekler[index], isEvSahibi = isEvSahibi)
                            }
                        }
                    )
                    return
                }
            }

            // Normal saha oyuncusu değişikliği:
            // Sahada zaten aktif bir kaleci varsa, kulübedeki kaleciler listeye DAHİL EDİLEMEZ!
            val sahadaAktifKaleciVar = uygunSahadakiler.any { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
            val filtrelenmisYedekler = if (sahadaAktifKaleciVar) {
                uygunYedekler.filter { !it.mevki.trim().equals("Kaleci", ignoreCase = true) }
            } else {
                uygunYedekler
            }

            if (filtrelenmisYedekler.isEmpty()) {
                Toast.makeText(this, "Kulübede bu oyuncunun yerine girebilecek uygun saha oyuncusu bulunmuyor!", Toast.LENGTH_SHORT).show()
                return
            }

            val yedekIsimleri = filtrelenmisYedekler.map { "${it.isim} (${it.mevki})" }
            com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
                activity = this,
                baslik = "Oyuna Girecek Yedeği Seçin",
                secenekler = yedekIsimleri
            ) { index ->
                degisikligiGerceklestir(cikan = secilenOyuncu, giren = filtrelenmisYedekler[index], isEvSahibi = isEvSahibi)
            }

        } else {
            // KULÜBEDEKİ OYUNCU OYUNA GİRMEK İSTİYOR
            if (uygunSahadakiler.isEmpty()) {
                Toast.makeText(this, "Sahada oyundan çıkabilecek uygun oyuncu bulunmuyor!", Toast.LENGTH_SHORT).show()
                return
            }

            if (isKaleci) {
                val sahadakiKaleci = uygunSahadakiler.find { it.mevki.trim().equals("Kaleci", ignoreCase = true) }
                if (sahadakiKaleci != null) {
                    com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
                        baglam = this,
                        baslik = "Kaleci Değişikliği",
                        aciklama = "Yedek Kaleci ${secilenOyuncu.isim}, sahadaki Kaleci ${sahadakiKaleci.isim} yerine oyuna girecek. Onaylıyor musunuz?",
                        onayMetni = "Onayla",
                        onOnaylandi = {
                            degisikligiGerceklestir(cikan = sahadakiKaleci, giren = secilenOyuncu, isEvSahibi = isEvSahibi)
                        }
                    )
                    return
                }
            }

            // Kulübeden normal oyuncu giriyorsa, sahadaki kaleciyi değil diğer saha oyuncularını çıkış listesinde göster
            val degistirilebilirSahadakiler = if (uygunSahadakiler.any { !it.mevki.trim().equals("Kaleci", ignoreCase = true) }) {
                uygunSahadakiler.filter { !it.mevki.trim().equals("Kaleci", ignoreCase = true) }
            } else {
                uygunSahadakiler
            }

            val sahaIsimleri = degistirilebilirSahadakiler.map { "${it.isim} (${it.mevki})" }
            com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
                activity = this,
                baslik = "Oyundan Çıkacak Oyuncuyu Seçin",
                secenekler = sahaIsimleri
            ) { index ->
                degisikligiGerceklestir(cikan = degistirilebilirSahadakiler[index], giren = secilenOyuncu, isEvSahibi = isEvSahibi)
            }
        }
    }

    private fun degisikligiGerceklestir(cikan: Oyuncu, giren: Oyuncu, isEvSahibi: Boolean) {
        val sahadakiler = if (isEvSahibi) evSahadakiler else depSahadakiler
        val yedekler = if (isEvSahibi) evYedekler else depYedekler

        // Çift kilit güvenlik kontrolü: Sahada 2 aktif kaleci oluşması engellenir
        val girenKaleciMi = giren.mevki.trim().equals("Kaleci", ignoreCase = true)
        val cikanKaleciMi = cikan.mevki.trim().equals("Kaleci", ignoreCase = true)
        if (girenKaleciMi && !cikanKaleciMi) {
            val baskaAktifKaleciVarMi = sahadakiler.any { it != cikan && it.kirmizi == 0 && it.mevki.trim().equals("Kaleci", ignoreCase = true) }
            if (baskaAktifKaleciVarMi) {
                Toast.makeText(this, "Sahada zaten aktif bir kaleci var! İki kaleci aynı anda sahada olamaz.", Toast.LENGTH_LONG).show()
                return
            }
        }

        sahadakiler.remove(cikan)
        yedekler.remove(giren)

        sahadakiler.add(giren)
        yedekler.add(cikan)
        oyuncuyuOyunaGirdiIsaretle(cikan)
        oyuncuyuOyunaGirdiIsaretle(giren)

        Toast.makeText(this, " ${cikan.isim} çıktı, ${giren.isim} girdi!", Toast.LENGTH_SHORT).show()
        takimSekmesiGuncelle()
        araKaydetMacDurumu()
    }

    // ─── KAYDETME VE ÇIKIŞ ─────────────────────────────────────────────────────

    /**
     * Maçın düzenlenebilir olup olmadığını döndürür:
     * Yalnızca lig/maç kurucusu düzenleyebilir ve maç "Maçı Bitir" ile kilitlenmemiş olmalıdır.
     */
    private fun duzenlenebilirMi(): Boolean {
        return com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(this, aktifLig) && !macBitirildiMi
    }

    private fun showCikisKayitDialog() {
        if (!duzenlenebilirMi()) {
            // Yönetici olmayan kullanıcılar veya bitmiş maçlar için kayıt penceresi açılmaz
            finish()
            return
        }

        com.example.sahamatik_lig.util.SecimBulutuYardimcisi.tekliSecimGoster(
            activity = this,
            baslik = getString(com.example.sahamatik_lig.R.string.mac_kaydi_baslik),
            secenekler = listOf(
                getString(com.example.sahamatik_lig.R.string.mac_kaydet_ve_cik),
                getString(com.example.sahamatik_lig.R.string.maci_bitir_secenek),
                getString(com.example.sahamatik_lig.R.string.mac_kaydetmeden_cik)
            )
        ) { secimIndeksi ->
            when (secimIndeksi) {
                0 -> maciBitirVeKaydet(maciBitir = false)
                1 -> com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
                    baglam = this,
                    baslik = getString(com.example.sahamatik_lig.R.string.maci_bitir_emin_misiniz_baslik),
                    aciklama = getString(com.example.sahamatik_lig.R.string.maci_bitir_emin_misiniz_aciklama),
                    onayMetni = getString(com.example.sahamatik_lig.R.string.maci_bitir_onay_buton),
                    onOnaylandi = { maciBitirVeKaydet(maciBitir = true) }
                )
                else -> com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
                    baglam = this,
                    baslik = getString(com.example.sahamatik_lig.R.string.mac_kaydetmeden_cik),
                    aciklama = getString(com.example.sahamatik_lig.R.string.mac_kaydetmeden_cik_aciklama),
                    onayMetni = getString(com.example.sahamatik_lig.R.string.mac_kaydetmeden_cik),
                    tehlikeliIslemMi = true,
                    onOnaylandi = { finish() }
                )
            }
        }
    }

    private fun maciBitirVeKaydet(maciBitir: Boolean = false) {
        if (macId != -1 && ligAdi.isNotEmpty()) {
            val evOyuncuGol = (evSahadakiler + evYedekler).sumOf { it.gol }
            val depOyuncuGol = (depSahadakiler + depYedekler).sumOf { it.gol }
            if (evOyuncuGol > evSkor) evSkor = evOyuncuGol
            if (depOyuncuGol > depSkor) depSkor = depOyuncuGol
            kaleciYedigiGolleriSenkronizeEt()

            val tumOyuncular = evSahadakiler + evYedekler + depSahadakiler + depYedekler

            val guncelOyuncuStats = mutableMapOf<String, Map<String, Int>>()
            val hesaplananPuanlar = mutableMapOf<String, Double>()
            val oyuncuDetaylari = mutableMapOf<String, com.example.sahamatik_lig.util.RatingEngine.OyuncuDetay>()
            val macBilgisi = "$evTakim $evSkor - $depSkor $depTakim"
            val yeniMacMi = !macDahaOnceKaydedildiMi

            for (oyuncu in tumOyuncular) {
                val key = oyuncuAnahtar(oyuncu)
                val isEv = evSahadakiler.any { oyuncuEslesiyorMu(it, oyuncu) } || evYedekler.any { oyuncuEslesiyorMu(it, oyuncu) }
                val isYedek = if (evYedekler.any { oyuncuEslesiyorMu(it, oyuncu) } || depYedekler.any { oyuncuEslesiyorMu(it, oyuncu) }) 1 else 0
                val sahadaMi = isYedek == 0
                val oyunaGirdiMi = oyuncuOyunaGirdiMi(oyuncu, sahadaMi)

                val takimSkor = if (isEv) evSkor else depSkor
                val karsiSkor = if (isEv) depSkor else evSkor

                val puan = com.example.sahamatik_lig.util.RatingEngine.puanHesapla(
                    mevki = oyuncu.mevki,
                    gol = oyuncu.gol,
                    asist = oyuncu.asist,
                    sari = oyuncu.sari,
                    kirmizi = oyuncu.kirmizi,
                    takimYedigiGol = karsiSkor,
                    takimSkor = takimSkor,
                    karsiSkor = karsiSkor,
                    oyunaGirdiMi = oyunaGirdiMi
                )
                val ratingInt = if (puan != null) (puan * 10.0).toInt() else 0

                if (puan != null) {
                    hesaplananPuanlar[key] = puan
                    oyuncuDetaylari[key] = com.example.sahamatik_lig.util.RatingEngine.OyuncuDetay(
                        key = key,
                        isim = oyuncu.isim,
                        mevki = oyuncu.mevki,
                        gol = oyuncu.gol,
                        asist = oyuncu.asist,
                        sari = oyuncu.sari,
                        kirmizi = oyuncu.kirmizi,
                        takimKazandiMi = takimSkor > karsiSkor
                    )
                }

                val statsMap = mapOf(
                    "gol" to oyuncu.gol,
                    "asist" to oyuncu.asist,
                    "sari" to oyuncu.sari,
                    "kirmizi" to oyuncu.kirmizi,
                    "yedigiGol" to oyuncu.yedigiGol,
                    "isYedek" to isYedek,
                    "oyunaGirdi" to if (oyunaGirdiMi) 1 else 0,
                    "rating" to ratingInt
                )
                guncelOyuncuStats[key] = statsMap
                val u = oyuncu.username.removePrefix("@").lowercase().trim()
                if (u.isNotEmpty() && u != key) {
                    guncelOyuncuStats[u] = statsMap
                }

                // Kariyer özeti ve maç geçmişi YALNIZCA "Maçı Bitir" seçildiğinde işlenir
                if (maciBitir && !macBitirildiMi) {
                    val onceki = if (macDahaOnceKaydedildiMi) oyuncuIstatistikBul(oyuncu) else null

                    // Tek Doğruluk Kaynağı (Single Source of Truth): Kariyer İstatistik Hesaplayıcı
                    com.example.sahamatik_lig.util.KariyerIstatistikHesaplayici.farklariKariyereIsle(
                        oyuncu = oyuncu,
                        oncekiStats = onceki,
                        yeniMacMi = yeniMacMi,
                        macBilgisi = macBilgisi,
                        organizasyonAdi = ligAdi,
                        formatTipi = formatTipi
                    )
                }
            }

            val secilenMotmKey = com.example.sahamatik_lig.util.RatingEngine.macinAdaminiSec(hesaplananPuanlar, oyuncuDetaylari) ?: ""
            macinAdamiKey = secilenMotmKey

            val kesinBitirildi = maciBitir || macBitirildiMi
            KadroRepository.macKaydet(
                ligAdi  = ligAdi,
                macId   = macId,
                takim1  = evTakim,
                takim2  = depTakim,
                hafta   = hafta,
                skor1   = evSkor,
                skor2   = depSkor,
                olaylar = emptyList(),
                oyuncuIstatistikleri = guncelOyuncuStats,
                macinAdamiUsername = secilenMotmKey,
                macBitirildiMi = kesinBitirildi,
                kariyereIslendiMi = kesinBitirildi
            )

            oncekiOyuncuStats.clear()
            oncekiOyuncuStats.putAll(guncelOyuncuStats)
            macDahaOnceKaydedildiMi = kesinBitirildi
            macBitirildiMi = kesinBitirildi
        }

        val donenIntent = Intent().apply {
            putExtra("MAC_ID",   macId)
            putExtra("EV_SKOR",  evSkor)
            putExtra("DEP_SKOR", depSkor)
        }
        setResult(Activity.RESULT_OK, donenIntent)
        finish()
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
}
