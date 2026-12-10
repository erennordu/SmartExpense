/*
 * SearchText.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   normalizeForSearch(text): bir yazıyı aramaya hazır hale getirir. Türkçe kuralıyla küçültür, sonra
 *   noktasız "ı" harfini "i" yapar. Sonuç: "MIGROS", "MİGROS", "Migros", "mıgros" hepsi "migros" olur.
 *
 * Ne işe yarar:
 *   Türkçede iki ayrı I var: noktalı İ/i ve noktasız I/ı. Türkçe kuralıyla "MIGROS" küçülünce "mıgros"
 *   (noktasız ı) olur ve kullanıcının yazdığı "migros" ile eşleşmezdi; fişlerde de aramalarda da insanlar bu
 *   harfleri karıştırır. Locale vermeden lowercase() demek de yetmez: sonuç telefonun diline bağlı kalırdı.
 *   Eskiden aynı fonksiyon iki dosyada ayrı ayrı yazılıydı; şimdi tek yerde. Böylece Harcamalar araması ile
 *   asistanın mağaza süzmesi hep aynı kurala uyar.
 *   Neden data paketinde? İki kullanıcıdan biri veri katmanında (data/ask). Veri katmanı arayüz (ui) paketine
 *   bağımlı olmamalı; ui ise data'yı zaten kullanıyor. O yüzden ortak yer data.
 *
 * Kullandığı dosyalar:
 *   - java.util.Locale -> Türkçe büyük/küçük harf kuralı (Java'nın hazır sınıfı)
 *
 * Bu dosyayı kullananlar:
 *   - ui/expenses/ExpensesLogic.kt   -> filterExpenses: arama yazısını mağaza adı ve notla karşılaştırırken
 *   - data/ask/SpendingAnswer.kt     -> matches: sorudaki mağaza adını harcamanın mağaza adıyla karşılaştırırken
 *   - test/.../data/SearchTextTest.kt -> birim testleri
 */
package com.eren.smartexpense.data

import java.util.Locale

// Türkçe dil kuralı ("tr-TR"): "İ" küçülünce "i", "I" küçülünce "ı" olur.
// private: sadece bu dosya kullanır; dışarıya sadece fonksiyon açık.
private val turkishLocale: Locale = Locale.forLanguageTag("tr-TR")

// Önce Türkçe kurallarla küçült, sonra ı'yı i yap (açıklama dosyanın başında).
fun normalizeForSearch(text: String): String =
    text.lowercase(turkishLocale).replace('ı', 'i')
