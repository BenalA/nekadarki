# Proyika — Kapsam ve Eksikler Kontrol Listesi

Bu tablo, `Proyika_Bilgiler.txt` içindeki proje notlarını uygulamadaki karşılıklarıyla eşleştirir.
Durum: ✅ yapıldı • 🟡 kısmen / basit sürüm • ❌ yok

| # | Konu | Durum | Uygulamada | Eksik / sonraki adım |
|---|------|-------|------------|----------------------|
| 1 | Telefon öncelikli sipariş, müşteri, operasyon, tahsilat | ✅ | Bugün, Siparişler, Müşteriler, Finans ekranları | Yönetim paneli (web/tablet geniş ekran) yok |
| 2 | Fotoğrafla hesaplama | 🟡 | Kamerayla Halı Ölçümü: referans kartı + 4 köşe işaretleme → homografiyle en/boy/alan, tür kullanıcı onayıyla, tarifeden fiyat | Köşe ve tür tespiti otomatik değil (yapay zekâ/görüntü işleme yok). Koltukta fotoğraftan kişi/oturum sayımı yok, model listeden seçiliyor |
| 3 | Halı pasaportu | ✅ | Her parçaya kod (HALI-024-01), QR etiket, yazdırma; teslim alma kaydı (saçak aşınması, yırtık, eski leke, not, fotoğraf); teslimatta tek tek tarama, eksik parça varken teslimat kapanmaz | Barkod yazıcı (Zebra vb.) entegrasyonu yok, Android yazdırma kullanılıyor |
| 4 | Saha: sesle sipariş, çakışma, gün planı, çevrimdışı | 🟡 | Sesle sipariş (Android ses tanıma + Türkçe kural tabanlı ayrıştırıcı, kaydetmeden önce onay), randevu çakışması ve önerilen saat, Akıllı Gün Planı, tüm veriler cihazda | **Sunucu eşitlemesi ve çakışma inceleme yok** (yerel değişiklik kaydı hazır). Yol süresi gerçek trafikle hesaplanmıyor (sabit 30 dk pay + Google Haritalar rotası) |
| 5 | Kalite kontrol | ✅ | Koltuk ön kontrolü (bakım etiketi, gizli alan testi, hasar fotoğrafı, uygunluk), kuruma takibi (geçen süre + personel kontrolü; süre tek başına onay değil), önce/sonra fotoğrafları, müşteriye gönderme ve tanıtım izni ayrı | — |
| 6 | Ev yerleşim hafızası | ✅ | Oda, yön, not, fotoğraf; minder eşleştirme (A1/S1...); teslimatta yerleşim kontrolü | Fotoğraf üzerinde işaretleme (ok/etiket çizme) yok |
| 7 | Günlük operasyon | ✅ | "Bugün Ne Yapmalıyım?", yarının teslimatları, onay bekleyenler, bugün alınacak ödeme; apartmandan toplu alım (her daire ayrı sipariş/hesap); müşteriye verilen sözler | — |
| 8 | Araç ve depo | ✅ | Araç yükleme kontrolü (rota parçaları, yanlış rota uyarısı), raf/askı konumu ve hareket geçmişi, bekleyen iş alarmı (ayarlanabilir süreler) | — |
| 9 | Fiyat ve onay | ✅ | Kalemli teklif, indirim, geçerlilik; onaylanan teklif siparişe dönüşür; maliyet altı fiyat uyarısı (gerekçeyle devam); ek işlem müşteri onayı (onaylanmadan toplama eklenmez) | Müşterinin onayı personel tarafından işaretleniyor (müşterinin kendisinin onaylayacağı web sayfası yok) |
| 10 | Teklif takibi | 🟡 | Bekleyen/onaylanan/reddedilen; isteğe bağlı hizmetler; hatırlatma kuralları (24 saat, 3 gün, en fazla 2, 09–18, durdurma koşulları) | **Otomatik gönderim yok**: zamanı gelince uygulama uyarır, tek dokunuşla WhatsApp/SMS açılır. Otomatik gönderim için sunucu + WhatsApp Business API gerekir |
| 11 | Finans | ✅ | Hizmet tutarı, tahsilat (kısmi ödeme, nakit/kart/havale), bakiye, giderler, iş başına doğrudan maliyet ve katkı (net kâr değil), son 7 gün grafiği, CSV rapor | Vergi/fatura (e-Arşiv) yok |
| 12 | Müşteri | 🟡 | Sipariş geçmişi, adresler, notlar; takip bağlantısı mesajı; hizmet sonrası memnuniyet ve fotoğraflı destek talebi | **Uygulama indirmeden açılan takip web sayfası yok** (bağlantı nekadarki.com/takip/… olarak üretiliyor, sayfa nekadarki.com reposunda yapılmalı). Uygulamadaki ekran yalnızca önizleme |
| 13 | Tekrar işlem | ✅ | İlk sipariş/parçaya bağlı yeniden yıkama; neden, fotoğraf, açıklama, sorumlu, ek maliyet, müşteriden alınacak; ilk sipariş korunur | — |
| 14 | Stok ve bakım | ✅ | Malzeme giriş/çıkışı, alt sınır uyarısı; makine durumu, bakım takvimi/geçmişi, arıza kaydı | Malzeme tüketimi siparişlerden otomatik düşmüyor |
| 15 | Ekipman hazırlığı | ✅ | Hizmet şablonundan işe özel liste, depo konumu, ortak makinenin kimde olduğu ve dönüş saati, alternatif cihaz ayırma, eksikler giderilmeden hazırlık tamamlanmaz | — |
| 16 | Vefa Kulübü | ✅ | Damga kartı (tamamlanan **ve** ödenen sipariş; iptal ve ücretsiz tekrar sayılmaz), ödül kuponu otomatik oluşur, eski müşteri indirimi, önceki siparişten kolay tekrar randevu | Müşterinin kendi uygulaması/sayfası yok; ekran personel tarafında |
| 17 | Hediye hizmet ve bakım cüzdanı | 🟡 | Hediye oluşturma, kapsam, 90 gün geçerlilik, ödeme durumu, hediye bağlantısı paylaşımı; yıllık paket hakları (toplam/kullanılan/kalan), haklar teslimden sonra düşer | **Online ödeme yok**, alıcının randevu talebi web sayfası yok |
| 18 | Evcil hayvan bilgisi | ✅ | Yeni siparişin ilk adımında var/yok/bilinmiyor; tür, sayı, tüy, durum, bölge, önceki müdahale; ekipman önerisi, satın alma listesi, müşteriye sorulacaklar; ürün/doz seçtirmez | — |
| 19 | Fason takip | ✅ | Fabrika bazında gönderilen/geri alınan/fabrikada m², sevkiyat (parça seçerek veya elle), fabrika/halı türüne göre fiyat listesi, yıkama bedeli, ödeme, kalan borç | — |
| 20 | Ek fikirler | 🟡 | Müşteri kaynağı alanı (reklam, tavsiye vb.) eklendi | Reklamdan tahsilata kaynak raporu ve telefon asistanı yok |

