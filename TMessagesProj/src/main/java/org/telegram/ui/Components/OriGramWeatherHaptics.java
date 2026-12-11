package org.telegram.ui.Components;

import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

import org.telegram.messenger.ApplicationLoader;

/** Optional weather haptics. Independent of audio volume and player lifecycle.
 * All calls are on the UI thread, bounded and never repeat indefinitely. */
final class OriGramWeatherHaptics {
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Runnable pendingThunder;
    private static long lastTouch, lastSplash, lastSnow, lastIce, lastLeaf, busyUntil;
    private static int busyPriority;

    private OriGramWeatherHaptics() {}

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static int amplitude(float value, float force) {
        return Math.max(1, Math.min(255, Math.round(value * (.35f + .65f * clamp(force)))));
    }

    @SuppressWarnings("deprecation")
    private static void pulse(long[] times, int[] amplitudes, long[] legacy, int priority) {
        if (ApplicationLoader.mainInterfacePaused) return;
        long now = SystemClock.uptimeMillis();
        if (now < busyUntil && priority <= busyPriority) return;
        Context context = ApplicationLoader.applicationContext;
        if (context == null) return;
        try {
            if (Settings.System.getInt(context.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
            AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audio != null && audio.getMode() != AudioManager.MODE_NORMAL) return;
            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            long duration = 0L;
            if (Build.VERSION.SDK_INT >= 26 && vibrator.hasAmplitudeControl()) {
                vibrator.vibrate(VibrationEffect.createWaveform(times, amplitudes, -1));
                for (long time : times) duration += time;
            } else {
                // Shorter on/off pulses for motors without amplitude control.
                if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(legacy, -1));
                else vibrator.vibrate(legacy, -1);
                for (long time : legacy) duration += time;
            }
            busyUntil = now + duration;
            busyPriority = priority;
        } catch (RuntimeException ignored) {
            // Unsupported or restricted vibration must not affect weather drawing.
        }
    }

    static void waterTouch(float force, boolean drag) {
        long now = SystemClock.uptimeMillis();
        if (now - lastTouch < (drag ? 320L : 120L)) return;
        lastTouch = now;
        pulse(new long[]{drag ? 9L : 15L},
                new int[]{amplitude(drag ? 34f : 65f, force)},
                new long[]{0L, drag ? 6L : 10L}, 1);
    }

    static void splash(float force) {
        long now = SystemClock.uptimeMillis();
        if (now - lastSplash < 450L) return;
        lastSplash = now;
        pulse(new long[]{24L, 15L, 42L, 22L},
                new int[]{amplitude(110f, force), 0, amplitude(70f, force), amplitude(30f, force)},
                new long[]{0L, 20L, 18L, 22L}, 3);
    }

    static void snow(float force) {
        long now = SystemClock.uptimeMillis();
        if (now - lastSnow < 450L) return;
        lastSnow = now;
        pulse(new long[]{12L, 18L, 17L, 25L, 10L},
                new int[]{amplitude(65f, force), 0, amplitude(48f, force), 0, amplitude(25f, force)},
                new long[]{0L, 10L, 25L, 12L}, 2);
    }

    static void fog(float force) {
        pulse(new long[]{12L, 15L, 26L}, new int[]{amplitude(65f,force),0,amplitude(35f,force)}, new long[]{0L,12L,15L,20L}, 2);
    }

    static void ice(float force) {
        long now = SystemClock.uptimeMillis();
        if (now - lastIce < 85L) return;
        lastIce = now;
        pulse(new long[]{9L, 10L, 19L, 12L}, new int[]{amplitude(155f,force),0,amplitude(95f,force),amplitude(40f,force)},
                new long[]{0L,8L,10L,15L},3);
    }

    static void leaves(float force, boolean shake) {
        long now = SystemClock.uptimeMillis();
        if (now - lastLeaf < (shake ? 260L : 100L)) return;
        lastLeaf = now;
        if (shake) pulse(new long[]{12L,16L,20L,14L,10L},
                new int[]{amplitude(62f,force),0,amplitude(50f,force),0,amplitude(30f,force)},
                new long[]{0L,8L,16L,12L},2);
        else pulse(new long[]{12L},new int[]{amplitude(43f,force)},new long[]{0L,7L},1);
    }

    static void thunder(boolean near, float strength, long delay) {
        cancelThunder();
        pendingThunder = () -> {
            pendingThunder = null;
            if (!OriGramStormEngine.enabled() || !OriGramWeatherAudio.getOption("weather_haptic_thunder")) return;
            if (near) {
                pulse(new long[]{28L, 55L, 45L, 25L, 65L, 65L},
                        new int[]{amplitude(125f, strength), amplitude(205f, strength),
                                amplitude(140f, strength), 0, amplitude(88f, strength), amplitude(42f, strength)},
                        new long[]{0L, 65L, 30L, 45L, 35L, 22L}, 4);
            } else {
                pulse(new long[]{35L, 65L, 65L, 55L},
                        new int[]{amplitude(38f, strength), amplitude(70f, strength),
                                amplitude(47f, strength), amplitude(24f, strength)},
                        new long[]{0L, 24L, 35L, 14L}, 4);
            }
        };
        if (delay <= 0L) pendingThunder.run();
        else handler.postDelayed(pendingThunder, delay);
    }

    static void cancelThunder() {
        if (pendingThunder != null) handler.removeCallbacks(pendingThunder);
        pendingThunder = null;
    }
}
