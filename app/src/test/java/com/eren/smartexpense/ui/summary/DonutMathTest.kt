/*
 * DonutMathTest.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   DonutMath.kt'deki saf hesapları dener: dilim açıları, dokunulan açıdan dilim bulma, dokunma noktasından açı.
 * Neden: Grafik ekranda doğru görünse bile açı hesabındaki küçük bir hata yanlış dilimin seçilmesine yol açar;
 *   bunu telefon açmadan, saniyeler içinde yakalamak için.
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DonutMathTest {

    private fun total(category: Category, amount: Long) =
        CategoryTotal(category, amount, percent = 0, previousAmountInKurus = 0)

    @Test
    fun emptyList_givesNoSlices() {
        assertTrue(donutSlices(emptyList()).isEmpty())
    }

    @Test
    fun zeroAmountCategory_isLeftOut() {
        val slices = donutSlices(listOf(total(Category.FOOD, 100), total(Category.BILLS, 0)))
        assertEquals(listOf(Category.FOOD), slices.map { it.category })
    }

    @Test
    fun onlyZeroAmounts_givesNoSlices() {
        assertTrue(donutSlices(listOf(total(Category.FOOD, 0))).isEmpty())
    }

    @Test
    fun twoSlices_75_25() {
        val slices = donutSlices(listOf(total(Category.GROCERY, 300), total(Category.FOOD, 100)))
        assertEquals(-90f, slices[0].startAngle, 0.01f)
        assertEquals(270f, slices[0].sweepAngle, 0.01f)
        assertEquals(180f, slices[1].startAngle, 0.01f)
        assertEquals(90f, slices[1].sweepAngle, 0.01f)
    }

    @Test
    fun singleSlice_isFullCircle() {
        val slices = donutSlices(listOf(total(Category.OTHER, 5)))
        assertEquals(360f, slices.single().sweepAngle, 0.01f)
    }

    @Test
    fun sliceIndexAt_findsSlice() {
        val slices = donutSlices(listOf(total(Category.GROCERY, 300), total(Category.FOOD, 100)))
        assertEquals(0, sliceIndexAt(slices, -89f))
        assertEquals(0, sliceIndexAt(slices, 100f))
        assertEquals(1, sliceIndexAt(slices, 200f))
        assertEquals(1, sliceIndexAt(slices, 269f))
    }

    @Test
    fun sliceIndexAt_noSlices_isMinusOne() {
        assertEquals(-1, sliceIndexAt(emptyList(), 0f))
    }

    @Test
    fun touchAngle_matchesCanvasDirections() {
        // Ekranda y aşağı doğru artar: (0,-1) yukarı = saat 12 = -90°.
        assertEquals(-90f, touchAngle(0f, -1f), 0.01f)
        assertEquals(0f, touchAngle(1f, 0f), 0.01f)
        assertEquals(90f, touchAngle(0f, 1f), 0.01f)
        assertEquals(180f, touchAngle(-1f, 0f), 0.01f)
        // Saat 12'nin hemen solu (sol üst) 270'e yakın olmalı, -90'ın altına düşmemeli.
        assertEquals(265f, touchAngle(-0.0875f, -1f), 0.5f)
    }
}
