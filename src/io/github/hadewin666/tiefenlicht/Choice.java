package io.github.hadewin666.tiefenlicht;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** One colour or one figure to pick in the settings. */
@SuppressLint("ViewConstructor")
class Choice extends View {
    private static final float[] LEVELS = {.7f, .4f, .9f, .55f};
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Space space = new Space();
    private final int index;
    private final boolean chosen;
    /** Null for a colour. */
    private final City figure;

    Choice(Context c, int index, boolean chosen, boolean isFigure) {
        super(c);
        this.index = index;
        this.chosen = chosen;
        figure = isFigure ? new City(index) : null;
        if (isFigure) paint.setTypeface(Typeface.createFromAsset(c.getAssets(), "jura_semibold.ttf"));
        setSelected(chosen);
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round((figure == null ? 48 : 104) * dp));
    }

    @Override protected void onDraw(Canvas c) {
        float x = getWidth() / 2f, y = getHeight() / 2f;
        if (figure == null) {
            float r = Math.min(x - 4 * dp, 14 * dp);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Tint.sample(index));
            c.drawCircle(x, y, r, paint);
            if (!chosen) return;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * dp);
            paint.setColor(HoloView.alpha(HoloView.ICE, 1));
            c.drawCircle(x, y, r + 4 * dp, paint);
            return;
        }
        if (chosen) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(HoloView.alpha(HoloView.AQUA, .14f));
            c.drawRoundRect(2 * dp, 2 * dp, getWidth() - 2 * dp, getHeight() - 2 * dp, 8 * dp, 8 * dp, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f * dp);
            paint.setColor(HoloView.alpha(HoloView.AMBER, 1));
            c.drawRoundRect(2 * dp, 2 * dp, getWidth() - 2 * dp, getHeight() - 2 * dp, 8 * dp, 8 * dp, paint);
        }
        float size = Math.min(x * .86f, 34 * dp);
        space.look(x, 72 * dp, size * 6, .42f, 0);
        figure.draw(c, space, paint, size, .35f, 1, 1, 1, LEVELS, 1, dp * .7f);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(10.5f * dp);
        float wide = paint.measureText(City.NAMES[index]), room = getWidth() - 7 * dp;
        if (wide > room) paint.setTextSize(10.5f * dp * room / wide);
        paint.setColor(HoloView.alpha(chosen ? HoloView.AMBER : HoloView.ICE, 1));
        c.drawText(City.NAMES[index], x, getHeight() - 8 * dp, paint);
    }
}
