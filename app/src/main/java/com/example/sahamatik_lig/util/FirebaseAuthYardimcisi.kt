package com.example.sahamatik_lig.util

import android.util.Patterns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException

/**
 * Ücretsiz Firebase Authentication (E-posta/Şifre ve Şifre Sıfırlama) işlemlerini
 * yöneten yardımcı sınıf.
 *
 * Maliyet & Güvenlik (GEMINI.md):
 * - Spark (ücretsiz) planda aylık 50.000 aktif kullanıcıya kadar 0 TL ile çalışır.
 * - Şifre sıfırlama bağlantıları Google sunucuları üzerinden tek kullanımlık token ile gönderilir.
 * - Her kullanıcıya doğrulanmış benzersiz bir `uid` kazandırarak `firestore.rules`
 *   tarafında sunucu güvenliğini mümkün kılar.
 */
object FirebaseAuthYardimcisi {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    /**
     * Geçerli bir e-posta adresi formatı olup olmadığını kontrol eder.
     */
    fun epostaGecerliMi(eposta: String): Boolean {
        val temiz = eposta.trim()
        return temiz.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(temiz).matches()
    }

    /**
     * Oturum açmış Firebase Auth kullanıcısının benzersiz kimliğini (`uid`) döndürür.
     * Giriş yapılmamışsa boş metin döner.
     */
    fun aktifUidAl(): String {
        return auth.currentUser?.uid ?: ""
    }

    /**
     * E-posta ve şifre ile yeni Firebase Auth hesabı oluşturur.
     * E-posta zaten kayıtlıysa aynı şifreyle oturum açmayı dener.
     */
    fun epostaIleKayitVeyaBagla(
        eposta: String,
        sifre: String,
        onBasarili: (uid: String) -> Unit,
        onHata: (String) -> Unit
    ) {
        val temizEposta = eposta.trim().lowercase()
        if (!epostaGecerliMi(temizEposta)) {
            onHata("Lütfen geçerli bir e-posta adresi girin.")
            return
        }

        auth.createUserWithEmailAndPassword(temizEposta, sifre)
            .addOnSuccessListener { sonuc ->
                onBasarili(sonuc.user?.uid ?: "")
            }
            .addOnFailureListener { hata ->
                if (hata is FirebaseAuthUserCollisionException) {
                    // E-posta zaten kayıtlıysa mevcut şifreyle giriş yaparak uid'yi al
                    epostaIleGirisYap(
                        eposta = temizEposta,
                        sifre = sifre,
                        onBasarili = onBasarili,
                        onHata = {
                            onHata("Bu e-posta adresi başka bir hesapta farklı bir şifreyle zaten kullanılıyor.")
                        }
                    )
                } else {
                    onHata(hataMesajiniTurkcelestir(hata))
                }
            }
    }

    /**
     * Kayıtlı e-posta ve şifre ile Firebase Auth oturumu açar.
     */
    fun epostaIleGirisYap(
        eposta: String,
        sifre: String,
        onBasarili: (uid: String) -> Unit,
        onHata: (String) -> Unit
    ) {
        val temizEposta = eposta.trim().lowercase()
        if (!epostaGecerliMi(temizEposta)) {
            onHata("Lütfen geçerli bir e-posta adresi girin.")
            return
        }

        auth.signInWithEmailAndPassword(temizEposta, sifre)
            .addOnSuccessListener { sonuc ->
                onBasarili(sonuc.user?.uid ?: "")
            }
            .addOnFailureListener { hata ->
                onHata(hataMesajiniTurkcelestir(hata))
            }
    }

    /**
     * Kullanıcının kurtarma e-postasına Google tarafından üretilen tek kullanımlık
     * şifre sıfırlama bağlantısı gönderir (0 TL).
     */
    fun sifreSifirlamaEpostasiGonder(
        eposta: String,
        onBasarili: () -> Unit,
        onHata: (String) -> Unit
    ) {
        val temizEposta = eposta.trim().lowercase()
        if (!epostaGecerliMi(temizEposta)) {
            onHata("Şifre sıfırlama için lütfen geçerli bir e-posta adresi girin.")
            return
        }

        auth.sendPasswordResetEmail(temizEposta)
            .addOnSuccessListener { onBasarili() }
            .addOnFailureListener { hata -> onHata(hataMesajiniTurkcelestir(hata)) }
    }

