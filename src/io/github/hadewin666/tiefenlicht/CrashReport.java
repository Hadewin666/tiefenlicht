package io.github.hadewin666.tiefenlicht;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Keeps the reason of a crash on the phone and shows it at the next start, before anything that
 * could crash again is loaded. Nothing leaves the phone unless the user shares it.
 */
final class CrashReport {
    private static boolean installed;

    private CrashReport() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "crash.txt");
    }

    static void install(Context c) {
        if (installed) return;
        installed = true;
        Context app = c.getApplicationContext();
        Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try (PrintWriter w = new PrintWriter(file(app), "UTF-8")) {
                w.println("Tiefenlicht " + app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName
                        + ", " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + t.getName());
                e.printStackTrace(w);
            } catch (Exception ignored) {
                // Without a report the crash itself still has to be handled.
            }
            if (next != null) next.uncaughtException(t, e);
        });
    }

    static String read(Context c) {
        try {
            File f = file(c);
            return f.exists() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    static void show(Activity a, String report, Runnable go) {
        file(a).delete();
        int p = Math.round(24 * a.getResources().getDisplayMetrics().density);
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(p, p * 3, p, p * 3);
        TextView title = new TextView(a);
        title.setText("Tiefenlicht ist abgestürzt. Mit dem Bericht lässt sich der Fehler finden.");
        title.setTextSize(18);
        l.addView(title);
        Button start = new Button(a), share = new Button(a);
        share.setText("Bericht teilen");
        share.setOnClickListener(v -> a.startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), null)));
        start.setText("Launcher starten");
        start.setOnClickListener(v -> go.run());
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(share);
        row.addView(start);
        l.addView(row);
        TextView text = new TextView(a);
        text.setText(report);
        text.setTextSize(11);
        text.setTextIsSelectable(true);
        ScrollView s = new ScrollView(a);
        s.addView(text);
        l.addView(s);
        a.setContentView(l);
    }
}
