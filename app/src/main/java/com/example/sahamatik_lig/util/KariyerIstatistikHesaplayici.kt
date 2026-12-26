package com.example.sahamatik_lig.util

import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Oyuncu

/**
 * Kariyer İstatistik Hesaplayıcı
 * 
 * Formül:
 *   Kariyere Yansıyacak Fark = Maçtaki Güncel Değer - Daha Önceki Kayıtta Eklenmiş Değer
 *   Yeni Kariyer Toplamı = Eski Kariyer + Kariyere Yansıyacak Fark
 * 
 * Bu sınıf tüm maç olaylarını (gol, asist, sarı kart, kırmızı kart, kalecinin yediği gol)
 * tek bir standart fark formülü üzerinden hatasız yönetir.
 */
object KariyerIstatistikHesaplayici {

    data class IstatistikDelta(
        val golFarki: Int,
        val asistFarki: Int,
        val sariFarki: Int,
        val kirmiziFarki: Int,
        val yedigiGolFarki: Int
    ) {
        val sifirMi: Boolean
            get() = golFarki == 0 && asistFarki == 0 && sariFarki == 0 && kirmiziFarki == 0 && yedigiGolFarki == 0
    }

    /**
     * Güncel maçtaki değerler ile önceki kayıttaki değerler arasındaki net farkı hesaplar.
     */
    fun farkHesapla(guncelOyuncu: Oyuncu, oncekiStats: Map<String, Int>?): IstatistikDelta {
        val eskiGol = oncekiStats?.get("gol") ?: 0
        val eskiAsist = oncekiStats?.get("asist") ?: 0
        val eskiSari = oncekiStats?.get("sari") ?: 0
        val eskiKirmizi = oncekiStats?.get("kirmizi") ?: 0
        val eskiYedigiGol = oncekiStats?.get("yedigiGol") ?: 0

        return IstatistikDelta(
            golFarki = guncelOyuncu.gol - eskiGol,
            asistFarki = guncelOyuncu.asist - eskiAsist,
            sariFarki = guncelOyuncu.sari - eskiSari,
            kirmiziFarki = guncelOyuncu.kirmizi - eskiKirmizi,
            yedigiGolFarki = guncelOyuncu.yedigiGol - eskiYedigiGol
        )
    }

    /**
     * Hesaplanan net farkları tek seferde oyuncunun ana kariyer profiline (Firestore) işler.
     * Değişiklik yoksa (delta = 0 ve yeni maç değilse) boşuna Firestore çağrısı yapmaz.
     */
    fun farklariKariyereIsle(
        oyuncu: Oyuncu,
        oncekiStats: Map<String, Int>?,
        yeniMacMi: Boolean,
        macBilgisi: String,
        organizasyonAdi: String,
        formatTipi: String
    ) {
        val delta = farkHesapla(oyuncu, oncekiStats)
        if (delta.sifirMi && !yeniMacMi) return

        val targetUsername = if (oyuncu.username.isNotBlank()) oyuncu.username else oyuncu.isim
        KadroRepository.oyuncuKariyerDeltaGuncelle(
            username = targetUsername,
            yeniMacMi = yeniMacMi,
            golFarki = delta.golFarki,
            asistFarki = delta.asistFarki,
            sariFarki = delta.sariFarki,
            kirmiziFarki = delta.kirmiziFarki,
            yedigiGolFarki = delta.yedigiGolFarki,
            macBilgisi = macBilgisi,
            organizasyonAdi = organizasyonAdi,
            formatTipi = formatTipi
        )
    }
}
