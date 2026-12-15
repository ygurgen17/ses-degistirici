package com.ygurgen.sesdegistirici.dsp;

/** Bas + parlaklık EQ'su ve DC/uğultu filtresi. Ayarlar ses iş parçacığı dışından değiştirilebilir. */
public final class ToneEq {
    private final int sr;
    private volatile Biquad[] pending;
    private Biquad[] chain = new Biquad[0];

    public ToneEq(int sr) { this.sr = sr; }

    public void set(float bassDb, float brightDb) {
        Biquad[] c = new Biquad[4];
        c[0] = Biquad.highPass(sr, 60, 0.707);
        c[1] = Biquad.lowShelf(sr, 200, bassDb);
        c[2] = Biquad.highShelf(sr, 3500, brightDb);
        c[3] = Biquad.lowPass(sr, Math.min(16000, sr * 0.45), 0.707);
        pending = c;
    }

    public void process(float[] buf, int off, int len) {
        Biquad[] p = pending;
        if (p != null) { chain = p; pending = null; }
        for (Biquad b : chain) b.process(buf, off, len);
    }
}
