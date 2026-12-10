/*
 * CsvExport.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamaları CSV dosyasına (Excel'in açabildiği, noktalı virgülle ayrılmış düz yazı) yazar.
 *   Ayarlar > Veri > "Harcamaları dışa aktar" bunu kullanır.
 *   İki parça var:
 *     - expensesToCsv    -> SAF fonksiyon: harcama listesini CSV yazısına çevirir (telefon gerekmez, kolay test edilir)
 *     - writeExpensesCsv -> o yazıyı kullanıcının seçtiği dosyaya yazar (dosya işi burada)
 *
 * Kim çağırır:
 *   - MainViewModel.exportCsv -> kullanıcının seçtiği dosya adresini (uri) ve harcama listesini verir
 *   - androidTest dışındaki testler: CsvExportTest expensesToCsv'yi dener
 *
 * Ne çağırır:
 *   - ContentResolver.openOutputStream -> Android'in "bu adrese yaz" kapısı
 *
 * Biçim kararları: dosya başında UTF-8 BOM (Excel Türkçe harfleri doğru okusun diye), ayraç ';'
 * (Türkçe Excel ',' yerine ';' bekler), tutar "125,50" (virgüllü), tarih yyyy-MM-dd.
 */
package com.eren.smartexpense.data.export

import android.content.ContentResolver
import android.net.Uri
import com.eren.smartexpense.data.model.Expense

// const val: derleme zamanında bilinen sabit. "﻿" = BOM, dosyanın başındaki görünmez işaret:
// "bu dosya UTF-8 ile yazıldı". Excel bunu görünce ş, ğ, ı gibi harfleri bozmaz.
private const val BOM = "﻿"
private const val SEPARATOR = ";"
private const val HEADER = "Tarih;Mağaza;Kategori;Tutar;Abonelik"

fun expensesToCsv(expenses: List<Expense>): String {
    // StringBuilder: yazıyı parça parça ekleyip büyütmek için (her seferinde yeni String üretmekten verimli).
    val builder = StringBuilder()
    builder.append(BOM).append(HEADER).append('\n')
    for (expense in expenses) {
        val fields = listOf(
            expense.date.toString(), // LocalDate.toString() zaten yyyy-MM-dd verir
            expense.storeName,
            expense.category.name,   // enum adı ("GROCERY"): dilden bağımsız, makinece okunur
            formatKurusForCsv(expense.amountInKurus),
            if (expense.subscriptionId != null) "evet" else "hayır",
        )
        builder.append(fields.joinToString(SEPARATOR) { quoteIfNeeded(it) }).append('\n')
    }
    return builder.toString()
}

// 12550 -> "125,50". Locale'e bakmadan elle yazıyoruz: dosya her telefonda aynı çıksın.
private fun formatKurusForCsv(amountInKurus: Long): String {
    val sign = if (amountInKurus < 0) "-" else ""
    val absolute = kotlin.math.abs(amountInKurus)
    val lira = absolute / 100
    val kurus = absolute % 100
    // padStart(2, '0'): tek haneli kuruşu başa 0 koyarak iki haneye tamamlar (5 -> "05").
    return "$sign$lira,${kurus.toString().padStart(2, '0')}"
}

// CSV kuralı: alan ayraç ';', tırnak '"' ya da satır sonu içeriyorsa alanı tırnak içine al ve içindeki
// tırnakları ikiye katla. Yoksa dosya sütunları kayardı.
private fun quoteIfNeeded(field: String): String {
    val needsQuotes = field.contains(';') || field.contains('"') || field.contains('\n') || field.contains('\r')
    return if (needsQuotes) "\"" + field.replace("\"", "\"\"") + "\"" else field
}

fun writeExpensesCsv(resolver: ContentResolver, uri: Uri, expenses: List<Expense>) {
    val text = expensesToCsv(expenses)
    // openOutputStream null dönebilir (adres açılamadıysa); error(...) bu durumda anlaşılır bir hata fırlatır.
    // use { }: iş bitince (hata olsa bile) akışı kapatır.
    val stream = resolver.openOutputStream(uri) ?: error("Dosya açılamadı: $uri")
    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
}
