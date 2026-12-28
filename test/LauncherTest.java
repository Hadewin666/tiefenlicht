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
                    for (int i = 0; i < NAMES.length; i++) l.add(new AppItem(new ComponentName("demo.app" + i, "Main"), Process.myUserHandle(), 0, Say.app(NAMES[i]), NAMES[i]));
                    if (prefs.ring() == null) {
                        List<String> k = new ArrayList<>();
                        for (int i = 0; i < 8; i++) k.add(l.get(i).key);
                        prefs.saveRing(k);
                    }
                    return l;
                }
                @Override Drawable loadIcon(AppItem a) { return DemoIcons.icon(Integer.parseInt(a.component.getPackageName().substring(8))); }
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

    @Test public void chosenLetterStandsInTheMiddle() throws Exception {
        act.holo.openArchive(true); frame(900);
        java.lang.reflect.Field fl = HoloView.class.getDeclaredField("letters"), fp = HoloView.class.getDeclaredField("picked"), ft = HoloView.class.getDeclaredField("viewTop"), fb = HoloView.class.getDeclaredField("viewBottom");
        for (java.lang.reflect.Field f : new java.lang.reflect.Field[]{fl, fp, ft, fb}) f.setAccessible(true);
        List<String> letters = (List<String>) fl.get(act.holo);
        float top = ft.getFloat(act.holo), bottom = fb.getFloat(act.holo), mid = (top + bottom) / 2, st = Math.min(22 * 2.625f, (bottom - top - 12 * 2.625f) / letters.size());
        for (int i = 0; i < letters.size(); i++) {
            float y = mid - st * letters.size() / 2 + st * (i + .5f);
            down(W - 30, y); frame(60);
            if (letters.get(i).equals("K")) save("rail-k.png");
            up(W - 30, y); frame(700);
            AppItem first = null;
            for (AppItem a : act.apps.all) if (first == null && letters.get(i).equals(String.valueOf(a.section()))) first = a;
            assertEquals(letters.get(i) + " " + first.label, mid, at(first.label)[1], 40);
            assertEquals(letters.get(i), fp.get(act.holo));
            if (i == 0) save("rail-first.png");
        }
        save("rail-last.png");
        // Turned by hand, the drum rests at its real end again and the archive still closes.
        swipe(300, 1200, 300, 1100, 6); frame(1500);
        assertNull(fp.get(act.holo));
        java.lang.reflect.Field fs = HoloView.class.getDeclaredField("scroll"); fs.setAccessible(true);
        java.lang.reflect.Method mm = HoloView.class.getDeclaredMethod("scrollMax"); mm.setAccessible(true);
        assertEquals((float) mm.invoke(act.holo), fs.getFloat(act.holo), 2);
        act.onBackPressed(); frame(900);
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

    /** Answers like the provider of Breezy Weather 6.2: packed JSON, unknown and default values left out. */
    public static class FakeBreezy extends android.content.ContentProvider {
        static String code = "rain";
        static long age = 0;
        static boolean empty;
        @Override public boolean onCreate() { return true; }
        static String half(String code, String text, double t, int rain) {
            return "{\"weatherText\":\"" + text + "\",\"weatherCode\":\"" + code + "\",\"temperature\":{\"temperature\":{\"value\":" + t + ",\"unit\":\"c\"}},"
                + "\"precipitationProbability\":{\"total\":{\"value\":" + rain + ".0,\"unit\":\"percent\"}}}";
        }
        static String json() {
            long now = System.currentTimeMillis(), h = 3600_000L, hour = now / h * h;
            StringBuilder b = new StringBuilder("{\"refreshTime\":" + (now - age) + ",\"current\":" + half(code, "Leichter Regen", 4.4, 0) + ",\"hourly\":[");
            for (int i = -3; i < 30; i++) b.append(i > -3 ? "," : "").append("{\"date\":" + (hour + i * h) + (i > 3 ? ",\"isDaylight\":false" : "") + "," + half("cloudy", "Bedeckt", 7 - i, 10 * Math.max(0, i)).substring(1));
            b.append("],\"daily\":[");
            for (int i = -1; i < 9; i++) b.append(i > -1 ? "," : "").append("{\"date\":" + (now / (24 * h) * 24 * h - h + i * 24 * h) + ",\"day\":" + half("snow", "Schneefall", 2.6 - i, 70) + ",\"night\":" + half("clear", "Klar", -0.3 - i, 0) + "}");
            return b.append("]}").toString();
        }
        @Override public android.database.Cursor query(android.net.Uri u, String[] p, String s, String[] a, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(new String[]{"id", "latitude", "timezone", "custom_name", "city", "weather"});
            if (u.getPath().equals("/locations")) {
                if (!empty) c.addRow(new Object[]{"52.5&13.4&openmeteo", 52.5, "Europe/Berlin", null, "Musterstadt", null});
            } else if (u.getPath().equals("/weather") && "id=52.5&13.4&openmeteo".equals(s)) {
                try {
                    ByteArrayOutputStream z = new ByteArrayOutputStream();
                    try (OutputStream g = new java.util.zip.GZIPOutputStream(z)) { g.write((code == null ? "null" : json()).getBytes("UTF-8")); }
                    c.addRow(new Object[]{"x", 52.5, "Europe/Berlin", null, "Musterstadt", z.toByteArray()});
                } catch (IOException e) { throw new RuntimeException(e); }
            }
            return c;
        }
        @Override public String getType(android.net.Uri u) { return null; }
        @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] a) { return 0; }
        @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] a) { return 0; }
    }

    void weatherNow(String code) throws Exception {
        FakeBreezy.code = code;
        act.weather.load(true);
        for (int i = 0; i < 10; i++) { Thread.sleep(20); frame(16); }
    }

    @Test public void cityShowsTheWeather() throws Exception {
        assertNull("no hint without Breezy Weather", act.holo.weatherHint);
        android.content.pm.PackageInfo breezy = new android.content.pm.PackageInfo();
        breezy.packageName = Weather.APP;
        breezy.applicationInfo = new android.content.pm.ApplicationInfo();
        breezy.applicationInfo.packageName = Weather.APP; breezy.applicationInfo.enabled = true;
        android.content.pm.PermissionInfo permission = new android.content.pm.PermissionInfo();
        permission.name = Weather.PERMISSION; permission.packageName = Weather.APP;
        breezy.permissions = new android.content.pm.PermissionInfo[]{permission};
        Shadows.shadowOf(act.getPackageManager()).installPackage(breezy);
        Robolectric.setupContentProvider(FakeBreezy.class, "org.breezyweather.provider.weather");
        ctl.pause(); ctl.resume(); frame(1500);
        assertEquals(Say.of("Wetter zeigen"), act.holo.weatherHint);
        save("weather-ask.png");
        java.lang.reflect.Field f = HoloView.class.getDeclaredField("weatherRect"); f.setAccessible(true);
        RectF r = (RectF) f.get(act.holo);
        tap(r.centerX(), r.centerY() + 20); frame(50);
        assertEquals(Weather.PERMISSION, Shadows.shadowOf(act).getLastRequestedPermission().requestedPermissions[0]);
        Shadows.shadowOf(act.getApplication()).grantPermissions(Weather.PERMISSION);
        act.onRequestPermissionsResult(8, new String[]{Weather.PERMISSION}, new int[]{0});
        weatherNow("rain");
        assertEquals("4°", act.weather.report.degrees);
        assertNull(act.holo.weatherHint);
        for (String code : new String[]{"clear", "partly_cloudy", "cloudy", "rain", "snow", "sleet", "hail", "fog", "wind", "thunderstorm"}) {
            weatherNow(code); frame(300); save("w-" + code + ".png");
        }
        pick("Weihnacht"); act.panel.close(); weatherNow("snow"); frame(400); save("w-fir.png");
        act.weather.report.daylight = false; act.weather.report.code = "cloudy"; frame(50); save("w-firnight.png");
        for (int i : new int[]{1, 2, 4, 5}) { pick(City.NAMES[i]); act.panel.close(); frame(300); save("w-fig" + i + ".png"); }
        pick("Atlantis"); act.panel.close(); frame(300);
        act.weather.report.daylight = false;
        act.weather.report.code = "clear"; frame(50); save("w-night.png");
        java.lang.reflect.Field sf = HoloView.class.getDeclaredField("sky"); sf.setAccessible(true);
        Sky sky = (Sky) sf.get(act.holo);
        for (int p = 0; p < 360; p += 45) { sky.moonPhase = p; act.holo.invalidate(); frame(20); save("moon-" + p + ".png"); }
        sky.moonPhase = -1;
        act.weather.report.code = "cloudy"; frame(50); save("w-cloudnight.png");
        tap(r.centerX(), r.centerY()); frame(600);
        assertTrue(act.panel.isOpen());
        save("forecast.png");
        assertEquals(12, act.weather.report.hours.size());
        assertEquals(7, act.weather.report.days.size());
        assertEquals(Say.of("Heute"), act.weather.report.days.get(0).when);
        assertEquals("3° / 0°", act.weather.report.days.get(0).degrees);
        act.panel.close();
        // An old measurement gives way to the forecast for this hour.
        FakeBreezy.age = 3 * 3600_000L; weatherNow("rain");
        assertEquals("7°", act.weather.report.degrees);
        FakeBreezy.age = 0;
        weatherNow(null); assertNull(act.weather.report);
        FakeBreezy.empty = true; weatherNow("rain"); assertNull(act.weather.report);
        FakeBreezy.empty = false; weatherNow("rain"); assertNotNull(act.weather.report);
        sleepsWhenIdle();
        // Saying no switches it off.
        Shadows.shadowOf(act.getApplication()).denyPermissions(Weather.PERMISSION);
        act.onRequestPermissionsResult(8, new String[]{Weather.PERMISSION}, new int[]{-1}); frame(50);
        assertNull(act.weather.report);
        assertNull(act.holo.weatherHint);
        assertFalse(new Prefs(act).weather);
    }

    @Test public void moonKnowsItsPhases() throws Exception {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm z", Locale.ROOT);
        String[] fresh = {"2000-01-06 18:14 UTC", "2024-04-08 18:21 UTC", "2026-08-12 17:37 UTC"}, full = {"2025-03-14 06:55 UTC", "2026-12-24 01:28 UTC", "2025-09-07 18:09 UTC"};
        for (String s : fresh) { double p = Moon.phase(f.parse(s).getTime()); assertTrue(s + " " + p, p < 1 || p > 359); assertEquals("Neumond", Moon.name(p)); assertEquals(0, Moon.lit(p)); }
        for (String s : full) { double p = Moon.phase(f.parse(s).getTime()); assertEquals(s, 180, p, 1); assertEquals("Vollmond", Moon.name(p)); assertEquals(100, Moon.lit(p)); }
        assertEquals("Vollmond", Moon.name(Moon.phase(f.parse("2026-12-24 20:00 UTC").getTime()))); assertEquals("Zunehmende Sichel", Moon.name(40)); assertEquals("Abnehmende Sichel", Moon.name(320));
    }

    @Test public void alarmChipOpensTheClock() throws Exception {
        String[] asked = act.getPackageManager().getPackageInfo(act.getPackageName(), 4096).requestedPermissions;
        System.out.println("strip: permissions " + Arrays.toString(asked));
        act.chip(Strip.ALARM);
        assertEquals("android.intent.action.SHOW_ALARMS", Shadows.shadowOf(act).getNextStartedActivity().getAction());
        // A clock that refuses is opened like any other app.
        android.content.pm.ResolveInfo clock = new android.content.pm.ResolveInfo();
        clock.activityInfo = new android.content.pm.ActivityInfo();
        clock.activityInfo.packageName = "demo.app8"; clock.activityInfo.name = "Alarms";
        clock.activityInfo.applicationInfo = new android.content.pm.ApplicationInfo();
        clock.activityInfo.applicationInfo.packageName = "demo.app8";
        Shadows.shadowOf(act.getPackageManager()).addResolveInfoForIntent(new android.content.Intent("android.intent.action.SET_ALARM"), clock);
        Shadows.shadowOf(act.getApplication()).checkActivities(true);
        launched = null; act.chip(Strip.ALARM);
        assertEquals("Uhr", launched.label);
    }

    static View find(View v, String description) {
        if (description.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())) return v;
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) {
            View f = find(((android.view.ViewGroup) v).getChildAt(i), description);
            if (f != null) return f;
        }
        return null;
    }
    void pick(String name) throws Exception {
        java.lang.reflect.Method m = HomeActivity.class.getDeclaredMethod("appearance", boolean.class); m.setAccessible(true);
        m.invoke(act, false); frame(60);
        View v = find(act.panel, name);
        assertNotNull(name, v);
        int[] p = new int[2]; v.getLocationInWindow(p);
        tap(p[0] + v.getWidth() / 2f, p[1] + v.getHeight() / 2f); frame(60);
        assertTrue(find(act.panel, name).isSelected());
    }

    @Test public void figuresCanBeChosen() throws Exception {
        for (int i = 0; i < City.NAMES.length; i++) {
            if (i > 0) pick(City.NAMES[i]);
            if (i == 3) { frame(300); save("look-panel.png"); }
            act.panel.close(); frame(500);
            save("fig-" + i + ".png");
            assertEquals(i, new Prefs(act).motif);
            for (int charge : new int[]{0, 8, 45, 100}) { act.holo.setBattery(charge); frame(32); if (charge == 45) save("fig-" + i + "-45.png"); }
            act.holo.setBattery(82);
        }
        sleepsWhenIdle();
    }

    @Test public void coloursCanBeChosen() throws Exception {
        assertArrayEquals(new int[]{0, 8, 0, 0}, new Prefs(act).colours);
        String[][] looks = {{"Schwarz", "Silber", "Glut", "Eis"}, {"Violett", "Gold", "Magenta", "Silber"}, {"Grün", "Schwarz", "Gold", "Gold"}};
        for (int l = 0; l < looks.length; l++) {
            for (int i = 0; i < 4; i++) { tab(Tint.PART_NAMES[i]); pick(looks[l][i]); }
            if (l == 0) save("look-parts.png");
            act.panel.close(); settleIcons(); save("mix-" + l + ".png");
            for (int i = 0; i < 4; i++) assertEquals(looks[l][i], Tint.NAMES[new Prefs(act).colours[i]]);
        }
        act.holo.openArchive(true); frame(900); save("mix-apps.png");
        act.holo.goHome(); frame(700); act.holo.openDeck(true); frame(900); save("mix-towers.png");
        act.holo.goHome(); frame(700);
        tab("Symbole"); assertNull("no black writing", find(act.panel, "Schwarz"));
        tab("Alles"); pick("Violett");
        assertArrayEquals(new int[]{2, 2, 2, 2}, new Prefs(act).colours);
        save("all-panel.png");
        // Someone coming from 0.5 keeps the colour.
        act.getSharedPreferences("tiefenlicht", 0).edit().clear().putInt("accent", 5).commit();
        assertArrayEquals(new int[]{5, 8, 5, 5}, new Prefs(act).colours);
    }
    void notebook() throws Exception {
        act.settings(); frame(500);
        View v = findText(act.panel, "Stil"); assertNotNull(v);
        ((View) v.getParent()).performClick(); settleIcons();
        assertEquals(Prefs.BOOK, new Prefs(act).style);
        assertNull("no colours for the notebook", findText(act.panel, "Farbe und Motiv …"));
    }
    void esperanto() throws Exception {
        notebook();
        ((View) findText(act.panel, "Stil").getParent()).performClick(); settleIcons();
        assertEquals(Prefs.STAR, new Prefs(act).style);
    }

    @Test public void esperantoLook() throws Exception {
        fillStrip();
        esperanto(); save("eo-settings.png");
        assertNotNull(findText(act.panel, "Stilo"));
        assertNull("no colours for the flag", findText(act.panel, "Farbe und Motiv …"));
        act.panel.close(); fillStrip(); frame(900); save("eo-home.png");
        for (int charge : new int[]{100, 45, 10, 0}) { act.holo.setBattery(charge); frame(32); save("eo-" + charge + ".png"); }
        act.holo.setBattery(82);
        down(700, 1500); for (int i = 1; i < 8; i++) { touch(MotionEvent.ACTION_MOVE, 700 - i * 40, 1500); frame(16); } save("eo-turn.png"); up(420, 1500); frame(1800); save("eo-turned.png");
        act.holo.openArchive(true); frame(900); save("eo-page.png");
        // Sorted by the Esperanto names, with ĝ after g.
        List<String> names = new ArrayList<>();
        for (AppItem a : act.apps.all) names.add(a.label);
        assertTrue(names.toString(), names.indexOf("Galerio") < names.indexOf("Ĝardeno") && names.indexOf("Ĝardeno") < names.indexOf("Horloĝo"));
        assertTrue(names.contains("Verda Stelo"));
        assertEquals('Ĝ', act.apps.all.get(names.indexOf("Ĝardeno")).section());
        float[] p = at("Arkivo"); down(p[0], p[1]); frame(120); save("eo-press.png"); up(p[0], p[1]); frame(50);
        assertEquals("Arkivo", launched.label);
        // Both names find the app.
        act.search.setText("rechner"); frame(200); assertEquals("Kalkulilo", act.apps.search("rechner").get(0).label);
        act.search.setText("gard"); frame(200); assertEquals("Ĝardeno", act.apps.search("gard").get(0).label); save("eo-search.png");
        act.search.setText("xyz"); frame(200); save("eo-none.png"); act.search.setText("");
        act.holo.goHome(); frame(700);
        act.holo.openDeck(true); frame(900); save("eo-towers.png"); act.holo.goHome(); frame(700);
        Slot s = act.apps.ring.get(0);
        act.apps.fillFolder(s, act.apps.all.subList(2, 9)); act.ringChanged(); frame(600); save("eo-folder-ring.png");
        assertEquals("Dosierujo", s.label());
        act.holo.openFolder(s); frame(700); save("eo-folder.png"); act.holo.goHome(); frame(700);
        act.menu(act.apps.all.get(20), null); frame(400); save("eo-menu.png"); act.panel.close();
        act.keyMenu(1); frame(400); save("eo-key.png"); act.panel.close();
        // Round to the city again, in German.
        act.settings(); frame(300); ((View) findText(act.panel, "Stilo").getParent()).performClick(); settleIcons();
        assertNotNull(findText(act.panel, "Stil")); act.panel.close(); frame(500);
        assertEquals(Prefs.HOLO, new Prefs(act).style);
        at("Nachrichten"); save("eo-back.png");
    }
    @Test public void esperantoDates() {
        Say.choose(true);
        Date d = new GregorianCalendar(2026, 11, 28, 12, 0).getTime();
        assertEquals("lundo, la 28-a de decembro", Say.longDate(d));
        assertEquals("lu", Say.date(new java.text.SimpleDateFormat("EE"), d));
        assertEquals("28-a de dec.", Say.date(new java.text.SimpleDateFormat("d. MMM"), d));
        assertEquals("Pluveto", Say.of("Leichter Regen"));
        assertEquals("Elpreni el „Ludoj“", Say.of("Aus „%s“ nehmen", "Ludoj"));
        Say.choose(false);
        assertEquals("Leichter Regen", Say.of("Leichter Regen"));
    }
    @Test public void esperantoLettersStandInTheMiddle() throws Exception { esperanto(); act.panel.close(); frame(300); chosenLetterStandsInTheMiddle(); }
    @Test public void esperantoShowsTheWeather() throws Exception { esperanto(); act.panel.close(); frame(300); cityShowsTheWeather(); }
    @Test public void esperantoSleepsWhenIdle() throws Exception {
        esperanto(); act.panel.close(); frame(300);
        swipe(800, 1450, 200, 1450, 5); frame(300);
        sleepsWhenIdle();
    }

    static View findText(View v, String s) {
        if (v instanceof android.widget.TextView && s.contentEquals(((android.widget.TextView) v).getText())) return v;
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) {
            View f = findText(((android.view.ViewGroup) v).getChildAt(i), s);
            if (f != null) return f;
        }
        return null;
    }

    @Test public void notebookLook() throws Exception {
        fillStrip();
        notebook(); save("book-settings.png");
        act.panel.close(); frame(900); save("book-home.png");
        for (int charge : new int[]{100, 60, 45, 20, 3}) { act.holo.setBattery(charge); frame(32); save("book-" + charge + ".png"); }
        act.holo.setBattery(82);
        down(700, 1500); for (int i = 1; i < 8; i++) { touch(MotionEvent.ACTION_MOVE, 700 - i * 40, 1500); frame(16); } save("book-turn.png"); up(420, 1500); frame(300); save("book-feathers.png"); frame(1500);
        // One app on each line, and it starts from there.
        act.holo.openArchive(true); frame(260); save("book-rise.png"); frame(700); save("book-page.png");
        float[] p = at("Banking"); down(p[0], p[1]); frame(120); save("book-press.png"); up(p[0], p[1]); frame(50);
        assertEquals("Banking", launched.label);
        act.search.setText("ra"); frame(300); save("book-search.png"); act.search.setText("xyz"); frame(300); save("book-none.png"); act.search.setText(""); frame(100);
        act.holo.goHome(); frame(700);
        act.holo.openDeck(true); frame(900); save("book-towers.png"); act.holo.goHome(); frame(700);
        Slot s = act.apps.ring.get(0);
        act.apps.fillFolder(s, act.apps.all.subList(2, 9)); act.ringChanged(); frame(600); save("book-folder-ring.png");
        act.holo.openFolder(s); frame(700); save("book-folder.png"); act.holo.goHome(); frame(700);
        // Back to the city, with the colours it had.
        act.settings(); frame(300); ((View) findText(act.panel, "Stil").getParent()).performClick();
        ((View) findText(act.panel, "Stilo").getParent()).performClick(); settleIcons(); act.panel.close(); frame(500);
        assertEquals(Prefs.HOLO, new Prefs(act).style);
        assertEquals(0xFFD8FFFA, Tint.of(0xFFD8FFFA));
        save("book-back.png");
    }
    @Test public void notebookLettersStandInTheMiddle() throws Exception { notebook(); act.panel.close(); frame(300); chosenLetterStandsInTheMiddle(); }
    @Test public void notebookShowsTheWeather() throws Exception { notebook(); act.panel.close(); frame(300); cityShowsTheWeather(); }
    @Test public void notebookSleepsWhenIdle() throws Exception {
        notebook(); act.panel.close(); frame(300);
        swipe(800, 1450, 200, 1450, 5); frame(300);
        sleepsWhenIdle();
    }

    void tab(String part) throws Exception { pick(part); }

    @After public void backToSea() { Tint.choose(new int[]{0, 8, 0, 0}); Say.choose(false); }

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
