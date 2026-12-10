# Yaklaşan ödemeler, bildirimler, taksit ve yeni kategoriler: tasarım

## Neden
Patron aboneliklerin (ve kira, taksit gibi düzenli ödemelerin) habersiz çekilmesini istemiyor. Ana sayfada
yaklaşan ödemeleri görmek, ödemeden 3 gün önce ve ödeme günü bildirim almak istiyor. Kira ve kredi kartı
taksiti gibi ödemeler de kategori olarak seçilebilmeli; taksitin bir bitişi olmalı.

## Hedefler
1. **Ana sayfa "Abonelikler" kartı** (bütçe kartının hemen altında):
   - Başlık satırı: "Abonelikler" + "Tümü ›" (Harcamalar sekmesine geçer ve Abonelikler görünümünü açar).
   - Alt satır: "Ayda ₺X · N abonelik" (biten taksitler hariç).
   - "Yaklaşan ödemeler": en yakın **3** ödeme, tarihe göre. Her satır: simge, ad, tutar, etiket:
     "Bugün" / "Yarın" (kırmızımsı), "N gün sonra" (N ≤ 3, turuncumsu), sonra "15 Aralık" (gri).
     Taksitse adın yanında küçük "2 taksit kaldı".
   - Hiç abonelik yoksa kart "Abonelik ekle" davetine döner (dokununca ekleme penceresi açılır).
   - Göz düğmesiyle tutarlar gizliyse "•••• ₺".
2. **Bildirimler** (uygulama kapalıyken de):
   - Ödemeden **3 gün önce**: "Netflix ödemesi 3 gün sonra" / "15 Aralık'ta ₺149,99 çekilecek."
   - **Ödeme günü**: "Netflix ödemesi bugün" / "₺149,99 harcamalarına eklendi."
   - Saat: günde bir kez, sabah ~10:00 (Android birkaç dakika kaydırabilir).
   - Bildirime dokununca uygulama açılır (ana sayfa).
   - Tutar gizli ayarı bildirimleri etkilemez (bildirim kilit ekranında görünebilir: gizliyken tutar yazılmaz).
3. **İzin**: Android 13+ için `POST_NOTIFICATIONS`. İlk abonelik kaydedildiğinde istenir. Reddedilirse
   liste ve otomatik harcama çalışmaya devam eder, sadece bildirim gelmez; tekrar tekrar sorulmaz.
4. **Yeni harcama kategorileri**: 🏠 Kira (RENT), 💳 Kredi ve taksit (LOAN), 🛡️ Sigorta (INSURANCE).
   Harcama formu, filtre çipleri, Analiz (halka + çubuklar), Asistan'ın kategori ayrıştırıcısı
   ("kiraya ne kadar ödedim") hepsi bunları tanır. Yeni renkler mevcut paletten ayırt edilebilir.
   Yeni abonelik simgeleri: 💳 Taksit/kredi, 🛡️ Sigorta.
5. **Taksit**: Abonelik eklerken isteğe bağlı "Kalan taksit sayısı" alanı (boş = süresiz, Netflix gibi).
   - Her otomatik harcamada kalan sayı 1 azalır. 0 olunca: yeni harcama eklenmez, yaklaşanlarda ve
     aylık toplamda görünmez, bildirimi gelmez; listede "Tamamlandı" yazar (kullanıcı silebilir).
   - **Benim kararım:** "Toplam/ödenen" yerine tek alan "kalan taksit". Neden: kullanıcı taksitin
     ortasındayken ekleyebilir ve uygulama geçmiş ayları geriye dönük eklemiyor; "kalan" sayısı tek
     bakışta doğru, iki alan karışıklık yaratırdı. Kartta "3/6" yerine "3 taksit kaldı" yazar.

## Kapsam dışı (şimdilik yok)
Yıllık abonelikler, bildirim saatini kullanıcının seçmesi, kaçırılan eski ayların geriye dönük eklenmesi.

## Kısıtlar
- Kullanıcının mevcut verisi kaybolmamalı: veritabanı sürüm 3 → 4 göçü (`remainingInstallments INTEGER`
  sütunu, boş = süresiz). Yıkıcı göç yok.
- Kategoriler veritabanına adıyla yazılıyor; yeni ad eklemek göç gerektirmez.
- Metinler `values/` (TR) ve `values-en/` (EN). Bağımlılıklar Version Catalog'dan.
- minSdk 26: bildirim kanalı (Android 8+) her zaman oluşturulur; izin isteği sadece 33+.

## Yaklaşımlar (arka planda günlük kontrol)
- **WorkManager günlük iş (seçildi):** telefon yeniden başlasa da devam eder, pil dostu, Android'in
  önerdiği yol. Saat tam garanti değil (birkaç dakika kayabilir) — bildirim için yeterli. Yeni bağımlılık:
  `androidx.work:work-runtime-ktx`.
- *AlarmManager tam saat alarmı:* dakika dakika doğru ama ek izin (`SCHEDULE_EXACT_ALARM`) ister, yeniden
  başlatmada elle kurulmalı; bu iş için gereksiz.
- Günlük iş aynı zamanda `chargeDue(bugün)` çalıştırır: uygulama hiç açılmasa da ödeme günü harcama eklenir
  (bugün yalnızca uygulama açılınca ekleniyor).
- Aynı gün iki kez bildirim gitmemesi için son çalıştığı gün DataStore'da tutulur.

## Ana parçalar (inşa edene kalan ayrıntılar hariç)
- `data/subscriptions/UpcomingPayments.kt` (saf Kotlin, birim testli): bugünden itibaren her aboneliğin
  sıradaki ödeme tarihi (ay kısa ise son gün), kalan gün, ilk 3; bildirim gereken olanlar (0 ve 3 gün).
- `Subscription.remainingInstallments: Int?` + `MIGRATION_3_4` + `chargeDue` güncellemesi.
- `notifications/` : kanal oluşturma, bildirim gönderme, `SubscriptionReminderWorker` (CoroutineWorker),
  uygulama açılışında `enqueueUniquePeriodicWork` (KEEP) ile 10:00'a hizalı günlük iş.
- `ui/home/`: Abonelikler kartı (stateless composable + HomeViewModel'e abonelik akışı).
- `ui/subscriptions/SubscriptionEditorDialog`: "Kalan taksit sayısı" alanı; ilk kayıtta izin isteği.
- `Category` enum + emoji/renk/string + soru ayrıştırıcı anahtar kelimeleri; `SubscriptionIcon` iki yeni simge.

## Doğrulama
Birim: yaklaşan tarih hesabı (ay sonu, yıl geçişi, bugün/yarın/3 gün), taksit azalması ve bitişi, yeni
kategorilerin soru ayrıştırıcıda tanınması. Cihaz: 3→4 göç testi, ana sayfa kartı (liste, boş hali, gizli
tutar). Emülatörde: kart görünümü, izin penceresi, işi elle tetikleyip bildirimin geldiğini görmek.
