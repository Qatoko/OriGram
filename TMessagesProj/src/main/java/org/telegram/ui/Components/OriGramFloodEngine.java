package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.Surface;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.util.Random;

/** One window-space rain and water simulation; no touchable views, bitmaps or per-drop objects. */
public final class OriGramFloodEngine implements SensorEventListener {
    private static final OriGramFloodEngine INSTANCE = new OriGramFloodEngine();
    private static final String[] KEYS = {"enabled", "shake_drain", "flip_drain"};
    private static final boolean[] options = {false, true, true};
    private static boolean loaded;
    private static final int DROP_COUNT = 76;
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path water = new Path(), rim = new Path();
    private final float[] dropX = new float[DROP_COUNT], dropY = new float[DROP_COUNT];
    private final float[] dropSpeed = new float[DROP_COUNT], dropLength = new float[DROP_COUNT];
    private final float[] cornersX = new float[4], cornersY = new float[4];
    private final float[] cutX = new float[8], cutY = new float[8];
    private final float[] rippleX = new float[16], rippleAge = new float[16];
    private int rippleIndex;
    private SensorManager manager;
    private boolean listening, sensorReady;
    private float ax, ay, az;
    private float nx = 0f, ny = 1f, targetX = 0f, targetY = 1f;
    private float level, time, agitation, lastW, lastH;
    private long lastFrame, lastShake, lastSensorTime;
    private int rotation = Surface.ROTATION_0;

