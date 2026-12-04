/*
 * CategoryColors.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   categoryColor(category): her kategori için sabit bir renk verir (Market yeşil, Faturalar mor...).
 *
 * Ne işe yarar:
 *   Halka grafikteki dilim ile listedeki renkli nokta aynı renkte olsun diye. İleride "geçen aya göre"
 *   karşılaştırmasında da aynı kategori hep aynı renkte görünecek. Renk kategoriye bağlı sabit olduğu
 *   için bir kategori ayın listesinde sıra değiştirse de rengi değişmez.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> when ile her kategoriye bir renk eşleniyor
 *   - Compose Color sınıfı   -> renk değeri
 *
 * Bu dosyayı kullananlar:
 *   - ui/summary/SummaryScreen.kt -> halkadaki dilimleri ve listedeki noktaları boyar
 */
package com.eren.smartexpense.ui.summary

import androidx.compose.ui.graphics.Color
import com.eren.smartexpense.data.model.Category

// Color(0xFF2E7D32): 0x = onaltılık sayı. FF = tam opak, sonraki 6 hane = kırmızı-yeşil-mavi (RRGGBB).
// when'i bir enum üzerinde "else" olmadan yazdık: yeni bir Category eklenirse derleyici burayı
// da güncellememizi zorunlu kılar (renksiz kategori kalamaz).
fun categoryColor(category: Category): Color = when (category) {
    Category.GROCERY -> Color(0xFF2E7D32)       // yeşil
    Category.FOOD -> Color(0xFFEF6C00)          // turuncu
    Category.TRANSPORT -> Color(0xFF1565C0)     // mavi
    Category.BILLS -> Color(0xFF6A1B9A)         // mor
    Category.SHOPPING -> Color(0xFFC2185B)      // pembe
    Category.HEALTH -> Color(0xFFC62828)        // kırmızı
    Category.ENTERTAINMENT -> Color(0xFF00838F) // turkuaz
    Category.OTHER -> Color(0xFF616161)         // gri
}
