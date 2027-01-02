package org.telegram.ui.Components;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.Cells.ChatMessageCell;

/** Visual-only drag feedback drawn over the existing album, never a new message row. */
public final class OriGramAlbumDragOverlay extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final RectF source, target = new RectF(), floating = new RectF();
    private final OriGramGestureFollow followX, followY;
    private final Bitmap thumbnail;
    private final int accent;
    private final float grabX, grabY;

    public static RectF bounds(ChatMessageCell cell) {
        final MessageObject msg = cell.getMessageObject();
        final ImageReceiver image = cell.getPhotoImage();
        RectF r;
        if (msg != null && (msg.isPhoto() || msg.isVideo()) && image != null
                && image.getImageWidth() > 0 && image.getImageHeight() > 0) {
            r = new RectF(image.getImageX(), image.getImageY(),
                    image.getImageX() + image.getImageWidth(), image.getImageY() + image.getImageHeight());
        } else {
            r = new RectF(cell.getBackgroundDrawableLeft(), cell.getBackgroundDrawableTop(),
                    cell.getBackgroundDrawableRight(), cell.getBackgroundDrawableBottom());
        }
        if (r.isEmpty()) return r;
        if (!r.intersect(0, 0, cell.getWidth(), cell.getHeight())) return new RectF();
        r.offset(cell.getX(), cell.getY());
        return r;
    }

    private static Bitmap capture(ChatMessageCell cell, RectF bounds) {
        final MessageObject msg = cell.getMessageObject();
        // Never capture media which might be covered by a spoiler or other sensitive overlay.
        if (msg == null || msg.hasMediaSpoilers() || msg.isHiddenSensitive()) return null;
        final float scale = Math.min(1f, 256f / Math.max(bounds.width(), bounds.height()));
        Bitmap bitmap = null;
        try {
            bitmap = Bitmap.createBitmap(Math.max(1, Math.round(bounds.width() * scale)),
                    Math.max(1, Math.round(bounds.height() * scale)), Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(bitmap);
            canvas.scale(scale, scale);
            canvas.translate(cell.getX() - bounds.left, cell.getY() - bounds.top);
            cell.draw(canvas);
            return bitmap;
        } catch (RuntimeException e) {
            if (bitmap != null) bitmap.recycle();
            return null;
        }
    }

    public OriGramAlbumDragOverlay(ChatMessageCell cell, RectF source, float x, float y, int accent) {
        this.source = new RectF(source);
        this.accent = accent;
        grabX = x - source.left;
        grabY = y - source.top;
        thumbnail = capture(cell, source);
        followX = new OriGramGestureFollow(x, .5f, value -> invalidateSelf());
        followY = new OriGramGestureFollow(y, .5f, value -> invalidateSelf());
    }

    public void move(float x, float y, RectF next) {
        followX.setTarget(x);
        followY.setTarget(y);
        if (next == null) target.setEmpty();
        else target.set(next);
        invalidateSelf();
    }

    @Override public void draw(Canvas canvas) {
        final float radius = AndroidUtilities.dp(12);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((accent & 0x00ffffff) | 0x38000000);
        canvas.drawRoundRect(source, radius, radius, paint);
        if (!target.isEmpty()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(AndroidUtilities.dp(3));
            paint.setColor(accent);
            canvas.drawRoundRect(target, radius, radius, paint);
        }
        floating.set(source);
        floating.offsetTo(followX.get() - grabX, followY.get() - grabY);
        final int save = canvas.save();
        clip.reset();
        clip.addRoundRect(floating, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff303030);
        canvas.drawRect(floating, paint);
        if (thumbnail != null) {
            paint.setColor(0xffffffff);
            canvas.drawBitmap(thumbnail, null, floating, paint);
        }
        canvas.restoreToCount(save);

    }

    public void release() {
        followX.stop();
        followY.stop();
        // The last recorded hardware frame may still reference the bitmap; let GC own it.
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
