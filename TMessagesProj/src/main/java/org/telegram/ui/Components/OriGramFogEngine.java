package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;

import java.util.Arrays;
import java.util.Random;

/** Low-resolution shared screen-space fog; no separate animation clock or input interception. */
public final class OriGramFogEngine {
    private static final String[] KEYS = {"enabled", "touch", "scroll", "media", "banks"};
    private static final boolean[] options = {false, true, true, false, true};
    private static final String[] VALUE_KEYS = {"density", "speed", "restore", "wipe_area"};
    private static final int[] values = {50, 50, 50, 50};
    private static final int TILE = 64, MASK = TILE - 1;
    private static final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final RectF dst = new RectF();
    private static final int[] location = new int[2];
    private static final Point realSize = new Point();
    private static boolean loaded, dirty = true, touching;
    // The undisturbed field is exactly zero; only touches create local wakes.
    private static boolean fieldDisturbed;
    private static int style, w, h, screenW, screenH;
    private static int[] pixels;
    private static float[] cleared, nextField, flowX, flowY, noise;
    private static Bitmap bitmap;
    private static long lastFrame, lastTouchTime, shakeUntil, fadeStart;
    private static long fadeDuration = 500L;
    private static float fadeFrom, fadeTo;
    private static int shakeSeconds = 5;
    private static float time, driftX, driftY, offsetX, offsetY, lastX, lastY;
    private static float impulseX, impulseY, tiltX, tiltY = 1f;
    private static boolean tiltReady;
    private OriGramFogEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_fog", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < options.length; i++) options[i] = p.getBoolean(KEYS[i], options[i]);
        options[1] = options[2] = options[4] = true;
        shakeSeconds = Math.max(1, Math.min(30, p.getInt("shake_seconds", 5)));
        for (int i = 0; i < values.length; i++) values[i] = Math.max(0, Math.min(100, p.getInt(VALUE_KEYS[i], values[i])));
        style = OriGramDecorColors.isDefault(OriGramDecorColors.FOG) ? 0 : 3;
        loaded = true;
        if (options[0]) { fadeTo = 1f; fadeStart = SystemClock.uptimeMillis(); }
    }
    public static boolean enabled() { return getOption(0); }
    private static float visibility(long now) {
        float p = clamp((now - fadeStart) / (float) Math.max(1L, fadeDuration), 0f, 1f);
        return fadeFrom + (fadeTo - fadeFrom) * p * p * (3f - 2f * p);
    }
    private static void fade(float to, long duration, long now) {
        fadeFrom = visibility(now); fadeTo = to; fadeDuration = duration; fadeStart = now; dirty = true;
    }
    static boolean visible() { return enabled() || visibility(SystemClock.uptimeMillis()) > .001f; }
    public static boolean getOption(int i) { load(); return options[i]; }
    public static void setOption(int i, boolean v) {
        load();
        if ((i != 0 && i != 3) || options[i] == v) return;
        options[i] = v;
        prefs().edit().putBoolean(KEYS[i], v).apply();
        if (i == 0) {
            long now = SystemClock.uptimeMillis();
            shakeUntil = 0L;
            fade(v ? 1f : 0f, v ? 500L : 350L, now);
            if (!v) { touching = false; OriGramWeatherAudio.fogMotion(0f); }
        }
        if (i == 1 && !v) { resetFlow(); touching = false; OriGramWeatherAudio.fogMotion(0f); }
        dirty = true;
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getShakeSeconds() { load(); return shakeSeconds; }
    public static void setShakeSeconds(int seconds) { load(); shakeSeconds = Math.max(1, Math.min(30, seconds)); prefs().edit().putInt("shake_seconds", shakeSeconds).apply(); }
    static void shake(float force) {
        if (!enabled()) return;
        long now = SystemClock.uptimeMillis();
        fade(0f, 260L, now);
        shakeUntil = now + 260L + shakeSeconds * 1000L;
        touching = false; dirty = true;
        OriGramWeatherAudio.fogMotion(0f);
        if (OriGramWeatherAudio.getOption("weather_haptic_fog")) OriGramWeatherHaptics.fog(force / 20f);
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getValue(int i) { load(); return values[i]; }
    public static void setValue(int i, int v) {
        load(); values[i] = Math.max(0, Math.min(100, v));
        prefs().edit().putInt(VALUE_KEYS[i], values[i]).apply();
        dirty = true; OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getStyle() { load(); return style; }
    public static void setStyle(int v) {
        load(); style = Math.max(0, Math.min(3, v));
        prefs().edit().putInt("style", style).apply();
        dirty = true; OriGramSnowEngine.invalidateWeatherHosts();
    }
    private static void resetFlow() {
        if (cleared != null) {
            Arrays.fill(cleared, 0f); Arrays.fill(nextField, 0f);
            Arrays.fill(flowX, 0f); Arrays.fill(flowY, 0f);
        }
        impulseX = impulseY = 0f;
        fieldDisturbed = false;
    }
    static void pause() {
        lastFrame = 0; touching = false; offsetX = offsetY = 0;
        tiltReady = false; impulseX = impulseY = 0f;
        OriGramWeatherAudio.fogMotion(0f);
    }
    static void tilt(float x, float y) {
        if (!enabled()) return;
        if (tiltReady) {
            float sensitivity = .25f + values[1] / 100f;
            impulseX = clamp(impulseX + (x - tiltX) * 13f * sensitivity, -20f, 20f);
            impulseY = clamp(impulseY + (y - tiltY) * 13f * sensitivity, -20f, 20f);
        }
        tiltX = x; tiltY = y; tiltReady = true;
    }
    static void scroll(float dx, float dy) {
        if (!enabled() || !options[2]) return;
        offsetX = clamp(offsetX + dx * .025f, -9f, 9f);
        offsetY = clamp(offsetY + dy * .025f, -9f, 9f);
        float sensitivity = .25f + values[1] / 100f;
        impulseX = clamp(impulseX + dx * .028f * sensitivity, -24f, 24f);
        impulseY = clamp(impulseY + dy * .028f * sensitivity, -24f, 24f);
    }
    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static float smooth(float v) { return v * v * (3f - 2f * v); }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static void initNoise() {
        if (noise != null) return;
        noise = new float[TILE * TILE];
        Random rng = new Random(120619L);
        for (int octave = 0; octave < 3; octave++) {
            int n = 4 << octave;
            float[] grid = new float[n * n];
            for (int i = 0; i < grid.length; i++) grid[i] = rng.nextFloat();
            float weight = octave == 0 ? .57f : octave == 1 ? .29f : .14f;
            for (int y = 0; y < TILE; y++) {
                float sy = y * n / (float) TILE; int iy = (int) sy;
                float fy = smooth(sy - iy);
                for (int x = 0; x < TILE; x++) {
                    float sx = x * n / (float) TILE; int ix = (int) sx;
                    float fx = smooth(sx - ix);
                    int nx = (ix + 1) % n, ny = (iy + 1) % n;
                    noise[y * TILE + x] += weight * mix(
                        mix(grid[iy * n + ix], grid[iy * n + nx], fx),
                        mix(grid[ny * n + ix], grid[ny * n + nx], fx), fy);
                }
            }
        }
    }
    private static float sample(float x, float y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        int a = (iy & MASK) * TILE, b = ((iy + 1) & MASK) * TILE;
        return mix(mix(noise[a + (ix & MASK)], noise[a + ((ix + 1) & MASK)], fx),
                   mix(noise[b + (ix & MASK)], noise[b + ((ix + 1) & MASK)], fx), fy);
    }
    private static void ensureSize(View host) {
        OriGramSnowEngine.weatherScreenSize(host, realSize);
        int sw = realSize.x, sh = realSize.y;
        if (sw <= 0 || sh <= 0) return;
        if (bitmap != null && screenW == sw && screenH == sh) return;
        screenW = sw; screenH = sh;
        w = 72; h = Math.max(40, Math.min(160, Math.round(72f * sh / sw)));
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pixels = new int[w * h]; cleared = new float[w * h];
        nextField = new float[w * h]; flowX = new float[w * h]; flowY = new float[w * h];
        initNoise();
        fieldDisturbed = false;
        dirty = true; touching = false; lastFrame = 0;
    }
    private static float clearAt(float sx, float sy, float dragX, float dragY, float power) {
        fieldDisturbed = true;
        float removed = 0f;
        float gx = sx * w / screenW, gy = sy * h / screenH;
        float scale = values[3] <= 50 ? .4f + .6f * values[3] / 50f : 1f + 2f * (values[3] - 50) / 50f;
        float radius = AndroidUtilities.dp(64f * scale);
        float rx = Math.max(2f, radius * w / screenW), ry = Math.max(2f, radius * h / screenH);
        int x0 = Math.max(0, (int) (gx - rx * 1.65f)), x1 = Math.min(w - 1, (int) (gx + rx * 1.65f + 1));
        int y0 = Math.max(0, (int) (gy - ry * 1.65f)), y1 = Math.min(h - 1, (int) (gy + ry * 1.65f + 1));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float dx = (x + .5f - gx) / rx, dy = (y + .5f - gy) / ry;
            float dist = (float)Math.sqrt(dx * dx + dy * dy);
            if (dist >= 1.65f) continue;
            int i = y * w + x;
            if (dist < 1f) {
                float strength = smooth(clamp(1f - dist * dist, 0f, 1f));
                float old = cleared[i];
                cleared[i] = Math.max(old, strength);
                removed += cleared[i] - old;
            }
            // Push the fog toward the edge and curl the two sides of the wake
            // in opposite directions. Positive field = clear, negative = denser.
            float envelope = smooth(clamp(1f - dist / 1.65f, 0f, 1f));
            float side = dragX * dy - dragY * dx;
            float curl = clamp(side * 2f, -1f, 1f) * power;
            float strength = (.35f + values[1] / 100f) * envelope;
            flowX[i] = clamp(flowX[i] + strength * (dx * 8f + dragX * power * 5f - dy * curl * 13f), -35f, 35f);
            flowY[i] = clamp(flowY[i] + strength * (dy * 8f + dragY * power * 5f + dx * curl * 13f), -35f, 35f);
        }
        if (removed > .001f) {
            float deposit = Math.min(.09f, removed / Math.max(1f, rx * ry) * .32f);
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                float dx = (x + .5f - gx) / rx, dy = (y + .5f - gy) / ry;
                float r = (float)Math.sqrt(dx * dx + dy * dy);
                if (r <= .88f || r >= 1.55f) continue;
                float ring = smooth(clamp(1f - Math.abs(r - 1.16f) / .34f, 0f, 1f));
                int i = y * w + x;
                cleared[i] = Math.max(-.55f, cleared[i] - deposit * ring);
            }
        }
        dirty = true;
        return removed;
    }
    static void touch(View host, MotionEvent event) {
        if (!enabled() || SystemClock.uptimeMillis() < shakeUntil || !options[1] || bitmap == null || !host.isShown()) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            touching = false; OriGramWeatherAudio.fogMotion(0f); return;
        }
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return;
        if (event.getPointerCount() != 1) { touching = false; OriGramWeatherAudio.fogMotion(0f); return; }
        float x = OriGramSnowEngine.weatherTouchX(host, event), y = OriGramSnowEngine.weatherTouchY(host, event);
        if (action == MotionEvent.ACTION_DOWN || !touching) {
            clearAt(x, y, 0f, 0f, 0f); touching = true;
        } else {
            float dx = x - lastX, dy = y - lastY;
            int steps = Math.max(1, Math.min(32, (int) Math.ceil(Math.hypot(dx, dy) / Math.max(1, AndroidUtilities.dp(15)))));
            float distance = (float)Math.hypot(dx, dy);
            float speed = distance * 1000f / Math.max(8L, event.getEventTime() - lastTouchTime);
            float power = Math.min(1f, speed / Math.max(1, AndroidUtilities.dp(650)));
            float removed = 0f;
            if (distance > .5f) {
                float ux = dx / distance, uy = dy / distance;
                for (int j = 1; j <= steps; j++)
                    removed += clearAt(lastX + dx * j / steps, lastY + dy * j / steps, ux, uy, power);
            }
            OriGramWeatherAudio.fogMotion(removed > .01f ? power * Math.min(1f, values[0] / 30f) : 0f);
        }
        lastX = x; lastY = y; lastTouchTime = event.getEventTime();
    }
    private static float sampleField(float x, float y) {
        x = clamp(x, 0f, w - 1f); y = clamp(y, 0f, h - 1f);
        int x0 = (int)x, y0 = (int)y;
        int x1 = Math.min(w - 1, x0 + 1), y1 = Math.min(h - 1, y0 + 1);
        return mix(mix(cleared[y0*w+x0], cleared[y0*w+x1], x-x0),
                mix(cleared[y1*w+x0], cleared[y1*w+x1], x-x0), y-y0);
    }
    private static void advanceField(float dt) {
        if (dt <= 0f) return;
        float decay = (float)Math.exp(-dt * 2.4f);
        float restore = dt * (.08f + values[2] * .008f);
        float spread = Math.min(.16f, dt * 1.4f);
        if (fieldDisturbed) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y*w+x;
            float sx = x - (flowX[i] + impulseX) * dt;
            float sy = y - (flowY[i] + impulseY) * dt;
            float f = sampleField(sx, sy);
            float neighbours = (cleared[y*w+Math.max(0,x-1)] + cleared[y*w+Math.min(w-1,x+1)]
                    + cleared[Math.max(0,y-1)*w+x] + cleared[Math.min(h-1,y+1)*w+x]) * .25f;
            f = mix(f, neighbours, spread);
            nextField[i] = f >= 0f ? Math.max(0f, f - restore) : Math.min(0f, f + restore * .8f);
            flowX[i] *= decay; flowY[i] *= decay;
        }
        float[] swap = cleared; cleared = nextField; nextField = swap;
        }
        driftX = (driftX - impulseX * dt * .7f) % (TILE * 20);
        driftY = (driftY - impulseY * dt * .7f) % (TILE * 20);
        impulseX *= decay; impulseY *= decay;
    }
    // Broad, stable patches drift together with the existing fog field.
    private static int patchTint(int[] palette,float x,float y,int fallback){
        int ix=(int)Math.floor(x),iy=(int)Math.floor(y);
        float tx=smooth(x-ix),ty=smooth(y-iy);
        int a=OriGramDecorColors.pick(palette,ix*73856093^iy*19349663,fallback);
        int b=OriGramDecorColors.pick(palette,(ix+1)*73856093^iy*19349663,fallback);
        int c=OriGramDecorColors.pick(palette,ix*73856093^(iy+1)*19349663,fallback);
        int d=OriGramDecorColors.pick(palette,(ix+1)*73856093^(iy+1)*19349663,fallback);
        return androidx.core.graphics.ColorUtils.blendARGB(
                androidx.core.graphics.ColorUtils.blendARGB(a,b,tx),
                androidx.core.graphics.ColorUtils.blendARGB(c,d,tx),ty);
    }
    private static void render(long now) {
        if (!dirty && lastFrame != 0 && now - lastFrame < 33) return;
        float dt = lastFrame == 0 ? 0f : Math.min(.10f, (now - lastFrame) / 1000f);
        lastFrame = now; dirty = false; time = (time + dt) % 600f;
        advanceField(dt);
        offsetX *= Math.max(0f, 1f - dt * 2f);
        offsetY *= Math.max(0f, 1f - dt * 2f);
        if (shakeUntil != 0L && now >= shakeUntil && enabled()) {
            shakeUntil = 0L; resetFlow(); fade(1f, 700L, now);
        }
        float density = values[0] / 100f * visibility(now);
        float bank = options[4] ? Math.max(0f, (float) Math.sin(time * .27f) - .65f) * .55f : 0f;
        int tint = style == 3 ? OriGramDecorColors.color(OriGramDecorColors.FOG) & 0xffffff : style == 1 ? 0xb9d7ed : style == 2 ? 0xead8c2 : 0xd8dce1;
        final int[] palette=OriGramDecorColors.palette(OriGramDecorColors.FOG);
        final boolean flashing = OriGramStormEngine.flash() > .001f;
        for (int y = 0; y < h; y++) {
            float py = y * 48f / w;
            for (int x = 0; x < w; x++) {
                float px = x * 48f / w;
                float a = sample(px * .75f + driftX * .2f - offsetX * .3f, py * .65f + driftY * .2f - offsetY * .3f);
                float b = sample(px * 1.15f - driftX * .35f - offsetX * .7f + 19f, py * .85f + driftY * .4f - offsetY * .7f + 7f);
                float c = sample(px * 1.5f + driftX * .65f - offsetX, py * 1.1f - driftY * .6f - offsetY + 31f);
                float cloud = smooth(clamp((a * .42f + b * .37f + c * .21f - .16f) * 1.6f, 0f, 1f));
                int i = y * w + x;
                float lit = flashing ? OriGramStormEngine.lightAt((x+.5f)*screenW/w, (y+.5f)*screenH/h) : 0f;
                float opacity = density * (0.10f + .72f * cloud + bank * a) * (1f - cleared[i]) * (1f+lit*.85f);
                int patch=style==3&&palette.length>0?patchTint(palette,(px+driftX*.4f-offsetX*.3f)/12f,(py+driftY*.4f-offsetY*.3f)/12f,tint):tint;
                int color = flashing ? OriGramStormEngine.litColor(patch, lit*.9f) : patch;
                pixels[i] = (Math.round(255f * clamp(opacity, 0f, .94f)) << 24) | (color & 0x00ffffff);
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }
    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!visible() || bottom <= top || host.getWidth() <= 0) return;
        ensureSize(host);
        if (bitmap == null) return;
        render(SystemClock.uptimeMillis());
        OriGramSnowEngine.weatherLocation(host, location);
        dst.set(-location[0], -location[1], screenW - location[0], screenH - location[1]);
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        canvas.drawBitmap(bitmap, null, dst, paint);
        canvas.restoreToCount(save);
    }
}
