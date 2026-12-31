package org.telegram.ui.Components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;

/** A text-only transition shared by the two representations of the chat-list title. */
public final class OriGramTitleTransition {
    private Layout previous;
    private ValueAnimator animator;
    private float progress = 1f;
    private boolean centered;

    public void start(View view, Layout oldLayout, boolean centered) {
        cancel();
        if (oldLayout == null || oldLayout.getLineCount() == 0 || oldLayout.getWidth() <= 0
                || !view.isAttachedToWindow() || !view.isShown() || view.getWidth() == 0
                || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            return;
        }

        // TextView can recycle its Layout after setText; keep an independent layout.
        CharSequence oldText = oldLayout.getText();
        previous = StaticLayout.Builder.obtain(oldText, 0, oldText.length(),
                        new TextPaint(oldLayout.getPaint()), oldLayout.getWidth())
                .setAlignment(oldLayout.getAlignment())
                .setIncludePad(false)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();
        this.centered = centered;
        progress = 0f;
        final ValueAnimator next = ValueAnimator.ofFloat(0f, 1f);
        animator = next;
        next.setDuration(190);
        next.setInterpolator(CubicBezierInterpolator.DEFAULT);
        next.addUpdateListener(animation -> {
            progress = (float) animation.getAnimatedValue();
            view.invalidate();
        });
        next.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animator == next) {
                    animator = null;
                    previous = null;
                    progress = 1f;
                    view.invalidate();
                }
            }
        });
        next.start();
    }

    /** Draw the outgoing text, then prepare the canvas for the normal incoming text draw. */
    public int beginDraw(Canvas canvas, Layout current, float x, float y) {
        if (previous == null || current == null || current.getLineCount() == 0) {
            return -1;
        }
        final float p = progress;
        final float shift = AndroidUtilities.dpf2(5);
        float oldX = x + current.getLineLeft(0) - previous.getLineLeft(0);
        if (centered) {
            oldX += (current.getLineWidth(0) - previous.getLineWidth(0)) / 2f;
        }
        float oldY = y + current.getLineBaseline(0) - previous.getLineBaseline(0);
        int outgoing = canvas.saveLayerAlpha(null, Math.round(255f * (1f - p)));
        canvas.translate(oldX, oldY - shift * p);
        previous.draw(canvas);
        canvas.restoreToCount(outgoing);

        int incoming = canvas.saveLayerAlpha(null, Math.round(255f * p));
        canvas.translate(0, shift * (1f - p));
        return incoming;
    }

    public void endDraw(Canvas canvas, int save) {
        if (save >= 0) canvas.restoreToCount(save);
    }

    public void cancel() {
        if (animator != null) {
            animator.removeAllListeners();
            animator.removeAllUpdateListeners();
            animator.cancel();
            animator = null;
        }
        previous = null;
        progress = 1f;
    }
}
