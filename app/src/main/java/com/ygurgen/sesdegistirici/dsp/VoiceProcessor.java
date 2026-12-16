package com.ygurgen.sesdegistirici.dsp;

/** Kayıtlı (tüm) sesi verilen ayarlarla dönüştürür. */
public final class VoiceProcessor {

    public interface Progress {
        void onProgress(float fraction);
    }

    private VoiceProcessor() {}

    /**
     * @param userF0 kişinin ölçülmüş perdesi (Hz, {@link PsolaShifter#medianF0}); bilinmiyorsa 0.
     */
    public static float[] process(float[] x, int sr, VoiceSettings s, float userF0, Progress progress) {
        float[] out = new float[x.length];
        PsolaShifter ps = new PsolaShifter(sr);
        ps.setRatios(VoiceSettings.ratio(s.totalSemitones(userF0)), s.formantRatio());
        int L = ps.latency;
        long total = (long) x.length + L;
        float[] buf = new float[2048];
        int lastReport = -1;
        for (long pos = 0; pos < total; pos += buf.length) {
            int n = (int) Math.min(buf.length, total - pos);
            for (int i = 0; i < n; i++) {
                long t = pos + i;
                buf[i] = t < x.length ? x[(int) t] : 0f;
            }
            ps.process(buf, n);
            for (int i = 0; i < n; i++) {
                long t = pos + i - L;
                if (t >= 0 && t < out.length) out[(int) t] = buf[i];
            }
            int pct = (int) (100 * pos / total);
            if (progress != null && pct != lastReport) {
                lastReport = pct;
                progress.onProgress(0.95f * pos / total);
            }
        }
        ToneEq eq = new ToneEq(sr);
        eq.set(s.bass, s.bright);
        eq.process(out, 0, out.length);
        normalize(out);
        if (progress != null) progress.onProgress(1f);
        return out;
    }

    /** Tepe 0.95'i aşarsa kısar; çok sessizse en fazla 2 kat yükseltir. */
    static void normalize(float[] a) {
        float peak = 0;
        for (float v : a) peak = Math.max(peak, Math.abs(v));
        if (peak < 1e-6f) return;
        float g = Math.min(2f, 0.95f / peak);
        if (Math.abs(g - 1f) < 1e-3f) return;
        for (int i = 0; i < a.length; i++) a[i] *= g;
    }
}
