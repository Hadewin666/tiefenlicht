package io.github.hadewin666.tiefenlicht;

import android.graphics.Color;
import android.util.SparseIntArray;

/** The accent colour: turns the sea green of the original palette into the chosen light. Copper stays copper. */
final class Tint {
    static final String[] NAMES = {"Meer", "Eis", "Violett", "Magenta", "Glut", "Gold", "Grün", "Silber"};
    private static final float[] HUE = {0, 212, 264, 318, 8, 44, 128, 200};
    private static final float[] SATURATION = {1, 1, .92f, .95f, 1.05f, 1.05f, 1, .14f};
    private static final int SEA = 0, EMBER = 4, GOLD = 5, HIGHLIGHT = 0xFFB968;
    private static final float ORIGIN = 178;

    private static volatile int accent = SEA;
    /** Only used on the main thread, where the drawing asks for the same few colours all the time. */
    private static final SparseIntArray known = new SparseIntArray();

    private Tint() {}

    static void choose(int i) {
        accent = i >= 0 && i < NAMES.length ? i : SEA;
        known.clear();
    }

    /** Drawing colour for a colour of the original palette, alpha included. */
    static int of(int argb) {
        if (accent == SEA) return argb;
        int at = known.indexOfKey(argb);
        if (at >= 0) return known.valueAt(at);
        int c = shift(argb, accent);
        known.put(argb, c);
        return c;
    }

    static int[] of(int... argb) {
        int[] r = new int[argb.length];
        for (int i = 0; i < r.length; i++) r[i] = of(argb[i]);
        return r;
    }

    /** Like of, but for any thread. */
    static int fresh(int argb) {
        return shift(argb, accent);
    }

    /** How the given accent looks. */
    static int sample(int i) {
        return shift(0xFF6FE7E0, i);
    }

    private static int shift(int argb, int to) {
        if (to == SEA) return argb;
        // Highlights have to stand out from a warm accent, too.
        if ((argb & 0xFFFFFF) == HIGHLIGHT) return to == EMBER || to == GOLD ? argb & 0xFF000000 | 0x6FE7E0 : argb;
        float[] hsv = new float[3];
        Color.colorToHSV(argb, hsv);
        if (hsv[1] < .02f || hsv[0] < 150 || hsv[0] > 215) return argb;
        hsv[0] = (HUE[to] + (hsv[0] - ORIGIN) * .4f + 360) % 360;
        hsv[1] = Math.min(1, hsv[1] * SATURATION[to]);
        return Color.HSVToColor(argb >>> 24, hsv);
    }
}
