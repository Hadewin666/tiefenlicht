package io.github.hadewin666.tiefenlicht;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

/** The weather around the city. Units: 1 = city radius. */
final class Sky {
    private static final int DROPS = 54;
    private static final float CLOUD = 1.16f;
    private final float[] seed = new float[DROPS * 3];
    private final float[] lines = new float[DROPS * 4], dots = new float[DROPS * 2];
    private final Path cloud = new Path(), moon = new Path(), work = new Path();
    private final Matrix matrix = new Matrix();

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
        moon.addCircle(0, 0, 1, Path.Direction.CW);
        Path bite = new Path();
        bite.addCircle(.55f, -.35f, .88f, Path.Direction.CW);
        moon.op(bite, Path.Op.DIFFERENCE);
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
        if (!front && (code.equals("clear") || code.equals("partly_cloudy") || code.equals("wind") || code.equals("haze"))) {
            star(c, s, paint, daylight, size, t, light, dp);
        }
        int n = clouds(code);
        boolean storm = code.startsWith("thunder");
        // Two quick flashes every few seconds.
        float beat = t % 5.2f;
        float flash = storm && t > 1 ? beat < .12f ? 1 : beat > .22f && beat < .34f ? .7f : 0 : 0;
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n + .5 + t * .07;
            float x = .62f * (float) Math.sin(a), z = .62f * (float) Math.cos(a);
            if (z >= 0 != front) continue;
            s.project(x * size, (CLOUD + .10f * (i % 2)) * size, z * size);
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

    private void stamp(Path shape, float x, float y, float r) {
        matrix.setScale(r, r);
        matrix.postTranslate(x, y);
        shape.transform(matrix, work);
    }

    /** Sun or moon, standing to the right behind the spire. */
    private void star(Canvas c, Space s, Paint paint, boolean daylight, float size, float t, float light, float dp) {
        s.project(.62f * size, 1.42f * size, -.35f * size);
        float r = size * .17f, x = s.sx, y = s.sy;
        int tint = daylight ? HoloView.AMBER : 0xCFE9FF;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 3; i >= 1; i--) {
            paint.setColor(HoloView.alpha(tint, light * .09f));
            c.drawCircle(x, y, r * (1 + i * .45f), paint);
        }
        if (daylight) {
            paint.setColor(HoloView.alpha(tint, light * .55f));
            c.drawCircle(x, y, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.6f * dp);
            paint.setColor(HoloView.alpha(0xFFE2B0, light));
            c.drawCircle(x, y, r, paint);
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6 + t * .12;
                float sin = (float) Math.sin(a), cos = (float) Math.cos(a), far = i % 2 == 0 ? 1.75f : 1.5f;
                c.drawLine(x + sin * r * 1.28f, y + cos * r * 1.28f, x + sin * r * far, y + cos * r * far, paint);
            }
        } else {
            stamp(moon, x, y, r);
            paint.setColor(HoloView.alpha(tint, light * .6f));
            c.drawPath(work, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * dp);
            paint.setColor(HoloView.alpha(HoloView.ICE, light));
            c.drawPath(work, paint);
        }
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
        paint.setColor(HoloView.alpha(0x8FD8FF, light * (front ? .8f : .45f)));
        c.drawLines(lines, 0, ln, paint);
        paint.setStrokeWidth((front ? 3.6f : 2.6f) * dp);
        paint.setColor(HoloView.alpha(0xF2FFFF, light * (front ? .95f : .55f)));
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
        float x = .34f * (which % 2 == 0 ? 1 : -1), z = .5f;
        float[] step = {0, 1.22f, -.09f, .86f, .05f, .84f, -.07f, .42f};
        work.rewind();
        for (int i = 0; i < step.length; i += 2) {
            s.project((x + step[i]) * size, step[i + 1] * size, z * size);
            if (i == 0) work.moveTo(s.sx, s.sy);
            else work.lineTo(s.sx, s.sy);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((flash > 0 ? 3.2f : 1.8f) * dp);
        paint.setColor(HoloView.alpha(HoloView.AMBER, light * (flash > 0 ? 1 : .55f)));
        c.drawPath(work, paint);
    }
}
