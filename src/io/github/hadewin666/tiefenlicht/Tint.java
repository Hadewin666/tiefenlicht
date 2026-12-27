package io.github.hadewin666.tiefenlicht;

import android.graphics.Color;
import android.util.SparseIntArray;

/**
 * The chosen colours. All drawing code uses the original palette of sea green and copper; this turns it
 * into the chosen light. Sea green follows the part that is being drawn, copper always follows the ring.
 */
final class Tint {
    /** The parts that have a colour of their own. */
    static final int BACK = 0, RING = 1, FIGURE = 2, SIGNS = 3, PARTS = 4;
    static final String[] PART_NAMES = {"Hintergrund", "Ring", "Motiv", "Symbole"};
    /** Saved as numbers, so only ever add at the end. */
    static final String[] NAMES = {"Meer", "Eis", "Violett", "Magenta", "Glut", "Gold", "Grün", "Silber", "Kupfer", "Schwarz"};
    static final int SEA = 0, EMBER = 4, GOLD = 5, COPPER = 8, BLACK = 9;
    private static final float[] HUE = {178, 212, 264, 318, 8, 44, 128, 200, 26, 200};
    private static final float[] SATURATION = {1, 1, .92f, .95f, 1.05f, 1.05f, 1, .14f, 1, .15f};
    private static final int HIGHLIGHT = 0xFFB968;

    private static final int[] chosen = {SEA, COPPER, SEA, SEA};
    private static volatile int signs = SEA;
    private static int part = SIGNS;
    /** The notebook knows only ivory, black and red, whatever colours are chosen for the city. */
    private static volatile boolean ink;
    private static final int RED = 0xF2524A;
    /** The drawing asks for the same few colours all the time. */
    private static final SparseIntArray[] known = new SparseIntArray[PARTS];

    static {
        for (int i = 0; i < PARTS; i++) known[i] = new SparseIntArray();
    }

    private Tint() {}

    static void choose(int[] colours) {
        choose(colours, false);
    }

    static void choose(int[] colours, boolean notebook) {
        ink = notebook;
        for (int i = 0; i < PARTS; i++) {
            chosen[i] = offered(i, colours[i]) ? colours[i] : i == RING ? COPPER : SEA;
            known[i].clear();
        }
        signs = chosen[SIGNS];
    }

    /** Black writing on a black background would help nobody. */
    static boolean offered(int part, int colour) {
        return colour >= 0 && colour < (part == BACK || part == RING ? NAMES.length : BLACK);
    }

    /** Sea green belongs to this part until told otherwise. Main thread only, like all drawing. */
    static void use(int p) {
        part = p;
    }

    /** Drawing colour for a colour of the original palette, alpha included. */
    static int of(int argb) {
        return of(part, argb);
    }

    static int of(int p, int argb) {
        SparseIntArray cache = known[p];
        int at = cache.indexOfKey(argb);
        if (at >= 0) return cache.valueAt(at);
        int c = ink ? paper(argb, p) : shift(argb, chosen[p], chosen[RING], chosen[SIGNS]);
        cache.put(argb, c);
        return c;
    }

    static int[] all(int p, int... argb) {
        int[] r = new int[argb.length];
        for (int i = 0; i < r.length; i++) r[i] = of(p, argb[i]);
        return r;
    }

    /** Colour of the app symbols, for any thread. */
    static int sign(int argb) {
        return ink ? paper(argb, SIGNS) : shift(argb, signs, COPPER, signs);
    }

    /** How the given colour looks. */
    static int sample(int i) {
        return i == COPPER ? 0xFFC98A58 : i == BLACK ? 0xFF14181A : shift(0xFF6FE7E0, i, COPPER, SEA);
    }

    static boolean ink() {
        return ink;
    }

    /** Keeps how bright a colour is and takes the colour out of it. */
    private static int paper(int argb, int p) {
        if ((argb & 0xFFFFFF) == HIGHLIGHT) return argb & 0xFF000000 | RED;
        float[] hsv = new float[3];
        Color.colorToHSV(argb, hsv);
        if (hsv[1] < .02f) return argb;
        hsv[0] = p == BACK ? 350 : 41;
        hsv[1] = p == BACK ? .12f : .07f;
        if (p == BACK) hsv[2] *= .55f;
        return Color.HSVToColor(argb >>> 24, hsv);
    }

    private static int shift(int argb, int sea, int copper, int signs) {
        // Highlights have to stand out from warm symbols, too.
        if ((argb & 0xFFFFFF) == HIGHLIGHT) return signs == EMBER || signs == GOLD || signs == COPPER ? argb & 0xFF000000 | 0x6FE7E0 : argb;
        float[] hsv = new float[3];
        Color.colorToHSV(argb, hsv);
        boolean isSea = hsv[0] >= 150 && hsv[0] <= 215, isCopper = hsv[0] >= 10 && hsv[0] <= 40;
        if (hsv[1] < .02f || !isSea && !isCopper) return argb;
        int from = isSea ? SEA : COPPER, to = isSea ? sea : copper;
        if (from == to) return argb;
        hsv[0] = (HUE[to] + (hsv[0] - HUE[from]) * .4f + 360) % 360;
        hsv[1] = Math.min(1, hsv[1] * SATURATION[to]);
        if (to == BLACK) hsv[2] *= .4f;
        return Color.HSVToColor(argb >>> 24, hsv);
    }
}
