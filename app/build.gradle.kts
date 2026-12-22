/*
 * app/build.gradle.kts  (Module :app)
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulama modülünün nasıl derleneceğini Gradle'a anlatır: paket adı, hangi Android
 *   sürümlerinde çalışacağı, Compose'un açık olması ve hangi kütüphanelerin kullanılacağı.
 *   Gradle: Kotlin kodunu, kaynakları (res/) ve kütüphaneleri birleştirip APK üreten araç.
 *
 * Ne işe yarar:
 *   Yeni bir kütüphane eklemek için dependencies bölümüne bir satır yazıyoruz.
 *   Bu dosya değişince Android Studio üstte "Sync Now" gösterir. Sync yapılmadan
 *   değişiklik geçerli olmaz (o zamana kadar editör yanlış hata da gösterebilir).
 *
 * Kullandığı dosyalar:
 *   - gradle/libs.versions.toml      -> libs.xxx diye yazılan her şeyin adı ve sürümü
 *   - build.gradle.kts (kök)         -> eklentiler orada sürümüyle tanıtılıyor, burada uygulanıyor
 *   - src/main/keepRules/rules.keep  -> release derlemesinde R8'e verilen "bunu silme" kuralları
 *   - local.properties (kök, git'e gitmez) -> ANTHROPIC_API_KEY satırı varsa Claude API anahtarı,
 *     XAI_API_KEY satırı varsa Grok anahtarı
 *
 * Ürettiği:
 *   - BuildConfig sınıfı (derlerken otomatik yazılır) -> BuildConfig.ANTHROPIC_API_KEY, BuildConfig.XAI_API_KEY
 *
 * Bu dosyayı kullanan:
 *   - Gradle (./gradlew assembleDebug, Android Studio'daki Run ve Sync)
 *
 * Kural: Sürüm numaraları buraya yazılmaz, libs.versions.toml'da tutulur.
 */

// plugins: bu modüle uygulanacak Gradle eklentileri. Eklenti, Gradle'a yeni bir yetenek kazandırır.
// alias(libs.plugins.xxx): eklentinin kimliği ve sürümü libs.versions.toml'daki [plugins] bölümünden gelir.
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) // "bu bir Android uygulaması" (APK üretilecek)
    alias(libs.plugins.kotlin.compose)      // Compose kodunu (@Composable) derleyebilmek için
    // KSP (Kotlin Symbol Processing): derleme sırasında kod üreten araç.
    // Room, @Entity/@Dao etiketlerine bakıp veritabanı kodunu KSP ile kendisi yazıyor.
    alias(libs.plugins.ksp)
}

android {
    // namespace: R sınıfının (R.string.xxx) ve kodun paket adı.
    namespace = "com.eren.smartexpense"
    // compileSdk: derlerken kullanılan Android sürümü. Yeni özellikleri kodda görebilmek için
    // en yenisi seçilir.
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // applicationId: uygulamanın telefondaki ve Play Store'daki kimliği. Yayından sonra değiştirilmez.
        applicationId = "com.eren.smartexpense"
        // minSdk: en eski desteklenen sürüm (26 = Android 8.0). Daha eski telefonlar uygulamayı yükleyemez.
        minSdk = 26
        // targetSdk: uygulamanın test edilip uyumlu olduğu sürüm.
        // Android, uygulamaya bu sürümün davranış kurallarını uygular.
        targetSdk = 37
        versionCode = 1    // Her yeni yayında artan sayı (kullanıcı görmez)
        versionName = "1.0" // Kullanıcının gördüğü sürüm adı

        // Cihazda çalışan testleri (src/androidTest) başlatan araç.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Claude API anahtarı: KODA YAZILMAZ, git'e GİTMEZ.
        // Gradle, derlerken anahtarı local.properties dosyasından okuyup otomatik üretilen BuildConfig
        // sınıfına koyar; kod onu BuildConfig.ANTHROPIC_API_KEY diye kullanır. Sıra:
        //   1) -PANTHROPIC_API_KEY=... (komut satırından verilirse; test için)
        //   2) local.properties içindeki ANTHROPIC_API_KEY=... satırı (.gitignore'da, git'e gitmez)
        //   3) hiçbiri yoksa boş yazı "" -> uygulama "anahtar henüz eklenmedi" der, çökmez
        // buildConfigField(tip, ad, değer): değer Java koduna olduğu gibi yazılır; yazı olduğu için
        // çift tırnak içinde olmalı, \" bu yüzden.
        // Uyarı: APK'nın içine giren anahtar herkes tarafından okunabilir. Yayından önce anahtar
        // bir sunucunun (backend) arkasına taşınmalı (CLAUDE.md, Güvenlik).
        val localProperties = Properties()
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localPropertiesFile.inputStream().use { localProperties.load(it) }
        }
        val anthropicApiKey = (project.findProperty("ANTHROPIC_API_KEY") as String?)
            ?: localProperties.getProperty("ANTHROPIC_API_KEY")
            ?: ""
        buildConfigField("String", "ANTHROPIC_API_KEY", "\"$anthropicApiKey\"")

        // Grok (xAI) anahtarı: asistanı Claude'dan önce Grok ile denemek için. Kurallar yukarıdakiyle aynı:
        // local.properties içindeki XAI_API_KEY=... satırından okunur, koda ve git'e girmez, yoksa boş kalır.
        val xaiApiKey = (project.findProperty("XAI_API_KEY") as String?)
            ?: localProperties.getProperty("XAI_API_KEY")
            ?: ""
        buildConfigField("String", "XAI_API_KEY", "\"$xaiApiKey\"")
    }

    // buildTypes: aynı kodun farklı derleme türleri. debug (geliştirme) varsayılan olarak var;
    // release, Play Store'a gidecek son sürüm.
    buildTypes {
        release {
            // optimization: R8 aracı kullanılmayan kodu siler, kalanı küçültüp hızlandırır.
            // Eskiden burada şablondan gelen packageScope (sadece androidx/kotlin/kotlinx paketlerini
            // küçült) vardı. O yarım ayar R8'in Kotlin'in yazı (kotlin.text) sınıflarından birini başka
            // pakete taşımasına yol açıyordu; üst sınıfı paket dışından görülemediği için release
            // uygulaması açılır açılmaz IllegalAccessError ile çöküyordu. Artık bütün uygulama küçültülüyor.
            optimization {
                enable = true
            }
            // proguardFiles: R8'e verilen kural dosyaları. İlki Android'in hazır kuralları,
            // ikincisi bizim app/proguard-rules.pro dosyamız (içinde neden gerektiği yazıyor).
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    // Kodun hangi Java sürümüne göre derleneceği
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true // Jetpack Compose'u aç
        // BuildConfig sınıfını üret (içinde ANTHROPIC_API_KEY var). Yeni Android sürümlerinde
        // varsayılan olarak kapalı, o yüzden açıkça istiyoruz.
        buildConfig = true
    }
}

