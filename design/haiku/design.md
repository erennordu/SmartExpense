# SmartExpense - Tasarım Yönü (Haiku 5.5)

## 1. Rakip uygulamalar: kısa inceleme

Not: Bu inceleme hızlı bir web araştırmasına dayanır. BudgetBakers Money Manager hakkında yeterli inceleme metni bulunamadı; o uygulama için ekran incelemesi yapılmadı.

### Monefy
- **Güçlü yanlar:** Çok sade ve hafif. Kategori dağılımını yüzde olarak gösteriyor. Kullanıcılar tasarımını rakiplerinden daha iyi buluyor.
- **Zayıf yanlar:** Ücretsiz sürümde bütçe oluşturma ve para birimi değiştirme kısıtlı. Tamamen manuel giriş; hızlı ama her harcamayı elle yazmak gerekiyor.

### Spendee
- **Güçlü yanlar:** Hızlı, akıcı ve şık tasarım. Grafikleri özellikle beğeniliyor. Banka bağlantısı var.
- **Zayıf yanlar:** Ücretsiz planda tek cüzdan. Banka senkronizasyonu yavaş ve her bankada çalışmıyor. Kişi bazlı filtre eksik.

### Genel gözlem (ek kaynaklar)
- Kullanıcılar uygulamayı birkaç hafta içinde bırakıyor; çünkü veri girişi "iş gibi" hissettiriyor. Girişi kolaylaştırmak (fiş tarama, hızlı ekleme) en kritik konu.
- "Gerçek karanlık tema" (siyaha yakın) hâlâ sık istenen bir özellik. Bu bir fark yaratma fırsatı.
- Aylık kategori karşılaştırmasını doğrudan ve sade gösteren uygulama az. Bu bizim öne çıkabileceğimiz alan.

### Rakiplerden çıkan dersler
| Ne iyi | Ne kötü | Bizim karşılığımız |
|---|---|---|
| Sade, hızlı giriş (Monefy) | Her şey manuel | Fiş tarama + tek dokunuşla ekleme |
| Şık grafikler (Spendee) | Karmaşık ayar ekranları | Grafikler ana ekranda, ayarlar gizli |
| Yüzde dağılımı (Monefy) | Aylar arası kıyaslama zayıf | "Geçen aya göre" ok ve yüzde rozetleri |
| Hazır kategoriler | Kategori değiştirmek zor | AI otomatik kategori + tek dokunuşla düzeltme |

## 2. Tasarım yönü: "Sakin Defter"

Tek cümle: **Harcamanı bir not defteri kadar hızlı yaz, bir dashboard kadar net gör.**

İlkeler:
1. **Tek ana aksiyon:** Her ekranda bir birincil buton. Ortadaki "+" butonu her yerden harcama eklemeye götürür.
2. **Önce sayı, sonra liste:** Ana ekranda bu ayın toplamı ve geçen aya farkı büyük görünür.
3. **Renkle anlam:** Kategori renkleri her yerde aynı. Artış kırmızı/turuncu, azalış yeşil. Renk tek başına bilgi taşımaz; yanında ok ve yazı da olur (erişilebilirlik).
4. **Yapay zekâ görünür ama sakin:** AI, ayrı bir sekmede "Sor" olarak durur. Otomatik kategorilere küçük bir ✨ rozeti eklenir.
5. **Büyük dokunma alanları:** Minimum 48dp. Yaşlı ve teknoloji konusunda az deneyimli kullanıcılar için yazı boyutu sistem ayarına uyar.
6. **Karanlık tema öncelikli:** Saf siyah yerine koyu yeşil-gri zemin (göz yormaz, OLED için de uygun).

### Ekranlar

**a) Ana ekran (Dashboard)**
- Üstte: "Mart ayı" seçici (ok ile ay değiştirme), sağda bildirim/ayar ikonu.
- Hero kartı: Bu ay toplam harcama (büyük rakam, ₺), altında "Geçen aya göre +%10" rozeti, ince ilerleme çubuğu (bütçe varsa).
- Kategori halkası (donut): Ortada toplam, çevresinde kategori renkleri.
- "Bu ay en çok artan" tek satırlık öneri kartı (AI özeti): "Market harcaman geçen aya göre %8 arttı."
- Son harcamalar: 5 kayıt, her biri kategori ikonu + mağaza + tutar. Dokununca düzenleme.
- Alt: Bottom navigation.

**b) Harcama ekle**
- Üstte iki büyük seçenek kartı: "📷 Fiş tara" (ana aksiyon, dolgulu) ve "✍️ Manuel gir" (çizgili).
- Fiş tarama akışı: Kamera → AI okuyor (kısa yükleme animasyonu) → Tutar, tarih, mağaza dolu gelir → kullanıcı onaylar veya düzeltir.
- Manuel form: Büyük tutar alanı (klavye açık gelir), kategori yatay chip listesi (AI tahmini seçili gelir), tarih, not. Kaydet butonu alt sabit.

