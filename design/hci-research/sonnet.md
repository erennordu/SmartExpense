# Mobil Uygulama Arayüzü Tasarımında Dikkat Edilecekler: HCI Araştırması (SmartExpense)

> **Kaynak işaretleri:** `[K1]...[K12]` = en alttaki "Kaynaklar" bölümünde listelenen, arama sonuçlarında bulunan kaynak. `[B]` = **kendi bilgimden**, bu araştırmada bir kaynaktan doğrulanmadı (ders kitabı / genel HCI bilgisi). Sunumda kullanmadan önce sayısal eşikleri resmi sayfadan kontrol et.
> Not: Arama araçları yalnızca özet (snippet) döndürdü; sayfaların tamamı tek tek açılıp okunmadı.

---

## 1. Temel HCI teorisi

### 1.1 Nielsen'in 10 kullanılabilirlik sezgiseli [K1]

| # | Sezgisel | SmartExpense'te somut kural |
|---|---|---|
| 1 | Sistem durumunun görünürlüğü | Fiş taranırken "Fiş okunuyor..." göstergesi; kayıttan sonra Snackbar "Harcama kaydedildi". |
| 2 | Sistem ile gerçek dünya uyumu | "Expense" yerine "Harcama"; teknik terim ("token", "parse error") kullanıcıya gösterilmez. |
| 3 | Kullanıcı kontrolü ve özgürlük | Her ekranda geri/iptal; silme sonrası "Geri al". |
| 4 | Tutarlılık ve standartlar | Tüm formlarda aynı buton yeri ve dili; Material 3 bileşenleri. |
| 5 | Hata önleme | Tutar alanına sayı klavyesi; tarih seçici; negatif/boş tutar engeli. |
| 6 | Tanıma > hatırlama | Kategoriler ikon + isimle listelenir. |
| 7 | Esneklik ve verimlilik | Yeni kullanıcı için FAB; deneyimli için "son kullanılan mağaza/kategori" önerisi. |
| 8 | Estetik ve minimalist tasarım | Ana ekranda yalnızca bu ayın toplamı + son harcamalar + 1 grafik. |
| 9 | Hataları tanıma/teşhis/kurtarma | "Fiş okunamadı. Daha aydınlık ortamda dene veya elle gir" + iki buton. |
| 10 | Yardım ve dokümantasyon | Kısa bağlamsal ipuçları (ilk taramada 1 satır). |

### 1.2 Shneiderman'ın 8 altın kuralı [K2][K3]
Kural adları kaynaklarda: tutarlılık, evrensel kullanılabilirlik, bilgilendirici geri bildirim, kapanış sağlayan diyaloglar, hata önleme, kolay geri alma, kontrol hissi, kısa süreli bellek yükünü azaltma.

| Kural | SmartExpense kuralı |
|---|---|
| Tutarlılık | Tutar her yerde aynı biçimde (₺1.234,50), sağa hizalı. |
| Evrensel kullanılabilirlik | Yeni + uzman kullanıcı, engelli kullanıcı, çoklu dil (bölüm 4). |
| Bilgilendirici geri bildirim | Her dokunuşa görsel yanıt (ripple), her işlemde sonuç mesajı. |
| Kapanış sağlayan diyalog | Fiş akışı: Çek -> Oku -> Düzelt -> Kaydet -> "Kaydedildi" onayı. |
| Hata önleme | Bölüm 1.1 madde 5. |
| Kolay geri alma | Silme/düzenlemede Snackbar "Geri al" (5 sn). |
| Kontrol hissi | AI önerisi otomatik uygulanmaz, kullanıcı onaylar. |
| Bellek yükünü azalt | Form tek ekranda, değerler ekranlar arası taşınır. |

### 1.3 Don Norman'ın tasarım ilkeleri [B]

| Kavram | Anlamı | Kural |
|---|---|---|
| Affordance | Nesnenin ne yapılabileceğini ima etmesi | Butonlar "basılabilir" görünür (dolgu/ripple). |
| Signifier | Eylemi gösteren ipucu | "Kamera" ikonu + "Fiş tara" etiketi; kaydırarak silme için ilk kullanımda ipucu. |
| Mapping | Kontrol ile sonuç ilişkisi | Grafikte dilim/çubuk rengi = liste satırı rengi. |
| Feedback | Eylemin sonucunu bildirme | Yükleme, başarı, hata durumları ayrı tasarlanır. |
| Constraints | Yanlış eylemi kısıtlama | Tarih seçici, sayı klavyesi, kategori listesi. |
| Conceptual model | Zihinsel model | "Fiş -> harcama -> kategori -> aylık özet" zinciri arayüzde de bu sırada. |
| Gulf of execution | "Ne yapacağımı bilmiyorum" | Ana eylem (harcama ekle) tek dokunuş uzaklıkta. |
| Gulf of evaluation | "Ne oldu anlamıyorum" | Kayıttan sonra toplamın güncellendiğini göster. |

