package com.example.sahamatik_lig.view

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Mac
import com.example.sahamatik_lig.model.TakimPuan
import com.example.sahamatik_lig.util.FiksturHelper

class LigViewModel : ViewModel() {

    val macListesi = ArrayList<Mac>()

    private val _puanDurumu = MutableLiveData<List<TakimPuan>>()
    val puanDurumu: LiveData<List<TakimPuan>> get() = _puanDurumu

    private val _skorYuklendi = MutableLiveData<Boolean>(false)
    val skorYuklendi: LiveData<Boolean> get() = _skorYuklendi

    private var takimlar = ArrayList<String>()
    private var ligAdiCache: String = ""
    private var gruplarKaydi: Map<String, List<String>>? = null
    var ligSonuElemeAktifMi: Boolean = false
    var elemeByeTakimlari: List<String> = emptyList()

    // ─── LİG BAŞLATMA ─────────────────────────────────────────────────────────

    fun ligiBaslat(gelenTakimlar: List<String>) {
        if (takimlar.isEmpty()) {
            takimlar.addAll(gelenTakimlar)
        }
        if (macListesi.isEmpty()) {
            macListesi.addAll(FiksturHelper.fiksturOlustur(takimlar))
        }
        puanDurumunuHesapla()
    }

    fun grupTurnuvasiBaslat(gruplar: Map<String, List<String>>) {
        gruplarKaydi = gruplar
        if (macListesi.isEmpty()) {
            val yeniMaclar = ArrayList<Mac>()
            var idSayac = 1

            for ((_, takimListesi) in gruplar) {
                for (takim in takimListesi) {
                    if (!takimlar.contains(takim)) {
                        takimlar.add(takim)
                    }
                }

                for (i in 0 until takimListesi.size) {
                    for (j in i + 1 until takimListesi.size) {
                        yeniMaclar.add(
                            Mac(
                                id = idSayac++,
                                hafta = 1,
                                takim1 = takimListesi[i].trim(),
                                takim2 = takimListesi[j].trim(),
                                skor1 = null,
                                skor2 = null,
                                isOynandi = false
                            )
                        )
                    }
                }
            }
            macListesi.addAll(yeniMaclar)
        }
        puanDurumunuHesapla()
    }

    // ─── SKOR İŞLEMLERİ ───────────────────────────────────────────────────────

    fun skorGuncelle(mac: Mac, s1: Int, s2: Int) {
        mac.skor1 = s1
        mac.skor2 = s2
        mac.isOynandi = true
        elemeTurlariniGuncelle()
        puanDurumunuHesapla()
    }

    /**
     * Firestore'dan ligin maç sonuçlarını yükler ve macListesi'ne uygular.
     * Bu fonksiyon fragment açılışında çağrılır — böylece uygulama
     * kapanıp açıldığında eski skorlar geri yüklenir.
     */
    fun skorlariFirestoredenYukle(ligAdi: String) {
        if (ligAdiCache == ligAdi && _skorYuklendi.value == true) return // Zaten yüklendi
        ligAdiCache = ligAdi

        KadroRepository.macSonuclariYukle(
            ligAdi = ligAdi,
            onResult = { sonuclar ->
                for (sonuc in sonuclar.sortedBy { it.hafta }) {
                    // Önce takım eşleşmesine göre bul (Firestore HashMap sırası değişebildiği için macId çakışmasını önler)
                    val mac = macListesi.find {
                        (it.takim1 == sonuc.takim1 && it.takim2 == sonuc.takim2 && it.hafta == sonuc.hafta) ||
                            (it.takim1 == sonuc.takim1 && it.takim2 == sonuc.takim2 && sonuc.hafta < com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL)
                    } ?: macListesi.find { it.id == sonuc.macId && it.hafta == sonuc.hafta }
                    if (mac != null && sonuc.isOynandi) {
                        mac.skor1 = sonuc.skor1
                        mac.skor2 = sonuc.skor2
                        mac.isOynandi = true
                    } else if (mac == null && sonuc.hafta >= com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL) {
                        macListesi.add(
                            Mac(
                                id = sonuc.macId,
                                hafta = sonuc.hafta,
                                takim1 = sonuc.takim1,
                                takim2 = sonuc.takim2,
                                skor1 = if (sonuc.isOynandi) sonuc.skor1 else null,
                                skor2 = if (sonuc.isOynandi) sonuc.skor2 else null,
                                isOynandi = sonuc.isOynandi
                            )
                        )
                    }
                }
                elemeTurlariniGuncelle()
                puanDurumunuHesapla()
                _skorYuklendi.value = true
            },
            onError = {
                // Hata olsa da mevcut hesaplama ile devam et
                _skorYuklendi.value = true
            }
        )
    }

