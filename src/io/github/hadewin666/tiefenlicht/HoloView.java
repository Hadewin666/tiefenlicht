package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The whole home screen: ring, city, clock, keys and the drum with all apps.
 *
 * It only draws while something moves. A few seconds after the last touch everything glides to a
 * stop and the view costs nothing until the next touch or the next minute.
 */
class HoloView extends View {
    interface Host {
        void launch(AppItem app, Rect bounds);
        /** Long press on an app or on a ring place. slot is the place it sits in, or null. */
        void menu(Touchable item, Slot slot);
        void closeMenu();
        void settings();
        void notifications();
        void clock();
        void chip(int kind);
        void weather();
        void allowBrightness();
        void wifi();
        void bluetooth();
        void rename(Slot folder);
        String folderName(List<AppItem> apps);
        void archive(float progress);
        void focusSearch();
        void ringChanged();
        void keyMenu(int key);
        void pickApps(Slot folder);
        void awake(boolean awake);
    }

    static final int ICE = 0xD8FFFA, AQUA = 0x6FE7E0, DEEP = 0x1B6B78, COPPER = 0xC98A58, RUST = 0x5A3420, AMBER = 0xFFB968;
    private static final float PITCH = .50f;
    private static final long AWAKE_MS = 7000, FADE_MS = 1800, LONG_PRESS_MS = 380;
    private static final int NONE = 0, SPIN = 1, PULL = 2, SCROLL = 3, RAIL = 4, HELD = 5, DRAG = 6, DONE = 7, SHADE = 8, SLIDE = 9;

    private final Host host;
    private final Prefs prefs;
    private City city;
    private final Sky sky = new Sky();
    private final Space space = new Space(), drum = new Space(), flat = new Space();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Typeface light, strong;
    /** The notebook look, or null for the city of light. */
    private Ink ink;
    /** The Esperanto look, or null. */
    private Flag flag;
    private int style = -1;
    /** The gothic letters are small for their size. */
    private float big = 1;
    private final float dp;
    private final int slop;
    private final OverScroller scroller;

    private final Controls controls;
    private final Strip strip;
    private final Weather weather;
    /** Shown instead of the weather while Breezy Weather has not been asked yet, or null. */
    String weatherHint;
    private final Keys keys;
    private List<Slot> ring = Collections.emptyList();
    private List<AppItem> archive = Collections.emptyList();
    private boolean filtered;
    private String emptyText = "";

    // Layout
    private int insetTop, insetBottom;
    private float w, h, unit, ringR, homeX, homeY, clockY;
    private int cols = 4;
    private float cellW, rowH, viewTop, viewBottom, drumR;

    // Motion
    private long lastFrame, awakeUntil;
    private boolean awakeTold, calm;
    private float yaw, yawVel, yawTarget, yawBefore;
    private boolean settling;
    private int lastTick;
    private float open, openTarget;
    private float boot = 1;
    private float ripple = 1, rippleAngle;
    private float ambient, scan, air;
    private float scroll;
    float tiltX, tiltY;
    private float tiltToX, tiltToY;
    private int battery = -1;
    /** 0 = ring, 1 = the towers have taken its place. */
    private float deck, deckTarget;
    private Slot folder;
    private float folderOpen, folderTarget;

    // Touch
    private int mode = NONE;
    private float downX, downY, touchX, touchY, prevX, prevY, openAtDown;
    private Touchable pressed;
    private Slot dropOn;
    private int dropGap = -1;
    private int sliding = -1;
    private float slideFrom;
    private int pressedKey = -1;
    private final float[] keyPress = new float[Keys.COUNT];
    private VelocityTracker velocity;
    private int railLetter = -1;
    /** The letter chosen last, until the drum is turned by hand. Null if none. */
    private String picked;
    private final List<String> letters = new ArrayList<>();
    private final Runnable longPress = this::onLongPress;

    // What was drawn where in the last frame, back to front.
    private final Touchable[] hitItem = new Touchable[96];
    private final RectF[] hitRect = new RectF[96];
    private int hits;

    // Shared drawing objects
    private final Path plate = new Path(), work = new Path(), deco = new Path();
    private final Matrix matrix = new Matrix(), page = new Matrix();
    private static final float[] SQUARE = {-1, -1, 1, -1, 1, 1, -1, 1};
    private final float[] quad = new float[8], bend = new float[8];
    private final RectF rect = new RectF(), clockRect = new RectF(), weatherRect = new RectF(), titleRect = new RectF();
    private final RectF[] chips = {new RectF(), new RectF(), new RectF()};
    private final RectF mini = new RectF();
    private static final RectF ICON = new RectF(-.74f, -.74f, .74f, .74f), LOWER = new RectF(-.60f, -.44f, .60f, .76f),
            INSIDE = new RectF(-.60f, -.60f, .60f, .60f);
    private Shader glass, glassHot, glow, water, beam;
    private final Integer[] order = new Integer[Apps.RING_MAX];
    private final float[] lamp = new float[36 * 4];

    HoloView(Context c, Prefs prefs, Controls controls, Strip strip, Weather weather, Keys keys, Host host) {
        super(c);
        this.controls = controls;
        this.strip = strip;
        this.weather = weather;
        this.keys = keys;
        this.prefs = prefs;
        this.host = host;
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scroller = new OverScroller(c);
        for (int i = 0; i < hitRect.length; i++) hitRect[i] = new RectF();
        float a = .36f, b = .12f;
        plate.moveTo(-1 + a, -1);
        plate.lineTo(1 - b, -1);
        plate.lineTo(1, -1 + b);
        plate.lineTo(1, 1 - a);
        plate.lineTo(1 - a, 1);
        plate.lineTo(-1 + b, 1);
        plate.lineTo(-1, 1 - b);
        plate.lineTo(-1, -1 + a);
        plate.close();
        restyle();
    }

