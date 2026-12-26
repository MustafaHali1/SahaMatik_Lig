package com.example.sahamatik_lig.util

import com.example.sahamatik_lig.model.Mac
import com.example.sahamatik_lig.model.TakimPuan

/**
 * Grup turnuvalarında grup aşaması tamamlandıktan sonra eleme turlarını
 * (Çeyrek Final, Yarı Final ve Final) otomatik olarak üreten saf Kotlin motoru.
 *
 * Kurallar:
 * - 2 gruplu ve toplam 4 takımlı turnuvalarda grup birincileri doğrudan Final oynar.
 * - 2 gruplu ve toplam 6+ takımlı turnuvalarda her gruptan ilk 2 takım (4 takım) Yarı Final oynar.
 * - 3 gruplu turnuvalarda her gruptan ilk 2 takım (6) + en iyi 2 grup üçüncüsü (2) = 8 takım Çeyrek Final oynar.
 * - 4 ve üzeri gruplu turnuvalarda en yakın eleme kotasına (8 veya 16 takım) göre ilk 2'ler ve gerekirse
 *   en iyi üçüncüler çapraz eşleşmeyle eleme ağacına alınır.
 */
object ElemeMotoru {

    const val HAFTA_CEYREK_FINAL = 10
    const val HAFTA_YARI_FINAL = 20
    const val HAFTA_FINAL = 30
    private const val ELEME_MAC_ID_BASLANGIC = 1000

