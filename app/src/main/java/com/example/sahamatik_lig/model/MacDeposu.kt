package com.example.sahamatik_lig.model

import com.example.sahamatik_lig.util.RatingEngine
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Maç sonuçlarının kaydedilmesi, yüklenmesi ve oyuncunun lig/maç bazlı
 * istatistiklerinin hesaplanmasından sorumlu tek sorumluluklu depo sınıfı.
 */
object MacDeposu {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private fun guvenliDokumanAdi(ad: String): String = ad.trim().replace("/", "-")

    /**
     * Maç sonucunu `mac_<macId>` doküman kimliğiyle Firestore'a yazar;
     * aynı maç tekrar kaydedildiğinde üzerine yazar.
     */
    fun macKaydet(
        ligAdi: String,
        macId: Int,
        takim1: String,
        takim2: String,
        hafta: Int,
        skor1: Int,
        skor2: Int,
        olaylar: List<Map<String, Any>> = emptyList(),
        oyuncuIstatistikleri: Map<String, Map<String, Int>> = emptyMap(),
        macinAdamiUsername: String = "",
        macBitirildiMi: Boolean = false,
        kariyereIslendiMi: Boolean = false,
        isOynandi: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val macData = mapOf(
            "macId" to macId,
            "takim1" to takim1,
            "takim2" to takim2,
            "skor1" to skor1,
            "skor2" to skor2,
            "hafta" to hafta,
            "isOynandi" to isOynandi,
            "olaylar" to olaylar,
            "oyuncuIstatistikleri" to oyuncuIstatistikleri,
            "macinAdamiUsername" to macinAdamiUsername,
            "macBitirildiMi" to macBitirildiMi,
            "kariyereIslendiMi" to kariyereIslendiMi
        )

        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("macSonuclari")
            .document("mac_$macId")
            .set(macData)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Belirtilen ligin tüm maç sonuçlarını Firestore'dan yükler.
     */
    fun macSonuclariYukle(
        ligAdi: String,
        onResult: (List<MacSonucu>) -> Unit,
        onError: (Exception) -> Unit = {}
    ) {
        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("macSonuclari")
            .get()
            .addOnSuccessListener { snapshot ->
                val sonuclar = snapshot.documents.mapNotNull { doc ->
                    try {
                        val macId = (doc.getLong("macId") ?: 0L).toInt()
                        val takim1 = doc.getString("takim1") ?: return@mapNotNull null
                        val takim2 = doc.getString("takim2") ?: return@mapNotNull null
                        val skor1 = (doc.getLong("skor1") ?: 0L).toInt()
                        val skor2 = (doc.getLong("skor2") ?: 0L).toInt()
                        val hafta = (doc.getLong("hafta") ?: 0L).toInt()
                        val isOynandi = doc.getBoolean("isOynandi") ?: false
                        val macBitirildiMi = doc.getBoolean("macBitirildiMi") ?: false
                        val macinAdamiUsername = doc.getString("macinAdamiUsername") ?: ""
                        // Eski kayıtlarda kariyereIslendiMi alanı hiç yoksa ve isOynandi=true ise eski sistemde tamamlanmış sayılır
                        val kariyereIslendiMi = doc.getBoolean("kariyereIslendiMi") ?: isOynandi

                        @Suppress("UNCHECKED_CAST")
                        val olaylar = (doc.get("olaylar") as? List<Map<String, Any>>) ?: emptyList()

                        @Suppress("UNCHECKED_CAST")
                        val oyuncuStatsRaw = (doc.get("oyuncuIstatistikleri") as? Map<String, Map<String, Long>>) ?: emptyMap()

                        MacSonucu(
                            macId = macId,
                            takim1 = takim1,
                            takim2 = takim2,
                            skor1 = skor1,
                            skor2 = skor2,
                            hafta = hafta,
                            isOynandi = isOynandi,
                            olaylar = olaylar,
                            oyuncuIstatistikleri = oyuncuStatsRaw,
                            macinAdamiUsername = macinAdamiUsername,
                            macBitirildiMi = macBitirildiMi,
                            kariyereIslendiMi = kariyereIslendiMi
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                onResult(sonuclar)
            }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Oyuncunun belirli bir ligdeki toplam gol, asist, yediği gol ve ortalama reytingini hesaplar.
     */
    fun oyuncununLigIstatistigi(
        ligAdi: String,
        username: String,
        isim: String,
        onResult: (gol: Int, asist: Int, yedigiGol: Int, ortRating: Double?) -> Unit
    ) {
        val cleanU = username.removePrefix("@").lowercase().trim()
        TakimKadroDeposu.ligdekiTumOyuncular(ligAdi) { map ->
            var gol = 0
            var asist = 0
            var yedigiGol = 0
            var oyuncuTakimi: String? = null
            var oyuncuMevki = "Forvet"
            var isKaleci = false

            for ((tAdi, oyuncular) in map) {
                for (o in oyuncular) {
                    val oUser = o.username.removePrefix("@").lowercase().trim()
                    if ((cleanU.isNotEmpty() && oUser == cleanU) || (isim.isNotEmpty() && o.isim.equals(isim, ignoreCase = true))) {
                        gol += o.gol
                        asist += o.asist
                        yedigiGol += o.yedigiGol
                        oyuncuTakimi = tAdi
                        oyuncuMevki = o.mevki
                        if (o.mevki.trim().equals("Kaleci", ignoreCase = true)) {
                            isKaleci = true
                        }
                    }
                }
            }

            val takimdakiKaleciSayisi = if (oyuncuTakimi != null) {
                map[oyuncuTakimi]?.count { it.mevki.trim().equals("Kaleci", ignoreCase = true) } ?: 1
            } else 1

            macSonuclariYukle(ligAdi, onResult = { maclar ->
                var gercekTakimYedigi = 0
                val ligPuanlari = mutableListOf<Double>()

                for (m in maclar) {
                    if (!m.isOynandi) continue
                    val t1Mi = oyuncuTakimi != null && m.takim1.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                    val t2Mi = oyuncuTakimi != null && m.takim2.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                    if (t1Mi) gercekTakimYedigi += m.skor2
                    else if (t2Mi) gercekTakimYedigi += m.skor1

                    for ((key, stats) in m.oyuncuIstatistikleri) {
                        val cleanKey = key.removePrefix("@").lowercase().trim()
                        val eslesiyor = cleanKey == cleanU ||
                            cleanKey.startsWith("${cleanU}_") ||
                            (isim.isNotEmpty() && cleanKey.startsWith("${isim.lowercase().trim()}_")) ||
                            (isim.isNotEmpty() && cleanKey == isim.lowercase().trim())
                        if (!eslesiyor) continue

                        val kayitliRating = (stats["rating"] ?: 0L).toInt()
                        if (kayitliRating > 0) {
                            ligPuanlari.add(kayitliRating / 10.0)
                        } else {
                            val mGol = (stats["gol"] ?: 0L).toInt()
                            val mAsist = (stats["asist"] ?: 0L).toInt()
                            val mSari = (stats["sari"] ?: 0L).toInt()
                            val mKirmizi = (stats["kirmizi"] ?: 0L).toInt()
                            val isYedekVal = (stats["isYedek"] ?: 0L).toInt()
                            val oyunaGirdiVal = (stats["oyunaGirdi"] ?: -1L).toInt()
                            val oyunaGirdiMi = if (oyunaGirdiVal != -1) {
                                oyunaGirdiVal == 1
                            } else {
                                isYedekVal == 0 || mGol > 0 || mAsist > 0 || mSari > 0 || mKirmizi > 0
                            }
                            val tSkor = if (t1Mi) m.skor1 else if (t2Mi) m.skor2 else 0
                            val kSkor = if (t1Mi) m.skor2 else if (t2Mi) m.skor1 else 0
                            RatingEngine.puanHesapla(
                                mevki = oyuncuMevki,
                                gol = mGol,
                                asist = mAsist,
                                sari = mSari,
                                kirmizi = mKirmizi,
                                takimYedigiGol = kSkor,
                                takimSkor = tSkor,
                                karsiSkor = kSkor,
                                oyunaGirdiMi = oyunaGirdiMi
                            )?.let { ligPuanlari.add(it) }
                        }
                        break
                    }
                }

                if (isKaleci && takimdakiKaleciSayisi <= 1 && gercekTakimYedigi > yedigiGol) {
                    yedigiGol = gercekTakimYedigi
                }

                val ortRating = RatingEngine.ligOrtalamasiHesapla(ligPuanlari)
                onResult(gol, asist, yedigiGol, ortRating)
            }, onError = {
                onResult(gol, asist, yedigiGol, null)
            })
        }
    }

    /**
     * Oyuncunun tekil bir maçtaki istatistiklerini, reytingini ve Maçın Adamı durumunu getirir.
     */
    fun oyuncununMacIstatistigi(
        macKayitMetni: String,
        username: String,
        isim: String,
        onResult: (gol: Int, asist: Int, yedigiGol: Int, macRating: Double?, isMotm: Boolean) -> Unit
    ) {
        val cleanU = username.removePrefix("@").lowercase().trim()
        val orgAdi = if (macKayitMetni.contains("(")) macKayitMetni.substringBefore("(").trim() else macKayitMetni.trim()
        val safeOrg = guvenliDokumanAdi(orgAdi)
        if (safeOrg.isEmpty()) {
            onResult(0, 0, 0, null, false)
            return
        }

        TakimKadroDeposu.ligdekiTumOyuncular(orgAdi) { takimMap ->
            var oyuncuTakimi: String? = null
            var oyuncuMevki = "Forvet"
            var isKaleci = false
            for ((tAdi, oyuncular) in takimMap) {
                for (o in oyuncular) {
                    val oUser = o.username.removePrefix("@").lowercase().trim()
                    if ((cleanU.isNotEmpty() && oUser == cleanU) || (isim.isNotEmpty() && o.isim.equals(isim, ignoreCase = true))) {
                        oyuncuTakimi = tAdi
                        oyuncuMevki = o.mevki
                        if (o.mevki.trim().equals("Kaleci", ignoreCase = true)) {
                            isKaleci = true
                        }
                    }
                }
            }
            val takimdakiKaleciSayisi = if (oyuncuTakimi != null) {
                takimMap[oyuncuTakimi]?.count { it.mevki.trim().equals("Kaleci", ignoreCase = true) } ?: 1
            } else 1

            db.collection("ligler").document(safeOrg).collection("macSonuclari").get()
                .addOnSuccessListener { snap ->
                    var gol = 0
                    var asist = 0
                    var yedigiGol = 0
                    var sonRating: Double? = null
                    var isMotm = false

                    for (doc in snap.documents) {
                        val takim1 = doc.getString("takim1") ?: ""
                        val takim2 = doc.getString("takim2") ?: ""
                        val skor1 = (doc.getLong("skor1") ?: 0L).toInt()
                        val skor2 = (doc.getLong("skor2") ?: 0L).toInt()
                        val motmDoc = (doc.getString("macinAdamiUsername") ?: "").removePrefix("@").lowercase().trim()

                        val t1Mi = oyuncuTakimi != null && takim1.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                        val t2Mi = oyuncuTakimi != null && takim2.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                        val tSkor = if (t1Mi) skor1 else if (t2Mi) skor2 else 0
                        val kSkor = if (t1Mi) skor2 else if (t2Mi) skor1 else 0

                        @Suppress("UNCHECKED_CAST")
                        val istatistikler = doc.get("oyuncuIstatistikleri") as? Map<String, Map<String, Any>> ?: emptyMap()
                        var docYedigi = 0
                        for ((key, stats) in istatistikler) {
                            val cleanKey = key.removePrefix("@").lowercase().trim()
                            val eslesiyor = cleanKey == cleanU ||
                                cleanKey.startsWith("${cleanU}_") ||
                                (isim.isNotEmpty() && cleanKey.startsWith("${isim.lowercase().trim()}_")) ||
                                (isim.isNotEmpty() && cleanKey == isim.lowercase().trim())
                            if (!eslesiyor) continue

                            val mGol = (stats["gol"] as? Long ?: (stats["gol"] as? Int)?.toLong() ?: 0L).toInt()
                            val mAsist = (stats["asist"] as? Long ?: (stats["asist"] as? Int)?.toLong() ?: 0L).toInt()
                            val mSari = (stats["sari"] as? Long ?: (stats["sari"] as? Int)?.toLong() ?: 0L).toInt()
                            val mKirmizi = (stats["kirmizi"] as? Long ?: (stats["kirmizi"] as? Int)?.toLong() ?: 0L).toInt()
                            docYedigi = (stats["yedigiGol"] as? Long ?: (stats["yedigiGol"] as? Int)?.toLong() ?: 0L).toInt()

                            gol += mGol
                            asist += mAsist

                            val kayitliRating = (stats["rating"] as? Long ?: (stats["rating"] as? Int)?.toLong() ?: 0L).toInt()
                            if (kayitliRating > 0) {
                                sonRating = kayitliRating / 10.0
                            } else {
                                val isYedekVal = (stats["isYedek"] as? Long ?: (stats["isYedek"] as? Int)?.toLong() ?: 0L).toInt()
                                val oyunaGirdiVal = (stats["oyunaGirdi"] as? Long ?: (stats["oyunaGirdi"] as? Int)?.toLong() ?: -1L).toInt()
                                val oyunaGirdiMi = if (oyunaGirdiVal != -1) {
                                    oyunaGirdiVal == 1
                                } else {
                                    isYedekVal == 0 || mGol > 0 || mAsist > 0 || mSari > 0 || mKirmizi > 0
                                }
                                sonRating = RatingEngine.puanHesapla(
                                    mevki = oyuncuMevki,
                                    gol = mGol,
                                    asist = mAsist,
                                    sari = mSari,
                                    kirmizi = mKirmizi,
                                    takimYedigiGol = kSkor,
                                    takimSkor = tSkor,
                                    karsiSkor = kSkor,
                                    oyunaGirdiMi = oyunaGirdiMi
                                )
                            }

                            if (motmDoc.isNotEmpty() && (motmDoc == cleanKey || motmDoc == cleanU)) {
                                isMotm = true
                            }
                            break
                        }

                        if (isKaleci && oyuncuTakimi != null && takimdakiKaleciSayisi <= 1) {
                            val karsiSkor = when {
                                t1Mi -> skor2
                                t2Mi -> skor1
                                else -> docYedigi
                            }
                            if (karsiSkor > docYedigi) docYedigi = karsiSkor
                        }
                        yedigiGol += docYedigi
                    }
                    onResult(gol, asist, yedigiGol, sonRating, isMotm)
                }
                .addOnFailureListener { onResult(0, 0, 0, null, false) }
        }
    }

    /**
     * Bir lig veya tekil maç organizasyonundan hesaplanan tam oyuncu istatistik özeti.
     */
    data class OyuncuOrgIstatistik(
        val macSayisi: Int = 0,
        val gol: Int = 0,
        val asist: Int = 0,
        val sari: Int = 0,
        val kirmizi: Int = 0,
        val yedigiGol: Int = 0,
        val puan: Double? = null,
        val macinAdamiMi: Boolean = false
    )

    private fun anahtarNormallestir(deger: String): String {
        return deger.removePrefix("@").lowercase().trim()
            .replace(Regex("[^a-z0-9çğıöşü]+"), "_")
            .trim('_')
    }

    private fun eslesenOyuncuIstatistigiBul(
        istatistikler: Map<String, Map<String, Any>>,
        cleanU: String,
        isim: String
    ): Map<String, Any>? {
        val normU = anahtarNormallestir(cleanU)
        val normIsim = anahtarNormallestir(isim)
        for ((key, stats) in istatistikler) {
            val normKey = anahtarNormallestir(key)
            val eslesiyor = (normU.isNotEmpty() && (normKey == normU || normKey.startsWith("${normU}_"))) ||
                (normIsim.isNotEmpty() && (normKey == normIsim || normKey.startsWith("${normIsim}_")))
            if (eslesiyor) return stats
        }
        return null
    }

    private fun statInt(stats: Map<String, Any>, alan: String): Int {
        val v = stats[alan] ?: return 0
        return when (v) {
            is Long -> v.toInt()
            is Int -> v
            is Number -> v.toInt()
            else -> 0
        }
    }

    /**
     * Oyuncunun belirli bir ligdeki oynanmış/bitirilmiş tüm maçlardan gelen
     * maç sayısı, gol, asist, sarı, kırmızı, yediği gol ve ortalama reytingini hesaplar.
     */
    fun oyuncununLigTamIstatistigi(
        ligAdi: String,
        username: String,
        isim: String,
        onResult: (OyuncuOrgIstatistik) -> Unit
    ) {
        val cleanU = username.removePrefix("@").lowercase().trim()
        TakimKadroDeposu.ligdekiTumOyuncular(ligAdi) { map ->
            var kadroGol = 0
            var kadroAsist = 0
            var kadroSari = 0
            var kadroKirmizi = 0
            var kadroYedigi = 0
            var oyuncuTakimi: String? = null
            var oyuncuMevki = "Forvet"
            var isKaleci = false

            for ((tAdi, oyuncular) in map) {
                for (o in oyuncular) {
                    val oUser = o.username.removePrefix("@").lowercase().trim()
                    if ((cleanU.isNotEmpty() && oUser == cleanU) || (isim.isNotEmpty() && o.isim.equals(isim, ignoreCase = true))) {
                        kadroGol += o.gol
                        kadroAsist += o.asist
                        kadroSari += o.sari
                        kadroKirmizi += o.kirmizi
                        kadroYedigi += o.yedigiGol
                        oyuncuTakimi = tAdi
                        oyuncuMevki = o.mevki
                        if (o.mevki.trim().equals("Kaleci", ignoreCase = true)) {
                            isKaleci = true
                        }
                    }
                }
            }

            val takimdakiKaleciSayisi = if (oyuncuTakimi != null) {
                map[oyuncuTakimi]?.count { it.mevki.trim().equals("Kaleci", ignoreCase = true) } ?: 1
            } else 1

            macSonuclariYukle(ligAdi, onResult = { maclar ->
                var macSayisi = 0
                var macGolToplam = 0
                var macAsistToplam = 0
                var macSariToplam = 0
                var macKirmiziToplam = 0
                var macYedigiToplam = 0
                var gercekTakimYedigi = 0
                val ligPuanlari = mutableListOf<Double>()

                for (m in maclar) {
                    val kesinIslenmis = m.kariyereIslendiMi || m.macBitirildiMi || m.macinAdamiUsername.isNotEmpty()
                    if (!m.isOynandi || !kesinIslenmis) continue

                    val t1Mi = oyuncuTakimi != null && m.takim1.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                    val t2Mi = oyuncuTakimi != null && m.takim2.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                    if (t1Mi) gercekTakimYedigi += m.skor2
                    else if (t2Mi) gercekTakimYedigi += m.skor1

                    val eslesen = eslesenOyuncuIstatistigiBul(m.oyuncuIstatistikleri, cleanU, isim)
                    if (eslesen != null) {
                        macSayisi++
                        val mGol = statInt(eslesen, "gol")
                        val mAsist = statInt(eslesen, "asist")
                        val mSari = statInt(eslesen, "sari")
                        val mKirmizi = statInt(eslesen, "kirmizi")
                        val mYedigi = statInt(eslesen, "yedigiGol")

                        macGolToplam += mGol
                        macAsistToplam += mAsist
                        macSariToplam += mSari
                        macKirmiziToplam += mKirmizi
                        macYedigiToplam += mYedigi

                        val kayitliRating = statInt(eslesen, "rating")
                        if (kayitliRating > 0) {
                            ligPuanlari.add(kayitliRating / 10.0)
                        } else {
                            val isYedekVal = statInt(eslesen, "isYedek")
                            val oyunaGirdiVal = eslesen["oyunaGirdi"]?.let { statInt(eslesen, "oyunaGirdi") } ?: -1
                            val oyunaGirdiMi = if (oyunaGirdiVal != -1) {
                                oyunaGirdiVal == 1
                            } else {
                                isYedekVal == 0 || mGol > 0 || mAsist > 0 || mSari > 0 || mKirmizi > 0
                            }
                            val tSkor = if (t1Mi) m.skor1 else if (t2Mi) m.skor2 else 0
                            val kSkor = if (t1Mi) m.skor2 else if (t2Mi) m.skor1 else 0
                            RatingEngine.puanHesapla(
                                mevki = oyuncuMevki,
                                gol = mGol,
                                asist = mAsist,
                                sari = mSari,
                                kirmizi = mKirmizi,
                                takimYedigiGol = kSkor,
                                takimSkor = tSkor,
                                karsiSkor = kSkor,
                                oyunaGirdiMi = oyunaGirdiMi
                            )?.let { ligPuanlari.add(it) }
                        }
                    } else if (t1Mi || t2Mi) {
                        macSayisi++
                    }
                }

                val sonucGol = if (macSayisi > 0) macGolToplam else kadroGol
                val sonucAsist = if (macSayisi > 0) macAsistToplam else kadroAsist
                val sonucSari = if (macSayisi > 0) macSariToplam else kadroSari
                val sonucKirmizi = if (macSayisi > 0) macKirmiziToplam else kadroKirmizi
                var sonucYedigi = if (macSayisi > 0) macYedigiToplam else kadroYedigi
                if (isKaleci && takimdakiKaleciSayisi <= 1 && gercekTakimYedigi > sonucYedigi) {
                    sonucYedigi = gercekTakimYedigi
                }

                onResult(
                    OyuncuOrgIstatistik(
                        macSayisi = macSayisi,
                        gol = sonucGol,
                        asist = sonucAsist,
                        sari = sonucSari,
                        kirmizi = sonucKirmizi,
                        yedigiGol = sonucYedigi,
                        puan = RatingEngine.ligOrtalamasiHesapla(ligPuanlari)
                    )
                )
            }, onError = {
                onResult(
                    OyuncuOrgIstatistik(
                        macSayisi = 0,
                        gol = kadroGol,
                        asist = kadroAsist,
                        sari = kadroSari,
                        kirmizi = kadroKirmizi,
                        yedigiGol = kadroYedigi,
                        puan = null
                    )
                )
            })
        }
    }

    /**
     * Oyuncunun tekil bir maçtaki tam istatistiklerini (maç sayısı, gol, asist, sarı, kırmızı,
     * yediği gol, reyting ve Maçın Adamı) getirir.
     */
    fun oyuncununMacTamIstatistigi(
        macKayitMetni: String,
        username: String,
        isim: String,
        onResult: (OyuncuOrgIstatistik) -> Unit
    ) {
        val cleanU = username.removePrefix("@").lowercase().trim()
        val orgAdi = if (macKayitMetni.contains("(")) macKayitMetni.substringBefore("(").trim() else macKayitMetni.trim()
        val safeOrg = guvenliDokumanAdi(orgAdi)
        if (safeOrg.isEmpty()) {
            onResult(OyuncuOrgIstatistik())
            return
        }

        TakimKadroDeposu.ligdekiTumOyuncular(orgAdi) { takimMap ->
            var oyuncuTakimi: String? = null
            var oyuncuMevki = "Forvet"
            var isKaleci = false
            for ((tAdi, oyuncular) in takimMap) {
                for (o in oyuncular) {
                    val oUser = o.username.removePrefix("@").lowercase().trim()
                    if ((cleanU.isNotEmpty() && oUser == cleanU) || (isim.isNotEmpty() && o.isim.equals(isim, ignoreCase = true))) {
                        oyuncuTakimi = tAdi
                        oyuncuMevki = o.mevki
                        if (o.mevki.trim().equals("Kaleci", ignoreCase = true)) {
                            isKaleci = true
                        }
                    }
                }
            }
            val takimdakiKaleciSayisi = if (oyuncuTakimi != null) {
                takimMap[oyuncuTakimi]?.count { it.mevki.trim().equals("Kaleci", ignoreCase = true) } ?: 1
            } else 1

            db.collection("ligler").document(safeOrg).collection("macSonuclari").get()
                .addOnSuccessListener { snap ->
                    var macSayisi = 0
                    var gol = 0
                    var asist = 0
                    var sari = 0
                    var kirmizi = 0
                    var yedigiGol = 0
                    var sonRating: Double? = null
                    var isMotm = false

                    for (doc in snap.documents) {
                        val isOynandi = doc.getBoolean("isOynandi") ?: false
                        val macBitirildiMi = doc.getBoolean("macBitirildiMi") ?: false
                        val motmDoc = (doc.getString("macinAdamiUsername") ?: "").removePrefix("@").lowercase().trim()
                        val kariyereIslendiMi = doc.getBoolean("kariyereIslendiMi") ?: isOynandi
                        if (!isOynandi || !kariyereIslendiMi) continue

                        val takim1 = doc.getString("takim1") ?: ""
                        val takim2 = doc.getString("takim2") ?: ""
                        val skor1 = (doc.getLong("skor1") ?: 0L).toInt()
                        val skor2 = (doc.getLong("skor2") ?: 0L).toInt()

                        val t1Mi = oyuncuTakimi != null && takim1.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                        val t2Mi = oyuncuTakimi != null && takim2.trim().equals(oyuncuTakimi.trim(), ignoreCase = true)
                        val tSkor = if (t1Mi) skor1 else if (t2Mi) skor2 else 0
                        val kSkor = if (t1Mi) skor2 else if (t2Mi) skor1 else 0

                        @Suppress("UNCHECKED_CAST")
                        val istatistikler = doc.get("oyuncuIstatistikleri") as? Map<String, Map<String, Any>> ?: emptyMap()
                        val eslesen = eslesenOyuncuIstatistigiBul(istatistikler, cleanU, isim)
                        var docYedigi = 0
                        if (eslesen != null) {
                            macSayisi++
                            val mGol = statInt(eslesen, "gol")
                            val mAsist = statInt(eslesen, "asist")
                            val mSari = statInt(eslesen, "sari")
                            val mKirmizi = statInt(eslesen, "kirmizi")
                            docYedigi = statInt(eslesen, "yedigiGol")

                            gol += mGol
                            asist += mAsist
                            sari += mSari
                            kirmizi += mKirmizi

                            val kayitliRating = statInt(eslesen, "rating")
                            if (kayitliRating > 0) {
                                sonRating = kayitliRating / 10.0
                            } else {
                                val isYedekVal = statInt(eslesen, "isYedek")
                                val oyunaGirdiVal = eslesen["oyunaGirdi"]?.let { statInt(eslesen, "oyunaGirdi") } ?: -1
                                val oyunaGirdiMi = if (oyunaGirdiVal != -1) {
                                    oyunaGirdiVal == 1
                                } else {
                                    isYedekVal == 0 || mGol > 0 || mAsist > 0 || mSari > 0 || mKirmizi > 0
                                }
                                sonRating = RatingEngine.puanHesapla(
                                    mevki = oyuncuMevki,
                                    gol = mGol,
                                    asist = mAsist,
                                    sari = mSari,
                                    kirmizi = mKirmizi,
                                    takimYedigiGol = kSkor,
                                    takimSkor = tSkor,
                                    karsiSkor = kSkor,
                                    oyunaGirdiMi = oyunaGirdiMi
                                )
                            }

                            if (motmDoc.isNotEmpty() && (motmDoc == cleanU || motmDoc == isim.lowercase().trim())) {
                                isMotm = true
                            }
                        } else if (t1Mi || t2Mi) {
                            macSayisi++
                        }

                        if (isKaleci && oyuncuTakimi != null && takimdakiKaleciSayisi <= 1) {
                            val karsiSkor = when {
                                t1Mi -> skor2
                                t2Mi -> skor1
                                else -> docYedigi
                            }
                            if (karsiSkor > docYedigi) docYedigi = karsiSkor
                        }
                        yedigiGol += docYedigi
                    }

                    onResult(
                        OyuncuOrgIstatistik(
                            macSayisi = macSayisi,
                            gol = gol,
                            asist = asist,
                            sari = sari,
                            kirmizi = kirmizi,
                            yedigiGol = yedigiGol,
                            puan = sonRating,
                            macinAdamiMi = isMotm
                        )
                    )
                }
                .addOnFailureListener { onResult(OyuncuOrgIstatistik()) }
        }
    }

    /**
     * Firestore'daki tüm lig ve tekil maç sonuçlarını tarayarak oyuncunun gerçekte
     * oynadığı/bitirdiği tüm organizasyonları (eksik yazılmış olanlar dahil) bulur.
     */
    fun oyuncununOynadigiOrganizasyonlariTara(
        username: String,
        isim: String,
        onResult: (ligler: List<String>, tekilMaclar: List<String>) -> Unit
    ) {
        val cleanU = username.removePrefix("@").lowercase().trim()
        if (cleanU.isEmpty() && isim.isBlank()) {
            onResult(emptyList(), emptyList())
            return
        }

        db.collection("ligler").get()
            .addOnSuccessListener { ligSnap ->
                if (ligSnap.isEmpty) {
                    onResult(emptyList(), emptyList())
                    return@addOnSuccessListener
                }
                val bulunanLigler = mutableListOf<String>()
                val bulunanMaclar = mutableListOf<String>()
                val toplam = ligSnap.size()
                var tamamlanan = 0

                for (ligDoc in ligSnap.documents) {
                    val ligAdi = ligDoc.getString("name") ?: ligDoc.id
                    val formatTipi = ligDoc.getString("formatTipi") ?: "KLASIK"
                    ligDoc.reference.collection("macSonuclari").get()
                        .addOnSuccessListener { macSnap ->
                            var ligdeOynadi = false
                            for (macDoc in macSnap.documents) {
                                val isOynandi = macDoc.getBoolean("isOynandi") ?: false
                                val macBitirildiMi = macDoc.getBoolean("macBitirildiMi") ?: false
                                val motm = macDoc.getString("macinAdamiUsername") ?: ""
                                val kariyereIslendiMi = macDoc.getBoolean("kariyereIslendiMi") ?: isOynandi
                                if (!isOynandi || !kariyereIslendiMi) continue

                                @Suppress("UNCHECKED_CAST")
                                val istatistikler = macDoc.get("oyuncuIstatistikleri") as? Map<String, Map<String, Any>> ?: emptyMap()
                                if (eslesenOyuncuIstatistigiBul(istatistikler, cleanU, isim) != null) {
                                    if (formatTipi == "TEKIL_MAC") {
                                        val t1 = macDoc.getString("takim1") ?: ""
                                        val t2 = macDoc.getString("takim2") ?: ""
                                        val s1 = (macDoc.getLong("skor1") ?: 0L).toInt()
                                        val s2 = (macDoc.getLong("skor2") ?: 0L).toInt()
                                        val etiket = if (t1.isNotEmpty() && t2.isNotEmpty()) "$ligAdi ($t1 $s1 - $s2 $t2)" else ligAdi
                                        synchronized(bulunanMaclar) { bulunanMaclar.add(etiket) }
                                    } else {
                                        ligdeOynadi = true
                                    }
                                }
                            }
                            if (ligdeOynadi) {
                                synchronized(bulunanLigler) { bulunanLigler.add(ligAdi) }
                            }
                        }
                        .addOnCompleteListener {
                            tamamlanan++
                            if (tamamlanan >= toplam) {
                                onResult(bulunanLigler.distinct(), bulunanMaclar.distinct())
                            }
                        }
                }
            }
            .addOnFailureListener { onResult(emptyList(), emptyList()) }
    }
}
