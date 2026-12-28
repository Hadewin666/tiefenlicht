package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Everything the launcher remembers. */
class Prefs {
    static final int MOTION_FULL = 0, MOTION_SAVE = 1, MOTION_OFF = 2;
    /** The looks: city of light, black notebook or Esperanto flag. */
    static final int HOLO = 0, BOOK = 1, STAR = 2;

    private final SharedPreferences sp;
    boolean holoIcons, tilt, haptics, strip, weather;
    int motion, motif, style;
    /** One of Tint.NAMES for each of Tint.PART_NAMES. */
    final int[] colours = new int[Tint.PARTS];

    Prefs(Context c) {
        sp = c.getSharedPreferences("tiefenlicht", Context.MODE_PRIVATE);
        holoIcons = sp.getBoolean("holoIcons", true);
        tilt = sp.getBoolean("tilt", true);
        haptics = sp.getBoolean("haptics", true);
        strip = sp.getBoolean("strip", true);
        weather = sp.getBoolean("weather", true);
        // Version 0.5 had one colour for everything but the ring.
        int one = sp.getInt("accent", Tint.SEA);
        for (int i = 0; i < Tint.PARTS; i++) colours[i] = sp.getInt("colour" + i, i == Tint.RING ? Tint.COPPER : one);
        motif = sp.getInt("motif", City.ATLANTIS);
        style = sp.getInt("style", HOLO);
        motion = sp.getInt("motion", MOTION_FULL);
    }

    void save() {
        SharedPreferences.Editor e = sp.edit();
        for (int i = 0; i < Tint.PARTS; i++) e.putInt("colour" + i, colours[i]);
        e.putBoolean("holoIcons", holoIcons).putBoolean("tilt", tilt)
                .putBoolean("haptics", haptics).putBoolean("strip", strip).putBoolean("weather", weather).putInt("motion", motion)
                .putInt("motif", motif).putInt("style", style).apply();
    }

    /** Saved lines of the ring, see Slot, or null before the first start. */
    List<String> ring() {
        String s = sp.getString("ring", null);
        if (s == null) return null;
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split("\n")));
    }

    /** Saved keys, see Keys, or null before the first start with keys. */
    List<String> keys() {
        String s = sp.getString("keys", null);
        return s == null ? null : Arrays.asList(s.split("\n"));
    }

    void saveKeys(List<String> keys) {
        sp.edit().putString("keys", TextUtils.join("\n", keys)).apply();
    }

    void saveRing(List<String> keys) {
        sp.edit().putString("ring", TextUtils.join("\n", keys)).apply();
    }
}
