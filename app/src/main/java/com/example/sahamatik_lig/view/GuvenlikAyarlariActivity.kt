package com.example.sahamatik_lig.view

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ActivityGuvenlikAyarlariBinding
import com.example.sahamatik_lig.util.GuvenlikIslemleriYardimcisi

/**
 * Şifre değiştirme, kurtarma e-postası bağlama ve parmak izi uygulama kilidinin
 * yönetildiği alt güvenlik ekranı.
 *
 * Mimari Kural (GEMINI.md):
 * - Ana Ayarlar ekranında hassas şifre/kilit kontrollerinin açıkta durmaması için
 *   ayrı bir alt ekran olarak ayrıştırılmıştır.
 * - Bu Activity içinde sıfır iş mantığı yer alır; yalnızca arayüzü çizer ve etkileşimleri
 *   [GuvenlikIslemleriYardimcisi] sınıfına iletir.
 */
class GuvenlikAyarlariActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGuvenlikAyarlariBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGuvenlikAyarlariBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.ustBar.tvOrtakBaslik.text = getString(R.string.guvenlik_ekrani_baslik)
        binding.ustBar.btnOrtakGeri.setOnClickListener { finish() }

        etkilesimleriBagla()
        ekraniGuncelle()
    }

    override fun onResume() {
        super.onResume()
        ekraniGuncelle()
    }

    /**
     * Satır tıklamalarını [GuvenlikIslemleriYardimcisi] iş akışlarına bağlar.
     */
    private fun etkilesimleriBagla() {
        binding.satirSifreDegistir.setOnClickListener {
            GuvenlikIslemleriYardimcisi.sifreDegistirmeBulutuGoster(this) {
                ekraniGuncelle()
            }
        }

        binding.satirKurtarmaEpostasi.setOnClickListener {
            GuvenlikIslemleriYardimcisi.kurtarmaEpostasiBulutuGoster(this) {
                ekraniGuncelle()
            }
        }

        binding.satirBiyometrikKilit.setOnClickListener {
            GuvenlikIslemleriYardimcisi.biyometrikKilidiDegistir(this) { kesinDurum ->
                binding.anahtarBiyometrik.isChecked = kesinDurum
            }
        }

        binding.satirHesabiSil.setOnClickListener {
            GuvenlikIslemleriYardimcisi.hesapSilmeAkisiBaslat(this)
        }
    }

    /**
     * Güncel kurtarma e-postası ve parmak izi kilidi durumunu ekrana yansıtır.
     */
    private fun ekraniGuncelle() {
        val durum = GuvenlikIslemleriYardimcisi.ekranDurumuOlustur(this)
        binding.tvKurtarmaEpostasi.text = durum.kurtarmaEpostasiOzeti
        binding.anahtarBiyometrik.isChecked = durum.biyometrikAcikMi
    }
}
