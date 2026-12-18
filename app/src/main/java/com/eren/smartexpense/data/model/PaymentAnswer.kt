/*
 * PaymentAnswer.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   "Kira ödendi mi?" sorusuna verilen son cevap: PAID (Ödedim) ya da SKIPPED (Bu ay ödeme yok).
 *
 * Ne işe yarar:
 *   "Geri al" doğru işi geri alsın (ödendiyse harcama silinir, taksit geri eklenir; atlandıysa ikisi de yok).
 *
 * Bu dosyayı kullananlar:
 *   - data/model/Subscription.kt -> lastAnswer; Room enum'u adıyla ("PAID") saklar
 *   - data/subscriptions/PaymentQuestions.kt, ui/payments/PaymentsScreen.kt
 */
package com.eren.smartexpense.data.model

enum class PaymentAnswer { PAID, SKIPPED }
