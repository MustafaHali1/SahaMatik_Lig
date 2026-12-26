package com.example.sahamatik_lig.view

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ActivityElemeAgaciBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Mac
import com.example.sahamatik_lig.util.ElemeMotoru

/**
 * Grup turnuvaları ve eleme usulü klasik ligler için Çeyrek Final, Yarı Final,
 * Final ve Şampiyon durumunu gösteren profesyonel eleme ağacı (bracket) ekranı.
 */
class ElemeAgaciActivity : AppCompatActivity() {

    private lateinit var binding: ActivityElemeAgaciBinding
    private var ligAdi: String = ""
    private var formatTipi: String = "GRUP"
    private var elemeMaclari: ArrayList<Mac> = arrayListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityElemeAgaciBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ligAdi = intent.getStringExtra("LIG_ADI") ?: ""
        formatTipi = intent.getStringExtra("FORMAT_TIPI") ?: "GRUP"

        @Suppress("UNCHECKED_CAST")
        val gelenMaclar = com.example.sahamatik_lig.util.VeriTasimaYardimcisi
            .intenttenOku(intent, "ELEME_MACLARI", ArrayList::class.java) as? ArrayList<Mac>
        if (gelenMaclar != null) {
            elemeMaclari = gelenMaclar
        }

        binding.ustBar.tvOrtakBaslik.text = if (ligAdi.isNotBlank()) {
            "$ligAdi • ${getString(R.string.eleme_agaci_baslik)}"
        } else {
            getString(R.string.eleme_agaci_baslik)
        }
        binding.ustBar.btnOrtakGeri.setOnClickListener { finish() }

