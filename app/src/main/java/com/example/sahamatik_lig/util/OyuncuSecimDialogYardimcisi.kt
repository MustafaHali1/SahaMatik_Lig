package com.example.sahamatik_lig.util

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sahamatik_lig.adapter.OyuncuAramaAdapter
import com.example.sahamatik_lig.databinding.DialogOyuncuAraSecBinding
import com.example.sahamatik_lig.model.KimlikDeposu
import com.example.sahamatik_lig.model.Oyuncu

/**
 * Takım kadrosuna veya maç kadrosuna bulut profili üzerinden oyuncu arama ve seçme
 * diyaloğunu tek merkezden yöneten yardımcı sınıf.
 *
 * Clean Code (DRY): Hem TakimDetailActivity hem de MacDetailActivity tarafından paylaşılır.
 */
object OyuncuSecimDialogYardimcisi {

    /**
     * Canlı oyuncu arama ve seçme penceresini açar.
     *
     * @param activity Diyaloğun bağlı olduğu ekran
     * @param haricTutulanUsernameler Listede gösterilmeyecek (ör. ligde zaten kayıtlı) kullanıcı adları
     * @param onSecildi Kullanıcı bir oyuncu seçtiğinde tetiklenir
     */
    fun goster(
        activity: AppCompatActivity,
        haricTutulanUsernameler: Set<String> = emptySet(),
        onSecildi: (Oyuncu) -> Unit
    ) {
        val dialogBinding = DialogOyuncuAraSecBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(dialogBinding.root)
            .create()

        val adapter = OyuncuAramaAdapter(emptyList()) { secilenOyuncu ->
            onSecildi(secilenOyuncu)
            dialog.dismiss()
        }
        dialogBinding.rvAramaSonuclari.layoutManager = LinearLayoutManager(activity)
        dialogBinding.rvAramaSonuclari.adapter = adapter

        val listeyiFiltreleVeGoster = { liste: List<Oyuncu> ->
            val temiz = if (haricTutulanUsernameler.isNotEmpty()) {
                liste.filter {
                    val clean = (if (it.username.isNotEmpty()) it.username else it.isim)
                        .removePrefix("@").lowercase().trim()
                    !haricTutulanUsernameler.contains(clean)
                }
            } else {
                liste
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                adapter.listeyiGuncelle(temiz)
                dialogBinding.tvAramaBosSonuc.visibility = if (temiz.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        // İlk açılışta tüm kayıtlı oyuncuları yükle
        KimlikDeposu.oyuncuAra("") { liste ->
            listeyiFiltreleVeGoster(liste)
        }

        dialogBinding.etOyuncuAramaInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                val q = s?.toString()?.trim() ?: ""
                dialogBinding.btnAramaTemizle.visibility = if (q.isNotEmpty()) View.VISIBLE else View.GONE
                KimlikDeposu.oyuncuAra(q) { filtreli ->
                    listeyiFiltreleVeGoster(filtreli)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dialogBinding.btnAramaTemizle.setOnClickListener {
            dialogBinding.etOyuncuAramaInput.setText("")
        }
        dialogBinding.btnAramaKapat.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }
}
