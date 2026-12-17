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
    private static final String[] KEYS = {"enabled", "bolts", "ambient", "media_viewer", "burn_ui"};
    private static final boolean[] options = {false, true, true, false, true};
    private static final Random random = new Random();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path(), branchPath = new Path();
    private static final Path frozenBolt = new Path(), frozenBranches = new Path();
    private static int frozenWidth, frozenHeight;
    private static float frozenEndX, frozenEndY;
    private static final float[] xs = new float[19], ys = new float[19];
    private static final float[][] bx = new float[5][6], by = new float[5][6];
    private static final int[] branchSize = new int[5];
    private static int points, branches;
    // The light source is fixed for a strike. Cache by window origin, not size,
    // so alternating activity/dialog/media draws reuse the same gradients.
    private static final android.util.LruCache<Long, RadialGradient> illuminationCache =
            new android.util.LruCache<>(8);
    private static final int[] LIGHT_COLORS = {0xffd9ecff, 0x997bb6ff, 0x003e75bd};
    private static final float[] LIGHT_STOPS = {0f, .40f, 1f};
    private static final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static float lightX, lightY;
    private static float currentLight, lightRadius, sourceScreenX, sourceScreenY, sourceEndX, sourceEndY;
    private static final int[] strikeLocation = new int[2];
    private static final int[] drawLocation = new int[2];
    private static final android.graphics.Point screen = new android.graphics.Point();
    private static boolean loaded, visibleBolt;
    private static int frequency = 3, brightness = 100, scorchDuration = 90, scorchSize = 100, scorchStyle = 0;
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
        options[1] = true;
        options[2] = false; // Retired ambient tint; keep the saved option indices stable.
        frequency = Math.max(0, Math.min(DYNAMIC, p.getInt("frequency", 3)));
        brightness = Math.max(0, Math.min(100, p.getInt("brightness", 100)));
        scorchDuration = Math.max(10, Math.min(300, p.getInt("scorch_duration", 90)));
        scorchSize = Math.max(50, Math.min(200, p.getInt("scorch_size", 100)));
        scorchStyle = Math.max(0, Math.min(4, p.getInt("scorch_style", 0)));
        loaded = true;
    }

    public static boolean enabled() { return getOption(0); }
    static float leafWind(long now) { return enabled() ? stormIntensity(now) : 0f; }
    public static boolean getOption(int option) { load(); return options[option]; }
    public static void setOption(int option, boolean enabled) {
        load();
        if (option == 1 || option == 2 || options[option] == enabled) return;
        options[option] = enabled;
        prefs().edit().putBoolean(KEYS[option], enabled).apply();
        if (option == 0) {
            if (!enabled) OriGramStormScorch.fadeOut();
            pause();
        }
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
    public static int getScorchDuration() { load(); return scorchDuration; }
    public static void setScorchDuration(int seconds) {
        load();
        seconds = Math.max(10, Math.min(300, seconds));
        if (scorchDuration == seconds) return;
        scorchDuration = seconds;
        prefs().edit().putInt("scorch_duration", seconds).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getScorchSize() { load(); return scorchSize; }
    public static void setScorchSize(int value) {
        load();
        value = Math.max(50, Math.min(200, value));
        if (scorchSize == value) return;
        scorchSize = value;
        prefs().edit().putInt("scorch_size", value).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getScorchStyle() { load(); return scorchStyle; }
    public static void setScorchStyle(int value) {
        load();
        value = Math.max(0, Math.min(4, value));
        if (scorchStyle == value) return;
        scorchStyle = value;
        prefs().edit().putInt("scorch_style", value).apply();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    static boolean hasScorches() { return OriGramStormScorch.hasMarks(); }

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
                : frequency == 2 ? 4000 + random.nextInt(4001)
                : 8500 + random.nextInt(10001);
    }

    static void pause() { pause(false); }
    static void pauseForHostTransfer() { pause(true); }
    private static void pause(boolean transfer) {
        nextStrike = strikeStart = lastDraw = cycleStart = 0L;
        illuminationCache.evictAll();
        currentLight = 0f;
        if(transfer)OriGramWeatherAudio.transferThunder();
        else OriGramWeatherAudio.cancelThunder();
        OriGramWeatherHaptics.cancelThunder();
    }

    static boolean needsFrame(long now) {
        return hasScorches() || enabled() && brightness > 0 && (nextStrike == 0L || now >= nextStrike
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
        boolean hitWater = false;
        if (visibleBolt && options[1]) {
            for (int i = 1; i < points; i++) {
                float x0 = xs[i - 1] * host.getWidth(), y0 = ys[i - 1] * host.getHeight();
                float x1 = xs[i] * host.getWidth(), y1 = ys[i] * host.getHeight();
                float hit = OriGramFloodEngine.stormIntersection(host, x0, y0, x1, y1);
                if (hit >= 0f) {
                    xs[i] = (x0 + (x1 - x0) * hit) / host.getWidth();
                    ys[i] = (y0 + (y1 - y0) * hit) / host.getHeight();
                    points = i + 1;
                    hitWater = true;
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
        OriGramSnowEngine.weatherLocation(host, strikeLocation);
        OriGramSnowEngine.weatherScreenSize(host, screen);
        sourceScreenX = strikeLocation[0] + lightX * host.getWidth();
        sourceScreenY = strikeLocation[1] + lightY * host.getHeight();
        sourceEndX = strikeLocation[0] + xs[points - 1] * host.getWidth();
        sourceEndY = strikeLocation[1] + ys[points - 1] * host.getHeight();
        lightRadius = Math.max(1f, Math.max(screen.x, screen.y) * (visibleBolt ? .48f : .75f) * (1f + .35f * brightnessBoost()));
        illuminationCache.evictAll();
        if (visibleBolt && options[4]) {
            OriGramStormScorch.hit(host, xs[points - 1] * host.getWidth(), ys[points - 1] * host.getHeight(), strength * brightness / 100f);
        }
        OriGramWeatherAudio.thunder(visibleBolt, xs[points - 1], strength);
        if (hitWater) OriGramFloodEngine.stormImpact(host, xs[points - 1] * host.getWidth(),
                ys[points - 1] * host.getHeight(), strength * brightness / 100f);
    }

    // Retain the old low range, with increasing optical gain above the default 40%.
    private static float brightnessBoost() {
        return clamp((brightness - 40f) / 60f, 0f, 1f);
    }

    static float flash() { return enabled() ? currentLight : 0f; }

    static float lightAt(float screenX, float screenY) {
        if (currentLight <= .001f || !enabled()) return 0f;
        float dx = screenX - sourceScreenX, dy = screenY - sourceScreenY;
        float falloff = Math.max(0f, 1f - (dx*dx + dy*dy) / (lightRadius*lightRadius));
        if (visibleBolt && options[1]) {
            float ex = screenX - sourceEndX, ey = screenY - sourceEndY;
            float end = Math.max(0f, 1f - (ex*ex + ey*ey)/(lightRadius*lightRadius*.62f));
            falloff = Math.max(falloff, end*.78f);
        }
        return currentLight * (.12f + .88f * falloff * falloff);
    }

    static int litColor(int color, float light) {
        if (light <= 0f) return color;
        float t = clamp(light, 0f, 1f);
        int r = Math.round(((color >> 16) & 255) * (1f-t) + 225f*t);
        int g = Math.round(((color >> 8) & 255) * (1f-t) + 242f*t);
        int b = Math.round((color & 255) * (1f-t) + 255f*t);
        return (color & 0xff000000) | (r<<16) | (g<<8) | b;
    }

    private static void drawLighting(Canvas canvas, View host, float top, float bottom, float light) {
        int w = host.getWidth();
        OriGramSnowEngine.weatherLocation(host, drawLocation);
        long key = ((long)drawLocation[0] << 32) | (drawLocation[1] & 0xffffffffL);
        RadialGradient illumination = illuminationCache.get(key);
        if (illumination == null) {
            illumination = new RadialGradient(sourceScreenX-drawLocation[0], sourceScreenY-drawLocation[1],
                    lightRadius * 1.4f, LIGHT_COLORS, LIGHT_STOPS, Shader.TileMode.CLAMP);
            illuminationCache.put(key, illumination);
        }
        lightPaint.setShader(illumination);
        // At high brightness, add a localized blue-white diffuse glow, not a full-screen strobe.
        float boost = brightnessBoost();
        if (boost > 0f) {
            int save = canvas.save();
            canvas.clipRect(0, top, w, bottom);
            lightPaint.setAlpha(Math.round(62f * boost * light));
            canvas.drawRect(0, top, w, bottom, lightPaint);
            canvas.restoreToCount(save);
        }
        lightPaint.setAlpha(Math.round((140f + 100f * boost) * light));
        OriGramFloodEngine.drawStormReflection(canvas, host, lightPaint);
        lightPaint.setShader(null);
    }

    static void prepare(View host, float top, float bottom) {
        if (!enabled() || bottom <= top || host.getWidth() <= 0 || host.getHeight() <= 0) { currentLight = 0f; return; }
        long now = SystemClock.uptimeMillis();
        if (lastDraw == 0L || now - lastDraw > 1000L) {
            strikeStart = 0L;
            nextStrike = now + (frequency == DYNAMIC ? 6000L + random.nextInt(6001) : 2500L + random.nextInt(2001));
        }
        lastDraw = now;
        OriGramWeatherAudio.warmThunder();
        float intensity = stormIntensity(now);
        if (brightness > 0 && now >= nextStrike) startStrike(now, host, top, bottom);
        long age = now - strikeStart;
        currentLight = brightness > 0 && strikeStart != 0L && age >= 0L && age < DURATION
                ? clamp((float)Math.pow(Math.sin(Math.PI * age / DURATION), 2)
                        * strength * brightness / 100f * (1f + .8f * brightnessBoost()), 0f, 1f) : 0f;
    }

    static void drawReflection(Canvas canvas, View host, float top, float bottom) {
        if (flash() > .001f) drawLighting(canvas, host, top, bottom, currentLight);
    }

    static void draw(Canvas canvas, View host, float top, float bottom) {
        OriGramStormScorch.draw(canvas, host, top, bottom);
        if (flash() <= .001f || !options[1] || !visibleBolt) return;
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        drawBolt(canvas, host.getWidth(), host.getHeight(), currentLight);
        canvas.restoreToCount(save);
    }

    private static void drawBolt(Canvas canvas, int width, int height, float light) {
        branchPath.rewind();
        for (int j = 0; j < branches; j++) {
            branchPath.moveTo(bx[j][0] * width, by[j][0] * height);
            for (int k = 1; k < branchSize[j]; k++) branchPath.lineTo(bx[j][k] * width, by[j][k] * height);
        }
        path.rewind();
        path.moveTo(xs[0] * width, ys[0] * height);
        for (int k = 1; k < points; k++) path.lineTo(xs[k] * width, ys[k] * height);
        paintBolt(canvas, path, branchPath, light);
    }

    /** Fixed geometry, identical stroke rendering to the live bolt. No simulation or audio. */
    static void drawFrozenBolt(Canvas canvas, int width, int height) {
        if (width <= 0 || height <= 0 || !enabled() || getBrightness() == 0) return;
        if (frozenWidth != width || frozenHeight != height) {
            frozenWidth = width;
            frozenHeight = height;
            Random previewRandom = new Random(73129L);
            float[] x = new float[19], y = new float[19];
            x[0] = .66f * width; y[0] = -.02f * height;
            frozenBolt.rewind(); frozenBranches.rewind();
            frozenBolt.moveTo(x[0], y[0]);
            for (int k = 1; k < x.length; k++) {
                float t = k / (float)(x.length - 1);
                x[k] = clamp((.66f - .28f * t + (previewRandom.nextFloat() - .5f) * .15f) * width, .08f * width, .92f * width);
                y[k] = (.86f * t + (previewRandom.nextFloat() - .5f) * .024f) * height;
                frozenBolt.lineTo(x[k], y[k]);
            }
            for (int j = 0; j < 5; j++) {
                int root = 3 + j * 3;
                float px = x[root], py = y[root];
                float side = j % 2 == 0 ? 1f : -1f;
                frozenBranches.moveTo(px, py);
                int count = 3 + previewRandom.nextInt(3);
                for (int k = 1; k <= count; k++) {
                    px += side * width * (.018f + previewRandom.nextFloat() * .035f);
                    py += height * (.018f + previewRandom.nextFloat() * .028f);
                    frozenBranches.lineTo(px, py);
                }
            }
            frozenEndX = x[x.length-1];
            frozenEndY = y[y.length-1];
        }
        float light = clamp(.85f * brightness / 100f * (1f + .8f * brightnessBoost()), 0f, 1f);
        if (getOption(4)) {
            OriGramStormScorch.drawMark(canvas, frozenEndX, frozenEndY,
                    AndroidUtilities.dpf2(54f) * getScorchSize() / 100f, .65f, getScorchStyle());
        }
        paintBolt(canvas, frozenBolt, frozenBranches, light);
    }

    private static void paintBolt(Canvas canvas, Path main, Path forks, float light) {
        float boost = brightnessBoost();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(0xff92c3ff);
        paint.setAlpha(Math.round((85f + 65f * boost) * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(3.5f + 1.5f * boost));
        canvas.drawPath(forks, paint);
        paint.setColor(0xffd6ebff);
        paint.setAlpha(Math.round((180f + 70f * boost) * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(.85f));
        canvas.drawPath(forks, paint);
        paint.setColor(0xff6ba5ff);
        paint.setAlpha(Math.round((38f + 55f * boost) * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(12f + 8f * boost));
        canvas.drawPath(main, paint);
        paint.setColor(0xffa0caff);
        paint.setAlpha(Math.round((100f + 95f * boost) * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(4.5f + 2.5f * boost));
        canvas.drawPath(main, paint);
        paint.setColor(0xffeef8ff);
        paint.setAlpha(Math.round((235f + 20f * boost) * light));
        paint.setStrokeWidth(AndroidUtilities.dpf2(1.6f + .5f * boost));
        canvas.drawPath(main, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