## Genel eksikler (öncelik sırasıyla öneri)

1. **Sunucu + çoklu kullanıcı eşitleme**: şu an her telefon kendi verisini tutuyor. Ekip kullanacaksa en kritik eksik bu.
2. **Müşteri web sayfaları** (nekadarki.com): sipariş takibi, teklif onayı ve isteğe bağlı hizmet seçimi, hediye randevusu, destek talebi.
3. **Giriş / roller**: yönetici, saha personeli, depo gibi yetkiler yok.
4. **Otomatik mesaj gönderimi** (WhatsApp Business API / SMS sağlayıcı).
5. **Yönetim paneli** (geniş ekran/web): tasarımdaki masaüstü panelleri.
6. Fotoğraftan otomatik köşe/tür tespiti, koltukta oturum sayımı.
7. Bildirimler (alarm ve hatırlatmalar için arka plan bildirimi), yedekleme/geri yükleme (şu an yedek dışa aktarılabiliyor, içe alma yok).
8. Mağaza yayını: imzalı sürüm (release keystore), uygulama ikonu/marka çalışması, gizlilik politikası.

## Doğrulama durumu

- `core` modülü: birim testleri (fiyat, bakiye, fason, hatırlatma, sesle sipariş, ölçüm, vefa, ekipman, alarm) geçiyor.
- `app` modülü derleniyor; debug APK üretiliyor.
- 49 ekran örnek veriyle Robolectric/Roborazzi ile çizilip tek tek incelendi (`./gradlew :app:recordRoborazziDebug`,
  çıktılar `app/build/outputs/roborazzi/`). Bulunan arayüz hataları düzeltildi.
- Gerçek cihazda kullanıcı testi henüz yapılmadı (kamera, ses tanıma, kod tarama, WhatsApp, yazdırma cihaz gerektirir).