        agaciCiz()
    }

    override fun onResume() {
        super.onResume()
        if (ligAdi.isNotBlank()) {
            sunucudanElemeSkorlariniYenile()
        }
    }

    /**
     * Maç detayından dönüldüğünde Firestore'daki güncel eleme skorlarını ve
     * otomatik üretilen bir sonraki turu ekrana yansıtır.
     */
    private fun sunucudanElemeSkorlariniYenile() {
        KadroRepository.macSonuclariYukle(ligAdi, onResult = { sonuclar ->
            val guncelListe = ArrayList<Mac>(elemeMaclari)
            for (sonuc in sonuclar.filter { it.hafta >= ElemeMotoru.HAFTA_CEYREK_FINAL }) {
                val mevcut = guncelListe.find {
                    it.id == sonuc.macId || (it.hafta == sonuc.hafta && it.takim1 == sonuc.takim1 && it.takim2 == sonuc.takim2)
                }
                if (mevcut != null) {
                    if (sonuc.isOynandi) {
                        mevcut.skor1 = sonuc.skor1
                        mevcut.skor2 = sonuc.skor2
                        mevcut.isOynandi = true
                    }
                } else {
                    guncelListe.add(
                        Mac(
                            id = sonuc.macId,
                            hafta = sonuc.hafta,
                            takim1 = sonuc.takim1,
                            takim2 = sonuc.takim2,
                            skor1 = if (sonuc.isOynandi) sonuc.skor1 else null,
                            skor2 = if (sonuc.isOynandi) sonuc.skor2 else null,
                            isOynandi = sonuc.isOynandi
                        )
                    )
                }
            }
            while (true) {
                val sonraki = ElemeMotoru.sonrakiElemeTurunuUret(emptyMap(), guncelListe)
                if (sonraki.isEmpty()) break
                var eklendi = false
                for (m in sonraki) {
                    if (guncelListe.none { it.id == m.id }) {
                        guncelListe.add(m)
                        eklendi = true
                    }
                }
                if (!eklendi) break
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    elemeMaclari = guncelListe
                    agaciCiz()
                }
            }
        })
    }

    private fun agaciCiz() {
        binding.containerElemeTurlari.removeAllViews()
        if (elemeMaclari.isEmpty()) {
            binding.tvElemeBos.visibility = View.VISIBLE
            binding.kartSampiyon.visibility = View.GONE
            return
        }
        binding.tvElemeBos.visibility = View.GONE

        // Final oynandıysa şampiyonu göster
        val finalMac = elemeMaclari.firstOrNull { it.hafta == ElemeMotoru.HAFTA_FINAL && it.isOynandi }
        if (finalMac != null && finalMac.skor1 != null && finalMac.skor2 != null) {
            val sampiyon = if ((finalMac.skor2 ?: 0) > (finalMac.skor1 ?: 0)) finalMac.takim2 else finalMac.takim1
            binding.tvSampiyonTakim.text = sampiyon
            binding.kartSampiyon.visibility = View.VISIBLE
        } else {
            binding.kartSampiyon.visibility = View.GONE
        }

        val turlar = elemeMaclari.groupBy { it.hafta }.toSortedMap()
        for ((hafta, turMaclari) in turlar) {
            val baslikMetni = when (hafta) {
                ElemeMotoru.HAFTA_CEYREK_FINAL -> getString(R.string.tur_ceyrek_final)
                ElemeMotoru.HAFTA_YARI_FINAL -> getString(R.string.tur_yari_final)
                ElemeMotoru.HAFTA_FINAL -> getString(R.string.tur_final)
                else -> getString(R.string.tur_hafta, hafta)
            }

            // Tur Başlığı
            val baslikSatir = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 12, 0, 12)
                addView(View(this@ElemeAgaciActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(10, 36)
                    setBackgroundColor(ContextCompat.getColor(this@ElemeAgaciActivity, R.color.accentGold))
                })
                addView(TextView(this@ElemeAgaciActivity).apply {
                    text = baslikMetni
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@ElemeAgaciActivity, R.color.textDark))
                    setPadding(20, 0, 0, 0)
                })
            }
            binding.containerElemeTurlari.addView(baslikSatir)

            for (mac in turMaclari) {
                binding.containerElemeTurlari.addView(eslesmeKartiOlustur(mac))
            }
        }
    }

    private fun eslesmeKartiOlustur(mac: Mac): View {
        val s1 = mac.skor1
        val s2 = mac.skor2
        val t1Kazandi = mac.isOynandi && s1 != null && s2 != null && s1 >= s2
        val t2Kazandi = mac.isOynandi && s1 != null && s2 != null && s2 > s1

        val kart = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_oyuncu_kart)
            setPadding(36, 28, 36, 28)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 20
            }
            setOnClickListener {
                val intent = Intent(this@ElemeAgaciActivity, MacDetailActivity::class.java).apply {
                    putExtra("EV_TAKIM", mac.takim1)
                    putExtra("DEP_TAKIM", mac.takim2)
                    putExtra("LIG_ADI", ligAdi)
                    putExtra("FORMAT_TIPI", formatTipi)
                    putExtra("MAC_ID", mac.id)
                    putExtra("HAFTA", mac.hafta)
                    if (mac.isOynandi) {
                        putExtra("EV_SKOR", mac.skor1 ?: 0)
                        putExtra("DEP_SKOR", mac.skor2 ?: 0)
                    }
                }
                startActivity(intent)
            }
        }

        fun takimSatiriOlustur(takimAdi: String, skor: Int?, kazandiMi: Boolean): View {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6, 0, 6)
                addView(TextView(this@ElemeAgaciActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    text = takimAdi
                    textSize = 15f
                    setTypeface(null, if (kazandiMi) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(
                        ContextCompat.getColor(
                            this@ElemeAgaciActivity,
                            if (kazandiMi) R.color.successGreen else R.color.textDark
                        )
                    )
                })
                addView(TextView(this@ElemeAgaciActivity).apply {
                    text = if (mac.isOynandi && skor != null) skor.toString() else "-"
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            this@ElemeAgaciActivity,
                            if (kazandiMi) R.color.accentGold else R.color.textSecondary
                        )
                    )
                })
            }
        }

        kart.addView(takimSatiriOlustur(mac.takim1, s1, t1Kazandi))
        kart.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2).apply {
                topMargin = 8
                bottomMargin = 8
            }
            setBackgroundColor(ContextCompat.getColor(this@ElemeAgaciActivity, R.color.inceKenarlik))
        })
        kart.addView(takimSatiriOlustur(mac.takim2, s2, t2Kazandi))
        return kart
    }

}
