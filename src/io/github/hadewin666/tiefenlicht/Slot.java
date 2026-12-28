package io.github.hadewin666.tiefenlicht;

import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** One place on the ring: a single app or a folder. */
class Slot extends Touchable {
    static final int FOLDER_MAX = 12;
    private static final String FOLDER = "folder";

    /** Folder name, or null for a single app. */
    String name;
    final List<AppItem> apps = new ArrayList<>();

    Slot(AppItem app) {
        apps.add(app);
    }

    private Slot() {}

    boolean isFolder() {
        return name != null;
    }

    String label() {
        return name != null ? Say.of(name) : apps.get(0).label;
    }

    boolean fits(Slot other) {
        return apps.size() + other.apps.size() <= FOLDER_MAX;
    }

    /** A folder with one app left becomes that app again. */
    void remove(AppItem app) {
        apps.remove(app);
        if (apps.size() == 1) name = null;
    }

    /** One line per slot: an app key, or "folder", the name and the keys separated by tabs. */
    String save() {
        if (!isFolder()) return apps.get(0).key;
        List<String> parts = new ArrayList<>();
        parts.add(FOLDER);
        parts.add(name.replaceAll("[\\t\\n]", " "));
        for (AppItem a : apps) parts.add(a.key);
        return TextUtils.join("\t", parts);
    }

    /** Keys of the apps in a saved line. */
    static List<String> keys(String line) {
        List<String> p = Arrays.asList(line.split("\t"));
        return p.size() > 1 ? p.subList(2, p.size()) : p;
    }

    /** Returns null if none of the apps is installed any more. */
    static Slot load(String line, Map<String, AppItem> installed) {
        Slot s = new Slot();
        for (String k : keys(line)) {
            AppItem a = installed.get(k);
            if (a != null) s.apps.add(a);
        }
        if (s.apps.size() > 1) s.name = line.split("\t")[1];
        return s.apps.isEmpty() ? null : s;
    }
}
