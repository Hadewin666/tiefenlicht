package io.github.hadewin666.tiefenlicht;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** One part of the picture, one colour or one figure to pick in the settings. */
@SuppressLint("ViewConstructor")
class Choice extends View {
    static final int PART = 0, COLOUR = 1, FIGURE = 2;
    private static final float[] LEVELS = {.7f, .4f, .9f, .55f};
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Space space = new Space();
    private final int kind, index;
    private final String name;
    private final boolean chosen;
    /** Only for a figure. */
    private final City figure;

    Choice(Context c, int kind, int index, String name, boolean chosen) {
        super(c);
        this.kind = kind;
        this.name = name;
        this.index = index;
        this.chosen = chosen;
        figure = kind == FIGURE ? new City(index) : null;
        if (kind != COLOUR) paint.setTypeface(Typeface.createFromAsset(c.getAssets(), "jura_semibold.ttf"));
        setSelected(chosen);
    }

    /** Words share the line by their length, pictures equally. */
    float weight() {
        return kind == PART ? name.length() + 3 : 1;
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round((kind == PART ? 38 : kind == COLOUR ? 48 : 104) * dp));
    }

    @Override protected void onDraw(Canvas c) {
        float x = getWidth() / 2f, y = getHeight() / 2f;
        if (kind == COLOUR) {
            float r = Math.min(x - 4.5f * dp, 14 * dp);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Tint.sample(index));
            c.drawCircle(x, y, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp);
            paint.setColor(HoloView.alpha(HoloView.ICE, .35f));
            c.drawCircle(x, y, r, paint);
            if (!chosen) return;
            paint.setStrokeWidth(2 * dp);
            paint.setColor(HoloView.alpha(HoloView.ICE, 1));
            c.drawCircle(x, y, r + 3 * dp, paint);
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
        if (figure != null) {
            float size = Math.min(x * .86f, 34 * dp);
            space.look(x, 72 * dp, size * 6, .42f, 0);
            Tint.use(Tint.FIGURE);
            figure.draw(c, space, paint, size, .35f, 1, 1, 1, LEVELS, 1, dp * .7f);
            Tint.use(Tint.SIGNS);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        float textSize = (kind == PART ? 13 : 10.5f) * dp;
        paint.setTextSize(textSize);
        float wide = paint.measureText(name), room = getWidth() - 7 * dp;
        if (wide > room) paint.setTextSize(textSize * room / wide);
        paint.setColor(HoloView.alpha(chosen ? HoloView.AMBER : HoloView.ICE, 1));
        c.drawText(name, x, kind == PART ? y + 4.5f * dp : getHeight() - 8 * dp, paint);
    }
}
