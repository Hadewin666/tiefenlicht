package io.github.hadewin666.tiefenlicht;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Arrays;

/**
 * What stands in the middle of the ring: the six-armed city of light or another figure.
 * The centre is lit as far as the battery is charged, four parts around it show the volumes and the brightness.
 * Units: 1 = city radius.
 */
final class City {
    /** Saved as numbers, so only ever add at the end. */
    static final int ATLANTIS = 0, LIFE = 1, POWER = 2, FIR = 3, PYRAMID = 4, WIRES = 5;
    static final String[] NAMES = {"Atlantis", "Lebensbaum", "Strom", "Weihnacht", "Pyramide", "Leitungen"};
    private static final float TURN = (float) (2 * Math.PI), PYLON = .82f;
    private static final int LEAF = 0, RED = 1, GOLD = 2, ACCENT = 3, LIGHT = 4;

    final int motif;
    /** Pairs of height and radius: how wide the centre is where the battery ring goes around it. */
    private float[] profile;
    /** First point of each cable, and one past the last. */
    private static final int CABLES = 22;
    private final int[] cables = new int[CABLES + 1];
    /** Index of the point, radius and kind of each spot of light. */
    private float[] dots = new float[200 * 3];
    private int dn;
    private final Path work = new Path();
    private float[] v = new float[3 * 2048];
    private int[] e = new int[2 * 2048];
    private int[] f = new int[2048];
    private int vn, en, fn;
    /** Arm each point belongs to, -1 for the spire. */
    private int[] arm = new int[2048];
    private int building = -1;
    private int spireEdges;
    private final float[] px, py, pz;
    private final float[][] lines = new float[3][];
    private final int[] count = new int[3];
    private final Path faces = new Path();
    private float top;

    City(int motif) {
        this.motif = motif;
        switch (motif) {
            case LIFE: treeOfLife(); break;
            case POWER: tesla(); break;
            case FIR: fir(); break;
            case PYRAMID: pyramid(); break;
            case WIRES: wires(); break;
            default: atlantis();
        }
        v = Arrays.copyOf(v, vn * 3);
        e = Arrays.copyOf(e, en * 2);
        f = Arrays.copyOf(f, fn * 4);
        arm = Arrays.copyOf(arm, vn);
        dots = Arrays.copyOf(dots, dn * 3);
        px = new float[vn];
        py = new float[vn];
        pz = new float[vn];
        for (int i = 0; i < 3; i++) lines[i] = new float[en * 4];
    }

    private void atlantis() {
        // Centre: a slender spire that narrows in steps.
        prism(0, 0, .17f, .15f, 0, .34f, 8, 0);
        prism(0, 0, .115f, .10f, .34f, .72f, 8, 0);
        prism(0, 0, .07f, .055f, .72f, 1.12f, 8, 0);
        spike(0, 0, .055f, 1.12f, 1.62f, 8, 0);
        top = 1.62f;
        profile = new float[]{0, .13f, top, .13f};
        spireEdges = en;
        for (int k = 0; k < 6; k++) {
            building = k;
            float a = (float) (k * Math.PI / 3);
            pier(a);
            tower(a, .33f, .062f, .30f, .62f, 6);
            tower(a, .55f, .05f, .17f, .38f, 4);
            tower(a, .76f, .036f, .09f, .20f, 4);
            float b = a + (float) Math.PI / 6;
            tower(b, .27f, .045f, .20f, .44f, 4);
            tower(b, .42f, .03f, .07f, .15f, 4);
        }
    }

