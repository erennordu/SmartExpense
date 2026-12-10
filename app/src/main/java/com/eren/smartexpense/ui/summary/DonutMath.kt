/*
 * DonutMath.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Halka grafiğin (donut) saf hesapları; Android'e ya da Compose'a bağlı değil:
 *     - donutSlices  -> kategori toplamlarından dilimler: her dilimin başlangıç açısı ve kapladığı açı
 *     - touchAngle   -> parmağın halkanın merkezine göre konumundan (dx, dy) açıyı bulur
 *     - sliceIndexAt -> o açı hangi dilimin içinde?
 *
 * Ne işe yarar:
 *   Çizim (SpendingDonutCard) ve dokunma bu hesaplara güvenir. Hesaplar ayrı dosyada olduğu için birim testiyle
 *   (DonutMathTest) telefon açmadan denenir.
 *
 * Açı kuralı (Compose Canvas'ınki ile aynı): 0° = saat 3 yönü, açı SAAT YÖNÜNDE büyür (ekranda y aşağı doğru
 *   arttığı için). Saat 12 yönü = -90°. Halka saat 12'den başlar, saat yönünde döner; bu yüzden bütün açılar
 *   [-90°, 270°) aralığında tutulur.
 *
 * Kullandığı dosyalar:
 *   - ui/summary/MonthlySummary.kt -> CategoryTotal (kategori + bu ayın tutarı)
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/SpendingDonutCard.kt
 */
package com.eren.smartexpense.ui.summary

import com.eren.smartexpense.data.model.Category
import kotlin.math.atan2

// Saat 12 yönü: halkanın başladığı yer.
const val DONUT_START_ANGLE = -90f

// Bir dilim. startAngle: nereden başladığı, sweepAngle: kaç derece kapladığı (hepsinin toplamı 360).
data class DonutSlice(
    val category: Category,
    val amountInKurus: Long,
    val startAngle: Float,
    val sweepAngle: Float,
)

/**
 * Kategori toplamlarını dilimlere çevirir. Bu ay tutarı 0 olan kategoriler (sadece geçen ay harcanmış olanlar)
 * dilim olmaz. Sıra korunur (MonthlySummary zaten büyükten küçüğe sıralıyor). Toplam 0 ise boş liste:
 * sıfıra bölme olmaz.
 */
fun donutSlices(categories: List<CategoryTotal>): List<DonutSlice> {
    val positive = categories.filter { it.amountInKurus > 0 }
    val total = positive.sumOf { it.amountInKurus }
    if (total <= 0L) return emptyList()

    var start = DONUT_START_ANGLE
    return positive.map { item ->
        // Pay * 360: dilimin kapladığı derece. toFloat(): Long'u ondalıklı sayıya çeviriyoruz.
        val sweep = item.amountInKurus.toFloat() / total * 360f
        DonutSlice(item.category, item.amountInKurus, start, sweep).also { start += sweep }
    }
}

/**
 * Merkeze göre parmağın konumundan (dx sağa, dy aşağı pozitif) açı, [-90, 270) aralığında.
 * atan2(y, x): bir noktanın x eksenine göre açısını radyan olarak verir (-π..π).
 */
fun touchAngle(dx: Float, dy: Float): Float {
    val degrees = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() // -180..180
    // -180..-90 arası (sol üst çeyrek) halkanın SONUNA aittir: 360 ekleyip 180..270'e taşıyoruz.
    return if (degrees < DONUT_START_ANGLE) degrees + 360f else degrees
}

// Açı hangi dilimin içindeyse onun sırası; hiçbiri değilse -1.
fun sliceIndexAt(slices: List<DonutSlice>, angleDegrees: Float): Int =
    slices.indexOfFirst { angleDegrees >= it.startAngle && angleDegrees < it.startAngle + it.sweepAngle }
