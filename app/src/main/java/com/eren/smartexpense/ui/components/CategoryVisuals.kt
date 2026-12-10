/*
 * CategoryVisuals.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Bir kategorinin görünüşünü tek yerde toplar:
 *     Category.emoji()        -> kategorinin emoji ikonu (Market 🛒, Yeme-İçme 🍽️ ...)
 *     categoryColor(category) -> kategorinin sabit rengi (Okabe–Ito paleti)
 *     CategoryIcon(...)       -> emojiyi, kategorinin rengine boyanmış yuvarlak köşeli bir kare içinde çizer
 *
 * Ne işe yarar:
 *   Ana sayfa, Harcamalar, Analiz ve form aynı kategoriyi hep aynı ikon ve renkle göstersin diye.
 *   Okabe–Ito paleti: renk körlüğü olan kullanıcıların da birbirinden ayırt edebildiği 8 renklik bir palet
 *   (WCAG: renk tek başına bilgi taşımaz, yanında ikon ve isim de var).
 *   Eskiden renkler ui/summary/CategoryColors.kt'deydi; artık her ekran kullandığı için buraya taşındı.
 *
 * Kullandığı dosyalar:
 *   - data/model/Category.kt -> when ile her kategoriye bir emoji ve bir renk eşleniyor
 *
 * Bu dosyayı kullananlar:
 *   - ui/home/HomeScreen.kt              -> CategoryIcon: kategori ve son harcama satırlarındaki ikon
 *   - ui/expenses/ExpensesScreen.kt      -> CategoryIcon: listedeki satır ikonu; emoji(): süzme çiplerindeki emoji
 *   - ui/summary/SummaryScreen.kt        -> CategoryIcon ve categoryColor: kategori satırı ve dolu çubuk rengi
 *   - ui/addexpense/ExpenseFormParts.kt  -> emoji(): formdaki kategori çiplerinde ve menüde
 */
package com.eren.smartexpense.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.eren.smartexpense.data.model.Category

// Kategorinin emojisi. "Category." ile başladığı için Category'ye dışarıdan eklenmiş bir fonksiyon
// (extension function): Category.FOOD.emoji() diye çağrılır.
// when'de "else" yok: yeni bir kategori eklenirse derleyici burayı da güncellememizi zorunlu kılar.
fun Category.emoji(): String = when (this) {
    Category.GROCERY -> "🛒"
    Category.FOOD -> "🍽️"
    Category.TRANSPORT -> "🚌"
    Category.BILLS -> "🧾"
    Category.SHOPPING -> "🛍️"
    Category.HEALTH -> "💊"
    Category.ENTERTAINMENT -> "🎬"
    Category.RENT -> "🏠"
    Category.LOAN -> "💳"
    Category.INSURANCE -> "🛡️"
    Category.OTHER -> "📦"
}

// Okabe–Ito paleti. Color(0xFF009E73): 0x = onaltılık sayı, FF = tam opak, sonraki 6 hane RRGGBB.
// Tema renkleri gibi açık/koyu ayrımı yok: bu renkler iki zeminde de okunacak orta tonlar.
fun categoryColor(category: Category): Color = when (category) {
    Category.GROCERY -> Color(0xFF009E73)       // mavimsi yeşil
    Category.FOOD -> Color(0xFFE69F00)          // turuncu
    Category.TRANSPORT -> Color(0xFF56B4E9)     // gök mavisi
    Category.SHOPPING -> Color(0xFFCC79A7)      // pembe-mor
    Category.BILLS -> Color(0xFF0072B2)         // koyu mavi
    Category.HEALTH -> Color(0xFFD55E00)        // kırmızımsı turuncu
    Category.ENTERTAINMENT -> Color(0xFFF0E442) // sarı
    // Yeni renkler: Okabe-Ito ile karışmayan, açık/koyu zeminde okunan orta tonlar.
    Category.RENT -> Color(0xFF7B5EA7)          // mor
    Category.LOAN -> Color(0xFFB5334A)          // koyu kiraz kırmızısı
    Category.INSURANCE -> Color(0xFF3A9A9A)     // petrol yeşili
    Category.OTHER -> Color(0xFF999999)         // gri
}

/**
 * Kategorinin emoji ikonu, kategori renginin %18 saydam tonuyla boyanmış yuvarlak köşeli bir karede.
 * size: karenin kenarı (varsayılan 48dp). Emoji karenin yaklaşık yarısı kadar büyük çizilir.
 * Süs amaçlı: ekran okuyucu emojiyi okumaz (yanında kategorinin adı zaten yazılı olmalı).
 */
@Composable
fun CategoryIcon(category: Category, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    // LocalDensity: ekranın piksel yoğunluğu. Dp'yi yazı birimine (sp) çevirmek için gerekli.
    // toSp(): kullanıcının yazı büyütme ayarını hesaba katarak çevirir; böylece emoji yazı büyütülünce
    // kutudan taşmaz, hep kutunun yarısı kadar kalır.
    val emojiSize = with(LocalDensity.current) { (size * 0.5f).toSp() }
    Box(
        // Modifier sırası önemli: önce boyut, sonra zemin (zemin o boyutta çizilir).
        // copy(alpha = 0.18f): aynı renk, %18 görünür (açık bir ton). Kenar yuvarlaklığı kenarın ~%30'u.
        // clearAndSetSemantics { }: bu kutuyu ve içindekini ekran okuyucudan gizler (süs).
        modifier = modifier
            .size(size)
            .background(categoryColor(category).copy(alpha = 0.18f), RoundedCornerShape(size * 0.3f))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = category.emoji(), fontSize = emojiSize)
    }
}
