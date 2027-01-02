package org.telegram.ui.Components;

import org.telegram.ui.ActionBar.Theme;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import android.view.Choreographer;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AndroidUtilities;

import java.util.ArrayList;
import java.lang.ref.WeakReference;
import java.util.Random;

/** Decorative, opt-in winter effects. One shared snowfall simulation; no touch interception. */
public final class OriGramSnowEngine {
    private static final String[] KEYS = {"enabled", "fall", "caps", "posts", "messages", "fall_over_messages", "shake_caps", "media_viewer", "regrow_caps"};
    private static final boolean[] options = {false, false, false, false, false, false, true, false, false};
    private static boolean loaded;
    private static boolean garlandEnabled;
    // Preserve the former mean brightness, without a dedicated animation clock.
    private static final float GARLAND_BRIGHTNESS = .76f;
    public static final int DECOR_AVATARS = 1, DECOR_ROUND = 2, DECOR_CAPSULES = 4, DECOR_ALL = DECOR_AVATARS | DECOR_ROUND | DECOR_CAPSULES;
    public static final int DECOR_MESSAGES = 8, DECOR_POSTS = 16, DECOR_CONTENT = DECOR_MESSAGES | DECOR_POSTS,
            FESTIVE_ALL = DECOR_ALL | DECOR_CONTENT;
    private static int garlandPalette, garlandPlacement, garlandDensity = 100;
    private static boolean accentSnow;
    public static final int SNOW_TARGETS_ALL = DECOR_ROUND | DECOR_CAPSULES;
    private static int snowTargets = SNOW_TARGETS_ALL;
    private static boolean pineEnabled;
    private static int pinePlacement, pineDensity = 100, pinePalette;
    private static final boolean decorOverSnow = true;
    private static boolean garlandAround, pineAround;
    private static int lastWeatherTab, lastWeatherEffect;
    private static int intensity = 100, shakeAction = 1, particleType = 1, capGrowthSpeed = 50;
    private static float fallFadeFrom, fallFadeTo;
    private static long fallFadeStart, fallFadeDuration = 450L;
    private static boolean initialCapGrowth;
    private static boolean tiltEnabled = true;
    private static float tiltX, tiltY = 1f;
    private static int gestureStrength = 200, fallSpeed = 200;
    private static int frameRateMode = 1; // legacy IDs 0: 30, 1: 60, 2: display; new fixed modes use their FPS
    private static final OriGramSnowEngine GLOBAL_FALL = new OriGramSnowEngine();
    private static final java.util.WeakHashMap<View, OriGramSnowEngine> surfaces = new java.util.WeakHashMap<>();
    private static WeakReference<View> cameraOwner;

    // The global snowfall is painted after the UI. Cut out the actual capsule
    // silhouettes so flakes appear behind those controls, not on their labels.
    private static final java.util.WeakHashMap<Object, FallOccluder> fallOccluders = new java.util.WeakHashMap<>();
    private static final android.graphics.Matrix maskMatrix = new android.graphics.Matrix();
    private static final android.graphics.Path maskPath = new android.graphics.Path();
    private static final int[] maskOrigin = new int[2], windowOrigin = new int[2];
    private static final float[] maskZero = new float[2];

    private static final class FallOccluder {
        WeakReference<View> owner;
        final Path path = new Path();
        final android.graphics.RectF bounds = new android.graphics.RectF();
        float leftRadius, rightRadius;
        boolean custom;
    }

    public static void clearFallOccluder(Object key) {
        fallOccluders.remove(key);
    }

    public static void registerFallOccluder(Object key, View owner, float left, float top,
                                            float right, float bottom, float lr, float rr, Path contour) {
        // Only the two explicitly registered bottom capsules occlude snowfall.
        // Individual buttons, folder tabs and avatars retain the original layering.
        if (!(owner instanceof org.telegram.ui.Components.chat.ChatInputViewsContainer)
                && !(owner instanceof org.telegram.ui.MainTabsLayout)) {
            clearFallOccluder(key);
            return;
        }
        registerFallMask(key, owner, left, top, right, bottom, lr, rr, contour);
    }

    /** Sheets block falling flakes, independently of their decorative snow caps. */
    public static void registerSheetFallOccluder(View owner, float left, float top,
                                                 float right, float bottom, float radius) {
        registerFallMask(owner, owner, left, top, right, bottom, radius, radius, null);
    }

    private static void registerFallMask(Object key, View owner, float left, float top,
                                         float right, float bottom, float lr, float rr, Path contour) {
        if (key == null || owner == null || right <= left || bottom <= top) {
            clearFallOccluder(key);
            return;
        }
        // Keep registrations even with snowfall disabled: cached RenderNodes
        // may not redraw their contents when the effect is switched back on.
        FallOccluder mask = fallOccluders.get(key);
        if (mask == null) {
            mask = new FallOccluder();
            fallOccluders.put(key, mask);
        }
        if (mask.owner == null || mask.owner.get() != owner) mask.owner = new WeakReference<>(owner);
        final boolean custom = contour != null;
        if (custom) {
            mask.path.set(contour);
        } else if (mask.custom || mask.bounds.left != left || mask.bounds.top != top
                || mask.bounds.right != right || mask.bounds.bottom != bottom
                || mask.leftRadius != lr || mask.rightRadius != rr || mask.path.isEmpty()) {
            mask.path.rewind();
            final float maxRadius = Math.min(right - left, bottom - top) / 2f;
            final float l = Math.max(0, Math.min(lr, maxRadius));
            final float r = Math.max(0, Math.min(rr, maxRadius));
            mask.bounds.set(left, top, right, bottom);
            mask.path.addRoundRect(mask.bounds, new float[]{l,l,r,r,r,r,l,l}, Path.Direction.CW);
        }
        mask.bounds.set(left, top, right, bottom);
        mask.leftRadius = lr;
        mask.rightRadius = rr;
        mask.custom = custom;
    }

    private static void clipBehindCapsules(Canvas canvas, View host) {
        host.getLocationOnScreen(windowOrigin);
        final View root = host.getRootView();
        for (FallOccluder mask : fallOccluders.values()) {
            final View owner = mask.owner == null ? null : mask.owner.get();
            if (owner == null || !owner.isAttachedToWindow() || !owner.isShown()
                    || owner.getRootView() != root || owner.getAlpha() <= .02f) continue;
            // Re-evaluate the view transform even if its display list is cached.
            maskMatrix.reset();
            boolean visible = true;
            for (View v = owner; v != null; ) {
                if (v.getAlpha() <= .02f) { visible = false; break; }
                maskMatrix.postConcat(v.getMatrix());
                final android.view.ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
            }
            if (!visible) continue;
            owner.getLocationOnScreen(maskOrigin);
            maskZero[0] = maskZero[1] = 0f;
            maskMatrix.mapPoints(maskZero);
            maskMatrix.postTranslate(maskOrigin[0] - windowOrigin[0] - maskZero[0],
                    maskOrigin[1] - windowOrigin[1] - maskZero[1]);
            mask.path.transform(maskMatrix, maskPath);
            if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutPath(maskPath);
            else canvas.clipPath(maskPath, android.graphics.Region.Op.DIFFERENCE);
        }
    }

    // One display-synchronised clock for all visible snowfall surfaces.
    private static final java.util.WeakHashMap<View, Long> fallHosts = new java.util.WeakHashMap<>();
    private static boolean fallFramePosted;
    private static long nextFallFrameNanos, fallFrameSerial, lastWeatherHostAt;
    static long weatherFrameSerial(){return fallFrameSerial;}
    private static final Choreographer.FrameCallback FALL_FRAME = OriGramSnowEngine::onFallFrame;

    private static void registerFallHost(View host) {
        lastWeatherHostAt = SystemClock.uptimeMillis();
        OriGramWeatherAudio.hostSeen();
        fallHosts.put(host, lastWeatherHostAt);
        if (!fallFramePosted) {
            fallFramePosted = true;
            nextFallFrameNanos = 0;
            Choreographer.getInstance().postFrameCallback(FALL_FRAME);
        }
    }

    private static void onFallFrame(long frameTimeNanos) {
        fallFramePosted = false;
        if ((!fallVisible() && !OriGramFloodEngine.enabled() && !shakeCapsEnabled() && !recoveringGlobalCaps() && activeLocalCaps.isEmpty() && !OriGramStormEngine.enabled() && !OriGramStormEngine.hasScorches() && !OriGramFrostEngine.visible() && !OriGramLeafEngine.visible() && !OriGramFogEngine.visible() && !OriGramFireworksEngine.enabled() && !effectEnabled(NATIVE_SNOW) && !effectEnabled(NATIVE_FIREWORKS)) || cameraActive() || ApplicationLoader.mainInterfacePaused) {
            fallHosts.clear();
            OriGramFloodEngine.pause();
            OriGramStormEngine.pause();
            OriGramFrostEngine.pause();
            OriGramLeafEngine.pause();
            OriGramFogEngine.pause();
            OriGramFireworksEngine.pause();
            OriGramWeatherMediaFilter.clear();
            if (ApplicationLoader.mainInterfacePaused || cameraActive()) OriGramWeatherAudio.pause();
            else OriGramWeatherAudio.fadeWeather();
            GLOBAL_FALL.pause();
            nextFallFrameNanos = 0;
            return;
        }
        final long now = SystemClock.uptimeMillis();
        if (!settingsPreviewActive()) OriGramWeatherMediaFilter.update(now);
        // Do not allocate new audio while waiting for the next visible host.
        if(now-lastWeatherHostAt<=500L)OriGramWeatherAudio.warmActiveEffects(now);
        final int fps = frameRateFps(frameRateMode);
        final long interval = fps == 0 ? 0L : Math.round(1000000000.0 / fps);
        final boolean due = interval == 0 || nextFallFrameNanos == 0
                || frameTimeNanos + 1000000L >= nextFallFrameNanos;
        final boolean capChanged = due && advanceCapCover(now);
        if (due) advanceLocalCaps(now);
        if (due) {
            ++fallFrameSerial;
            if (interval == 0) nextFallFrameNanos = 0;
            else if (nextFallFrameNanos == 0 || frameTimeNanos - nextFallFrameNanos > interval) {
                nextFallFrameNanos = frameTimeNanos + interval;
            } else {
                nextFallFrameNanos += interval;
            }
        }
        // All windows share one animation clock and one decision per frame.
        final boolean animate = due && (fallVisible() || OriGramFloodEngine.enabled()
                || OriGramStormEngine.needsFrame(now) || OriGramFrostEngine.needsFrame(now)
                || OriGramLeafEngine.visible() || OriGramFogEngine.visible() || OriGramFireworksEngine.needsFrame(now)
                || capChanged || !activeLocalCaps.isEmpty());
        final java.util.Iterator<java.util.Map.Entry<View, Long>> it = fallHosts.entrySet().iterator();
        while (it.hasNext()) {
            final java.util.Map.Entry<View, Long> entry = it.next();
            final View host = entry.getKey();
            if (host == null || !host.isAttachedToWindow() || !host.isShown()
                    || host.getWindowVisibility() != View.VISIBLE || now - entry.getValue() > 500) {
                it.remove();
            } else if (due && (animate || now - entry.getValue() >= 250L)) {
                host.invalidate();
            }
        }
        if (!fallHosts.isEmpty() || (lastWeatherHostAt != 0L && now - lastWeatherHostAt < 1000L)) {
            fallFramePosted = true;
            Choreographer.getInstance().postFrameCallback(FALL_FRAME);
        } else {
            OriGramFloodEngine.pause();
            OriGramStormEngine.pauseForHostTransfer();
            OriGramFrostEngine.pause();
            OriGramLeafEngine.pause();
            OriGramFogEngine.pause();
            OriGramFireworksEngine.pause();
            OriGramWeatherMediaFilter.clear();
            if (ApplicationLoader.mainInterfacePaused || cameraActive()) OriGramWeatherAudio.pause();
            else OriGramWeatherAudio.suspendWeather();
            GLOBAL_FALL.pause();
            nextFallFrameNanos = 0;
        }
    }
    public static boolean avatarDecorEnabled() {
        return pineAvatarsEnabled() || garlandAvatarsEnabled();
    }

    public static void drawAvatarDecoration(Canvas canvas, org.telegram.messenger.ImageReceiver receiver,
                                            View host, float left, float top, float width, float height,
                                            float cornerRadius, float alpha) {
        drawCachedAvatarDecoration(canvas, receiver, host, left, top, width, height, cornerRadius, alpha, false,
                receiver.getOriGramDecorationFrameIndex());
    }

    public static void drawPreviewAvatarDecoration(Canvas canvas, org.telegram.messenger.ImageReceiver receiver,
                                                    View host, float left, float top, float size, boolean live) {
        drawCachedAvatarDecoration(canvas, receiver, host, left, top, size, size,
                receiver.getRoundRadius()[0], 1f, !live, receiver.getOriGramDecorationFrameIndex());
    }

    private static void drawCachedAvatarDecoration(Canvas canvas, org.telegram.messenger.ImageReceiver receiver,
            View host, float left, float top, float width, float height, float radius, float alpha,
            boolean frozen, int frame) {
        if (!avatarDecorEnabled() || host == null || width < dp(20) || height < dp(20)
                || width > dp(180) || Math.abs(width-height)>Math.min(width,height)*.12f
                || alpha <= .01f || cameraActive() || ApplicationLoader.mainInterfacePaused
                || android.os.Looper.myLooper()!=android.os.Looper.getMainLooper()
                || (!frozen && (!host.isAttachedToWindow() || !allowsCapOwner(host)))
                || (frozen && settingsPreviewActive())) return;
        watch(host);
        final float opacity = Math.max(0f, Math.min(1f,alpha)) * (frozen ? 1f : editorScreenAlpha());
        if (opacity <= .002f) return;
        final boolean pine = pineAvatarsEnabled(), lights = garlandAvatarsEnabled();
        final int accent = lights && garlandPalette==1 ? OriGramDecorColors.color(OriGramDecorColors.GARLAND) : 0;
        final int pineAccent = pine && pinePalette==6 ? OriGramDecorColors.color(OriGramDecorColors.PINE) : 0;
        AvatarDecorCache.draw(canvas, host, receiver.getOriGramAvatarShape(), frame, left, top,
                width, height, radius, opacity, pine ? pineDensity : 0, pine ? pinePalette : 0,
                lights ? garlandDensity : 0, lights ? garlandPalette : 0, accent, pineAccent);
    }

    // Real screen-space displacement, accumulated once per snowfall frame.
    private static float windX, windY, pendingX, pendingY;
    private static long lastMotionInput;
    private static boolean capsMoving;
    private static final java.util.WeakHashMap<View, MotionPosition> positions = new java.util.WeakHashMap<>();

    private static final class MotionPosition {
        float x, y;
        long time;
    }

    private static float clamp(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    private static boolean motionEnabled() {
        return (fallEnabled() && gestureStrength > 0 || OriGramLeafEngine.enabled() || OriGramFogEngine.enabled()) && !ApplicationLoader.mainInterfacePaused && !cameraActive();
    }

    private static void resetMotion() {
        windX = windY = pendingX = pendingY = 0f;
        lastMotionInput = 0;
        capsMoving = false;
        positions.clear();
    }

    public static void onContentScroll(View host, int dx, int dy) {
        // Mask geometry must track the display refresh even if the frost field itself
        // is static or the user selected a lower weather animation frame rate.
        if (host != null && (dx != 0 || dy != 0) && liveContentMasks.containsKey(host) && needsContentMasks()) {
            for (View target : fallHosts.keySet()) {
                if (target != null && target.isShown() && target.getRootView() == host.getRootView()) {
                    target.invalidate();
                }
            }
        }
        // RecyclerView reports consumed scroll offsets, opposite the visible content.
        onContentMove(host, -dx, -dy);
    }

    public static void onContentMove(View host, float dx, float dy) {
        if ((dx == 0f && dy == 0f) || host == null || !allowsWeatherHost(host) || !motionEnabled()
                || !host.isAttachedToWindow() || !host.isShown()
                || host.getWindowVisibility() != View.VISIBLE || !host.hasWindowFocus()) return;
        if (effectAllowedOn(LEAVES, host)) OriGramLeafEngine.scroll(dx, dy);
        if (effectAllowedOn(FOG, host)) OriGramFogEngine.scroll(dx, dy);
        if (!effectAllowedOn(SNOW, host) || !fallEnabled() || gestureStrength == 0) return;
        final long now = SystemClock.uptimeMillis();
        if (now - lastMotionInput > 120) pendingX = pendingY = 0f;
        lastMotionInput = now;
        final float strength = gestureStrength / 100f * 1.4f;
        pendingX += dx * .23f * strength;
        pendingY += dy * .18f * strength;
    }

    public static void onContentPosition(View host, float x, float y) {
        if (host == null || !allowsWeatherHost(host) || !motionEnabled()) return;
        final long now = SystemClock.uptimeMillis();
        MotionPosition p = positions.get(host);
        if (p == null) {
            p = new MotionPosition();
            positions.put(host, p);
        } else if (now - p.time <= 150) {
            final float dx = x - p.x, dy = y - p.y;
            if (Math.abs(dx) <= Math.max(dp(48), host.getWidth() * .45f)
                    && Math.abs(dy) <= Math.max(dp(48), host.getHeight() * .45f)) {
                onContentMove(host, dx, dy);
            }
        }
        p.x = x;
        p.y = y;
        p.time = now;
    }

    private static void updateCapMotion(float dx, float dy, float dt) {
        windX = dt > 0f ? dx / dt : 0f;
        windY = dt > 0f ? dy / dt : 0f;
        final boolean moving = capsEnabled() && (dx != 0f || dy != 0f);
        if (moving || capsMoving) {
            for (int i = watchers.size() - 1; i >= 0; i--) {
                final View view = watchers.get(i).get();
                if (view == null) watchers.remove(i);
                else if (view.isAttachedToWindow() && view.isShown()
                        && view.getWindowVisibility() == View.VISIBLE) view.postInvalidateOnAnimation();
            }
        }
        capsMoving = moving;
    }

    private static void deformCap(Canvas canvas, float width) {
        if (!fallEnabled() || width <= 0f || (windX == 0f && windY == 0f)) return;
        // Keep the snow attached: at most half a dp of lean, no sliding.
        final float lean = clamp(windX / dp(240), 1f) * dp(.45f);
        final float squash = 1f + clamp(windY / dp(190), 1f) * .045f;
        canvas.translate(0, -lean);
        canvas.skew(0f, lean * 2f / width);
        canvas.scale(1f, squash);
    }
    private static final ArrayList<WeakReference<View>> watchers = new ArrayList<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_snow", 0);
    }

