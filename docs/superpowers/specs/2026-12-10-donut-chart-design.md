# Analiz: dokunulabilir halka (donut) harcama grafiği — kısa tasarım

**Neden:** Kullanıcı Analiz ekranında paranın kategorilere nasıl dağıldığını "grafik tarzı", yuvarlak bir görselle görmek istiyor; dilime dokununca animasyonla o kategorinin yazmasını istiyor.

**Hedefler**
- Analiz ekranının en üstünde (ay oklarının altında) "Harcama dağılımı" kartı: seçili ayın kategori payları halka olarak.
- Ortada toplam. Dilime ya da alttaki listedeki satıra dokununca: dilim kalınlaşır, diğerleri soluklaşır (~300 ms), ortada kategori adı + tutar + "%N pay" yazar, satır vurgulanır. Aynı dilime/satıra tekrar dokununca seçim kalkar.
- Ekran açılınca / ay değişince halka saat yönünde dolarak çizilir (~700 ms).
- Altında her kategori: renk noktası, ad, %pay · tutar.
- Mevcut özet kartı ve "en çok değişen" çubukları aynen altında kalır.

**Kurallar**
- Renkler mevcut `categoryColor`. Sadece bu ay tutarı > 0 olan kategoriler dilim olur; ayın toplamı 0 ise kart çizilmez.
- Tutar gizliyken (`LocalAmountsHidden`) tutarlar `maskedAmount` ile ("•••• ₺"); yüzdeler görünür.
- Ekran okuyucu: her satır "Market, %36, ₺4.200,00" gibi okunur ve seçilebilir (dilimler küçükken satırlar erişilebilir yol).
- Metinler `strings.xml` (TR) ve `values-en`.

**Yaklaşımlar**
- *Compose `Canvas` ile kendimiz çizmek (seçildi):* bağımlılık yok, mevcut çubuklarla aynı yol, animasyon/dokunma tam kontrol, öğretici.
- *Grafik kütüphanesi (Vico vb.):* yeni bağımlılık, "dokununca büyü" özelleştirmesi zor.

**Değişmeyenler / kapsam dışı:** veritabanı ve ViewModel değişmez (veri `MonthlySummary.categories`'ten gelir); başka ekranlara grafik eklenmez.
