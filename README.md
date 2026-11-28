# OpenBikeLauncher

Bisiklet için tasarlanmış, açık kaynak bir Android ana ekran (launcher) uygulaması. Gidona takılan bir telefonda, büyük ve tek bakışta okunan bir hız göstergesi ile sürüşte en çok kullanılan uygulamalara büyük kısayollar sunar.

Düz Java ile yazıldı: XML layout yok, Gradle yok, harici kütüphane yok.

## Özellikler

- **GPS hız göstergesi** ve sürüş istatistikleri: **Yol**, **Süre**, **Ort** (ortalama hız), **Maks** (en yüksek hız)
- **Sürüşü başlat / durdur** düğmesi:
  - Sayaçları arka planda, ekran kapalıyken ya da başka uygulama açıkken de tutar (ön plan servisi, "Sürüş: 12,3 km · 0:42" bildirimi)
  - Aynı anda [OpenTracks](https://github.com/OpenTracksApp/OpenTracks) kaydını başlatır ve durdurur. Bunun için OpenTracks › Ayarlar › **Public API** açık olmalı.
  - Sürüş telefon ya da uygulama yeniden başlasa da kaldığı yerden sürer.
- **Müzik kontrolleri**: sürüş düğmesinin yanında büyük ⏮ ⏯ ⏭ düğmeleri. Medya oturumu olan hangi uygulama çalıyorsa (VLC, NewPipe, Spotify…) onu kontrol eder, izin gerekmez.
- **Gün batımı uyarısı**: gün batımına bir saatten az kalınca "Gün batımına 40 dk", hava kararınca "Hava karardı · ışıklarını aç"
- **Aydınlık / Koyu / Oto tema**: otomatik modda gün doğumu ve gün batımına göre tema değişir
- **Dikey ve yatay** yerleşim
- Büyük kısayollar:
  - Harita: [OsmAnd](https://osmand.net/)
  - Kayıt: [OpenTracks](https://github.com/OpenTracksApp/OpenTracks)
  - Hava: [Breezy Weather](https://github.com/breezy-weather/breezy-weather)
  - GPS: [GPSTest](https://github.com/barbeau/gpstest)
  - Müzik: [VLC](https://www.videolan.org/vlc/)
  - Kamera
  - ([BRouter](https://github.com/abrensch/brouter) uygulama çekmecesinden açılır)
- **Ekranı açık tut** anahtarı
- Tüm uygulamaların listelendiği **uygulama çekmecesi**

Gereksinimler: Android 10 (API 29) ve üzeri. Eski ve düşük donanımlı telefonlarda da (ör. 2 GB RAM, 32-bit) çalışacak şekilde hafif tutuldu.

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

Sürüm kodu `VC` ortam değişkeninden alınır (varsayılan 1). Telefondaki sürümün üstüne kurmak için daha büyük bir değer verin:

```bash
VC=7 ./build.sh
```

`key.jks` imza anahtarı yoksa `build.sh` yeni bir tane üretir. Anahtar depoya eklenmez (`.gitignore`). Daha önce kurulmuş bir APK'nın üstüne güncelleme kurabilmek için aynı anahtarı saklayın; anahtar değişirse önce eski uygulamayı kaldırmanız gerekir.

## Kurulum

```bash
adb install -r out/bisiklet-launcher.apk
```

Varsayılan ana ekran uygulaması yapmak için:

```bash
adb shell cmd package set-home-activity tr.bisiklet.launcher/.MainActivity
```

İlk açılışta konum izni istenir; hız ve istatistikler için gereklidir. Sürüş bildirimi için ilk sürüşte bildirim izni de istenir. İzinleri adb ile de verebilirsiniz:

```bash
adb shell pm grant tr.bisiklet.launcher android.permission.ACCESS_FINE_LOCATION
```

```bash
adb shell pm grant tr.bisiklet.launcher android.permission.POST_NOTIFICATIONS
```

---

## English summary

OpenBikeLauncher is a lightweight, open-source Android home-screen app for a phone mounted on a bicycle. It shows a large GPS speedometer with trip stats (distance, time, average and max speed), has a start/stop ride button that keeps counting in a foreground service and starts/stops OpenTracks recording via its Public API, has big previous/play-pause/next media buttons that control whichever app is playing, warns before sunset and reminds you to turn on your lights after dark, switches between light and dark themes automatically at sunrise and sunset, supports portrait and landscape, and gives big shortcuts to OsmAnd, OpenTracks, Breezy Weather, GPSTest, VLC and the camera, plus a keep-screen-on toggle and an app drawer. It is plain Java built with `./build.sh` (aapt2, javac, d8, apksigner): no Gradle needed. It needs JDK 17 and an Android SDK with build-tools 37.0.0 and platforms/android-37.0. Install with `adb install -r out/bisiklet-launcher.apk`.

## Lisans / License

[GPL-3.0](LICENSE)
