package com.example.sahamatik_lig.util

import android.app.Activity
import android.app.Application
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.ImageViewCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ViewAltNavigasyonBarBinding

/**
 * Tüm telefon ekran şekillerinde (tam ekran hareket çubuğu, klasik 3 tuşlu alt navigasyon,
 * kamera deliği / çentik, farklı en-boy oranları) üst başlık barı, özel alt menü barı ve
 * alt pencerelerin (BottomSheet) sistem çubuklarının altında ezilmesini önleyen yardımcı sınıf.
 */
object EkranKenarYardimcisi {

    /** Ana ekrandaki 3 ana sekmenin sabit tanımlayıcıları. */
    const val SEKME_SANTRA = 0
    const val SEKME_PROFILIM = 1
    const val SEKME_AYARLAR = 2

    /**
     * Uygulamadaki tüm alt ekranların (`LigDetailActivity`, `TakimDetailActivity`,
     * `MacDetailActivity`, `GuvenlikAyarlariActivity` vb.) her telefon şeklinde
     * üst kamera deliği/çentik ve alt 3 tuşlu/hareket çubuğu ile tam uyumlu çalışmasını sağlar.
     * (`MainActivity` kendi özel üst barını ve `Santra` alt navigasyon barını doğrudan yönetir.)
     */
    fun uygulamaGeneliSistemCubuguKorumasiKur(uygulama: Application) {
        uygulama.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

            override fun onActivityStarted(activity: Activity) {
                val sinifAdi = activity.javaClass.simpleName
                if (sinifAdi == "MainActivity" || sinifAdi == "SplashActivity") return

                val icerikKoku = activity.findViewById<View>(android.R.id.content) ?: return
                if (icerikKoku.getTag(R.id.ustBar) == true) return
                icerikKoku.setTag(R.id.ustBar, true)

                val ortakUstBar = icerikKoku.findViewById<View>(R.id.ustBar)
                val yogunluk = activity.resources.displayMetrics.density
                val dp12 = (12 * yogunluk).toInt()
                val dp16 = (16 * yogunluk).toInt()

                ViewCompat.setOnApplyWindowInsetsListener(icerikKoku) { gorunum, pencereler ->
                    val ustPay = pencereler.getInsets(
                        WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
                    )
                    val gezinme = pencereler.getInsets(
                        WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout()
                    )
                    if (ortakUstBar != null) {
                        val ustBosluk = if (ustPay.top > 0) ustPay.top + dp12 else dp16
                        ortakUstBar.setPadding(dp16, ustBosluk, dp16, dp16)
                    }
                    gorunum.setPadding(gezinme.left, 0, gezinme.right, gezinme.bottom)
                    pencereler
                }
                ViewCompat.requestApplyInsets(icerikKoku)
            }

            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /**
     * Ana ekranın üst başlık barına durum çubuğu/çentik (`statusBars + displayCutout`) payını,
     * alt navigasyon barına ise sistem alt çubuğu (`navigationBars`) payını dinamik uygular.
     *
     * Neden gerekli:
     * `targetSdk = 36` (Android 15/16) tam ekran (edge-to-edge) modunu zorunlu kıldığı için
     * sabit yükseklikli alt barlar telefonun hareket çizgisinin altında kalır. Bu metot 60dp'lik
     * sekme içeriğini koruyup sistem çubuğu yüksekliğini ek alt boşluk olarak ekler.
     */
    fun ustVeAltSistemBosluklariniUygula(
        kokGorunum: View,
        ustBar: View,
        altBar: View
    ) {
        val yogunluk = kokGorunum.resources.displayMetrics.density
        val dp12 = (12 * yogunluk).toInt()
        val dp16 = (16 * yogunluk).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(kokGorunum) { _, pencereler ->
            val ustPay = pencereler.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val altPay = pencereler.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout()
            )

            val ustBosluk = if (ustPay.top > 0) ustPay.top + dp12 else dp16
            ustBar.setPadding(dp16 + ustPay.left, ustBosluk, dp16 + ustPay.right, dp16)
            altBar.setPadding(altPay.left, 0, altPay.right, altPay.bottom)

            pencereler
        }
        ViewCompat.requestApplyInsets(kokGorunum)
    }

    /**
     * Alt pencerelerin (`BottomSheetDialog`) en alttaki kartlarının telefon hareket çubuğuna
     * yapışmaması için sistem alt boşluğunu ekler.
     */
    fun altPencereBoslugunuUygula(altPencereKoku: View) {
        val yogunluk = altPencereKoku.resources.displayMetrics.density
        val dp20 = (20 * yogunluk).toInt()
        val dp24 = (24 * yogunluk).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(altPencereKoku) { gorunum, pencereler ->
            val altPay = pencereler.getInsets(WindowInsetsCompat.Type.navigationBars())
            gorunum.setPadding(dp20, dp20, dp20, dp24 + altPay.bottom)
            pencereler
        }
        ViewCompat.requestApplyInsets(altPencereKoku)
    }

    /**
     * Özel 3 bölmeli alt navigasyon barındaki (`Santra • Profilim • Ayarlar`) seçili sekmenin
     * üst çizgisini, ikon rengini ve yazı rengini Açık/Koyu temaya göre günceller.
     */
    fun altSekmeGorunumunuGuncelle(
        altBarBinding: ViewAltNavigasyonBarBinding,
        seciliSekme: Int
    ) {
        val baglam = altBarBinding.root.context
        val aktifRenk = ContextCompat.getColor(baglam, R.color.altMenuAktif)
        val pasifRenk = ContextCompat.getColor(baglam, R.color.altMenuPasif)

        sekmeDurumuUygula(
            gosterge = altBarBinding.gostergeSantra,
            ikon = altBarBinding.ikonSantra,
            etiket = altBarBinding.etiketSantra,
            seciliMi = seciliSekme == SEKME_SANTRA,
            aktifRenk = aktifRenk,
            pasifRenk = pasifRenk
        )
        sekmeDurumuUygula(
            gosterge = altBarBinding.gostergeProfilim,
            ikon = altBarBinding.ikonProfilim,
            etiket = altBarBinding.etiketProfilim,
            seciliMi = seciliSekme == SEKME_PROFILIM,
            aktifRenk = aktifRenk,
            pasifRenk = pasifRenk
        )
        sekmeDurumuUygula(
            gosterge = altBarBinding.gostergeAyarlar,
            ikon = altBarBinding.ikonAyarlar,
            etiket = altBarBinding.etiketAyarlar,
            seciliMi = seciliSekme == SEKME_AYARLAR,
            aktifRenk = aktifRenk,
            pasifRenk = pasifRenk
        )
    }

    private fun sekmeDurumuUygula(
        gosterge: View,
        ikon: ImageView,
        etiket: TextView,
        seciliMi: Boolean,
        aktifRenk: Int,
        pasifRenk: Int
    ) {
        val hedefRenk = if (seciliMi) aktifRenk else pasifRenk
        gosterge.visibility = if (seciliMi) View.VISIBLE else View.INVISIBLE
        ImageViewCompat.setImageTintList(ikon, ColorStateList.valueOf(hedefRenk))
        etiket.setTextColor(hedefRenk)
    }
}
