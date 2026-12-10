# Tasarım cilası: Manrope, logo simgesi + açılış ekranı, ana ekran animasyonları (kısa tasarım)

Kullanıcı onayladı (2026-12-10). Hız öncelikli: 3 iş paralel, ajanlar test çalıştırmaz; tam test + emülatör kontrolü sonda bir kez.

1. **Manrope** (Google Fonts, OFL, `res/font/manrope.ttf`, değişken font). `Type.kt` içindeki tüm stiller Manrope; boyutlar aynı; `AmountTextStyle` içindeki `tnum` kalır.
2. **Logo**: `SmartExpense-logo/logo-mark.svg`'den adaptive icon (mavi degrade zemin + beyaz fiş, grafik çizgisi, yıldız; Android 13 için monochrome). Yeşil robot simgesi kalkar.
   **Açılış ekranı**: `androidx.core:core-splashscreen`; ortada logo; ayarlar (DataStore) okunana kadar açılış ekranı kalır → açılıştaki yanlış tema anı biter.
3. **Animasyon** (ana ekran): toplam tutar 0'dan sayarak gelir (~600 ms), bütçe çubuğu soldan dolar; tutarlar gizliyken sayma yok.

Hedef değil: renk değişikliği, yeni ekran. Kurallar: metinler values + values-en, İngilizce tanımlayıcılar, Türkçe dosya başı açıklamaları.
