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

    public static final class TitleMotion {
        private CharSequence target;
        private int size, generation;

        public void show(TextView view, CharSequence next, int nextSize) {
            if (TextUtils.equals(target, next) && size == nextSize) return;
            boolean first = target == null || !view.isAttachedToWindow();
            target = next;
            size = nextSize;
            int request = ++generation;
            view.animate().cancel();
            if (first) {
                view.setText(next);
                view.setTextSize(nextSize);
                view.setAlpha(1f);
                view.setTranslationY(0f);
            } else if (TextUtils.equals(view.getText(), next)) {
                view.setTextSize(nextSize);
                spring(view, 260);
            } else {
                leave(view, 12, () -> {
                    if (generation != request || !view.isAttachedToWindow()) return;
                    view.setText(next);
                    view.setTextSize(nextSize);
                    view.setTranslationY(dp(12));
                    view.setAlpha(0f);
                    spring(view, 280);
                });
            }
        }

        public void cancel(TextView view) {
            generation++;
            target = null;
            view.animate().cancel();
            view.setAlpha(1f);
            view.setTranslationY(0f);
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
