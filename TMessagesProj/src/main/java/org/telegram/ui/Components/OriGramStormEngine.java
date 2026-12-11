package org.telegram.ui.Components;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.util.Random;

/** Opt-in, bounded, shared storm timeline. No touch interception or independent animation loop. */
public final class OriGramStormEngine {
    private static final String[] KEYS = {"enabled", "bolts", "ambient", "media_viewer"};
    private static final boolean[] options = {false, true, true, true};
    private static final Random random = new Random();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path();
    private static final float[] xs = new float[9], ys = new float[9];
    private static boolean loaded, visibleBolt;
    private static int frequency = 1, brightness = 40;
    private static long nextStrike, strikeStart, lastDraw;
    private static float strength, branchDirection;
    private static final long DURATION = 650L;

    private OriGramStormEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_storm", 0);
    }

    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) options[i] = p.getBoolean(KEYS[i], options[i]);
        frequency = Math.max(0, Math.min(2, p.getInt("frequency", 1)));
        brightness = Math.max(0, Math.min(100, p.getInt("brightness", 40)));
        loaded = true;
    }

    public static boolean enabled() { return getOption(0); }
    public static boolean getOption(int option) { load(); return options[option]; }
    public static void setOption(int option, boolean enabled) {
        load();
        if (options[option] == enabled) return;
        options[option] = enabled;
        prefs().edit().putBoolean(KEYS[option], enabled).apply();
        if (option == 0) pause();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getFrequency() { load(); return frequency; }
    public static void setFrequency(int value) {
        load();
        value = Math.max(0, Math.min(2, value));
        if (frequency == value) return;
        frequency = value;
        prefs().edit().putInt("frequency", value).apply();
        nextStrike = SystemClock.uptimeMillis() + interval();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getBrightness() { load(); return brightness; }
    public static void setBrightness(int value) {
        load();
        value = Math.max(0, Math.min(100, value));
        if (brightness == value) return;
        brightness = value;
        prefs().edit().putInt("brightness", value).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
    }

    private static long interval() {
        return frequency == 0 ? 15000 + random.nextInt(16001)
                : frequency == 2 ? 5000 + random.nextInt(5001)
                : 8500 + random.nextInt(10001);
    }

    static void pause() {
        nextStrike = strikeStart = lastDraw = 0L;
        OriGramWeatherAudio.cancelThunder();
        OriGramWeatherHaptics.cancelThunder();
    }

    static boolean needsFrame(long now) {
        return enabled() && brightness > 0 && (nextStrike == 0L || now >= nextStrike
                || (strikeStart != 0L && now - strikeStart <= DURATION + 100L));
    }

    private static void startStrike(long now) {
        strikeStart = now;
        nextStrike = now + interval();
        strength = .55f + random.nextFloat() * .45f;
        visibleBolt = random.nextFloat() < .38f;
        xs[0] = .2f + random.nextFloat() * .6f;
        ys[0] = -.02f;
        float length = .32f + random.nextFloat() * .36f;
        for (int i = 1; i < xs.length; i++) {
            xs[i] = Math.max(.08f, Math.min(.92f, xs[i - 1] + (random.nextFloat() - .5f) * .19f));
            ys[i] = ys[0] + length * i / (xs.length - 1);
        }
        branchDirection = random.nextBoolean() ? 1f : -1f;
        OriGramWeatherAudio.thunder(visibleBolt, xs[xs.length - 1], strength);
    }

    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!enabled() || bottom <= top || host.getWidth() <= 0 || host.getHeight() <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (lastDraw == 0L || now - lastDraw > 1000L) {
            strikeStart = 0L;
            nextStrike = now + 2500L + random.nextInt(2001);
        }
        lastDraw = now;
        if (brightness > 0 && now >= nextStrike) startStrike(now);
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        paint.setStyle(Paint.Style.FILL);
        if (options[2]) {
            paint.setColor(0x16071932);
            canvas.drawRect(0, top, host.getWidth(), bottom, paint);
        }
        long age = now - strikeStart;
        if (brightness > 0 && strikeStart != 0L && age >= 0L && age < DURATION) {
            // A single smooth rise/fade, not a strobe or repeated full-white flash.
            float t = age / (float) DURATION;
            float pulse = (float) Math.pow(Math.sin(Math.PI * t), 2);
            float light = pulse * strength * brightness / 100f;
            paint.setColor(0xffc5dfff);
            paint.setAlpha(Math.round(54f * light));
            canvas.drawRect(0, top, host.getWidth(), bottom, paint);
            if (options[1] && visibleBolt) drawBolt(canvas, host.getWidth(), host.getHeight(), light);
        }
        canvas.restoreToCount(save);
    }

    private static void drawBolt(Canvas canvas, int width, int height, float light) {
        path.rewind();
        path.moveTo(xs[0] * width, ys[0] * height);
        for (int i = 1; i < xs.length; i++) path.lineTo(xs[i] * width, ys[i] * height);
        for (int i = 2; i <= 4; i += 2) {
            float x = xs[i], y = ys[i], direction = i == 2 ? branchDirection : -branchDirection;
            path.moveTo(x * width, y * height);
            path.lineTo((x + direction * .07f) * width, (y + .055f) * height);
            path.lineTo((x + direction * .045f) * width, (y + .11f) * height);
            path.lineTo((x + direction * .13f) * width, (y + .17f) * height);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(0xff8ebcff);
        paint.setAlpha(Math.round(65f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(7));
        canvas.drawPath(path, paint);
        paint.setColor(0xffe6f4ff);
        paint.setAlpha(Math.round(215f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(1.5f));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
