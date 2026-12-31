package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** The shared OriGram discrete capsule, with optional live changes and a secondary marker. */
public class OriGramCapsuleSlider extends LinearLayout implements Theme.Colorable {
    private static final int RAIL_INSET_DP = 14;
    private static final int RAIL_BOTTOM_DP = 8;
    private static final int RAIL_HEIGHT_DP = 3;
    private final Theme.ResourcesProvider provider;
    private String title;
    private int labelIcon;
    private final IntFunction<CharSequence> formatter;
    private final IntConsumer listener;
    private final boolean live;
    private final boolean dialogSurface;
    private final Track track;
    private final StepButton previous, next;
    private final TextView label;
    private final OriGramValueText value;
    private int renderedIndex;
    private int min, max = 1, index, committed;
    private boolean dragging;
    private float downX, downY, lastDragX, dragFraction;
    private float displayed = Float.NaN, target = Float.NaN, marker = -1f, markerTarget = -1f;
    private ValueAnimator progressAnimator, markerAnimator;
    private final OriGramGestureFollow progressFollow = new OriGramGestureFollow(0f, .0005f, this::setDisplayedProgress);

    private void setDisplayedProgress(float progress) {
        displayed = progress;
        invalidateIndicators();
    }

    public OriGramCapsuleSlider(Context context, Theme.ResourcesProvider provider, String title,
                                IntFunction<CharSequence> formatter, IntConsumer listener,
                                boolean live, boolean dialogSurface) {
        super(context);
        this.provider = provider;
        this.title = title;
        this.formatter = formatter;
        this.listener = listener;
        this.live = live;
        this.dialogSurface = dialogSurface;
        setOrientation(HORIZONTAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setGravity(Gravity.CENTER_VERTICAL);
        previous = new StepButton(context, -1);
        next = new StepButton(context, 1);
        track = new Track(context);
        addView(previous, new LinearLayout.LayoutParams(dp(42), dp(OriGramSettingsCapsules.DROPDOWN_MIN_HEIGHT_DP)));
        addView(track, new LinearLayout.LayoutParams(0, -2, 1f));
        addView(next, new LinearLayout.LayoutParams(dp(42), dp(OriGramSettingsCapsules.DROPDOWN_MIN_HEIGHT_DP)));
        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(VERTICAL);
        labels.setGravity(Gravity.CENTER);
        labels.setPadding(dp(6), dp(4), dp(6), dp(14));
        labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        track.addView(labels, LayoutHelper.createFrame(-1, -2, Gravity.CENTER));
        label = new TextView(context);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(OriGramSettingsCapsules.CONTROL_TITLE_SP);
        label.setTypeface(AndroidUtilities.bold());
        label.setMaxLines(2);
        label.setText(title);
        labels.addView(label, new LinearLayout.LayoutParams(-1, -2));
        value = new OriGramValueText(context);
        value.setGravity(Gravity.CENTER);
        value.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        value.setMaxLines(2);
        labels.addView(value, new LinearLayout.LayoutParams(-1, -2));
        updateColors();
    }

    TextView[] morphLabels() { return new TextView[]{label, value}; }

    /** Compact paired settings keep the same track and step controls. */
    public void setCompact(boolean compact) {
        for (View step : new View[]{previous, next}) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) step.getLayoutParams();
            lp.width = dp(compact ? 30 : 42);
            step.setLayoutParams(lp);
        }
        label.setTextSize(compact ? OriGramSettingsCapsules.CONTROL_VALUE_SP : OriGramSettingsCapsules.CONTROL_TITLE_SP);
    }

    /** A single-track editor can omit the two step buttons without changing other sliders. */
    public void setStepButtonsVisible(boolean visible) {
        previous.setVisibility(visible ? VISIBLE : GONE);
        next.setVisibility(visible ? VISIBLE : GONE);
    }

    public void setCaption(String title) {
        if (this.title.equals(title)) return;
        this.title = title;
        label.setText(title);
        if (labelIcon != 0) OriGramInlineLabelIcon.apply(label, labelIcon);
        previous.updateDescription();
        next.updateDescription();
        render();
    }

    /** Optional inline icon, used by weather settings without affecting other sliders. */
    public void setLabelIcon(int resId) {
        labelIcon = resId;
        OriGramInlineLabelIcon.apply(label, resId);
    }

    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private int color(int key) { return Theme.getColor(key, provider); }
    private int surface() {
        return OriGramSettingsCapsules.controlSurfaceColor(provider);
    }
    private int accent() { return OriGramSettingsCapsules.selectionLabelColor(provider, true); }
    private int neutralIndicator() { return OriGramSettingsCapsules.secondaryTextColor(provider); }
    private float visualProgress() {
        return Float.isNaN(displayed) ? OriGramSliderStyle.fraction(min, max, index) : displayed;
    }
    private int indicatorColor() { return accent(); }
    private void invalidateIndicators() {
        track.invalidate();
        previous.invalidate();
        next.invalidate();
    }
    private int clamp(int v) { return Math.max(min, Math.min(max, v)); }

    /** Refresh from the model. Deferred sliders keep their preview while a finger is down. */
    public void setState(int min, int max, int index) {
        if (dragging && !live) return;
        this.min = min;
        this.max = Math.max(min, max);
        this.index = committed = clamp(index);
        render();
    }

    public void setMarker(float fraction) {
        float next = !Float.isFinite(fraction) || fraction < 0f ? -1f : Math.min(1f, fraction);
        if (next == markerTarget) {
            if (markerAnimator != null && (!isEnabled() || !OriGramPressMotion.canAnimate(this))) {
                cancelMarkerAnimation();
                marker = markerTarget;
                track.invalidate();
            }
            return;
        }
        markerTarget = next;
        cancelMarkerAnimation();
        if (marker < 0f || next < 0f || !isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            marker = next;
            track.invalidate();
            return;
        }
        markerAnimator = ValueAnimator.ofFloat(marker, next);
        markerAnimator.setDuration(300);
        markerAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        markerAnimator.addUpdateListener(a -> {
            if (markerAnimator != a) return;
            marker = (Float) a.getAnimatedValue();
            track.invalidate();
        });
        markerAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (markerAnimator == animation) markerAnimator = null;
            }
        });
        markerAnimator.start();
    }

    private void cancelMarkerAnimation() {
        ValueAnimator old = markerAnimator;
        markerAnimator = null;
        if (old != null) old.cancel();
    }

    private void cancelProgressAnimation() {
        ValueAnimator old = progressAnimator;
        progressAnimator = null;
        if (old != null) old.cancel();
    }

    public boolean isDragging() { return dragging; }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (track == null) return;
        if (!enabled) settleMotion();
        track.setEnabled(enabled);
        previous.setEnabled(enabled);
        next.setEnabled(enabled);
        setAlpha(enabled ? 1f : .45f);
    }

    private void render() {
        CharSequence text = formatter.apply(index);
        value.setValue(text, Integer.compare(index, renderedIndex), !dragging && isEnabled());
        renderedIndex = index;
        previous.invalidate();
        next.invalidate();
        track.setContentDescription(title + ": " + text);
        float fraction = OriGramSliderStyle.fraction(min, max, index);
        if (Float.isNaN(displayed) || !isEnabled() || !OriGramPressMotion.canAnimate(this)) {
            cancelProgressAnimation();
            progressFollow.stop();
            displayed = target = fraction;
        } else if (target != fraction) {
            cancelProgressAnimation();
            target = fraction;
            if (dragging) {
                progressFollow.setTarget(fraction);
                track.invalidate();
                return;
            }
            progressFollow.stop();
            progressAnimator = ValueAnimator.ofFloat(displayed, fraction);
            progressAnimator.setDuration(220);
            progressAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            progressAnimator.addUpdateListener(a -> {
                if (progressAnimator != a) return;
                setDisplayedProgress((Float) a.getAnimatedValue());
            });
            progressAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (progressAnimator == animation) progressAnimator = null;
                }
            });
            progressAnimator.start();
        }
        track.invalidate();
    }

    private void settleMotion() {
        track.cancelGesture();
        progressFollow.stop();
        cancelProgressAnimation();
        cancelMarkerAnimation();
        displayed = target = OriGramSliderStyle.fraction(min, max, index);
        marker = markerTarget;
        value.setValue(formatter.apply(index), 0, false);
        invalidateIndicators();
    }

    /** Give the discrete value animation ownership after a drag finishes. */
    private void finishDragMotion() {
        dragging = false;
        progressFollow.stop();
        target = Float.NaN;
        render();
    }

    private void preview(int requested) {
        int next = clamp(requested);
        if (index == next) return;
        index = next;
        render();
        if (live) commit();
    }

    private void commit() {
        if (index != committed) {
            committed = index;
            listener.accept(index);
        }
    }

    private void step(int direction) {
        if (!isEnabled()) return;
        track.cancelGesture();
        if (!OriGramSliderStyle.canStep(min, max, index, direction)) return;
        preview(index + direction);
        commit();
        track.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
    }

    @Override public void updateColors() {
        int surface = surface(), text = color(Theme.key_windowBackgroundWhiteBlackText);
        setBackground(Theme.createRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), surface));
        label.setTextColor(text);
        value.setTextColor(OriGramSettingsCapsules.secondaryTextColor(text, surface));
        previous.updateColors();
        next.updateColors();
        track.invalidate();
    }

    @Override public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhite);
        colors.add(Theme.key_windowBackgroundGray);
        colors.add(Theme.key_dialogBackground);
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
        colors.add(Theme.key_featuredStickers_addButton);
        colors.add(Theme.key_listSelector);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        render();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && track != null && value != null) settleMotion();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && track != null && value != null) settleMotion();
    }

    @Override protected void onDetachedFromWindow() {
        track.cancelGesture();
        progressFollow.stop();
        cancelProgressAnimation();
        cancelMarkerAnimation();
        displayed = target = Float.NaN;
        marker = markerTarget;
        dragging = false;
        index = committed;
        super.onDetachedFromWindow();
    }

    private final class StepButton extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int direction;
        private float pressProgress;
        private ValueAnimator pressAnimator;
        private float sideDownX, sideDownY;
        private boolean forwardDrag;
        StepButton(Context context, int direction) {
            super(context);
            this.direction = direction;
            setFocusable(true);
            setClickable(true);
            updateDescription();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setOnClickListener(v -> step(direction));
        }
        void updateDescription() {
            setContentDescription(title + (direction < 0 ? ": −" : ": +"));
        }
        /** A tap is still a step; a horizontal drag starting on either side belongs to the rail. */
        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                forwardDrag = false;
                sideDownX = event.getX();
                sideDownY = event.getY();
            }
            if (isEnabled() && !forwardDrag && action == MotionEvent.ACTION_MOVE
                    && Math.abs(event.getX() - sideDownX) > track.slop
                    && Math.abs(event.getX() - sideDownX) > Math.abs(event.getY() - sideDownY)) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);
                cancel.recycle();
                forwardDrag = true;
                track.beginTracking(sideDownX + getLeft() - track.getLeft(), sideDownY + getTop() - track.getTop());
            }
            if (forwardDrag) {
                MotionEvent local = MotionEvent.obtain(event);
                local.offsetLocation(getLeft() - track.getLeft(), getTop() - track.getTop());
                try {
                    track.onTouchEvent(local);
                } finally {
                    local.recycle();
                }
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) forwardDrag = false;
                return true;
            }
            return super.onTouchEvent(event);
        }
        @Override public CharSequence getAccessibilityClassName() {
            return android.widget.Button.class.getName();
        }
        void updateColors() {
            paint.setColor(indicatorColor());
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(surface());
            shape.setCornerRadius(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP));
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(0xffffffff);
            mask.setCornerRadius(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP));
            setBackground(new RippleDrawable(ColorStateList.valueOf(color(Theme.key_listSelector)), shape, mask));
            invalidate();
        }
        @Override public void setPressed(boolean pressed) {
            boolean changed = pressed != isPressed();
            super.setPressed(pressed && isEnabled());
            if (!isEnabled()) {
                resetPressAnimation();
                return;
            }
            if (!changed) return;
            cancelPressAnimation();
            float target = pressed ? 1f : 0f;
            if (!OriGramPressMotion.canAnimate(this)) {
                pressProgress = target;
                invalidate();
                return;
            }
            pressAnimator = ValueAnimator.ofFloat(pressProgress, target);
            pressAnimator.setDuration(pressed ? 100L : 180L);
            pressAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            pressAnimator.addUpdateListener(a -> {
                if (pressAnimator != a) return;
                pressProgress = (Float) a.getAnimatedValue();
                invalidate();
            });
            pressAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (pressAnimator == animation) pressAnimator = null;
                }
            });
            pressAnimator.start();
        }
        private void cancelPressAnimation() {
            ValueAnimator old = pressAnimator;
            pressAnimator = null;
            if (old != null) old.cancel();
        }

        private void resetPressAnimation() {
            super.setPressed(false);
            cancelPressAnimation();
            pressProgress = 0f;
            invalidate();
        }

        @Override public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            if (!enabled) resetPressAnimation();
        }

        @Override protected void onDetachedFromWindow() {
            resetPressAnimation();
            super.onDetachedFromWindow();
        }
        @Override protected void onDraw(Canvas canvas) {
            paint.setColor(isEnabled() && OriGramSliderStyle.canStep(min, max, index, direction)
                    ? indicatorColor() : neutralIndicator());
            float x = getWidth() / 2f + direction * dp(2) * pressProgress;
            float y = getHeight() / 2f;
            float scale = 1f - .14f * pressProgress;
            path.rewind();
            path.moveTo(x - direction * dp(3) * scale, y - dp(5) * scale);
            path.lineTo(x + direction * dp(2) * scale, y);
            path.lineTo(x - direction * dp(3) * scale, y + dp(5) * scale);
            canvas.drawPath(path, paint);
        }
    }

    private final class Track extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int slop;
        private boolean tracking;
        Track(Context context) {
            super(context);
            setMinimumHeight(dp(OriGramSettingsCapsules.DROPDOWN_MIN_HEIGHT_DP));
            setWillNotDraw(false);
            setClickable(true);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            // The parent capsule provides the same neutral background as every
            // other setting. Only the thin rail represents the current value.
            float left = railInset();
            float right = getWidth() - left;
            if (right <= left) return;
            float bottom = getHeight() - dp(RAIL_BOTTOM_DP);
            float top = bottom - dp(RAIL_HEIGHT_DP);
            int railColor = OriGramSettingsCapsules.sectionSurfaceColor(provider);
            paint.setColor(railColor != surface() ? railColor : neutralIndicator());
            drawRail(canvas, left, right, top, bottom);
            // Draw the exact animated fraction, with no minimum accent segment.
            float progress = Math.max(0f, Math.min(1f, visualProgress()));
            if (progress > 0f) {
                paint.setColor(indicatorColor());
                drawRail(canvas, left, left + (right - left) * progress, top, bottom);
            }
            // Keep the existing independent reference value visible without
            // covering the main progress (ambient brightness / font default).
            if (marker > 0f) {
                paint.setColor(color(Theme.key_windowBackgroundWhiteBlackText));
                drawRail(canvas, left, left + (right - left) * Math.min(1f, marker),
                        top - dp(4), top - dp(2));
            }
        }

        private void drawRail(Canvas canvas, float left, float right, float top, float bottom) {
            if (right <= left) return;
            float radius = Math.min((bottom - top) / 2f, (right - left) / 2f);
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
        }

        private float railInset() {
            return Math.min(dp(RAIL_INSET_DP), getWidth() / 4f);
        }

        private void beginTracking(float x, float y) {
            tracking = true;
            downX = lastDragX = x;
            downY = y;
            dragFraction = OriGramSliderStyle.fraction(min, max, index);
            dragging = false;
        }

        private void moveRelative(float x) {
            float width = getWidth() - 2f * railInset();
            dragFraction = OriGramSliderStyle.relativeFraction(dragFraction, x - lastDragX, width);
            lastDragX = x;
            preview(OriGramSliderStyle.valueAt(min, max, dragFraction));
        }
        private void cancelGesture() {
            if (!tracking) return;
            tracking = false;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            index = committed;
            finishDragMotion();
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if (!isEnabled()) return false;
            // A second pointer cancels the entire stream, including its final UP.
            if (!tracking && event.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    beginTracking(event.getX(), event.getY());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && Math.abs(event.getX() - downX) > slop
                            && Math.abs(event.getX() - downX) > Math.abs(event.getY() - downY)) {
                        dragging = true;
                        cancelProgressAnimation();
                        if (OriGramPressMotion.canAnimate(OriGramCapsuleSlider.this)) {
                            progressFollow.snap(Float.isNaN(displayed) ? 0f : displayed);
                            if (!Float.isNaN(target)) progressFollow.setTarget(target);
                        }
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) moveRelative(event.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                    tracking = false;
                    boolean apply = dragging;
                    if (apply) moveRelative(event.getX());
                    else index = committed;
                    if (dragging) finishDragMotion();
                    else render();
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if (apply) {
                        commit();
                        performClick();
                        sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    cancelGesture();
                    return true;
            }
            return super.onTouchEvent(event);
        }
        @Override public boolean performClick() { super.performClick(); return true; }
        @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                step(keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                return true;
            }
            return super.onKeyDown(keyCode, event);
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.SeekBar");
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, min, max, index));
            if (!isEnabled()) return;
            if (index > min) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
            if (index < max) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
            if (Build.VERSION.SDK_INT >= 24) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        }
        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (!isEnabled()) return false;
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
                step(action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1);
                return true;
            }
            if (Build.VERSION.SDK_INT >= 24 && action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && args != null) {
                float progress = args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, Float.NaN);
                if (!Float.isFinite(progress)) return false;
                cancelGesture();
                preview(Math.round(progress));
                commit();
                return true;
            }
            return super.performAccessibilityAction(action, args);
        }
    }
}
