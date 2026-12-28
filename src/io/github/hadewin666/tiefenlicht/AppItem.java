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
    /** Lower-case label without accents, used for search. */
    final String plain;
    /** The same for the name the app had before it was translated. */
    final String before;
    /** Sorts the list. */
    final String order;
    volatile Bitmap icon;
    /** Label shortened to the width it is drawn at. */
    String shortLabel;

    AppItem(ComponentName component, UserHandle user, long serial, String label) {
        this(component, user, serial, label, label);
    }

    AppItem(ComponentName component, UserHandle user, long serial, String label, String before) {
        this.component = component;
        this.user = user;
        this.key = component.flattenToShortString() + "#" + serial;
        this.label = label;
        this.plain = Apps.plain(label);
        this.before = Apps.plain(before);
        order = Say.esperanto() ? Say.order(label) : plain;
    }

    char section() {
        char own = Say.ownLetter(label);
        if (own != 0) return own;
        char c = plain.isEmpty() ? '#' : Character.toUpperCase(plain.charAt(0));
        return c >= 'A' && c <= 'Z' ? c : '#';
    }
}
