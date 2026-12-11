# SmartExpense — Eklenebilecek Özellikler

Tarih: 11 Aralık 2026 · Hazırlayan: 3 araştırma ajanı + kontrol
(1: benzer uygulamalar, 2: mevcut ekranlardaki eksikler, 3: yapay zekâ fikirleri)

**Zorluk:** 🟢 küçük (birkaç saat) · 🟡 orta (yarım–bir gün) · 🔴 büyük (birkaç gün)
**Öğrenme:** her özelliğin sana öğreteceği yeni Kotlin/Android konusu.

---

## Önerilen sıra (benim önerim)

| # | Özellik | Neden önce | Zorluk |
|---|---|---|---|
| 1 | Gelir takibi ve "ay sonunda ne kalır" | Kullanıcının en temel sorusu; neredeyse her rakip uygulamada var | 🟡 |
| 2 | Kategori bütçeleri | Hedeflediğin "hangi kategoride fazla/az harcadım" fikrinin doğal devamı | 🟡 |
| 3 | Hızlı giriş kolaylıkları (son mağazalar, Bugün/Dün, mağazaya göre kategori) | Harcama girmeyi hızlandırır; insanlar uygulamayı en çok "giriş zahmetli" diye bırakır | 🟢 |
| 4 | Uygulama kilidi (parmak izi / PIN) | Para uygulamasında güven verir, çok küçük iş | 🟢 |
| 5 | Sesle harcama girişi (yapay zekâ) | Mevcut asistan altyapısını kullanır, "vay" etkisi yüksek | 🟢🟡 |

---

## 1. Hızlı kazançlar 🟢

| Özellik | Ne yapar | Kullanıcıya faydası | Öğrenme |
|---|---|---|---|
| **Son mağazalar çipi** | Formda son girilen mağazalar çip olarak çıkar; dokununca mağaza + kategori dolar | "Migros"u her seferinde yazmaz | Room sorgusu (DISTINCT, ORDER BY), Compose çipleri |
| **Bugün / Dün kısayolu** | Tarih alanında tek dokunuşla "Dün" | Takvim açmadan dünkü harcamayı girer | Compose durum yönetimi |
| **Mağazaya göre kategori hatırlama** | Kullanıcı bir mağazanın kategorisini değiştirince sonrakilerde onu önerir | "Diğer"de kalan harcama azalır, analiz doğru olur | Yeni Room tablosu, migration |
| **Uygulama kilidi** | Açılışta parmak izi / PIN | Telefonu başkası alsa da harcamalar görünmez | AndroidX Biometric API |
| **Filtrelenmiş listenin toplamı** | Harcamalar'da kategori/arama seçilince altta "Bu listenin toplamı" | "Bu ay kafelere ne verdim?" sorusuna anında cevap | Flow ile türetilmiş durum |
| **Hata mesajında "Tekrar dene"** | Asistan/fiş okuma başarısız olunca aynı yerde tekrar deneme düğmesi | İnternet gidip gelince baştan başlamaz | ViewModel hata durumu |
| **Abonelik / borç silmede "Geri al"** | Harcamalardaki gibi silince alttan "Geri al" çıkar | Yanlışlıkla silmenin telafisi; uygulama içinde tutarlılık | Snackbar, repository'de geri yükleme |

## 2. Orta büyüklükte 🟡

| Özellik | Ne yapar | Faydası | Öğrenme |
|---|---|---|---|
| **Gelir takibi** | Maaş/ek gelir girilir; "Bu ay ₺X geldi, ₺Y harcadın, ₺Z kaldı" ve tasarruf oranı | Asıl merak edilen "ay sonunda ne kalır" | Veri modeli tasarımı, migration, özet hesapları |
| **Kategori bütçeleri** | Market ₺5.000 gibi kategori sınırı; %80 ve %100'de bildirim | Bütçeyi aşmadan önce uyarı | Yeni tablo, WorkManager bildirimi |
| **Tasarruf hedefleri** | "Tatil: Haziran'a kadar ₺20.000" hedefi ve ilerleme çubuğu | Enflasyon döneminde motivasyon | Borçlarım sayfasına benzer ekran |
| **Ana ekran widget'ı** | Telefonun ana ekranında "Bu ay ₺X" ve tek dokunuşla "+ Harcama" | Uygulamayı açmadan iki dokunuşta giriş | Jetpack Glance (yeni konu) |
| **Analizde ay/yıl seçici** | Ay başlığına dokununca ay/yıl seçimi; "Yıllık" görünüm | Geçen yılın aynı ayıyla kıyas | Tarih seçiciler, gruplama sorguları |
| **Yedekleme ve geri yükleme** | Veriyi dosyaya ya da Google Drive'a yedekleme, CSV içe aktarma | Telefon değişince veri kaybolmaz | Dosya erişimi (SAF), CSV okuma |
| **Asistan sohbet geçmişi** | Konuşmalar kapanınca silinmez, "Yeni sohbet" düğmesi | Önceki cevaplara geri dönebilir | Room'da sohbet saklama |
| **Erişilebilirlik turu** | Büyük yazı tipinde (1,5×) her ekranı kontrol, eksik açıklamaları tamamla | Yaşlı ve görme zorluğu olan kullanıcılar | Compose erişilebilirlik |

