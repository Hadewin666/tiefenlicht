package io.github.hadewin666.tiefenlicht;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends Activity implements HoloView.Host, Apps.Listener, SensorEventListener {
    Apps apps;
    HoloView holo;
    HoloPanel panel;
    EditText search;
    Controls controls;
    Strip strip;
    Weather weather;
    final Keys keys = new Keys();
    private static final int CALENDAR = 7, WEATHER = 8;
    private Prefs prefs;
    private SensorManager sensors;
    private Sensor accelerometer;
    /** The part whose colour is being chosen, or Tint.PARTS for all of them. */
    private int painting = Tint.BACK;
    private boolean resumed, sensing, listening;
    private float baseX, baseY, smoothX, smoothY;
    private int sensorEvents;
    private long pausedAt;
    private float shownProgress = -1;

    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
                int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) holo.setBattery(100 * level / scale);
                showCharging(i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0);
                holo.invalidate();
            } else if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(i.getAction())) {
                holo.setPowerSave(powerSave());
            } else if (AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(i.getAction())) {
                strip.loadAlarm();
            } else {
                // The clock itself changed: "tomorrow" may mean something else now.
                if (!Intent.ACTION_TIME_TICK.equals(i.getAction())) {
                    strip.loadAlarm();
                    strip.loadEvent();
                }
                strip.tick();
                if (prefs.weather) weather.load(false);
                holo.invalidate();
            }
        }
    };
    /** Volume keys and automatic brightness end up in the system settings. */
    private final ContentObserver values = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean self) {
            controls.refresh();
            holo.invalidate();
        }
    };

    private void showCharging(boolean plugged) {
        strip.charge = "";
        if (!plugged) return;
        BatteryManager b = (BatteryManager) getSystemService(BATTERY_SERVICE);
        long ms = Build.VERSION.SDK_INT >= 28 && b != null ? b.computeChargeTimeRemaining() : -1;
        long min = ms / 60_000;
        strip.chargeTitle = ms > 0 ? "Voll in" : "Akku";
        strip.charge = ms == 0 ? "Voll" : ms < 0 ? "Lädt" : min < 60 ? Math.max(1, min) + " min" : min / 60 + ":" + String.format(Locale.ROOT, "%02d", min % 60) + " h";
    }

    /** Overridden in tests. */
    Apps createApps(Prefs prefs) {
        return new Apps(this, prefs, this);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        CrashReport.install(this);
        String crash = CrashReport.read(this);
        if (crash != null) CrashReport.show(this, crash, this::recreate);
        else build();
    }

    private void build() {
        prefs = new Prefs(this);
        Say.choose(prefs.style == Prefs.STAR);
        apps = createApps(prefs);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        accelerometer = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        FrameLayout root = new FrameLayout(this);
        Runnable redraw = () -> {
            if (holo != null) holo.invalidate();
        };
        controls = new Controls(this, redraw);
        strip = new Strip(this, redraw);
        weather = new Weather(this, redraw);
        holo = new HoloView(this, prefs, controls, strip, weather, keys, this);
        root.addView(holo);
        search = buildSearch();
        colourSearch();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), Gravity.BOTTOM);
        root.addView(search, lp);
        panel = new HoloPanel(this);
        root.addView(panel);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            applyInsets(in);
            return in;
        });
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        setContentView(root);
        holo.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r > l && b > t) apps.start(Math.round(HoloView.unitFor(r - l, b - t) * .17f));
        });
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void colourSearch() {
        search.setHintTextColor(Tint.of(0xFF8CCBC9));
        search.setTextColor(Tint.of(0xFFD8FFFA));
        search.setBackground(new HoloPanel.Glass(getResources().getDisplayMetrics().density));
        search.setPadding(dp(24), 0, dp(24), 0);
        boolean ink = prefs.style == Prefs.BOOK;
        search.setTypeface(ink ? Ink.hand(this) : Typeface.createFromAsset(getAssets(), "jura_semibold.ttf"));
        search.setTextSize(ink ? 25 : 17);
        search.setHint(ink ? "Name aufschreiben …" : Say.of("App suchen"));
        if (prefs.style != Prefs.STAR) return;
        search.setTypeface(Flag.regular(this));
        search.setTextSize(18);
        search.setTextColor(0xFF000000 | Flag.WRITING);
        search.setHintTextColor(0xFF4B7259);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setColor(0xFF000000 | Flag.WHITE);
        pill.setCornerRadius(dp(26));
        search.setBackground(pill);
    }

    private EditText buildSearch() {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setVisibility(View.GONE);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                showArchive();
            }
        });
        e.setOnEditorActionListener((v, action, ev) -> {
            List<AppItem> found = apps.search(e.getText().toString());
            if (e.length() > 0 && !found.isEmpty()) launch(found.get(0), new Rect(0, 0, holo.getWidth(), holo.getHeight()));
            return true;
        });
        return e;
    }

    @SuppressWarnings("deprecation")
    private void applyInsets(WindowInsets in) {
        int top, bottom;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            top = b.top;
            bottom = Math.max(b.bottom, in.getInsets(WindowInsets.Type.ime()).bottom);
        } else {
            top = in.getSystemWindowInsetTop();
            bottom = in.getSystemWindowInsetBottom();
        }
        holo.setInsets(top, bottom);
        panel.setInsets(top, bottom);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) search.getLayoutParams();
        lp.setMargins(dp(18), 0, dp(18), bottom + dp(12));
        search.setLayoutParams(lp);
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        f.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
        listening = holo != null;
        if (!listening) return;
        registerReceiver(ticks, f);
        controls.start();
        getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, values);
    }

    @Override protected void onStop() {
        if (listening) {
            unregisterReceiver(ticks);
            controls.stop();
            getContentResolver().unregisterContentObserver(values);
        }
        listening = false;
        if (holo != null) {
            holo.goHome();
            panel.close();
        }
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (holo == null) return;
        holo.resume(pausedAt == 0 || SystemClock.elapsedRealtime() - pausedAt > 60_000);
        holo.setPowerSave(powerSave());
        controls.refresh();
        strip.loadAlarm();
        strip.loadEvent();
        showWeather(false);
    }

    @Override protected void onPause() {
        resumed = false;
        pausedAt = SystemClock.elapsedRealtime();
        if (holo != null) holo.sleep();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (apps != null) {
            apps.stop();
            strip.stop();
            weather.stop();
        }
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (holo == null) return;
        // The home button always leads back to the ring.
        panel.close();
        holo.goHome();
    }

    @SuppressLint({"MissingSuperCall", "GestureBackNavigation"})
    @Override public void onBackPressed() {
        if (holo == null) return;
        if (panel.isOpen()) panel.close();
        else holo.stepBack();
        // Otherwise stay: there is nothing behind the home screen.
    }

    private boolean powerSave() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isPowerSaveMode();
    }

    // ---- Apps ---------------------------------------------------------------------------

    @Override public void onAppsChanged() {
        List<String> saved = prefs.keys();
        if (saved == null && !apps.all.isEmpty()) {
            AppItem phone = apps.handler(new Intent(Intent.ACTION_DIAL), apps.all);
            AppItem camera = apps.handler(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), apps.all);
            saved = Arrays.asList(Keys.SEARCH, phone != null ? phone.key : Keys.DECK, Keys.APPS,
                    camera != null ? camera.key : Keys.TORCH, Keys.SETTINGS);
            prefs.saveKeys(saved);
        }
        if (saved != null) keys.load(saved, apps.all);
        holo.setRing(apps.ring);
        showArchive();
    }

    @Override public void onIconReady() {
        holo.invalidate();
    }

    private void showArchive() {
        String q = search.getText().toString();
        boolean filtered = !Apps.plain(q).isEmpty();
        holo.setArchive(apps.search(q), filtered, Say.of(filtered ? "Keine App heißt so" : "Apps werden geladen"));
    }

    @Override public void launch(AppItem app, Rect bounds) {
        if (!apps.launch(app, holo, bounds)) {
            Toast.makeText(this, Say.of("%s lässt sich nicht öffnen", app.label), Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void menu(Touchable item, Slot slot) {
        hideKeyboard();
        if (item instanceof Slot && ((Slot) item).isFolder()) {
            folderMenu((Slot) item);
            return;
        }
        AppItem app = item instanceof Slot ? ((Slot) item).apps.get(0) : (AppItem) item;
        Slot place = slot != null ? slot : apps.slotOf(app);
        panel.begin(app.label, holo::release);
        for (ShortcutInfo s : apps.shortcuts(app)) {
            panel.row(String.valueOf(s.getShortLabel()), () -> apps.startShortcut(s));
        }
        if (place != null && place.isFolder()) {
            panel.row(Say.of("Aus „%s“ nehmen", place.label()), () -> {
                place.remove(app);
                ringChanged();
            });
        } else if (place != null) {
            panel.row("Vom Ring nehmen", () -> {
                apps.ring.remove(place);
                ringChanged();
            });
        } else if (apps.ring.size() < Apps.RING_MAX) {
            panel.row("Auf den Ring setzen", () -> {
                apps.ring.add(new Slot(app));
                ringChanged();
            });
        } else {
            panel.row(Say.of("Ring ist voll (%s Plätze)", Apps.RING_MAX), () -> {});
        }
        if (place == null ? apps.ring.size() < Apps.RING_MAX : !place.isFolder()) {
            panel.row("Neuer Ordner …", () -> pickApps(place != null ? place : new Slot(app)));
        }
        if (place == null || !place.isFolder()) {
            for (Slot f : apps.ring) {
                if (!f.isFolder() || f.apps.size() >= Slot.FOLDER_MAX) continue;
                panel.row(Say.of("In „%s“ legen", f.label()), () -> {
                    if (place != null) apps.ring.remove(place);
                    f.apps.add(app);
                    ringChanged();
                });
            }
        }
        panel.row("App-Info", () -> apps.showInfo(app));
        if (!isSystem(app)) {
            panel.row("Deinstallieren", () -> open(new Intent(Intent.ACTION_DELETE,
                    Uri.fromParts("package", app.component.getPackageName(), null)).putExtra(Intent.EXTRA_USER, app.user)));
        }
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    private void folderMenu(Slot f) {
        panel.begin(f.name, holo::release);
        panel.row("Apps auswählen", () -> pickApps(f));
        panel.row("Umbenennen", () -> rename(f));
        if (apps.ring.size() - 1 + f.apps.size() <= Apps.RING_MAX) {
            panel.row("Ordner auflösen", () -> {
                int at = apps.ring.indexOf(f);
                if (at < 0) return;
                apps.ring.remove(at);
                for (AppItem a : f.apps) apps.ring.add(at++, new Slot(a));
                ringChanged();
            });
        }
        panel.row("Ordner vom Ring nehmen", () -> {
            apps.ring.remove(f);
            ringChanged();
        });
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    /** Tick the apps of a folder. */
    @Override public void pickApps(Slot folder) {
        List<AppItem> chosen = new ArrayList<>(folder.apps);
        List<AppItem> offered = new ArrayList<>(chosen);
        for (AppItem a : apps.all) if (!chosen.contains(a)) offered.add(a);
        panel.begin(folder.isFolder() ? folder.name : "Apps für den Ordner", holo::release);
        for (AppItem a : offered) {
            panel.row(a.label, () -> chosen.contains(a) ? "✓" : "", () -> {
                if (chosen.remove(a)) return;
                if (chosen.size() < Slot.FOLDER_MAX) chosen.add(a);
                else Toast.makeText(this, Say.of("Mehr als %s Apps passen nicht hinein", Slot.FOLDER_MAX), Toast.LENGTH_SHORT).show();
            });
        }
        panel.footer("Fertig", () -> {
            apps.fillFolder(folder, chosen);
            ringChanged();
        });
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    @Override public void keyMenu(int key) {
        panel.begin(Say.of("Taste %s belegen", key + 1), holo::release);
        for (String f : Keys.FUNCTIONS) {
            if (f.equals(Keys.TORCH) && !controls.hasTorch) continue;
            panel.row(Keys.name(f), () -> {
                keys.set(key, f);
                keysChanged();
            });
        }
        panel.section("Apps");
        for (AppItem a : apps.all) {
            panel.row(a.label, () -> {
                keys.set(key, a);
                keysChanged();
            });
        }
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    private void keysChanged() {
        prefs.saveKeys(keys.save());
        holo.invalidate();
    }

    @Override public void rename(Slot f) {
        panel.begin("Ordner umbenennen", holo::release);
        panel.input(f.label(), name -> {
            f.name = name;
            ringChanged();
        });
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    @Override public String folderName(List<AppItem> in) {
        return apps.folderName(in);
    }

    private boolean isSystem(AppItem app) {
        try {
            ApplicationInfo i = getPackageManager().getApplicationInfo(app.component.getPackageName(), 0);
            return (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    @Override public void closeMenu() {
        // The finger keeps holding the app, so do not report the panel as closed.
        panel.begin("", null);
        panel.close();
    }

    @Override public void ringChanged() {
        apps.saveRing();
        holo.setRing(apps.ring);
    }

    // ---- Settings -----------------------------------------------------------------------

    @Override public void settings() {
        settings(prefs.motion != Prefs.MOTION_OFF);
    }

    private void settings(boolean animate) {
        String[] motion = {Say.esperanto() ? "Volle Bewegung" : "Voll", "Sparsam", "Aus"};
        String[] styles = {"Hologramm", "Notizbuch", "Esperanto"};
        panel.begin("Anpassen", holo::release);
        if (!isDefaultHome()) panel.row("Als Startbildschirm festlegen", this::askForHome);
        boolean book = prefs.style == Prefs.BOOK;
        panel.row("Stil", () -> styles[prefs.style % styles.length], () -> {
            boolean spoke = Say.esperanto();
            prefs.style = (prefs.style + 1) % styles.length;
            prefs.save();
            holo.restyle();
            colourSearch();
            if (spoke != Say.esperanto()) changeLanguage();
            if (prefs.holoIcons || spoke != Say.esperanto()) apps.reload();
            settings(false);
        });
        if (prefs.style == Prefs.HOLO) panel.row("Farbe und Motiv …", () -> appearance(prefs.motion != Prefs.MOTION_OFF));
        panel.row("Symbole", () -> !prefs.holoIcons ? "Original" : book ? "Tusche" : prefs.style == Prefs.STAR ? "Einfarbig" : "Hologramm", () -> {
            prefs.holoIcons = !prefs.holoIcons;
            prefs.save();
            apps.reload();
        });
        panel.row("Animationen", () -> motion[prefs.motion], () -> {
            prefs.motion = (prefs.motion + 1) % 3;
            prefs.save();
            holo.setPowerSave(powerSave());
            if (prefs.motion != Prefs.MOTION_FULL) awake(false);
        });
        if (accelerometer != null) {
            panel.row("Tiefe beim Neigen", () -> prefs.tilt ? "An" : "Aus", () -> {
                prefs.tilt = !prefs.tilt;
                prefs.save();
                if (!prefs.tilt) {
                    awake(false);
                    holo.setTilt(0, 0);
                }
            });
        }
        panel.row("Termin und Wecker", () -> prefs.strip ? "An" : "Aus", () -> {
            prefs.strip = !prefs.strip;
            prefs.save();
            holo.invalidate();
        });
        if (weather.installed()) {
            panel.row(prefs.style != Prefs.HOLO ? "Wetter" : "Wetter über der Stadt", () -> prefs.weather ? "An" : "Aus", () -> {
                prefs.weather = !prefs.weather;
                prefs.save();
                showWeather(true);
                if (prefs.weather && !weather.mayRead()) weather();
            });
        }
        panel.row("Vibration", () -> prefs.haptics ? "An" : "Aus", () -> {
            prefs.haptics = !prefs.haptics;
            prefs.save();
        });
        panel.row("Android-Einstellungen", () -> open(new Intent(Settings.ACTION_SETTINGS)));
        panel.open(animate);
    }

    /** Everything that was put into words before. */
    private void changeLanguage() {
        strip.loadAlarm();
        strip.loadEvent();
        showWeather(true);
        showArchive();
    }

    /** Colour and figure. The sheet is low, so the choice shows at once behind it. */
    private void appearance(boolean animate) {
        View[] parts = new View[Tint.PARTS + 1], figures = new View[City.NAMES.length];
        String[] partNames = new String[parts.length];
        for (int i = 0; i < parts.length; i++) {
            partNames[i] = i == Tint.PARTS ? "Alles" : Tint.PART_NAMES[i];
            parts[i] = new Choice(this, Choice.PART, i, partNames[i], i == painting);
        }
        int now = painting < Tint.PARTS ? prefs.colours[painting] : sameColour();
        List<View> colours = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < Tint.NAMES.length; i++) {
            if (!Tint.offered(painting < Tint.PARTS ? painting : Tint.SIGNS, i)) continue;
            colours.add(new Choice(this, Choice.COLOUR, i, Tint.NAMES[i], i == now));
            names.add(Tint.NAMES[i]);
        }
        for (int i = 0; i < figures.length; i++) figures[i] = new Choice(this, Choice.FIGURE, i, City.NAMES[i], i == prefs.motif);
        panel.begin("Farbe" + (now < 0 ? "" : " · " + Tint.NAMES[now]), holo::release).clear();
        panel.choices(parts, partNames, i -> {
            painting = i;
            appearance(false);
        });
        panel.choices(colours.toArray(new View[0]), names.toArray(new String[0]), i -> {
            int signs = prefs.colours[Tint.SIGNS];
            if (painting < Tint.PARTS) prefs.colours[painting] = i;
            else Arrays.fill(prefs.colours, i);
            restyle();
            if (prefs.holoIcons && signs != prefs.colours[Tint.SIGNS]) apps.reload();
        });
        panel.section("Motiv in der Mitte");
        panel.choices(figures, City.NAMES, i -> {
            if (i == prefs.motif) return;
            prefs.motif = i;
            restyle();
        });
        panel.open(animate);
    }

    /** The colour that all parts share, or -1. */
    private int sameColour() {
        for (int c : prefs.colours) if (c != prefs.colours[0]) return -1;
        return prefs.colours[0];
    }

    private void restyle() {
        prefs.save();
        holo.restyle();
        colourSearch();
        appearance(false);
    }

    private boolean isDefaultHome() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }

    private void askForHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = (RoleManager) getSystemService(ROLE_SERVICE);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
                return;
            }
        }
        open(new Intent(Settings.ACTION_HOME_SETTINGS));
    }

    private void open(Intent i) {
        if (!tryOpen(i)) Toast.makeText(this, Say.of("Dafür ist keine App installiert"), Toast.LENGTH_SHORT).show();
    }

    private boolean tryOpen(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    // ---- Weather ------------------------------------------------------------------------

    private void showWeather(boolean now) {
        boolean ask = prefs.weather && !weather.mayRead() && weather.installed();
        holo.weatherHint = ask ? Say.of("Wetter zeigen") : null;
        if (prefs.weather) weather.load(now);
        else weather.report = null;
        holo.invalidate();
    }

    /** The forecast, or the way to get there. */
    @Override public void weather() {
        if (!weather.mayRead()) {
            if (weather.shares()) requestPermissions(new String[]{Weather.PERMISSION}, WEATHER);
            else Toast.makeText(this, Say.of("Dafür braucht es Breezy Weather ab Version 6.1"), Toast.LENGTH_LONG).show();
            return;
        }
        Weather.Report r = weather.report;
        if (r == null) return;
        panel.begin(r.place.isEmpty() ? "Wetter" : r.place, holo::release);
        panel.line(Say.of("Jetzt") + "  " + r.what, r.degrees);
        double moon = Moon.phase(System.currentTimeMillis());
        panel.line(Say.of("Mond") + "  " + Say.of(Moon.name(moon)), Moon.lit(moon) + " %");
        if (!r.hours.isEmpty()) panel.section("Nächste Stunden");
        for (Weather.Entry e : r.hours) panel.line(e.when + "  " + e.what, e.degrees);
        if (!r.days.isEmpty()) panel.section("Nächste Tage");
        for (Weather.Entry e : r.days) panel.line(e.when + "  " + e.what, e.degrees);
        Intent app = getPackageManager().getLaunchIntentForPackage(Weather.APP);
        if (app != null) panel.footer("Breezy Weather öffnen", () -> open(app));
        panel.open(prefs.motion != Prefs.MOTION_OFF);
    }

    // ---- Scene callbacks ----------------------------------------------------------------

    @SuppressLint("WrongConstant")
    @Override public void notifications() {
        try {
            Object bar = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(bar);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Not offered on this device. Swiping from the edge still works.
        }
    }

    @Override public void clock() {
        Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        if (tryOpen(alarms)) return;
        // Some clocks keep their list to themselves, but they can still be opened.
        AppItem app = apps.handler(alarms, apps.all);
        if (app == null) app = apps.handler(new Intent(AlarmClock.ACTION_SET_ALARM), apps.all);
        if (app != null) launch(app, new Rect(0, 0, holo.getWidth(), holo.getHeight()));
        else Toast.makeText(this, Say.of("Keine Uhr-App gefunden"), Toast.LENGTH_SHORT).show();
    }

    @Override public void chip(int kind) {
        if (kind == Strip.ALARM) {
            clock();
        } else if (!strip.mayReadCalendar()) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, CALENDAR);
        } else {
            open(strip.openEvent != null ? strip.openEvent : Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR));
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] what, int[] result) {
        super.onRequestPermissionsResult(code, what, result);
        if (code == WEATHER && weather != null && result.length > 0) {
            if (result[0] != PackageManager.PERMISSION_GRANTED) {
                prefs.weather = false;
                prefs.save();
                Toast.makeText(this, Say.of("Unter Anpassen lässt sich das Wetter wieder einschalten"), Toast.LENGTH_LONG).show();
            }
            showWeather(true);
        }
        if (code != CALENDAR || strip == null || result.length == 0) return;
        if (result[0] == PackageManager.PERMISSION_GRANTED) {
            strip.loadEvent();
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            Toast.makeText(this, Say.of("Kalender lässt sich in der App-Info von Tiefenlicht erlauben"), Toast.LENGTH_LONG).show();
        }
    }

    @Override public void allowBrightness() {
        open(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    @Override public void wifi() {
        open(new Intent(Build.VERSION.SDK_INT >= 29 ? Settings.Panel.ACTION_WIFI : Settings.ACTION_WIFI_SETTINGS));
    }

    @Override public void bluetooth() {
        open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    @Override public void archive(float progress) {
        if (progress == shownProgress) return;
        shownProgress = progress;
        // Called while drawing, so change the other view right after this frame.
        search.post(() -> {
            search.setAlpha(Math.max(0, progress * 2 - 1));
            search.setTranslationY((1 - progress) * dp(60));
            search.setVisibility(progress > .3f ? View.VISIBLE : View.GONE);
            if (progress < .5f && !holo.archiveOpen()) {
                hideKeyboard();
                if (search.length() > 0) search.setText("");
            }
        });
    }

    @Override public void focusSearch() {
        search.setVisibility(View.VISIBLE);
        search.requestFocus();
        search.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null && resumed) im.showSoftInput(search, 0);
        }, 120);
    }

    private void hideKeyboard() {
        if (!search.hasFocus()) return;
        search.clearFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    @Override public void awake(boolean on) {
        boolean want = on && resumed && prefs.tilt && accelerometer != null;
        if (want == sensing) return;
        sensing = want;
        if (want) {
            sensorEvents = 0;
            sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        } else {
            sensors.unregisterListener(this);
        }
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1];
        if (sensorEvents++ == 0) {
            // Start where the picture currently is, so nothing jumps.
            smoothX = x;
            smoothY = y;
            baseX = x + holo.tiltX * 4;
            baseY = y - holo.tiltY * 4;
        }
        smoothX += (x - smoothX) * .25f;
        smoothY += (y - smoothY) * .25f;
        // However the phone is held becomes the new straight ahead.
        baseX += (smoothX - baseX) * .012f;
        baseY += (smoothY - baseY) * .012f;
        holo.setTilt(clamp((baseX - smoothX) / 4), clamp((smoothY - baseY) / 4));
    }

    private static float clamp(float v) {
        return Math.max(-1, Math.min(1, v));
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}
}