    private static void load() {
        if (loaded) return;
        final SharedPreferences p = prefs();
        if (!p.getBoolean("independent_effects", false)) {
            final boolean wasEnabled = p.getBoolean("enabled", false);
            options[1] = wasEnabled && p.getBoolean("fall", true);
            options[2] = wasEnabled && p.getBoolean("caps", true);
            p.edit().putBoolean("fall", options[1]).putBoolean("caps", options[2])
                    .putBoolean("independent_effects", true).apply();
        } else {
            options[1] = p.getBoolean("fall", false);
            options[2] = p.getBoolean("caps", false);
        }
        options[3] = p.getBoolean("posts", false);
        options[4] = p.getBoolean("messages", false);
        options[5] = p.getBoolean("fall_over_messages", false);
        options[6] = p.getBoolean("shake_caps", true);
        shakeAction = Math.max(0, Math.min(2, p.getInt("snow_shake_action", options[6] ? 1 : 0)));
        accentSnow = !OriGramDecorColors.isDefault(OriGramDecorColors.SNOW);
        tiltEnabled = p.getBoolean("tilt_enabled", true);
        garlandEnabled = p.getBoolean("garland_enabled", false);
        garlandPlacement = readDecorTargets(p, "garland");
        if (p.contains("garland_targets") && p.getInt("garland_targets", FESTIVE_ALL) != garlandPlacement) {
            p.edit().putInt("garland_targets", garlandPlacement).apply();
        }
        garlandDensity = Math.max(25, Math.min(200, p.getInt("garland_density", 100)));
        final int oldSnowTargets = p.getInt("snow_targets", SNOW_TARGETS_ALL);
        snowTargets = oldSnowTargets & SNOW_TARGETS_ALL;
        if (oldSnowTargets != snowTargets || p.contains("avatar_decoration") || p.contains("decor_hat_layer") || p.contains("decor_over_hat")) {
            p.edit().putInt("snow_targets", snowTargets).remove("avatar_decoration")
                    .remove("decor_hat_layer").remove("decor_over_hat").apply();
        }
        garlandPalette = OriGramDecorColors.isDefault(OriGramDecorColors.GARLAND) ? 2 : 1;
        pineEnabled = p.getBoolean("pine_enabled", false);
        pinePlacement = readDecorTargets(p, "pine");
        if (p.contains("pine_targets") && p.getInt("pine_targets", FESTIVE_ALL) != pinePlacement) {
            p.edit().putInt("pine_targets", pinePlacement).apply();
        }
        pinePalette = OriGramDecorColors.isDefault(OriGramDecorColors.PINE) ? 0 : 6;
        pineDensity = Math.max(100, Math.min(170, p.getInt("pine_density", 130)));
        garlandAround = p.getBoolean("garland_around", false);
        pineAround = p.getBoolean("pine_around", false);
        lastWeatherTab = Math.max(0, Math.min(8, p.getInt("last_weather_tab", 6)));
        lastWeatherEffect = Math.max(0, Math.min(5, p.getInt("last_weather_effect", 0)));
        particleType = Math.max(0, Math.min(2, p.getInt("particle_type", 1)));
        capGrowthSpeed = Math.max(1, Math.min(100, p.getInt("cap_growth_speed", 50)));
        fallFadeTo = options[1] ? 1f : 0f;
        fallFadeStart = SystemClock.uptimeMillis();
        options[7] = p.getBoolean("media_viewer", false);
        options[8] = p.getBoolean("regrow_caps", false);
        options[0] = options[1] || options[2] || options[3] || options[4];
        int legacyIntensity = p.getInt("intensity", 1);
        intensity = Math.max(10, Math.min(300, p.getInt("intensity_percent",
                legacyIntensity == 0 ? 60 : legacyIntensity == 2 ? 170 : 100)));
        if (!p.contains("intensity_percent")) p.edit().putInt("intensity_percent", intensity).apply();
        boolean messageCaps = options[3] || options[4];
        if (options[3] != options[4]) p.edit().putBoolean("posts", messageCaps).putBoolean("messages", messageCaps).apply();
        options[3] = options[4] = messageCaps;
        gestureStrength = Math.max(0, Math.min(500, p.getInt("gesture_strength", 200)));
        fallSpeed = Math.max(25, Math.min(1000, p.getInt("fall_speed", 200)));
        frameRateMode = normalizeFrameRateMode(p.getInt("frame_rate_mode", 1), getMaxDisplayRefreshRate(ApplicationLoader.applicationContext));
        loaded = true;
    }

    public static boolean getOption(int option) {
        load();
        return options[option];
    }

    public static void setOption(int option, boolean enabled) {
        load();
        boolean oldFall = options[1], oldCaps = hasSnowCaps();
        if (option == 0) {
            options[1] = options[2] = options[3] = options[4] = enabled;
            prefs().edit().putBoolean(KEYS[1], enabled).putBoolean(KEYS[2], enabled)
                    .putBoolean(KEYS[3], enabled).putBoolean(KEYS[4], enabled).apply();
        } else if (option == 3 || option == 4) {
            options[3] = options[4] = enabled;
            prefs().edit().putBoolean(KEYS[3], enabled).putBoolean(KEYS[4], enabled).apply();
        } else {
            options[option] = enabled;
            prefs().edit().putBoolean(KEYS[option], enabled).apply();
        }
        options[0] = options[1] || options[2] || options[3] || options[4];
        if (!hasSnowCaps()) resetCapCover();
        else if (!oldCaps) { capCover = 0f; initialCapGrowth = true; lastCoverFrame = 0L; }
        if (oldFall != options[1]) {
            long now = SystemClock.uptimeMillis();
            fallFadeFrom = fallVisibility(now); fallFadeTo = options[1] ? 1f : 0f;
            fallFadeStart = now; fallFadeDuration = options[1] ? 450L : 320L;
        }
        GLOBAL_FALL.pause();
        resetMotion();
        invalidateWatchers();
    }

    // Legacy 0/1/2 = everywhere/capsules/circles (including avatars).
    private static int normalizeFestiveTargets(int value) {
        value &= FESTIVE_ALL;
        if ((value & DECOR_CONTENT) != 0) value |= DECOR_CONTENT;
        return value;
    }

    private static int readDecorTargets(SharedPreferences p, String key) {
        if (p.contains(key + "_targets")) return normalizeFestiveTargets(p.getInt(key + "_targets", FESTIVE_ALL & ~DECOR_AVATARS));
        // Avatar decoration is opt-in for the experimental cached renderer.
        if (!p.contains(key + "_placement")) return FESTIVE_ALL & ~DECOR_AVATARS;
        int previous = p.getInt(key + "_placement", 0);
        return previous == 1 ? DECOR_CAPSULES : previous == 2 ? DECOR_ROUND : DECOR_ALL & ~DECOR_AVATARS;
    }

    public static boolean garlandEnabled() { load(); return garlandEnabled; }
    public static boolean garlandCapsulesEnabled() { return garlandEnabled() && (garlandPlacement & DECOR_CAPSULES) != 0; }
    public static boolean garlandCirclesEnabled() { return garlandEnabled() && (garlandPlacement & DECOR_ROUND) != 0; }
    public static boolean garlandAvatarsEnabled() { return garlandEnabled() && (garlandPlacement & DECOR_AVATARS) != 0; }
    public static int getGarlandPlacement() { load(); return garlandPlacement; }
    public static void setGarlandPlacement(int value) {
        load();
        value = normalizeFestiveTargets(value);
        if (garlandPlacement == value) return;
        garlandPlacement = value;
        prefs().edit().putInt("garland_targets", value).apply();
        invalidateWatchers();
    }

    public static void setGarlandEnabled(boolean enabled) {
        load();
        if (garlandEnabled == enabled) return;
        garlandEnabled = enabled;
        prefs().edit().putBoolean("garland_enabled", enabled).apply();
        invalidateWatchers();
    }

    public static int getGarlandDensity() { load(); return garlandDensity; }
    public static void setGarlandDensity(int density) {
        load();
        int value = Math.max(25, Math.min(200, density));
        if (garlandDensity == value) return;
        garlandDensity = value;
        perimeterLightCache.evictAll();
        prefs().edit().putInt("garland_density", value).apply();
        invalidateWatchers();
    }
    private static int lightCount(float base, int min, int max) {
        return Math.max(min, Math.min(max, Math.round(base * garlandDensity / 100f)));
    }

    public static int getGarlandPalette() { load(); return garlandPalette; }

    public static void setGarlandPalette(int palette) {
        load();
        palette = Math.max(0, Math.min(5, palette));
        if (garlandPalette == palette) return;
        garlandPalette = palette;
        prefs().edit().putInt("garland_palette", palette).apply();
        invalidateWatchers();
    }

    private static final int[] GARLAND_MULTI = {0xffff655e, 0xff77e79b, 0xff74caff, 0xffffce72, 0xffd69aff};
    private static final int[] GARLAND_PASTEL = {0xfff3a5cd, 0xffb3bcff, 0xff96e4da, 0xffffd6a5, 0xffa4d8ff};
    private static final int[] GARLAND_FROST = {0xff7dd7ff, 0xffa5eaff, 0xffe6f5ff};
    private static final int[] GARLAND_CHRISTMAS = {0xfffa5359, 0xff57d789, 0xffffcb69};

    private static int garlandColor(int index, int accent) {
        return garlandColor(index, accent, garlandPalette,OriGramDecorColors.palette(OriGramDecorColors.GARLAND));
    }

    private static int garlandColor(int index, int accent, int palette,int[] saved) {
        switch (palette) {
            case 1: // Stable random swatch per bulb, with a bright core.
                return androidx.core.graphics.ColorUtils.blendARGB(OriGramDecorColors.pick(saved,index+53,accent) | 0xff000000, 0xffffffff,
                        .08f + (index % 5) * .13f);
            case 2: return GARLAND_MULTI[index % GARLAND_MULTI.length];
            case 3: return GARLAND_FROST[index % GARLAND_FROST.length];
            case 4: return GARLAND_PASTEL[index % GARLAND_PASTEL.length];
            case 5: return GARLAND_CHRISTMAS[index % GARLAND_CHRISTMAS.length];
            default: return 0xffffb85d;
        }
    }

    public static boolean pineEnabled() { load(); return pineEnabled; }
    public static boolean pineCapsulesEnabled() { return pineEnabled() && (pinePlacement & DECOR_CAPSULES) != 0; }
    public static boolean pineWreathsEnabled() { return pineEnabled() && (pinePlacement & DECOR_ROUND) != 0; }
    public static boolean pineAvatarsEnabled() { return pineEnabled() && (pinePlacement & DECOR_AVATARS) != 0; }
    public static void setPineEnabled(boolean value) {
        load();
        pineEnabled = value;
        prefs().edit().putBoolean("pine_enabled", value).apply();
        invalidateWatchers();
    }
    public static int getPinePlacement() { load(); return pinePlacement; }
    public static void setPinePlacement(int value) {
        load();
        pinePlacement = normalizeFestiveTargets(value);
        prefs().edit().putInt("pine_targets", pinePlacement).apply();
        invalidateWatchers();
    }
    public static int getPineDensity() { load(); return pineDensity; }
    public static boolean decorationsBelowSnow() { load(); return !decorOverSnow; }
    public static int getDecorSnowLayer() { load(); return decorOverSnow ? 1 : 0; }
    public static int getGarlandWrap() { load(); return garlandAround ? 1 : 0; }
    public static int getPineWrap() { load(); return pineAround ? 1 : 0; }
    public static void setGarlandWrap(int value) {
        load(); garlandAround = value == 1;
        prefs().edit().putBoolean("garland_around", garlandAround).apply(); invalidateWatchers();
    }
    public static void setPineWrap(int value) {
        load(); pineAround = value == 1;
        prefs().edit().putBoolean("pine_around", pineAround).apply(); invalidateWatchers();
    }
    public static int getLastWeatherTab() { load(); return lastWeatherTab; }
    public static int getLastWeatherEffect() { load(); return lastWeatherEffect; }
    public static void rememberWeatherTab(int tab) {
        load(); lastWeatherTab = Math.max(0, Math.min(8, tab));
        if (lastWeatherTab < 6) lastWeatherEffect = lastWeatherTab;
        prefs().edit().putInt("last_weather_tab", lastWeatherTab)
                .putInt("last_weather_effect", lastWeatherEffect).apply();
    }
    public static void setPineDensity(int value) {
        load();
        pineDensity = Math.max(100, Math.min(170, value));
        prefs().edit().putInt("pine_density", pineDensity).apply();
        wreathCache.evictAll();
        perimeterPineCache.evictAll();
        perimeterLightCache.evictAll();
        pineStripCache.evictAll();
        invalidateWatchers();
    }

