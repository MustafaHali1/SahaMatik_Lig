# SahaMatik Lig — ProGuard / R8 Kuralları

# Firestore ve Serializable veri modellerini koru (alan adları bulut eşleşmesi için zorunlu)
-keep class com.example.sahamatik_lig.model.** { *; }
-keepclassmembers class com.example.sahamatik_lig.model.** { *; }

# Serializable ve Enum sınıflarının yansıma (reflection) bilgilerini koru
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Crashlytics ve hata raporlarında satır numaralarını koru
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
