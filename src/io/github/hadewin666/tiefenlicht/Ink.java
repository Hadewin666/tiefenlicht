package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.util.Random;

/**
 * The second look: a black notebook instead of the city of light. An open book lies in the middle of a
 * chain, the battery is an apple that gets eaten, notes are torn slips of paper.
 */
final class Ink {
    static final int IVORY = 0xEFE9DC, PAPER = 0xEDE5D2, INK = 0x17151A, RED = 0xC4161C, BLOOD = 0xA01217, EMBER = 0xFF5148;
    private static final int LINKS = 48, WORDS = 26;
    private static Typeface gothic, hand;

    /** Gothic tile and the fine line inside it, both between -1 and 1. */
    final Path arch = arch(1), inner = arch(.84f);
    /** Turns light symbols into red light or black ink. */
    final PorterDuffColorFilter red = new PorterDuffColorFilter(0xFF000000 | EMBER, PorterDuff.Mode.SRC_IN);
    final PorterDuffColorFilter black = new PorterDuffColorFilter(0xFF000000 | INK, PorterDuff.Mode.SRC_IN);
    final Shader plate = new LinearGradient(-1, -1, 1, 1, new int[]{0xF03A373D, 0xF019181C, 0xF00B0B0D}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);
    final Shader plateHot = new LinearGradient(-1, -1, 1, 1, new int[]{0xF0641A1D, 0xF02A0C0F, 0xF0100607}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP);
    final Shader glow = new RadialGradient(0, 0, 1, new int[]{0xFFC4161C, 0x55801014, 0x00400808}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP);

    private final Shader skin = new RadialGradient(-.35f, -.35f, 1.6f, new int[]{0xFFFF6A5C, 0xFFE0201F, 0xFF8D0B10, 0xFF2C0205}, new float[]{0, .2f, .62f, 1}, Shader.TileMode.CLAMP);
    private final Shader dimple = new RadialGradient(0, -.74f, .45f, 0xD8200000, 0x00200000, Shader.TileMode.CLAMP);
    private final Shader ray = new LinearGradient(0, 0, 0, 1, new int[]{0x00E62828, 0x48E62828, 0x00E62828}, null, Shader.TileMode.CLAMP);
    private final Shader plume = new LinearGradient(0, -.16f, 0, .16f, new int[]{0xFF66636A, 0xFF1C1B20, 0xFF08080A}, null, Shader.TileMode.CLAMP);
    private final float dp;
    private final Path work = new Path(), lines = new Path(), feather = new Path(), barbs = new Path();
    private final Path body = new Path(), flesh = new Path(), peel = new Path();
    private int eaten = -1;
    private final float[] scribble = new float[2 * 6 * WORDS];
    private final float[] stains = new float[16 * 3];
    private Shader paper;
    private float paperLeft, paperRight;
    private float sin, cos;

    /** Where each feather lies: x as part of the width, y in ring radii below the middle, length, angle. */
    private static final float[][] REST = {
            {.15f, -1.50f, .17f, -.7f}, {.87f, -1.62f, .14f, .9f},
            {.83f, 1.02f, .20f, -.35f}, {.13f, .98f, .13f, .5f}};
    /** For each feather its way from there (x, y, angle) and the speeds. */
    private final float[][] drift = new float[REST.length][6];

    Ink(float dp) {
        this.dp = dp;
        Random r = new Random(5);
        for (int i = 0; i < scribble.length; i++) scribble[i] = r.nextFloat();
        for (int i = 0; i < stains.length; i++) stains[i] = r.nextFloat();
        body.moveTo(0, -.72f);
        body.cubicTo(.35f, -1.08f, 1.12f, -.9f, 1.06f, -.05f);
        body.cubicTo(1, .62f, .55f, 1.08f, .22f, .98f);
        body.quadTo(0, .9f, -.22f, .98f);
        body.cubicTo(-.55f, 1.08f, -1, .62f, -1.06f, -.05f);
        body.cubicTo(-1.12f, -.9f, -.35f, -1.08f, 0, -.72f);
        body.close();
        feather.moveTo(-.5f, 0);
        feather.cubicTo(-.3f, -.2f, .2f, -.2f, .5f, 0);
        for (int i = 1; i <= 9; i++) {
            float x = .5f - i / 9f, deep = (float) Math.sin(Math.PI * i / 9);
            feather.lineTo(x + .05f, .15f * deep);
            feather.lineTo(x + .035f, .09f * deep);
        }
        feather.close();
        barbs.moveTo(-.68f, .03f);
        barbs.quadTo(0, -.05f, .5f, 0);
        for (int i = 0; i < 12; i++) {
            float x = -.40f + .07f * i;
            barbs.moveTo(x, -.02f);
            barbs.lineTo(x + .07f, -.11f * (float) Math.sin(Math.PI * (i + 2) / 15));
        }
    }

