package io.github.hadewin666.tiefenlicht;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Arrays;

/** The six-armed city of light in the middle of the ring. Units: 1 = city radius. */
final class City {
    private float[] v = new float[4096];
    private int[] e = new int[4096];
    private int[] f = new int[2048];
    private int vn, en, fn;
    /** Arm each point belongs to, -1 for the spire. */
    private int[] arm = new int[1400];
    private int building = -1;
    private int spireEdges;
    private final float[] px, py, pz;
    private final float[][] lines = new float[3][];
    private final int[] count = new int[3];
    private final Path faces = new Path();
    private final float top;

    City() {
        // Centre: a slender spire that narrows in steps.
        prism(0, 0, .17f, .15f, 0, .34f, 8, 0);
        prism(0, 0, .115f, .10f, .34f, .72f, 8, 0);
        prism(0, 0, .07f, .055f, .72f, 1.12f, 8, 0);
        spike(0, 0, .055f, 1.12f, 1.62f, 8, 0);
        top = 1.62f;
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
        v = Arrays.copyOf(v, vn * 3);
        e = Arrays.copyOf(e, en * 2);
        f = Arrays.copyOf(f, fn * 4);
        px = new float[vn];
        py = new float[vn];
        pz = new float[vn];
        for (int i = 0; i < 3; i++) lines[i] = new float[en * 4];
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
     */
    void draw(Canvas c, Space s, Paint paint, float size, float turn, float grow, float light, float charge, float[] levels, float dp) {
        float sin = (float) Math.sin(turn), cos = (float) Math.cos(turn);
        float limit = top * grow;
        for (int i = 0; i < vn; i++) {
            float tall = arm[i] < 0 ? 1 : arm[i] < levels.length ? .25f + 1.1f * levels[arm[i]] : .7f;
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
        paint.setColor(HoloView.alpha(0x2FA8B0, light * .20f));
        c.drawPath(faces, paint);

        Arrays.fill(count, 0);
        for (int i = 0; i < en; i++) {
            int a = e[i * 2], b = e[i * 2 + 1];
            float z = (pz[a] + pz[b]) / 2 / size;
            int k = z < -.18f ? 0 : z < .18f ? 1 : 2;
            // The spire is bright up to the battery level and dark above.
            if (i < spireEdges) k = (v[a * 3 + 1] + v[b * 3 + 1]) / 2 <= charge * top + .01f ? 2 : 0;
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
            paint.setColor(HoloView.alpha(k == 0 ? 0x2F8C96 : k == 1 ? 0x63DAD6 : 0xA9F7EE, light * (.42f + .2f * k)));
            c.drawLines(lines[k], 0, count[k], paint);
        }
    }

    float height() {
        return top;
    }
}
