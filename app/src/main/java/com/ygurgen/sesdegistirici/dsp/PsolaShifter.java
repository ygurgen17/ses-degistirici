package com.ygurgen.sesdegistirici.dsp;

/**
 * Akışlı TD-PSOLA ses dönüştürücü: perde (pitch) ve tını (formant) birbirinden bağımsız.
 *
 * - Perde takibi: 1/4 örneklemede YIN.
 * - Analiz işaretleri yerel periyot (T) aralıklarıyla, sentez işaretleri T/perdeOranı aralıklarıyla.
 * - Her tanecik 2 periyotluk Hann penceresi; tını oranı kadar yeniden örneklenerek
 *   spektral zarf (formantlar) kaydırılır.
 * - Sessiz/ötümsüz bölgelerde perde oranı 1 alınır (vızıltı önlenir).
 *
 * Aynı sınıf hem canlı hem kayıtlı ses için kullanılır; çıkış "latency" örnek gecikmelidir.
 */
public final class PsolaShifter {
    private static final int RING = 1 << 16, M = RING - 1;
    private static final int HOP = 256, TRACK = 512, TM = TRACK - 1;
    private static final int DEC = 4;
    private static final float FMIN = 0.70f;

    private final int sr;
    private final int dMinLag, dMaxLag, dW, segHalf, maxT, renderLead;
    public final int latency;

    private final float[] in = new float[RING];
    private final float[] acc = new float[RING];
    private final float[] wsum = new float[RING];
    private long inCount, outCount, readPos;

    private final float[] trackT = new float[TRACK];
    private final boolean[] trackV = new boolean[TRACK];
    private long framesDone;
    private final float[] dbuf, diff, cmnd;

    private double om, am;
    private float amT;
    private boolean amV;
    private final float unvoicedT;

    private volatile float pitchRatio = 1f, formantRatio = 1f;
    private volatile float targetHz = 0f;   // >0: otomatik hedef perde

    // kişinin perde tahmini (log-Hz, üstel ortalama)
    private double logF0 = Math.log(130);
    private int voicedSeen;
    private volatile float f0Estimate = 0f;
    private float prevT = -1f;

    public PsolaShifter(int sr) {
        this.sr = sr;
        dMinLag = Math.max(2, sr / 500 / DEC);          // ≤ 500 Hz
        dMaxLag = sr / 70 / DEC + 1;                    // ≥ 70 Hz
        dW = Math.max(64, Math.round(sr * 0.023f / DEC)); // ~23 ms entegrasyon penceresi
        dbuf = new float[dW + dMaxLag + 2];
        diff = new float[dMaxLag + 2];
        cmnd = new float[dMaxLag + 2];
        segHalf = dbuf.length * DEC / 2;
        maxT = (dMaxLag + 1) * DEC;
        renderLead = maxT + HOP / 2 + segHalf + 4;
        int maxHalfOut = (int) Math.ceil(maxT / FMIN) + 2;
        latency = renderLead + maxHalfOut + 8;
        unvoicedT = sr / 140f;
        amT = unvoicedT;
    }

    public void setRatios(float pitch, float formant) {
        pitchRatio = Math.max(0.45f, Math.min(2.2f, pitch));
        formantRatio = Math.max(FMIN, Math.min(1.45f, formant));
    }

    /** Canlı mod: >0 ise perde oranı = hedef / ölçülen perde × pitchRatio. */
    public void setAutoTarget(float hz) { targetHz = Math.max(0f, hz); }

    /** Şu ana kadar ölçülen konuşma perdesi (Hz); henüz yoksa 0. */
    public float estimatedF0() { return f0Estimate; }

    /** n örnek alır, aynı diziye n örnek (gecikmeli) yazar. */
    public void process(float[] io, int n) {
        for (int i = 0; i < n; i++) {
            in[(int) (inCount & M)] = io[i];
            inCount++;
        }
        computeFrames();
        render();
        for (int i = 0; i < n; i++) {
            long t = outCount - latency;
            outCount++;
            if (t < 0) { io[i] = 0f; continue; }
            int idx = (int) (t & M);
            float w = wsum[idx];
            io[i] = w > 1e-6f ? acc[idx] / w : 0f;
            acc[idx] = 0f;
            wsum[idx] = 0f;
            readPos = t + 1;
        }
    }

    // ---------------------------------------------------------------- perde takibi

    private float inAt(long idx) {
        return idx < 0 || idx >= inCount ? 0f : in[(int) (idx & M)];
    }

    private void computeFrames() {
        while (framesDone * HOP + segHalf <= inCount) {
            long start = framesDone * HOP - segHalf;
            for (int i = 0; i < dbuf.length; i++) {
                long b = start + (long) i * DEC;
                float s = 0;
                for (int j = 0; j < DEC; j++) s += inAt(b + j);
                dbuf[i] = s / DEC;
            }
            int k = (int) (framesDone & TM);
            float T = detect();
            if (T > 0) {
                // oktav hatası düzeltme: bir önceki ötümlü kareye göre ~2 kat sıçrama
                if (prevT > 0) {
                    float r = T / prevT;
                    if (r > 1.75f && r < 2.3f) T *= 0.5f;
                    else if (r > 0.43f && r < 0.57f) T *= 2f;
                }
                prevT = T;
                trackF0(sr / T);
            } else {
                prevT = -1f;
            }
            trackV[k] = T > 0;
            trackT[k] = T > 0 ? T : unvoicedT;
            framesDone++;
        }
    }

