package com.ygurgen.sesdegistirici.audio;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/** Mikrofondan mono float PCM kaydeder. */
public final class Recorder {

    public interface Listener {
        void onLevel(float level, float seconds);
        void onAutoStop();
    }

    private final int sr;
    private final int maxSeconds;
    private volatile boolean running;
    private Thread thread;
    private final FloatList data;

    public Recorder(int sr, int maxSeconds) {
        this.sr = sr;
        this.maxSeconds = maxSeconds;
        this.data = new FloatList(sr * 10);
    }

    @SuppressLint("MissingPermission")
    public void start(Listener l) throws IllegalStateException {
        int min = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        final AudioRecord rec = new AudioRecord(MediaRecorder.AudioSource.MIC, sr,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, sr / 5) * 2);
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            throw new IllegalStateException("Mikrofon açılamadı");
        }
        running = true;
        rec.startRecording();
        thread = new Thread(() -> {
            short[] buf = new short[sr / 20];
            float[] f = new float[buf.length];
            long max = (long) sr * maxSeconds;
            boolean auto = false;
            while (running) {
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) continue;
                float peak = 0;
                for (int i = 0; i < n; i++) {
                    f[i] = buf[i] / 32768f;
                    peak = Math.max(peak, Math.abs(f[i]));
                }
                synchronized (data) { data.add(f, n); }
                if (l != null) l.onLevel(peak, data.size() / (float) sr);
                if (data.size() >= max) { auto = true; break; }
            }
            running = false;
            try { rec.stop(); } catch (Exception ignored) { }
            rec.release();
            if (auto && l != null) l.onAutoStop();
        }, "Recorder");
        thread.start();
    }

    /** Kaydı durdurur ve toplanan sesi döndürür. */
    public float[] stop() {
        running = false;
        if (thread != null) {
            try { thread.join(1500); } catch (InterruptedException ignored) { }
        }
        synchronized (data) { return data.toArray(); }
    }
}
