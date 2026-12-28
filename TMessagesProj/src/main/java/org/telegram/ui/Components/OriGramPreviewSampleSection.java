package org.telegram.ui.Components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.widget.LinearLayout;

import androidx.core.view.OneShotPreDrawListener;

/** A small live preview section: keep its previous artwork only during a local change. */
public final class OriGramPreviewSampleSection extends LinearLayout {
    private static final long DEFAULT_PIXEL_LIMIT = 400_000L;
    private final long pixelLimit;
    private final boolean centerOldFrame;
    private static final long DURATION = 180L;
    private final Paint framePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect visible = new Rect();
    private final Rect destination = new Rect();
    private Bitmap previousFrame;
    private ValueAnimator animator;
    private OneShotPreDrawListener pending;
    private float oldAlpha;

    public OriGramPreviewSampleSection(Context context) {
        this(context, DEFAULT_PIXEL_LIMIT, true);
    }

    public OriGramPreviewSampleSection(Context context, long pixelLimit, boolean centerOldFrame) {
        super(context);
        this.pixelLimit = pixelLimit;
        this.centerOldFrame = centerOldFrame;
    }

    /** Call just before replacing the native content. A burst shares its first frame. */
    public void beginContentChange() {
        if (!OriGramPressMotion.canAnimate(this)) {
            finishContentChange();
            return;
        }
        if (previousFrame != null || getWidth() <= 0 || getHeight() <= 0
                || getAlpha() == 0f || !getLocalVisibleRect(visible) || visible.isEmpty()
                || (long) getWidth() * getHeight() > pixelLimit) return;
        Bitmap frame = null;
        try {
            frame = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            super.draw(new Canvas(frame));
        } catch (RuntimeException | OutOfMemoryError ignored) {
            // Software capture is optional. The real sample stays usable.
            if (frame != null) frame.recycle();
            return;
        }
        previousFrame = frame;
        oldAlpha = 1f;
        pending = OneShotPreDrawListener.add(this, () -> {
            pending = null;
            if (previousFrame == null || !OriGramPressMotion.canAnimate(this)
                    || previousFrame.getWidth() != getWidth()) {
                finishContentChange();
                return;
            }
            ValueAnimator fade = OriGramPreviewTransition.progressAnimator(1f, 0f, DURATION);
            animator = fade;
            fade.addUpdateListener(a -> {
                if (animator != a) return;
                oldAlpha = (Float) a.getAnimatedValue();
                invalidate();
            });
            fade.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (animator == animation) finishContentChange();
                }
            });
            fade.start();
        });
        invalidate();
    }

    public void finishContentChange() {
        if (pending == null && animator == null && previousFrame == null) return;
        if (pending != null) {
            pending.removeListener();
            pending = null;
        }
        ValueAnimator old = animator;
        animator = null;
        if (old != null) old.cancel();
        // An earlier hardware frame may still use the bitmap. Drop our reference.
        previousFrame = null;
        oldAlpha = 0f;
        invalidate();
    }

    @Override public void draw(Canvas canvas) {
        if (previousFrame != null && previousFrame.getWidth() != getWidth()) finishContentChange();
        super.draw(canvas);
        if (!canvas.isHardwareAccelerated() || previousFrame == null || oldAlpha <= 0f) return;
        // A font may change the section height. Preserve the old glyph scale,
        // centering it in the new block rather than stretching its pixels.
        int top = centerOldFrame ? (getHeight() - previousFrame.getHeight()) / 2 : 0;
        destination.set(0, top, getWidth(), top + previousFrame.getHeight());
        int save = canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        framePaint.setAlpha(Math.round(oldAlpha * 255f));
        canvas.drawBitmap(previousFrame, null, destination, framePaint);
        canvas.restoreToCount(save);
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE) finishContentChange();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) finishContentChange();
    }

    @Override protected void onDetachedFromWindow() {
        finishContentChange();
        super.onDetachedFromWindow();
    }
}
