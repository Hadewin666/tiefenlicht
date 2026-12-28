package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * The third look, in the colours of the Esperanto flag: the green star floats above a map of the world
 * and is filled as far as the battery is charged.
 */
final class Flag {
    static final int WHITE = 0xF7F8F0, GREEN = 0x00A04A, DARK = 0x07502C, NIGHT = 0x032D18, WRITING = 0x0B2E1B, LOW = 0xFFC75A;
    private static final int[] LIT = {0x2CC46C, 0x07793A}, EMPTY = {0xFBFDF8, 0xBCD6C1};
    private static final float TURN = (float) (2 * Math.PI), INNER = .42f, DEEP = .26f;
    private static Typeface thin, regular, strong;

    /** Coasts of the continents, very coarse: longitude and latitude in turn. After Natural Earth, public domain. */
    private static final int[][] LAND = {
            {-180, -85, -135, -74, -104, -73, -69, -73, -77, -77, -60, -82, -29, -80, -10, -71, 29, -70, 56, -66, 69, -68, 114, -66, 145, -67, 171, -72, 160, -81, 178, -84, 180, -90, -180, -90},
            {174, -42, 169, -47, 167, -45, 171, -43, 173, -40},
            {50, -15, 47, -25, 44, -25, 44, -16, 49, -12},
            {146, -19, 153, -25, 150, -37, 141, -38, 131, -31, 118, -35, 113, -24, 123, -16, 132, -11, 141, -17, 143, -11},
            {134, -3, 138, -2, 145, -4, 149, -9, 143, -9},
            {124, 0, 120, 0, 123, -5, 119, -3, 121, 1},
            {106, -6, 103, -4, 95, 5, 97, 5, 104, 0},
            {116, -4, 110, -3, 109, 0, 117, 7, 119, 5},
            {141, 36, 136, 33, 135, 35, 136, 36, 142, 39},
            {-2, 58, 1, 51, -6, 50, -4, 55, -6, 57},
            {180, 69, 180, 65, 164, 60, 157, 51, 155, 55, 164, 61, 142, 59, 135, 55, 141, 53, 135, 43, 128, 40, 118, 39, 122, 30, 116, 23, 106, 19, 109, 12, 105, 10, 100, 13, 98, 8, 97, 17, 91, 23, 80, 16, 78, 8, 73, 21, 66, 25, 61, 25, 48, 30, 52, 24, 60, 22, 58, 19, 43, 13, 43, 17, 35, 28, 33, 29, 39, 16, 44, 10, 51, 12, 47, 3, 39, -6, 41, -15, 35, -20, 35, -24, 28, -33, 20, -35, 12, -17, 14, -12, 9, -1, 10, 3, 4, 6, -8, 4, -17, 12, -17, 21, -6, 36, 10, 37, 11, 33, 19, 30, 21, 33, 34, 31, 36, 36, 28, 37, 26, 39, 41, 43, 31, 47, 29, 41, 15, 40, 9, 44, 3, 43, -2, 37, -9, 37, -9, 43, -2, 43, -2, 49, 9, 54, 21, 55, 21, 63, 16, 56, 5, 62, 19, 70, 40, 68, 35, 64, 87, 75, 161, 69},
            {180, 72, 180, 71, 179, 71},
            {-86, 67, -93, 62, -92, 57, -77, 57, -78, 62, -65, 60, -56, 52, -66, 50, -64, 46, -70, 44, -76, 36, -84, 30, -95, 29, -98, 22, -94, 18, -87, 22, -89, 16, -83, 15, -81, 9, -71, 11, -62, 11, -53, 5, -49, 0, -35, -5, -42, -23, -68, -46, -71, -54, -76, -47, -71, -32, -70, -18, -76, -15, -81, -5, -77, 4, -80, 8, -95, 16, -103, 18, -106, 23, -124, 39, -125, 48, -134, 58, -147, 61, -158, 58, -168, 66, -157, 71, -137, 69, -128, 70},
            {-108, 73, -101, 70, -113, 69, -117, 70, -118, 73},
            {-82, 74, -62, 67, -66, 62, -73, 67, -89, 70},
            {-12, 81, -22, 71, -48, 61, -59, 76, -73, 78, -35, 84}
    };

