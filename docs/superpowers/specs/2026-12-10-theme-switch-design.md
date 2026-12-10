# Uygulama içinden açık / koyu tema seçimi: kısa tasarım

## Amaç
Şu an tema yalnızca telefonun ayarına uyuyor (`isSystemInDarkTheme()`). Kullanıcı telefonun ayarına
dokunmadan, uygulamanın içinden açık ya da koyu temayı seçebilmeli. Seçim uygulama kapanıp açılınca da
hatırlanmalı.

## Hedefler / hedef olmayanlar
- Hedef: 3 seçenek: **Telefonun ayarı** (varsayılan), **Açık**, **Koyu**.
- Hedef: seçim anında uygulanır. Üst çubuktaki saat ve pil ikonlarının rengi de temaya uyar.
- Hedef değil: yeni renkler ya da yeni ekran tasarımı. Açık ve koyu renkler HCI tasarımındaki gibi kalır.
- Başarısızlık sayılır: tema seçince ekranın bir kısmı eski temada kalırsa (örneğin üst çubuk ikonları
  okunmaz hale gelirse) ya da uygulama yeniden açılınca seçim unutulursa.

## Yaklaşımlar (kullanıcı seçti: 1)
1. **Dişli → küçük "Ayarlar" menüsü (seçilen).** Dişli, iki satırlı bir pencere açar: "Dil" ve
   "Görünüm". Her satırda şu anki seçim yazar. Görünüm'e basınca dil penceresiyle aynı tarzda, 3 radyo
   düğmeli "Görünüm" penceresi açılır. Yeni sayfa yok, mevcut dil penceresi aynen kullanılır.
2. Ayrı bir Ayarlar sayfası. Daha büyük bir iş ve HCI tasarımında böyle bir sayfa yok.
3. Ana sayfada ☀/🌙 düğmesi. En hızlısı, ama "telefona uy" seçeneği kaybolur ve üst kısım kalabalıklaşır.

## Nasıl yapılacak
- **Veri:** yeni `ThemeMode` enum'u (SYSTEM, LIGHT, DARK). `AppSettings`'e `themeMode` alanı eklenir
  (varsayılanı SYSTEM). `SettingsRepository` bunu DataStore'da `"theme_mode"` adıyla yazı olarak saklar.
  Kayıt bilinmeyen ya da bozuk bir değerse SYSTEM sayılır. Yeni fonksiyon: `setThemeMode(mode)`.
- **Tema:** MainActivity `SmartExpenseTheme(darkTheme = ...)` değerini seçime göre verir:
  SYSTEM → telefona bak, LIGHT → false, DARK → true. Ayarlar henüz okunmadıysa (null) telefona bakılır.
- **Üst ve alt çubuk:** `enableEdgeToEdge`, ikon renklerini seçilen temaya göre ayarlayacak şekilde
  çağrılır. Bugünkü çağrı sadece telefonun moduna bakıyor.
- **Arayüz:**
  - Yeni `SettingsDialog`: "Dil" ve "Görünüm" satırları ile "Kapat" düğmesi.
  - Yeni `ThemeDialog`: `LanguageDialog`'un kardeşi, aynı görünümde.
  - Dişli artık önce `SettingsDialog`'u açar.
- **Metinler:** `values/` (TR) ve `values-en/` (EN) içine eklenir:
  - Ayarlar, Görünüm, Telefonun ayarı, Açık, Koyu, Kapat.
  - Dil satırı için mevcut "Dil" metni kullanılır.
- **Testler:**
  - Birim testi: kayıttaki yazının ThemeMode'a çevrilmesi, bozuk değer dahil.
  - Cihaz testleri: SettingsDialog ve ThemeDialog (satırlar, seçili olan, tıklayınca haber verme).
  - Emülatörde elle kontrol: Açık, Koyu ve Telefonun ayarı seçenekleri; uygulamayı kapatıp açınca
    seçimin hatırlanması.

## Geliştiriciye kalanlar
- Dosyaların paket yerleri: `ThemeMode` için `data/settings`, dialoglar için `ui/settings`.
- Satırlardaki ikonlar ve küçük boşluk ve ölçüler. Dil penceresine benzer olmalı.
- Bilinen küçük durum: telefon koyu, seçim Açık ise uygulama açılırken bir an koyu görünebilir.
  Bunun sebebi ayarların diskten okunmasının birkaç milisaniye sürmesi. Göze batarsa sonra ele alınır.
