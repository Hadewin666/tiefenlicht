package io.github.hadewin666.tiefenlicht;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

/** The weather around the city. Units: 1 = city radius. */
final class Sky {
    private static final int DROPS = 54;
    private static final float CLOUD = 1.34f;
    private final float[] seed = new float[DROPS * 3];
    private final float[] lines = new float[DROPS * 4], dots = new float[DROPS * 2];
    private final Path cloud = new Path(), work = new Path();
    private final Matrix matrix = new Matrix();
    /** Set by tests to look at other nights. */
    double moonPhase = -1;

    Sky() {
        java.util.Random r = new java.util.Random(3);
        for (int i = 0; i < DROPS; i++) {
            double a = r.nextFloat() * 2 * Math.PI, d = .95 * Math.sqrt(r.nextFloat());
            seed[i * 3] = (float) (d * Math.sin(a));
            seed[i * 3 + 1] = r.nextFloat();
            seed[i * 3 + 2] = (float) (d * Math.cos(a));
        }
        cloud.addRoundRect(-1, -.12f, 1, .30f, .21f, .21f, Path.Direction.CW);
        puff(-.42f, -.10f, .34f);
        puff(.12f, -.24f, .46f);
        puff(.58f, -.04f, .28f);
    }

    private void puff(float x, float y, float r) {
        Path p = new Path();
        p.addCircle(x, y, r, Path.Direction.CW);
        cloud.op(p, Path.Op.UNION);
    }

    private static int clouds(String code) {
        switch (code) {
            case "clear": case "wind": case "fog": case "haze": case "": return 0;
            case "partly_cloudy": return 2;
            default: return 4;
        }
    }

    /**
     * Called once before and once after the city.
     *
     * @param t     seconds the air has been moving
     * @param light 0..1 overall brightness
     */
    void draw(Canvas c, Space s, Paint paint, boolean front, String code, boolean daylight, float size, float t, float light, float dp) {
        boolean open = code.equals("clear") || code.equals("partly_cloudy") || code.equals("wind") || code.equals("haze");
        if (!front && daylight && open) sun(c, s, paint, size, t, light, dp);
        // The moon shows its phase even through clouds.
        if (!front && !daylight) moon(c, s, paint, size, light * (open ? 1 : .8f), dp);
        int n = clouds(code);
        boolean storm = code.startsWith("thunder");
        // Two quick flashes every few seconds.
        float beat = t % 5.2f;
        float flash = storm && t > 1 ? beat < .12f ? 1 : beat > .22f && beat < .34f ? .7f : 0 : 0;
        for (int i = 0; i < n; i++) {
            // They hover to the left and right, so that the figure in the middle stays free.
            int side = i % 2 == 0 ? -1 : 1;
            float x = side * ((i < 2 ? .82f : .92f) + aside()) + .07f * (float) Math.sin(t * .23f + i * 1.9f), z = i < 2 ? .22f : -.35f;
            if (z >= 0 != front) continue;
            s.project(x * size, (CLOUD + .05f * (i % 2) + (i < 2 ? 0 : .13f)) * size, z * size);
            float r = size * (.36f + .06f * (i % 3)) * s.scale;
            stamp(cloud, s.sx, s.sy, r);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(HoloView.alpha(flash > 0 ? 0xC9FFFA : storm ? 0x1D4A5C : 0x2C7F8C, light * (.34f + .4f * flash)));
            c.drawPath(work, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f * dp);
            paint.setColor(HoloView.alpha(flash > 0 ? HoloView.ICE : 0x8FE3DF, light * (front ? .85f : .5f)));
            c.drawPath(work, paint);
        }
        switch (code) {
            case "rain": case "thunderstorm": fall(c, s, paint, front, 0, size, t, light, dp); break;
            case "snow": fall(c, s, paint, front, 1, size, t, light, dp); break;
            case "sleet": fall(c, s, paint, front, 2, size, t, light, dp); break;
            case "hail": fall(c, s, paint, front, 3, size, t, light, dp); break;
            case "fog": mist(c, s, paint, front, 5, size, t, light, dp); break;
            case "haze": mist(c, s, paint, front, 3, size, t, light * .6f, dp); break;
            case "wind": wind(c, s, paint, front, size, t, light, dp); break;
        }
        if (front && storm) bolt(c, s, paint, size, (int) (t / 5.2f), flash, light, dp);
    }

