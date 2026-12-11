package org.telegram.ui.Components;

import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;

import java.lang.ref.WeakReference;

/** Optional hardware refraction of the actual window content, without bitmap readback. */
final class OriGramFloodRefraction {
    private static WeakReference<View> owner;
    private static boolean failed;
    private static long lastUpdate;

    static boolean supported() {
        return Build.VERSION.SDK_INT >= 33;
    }

    static void resetFailure() {
        failed = false;
    }

    static void clearForHost(View host) {
        if (owner != null && owner.get() == host) clear();
    }

    static void clear() {
        View view = owner == null ? null : owner.get();
        owner = null;
        lastUpdate = 0L;
        if (supported()) {
            if (view != null) Api33.clear(view);
            Api33.release();
        }
    }

    static void apply(View view, float nx, float ny, float plane, float top,
                      float time, float wave, float agitation) {
        if (!supported() || failed || !view.isHardwareAccelerated()
                || view.getWidth() <= 0 || view.getHeight() <= 0) {
            clear();
            return;
        }
        View previous = owner == null ? null : owner.get();
        if (previous != view) {
            clear();
            owner = new WeakReference<>(view);
        }
        long now = SystemClock.uptimeMillis();
        // Keep the expensive effect update bounded even on 120 Hz displays.
        if (lastUpdate != 0L && now - lastUpdate < 32L) return;
        lastUpdate = now;
        try {
            Api33.apply(view, nx, ny, plane, top, time, wave, agitation);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            clear();
            FileLog.e(e);
        }
    }

    @androidx.annotation.RequiresApi(33)
    private static final class Api33 {
        private static RuntimeShader shader;
        private static final String SOURCE =
                "uniform shader content;\n" +
                "uniform float2 bounds;\n" +
                "uniform float4 surface;\n" + // gravity normal, plane, top offset
                "uniform float4 motion;\n" + // time, density, wave height, agitation
                "half4 main(float2 p) {\n" +
                "  float2 n = surface.xy;\n" +
                "  float2 t = float2(n.y, -n.x);\n" +
                "  float2 q = p - float2(0.0, surface.w);\n" +
                "  float s = dot(q, t);\n" +
                "  float d = dot(q, n) - surface.z;\n" +
                "  float scale = motion.y;\n" +
                "  float phase = motion.x;\n" +
                "  float wave = motion.z * (sin(s / (43.0 * scale) + phase * 3.0) * 0.65 +\n" +
                "      sin(s / (21.0 * scale) - phase * 4.0) * 0.35);\n" +
                "  float depth = d - wave;\n" +
                // Feather below the water line so the rim and dry UI stay stable.
                "  float mask = smoothstep(8.0 * scale, (22.0 + 13.0 * motion.w) * scale, depth);\n" +
                "  if (mask <= 0.001) return content.eval(p);\n" +
                "  float deep = smoothstep(0.0, 180.0 * scale, depth);\n" +
                "  float strength = scale * (1.6 + 2.4 * motion.w + 0.8 * deep);\n" +
                "  float a = sin(s / (28.0 * scale) + depth / (61.0 * scale) - phase * 2.2);\n" +
                "  float b = cos(depth / (37.0 * scale) - s / (72.0 * scale) + phase * 1.6);\n" +
                "  float2 shifted = p + (t * a + n * b * 0.65) * strength * mask;\n" +
                "  shifted = clamp(shifted, float2(0.5), bounds - float2(0.5));\n" +
                "  half4 color = content.eval(shifted);\n" +
                "  return color;\n" +
                "}";

        static void apply(View view, float nx, float ny, float plane, float top,
                          float time, float wave, float agitation) {
            if (shader == null) shader = new RuntimeShader(SOURCE);
            shader.setFloatUniform("bounds", (float) view.getWidth(), (float) view.getHeight());
            shader.setFloatUniform("surface", nx, ny, plane, top);
            shader.setFloatUniform("motion", time % 10000f, Math.max(1f, AndroidUtilities.density), wave, agitation);
            // RenderEffect takes the current uniform values when created.
            view.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
        }

        static void clear(View view) {
            view.setRenderEffect(null);
        }

        static void release() {
            shader = null;
        }
    }
}
