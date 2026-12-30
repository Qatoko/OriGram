package org.telegram.ui.Components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ScrollView;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import java.util.function.BooleanSupplier;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;

/** Shared geometry for fullscreen preview editors, independent of their rendering host. */
public final class OriGramPreviewLayout {
    private OriGramPreviewLayout() {}

    /** Common in-fragment vertical container for a preview and its settings panel. */
    public static class Host extends LinearLayout {
        private final OriGramSheetMotion.HeightMotion previewMotion = new OriGramSheetMotion.HeightMotion();

        public Host(Context context) {
            super(context);
            setOrientation(VERTICAL);
        }

        /** Animate toward the measured natural preview height, preserving the
         * remaining space for the settings panel. Never impose a fixed height. */
        protected final int smoothPreviewHeight(int widthSpec, int cap, int naturalHeight) {
            return previewMotion.measure(this, widthSpec,
                    MeasureSpec.makeMeasureSpec(Math.max(0, cap), MeasureSpec.AT_MOST),
                    Math.max(0, Math.min(cap, naturalHeight)));
        }

        @Override protected void onDetachedFromWindow() {
            previewMotion.reset();
            super.onDetachedFromWindow();
        }
    }

    /** For editors whose preview itself is a wrap-content vertical layout.
     * Its real measured height drives the weighted settings panel below. */
    public static final class AnimatedPreviewArea extends LinearLayout {
        private final OriGramSheetMotion.HeightMotion motion = new OriGramSheetMotion.HeightMotion();

        public AnimatedPreviewArea(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setClipChildren(true);
            setClipToPadding(true);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (motion != null) {
                setMeasuredDimension(getMeasuredWidth(),
                        motion.measure(this, widthSpec, heightSpec, getMeasuredHeight()));
            }
        }

        @Override protected void onDetachedFromWindow() {
            motion.reset();
            super.onDetachedFromWindow();
        }
    }

    /** Passive overview only: the external settings list owns vertical gestures,
     * while the original sample keeps its taps and horizontal gestures. */
    public static class OverviewViewport extends ScrollView {
        private static final long EDGE_PAUSE_MS = OVERVIEW_EDGE_PAUSE_MS, TOUCH_PAUSE_MS = OVERVIEW_TOUCH_PAUSE_MS;
        private final Runnable resume = this::startAutoScroll;
        private final AccessibilityManager accessibility;
        private ValueAnimator autoScroll;
        private boolean touching, scheduled, towardBottom = true;
        private int lastRange = -1;
        private View lastContent;
        private final Rect visibleRect = new Rect();
        private final BooleanSupplier active;
        private ViewTreeObserver observer;
        private final ViewTreeObserver.OnScrollChangedListener scrollObserver = this::refreshVisibility;
        private final ViewTreeObserver.OnGlobalLayoutListener layoutObserver = this::refreshVisibility;

        public OverviewViewport(Context context, BooleanSupplier active) {
            super(context);
            this.active = active;
            accessibility = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
            setFillViewport(false);
            setVerticalScrollBarEnabled(false);
            setClipChildren(true);
            setClipToPadding(true);
            setVerticalFadingEdgeEnabled(true);
            setFadingEdgeLength(dp(16));
            setOverScrollMode(OVER_SCROLL_NEVER);
            setNestedScrollingEnabled(false);
            setFocusable(false);
            setClickable(false);
        }

