# OpenBikeLauncher

Bisiklet için tasarlanmış, açık kaynak bir Android ana ekran (launcher) uygulaması. Gidona takılan bir telefonda, tek bakışta okunan büyük bir hız göstergesi, sürüş istatistikleri ve sürüşte en çok kullanılan uygulamalara kısayollar sunar. Ekranda az ama büyük öğe vardır; ayrıntılar ayrı ekranlarda durur.

Düz Java ile yazıldı: XML layout yok, Gradle yok, harici kütüphane yok.

## Özellikler

**Ana ekran**

- **GPS hız göstergesi** ve sürüş istatistikleri: **Yol**, **Süre**, **Ort** (ortalama hız), **Maks** (en yüksek hız). Hız uyarısı açıksa eşik aşılınca rakam kırmızıya döner.
- **Bilgi satırı**: **Rakım**, **Eğim**, **Tırmanış**, **Hava** (sıcaklık + yağış olasılığı) ve **Rüzgar**
  - Rakım, Android 14'ün `AltitudeConverter`'ı ile deniz seviyesine göre hesaplanır; olmazsa ham GPS yüksekliği kullanılır. Barometre varsa o kullanılır.
  - GPS gürültüsüne karşı kayan ortalama alınır. Eğim en az 40 m yolda hesaplanır. Tırmanış yalnızca 3 m ve üzeri yükselişleri sayar.
  - Hava durumu [Open-Meteo](https://open-meteo.com/)'dan gelir (API anahtarı gerekmez). 20 dakikada bir, yalnızca konum biliniyorsa yenilenir. Konum yaklaşık 1 km'ye yuvarlanarak gönderilir. Çevrimdışıyken son veri yaşıyla birlikte gösterilir.
  - Rüzgar sürüş yönüne göre gösterilir: dönen ok ve **KARŞIDAN / ARKADAN / SOLDAN / SAĞDAN**. Yön bilinmiyorsa pusula yönü gösterilir (ör. KD'DEN).
- **Sürüşü başlat / durdur** düğmesi:
  - Sayaçları arka planda, ekran kapalıyken ya da başka uygulama açıkken de tutar. Bunun için bir ön plan servisi çalışır ve "Sürüş: 12,3 km · 0:42 · ↑120 m" bildirimi görünür.
  - Aynı anda [OpenTracks](https://github.com/OpenTracksApp/OpenTracks) kaydını başlatır ve durdurur. Bunun için OpenTracks › Ayarlar › **Public API** açık olmalı.
  - Telefon ya da uygulama yeniden başlasa da sürüş kaldığı yerden devam eder.
- **Müzik**: sürüş düğmesinin yanında ⏮ ⏯ ⏭ düğmeleri var. O anda hangi uygulama çalıyorsa (VLC, NewPipe, Spotify…) onu kontrol eder. Üstünde çalan **şarkının adı ve sanatçısı** görünür; bunun için bildirim erişimi izni gerekir.
- **Gün batımı uyarısı**: gün batımına bir saatten az kalınca "Gün batımına 40 dk", hava kararınca "Hava karardı · ışıklarını aç".
- Kısayollar (yalnızca ikon; uzun basınca adı görünür):
  - [OsmAnd](https://osmand.net/)
  - [OpenTracks](https://github.com/OpenTracksApp/OpenTracks)
  - [Breezy Weather](https://github.com/breezy-weather/breezy-weather)
  - [GPSTest](https://github.com/barbeau/gpstest)
  - [VLC](https://www.videolan.org/vlc/)
  - Kamera
  - [BRouter](https://github.com/abrensch/brouter) uygulama çekmecesinden açılır.
- Alt satır: **Kilit**, **SOS**, **Ayarlar**, **Uygulamalar**
  - **Dokunma kilidi**: şeffaf bir katman tüm dokunuşları yutar, hız ve sayaçlar görünmeye devam eder. Kilit rozetine 2 saniye basılı tutunca açılır.
  - **SOS**: uzun basınca 5 saniyelik geri sayım başlar ve büyük bir **İPTAL** düğmesi çıkar. İptal edilmezse kayıtlı numaraya konumla birlikte (OpenStreetMap bağlantısı) SMS gider. SIM kart yoksa açık bir uyarı çıkar ve 112 çeviricisi önerilir.
- **Dikey ve yatay** yerleşim, **Aydınlık / Koyu / Oto tema** (otomatik modda gün doğumu ve batımına göre).

**Diğer ekranlar**

- **Sürüş geçmişi** (istatistik satırına dokun):
  - son 7 günün çubuk grafiği
  - haftalık toplam (km, sürüş sayısı, süre, tırmanış)
  - tüm sürüşlerin listesi; uzun basınca silinir
  - Her Başlat–Durdur bir kayıttır. 50 m ya da 30 saniyeden kısa sürüşler kaydedilmez.
- **Ayarlar**: tema, ekran yönü, ekranı açık tut, hız uyarısı (açık/kapalı, eşik km/h), SOS numarası, hava durumu açık/kapalı, şarkı adı izni.
- **Uygulama çekmecesi**: kurulu tüm uygulamalar.

Gereksinimler: Android 10 (API 29) ve üzeri. Rakım dönüşümü Android 14 ister; daha eski sürümlerde ham GPS yüksekliği kullanılır. Eski ve düşük donanımlı telefonlarda da (ör. 2 GB RAM, 32-bit) çalışacak şekilde hafif tutuldu.

### İzinler

| İzin | Ne için |
| --- | --- |
| Konum | hız, sayaçlar, rakım, hava durumu, SOS konumu |
| Ön plan servisi (konum), bildirim | sürüş sırasında arka planda sayma ve sürüş bildirimi |
| İnternet | hava durumu (Open-Meteo) |
| SMS gönderme | yalnızca SOS |
| Bildirim erişimi (isteğe bağlı) | şarkı adı; bildirimler okunmaz, yalnızca medya oturumları |

## Derleme

Gradle gerekmez:

```bash
./build.sh
```

Çıktı: `out/bisiklet-launcher.apk`

Gerekenler:

- JDK 17
- `/opt/android-sdk` altında (ya da `ANDROID_HOME` ile gösterilen yerde) Android SDK:
  - `build-tools/37.0.0`
  - `platforms/android-37.0`

Ortam değişkenleri (hepsi isteğe bağlı):

| Değişken | Varsayılan | Anlamı |
| --- | --- | --- |
| `VC` | 100 + git commit sayısı | sürüm kodu (`versionCode`) |
| `KEYSTORE` | `key.jks` | imza anahtarı dosyası; yoksa yenisi üretilir |
| `KEYSTORE_PASS` | `android` | anahtar deposu parolası |
| `KEY_ALIAS` | `bisiklet` | anahtar adı |
| `KEY_PASS` | `KEYSTORE_PASS` | anahtar parolası |

Anahtar depoya eklenmez (`.gitignore`). Daha önce kurulmuş bir APK'nın üstüne güncelleme kurabilmek için aynı anahtarı saklayın; anahtar değişirse önce eski uygulamayı kaldırmanız gerekir.

### Otomatik sürüm (GitHub Actions)

`v` ile başlayan bir etiket gönderildiğinde (ör. `v1.0`) [`.github/workflows/release.yml`](.github/workflows/release.yml) şunları yapar:

1. APK'yı derler.
2. APK'yı `OpenBikeLauncher-v1.0.apk` adıyla GitHub Release'e ekler.

İmza:

- Depo ayarlarında `KEYSTORE_B64` secret'ı (`key.jks` dosyasının base64 hali) varsa, APK onunla imzalanır ve telefondaki kurulumun üstüne güncelleme olarak kurulabilir.
- Secret yoksa CI geçici bir anahtar üretir. Bu APK çalışır ama mevcut kurulumun üstüne kurulamaz.

## Kurulum

```bash
adb install -r out/bisiklet-launcher.apk
```

Varsayılan ana ekran uygulaması yapmak için:

```bash
adb shell cmd package set-home-activity tr.bisiklet.launcher/.MainActivity
```

Konum, bildirim ve SMS izinleri ilk kullanımda istenir. adb ile de verebilirsiniz:

```bash
adb shell pm grant tr.bisiklet.launcher android.permission.ACCESS_FINE_LOCATION
```

```bash
adb shell pm grant tr.bisiklet.launcher android.permission.POST_NOTIFICATIONS
```

Şarkı adı için bildirim erişimi:

```bash
adb shell cmd notification allow_listener tr.bisiklet.launcher/tr.bisiklet.launcher.MediaListener
```

### Test bayrakları

`/sdcard/Android/data/tr.bisiklet.launcher/files/debug` dosyasına yazılan satırlar test davranışlarını açar. Bu klasöre başka uygulamalar yazamaz.

- `sos-dry-run`: SOS, SIM kontrolünü atlar, SMS göndermez, mesajı log'a yazar (`adb logcat -s BisikletSOS`)
- `history-demo`: geçmiş ekranında kaydedilmeyen örnek sürüşler gösterir

```bash
adb shell "echo sos-dry-run > /sdcard/Android/data/tr.bisiklet.launcher/files/debug"
```

---

## English summary

OpenBikeLauncher is a lightweight, open-source Android home-screen app for a phone mounted on a bicycle. Features:

- a large GPS speedometer with trip stats (distance, time, average and max speed) and an optional speed alert beep
- an info row with altitude (MSL via Android 14's `AltitudeConverter`, smoothed), slope, total climb, temperature with rain chance, and wind relative to your riding direction, from Open-Meteo with no key; results are cached and shown with their age when offline
- a start/stop ride button that keeps counting in a foreground service and starts/stops OpenTracks recording via its Public API
- a ride history screen with a 7-day bar chart, weekly totals and a ride list
- media buttons that control whichever app is playing, plus the current song title (needs notification access)
- a touch lock that unlocks by holding the lock icon for 2 seconds
- an SOS button: long press starts a 5-second countdown with a big Cancel button, then sends an SMS with an OpenStreetMap link to a saved number, after checking the SIM
- a sunset warning, automatic light/dark theme, portrait and landscape layouts, shortcuts to OsmAnd, OpenTracks, Breezy Weather, GPSTest, VLC and the camera, a settings screen, and an app drawer

It is plain Java built with `./build.sh` (aapt2, javac, d8, apksigner), with no Gradle. It needs JDK 17 and an Android SDK with build-tools 37.0.0 and platforms/android-37.0. Pushing a `v*` tag builds the APK and attaches it to a GitHub Release. Install with `adb install -r out/bisiklet-launcher.apk`.

## Lisans / License

[GPL-3.0](LICENSE)
