# Menü, Ayarlar, Bildirim ayarları, Hakkında ve ilk açılış tanıtımı: tasarım

## Neden
Patron uygulamayı **Play Store'da yayınlayacak**. Yayın için uygulamanın "tam" görünmesi gerekiyor:
- düzenli bir menü,
- başlıklara ayrılmış ayarlar,
- sürüm ve geliştirici bilgisi,
- internette duran gerçek bir gizlilik politikası ve kullanım koşulları,
- yeni kullanıcıya uygulamayı kısa ve görsel anlatan bir tanıtım.

Ayrıca kullanıcı bildirimlerin ne zaman geleceğini kendisi seçebilmeli.

## Hedefler

### 1. Sağdan açılan menü
- Ana sayfanın sağ üstündeki ⚙️ simgesinin yerine ☰ simgesi gelir. Göz (tutarları gizle) simgesi yerinde kalır.
- ☰'ye dokununca menü **sağdan kayarak** açılır, arkadaki sayfa kararır. Kararan yere dokunmak, sağa kaydırmak ya da geri tuşu menüyü kapatır.
- **Menünün içeriği:**
  - Üstte logo, "SmartExpense" yazısı ve sürüm.
  - Altında sırayla: ⚙️ Ayarlar · 🔔 Bildirimler · ℹ️ Hakkında · 📖 Tanıtımı tekrar göster.
- Bir satıra dokununca menü kapanır ve o sayfa sağdan kayarak açılır. Geri tuşu sayfayı kapatır.

