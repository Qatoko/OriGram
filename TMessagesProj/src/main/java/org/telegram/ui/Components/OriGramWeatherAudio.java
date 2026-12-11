package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MediaController;

import java.util.ArrayList;
import java.util.Random;

/** Main-thread weather audio. A single loop and at most four transient players.
 * Missing optional assets fail quietly; effects never intercept gestures or request audio focus. */
public final class OriGramWeatherAudio {
    private static final String DIR = "origram/";
    private static final String RAIN = "weather_audio_rain", WATER = "weather_audio_water",
            SNOW = "weather_audio_snow", THUNDER = "weather_audio_thunder";
    private static final String[] NEAR = {"near_breadmanelex", "near_loganzsound", "near_littlerainyseasons"};
    private static final String[] FAR = {"distant_lilmati", "distant_timgormly", "distant_vialgames", "distant_vonz", "distant_csengeri"};
    private static final String[] SPLASH = {"water_splash_qubodup", "water_splash_freqman"};
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Random random = new Random();
    private static final ArrayList<Clip> active = new ArrayList<>();
    private static final java.util.HashSet<String> missing = new java.util.HashSet<>();
    private static final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private static Clip rain;
    private static final String HAPTIC_THUNDER = "weather_haptic_thunder", HAPTIC_WATER = "weather_haptic_water", HAPTIC_SNOW = "weather_haptic_snow";
    private static Runnable thunder;
    private static float targetRain, rainGain;
    private static long lastRain, lastTap, lastSplash, lastSnow;
    private static boolean tickPosted;
    private static SharedPreferences settings;
    private static int volume = -1;

