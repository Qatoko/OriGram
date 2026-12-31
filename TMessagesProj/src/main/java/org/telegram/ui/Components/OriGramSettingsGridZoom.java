package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.RectF;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.OriGramMediaPickerSettings;
import org.telegram.utils.grid.GridZoomController;
import org.telegram.utils.grid.GridZoomGesture;

import java.util.ArrayList;
import java.util.function.IntPredicate;

/**
 * Stepped OriGram pinch for mixed settings grids. Real cards keep their own
 * aspect ratios and headers remain full span. Reflow uses the same physical
 * step, duration and easing as the gallery, not its square-tile geometry.
 */
public final class OriGramSettingsGridZoom implements GridZoomGesture.Callback {
    private final RecyclerListView list;
    private final GridLayoutManager grid;
    private final IntPredicate isTile;
    private final String key;
    private final SharedPreferences preferences;
    private float anchor, focusX, focusY;
    private ValueAnimator animation;
    private ViewTreeObserver.OnPreDrawListener pending;
    private final ArrayList<Motion> moving = new ArrayList<>();

    private static final class Motion {
        final View view;
        final int position;
        final float dx, dy, sx, sy;
        Motion(View view, int position, RectF before) {
            this.view = view;
            this.position = position;
            dx = before.left - view.getLeft();
            dy = before.top - view.getTop();
            sx = before.width() / Math.max(1, view.getWidth());
            sy = before.height() / Math.max(1, view.getHeight());
        }
        void apply(float t) {
            view.setPivotX(0);
            view.setPivotY(0);
            view.setTranslationX(dx * (1f - t));
            view.setTranslationY(dy * (1f - t));
            view.setScaleX(sx + (1f - sx) * t);
            view.setScaleY(sy + (1f - sy) * t);
        }
        void reset() {
            view.setTranslationX(0);
            view.setTranslationY(0);
            view.setScaleX(1);
            view.setScaleY(1);
            view.setPivotX(view.getWidth() / 2f);
            view.setPivotY(view.getHeight() / 2f);
        }
    }

    public static void install(RecyclerListView list, String section, IntPredicate isTile) {
        if (!(list.getLayoutManager() instanceof GridLayoutManager)) return;
        new OriGramSettingsGridZoom(list, section, isTile);
    }

