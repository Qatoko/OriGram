package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.function.Consumer;

/** Header sheet: the opening gesture changes height, never the selected row. */
public final class OriGramQuickChatOverlay extends FrameLayout {
    private static final int HANDLE_HEIGHT = 24;
    private final FrameLayout host, surface;
    private final View anchor, dim, handle;
    private final OriGramQuickChatPanel panel;
    private final Runnable onDismiss;
    private final OriGramGestureFollow reveal;
    private final int[] anchorLocation = new int[2], hostLocation = new int[2];
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean closing, disposed, opened, handleDragging;
    private int panelTop, visibleHeight, samples;
    private float handleStartY, handleStartDistance, firstDistance;
    private long firstElapsed;
    private VelocityTracker velocityTracker;
    private ValueAnimator settle;

    public OriGramQuickChatOverlay(Context context, FrameLayout host, View anchor,
            Theme.ResourcesProvider provider, int account, ArrayList<OriGramQuickChatPanel.Entry> entries,
            boolean topics, Consumer<Long> onSelected, Runnable onDismiss) {
        super(context);
        this.host = host;
        this.anchor = anchor;
        this.onDismiss = onDismiss;
        setClipChildren(false);
        setClipToPadding(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        dim = new View(context);
        dim.setBackgroundColor(Color.BLACK);
        dim.setAlpha(0f);
        dim.setOnClickListener(v -> dismiss(true));
        addView(dim, new LayoutParams(-1, -1));
        panelTop = computeTop();

        surface = new FrameLayout(context);
        surface.setBackgroundColor(Theme.getColor(Theme.key_dialogBackground, provider));
        surface.setElevation(dp(6));
        surface.setClickable(true);
        surface.setVisibility(INVISIBLE);
        surface.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                if (visibleHeight <= 0 || view.getWidth() <= 0) outline.setEmpty();
                else outline.setRoundRect(0, 0, view.getWidth(), visibleHeight,
                        Math.min(dp(20), visibleHeight / 2f));
            }
        });
        surface.setClipToOutline(true);
        LayoutParams lp = new LayoutParams(panelWidth(host.getWidth()), -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = panelTop;
        addView(surface, lp);

        panel = new OriGramQuickChatPanel(context, provider, account, entries, topics, listHeight(host.getHeight()), id -> {
            if (opened && !closing && !handleDragging && settle == null && revealFraction() >= .999f) {
                onSelected.accept(id);
            }
        });
        LayoutParams content = new LayoutParams(-1, -2);
        content.bottomMargin = dp(HANDLE_HEIGHT);
        surface.addView(panel, content);
        handle = new View(context) {
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                final int color = Theme.getColor(Theme.key_sheet_scrollUp, provider);
                OriGramSheetMotion.drawHandle(canvas, handlePaint, getWidth() / 2f,
                        (getHeight() - dp(4)) / 2f, color, Color.alpha(color));
            }
        };
        handle.setBackgroundColor(Theme.getColor(Theme.key_dialogBackground, provider));
        handle.setOnTouchListener((v, event) -> onHandleTouch(event));
        surface.addView(handle, new LayoutParams(-1, dp(HANDLE_HEIGHT), Gravity.TOP));
        reveal = new OriGramGestureFollow(0f, .001f, this::render);
        surface.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> render(reveal.get()));
    }

    private float revealFraction() { return reveal.get(); }

    private int computeTop() {
        anchor.getLocationOnScreen(anchorLocation);
        host.getLocationOnScreen(hostLocation);
        return Math.max(0, anchorLocation[1] - hostLocation[1] + anchor.getHeight() + dp(4));
    }

    private int panelWidth(int width) {
        return Math.max(1, Math.min(dp(340), width - dp(24)));
    }

    private int listHeight(int height) {
        return Math.max(dp(52), Math.min(dp(280), height - panelTop - dp(114 + HANDLE_HEIGHT + OriGramPreviewEditor.TAB_HEIGHT - 36)));
    }

    private int fullHeight() {
        return Math.max(1, surface.getHeight() > 0 ? surface.getHeight()
                : listHeight(host.getHeight()) + dp(102 + HANDLE_HEIGHT + OriGramPreviewEditor.TAB_HEIGHT - 36));
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelTop = computeTop();
        LayoutParams lp = (LayoutParams) surface.getLayoutParams();
        int width = panelWidth(w);
        if (lp.width != width || lp.topMargin != panelTop) {
            lp.width = width;
            lp.topMargin = panelTop;
            surface.setLayoutParams(lp);
        }
        panel.setListHeight(listHeight(h));
    }

    public void attach() {
        host.addView(this, new FrameLayout.LayoutParams(-1, -1));
        bringToFront();
    }

    private void sample(MotionEvent event, float distance) {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain();
            firstDistance = distance;
            firstElapsed = Math.max(1L, event.getEventTime() - event.getDownTime());
            samples = 0;
        }
        // The handle itself moves during the drag. Measure in screen
        // coordinates so its translation cannot corrupt release velocity.
        MotionEvent screenEvent = MotionEvent.obtain(event);
        screenEvent.offsetLocation(event.getRawX() - event.getX(), event.getRawY() - event.getY());
        velocityTracker.addMovement(screenEvent);
        screenEvent.recycle();
        samples++;
    }

    private float endVelocity(MotionEvent event, float distance, boolean header) {
        sample(event, distance);
        velocityTracker.computeCurrentVelocity(1000, dp(8000));
        float velocity = velocityTracker.getYVelocity();
        // A very fast gesture can be recognized on its only MOVE event.
        if (header && samples <= 2 && distance >= firstDistance && event.getEventTime() - event.getDownTime() < 150
                && event.getEventTime() - event.getDownTime() - firstElapsed < 50
                && Math.abs(velocity) < dp(100)) {
            velocity = firstDistance * 1000f / firstElapsed;
        }
        clearVelocity();
        return Math.max(-dp(8000), Math.min(dp(8000), velocity));
    }

    private void clearVelocity() {
        if (velocityTracker != null) velocityTracker.recycle();
        velocityTracker = null;
        samples = 0;
    }

    private static float clamp(float value) { return Math.max(0f, Math.min(1f, value)); }

    public void track(float distance, MotionEvent event) {
        if (closing || disposed || opened) return;
        sample(event, distance);
        reveal.setTarget(clamp(distance / fullHeight()));
    }

    public void release(float distance, MotionEvent event) {
        if (closing || disposed || opened) return;
        float velocity = endVelocity(event, distance, true);
        final int height = fullHeight();
        float projected = distance + OriGramSheetMotion.attachmentTravel(velocity, height);
        // Keep short deliberate pulls convenient, but use velocity for flicks.
        settleTo(projected >= Math.min(dp(96), height * .35f), velocity);
    }

    private boolean onHandleTouch(MotionEvent event) {
        if (closing || disposed || !opened) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (settle != null) return true;
                handleDragging = true;
                clearVelocity();
                handleStartY = event.getRawY();
                handleStartDistance = reveal.get() * fullHeight();
                sample(event, handleStartDistance);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (handleDragging) {
                    float distance = handleStartDistance + event.getRawY() - handleStartY;
                    sample(event, distance);
                    reveal.setTarget(clamp(distance / fullHeight()));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (handleDragging) {
                    handleDragging = false;
                    float distance = handleStartDistance + event.getRawY() - handleStartY;
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                        float velocity = endVelocity(event, distance, false);
                        float projected = distance + OriGramSheetMotion.attachmentTravel(velocity, fullHeight());
                        settleTo(projected >= fullHeight() * .5f, velocity);
                    } else {
                        clearVelocity();
                        settleTo(true, 0f);
                    }
                }
                return true;
            default:
                return true;
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // Do not deliver a touch to hidden rows or rows moving into place.
        if (closing || !opened || settle != null && !handleDragging) return true;
        return super.dispatchTouchEvent(event);
    }

    private void render(float fraction) {
        if (disposed) return;
        visibleHeight = Math.round(surface.getHeight() * fraction);
        surface.setVisibility(fraction > 0f ? VISIBLE : INVISIBLE);
        surface.invalidateOutline();
        handle.setTranslationY(Math.max(0, visibleHeight - dp(HANDLE_HEIGHT)));
        surface.setAlpha(Math.min(1f, fraction * 4f));
        dim.setAlpha(.16f * fraction);
    }

    private void cancelSettle() {
        ValueAnimator old = settle;
        settle = null;
        if (old != null) old.cancel();
        reveal.stop();
    }

    private void settleTo(boolean open, float velocity) {
        if (disposed) return;
        cancelSettle();
        clearVelocity();
        handleDragging = false;
        boolean wasOpened = opened;
        closing = !open;
        opened = open;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (!open && wasOpened) panel.hideKeyboard();
        float from = reveal.get(), target = open ? 1f : 0f;
        if (Math.abs(target - from) <= .001f) {
            reveal.snap(target);
            if (open) setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            else dispose();
            return;
        }
        ValueAnimator animation = ValueAnimator.ofFloat(from, target);
        settle = animation;
        animation.setDuration(OriGramSheetMotion.settleDuration(Math.abs(target - from) * fullHeight(), velocity));
        animation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animation.addUpdateListener(a -> reveal.snap((float) a.getAnimatedValue()));
        animation.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animator) {
                if (settle != animation) return;
                settle = null;
                if (open) setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                else dispose();
            }
        });
        animation.start();
    }

    public void dismiss(boolean animated) {
        if (disposed || closing && animated) return;
        if (!animated) {
            if (opened) panel.hideKeyboard();
            dispose();
        } else {
            settleTo(false, 0f);
        }
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        cancelSettle();
        clearVelocity();
        if (getParent() == host) host.removeView(this);
        if (onDismiss != null) onDismiss.run();
    }

    @Override protected void onDetachedFromWindow() {
        cancelSettle();
        clearVelocity();
        if (!disposed) {
            disposed = true;
            if (onDismiss != null) onDismiss.run();
        }
        super.onDetachedFromWindow();
    }
}
