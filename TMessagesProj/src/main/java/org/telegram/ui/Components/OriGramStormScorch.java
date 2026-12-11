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
    private static final RadialGradient soot = new RadialGradient(0f, 0f, 1f,
            new int[]{0xff130f0d, 0xee241c18, 0xb3452c20, 0x665c3521, 0x005c3521},
            new float[]{0f, .29f, .55f, .79f, 1f}, Shader.TileMode.CLAMP);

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
        for (int i = marks.size() - 1; i >= 0; i--) {
            if (now - marks.get(i).at >= life) marks.remove(i);
        }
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
            if (x + m.radius < 0 || x - m.radius > host.getWidth()
                    || y + m.radius < top || y - m.radius > bottom) continue;
            float remaining = Math.max(0f, 1f - (now - m.at) / (float) life);
            float strength = m.strength * remaining;
            int save = canvas.save();
            canvas.translate(x, y);
            canvas.scale(m.radius, m.radius);
            paint.setShader(soot);
            paint.setAlpha(Math.round(225f * strength));
            canvas.drawCircle(0f, 0f, 1f, paint);
            paint.setShader(null);
            paint.setColor(0xff211914);
            for (int j = 0; j < 13; j++) {
                float a = j * 2.399963f, d = .12f + (j % 5) * .155f;
                paint.setAlpha(Math.round(115f * strength * (1f - d)));
                canvas.drawCircle((float)Math.cos(a)*d, (float)Math.sin(a)*d, .025f+(j%3)*.016f, paint);
            }
            canvas.restoreToCount(save);
        }
        canvas.restoreToCount(outer);
    }
}
