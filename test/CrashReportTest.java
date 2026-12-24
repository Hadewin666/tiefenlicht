package io.github.hadewin666.tiefenlicht;

import static org.junit.Assert.*;

import android.app.Activity;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 37)
public class CrashReportTest {
    @Test public void crashIsShownOnceAtNextStart() {
        Activity app = Robolectric.buildActivity(Activity.class).setup().get();
        CrashReport.install(app);
        Thread.getDefaultUncaughtExceptionHandler().uncaughtException(Thread.currentThread(), new IllegalStateException("boom"));
        assertTrue(CrashReport.read(app).contains("boom"));
        ActivityController<HomeActivity> c = Robolectric.buildActivity(HomeActivity.class).setup();
        assertNull("report first, launcher later", c.get().holo);
        assertFalse(new File(app.getFilesDir(), "crash.txt").exists());
        c.pause().stop().restart().start().resume();
        c.get().onBackPressed();
        c.pause().stop().destroy();
        assertNotNull(Robolectric.buildActivity(HomeActivity.class).setup().get().holo);
    }
}
