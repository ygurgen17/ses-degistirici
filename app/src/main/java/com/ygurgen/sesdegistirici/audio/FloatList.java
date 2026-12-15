package com.ygurgen.sesdegistirici.audio;

/** Büyüyebilen float dizisi. */
public final class FloatList {
    private float[] a;
    private int n;

    public FloatList(int cap) { a = new float[Math.max(16, cap)]; }

    public void add(float v) {
        if (n == a.length) grow();
        a[n++] = v;
    }

    public void add(float[] src, int len) {
        while (n + len > a.length) grow();
        System.arraycopy(src, 0, a, n, len);
        n += len;
    }

    private void grow() {
        float[] b = new float[a.length * 2];
        System.arraycopy(a, 0, b, 0, n);
        a = b;
    }

    public int size() { return n; }

    public float[] toArray() {
        float[] r = new float[n];
        System.arraycopy(a, 0, r, 0, n);
        return r;
    }
}