### 1.4 Gestalt ilkeleri [B]
Yakınlık, benzerlik, kapalılık, süreklilik, şekil-zemin, ortak bölge.
**Kural:** Bir harcama satırındaki mağaza/tutar/tarih tek kartta gruplanır; gruplar arası boşluk grup içinden en az 2 kat büyük (içte 8dp, dışta 16-24dp).

---

## 2. Bilişsel / psikolojik yasalar (Laws of UX [K4], ek ayrıntılar [B])

| Yasa | Özet | SmartExpense kuralı |
|---|---|---|
| **Fitts** | Hedefe ulaşma süresi mesafe ve boyuta bağlı [K4] | Kaydet/Tara büyük (>=48dp) ve baş parmak bölgesinde. |
| **Hick** | Seçenek arttıkça karar süresi artar [K4] | Kategori seçiminde en sık 6-8 kategori önde, gerisi "Daha fazla". |
| **Miller** | Çalışma belleği ~7±2 [K4] (modern yorum: gruplama/chunking [B]) | Uzun listeler günlere/aylara göre gruplanır; ekranda 5-7 ana blok. |
| **Jakob** | Kullanıcı alışkanlığını başka uygulamalardan getirir [K4] | Standart Android: alt gezinme, geri oku, sağ-alt FAB. |
| **Tesler** | Karmaşıklık yok edilemez, taşınır [K4] | Fiş okuma karmaşıklığını AI'ya taşı, düzeltme adımını kullanıcıya bırak. |
| **Doherty eşiği** | Yanıt <400 ms ise akıcı hissedilir [K4] | Room işlemleri anlık; AI çağrısı için ilerleme + iskelet ekran. |
| **Serial position** [B] | İlk ve son öğe iyi hatırlanır | Alt gezinmede en önemli sekmeler ilk ve son konumda. |
| **Von Restorff** [B] | Farklı öğe akılda kalır | Tek vurgu rengi: yalnız FAB ve artış/azalış uyarısı. |
| **Peak-end** [B] | Deneyim zirve ve sonla hatırlanır | Fiş tarama sonu ve ay sonu özeti özenle tasarlanır. |

---

## 3. Mobil-özel tasarım

### 3.1 Dokunma hedefi boyutları

| Kaynak | Değer |
|---|---|
| Android / Material | En az **48x48dp**; ikon 24dp görünse de dolgu ile 48dp hedef [K5] |
| Apple HIG | **44x44pt** (28x28 alt sınır); kontroller arası boşluk da önemli [K6] |
| WCAG 2.2 SC 2.5.8 (AA) | **24x24 CSS px** veya yeterli boşluk (24px daire başka hedefe değmemeli) [K7] |
| WCAG 2.5.5 (AAA) | 44x44 px [K7] |

**Kural:** Tüm tıklanabilirler >=48dp, aralarında >=8dp. Compose'ta M3 bileşenleri bunu çoğunlukla otomatik sağlar `[B]`.

### 3.2 Baş parmak bölgesi ve tek elle kullanım [B]
Ekranın alt-orta kısmı rahat, üst köşeler zor erişilir. **Kural:** Tara/Ekle/Kaydet altta (FAB sağ-altta veya sabit alt buton); Sil ayrı ve geri alınabilir; üst çubukta ikincil eylemler.

### 3.3 Gezinme
- Alt gezinme çubuğu 2-5 hedef; 5'ten fazlaysa çekmece [K5, M3 tabanlı üçüncü taraf kaynak; resmi M3 sayfası okunmadı].
- **Kural:** 4 sekme: Ana sayfa, Harcamalar, Özet (grafik/karşılaştırma), Asistan. Ayarlar üst çubuktan. Etiketsiz ikon yok. FAB yalnız tek ana eylem.