    /** For titles, the clock and short names. */
    static Typeface gothic(Context c) {
        if (gothic == null) gothic = Typeface.createFromAsset(c.getAssets(), "pirataone.ttf");
        return gothic;
    }

    /** For everything that is written into the book. */
    static Typeface hand(Context c) {
        if (hand == null) hand = Typeface.createFromAsset(c.getAssets(), "reeniebeanie.ttf");
        return hand;
    }

    /** The gothic zero has a bar inside and looks like an eight, the O does not. */
    static String digits(String s) {
        return s.replace('0', 'O');
    }

    private static Path arch(float s) {
        Path p = new Path();
        p.moveTo(-s, s);
        p.lineTo(-s, -.42f * s);
        p.quadTo(-.90f * s, -.80f * s, 0, -s);
        p.quadTo(.90f * s, -.80f * s, s, -.42f * s);
        p.lineTo(s, s);
        p.close();
        return p;
    }

    /** Three pointed windows, one inside the other. */
    void windows(Path deco, float x, float top, float bottom, float half) {
        for (int k = 0; k < 3; k++) {
            float hw = half * (1 - k * .10f), t = top + k * 20 * dp, spring = t + half * .95f;
            deco.moveTo(x - hw, bottom);
            deco.lineTo(x - hw, spring);
            deco.quadTo(x - hw, t + half * .30f, x, t);
            deco.quadTo(x + hw, t + half * .30f, x + hw, spring);
            deco.lineTo(x + hw, bottom);
        }
    }

    // ---- Chain --------------------------------------------------------------------------

    /** Links lie flat and stand upright in turn. Half of the chain at a time, so that the book can lie inside. */
    void chain(Canvas c, Space s, Paint p, boolean front, float r, float yaw, float fade) {
        work.rewind();
        float pitch = (float) (2 * Math.PI / LINKS), wide = r * .042f;
        for (int i = 0; i < LINKS; i++) {
            double a = i * pitch + yaw;
            if (Math.cos(a) >= 0 != front) continue;
            boolean flat = i % 2 == 0;
            for (int k = 0; k < 10; k++) {
                double t = k * Math.PI / 5, at = a + .74 * pitch * Math.cos(t);
                float off = wide * (float) Math.sin(t), rr = flat ? r + off : r;
                s.project(rr * (float) Math.sin(at), flat ? 0 : off, rr * (float) Math.cos(at));
                if (k == 0) work.moveTo(s.sx, s.sy);
                else work.lineTo(s.sx, s.sy);
            }
            work.close();
        }
        float near = front ? 1 : .6f;
        p.setStyle(Paint.Style.STROKE);
        stroke(c, p, 5.6f * near, HoloView.raw(0x050506, fade));
        stroke(c, p, 3.4f * near, HoloView.raw(front ? 0x7F7C80 : 0x4C4A4E, fade));
        c.save();
        c.translate(0, -.7f * dp);
        stroke(c, p, 1.1f * near, HoloView.raw(front ? 0xEDEAE3 : 0x9A979A, fade));
        c.restore();
    }

    private void stroke(Canvas c, Paint p, float width, int color) {
        p.setStrokeWidth(width * dp);
        p.setColor(color);
        c.drawPath(work, p);
    }

    // ---- Notebook -----------------------------------------------------------------------

    private void put(Space s, float size, float x, float y, float z) {
        s.project((x * cos + z * sin) * size, y * size, (z * cos - x * sin) * size);
    }

