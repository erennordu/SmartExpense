# SmartExpense: HCI Dışı Ek Konular (Ek Araştırma)

> `[E1]...` = aşağıda listelenen, arama sonuçlarında bulunan kaynak. `[B]` = kendi bilgimden, kaynaktan doğrulanmadı. Arama araçları yalnızca özet döndürdü; sayfalar tam okunmadı.

## Faz 1: Benim eklediğim ek konular
1. **Gizlilik ve veri güvenliği:** Fiş fotoğrafları kişisel veri içerebilir (KVKK/GDPR); buluta gönderim, saklama süresi, silme hakkı. [B]
2. **AI maliyeti ve gecikmesi:** API çağrı başına maliyet, hız sınırı, yeniden deneme, görüntü küçültme/sıkıştırma. [B]
3. **Veri modeli ve para tipi:** Para `Double` ile değil kuruş cinsinden `Long` veya `BigDecimal` ile tutulmalı (yuvarlama hatası); çoklu para birimi. [B]
4. **Çevrimdışı-öncelikli mimari ve veri dışa aktarma:** Room tek doğruluk kaynağı; CSV/yedek dışa aktarma. [B]
5. **Güvenilirlik testi:** AI çıktısı için bozuk/belirsiz fişlerle test seti. [B]

(Bu 5 konu kaynakla araştırılmadı; aşağıdaki zorunlu 5 konu araştırıldı.)

---

## (a) Finans / bütçe uygulaması UX kalıpları

**Bulgular** (sağlam bir rehber değil, ürün ve vaka çalışmaları; kanıt anekdotik):
- Hızlı giriş: iki adımlı giriş akışı, hazır kategoriler, özelleştirilebilir hızlı tutar düğmeleri [E1].
- Nudget örneği: büyük tutar gösterimi, özel sayı tuş takımı, kayıtta haptik onay; giriş ekranı = tutar + not + etiket; tekrarlayan giderler [E1].
- Giriş ekranını çok seçiciyle doldurmak yavaşlatabilir [E1].
- Bütçeyi grafik ve çubukla görselleştir; kategori özelleştirme, bölünmüş işlem (split), devreden bütçe (rollover) gelişmiş kalıplar [E1][E2].

**SmartExpense kuralları**
1. Ekle ekranı: büyük tutar alanı + özel/sayısal tuş takımı; sonra kategori, sonra (opsiyonel) not. Hedef: 3 dokunuşta kayıt.
2. Kategori çipleri: son kullanılan ve en sık kullanılan önde; kullanıcı kategori ekleyip sıralayabilir.
3. Tutar biçimi: kullanıcının yerel ayarına göre (bkz. d); tutar sağa hizalı, tabular rakam `[B]`.
4. Kayıtta hafif haptik + Snackbar "Kaydedildi - Geri al".
5. Bütçe satırı: "Market: ₺1.800 / ₺2.500" + ilerleme çubuğu; %80'de sarı, aşınca kırmızı + metin (yalnız renk değil).
6. Tekrarlayan giderler (kira, abonelik) için "Her ay tekrarla" seçeneği `[B]`.
7. Ay karşılaştırması: kategori başına fark (tutar + %) ve en çok değişen 3 kategori başta.

---

## (b) Küçük ekranda veri görselleştirme

