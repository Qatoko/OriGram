package org.telegram.ui.Components;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.utils.settings.SharedSettings.RoundVideoDoubleTap;

/** Shared gesture recognition for the real round camera and its simulated preview. */
public final class OriGramCameraGestures {
    public interface Callback {
        boolean enabled();
        void action(RoundVideoDoubleTap action);
        void pinchStart();
        void pinch(float scale);
        void pinchEnd();
    }
    private final View view;
    private final Callback callback;
    private final int slop, doubleSlop;
    private final Runnable pendingTap;
    private RoundVideoDoubleTap single, doubleTap, up, down, left, right;
    private float x, y, lastX, lastY, initialDistance;
    private long lastTap = -1L;
    private boolean multi, pinch, tracking, moved;
    private int p1 = -1, p2 = -1;

    public OriGramCameraGestures(View view, Callback callback) {
        this.view = view; this.callback = callback;
        pendingTap = () -> {
            lastTap = -1L;
            if (this.callback.enabled() && single != RoundVideoDoubleTap.NONE) this.callback.action(single);
        };
        ViewConfiguration config = ViewConfiguration.get(view.getContext());
        slop = config.getScaledTouchSlop(); doubleSlop = config.getScaledDoubleTapSlop();
        reload();
    }
    public void reload() {
        reset();
        single = SharedSettings.roundVideoSingleTap.get();
        doubleTap = SharedSettings.roundVideoDoubleTap.get();
        up = SharedSettings.roundVideoSwipeUp.get(); down = SharedSettings.roundVideoSwipeDown.get();
        left = SharedSettings.roundVideoSwipeLeft.get(); right = SharedSettings.roundVideoSwipeRight.get();
    }
    public void reset() {
        view.removeCallbacks(pendingTap); lastTap = -1L;
        multi = pinch = tracking = moved = false; p1 = p2 = -1;
    }
    public boolean onTouch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            tracking = callback.enabled(); multi = pinch = moved = false;
            x = e.getX(); y = e.getY();
            return true;
        }
        if (!tracking) return true;
        if (!callback.enabled()) { reset(); return true; }
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            multi = true; view.removeCallbacks(pendingTap); lastTap = -1L;
            if (e.getPointerCount() == 2 && !pinch) {
                p1 = e.getPointerId(0); p2 = e.getPointerId(1);
                initialDistance = distance(e, 0, 1);
                pinch = initialDistance > 0f;
                if (pinch) callback.pinchStart();
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (pinch) {
                int a = e.findPointerIndex(p1), b = e.findPointerIndex(p2);
                if (a >= 0 && b >= 0) callback.pinch(distance(e,a,b)/initialDistance);
                else endPinch();
            } else if (Math.hypot(e.getX()-x,e.getY()-y)>slop) {
                moved=true; view.removeCallbacks(pendingTap); lastTap=-1L;
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP && pinch) {
            int id = e.getPointerId(e.getActionIndex());
            if (id == p1 || id == p2) endPinch();
        } else if (action == MotionEvent.ACTION_CANCEL) {
            endPinch(); reset();
        } else if (action == MotionEvent.ACTION_UP) {
            endPinch(); tracking = false;
            if (multi) return true;
            float dx = e.getX()-x, dy = e.getY()-y;
            float travel = (float)Math.hypot(dx,dy);
            if (travel >= Math.max(slop*2, AndroidUtilities.dp(32))) {
                view.removeCallbacks(pendingTap); lastTap = -1L;
                callback.action(Math.abs(dx)>Math.abs(dy) ? (dx>0?right:left) : (dy>0?down:up));
            } else if (!moved && travel <= slop && e.getEventTime()-e.getDownTime() <= ViewConfiguration.getLongPressTimeout()) {
                long now = e.getEventTime();
                if (doubleTap == RoundVideoDoubleTap.NONE) callback.action(single);
                else if (lastTap >= 0L && now-lastTap <= ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(e.getX()-lastX,e.getY()-lastY) <= doubleSlop) {
                    view.removeCallbacks(pendingTap); lastTap = -1L; callback.action(doubleTap);
                } else {
                    if (lastTap >= 0L) { view.removeCallbacks(pendingTap); pendingTap.run(); }
                    lastTap = now; lastX = e.getX(); lastY = e.getY();
                    view.postDelayed(pendingTap, ViewConfiguration.getDoubleTapTimeout());
                }
            } else { view.removeCallbacks(pendingTap); lastTap = -1L; }
        }
        return true;
    }
    public boolean isPinching() { return pinch; }

    private void endPinch() { if (pinch) { pinch = false; callback.pinchEnd(); } }
    private static float distance(MotionEvent e,int a,int b) { return (float)Math.hypot(e.getX(a)-e.getX(b),e.getY(a)-e.getY(b)); }
}
