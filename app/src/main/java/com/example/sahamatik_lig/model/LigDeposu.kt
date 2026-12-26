package com.example.sahamatik_lig.model

import android.content.Context
import android.content.Intent
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.net.URLEncoder

/**
 * Lig, turnuva ve takım düzeyindeki Firestore işlemlerini (ekleme, silme,
 * canlı dinleme, davet linki ve ligden ayrılma) yöneten tek sorumluluklu depo sınıfı.
 */
object LigDeposu {

    private val db by lazy { FirebaseFirestore.getInstance() }

    /**
     * Firestore doküman kimliklerinde `/` karakterinin alt koleksiyon yolu olarak
     * algılanmasını önlemek için güvenli doküman adına dönüştürür.
     */
    private fun guvenliDokumanAdi(ad: String): String = ad.trim().replace("/", "-")

    // ─── TAKIM İŞLEMLERİ ──────────────────────────────────────────────────────

    /**
     * Belirtilen lig altında yeni bir takım dokümanı oluşturur.
     */
    fun takimOlustur(
        ligAdi: String,
        takimAdi: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val takimRef = db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))

        val takimData = mapOf(
            "takimAdi" to takimAdi.trim(),
            "ligAdi" to ligAdi.trim()
        )
        takimRef.set(takimData)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Bir takımı ve altındaki tüm oyuncu dokümanlarını Firestore'dan siler.
     */
    fun takimSil(
        ligAdi: String,
        takimAdi: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val takimRef = db.collection("ligler").document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar").document(guvenliDokumanAdi(takimAdi))

        takimRef.collection("oyuncular").get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    doc.reference.delete()
                }
                takimRef.delete()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onError(e) }
            }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Takım logosu veya meta alanlarını Firestore üzerinde günceller.
     */
    fun takimLogosuGuncelle(
        ligAdi: String,
        takimAdi: String,
        guncellenenVeri: Map<String, Any>,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))
            .update(guncellenenVeri)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    // ─── LİG / TURNUVA İŞLEMLERİ ──────────────────────────────────────────────

    /**
     * Lig veya tekil maç organizasyonunu tüm alanlarıyla Firestore'a kaydeder.
     */
    fun ligKaydet(lig: Lig, onSuccess: () -> Unit = {}, onError: (Exception) -> Unit = {}) {
        val hedefId = lig.ligId.ifBlank { guvenliDokumanAdi(lig.name) }
        // takimlar listesi açıkça kaydedilir; aksi halde uygulama yeniden açıldığında liste boş gelir
        val ligData = mapOf(
            "ligId" to hedefId,
            "name" to lig.name,
            "takimsayisi" to lig.takimsayisi,
            "formatTipi" to lig.formatTipi,
            "takimlar" to lig.takimlar,
            "gruplarMap" to (lig.gruplarMap ?: emptyMap<String, List<String>>()),
            "olusturulmaTarihi" to lig.olusturulmaTarihi,
            "olusturanId" to lig.olusturanId,
            "olusturanKullaniciAdi" to lig.olusturanKullaniciAdi,
            "olusturanUid" to lig.olusturanUid,
            "sehir" to lig.sehir,
            "ilce" to lig.ilce,
            "elemeAktifMi" to lig.elemeAktifMi,
            "elemeByeTakimlari" to lig.elemeByeTakimlari
        )
        db.collection("ligler").document(hedefId).set(ligData)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Tüm ligleri gerçek zamanlı olarak dinler ve her değişiklikte güncel listeyi döndürür.
     */
    fun ligleriCanliDinle(
        onUpdate: (List<Lig>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return db.collection("ligler")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val liste = snapshot.documents.mapNotNull { doc ->
                    try {
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val ligId = doc.getString("ligId") ?: doc.id
                        val takimsayisi = (doc.getLong("takimsayisi") ?: 0L).toInt()
                        val formatTipi = doc.getString("formatTipi") ?: "KLASIK"
                        val olusturulmaTarihi = doc.getLong("olusturulmaTarihi") ?: 0L
                        val olusturanId = doc.getString("olusturanId") ?: ""
                        val olusturanKullaniciAdi = doc.getString("olusturanKullaniciAdi") ?: ""
                        val olusturanUid = doc.getString("olusturanUid") ?: ""
                        val sehir = doc.getString("sehir") ?: ""
                        val ilce = doc.getString("ilce") ?: ""
                        val elemeAktifMi = doc.getBoolean("elemeAktifMi") ?: false

                        @Suppress("UNCHECKED_CAST")
                        val elemeByeTakimlari = (doc.get("elemeByeTakimlari") as? List<String>) ?: emptyList()

                        @Suppress("UNCHECKED_CAST")
                        val takimlar = (doc.get("takimlar") as? List<String>) ?: emptyList()

                        @Suppress("UNCHECKED_CAST")
                        val gruplarRaw = doc.get("gruplarMap") as? Map<String, List<String>>
                        val gruplarMap = if (gruplarRaw.isNullOrEmpty()) null else gruplarRaw

                        Lig(
                            name = name,
                            takimsayisi = takimsayisi,
                            formatTipi = formatTipi,
                            takimlar = takimlar,
                            gruplarMap = gruplarMap,
                            olusturulmaTarihi = olusturulmaTarihi,
                            olusturanId = olusturanId,
                            olusturanKullaniciAdi = olusturanKullaniciAdi,
                            ligId = ligId,
                            olusturanUid = olusturanUid,
                            sehir = sehir,
                            ilce = ilce,
                            elemeAktifMi = elemeAktifMi,
                            elemeByeTakimlari = elemeByeTakimlari
                        )
                    } catch (_: Exception) {
                        // Bozuk alan içeren tek bir doküman tüm listeyi çökertmemeli
                        null
                    }
                }
                onUpdate(liste)
            }
    }

    /**
     * Belirtilen ada sahip ligin güncel bilgilerini tek seferlik olarak getirir.
     */
    fun ligGetir(ligAdi: String, onResult: (Lig?) -> Unit) {
        db.collection("ligler").document(guvenliDokumanAdi(ligAdi)).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    onResult(null)
                    return@addOnSuccessListener
                }
                val name = doc.getString("name") ?: ligAdi
                val ligId = doc.getString("ligId") ?: doc.id
                val takimsayisi = (doc.getLong("takimsayisi") ?: 0L).toInt()
                val formatTipi = doc.getString("formatTipi") ?: "KLASIK"
                val olusturulmaTarihi = doc.getLong("olusturulmaTarihi") ?: 0L
                val olusturanId = doc.getString("olusturanId") ?: ""
                val olusturanKullaniciAdi = doc.getString("olusturanKullaniciAdi") ?: ""
                val olusturanUid = doc.getString("olusturanUid") ?: ""
                val sehir = doc.getString("sehir") ?: ""
                val ilce = doc.getString("ilce") ?: ""
                val elemeAktifMi = doc.getBoolean("elemeAktifMi") ?: false
                @Suppress("UNCHECKED_CAST")
                val elemeByeTakimlari = (doc.get("elemeByeTakimlari") as? List<String>) ?: emptyList()
                @Suppress("UNCHECKED_CAST")
                val takimlar = (doc.get("takimlar") as? List<String>) ?: emptyList()
                @Suppress("UNCHECKED_CAST")
                val gruplarRaw = doc.get("gruplarMap") as? Map<String, List<String>>

                onResult(
                    Lig(
                        name = name,
                        takimsayisi = takimsayisi,
                        formatTipi = formatTipi,
                        takimlar = takimlar,
                        gruplarMap = if (gruplarRaw.isNullOrEmpty()) null else gruplarRaw,
                        olusturulmaTarihi = olusturulmaTarihi,
                        olusturanId = olusturanId,
                        olusturanKullaniciAdi = olusturanKullaniciAdi,
                        ligId = ligId,
                        olusturanUid = olusturanUid,
                        sehir = sehir,
                        ilce = ilce,
                        elemeAktifMi = elemeAktifMi,
                        elemeByeTakimlari = elemeByeTakimlari
                    )
                )
            }
            .addOnFailureListener { onResult(null) }
    }

    /**
     * 6 takımlı elemede organizatörün doğrudan Yarı Final'e çıkardığı (BYE) takımları Firestore'da günceller.
     */
    fun elemeByeTakimlariKaydet(ligAdi: String, byeTakimlar: List<String>) {
        db.collection("ligler").document(guvenliDokumanAdi(ligAdi))
            .update("elemeByeTakimlari", byeTakimlar)
    }

    /**
     * Bir ligi, altındaki tüm takımları, oyuncuları ve maç sonuçlarını kalıcı olarak siler.
     */
    fun ligSil(
        ligAdi: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val safeLigAdi = guvenliDokumanAdi(ligAdi)
        val baseRef = db.collection("ligler").document(safeLigAdi)

        baseRef.collection("takimlar").get()
            .addOnSuccessListener { takimlarSnapshot ->
                val tumTakimlar = takimlarSnapshot.documents
                if (tumTakimlar.isEmpty()) {
                    maclariVeLigiSil(baseRef, onSuccess, onError)
                    return@addOnSuccessListener
                }

                var tamamlananTakim = 0
                for (takimDoc in tumTakimlar) {
                    takimDoc.reference.collection("oyuncular").get()
                        .addOnSuccessListener { oyuncuSnapshot ->
                            for (oyuncuDoc in oyuncuSnapshot.documents) {
                                oyuncuDoc.reference.delete()
                            }
                            takimDoc.reference.delete().addOnSuccessListener {
                                tamamlananTakim++
                                if (tamamlananTakim == tumTakimlar.size) {
                                    maclariVeLigiSil(baseRef, onSuccess, onError)
                                }
                            }
                        }
                        .addOnFailureListener {
                            takimDoc.reference.delete().addOnSuccessListener {
                                tamamlananTakim++
                                if (tamamlananTakim == tumTakimlar.size) {
                                    maclariVeLigiSil(baseRef, onSuccess, onError)
                                }
                            }
                        }
                }
            }
            .addOnFailureListener { e -> onError(e) }
    }

    private fun maclariVeLigiSil(
        baseRef: DocumentReference,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        baseRef.collection("macSonuclari").get()
            .addOnSuccessListener { macSnapshot ->
                for (macDoc in macSnapshot.documents) {
                    macDoc.reference.delete()
                }
                baseRef.delete()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onError(e) }
            }
            .addOnFailureListener {
                baseRef.delete()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onError(e) }
            }
    }

    // ─── DAVET VE AYRILMA İŞLEMLERİ ───────────────────────────────────────────

    /**
     * Takım davet bağlantısını sistem paylaşım menüsüyle paylaşır.
     */
    fun davetLinkiPaylas(context: Context, ligAdi: String, takimAdi: String) {
        val link = "https://sahamatik-196ac.web.app/katil?lig=${
            URLEncoder.encode(ligAdi, "UTF-8")
        }&takim=${URLEncoder.encode(takimAdi, "UTF-8")}"
        val shareMetin =
            "SahaMatik Halı Saha Daveti\n'$takimAdi' takımında yerin hazır. Kadroya katılmak için dokun:\n$link"

        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, shareMetin)
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, "Davet Linkini Paylaş"))
    }

    /**
     * Kullanıcının ayrıldığı ligi yerel cihaz listesine işler (ana ekranda tekrar gösterilmez).
     */
    fun ayrilinanLigiKaydet(context: Context, ligAdi: String) {
        val prefs = context.getSharedPreferences("SahaMatikPrefs", Context.MODE_PRIVATE)
        val set = prefs.getStringSet("ayrilinan_ligler", mutableSetOf())?.toMutableSet()
            ?: mutableSetOf()
        set.add(ligAdi)
        prefs.edit().putStringSet("ayrilinan_ligler", set).apply()
    }

    /**
     * Kullanıcının bu ligden daha önce ayrılıp ayrılmadığını döndürür.
     */
    fun ayrilinanLigMi(context: Context, ligAdi: String): Boolean {
        val prefs = context.getSharedPreferences("SahaMatikPrefs", Context.MODE_PRIVATE)
        val set = prefs.getStringSet("ayrilinan_ligler", emptySet()) ?: emptySet()
        return set.contains(ligAdi)
    }

    /**
     * Katılımcı oyuncuyu ilgili ligdeki takım kadrosundan çıkarır; ligin kendisini silmez.
     */
    fun ligdenAyril(
        context: Context,
        ligAdi: String,
        username: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        ayrilinanLigiKaydet(context, ligAdi)
        val cleanUsername = if (username.startsWith("@")) username else "@$username"
        val safeLig = guvenliDokumanAdi(ligAdi)

        db.collection("ligler").document(safeLig).collection("takimlar").get()
            .addOnSuccessListener { takimlarSnapshot ->
                for (takimDoc in takimlarSnapshot.documents) {
                    takimDoc.reference.collection("oyuncular").get()
                        .addOnSuccessListener { oyuncularSnapshot ->
                            for (oDoc in oyuncularSnapshot.documents) {
                                val u = oDoc.getString("username") ?: ""
                                if (u.equals(cleanUsername, ignoreCase = true) ||
                                    u.equals(username, ignoreCase = true)
                                ) {
                                    oDoc.reference.delete()
                                }
                            }
                        }
                }
                onSuccess()
            }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Verilen lig/maç listesinden yalnızca kullanıcının kurucusu olduğu veya
     * takım kadrolarından birinde yer aldığı organizasyonları filtreler.
     */
    fun kullanicininLigleriniFiltrele(
        context: Context,
        ligler: List<Lig>,
        onResult: (List<Lig>) -> Unit
    ) {
        val adayLigler = ligler.filter { !ayrilinanLigMi(context, it.name) }
        if (adayLigler.isEmpty()) {
            onResult(emptyList())
            return
        }

        val yerel = OturumDeposu.yerelOyuncuGetir(context)
        val cleanU = (yerel?.username ?: "").removePrefix("@").lowercase().trim()
        val cleanIsim = (yerel?.isim ?: "").lowercase().trim()
        val sonuclar = arrayOfNulls<Lig>(adayLigler.size)
        var tamamlanan = 0
        val kilit = Any()

        adayLigler.forEachIndexed { indeks, lig ->
            val yoneticiMi = com.example.sahamatik_lig.util.YetkiKontrolu.ligYoneticisiMi(context, lig)
            if (yoneticiMi) {
                synchronized(kilit) {
                    sonuclar[indeks] = lig
                    tamamlanan++
                    if (tamamlanan >= adayLigler.size) {
                        onResult(sonuclar.filterNotNull())
                    }
                }
            } else {
                TakimKadroDeposu.ligdekiTumOyuncular(lig.name) { takimMap ->
                    val kadrodaVarMi = cleanU.isNotEmpty() && takimMap.values.flatten().any { oyuncu ->
                        val oUser = oyuncu.username.removePrefix("@").lowercase().trim()
                        val oIsim = oyuncu.isim.lowercase().trim()
                        if (oUser.isNotEmpty()) {
                            oUser == cleanU
                        } else {
                            cleanIsim.isNotEmpty() && oIsim == cleanIsim
                        }
                    }
                    synchronized(kilit) {
                        if (kadrodaVarMi) {
                            sonuclar[indeks] = lig
                        }
                        tamamlanan++
                        if (tamamlanan >= adayLigler.size) {
                            onResult(sonuclar.filterNotNull())
                        }
                    }
                }
            }
        }
    }
}
