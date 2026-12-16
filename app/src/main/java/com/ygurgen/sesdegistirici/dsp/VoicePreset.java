package com.ygurgen.sesdegistirici.dsp;

/**
 * Hazır profiller.
 * Kadın / Erkek sesleri: kişinin kendi perdesi ölçülür ve hedef perdeye (Hz) getirilir;
 * böylece zaten ince sesi olan biri "çocuk sesi"ne kaymaz. Tını kaydırması yetişkin
 * kadın-erkek farkı (~%9-19) aralığında tutuldu.
 * İnce / Kalın: kişinin kendi sesine göre hafif kaydırma.
 */
public enum VoicePreset {
    //            etiket          hedefHz perde  tını   bas   parlaklık
    KADIN_GENC("Genç Kadın",  new VoiceSettings(215f, 0f,  2f,   -2f,  2f)),
    KADIN("Doğal Kadın",      new VoiceSettings(195f, 0f,  2f,   -2f,  1f)),
    KADIN_OLGUN("Olgun Kadın",new VoiceSettings(178f, 0f,  1.5f, -1f,  0f)),
    KADIN_PES("Pes Kadın",    new VoiceSettings(162f, 0f,  1.5f,  0f, -1f)),

    ERKEK_GENC("Genç Erkek",  new VoiceSettings(130f, 0f, -1.5f,  1f,  0f)),
    ERKEK("Doğal Erkek",      new VoiceSettings(110f, 0f, -2f,    2f, -1f)),
    ERKEK_OLGUN("Olgun Erkek",new VoiceSettings(100f, 0f, -2.5f,  3f, -1f)),
    ERKEK_BAS("Bas Erkek",    new VoiceSettings(86f,  0f, -3f,    4f, -2f)),

    INCE("İnce",              new VoiceSettings(0f,   3f,  1f,   -1f,  1f)),
    KALIN("Kalın",            new VoiceSettings(0f,  -3f, -1.5f,  2f,  0f)),
    NORMAL("Normal",          new VoiceSettings(0f,   0f,  0f,    0f,  0f));

    public final String label;
    public final VoiceSettings settings;

    VoicePreset(String label, VoiceSettings settings) {
        this.label = label;
        this.settings = settings;
    }
}
