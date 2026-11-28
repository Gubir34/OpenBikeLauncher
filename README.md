# OpenBikeLauncher

Bisiklet için tasarlanmış, açık kaynak bir Android ana ekran (launcher) uygulaması. Gidona takılan bir telefonda, büyük ve tek bakışta okunan bir hız göstergesi ile sürüşte en çok kullanılan uygulamalara büyük kısayollar sunar.

Düz Java ile yazıldı: XML layout yok, Gradle yok, harici kütüphane yok.

## Özellikler

- **GPS hız göstergesi** ve sürüş istatistikleri: **Yol**, **Süre**, **Ort** (ortalama hız), **Maks** (en yüksek hız)
- **Aydınlık / Koyu / Oto tema**: otomatik modda gün doğumu ve gün batımına göre tema değişir
- **Dikey ve yatay** yerleşim
- Büyük kısayollar:
  - Harita: [OsmAnd](https://osmand.net/)
  - Kayıt: [OpenTracks](https://github.com/OpenTracksApp/OpenTracks)
  - Hava: [Breezy Weather](https://github.com/breezy-weather/breezy-weather)
  - GPS: [GPSTest](https://github.com/barbeau/gpstest)
  - [BRouter](https://github.com/abrensch/brouter)
  - Kamera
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

İlk açılışta konum izni istenir; hız ve istatistikler için gereklidir.

---

## English summary

OpenBikeLauncher is a lightweight, open-source Android home-screen app for a phone mounted on a bicycle. It shows a large GPS speedometer with trip stats (distance, time, average and max speed), switches between light and dark themes automatically at sunrise and sunset, supports portrait and landscape, and gives big shortcuts to OsmAnd, OpenTracks, Breezy Weather, GPSTest, BRouter and the camera, plus a keep-screen-on toggle and an app drawer. It is plain Java built with `./build.sh` (aapt2, javac, d8, apksigner): no Gradle needed. It needs JDK 17 and an Android SDK with build-tools 37.0.0 and platforms/android-37.0. Install with `adb install -r out/bisiklet-launcher.apk`.

## Lisans / License

[GPL-3.0](LICENSE)
