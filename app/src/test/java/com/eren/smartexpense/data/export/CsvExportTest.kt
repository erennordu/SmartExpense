/*
 * CsvExportTest.kt
 * ------------------------------------------------------------
 * Ne yapar: expensesToCsv'nin (data/export/CsvExport.kt) ürettiği yazıyı dener: BOM, başlık, satır biçimi, tırnaklama.
 * Kim çağırır: ./gradlew testDebugUnitTest (telefon gerekmez, saf Kotlin testi).
 * Ne çağırır: expensesToCsv
 */
package com.eren.smartexpense.data.export

import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExportTest {
    private val bom = "﻿"
    private val header = "Tarih;Mağaza;Kategori;Tutar;Abonelik"

    private fun expense(store: String, kurus: Long = 12550, subscriptionId: Long? = null) = Expense(
        storeName = store,
        amountInKurus = kurus,
        date = LocalDate.of(2026, 12, 8),
        category = Category.GROCERY,
        subscriptionId = subscriptionId,
    )

    @Test
    fun csv_empty_hasHeaderOnly() {
        assertEquals(bom + header + "\n", expensesToCsv(emptyList()))
    }

    @Test
    fun csv_startsWithUtf8Bom() {
        assertTrue(expensesToCsv(listOf(expense("Migros"))).startsWith(bom))
    }

    @Test
    fun csv_formatsRow() {
        val lines = expensesToCsv(listOf(expense("Migros"))).lines()
        assertEquals("2026-12-08;Migros;GROCERY;125,50;hayır", lines[1])
    }

    @Test
    fun csv_quotesSemicolonAndQuote() {
        val lines = expensesToCsv(listOf(expense("A;\"B\""))).lines()
        assertEquals("2026-12-08;\"A;\"\"B\"\"\";GROCERY;125,50;hayır", lines[1])
    }

    // İngilizce etiketlerle: ayraç ',', ondalık '.', başlık ve evet/hayır İngilizce.
    @Test
    fun csv_englishLabels() {
        val labels = CsvLabels(listOf("Date", "Store", "Category", "Amount", "Subscription"), "yes", "no", ",", '.')
        val expense = Expense(storeName = "Migros", amountInKurus = 12550, category = Category.GROCERY, date = java.time.LocalDate.of(2026, 12, 8))
        val csv = expensesToCsv(listOf(expense), labels)
        assertEquals("\uFEFFDate,Store,Category,Amount,Subscription\n2026-12-08,Migros,GROCERY,125.50,no\n", csv)
    }
}
