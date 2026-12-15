package com.ygurgen.sesdegistirici.audio;

import java.io.IOException;
import java.io.OutputStream;

/** 16-bit mono PCM WAV yazıcı. */
public final class Wav {
    private Wav() {}

    public static void write(OutputStream os, float[] pcm, int sr) throws IOException {
        int dataLen = pcm.length * 2;
        byte[] h = new byte[44];
        putStr(h, 0, "RIFF");
        putInt(h, 4, 36 + dataLen);
        putStr(h, 8, "WAVE");
        putStr(h, 12, "fmt ");
        putInt(h, 16, 16);
        putShort(h, 20, 1);          // PCM
        putShort(h, 22, 1);          // mono
        putInt(h, 24, sr);
        putInt(h, 28, sr * 2);       // byte rate
        putShort(h, 32, 2);          // block align
        putShort(h, 34, 16);         // bit
        putStr(h, 36, "data");
        putInt(h, 40, dataLen);
        os.write(h);
        byte[] chunk = new byte[8192];
        int c = 0;
        for (float v : pcm) {
            int s = Math.round(Math.max(-1f, Math.min(1f, v)) * 32767f);
            chunk[c++] = (byte) (s & 0xff);
            chunk[c++] = (byte) ((s >> 8) & 0xff);
            if (c == chunk.length) { os.write(chunk); c = 0; }
        }
        if (c > 0) os.write(chunk, 0, c);
        os.flush();
    }

    private static void putStr(byte[] b, int o, String s) {
        for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i);
    }

    private static void putInt(byte[] b, int o, int v) {
        b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); b[o + 2] = (byte) (v >> 16); b[o + 3] = (byte) (v >> 24);
    }

    private static void putShort(byte[] b, int o, int v) {
        b[o] = (byte) v; b[o + 1] = (byte) (v >> 8);
    }
}