    /** Eight strands wind around each other as roots, trunk and branches, framed by a circle. */
    private void treeOfLife() {
        float mid = 1.02f;
        for (int s = 0; s < 8; s++) {
            float a = s * TURN / 8;
            int p = polar(a - .5f, .50f, 0);
            p = to(p, polar(a - .3f, .26f, .035f));
            p = to(p, polar(a - .1f, .12f, .13f));
            for (int i = 0; i <= 6; i++) p = to(p, polar(a + i * .38f, .085f - .022f * (float) Math.sin(i * Math.PI / 6), .20f + i * .07f));
            a += 6 * .38f;
            for (int j = 0; j < 3; j++) {
                float b = a + (j - 1) * .42f, up = j == 0 ? -.28f : j == 1 ? .42f : 1.05f;
                float r = .60f * (float) Math.cos(up), y = mid + .40f * (float) Math.sin(up);
                int q = to(p, polar(b, r * .30f, .62f + (y - .62f) * .45f));
                q = to(q, polar(b, r * .66f, .62f + (y - .62f) * .85f));
                q = to(q, polar(b, r, y));
                dot(q, .022f, LEAF);
                for (int k = -1; k <= 1; k++) {
                    int t = to(q, polar(b + k * .17f, r + (k == 0 ? .09f : .03f), y + (k == 0 ? .02f : .075f)));
                    dot(t, k == 0 ? .026f : .018f, LEAF);
                }
            }
        }
        int first = vn;
        for (int i = 0; i < 48; i++) {
            float a = i * TURN / 48;
            vertex(.77f * (float) Math.sin(a), .78f - .77f * (float) Math.cos(a), 0);
            if (i > 0) edge(vn - 2, vn - 1);
        }
        edge(vn - 1, first);
        top = 1.55f;
        profile = new float[]{0, .40f, .14f, .13f, .62f, .13f, .85f, .62f, 1.05f, .70f, 1.40f, .42f, top, .10f};
        spireEdges = en;
        for (int k = 0; k < 4; k++) {
            building = k;
            float a = (k + .5f) * TURN / 4;
            tower(a, .84f, .065f, .17f, .32f, 6);
            tower(a + .17f, .88f, .035f, .08f, .17f, 5);
        }
    }

