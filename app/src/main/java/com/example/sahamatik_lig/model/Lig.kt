package com.example.sahamatik_lig.model

import java.io.Serializable

data class Lig(
    val id: Int = 0,
    val name: String = "",
    val takimsayisi: Int = 0,
    val takimlar: List<String> = emptyList(),
    val formatTipi: String = "KLASIK",
    val gruplarMap: Map<String, List<String>>? = null,
    val olusturulmaTarihi: Long = System.currentTimeMillis(),
    val olusturanId: String = "", // Kaptanın / kurucunun cihaz ID'si
    val olusturanKullaniciAdi: String = "", // Kurucunun @kullaniciAdi (cihaz değişse de yetkiyi korur)
    val ligId: String = "", // Benzersiz Firestore doküman kimliği
    val olusturanUid: String = "", // Firebase Auth kurucu UID'si (sunucu kuralı doğrulaması)
    val sehir: String = "", // Bölge taraması için il
    val ilce: String = "", // Bölge taraması için ilçe
    val elemeAktifMi: Boolean = false, // Klasik lig sonunda eleme turu (play-off) açılsın mı?
    val elemeByeTakimlari: List<String> = emptyList() // 6 takımlı elemede doğrudan Yarı Final'e çıkan 2 takım
) : Serializable
