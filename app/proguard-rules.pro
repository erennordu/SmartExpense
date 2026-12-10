# proguard-rules.pro: R8'e (release derlemesinde kodu küçülten araç) verilen ek kurallar.
#
# Bu dosyayı kim kullanır?
#   app/build.gradle.kts -> buildTypes.release içindeki proguardFiles(...) satırı bu dosyayı R8'e verir.
#   Sadece release (Play Store) derlemesinde çalışır; her gün kullandığımız debug derlemesini etkilemez.
#
# -dontwarn com.google.auto.value.AutoValue
#   Claude SDK'nın kullandığı OpenTelemetry kütüphanesi, @AutoValue etiketini (annotation) kullanıyor.
#   Bu etiket sadece o kütüphane DERLENİRKEN gerekiyordu; uygulama çalışırken hiç kullanılmıyor,
#   bu yüzden APK'nın içinde yok. R8 "bu sınıf eksik" diye derlemeyi durduruyordu; bu satır
#   "biliyorum, sorun değil" der. (Kuralı R8'in kendisi missing_rules.txt dosyasında önerdi.)
-dontwarn com.google.auto.value.AutoValue
