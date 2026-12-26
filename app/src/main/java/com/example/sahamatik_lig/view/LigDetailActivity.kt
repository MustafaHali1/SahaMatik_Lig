package com.example.sahamatik_lig.view

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.sahamatik_lig.databinding.ActivityLigDetailBinding

class LigDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLigDetailBinding
    private lateinit var siralamaFragment: SiralamaFragment
    private lateinit var maclarFragment: MaclarFragment
    private lateinit var istatistiklerFragment: IstatistiklerFragment
    private lateinit var elemeAgaciFragment: ElemeAgaciFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLigDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val ligAdi = intent.getStringExtra("LIG_ADI") ?: "LIG DETAY"
        val formatTipi = intent.getStringExtra("FORMAT_TIPI") ?: "KLASIK"
        val takimlar = intent.getStringArrayListExtra("TAKIMLAR") ?: arrayListOf()

        @Suppress("UNCHECKED_CAST")
        val gruplarMap = com.example.sahamatik_lig.util.VeriTasimaYardimcisi
            .intenttenOku(intent, "GRUPLAR_MAP", HashMap::class.java) as? HashMap<String, ArrayList<String>>

        binding.tvLigTitle.text = ligAdi

        binding.tvBack.setOnClickListener { finish() }

        if (formatTipi == "GRUP" && gruplarMap != null) {
            siralamaFragment = SiralamaFragment.newInstanceGrup(gruplarMap, ligAdi)
            maclarFragment = MaclarFragment.newInstanceGrup(gruplarMap, ligAdi)
        } else {
            siralamaFragment = SiralamaFragment.newInstance(takimlar, ligAdi)
            maclarFragment = MaclarFragment.newInstance(takimlar, ligAdi)
        }

        istatistiklerFragment = IstatistiklerFragment.newInstance(ligAdi)
        val toplamTakim = gruplarMap?.values?.sumOf { it.size } ?: takimlar.size
        elemeAgaciFragment = ElemeAgaciFragment.newInstance(ligAdi, formatTipi, toplamTakim)

        // Yalnızca grup turnuvasında veya Play-Off seçeneği açılmış klasik liglerde Eleme sekmesini göster
        if (formatTipi == "GRUP") {
            binding.sekmeEleme.visibility = View.VISIBLE
        } else {
            com.example.sahamatik_lig.model.KadroRepository.ligGetir(ligAdi) { lig ->
                if (lig?.elemeAktifMi == true) {
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            binding.sekmeEleme.visibility = View.VISIBLE
                        }
                    }
                }
            }
        }

        replaceFragment(siralamaFragment)
        setButtonSelected(0)

        binding.btnSiralama.setOnClickListener {
            replaceFragment(siralamaFragment)
            setButtonSelected(0)
        }

        binding.btnMaclar.setOnClickListener {
            replaceFragment(maclarFragment)
            setButtonSelected(1)
        }

        binding.btnIstatistik.setOnClickListener {
            replaceFragment(istatistiklerFragment)
            setButtonSelected(2)
        }

        binding.btnEleme.setOnClickListener {
            elemeSekmesiniAc()
        }
    }

    /**
     * Maçlar sekmesinden veya üst sekmeden Eleme Ağacı fragmentını açar.
     */
    fun elemeSekmesiniAc() {
        binding.sekmeEleme.visibility = View.VISIBLE
        replaceFragment(elemeAgaciFragment)
        setButtonSelected(3)
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }

    private fun setButtonSelected(sekmeIndex: Int) {
        val aktifRenk = androidx.core.content.ContextCompat.getColor(this, com.example.sahamatik_lig.R.color.ustBarMetin)
        val pasifRenk = androidx.core.content.ContextCompat.getColor(this, com.example.sahamatik_lig.R.color.textLight)

        // Sıralama (0)
        binding.btnSiralama.setTextColor(if (sekmeIndex == 0) aktifRenk else pasifRenk)
        binding.indicatorSiralama.visibility = if (sekmeIndex == 0) View.VISIBLE else View.INVISIBLE

        // Maçlar (1)
        binding.btnMaclar.setTextColor(if (sekmeIndex == 1) aktifRenk else pasifRenk)
        binding.indicatorMaclar.visibility = if (sekmeIndex == 1) View.VISIBLE else View.INVISIBLE

        // İstatistikler (2)
        binding.btnIstatistik.setTextColor(if (sekmeIndex == 2) aktifRenk else pasifRenk)
        binding.indicatorIstatistik.visibility = if (sekmeIndex == 2) View.VISIBLE else View.INVISIBLE

        // Eleme (3)
        binding.btnEleme.setTextColor(if (sekmeIndex == 3) aktifRenk else pasifRenk)
        binding.indicatorEleme.visibility = if (sekmeIndex == 3) View.VISIBLE else View.INVISIBLE
    }
}