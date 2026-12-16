# Ses Değiştirici

Sesi **Kadın**, **Erkek**, **İnce** veya **Kalın** yapan Android uygulaması.

## Modlar
- **Kayıt**: Mikrofonla kaydet, profili seç, dinle, kaydet ya da paylaş.
- **Canlı**: Konuşurken sesin anında değişir (kulaklık önerilir). Durdurunca oturum kaydedilebilir.
- **Dosya**: Telefondaki ses veya video dosyasını seç; sesi değiştirilmiş hâli WAV olarak çıkar.

## Ayarlar
| Ayar | Aralık | Ne yapar |
|---|---|---|
| Ses perdesi (ton) | -12 / +12 yarım ton | Kadın/Erkek'te otomatik hedefin üstüne ince ayar, diğerlerinde doğrudan kaydırma |
| Tını / gırtlak | -6 / +6 yarım ton | Gırtlak boyu hissi: kadınsı ↔ erkeksi tını |
| Bas | -12 / +12 dB | Alt frekans gövdesi |
| Parlaklık | -12 / +12 dB | Netlik / boğukluk |

Profiller:
- **Kadın**: sesin perdesi ölçülür ve ~195 Hz'e getirilir; tını +2, bas -2, parlaklık +1
- **Erkek**: ~110 Hz'e getirilir; tını -2, bas +2, parlaklık -1
- **İnce**: +3 yarım ton, tını +1 • **Kalın**: -3 yarım ton, tını -1.5

Otomatik hedef sayesinde zaten ince sesi olan biri Kadın profilinde çocuk sesine kaymaz.
Kaydedilen dosyalar: `Müzik/SesDegistirici/`

## İndir
[Releases](../../releases/latest) → `SesDegistirici.apk`

## Teknik
- Java, harici ses kütüphanesi yok
- TD-PSOLA (YIN perde takibi): perde ve tını birbirinden bağımsız, süre korunur
- Aynı motor canlı (~57 ms gecikme) ve kayıt/dosya modunda çalışır
- APK her `main` push'unda GitHub Actions ile derlenir