    /**
     * Kurtarma e-postası tanımlı olan kullanıcının şifresi değiştiğinde Firebase Auth
     * tarafındaki şifreyi de yeni şifreyle senkronize eder.
     *
     * Neden gerekli:
     * Firebase Auth `updatePassword` çağrısı yakın zamanlı kimlik doğrulaması (re-authentication)
     * ister; bu nedenle önce mevcut şifreyle oturum tazelenir, hesap henüz Auth tarafında
     * açılmamışsa yeni şifreyle oluşturulur.
     */
    fun aktifKullaniciSifresiniGuncelle(
        eposta: String,
        mevcutSifre: String,
        yeniSifre: String,
        onTamamlandi: (uid: String) -> Unit = {}
    ) {
        val temizEposta = eposta.trim().lowercase()
        if (!epostaGecerliMi(temizEposta)) {
            onTamamlandi("")
            return
        }

        auth.signInWithEmailAndPassword(temizEposta, mevcutSifre)
            .addOnSuccessListener { sonuc ->
                val kullanici = sonuc.user
                if (kullanici == null) {
                    onTamamlandi("")
                    return@addOnSuccessListener
                }
                kullanici.updatePassword(yeniSifre)
                    .addOnCompleteListener {
                        onTamamlandi(kullanici.uid)
                    }
            }
            .addOnFailureListener { hata ->
                if (hata is FirebaseAuthInvalidUserException) {
                    // E-posta yalnızca Firestore'da kayıtlıysa Firebase Auth hesabını yeni şifreyle oluştur
                    auth.createUserWithEmailAndPassword(temizEposta, yeniSifre)
                        .addOnSuccessListener { yeniSonuc ->
                            onTamamlandi(yeniSonuc.user?.uid ?: "")
                        }
                        .addOnFailureListener {
                            onTamamlandi("")
                        }
                } else {
                    onTamamlandi(aktifUidAl())
                }
            }
    }

    /**
     * Oturum açmış Firebase Auth kullanıcısının hesabını (yakın zamanlı şifre doğrulaması
     * sonrasında) kalıcı olarak siler.
     */
    fun aktifKullaniciyiSil(
        eposta: String,
        mevcutSifre: String,
        onBasarili: () -> Unit,
        onHata: (String) -> Unit
    ) {
        val temizEposta = eposta.trim().lowercase()
        if (!epostaGecerliMi(temizEposta)) {
            onBasarili()
            return
        }

        auth.signInWithEmailAndPassword(temizEposta, mevcutSifre)
            .addOnSuccessListener { sonuc ->
                val kullanici = sonuc.user
                if (kullanici == null) {
                    onBasarili()
                    return@addOnSuccessListener
                }
                kullanici.delete()
                    .addOnSuccessListener { onBasarili() }
                    .addOnFailureListener { hata -> onHata(hataMesajiniTurkcelestir(hata)) }
            }
            .addOnFailureListener { hata ->
                if (hata is FirebaseAuthInvalidUserException) {
                    // Kullanıcı Auth tarafında yoksa Firestore silme akışı engellenmez
                    onBasarili()
                } else {
                    onHata(hataMesajiniTurkcelestir(hata))
                }
            }
    }

    /**
     * Aktif Firebase Auth oturumunu kapatır.
     */
    fun oturumuKapat() {
        auth.signOut()
    }

    /**
     * Firebase Auth istisnalarını kullanıcı dostu Türkçe mesajlara çevirir.
     */
    private fun hataMesajiniTurkcelestir(hata: Exception): String {
        return when {
            hata is FirebaseAuthInvalidUserException ->
                "Bu e-posta adresine kayıtlı bir hesap bulunamadı."
            hata is FirebaseAuthInvalidCredentialsException ->
                "E-posta veya şifre bilgileri geçersiz."
            hata is FirebaseAuthUserCollisionException ->
                "Bu e-posta adresi başka bir hesapta zaten kullanılıyor."
            hata.message?.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) == true ->
                "E-posta ile giriş servisi henüz sunucuda aktif edilmemiş."
            else ->
                hata.localizedMessage ?: "Kimlik doğrulama sırasında bir hata oluştu."
        }
    }
}
