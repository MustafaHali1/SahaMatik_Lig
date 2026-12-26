package com.example.sahamatik_lig.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.example.sahamatik_lig.R

/**
 * Simetrik eleme ağacındaki eşleşme kartları arasında ortogonal altın bağlantı
 * çizgilerini çizen özel görünüm sınıfı.
 */
class ElemeBaglantiCizimView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class BaglantiCifti(
        val kaynakGorunum: View,
        val hedefGorunum: View,
        val soldanSagaMi: Boolean
    )

    private val baglantilar = mutableListOf<BaglantiCifti>()
    private val yol = Path()

    private val cizgiFircasi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accentGold)
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        alpha = 215
    }

    /**
     * Çizilecek kaynak-hedef kart çiftlerini günceller ve görünümü yeniden çizer.
     */
    fun baglantilariAyarla(yeniBaglantilar: List<BaglantiCifti>) {
        baglantilar.clear()
        baglantilar.addAll(yeniBaglantilar)
        invalidate()
    }

    private fun goreliKonumAl(gorunum: View, kok: ViewGroup): Rect {
        val r = Rect(0, 0, gorunum.width, gorunum.height)
        kok.offsetDescendantRectToMyCoords(gorunum, r)
        return r
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (baglantilar.isEmpty()) return
        val kok = parent as? ViewGroup ?: return

        for (bag in baglantilar) {
            if (!bag.kaynakGorunum.isAttachedToWindow || !bag.hedefGorunum.isAttachedToWindow) continue
            if (bag.kaynakGorunum.visibility != VISIBLE || bag.hedefGorunum.visibility != VISIBLE) continue
            if (bag.kaynakGorunum.width == 0 || bag.hedefGorunum.width == 0) continue

            val kRect: Rect
            val hRect: Rect
            try {
                kRect = goreliKonumAl(bag.kaynakGorunum, kok)
                hRect = goreliKonumAl(bag.hedefGorunum, kok)
            } catch (_: IllegalArgumentException) {
                continue
            }

            val kOrtaY = kRect.exactCenterY()
            val hOrtaY = hRect.exactCenterY()
            val basX = (if (bag.soldanSagaMi) kRect.right else kRect.left).toFloat()
            val bitX = (if (bag.soldanSagaMi) hRect.left else hRect.right).toFloat()
            val ortaX = (basX + bitX) / 2f

            yol.reset()
            yol.moveTo(basX, kOrtaY)
            yol.lineTo(ortaX, kOrtaY)
            yol.lineTo(ortaX, hOrtaY)
            yol.lineTo(bitX, hOrtaY)
            canvas.drawPath(yol, cizgiFircasi)
        }
    }
}