    // Batched, deterministic evergreen geometry: three reusable stroke layers,
    // with no per-needle objects or random flicker during scrolling.
    /** Shared, bounded bitmap batches. All expensive contour/bitmap work is off the UI thread. */
    private static final class AvatarDecorCache {
        private static final int LIMIT = 12 * 1024 * 1024;
        private static final float PAD = 8f;
        private static final java.util.concurrent.ExecutorService worker =
                java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "OriGram-avatar-decor");
                    t.setPriority(Thread.MIN_PRIORITY);
                    return t;
                });
        private static final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        private static final java.util.HashSet<Key> pending = new java.util.HashSet<>();
        // Avoid rapid regeneration when too many distinct animations compete for the budget.
        private static final android.util.LruCache<Key, Long> retryAfter = new android.util.LruCache<>(64);
        private static final java.util.WeakHashMap<View, Boolean> waiters = new java.util.WeakHashMap<>();
        private static final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private static final android.graphics.RectF dest = new android.graphics.RectF();
        private static final android.util.LruCache<Key, Batch> cache = new android.util.LruCache<Key, Batch>(LIMIT) {
            @Override protected int sizeOf(Key key, Batch value) { return Math.max(1, value.bytes); }
            @Override protected void entryRemoved(boolean evicted, Key key, Batch oldValue, Batch newValue) {
                if(evicted) retryAfter.put(key,SystemClock.uptimeMillis()+3000L);
                // Never recycle: a hardware display list may still refer to the bitmap.
            }
        };

        private static final class Key {
            final OriGramAvatarShape shape;
            final int size, pixels, radius, pineDensity, pinePalette, lightDensity, lightPalette, accent, pineAccent;
            final int[] pineSwatches,lightSwatches;
            Key(OriGramAvatarShape shape, int size, int pixels, int radius, int pd, int pp, int ld, int lp, int accent, int pineAccent) {
                this.shape=shape; this.size=size; this.pixels=pixels; this.radius=radius;
                pineDensity=pd; pinePalette=pp; lightDensity=ld; lightPalette=lp; this.accent=accent; this.pineAccent=pineAccent;
                pineSwatches=OriGramDecorColors.palette(OriGramDecorColors.PINE);
                lightSwatches=OriGramDecorColors.palette(OriGramDecorColors.GARLAND);
            }
            @Override public boolean equals(Object obj) {
                if (!(obj instanceof Key)) return false;
                Key k=(Key)obj;
                return shape==k.shape && size==k.size && pixels==k.pixels && radius==k.radius
                        && pineDensity==k.pineDensity && pinePalette==k.pinePalette
                        && lightDensity==k.lightDensity && lightPalette==k.lightPalette && accent==k.accent && pineAccent==k.pineAccent
                        && pineSwatches==k.pineSwatches && lightSwatches==k.lightSwatches;
            }
            @Override public int hashCode() {
                int h=System.identityHashCode(shape);
                h=31*h+size; h=31*h+pixels; h=31*h+radius; h=31*h+pineDensity;
                h=31*h+pinePalette; h=31*h+lightDensity; h=31*h+lightPalette;
                h=31*(31*h+accent)+pineAccent;return 31*(31*h+System.identityHashCode(pineSwatches))+System.identityHashCode(lightSwatches);
            }
        }
        private static final class Batch {
            final android.graphics.Bitmap[] frames;
            int bytes;
            Batch(int count) { frames=new android.graphics.Bitmap[count]; }
        }
        static void draw(Canvas canvas, View host, OriGramAvatarShape shape, int frame, float left,
                float top, float width, float height, float radius, float alpha,
                int pd, int pp, int ld, int lp, int accent, int pineAccent) {
            final float density = org.telegram.messenger.AndroidUtilities.density;
            final int size = Math.max(16, Math.round(Math.min(width,height)/density/8f)*8);
            final int maxPixels = shape!=null && shape.isAnimated() ? 96 : 160;
            final int pixels = Math.min(maxPixels, Math.max(40, Math.round((size+2*PAD)*density/8f)*8));
            final int normalizedRadius = shape==null ? Math.round(Math.max(0f, Math.min(.5f,radius/Math.min(width,height)))*256) : 0;
            final Key key = new Key(shape,size,pixels,normalizedRadius,pd,pp,ld,lp,accent,pineAccent);
            final Batch batch = cache.get(key);
            if (batch == null) {
                Long retry=retryAfter.get(key);
                if(retry!=null && SystemClock.uptimeMillis()<retry)return;
                waiters.put(host, Boolean.TRUE);
                if (pending.size() >= 2 || !pending.add(key)) return;
                worker.execute(() -> {
                    Batch rendered;
                    try { rendered=prepare(key); }
                    catch (RuntimeException | OutOfMemoryError error) { rendered=null; }
                    final Batch result=rendered;
                    ui.post(() -> {
                        pending.remove(key);
                        if (result!=null) cache.put(key,result);
                        else retryAfter.put(key,SystemClock.uptimeMillis()+10000L);
                        // Only a completed batch wakes visible consumers; no frame clock.
                        java.util.ArrayList<View> views=new java.util.ArrayList<>(waiters.keySet());
                        waiters.clear();
                        for(View view:views) if(view!=null && view.isAttachedToWindow() && view.isShown()) view.invalidate();
                    });
                });
                return;
            }
            final android.graphics.Bitmap bitmap = batch.frames[Math.max(0,Math.min(frame,batch.frames.length-1))];
            if (bitmap==null) return;
            final float px=PAD*width/size, py=PAD*height/size;
            dest.set(left-px,top-py,left+width+px,top+height+py);
            bitmapPaint.setAlpha(Math.round(255*alpha));
            canvas.drawBitmap(bitmap,null,dest,bitmapPaint);
        }
        private static Batch prepare(Key key) {
            final int count=key.shape==null?1:key.shape.decorationFrameCount();
            final Batch batch=new Batch(count);
            for(int i=0;i<count;i++) {
                int duplicate=-1;
                if(key.shape!=null) for(int j=0;j<i;j++){
                    if(key.shape.sameDecorationFrame(i,j)){duplicate=j;break;}
                }
                if(duplicate>=0){batch.frames[i]=batch.frames[duplicate];continue;}
                final Path path=new Path();
                if(key.shape==null) {
                    final float r=key.size*key.radius/256f;
                    path.addRoundRect(0,0,key.size,key.size,r,r,Path.Direction.CW);
                } else {
                    key.shape.copyDecorationFramePath(i,path);
                    android.graphics.Matrix matrix=new android.graphics.Matrix();
                    matrix.setScale(key.size,key.size);
                    path.transform(matrix);
                }
                // Raster masks can have holes or isolated pixels. Use the dominant outer contour.
                final android.graphics.PathMeasure scan=new android.graphics.PathMeasure(path,true);
                final Path outline=new Path();
                float longest=0;
                do {
                    float len=scan.getLength();
                    if(len>longest) {longest=len;outline.rewind();scan.getSegment(0,len,outline,true);outline.close();}
                } while(scan.nextContour());
                final float coverage=key.shape==null?1f:decorationCoverage(key,path,outline);
                // Leave very small mask fragments readable rather than drawing a solid wreath.
                final android.graphics.Bitmap bitmap=longest>0 && coverage>=.12f?render(key,outline,coverage):null;
                batch.frames[i]=bitmap;
                if(bitmap!=null)batch.bytes+=bitmap.getAllocationByteCount();
            }
            return batch;
        }
        // Measure the filled area of this actual mask frame (including holes), not the
        // full avatar slot. Restrict it to the dominant contour that will be decorated.
        // This runs once per unique pre-rendered frame on the worker.
        private static float decorationCoverage(Key key, Path path, Path outline) {
            final int oversample=4, side=key.size*oversample;
            final android.graphics.Matrix transform=new android.graphics.Matrix();
            transform.setScale(oversample,oversample);
            final Path scaled=new Path(), dominant=new Path();
            path.transform(transform,scaled);
            outline.transform(transform,dominant);
            final android.graphics.Region clip=new android.graphics.Region(0,0,side,side);
            final android.graphics.Region occupied=new android.graphics.Region(), outer=new android.graphics.Region();
            occupied.setPath(scaled,clip);
            outer.setPath(dominant,clip);
            occupied.op(outer,android.graphics.Region.Op.INTERSECT);
            final android.graphics.RegionIterator iterator=new android.graphics.RegionIterator(occupied);
            final android.graphics.Rect rect=new android.graphics.Rect();
            long area=0;
            while(iterator.next(rect))area+=(long)rect.width()*rect.height();
            if(area==0)return 0f;
            final android.graphics.Rect bounds=occupied.getBounds();
            // A full-size circular mask keeps the original look. Thin or sparse
            // shapes need smaller ornaments even if their perimeter is long.
            final float areaScale=(float)Math.sqrt(area/(.785398f*side*side));
            final float spanScale=Math.min(bounds.width(),bounds.height())/(.75f*side);
            return Math.max(0f,Math.min(1f,Math.min(areaScale,spanScale)));
        }

        private static android.graphics.Bitmap render(Key key, Path outline, float coverage) {
            final android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(key.pixels,key.pixels,android.graphics.Bitmap.Config.ARGB_8888);
            final Canvas c=new Canvas(bitmap);
            final float resolution=key.pixels/(key.size+2*PAD);
            c.scale(resolution,resolution);c.translate(PAD,PAD);
            final android.graphics.PathMeasure measure=new android.graphics.PathMeasure(outline,true);
            final float length=measure.getLength(), scale=Math.min(1.25f,Math.max(.60f,key.size/42f))*coverage;
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            final float[] pos=new float[2],tan=new float[2];
            if(key.pineDensity>0) {
                final PineShape pine=new PineShape(key.pineSwatches.length>0?1:0);
                final int count=Math.max(1,Math.round(Math.max(12,Math.min(180,Math.round(length/4.4f*key.pineDensity/100f)))*coverage));
                for(int i=0;i<count;i++){
                    if(!measure.getPosTan(length*i/count,pos,tan))continue;
                    float angle=(float)Math.atan2(tan[1],tan[0])+(pineRandom(i+17)-.5f)*.75f;
                    if((i&1)!=0)angle+=(float)Math.PI;
                    pineSprig(pine,pos[0],pos[1],angle,(6f+2.5f*pineRandom(i+4))*scale,
                            (2.3f+.8f*pineRandom(i+71))*scale,i);
                }
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
                if(pine.groups!=null){
                    for(int i=0;i<pine.groups.length;i++)if(pine.groups[i]!=null)
                        paintAvatarPine(c,paint,pine.groups[i],makePineColors(OriGramDecorColors.pick(key.pineSwatches,i+71,key.pineAccent)),scale);
                }else paintAvatarPine(c,paint,pine,key.pinePalette==6?makePineColors(key.pineAccent):PINE_COLORS[key.pinePalette],scale);
            }
            if(key.lightDensity>0) {
                if(key.pineDensity==0){
                    paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.65f*Math.min(1f,scale));
                    paint.setColor(0xff50634e);paint.setAlpha(180);c.drawPath(outline,paint);
                }
                paint.setStyle(Paint.Style.FILL);
                final int count=Math.max(1,Math.round(Math.max(2,Math.min(72,Math.round(length/11f*key.lightDensity/100f)))*coverage));
                for(int i=0;i<count;i++){
                    if(!measure.getPosTan(length*(i+.5f)/count,pos,null))continue;
                    int color=garlandColor(i,key.accent,key.lightPalette,key.lightSwatches);
                    paint.setColor(color);paint.setAlpha(Math.round(35*GARLAND_BRIGHTNESS));
                    c.drawCircle(pos[0],pos[1],2.8f*Math.min(1f,scale),paint);
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color,0xffffffff,.30f));
                    paint.setAlpha(Math.round(125+130*GARLAND_BRIGHTNESS));
                    c.drawCircle(pos[0],pos[1],1.45f*scale,paint);
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color,0xffffffff,.72f));
                    paint.setAlpha(Math.round(205*GARLAND_BRIGHTNESS));
                    c.drawCircle(pos[0]-.3f*scale,pos[1]-.3f*scale,.55f*scale,paint);
                }
            }
            return bitmap;
        }
    }

    private static void paintAvatarPine(Canvas c,Paint paint,PineShape pine,int[] colors,float scale){
        paint.setColor(colors[0]);paint.setAlpha(245);paint.setStrokeWidth(1.25f*scale);c.drawPath(pine.stems,paint);
        paint.setColor(colors[1]);paint.setAlpha(250);paint.setStrokeWidth(.78f*scale);c.drawPath(pine.needles,paint);
        paint.setColor(colors[2]);paint.setAlpha(235);paint.setStrokeWidth(.58f*scale);c.drawPath(pine.tips,paint);
    }
    private static final class PineShape {
        final Path stems = new Path(), needles = new Path(), tips = new Path();
        PineShape[] groups;
        int groupMode;
        PineShape(){this(-1);}
        PineShape(int mode){groupMode=mode;}
        void clear(){
            stems.rewind();needles.rewind();tips.rewind();
            if(groups!=null)for(PineShape g:groups)if(g!=null)g.clear();
            groups=null;groupMode=-1;
        }
        PineShape group(int seed){
            if(groupMode<0)groupMode=OriGramDecorColors.usesSaved(OriGramDecorColors.PINE)?1:0;
            if(groupMode==0)return this;
            if(groups==null)groups=new PineShape[OriGramDecorColors.SLOT_COUNT];
            int i=(int)(pineRandom(seed+123)*groups.length)%groups.length;
            if(groups[i]==null)groups[i]=new PineShape(0);
            return groups[i];
        }
    }
    private static final Paint pinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final PineShape pineStrip = new PineShape();
    private static final android.util.LruCache<StripKey, PineShape> pineStripCache = new android.util.LruCache<>(24);
    private static final android.util.LruCache<Integer, PineShape> wreathCache = new android.util.LruCache<>(32);

    private static float pineRandom(int seed) {
        int n = (seed + 1) * 0x45d9f3b;
        n = (n ^ (n >>> 16)) * 0x45d9f3b;
        return (n & 0x7fffffff) / 2147483647f;
    }

    private static void pineLine(Path path, float x, float y, float a, float b) {
        path.moveTo(x, y); path.lineTo(a, b);
    }

    private static void pineSprig(PineShape shape, float x, float y, float angle,
                                  float length, float spread, int seed) {
        shape=shape.group(seed);
        final float ux = (float) Math.cos(angle), uy = (float) Math.sin(angle);
        final float vx = -uy, vy = ux;
        pineLine(shape.stems, x - ux * length * .35f, y - uy * length * .35f,
                x + ux * length * .65f, y + uy * length * .65f);
        for (int k = 0; k < 5; k++) {
            float u = (k / 4f - .35f) * length;
            float bx = x + ux * u, by = y + uy * u;
            for (int side = -1; side <= 1; side += 2) {
                int id = seed * 31 + k * 2 + side;
                float reach = spread * (.67f + .43f * pineRandom(id)) * (1f - .30f * k / 4f);
                float forward = length * (.17f + .12f * pineRandom(id + 91));
                Path path = (k + seed + side) % 3 == 0 ? shape.tips : shape.needles;
                pineLine(path, bx, by, bx + ux * forward + vx * reach * side,
                        by + uy * forward + vy * reach * side);
            }
        }
    }

    // Dark stem, midtone needles and bright tips; shared by strips, rings and previews.
    private static final int[][] PINE_COLORS = {
            {0xff244c32, 0xff397744, 0xff79a96a},
            {0xff2b4858, 0xff4b8499, 0xff9ac8d5},
            {0xff657b78, 0xffa4c3bd, 0xffeef7f7},
            {0xff745125, 0xffc49340, 0xffffdc89},
            {0xff7c3d55, 0xffc86b8e, 0xffffb9d1},
            {0xff473667, 0xff8762ad, 0xffcbb0f2},
            {0,0,0} // dynamic accent; not a fixed palette
    };

    public static int decorationAccent() {
        return org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_featuredStickers_addButton) | 0xff000000;
    }
    private static int[] makePineColors(int accent){return new int[]{androidx.core.graphics.ColorUtils.blendARGB(accent,0xff000000,.55f),accent,androidx.core.graphics.ColorUtils.blendARGB(accent,0xffffffff,.36f)};}
    private static final int[] accentPineColors = new int[3];
    private static int cachedPineAccent;
    private static int[] pineColors(int palette,int accent) {
        if(palette!=6)return PINE_COLORS[palette];
        if(cachedPineAccent!=accent){
            cachedPineAccent=accent;
            accentPineColors[0]=androidx.core.graphics.ColorUtils.blendARGB(accent,0xff000000,.55f);
            accentPineColors[1]=accent;
            accentPineColors[2]=androidx.core.graphics.ColorUtils.blendARGB(accent,0xffffffff,.36f);
        }
        return accentPineColors;
    }
    private static final android.util.LruCache<Integer,android.graphics.PorterDuffColorFilter> glowFilters=new android.util.LruCache<>(12);
    static android.graphics.PorterDuffColorFilter accentGlowFilter(){return accentGlowFilter(0);}
    static android.graphics.PorterDuffColorFilter accentGlowFilter(int seed){
        int accent=OriGramDecorColors.color(OriGramDecorColors.SNOW,seed);
        android.graphics.PorterDuffColorFilter filter=glowFilters.get(accent);
        if(filter==null){filter=new android.graphics.PorterDuffColorFilter(accent,android.graphics.PorterDuff.Mode.SRC_IN);glowFilters.put(accent,filter);}
        return filter;
    }
    public static boolean getAccentSnow(){load();return accentSnow;}
    public static void setAccentSnow(boolean v){load();accentSnow=v;prefs().edit().putBoolean("accent_snow",v).apply();invalidateWeatherHosts();}
    public static int snowTint(int original){return snowTint(original,0);}
    public static int snowTint(int original,int seed){
        load();return accentSnow?(original&0xff000000)|(OriGramDecorColors.color(OriGramDecorColors.SNOW,seed)&0xffffff):original;
    }

    public static int getPinePalette() { load(); return pinePalette; }

    public static void setPinePalette(int value) {
        load();
        value = Math.max(0, Math.min(PINE_COLORS.length - 1, value));
        if (pinePalette == value) return;
        pinePalette = value;
        prefs().edit().putInt("pine_palette", value).apply();
        invalidateWatchers();
    }

    private static void paintPine(Canvas canvas, PineShape shape, float alpha, float scale, boolean frozen) {
        if(shape.groups!=null){
            for(int i=0;i<shape.groups.length;i++)if(shape.groups[i]!=null)
                paintPinePaths(canvas,shape.groups[i],alpha,scale,frozen,pineColors(pinePalette,OriGramDecorColors.color(OriGramDecorColors.PINE,i+71)));
            return;
        }
        paintPinePaths(canvas,shape,alpha,scale,frozen,pineColors(pinePalette,OriGramDecorColors.color(OriGramDecorColors.PINE)));
    }
    private static void paintPinePaths(Canvas canvas,PineShape shape,float alpha,float scale,boolean frozen,int[] colors){
        float flash = frozen ? 0f : OriGramStormEngine.flash();
        pinePaint.setStyle(Paint.Style.STROKE);
        pinePaint.setStrokeCap(Paint.Cap.ROUND);
        pinePaint.setStrokeWidth(dp(1.25f) * scale);
        pinePaint.setColor(OriGramStormEngine.litColor(colors[0], flash * .45f));
        pinePaint.setAlpha(Math.round(245 * alpha));
        canvas.drawPath(shape.stems, pinePaint);
        pinePaint.setStrokeWidth(dp(.78f) * scale);
        pinePaint.setColor(OriGramStormEngine.litColor(colors[1], flash * .55f));
        pinePaint.setAlpha(Math.round(250 * alpha));
        canvas.drawPath(shape.needles, pinePaint);
        pinePaint.setStrokeWidth(dp(.58f) * scale);
        pinePaint.setColor(OriGramStormEngine.litColor(colors[2], flash * .65f));
        pinePaint.setAlpha(Math.round(235 * alpha));
        canvas.drawPath(shape.tips, pinePaint);
    }

    private static void drawPineStrip(Canvas canvas, float left, float top, float right,
                                      float centerGap, boolean compact, GarlandContour contour,
                                      float alpha, boolean frozen, boolean edgeAligned) {
        float scale = (compact ? .65f : 1f);
        float margin = Math.min(dp(compact ? 16 : 12), (right - left) * .2f);
        float start = left + margin, end = right - margin, mid = (left + right) * .5f;
        if (end <= start) return;
        int count = Math.max(2, Math.min(180, Math.round((end - start) / dp(5.5f) * pineDensity / 100f)));
        StripKey key = stripKey(left, top, right, centerGap, compact, contour, edgeAligned, false, pineDensity);
        PineShape shape = key == null ? null : pineStripCache.get(key);
        if (shape != null) {
            paintPine(canvas, shape, alpha, Math.min(1.2f, scale), frozen);
            return;
        }
        shape = key == null ? pineStrip : new PineShape();
        shape.clear();
        for (int i = 0; i <= count; i++) {
            float t = i / (float) count, x = start + (end - start) * t;
            if (centerGap > 0f && Math.abs(x - mid) < centerGap + dp(3f) * scale) continue;
            float edge = garlandEdge(x, top, contour);
            float slope = contour == null ? 0f : (garlandEdge(x + dp(1), top, contour)
                    - garlandEdge(x - dp(1), top, contour)) / dp(2);
            float y = edge + (edgeAligned ? 0f : dp(2.1f + 2.2f * (float) Math.pow(Math.abs(2f * t - 1f), 5)));
            float angle = (float) Math.atan(slope) + (pineRandom(i + 17) - .5f) * .75f;
            if ((i & 1) == 1) angle += (float) Math.PI;
            pineSprig(shape, x, y, angle, dp(7.5f + 3f * pineRandom(i + 4)) * scale,
                    dp(3.0f + 1.1f * pineRandom(i + 71)) * scale, i);
        }
        if (key != null) pineStripCache.put(key, shape);
        paintPine(canvas, shape, alpha, Math.min(1.2f, scale), frozen);
    }

    /** Both festive effects use exactly the same geometry test for circular controls. */
    public static boolean isRoundDecorTarget(float width, float height, float radius) {
        float size = Math.min(width, height);
        return size >= dp(20) && Math.abs(width - height) <= size * .12f && radius >= size * .43f;
    }

    public static void drawRoundDecor(Canvas canvas, View host, float left, float top,
                                      float right, float bottom, float radius, float alpha) {
        float w = right - left, h = bottom - top;
        if (!isRoundDecorTarget(w, h, radius)) return;
        float size = Math.min(w, h);
        drawPineWreath(canvas, host, left + (w - size) / 2f, top + (h - size) / 2f, size, alpha, false, false);
    }

    /** Shared circular control decoration, including canvas-drawn chat controls. */
    public static void drawRoundControlDecoration(Canvas canvas, View host, float left, float top,
                                                  float size, float alpha, boolean live) {
        drawRoundControlSnow(canvas, host, left, top, size, alpha, live);
        if (host == null || size < dp(20) || alpha <= .01f) return;
        drawPineWreath(canvas, host, left, top, size, alpha, !live, false);
    }

    /** Snow-only decoration for circular controls that do not wear a festive rim. */
    public static void drawRoundControlSnow(Canvas canvas, View host, float left, float top,
                                            float size, float alpha, boolean live) {
        if (host == null || size < dp(20) || alpha <= .01f) return;
        if (live) {
            drawSurfaceCap(canvas, host, left, top, left + size, top + size, size / 2f, alpha);
        } else {
            drawFrozenSurfaceCap(canvas, left, top, size, size, size / 2f);
        }
    }

    /** A recycled message cell must not retain an invisible button's snow hit target. */
    public static void clearRoundControlCap(View host) {
        OriGramSnowEngine engine = surfaces.get(host);
        if (engine != null && engine.caps[0] != null) engine.caps[0].local.registered = false;
    }

    /** Verified peer avatars retain their own placement setting at every corner radius. */
    private static float wreathRadius(float size) {
        return Math.max(dp(4), size / 2f);
    }

    /** Thin evergreen ring: keep the needles at the rim, not across the portrait. */
    private static void drawPineWreath(Canvas canvas, View host, float left, float top,
                                       float size, float alpha, boolean frozen, boolean avatar) {
        final boolean pine = avatar ? pineAvatarsEnabled() : pineWreathsEnabled();
        final boolean lights = avatar ? garlandAvatarsEnabled() : garlandCirclesEnabled();
        if ((!pine && !lights) || size < dp(20) || alpha <= .01f || host == null
                || cameraActive() || ApplicationLoader.mainInterfacePaused
                || (!frozen && !allowsCapOwner(host)) || (frozen && settingsPreviewActive())) return;
        watch(host);
        float opacity = Math.max(0f, Math.min(1f, alpha)) * (frozen ? 1f : editorScreenAlpha());
        if (opacity <= .002f) return;
        final float cx = left + size / 2f, cy = top + size / 2f;
        final float scale = Math.min(1.25f, Math.max(.60f, size / dp(42)));
        // Both avatars and round controls wear decorations on the actual silhouette.
        final float radius = wreathRadius(size);
        if (pine) {
        final int cacheKey = Math.round(size) * 2 + (avatar ? 1 : 0);
        PineShape shape = wreathCache.get(cacheKey);
        if (shape == null) {
            shape = new PineShape();
            float cachedSize = cacheKey / 2;
            float cs = Math.min(1.25f, Math.max(.60f, cachedSize / dp(42)));
            float cr = wreathRadius(cachedSize);
            int count = Math.max(12, Math.min(180, Math.round((float) (2 * Math.PI * cr / dp(4.4f)) * pineDensity / 100f)));
            for (int i = 0; i < count; i++) {
                float angle = (float) (i * 2 * Math.PI / count);
                float x = (float) Math.cos(angle) * cr, y = (float) Math.sin(angle) * cr;
                float direction = angle + (float) Math.PI / 2f + (pineRandom(i + 131) - .5f) * .55f;
                pineSprig(shape, x, y, direction, dp(6f + 2.5f * pineRandom(i + 11)) * cs,
                        dp(2.3f + .8f * pineRandom(i + 57)) * cs, i + 71);
            }
            wreathCache.put(cacheKey, shape);
        }
        int save = canvas.save();
        canvas.translate(cx, cy);
        paintPine(canvas, shape, opacity, Math.min(1.15f, scale), frozen);
        canvas.restoreToCount(save);
        }
        if (lights) {
            // A standalone ring has a subtle wire; with needles it is hidden among the branches.
            if (!pine) {
                garlandPaint.setStyle(Paint.Style.STROKE);
                garlandPaint.setStrokeWidth(dp(.65f) * Math.min(1f, scale));
                garlandPaint.setColor(0xff50634e);
                garlandPaint.setAlpha(Math.round(180 * opacity));
                canvas.drawCircle(cx, cy, radius, garlandPaint);
            }
            int count = lightCount((float) (2 * Math.PI * radius / dp(11)), 2, 72);
            int accent = garlandPalette == 1
                    ? OriGramDecorColors.color(OriGramDecorColors.GARLAND) : 0;
            garlandPaint.setStyle(Paint.Style.FILL);
            final float[] positions = ringBulbs(count);
            for (int i = 0; i < count; i++) {
                float x = cx + positions[2*i] * radius, y = cy + positions[2*i+1] * radius;
                float pulse = GARLAND_BRIGHTNESS;
                int color = garlandColor(i, accent);
                garlandPaint.setColor(color);
                garlandPaint.setAlpha(Math.round(35 * pulse * opacity));
                canvas.drawCircle(x, y, dp(2.8f) * Math.min(1f, scale), garlandPaint);
                garlandPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color, 0xffffffff, .30f));
                garlandPaint.setAlpha(Math.round((125 + 130 * pulse) * opacity));
                canvas.drawCircle(x, y, dp(1.45f) * Math.min(1.15f, scale), garlandPaint);
                garlandPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color, 0xffffffff, .72f));
                garlandPaint.setAlpha(Math.round(205 * pulse * opacity));
                canvas.drawCircle(x - dp(.3f) * scale, y - dp(.3f) * scale, dp(.55f) * scale, garlandPaint);
            }
        }
    }

    private static final Paint garlandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Cache geometry only; opacity, palette and lightning remain live.
    private static final class StripKey {
        final float left, top, right, gap, radius, density;
        final boolean compact, edgeAligned, content;
        final int amount;
        StripKey(float left, float top, float right, float gap, float radius,
                 boolean compact, boolean edgeAligned, boolean content, int amount) {
            this.left = left; this.top = top; this.right = right; this.gap = gap;
            this.radius = radius; this.density = dp(1f); this.compact = compact;
            this.edgeAligned = edgeAligned; this.content = content; this.amount = amount;
        }
        @Override public boolean equals(Object obj) {
            if (!(obj instanceof StripKey)) return false;
            StripKey k = (StripKey) obj;
            return Float.compare(left, k.left) == 0 && Float.compare(top, k.top) == 0
                    && Float.compare(right, k.right) == 0 && Float.compare(gap, k.gap) == 0
                    && Float.compare(radius, k.radius) == 0 && Float.compare(density, k.density) == 0
                    && compact == k.compact && edgeAligned == k.edgeAligned && content == k.content
                    && amount == k.amount;
        }
        @Override public int hashCode() {
            int h = Float.floatToIntBits(left);
            h = 31*h + Float.floatToIntBits(top); h = 31*h + Float.floatToIntBits(right);
            h = 31*h + Float.floatToIntBits(gap); h = 31*h + Float.floatToIntBits(radius);
            h = 31*h + Float.floatToIntBits(density); h = 31*h + amount;
            return 31*h + (compact ? 1 : 0) + (edgeAligned ? 2 : 0) + (content ? 4 : 0);
        }
    }

    private static StripKey stripKey(float left, float top, float right, float gap,
                                     boolean compact, GarlandContour contour, boolean edgeAligned,
                                     boolean content, int amount) {
        // A caller-supplied contour may morph even when its bounds do not change.
        if (contour != null && !(contour instanceof RoundedGarlandContour)) return null;
        return new StripKey(left, top, right, gap,
                contour == null ? 0f : ((RoundedGarlandContour) contour).radius,
                compact, edgeAligned, content, amount);
    }

    private static final class GarlandGeometry {
        final Path wire = new Path();
        final float[] positions;
        GarlandGeometry(int count) { positions = new float[count * 2]; }
    }
    private static final GarlandGeometry[] transientStripLights = new GarlandGeometry[49];
    private static final android.util.LruCache<StripKey, GarlandGeometry> garlandStripCache =
            new android.util.LruCache<>(32);

    private static GarlandGeometry stripLights(float left, float top, float right, float centerGap,
                                               boolean compact, GarlandContour contour, boolean edgeAligned,
                                               boolean content, int count) {
        StripKey key = stripKey(left, top, right, centerGap, compact, contour, edgeAligned, content, count);
        GarlandGeometry geometry = key == null ? null : garlandStripCache.get(key);
        if (geometry != null) return geometry;
        if (key == null) {
            geometry = transientStripLights[count];
            if (geometry == null) transientStripLights[count] = geometry = new GarlandGeometry(count);
            geometry.wire.rewind();
        } else {
            geometry = new GarlandGeometry(count);
        }
        float margin = content ? Math.min(dp(12), (right - left) * .2f) : dp(compact ? 20 : 12);
        float start = left + margin, end = right - margin, width = end - start;
        float mid = (left + right) * .5f, scale = compact ? .65f : 1f;
        boolean connected = false;
        for (int i = 0; i <= count * 6; i++) {
            float t = i / (float) (count * 6), x = start + t * width;
            if (centerGap > 0f && Math.abs(x - mid) < centerGap) {
                connected = false;
                continue;
            }
            float y = garlandEdge(x, top, contour) + (edgeAligned ? 0f : content ? dp(1.2f) : garlandY(t, count)) * scale;
            if (connected) geometry.wire.lineTo(x, y);
            else geometry.wire.moveTo(x, y);
            connected = true;
        }
        for (int i = 0; i < count; i++) {
            float t = i / (float) (count - 1), x = start + t * width;
            if (centerGap > 0f && Math.abs(x - mid) < centerGap + dp(4)) {
                geometry.positions[2*i] = Float.NaN;
                continue;
            }
            geometry.positions[2*i] = x;
            geometry.positions[2*i+1] = garlandEdge(x, top, contour)
                    + (edgeAligned ? 0f : (content ? dp(1.2f) : garlandY(t, count)) + dp(2.3f)) * scale;
        }
        if (key != null) garlandStripCache.put(key, geometry);
        return geometry;
    }
    private static final float[][] ringBulbPositions = new float[73][];
    private static float[] ringBulbs(int count) {
        float[] p = ringBulbPositions[count];
        if (p == null) {
            p = new float[count*2];
            for (int i=0;i<count;i++) {
                double angle=i*Math.PI*2/count-Math.PI/2;
                p[2*i]=(float)Math.cos(angle); p[2*i+1]=(float)Math.sin(angle);
            }
            ringBulbPositions[count]=p;
        }
        return p;
    }

    private static float garlandY(float t, int count) {
        return dp(1.2f + 2.2f * (float) Math.pow(Math.abs(2f * t - 1f), 5)
                + .65f * (float) Math.sin(t * (count - 1) * Math.PI));
    }

    /** Paint within the pill's upper rim; never add a view over the navigation hit targets. */
    public static void drawGarland(Canvas canvas, View host, float left, float top,
                                   float right, boolean preview) {
        drawGarland(canvas, host, left, top, right, 1f, 0f, false, preview, false, null, 0f, 0f, null);
    }

    /** Bottom sheets wear their decoration on the actual rounded upper rim.
     * Keep the central handle gap and never wrap around the bottom edge. */
    public static void drawSheetGarland(Canvas canvas, View host, float left, float top, float right,
                                        float alpha, float centerGap) {
        final float span = right - left;
        if (span <= 0f || (!pineCapsulesEnabled() && !garlandCapsulesEnabled())) return;
        final float radius = Math.min(dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), span / 2f);
        final GarlandContour upperEdge = new RoundedGarlandContour(left, right, radius);
        // Same edge and spacing as capsule decor; pine is drawn before the lights.
        drawGarland(canvas, host, left, top, right, alpha, centerGap, false,
                false, false, upperEdge, 0f, 0f, null,
                garlandCapsulesEnabled(), pineCapsulesEnabled(), false, true);
    }

    /** Optional height above the baseline for a morphing composer contour. */
    public interface GarlandContour { float heightAt(float x); }

    private static final class RoundedGarlandContour implements GarlandContour {
        final float left, right, radius;
        RoundedGarlandContour(float left, float right, float radius) {
            this.left = left; this.right = right; this.radius = radius;
        }
        @Override public float heightAt(float x) {
            float dx = Math.max(0f, Math.max(left + radius - x, x - (right - radius)));
            return (float) Math.sqrt(Math.max(0f, radius * radius - dx * dx)) - radius;
        }
    }

    public static void drawGarland(Canvas canvas, View host, float left, float top, float right,
                                   float alpha, float centerGap, boolean compact, GarlandContour contour) {
        drawGarland(canvas, host, left, top, right, alpha, centerGap, compact, false, false, contour, 0f, 0f, null);
    }

    public static void drawFrozenGarland(Canvas canvas, View host, float left, float top, float right) {
        drawGarland(canvas, host, left, top, right, 1f, 0f, false, true, true, null, 0f, 0f, null);
    }

    /** Full-perimeter options apply only to capsules with known bounds, not bottom sheets. */
    public static void drawCapsuleDecor(Canvas canvas, View host, float left, float top, float right,
                                       float bottom, float radius, float alpha, boolean compact,
                                       GarlandContour contour, Path outline, boolean frozen) {
        final float r = Math.max(0f, Math.min(radius, Math.min(right - left, bottom - top) / 2f));
        final GarlandContour suppliedContour = contour;
        GarlandContour upperEdge = contour == null && r > 0f
                ? new RoundedGarlandContour(left, right, r) : r > 0f ? x -> {
            float dx = Math.max(0f, Math.max(left + r - x, x - (right - r)));
            float cornerDrop = r - (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
            return (suppliedContour == null ? 0f : suppliedContour.heightAt(x)) - cornerDrop;
        } : contour;
        drawGarland(canvas, host, left, top, right, alpha, 0f, compact, frozen, frozen,
                upperEdge, bottom, radius, outline);
    }

    private static final Path decorPerimeter = new Path();
    private static final android.graphics.PathMeasure decorMeasure = new android.graphics.PathMeasure();
    private static final float[] decorPoint = new float[2], decorTangent = new float[2];
    private static final PineShape perimeterPine = new PineShape();
    // Bounded exact-geometry cache for ordinary rounded capsules. Custom
    // animated outlines deliberately bypass it rather than retaining stale paths.
    private static final class PerimeterKey {
        final float left, top, right, bottom, radius, scale, density;
        final int amount;
        final boolean avatar;
        final OriGramAvatarShape shape;
        PerimeterKey(float left, float top, float right, float bottom, float radius, float scale) {
            this(left, top, right, bottom, radius, scale, false);
        }
        PerimeterKey(float left, float top, float right, float bottom, float radius, float scale, boolean avatar) {
            this(left,top,right,bottom,radius,scale,avatar,null);
        }
        PerimeterKey(float left, float top, float right, float bottom, float radius, float scale, boolean avatar, OriGramAvatarShape shape) {
            this.avatar=avatar;
            this.shape=shape;
            this.left=left; this.top=top; this.right=right; this.bottom=bottom;
            this.radius=radius; this.scale=scale;
            density=dp(1f); amount=pineDensity;
        }
        @Override public boolean equals(Object obj) {
            if (!(obj instanceof PerimeterKey)) return false;
            PerimeterKey k=(PerimeterKey)obj;
            return Float.compare(left,k.left)==0 && Float.compare(top,k.top)==0
                    && Float.compare(right,k.right)==0 && Float.compare(bottom,k.bottom)==0
                    && Float.compare(radius,k.radius)==0 && Float.compare(scale,k.scale)==0
                    && Float.compare(density,k.density)==0 && amount==k.amount && avatar==k.avatar && shape==k.shape;
        }
        @Override public int hashCode() {
            int h=Float.floatToIntBits(left);
            h=31*h+Float.floatToIntBits(top); h=31*h+Float.floatToIntBits(right);
            h=31*h+Float.floatToIntBits(bottom); h=31*h+Float.floatToIntBits(radius);
            h=31*h+Float.floatToIntBits(scale); h=31*h+Float.floatToIntBits(density);
            return 31*(31*(31*h+amount)+(avatar ? 1 : 0))+System.identityHashCode(shape);
        }
    }
    private static final android.util.LruCache<PerimeterKey, PineShape> perimeterPineCache =
            new android.util.LruCache<>(24);

    private static final android.util.LruCache<PerimeterKey, GarlandGeometry> perimeterLightCache =
            new android.util.LruCache<>(24);
    private static final GarlandGeometry[] transientPerimeterLights = new GarlandGeometry[129];

    private static float prepareDecorPerimeter(float left, float top, float right, float bottom,
                                               float radius, Path outline) {
        decorPerimeter.rewind();
        if (outline != null && !outline.isEmpty()) {
            decorPerimeter.set(outline);
        } else {
            float r = Math.max(0f, Math.min(radius, Math.min(right - left, bottom - top) / 2f));
            decorPerimeter.addRoundRect(left, top, right, bottom, r, r, Path.Direction.CW);
        }
        decorMeasure.setPath(decorPerimeter, true);
        return decorMeasure.getLength();
    }

    private static void drawPerimeterPine(Canvas canvas, float length, float scale, float alpha,
                                          boolean frozen, PerimeterKey key) {
        PineShape shape = key == null ? null : perimeterPineCache.get(key);
        if (shape == null) {
            if (length <= 0f) return;
            shape = key == null ? perimeterPine : new PineShape();
            shape.clear();
            boolean avatar = key != null && key.avatar;
            int count = Math.max(avatar ? 12 : 8, Math.min(avatar ? 180 : 300, Math.round(length / dp(avatar ? 4.4f : 5.5f) * pineDensity / 100f)));
            for (int i = 0; i < count; i++) {
                if (!decorMeasure.getPosTan(length * i / count, decorPoint, decorTangent)) continue;
                float angle = (float) Math.atan2(decorTangent[1], decorTangent[0]) + (pineRandom(i + 17) - .5f) * .75f;
                if ((i & 1) != 0) angle += (float) Math.PI;
                pineSprig(shape, decorPoint[0], decorPoint[1], angle,
                        dp((avatar ? 6f : 7.5f) + (avatar ? 2.5f : 3f) * pineRandom(i + 4)) * scale,
                        dp((avatar ? 2.3f : 3f) + (avatar ? .8f : 1.1f) * pineRandom(i + 71)) * scale, i);
            }
            if (key != null) perimeterPineCache.put(key,shape);
        }
        paintPine(canvas, shape, alpha, scale, frozen);
    }

    private static void drawPerimeterLights(Canvas canvas, float length, float scale, float alpha,
                                            PerimeterKey key) {
        GarlandGeometry geometry = key == null ? null : perimeterLightCache.get(key);
        if (geometry == null) {
            if (length <= 0f) return;
            final boolean avatar = key != null && key.avatar;
            int count = lightCount(length / dp(avatar ? 11 : 22), 2, avatar ? 72 : 128);
            if (key == null) {
                geometry = transientPerimeterLights[count];
                if (geometry == null) transientPerimeterLights[count] = geometry = new GarlandGeometry(count);
            } else {
                geometry = new GarlandGeometry(count);
            }
            geometry.wire.set(decorPerimeter);
            for (int i = 0; i < count; i++) {
                boolean valid = decorMeasure.getPosTan(length * (i + .5f) / count, decorPoint, null);
                geometry.positions[2*i] = valid ? decorPoint[0] : Float.NaN;
                geometry.positions[2*i+1] = valid ? decorPoint[1] : 0f;
            }
            if (key != null) perimeterLightCache.put(key, geometry);
        }
        final boolean avatar = key != null && key.avatar;
        if (!avatar || !pineAvatarsEnabled()) {
            garlandPaint.setStyle(Paint.Style.STROKE);
            garlandPaint.setStrokeWidth(avatar ? dp(.65f) * Math.min(1f, scale) : dp(.7f));
            garlandPaint.setColor(0xff50634e);
            garlandPaint.setAlpha(Math.round(180 * alpha));
            canvas.drawPath(geometry.wire, garlandPaint);
        }
        garlandPaint.setStyle(Paint.Style.FILL);
        int count = geometry.positions.length / 2;
        int accent = garlandPalette == 1
                ? OriGramDecorColors.color(OriGramDecorColors.GARLAND) : 0;
        for (int i = 0; i < count; i++) {
            float x = geometry.positions[2*i], y = geometry.positions[2*i+1];
            if (Float.isNaN(x)) continue;
            float pulse = GARLAND_BRIGHTNESS;
            int color = garlandColor(i, accent);
            garlandPaint.setColor(color);
            if (!avatar) {
                garlandPaint.setAlpha(Math.round(22 * pulse * alpha));
                canvas.drawCircle(x, y, dp(4.7f) * scale, garlandPaint);
            }
            garlandPaint.setAlpha(Math.round((avatar ? 35 : 42) * pulse * alpha));
            canvas.drawCircle(x, y, dp(2.8f) * (avatar ? Math.min(1f, scale) : scale), garlandPaint);
            garlandPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color, 0xffffffff, .30f));
            garlandPaint.setAlpha(Math.round((125 + 130 * pulse) * alpha));
            canvas.drawCircle(x, y, dp(1.45f) * scale, garlandPaint);
            garlandPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(color, 0xffffffff, .72f));
            garlandPaint.setAlpha(Math.round(205 * pulse * alpha));
            canvas.drawCircle(x - dp(.3f) * scale, y - dp(.3f) * scale, dp(.55f) * scale, garlandPaint);
        }
    }

    private static float garlandEdge(float x, float top, GarlandContour contour) {
        return top - (contour == null ? 0f : contour.heightAt(x));
    }

    private static void drawGarland(Canvas canvas, View host, float left, float top, float right,
                                    float alpha, float centerGap, boolean compact, boolean preview,
                                    boolean frozen, GarlandContour contour, float bottom, float radius, Path outline) {
        drawGarland(canvas, host, left, top, right, alpha, centerGap, compact, preview, frozen,
                contour, bottom, radius, outline, garlandCapsulesEnabled(), pineCapsulesEnabled(), false);
    }

    private static void drawGarland(Canvas canvas, View host, float left, float top, float right,
                                    float alpha, float centerGap, boolean compact, boolean preview,
                                    boolean frozen, GarlandContour contour, float bottom, float radius, Path outline,
                                    boolean lights, boolean pine, boolean content) {
        drawGarland(canvas, host, left, top, right, alpha, centerGap, compact, preview, frozen,
                contour, bottom, radius, outline, lights, pine, content, false);
    }

    private static void drawGarland(Canvas canvas, View host, float left, float top, float right,
                                    float alpha, float centerGap, boolean compact, boolean preview,
                                    boolean frozen, GarlandContour contour, float bottom, float radius, Path outline,
                                    boolean lights, boolean pine, boolean content, boolean topEdgeOnly) {
        if (host == null) return;
        watch(host);
        if ((!lights && !pine) || cameraActive() || ApplicationLoader.mainInterfacePaused
                || (!preview && !allowsCapOwner(host)) || (frozen && settingsPreviewActive())
                || right - left < dp(content ? 12 : compact ? 65 : 48)) return;
        float margin = content ? Math.min(dp(12), (right - left) * .2f) : dp(compact ? 20 : 12);
        float start = left + margin, end = right - margin, width = end - start;
        int count = lightCount(width / dp(compact ? 19 : 22) + 1, 2, 48);
        float opacity = Math.max(0f, Math.min(1f, alpha)) * (preview ? 1f : decorationAlpha(host));
        if (opacity <= .002f) return;
        final float scale = compact ? .65f : 1f;
        // Known capsule/button bounds and sheet upper rims use the real edge.
        // Content strips explicitly request the real upper edge, without wrapping.
        boolean edgeAligned = topEdgeOnly || !content && bottom > top + dp(8);
        boolean wrapPine = !topEdgeOnly && edgeAligned && pine && pineAround;
        boolean wrapLights = !topEdgeOnly && edgeAligned && lights && garlandAround;
        PerimeterKey perimeterKey = (wrapPine || wrapLights) && (outline == null || outline.isEmpty())
                ? new PerimeterKey(left, top, right, bottom, radius, scale) : null;
        boolean needsPerimeter = (wrapPine && (perimeterKey == null || perimeterPineCache.get(perimeterKey) == null))
                || (wrapLights && (perimeterKey == null || perimeterLightCache.get(perimeterKey) == null));
        float perimeter = needsPerimeter ? prepareDecorPerimeter(left, top, right, bottom, radius, outline) : 0f;
        if (pine) {
            if (wrapPine) drawPerimeterPine(canvas, perimeter, scale, opacity, frozen, perimeterKey);
            else drawPineStrip(canvas, left, top, right, centerGap, compact, contour, opacity, frozen, edgeAligned);
        }
        if (!lights) return;
        if (wrapLights) {
            drawPerimeterLights(canvas, perimeter, scale, opacity, perimeterKey);
            return;
        }
        GarlandGeometry geometry = stripLights(left, top, right, centerGap, compact, contour, edgeAligned, content, count);
        garlandPaint.setStyle(Paint.Style.STROKE);
        garlandPaint.setStrokeCap(Paint.Cap.ROUND);
        garlandPaint.setStrokeWidth(dp(.7f));
        garlandPaint.setColor(0xff50634e);
        garlandPaint.setAlpha(Math.round(180 * opacity));
        canvas.drawPath(geometry.wire, garlandPaint);
        garlandPaint.setStyle(Paint.Style.FILL);
        final int accent = garlandPalette == 1
                ? OriGramDecorColors.color(OriGramDecorColors.GARLAND)
                : 0;
        for (int i = 0; i < count; i++) {
            float x = geometry.positions[2*i], y = geometry.positions[2*i+1];
            if (Float.isNaN(x)) continue;
            float pulse = GARLAND_BRIGHTNESS;
            final int lightColor = garlandColor(i, accent);
            garlandPaint.setColor(lightColor);
            garlandPaint.setAlpha(Math.round(18 * pulse * opacity));
            canvas.drawCircle(x, y, dp(5.2f) * scale, garlandPaint);
            garlandPaint.setAlpha(Math.round(32 * pulse * opacity));
            canvas.drawCircle(x, y, dp(3.4f) * scale, garlandPaint);
            garlandPaint.setColor(0xff52624d);
            garlandPaint.setAlpha(Math.round(220 * opacity));
            canvas.drawRoundRect(x - dp(.8f)*scale, y - dp(2.8f)*scale, x + dp(.8f)*scale, y - dp(.7f)*scale,
                    dp(.4f)*scale, dp(.4f)*scale, garlandPaint);
            garlandPaint.setColor(garlandPalette == 0 ? 0xffffd18a
                    : androidx.core.graphics.ColorUtils.blendARGB(lightColor, 0xffffffff, .30f));
            garlandPaint.setAlpha(Math.round((125 + 130 * pulse) * opacity));
            canvas.drawOval(x - dp(1.45f)*scale, y - dp(1.1f)*scale, x + dp(1.45f)*scale, y + dp(2.2f)*scale, garlandPaint);
            garlandPaint.setColor(garlandPalette == 0 ? 0xfffff3d0
                    : androidx.core.graphics.ColorUtils.blendARGB(lightColor, 0xffffffff, .72f));
            garlandPaint.setAlpha(Math.round(205 * pulse * opacity));
            canvas.drawCircle(x - dp(.35f)*scale, y + dp(.1f)*scale, dp(.65f)*scale, garlandPaint);
        }
    }

    public static int getIntensity() { load(); return intensity; }
    public static int getParticleType() { load(); return particleType; }
    public static void setParticleType(int value) {
        load();
        particleType = Math.max(0, Math.min(2, value));
        prefs().edit().putInt("particle_type", particleType).apply();
        invalidateWeatherHosts();
    }

    public static void setIntensity(int value) {
        load();
        value = Math.max(10, Math.min(300, value));
        if (intensity == value) return;
        intensity = value;
        prefs().edit().putInt("intensity_percent", value).apply();
        invalidateWatchers();
    }

    public static int getGestureStrength() { load(); return gestureStrength; }
    public static void setGestureStrength(int value) {
        load();
        value = Math.max(0, Math.min(500, value));
        if (gestureStrength == value) return;
        gestureStrength = value;
        prefs().edit().putInt("gesture_strength", value).apply();
        if (value == 0) resetMotion();
        invalidateWatchers();
    }

    public static int getFallSpeed() { load(); return fallSpeed; }
    public static void setFallSpeed(int value) {
        load();
        value = Math.max(25, Math.min(1000, value));
        if (fallSpeed == value) return;
        fallSpeed = value;
        prefs().edit().putInt("fall_speed", value).apply();
        invalidateWatchers();
    }

    /** Display capabilities, not the current adaptive refresh rate. Never request a display mode. */
    public static int getMaxDisplayRefreshRate(android.content.Context context) {
        try {
            android.hardware.display.DisplayManager manager = (android.hardware.display.DisplayManager)
                    context.getSystemService(android.content.Context.DISPLAY_SERVICE);
            android.view.Display display = null;
            if (android.os.Build.VERSION.SDK_INT >= 30 && context instanceof android.app.Activity) {
                display = context.getDisplay();
            }
            if (display == null && manager != null) display = manager.getDisplay(android.view.Display.DEFAULT_DISPLAY);
            if (display == null) return 60;
            float max = display.getRefreshRate();
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                for (android.view.Display.Mode mode : display.getSupportedModes()) {
                    max = Math.max(max, mode.getRefreshRate());
                }
            }
            if (max > 0f && !Float.isInfinite(max)) return Math.max(1, Math.round(max));
        } catch (RuntimeException ignored) {}
        return 60;
    }

    private static int frameRateFps(int mode) {
        return mode == 0 ? 30 : mode == 1 ? 60 : mode == 2 ? 0 : mode;
    }

    private static int fixedFrameRateMode(int fps) {
        return fps == 30 ? 0 : fps == 60 ? 1 : fps;
    }

    public static int[] getAvailableFrameRateModes(android.content.Context context) {
        return availableFrameRateModes(getMaxDisplayRefreshRate(context));
    }

    private static int[] availableFrameRateModes(int max) {
        java.util.ArrayList<Integer> modes = new java.util.ArrayList<>();
        for (int fps : new int[]{30, 45, 60, 90, 120}) {
            if (fps <= max) modes.add(fixedFrameRateMode(fps));
        }
        // Keep the actual upper limit available on unusual 50/75/100 Hz panels too.
        if (max <= 120 && max >= 30 && !modes.contains(fixedFrameRateMode(max))) {
            modes.add(fixedFrameRateMode(max));
        }
        if (modes.isEmpty()) modes.add(0);
        // Mode IDs are persisted, not FPS values: sort by the decoded rate.
        modes.sort(java.util.Comparator.comparingInt(OriGramSnowEngine::frameRateFps));
        if (max > 120) modes.add(2);
        int[] result = new int[modes.size()];
        for (int i = 0; i < result.length; i++) result[i] = modes.get(i);
        return result;
    }

    private static int normalizeFrameRateMode(int mode, int max) {
        int[] modes = availableFrameRateModes(max);
        int best = modes[0];
        int target = mode == 2 ? max : frameRateFps(mode);
        for (int candidate : modes) {
            if (candidate == mode) return mode;
            if (candidate != 2 && frameRateFps(candidate) <= target) best = candidate;
        }
        return best;
    }

    public static int getFrameRateMode() { load(); return frameRateMode; }
    public static void setFrameRateMode(int value) {
        load();
        value = normalizeFrameRateMode(value, getMaxDisplayRefreshRate(ApplicationLoader.applicationContext));
        if (frameRateMode == value) return;
        frameRateMode = value;
        nextFallFrameNanos = 0;
        prefs().edit().putInt("frame_rate_mode", value).apply();
        invalidateWatchers();
    }

    public static void setCameraActive(View owner, boolean active) {
        if (active) {
            cameraOwner = new WeakReference<>(owner);
            OriGramWeatherAudio.pause();
            resetMotion();
        }
        else if (cameraOwner != null && cameraOwner.get() == owner) cameraOwner = null;
        invalidateWatchers();
    }

    static boolean cameraActive() {
        View owner = cameraOwner == null ? null : cameraOwner.get();
        return owner != null && owner.isAttachedToWindow() && owner.isShown();
    }

    public static void invalidateDecorPalette() {
        pineStripCache.evictAll();wreathCache.evictAll();perimeterPineCache.evictAll();
        invalidateWatchers();
    }
    public static void invalidateWeatherHosts() { invalidateWatchers(); }

    private static void invalidateWatchers() {
        for (int i = watchers.size() - 1; i >= 0; i--) {
            final View view = watchers.get(i).get();
            if (view == null) watchers.remove(i);
            else view.invalidate();
        }
    }

    public static boolean fallEnabled() { return getOption(1); }
    private static float fallVisibility(long now) {
        float t = Math.max(0f, Math.min(1f, (now - fallFadeStart) / (float) Math.max(1L, fallFadeDuration)));
        return fallFadeFrom + (fallFadeTo - fallFadeFrom) * t * t * (3f - 2f * t);
    }
    public static boolean fallVisible() { return fallEnabled() || fallVisibility(SystemClock.uptimeMillis()) > .001f; }
    public static int getCapGrowthSpeed() { load(); return capGrowthSpeed; }
    public static void setCapGrowthSpeed(int value) {
        load(); capGrowthSpeed = Math.max(1, Math.min(100, value));
        prefs().edit().putInt("cap_growth_speed", capGrowthSpeed).apply();
        invalidateWeatherHosts();
    }
    private static float capGrowthRate() { return .11f * intensity / 100f * capGrowthSpeed / 100f; }
    private static boolean canRegrowCaps() { return fallEnabled() || getOption(8); }
    private static boolean recoveringGlobalCaps() {
        return (initialCapGrowth || canRegrowCaps()) && hasSnowCaps() && capCover < 1f;
    }
    public static boolean capsEnabled() { return getOption(2) && snowTargets != 0; }
    public static int getSnowTargets() { load(); return snowTargets; }
    public static void setSnowTargets(int value) {
        load();
        boolean oldCaps = hasSnowCaps();
        snowTargets = value & SNOW_TARGETS_ALL;
        prefs().edit().putInt("snow_targets", snowTargets).apply();
        if (!hasSnowCaps()) resetCapCover();
        else if (!oldCaps) { capCover = 0f; initialCapGrowth = true; lastCoverFrame = 0L; }
        invalidateWatchers();
    }
    private static boolean snowTargetEnabled(int target) {
        return capsEnabled() && (snowTargets & target) != 0;
    }
    private static int snowSurfaceTarget(float width, float height, float radius) {
        return isRoundDecorTarget(width, height, radius) ? DECOR_ROUND : DECOR_CAPSULES;
    }
    private static boolean festiveLightsOnContent(boolean post) {
        return garlandEnabled() && (garlandPlacement & (post ? DECOR_POSTS : DECOR_MESSAGES)) != 0;
    }
    private static boolean festivePineOnContent(boolean post) {
        return pineEnabled() && (pinePlacement & (post ? DECOR_POSTS : DECOR_MESSAGES)) != 0;
    }
    public static boolean contentDecorEnabled(boolean post) {
        return festiveLightsOnContent(post) || festivePineOnContent(post);
    }

    /** Message decorations follow the same outer upper edge as snow, independently of snow. */
    public static void drawContentDecor(Canvas canvas, View host, float left, float top, float right,
                                        float lr, float rr, float alpha, boolean post, boolean round, boolean frozen) {
        boolean lights = festiveLightsOnContent(post), pine = festivePineOnContent(post);
        if (!lights && !pine) return;
        float width = right - left;
        if (width < dp(24)) return;
        final float origin = left, radius = width * .5f;
        GarlandContour contour = round ? x -> {
            float dx = x - origin - radius;
            return (float) Math.sqrt(Math.max(0f, radius * radius - dx * dx)) - radius;
        } : null;
        float lm = round ? width * .18f : Math.max(dp(2), lr + dp(.75f));
        float rm = round ? width * .18f : Math.max(dp(2), rr + dp(.75f));
        // The renderer already insets its endpoints; only add the excess corner inset.
        float inset = Math.min(dp(12), width * .2f);
        if (pine) {
            drawGarland(canvas, host, left + Math.max(0f, lm - inset), top,
                    right - Math.max(0f, rm - inset), alpha, 0f, false, frozen, frozen,
                    contour, 0f, 0f, null, false, true, true, true);
        }
        if (lights) {
            // Content lights stay on the upper edge only. Do not follow the side/tail
            // of a bubble or use the capsule perimeter setting.
            float lightLeft = left, lightRight = right;
            GarlandContour lightContour = null;
            if (round) {
                float halfSpan = (float) Math.sqrt(Math.max(0f, 2f * radius * dp(3) - dp(3) * dp(3)));
                lightLeft = origin + radius - halfSpan;
                lightRight = origin + radius + halfSpan;
                // Use the short upper chord, not the circular side contour.
            } else {
                lightLeft += Math.max(0f, lm + dp(3) - inset);
                lightRight -= Math.max(0f, rm + dp(3) - inset);
            }
            if (lightRight - lightLeft < dp(12)) {
                lightLeft = origin + width * .25f;
                lightRight = origin + width * .75f;
            }
            drawGarland(canvas, host, lightLeft, top, lightRight, alpha, 0f, false, frozen, frozen,
                    lightContour, 0f, 0f, null, true, false, true, true);
        }
    }

    public static boolean postsEnabled() { return getOption(3); }
    public static boolean messagesEnabled() { return getOption(4); }
    public static boolean fallOverMessages() { return overInterface(SNOW); }
    private static boolean hasSnowCaps() {
        return capsEnabled() || postsEnabled() || messagesEnabled();
    }

    public static boolean getTiltEnabled() { load(); return tiltEnabled; }
    public static void setTiltEnabled(boolean enabled) {
        load(); tiltEnabled = enabled;
        prefs().edit().putBoolean("tilt_enabled", enabled).apply();
        if (!enabled) resetTilt();
        invalidateWeatherHosts();
    }
    static boolean needsTiltSensor() { return fallEnabled() && getTiltEnabled(); }
    static void tilt(float x, float y) { if (needsTiltSensor()) { tiltX = x; tiltY = y; } }
    static void resetTilt() { tiltX = 0f; tiltY = 1f; }
    public static int getShakeAction() { load(); return shakeAction; }
    public static void setShakeAction(int action) {
        load(); shakeAction = Math.max(0, Math.min(2, action));
        prefs().edit().putInt("snow_shake_action", shakeAction).apply();
        invalidateWeatherHosts();
    }
    public static boolean shakeCapsEnabled() {
        return getShakeAction() == 2 || (getShakeAction() == 1 && hasSnowCaps());
    }

    // Each rendered object has its own cover in addition to the global shake/rain state.
    private static final java.util.WeakHashMap<LocalCap, Boolean> localCaps = new java.util.WeakHashMap<>();
    private static final ArrayList<LocalCap> activeLocalCaps = new ArrayList<>();
    private static final int[] localOrigin = new int[2];
    private static final android.graphics.Rect visibleCapOwner = new android.graphics.Rect();
    private static final android.graphics.Matrix localInverse = new android.graphics.Matrix();
    private static final float[] localPoint = new float[2];
    private static long lastLocalDownTime = -1L;

    private static final class LocalCap {
        WeakReference<View> owner, invalidator;
        final android.graphics.RectF hit = new android.graphics.RectF();
        boolean registered, post;
        int target = DECOR_CAPSULES;
        long shedAt = -1L;
        float startCover = 1f;

        float fraction(long now) {
            if (shedAt < 0L) return 1f;
            final float age = Math.max(0L, now - shedAt) / 1000f;
            if (age < .28f) {
                final float p = age / .28f;
                return startCover * (1f - p * (2f - p));
            }
            if (age < .75f || !canRegrowCaps()) return 0f;
            final float rate = capGrowthRate();
            return Math.min(1f, (age - .75f) * rate);
        }
    }

    private static void registerLocalCap(LocalCap cap, View owner, View invalidator,
                                         float left, float top, float right, float bottom, boolean post) {
        if (owner == null || right <= left || bottom <= top) return;
        if (cap.owner == null || cap.owner.get() != owner) {
            cap.owner = new WeakReference<>(owner);
            cap.shedAt = -1L;
        }
        if (cap.invalidator == null || cap.invalidator.get() != invalidator)
            cap.invalidator = new WeakReference<>(invalidator);
        cap.hit.set(left, top, right, bottom);
        cap.registered = true;
        cap.post = post;
        localCaps.put(cap, Boolean.TRUE);
    }

    public static void beginPostCaps(View owner) {
        for (LocalCap cap : localCaps.keySet()) {
            if (cap.post && cap.owner != null && cap.owner.get() == owner) cap.registered = false;
        }
    }

    private static boolean insideHost(View owner, View host) {
        for (View v = owner; v != null; ) {
            if (v == host) return true;
            android.view.ViewParent p = v.getParent();
            v = p instanceof View ? (View) p : null;
        }
        return false;
    }

    /** A foreground sheet owns the down even if its snow is absent or already shed.
     * Outside touches on a modal sheet must not shake the obscured activity. */
    public static void onSheetObjectTouch(View panel, android.view.MotionEvent event,
                                          boolean inside, boolean modal) {
        if (event.getActionMasked() != android.view.MotionEvent.ACTION_DOWN
                || lastLocalDownTime == event.getDownTime() || (!inside && !modal)) return;
        if (inside && panel != null) onObjectTouch(panel, event);
        lastLocalDownTime = event.getDownTime();
    }

    /** Observe the initial touch without consuming it or replacing native gestures. */
    public static void onObjectTouch(View host, android.view.MotionEvent event) {
        if (event.getActionMasked() != android.view.MotionEvent.ACTION_DOWN || !hasSnowCaps()
                || cameraActive() || ApplicationLoader.mainInterfacePaused
                || lastLocalDownTime == event.getDownTime()) return;
        final float rawX = event.getRawX(), rawY = event.getRawY();
        final long now = SystemClock.uptimeMillis();
        LocalCap best = null;
        float bestArea = Float.MAX_VALUE;
        for (LocalCap cap : localCaps.keySet()) {
            final View owner = cap.owner == null ? null : cap.owner.get();
            if (!allowsCapOwner(owner) || !cap.registered || (cap.post ? !postsEnabled() && !messagesEnabled() : !snowTargetEnabled(cap.target))
                    || owner == null || !owner.isAttachedToWindow() || !owner.isShown()
                    || owner.getWindowVisibility() != View.VISIBLE || !insideHost(owner, host)
                    || owner.getAlpha() <= .02f || !owner.getLocalVisibleRect(visibleCapOwner)) continue;
            maskMatrix.reset();
            for (View v = owner; v != null; ) {
                maskMatrix.postConcat(v.getMatrix());
                android.view.ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
            }
            owner.getLocationOnScreen(localOrigin);
            localPoint[0] = localPoint[1] = 0f;
            maskMatrix.mapPoints(localPoint);
            maskMatrix.postTranslate(localOrigin[0] - localPoint[0], localOrigin[1] - localPoint[1]);
            if (!maskMatrix.invert(localInverse)) continue;
            localPoint[0] = rawX;
            localPoint[1] = rawY;
            localInverse.mapPoints(localPoint);
            if (!cap.hit.contains(localPoint[0], localPoint[1])
                    || !visibleCapOwner.contains((int) localPoint[0], (int) localPoint[1])) continue;
            final float area = cap.hit.width() * cap.hit.height();
            if (area < bestArea) {
                best = cap;
                bestArea = area;
            }
        }
        if (best == null) return;
        lastLocalDownTime = event.getDownTime();
        shedLocalCap(best, host, now);
    }

    /** The attachment header is a surface, not a clickable child view. */
    public static void shedSurfaceCap(View host) {
        if (host == null || !allowsCapOwner(host) || !capsEnabled() || cameraActive() || ApplicationLoader.mainInterfacePaused) return;
        OriGramSnowEngine engine = surfaces.get(host);
        if (engine == null || engine.caps[0] == null || !snowTargetEnabled(engine.caps[0].local.target)) return;
        shedLocalCap(engine.caps[0].local, host, SystemClock.uptimeMillis());
    }

    private static void shedLocalCap(LocalCap best, View host, long now) {
        final float cover = best.fraction(now);
        if (cover * capCover < .08f) return;
        best.startCover = cover;
        best.shedAt = now;
        if (!activeLocalCaps.contains(best)) activeLocalCaps.add(best);
        OriGramWeatherAudio.snow(Math.min(.65f, cover * capCover * .55f));
        final View drawHost = best.invalidator == null ? null : best.invalidator.get();
        if (drawHost != null) drawHost.invalidate();
        registerFallHost(host);
        host.invalidate();
    }

    private static void advanceLocalCaps(long now) {
        for (int i = activeLocalCaps.size() - 1; i >= 0; i--) {
            LocalCap cap = activeLocalCaps.get(i);
            final View owner = cap.owner == null ? null : cap.owner.get();
            final View drawHost = cap.invalidator == null ? null : cap.invalidator.get();
            if (owner == null || drawHost == null || !owner.isAttachedToWindow() || !hasSnowCaps()) {
                activeLocalCaps.remove(i);
                continue;
            }
            if (cap.fraction(now) >= 1f) {
                cap.shedAt = -1L;
                activeLocalCaps.remove(i);
            } else if (!canRegrowCaps() && now - cap.shedAt >= 750L) {
                activeLocalCaps.remove(i);
            }
            if (drawHost.isShown()) drawHost.invalidate();
        }
    }

    // Global cover and bounded analytic particles for shake and rain.
    private static float capCover = 1f, coverAtShake = 1f, shakeAge = 10f;
    private static long lastCoverFrame;
    private static final android.graphics.RectF sheddingBounds = new android.graphics.RectF();
    private static final Paint sheddingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static void resetCapCover() {
        for (LocalCap cap : localCaps.keySet()) { cap.shedAt = -1L; cap.registered = false; }
        activeLocalCaps.clear();
        capCover = coverAtShake = 1f;
        initialCapGrowth = false;
        shakeAge = 10f;
        lastCoverFrame = 0L;
    }

    public static void onDeviceShake(float force) {
        if (cameraActive() || ApplicationLoader.mainInterfacePaused) return;
        OriGramLeafEngine.shake(force);
        OriGramFogEngine.shake(force);
        OriGramFrostEngine.shake(force);
        if (getShakeAction() == 2) { setOption(1, !fallEnabled()); return; }
        if (!shakeCapsEnabled() || capCover < .08f) return;
        OriGramWeatherAudio.snow(Math.min(1f, capCover * force / 12f));
        initialCapGrowth = false;
        coverAtShake = capCover;
        shakeAge = 0f;
        lastCoverFrame = SystemClock.uptimeMillis();
        invalidateWatchers();
    }

    private static boolean advanceCapCover(long now) {
        if (!hasSnowCaps()) return false;
        final float dt = lastCoverFrame == 0L ? 0f : Math.min(.10f, Math.max(0L, now - lastCoverFrame) / 1000f);
        lastCoverFrame = now;
        final float old = capCover;
        final boolean shedding = shakeAge < .75f;
        shakeAge = Math.min(10f, shakeAge + dt);
        if (shakeAge < .32f) {
            final float progress = shakeAge / .32f;
            capCover = coverAtShake * (1f - progress * (2f - progress));
        } else if (shedding) {
            capCover = 0f;
        } else {
            final float snowGrowth = (initialCapGrowth || canRegrowCaps()) ? capGrowthRate() : 0f;
            final float rainWash = .20f * OriGramFloodEngine.activeRainStrength();
            capCover = Math.max(0f, Math.min(1f, capCover + dt * (snowGrowth - rainWash)));
            if (capCover >= 1f) initialCapGrowth = false;
        }
        final boolean changed = shedding || old != capCover;
        if (changed) {
            for (int i = watchers.size() - 1; i >= 0; i--) {
                final View view = watchers.get(i).get();
                if (view == null) watchers.remove(i);
                else if (view.isAttachedToWindow() && view.isShown() && view.getWindowVisibility() == View.VISIBLE) {
                    view.invalidate();
                }
            }
        }
        return changed;
    }

    private static void paintCap(Canvas canvas, Path base, Path snow, Paint paint, LocalCap local, float alpha,
                                 int baseColor, int snowColor, int baseAlpha, int snowAlpha) {
        final long now = SystemClock.uptimeMillis();
        final float localCover = local.fraction(now);
        // Resume a visible cap if recovery was enabled after it had shed,
        // or if its host was temporarily detached during a menu transition.
        if (recoveringGlobalCaps() && local.invalidator != null) {
            View drawHost = local.invalidator.get();
            if (drawHost != null && drawHost.isAttachedToWindow() && drawHost.isShown()) registerFallHost(drawHost);
        }
        if (canRegrowCaps() && local.shedAt >= 0L && localCover < 1f) {
            View drawHost = local.invalidator == null ? null : local.invalidator.get();
            if (drawHost != null && drawHost.isAttachedToWindow() && drawHost.isShown()) {
                if (!activeLocalCaps.contains(local)) activeLocalCaps.add(local);
                registerFallHost(drawHost);
            }
        }
        final float opacity = Math.min(1f, alpha) * capCover * localCover;
        if (opacity > .002f) {
            float flash = OriGramStormEngine.flash();
            paint.setColor(OriGramStormEngine.litColor(accentSnow?androidx.core.graphics.ColorUtils.blendARGB(OriGramDecorColors.color(OriGramDecorColors.SNOW,System.identityHashCode(local)),0xff000000,.25f):baseColor, flash*.55f));
            paint.setAlpha(Math.round(Math.min(255f, baseAlpha * (1f+flash*.35f)) * opacity));
            canvas.drawPath(base, paint);
            paint.setColor(OriGramStormEngine.litColor(snowTint(snowColor,System.identityHashCode(local)), flash*.75f));
            paint.setAlpha(Math.round(Math.min(255f, snowAlpha * (1f+flash*.45f)) * opacity));
            canvas.drawPath(snow, paint);
        }
        final float localAge = local.shedAt < 0L ? 10f : Math.max(0L, now - local.shedAt) / 1000f;
        if (localAge < .75f) drawShedParticles(canvas, snow, alpha, localAge, local.startCover * capCover);
        if (shakeAge < .75f) drawShedParticles(canvas, snow, alpha, shakeAge, coverAtShake * localCover);
    }

    private static void drawShedParticles(Canvas canvas, Path snow, float alpha, float age, float cover) {
        if (cover < .08f || snow.isEmpty()) return;
        snow.computeBounds(sheddingBounds, true);
        final float width = sheddingBounds.width();
        if (width <= 0f) return;
        final int count = Math.min(12, Math.max(2, Math.round(width / dp(25))));
        for (int i = 0; i < count; i++) {
            sheddingPaint.setColor(snowTint(0xfff5faff,i));
            final float t = age - (i % 4) * .035f;
            if (t <= 0f || t >= .62f) continue;
            final float x = sheddingBounds.left + width * (i + .5f) / count;
            final float drift = dp((i % 2 == 0 ? -1 : 1) * (12f + i % 4 * 8f)) * t;
            final float y = sheddingBounds.centerY() + dp(-14f * t + 145f * t * t);
            sheddingPaint.setAlpha(Math.round(225f * Math.min(1f, alpha) * cover * (1f - t / .62f)));
            canvas.drawCircle(x + drift, y, dp(.75f + (i % 3) * .37f), sheddingPaint);
        }
    }

    /** One combined mask per visible chat list; independent of accumulated snow. */
    public static void registerMessageFallOccluder(View owner, Path contour) {
        if (fallOverMessages() || contour == null || contour.isEmpty()) {
            clearFallOccluder(owner);
            return;
        }
        registerFallMask(owner, owner, 0, 0, owner.getWidth(), owner.getHeight(), 0, 0, contour);
    }

    // Continuous, shallow snow along the outer top of a post or message run.
    // Stable per-message shapes, bounded cache, no per-message views or timers.
    private static final android.util.LruCache<Long, PostCap> postCaps = new android.util.LruCache<>(96);
    private static final Paint postPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static void drawPostCap(Canvas canvas, View host, long seed, float left, float top,
                                   float right, float leftRadius, float rightRadius, float alpha) {
        if (host != null) watch(host);
        if (!allowsCapOwner(host) || (!postsEnabled() && !messagesEnabled()) || cameraActive() || alpha <= .01f || right - left < dp(24)) return;
        PostCap cap = postCaps.get(seed);
        if (cap == null) {
            cap = new PostCap(seed);
            postCaps.put(seed, cap);
        }
        cap.update(right - left, leftRadius, rightRadius, false);
        drawCachedPostCap(canvas, cap, left, top, alpha * editorScreenAlpha());
    }

    /** Static sticker roof samples are normalized and cached by the decoded bitmap. */
    public static void drawStickerCap(Canvas canvas, View host, long seed, float left, float top,
                                      float right, float height, float[] edge, float alpha) {
        if (host != null) watch(host);
        if (!allowsCapOwner(host) || (!postsEnabled() && !messagesEnabled()) || cameraActive()
                || alpha <= .01f || right - left < dp(24)) return;
        PostCap cap = postCaps.get(seed);
        if (cap == null) {
            cap = new PostCap(seed);
            postCaps.put(seed, cap);
        }
        cap.updateSticker(right - left, height, edge);
        drawCachedPostCap(canvas, cap, left, top, alpha * editorScreenAlpha());
    }

    /** Round video snow uses the same message/post settings, with a circular rim. */
    public static void drawRoundVideoCap(Canvas canvas, long seed, float left, float top,
                                         float diameter, float alpha) {
        if (settingsPreviewActive() || (!postsEnabled() && !messagesEnabled()) || cameraActive() || alpha <= .01f || diameter < dp(24)) return;
        PostCap cap = postCaps.get(seed);
        if (cap == null) {
            cap = new PostCap(seed);
            postCaps.put(seed, cap);
        }
        cap.update(diameter, diameter / 2f, diameter / 2f, true);
        drawCachedPostCap(canvas, cap, left, top, alpha * editorScreenAlpha());
    }

    public static void registerPostCapTouch(View host, long seed, float left, float top, float right, float bottom) {
        PostCap cap = postCaps.get(seed);
        if (cap != null) registerLocalCap(cap.local, host, host, left, top, right, bottom, true);
    }

    private static void drawCachedPostCap(Canvas canvas, PostCap cap, float left, float top, float alpha) {
        final int save = canvas.save();
        canvas.translate(left, top);
        paintCap(canvas, cap.base, cap.snow, postPaint, cap.local, alpha, 0xffc7dfed, 0xfff5faff, 180, 235);
        canvas.restoreToCount(save);
    }

    private static final class PostCap {
        final LocalCap local = new LocalCap();
        final Path base = new Path(), snow = new Path();
        final long seed;
        float width = -1, leftCorner, rightCorner;
        boolean round;
        float[] stickerEdge;
        float stickerHeight;
        PostCap(long seed) { this.seed = seed; }

        private float topEdge(float x, float w) {
            if (stickerEdge != null && stickerEdge.length > 4) {
                final int count = stickerEdge.length - 3;
                final float p = Math.max(0f, Math.min(count - 1f, x / w * (count - 1)));
                final int i = Math.min(count - 2, (int) p);
                return (stickerEdge[3 + i] + (stickerEdge[4 + i] - stickerEdge[3 + i]) * (p - i)) * stickerHeight;
            }
            if (!round) return 0f;
            final float r = w / 2f, dx = x - r;
            return r - (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
        }

        void update(float w, float lr, float rr, boolean circular) {
            if (stickerEdge == null && width == w && leftCorner == lr && rightCorner == rr && round == circular) return;
            stickerEdge = null;
            width = w;
            leftCorner = lr;
            rightCorner = rr;
            round = circular;
            build(w, lr, rr);
        }

        void updateSticker(float w, float height, float[] edge) {
            if (stickerEdge == edge && width == w && stickerHeight == height) return;
            stickerEdge = edge;
            stickerHeight = height;
            width = w;
            leftCorner = rightCorner = 0f;
            round = false;
            build(w, 0f, 0f);
        }

        private void build(float w, float lr, float rr) {
            // Circular media follows its arc; sticker snow follows its sampled roof.
            final float leftMargin = round ? w * .18f : Math.max(dp(2), lr + dp(.75f));
            final float rightMargin = round ? w * .18f : Math.max(dp(2), rr + dp(.75f));
            final float span = w - leftMargin - rightMargin;
            base.rewind();
            snow.rewind();
            if (span < dp(8)) return;
            final int samples = Math.max(10, Math.min(120, Math.round(span / dp(3))));
            final float height = Math.min(dp(3.2f), Math.max(dp(1.7f), w * .035f));
            final float phase = (seed % 8191) * .017f;
            for (int layer = 0; layer < 2; layer++) {
                final Path p = layer == 0 ? base : snow;
                p.rewind();
                for (int i = 0; i <= samples; i++) {
                    final float u = i / (float) samples;
                    final float x = leftMargin + span * u;
                    final float edge = topEdge(x, w);
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 9f);
                    final float profile = .28f + .72f * driftProfile(u, phase, span);
                    final float y = edge - height * taper * profile;
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                for (int i = samples; i >= 0; i--) {
                    final float u = i / (float) samples;
                    final float x = leftMargin + span * u;
                    final float edge = topEdge(x, w);
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 9f);
                    final float profile = .35f + .65f * driftProfile(1f - u, phase + .7f, span);
                    p.lineTo(x, edge + taper * height * profile * (layer == 0 ? .57f : .32f));
                }
                p.close();
            }
        }
    }

    public static void watch(View view) {
        for (int i = watchers.size() - 1; i >= 0; i--) {
            final View existing = watchers.get(i).get();
            if (existing == view) return;
            if (existing == null) watchers.remove(i);
        }
        watchers.add(new WeakReference<>(view));
    }

    // The top separate dialog owns rain and lightning; attached sheets
    // are already covered by the activity canvas. No additional frame clock.
    private static final ArrayList<WeakReference<View>> weatherSheets = new ArrayList<>();

    private static View topWeatherSheet() {
        for (int i = weatherSheets.size() - 1; i >= 0; i--) {
            View view = weatherSheets.get(i).get();
            if (view == null || !view.isAttachedToWindow() || !view.isShown()
                    || view.getWindowVisibility() != View.VISIBLE) weatherSheets.remove(i);
            else return view;
        }
        return null;
    }

    private static void registerWeatherSheet(View host) {
        for (int i = weatherSheets.size() - 1; i >= 0; i--)
            if (weatherSheets.get(i).get() == host) return;
        weatherSheets.add(new WeakReference<>(host));
        invalidateWeatherHosts();
    }

    public static void releaseWeatherOverlay(View host) {
        boolean removed = fallHosts.remove(host) != null;
        mediaMasks.remove(host);
        messageMasks.remove(host);
        liveContentMasks.remove(host);
        viewerMediaMasks.remove(host);
        for (int i = weatherSheets.size() - 1; i >= 0; i--) {
            View view = weatherSheets.get(i).get();
            if (view == null || view == host) {
                weatherSheets.remove(i);
                removed |= view == host;
            }
        }
        OriGramFloodRefraction.clearForHost(host);
        if (removed) invalidateWeatherHosts();
    }

    // All full-window weather fields use one screen-space extent, not the
    // changing measured bounds of a dialog, keyboard or photo transition.
    static void weatherScreenSize(View host, android.graphics.Point out) {
        if (host == settingsPreviewHost) { out.set(host.getWidth(), host.getHeight()); return; }
        android.view.Display display = host.getDisplay();
        if (display != null) display.getRealSize(out);
        else out.set(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y);
        if (out.x <= 0 || out.y <= 0) out.set(Math.max(1, host.getWidth()), Math.max(1, host.getHeight()));
    }

    // One temporary simulation destination while the effects editor is visible.
    // Saved options are untouched; closing the editor restores normal routing.
    private static View settingsPreviewHost, settingsPreviewPanel;
    private static WeakReference<View> editorDecorationPanel;
    private static float editorScreenAlpha = 1f;

    // The editor's own rim stays visible during the background weather fade.
    // Keep a weak reference; this is not a second weather simulation host.
    public static void setEditorDecorationPanel(View panel) {
        View previous = editorDecorationPanel == null ? null : editorDecorationPanel.get();
        editorDecorationPanel = panel == null ? null : new WeakReference<>(panel);
        if (previous != null) previous.invalidate();
        if (panel != null) panel.invalidate();
    }

    private static float decorationAlpha(View owner) {
        View panel = editorDecorationPanel == null ? null : editorDecorationPanel.get();
        return owner != null && panel == owner ? 1f : editorScreenAlpha();
    }

    public static void setEditorScreenAlpha(float alpha) {
        editorScreenAlpha = Math.max(0f, Math.min(1f, alpha));
        invalidateWeatherHosts();
    }

    static float editorScreenAlpha() {
        return settingsPreviewActive() ? 1f : editorScreenAlpha;
    }

    private static int saveScreenWeather(Canvas canvas, View host, float top, float bottom) {
        float alpha = editorScreenAlpha();
        if (alpha >= .999f) return canvas.save();
        return canvas.saveLayerAlpha(0, top, host.getWidth(), bottom, Math.round(alpha * 255f));
    }

    public static boolean settingsPreviewActive() { return settingsPreviewHost != null; }

    public static void beginSettingsPreview(View host) {
        if (settingsPreviewHost == host) return;
        settingsPreviewHost = host;
        settingsPreviewPanel = null;
        fallHosts.clear();
        OriGramFloodRefraction.clear();
        OriGramWeatherMediaFilter.clear();
        OriGramStormEngine.pauseForHostTransfer();
        invalidateWeatherHosts();
        host.invalidate();
    }

    public static void setSettingsPreviewPanel(View panel) {
        if (settingsPreviewHost != null) settingsPreviewPanel = panel;
    }

    public static void endSettingsPreview(View host) {
        if (settingsPreviewHost != host) return;
        releaseWeatherOverlay(host);
        settingsPreviewHost = settingsPreviewPanel = null;
        OriGramFloodRefraction.clear();
        OriGramStormEngine.pauseForHostTransfer();
        invalidateWeatherHosts();
    }

    static boolean allowsWeatherHost(View host) {
        return settingsPreviewHost == null || host == settingsPreviewHost;
    }

    private static boolean allowsCapOwner(View owner) {
        return settingsPreviewHost == null || owner == settingsPreviewPanel
                || owner != null && insideHost(owner, settingsPreviewHost);
    }

    static void weatherLocation(View host, int[] out) {
        if (host == settingsPreviewHost) { out[0] = out[1] = 0; }
        else host.getLocationOnScreen(out);
    }

    static float weatherTouchX(View host, android.view.MotionEvent event) {
        return host != null && host == settingsPreviewHost ? event.getX() : event.getRawX();
    }

    static float weatherTouchY(View host, android.view.MotionEvent event) {
        return host != null && host == settingsPreviewHost ? event.getY() : event.getRawY();
    }

    public static void drawSettingsPreview(Canvas canvas, View host, int background) {
        if (host != settingsPreviewHost || !canDrawWeather(host, true, 0, host.getHeight())) return;
        watch(host);
        registerFallHost(host);
        if (inWeatherPass(STORM, true, host)) drawStormBackground(canvas, host, 0, host.getHeight(), true);
        drawWeatherPass(canvas, host, background, 0, host.getHeight(), true, null, 0, 0);
    }

    private static boolean canDrawWeather(View host, boolean active, float top, float bottom) {
        return allowsWeatherHost(host) && active && !cameraActive() && !ApplicationLoader.mainInterfacePaused
                && host.isShown() && host.getWindowVisibility() == View.VISIBLE && bottom > top;
    }

    private static void stopDrawingHost(View host) {
        fallHosts.remove(host);
        OriGramFloodRefraction.clearForHost(host);
    }


    // Separate message and media silhouettes, reused by all weather layers.
    public static final int SNOW = 0, RAIN = 1, STORM = 2, FROST = 3, LEAVES = 4, FOG = 5, FIREWORKS = 6;
    public static final int NATIVE_SNOW = 7, NATIVE_FIREWORKS = 8;
    public static final int CHAT_BEHIND = 0, CHAT_FRONT = 1, EVERYWHERE_BEHIND = 2, EVERYWHERE_FRONT = 3;
    private static final String[] layerKeys = {"snow", "rain", "storm", "frost", "leaves", "fog", "fireworks", "native_snow", "native_fireworks"};
    private static final int[] placementModes = {-1,-1,-1,-1,-1,-1,-1,-1,-1};
    private static final java.util.WeakHashMap<View, SnowflakesEffect> nativeSnow = new java.util.WeakHashMap<>();
    private static final java.util.WeakHashMap<View, FireworksEffect> nativeFireworks = new java.util.WeakHashMap<>();

    public static int getPlacement(int effect) {
        int mode = placementModes[effect];
        if (mode < 0) {
            int fallback = effect >= NATIVE_SNOW || effect == FROST
                    || legacyOverMessages(effect) && legacyOverMedia(effect) ? EVERYWHERE_FRONT : EVERYWHERE_BEHIND;
            mode = Math.max(CHAT_BEHIND, Math.min(EVERYWHERE_FRONT,
                    prefs().getInt("placement_" + layerKeys[effect], fallback)));
            placementModes[effect] = mode;
        }
        return mode;
    }

    public static void setPlacement(int effect, int mode) {
        mode = Math.max(CHAT_BEHIND, Math.min(EVERYWHERE_FRONT, mode));
        placementModes[effect] = mode;
        prefs().edit().putInt("placement_" + layerKeys[effect], mode).apply();
        invalidateWeatherHosts();
    }

    public static void resetPlacement(int effect) {
        setPlacement(effect, effect == FROST || effect >= NATIVE_SNOW ? EVERYWHERE_FRONT : EVERYWHERE_BEHIND);
    }

    private static boolean chatWeatherHost(View host) {
        if (host == settingsPreviewHost) return true;
        for (View current = host; current != null;) {
            if (current instanceof org.telegram.ui.ChatActivity.ChatActivityFragmentView) return true;
            if (!(current.getParent() instanceof View)) break;
            current = (View) current.getParent();
        }
        if (host instanceof org.telegram.ui.ActionBar.ActionBarLayout)
            return ((org.telegram.ui.ActionBar.ActionBarLayout) host).getLastFragment() instanceof org.telegram.ui.ChatActivity;
        org.telegram.ui.LaunchActivity launch = org.telegram.ui.LaunchActivity.instance;
        return launch != null && host == launch.getMainContainerFrameLayout()
                && org.telegram.ui.LaunchActivity.getLastFragment() instanceof org.telegram.ui.ChatActivity;
    }

    public static boolean effectAllowedOn(int effect, View host) {
        return getPlacement(effect) >= EVERYWHERE_BEHIND || chatWeatherHost(host);
    }
    private static final java.util.WeakHashMap<View, Path> messageMasks = new java.util.WeakHashMap<>();
    private static final java.util.WeakHashMap<View, Path> mediaMasks = new java.util.WeakHashMap<>();
    private static final java.util.WeakHashMap<View, WeakReference<Runnable>> liveContentMasks = new java.util.WeakHashMap<>();
    // Viewer masks belong only to the viewer, never to the underlying chat.
    private static final java.util.WeakHashMap<View, Path> viewerMediaMasks = new java.util.WeakHashMap<>();
    private static final android.graphics.Region touchMask = new android.graphics.Region(), touchClip = new android.graphics.Region();
    private static boolean legacyOverMessages(int effect) {
        if (effect == FROST) return true;
        return effect == SNOW ? getOption(5) : prefs().getBoolean("over_messages_" + layerKeys[effect], false);
    }
    public static void setOverMessages(int effect, boolean value) {
        if (effect == FROST) return;
        if (effect == SNOW) setOption(5, value);
        else { prefs().edit().putBoolean("over_messages_" + layerKeys[effect], value).apply(); invalidateWeatherHosts(); }
    }
    private static boolean legacyOverMedia(int effect) {
        switch (effect) {
            case SNOW: return getOption(7);
            case RAIN: return OriGramFloodEngine.getOption(5);
            case STORM: return OriGramStormEngine.getOption(3);
            case FROST: return true;
            case LEAVES: return OriGramLeafEngine.getOption(3);
            case FIREWORKS: return prefs().getBoolean("over_media_fireworks", false);
            default: return OriGramFogEngine.getOption(3);
        }
    }
    public static void setOverMedia(int effect, boolean value) {
        switch (effect) {
            case SNOW: setOption(7, value); break;
            case RAIN: OriGramFloodEngine.setOption(5, value); break;
            case STORM: OriGramStormEngine.setOption(3, value); break;
            case FROST: break;
            case LEAVES: OriGramLeafEngine.setOption(3, value); break;
            case FOG: OriGramFogEngine.setOption(3, value); break;
            case FIREWORKS: prefs().edit().putBoolean("over_media_fireworks", value).apply(); invalidateWeatherHosts(); break;
        }
    }

    /** Existing split preferences are retained for compatibility. A mixed legacy
     * selection starts in the safer behind-interface mode until explicitly changed. */
    public static boolean overInterface(int effect) {
        return (getPlacement(effect) & 1) != 0;
    }

    public static boolean overMessages(int effect) { return overInterface(effect); }
    public static boolean overMedia(int effect) { return overInterface(effect); }

    public static void setOverInterface(int effect, boolean value) {
        setPlacement(effect, (getPlacement(effect) & 2) | (value ? 1 : 0));
    }

    private static boolean effectEnabled(int effect) {
        switch (effect) {
            case SNOW: return fallVisible();
            case RAIN: return OriGramFloodEngine.enabled();
            case STORM: return OriGramStormEngine.enabled();
            case FROST: return OriGramFrostEngine.visible();
            case LEAVES: return OriGramLeafEngine.visible();
            case FIREWORKS: return OriGramFireworksEngine.enabled();
            case NATIVE_SNOW: return OriGramNativeHolidayEffects.isParticleActive(OriGramNativeHolidayEffects.SNOW);
            case NATIVE_FIREWORKS: return OriGramNativeHolidayEffects.isParticleActive(OriGramNativeHolidayEffects.FIREWORKS);
            default: return OriGramFogEngine.visible();
        }
    }
    public static boolean needsContentMasks() {
        for (int i = 0; i < layerKeys.length; i++)
            if ((effectEnabled(i) || i == STORM && OriGramStormEngine.hasScorches()) && (!overMessages(i) || !overMedia(i))) return true;
        return false;
    }
    private static void setContentMask(java.util.WeakHashMap<View, Path> masks, View owner, Path path) {
        if (path == null || path.isEmpty()) { masks.remove(owner); return; }
        Path stored = masks.get(owner);
        if (stored == null) { stored = new Path(); masks.put(owner, stored); }
        stored.set(path);
    }
    /** The chat owns its updater; the weather engine never keeps a detached chat alive. */
    public static void registerLiveContentMasks(View owner, Runnable update) {
        WeakReference<Runnable> previous = liveContentMasks.get(owner);
        if (previous == null || previous.get() != update) {
            liveContentMasks.put(owner, new WeakReference<>(update));
        }
    }

    private static void refreshLiveContentMasks(View host) {
        if (!needsContentMasks() || host == settingsPreviewHost || viewerMediaMasks.containsKey(host)) return;
        java.util.Iterator<java.util.Map.Entry<View, WeakReference<Runnable>>> iterator = liveContentMasks.entrySet().iterator();
        while (iterator.hasNext()) {
            java.util.Map.Entry<View, WeakReference<Runnable>> entry = iterator.next();
            View owner = entry.getKey();
            Runnable update = entry.getValue().get();
            if (owner == null || update == null) {
                iterator.remove();
            } else if (owner.isAttachedToWindow() && owner.isShown()
                    && owner.getWindowVisibility() == View.VISIBLE && owner.getRootView() == host.getRootView()) {
                update.run();
            }
        }
    }

    public static void registerContentMasks(View owner, Path messages, Path media) {
        watch(owner);
        setContentMask(messageMasks, owner, messages);
        setContentMask(mediaMasks, owner, media);
    }
    public static void registerViewerMediaMask(View owner, Path media) {
        if (media == null) {
            viewerMediaMasks.remove(owner);
        } else {
            Path stored = viewerMediaMasks.get(owner);
            if (stored == null) { stored = new Path(); viewerMediaMasks.put(owner, stored); }
            // An empty path still marks the viewer during its opening animation.
            stored.set(media);
        }
    }
    private static boolean mapContentMask(View host, View owner, Path path) {
        if (owner == null || !owner.isAttachedToWindow() || !owner.isShown() ||
                owner.getRootView() != host.getRootView() || owner.getWindowVisibility() != View.VISIBLE) return false;
        maskMatrix.reset();
        for (View v = owner; v != null; ) {
            if (v.getAlpha() <= .02f) return false;
            maskMatrix.postConcat(v.getMatrix());
            android.view.ViewParent parent = v.getParent();
            v = parent instanceof View ? (View) parent : null;
        }
        host.getLocationOnScreen(windowOrigin);
        owner.getLocationOnScreen(maskOrigin);
        maskZero[0] = maskZero[1] = 0f;
        maskMatrix.mapPoints(maskZero);
        maskMatrix.postTranslate(maskOrigin[0] - windowOrigin[0] - maskZero[0], maskOrigin[1] - windowOrigin[1] - maskZero[1]);
        path.transform(maskMatrix, maskPath);
        return true;
    }
    private static void clipContentMap(Canvas canvas, View host, java.util.WeakHashMap<View, Path> masks) {
        for (java.util.Map.Entry<View, Path> entry : masks.entrySet()) {
            if (!mapContentMask(host, entry.getKey(), entry.getValue())) continue;
            if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutPath(maskPath);
            else canvas.clipPath(maskPath, android.graphics.Region.Op.DIFFERENCE);
        }
    }
    private static void clipContent(Canvas canvas, View host, int effect) {
        if (!effectEnabled(effect) && !(effect == STORM && OriGramStormEngine.hasScorches())) return;
        if (host == settingsPreviewHost) {
            if (!overMessages(effect)) clipPreviewMask(canvas, messageMasks.get(host));
            if (!overMedia(effect)) clipPreviewMask(canvas, mediaMasks.get(host));
            return;
        }
        if (viewerMediaMasks.containsKey(host)) {
            if (!overMedia(effect)) {
                Path media = viewerMediaMasks.get(host);
                if (media != null && !media.isEmpty()) {
                    if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutPath(media);
                    else canvas.clipPath(media, android.graphics.Region.Op.DIFFERENCE);
                }
            }
            return;
        }
        if (!overInterface(effect)) {
            clipBehindCapsules(canvas, host);
            clipContentMap(canvas, host, messageMasks);
            clipContentMap(canvas, host, mediaMasks);
        }
    }
    private static void clipPreviewMask(Canvas canvas, Path path) {
        if (path == null || path.isEmpty()) return;
        if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutPath(path);
        else canvas.clipPath(path, android.graphics.Region.Op.DIFFERENCE);
    }

    private static boolean hitPreviewMask(View host, Path path, float x, float y) {
        if (path == null || path.isEmpty()) return false;
        touchClip.set(0, 0, host.getWidth(), host.getHeight());
        touchMask.setPath(path, touchClip);
        return touchMask.contains((int)x, (int)y);
    }

    private static boolean hitContentMap(View host, float x, float y, java.util.WeakHashMap<View, Path> masks) {
        for (java.util.Map.Entry<View, Path> entry : masks.entrySet()) {
            if (!mapContentMask(host, entry.getKey(), entry.getValue())) continue;
            touchClip.set(0, 0, host.getWidth(), host.getHeight());
            touchMask.setPath(maskPath, touchClip);
            if (touchMask.contains((int)x, (int)y)) return true;
        }
        return false;
    }
    static boolean frostMaskedAt(View host, float rawX, float rawY) {
        if (host == settingsPreviewHost) {
            return (!overMessages(FROST) && hitPreviewMask(host, messageMasks.get(host), rawX, rawY))
                    || (!overMedia(FROST) && hitPreviewMask(host, mediaMasks.get(host), rawX, rawY));
        }
        host.getLocationOnScreen(windowOrigin);
        float x = rawX - windowOrigin[0], y = rawY - windowOrigin[1];
        refreshLiveContentMasks(host);
        if (viewerMediaMasks.containsKey(host)) {
            Path media = viewerMediaMasks.get(host);
            if (overMedia(FROST) || media == null || media.isEmpty()) return false;
            touchClip.set(0, 0, host.getWidth(), host.getHeight());
            touchMask.setPath(media, touchClip);
            return touchMask.contains((int)x, (int)y);
        }
        return (!overMessages(FROST) && hitContentMap(host,x,y,messageMasks))
                || (!overMedia(FROST) && hitContentMap(host,x,y,mediaMasks));
    }
    // RenderEffect affects the whole view, not the clipped weather canvas.
    static boolean allowRainRefraction() { return overMessages(RAIN) && overMedia(RAIN); }

    private static final Path fogPanelPath = new Path();
    private static final android.graphics.RectF fogPanelRect = new android.graphics.RectF();
    private static final float[] fogPanelRadii = new float[8];
    private static final int[] fogPanelOrigin = new int[2], fogHostOrigin = new int[2];

    private static boolean clipWeatherPanel(Canvas canvas, View host,
                                            View panel, int horizontalPadding, int topPadding) {
        if (panel != null) {
            // Keep fog in the activity behind a separate sheet. Only paint the
            // actual sheet surface here, not its transparent full-screen scrim.
            panel.getLocationOnScreen(fogPanelOrigin);
            host.getLocationOnScreen(fogHostOrigin);
            float x = fogPanelOrigin[0] - fogHostOrigin[0];
            float y = fogPanelOrigin[1] - fogHostOrigin[1];
            float left = x + horizontalPadding, right = x + panel.getWidth() - horizontalPadding;
            float panelTop = y + topPadding, panelBottom = y + panel.getHeight();
            if (right <= left || panelBottom <= panelTop) {canvas.clipRect(0,0,0,0);return false;}
            fogPanelPath.rewind();
            float r = dp(12);
            fogPanelRect.set(left, panelTop, right, panelBottom);
            fogPanelRadii[0] = fogPanelRadii[1] = fogPanelRadii[2] = fogPanelRadii[3] = r;
            fogPanelPath.addRoundRect(fogPanelRect, fogPanelRadii, Path.Direction.CW);
            canvas.clipPath(fogPanelPath);
        }
        return true;
    }

    public static boolean hasActiveWeatherEffects() {
        if (OriGramStormEngine.hasScorches()) return true;
        for (int i = 0; i < layerKeys.length; i++) if (effectEnabled(i)) return true;
        return false;
    }

    private static void drawStormBackground(Canvas canvas, View host, float top, float bottom, boolean advance) {
        if (!OriGramStormEngine.enabled()) return;
        if (advance) OriGramStormEngine.prepare(host, top, bottom);
        // No ambient tint; the storm timeline still advances before other effects draw.
    }

    private static boolean inWeatherPass(int effect, boolean foreground, View host) {
        return effectAllowedOn(effect, host) && overInterface(effect) == foreground && (effectEnabled(effect)
                || effect == STORM && OriGramStormEngine.hasScorches());
    }

    private static boolean hasWeatherPass(boolean foreground, View host) {
        for (int i = 0; i < layerKeys.length; i++) {
            if (inWeatherPass(i, foreground, host)) return true;
        }
        return false;
    }

    /** Background and foreground are actual draw passes, not silhouettes cut
     * from a single overlay. Every particle effect uses the same placement policy. */
    private static void drawWeatherPass(Canvas canvas, View host, int background, float top, float bottom,
                                        boolean foreground, View panel, int horizontalPadding, int topPadding) {
        int save = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        if (!clipWeatherPanel(canvas, host, panel, horizontalPadding, topPadding)) {
            canvas.restoreToCount(save);
            return;
        }
        if (inWeatherPass(SNOW, foreground, host))
            GLOBAL_FALL.drawFall(canvas, host.getWidth(), host.getHeight(), 0, background, host);
        if (inWeatherPass(RAIN, foreground, host)) OriGramFloodEngine.draw(canvas, host, top, bottom);
        boolean storm = inWeatherPass(STORM, foreground, host);
        if (storm) OriGramStormEngine.drawReflection(canvas, host, top, bottom);
        if (inWeatherPass(LEAVES, foreground, host)) OriGramLeafEngine.draw(canvas, host, top, bottom,
                OriGramFloodEngine.enabled(), OriGramFrostEngine.enabled(), true);
        if (inWeatherPass(FOG, foreground, host)) OriGramFogEngine.draw(canvas, host, top, bottom);
        if (inWeatherPass(FIREWORKS, foreground, host)) OriGramFireworksEngine.draw(canvas, host, top, bottom);
        if (inWeatherPass(FROST, foreground, host)) OriGramFrostEngine.draw(canvas, host, top, bottom);
        if (storm) OriGramStormEngine.draw(canvas, host, top, bottom);
        if (inWeatherPass(NATIVE_SNOW, foreground, host)) {
            SnowflakesEffect effect = nativeSnow.get(host);
            if (effect == null) { effect = new SnowflakesEffect(0); nativeSnow.put(host, effect); }
            effect.onDraw(host, canvas);
        } else if (!effectEnabled(NATIVE_SNOW)) nativeSnow.remove(host);
        if (inWeatherPass(NATIVE_FIREWORKS, foreground, host)) {
            FireworksEffect effect = nativeFireworks.get(host);
            if (effect == null) { effect = new FireworksEffect(); nativeFireworks.put(host, effect); }
            effect.onDraw(host, canvas);
        } else if (!effectEnabled(NATIVE_FIREWORKS)) nativeFireworks.remove(host);
        canvas.restoreToCount(save);
    }

    /** Called after the wallpaper/flat background and before UI children draw. */
    public static void drawBackgroundWeather(Canvas canvas, View host, int background) {
        watch(host);
        if (!hasWeatherPass(false, host) || !canDrawWeather(host, true, 0, host.getHeight())) return;
        registerFallHost(host);
        int save = saveScreenWeather(canvas, host, 0, host.getHeight());
        if (inWeatherPass(STORM, false, host)) drawStormBackground(canvas, host, 0, host.getHeight(), true);
        drawWeatherPass(canvas, host, background, 0, host.getHeight(), false, null, 0, 0);
        canvas.restoreToCount(save);
    }

    /** Use the preview scene's coordinates while drawing inside its wallpaper view. */
    public static void drawSettingsPreviewBackground(Canvas canvas, View wallpaper, int background) {
        if (!(wallpaper.getParent() instanceof View)) return;
        View host = (View) wallpaper.getParent();
        watch(wallpaper);
        if (host != settingsPreviewHost || !hasWeatherPass(false, host)
                || !canDrawWeather(host, true, 0, host.getHeight())) return;
        registerFallHost(wallpaper);
        registerFallHost(host);
        int save = canvas.save();
        canvas.translate(-wallpaper.getLeft(), -wallpaper.getTop());
        if (inWeatherPass(STORM, false, host)) drawStormBackground(canvas, host, 0, host.getHeight(), true);
        drawWeatherPass(canvas, host, background, 0, host.getHeight(), false, null, 0, 0);
        canvas.restoreToCount(save);
    }

    public static void drawWindowFall(Canvas canvas, View host, int background, float top, float bottom, boolean active) {
        watch(host);
        if ((!fallVisible() && !OriGramFloodEngine.enabled() && !shakeCapsEnabled() && !recoveringGlobalCaps() && activeLocalCaps.isEmpty() && !OriGramStormEngine.enabled() && !OriGramStormEngine.hasScorches() && !OriGramFrostEngine.visible() && !OriGramLeafEngine.visible() && !OriGramFogEngine.visible() && !OriGramFireworksEngine.enabled() && !effectEnabled(NATIVE_SNOW) && !effectEnabled(NATIVE_FIREWORKS))
                || !canDrawWeather(host, active, top, bottom)) {
            stopDrawingHost(host);
            return;
        }
        registerFallHost(host);
        final int fadeSave = saveScreenWeather(canvas, host, top, bottom);
        if (inWeatherPass(STORM, true, host)) drawStormBackground(canvas, host, top, bottom, topWeatherSheet() == null);
        drawWeatherPass(canvas, host, background, top, bottom, true, null, 0, 0);
        canvas.restoreToCount(fadeSave);
    }

    public static void drawSheetWeather(Canvas canvas, View host, boolean active,
                                        View panel, int horizontalPadding, int topPadding) {
        watch(host);
        if (!canDrawWeather(host, active, 0, host.getHeight())) {
            releaseWeatherOverlay(host);
            return;
        }
        if (!hasWeatherPass(true, host)) {
            releaseWeatherOverlay(host);
            return;
        }
        registerWeatherSheet(host);
        registerFallHost(host);
        final int fadeSave = saveScreenWeather(canvas, host, 0, host.getHeight());
        if (inWeatherPass(STORM, true, host) && topWeatherSheet() == host)
            OriGramStormEngine.prepare(host, 0, host.getHeight());
        drawWeatherPass(canvas, host, Theme.getColor(Theme.key_dialogBackground), 0, host.getHeight(),
                true, panel, horizontalPadding, topPadding);
        canvas.restoreToCount(fadeSave);
    }

    public static void drawMediaWeather(Canvas canvas, View host, boolean active) {
        watch(host);
        if (!canDrawWeather(host, active, 0, host.getHeight()) ||
                (!fallVisible() && !OriGramFloodEngine.enabled() && !OriGramStormEngine.enabled() && !OriGramStormEngine.hasScorches() &&
                 !OriGramFrostEngine.visible() && !OriGramLeafEngine.visible() && !OriGramFogEngine.visible() && !OriGramFireworksEngine.enabled() && !effectEnabled(NATIVE_SNOW) && !effectEnabled(NATIVE_FIREWORKS))) {
            stopDrawingHost(host);
            return;
        }
        registerFallHost(host);
        final int fadeSave = saveScreenWeather(canvas, host, 0, host.getHeight());
        if (inWeatherPass(STORM, true, host)) drawStormBackground(canvas, host, 0, host.getHeight(), true);
        drawWeatherPass(canvas, host, 0xff000000, 0, host.getHeight(), true, null, 0, 0);
        canvas.restoreToCount(fadeSave);
    }

    public static void drawSurfaceCap(Canvas canvas, View host, float left, float top, float right,
                                      float bottom, float radius, float alpha) {
        drawSurfaceCap(canvas, host, host, left, top, right, bottom, radius, alpha);
    }

    /** The owner supplies local hit bounds; the drawing ancestor owns invalidation. */
    public static void drawSurfaceCap(Canvas canvas, View host, View invalidator, float left, float top,
                                      float right, float bottom, float radius, float alpha) {
        watch(invalidator);
        if (!allowsCapOwner(host) || !capsEnabled() || cameraActive() || alpha <= 0f) return;
        OriGramSnowEngine engine = surfaces.get(host);
        if (engine == null) {
            engine = new OriGramSnowEngine();
            surfaces.put(host, engine);
        }
        engine.drawOwnedCap(canvas, 0, left, top, right, bottom, radius, alpha, host, invalidator);
    }

    private static float dp(float value) { return AndroidUtilities.dpf2(value); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Cap[] caps = new Cap[4];
    private final Random random = new Random();
    private static final int MAX_FLAKES = 180;
    private float[] x, y, speed, radius, phase, particleAge;
    private long lastFrame;
    private long lastFallSerial = -1;
    private float time;
    private float crystalMotionX, crystalMotionY;

    public void pause() {
        lastFrame = 0L; lastFallSerial = -1;
        crystalMotionX = crystalMotionY = 0f;
        if (this == GLOBAL_FALL) resetMotion();
    }

    public void drawFall(Canvas canvas, int width, int height, float top, int background) {
        if (settingsPreviewActive()) return;
        int save = editorScreenAlpha() < .999f
                ? canvas.saveLayerAlpha(0, top, width, height, Math.round(editorScreenAlpha() * 255f)) : canvas.save();
        drawFall(canvas, width, height, top, background, null);
        canvas.restoreToCount(save);
    }

    private static final int[] snowLightLocation = new int[2];
    // Three reusable sixfold crystal silhouettes. No paths allocated per particle/frame.
    private static final Path[] CRYSTALS = makeCrystals();
    private static Path[] makeCrystals() {
        Path[] shapes = new Path[3];
        for (int kind = 0; kind < shapes.length; kind++) {
            Path p = shapes[kind] = new Path();
            for (int arm = 0; arm < 6; arm++) {
                double angle = arm * Math.PI / 3;
                float ux = (float) Math.cos(angle), uy = (float) Math.sin(angle);
                float vx = -uy, vy = ux;
                p.moveTo(0f, 0f); p.lineTo(ux, uy);
                for (int branch = 0; branch < (kind == 0 ? 1 : 2); branch++) {
                    float t = branch == 0 ? .66f : .38f, length = branch == 0 ? .27f : .17f;
                    for (int sign = -1; sign <= 1; sign += 2) {
                        p.moveTo(t * ux, t * uy);
                        p.lineTo((t + length * .5f) * ux + sign * length * .866f * vx,
                                (t + length * .5f) * uy + sign * length * .866f * vy);
                    }
                }
                if (kind == 2) {
                    p.moveTo(.23f * ux, .23f * uy);
                    p.lineTo(.23f * (float) Math.cos(angle + Math.PI / 3), .23f * (float) Math.sin(angle + Math.PI / 3));
                }
            }
        }
        return shapes;
    }
    private static final android.graphics.RadialGradient FIREFLY_GLOW =
            new android.graphics.RadialGradient(0f, 0f, 1f,
                    new int[]{0xfffff8ad, 0x99d9ff65, 0x28a9e65a, 0x00a9e65a},
                    new float[]{0f, .20f, .52f, 1f}, android.graphics.Shader.TileMode.CLAMP);

    private void drawParticle(Canvas canvas, float px, float py, float r, int index, float lit, boolean light, float visibility) {
        int alpha = Math.min(255, Math.round(55 + index * 37 % 100 + 125f * lit));
        paint.setColor(OriGramStormEngine.litColor(snowTint(light ? 0xff8db0ca : 0xfff0f8ff,index), lit));
        paint.setAlpha(Math.round(alpha * visibility));
        if (particleType == 1) {
            float size = Math.max(dp(2.4f), r * 2.8f);
            int save = canvas.save();
            canvas.translate(px, py);
            // Orthographic projection of a tumbling, flat ice crystal. Rotate the
            // compression axis separately from its in-plane spin.
            float axis = (float) Math.toDegrees(phase[index]) + time * (index % 2 == 0 ? 9f : -7f);
            float angle = time * (.65f + index % 7 * .13f) + phase[index] * 1.7f
                    + crystalMotionX * .9f + crystalMotionY * .55f;
            float face = Math.max(.13f, Math.abs((float) Math.cos(angle)));
            canvas.rotate(axis + crystalMotionX * 28f);
            canvas.scale(size * face, size);
            canvas.rotate((float) Math.toDegrees(phase[index]) + time * (index % 2 == 0 ? 13f : -10f));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(.14f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(CRYSTALS[index % CRYSTALS.length], paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restoreToCount(save);
        } else if (particleType == 2) {
            float pulse = .38f + .62f * (.5f + .5f * (float) Math.sin(time * (1.3f + index % 5 * .19f) + phase[index]));
            float size = Math.max(dp(3f), r * 4.2f);
            int save = canvas.save();
            canvas.translate(px, py);
            canvas.scale(size, size);
            paint.setShader(FIREFLY_GLOW);
            if(accentSnow)paint.setColorFilter(accentGlowFilter(index));
            paint.setAlpha(Math.min(255, Math.round((155f + 70f * lit) * pulse * visibility)));
            canvas.drawCircle(0f, 0f, 1f, paint);
            paint.setShader(null);
            paint.setColorFilter(null);
            paint.setColor(snowTint(light ? 0xff8eb731 : 0xfffffac2,index));
            paint.setAlpha(Math.round((light ? 220f : 255f) * pulse * visibility));
            canvas.drawCircle(0f, 0f, .16f, paint);
            canvas.restoreToCount(save);
        } else {
            canvas.drawCircle(px, py, r, paint);
        }
    }

    private void drawFall(Canvas canvas, int width, int height, float top, int background, View weatherHost) {
        if (width <= 0 || height <= top) return;
        if (x == null) {
            x = new float[MAX_FLAKES];
            y = new float[MAX_FLAKES];
            speed = new float[MAX_FLAKES];
            radius = new float[MAX_FLAKES];
            phase = new float[MAX_FLAKES];
            particleAge = new float[MAX_FLAKES];
            java.util.Arrays.fill(particleAge, .7f);
            for (int i = 0; i < MAX_FLAKES; i++) {
                x[i] = random.nextFloat();
                y[i] = random.nextFloat();
                speed[i] = dp(15 + random.nextFloat() * 32);
                radius[i] = dp(.65f + random.nextFloat() * 1.15f);
                phase[i] = random.nextFloat() * 6.283f;
            }
        }
        final long now = SystemClock.uptimeMillis();
        final float visibility = fallVisibility(now);
        // Other UI redraws and multiple windows must not advance the global
        // particle simulation more often than the selected animation clock.
        final boolean advance = this != GLOBAL_FALL || lastFallSerial != fallFrameSerial;
        final float dt = !advance || lastFrame == 0 ? 0f : Math.min(.10f, Math.max(0, now - lastFrame) / 1000f);
        float moveX = 0f, moveY = 0f;
        if (advance) {
            lastFrame = now;
            lastFallSerial = fallFrameSerial;
            if (motionEnabled() && now - lastMotionInput <= 120) {
                moveX = pendingX;
                moveY = pendingY;
            }
            pendingX = pendingY = 0f;
            updateCapMotion(moveX, moveY, dt);
            float response = Math.min(1f, dt * 5f);
            float targetX = clamp(windX / dp(400f), 1f) + (getTiltEnabled() ? tiltX * .5f : 0f);
            float targetY = clamp(windY / dp(400f), 1f) + (getTiltEnabled() ? (tiltY - 1f) * .35f : 0f);
            crystalMotionX += (targetX - crystalMotionX) * response;
            crystalMotionY += (targetY - crystalMotionY) * response;
            time += dt;
        }
        final float heightRange = height - top;
        final float density = 6500f * 100f / intensity;
        final int limit = Math.min(MAX_FLAKES, Math.max(1, Math.round(54f * intensity / 100f)));
        final int count = Math.min(limit, Math.max(1, (int) (width * heightRange / (dp(1) * dp(1) * density))));
        final boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(background | 0xff000000) > .65;
        boolean flash = weatherHost != null && OriGramStormEngine.flash() > .001f;
        if (flash) weatherLocation(weatherHost, snowLightLocation);
        paint.setStyle(Paint.Style.FILL);
        final boolean water = weatherHost != null && OriGramFloodEngine.hasLiquidWater();
        final boolean tilt = getTiltEnabled();
        final float gx = tilt ? tiltX : 0f, gy = tilt ? tiltY : 1f;
        final float fallScale = (fallSpeed / 100f) * dt * (particleType == 2 ? .48f : 1f);
        final float driftAmplitude = dp(9);
        for (int i = 0; i < count; i++) {
            // Small flakes catch more wind; the larger ones have more inertia.
            final float response = .65f + (i % 7) * .075f;
            final float oldNormalizedX = x[i], oldNormalizedY = y[i];
            final float fall = speed[i] * fallScale;
            x[i] += (fall * gx + moveX * response) / width;
            y[i] += (fall * gy + moveY * response) / heightRange;
            particleAge[i] = Math.min(.7f, particleAge[i] + dt);
            if (x[i] > 1.04f) { x[i] = -.04f; particleAge[i] = 0f; }
            else if (x[i] < -.04f) { x[i] = 1.04f; particleAge[i] = 0f; }
            if (y[i] > 1.04f) {
                y[i] = -.04f;
                x[i] = random.nextFloat(); particleAge[i] = 0f;
            } else if (y[i] < -.04f) {
                y[i] = 1.04f;
                x[i] = random.nextFloat(); particleAge[i] = 0f;
            }
            final float drift = (float) Math.sin(time * .65f + phase[i]) * driftAmplitude;
            final float px = x[i] * width + drift;
            final float py = top + y[i] * heightRange;
            if (water && OriGramFloodEngine.snowInWater(weatherHost, px, py)) {
                if (advance) {
                    final float oldX = oldNormalizedX * width + (float) Math.sin((time - dt) * .65f + phase[i]) * driftAmplitude;
                    final float oldY = top + oldNormalizedY * heightRange;
                    if (!OriGramFloodEngine.snowInWater(weatherHost, oldX, oldY)) {
                        OriGramFloodEngine.meltSnow(weatherHost, px, py);
                    }
                    x[i] = random.nextFloat();
                    y[i] = -.04f; particleAge[i] = 0f;
                }
                continue;
            }
            float lit = flash ? OriGramStormEngine.lightAt(px + snowLightLocation[0], py + snowLightLocation[1]) : 0f;
            float birth = Math.min(1f, particleAge[i] / .45f);
            float edge = Math.min(1f, Math.max(0f, Math.min(Math.min(x[i], 1f - x[i]), Math.min(y[i], 1f - y[i])) * 35f));
            final float opacity = visibility * birth * edge;
            if (opacity > 0f) drawParticle(canvas, px, py, radius[i], i, lit, light, opacity);
        }
    }

    public void drawOnChild(Canvas canvas, View parent, View child, float inset, float radius, int slot) {
        drawOnChild(canvas, parent, child, inset, radius, slot, false);
    }

    public void drawOnChild(Canvas canvas, View parent, View child, float inset, float radius, int slot, boolean decorate) {
        if (child == null || child.getParent() != parent || child.getVisibility() != View.VISIBLE
                || child.getAlpha() < .05f || child.getWidth() <= 0 || child.getHeight() <= 0) return;
        registerFallOccluder(child, child, inset, inset, child.getWidth() - inset,
                child.getHeight() - inset, radius, radius, null);
        float w = child.getWidth() - 2f * inset, h = child.getHeight() - 2f * inset;
        boolean round = !decorate && isRoundDecorTarget(w, h, radius);
        if (!capsEnabled() && !(decorate && (garlandCapsulesEnabled() || pineCapsulesEnabled()))
                && !(round && (pineWreathsEnabled() || garlandCirclesEnabled()))) return;
        final int save = canvas.save();
        canvas.translate(child.getLeft(), child.getTop());
        canvas.concat(child.getMatrix());
        if (decorate && decorationsBelowSnow()) drawCapsuleDecor(canvas, parent, inset, inset, child.getWidth() - inset,
                child.getHeight() - inset, radius, child.getAlpha(), slot == 0, null, null, false);
        if (capsEnabled()) drawOwnedCap(canvas, slot, inset, inset, child.getWidth() - inset, child.getHeight() - inset, radius, child.getAlpha(), child, parent);
        if (round) drawRoundDecor(canvas, parent, inset, inset, child.getWidth() - inset, child.getHeight() - inset, radius, child.getAlpha());
        if (decorate && !decorationsBelowSnow()) drawCapsuleDecor(canvas, parent, inset, inset, child.getWidth() - inset,
                child.getHeight() - inset, radius, child.getAlpha(), slot == 0, null, null, false);
        canvas.restoreToCount(save);
    }

    public void drawCap(Canvas canvas, int slot, float left, float top, float right, float bottom, float radius, float alpha) {
        drawOwnedCap(canvas, slot, left, top, right, bottom, radius, alpha, null, null);
    }

    public void drawOwnedCap(Canvas canvas, int slot, float left, float top, float right, float bottom, float radius, float alpha, View owner, View invalidator) {
        if (!allowsCapOwner(owner) || right <= left || bottom <= top || alpha <= 0 || slot < 0 || slot >= caps.length) return;
        Cap cap = caps[slot];
        if (cap == null) cap = caps[slot] = new Cap(slot);
        cap.local.target = snowSurfaceTarget(right - left, bottom - top, radius);
        if (!snowTargetEnabled(cap.local.target)) { cap.local.registered = false; return; }
        cap.update(right - left, bottom - top, radius);
        registerLocalCap(cap.local, owner, invalidator, left, top, right, bottom, false);
        final int save = canvas.save();
        canvas.translate(left, top);
        deformCap(canvas, right - left);
        paint.setStyle(Paint.Style.FILL);
        paintCap(canvas, cap.base, cap.snow, paint, cap.local, alpha * decorationAlpha(owner), 0xffbfdaea, 0xfff5faff, 225, 250);
        canvas.restoreToCount(save);
    }

    // A few uneven rounded mounds, rather than a repeating sine ribbon.
    private static float mound(float x, float center, float width) {
        float t = (x - center) / Math.max(.001f, width);
        return (float) Math.exp(-t * t * 2f);
    }

    private static float driftProfile(float u, float seed, float width) {
        float phase = (float) Math.sin(seed * 1.73f);
        float other = (float) Math.cos(seed * .83f);
        if (width < dp(70)) {
            // A rounded, off-centre cap on small circular controls.
            return .06f + .88f * mound(u, .48f + .09f * phase, .34f)
                    + .24f * mound(u, .70f + .05f * other, .19f);
        }
        // Longer surfaces have separated, uneven piles instead of one stretched strip.
        final int count = Math.max(2, Math.min(6, Math.round(width / dp(76))));
        float profile = .035f;
        for (int i = 0; i < count; i++) {
            final float v = seed + i * 2.37f;
            final float center = (i + .5f + .22f * (float) Math.sin(v)) / count;
            final float spread = (.30f + .10f * (float) Math.cos(v * 1.7f)) / count;
            final float amplitude = .52f + .40f * (.5f + .5f * (float) Math.sin(v * 2.1f));
            profile += amplitude * mound(u, center, spread);
        }
        return Math.min(1.25f, profile);
    }

    private static float snowThickness(float width, float height) {
        final float max = width > dp(180) && height > dp(52) ? 8f : 6f;
        return Math.min(dp(max), Math.max(dp(3f), height * .16f));
    }

    private static int nextCapSeed;

    /** Per-surface cache, including the actual moving contour of composer bumps. */
    public static final class ContourCap {
        private final LocalCap local = new LocalCap();
        private final Path base = new Path(), snow = new Path();
        private final android.graphics.PathMeasure measure = new android.graphics.PathMeasure();
        private final float[] pos = new float[2];
        private final float[] edge = new float[97];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float width = -1, height, lastLeft, lastRight;
        private long shape;
        private boolean custom;
        private final float seed = ++nextCapSeed * 1.618f;

        /** A single cap moves between the collapsed button and the menu overlay. */
        public void drawMoving(Canvas canvas, View owner, android.graphics.RectF body, float leftRadius,
                               float rightRadius, float alpha) {
            if (owner != null && local.owner != null && local.owner.get() != owner) {
                local.owner = new WeakReference<>(owner);
            }
            draw(canvas, owner, body, leftRadius, rightRadius, null, 0L, alpha);
        }

        public void draw(Canvas canvas, View owner, android.graphics.RectF body, float leftRadius,
                         float rightRadius, Path contour, long shapeKey, float alpha) {
            if (owner != null) watch(owner);
            if (!allowsCapOwner(owner) || !capsEnabled() || cameraActive() || alpha <= .01f || body.width() < dp(16) || body.height() < dp(13)) return;
            local.target = snowSurfaceTarget(body.width(), body.height(), Math.min(leftRadius, rightRadius));
            if (!snowTargetEnabled(local.target)) { local.registered = false; return; }
            registerLocalCap(local, owner, owner, body.left, body.top, body.right, body.bottom, false);
            final float w = body.width(), h = body.height();
            final float lr = Math.max(0, Math.min(leftRadius, Math.min(w, h) / 2f));
            final float rr = Math.max(0, Math.min(rightRadius, Math.min(w, h) / 2f));
            if (width != w || height != h || lastLeft != lr || lastRight != rr || shape != shapeKey || custom != (contour != null)) {
                width = w; height = h; lastLeft = lr; lastRight = rr; shape = shapeKey; custom = contour != null;
                final float start = Math.max(dp(2), lr * .28f), end = w - Math.max(dp(2), rr * .28f);
                final int n = Math.min(96, Math.max(8, Math.round((end - start) / dp(3))));
                for (int i = 0; i <= n; i++) {
                    final float x = start + (end - start) * i / n;
                    final float r = x < w / 2f ? lr : rr;
                    final float dx = Math.max(0f, r - Math.min(x, w - x));
                    edge[i] = r - (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
                }
                if (contour != null) {
                    // Sample the real silhouette, not independent bump circles. The top
                    // envelope also follows overlapping/merged composer lenses.
                    measure.setPath(contour, true);
                    final float length = measure.getLength();
                    final int samples = Math.min(1400, Math.max(32, (int) (length / Math.max(1f, dp(.65f)))));
                    for (int i = 0; i <= samples; i++) {
                        if (!measure.getPosTan(length * i / samples, pos, null)) continue;
                        final float x = pos[0] - body.left;
                        if (x < start || x > end) continue;
                        final int k = Math.max(0, Math.min(n, Math.round((x - start) / (end - start) * n)));
                        edge[k] = Math.min(edge[k], pos[1] - body.top);
                    }
                    measure.setPath(null, false);
                }
                final float thickness = snowThickness(w, h);
                for (int layer = 0; layer < 2; layer++) {
                    final Path p = layer == 0 ? base : snow;
                    p.rewind();
                    for (int i = 0; i <= n; i++) {
                        float u = i / (float) n, x = start + (end - start) * u;
                        float taper = Math.min(1f, Math.min(u, 1f - u) * 7f);
                        float lump = driftProfile(u, seed, w);
                        float y = edge[i] - taper * thickness * (.07f + .93f * lump);
                        if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                    }
                    for (int i = n; i >= 0; i--) {
                        float u = i / (float) n, x = start + (end - start) * u;
                        float taper = Math.min(1f, Math.min(u, 1f - u) * 7f);
                        float lump = driftProfile(1f - u, seed + .7f, w);
                        p.lineTo(x, edge[i] + taper * thickness * ((layer == 0 ? .23f : .12f) + .62f * lump));
                    }
                    p.close();
                }
            }
            final int save = canvas.save();
            canvas.translate(body.left, body.top);
            deformCap(canvas, w);
            paintCap(canvas, base, snow, paint, local, alpha * editorScreenAlpha(), 0xffb7d4e5, 0xfff6fbff, 225, 250);
            canvas.restoreToCount(save);
        }
    }

    private static Cap frozenSurface;
    private static PostCap frozenMessage;
    private static final Paint frozenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Static previews share the live contour geometry without registering interactive caps. */
    public static void drawFrozenSurfaceCap(Canvas canvas, float x, float y, float w, float h, float radius) {
        if (w <= 0 || h <= 0 || !snowTargetEnabled(snowSurfaceTarget(w, h, radius))) return;
        if (frozenSurface == null) frozenSurface = new Cap(0);
        frozenSurface.update(w, h, radius);
        drawFrozenCap(canvas, x, y, frozenSurface.base, frozenSurface.snow);
    }

    public static void drawFrozenMessageCap(Canvas canvas, float left, float top, float right, float lr, float rr) {
        if (right <= left) return;
        if (frozenMessage == null) frozenMessage = new PostCap(731L);
        frozenMessage.update(right-left, lr, rr, false);
        drawFrozenCap(canvas, left, top, frozenMessage.base, frozenMessage.snow);
    }

    private static void drawFrozenCap(Canvas canvas, float x, float y, Path base, Path snow) {
        int save = canvas.save();
        canvas.translate(x,y);
        frozenPaint.setColor(accentSnow?androidx.core.graphics.ColorUtils.blendARGB(OriGramDecorColors.color(OriGramDecorColors.SNOW,Math.round(x*31+y)),0xff000000,.25f):0xffbfdaea);
        canvas.drawPath(base, frozenPaint);
        frozenPaint.setColor(snowTint(0xfff5faff,Math.round(x*31+y)));
        canvas.drawPath(snow, frozenPaint);
        canvas.restoreToCount(save);
    }

    private static final class Cap {
        final LocalCap local = new LocalCap();
        final Path base = new Path(), snow = new Path();
        final float seed;
        float width = -1, height, radius;
        Cap(int slot) { seed = ++nextCapSeed * 1.618f + slot * .37f; }

        private float edge(float x, float r, float w) {
            final float dx = x < r ? r - x : Math.max(0, x - (w - r));
            return r - (float) Math.sqrt(Math.max(0, r * r - dx * dx));
        }

        void update(float w, float h, float rr) {
            final float r = Math.min(rr, Math.min(w, h) / 2f);
            if (width == w && height == h && radius == r) return;
            width = w; height = h; radius = r;
            final float start = r * (w < dp(70) ? .44f : .24f), end = w - start;
            final int steps = Math.max(18, Math.min(128, (int) ((end - start) / dp(2))));
            final float thickness = snowThickness(w, h);
            for (int layer = 0; layer < 2; layer++) {
                final Path p = layer == 0 ? base : snow;
                p.rewind();
                for (int i = 0; i <= steps; i++) {
                    final float u = i / (float) steps;
                    final float x = start + (end - start) * u;
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 8f);
                    final float wave = driftProfile(u, seed, w);
                    final float y = edge(x, r, w) - taper * thickness * (.07f + .93f * wave);
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                for (int i = steps; i >= 0; i--) {
                    final float u = i / (float) steps;
                    final float x = start + (end - start) * u;
                    final float taper = Math.min(1f, Math.min(u, 1f - u) * 8f);
                    final float wave = driftProfile(1f - u, seed + .7f, w);
                    final float y = edge(x, r, w) + taper * thickness * ((layer == 0 ? .23f : .12f) + .62f * wave);
                    p.lineTo(x, y);
                }
                p.close();
            }
        }
    }
}
