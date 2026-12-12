package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import java.util.ArrayList;

/** Screen-space scorch marks belong to the weather world, not recycled views. */
final class OriGramStormScorch {
    private static final ArrayList<Mark> marks = new ArrayList<>();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] hostOrigin = new int[2];
    private static long fadeStarted;
    private static final long FADE_MS = 800L;
    static void fadeOut() {
        if (!marks.isEmpty() && fadeStarted == 0L) fadeStarted = SystemClock.elapsedRealtime();
    }
    private static RadialGradient palette(int center, int mid, int outer, int edge) {
        return new RadialGradient(0f, 0f, 1f,
                new int[]{0xff000000 | center, 0xee000000 | mid, 0xb3000000 | outer,
                        0x66000000 | edge, edge}, new float[]{0f,.29f,.55f,.79f,1f}, Shader.TileMode.CLAMP);
    }
    private static final RadialGradient[] soot = {
            palette(0x141414,0x262626,0x45413c,0x625e56),
            palette(0x130f0d,0x241c18,0x452c20,0x5c3521),
            palette(0x101521,0x252b3b,0x394b65,0x637b99),
            palette(0x55514f,0x77716b,0x9c9791,0xc0bcb5),
            palette(0x070709,0x111016,0x27232c,0x514037)
    };
    private static final int[] specks = {0xff211f1e,0xff211914,0xff222b3d,0xff77716b,0xff100e13};

    private static final class Mark {
        final float x, y, strength, radius;
        final long at;
        Mark(float x, float y, float amount, long now) {
            this.x = x; this.y = y; strength = amount; at = now;
            radius = AndroidUtilities.dpf2(28f + 52f * amount);
        }
    }

    private OriGramStormScorch() {}

    private static long life() { return OriGramStormEngine.getScorchDuration() * 1000L; }

    private static void prune(long now, long life) {
        if (fadeStarted != 0L && now - fadeStarted >= FADE_MS) {
            marks.clear();
            fadeStarted = 0L;
            return;
        }
        for (int i = marks.size() - 1; i >= 0; i--) {
            if (now - marks.get(i).at >= life) marks.remove(i);
        }
        if (marks.isEmpty()) fadeStarted = 0L;
    }

    static boolean hasMarks() {
        if (marks.isEmpty()) return false;
        prune(SystemClock.elapsedRealtime(), life());
        return !marks.isEmpty();
    }

    static void hit(View host, float x, float y, float power) {
        if (power <= 0f || x < 0f || y < 0f || x >= host.getWidth() || y >= host.getHeight()) return;
        host.getLocationOnScreen(hostOrigin);
        long now = SystemClock.elapsedRealtime();
        prune(now, life());
        // A new strike after re-enabling must not inherit the previous exit fade.
        if (fadeStarted != 0L) { marks.clear(); fadeStarted = 0L; }
        float amount = Math.min(.72f, .24f + power * .65f);
        // Every hit keeps its own location and age. Only expired marks are removed.
        marks.add(new Mark(hostOrigin[0] + x, hostOrigin[1] + y, amount, now));
    }

    static void draw(Canvas canvas, View host, float top, float bottom) {
        if (marks.isEmpty()) return;
        long now = SystemClock.elapsedRealtime(), life = life();
        prune(now, life);
        if (marks.isEmpty()) return;
        host.getLocationOnScreen(hostOrigin);
        int outer = canvas.save();
        canvas.clipRect(0, top, host.getWidth(), bottom);
        for (int i = 0; i < marks.size(); i++) {
            Mark m = marks.get(i);
            float x = m.x - hostOrigin[0], y = m.y - hostOrigin[1];
            float radius = m.radius * OriGramStormEngine.getScorchSize() / 100f;
            if (x + radius < 0 || x - radius > host.getWidth()
                    || y + radius < top || y - radius > bottom) continue;
            float remaining = Math.max(0f, 1f - (now - m.at) / (float) life);
            float t = fadeStarted == 0L ? 0f : Math.min(1f, (now - fadeStarted) / (float) FADE_MS);
            float strength = m.strength * remaining * (1f - t * t * (3f - 2f * t));
            drawMark(canvas, x, y, radius, strength, OriGramStormEngine.getScorchStyle());
        }
        canvas.restoreToCount(outer);
    }

    static void drawMark(Canvas canvas, float x, float y, float radius, float strength, int style) {
            int save = canvas.save();
            canvas.translate(x, y);
            canvas.scale(radius, radius);
            paint.setShader(soot[style]);
            paint.setAlpha(Math.round(225f * strength));
            canvas.drawCircle(0f, 0f, 1f, paint);
            paint.setShader(null);
            paint.setColor(specks[style]);
            for (int j = 0; j < 13; j++) {
                float a = j * 2.399963f, d = .12f + (j % 5) * .155f;
                paint.setAlpha(Math.round(115f * strength * (1f - d)));
                canvas.drawCircle((float)Math.cos(a)*d, (float)Math.sin(a)*d, .025f+(j%3)*.016f, paint);
            }
            canvas.restoreToCount(save);
    }
}
