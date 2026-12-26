package com.example.sahamatik_lig.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [FiksturHelper] round-robin fikstür algoritmasının birim testleri.
 */
class FiksturHelperTest {

    @Test
    fun `dort takimli ligde toplam alti mac ve uc hafta olusmali`() {
        val maclar = FiksturHelper.fiksturOlustur(listOf("A", "B", "C", "D"))
        assertEquals(6, maclar.size)
        assertEquals(3, maclar.maxOf { it.hafta })
    }

    @Test
    fun `uc takimli ligde bay atlanarak toplam uc mac olusmali`() {
        val maclar = FiksturHelper.fiksturOlustur(listOf("A", "B", "C"))
        assertEquals(3, maclar.size)
        assertEquals(3, maclar.maxOf { it.hafta })
    }
}