    private OriGramWeatherAudio() {}
    private static SharedPreferences prefs() {
        if (settings == null) settings = ApplicationLoader.applicationContext.getSharedPreferences("origram_weather_audio", 0);
        return settings;
    }
    public static boolean getOption(String key) { return prefs().getBoolean(key, false); }
    public static void setOption(String key, boolean value) {
        prefs().edit().putBoolean(key, value).apply();
        if (!value) {
            if (HAPTIC_THUNDER.equals(key)) OriGramWeatherHaptics.cancelThunder();
            if (THUNDER.equals(key)) cancelThunder();
            if (RAIN.equals(key)) targetRain = 0f;
            for (int i = active.size() - 1; i >= 0; i--) {
                Clip c = active.get(i);
                if (c.key.equals(key)) release(c);
            }
        }
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getVolume() {
        if (volume < 0) volume = Math.max(0, Math.min(100, prefs().getInt("volume", 60)));
        return volume;
    }
    public static void setVolume(int value) {
        volume = Math.max(0, Math.min(100, value));
        prefs().edit().putInt("volume", volume).apply();
        if (rain != null) gain(rain, rainGain);
        for (Clip c : active) gain(c, c.power);
    }
    private static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    private static boolean allowed() {
        if (ApplicationLoader.mainInterfacePaused || getVolume() == 0) return false;
        MediaController media = MediaController.getInstance();
        if (media.isRecordingAudio() || (media.getPlayingMessageObject() != null && !media.isMessagePaused())) return false;
        AudioManager manager = (AudioManager) ApplicationLoader.applicationContext.getSystemService(Context.AUDIO_SERVICE);
        return manager == null || manager.getMode() == AudioManager.MODE_NORMAL;
    }
    private static final class Clip {
        final MediaPlayer player = new MediaPlayer();
        final String key;
        final String file;
        final float power, pan;
        boolean ready, released;
        Clip(String file, String key, float power, float pan) { this.file = file; this.key = key; this.power = power; this.pan = clamp(pan); }
    }
    private static void gain(Clip c, float power) {
        if (c.released) return;
        float g = clamp(power) * getVolume() / 100f;
        try {
            c.player.setVolume(g * Math.min(1f, 2f * (1f - c.pan)), g * Math.min(1f, 2f * c.pan));
        } catch (RuntimeException ignored) {}
    }
    private static void release(Clip c) {
        if (c == null || c.released) return;
        c.released = true;
        active.remove(c);
        if (c == rain) { rain = null; rainGain = 0f; }
        try { c.player.release(); } catch (RuntimeException ignored) {}
    }
    private static Clip create(String file, String key, float power, float pan, boolean loop) {
        if (missing.contains(file)) return null;
        Clip c = null;
        try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getAssets().openFd(DIR + file + ".ogg")) {
            c = new Clip(file, key, power, pan);
            final Clip clip = c;
            c.player.setAudioAttributes(attributes);
            c.player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            c.player.setLooping(loop);
            c.player.setOnPreparedListener(p -> {
                if (clip.released) return;
                if (!allowed() || !getOption(clip.key) || (loop && targetRain <= 0f)) { release(clip); return; }
                clip.ready = true;
                gain(clip, loop ? rainGain : clip.power);
                try { p.start(); } catch (RuntimeException e) { release(clip); }
            });
            c.player.setOnCompletionListener(p -> release(clip));
            c.player.setOnErrorListener((p, what, extra) -> { missing.add(file); release(clip); return true; });
            c.player.prepareAsync();
            return c;
        } catch (Exception e) {
            missing.add(file);
            release(c);
            return null;
        }
    }
    private static void play(String file, String key, float power, float pan) {
        if (!getOption(key) || !allowed() || active.size() >= 4) return;
        Clip c = create(file, key, power, pan, false);
        if (c != null) { active.add(c); ensureTick(); }
    }
    private static String numbered(String prefix, int count) {
        int n = 1 + random.nextInt(count);
        return prefix + (n < 10 ? "0" : "") + n;
    }
    public static void tap(float pan, float force) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.waterTouch(force, false);
        if (!getOption(WATER)) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastTap < 120) return;
        lastTap = now;
        play(numbered("water_tap_vibe_crc_", 10), WATER, .25f + clamp(force) * .35f, pan);
    }
    public static void drag(float pan, float force) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.waterTouch(force, true);
        if (!getOption(WATER)) return;
        // A continuous gesture may make many visual ripples, but only one
        // small splash sample may play at a time during a drag.
        for (Clip c : active) if (c.file.startsWith("water_tap_vibe_crc_")) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastTap < 320L) return;
        lastTap = now;
        play(numbered("water_tap_vibe_crc_", 10), WATER, .16f + .24f * clamp(force), pan);
    }
    public static void splash(float force, float pan) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.splash(force);
        if (!getOption(WATER)) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastSplash < 450) return;
        lastSplash = now;
        play(SPLASH[random.nextInt(SPLASH.length)], WATER, .25f + .55f * clamp(force), pan);
    }
    public static void snow(float force) {
        if (getOption(HAPTIC_SNOW)) OriGramWeatherHaptics.snow(force);
        if (!getOption(SNOW)) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastSnow < 450) return;
        lastSnow = now;
        play(numbered("snow_fall_nox_sound_", 6), SNOW, .25f + clamp(force) * .65f, .5f);
    }
    public static void thunder(boolean near, float pan, float strength) {
        final long delay = near ? 150 + random.nextInt(650) : 1800 + random.nextInt(3700);
        if (getOption(HAPTIC_THUNDER)) OriGramWeatherHaptics.thunder(near, strength, delay);
        if (!getOption(THUNDER) || !allowed()) return;
        cancelThunder();
        final String[] files = near ? NEAR : FAR;
        final String file = files[random.nextInt(files.length)];
        thunder = () -> {
            thunder = null;
            if (OriGramStormEngine.enabled())
                play(file, THUNDER, (near ? .85f : .45f) * clamp(strength), pan);
        };
        handler.postDelayed(thunder, delay);
        ensureTick();
    }
    static void cancelThunder() {
        if (thunder != null) handler.removeCallbacks(thunder);
        thunder = null;
    }
    public static void rain(float strength) {
        if (!getOption(RAIN) && rain == null) return;
        lastRain = SystemClock.uptimeMillis();
        targetRain = getOption(RAIN) ? clamp(strength * .42f) : 0f;
        if (targetRain > 0f && allowed() && rain == null && !missing.contains("rain_loop_snoopy20111")) {
            rainGain = 0f;
            rain = create("rain_loop_snoopy20111", RAIN, 1f, .5f, true);
        }
        if (rain != null) ensureTick();
    }
    private static void ensureTick() {
        if (!tickPosted) { tickPosted = true; handler.postDelayed(TICK, 100L); }
    }
    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            tickPosted = false;
            if (!allowed()) { pause(); return; }
            if (SystemClock.uptimeMillis() - lastRain > 500L) targetRain = 0f;
            if (rain != null) {
                rainGain += Math.max(-.1f, Math.min(.1f, targetRain - rainGain));
                gain(rain, rainGain);
                if (targetRain <= 0f && rainGain <= .001f) release(rain);
            }
            if (rain != null || !active.isEmpty() || thunder != null) ensureTick();
        }
    };
    public static void pause() {
        cancelThunder();
        handler.removeCallbacks(TICK);
        tickPosted = false;
        targetRain = 0f;
        release(rain);
        while (!active.isEmpty()) release(active.get(active.size() - 1));
    }
}
