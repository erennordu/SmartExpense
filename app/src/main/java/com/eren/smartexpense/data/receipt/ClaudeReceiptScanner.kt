package com.eren.smartexpense.data.receipt

// ": ReceiptScanner" -> bu sınıf ReceiptScanner sözleşmesini kabul ediyor, scan'i yazmak zorunda.
// private val apiKey: anahtarı dışarıdan alıyor (AppContainer, BuildConfig.ANTHROPIC_API_KEY'i verecek).
class ClaudeReceiptScanner(private val apiKey: String) : ReceiptScanner {

    // override: "sözleşmedeki scan fonksiyonunu ben şöyle yazıyorum".
    override suspend fun scan(jpeg: ByteArray): ScannedReceipt {
        // Anahtar yoksa internete hiç çıkma: istek nasılsa reddedilirdi. isBlank: boş ya da sadece boşluk.
        if (apiKey.isBlank()) throw ReceiptScanException.NoApiKey()

        TODO("Claude isteği bir sonraki parçada yazılacak")
    }
}