        public void roundOverview(float radiusDp) {
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    if (view.getWidth() > 0 && view.getHeight() > 0)
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radiusDp));
                    else outline.setEmpty();
                }
            });
            setClipToOutline(true);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int cap = overviewHeightLimit(this);
            if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED)
                cap = Math.min(cap, MeasureSpec.getSize(heightSpec));
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            setMeasuredDimension(getMeasuredWidthAndState(), Math.min(cap, getMeasuredHeight()));
        }

        @Override public void draw(Canvas canvas) {
            int save = canvas.save();
            canvas.clipRect(getScrollX(), getScrollY(), getScrollX() + getWidth(), getScrollY() + getHeight());
            super.draw(canvas);
            canvas.restoreToCount(save);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) { return false; }
        @Override public boolean onTouchEvent(MotionEvent event) { return false; }

        private void refreshVisibility() {
            if (!eligible()) stopAutoScroll();
            else if (!scheduled && autoScroll == null) schedule(TOUCH_PAUSE_MS);
        }

        private int scrollRange() {
            if (getChildCount() == 0) return 0;
            View child = getChildAt(0);
            int margins = 0;
            if (child.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
                margins = lp.topMargin + lp.bottomMargin;
            }
            return Math.max(0, child.getHeight() + margins
                    - Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom()));
        }

        private boolean eligible() {
            return resume != null && !touching && scrollRange() > 0
                    && overviewMotionAllowed(this, active, accessibility, visibleRect);
        }

        private void stopAutoScroll() {
            if (resume != null) removeCallbacks(resume);
            scheduled = false;
            ValueAnimator previous = autoScroll;
            autoScroll = null;
            if (previous != null) previous.cancel();
        }

        private void schedule(long delay) {
            if (resume == null || scheduled || autoScroll != null || !eligible()) return;
            removeCallbacks(resume);
            scheduled = true;
            postDelayed(resume, delay);
        }

        public void pauseAutoScroll() {
            stopAutoScroll();
            schedule(TOUCH_PAUSE_MS);
        }

        private void startAutoScroll() {
            scheduled = false;
            if (!eligible() || autoScroll != null) return;
            int range = scrollRange();
            int start = Math.max(0, Math.min(range, getScrollY()));
            if (start == 0) towardBottom = true;
            else if (start == range) towardBottom = false;
            int end = towardBottom ? range : 0;
            if (start == end) return;
            ValueAnimator animator = ValueAnimator.ofInt(start, end);
            autoScroll = animator;
            animator.setDuration(Math.max(320L, Math.round(1000f * Math.abs(end - start)
                    / Math.max(1, dp(28)))));
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.addUpdateListener(a -> {
                if (autoScroll != a) return;
                if (!eligible()) {
                    stopAutoScroll();
                    return;
                }
                scrollTo(0, Math.min(scrollRange(), (Integer) a.getAnimatedValue()));
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (autoScroll != animation) return;
                    autoScroll = null;
                    towardBottom = !towardBottom;
                    schedule(EDGE_PAUSE_MS);
                }
            });
            animator.start();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                touching = true;
                stopAutoScroll();
            }
            boolean handled = super.dispatchTouchEvent(event);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_DOWN && !handled) {
                touching = false;
                pauseAutoScroll();
            }
            return handled;
        }

        @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);
            // Includes manual flings, accessibility and restoring a tab's offset.
            if (t != oldt && autoScroll == null && !touching) schedule(TOUCH_PAUSE_MS);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            int range = scrollRange();
            View content = getChildCount() == 0 ? null : getChildAt(0);
            if (range != lastRange || content != lastContent) {
                boolean newContent = content != lastContent;
                lastRange = range;
                lastContent = content;
                if (newContent) towardBottom = true;
                pauseAutoScroll();
            } else if (autoScroll == null && !scheduled) {
                schedule(TOUCH_PAUSE_MS);
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            observer = getViewTreeObserver();
            observer.addOnScrollChangedListener(scrollObserver);
            observer.addOnGlobalLayoutListener(layoutObserver);
            refreshVisibility();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE) stopAutoScroll();
            else schedule(TOUCH_PAUSE_MS);
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE) stopAutoScroll();
            else schedule(TOUCH_PAUSE_MS);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (!focused) {
                touching = false;
                stopAutoScroll();
            } else schedule(TOUCH_PAUSE_MS);
        }

        @Override protected void onDetachedFromWindow() {
            if (observer != null && observer.isAlive()) {
                observer.removeOnScrollChangedListener(scrollObserver);
                observer.removeOnGlobalLayoutListener(layoutObserver);
            }
            observer = null;
            touching = false;
            stopAutoScroll();
            lastRange = -1;
            lastContent = null;
            super.onDetachedFromWindow();
        }
    }

    /** Inset wallpaper inside a settings capsule, not a second fullscreen editor.
     * Clip the whole artwork (including effects drawn after children) on every edge. */
    public static class WallpaperCard extends FrameLayout {
        private final Path clip = new Path();

        public WallpaperCard(Context context) {
            super(context);
            // ViewGroup must not skip draw() and bypass the rounded clip.
            setWillNotDraw(false);
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            clip.rewind();
            float radius = Math.min(dp(12), Math.min(w, h) / 2f);
            clip.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
        }

        @Override public void draw(Canvas canvas) {
            int save = canvas.save();
            canvas.clipPath(clip);
            super.draw(canvas);
            canvas.restoreToCount(save);
        }
    }

    public static LinearLayout.LayoutParams wallpaperCardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(8), dp(4), dp(8), dp(8));
        return params;
    }

    public static final int OVERVIEW_MAX_DP = 252;
    public static final long OVERVIEW_EDGE_PAUSE_MS = 350L, OVERVIEW_TOUCH_PAUSE_MS = 0L;

    private static RecyclerView overviewList(View view) {
        for (ViewParent parent = view.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof RecyclerView) return (RecyclerView) parent;
        }
        return null;
    }

    /** Watch the existing outer list; never install a second gesture listener.
     * Each attached overview receives state changes even when another row was touched. */
    public static final class OverviewListMotion {
        private RecyclerView list;
        private final Runnable changed;
        private final RecyclerView.OnScrollListener listener = new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (list == recyclerView) changed.run();
            }
        };

        public OverviewListMotion(Runnable changed) {
            this.changed = changed;
        }

        public void attach(View view) {
            detach();
            list = overviewList(view);
            if (list != null) list.addOnScrollListener(listener);
        }

        public void detach() {
            if (list != null) list.removeOnScrollListener(listener);
            list = null;
        }
    }

    /** Shared lifecycle and accessibility gate, also used by the drawn menu carousel. */
    public static boolean overviewMotionAllowed(View view, BooleanSupplier active,
                                                AccessibilityManager accessibility, Rect visible) {
        return view.getHeight() > 0 && view.hasWindowFocus() && OriGramPressMotion.canAnimate(view)
                && (active == null || active.getAsBoolean())
                && view.getLocalVisibleRect(visible) && !visible.isEmpty()
                && (accessibility == null || !accessibility.isTouchExplorationEnabled());
    }

    /** Match the existing menu card's body cap, adapting to shorter windows. */
    public static int overviewHeightLimit(View view) {
        int heightDp = view.getResources().getConfiguration().screenHeightDp;
        return heightDp > 0 ? Math.min(dp(OVERVIEW_MAX_DP), Math.max(1, dp(heightDp * .43f)))
                : dp(OVERVIEW_MAX_DP);
    }

    public static final int PREVIEW_SIDE_DP = 12;
    public static final int PREVIEW_TOP_DP = 6;
    public static final int PREVIEW_BOTTOM_DP = 8;
    public static final int CONTENT_BOTTOM_DP = 8;
    public static final int HANDLE_DP = 12;
    public static final int HEADER_DP = 48;
    public static final int TAB_BOTTOM_DP = 6;

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    /** Settings lists may extend past the root for the glass capture. Their
     * overscan is not an additional system inset. */
    public static int topInset(View list, boolean removeHeader) {
        if (list == null) return 0;
        int top = list.getPaddingTop();
        if (list.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            top += ((ViewGroup.MarginLayoutParams) list.getLayoutParams()).topMargin;
        }
        if (removeHeader) top -= ActionBar.getCurrentActionBarHeight();
        return Math.max(0, top);
    }

    /** The caller supplies its existing host inset as fallback for early layout. */
    public static int bottomInset(View view, View fallbackView, int fallback) {
        int bottom = Math.max(0, fallback);
        WindowInsetsCompat insets = view == null ? null : ViewCompat.getRootWindowInsets(view);
        if (insets == null && fallbackView != null) insets = ViewCompat.getRootWindowInsets(fallbackView);
        if (insets != null) {
            bottom = Math.max(bottom, insets.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.displayCutout()).bottom);
            bottom = Math.max(bottom, insets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom);
        }
        return bottom;
    }

    public static int contentBottom(int navigationInset) {
        return Math.max(0, navigationInset) + dp(CONTENT_BOTTOM_DP);
    }

    public static void setBottomPadding(View scroll, int padding) {
        if (scroll != null && scroll.getPaddingBottom() != padding) {
            scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop(), scroll.getPaddingRight(), padding);
        }
    }

    public static int availableHeight(int heightSpec, View host) {
        return Math.max(0, View.MeasureSpec.getSize(heightSpec) - host.getPaddingTop() - host.getPaddingBottom());
    }

    public static int panelChrome(int panelPadding) {
        return dp(HANDLE_DP + HEADER_DP + OriGramPreviewEditor.TAB_HEIGHT + TAB_BOTTOM_DP)
                + Math.max(0, panelPadding);
    }

    public static int previewGap() {
        return dp(PREVIEW_TOP_DP) + dp(PREVIEW_BOTTOM_DP);
    }

    /** Reserve controls first on short windows, then fit the actual preview.
     * The preview may scroll rather than pushing controls under system bars. */
    public static int fitPreview(int available, int desired, int chrome, int minimumBody) {
        return Math.max(0, Math.min(Math.max(0, desired),
                available - Math.max(0, chrome) - Math.max(0, minimumBody) - previewGap()));
    }

    /** A split editor reserves a stable viewport independent of sample content.
     * Short windows reserve room for panel chrome and at least one control first. */
    public static int splitPreviewHeight(int available, int chrome, int minimumBody) {
        return fitPreview(available, Math.round(available * .43f), chrome, minimumBody);
    }

    public static int panelHeight(int available, int previewHeight) {
        return Math.max(0, available - Math.max(0, previewHeight) - previewGap());
    }

    public static int bodyHeight(int available, int previewHeight, int chrome) {
        return Math.max(0, panelHeight(available, previewHeight) - Math.max(0, chrome));
    }

}
