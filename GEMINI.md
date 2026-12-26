# SahaMatik Lig — Kodlama, Mimari ve Tasarım Anayasası

Bu dosya **SahaMatik Lig** projesindeki hem **mevcut kodların iyileştirilmesi** hem de **yeni yazılacak tüm kodlar** için bağlayıcı kuralları tanımlar.

---

## 1. %100 Türkçe Kodlama Kuralı
- Tüm yeni sınıf, arayüz, fonksiyon, parametre, değişken, paket ve kaynak (`layout`, `drawable`, `string`) isimleri tutarlı biçimde **Türkçe** yazılır (ör. `SifreYoneticisi`, `MacOlayi`, `OyuncuDetayEkrani`).
- Mevcut kodlara dokunuldukça İngilizce/melez isimler (`detail`, `helper`, `repository`, `adapter` vb.) kademeli olarak Türkçe karşılıklarına geçirilir.
- Yalnızca Android, Kotlin ve Firebase kütüphanelerinin zorunlu framework API isimleri (`onCreate`, `ViewModel`, `StateFlow`, `RecyclerView`) olduğu gibi bırakılır.

---

## 2. Activity ve Fragment'larda Mimari Yasak (Sıfır İş Mantığı)
- `Activity` ve `Fragment` sınıfları **yalnızca arayüzü çizer**, kullanıcı etkileşimlerini `ViewModel` veya ilgili yönetici/depo sınıflarına iletir ve durum (`State`) gözlemler.
- Ekran sınıflarının içinde **asla** şunlar bulunmaz:
  - Doğrudan Firebase/Firestore sorguları (`FirebaseFirestore.getInstance()` vb.)
  - Doğrudan `SharedPreferences` okuma/yazma işlemleri
  - Şifre doğrulama, reyting hesabı, fikstür algoritması gibi iş mantıkları
  - Uzun ve karmaşık `AlertDialog` / animasyon kurulumları (bunlar `sunum/tasarim` veya ilgili yardımcı sınıflara çıkarılır).

---

## 3. Bol ve Anlamlı Türkçe Yorum Satırları
- Her yeni veya düzenlenen sınıfın üstünde sorumluluğunu açıklayan **Türkçe KDoc (`/** ... */`)** bulunmalıdır.
- Her fonksiyonun ne yaptığını, aldığı parametreleri ve döndürdüğü sonucu açıklayan Türkçe yorum satırı yazılmalıdır.
- Kritik iş kuralları, güvenlik kontrolleri ve karmaşık algoritmalarda **"ne"** yapıldığı değil **"neden"** öyle yapıldığı satır içi yorumlarla açıklanmalıdır.

---

## 4. Clean Code (Temiz Kod) Disiplini
- **Tek Sorumluluk İlkesi (SRP):** Bir sınıf veya fonksiyon yalnızca tek bir işten sorumlu olmalıdır. Dev ("God Object") sınıflar yazılmaz; mevcut büyük sınıflar (`KadroRepository`, `MacDetailActivity` vb.) parçalara ayrılır.
- **Kod Tekrarına Son (DRY):** Aynı doğrulama, dialog veya veri dönüştürme mantığı birden fazla yerde tekrarlanmaz; ortak yardımcıya çıkarılır.
- **Sığ İç İçe Yapı:** Derin `if-else` blokları yerine **erken `return`** kullanılır.
- **Test Edilebilirlik:** İş mantığı (`ReytingMotoru`, `SifreYoneticisi`, `FiksturMotoru`) Android `Context`'inden bağımsız saf Kotlin olarak yazılır ve birim testleriyle doğrulanır.

---

## 5. Güvenlik ve Veri Bütünlüğü Kuralları
- **Düz Metin Şifre Yasağı:** Şifreler hiçbir zaman ne Firestore'da ne de cihaz içi `SharedPreferences` içinde düz metin olarak saklanamaz. Tüm şifreler **PBKDF2WithHmacSHA256 + rastgele tuz (salt)** ile tek yönlü özetlenerek (hash) saklanır.
- **Bulut–Cihaz Senkronizasyonu:** Uygulama açılışında yerel oturum varsa buluttan hesap varlığı doğrulanır; buluttan silinmiş hesaplar cihazdan otomatik olarak temizlenir.
- **Dış Sistem Kontratı:** Maç olayları (`GOL`, `ASIST`, `SARI_KART`, `KIRMIZI_KART` vb.) ileride bağlanacak **Harici Hakem Uygulaması** ve **Kamera / Görüntü İşleme (CV)** sistemleriyle uyumlu olacak şekilde benzersiz `olayId`, `kaynak` ve zaman damgası mantığıyla tasarlanır.

---

## 6. Anti-AI-Slop Tasarım Kuralı (Front-End Standartları)
- Kullanıcıya görünen metinlerde, başlıklarda ve butonlarda yapay emoji yağmuru (`🔒`, `⚡`, `🎯`, `🔥` vb.) **kullanılmaz**. Gerekli yerlerde sade ve tutarlı **vektör ikonlar** (`drawable/*.xml`) tercih edilir.
- Jenerik mor-mavi gradient'ler, abartılı gölgeler ve yapay kutlama metinleri yerine **SofaScore / FotMob** çizgisinde ciddi, yüksek kontrastlı, veri odaklı bir spor uygulaması estetiği uygulanır.
- Tüm boşluklar `4dp / 8dp / 16dp / 24dp` ızgarasına uyar.
