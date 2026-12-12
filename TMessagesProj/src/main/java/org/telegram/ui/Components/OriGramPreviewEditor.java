package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;

/** Shared visual contract for OriGram editors with a live preview.
 * Hosts own their data, preview renderer and sheet lifecycle. */
public final class OriGramPreviewEditor {
    private OriGramPreviewEditor() {}
    public static final int TAB_HEIGHT = 42, TAB_RADIUS = 22, ICON_SIZE = 24;
    private static int dp(float v) { return AndroidUtilities.dp(v); }

    public static GradientDrawable tabSurface(int color) {
        GradientDrawable surface = new GradientDrawable();
        surface.setCornerRadius(dp(TAB_RADIUS));
        surface.setColor(color);
        return surface;
    }

    public static void drawTabDividers(Canvas canvas, ViewGroup row, Paint paint, int color) {
        paint.setColor(color);
        paint.setAlpha(42);
        for (int i = 1; i < row.getChildCount(); i++) {
            float x = (row.getChildAt(i - 1).getRight() + row.getChildAt(i).getLeft()) * .5f;
            canvas.drawRoundRect(x - dp(.5f), row.getHeight() / 2f - dp(10),
                    x + dp(.5f), row.getHeight() / 2f + dp(10), dp(1), dp(1), paint);
        }
    }

    public static ValueAnimator selectionAnimator(ValueAnimator previous, ValueAnimator.AnimatorUpdateListener update) {
        if (previous != null) previous.cancel();
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(240);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(update);
        return animator;
    }

    public static void spring(View view, long duration) {
        view.animate().cancel();
        view.animate().translationY(0f).alpha(1f).setDuration(duration)
                .setInterpolator(new OvershootInterpolator(.9f)).start();
    }

    public static void leave(View view, int distance, Runnable end) {
        view.animate().cancel();
        view.animate().translationY(dp(distance)).alpha(0f).setDuration(115)
                .setInterpolator(CubicBezierInterpolator.DEFAULT).withEndAction(end).start();
    }

    public static void enter(View view) {
        view.setTranslationY(dp(26));
        view.setAlpha(0f);
        spring(view, 320);
    }

    public static final class TitleMotion {
        private CharSequence target;
        private int size, generation;

        public void show(TextView view, CharSequence next, int nextSize) {
            if (TextUtils.equals(target, next) && size == nextSize) return;
            boolean first = target == null || !view.isAttachedToWindow();
            target = next;
            size = nextSize;
            int request = ++generation;
            view.animate().cancel();
            if (first) {
                view.setText(next);
                view.setTextSize(nextSize);
                view.setAlpha(1f);
                view.setTranslationY(0f);
            } else if (TextUtils.equals(view.getText(), next)) {
                view.setTextSize(nextSize);
                spring(view, 260);
            } else {
                leave(view, 12, () -> {
                    if (generation != request || !view.isAttachedToWindow()) return;
                    view.setText(next);
                    view.setTextSize(nextSize);
                    view.setTranslationY(dp(12));
                    view.setAlpha(0f);
                    spring(view, 280);
                });
            }
        }

        public void cancel(TextView view) {
            generation++;
            target = null;
            view.animate().cancel();
            view.setAlpha(1f);
            view.setTranslationY(0f);
        }
    }
}