    private OriGramSettingsGridZoom(RecyclerListView list, String section, IntPredicate isTile) {
        this.list = list;
        this.grid = (GridLayoutManager) list.getLayoutManager();
        this.isTile = isTile;
        key = "origram_settings_grid_columns_" + section;
        preferences = MessagesController.getGlobalMainSettings();
        int count = Math.max(OriGramMediaPickerSettings.MIN_COLUMNS,
                Math.min(OriGramMediaPickerSettings.MAX_COLUMNS, preferences.getInt(key, 3)));
        grid.setSpanCount(count);
        list.addOnItemTouchListener(new GridZoomGesture(list, this));
        list.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override public void onChildViewAttachedToWindow(View view) {}
            @Override public void onChildViewDetachedFromWindow(View view) {
                for (int i = moving.size() - 1; i >= 0; i--) {
                    if (moving.get(i).view == view) moving.remove(i).reset();
                }
            }
        });
        list.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { finish(); }
        });
        if (list.getAdapter() != null) {
            list.getAdapter().registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
                @Override public void onChanged() { finish(); }
                @Override public void onItemRangeChanged(int p, int n) { finish(); }
                @Override public void onItemRangeChanged(int p, int n, Object payload) { finish(); }
                @Override public void onItemRangeInserted(int p, int n) { finish(); }
                @Override public void onItemRangeRemoved(int p, int n) { finish(); }
                @Override public void onItemRangeMoved(int from, int to, int n) { finish(); }
            });
        }
    }

    @Override public boolean canStartPinch(float x, float y) {
        RecyclerView.Adapter adapter = list.getAdapter();
        if (adapter == null) return false;
        for (int i = 0; i < list.getChildCount(); i++) {
            int p = list.getChildAdapterPosition(list.getChildAt(i));
            if (p >= 0 && p < adapter.getItemCount() && isTile.test(p)) return true;
        }
        return false;
    }
    @Override public void onPinchCandidate() {
        list.stopScroll();
        list.cancelClickRunnables(true);
    }
    @Override public boolean onPinchBegin(float x, float y) {
        if (!canStartPinch(x, y)) return false;
        anchor = 0;
        focusX = x;
        focusY = y;
        return true;
    }
    @Override public void onPinch(float scale, float x, float y) {
        focusX = x;
        focusY = y;
    }
    @Override public void onPinchDistance(float distance) {
        if (list.isComputingLayout()) return;
        float step = AndroidUtilities.dp(GridZoomController.CLASSIC_STEP_DP);
        int current = grid.getSpanCount(), next = current;
        while (Math.abs(distance - anchor) >= step) {
            boolean spread = distance > anchor;
            int candidate = Math.max(OriGramMediaPickerSettings.MIN_COLUMNS,
                    Math.min(OriGramMediaPickerSettings.MAX_COLUMNS, next + (spread ? -1 : 1)));
            if (candidate == next) { anchor = distance; break; }
            next = candidate;
            anchor += spread ? step : -step;
        }
        if (next != current) reflow(next);
    }
    @Override public void onPinchEnd(float velocity) {}
    @Override public boolean onTouchDown() { finish(); return false; }
    @Override public void onTouchReleased() {}

    private void reflow(int count) {
        SparseArray<RectF> old = new SparseArray<>();
        int bestPosition = RecyclerView.NO_POSITION, offset = 0;
        float best = Float.MAX_VALUE;
        RecyclerView.Adapter adapter = list.getAdapter();
        if (adapter == null) return;
        if (list.getItemAnimator() != null) list.getItemAnimator().endAnimations();
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            int p = list.getChildAdapterPosition(v);
            if (p < 0 || p >= adapter.getItemCount()) continue;
            float x = v.getX(), y = v.getY();
            RectF rect = new RectF(x, y, x + v.getWidth() * v.getScaleX(), y + v.getHeight() * v.getScaleY());
            old.put(p, rect);
            if (isTile.test(p)) {
                float dx = rect.centerX() - focusX, dy = rect.centerY() - focusY;
                float d = dx * dx + dy * dy;
                if (d < best) {
                    best = d;
                    bestPosition = p;
                    offset = Math.round(rect.top) - list.getPaddingTop();
                }
            }
        }
        finish();
        grid.setSpanCount(count);
        grid.getSpanSizeLookup().invalidateSpanIndexCache();
        grid.getSpanSizeLookup().invalidateSpanGroupIndexCache();
        list.invalidateItemDecorations();
        if (bestPosition != RecyclerView.NO_POSITION) grid.scrollToPositionWithOffset(bestPosition, offset);
        preferences.edit().putInt(key, count).apply();
        OriGramMediaPickerSettings.tick(list);

        pending = () -> {
            removePending();
            if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return true;
            for (int i = 0; i < list.getChildCount(); i++) {
                View v = list.getChildAt(i);
                int p = list.getChildAdapterPosition(v);
                RectF rect = old.get(p);
                if (rect == null || v.getWidth() <= 0 || v.getHeight() <= 0) continue;
                Motion motion = new Motion(v, p, rect);
                moving.add(motion);
                motion.apply(0);
            }
            if (moving.isEmpty()) return true;
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            animation = animator;
            animator.setDuration(GridZoomController.CLASSIC_DURATION_MS);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                if (animation != a) return;
                float t = (float) a.getAnimatedValue();
                for (int i = moving.size() - 1; i >= 0; i--) {
                    Motion m = moving.get(i);
                    if (list.getChildAdapterPosition(m.view) != m.position) {
                        moving.remove(i).reset();
                    } else m.apply(t);
                }
                list.invalidate();
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (animation == a) finish();
                }
            });
            animator.start();
            return true;
        };
        list.getViewTreeObserver().addOnPreDrawListener(pending);
    }

    private void removePending() {
        if (pending == null) return;
        ViewTreeObserver observer = list.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnPreDrawListener(pending);
        pending = null;
    }
    private void finish() {
        removePending();
        ValueAnimator old = animation;
        animation = null;
        if (old != null) old.cancel();
        for (Motion m : moving) m.reset();
        moving.clear();
        list.invalidate();
    }
}
