package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The weather of the first place in Breezy Weather, read from the app on the phone.
 * Breezy Weather fetches it, this launcher has no internet access of its own.
 */
class Weather {
    static final String APP = "org.breezyweather", PERMISSION = APP + ".READ_PROVIDER";
    private static final Uri DATA = Uri.parse("content://" + APP + ".provider.weather");
    private static final long HOUR = 3_600_000L, REREAD = 20 * 60_000L;

    /** One line of the forecast. */
    static final class Entry {
        final String when, what, degrees;
        Entry(String when, String what, String degrees) {
            this.when = when;
            this.what = what;
            this.degrees = degrees;
        }
    }

    /** Everything read in one go. Never changed afterwards. */
    static final class Report {
        String place = "", what = "", degrees = "", code = "";
        boolean daylight = true;
        final List<Entry> hours = new ArrayList<>(), days = new ArrayList<>();
    }

    /** Null until something is known. */
    Report report;

    private final Context context;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private long readAt;

    Weather(Context c, Runnable changed) {
        context = c;
        this.changed = changed;
    }

    boolean installed() {
        try {
            return context.getPackageManager().getApplicationInfo(APP, 0).enabled;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Older versions of Breezy Weather keep their data to themselves. */
    boolean shares() {
        try {
            context.getPackageManager().getPermissionInfo(PERMISSION, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    boolean mayRead() {
        return context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    void stop() {
        worker.shutdownNow();
    }

    /** Asks Breezy Weather again, but not more often than its data can change. */
    void load(boolean now) {
        long t = SystemClock.elapsedRealtime();
        if (!now && readAt != 0 && t - readAt < REREAD) return;
        if (!mayRead()) {
            report = null;
            changed.run();
            return;
        }
        readAt = t;
        worker.execute(() -> {
            Report r = null;
            try {
                r = read();
            } catch (JSONException | IOException | RuntimeException e) {
                // Removed, updated or changed its format: better no weather than a wrong one.
            }
            Report found = r;
            main.post(() -> {
                report = found;
                changed.run();
            });
        });
    }

    private Report read() throws JSONException, IOException {
        String id, place, zone;
        Uri places = DATA.buildUpon().appendPath("locations").appendQueryParameter("limit", "1").build();
        try (Cursor c = context.getContentResolver().query(places, null, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            id = text(c, "id");
            zone = text(c, "timezone");
            place = text(c, "custom_name");
            if (place.isEmpty()) place = text(c, "city");
        }
        Uri.Builder u = DATA.buildUpon().appendPath("weather");
        for (String no : new String[]{"withMinutely", "withAlerts", "withNormals"}) u.appendQueryParameter(no, "false");
        try (Cursor c = context.getContentResolver().query(u.build(), null, "id=" + id, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            byte[] packed = c.getBlob(c.getColumnIndexOrThrow("weather"));
            String json = packed == null ? "null" : unpack(packed);
            if (json.equals("null")) return null;
            return parse(new JSONObject(json), place, zone.isEmpty() ? TimeZone.getDefault() : TimeZone.getTimeZone(zone), System.currentTimeMillis());
        }
    }

    private static String text(Cursor c, String column) {
        int i = c.getColumnIndex(column);
        String s = i < 0 ? null : c.getString(i);
        return s == null ? "" : s;
    }

    private static String unpack(byte[] packed) throws IOException {
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(packed))) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[16384];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            return out.toString("UTF-8");
        }
    }

    static Report parse(JSONObject o, String place, TimeZone zone, long now) {
        Report r = new Report();
        r.place = place;
        SimpleDateFormat hour = new SimpleDateFormat("HH:mm", Locale.getDefault()), day = new SimpleDateFormat("EEEE", Locale.getDefault());
        hour.setTimeZone(zone);
        day.setTimeZone(zone);

        // The measured weather counts while it is fresh, after that the forecast for this hour.
        JSONObject current = o.optJSONObject("current");
        if (current != null && now - o.optLong("refreshTime") < 90 * 60_000L) take(r, current);
        JSONArray hours = o.optJSONArray("hourly");
        boolean known = false;
        for (int i = 0; hours != null && i < hours.length(); i++) {
            JSONObject h = hours.optJSONObject(i);
            long t = h == null ? 0 : h.optLong("date");
            if (t + HOUR <= now) continue;
            if (t <= now) {
                known = true;
                r.daylight = h.optBoolean("isDaylight", true);
                if (r.degrees.isEmpty()) take(r, h);
            } else if (r.hours.size() < 12) {
                r.hours.add(new Entry(hour.format(new Date(t)), what(h) + rain(h), degrees(h)));
            }
        }
        if (!known) {
            long local = Math.floorMod(now + zone.getOffset(now), 24 * HOUR) / HOUR;
            r.daylight = local >= 7 && local < 19;
        }
        JSONArray days = o.optJSONArray("daily");
        for (int i = 0; days != null && i < days.length() && r.days.size() < 7; i++) {
            JSONObject d = days.optJSONObject(i);
            long t = d == null ? 0 : d.optLong("date");
            if (t + 24 * HOUR <= now) continue;
            JSONObject light = d.optJSONObject("day"), dark = d.optJSONObject("night");
            String hi = degrees(light), lo = degrees(dark);
            r.days.add(new Entry(t <= now ? Say.of("Heute") : Say.date(day, new Date(t)), light != null ? what(light) + rain(light) : what(dark),
                    hi.isEmpty() || lo.isEmpty() ? hi + lo : hi + " / " + lo));
        }
        return r.degrees.isEmpty() && r.code.isEmpty() ? null : r;
    }

    private static void take(Report r, JSONObject o) {
        r.degrees = degrees(o);
        r.what = what(o);
        r.code = o.optString("weatherCode");
    }

    private static String degrees(JSONObject o) {
        JSONObject t = o == null ? null : o.optJSONObject("temperature");
        JSONObject v = t == null ? null : t.optJSONObject("temperature");
        double d = v == null ? Double.NaN : v.optDouble("value");
        return Double.isNaN(d) ? "" : Math.round(d) + "°";
    }

    /** " · 60 %" if rain or snow is likely enough to mention. */
    private static String rain(JSONObject o) {
        JSONObject p = o.optJSONObject("precipitationProbability");
        JSONObject v = p == null ? null : p.optJSONObject("total");
        double d = v == null ? 0 : v.optDouble("value", 0);
        return d < 20 ? "" : " · " + Math.round(d) + " %";
    }

    private static String what(JSONObject o) {
        if (o == null) return "";
        String s = o.optString("weatherText").trim();
        // Breezy Weather speaks the language of the phone. What is not in the word list is named after its kind.
        if (Say.esperanto()) return Say.of(Say.knows(s) ? s : name(o.optString("weatherCode")));
        return s.isEmpty() ? name(o.optString("weatherCode")) : s;
    }

    private static String name(String code) {
        switch (code) {
            case "clear": return "Klar";
            case "partly_cloudy": return "Teils bewölkt";
            case "cloudy": return "Bewölkt";
            case "rain": return "Regen";
            case "snow": return "Schnee";
            case "wind": return "Wind";
            case "fog": return "Nebel";
            case "haze": return "Dunst";
            case "sleet": return "Schneeregen";
            case "hail": return "Hagel";
            case "thunder":
            case "thunderstorm": return "Gewitter";
            default: return "";
        }
    }
}
