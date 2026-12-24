package io.github.hadewin666.tiefenlicht;

import android.graphics.*;
import android.graphics.drawable.*;

/** Invented icons of the usual kinds: adaptive with glyph, adaptive full-bleed, old round ones. */
class DemoIcons {
    static Drawable icon(int i) {
        int[] cols = {0xFF2E9E5B, 0xFF3478F6, 0xFFE8453C, 0xFFF2A33A, 0xFF8E5BD8, 0xFF1AA6B7, 0xFFDD4F8E, 0xFF5B6B7A};
        int col = cols[i % 8];
        int kind = i < 8 ? 0 : i % 5;
        Glyph g = new Glyph(i, kind == 1 ? col : Color.WHITE, kind == 4);
        if (kind == 3) return new LayerDrawable(new Drawable[]{new Glyph(-1, col, false), new Glyph(i, Color.WHITE, false)});
        if (kind == 2) return new AdaptiveIconDrawable(new ColorDrawable(Color.WHITE), new LayerDrawable(new Drawable[]{new ColorDrawable(col), g}));
        return new AdaptiveIconDrawable(new ColorDrawable(kind == 1 ? Color.WHITE : col), g);
    }

    static class Glyph extends Drawable {
        final int i, color; final boolean two;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int i, int color, boolean two) { this.i = i; this.color = color; this.two = two; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.save(); c.translate(b.left, b.top); c.scale(b.width() / 108f, b.height() / 108f);
            p.setColor(color); p.setStyle(Paint.Style.FILL);
            if (i < 0) { c.drawCircle(54, 54, 52, p); c.restore(); return; }
            Path q = new Path();
            switch (i % 8) {
                case 0: p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9); c.drawArc(38, 22, 86, 70, 80, 110, false, p); c.drawPoint(0, 0, p); p.setStyle(Paint.Style.FILL); c.drawCircle(39, 43, 7, p); c.drawCircle(65, 69, 7, p); break;
                case 1: c.drawRoundRect(34, 37, 74, 65, 7, 7, p); q.moveTo(42, 62); q.lineTo(42, 75); q.lineTo(55, 62); c.drawPath(q, p); break;
                case 2: q.addRoundRect(33, 42, 75, 71, 5, 5, Path.Direction.CW); q.addRect(46, 37, 62, 44, Path.Direction.CW); c.drawPath(q, p); p.setColor(two ? 0xFFFFC94A : 0xFF9A2A24); c.drawCircle(54, 57, 9, p); break;
                case 3: p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); c.drawCircle(54, 54, 20, p); c.drawOval(45, 34, 63, 74, p); c.drawLine(34, 54, 74, 54, p); break;
                case 4: q.moveTo(33, 70); q.lineTo(47, 46); q.lineTo(57, 62); q.lineTo(63, 54); q.lineTo(75, 70); q.close(); c.drawPath(q, p); c.drawCircle(66, 42, 5, p); break;
                case 5: p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); c.drawRoundRect(36, 38, 72, 72, 4, 4, p); c.drawLine(36, 49, 72, 49, p); p.setStyle(Paint.Style.FILL); c.drawRect(56, 56, 65, 65, p); break;
                case 6: c.drawCircle(45, 67, 7, p); c.drawCircle(66, 62, 7, p); p.setStrokeWidth(5); c.drawLine(50, 67, 50, 41, p); c.drawLine(71, 62, 71, 36, p); c.drawLine(50, 41, 71, 36, p); break;
                default: q.moveTo(54, 77); q.cubicTo(30, 52, 40, 33, 54, 33); q.cubicTo(68, 33, 78, 52, 54, 77); c.drawPath(q, p); p.setColor(two ? 0xFFFFC94A : 0xFF37424D); c.drawCircle(54, 49, 6, p);
            }
            c.restore();
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
