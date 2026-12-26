package com.example.sahamatik_lig.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Şifre üretimi, güvenlik kuralı doğrulaması ve kriptografik özetleme (hashing) işlemlerini yönetir.
 *
 * Güvenlik Kuralı (GEMINI.md):
 * - Şifreler asla düz metin olarak saklanmaz; her şifre benzersiz 16 baytlık rastgele tuz (salt)
 *   ve 65.536 iterasyonlu PBKDF2WithHmacSHA256 algoritması ile tek yönlü özetlenir.
 * - Doğrulama sırasında zamanlama saldırılarını (timing attack) önlemek için sabit zamanlı
 *   karşılaştırma (`MessageDigest.isEqual`) kullanılır.
 */
object SifreYoneticisi {

    private const val KUCUK_HARFLER = "abcdefghijkmnopqrstuvwxyz"
    private const val BUYUK_HARFLER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val RAKAMLAR = "0123456789"
    private const val OZEL_KARAKTERLER = "!@#$%&*._-+?"
    private const val TUM_HAVUZ = KUCUK_HARFLER + BUYUK_HARFLER + RAKAMLAR + OZEL_KARAKTERLER

    private const val OZET_ONEKI = "PBKDF2_SHA256"
    private const val OZET_ALGORITMASI = "PBKDF2WithHmacSHA256"
    private const val ITERASYON_SAYISI = 65536
    private const val ANAHTAR_BIT_UZUNLUGU = 256
    private const val TUZ_BAYT_UZUNLUGU = 16

    private val guvenliRastgele = SecureRandom()

    /**
     * Şifre kural kontrolü sonucunu ve kullanıcıya gösterilecek açıklamayı taşır.
     */
    data class SifreDogrulamaSonucu(
        val gecerliMi: Boolean,
        val mesaj: String
    )

    /**
     * Şifre değiştirme formunda oluşabilecek doğrulama durumlarını temsil eder.
     * Android `Context`'inden bağımsız saf Kotlin olarak birim testlerinde doğrulanır.
     */
    enum class SifreDegisimDurumu {
        GECERLI,
        MEVCUT_SIFRE_BOS,
        MEVCUT_SIFRE_HATALI,
        YENI_SIFRE_KURALLARA_UYMADIGI_ICIN_GECERSIZ,
        YENI_SIFRE_TEKRARI_UYUSMUYOR,
        YENI_SIFRE_MEVCUTLA_AYNI
    }

    /**
     * Şifre değiştirme formundaki 3 alanı (`mevcutSifre`, `yeniSifre`, `yeniSifreTekrar`)
     * ve opsiyonel olarak veritabanındaki kayıtlı şifre özetini (`kayitliSifreOzeti`) tek
     * noktadan denetler.
     */
    fun sifreDegisiminiDenetle(
        mevcutSifre: String,
        yeniSifre: String,
        yeniSifreTekrar: String,
        kayitliSifreOzeti: String? = null
    ): SifreDegisimDurumu {
        if (mevcutSifre.isEmpty()) return SifreDegisimDurumu.MEVCUT_SIFRE_BOS
        if (!sifreDogrula(yeniSifre).gecerliMi) {
            return SifreDegisimDurumu.YENI_SIFRE_KURALLARA_UYMADIGI_ICIN_GECERSIZ
        }
        if (yeniSifre != yeniSifreTekrar) return SifreDegisimDurumu.YENI_SIFRE_TEKRARI_UYUSMUYOR
        if (yeniSifre == mevcutSifre) return SifreDegisimDurumu.YENI_SIFRE_MEVCUTLA_AYNI
        if (kayitliSifreOzeti != null && !sifreEslesiyorMu(mevcutSifre, kayitliSifreOzeti)) {
            return SifreDegisimDurumu.MEVCUT_SIFRE_HATALI
        }
        return SifreDegisimDurumu.GECERLI
    }

    /**
     * Girilen şifrenin güvenlik kurallarına uygunluğunu denetler:
     * 1) En az 8 karakter
     * 2) En az 1 küçük harf (a-z)
     * 3) En az 1 büyük harf (A-Z)
     * 4) En az 1 rakam (0-9)
     * 5) En az 1 özel karakter
     */
    fun sifreDogrula(sifre: String): SifreDogrulamaSonucu {
        if (sifre.isEmpty()) {
            return SifreDogrulamaSonucu(
                gecerliMi = false,
                mesaj = "En az 8 karakter, büyük/küçük harf, rakam ve özel karakter (!@#_ vb.) içermelidir."
            )
        }

        val eksikler = mutableListOf<String>()

        if (sifre.length < 8) {
            eksikler.add("en az 8 karakter (${sifre.length}/8)")
        }
        if (!sifre.any { it.isLowerCase() }) {
            eksikler.add("1 küçük harf")
        }
        if (!sifre.any { it.isUpperCase() }) {
            eksikler.add("1 büyük harf")
        }
        if (!sifre.any { it.isDigit() }) {
            eksikler.add("1 rakam")
        }
        if (!sifre.any { !it.isLetterOrDigit() && !it.isWhitespace() }) {
            eksikler.add("1 özel karakter (!@#_ vb.)")
        }

        return if (eksikler.isEmpty()) {
            SifreDogrulamaSonucu(
                gecerliMi = true,
                mesaj = "Şifre tüm güvenlik kurallarına uygun."
            )
        } else {
            SifreDogrulamaSonucu(
                gecerliMi = false,
                mesaj = "Eksik: " + eksikler.joinToString(", ")
            )
        }
    }

