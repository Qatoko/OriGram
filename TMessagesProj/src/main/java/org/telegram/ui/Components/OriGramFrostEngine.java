package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.WeakHashMap;

/** One screen-space frost field shared by the activity, dialogs and media. UI thread only. */
public final class OriGramFrostEngine {
    private static final float SOLID = .72f;
    private static final String[] KEYS = {"enabled", "break_ice", "media"};
    private static final boolean[] options = {false, true, true};
    private static boolean loaded;
    private static int duration = 120, maximum = 100;
    private static int wipeArea = 50, breakArea = 50, breakMode;
    private static int columns, rows, width, height, originX, originY;
    private static final int[] location = new int[2];
    private static final android.graphics.Point screen = new android.graphics.Point();
    private static float[] ice, hold, startFraction, growthRate;
    // Each crystal has nine independent line segments. Cache its unit geometry
    // and batch the growing lines by opacity, without rebuilding vector Paths.
    private static final int CRYSTAL_FLOATS = 36, CRYSTAL_BANDS = 32;
    private static int[] crystalCells, crystalBands;
    private static float[] crystalThresholds, crystalX, crystalY, crystalUnit, crystalLengths, crystalLines;
    private static final int[] bandCounts = new int[CRYSTAL_BANDS], bandOffsets = new int[CRYSTAL_BANDS],
            bandWrite = new int[CRYSTAL_BANDS];
    private static int[] pixels, litPixels;
    private static long lastLighting;
    private static boolean litBitmap;
    private static Bitmap fog;
    private static final RectF target = new RectF();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Path crackPath = new Path();
    private static long lastTick, fadeOutStart, lastFrameSerial = Long.MIN_VALUE;
    private static final long FADE_OUT_MS = 850L;
    static boolean visible() { return enabled() || fadeOutStart != 0L; }
    private static float visibility(long now) {
        if (fadeOutStart == 0L) return enabled() ? 1f : 0f;
        float t = clamp((now - fadeOutStart) / (float) FADE_OUT_MS);
        return 1f - t * t * (3f - 2f * t);
    }
    private static float elapsed, acousticCoverage;
    static float acousticCoverage() { return acousticCoverage * visibility(SystemClock.uptimeMillis()); }
    private static boolean dirty = true, settled;
    private static WeakReference<View> owner;
    private static final WeakHashMap<View, Gesture> gestures = new WeakHashMap<>();
    private static final ArrayList<Crack> cracks = new ArrayList<>();
    private OriGramFrostEngine() {}

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_frost", Context.MODE_PRIVATE);
    }
    private static void load() {
        if (loaded) return;
        SharedPreferences p = prefs();
        for (int i = 0; i < KEYS.length; i++) options[i] = p.getBoolean(KEYS[i], options[i]);
        options[1] = true;
        options[2] = true; // Frost always covers media, regardless of old preferences.
        duration = Math.max(15, Math.min(180, p.getInt("duration", 120)));
        maximum = Math.max(0, Math.min(100, p.getInt("maximum", 100)));
        wipeArea = Math.max(0, Math.min(100, p.getInt("wipe_area", 50)));
        breakArea = Math.max(0, Math.min(100, p.getInt("break_area", 50)));
        breakMode = Math.max(0, Math.min(1, p.getInt("break_mode", 1)));
        loaded = true;
    }
    public static boolean enabled() { return getOption(0); }
    public static boolean getOption(int i) { load(); return options[i]; }
    public static void setOption(int i, boolean value) {
        load();
        if (i != 0 || options[i] == value) return;
        options[i] = value;
        prefs().edit().putBoolean(KEYS[i], value).apply();
        if (value) {
            boolean wasFading = fadeOutStart != 0L;
            fadeOutStart = 0L;
            if (!wasFading) reset();
            else { lastTick = 0L; changed(); }
        } else if (ice != null) {
            fadeOutStart = SystemClock.uptimeMillis();
        }
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    public static int getWipeArea() { load(); return wipeArea; }
    public static int getBreakArea() { load(); return breakArea; }
    public static int getBreakMode() { load(); return breakMode; }
    public static void setBreakMode(int mode) {
        load();
        breakMode = Math.max(0, Math.min(1, mode));
        prefs().edit().putInt("break_mode", breakMode).apply();
    }
    public static void setWipeArea(int v) { load(); wipeArea = Math.max(0, Math.min(100, v)); prefs().edit().putInt("wipe_area", wipeArea).apply(); }
    public static void setBreakArea(int v) { load(); breakArea = Math.max(0, Math.min(100, v)); prefs().edit().putInt("break_area", breakArea).apply(); }
    private static float radiusScale(int v) { return v <= 50 ? .4f + .6f * v / 50f : 1f + 2f * (v - 50) / 50f; }
    public static int getDuration() { load(); return duration; }
    public static int getMaximum() { load(); return maximum; }
    public static void setDuration(int seconds) {
        load();
        duration = Math.max(15, Math.min(180, seconds));
        prefs().edit().putInt("duration", duration).apply();
    }
    public static void setMaximum(int percent) {
        load();
        maximum = Math.max(0, Math.min(100, percent));
        prefs().edit().putInt("maximum", maximum).apply();
        if (ice != null) for (int i = 0; i < ice.length; i++) ice[i] = Math.min(ice[i], maximum / 100f);
        changed();
    }
    public static void reset() {
        // A settings reset can disable frost and reset its parameters together.
        // Preserve the last field until its exit animation finishes.
        if (fadeOutStart != 0L && !enabled()) return;
        if (ice != null) { Arrays.fill(ice, 0); Arrays.fill(hold, 0); }
        elapsed = 0;
        acousticCoverage = 0f;
        lastTick = 0;
        lastFrameSerial = Long.MIN_VALUE;
        cracks.clear();
        changed();
    }
    /** A shake breaks all solid frost at once, independently of the touch mode. */
    static void shake(float force) {
        if (!enabled()) return;
        boolean solid = false;
        if (ice != null) {
            for (float value : ice) {
                if (value >= SOLID) { solid = true; break; }
            }
        }
        if (!solid) return;
        if (ice != null) {
            cracks.clear();
            // Distributed impact traces use the same short-lived crack renderer as taps.
            for (int by = 0; by < 3; by++) {
                for (int bx = 0; bx < 3; bx++) {
                    int cx = Math.min(columns - 1, (int)((bx + .5f) * columns / 3f));
                    int cy = Math.min(rows - 1, (int)((by + .5f) * rows / 3f));
                    if (ice[cy * columns + cx] >= SOLID) {
                        cracks.add(new Crack(cx, cy, Math.max(columns, rows) * .23f));
                    }
                }
            }
            if (cracks.isEmpty() && solid) {
                for (int i = 0; i < ice.length; i++) {
                    if (ice[i] >= SOLID) {
                        cracks.add(new Crack(i % columns + .5f, i / columns + .5f, Math.max(columns, rows) * .35f));
                        break;
                    }
                }
            }
            Arrays.fill(ice, 0f);
            Arrays.fill(hold, 3f);
        }
        elapsed = 0f;
        lastTick = 0L;
        acousticCoverage = 0f;
        OriGramWeatherAudio.iceCrack(Math.min(1f, .65f + force / 40f), .5f);
        changed();
    }

    static void pause() { lastTick = 0; lastFrameSerial = Long.MIN_VALUE; owner = null; cracks.clear(); }
    static boolean needsFrame(long now) {
        return fadeOutStart != 0L || enabled() && (dirty || !cracks.isEmpty() || !settled);
    }
    private static void changed() {
        dirty = true;
        if (settled) lastTick = 0L;
        settled = false;
        View view = owner == null ? null : owner.get();
        if (view != null) view.invalidate();
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    private static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    private static float noise(int n) {
        n ^= n >>> 16; n *= 0x7feb352d; n ^= n >>> 15; n *= 0x846ca68b; n ^= n >>> 16;
        return (n & 0xffff) / 65535f;
    }
    private static void ensureField(View host) {
        OriGramSnowEngine.weatherScreenSize(host, screen);
        int w = screen.x, h = screen.y;
        if (ice != null && w == width && h == height) return;
        float[] oldIce = ice, oldHold = hold;
        int oldColumns = columns, oldRows = rows;
        width = w; height = h;
        originX = originY = 0;
        columns = 48;
        rows = Math.max(24, Math.min(144, Math.round(columns * height / (float) width)));
        ice = new float[columns * rows];
        hold = new float[ice.length];
        pixels = new int[ice.length]; litPixels = new int[ice.length];
        litBitmap = false; lastLighting = 0L;
        fog = Bitmap.createBitmap(columns, rows, Bitmap.Config.ARGB_8888);
        cacheFieldGeometry();
        if (oldIce == null) {
            reset();
        } else {
            for (int y = 0; y < rows; y++) for (int x = 0; x < columns; x++) {
                int oldX = Math.min(oldColumns - 1, x * oldColumns / columns);
                int oldY = Math.min(oldRows - 1, y * oldRows / rows);
                int oldIndex = oldY * oldColumns + oldX, index = y * columns + x;
                ice[index] = oldIce[oldIndex];
                hold[index] = oldHold[oldIndex];
            }
            cracks.clear();
            dirty = true;
            settled = false;
        }
    }
    private static float smooth(float x) {
        float t = clamp(x);
        return t * t * (3f - 2f * t);
    }
    private static void cacheFieldGeometry() {
        startFraction = new float[ice.length];
        growthRate = new float[ice.length];
        for (int y = 0; y < rows; y++) for (int x = 0; x < columns; x++) {
            int i = y * columns + x;
            float edge = Math.min(Math.min(x / (float)(columns - 1), 1f - x / (float)(columns - 1)),
                    Math.min(y / (float)(rows - 1), 1f - y / (float)(rows - 1))) * 2f;
            startFraction[i] = .38f * edge + .035f * noise(i + 13);
            growthRate[i] = 1.65f - .42f * edge;
        }
        int count = ((rows - 1) / 2) * ((columns - 1) / 2);
        crystalCells = new int[count];
        crystalBands = new int[count];
        crystalThresholds = new float[count];
        crystalX = new float[count];
        crystalY = new float[count];
        crystalLengths = new float[count];
        crystalUnit = new float[count * CRYSTAL_FLOATS];
        crystalLines = new float[crystalUnit.length];
        int n = 0, p = 0;
        for (int y = 1; y < rows - 1; y += 2) for (int x = 1; x < columns - 1; x += 2) {
            int i = y * columns + x;
            crystalCells[n] = i;
            crystalThresholds[n] = .34f + noise(i * 3 + 9) * .17f;
            crystalX[n] = x + noise(i * 7) * .7f;
            crystalY[n] = y + noise(i * 7 + 1) * .7f;
            n++;
            double angle = noise(i + 4) * Math.PI * 2;
            for (int k = 0; k < 3; k++) {
                double a = angle + k * Math.PI * 2 / 3;
                float dx = (float)Math.cos(a), dy = (float)Math.sin(a);
                crystalUnit[p++] = 0f; crystalUnit[p++] = 0f;
                crystalUnit[p++] = dx; crystalUnit[p++] = dy;
                for (int side = -1; side <= 1; side += 2) {
                    float bx = dx * .53f, by = dy * .53f;
                    crystalUnit[p++] = bx; crystalUnit[p++] = by;
                    crystalUnit[p++] = bx + (dx - side * dy) * .28f;
                    crystalUnit[p++] = by + (dy + side * dx) * .28f;
                }
            }
        }
    }
    private static void advance(long now) {
        // The global weather scheduler already honors the selected FPS.
        // Multiple windows may draw the same frame; advance it only once.
        long serial = OriGramSnowEngine.weatherFrameSerial();
        if (serial == lastFrameSerial) return;
        lastFrameSerial = serial;
        if (lastTick == 0) { lastTick = now; return; }
        float dt = Math.min(.25f, Math.max(0L, now - lastTick) / 1000f);
        lastTick = now;
        if (settled || dt <= 0f) return;
        elapsed += dt;
        float cap = maximum / 100f, invDuration = 1f / duration;
        boolean updated = false, pending = false;
        for (int i = 0; i < ice.length; i++) {
            float active = dt;
            if (hold[i] > 0f) {
                active = Math.max(0f, dt - hold[i]);
                hold[i] = Math.max(0f, hold[i] - dt);
                if (hold[i] > 0f) { pending = true; continue; }
            }
            if (ice[i] >= cap) continue;
            float delay = duration * startFraction[i];
            active = Math.min(active, Math.max(0f, elapsed - delay));
            if (active <= 0f) { pending = true; continue; }
            float next = Math.min(cap, ice[i] + active * growthRate[i] * invDuration);
            updated |= next != ice[i];
            ice[i] = next;
            pending |= next < cap;
        }
        settled = !pending;
        dirty |= updated;
    }
    private static void rebuild() {
        float total = 0f;
        boolean fogChanged = false;
        for (int i = 0; i < ice.length; i++) {
            float v = ice[i];
            total += v;
            int alpha = Math.round(68f * clamp(v / .4f) + 108f * clamp((v - .4f) / .6f));
            int pixel = (alpha << 24) | 0x00c5e6f4;
            fogChanged |= pixels[i] != pixel;
            pixels[i] = pixel;
        }
        acousticCoverage = total / Math.max(1, ice.length);
        // Upload the small frost bitmap only if a visible pixel changed.
        if (fogChanged) {
            fog.setPixels(pixels, 0, columns, 0, 0, columns, rows);
            litBitmap = false; lastLighting = 0L;
        }
        Arrays.fill(bandCounts, 0);
        for (int n = 0; n < crystalCells.length; n++) {
            float v = ice[crystalCells[n]];
            float appearance = smooth((v - crystalThresholds[n]) / .075f);
            float hard = smooth((v - (SOLID - .07f)) / .14f);
            float alpha = appearance * (108f + 81f * hard);
            int band = Math.round(alpha * (CRYSTAL_BANDS - 1) / 189f);
            crystalBands[n] = band;
            if (band == 0) continue;
            crystalLengths[n] = (.35f + .86f * clamp((v - .3f) / .7f)) * (.55f + .45f * appearance);
            bandCounts[band] += CRYSTAL_FLOATS;
        }
        int offset = 0;
        for (int b = 0; b < CRYSTAL_BANDS; b++) {
            bandOffsets[b] = bandWrite[b] = offset;
            offset += bandCounts[b];
        }
        for (int n = 0; n < crystalCells.length; n++) {
            int band = crystalBands[n];
            if (band == 0) continue;
            int dst = bandWrite[band], src = n * CRYSTAL_FLOATS;
            float x = crystalX[n], y = crystalY[n], len = crystalLengths[n];
            for (int j = 0; j < CRYSTAL_FLOATS; j += 2) {
                crystalLines[dst + j] = x + crystalUnit[src + j] * len;
                crystalLines[dst + j + 1] = y + crystalUnit[src + j + 1] * len;
            }
            bandWrite[band] += CRYSTAL_FLOATS;
        }
        dirty = false;
    }
    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (!visible() || host.getWidth() <= 0 || host.getHeight() <= 0 || bottom <= top) return;
        long now = SystemClock.uptimeMillis();
        float opacity = visibility(now);
        if (!enabled() && opacity <= .001f) {
            fadeOutStart = 0L;
            reset();
            return;
        }
        ensureField(host);
        if (owner == null || owner.get() != host) owner = new WeakReference<>(host);
        if (enabled()) advance(now);
        if (dirty) rebuild();
        float flash = OriGramStormEngine.flash();
        if (flash > .001f && (lastLighting == 0L || now-lastLighting >= 32L)) {
            for (int i=0;i<pixels.length;i++) {
                float lit = OriGramStormEngine.lightAt((i%columns+.5f)*width/columns+originX, (i/columns+.5f)*height/rows+originY);
                int alpha = Math.min(255, Math.round((pixels[i]>>>24)*(1f+.48f*lit)));
                litPixels[i] = (alpha<<24) | (OriGramStormEngine.litColor(pixels[i], lit) & 0x00ffffff);
            }
            fog.setPixels(litPixels,0,columns,0,0,columns,rows); litBitmap=true; lastLighting=now;
        } else if (flash <= .001f && litBitmap) {
            fog.setPixels(pixels,0,columns,0,0,columns,rows); litBitmap=false; lastLighting=0L;
        }
        OriGramSnowEngine.weatherLocation(host, location);
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        if (opacity < .999f) canvas.saveLayerAlpha(0f, top, host.getWidth(), bottom, Math.round(255f * opacity));
        canvas.translate(originX - location[0], originY - location[1]);
        canvas.scale(width / (float)columns, height / (float)rows);
        target.set(0, 0, columns, rows);
        paint.setStyle(Paint.Style.FILL); paint.setColor(0xffffffff);
        canvas.drawBitmap(fog, null, target, paint);
        paint.setStyle(Paint.Style.STROKE);
        for (int b = 1; b < CRYSTAL_BANDS; b++) {
            if (bandCounts[b] == 0) continue;
            float alpha = 189f * b / (CRYSTAL_BANDS - 1);
            float hard = clamp((alpha - 108f) / 81f);
            paint.setStrokeWidth(.075f + .025f * hard);
            paint.setColor(OriGramStormEngine.litColor(0xffe8f9ff, flash));
            float flashGain = alpha <= 108f ? 90f * alpha / 108f : 90f - 24f * hard;
            paint.setAlpha(Math.min(255, Math.round(alpha + flashGain * flash)));
            canvas.drawLines(crystalLines, bandOffsets[b], bandCounts[b], paint);
        }
        for (int i = cracks.size() - 1; i >= 0; i--) {
            Crack crack = cracks.get(i);
            float age = (now - crack.time) / 720f;
            if (age >= 1) { cracks.remove(i); continue; }
            drawCrack(canvas, crack, age);
        }
        canvas.restoreToCount(save);
    }
    private static void drawCrack(Canvas c, Crack crack, float age) {
        crackPath.rewind();
        float progress = Math.min(1f, .32f + age * 5f);
        for (int i = 0; i < 7; i++) {
            double angle = i * Math.PI * 2 / 7 + noise(crack.seed + i) * .42;
            float dx = (float)Math.cos(angle), dy = (float)Math.sin(angle);
            float r = crack.radius * (.72f + noise(crack.seed + i * 11) * .45f) * progress;
            float mx = crack.x + dx * r * .46f - dy * .35f;
            float my = crack.y + dy * r * .46f + dx * .35f;
            crackPath.moveTo(crack.x, crack.y); crackPath.lineTo(mx, my);
            crackPath.lineTo(crack.x + dx * r, crack.y + dy * r);
            crackPath.moveTo(mx, my);
            crackPath.lineTo(mx + (dx + dy) * r * .27f, my + (dy - dx) * r * .27f);
        }
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(.12f);
        paint.setColor((Math.round(235 * (1f - age)) << 24) | 0x00f0faff);
        c.drawPath(crackPath, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 9; i++) {
            double a = noise(crack.seed + 20 + i) * Math.PI * 2;
            float r = crack.radius * (.20f + age * (.4f + noise(crack.seed + i + 50)));
            float x = crack.x + (float)Math.cos(a) * r, y = crack.y + (float)Math.sin(a) * r;
            c.drawCircle(x, y, .09f + noise(i + 100) * .11f, paint);
        }
    }
    private static final class Crack {
        final float x, y, radius; final long time; final int seed;
        Crack(float x, float y, float radius) {
            this.x = x; this.y = y; this.radius = radius;
            time = SystemClock.uptimeMillis(); seed = (int)time;
        }
    }
    private static final class Gesture {
        float downX, downY, x, y; long lastTouchTime; boolean blocked, solid, moved;
    }
    static boolean solidAt(View host, float screenX, float screenY) {
        if (!enabled() || ice == null) return false;
        return frostAtScreen(screenX, screenY) >= SOLID;
    }

    static float frostAtScreen(float screenX, float screenY) {
        if (!enabled() || ice == null || width <= 0 || height <= 0) return 0f;
        return value((screenX - originX) * columns / width, (screenY - originY) * rows / height);
    }

    private static float value(float x, float y) {
        if (x < 0 || y < 0 || x >= columns || y >= rows) return 0f;
        return ice[(int)y * columns + (int)x];
    }
    private static float clear(float x, float y, float radius, boolean smash) {
        float removed = 0f;
        int left = Math.max(0, (int)Math.floor(x - radius * 1.3f));
        int right = Math.min(columns - 1, (int)Math.ceil(x + radius * 1.3f));
        int top = Math.max(0, (int)Math.floor(y - radius * 1.3f));
        int bottom = Math.min(rows - 1, (int)Math.ceil(y + radius * 1.3f));
        for (int yy = top; yy <= bottom; yy++) {
            for (int xx = left; xx <= right; xx++) {
                int i = yy * columns + xx;
                if (!smash && ice[i] >= SOLID) continue;
                float dx = xx + .5f - x, dy = yy + .5f - y;
                float distance = (float)Math.sqrt(dx * dx + dy * dy);
                float r = radius * (smash ? .83f + noise(i + 7) * .34f : 1f);
                if (distance > r) continue;
                float remaining = clamp((distance / r - .65f) / .35f);
                float old = ice[i];
                ice[i] *= remaining;
                removed += old - ice[i];
                hold[i] = smash ? 3f : 1.3f;
            }
        }
        dirty = true;
        return removed;
    }
    private static float wipe(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float removed = 0f;
        int steps = Math.max(1, Math.min(160, (int)Math.ceil(Math.sqrt(dx*dx + dy*dy) * 2)));
        for (int i = 0; i <= steps; i++) {
            float t = i / (float)steps;
            removed += clear(x0 + dx*t, y0 + dy*t, 2.2f * radiusScale(wipeArea), false);
        }
        return removed;
    }
    private static void smash(float x, float y) {
        float scale = radiusScale(breakArea);
        clear(x, y, 4.4f * scale, true);
        if (cracks.size() >= 6) cracks.remove(0);
        cracks.add(new Crack(x, y, 5.2f * scale));
        OriGramWeatherAudio.iceCrack(Math.min(1f, scale * .55f), x / Math.max(1f, columns));
    }
    /** Follow the path through solid ice, breaking only newly encountered frozen areas. */
    private static void smashAlong(View host, float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float distance = (float)Math.hypot(dx, dy);
        if (distance < .2f || width <= 0 || height <= 0 || columns <= 0 || rows <= 0) return;
        int steps = Math.max(1, (int)Math.ceil(distance / Math.max(.45f, radiusScale(breakArea))));
        for (int i = 1; i <= steps; i++) {
            float t = i / (float)steps;
            float x = x0 + dx*t, y = y0 + dy*t;
            if (x < 0 || y < 0 || x >= columns || y >= rows) continue;
            float sx = originX + x * width / columns, sy = originY + y * height / rows;
            if (solidAt(host, sx, sy)) smash(x,y);
        }
    }

    /** Break at initial contact in both modes; optionally continue through solid ice on a swipe. */
    public static boolean onTouch(View host, MotionEvent event) {
        if (!OriGramSnowEngine.allowsWeatherHost(host)
                || !OriGramSnowEngine.effectAllowedOn(OriGramSnowEngine.FROST, host)) return false;
        int action = event.getActionMasked();
        Gesture g = gestures.get(host);
        if (action == MotionEvent.ACTION_DOWN) {
            gestures.remove(host);
            if (!enabled() || ice == null || owner == null || owner.get() != host) return false;
            float x = (OriGramSnowEngine.weatherTouchX(host, event) - originX) * columns / width;
            float y = (OriGramSnowEngine.weatherTouchY(host, event) - originY) * rows / height;
            g = new Gesture();
            g.downX = OriGramSnowEngine.weatherTouchX(host, event); g.downY = OriGramSnowEngine.weatherTouchY(host, event); g.lastTouchTime = event.getEventTime();
            g.x = x; g.y = y; g.solid = solidAt(host, OriGramSnowEngine.weatherTouchX(host, event), OriGramSnowEngine.weatherTouchY(host, event));
            g.blocked = g.solid && getOption(1);
            gestures.put(host, g);
            if (g.solid) { smash(x,y); changed(); }
            else { clear(x, y, 2.2f * radiusScale(wipeArea), false); changed(); }
            return g.blocked;
        }
        if (g == null) return false;
        boolean blocked = g.blocked;
        if (action == MotionEvent.ACTION_CANCEL) { OriGramWeatherAudio.frostMotion(0f); gestures.remove(host); return blocked; }
        float dx = OriGramSnowEngine.weatherTouchX(host, event) - g.downX, dy = OriGramSnowEngine.weatherTouchY(host, event) - g.downY;
        float slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
        if (dx * dx + dy * dy > slop * slop || action == MotionEvent.ACTION_POINTER_DOWN) g.moved = true;
        if (enabled() && ice != null && owner != null && owner.get() == host) {
            float x = (OriGramSnowEngine.weatherTouchX(host, event) - originX) * columns / width;
            float y = (OriGramSnowEngine.weatherTouchY(host, event) - originY) * rows / height;
            if (action == MotionEvent.ACTION_MOVE && (!g.solid || breakMode == 1) && event.getPointerCount() == 1) {
                float speed = (float)Math.hypot((x-g.x)*width/columns, (y-g.y)*height/rows) * 1000f / Math.max(8L, event.getEventTime()-g.lastTouchTime);
                if (breakMode == 1) smashAlong(host, g.x, g.y, x, y);
                float removed = wipe(g.x, g.y, x, y);
                OriGramWeatherAudio.frostMotion(removed > .005f ? Math.min(1f, speed / Math.max(1, AndroidUtilities.dp(650))) : 0f);
                g.x = x; g.y = y; g.lastTouchTime = event.getEventTime(); changed();
            }
        }
        if (action == MotionEvent.ACTION_UP) { OriGramWeatherAudio.frostMotion(0f); gestures.remove(host); }
        return blocked;
    }
}