    private OriGramFloodEngine() {
        java.util.Arrays.fill(rippleAge, 10f);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_flood", Context.MODE_PRIVATE);
    }

    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) options[i] = p.getBoolean(KEYS[i], i != 0);
        loaded = true;
    }

    public static boolean getOption(int i) { load(); return options[i]; }
    public static boolean enabled() { return getOption(0); }
    public static void setOption(int i, boolean value) {
        load();
        options[i] = value;
        prefs().edit().putBoolean(KEYS[i], value).apply();
        if (i == 0 && !value) {
            INSTANCE.stop();
            INSTANCE.level = INSTANCE.agitation = 0f;
            INSTANCE.lastW = INSTANCE.lastH = 0f;
            INSTANCE.nx = INSTANCE.targetX = 0f;
            INSTANCE.ny = INSTANCE.targetY = 1f;
            java.util.Arrays.fill(INSTANCE.rippleAge, 10f);
        }
        OriGramSnowEngine.invalidateWeatherHosts();
    }

    public static void pause() { INSTANCE.stop(); }

    private void start(View host) {
        if (host.getDisplay() != null) rotation = host.getDisplay().getRotation();
        if (listening) return;
        if (manager == null) manager = (SensorManager) ApplicationLoader.applicationContext.getSystemService(Context.SENSOR_SERVICE);
        if (manager == null) return;
        Sensor sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (sensor != null) {
            try {
                listening = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            } catch (Exception ignored) {
                listening = false;
            }
        }
    }

    private void stop() {
        if (listening && manager != null) manager.unregisterListener(this);
        listening = sensorReady = false;
        lastFrame = lastSensorTime = 0L;
        targetX = 0f;
        targetY = 1f;
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override public void onSensorChanged(SensorEvent event) {
        if (!listening || event.values.length < 3) return;
        final float x = event.values[0], y = event.values[1], z = event.values[2];
        final long now = SystemClock.uptimeMillis();
        if (!sensorReady) {
            ax = x; ay = y; az = z; sensorReady = true;
        } else {
            final float dx = x - ax, dy = y - ay, dz = z - az;
            final float force = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (getOption(1) && force > 8.5f && now - lastShake > 420) {
                level = Math.max(0f, level - Math.min(.25f, .08f + force * .006f));
                agitation = Math.min(1f, agitation + .8f);
                lastShake = now;
            }
            ax += dx * .12f; ay += dy * .12f; az += dz * .12f;
        }
        float gx = -ax, gy = ay;
        switch (rotation) {
            case Surface.ROTATION_90: gx = -ay; gy = -ax; break;
            case Surface.ROTATION_180: gx = ax; gy = -ay; break;
            case Surface.ROTATION_270: gx = ay; gy = ax; break;
        }
        final float magnitude = (float) Math.sqrt(gx * gx + gy * gy);
        // Flat on a table: retain the previous direction rather than amplify sensor noise.
        if (magnitude > 2.2f) {
            targetX = gx / magnitude;
            targetY = gy / magnitude;
        }
        lastSensorTime = now;
    }

    private void resetDrop(int i, float w, float h, boolean scattered) {
        dropX[i] = random.nextFloat() * w;
        dropY[i] = scattered ? random.nextFloat() * h : -random.nextFloat() * h * .22f;
        dropSpeed[i] = AndroidUtilities.dp(570 + random.nextInt(400));
        dropLength[i] = AndroidUtilities.dp(8 + random.nextInt(12));
    }

    private float projection(float x, float y) { return x * nx + y * ny; }

    /** Exact area of the rectangle on the wet side of a gravity-aligned plane. */
    private float areaAt(float plane) {
        int count = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            float a = projection(cornersX[i], cornersY[i]) - plane;
            float b = projection(cornersX[j], cornersY[j]) - plane;
            if (a >= 0f) {
                cutX[count] = cornersX[i]; cutY[count++] = cornersY[i];
            }
            if ((a < 0f && b > 0f) || (a > 0f && b < 0f)) {
                float t = a / (a - b);
                cutX[count] = cornersX[i] + (cornersX[j] - cornersX[i]) * t;
                cutY[count++] = cornersY[i] + (cornersY[j] - cornersY[i]) * t;
            }
        }
        float area = 0f;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            area += cutX[i] * cutY[j] - cutY[i] * cutX[j];
        }
        return Math.abs(area) * .5f;
    }

    private float waterPlane(float w, float h) {
        cornersX[0] = cornersX[3] = 0f;
        cornersX[1] = cornersX[2] = w;
        cornersY[0] = cornersY[1] = 0f;
        cornersY[2] = cornersY[3] = h;
        float low = Math.min(0f, nx * w) + Math.min(0f, ny * h);
        float high = Math.max(0f, nx * w) + Math.max(0f, ny * h);
        float desired = level * w * h;
        for (int i = 0; i < 15; i++) {
            float mid = (low + high) * .5f;
            if (areaAt(mid) > desired) low = mid; else high = mid;
        }
        return (low + high) * .5f;
    }

    public static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!enabled()) return;
        INSTANCE.render(canvas, host, top, bottom);
    }

    private void render(Canvas canvas, View host, float top, float bottom) {
        final float w = host.getWidth(), h = bottom - top;
        if (w <= 0f || h <= 0f) return;
        start(host);
        final long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0L ? 0f : Math.min(.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (lastSensorTime != 0 && now - lastSensorTime > 1000) {
            targetX = 0f; targetY = 1f;
        }
        if (w != lastW || h != lastH) {
            lastW = w; lastH = h;
            for (int i = 0; i < DROP_COUNT; i++) resetDrop(i, w, h, true);
            java.util.Arrays.fill(rippleAge, 10f);
        }
        // Smooth the angle along the shortest arc, including a full 180-degree flip.
        float angle = (float) Math.atan2(ny, nx);
        float target = (float) Math.atan2(targetY, targetX);
        float delta = (float) Math.atan2(Math.sin(target - angle), Math.cos(target - angle));
        angle += delta * Math.min(1f, dt * 6f);
        nx = (float) Math.cos(angle); ny = (float) Math.sin(angle);
        agitation = Math.max(0f, agitation - dt * .52f);
        boolean draining = getOption(2) && targetY < -.72f && sensorReady && now - lastSensorTime < 500;
        level = Math.max(0f, Math.min(.98f, level + dt * (draining ? -.65f : .024f)));
        time += dt;
        final float plane = waterPlane(w, h);
        final float tx = ny, ty = -nx;
        final float span = (float) Math.hypot(w, h) + AndroidUtilities.dp(20);
        for (int i = 0; i < rippleAge.length; i++) rippleAge[i] += dt;
        final int save = canvas.save();
        canvas.translate(0f, top);
        canvas.clipRect(0f, 0f, w, h);

        if (level > .001f) {
            water.rewind(); rim.rewind();
            final float wave = AndroidUtilities.dp(1.7f + agitation * 9f);
            for (int i = 0; i <= 80; i++) {
                final float along = -span + span * 2f * i / 80f;
                float offset = wave * ((float) Math.sin(along / AndroidUtilities.dp(43) + time * 3f) * .65f
                        + (float) Math.sin(along / AndroidUtilities.dp(21) - time * 4f) * .35f);
                for (int j = 0; j < rippleAge.length; j++) {
                    if (rippleAge[j] >= .75f) continue;
                    float distance = Math.abs(along - rippleX[j]);
                    float front = rippleAge[j] * AndroidUtilities.dp(95);
                    float envelope = Math.max(0f, 1f - Math.abs(distance - front) / AndroidUtilities.dp(13));
                    offset += AndroidUtilities.dp(2.2f) * envelope * (1f - rippleAge[j] / .75f);
                }
                final float x = nx * (plane + offset) + tx * along;
                final float y = ny * (plane + offset) + ty * along;
                if (i == 0) { water.moveTo(x, y); rim.moveTo(x, y); }
                else { water.lineTo(x, y); rim.lineTo(x, y); }
            }
            water.lineTo(nx * (plane + span * 3f) + tx * span, ny * (plane + span * 3f) + ty * span);
            water.lineTo(nx * (plane + span * 3f) - tx * span, ny * (plane + span * 3f) - ty * span);
            water.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x5638a9df);
            canvas.drawPath(water, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(AndroidUtilities.dp(1.5f));
            paint.setColor(0xbb9fe8ff);
            canvas.drawPath(rim, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(AndroidUtilities.dp(1f));
        paint.setColor(0x889edaff);
        final float wind = nx * AndroidUtilities.dp(130);
        for (int i = 0; i < DROP_COUNT; i++) {
            float oldX = dropX[i], oldY = dropY[i];
            dropX[i] += wind * dt;
            dropY[i] += dropSpeed[i] * dt;
            final float x = dropX[i], y = dropY[i];
            boolean inside = x >= 0f && x <= w && y >= 0f && y <= h;
            if (level > .001f && inside && projection(x, y) >= plane) {
                if (projection(oldX, oldY) < plane) {
                    rippleX[rippleIndex] = x * tx + y * ty;
                    rippleAge[rippleIndex] = 0f;
                    rippleIndex = (rippleIndex + 1) % rippleAge.length;
                }
                resetDrop(i, w, h, false);
            } else if (y > h + dropLength[i] || x < -AndroidUtilities.dp(30) || x > w + AndroidUtilities.dp(30)) {
                resetDrop(i, w, h, false);
            } else {
                canvas.drawLine(x, y, x - wind * dropLength[i] / dropSpeed[i], y - dropLength[i], paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.restoreToCount(save);
    }
}