## 3. Büyük işler 🔴

| Özellik | Ne yapar | Faydası | Dikkat |
|---|---|---|---|
| **Banka SMS'inden otomatik harcama** | "X TL harcama yapıldı" SMS'i ya da bildirimi gelince taslak harcama oluşturur | Elle girişi neredeyse bitirir; Türkiye'de en çok istenen özellik | SMS izni Play Store'da çok sıkı; banka biçimleri dağınık (Claude ayrıştırabilir); gizlilik |
| **Birden çok hesap / cüzdan** | Nakit, banka kartı, kredi kartı ayrı bakiyeler, aralarında transfer | Gerçek para durumunu gösterir | Neredeyse her ekranı etkiler |
| **Çoklu para birimi** | Dolar/Euro/altın harcaması, TL karşılığı | Yurt dışı alışveriş, döviz birikimi | Kur kaynağı (TCMB) ve internet gerekir |
| **Ortak harcama / bölüşme** | Arkadaşla hesabı bölme, kim kime borçlu | Ev arkadaşları, aileler | Tam hâli sunucu ister; yalnızca cihazda tutulan basit hâli Borçlarım'a eklenebilir |

---

## 4. Yapay zekâ (Claude) fikirleri

İlke: **Claude yorumlar, hesabı uygulama yapar.** Asistan bugün de böyle çalışıyor; Claude rakam uydurmaz.

| Özellik | Ne yapar | Claude'u nasıl kullanır | Gizlilik / maliyet | Zorluk |
|---|---|---|---|---|
| **Sesle giriş** | "Dün akşam Migros'ta 340 lira" → form dolar | Ses telefonda yazıya çevrilir, Claude cümleden {mağaza, tutar, tarih, kategori} çıkarır | Tek cümle gider, çok ucuz | 🟢🟡 |
| **Aylık içgörü özeti** | Ay sonunda 3-4 cümle: "Market %18 arttı, en büyük düşüş Ulaşım'da" | Uygulamanın hesapladığı kategori toplamları gönderilir | Sadece toplamlar gider; ayda 1 çağrı | 🟡 |
| **Olağandışı harcama uyarısı** | "Bu mağazada genelde ₺80 harcıyorsun, bugün ₺450" | Tespiti uygulama yapar (çevrimdışı, bedava); Claude isteğe bağlı açıklama yazar | Çok az çağrı | 🟡 |
| **Fişte kalem kalem bölme** | Market fişindeki ürünleri gıda/temizlik/kozmetik diye ayırır | Mevcut fiş okuma isteğinin şeması genişletilir | Fotoğraf zaten gidiyor | 🟡 |
| **Tasarruf önerileri** | "İki müzik aboneliğin var", "Kafe harcaman bütçeyi 3 aydır aşıyor" | Yapılandırılmış çıktı: başlık, sebep, tahmini aylık tasarruf | Haftada bir çağrı | 🟡 |
| **Ekstre / SMS ayrıştırma** | Yapıştırılan SMS'ler ya da PDF ekstreden toplu harcama | Yapılandırılmış çıktı, kullanıcı onay ekranında kontrol eder | En hassas veri: kart no, IBAN telefonda maskelenmeli | 🔴 |
| **Çok turlu asistan** | "Peki geçen aya göre?" gibi devam soruları | Araç kullanımı (tool use): Claude hangi hesabı istediğini söyler, uygulama Room'dan cevaplar | Tur sınırı konmalı | 🔴 |

---

## 5. Yayından önce zorunlu: API anahtarını sunucuya taşımak

APK'nın içindeki anahtarı herkes okuyabilir (CLAUDE.md'deki kural). En az iş gerektiren yollar:

| Yol | Ne | Artısı | Eksisi |
|---|---|---|---|
| **Cloudflare Worker** | Tek bir adres; anahtar sunucuda, istek Anthropic'e iletilir | En basit, ücretsiz katman yeter | JavaScript yazmak gerekir |
| **Firebase Functions + App Check** | Aynı mantık + isteğin gerçekten bizim uygulamadan geldiğini doğrulama | En güvenli kolay yol | Firebase kurulumu |
| **Küçük Ktor sunucusu** | Kotlin ile kendi sunucumuz | Kotlin öğrenmeye devam | Barındırma ve bakım işi |

Hangisi seçilirse seçilsin: kullanıcı başına günlük istek sınırı, modeli ve en fazla token sayısını sunucunun belirlemesi ve basit bir kimlik (ör. anonim giriş). Yoksa anahtar çalınmasa bile fatura şişirilebilir.

---

## Zaten var olanlar (araştırmada "eksik" sanılıp elendi)
Arama, kategori çipleri, harcama silmede geri alma, Analiz'de ay okları, CSV dışa aktarma, "Tüm verileri sil", asistan öneri çipleri, abonelik ve borç silme onayı.
