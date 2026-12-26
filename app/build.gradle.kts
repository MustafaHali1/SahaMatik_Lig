plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.sahamatik_lig"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.sahamatik_lig"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    viewBinding {
        enable = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.recyclerview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation("androidx.fragment:fragment-ktx:1.6.2")

    // Firebase BoM (Versiyon uyumunu otomatik yönetir)
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))

    // Firestore (Bulut Veritabanı)
    implementation("com.google.firebase:firebase-firestore-ktx")

    // Firebase Authentication (E-posta şifre sıfırlama ve kimlik oturumu)
    implementation("com.google.firebase:firebase-auth-ktx")

    // Biyometrik Doğrulama (Parmak izi / Yüz kilidi - cihaz içi 0 TL)
    implementation("androidx.biometric:biometric:1.1.0")

    // İsteğe bağlı Analytics
    implementation("com.google.firebase:firebase-analytics")

    // Google ML Kit Face Detection (Yüz Fotoğrafı Doğrulama)
    implementation("com.google.mlkit:face-detection:16.1.7")
}