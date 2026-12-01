# SmartExpense – Arayüz Tasarımı (sonnet)

> Not: Rakip bulguları web araması yapılmadan, bilinen uygulama davranışlarından derlenmiştir (süre kısıtı). Güncel ekran görüntüleriyle doğrulanması önerilir.

## 1. Rakip analizi

| Uygulama | Güçlü yanlar | Zayıf yanlar |
|---|---|---|
| Spendee | Güzel renkli kategori ikonları, cüzdan paylaşımı | Gider eklemek 4-5 dokunuş, halka grafik tek başına "ne değişti?" sorusunu yanıtlamaz |
| Wallet (BudgetBakers) | Zengin raporlar, banka bağlantısı | Çok sekme/filtre, yoğun ve karmaşık; yeni kullanıcı kaybolur |
| Monefy | Tek ekranda hızlı ekleme (halka üzerinde kategori) | Eski görünüm, analiz zayıf, geçen ayla kıyas yok |
| YNAB | Bütçe disiplini, hedefler | Dik öğrenme eğrisi, kavram yükü (zarf yöntemi) |
| Copilot Money | Çok şık, sade; otomatik kategori | Sadece iOS, abonelikli; manuel/fiş akışı zayıf |
| Expensify | Fiş tarama (SmartScan) güçlü | Kurumsal his, kişisel kullanıma ağır; tarama sonrası çok alan |
| Money Manager | Takvim görünümü, çok özellik | Reklam ve kalabalık menüler |
| Cleo | Sohbet ile eğlenceli etkileşim | Sohbet ana akış; hızlı sayısal özet zayıf |

## 2. Kapatılan boşluklar

1. **Ekleme çok uzun** → Her ekranda tek büyük "+" ; fiş tarama 2 dokunuş (FAB → Fiş Tara → Kaydet).
2. **Grafik var ama "ne değişti?" yok** → Geçen aya göre kategori farkı (↑/↓, ₺ ve %) tek bakışta, renk + ok + metin ile (renk körlüğü uyumlu).
3. **Karmaşık menüler** → Sadece 4 sekme; her ekran tek amaçlı.
4. **Yapay zekâ gizli/ayrı** → Sohbet kendi sekmesinde, hazır soru çipleri ile yazmadan sorulur.
5. **Tarama sonrası form yorgunluğu** → AI alanları doldurur, kullanıcı sadece onaylar; düşük güvenli alan sarı vurgulanır.
6. **Önce "Merhaba" yerine değer** → Ana ekranda önce bu ay toplamı + geçen aya göre durum.

## 3. Tasarım sistemi

### Renkler
| Rol | Açık | Koyu |
|---|---|---|
| primary | `#5B4BDB` | `#A79CFF` |
| onPrimary | `#FFFFFF` | `#1B1245` |
| primaryContainer | `#E6E2FF` | `#3A2FA0` |
| secondary (vurgu/tarama) | `#00B894` | `#3DDBB5` |
| background | `#F7F6FB` | `#0F0E17` |
| surface (kart) | `#FFFFFF` | `#1A1926` |
| surfaceVariant | `#EEEBF7` | `#26243A` |
| onSurface | `#1C1B29` | `#EDEBF8` |
| onSurfaceVariant | `#6B6880` | `#A5A2BD` |
| artış (harcama arttı) | `#E5484D` | `#FF7A7E` |
| azalış (harcama azaldı) | `#12A150` | `#4ADE80` |
| outline | `#D9D5E8` | `#38364E` |

Kural: Artış = kırmızı ama **her zaman ok ve metinle** birlikte verilir.

### Kategori renk + ikon
| Kategori | Renk | İkon (Material Icons) |
|---|---|---|
| Market | `#22C55E` | ShoppingCart |
| Yeme-İçme | `#F97316` | Restaurant |
| Ulaşım | `#3B82F6` | DirectionsBus |
| Faturalar | `#EAB308` | ReceiptLong |
| Alışveriş | `#EC4899` | ShoppingBag |
| Sağlık | `#EF4444` | Favorite / MedicalServices |
| Eğlence | `#8B5CF6` | Movie / SportsEsports |
| Diğer | `#94A3B8` | MoreHoriz |

### Tipografi (Material 3, sistem yazı tipi / Inter önerilir)
- Büyük tutar: `displaySmall` / 36sp, Bold, tabular rakam
- Başlık: `titleLarge` 22sp SemiBold; bölüm başlığı `titleMedium` 16sp
- Gövde: `bodyLarge` 16sp; ikincil `bodyMedium` 14sp
- Etiket/çip: `labelMedium` 12sp
- Para biçimi: `1.234,56 ₺` (tr-TR `NumberFormat`), yerelleştirme için `strings.xml`.

### Boşluk ve şekil
- 4dp tabanlı ızgara: 4/8/12/16/24. Ekran kenar boşluğu 16dp, kart içi 16dp, kartlar arası 12dp.
- Köşe: kart 20dp, çip 12dp, FAB 28dp, giriş alanı 16dp.
- Dokunma hedefi en az 48dp. Gölge yerine tonlu yüzey (tonal elevation).

