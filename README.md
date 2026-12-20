# Proyika — Halı ve Koltuk Yıkama Yönetimi (Android)

Halı ve koltuk yıkama işletmeleri için telefon öncelikli uygulama. Sipariş, müşteri, operasyon ve tahsilat yönetimini kapsar.
Tasarım referansları `docs/tasarim/`, proje bilgileri `docs/Proyika_Bilgiler.txt` içindedir.
Dokümandaki maddelerin hangisinin yapıldığı, hangisinin eksik olduğu `docs/KAPSAM.md` dosyasında listelenir.

## Proje yapısı

```
core/   Saf Kotlin iş mantığı (Android'e bağımlı değil, birim testli)
        Models.kt          Veri modeli (müşteri, sipariş, parça/halı pasaportu, teklif, fason, stok...)
        Pricing.kt         Kalem/sipariş/teklif fiyatı, maliyet altı uyarısı, katkı hesabı
        Ledger.kt          Tahsilat, bakiye, dönem özeti, CSV rapor
        Operations.kt      Gün planı, randevu çakışması, teslimat/araç doğrulama, alarmlar, ekipman hazırlığı
        Followup.kt        Teklif hatırlatma kuralları, Vefa Kulübü, bakım cüzdanı
        Fason.kt           Fabrika hesabı (gönderilen/geri alınan/fabrikada m², borç)
        VoiceOrderParser.kt  Sesle sipariş metninden taslak çıkarma
        Measurement.kt     Referans kartıyla fotoğraftan ölçü (homografi)
        Actions.kt         Tüm veri değişiklikleri + çevrimdışı değişiklik kaydı
        SampleData.kt      Tasarımdaki örneklere benzeyen başlangıç verisi
app/    Android uygulaması (Kotlin + Jetpack Compose, Material 3)
        data/Store.kt      Çevrimdışı yerel depo (JSON), fotoğraf kaydı
        data/Device.kt     Arama, WhatsApp/SMS, harita/rota, QR etiket, yazdırma, kod tarama
        ui/screens/*       Ekranlar
```

## Derleme

Gereksinimler: JDK 17+ ve Android SDK (Android Studio ile gelir).

```bash
./gradlew :core:test           # iş mantığı testleri
./gradlew :app:assembleDebug   # APK: app/build/outputs/apk/debug/
```

Android SDK olmayan bir ortamda yalnızca iş mantığı derlenip test edilebilir:

```bash
./gradlew -Pproyika.coreOnly :core:test
```

Her push'ta GitHub Actions (`.github/workflows/android.yml`) testleri çalıştırır, debug APK'yı derler ve **proyika-debug-apk** adıyla indirilebilir dosya olarak yükler.

## Teknik notlar

- minSdk 26, targetSdk 35, Kotlin 2.1, Compose BOM 2024.12.
- Veriler telefonda `files/proyika.json` içinde saklanır. Her değişiklik "senkron bekliyor" olarak işaretlenir; sunucu eşitlemesi henüz yok (bkz. KAPSAM.md).
- Kod tarama için Google Play Hizmetleri kod tarayıcısı kullanılır (kamera izni gerekmez). Etiketler QR olarak üretilip Android yazdırma servisiyle basılır.
- Ekranlardaki isimler, tutarlar, tarihler ve fiyatlar örnektir.
