package com.ygurgen.sesdegistirici.dsp;

/**
 * Hazır profiller.
 * Kadın / Erkek: kişinin kendi perdesi ölçülür ve yetişkin kadın (~200 Hz) / erkek (~110 Hz)
 * perdesine getirilir; böylece zaten ince sesi olan biri "çocuk sesi"ne kaymaz.
 * Tını kaydırması yetişkin kadın-erkek farkı kadar (~%12) tutuldu; fazlası çocuk tınısı verir.
 * İnce / Kalın: kişinin kendi sesine göre hafif kaydırma.
 */
public enum VoicePreset {
    NORMAL("Normal", new VoiceSettings(0f, 0f, 0f, 0f, 0f)),
    KADIN("Kadın", new VoiceSettings(195f, 0f, 2f, -2f, 1f)),
    ERKEK("Erkek", new VoiceSettings(110f, 0f, -2f, 2f, -1f)),
    INCE("İnce", new VoiceSettings(0f, 3f, 1f, -1f, 1f)),
    KALIN("Kalın", new VoiceSettings(0f, -3f, -1.5f, 2f, 0f));

    public final String label;
    public final VoiceSettings settings;

    VoicePreset(String label, VoiceSettings settings) {
        this.label = label;
        this.settings = settings;
    }
}
