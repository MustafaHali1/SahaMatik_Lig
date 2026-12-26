package com.example.sahamatik_lig.model

import android.content.Context
import com.google.firebase.firestore.ListenerRegistration

/**
 * Geriye dönük uyumluluk için korunan ince yönlendirici (Facade) sınıfı.
 *
 * Tüm iş yükü tek sorumluluklu depolara ayrılmıştır:
 * - [LigDeposu]: Lig ve takım CRUD, canlı dinleme, davet linki ve ligden ayrılma
 * - [TakimKadroDeposu]: Takım kadrosu işlemleri ve kontenjan kontrolleri
 * - [MacDeposu]: Maç sonuçları ve oyuncu lig/maç istatistikleri
 * - [KimlikDeposu]: Oyuncu profilleri, şifre/giriş ve kariyer güncellemeleri
 * - [OturumDeposu]: Cihaz içi oturum tercihleri
 */
object KadroRepository {

    /**
     * Bulut hesabının varlık durumunu temsil eder.
     * Ağ hatası ile hesabın gerçekten silinmiş olması birbirinden ayrılır.
     */
    sealed class HesapDurumSonucu {
        data class Aktif(val oyuncu: Oyuncu) : HesapDurumSonucu()
        object Silinmis : HesapDurumSonucu()
        object AgHatasi : HesapDurumSonucu()
    }

    // ─── TAKIM & LİG (LigDeposu) ──────────────────────────────────────────────

