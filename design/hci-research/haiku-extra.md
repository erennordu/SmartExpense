# SmartExpense için Ek Araştırma: HCI Dışı Konular

> Bu belge, `haiku.md` dosyasındaki HCI araştırmasının devamıdır. Dört konu ele alınmıştır: Material 3 / Compose uygulaması, hareket ve algılanan performans, gizlilik ve güvenlik UX'i, onboarding ve bildirimler.
>
> **Etiketleme kuralı:** Arama sonucuna dayanan bilgiler "[Kaynak: URL]" ile işaretlenmiştir. Kaynağı bulunmayan bölümler **"(Kendi bilgim, kaynak yok)"** ile belirtilmiştir.

## Phase 1: Konu listesi

1. Material 3 ve Jetpack Compose uygulaması (tema, renk rolleri, dinamik renk, tipografi, uyarlanabilir düzen)
2. Hareket (motion) ve algılanan performans (iskelet yükleyici, yükleme göstergesi, iyimser arayüz)
3. Gizlilik ve güvenlik UX'i (biyometrik kilit, tutarları gizleme, kamera izni)
4. Onboarding, boş durumlar, bildirimler ve bağlılık (retention) ile oyunlaştırma

---

## 1. Material 3 ve Jetpack Compose uygulaması

### Bulgular

