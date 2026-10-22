package com.example.sahamatik_lig.util

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Halı Saha Oyuncu Reyting Motoru (Rating Engine)
 *
 * Kurallar:
 * 1. Taban: 6.0 (Sadece süre alan oyuncular)
 * 2. Gol: Forvet +1.0, Orta Saha +1.3, Defans/Kaleci +1.8, Hat-trick +0.5
 * 3. Asist: +0.7
 * 4. Takım Sonucu: Galibiyet +0.4, Beraberlik +0.2, Mağlubiyet 0.0
 * 5. Savunma (Kaleci & Defans): 0 gol yeme +1.0 (Orta saha +0.3), 1-2 gol yeme +0.4, 3+ gol yeme her gol -0.3 (en fazla -1.5)
 * 6. Kartlar: Sarı -0.5, Kırmızı -2.0 (Çift sarıda sarı silinir, sadece kırmızı -2.0)
 * 7. Sınır: 4.0 - 10.0 arası (Clamp)
 */
object RatingEngine {

    data class OyuncuDetay(
        val key: String,
        val isim: String,
        val mevki: String,
        val gol: Int,
        val asist: Int,
        val sari: Int,
        val kirmizi: Int,
        val takimKazandiMi: Boolean
    )

    /**
     * Tek bir oyuncunun maç reytingini hesaplar.
     * Oyuna girmediyse null döner.
     */
    fun puanHesapla(
        mevki: String,
        gol: Int,
        asist: Int,
        sari: Int,
        kirmizi: Int,
        takimYedigiGol: Int,
        takimSkor: Int,
        karsiSkor: Int,
        oyunaGirdiMi: Boolean
    ): Double? {
        if (!oyunaGirdiMi) return null

        var puan = 6.0
        val normMevki = mevki.trim().lowercase()
        val isKaleci = normMevki == "kaleci"
        val isDefans = normMevki == "defans"
        val isOrtaSaha = normMevki.contains("orta") || normMevki == "ortasaha"

        // 1. Gol Katkısı
        val golPuani = when {
            isKaleci || isDefans -> gol * 1.8
            isOrtaSaha -> gol * 1.3
            else -> gol * 1.0 // Forvet veya varsayılan
        }
        puan += golPuani

        // Hat-trick bonusu (3 ve üzeri golde tek seferlik +0.5)
        if (gol >= 3) {
            puan += 0.5
        }

        // 2. Asist Katkısı
        puan += asist * 0.7

        // 3. Takım Sonucu
        if (takimSkor > karsiSkor) {
            puan += 0.4 // Galibiyet
        } else if (takimSkor == karsiSkor) {
            puan += 0.2 // Beraberlik
        }
        // Mağlubiyette 0.0

        // 4. Savunma & Gol Yeme Dengesi
        if (isKaleci || isDefans) {
            when {
                takimYedigiGol == 0 -> puan += 1.0
                takimYedigiGol in 1..2 -> puan += 0.4
                takimYedigiGol >= 3 -> {
                    // 3. golden itibaren her gol için -0.3, tavan ceza -1.5
                    val ekstraYenilen = takimYedigiGol - 2
                    val ceza = min(1.5, ekstraYenilen * 0.3)
                    puan -= ceza
                }
            }
        } else if (isOrtaSaha && takimYedigiGol == 0) {
            puan += 0.3 // Orta sahaya gol yememe bonusu
        }

        // 5. Disiplin Cezaları
        if (kirmizi > 0) {
            // Doğrudan veya çift sarıdan kırmızı: sadece -2.0 ceza kesilir
            puan -= 2.0
        } else if (sari > 0) {
            puan -= (sari * 0.5)
        }

        // 6. Clamp ve Tek Ondalığa Yuvarlama (4.0 - 10.0)
        val clamped = max(4.0, min(10.0, puan))
        return (clamped * 10.0).roundToInt() / 10.0
    }

    /**
     * İki takımdaki tüm oyuncuları değerlendirip Maçın Adamı (MOTM) olan oyuncunun key'ini döner.
     */
    fun macinAdaminiSec(
        oyuncuPuanlari: Map<String, Double>,
        detaylar: Map<String, OyuncuDetay>
    ): String? {
        if (oyuncuPuanlari.isEmpty()) return null

        val sirali = oyuncuPuanlari.entries.sortedWith(
            compareByDescending<Map.Entry<String, Double>> { it.value } // 1. En yüksek puan
                .thenByDescending { detaylar[it.key]?.takimKazandiMi == true } // 2. Kazanan takım
                .thenBy { (detaylar[it.key]?.kirmizi ?: 0) + (detaylar[it.key]?.sari ?: 0) } // 3. En az kart
                .thenByDescending { (detaylar[it.key]?.gol ?: 0) + (detaylar[it.key]?.asist ?: 0) } // 4. G+A
                .thenBy { it.key } // 5. Alfabetik
        )

        return sirali.firstOrNull()?.key
    }

    /**
     * Puana göre arka plan renk kodunu döner.
     */
    fun getRenk(puan: Double): Int {
        return when {
            puan >= 9.0 -> 0xFFD4AF37.toInt() // Altın Sarısı (#D4AF37)
            puan >= 7.5 -> 0xFF1E8449.toInt() // Canlı Yeşil (#1E8449)
            puan >= 6.5 -> 0xFF2874A6.toInt() // Mavi / İyi (#2874A6)
            puan >= 5.0 -> 0xFFD35400.toInt() // Turuncu (#D35400)
            else -> 0xFFC0392B.toInt()        // Kırmızı (#C0392B)
        }
    }

    /**
     * Bir ligdeki tüm maç puanlarının ortalamasını tek ondalıklı olarak döner.
     */
    fun ligOrtalamasiHesapla(puanlar: List<Double>): Double? {
        if (puanlar.isEmpty()) return null
        val ort = puanlar.average()
        return (ort * 10.0).roundToInt() / 10.0
    }

    fun formatPuan(puan: Double): String {
        return String.format(java.util.Locale.US, "%.1f", puan)
    }
}
