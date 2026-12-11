package org.telegram.ui.Components;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.util.ArrayList;
import java.lang.ref.WeakReference;
import java.util.Random;

/** Decorative, opt-in winter effects. UI-thread owned; no overlay views or touch interception. */
public final class OriGramSnowEngine {
    private static final String[] KEYS = {"enabled", "fall", "caps"};
    private static final boolean[] options = {false, true, true};
    private static boolean loaded;
    private static final ArrayList<WeakReference<View>> watchers = new ArrayList<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_snow", 0);
    }

    private static void load() {
        if (loaded) return;
        for (int i = 0; i < KEYS.length; i++) options[i] = prefs().getBoolean(KEYS[i], options[i]);
        loaded = true;
    }

    public static boolean getOption(int option) {
        load();
        return options[option];
    }

    public static void setOption(int option, boolean enabled) {
        load();
        options[option] = enabled;
        prefs().edit().putBoolean(KEYS[option], enabled).apply();
        for (int i = watchers.size() - 1; i >= 0; i--) {
            final View view = watchers.get(i).get();
            if (view == null) watchers.remove(i);
            else view.invalidate();
        }
    }

    public static boolean fallEnabled() { return getOption(0) && options[1]; }
    public static boolean capsEnabled() { return getOption(0) && options[2]; }

    public static void watch(View view) {
        for (int i = watchers.size() - 1; i >= 0; i--) {
            final View existing = watchers.get(i).get();
            if (existing == view) return;
            if (existing == null) watchers.remove(i);
        }
        watchers.add(new WeakReference<>(view));
    }

    private static float dp(float value) { return AndroidUtilities.dpf2(value); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Cap[] caps = new Cap[4];
    private final Random random = new Random();
    private static final int MAX_FLAKES = 54;
    private float[] x, y, speed, radius, phase;
    private long lastFrame;
    private float time;

    public void pause() { lastFrame = 0L; }

    public void drawFall(Canvas canvas, int width, int height, float top, int background) {
        if (width <= 0 || height <= top) return;
        if (x == null) {
            x = new float[MAX_FLAKES];
            y = new float[MAX_FLAKES];
            speed = new float[MAX_FLAKES];
            radius = new float[MAX_FLAKES];
            phase = new float[MAX_FLAKES];
            for (int i = 0; i < MAX_FLAKES; i++) {
                x[i] = random.nextFloat();
                y[i] = random.nextFloat();
                speed[i] = dp(15 + random.nextFloat() * 32);
                radius[i] = dp(.65f + random.nextFloat() * 1.15f);
                phase[i] = random.nextFloat() * 6.283f;
            }
        }
        final long now = SystemClock.uptimeMillis();
        final float dt = lastFrame == 0 ? 0 : Math.min(.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        time += dt;
        final float heightRange = height - top;
        final int count = Math.min(MAX_FLAKES, Math.max(18, (int) (width * heightRange / (dp(1) * dp(1) * 6500f))));
        final boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(background | 0xff000000) > .65;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < count; i++) {
            y[i] += speed[i] * dt / heightRange;
            if (y[i] > 1.02f) {
                y[i] = -.02f;
                x[i] = random.nextFloat();
            }
            final float drift = (float) Math.sin(time * .65f + phase[i]) * dp(9);
            final float px = x[i] * width + drift;
            final float py = top + y[i] * heightRange;
            paint.setColor(light ? 0xff8db0ca : 0xfff0f8ff);
            paint.setAlpha(75 + i % 4 * 23);
            canvas.drawCircle(px, py, radius[i], paint);
        }
    }

    public void drawOnChild(Canvas canvas, View parent, View child, float inset, float radius, int slot) {
        if (child == null || child.getParent() != parent || child.getVisibility() != View.VISIBLE
                || child.getAlpha() < .05f || child.getWidth() <= 0 || child.getHeight() <= 0) return;
        final int save = canvas.save();
        canvas.translate(child.getLeft(), child.getTop());
        canvas.concat(child.getMatrix());
        drawCap(canvas, slot, inset, inset, child.getWidth() - inset, child.getHeight() - inset, radius, child.getAlpha());
        canvas.restoreToCount(save);
    }

    public void drawCap(Canvas canvas, int slot, float left, float top, float right, float bottom, float radius, float alpha) {
        if (right <= left || bottom <= top || alpha <= 0 || slot < 0 || slot >= caps.length) return;
        Cap cap = caps[slot];
        if (cap == null) cap = caps[slot] = new Cap(slot);
        cap.update(right - left, bottom - top, radius);
        final int save = canvas.save();
        canvas.translate(left, top);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffbfdaea);
        paint.setAlpha(Math.round(225 * alpha));
        canvas.drawPath(cap.base, paint);
        paint.setColor(0xfff5faff);
        paint.setAlpha(Math.round(250 * alpha));
        canvas.drawPath(cap.snow, paint);
        canvas.restoreToCount(save);
    }

    private static final class Cap {
        final Path base = new Path(), snow = new Path();
        final float seed;
        float width = -1, height, radius;
        Cap(int slot) { seed = slot * 1.79f + .4f; }

        private float edge(float x, float r, float w) {
            final float dx = x < r ? r - x : Math.max(0, x - (w - r));
            return r - (float) Math.sqrt(Math.max(0, r * r - dx * dx));
        }

        void update(float w, float h, float rr) {
            final float r = Math.min(rr, Math.min(w, h) / 2f);
            if (width == w && height == h && radius == r) return;
            width = w; height = h; radius = r;
            final float start = r * .24f, end = w - start;
            final int steps = Math.max(10, Math.min(64, (int) ((end - start) / dp(5))));
            for (int layer = 0; layer < 2; layer++) {
                final Path p = layer == 0 ? base : snow;
                p.rewind();
                for (int i = 0; i <= steps; i++) {
                    final float u = i / (float) steps;
                    final float x = start + (end - start) * u;
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 8f);
                    final float wave = .65f + .35f * (float) Math.sin(u * 15 + seed);
                    final float y = edge(x, r, w) - taper * dp(2.2f + 2.0f * wave);
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                for (int i = steps; i >= 0; i--) {
                    final float u = i / (float) steps;
                    final float x = start + (end - start) * u;
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 8f);
                    final float wave = .6f + .4f * (float) Math.sin(u * 22 + seed + .7f);
                    final float y = edge(x, r, w) + taper * dp((layer == 0 ? 3.2f : 2.1f) + 1.7f * wave);
                    p.lineTo(x, y);
                }
                p.close();
            }
        }
    }
}
