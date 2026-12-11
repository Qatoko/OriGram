package org.telegram.ui.Components;

import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;

import java.util.WeakHashMap;
import java.util.Iterator;
import java.util.Map;

/** Optional hardware refraction of the actual window content, without bitmap readback. */
final class OriGramFloodRefraction {
    // Each separate window needs its own shader; sharing a single RenderEffect
    // removes the distortion from the activity as soon as a dialog opens.
    private static final WeakHashMap<View, Boolean> hosts = new WeakHashMap<>();
    private static final int[] sourcePosition = new int[2], hostPosition = new int[2];
    private static boolean failed, hasSurface;
    private static final float[] lenses = new float[OriGramFloodEngine.GLASS_COUNT * 4];
    private static int lensCount;
    private static float normalX, normalY, surfacePlane, surfaceTop, phase, waveHeight, motion;

    static boolean supported() {
        return Build.VERSION.SDK_INT >= 33;
    }

    static void resetFailure() {
        failed = false;
    }

    static void clearForHost(View host) {
        hosts.remove(host);
        if (supported()) Api33.clear(host);
    }

    static void clear() {
        hasSurface = false;
        lensCount = 0;
        hosts.clear();
        if (supported()) Api33.clearAll();
    }

    private static boolean valid(View view) {
        return view != null && view.isAttachedToWindow() && view.isShown()
                && view.getWindowVisibility() == View.VISIBLE && view.isHardwareAccelerated()
                && view.getWidth() > 0 && view.getHeight() > 0;
    }

    // Behind a separate sheet the activity and other visible sheets still
    // use exactly the same surface, without painting a second water overlay.
    static void applyBehind(View view) {
        if (!supported() || failed || !valid(view)) {
            clearForHost(view);
            return;
        }
        hosts.put(view, Boolean.TRUE);
        if (hasSurface) update(view, SystemClock.uptimeMillis());
    }

    static void apply(View view, float nx, float ny, float plane, float top,
                      float time, float wave, float agitation, float[] drops, int count) {
        if (!supported() || failed) return;
        if (!valid(view)) return;
        hosts.put(view, Boolean.TRUE);
        sourcePosition[0]=sourcePosition[1]=0;
        normalX = nx;
        normalY = ny;
        surfacePlane = plane;
        surfaceTop = top;
        phase = time;
        waveHeight = wave;
        motion = agitation;
        lensCount = Math.max(0, Math.min(OriGramFloodEngine.GLASS_COUNT, count));
        System.arraycopy(drops, 0, lenses, 0, lenses.length);
        hasSurface = true;
        long now = SystemClock.uptimeMillis();
        Iterator<Map.Entry<View, Boolean>> it = hosts.entrySet().iterator();
        while (it.hasNext()) {
            View host = it.next().getKey();
            if (!valid(host)) {
                if (host == null || !host.isAttachedToWindow()) {
                    if (host != null) Api33.clear(host);
                    it.remove();
                }
            } else {
                if (!update(host, now)) {
                    // A shader failure clears all hosts. Do not reuse the iterator.
                    return;
                }
            }
        }
    }

    private static boolean update(View view, long now) {
        try {
            OriGramSnowEngine.weatherLocation(view, hostPosition);
            Api33.apply(view, normalX, normalY, surfacePlane, surfaceTop, phase,
                    waveHeight, motion, hostPosition[0] - sourcePosition[0],
                    hostPosition[1] - sourcePosition[1], now, lenses, lensCount);
            return true;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            clear();
            FileLog.e(e);
            return false;
        }
    }

