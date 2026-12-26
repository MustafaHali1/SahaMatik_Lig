package com.example.sahamatik_lig.model

import android.content.Context
import android.provider.Settings
import com.example.sahamatik_lig.util.SifreYoneticisi
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source

/**
 * Oyuncu profilleri, kimlik doğrulama, şifre yönetimi, kariyer istatistikleri
 * ve oyuncu arama işlemlerini yöneten tek sorumluluklu depo sınıfı.
 */
object KimlikDeposu {

    private val db by lazy { FirebaseFirestore.getInstance() }

    private fun guvenliDokumanAdi(ad: String): String = ad.trim().replace("/", "-")

    /**
     * Cihazın benzersiz Android donanım/kurulum kimliğini döndürür.
     */
    fun cihazIdAl(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: "unknown_device"
    }

    /**
     * Oyuncu profilini Firestore'daki `oyuncuProfilleri` koleksiyonuna kaydeder/günceller.
     * Güvenlik kuralı gereği şifre alanı hiçbir zaman düz metin yazılmaz; PBKDF2 ile özetlenir.
     */
    fun oyuncuProfiliKaydet(
        oyuncu: Oyuncu,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val rawUsername = if (oyuncu.username.isNotEmpty()) oyuncu.username else oyuncu.isim
        val cleanUsername = guvenliDokumanAdi(rawUsername.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty()) return

        val data = mutableMapOf<String, Any>(
            "username" to "@$cleanUsername",
            "isim" to oyuncu.isim,
            "mevki" to oyuncu.mevki,
            "takimAdi" to oyuncu.takimAdi,
            "formaNo" to oyuncu.formaNo,
            "profilFotoUri" to oyuncu.profilFotoUri,
            "sehir" to oyuncu.sehir,
            "ilce" to oyuncu.ilce,
            "roller" to oyuncu.roller.ifEmpty { listOf("OYUNCU") },
            "toplamMac" to oyuncu.toplamMac,
            "toplamGol" to oyuncu.toplamGol,
            "toplamAsist" to oyuncu.toplamAsist,
            "toplamSari" to oyuncu.toplamSari,
            "toplamKirmizi" to oyuncu.toplamKirmizi,
            "toplamYedigiGol" to oyuncu.toplamYedigiGol,
            "katildigiLigler" to oyuncu.katildigiLigler,
            "katildigiMaclar" to oyuncu.katildigiMaclar
        )

        if (oyuncu.uid.isNotBlank()) {
            data["uid"] = oyuncu.uid
        }
        if (oyuncu.eposta.isNotBlank()) {
            data["eposta"] = oyuncu.eposta.trim().lowercase()
        }

        if (oyuncu.sifre.isNotEmpty()) {
            data["sifre"] = if (SifreYoneticisi.ozetlenmisMi(oyuncu.sifre)) {
                oyuncu.sifre
            } else {
                SifreYoneticisi.sifreOzetle(oyuncu.sifre)
            }
        }

        // 1. Yeni şema: `oyuncular/{uid}` (açık profilde şifre ve e-posta yer almaz) + gizli alt doküman
        if (oyuncu.uid.isNotBlank()) {
            val acikProfil = data.toMutableMap().apply {
                remove("sifre")
                remove("eposta")
            }
            db.collection("oyuncular").document(oyuncu.uid).set(acikProfil, SetOptions.merge())

            val gizliGuvenlik = mutableMapOf<String, Any>(
                "sonGuncelleme" to System.currentTimeMillis()
            )
            if (oyuncu.eposta.isNotBlank()) {
                gizliGuvenlik["eposta"] = oyuncu.eposta.trim().lowercase()
            }
            db.collection("oyuncular")
                .document(oyuncu.uid)
                .collection("gizli")
                .document("guvenlik")
                .set(gizliGuvenlik, SetOptions.merge())

            db.collection("kullaniciAdlari")
                .document(cleanUsername)
                .set(mapOf("uid" to oyuncu.uid, "kullaniciAdi" to "@$cleanUsername"), SetOptions.merge())
        }

        // 2. Geriye dönük uyumluluk: Eski `oyuncuProfilleri/{cleanUsername}` senkronu
        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .set(data, SetOptions.merge())
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Kullanıcı adı veya görünen isim üzerinden Firestore'dan oyuncu profilini getirir.
     */
    fun oyuncuProfiliGetir(username: String, onResult: (Oyuncu?) -> Unit) {
        val raw = username.removePrefix("@").trim()
        val cleanUsername = guvenliDokumanAdi(raw.lowercase())
        if (cleanUsername.isEmpty()) {
            onResult(null)
            return
        }

        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    onResult(dokumaniOyuncuyaDonustur(doc))
                } else {
                    // Doğrudan doküman ID ile bulunamazsa isim veya @username alanı üzerinden tara
                    db.collection("oyuncuProfilleri")
                        .whereEqualTo("isim", raw)
                        .get()
                        .addOnSuccessListener { qSnap ->
                            val matchDoc = qSnap.documents.firstOrNull()
                            if (matchDoc != null) {
                                onResult(dokumaniOyuncuyaDonustur(matchDoc))
                            } else {
                                db.collection("oyuncuProfilleri")
                                    .whereEqualTo("username", "@$cleanUsername")
                                    .get()
                                    .addOnSuccessListener { qSnap2 ->
                                        val matchDoc2 = qSnap2.documents.firstOrNull()
                                        onResult(matchDoc2?.let { dokumaniOyuncuyaDonustur(it) })
                                    }
                                    .addOnFailureListener { onResult(null) }
                            }
                        }
                        .addOnFailureListener { onResult(null) }
                }
            }
            .addOnFailureListener { onResult(null) }
    }

    /**
     * Firestore dokümanını [Oyuncu] veri modeline dönüştürür.
     */
    private fun dokumaniOyuncuyaDonustur(doc: DocumentSnapshot): Oyuncu {
        @Suppress("UNCHECKED_CAST")
        return Oyuncu(
            id = doc.id,
            username = doc.getString("username") ?: ("@" + doc.id),
            isim = doc.getString("isim") ?: doc.getString("adSoyad") ?: doc.id,
            mevki = doc.getString("mevki") ?: "Forvet",
            takimAdi = doc.getString("takimAdi") ?: "",
            formaNo = (doc.getLong("formaNo") ?: 0L).toInt(),
            profilFotoUri = doc.getString("profilFotoUri") ?: "",
            toplamMac = (doc.getLong("toplamMac") ?: 0L).toInt(),
            toplamGol = (doc.getLong("toplamGol") ?: doc.getLong("gol") ?: 0L).toInt(),
            toplamAsist = (doc.getLong("toplamAsist") ?: doc.getLong("asist") ?: 0L).toInt(),
            asist = (doc.getLong("toplamAsist") ?: doc.getLong("asist") ?: 0L).toInt(),
            toplamSari = (doc.getLong("toplamSari") ?: 0L).toInt(),
            toplamKirmizi = (doc.getLong("toplamKirmizi") ?: 0L).toInt(),
            toplamYedigiGol = (doc.getLong("toplamYedigiGol") ?: doc.getLong("yedigiGol") ?: 0L).toInt(),
            katildigiLigler = (doc.get("katildigiLigler") as? List<String>) ?: emptyList(),
            katildigiMaclar = (doc.get("katildigiMaclar") as? List<String>) ?: emptyList(),
            sifre = doc.getString("sifre") ?: "",
            uid = doc.getString("uid") ?: "",
            eposta = doc.getString("eposta") ?: "",
            sehir = doc.getString("sehir") ?: "",
            ilce = doc.getString("ilce") ?: "",
            roller = (doc.get("roller") as? List<String>)?.takeIf { it.isNotEmpty() } ?: listOf("OYUNCU")
        )
    }

    /**
     * Oyuncunun profil fotoğrafı bilgisini Firestore'da günceller.
     */
    fun oyuncuProfilFotoGuncelle(
        username: String,
        fotoUri: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty()) return

        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .update("profilFotoUri", fotoUri)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                db.collection("oyuncuProfilleri")
                    .document(cleanUsername)
                    .set(mapOf("profilFotoUri" to fotoUri), SetOptions.merge())
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onError(e) }
            }
    }

    /**
     * Mükerrer artışı önleyen fark (delta) tabanlı kariyer istatistiği güncellemesi.
     */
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
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty()) return

        val guncellemeyiUygula = { targetRef: DocumentReference, targetDoc: DocumentSnapshot ->
            val updates = mutableMapOf<String, Any>()
            if (yeniMacMi) updates["toplamMac"] = FieldValue.increment(1)
            if (golFarki != 0) updates["toplamGol"] = FieldValue.increment(golFarki.toLong())
            if (asistFarki != 0) updates["toplamAsist"] = FieldValue.increment(asistFarki.toLong())
            if (sariFarki != 0) updates["toplamSari"] = FieldValue.increment(sariFarki.toLong())
            if (kirmiziFarki != 0) updates["toplamKirmizi"] = FieldValue.increment(kirmiziFarki.toLong())
            if (yedigiGolFarki != 0) updates["toplamYedigiGol"] = FieldValue.increment(yedigiGolFarki.toLong())

            if (formatTipi == "TEKIL_MAC") {
                if (organizasyonAdi.isNotEmpty()) {
                    updates["katildigiLigler"] = FieldValue.arrayRemove(organizasyonAdi)
                }
                val birlesikFormat = when {
                    organizasyonAdi.isNotEmpty() && macBilgisi.isNotEmpty() -> "$organizasyonAdi ($macBilgisi)"
                    macBilgisi.isNotEmpty() -> macBilgisi
                    else -> organizasyonAdi
                }

                @Suppress("UNCHECKED_CAST")
                val mevcutMaclar = (targetDoc.get("katildigiMaclar") as? List<String>)?.toMutableList() ?: mutableListOf()
                val temizListe = mevcutMaclar.filter { m ->
                    val ayniMacMi = (organizasyonAdi.isNotEmpty() && (m == organizasyonAdi || m.startsWith("$organizasyonAdi ("))) ||
                        (macBilgisi.isNotEmpty() && (m == macBilgisi || (m.contains("-") && organizasyonAdi.isNotEmpty() && m.startsWith("$organizasyonAdi"))))
                    !ayniMacMi
                }.toMutableList()

                if (birlesikFormat.isNotEmpty()) temizListe.add(birlesikFormat)
                updates["katildigiMaclar"] = temizListe.distinct()
            } else if (organizasyonAdi.isNotEmpty()) {
                updates["katildigiLigler"] = FieldValue.arrayUnion(organizasyonAdi)
            }

            if (updates.isNotEmpty()) targetRef.update(updates)
        }

        val ref = db.collection("oyuncuProfilleri").document(cleanUsername)
        ref.get().addOnSuccessListener { doc ->
            if (doc.exists()) {
                guncellemeyiUygula(ref, doc)
            } else {
                db.collection("oyuncuProfilleri")
                    .whereEqualTo("isim", username)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { querySnap ->
                        querySnap.documents.firstOrNull()?.let { foundDoc ->
                            guncellemeyiUygula(foundDoc.reference, foundDoc)
                        }
                    }
            }
        }
    }

    /**
     * Oyuncu profil istatistiklerini doğrudan net değerlere eşitleyerek düzeltir.
     */
    fun oyuncuProfiliniDuzelt(
        username: String,
        netMac: Int? = null,
        netGol: Int? = null,
        netAsist: Int? = null,
        netSari: Int? = null,
        netKirmizi: Int? = null,
        netYedigiGol: Int? = null,
        onSuccess: () -> Unit = {}
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty()) return
        val updates = mutableMapOf<String, Any>()
        netMac?.let { updates["toplamMac"] = it }
        netGol?.let { updates["toplamGol"] = it }
        netAsist?.let { updates["toplamAsist"] = it }
        netSari?.let { updates["toplamSari"] = it }
        netKirmizi?.let { updates["toplamKirmizi"] = it }
        netYedigiGol?.let { updates["toplamYedigiGol"] = it }
        if (updates.isNotEmpty()) {
            db.collection("oyuncuProfilleri").document(cleanUsername).update(updates)
                .addOnSuccessListener { onSuccess() }
        }
    }

    /**
     * Sunucudaki hesabın aktif, silinmiş veya ağ hatası nedeniyle erişilemez olduğunu doğrular.
     */
    fun hesapDurumunuDogrula(
        username: String,
        onSonuc: (KadroRepository.HesapDurumSonucu) -> Unit
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty()) {
            onSonuc(KadroRepository.HesapDurumSonucu.Silinmis)
            return
        }

        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .get(Source.SERVER)
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    onSonuc(KadroRepository.HesapDurumSonucu.Silinmis)
                    return@addOnSuccessListener
                }
                onSonuc(KadroRepository.HesapDurumSonucu.Aktif(dokumaniOyuncuyaDonustur(doc)))
            }
            .addOnFailureListener {
                onSonuc(KadroRepository.HesapDurumSonucu.AgHatasi)
            }
    }

    /**
     * Oyuncunun kurtarma e-postasını hem gizli güvenlik dokümanında hem de profil kaydında günceller.
     */
    fun oyuncuKurtarmaEpostasiGuncelle(
        username: String,
        uid: String,
        yeniEposta: String,
        onBasarili: () -> Unit = {},
        onHata: (Exception) -> Unit = {}
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        val temizEposta = yeniEposta.trim().lowercase()
        if (cleanUsername.isEmpty() || temizEposta.isEmpty()) return

        if (uid.isNotBlank()) {
            db.collection("oyuncular")
                .document(uid)
                .collection("gizli")
                .document("guvenlik")
                .set(
                    mapOf(
                        "eposta" to temizEposta,
                        "sonGuncelleme" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
        }

        val guncellemeVerisi = mutableMapOf<String, Any>("eposta" to temizEposta)
        if (uid.isNotBlank()) {
            guncellemeVerisi["uid"] = uid
        }

        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .set(guncellemeVerisi, SetOptions.merge())
            .addOnSuccessListener { onBasarili() }
            .addOnFailureListener { e -> onHata(e) }
    }

    /**
     * Şifre değiştirme veya kurtarma e-postası bağlama öncesinde kullanıcının girdiği
     * mevcut şifreyi Firestore'daki PBKDF2 özetiyle (veya e-posta sıfırlaması sonrası
     * Firebase Auth oturumuyla) doğrular.
     *
     * @param username Doğrulanacak oyuncunun `@kullaniciAdi` bilgisi.
     * @param girilenMevcutSifre Kullanıcının doğrulama formuna yazdığı mevcut şifre.
     * @param onSonuc Şifre eşleşiyorsa `(true, oyuncu)`, hatalıysa `(false, oyuncu)` döner.
     */
    fun mevcutSifreyiDogrula(
        username: String,
        girilenMevcutSifre: String,
        onSonuc: (dogruMu: Boolean, oyuncu: Oyuncu?) -> Unit
    ) {
        if (girilenMevcutSifre.isBlank()) {
            onSonuc(false, null)
            return
        }

        oyuncuProfiliGetir(username) { bulunanOyuncu ->
            if (bulunanOyuncu == null) {
                onSonuc(false, null)
                return@oyuncuProfiliGetir
            }

            val kayitliSifre = bulunanOyuncu.sifre.trim()
            if (kayitliSifre.isNotEmpty() && SifreYoneticisi.sifreEslesiyorMu(girilenMevcutSifre, kayitliSifre)) {
                // Eski düz metin kayıt kalmışsa doğrulama anında PBKDF2 özetine yükselt
                if (!SifreYoneticisi.ozetlenmisMi(kayitliSifre)) {
                    oyuncuSifreGuncelle(bulunanOyuncu.username, girilenMevcutSifre)
                }
                onSonuc(true, bulunanOyuncu)
                return@oyuncuProfiliGetir
            }

            if (bulunanOyuncu.eposta.isNotBlank()) {
                // Kullanıcı e-posta sıfırlama bağlantısıyla şifresini yenilemiş olabilir
                com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.epostaIleGirisYap(
                    eposta = bulunanOyuncu.eposta,
                    sifre = girilenMevcutSifre,
                    onBasarili = { uid ->
                        oyuncuSifreGuncelle(bulunanOyuncu.username, girilenMevcutSifre)
                        onSonuc(true, bulunanOyuncu.copy(uid = uid.ifBlank { bulunanOyuncu.uid }))
                    },
                    onHata = {
                        onSonuc(false, bulunanOyuncu)
                    }
                )
            } else {
                onSonuc(false, bulunanOyuncu)
            }
        }
    }

    /**
     * Oyuncunun şifresini PBKDF2WithHmacSHA256 ile özetleyerek Firestore'a kaydeder.
     */
    fun oyuncuSifreGuncelle(
        username: String,
        yeniSifre: String,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val cleanUsername = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (cleanUsername.isEmpty() || yeniSifre.isEmpty()) return

        val sifreOzeti = if (SifreYoneticisi.ozetlenmisMi(yeniSifre)) {
            yeniSifre
        } else {
            SifreYoneticisi.sifreOzetle(yeniSifre)
        }

        db.collection("oyuncuProfilleri")
            .document(cleanUsername)
            .update("sifre", sifreOzeti)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                db.collection("oyuncuProfilleri")
                    .document(cleanUsername)
                    .set(mapOf("sifre" to sifreOzeti), SetOptions.merge())
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onError(e) }
            }
    }

    /**
     * Mevcut hesaba kullanıcı adı ve şifre ile giriş yapılmasını doğrular.
     * Eski düz metin şifre varsa ilk girişte PBKDF2 özetine yükseltilir.
     */
    fun mevcutHesabaGirisYap(
        username: String,
        girilenSifre: String,
        onSuccess: (oyuncu: Oyuncu, yeniSifreTanimlandiMi: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val clean = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (clean.isEmpty()) {
            onError("Lütfen geçerli bir @kullanıcı adı girin.")
            return
        }

        oyuncuProfiliGetir(clean) { bulunanOyuncu ->
            if (bulunanOyuncu == null) {
                onError("Bu @kullanıcı adına ait bir hesap bulunamadı!")
                return@oyuncuProfiliGetir
            }

            val mevcutSifre = bulunanOyuncu.sifre.trim()
            if (mevcutSifre.isEmpty()) {
                val dogrulama = SifreYoneticisi.sifreDogrula(girilenSifre)
                if (!dogrulama.gecerliMi) {
                    onError("Hesabınızda henüz şifre yok. Yeni şifreniz için: ${dogrulama.mesaj}")
                    return@oyuncuProfiliGetir
                }
                oyuncuSifreGuncelle(bulunanOyuncu.username, girilenSifre, onSuccess = {
                    onSuccess(bulunanOyuncu.copy(sifre = ""), true)
                }, onError = {
                    onError("Şifre kaydedilirken hata oluştu, lütfen tekrar deneyin.")
                })
            } else if (SifreYoneticisi.sifreEslesiyorMu(girilenSifre, mevcutSifre)) {
                if (!SifreYoneticisi.ozetlenmisMi(mevcutSifre)) {
                    oyuncuSifreGuncelle(bulunanOyuncu.username, girilenSifre)
                }
                if (bulunanOyuncu.eposta.isNotBlank()) {
                    // Varsa Firebase Auth oturumunu da arka planda eşleştir
                    com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.epostaIleGirisYap(
                        eposta = bulunanOyuncu.eposta,
                        sifre = girilenSifre,
                        onBasarili = { uid ->
                            onSuccess(bulunanOyuncu.copy(sifre = "", uid = uid.ifBlank { bulunanOyuncu.uid }), false)
                        },
                        onHata = {
                            onSuccess(bulunanOyuncu.copy(sifre = ""), false)
                        }
                    )
                } else {
                    onSuccess(bulunanOyuncu.copy(sifre = ""), false)
                }
            } else if (bulunanOyuncu.eposta.isNotBlank()) {
                // Kullanıcı e-posta bağlantısıyla şifresini sıfırlamış olabilir; Firebase Auth ile doğrula
                com.example.sahamatik_lig.util.FirebaseAuthYardimcisi.epostaIleGirisYap(
                    eposta = bulunanOyuncu.eposta,
                    sifre = girilenSifre,
                    onBasarili = { uid ->
                        // Yeni şifrenin PBKDF2 özetini Firestore ile senkronize et
                        oyuncuSifreGuncelle(bulunanOyuncu.username, girilenSifre)
                        onSuccess(bulunanOyuncu.copy(sifre = "", uid = uid.ifBlank { bulunanOyuncu.uid }), false)
                    },
                    onHata = {
                        onError("Şifre hatalı! Şifrenizi unuttuysanız 'Şifremi Unuttum' seçeneğini kullanabilirsiniz.")
                    }
                )
            } else {
                onError("Şifre hatalı! Lütfen tekrar kontrol edin.")
            }
        }
    }

    /**
     * Seçilmek istenen kullanıcı adının boş olup olmadığını kontrol eder.
     */
    fun usernameMusaitMi(username: String, onResult: (Boolean) -> Unit) {
        val clean = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (clean.isEmpty()) {
            onResult(false)
            return
        }

        db.collection("oyuncuProfilleri").document(clean).get()
            .addOnSuccessListener { doc -> onResult(!doc.exists()) }
            .addOnFailureListener { onResult(true) }
    }

    /**
     * Alınmış bir kullanıcı adı yerine alternatif müsait öneriler üretir.
     */
    fun usernameOnerileriUret(baseUsername: String, onResult: (List<String>) -> Unit) {
        val clean = guvenliDokumanAdi(baseUsername.removePrefix("@").lowercase().trim())
        if (clean.isEmpty()) {
            onResult(emptyList())
            return
        }

        val adaylar = listOf(
            "@${clean}_10",
            "@${clean}_fc",
            "@${clean}_7",
            "@${clean}_9",
            "@${clean}_halisaha"
        )

        val uygunOneriler = mutableListOf<String>()
        var kontrolSayisi = 0

        for (aday in adaylar) {
            val adayClean = guvenliDokumanAdi(aday.removePrefix("@"))
            db.collection("oyuncuProfilleri").document(adayClean).get()
                .addOnSuccessListener { doc ->
                    if (!doc.exists() && uygunOneriler.size < 3) uygunOneriler.add(aday)
                    kontrolSayisi++
                    if (kontrolSayisi == adaylar.size) onResult(uygunOneriler.take(3))
                }
                .addOnFailureListener {
                    kontrolSayisi++
                    if (kontrolSayisi == adaylar.size) onResult(uygunOneriler.take(3))
                }
        }
    }

    /**
     * Kayıtlı tüm oyuncu profilleri içinde kullanıcı adı veya isimle arama yapar.
     */
    fun oyuncuAra(query: String, onResult: (List<Oyuncu>) -> Unit) {
        val q = query.removePrefix("@").lowercase().trim()

        db.collection("oyuncuProfilleri").get()
            .addOnSuccessListener { snapshot ->
                val sonuclar = snapshot.documents.mapNotNull { doc ->
                    try {
                        val username = doc.getString("username") ?: ("@" + doc.id)
                        val isim = doc.getString("isim") ?: doc.getString("adSoyad") ?: doc.id
                        val mevki = doc.getString("mevki") ?: "Forvet"
                        val formaNo = (doc.getLong("formaNo") ?: 10L).toInt()
                        val profilFotoUri = doc.getString("profilFotoUri") ?: ""
                        val toplamMac = (doc.getLong("toplamMac") ?: 0L).toInt()
                        val gol = (doc.getLong("gol") ?: doc.getLong("toplamGol") ?: 0L).toInt()
                        val toplamAsist = (doc.getLong("asist") ?: doc.getLong("toplamAsist") ?: 0L).toInt()
                        val toplamSari = (doc.getLong("toplamSari") ?: 0L).toInt()
                        val toplamKirmizi = (doc.getLong("toplamKirmizi") ?: 0L).toInt()

                        Oyuncu(
                            id = doc.id,
                            username = if (username.startsWith("@")) username else "@$username",
                            isim = isim,
                            mevki = mevki,
                            formaNo = formaNo,
                            profilFotoUri = profilFotoUri,
                            toplamMac = toplamMac,
                            gol = gol,
                            toplamGol = gol,
                            asist = toplamAsist,
                            toplamAsist = toplamAsist,
                            toplamSari = toplamSari,
                            toplamKirmizi = toplamKirmizi
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.filter { oyuncu ->
                    q.isEmpty() || oyuncu.username.lowercase().contains(q) || oyuncu.isim.lowercase().contains(q)
                }
                onResult(sonuclar)
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * Oyuncunun hesabını Google Play gerekliliğine uygun olarak Firestore'dan kalıcı olarak siler.
     *
     * Sıra:
     * 1) `oyuncular/{uid}/gizli/guvenlik` ve `oyuncular/{uid}` silinir.
     * 2) `kullaniciAdlari/{cleanUsername}` serbest bırakılır.
     * 3) Geriye dönük uyumluluk için `oyuncuProfilleri/{cleanUsername}` kaydı silinir.
     */
    fun hesabiKaliciSil(
        username: String,
        uid: String,
        onBasarili: () -> Unit,
        onHata: (Exception) -> Unit
    ) {
        val temizKullanici = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (temizKullanici.isEmpty()) {
            onHata(IllegalArgumentException("Geçersiz kullanıcı adı."))
            return
        }

        val batch = db.batch()
        if (uid.isNotBlank()) {
            batch.delete(db.collection("oyuncular").document(uid).collection("gizli").document("guvenlik"))
            batch.delete(db.collection("oyuncular").document(uid))
        }
        batch.delete(db.collection("kullaniciAdlari").document(temizKullanici))
        batch.delete(db.collection("oyuncuProfilleri").document(temizKullanici))

        batch.commit()
            .addOnSuccessListener { onBasarili() }
            .addOnFailureListener { hata -> onHata(hata) }
    }

    /**
     * Oyuncu profilinin katıldığı lig veya tekil maç geçmişi listesine organizasyonu ekler.
     */
    fun oyuncuyaOrganizasyonEkle(
        username: String,
        organizasyonAdi: String,
        formatTipi: String
    ) {
        val clean = guvenliDokumanAdi(username.removePrefix("@").lowercase().trim())
        if (clean.isEmpty() || organizasyonAdi.isEmpty()) return

        val docRef = db.collection("oyuncuProfilleri").document(clean)
        val alanAdi = if (formatTipi == "TEKIL_MAC") "katildigiMaclar" else "katildigiLigler"

        docRef.update(alanAdi, FieldValue.arrayUnion(organizasyonAdi))
            .addOnFailureListener {
                docRef.set(mapOf(alanAdi to listOf(organizasyonAdi)), SetOptions.merge())
            }
    }
}
