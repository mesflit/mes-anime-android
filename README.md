# MesAnime Android

[mes-anime](https://github.com/mesflit/mes-anime) katalog ve video depoları için yerel Android (Jetpack Compose + Media3 ExoPlayer) uygulaması.

## Özellikler

- **Canlı Katalog (`depolar.txt` + `mes.anime`)**: `mesflit/mes-anime` deposundaki `data/depolar.txt` listesini ve her animenin `mes.anime` manifestini paralel olarak yükler (çoklu depo birleştirme dahil).
- **Günlük şifre 🔒**: Uygulama, web sitesiyle aynı günün şifresini sorar (her gün 00:00'da, Türkiye saatiyle değişir; `python3 mes.py sifre`). Video anahtarı APK'ya gömülmez: yayındaki sitede günün şifresiyle kilitli durur (PBKDF2-SHA256 + AES-256-GCM) ve uygulama onu şifreyle açar. Doğru şifreden sonra o günün kilit anahtarı (şifrenin kendisi değil) cihazda saklanır, gün dönünce silinir. Ayarlar → "Kilitle" oturumu hemen kapatır. İndirilen bölümler şifre olmadan da çevrimdışı oynar.
- **Şifreli HLS Oynatma (AES-128)**: `index.m3u8` içindeki `enc.key` isteklerini bellekten `SHA-256(VIDEO_SECRET_KEY)[:16]` anahtarıyla karşılar.
- **Çoklu Kalite & Altyazı**: `variants` (ör. 1080p + 480p) varsa otomatik adaptif akış (`Otomatik`) ve manuel çözünürlük seçimi, WebVTT altyazı seçimi (`Türkçe`, `İngilizce`, `Kapalı`) ve oynatma hızı (`0.5x–2x`).
- **Gelişmiş Oynatıcı Kontrolleri**: Çift dokunma ile ±10 sn sarma, tam ekran yatay mod, kaldığın yerden devam etme, 5 sn geri sayımlı otomatik sonraki bölüm.
- **İzleme Geçmişi & Web Uyumlu Aktarım (`MA1:`)**: Favoriler, "İzlemeye Devam Et", izlendi işareti, sezon sekmeleri, bölüm arama (liste/ızgara görünümü) ve `mes-anime` web sitesiyle birebir uyumlu `MA1:` aktarım kodu ile cihazlar arası yedekleme/içe aktarma.
- **Çevrimdışı İndirme 📥**: Bölümleri (veya tüm sezonu) seçilen kalitede indirip internetsiz izleme. Media3 DownloadManager + arka plan servisi ile bildirimde ilerleme, duraklat/devam/tekrar dene/sil, "yalnızca Wi-Fi" seçeneği ve kullanılan alan gösterimi. Şifreli HLS parçaları olduğu gibi saklanır; altyazılar da indirilir. Katalog yüklenemese bile indirilenler oynatılabilir.
- **Bölüm Yorumları 💬**: İzleme ekranındaki "Yorumlar" düğmesi, web sitesiyle ortak Giscus (GitHub Discussions) yorumlarını açar. Yorum yazmak için GitHub hesabıyla giriş yapılır; aynı bölüme sitede ve uygulamada yazılan yorumlar birlikte görünür.
- **Ayarlar**: Varsayılan altyazı/kalite/hız, çift dokunma sarma süresi (5–30 sn), otomatik sonraki bölüm geri sayımı, kaldığın yerden devam, vurgu rengi temaları, kart boyutu, "İzlemeye Devam Et" görünürlüğü; izleme geçmişi/favori/önbellek temizleme, video anahtarını yenileme, kilitleme, ayarları sıfırlama ve uygulamayı paylaşma.
- **Hakkında**: Sürüm bilgisi, izleme istatistikleri (izlenen bölüm, toplam süre, otaku seviyesi), bağlantılar ve açık kaynak kütüphaneler.
- **Gizli sürprizler 🥚**: Uygulamada 6 gizli sır var; bulduklarını Hakkında sayfasında görebilirsin. (İpucu: sabırlı ol ve logoyu sev.)

## Derleme ve Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

Çıktı APK: `app/build/outputs/apk/debug/app-debug.apk`

## İmzalı Sürüm (Release)

`v*` etiketi (ör. `v1.4.0`) gönderildiğinde `Signed Release APK` iş akışı testleri çalıştırır, imzalı `app-release.apk` üretir ve GitHub Releases'e `mes-anime-v1.4.0.apk` olarak yükler.

Bir kerelik kurulum:

```bash
keytool -genkeypair -v -keystore mes-anime-release.jks -alias mesanime \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 mes-anime-release.jks > keystore.b64   # macOS: base64 -i mes-anime-release.jks
```

Depo ayarlarında **Settings → Secrets and variables → Actions** altına ekle:

| Secret | Değer |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | `keystore.b64` içeriği |
| `RELEASE_KEYSTORE_PASSWORD` | keystore şifresi |
| `RELEASE_KEY_ALIAS` | `mesanime` |
| `RELEASE_KEY_PASSWORD` | anahtar şifresi |

`.jks` dosyasını ve şifreleri güvenli bir yerde yedekle: anahtar kaybolursa sonraki sürümler mevcut kurulumun üzerine yüklenemez. Sürüm çıkarmak için:

```bash
git tag v1.4.0 && git push origin v1.4.0
```

Not: Debug APK farklı bir anahtarla imzalandığı için imzalı sürüme geçerken uygulamayı bir kez kaldırıp yeniden kurmak gerekir. İzleme geçmişini önce `MA1:` aktarım koduyla yedekle.
