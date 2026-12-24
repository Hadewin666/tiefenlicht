package io.github.hadewin666.tiefenlicht;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** The values behind the four towers, and the torch. Volumes need no permission, brightness does. */
class Controls {
    static final int COUNT = 4, BRIGHTNESS = 3;
    static final String[] NAMES = {"Medien", "Klingeln", "Wecker", "Helligkeit"};
    private static final int[] STREAMS = {AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING, AudioManager.STREAM_ALARM};

    /** 0..1 each, as last read. */
    final float[] level = new float[COUNT];
    boolean torch;
    final boolean hasTorch;

    private final Context context;
    private final AudioManager audio;
    private final CameraManager cameras;
    private final Runnable changed;
    private String torchId;
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) {
            if (!id.equals(torchId)) return;
            torch = on;
            changed.run();
        }
    };

    Controls(Context c, Runnable changed) {
        context = c;
        this.changed = changed;
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        cameras = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
        hasTorch = cameras != null && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);
    }

    void start() {
        refresh();
        if (hasTorch) cameras.registerTorchCallback(torchCallback, new Handler(Looper.getMainLooper()));
    }

    void stop() {
        if (hasTorch) cameras.unregisterTorchCallback(torchCallback);
    }

    void refresh() {
        for (int i = 0; i < STREAMS.length; i++) {
            int lo = min(i), hi = audio.getStreamMaxVolume(STREAMS[i]);
            level[i] = hi > lo ? Math.max(0, (audio.getStreamVolume(STREAMS[i]) - lo) / (float) (hi - lo)) : 0;
        }
        // The eye sees brightness roughly as a power curve, so the tower does, too.
        int b = Settings.System.getInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
        level[BRIGHTNESS] = (float) Math.pow(Math.max(0, Math.min(1, (b - 1) / 254f)), 1 / 2.2);
    }

    private int min(int i) {
        return Build.VERSION.SDK_INT >= 28 ? audio.getStreamMinVolume(STREAMS[i]) : 0;
    }

    boolean allowed(int i) {
        return i != BRIGHTNESS || Settings.System.canWrite(context);
    }

    /** Returns true if the value moved on by at least one step. */
    boolean set(int i, float v) {
        if (!allowed(i)) return false;
        v = Math.max(0, Math.min(1, v));
        float before = level[i];
        try {
            if (i == BRIGHTNESS) {
                Settings.System.putInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 1 + (int) Math.round(254 * Math.pow(v, 2.2)));
                level[i] = v;
                return Math.round(before * 20) != Math.round(v * 20);
            }
            int lo = min(i), hi = audio.getStreamMaxVolume(STREAMS[i]), to = Math.round(lo + v * (hi - lo));
            if (to == audio.getStreamVolume(STREAMS[i])) return false;
            audio.setStreamVolume(STREAMS[i], to, 0);
            level[i] = hi > lo ? (to - lo) / (float) (hi - lo) : 0;
            return level[i] != before;
        } catch (SecurityException | IllegalArgumentException e) {
            return false; // Do not disturb may lock the ringer.
        }
    }

    void toggleTorch() {
        if (!hasTorch) return;
        try {
            if (torchId == null) {
                for (String id : cameras.getCameraIdList()) {
                    if (Boolean.TRUE.equals(cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                        torchId = id;
                        break;
                    }
                }
            }
            if (torchId != null) cameras.setTorchMode(torchId, !torch);
        } catch (CameraAccessException | IllegalArgumentException | SecurityException e) {
            // Another app is using the camera right now.
        }
    }
}
