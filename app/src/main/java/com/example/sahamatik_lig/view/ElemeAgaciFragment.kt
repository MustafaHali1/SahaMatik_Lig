package com.example.sahamatik_lig.view

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.FragmentElemeAgaciBinding
import com.example.sahamatik_lig.model.KadroRepository
import com.example.sahamatik_lig.model.Mac
import com.example.sahamatik_lig.util.ElemeMotoru
import com.example.sahamatik_lig.util.SecimBulutuYardimcisi
import com.example.sahamatik_lig.util.YetkiKontrolu

/**
 * Örnek videodaki SofaScore/FotMob yapısıyla birebir uyumlu, SahaMatik koyu yeşil & altın
 * renk paletini koruyan Eleme Ağacı sekmesi.
 */
class ElemeAgaciFragment : Fragment() {

    private var _binding: FragmentElemeAgaciBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LigViewModel by activityViewModels()

    private var ligAdi: String = ""
    private var formatTipi: String = "GRUP"
    private var takimSayisi: Int = 0
    private var yoneticiMi: Boolean = false
    private var seciliTurHaftasi: Int = -1

    private val macDetayBaslatici = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { sonuc ->
        val data = sonuc.data
        if (sonuc.resultCode == Activity.RESULT_OK && data != null) {
            val macId = data.getIntExtra("MAC_ID", -1)
            val evSkor = data.getIntExtra("EV_SKOR", 0)
            val depSkor = data.getIntExtra("DEP_SKOR", 0)
            if (macId != -1) {
                val mac = viewModel.macListesi.find { it.id == macId }
                if (mac != null) {
                    viewModel.skorGuncelle(mac, evSkor, depSkor)
                    agaciCiz()
                }
            }
        }
    }

