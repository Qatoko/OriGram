package org.telegram.ui.Components;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewParent;

/** Locks a carousel gesture to its initial axis, independent of scroll position. */
public class HorizontalGestureListView extends RecyclerListView {
    private static final int UNDECIDED = 0, HORIZONTAL = 1, VERTICAL = 2;
    private final int gestureSlop;
    private float downX, downY;
    private int gestureAxis = UNDECIDED;
    private int pointerId = -1;

    public HorizontalGestureListView(Context context) {
        super(context);
        gestureSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    protected boolean forceHorizontalGestureOwnership() {
        return false;
    }

    private void lockParent(boolean locked) {
        ViewParent parent = getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(locked);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pointerId = event.getPointerId(0);
            downX = event.getX();
            downY = event.getY();
            gestureAxis = UNDECIDED;
        } else if (action == MotionEvent.ACTION_MOVE && gestureAxis == UNDECIDED) {
            int index = event.findPointerIndex(pointerId);
            if (index >= 0) {
                float dx = Math.abs(event.getX(index) - downX);
                float dy = Math.abs(event.getY(index) - downY);
                if (Math.max(dx, dy) > gestureSlop) {
                    gestureAxis = dx > dy ? HORIZONTAL : VERTICAL;
                }
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP
                && event.getPointerId(event.getActionIndex()) == pointerId) {
            int index = event.getActionIndex() == 0 ? 1 : 0;
            pointerId = event.getPointerId(index);
            if (gestureAxis == UNDECIDED) {
                downX = event.getX(index);
                downY = event.getY(index);
            }
        }
        boolean finished = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (!finished) lockParent(forceHorizontalGestureOwnership() || gestureAxis != VERTICAL);
        boolean handled = super.dispatchTouchEvent(event);
        // RecyclerListView may release the parent's intercept lock during dispatch.
        // Restore it until UP/CANCEL, including when the carousel is already at an edge.
        if (finished || !handled && action == MotionEvent.ACTION_DOWN) {
            lockParent(false);
            gestureAxis = UNDECIDED;
            pointerId = -1;
        } else {
            lockParent(forceHorizontalGestureOwnership() || gestureAxis != VERTICAL);
        }
        return handled;
    }
}