    /** Round app, and the ring inside its rim. */
    final Path disc = new Path(), rim = new Path();
    final PorterDuffColorFilter dark = new PorterDuffColorFilter(0xFF000000 | DARK, PorterDuff.Mode.SRC_IN);
    final PorterDuffColorFilter white = new PorterDuffColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
    final Shader plate = new LinearGradient(0, -1, 0, 1, 0xFFFFFFFF, 0xFFD5E4D5, Shader.TileMode.CLAMP);
    final Shader plateHot = new LinearGradient(0, -1, 0, 1, 0xFF1FB55F, 0xFF078040, Shader.TileMode.CLAMP);
    final Shader glow = new RadialGradient(0, 0, 1, new int[]{0x9978FFAA, 0x3378FFAA, 0x0078FFAA}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);

    private final float dp;
    private final Path work = new Path();
    /** The coasts on the map, which fills the unit circle. */
    private final float[][] coast = new float[LAND.length][];

    Flag(float dp) {
        this.dp = dp;
        disc.addCircle(0, 0, 1, Path.Direction.CW);
        rim.addCircle(0, 0, .85f, Path.Direction.CW);
        for (int i = 0; i < LAND.length; i++) {
            coast[i] = new float[LAND[i].length];
            for (int k = 0; k < LAND[i].length; k += 2) {
                double t = slope(LAND[i][k + 1]);
                coast[i][k] = (float) (LAND[i][k] / 180.0 * Math.cos(t));
                coast[i][k + 1] = (float) Math.sin(t);
            }
        }
    }

    /** Auxiliary angle of the Mollweide projection. Seen at an angle its circle becomes the usual oval map. */
    private static double slope(int latitude) {
        double f = Math.toRadians(latitude), t = f;
        if (Math.abs(latitude) > 89) return Math.signum(f) * Math.PI / 2;
        for (int i = 0; i < 12; i++) t -= (2 * t + Math.sin(2 * t) - Math.PI * Math.sin(f)) / (2 + 2 * Math.cos(2 * t));
        return t;
    }

    private static Typeface font(Context c, int weight) {
        Typeface t = new Typeface.Builder(c.getAssets(), "josefinsans.ttf").setFontVariationSettings("'wght' " + weight).build();
        return t != null ? t : Typeface.DEFAULT;
    }

    static Typeface thin(Context c) {
        if (thin == null) thin = font(c, 300);
        return thin;
    }

    static Typeface regular(Context c) {
        if (regular == null) regular = font(c, 400);
        return regular;
    }

    static Typeface strong(Context c) {
        if (strong == null) strong = font(c, 600);
        return strong;
    }

    // ---- Background ---------------------------------------------------------------------

