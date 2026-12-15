package com.ygurgen.sesdegistirici.audio;

import android.annotation.SuppressLint;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;

import com.ygurgen.sesdegistirici.dsp.LiveShifter;
import com.ygurgen.sesdegistirici.dsp.VoicePreset;

/** Mikrofon → ton kaydırıcı → hoparlör/kulaklık. Çıkışı da kaydeder. */
public final class LiveEngine {

    public interface Listener {
        void onLevel(float level, float seconds);
        void onError(String msg);
    }

    private final int sr;
    private final int maxSeconds;
    private final LiveShifter shifter;
    private volatile boolean running;
    private Thread thread;
    private final FloatList inRec, outRec;

    public LiveEngine(int sr, int maxSeconds) {
        this.sr = sr;
        this.maxSeconds = maxSeconds;
        this.shifter = new LiveShifter(sr);
        this.inRec = new FloatList(sr * 10);
        this.outRec = new FloatList(sr * 10);
    }

    public void setVoice(float semitones, VoicePreset preset) {
        shifter.setVoice(semitones, preset, sr);
    }

    public boolean isRunning() { return running; }

    @SuppressLint("MissingPermission")
    public void start(final Listener l) {
        running = true;
        thread = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
            int minIn = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int minOut = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioRecord rec = null;
            AudioTrack track = null;
            try {
                rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, sr,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minIn, 4096));
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("Mikrofon açılamadı");
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setSampleRate(sr)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(Math.max(minOut, 2048))
                        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build();
                rec.startRecording();
                track.play();
                short[] sb = new short[256];
                float[] fb = new float[256];
                long max = (long) sr * maxSeconds;
                while (running) {
                    int n = rec.read(sb, 0, sb.length);
                    if (n <= 0) continue;
                    float peak = 0;
                    for (int i = 0; i < n; i++) fb[i] = sb[i] / 32768f;
                    if (inRec.size() < max) inRec.add(fb, n);
                    shifter.process(fb, n);
                    for (int i = 0; i < n; i++) {
                        float v = Math.max(-1f, Math.min(1f, fb[i]));
                        peak = Math.max(peak, Math.abs(v));
                        sb[i] = (short) (v * 32767f);
                    }
                    if (outRec.size() < max) outRec.add(fb, n);
                    track.write(sb, 0, n);
                    if (l != null) l.onLevel(peak, outRec.size() / (float) sr);
                }
            } catch (Exception e) {
                if (l != null) l.onError(e.getMessage() == null ? "Ses başlatılamadı" : e.getMessage());
            } finally {
                running = false;
                if (rec != null) { try { rec.stop(); } catch (Exception ignored) { } rec.release(); }
                if (track != null) { try { track.stop(); } catch (Exception ignored) { } track.release(); }
            }
        }, "LiveEngine");
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try { thread.join(1500); } catch (InterruptedException ignored) { }
            thread = null;
        }
    }

    public float[] recordedInput() { return inRec.toArray(); }

    public float[] recordedOutput() { return outRec.toArray(); }
}
