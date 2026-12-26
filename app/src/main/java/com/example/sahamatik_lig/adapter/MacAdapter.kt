package com.example.sahamatik_lig.adapter

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.sahamatik_lig.databinding.ItemMacBinding
import com.example.sahamatik_lig.model.Mac
import com.example.sahamatik_lig.util.ImagePickerHelper
import com.example.sahamatik_lig.view.TakimDetailActivity

class MacAdapter(
    private val macListesi: List<Mac>,
    private val ligAdi: String = "",
    private val onMacClick: (Mac) -> Unit
) : RecyclerView.Adapter<MacAdapter.MacViewHolder>() {

    class MacViewHolder(val binding: ItemMacBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MacViewHolder {
        val binding = ItemMacBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MacViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MacViewHolder, position: Int) {
        val mac = macListesi[position]
        val context = holder.itemView.context

        holder.binding.tvHafta.text = when (mac.hafta) {
            com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_CEYREK_FINAL ->
                context.getString(com.example.sahamatik_lig.R.string.tur_ceyrek_final)
            com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_YARI_FINAL ->
                context.getString(com.example.sahamatik_lig.R.string.tur_yari_final)
            com.example.sahamatik_lig.util.ElemeMotoru.HAFTA_FINAL ->
                context.getString(com.example.sahamatik_lig.R.string.tur_final)
            else -> context.getString(com.example.sahamatik_lig.R.string.tur_hafta, mac.hafta)
        }
        holder.binding.tvTakim1.text = mac.takim1
        holder.binding.tvTakim2.text = mac.takim2

        // Skor gösterimi
        if (mac.isOynandi && mac.skor1 != null && mac.skor2 != null) {
            holder.binding.tvMacSkor.text = "${mac.skor1} - ${mac.skor2}"
        } else {
            holder.binding.tvMacSkor.text = "VS"
        }

        // Logo yükleme (varsa)
        val evLogoUri = ImagePickerHelper.uriGetir(context, "logo_${ligAdi}_${mac.takim1}")
        if (evLogoUri != null) {
            holder.binding.ivEvLogo.setImageURI(evLogoUri)
        }
        val depLogoUri = ImagePickerHelper.uriGetir(context, "logo_${ligAdi}_${mac.takim2}")
        if (depLogoUri != null) {
            holder.binding.ivDepLogo.setImageURI(depLogoUri)
        }

        // Ev sahibi takım detayına git
        val evDetayAc = {
            val intent = Intent(context, TakimDetailActivity::class.java).apply {
                putExtra("TAKIM_ADI", mac.takim1)
                putExtra("LIG_ADI", ligAdi)
            }
            context.startActivity(intent)
        }
        holder.binding.tvTakim1.setOnClickListener { evDetayAc() }
        holder.binding.ivEvLogo.setOnClickListener { evDetayAc() }

        // Deplasman takım detayına git
        val depDetayAc = {
            val intent = Intent(context, TakimDetailActivity::class.java).apply {
                putExtra("TAKIM_ADI", mac.takim2)
                putExtra("LIG_ADI", ligAdi)
            }
            context.startActivity(intent)
        }
        holder.binding.tvTakim2.setOnClickListener { depDetayAc() }
        holder.binding.ivDepLogo.setOnClickListener { depDetayAc() }

        // Tıklama — MacDetailActivity'yi Fragment üzerinden açacak
        holder.binding.root.setOnClickListener {
            onMacClick(mac)
        }
    }

    override fun getItemCount(): Int = macListesi.size
}