    /**
     * Verilen metnin zaten PBKDF2 ile özetlenmiş bir değer olup olmadığını kontrol eder.
     * Eski düz metin şifrelerle yeni özetlenmiş şifreleri ayırt etmek için kullanılır.
     */
    fun ozetlenmisMi(deger: String): Boolean {
        return deger.startsWith("$OZET_ONEKI$") && deger.split("$").size == 4
    }

    /**
     * Düz metin şifreyi rastgele 16 baytlık tuz (salt) kullanarak PBKDF2WithHmacSHA256 ile özetler.
     * Çıktı formatı: `PBKDF2_SHA256$<iterasyon>$<tuzHex>$<ozetHex>`
     * (Android API 24+ ve saf JVM testleriyle tam uyumluluk için hex kodlama kullanılır.)
     */
    fun sifreOzetle(duzSifre: String): String {
        // Her kullanıcı/şifre için benzersiz tuz üretilir (rainbow table saldırılarını engeller)
        val tuz = ByteArray(TUZ_BAYT_UZUNLUGU)
        guvenliRastgele.nextBytes(tuz)

        val ozet = pbkdf2Hesapla(duzSifre.toCharArray(), tuz, ITERASYON_SAYISI)
        return "$OZET_ONEKI$$ITERASYON_SAYISI$${baytleriHexeCevir(tuz)}$${baytleriHexeCevir(ozet)}"
    }

    /**
     * Kullanıcının girdiği düz metin şifrenin, veritabanında saklanan özet (veya eski düz metin)
     * ile eşleşip eşleşmediğini doğrular.
     */
    fun sifreEslesiyorMu(girilenSifre: String, kayitliDeger: String): Boolean {
        if (girilenSifre.isEmpty() || kayitliDeger.isEmpty()) return false

        // Eski sürümden kalma düz metin kayıtlar için geriye dönük uyumluluk
        if (!ozetlenmisMi(kayitliDeger)) {
            return girilenSifre == kayitliDeger
        }

        val parcalar = kayitliDeger.split("$")
        if (parcalar.size != 4) return false

        val iterasyon = parcalar[1].toIntOrNull() ?: return false
        val tuz = hexiBaytlereCevir(parcalar[2]) ?: return false
        val beklenenOzet = hexiBaytlereCevir(parcalar[3]) ?: return false

        val hesaplananOzet = pbkdf2Hesapla(girilenSifre.toCharArray(), tuz, iterasyon)
        // Zamanlama saldırılarını önlemek için sabit zamanlı bayt karşılaştırması yapılır
        return MessageDigest.isEqual(hesaplananOzet, beklenenOzet)
    }

    /**
     * Bayt dizisini küçük harfli onaltılık (hex) metne dönüştürür.
     */
    private fun baytleriHexeCevir(baytlar: ByteArray): String {
        return baytlar.joinToString("") { "%02x".format(it) }
    }

    /**
     * Onaltılık (hex) metni bayt dizisine dönüştürür; geçersizse null döner.
     */
    private fun hexiBaytlereCevir(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { indeks ->
                hex.substring(indeks * 2, indeks * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    /**
     * PBKDF2WithHmacSHA256 anahtar türetme fonksiyonunu çalıştırır.
     */
    private fun pbkdf2Hesapla(sifre: CharArray, tuz: ByteArray, iterasyon: Int): ByteArray {
        val spec = PBEKeySpec(sifre, tuz, iterasyon, ANAHTAR_BIT_UZUNLUGU)
        return try {
            val fabrika = SecretKeyFactory.getInstance(OZET_ALGORITMASI)
            fabrika.generateSecret(spec).encoded
        } finally {
            // Hassas karakter dizisi bellekten temizlenir
            spec.clearPassword()
        }
    }

    /**
     * Tam 8 karakter uzunluğunda, en az 1 küçük harf, 1 büyük harf, 1 rakam ve
     * 1 özel karakter içeren rastgele şifre üretir.
     */
    fun rastgeleSifreUret(): String {
        val karakterler = mutableListOf<Char>()

        karakterler.add(KUCUK_HARFLER[guvenliRastgele.nextInt(KUCUK_HARFLER.length)])
        karakterler.add(BUYUK_HARFLER[guvenliRastgele.nextInt(BUYUK_HARFLER.length)])
        karakterler.add(RAKAMLAR[guvenliRastgele.nextInt(RAKAMLAR.length)])
        karakterler.add(OZEL_KARAKTERLER[guvenliRastgele.nextInt(OZEL_KARAKTERLER.length)])

        repeat(4) {
            karakterler.add(TUM_HAVUZ[guvenliRastgele.nextInt(TUM_HAVUZ.length)])
        }

        karakterler.shuffle(guvenliRastgele)
        return karakterler.joinToString("")
    }

    /**
     * Kullanıcının tek dokunuşla seçebilmesi için belirtilen adette benzersiz 8 karakterli
     * rastgele şifre önerisi üretir.
     */
    fun rastgeleSifreOnerileriUret(adet: Int = 3): List<String> {
        val set = linkedSetOf<String>()
        while (set.size < adet) {
            set.add(rastgeleSifreUret())
        }
        return set.toList()
    }
}