- Compose'da Material 3 teması `MaterialTheme` bileşeniyle kurulur; renk şeması, tipografi ve şekil parametreleri bu bileşene verilir. [Kaynak: Android Developers, Theming in Compose with Material 3](https://developer.android.com/codelabs/jetpack-compose-theming?hl=en)
- Renk rolleri (primary, secondary, surface, error vb.) açık ve koyu tema için tanımlanır. Bileşenler bunları `MaterialTheme.colorScheme` üzerinden okur. Material Theme Builder bir kaynak renkten bu şemayı üretip Compose kodunu (Color.kt) dışa aktarabilir. [Kaynak: Android Developers, Material Design 3 in Compose](https://developer.android.com/jetpack/compose/themes/material3)
- Dinamik renk, kullanıcının duvar kağıdından renk alır ve Android 12 ve üstünde çalışır. Desteklenmeyen cihazlarda uygulamanın kendi açık/koyu şemasına dönmesi gerekir. [Kaynak: Android Developers, Material Design 3 in Compose](https://developer.android.com/jetpack/compose/themes/material3)
- Tipografi ölçeği display, headline, title, body ve label gruplarından oluşur; her grupta large, medium ve small boyutları vardır. Uygulamalar genelde 15 stilin bir alt kümesini kullanır. [Kaynak: Android Developers, Material Design 3 in Compose](https://developer.android.com/jetpack/compose/themes/material3)
- Şekil (shape) ölçeği köşe yuvarlaklığını kontrol eder. [Kaynak: Android Developers, Theming in Compose with Material 3](https://developer.android.com/codelabs/jetpack-compose-theming?hl=en)
- Uyarlanabilir düzen için Android'in pencere boyutu sınıfları (window size class) kullanılır. Genişlik sınırları: compact < 600 dp, medium 600–840 dp, expanded 840–1200 dp. Google, önce compact düzeni yapıp sonra expanded için genişletmeyi önerir. Cihaz türüne (isTablet) göre değil, pencerenin gerçek boyutuna göre karar verin. [Kaynak: Android Developers, Use window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/window-size-classes)

### SmartExpense için kurallar

1. Tüm renk, yazı ve şekiller `Theme.kt` içindeki `MaterialTheme` üzerinden okunsun; ekranlarda sabit `Color(0xFF...)` yazılmasın.
2. Renkler Material Theme Builder ile üretilsin; açık ve koyu tema için ayrı şema tanımlansın (proje "karanlık tema" istiyor).
3. Dinamik renk Android 12+ için açılabilir, ama kategori renkleri (grafiklerde kullanılan) sabit tutulsun; böylece grafik her cihazda aynı anlamı taşır.
4. Yazı boyutları `MaterialTheme.typography` üzerinden kullanılsın. Ekranda rastgele `fontSize = 14.sp` yazılmasın.
5. Ana ekran telefon genişliğinde (compact) tek sütun olsun. Tablet ya da katlanabilir cihazda (expanded) harcama listesi ile detay yan yana açılabilir (`ListDetailPaneScaffold` gibi bir yapı; Kendi bilgim, API adı doğrulanmalı).
6. Her ekran üç genişlikte de (compact, medium, expanded) Compose önizlemesiyle kontrol edilsin.

**Not:** Dinamik renk ve kategori renkleri konusunda "sabit kategori rengi" önerisi kendi tasarım yorumumdur (Kendi bilgim, kaynak yok).

---

## 2. Hareket (motion) ve algılanan performans

### Bulgular

- Yükleme göstergesi için iki tür vardır: belirsiz (indeterminate), süre bilinmediğinde; belirli (determinate), ilerleme ölçülebildiğinde. Aynı uygulamada her eylem türü için tek bir gösterge türü kullanılmalıdır. [Kaynak: Material Design (m2), Progress indicators](https://m2.material.io/go/design-progress-indicators)
- İskelet yükleyici (skeleton), içeriğin yerini ayırarak sayfanın yüklendiğini gösterir; sayfanın takıldığı hissini azaltır. [Kaynak: eBay Playbook, Skeleton loader](https://playbook.ebay.com/design-system/components/loading-skeleton/?tab=motion)
- Çok kısa yüklemelerde iskelet sadece bir an yanıp sönerek dikkat dağıtır. Hata ya da boş durumu gizlemek için de kullanılmamalıdır. [Kaynak: Toyota Connected Design System, Skeleton pages](https://dx-playbook-prev.toyota-europe.com/cds/components/skeleton-pages/design/)
- Tahmin edilebilir içerik için iskelet, ilerlemesi ölçülebilen işlemler için ilerleme çubuğu önerilir. [Kaynak: Workday Canvas, Loading patterns](https://canvas.workday.com/v9/patterns/loading)
- Yükleme göstergesi için yaklaşık 500 ms – 1 sn gecikme önerilir; kısa işlemlerde gösterge hiç görünmeyebilir. [Kaynak: Dynatrace Design, Loading and saving](https://developer.dynatrace.com/design/loading-saving)
- Hareket, kullanıcının kapatabileceği bir tercih olmalıdır; gereksiz hareket beş saniyeden sonra durmalıdır (WCAG beklentisi). [Kaynak: Workday Canvas, Loading patterns](https://canvas.workday.com/v9/patterns/loading)
- İyimser arayüz (optimistic UI) konusunda arama sonucu bulunamadı. Aşağıdaki kural kendi bilgimdir.

### SmartExpense için kurallar

1. Fiş taranırken kısa bir iskelet kart ve "Fiş okunuyor" metni gösterilsin; işlem 500 ms'den kısa sürerse gösterge hiç çıkmasın.
2. Fiş analizi gibi süresi belirli olmayan işlemler belirsiz gösterge, dosya yükleme gibi ölçülebilen işlemler belirli (yüzde) gösterge kullansın.
3. Harcama kaydetme iyimser yapılsın: kullanıcı kaydet'e basınca liste hemen güncellensin, arka planda kayıt tamamlansın; hata olursa geri alınıp açıklayıcı mesaj gösterilsin (Kendi bilgim, kaynak yok).
4. Boş ve hata durumu iskelet ile gizlenmesin; açık metin gösterilsin.
5. Hareket süreleri kısa tutulsun (ör. 200–300 ms) ve sistemin "hareketi azalt" ayarına saygı gösterilsin (Kendi bilgim, kaynak yok; Android'de animasyon ölçeği ayarı kontrol edilmeli).

---

## 3. Gizlilik ve güvenlik UX'i

### Bulgular

- Finans uygulamalarında biyometrik doğrulama için Android'in sistem diyaloğu kullanılmalıdır; özel bir diyalog güveni azaltır. [Kaynak: Android Developers, Show a biometric authentication dialog](https://developer.android.com/identity/sign-in/biometric-auth?hl=en)
- Hassas uygulamalarda biyometrik denemeler bitince PIN'e geri dönülmemesi önerilir; bekleme, şifreyle yeniden giriş ya da hesap sıfırlama seçenekleri sunulur. [Kaynak: Android Developers, Secure user authentication](https://developer.android.com/security/fraud-prevention/authentication)
- Bankacılık ve finans işlemleri için Class 3 biyometri ve CryptoObject önerilir. [Kaynak: Android Developers, Secure user authentication](https://developer.android.com/security/fraud-prevention/authentication)
- Hassas işlemlerden önce bir zaman aşımı (timeout) ile yeniden doğrulama önerilir. Google bu sürenin yaklaşık 15 dakika olabileceğini not eder. [Kaynak: Android Developers, Secure user authentication](https://developer.android.com/security/fraud-prevention/authentication)
- Google, bu ekstra adımın sürtünme yarattığını kabul eder; ama finansal veri nedeniyle bunun haklı olduğunu söyler. [Kaynak: Android Developers, Secure user authentication](https://developer.android.com/security/fraud-prevention/authentication)
- İzin istemek için en iyi zaman, kullanıcı izni gerektiren özelliği kendisi başlattığı andır. Kamera örneğinde de kullanıcı kamerayı açmak istediğinde izin istenir. [Kaynak: Android Developers, Best practices for permissions](https://developer.android.com/training/permissions/best-practices), [Kaynak: Material Design (m1), Permissions patterns](https://m1.material.io/patterns/permissions.html)
- İzin isteğinden önce neden gerektiğini açıklayan bir ekran gösterilmeli; reddedilirse bir kez daha açıklama yapılabilir. Açıklama ekranında her zaman "vazgeç" seçeneği bulunmalı. [Kaynak: Android Developers, Request runtime permissions](https://developer.android.com/training/permissions/requesting)
- Nielsen Norman Group'a göre izin isteğinin nedeni açıklandığında kullanıcılar izin verme olasılığı yaklaşık %12 daha yüksek çıkmıştır. Açıklama, özelliğin adı yerine kullanıcıya sağladığı fayda üzerinden yazılmalıdır. [Kaynak: NN/g, What Are Permission Requests and Why Have Them?](https://www.nngroup.com/articles/permission-requests/)
- Kamera ya da mikrofon arka planda kullanılıyorsa bildirim alanında görünür bir gösterge olmalıdır. [Kaynak: Android Developers, Request runtime permissions](https://developer.android.com/training/permissions/requesting)
- Tutarları gizleme (balance hiding) için arama sonucu bulunamadı. Aşağıdaki kurallar kendi bilgimdir.

### SmartExpense için kurallar

1. Uygulama açılışında isteğe bağlı bir biyometrik kilit sunulsun; varsayılan kapalı olsun, Ayarlar'dan açılsın.
2. Biyometrik kilit için sistem diyaloğu kullanılsın; PIN'e düşüş yerine "Tekrar dene" ve "Şifre ile giriş" seçenekleri olsun.
3. Tutarları gizleme özelliği (ör. "****" göstermek) ana ekranda tek dokunuşla açılıp kapanabilsin; bu tercih ekran kapatıldığında da hatırlansın.
4. Kamera izni ilk açılışta istenmesin; kullanıcı "Fiş tara" düğmesine bastığında istensin.
5. İzin açıklaması şöyle olsun: "Fişi okuyabilmemiz için kameraya erişmemiz gerekiyor. Fotoğraf yalnızca fişi okumak için kullanılır." ve "Şimdi değil" seçeneği olsun.
6. İzin reddedilirse fiş tarama yerine galeriden fotoğraf seçme yolu açık kalsın (manuel giriş de her zaman mümkün olsun).
7. Fiş fotoğrafının yapay zekâ servisine gönderildiği ilk kullanımda bir açıklama ve onay ekranı gösterilsin (Kendi bilgim, kaynak yok; yasal gereklilikler ayrıca kontrol edilmeli).

---

## 4. Onboarding, boş durumlar, bildirimler ve bağlılık

### Bulgular

- Boş durum (empty state), yeni kullanıcının ilk oturumunda gördüğü ekrandır ve kullanıcıyı ilk eyleme yönlendirmelidir. Bu ekranlar kullanıcıyı uygulamaya bağlamada en etkili olanlardır. [Kaynak: Smashing Magazine, The Role Of Empty States In User Onboarding](https://smashingmagazine.com/2017/02/user-onboarding-empty-states-mobile-apps)
- NN/g, boş durumda yanlış sistem durumu mesajlarının özellikle zararlı olduğunu belirtir; kullanıcı uygulamaya güvenini kaybedebilir. [Kaynak: NN/g, Empty State Interface Design](https://nngroup.com/articles/empty-state-interface-design)
- Boş durumda görsel sade tutulmalı ve her çağrı (CTA) net bir sonraki adıma bağlanmalıdır. [Kaynak: UXPin, Designing the Overlooked Empty States](https://www.uxpin.com/studio/blog/ux-best-practices-designing-the-overlooked-empty-states/)
- Streak (art arda gün) mekaniği kayıp korkusunu (loss aversion) kullanır; seri bozulunca kullanıcının uygulamayı tamamen bırakma olasılığı artabilir. Mekanik kullanıcı hedefiyle uyumluysa motive edici, sadece metrik için kullanılıyorsa manipülatif olur. [Kaynak: The Decision Lab, Streak Creep](https://thedecisionlab.com/insights/consumer-insights/streak-creep-the-perils-of-too-much-gamification)
- Apple'ın halkalarında (Activity rings) kullanıcı bir günü duraklatabilir veya günlere farklı hedef verebilir; bu, seriyi bozmadan esneklik sağlar. [Kaynak: UX Design, Beyond streaks and nudges: ethical gamification](https://uxdesign.cc/beyond-streaks-and-nudges-ethical-gamification-ai-design-1c4f6e8ef2cc)
- Bildirim yorgunluğu ve düzenleme (regülasyon) konusunda güvenilir bir kaynak bulunamadı. Aşağıdaki sıklık kuralları kendi bilgimdir.

### SmartExpense için kurallar

1. İlk açılışta kısa bir tanıtım (en fazla 3 ekran) gösterilsin ve atlanabilsin. Kayıt zorunlu olmasın.
2. Harcama olmayan ana ekran "İlk harcamanızı ekleyin" metni ve Ekle düğmesi ile açılsın; boş ekran sessiz kalmasın.
3. Streak yerine "Bu ay X harcama kaydettiniz" gibi nötr bir özet kullanılsın; seri bozulduğunda suçlayıcı dil kullanılmasın (Kendi bilgim, kaynak yok).
4. Gamification sadece kullanıcının kendi hedefleri için olsun (ör. "Bu ay market bütçesi %80'de"); "Kaç gündür girmiyorsunuz" tarzı mesajlar olmasın.
5. Bildirimler ayarlardan tamamen kapatılabilsin; varsayılan olarak yalnızca haftalık özet açık olsun (Kendi bilgim, kaynak yok).
6. Bildirim sıklığı haftada birkaç kezi geçmesin; günlük hatırlatma istenirse kullanıcı açıkça seçsin (Kendi bilgim, kaynak yok).
7. Bildirim metinleri harcama tutarını kilit ekranında göstermesin; hassas bilgi için bildirimde "Yeni harcama eklendi" gibi genel bir metin kullanılsın (gizlilik ile bağlantılı, Kendi bilgim, kaynak yok).

---

## Açık noktalar

- İyimser arayüz (optimistic UI) ve tutar gizleme için bu aramada güvenilir kaynak bulunamadı. İlgili kurallar kendi bilgimdir.
- Bildirim yorgunluğu ve gamification düzenlemeleri (ör. AB Dijital Hizmetler Yasası'nın karanlık desen kuralları) için ayrı bir arama gerekir.
- NN/g'nin "%12 daha yüksek" bulgusu arama özetinden alınmıştır; orijinal makale açılıp doğrulanmadı.
- Apple'ın halka örneği ikincil bir blogdan alınmıştır.

---

## Kaynaklar

**Material 3 / Compose**
- https://developer.android.com/codelabs/jetpack-compose-theming?hl=en
- https://developer.android.com/jetpack/compose/themes/material3
- https://developer.android.com/develop/ui/compose/layouts/adaptive/window-size-classes

**Hareket ve algılanan performans**
- https://m2.material.io/go/design-progress-indicators
- https://playbook.ebay.com/design-system/components/loading-skeleton/?tab=motion
- https://dx-playbook-prev.toyota-europe.com/cds/components/skeleton-pages/design/
- https://canvas.workday.com/v9/patterns/loading
- https://developer.dynatrace.com/design/loading-saving

**Gizlilik ve güvenlik**
- https://developer.android.com/identity/sign-in/biometric-auth?hl=en
- https://developer.android.com/security/fraud-prevention/authentication
- https://developer.android.com/training/permissions/best-practices
- https://developer.android.com/training/permissions/requesting
- https://m1.material.io/patterns/permissions.html
- https://www.nngroup.com/articles/permission-requests/

**Onboarding, boş durum, bağlılık**
- https://smashingmagazine.com/2017/02/user-onboarding-empty-states-mobile-apps
- https://nngroup.com/articles/empty-state-interface-design
- https://www.uxpin.com/studio/blog/ux-best-practices-designing-the-overlooked-empty-states/
- https://thedecisionlab.com/insights/consumer-insights/streak-creep-the-perils-of-too-much-gamification
- https://uxdesign.cc/beyond-streaks-and-nudges-ethical-gamification-ai-design-1c4f6e8ef2cc
