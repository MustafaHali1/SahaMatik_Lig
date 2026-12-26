package com.example.sahamatik_lig.model

import java.io.Serializable

/**
 * Lig veya eleme turundaki tek bir maç eşleşmesini temsil eder.
 */
data class Mac(
    val id: Int,
    val hafta: Int,
    val takim1: String,
    val takim2: String,
    var skor1: Int? = null,
    var skor2: Int? = null,
    var isOynandi: Boolean
) : Serializable
