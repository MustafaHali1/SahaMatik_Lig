package com.example.sahamatik_lig

import android.app.Application
import com.example.sahamatik_lig.model.UygulamaAyarDeposu
import com.example.sahamatik_lig.util.EkranKenarYardimcisi

/**
 * SahaMatik uygulama başlangıç sınıfı.
 *
 * İlk ekran çizilmeden önce kullanıcının kayıtlı görünüm temasını (Açık / Koyu / Sistem)
 * devreye alır ve tüm telefon ekran şekilleri için sistem çubuğu korumasını başlatır.
 */
class SahaMatikApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UygulamaAyarDeposu.kayitliTemayiUygula(this)
        EkranKenarYardimcisi.uygulamaGeneliSistemCubuguKorumasiKur(this)
    }
}
