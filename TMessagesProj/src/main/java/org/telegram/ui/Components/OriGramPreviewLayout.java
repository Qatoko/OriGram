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
import org.telegram.ui.ActionBar.Theme;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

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

    /** Existing preview/panel contract for one-page editors. Only the sample,
     * controls and their reset behavior belong to the individual editor. */
    public static class SinglePage extends Host {
        public final OriGramPreviewEditor.Panel panel;
        public final OriGramPreviewSampleSection preview;
        public final android.graphics.drawable.ColorDrawable cover;
        public final OriGramPreviewEditor.ResetButton resetButton;
        protected final OriGramPreviewEditor.ResetMenu resetMenu = new OriGramPreviewEditor.ResetMenu();
        protected OriGramSheetMotion.AnimatedScrollView scroll;
        private ViewGroup controlsViewport;
        private final boolean split;
        public boolean closing;
        private Runnable onDispose, onEditorResume, onEditorPause;
        private boolean editorResumed;
        private final java.util.WeakHashMap<View, Runnable> resetTargets = new java.util.WeakHashMap<>();
        private boolean resetMode, resetTouch, resetMoved;
        private float resetX, resetY;
        private View resetTarget;
        private final Rect resetBounds = new Rect();
        private final int[] resetLocation = new int[2];
        private final OriGramPreviewEditor.TitleView pageTitle;
        private final CharSequence normalTitle;

        public SinglePage(Context context, Theme.ResourcesProvider provider, CharSequence label,
                          Runnable close, boolean split) {
            super(context);
            this.split = split;
            cover = new android.graphics.drawable.ColorDrawable(Theme.getColor(Theme.key_windowBackgroundGray, provider));
            setBackground(cover);
            setClickable(true);
            preview = new OriGramPreviewSampleSection(context, 1_500_000L, false);
            preview.setOrientation(VERTICAL);
            preview.setBackground(Theme.createRoundRectDrawable(dp(16), Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
            preview.setClipToOutline(true);
            addView(preview, LayoutHelper.createLinear(-1, -2, PREVIEW_SIDE_DP, PREVIEW_TOP_DP, PREVIEW_SIDE_DP, PREVIEW_BOTTOM_DP));
            panel = new OriGramPreviewEditor.Panel(context, close, () -> closing);
            android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
            float corner = dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
            surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
            surface.setColor(OriGramSettingsCapsules.controlSurfaceColor(provider));
            panel.setBackground(surface);
            addView(panel, new LayoutParams(-1, 0, 1f));
            View handle = new View(context) {
                private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    OriGramSheetMotion.drawPanelHandle(canvas, paint, panel, getWidth() / 2f, dp(5),
                            Theme.getColor(Theme.key_dialogTextGray2, provider), Theme.getColor(Theme.key_featuredStickers_addButton, provider));
                }
            };
            handle.setContentDescription(LocaleController.getString(R.string.Close));
            handle.setOnClickListener(v -> close.run());
            panel.addView(handle, LayoutHelper.createLinear(-1, HANDLE_DP));
            FrameLayout header = new FrameLayout(context);
            normalTitle = label;
            OriGramPreviewEditor.TitleView title = pageTitle = new OriGramPreviewEditor.TitleView(context);
            title.setGravity(android.view.Gravity.CENTER);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
            title.setText(label);
            header.addView(title, LayoutHelper.createFrame(-1, 48, android.view.Gravity.CENTER, 52, 0, 52, 0));
            resetButton = new OriGramPreviewEditor.ResetButton(context, provider);
            header.addView(resetButton, LayoutHelper.createFrame(48, 48, android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL));
            panel.addView(header, new LayoutParams(-1, dp(HEADER_DP)));
        }

        public void setSample(View sample) {
            preview.removeAllViews();
            preview.addView(sample, new LayoutParams(-1, split ? -1 : -2));
        }

        public void setControls(View controls) {
            setControls(controls, new OriGramSheetMotion.AnimatedScrollView(getContext()));
        }

        protected void setControls(View controls, OriGramSheetMotion.AnimatedScrollView viewport) {
            scroll = viewport;
            scroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
            setScrollableControls(scroll);
        }

        /** Reuse the same panel for editors whose existing controls are a native recycler. */
        public void setScrollableControls(ViewGroup viewport) {
            if (controlsViewport != null) throw new IllegalStateException("Controls already installed");
            controlsViewport = viewport;
            viewport.setVerticalScrollBarEnabled(false);
            viewport.setClipToPadding(false);
            panel.addView(viewport, new LayoutParams(-1, 0, 1f));
        }

        public void registerReset(View control, Runnable action) {
            if (control != null && action != null) resetTargets.put(control, action);
        }

        public void setResetAction(Theme.ResourcesProvider provider, Runnable reset) {
            resetButton.setOnClickListener(v -> {
                if (resetMode) {
                    setResetMode(false);
                    return;
                }
                if (!(getParent() instanceof FrameLayout)) return;
                resetMenu.show((FrameLayout) getParent(), resetButton, provider,
                        new String[]{"effects_reset_tab", "effects_reset_one"}, index -> {
                            if (index == 0) reset.run();
                            else setResetMode(true);
                        });
            });
        }

        private void setResetMode(boolean value) {
            resetMode = value;
            resetTarget = null;
            resetButton.setActive(value);
            pageTitle.setText(value ? org.telegram.messenger.OriGramSettingsStrings.ogText("effects_reset_hint") : normalTitle);
            pageTitle.setTextSize(value ? 15 : 20);
        }

        private boolean hitResetView(View view, float x, float y) {
            if (view == null || !view.isShown() || !view.isAttachedToWindow()
                    || !view.getLocalVisibleRect(resetBounds)) return false;
            view.getLocationOnScreen(resetLocation);
            resetBounds.offset(resetLocation[0], resetLocation[1]);
            return resetBounds.contains((int) x, (int) y);
        }

        private View findResetTarget(float x, float y) {
            for (View target : resetTargets.keySet()) {
                if (hitResetView(target, x, y)) return target;
            }
            return null;
        }

        // Send the gesture directly to the existing scrolling surface, not
        // its child controls: neither toggles nor long presses execute in reset mode.
        private void dispatchResetScroll(MotionEvent event, boolean cancel) {
            if (controlsViewport == null) return;
            MotionEvent local = MotionEvent.obtain(event);
            controlsViewport.getLocationOnScreen(resetLocation);
            local.offsetLocation(event.getRawX() - event.getX() - resetLocation[0],
                    event.getRawY() - event.getY() - resetLocation[1]);
            if (cancel) local.setAction(MotionEvent.ACTION_CANCEL);
            controlsViewport.onTouchEvent(local);
            local.recycle();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                resetTouch = resetMode && hitResetView(controlsViewport, event.getRawX(), event.getRawY());
                if (resetTouch) {
                    resetX = event.getRawX();
                    resetY = event.getRawY();
                    resetMoved = false;
                    resetTarget = findResetTarget(resetX, resetY);
                }
            }
            if (!resetTouch) return super.dispatchTouchEvent(event);
            if (action == MotionEvent.ACTION_MOVE && Math.hypot(event.getRawX() - resetX, event.getRawY() - resetY)
                    > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) resetMoved = true;
            if (action == MotionEvent.ACTION_POINTER_DOWN) resetMoved = true;
            if (action == MotionEvent.ACTION_UP) {
                View target = resetTarget;
                Runnable reset = target == null ? null : resetTargets.get(target);
                boolean apply = resetMode && !resetMoved && reset != null
                        && target == findResetTarget(event.getRawX(), event.getRawY());
                dispatchResetScroll(event, !resetMoved);
                resetTouch = false;
                resetTarget = null;
                if (apply) {
                    setResetMode(false);
                    reset.run();
                }
            } else {
                dispatchResetScroll(event, false);
                if (action == MotionEvent.ACTION_CANCEL) {
                    resetTouch = false;
                    resetTarget = null;
                }
            }
            return true;
        }

        public void setOnDispose(Runnable action) { onDispose = action; }

        public void setLifecycleActions(Runnable resume, Runnable pause) {
            onEditorResume = resume;
            onEditorPause = pause;
        }

        public void resumeEditor() {
            if (editorResumed || closing) return;
            editorResumed = true;
            if (onEditorResume != null) onEditorResume.run();
        }

        public void pauseEditor() {
            if (!editorResumed) return;
            editorResumed = false;
            if (onEditorPause != null) onEditorPause.run();
        }

        public void updateInsets(int top, int bottom) {
            setPadding(0, Math.max(0, top), 0, 0);
            setBottomPadding(controlsViewport, contentBottom(bottom));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int available = availableHeight(heightSpec, this);
            int chrome = dp(HANDLE_DP + HEADER_DP);
            int minBody = (controlsViewport == null ? 0 : controlsViewport.getPaddingBottom()) + dp(48);
            int cap = fitPreview(available, available, chrome, minBody);
            int natural = splitPreviewHeight(available, chrome, minBody);
            if (!split && preview.getChildCount() != 0) {
                int width = Math.max(0, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight() - dp(2 * PREVIEW_SIDE_DP));
                View sample = preview.getChildAt(0);
                sample.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                natural = sample.getMeasuredHeight();
            }
            int height = smoothPreviewHeight(widthSpec, cap, natural);
            if (preview.getLayoutParams().height != height) {
                preview.getLayoutParams().height = height;
                preview.forceLayout();
                panel.forceLayout();
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        public boolean handleBack(boolean invoked) {
            if (resetMenu.isOpen()) {
                if (invoked) resetMenu.close(true);
                return true;
            }
            if (resetMode) {
                if (invoked) setResetMode(false);
                return true;
            }
            return false;
        }

        public void dispose() {
            pauseEditor();
            onEditorResume = onEditorPause = null;
            resetMenu.dispose();
            resetTargets.clear();
            resetTarget = null;
            if (onDispose != null) {
                Runnable callback = onDispose;
                onDispose = null;
                callback.run();
            }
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
        // One reusable alpha mask, applied only inside the scrolling viewport.
        private final android.graphics.Paint edgeMask = new android.graphics.Paint();
        private final android.graphics.Matrix edgeMatrix = new android.graphics.Matrix();
        private final android.graphics.LinearGradient edgeGradient = new android.graphics.LinearGradient(
                0, 0, 0, 1, new int[]{0x00000000, 0x00000000, 0xffffffff},
                new float[]{0f, .14f, 1f}, android.graphics.Shader.TileMode.CLAMP);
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
            // Native fading edges can leave a visible rim of an opaque nested
            // sample. Mask the complete rendered viewport instead.
            setVerticalFadingEdgeEnabled(false);
            edgeMask.setShader(edgeGradient);
            edgeMask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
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
            final int mode = MeasureSpec.getMode(heightSpec);
            final int available = mode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : MeasureSpec.getSize(heightSpec);
            final int cap = Math.min(overviewHeightLimit(this), available);
            final int relaxedCap = Math.min(available, Math.max(cap, overviewFitHeightLimit(this)));
            // A sample slightly taller than the usual cap is better shown in full.
            // Measure once at the relaxed limit; only genuinely tall content needs
            // the compact scrolling viewport.
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(relaxedCap, MeasureSpec.AT_MOST));
            int naturalHeight = getPaddingTop() + getPaddingBottom();
            if (getChildCount() != 0) {
                View child = getChildAt(0);
                naturalHeight += child.getMeasuredHeight();
                if (child.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
                    naturalHeight += lp.topMargin + lp.bottomMargin;
                }
            }
            if (naturalHeight > relaxedCap && relaxedCap > cap) {
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        }

        @Override public void draw(Canvas canvas) {
            final int x = getScrollX(), y = getScrollY(), w = getWidth(), h = getHeight();
            int save = canvas.save();
            canvas.clipRect(x, y, x + w, y + h);
            int range = scrollRange();
            int feather = Math.min(dp(24), h / 3);
            boolean top = y > 0, bottom = y < range;
            if (range <= 0 || feather <= 0 || w <= 0 || !top && !bottom) {
                super.draw(canvas);
            } else {
                // Work in the same scrolled coordinates as the child draw.
                // Mask images, separators and opaque child backgrounds together.
                int layer = canvas.saveLayer(x, y, x + w, y + h, null);
                super.draw(canvas);
                if (top) maskEdge(canvas, x, y, w, feather, Math.min(1f, y / (float) Math.max(1, dp(4))));
                if (bottom) maskEdge(canvas, x, y + h, w, -feather,
                        Math.min(1f, (range - y) / (float) Math.max(1, dp(4))));
                canvas.restoreToCount(layer);
            }
            canvas.restoreToCount(save);
        }

        private void maskEdge(Canvas canvas, int x, int y, int width, int height, float strength) {
            // DST_IN must preserve pixels outside this strip. A normalized
            // shader avoids allocating gradients while the sample auto-scrolls.
            int save = canvas.save();
            canvas.translate(x, y);
            canvas.scale(width, height);
            canvas.clipRect(0, 0, 1, 1);
            // At a scroll endpoint the mask disappears continuously.
            if (strength >= 1f) {
                canvas.drawRect(0, 0, 1, 1, edgeMask);
            } else {
                edgeMatrix.setScale(1f, Math.max(.001f, strength));
                edgeGradient.setLocalMatrix(edgeMatrix);
                canvas.drawRect(0, 0, 1, 1, edgeMask);
                edgeGradient.setLocalMatrix(null);
            }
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
                if (newContent || range == 0) towardBottom = true;
                if (range == 0) {
                    stopAutoScroll();
                    if (getScrollY() != 0) scrollTo(0, 0);
                } else {
                    pauseAutoScroll();
                }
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
    private static final int OVERVIEW_FIT_EXTRA_DP = 64;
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

    /** Extra room for nearly fitting samples, bounded by the current window. */
    private static int overviewFitHeightLimit(View view) {
        int base = overviewHeightLimit(view);
        int heightDp = view.getResources().getConfiguration().screenHeightDp;
        int windowLimit = heightDp > 0 ? dp(heightDp * .55f) : base + dp(OVERVIEW_FIT_EXTRA_DP);
        return Math.max(base, Math.min(base + dp(OVERVIEW_FIT_EXTRA_DP), windowLimit));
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
