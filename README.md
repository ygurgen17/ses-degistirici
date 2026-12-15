# Ses Değiştirici

Sesi **Kadın**, **Erkek**, **İnce** veya **Kalın** yapan Android uygulaması.

## Modlar
- **Kayıt**: Mikrofonla kaydet, profili seç, dinle, kaydet ya da paylaş.
- **Canlı**: Konuşurken sesin anında değişir (kulaklık önerilir). Durdurunca oturum kaydedilebilir.
- **Dosya**: Telefondaki ses veya video dosyasını seç; sesi değiştirilmiş hâli WAV olarak çıkar.

## Ayarlar
| Ayar | Aralık | Ne yapar |
|---|---|---|
| Ses perdesi (ton) | -12 / +12 yarım ton | Sesin ne kadar ince/kalın *notada* olduğu |
| Tını / gırtlak | -6 / +6 yarım ton | Gırtlak boyu hissi: kadınsı ↔ erkeksi tını |
| Bas | -12 / +12 dB | Alt frekans gövdesi |
| Parlaklık | -12 / +12 dB | Netlik / boğukluk |

Profiller (perde, tını, bas, parlaklık): Kadın (+7, +3, -4, +3) • Erkek (-6, -3, +3, -2) • İnce (+4, +1.5, -2, +2) • Kalın (-4, -2, +4, -1)
Kaydedilen dosyalar: `Müzik/SesDegistirici/`

## İndir
[Releases](../../releases/latest) → `SesDegistirici.apk`

## Teknik
- Java, harici ses kütüphanesi yok
- TD-PSOLA (YIN perde takibi): perde ve tını birbirinden bağımsız, süre korunur
- Aynı motor canlı (~57 ms gecikme) ve kayıt/dosya modunda çalışır
- APK her `main` push'unda GitHub Actions ile derlenir
