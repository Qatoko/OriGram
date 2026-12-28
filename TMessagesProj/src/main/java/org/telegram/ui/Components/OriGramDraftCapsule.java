package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Shared appearance of the existing attachment draft slots; no draft data or gestures. */
public final class OriGramDraftCapsule {
    private OriGramDraftCapsule() {}

    public static final int WIDTH_DP = 48, HEIGHT_DP = 28, GAP_DP = 4;

    private static float fraction(float height) {
        return Math.max(0f, Math.min(1f, height / Math.max(1f, dp(HEIGHT_DP))));
    }

    public static float gap(float height) {
        return dp(GAP_DP) * fraction(height);
    }

    public static float halfWidth(float height, float availableWidth) {
        return Math.max(0f, Math.min(dp(WIDTH_DP), availableWidth)) * fraction(height) / 2f;
    }

    public static void drawSurface(Canvas canvas, Paint paint, float x, float y, float height,
                                   float availableWidth, int color, float opacity) {
        float half = halfWidth(height, availableWidth);
        if (half <= .01f || opacity <= 0f) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(Math.round(Color.alpha(color) * Math.max(0f, Math.min(1f, opacity))));
        float radius = Math.min(half, height / 2f);
        canvas.drawRoundRect(x - half, y - height / 2f, x + half, y + height / 2f, radius, radius, paint);
    }

    /** The same icon/count layout is used for joined contours and independent capsules. */
    public static void drawContent(Canvas canvas, Paint paint, Paint.FontMetrics metrics,
                                   Drawable icon, String label, float x, float y, float height) {
        if (height <= .01f) return;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.getFontMetrics(metrics);
        boolean hasLabel = label != null && !label.isEmpty();
        float textHeight = hasLabel ? metrics.descent - metrics.ascent : 0f;
        float iconHeight = icon == null ? 0f : icon.getBounds().height();
        float total = iconHeight + textHeight;
        if (total <= 0f) return;
        float scale = Math.min(1f, Math.min(fraction(height), height * .94f / total));
        int alpha = Math.round(255f * Math.min(1f, height / Math.max(1f, dp(4))));
        int save = canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        float top = -total / 2f;
        if (icon != null) {
            Rect bounds = icon.getBounds();
            int iconSave = canvas.save();
            canvas.translate(-bounds.width() / 2f - bounds.left, top - bounds.top);
            int oldAlpha = icon.getAlpha();
            icon.setAlpha(alpha);
            icon.draw(canvas);
            icon.setAlpha(oldAlpha);
            canvas.restoreToCount(iconSave);
            top += iconHeight;
        }
        if (hasLabel) {
            paint.setAlpha(alpha);
            canvas.drawText(label, 0f, top - metrics.ascent, paint);
        }
        canvas.restoreToCount(save);
    }
}
