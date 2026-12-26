package com.example.sahamatik_lig.model

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.concurrent.ConcurrentHashMap

/**
 * Takım kadrolarındaki oyuncu ekleme, güncelleme, silme, canlı dinleme ve
 * lig içi kontenjan / mükerrer oyuncu kontrollerini yöneten depo sınıfı.
 */
object TakimKadroDeposu {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private fun guvenliDokumanAdi(ad: String): String = ad.trim().replace("/", "-")

    /**
     * Belirtilen takımın `oyuncular` alt koleksiyonuna yeni oyuncu dokümanı ekler.
     */
    fun oyuncuEkle(
        oyuncu: Oyuncu,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val oyuncularRef = db.collection("ligler")
            .document(guvenliDokumanAdi(oyuncu.ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(oyuncu.takimAdi))
            .collection("oyuncular")

        val yeniDoc = oyuncularRef.document()
        val eklenecekOyuncu = oyuncu.copy(id = yeniDoc.id)

        yeniDoc.set(eklenecekOyuncu)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Takım kadrosundaki belirli bir oyuncunun istatistik veya profil alanlarını günceller.
     */
    fun oyuncuGuncelle(
        ligAdi: String,
        takimAdi: String,
        oyuncuId: String,
        guncellenenVeri: Map<String, Any>,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))
            .collection("oyuncular")
            .document(oyuncuId)
            .update(guncellenenVeri)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Takım kadrosundan bir oyuncuyu siler.
     */
    fun oyuncuSil(
        ligAdi: String,
        takimAdi: String,
        oyuncuId: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))
            .collection("oyuncular")
            .document(oyuncuId)
            .delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Takım kadrosunu gerçek zamanlı olarak dinler.
     */
    fun takimOyunculariniCanliDinle(
        ligAdi: String,
        takimAdi: String,
        onUpdate: (List<Oyuncu>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))
            .collection("oyuncular")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val liste = snapshot.documents.mapNotNull { it.toObject(Oyuncu::class.java) }
                    onUpdate(liste)
                }
            }
    }

    /**
     * Belirtilen takımın tüm oyuncularını tek seferlik olarak getirir.
     */
    fun takimOyunculariniGetir(
        ligAdi: String,
        takimAdi: String,
        onResult: (List<Oyuncu>) -> Unit
    ) {
        db.collection("ligler")
            .document(guvenliDokumanAdi(ligAdi))
            .collection("takimlar")
            .document(guvenliDokumanAdi(takimAdi))
            .collection("oyuncular")
            .get()
            .addOnSuccessListener { snapshot ->
                val liste = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Oyuncu::class.java)?.copy(id = doc.id)
                }
                onResult(liste)
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * Bir ligdeki tüm takımların oyuncu listelerini takım adına göre gruplanmış olarak getirir.
     */
    fun ligdekiTumOyuncular(
        ligAdi: String,
        onSonuc: (Map<String, List<Oyuncu>>) -> Unit
    ) {
        val safeLig = guvenliDokumanAdi(ligAdi)
        db.collection("ligler")
            .document(safeLig)
            .collection("takimlar")
            .get()
            .addOnSuccessListener { takimSnap ->
                if (takimSnap.isEmpty) {
                    onSonuc(emptyMap())
                    return@addOnSuccessListener
                }
                val sonucMap = ConcurrentHashMap<String, List<Oyuncu>>()
                val takimDocList = takimSnap.documents
                var kalanTakim = takimDocList.size

                for (tDoc in takimDocList) {
                    val takimIsmi = tDoc.id
                    tDoc.reference.collection("oyuncular").get()
                        .addOnSuccessListener { oSnap ->
                            sonucMap[takimIsmi] = oSnap.toObjects(Oyuncu::class.java)
                            kalanTakim--
                            if (kalanTakim <= 0) onSonuc(sonucMap)
                        }
                        .addOnFailureListener {
                            kalanTakim--
                            if (kalanTakim <= 0) onSonuc(sonucMap)
                        }
                }
            }
            .addOnFailureListener { onSonuc(emptyMap()) }
    }

    /**
     * Aynı oyuncunun aynı ligde iki takıma eklenmesini ve takım kontenjanının aşılmasını
     * engelleyerek oyuncuyu hedef takıma ekler.
     */
    fun takimaOyuncuEkleKontrollu(
        ligAdi: String,
        takimAdi: String,
        oyuncu: Oyuncu,
        maxKontenjan: Int = 10,
        onSuccess: () -> Unit,
        onLimitDolu: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val safeLig = guvenliDokumanAdi(ligAdi)
        val safeTakim = guvenliDokumanAdi(takimAdi)
        val cleanTargetUsername = (if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim)
            .removePrefix("@").lowercase().trim()

        db.collection("ligler")
            .document(safeLig)
            .collection("takimlar")
            .get()
            .addOnSuccessListener { takimSnap ->
                val takimDocList = takimSnap.documents
                if (takimDocList.isEmpty()) {
                    hedefTakimaEkle(safeLig, safeTakim, ligAdi, takimAdi, oyuncu, maxKontenjan, onSuccess, onLimitDolu, onError)
                    return@addOnSuccessListener
                }

                var oyuncuBulunanTakim: String? = null
                var kalanKontrol = takimDocList.size

                for (tDoc in takimDocList) {
                    val currTakim = tDoc.id
                    tDoc.reference.collection("oyuncular").get()
                        .addOnSuccessListener { oSnap ->
                            val varMi = oSnap.documents.any { doc ->
                                val u = (doc.getString("username") ?: doc.getString("isim") ?: "")
                                    .removePrefix("@").lowercase().trim()
                                u.isNotEmpty() && u == cleanTargetUsername
                            }
                            if (varMi) oyuncuBulunanTakim = currTakim
                            kalanKontrol--
                            if (kalanKontrol <= 0) {
                                if (oyuncuBulunanTakim != null) {
                                    val mesaj = if (oyuncuBulunanTakim.equals(safeTakim, ignoreCase = true)) {
                                        "'${oyuncu.isim}' zaten $takimAdi kadrosunda mevcut!"
                                    } else {
                                        "'${oyuncu.isim}' zaten bu ligdeki '$oyuncuBulunanTakim' takımında yer alıyor! Aynı ligde iki farklı takımda oynayamaz."
                                    }
                                    onError(Exception(mesaj))
                                    return@addOnSuccessListener
                                }
                                hedefTakimaEkle(safeLig, safeTakim, ligAdi, takimAdi, oyuncu, maxKontenjan, onSuccess, onLimitDolu, onError)
                            }
                        }
                        .addOnFailureListener {
                            kalanKontrol--
                            if (kalanKontrol <= 0) {
                                if (oyuncuBulunanTakim != null) {
                                    onError(Exception("'${oyuncu.isim}' zaten bu ligdeki '$oyuncuBulunanTakim' takımında yer alıyor! Aynı ligde iki farklı takımda oynayamaz."))
                                    return@addOnFailureListener
                                }
                                hedefTakimaEkle(safeLig, safeTakim, ligAdi, takimAdi, oyuncu, maxKontenjan, onSuccess, onLimitDolu, onError)
                            }
                        }
                }
            }
            .addOnFailureListener {
                hedefTakimaEkle(safeLig, safeTakim, ligAdi, takimAdi, oyuncu, maxKontenjan, onSuccess, onLimitDolu, onError)
            }
    }

    private fun hedefTakimaEkle(
        safeLig: String,
        safeTakim: String,
        ligAdi: String,
        takimAdi: String,
        oyuncu: Oyuncu,
        maxKontenjan: Int,
        onSuccess: () -> Unit,
        onLimitDolu: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val oyuncularRef = db.collection("ligler")
            .document(safeLig)
            .collection("takimlar")
            .document(safeTakim)
            .collection("oyuncular")

        oyuncularRef.get().addOnSuccessListener { snapshot ->
            if (snapshot.size() >= maxKontenjan) {
                onLimitDolu()
                return@addOnSuccessListener
            }

            val cleanTargetUsername = (if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim)
                .removePrefix("@").lowercase().trim()

            val zatenVar = snapshot.documents.any {
                val u = (it.getString("username") ?: it.getString("isim") ?: "")
                    .removePrefix("@").lowercase().trim()
                u.isNotEmpty() && u == cleanTargetUsername
            }
            if (zatenVar) {
                onError(Exception("'${oyuncu.isim}' zaten $takimAdi kadrosunda mevcut!"))
                return@addOnSuccessListener
            }

            val yeniDoc = oyuncularRef.document()
            val eklenecek = oyuncu.copy(
                id = yeniDoc.id,
                ligAdi = ligAdi,
                takimAdi = takimAdi,
                gol = 0,
                asist = 0,
                sari = 0,
                kirmizi = 0
            )
            yeniDoc.set(eklenecek)
                .addOnSuccessListener {
                    db.collection("ligler").document(safeLig).get()
                        .addOnSuccessListener { lDoc ->
                            val format = lDoc.getString("formatTipi") ?: "KLASIK"
                            KimlikDeposu.oyuncuyaOrganizasyonEkle(oyuncu.username, ligAdi, format)
                        }
                    onSuccess()
                }
                .addOnFailureListener { e -> onError(e) }
        }.addOnFailureListener { e -> onError(e) }
    }
}