    /** Natural colours, or shades of paper in the notebook. */
    private static int tone(int rgb, float a) {
        if (Tint.ink() || Tint.flag()) {
            int v = Math.round(.30f * (rgb >> 16 & 255) + .59f * (rgb >> 8 & 255) + .11f * (rgb & 255));
            rgb = Tint.ink() ? v << 16 | v * 97 / 100 << 8 | v * 91 / 100 : v * 96 / 100 << 16 | v << 8 | v * 96 / 100;
        }
        return HoloView.raw(rgb, a);
    }

    /** Apple and star are wider than the figures and have their number beside it. */
    private static float aside() {
        return Tint.ink() || Tint.flag() ? .34f : 0;
    }

    private void stamp(Path shape, float x, float y, float r) {
        matrix.setScale(r, r);
        matrix.postTranslate(x, y);
        shape.transform(matrix, work);
    }

    private float halo(Canvas c, Space s, Paint paint, int tint, float size, float light) {
        s.project((.86f + aside()) * size, 1.64f * size, -.35f * size);
        float r = size * .17f;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 3; i >= 1; i--) {
            paint.setColor(tone(tint, light * .09f));
            c.drawCircle(s.sx, s.sy, r * (1 + i * .45f), paint);
        }
        return r;
    }

    /** Stands to the right behind the figure. */
    private void sun(Canvas c, Space s, Paint paint, float size, float t, float light, float dp) {
        int tint = HoloView.AMBER;
        float r = halo(c, s, paint, tint, size, light), x = s.sx, y = s.sy;
        paint.setColor(tone(tint, light * .55f));
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f * dp);
        paint.setColor(tone(0xFFE2B0, light));
        c.drawCircle(x, y, r, paint);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + t * .12;
            float sin = (float) Math.sin(a), cos = (float) Math.cos(a), far = i % 2 == 0 ? 1.75f : 1.5f;
            c.drawLine(x + sin * r * 1.28f, y + cos * r * 1.28f, x + sin * r * far, y + cos * r * far, paint);
        }
    }

    /** The moon as it stands in the sky tonight, seen from the northern half of the earth. */
    private void moon(Canvas c, Space s, Paint paint, float size, float light, float dp) {
        double phase = moonPhase >= 0 ? moonPhase : Moon.phase(System.currentTimeMillis());
        int tint = 0xCFE9FF;
        float r = halo(c, s, paint, tint, size, light * Moon.lit(phase) / 100f) * 1.15f, x = s.sx, y = s.sy;
        paint.setColor(tone(tint, light * .85f));
        c.drawCircle(x, y, r, paint);
        paint.setColor(tone(0x7FA3BE, light * .55f));
        c.drawCircle(x - r * .30f, y - r * .28f, r * .26f, paint);
        c.drawCircle(x + r * .34f, y - r * .06f, r * .17f, paint);
        c.drawCircle(x - r * .10f, y + r * .42f, r * .20f, paint);
        // The dark part: one edge of the disc and the shadow line, which is half an ellipse.
        float edge = (float) Math.cos(Math.toRadians(phase)), wide = Math.max(.001f, Math.abs(edge));
        work.rewind();
        work.arcTo(-1, -1, 1, 1, 270, -180, true);
        work.arcTo(-wide, -1, wide, 1, 90, edge > 0 ? -180 : 180, false);
        work.close();
        matrix.setScale(phase <= 180 ? r : -r, r);
        matrix.postTranslate(x, y);
        work.transform(matrix);
        paint.setColor(tone(0x0A141B, light * .93f));
        c.drawPath(work, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * dp);
        paint.setColor(tone(HoloView.ICE, light * .6f));
        c.drawCircle(x, y, r, paint);
    }

    /** kind: 0 rain, 1 snow, 2 both, 3 hail */
    private void fall(Canvas c, Space s, Paint paint, boolean front, int kind, float size, float t, float light, float dp) {
        int ln = 0, dn = 0;
        for (int i = 0; i < DROPS; i++) {
            float x = seed[i * 3], z = seed[i * 3 + 2];
            if (z >= 0 != front) continue;
            boolean flake = kind == 1 || kind == 3 || kind == 2 && i % 4 < 2;
            float speed = kind == 3 ? 1.1f : flake ? .16f + .06f * (i % 3) : .95f + .1f * (i % 4);
            float y = CLOUD * (1 - (seed[i * 3 + 1] + t * speed) % 1);
            if (flake) {
                float sway = kind == 3 ? 0 : .05f * (float) Math.sin(t * 1.3f + i);
                s.project((x + sway) * size, y * size, z * size);
                dots[dn++] = s.sx;
                dots[dn++] = s.sy;
            } else {
                s.project(x * size, y * size, z * size);
                lines[ln++] = s.sx;
                lines[ln++] = s.sy;
                s.project(x * size, Math.min(CLOUD, y + .13f) * size, z * size);
                lines[ln++] = s.sx;
                lines[ln++] = s.sy;
            }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(1.5f * dp);
        paint.setColor(tone(0x8FD8FF, light * (front ? .8f : .45f)));
        c.drawLines(lines, 0, ln, paint);
        paint.setStrokeWidth((front ? 3.6f : 2.6f) * dp);
        paint.setColor(tone(0xF2FFFF, light * (front ? .95f : .55f)));
        c.drawPoints(dots, 0, dn, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Part of a level circle, on the front or back half only. */
    private void arc(Canvas c, Space s, Paint paint, boolean front, float r, float y, float from, float sweep) {
        work.rewind();
        boolean pen = false;
        for (int i = 0; i <= 24; i++) {
            double a = from + sweep * i / 24;
            float z = r * (float) Math.cos(a);
            if (z >= 0 != front) {
                pen = false;
                continue;
            }
            s.project(r * (float) Math.sin(a), y, z);
            if (pen) work.lineTo(s.sx, s.sy);
            else work.moveTo(s.sx, s.sy);
            pen = true;
        }
        c.drawPath(work, paint);
    }

    private void mist(Canvas c, Space s, Paint paint, boolean front, int layers, float size, float t, float light, float dp) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < layers; i++) {
            float y = (.12f + .17f * i) * size, r = size * (1.02f - .07f * i);
            for (int k = 0; k < 3; k++) {
                paint.setStrokeWidth((k == 0 ? 11 : 3) * dp);
                paint.setColor(HoloView.alpha(0xA9D6DA, light * (k == 0 ? .16f : .34f)));
                arc(c, s, paint, front, r * (1 - .08f * k), y + k * .03f * size, i * 1.3f + k * 2.1f + t * (i % 2 == 0 ? .10f : -.08f), k == 0 ? 6.28f : 1.7f);
            }
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void wind(Canvas c, Space s, Paint paint, boolean front, float size, float t, float light, float dp) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(1.8f * dp);
        paint.setColor(HoloView.alpha(HoloView.ICE, light * (front ? .8f : .4f)));
        for (int i = 0; i < 8; i++) {
            arc(c, s, paint, front, size * (.55f + .07f * (i % 5)), size * (.18f + .15f * i), i * 2.4f + t * (1.1f + .13f * (i % 4)), .8f + .25f * (i % 3));
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void bolt(Canvas c, Space s, Paint paint, float size, int which, float flash, float light, float dp) {
        // Between the flashes it stays as a faint trace, so that a still picture shows it, too.
        float x = .60f * (which % 2 == 0 ? 1 : -1), z = .5f;
        float[] step = {0, 1.30f, -.09f, .86f, .05f, .84f, -.07f, .42f};
        work.rewind();
        for (int i = 0; i < step.length; i += 2) {
            s.project((x + step[i]) * size, step[i + 1] * size, z * size);
            if (i == 0) work.moveTo(s.sx, s.sy);
            else work.lineTo(s.sx, s.sy);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((flash > 0 ? 3.2f : 1.8f) * dp);
        paint.setColor(tone(HoloView.AMBER, light * (flash > 0 ? 1 : .55f)));
        c.drawPath(work, paint);
    }
}
