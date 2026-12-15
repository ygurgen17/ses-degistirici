package com.ygurgen.sesdegistirici.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** float PCM dizisini çalar. Aynı anda tek çalma. */
public final class Player {

    public interface Listener {
        void onProgress(float fraction);
        void onDone();
    }

    private final int sr;
    private volatile boolean running;
    private Thread thread;

    public Player(int sr) { this.sr = sr; }

    public boolean isPlaying() { return running; }

    public synchronized void play(final float[] pcm, final Listener l) {
        stop();
        running = true;
        thread = new Thread(() -> {
            int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, 8192) * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
            short[] buf = new short[2048];
            int pos = 0;
            while (running && pos < pcm.length) {
                int n = Math.min(buf.length, pcm.length - pos);
                for (int i = 0; i < n; i++) {
                    float v = Math.max(-1f, Math.min(1f, pcm[pos + i]));
                    buf[i] = (short) (v * 32767f);
                }
                int w = track.write(buf, 0, n);
                if (w < 0) break;
                pos += n;
                if (l != null) l.onProgress(pos / (float) pcm.length);
            }
            if (running) {
                // tamponda kalanın çalınmasını bekle
                try { Thread.sleep(250); } catch (InterruptedException ignored) { }
            }
            try { track.stop(); } catch (Exception ignored) { }
            track.release();
            running = false;
            if (l != null) l.onDone();
        }, "Player");
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            try { thread.join(1000); } catch (InterruptedException ignored) { }
            thread = null;
        }
    }
}