    /** Height of the paper between spine and edge. */
    private static float bulge(float x) {
        return .03f + .11f * (float) Math.sin(Math.PI * Math.sqrt(x));
    }

    /**
     * @param turn how far the book is turned around the upright axis
     * @param leaf where the loose page is: 0 lies on the right, 1 on the left
     */
    void book(Canvas c, Space s, Paint p, float size, float turn, float leaf, float fade) {
        sin = (float) Math.sin(turn);
        cos = (float) Math.cos(turn);
        work.rewind();
        for (int i = 0; i < 4; i++) {
            put(s, size, i == 0 || i == 3 ? -1.06f : 1.06f, -.02f, i < 2 ? -.72f : .72f);
            if (i == 0) work.moveTo(s.sx, s.sy);
            else work.lineTo(s.sx, s.sy);
        }
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(0x0B0B0D, fade));
        c.drawPath(work, p);
        p.setStyle(Paint.Style.STROKE);
        stroke(c, p, 1.2f, HoloView.raw(0x8D8A88, fade));
        page(c, s, p, size, 1, 0, 0, fade);
        page(c, s, p, size, -1, 0, 1, fade);
        if (leaf > .002f && leaf < .998f) {
            double a = Math.PI * leaf;
            page(c, s, p, size, (float) Math.cos(a), (float) Math.sin(a), 0, fade);
        }
    }

    /** One page that points from the spine to (dx, dy). */
    private void page(Canvas c, Space s, Paint p, float size, float dx, float dy, int side, float fade) {
        float lie = Math.abs(dx), sign = Math.signum(dx);
        work.rewind();
        for (int i = 0; i <= 8; i++) paperPoint(s, size, i / 8f, -.62f, dx, dy, work, i == 0);
        for (int i = 8; i >= 0; i--) paperPoint(s, size, i / 8f, .62f, dx, dy, work, false);
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(Color.rgb(Math.round(150 + 87 * lie), Math.round(143 + 86 * lie), Math.round(128 + 82 * lie)), fade));
        c.drawPath(work, p);
        // Shade towards the spine
        for (int k = 1; k <= 3; k++) {
            work.rewind();
            float to = .05f * k * k;
            for (int i = 0; i <= 3; i++) paperPoint(s, size, to * i / 3, -.62f, dx, dy, work, i == 0);
            for (int i = 3; i >= 0; i--) paperPoint(s, size, to * i / 3, .62f, dx, dy, work, false);
            work.close();
            p.setColor(HoloView.raw(0x3A2E22, fade * .16f));
            c.drawPath(work, p);
        }
        work.rewind();
        lines.rewind();
        for (int row = 0; row < 6; row++) {
            float z = -.44f + row * .19f;
            for (int i = 0; i <= 5; i++) paperPoint(s, size, .08f + .176f * i, z, dx, dy, lines, i == 0);
            int from = side * 6 * WORDS + row * WORDS;
            float end = .55f + .38f * scribble[from];
            boolean pen = false;
            for (int i = 1; i < WORDS; i++) {
                float x = .10f + .034f * i;
                if (x > end) break;
                // Left pages are read from the outside to the spine.
                float at = sign < 0 ? 1.05f - x : x;
                if (i % 7 == 6) {
                    pen = false;
                    continue;
                }
                paperPoint(s, size, at, z - .02f - (i % 2) * (.03f + .06f * scribble[from + i]), dx, dy, work, !pen);
                pen = true;
            }
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(.6f * dp);
        p.setColor(HoloView.raw(0x3C4668, fade * .4f));
        c.drawPath(lines, p);
        stroke(c, p, 1, HoloView.raw(INK, fade * .85f));
    }

    private void paperPoint(Space s, float size, float x, float z, float dx, float dy, Path to, boolean start) {
        float b = bulge(x);
        put(s, size, x * dx - (dx > 0 ? 1 : -1) * b * dy * .6f, x * dy + b * Math.abs(dx) + .02f * dy, z);
        if (start) to.moveTo(s.sx, s.sy);
        else to.lineTo(s.sx, s.sy);
    }

    // ---- Apple --------------------------------------------------------------------------

    /** The bites, in the order they are taken: x, y, radius. */
    private static final float[][] BITES = {
            {1.10f, -.12f, .34f}, {1.02f, -.56f, .34f}, {.98f, .34f, .34f}, {.72f, -.20f, .34f}, {.70f, .22f, .32f}, {.66f, -.60f, .28f},
            {-1.10f, -.10f, .34f}, {-1.02f, -.54f, .34f}, {-.98f, .36f, .34f}, {-.72f, -.18f, .34f}, {-.70f, .24f, .32f}, {-.66f, -.58f, .28f}};

    /** A full battery is a whole apple, an empty one is the core. */
    private void eat(int bites) {
        if (bites == eaten) return;
        eaten = bites;
        flesh.set(body);
        peel.set(body);
        for (int i = 0; i < bites; i++) {
            work.rewind();
            work.addCircle(BITES[i][0], BITES[i][1], BITES[i][2], Path.Direction.CW);
            flesh.op(work, Path.Op.DIFFERENCE);
            work.rewind();
            work.addCircle(BITES[i][0], BITES[i][1], BITES[i][2] + (bites > 8 ? .22f : .11f), Path.Direction.CW);
            peel.op(work, Path.Op.DIFFERENCE);
        }
    }

    static int bites(int percent) {
        return Math.max(0, Math.min(BITES.length, Math.round((100 - percent) * BITES.length / 100f)));
    }

    void apple(Canvas c, Paint p, float x, float y, float r, int percent, float lean, float fade) {
        eat(bites(percent));
        c.save();
        c.translate(x, y);
        c.rotate(lean);
        c.scale(r, r);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.FILL);
        p.setShader(glow);
        p.setAlpha(Math.round(110 * fade));
        c.drawCircle(0, 0, 2.3f * .43f, p);
        p.setShader(null);
        p.setColor(HoloView.raw(0xF3E3B8, fade));
        c.drawPath(flesh, p);
        p.setColor(0xFFFFFFFF);
        p.setShader(skin);
        p.setAlpha(Math.round(255 * fade));
        c.drawPath(peel, p);
        p.setShader(dimple);
        p.setAlpha(Math.round(255 * fade));
        c.drawPath(peel, p);
        p.setShader(null);
        if (eaten < 7) {
            c.save();
            c.rotate(28, -.5f, -.36f);
            p.setColor(HoloView.raw(0xFFFFFF, fade * .5f));
            c.drawOval(-.62f, -.62f, -.38f, -.12f, p);
            c.restore();
        } else if (eaten > 9) {
            p.setColor(HoloView.raw(0x3A1E10, fade));
            c.drawOval(-.16f, -.12f, -.04f, .14f, p);
            c.drawOval(.05f, -.06f, .17f, .20f, p);
        }
        work.rewind();
        work.moveTo(0, -.70f);
        work.quadTo(.02f, -1.02f, .2f, -1.22f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(.1f);
        p.setColor(HoloView.raw(0x7A5533, fade));
        c.drawPath(work, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    /** Red light from the apple down to the book. */
    void ray(Canvas c, Paint p, float x, float top, float halfTop, float bottom, float halfBottom, float fade) {
        c.save();
        c.translate(x, top);
        c.scale(1, bottom - top);
        work.rewind();
        work.moveTo(-halfTop, 0);
        work.lineTo(halfTop, 0);
        work.lineTo(halfBottom, 1);
        work.lineTo(-halfBottom, 1);
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(ray);
        p.setAlpha(Math.round(255 * fade));
        c.drawPath(work, p);
        p.setShader(null);
        c.restore();
    }

    // ---- Feathers -----------------------------------------------------------------------

    /** The turning ring whirls them up, then they sink back. Returns true while one of them moves. */
    boolean blow(float dt, float turning) {
        boolean moving = false;
        turning = Math.max(-9, Math.min(9, turning));
        for (int i = 0; i < drift.length; i++) {
            float[] d = drift[i];
            float side = REST[i][1] < 0 ? -1 : 1, own = 1 + .22f * i;
            d[3] += (turning * 60 * side * own - 14 * d[0] - 3.4f * d[3]) * dt;
            d[4] += (-Math.abs(turning) * 46 * own - 11 * d[1] - 3.2f * d[4]) * dt;
            d[5] += (turning * 1.5f * own - 12 * d[2] - 2.6f * d[5]) * dt;
            float speed = 0, away = 0;
            for (int k = 0; k < 3; k++) {
                d[k] += d[k + 3] * dt;
                float unit = k == 2 ? 60 : 1;
                speed = Math.max(speed, Math.abs(d[k + 3]) * unit);
                away = Math.max(away, Math.abs(d[k]) * unit);
            }
            if (speed < 1.2f && away < .5f) java.util.Arrays.fill(d, 0);
            else moving = true;
        }
        return moving;
    }

    /** The upper two make room for the weather. */
    void feathers(Canvas c, Paint p, boolean upper, float w, float y, float r, float tiltX, float fade) {
        for (int i = upper ? 0 : 2; i < REST.length; i++) {
            float[] at = REST[i], d = drift[i];
            float l = at[2] * w, deep = 1 + i % 2;
            c.save();
            c.translate(at[0] * w + (d[0] - tiltX * 5 * deep) * dp, y + at[1] * r + d[1] * dp);
            c.rotate((float) Math.toDegrees(at[3] + d[2]));
            c.scale(l, l);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setShader(plume);
            p.setAlpha(Math.round(235 * fade));
            c.drawPath(feather, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(.9f * dp / l);
            p.setColor(HoloView.raw(0xCFCAC4, fade * .5f));
            c.drawPath(barbs, p);
            c.restore();
        }
    }

    // ---- Paper --------------------------------------------------------------------------

    /** A slip torn off at the bottom. */
    void slip(Canvas c, Paint p, float x, float y, float w, float h, float fade) {
        for (int pass = 0; pass < 2; pass++) {
            float o = pass == 0 ? 3 * dp : 0;
            work.rewind();
            work.moveTo(x, y + o);
            work.lineTo(x + w, y + dp + o);
            int n = Math.max(5, Math.round(w / (24 * dp)));
            for (int i = 0; i <= n; i++) work.lineTo(x + w - w * i / n, y + h + o + (i % 2 * 3 - 2 + 2 * stains[i % stains.length]) * dp);
            work.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(HoloView.raw(pass == 0 ? 0x000000 : 0xE6DECB, fade * (pass == 0 ? .55f : 1)));
            c.drawPath(work, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(.7f * dp);
        p.setColor(HoloView.raw(0x3C4668, fade * .25f));
        for (int i = 1; i < 3; i++) c.drawLine(x + 4 * dp, y + (i * 19 + 1) * dp, x + w - 4 * dp, y + (i * 19 + 1) * dp, p);
    }

    /** The sheet with all apps, still without writing. */
    void sheet(Canvas c, Paint p, float l, float t, float r, float b, float fade) {
        if (paper == null || paperLeft != l || paperRight != r) {
            paperLeft = l;
            paperRight = r;
            paper = new LinearGradient(l, 0, r, 0, new int[]{0xFF857B66, 0xFFE9E1CD, 0xFFF4EEDF, 0xFFD5CBB4}, new float[]{0, .09f, .5f, 1}, Shader.TileMode.CLAMP);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(paper);
        p.setAlpha(Math.round(255 * fade));
        c.drawRect(l, t, r, b, p);
        p.setShader(null);
        p.setColor(HoloView.raw(0x6E5528, fade * .05f));
        for (int i = 0; i < stains.length; i += 3) {
            float rr = (6 + 26 * stains[i + 2]) * dp;
            c.drawCircle(l + rr + stains[i] * (r - l - 2 * rr), t + rr + stains[i + 1] * Math.max(0, b - t - 2 * rr), rr, p);
        }
    }

    /** Red marker behind the chosen letter, pointing at the list. */
    void marker(Canvas c, Paint p, float right, float y, float wide, float half, float fade) {
        work.rewind();
        work.moveTo(right, y - half);
        work.lineTo(right - wide, y - half);
        work.lineTo(right - wide - half * .7f, y);
        work.lineTo(right - wide, y + half);
        work.lineTo(right, y + half);
        work.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(HoloView.raw(BLOOD, fade));
        c.drawPath(work, p);
    }
}
