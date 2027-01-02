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
    private final RectF source, floating = new RectF();
    private android.animation.ValueAnimator animation;
    private float lift, radius;
    private boolean landing;
    private float fingerX, fingerY;
    private final OriGramGestureFollow followX, followY;
    private final Bitmap thumbnail;
    private final float grabX, grabY;

    public static boolean radial(ChatMessageCell cell) {
        final MessageObject msg = cell.getMessageObject();
        return msg != null && (msg.isMusic() || msg.isDocument() && !cell.drawPhotoImage);
    }

    public static RectF bounds(ChatMessageCell cell) {
        final ImageReceiver image = cell.getPhotoImage();
        RectF r;
        if (radial(cell)) {
            r = new RectF(cell.getRadialProgress().getProgressRect());
        } else if (image != null && image.getImageWidth() > 0 && image.getImageHeight() > 0) {
            r = new RectF(image.getImageX(), image.getImageY(),
                    image.getImageX() + image.getImageWidth(), image.getImageY() + image.getImageHeight());
        } else {
            return new RectF();
        }
        if (!r.intersect(0, 0, cell.getWidth(), cell.getHeight())) return new RectF();
        r.offset(cell.getX(), cell.getY());
        return r;
    }

    private static Bitmap capture(ChatMessageCell cell, RectF bounds) {
        final MessageObject msg = cell.getMessageObject();
        // Never capture media which might be covered by a spoiler or other sensitive overlay.
        if (msg == null || msg.hasMediaSpoilers() || msg.isHiddenSensitive()) return null;
        final float scale = Math.min(1f, 1024f / Math.max(bounds.width(), bounds.height()));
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
        grabX = x - source.left;
        grabY = y - source.top;
        thumbnail = capture(cell, source);
        followX = new OriGramGestureFollow(x, .5f, value -> invalidateSelf());
        followY = new OriGramGestureFollow(y, .5f, value -> invalidateSelf());
        fingerX = x; fingerY = y;
        animation = android.animation.ValueAnimator.ofFloat(0f, 1f);
        animation.setDuration(150);
        animation.setInterpolator(new android.view.animation.DecelerateInterpolator());
        animation.addUpdateListener(a -> { lift = (float) a.getAnimatedValue(); invalidateSelf(); });
        animation.start();
    }

    public void move(float x, float y, RectF next) {
        if (landing) return;
        fingerX = x; fingerY = y;
        followX.setTarget(x);
        followY.setTarget(y);
        invalidateSelf();
    }

    private void updateRect() {
        if (landing) return;
        final float cx = source.centerX() + followX.get() - source.left - grabX;
        final float cy = source.centerY() + followY.get() - source.top - grabY;
        final float scale = 1f - .15f * lift;
        final float w = source.width() * scale / 2f, h = source.height() * scale / 2f;
        floating.set(cx - w, cy - h, cx + w, cy + h);
        radius = AndroidUtilities.dp(8) * lift;
    }

    public boolean hasThumbnail() { return thumbnail != null; }

    public void land(RectF target, Runnable done) {
        updateRect();
        landing = true;
        stopAnimation();
        followX.stop(); followY.stop();
        final RectF from = new RectF(floating), to = new RectF(target == null ? source : target);
        final float startRadius = radius;
        animation = android.animation.ValueAnimator.ofFloat(0f, 1f);
        animation.setDuration(180);
        animation.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
        animation.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            floating.set(AndroidUtilities.lerp(from.left, to.left, t), AndroidUtilities.lerp(from.top, to.top, t),
                    AndroidUtilities.lerp(from.right, to.right, t), AndroidUtilities.lerp(from.bottom, to.bottom, t));
            radius = startRadius * (1f - t);
            invalidateSelf();
        });
        animation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (animation != a) return;
                animation = null;
                done.run();
            }
        });
        animation.start();
    }

    @Override public void draw(Canvas canvas) {
        updateRect();
        if (thumbnail == null) return;
        final int save = canvas.save();
        clip.reset();
        clip.addRoundRect(floating, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setColor(0xffffffff);
        canvas.drawBitmap(thumbnail, null, floating, paint);
        canvas.restoreToCount(save);
    }

    private void stopAnimation() {
        if (animation != null) {
            animation.removeAllListeners();
            animation.removeAllUpdateListeners();
            animation.cancel();
            animation = null;
        }
    }

    public void release() {
        stopAnimation();
        followX.stop();
        followY.stop();
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
