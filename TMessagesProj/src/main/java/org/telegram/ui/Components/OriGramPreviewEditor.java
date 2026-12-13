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

    // Shared moving selection capsule. The icon/label can still represent separate
    // state (e.g. the weather enabled dot) without painting a second selection.
    public static class TabStrip extends android.widget.LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.function.IntSupplier tint;
        private ValueAnimator animator;
        private float position, opacity;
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
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            position = positionAt(x);
            opacity = 1f;
            postInvalidateOnAnimation();
        }

        private boolean detectTabGesture(android.view.MotionEvent e) {
            if (vertical || getChildCount() == 0) return false;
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
            if (selecting && animate) {
                // A previous page morph may finish while the finger is down.
                // Remember its committed target without pulling the capsule away.
                target = index;
                return;
            }
            if (index == target && animate && ((animator != null && animator.isRunning())
                    || (Math.abs(position - end) < .001f && Math.abs(opacity - alpha) < .001f))) return;
            target = index;
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            if (!animate || !isLaidOut() || (opacity == 0f && index >= 0)) {
                if (!animate || !isLaidOut()) {
                    position = end; opacity = alpha; invalidate(); return;
                }
                position = end;
            }
            float from = position, fromAlpha = opacity;
            animator = selectionAnimator(null, a -> {
                float t = (Float) a.getAnimatedValue();
                position = from + (end - from) * t;
                opacity = fromAlpha + (alpha - fromAlpha) * t;
                invalidate();
            });
            animator.start();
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
                float radius = Math.min(dp(18), Math.min(right - left, bottom - top) / 2f);
                canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
            }
            super.dispatchDraw(canvas);
        }
        @Override protected void onDetachedFromWindow() {
            if (animator != null) { animator.cancel(); animator = null; }
            selecting = vertical = false;
            if (target >= 0) position = target;
            opacity = target >= 0 ? 1f : 0f;
            super.onDetachedFromWindow();
        }
    }

    /** Fixed-height standalone preview sheet. Only drag down when the inner
     * scrolling surface has reached its top. */
    public static final class Panel extends android.widget.LinearLayout {
        private final Runnable dismiss;
        private final java.util.function.BooleanSupplier blocked;
        private final int slop;
        private boolean tracking, dragging;
        private float x, y, lastY, offset;
        private View scrollTarget;
        private android.view.VelocityTracker velocity;

        public Panel(android.content.Context context, Runnable dismiss, java.util.function.BooleanSupplier blocked) {
            super(context);
            this.dismiss = dismiss;
            this.blocked = blocked;
            slop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
            setOrientation(VERTICAL);
            setClickable(true);
        }

        private void clearGesture() {
            tracking = dragging = false;
            scrollTarget = null;
            if (velocity != null) { velocity.recycle(); velocity = null; }
        }

        private void track(android.view.MotionEvent event) {
            if (velocity == null) return;
            android.view.MotionEvent raw = android.view.MotionEvent.obtain(event);
            raw.offsetLocation(event.getRawX() - event.getX(), event.getRawY() - event.getY());
            velocity.addMovement(raw);
            raw.recycle();
        }

        private void settle(float vy) {
            animate().cancel();
            animate().translationY(0f)
                    .setDuration(OriGramSheetMotion.settleDuration(getTranslationY(), vy))
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        }

        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            int type = event.getActionMasked();
            if (blocked.getAsBoolean()) { clearGesture(); return true; }
            float rawX = event.getRawX(), rawY = event.getRawY();
            if (type == android.view.MotionEvent.ACTION_DOWN) {
                clearGesture();
                tracking = true;
                x = rawX; y = lastY = rawY;
                scrollTarget = OriGramSheetMotion.scrollTargetAt(this, x, y);
                velocity = android.view.VelocityTracker.obtain();
                track(event);
                return super.dispatchTouchEvent(event);
            }
            if (!tracking) return super.dispatchTouchEvent(event);
            track(event);
            if (type == android.view.MotionEvent.ACTION_MOVE) {
                if (!dragging) {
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
                        animate().cancel();
                        offset = Math.max(0f, getTranslationY());
                        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                        cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        y = lastY;
                    }
                }
                lastY = rawY;
                if (dragging) {
                    setTranslationY(Math.max(0f, offset + rawY - y));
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
                clearGesture();
                if (moved && type == android.view.MotionEvent.ACTION_UP && OriGramSheetMotion.shouldDismiss(
                        getTranslationY(), vx, vy, OriGramSheetMotion.dismissThreshold(getHeight()))) {
                    dismiss.run();
                } else if (moved || getTranslationY() > 0f) settle(vy);
                if (moved) return true;
            }
            return super.dispatchTouchEvent(event);
        }

        @Override protected void onDetachedFromWindow() {
            clearGesture();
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

    /** Draw actual title glyphs on the hardware canvas. No bitmap or
     * destination-alpha layer is needed for either the slide or its mask. */
    public static final class TitleView extends TextView {
        private static final class TitleLayer {
            final String text;
            final float size, offset, alpha;
            TitleLayer(String text, float size, float offset, float alpha) {
                this.text = text; this.size = size; this.offset = offset; this.alpha = alpha;
            }
        }

        private final android.text.TextPaint ink = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final java.util.ArrayList<TitleLayer> outgoing = new java.util.ArrayList<>();
        private TitleLayer incoming;
        private CharSequence pendingText;
        private int pendingSize;
        private float progress = 1f, travel;

        public TitleView(android.content.Context context) {
            super(context);
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            setIncludeFontPadding(false);
        }

        private void prepareInk(float size) {
            ink.set(getPaint());
            ink.setShader(null);
            ink.setXfermode(null);
            ink.setColor(getCurrentTextColor());
            ink.setTextSize(size);
            ink.setTextAlign(Paint.Align.CENTER);
        }

        void begin(CharSequence next, int nextSize, int direction) {
            java.util.ArrayList<TitleLayer> previous = new java.util.ArrayList<>();
            if (incoming != null) {
                for (TitleLayer item : outgoing) {
                    float alpha = item.alpha * (1f - progress);
                    if (alpha > .025f) previous.add(new TitleLayer(item.text, item.size,
                            item.offset - travel * progress, alpha));
                }
                if (progress > .025f) previous.add(new TitleLayer(incoming.text, incoming.size,
                        travel * (1f - progress), progress));
            } else {
                previous.add(new TitleLayer(getText().toString(), getTextSize(), 0f, 1f));
            }
            outgoing.clear();
            // Rapid retargeting retains the visible layers, not a stale destination.
            outgoing.addAll(previous.subList(Math.max(0, previous.size() - 5), previous.size()));
            float px = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                    nextSize, getResources().getDisplayMetrics());
            incoming = new TitleLayer(next.toString(), px, 0f, 1f);
            pendingText = next;
            pendingSize = nextSize;
            travel = Math.min(dp(78), Math.max(dp(32), getWidth() * .36f)) * direction;
            progress = 0f;
            postInvalidateOnAnimation();
        }

        void setMotionProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            if (progress >= 1f) {
                if (pendingText != null) {
                    setText(pendingText);
                    setTextSize(pendingSize);
                    pendingText = null;
                }
                outgoing.clear();
                incoming = null;
            }
            postInvalidateOnAnimation();
        }

        private void drawTitle(Canvas canvas, TitleLayer item, float shift, float alpha) {
            float left = getPaddingLeft(), right = getWidth() - getPaddingRight();
            float width = right - left;
            if (alpha <= 0f || width <= 0f) return;
            prepareInk(item.size);
            CharSequence shown = TextUtils.ellipsize(item.text, ink, width, TextUtils.TruncateAt.END);
            int color = getCurrentTextColor();
            int opacity = Math.round(android.graphics.Color.alpha(color) * Math.min(1f, alpha));
            int full = (color & 0x00ffffff) | (opacity << 24);
            float edge = Math.min(.25f, dp(24) / width);
            // Fade only where glyphs approach the edges, directly in their paint.
            // At rest the mask is opaque, matching the native title exactly.
            int edgeOpacity = Math.round(opacity * (1f - 4f * progress * (1f - progress)));
            int faded = (color & 0x00ffffff) | (edgeOpacity << 24);
            ink.setAlpha(255);
            ink.setShader(new android.graphics.LinearGradient(left, 0f, right, 0f,
                    new int[]{faded, full, full, faded},
                    new float[]{0f, edge, 1f - edge, 1f}, android.graphics.Shader.TileMode.CLAMP));
            Paint.FontMetrics fm = ink.getFontMetrics();
            float baseline = (getHeight() + getPaddingTop() - getPaddingBottom()) / 2f
                    - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(shown.toString(), (left + right) / 2f + item.offset + shift, baseline, ink);
            ink.setShader(null);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (incoming == null) {
                super.onDraw(canvas);
                return;
            }
            int save = canvas.save();
            canvas.clipRect(getPaddingLeft(), 0, getWidth() - getPaddingRight(), getHeight());
            for (TitleLayer item : outgoing) {
                drawTitle(canvas, item, -travel * progress, item.alpha * (1f - progress));
            }
            drawTitle(canvas, incoming, travel * (1f - progress), progress);
            canvas.restoreToCount(save);
        }
    }

    /** One frame clock for the title and optional changing header actions. */
    public static final class TitleMotion {
        private CharSequence target;
        private int size, lastTab = -1;
        private ValueAnimator motion;

        public void show(TextView view, CharSequence next, int nextSize, int tab) {
            show(view, next, nextSize, tab, new View[0], new boolean[0]);
        }

        public void show(TextView view, CharSequence next, int nextSize, int tab,
                         View[] buttons, boolean[] visible) {
            // Indices follow the actual left-to-right tab strip, including in RTL.
            final int direction = lastTab >= 0 && tab < lastTab ? -1 : 1;
            lastTab = tab;
            boolean same = TextUtils.equals(target, next) && size == nextSize;
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i].isEnabled() != visible[i]) same = false;
            }
            if (same) return;
            boolean first = target == null || !view.isAttachedToWindow();
            boolean sizeChanged = size != nextSize;
            target = next;
            size = nextSize;
            stopMotion();
            view.animate().cancel();
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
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

            final boolean changeTitle = !TextUtils.equals(view.getText(), next)
                    || sizeChanged;
            final TitleView sharedTitle = view instanceof TitleView ? (TitleView) view : null;
            if (sharedTitle != null) {
                titleFrame(view, 1f, 0f);
                if (changeTitle) sharedTitle.begin(next, nextSize, direction);
            }
            final float titleAlpha = view.getAlpha(), titleOffset = view.getTranslationX();
            final float titleTravel = dp(8) * direction;
            final float[] buttonAlpha = new float[buttons.length], buttonScale = new float[buttons.length];
            for (int i = 0; i < buttons.length; i++) {
                View button = buttons[i];
                button.animate().cancel();
                buttonAlpha[i] = button.getVisibility() == View.VISIBLE ? button.getAlpha() : 0f;
                buttonScale[i] = button.getVisibility() == View.VISIBLE ? button.getScaleX() : HEADER_SCALE;
                headerButtonInteraction(button, visible[i]);
                if (visible[i] || buttonAlpha[i] > 0f) button.setVisibility(View.VISIBLE);
            }

            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            motion = animator;
            animator.setDuration(HEADER_DURATION);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            final boolean[] swapped = {false};
            animator.addUpdateListener(animation -> {
                float t = (Float) animation.getAnimatedValue();
                float out = ease(t / HEADER_SWAP);
                float in = ease((t - HEADER_SWAP) / (1f - HEADER_SWAP));
                if (sharedTitle != null) {
                    sharedTitle.setMotionProgress(t * t * (3f - 2f * t));
                } else if (changeTitle) {
                    if (t < HEADER_SWAP) {
                        titleFrame(view, titleAlpha * (1f - out), mix(titleOffset, -titleTravel, out));
                    } else {
                        if (!swapped[0]) {
                            swapped[0] = true;
                            view.setText(next);
                            view.setTextSize(nextSize);
                        }
                        titleFrame(view, in, mix(titleTravel, 0f, in));
                    }
                } else {
                    float p = ease(t);
                    titleFrame(view, mix(titleAlpha, 1f, p), mix(titleOffset, 0f, p));
                }
                for (int i = 0; i < buttons.length; i++) {
                    View button = buttons[i];
                    float p = t * t * (3f - 2f * t);
                    frame(button, mix(buttonAlpha[i], visible[i] ? 1f : 0f, p),
                            mix(buttonScale[i], visible[i] ? 1f : HEADER_SCALE, p));
                }
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (motion != animator) return;
                    motion = null;
                    if (sharedTitle != null) sharedTitle.setMotionProgress(1f);
                    else {
                        view.setText(next);
                        view.setTextSize(nextSize);
                    }
                    titleFrame(view, 1f, 0f);
                    for (int i = 0; i < buttons.length; i++) finishHeaderButton(buttons[i], visible[i]);
                }
            });
            // A tab change also measures and snapshots its new body. Start the
            // header clock after that traversal, not while the UI thread is busy.
            androidx.core.view.OneShotPreDrawListener.add(view, () -> view.postOnAnimation(() -> {
                if (motion == animator) animator.start();
            }));
            view.invalidate();
        }

        private static float ease(float t) {
            return CubicBezierInterpolator.DEFAULT.getInterpolation(Math.max(0f, Math.min(1f, t)));
        }

        private static float mix(float a, float b, float t) { return a + (b - a) * t; }

        private static void titleFrame(View view, float alpha, float offset) {
            view.setAlpha(alpha);
            view.setTranslationX(offset);
        }

        private static void frame(View view, float alpha, float scale) {
            view.setAlpha(alpha);
            view.setScaleX(scale);
            view.setScaleY(scale);
        }

        private void stopMotion() {
            ValueAnimator old = motion;
            motion = null;
            if (old != null) old.cancel();
        }

        public void cancel(TextView view) {
            stopMotion();
            target = null;
            lastTab = -1;
            if (view instanceof TitleView) ((TitleView) view).setMotionProgress(1f);
            resetPage(view);
        }
    }

    /** The same 24 dp reset glyph and 48 dp touch target as the weather editor. */
    public static final class ResetButton extends View {
        private final android.graphics.drawable.Drawable icon;
        private final org.telegram.ui.ActionBar.Theme.ResourcesProvider provider;
        private boolean active;
        public ResetButton(android.content.Context context, org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            icon = context.getDrawable(org.telegram.messenger.R.drawable.msg_reset).mutate();
            setBackground(org.telegram.ui.ActionBar.Theme.createSimpleSelectorRoundRectDrawable(dp(16),
                    android.graphics.Color.TRANSPARENT, color(org.telegram.ui.ActionBar.Theme.key_listSelector), 0xff000000));
            setFocusable(true);
            setClickable(true);
            setContentDescription(org.telegram.messenger.OriGramSettingsStrings.ogText("effects_reset"));
        }
        private int color(int key) { return org.telegram.ui.ActionBar.Theme.getColor(key, provider); }
        public void setActive(boolean active) { this.active = active; invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int size = dp(24), x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
            icon.setBounds(x, y, x + size, y + size);
            icon.setTint(color(active ? org.telegram.ui.ActionBar.Theme.key_featuredStickers_addButton
                    : org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteBlackText));
            icon.draw(canvas);
        }
    }

    /** Use the native morphing overlay, with its opaque fallback on standalone editors. */
    public static final class ResetMenu {
        private org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay overlay;
        public boolean isOpen() { return overlay != null && overlay.getVisibility() == View.VISIBLE; }
        public void show(android.widget.FrameLayout parent, View button,
                         org.telegram.ui.ActionBar.Theme.ResourcesProvider provider, String[] keys,
                         java.util.function.IntConsumer onSelect) {
            if (isOpen() || parent == null) return;
            if (overlay == null) {
                overlay = new org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay(button.getContext());
                parent.addView(overlay, new android.widget.FrameLayout.LayoutParams(-1, -1));
            }
            org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay menu = overlay;
            org.telegram.ui.ActionBar.SimpleButtonMenuHost host = new org.telegram.ui.ActionBar.SimpleButtonMenuHost(menu, null, provider) {
                @Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createMenuGlass(View owner) { return null; }
                @Override public void setMenuGlassFrostedProgress(float progress) {}
                @Override public boolean isMenuCentered() { return false; }
                @Override public int getMenuAnchorTint() { return org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogBackground, provider); }
            };
            host.setButton(button);
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup =
                    new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(button.getContext(), provider);
            for (int i = 0; i < keys.length; i++) {
                final int action = i;
                TextView row = new TextView(button.getContext());
                row.setText(org.telegram.messenger.OriGramSettingsStrings.ogText(keys[i]));
                row.setTextSize(15);
                row.setTypeface(AndroidUtilities.bold());
                row.setGravity(android.view.Gravity.CENTER);
                row.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteBlackText, provider));
                row.setMinHeight(dp(48)); row.setMinWidth(dp(190));
                row.setPadding(dp(14), dp(8), dp(14), dp(8));
                row.setBackground(org.telegram.ui.ActionBar.Theme.createSelectorDrawable(
                        org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_listSelector, provider),
                        org.telegram.ui.ActionBar.Theme.RIPPLE_MASK_ALL));
                row.setOnClickListener(v -> { menu.close(true); onSelect.accept(action); });
                popup.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
            }
            menu.open(host, popup);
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
