package io.github.hadewin666.tiefenlicht;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The five keys at the bottom. Each one holds a function or an app. */
class Keys {
    static final int COUNT = 5;
    static final String SEARCH = "f:search", APPS = "f:apps", SETTINGS = "f:settings", DECK = "f:deck", TORCH = "f:torch",
            WIFI = "f:wifi", BLUETOOTH = "f:bluetooth", SHADE = "f:shade", NOTHING = "f:nothing";
    /** Functions in the order they are offered. */
    static final String[] FUNCTIONS = {SEARCH, APPS, SETTINGS, DECK, TORCH, WIFI, BLUETOOTH, SHADE};

    private final String[] saved = {SEARCH, NOTHING, APPS, NOTHING, SETTINGS};
    private final AppItem[] apps = new AppItem[COUNT];

    /** Matches the saved keys with the installed apps. */
    void load(List<String> values, List<AppItem> installed) {
        for (int i = 0; i < COUNT; i++) {
            saved[i] = i < values.size() ? values.get(i) : NOTHING;
            apps[i] = null;
            for (AppItem a : installed) if (a.key.equals(saved[i])) apps[i] = a;
        }
    }

    void set(int i, String function) {
        saved[i] = function;
        apps[i] = null;
    }

    void set(int i, AppItem app) {
        saved[i] = app.key;
        apps[i] = app;
    }

    List<String> save() {
        List<String> l = new ArrayList<>();
        Collections.addAll(l, saved);
        return l;
    }

    AppItem app(int i) {
        return apps[i];
    }

    /** The function of the key. An app that is gone leaves an empty key. */
    String function(int i) {
        return saved[i].startsWith("f:") ? saved[i] : NOTHING;
    }

    String label(int i) {
        return apps[i] != null ? apps[i].label : name(function(i));
    }

    static String name(String function) {
        switch (function) {
            case SEARCH: return "Suchen";
            case APPS: return "Alle Apps";
            case SETTINGS: return "Anpassen";
            case DECK: return "Türme";
            case TORCH: return "Licht";
            case WIFI: return "WLAN";
            case BLUETOOTH: return "Bluetooth";
            case SHADE: return "Mitteilungen";
            default: return "Belegen";
        }
    }
}