    private void trackF0(float f) {
        double lf = Math.log(f);
        voicedSeen++;
        if (voicedSeen > 60 && Math.abs(lf - logF0) > 0.55) return; // aykırı değer (oktav vb.)
        double a = voicedSeen < 120 ? 1.0 / voicedSeen : 1.0 / 400.0; // ~2.3 sn zaman sabiti
        logF0 += a * (lf - logF0);
        if (voicedSeen >= 20) f0Estimate = (float) Math.exp(logF0);
    }

    /** Tüm kayıttan ortanca konuşma perdesi (Hz); ses bulunamazsa 0. */
    public static float medianF0(float[] x, int sr) {
        PsolaShifter p = new PsolaShifter(sr);
        int step = 1024;
        int segLen = p.dbuf.length * DEC;
        float[] vals = new float[x.length / step + 1];
        int n = 0;
        for (int start = 0; start + segLen <= x.length; start += step) {
            for (int i = 0; i < p.dbuf.length; i++) {
                float s = 0;
                for (int j = 0; j < DEC; j++) s += x[start + i * DEC + j];
                p.dbuf[i] = s / DEC;
            }
            float T = p.detect();
            if (T > 0) vals[n++] = sr / T;
        }
        if (n < 5) return 0f;
        java.util.Arrays.sort(vals, 0, n);
        return vals[n / 2];
    }

    /** YIN; ötümlü ise periyot (tam hızda örnek), değilse -1. */
    private float detect() {
        double e = 0;
        for (int i = 0; i < dW; i++) e += dbuf[i] * dbuf[i];
        if (e / dW < 2e-6) return -1f; // sessizlik
        double running = 0;
        cmnd[0] = 1f;
        for (int tau = 1; tau <= dMaxLag; tau++) {
            double s = 0;
            for (int i = 0; i < dW; i++) {
                float d = dbuf[i] - dbuf[i + tau];
                s += d * d;
            }
            diff[tau] = (float) s;
            running += s;
            cmnd[tau] = running > 0 ? (float) (s * tau / running) : 1f;
        }
        int tau = -1;
        for (int t = dMinLag; t < dMaxLag; t++) {
            if (cmnd[t] < 0.15f) {
                while (t + 1 < dMaxLag && cmnd[t + 1] < cmnd[t]) t++;
                tau = t;
                break;
            }
        }
        if (tau < 0) {
            int best = dMinLag;
            for (int t = dMinLag; t < dMaxLag; t++) if (cmnd[t] < cmnd[best]) best = t;
            if (cmnd[best] > 0.30f) return -1f;
            tau = best;
        }
        float off = 0f;
        if (tau > 1 && tau < dMaxLag) {
            float a = cmnd[tau - 1], b = cmnd[tau], c = cmnd[tau + 1];
            float den = a - 2 * b + c;
            if (Math.abs(den) > 1e-9f) off = Math.max(-1f, Math.min(1f, 0.5f * (a - c) / den));
        }
        return (tau + off) * DEC;
    }

    private void lookup(double pos) {
        long k = Math.round(pos / HOP);
        if (k < 0) k = 0;
        if (k >= framesDone) k = framesDone - 1;
        if (k < 0) { amT = unvoicedT; amV = false; return; }
        int i = (int) (k & TM);
        amT = trackT[i];
        amV = trackV[i];
    }

    // ---------------------------------------------------------------- sentez

    private float interp(double pos) {
        long i = (long) Math.floor(pos);
        float t = (float) (pos - i);
        float a = inAt(i), b = inAt(i + 1);
        return a + (b - a) * t;
    }

    private void render() {
        final float F = formantRatio;
        float P = pitchRatio;
        float tgt = targetHz;
        if (tgt > 0f) {
            float f0 = f0Estimate > 0f ? f0Estimate : 130f;
            float auto = Math.max(0.56f, Math.min(1.78f, tgt / f0)); // ±10 yarım ton
            P = Math.max(0.45f, Math.min(2.2f, P * auto));
        }
        while (om + renderLead <= inCount) {
            // sentez işaretine en yakın analiz işaretini seç
            while (true) {
                double next = am + amT;
                if (Math.abs(next - om) < Math.abs(am - om)) {
                    am = next;
                    lookup(am);
                } else {
                    break;
                }
            }
            float T = amT;
            float p = amV ? P : 1f;
            float f = Math.max(FMIN, Math.min(F, 1.9f * p)); // taneciklerin örtüşmesini garanti et
            double half = T / f;
            long oc = Math.round(om);
            int hi = (int) Math.ceil(half);
            for (int j = -hi; j <= hi; j++) {
                long o = oc + j;
                if (o < readPos) continue;
                double rel = o - om;
                if (rel <= -half || rel >= half) continue;
                float w = 0.5f + 0.5f * (float) Math.cos(Math.PI * rel / half);
                float x = interp(am + rel * f);
                int idx = (int) (o & M);
                acc[idx] += w * x;
                wsum[idx] += w;
            }
            om += T / p;
        }
    }
}
