package io.github.hadewin666.tiefenlicht;

import android.graphics.*;
import android.view.MotionEvent;
import java.io.*;
import org.junit.Test;

/** Films a short tour through the launcher, frame by frame. */
public class DemoFilm extends LauncherTest {
    int n; long next; float fx, fy; boolean finger; float t;
    final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Bitmap small = Bitmap.createBitmap(720, 1560, Bitmap.Config.ARGB_8888);
    void roll(int frames) throws Exception {
        for (int i = 0; i < frames; i++) {
            t += 1 / 30f;
            act.holo.setTilt((float) Math.sin(t * 1.3) * .7f, (float) Math.sin(t * .9) * .5f);
            // Keep to an even 30 frames per second of launcher time.
            if (next == 0) next = android.os.SystemClock.uptimeMillis();
            next += 33;
            frame((int) (next - android.os.SystemClock.uptimeMillis()));
            Canvas c = new Canvas(small);
            c.scale(720 / W, 1560 / H);
            root.draw(c);
            if (finger) { dot.setColor(0x55FFFFFF); c.drawCircle(fx, fy, 46, dot); }
            try (OutputStream o = new FileOutputStream(new File(OUT, String.format("film/%04d.jpg", n++)))) { small.compress(Bitmap.CompressFormat.JPEG, 93, o); }
        }
    }
    void press(float x, float y) { fx = x; fy = y; finger = true; down(x, y); }
    void go(float x, float y, int frames) throws Exception {
        float x0 = fx, y0 = fy;
        for (int i = 1; i <= frames; i++) { fx = x0 + (x - x0) * i / frames; fy = y0 + (y - y0) * i / frames; touch(MotionEvent.ACTION_MOVE, fx, fy); roll(1); }
    }
    void lift() { up(fx, fy); finger = false; }
    @Test public void film() throws Exception {
        new File(OUT, "film").mkdirs();
        fillStrip();
        act.controls.set(0, .3f); act.controls.set(1, .6f); act.controls.set(2, .8f); act.controls.set(3, .7f);
        act.holo.resume(true); roll(48);
        // City to towers
        press(W / 2 + 30, 1010); roll(4); lift(); roll(34);
        float x = W / 2 - 1.5f * W * .235f;
        press(x, 1330); go(x, 960, 16); roll(4); go(x, 1130, 10); lift(); roll(10);
        press(W / 2, 1720); roll(3); lift(); roll(34);
        // Folder
        float[] a = at("Telefon"), b = at("Nachrichten");
        press(a[0], a[1]); roll(14); go(b[0], b[1], 14); roll(8); lift(); roll(22);
        Slot f = act.apps.ring.get(0);
        for (int i = 20; i < 24; i++) f.apps.add(act.apps.all.get(i));
        act.ringChanged(); roll(10);
        float[] p = at(f.label()); press(p[0], p[1]); roll(4); lift(); roll(34);
        act.onBackPressed(); roll(20);
        press(800, 1450); go(330, 1430, 9); lift(); roll(36);
    }
}
