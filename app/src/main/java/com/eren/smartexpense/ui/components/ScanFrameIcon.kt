/*
 * ScanFrameIcon.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Alt çubuğun ortasındaki yuvarlak "tara" düğmesinin simgesini çizer: dört yuvarlak köşe ayracı ve ortada yatay
 *   bir çizgi (bir fişin / belgenin tarama çerçevesi). Bir ImageVector'dür: Compose'un koda yazılmış vektör resmi.
 *
 * Nasıl çalışır:
 *   24x24'lük bir tuvale SVG "path" yazısıyla çizilir (M = oraya git, h/v = yatay/dikey çiz, a = yay çiz).
 *   Çizgi kalınlığı 2.2, uçları ve köşeleri yuvarlak. Renk Icon(tint = ...) ile dışarıdan verilir (burada siyah
 *   yalnız yer tutucu; tint onu ezer).
 *
 * Bu dosyayı kullanan:
 *   - ui/components/AppBottomBar.kt -> ortadaki tarama düğmesi
 */
package com.eren.smartexpense.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// by lazy: ilk kullanılana kadar çizilmez, sonra aynı nesne tekrar kullanılır.
val ScanFrameIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ScanFrame",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Dört köşe ayracı (sol üst, sağ üst, sağ alt, sol alt) ve ortadaki yatay çizgi.
        for (path in listOf(
            "M4 8V5a1 1 0 0 1 1-1h3",
            "M16 4h3a1 1 0 0 1 1 1v3",
            "M20 16v3a1 1 0 0 1-1 1h-3",
            "M8 20H5a1 1 0 0 1-1-1v-3",
            "M8 12h8",
        )) {
            addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}
