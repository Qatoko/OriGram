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
    private static final int[] values = {45, 25, 45, 50};
    private static final int TILE = 64, MASK = TILE - 1;
    private static final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final RectF dst = new RectF();
    private static final int[] location = new int[2];
    private static final Point realSize = new Point();
    private static boolean loaded, dirty = true, touching;
    private static int style, w, h, screenW, screenH;
    private static int[] pixels;
    private static float[] cleared, noise;
    private static Bitmap bitmap;
    private static long lastFrame;
    private static float time, driftX, driftY, offsetX, offsetY, lastX, lastY;
    private OriGramFogEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_fog", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < options.length; i++) options[i] = p.getBoolean(KEYS[i], options[i]);
        for (int i = 0; i < values.length; i++) values[i] = Math.max(0, Math.min(100, p.getInt(VALUE_KEYS[i], values[i])));
        style = Math.max(0, Math.min(2, p.getInt("style", 0)));
        loaded = true;
    }
    public static boolean enabled() { return getOption(0); }
    public static boolean getOption(int i) { load(); return options[i]; }
    public static void setOption(int i, boolean v) {
        load();
        options[i] = v;
        prefs().edit().putBoolean(KEYS[i], v).apply();
        if (i == 0) {
            pause();
            if (!v && cleared != null) Arrays.fill(cleared, 0f);
        }
        if (i == 1 && !v && cleared != null) { Arrays.fill(cleared, 0f); touching = false; }
        dirty = true;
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
        load(); style = Math.max(0, Math.min(2, v));
        prefs().edit().putInt("style", style).apply();
        dirty = true; OriGramSnowEngine.invalidateWeatherHosts();
    }
    static void pause() { lastFrame = 0; touching = false; offsetX = offsetY = 0; }
    static void scroll(float dx, float dy) {
        if (!enabled() || !options[2]) return;
        offsetX = clamp(offsetX + dx * .025f, -9f, 9f);
        offsetY = clamp(offsetY + dy * .025f, -9f, 9f);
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
        // displaySize excludes system insets on some devices. The weather
        // canvas is edge-to-edge, so use the full screen coordinate space.
        int sw = AndroidUtilities.displaySize.x, sh = AndroidUtilities.displaySize.y;
        if (host.getDisplay() != null) {
            host.getDisplay().getRealSize(realSize);
            sw = Math.max(sw, realSize.x);
            sh = Math.max(sh, realSize.y);
        }
        View root = host.getRootView();
        root.getLocationOnScreen(location);
        sw = Math.max(sw, root.getWidth() + Math.max(0, location[0]));
        sh = Math.max(sh, root.getHeight() + Math.max(0, location[1]));
        if (sw <= 0 || sh <= 0) { sw = host.getWidth(); sh = host.getHeight(); }
        if (sw <= 0 || sh <= 0) return;
        if (bitmap != null && screenW == sw && screenH == sh) return;
        screenW = sw; screenH = sh;
        w = 72; h = Math.max(40, Math.min(160, Math.round(72f * sh / sw)));
        bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        pixels = new int[w * h]; cleared = new float[w * h];
        initNoise();
        dirty = true; touching = false; lastFrame = 0;
    }
    private static void clearAt(float sx, float sy) {
        float gx = sx * w / screenW, gy = sy * h / screenH;
        float scale = values[3] <= 50 ? .4f + .6f * values[3] / 50f : 1f + 2f * (values[3] - 50) / 50f;
        float radius = AndroidUtilities.dp(64f * scale);
        float rx = Math.max(2f, radius * w / screenW), ry = Math.max(2f, radius * h / screenH);
        int x0 = Math.max(0, (int) (gx - rx)), x1 = Math.min(w - 1, (int) (gx + rx + 1));
        int y0 = Math.max(0, (int) (gy - ry)), y1 = Math.min(h - 1, (int) (gy + ry + 1));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float dx = (x + .5f - gx) / rx, dy = (y + .5f - gy) / ry;
            float strength = smooth(clamp(1f - dx * dx - dy * dy, 0f, 1f));
            int i = y * w + x;
            cleared[i] = Math.max(cleared[i], strength);
        }
        dirty = true;
    }
    static void touch(View host, MotionEvent event) {
        if (!enabled() || !options[1] || bitmap == null || !host.isShown()) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            touching = false; return;
        }
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return;
        if (event.getPointerCount() != 1) { touching = false; return; }
        float x = event.getRawX(), y = event.getRawY();
        if (action == MotionEvent.ACTION_DOWN || !touching) {
            clearAt(x, y); touching = true;
        } else {
            float dx = x - lastX, dy = y - lastY;
            int steps = Math.max(1, Math.min(32, (int) Math.ceil(Math.hypot(dx, dy) / Math.max(1, AndroidUtilities.dp(15)))));
            for (int j = 1; j <= steps; j++) clearAt(lastX + dx * j / steps, lastY + dy * j / steps);
        }
        lastX = x; lastY = y;
    }
    private static void render(long now) {
        if (!dirty && lastFrame != 0 && now - lastFrame < 33) return;
        float dt = lastFrame == 0 ? 0f : Math.min(.10f, (now - lastFrame) / 1000f);
        lastFrame = now; dirty = false; time = (time + dt) % 600f;
        float speed = values[1] / 100f;
        driftX = (driftX + dt * speed * 7f) % (TILE * 20);
        driftY = (driftY + dt * speed * 2f) % (TILE * 20);
        offsetX *= Math.max(0f, 1f - dt * 2f);
        offsetY *= Math.max(0f, 1f - dt * 2f);
        float density = values[0] / 100f;
        float restore = dt * (.08f + values[2] * .008f);
        float bank = options[4] ? Math.max(0f, (float) Math.sin(time * .27f) - .65f) * .55f : 0f;
        int tint = style == 1 ? 0xb9d7ed : style == 2 ? 0xead8c2 : 0xd8dce1;
        for (int y = 0; y < h; y++) {
            float py = y * 48f / w;
            for (int x = 0; x < w; x++) {
                float px = x * 48f / w;
                float a = sample(px * .75f + driftX * .2f - offsetX * .3f, py * .65f + driftY * .2f - offsetY * .3f);
                float b = sample(px * 1.15f - driftX * .35f - offsetX * .7f + 19f, py * .85f + driftY * .4f - offsetY * .7f + 7f);
                float c = sample(px * 1.5f + driftX * .65f - offsetX, py * 1.1f - driftY * .6f - offsetY + 31f);
                float cloud = smooth(clamp((a * .42f + b * .37f + c * .21f - .16f) * 1.6f, 0f, 1f));
                int i = y * w + x;
                cleared[i] = Math.max(0f, cleared[i] - restore);
                float opacity = density * (0.10f + .72f * cloud + bank * a) * (1f - cleared[i]);
                pixels[i] = (Math.round(255f * clamp(opacity, 0f, .94f)) << 24) | tint;
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }
    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!enabled() || bottom <= top || host.getWidth() <= 0) return;
        ensureSize(host);
        if (bitmap == null) return;
        render(SystemClock.uptimeMillis());
        host.getLocationOnScreen(location);
        dst.set(-location[0], -location[1], screenW - location[0], screenH - location[1]);
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        canvas.drawBitmap(bitmap, null, dst, paint);
        canvas.restoreToCount(save);
    }
}
