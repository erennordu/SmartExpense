/*
 * AppSnackbar.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın TEK snackbar'ını (ekranın altında beliren kısa bildirim şeridi) bütün ekranlara açar:
 *     LocalAppSnackbar -> snackbar'ı yöneten SnackbarHostState'i dağıtan CompositionLocal
 *     showUndo(...)    -> "Migros silindi · GERİ AL" gibi bir bildirim gösterir; GERİ AL'a basıldıysa true döner
 *
 * Ne işe yarar:
 *   HCI kuralı "onay sorma, geri almayı sun": silmeden önce "Emin misin?" penceresi yerine işi hemen yapıp
 *   birkaç saniye "GERİ AL" seçeneği veriyoruz. Snackbar uygulama düzeyinde (MainActivity'nin Scaffold'unda)
 *   duruyor; böylece ekran değişse de (ör. form kapanıp sekmeye dönülünce) bildirim görünmeye devam eder.
 *
 * Kullandığı dosyalar:
 *   - Material 3 kütüphanesi -> SnackbarHostState, SnackbarResult
 *
 * Bu dosyayı kullananlar:
 *   - MainActivity.kt -> SnackbarHostState'i oluşturur, Scaffold'a SnackbarHost olarak koyar ve
 *                        LocalAppSnackbar ile sağlar; kaydetten sonra showUndo çağırır
 *   - ui/expenses/ExpensesRoute.kt    -> LocalAppSnackbar.current'ı alıp ExpensesViewModel'e verir
 *   - ui/expenses/ExpensesViewModel.kt -> deleteWithUndo: silmeden sonra showUndo ("… silindi · GERİ AL")
 *   - test/.../ui/expenses/ExpensesViewModelTest.kt -> silme / geri alma testleri
 */
package com.eren.smartexpense.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

// SnackbarHostState: snackbar'ın "kumandası". showSnackbar ile bildirim gösterilir; SnackbarHost (ekrana
// çizen kısım) bu kumandayı dinler. CompositionLocal ile dağıtıyoruz ki her ekran aynı kumandayı kullansın.
// staticCompositionLocalOf: kumanda nesnesi hiç değişmez (içindeki bildirim değişir, nesne aynı kalır).
// { SnackbarHostState() }: provide edilmemişse (ör. tek bir ekranın testi) çökmemek için boş bir kumanda.
// O kumandayı çizen bir SnackbarHost olmadığından bildirim görünmez; testler kendi kumandalarını provide etmeli.
val LocalAppSnackbar: ProvidableCompositionLocal<SnackbarHostState> =
    staticCompositionLocalOf { SnackbarHostState() }

/**
 * "message · undoLabel" bildirimini gösterir ve kullanıcı bir şey yapana ya da süre dolana kadar BEKLER.
 * Dönüş: undoLabel'a (GERİ AL) basıldıysa true, kapandıysa / süre dolduysa false.
 * suspend: bildirim açık kaldığı sürece bekler; bu yüzden bir coroutine içinden çağrılır (scope.launch).
 * Önce ekrandaki bildirimi kapatır: art arda iki silmede ikincisi sırada beklemesin, hemen görünsün.
 * (Kapanan ilk bildirimin showUndo'su false döner.)
 */
suspend fun SnackbarHostState.showUndo(message: String, undoLabel: String): Boolean {
    // currentSnackbarData: şu an ekranda olan bildirim (yoksa null). ?. : null değilse dismiss() çağır.
    currentSnackbarData?.dismiss()
    // SnackbarDuration.Long: yaklaşık 10 saniye. Eylem butonu olan bildirimde kısa süre yetmez (okuyup
    // karar vermek ve butona uzanmak zaman alır).
    val result = showSnackbar(
        message = message,
        actionLabel = undoLabel,
        duration = SnackbarDuration.Long,
    )
    return result == SnackbarResult.ActionPerformed
}
