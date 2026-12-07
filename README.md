# MesAnime Android

[mes-anime](https://github.com/mesflit/mes-anime) katalog ve video depoları için yerel Android (Jetpack Compose + Media3 ExoPlayer) uygulaması.

## Özellikler

- **Canlı Katalog (`depolar.txt` + `mes.anime`)**: `mesflit/mes-anime` deposundaki `data/depolar.txt` listesini ve her animenin `mes.anime` manifestini paralel olarak yükler (çoklu depo birleştirme dahil).
- **Şifreli HLS Oynatma (AES-128)**: `index.m3u8` içindeki `enc.key` isteklerini bellekten `SHA-256(VIDEO_SECRET_KEY)[:16]` anahtarıyla karşılar; anahtar derleme sırasında `VIDEO_SECRET_KEY` ortam değişkeniyle verilebilir veya çalışma zamanında yayındaki `mes-anime` sayfasından otomatik alınır.
- **Çoklu Kalite & Altyazı**: `variants` (ör. 1080p + 480p) varsa otomatik adaptif akış (`Otomatik`) ve manuel çözünürlük seçimi, WebVTT altyazı seçimi (`Türkçe`, `İngilizce`, `Kapalı`) ve oynatma hızı (`0.5x–2x`).
- **Gelişmiş Oynatıcı Kontrolleri**: Çift dokunma ile ±10 sn sarma, tam ekran yatay mod, kaldığın yerden devam etme, 5 sn geri sayımlı otomatik sonraki bölüm.
- **İzleme Geçmişi & Web Uyumlu Aktarım (`MA1:`)**: Favoriler, "İzlemeye Devam Et", izlendi işareti, sezon sekmeleri, bölüm arama (liste/ızgara görünümü) ve `mes-anime` web sitesiyle birebir uyumlu `MA1:` aktarım kodu ile cihazlar arası yedekleme/içe aktarma.
- **Çevrimdışı İndirme 📥**: Bölümleri (veya tüm sezonu) seçilen kalitede indirip internetsiz izleme. Media3 DownloadManager + arka plan servisi ile bildirimde ilerleme, duraklat/devam/tekrar dene/sil, "yalnızca Wi-Fi" seçeneği ve kullanılan alan gösterimi. Şifreli HLS parçaları olduğu gibi saklanır; altyazılar da indirilir. Katalog yüklenemese bile indirilenler oynatılabilir.
- **Ayarlar**: Varsayılan altyazı/kalite/hız, çift dokunma sarma süresi (5–30 sn), otomatik sonraki bölüm geri sayımı, kaldığın yerden devam, vurgu rengi temaları, kart boyutu, "İzlemeye Devam Et" görünürlüğü; izleme geçmişi/favori/önbellek temizleme, video anahtarını yenileme, ayarları sıfırlama ve uygulamayı paylaşma.
- **Hakkında**: Sürüm bilgisi, izleme istatistikleri (izlenen bölüm, toplam süre, otaku seviyesi), bağlantılar ve açık kaynak kütüphaneler.
- **Gizli sürprizler 🥚**: Uygulamada 6 gizli sır var; bulduklarını Hakkında sayfasında görebilirsin. (İpucu: sabırlı ol ve logoyu sev.)

## Derleme ve Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

Çıktı APK: `app/build/outputs/apk/debug/app-debug.apk`
