package org.telegram.ui.Components;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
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
    private static final float[] xs = new float[19], ys = new float[19];
    private static final float[][] bx = new float[5][6], by = new float[5][6];
    private static final int[] branchSize = new int[5];
    private static int points, branches, gradientW, gradientH;
    private static RadialGradient illumination;
    private static final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static float lightX, lightY;
    private static boolean loaded, visibleBolt;
    private static int frequency = 1, brightness = 40;
    private static long nextStrike, strikeStart, lastDraw;
    private static long cycleStart, cycleDuration;
    private static final int DYNAMIC = 3;
    private static float strength;
    private static final long DURATION = 650L;

    private OriGramStormEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_storm", 0);
    }

    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) options[i] = p.getBoolean(KEYS[i], options[i]);
        frequency = Math.max(0, Math.min(DYNAMIC, p.getInt("frequency", 1)));
        brightness = Math.max(0, Math.min(100, p.getInt("brightness", 40)));
        loaded = true;
    }

    public static boolean enabled() { return getOption(0); }
    static float leafWind(long now) { return enabled() ? stormIntensity(now) : 0f; }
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
        value = Math.max(0, Math.min(DYNAMIC, value));
        if (frequency == value) return;
        frequency = value;
        prefs().edit().putInt("frequency", value).apply();
        long now = SystemClock.uptimeMillis();
        cycleStart = 0L;
        nextStrike = now + interval(now);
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

    // A continuous calm -> approach -> peak -> retreat -> calm envelope.
    // The existing weather host clock drives it; no timer or frame loop is added.
    private static float stormIntensity(long now) {
        if (frequency != DYNAMIC) return .6f;
        if (cycleStart == 0L || now - cycleStart >= cycleDuration) {
            cycleStart = now;
            cycleDuration = 75000L + random.nextInt(45001);
        }
        float phase = clamp((now - cycleStart) / (float) cycleDuration, 0f, 1f);
        float envelope = (float) Math.sin(Math.PI * phase);
        return .12f + .88f * envelope * envelope;
    }

    private static long interval(long now) {
        if (frequency == DYNAMIC) {
            float intensity = stormIntensity(now);
            return Math.round(5000f + (1f - intensity) * 22000f
                    + random.nextFloat() * (3500f + (1f - intensity) * 4500f));
        }
        return frequency == 0 ? 15000 + random.nextInt(16001)
                : frequency == 2 ? 5000 + random.nextInt(5001)
                : 8500 + random.nextInt(10001);
    }

    static void pause() {
        nextStrike = strikeStart = lastDraw = cycleStart = 0L;
        illumination = null;
        OriGramWeatherAudio.cancelThunder();
        OriGramWeatherHaptics.cancelThunder();
    }

    static boolean needsFrame(long now) {
        return enabled() && brightness > 0 && (nextStrike == 0L || now >= nextStrike
                || (strikeStart != 0L && now - strikeStart <= DURATION + 100L));
    }

    private static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    private static void startStrike(long now, View host, float top, float bottom) {
        strikeStart = now;
        float intensity = stormIntensity(now);
        nextStrike = now + interval(now);
        strength = frequency == DYNAMIC
                ? (.45f + .55f * intensity) * (.65f + random.nextFloat() * .35f)
                : .55f + random.nextFloat() * .45f;
        visibleBolt = random.nextFloat() < (frequency == DYNAMIC ? .15f + .55f * intensity : .55f);
        points = 11 + random.nextInt(9);
        xs[0] = .10f + random.nextFloat() * .80f;
        ys[0] = top / host.getHeight() - .02f;
        float length = .35f + random.nextFloat() * .62f;
        if (frequency == DYNAMIC) length *= .65f + .35f * intensity;
        float drift = (random.nextFloat() - .5f) * .34f;
        for (int i = 1; i < points; i++) {
            xs[i] = clamp(xs[i - 1] + drift / points + (random.nextFloat() - .5f) * .22f, .025f, .975f);
            ys[i] = ys[i - 1] + length / (points - 1) * (.65f + random.nextFloat() * .7f);
        }
        // Stop the visible channel at the first dry-to-wet crossing, once per strike.
        if (visibleBolt && options[1]) {
            for (int i = 1; i < points; i++) {
                float x0 = xs[i - 1] * host.getWidth(), y0 = ys[i - 1] * host.getHeight();
                float x1 = xs[i] * host.getWidth(), y1 = ys[i] * host.getHeight();
                float hit = OriGramFloodEngine.stormIntersection(host, x0, y0, x1, y1);
                if (hit >= 0f) {
                    xs[i] = (x0 + (x1 - x0) * hit) / host.getWidth();
                    ys[i] = (y0 + (y1 - y0) * hit) / host.getHeight();
                    points = i + 1;
                    OriGramFloodEngine.stormImpact(host, xs[i] * host.getWidth(), ys[i] * host.getHeight(), strength * brightness / 100f);
                    break;
                }
            }
        }
        branches = points < 4 ? 0 : 2 + random.nextInt(4);
        for (int j = 0; j < branches; j++) {
            int root = 1 + random.nextInt(points - 2);
            int count = 3 + random.nextInt(4);
            branchSize[j] = count;
            bx[j][0] = xs[root]; by[j][0] = ys[root];
            float direction = random.nextBoolean() ? 1f : -1f;
            for (int i = 1; i < count; i++) {
                bx[j][i] = clamp(bx[j][i - 1] + direction * (.015f + random.nextFloat() * .055f)
                        + (random.nextFloat() - .5f) * .045f, .01f, .99f);
                by[j][i] = Math.min(ys[points - 1], by[j][i - 1] + .013f + random.nextFloat() * .035f);
            }
        }
        lightX = visibleBolt ? xs[points / 2] : xs[0];
        lightY = visibleBolt ? clamp(ys[points / 2], 0f, 1f) : .08f;
        illumination = null;
        OriGramWeatherAudio.thunder(visibleBolt, xs[points - 1], strength);
    }

    private static void drawLighting(Canvas canvas, View host, float top, float bottom, float light) {
        int w = host.getWidth(), h = host.getHeight();
        if (illumination == null || gradientW != w || gradientH != h) {
            gradientW = w; gradientH = h;
            illumination = new RadialGradient(lightX * w, lightY * h, Math.max(w, h) * .82f,
                    new int[]{0xffd9ecff, 0x997bb6ff, 0x003e75bd},
                    new float[]{0f, .40f, 1f}, Shader.TileMode.CLAMP);
        }
        paint.setColor(0xffadcfff);
        paint.setAlpha(Math.round(23f * light));
        canvas.drawRect(0, top, w, bottom, paint);
        lightPaint.setShader(illumination);
        lightPaint.setAlpha(Math.round(38f * light));
        canvas.drawRect(0, top, w, bottom, lightPaint);
        // Additional glint confined to the actual gravity-aligned water mask.
        lightPaint.setAlpha(Math.round(58f * light));
        OriGramFloodEngine.drawStormReflection(canvas, host, lightPaint);
        lightPaint.setShader(null);
    }

    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!enabled() || bottom <= top || host.getWidth() <= 0 || host.getHeight() <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (lastDraw == 0L || now - lastDraw > 1000L) {
            strikeStart = 0L;
            nextStrike = now + (frequency == DYNAMIC ? 6000L + random.nextInt(6001) : 2500L + random.nextInt(2001));
        }
        lastDraw = now;
        OriGramWeatherAudio.warmThunder();
        float intensity = stormIntensity(now);
        if (brightness > 0 && now >= nextStrike) startStrike(now, host, top, bottom);
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        paint.setStyle(Paint.Style.FILL);
        if (options[2]) {
            paint.setColor(0xff071932);
            paint.setAlpha(frequency == DYNAMIC ? Math.round(5f + 32f * intensity) : 22);
            canvas.drawRect(0, top, host.getWidth(), bottom, paint);
        }
        long age = now - strikeStart;
        if (brightness > 0 && strikeStart != 0L && age >= 0L && age < DURATION) {
            // A single smooth rise/fade, not a strobe or repeated full-white flash.
            float t = age / (float) DURATION;
            float pulse = (float) Math.pow(Math.sin(Math.PI * t), 2);
            float light = pulse * strength * brightness / 100f;
            drawLighting(canvas, host, top, bottom, light);
            if (options[1] && visibleBolt) drawBolt(canvas, host.getWidth(), host.getHeight(), light);
        }
        canvas.restoreToCount(save);
    }

    private static void drawBolt(Canvas canvas, int width, int height, float light) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        path.rewind();
        for (int j = 0; j < branches; j++) {
            path.moveTo(bx[j][0] * width, by[j][0] * height);
            for (int i = 1; i < branchSize[j]; i++) path.lineTo(bx[j][i] * width, by[j][i] * height);
        }
        paint.setColor(0xff92c3ff);
        paint.setAlpha(Math.round(85f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(3.5f));
        canvas.drawPath(path, paint);
        paint.setColor(0xffd6ebff);
        paint.setAlpha(Math.round(180f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(.85f));
        canvas.drawPath(path, paint);
        path.rewind();
        path.moveTo(xs[0] * width, ys[0] * height);
        for (int i = 1; i < points; i++) path.lineTo(xs[i] * width, ys[i] * height);
        paint.setColor(0xff6ba5ff);
        paint.setAlpha(Math.round(38f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(12f));
        canvas.drawPath(path, paint);
        paint.setColor(0xffa0caff);
        paint.setAlpha(Math.round(100f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(4.5f));
        canvas.drawPath(path, paint);
        paint.setColor(0xffeef8ff);
        paint.setAlpha(Math.round(235f * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(1.6f));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
