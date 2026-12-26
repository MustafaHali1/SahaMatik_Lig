package com.example.sahamatik_lig.view

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.sahamatik_lig.databinding.FragmentAyarlarBinding
import com.example.sahamatik_lig.util.AyarlarIslemleriYardimcisi

/**
 * Alt navigasyon barındaki `Ayarlar` sekmesini çizen Fragment sınıfı.
 *
 * Mimari Kural (GEMINI.md):
 * - Bu Fragment içinde hiçbir iş mantığı, doğrudan veritabanı sorgusu, SharedPreferences
 *   erişimi veya AlertDialog kurulumu yer almaz.
 * - Tüm etkileşimler ve durum üretimi [AyarlarIslemleriYardimcisi] üzerinden yönetilir.
 */
class AyarlarFragment : Fragment() {

    private var _binding: FragmentAyarlarBinding? = null
    private val binding: FragmentAyarlarBinding
        get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAyarlarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        etkilesimleriBagla()
        ekraniYenile()
    }

    override fun onResume() {
        super.onResume()
        ekraniYenile()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            ekraniYenile()
        }
    }

    private fun etkilesimleriBagla() {
        binding.satirDilSecimi.setOnClickListener {
            val ustActivity = activity as? AppCompatActivity ?: return@setOnClickListener
            AyarlarIslemleriYardimcisi.dilSecimBulutuGoster(ustActivity) { ekraniYenile() }
        }

        binding.satirTemaSecimi.setOnClickListener {
            val ustActivity = activity as? AppCompatActivity ?: return@setOnClickListener
            AyarlarIslemleriYardimcisi.temaSecimBulutuGoster(ustActivity) { ekraniYenile() }
        }

        binding.satirHesapGirisYap.setOnClickListener {
            (activity as? MainActivity)?.profilOlusturmaPenceresiniAc()
        }

        binding.satirGuvenlikVeGiris.setOnClickListener {
            val ustActivity = activity as? AppCompatActivity ?: return@setOnClickListener
            AyarlarIslemleriYardimcisi.guvenlikVeGirisEkraniAc(ustActivity)
        }

        binding.satirOturumuKapat.setOnClickListener {
            val ustActivity = activity as? AppCompatActivity ?: return@setOnClickListener
            AyarlarIslemleriYardimcisi.oturumuKapat(ustActivity)
        }

        binding.satirGizlilikPolitikasi.setOnClickListener {
            val ustActivity = activity as? AppCompatActivity ?: return@setOnClickListener
            AyarlarIslemleriYardimcisi.gizlilikPolitikasiniAc(ustActivity)
        }
    }

    /**
     * Güncel dil, tema ve oturum durumunu ekrana yansıtır.
     */
    fun ekraniYenile() {
        val mevcutBinding = _binding ?: return
        val ustActivity = activity as? AppCompatActivity ?: return
        val durum = AyarlarIslemleriYardimcisi.ekranDurumuOlustur(ustActivity)

        mevcutBinding.tvSeciliDil.text = durum.seciliDilMetni
        mevcutBinding.tvSeciliTema.text = durum.seciliTemaMetni

        mevcutBinding.satirHesapGirisYap.visibility = if (durum.oturumAcikMi) View.GONE else View.VISIBLE
        mevcutBinding.satirGuvenlikVeGiris.visibility = if (durum.oturumAcikMi) View.VISIBLE else View.GONE
        mevcutBinding.ayiriciOturum.visibility = if (durum.oturumAcikMi) View.VISIBLE else View.GONE
        mevcutBinding.satirOturumuKapat.visibility = if (durum.oturumAcikMi) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
