/*
 * CategoryColors.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   categoryColor(category): her kategori için sabit bir renk verir (Market yeşil, Faturalar mor...).
 *
 * Ne işe yarar:
 *   Halka grafikteki dilim ile listedeki renkli nokta aynı renkte olsun diye. Listedeki geçen aya göre
 *   karşılaştırma satırlarında da aynı kategori hep aynı renkte görünür. Renk kategoriye bağlı sabit olduğu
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

// Color(0xFFAB47BC): 0x = onaltılık sayı. FF = tam opak, sonraki 6 hane = kırmızı-yeşil-mavi (RRGGBB).
// Orta tonlar (Material 400-500) seçildi: koyu tonlar (700-900) karanlık temada arka planla karışıp
// görünmez oluyor, çok açık tonlar da açık temada siliniyor. Orta tonlar iki temada da okunuyor.
// when'i bir enum üzerinde "else" olmadan yazdık: yeni bir Category eklenirse derleyici burayı
// da güncellememizi zorunlu kılar (renksiz kategori kalamaz).
fun categoryColor(category: Category): Color = when (category) {
    Category.GROCERY -> Color(0xFF66BB6A)       // yeşil
    Category.FOOD -> Color(0xFFFFA726)          // turuncu
    Category.TRANSPORT -> Color(0xFF42A5F5)     // mavi
    Category.BILLS -> Color(0xFFAB47BC)         // mor
    Category.SHOPPING -> Color(0xFFEC407A)      // pembe
    Category.HEALTH -> Color(0xFFEF5350)        // kırmızı
    Category.ENTERTAINMENT -> Color(0xFF26C6DA) // turkuaz
    Category.OTHER -> Color(0xFF9E9E9E)         // gri
}