    fun takimOlustur(ligAdi: String, takimAdi: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        LigDeposu.takimOlustur(ligAdi, takimAdi, onSuccess, onError)

    fun takimSil(ligAdi: String, takimAdi: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        LigDeposu.takimSil(ligAdi, takimAdi, onSuccess, onError)

    fun takimLogosuGuncelle(
        ligAdi: String,
        takimAdi: String,
        logoKey: String,
        guncellenenVeri: Map<String, Any>,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) = LigDeposu.takimLogosuGuncelle(ligAdi, takimAdi, guncellenenVeri, onSuccess, onError)

    fun ligKaydet(lig: Lig, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        LigDeposu.ligKaydet(lig, onSuccess, onError)

    fun ligleriCanliDinle(onUpdate: (List<Lig>) -> Unit, onError: (Exception) -> Unit): ListenerRegistration =
        LigDeposu.ligleriCanliDinle(onUpdate, onError)

    fun ligGetir(ligAdi: String, onResult: (Lig?) -> Unit) =
        LigDeposu.ligGetir(ligAdi, onResult)

    fun elemeByeTakimlariKaydet(ligAdi: String, byeTakimlar: List<String>) =
        LigDeposu.elemeByeTakimlariKaydet(ligAdi, byeTakimlar)

    fun ligSil(ligAdi: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        LigDeposu.ligSil(ligAdi, onSuccess, onError)

    fun davetLinkiPaylas(context: Context, ligAdi: String, takimAdi: String) =
        LigDeposu.davetLinkiPaylas(context, ligAdi, takimAdi)

    fun ayrilinanLigiKaydet(context: Context, ligAdi: String) =
        LigDeposu.ayrilinanLigiKaydet(context, ligAdi)

    fun ayrilinanLigMi(context: Context, ligAdi: String): Boolean =
        LigDeposu.ayrilinanLigMi(context, ligAdi)

    fun ligdenAyril(context: Context, ligAdi: String, username: String, onSuccess: () -> Unit, onError: (Exception) -> Unit) =
        LigDeposu.ligdenAyril(context, ligAdi, username, onSuccess, onError)

    fun kullanicininLigleriniFiltrele(context: Context, ligler: List<Lig>, onResult: (List<Lig>) -> Unit) =
        LigDeposu.kullanicininLigleriniFiltrele(context, ligler, onResult)

    // ─── TAKIM KADROSU (TakimKadroDeposu) ─────────────────────────────────────

    fun oyuncuEkle(oyuncu: Oyuncu, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        TakimKadroDeposu.oyuncuEkle(oyuncu, onSuccess, onError)

    fun oyuncuGuncelle(
        ligAdi: String,
        takimAdi: String,
        oyuncuId: String,
        guncellenenVeri: Map<String, Any>,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) = TakimKadroDeposu.oyuncuGuncelle(ligAdi, takimAdi, oyuncuId, guncellenenVeri, onSuccess, onError)

    fun oyuncuSil(ligAdi: String, takimAdi: String, oyuncuId: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        TakimKadroDeposu.oyuncuSil(ligAdi, takimAdi, oyuncuId, onSuccess, onError)

    fun takimOyunculariniCanliDinle(
        ligAdi: String,
        takimAdi: String,
        onUpdate: (List<Oyuncu>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = TakimKadroDeposu.takimOyunculariniCanliDinle(ligAdi, takimAdi, onUpdate, onError)

    fun takimOyunculariniGetir(ligAdi: String, takimAdi: String, onResult: (List<Oyuncu>) -> Unit) =
        TakimKadroDeposu.takimOyunculariniGetir(ligAdi, takimAdi, onResult)

    fun ligdekiTumOyuncular(ligAdi: String, onSonuc: (Map<String, List<Oyuncu>>) -> Unit) =
        TakimKadroDeposu.ligdekiTumOyuncular(ligAdi, onSonuc)

    fun takimaOyuncuEkleKontrollu(
        ligAdi: String,
        takimAdi: String,
        oyuncu: Oyuncu,
        maxKontenjan: Int = 10,
        onSuccess: () -> Unit,
        onLimitDolu: () -> Unit,
        onError: (Exception) -> Unit
    ) = TakimKadroDeposu.takimaOyuncuEkleKontrollu(ligAdi, takimAdi, oyuncu, maxKontenjan, onSuccess, onLimitDolu, onError)

    // ─── MAÇ SONUÇLARI & İSTATİSTİK (MacDeposu) ───────────────────────────────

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
    ) = MacDeposu.macKaydet(ligAdi, macId, takim1, takim2, hafta, skor1, skor2, olaylar, oyuncuIstatistikleri, macinAdamiUsername, macBitirildiMi, kariyereIslendiMi, isOynandi, onSuccess, onError)

    fun macSonuclariYukle(ligAdi: String, onResult: (List<MacSonucu>) -> Unit, onError: (Exception) -> Unit = {}) =
        MacDeposu.macSonuclariYukle(ligAdi, onResult, onError)

    fun oyuncununLigIstatistigi(
        ligAdi: String,
        username: String,
        isim: String,
        onResult: (gol: Int, asist: Int, yedigiGol: Int, ortRating: Double?) -> Unit
    ) = MacDeposu.oyuncununLigIstatistigi(ligAdi, username, isim, onResult)

    fun oyuncununMacIstatistigi(
        macKayitMetni: String,
        username: String,
        isim: String,
        onResult: (gol: Int, asist: Int, yedigiGol: Int, macRating: Double?, isMotm: Boolean) -> Unit
    ) = MacDeposu.oyuncununMacIstatistigi(macKayitMetni, username, isim, onResult)

    fun oyuncununLigTamIstatistigi(
        ligAdi: String,
        username: String,
        isim: String,
        onResult: (MacDeposu.OyuncuOrgIstatistik) -> Unit
    ) = MacDeposu.oyuncununLigTamIstatistigi(ligAdi, username, isim, onResult)

    fun oyuncununMacTamIstatistigi(
        macKayitMetni: String,
        username: String,
        isim: String,
        onResult: (MacDeposu.OyuncuOrgIstatistik) -> Unit
    ) = MacDeposu.oyuncununMacTamIstatistigi(macKayitMetni, username, isim, onResult)

    fun oyuncununOynadigiOrganizasyonlariTara(
        username: String,
        isim: String,
        onResult: (ligler: List<String>, tekilMaclar: List<String>) -> Unit
    ) = MacDeposu.oyuncununOynadigiOrganizasyonlariTara(username, isim, onResult)

    // ─── KİMLİK, KARİYER & YEREL OTURUM (KimlikDeposu & OturumDeposu) ─────────

    fun cihazIdAl(context: Context): String = KimlikDeposu.cihazIdAl(context)

    fun oyuncuProfiliKaydet(oyuncu: Oyuncu, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        KimlikDeposu.oyuncuProfiliKaydet(oyuncu, onSuccess, onError)

    fun oyuncuProfiliGetir(username: String, onResult: (Oyuncu?) -> Unit) =
        KimlikDeposu.oyuncuProfiliGetir(username, onResult)

    fun oyuncuProfilFotoGuncelle(username: String, fotoUri: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        KimlikDeposu.oyuncuProfilFotoGuncelle(username, fotoUri, onSuccess, onError)

    fun oyuncuKariyerDeltaGuncelle(
        username: String,
        yeniMacMi: Boolean,
        golFarki: Int,
        asistFarki: Int = 0,
        sariFarki: Int,
        kirmiziFarki: Int,
        yedigiGolFarki: Int = 0,
        macBilgisi: String = "",
        organizasyonAdi: String = "",
        formatTipi: String = ""
    ) = KimlikDeposu.oyuncuKariyerDeltaGuncelle(username, yeniMacMi, golFarki, asistFarki, sariFarki, kirmiziFarki, yedigiGolFarki, macBilgisi, organizasyonAdi, formatTipi)

    fun oyuncuProfiliniDuzelt(
        username: String,
        netMac: Int? = null,
        netGol: Int? = null,
        netAsist: Int? = null,
        netSari: Int? = null,
        netKirmizi: Int? = null,
        netYedigiGol: Int? = null,
        onSuccess: () -> Unit = {}
    ) = KimlikDeposu.oyuncuProfiliniDuzelt(username, netMac, netGol, netAsist, netSari, netKirmizi, netYedigiGol, onSuccess)

    fun yerelProfilVarMi(context: Context): Boolean = OturumDeposu.oturumVarMi(context)

    fun yerelProfilKaydet(
        context: Context,
        username: String,
        isim: String,
        mevki: String,
        formaNo: Int,
        profilFotoUri: String = "",
        sifre: String = ""
    ) {
        val sifreTanimli = sifre.isNotEmpty() || OturumDeposu.sifreTanimliMi(context)
        OturumDeposu.oturumKaydet(context, username, isim, mevki, formaNo, profilFotoUri, sifreTanimli)
    }

    fun yerelProfilTemizle(context: Context) = OturumDeposu.oturumTemizle(context)

    fun yerelProfilGetir(context: Context): Oyuncu? = OturumDeposu.yerelOyuncuGetir(context)

    fun hesapDurumunuDogrula(username: String, onSonuc: (HesapDurumSonucu) -> Unit) =
        KimlikDeposu.hesapDurumunuDogrula(username, onSonuc)

    fun oyuncuSifreGuncelle(username: String, yeniSifre: String, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) =
        KimlikDeposu.oyuncuSifreGuncelle(username, yeniSifre, onSuccess, onError)

    fun mevcutHesabaGirisYap(
        username: String,
        girilenSifre: String,
        onSuccess: (oyuncu: Oyuncu, yeniSifreTanimlandiMi: Boolean) -> Unit,
        onError: (String) -> Unit
    ) = KimlikDeposu.mevcutHesabaGirisYap(username, girilenSifre, onSuccess, onError)

    fun usernameMusaitMi(username: String, onResult: (Boolean) -> Unit) =
        KimlikDeposu.usernameMusaitMi(username, onResult)

    fun usernameOnerileriUret(baseUsername: String, onResult: (List<String>) -> Unit) =
        KimlikDeposu.usernameOnerileriUret(baseUsername, onResult)

    fun oyuncuAra(query: String, onResult: (List<Oyuncu>) -> Unit) =
        KimlikDeposu.oyuncuAra(query, onResult)

    fun oyuncuyaOrganizasyonEkle(username: String, organizasyonAdi: String, formatTipi: String) =
        KimlikDeposu.oyuncuyaOrganizasyonEkle(username, organizasyonAdi, formatTipi)
}
