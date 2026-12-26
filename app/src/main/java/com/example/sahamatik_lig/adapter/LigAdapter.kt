package com.example.sahamatik_lig.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.ItemLigBinding
import com.example.sahamatik_lig.model.Lig
import com.example.sahamatik_lig.model.OturumDeposu
import com.example.sahamatik_lig.util.YetkiKontrolu

/**
 * Ana ekrandaki lig, grup turnuvası ve tekil maç kartlarını listeleyen adaptör.
 *
 * Tasarım Kuralı (GEMINI.md):
 * - Eski Android sistem ikonları yerine özel vektör ikonlar (`ic_sil_vektor`,
 *   `ic_cikis_vektor`, `ic_chevron_right`) ve `colors.xml` paleti kullanılır.
 */
class LigAdapter(
    private val ligList: List<Lig>,
    private val mevcutCihazId: String,
    private val onItemClick: (Lig) -> Unit,
    private val onItemLongClick: (Lig) -> Unit,
    private val onItemSilClick: (Lig) -> Unit
) : RecyclerView.Adapter<LigAdapter.LigViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LigViewHolder {
        val binding = ItemLigBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LigViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LigViewHolder, position: Int) {
        holder.bind(ligList[position], mevcutCihazId, onItemClick, onItemLongClick, onItemSilClick)
    }

    override fun getItemCount(): Int = ligList.size

    class LigViewHolder(private val binding: ItemLigBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            lig: Lig,
            mevcutCihazId: String,
            onItemClick: (Lig) -> Unit,
            onItemLongClick: (Lig) -> Unit,
            onItemSilClick: (Lig) -> Unit
        ) {
            val baglam = binding.root.context
            binding.tvLigAdi.text = lig.name

            // Organizasyon tipine göre alt bilgi ve sol renk şeridi
            when (lig.formatTipi) {
                "TEKIL_MAC" -> {
                    val ev = lig.takimlar.getOrNull(0) ?: "1"
                    val dep = lig.takimlar.getOrNull(1) ?: "2"
                    binding.tvLigDetay.text = baglam.getString(R.string.format_tekil_mac, ev, dep)
                    binding.viewTipSeridi.setBackgroundColor(ContextCompat.getColor(baglam, R.color.subBlue))
                }
                "GRUP" -> {
                    binding.tvLigDetay.text = baglam.getString(R.string.format_grup_turnuvasi, lig.takimsayisi)
                    binding.viewTipSeridi.setBackgroundColor(ContextCompat.getColor(baglam, R.color.accentGold))
                }
                else -> {
                    binding.tvLigDetay.text = baglam.getString(R.string.format_klasik_lig, lig.takimsayisi)
                    binding.viewTipSeridi.setBackgroundColor(ContextCompat.getColor(baglam, R.color.teamHome))
                }
            }

            // Kurucu kontrolü: YetkiKontrolu üzerinden güvenli denetim
            val yerel = OturumDeposu.yerelOyuncuGetir(baglam)
            val mevcutKullaniciAdi = yerel?.username ?: ""
            val mevcutUid = yerel?.uid ?: ""
            val isKurucu = YetkiKontrolu.ligYoneticisiMi(lig, mevcutCihazId, mevcutKullaniciAdi, mevcutUid)

            if (isKurucu) {
                binding.ivSil.setImageResource(R.drawable.ic_sil_vektor)
                binding.ivSil.contentDescription = "Organizasyonu Sil (Kurucu)"
            } else {
                binding.ivSil.setImageResource(R.drawable.ic_cikis_vektor)
                binding.ivSil.contentDescription = "Kadrodan Ayrıl"
            }

            binding.root.setOnClickListener { onItemClick(lig) }
            binding.root.setOnLongClickListener {
                onItemLongClick(lig)
                true
            }
            binding.ivSil.setOnClickListener { onItemSilClick(lig) }
        }
    }
}
