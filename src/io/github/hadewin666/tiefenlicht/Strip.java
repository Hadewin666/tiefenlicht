package io.github.hadewin666.tiefenlicht;

import android.Manifest;
import android.app.AlarmManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** What the strip below the clock says: next appointment, next alarm, and charging while it lasts. */
class Strip {
    static final int EVENT = 0, ALARM = 1, CHARGE = 2;
    private static final long DAY = 86_400_000L;

    String event = "", eventWhen = "", alarm = "", alarmDay = "", charge = "", chargeTitle = "";
    /** Null until an event is known. */
    Intent openEvent;
    private long eventEnd;

    private final Context context;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    Strip(Context c, Runnable changed) {
        context = c;
        this.changed = changed;
    }

    boolean mayReadCalendar() {
        return context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    void stop() {
        worker.shutdownNow();
    }

    void loadAlarm() {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        AlarmManager.AlarmClockInfo next = am.getNextAlarmClock();
        alarm = next == null ? Say.esperanto() ? Say.of("Kein Wecker") : "Aus" : DateFormat.getTimeFormat(context).format(new Date(next.getTriggerTime()));
        String d = next == null ? "" : dayName(next.getTriggerTime(), false);
        alarmDay = d.isEmpty() ? Say.of("Wecker") : d.equals(Say.of("Morgen")) ? Say.of("Wecker morgen") : Say.of("Wecker") + " " + d;
        changed.run();
    }

    /** A minute has passed. */
    void tick() {
        if (eventEnd != 0 && System.currentTimeMillis() >= eventEnd) loadEvent();
    }

    void loadEvent() {
        if (!mayReadCalendar()) {
            show(Say.of("Tippen zum Anzeigen"), Say.of("Termin"), null, 0);
            return;
        }
        worker.execute(() -> {
            String title = null;
            long id = 0, begin = 0, end = 0;
            boolean allDay = false;
            long now = System.currentTimeMillis();
            Uri.Builder range = CalendarContract.Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(range, now);
            ContentUris.appendId(range, now + 14 * DAY);
            String[] want = {CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY};
            String filter = CalendarContract.Instances.VISIBLE + "=1 AND " + CalendarContract.Instances.SELF_ATTENDEE_STATUS
                    + "!=" + CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED;
            try (Cursor c = context.getContentResolver().query(range.build(), want, filter, null, CalendarContract.Instances.BEGIN + " ASC")) {
                while (c != null && c.moveToNext()) {
                    boolean whole = c.getInt(4) == 1;
                    long b = c.getLong(2), e = c.getLong(3);
                    if (whole) {
                        // All-day events are stored in UTC, whatever the time zone.
                        b -= TimeZone.getDefault().getOffset(b);
                        e -= TimeZone.getDefault().getOffset(e);
                    }
                    if (e <= now) continue;
                    // An appointment with a time beats an all-day entry of the same day.
                    if (title != null && (whole || !allDay || day(b) > Math.max(day(begin), day(now)))) continue;
                    id = c.getLong(0);
                    title = c.getString(1) == null || c.getString(1).trim().isEmpty() ? Say.of("Ohne Titel") : c.getString(1).trim();
                    begin = b;
                    end = e;
                    allDay = whole;
                    if (!whole) break;
                }
            } catch (RuntimeException e) {
                title = null; // No calendar storage, or the permission was just withdrawn.
            }
            if (title == null) {
                main.post(() -> show(Say.of("Nichts geplant"), Say.of("Termin"), null, 0));
                return;
            }
            Intent open = new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id));
            // The calendar expects the stored times.
            long shift = allDay ? TimeZone.getDefault().getOffset(begin) : 0;
            open.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin + shift).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end + shift);
            String t = title, w = begin <= now && !allDay ? Say.of("Jetzt") : when(begin, allDay);
            long until = begin <= now ? end : Math.min(begin, startOfDay(now) + DAY);
            main.post(() -> show(t, w, open, until));
        });
    }

    private void show(String title, String when, Intent open, long until) {
        event = title;
        eventWhen = when;
        openEvent = open;
        eventEnd = until;
        changed.run();
    }

    private static long startOfDay(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static long day(long t) {
        return Math.floorDiv(t + TimeZone.getDefault().getOffset(t), DAY);
    }

    /** "14:00", "Morgen 14:00", "Fr 14:00" or "3. Jan." */
    String when(long t, boolean allDay) {
        String time = allDay ? "" : " " + DateFormat.getTimeFormat(context).format(new Date(t));
        return (dayName(t, allDay) + time).trim();
    }

    /** Empty for today, unless it has to be said. */
    private static String dayName(long t, boolean sayToday) {
        long days = day(t) - day(System.currentTimeMillis());
        if (days <= 0) return sayToday ? Say.of("Heute") : "";
        if (days == 1) return Say.of("Morgen");
        return Say.date(new SimpleDateFormat(days < 7 ? "EE" : "d. MMM", Locale.getDefault()), new Date(t));
    }
}
