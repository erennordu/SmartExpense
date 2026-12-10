/*
 * CsvExport.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcamaları CSV dosyasına (Excel'in açabildiği, noktalı virgülle ayrılmış düz yazı) yazar.
 *   Ayarlar > Veri > "Harcamaları dışa aktar" bunu kullanır.
 *
 * Kim çağırır:
 *   - MainViewModel.exportCsv -> kullanıcının seçtiği dosya adresini (uri) ve harcama listesini verir
 *
 * Durum: TEMEL ADIMDA YER TUTUCU. İçini "Ayarlar sayfası" görevi dolduracak (expensesToCsv + gerçek yazma).
 */
package com.eren.smartexpense.data.export

import android.content.ContentResolver
import android.net.Uri
import com.eren.smartexpense.data.model.Expense

fun writeExpensesCsv(resolver: ContentResolver, uri: Uri, expenses: List<Expense>) {
    TODO("Ayarlar görevi dolduracak")
}