    /** A coil that sends sparks to four pylons. */
    private void tesla() {
        prism(0, 0, .30f, .27f, 0, .07f, 8, 0);
        prism(0, 0, .20f, .17f, .07f, .14f, 8, 0);
        int p = polar(0, .12f, .15f);
        for (int i = 1; i <= 132; i++) p = to(p, polar(i * TURN / 12, .12f, .15f + i * .0058f));
        int n = 18, m = 6, first = vn;
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < m; k++) {
                float t = k * TURN / m;
                polar(i * TURN / n, .30f + .085f * (float) Math.cos(t), 1.03f + .085f * (float) Math.sin(t));
            }
        }
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < m; k++) {
                int a = first + i * m + k, b = first + (i + 1) % n * m + k;
                edge(a, b);
                if (i % 2 == 0) edge(a, first + i * m + (k + 1) % m);
                face(a, b, first + (i + 1) % n * m + (k + 1) % m, first + i * m + (k + 1) % m);
            }
        }
        for (int k = 0; k < 4; k++) edge(polar(k * TURN / 4, .10f, .92f), polar(k * TURN / 4, .24f, 1.0f));
        spike(0, 0, .09f, 1.05f, 1.34f, 8, 0);
        top = 1.34f;
        profile = new float[]{0, .32f, .16f, .17f, .90f, .17f, .98f, .42f, 1.10f, .42f, 1.16f, .12f, top, .08f};
        spireEdges = en;
        for (int k = 0; k < 4; k++) {
            building = k;
            float a = (k + .5f) * TURN / 4;
            prism(PYLON * (float) Math.sin(a), PYLON * (float) Math.cos(a), .10f, .09f, 0, .04f, 6, a);
            tower(a, PYLON, .045f, .46f, .56f, 6);
        }
    }

    /** Four rows of branches with baubles, and presents below. */
    private void fir() {
        prism(0, 0, .07f, .06f, 0, .18f, 6, 0);
        int n = 14;
        for (int i = 0; i < 4; i++) {
            float y = .15f + .30f * i, r = .60f - .135f * i, high = .47f, turn = i * .22f;
            int first = vn;
            for (int k = 0; k < n; k++) {
                boolean tip = k % 2 == 0;
                int q = polar(turn + k * TURN / n, tip ? r : r * .80f, tip ? y : y + .07f);
                polar(turn + k * TURN / n, r * .10f, y + high);
                if (tip) dot(q, .034f, k / 2 % 3 == 0 ? RED : k / 2 % 3 == 1 ? GOLD : ACCENT);
            }
            for (int k = 0; k < n; k++) {
                int a = first + k * 2, b = first + (k + 1) % n * 2;
                edge(a, b);
                edge(a, a + 1);
                face(a, b, b + 1, a + 1);
            }
        }
        // The string of lights winds up the tree.
        for (int i = 0; i < 46; i++) {
            float t = i / 46f;
            dot(polar(i * .62f, .58f * (1 - t) + .05f, .22f + 1.22f * t), .013f, LIGHT);
        }
        top = 1.66f;
        profile = new float[]{0, .14f, .14f, .14f, .17f, .64f, 1.50f, .10f, top, .10f};
        spireEdges = en;
        for (int k = 0; k < 4; k++) {
            building = k;
            float a = (k + .5f) * TURN / 4, x = .82f * (float) Math.sin(a), z = .82f * (float) Math.cos(a), h = .26f, r = .13f;
            prism(x, z, r, r, 0, h, 4, a);
            int c = vertex(x, h, z);
            for (int q = 0; q < 4; q++) {
                // The ribbon runs over the middle of the sides.
                float b = a + (q + .5f) * TURN / 4, w = r * .7071f;
                int up = vertex(x + w * (float) Math.sin(b), h, z + w * (float) Math.cos(b));
                edge(c, up);
                edge(up, vertex(x + w * (float) Math.sin(b), 0, z + w * (float) Math.cos(b)));
            }
            dot(c, .030f, k % 2 == 0 ? RED : GOLD);
        }
    }

    /** Courses of stone, a floating capstone and four obelisks. */
    private void pyramid() {
        int rows = 8;
        float wide = .82f, full = 1.18f, cut = .98f;
        for (int i = 0; i < rows; i++) {
            float y0 = cut * i / rows, y1 = cut * (i + 1) / rows, r0 = wide * (1 - y0 / full), r1 = wide * (1 - y1 / full);
            prism(0, 0, r0, r1, y0, y1, 4, TURN / 8);
            int joints = rows - i;
            for (int side = 0; side < 4; side++) {
                float a = TURN / 8 + side * TURN / 4, b = a + TURN / 4;
                for (int k = 1; k < joints; k++) {
                    float t = (k - (i % 2 == 0 ? 0 : .5f)) / joints;
                    float s0 = mix((float) Math.sin(a), (float) Math.sin(b), t), c0 = mix((float) Math.cos(a), (float) Math.cos(b), t);
                    edge(vertex(r0 * s0, y0, r0 * c0), vertex(r1 * s0, y1, r1 * c0));
                }
            }
        }
        float r = wide * (1 - cut / full);
        prism(0, 0, r, r, 1.07f, 1.072f, 4, TURN / 8);
        spike(0, 0, r, 1.07f, 1.30f, 4, TURN / 8);
        dot(vertex(0, 1.14f, 0), .035f, GOLD);
        top = 1.30f;
        profile = new float[]{0, wide + .03f, cut, .17f, 1.07f, .17f, top, .06f};
        spireEdges = en;
        for (int k = 0; k < 4; k++) {
            building = k;
            float a = k * TURN / 4, x = .84f * (float) Math.sin(a), z = .84f * (float) Math.cos(a);
            prism(x, z, .085f, .085f, 0, .035f, 4, a + TURN / 8);
            tower(a, .84f, .05f, .44f, .52f, 4);
        }
    }

    /** Cables run in from the rim, climb up the middle and end in knots at different heights. */
    private void wires() {
        int n = CABLES;
        for (int i = 0; i < n; i++) {
            float a = i * TURN / n, side = i % 2 == 0 ? 1 : -1, r = .075f + .05f * (i % 3), high = .50f + .92f * (i * 7 % n) / (n - 1);
            cables[i] = vn;
            int p = polar(a, .95f, 0);
            for (float q = .86f; q > .60f; q -= .09f) p = to(p, polar(a, q, 0));
            a += side * .13f;
            for (float q = .50f; q > .27f; q -= .10f) p = to(p, polar(a, q, 0));
            p = to(p, polar(a, r + .07f, .02f));
            p = to(p, polar(a, r, .09f));
            float y = .18f;
            for (; y < high - .12f; y += .09f) {
                // Now and then a cable changes its lane.
                if (Math.abs(y - .36f) < .01f || Math.abs(y - .81f) < .01f) a += side * .42f;
                p = to(p, polar(a, r, y));
            }
            float out = .22f + .055f * (i % 5);
            p = to(p, polar(a, r + (out - r) * .35f, high - .05f));
            p = to(p, polar(a, out, high));
            p = to(p, polar(a, out, high + .07f));
            dot(p, .024f, LEAF);
        }
        cables[n] = vn;
        top = 1.52f;
        profile = new float[]{0, .34f, .12f, .24f, .45f, .26f, .60f, .46f, 1.45f, .46f, top, .30f};
        spireEdges = en;
        for (int k = 0; k < 4; k++) {
            building = k;
            float a = (k + .5f) * TURN / 4, x = .80f * (float) Math.sin(a), z = .80f * (float) Math.cos(a);
            prism(x, z, .11f, .11f, 0, .22f, 4, a);
            prism(x, z, .07f, .07f, .22f, .30f, 4, a);
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private int polar(float a, float r, float y) {
        return vertex(r * (float) Math.sin(a), y, r * (float) Math.cos(a));
    }

    private int to(int from, int p) {
        edge(from, p);
        return p;
    }

    private void dot(int at, float r, int kind) {
        dots[dn * 3] = at;
        dots[dn * 3 + 1] = r;
        dots[dn * 3 + 2] = kind;
        dn++;
    }

    private int vertex(float x, float y, float z) {
        arm[vn] = building;
        v[vn * 3] = x;
        v[vn * 3 + 1] = y;
        v[vn * 3 + 2] = z;
        return vn++;
    }

    private void edge(int a, int b) {
        e[en * 2] = a;
        e[en * 2 + 1] = b;
        en++;
    }

    private void face(int a, int b, int c, int d) {
        f[fn * 4] = a;
        f[fn * 4 + 1] = b;
        f[fn * 4 + 2] = c;
        f[fn * 4 + 3] = d;
        fn++;
    }

    private void prism(float x, float z, float r0, float r1, float y0, float y1, int n, float turn) {
        int s = vn;
        for (int i = 0; i < n; i++) {
            double a = turn + i * 2 * Math.PI / n;
            vertex(x + r0 * (float) Math.sin(a), y0, z + r0 * (float) Math.cos(a));
            vertex(x + r1 * (float) Math.sin(a), y1, z + r1 * (float) Math.cos(a));
        }
        for (int i = 0; i < n; i++) {
            int a = s + i * 2, b = s + (i + 1) % n * 2;
            edge(a, b);
            edge(a + 1, b + 1);
            edge(a, a + 1);
            face(a, b, b + 1, a + 1);
        }
    }

    private void spike(float x, float z, float r, float y0, float y1, int n, float turn) {
        int tip = vertex(x, y1, z), s = vn;
        for (int i = 0; i < n; i++) {
            double a = turn + i * 2 * Math.PI / n;
            vertex(x + r * (float) Math.sin(a), y0, z + r * (float) Math.cos(a));
        }
        for (int i = 0; i < n; i++) {
            edge(s + i, tip);
            face(s + i, s + (i + 1) % n, tip, tip);
        }
    }

    private void tower(float a, float dist, float r, float h, float tip, int n) {
        float x = dist * (float) Math.sin(a), z = dist * (float) Math.cos(a);
        prism(x, z, r, r * .8f, 0, h, n, a);
        spike(x, z, r * .8f, h, tip, n, a);
    }

    /** Flat outline of one arm of the snowflake. */
    private void pier(float a) {
        float[][] p = {{.15f, -.09f}, {.60f, -.09f}, {.68f, -.17f}, {.86f, -.17f}, {1f, 0}, {.86f, .17f}, {.68f, .17f}, {.60f, .09f}, {.15f, .09f}};
        float s = (float) Math.sin(a), c = (float) Math.cos(a);
        int first = vn;
        for (float[] q : p) vertex(q[0] * s + q[1] * c, 0, q[0] * c - q[1] * s);
        for (int i = 0; i + 1 < p.length; i++) edge(first + i, first + i + 1);
        edge(first + 1, first + 7);
        edge(first + 2, first + 6);
        face(first, first + 1, first + 7, first + 8);
        face(first + 2, first + 3, first + 5, first + 6);
    }

    /**
     * @param size  city radius in pixels
     * @param turn  rotation in radians
     * @param grow  0..1, how far the city has been projected
     * @param light 0..1 overall brightness
     * @param charge 0..1, how far up the spire is lit
     * @param levels 0..1 each, heights of the first arms
     * @param t      seconds the air has been moving
     */
    void draw(Canvas c, Space s, Paint paint, float size, float turn, float grow, float light, float charge, float[] levels, float t, float dp) {
        float sin = (float) Math.sin(turn), cos = (float) Math.cos(turn);
        float limit = top * grow;
        for (int i = 0; i < vn; i++) {
            float tall = arm[i] < 0 ? 1 : arm[i] < levels.length ? stretch(levels[arm[i]]) : .7f;
            float x = v[i * 3] * size, y = Math.min(v[i * 3 + 1] * tall, limit) * size, z = v[i * 3 + 2] * size;
            float zr = z * cos - x * sin;
            s.project(x * cos + z * sin, y, zr);
            px[i] = s.sx;
            py[i] = s.sy;
            pz[i] = zr;
        }
        faces.rewind();
        for (int i = 0; i < fn; i++) {
            int a = f[i * 4], b = f[i * 4 + 1], d = f[i * 4 + 2], g = f[i * 4 + 3];
            // Only the walls that face the viewer.
            if ((px[b] - px[a]) * (py[d] - py[a]) - (py[b] - py[a]) * (px[d] - px[a]) >= 0) continue;
            faces.moveTo(px[a], py[a]);
            faces.lineTo(px[b], py[b]);
            faces.lineTo(px[d], py[d]);
            faces.lineTo(px[g], py[g]);
            faces.close();
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(motif == FIR ? HoloView.raw(0x1F9A5A, light * .20f) : HoloView.alpha(0x2FA8B0, light * (motif == PYRAMID ? .12f : .20f)));
        c.drawPath(faces, paint);

        Arrays.fill(count, 0);
        for (int i = 0; i < en; i++) {
            int a = e[i * 2], b = e[i * 2 + 1];
            float z = (pz[a] + pz[b]) / 2 / size;
            int k = z < -.18f ? 0 : z < .18f ? 1 : 2;
            // The spire is bright up to the battery level and dark above.
            if (i < spireEdges) k = (v[a * 3 + 1] + v[b * 3 + 1]) / 2 <= charge * top + .01f ? z < -.18f ? 1 : 2 : 0;
            float[] l = lines[k];
            int n = count[k];
            l[n] = px[a];
            l[n + 1] = py[a];
            l[n + 2] = px[b];
            l[n + 3] = py[b];
            count[k] = n + 4;
        }
        paint.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 3; k++) {
            paint.setStrokeWidth(dp * (.6f + .2f * k));
            float a = light * (.42f + .2f * k) * (motif == WIRES ? .62f : 1);
            paint.setColor(motif == FIR ? HoloView.raw(k == 0 ? 0x2C7F55 : k == 1 ? 0x4FCB82 : 0x8DF5B4, a)
                    : HoloView.alpha(k == 0 ? 0x2F8C96 : k == 1 ? 0x63DAD6 : 0xA9F7EE, a));
            c.drawLines(lines[k], 0, count[k], paint);
        }
        if (dn > 0) glitter(c, paint, size, light * grow, charge, t);
        if (motif == WIRES && grow == 1) pulses(c, paint, light, t, dp);
        if (motif == POWER && grow == 1) sparks(c, s, paint, size, sin, cos, levels, light, t, dp);
        if (motif == FIR && grow == 1) star(c, s, paint, size, light, t, dp);
    }

    private static float stretch(float level) {
        return .25f + 1.1f * level;
    }

    /** Leaves, baubles and candles. They twinkle while the air moves. */
    private void glitter(Canvas c, Paint paint, float size, float light, float charge, float t) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < dn; i++) {
            int at = (int) dots[i * 3], kind = (int) dots[i * 3 + 2];
            float far = pz[at] < -.12f * size ? .45f : 1, r = dots[i * 3 + 1] * size;
            boolean lit = arm[at] >= 0 || v[at * 3 + 1] <= charge * top + .01f;
            float a = light * far * (lit ? .78f + .22f * (float) Math.sin(t * 2.4f + i * 2.1f) : .30f);
            if (kind == LEAF) paint.setColor(HoloView.alpha(HoloView.AQUA, a));
            else if (kind == ACCENT) paint.setColor(HoloView.alpha(HoloView.ICE, a));
            else paint.setColor(HoloView.raw(kind == RED ? 0xFF5A5A : kind == GOLD ? 0xFFC45A : 0xFFE9B8, a));
            c.drawCircle(px[at], py[at], r, paint);
            if (kind == RED || kind == GOLD || kind == ACCENT) {
                paint.setColor(HoloView.raw(0xFFFFFF, a * .7f));
                c.drawCircle(px[at] - r * .3f, py[at] - r * .35f, r * .28f, paint);
            }
        }
    }

    /** Jagged arcs from the coil to the pylons. They jump to a new shape a few times per second. */
    private void sparks(Canvas c, Space s, Paint paint, float size, float sin, float cos, float[] levels, float light, float t, float dp) {
        int beat = (int) (t * 9);
        paint.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 4; k++) {
            float a = (k + .5f) * TURN / 4, y1 = .56f * stretch(k < levels.length ? levels[k] : .5f);
            int seed = beat / 2 * 31 + k * 977;
            work.rewind();
            for (int i = 0; i <= 9; i++) {
                float u = i / 9f, wild = (float) Math.sin(Math.PI * u) * .085f;
                float r = mix(.385f, PYLON, u) , y = mix(1.03f, y1, u) + .10f * (float) Math.sin(Math.PI * u) + wild * noise(seed + i * 7);
                float b = a + wild * 1.6f * noise(seed + i * 13 + 5);
                float x = r * (float) Math.sin(b) * size, z = r * (float) Math.cos(b) * size;
                s.project(x * cos + z * sin, y * size, z * cos - x * sin);
                if (i == 0) work.moveTo(s.sx, s.sy);
                else work.lineTo(s.sx, s.sy);
            }
            boolean strong = (beat + k) % 3 != 0;
            paint.setStrokeWidth(5 * dp);
            paint.setColor(HoloView.alpha(HoloView.AQUA, light * (strong ? .22f : .10f)));
            c.drawPath(work, paint);
            paint.setStrokeWidth(1.5f * dp);
            paint.setColor(HoloView.alpha(HoloView.ICE, light * (strong ? .95f : .45f)));
            c.drawPath(work, paint);
        }
    }

    /** Flashes of light shoot through the cables, some up and some down, each in its own rhythm. */
    private void pulses(Canvas c, Paint paint, float light, float t, float dp) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < CABLES; i++) {
            int first = cables[i], last = cables[i + 1] - 1 - first;
            for (int k = 0; k < 2; k++) {
                float pace = .55f + .35f * (1 + noise(i * 17 + k)) / 2, run = t * pace + i * .37f + k * .55f;
                // Longer than the cable itself, so that it rests in between.
                float head = run % 1 * 1.5f, tail = Math.max(0, head - .17f);
                if (tail >= 1) continue;
                head = Math.min(1, head);
                boolean down = (i + (int) run) % 3 == 0;
                float from = (down ? 1 - head : tail) * last, until = (down ? 1 - tail : head) * last;
                work.rewind();
                along(first, from, true);
                for (int q = (int) from + 1; q < until; q++) work.lineTo(px[first + q], py[first + q]);
                along(first, until, false);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(6 * dp);
                paint.setColor(HoloView.alpha(HoloView.AQUA, light * .28f));
                c.drawPath(work, paint);
                paint.setStrokeWidth(1.9f * dp);
                paint.setColor(HoloView.alpha(HoloView.ICE, light));
                c.drawPath(work, paint);
            }
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
    }

    private void along(int first, float at, boolean start) {
        int i = first + (int) at, j = Math.min(i + 1, vn - 1);
        float u = at - (int) at, x = u == 0 ? px[i] : mix(px[i], px[j], u), y = u == 0 ? py[i] : mix(py[i], py[j], u);
        if (start) work.moveTo(x, y);
        else work.lineTo(x, y);
    }

    /** -1..1, always the same for the same number. */
    private static float noise(int n) {
        n = (n << 13) ^ n;
        return 1 - ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7FFFFFFF) / 1073741824f;
    }

    private void star(Canvas c, Space s, Paint paint, float size, float light, float t, float dp) {
        s.project(0, 1.58f * size, 0);
        float r = size * .125f * s.scale, glow = .8f + .2f * (float) Math.sin(t * 1.7f);
        work.rewind();
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            float q = i % 2 == 0 ? r : r * .45f, x = s.sx + q * (float) Math.sin(a), y = s.sy - q * (float) Math.cos(a);
            if (i == 0) work.moveTo(x, y);
            else work.lineTo(x, y);
        }
        work.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(HoloView.raw(0xFFC45A, light * .16f * glow));
        c.drawCircle(s.sx, s.sy, r * 2, paint);
        paint.setColor(HoloView.raw(0xFFC45A, light * .85f * glow));
        c.drawPath(work, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * dp);
        paint.setColor(HoloView.raw(0xFFF1CC, light));
        c.drawPath(work, paint);
    }

    /** Radius of the ring that marks the battery level at this height. */
    float radius(float y) {
        for (int i = 2; i < profile.length; i += 2) {
            if (y <= profile[i]) return mix(profile[i - 1], profile[i + 1], (y - profile[i - 2]) / (profile[i] - profile[i - 2]));
        }
        return profile[profile.length - 1];
    }

    /** Height that is free of the figure and its glow. */
    float clear() {
        return motif == FIR ? 1.84f : top + .03f;
    }

    float height() {
        return top;
    }
}
