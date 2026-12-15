package com.ygurgen.sesdegistirici.dsp;

/** RBJ Audio EQ Cookbook biquad filtresi (Direct Form I). */
public final class Biquad {
    private double b0, b1, b2, a1, a2;
    private double x1, x2, y1, y2;

    private Biquad() {}

    private static Biquad make(double b0, double b1, double b2, double a0, double a1, double a2) {
        Biquad f = new Biquad();
        f.b0 = b0 / a0; f.b1 = b1 / a0; f.b2 = b2 / a0;
        f.a1 = a1 / a0; f.a2 = a2 / a0;
        return f;
    }

    public static Biquad highPass(double sr, double freq, double q) {
        double w = 2 * Math.PI * freq / sr, cs = Math.cos(w), al = Math.sin(w) / (2 * q);
        return make((1 + cs) / 2, -(1 + cs), (1 + cs) / 2, 1 + al, -2 * cs, 1 - al);
    }

    public static Biquad lowPass(double sr, double freq, double q) {
        double w = 2 * Math.PI * freq / sr, cs = Math.cos(w), al = Math.sin(w) / (2 * q);
        return make((1 - cs) / 2, 1 - cs, (1 - cs) / 2, 1 + al, -2 * cs, 1 - al);
    }

    public static Biquad peak(double sr, double freq, double q, double gainDb) {
        double A = Math.pow(10, gainDb / 40), w = 2 * Math.PI * freq / sr;
        double cs = Math.cos(w), al = Math.sin(w) / (2 * q);
        return make(1 + al * A, -2 * cs, 1 - al * A, 1 + al / A, -2 * cs, 1 - al / A);
    }

    public static Biquad lowShelf(double sr, double freq, double gainDb) {
        double A = Math.pow(10, gainDb / 40), w = 2 * Math.PI * freq / sr;
        double cs = Math.cos(w), al = Math.sin(w) / 2 * Math.sqrt(2), sq = 2 * Math.sqrt(A) * al;
        return make(A * ((A + 1) - (A - 1) * cs + sq), 2 * A * ((A - 1) - (A + 1) * cs),
                A * ((A + 1) - (A - 1) * cs - sq), (A + 1) + (A - 1) * cs + sq,
                -2 * ((A - 1) + (A + 1) * cs), (A + 1) + (A - 1) * cs - sq);
    }

    public static Biquad highShelf(double sr, double freq, double gainDb) {
        double A = Math.pow(10, gainDb / 40), w = 2 * Math.PI * freq / sr;
        double cs = Math.cos(w), al = Math.sin(w) / 2 * Math.sqrt(2), sq = 2 * Math.sqrt(A) * al;
        return make(A * ((A + 1) + (A - 1) * cs + sq), -2 * A * ((A - 1) + (A + 1) * cs),
                A * ((A + 1) + (A - 1) * cs - sq), (A + 1) - (A - 1) * cs + sq,
                2 * ((A - 1) - (A + 1) * cs), (A + 1) - (A - 1) * cs - sq);
    }

    public float process(float x) {
        double y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
        x2 = x1; x1 = x; y2 = y1; y1 = y;
        return (float) y;
    }

    public void process(float[] buf, int off, int len) {
        for (int i = off; i < off + len; i++) buf[i] = process(buf[i]);
    }
}