    /** Broad rays from the star. */
    void rays(Path deco, float x, float y, float far) {
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            deco.moveTo(x, y);
            deco.lineTo(x + far * (float) Math.sin(a - .16), y - far * (float) Math.cos(a - .16));
            deco.lineTo(x + far * (float) Math.sin(a + .16), y - far * (float) Math.cos(a + .16));
            deco.close();
        }
    }

    // ---- World --------------------------------------------------------------------------

    private void put(Space s, float r, float x, float north, float sin, float cos, boolean start) {
        s.project((x * cos - north * sin) * r, 0, (-north * cos - x * sin) * r);
        if (start) work.moveTo(s.sx, s.sy);
        else work.lineTo(s.sx, s.sy);
    }

    /** The map lies flat inside the ring, north is at the back. */
    void world(Canvas c, Space s, Paint p, float r, float turn, float fade) {
        float sin = (float) Math.sin(turn), cos = (float) Math.cos(turn);
        work.rewind();
        for (int i = 0; i < 48; i++) put(s, r, (float) Math.sin(i * TURN / 48), (float) Math.cos(i * TURN / 48), sin, cos, i == 0);
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(0x0B6A3B, fade));
        c.drawPath(work, p);
        work.rewind();
        for (int m = -120; m <= 120; m += 60) {
            for (int i = 0; i <= 16; i++) {
                double t = Math.PI * (i / 16.0 - .5);
                put(s, r, (float) (m / 180.0 * Math.cos(t)), (float) Math.sin(t), sin, cos, i == 0);
            }
        }
        for (int l = -60; l <= 60; l += 30) {
            double t = slope(l);
            put(s, r, -(float) Math.cos(t), (float) Math.sin(t), sin, cos, true);
            put(s, r, (float) Math.cos(t), (float) Math.sin(t), sin, cos, false);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(.8f * dp);
        p.setColor(HoloView.raw(WHITE, fade * .28f));
        c.drawPath(work, p);
        work.rewind();
        for (float[] land : coast) {
            for (int k = 0; k < land.length; k += 2) put(s, r, land[k], land[k + 1], sin, cos, k == 0);
            work.close();
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(0xDDEFDC, fade * .92f));
        c.drawPath(work, p);
    }

    /** White ring with small stars that turn along. */
    void band(Canvas c, Space s, Paint p, boolean front, float r, float yaw, float fade) {
        float in = r * .93f, out = r * 1.09f;
        float from = front ? -90 : 90;
        for (int pass = front ? 0 : 1; pass < 2; pass++) {
            // First the outer wall, then the top.
            work.rewind();
            for (int i = 0; i <= 30; i++) arc(s, out, 0, from + 6 * i, i == 0);
            for (int i = 30; i >= 0; i--) arc(s, pass == 0 ? out : in, pass == 0 ? -r * .055f : 0, from + 6 * i, false);
            work.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(HoloView.raw(pass == 0 ? 0x8DB99B : front ? WHITE : 0xB9D1BD, fade));
            c.drawPath(work, p);
        }
        work.rewind();
        for (int i = 0; i < 24; i++) {
            double a = i * TURN / 24 + yaw;
            if (Math.cos(a) >= 0 != front) continue;
            float x = r * 1.01f * (float) Math.sin(a), z = r * 1.01f * (float) Math.cos(a), big = r * (i % 3 == 0 ? .052f : .016f);
            int n = i % 3 == 0 ? 10 : 6;
            for (int k = 0; k < n; k++) {
                double b = k * TURN / n + a;
                float rr = n == 10 && k % 2 == 1 ? big * INNER : big;
                s.project(x + rr * (float) Math.sin(b), 0, z + rr * (float) Math.cos(b));
                if (k == 0) work.moveTo(s.sx, s.sy);
                else work.lineTo(s.sx, s.sy);
            }
            work.close();
        }
        p.setColor(HoloView.raw(GREEN, fade));
        c.drawPath(work, p);
    }

    private void arc(Space s, float r, float y, float deg, boolean start) {
        double a = Math.toRadians(deg);
        s.project(r * (float) Math.sin(a), y, r * (float) Math.cos(a));
        if (start) work.moveTo(s.sx, s.sy);
        else work.lineTo(s.sx, s.sy);
    }

    // ---- Star ---------------------------------------------------------------------------

    /**
     * A star with raised middle, seen from the front and turned a little.
     *
     * @param charge how far it is green, from the bottom up
     */
    void star(Canvas c, Space s, Paint p, float x, float y, float r, float turn, float charge, float fade) {
        s.look(x, y, r * 7, 0, turn);
        float lowest = (float) Math.cos(Math.PI / 5), level = y + r * lowest - r * (1 + lowest) * charge;
        // The back half shows as a dark edge while the star is turned.
        facets(c, s, p, r, -DEEP, turn, null, fade);
        if (charge < 1) {
            c.save();
            c.clipRect(x - 2 * r, y - 2 * r, x + 2 * r, level);
            facets(c, s, p, r, DEEP, turn, EMPTY, fade);
            c.restore();
        }
        c.save();
        c.clipRect(x - 2 * r, level, x + 2 * r, y + 2 * r);
        facets(c, s, p, r, DEEP, turn, LIT, fade);
        c.restore();
        work.rewind();
        for (int i = 0; i < 10; i++) corner(s, r, i, i == 0);
        work.close();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(1.8f * dp);
        p.setColor(HoloView.raw(0xFFFFFF, fade));
        c.drawPath(work, p);
        p.setStrokeJoin(Paint.Join.MITER);
    }

    private void corner(Space s, float r, int i, boolean start) {
        double a = i * Math.PI / 5;
        float rr = i % 2 == 0 ? r : r * INNER;
        s.project(rr * (float) Math.sin(a), rr * (float) Math.cos(a), 0);
        if (start) work.moveTo(s.sx, s.sy);
        else work.lineTo(s.sx, s.sy);
    }

    /** The ten triangles between the rim and the middle, each with its own light. */
    private void facets(Canvas c, Space s, Paint p, float r, float deep, float turn, int[] colours, float fade) {
        float st = (float) Math.sin(turn), ct = (float) Math.cos(turn);
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5, b = a + Math.PI / 5;
            float ra = i % 2 == 0 ? 1 : INNER, rb = i % 2 == 0 ? INNER : 1;
            float ax = ra * (float) Math.sin(a), ay = ra * (float) Math.cos(a), bx = rb * (float) Math.sin(b), by = rb * (float) Math.cos(b);
            // Normal of the plane through both corners and the raised middle
            float nx = deep * (by - ay), ny = -deep * (bx - ax), nz = ax * by - ay * bx;
            if (nz < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            float lx = nx * ct + nz * st, lz = nz * ct - nx * st;
            float light = Math.max(0, Math.min(1, .46f + (-.62f * lx + .52f * ny + .34f * lz - .30f * nz) / len));
            work.rewind();
            corner(s, r, i, true);
            corner(s, r, i + 1, false);
            s.project(0, 0, deep * r);
            work.lineTo(s.sx, s.sy);
            work.close();
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(.5f * dp);
            p.setColor(HoloView.raw(colours == null ? 0x063D22 : mix(colours[1], colours[0], light), fade));
            c.drawPath(work, p);
        }
    }

    private static int mix(int a, int b, float t) {
        int r = 0;
        for (int k = 0; k < 24; k += 8) r |= Math.round((a >> k & 255) + ((b >> k & 255) - (a >> k & 255)) * t) << k;
        return r;
    }

    /** A flat green star, as on the flag. */
    void mark(Canvas c, Paint p, float x, float y, float r, int color) {
        work.rewind();
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            float rr = i % 2 == 0 ? r : r * INNER;
            float px = x + rr * (float) Math.sin(a), py = y - rr * (float) Math.cos(a);
            if (i == 0) work.moveTo(px, py);
            else work.lineTo(px, py);
        }
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(work, p);
    }

    // ---- Cards --------------------------------------------------------------------------

    void card(Canvas c, Paint p, float l, float t, float r, float b, float round, float fade) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(NIGHT, fade * .8f));
        c.drawRoundRect(l + dp, t + 3 * dp, r + dp, b + 3 * dp, round, round, p);
        p.setColor(HoloView.raw(WHITE, fade));
        c.drawRoundRect(l, t, r, b, round, round, p);
    }

    /** The sheet with all apps carries the flag at its top: white field with the star, the rest green. */
    void sheet(Canvas c, Paint p, float l, float t, float r, float b, float head, float fade) {
        float round = 14 * dp;
        card(c, p, l, t, r, b, round, fade);
        work.rewind();
        work.addRoundRect(l, t, r, head, new float[]{0, 0, round, round, 0, 0, 0, 0}, Path.Direction.CW);
        c.save();
        c.clipRect(l + (head - t), t, r, head);
        p.setColor(HoloView.raw(GREEN, fade));
        c.drawPath(work, p);
        c.restore();
        mark(c, p, l + (head - t) / 2, (t + head) / 2 + 2 * dp, (head - t) * .36f, HoloView.raw(GREEN, fade));
    }
}
