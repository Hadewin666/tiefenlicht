package io.github.hadewin666.tiefenlicht;

import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads the installed apps and their icons off the main thread. */
class Apps {
    static final int RING_MAX = 10;
    private static final int RING_DEFAULT = 8;

    interface Listener {
        void onAppsChanged();
        void onIconReady();
    }

    final Context context;
    final Prefs prefs;
    /** All apps, sorted. Replaced as a whole, main thread only. */
    List<AppItem> all = new ArrayList<>();
    final List<Slot> ring = new ArrayList<>();

    private final Listener listener;
    private final LauncherApps launcher;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, "apps"));
    private int iconPx;
    private volatile int generation;

    private final LauncherApps.Callback callback = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };

    Apps(Context context, Prefs prefs, Listener listener) {
        this.context = context;
        this.prefs = prefs;
        this.listener = listener;
        launcher = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
    }

    void start(int iconPx) {
        if (this.iconPx == iconPx) return;
        boolean first = this.iconPx == 0;
        this.iconPx = iconPx;
        if (first) launcher.registerCallback(callback, main);
        reload();
    }

    void stop() {
        launcher.unregisterCallback(callback);
        generation++;
        worker.shutdownNow();
    }

    /** Reads the app list. Overridden in tests. */
    List<AppItem> query() {
        List<AppItem> out = new ArrayList<>();
        UserManager um = (UserManager) context.getSystemService(Context.USER_SERVICE);
        for (UserHandle user : um.getUserProfiles()) {
            long serial = um.getSerialNumberForUser(user);
            List<LauncherActivityInfo> found;
            try {
                found = launcher.getActivityList(null, user);
            } catch (SecurityException | IllegalStateException e) {
                continue; // A locked or foreign profile. The other apps still count.
            }
            for (LauncherActivityInfo info : found) {
                if (info.getComponentName().getPackageName().equals(context.getPackageName())) continue;
                String label = String.valueOf(info.getLabel()).trim();
                out.add(new AppItem(info.getComponentName(), user, serial, Say.app(context, info.getComponentName(), label), label));
            }
        }
        return out;
    }

    /** Loads the original icon. Overridden in tests. */
    Drawable loadIcon(AppItem app) {
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(app.component);
        LauncherActivityInfo info = launcher.resolveActivity(i, app.user);
        return info == null ? context.getPackageManager().getDefaultActivityIcon() : info.getBadgedIcon(0);
    }

    void reload() {
        final int gen = ++generation;
        final boolean holo = prefs.holoIcons;
        final int px = iconPx;
        final Map<String, AppItem> old = new HashMap<>();
        for (AppItem a : all) old.put(a.key, a);
        worker.execute(() -> {
            List<AppItem> list = query();
            Collections.sort(list, (a, b) -> a.order.compareTo(b.order));
            List<String> keys = prefs.ring();
            if (keys == null && !list.isEmpty()) {
                keys = defaults(list);
                prefs.saveRing(keys);
            }
            final List<String> lines = keys == null ? new ArrayList<>() : keys;
            final List<String> ringKeys = new ArrayList<>();
            for (String l : lines) ringKeys.addAll(Slot.keys(l));
            List<AppItem> order = new ArrayList<>();
            for (AppItem a : list) if (ringKeys.contains(a.key)) order.add(a);
            for (AppItem a : list) if (!ringKeys.contains(a.key)) order.add(a);
            // Keep showing the previous icon until the new one is ready.
            for (AppItem a : list) {
                AppItem o = old.get(a.key);
                if (o != null) a.icon = o.icon;
            }
            main.post(() -> {
                if (gen != generation) return;
                all = list;
                ring.clear();
                Map<String, AppItem> installed = new HashMap<>();
                for (AppItem a : list) installed.put(a.key, a);
                for (String l : lines) {
                    Slot s = Slot.load(l, installed);
                    if (s != null) ring.add(s);
                }
                listener.onAppsChanged();
            });
            for (AppItem a : order) {
                if (gen != generation) return;
                try {
                    a.icon = IconForge.forge(loadIcon(a), px, holo);
                } catch (RuntimeException | OutOfMemoryError e) {
                    continue; // A broken icon must not take the home screen down.
                }
                main.post(listener::onIconReady);
            }
        });
    }

    private List<String> defaults(List<AppItem> list) {
        Intent[] wanted = {
                new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")),
                category(Intent.CATEGORY_APP_GALLERY),
                category(Intent.CATEGORY_APP_CALENDAR),
                category(Intent.CATEGORY_APP_MUSIC),
                category(Intent.CATEGORY_APP_MAPS),
                category(Intent.CATEGORY_APP_EMAIL),
                new Intent(AlarmClock.ACTION_SHOW_ALARMS),
                new Intent(Settings.ACTION_SETTINGS),
        };
        List<String> keys = new ArrayList<>();
        for (Intent i : wanted) {
            AppItem a = handler(i, list);
            if (a != null && !keys.contains(a.key)) keys.add(a.key);
            if (keys.size() == RING_DEFAULT) return keys;
        }
        for (AppItem a : list) {
            if (keys.size() >= RING_DEFAULT) break;
            if (!keys.contains(a.key)) keys.add(a.key);
        }
        return keys;
    }

    /** The app that answers the intent, or null. */
    AppItem handler(Intent i, List<AppItem> list) {
        PackageManager pm = context.getPackageManager();
        ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null) r = pm.resolveActivity(i, 0);
        if (r == null || r.activityInfo == null) return null;
        for (AppItem a : list) if (a.component.getPackageName().equals(r.activityInfo.packageName)) return a;
        return null;
    }

    private static Intent category(String c) {
        return Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c);
    }

    /** Makes the slot a folder with exactly these apps and takes them away from everywhere else on the ring. */
    void fillFolder(Slot folder, List<AppItem> chosen) {
        for (Slot s : new ArrayList<>(ring)) {
            if (s == folder) continue;
            for (AppItem a : chosen) if (s.apps.contains(a)) s.remove(a);
            if (s.apps.isEmpty()) ring.remove(s);
        }
        folder.apps.clear();
        folder.apps.addAll(chosen);
        if (chosen.size() < 2) folder.name = null;
        else if (folder.name == null) folder.name = folderName(chosen);
        if (chosen.isEmpty()) ring.remove(folder);
        else if (!ring.contains(folder)) ring.add(folder);
    }

    void saveRing() {
        List<String> keys = new ArrayList<>();
        for (Slot s : ring) keys.add(s.save());
        prefs.saveRing(keys);
    }

    /** Where on the ring the app is, or null. */
    Slot slotOf(AppItem app) {
        for (Slot s : ring) if (s.apps.contains(app)) return s;
        return null;
    }

    /** A name for a new folder: the category if all apps share one. */
    String folderName(List<AppItem> apps) {
        int shared = ApplicationInfo.CATEGORY_UNDEFINED;
        for (AppItem a : apps) {
            int c;
            try {
                c = context.getPackageManager().getApplicationInfo(a.component.getPackageName(), 0).category;
            } catch (PackageManager.NameNotFoundException e) {
                return "Ordner";
            }
            if (c == ApplicationInfo.CATEGORY_UNDEFINED || shared != ApplicationInfo.CATEGORY_UNDEFINED && c != shared) return "Ordner";
            shared = c;
        }
        CharSequence title = ApplicationInfo.getCategoryTitle(context, shared);
        return title == null ? "Ordner" : title.toString();
    }

    List<AppItem> search(String query) {
        String q = plain(query);
        if (q.isEmpty()) return all;
        List<AppItem> starts = new ArrayList<>(), words = new ArrayList<>(), inside = new ArrayList<>();
        for (AppItem a : all) {
            if (a.plain.startsWith(q)) starts.add(a);
            else if (a.plain.contains(" " + q)) words.add(a);
            else if (a.plain.contains(q) || a.before.contains(q)) inside.add(a);
        }
        starts.addAll(words);
        starts.addAll(inside);
        return starts;
    }

    static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace("ß", "ss").toLowerCase(Locale.ROOT).trim();
    }

    boolean launch(AppItem app, View from, Rect bounds) {
        try {
            ActivityOptions o = ActivityOptions.makeScaleUpAnimation(from, bounds.left, bounds.top, bounds.width(), bounds.height());
            launcher.startMainActivity(app.component, app.user, bounds, o.toBundle());
            return true;
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException e) {
            return false;
        }
    }

    void showInfo(AppItem app) {
        try {
            launcher.startAppDetailsActivity(app.component, app.user, null, null);
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException ignored) {
            // Uninstalled while the menu was open.
        }
    }

    /** App shortcuts. Android only hands them to the current default launcher. */
    List<ShortcutInfo> shortcuts(AppItem app) {
        try {
            if (!launcher.hasShortcutHostPermission()) return Collections.emptyList();
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(app.component.getPackageName());
            q.setActivity(app.component);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            List<ShortcutInfo> l = launcher.getShortcuts(q, app.user);
            return l == null ? Collections.emptyList() : l.subList(0, Math.min(4, l.size()));
        } catch (SecurityException | IllegalStateException e) {
            return Collections.emptyList();
        }
    }

    void startShortcut(ShortcutInfo s) {
        try {
            launcher.startShortcut(s, null, null);
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException ignored) {
            // The app withdrew the shortcut in the meantime.
        }
    }
}
