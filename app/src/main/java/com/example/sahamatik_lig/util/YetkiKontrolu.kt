package com.example.sahamatik_lig.util

import android.content.Context
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Lig
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.model.Oyuncu

/**
 * Uygulama genelindeki organizasyon, takım, kadro ve maç yönetimi yetkilerini
 * tek bir merkezden denetleyen yardımcı sınıf.
 *
 * Güvenlik İlkesi (GEMINI.md):
 * - Kurucu bilgisi eksik (`null` veya boş) olduğunda varsayılan olarak yetki VERİLMEZ (`false`).
 * - Yetki doğrulaması hem cihaz kimliği (`olusturanId`) hem de oturum açmış kullanıcı adı
 *   (`olusturanKullaniciAdi`) üzerinden yapılır; böylece cihaz değişikliğinde kurucu yetkisi kaybolmaz.
 */
object YetkiKontrolu {

    /**
     * Kullanıcı adını `@` öneki olmadan, küçük harf ve boşluksuz biçimde standartlaştırır.
     */
    fun kullaniciAdiTemizle(kullaniciAdi: String): String {
        return kullaniciAdi.removePrefix("@").trim().lowercase()
    }

    /**
     * Verilen lig veya tekil maç organizasyonunun yöneticisi/kurucusu olup olmadığını kontrol eder.
     *
     * @param lig Kontrol edilecek lig nesnesi (`null` ise kesinlikle `false` döner)
     * @param mevcutCihazId Mevcut cihazın benzersiz kimliği
     * @param mevcutKullaniciAdi Mevcut oturumdaki oyuncunun `@kullaniciAdi` bilgisi
     */
    fun ligYoneticisiMi(
        lig: Lig?,
        mevcutCihazId: String,
        mevcutKullaniciAdi: String = "",
        mevcutUid: String = ""
    ): Boolean {
        if (lig == null) return false

        // En güçlü kontrol: Firebase Auth UID eşleşmesi
        if (lig.olusturanUid.isNotBlank() && mevcutUid.isNotBlank() && lig.olusturanUid == mevcutUid) {
            return true
        }

        val temizMevcutAd = kullaniciAdiTemizle(mevcutKullaniciAdi)
        val temizKurucuAd = kullaniciAdiTemizle(lig.olusturanKullaniciAdi)

        // İkinci kontrol: Hesap bazlı kurucu eşleşmesi (farklı cihazdan girişte de geçerlidir)
        if (temizKurucuAd.isNotEmpty() && temizMevcutAd.isNotEmpty() && temizKurucuAd == temizMevcutAd) {
            return true
        }

        // Üçüncü kontrol: Cihaz kimliği eşleşmesi (eski kayıtlarla geriye dönük uyumluluk)
        if (lig.olusturanId.isNotBlank() && mevcutCihazId.isNotBlank() && lig.olusturanId == mevcutCihazId) {
            return true
        }

        return false
    }

    /**
     * Android [Context] üzerinden aktif cihaz ID ve yerel oturum bilgisini okuyarak
     * [ligYoneticisiMi] kontrolünü gerçekleştirir.
     */
    fun ligYoneticisiMi(baglam: Context, lig: Lig?): Boolean {
        val cihazId = KadroRepository.cihazIdAl(baglam)
        val yerel = OturumDeposu.yerelOyuncuGetir(baglam)
        val kullaniciAdi = yerel?.username ?: ""
        val uid = yerel?.uid ?: ""
        return ligYoneticisiMi(lig, cihazId, kullaniciAdi, uid)
    }

    /**
     * Bir oyuncunun hedef oyuncu profilinin kendisine ait olup olmadığını kontrol eder.
     */
    fun kendiProfiliMi(hedefOyuncu: Oyuncu, mevcutKullaniciAdi: String): Boolean {
        val temizMevcut = kullaniciAdiTemizle(mevcutKullaniciAdi)
        val temizHedef = kullaniciAdiTemizle(hedefOyuncu.username)
        return temizMevcut.isNotEmpty() && temizHedef.isNotEmpty() && temizMevcut == temizHedef
    }

    /**
     * Takım kadrosundan bir oyuncuyu çıkarma yetkisini kontrol eder:
     * Yalnızca lig veya maçı oluşturan yönetici takımdan oyuncu çıkarabilir.
     */
    fun oyuncuyuTakimdanCikarabilirMi(
        lig: Lig?,
        hedefOyuncu: Oyuncu,
        mevcutCihazId: String,
        mevcutKullaniciAdi: String,
        mevcutUid: String = ""
    ): Boolean {
        return ligYoneticisiMi(lig, mevcutCihazId, mevcutKullaniciAdi, mevcutUid)
    }

    /**
     * Takıma yeni oyuncu ekleme yetkisini kontrol eder (yalnızca lig yöneticisi).
     */
    fun takimaOyuncuEkleyebilirMi(
        lig: Lig?,
        mevcutCihazId: String,
        mevcutKullaniciAdi: String,
        mevcutUid: String = ""
    ): Boolean {
        return ligYoneticisiMi(lig, mevcutCihazId, mevcutKullaniciAdi, mevcutUid)
    }

    /**
     * Puan tablosundan takım silme yetkisini kontrol eder (yalnızca lig yöneticisi).
     */
    fun takimSilebilirMi(
        lig: Lig?,
        mevcutCihazId: String,
        mevcutKullaniciAdi: String,
        mevcutUid: String = ""
    ): Boolean {
        return ligYoneticisiMi(lig, mevcutCihazId, mevcutKullaniciAdi, mevcutUid)
    }

    /**
     * Kullanıcının belirtilen role (`OYUNCU`, `HAKEM`, `SAHA_SAHIBI`, `ORGANIZATOR`)
     * sahip olup olmadığını denetler.
     */
    fun rolVarMi(oyuncu: Oyuncu?, arananRol: String): Boolean {
        if (oyuncu == null || arananRol.isBlank()) return false
        return oyuncu.roller.any { it.equals(arananRol.trim(), ignoreCase = true) }
    }
}
