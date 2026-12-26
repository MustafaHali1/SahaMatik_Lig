package com.example.sahamatik_lig.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R
import com.example.sahamatik_lig.databinding.DialogSilmeOnayiBinding

/**
 * Uygulama genelindeki kritik işlemlerde (silme, ayrılma, oturum kapatma) tek tip
 * bulut diyaloğu ile tekli veya iki aşamalı (ikili) onay alan yardımcı sınıf.
 *
 * Mimari Kural (GEMINI.md):
 * - Activity ve Fragment sınıflarında tekrarlı AlertDialog kurulumu yazılmaz (DRY).
 * - Kalıcı veri silen işlemlerde yanlışlıkla çift dokunuşu engelleyen iki aşamalı
 *   onay akışı (`ikiliOnayGoster`) kullanılır.
 */
object OnayBulutuYardimcisi {

    /**
     * Tek aşamalı standart onay bulutu gösterir (Örn: Çıkış yapma, kadrodan ayrılma).
     */
    fun tekliOnayGoster(
        baglam: Context,
        baslik: String,
        aciklama: String,
        onayMetni: String = "Onayla",
        iptalMetni: String = "Vazgeç",
        tehlikeliIslemMi: Boolean = false,
        onOnaylandi: () -> Unit
    ) {
        val binding = DialogSilmeOnayiBinding.inflate(LayoutInflater.from(baglam))
        val dialog = AlertDialog.Builder(baglam)
            .setView(binding.root)
            .create()

        binding.tvOnayAdimEtiketi.text = if (tehlikeliIslemMi) "DİKKAT" else "ONAY"
        binding.tvOnayAdimEtiketi.setTextColor(
            ContextCompat.getColor(
                baglam,
                if (tehlikeliIslemMi) R.color.deleteRed else R.color.accentGold
            )
        )
        binding.tvSilmeBaslik.text = baslik
        binding.tvSilmeAciklama.text = aciklama
        binding.btnSilIptal.text = iptalMetni
        binding.btnSilOnay.text = onayMetni
        binding.btnSilOnay.setBackgroundResource(
            if (tehlikeliIslemMi) R.drawable.bg_dialog_btn_danger else R.drawable.bg_dialog_btn_primary
        )

        binding.btnSilIptal.setOnClickListener { dialog.dismiss() }
        binding.btnSilOnay.setOnClickListener {
            dialog.dismiss()
            onOnaylandi()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    /**
     * Geri dönüşü olmayan kalıcı silme işlemleri (Lig, Takım, Kadrodan Oyuncu Silme) için
     * iki aşamalı (ikili) onay bulutu gösterir.
     *
     * 1. Adımda işlemin kapsamı açıklanır; kullanıcı "Devam Et" derse 2. adıma geçilir.
     * Yanlışlıkla art arda dokunmayı önlemek için 2. adım butonu kısa bir gecikmeyle aktifleşir.
     */
    fun ikiliOnayGoster(
        baglam: Context,
        ilkBaslik: String,
        ilkAciklama: String,
        sonBaslik: String,
        sonAciklama: String,
        sonOnayMetni: String = "Kalıcı Olarak Sil",
        onKesinOnaylandi: () -> Unit
    ) {
        val binding = DialogSilmeOnayiBinding.inflate(LayoutInflater.from(baglam))
        val dialog = AlertDialog.Builder(baglam)
            .setView(binding.root)
            .create()

        var ikinciAdimdaMi = false

        // 1. Adım görünümü
        binding.tvOnayAdimEtiketi.text = "ONAY • ADIM 1 / 2"
        binding.tvOnayAdimEtiketi.setTextColor(ContextCompat.getColor(baglam, R.color.accentGold))
        binding.tvSilmeBaslik.text = ilkBaslik
        binding.tvSilmeAciklama.text = ilkAciklama
        binding.btnSilIptal.text = "Vazgeç"
        binding.btnSilOnay.text = "Devam Et"
        binding.btnSilOnay.setBackgroundResource(R.drawable.bg_dialog_btn_primary)

        binding.btnSilIptal.setOnClickListener { dialog.dismiss() }

        binding.btnSilOnay.setOnClickListener {
            if (!ikinciAdimdaMi) {
                // 2. Adıma geçiş: Son kesin onay
                ikinciAdimdaMi = true
                binding.tvOnayAdimEtiketi.text = "SON ONAY • ADIM 2 / 2"
                binding.tvOnayAdimEtiketi.setTextColor(ContextCompat.getColor(baglam, R.color.deleteRed))
                binding.tvSilmeBaslik.text = sonBaslik
                binding.tvSilmeAciklama.text = sonAciklama
                binding.btnSilOnay.text = sonOnayMetni
                binding.btnSilOnay.setBackgroundResource(R.drawable.bg_dialog_btn_danger)

                // Kazara çift dokunuşla anında silinmeyi önlemek için kısa güvenlik kilidi
                binding.btnSilOnay.isEnabled = false
                binding.btnSilOnay.alpha = 0.45f
                Handler(Looper.getMainLooper()).postDelayed({
                    binding.btnSilOnay.isEnabled = true
                    binding.btnSilOnay.alpha = 1.0f
                }, 450)
                return@setOnClickListener
            }

            dialog.dismiss()
            onKesinOnaylandi()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }
}
