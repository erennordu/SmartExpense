/*
 * ExpenseFormRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama formunun (yeni ekleme, fişten okuma ve düzenleme) giriş noktası. AddExpenseScreen'i çizer ve
 *   MainActivity'nin verdiği her şeyi ona iletir. İmza (parametre listesi) sabittir; MainActivity buna güvenir.
 *
 * Ne işe yarar:
 *   MainActivity "route" fonksiyonlarını çağırır, ekranın iç yapısını bilmez. Burası ince bir köprüdür:
 *   Route = "uygulamaya bağlanan" kısım, Screen = "sadece çizen" kısım. Böylece Screen testte ve önizlemede
 *   MainActivity olmadan çalışır.
 *   Kaydedilen harcamanın fişten mi geldiğini (✨ fişten) AddExpenseScreen belirler:
 *     fromReceipt = tarama başarılı oldu (scanState Success) YA DA düzenlenen harcama zaten fiştendi.
 *   Parametreler:
 *     existing          -> düzenlenen harcama (null = yeni harcama)
 *     scanState         -> fiş okumanın durumu (Idle / Loading / Success / Error)
 *     recentCategories  -> son harcamaların kategorileri; çiplerde önerilenden sonra gösterilir
 *     onSave            -> hazır harcamayla çağrılır (MainActivity kaydeder, "GERİ AL" bildirimini gösterir ve sekmeye döner)
 *     onCancel          -> "Vazgeç" ve üstteki geri oku (MainActivity formu kapatır)
 *     receiptImageUri   -> okunan fişin fotoğrafı (yoksa null); AddExpenseScreen'e olduğu gibi iletilir.
 *                          MainActivity, tarama sürerken / bitince ve harcama düzenlenmiyorsa verir; yoksa null
 *   Fiş okuma hatasında (Error) bu form bir mesaj çizmez; MainActivity ScanErrorSheet'i formun üstüne açar.
 *
 * Kullandığı dosyalar:
 *   - ui/addexpense/AddExpenseScreen.kt -> asıl form
 *   - ui/scan/ReceiptScanState.kt       -> scanState tipi
 *   - data/model/Expense.kt, Category.kt -> harcama ve kategori tipleri
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> "add_expense" ve "edit_expense/{expenseId}" adreslerinde çizer
 */
package com.eren.smartexpense.ui.addexpense

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.scan.ReceiptScanState

@Composable
fun ExpenseFormRoute(
    existing: Expense?,
    scanState: ReceiptScanState,
    recentCategories: List<Category>,
    onSave: (Expense) -> Unit,
    onCancel: () -> Unit,
    receiptImageUri: Uri? = null,
    // Asistanın önerdiği taslak (yoksa null). Yalnızca yeni harcama formunda anlamlı; AddExpenseScreen'e olduğu gibi geçer.
    prefill: Expense? = null,
) {
    AddExpenseScreen(
        onSave = onSave,
        expenseToEdit = existing,
        prefill = prefill,
        // Düzenlemede tarama durumu forma karışmasın: AddExpenseScreen existing doluyken scanState'i zaten yok sayar,
        // ama burada da Idle veriyoruz ki niyet açık olsun.
        scanState = if (existing != null) ReceiptScanState.Idle else scanState,
        recentCategories = recentCategories,
        onCancel = onCancel,
        // Fişin fotoğrafı: banner küçük resmi için forma iletilir (null = resim yok).
        receiptImageUri = receiptImageUri,
        modifier = Modifier.fillMaxSize(),
    )
}
