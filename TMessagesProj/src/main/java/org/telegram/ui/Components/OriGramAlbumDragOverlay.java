package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.Cells.ChatMessageCell;

/** SlopGram-style lift and landing of a single native media surface. */
public final class OriGramAlbumDragOverlay extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private final Path targetPath = new Path();
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF targetBounds = new RectF();
    private final float[] targetRadii = new float[8];

    public void setTarget(ChatMessageCell cell, RectF bounds, int color) {
        targetBounds.setEmpty();
        targetPath.rewind();
        if (cell != null && bounds != null && !bounds.isEmpty()) {
            targetBounds.set(bounds);
            final float stroke = AndroidUtilities.dp(2);
            targetBounds.inset(stroke / 2f, stroke / 2f);
            if (!targetBounds.isEmpty()) {
                targetPaint.setColor(color);
                targetPaint.setStyle(Paint.Style.STROKE);
                targetPaint.setStrokeWidth(stroke);
                if (radial(cell)) {
                    targetPath.addOval(targetBounds, Path.Direction.CW);
                } else {
                    int[] radii = cell.getPhotoImage().getRoundRadius(true);
                    for (int i = 0; i < 4; i++) {
                        targetRadii[i * 2] = targetRadii[i * 2 + 1] = Math.max(0, radii[i] - stroke / 2f);
                    }
                    targetPath.addRoundRect(targetBounds, targetRadii, Path.Direction.CW);
                }
            }
        }
        invalidateSelf();
    }
    private final RectF source, floating = new RectF();
    private final Bitmap thumbnail;
    private final boolean radial;
    private float downX, downY, fingerX, fingerY, lift, radius;
    private ValueAnimator animator;
    private float hostX, hostY;

    public void setHostOffset(float x, float y) {
        hostX = x; hostY = y;
        invalidateSelf();
    }

    public static boolean radial(ChatMessageCell cell) {
        MessageObject msg = cell.getMessageObject();
        return msg != null && (msg.isMusic() || msg.isDocument() && !cell.drawPhotoImage);
    }

    public static RectF bounds(ChatMessageCell cell) {
        RectF r;
        if (radial(cell)) {
            if (cell.getRadialProgress() == null) return new RectF();
            r = new RectF(cell.getRadialProgress().getProgressRect());
        } else {
            ImageReceiver image = cell.getPhotoImage();
            if (image == null || !cell.drawPhotoImage) return new RectF();
            r = new RectF(image.getImageX(), image.getImageY(),
                    image.getImageX() + image.getImageWidth(), image.getImageY() + image.getImageHeight());
        }
        if (r.isEmpty() || !r.intersect(0, 0, cell.getWidth(), cell.getHeight())) return new RectF();
        r.offset(cell.getX(), cell.getY());
        return r;
    }

    public OriGramAlbumDragOverlay(ChatMessageCell cell, RectF source, float x, float y) {
        this.source = new RectF(source);
        radial = radial(cell);
        downX = fingerX = x;
        downY = fingerY = y;
        thumbnail = capture(cell, source);
        position();
    }

    public boolean isValid() { return thumbnail != null; }

    private static Bitmap capture(ChatMessageCell cell, RectF bounds) {
        final MessageObject msg = cell.getMessageObject();
        // Keep sensitive media out of a software snapshot.
        if (msg == null || msg.isHiddenSensitive() || msg.hasMediaSpoilers()) return null;
        final float scale = Math.min(1f, 1024f / Math.max(bounds.width(), bounds.height()));
        Bitmap bitmap = null;
        try {
            bitmap = Bitmap.createBitmap(Math.max(1, Math.round(bounds.width() * scale)),
                    Math.max(1, Math.round(bounds.height() * scale)), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.scale(scale, scale);
            canvas.translate(cell.getX() - bounds.left, cell.getY() - bounds.top);
            cell.draw(canvas);
            return bitmap;
        } catch (RuntimeException e) {
            if (bitmap != null) bitmap.recycle();
            return null;
        }
    }

    public void startLift() {
        stopAnimation();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(150);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> { lift = (float) a.getAnimatedValue(); position(); });
        animator.start();
    }

    public void move(float x, float y) {
        fingerX = x; fingerY = y;
        position();
    }

    private void position() {
        float s = 1f - .15f * lift;
        float cx = source.centerX() + fingerX - downX;
        float cy = source.centerY() + fingerY - downY;
        float w = source.width() * s / 2f, h = source.height() * s / 2f;
        floating.set(cx-w, cy-h, cx+w, cy+h);
        radius = radial ? Math.min(w,h) : AndroidUtilities.dp(8) * lift;
        invalidateSelf();
    }

    public void land(RectF target, Runnable finished) {
        stopAnimation();
        RectF from = new RectF(floating), to = new RectF(target == null ? source : target);
        float startRadius = radius;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(180);
        animator.setInterpolator(new DecelerateInterpolator(1.5f));
        animator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            floating.set(AndroidUtilities.lerp(from.left,to.left,t), AndroidUtilities.lerp(from.top,to.top,t),
                    AndroidUtilities.lerp(from.right,to.right,t), AndroidUtilities.lerp(from.bottom,to.bottom,t));
            radius = radial ? Math.min(floating.width(), floating.height()) / 2f : startRadius * (1f-t);
            invalidateSelf();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (animator != a) return;
                animator = null;
                finished.run();
            }
        });
        animator.start();
    }

    private void stopAnimation() {
        if (animator != null) {
            ValueAnimator old = animator; animator = null;
            old.removeAllListeners(); old.removeAllUpdateListeners(); old.cancel();
        }
    }

    @Override public void draw(Canvas canvas) {
        if (thumbnail == null) return;
        int save = canvas.save();
        canvas.translate(hostX, hostY);
        if (!targetPath.isEmpty()) canvas.drawPath(targetPath, targetPaint);
        clip.reset();
        clip.addRoundRect(floating, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.drawBitmap(thumbnail, null, floating, paint);
        canvas.restoreToCount(save);
    }

    public void release() { stopAnimation(); }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
