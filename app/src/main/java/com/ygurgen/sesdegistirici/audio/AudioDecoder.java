package com.ygurgen.sesdegistirici.audio;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Ses veya video dosyasındaki sesi mono float PCM'e çözer ve hedef örnekleme hızına çevirir. */
public final class AudioDecoder {

    public static final class Result {
        public final float[] pcm;
        public final boolean truncated;
        Result(float[] pcm, boolean truncated) { this.pcm = pcm; this.truncated = truncated; }
    }

    private AudioDecoder() {}

    public static Result decode(Context ctx, Uri uri, int targetSr, int maxSeconds) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(ctx, uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; fmt = f; break; }
            }
            if (track < 0) throw new IOException("Dosyada ses bulunamadı");
            ex.selectTrack(track);
            int srcSr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int encoding = AudioFormat.ENCODING_PCM_16BIT;

            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();

            FloatList out = new FloatList(srcSr * 30);
            long maxFrames = (long) maxSeconds * srcSr;
            boolean inputDone = false, outputDone = false, truncated = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (!outputDone) {
                if (!inputDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(inIdx);
                        int size = ib == null ? -1 : ex.readSampleData(ib, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, size, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) srcSr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if (of.containsKey(MediaFormat.KEY_PCM_ENCODING)) encoding = of.getInteger(MediaFormat.KEY_PCM_ENCODING);
                    maxFrames = (long) maxSeconds * srcSr;
                } else if (outIdx >= 0) {
                    ByteBuffer ob = codec.getOutputBuffer(outIdx);
                    if (ob != null && info.size > 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        ob.order(ByteOrder.LITTLE_ENDIAN);
                        int ch = Math.max(1, channels);
                        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            int frames = info.size / 4 / ch;
                            for (int f = 0; f < frames; f++) {
                                float s = 0;
                                for (int c = 0; c < ch; c++) s += ob.getFloat();
                                out.add(s / ch);
                            }
                        } else {
                            int frames = info.size / 2 / ch;
                            for (int f = 0; f < frames; f++) {
                                float s = 0;
                                for (int c = 0; c < ch; c++) s += ob.getShort() / 32768f;
                                out.add(s / ch);
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                    if (out.size() >= maxFrames) { truncated = true; outputDone = true; }
                }
            }
            float[] pcm = out.toArray();
            if (pcm.length > maxFrames) {
                float[] cut = new float[(int) maxFrames];
                System.arraycopy(pcm, 0, cut, 0, cut.length);
                pcm = cut;
            }
            if (srcSr != targetSr) pcm = resampleLinear(pcm, srcSr, targetSr);
            return new Result(pcm, truncated);
        } finally {
            if (codec != null) {
                try { codec.stop(); } catch (Exception ignored) { }
                codec.release();
            }
            ex.release();
        }
    }

    static float[] resampleLinear(float[] in, int from, int to) {
        int n = (int) ((long) in.length * to / from);
        float[] out = new float[n];
        double step = (double) from / to;
        for (int i = 0; i < n; i++) {
            double p = i * step;
            int k = (int) p;
            float t = (float) (p - k);
            float a = k < in.length ? in[k] : 0f;
            float b = k + 1 < in.length ? in[k + 1] : a;
            out[i] = a + (b - a) * t;
        }
        return out;
    }
}
