package com.ygurgen.sesdegistirici.dsp;

/** Kullanıcının ayarlayabildiği ses parametreleri. */
public final class VoiceSettings {
    public static final float PITCH_MIN = -12f, PITCH_MAX = 12f;     // yarım ton
    public static final float FORMANT_MIN = -6f, FORMANT_MAX = 6f;   // yarım ton (tını)
    public static final float EQ_MIN = -12f, EQ_MAX = 12f;           // dB

    /**
     * Hedef perde (Hz). 0 değilse kişinin kendi sesi ölçülür ve ses bu perdeye getirilir;
     * {@link #pitch} bu hedefin üstüne ince ayar olarak eklenir.
     */
    public final float targetHz;
    /** Perde (yarım ton): hedef yoksa doğrudan kaydırma, hedef varsa ince ayar. */
    public final float pitch;
    /** Tını / gırtlak boyu (yarım ton): + kadınsı, − erkeksi. */
    public final float formant;
    /** Bas (dB). */
    public final float bass;
    /** Parlaklık / tiz (dB). */
    public final float bright;

    public VoiceSettings(float targetHz, float pitch, float formant, float bass, float bright) {
        this.targetHz = Math.max(0f, targetHz);
        this.pitch = clamp(pitch, PITCH_MIN, PITCH_MAX);
        this.formant = clamp(formant, FORMANT_MIN, FORMANT_MAX);
        this.bass = clamp(bass, EQ_MIN, EQ_MAX);
        this.bright = clamp(bright, EQ_MIN, EQ_MAX);
    }

    public VoiceSettings withPitch(float v) { return new VoiceSettings(targetHz, v, formant, bass, bright); }
    public VoiceSettings withFormant(float v) { return new VoiceSettings(targetHz, pitch, v, bass, bright); }
    public VoiceSettings withBass(float v) { return new VoiceSettings(targetHz, pitch, formant, v, bright); }
    public VoiceSettings withBright(float v) { return new VoiceSettings(targetHz, pitch, formant, bass, v); }

    public boolean isAuto() { return targetHz > 0f; }

    /** Hedef perdeye ulaşmak için gereken toplam kaydırma (yarım ton). f0 ≤ 0 ise yalnızca ince ayar. */
    public float totalSemitones(float userF0) {
        float s = pitch;
        if (isAuto() && userF0 > 0f) {
            float auto = (float) (12.0 * Math.log(targetHz / userF0) / Math.log(2));
            s += clamp(auto, -10f, 10f);
        }
        return clamp(s, -14f, 14f);
    }

    public float formantRatio() { return (float) Math.pow(2, formant / 12.0); }

    public static float ratio(float semitones) { return (float) Math.pow(2, semitones / 12.0); }

    public boolean sameAs(VoiceSettings o) {
        return o != null && Math.abs(targetHz - o.targetHz) < 0.5f
                && Math.abs(pitch - o.pitch) < 0.01f && Math.abs(formant - o.formant) < 0.01f
                && Math.abs(bass - o.bass) < 0.01f && Math.abs(bright - o.bright) < 0.01f;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