    @androidx.annotation.RequiresApi(33)
    private static final class Api33 {
        private static final WeakHashMap<View, State> effects = new WeakHashMap<>();
        private static final class State {
            final RuntimeShader shader = new RuntimeShader(SOURCE);
            long lastUpdate;
            int width, height;
            float offsetX, offsetY;
        }
        private static final String SOURCE =
                "uniform shader content;\n" +
                "uniform float2 bounds;\n" +
                "uniform float2 origin;\n" +
                "uniform float4 surface;\n" + // gravity normal, plane, top offset
                "uniform float4 motion;\n" + // time, density, wave height, agitation
                "uniform float4 lenses[12];\n" +
                "uniform float lensCount;\n" +
                "uniform float weatherAlpha;\n" +
                "half4 main(float2 p) {\n" +
                "  float2 n = surface.xy;\n" +
                "  float2 t = float2(n.y, -n.x);\n" +
                "  float2 q = p + origin - float2(0.0, surface.w);\n" +
                "  float s = dot(q, t);\n" +
                "  float d = dot(q, n) - surface.z;\n" +
                "  float scale = motion.y;\n" +
                "  float phase = motion.x;\n" +
                "  float wave = motion.z * (sin(s / (43.0 * scale) + phase * 3.0) * 0.65 +\n" +
                "      sin(s / (21.0 * scale) - phase * 4.0) * 0.35);\n" +
                "  float depth = d - wave;\n" +
                // Feather below the water line so the rim and dry UI stay stable.
                "  float mask = smoothstep(8.0 * scale, (22.0 + 13.0 * motion.w) * scale, depth);\n" +
                "  float2 lensShift = float2(0.0);\n" +
                "  if (lensCount > 0.5) {\n" +
                "    for (int i = 0; i < 12; ++i) {\n" +
                "      if (float(i) < lensCount) {\n" +
                "        float4 drop = lenses[i];\n" +
                "        float2 delta = q - drop.xy;\n" +
                "        float rr = dot(delta, delta) / max(1.0, drop.z * drop.z);\n" +
                "        if (rr < 1.0) lensShift += delta * (-0.38 * (1.0 - rr) * drop.w);\n" +
                "      }\n" +
                "    }\n" +
                "  }\n" +
                "  if (mask <= 0.001 && dot(lensShift, lensShift) < 0.0001) return content.eval(p);\n" +
                "  float deep = smoothstep(0.0, 180.0 * scale, depth);\n" +
                "  float strength = scale * (1.6 + 2.4 * motion.w + 0.8 * deep);\n" +
                "  float a = sin(s / (28.0 * scale) + depth / (61.0 * scale) - phase * 2.2);\n" +
                "  float b = cos(depth / (37.0 * scale) - s / (72.0 * scale) + phase * 1.6);\n" +
                "  float2 shifted = p + weatherAlpha * (lensShift + (t * a + n * b * 0.65) * strength * mask);\n" +
                "  shifted = clamp(shifted, float2(0.5), bounds - float2(0.5));\n" +
                "  half4 color = content.eval(shifted);\n" +
                "  return color;\n" +
                "}";

        static void apply(View view, float nx, float ny, float plane, float top,
                          float time, float wave, float agitation, float dx, float dy, long now, float[] drops, int count) {
            State state = effects.get(view);
            if (state == null) {
                state = new State();
                effects.put(view, state);
            }
            int width = view.getWidth(), height = view.getHeight();
            if (state.lastUpdate != 0L && now - state.lastUpdate < 32L
                    && state.width == width && state.height == height
                    && state.offsetX == dx && state.offsetY == dy) return;
            state.lastUpdate = now;
            state.width = width;
            state.height = height;
            state.offsetX = dx;
            state.offsetY = dy;
            RuntimeShader shader = state.shader;
            shader.setFloatUniform("bounds", (float) width, (float) height);
            shader.setFloatUniform("origin", dx, dy);
            shader.setFloatUniform("surface", nx, ny, plane, top);
            shader.setFloatUniform("motion", time % 10000f, Math.max(1f, AndroidUtilities.density), wave, agitation);
            shader.setFloatUniform("lenses", drops);
            shader.setFloatUniform("lensCount", (float) count);
            shader.setFloatUniform("weatherAlpha", OriGramSnowEngine.editorScreenAlpha());
            view.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
        }

        static void clear(View view) {
            if (view != null && effects.remove(view) != null) view.setRenderEffect(null);
        }

        static void clearAll() {
            for (View view : effects.keySet()) {
                if (view != null) view.setRenderEffect(null);
            }
            effects.clear();
        }
    }
}
