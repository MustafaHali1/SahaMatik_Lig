package com.example.sahamatik_lig.view

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.adapter.LigAdapter
import com.example.sahamatik_lig.databinding.ActivityMainBinding
import com.example.sahamatik_lig.databinding.BottomSheetLigSecimBinding
import com.example.sahamatik_lig.databinding.DialogAddLeagueBinding
import com.example.sahamatik_lig.databinding.DialogGrupTurnuvaEkleBinding
import com.example.sahamatik_lig.databinding.DialogHizliMacOlusturBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Lig
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.model.Oyuncu
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.util.ProfilFotoHelper
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.firestore.ListenerRegistration

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var ligList: ArrayList<Lig>
    private lateinit var adapter: LigAdapter
    private var ligListener: ListenerRegistration? = null
    private lateinit var profilFacePickerHelper: ImagePickerHelper
    private var onFaceFotoSecildiCallback: ((Uri) -> Unit)? = null
    private var aktifSekme: Int = com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA

    companion object {
        private const val ANAHTAR_AKTIF_SEKME = "AKTIF_SEKME_INDEKS"
        private const val ETIKET_PROFILIM = "SEKME_PROFILIM"
        private const val ETIKET_AYARLAR = "SEKME_AYARLAR"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ligList = ArrayList()

        val cihazId = KadroRepository.cihazIdAl(this)
        adapter = LigAdapter(
            ligList = ligList,
            mevcutCihazId = cihazId,
            onItemClick = { secilenLig ->
                if (secilenLig.formatTipi == "TEKIL_MAC") {
                    val evTakim = secilenLig.takimlar.getOrNull(0) ?: "Ev Sahibi"
                    val depTakim = secilenLig.takimlar.getOrNull(1) ?: "Deplasman"
                    val intent = Intent(this@MainActivity, MacDetailActivity::class.java).apply {
                        putExtra("EV_TAKIM", evTakim)
                        putExtra("DEP_TAKIM", depTakim)
                        putExtra("LIG_ADI", secilenLig.name)
                        putExtra("FORMAT_TIPI", "TEKIL_MAC")
                        putExtra("MAC_ID", 1)
                        putExtra("HAFTA", 1)
                    }
                    startActivity(intent)
                } else {
                    val intent = Intent(this@MainActivity, LigDetailActivity::class.java).apply {
                        putExtra("LIG_ADI", secilenLig.name)
                        putExtra("FORMAT_TIPI", secilenLig.formatTipi)
                        putStringArrayListExtra("TAKIMLAR", ArrayList(secilenLig.takimlar))

                        if (secilenLig.formatTipi == "GRUP" && secilenLig.gruplarMap != null) {
                            val gruplarHashMap = HashMap<String, ArrayList<String>>()
                            for ((grup, takimlar) in secilenLig.gruplarMap) {
                                gruplarHashMap[grup] = ArrayList(takimlar)
                            }
                            putExtra("GRUPLAR_MAP", gruplarHashMap)
                        }
                    }
                    startActivity(intent)
                }
            },
            onItemLongClick = { secilenLig -> showLigSilDialog(secilenLig) },
            onItemSilClick = { secilenLig -> showLigSilDialog(secilenLig) }
        )

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        binding.fabAddLeague.setOnClickListener {
            showLigTuruSecimDialog()
        }

        // Yüz Doğrulamalı Profil Fotoğraf Seçici
        profilFacePickerHelper = ImagePickerHelper(this) { uri ->
            onFaceFotoSecildiCallback?.invoke(uri)
        }

        val yerel = KadroRepository.yerelProfilGetir(this)
        if (yerel != null && yerel.profilFotoUri.isNotBlank() && !yerel.profilFotoUri.startsWith("data:image")) {
            try {
                val base64 = ProfilFotoHelper.uriToBase64(this, Uri.parse(yerel.profilFotoUri))
                if (base64 != null) {
                    KadroRepository.yerelProfilKaydet(this, yerel.username, yerel.isim, yerel.mevki, yerel.formaNo, profilFotoUri = base64)
                    KadroRepository.oyuncuProfilFotoGuncelle(yerel.username, base64)
                }
            } catch (_: Exception) {}
        }

        // Tüm telefon şekilleri (tam ekran hareket çizgisi, 3 tuşlu alt bar, çentik) için sistem boşlukları
        com.example.sahamatik_lig.util.EkranKenarYardimcisi.ustVeAltSistemBosluklariniUygula(
            kokGorunum = binding.anaEkranKok,
            ustBar = binding.ustAnaBar,
            altBar = binding.altNavigasyon.altNavigasyonKok
        )

        // Alt Navigasyon Barı: Santra • Profilim • Ayarlar
        aktifSekme = savedInstanceState?.getInt(
            ANAHTAR_AKTIF_SEKME,
            com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA
        ) ?: com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA
        altNavigasyonuKur()

        // İlk açılış kontrolü: Oyuncu profili yoksa oluşturma/giriş dialogunu aç,
        // varsa önce parmak izi uygulama kilidini doğrula, ardından bulutla senkronize et
        if (!KadroRepository.yerelProfilVarMi(this)) {
            ligList.clear()
            adapter.notifyDataSetChanged()
            binding.fabAddLeague.visibility = View.GONE
            showProfilOlusturDialog()
        } else {
            com.example.sahamatik_lig.util.BiyometrikYardimcisi.uygulamaAcilisKilidiKontrolEt(this) {
                com.example.sahamatik_lig.util.HesapGirisYoneticisi.sifreEksikseZorunluBelirlet(
                    activity = this,
                    onTamamlandi = { acikSekmeleriYenile() },
                    onHesapSilindi = {
                        ligList.clear()
                        adapter.notifyDataSetChanged()
                        binding.fabAddLeague.visibility = View.GONE
                        acikSekmeleriYenile()
                        showProfilOlusturDialog()
                    }
                )
            }
            // Firestore'daki ligleri gerçek zamanlı dinle ve ekrana yansıt (yalnızca oturum varken)
            ligleriYukle()
        }

        // Web üzerinden APK kullananlar için yeni sürüm duyurusu kontrolü
        com.example.sahamatik_lig.util.SurumKontrolYardimcisi.guncellemeyiKontrolEt(this)

        // Deep Link Kontrolü (WhatsApp / Paylaşım linkinden gelenler)
        deepLinkKontrolEt(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkKontrolEt(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(ANAHTAR_AKTIF_SEKME, aktifSekme)
    }

    override fun onResume() {
        super.onResume()
        acikSekmeleriYenile()
    }

    /**
     * Özel alt menü geçişlerini (`Santra • Profilim • Ayarlar`) ve sistem geri tuşu davranışını bağlar.
     */
    private fun altNavigasyonuKur() {
        sekmeyiGoster(aktifSekme)

        binding.altNavigasyon.sekmeSantra.setOnClickListener {
            if (aktifSekme != com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA) {
                sekmeyiGoster(com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA)
            }
        }
        binding.altNavigasyon.sekmeProfilim.setOnClickListener {
            if (aktifSekme != com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_PROFILIM) {
                sekmeyiGoster(com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_PROFILIM)
            }
        }
        binding.altNavigasyon.sekmeAyarlar.setOnClickListener {
            if (aktifSekme != com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_AYARLAR) {
                sekmeyiGoster(com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_AYARLAR)
            }
        }

        // Profilim veya Ayarlar sekmesindeyken Geri tuşuna basıldığında uygulamadan çıkmak yerine Santra'ya döner
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (aktifSekme != com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA) {
                    sekmeyiGoster(com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    /**
     * Seçilen alt menü sekmesine göre üst başlığı, aktif sekme çizgisini ve içerik katmanını günceller.
     */
    private fun sekmeyiGoster(sekme: Int) {
        aktifSekme = sekme
        com.example.sahamatik_lig.util.EkranKenarYardimcisi.altSekmeGorunumunuGuncelle(
            altBarBinding = binding.altNavigasyon,
            seciliSekme = sekme
        )

        val profilFrag = supportFragmentManager.findFragmentByTag(ETIKET_PROFILIM)
        val ayarlarFrag = supportFragmentManager.findFragmentByTag(ETIKET_AYARLAR)

        when (sekme) {
            com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_SANTRA -> {
                binding.tvUstAnaBaslik.text = getString(R.string.ana_liglerim_baslik)
                binding.kapsayiciAnaEkran.visibility = View.VISIBLE
                binding.kapsayiciAltSekmeFragment.visibility = View.GONE
            }
            com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_PROFILIM -> {
                binding.tvUstAnaBaslik.text = getString(R.string.sekme_profilim)
                binding.kapsayiciAnaEkran.visibility = View.GONE
                binding.kapsayiciAltSekmeFragment.visibility = View.VISIBLE

                val islem = supportFragmentManager.beginTransaction()
                ayarlarFrag?.let { islem.hide(it) }
                if (profilFrag == null) {
                    islem.add(R.id.kapsayiciAltSekmeFragment, ProfilimFragment(), ETIKET_PROFILIM)
                } else {
                    islem.show(profilFrag)
                }
                islem.commitNowAllowingStateLoss()
            }
            com.example.sahamatik_lig.util.EkranKenarYardimcisi.SEKME_AYARLAR -> {
                binding.tvUstAnaBaslik.text = getString(R.string.ayarlar_baslik)
                binding.kapsayiciAnaEkran.visibility = View.GONE
                binding.kapsayiciAltSekmeFragment.visibility = View.VISIBLE

                val islem = supportFragmentManager.beginTransaction()
                profilFrag?.let { islem.hide(it) }
                if (ayarlarFrag == null) {
                    islem.add(R.id.kapsayiciAltSekmeFragment, AyarlarFragment(), ETIKET_AYARLAR)
                } else {
                    islem.show(ayarlarFrag)
                }
                islem.commitNowAllowingStateLoss()
            }
        }
    }

    /**
     * Oturum açıldığında, silindiğinde veya ekrana dönüldüğünde açık sekmelerin verisini yeniler.
     */
    private fun acikSekmeleriYenile() {
        (supportFragmentManager.findFragmentByTag(ETIKET_PROFILIM) as? ProfilimFragment)?.ekraniYenile()
        (supportFragmentManager.findFragmentByTag(ETIKET_AYARLAR) as? AyarlarFragment)?.ekraniYenile()
    }

    private fun ligleriYukle() {
        ligListener?.remove()
        ligListener = KadroRepository.ligleriCanliDinle(
            onUpdate = { gelenLigler ->
                KadroRepository.kullanicininLigleriniFiltrele(this@MainActivity, gelenLigler) { aktifLigler ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        ligList.clear()
                        ligList.addAll(aktifLigler)
                        adapter.notifyDataSetChanged()
                        val bosMu = ligList.isEmpty()
                        binding.layoutBosDurum.visibility = if (bosMu) View.VISIBLE else View.GONE
                        binding.recyclerView.visibility = if (bosMu) View.GONE else View.VISIBLE
                    }
                }
            },
            onError = { e ->
                Toast.makeText(this, "Ligler yüklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showLigTuruSecimDialog() {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetLigSecimBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)
        com.example.sahamatik_lig.util.EkranKenarYardimcisi.altPencereBoslugunuUygula(sheetBinding.root)

        sheetBinding.cardKlasikLig.setOnClickListener {
            dialog.dismiss()
            showAddLeagueDialog()
        }

        sheetBinding.cardGrupTurnuva.setOnClickListener {
            dialog.dismiss()
            showAddGroupTournamentDialog()
        }

        sheetBinding.cardTekilMac.setOnClickListener {
            dialog.dismiss()
            showHizliMacDialog()
        }

        dialog.show()
    }

    private fun showHizliMacDialog() {
        val dialogBinding = DialogHizliMacOlusturBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        var currentStep = 1
        var macAdi = ""
        var takim1Adi = ""
        var takim2Adi = ""
        val takim1Oyuncular = mutableListOf<Pair<String, String>>()
        val takim2Oyuncular = mutableListOf<Pair<String, String>>()

        dialogBinding.btnHizliMacIptal.setOnClickListener {
            dialog.dismiss()
        }

        dialogBinding.btnHizliMacDevam.setOnClickListener {
            when (currentStep) {
                1 -> {
                    macAdi = dialogBinding.etMacAdi.text.toString().trim().replace("/", "-")
                    takim1Adi = dialogBinding.etTakim1Adi.text.toString().trim().replace("/", "-")
                    takim2Adi = dialogBinding.etTakim2Adi.text.toString().trim().replace("/", "-")

                    if (macAdi.isEmpty()) {
                        Toast.makeText(this, "Lütfen maç adını girin", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    if (takim1Adi.isEmpty() || takim2Adi.isEmpty()) {
                        Toast.makeText(this, "Lütfen her iki takım adını da girin", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    if (takim1Adi.equals(takim2Adi, ignoreCase = true)) {
                        Toast.makeText(this, "Takım adları farklı olmalıdır", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    // 2. Adıma Geç (Takım 1 Kadrosu)
                    currentStep = 2
                    dialogBinding.layoutMacAdim1.visibility = View.GONE
                    dialogBinding.layoutMacAdim2.visibility = View.VISIBLE
                    dialogBinding.tvHizliMacBaslik.text = "$takim1Adi Kadrosu (2/3)"
                    dialogBinding.tvTakim1KadroBilgi.text = "$takim1Adi için oyuncu seçin (Tıklayarak arayın):"
                    dialogBinding.btnHizliMacDevam.text = "2. Takıma Geç"

                    val t1List = listOf(
                        dialogBinding.etT1Oyuncu1,
                        dialogBinding.etT1Oyuncu2,
                        dialogBinding.etT1Oyuncu3,
                        dialogBinding.etT1Oyuncu4,
                        dialogBinding.etT1Oyuncu5,
                        dialogBinding.etT1Oyuncu6,
                        dialogBinding.etT1Oyuncu7
                    )
                    t1List.forEach { et ->
                        et.isFocusable = true
                        et.setOnClickListener {
                            val digerSecilenler = t1List.filter { it != et }
                                .map { it.text.toString().trim().removePrefix("@").lowercase() }
                                .filter { it.isNotEmpty() }
                                .toSet()
                            showOyuncuAraSecDialog(haricTutulanUsernameler = digerSecilenler) { secilen ->
                                et.setText(secilen.username)
                            }
                        }
                    }
                }

                2 -> {
                    val inputs = listOf(
                        Pair(dialogBinding.etT1Oyuncu1.text.toString().trim(), "Kaleci"),
                        Pair(dialogBinding.etT1Oyuncu2.text.toString().trim(), "Defans"),
                        Pair(dialogBinding.etT1Oyuncu3.text.toString().trim(), "Defans"),
                        Pair(dialogBinding.etT1Oyuncu4.text.toString().trim(), "Orta Saha"),
                        Pair(dialogBinding.etT1Oyuncu5.text.toString().trim(), "Orta Saha"),
                        Pair(dialogBinding.etT1Oyuncu6.text.toString().trim(), "Forvet"),
                        Pair(dialogBinding.etT1Oyuncu7.text.toString().trim(), "Forvet")
                    )

                    takim1Oyuncular.clear()
                    // Yalnızca gerçekten girilen veya seçilen oyuncular eklenir; sahte isim uydurulmaz!
                    inputs.forEach { (isim, mevki) ->
                        if (isim.isNotBlank()) {
                            takim1Oyuncular.add(Pair(isim, mevki))
                        }
                    }

                    // 3. Adıma Geç (Takım 2 Kadrosu)
                    currentStep = 3
                    dialogBinding.layoutMacAdim2.visibility = View.GONE
                    dialogBinding.layoutMacAdim3.visibility = View.VISIBLE
                    dialogBinding.tvHizliMacBaslik.text = "$takim2Adi Kadrosu (3/3)"
                    dialogBinding.tvTakim2KadroBilgi.text = "$takim2Adi için oyuncu seçin (Tıklayarak arayın):"
                    dialogBinding.btnHizliMacDevam.text = "Maçı Başlat"

                    val t2List = listOf(
                        dialogBinding.etT2Oyuncu1,
                        dialogBinding.etT2Oyuncu2,
                        dialogBinding.etT2Oyuncu3,
                        dialogBinding.etT2Oyuncu4,
                        dialogBinding.etT2Oyuncu5,
                        dialogBinding.etT2Oyuncu6,
                        dialogBinding.etT2Oyuncu7
                    )
                    t2List.forEach { et ->
                        et.isFocusable = true
                        et.setOnClickListener {
                            // Takım 1'deki TÜM oyuncuları ve Takım 2'de halihazırda seçilenleri hariç tut!
                            val t1Usernames = takim1Oyuncular.map { it.first.removePrefix("@").lowercase().trim() }
                            val digerT2 = t2List.filter { it != et }
                                .map { it.text.toString().trim().removePrefix("@").lowercase() }
                                .filter { it.isNotEmpty() }
                            val tumEngellenenler = (t1Usernames + digerT2).toSet()

                            showOyuncuAraSecDialog(haricTutulanUsernameler = tumEngellenenler) { secilen ->
                                et.setText(secilen.username)
                            }
                        }
                    }
                }

                3 -> {
                    val inputs = listOf(
                        Pair(dialogBinding.etT2Oyuncu1.text.toString().trim(), "Kaleci"),
                        Pair(dialogBinding.etT2Oyuncu2.text.toString().trim(), "Defans"),
                        Pair(dialogBinding.etT2Oyuncu3.text.toString().trim(), "Defans"),
                        Pair(dialogBinding.etT2Oyuncu4.text.toString().trim(), "Orta Saha"),
                        Pair(dialogBinding.etT2Oyuncu5.text.toString().trim(), "Orta Saha"),
                        Pair(dialogBinding.etT2Oyuncu6.text.toString().trim(), "Forvet"),
                        Pair(dialogBinding.etT2Oyuncu7.text.toString().trim(), "Forvet")
                    )

                    // KONTROL: Takım 1 ile çakışan oyuncu var mı? (Aynı oyuncu iki takıma birden yazılamaz!)
                    val t1Usernames = takim1Oyuncular.map { it.first.removePrefix("@").lowercase().trim() }.toSet()
                    val cakisamOyuncu = inputs.find { pair ->
                        pair.first.isNotBlank() && t1Usernames.contains(pair.first.removePrefix("@").lowercase().trim())
                    }
                    if (cakisamOyuncu != null) {
                        Toast.makeText(this, "'${cakisamOyuncu.first}' zaten $takim1Adi takımında yer alıyor! Aynı maçta iki takımda birden oynayamaz.", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }

                    takim2Oyuncular.clear()
                    // Yalnızca gerçekten girilen veya seçilen oyuncular eklenir; sahte isim uydurulmaz!
                    inputs.forEach { (isim, mevki) ->
                        if (isim.isNotBlank()) {
                            takim2Oyuncular.add(Pair(isim, mevki))
                        }
                    }

                    dialog.dismiss()
                    hizliMacOlusturVeBaslat(macAdi, takim1Adi, takim2Adi, takim1Oyuncular, takim2Oyuncular)
                }
            }
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun hizliMacOlusturVeBaslat(
        macAdi: String,
        takim1: String,
        takim2: String,
        t1Oyuncular: List<Pair<String, String>>,
        t2Oyuncular: List<Pair<String, String>>
    ) {
        Toast.makeText(this, " Maç ve kadrolar hazırlanıyor...", Toast.LENGTH_SHORT).show()

        val tekilLig = Lig(
            name = macAdi,
            takimsayisi = 2,
            takimlar = listOf(takim1, takim2),
            formatTipi = "TEKIL_MAC",
            olusturulmaTarihi = System.currentTimeMillis(),
            olusturanId = KadroRepository.cihazIdAl(this),
            olusturanKullaniciAdi = OturumDeposu.yerelOyuncuGetir(this)?.username ?: "",
            olusturanUid = com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.aktifUidAl()
        )

        KadroRepository.ligKaydet(
            lig = tekilLig,
            onSuccess = {
                val tekilMacBaslik = "$macAdi ($takim1 vs $takim2)"
                KadroRepository.takimOlustur(macAdi, takim1, onSuccess = {
                    t1Oyuncular.forEach { (rawIsim, mevki) ->
                        val cleanUsername = if (rawIsim.startsWith("@")) rawIsim else "@${rawIsim.lowercase().replace(" ", "")}"
                        val displayName = if (rawIsim.startsWith("@")) rawIsim.removePrefix("@") else rawIsim
                        val o = Oyuncu(
                            isim = displayName,
                            username = cleanUsername,
                            mevki = mevki,
                            takimAdi = takim1,
                            ligAdi = macAdi
                        )
                        KadroRepository.oyuncuEkle(o)
                        KadroRepository.oyuncuProfiliKaydet(o)
                        KadroRepository.oyuncuyaOrganizasyonEkle(cleanUsername, tekilMacBaslik, "TEKIL_MAC")
                    }

                    KadroRepository.takimOlustur(macAdi, takim2, onSuccess = {
                        var t2Eklenen = 0
                        val toplamT2 = t2Oyuncular.size
                        t2Oyuncular.forEach { (rawIsim, mevki) ->
                            val cleanUsername = if (rawIsim.startsWith("@")) rawIsim else "@${rawIsim.lowercase().replace(" ", "")}"
                            val displayName = if (rawIsim.startsWith("@")) rawIsim.removePrefix("@") else rawIsim
                            val o = Oyuncu(
                                isim = displayName,
                                username = cleanUsername,
                                mevki = mevki,
                                takimAdi = takim2,
                                ligAdi = macAdi
                            )
                            KadroRepository.oyuncuProfiliKaydet(o)
                            KadroRepository.oyuncuyaOrganizasyonEkle(cleanUsername, tekilMacBaslik, "TEKIL_MAC")
                            KadroRepository.oyuncuEkle(
                                o,
                                onSuccess = {
                                    t2Eklenen++
                                    if (t2Eklenen == toplamT2) {
                                        val yerel = KadroRepository.yerelProfilGetir(this@MainActivity)
                                        if (yerel != null && yerel.username.isNotEmpty()) {
                                            KadroRepository.oyuncuyaOrganizasyonEkle(yerel.username, tekilMacBaslik, "TEKIL_MAC")
                                        }
                                        val intent = Intent(this@MainActivity, MacDetailActivity::class.java).apply {
                                            putExtra("EV_TAKIM", takim1)
                                            putExtra("DEP_TAKIM", takim2)
                                            putExtra("LIG_ADI", macAdi)
                                            putExtra("FORMAT_TIPI", "TEKIL_MAC")
                                            putExtra("MAC_ID", 1)
                                            putExtra("HAFTA", 1)
                                        }
                                        startActivity(intent)
                                    }
                                }
                            )
                        }
                    }, onError = { e ->
                        Toast.makeText(this, "2. Takım eklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
                    })
                }, onError = { e ->
                    Toast.makeText(this, "1. Takım eklenemedi: ${e.message}", Toast.LENGTH_SHORT).show()
                })
            },
            onError = { e ->
                Toast.makeText(this, "Maç oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showAddGroupTournamentDialog() {
        val dialogBinding = DialogGrupTurnuvaEkleBinding.inflate(layoutInflater)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.btnOlustur.setOnClickListener {
            val turnuvaAdi = dialogBinding.etTurnuvaAdi.text.toString().trim()
            val grupSayisiStr = dialogBinding.etGrupSayisi.text.toString().trim()
            val takimlarGirdi = dialogBinding.etTakimlar.text.toString().trim()

            val grupSayisi = grupSayisiStr.toIntOrNull() ?: 0

            val takimListesi = takimlarGirdi.split("\n", ",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (turnuvaAdi.isEmpty()) {
                Toast.makeText(this, "Lütfen turnuva adını girin!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (grupSayisi < 2) {
                Toast.makeText(this, "Grup sayısı en az 2 olmalıdır!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val gerekenMinimumTakim = grupSayisi * 2
            if (takimListesi.size < gerekenMinimumTakim) {
                Toast.makeText(this, "$grupSayisi grup için en az $gerekenMinimumTakim takım girmelisiniz!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val gruplar = com.example.sahamatik_lig.util.GrupTurnuvaHelper.gruplaraDagit(takimListesi, grupSayisi)

            val yeniLig = Lig(
                id = ligList.size + 1,
                name = turnuvaAdi,
                takimsayisi = takimListesi.size,
                takimlar = takimListesi,
                formatTipi = "GRUP",
                gruplarMap = gruplar,
                olusturanId = KadroRepository.cihazIdAl(this),
                olusturanKullaniciAdi = OturumDeposu.yerelOyuncuGetir(this)?.username ?: "",
                olusturanUid = com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.aktifUidAl()
            )

            KadroRepository.ligKaydet(yeniLig)
            for (takimAdi in takimListesi) {
                KadroRepository.takimOlustur(turnuvaAdi, takimAdi)
            }

            val yerel = KadroRepository.yerelProfilGetir(this)
            if (yerel != null && yerel.username.isNotEmpty()) {
                KadroRepository.oyuncuyaOrganizasyonEkle(yerel.username, turnuvaAdi, "GRUP")
            }

            Toast.makeText(this, "$turnuvaAdi oluşturuldu!", Toast.LENGTH_SHORT).show()

            val gruplarHashMap = HashMap<String, ArrayList<String>>()
            for ((grup, takimlar) in gruplar) {
                gruplarHashMap[grup] = ArrayList(takimlar)
            }

            val intent = Intent(this@MainActivity, LigDetailActivity::class.java).apply {
                putExtra("LIG_ADI", turnuvaAdi)
                putExtra("FORMAT_TIPI", "GRUP")
                putExtra("GRUPLAR_MAP", gruplarHashMap)
            }
            startActivity(intent)
            dialog.dismiss()
        }

        dialogBinding.btnIptal.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun showAddLeagueDialog() {
        val dialogBinding = DialogAddLeagueBinding.inflate(layoutInflater)

        val teamEditTextList = mutableListOf<EditText>()
        var currentStep = 1
        var leagueName = ""

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.btnDevam.setOnClickListener {
            if (currentStep == 1) {
                leagueName = dialogBinding.etLeagueName.text.toString().trim()
                val teamCountStr = dialogBinding.etTeamCount.text.toString().trim()

                if (leagueName.isNotEmpty() && teamCountStr.isNotEmpty()) {
                    val teamCount = teamCountStr.toIntOrNull()

                    if (teamCount == null || teamCount < 2) {
                        Toast.makeText(this, "En az 2 takım olmalı!", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    dialogBinding.containerTeams.removeAllViews()
                    teamEditTextList.clear()

                    for (i in 1..teamCount) {
                        val editText = EditText(this).apply {
                            hint = getString(com.example.sahamatik_lig.R.string.takim_adi_ipucu_numarali, i)
                            setSingleLine()
                            setBackgroundResource(com.example.sahamatik_lig.R.drawable.bg_dialog_input)
                            setPadding(32, 24, 32, 24)
                            val lp = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                            lp.bottomMargin = 16
                            layoutParams = lp
                            setTextColor(getColor(com.example.sahamatik_lig.R.color.textDark))
                            setHintTextColor(getColor(com.example.sahamatik_lig.R.color.textSecondary))
                            textSize = 14f
                        }

                        dialogBinding.containerTeams.addView(editText)
                        teamEditTextList.add(editText)
                    }

                    dialogBinding.layoutStep1.visibility = View.GONE
                    dialogBinding.layoutStep2.visibility = View.VISIBLE
                    dialogBinding.tvDialogTitle.text = getString(com.example.sahamatik_lig.R.string.takim_isimleri_gir_baslik)
                    dialogBinding.btnDevam.text = getString(com.example.sahamatik_lig.R.string.kura_cek_baslat)
                    currentStep = 2

                } else {
                    Toast.makeText(this, getString(com.example.sahamatik_lig.R.string.tum_alanlari_doldur_uyari), Toast.LENGTH_SHORT).show()
                }

            } else if (currentStep == 2) {
                val teamNames = mutableListOf<String>()
                var allFilled = true

                for (et in teamEditTextList) {
                    val name = et.text.toString().trim()
                    if (name.isEmpty()) {
                        allFilled = false
                        break
                    }
                    teamNames.add(name)
                }

                if (allFilled) {
                    val yeniLig = Lig(
                        id = ligList.size + 1,
                        name = leagueName,
                        takimsayisi = teamNames.size,
                        takimlar = teamNames,
                        formatTipi = "KLASIK",
                        olusturanId = KadroRepository.cihazIdAl(this),
                        olusturanKullaniciAdi = OturumDeposu.yerelOyuncuGetir(this)?.username ?: "",
                        olusturanUid = com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.aktifUidAl(),
                        elemeAktifMi = dialogBinding.cbLigSonuEleme.isChecked
                    )

                    // Firestore'a kaydet
                    KadroRepository.ligKaydet(yeniLig)
                    for (takimAdi in teamNames) {
                        KadroRepository.takimOlustur(leagueName, takimAdi)
                    }

                    val yerel = KadroRepository.yerelProfilGetir(this)
                    if (yerel != null && yerel.username.isNotEmpty()) {
                        KadroRepository.oyuncuyaOrganizasyonEkle(yerel.username, leagueName, "KLASIK")
                    }

                    Toast.makeText(this, "$leagueName başarıyla kuruldu!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()

                    val intent = Intent(this@MainActivity, LigDetailActivity::class.java).apply {
                        putExtra("LIG_ADI", leagueName)
                        putExtra("FORMAT_TIPI", "KLASIK")
                        putStringArrayListExtra("TAKIMLAR", ArrayList(teamNames))
                    }
                    startActivity(intent)

                } else {
                    Toast.makeText(this, "Lütfen tüm takım isimlerini girin!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        dialogBinding.btnIptal.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    // Ligi silme / ayrılma dialogu - Kurucu (İkili Onay) vs Katılımcı (Tekli Onay) Ayrımı
    private fun showLigSilDialog(lig: Lig) {
        val isKurucu = com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(this, lig)

        if (isKurucu) {
            com.example.sahamatik_lig.util.OnayBulutuYardimcisi.ikiliOnayGoster(
                baglam = this,
                ilkBaslik = getString(com.example.sahamatik_lig.R.string.org_sil_ilk_baslik),
                ilkAciklama = getString(com.example.sahamatik_lig.R.string.org_sil_ilk_aciklama, lig.name),
                sonBaslik = getString(com.example.sahamatik_lig.R.string.org_sil_son_baslik),
                sonAciklama = getString(com.example.sahamatik_lig.R.string.org_sil_son_aciklama, lig.name),
                sonOnayMetni = getString(com.example.sahamatik_lig.R.string.org_sil_son_buton),
                onKesinOnaylandi = {
                    KadroRepository.ligSil(
                        lig.name,
                        onSuccess = {
                            if (!isFinishing && !isDestroyed) {
                                Toast.makeText(
                                    this,
                                    getString(com.example.sahamatik_lig.R.string.org_silindi_mesaj, lig.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onError = { e ->
                            if (!isFinishing && !isDestroyed) {
                                Toast.makeText(this, e.message ?: "", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            )
        } else {
            showLigdenAyrilDialog(lig)
        }
    }

    private fun showLigdenAyrilDialog(lig: Lig) {
        com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
            baglam = this,
            baslik = getString(com.example.sahamatik_lig.R.string.org_ayril_baslik),
            aciklama = getString(com.example.sahamatik_lig.R.string.org_ayril_aciklama),
            onayMetni = getString(com.example.sahamatik_lig.R.string.org_ayril_baslik),
            tehlikeliIslemMi = true,
            onOnaylandi = {
                val yerel = KadroRepository.yerelProfilGetir(this)
                val username = yerel?.username ?: ""

                KadroRepository.ligdenAyril(
                    context = this,
                    ligAdi = lig.name,
                    username = username,
                    onSuccess = {
                        if (!isFinishing && !isDestroyed) {
                            Toast.makeText(
                                this,
                                getString(com.example.sahamatik_lig.R.string.org_ayrildiniz_mesaj, lig.name),
                                Toast.LENGTH_SHORT
                            ).show()
                            ligleriYukle()
                        }
                    },
                    onError = { e ->
                        if (!isFinishing && !isDestroyed) {
                            Toast.makeText(this, e.message ?: "", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        )
    }

    // ─── KULLANICI PROFİLİ VE ONBOARDING ──────────────────────────────────────

    /**
     * Alt sekmelerden (`Profilim` veya `Ayarlar`) giriş / kayıt penceresinin açılmasını sağlar.
     */
    fun profilOlusturmaPenceresiniAc() {
        showProfilOlusturDialog()
    }

    private fun showProfilOlusturDialog() {
        com.example.sahamatik_lig.util.HesapGirisYoneticisi.profilVeyaGirisDialogGoster(
            activity = this,
            facePickerHelper = profilFacePickerHelper,
            onFotoCallbackAta = { cb -> onFaceFotoSecildiCallback = cb },
            onBasarili = {
                binding.fabAddLeague.visibility = View.VISIBLE
                ligleriYukle()
                acikSekmeleriYenile()
            }
        )
    }

    // ─── OYUNCU ARA VE SEÇ DİYALOĞU (ORTAK YARDIMCIYA YÖNLENDİRME) ──────────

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

    // ─── DEEP LINK İLE KATILMA KONTROLÜ ───────────────────────────────────────

    private fun deepLinkKontrolEt(intent: Intent?) {
        val data = intent?.data ?: return
        val ligAdi = data.getQueryParameter("lig")
        val takimAdi = data.getQueryParameter("takim")

        if (!ligAdi.isNullOrBlank() && !takimAdi.isNullOrBlank()) {
            katilmaOnayiGoster(ligAdi, takimAdi)
        }
    }

    private fun katilmaOnayiGoster(ligAdi: String, takimAdi: String) {
        val yerel = KadroRepository.yerelProfilGetir(this)
        if (yerel == null || yerel.username.isBlank()) {
            Toast.makeText(this, "Kadroya katılabilmek için önce profilinizi oluşturmalısınız!", Toast.LENGTH_LONG).show()
            showProfilOlusturDialog()
            return
        }

        com.example.sahamatik_lig.util.OnayBulutuYardimcisi.tekliOnayGoster(
            baglam = this,
            baslik = "Kadroya Katıl",
            aciklama = "'$ligAdi' organizasyonunda '$takimAdi' takımına katılmak istiyor musun?\n\nOyuncu: ${yerel.isim} (${yerel.username})\nMevki: ${yerel.mevki}",
            onayMetni = "Katıl",
            tehlikeliIslemMi = false,
            onOnaylandi = {
                KadroRepository.takimaOyuncuEkleKontrollu(
                    ligAdi = ligAdi,
                    takimAdi = takimAdi,
                    oyuncu = yerel,
                    maxKontenjan = 10,
                    onSuccess = {
                        Toast.makeText(this, "Tebrikler! '$takimAdi' takımının kadrosuna katıldın!", Toast.LENGTH_LONG).show()
                    },
                    onLimitDolu = {
                        Toast.makeText(this, "'$takimAdi' takımı 10 kişilik maksimum kontenjana ulaşmış!", Toast.LENGTH_LONG).show()
                    },
                    onError = { e ->
                        Toast.makeText(this, e.message ?: "Katılma başarısız oldu", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        ligListener?.remove()
    }
}