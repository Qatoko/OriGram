package org.telegram.ui.minigames;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Bounded, deterministic effects sampled directly from animation time.
 * No per-frame objects, random reseeding, wall-clock timers or persistent emitter leaks. */
final class CvsEffectRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    void draw(Canvas canvas, float time) {
        float attack = CvsActionTimeline.effectAge(time, CvsActionTimeline.ATTACK_RELEASE, .34f);
        if (attack >= 0f) {
            // Short message-shaped burst in the strike direction.
            float x = -51f - 43f * attack;
            float y = -53f - 5f * attack;
            paint.setColor(0xffffd477);
            paint.setAlpha((int) (220f * (1f - attack)));
            canvas.drawRoundRect(x - 14, y - 8, x + 12, y + 7, 4, 4, paint);
            path.rewind();
            path.moveTo(x + 1, y + 5);
            path.lineTo(x + 8, y + 5);
            path.lineTo(x + 8, y + 12);
            path.close();
            canvas.drawPath(path, paint);
            paint.setColor(0xff684c39);
            paint.setAlpha((int) (220f * (1f - attack)));
            canvas.drawRoundRect(x - 9, y - 4, x + 6, y - 2, 1, 1, paint);
            canvas.drawRoundRect(x - 9, y, x + 2, y + 2, 1, 1, paint);
        }

        float hit = CvsActionTimeline.effectAge(time, CvsActionTimeline.HIT_START, .38f);
        if (hit >= 0f) sparks(canvas, hit, -14f, -70f, 7, 36f, 0xffffe0a1);

        float death = CvsActionTimeline.effectAge(time, CvsActionTimeline.DEATH_END - .15f, .72f);
        if (death >= 0f) {
            // Pieces of a broken UI/robot, not gore.
            sparks(canvas, death, 44f, -13f, 12, 72f, 0xffc48f8e);
            sparks(canvas, death, 62f, -19f, 6, 48f, 0xffffd477);
        }
    }

    private void sparks(Canvas canvas, float age, float x, float y, int count,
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
