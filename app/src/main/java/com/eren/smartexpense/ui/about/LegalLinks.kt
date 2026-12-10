/*
 * LegalLinks.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Hakkında sayfasında kullanılan dış adresleri ve e-posta adresini tek yerde tutar; dile göre
 *   doğru gizlilik/koşullar sayfasının adresini üretir. Adres değişirse sadece burası düzeltilir.
 *
 * Kim çağırır: ui/about/AboutScreen.kt ve LegalLinksTest.kt.
 * Ne çağırır: hiçbir şey (saf Kotlin; Android'e bağlı değil, bu yüzden bilgisayarda test edilebilir).
 */
package com.eren.smartexpense.ui.about

// const val: derleme anında bilinen sabit. Tüm yasal sayfalar bu adresin altında (GitHub Pages).
const val LEGAL_BASE_URL = "https://erennordu.github.io/SmartExpense/"
const val CONTACT_EMAIL = "erennordu77@gmail.com"

// Dil etiketi (ör. "tr-TR", "en", "de") "tr" ile başlıyorsa Türkçe sayfa, aksi halde İngilizce sayfa.
private fun suffixFor(languageTag: String): String =
    if (languageTag.startsWith("tr", ignoreCase = true)) "tr" else "en"

fun privacyUrl(languageTag: String): String = "${LEGAL_BASE_URL}privacy-${suffixFor(languageTag)}.html"

fun termsUrl(languageTag: String): String = "${LEGAL_BASE_URL}terms-${suffixFor(languageTag)}.html"

// market:// adresi Play Store uygulamasını doğrudan açar; yüklü değilse web adresi yedek olarak kullanılır.
fun playStoreUri(packageName: String): String = "market://details?id=$packageName"

fun playStoreWebUrl(packageName: String): String = "https://play.google.com/store/apps/details?id=$packageName"