**c) Aylık analiz**
- Ay seçici + "Geçen ayla karşılaştır" anahtarı.
- Kategori listesi, her satırda: ikon, ad, bu ay tutarı, çubuk (bu ay dolu, geçen ay ince gölge çizgisi olarak üstüste), fark rozeti ("▲ %8" kırmızımsı / "▼ %12" yeşil).
- Üstte özet: "Geçen aya göre 3 kategoride arttı, 2 kategoride azaldı."
- Sıralama: En büyük fark en üstte.

**d) Yapay zekâ ile sor**
- Sohbet benzeri ekran. Kullanıcı mesajı sağda, cevap solda.
- Cevap içinde küçük özet kartı (tutar + kategori) ve gerekirse mini grafik.
- Hazır öneri chip'leri: "Bu ay markete ne kadar harcadım?", "Geçen ay en çok nereye harcadım?", "Hangi kategoride tasarruf edebilirim?".
- Alt kısımda metin alanı + mikrofon (ileride sesli soru).

**e) Alt gezinme (Bottom Navigation)**
- 4 sekme: 🏠 Özet · 📊 Analiz · ➕ (ortada, yükseltilmiş ekle butonu) · ✨ Sor · ⚙️ Ayarlar. Ayarlar 5. sekme yerine üst sağ ikonda da olabilir; mockup'ta 5 sekme gösterilir.
- Aktif sekme: birincil renk + dolu ikon. Pasif: gri.

## 3. Renk paleti

### Açık tema
| Rol | Hex |
|---|---|
| Birincil (primary) | #2E7D6B |
| Birincil üstü yazı | #FFFFFF |
| Vurgu (AI, rozet) | #F4A259 |
| Arka plan | #F6F8F7 |
| Yüzey (kart) | #FFFFFF |
| Metin | #1B2420 |
| İkincil metin | #6B7772 |
| Artış (kötü) | #D9534F |
| Azalış (iyi) | #2E9E5B |
| Çizgi / ayırıcı | #E1E7E4 |

### Karanlık tema
| Rol | Hex |
|---|---|
| Birincil | #5FD3B5 |
| Birincil üstü yazı | #0E1513 |
| Vurgu (AI, rozet) | #F7B267 |
| Arka plan | #0E1513 |
| Yüzey (kart) | #17201D |
| Metin | #E8F1EE |
| İkincil metin | #8DA19A |
| Artış (kötü) | #FF7B72 |
| Azalış (iyi) | #5FD38D |
| Çizgi / ayırıcı | #26332F |

## 4. Kategori renkleri ve ikonları

| Kategori | İkon | Açık renk | Karanlık renk |
|---|---|---|---|
| Market | 🛒 | #4CAF50 | #6FD173 |
| Yeme-İçme | 🍽️ | #FF7043 | #FF8A65 |
| Ulaşım | 🚌 | #42A5F5 | #64B5F6 |
| Faturalar | 🧾 | #AB47BC | #CE93D8 |
| Alışveriş | 🛍️ | #EC407A | #F06292 |
| Sağlık | 💊 | #26A69A | #4DB6AC |
| Eğlence | 🎬 | #FFCA28 | #FFD54F |
| Diğer | 📦 | #78909C | #90A4AE |

Not: Kategori ikonları Material Symbols ile uygulanabilir (Compose tarafında `material-icons-extended`); mockup'ta emoji kullanıldı.

## 5. Tipografi ve şekil (kısa)
- Yazı: Sistem fontu (Roboto) veya Material 3 varsayılanı. Büyük tutar: 40-48sp, bold.
- Köşe yarıçapı: Kartlar 20dp, butonlar tam yuvarlak (pill).
- Boşluk: 16dp yan boşluk, kartlar arası 12dp.

## 6. Compose'a geçişte öneri
- Renkleri `ui/theme/Color.kt` içinde tanımla, `lightColorScheme` / `darkColorScheme` ile bağla.
- Kategori renkleri ve ikonları tek bir `Category` enum'unda tut; her ekran aynı kaynağı kullansın.
- Kullanıcıya görünen tüm metinler `res/values/strings.xml` içinde olmalı (proje kuralı).
- Mockup'taki ekranlar birer `@Composable` olarak başlayabilir: `HomeScreen`, `AddExpenseScreen`, `AnalysisScreen`, `AskAiScreen`.

## 7. Mockup
`design/haiku/mockup.html` dosyasını tarayıcıda açarak 4 ekranı yan yana görebilirsin. Tek dosya, dış bağlantı yok.
