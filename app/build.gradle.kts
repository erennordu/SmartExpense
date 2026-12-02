/*
 * app/build.gradle.kts  (Module :app)
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın nasıl derleneceğini Gradle'a anlatır: paket adı, hangi
 *   Android sürümlerinde çalışacağı, Compose'un açık olması ve
 *   hangi kütüphanelerin kullanılacağı.
 *
 * Ne işe yarar:
 *   Yeni bir kütüphane eklemek istediğimizde dependencies bölümüne bir satır yazıyoruz.
 *   Bu dosya değişince Android Studio üstte "Sync Now" gösterir, Sync yapılmadan
 *   değişiklik geçerli olmaz.
 *
 * Kullandığı dosyalar:
 *   - gradle/libs.versions.toml -> libs.xxx diye yazılan her şeyin adı ve sürümü oradan geliyor
 *
 * Kural: Sürüm numaraları buraya yazılmaz, libs.versions.toml'da tutulur.
 */

// Bu modüle hangi Gradle eklentilerinin uygulanacağı.
plugins {
    alias(libs.plugins.android.application) // "bu bir Android uygulaması"
    alias(libs.plugins.kotlin.compose)      // Compose kodunu derleyebilmek için
    alias(libs.plugins.ksp)                 // Room'un @Entity/@Dao etiketlerinden kod üretmek için
}

android {
    namespace = "com.eren.smartexpense" // R sınıfının ve kodun paket adı
    compileSdk {
        version = release(37) // Derlerken kullanılan Android sürümü (en yeni özellikleri görebilmek için)
    }

    defaultConfig {
        applicationId = "com.eren.smartexpense" // Uygulamanın telefondaki ve Play Store'daki kimliği
        minSdk = 26        // En eski desteklenen sürüm: Android 8.0. Daha eski telefonlar yükleyemez.
        targetSdk = 37     // Uygulamanın test edilip uyumlu olduğu sürüm
        versionCode = 1    // Her yeni yayında artan sayı (kullanıcı görmez)
        versionName = "1.0" // Kullanıcının gördüğü sürüm adı

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // release: Play Store'a gidecek son sürüm. optimization kodu küçültüp hızlandırır.
    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    // Kodun hangi Java sürümüne göre derleneceği
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true // Jetpack Compose'u aç
    }
}

// Kullandığımız kütüphaneler.
//   implementation            -> uygulamanın içine girer
//   testImplementation        -> sadece bilgisayarda çalışan testler için (test/)
//   androidTestImplementation -> sadece cihazda çalışan testler için (androidTest/)
//   debugImplementation       -> sadece geliştirme sürümünde (Preview araçları gibi)
dependencies {
    // BOM: Compose kütüphanelerinin birbiriyle uyumlu sürümlerini tek yerden belirler.
    // Bu yüzden aşağıdaki compose satırlarında ayrıca sürüm yok.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)        // setContent { } buradan
    implementation(libs.androidx.compose.material3)       // Card, Text, Scaffold, MaterialTheme
    implementation(libs.androidx.compose.material.icons.core) // Icons.Default.Add ("+" butonundaki ikon)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview) // @Preview
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose) // ViewModel (HomeViewModel için)
    implementation(libs.androidx.lifecycle.runtime.compose)   // collectAsStateWithLifecycle (StateFlow'u ekranda dinlemek için)
    implementation(libs.androidx.navigation.compose)          // NavHost, NavController (ana sayfa <-> form geçişi için)
    implementation(libs.androidx.room.runtime)                // Room: telefondaki veritabanı
    implementation(libs.androidx.room.ktx)                    // Room ile Flow ve suspend kullanmak için
    ksp(libs.androidx.room.compiler)                          // implementation değil ksp: sadece derlemede kod üretir, telefona gitmez
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
