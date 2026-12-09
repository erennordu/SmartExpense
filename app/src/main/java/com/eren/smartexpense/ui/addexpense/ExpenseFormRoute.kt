/*
 * ExpenseFormRoute.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama formunun (yeni ekleme, fişten okuma ve düzenleme) giriş noktası. ŞİMDİLİK bir taslak (stub):
 *   bugünkü AddExpenseScreen'i çizer ve "Kaydet"te gelen harcamaya fromReceipt değerini yazıp onSave'e verir.
 *   HCI fiş kontrol ekranı (Görev 6) bu dosyanın İÇİNİ yeniden yazacak; imza DEĞİŞMEYECEK.
 *
 * Ne işe yarar:
 *   Kaydedilen harcamanın fişten mi geldiğini (✨ fişten) tek bir kuralla belirler:
 *     fromReceipt = tarama başarılı oldu (scanState Success) YA DA düzenlenen harcama zaten fiştendi.
 *   Parametreler:
 *     existing          -> düzenlenen harcama (null = yeni harcama)
 *     scanState         -> fiş okumanın durumu (Idle / Loading / Success / Error)
 *     recentCategories  -> son 5 harcamanın kategorileri (Görev 6 bunları önce gösterecek; taslakta kullanılmıyor)
 *     onSave            -> hazır harcamayla çağrılır (MainActivity kaydeder ve sekmeye döner)
 *     onCancel          -> "Vazgeç" (taslakta buton yok; geri tuşunu MainActivity yakalıyor)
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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.data.model.Expense
import com.eren.smartexpense.ui.scan.ReceiptScanState

@Suppress("UNUSED_PARAMETER")
@Composable
fun ExpenseFormRoute(
    existing: Expense?,
    scanState: ReceiptScanState,
    recentCategories: List<Category>,
    onSave: (Expense) -> Unit,
    onCancel: () -> Unit,
) {
    AddExpenseScreen(
        onSave = { expense ->
            // "is": tip kontrolü. scanState bir Success ise fiş okunmuş demektir.
            // existing?.fromReceipt == true: düzenlenen harcama varsa ve fiştense (null ise false sayılır).
            val fromReceipt = scanState is ReceiptScanState.Success || existing?.fromReceipt == true
            onSave(expense.copy(fromReceipt = fromReceipt))
        },
        expenseToEdit = existing,
        // Düzenlemede tarama durumu forma karışmasın (eski davranış: düzenleme formu scanState almıyordu).
        scanState = if (existing != null) ReceiptScanState.Idle else scanState,
        modifier = Modifier.fillMaxSize(),
    )
}