    // ─── PUAN TABLOSU ─────────────────────────────────────────────────────────

    fun puanDurumunuHesapla() {
        val tablo = LinkedHashMap<String, TakimPuan>()

        // 1. Önce takimlar listesindeki takımları ekle
        for (takim in takimlar) {
            tablo[takim] = TakimPuan(takimAdi = takim)
        }

        // 2. Maçlardaki takımları tabloya ekle (garanti yöntem)
        for (mac in macListesi) {
            if (!tablo.containsKey(mac.takim1)) tablo[mac.takim1] = TakimPuan(takimAdi = mac.takim1)
            if (!tablo.containsKey(mac.takim2)) tablo[mac.takim2] = TakimPuan(takimAdi = mac.takim2)
        }

        // 3. Oynanan maçları işle (eleme maçları lig/grup puan tablosunu bozmaz)
        val elemeTabloHaric = gruplarKaydi != null || ligSonuElemeAktifMi
        for (mac in macListesi) {
            if (elemeTabloHaric && mac.hafta >= com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL) continue
            if (mac.isOynandi) {
                val s1 = mac.skor1
                val s2 = mac.skor2
                val t1 = tablo[mac.takim1]
                val t2 = tablo[mac.takim2]

                if (s1 != null && s2 != null && t1 != null && t2 != null) {
                    t1.oynanan++
                    t2.oynanan++
                    t1.atilanGol += s1
                    t1.yenilenGol += s2
                    t2.atilanGol += s2
                    t2.yenilenGol += s1

                    when {
                        s1 > s2 -> {
                            t1.galibiyet++
                            t1.puan += 3
                            t2.maglubiyet++
                        }
                        s2 > s1 -> {
                            t2.galibiyet++
                            t2.puan += 3
                            t1.maglubiyet++
                        }
                        else -> {
                            t1.beraberlik++
                            t2.beraberlik++
                            t1.puan += 1
                            t2.puan += 1
                        }
                    }

                    t1.averaj = t1.atilanGol - t1.yenilenGol
                    t2.averaj = t2.atilanGol - t2.yenilenGol
                }
            }
        }

        val siraliListe = tablo.values.sortedWith(
            compareByDescending<TakimPuan> { it.puan }
                .thenByDescending { it.averaj }
                .thenByDescending { it.atilanGol }
        )

        _puanDurumu.value = siraliListe
    }

    /**
     * Grup turnuvası veya eleme seçenekli klasik ligde normal maçların tamamlanıp
     * eleme turu seçimine hazır olup olmadığını döndürür.
     */
    fun grupElemeSecimineHazirMi(): Boolean {
        val gruplar = gruplarKaydi
        val elemeAcik = (gruplar != null && gruplar.size >= 2) || ligSonuElemeAktifMi
        if (!elemeAcik) return false
        val normalMaclar = macListesi.filter { it.hafta < com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL }
        val elemeMaclari = macListesi.filter { it.hafta >= com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL }
        return normalMaclar.isNotEmpty() && normalMaclar.all { it.isOynandi } && elemeMaclari.isEmpty()
    }

    /**
     * Eleme aşamasına ait en az bir maç bulunup bulunmadığını döndürür.
     */
    fun elemeMaclariVarMi(): Boolean {
        return macListesi.any { it.hafta >= com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL }
    }