**Bulgular**
- Karşılaştırma için varsayılan: çubuk grafik; pasta yalnız az (en çok ~5, ONS'e göre 3-4) ve belirgin farklı dilimde [E3][E4].
- Küçük farklar çubuk yüksekliğinde pasta açısından daha kolay fark edilir; çubuk daha doğru [E3][E4].
- Mobilde yatay çubuklar veya basit tablo iyi çalışır; doğrudan etiket, lejant yalnız yer darsa [E4][E5].
- Mobil için grafiği yeniden tasarla, tooltip/hover'a güvenme [E6].

**Hangi grafik ne için (SmartExpense)**

| Soru | Grafik |
|---|---|
| Bu ay kategorilere dağılım | Sıralı yatay çubuk (en büyük üstte); 3-4 kategori ise basit pasta/halka kabul. |
| Bu ay vs geçen ay, kategori başına | Tek satırda iki çubuk (grouped) veya "fark çubuğu" (artış sağa, azalış sola) + ok/yüzde. |
| Aylık toplamın zaman içinde değişimi | Basit çizgi veya sütun, 6-12 ay; son noktayı etiketle. |
| Günlük harcama | Sütun grafik, haftanın günü etiketli. |

**Kurallar**
1. Pasta yok veya en fazla 4 dilim; 5+ ise "Diğer"e topla ya da çubuğa geç.
2. Doğrudan etiket (kategori + tutar); tooltip'e bağımlılık yok; dokununca bottom sheet.
3. Çubuk eksenleri 0'dan; kesik eksen yok.
4. Renk anlamı tutarlı (Market hep aynı renk); renk + etiket + ikon.
5. Grafiğin altında metin özeti ("En çok artan: Market +%18").
6. Bir ekranda en fazla 1-2 grafik; dikey kaydır.

---

## (c) AI / LLM UX kalıpları

**Bulgular**
- NN/g: sohbet botunda ilk etkileşimden itibaren ne yapabildiğini göster; önerilen soruları tıklanabilir düğme olarak sun ve cevaptan sonra yeniden öner [E7].
- Sohbet botları kullanıcıyı yeni soruya iteleyip hata kontrolünü caydırır; çözüm: "Ne kadar eminsin?" / "Neden yanlış olabilir?" gibi inceleme teşvik eden takip önerileri [E8].
- Halüsinasyon: makul görünen ama yanlış çıktı [E9].
- PAIR: güveni kalibre et, güven düzeyi gösterimi kararı etkiler [E10]; HAX: sistemin ne yapabildiği/ne kadar iyi yaptığı, hata olunca düzeltme [E11].
- Düşük güvenli yanıtlar belirsizliği görünür kılmalı (ikincil kaynak, doğrulanmadı) [E12].

**SmartExpense kuralları**
1. Asistan ekranı açılışta 3-4 tıklanabilir örnek soru gösterir ("Bu ay markete ne kadar harcadım?", "Geçen aya göre en çok ne arttı?"); cevaptan sonra yeni öneri çipleri.
2. Rakamlı cevaplar **hesaplanmış veriden** gelir: LLM'e ham tablo değil, Room'dan sorgulanan sonuç verilir; model yalnız sözle anlatır `[B]` (halüsinasyonu azaltır).
3. Her cevabın altında "Dayandığı harcamalar (12)" açılır liste; dokununca ilgili kayıtlar.
4. Fiş okumada alan bazlı güven: düşük güvenli alan sarı vurgu + "Kontrol et"; yüksek güvenli alan normal. Güven yüzdesi yerine "Emin / Kontrol et" gibi iki-üç seviye `[B]`.
5. Her AI çıktısı düzenlenebilir; düzeltme "öğrenildi" geri bildirimiyle bildirilir ("Bu mağaza artık Market olarak önerilecek").
6. Hata durumları: "Okuyamadım" -> nedenini söyle (bulanık/karanlık) + yeniden çek / elle gir. Asistan emin değilse "Bunu verilerinde bulamadım" demeli, tahmin etmemeli.
7. Kısa, tek satır sorumluluk notu: "AI hata yapabilir, tutarları kontrol et."
8. Yazıyor/okuyor göstergesi ve iptal butonu (Doherty).

---

## (d) UX yazımı (microcopy), Türkçe ve yerelleştirme

**Bulgular**
- tr-TR: para birimi sembolü ₺, ondalık ayırıcı virgül, binlik ayırıcı nokta (ör. 1.234,56) [E13]. Eski kaynaklar "TL/TRL" gösterir, güncel veri ₺/TRY [E13].
- CLDR sürümüne göre tarih/saat kalıpları değişebilir; kullandığın platform sürümünü kontrol et [E13].
- Metin uzaması (text expansion) için kaynak bulamadım; aşağıdakiler `[B]`.

**Kurallar**
1. Para/tarih/sayıyı elle birleştirme; `NumberFormat.getCurrencyInstance(Locale)` ve `DateTimeFormatter.ofLocalizedDate` kullan `[B]`. Kullanıcı dili Türkçeyse 1.234,56 ₺ biçimi, İngilizceyse $1,234.56 gibi.
2. Para birimi ayrı ayar; dil değişimi para birimini kendiliğinden değiştirmez `[B]`.
3. Tüm metinler `strings.xml`; `values-tr` ve varsayılan `values`; çoğul ve parametreler için `plurals` ve `%1$s` kullan, cümle parçalarını birleştirme `[B]`.
4. Metin uzaması: İngilizce'den çevrilen metin %30 kadar uzayabilir (genel i18n tahmini `[B]`); düğmelerde sabit genişlik yok, `maxLines`/`softWrap` düşün.
5. Türkçe `i/İ ı/I` tuzağı: büyük/küçük harf dönüşümünde `uppercase(Locale("tr"))` kullan, aksi hâlde "ISTANBUL" hatası `[B]`.
6. Ton: sade, samimi ama saygılı "sen" veya "siz" (tek bir seçim yap, tutarlı ol); fiil odaklı düğmeler: "Kaydet", "Fişi tara", "Vazgeç". "Tamam/Evet/Hayır" yerine eylemi adlandır.
7. Hata mesajı formülü: ne oldu + neden + ne yapabilirsin. Örn: "Fiş okunamadı. Işık yetersiz olabilir. Tekrar çek veya bilgileri elle gir."
8. Boş durum ve onay metinleri kısa ve olumlu; suçlayıcı dil yok ("Hatalı giriş" yerine "Tutarı sayı olarak yazar mısın?").
9. Sağdan sola diller (Arapça) hedefleniyorsa `start/end` kullan, `left/right` değil `[B]`.

---

## (e) Karanlık desenler (dark patterns) ve etik tasarım

**Bulgular**
- Terimi Harry Brignull 2010'da ortaya attı; kategoriler: zorla eylem, arayüz müdahalesi (interface interference), rahatsız etme (nagging), engelleme (obstruction) [E14].
- Confirmshaming: reddi duygusal dille cezalandırma ("Hayır, daha fazla ödemek istiyorum") [E14].
- Çözüm yaklaşımı: tasarımcı farkındalığı ve karşı çıkma [E15]. (NN/g'nin kendi sınıflandırmasını bulamadım.)

**SmartExpense kuralları (finans + kişisel veri olduğu için ek hassas)**
1. Premium/abonelik varsa: iptal, kayıt kadar kolay; fiyat ve deneme bitişi baştan net; gizli otomatik yenileme yok.
2. Reddet ve Kabul et seçenekleri eşit ağırlıkta; confirmshaming yok ("Hayır, tasarruf etmek istemiyorum" gibi).
3. Bildirimler: varsayılan en az; sıklık kullanıcı kontrollü; "harcama yaptın!" gibi suçluluk/baskı dili yok.
4. İzinler (kamera, bildirim) ilk açılışta toplu değil, ihtiyaç anında ve gerekçeyle istenir.
5. Veri: fiş görüntüsünün nereye gittiği ve ne kadar saklandığı açık; tek dokunuşla veri silme ve dışa aktarma `[B]`.
6. AI'yı insan gibi sunma ve sahte aciliyet/ kıtlık yok; AI önerisi kullanıcıyı yatırım/kredi ürününe yönlendirmez `[B]`.
7. Varsayılanlar kullanıcı lehine (analitik/paylaşım kapalı, açılması opt-in).
8. Silme/iptal yolları gizlenmez; vazgeçme butonu görünür.

---

## Kaynaklar

- [E1] Nudget incelemesi (MacStories) / App Store özetleri ve vaka çalışmaları: https://macstories.net/?p=66077 ; https://apps.apple.com/us/app/spentable/id500630565 ; https://apps.apple.com/us/app/id1516272668
- [E2] Eleken, Budget app design: https://eleken.co/blog-posts/budget-app-design ; Quicken, özelleştirilebilir bütçe kategorileri: https://www.quicken.com/blog/top-personal-finance-apps-with-customizable-budget-categories/ ; UX Planet vaka çalışması: https://uxplanet.org/personal-budgeting-reimagined-a-ui-ux-case-study-2d54d1c6846b
- [E3] Atlassian, bar chart vs pie chart: https://www.atlassian.com/data/charts/how-to-choose-pie-chart-vs-bar-chart
- [E4] UK ONS, pie and doughnut charts: https://service-manual.ons.gov.uk/data-visualisation/chart-types/pie-and-doughnut-charts ; akademik inceleme: https://journals.sagepub.com/doi/10.1177/14738716241259432
- [E5] EU Data Visualisation Guide: https://data.europa.eu/apps/data-visualisation-guide/choosing-charts-the-medium
- [E6] Horak vd., Mobil veri görselleştirme (TU Dresden): https://mt.inf.tu-dresden.de/cnt/uploads/Horak2021_MobileDataVisBook_Chap02_Responsive.pdf
- [E7] NN/g, Prompt suggestions: https://www.nngroup.com/articles/prompt-suggestions/ ; AI chatbots design guidelines: https://nngroup.com/articles/ai-chatbots-design-guidelines
- [E8] NN/g, AI chatbots discourage error checking: https://www.nngroup.com/articles/ai-chatbots-discourage-error-checking/
- [E9] NN/g, What Are AI Hallucinations?: https://www.nngroup.com/articles/ai-hallucinations/
- [E10] Google PAIR: https://pair.withgoogle.com/chapter/explainability-trust/
- [E11] Microsoft HAX: https://www.microsoft.com/en-us/haxtoolkit/ai-guidelines/
- [E12] ParallelHQ LLM chat UX (ikincil, doğrulanmadı): https://www.parallelhq.com/blog/llm-chat-ux-patterns
- [E13] tr-TR yerel verisi (ICU/CLDR): https://www.localeplanet.com/icu/tr-TR/index.html ; https://www.unicode.org/cldr/charts/49/delta/tr.html
- [E14] Kanada ISED, Types of dark patterns: https://ised-isde.canada.ca/site/office-consumer-affairs/en/types-dark-patterns ; Gray vd.: https://www.uio.no/studier/emner/matnat/ifi/IN5470/v25/gray-et-al-darkpatterns.pdf
- [E15] Bentley UX Center, dark patterns: https://www.bentley.edu/centers/user-experience-center/dark-patterns-part-2
