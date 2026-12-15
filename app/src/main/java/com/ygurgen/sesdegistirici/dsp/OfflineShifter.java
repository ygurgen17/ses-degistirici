package com.ygurgen.sesdegistirici.dsp;

import java.util.List;

/**
 * Kayıtlı ses için yüksek kaliteli ton kaydırma.
 * WSOLA ile süreyi "ratio" kadar uzatır, sonra aynı oranla yeniden örnekler:
 * süre aynı kalır, ton "ratio" katına çıkar.
 */
public final class OfflineShifter {

    public interface Progress {
        void onProgress(float fraction);
    }

    private OfflineShifter() {}

    public static float[] process(float[] in, int sr, float semitones, VoicePreset preset, Progress progress) {
        float ratio = VoicePreset.ratio(semitones);
        float[] out;
        if (Math.abs(semitones) < 0.01f) {
            out = in.clone();
            if (progress != null) progress.onProgress(0.8f);
        } else {
            float[] stretched = wsola(in, sr, ratio, progress);
            if (ratio > 1f) { // tonu yükseltirken örtüşmeyi (aliasing) önle
                double fc = 0.45 * sr / ratio;
                Biquad.lowPass(sr, fc, 0.541).process(stretched, 0, stretched.length);
                Biquad.lowPass(sr, fc, 1.307).process(stretched, 0, stretched.length);
            }
            out = resample(stretched, ratio, in.length);
        }
        List<Biquad> eq = preset.buildEq(sr);
        for (Biquad b : eq) b.process(out, 0, out.length);
        normalize(out);
        if (progress != null) progress.onProgress(1f);
        return out;
    }

    /** WSOLA zaman esnetme: çıktı uzunluğu ≈ in.length * stretch. */
    static float[] wsola(float[] in, int sr, float stretch, Progress progress) {
        int win = Math.max(256, Math.round(sr * 0.030f)) & ~1; // ~30 ms
        int hs = win / 2;                                         // sentez adımı
        float ha = hs / stretch;                                  // analiz adımı
        int tol = Math.round(sr * 0.008f);                        // ±8 ms arama
        float[] w = new float[win];
        for (int i = 0; i < win; i++) w[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / win));

        int outLen = (int) Math.ceil(in.length * stretch) + win * 2;
        float[] out = new float[outLen];
        float[] norm = new float[outLen];

        int frames = (int) Math.ceil(outLen / (double) hs);
        int prevPos = 0;  // bir önceki karede seçilen giriş konumu
        int lastReport = 0;
        for (int k = 0; k < frames; k++) {
            int outPos = k * hs;
            if (outPos + win > outLen) break;
            int ideal = Math.round(k * ha);
            int pos;
            if (k == 0) {
                pos = 0;
            } else {
                int natural = prevPos + hs; // önceki karenin doğal devamı
                int lo = Math.max(0, ideal - tol);
                int hi = Math.min(in.length - win, ideal + tol);
                if (hi < lo) {
                    pos = Math.max(0, Math.min(ideal, in.length - 1));
                } else {
                    pos = bestMatch(in, natural, lo, hi, win);
                }
            }
            for (int i = 0; i < win; i++) {
                int idx = pos + i;
                float s = idx < in.length && idx >= 0 ? in[idx] : 0f;
                out[outPos + i] += s * w[i];
                norm[outPos + i] += w[i];
            }
            prevPos = pos;
            if (progress != null && k - lastReport > 200) {
                lastReport = k;
                progress.onProgress(0.8f * k / frames);
            }
        }
        for (int i = 0; i < outLen; i++) if (norm[i] > 1e-3f) out[i] /= norm[i];
        return out;
    }

    private static int bestMatch(float[] in, int natural, int lo, int hi, int win) {
        if (natural + win > in.length) return Math.max(lo, Math.min(hi, natural));
        int best = lo;
        double bestScore = -Double.MAX_VALUE;
        int step = 2; // seyreltilmiş korelasyon (hız için)
        for (int c = lo; c <= hi; c++) {
            double sum = 0;
            for (int i = 0; i < win; i += step) sum += in[c + i] * in[natural + i];
            if (sum > bestScore) { bestScore = sum; best = c; }
        }
        return best;
    }

    /** Kübik (Hermite) yeniden örnekleme: out[n] = in(n * ratio). */
    static float[] resample(float[] in, float ratio, int outLen) {
        float[] out = new float[outLen];
        for (int n = 0; n < outLen; n++) {
            double p = n * (double) ratio;
            int i = (int) p;
            float t = (float) (p - i);
            float y0 = at(in, i - 1), y1 = at(in, i), y2 = at(in, i + 1), y3 = at(in, i + 2);
            float c1 = 0.5f * (y2 - y0);
            float c2 = y0 - 2.5f * y1 + 2f * y2 - 0.5f * y3;
            float c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2);
            out[n] = ((c3 * t + c2) * t + c1) * t + y1;
        }
        return out;
    }

    private static float at(float[] a, int i) {
        return i >= 0 && i < a.length ? a[i] : 0f;
    }

    /** Tepe değeri 0.95'e çeker (yalnızca gerekirse kısar, çok sessizse biraz yükseltir). */
    static void normalize(float[] a) {
        float peak = 0;
        for (float v : a) peak = Math.max(peak, Math.abs(v));
        if (peak < 1e-6f) return;
        float g = 0.95f / peak;
        if (g > 4f) g = 4f;
        for (int i = 0; i < a.length; i++) a[i] *= g;
    }
}
