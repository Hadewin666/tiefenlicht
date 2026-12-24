package io.github.hadewin666.tiefenlicht;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

/** One launchable activity. */
class AppItem extends Touchable {
    final ComponentName component;
    final UserHandle user;
    final String key;
    final String label;
    /** Lower-case label without accents, used for sorting and search. */
    final String plain;
    volatile Bitmap icon;
    /** Label shortened to the width it is drawn at. */
    String shortLabel;

    AppItem(ComponentName component, UserHandle user, long serial, String label) {
        this.component = component;
        this.user = user;
        this.key = component.flattenToShortString() + "#" + serial;
        this.label = label;
        this.plain = Apps.plain(label);
    }

    char section() {
        char c = plain.isEmpty() ? '#' : Character.toUpperCase(plain.charAt(0));
        return c >= 'A' && c <= 'Z' ? c : '#';
    }
}
