package io.github.hadewin666.tiefenlicht;

import android.content.Intent;
import android.view.MotionEvent;
import java.util.Random;
import org.junit.*;
import org.robolectric.annotation.Config;

/** Random touching, typing, pausing and resizing on the oldest and newest Android at hand. */
@Config(sdk = {28, 37})
public class MonkeyTest extends LauncherTest {
    @Test public void notebookMonkey() throws Exception { notebook(); act.panel.close(); frame(300); monkey(); }
    @Test public void esperantoMonkey() throws Exception { esperanto(); act.panel.close(); frame(300); monkey(); }
    @Test public void monkey() throws Exception {
        Random r = new Random(7);
        for (int i = 0; i < 100; i++) {
            float x = r.nextFloat() * W, y = r.nextFloat() * H;
            String did = "";
            try {
                switch (r.nextInt(14)) {
                    case 0: did = "back"; act.onBackPressed(); break;
                    case 1: did = "pause"; ctl.pause(); ctl.stop(); frame(50); ctl.restart(); ctl.start(); ctl.resume(); break;
                    case 2: did = "home"; ctl.newIntent(new Intent(Intent.ACTION_MAIN)); break;
                    case 3: did = "type"; act.search.setText(r.nextBoolean() ? "a" : "zzz"); break;
                    case 4: did = "reload"; act.apps.reload(); Thread.sleep(20); break;
                    case 5: did = "tap"; tap(x, y); break;
                    case 6: did = "hold"; down(x, y); frame(450); touch(MotionEvent.ACTION_MOVE, y / 2, x); frame(30); up(y / 2, x); break;
                    case 7: did = "insets"; act.holo.setInsets(63, r.nextBoolean() ? 63 : 900); break;
                    case 8: did = "rail"; act.holo.openArchive(true); frame(500); down(W - 20, y); act.search.setText("a"); frame(20); touch(MotionEvent.ACTION_MOVE, W - 20, x); frame(20); touch(MotionEvent.ACTION_CANCEL, x, y); break;
                    case 9: did = "city"; act.holo.openDeck(true); frame(400); swipe(x, 1200, x, y, 3); break;
                    case 10: did = "folder"; if (act.apps.ring.size() > 2) { act.apps.ring.get(0).name = "F"; act.apps.ring.get(0).apps.add(act.apps.all.get(i % 40)); act.ringChanged(); act.holo.openFolder(act.apps.ring.get(0)); frame(200); } break;
                    default: did = "swipe"; swipe(x, y, r.nextFloat() * W, r.nextFloat() * H, 4);
                }
                frame(60);
            } catch (Throwable t) {
                throw new AssertionError("step " + i + " " + did, t);
            }
        }
    }
}
