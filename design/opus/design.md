# SmartExpense – Opus Tasarımı: "Tek bakışta, tek dokunuşta"

Görsel taslak: [mockup.html](mockup.html) (açık + karanlık tema, 4 ekran)

## Çıkış noktası: diğer iki taslağın ve rakiplerin eksikleri
| Sorun | Nerede gördük | Bu tasarımdaki çözüm |
|---|---|---|
| Yüzen **+** düğmesi içeriğin üstüne biniyor | Sonnet (asistan ekranı), birçok rakip | **+** alt gezinme çubuğunun *içinde*; hiçbir ekranda içeriği kapatmaz |
| Yapay zekâ ayrı bir sekmede saklı | Rakiplerin çoğu, iki taslak da | Ana sayfada **soru kutusu** var: soru sormak için sekme değiştirmek gerekmiyor |
| "Geçen aya göre" grafiği okumak zor | Spendee, Wallet (pasta grafikleri) | **Ortadan ayrılan çubuklar**: sola = azaldı (yeşil), sağa = arttı (kırmızı), en büyük değişim en üstte |
| Fiş taradıktan sonra uzun form | Expensify, Wallet | Tarama sonucu **3 alan + Kaydet**. Her alan tek dokunuşla düzeltilir |
| Rakamlar birbiriyle çelişiyor | Haiku taslağı | Tüm örnek veri tek tabloda hesaplandı (aşağıda) |

## Tasarım ilkeleri
1. **Ana sayfada 3 soru cevaplanır:** Ne kadar harcadım? Bütçem ne durumda? Ne değişti?
2. **Harcama ekleme ≤ 2 dokunuş:** + → kamera açılır (fiş tara varsayılan) → Kaydet.
3. **Renk tek başına anlam taşımaz:** kırmızı/yeşilin yanında daima ▲/▼ ve +/− yazısı var (renk körlüğü).
4. **Yapay zekânın yaptığı her şey ✨ ile işaretli** ve amber renkte; kullanıcı neyin otomatik olduğunu bilir.

## Ekranlar
**1 · Ana Sayfa:** Ay seçici → gradyanlı özet kartı (toplam, geçen aya göre değişim, bütçe çubuğu, kalan gün) → ✨ soru kutusu (mikrofonlu) → tek satırlık kategori dağılım çubuğu + ilk 4 kategori → AI içgörü kartı ("Neden? ›" asistana götürür) → güne göre gruplu son harcamalar.

**2 · Harcama ekle:** + düğmesi doğrudan kamerayı açar; fiş çerçevesi ve tarama çizgisi. Alttan açılan panelde sekmeler (Fiş tara / Elle gir / Galeri), okunan tutar büyük yazıyla, Mağaza–Tarih–Kategori alanları, "Tekrar" ve "Kaydet".

**3 · Analiz:** "Neler değişti? / Dağılım / Trend" sekmeleri. Üstte iki kart (toplam ve ▲4 · ▼4 kategori). Ortadan ayrılan çubuk listesi. Altta olumlu bir içgörü (motivasyon).

**4 · Asistan:** Sohbet; cevaplar küçük karşılaştırma grafikleri içerir. Hazır soru çipleri. Yazma kutusu gezinme çubuğunun üstünde sabit.

## Renk paleti
| Rol | Açık | Karanlık |
|---|---|---|
| Arka plan | `#F6F7FB` | `#0B0F1A` |
| Yüzey (kart) | `#FFFFFF` | `#141A29` |
| Yüzey varyantı | `#EEF1F8` | `#1D2436` |
| Metin / ikincil metin | `#0F172A` / `#64748B` | `#E8ECF6` / `#8E99B3` |
| Birincil (mavi) | `#3355FF` → `#6A4DFF` gradyan | `#7B93FF` |
| AI vurgusu (amber) | `#D98A00` zemin `#FFF4DB` | `#FBBF24` zemin `#33290F` |
| Arttı (kötü) | `#D93A3F` | `#FF6B6F` |
| Azaldı (iyi) | `#14915A` | `#3DD68C` |

**Kategori renkleri (her yerde sabit):** Market `#22A06B` 🛒 · Yeme-İçme `#F97316` 🍽️ · Faturalar `#8B5CF6` 💡 · Ulaşım `#0EA5E9` 🚌 · Alışveriş `#EC4899` 🛍️ · Eğlence `#EAB308` 🎬 · Sağlık `#EF4444` 💊 · Diğer `#94A3B8` 📦

## Örnek veri (Kasım vs Ekim 2026, ₺)
| Kategori | Ekim | Kasım | Fark |
|---|---|---|---|
| Market | 3.780 | 4.120 | +340 (%9) |
| Yeme-İçme | 2.450 | 3.260 | +810 (%33) |
| Faturalar | 2.950 | 2.890 | −60 (%2) |
| Ulaşım | 1.900 | 1.540 | −360 (%19) |
| Alışveriş | 2.640 | 1.980 | −660 (%25) |
| Eğlence | 610 | 720 | +110 (%18) |
| Sağlık | 300 | 450 | +150 (%50) |
| Diğer | 370 | 340 | −30 (%8) |
| **Toplam** | **15.000** | **15.300** | **+300 (%2)** |

## Compose karşılıkları
- Alt gezinme: `NavigationBar` + `NavigationBarItem` (ortadaki + özel bir `FilledIconButton`)
- Özet kartı: `Card` + `Brush.linearGradient` arka plan, bütçe için `LinearProgressIndicator`
- Soru kutusu: tıklanabilir `Surface` (gerçek yazma Asistan ekranında `TextField`)
- Kategori dağılımı ve ortadan ayrılan çubuklar: `Row` + `Box(Modifier.weight(...))` ya da `Canvas`
- Harcama ekle paneli: `ModalBottomSheet`, sekmeler için `SegmentedButton`
- Kategori seçimi: `FilterChip`
- Ay seçici: `IconButton` ◀ ▶ + `Text`