    /** Takes over colours and motif from the settings. */
    void restyle() {
        boolean book = prefs.style == Prefs.BOOK, star = prefs.style == Prefs.STAR;
        if (style != prefs.style) {
            style = prefs.style;
            Context c = getContext();
            ink = book ? new Ink(dp) : null;
            flag = star ? new Flag(dp) : null;
            big = book ? 1.28f : star ? 1.1f : 1;
            light = book ? Ink.gothic(c) : star ? Flag.thin(c) : Typeface.createFromAsset(c.getAssets(), "jura_light.ttf");
            strong = book ? light : star ? Flag.strong(c) : Typeface.createFromAsset(c.getAssets(), "jura_semibold.ttf");
            Say.choose(star);
            // The list and the grid have different lengths.
            scroller.forceFinished(true);
            scroll = 0;
            picked = null;
        }
        Tint.choose(prefs.colours, prefs.style);
        if (city == null || city.motif != prefs.motif) city = new City(prefs.motif);
        glass = star ? flag.plate : book ? ink.plate : new LinearGradient(-1, -1, 1, 1, Tint.all(Tint.SIGNS, 0xB82A8E9A, 0x66124C58, 0x99134650), new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
        glassHot = star ? flag.plateHot : book ? ink.plateHot : new LinearGradient(-1, -1, 1, 1, new int[]{0xCCB97A3C, 0x885A3A20, 0xAA7A4E28}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
        glow = star ? flag.glow : book ? ink.glow : new RadialGradient(0, 0, 1, Tint.all(Tint.SIGNS, 0xFF6FE7E0, 0x553AA9A8, 0x00124C58), new float[]{0, .4f, 1}, Shader.TileMode.CLAMP);
        layoutScene();
        poke();
    }

    /** A colour of the palette in the chosen accent. */
    static int alpha(int rgb, float a) {
        return raw(Tint.of(0xFF000000 | rgb), a);
    }

    static int raw(int rgb, float a) {
        return Math.round(255 * Math.max(0, Math.min(1, a))) << 24 | rgb & 0xFFFFFF;
    }

    // ---- State from outside -------------------------------------------------------------

    void setRing(List<Slot> items) {
        ring = items;
        if (folder != null && (!ring.contains(folder) || !folder.isFolder())) folderTarget = 0;
        settle(nearestSlot());
        poke();
    }

    void setArchive(List<AppItem> items, boolean filtered, String emptyText) {
        archive = items;
        this.emptyText = emptyText;
        letters.clear();
        railLetter = -1;
        picked = null;
        if (!filtered) {
            for (AppItem a : items) {
                String s = String.valueOf(a.section());
                if (!letters.contains(s)) letters.add(s);
            }
        }
        if (filtered || this.filtered) {
            scroller.forceFinished(true);
            scroll = scrollMin();
        }
        this.filtered = filtered;
        scroll = clampScroll(scroll);
        shortenLabels();
        poke();
    }

    void setInsets(int top, int bottom) {
        if (top == insetTop && bottom == insetBottom) return;
        insetTop = top;
        insetBottom = bottom;
        layoutScene();
        invalidate();
    }

    void setBattery(int percent) {
        if (battery == percent) return;
        battery = percent;
        invalidate();
    }

    /** Called with the smoothed device tilt, -1..1. */
    void setTilt(float x, float y) {
        if (Math.abs(x - tiltToX) + Math.abs(y - tiltToY) < .012f) return;
        tiltToX = x;
        tiltToY = y;
        invalidate();
    }

    void resume(boolean fresh) {
        calm = prefs.motion != Prefs.MOTION_FULL;
        if (prefs.motion == Prefs.MOTION_OFF) boot = 1;
        else boot = fresh ? 0 : .55f;
        lastFrame = 0;
        poke();
    }

    void setPowerSave(boolean on) {
        calm = on || prefs.motion != Prefs.MOTION_FULL;
        invalidate();
    }

    void sleep() {
        awakeUntil = 0;
        tellAwake(false);
    }

    void openArchive(boolean on) {
        openTarget = on ? 1 : 0;
        if (prefs.motion == Prefs.MOTION_OFF) open = openTarget;
        poke();
    }

    boolean archiveOpen() {
        return openTarget == 1;
    }

    void openDeck(boolean on) {
        deckTarget = on ? 1 : 0;
        if (on) controls.refresh();
        if (prefs.motion == Prefs.MOTION_OFF) deck = deckTarget;
        poke();
    }

    void openFolder(Slot s) {
        if (s != null) folder = s;
        folderTarget = s != null ? 1 : 0;
        if (prefs.motion == Prefs.MOTION_OFF) folderOpen = folderTarget;
        poke();
    }

    /** Closes the topmost layer. Returns false if only the ring is showing. */
    boolean stepBack() {
        if (folderTarget == 1) openFolder(null);
        else if (deckTarget == 1) openDeck(false);
        else if (openTarget == 1) openArchive(false);
        else return false;
        return true;
    }

    void goHome() {
        openFolder(null);
        openDeck(false);
        openArchive(false);
    }

    /** The menu took over: forget the finger. */
    void release() {
        pressed = null;
        invalidate();
    }

    private void poke() {
        awakeUntil = SystemClock.uptimeMillis() + AWAKE_MS;
        tellAwake(true);
        invalidate();
    }

    private void tellAwake(boolean on) {
        if (awakeTold == on) return;
        awakeTold = on;
        host.awake(on && !calm);
    }

    // ---- Layout -------------------------------------------------------------------------

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        layoutScene();
    }

    static float unitFor(float w, float h) {
        return Math.min(w, h * .50f);
    }

    private void layoutScene() {
        w = getWidth();
        h = getHeight();
        if (w == 0 || h == 0) return;
        unit = unitFor(w, h);
        ringR = unit * .37f;
        homeX = w / 2;
        // The keyboard also arrives as an inset; the home scene ignores it.
        float bottom = Math.min(insetBottom, 56 * dp);
        clockY = insetTop + (h - insetTop - bottom) * .585f;
        // Low enough to leave room for the weather, but the label below the ring stays clear of the keys.
        homeY = Math.min(insetTop + (h - insetTop - bottom) * .625f, keyY() - 100 * dp - ringR * .80f);
        cols = Math.max(4, Math.round(w / (96 * dp)));
        cellW = (w - 46 * dp) / cols;
        rowH = Math.min(cellW * 1.22f, 118 * dp);
        viewTop = insetTop + 58 * dp;
        if (ink != null || flag != null) {
            // One app per line of the page
            cols = 1;
            rowH = 52 * dp;
            viewTop = insetTop + 80 * dp;
        }
        viewBottom = h - insetBottom - 76 * dp;
        drumR = h * .62f;
        scroll = clampScroll(scroll == 0 ? scrollMin() : scroll);
        water = new RadialGradient(homeX, homeY, h * .62f,
                Tint.all(Tint.BACK, 0xFF0D3F4B, 0xFF06212A, 0xFF020B10), new float[]{0, .45f, 1}, Shader.TileMode.CLAMP);
        beam = new LinearGradient(0, homeY, 0, keyY(), Tint.all(Tint.FIGURE, 0x003AA9A8, 0x4450C8C4), null, Shader.TileMode.CLAMP);
        if (ink != null) {
            water = new RadialGradient(homeX, homeY, h * .66f, new int[]{0xFF33292A, 0xFF161315, 0xFF050506}, new float[]{0, .4f, 1}, Shader.TileMode.CLAMP);
            beam = new LinearGradient(0, homeY, 0, keyY(), 0x55BE141A, 0x08BE141A, Shader.TileMode.CLAMP);
        }
        if (flag != null) {
            water = new LinearGradient(0, 0, 0, h, new int[]{0xFF04361E, 0xFF0A6B3A, 0xFF042C18}, null, Shader.TileMode.CLAMP);
            beam = new LinearGradient(0, homeY, 0, keyY(), 0x44A0FFBE, 0x06A0FFBE, Shader.TileMode.CLAMP);
        }
        buildDeco();
        shortenLabels();
    }

    private float keyY() {
        return h - Math.min(insetBottom, 56 * dp) - 58 * dp;
    }

    /** Stepped window tracery behind the scene. */
    private void buildDeco() {
        deco.rewind();
        if (ink != null) {
            ink.windows(deco, homeX, insetTop + 12 * dp, homeY + ringR * .4f, w * .44f);
            return;
        }
        if (flag != null) {
            flag.rays(deco, homeX, starY(), h);
            return;
        }
        float top = insetTop + 18 * dp, s = unit / 10;
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 4; k++) {
                float x = homeX + side * (w / 2 - s * (.45f + k * .55f));
                float y0 = top + k * s * 1.1f, y1 = homeY - s * (.6f + k * .9f);
                deco.moveTo(homeX + side * s * (.7f + k * .35f), y0 - s * .5f);
                deco.lineTo(x - side * s * .5f, y0 - s * .5f);
                deco.lineTo(x, y0);
                deco.lineTo(x, y1);
                deco.lineTo(x - side * s * .3f, y1 + s * .3f);
                deco.lineTo(x - side * s * .3f, y1 + s * 1.2f);
            }
        }
    }

    private void shortenLabels() {
        if (cellW == 0) return;
        text.setTypeface(ink != null ? Ink.hand(getContext()) : strong);
        text.setTextSize((ink != null ? 29 : flag != null ? 19.5f : 11.5f) * dp);
        for (AppItem a : archive) a.shortLabel = shorten(a.label);
    }

    private String shorten(String s) {
        return TextUtils.ellipsize(s, text, ink != null || flag != null ? w - 170 * dp : cellW - 9 * dp, TextUtils.TruncateAt.END).toString();
    }

    private int rows() {
        return (archive.size() + cols - 1) / cols;
    }

    private float scrollMin() {
        return (viewBottom - viewTop) / 2 - rowH * .40f;
    }

    private float scrollMax() {
        return Math.max(scrollMin(), (rows() - 1) * rowH - scrollMin());
    }

    private float clampScroll(float s) {
        return Math.max(scrollMin(), Math.min(scrollMax(), s));
    }

    // ---- Motion -------------------------------------------------------------------------

    private float step() {
        return (float) (2 * Math.PI / Math.max(1, ring.size()));
    }

    private static float wrap(float a) {
        return (float) Math.IEEEremainder(a, 2 * Math.PI);
    }

    private float nearestSlot() {
        return Math.round(yaw / step()) * step();
    }

    private void settle(float target) {
        yawTarget = target;
        settling = true;
    }

    private static float ease(float from, float to, float dt, float speed) {
        float n = from + (to - from) * (1 - (float) Math.exp(-dt * speed));
        return Math.abs(to - n) < .002f ? to : n;
    }

    /** Advances everything by the time since the last frame. Returns true while anything still moves. */
    private boolean advance(long now) {
        float dt = lastFrame == 0 ? 0 : Math.min(.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        boolean moving = false;

        if (settling && mode != SPIN) {
            // Critically damped spring towards the slot.
            float k = 110, d = 21;
            yawVel += (k * (yawTarget - yaw) - d * yawVel) * dt;
            yaw += yawVel * dt;
            if (Math.abs(yawTarget - yaw) < .0015f && Math.abs(yawVel) < .01f) {
                yaw = yawTarget;
                yawVel = 0;
                settling = false;
            }
            moving = true;
        }
        if (ink != null && !calm) {
            if (dt > 0) moving |= ink.blow(dt, (yaw - yawBefore) / dt);
            yawBefore = yaw;
        }
        int tick = Math.round(yaw / step());
        if (tick != lastTick) {
            lastTick = tick;
            if (mode == SPIN || Math.abs(yawVel) > .6f) haptic(HapticFeedbackConstants.CLOCK_TICK);
        }
        if (mode != PULL && open != openTarget) {
            open = ease(open, openTarget, dt, 13);
            moving = true;
        }
        if (deck != deckTarget) {
            deck = ease(deck, deckTarget, dt, 9);
            moving = true;
        }
        if (folderOpen != folderTarget) {
            folderOpen = ease(folderOpen, folderTarget, dt, 13);
            moving = true;
        }
        if (boot < 1) {
            boot = Math.min(1, boot + dt / 1.0f);
            moving = true;
        }
        if (ripple < 1) {
            ripple = Math.min(1, ripple + dt / .7f);
            moving = true;
        }
        if (tiltX != tiltToX || tiltY != tiltToY) {
            tiltX = ease(tiltX, tiltToX, dt, 9);
            tiltY = ease(tiltY, tiltToY, dt, 9);
            moving = true;
        }
        for (int i = 0; i < keyPress.length; i++) {
            float to = pressedKey == i ? 1 : 0;
            if (keyPress[i] != to) {
                keyPress[i] = ease(keyPress[i], to, dt, 18);
                moving = true;
            }
        }
        for (Slot a : ring) moving |= press(a, dt);
        if (folderOpen > 0) for (AppItem a : folder.apps) moving |= press(a, dt);
        if (open > 0) for (AppItem a : archive) moving |= press(a, dt);
        if (scroller.computeScrollOffset()) {
            scroll = scroller.getCurrY();
            moving = true;
        }
        long left = awakeUntil - now;
        if (left <= 0) {
            if (mode == NONE) tellAwake(false);
        } else if (!calm) {
            float life = Math.min(1, left / (float) FADE_MS);
            ambient += dt * .11f * life;
            scan += dt * .22f * life;
            air += dt * life;
        }
        return moving;
    }

    private boolean press(Touchable a, float dt) {
        float to = a == pressed || a == dropOn ? 1 : 0;
        if (a.press == to) return false;
        a.press = ease(a.press, to, dt, 18);
        return true;
    }

    private void haptic(int kind) {
        if (prefs.haptics) performHapticFeedback(kind);
    }

    // ---- Drawing ------------------------------------------------------------------------

    @Override protected void onDraw(Canvas c) {
        if (w == 0) return;
        long now = SystemClock.uptimeMillis();
        boolean moving = advance(now);
        host.archive(open);
        hits = 0;
        drawWater(c);
        if (open < 1) drawHome(c);
        if (folderOpen > 0) drawFolder(c);
        if (open > 0) drawArchive(c);
        if (moving) {
            postInvalidateOnAnimation();
        } else if (now < awakeUntil && !calm && open < 1) {
            postInvalidateDelayed(33); // Ambient light is fine at 30 frames.
        } else if (now < awakeUntil) {
            postInvalidateDelayed(awakeUntil - now + 1); // One last frame to switch the sensor off.
        } else {
            lastFrame = 0;
        }
    }

    private void drawWater(Canvas c) {
        c.drawColor(ink != null ? 0xFF050506 : Tint.of(Tint.BACK, 0xFF020B10));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(water);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        paint.setStyle(flag != null ? Paint.Style.FILL : Paint.Style.STROKE);
        paint.setStrokeWidth(dp);
        paint.setColor(flag != null ? raw(Flag.WHITE, .055f) : raw(ink != null ? Ink.IVORY : Tint.of(Tint.BACK, 0xFF4FB4B8), (ink != null ? .09f : .13f) * (1 - .6f * open)));
        c.save();
        c.translate(-tiltX * 7 * dp, tiltY * 5 * dp);
        c.drawPath(deco, paint);
        c.restore();
    }

    private void drawHome(Canvas c) {
        float all = Math.max(0, 1 - open * 1.5f);
        // The ring makes room for the towers.
        float fade = all * Math.max(0, 1 - deck * 1.6f);
        float grow = 1 - (float) Math.pow(1 - boot, 3);
        float y = homeY + open * h * .22f;
        space.look(homeX, y, ringR * 3.1f, PITCH + open * .7f + tiltY * .10f, tiltX * .20f);
        if (all <= 0) return;
        drawClock(c, all);
        drawKeys(c, all);
        if (deck > 0) drawTowers(c, all);
        if (fade <= 0) return;

        // Light cone from the console
        work.rewind();
        float ky = keyY() - 20 * dp;
        work.moveTo(homeX - 26 * dp, ky);
        work.lineTo(homeX + 26 * dp, ky);
        work.lineTo(homeX + ringR * 1.02f, y + ringR * .1f);
        work.lineTo(homeX - ringR * 1.02f, y + ringR * .1f);
        work.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(beam);
        paint.setAlpha(Math.round(255 * fade * grow));
        c.drawPath(work, paint);
        paint.setShader(null);
        glowAt(c, homeX, y, ringR * 1.5f, ringR * .75f, .30f * fade * grow);

        if (ink != null) ink.chain(c, space, paint, false, ringR, yaw, fade);
        else if (flag != null) {
            flag.world(c, space, paint, ringR * .93f, .16f * (float) Math.sin(yaw) + .03f * (float) Math.sin(ambient * 5), fade * grow);
            flag.band(c, space, paint, false, ringR, yaw, fade);
        } else drawBand(c, false, fade);
        Tint.use(Tint.FIGURE);
        if (ink == null && flag == null) drawBattery(c, fade * grow);
        Tint.use(Tint.SIGNS);

        int n = Math.min(ring.size(), order.length);
        for (int i = 0; i < n; i++) order[i] = i;
        // Insertion sort by depth, back to front.
        for (int i = 1; i < n; i++) {
            Integer v = order[i];
            float d = slotDepth(v);
            int j = i - 1;
            while (j >= 0 && slotDepth(order[j]) > d) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = v;
        }
        int k = 0;
        while (k < n && slotDepth(order[k]) < -.02f) drawSlot(c, order[k++], fade, grow);
        float size = ringR * .70f;
        float charge = battery < 0 ? 1 : battery / 100f;
        Weather.Report sees = prefs.weather ? weather.report : null;
        if (sees != null) sky.draw(c, space, paint, false, sees.code, sees.daylight, size, air, fade * grow, dp);
        Tint.use(Tint.FIGURE);
        if (ink != null) drawBook(c, size, fade, grow);
        else if (flag != null) drawStar(c, fade, grow);
        else city.draw(c, space, paint, size, yaw * .5f + ambient, grow, fade, charge, controls.level, air, dp);
        Tint.use(Tint.SIGNS);
        if (sees != null) sky.draw(c, space, paint, true, sees.code, sees.daylight, size, air, fade * grow, dp);
        drawWeather(c, sees, size, fade * grow);
        Tint.use(Tint.FIGURE);
        if (ink == null && flag == null && battery >= 0 && boot == 1) drawCharge(c, size, charge, fade);
        if (ink == null && flag == null) scan(c, size, grow, fade);
        Tint.use(Tint.SIGNS);
        if (ink != null) ink.chain(c, space, paint, true, ringR, yaw, fade);
        else if (flag != null) flag.band(c, space, paint, true, ringR, yaw, fade);
        else drawBand(c, true, fade);
        if (ripple < 1) drawRipple(c, fade);
        for (; k < n; k++) {
            drawSlot(c, order[k], fade, grow);
        }
        if (mode == DRAG && pressed instanceof Slot) {
            drawGap(c);
            drawDragged(c, (Slot) pressed);
        }
        drawFrontLabel(c, fade, y);
    }

    /** The notebook inside the chain and the apple above it. A page turns with every place of the ring. */
    private void drawBook(Canvas c, float size, float fade, float grow) {
        float leaf = yaw / step();
        leaf = 1 - (leaf - (float) Math.floor(leaf));
        ink.book(c, space, paint, size, .22f * (float) Math.sin(yaw) + .05f * (float) Math.sin(ambient * 6), leaf, fade * grow);
        space.project(0, 0, 0);
        float r = ringR * .235f, bottom = space.sy, bob = (float) Math.sin(air * 1.3f) * 2.5f * dp;
        float x = homeX - tiltX * 6 * dp, y = appleY() - (1 - grow) * 60 * dp + bob;
        ink.ray(c, paint, homeX, y + r * .8f, r * .95f, bottom, r * .42f, fade * grow);
        ink.apple(c, paint, x, y, r, battery < 0 ? 100 : battery, tiltX * 9 + 2 * (float) Math.sin(air * .9f), fade * grow);
        if (battery < 0) return;
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(16.5f * dp);
        text.setColor(raw(battery <= 15 ? Ink.EMBER : Ink.IVORY, fade * grow));
        c.drawText(Ink.digits(battery + " %"), x + r * 1.28f, y + r * .2f, text);
    }

    /** The star turns a little with the ring, so that the light wanders over it. */
    private void drawStar(Canvas c, float fade, float grow) {
        float r = starR(), x = homeX - tiltX * 6 * dp, y = starY() - (1 - grow) * 50 * dp + (float) Math.sin(air * 1.2f) * 2.5f * dp;
        glowAt(c, x, y, r * 1.7f, r * 1.7f, .55f * fade * grow);
        flag.star(c, flat, paint, x, y, r, .55f * (float) Math.sin(yaw) + .16f * (float) Math.sin(ambient * 7) + tiltX * .25f, battery < 0 ? 1 : battery / 100f, fade * grow);
        if (battery < 0) return;
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(15.5f * dp);
        text.setColor(raw(battery <= 15 ? Flag.LOW : Flag.WHITE, fade * grow));
        c.drawText(battery + " %", x + r * .42f, y - r * .60f, text);
    }

    private float starR() {
        return ringR * .50f;
    }

    private float starY() {
        return homeY - ringR * .90f;
    }

    private float appleY() {
        return homeY - ringR * 1.06f;
    }

    private float slotDepth(int i) {
        return (float) Math.cos(i * step() + yaw);
    }

    private void glowAt(Canvas c, float x, float y, float rx, float ry, float a) {
        if (a <= 0) return;
        c.save();
        c.translate(x, y);
        c.scale(rx, ry);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(glow);
        paint.setAlpha(Math.round(255 * Math.min(1, a)));
        c.drawCircle(0, 0, 1, paint);
        paint.setShader(null);
        c.restore();
    }

    /** The copper ring, drawn as two halves so the city can stand inside it. */
    private void drawBand(Canvas c, boolean front, float fade) {
        float in = ringR * .91f, out = ringR * 1.11f, thick = -ringR * .07f;
        float from = front ? -90 : 90;
        int seg = 30;
        if (front) {
            work.rewind();
            for (int i = 0; i <= seg; i++) band(out, 0, from + 180f * i / seg, i == 0);
            for (int i = seg; i >= 0; i--) band(out, thick, from + 180f * i / seg, false);
            work.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(RUST, fade));
            c.drawPath(work, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp);
            paint.setColor(alpha(0x8F5B38, fade));
            c.drawPath(work, paint);
        }
        work.rewind();
        for (int i = 0; i <= seg; i++) band(out, 0, from + 180f * i / seg, i == 0);
        for (int i = seg; i >= 0; i--) band(in, 0, from + 180f * i / seg, false);
        work.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(front ? 0x2A1C16 : 0x1C1613, fade * .95f));
        c.drawPath(work, paint);

        // Lamps and notches turn with the ring, so you see and feel what you are turning.
        int lamps = 0;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int pass = 0; pass < 2; pass++) {
            lamps = 0;
            for (int i = 0; i < 36; i++) {
                boolean big = i % 3 == 0;
                if (big != (pass == 1)) continue;
                double a = i * Math.PI / 18 + yaw;
                if (Math.cos(a) >= 0 != front) continue;
                float sa = (float) Math.sin(a), ca = (float) Math.cos(a);
                float r0 = ringR * (big ? .95f : .985f), r1 = ringR * (big ? 1.07f : 1.035f);
                space.project(r0 * sa, 0, r0 * ca);
                lamp[lamps] = space.sx;
                lamp[lamps + 1] = space.sy;
                space.project(r1 * sa, 0, r1 * ca);
                lamp[lamps + 2] = space.sx;
                lamp[lamps + 3] = space.sy;
                lamps += 4;
            }
            paint.setStrokeWidth(dp * (pass == 1 ? (front ? 3.4f : 2.2f) : 1.2f));
            paint.setColor(alpha(pass == 1 ? AQUA : COPPER, fade * (front ? .85f : .45f)));
            c.drawLines(lamp, 0, lamps, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
        circle(c, out, 0, from, seg, dp * (front ? 1.8f : 1f), alpha(COPPER, fade * (front ? 1 : .55f)));
        circle(c, in, 0, from, seg, dp * (front ? 1.4f : 1f), alpha(COPPER, fade * (front ? .8f : .45f)));
    }

    private void band(float r, float y, float deg, boolean start) {
        double a = Math.toRadians(deg);
        space.project(r * (float) Math.sin(a), y, r * (float) Math.cos(a));
        if (start) work.moveTo(space.sx, space.sy);
        else work.lineTo(space.sx, space.sy);
    }

    /** Half a circle lying in the ring plane, starting at the given angle. */
    private void circle(Canvas c, float r, float y, float from, int seg, float width, int color) {
        work.rewind();
        for (int i = 0; i <= seg; i++) band(r, y, from + 180f * i / seg, i == 0);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        c.drawPath(work, paint);
    }

    /** Inner circle that is lit as far as the battery is charged. */
    private void drawBattery(Canvas c, float fade) {
        if (battery < 0) return;
        float r = ringR * .80f;
        paint.setStyle(Paint.Style.STROKE);
        for (int pass = 0; pass < 2; pass++) {
            float sweep = pass == 0 ? 360 : 360f * battery / 100;
            if (sweep <= 0) continue;
            int seg = Math.max(2, Math.round(sweep / 6));
            work.rewind();
            for (int i = 0; i <= seg; i++) band(r, 0, sweep * i / seg, i == 0);
            paint.setStrokeWidth(dp * (pass == 0 ? 1 : 2.4f));
            paint.setColor(alpha(pass == 0 ? DEEP : battery <= 15 ? AMBER : AQUA, fade * (pass == 0 ? .5f : .75f)));
            c.drawPath(work, paint);
        }
    }

    /** A ring of light runs up the city, once at the start and then now and then. */
    private void scan(Canvas c, float size, float grow, float fade) {
        if (boot < 1) scanRing(c, size, city.height() * grow, .9f * fade);
        else if (!calm && SystemClock.uptimeMillis() < awakeUntil) {
            float life = Math.min(1, (awakeUntil - SystemClock.uptimeMillis()) / (float) FADE_MS);
            float t = scan % 1;
            scanRing(c, size, t * city.height(), .55f * (float) Math.sin(Math.PI * t) * life * fade);
        }
    }

    private void scanRing(Canvas c, float size, float height, float a) {
        float r = size * Math.max(.08f, .95f - height * .62f);
        circle(c, r, height * size, 0, 24, dp * 1.4f, alpha(ICE, a));
        circle(c, r, height * size, 180, 24, dp * 1.4f, alpha(ICE, a * .6f));
    }

    private void drawRipple(Canvas c, float fade) {
        float x = ringR * (float) Math.sin(rippleAngle), z = ringR * (float) Math.cos(rippleAngle);
        for (int k = 0; k < 2; k++) {
            float t = ripple - k * .16f;
            if (t <= 0) continue;
            float r = ringR * (.15f + .9f * t);
            work.rewind();
            for (int i = 0; i <= 40; i++) {
                double a = i * Math.PI / 20;
                space.project(x + r * (float) Math.sin(a), 0, z + r * (float) Math.cos(a));
                if (i == 0) work.moveTo(space.sx, space.sy);
                else work.lineTo(space.sx, space.sy);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp * 2 * (1 - t) + dp * .5f);
            paint.setColor(alpha(ICE, fade * .8f * (1 - t)));
            c.drawPath(work, paint);
        }
    }

    /** Marks the battery level on the spire. */
    private void drawCharge(Canvas c, float size, float charge, float fade) {
        int tint = battery <= 15 ? AMBER : ICE;
        float at = charge * city.height() * size, r = size * city.radius(charge * city.height());
        circle(c, r, at, 0, 16, dp * 2, alpha(tint, fade));
        circle(c, r, at, 180, 16, dp * 1.4f, alpha(tint, fade * .5f));
        space.project(r, at, 0);
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(13 * dp);
        text.setColor(alpha(tint, fade));
        c.drawText(battery + " %", space.sx + 7 * dp, space.sy + 4.5f * dp, text);
    }

    /** Temperature and sky in words, above the spire. */
    private void drawWeather(Canvas c, Weather.Report r, float size, float fade) {
        weatherRect.setEmpty();
        if (r == null && weatherHint == null) return;
        float above;
        if (flag != null) above = starY() - starR() - 6 * dp;
        else if (ink != null) above = appleY() - ringR * .235f * 1.3f;
        else {
            space.project(0, size * city.clear(), 0);
            above = space.sy;
        }
        // In the middle between the strip and the figure. Without the strip, just above the figure.
        float free = prefs.strip ? chips[Strip.EVENT].bottom : clockRect.bottom;
        float x = homeX, y = Math.max(Math.max((free + above) / 2, above - 58 * dp) + 3 * dp, free + 30 * dp), half = 84 * dp;
        weatherRect.set(x - half, y - 32 * dp, x + half, y + 28 * dp);
        if (r != null) {
            text.setTypeface(light);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize((ink != null ? 38 : 34) * dp);
            for (int l = 1; l >= 0; l--) {
                text.setColor(alpha(l == 0 ? ICE : 0x2F8C96, fade * (l == 0 ? 1 : .8f)));
                c.drawText(ink != null ? Ink.digits(r.degrees) : r.degrees, x - tiltX * l * 3 * dp + 4 * dp, y + l * 1.4f * dp, text);
            }
        }
        text.setTypeface(strong);
        text.setTextSize(12 * dp * big);
        String s = r != null ? r.what : weatherHint;
        label(c, TextUtils.ellipsize(s, text, 2 * half, TextUtils.TruncateAt.END).toString(), x, y + 18 * dp, 12 * dp, alpha(r != null ? 0xA6DEDA : AMBER, fade));
    }

    /** Where the dragged tile would be put between its neighbours. */
    private void drawGap(Canvas c) {
        if (dropGap < 0) return;
        double a = (dropGap - .5f) * step() + yaw;
        float sa = (float) Math.sin(a), ca = (float) Math.cos(a);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(6 * dp);
        paint.setColor(alpha(AMBER, 1));
        space.project(ringR * .92f * sa, 0, ringR * .92f * ca);
        float x = space.sx, y = space.sy;
        space.project(ringR * 1.1f * sa, 0, ringR * 1.1f * ca);
        c.drawLine(x, y, space.sx, space.sy, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private static Bitmap iconOf(Slot s) {
        return s.isFolder() ? null : s.apps.get(0).icon;
    }

    private void drawSlot(Canvas c, int i, float fade, float grow) {
        Slot app = ring.get(i);
        if (mode == DRAG && app == pressed) return;
        float a = i * step() + yaw, sin = (float) Math.sin(a), cos = (float) Math.cos(a);
        float near = (cos + 1) / 2;
        float in = Math.max(0, Math.min(1, grow * 1.5f - .5f * (1 - near)));
        float half = unit * .075f * (.6f + .4f * in);
        float lift = app.press * ringR * .16f;
        // Pressed tiles come towards the finger.
        float r = ringR + lift, b = wrap(a) * .42f;
        if (Math.abs(wrap(a)) > Math.PI / 2) b = (float) (Math.signum(wrap(a)) * Math.PI - wrap(a)) * -.42f;
        float bs = (float) Math.sin(b), bc = (float) Math.cos(b);
        float x = r * sin, y = half * 1.16f + lift * .35f, z = r * cos;
        space.project(x, 0, z);
        glowAt(c, space.sx, space.sy, half * 1.7f * space.scale, half * .6f * space.scale, (.25f + .35f * near) * fade * in);
        float leanX = 0, leanY = -.10f;
        if (app.press > 0) {
            // Tilt around the point that is being touched.
            space.project(x, y, z);
            float s = half * space.scale;
            leanX = clamp1((touchX - space.sx) / s) * .35f * app.press;
            leanY += clamp1((touchY - space.sy) / s) * .30f * app.press;
        }
        plateAt(c, space, x, y, z, bs, bc, leanX, leanY, half, ink != null ? half * 1.14f : half, half * .30f, iconOf(app),
                fade * in * (.42f + .58f * near), ink != null || flag != null ? Math.max(app.press, Math.max(0, near * 12 - 11)) : app.press, true);
        if (app.isFolder()) drawMinis(c, app, fade * in * (.42f + .58f * near), Math.max(app.press, Math.max(0, near * 12 - 11)));
        remember(app);
    }

    /** Up to four small icons on the plate that was drawn last. */
    private void drawMinis(Canvas c, Slot s, float a, float folderHot) {
        c.save();
        c.concat(matrix);
        bitmapPaint.setAlpha(Math.round(255 * a));
        for (int k = 0; k < Math.min(4, s.apps.size()); k++) {
            float x = k % 2 == 0 ? -.40f : .40f, y = k < 2 ? -.38f : .42f, half = .32f;
            if (ink != null) {
                x *= .85f;
                y = k < 2 ? -.20f : .48f;
                half = .29f;
            } else if (flag != null) {
                x *= .75f;
                y = k < 2 ? -.30f : .30f;
                half = .26f;
            }
            mini.set(x - half, y - half, x + half, y + half);
            paint.setStyle(Paint.Style.FILL);
            Bitmap b = s.apps.get(k).icon;
            if (flag != null) {
                if (prefs.holoIcons) bitmapPaint.setColorFilter(folderHot > .5f ? flag.white : flag.dark);
                if (b != null) c.drawBitmap(b, null, mini, bitmapPaint);
                bitmapPaint.setColorFilter(null);
                continue;
            }
            paint.setColor(alpha(0x021217, a * .55f));
            c.drawRoundRect(mini, .08f, .08f, paint);
            if (b != null) c.drawBitmap(b, null, mini, bitmapPaint);
        }
        c.restore();
    }

    private void drawDragged(Canvas c, Slot app) {
        float half = unit * .12f;
        flat.look(touchX, touchY - half * .5f, unit * 1.4f, 0, 0);
        plateAt(c, flat, 0, 0, 0, 0, 1, clamp1((touchX - prevX) / (12 * dp)) * -.4f, -.1f, half, half, half * .3f, iconOf(app), 1, 1, true);
        if (app.isFolder()) drawMinis(c, app, 1, 1);
    }

    private static float clamp1(float v) {
        return Math.max(-1, Math.min(1, v));
    }

    /**
     * Draws a glass plate with copper edges in space.
     *
     * @param bs,bc  sine and cosine of the turn around the upright axis
     * @param lx,ly  small extra lean to the side and back
     */
    private void plateAt(Canvas c, Space s, float x, float y, float z, float bs, float bc, float lx, float ly,
                         float hw, float hh, float thick, Bitmap icon, float a, float hot, boolean slices) {
        // Right, up and normal of the plate.
        float cs = bc * 1 - bs * lx, sn = bs + bc * lx;
        float len = (float) Math.hypot(cs, sn);
        cs /= len;
        sn /= len;
        float rx = cs, rz = -sn;
        float cu = (float) Math.cos(ly), su = (float) Math.sin(ly);
        float ux = su * sn, uy = cu, uz = su * cs;
        float nx = sn * cu, ny = -su, nz = cs * cu;
        int layers = slices ? 3 : 1;
        for (int l = layers; l >= 0; l--) {
            float t = -thick * l / layers;
            float ox = x + nx * t, oy = y + ny * t, oz = z + nz * t;
            corner(s, 0, ox - rx * hw + ux * hh, oy + uy * hh, oz - rz * hw + uz * hh);
            corner(s, 2, ox + rx * hw + ux * hh, oy + uy * hh, oz + rz * hw + uz * hh);
            corner(s, 4, ox + rx * hw - ux * hh, oy - uy * hh, oz + rz * hw - uz * hh);
            corner(s, 6, ox - rx * hw - ux * hh, oy - uy * hh, oz - rz * hw - uz * hh);
            if (!matrix.setPolyToPoly(SQUARE, 0, quad, 0, 4)) return;
            Path plate = flag != null ? flag.disc : ink != null ? ink.arch : this.plate;
            c.save();
            c.concat(matrix);
            if (l > 0) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(flag != null ? raw(l == layers ? Flag.NIGHT : 0x8DB99B, a * .9f) : alpha(l == layers ? 0x0A2A33 : RUST, a * (l == layers ? .75f : .9f)));
                c.drawPath(plate, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(alpha(0x06222B, a * .82f));
                c.drawPath(plate, paint);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(glass);
                paint.setAlpha(Math.round(255 * a * (1 - hot)));
                c.drawPath(plate, paint);
                if (hot > 0) {
                    paint.setShader(glassHot);
                    paint.setAlpha(Math.round(255 * a * hot));
                    c.drawPath(plate, paint);
                }
                paint.setShader(null);
                if (icon != null && flag != null) {
                    drawSign(c, icon, a, hot);
                } else if (icon != null) {
                    bitmapPaint.setAlpha(Math.round(255 * a));
                    c.drawBitmap(icon, null, ink != null ? LOWER : ICON, bitmapPaint);
                    if (ink != null && hot > 0 && prefs.holoIcons) {
                        bitmapPaint.setColorFilter(ink.red);
                        bitmapPaint.setAlpha(Math.round(255 * a * hot));
                        c.drawBitmap(icon, null, LOWER, bitmapPaint);
                        bitmapPaint.setColorFilter(null);
                    }
                }
                paint.setStyle(Paint.Style.STROKE);
                if (flag != null) {
                    paint.setStrokeWidth(.06f);
                    paint.setColor(raw(hot > .5f ? 0xFFFFFF : Flag.GREEN, a));
                    c.drawPath(flag.rim, paint);
                    c.restore();
                    continue;
                }
                paint.setStrokeWidth(.05f);
                paint.setColor(ink != null ? raw(0xC9C5BF, a) : alpha(hot > .5f ? AMBER : COPPER, a));
                c.drawPath(plate, paint);
                // Light catching the upper edge
                paint.setStrokeWidth(ink != null ? .018f : .03f);
                paint.setColor(alpha(ICE, a * (ink != null ? .4f : .75f)));
                if (ink != null) {
                    c.drawPath(ink.inner, paint);
                } else {
                    c.drawLine(-.60f, -.93f, .84f, -.93f, paint);
                    c.drawLine(-.93f, -.60f, -.93f, .10f, paint);
                }
            }
            c.restore();
        }
        rect.set(Math.min(quad[0], quad[6]), Math.min(quad[1], quad[3]), Math.max(quad[2], quad[4]), Math.max(quad[5], quad[7]));
    }

    /** Dark green on a white disc, white on a green one. Original icons keep their colours. */
    private void drawSign(Canvas c, Bitmap icon, float a, float hot) {
        for (int pass = 0; pass < 2; pass++) {
            float part = !prefs.holoIcons ? 1 - pass : pass == 0 ? 1 - hot : hot;
            if (part <= 0) continue;
            if (prefs.holoIcons) bitmapPaint.setColorFilter(pass == 0 ? flag.dark : flag.white);
            bitmapPaint.setAlpha(Math.round(255 * a * part));
            c.drawBitmap(icon, null, INSIDE, bitmapPaint);
        }
        bitmapPaint.setColorFilter(null);
    }

    private void corner(Space s, int i, float x, float y, float z) {
        s.project(x, y, z);
        quad[i] = s.sx;
        quad[i + 1] = s.sy;
    }

    private void remember(Touchable a) {
        if (hits == hitItem.length) return;
        hitItem[hits] = a;
        hitRect[hits++].set(rect);
    }

    private void label(Canvas c, String s, float x, float y, float size, int color) {
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size * big);
        text.setColor(color);
        c.drawText(s, x, y, text);
    }

    private void drawClock(Canvas c, float fade) {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        String time = DateFormat.format(h24 ? "HH:mm" : "h:mm", now).toString();
        if (ink != null) time = Ink.digits(time);
        String date = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now).toString();
        if (ink != null) date = Ink.digits(date);
        if (flag != null) date = Say.longDate(now);
        float size = Math.min(unit * (ink != null ? .29f : flag != null ? .25f : .235f), 104 * dp);
        float base = insetTop + (clockY - unit * .56f - insetTop) * .34f + size * .36f;
        base = Math.max(base, insetTop + size * .95f);
        text.setTypeface(light);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size);
        // Three layers at different depths make the digits float.
        for (int l = 2; l >= 0; l--) {
            float ox = -tiltX * l * 3.2f * dp, oy = (tiltY * 3.2f + (ink != null ? 1.8f : 1.1f)) * l * dp;
            text.setColor(l == 0 ? alpha(ICE, fade) : ink != null ? raw(l == 1 ? Ink.BLOOD : 0x4A0A0D, fade) : alpha(l == 1 ? 0x2F8C96 : 0x174B56, fade * .8f));
            c.drawText(time, homeX + ox, base + oy, text);
        }
        float half = text.measureText(time) / 2;
        clockRect.set(homeX - half, base - size * .85f, homeX + half, base + 34 * dp);
        label(c, date, homeX, base + 28 * dp, 14 * dp, alpha(0xA6DEDA, fade));
        drawStrip(c, base + 48 * dp, fade);
    }

    /** The glass strip below the clock. */
    private void drawStrip(Canvas c, float top, float fade) {
        for (RectF r : chips) r.setEmpty();
        if (!prefs.strip) return;
        boolean charging = !strip.charge.isEmpty();
        float gap = 8 * dp, side = Math.max(16 * dp, (w - 460 * dp) / 2), room = w - 2 * side;
        float third = charging ? room * .27f : 0, alarmW = charging ? room * .27f : room * .34f;
        float eventW = room - alarmW - third - gap * (charging ? 2 : 1);
        float x = side;
        chip(c, Strip.EVENT, x, top, eventW, strip.eventWhen, strip.event, fade);
        x += eventW + gap;
        chip(c, Strip.ALARM, x, top, alarmW, strip.alarmDay, strip.alarm, fade);
        x += alarmW + gap;
        if (charging) chip(c, Strip.CHARGE, x, top, third, Say.of(strip.chargeTitle), Say.of(strip.charge), fade);
    }

    private void chip(Canvas c, int i, float x, float y, float cw, String caption, String value, float fade) {
        float ch = 46 * dp, a = 10 * dp, s = 3 * dp;
        chips[i].set(x, y, x + cw, y + ch);
        if (flag != null) {
            c.save();
            c.translate(-tiltX * 2 * dp, tiltY * 1.5f * dp);
            flag.card(c, paint, x, y, x + cw, y + ch, 10 * dp, fade);
            flag.mark(c, paint, x + 16 * dp, y + 15 * dp, 7 * dp, raw(Flag.GREEN, fade));
            text.setTextAlign(Paint.Align.LEFT);
            note(c, caption, strong, 12.5f * dp, x + 27 * dp, y + 19 * dp, cw - 33 * dp, raw(0x0A7D3E, fade));
            note(c, value, strong, 16 * dp, x + 12 * dp, y + 38 * dp, cw - 20 * dp, raw(Flag.WRITING, fade));
            c.restore();
            return;
        }
        if (ink != null) {
            c.save();
            c.translate(-tiltX * 2 * dp, tiltY * 1.5f * dp);
            ink.slip(c, paint, x, y, cw, ch, fade);
            text.setTextAlign(Paint.Align.LEFT);
            note(c, Ink.digits(caption), strong, 14.5f * dp, x + 11 * dp, y + 17 * dp, cw - 16 * dp, raw(Ink.BLOOD, fade));
            note(c, value, Ink.hand(getContext()), 23 * dp, x + 11 * dp, y + 37 * dp, cw - 16 * dp, raw(Ink.INK, fade));
            c.restore();
            return;
        }
        c.save();
        c.translate(-tiltX * 2 * dp, tiltY * 1.5f * dp);
        for (int l = 1; l >= 0; l--) {
            float o = l * 3 * dp;
            work.rewind();
            work.moveTo(x + a, y + o);
            work.lineTo(x + cw - s, y + o);
            work.lineTo(x + cw, y + s + o);
            work.lineTo(x + cw, y + ch - a + o);
            work.lineTo(x + cw - a, y + ch + o);
            work.lineTo(x + s, y + ch + o);
            work.lineTo(x, y + ch - s + o);
            work.lineTo(x, y + a + o);
            work.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(l == 1 ? alpha(RUST, fade * .8f) : raw(Tint.of(Tint.BACK, 0xFF0C3640), fade * .96f));
            c.drawPath(work, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * dp);
        paint.setColor(alpha(COPPER, fade * .9f));
        c.drawPath(work, paint);
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(11 * dp);
        text.setColor(alpha(AMBER, fade));
        c.drawText(TextUtils.ellipsize(caption, text, cw - 14 * dp, TextUtils.TruncateAt.END).toString(), x + 12 * dp, y + 18 * dp, text);
        text.setTextSize(14 * dp);
        text.setColor(alpha(ICE, fade));
        c.drawText(TextUtils.ellipsize(value, text, cw - 20 * dp, TextUtils.TruncateAt.END).toString(), x + 12 * dp, y + 36 * dp, text);
        c.restore();
    }

    private void note(Canvas c, String s, Typeface face, float size, float x, float y, float room, int color) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setColor(color);
        c.drawText(TextUtils.ellipsize(s, text, room, TextUtils.TruncateAt.END).toString(), x, y, text);
    }

    // ---- Towers -------------------------------------------------------------------------

    private float towerX(int i) {
        return homeX + (i - 1.5f) * Math.min(unit * .235f, 120 * dp);
    }

    private float towerBase() {
        return homeY + ringR * .50f;
    }

    private float towerHeight() {
        return unit * .56f;
    }

    /** Four glass towers that are filled with light as far as their value. */
    private void drawTowers(Canvas c, float fade) {
        float grow = deck * deck * (3 - 2 * deck), r = unit * .062f, tall = towerHeight() * grow;
        for (int i = 0; i < Controls.COUNT; i++) {
            float x = towerX(i), y = towerBase(), v = controls.level[i];
            boolean ok = controls.allowed(i), held = sliding == i;
            flat.look(x, y, unit * 2.4f, .30f + tiltY * .10f, tiltX * .22f + (homeX - x) / unit * .35f);
            glowAt(c, x, y, r * 3.2f, r * 1.3f, .5f * fade * grow);
            hexagon(flat, r * 1.55f, 0);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(RUST, fade * deck));
            c.drawPath(work, paint);
            stroke(c, 1.6f, alpha(held ? AMBER : COPPER, fade * deck));
            // Empty glass, then the light inside it
            walls(c, r, 0, tall, alpha(0x124C58, fade * .30f), alpha(0x3C8F98, fade * .55f), 1);
            float level = tall * (ok ? v : 0);
            if (level > 0 && flag != null) walls(c, r, 0, level, raw(held ? 0x5BE394 : 0x2CC46C, fade * .60f), raw(Flag.WHITE, fade), 1.6f);
            else if (level > 0 && ink != null) walls(c, r, 0, level, raw(Ink.RED, fade * (held ? .75f : .50f)), raw(Ink.EMBER, fade * (held ? 1 : .8f)), 1.6f);
            else if (level > 0) walls(c, r, 0, level, alpha(held ? 0xC98A3A : 0x3FB9B6, fade * .50f), alpha(held ? AMBER : AQUA, fade), 1.6f);
            for (int q = 1; q < 4; q++) {
                hexagon(flat, r * 1.0f, tall * q / 4);
                stroke(c, .8f, alpha(0x3C8F98, fade * .45f));
            }
            hexagon(flat, r * 1.12f, level);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(held ? AMBER : ICE, fade * deck * .75f));
            c.drawPath(work, paint);
            hexagon(flat, r, tall);
            stroke(c, 1.2f, alpha(AQUA, fade * .7f));
            float shown = fade * Math.max(0, deck * 2 - 1);
            flat.project(0, tall, 0);
            label(c, !ok ? Say.of("Erlauben") : ink != null ? Ink.digits(Math.round(v * 100) + " %") : Math.round(v * 100) + " %", x, flat.sy - 14 * dp, 14 * dp, alpha(held || !ok ? AMBER : ICE, shown));
            label(c, Say.of(Controls.NAMES[i]), x, y + r * 1.4f + 22 * dp, 13 * dp, alpha(0xA6DEDA, shown));
        }
    }

    private void stroke(Canvas c, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width * dp);
        paint.setColor(color);
        c.drawPath(work, paint);
    }

    private void hexagon(Space s, float r, float y) {
        work.rewind();
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + .26;
            s.project(r * (float) Math.sin(a), y, r * (float) Math.cos(a));
            if (k == 0) work.moveTo(s.sx, s.sy);
            else work.lineTo(s.sx, s.sy);
        }
        work.close();
    }

    /** The six walls of a tower, those at the back first. */
    private void walls(Canvas c, float r, float y0, float y1, int fill, int edge, float width) {
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < 6; k++) {
                double a = k * Math.PI / 3 + .26, b = a + Math.PI / 3;
                if (Math.cos((a + b) / 2) > 0 != (pass == 1)) continue;
                float xa = r * (float) Math.sin(a), za = r * (float) Math.cos(a), xb = r * (float) Math.sin(b), zb = r * (float) Math.cos(b);
                work.rewind();
                flat.project(xa, y0, za);
                work.moveTo(flat.sx, flat.sy);
                flat.project(xb, y0, zb);
                work.lineTo(flat.sx, flat.sy);
                flat.project(xb, y1, zb);
                work.lineTo(flat.sx, flat.sy);
                flat.project(xa, y1, za);
                work.lineTo(flat.sx, flat.sy);
                work.close();
                if (pass == 1) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(fill);
                    c.drawPath(work, paint);
                }
                stroke(c, pass == 1 ? width : width * .5f, edge);
            }
        }
    }

    private int towerAt(float x, float y) {
        if (y > towerBase() + 48 * dp || y < towerBase() - towerHeight() - 40 * dp) return -1;
        for (int i = 0; i < Controls.COUNT; i++) {
            if (Math.abs(x - towerX(i)) < (towerX(1) - towerX(0)) / 2) return i;
        }
        return -1;
    }

    // ---- Folder -------------------------------------------------------------------------

    /** The apps of a folder fly out of their tile and stand in front of the ring. */
    private void drawFolder(Canvas c) {
        float f = folderOpen, soft = f * f * (3 - 2 * f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(0x020B10, f * .90f));
        c.drawRect(0, 0, w, h, paint);
        hits = 0;
        int i = Math.max(0, ring.indexOf(folder));
        float a = i * step() + yaw;
        space.project(ringR * (float) Math.sin(a), unit * .075f, ringR * (float) Math.cos(a));
        float fromX = space.sx, fromY = space.sy;
        int n = folder.apps.size(), rows = (n + 2) / 3;
        float cell = Math.min(unit * .28f, 130 * dp), rowH = cell * 1.12f, half = cell * .33f;
        float top = homeY - unit * .12f - rowH * (rows - 1) / 2;
        for (int k = 0; k < n; k++) {
            AppItem app = folder.apps.get(k);
            int row = k / 3, inRow = Math.min(3, n - row * 3);
            float x = homeX + (k % 3 - (inRow - 1) / 2f) * cell, y = top + row * rowH;
            x = fromX + (x - fromX) * soft;
            y = fromY + (y - fromY) * soft;
            float s = half * (.35f + .65f * soft);
            flat.look(x, y, unit * 1.6f, tiltY * .12f, tiltX * .2f);
            float lx = 0, ly = -.08f - (1 - soft) * 1.1f;
            if (app.press > 0) {
                lx = clamp1((touchX - x) / s) * .35f * app.press;
                ly += clamp1((touchY - y) / s) * .3f * app.press;
            }
            plateAt(c, flat, 0, 0, app.press * unit * .08f, 0, 1, lx, ly, s, s, s * .28f, app.icon, Math.min(1, f * 1.4f), app.press, true);
            rect.inset(-(cell - rect.width()) / 2, -6 * dp);
            rect.bottom += 16 * dp;
            if (folderTarget == 1) remember(app);
            if (ink != null || flag != null) {
                text.setTypeface(strong);
                text.setTextSize(12 * dp * big);
                label(c, TextUtils.ellipsize(app.label, text, cell - 8 * dp, TextUtils.TruncateAt.END).toString(), x, y + s + 20 * dp, 12 * dp, alpha(ICE, soft));
            } else if (app.shortLabel != null) label(c, app.shortLabel, x, y + s + 20 * dp, 12 * dp, alpha(ICE, soft));
        }
        float ty = top - half - 64 * dp;
        text.setTypeface(strong);
        text.setTextSize(22 * dp * big);
        String name = folder.isFolder() ? TextUtils.ellipsize(folder.label(), text, w * .8f, TextUtils.TruncateAt.END).toString() : "";
        titleRect.set(homeX - w * .4f, ty - 28 * dp, homeX + w * .4f, ty + 40 * dp);
        label(c, name, homeX, ty, 22 * dp, alpha(ICE, soft));
        label(c, Say.of("Umbenennen"), homeX - 64 * dp, ty + 26 * dp, 13 * dp, alpha(AMBER, soft * .9f));
        label(c, Say.of("Apps auswählen"), homeX + 64 * dp, ty + 26 * dp, 13 * dp, alpha(AMBER, soft * .9f));
    }

    private void drawFrontLabel(Canvas c, float fade, float y) {
        float at = y + ringR * 1.11f * (float) Math.sin(PITCH) * 1.5f + 34 * dp;
        if (ring.isEmpty()) {
            label(c, Say.of("Halte eine App gedrückt, um sie auf den Ring zu setzen"), homeX, at, 13 * dp, alpha(ICE, fade * .8f));
            return;
        }
        int n = ring.size();
        int i = Math.floorMod(-Math.round(yaw / step()), n);
        float off = Math.abs(yaw / step() - Math.round(yaw / step()));
        String s = ring.get(i).label();
        text.setTypeface(strong);
        text.setTextSize(19 * dp * big);
        s = TextUtils.ellipsize(s, text, w * .8f, TextUtils.TruncateAt.END).toString();
        label(c, s, homeX, at, 19 * dp, alpha(ICE, fade * (1 - 1.9f * off)));
    }

    private static final String[] TOOLS = {Keys.WIFI, Keys.TORCH, Keys.BLUETOOTH};

    private int keyCount() {
        return deck > .5f ? TOOLS.length : Keys.COUNT;
    }

    private void drawKeys(Canvas c, float all) {
        float y = keyY(), fade = all * Math.abs(deck * 2 - 1);
        boolean tools = deck > .5f;
        int n = keyCount();
        text.setTypeface(strong);
        if (ink != null) ink.feathers(c, paint, !prefs.weather || weather.report == null, w, homeY, ringR, tiltX, all * (1 - deck));
        for (int i = 0; i < n; i++) {
            boolean middle = i == n / 2;
            float hw = (middle ? 34 : tools ? 28 : 25) * dp, hh = (middle ? 25 : 21) * dp, x = keyX(i);
            flat.look(x, y, 420 * dp, 0, 0);
            if (flag != null) hw = hh = (middle ? 29 : 24) * dp;
            plateAt(c, flat, tiltX * dp, -keyPress[i] * 2 * dp, -keyPress[i] * 10 * dp, 0, 1, tiltX * .1f, flag != null ? -.12f : -.42f, hw, hh, (flag != null ? 5 : 9) * dp, null, fade, ink != null && middle && !tools ? Math.max(.8f, keyPress[i]) : keyPress[i], true);
            float cx = rect.centerX(), cy = rect.centerY() + (ink != null ? 2 * dp : 0);
            AppItem app = tools ? null : keys.app(i);
            String function = tools ? TOOLS[i] : keys.function(i);
            if (app == null) {
                drawGlyph(c, function, cx, cy, fade, flag != null ? keyPress[i] > .5f : ink != null && middle && !tools);
            } else if (app.icon != null) {
                float half = (middle ? 19 : 16) * dp;
                mini.set(cx - half, cy - half, cx + half, cy + half);
                bitmapPaint.setAlpha(Math.round(255 * fade));
                if (flag != null && prefs.holoIcons) bitmapPaint.setColorFilter(keyPress[i] > .5f ? flag.white : flag.dark);
                c.drawBitmap(app.icon, null, mini, bitmapPaint);
                bitmapPaint.setColorFilter(null);
            }
            text.setTypeface(strong);
            text.setTextSize(11 * dp * big);
            String s = Say.of(tools ? Keys.name(function) : keys.label(i));
            // The whole name does not fit below the key.
            if (flag != null && function != null && function.equals(Keys.APPS)) s = "Ĉiuj";
            label(c, TextUtils.ellipsize(s, text, keyStep() - 4 * dp, TextUtils.TruncateAt.END).toString(), x, y + (flag != null ? 45 : 42) * dp, 11 * dp, alpha(0xA6DEDA, fade));
        }
    }

    private void drawGlyph(Canvas c, String function, float cx, float cy, float fade, boolean hot) {
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(alpha(function.equals(Keys.TORCH) && controls.torch || hot ? AMBER : ICE, fade));
        if (flag != null) {
            int color = raw(hot ? 0xFFFFFF : function.equals(Keys.TORCH) && controls.torch ? Flag.GREEN : Flag.DARK, fade);
            if (function.equals(Keys.APPS)) {
                flag.mark(c, paint, cx, cy + 1.5f * dp, 20 * dp, hot ? color : raw(Flag.GREEN, fade));
                return;
            }
            paint.setColor(color);
        }
        paint.setStrokeWidth(1.8f * dp);
        paint.setStyle(Paint.Style.STROKE);
        work.rewind();
        switch (function) {
            case Keys.SEARCH:
                c.drawCircle(cx - 1.5f * dp, cy - 1.5f * dp, 6 * dp, paint);
                c.drawLine(cx + 3 * dp, cy + 3 * dp, cx + 8 * dp, cy + 8 * dp, paint);
                break;
            case Keys.APPS:
                paint.setStyle(Paint.Style.FILL);
                for (int k = 0; k < 9; k++) c.drawCircle(cx + (k % 3 - 1) * 8 * dp, cy + (k / 3 - 1) * 8 * dp, 2.1f * dp, paint);
                break;
            case Keys.SETTINGS:
                for (int k = 0; k < 3; k++) {
                    float ly = cy + (k - 1) * 6.5f * dp, kx = cx + (k == 1 ? 3.5f : -3.5f) * dp;
                    c.drawLine(cx - 9 * dp, ly, cx + 9 * dp, ly, paint);
                    c.drawLine(kx, ly - 2.4f * dp, kx, ly + 2.4f * dp, paint);
                }
                break;
            case Keys.DECK:
                for (int k = 0; k < 3; k++) {
                    float lx = cx + (k - 1) * 7 * dp, up = (k == 1 ? 10 : k == 0 ? 2 : 5) * dp;
                    c.drawLine(lx, cy + 9 * dp, lx, cy - up, paint);
                }
                break;
            case Keys.WIFI:
                for (int k = 2; k <= 3; k++) {
                    float r = k * 5.5f * dp;
                    mini.set(cx - r, cy + 7 * dp - r, cx + r, cy + 7 * dp + r);
                    c.drawArc(mini, 225, 90, false, paint);
                }
                c.drawCircle(cx, cy + 6 * dp, 1.2f * dp, paint);
                break;
            case Keys.TORCH:
                work.moveTo(cx - 7 * dp, cy - 10 * dp);
                work.lineTo(cx + 7 * dp, cy - 10 * dp);
                work.lineTo(cx + 7 * dp, cy - 6 * dp);
                work.lineTo(cx + 3.5f * dp, cy - 1 * dp);
                work.lineTo(cx + 3.5f * dp, cy + 11 * dp);
                work.lineTo(cx - 3.5f * dp, cy + 11 * dp);
                work.lineTo(cx - 3.5f * dp, cy - 1 * dp);
                work.lineTo(cx - 7 * dp, cy - 6 * dp);
                work.close();
                c.drawPath(work, paint);
                c.drawLine(cx, cy + 2 * dp, cx, cy + 5 * dp, paint);
                break;
            case Keys.BLUETOOTH:
                work.moveTo(cx - 5 * dp, cy - 5 * dp);
                work.lineTo(cx + 5 * dp, cy + 5 * dp);
                work.lineTo(cx, cy + 10 * dp);
                work.lineTo(cx, cy - 10 * dp);
                work.lineTo(cx + 5 * dp, cy - 5 * dp);
                work.lineTo(cx - 5 * dp, cy + 5 * dp);
                c.drawPath(work, paint);
                break;
            case Keys.SHADE:
                c.drawLine(cx - 9 * dp, cy - 8 * dp, cx + 9 * dp, cy - 8 * dp, paint);
                work.moveTo(cx - 6 * dp, cy);
                work.lineTo(cx, cy + 6 * dp);
                work.lineTo(cx + 6 * dp, cy);
                c.drawPath(work, paint);
                break;
            default:
                c.drawLine(cx - 6 * dp, cy, cx + 6 * dp, cy, paint);
                c.drawLine(cx, cy - 6 * dp, cx, cy + 6 * dp, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private float keyStep() {
        return deck > .5f ? Math.min(w * .31f, 130 * dp) : Math.min((w - 16 * dp) / Keys.COUNT, 96 * dp);
    }

    private float keyX(int i) {
        return homeX + (i - keyCount() / 2) * keyStep();
    }

    private int keyAt(float x, float y) {
        if (Math.abs(y - keyY() - 6 * dp) > 42 * dp) return -1;
        for (int i = 0; i < keyCount(); i++) if (Math.abs(x - keyX(i)) < Math.min(keyStep() / 2, 50 * dp)) return i;
        return -1;
    }

    private Rect keyBounds(int i) {
        int x = Math.round(keyX(i)), y = Math.round(keyY()), r = Math.round(25 * dp);
        return new Rect(x - r, y - r, x + r, y + r);
    }

    private void drawArchive(Canvas c) {
        if (ink != null || flag != null) {
            drawPage(c);
            return;
        }
        float a = Math.max(0, Math.min(1, open * 1.6f - .6f));
        float mid = (viewTop + viewBottom) / 2, shift = (1 - open) * h * .42f;
        float dist = drumR * 2.3f;
        drum.look(w / 2, mid + shift, dist, tiltY * .05f, tiltX * .06f);

        if (mode != RAIL) label(c, filtered ? archive.size() + " gefunden" : "Alle Apps", w / 2, insetTop + 36 * dp, 17 * dp, alpha(ICE, a));
        if (archive.isEmpty()) {
            label(c, emptyText, w / 2, mid, 15 * dp, alpha(0xA6DEDA, a));
            return;
        }
        float reach = (viewBottom - viewTop) / 2 + rowH * .85f;
        // Drum struts between the rows
        paint.setStyle(Paint.Style.STROKE);
        for (int row = Math.max(0, (int) ((scroll - reach) / rowH)); row <= rows() && row * rowH < scroll + reach; row++) {
            float th = (row * rowH - rowH * .5f - scroll) / drumR;
            float e = edgeFade((row - .5f) * rowH - scroll, reach);
            if (e <= 0) continue;
            float yy = -drumR * (float) Math.sin(th), zz = drumR * ((float) Math.cos(th) - 1);
            drum.project(-w / 2 + 14 * dp, yy, zz);
            float x0 = drum.sx, y0 = drum.sy;
            drum.project(w / 2 - 34 * dp, yy, zz);
            paint.setStrokeWidth(dp);
            paint.setColor(alpha(DEEP, a * e * .55f));
            c.drawLine(x0, y0, drum.sx, drum.sy, paint);
        }
        // The letters follow the row in the middle.
        int current = Math.max(0, Math.min(rows() - 1, Math.round(scroll / rowH))) * cols;
        for (int i = 0; i < archive.size(); i++) {
            float d = i / cols * rowH - scroll;
            if (d < -reach || d > reach) continue;
            AppItem app = archive.get(i);
            float e = edgeFade(d, reach) * a;
            if (e <= 0) continue;
            // While choosing, only the apps with this letter stay bright.
            if (mode == RAIL && picked != null && !picked.equals(String.valueOf(app.section()))) e *= .35f;
            float th = d / drumR, sin = (float) Math.sin(th), cos = (float) Math.cos(th);
            float half = Math.min(cellW * .33f, 34 * dp);
            float lift = app.press * 22 * dp;
            float x = -w / 2 + 14 * dp + cellW * (i % cols + .5f);
            float y = -(drumR + lift) * sin + 9 * dp, z = (drumR + lift) * cos - drumR;
            float lx = 0, ly = th;
            if (app.press > 0) {
                drum.project(x, y, z);
                lx = clamp1((touchX - drum.sx) / half) * .3f * app.press;
                ly += clamp1((touchY - drum.sy) / half) * .3f * app.press;
            }
            plateAt(c, drum, x, y, z, 0, 1, lx, ly, half, half, half * .24f, app.icon, e, app.press, true);
            rect.inset(-(cellW - rect.width()) / 2, -8 * dp);
            rect.bottom += 14 * dp;
            remember(app);
            drum.project(x, y - half * cos, z + half * sin * -1);
            if (app.shortLabel != null) label(c, app.shortLabel, drum.sx, drum.sy + 17 * dp, 11.5f * dp, alpha(ICE, e * .95f));
        }
        if (letters.size() > 1) drawRail(c, a, current);
    }

    /** The notebook page with all apps, one on each line. It swings up like a sheet that is being lifted. */
    private void drawPage(Canvas c) {
        float a = Math.max(0, Math.min(1, open * 1.6f - .6f)), mid = (viewTop + viewBottom) / 2;
        float left = 8 * dp, right = w - 5 * dp, top = insetTop + 6 * dp, bottom = viewBottom + 5 * dp;
        drum.look(w / 2, mid + (1 - open) * h * .42f, h * 1.8f, (1 - open) * -.9f + tiltY * .04f, tiltX * .05f);
        quad[0] = left;
        quad[1] = top;
        quad[2] = right;
        quad[3] = top;
        quad[4] = right;
        quad[5] = bottom;
        quad[6] = left;
        quad[7] = bottom;
        for (int i = 0; i < 8; i += 2) {
            drum.project(quad[i] - w / 2, mid - quad[i + 1], 0);
            bend[i] = drum.sx;
            bend[i + 1] = drum.sy;
        }
        if (!page.setPolyToPoly(quad, 0, bend, 0, 4)) return;
        c.save();
        c.concat(page);
        c.clipRect(left, top, right, bottom);
        if (flag != null) {
            drawFlagPage(c, a, mid, left, top, right, bottom);
            c.restore();
            return;
        }
        ink.sheet(c, paint, left, top, right, bottom, a);
        float margin = left + 46 * dp;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f * dp);
        paint.setColor(raw(Ink.BLOOD, a * .45f));
        c.drawLine(margin, top, margin, bottom, paint);
        paint.setColor(raw(Ink.BLOOD, a));
        c.drawLine(left + 24 * dp, viewTop - 14 * dp, right - 34 * dp, viewTop - 15 * dp, paint);
        if (mode != RAIL) label(c, filtered ? Ink.digits(archive.size() + " gefunden") : "Alle Apps", w / 2, viewTop - 28 * dp, 27 * dp, raw(Ink.INK, a));
        if (archive.isEmpty()) label(c, emptyText, (margin + right) / 2, mid, 17 * dp, raw(Ink.INK, a));
        else drawLines(c, a, margin, mid, left, right);
        c.restore();
    }

    private void drawFlagPage(Canvas c, float a, float mid, float left, float top, float right, float bottom) {
        bottom -= 4 * dp; // Room for the shadow
        float head = viewTop - 12 * dp, margin = left + 46 * dp;
        flag.sheet(c, paint, left, top, right, bottom, head, a);
        String s = mode == RAIL && railLetter >= 0 ? letters.get(railLetter) : filtered ? Say.of("%s gefunden", archive.size()) : Say.of("Alle Apps");
        text.setTypeface(strong);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize((mode == RAIL ? 38 : 25) * dp);
        text.setColor(raw(0xFFFFFF, a));
        c.drawText(s, left + head - top + 16 * dp, (top + head) / 2 + (mode == RAIL ? 13 : 8) * dp, text);
        if (archive.isEmpty()) label(c, emptyText, (left + right) / 2, mid, 15 * dp, raw(Flag.WRITING, a));
        else {
            c.clipRect(left, head, right, bottom);
            drawLines(c, a, margin, mid, left, right);
        }
    }

    private void drawLines(Canvas c, float a, float margin, float mid, float left, float right) {
        float reach = (viewBottom - viewTop) / 2 + rowH * .4f, half = 14 * dp;
        Typeface hand = ink != null ? Ink.hand(getContext()) : strong;
        int first = Math.max(0, (int) ((scroll - reach) / rowH)), last = Math.min(archive.size() - 1, (int) ((scroll + reach) / rowH));
        for (int i = first; i <= last; i++) {
            float d = i * rowH - scroll, e = edgeFade(d, reach) * a, y = mid + d;
            if (e <= 0) continue;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(.8f * dp);
            paint.setColor(ink != null ? raw(0x3C4668, e * .40f) : raw(Flag.DARK, e * .16f));
            if (ink != null) c.drawLine(left, y + 17 * dp, right, y + 16 * dp, paint);
            else c.drawLine(margin + 6 * dp, y + rowH / 2, right - 40 * dp, y + rowH / 2, paint);
            AppItem app = archive.get(i);
            String letter = String.valueOf(app.section());
            // While choosing, only the apps with this letter stay dark.
            if (mode == RAIL && picked != null && !picked.equals(letter)) e *= .35f;
            text.setTextAlign(Paint.Align.CENTER);
            if (!filtered && (i == 0 || archive.get(i - 1).section() != app.section())) {
                text.setTypeface(strong);
                text.setTextSize((ink != null ? 28 : 23) * dp);
                text.setColor(raw(ink != null ? Ink.BLOOD : Flag.GREEN, e));
                c.drawText(letter, (left + margin) / 2, y + (ink != null ? 10 : 7) * dp, text);
            }
            float x = margin + 27 * dp + app.press * 6 * dp;
            boolean on = app.press > .5f || picked != null && picked.equals(letter);
            if (flag != null) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(raw(on ? Flag.GREEN : 0xDBE9DA, e));
                c.drawCircle(x, y, 18 * dp, paint);
                half = (prefs.holoIcons ? 12.5f : 13.5f) * dp;
            }
            mini.set(x - half, y - half, x + half, y + half);
            bitmapPaint.setAlpha(Math.round(255 * e));
            if (prefs.holoIcons) bitmapPaint.setColorFilter(flag != null ? on ? flag.white : flag.dark : app.press > .5f ? ink.red : ink.black);
            if (app.icon != null) c.drawBitmap(app.icon, null, mini, bitmapPaint);
            bitmapPaint.setColorFilter(null);
            if (app.shortLabel != null) {
                text.setTypeface(hand);
                text.setTextAlign(Paint.Align.LEFT);
                text.setTextSize((ink != null ? 29 : 19.5f) * dp);
                text.setColor(raw(ink != null ? app.press > .5f ? Ink.BLOOD : Ink.INK : app.press > .5f ? 0x0A7D3E : Flag.WRITING, e));
                c.drawText(app.shortLabel, x + (ink != null ? 26 : 31) * dp, y + (ink != null ? 9 : 6) * dp, text);
            }
            rect.set(left, y - rowH / 2, right - 34 * dp, y + rowH / 2);
            page.mapRect(rect);
            remember(app);
        }
        if (letters.size() > 1) drawRail(c, a, Math.max(0, Math.min(archive.size() - 1, Math.round(scroll / rowH))));
    }

    private float edgeFade(float d, float reach) {
        return Math.max(0, Math.min(1, (reach - Math.abs(d)) / (rowH * .75f)));
    }

    private float railTop() {
        return viewTop + 6 * dp;
    }

    private float railStep() {
        return Math.min(22 * dp, (viewBottom - viewTop - 12 * dp) / Math.max(1, letters.size()));
    }

    private void drawRail(Canvas c, float a, int current) {
        String now = railLetter >= 0 ? letters.get(railLetter) : picked != null ? picked : String.valueOf(archive.get(current).section());
        float st = railStep(), size = Math.min(12 * dp, st * .8f);
        float top = (viewTop + viewBottom) / 2 - st * letters.size() / 2;
        for (int i = 0; i < letters.size(); i++) {
            boolean on = letters.get(i).equals(now);
            // The letters bulge towards the finger.
            float near = mode == RAIL ? Math.max(0, 1 - Math.abs(i - railLetter) / 3f) : 0;
            if (flag != null) {
                float x = w - 21 * dp - near * 18 * dp, y = top + st * (i + .5f);
                if (on) flag.mark(c, paint, x, y + dp, Math.max(st * .95f, 15 * dp) * (1 + near * .5f), raw(Flag.GREEN, a));
                text.setTypeface(strong);
                text.setTextAlign(Paint.Align.CENTER);
                text.setTextSize(Math.min(14 * dp, st * .85f) * (1 + near * .4f));
                text.setColor(raw(on ? 0xFFFFFF : 0x2A6B45, a));
                c.drawText(letters.get(i), x, y + text.getTextSize() * .33f, text);
                continue;
            }
            if (ink != null) {
                float x = w - 20 * dp - near * 16 * dp, y = top + st * (i + .5f);
                if (on) ink.marker(c, paint, w - 5 * dp, y, 25 * dp + near * 16 * dp, Math.max(st * .58f, 7 * dp) * (1 + near * .3f), a);
                // Handwriting, because the gothic U and V look the same.
                text.setTypeface(Ink.hand(getContext()));
                text.setTextAlign(Paint.Align.CENTER);
                text.setTextSize(Math.min(22 * dp, st * 1.15f) * (1 + near * .5f));
                text.setFakeBoldText(true);
                text.setColor(raw(on ? 0xFFF4E6 : 0x3A342C, a));
                c.drawText(letters.get(i), x, y - (text.ascent() + text.descent()) * .42f, text);
                text.setFakeBoldText(false);
                continue;
            }
            label(c, letters.get(i), w - 15 * dp - near * 14 * dp, top + st * (i + .75f), size * (1 + near * .5f), alpha(on ? AMBER : 0x7CC7C5, a));
        }
        if (flag != null) return; // The letter stands in the green part of the flag.
        if (mode == RAIL && railLetter >= 0 && ink != null) {
            text.setTypeface(Ink.hand(getContext()));
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(58 * dp);
            text.setFakeBoldText(true);
            text.setColor(raw(Ink.BLOOD, a));
            c.drawText(now, w / 2, viewTop - 22 * dp, text);
            text.setFakeBoldText(false);
        } else if (mode == RAIL && railLetter >= 0) {
            // In place of the title, where it covers no app.
            flat.look(w / 2, insetTop + 28 * dp, 420 * dp, 0, 0);
            plateAt(c, flat, 0, 0, 0, 0, 1, 0, -.1f, 25 * dp, 25 * dp, 8 * dp, null, a, 0, true);
            label(c, now, flat.cx, flat.cy + 10 * dp, 28 * dp, alpha(ICE, a));
        }
    }

    // ---- Touch --------------------------------------------------------------------------

    /** The free parts of the city between and above the tiles. */
    private boolean inCity(float x, float y) {
        float dx = Math.abs(x - homeX), up = homeY - y;
        if (up > 0) return dx < Math.max(ringR * .22f, ringR * .62f - up * .6f) && up < ringR * 1.25f;
        return dx < ringR * .7f && -up < ringR * .4f;
    }

    private Touchable appAt(float x, float y) {
        for (int i = hits - 1; i >= 0; i--) {
            rect.set(hitRect[i]);
            if (open < .5f) rect.inset(-4 * dp, -4 * dp);
            if (rect.contains(x, y)) return hitItem[i];
        }
        return null;
    }

    private Rect boundsOf(Touchable a) {
        Rect r = new Rect((int) w / 2 - 1, (int) h / 2 - 1, (int) w / 2 + 1, (int) h / 2 + 1);
        for (int i = 0; i < hits; i++) if (hitItem[i] == a) hitRect[i].round(r);
        return r;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down(x, y);
                break;
            case MotionEvent.ACTION_MOVE:
                move(x, y);
                break;
            case MotionEvent.ACTION_UP:
                up(x, y);
                end();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mode == SPIN) settle(nearestSlot());
                if (mode == PULL) openTarget = openAtDown;
                end();
                break;
        }
        prevX = x;
        prevY = y;
        poke();
        return true;
    }

    private void end() {
        removeCallbacks(longPress);
        mode = NONE;
        pressed = null;
        pressedKey = -1;
        railLetter = -1;
        sliding = -1;
        dropOn = null;
        dropGap = -1;
        if (velocity != null) velocity.recycle();
        velocity = null;
    }

    private void down(float x, float y) {
        downX = touchX = prevX = x;
        downY = touchY = prevY = y;
        openAtDown = openTarget;
        mode = NONE;
        if (folderTarget == 1) {
            pressed = appAt(x, y);
        } else if (deckTarget == 1) {
            pressedKey = keyAt(x, y);
            sliding = pressedKey < 0 ? towerAt(x, y) : -1;
            if (sliding >= 0) slideFrom = controls.level[sliding];
            if (pressedKey >= 0 || sliding >= 0) haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            return;
        } else if (openTarget == 1) {
            boolean flying = !scroller.isFinished();
            scroller.forceFinished(true);
            if (letters.size() > 1 && x > w - 34 * dp && y > viewTop && y < viewBottom) {
                mode = RAIL;
                scrub(y);
                return;
            }
            pressed = flying ? null : appAt(x, y);
        } else {
            pressedKey = keyAt(x, y);
            if (pressedKey < 0) pressed = appAt(x, y);
            // The spire stands in front of the tile at the back.
            if (pressed != null && Math.abs(x - homeX) < ringR * .3f && slotDepth(ring.indexOf(pressed)) < -.5f && inCity(x, y)) pressed = null;
            if (pressed != null) {
                ripple = 0;
                rippleAngle = Math.max(0, ring.indexOf(pressed)) * step() + yaw;
            } else if (Math.abs(yawVel) > 1) {
                // A finger on the turning ring stops it.
                settle(nearestSlot());
                yawVel = 0;
            }
        }
        if (pressed != null || pressedKey >= 0) haptic(HapticFeedbackConstants.KEYBOARD_TAP);
        postDelayed(longPress, LONG_PRESS_MS);
    }

    private void onLongPress() {
        if (mode != NONE) return;
        mode = HELD;
        haptic(HapticFeedbackConstants.LONG_PRESS);
        if (folderTarget == 1) {
            if (pressed != null) host.menu(pressed, folder);
        } else if (pressedKey >= 0) {
            host.keyMenu(pressedKey);
        } else if (pressed != null) {
            host.menu(pressed, pressed instanceof Slot ? (Slot) pressed : null);
        } else if (openTarget == 0) {
            host.settings();
        }
    }

    private void move(float x, float y) {
        touchX = x;
        touchY = y;
        float dx = x - downX, dy = y - downY;
        if (mode == NONE && Math.hypot(dx, dy) > slop) {
            removeCallbacks(longPress);
            pressed = null;
            pressedKey = -1;
            if (folderTarget == 1) {
                mode = DONE;
            } else if (deckTarget == 1) {
                mode = sliding >= 0 && controls.allowed(sliding) ? SLIDE : DONE;
                if (mode == DONE) sliding = -1;
            } else if (openTarget == 1) {
                mode = dy > 0 && dy > Math.abs(dx) && scroll <= scrollMin() + 1 ? PULL : SCROLL;
            } else if (Math.abs(dx) > Math.abs(dy)) {
                mode = ring.size() > 1 ? SPIN : DONE;
            } else if (dy < 0) {
                mode = PULL;
            } else {
                // Only a clear pull that starts at the clock is meant for the notifications.
                mode = downY < homeY - ringR * 1.3f ? SHADE : DONE;
            }
            prevX = x;
            prevY = y;
        }
        switch (mode) {
            case SHADE:
                if (dy > 72 * dp) {
                    mode = DONE;
                    host.notifications();
                }
                break;
            case SLIDE:
                if (controls.set(sliding, slideFrom - dy / towerHeight())) haptic(HapticFeedbackConstants.CLOCK_TICK);
                break;
            case SPIN:
                settling = false;
                yaw += (x - prevX) / (ringR * 1.35f);
                break;
            case PULL:
                open = Math.max(0, Math.min(1, openAtDown - dy / (h * .45f)));
                break;
            case SCROLL: {
                float d = prevY - y;
                // Past the ends the drum gets heavy.
                if (d < 0 && scroll + d < scrollMin() || d > 0 && scroll + d > scrollMax()) d *= .35f;
                scroll += d;
                picked = null;
                break;
            }
            case RAIL:
                scrub(y);
                break;
            case HELD:
                if (pressed != null && openTarget == 0 && folderTarget == 0 && ring.contains(pressed) && Math.hypot(dx, dy) > slop * 1.5f) {
                    mode = DRAG;
                    host.closeMenu();
                }
                break;
            case DRAG:
                dragOver(x, y);
                break;
        }
    }

    private void scrub(float y) {
        if (letters.isEmpty()) return; // The list may have changed under the finger.
        float st = railStep(), top = (viewTop + viewBottom) / 2 - st * letters.size() / 2;
        int i = Math.max(0, Math.min(letters.size() - 1, (int) ((y - top) / st)));
        if (i == railLetter) return;
        railLetter = i;
        haptic(HapticFeedbackConstants.CLOCK_TICK);
        for (int k = 0; k < archive.size(); k++) {
            if (!letters.get(i).equals(String.valueOf(archive.get(k).section()))) continue;
            // Always in the middle of the screen, even if the drum ends there. It swings back with the next turn.
            scroll = k / cols * rowH;
            picked = letters.get(i);
            return;
        }
    }

    /** Over another tile the held one joins it, between two tiles it moves there. */
    private void dragOver(float x, float y) {
        Slot held = (Slot) pressed, before = dropOn;
        int gapBefore = dropGap, n = ring.size(), from = ring.indexOf(held);
        dropOn = null;
        dropGap = -1;
        Touchable over = appAt(x, y);
        // The middle of a tile takes the app in, its rim still counts as the gap.
        RectF tile = rect;
        if (over != null) tile.inset(tile.width() * .2f, tile.height() * .2f);
        if (over instanceof Slot && over != held && tile.contains(x, y) && held.fits((Slot) over)) {
            dropOn = (Slot) over;
        } else if (from >= 0) {
            // Read the angle off the ring as if the finger were on the ring plane.
            float px = (x - homeX) / ringR, pz = (y + unit * .06f - homeY) / (ringR * (float) Math.sin(PITCH));
            if (Math.hypot(px, pz) > .35f && Math.hypot(px, pz) < 2.2f) {
                int gap = Math.floorMod((int) Math.floor((Math.atan2(px, pz) - yaw) / step()) + 1, n);
                if (gap != from && gap != (from + 1) % n) dropGap = gap;
            }
        }
        if (dropOn != before || dropGap != gapBefore) haptic(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void dropDragged() {
        Slot held = (Slot) pressed;
        int from = ring.indexOf(held);
        if (from < 0) return; // The app list was reloaded meanwhile.
        if (dropOn != null && ring.contains(dropOn)) {
            ring.remove(from);
            dropOn.apps.addAll(held.apps);
            if (!dropOn.isFolder()) dropOn.name = held.isFolder() ? held.name : host.folderName(dropOn.apps);
            settle(nearestSlot());
        } else if (dropGap >= 0) {
            ring.remove(from);
            ring.add(dropGap > from ? dropGap - 1 : dropGap, held);
        } else {
            return;
        }
        host.ringChanged();
    }

    private void up(float x, float y) {
        velocity.computeCurrentVelocity(1000);
        float vx = velocity.getXVelocity(), vy = velocity.getYVelocity();
        switch (mode) {
            case NONE:
                tap(x, y);
                break;
            case SPIN:
                yawVel = vx / (ringR * 1.35f);
                yawVel = Math.max(-14, Math.min(14, yawVel));
                settle(Math.round((yaw + yawVel * .22f) / step()) * step());
                break;
            case PULL:
                openTarget = Math.abs(vy) > 500 * dp ? (vy < 0 ? 1 : 0) : open > .4f ? 1 : 0;
                if (openTarget != openAtDown) haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                if (prefs.motion == Prefs.MOTION_OFF) open = openTarget;
                break;
            case SCROLL:
                if (scroll < scrollMin() || scroll > scrollMax()) {
                    scroller.springBack(0, Math.round(scroll), 0, 0, Math.round(scrollMin()), Math.round(scrollMax()));
                } else {
                    scroller.fling(0, Math.round(scroll), 0, Math.round(-vy), 0, 0,
                            Math.round(scrollMin()), Math.round(scrollMax()), 0, Math.round(rowH * .4f));
                }
                break;
            case DRAG:
                dropDragged();
                break;
        }
    }

    private void run(String function) {
        switch (function) {
            case Keys.SEARCH:
                openArchive(true);
                host.focusSearch();
                break;
            case Keys.APPS: openArchive(true); break;
            case Keys.SETTINGS: host.settings(); break;
            case Keys.DECK: openDeck(true); break;
            case Keys.TORCH: controls.toggleTorch(); break;
            case Keys.WIFI: host.wifi(); break;
            case Keys.BLUETOOTH: host.bluetooth(); break;
            case Keys.SHADE: host.notifications(); break;
        }
    }

    private void tap(float x, float y) {
        if (folderTarget == 1) {
            if (pressed != null) host.launch((AppItem) pressed, boundsOf(pressed));
            else if (titleRect.contains(x, y) && x > homeX) host.pickApps(folder);
            else if (titleRect.contains(x, y)) host.rename(folder);
            else openFolder(null);
        } else if (deckTarget == 1) {
            if (pressedKey >= 0) run(TOOLS[pressedKey]);
            else if (sliding < 0) openDeck(false);
            else if (!controls.allowed(sliding)) host.allowBrightness();
        } else if (pressedKey >= 0) {
            AppItem app = keys.app(pressedKey);
            if (app != null) host.launch(app, keyBounds(pressedKey));
            else if (keys.function(pressedKey).equals(Keys.NOTHING)) host.keyMenu(pressedKey);
            else run(keys.function(pressedKey));
        } else if (pressed != null) {
            int i = open < .5f ? ring.indexOf(pressed) : -1;
            if (i >= 0) settle(yaw - wrap(i * step() + yaw)); // Bring it to the front for next time.
            Slot s = pressed instanceof Slot ? (Slot) pressed : null;
            if (s != null && s.isFolder()) openFolder(s);
            else host.launch(s != null ? s.apps.get(0) : (AppItem) pressed, boundsOf(pressed));
        } else if (openTarget == 0) {
            for (int i = 0; i < chips.length; i++) {
                if (!chips[i].contains(x, y)) continue;
                if (i == Strip.CHARGE) openDeck(true);
                else host.chip(i);
                return;
            }
            if (clockRect.contains(x, y)) host.clock();
            else if (weatherRect.contains(x, y)) host.weather();
            else if (inCity(x, y)) openDeck(true);
        }
    }
}
