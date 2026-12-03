/*
 * build.gradle.kts  (kök, proje geneli)
 * ------------------------------------------------------------
 * Ne yapar:
 *   Projedeki bütün modüllerin kullanacağı Gradle eklentilerini sürümleriyle bir kez tanıtır.
 *
 * Ne işe yarar:
 *   apply false: "eklentiyi tanı ama burada (kök projede) çalıştırma" demek. Eklentiyi asıl
 *   uygulayan modül app/build.gradle.kts. Böylece birden fazla modül olsa bile hepsi aynı
 *   eklenti sürümünü kullanır.
 *
 * Kullandığı dosyalar:
 *   - gradle/libs.versions.toml -> libs.plugins.xxx eklentilerinin kimliği ve sürümü
 *
 * Bu dosyayı kullanan:
 *   - Gradle (app/build.gradle.kts'teki plugins bölümü buradaki tanıtıma dayanıyor)
 */
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}