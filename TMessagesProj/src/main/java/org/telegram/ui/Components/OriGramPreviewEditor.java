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
    public static final int HEADER_TAB_HEIGHT = 56, TABBED_HEADER_HEIGHT = 64;
    private static int dp(float v) { return AndroidUtilities.dp(v); }

    public static android.widget.LinearLayout standaloneControls(android.widget.ScrollView root, int color) {
        root.setFillViewport(true);
        root.setVerticalScrollBarEnabled(false);
        root.setBackgroundColor(color);
        android.widget.LinearLayout content = new android.widget.LinearLayout(root.getContext());
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(16));
        root.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        return content;
    }

    /** One native glass capture for all floating capsules of a panel.
     * Capture only the body, never the capsules themselves. */
    public static final class FloatingHeaderGlass {
        private final ViewGroup root;
        private final View body;
        private final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider;
        private java.util.function.IntSupplier contentTop = () -> 0;
        private final org.telegram.messenger.utils.GradientProtectionDrawable edge =
                new org.telegram.messenger.utils.GradientProtectionDrawable(androidx.core.view.WindowInsetsCompat.Side.TOP);
        private final org.telegram.utils.glass.GlassEngine engine = new org.telegram.utils.glass.GlassEngine();
        private final org.telegram.utils.glass.BaseFragmentSimpleGlass glass;
        private final java.util.ArrayList<org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable> drawables = new java.util.ArrayList<>();
        private final java.util.ArrayList<View> capsules = new java.util.ArrayList<>();
        private final android.graphics.Path bodyTopClip = new android.graphics.Path();
        private final android.graphics.RectF capsuleBounds = new android.graphics.RectF();

        public FloatingHeaderGlass(ViewGroup root, View body, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            this.root = root;
            this.body = body;
            this.provider = provider;
            glass = new org.telegram.utils.glass.BaseFragmentSimpleGlass(engine,
                    () -> OriGramSettingsCapsules.controlSurfaceColor(provider) | 0xff000000);
            glass.setCaptureContainer(root, null, (canvas, position) -> {
                if (body.getParent() != root || body.getVisibility() != View.VISIBLE) return;
                int save = canvas.save();
                canvas.clipRect(0, contentTop.getAsInt(), root.getWidth(), root.getHeight());
                canvas.translate(body.getLeft() + body.getTranslationX(), body.getTop() + body.getTranslationY());
                body.draw(canvas);
                canvas.restoreToCount(save);
            });
        }

        public void addCapsule(View view, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable drawable = glass.factory.create(view)
                    .setColorProvider(org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl.simpleActionBar(provider))
                    .setRadius(dp(view instanceof TabStrip ? TAB_RADIUS : 20));
            drawables.add(drawable);
            capsules.add(view);
            view.setBackground(drawable);
            view.setClipToOutline(false);
        }

        void addHeader(View header, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            if (header instanceof TabStrip || header.getBackground() instanceof HeaderCapsule) {
                addCapsule(header, provider);
            } else if (header instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) header;
                for (int i = 0; i < group.getChildCount(); i++) addHeader(group.getChildAt(i), provider);
            }
        }

        public void setContentTop(java.util.function.IntSupplier top) { contentTop = top; }

        private boolean resolveCapsuleBounds(View capsule) {
            if (capsule.getWidth() <= 0 || capsule.getHeight() <= 0) return false;
            View view = capsule;
            float x = 0f, y = 0f;
            while (view != root) {
                if (view.getVisibility() != View.VISIBLE || view.getAlpha() <= 0f
                        || !(view.getParent() instanceof View)) return false;
                View parent = (View) view.getParent();
                x += view.getX() - parent.getScrollX();
                y += view.getY() - parent.getScrollY();
                view = parent;
            }
            capsuleBounds.set(x, y, x + capsule.getWidth(), y + capsule.getHeight());
            return true;
        }

        /** Top of the actual visible glass, not its padded header container. */
        int capsuleTop(int fallback) {
            int top = Integer.MAX_VALUE;
            for (View capsule : capsules) {
                if (resolveCapsuleBounds(capsule)) top = Math.min(top, (int) Math.floor(capsuleBounds.top));
            }
            return top == Integer.MAX_VALUE ? fallback : Math.max(0, top);
        }

        /** Let the body enter through the rounded top of the first glass row,
         * never through the exposed corner pixels. Below that row's top radius
         * the viewport remains full width, including under subsequent headers. */
        void clipBodyTop(Canvas canvas, int fallback) {
            int top = capsuleTop(fallback);
            float openY = top;
            bodyTopClip.rewind();
            for (View capsule : capsules) {
                if (!resolveCapsuleBounds(capsule) || capsuleBounds.top > top + 1f) continue;
                float radius = Math.min(dp(capsule instanceof TabStrip ? TAB_RADIUS : 20),
                        Math.min(capsuleBounds.width(), capsuleBounds.height()) / 2f);
                bodyTopClip.addRoundRect(capsuleBounds, radius, radius, android.graphics.Path.Direction.CW);
                openY = Math.max(openY, capsuleBounds.top + radius);
            }
            bodyTopClip.addRect(0, Math.min(root.getHeight(), openY), root.getWidth(), root.getHeight(),
                    android.graphics.Path.Direction.CW);
            canvas.clipPath(bodyTopClip);
            canvas.clipRect(0, top, root.getWidth(), root.getHeight());
        }

        /** Native Telegram protection only on the content side of the header edge. */
        public void drawContentEdge(Canvas canvas, View scroll, int top) {
            if (top < 0 || top >= root.getHeight() || root.getWidth() == 0) return;
            if (scroll != null && scroll.isShown() && !scroll.canScrollVertically(-1)) return;
            float progress = scroll instanceof android.widget.ScrollView && scroll.isShown()
                    ? Math.min(1f, Math.max(0, scroll.getScrollY()) / (float) Math.max(1, dp(8))) : 1f;
            edge.setColor(OriGramSettingsCapsules.controlSurfaceColor(provider) | 0xff000000);
            edge.setAlpha(Math.round(progress * 255));
            edge.setBounds(0, top, root.getWidth(), Math.min(root.getHeight(), top + dp(8)));
            edge.draw(canvas);
        }

        public void attach() { engine.setRoot(root); invalidate(); }
        public void detach() { engine.setRoot(null); }
        public void invalidate() { engine.invalidate(); }
    }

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
        animator.setDuration(OriGramSheetMotion.HEIGHT_DURATION);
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

    /** One glass capsule containing a horizontally scrollable, single-line tab row.
     * When everything fits, the original drag-to-select gesture remains available. */
    public static final class HeaderTabScroll extends android.widget.HorizontalScrollView {
        private final TabStrip strip;
        private final android.graphics.Path clip = new android.graphics.Path();
        private final HeaderSideActions sideActions = new HeaderSideActions(this);

        /** The tab viewport and optional side capsules share a single geometry/visibility clock. */
        public void setSideActions(View left, boolean showLeft, View right, boolean showRight, boolean animate) {
            sideActions.show(left, showLeft, right, showRight, animate);
        }

        public HeaderTabScroll(TabStrip strip, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            super(strip.getContext());
            this.strip = strip;
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setFillViewport(true);
            setHorizontalScrollBarEnabled(false);
            setHorizontalFadingEdgeEnabled(false);
            setOverScrollMode(View.OVER_SCROLL_NEVER);
            setClickable(true);
            strip.setBackground(null);
            strip.setClipToOutline(false);
            strip.setGravity(android.view.Gravity.CENTER_VERTICAL);
            addView(strip, new android.widget.FrameLayout.LayoutParams(-2, -1));
            styleHeaderCapsule(this, provider);
        }

        boolean overflows() {
            return strip.getWidth() > getWidth() - getPaddingLeft() - getPaddingRight();
        }

        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent event) {
            return overflows() && super.onInterceptTouchEvent(event);
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            int save = canvas.save();
            clip.rewind();
            float radius = Math.min(dp(TAB_RADIUS), getHeight() / 2f);
            clip.addRoundRect(getScrollX(), 0, getScrollX() + getWidth(), getHeight(),
                    radius, radius, android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }

        private boolean revealPending;
        public void revealSelected() {
            if (revealPending || sideActions.isRunning()) return;
            revealPending = true;
            post(() -> {
                revealPending = false;
                if (sideActions.isRunning()) return;
                int index = strip.target;
                if (index < 0 || index >= strip.getChildCount()) return;
                View child = strip.getChildAt(index);
                if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) return;
                int left = child.getLeft(), right = child.getRight();
                int start = getScrollX(), width = getWidth();
                if (width <= 0) return;
                int next = left < start || right - left > width ? left
                        : right > start + width ? right - width : start;
                if (next != start) smoothScrollTo(next, 0);
            });
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            revealSelected();
        }

        @Override protected void onDetachedFromWindow() {
            sideActions.finish();
            super.onDetachedFromWindow();
        }
    }

    /** Retargetable side-action motion shared by tabbed preview headers. Both
     * margins and the actual buttons use the same rendered frame progress. */
    private static final class HeaderSideActions {
        private final HeaderTabScroll host;
        private final View[] buttons = new View[2];
        private final boolean[] visible = new boolean[2];
        private final float[] from = new float[2], to = new float[2], current = new float[2];
        private Runnable tick;
        private boolean initialized;

        HeaderSideActions(HeaderTabScroll host) { this.host = host; }

        boolean isRunning() { return tick != null; }

        private int reservedWidth(View button) {
            if (button == null) return 0;
            ViewGroup.LayoutParams lp = button.getLayoutParams();
            int width = lp != null && lp.width > 0 ? lp.width : button.getMeasuredWidth();
            return Math.max(0, width) + dp(6);
        }

        void show(View left, boolean showLeft, View right, boolean showRight, boolean animate) {
            View[] next = {left, right};
            boolean[] wanted = {left != null && showLeft, right != null && showRight};
            boolean same = initialized;
            for (int i = 0; i < 2; i++) {
                if (buttons[i] != next[i] || visible[i] != wanted[i]) same = false;
            }
            if (same) {
                if (!animate && isRunning()) finish();
                return;
            }
            stop();
            for (int i = 0; i < 2; i++) {
                if (buttons[i] != next[i]) {
                    if (buttons[i] != null) finishHeaderButton(buttons[i], false);
                    current[i] = 0f;
                }
                buttons[i] = next[i];
                visible[i] = wanted[i];
                from[i] = current[i];
                to[i] = wanted[i] ? 1f : 0f;
                if (next[i] != null) {
                    next[i].animate().cancel();
                    // A departing button must not receive input while it fades.
                    headerButtonInteraction(next[i], false);
                    if (from[i] > 0f || to[i] > 0f) next[i].setVisibility(View.VISIBLE);
                }
            }
            boolean first = !initialized;
            initialized = true;
            if (first || !animate || !host.isAttachedToWindow() || !host.isLaidOut()
                    || android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
                finish();
                return;
            }
            apply(0f);
            tick = new Runnable() {
                long lastFrame;
                float elapsed;
                @Override public void run() {
                    if (tick != this) return;
                    if (!host.isAttachedToWindow()) {
                        finish();
                        return;
                    }
                    long now = android.os.SystemClock.uptimeMillis();
                    if (lastFrame != 0L) elapsed += Math.min(32L, Math.max(0L, now - lastFrame));
                    lastFrame = now;
                    float t = Math.min(1f, elapsed / HEADER_DURATION);
                    apply(t * t * (3f - 2f * t));
                    if (t >= 1f) finish();
                    else host.postOnAnimation(this);
                }
            };
            host.postOnAnimation(tick);
        }

        private void apply(float progress) {
            if (!(host.getLayoutParams() instanceof android.widget.FrameLayout.LayoutParams)) return;
            android.widget.FrameLayout.LayoutParams lp =
                    (android.widget.FrameLayout.LayoutParams) host.getLayoutParams();
            for (int i = 0; i < 2; i++) {
                current[i] = from[i] + (to[i] - from[i]) * progress;
                View button = buttons[i];
                if (button == null) continue;
                float p = current[i];
                button.setAlpha(p);
                float scale = HEADER_SCALE + (1f - HEADER_SCALE) * p;
                button.setScaleX(scale);
                button.setScaleY(scale);
                // Open the space and move the capsule into it together.
                button.setTranslationX((i == 0 ? -1f : 1f) * reservedWidth(button) * (1f - p));
            }
            int left = Math.round(reservedWidth(buttons[0]) * current[0]);
            int right = Math.round(reservedWidth(buttons[1]) * current[1]);
            if (lp.leftMargin != left || lp.rightMargin != right) {
                lp.leftMargin = left;
                lp.rightMargin = right;
                host.setLayoutParams(lp);
            }
        }

        private void stop() {
            if (tick != null) host.removeCallbacks(tick);
            tick = null;
        }

        void finish() {
            stop();
            if (!initialized) return;
            apply(1f);
            for (int i = 0; i < 2; i++) {
                if (buttons[i] != null) {
                    buttons[i].setTranslationX(0f);
                    finishHeaderButton(buttons[i], visible[i]);
                }
            }
            host.revealSelected();
        }
    }

    /** Keep the existing icon view and its state; the whole icon/text row is the tab. */
    public static android.widget.LinearLayout headerTab(View icon, CharSequence title, Runnable click) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(icon.getContext());
        row.setOrientation(android.widget.LinearLayout.VERTICAL);
        row.setGravity(android.view.Gravity.CENTER);
        row.setPadding(dp(8), 0, dp(8), 0);
        row.setMinimumWidth(dp(56));
        icon.setFocusable(false);
        icon.setClickable(false);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (icon instanceof android.widget.ImageView) icon.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.addView(icon, new android.widget.LinearLayout.LayoutParams(dp(32), dp(32)));
        TextView label = new TextView(icon.getContext());
        label.setText(title);
        label.setTextSize(11);
        label.setSingleLine(true);
        label.setIncludeFontPadding(false);
        label.setGravity(android.view.Gravity.CENTER);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(label, new android.widget.LinearLayout.LayoutParams(-2, dp(16)));
        row.setContentDescription(title);
        row.setFocusable(true);
        row.setOnClickListener(v -> click.run());
        return row;
    }

    public static void setHeaderTabLabel(View icon, CharSequence title, int color) {
        if (!(icon.getParent() instanceof android.widget.LinearLayout)) return;
        android.widget.LinearLayout row = (android.widget.LinearLayout) icon.getParent();
        if (row.getChildCount() != 2 || !(row.getChildAt(1) instanceof TextView)) return;
        TextView label = (TextView) row.getChildAt(1);
        label.setTextColor(color);
        if (!TextUtils.equals(label.getText(), title)) {
            label.setText(title);
            row.setContentDescription(title);
            if (row.getParent() instanceof TabStrip && row.getParent().getParent() instanceof HeaderTabScroll) {
                ((HeaderTabScroll) row.getParent().getParent()).revealSelected();
            }
        }
    }

    // Shared moving selection capsule. The icon/label can still represent separate
    // state (e.g. the weather enabled dot) without painting a second selection.
    public static class TabStrip extends android.widget.LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.function.IntSupplier tint;
        private float position, opacity;
        private float desiredPosition, desiredOpacity, stretch, direction;
        private float opacityFrom, opacityElapsed;
        private static final float OPACITY_DURATION = 240f;

        private void targetOpacity(float value) {
            if (desiredOpacity == value) return;
            opacityFrom = opacity;
            opacityElapsed = 0f;
            desiredOpacity = value;
        }

        private void settleOpacity(float value) {
            opacity = opacityFrom = desiredOpacity = value;
            opacityElapsed = OPACITY_DURATION;
        }
        // Signed compression: negative at the left stop, positive at the right.
        private float desiredCompression, compression;
        private static final float MAX_EDGE_COMPRESSION = .32f;
        private boolean frameScheduled;
        private long lastFrame;
        private final Runnable selectionFrame = this::advanceSelection;
        private int target = -2;
        private java.util.function.IntConsumer commit;
        private float downX, downY;
        private boolean selecting, vertical;

        public void setTabGestures(java.util.function.IntConsumer commit) {
            this.commit = commit;
        }

        // Preserve the old signature for any other caller. Preview is now owned
        // by the strip, so hosts cannot run competing selection animations.
        public void setTabGestures(java.util.function.IntConsumer preview, java.util.function.IntConsumer commit) {
            setTabGestures(commit);
        }

        // Body swipes use the same pursuit and rubber stop as direct strip drags.
        private void previewBodySwipe(int index, float delta) {
            if (index < 0 || index >= getChildCount()) return;
            selecting = true;
            float distance = Math.max(1f, getChildAt(index).getWidth());
            dragTo(center(index) + delta * distance);
        }

        private void finishBodySwipe(int index) {
            selecting = vertical = false;
            select(index, true);
        }

        private float center(int index) {
            View tab = getChildAt(index);
            return (tab.getLeft() + tab.getRight()) * .5f;
        }

        private float positionAt(float x) {
            int count = getChildCount();
            if (count < 2 || x <= center(0)) return 0f;
            for (int i = 0; i < count - 1; i++) {
                float a = center(i), b = center(i + 1);
                if (x <= b) return i + (x - a) / Math.max(1f, b - a);
            }
            return count - 1;
        }

        private void dragTo(float x) {
            // Touch events only move the destination. The rendered capsule
            // approaches it on its own frame clock, even after the finger stops.
            desiredPosition = positionAt(x);
            targetOpacity(1f);
            int last = getChildCount() - 1;
            desiredCompression = 0f;
            if (last > 0) {
                float left = center(0), right = center(last);
                float over = x < left ? x - left : x > right ? x - right : 0f;
                if (over != 0f) {
                    View edge = getChildAt(over < 0f ? 0 : last);
                    float distance = Math.max(dp(12), edge.getWidth() * .5f);
                    // A rubber stop with diminishing response to additional
                    // pressure. A small motion past the center barely deforms it.
                    float push = Math.max(0f, Math.abs(over) - dp(3));
                    desiredCompression = Math.signum(over) * MAX_EDGE_COMPRESSION
                            * (1f - (float) Math.exp(-2f * push / distance));
                }
            }
            scheduleSelection();
        }

        private float centerAt(float value) {
            int count = getChildCount();
            if (count == 0) return 0f;
            int a = Math.max(0, Math.min(count - 1, (int) value));
            int b = Math.min(count - 1, a + 1);
            float t = Math.max(0f, Math.min(1f, value - a));
            return center(a) + (center(b) - center(a)) * t;
        }

        private void scheduleSelection() {
            if (frameScheduled) return;
            frameScheduled = true;
            lastFrame = 0L;
            postOnAnimation(selectionFrame);
        }

        private void stopSelection() {
            removeCallbacks(selectionFrame);
            frameScheduled = false;
            lastFrame = 0L;
        }

        private void advanceSelection() {
            if (!frameScheduled) return;
            long now = android.os.SystemClock.uptimeMillis();
            float dt = lastFrame == 0L ? 8f : Math.max(1f, Math.min(32f, now - lastFrame));
            lastFrame = now;
            // Critically smooth pursuit, with a little more lag while dragging.
            // Never copy the latest finger coordinate straight into position.
            float follow = 1f - (float) Math.exp(-dt / (selecting ? 78f : 54f));
            float oldCenter = centerAt(position);
            position += (desiredPosition - position) * follow;
            float dx = centerAt(position) - oldCenter;
            float speed = Math.abs(dx) / Math.max(1f, dp(1)) * 1000f / dt;
            // Motion stretches the capsule horizontally, proportionally to its
            // rendered speed, capped at 65% of one tab's natural width.
            // Only compress as the capsule itself reaches the stop, so a
            // fast jump from the opposite end still stretches on the way.
            float edgeDistance = desiredCompression < 0f ? position : getChildCount() - 1 - position;
            float contact = Math.max(0f, Math.min(1f, 1f - edgeDistance / .65f));
            float wantedCompression = selecting ? desiredCompression * contact : 0f;
            float compressionFollow = 1f - (float) Math.exp(-dt /
                    (Math.abs(wantedCompression) > Math.abs(compression) ? 48f : 85f));
            compression += (wantedCompression - compression) * compressionFollow;
            float squeeze = Math.min(1f, Math.abs(compression) / MAX_EDGE_COMPRESSION);
            float wantedStretch = Math.min(.65f, speed / 1800f) * (1f - squeeze);
            float shapeFollow = 1f - (float) Math.exp(-dt / (wantedStretch > stretch ? 42f : 90f));
            stretch += (wantedStretch - stretch) * shapeFollow;
            if (Math.abs(dx) > .05f) {
                direction += (Math.signum(dx) - direction) * shapeFollow;
            }
            // Unlike positional pursuit, visibility needs a gentle start and
            // finish. A short exponential makes a returning capsule pop in.
            opacityElapsed = Math.min(OPACITY_DURATION, opacityElapsed + dt);
            float fade = opacityElapsed / OPACITY_DURATION;
            fade = fade * fade * (3f - 2f * fade);
            opacity = opacityFrom + (desiredOpacity - opacityFrom) * fade;
            boolean settled = Math.abs(position - desiredPosition) < .001f
                    && opacityElapsed >= OPACITY_DURATION && stretch < .004f
                    && Math.abs(compression - (selecting ? desiredCompression : 0f)) < .004f;
            if (settled) {
                position = desiredPosition;
                settleOpacity(desiredOpacity);
                stretch = direction = 0f;
                compression = selecting ? desiredCompression : 0f;
                stopSelection();
                invalidate();
            } else {
                invalidate();
                postOnAnimation(selectionFrame);
            }
            onSelectionProgressChanged(position);
        }

        /** The rendered capsule position, shared with animated foregrounds. */
        public float getSelectionPosition() { return position; }

        protected void onSelectionProgressChanged(float position) {}

        /** External page movement feeds the same pursuing/stretching selection. */
        public void followPagerPosition(float pagePosition, boolean animate) {
            if (selecting || getChildCount() == 0) return;
            float next = Math.max(0f, Math.min(getChildCount() - 1, pagePosition));
            target = Math.round(next);
            desiredPosition = next;
            targetOpacity(1f);
            desiredCompression = 0f;
            if (!animate || !isLaidOut()) {
                stopSelection();
                position = next;
                settleOpacity(1f);
                stretch = direction = compression = 0f;
                onSelectionProgressChanged(position);
                invalidate();
            } else if (Math.abs(position - next) > .001f || opacity < .996f || frameScheduled) {
                scheduleSelection();
            }
        }

        private boolean detectTabGesture(android.view.MotionEvent e) {
            if (vertical || getChildCount() == 0) return false;
            if (getParent() instanceof HeaderTabScroll && ((HeaderTabScroll) getParent()).overflows()) return false;
            float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) return false;
            if (Math.abs(dx) <= Math.abs(dy)) { vertical = true; return false; }
            selecting = true;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            dragTo(e.getX());
            return true;
        }

        private void finishGesture(boolean apply, float x) {
            boolean wasSelecting = selecting;
            selecting = vertical = false;
            desiredCompression = 0f;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            if (apply && getChildCount() > 0) commit.accept(Math.round(positionAt(x)));
            if (wasSelecting) select(target, true);
        }

        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            if (commit == null) return super.onInterceptTouchEvent(e);
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = e.getRawY();
                    selecting = vertical = false;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (selecting || detectTabGesture(e)) return true;
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                case android.view.MotionEvent.ACTION_UP:
                    if (selecting) finishGesture(false, e.getX());
                    vertical = false;
                    break;
            }
            return super.onInterceptTouchEvent(e);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if (commit == null) return super.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN: return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (selecting || detectTabGesture(e)) dragTo(e.getX());
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    // Taps on a caption or on the strip padding also select the
                    // nearest tab; ordinary icon taps still go to the child.
                    boolean apply = selecting || !vertical;
                    if (apply && !selecting) performClick();
                    finishGesture(apply, e.getX());
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                case android.view.MotionEvent.ACTION_POINTER_DOWN:
                    finishGesture(false, e.getX());
                    vertical = true;
                    break;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        public TabStrip(android.content.Context context, java.util.function.IntSupplier tint) {
            super(context);
            this.tint = tint;
            setOrientation(HORIZONTAL);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setPadding(dp(3), dp(3), dp(3), dp(3));
        }
        public void select(int index, boolean animate) {
            float end = index < 0 ? position : index;
            float alpha = index < 0 ? 0f : 1f;
            boolean changed = target != index;
            target = index;
            if (changed && getParent() instanceof HeaderTabScroll) {
                ((HeaderTabScroll) getParent()).revealSelected();
            }
            if (selecting && animate) return;
            desiredCompression = 0f;
            // When returning from a page with no selected tab, position the
            // invisible capsule before fading in. Do not fly across old tabs.
            if (index >= 0 && opacity <= .004f && desiredOpacity == 0f) {
                position = end;
                stretch = direction = compression = 0f;
                onSelectionProgressChanged(position);
            }
            desiredPosition = end;
            targetOpacity(alpha);
            if (!animate || !isLaidOut()) {
                stopSelection();
                position = end;
                settleOpacity(alpha);
                stretch = direction = compression = 0f;
                onSelectionProgressChanged(position);
                invalidate();
                return;
            }
            // On a tap, release or cancelled drag, continue from the current
            // rendered position and width rather than restarting or snapping.
            scheduleSelection();
        }
        /** Grouped strips can extend the selection beneath their shared captions. */
        protected float selectionTop(View tab) { return tab.getTop(); }
        protected float selectionBottom(View tab) { return tab.getBottom(); }

        @Override protected void dispatchDraw(Canvas canvas) {
            int count = getChildCount();
            if (count > 0 && opacity > 0f) {
                int from = Math.max(0, Math.min(count - 1, (int) position));
                int to = Math.min(count - 1, from + 1);
                float t = Math.max(0f, Math.min(1f, position - from));
                View a = getChildAt(from), b = getChildAt(to);
                float left = a.getLeft() + (b.getLeft() - a.getLeft()) * t;
                float right = a.getRight() + (b.getRight() - a.getRight()) * t;
                paint.setColor(tint.getAsInt());
                paint.setAlpha(Math.round(paint.getAlpha() * opacity));
                float top = selectionTop(a) + (selectionTop(b) - selectionTop(a)) * t;
                float bottom = selectionBottom(a) + (selectionBottom(b) - selectionBottom(a)) * t;
                float naturalWidth = right - left;
                float extra = naturalWidth * stretch * (1f - Math.min(1f, Math.abs(compression) / MAX_EDGE_COMPRESSION));
                // The trailing edge lags a bit more than the leading edge.
                left = Math.max(getPaddingLeft(), left - extra * (.5f + .22f * direction));
                right = Math.min(getWidth() - getPaddingRight(), right + extra * (.5f - .22f * direction));
                // Keep the outside edge against the stop and bring the inside
                // edge inward. Height and the caption area remain unchanged.
                float inset = naturalWidth * Math.abs(compression);
                if (compression < 0f) right -= inset;
                else if (compression > 0f) left += inset;
                // The returning surface gently expands from its own center.
                // Keep the normal stretch/rubber-stop geometry at full opacity.
                float visibilityScale = .88f + .12f * opacity;
                float insetX = (right - left) * (1f - visibilityScale) / 2f;
                float insetY = (bottom - top) * (1f - visibilityScale) / 2f;
                left += insetX;
                right -= insetX;
                top += insetY;
                bottom -= insetY;
                float radius = Math.min(dp(getParent() instanceof HeaderTabScroll ? 20 : 18),
                        Math.min(right - left, bottom - top) / 2f);
                canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
            }
            super.dispatchDraw(canvas);
        }
        @Override protected void onDetachedFromWindow() {
            stopSelection();
            selecting = vertical = false;
            if (target >= 0) position = target;
            settleOpacity(target >= 0 ? 1f : 0f);
            desiredPosition = position;
            stretch = direction = compression = desiredCompression = 0f;
            super.onDetachedFromWindow();
        }
    }

    /** Fixed-height standalone preview sheet. Only drag down when the inner
     * scrolling surface has reached its top. */
    /** A reset action is bound to the exact visible setting, never its section by accident. */
    public static final class ResetTarget {
        public final View view;
        public final Runnable reset;
        public ResetTarget(View view, Runnable reset) {
            this.view = view;
            this.reset = reset;
        }
    }

    public static boolean resetHit(View view, float x, float y) {
        if (view == null || !view.isShown() || !view.isAttachedToWindow() || !view.isEnabled()) return false;
        android.graphics.Rect visible = new android.graphics.Rect();
        if (!view.getLocalVisibleRect(visible)) return false;
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        visible.offset(location[0], location[1]);
        return visible.contains((int) x, (int) y);
    }

    public static class Panel extends android.widget.LinearLayout {
        private final Runnable dismiss;
        private final java.util.function.BooleanSupplier blocked;
        private final int slop;
        private boolean tracking, dragging, dismissHint, openingTransition;
        private boolean headerResizeCandidate;
        private OriGramPreviewLayout.Host resizeHost;
        private float x, y, lastY, offset, rawDragOffset;
        private final OriGramGestureFollow dragFollow = new OriGramGestureFollow(0f, .5f, this::setTranslationY);
        private View scrollTarget;
        private android.view.VelocityTracker velocity;
        private ValueAnimator positionSettle;
        private Runnable translationChanged;
        private java.util.function.BiFunction<Float, Float, ResetTarget> resetFinder;
        private java.util.function.Consumer<ResetTarget> resetOpener;
        private java.util.function.BooleanSupplier resetAllowed;
        private ResetTarget heldReset;
        private android.view.MotionEvent resetDown;
        private boolean resetConsumed;
        private final Runnable resetHold = this::openHeldReset;

        public void setResetHold(java.util.function.BiFunction<Float, Float, ResetTarget> finder,
                                 java.util.function.Consumer<ResetTarget> opener,
                                 java.util.function.BooleanSupplier allowed) {
            cancelResetHold();
            resetFinder = finder;
            resetOpener = opener;
            resetAllowed = allowed;
        }

        private void cancelResetHold() {
            removeCallbacks(resetHold);
            heldReset = null;
            if (resetDown != null) { resetDown.recycle(); resetDown = null; }
        }

        private boolean canResetHold() {
            return resetFinder != null && resetOpener != null && !openingTransition && !blocked.getAsBoolean()
                    && isAttachedToWindow() && isShown() && hasWindowFocus()
                    && (resetAllowed == null || resetAllowed.getAsBoolean());
        }

        private void openHeldReset() {
            ResetTarget target = heldReset;
            if (target == null || resetDown == null || !canResetHold()
                    || !resetHit(target.view, resetDown.getRawX(), resetDown.getRawY())) {
                cancelResetHold();
                return;
            }
            android.view.MotionEvent cancel = android.view.MotionEvent.obtain(resetDown);
            cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
            cancelResetHold();
            // Cancel the original click/slider before opening the menu.
            dispatchPanelTouchEvent(cancel);
            cancel.recycle();
            resetConsumed = true;
            target.view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            resetOpener.accept(target);
        }


        private View tabBody;
        private TabStrip bodyTabs;
        private java.util.function.IntSupplier bodyTabIndex;
        private java.util.function.IntConsumer bodyTabCommit;
        private java.util.function.BooleanSupplier bodyTabAllowed;
        private java.util.function.Predicate<View> bodyTabExcluded;
        private boolean tabCandidate, tabDragging, tabConsumed;
        private float tabDownX, tabDownY, tabOffset;
        private long tabDownTime;
        private int tabStart;
        private ValueAnimator tabSettle;
        private final OriGramGestureFollow tabFollow = new OriGramGestureFollow(0f, .5f, value -> {
            tabOffset = value;
            invalidate();
        });

        /** Opt in only the controls body, not the live preview or the title/handle. */
        public void setBodyTabGestures(View body, TabStrip tabs, java.util.function.IntSupplier index,
                                       java.util.function.IntConsumer commit,
                                       java.util.function.BooleanSupplier allowed,
                                       java.util.function.Predicate<View> excluded) {
            cancelBodyTabGesture();
            tabBody = body;
            bodyTabs = tabs;
            bodyTabIndex = index;
            bodyTabCommit = commit;
            bodyTabAllowed = allowed;
            bodyTabExcluded = excluded;
        }

        private boolean bodyTabReady() {
            if (tabBody == null || bodyTabs == null || !bodyTabAllowed.getAsBoolean()
                    || !tabBody.isShown() || !bodyTabs.isShown() || bodyTabs.getChildCount() < 2) return false;
            int index = bodyTabIndex.getAsInt();
            return index >= 0 && index < bodyTabs.getChildCount();
        }

        private boolean hitBodyView(View view, float rawX, float rawY) {
            if (view == null || view.getVisibility() != VISIBLE || view.getWidth() <= 0 || view.getHeight() <= 0) return false;
            int[] location = new int[2];
            view.getLocationOnScreen(location);
            return rawX >= location[0] && rawX < location[0] + view.getWidth()
                    && rawY >= location[1] && rawY < location[1] + view.getHeight();
        }

        private boolean protectedBodyHit(View view, float rawX, float rawY) {
            if (!hitBodyView(view, rawX, rawY)) return false;
            if (view instanceof OriGramCapsuleSlider || view instanceof android.widget.SeekBar
                    || view instanceof android.widget.EditText || view instanceof android.widget.NumberPicker
                    || view instanceof android.widget.HorizontalScrollView
                    || view instanceof TabStrip || view instanceof SwipeGestureSettingsView
                    || view.canScrollHorizontally(-1) || view.canScrollHorizontally(1)
                    || bodyTabExcluded != null && bodyTabExcluded.test(view)) return true;
            if (view instanceof androidx.recyclerview.widget.RecyclerView) {
                androidx.recyclerview.widget.RecyclerView.LayoutManager manager =
                        ((androidx.recyclerview.widget.RecyclerView) view).getLayoutManager();
                if (manager != null && manager.canScrollHorizontally()) return true;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    if (protectedBodyHit(group.getChildAt(i), rawX, rawY)) return true;
                }
            }
            return false;
        }

        private void cancelBodyTabGesture() {
            boolean restore = tabDragging || tabSettle != null;
            tabCandidate = tabDragging = false;
            ValueAnimator previous = tabSettle;
            tabSettle = null;
            if (previous != null) previous.cancel();
            if (tabOffset != 0f || restore) tabFollow.snap(0f);
            if (restore && bodyTabs != null) {
                bodyTabs.finishBodySwipe(bodyTabIndex.getAsInt());
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            }
        }

        @Override public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
            // A child owning a slider, long press, or nested gesture wins.
            if (disallowIntercept && !tabDragging) tabCandidate = false;
            super.requestDisallowInterceptTouchEvent(disallowIntercept);
        }

        private void updateBodyTabDrag(float dx) {
            float width = Math.max(1f, tabBody.getWidth());
            boolean edge = (dx > 0 && tabStart == 0)
                    || (dx < 0 && tabStart == bodyTabs.getChildCount() - 1);
            float maxProgress = edge ? 1.35f : 1f;
            float progress = Math.max(-maxProgress, Math.min(maxProgress, -dx / (width * .48f)));
            float limit = width * (edge ? .09f : .28f);
            float offset = Math.signum(dx) * limit * (1f - (float) Math.exp(-Math.abs(dx) / Math.max(1f, width * .32f)));
            tabFollow.setTarget(offset);
            bodyTabs.previewBodySwipe(tabStart, progress);
        }

        private void settleBodyTab(int next) {
            tabCandidate = tabDragging = false;
            tabFollow.stop();
            bodyTabs.finishBodySwipe(next);
            ValueAnimator animator = ValueAnimator.ofFloat(tabOffset, 0f);
            tabSettle = animator;
            animator.setDuration(125L);
            animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animator.addUpdateListener(a -> {
                tabOffset = (Float) a.getAnimatedValue();
                invalidate();
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (tabSettle != animator) return;
                    tabSettle = null;
                    tabFollow.snap(0f);
                    if (next != tabStart && bodyTabReady() && bodyTabIndex.getAsInt() == tabStart && isAttachedToWindow()) {
                        bodyTabCommit.accept(next);
                    } else {
                        bodyTabs.finishBodySwipe(bodyTabIndex.getAsInt());
                    }
                }
            });
            animator.start();
        }

        private boolean handleBodyTabTouch(android.view.MotionEvent event) {
            int action = event.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) {
                tabConsumed = tabSettle != null;
                if (tabConsumed) return true;
                tabCandidate = bodyTabReady() && getTranslationY() == 0f
                        && hitBodyView(tabBody, event.getRawX(), event.getRawY())
                        && !hitFloatingHeader(event.getRawX(), event.getRawY())
                        && !protectedBodyHit(tabBody, event.getRawX(), event.getRawY());
                tabDownX = event.getRawX();
                tabDownY = event.getRawY();
                tabDownTime = event.getEventTime();
                if (tabCandidate) tabStart = bodyTabIndex.getAsInt();
                return false;
            }
            if (tabConsumed && !tabDragging) {
                if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) tabConsumed = false;
                return true;
            }
            if (!tabCandidate && !tabDragging) return false;
            float dx = event.getRawX() - tabDownX, dy = event.getRawY() - tabDownY;
            if (action == android.view.MotionEvent.ACTION_MOVE) {
                if (!tabDragging) {
                    if (dragging || !bodyTabReady() || bodyTabIndex.getAsInt() != tabStart
                            || event.getEventTime() - tabDownTime >= android.view.ViewConfiguration.getLongPressTimeout()
                            || Math.abs(dy) > slop && Math.abs(dy) >= Math.abs(dx)) {
                        tabCandidate = false;
                        return false;
                    }
                    if (Math.abs(dx) <= slop || Math.abs(dx) <= Math.abs(dy) * 1.25f) return false;
                    tabDragging = tabConsumed = true;
                    clearGesture();
                    android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                    cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                updateBodyTabDrag(dx);
                return true;
            }
            if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL
                    || action == android.view.MotionEvent.ACTION_POINTER_DOWN) {
                tabCandidate = false;
                if (!tabDragging) return false;
                int next = tabStart;
                float width = Math.max(1f, tabBody.getWidth());
                float elapsed = Math.max(1f, event.getEventTime() - tabDownTime);
                boolean fling = Math.abs(dx) > dp(28) && Math.abs(dx) * 1000f / elapsed > dp(650);
                if (action == android.view.MotionEvent.ACTION_UP && (Math.abs(dx) > width * .22f || fling)) {
                    next = Math.max(0, Math.min(bodyTabs.getChildCount() - 1, tabStart + (dx < 0 ? 1 : -1)));
                }
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                tabConsumed = action == android.view.MotionEvent.ACTION_POINTER_DOWN;
                settleBodyTab(next);
                return true;
            }
            return tabDragging;
        }

        @Override protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
            final boolean clipBody = child == floatingBody && floatingHeaders != null;
            final boolean translateBody = child == tabBody && tabOffset != 0f;
            if (!clipBody && !translateBody) return super.drawChild(canvas, child, drawingTime);
            int save = canvas.save();
            if (clipBody) {
                if (headerGlass != null) headerGlass.clipBodyTop(canvas, headerBottom());
                else canvas.clipRect(0, bodyContentTop(), getWidth(), getHeight());
            }
            if (translateBody) {
                canvas.clipRect(child.getLeft(), child.getTop(), child.getRight(), child.getBottom());
                canvas.translate(tabOffset, 0f);
            }
            boolean result = super.drawChild(canvas, child, drawingTime);
            canvas.restoreToCount(save);
            return result;
        }

        private int bodyContentTop() {
            return headerGlass != null ? headerGlass.capsuleTop(headerBottom()) : headerBottom();
        }

        private int headerBottom() {
            int bottom = 0;
            if (floatingHeaders != null) {
                for (View header : floatingHeaders) {
                    if (header.getVisibility() == VISIBLE) bottom = Math.max(bottom, Math.round(header.getY()) + header.getHeight());
                }
            }
            return bottom;
        }

        public Panel(android.content.Context context, Runnable dismiss, java.util.function.BooleanSupplier blocked) {
            super(context);
            this.dismiss = dismiss;
            this.blocked = blocked;
            slop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
            setOrientation(VERTICAL);
            setClickable(true);
        }

        /** Keep the header fixed while the scrollable body can pass behind its capsules. */
        public void floatHeaderAboveScroll(View header, ViewGroup scroll, int overlap) {
            floatHeaderAboveBody(header, scroll, scroll, overlap);
        }

        /** For a multi-page editor, reserve the inset only in its scrolling page. */
        public void floatHeaderAboveBody(View header, ViewGroup body, ViewGroup scroll, int overlap) {
            floatHeadersAboveBody(body, scroll, overlap, header);
        }

        /** A title and a tab strip form one floating chrome area, not two
         * separate scroll boundaries. Draw the body behind both of them. */
        public void floatHeadersAboveBody(ViewGroup body, ViewGroup scroll, int overlap, View... headers) {
            if (body.getParent() != this || overlap <= 0 || headers.length == 0) return;
            for (View header : headers) {
                if (header.getParent() != this) return;
            }
            // The drag handle is floating too: the viewport starts at the
            // actual top of the panel, not at the first header row.
            View handle = getChildAt(0);
            if (handle != body && handle != headers[0]) {
                overlap += dp(OriGramPreviewLayout.HANDLE_DP);
                handle.setTranslationZ(dp(2));
            }
            android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) body.getLayoutParams();
            lp.topMargin -= overlap;
            body.setLayoutParams(lp);
            scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop() + overlap,
                    scroll.getPaddingRight(), scroll.getPaddingBottom());
            scroll.setClipToPadding(false);
            scroll.setVerticalFadingEdgeEnabled(false);
            for (View header : headers) header.setTranslationZ(dp(2));
            floatingHeaders = headers;
            floatingBody = body;
            floatingScroll = scroll;
        }

        private ViewGroup floatingBody;
        private ViewGroup floatingScroll;
        private View[] floatingHeaders;
        private FloatingHeaderGlass headerGlass;
        private final android.graphics.Path panelClip = new android.graphics.Path();
        private final float[] panelCorners = new float[8];

        public void installHeaderGlass(org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            if (headerGlass != null || floatingBody == null || floatingHeaders == null) return;
            headerGlass = new FloatingHeaderGlass(this, floatingBody, provider);
            headerGlass.setContentTop(this::bodyContentTop);
            for (View header : floatingHeaders) headerGlass.addHeader(header, provider);
            if (isAttachedToWindow()) headerGlass.attach();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            // Every floating preview header uses the same capture. Individual
            // editors no longer have to remember to opt in.
            if (headerGlass == null && floatingHeaders != null) {
                org.telegram.ui.ActionBar.Theme.ResourcesProvider provider = null;
                for (View header : floatingHeaders) {
                    provider = headerProvider(header);
                    if (provider != null) break;
                }
                installHeaderGlass(provider);
            } else if (headerGlass != null) headerGlass.attach();
        }

        private org.telegram.ui.ActionBar.Theme.ResourcesProvider headerProvider(View view) {
            if (view.getBackground() instanceof HeaderCapsule) {
                return ((HeaderCapsule) view.getBackground()).provider;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    org.telegram.ui.ActionBar.Theme.ResourcesProvider provider = headerProvider(group.getChildAt(i));
                    if (provider != null) return provider;
                }
            }
            return null;
        }

        @Override public void onDescendantInvalidated(View child, View target) {
            super.onDescendantInvalidated(child, target);
            if (headerGlass != null && child == floatingBody) headerGlass.invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (floatingBody == null) {
                super.dispatchDraw(canvas);
                return;
            }
            int save = canvas.save();
            float radius = Math.min(dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), getWidth() / 2f);
            panelCorners[0] = panelCorners[1] = panelCorners[2] = panelCorners[3] = radius;
            panelClip.rewind();
            panelClip.addRoundRect(0, 0, getWidth(), getHeight(), panelCorners, android.graphics.Path.Direction.CW);
            canvas.clipPath(panelClip);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }

        private boolean hitFloatingHeader(float rawX, float rawY) {
            if (floatingHeaders == null) return false;
            for (View header : floatingHeaders) {
                if (hitBodyView(header, rawX, rawY)) return true;
            }
            return false;
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (floatingBody == null || floatingBody.getVisibility() == GONE
                    || MeasureSpec.getMode(heightSpec) != MeasureSpec.EXACTLY) return;
            // LinearLayout can ignore a negative margin in its zero-height
            // weighted first pass. Measure the overlap explicitly so the
            // scrolling viewport still reaches the bottom of the sheet.
            int available = getMeasuredHeight() - getPaddingTop() - getPaddingBottom();
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) child.getLayoutParams();
                available -= lp.topMargin + lp.bottomMargin;
                if (child != floatingBody) available -= child.getMeasuredHeight();
            }
            available = Math.max(0, available);
            if (floatingBody.getMeasuredHeight() != available) {
                floatingBody.measure(MeasureSpec.makeMeasureSpec(floatingBody.getMeasuredWidth(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(available, MeasureSpec.EXACTLY));
            }
        }

        @Override public void setTranslationY(float translationY) {
            super.setTranslationY(translationY);
            if (getChildCount() > 0) getChildAt(0).invalidate();
            if (translationChanged != null) translationChanged.run();
        }

        public void setTranslationChanged(Runnable listener) {
            translationChanged = listener;
        }

        public void cancelPositionSettle() {
            ValueAnimator previous = positionSettle;
            positionSettle = null;
            if (previous != null) previous.cancel();
            animate().cancel();
        }

        public void setOpeningTransition(boolean value) {
            openingTransition = value;
            if (value) { clearGesture(); cancelBodyTabGesture(); }
        }

        public void setBackDismissHint(boolean value) {
            if (dismissHint == value) return;
            dismissHint = value;
            if (getChildCount() > 0) getChildAt(0).invalidate();
        }

        public float getDragDismissFraction() {
            if (dismissHint) return 1f;
            if (!dragging) return 0f;
            float fade = Math.max(1f, dp(8));
            return Math.max(0f, Math.min(1f, (rawDragOffset
                    - OriGramSheetMotion.dismissThreshold(getHeight()) + fade) / fade));
        }

        private void clearGesture() {
            dragFollow.stop();
            if (resizeHost != null) {
                resizeHost.finishPreviewResize(true);
                resizeHost = null;
            }
            headerResizeCandidate = false;
            tracking = dragging = false;
            scrollTarget = null;
            if (velocity != null) { velocity.recycle(); velocity = null; }
        }

        /** An explicit child drag owns this pointer sequence after its long
         * press. Unlike ordinary scroll interception, the sheet's manual
         * dispatch must also stop considering the gesture a sheet drag. */
        public void claimChildDrag() {
            tabCandidate = false;
            if (tracking && !dragging) clearGesture();
        }

        private void track(android.view.MotionEvent event) {
            if (velocity == null) return;
            android.view.MotionEvent raw = android.view.MotionEvent.obtain(event);
            raw.offsetLocation(event.getRawX() - event.getX(), event.getRawY() - event.getY());
            velocity.addMovement(raw);
            raw.recycle();
        }

        private void settle(float vy) {
            cancelPositionSettle();
            if (getTranslationY() == 0f) return;
            // A ViewPropertyAnimator may bypass setTranslationY on individual
            // frames. Drive the actual setter so the paired preview follows.
            ValueAnimator animator = ValueAnimator.ofFloat(getTranslationY(), 0f);
            positionSettle = animator;
            animator.setDuration(OriGramSheetMotion.settleDuration(getTranslationY(), vy));
            animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animator.addUpdateListener(a -> setTranslationY((Float) a.getAnimatedValue()));
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (positionSettle == animator) {
                        positionSettle = null;
                        setTranslationY(0f);
                    }
                }
            });
            animator.start();
        }

        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            int type = event.getActionMasked();
            if (type == android.view.MotionEvent.ACTION_DOWN) {
                cancelResetHold();
                resetConsumed = false;
                if (canResetHold() && !hitFloatingHeader(event.getRawX(), event.getRawY())) {
                    heldReset = resetFinder.apply(event.getRawX(), event.getRawY());
                    if (heldReset != null) {
                        resetDown = android.view.MotionEvent.obtain(event);
                        postDelayed(resetHold, android.view.ViewConfiguration.getLongPressTimeout());
                    }
                }
            } else if (resetConsumed) {
                if (type == android.view.MotionEvent.ACTION_UP || type == android.view.MotionEvent.ACTION_CANCEL) resetConsumed = false;
                return true;
            } else if (resetDown != null) {
                if (type == android.view.MotionEvent.ACTION_MOVE) {
                    if (Math.hypot(event.getRawX() - resetDown.getRawX(), event.getRawY() - resetDown.getRawY()) > slop)
                        cancelResetHold();
                } else if (type != android.view.MotionEvent.ACTION_DOWN) cancelResetHold();
            }
            boolean handled = dispatchPanelTouchEvent(event);
            if (type == android.view.MotionEvent.ACTION_DOWN && !handled) cancelResetHold();
            return handled;
        }

        private boolean dispatchPanelTouchEvent(android.view.MotionEvent event) {
            int type = event.getActionMasked();
            if (openingTransition || blocked.getAsBoolean()) { clearGesture(); cancelBodyTabGesture(); return true; }
            if (handleBodyTabTouch(event)) return true;
            float rawX = event.getRawX(), rawY = event.getRawY();
            if (type == android.view.MotionEvent.ACTION_DOWN) {
                clearGesture();
                setBackDismissHint(false);
                tracking = true;
                x = rawX; y = lastY = rawY;
                headerResizeCandidate = getParent() instanceof OriGramPreviewLayout.Host
                        && ((OriGramPreviewLayout.Host) getParent()).canResizePreview()
                        && getChildCount() >= 2 && event.getY() >= 0
                        && event.getY() < getChildAt(1).getBottom();
                scrollTarget = OriGramSheetMotion.scrollTargetAt(this, x, y);
                velocity = android.view.VelocityTracker.obtain();
                track(event);
                return super.dispatchTouchEvent(event);
            }
            if (!tracking) return super.dispatchTouchEvent(event);
            track(event);
            if (type == android.view.MotionEvent.ACTION_MOVE) {
                if (!dragging && headerResizeCandidate) {
                    float dx = rawX - x, dy = rawY - y;
                    if (Math.abs(dx) > slop && Math.abs(dx) >= Math.abs(dy)) {
                        clearGesture();
                        return super.dispatchTouchEvent(event);
                    }
                    if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) {
                        resizeHost = (OriGramPreviewLayout.Host) getParent();
                        resizeHost.beginPreviewResize();
                        dragging = true;
                        cancelPositionSettle();
                        setTranslationY(0f);
                        offset = rawDragOffset = 0f;
                        dragFollow.snap(0f);
                        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                        cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                    }
                } else if (!dragging) {
                    int decision = OriGramSheetMotion.bodyDragDecision(scrollTarget, rawX - x, rawY - y, slop);
                    if (decision == OriGramSheetMotion.BODY_REBASE) { x = rawX; y = rawY; }
                    else if (decision == OriGramSheetMotion.BODY_CONTENT) {
                        if (Math.abs(rawX - x) > slop && Math.abs(rawX - x) >= Math.abs(rawY - y)) {
                            clearGesture();
                            return super.dispatchTouchEvent(event);
                        }
                        x = rawX; y = rawY;
                    } else if (decision == OriGramSheetMotion.BODY_SHEET) {
                        dragging = true;
                        cancelPositionSettle();
                        offset = Math.max(0f, getTranslationY());
                        rawDragOffset = offset;
                        dragFollow.snap(offset);
                        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                        cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        // Preserve the displacement that acquired the drag.
                    }
                }
                lastY = rawY;
                if (dragging) {
                    rawDragOffset = resizeHost != null
                            ? resizeHost.resizePreview(rawY - y)
                            : OriGramSheetMotion.dragOffset(offset,y,rawY);
                    dragFollow.snap(rawDragOffset);
                    if (getChildCount() > 0) getChildAt(0).invalidate();
                    return true;
                }
            } else if (type == android.view.MotionEvent.ACTION_UP || type == android.view.MotionEvent.ACTION_CANCEL
                    || type == android.view.MotionEvent.ACTION_POINTER_DOWN) {
                boolean moved = dragging;
                float vx = 0f, vy = 0f;
                if (velocity != null && type == android.view.MotionEvent.ACTION_UP) {
                    velocity.computeCurrentVelocity(1000);
                    vx = velocity.getXVelocity(); vy = velocity.getYVelocity();
                }
                final boolean resized = resizeHost != null;
                final boolean released = type == android.view.MotionEvent.ACTION_UP;
                final float releaseOffset = resized
                        ? (released ? resizeHost.resizePreview(rawY - y) : 0f)
                        : OriGramSheetMotion.dragOffset(offset,y,rawY);
                if(moved&&released&&!resized)dragFollow.snap(releaseOffset);
                if (resized) {
                    resizeHost.finishPreviewResize(!released);
                    resizeHost = null;
                }
                clearGesture();
                final float threshold = OriGramSheetMotion.dismissThreshold(getHeight());
                if (moved && released && (resized ? releaseOffset >= threshold
                        : OriGramSheetMotion.shouldDismiss(releaseOffset, vx, vy, threshold))) {
                    setBackDismissHint(true);
                    dismiss.run();
                } else {
                    setBackDismissHint(false);
                    if (getChildCount() > 0) getChildAt(0).invalidate();
                    if (moved || getTranslationY() > 0f) settle(vy);
                }
                if (moved) return true;
            }
            return super.dispatchTouchEvent(event);
        }

        @Override protected void onDetachedFromWindow() {
            if (headerGlass != null) headerGlass.detach();
            cancelResetHold();
            resetConsumed = false;
            cancelPositionSettle();
            translationChanged = null;
            cancelBodyTabGesture();
            tabConsumed = false;
            clearGesture();
            dismissHint = false;
            super.onDetachedFromWindow();
        }
    }

    /** A quiet tab-body transition: fade with a short downward offset.
     * Keep the fixed viewport at its original scale and leave the sheet chrome alone. */
    private static float pageTravel(View v) {
        return Math.min(dp(6), v.getHeight() * .02f);
    }

    public static void resetPage(View view) {
        view.animate().cancel();
        view.setAlpha(1f);
        view.setTranslationX(0f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }

    private static float horizontalPageTravel(View view) {
        View root = view.getRootView();
        return Math.max(view.getWidth(), root == null ? 0 : root.getWidth());
    }

    public static void horizontalPageLeave(View view, int direction, Runnable end) {
        view.animate().cancel();
        view.setAlpha(1f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.setTranslationY(0f);
        view.animate().translationX(-direction * horizontalPageTravel(view))
                .setDuration(180).setInterpolator(CubicBezierInterpolator.DEFAULT)
                .withEndAction(end).start();
    }

    public static void horizontalPageEnter(View view, int direction) {
        resetPage(view);
        view.setTranslationX(direction * horizontalPageTravel(view));
        horizontalPageRestore(view);
    }

    public static void horizontalPageRestore(View view) {
        view.animate().cancel();
        view.animate().translationX(0f).translationY(0f).alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
    }

    public static void pageLeave(View view, Runnable end) {
        view.animate().cancel();
        view.animate().alpha(0f).scaleX(1f).scaleY(1f).translationX(0f).translationY(pageTravel(view))
                .setDuration(100).setInterpolator(CubicBezierInterpolator.DEFAULT)
                .withEndAction(end).start();
    }

    public static void pageRestore(View view) {
        view.animate().cancel();
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).translationX(0f).translationY(0f)
                .setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT)
                .start();
    }

    public static void pageEnter(View view) {
        view.animate().cancel();
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.setTranslationX(0f);
        view.setTranslationY(pageTravel(view));
        view.setAlpha(0f);
        pageRestore(view);
    }

    private static final float HEADER_SCALE = .95f;
    private static final long HEADER_DURATION = OriGramControlMorph.DURATION;
    private static final long HEADER_LEAVE = 105;
    private static final float HEADER_SWAP = (float) HEADER_LEAVE / HEADER_DURATION;

    private static void headerButtonInteraction(View button, boolean show) {
        button.setEnabled(show);
        button.setClickable(show);
        button.setImportantForAccessibility(show ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static void finishHeaderButton(View button, boolean show) {
        headerButtonInteraction(button, show);
        button.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
        button.setAlpha(show ? 1f : 0f);
        button.setScaleX(show ? 1f : HEADER_SCALE);
        button.setScaleY(show ? 1f : HEADER_SCALE);
    }

    public static void headerButton(View button, boolean show, boolean animate) {
        button.animate().cancel();
        headerButtonInteraction(button, show);
        if (!animate || !button.isAttachedToWindow()) {
            finishHeaderButton(button, show);
            return;
        }
        if (show) button.setVisibility(View.VISIBLE);
        if (button.getVisibility() != View.VISIBLE) return;
        float scale = show ? 1f : HEADER_SCALE;
        button.animate().alpha(show ? 1f : 0f).scaleX(scale).scaleY(scale)
                .setStartDelay(show ? HEADER_LEAVE : 0).setDuration(show ? HEADER_DURATION - HEADER_LEAVE : HEADER_LEAVE)
                .setInterpolator(CubicBezierInterpolator.DEFAULT)
                .withEndAction(() -> finishHeaderButton(button, show)).start();
    }

    /** Native text views keep their own layout and render nodes throughout a
     * transition. Only their translation and opacity change, never their text. */
    /** Separate neutral surfaces for titles and their side actions. */
    private static final class HeaderCapsule extends GradientDrawable {
        private int surface;
        private final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider;
        HeaderCapsule(int color, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            this.provider = provider;
            surface = color;
            setCornerRadius(dp(20));
            setColor(color);
        }
        void refresh(int color) {
            if (surface != color) {
                surface = color;
                setColor(color);
            }
        }
    }

    public static void styleHeaderCapsule(View view, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
        int surface = OriGramSettingsCapsules.sectionSurfaceColor(provider) | 0xff000000;
        if (view.getBackground() instanceof org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable) {
            ((org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable) view.getBackground()).updateColors();
        } else if (view.getBackground() instanceof HeaderCapsule) {
            ((HeaderCapsule) view.getBackground()).refresh(surface);
        } else {
            view.setBackground(new HeaderCapsule(surface, provider));
            view.setClipToOutline(true);
        }
    }

    public static final class TitleView extends android.widget.FrameLayout {
        private final java.util.ArrayList<TextView> outgoing = new java.util.ArrayList<>();
        private TextView current, incoming;
        private static final float TITLE_EDGE_SCALE = .86f;
        private float[] startX, endX, startScale;
        private float entryX, entryScale, apertureHalf, progress = 1f;
        private static final float TITLE_FEATHER_DP = 22f;
        private static final float TITLE_MASK_MARGIN_DP = 3f;
        private int gravity = android.view.Gravity.CENTER;
        private int textColor = android.graphics.Color.WHITE;
        private float textSize = 20f;
        private android.graphics.Typeface typeface;
        private boolean singleLine = true;
        private TextUtils.TruncateAt ellipsize = TextUtils.TruncateAt.END;
        private final Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean capsuleStyled;

        public TitleView(android.content.Context context) {
            super(context);
            setClipChildren(false);
            setClipToPadding(false);
            mask.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            current = newLabel("");
            addView(current, labelParams());
        }

        public void setCapsuleStyle(org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            if (!capsuleStyled) {
                capsuleStyled = true;
                for (int i = 0; i < getChildCount(); i++) getChildAt(i).setPadding(dp(12), 0, dp(12), 0);
                setClipChildren(true);
                // The opaque capsule must not pass a tap to a hidden row.
                setClickable(true);
            }
            styleHeaderCapsule(this, provider);
        }

        private android.widget.FrameLayout.LayoutParams labelParams() {
            return new android.widget.FrameLayout.LayoutParams(-1, -1, android.view.Gravity.CENTER);
        }

        private TextView newLabel(CharSequence text) {
            TextView label = new TextView(getContext());
            label.setIncludeFontPadding(false);
            // Reserve space for the feather, even for an ellipsized title.
            int inset = dp(capsuleStyled ? 12 : TITLE_FEATHER_DP + TITLE_MASK_MARGIN_DP);
            label.setPadding(inset, 0, inset, 0);
            label.setGravity(gravity);
            label.setSingleLine(singleLine);
            label.setEllipsize(ellipsize);
            label.setTextSize(textSize);
            label.setTypeface(typeface);
            label.setTextColor(textColor);
            label.setText(text);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            return label;
        }

        public void setText(CharSequence text) {
            finish();
            current.setText(text);
            setContentDescription(text);
        }

        public CharSequence getText() { return incoming == null ? current.getText() : incoming.getText(); }
        public void setTextSize(float size) {
            textSize = size;
            if (current != null) current.setTextSize(size);
        }
        public void setGravity(int value) {
            gravity = value;
            for (int i = 0; i < getChildCount(); i++) ((TextView) getChildAt(i)).setGravity(value);
        }
        public void setTypeface(android.graphics.Typeface value) {
            typeface = value;
            for (int i = 0; i < getChildCount(); i++) ((TextView) getChildAt(i)).setTypeface(value);
        }
        public void setTextColor(int value) {
            textColor = value;
            for (int i = 0; i < getChildCount(); i++) ((TextView) getChildAt(i)).setTextColor(value);
        }
        public void setSingleLine(boolean value) {
            singleLine = value;
            for (int i = 0; i < getChildCount(); i++) ((TextView) getChildAt(i)).setSingleLine(value);
        }
        public void setEllipsize(TextUtils.TruncateAt value) {
            ellipsize = value;
            for (int i = 0; i < getChildCount(); i++) ((TextView) getChildAt(i)).setEllipsize(value);
        }

        private float titleHalfWidth(TextView label, float width) {
            float available = Math.max(1f, width - label.getPaddingLeft() - label.getPaddingRight());
            CharSequence shown = TextUtils.ellipsize(label.getText(), label.getPaint(),
                    available, TextUtils.TruncateAt.END);
            return Math.min(available, label.getPaint().measureText(shown.toString())) / 2f;
        }

        void begin(CharSequence next, int nextSize, int direction) {
            // Retarget the visible title strip instead of adding another copy
            // of a title that is already travelling through the aperture.
            outgoing.clear();
            TextView reused = null;
            float width = Math.max(dp(48), getWidth());
            float nextPixels = android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, nextSize, getResources().getDisplayMetrics());
            for (int i = getChildCount() - 1; i >= 0; i--) {
                TextView label = (TextView) getChildAt(i);
                float half = titleHalfWidth(label, width) * label.getScaleX();
                if (incoming != null && Math.abs(label.getTranslationX()) - half >= apertureHalf) {
                    removeViewAt(i);
                } else if (reused == null && TextUtils.equals(label.getText(), next)
                        && Math.abs(label.getTextSize() - nextPixels) < .5f) {
                    reused = label;
                } else {
                    outgoing.add(label);
                }
            }
            outgoing.sort((a, b) -> Float.compare(a.getTranslationX(), b.getTranslationX()));
            textSize = nextSize;
            incoming = reused != null ? reused : newLabel(next);
            float widest = titleHalfWidth(incoming, width);
            for (TextView label : outgoing) widest = Math.max(widest, titleHalfWidth(label, width));
            float oldAperture = apertureHalf;
            apertureHalf = capsuleStyled ? width / 2f : Math.min(width / 2f, Math.max(dp(28),
                    widest + dp(TITLE_FEATHER_DP + TITLE_MASK_MARGIN_DP)));
            if (progress < 1f) apertureHalf = Math.min(width / 2f, Math.max(oldAperture, apertureHalf));
            float gap = dp(8);
            if (reused != null) {
                entryX = incoming.getTranslationX();
                entryScale = incoming.getScaleX();
            } else {
                entryScale = TITLE_EDGE_SCALE;
                float half = titleHalfWidth(incoming, width) * entryScale;
                entryX = direction * (apertureHalf + half + gap);
                // A new title starts beyond the entire visible strip. It
                // cannot overtake the outgoing titles, even during a reversal.
                for (TextView label : outgoing) {
                    float edge = label.getTranslationX() + direction
                            * (titleHalfWidth(label, width) * label.getScaleX() + half + gap);
                    entryX = direction > 0 ? Math.max(entryX, edge) : Math.min(entryX, edge);
                }
                incoming.setTranslationX(entryX);
                incoming.setScaleX(entryScale);
                incoming.setScaleY(entryScale);
                addView(incoming, labelParams());
            }
            startX = new float[outgoing.size()];
            endX = new float[outgoing.size()];
            startScale = new float[outgoing.size()];
            float left = -apertureHalf - gap, right = apertureHalf + gap;
            // Keep the relative order and leave enough room for every title.
            // Interpolating two non-overlapping arrangements cannot make the
            // captions collide in the middle.
            for (int i = outgoing.size() - 1; i >= 0; i--) {
                TextView label = outgoing.get(i);
                startX[i] = label.getTranslationX();
                startScale[i] = label.getScaleX();
                if (startX[i] >= entryX) continue;
                float half = titleHalfWidth(label, width) * TITLE_EDGE_SCALE;
                endX[i] = left - half;
                left = endX[i] - half - gap;
            }
            for (int i = 0; i < outgoing.size(); i++) {
                if (startX[i] < entryX) continue;
                float half = titleHalfWidth(outgoing.get(i), width) * TITLE_EDGE_SCALE;
                endX[i] = right + half;
                right = endX[i] + half + gap;
            }
            incoming.setAlpha(1f);
            setContentDescription(next);
            progress = 0f;
            invalidate();
        }

        void setMotionProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            if (incoming == null) return;
            // Never fade the whole word. Each glyph becomes transparent only
            // when its position crosses the stationary gradient.
            for (int i = 0; i < outgoing.size(); i++) {
                TextView label = outgoing.get(i);
                label.setTranslationX(startX[i] + (endX[i] - startX[i]) * progress);
                label.setAlpha(1f);
                float scale = startScale[i] + (TITLE_EDGE_SCALE - startScale[i]) * progress;
                label.setScaleX(scale);
                label.setScaleY(scale);
            }
            incoming.setTranslationX(entryX * (1f - progress));
            incoming.setAlpha(1f);
            float scale = entryScale + (1f - entryScale) * progress;
            incoming.setScaleX(scale);
            incoming.setScaleY(scale);
            if (progress >= 1f) finish();
            else postInvalidateOnAnimation();
        }

        void finish() {
            if (incoming != null) current = incoming;
            incoming = null;
            outgoing.clear();
            progress = 1f;
            for (int i = getChildCount() - 1; i >= 0; i--) {
                if (getChildAt(i) != current) removeViewAt(i);
            }
            if (current != null) {
                current.setAlpha(1f);
                current.setTranslationX(0f);
                current.setScaleX(1f);
                current.setScaleY(1f);
            }
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (capsuleStyled || incoming == null || w <= 0f || h <= 0f) {
                super.dispatchDraw(canvas);
                return;
            }
            // Fixed spatial alpha mask: transparent outside, opaque inside.
            // Its opacity never depends on the animation's elapsed time.
            float half = Math.min(w / 2f, apertureHalf);
            if (half <= 0f) {
                super.dispatchDraw(canvas);
                return;
            }
            float left = w / 2f - half, right = w / 2f + half;
            float span = right - left;
            float margin = Math.min(.06f, dp(TITLE_MASK_MARGIN_DP) / span);
            float edge = Math.min(.5f - margin, dp(TITLE_FEATHER_DP) / span);
            // Do not clip the glyphs against a hard fractional-pixel edge before
            // masking. Keep a fully transparent guard band and a gentle alpha
            // ramp so the last sliver of a glyph vanishes without a visible seam.
            int save = canvas.saveLayer(0f, 0f, w, h, null);
            super.dispatchDraw(canvas);
            mask.setShader(new android.graphics.LinearGradient(left, 0f, right, 0f,
                    new int[]{0x00ffffff, 0x00ffffff, 0x10ffffff, 0x80ffffff,
                            0xefffffff, 0xffffffff, 0xffffffff, 0xefffffff,
                            0x80ffffff, 0x10ffffff, 0x00ffffff, 0x00ffffff},
                    new float[]{0f, margin, margin + edge * .25f, margin + edge * .5f,
                            margin + edge * .75f, margin + edge, 1f - margin - edge,
                            1f - margin - edge * .75f, 1f - margin - edge * .5f,
                            1f - margin - edge * .25f, 1f - margin, 1f},
                    android.graphics.Shader.TileMode.CLAMP));
            // DST_IN must also cover the area outside the aperture, not just
            // its interior, so no unmasked glyph pixels survive at either edge.
            canvas.drawRect(0f, 0f, w, h, mask);
            mask.setShader(null);
            canvas.restoreToCount(save);
        }
    }

    /** Frame-driven header motion. Do not start a wall-clock animator before
     * the replacement page has been measured, or expensive capture work can
     * consume the whole animation before a single title frame is presented. */
    public static final class TitleMotion {
        private CharSequence target;
        private int size, lastTab = -1;
        private Runnable tick;
        private TitleView owner;
        private java.util.function.Consumer<Float> drivenFrame;

        public void show(TitleView view, CharSequence next, int nextSize, int tab) {
            show(view, next, nextSize, tab, new View[0], new boolean[0]);
        }

        public void show(TitleView view, CharSequence next, int nextSize, int tab,
                         View[] buttons, boolean[] visible) {
            show(view, next, nextSize, tab, buttons, visible, false);
        }

        /** Use the section morph clock for the header when supplied by a host. */
        public void show(TitleView view, CharSequence next, int nextSize, int tab,
                         View[] buttons, boolean[] visible, boolean driven) {
            int direction = lastTab >= 0 && tab < lastTab ? -1 : 1;
            lastTab = tab;
            boolean change = !TextUtils.equals(target, next) || size != nextSize;
            boolean same = !change;
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i].isEnabled() != visible[i]) same = false;
            }
            if (same) return;
            boolean first = target == null || !view.isAttachedToWindow();
            target = next;
            size = nextSize;
            stopMotion();
            if (first) {
                view.setText(next);
                view.setTextSize(nextSize);
                resetPage(view);
                for (int i = 0; i < buttons.length; i++) {
                    buttons[i].animate().cancel();
                    finishHeaderButton(buttons[i], visible[i]);
                }
                return;
            }
            if (change) view.begin(next, nextSize, direction);
            final float[] buttonAlpha = new float[buttons.length], buttonScale = new float[buttons.length];
            for (int i = 0; i < buttons.length; i++) {
                View button = buttons[i];
                button.animate().cancel();
                buttonAlpha[i] = button.getVisibility() == View.VISIBLE ? button.getAlpha() : 0f;
                buttonScale[i] = button.getVisibility() == View.VISIBLE ? button.getScaleX() : HEADER_SCALE;
                headerButtonInteraction(button, visible[i]);
                if (visible[i] || buttonAlpha[i] > 0f) button.setVisibility(View.VISIBLE);
            }
            java.util.function.Consumer<Float> frame = t -> {
                float p = t * t * (3f - 2f * t);
                view.setMotionProgress(p);
                for (int i = 0; i < buttons.length; i++) {
                    View button = buttons[i];
                    button.setAlpha(buttonAlpha[i] + ((visible[i] ? 1f : 0f) - buttonAlpha[i]) * p);
                    float scale = buttonScale[i] + ((visible[i] ? 1f : HEADER_SCALE) - buttonScale[i]) * p;
                    button.setScaleX(scale);
                    button.setScaleY(scale);
                    if (t >= 1f) finishHeaderButton(button, visible[i]);
                }
            };
            if (driven) {
                drivenFrame = frame;
                return;
            }
            owner = view;
            tick = new Runnable() {
                long lastFrame;
                float elapsed;
                @Override public void run() {
                    if (tick != this) return;
                    if (!view.isAttachedToWindow()) {
                        view.finish();
                        stopMotion();
                        return;
                    }
                    long now = android.os.SystemClock.uptimeMillis();
                    if (lastFrame != 0L) elapsed += Math.min(32L, Math.max(0L, now - lastFrame));
                    lastFrame = now;
                    float t = Math.min(1f, elapsed / HEADER_DURATION);
                    frame.accept(t);
                    if (t < 1f) view.postOnAnimation(this);
                    else {
                        tick = null;
                        owner = null;
                    }
                }
            };
            view.postOnAnimation(tick);
        }

        public void advance(float progress) {
            if (drivenFrame == null) return;
            float t = Math.max(0f, Math.min(1f, progress));
            drivenFrame.accept(t);
            if (t >= 1f) drivenFrame = null;
        }

        private void stopMotion() {
            drivenFrame = null;
            if (tick != null && owner != null) owner.removeCallbacks(tick);
            tick = null;
            owner = null;
        }

        public void cancel(TitleView view) {
            stopMotion();
            target = null;
            lastTab = -1;
            view.finish();
            resetPage(view);
        }
    }

    /** The same 24 dp reset glyph and 48 dp touch target as the weather editor. */
    public static final class ResetButton extends View {
        private final android.graphics.drawable.Drawable icon;
        private final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider;
        private boolean active;
        private float activeProgress;
        private android.animation.ValueAnimator activeAnimator;
        private final OriGramPressMotion pressMotion = new OriGramPressMotion(this);
        public ResetButton(android.content.Context context, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            icon = context.getDrawable(org.telegram.messenger.R.drawable.msg_reset).mutate();
            updateColors();
            setFocusable(true);
            setClickable(true);
            setContentDescription(org.telegram.messenger.OriGramSettingsStrings.ogText("effects_reset"));
        }
        private int color(int key) { return org.telegram.ui.ActionBar.Theme.getColor(key, provider); }
        public void setActive(boolean active) {
            if (this.active == active) return;
            this.active = active;
            if (activeAnimator != null) activeAnimator.cancel();
            float target = active ? 1f : 0f;
            if (!isAttachedToWindow() || !isShown()) {
                activeProgress = target;
                invalidate();
                return;
            }
            activeAnimator = android.animation.ValueAnimator.ofFloat(activeProgress, target);
            activeAnimator.setDuration(220L);
            activeAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            activeAnimator.addUpdateListener(a -> {
                activeProgress = (Float) a.getAnimatedValue();
                invalidate();
            });
            activeAnimator.start();
        }
        @Override public void setPressed(boolean pressed) {
            super.setPressed(pressed);
            if (pressMotion != null) pressMotion.setPressed(pressed && isEnabled());
        }
        @Override protected void onDetachedFromWindow() {
            if (activeAnimator != null) activeAnimator.cancel();
            activeAnimator = null;
            activeProgress = active ? 1f : 0f;
            pressMotion.reset();
            super.onDetachedFromWindow();
        }
        public void updateColors() {
            setBackground(org.telegram.ui.ActionBar.Theme.createSimpleSelectorRoundRectDrawable(dp(16),
                    android.graphics.Color.TRANSPARENT, color(org.telegram.ui.ActionBar.Theme.key_listSelector), 0xff000000));
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int size = dp(24), x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
            icon.setBounds(x, y, x + size, y + size);
            icon.setTint(androidx.core.graphics.ColorUtils.blendARGB(
                    color(org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteBlackText),
                    color(org.telegram.ui.ActionBar.Theme.key_featuredStickers_addButton), activeProgress));
            int save = pressMotion.begin(canvas, .12f);
            canvas.rotate(-30f * activeProgress, getWidth() / 2f, getHeight() / 2f);
            icon.draw(canvas);
            canvas.restoreToCount(save);
        }
    }

    /** Use the native morphing overlay, with its opaque fallback on standalone editors. */
    public static final class ResetMenu {
        private org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay overlay;
        public boolean isOpen() { return overlay != null && overlay.getVisibility() == View.VISIBLE; }

        public boolean handleBack(boolean invoked) {
            if (!isOpen()) return false;
            if (invoked) close(true);
            return true;
        }

        private void ensureOverlay(android.widget.FrameLayout parent, View button) {
            if (overlay != null && overlay.getParent() != parent) dispose();
            if (overlay == null) {
                overlay = new org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay(button.getContext());
                parent.addView(overlay, new android.widget.FrameLayout.LayoutParams(-1, -1));
            }
        }
        public void show(android.widget.FrameLayout parent, View button,
                         org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, String[] keys,
                         java.util.function.IntConsumer onSelect) {
            if (parent == null || !button.isAttachedToWindow()) return;
            ensureOverlay(parent, button);
            if (isOpen()) return;
            showOnOverlay(overlay, button, provider, keys, onSelect);
        }

        private static org.telegram.ui.ActionBar.SimpleButtonMenuHost resetHost(
                org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu, View button,
                org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            org.telegram.ui.ActionBar.SimpleButtonMenuHost host = new org.telegram.ui.ActionBar.SimpleButtonMenuHost(menu, null, provider) {
                @Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createMenuGlass(View owner) { return null; }
                @Override public void setMenuGlassFrostedProgress(float progress) {}
                @Override public boolean isMenuCentered() { return false; }
                @Override public int getMenuAnchorTint() { return org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogBackground, provider); }
            };
            host.setButton(button);
            return host;
        }

        /** Shared reset presentation for embedded editors and bottom sheets. */
        public static void showOnOverlay(org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu, View button,
                         org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, String[] keys,
                         java.util.function.IntConsumer onSelect) {
            if (menu == null || menu.getVisibility() == View.VISIBLE) return;
            org.telegram.ui.ActionBar.SimpleButtonMenuHost host = resetHost(menu, button, provider);
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup =
                    new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(button.getContext(), provider);
            for (int i = 0; i < keys.length; i++) {
                final int action = i;
                TextView row = resetRow(button, provider, org.telegram.messenger.OriGramSettingsStrings.ogText(keys[i]));
                row.setOnClickListener(v -> { menu.close(true); onSelect.accept(action); });
                popup.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
            }
            menu.open(host, popup);
        }
        /** Native long-click binding for standalone settings without a preview panel. */
        public void bindControl(android.widget.FrameLayout parent, View control,
                                org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, Runnable reset, Runnable section) {
            if (control == null || reset == null) return;
            control.setOnLongClickListener(anchor -> {
                if (!anchor.isAttachedToWindow() || (isOpen() && overlay.getParent() == parent)) return false;
                showControl(parent, new ResetTarget(anchor, reset), provider, section, null);
                return true;
            });
        }

        /** A tap resets only the anchor. Holding Reset reveals the wider scopes in the same popup. */
        public void showControl(android.widget.FrameLayout parent, ResetTarget target,
                                org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, Runnable section, Runnable all) {
            if (parent == null || !target.view.isAttachedToWindow()) return;
            ensureOverlay(parent, target.view);
            if (isOpen()) return;
            showControlOnOverlay(overlay, target, provider, section, all);
        }

        public static void showControlOnOverlay(org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu,
                                ResetTarget target, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider,
                                Runnable section, Runnable all) {
            if (menu == null || menu.getVisibility() == View.VISIBLE || !target.view.isAttachedToWindow()) return;
            View button = target.view;
            org.telegram.ui.ActionBar.SimpleButtonMenuHost host = resetHost(menu, button, provider);
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup =
                    new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(button.getContext(),
                            org.telegram.messenger.R.drawable.popup_fixed_alert2, provider,
                            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout.FLAG_USE_SWIPEBACK);
            TextView reset = resetRow(button, provider, org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Reset));
            reset.setOnClickListener(v -> { menu.close(true); target.reset.run(); });
            popup.addView(reset, new android.widget.LinearLayout.LayoutParams(-1, -2));
            if (section != null) {
                android.widget.LinearLayout scopes = new android.widget.LinearLayout(button.getContext());
                scopes.setOrientation(android.widget.LinearLayout.VERTICAL);
                TextView current = resetRow(button, provider, org.telegram.messenger.OriGramSettingsStrings.ogText("effects_reset_tab"));
                current.setOnClickListener(v -> { menu.close(true); section.run(); });
                scopes.addView(current, new android.widget.LinearLayout.LayoutParams(-1, -2));
                if (all != null) {
                    TextView every = resetRow(button, provider, org.telegram.messenger.OriGramSettingsStrings.ogText("effects_reset_all"));
                    every.setOnClickListener(v -> { menu.close(true); all.run(); });
                    scopes.addView(every, new android.widget.LinearLayout.LayoutParams(-1, -2));
                }
                int page = popup.addViewToSwipeBack(scopes);
                reset.setOnLongClickListener(v -> { popup.getSwipeBack().openForeground(page); return true; });
            }
            menu.open(host, popup);
        }

        private static TextView resetRow(View anchor, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, CharSequence label) {
            TextView row = new TextView(anchor.getContext());
            row.setText(label);
            row.setTextSize(15);
            row.setTypeface(AndroidUtilities.bold());
            row.setGravity(android.view.Gravity.CENTER);
            row.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteBlackText, provider));
            row.setMinHeight(dp(48)); row.setMinWidth(dp(190));
            row.setPadding(dp(14), dp(8), dp(14), dp(8));
            row.setBackground(org.telegram.ui.ActionBar.Theme.createSelectorDrawable(
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_listSelector, provider),
                    org.telegram.ui.ActionBar.Theme.RIPPLE_MASK_ALL));
            return row;
        }

        public void close(boolean animated) { if (isOpen()) overlay.close(animated); }
        public void dispose() {
            if (overlay == null) return;
            overlay.close(false);
            if (overlay.getParent() instanceof ViewGroup) ((ViewGroup) overlay.getParent()).removeView(overlay);
            overlay = null;
        }
    }
}
