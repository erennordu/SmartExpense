# SmartExpense için HCI Araştırması: Mobil Arayüz Tasarımı

> Bu belge, SmartExpense (Android, Jetpack Compose, Material 3) uygulamasının arayüzünü tasarlarken kullanılabilecek İnsan-Bilgisayar Etkileşimi (İBE / HCI) bilgilerini özetler.
>
> **Etiketleme kuralı:** Kaynağı aramada bulunan bilgiler "[Kaynak: URL]" ile işaretlenmiştir. Kaynağı bulunmayan, kendi bilgimden yazılmış bölümler **"(Kendi bilgim, kaynak yok)"** ile işaretlenmiştir. Bu tür bilgileri ders notu olarak kullanmadan önce ilgili kaynağa bakın.

---

## 1. Bir HCI dersinde genelde neler işlenir?

Türkiye'deki üniversitelerin İBE ders içeriklerini aradığımda ortak bir yapı gördüm. Ders genelde şu sırayı izler: temel kavramlar, kullanıcı merkezli tasarım süreci, ihtiyaç analizi, persona ve senaryo, prototipleme, değerlendirme. Mobil arayüz ve erişilebilirlik ise çoğu derste ayrı bir hafta ya da konu olarak yer alır.

| Konu | Ne öğretilir? | Kaynak |
|---|---|---|
| Giriş ve temel kavramlar | İBE tanımı, GUI, kullanılabilirlik, UX, etkileşim tasarımı süreci | [Kaynak: ects.gsu.edu.tr ders raporu](https://ects.gsu.edu.tr/tr/program/coursereport/17586), [Kaynak: Bandırma İBE dersi PDF](https://webyonetim.bandirma.edu.tr/Content/Web/Yuklemeler/DosyaYoneticisi/959/files/İnsan-Bilgisayar%20Etkileşimi.pdf) |
| Kullanıcı merkezli tasarım (UCD) | İhtiyaç belirleme, kullanıcı araştırması, persona, senaryo | [Kaynak: Marmara Üniversitesi CSE4085 silabüsü](https://cse-eng.marmara.edu.tr/dosya/eng/cse/documents/syllabus_tr/te/v0/CSE4085.pdf) |
| Prototipleme | Düşük ve yüksek doğruluklu prototip (lo-fi / hi-fi), wireframe, Figma ve Adobe XD gibi araçlar | [Kaynak: Bandırma İBE dersi PDF](https://webyonetim.bandirma.edu.tr/Content/Web/Yuklemeler/DosyaYoneticisi/959/files/2%20-%20İnsan%20Bilgisayar%20Etkileşimi.pdf) |
| Mobil ve web arayüz tasarımı | Mobil arayüz bileşenleri ve tasarım ilkeleri, ayrı bir hafta olarak | [Kaynak: Bandırma İBE dersi PDF](https://webyonetim.bandirma.edu.tr/Content/Web/Yuklemeler/DosyaYoneticisi/959/files/İnsan-Bilgisayar%20Etkileşimi.pdf) |
| Değerlendirme | Sezgisel değerlendirme (heuristic evaluation), kullanılabilirlik testi, SUS | [Kaynak: Anadolu Üniversitesi HCI ders içeriği](https://anadolu.edu.tr/akademik/meslek-yuksekokullari/ders/247836/human-computer-interaction/ders-icerik), [Kaynak: Anadolu Üniversitesi HCI ve Usability](https://anadolu.edu.tr/akademik/enstituler/ders/247815/human-computer-interaction-and-usability/ders-icerik) |
| Erişilebilirlik ve etik | Erişilebilirlik ve etik boyutların tasarım değerlendirmesinin parçası olması | [Kaynak: Ankara Üniversitesi BÖTE seçmeli ders PDF](https://acikders.ankara.edu.tr/pluginfile.php/197109/mod_resource/content/1/bote-lisans-secmeli.pdf) |

### 1.1 Değerlendirme yöntemleri

| Yöntem | Ne zaman? | Kısa açıklama |
|---|---|---|
| Sezgisel değerlendirme (heuristic evaluation) | Prototip hazır olduğunda, az kaynakla | 3–5 uzman, Nielsen ilkelerine göre arayüzü tek tek inceler. [Kaynak: Wikipedia, Heuristic evaluation](https://Www.Wikipedia.org/wiki/Heuristic_evaluation) |
| Kullanılabilirlik testi | Gerçek kullanıcılarla | 5 kişi genelde büyük sorunların çoğunu yakalar (Nielsen'in bilinen önerisi, kaynak aranmadı; kendi bilgim, kaynak yok). |
| SUS (System Usability Scale) | Test sonunda ölçüm | 10 maddelik anket. Ham puan 0–100 arası bir "yüzde" değildir; 2.5 ile çarpılarak hesaplanır. Ortalama 68 kabul edilir. [Kaynak: Cornell SUS formu](https://cfacaa.human.cornell.edu/dea.arl/linked%20docs/SUS%20form%20and%20scoring.pdf) |

**SUS yorumu:** Kaynaklar eşik değerlerinde anlaşmıyor. Usability.gov'a göre 68 üstü ortalama üstüdür; bazı çalışmalar 70 üstünü "iyi", 80 altını ciddi sorun işareti kabul eder. Hangi eşiği kullandığınızı rapora yazın. [Kaynak: arXiv, OVO Fintech SUS analizi](https://arxiv.org/pdf/2601.11600)

**Fintech örneği:** Bir fintech uygulamasında SUS uygulaması yapılan bir çalışma doğrudan SmartExpense için iyi bir referanstır. [Kaynak: arXiv 2601.11600](https://arxiv.org/pdf/2601.11600)

---

## 2. Temel ilkeler

### 2.1 Nielsen'in 10 sezgisel ilkesi

Arama sonuçlarında 10 ilkenin tam listesini doğrulayan bir kaynak bulamadım. Aşağıdaki liste kendi bilgimden yazılmıştır (Kendi bilgim, kaynak yok); NN/g sayfasından doğrulayın. Heuristic evaluation'ın varlığı ve Nielsen'in kullanılan bir çerçeve olduğu [Wikipedia](https://Www.Wikipedia.org/wiki/Heuristic_evaluation) kaynağıyla desteklenmiştir.

| # | İlke | SmartExpense için tek kural |
|---|---|---|
| 1 | Sistem durumunun görünürlüğü | Fiş taranırken "Okunuyor..." göstergesi, kaydedilince "Kaydedildi" mesajı olsun. |
| 2 | Sistem ile gerçek dünya arasında uyum | Kategori adları "Market", "Ulaşım", "Fatura" gibi günlük Türkçe kelimeler olsun, "Entity 3" gibi teknik isimler olmasın. |
| 3 | Kullanıcı kontrolü ve özgürlüğü | AI'nın okuduğu tutar yanlışsa kullanıcı kaydetmeden düzeltebilsin. |
| 4 | Tutarlılık ve standartlar | Aynı ikon aynı işi yapsın; "ekle" her yerde aynı ikonla gösterilsin. |
| 5 | Hata önleme | Tutar alanında sadece sayı klavyesi açılsın, negatif tutar girilmesin. |
| 6 | Hatırlamaktan çok tanıma | Son kullanılan kategoriler listede en üstte gösterilsin. |
| 7 | Esneklik ve kullanım verimliliği | Sık yapılan işlem (harcama ekleme) ana ekrandan 1 dokunuşla açılsın. |
| 8 | Estetik ve minimalist tasarım | Ana ekranda yalnızca bu ayın toplamı ve son harcamalar olsun, tüm grafikler ayrı ekranda. |
| 9 | Hatayı tanıma, teşhis ve düzeltme yardımı | "Hata oluştu" yerine "Fiş okunamadı, fotoğrafı daha yakından çekmeyi deneyin" yazılsın. |
| 10 | Yardım ve dokümantasyon | İlk kullanımda kısa bir ipucu turu ve "AI nasıl hesaplıyor?" bağlantısı olsun. |

**Erişim notu:** Yukarıdaki "hata" ve "trust" ilkeleri finans ve AI bölümünde (bölüm 5) genişletilmiştir.

### 2.2 Shneiderman'in altın kuralları

(Kendi bilgim, kaynak yok. Shneiderman'ın 8 kuralı genelde şöyle özetlenir: tutarlılık, kısayol, geri bildirim, kapanış (tamamlanmış diyalog), hata önleme ve geri alma, kullanıcı kontrolü, kısa bellek yükünü azaltma.)

| Kural | SmartExpense için tek kural |
|---|---|
| Tutarlılık | Tüm kayıt ekranları (manuel, fiş) aynı form düzenini kullansın. |
| Geri bildirim | Her kayıt ya da silme işleminden sonra kısa bir Snackbar ile "Geri al" seçeneği çıksın. |
| Kapanış | Ekleme tamamlanınca kullanıcıyı ana ekrana değil, eklenen harcamayı gösteren bir onay ekranına götürün. |
| Geri alma | Silme işlemi geri alınabilir olsun (Snackbar "Geri al"). |

### 2.3 Norman'ın ilkeleri

(Kendi bilgim, kaynak yok. Don Norman "The Design of Everyday Things" kitabında bu ilkeleri anlatır.)

| İlke | Açıklama | SmartExpense için kural |
|---|---|---|
| Affordance (olanak) | Bir öğenin nasıl kullanılacağını görünüşü söyler. | Dokunulabilir kartlar gölge ya da ripple efekti ile tıklanabilir görünsün. |
| Feedback (geri bildirim) | Yapılan eylemin sonucu hemen görülsün. | Kategori seçilince seçili çip renk ve ikon değiştirsin. |
| Mapping (eşleme) | Kontrol ile sonuç arasında mantıklı ilişki olsun. | Harcama tutarı arttıkça grafik çubuğu da artsın (yukarı = fazla, aşağı = az). |
| Constraints (kısıtlar) | Yanlış kullanımı engelleyen yapılar. | Tarih alanı gelecek bir tarih kabul etmesin. |
| Consistency (tutarlılık) | Aynı işlem her yerde aynı davransın. | Geri dönüş her ekranda sol üst ok ile olsun. |

### 2.4 Gestalt ilkeleri

(Kendi bilgim, kaynak yok.)

| İlke | Açıklama | SmartExpense için kural |
|---|---|---|
| Yakınlık | Yakın öğeler birlikte algılanır. | Bir harcamanın tutarı ve kategorisi aynı satırda yakın olsun. |
| Benzerlik | Benzer görünen öğeler aynı grup sanılır. | Gider ve gelir satırları farklı renk değil, farklı ikonla ayrılsın (renge tek başına güvenmeyin). |
| Kapalılık | Eksik çizgiler zihinde tamamlanır. | Kartların içini bölen çizgi yerine boşluk kullanın. |
| Ortak bölge | Aynı arka planlı öğeler gruplanır. | Bir ay özetinin kartı tek bir arka plan içinde olsun. |

---

## 3. Mobil kurallar

### 3.1 Dokunma hedefi (touch target)

| Platform | Minimum boyut | Kaynak |
|---|---|---|
| Android (Material) | 48 x 48 dp; görsel öğe küçük olsa bile dokunma alanı 48 dp olmalı | [Kaynak: Android erişilebilirlik sayfası](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility), [Kaynak: Google Erişilebilirlik, dokunma hedefi](https://support.google.com/accessibility/android/answer/7101858) |
| iOS (Apple) | 44 x 44 pt | [Kaynak: Apple HIG Erişilebilirlik](https://developer.apple.com/design/human-interface-guidelines/accessibility.md), [Kaynak: Apple Formatting Content](https://developer.apple.com/design/tips) |
| WCAG 2.2 (AA) | 24 x 24 CSS piksel (2.5.8) | Arama özetinde geçti; ayrıntılı doğrulama yapılmadı. Kendi bilgim, kaynak yok: Web içindir, Android için 48 dp hedefi esas alın. |

Nielsen Norman Group, dokunma hedefinin en az 1 cm x 1 cm olması gerektiğini ve dokunmanın fareden daha büyük hedef gerektirdiğini belirtir. [Kaynak: NN/g, Touch Target Size](https://www.nngroup.com/articles/touch-target-size/). Ayrıca [Smashing Magazine](https://www.smashingmagazine.com/2012/02/finger-friendly-design-ideal-mobile-touchscreen-target-sizes/) ve [Microsoft Research tek el çalışması](https://www.microsoft.com/en-us/research/?p=155150) bu konuda eski ama sık atıf yapılan çalışmalardır.

**Compose için not:** Material 3 bileşenleri genelde 48 dp'yi karşılar. Küçük bir ikon butonu yaparsanız `Modifier.minimumInteractiveComponentSize()` ile dokunma alanını büyütün (Kendi bilgim, kaynak yok; Compose API adı doğrulanmalı).

### 3.2 Başparmak bölgesi (thumb zone)

Arama sonuçlarında NN/g'nin başparmak bölgesi için ayrı bir makalesi bulunmadı. Aşağıdakiler ikincil kaynaklara dayanır: [Toptal, Mobile Usability](https://www.toptal.com/designers/ui/fundamental-guide-mobile-usability). Steven Hoober'ın ısı haritası (heat map) eleştirisi de bu kaynakta geçer. Kullanıcılar telefonu tek bir şekilde tutmaz; görev ve cihaza göre tutuş değiştirir. NN/g'nin 2023 Mobile UX incelemesi, alt sekme çubuğunun (tab bar) sıkışık hissettirdiğini belirtir. [Kaynak: NN/g Mobile UX](https://www.nngroup.com/articles/mobile-ux/)

**Pratik kural:** Sık kullanılan işlemleri (Ekle, Ana sayfa) ekranın alt yarısına koyun. Üst köşedeki öğeler için alternatif yol sunun.

### 3.3 Fitts ve Hick yasaları

(Kendi bilgim, kaynak yok.)

- **Fitts yasası:** Hedef büyük ve yakınsa dokunmak daha hızlıdır. SmartExpense'te "Ekle" butonu büyük ve alt merkezde olmalı.
- **Hick yasası:** Seçenek sayısı arttıkça karar süresi uzar. Alt menüde 3–5 öğe olmalı (Material 3 navigation bar için de önerilen aralık budur; kendi bilgim, doğrulanmalı).

### 3.4 Navigasyon kalıpları

| Kalıp | Ne zaman? | SmartExpense önerisi |
|---|---|---|
| Alt navigasyon çubuğu (bottom navigation) | 3–5 ana bölüm | Ana sayfa, Harcamalar, Özetler, AI Sor |
| Üst sekme (tab) | Aynı ekranda ilgili görünümler | Harcamalar ekranında "Bu ay / Geçen ay" |
| Çekmece (drawer) | Çok sayıda seyrek kullanılan bölüm | Ayarlar ve dil seçimi |

### 3.5 Mobil formlar ve giriş

(Kendi bilgim, kaynak yok.)

- Tutar için sayı klavyesi (Compose: `KeyboardOptions(keyboardType = KeyboardType.Decimal)`).
- Tarih için varsayılan olarak bugünü seçin; tarih seçici açın.
- Kategori için yazarken öneri (autocomplete) gösterin.
- Her alanın altında kısa bir ipucu veya hata metni olsun, ilk hatada tüm formu kırmızıya boyamayın.

### 3.6 Geri bildirim, yükleme, boş ve hata durumları

| Durum | Kötü örnek | İyi örnek (SmartExpense) |
|---|---|---|
| Yükleme | Boş ekran | İskelet (skeleton) kart ve "Fiş okunuyor" metni |
| Boş durum | "Veri yok" | "Bu ay henüz harcama yok. İlk harcamanızı ekleyin." + Ekle butonu |
| Hata | "Hata 500" | "Bağlantı kurulamadı. Harcama kaydedildi, internet gelince AI analizi yapılacak." |
| Başarı | Hiçbir şey | Kısa Snackbar, "Geri al" seçeneği ile |

Bu kurallar Shneiderman'ın geri bildirim ve Nielsen'in sistem durumu ilkeleriyle bağlantılıdır (Kendi bilgim, kaynak yok).

### 3.7 Jestler

(Kendi bilgim, kaynak yok.)

Kaydırarak silme (swipe to delete) hızlıdır ama görünmezdir. Her jestin yerine geçen bir düğme olmalıdır (ör. "Sil" ikonu). Uzun basma ile çoklu seçim gibi gizli jestler yalnızca kısayol olarak kullanılmalı, tek yol olmamalı.

---

## 4. Erişilebilirlik

### 4.1 Renk kontrastı

| Öğe | Minimum oran | Kaynak |
|---|---|---|
| Metin (normal) | 4.5 : 1 | [Kaynak: Android erişilebilirlik sayfası](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility) |
| Büyük metin ve simgeler | 3 : 1 | [Kaynak: Android erişilebilirlik sayfası](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility) |
| Arayüz öğeleri ve simgeler | 3 : 1 | [Kaynak: Android erişilebilirlik sayfası](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility) |

Material 3 renk sistemi kontrast için tasarlanmıştır. Renkleri Material Theme Builder ile kontrol edin. [Kaynak: Google Color Contrast Codelab](https://codelabs.developers.google.com/color-contrast-accessibility)

### 4.2 Renk körlüğü

(Kendi bilgim, kaynak yok.) Renk körü kullanıcılar yeşil ile kırmızıyı ayırt etmekte zorlanabilir. Grafikte gelir/gider için sadece renk kullanmayın; ikon, işaret (+/−) veya desen ekleyin. Kategoriler için en az iki ipucu kullanın (renk + ikon).

### 4.3 Metin ölçeklendirme

- Apple, kullanıcıların metni en az %200'e kadar büyütebilmesini önerir ve sistem yazı tipinin Dynamic Type'ı desteklediğini belirtir. [Kaynak: Apple HIG Erişilebilirlik](https://developer.apple.com/design/human-interface-guidelines/accessibility.md), [Kaynak: Apple Typography](https://developer.apple.com/design/human-interface-guidelines/foundations/typography)
- Android'de yazı boyutlarını **sp** birimiyle tanımlayın, **dp** ile değil (Kendi bilgim, kaynak yok).
- Büyük yazı açıkken kartların ve butonların kesilmediğini test edin.

### 4.4 Ekran okuyucu (TalkBack)

(Kendi bilgim, kaynak yok.) Her ikon ve grafik için `contentDescription` yazın. Dekoratif öğeler için `null` bırakın. Grafik için "Market: 1.250 TL, geçen aya göre %12 artış" gibi bir metin özeti verin.

### 4.5 Çoklu dil

Metinler `res/values/strings.xml` içinde tutulmalı (proje kuralı). Türkçe metinler İngilizceden genelde daha uzun olur; butonların ve kartların bu uzunluğa dayanabildiğini test edin (Kendi bilgim, kaynak yok).

---

## 5. Finans ve AI özellikleri için özel kurallar

### 5.1 Güven (trust)

- **Güven arayüzün kendisidir.** Bir tasarım blogu da bu fikri savunur: [Kaynak: UX Design, Trust isn't a feature](https://uxdesign.cc/trust-isnt-a-feature-it-s-the-interface-24fff9b2c2e6)
- Akademik çalışmalar, güvenin ilk bir doğru sonuçla arttığını, tek bir görünür hatada hızla düştüğünü ve hatanın açıklanmasıyla kısmen geri geldiğini gösteriyor. [Kaynak: PMC12561693](https://pmc.ncbi.nlm.nih.gov/articles/PMC12561693)
- Açıklama ve güven üzerine bir arXiv çalışması, sadece teknik şeffaflığın yetmediğini, açıklamaların gerçek karar bağlamına bağlanması gerektiğini söylüyor. [Kaynak: arXiv 2510.04968](https://arxiv.org/html/2510.04968v1)
- Finans bağlamında güven, hesap verebilirlik ve aşırı güvenme (overreliance) sorunlarıyla ilişkilidir. [Kaynak: arXiv 2510.04968](https://arxiv.org/html/2510.04968v1), [Kaynak: MDPI Applied Sciences](https://www.mdpi.com/2076-328X/15/10/1370)

### 5.2 Şeffaflık ve AI'ın yanlışlarını düzeltme

- AI tarafından okunan her alanın yanında "AI tahmini" etiketi ve güven ipucu olsun. Kendi bilgim, kaynak yok: "%70 emin" gibi sayısal güvenler kullanıcıyı yanıltabilir; "Emin değil, kontrol edin" gibi basit bir uyarı daha iyi olabilir.
- Kullanıcı kaydetmeden önce her alanı düzenleyebilmeli.
- AI bir kategori önerip yanlış çıkarsa, kullanıcının bir dokunuşla düzeltebilmesi ve düzeltmenin öğrenmeye yansıması (ya da en azından bir kez hatırlanması) önerilir (Kendi bilgim, kaynak yok).
- AI bir cevap verdiğinde hangi harcamalara dayandığını göstersin (ör. "Bu cevap 12 harcamaya dayanıyor" + liste). [Kaynak: arXiv 2510.04968](https://arxiv.org/html/2510.04968v1) bu yönde bir gereksinim olduğunu destekliyor.

### 5.3 Grafikler

(Kendi bilgim, kaynak yok, ayrıca Dataviz ilkelerinden derlenmiştir.)

- Aylık karşılaştırma için çubuk grafik (bar chart) en okunaklı seçenektir. Pasta grafik yalnızca 3–4 dilim için kullanılmalı.
- Her grafiğin altında sayısal bir özet olsun. Grafik tek başına bilgi taşımasın.
- Eksen 0'dan başlasın; aksi halde küçük farklar abartılır.
- Geçen aya göre artış/azalış için yüzde ve işaret (▲ +12%, ▼ −5%) kullanın; sadece renk değil.

### 5.4 Yapay zekâ sorusu (doğal dilde soru)

- Kullanıcı soru yazarken örnek sorular (chip) gösterin: "Bu ay markete ne kadar harcadım?".
- Cevap belirsizse "Bu soruyu tam anlayamadım, şöyle mi demek istediniz?" gibi netleştirme sorusu sorun.
- Ağ yoksa veya API hata verirse açık bir mesaj ve yerel bir alternatif (ör. filtre ile özet) sunun.

### 5.5 Gizlilik ve hassas veri

Kullanıcı fiş fotoğrafının bulut yapay zekâsına gönderildiğini bilmelidir. Kendi bilgim, kaynak yok: İlk kullanımda kısa bir açıklama ve isteğe bağlı kapatma seçeneği güveni artırır. Ayrıca Claude API anahtarı uygulamada açık tutulmamalı (proje kuralı; backend önerilir).

---

## 6. SmartExpense için kontrol listesi

Her madde Nielsen, Material, Apple, WCAG veya kendi bilgime dayanır. Madde sonundaki etiket kaynağını gösterir: [N] Nielsen, [M] Material, [A] Apple, [W] WCAG/erişilebilirlik, [T] güven/finans, [K] kendi bilgim.

**Mobil dokunma ve yerleşim**

1. [M] Tüm dokunulabilir öğelerin dokunma alanı en az 48 x 48 dp olsun.
2. [A] iOS'a ileride açılırsa minimum 44 x 44 pt hedefi koruyun.
3. [N] Sık kullanılan "Ekle" butonu ekranın alt yarısında ve büyük olsun.
4. [M] Alt navigasyon çubuğunda 3–5 öğe olsun.
5. [K] Bir ekranda tek bir birincil eylem olsun.

**Geri bildirim ve durumlar**

6. [N] Her kayıt/silme sonrası Snackbar ile onay ve "Geri al" olsun.
7. [K] Fiş okunurken iskelet kart ya da "Okunuyor" göstergesi gösterilsin.
8. [N] Boş ekranda ne yapılacağını söyleyen bir metin ve düğme olsun.
9. [N] Hata mesajı sebebi ve çözümü söylesin ("Fiş okunamadı, fotoğrafı yakından çekin").
10. [K] Kaydırarak silme yerine görünür bir "Sil" düğmesi de olsun.

**Form ve veri girişi**

11. [K] Tutar alanı sayı klavyesi açsın ve negatif değeri kabul etmesin.
12. [K] Tarih varsayılanı bugün olsun ve gelecek tarih engellensin.
13. [N] Son kullanılan kategoriler listede en üstte olsun.

**Renk, metin ve erişilebilirlik**

14. [W] Normal metin kontrastı en az 4.5:1, büyük metin ve simgeler en az 3:1 olsun.
15. [W] Gelir/gider ve artış/azalış bilgisi sadece renkle değil, ikon veya +/− işaretiyle de verilsin.
16. [A] Yazı boyutları sp ile tanımlansın; %200 büyütmede ekran bozulmasın.
17. [K] Tüm ikonlarda TalkBack için `contentDescription` olsun.
18. [K] Grafikler için metin özeti (ör. "Market %12 arttı") sunulsun.

**Finans ve AI güveni**

19. [T] Her AI tahmini "AI tahmini" etiketiyle gösterilsin.
20. [T] Kullanıcı kaydetmeden önce tüm AI alanlarını düzenleyebilsin.
21. [T] AI bir cevabın hangi harcamalara dayandığını gösterebilsin.
22. [T] Yanlış AI önerisi bir dokunuşla düzeltilebilsin.
23. [T] Güven açıklaması teknik kod değil, günlük dille yazılsın (ör. "Bu tutarı fişin üst kısmından okudum").
24. [K] Aylık karşılaştırmada çubuk grafik ve sayısal özet birlikte kullanılsın; pasta grafik en fazla 4 dilim olsun.
25. [T] Fiş fotoğrafının AI servisine gönderildiği ilk kullanımda açıklansın.

**Test ve süreç**

26. [N] Prototip aşamasında en az 5 kullanıcıyla kullanılabilirlik testi yapılsın.
27. [N] Test sonunda SUS ölçülsün ve eşik değeri raporda belirtilsin.
28. [N] Sezgisel değerlendirme (heuristic evaluation) ile Nielsen ilkeleri gözden geçirilsin.
29. [K] Metinler strings.xml'de tutulsun; Türkçe metinler uzunluk açısından test edilsin.

---

## 7. Kaynaklar

**Arama ile doğrulanan kaynaklar (URL'ler arama sonuçlarından alınmıştır):**

- Türkiye İBE ders içerikleri:
  - https://ects.gsu.edu.tr/tr/program/coursereport/17586
  - https://webyonetim.bandirma.edu.tr/Content/Web/Yuklemeler/DosyaYoneticisi/959/files/İnsan-Bilgisayar%20Etkileşimi.pdf
  - https://webyonetim.bandirma.edu.tr/Content/Web/Yuklemeler/DosyaYoneticisi/959/files/2%20-%20İnsan%20Bilgisayar%20Etkileşimi.pdf
  - https://cse-eng.marmara.edu.tr/dosya/eng/cse/documents/syllabus_tr/te/v0/CSE4085.pdf
  - https://acikders.ankara.edu.tr/pluginfile.php/197109/mod_resource/content/1/bote-lisans-secmeli.pdf
  - https://anadolu.edu.tr/akademik/meslek-yuksekokullari/ders/247836/human-computer-interaction/ders-icerik
  - https://anadolu.edu.tr/akademik/enstituler/ders/247815/human-computer-interaction-and-usability/ders-icerik
- Mobil kullanılabilirlik ve dokunma hedefi:
  - https://www.nngroup.com/articles/touch-target-size/
  - https://www.nngroup.com/articles/mobile-ux/
  - https://www.toptal.com/designers/ui/fundamental-guide-mobile-usability
  - https://www.smashingmagazine.com/2012/02/finger-friendly-design-ideal-mobile-touchscreen-target-sizes/
  - https://www.microsoft.com/en-us/research/?p=155150
- Platform erişilebilirlik:
  - https://developer.android.com/design/ui/mobile/guides/foundations/accessibility
  - https://support.google.com/accessibility/android/answer/7101858
  - https://codelabs.developers.google.com/color-contrast-accessibility
  - https://developer.apple.com/design/human-interface-guidelines/accessibility.md
  - https://developer.apple.com/design/tips
  - https://developer.apple.com/design/human-interface-guidelines/foundations/typography
- Güven, AI ve finans:
  - https://uxdesign.cc/trust-isnt-a-feature-it-s-the-interface-24fff9b2c2e6
  - https://pmc.ncbi.nlm.nih.gov/articles/PMC12561693 (arama özetinde geçen çalışma; sayfa içeriği ayrıca açılıp doğrulanmadı)
  - https://arxiv.org/html/2510.04968v1
  - https://www.mdpi.com/2076-328X/15/10/1370
- Değerlendirme:
  - https://Www.Wikipedia.org/wiki/Heuristic_evaluation
  - https://cfacaa.human.cornell.edu/dea.arl/linked%20docs/SUS%20form%20and%20scoring.pdf
  - https://arxiv.org/pdf/2601.11600

**Doğrulanması gereken noktalar:**

- Nielsen'in 10 ilkesinin tam metni NN/g'de ayrıca kontrol edilmeli (arama bu metni döndürmedi).
- Başparmak bölgesi için NN/g'nin ayrı makalesi aranmalı; buradaki bilgi ikincil kaynaktandır.
- Apple HIG'den "28 x 28 pt minimum" bilgisi üçüncü taraf bir ayna sitesinden geldi; resmi HIG'de doğrulanmadı, bu yüzden kullanılmadı.
- SUS eşik değerleri kaynaklar arasında farklı; rapora hangi eşiği kullandığınızı yazın.
- Shneiderman, Norman ve Gestalt bölümleri kendi bilgime dayanır; ders notu olarak kullanmadan önce kitap veya ders notundan teyit edin.