### 3.4 Hareketler [B]
Gizli hareketler keşfedilmez. **Kural:** Her harekete görünür alternatif (satırda "..." menüsü) + ilk kullanımda tek seferlik ipucu.

### 3.5 Formlar ve girdi [B]
Tutar için `KeyboardType.Decimal`; akıllı varsayılan (tarih = bugün, kategori = AI önerisi); etiket her zaman görünür (placeholder etiket yerine geçmez); hata mesajı alanın altında; zorunlu alan yalnız tutar + tarih; `imeAction` ile İleri/Bitti.

### 3.6 Geri bildirim, boş durum, hata, onboarding, çevrimdışı [B]
- 1 sn üstü işlemde ilerleme/iskelet; AI çağrısında iptal.
- Boş durum: "Henüz harcama yok" + "İlk fişi tara" butonu.
- Onay penceresi yerine **Geri al** tercih edilir.
- Onboarding en fazla 3 ekran; kamera izni gerekçesi izinden önce anlatılır.
- Çevrimdışı: Room'da yerel kayıt; AI gerektiren işlemde "Bağlantı yok, elle girebilir veya sonra tarayabilirsin"; fiş kuyruğa alınır.

---

## 4. Erişilebilirlik

| Konu | Kural / eşik | Kaynak |
|---|---|---|
| Kontrast | Normal metin >=4.5:1; büyük metin ve UI bileşenleri >=3:1 (WCAG AA) | [B]; Material dark theme sayfası 4.5:1'i anar [K8] |
| Yalnız renge güvenme | Artış/azalış: renk + ok + metin ("↑ %12") | [B] |
| Yazı ölçekleme | Metin `sp`; sistem ölçeği %200'e kadar düzen bozulmaz (Apple de >=%200 öneriyor) | [K6] |
| TalkBack | İkon-butonlara `contentDescription`; süs öğeler `null`; grafiğe metin özeti | [B] |
| Hareket azaltma | Animasyonlar sistem ayarına saygılı; yanıp sönme yok | [B] |
| Renk körlüğü | Kırmızı/yeşil çiftine tek başına dayanma; renk + etiket | [B] |
| Dokunma hedefi | Bölüm 3.1 | [K5][K6][K7] |

---

## 5. Görsel tasarım

