package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Bounded, deterministic effects sampled directly from animation time.
 * No per-frame objects, random reseeding, wall-clock timers or persistent emitter leaks. */
final class CvsEffectRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    void sparks(Canvas canvas, float age, float x, float y, int count,
                        float radius, int color) {
        paint.setColor(color);
        paint.setAlpha((int) (255f * (1f - age) * (1f - age)));
        for (int i = 0; i < count; i++) {
            double angle = (i * 2.39996323) + .42;
            float speed = radius * (.55f + (i % 5) * .1125f);
            float px = x + (float) Math.cos(angle) * speed * age;
            float py = y + (float) Math.sin(angle) * speed * age - 12f * age + 22f * age * age;
            float size = (2.5f + i % 3) * (1f - .65f * age);
            int save = canvas.save();
            canvas.translate(px, py);
            canvas.rotate(i * 23f + age * 130f);
            canvas.drawRoundRect(-size, -size, size, size, 1, 1, paint);
            canvas.restoreToCount(save);
        }
    }
}