    /**
     * 6 takımlı elemede doğrudan Yarı Final'e çıkabilecek 6 aday takımı sıralı biçimde döndürür.
     */
    fun altiliElemeAdaylariniGetir(): List<String> {
        return com.example.sahamatik_lig.util.ElemeMotoru.altiliElemeAdaylariniGetir(
            gruplar = gruplarKaydi,
            siraliTablo = _puanDurumu.value ?: emptyList(),
            mevcutMaclar = macListesi
        )
    }

    /**
     * Organizatörün seçtiği takım kotasına (2, 4, 6 veya 8) göre ilk eleme turunu başlatır.
     */
    fun elemeTurunuBaslat(
        hedefTakimSayisi: Int,
        dogrudanYariFinalTakimlari: List<String> = emptyList()
    ) {
        if (dogrudanYariFinalTakimlari.size == 2) {
            elemeByeTakimlari = dogrudanYariFinalTakimlari
            if (ligAdiCache.isNotBlank()) {
                KadroRepository.elemeByeTakimlariKaydet(ligAdiCache, dogrudanYariFinalTakimlari)
            }
        }
        val gruplar = gruplarKaydi
        val byeSet = dogrudanYariFinalTakimlari.toSet()
        val yeniMaclar = if (gruplar != null) {
            com.example.sahamatik_lig.util.ElemeMotoru.secilenElemeTurunuUret(
                gruplar = gruplar,
                mevcutMaclar = macListesi,
                hedefTurTakimSayisi = hedefTakimSayisi,
                dogrudanYariFinalTakimlari = byeSet
            )
        } else {
            com.example.sahamatik_lig.util.ElemeMotoru.klasikLigdenElemeUret(
                siraliTablo = _puanDurumu.value ?: emptyList(),
                mevcutMaclar = macListesi,
                hedefTurTakimSayisi = hedefTakimSayisi,
                dogrudanYariFinalTakimlari = byeSet
            )
        }
        for (yeniMac in yeniMaclar) {
            if (macListesi.none { it.id == yeniMac.id }) {
                macListesi.add(yeniMac)
                elemeMaciniKaydet(yeniMac)
            }
        }
        puanDurumunuHesapla()
    }

    private fun elemeMaciniKaydet(mac: Mac) {
        if (ligAdiCache.isBlank()) return
        KadroRepository.macKaydet(
            ligAdi = ligAdiCache,
            macId = mac.id,
            takim1 = mac.takim1,
            takim2 = mac.takim2,
            hafta = mac.hafta,
            skor1 = 0,
            skor2 = 0,
            isOynandi = false
        )
    }

    /**
     * Grup turnuvasında tamamlanan aşamaya göre bir sonraki eleme turunu (Çeyrek Final, Yarı Final, Final)
     * otomatik olarak fikstüre ekler.
     */
    private fun elemeTurlariniGuncelle() {
        val gruplar = gruplarKaydi ?: emptyMap()
        if (gruplar.isEmpty() && !ligSonuElemeAktifMi) return
        while (true) {
            val yeniElemeMaclari = com.example.sahamatik_lig.util.ElemeMotoru.sonrakiElemeTurunuUret(
                gruplar = gruplar,
                mevcutMaclar = macListesi,
                dogrudanYariFinalTakimlari = elemeByeTakimlari.toSet()
            )
            if (yeniElemeMaclari.isEmpty()) break
            var eklendi = false
            for (yeniMac in yeniElemeMaclari) {
                val zatenVar = macListesi.any {
                    it.id == yeniMac.id || (it.hafta == yeniMac.hafta && it.takim1 == yeniMac.takim1 && it.takim2 == yeniMac.takim2)
                }
                if (!zatenVar) {
                    macListesi.add(yeniMac)
                    elemeMaciniKaydet(yeniMac)
                    eklendi = true
                }
            }
            if (!eklendi) break
        }
    }

    // ─── TAKIM SİLME ──────────────────────────────────────────────────────────

    fun takimSil(takimAdi: String) {
        takimlar.remove(takimAdi)
        macListesi.removeAll { it.takim1 == takimAdi || it.takim2 == takimAdi }
        puanDurumunuHesapla()
    }
}
