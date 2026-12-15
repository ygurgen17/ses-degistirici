package com.ygurgen.sesdegistirici.dsp;

/** Kullanıcının ayarlayabildiği ses parametreleri. */
public final class VoiceSettings {
    public static final float PITCH_MIN = -12f, PITCH_MAX = 12f;     // yarım ton
    public static final float FORMANT_MIN = -6f, FORMANT_MAX = 6f;   // yarım ton (tını)
    public static final float EQ_MIN = -12f, EQ_MAX = 12f;           // dB

    /** Ses perdesi (yarım ton): + ince, − kalın. */
    public final float pitch;
    /** Tını / gırtlak boyu (yarım ton): + kadın/çocuk tınısı, − iri erkek tınısı. */
    public final float formant;
    /** Bas (dB). */
    public final float bass;
    /** Parlaklık / tiz (dB). */
    public final float bright;

    public VoiceSettings(float pitch, float formant, float bass, float bright) {
        this.pitch = clamp(pitch, PITCH_MIN, PITCH_MAX);
        this.formant = clamp(formant, FORMANT_MIN, FORMANT_MAX);
        this.bass = clamp(bass, EQ_MIN, EQ_MAX);
        this.bright = clamp(bright, EQ_MIN, EQ_MAX);
    }

    public VoiceSettings withPitch(float v) { return new VoiceSettings(v, formant, bass, bright); }
    public VoiceSettings withFormant(float v) { return new VoiceSettings(pitch, v, bass, bright); }
    public VoiceSettings withBass(float v) { return new VoiceSettings(pitch, formant, v, bright); }
    public VoiceSettings withBright(float v) { return new VoiceSettings(pitch, formant, bass, v); }

    public float pitchRatio() { return (float) Math.pow(2, pitch / 12.0); }
    public float formantRatio() { return (float) Math.pow(2, formant / 12.0); }

    public boolean isNeutral() {
        return Math.abs(pitch) < 0.01f && Math.abs(formant) < 0.01f
                && Math.abs(bass) < 0.01f && Math.abs(bright) < 0.01f;
    }

    public boolean sameAs(VoiceSettings o) {
        return o != null && Math.abs(pitch - o.pitch) < 0.01f && Math.abs(formant - o.formant) < 0.01f
                && Math.abs(bass - o.bass) < 0.01f && Math.abs(bright - o.bright) < 0.01f;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
