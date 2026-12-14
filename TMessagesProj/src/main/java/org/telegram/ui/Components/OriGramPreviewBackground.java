package org.telegram.ui.Components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.function.IntConsumer;

/**
 * Shared background lifecycle for fullscreen settings previews. The host owns
 * the actual preview animation and calls detach only after its cover is opaque.
 * Keep the original list, layout params and scroll anchor, not a second list.
 */
public class OriGramPreviewBackground {
    private final FrameLayout root;
    private final RecyclerListView list;
    private final View header, menu;
    private final int index, headerVisibility, menuVisibility;
    private final ViewGroup.LayoutParams params;
    private Parcelable state;
    private ValueAnimator fade;
    private boolean detached, backInProgress;

    public OriGramPreviewBackground(FrameLayout root, RecyclerListView list, View header, View menu) {
        this.root = root;
        this.list = list;
        this.header = header;
        this.menu = menu;
        index = root.indexOfChild(list);
        params = list.getLayoutParams();
        headerVisibility = header == null ? View.VISIBLE : header.getVisibility();
        menuVisibility = menu == null ? View.VISIBLE : menu.getVisibility();
        list.stopScroll();
    }

    /** For an inline editor, keep the original glass under the editor during fades. */
    public void coverHeader(View editor) {
        if (header != null && editor != null) {
            editor.setTranslationZ(Math.max(0f, header.getZ() - editor.getElevation() + 1f));
        }
        restoreHeader();
    }

    public void hideHeader(View editor) {
        if (header != null) header.setVisibility(View.INVISIBLE);
        if (menu != null) menu.setVisibility(View.GONE);
        if (editor != null) editor.setTranslationZ(0f);
    }

    public void restoreHeader() {
        if (header != null) header.setVisibility(headerVisibility);
        if (menu != null) menu.setVisibility(menuVisibility);
    }

    public boolean isAnimating() {
        return fade != null;
    }

    public void cancelFade() {
        if (fade != null) {
            ValueAnimator old = fade;
            fade = null;
            old.cancel();
        }
    }

    public void animate(int from, int to, long duration, IntConsumer frame, Runnable end) {
        cancelFade();
        ValueAnimator animator = ValueAnimator.ofInt(from, to);
        fade = animator;
        animator.setDuration(duration);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> frame.accept((Integer) a.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (fade != animator) return;
                fade = null;
                if (end != null) end.run();
            }
        });
        animator.start();
    }

    public boolean detach() {
        if (detached || backInProgress || list.getParent() != root) return false;
        list.stopScroll();
        if (list.getLayoutManager() != null) state = list.getLayoutManager().onSaveInstanceState();
        root.removeView(list);
        detached = true;
        return true;
    }

    public boolean restore() {
        if (!detached) return false;
        detached = false;
        if (list.getParent() == null) {
            root.addView(list, Math.min(index, root.getChildCount()), params);
            if (state != null && list.getLayoutManager() != null) {
                list.getLayoutManager().onRestoreInstanceState(state);
            }
            list.requestLayout();
        }
        state = null;
        return true;
    }

    /** Do not unload the return destination while predictive Back can expose it. */
    public void prepareBack(OriGramSheetMotion.BackMotion motion, Runnable restoreDestination, Runnable onRestored) {
        backInProgress = true;
        restoreDestination.run();
        motion.withRestoredCallback(() -> {
            backInProgress = false;
            onRestored.run();
        });
    }

    public void finish() {
        cancelFade();
        backInProgress = false;
        restore();
        restoreHeader();
    }
}
