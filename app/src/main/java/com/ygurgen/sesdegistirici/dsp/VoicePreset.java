package com.ygurgen.sesdegistirici.dsp;

/**
 * Hazır profiller. Değerler insan sesi aralığında tutuldu:
 * cinsiyet değişimi = perde + tını (formant) birlikte; yalnızca perde kaydırmak
 * "inceltilmiş erkek / kalınlaştırılmış kadın" etkisi verir.
 */
public enum VoicePreset {
    NORMAL("Normal", new VoiceSettings(0f, 0f, 0f, 0f)),
    KADIN("Kadın", new VoiceSettings(7f, 3f, -4f, 3f)),
    ERKEK("Erkek", new VoiceSettings(-6f, -3f, 3f, -2f)),
    INCE("İnce", new VoiceSettings(4f, 1.5f, -2f, 2f)),
    KALIN("Kalın", new VoiceSettings(-4f, -2f, 4f, -1f));

    public final String label;
    public final VoiceSettings settings;

    VoicePreset(String label, VoiceSettings settings) {
        this.label = label;
        this.settings = settings;
    }
}
