package com.ygurgen.sesdegistirici.dsp;

import java.util.List;

/**
 * Canlı (gerçek zamanlı) ton kaydırıcı: iki okuma kafalı, çapraz geçişli
 * gecikme hattı (granüler). Gecikme ≈ pencere uzunluğu (~40 ms).
 */
public final class LiveShifter {
    private final float[] buf;
    private final int mask;
    private int write;
    private final float winLen;
    private volatile float ratio = 1f;
    private float phase;
    private volatile List<Biquad> eq;
    private volatile List<Biquad> pendingEq;

    public LiveShifter(int sr) {
        winLen = sr * 0.040f;
        int size = 1;
        while (size < winLen * 2 + 8) size <<= 1;
        buf = new float[size];
        mask = size - 1;
    }

    /** Ses iş parçacığı dışından güvenle çağrılabilir. */
    public void setVoice(float semitones, VoicePreset preset, int sr) {
        ratio = VoicePreset.ratio(semitones);
        pendingEq = preset.buildEq(sr);
    }

    public void process(float[] io, int len) {
        List<Biquad> p = pendingEq;
        if (p != null) { eq = p; pendingEq = null; }
        float r = ratio;
        float dPhase = (1f - r) / winLen;
        boolean bypass = Math.abs(r - 1f) < 1e-4f;
        for (int n = 0; n < len; n++) {
            buf[write] = io[n];
            float y;
            if (bypass) {
                y = io[n];
            } else {
                phase += dPhase;
                if (phase >= 1f) phase -= 1f;
                if (phase < 0f) phase += 1f;
                float p2 = phase + 0.5f;
                if (p2 >= 1f) p2 -= 1f;
                float d1 = 1f + phase * winLen;
                float d2 = 1f + p2 * winLen;
                float g1 = (float) Math.sin(Math.PI * phase);
                float g2 = (float) Math.sin(Math.PI * p2);
                y = read(d1) * g1 * g1 + read(d2) * g2 * g2;
            }
            write = (write + 1) & mask;
            io[n] = y;
        }
        List<Biquad> e = eq;
        if (e != null) for (Biquad b : e) b.process(io, 0, len);
        for (int n = 0; n < len; n++) { // yumuşak sınırlayıcı
            float v = io[n];
            if (v > 1f || v < -1f) io[n] = (float) Math.tanh(v);
        }
    }

    private float read(float delay) {
        float pos = write - delay;
        int i = (int) Math.floor(pos);
        float t = pos - i;
        float a = buf[i & mask], b = buf[(i + 1) & mask];
        return a + (b - a) * t;
    }
}
