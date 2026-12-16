package com.ygurgen.sesdegistirici;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.ygurgen.sesdegistirici.audio.AudioDecoder;
import com.ygurgen.sesdegistirici.audio.LiveEngine;
import com.ygurgen.sesdegistirici.audio.Player;
import com.ygurgen.sesdegistirici.audio.Recorder;
import com.ygurgen.sesdegistirici.audio.Wav;
import com.ygurgen.sesdegistirici.dsp.PsolaShifter;
import com.ygurgen.sesdegistirici.dsp.VoicePreset;
import com.ygurgen.sesdegistirici.dsp.VoiceProcessor;
import com.ygurgen.sesdegistirici.dsp.VoiceSettings;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int SR = 44100;
    private static final int MAX_SECONDS = 180;
    private static final int REQ_MIC = 1;
    private static final int REQ_FILE = 2;

    // Renkler (koyu neon tema)
    private static final int BG = 0xFF0B0F1A;
    private static final int CARD = 0xFF151B2E;
    private static final int CARD2 = 0xFF1E2640;
    private static final int CYAN = 0xFF00E5FF;
    private static final int PINK = 0xFFFF3D7F;
    private static final int TEXT = 0xFFE8ECF8;
    private static final int MUTED = 0xFF8C96B4;

    private enum Mode { RECORD, LIVE, FILE }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private Mode mode = Mode.RECORD;
    private VoicePreset preset = VoicePreset.KADIN;   // null = Özel
    private VoiceSettings settings = VoicePreset.KADIN.settings;

    private float[] source;     // orijinal ses
    private float[] processed;  // değiştirilmiş ses
    private float sourceF0 = -1f; // kaynağın ölçülen perdesi (Hz); -1 = henüz ölçülmedi
    private int processGen = 0;

    private Recorder recorder;
    private LiveEngine live;
    private final Player player = new Player(SR);
    private Runnable pendingMicAction;

    // Görünümler
    private final Map<Mode, Button> tabs = new EnumMap<>(Mode.class);
    private final Map<VoicePreset, Button> presetButtons = new EnumMap<>(VoicePreset.class);
    private TextView tuneTitle;
    private Slider pitchS, formantS, bassS, brightS;
    private LinearLayout recordPanel, livePanel, filePanel, resultCard;
    private Button recordBtn, liveBtn, fileBtn;
    private Button playOrigBtn, playNewBtn, saveBtn, shareBtn;
    private TextView recordStatus, liveStatus, fileStatus, resultStatus;
    private ProgressBar recordLevel, liveLevel, processBar;

    private final Runnable reprocessRunnable = this::reprocess;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        setContentView(buildUi());
        selectMode(Mode.RECORD);
        selectPreset(VoicePreset.KADIN);
    }

    // ------------------------------------------------------------------ Arayüz

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = vertical();
        root.setPadding(dp(18), dp(22), dp(18), dp(28));
        scroll.addView(root);

        TextView title = text("Ses Değiştirici", 26, TEXT, true);
        root.addView(title);
        TextView sub = text("4 kadın • 4 erkek sesi • ince • kalın", 14, CYAN, false);
        sub.setPadding(0, dp(2), 0, dp(16));
        root.addView(sub);

        // Mod sekmeleri
        LinearLayout tabRow = horizontal();
        tabRow.setBackground(round(CARD, 14));
        tabRow.setPadding(dp(4), dp(4), dp(4), dp(4));
        addTab(tabRow, Mode.RECORD, "🎙 Kayıt");
        addTab(tabRow, Mode.LIVE, "⚡ Canlı");
        addTab(tabRow, Mode.FILE, "📂 Dosya");
        root.addView(tabRow, matchWrap());

        // Ses profilleri
        root.addView(section("KADIN SESLERİ"));
        presetRow(root, VoicePreset.KADIN_GENC, "👩 Genç", VoicePreset.KADIN, "👩 Doğal");
        presetRow(root, VoicePreset.KADIN_OLGUN, "👩 Olgun", VoicePreset.KADIN_PES, "👩 Pes");
        root.addView(section("ERKEK SESLERİ"));
        presetRow(root, VoicePreset.ERKEK_GENC, "👨 Genç", VoicePreset.ERKEK, "👨 Doğal");
        presetRow(root, VoicePreset.ERKEK_OLGUN, "👨 Olgun", VoicePreset.ERKEK_BAS, "👨 Bas");
        root.addView(section("DİĞER"));
        LinearLayout r3 = horizontal();
        addPreset(r3, VoicePreset.INCE, "🔼 İnce");
        addPreset(r3, VoicePreset.KALIN, "🔽 Kalın");
        addPreset(r3, VoicePreset.NORMAL, "Normal");
        root.addView(r3, matchWrap());

        // Ayarlar
        LinearLayout tune = card();
        LinearLayout th = horizontal();
        th.setGravity(Gravity.CENTER_VERTICAL);
        tuneTitle = text("", 15, TEXT, true);
        th.addView(tuneTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button reset = smallButton("Sıfırla", CARD2, TEXT);
        reset.setOnClickListener(v -> selectPreset(preset != null ? preset : VoicePreset.NORMAL));
        th.addView(reset, new LinearLayout.LayoutParams(dp(96), dp(40)));
        tune.addView(th, matchWrap());
        pitchS = new Slider(tune, "Ses perdesi (ton)", VoiceSettings.PITCH_MIN, VoiceSettings.PITCH_MAX, 0.5f,
                "yarım ton", "◀ Kalın", "İnce ▶", v -> settings = settings.withPitch(v));
        formantS = new Slider(tune, "Tını / gırtlak (kalınlık)", VoiceSettings.FORMANT_MIN, VoiceSettings.FORMANT_MAX, 0.5f,
                "", "◀ İri, erkeksi", "Narin, kadınsı ▶", v -> settings = settings.withFormant(v));
        bassS = new Slider(tune, "Bas", VoiceSettings.EQ_MIN, VoiceSettings.EQ_MAX, 1f,
                "dB", "◀ Az", "Çok ▶", v -> settings = settings.withBass(v));
        brightS = new Slider(tune, "Parlaklık", VoiceSettings.EQ_MIN, VoiceSettings.EQ_MAX, 1f,
                "dB", "◀ Boğuk", "Net ▶", v -> settings = settings.withBright(v));
        root.addView(tune, cardParams());

        // Mod panelleri
        recordPanel = card();
        recordBtn = bigButton("● KAYDA BAŞLA", PINK);
        recordBtn.setOnClickListener(v -> withMic(this::toggleRecord));
        recordPanel.addView(recordBtn, matchWrap());
        recordLevel = levelBar();
        recordPanel.addView(recordLevel, levelParams());
        recordStatus = text("Konuş, sonra durdur. En fazla 3 dakika.", 13, MUTED, false);
        recordPanel.addView(recordStatus);
        root.addView(recordPanel, cardParams());

        livePanel = card();
        TextView warn = text("🎧 Kulaklık tak. Hoparlörde ses geri dönüp ötme yapar.", 14, 0xFFFFC857, false);
        warn.setPadding(0, 0, 0, dp(10));
        livePanel.addView(warn);
        liveBtn = bigButton("⚡ CANLIYI BAŞLAT", CYAN);
        liveBtn.setOnClickListener(v -> withMic(this::toggleLive));
        livePanel.addView(liveBtn, matchWrap());
        liveLevel = levelBar();
        livePanel.addView(liveLevel, levelParams());
        liveStatus = text("Konuşurken sesin anında değişir. Profili canlıyken de değiştirebilirsin.", 13, MUTED, false);
        livePanel.addView(liveStatus);
        root.addView(livePanel, cardParams());

        filePanel = card();
        fileBtn = bigButton("📂 SES / VİDEO DOSYASI SEÇ", CYAN);
        fileBtn.setOnClickListener(v -> pickFile());
        filePanel.addView(fileBtn, matchWrap());
        fileStatus = text("Videoyu seçersen içindeki ses alınır. Sonuç ses dosyası (WAV) olur. İlk 3 dakika işlenir.", 13, MUTED, false);
        fileStatus.setPadding(0, dp(10), 0, 0);
        filePanel.addView(fileStatus);
        root.addView(filePanel, cardParams());

        // Sonuç kartı
        resultCard = card();
        resultCard.addView(text("SONUÇ", 13, CYAN, true));
        processBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        processBar.setMax(100);
        processBar.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));
        resultCard.addView(processBar, levelParams());
        resultStatus = text("", 13, MUTED, false);
        resultCard.addView(resultStatus);
        LinearLayout pr = horizontal();
        pr.setPadding(0, dp(10), 0, 0);
        playOrigBtn = smallButton("▶ Orijinal", CARD2, TEXT);
        playNewBtn = smallButton("▶ Yeni Ses", CYAN, BG);
        pr.addView(playOrigBtn, weight());
        pr.addView(playNewBtn, weight());
        resultCard.addView(pr, matchWrap());
        LinearLayout sr = horizontal();
        saveBtn = smallButton("💾 Kaydet", CARD2, TEXT);
        shareBtn = smallButton("📤 Paylaş", PINK, Color.WHITE);
        sr.addView(saveBtn, weight());
        sr.addView(shareBtn, weight());
        resultCard.addView(sr, matchWrap());
        playOrigBtn.setOnClickListener(v -> togglePlay(true));
        playNewBtn.setOnClickListener(v -> togglePlay(false));
        saveBtn.setOnClickListener(v -> save());
        shareBtn.setOnClickListener(v -> share());
        resultCard.setVisibility(View.GONE);
        root.addView(resultCard, cardParams());

        return scroll;
    }

    private void addTab(LinearLayout row, Mode m, String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> selectMode(m));
        tabs.put(m, b);
        row.addView(b, weight());
    }

    private void presetRow(LinearLayout root, VoicePreset a, String la, VoicePreset b, String lb) {
        LinearLayout r = horizontal();
        addPreset(r, a, la);
        addPreset(r, b, lb);
        root.addView(r, matchWrap());
    }

    private void addPreset(LinearLayout row, VoicePreset p, String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        boolean small = p == VoicePreset.NORMAL || p == VoicePreset.INCE || p == VoicePreset.KALIN;
        b.setTextSize(small ? 15 : 17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setStateListAnimator(null);
        int h = small ? 50 : 58;
        b.setOnClickListener(v -> selectPreset(p));
        presetButtons.put(p, b);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(h), 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(b, lp);
    }

    private void selectMode(Mode m) {
        if (m != mode) {
            stopEverything();
        }
        mode = m;
        for (Map.Entry<Mode, Button> e : tabs.entrySet()) {
            boolean on = e.getKey() == m;
            e.getValue().setBackground(round(on ? CYAN : 0x00000000, 10));
            e.getValue().setTextColor(on ? BG : MUTED);
            e.getValue().setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        recordPanel.setVisibility(m == Mode.RECORD ? View.VISIBLE : View.GONE);
        livePanel.setVisibility(m == Mode.LIVE ? View.VISIBLE : View.GONE);
        filePanel.setVisibility(m == Mode.FILE ? View.VISIBLE : View.GONE);
        clearResult();
    }

    private void selectPreset(VoicePreset p) {
        preset = p;
        settings = p.settings;
        pitchS.set(settings.pitch);
        formantS.set(settings.formant);
        bassS.set(settings.bass);
        brightS.set(settings.bright);
        refreshPresetButtons();
        updateTuneTitle();
        onVoiceChanged(false);
    }

    /** Kullanıcı bir kaydırıcıyı oynattı: profil "Özel" olur. */
    private void onSliderChanged() {
        preset = null;
        for (VoicePreset vp : VoicePreset.values()) {
            if (vp.settings.sameAs(settings)) { preset = vp; break; }
        }
        refreshPresetButtons();
        updateTuneTitle();
        onVoiceChanged(true);
    }

    private void refreshPresetButtons() {
        for (Map.Entry<VoicePreset, Button> e : presetButtons.entrySet()) {
            boolean on = e.getKey() == preset;
            GradientDrawable d = round(on ? PINK : CARD, 14);
            if (!on) d.setStroke(dp(1), CARD2);
            e.getValue().setBackground(d);
            e.getValue().setTextColor(on ? Color.WHITE : TEXT);
        }
    }

    private String presetLabel() {
        return preset != null ? preset.label : "Özel";
    }

    private void updateTuneTitle() {
        tuneTitle.setText("AYARLAR  •  " + presetLabel());
        pitchS.setTitle(settings.isAuto()
                ? "Perde ince ayarı (otomatik ~" + Math.round(settings.targetHz) + " Hz üstüne)"
                : "Ses perdesi (ton)");
    }

    /** Profil veya ton değişti: canlıya anında uygula, kayıtlı sesi yeniden işle. */
    private void onVoiceChanged(boolean debounce) {
        if (live != null && live.isRunning()) {
            live.setVoice(settings);
            return;
        }
        if (source != null) {
            ui.removeCallbacks(reprocessRunnable);
            ui.postDelayed(reprocessRunnable, debounce ? 350 : 0);
        }
    }

    // ------------------------------------------------------------------ Kayıt

    private void toggleRecord() {
        if (recorder != null) {
            finishRecording();
            return;
        }
        player.stop();
        clearResult();
        recorder = new Recorder(SR, MAX_SECONDS);
        try {
            recorder.start(new Recorder.Listener() {
                @Override public void onLevel(float level, float sec) {
                    ui.post(() -> {
                        recordLevel.setProgress((int) (Math.min(1f, level * 1.5f) * 100));
                        recordStatus.setText(String.format(Locale.US, "Kaydediliyor…  %s", time(sec)));
                    });
                }
                @Override public void onAutoStop() { ui.post(MainActivity.this::finishRecording); }
            });
        } catch (Exception e) {
            recorder = null;
            toast(e.getMessage());
            return;
        }
        keepScreen(true);
        recordBtn.setText("■ DURDUR");
        recordBtn.setBackground(round(0xFFFF5A5A, 18));
    }

    private void finishRecording() {
        if (recorder == null) return;
        float[] data = recorder.stop();
        recorder = null;
        keepScreen(false);
        recordBtn.setText("● YENİDEN KAYDET");
        recordBtn.setBackground(round(PINK, 18));
        recordLevel.setProgress(0);
        if (data.length < SR / 4) {
            recordStatus.setText("Kayıt çok kısa, tekrar dene.");
            return;
        }
        recordStatus.setText("Kayıt: " + time(data.length / (float) SR));
        setSource(data);
    }

    // ------------------------------------------------------------------ Canlı

    private void toggleLive() {
        if (live != null && live.isRunning()) {
            stopLive(true);
            return;
        }
        player.stop();
        clearResult();
        final LiveEngine engine = new LiveEngine(SR, MAX_SECONDS);
        live = engine;
        live.setVoice(settings);
        live.start(new LiveEngine.Listener() {
            @Override public void onLevel(float level, float sec) {
                ui.post(() -> {
                    liveLevel.setProgress((int) (Math.min(1f, level * 1.5f) * 100));
                    float f0 = engine.estimatedF0();
                    String f = f0 > 0 ? "  •  sesin ~" + Math.round(f0) + " Hz" : "  •  sesin ölçülüyor…";
                    liveStatus.setText("Canlı  •  " + time(sec) + f + "\nDurdurunca kaydedebilirsin.");
                });
            }
            @Override public void onError(String msg) {
                ui.post(() -> { toast(msg); stopLive(false); });
            }
        });
        keepScreen(true);
        liveBtn.setText("■ CANLIYI DURDUR");
        liveBtn.setBackground(round(0xFFFF5A5A, 18));
        liveBtn.setTextColor(Color.WHITE);
    }

    private void stopLive(boolean keepResult) {
        if (live == null) return;
        live.stop();
        keepScreen(false);
        liveBtn.setText("⚡ CANLIYI BAŞLAT");
        liveBtn.setBackground(round(CYAN, 18));
        liveBtn.setTextColor(BG);
        liveLevel.setProgress(0);
        float[] in = live.recordedInput();
        float[] out = live.recordedOutput();
        live = null;
        liveStatus.setText("Durdu. Konuşmanın kaydı aşağıda.");
        if (keepResult && in.length > SR / 2) {
            source = in;
            sourceF0 = -1f;
            processed = out;
            processGen++;
            resultCard.setVisibility(View.VISIBLE);
            processBar.setProgress(100);
            resultStatus.setText("Canlı oturum hazır (" + time(out.length / (float) SR) + "). Profili değiştirirsen yeniden işlenir.");
            setResultButtons(true);
        }
    }

    // ------------------------------------------------------------------ Dosya

    private void pickFile() {
        player.stop();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/*"});
        try {
            startActivityForResult(i, REQ_FILE);
        } catch (Exception e) {
            toast("Dosya seçici açılamadı");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final String name = fileName(uri);
        clearResult();
        fileStatus.setText("Açılıyor: " + name);
        fileBtn.setEnabled(false);
        new Thread(() -> {
            try {
                AudioDecoder.Result r = AudioDecoder.decode(this, uri, SR, MAX_SECONDS);
                ui.post(() -> {
                    fileBtn.setEnabled(true);
                    if (r.pcm.length < SR / 4) {
                        fileStatus.setText("Dosyada yeterli ses yok: " + name);
                        return;
                    }
                    fileStatus.setText("📄 " + name + "  •  " + time(r.pcm.length / (float) SR)
                            + (r.truncated ? "  (ilk 3 dk)" : ""));
                    setSource(r.pcm);
                });
            } catch (Throwable e) {
                ui.post(() -> {
                    fileBtn.setEnabled(true);
                    fileStatus.setText("Dosya okunamadı: " + (e.getMessage() == null ? "desteklenmeyen biçim" : e.getMessage()));
                });
            }
        }, "Decode").start();
    }

    private String fileName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) { }
        String s = uri.getLastPathSegment();
        return s == null ? "dosya" : s;
    }

    // ------------------------------------------------------------------ İşleme

    private void setSource(float[] data) {
        source = data;
        sourceF0 = -1f;
        processed = null;
        resultCard.setVisibility(View.VISIBLE);
        reprocess();
    }

    private void reprocess() {
        if (source == null) return;
        player.stop();
        final int gen = ++processGen;
        final float[] src = source;
        final VoiceSettings vs = settings;
        final String label = presetLabel();
        final float knownF0 = sourceF0;
        processed = null;
        setResultButtons(false);
        processBar.setProgress(0);
        resultStatus.setText("İşleniyor…");
        new Thread(() -> {
            try {
                final float f0 = knownF0 >= 0f ? knownF0 : PsolaShifter.medianF0(src, SR);
                ui.post(() -> { if (source == src) sourceF0 = f0; });
                float[] out = VoiceProcessor.process(src, SR, vs, f0, f -> ui.post(() -> {
                    if (gen == processGen) processBar.setProgress((int) (f * 100));
                }));
                ui.post(() -> {
                    if (gen != processGen) return;
                    processed = out;
                    processBar.setProgress(100);
                    String info = "Hazır: " + label + "  •  " + time(out.length / (float) SR);
                    if (f0 > 0) {
                        float res = f0 * VoiceSettings.ratio(vs.totalSemitones(f0));
                        info += "\nSenin sesin ~" + Math.round(f0) + " Hz → yeni ses ~" + Math.round(res) + " Hz";
                    }
                    resultStatus.setText(info);
                    setResultButtons(true);
                });
            } catch (OutOfMemoryError e) {
                ui.post(() -> { if (gen == processGen) resultStatus.setText("Bellek yetmedi, daha kısa bir ses dene."); });
            }
        }, "Process").start();
    }

    private void setResultButtons(boolean enabled) {
        for (Button b : new Button[]{playOrigBtn, playNewBtn, saveBtn, shareBtn}) {
            b.setEnabled(enabled);
            b.setAlpha(enabled ? 1f : 0.4f);
        }
        playOrigBtn.setEnabled(source != null);
        playOrigBtn.setAlpha(source != null ? 1f : 0.4f);
        resetPlayLabels();
    }

    private void clearResult() {
        player.stop();
        processGen++;
        source = null;
        processed = null;
        if (resultCard != null) resultCard.setVisibility(View.GONE);
    }

    // ------------------------------------------------------------------ Çalma / Kaydet / Paylaş

    private boolean playingOriginal;

    private void togglePlay(boolean original) {
        if (player.isPlaying() && playingOriginal == original) {
            player.stop();
            resetPlayLabels();
            return;
        }
        float[] data = original ? source : processed;
        if (data == null) return;
        playingOriginal = original;
        resetPlayLabels();
        (original ? playOrigBtn : playNewBtn).setText("■ Durdur");
        player.play(data, new Player.Listener() {
            @Override public void onProgress(float f) { }
            @Override public void onDone() { ui.post(MainActivity.this::resetPlayLabels); }
        });
    }

    private void resetPlayLabels() {
        if (!player.isPlaying()) {
            playOrigBtn.setText("▶ Orijinal");
            playNewBtn.setText("▶ Yeni Ses");
        } else {
            playOrigBtn.setText(playingOriginal ? "■ Durdur" : "▶ Orijinal");
            playNewBtn.setText(playingOriginal ? "▶ Yeni Ses" : "■ Durdur");
        }
    }

    private String outName() {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String p = preset != null ? preset.name().toLowerCase(Locale.US) : "ozel";
        return "ses_" + p + "_" + ts + ".wav";
    }

    private void save() {
        final float[] data = processed;
        if (data == null) return;
        final String name = outName();
        saveBtn.setEnabled(false);
        new Thread(() -> {
            String msg;
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = getContentResolver();
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav");
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/SesDegistirici");
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    Uri uri = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
                    if (uri == null) throw new IllegalStateException("Kaydedilemedi");
                    try (OutputStream os = cr.openOutputStream(uri)) {
                        if (os == null) throw new IllegalStateException("Kaydedilemedi");
                        Wav.write(os, data, SR);
                    }
                    v.clear();
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    cr.update(uri, v, null, null);
                    msg = "Kaydedildi: Müzik/SesDegistirici/" + name;
                } else {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
                    if (dir == null) dir = getFilesDir();
                    File f = new File(dir, name);
                    try (OutputStream os = new FileOutputStream(f)) { Wav.write(os, data, SR); }
                    msg = "Kaydedildi: " + f.getAbsolutePath();
                }
            } catch (Exception e) {
                msg = "Kaydetme hatası: " + e.getMessage();
            }
            final String m = msg;
            ui.post(() -> { saveBtn.setEnabled(true); toast(m); });
        }, "Save").start();
    }

    private void share() {
        final float[] data = processed;
        if (data == null) return;
        shareBtn.setEnabled(false);
        new Thread(() -> {
            try {
                File dir = new File(getCacheDir(), "share");
                if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Klasör oluşturulamadı");
                File[] old = dir.listFiles();
                if (old != null) for (File o : old) //noinspection ResultOfMethodCallIgnored
                    o.delete();
                File f = new File(dir, outName());
                try (OutputStream os = new FileOutputStream(f)) { Wav.write(os, data, SR); }
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", f);
                ui.post(() -> {
                    shareBtn.setEnabled(true);
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("audio/wav");
                    s.putExtra(Intent.EXTRA_STREAM, uri);
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, "Sesi paylaş"));
                });
            } catch (Exception e) {
                ui.post(() -> { shareBtn.setEnabled(true); toast("Paylaşılamadı: " + e.getMessage()); });
            }
        }, "Share").start();
    }

    // ------------------------------------------------------------------ İzin & yaşam döngüsü

    private void withMic(Runnable action) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action.run();
        } else {
            pendingMicAction = action;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_MIC) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (pendingMicAction != null) pendingMicAction.run();
        } else {
            toast("Mikrofon izni gerekli");
        }
        pendingMicAction = null;
    }

    private void stopEverything() {
        player.stop();
        if (recorder != null) finishRecording();
        if (live != null) stopLive(false);
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.stop();
        if (live != null) stopLive(true);
        if (recorder != null) finishRecording();
        resetPlayLabels();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
    }

    private void keepScreen(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ------------------------------------------------------------------ Yardımcılar

    private static String time(float sec) {
        int s = (int) sec;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = vertical();
        l.setBackground(round(CARD, 18));
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        return l;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s, 12, MUTED, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(dp(4), dp(20), 0, dp(6));
        return t;
    }

    private Button bigButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(color == CYAN ? BG : Color.WHITE);
        b.setBackground(round(color, 18));
        b.setMinHeight(dp(60));
        b.setStateListAnimator(null);
        return b;
    }

    private Button smallButton(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        b.setBackground(round(bg, 14));
        b.setStateListAnimator(null);
        return b;
    }

    private ProgressBar levelBar() {
        ProgressBar p = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(100);
        p.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));
        return p;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(14);
        return lp;
    }

    private LinearLayout.LayoutParams levelParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        lp.setMargins(0, dp(12), 0, dp(8));
        return lp;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        return lp;
    }

    // ------------------------------------------------------------------ Kaydırıcı

    private interface FloatSetter {
        void set(float v);
    }

    /** Başlık + değer + SeekBar + iki uç açıklaması. */
    private final class Slider {
        private final float min, step;
        private final String unit;
        private String title;
        private final TextView label;
        private final SeekBar bar;
        private float value;

        Slider(LinearLayout parent, String title, float min, float max, float step,
               String unit, String left, String right, FloatSetter setter) {
            this.min = min;
            this.step = step;
            this.unit = unit;
            this.title = title;
            label = text("", 14, TEXT, false);
            label.setPadding(0, dp(14), 0, 0);
            parent.addView(label);
            bar = new SeekBar(MainActivity.this);
            bar.setMax(Math.round((max - min) / step));
            bar.setPadding(dp(10), dp(10), dp(10), dp(4));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(PINK));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int prog, boolean fromUser) {
                    value = Slider.this.min + prog * Slider.this.step;
                    show();
                    if (fromUser) {
                        setter.set(value);
                        onSliderChanged();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar sb) { }
                @Override public void onStopTrackingTouch(SeekBar sb) { }
            });
            parent.addView(bar, matchWrap());
            LinearLayout hints = horizontal();
            TextView l = text(left, 11, MUTED, false);
            TextView r = text(right, 11, MUTED, false);
            r.setGravity(Gravity.END);
            hints.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hints.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            parent.addView(hints, matchWrap());
        }

        void set(float v) {
            value = v;
            bar.setProgress(Math.round((v - min) / step));
            show();
        }

        void setTitle(String t) {
            title = t;
            show();
        }

        private void show() {
            String num = step < 1f ? String.format(Locale.US, "%+.1f", value) : String.format(Locale.US, "%+d", Math.round(value));
            label.setText(title + ":  " + num + (unit.isEmpty() ? "" : " " + unit));
        }
    }
}
