package com.example.sahamatik_lig.util

import android.content.Intent
import android.os.Build
import android.os.Bundle
import java.io.Serializable

/**
 * Android API 33+ ve eski API sürümleri arasında tip güvenli, uyarı üretmeyen
 * [Serializable] nesne okuma yardımcılarını sağlar.
 */
object VeriTasimaYardimcisi {

    /**
     * [Intent] içinden tip güvenli [Serializable] nesne okur.
     */
    fun <T : Serializable> intenttenOku(intent: Intent, anahtar: String, sinif: Class<T>): T? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(anahtar, sinif)
        } else {
            @Suppress("DEPRECATION", "UNCHECKED_CAST")
            intent.getSerializableExtra(anahtar) as? T
        }
    }

    /**
     * [Bundle] içinden tip güvenli [Serializable] nesne okur.
     */
    fun <T : Serializable> bundledanOku(bundle: Bundle, anahtar: String, sinif: Class<T>): T? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bundle.getSerializable(anahtar, sinif)
        } else {
            @Suppress("DEPRECATION", "UNCHECKED_CAST")
            bundle.getSerializable(anahtar) as? T
        }
    }
}