| Konu | Kural |
|---|---|
| Tipografi | M3 tip ölçeği (Display/Headline/Title/Body/Label); ekranda en fazla 3-4 boyut [B]. |
| 8dp grid | Boşluklar 4/8dp katları; kenar boşluğu 16dp [B]. |
| Hiyerarşi | En önemli bilgi (bu ay toplam) en büyük/kalın; ikincil bilgi soluk. |
| Renk rolleri | `MaterialTheme.colorScheme` rolleri (primary, surface, error...); renk koda gömülmez [B]. |
| Karanlık tema | Saf siyah yerine koyu gri yüzey (Material önerisi #121212); doygunluğu azaltılmış renkler; elevation açık tonla; yükseltilmiş yüzeyde de >=4.5:1 [K8] (kaynak M2; M3'te tonal surface kullanılır [B]). |
| Tutarlılık | Tek ikon seti, tek köşe yarıçapı, tutarlı buton hiyerarşisi. |
| Çoklu dil | Metinler `strings.xml`; sabit genişlik verme; tarih/para `Locale`'e göre [B]. |

---

## 6. Veri görselleştirme ve AI güveni

### 6.1 Küçük ekranda grafik [K9]
Masaüstü grafiği küçültme, mobil için yeniden tasarla; gerekirse farklı grafik türü; görsel sayısını azalt; tek yönde kaydır; hover/tooltip'e güvenme.
- Kategori dağılımı: yatay çubuk listesi; pasta yalnız az dilimde.
- Geçen aya karşılaştırma: kategori başına "Market ₺2.400 (↑ %18)" + küçük fark çubuğu; ok + renk + metin.
- Değerler doğrudan etiketli; dokununca ayrıntı (bottom sheet); TalkBack için metin özeti; çubuk grafikte eksen 0'dan [B].

### 6.2 AI güveni ve şeffaflığı
- **Google PAIR:** Güven kalibre edilmeli; güven düzeyinin gösterilip gösterilmemesi kararı güveni etkiler; yüksek riskte "ne"yi "neden" olmadan söyleme [K10].
- **Microsoft HAX (18 yönerge):** Başta sistemin ne yapabildiğini ve ne kadar iyi yaptığını söyle; hata olunca düzeltme/yönlendirme; zamanla öğrenme [K11].

**Kurallar:**
1. AI'nın okuduğu tutar/tarih/mağaza kaydetmeden önce gösterilir ve düzenlenebilir.
2. Düşük güvenli alan işaretlenir ("Emin değilim, kontrol et").
3. Kategori "Önerilen: Market" diye etiketli; tek dokunuşla değişir; düzeltme sonraki önerilerde kullanılır.
4. Doğal dil asistanı cevabın dayandığı harcamaları gösterir.
5. "Yanlış mı? Düzelt" bağlantısı; uyarı kısa ve rahatsız etmeyen.
6. Fiş verisinin buluta gittiği ilk kullanımda açıkça söylenir.

---

## 7. Kullanılabilirlik değerlendirme yöntemleri

| Yöntem | Ne | SmartExpense'te |
|---|---|---|
| Sezgisel değerlendirme | 3-5 kişi Nielsen sezgisellerine göre inceler [K1] | Sen + 2 arkadaş; sorun listesi + şiddet (0-4). |
| Bilişsel yürüyüş [B] | Her adımda "Doğru eylemi görür mü? Sonucu anlar mı?" | Görev: "Fişi tara ve kaydet". |
| Sesli düşünme [B] | Kullanıcı düşündüğünü söyler; ~5 kişi çoğu sorunu bulur | 5 kişi, 3 görev; gözlemci müdahale etmez. |
| SUS | 10 soru, 0-100; ortalama ~68, üst %10 için >=80 [K12] | Test sonunda uygula, hedef >=68. |
| A/B testi [B] | İki varyantı karşılaştır | Öğrenci projesinde küçük grupla buton yerleşimi. |
| Persona [B] | Kurgusal hedef kullanıcı | Öğrenci, çalışan, az teknik/yaşlı kullanıcı. |
| Görev analizi [B] | Hedefi adımlara böl | "Fişi kaydet" = aç -> tara -> kontrol -> kaydet; adım say. |

---

## SmartExpense için kontrol listesi

**Dokunma ve ergonomi**
1. [ ] Tüm tıklanabilirler >=48x48dp; komşu hedefler arası >=8dp.
2. [ ] Birincil eylemler (Tara, Ekle, Kaydet) alt yarıda / baş parmak bölgesinde.
3. [ ] Alt gezinme 3-5 sekme, her biri ikon + etiket.
4. [ ] FAB yalnız tek ana eylem için.
5. [ ] Yıkıcı eylem (Sil) birincil eylemden uzak ve geri alınabilir.
6. [ ] Her gizli hareketin görünür bir alternatifi var.

**Formlar**
7. [ ] Tutar sayısal klavye; tarih DatePicker; mağaza metin klavyesi.
8. [ ] Akıllı varsayılanlar: tarih bugün, kategori AI önerisi.
9. [ ] Etiketler daima görünür; hata mesajı alanın altında, anlaşılır.
10. [ ] Zorunlu alan minimum (tutar + tarih).

**Geri bildirim ve durumlar**
11. [ ] Uzun işlemlerde (AI okuma) ilerleme göstergesi ve iptal.
12. [ ] Yerel işlemler anlık (<400 ms hissi).
13. [ ] Kayıt/silme sonrası Snackbar; silmede "Geri al".
14. [ ] Boş durum ekranları yönlendirici.
15. [ ] Hata mesajı: ne oldu + ne yapabilirim (teknik terimsiz).
16. [ ] Çevrimdışı: kayıtlar yerelde; AI işlemi için açık mesaj.
17. [ ] Kamera izni gerekçesi izinden önce anlatılır.

**Erişilebilirlik**
18. [ ] Metin kontrastı >=4.5:1, ikon/UI >=3:1 (açık ve koyu temada ayrı kontrol).
19. [ ] Anlam asla yalnız renkle verilmez.
20. [ ] Yazılar `sp`; %200 yazı boyutunda düzen bozulmaz.
21. [ ] Her ikon/görsel için `contentDescription`; grafiklere metin özeti.
22. [ ] Animasyonlar sistem ayarına saygılı.
23. [ ] Renk körü dostu kategori paleti (renk + etiket).

**Görsel tasarım**
24. [ ] 8dp (4dp) grid; kenar boşluğu 16dp.
25. [ ] M3 tip ölçeği ve renk rolleri; renkler koda gömülmez.
26. [ ] Karanlık tema: #000 değil koyu gri yüzey, düşük doygunluklu vurgu.
27. [ ] Tek ikon seti, tek köşe yarıçapı, tutarlı buton hiyerarşisi.
28. [ ] Bu ayın toplamı en belirgin; tek vurgu rengi.
29. [ ] Tüm metinler `strings.xml`; para/tarih formatı Locale'e göre; uzun çeviriler taşmaz.

**Grafik ve karşılaştırma**
30. [ ] Kategori dağılımı mobilde yatay çubuk/liste; çok dilimli pasta yok.
31. [ ] Aylık karşılaştırma: kategori başına fark (tutar + yüzde + ok); tooltip'e bağımlılık yok.
32. [ ] Değerler doğrudan etiketli, çubuk eksen 0'dan.

**Yapay zekâ güveni**
33. [ ] AI sonucu kaydetmeden önce gösterilir, her alan düzenlenebilir.
34. [ ] Düşük güvenli alanlar işaretli.
35. [ ] Kategori önerisi "öneri" olarak etiketli; düzeltme hatırlanır.
36. [ ] Doğal dil cevabı dayandığı verileri gösterir; "Yanlış mı?" geri bildirimi var.
37. [ ] Fiş verisinin buluta gönderildiği açıkça belirtilir.

**Değerlendirme**
38. [ ] Her büyük ekran için Nielsen sezgiseliyle kendi kendine değerlendirme.
39. [ ] En az 5 kişiyle sesli düşünme testi; 3 temel görev.
40. [ ] Test sonunda SUS (hedef >=68).

---

## Kaynaklar

- [K1] NN/g, 10 Usability Heuristics: https://www.nngroup.com/articles/ten-usability-heuristics/
- [K2] Shneiderman, Eight Golden Rules (UMD): https://www.cs.umd.edu/~ben/goldenrules.html
- [K3] Ders notları: IIT Kharagpur https://cse.iitkgp.ac.in/~dsamanta/courses/archive/hci/LectureSlides/4B_UserInterfaceDesign.pdf ; LMU Munich https://www.medien.informatik.uni-muenchen.de/lehre/ss09/mmi1/20090528_BasicHCIPrinciples_2.pdf ; NPTEL https://arctest.dev.nptel.ac.in/content/storage2/courses/106103115/Handouts/M4L1.pdf
- [K4] Laws of UX https://lawsofux.com/ ; Aalto: https://csfoundations.cs.aalto.fi/en/courses/device-agnostic-design/part-8/3-user-experience-laws
- [K5] Android Accessibility, Touch target size: https://support.google.com/accessibility/android/answer/7101858 ; navigation bar (M3 tabanlı üçüncü taraf): https://www.sap.com/design-system/fiori-design-android/v25-8/components/m3-standard-components/navigation-bar/usage
- [K6] Apple HIG Accessibility: https://developer.apple.com/design/human-interface-guidelines/accessibility
- [K7] WCAG 2.2 SC 2.5.8: https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html
- [K8] Material (M2) Dark theme: https://m2.material.io/design/color/dark-theme
- [K9] Mobil veri görselleştirme: https://mt.inf.tu-dresden.de/cnt/uploads/Horak2021_MobileDataVisBook_Chap02_Responsive.pdf ; https://data.europa.eu/apps/data-visualisation-guide/choosing-charts-the-medium
- [K10] Google PAIR Explainability + Trust: https://pair.withgoogle.com/chapter/explainability-trust/
- [K11] Microsoft HAX: https://www.microsoft.com/en-us/haxtoolkit/ai-guidelines/ ; https://www.microsoft.com/en-us/research/publication/guidelines-for-human-ai-interaction/
- [K12] NN/g SUS: https://www.nngroup.com/articles/measuring-perceived-usability/ ; UW CSE340: https://courses.cs.washington.edu/courses/cse340/23sp/slides/wk10/sus-testing.html

**Kaynaksız ([B]) başlıca konular:** Norman kavramları, Gestalt, serial position / Von Restorff / peak-end, thumb zone, gesture, form pratikleri, WCAG kontrast eşikleri, TalkBack, renk körlüğü, M3 tip ölçeği/8dp grid, bilişsel yürüyüş / think-aloud / A/B / persona / görev analizi.