### 2. Ayarlar sayfası (başlıklara ayrılmış)
- **Görünüm**
  - Tema: Telefonun ayarı, Açık ya da Koyu. Bugünkü `ThemeDialog` kullanılır.
  - Vurgu rengi: 5 yuvarlak seçenek (mor, mavi, yeşil, turuncu, pembe). Varsayılan mavi, yani bugünkü renk (#2457D6).
  - Seçilen renk düğmeleri, seçili sekmeyi, "Fiş tara" düğmesini ve ilerleme çubuklarını değiştirir.
  - Kategori renkleri (`CategoryVisuals`) **değişmez**.
- **Dil**
  - Uygulama dili: Türkçe ya da English. Bugünkü `LanguageDialog` kullanılır.
- **Para**
  - Aylık bütçe: bugünkü bütçe penceresi kullanılır.
  - Tutarları gizle: anahtar; göz simgesiyle aynı ayardır.
- **Veri**
  - Harcamaları dışa aktar (CSV): kullanıcı dosyanın nereye kaydedileceğini seçer.
  - Tüm verileri sil: onay penceresi çıkar. Tüm harcamalar ve abonelikler silinir; ayarlar kalır.
- **Diğer**
  - Tanıtımı tekrar göster.

### 3. Bildirimler sayfası
- **Abonelik hatırlatmaları** anahtarı (varsayılan açık). Kapalıysa hiç hatırlatma gönderilmez.
- **Hatırlatma saati:** saat seçici açılır; varsayılan 10:00.
- **Kaç gün önce:** tek değer seçilir: 1, 2, 3, 5 ya da 7 gün; varsayılan 3.
- **Ödeme günü de hatırlat:** anahtar; varsayılan açık.
- **Bildirim izni yoksa** sayfanın üstünde bir uyarı satırı çıkar: "Bildirimlere izin verilmedi. Telefon ayarlarından aç ›". Dokununca telefonun bu uygulamaya ait bildirim ayarları açılır.
- Saat değişince günlük hatırlatma işi yeni saate göre yeniden kurulur. Değişiklik ertesi günden geçerli olur; o gün zaten bildirim gittiyse ikinci kez gitmez.

### 4. Hakkında sayfası
- Logo, "SmartExpense" ve "Sürüm 1.0 (1)". Sürüm `BuildConfig.VERSION_NAME` ve `VERSION_CODE` üzerinden okunur, elle yazılmaz.
- "Geliştirici: Eren Ordu".
- **Satırlar:**
  - Gizlilik politikası ↗ ve Kullanım koşulları ↗: tarayıcıda internetteki sayfayı açar.
  - Geri bildirim gönder: e-posta uygulamasını açar. Alıcı `erennordu77@gmail.com`, konu "SmartExpense geri bildirim (sürüm X)".
  - Uygulamayı puanla: Play Store sayfasını açar; Play Store yoksa tarayıcıda açar.
  - Açık kaynak lisansları ›: kullanılan kütüphanelerin ad ve lisans listesi. Elle yazılan bir liste olacak, eklenti kullanılmayacak.

### 5. Gizlilik politikası ve kullanım koşulları
- Türkçe ve İngilizce iki HTML sayfası olarak yazılır ve GitHub Pages ile yayınlanır.
- **Gizlilik politikasında yazacaklar (dürüst ve kısa):**
  - Harcamalar ve abonelikler sadece telefonda tutulur.
  - Fiş fotoğrafı, okunması için Anthropic'e (Claude API) gönderilir.
  - Reklam, takip ve analiz aracı yoktur.
  - İletişim adresi: erennordu77@gmail.com. Bu adres şimdilik kullanılıyor, patron sonra değiştirecek.
  - KVKK'ya uygun bir taslak olacak; hukuki kontrol patronun sorumluluğunda.
- **GitHub Pages'i açmak ve sayfaları internete koymak patronun onayıyla yapılır.** Bu herkese açık bir yayındır.
- Uygulamadaki adresler tek bir sabitte tutulur, böylece adres değişirse tek yerden düzeltilir.

### 6. İlk açılış tanıtımı
- Uygulama ilk açıldığında 4 sayfalık tanıtım gösterilir. Sayfalar sağa kaydırılarak geçilir; altta noktalar, sağ üstte "Atla" vardır.
- **Sayfalar:** her birinde büyük emoji, bir başlık, bir cümle ve hareketli küçük bir parça bulunur.
  1. 🧾 **Fişini çek, gerisini biz yapalım.** Mini kartta "Migros" ve "₺125,50" sırayla belirir.
  2. 📊 **Harcamaların kendiliğinden ayrılsın.** Üç kategori çubuğu dolar.
  3. 🔔 **Aboneliklerini unutma.** "Yarın" etiketli bir abonelik kartı aşağı kayarak gelir. Altında **"Bildirimlere izin ver"** düğmesi var:
     - Basınca Android'in izin penceresi açılır (Android 13 ve sonrasında).
     - İzin verilmişse ya da Android 12 ve öncesiyse düğme "✓ Bildirimler açık" olur.
  4. ✨ **Sor, cevaplasın.** Asistanın cevabı belirir. En altta "Başla" düğmesi var.
- "Atla" ya da "Başla" tanıtımı bitirir; bir daha kendiliğinden çıkmaz. Bu, `onboarding_seen` ayarıyla tutulur. Menüden ya da Ayarlar'dan yeniden açılabilir.
- **Tanıtımı kimler görür:** uygulamayı güncelleyen mevcut kullanıcılar da tanıtımı bir kez görür (patronun kararı değil, benim kararım: hepsi yeni özellik).
- İlk abonelik kaydedildiğinde izin isteme davranışı kalır. İzin hâlâ yoksa ve daha önce sorulmamışsa bir kez sorulur.

## Hedef olmayanlar
- Hesap, giriş, bulut yedeği.
- Birden fazla "kaç gün önce" seçimi (tek değer seçildi).
- Kategori renklerini değiştirmek.
- Uygulamanın dinamik renkleri (Material You).
- Reklam ya da analiz.

## Kısıtlar
- **Proje kuralları:**
  - Kullanıcıya görünen bütün yazılar `values/` (TR) ve `values-en/` (EN) içinde olur.
  - Kod adları İngilizce yazılır; dosya başlarında Türkçe açıklama bloğu bulunur.
  - Bağımlılıklar Version Catalog üzerinden eklenir.
- Yeni ayarlar mevcut DataStore'a (`SettingsRepository`) eklenir: `accent_color`, `reminders_enabled`, `reminder_hour`, `reminder_minute`, `remind_days_before`, `remind_on_due_day`, `onboarding_seen`.
- Room veritabanı değişmez; göç gerekmez.
- `REMIND_DAYS_BEFORE` sabiti kalkar; `paymentsToNotify` gün sayısını ve "ödeme günü" seçimini parametre olarak alır.
- Hatırlatma işi her çalışmada ayarları okur. Saat değişince iş `CANCEL_AND_REENQUEUE` ile yeni ilk gecikmeyle yeniden kurulur.
- Menünün sağdan açılması için `ModalNavigationDrawer` sağdan sola yön içinde çizilir; içindeki içerik yeniden soldan sağa yöne çevrilir. TR ve EN ikisi de soldan sağa diller olduğu için sorun çıkmaz.
- **Emülatör kuralları:**
  - Gerçek harcamalara dokunulmaz (Migros ₺125,50 ve Kahve ₺75,50).
  - "Tüm verileri sil" emülatörde **denenmez**; sadece testle denenir.
  - Uygulama kaldırılmaz, `pm clear` yapılmaz.

## Yaklaşımlar
- **A (seçildi): tek tur, önce temel sonra paralel ajanlar.**
  - Temeli ben atarım: menü, sayfa adresleri, yeni ayar anahtarları, vurgu renginin temaya bağlanması.
  - Sonra 4 ajan aynı anda çalışır: Ayarlar / Bildirimler ve hatırlatma işi / Hakkında, lisanslar ve gizlilik metinleri / Tanıtım.
  - En sonda tam test ve emülatör kontrolü yapılır.
  - Hızlı; riski, elle yazılmış renklerin vurgu rengini bozmasıydı. Kontrol edildi: elle yazılmış renk sadece `CategoryVisuals.kt` içinde var, o da kasıtlı olarak değişmeyecek.
- **B: iki tur** (önce menü, ayarlar ve hakkında; sonra vurgu rengi ve tanıtım). Daha kontrollü ama daha yavaş. Patron A'yı seçti.

## Patronun verdiği kararlar
- Menü ☰ simgesiyle ve sağdan açılan çekmece olarak yapılacak.
- Ayarlar başlıklara ayrılacak.
- Vurgu rengi için 5 seçenek olacak (varsayılan mavi, bugünkü renk).
- Bildirimlerde tek bir "kaç gün önce" değeri olacak ve saat seçilebilecek.
- Bildirim izni tanıtımın içinde istenecek.
- Hakkında sayfasında sürüm ve "Eren Ordu" yazacak; gizlilik ve koşullar internette yayınlanacak.
- İletişim e-postası erennordu77@gmail.com olacak.
- Tanıtım 4 sayfa olacak; büyük emoji ve hareketli mini parça kullanılacak.
- Uygulama Play Store'da yayınlanacak.

## Benim verdiğim kararlar (kontrol okumasından sonra)
- **Yasal sayfaların yeri:**
  - HTML dosyaları depoda `legal/` klasörüne yazılır: `privacy-tr.html`, `privacy-en.html`, `terms-tr.html`, `terms-en.html`, `index.html`.
  - Yayın ayrı ve sadece bu dosyaları içeren bir `gh-pages` dalından yapılır. Böylece `docs/` klasöründeki ders notları ve PDF yayına karışmaz.
  - Park edilmiş `web/` sitesi ayrı kalır.
  - Uygulamadaki adresler `https://erennordu.github.io/SmartExpense/privacy-tr.html` biçimindedir; uygulama diline göre TR ya da EN sayfa açılır.
  - Yayın (dalı GitHub'a göndermek ve Pages'i açmak) ayrı bir adımdır ve patronun onayını bekler. O zamana kadar bağlantılar açılmaz; bu durum emülatör kontrolünde not edilir.
- **"Kaç gün önce" 1 ve "ödeme günü de" açıksa** aynı ödeme için iki bildirim gider: biri bir gün önce, biri ödeme günü. Bu isteniyor.
  - "Bugün gönderildi" bilgisi bugünkü `last_notified_date` kaydıyla tutulmaya devam eder; saat ya da gün sayısı değişse de aynı gün ikinci kez bildirim gitmez.
- **Hatırlatma anahtarı kapalıysa** iş kurulu kalır ama hiçbir şey göndermez. Böylece anahtar yeniden açıldığında ayrıca kurmak gerekmez.
- **Vurgu rengi** Material renk düzenindeki `primary`, `onPrimary`, `primaryContainer` ve `onPrimaryContainer` rollerini, açık ve koyu temada ayrı tonlarla değiştirir. Diğer roller ve donut grafiği (kategori renklerini kullanır) değişmez.
- **Dil seçimi** bugünkü `AppCompatDelegate.setApplicationLocales` yolunu kullanır. Menüdeki yön hilesi sadece çekmecenin çizimini etkiler.
- **"Tüm verileri sil"** abonelikleri de sildiği için ayrıca hatırlatma iptali gerekmez; çalışan iş boş listeyle hiçbir şey göndermez.
- **Tanıtım** açılış ekranı (splash) ayar okunana kadar ekranda tutularak gösterilir. Böylece ana sayfa bir an görünüp kaybolmaz.

## Kurucuya kalanlar
- Vurgu renklerinin tam tonları: açık ve koyu temada okunur olmalı, düğme üstündeki yazının kontrastı en az 4.5:1 olmalı.
- Animasyon süreleri.
- CSV sütunları. Öneri: tarih, mağaza, kategori, tutar (TL, virgüllü), abonelikten mi.
- Lisans listesinin içeriği.
- Gizlilik ve koşul metinlerinin tam ifadesi.
