package com.example.sahamatik_lig.view

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ActivityOyuncuDetailBinding
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.util.ProfilIslemleriYardimcisi

/**
 * Kadro veya istatistik listelerinden seçilen bir oyuncunun profil ve kariyer detaylarını
 * gösteren ekran sınıfı.
 *
 * Mimari Kural (GEMINI.md):
 * - Bu Activity içinde hiçbir veritabanı sorgusu, istatistik hesabı veya AlertDialog kurulumu
 *   bulunmaz; tüm iş mantığı [ProfilIslemleriYardimcisi] tarafından yürütülür.
 */
class OyuncuDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOyuncuDetailBinding
    private lateinit var gorselSecici: ImagePickerHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOyuncuDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        gorselSecici = ImagePickerHelper(this)

        binding.ustBar.tvOrtakBaslik.text = getString(R.string.oyuncu_profili_baslik)
        binding.ustBar.btnOrtakGeri.setOnClickListener { finish() }

        ProfilIslemleriYardimcisi.oyuncuDetayEkraniniBagla(
            activity = this,
            intent = intent,
            binding = binding.profilIcerik,
            gorselSecici = gorselSecici
        )
    }
}
