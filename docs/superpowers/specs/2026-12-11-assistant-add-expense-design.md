# Asistanda harcama ekleme: tasarım

Tarih: 2026-12-11 · Durum: onay bekliyor · Boyut: orta (küçük adımlarla ilerlenecek)

## Amaç ve neden
Kullanıcı asistana "dün Migros'a 250 TL ekle" yazsın, harcama formunu elle doldurmadan kayıt oluşsun.
Neden: elle giriş zahmeti uygulamayı bırakma sebebi; asistan altyapısı (Claude cümleyi JSON'a çevirir, hesabı/kaydı kod yapar) zaten var.

## Hedefler
- Cümleden mağaza, tutar, tarih, kategori (ve varsa not) çıkarmak.
- Sohbette bir **öneri kartı** göstermek: **Kaydet** ve **Düzenle** düğmeleri.
- Kaydet: harcamayı yazar, "Geri al" sunar. Düzenle: mevcut harcama formunu bu bilgilerle dolu açar.
- Belirsiz cümlede (tutar yok) tahmin etmek yerine soru sormak.

## Hedef olmayanlar
- Silme, güncelleme, toplu ekleme ("3 harcama ekle"), gelir ekleme: bu turda yok.
- Takip soruları ("peki geçen ay?") ve sohbet geçmişi: ayrı iş.
- Sesle giriş: ayrı iş.

## Anti-hedef (başarısızlık sayılır)
- Kullanıcı onaylamadan kayıt düşmesi.
- Yanlış tutar/tarihin sessizce kaydedilmesi.
- Harcama verisinin Claude'a gönderilmesi (yalnızca cümle ve bugünün tarihi gider).

## Yaklaşımlar
1. **Yalnızca form ön-doldurma:** asistan formu açar, kayıt formdan. En güvenli ve küçük, ama sohbet akışı bölünür.
2. **Sohbette kart + Kaydet/Düzenle (seçilen):** akış sohbette kalır, form da gerektiğinde açılır. Biraz daha fazla iş (yeni balon türü, yazma yolu).
3. **Claude'un doğrudan kaydetmesi (araç kullanımı):** onaysız yazma riski; reddedildi.
Seçim gerekçesi: "vay" etkisi sohbette kalmasından gelir, yanlış anlamaya karşı güvence kart + Düzenle + Geri al'dır. (Kullanıcı seçimi tasarımcıya bıraktı.)

## Tasarım
- `SpendingQuery.QueryType`: yeni değer `ADD_EXPENSE`. Şemaya ek alanlar: `amountInKurus` (tam sayı ya da null), `note`, `needsClarification` (tutar/mağaza yoksa true). Mevcut alanlar (`store`, `category`, `from`) yeniden kullanılır: tarih `from` içinde (tek gün).
- `ClaudeQuestionParser` talimatı: "ekle / kaydet / girdim" cümleleri için `ADD_EXPENSE`; tutarı kuruş tam sayı olarak yaz; belirsizse `needsClarification`.
- Yeni cevap türü `SpendingAnswer.ExpenseDraft(...)` ya da ayrı `ChatMessage.ExpenseSuggestion`. Doğrulama kodda yapılır: tutar > 0, tarih bugünden ileri değil, kategori listeden, mağaza boş değil. Doğrulama geçmezse kart yerine "Şunu anlayamadım: ..." mesajı.
- `AskViewModel`: `confirmSuggestion(id)` ve `editSuggestion(id)`. Kaydet `ExpenseRepository.addExpense`'i (MainViewModel üzerinden) çağırır; "Geri al" mevcut `restoreExpense`/silme akışını kullanır.
- Düzenle: formu taslakla açmak için taslak bir yerde tutulur (öneri: `MainViewModel` içinde `draftExpense`); `add_expense` ekranı bunu başlangıç değeri olarak okur. Dikkat: taslak `expenseToEdit` gibi geçirilirse id=0 "düzenleme" sanılabilir; builder ayrı `initialValues` parametresi eklesin.
- Tüm kullanıcı metinleri `strings_assistant.xml` (tr + en).

## Kısıtlar
- Model şu an `claude-haiku-5-5` (deneme). Kayıt yazan özellik için Haiku'nun doğruluğu ayrıca denenecek; yetmezse Sonnet 5.5.
- Para hep kuruş (Long). Tarih göreli ("dün") Claude'dan gelir, kod doğrular.
- API anahtarı yayından önce backend arkasına taşınmalı (mevcut güvenlik kuralı).

## Builder'a bırakılanlar
- Kartın görünümü (Material 3, mevcut balon stiline uyumlu).
- Tek mesajda iki harcama gelirse: ilkini önermek ya da "teker teker ekleyelim" demek (küçük karar, builder seçer).
- Test: `ADD_EXPENSE` parse, doğrulayıcı, Kaydet/Düzenle akışı için birim testleri.
