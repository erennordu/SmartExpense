/*
 * LanguageOption.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Kullanıcının dil penceresinde seçebileceği üç seçeneği tanımlar (Telefonun dili / Türkçe /
 *   English) ve Android'in verdiği dil etiketi yazısını ("tr-TR" gibi) bu seçeneklerden birine çevirir.
 *
 * Ne işe yarar:
 *   Dil penceresi (LanguageDialog) "şu an hangisi seçili?" sorusunu bu çeviriyle cevaplıyor.
 *   Çeviri saf bir fonksiyon (Android'e bağlı değil), bu yüzden bilgisayarda hızlıca test edilebiliyor.
 *   Her seçeneğin tag değeri, AppCompatDelegate.setApplicationLocales'e verilen dil etiketidir;
 *   boş etiket "dili seçme, telefonunkini izle" demektir.
 *
 * Kullandığı dosyalar:
 *   - Yok (sadece Kotlin'in kendi yazı fonksiyonları).
 *
 * Bu dosyayı kullananlar:
 *   - ui/language/LanguageDialog.kt -> seçenekleri satır satır çizer, seçili olanı işaretler
 *   - MainActivity.kt               -> şu anki dili okuyup languageOptionFromTags ile seçeneğe çevirir,
 *                                      seçilen seçeneğin tag'ini AppCompatDelegate'e verir
 *   - test/.../LanguageOptionTest.kt -> çeviriyi kontrol eder
 */
package com.eren.smartexpense.ui.language

// enum class: sınırlı sayıda, önceden bilinen değerlerden oluşan tip. Burada sadece üç dil seçeneği olabilir.
// Parantez içindeki tag: her seçeneğin yanında taşıdığı dil etiketi (tr, en; boş = telefonun dili).
enum class LanguageOption(val tag: String) {
    SYSTEM(""),
    TURKISH("tr"),
    ENGLISH("en"),
}

// AppCompatDelegate.getApplicationLocales().toLanguageTags() "tr-TR" ya da "en,tr" gibi bir yazı döndürür
// (virgülle ayrılmış, öncelik sırasına göre dil listesi). Biz sadece ilk dile bakıyoruz ve bölge kısmını
// ("-TR", "_US") atıp yalnızca dil koduna ("tr") bakıyoruz. Tanımadığımız dil -> SYSTEM.
fun languageOptionFromTags(tags: String): LanguageOption {
    val firstLanguage = tags
        .substringBefore(',')   // "en,tr" -> "en"
        .substringBefore('-')   // "tr-TR" -> "tr"
        .substringBefore('_')   // eski yazım "tr_TR" -> "tr"
        .trim()
        .lowercase()
    // entries: enum'daki bütün seçenekler. Boş dil kodu hiçbir gerçek dille eşleşmesin diye isNotEmpty kontrolü.
    return LanguageOption.entries.firstOrNull { it.tag.isNotEmpty() && it.tag == firstLanguage }
        ?: LanguageOption.SYSTEM
}
