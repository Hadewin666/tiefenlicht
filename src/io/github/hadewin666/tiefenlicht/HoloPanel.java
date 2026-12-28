package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** A glass sheet that swings up from the console: app menu and settings. */
class HoloPanel extends FrameLayout {
    private final float dp = getResources().getDisplayMetrics().density;
    private Typeface title, body;
    /** Handwriting is small for its size. */
    private float bodyScale;
    private final LinearLayout rows;
    private final LinearLayout sheet;
    private final ScrollView scroll;
    private final FrameLayout footer;
    private Runnable onClosed;

    HoloPanel(Context c) {
        super(c);
        chooseFonts();
        setVisibility(GONE);
        setBackgroundColor(Tint.of(Tint.BACK, 0x99020B10));
        setOnClickListener(v -> close());
        rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(px(10), px(18), px(10), px(8));
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        footer = new FrameLayout(c);
        footer.setPadding(px(10), 0, px(10), px(6));
        sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(new Glass(dp));
        // The weight lets a long list shrink so that the footer stays visible.
        sheet.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 1));
        sheet.addView(footer);
        sheet.setClickable(true);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(px(18), px(48), px(18), px(18));
        addView(sheet, lp);
    }

    private void chooseFonts() {
        boolean ink = Tint.ink();
        title = Tint.flag() ? Flag.strong(getContext()) : ink ? Ink.gothic(getContext()) : Typeface.createFromAsset(getContext().getAssets(), "jura_semibold.ttf");
        body = ink ? Ink.hand(getContext()) : title;
        bodyScale = ink ? 1.55f : Tint.flag() ? 1.08f : 1;
    }

    private int px(float v) {
        return Math.round(v * dp);
    }

    void setInsets(int top, int bottom) {
        setPadding(0, top, 0, bottom);
    }

    HoloPanel begin(String title, Runnable onClosed) {
        this.onClosed = onClosed;
        chooseFonts();
        setBackgroundColor(Tint.of(Tint.BACK, 0x99020B10));
        sheet.setBackground(new Glass(dp));
        rows.removeAllViews();
        footer.removeAllViews();
        scroll.scrollTo(0, 0);
        TextView t = heading(Say.of(title), 21, Tint.of(0xFFD8FFFA));
        t.setPadding(px(14), px(2), px(14), px(12));
        t.setMaxLines(2);
        rows.addView(t);
        return this;
    }

    HoloPanel section(String title) {
        TextView t = heading(Say.of(title), 13, Tint.of(0xFFFFB968));
        t.setPadding(px(14), px(14), px(14), px(4));
        rows.addView(t);
        return this;
    }

    /** Leaves the picture behind the sheet bright, for settings that change it. */
    HoloPanel clear() {
        setBackgroundColor(0);
        return this;
    }

    /** Things to pick from, side by side. */
    HoloPanel choices(View[] all, String[] names, IntConsumer pick) {
        LinearLayout line = new LinearLayout(getContext());
        line.setPadding(px(6), 0, px(6), px(4));
        for (int i = 0; i < all.length; i++) {
            int at = i;
            all[i].setContentDescription(names[i]);
            all[i].setOnClickListener(v -> pick.accept(at));
            line.addView(all[i], new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, all[i] instanceof Choice ? ((Choice) all[i]).weight() : 1));
        }
        rows.addView(line);
        return this;
    }

    /** A button below the list that does not scroll away. */
    HoloPanel footer(String label, Runnable action) {
        TextView t = textView(Say.of(label), 17, Tint.of(0xFFFFB968));
        t.setGravity(Gravity.CENTER);
        t.setMinimumHeight(px(52));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(Tint.of(0x40FFB968)), null, new ColorDrawable(0xFFFFFFFF)));
        t.setOnClickListener(v -> {
            close();
            action.run();
        });
        footer.addView(t);
        return this;
    }

    HoloPanel row(String label, Runnable action) {
        return row(label, null, action);
    }

    /** A row with a value on the right stays open and refreshes the value. */
    HoloPanel row(String label, Supplier<String> value, Runnable action) {
        LinearLayout r = new LinearLayout(getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(px(52));
        r.setPadding(px(14), px(6), px(14), px(6));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(Tint.of(0x40FFB968)), null, new ColorDrawable(0xFFFFFFFF)));
        r.addView(textView(Say.of(label), 16, Tint.of(0xFFD8FFFA)), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView v = value == null ? null : textView(Say.of(value.get()), 15, Tint.of(0xFFFFB968));
        if (v != null) r.addView(v);
        r.setOnClickListener(x -> {
            if (v == null) {
                close();
                action.run();
            } else {
                action.run();
                v.setText(Say.of(value.get()));
            }
        });
        rows.addView(r);
        return this;
    }

    /** Something to read, not to tap. */
    HoloPanel line(String label, String value) {
        LinearLayout r = new LinearLayout(getContext());
        r.setPadding(px(14), px(6), px(14), px(6));
        r.addView(textView(label, 15, Tint.of(0xFFD8FFFA)), new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        r.addView(textView(value, 15, Tint.of(0xFFFFB968)));
        rows.addView(r);
        return this;
    }

    /** A text field with a button to save it. */
    HoloPanel input(String value, Consumer<String> save) {
        EditText e = new EditText(getContext());
        e.setText(value);
        e.setTextSize(18 * bodyScale);
        e.setTextColor(Tint.of(0xFFD8FFFA));
        e.setTypeface(body);
        e.setSingleLine(true);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setSelectAllOnFocus(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(10), 0, px(10), px(8));
        rows.addView(e, lp);
        Runnable done = () -> {
            String s = e.getText().toString().trim();
            if (!s.isEmpty()) save.accept(s);
        };
        e.setOnEditorActionListener((v, action, ev) -> {
            close();
            done.run();
            return true;
        });
        return row("Speichern", done);
    }

    private TextView heading(String s, float sp, int color) {
        TextView t = textView(s, sp, color);
        t.setTypeface(title);
        t.setTextSize(Tint.ink() ? sp * 1.3f : sp);
        return t;
    }

    private TextView textView(String s, float sp, int color) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(sp * bodyScale);
        t.setTextColor(color);
        t.setTypeface(body);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    void open(boolean animate) {
        animate().cancel();
        sheet.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(1);
        sheet.setAlpha(1);
        sheet.setRotationX(0);
        sheet.setTranslationY(0);
        if (!animate) return;
        setAlpha(0);
        animate().alpha(1).setDuration(140);
        sheet.setCameraDistance(9000 * dp);
        sheet.post(() -> sheet.setPivotY(sheet.getHeight()));
        sheet.setRotationX(-38);
        sheet.setTranslationY(px(40));
        sheet.animate().rotationX(0).translationY(0).setDuration(240).setInterpolator(new DecelerateInterpolator(2));
    }

    boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    void close() {
        if (!isOpen()) return;
        View typing = findFocus();
        if (typing instanceof EditText) {
            ((InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(getWindowToken(), 0);
            typing.clearFocus();
        }
        animate().cancel();
        sheet.animate().cancel();
        setVisibility(GONE);
        if (onClosed != null) onClosed.run();
        onClosed = null;
    }

    /** Dark sea glass with a copper frame and two cut corners. */
    static final class Glass extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float dp;
        private Shader fill;

        Glass(float dp) {
            this.dp = dp;
        }

        @Override protected void onBoundsChange(Rect b) {
            float a = 22 * dp, s = 7 * dp, i = dp;
            float l = b.left + i, t = b.top + i, r = b.right - i, u = b.bottom - i;
            a = Math.min(a, b.height() * .4f);
            path.rewind();
            if (Tint.ink()) {
                // The black cover of the notebook
                path.addRoundRect(l, t, r, u, s, s, Path.Direction.CW);
                float in = 5 * dp;
                path.addRoundRect(l + in, t + in, r - in, u - in, s * .7f, s * .7f, Path.Direction.CW);
                fill = new LinearGradient(b.left, b.top, b.left, b.bottom, 0xF81B191C, 0xF80B0A0C, Shader.TileMode.CLAMP);
                return;
            }
            if (Tint.flag()) {
                path.addRoundRect(l, t, r, u, 2 * s, 2 * s, Path.Direction.CW);
                fill = new LinearGradient(b.left, b.top, b.left, b.bottom, 0xF80A6236, 0xF804361E, Shader.TileMode.CLAMP);
                return;
            }
            path.moveTo(l + a, t);
            path.lineTo(r - s, t);
            path.lineTo(r, t + s);
            path.lineTo(r, u - a);
            path.lineTo(r - a, u);
            path.lineTo(l + s, u);
            path.lineTo(l, u - s);
            path.lineTo(l, t + a);
            path.close();
            fill = new LinearGradient(b.left, b.top, b.left, b.bottom, Tint.of(Tint.BACK, 0xF5114450), Tint.of(Tint.BACK, 0xF5062129), Shader.TileMode.CLAMP);
        }

        @Override public void draw(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setShader(fill);
            c.drawPath(path, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((Tint.ink() ? 1 : 1.6f) * dp);
            p.setColor(Tint.of(0xFFC98A58));
            c.drawPath(path, p);
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
