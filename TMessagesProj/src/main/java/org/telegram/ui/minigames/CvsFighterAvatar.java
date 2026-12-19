package org.telegram.ui.minigames;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Reusable, allocation-free circular avatar renderer for the picker and board. */
final class CvsFighterAvatar {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final RectF target = new RectF();

    void draw(Canvas canvas, CvsRoster.Fighter fighter, float cx, float cy, float radius) {
        paint.setColor(fighter.role.color);
        canvas.drawCircle(cx, cy, radius, paint);
        Bitmap bitmap = fighter.avatar;
        if (bitmap != null && !bitmap.isRecycled()) {
            int save = canvas.save();
            clip.rewind();
            clip.addCircle(cx, cy, radius, Path.Direction.CW);
            canvas.clipPath(clip);
            float scale = 2f * radius / Math.min(bitmap.getWidth(), bitmap.getHeight());
            float w = bitmap.getWidth() * scale, h = bitmap.getHeight() * scale;
            target.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
            canvas.drawBitmap(bitmap, null, target, paint);
            canvas.restoreToCount(save);
        } else {
            paint.setColor(0xff19232a);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(radius * .9f);
            String name = fighter.name;
            String letter = name.isEmpty() ? "?" : name.substring(0, Character.charCount(name.codePointAt(0)));
            canvas.drawText(letter, cx, cy - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
