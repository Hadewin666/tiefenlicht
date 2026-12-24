package io.github.hadewin666.tiefenlicht;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Turns app icons into light: the shape stays, the colours become a hologram. */
final class IconForge {
    private static final int TOP = 0xFFE8FFFB, BOTTOM = 0xFF54E2D8;

    private IconForge() {}

    static Bitmap forge(Drawable d, int px, boolean holo) {
        if (!holo) return draw(d, px, 0);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            if (Build.VERSION.SDK_INT >= 33 && a.getMonochrome() != null) {
                Bitmap b = draw(a.getMonochrome(), px, bleed(px));
                if (coverage(pixels(b)) > 0.01f) return toLight(b, false);
            }
            if (a.getForeground() != null) {
                Bitmap b = draw(a.getForeground(), px, bleed(px));
                float c = coverage(pixels(b));
                if (c > 0.02f && c < 0.8f) return toLight(b, true);
            }
        }
        Bitmap b = draw(d, px, 0);
        return d instanceof AdaptiveIconDrawable || coverage(pixels(b)) > 0.7f ? glyphFromPlate(b) : toLight(b, true);
    }

    /** Adaptive layers are 108 units wide, of which the middle 72 are visible. */
    private static int bleed(int px) {
        return Math.round(px * AdaptiveIconDrawable.getExtraInsetFraction());
    }

    private static Bitmap draw(Drawable d, int px, int bleed) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        d.setBounds(-bleed, -bleed, px + bleed, px + bleed);
        d.draw(new Canvas(b));
        return b;
    }

    private static int[] pixels(Bitmap b) {
        int[] p = new int[b.getWidth() * b.getHeight()];
        b.getPixels(p, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return p;
    }

    private static float coverage(int[] p) {
        int n = 0;
        for (int c : p) if ((c >>> 24) > 100) n++;
        return n / (float) p.length;
    }

    private static float lum(int c) {
        return (0.30f * Color.red(c) + 0.59f * Color.green(c) + 0.11f * Color.blue(c)) / 255f;
    }

    /** Keeps the silhouette. With shades, bright and dark parts stay apart. */
    private static Bitmap toLight(Bitmap b, boolean shades) {
        int[] p = pixels(b);
        float lo = 1, hi = 0;
        for (int c : p) {
            if ((c >>> 24) < 128) continue;
            float l = lum(c);
            lo = Math.min(lo, l);
            hi = Math.max(hi, l);
        }
        int top = Tint.fresh(TOP), bottom = Tint.fresh(BOTTOM);
        boolean flat = !shades || hi - lo < 0.18f;
        int w = b.getWidth();
        for (int i = 0; i < p.length; i++) {
            float a = (p[i] >>> 24) / 255f;
            float n = flat ? 1 : Math.max(0, Math.min(1, (lum(p[i]) - lo) / (hi - lo)));
            p[i] = light(top, bottom, a * (0.28f + 0.72f * n), n, (i / w) / (float) w);
        }
        b.setPixels(p, 0, w, 0, 0, w, w);
        return b;
    }

    /** For icons that fill their whole plate: whatever differs from the plate is the glyph. */
    private static Bitmap glyphFromPlate(Bitmap b) {
        int[] p = pixels(b);
        int w = b.getWidth();
        long r = 0, g = 0, bl = 0;
        int n = 0;
        // Sample the plate just inside the edge, at half height and half width.
        for (int k = -w / 8; k <= w / 8; k++) {
            int in = w / 14, m = w / 2 + k;
            int[] at = {m * w + in, m * w + w - 1 - in, in * w + m, (w - 1 - in) * w + m};
            for (int i : at) {
                if ((p[i] >>> 24) < 200) continue;
                r += Color.red(p[i]);
                g += Color.green(p[i]);
                bl += Color.blue(p[i]);
                n++;
            }
        }
        if (n == 0) return toLight(b, true);
        int top = Tint.fresh(TOP), bottom = Tint.fresh(BOTTOM);
        float pr = r / (float) n, pg = g / (float) n, pb = bl / (float) n;
        for (int i = 0; i < p.length; i++) {
            float a = (p[i] >>> 24) / 255f;
            float d = (Math.abs(Color.red(p[i]) - pr) + Math.abs(Color.green(p[i]) - pg) + Math.abs(Color.blue(p[i]) - pb)) / 255f;
            float v = Math.max(0, Math.min(1, (d - 0.06f) * 1.6f));
            p[i] = light(top, bottom, a * (0.14f + 0.86f * v), v, (i / w) / (float) w);
        }
        b.setPixels(p, 0, w, 0, 0, w, w);
        return b;
    }

    /** Almost white at the top, the accent colour towards the bottom. */
    private static int light(int hi, int lo, float alpha, float bright, float y) {
        float k = Math.min(1, 0.35f + 0.75f * y + 0.35f * (1 - bright));
        int r = Math.round(Color.red(hi) + (Color.red(lo) - Color.red(hi)) * k);
        int g = Math.round(Color.green(hi) + (Color.green(lo) - Color.green(hi)) * k);
        int b = Math.round(Color.blue(hi) + (Color.blue(lo) - Color.blue(hi)) * k);
        return Math.round(255 * alpha) << 24 | r << 16 | g << 8 | b;
    }
}