## 4. Etkileşim kuralları
- Gider ekleme **en çok 2 dokunuş**: FAB → (Fiş Tara | Elle) → Kaydet. Fiş: kamera doğrudan açılır, AI sonucu önizlenir, tek "Kaydet".
- Elle ekleme: tutar alanı otomatik odaklı, sayısal klavye; kategori çipleri tek dokunuş; tarih varsayılan "Bugün".
- Silme: kaydırarak sil + "Geri al" Snackbar (onay penceresi yok).
- Boş durumlar rehberli ("İlk fişini tara").
- Yüklenme: AI okurken iskelet (shimmer) ve ilerleme metni.
- Karanlık tema sistemi izler; ayarlardan elle değiştirilir. Metinler `strings.xml`, tr/en.
- Erişilebilirlik: kontrast ≥4.5:1, ikonlara `contentDescription`, grafikler için metin özeti.

## 5. Ekran spesifikasyonları

### 5.1 Ana Sayfa (Dashboard)
- Üst: küçük selamlama + ay seçici çip ("Kasım 2026").
- **Hero kart** (gradient primary): "Bu ay harcama" 18.420 ₺, altında "Geçen aya göre ↓ %8" rozeti, aylık bütçe ilerleme çubuğu.
- **Kategori şeridi**: yatay kaydırılan renkli çipler (ikon + tutar).
- **Hızlı eylem satırı**: Fiş Tara / Elle Ekle (FAB'a ek kısayol).
- **Son harcamalar**: gün başlıklarıyla gruplanmış liste; satır = renkli ikon, mağaza, kategori, tutar. AI ile okunanlara küçük "✨" rozeti.
- Compose: `Scaffold`, `LazyColumn`, `Card` (hero için `Box` + `Brush.linearGradient`), `AssistChip`/`FilterChip`, `ListItem`, `NavigationBar`, `LargeFloatingActionButton` yerine `FloatingActionButton` (merkezde, çubuğa gömülü).

### 5.2 Gider Ekle (Bottom Sheet)
- `ModalBottomSheet` ile açılır (ekran değiştirmez, hızlı).
- Üstte iki büyük seçenek: **Fiş Tara** (secondary renk, kamera ikonu) ve **Galeriden**.
- Altında elle ekleme: büyük tutar alanı (`OutlinedTextField`, 36sp), kategori `FlowRow` + `FilterChip`, mağaza/not, tarih çipi (`DatePickerDialog`), **Kaydet** (tam genişlik `Button`).
- Tarama sonrası: aynı form AI ile dolu gelir; "AI okudu ✨" etiketi, düşük güven alanı sarı çerçeve.

### 5.3 Aylık Analiz
- Üst: ay gezinme (◀ Kasım 2026 ▶) ve `SegmentedButton` [Kategori | Karşılaştır].
- Halka grafik (Canvas) ortada toplam; dilimlere dokununca kategori vurgulanır.
- **Geçen aya göre listesi** (ana özellik): her satır = ikon, kategori adı, bu ay tutarı, iki ince çubuk (bu ay dolu / geçen ay soluk), sağda rozet `↑ +340 ₺ (%12)` kırmızı veya `↓ −120 ₺ (%9)` yeşil. En çok değişen üstte sıralı.
- Üstte tek cümle AI içgörüsü: "En çok artış Yeme-İçme'de."
- Compose: `Canvas`/Vico grafik kütüphanesi (libs.versions.toml ile), `LinearProgressIndicator`, `AssistChip`.

### 5.4 AI Asistan (Sohbet)
- Üst başlık "Asistan", altında **hazır soru çipleri** ("Bu ay markete ne kadar harcadım?", "Geçen aya göre neyi azalttım?").
- Mesaj balonları: kullanıcı primary, asistan surfaceVariant; yanıtta mini sonuç kartı (tutar + küçük çubuk).
- Alt: `OutlinedTextField` + gönder `IconButton`; mikrofon ikonu (ileride).
- Compose: `LazyColumn(reverseLayout = true)`, `Surface` balonlar, `imePadding()`.

### 5.5 Alt Gezinme
- `NavigationBar` 4 hedef: Ana Sayfa, Analiz, Asistan, Ayarlar; merkezde yükseltilmiş **+ FAB** (Ana Sayfa/Analiz/Asistan'da görünür). Seçili öğede `NavigationBarItem` pill göstergesi.
- Ayarlar: tema, dil, para birimi, bütçe, dışa aktar.

## 6. Uygulama notları (Compose)
- `ui/theme/` altında `Color.kt`, `Type.kt`, `Theme.kt`; `lightColorScheme` / `darkColorScheme`; Android 12+ dinamik renk isteğe bağlı (marka rengi için kapalı varsayılan).
- Kategori renkleri tema dışı `CategoryStyle(color, icon)` enum/sealed sınıfı.
- Önerilen sıra (küçük adımlar): 1) Tema, 2) Alt gezinme iskeleti, 3) Ana Sayfa, 4) Ekleme sheet'i, 5) Analiz, 6) Sohbet.
