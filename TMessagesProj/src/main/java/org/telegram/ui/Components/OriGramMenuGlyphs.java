package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import androidx.core.graphics.PathParser;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/** Default message-menu outlines share the same 24dp grid and stroke weight. */
public final class OriGramMenuGlyphs {
    private OriGramMenuGlyphs() {}

    public static Drawable chevron() {
        return new Glyph("M9,5 L16,12 L9,19", 18, 2.4f);
    }

    public static Drawable create(int icon) {
        String path;
        if (icon == R.drawable.menu_reply) path = "M9,6 L3,12 L9,18 M3,12 H14 C18,12 21,14 21,18";
        else if (icon == R.drawable.msg_forward) path = "M15,6 L21,12 L15,18 M21,12 H10 C6,12 3,14 3,18";
        else if (icon == R.drawable.msg_copy) path = "M8,3 H18 Q21,3 21,6 V16 M6,7 H14 Q17,7 17,10 V19 Q17,22 14,22 H6 Q3,22 3,19 V10 Q3,7 6,7 Z";
        else if (icon == R.drawable.msg_pin) path = "M14,3 L21,10 L17,11 L14,14 L14,17 L12,19 L5,12 L7,10 L10,10 L13,7 Z M8.5,15.5 L3,21";
        else if (icon == R.drawable.msg_translate) path = "M3,5 H15 M9,2 V5 M6,8 C7,12 10,15 14,17 M13,5 C12,10 8,14 3,17 M13,21 L17.5,10 L22,21 M15,17 H20";
        else if (icon == R.drawable.msg_edit) path = "M4,16 L16,4 Q18,2 20,4 L21,5 Q23,7 21,9 L9,21 L3,22 Z M14,6 L19,11";
        else if (icon == R.drawable.msg_report) path = "M5,22 V3 M5,4 C9,1 13,7 19,3 V14 C13,18 9,11 5,15";
        else if (icon == R.drawable.msg_delete) path = "M3,6 H21 M9,6 V3 H15 V6 M6,6 L7,19 Q7,21 9,21 H15 Q17,21 17,19 L18,6 M10,10 V17 M14,10 V17";
        else if (icon == R.drawable.msg_link) path = "M10,8 L13,5 Q17,1 21,5 Q24,9 20,13 L17,16 M14,16 L11,19 Q7,23 3,19 Q0,15 4,11 L7,8 M8,16 L16,8";
        else if (icon == R.drawable.outline_saved_24) path = "M7,3 H17 Q19,3 19,5 V21 L12,16 L5,21 V5 Q5,3 7,3 Z";
        else if (icon == R.drawable.ori_logic_volume) path = "M3,9 H7 L12,4 V20 L7,15 H3 Z M15,8 Q19,12 15,16 M18,4 Q26,12 18,20";
        else return null;
        return new Glyph(path, 24, 1.8f);
    }

    private static final class Glyph extends Drawable {
        private final Path path;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;
        Glyph(String data, int size, float stroke) {
            path = PathParser.createPathFromPathData(data);
            this.size = AndroidUtilities.dp(size);
            paint.setColor(0xffffffff);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float scale = Math.min(bounds.width(), bounds.height()) / 24f;
            int save = canvas.save();
            canvas.translate(bounds.exactCenterX() - 12 * scale, bounds.exactCenterY() - 12 * scale);
            canvas.scale(scale, scale);
            canvas.drawPath(path, paint);
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
