package org.telegram.ui.minigames;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import org.telegram.ui.Components.OriGramAvatarShape;

/** A single small, pre-masked portrait per fighter, shared by picker, deck and board. */
final class CvsFighterAvatar {
    private static final int SIZE = 128;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF target = new RectF();

    static Bitmap prepare(Bitmap source, String name, int color, OriGramAvatarShape shape, int radius) {
        Bitmap portrait = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        portrait.setDensity(Bitmap.DENSITY_NONE);
        Canvas canvas = new Canvas(portrait);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Path path = new Path();
        Matrix matrix = new Matrix();
        if (shape != null) {
            // Immutable preview outline, not the wall-clock-driven animation frame.
            shape.copyPath(path);
            matrix.setScale(SIZE, SIZE);
            path.transform(matrix);
        } else {
            float r = SIZE * .5f * Math.max(0, Math.min(28, radius)) / 28f;
            path.addRoundRect(0, 0, SIZE, SIZE, r, r, Path.Direction.CW);
        }
        paint.setColor(color);
        canvas.drawPath(path, paint);
        if (source != null && !source.isRecycled()) {
            float scale = SIZE / (float) Math.min(source.getWidth(), source.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate((SIZE - source.getWidth() * scale) / 2f,
                    (SIZE - source.getHeight() * scale) / 2f);
            BitmapShader shader = new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shader.setLocalMatrix(matrix);
            paint.setShader(shader);
            canvas.drawPath(path, paint);
            paint.setShader(null);
        } else {
            int save = canvas.save();
            canvas.clipPath(path);
            paint.setColor(0xff19232a);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(SIZE * .45f);
            String letter = name.isEmpty() ? "?" : name.substring(0, Character.charCount(name.codePointAt(0)));
            canvas.drawText(letter, SIZE / 2f, SIZE / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            canvas.restoreToCount(save);
        }
        return portrait;
    }

    void draw(Canvas canvas, CvsRoster.Fighter fighter, float cx, float cy, float radius) {
        draw(canvas, fighter, cx, cy, radius, 255);
    }

    void draw(Canvas canvas, CvsRoster.Fighter fighter, float cx, float cy, float radius, int alpha) {
        Bitmap bitmap = fighter.avatar;
        if (bitmap == null || bitmap.isRecycled()) return;
        target.set(cx - radius, cy - radius, cx + radius, cy + radius);
        paint.setAlpha(Math.max(0, Math.min(255, alpha)));
        canvas.drawBitmap(bitmap, null, target, paint);
        paint.setAlpha(255);
    }
}