    companion object {
        private const val ARG_LIG_ADI = "lig_adi"
        private const val ARG_FORMAT = "format_tipi"
        private const val ARG_TAKIM_SAYISI = "takim_sayisi"

        @JvmStatic
        fun newInstance(ligAdi: String, formatTipi: String, takimSayisi: Int) =
            ElemeAgaciFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_LIG_ADI, ligAdi)
                    putString(ARG_FORMAT, formatTipi)
                    putInt(ARG_TAKIM_SAYISI, takimSayisi)
                }
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            ligAdi = it.getString(ARG_LIG_ADI, "")
            formatTipi = it.getString(ARG_FORMAT, "GRUP")
            takimSayisi = it.getInt(ARG_TAKIM_SAYISI, 0)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentElemeAgaciBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (ligAdi.isNotEmpty()) {
            KadroRepository.ligGetir(ligAdi) { lig ->
                val baglam = context ?: return@ligGetir
                yoneticiMi = YetkiKontrolu.ligYoneticisiMi(baglam, lig)
                if (takimSayisi == 0 && lig != null) {
                    takimSayisi = lig.takimsayisi
                }
                viewModel.ligSonuElemeAktifMi = lig?.elemeAktifMi == true
                viewModel.elemeByeTakimlari = lig?.elemeByeTakimlari ?: emptyList()
                activity?.runOnUiThread {
                    if (isAdded && _binding != null) agaciCiz()
                }
            }
            viewModel.skorlariFirestoredenYukle(ligAdi)
        }

        binding.btnFragElemeBaslat.setOnClickListener {
            elemeKuraliSeciminiAc()
        }

        viewModel.skorYuklendi.observe(viewLifecycleOwner) { yuklendi ->
            if (yuklendi) agaciCiz()
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) agaciCiz()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun dp(deger: Int): Int = (deger * resources.displayMetrics.density).toInt()

    private fun elemeKuraliSeciminiAc() {
        val act = activity as? AppCompatActivity ?: return
        SecimBulutuYardimcisi.elemeBaslatmaBulutuGoster(
            activity = act,
            toplamTakim = takimSayisi,
            altiliAdaylariGetir = { viewModel.altiliElemeAdaylariniGetir() }
        ) { hedefTakimSayisi, byeTakimlar ->
            viewModel.elemeTurunuBaslat(hedefTakimSayisi, byeTakimlar)
            agaciCiz()
        }
    }

    private fun agaciCiz() {
        val binding = _binding ?: return
        binding.frameAgacKok.baglantilariAyarla(emptyList())

        val elemeMaclari = viewModel.macListesi.filter { it.hafta >= ElemeMotoru.HAFTA_CEYREK_FINAL }
        if (elemeMaclari.isEmpty()) {
            binding.scrollTurHaplari.visibility = View.GONE
            binding.scrollDikeyAgac.visibility = View.GONE
            binding.layoutElemeBos.visibility = View.VISIBLE
            val hazirMi = yoneticiMi && viewModel.grupElemeSecimineHazirMi()
            binding.btnFragElemeBaslat.visibility = if (hazirMi) View.VISIBLE else View.GONE
            return
        }

        binding.layoutElemeBos.visibility = View.GONE
        binding.scrollTurHaplari.visibility = View.VISIBLE
        binding.scrollDikeyAgac.visibility = View.VISIBLE

        val ceyrekMaclar = elemeMaclari.filter { it.hafta == ElemeMotoru.HAFTA_CEYREK_FINAL }
        val yariMaclar = elemeMaclari.filter { it.hafta == ElemeMotoru.HAFTA_YARI_FINAL }
        val finalMac = elemeMaclari.firstOrNull { it.hafta == ElemeMotoru.HAFTA_FINAL }

        val turlar = mutableListOf<Int>()
        if (ceyrekMaclar.isNotEmpty()) turlar.add(ElemeMotoru.HAFTA_CEYREK_FINAL)
        if (yariMaclar.isNotEmpty() || ceyrekMaclar.isNotEmpty()) turlar.add(ElemeMotoru.HAFTA_YARI_FINAL)
        turlar.add(ElemeMotoru.HAFTA_FINAL)

        if (seciliTurHaftasi !in turlar) {
            seciliTurHaftasi = turlar.first()
        }

        binding.layoutTurlarYatay.removeAllViews()
        val sutunGorunumleri = LinkedHashMap<Int, LinearLayout>()
        val turKartlari = LinkedHashMap<Int, List<View>>()

        // Sabit kart yüksekliği ile üst turları alt tur çiftlerinin TAM ORTASINA hizala
        val kartYuksekligiDp = 76
        val ciftAraBoslukDp = 12
        val grupAraBoslukDp = 28

        for ((indeks, hafta) in turlar.withIndex()) {
            val sutun = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    dp(if (hafta == ElemeMotoru.HAFTA_FINAL) 295 else 270),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (indeks > 0) marginStart = dp(26)
                }
            }
            sutunGorunumleri[hafta] = sutun
            binding.layoutTurlarYatay.addView(sutun)

            when (hafta) {
                ElemeMotoru.HAFTA_CEYREK_FINAL -> {
                    val kartlar = ceyrekMaclar.mapIndexed { idx, mac ->
                        val altBosluk = if (idx % 2 == 1) dp(grupAraBoslukDp) else dp(ciftAraBoslukDp)
                        macKartiOlustur(
                            mac = mac,
                            kartYuksekligi = dp(kartYuksekligiDp),
                            sagEtiket = "${getString(R.string.tur_ceyrek_final)}\n#${idx + 1}",
                            ustBosluk = 0,
                            altBosluk = altBosluk
                        ).also { sutun.addView(it) }
                    }
                    turKartlari[hafta] = kartlar
                }

                ElemeMotoru.HAFTA_YARI_FINAL -> {
                    val ceyrekVar = ceyrekMaclar.isNotEmpty()
                    val altiliByeModu = ceyrekMaclar.size == 2
                    val kartAdedi = if (altiliByeModu) 2 else ((ceyrekMaclar.size + 1) / 2).coerceAtLeast(1)
                    val sf1UstBosluk = when {
                        altiliByeModu -> 0
                        ceyrekVar && ceyrekMaclar.size >= 2 -> dp((kartYuksekligiDp + ciftAraBoslukDp) / 2)
                        else -> 0
                    }
                    val sf2UstBosluk = when {
                        altiliByeModu -> dp(ciftAraBoslukDp)
                        ceyrekVar && ceyrekMaclar.size >= 4 -> dp(kartYuksekligiDp + ciftAraBoslukDp + grupAraBoslukDp)
                        ceyrekVar -> dp(16)
                        else -> dp(18)
                    }

                    val byeTakimlar = viewModel.elemeByeTakimlari
                    val kartlar = if (yariMaclar.isNotEmpty()) {
                        yariMaclar.mapIndexed { idx, mac ->
                            macKartiOlustur(
                                mac = mac,
                                kartYuksekligi = dp(kartYuksekligiDp),
                                sagEtiket = "${getString(R.string.tur_yari_final)}\n#${idx + 1}",
                                ustBosluk = if (idx == 0) sf1UstBosluk else sf2UstBosluk,
                                altBosluk = 0
                            ).also { sutun.addView(it) }
                        }
                    } else if (altiliByeModu) {
                        (0 until 2).map { idx ->
                            val byeTakim = byeTakimlar.getOrNull(idx)
                            yerTutucuKartOlustur(
                                takim1Yazi = byeTakim ?: "?",
                                takim2Yazi = getString(R.string.eleme_kazanan_bekleniyor, idx + 1),
                                takim1BilinenMi = !byeTakim.isNullOrBlank(),
                                kartYuksekligi = dp(kartYuksekligiDp),
                                sagEtiket = "${getString(R.string.tur_yari_final)}\n#${idx + 1}",
                                ustBosluk = if (idx == 0) sf1UstBosluk else sf2UstBosluk
                            ).also { sutun.addView(it) }
                        }
                    } else {
                        (0 until kartAdedi).map { idx ->
                            yerTutucuKartOlustur(
                                takim1Yazi = getString(R.string.eleme_kazanan_bekleniyor, idx * 2 + 1),
                                takim2Yazi = getString(R.string.eleme_kazanan_bekleniyor, idx * 2 + 2),
                                takim1BilinenMi = false,
                                kartYuksekligi = dp(kartYuksekligiDp),
                                sagEtiket = "${getString(R.string.tur_yari_final)}\n#${idx + 1}",
                                ustBosluk = if (idx == 0) sf1UstBosluk else sf2UstBosluk
                            ).also { sutun.addView(it) }
                        }
                    }
                    turKartlari[hafta] = kartlar
                }

                ElemeMotoru.HAFTA_FINAL -> {
                    val yariKartSayisi = turKartlari[ElemeMotoru.HAFTA_YARI_FINAL]?.size ?: 0
                    val finalUstBosluk = when {
                        ceyrekMaclar.size >= 4 -> dp(118)
                        ceyrekMaclar.size == 2 -> dp((kartYuksekligiDp + ciftAraBoslukDp) / 2)
                        yariKartSayisi >= 2 -> dp(32)
                        else -> 0
                    }
                    val finalKarti = finalKartiOlustur(finalMac, ustBosluk = finalUstBosluk).also { sutun.addView(it) }
                    turKartlari[hafta] = listOf(finalKarti)
                }
            }
        }

        turHaplariniCiz(turlar, sutunGorunumleri)

        binding.frameAgacKok.post {
            if (_binding == null) return@post
            val baglantilar = mutableListOf<ElemeAgacKokLayout.BaglantiCifti>()

            val ceyrekKartlar = turKartlari[ElemeMotoru.HAFTA_CEYREK_FINAL]
            val yariKartlar = turKartlari[ElemeMotoru.HAFTA_YARI_FINAL]
            val finalKart = turKartlari[ElemeMotoru.HAFTA_FINAL]?.firstOrNull()

            if (ceyrekKartlar != null && yariKartlar != null && yariKartlar.isNotEmpty()) {
                if (ceyrekKartlar.size == 2 && yariKartlar.size == 2) {
                    // 6 takımlı BYE sisteminde her Çeyrek Final doğrudan kendi Yarı Final'ine bağlanır
                    baglantilar.add(ElemeAgacKokLayout.BaglantiCifti(ceyrekKartlar[0], yariKartlar[0]))
                    baglantilar.add(ElemeAgacKokLayout.BaglantiCifti(ceyrekKartlar[1], yariKartlar[1]))
                } else {
                    for ((i, kKart) in ceyrekKartlar.withIndex()) {
                        val hedefIndeks = (i / 2).coerceAtMost(yariKartlar.size - 1)
                        baglantilar.add(ElemeAgacKokLayout.BaglantiCifti(kKart, yariKartlar[hedefIndeks]))
                    }
                }
            }
            if (yariKartlar != null && finalKart != null) {
                for (yKart in yariKartlar) {
                    baglantilar.add(ElemeAgacKokLayout.BaglantiCifti(yKart, finalKart))
                }
            }
            binding.frameAgacKok.baglantilariAyarla(baglantilar)
        }
    }

    private fun turHaplariniCiz(turlar: List<Int>, sutunGorunumleri: Map<Int, LinearLayout>) {
        binding.containerTurHaplari.removeAllViews()
        for (hafta in turlar) {
            val baslik = when (hafta) {
                ElemeMotoru.HAFTA_CEYREK_FINAL -> getString(R.string.tur_ceyrek_final)
                ElemeMotoru.HAFTA_YARI_FINAL -> getString(R.string.tur_yari_final)
                else -> getString(R.string.tur_final)
            }
            val seciliMi = hafta == seciliTurHaftasi
            val hap = TextView(requireContext()).apply {
                text = baslik
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setTextColor(Color.parseColor(if (seciliMi) "#0E2419" else "#D5E5DC"))
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    if (seciliMi) {
                        setColor(Color.parseColor("#C7A233"))
                    } else {
                        setColor(Color.parseColor("#162F22"))
                        setStroke(dp(1), Color.parseColor("#264A37"))
                    }
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    seciliTurHaftasi = hafta
                    turHaplariniCiz(turlar, sutunGorunumleri)
                    sutunGorunumleri[hafta]?.let { hedefSutun ->
                        binding.scrollYatayAgac.smoothScrollTo((hedefSutun.left - dp(4)).coerceAtLeast(0), 0)
                    }
                }
            }
            binding.containerTurHaplari.addView(hap)
        }
    }

    /**
     * Videodaki gibi sol tarafta iki takım + sağ tarafta dikey çizgiyle ayrılmış maç durumu kutusu.
     */
    private fun macKartiOlustur(
        mac: Mac,
        kartYuksekligi: Int,
        sagEtiket: String,
        ustBosluk: Int,
        altBosluk: Int
    ): View {
        val s1 = mac.skor1
        val s2 = mac.skor2
        val t1Kazandi = mac.isOynandi && s1 != null && s2 != null && s1 >= s2
        val t2Kazandi = mac.isOynandi && s1 != null && s2 != null && s2 > s1

        val kart = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#162F22"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#264A37"))
            }
            setPadding(dp(12), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                kartYuksekligi
            ).apply {
                topMargin = ustBosluk
                bottomMargin = altBosluk
            }
            setOnClickListener {
                val intent = Intent(requireContext(), MacDetailActivity::class.java).apply {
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
                macDetayBaslatici.launch(intent)
            }
        }

        val solTakimlar = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            addView(takimSatiri(mac.takim1, s1, t1Kazandi))
            addView(View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6))
            })
            addView(takimSatiri(mac.takim2, s2, t2Kazandi))
        }

        val dikeyAyirici = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(1, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
            setBackgroundColor(Color.parseColor("#264A37"))
        }

        val sagBilgi = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT)
            text = if (mac.isOynandi && s1 != null && s2 != null) "$s1 : $s2" else sagEtiket
            textSize = if (mac.isOynandi) 13.5f else 10.5f
            setTypeface(null, if (mac.isOynandi) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (mac.isOynandi) "#C7A233" else "#8CAA9A"))
        }

        kart.addView(solTakimlar)
        kart.addView(dikeyAyirici)
        kart.addView(sagBilgi)
        return kart
    }

    private fun yerTutucuKartOlustur(
        takim1Yazi: String,
        takim2Yazi: String,
        takim1BilinenMi: Boolean = false,
        kartYuksekligi: Int,
        sagEtiket: String,
        ustBosluk: Int
    ): View {
        val kart = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#13291E"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#223F30"))
            }
            setPadding(dp(12), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                kartYuksekligi
            ).apply { topMargin = ustBosluk }
        }

        val sol = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            addView(takimSatiri(takim1Yazi, null, false, soluk = !takim1BilinenMi))
            addView(View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6))
            })
            addView(takimSatiri(takim2Yazi, null, false, soluk = true))
        }

        val ayirici = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(1, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
            setBackgroundColor(Color.parseColor("#223F30"))
        }

        val sag = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT)
            text = sagEtiket
            textSize = 10.5f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#7E9B8C"))
        }

        kart.addView(sol)
        kart.addView(ayirici)
        kart.addView(sag)
        return kart
    }

    private fun finalKartiOlustur(finalMac: Mac?, ustBosluk: Int): View {
        val s1 = finalMac?.skor1
        val s2 = finalMac?.skor2
        val bitti = finalMac != null && finalMac.isOynandi && s1 != null && s2 != null
        val t1Kazandi = bitti && s1!! >= s2!!
        val t2Kazandi = bitti && s2!! > s1!!

        val kart = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#162F22"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(2), Color.parseColor("#C7A233"))
            }
            setPadding(dp(16), dp(22), dp(16), dp(22))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = ustBosluk }
            if (finalMac != null) {
                setOnClickListener {
                    val intent = Intent(requireContext(), MacDetailActivity::class.java).apply {
                        putExtra("EV_TAKIM", finalMac.takim1)
                        putExtra("DEP_TAKIM", finalMac.takim2)
                        putExtra("LIG_ADI", ligAdi)
                        putExtra("FORMAT_TIPI", formatTipi)
                        putExtra("MAC_ID", finalMac.id)
                        putExtra("HAFTA", finalMac.hafta)
                        if (finalMac.isOynandi) {
                            putExtra("EV_SKOR", finalMac.skor1 ?: 0)
                            putExtra("DEP_SKOR", finalMac.skor2 ?: 0)
                        }
                    }
                    macDetayBaslatici.launch(intent)
                }
            }
        }

        val ustKupa = ImageView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                bottomMargin = dp(10)
            }
            setImageResource(R.drawable.ic_kupa_vektor)
        }
        kart.addView(ustKupa)

        val ortaSatir = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun finalistKolonu(adi: String, kazandi: Boolean): View {
            val harf = adi.trim().take(1).uppercase().ifEmpty { "?" }
            return LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    text = harf
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (kazandi) "#2E7D4F" else "#1E4432"))
                        setStroke(dp(1), Color.parseColor(if (kazandi) "#C7A233" else "#2F5B44"))
                    }
                })
                addView(TextView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    text = adi
                    textSize = 13f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    ellipsize = TextUtils.TruncateAt.END
                    setTypeface(null, if (kazandi) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(Color.parseColor(if (kazandi) "#C7A233" else "#E4EFE9"))
                    setPadding(dp(4), dp(8), dp(4), 0)
                })
            }
        }

        val skorKutusu = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(6)
                marginEnd = dp(6)
            }
            text = if (bitti) "$s1 : $s2" else "- : -"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setTextColor(Color.parseColor(if (bitti) "#C7A233" else "#8CAA9A"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0E2419"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor(if (bitti) "#C7A233" else "#264A37"))
            }
        }

        ortaSatir.addView(finalistKolonu(finalMac?.takim1 ?: getString(R.string.eleme_finalist_1), t1Kazandi))
        ortaSatir.addView(skorKutusu)
        ortaSatir.addView(finalistKolonu(finalMac?.takim2 ?: getString(R.string.eleme_finalist_2), t2Kazandi))
        kart.addView(ortaSatir)

        val altMetin = if (bitti) {
            val sampiyon = if (t2Kazandi) finalMac!!.takim2 else finalMac!!.takim1
            "${getString(R.string.eleme_sampiyon_baslik)}: $sampiyon"
        } else {
            getString(R.string.tur_final)
        }
        kart.addView(TextView(requireContext()).apply {
            text = altMetin
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(if (bitti) "#C7A233" else "#8CAA9A"))
            setPadding(0, dp(14), 0, 0)
        })

        return kart
    }

    private fun takimSatiri(
        adi: String,
        skor: Int?,
        kazandi: Boolean,
        soluk: Boolean = false
    ): View {
        val harf = adi.trim().take(1).uppercase().ifEmpty { "?" }
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) }
                text = if (soluk) "?" else harf
                textSize = 9.5f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (soluk) "#223F30" else if (kazandi) "#2E7D4F" else "#1E4432"))
                    if (!soluk) setStroke(1, Color.parseColor("#C7A233"))
                }
            })
            addView(TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = adi
                textSize = 13f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTypeface(null, if (kazandi) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    Color.parseColor(
                        if (soluk) "#7E9B8C" else if (kazandi) "#FFFFFF" else "#D5E5DC"
                    )
                )
            })
            if (!soluk && skor != null) {
                addView(TextView(requireContext()).apply {
                    text = skor.toString()
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(4), 0, 0, 0)
                    setTextColor(Color.parseColor(if (kazandi) "#C7A233" else "#8CAA9A"))
                })
            }
        }
    }
}
