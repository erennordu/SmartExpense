# SmartExpense

Yapay zekâ destekli harcama ve fiş asistanı. Android, Kotlin, Jetpack Compose.
Bu bir **öğrenme projesi**: amaç uygulamayı bitirmenin yanında Kotlin ve Android'i gerçekten öğrenmek.

## Özellikler (hedef)
- Fiş fotoğrafından tutar, tarih ve mağazayı Claude API ile okuma
- Harcamaları otomatik kategorilere ayırma
- Aylık özetler ve grafikler
- Doğal dilde soru sorma ("Bu ay markete ne kadar harcadım?")
- Geniş kitleye hitap eden modern arayüz (Material 3, karanlık tema, çoklu dil)
- Aylik olarak gecen aya gore katagorize edilmis bir bicimde hangi katogoride ne kadar faza ya da az harcanmis. 

## Teknoloji ve mimari
- Dil: Kotlin. Arayüz: Jetpack Compose + Material 3
- Mimari: MVVM (UI → ViewModel → Repository → veri kaynağı)
- Asenkron işler: Kotlin Coroutines + Flow / StateFlow
- Veritabanı: Room
- Yapay zekâ: Claude API
- Paket adı: `com.eren.smartexpense`, minSdk 26
- Bağımlılıklar `gradle/libs.versions.toml` (Version Catalog) üzerinden eklenir; sürümler `build.gradle.kts` içine doğrudan yazılmaz

## Kod kuralları
- Değişken, fonksiyon, sınıf ve dosya adları İngilizce
- Kullanıcıya görünen metinler `res/values/strings.xml` içinde tutulur, koda gömülmez
- Klasör ve dosya adlarında Türkçe karakter ve boşluk kullanılmaz

## Güvenlik
- Claude API anahtarı **asla** koda yazılmaz ve git'e eklenmez. Geliştirme sırasında `local.properties` içinde tutulur (bu dosya `.gitignore`'da)
- Uygulama yayınlanmadan önce anahtar bir backend (sunucu) arkasına taşınmalı; APK içindeki anahtar herkes tarafından okunabilir

## Claude ile çalışma şekli
- Yanıtlar Türkçe
- Hazır kod verip geçme: her kodun ne yaptığını ve neden öyle yazıldığını açıkla
- Konuları küçük adımlara böl; bir adım bitmeden diğerine geçme
- Yeni bir Kotlin, Android veya Android Studio kavramı çıktığında kısaca ne olduğunu anlat
- Mümkünse önce kullanıcının denemesini iste, sonra çözümü göster
- Hata çıktığında önce hatanın sebebini anlat, sonra düzeltmeyi göster
-Suna kadar olan anlatip seklinden daha detayli bir anlatip bicimi istiyorum(Unutma ben sifirdan ogreniyorum.)
  - Kod dosyalarinin birbirini nasil cagirdigini soyle her seferinde su sunla sunu yapar tarzinda
  - Kod dosylarinin ne ise yaradigini daha detayli ve iyi anlat
  - Kod dosyalarinin arasindaki baglamlari anlat , ki ogrenebileyim.
## Komutlar
- Derleme: `./gradlew assembleDebug`
- Birim testleri: `./gradlew test`
