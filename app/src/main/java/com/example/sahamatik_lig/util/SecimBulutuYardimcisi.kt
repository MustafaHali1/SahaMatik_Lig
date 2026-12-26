package com.example.sahamatik_lig.util

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogSecimBulutuBinding

/**
 * Uygulama genelindeki tekli seçim pencerelerini (Dil seçimi, Tema seçimi, Şifre sıfırlama
 * yöntemi vb.) dik köşeli veya gri sistem `AlertDialog` yerine oval köşeli (`20dp`) ve
 * Açık/Koyu tema uyumlu ortak SahaMatik bulutu olarak gösteren yardımcı sınıf.
 */
object SecimBulutuYardimcisi {

    /**
     * Oval köşeli, seçili satırı vurgulayan özel seçim bulutunu açar.
     *
     * @param activity Bulutun gösterileceği ekran.
     * @param baslik Bulut başlığı.
     * @param secenekler Gösterilecek seçenek metinleri.
     * @param seciliIndeks Varsayılan seçili satır indeksi (yoksa `-1`).
     * @param onSecildi Kullanıcı bir satıra dokunduğunda seçilen indeks ile çağrılır.
     */
    fun tekliSecimGoster(
        activity: AppCompatActivity,
        baslik: String,
        secenekler: List<String>,
        seciliIndeks: Int = -1,
        onSecildi: (Int) -> Unit
    ) {
        val binding = DialogSecimBulutuBinding.inflate(LayoutInflater.from(activity))
        val dialog = AlertDialog.Builder(activity)
            .setView(binding.root)
            .create()

        binding.tvSecimBaslik.text = baslik

        val yogunluk = activity.resources.displayMetrics.density
        val dp8 = (8 * yogunluk).toInt()
        val dp10 = (10 * yogunluk).toInt()
        val dp14 = (14 * yogunluk).toInt()
        val dp16 = (16 * yogunluk).toInt()
        val dp18 = (18 * yogunluk).toInt()

        val aktifRenk = ContextCompat.getColor(activity, R.color.accentGold)
        val kenarlikRenk = ContextCompat.getColor(activity, R.color.inceKenarlik)
        val baslikRenk = ContextCompat.getColor(activity, R.color.textDark)

        secenekler.forEachIndexed { indeks, etiket ->
            val seciliMi = indeks == seciliIndeks

            val satir = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                setBackgroundResource(
                    if (seciliMi) R.drawable.bg_secim_satir_aktif else R.drawable.bg_dialog_input
                )
                setPadding(dp16, dp14, dp16, dp14)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (indeks < secenekler.lastIndex) {
                    lp.bottomMargin = dp8
                }
                layoutParams = lp
            }

            // Radyo halkası / nokta göstergesi
            val nokta = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp18, dp18)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (seciliMi) {
                        setColor(aktifRenk)
                    } else {
                        setColor(android.graphics.Color.TRANSPARENT)
                        setStroke((2 * yogunluk).toInt(), kenarlikRenk)
                    }
                }
            }

            val metin = TextView(activity).apply {
                text = etiket
                textSize = 14.5f
                setTextColor(baslikRenk)
                setTypeface(typeface, if (seciliMi) Typeface.BOLD else Typeface.NORMAL)
                setPadding(dp14, 0, dp10, 0)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            satir.addView(nokta)
            satir.addView(metin)
            satir.setOnClickListener {
                dialog.dismiss()
                onSecildi(indeks)
            }

            binding.kapsayiciSecenekler.addView(satir)
        }

        binding.btnSecimIptal.setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Kullanıcının belirtilen sayıda (ör. doğrudan Yarı Final'e çıkacak 2 takım) seçenek
     * işaretlemesini sağlayan ortak çoklu seçim bulutunu açar.
     *
     * @param activity Bulutun gösterileceği ekran.
     * @param baslik Bulut başlığı.
     * @param altBaslikSablonu Seçili sayıyı gösteren format metni (`%1$d/2` gibi).
     * @param onaylaMetni Onay butonu metni.
     * @param secenekler Gösterilecek seçenek metinleri.
     * @param gerekenSayi Kullanıcının seçmesi gereken tam adet.
     * @param varsayilanSecimler Başlangıçta işaretli gelecek indeksler.
     * @param onOnaylandi Tam olarak [gerekenSayi] adet seçim yapılıp onaylandığında seçilen indekslerle çağrılır.
     */
    fun sinirliCokluSecimGoster(
        activity: AppCompatActivity,
        baslik: String,
        altBaslikSablonu: String,
        onaylaMetni: String,
        secenekler: List<String>,
        gerekenSayi: Int,
        varsayilanSecimler: Set<Int> = emptySet(),
        kuraButonuMetni: String? = null,
        onOnaylandi: (List<Int>) -> Unit
    ) {
        val binding = DialogSecimBulutuBinding.inflate(LayoutInflater.from(activity))
        val dialog = AlertDialog.Builder(activity)
            .setView(binding.root)
            .create()

        binding.tvSecimBaslik.text = baslik
        binding.tvSecimAltBaslik.visibility = View.VISIBLE
        binding.btnSecimOnayla.visibility = View.VISIBLE
        binding.btnSecimOnayla.text = onaylaMetni

        val yogunluk = activity.resources.displayMetrics.density
        val dp4 = (4 * yogunluk).toInt()
        val dp8 = (8 * yogunluk).toInt()
        val dp10 = (10 * yogunluk).toInt()
        val dp14 = (14 * yogunluk).toInt()
        val dp16 = (16 * yogunluk).toInt()
        val dp18 = (18 * yogunluk).toInt()

        val aktifRenk = ContextCompat.getColor(activity, R.color.accentGold)
        val pasifOnayRenk = ContextCompat.getColor(activity, R.color.textSecondary)
        val kenarlikRenk = ContextCompat.getColor(activity, R.color.inceKenarlik)
        val baslikRenk = ContextCompat.getColor(activity, R.color.textDark)

        val seciliIndeksler = LinkedHashSet<Int>()
        varsayilanSecimler.filter { it in secenekler.indices }.take(gerekenSayi).forEach {
            seciliIndeksler.add(it)
        }

        val satirlar = ArrayList<Triple<LinearLayout, View, TextView>>()

        fun gorunumuYenile() {
            binding.tvSecimAltBaslik.text = String.format(altBaslikSablonu, seciliIndeksler.size)
            val tamamMi = seciliIndeksler.size == gerekenSayi
            binding.btnSecimOnayla.isEnabled = tamamMi
            binding.btnSecimOnayla.alpha = if (tamamMi) 1f else 0.45f
            binding.btnSecimOnayla.setTextColor(if (tamamMi) aktifRenk else pasifOnayRenk)

            satirlar.forEachIndexed { indeks, (satir, kutu, metin) ->
                val seciliMi = seciliIndeksler.contains(indeks)
                satir.setBackgroundResource(
                    if (seciliMi) R.drawable.bg_secim_satir_aktif else R.drawable.bg_dialog_input
                )
                kutu.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp4.toFloat()
                    if (seciliMi) {
                        setColor(aktifRenk)
                    } else {
                        setColor(android.graphics.Color.TRANSPARENT)
                        setStroke((2 * yogunluk).toInt(), kenarlikRenk)
                    }
                }
                metin.setTypeface(null, if (seciliMi) Typeface.BOLD else Typeface.NORMAL)
            }
        }

        secenekler.forEachIndexed { indeks, etiket ->
            val satir = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                setPadding(dp16, dp14, dp16, dp14)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (indeks < secenekler.lastIndex) {
                    lp.bottomMargin = dp8
                }
                layoutParams = lp
            }

            val kutu = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp18, dp18)
            }

            val metin = TextView(activity).apply {
                text = etiket
                textSize = 14.5f
                setTextColor(baslikRenk)
                setPadding(dp14, 0, dp10, 0)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }

            satir.addView(kutu)
            satir.addView(metin)
            satir.setOnClickListener {
                if (seciliIndeksler.contains(indeks)) {
                    seciliIndeksler.remove(indeks)
                } else if (seciliIndeksler.size < gerekenSayi) {
                    seciliIndeksler.add(indeks)
                }
                gorunumuYenile()
            }

            satirlar.add(Triple(satir, kutu, metin))
            binding.kapsayiciSecenekler.addView(satir)
        }

        gorunumuYenile()

        if (!kuraButonuMetni.isNullOrBlank()) {
            binding.btnSecimKura.visibility = View.VISIBLE
            binding.btnSecimKura.text = kuraButonuMetni
            binding.btnSecimKura.setOnClickListener {
                val rastgele = secenekler.indices.shuffled().take(gerekenSayi)
                seciliIndeksler.clear()
                seciliIndeksler.addAll(rastgele)
                gorunumuYenile()
                // Kura sonucunun anında fark edilmesi için seçilen kartları hafifçe parlat
                rastgele.forEach { idx ->
                    satirlar.getOrNull(idx)?.first?.apply {
                        alpha = 0.35f
                        animate().alpha(1f).setDuration(260).start()
                    }
                }
            }
        }

        binding.btnSecimIptal.setOnClickListener { dialog.dismiss() }
        binding.btnSecimOnayla.setOnClickListener {
            if (seciliIndeksler.size == gerekenSayi) {
                dialog.dismiss()
                onOnaylandi(seciliIndeksler.toList())
            }
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Eleme kotası seçimini (2, 4, 6, 8) ve 6 takımlı seçimde doğrudan Yarı Final'e çıkacak
     * 2 takımın kullanıcı tarafından belirlenmesini tek noktadan yöneten ortak yardımcı.
     */
    fun elemeBaslatmaBulutuGoster(
        activity: AppCompatActivity,
        toplamTakim: Int,
        altiliAdaylariGetir: () -> List<String>,
        onElemeBaslatildi: (hedefTakimSayisi: Int, dogrudanYariFinalTakimlari: List<String>) -> Unit
    ) {
        val secenekler = mutableListOf<Pair<Int, String>>()
        secenekler.add(2 to activity.getString(R.string.eleme_secenek_final))
        if (toplamTakim >= 4) secenekler.add(4 to activity.getString(R.string.eleme_secenek_yari_final))
        if (toplamTakim >= 6) secenekler.add(6 to activity.getString(R.string.eleme_secenek_altili_ceyrek))
        if (toplamTakim >= 8) secenekler.add(8 to activity.getString(R.string.eleme_secenek_ceyrek_final))

        tekliSecimGoster(
            activity = activity,
            baslik = activity.getString(R.string.eleme_kurali_sec_baslik),
            secenekler = secenekler.map { it.second }
        ) { indeks ->
            val secilenKota = secenekler[indeks].first
            val secilenEtiket = secenekler[indeks].second

            fun sonOnayGoster(ozetEtiket: String, byeTakimlar: List<String>) {
                OnayBulutuYardimcisi.tekliOnayGoster(
                    baglam = activity,
                    baslik = activity.getString(R.string.eleme_onay_baslik),
                    aciklama = activity.getString(R.string.eleme_onay_aciklama, ozetEtiket),
                    onayMetni = activity.getString(R.string.eleme_onay_buton),
                    iptalMetni = activity.getString(R.string.vazgec),
                    tehlikeliIslemMi = false
                ) {
                    onElemeBaslatildi(secilenKota, byeTakimlar)
                }
            }

            if (secilenKota == 6) {
                val adaylar = altiliAdaylariGetir()
                if (adaylar.size >= 6) {
                    sinirliCokluSecimGoster(
                        activity = activity,
                        baslik = activity.getString(R.string.eleme_bye_baslik),
                        altBaslikSablonu = activity.getString(R.string.eleme_bye_alt_baslik),
                        onaylaMetni = activity.getString(R.string.eleme_bye_onayla),
                        secenekler = adaylar,
                        gerekenSayi = 2,
                        varsayilanSecimler = setOf(0, 1),
                        kuraButonuMetni = activity.getString(R.string.eleme_bye_kura)
                    ) { secilenIndeksler ->
                        val secilenByeTakimlar = secilenIndeksler.map { adaylar[it] }
                        val ozet = "$secilenEtiket (${secilenByeTakimlar.joinToString(", ")})"
                        sonOnayGoster(ozet, secilenByeTakimlar)
                    }
                    return@tekliSecimGoster
                }
            }
            sonOnayGoster(secilenEtiket, emptyList())
        }
    }
}