// dependencies: kullandığımız kütüphaneler. Satırın başındaki kelime, kütüphanenin nereye gireceğini söyler:
//   implementation            -> uygulamanın içine girer (APK'da yer alır)
//   testImplementation        -> sadece bilgisayarda çalışan testler için (src/test)
//   androidTestImplementation -> sadece cihazda/emülatörde çalışan testler için (src/androidTest)
//   debugImplementation       -> sadece debug derlemesinde (Preview araçları gibi), release'e girmez
//   ksp                       -> sadece derleme sırasında kod üretir, telefona gitmez
dependencies {
    // BOM (Bill of Materials): Compose kütüphanelerinin birbiriyle uyumlu sürümlerini tek yerden belirler.
    // platform(...) BOM'u bağlar; bu yüzden aşağıdaki compose satırlarında ayrıca sürüm yok.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.splashscreen)       // installSplashScreen(): açılış ekranı
    implementation(libs.androidx.activity.compose)        // setContent { } ve enableEdgeToEdge() buradan
    implementation(libs.androidx.compose.material3)       // Card, Text, Scaffold, MaterialTheme
    // Hazır ikonlar: Icons.Default.Add ("+" butonu), Icons.Default.Delete (çöp kutusu)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview) // @Preview
    implementation(libs.androidx.core.ktx)
    // AppCompat: AppCompatActivity ve AppCompatDelegate.setApplicationLocales (uygulama içi dil seçimi)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // viewModel() fonksiyonu: MainActivity, HomeViewModel'i bununla istiyor
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // collectAsStateWithLifecycle: StateFlow'u ekranda dinlemek için
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)          // NavHost, NavController (ekranlar arası geçiş)
    implementation(libs.androidx.room.runtime)                // Room: telefondaki veritabanı
    implementation(libs.androidx.room.ktx)                    // Room ile Flow ve suspend kullanmak için
    ksp(libs.androidx.room.compiler)                          // Room'un kod üreten kısmı (bkz. ksp)
    implementation(libs.anthropic.java)                       // Claude API (fiş okuma)
    implementation(libs.okhttp)                               // Grok'a internet isteği (data/grok/GrokClient.kt)
    // DataStore Preferences: ayarları (aylık bütçe, tutarları gizle, kamera tanıtımı görüldü mü,
    // sonra okunacak fiş) telefonda kalıcı saklar. data/settings/SettingsRepository.kt kullanıyor.
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)             // WorkManager: günlük abonelik hatırlatma işi
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)           // AskViewModel testleri: runTest ve Dispatchers.setMain
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.work.testing)         // SubscriptionReminderWorker'ı beklemeden çalıştırır
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
