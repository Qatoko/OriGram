package org.telegram.ui.Components;

import android.view.View;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Render-only follower for ItemTouchHelper reordering. The callback first lets
 * the native helper apply its raw coordinates (and evaluate any drop logic),
 * then adjusts the selected item's displayed translation. Native recovery
 * keeps its own destination; the remaining visual offset decays to zero.
 */
public final class OriGramReorderFollow implements View.OnAttachStateChangeListener {
    private RecyclerView list;
    private View view;
    private boolean recovering;
    private float lastX, lastY;
    private final OriGramGestureFollow x = new OriGramGestureFollow(0f, .5f, value -> redraw());
    private final OriGramGestureFollow y = new OriGramGestureFollow(0f, .5f, value -> redraw());

    private void redraw() {
        if (list != null && list.isAttachedToWindow()) list.invalidate();
    }

    public void draw(RecyclerView recycler, RecyclerView.ViewHolder holder,
                     float dx, float dy, int state, boolean active) {
        if (state != ItemTouchHelper.ACTION_STATE_DRAG) return;
        View item = holder.itemView;
        if (!item.isAttachedToWindow()) {
            clear(holder);
            return;
        }
        float rawX = item.getLeft() + dx;
        float rawY = item.getTop() + dy;
        if (active) {
            if (view != item || recovering) {
                reset();
                list = recycler;
                view = item;
                item.addOnAttachStateChangeListener(this);
                x.snap(rawX);
                y.snap(rawY);
            }
            x.setTarget(rawX);
            y.setTarget(rawY);
            lastX = x.get();
            lastY = y.get();
        } else {
            if (view != item) return;
            if (!recovering) {
                recovering = true;
                x.snap(lastX - rawX);
                y.snap(lastY - rawY);
                x.setTarget(0f);
                y.setTarget(0f);
            }
            lastX = rawX + x.get();
            lastY = rawY + y.get();
        }
        item.setTranslationX(lastX - item.getLeft());
        item.setTranslationY(lastY - item.getTop());
    }

    public void clear(RecyclerView.ViewHolder holder) {
        if (holder != null && holder.itemView == view) reset();
    }

    public void reset() {
        x.stop();
        y.stop();
        if (view != null) view.removeOnAttachStateChangeListener(this);
        view = null;
        list = null;
        recovering = false;
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        if (v == view) reset();
    }
}
