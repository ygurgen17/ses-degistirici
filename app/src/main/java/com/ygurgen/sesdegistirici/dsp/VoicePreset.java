package com.ygurgen.sesdegistirici.dsp;

import java.util.ArrayList;
import java.util.List;

/** Hazır ses profilleri: ton kaydırma (yarım ton) + karakter EQ'su. */
public enum VoicePreset {
    NORMAL("Normal", 0),
    KADIN("Kadın", 5),
    ERKEK("Erkek", -5),
    INCE("İnce", 9),
    KALIN("Kalın", -9);

    public final String label;
    public final int semitones;

    VoicePreset(String label, int semitones) {
        this.label = label;
        this.semitones = semitones;
    }

    /** Bu profile ait EQ zincirini yeni (durumsuz) filtrelerle oluşturur. */
    public List<Biquad> buildEq(double sr) {
        List<Biquad> eq = new ArrayList<>();
        switch (this) {
            case KADIN:
                eq.add(Biquad.highPass(sr, 140, 0.707));
                eq.add(Biquad.lowShelf(sr, 300, -3));
                eq.add(Biquad.peak(sr, 3000, 1.0, 3));
                eq.add(Biquad.highShelf(sr, 7000, 2));
                break;
            case ERKEK:
                eq.add(Biquad.highPass(sr, 50, 0.707));
                eq.add(Biquad.lowShelf(sr, 220, 3));
                eq.add(Biquad.highShelf(sr, 5000, -2));
                break;
            case INCE:
                eq.add(Biquad.highPass(sr, 220, 0.707));
                eq.add(Biquad.peak(sr, 2500, 1.0, 2));
                break;
            case KALIN:
                eq.add(Biquad.highPass(sr, 40, 0.707));
                eq.add(Biquad.lowShelf(sr, 180, 4));
                eq.add(Biquad.lowPass(sr, 6500, 0.707));
                break;
            default:
                break;
        }
        return eq;
    }

    public static float ratio(double semitones) {
        return (float) Math.pow(2.0, semitones / 12.0);
    }
}