    /**
     * Grup içi puan tablosunu hesaplayıp sıralanmış [TakimPuan] listesi döndürür.
     */
    fun grupSiralamasiniHesapla(
        grupTakimlari: List<String>,
        grupMaclari: List<Mac>
    ): List<TakimPuan> {
        val tablo = LinkedHashMap<String, TakimPuan>()
        for (takim in grupTakimlari) {
            tablo[takim] = TakimPuan(takimAdi = takim)
        }

        for (mac in grupMaclari) {
            if (!mac.isOynandi) continue
            val s1 = mac.skor1 ?: continue
            val s2 = mac.skor2 ?: continue
            val t1 = tablo[mac.takim1] ?: continue
            val t2 = tablo[mac.takim2] ?: continue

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

        return tablo.values.sortedWith(
            compareByDescending<TakimPuan> { it.puan }
                .thenByDescending { it.averaj }
                .thenByDescending { it.atilanGol }
                .thenBy { it.takimAdi }
        )
    }

    /**
     * 6 takımlı eleme için uygun 6 adayı sıralı biçimde döndürür.
     * İlk 2 sıradaki takımlar en iyi liderler/sıra sahipleri olarak varsayılan BYE adayıdır.
     */
    fun altiliElemeAdaylariniGetir(
        gruplar: Map<String, List<String>>?,
        siraliTablo: List<TakimPuan>,
        mevcutMaclar: List<Mac>
    ): List<String> {
        if (gruplar.isNullOrEmpty()) {
            return siraliTablo.take(6).map { it.takimAdi }
        }
        val grupMaclari = mevcutMaclar.filter { it.hafta < HAFTA_CEYREK_FINAL }
        val siraliGruplar = gruplar.entries.map { (_, takimlar) ->
            val sadeceBuGrupMaclari = grupMaclari.filter {
                takimlar.contains(it.takim1) && takimlar.contains(it.takim2)
            }
            grupSiralamasiniHesapla(takimlar, sadeceBuGrupMaclari)
        }
        if (siraliGruplar.size == 3) {
            val liderler = siraliGruplar.mapNotNull { it.getOrNull(0) }
                .sortedWith(
                    compareByDescending<TakimPuan> { it.puan }
                        .thenByDescending { it.averaj }
                        .thenByDescending { it.atilanGol }
                        .thenBy { it.takimAdi }
                )
                .map { it.takimAdi }
            val ikinciler = siraliGruplar.mapNotNull { it.getOrNull(1)?.takimAdi }
            return (liderler + ikinciler).distinct().take(6)
        }
        return siraliGruplar.flatten()
            .sortedWith(
                compareByDescending<TakimPuan> { it.puan }
                    .thenByDescending { it.averaj }
                    .thenByDescending { it.atilanGol }
                    .thenBy { it.takimAdi }
            )
            .map { it.takimAdi }
            .distinct()
            .take(6)
    }

    /**
     * Grup aşaması tamamlandığında organizatörün seçtiği eleme kotasına (2, 4, 6 veya 8 takım)
     * göre ilk eleme turu maçlarını üretir.
     *
     * @param hedefTurTakimSayisi Organizatörün seçtiği takım sayısı (2 = Final, 4 = Yarı Final, 6/8 = Çeyrek Final)
     * @param dogrudanYariFinalTakimlari 6 takımlı elemede organizatörün doğrudan Yarı Final'e çıkardığı 2 takım.
     */
    fun secilenElemeTurunuUret(
        gruplar: Map<String, List<String>>,
        mevcutMaclar: List<Mac>,
        hedefTurTakimSayisi: Int,
        dogrudanYariFinalTakimlari: Set<String> = emptySet()
    ): List<Mac> {
        val grupMaclari = mevcutMaclar.filter { it.hafta < HAFTA_CEYREK_FINAL }
        if (grupMaclari.isEmpty() || grupMaclari.any { !it.isOynandi }) {
            return emptyList()
        }

        val siraliGruplar = gruplar.entries.map { (grupAdi, takimlar) ->
            val sadeceBuGrupMaclari = grupMaclari.filter {
                takimlar.contains(it.takim1) && takimlar.contains(it.takim2)
            }
            grupAdi to grupSiralamasiniHesapla(takimlar, sadeceBuGrupMaclari)
        }

        val toplamTakim = gruplar.values.sumOf { it.size }
        if (siraliGruplar.size < 2 || toplamTakim < hedefTurTakimSayisi || hedefTurTakimSayisi < 2) {
            return emptyList()
        }

        // 6 takımlı elemede organizatörün seçtiği (veya varsayılan en iyi 2 lider) takım doğrudan Yarı Final'e (BYE) çıkar;
        // kalan 4 takım 2 Çeyrek Final maçı oynar.
        if (hedefTurTakimSayisi == 6) {
            val altiliAdaylar = altiliElemeAdaylariniGetir(gruplar, emptyList(), mevcutMaclar)
            val byeTakimlar = if (dogrudanYariFinalTakimlari.size == 2 &&
                dogrudanYariFinalTakimlari.all { altiliAdaylar.contains(it) }
            ) {
                dogrudanYariFinalTakimlari
            } else {
                altiliAdaylar.take(2).toSet()
            }
            val kalanDort = altiliAdaylar.filter { !byeTakimlar.contains(it) }
            if (kalanDort.size == 4 && byeTakimlar.size == 2) {
                val baslangicId = ELEME_MAC_ID_BASLANGIC + HAFTA_CEYREK_FINAL * 10
                return listOf(
                    Mac(
                        id = baslangicId + 1,
                        hafta = HAFTA_CEYREK_FINAL,
                        takim1 = kalanDort[0],
                        takim2 = kalanDort[2],
                        skor1 = null,
                        skor2 = null,
                        isOynandi = false
                    ),
                    Mac(
                        id = baslangicId + 2,
                        hafta = HAFTA_CEYREK_FINAL,
                        takim1 = kalanDort[1],
                        takim2 = kalanDort[3],
                        skor1 = null,
                        skor2 = null,
                        isOynandi = false
                    )
                )
            }
        }

        // Takımları tüm gruplardan EŞİT kotayla seç, ardından aynı gruptan takımların ilk turda karşılaşmamasını sağla
        val grupSayisi = siraliGruplar.size
        val herGruptanEsitKota = hedefTurTakimSayisi / grupSayisi
        val kalanEkKota = hedefTurTakimSayisi % grupSayisi

        val grupKademeleri = mutableListOf<List<TakimPuan>>() // kademe 0 = 1.ler, kademe 1 = 2.ler, ...
        val secilenSet = mutableSetOf<String>()
        val ekAdaylar = ArrayList<Pair<Int, TakimPuan>>() // (grupIndeks, takim)

        val maxKademe = (herGruptanEsitKota).coerceAtLeast(1)
        for (k in 0 until maxKademe) {
            val buKademe = ArrayList<TakimPuan>()
            for ((gIdx, pair) in siraliGruplar.withIndex()) {
                pair.second.getOrNull(k)?.let { t ->
                    buKademe.add(t)
                    secilenSet.add(t.takimAdi)
                }
            }
            grupKademeleri.add(buKademe)
        }

        for ((gIdx, pair) in siraliGruplar.withIndex()) {
            pair.second.getOrNull(herGruptanEsitKota)?.let { t ->
                if (!secilenSet.contains(t.takimAdi)) {
                    ekAdaylar.add(gIdx to t)
                }
            }
        }

        val ekSecilenler = if (kalanEkKota > 0) {
            ekAdaylar.sortedWith(
                compareByDescending<Pair<Int, TakimPuan>> { it.second.puan }
                    .thenByDescending { it.second.averaj }
                    .thenByDescending { it.second.atilanGol }
                    .thenBy { it.second.takimAdi }
            ).take(kalanEkKota).map { it.second.takimAdi }
        } else {
            emptyList()
        }

        // Çapraz eşleşme: 1.leri üst sıraya, 2.leri bir grup kaydırarak alt sıraya koy (A1 vs B2, B1 vs C2, C1 vs A2)
        val birinciler = siraliGruplar.mapNotNull { it.second.getOrNull(0)?.takimAdi }
        val ikinciler = if (herGruptanEsitKota >= 2) {
            val ham = siraliGruplar.mapNotNull { it.second.getOrNull(1)?.takimAdi }
            if (ham.size >= 2) ham.drop(1) + ham.first() else ham
        } else {
            emptyList()
        }

        val ustHavuz = (birinciler + ekSecilenler.take((birinciler.size - ikinciler.size).coerceAtLeast(0)))
        val altHavuz = (ikinciler + ekSecilenler.drop((birinciler.size - ikinciler.size).coerceAtLeast(0)))

        val eslesmeler = ArrayList<Pair<String, String>>()
        val toplamSecilen = (ustHavuz + altHavuz).distinct()
        if (toplamSecilen.size < 2) return emptyList()

        if (ustHavuz.size == altHavuz.size && ustHavuz.isNotEmpty()) {
            for (i in ustHavuz.indices) {
                eslesmeler.add(ustHavuz[i] to altHavuz[i])
            }
        } else {
            val yari = toplamSecilen.size / 2
            for (i in 0 until yari) {
                eslesmeler.add(toplamSecilen[i] to toplamSecilen[toplamSecilen.size - 1 - i])
            }
        }

        val turHaftasi = when {
            toplamSecilen.size <= 2 -> HAFTA_FINAL
            toplamSecilen.size == 4 -> HAFTA_YARI_FINAL
            else -> HAFTA_CEYREK_FINAL
        }

        val turMaclari = ArrayList<Mac>()
        val baslangicId = ELEME_MAC_ID_BASLANGIC + turHaftasi * 10
        for ((i, cift) in eslesmeler.withIndex()) {
            turMaclari.add(
                Mac(
                    id = baslangicId + i + 1,
                    hafta = turHaftasi,
                    takim1 = cift.first,
                    takim2 = cift.second,
                    skor1 = null,
                    skor2 = null,
                    isOynandi = false
                )
            )
        }
        return turMaclari
    }

    /**
     * Klasik lig sonunda organizatör eleme (play-off) açtıysa, sıralanmış puan tablosundan
     * seçilen takım sayısı (2, 4, 6 veya 8) kadar takımı alıp eleme eşleşmelerini üretir.
     */
    fun klasikLigdenElemeUret(
        siraliTablo: List<TakimPuan>,
        mevcutMaclar: List<Mac>,
        hedefTurTakimSayisi: Int,
        dogrudanYariFinalTakimlari: Set<String> = emptySet()
    ): List<Mac> {
        val ligMaclari = mevcutMaclar.filter { it.hafta < HAFTA_CEYREK_FINAL }
        if (ligMaclari.isEmpty() || ligMaclari.any { !it.isOynandi }) return emptyList()
        if (siraliTablo.size < hedefTurTakimSayisi || hedefTurTakimSayisi < 2) return emptyList()

        val secilenTakimlar = siraliTablo.take(hedefTurTakimSayisi).map { it.takimAdi }
        if (hedefTurTakimSayisi == 6) {
            val byeTakimlar = if (dogrudanYariFinalTakimlari.size == 2 &&
                dogrudanYariFinalTakimlari.all { secilenTakimlar.contains(it) }
            ) {
                dogrudanYariFinalTakimlari
            } else {
                secilenTakimlar.take(2).toSet()
            }
            val kalanDort = secilenTakimlar.filter { !byeTakimlar.contains(it) }
            val baslangicId = ELEME_MAC_ID_BASLANGIC + HAFTA_CEYREK_FINAL * 10
            return listOf(
                Mac(baslangicId + 1, HAFTA_CEYREK_FINAL, kalanDort[0], kalanDort[3], null, null, false),
                Mac(baslangicId + 2, HAFTA_CEYREK_FINAL, kalanDort[1], kalanDort[2], null, null, false)
            )
        }
        val turHaftasi = when {
            secilenTakimlar.size <= 2 -> HAFTA_FINAL
            secilenTakimlar.size == 4 -> HAFTA_YARI_FINAL
            else -> HAFTA_CEYREK_FINAL
        }
        val baslangicId = ELEME_MAC_ID_BASLANGIC + turHaftasi * 10
        val turMaclari = ArrayList<Mac>()
        val yari = secilenTakimlar.size / 2
        for (i in 0 until yari) {
            turMaclari.add(
                Mac(
                    id = baslangicId + i + 1,
                    hafta = turHaftasi,
                    takim1 = secilenTakimlar[i],
                    takim2 = secilenTakimlar[secilenTakimlar.size - 1 - i],
                    skor1 = null,
                    skor2 = null,
                    isOynandi = false
                )
            )
        }
        return turMaclari
    }

    /**
     * Organizatör eleme aşamasını başlattıktan sonra tamamlanan eleme turunun
     * kazananlarından bir sonraki eleme turunu üretir.
     */
    fun sonrakiElemeTurunuUret(
        gruplar: Map<String, List<String>>,
        mevcutMaclar: List<Mac>,
        dogrudanYariFinalTakimlari: Set<String> = emptySet()
    ): List<Mac> {
        val elemeMaclari = mevcutMaclar.filter { it.hafta >= HAFTA_CEYREK_FINAL }
        if (elemeMaclari.isEmpty()) {
            return emptyList()
        }

        val mevcutEnIleriHafta = elemeMaclari.maxOf { it.hafta }
        if (mevcutEnIleriHafta >= HAFTA_FINAL) return emptyList()

        val sonTurMaclari = elemeMaclari.filter { it.hafta == mevcutEnIleriHafta }
        if (sonTurMaclari.any { !it.isOynandi }) return emptyList()

        val kazananlar = sonTurMaclari.map { mac ->
            val s1 = mac.skor1 ?: 0
            val s2 = mac.skor2 ?: 0
            if (s2 > s1) mac.takim2 else mac.takim1
        }.toMutableList()

        // 6 takımlı Çeyrek Final (3 maç -> 3 kazanan) durumunda 4. yarı finalist en iyi kaybeden olarak tamamlanır
        if (kazananlar.size == 3 && sonTurMaclari.size == 3) {
            val enIyiKaybeden = sonTurMaclari.map { mac ->
                val s1 = mac.skor1 ?: 0
                val s2 = mac.skor2 ?: 0
                val kaybeden = if (s2 > s1) mac.takim1 else mac.takim2
                val fark = kotlin.math.abs(s1 - s2)
                val atilan = if (s2 > s1) s1 else s2
                Triple(kaybeden, fark, atilan)
            }.sortedWith(
                compareBy<Triple<String, Int, Int>> { it.second }
                    .thenByDescending { it.third }
            ).firstOrNull()?.first
            if (enIyiKaybeden != null && !kazananlar.contains(enIyiKaybeden)) {
                kazananlar.add(enIyiKaybeden)
            }
        }

        // 6 takımlı formatta 2 Çeyrek Final maçından 2 kazanan + doğrudan Yarı Final'e çıkan 2 takım (BYE) birleşir
        if (mevcutEnIleriHafta == HAFTA_CEYREK_FINAL && kazananlar.size == 2) {
            val ceyrekTakimlari = sonTurMaclari.flatMap { listOf(it.takim1, it.takim2) }.toSet()
            val byeTakimlar = if (dogrudanYariFinalTakimlari.size == 2 &&
                dogrudanYariFinalTakimlari.none { ceyrekTakimlari.contains(it) }
            ) {
                dogrudanYariFinalTakimlari.toList()
            } else if (gruplar.size == 3) {
                val grupMaclari = mevcutMaclar.filter { it.hafta < HAFTA_CEYREK_FINAL }
                gruplar.entries.mapNotNull { (_, takimlar) ->
                    val gMaclari = grupMaclari.filter { takimlar.contains(it.takim1) && takimlar.contains(it.takim2) }
                    grupSiralamasiniHesapla(takimlar, gMaclari).firstOrNull()
                }.filter { !ceyrekTakimlari.contains(it.takimAdi) }
                    .sortedWith(
                        compareByDescending<TakimPuan> { it.puan }
                            .thenByDescending { it.averaj }
                            .thenByDescending { it.atilanGol }
                            .thenBy { it.takimAdi }
                    )
                    .take(2)
                    .map { it.takimAdi }
            } else {
                emptyList()
            }

            if (byeTakimlar.size == 2) {
                val baslangicId = ELEME_MAC_ID_BASLANGIC + HAFTA_YARI_FINAL * 10
                return listOf(
                    Mac(
                        id = baslangicId + 1,
                        hafta = HAFTA_YARI_FINAL,
                        takim1 = byeTakimlar[0],
                        takim2 = kazananlar[0],
                        skor1 = null,
                        skor2 = null,
                        isOynandi = false
                    ),
                    Mac(
                        id = baslangicId + 2,
                        hafta = HAFTA_YARI_FINAL,
                        takim1 = byeTakimlar[1],
                        takim2 = kazananlar[1],
                        skor1 = null,
                        skor2 = null,
                        isOynandi = false
                    )
                )
            }
        }

        if (kazananlar.size < 2) return emptyList()

        val sonrakiHafta = when (kazananlar.size) {
            2 -> HAFTA_FINAL
            4 -> HAFTA_YARI_FINAL
            else -> mevcutEnIleriHafta + 10
        }

        val yeniMaclar = ArrayList<Mac>()
        val baslangicId = ELEME_MAC_ID_BASLANGIC + sonrakiHafta * 10
        var macSayaci = 1
        var i = 0
        while (i + 1 < kazananlar.size) {
            yeniMaclar.add(
                Mac(
                    id = baslangicId + macSayaci++,
                    hafta = sonrakiHafta,
                    takim1 = kazananlar[i],
                    takim2 = kazananlar[i + 1],
                    skor1 = null,
                    skor2 = null,
                    isOynandi = false
                )
            )
            i += 2
        }
        return yeniMaclar
    }
}
