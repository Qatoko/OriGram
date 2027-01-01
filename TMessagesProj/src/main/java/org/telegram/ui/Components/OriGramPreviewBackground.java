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
    private OpeningLayout pendingLayout;
    private androidx.core.view.OneShotPreDrawListener pendingClose;
    private int closeGeneration;
    private Runnable pendingStart;
    private View pendingStartHost;
    private Runnable cancelOpeningFrame;
    private View openingAnimationHost;
    private View.OnAttachStateChangeListener openingAnimationAttachment;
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
        return fade != null || pendingLayout != null || pendingClose != null;
    }

    boolean completeOpeningLayout() {
        OpeningLayout layout = pendingLayout;
        if (layout == null) return true;
        if (!layout.host.isAttachedToWindow() || !layout.host.isLaidOut()
                || layout.host.isLayoutRequested() || layout.host.getHeight() <= 0) return false;
        clearPendingLayout();
        layout.ready.run();
        return true;
    }

    /** Own the first-layout callback together with the rest of the transition. */
    void awaitOpeningLayout(View host, Runnable ready) {
        cancelFade();
        pendingLayout = new OpeningLayout(host, ready);
        host.addOnLayoutChangeListener(pendingLayout);
        host.addOnAttachStateChangeListener(pendingLayout);
        // Reopening an already measured host need not wait for a layout that
        // might never happen. The animation still starts on the next frame.
        completeOpeningLayout();
    }

    private final class OpeningLayout implements View.OnLayoutChangeListener, View.OnAttachStateChangeListener {
        final View host;
        final Runnable ready;

        OpeningLayout(View host, Runnable ready) {
            this.host = host;
            this.ready = ready;
        }

        @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                                             int oldLeft, int oldTop, int oldRight, int oldBottom) {
            if (pendingLayout != this || !host.isAttachedToWindow() || host.getHeight() == 0) return;
            clearPendingLayout();
            ready.run();
        }

        @Override public void onViewAttachedToWindow(View view) {}

        @Override public void onViewDetachedFromWindow(View view) {
            if (pendingLayout == this) clearPendingLayout();
        }
    }

    private void clearPendingLayout() {
        OpeningLayout old = pendingLayout;
        pendingLayout = null;
        if (old != null) {
            old.host.removeOnLayoutChangeListener(old);
            old.host.removeOnAttachStateChangeListener(old);
        }
    }

    private void clearPendingStart() {
        if (cancelOpeningFrame != null) {
            cancelOpeningFrame.run();
            cancelOpeningFrame = null;
        }
        if (pendingStart != null && pendingStartHost != null) {
            pendingStartHost.removeCallbacks(pendingStart);
        }
        pendingStart = null;
        pendingStartHost = null;
    }

    private void clearOpeningAttachment() {
        if (openingAnimationHost != null && openingAnimationAttachment != null)
            openingAnimationHost.removeOnAttachStateChangeListener(openingAnimationAttachment);
        openingAnimationHost = null;
        openingAnimationAttachment = null;
    }

    /** Wait a bounded number of traversals for the restored destination.
     * The editor's own background owns this work, not the fragment root. */
    public void awaitClosingLayout(View host, int maxPasses,
                                   java.util.function.BooleanSupplier ready, Runnable start) {
        cancelFade();
        int generation = closeGeneration;
        awaitClosingPass(host, Math.max(1, maxPasses), generation, ready, start);
    }

    private void awaitClosingPass(View host, int remaining, int generation,
                                  java.util.function.BooleanSupplier ready, Runnable start) {
        if (!host.isAttachedToWindow()) {
            start.run();
            return;
        }
        pendingClose = androidx.core.view.OneShotPreDrawListener.add(host, () -> {
            if (closeGeneration != generation) return;
            pendingClose = null;
            boolean destinationReady = ready.getAsBoolean();
            if (closeGeneration != generation) return;
            if (destinationReady || remaining <= 1) start.run();
            else awaitClosingPass(host, remaining - 1, generation, ready, start);
        });
        host.postInvalidateOnAnimation();
    }

    public void cancelFade() {
        closeGeneration++;
        if (pendingClose != null) {
            pendingClose.removeListener();
            pendingClose = null;
        }
        clearPendingLayout();
        clearPendingStart();
        clearOpeningAttachment();
        if (fade != null) {
            ValueAnimator old = fade;
            fade = null;
            old.cancel();
        }
    }

    public void endFade() {
        clearPendingLayout();
        clearPendingStart();
        if (fade != null) fade.end();
    }

    public void animateProgress(long duration, Consumer<Float> frame, Runnable end) {
        animateProgress(duration, CubicBezierInterpolator.EASE_OUT_QUINT, frame, end);
    }

    public void animateProgress(long duration, TimeInterpolator interpolator, Consumer<Float> frame, Runnable end) {
        animateProgress(duration, interpolator, frame, end, null);
    }

    // Let the first layout/draw traversal finish before starting the transition clock.
    // Keep the animator registered even while waiting so Back and dismissal can cancel it.
    void animateOpeningProgress(View host, long duration, Consumer<Float> frame, Runnable end) {
        animateProgress(duration, CubicBezierInterpolator.EASE_OUT_QUINT, frame, end, host);
    }

    private void animateProgress(long duration, TimeInterpolator interpolator, Consumer<Float> frame, Runnable end, View openingHost) {
        cancelFade();
        ValueAnimator animator = OriGramPreviewTransition.progressAnimator(0f, 1f, duration);
        animator.setInterpolator(interpolator);
        fade = animator;
        animator.addUpdateListener(a -> {
            if (fade == a) frame.accept((Float) a.getAnimatedValue());
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (fade != animator) return;
                fade = null;
                clearOpeningAttachment();
                if (end != null) end.run();
            }
        });
        if (openingHost == null) {
            animator.start();
        } else {
            openingAnimationHost = openingHost;
            openingAnimationAttachment = new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    if (fade == animator) cancelFade();
                }
            };
            openingHost.addOnAttachStateChangeListener(openingAnimationAttachment);
            pendingStartHost = openingHost;
            pendingStart = () -> {
                if (fade != animator) return;
                clearPendingStart();
                if (!openingHost.isAttachedToWindow()) {
                    cancelFade();
                    return;
                }
                animator.start();
            };
            cancelOpeningFrame = OriGramPreviewTransition.afterFirstFrame(openingHost, pendingStart);
        }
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
