# Ses Değiştirici

Sesi **Kadın**, **Erkek**, **İnce** veya **Kalın** yapan Android uygulaması.

## Modlar
- **Kayıt**: Mikrofonla kaydet, profili seç, dinle, kaydet ya da paylaş.
- **Canlı**: Konuşurken sesin anında değişir (kulaklık önerilir). Durdurunca oturum kaydedilebilir.
- **Dosya**: Telefondaki ses veya video dosyasını seç; sesi değiştirilmiş hâli WAV olarak çıkar.

Ton ince ayarı: -12 ile +12 yarım ton arası.
Kaydedilen dosyalar: `Müzik/SesDegistirici/`

## İndir
[Releases](../../releases/latest) → `SesDegistirici.apk`

## Teknik
- Java, harici ses kütüphanesi yok
- Kayıt/dosya: WSOLA + kübik yeniden örnekleme (süre korunur)
- Canlı: çift kafalı granüler ton kaydırıcı (~40 ms gecikme)
- APK her `main` push'unda GitHub Actions ile derlenir
