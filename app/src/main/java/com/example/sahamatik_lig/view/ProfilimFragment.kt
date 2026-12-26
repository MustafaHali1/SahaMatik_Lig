package com.example.sahamatik_lig.view

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.sahamatik_lig.databinding.FragmentProfilimBinding
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.util.ProfilIslemleriYardimcisi

/**
 * Alt navigasyon barındaki `Profilim` sekmesini çizen Fragment sınıfı.
 *
 * Mimari Kural (GEMINI.md):
 * - Bu Fragment içinde sıfır iş mantığı ve sıfır Firestore/SharedPreferences erişimi yer alır.
 * - Tüm veri yükleme, istatistik doğrulama ve fotoğraf seçme akışı [ProfilIslemleriYardimcisi]
 *   üzerinden yürütülür.
 */
class ProfilimFragment : Fragment() {

    private var _binding: FragmentProfilimBinding? = null
    private val binding: FragmentProfilimBinding
        get() = _binding!!

    private lateinit var gorselSecici: ImagePickerHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gorselSecici = ImagePickerHelper(this)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfilimBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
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

    /**
     * Sekme görünür olduğunda veya oturum değiştiğinde profil verisini tazeler.
     */
    fun ekraniYenile() {
        val mevcutBinding = _binding ?: return
        val ustActivity = activity as? AppCompatActivity ?: return

        ProfilIslemleriYardimcisi.kendiProfilSekmesiniBagla(
            activity = ustActivity,
            binding = mevcutBinding.profilIcerik,
            gorselSecici = gorselSecici,
            onGirisIstendi = {
                (ustActivity as? MainActivity)?.profilOlusturmaPenceresiniAc()
            }
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
