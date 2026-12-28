package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.widget.TextView;

/** Short local value transitions; the real TextView always owns measurement and accessibility. */
public final class OriGramValueText extends TextView {
    private ValueAnimator animator;
    private CharSequence outgoing;
    private float progress = 1f;
    private int direction;
    private StaticLayout outgoingLayout;
    private TextPaint outgoingPaint;
    private int outgoingWidth;

    public OriGramValueText(Context context) {
        super(context);
    }

    public void setValue(CharSequence value, int direction, boolean animate) {
        if (TextUtils.equals(getText(), value)) {
            if (!animate || !OriGramPressMotion.canAnimate(this)) finish();
            return;
        }
        CharSequence previous = getText();
        // A -> B -> A reverses the two existing layers at exactly their
        // current positions and opacity, rather than restarting the fade.
        boolean reverse = animate && outgoing != null && TextUtils.equals(outgoing, value)
                && OriGramPressMotion.canAnimate(this) && getWidth() > 0 && getHeight() > 0;
        float start = reverse ? 1f - progress : 0f;
        int nextDirection = reverse ? -this.direction : Integer.signum(direction);
        // For an unrelated third value keep the dominant visible layer.
        if (!reverse && outgoing != null && progress < .5f) previous = outgoing;
        finish();
        if (!animate || !OriGramPressMotion.canAnimate(this)
                || getWidth() <= 0 || getHeight() <= 0 || TextUtils.isEmpty(previous)
                || TextUtils.equals(previous, value)) {
            setText(value);
            return;
        }
        outgoing = TextUtils.stringOrSpannedString(previous);
        this.direction = nextDirection;
        progress = start;
        setText(value);
        if (start >= 1f) {
            finish();
            return;
        }
        animator = OriGramPreviewTransition.contentAnimator(start, 1f);
        if (reverse) animator.setDuration(Math.max(60L,
                Math.round(OriGramPreviewTransition.CONTENT_DURATION * (1f - start))));
        animator.addUpdateListener(a -> {
            if (animator != a) return;
            progress = (Float) a.getAnimatedValue();
            if (progress >= 1f) {
                outgoing = null;
                outgoingLayout = null;
                outgoingPaint = null;
            }
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (animator == animation) finish();
            }
        });
        animator.start();
    }

    private void finish() {
        ValueAnimator old = animator;
        animator = null;
        if (old != null) old.cancel();
        outgoing = null;
        outgoingLayout = null;
        outgoingPaint = null;
        progress = 1f;
        invalidate();
    }

    @Override protected void onVisibilityChanged(android.view.View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && animator != null) finish();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && animator != null) finish();
    }

    @Override protected void onDetachedFromWindow() {
        finish();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        // Software captures used by the shared tab morph must see the final,
        // clean label, not a local intermediate animation.
        if (outgoing == null || !canvas.isHardwareAccelerated() || getLayout() == null) {
            super.onDraw(canvas);
            return;
        }
        int width = getWidth(), height = getHeight();
        int left = getCompoundPaddingLeft();
        int available = Math.max(1, width - left - getCompoundPaddingRight());
        if (outgoingLayout == null || outgoingWidth != available) {
            outgoingWidth = available;
            outgoingPaint = new TextPaint(getPaint());
            outgoingLayout = StaticLayout.Builder.obtain(outgoing, 0, outgoing.length(), outgoingPaint, available)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(getIncludeFontPadding())
                    .setMaxLines(Math.max(1, getMaxLines()))
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build();
        }
        outgoingPaint.setColor(getCurrentTextColor());
        StaticLayout old = outgoingLayout;
        float travel = org.telegram.messenger.AndroidUtilities.dp(4) * direction;
        int clip = canvas.save();
        canvas.clipRect(0, 0, width, height);
        if (progress < 1f) {
            int layer = canvas.saveLayerAlpha(0, 0, width, height, Math.round(255f * (1f - progress)));
            canvas.translate(left, (height - old.getHeight()) / 2f - travel * progress);
            old.draw(canvas);
            canvas.restoreToCount(layer);
        }
        if (progress > 0f) {
            int layer = canvas.saveLayerAlpha(0, 0, width, height, Math.round(255f * progress));
            canvas.translate(0, travel * (1f - progress));
            super.onDraw(canvas);
            canvas.restoreToCount(layer);
        }
        canvas.restoreToCount(clip);
    }
}
