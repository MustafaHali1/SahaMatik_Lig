package com.example.sahamatik_lig.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * Eleme ağacı kartlarını içeren özel kök [FrameLayout].
 * Alt öğeler çizildikten sonra eşleşme kartları arasındaki altın/zümrüt
 * ortogonal bağlantı çizgilerini doğrudan kendi [Canvas] üzerine çizer.
 */
class ElemeAgacKokLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    data class BaglantiCifti(
        val kaynakGorunum: View,
        val hedefGorunum: View
    )

    private val baglantilar = mutableListOf<BaglantiCifti>()
    private val yol = Path()

    private val cizgiFircasi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C7A233")
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        alpha = 190
    }

    fun baglantilariAyarla(yeniBaglantilar: List<BaglantiCifti>) {
        baglantilar.clear()
        baglantilar.addAll(yeniBaglantilar)
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (baglantilar.isNotEmpty()) {
            val kRect = Rect()
            val hRect = Rect()
            for (bag in baglantilar) {
                val k = bag.kaynakGorunum
                val h = bag.hedefGorunum
                if (!k.isAttachedToWindow || !h.isAttachedToWindow) continue
                if (k.visibility != VISIBLE || h.visibility != VISIBLE) continue
                if (k.width == 0 || h.width == 0) continue

                try {
                    kRect.set(0, 0, k.width, k.height)
                    hRect.set(0, 0, h.width, h.height)
                    offsetDescendantRectToMyCoords(k, kRect)
                    offsetDescendantRectToMyCoords(h, hRect)

                    val basX = kRect.right.toFloat()
                    val bitX = hRect.left.toFloat()
                    val kOrtaY = kRect.exactCenterY()
                    val hOrtaY = hRect.exactCenterY()
                    val ortaX = (basX + bitX) / 2f

                    yol.reset()
                    yol.moveTo(basX, kOrtaY)
                    yol.lineTo(ortaX, kOrtaY)
                    yol.lineTo(ortaX, hOrtaY)
                    yol.lineTo(bitX, hOrtaY)
                    canvas.drawPath(yol, cizgiFircasi)
                } catch (_: IllegalArgumentException) {
                    continue
                }
            }
        }
        super.dispatchDraw(canvas)
    }
}
