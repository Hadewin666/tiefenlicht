package io.github.hadewin666.tiefenlicht;

import static org.junit.Assert.*;

import android.content.ComponentName;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowLooper;

/** Drives the real activity with real touch events and saves what it draws. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {35, 37}, qualifiers = "de-rDE-w384dp-h832dp-port-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class LauncherTest {
    static final String[] NAMES = {"Telefon", "Nachrichten", "Kamera", "Browser", "Galerie", "Kalender", "Musik", "Karten",
        "Uhr", "Rechner", "Dateien", "E-Mail", "Einstellungen", "Notizen", "Wetter", "Verda Stelo", "Podcasts", "Kontakte",
        "Radio", "Fahrplan", "Banking", "Übersetzer", "Aufgaben", "Bücher", "Fitness", "Lampe", "Passwörter", "Rekorder",
        "Scanner", "Shop", "Spiele", "Tickets", "Videos", "Zeichnen", "Archiv", "Chat", "Feuerwehr", "Garten", "Haushalt",
        "Internetradio", "Jobs", "Lernen", "Obtainium", "Quiz", "Yoga"};
    static AppItem launched;

    public static class TestActivity extends HomeActivity {
        @Override Apps createApps(Prefs p) {
            return new Apps(this, p, this) {
                @Override List<AppItem> query() {
                    List<AppItem> l = new ArrayList<>();
                    for (int i = 0; i < NAMES.length; i++) l.add(new AppItem(new ComponentName("demo.app" + i, "Main"), Process.myUserHandle(), 0, NAMES[i]));
                    if (prefs.ring() == null) {
                        List<String> k = new ArrayList<>();
                        for (int i = 0; i < 8; i++) k.add(l.get(i).key);
                        prefs.saveRing(k);
                    }
                    return l;
                }
                @Override Drawable loadIcon(AppItem a) { return DemoIcons.icon(Arrays.asList(NAMES).indexOf(a.label)); }
                @Override boolean launch(AppItem a, View v, Rect r) { launched = a; return true; }
            };
        }
    }

    ActivityController<TestActivity> ctl;
    TestActivity act;
    View root;

    @Rule public final org.junit.rules.TestName name = new org.junit.rules.TestName();

    @Before public void start() throws Exception {
        // Subclasses switch these tests off, so skip the costly setup for them, too.
        String method = name.getMethodName().replaceAll("\\[.*", "");
        Assume.assumeTrue(getClass().getMethod(method).getDeclaringClass() == getClass());
        // Otherwise the simulator runs a whole animation in one go and skips past the touches.
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        launched = null;
        System.setProperty("user.timezone", "Europe/Berlin");
        ctl = Robolectric.buildActivity(TestActivity.class).setup();
        act = ctl.get();
        root = act.getWindow().getDecorView();
        act.holo.setInsets(63, 63);
        act.holo.setBattery(82);
        settleIcons();
        frame(1500);
        assertEquals(NAMES.length, act.apps.all.size());
        assertEquals(8, act.apps.ring.size());
        for (AppItem a : act.apps.all) assertNotNull(a.label, a.icon);
    }

    Bitmap shot = Bitmap.createBitmap(1008, 2184, Bitmap.Config.ARGB_8888);
    /** Lets time pass in 16 ms frames, drawing each one. */
    void frame(int ms) {
        // Animations move the clock themselves, so go by the clock and not by the count.
        long end = SystemClock.uptimeMillis() + ms;
        while (SystemClock.uptimeMillis() < end) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
            draw();
        }
    }
    void draw() { root.draw(new Canvas(shot)); }
    static final File OUT = new File(System.getProperty("shots"));
    void save(String n) throws Exception {
        draw();
        try (OutputStream o = new FileOutputStream(new File(OUT, n))) { shot.compress(n.endsWith("jpg") ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.PNG, 92, o); }
    }
    void settleIcons() throws Exception {
        for (int i = 0; i < 30; i++) { Thread.sleep(20); frame(5); }
    }
    long downAt;
    void touch(int action, float x, float y) {
        if (action == MotionEvent.ACTION_DOWN) downAt = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, x, y, 0);
        root.dispatchTouchEvent(e);
        e.recycle();
    }
    void down(float x, float y) { touch(MotionEvent.ACTION_DOWN, x, y); }
    void up(float x, float y) { touch(MotionEvent.ACTION_UP, x, y); }
    void swipe(float x0, float y0, float x1, float y1, int steps) {
        down(x0, y0);
        for (int i = 1; i <= steps; i++) { frame(16); touch(MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps); }
        up(x1, y1);
    }
    void tap(float x, float y) { down(x, y); frame(48); up(x, y); }
    float[] at(String label) throws Exception {
        java.lang.reflect.Field fi = HoloView.class.getDeclaredField("hitItem"), fr = HoloView.class.getDeclaredField("hitRect"), fn = HoloView.class.getDeclaredField("hits");
        fi.setAccessible(true); fr.setAccessible(true); fn.setAccessible(true);
        Touchable[] it = (Touchable[]) fi.get(act.holo); RectF[] r = (RectF[]) fr.get(act.holo);
        for (int i = fn.getInt(act.holo) - 1; i >= 0; i--) if ((it[i] instanceof Slot ? ((Slot) it[i]).label() : ((AppItem) it[i]).label).equals(label)) return new float[]{r[i].centerX(), r[i].centerY()};
        throw new AssertionError(label + " not visible");
    }
    final float W = 1008, H = 2184;
    /** Middle of the outermost key. */
    static final float KEY5 = 504 + 2 * (1008 - 42) / 5f;

    @Test public void home() throws Exception { save("home.png"); }

    @Test public void tapLaunchesAndLongPressOpensMenu() throws Exception {
        float[] p = at("Telefon");
        down(p[0] + 30, p[1] - 30); frame(200); save("press.png"); up(p[0], p[1]);
        assertEquals("Telefon", launched.label);
        p = at("Telefon");
        down(p[0], p[1]); frame(500); up(p[0], p[1]); frame(400);
        assertTrue(act.panel.isOpen());
        save("menu.png");
        act.onBackPressed();
        assertFalse(act.panel.isOpen());
    }

    @Test public void swipeTurnsRing() throws Exception {
        float x = at("Nachrichten")[0];
        swipe(700, 1300, 500, 1300, 8); frame(100); save("spin.png"); frame(1200);
        float[] p = at("Nachrichten");
        assertNotEquals(x, p[0], 50);
        launched = null; tap(p[0], p[1]);
        assertEquals("Nachrichten", launched.label);
    }

    @Test public void archiveOpensScrollsSearchesAndCloses() throws Exception {
        swipe(500, 1700, 500, 1200, 8); frame(60); save("opening.png"); frame(800);
        assertTrue(act.holo.archiveOpen());
        save("apps.png");
        swipe(300, 1500, 300, 900, 10); frame(1500); save("apps2.png");
        down(W - 30, 1000); frame(80); touch(MotionEvent.ACTION_MOVE, W - 30, 1200); frame(80); save("rail.png"); up(W - 30, 1200);
        act.search.setText("uber"); frame(300);
        save("search.png");
        float[] p = at("Übersetzer"); tap(p[0], p[1]);
        assertEquals("Übersetzer", launched.label);
        act.onBackPressed(); frame(900);
        assertFalse(act.holo.archiveOpen());
        assertEquals(0, act.search.length());
        // Pull down at the top closes it, too.
        tap(W / 2, H - 63 - 58 * 2.625f); frame(900);
        assertTrue(act.holo.archiveOpen());
        swipe(400, 700, 400, 1500, 8); frame(900);
        assertFalse(act.holo.archiveOpen());
    }

    void drag(float[] a, float bx, float by) {
        down(a[0], a[1]); frame(450);
        assertTrue(act.panel.isOpen());
        for (int i = 1; i <= 10; i++) { touch(MotionEvent.ACTION_MOVE, a[0] + (bx - a[0]) * i / 10, a[1] + (by - a[1]) * i / 10); frame(16); }
        assertFalse(act.panel.isOpen());
    }

    @Test public void dragBetweenTilesMoves() throws Exception {
        float[] a = at("Telefon"), b = at("Nachrichten"), c = at("Kamera");
        drag(a, (b[0] + c[0]) / 2, (b[1] + c[1]) / 2);
        save("move.png");
        up((b[0] + c[0]) / 2, (b[1] + c[1]) / 2); frame(800);
        System.out.println("ring after move: " + new Prefs(act).ring());
        assertEquals(8, act.apps.ring.size());
        assertEquals("Telefon", act.apps.ring.get(1).label());
        assertEquals(act.apps.ring.get(0).save(), new Prefs(act).ring().get(0));
    }

    @Test public void dropOnTileMakesFolder() throws Exception {
        float[] a = at("Telefon"), b = at("Nachrichten");
        drag(a, b[0], b[1]);
        save("drag.png");
        up(b[0], b[1]); frame(900);
        assertEquals(7, act.apps.ring.size());
        Slot f = act.apps.ring.get(0);
        assertTrue(f.isFolder());
        assertEquals("Ordner", f.name);
        // It survives a reload.
        act.apps.reload(); settleIcons();
        f = act.apps.ring.get(0);
        assertEquals("Ordner", f.name);
        assertEquals(2, f.apps.size());
        for (int i = 20; i < 25; i++) f.apps.add(act.apps.all.get(i));
        act.ringChanged(); frame(500); save("folder-closed.png");
        float[] p = at("Ordner"); tap(p[0], p[1]); frame(700);
        save("folder.png");
        p = at("Telefon"); tap(p[0], p[1]);
        assertEquals("Telefon", launched.label);
        // Long press takes an app out again.
        down(p[0], p[1]); frame(500); up(p[0], p[1]); frame(300);
        assertTrue(act.panel.isOpen()); save("folder-menu.png");
        act.onBackPressed(); act.onBackPressed(); frame(700);
        launched = null; tap(W / 2, 1000); frame(100);
        assertNull(launched);
        act.onBackPressed(); frame(700);
        act.rename(f); frame(400); save("rename.png");
        act.panel.close();
        while (f.apps.size() > 1) f.remove(f.apps.get(0));
        act.ringChanged(); frame(100);
        assertFalse(act.apps.ring.get(0).isFolder());
    }

    @Test public void towersSetVolume() throws Exception {
        android.media.AudioManager am = (android.media.AudioManager) act.getSystemService("audio");
        am.setStreamVolume(3, 3, 0); act.controls.refresh();
        float[] front = at("Telefon");
        tap(W / 2 + 20, front[1] - 300); frame(1200);
        save("towers.png");
        float x = W / 2 - 1.5f * W * .235f;
        down(x, 1250); for (int i = 1; i <= 8; i++) { touch(MotionEvent.ACTION_MOVE, x, 1250 - i * 40); frame(16); }
        save("tower-held.png"); up(x, 930); frame(200);
        assertTrue("volume " + am.getStreamVolume(3), am.getStreamVolume(3) > 6);
        // Brightness asks for the permission first.
        Shadows.shadowOf((android.app.AppOpsManager) act.getSystemService("appops")).setMode("android:write_settings", android.os.Process.myUid(), act.getPackageName(), android.app.AppOpsManager.MODE_ERRORED);
        tap(W / 2 + 1.5f * W * .235f, 1200); frame(100);
        assertEquals(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, Shadows.shadowOf(act).getNextStartedActivity().getAction());
        Shadows.shadowOf((android.app.AppOpsManager) act.getSystemService("appops")).setMode("android:write_settings", android.os.Process.myUid(), act.getPackageName(), android.app.AppOpsManager.MODE_ALLOWED);
        assertTrue(act.controls.set(3, .1f));
        assertTrue(android.provider.Settings.System.getInt(act.getContentResolver(), "screen_brightness") < 10);
        act.onBackPressed(); frame(1200);
        at("Telefon");
    }

    @Test public void notificationsNeedClearPullFromTheTop() throws Exception {
        java.lang.reflect.Field m = HoloView.class.getDeclaredField("mode"); m.setAccessible(true);
        down(500, 1750); touch(MotionEvent.ACTION_MOVE, 500, 1950); assertEquals("below the ring: nothing", 7, m.get(act.holo)); up(500, 1950);
        down(500, 400); touch(MotionEvent.ACTION_MOVE, 500, 480); assertEquals("not yet", 8, m.get(act.holo));
        touch(MotionEvent.ACTION_MOVE, 500, 620); assertEquals("opened", 7, m.get(act.holo)); up(500, 620);
    }

    public static class FakeCalendar extends android.content.ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public android.database.Cursor query(android.net.Uri u, String[] p, String s, String[] a, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(p);
            long now = System.currentTimeMillis(), h = 3600_000L, day = now / 86_400_000L * 86_400_000L;
            c.addRow(new Object[]{1, "Heiligabend", day, day + 24 * h, 1});
            c.addRow(new Object[]{2, "Zahnarzt Dr. Beispiel", now + 26 * h, now + 27 * h, 0});
            return c;
        }
        @Override public String getType(android.net.Uri u) { return null; }
        @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] a) { return 0; }
        @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] a) { return 0; }
    }

    void fillStrip() throws Exception {
        Robolectric.setupContentProvider(FakeCalendar.class, "com.android.calendar");
        Shadows.shadowOf(act.getApplication()).grantPermissions("android.permission.READ_CALENDAR");
        Shadows.shadowOf(act).grantPermissions("android.permission.READ_CALENDAR");
        android.app.AlarmManager am = (android.app.AlarmManager) act.getSystemService("alarm");
        Calendar c = Calendar.getInstance(); c.add(Calendar.DATE, 1); c.set(Calendar.HOUR_OF_DAY, 6); c.set(Calendar.MINUTE, 30);
        am.setAlarmClock(new android.app.AlarmManager.AlarmClockInfo(c.getTimeInMillis(), null),
            android.app.PendingIntent.getBroadcast(act, 0, new android.content.Intent("x"), android.app.PendingIntent.FLAG_IMMUTABLE));
        act.strip.loadAlarm(); act.strip.loadEvent();
        Thread.sleep(200); frame(100);
    }

    @Test public void stripShowsEventAndAlarm() throws Exception {
        assertEquals("Tippen zum Anzeigen", act.strip.event);
        assertEquals("Aus", act.strip.alarm);
        save("strip-empty.png");
        fillStrip();
        System.out.println("strip: " + act.strip.eventWhen + " | " + act.strip.event + " | " + act.strip.alarm);
        assertEquals("Heiligabend", act.strip.event);
        assertEquals("Heute", act.strip.eventWhen);
        assertEquals("06:30", act.strip.alarm);
        assertEquals("Wecker morgen", act.strip.alarmDay);
        act.strip.chargeTitle = "Voll in"; act.strip.charge = "42 min"; frame(50);
        save("strip.png");
        tap(200, 555); frame(50);
        assertEquals(android.content.Intent.ACTION_VIEW, Shadows.shadowOf(act).getNextStartedActivity().getAction());
    }

    @Test public void settingsOpenAndRingEdits() throws Exception {
        tap(KEY5, H - 63 - 58 * 2.625f); frame(500);
        assertTrue(act.panel.isOpen());
        save("settings.png");
        act.panel.close();
        while (act.apps.ring.size() > 0) act.apps.ring.remove(0);
        act.ringChanged(); frame(400); save("empty.png");
        for (int i = 0; i < 10; i++) act.apps.ring.add(new Slot(act.apps.all.get(i)));
        act.ringChanged(); frame(400); save("ten.png");
    }

    @Test public void keysCanBeChanged() throws Exception {
        float y = H - 63 - 58 * 2.625f, key2 = 504 - (1008 - 42) / 5f;
        down(key2, y); frame(500); up(key2, y); frame(300);
        assertTrue(act.panel.isOpen());
        save("key-menu.png");
        act.panel.close();
        AppItem app = act.apps.all.get(5);
        act.keys.set(1, app); act.keys.set(3, Keys.SHADE); new Prefs(act).saveKeys(act.keys.save());
        frame(100); save("keys.png");
        tap(key2, y); frame(50);
        assertSame(app, launched);
        act.apps.reload(); settleIcons();
        assertEquals("survives a reload", app.key, act.keys.app(1).key);
        // An app that is gone leaves a key to fill again.
        act.keys.load(Arrays.asList(Keys.SEARCH, "gone/Main#0", Keys.APPS), act.apps.all);
        launched = null; tap(key2, y); frame(300);
        assertNull(launched);
        assertTrue(act.panel.isOpen());
    }

    @Test public void folderFromMenu() throws Exception {
        Slot s = act.apps.ring.get(0);
        act.pickApps(s); frame(400); save("pick.png");
        List<AppItem> three = Arrays.asList(s.apps.get(0), act.apps.ring.get(1).apps.get(0), act.apps.all.get(20));
        act.panel.close();
        act.apps.fillFolder(s, three); act.ringChanged(); frame(300);
        assertEquals(7, act.apps.ring.size());
        assertTrue(s.isFolder());
        float[] p = at("Ordner"); tap(p[0], p[1]); frame(700); save("folder.png");
        act.apps.fillFolder(s, Collections.singletonList(three.get(0))); act.ringChanged(); frame(600);
        assertFalse(s.isFolder());
        act.apps.fillFolder(s, Collections.emptyList()); act.ringChanged(); frame(100);
        assertEquals(6, act.apps.ring.size());
    }

    @Test public void originalIcons() throws Exception {
        new Prefs(act);
        java.lang.reflect.Field f = HomeActivity.class.getDeclaredField("prefs"); f.setAccessible(true);
        ((Prefs) f.get(act)).holoIcons = false;
        act.apps.reload();
        settleIcons();
        save("original.png");
    }

    /** The promise "costs nothing while idle": no frame may be scheduled after the glide-out. */
    @Test public void sleepsWhenIdle() throws Exception {
        frame(9000);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS);
        Shadows.shadowOf(act.holo).clearWasInvalidated();
        int n = 0;
        for (int i = 0; i < 100; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
            if (Shadows.shadowOf(act.holo).wasInvalidated()) n++;
            Shadows.shadowOf(act.holo).clearWasInvalidated();
        }
        assertEquals("redraws in 10 idle seconds", 0, n);
    }
}
