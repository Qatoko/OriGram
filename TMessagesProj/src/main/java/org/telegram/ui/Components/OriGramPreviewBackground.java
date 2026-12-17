package org.telegram.ui.Components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.animation.TimeInterpolator;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.function.Consumer;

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
    private View previewHost, preview;
    private Runnable backDestination;

    void bindPreview(View host, View preview) {
        this.previewHost = host;
        this.preview = preview;
    }

    View getPreviewHost() { return previewHost; }
    View getPreview() { return preview; }

    void commitBack() {
        Runnable restore = backDestination;
        backDestination = null;
        backInProgress = false;
        if (restore != null) restore.run();
    }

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

    public void endFade() {
        if (fade != null) fade.end();
    }

    public void animateProgress(long duration, Consumer<Float> frame, Runnable end) {
        animateProgress(duration, CubicBezierInterpolator.EASE_OUT_QUINT, frame, end);
    }

    public void animateProgress(long duration, TimeInterpolator interpolator, Consumer<Float> frame, Runnable end) {
        cancelFade();
        ValueAnimator animator = OriGramPreviewTransition.progressAnimator(0f, 1f, duration);
        animator.setInterpolator(interpolator);
        fade = animator;
        animator.addUpdateListener(a -> frame.accept((Float) a.getAnimatedValue()));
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

    /** Keep the opaque editor cover during Back; restore the list only on commit. */
    public void prepareBack(OriGramSheetMotion.BackMotion motion, Runnable restoreDestination, Runnable onRestored) {
        backInProgress = true;
        backDestination = restoreDestination;
        motion.withRestoredCallback(() -> {
            backDestination = null;
            backInProgress = false;
            onRestored.run();
        });
    }

    public void finish() {
        cancelFade();
        backInProgress = false;
        backDestination = null;
        previewHost = preview = null;
        restore();
        restoreHeader();
    }
}
