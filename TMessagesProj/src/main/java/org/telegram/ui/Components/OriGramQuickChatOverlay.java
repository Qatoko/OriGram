package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.function.Consumer;

/** The same header-to-list panel remains mounted through drag and release. */
public final class OriGramQuickChatOverlay extends FrameLayout {
    private final FrameLayout host;
    private final View anchor, dim;
    private final OriGramQuickChatPanel panel;
    private final Runnable onDismiss;
    private final OriGramGestureFollow reveal;
    private final Rect clip = new Rect();
    private final int[] anchorLocation = new int[2], hostLocation = new int[2], panelLocation = new int[2];
    private boolean closing, disposed, opened, tracking;
    private int panelTop;
    private float rawX, rawY;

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
        panel = new OriGramQuickChatPanel(context, provider, account, entries, topics, listHeight(host.getHeight()), onSelected);
        panel.setBackground(Theme.createRoundRectDrawable(dp(20), Theme.getColor(Theme.key_dialogBackground, provider)));
        panel.setElevation(dp(6));
        panel.setClickable(true);
        panel.setVisibility(INVISIBLE);
        LayoutParams lp = new LayoutParams(panelWidth(host.getWidth()), -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = panelTop;
        addView(panel, lp);
        reveal = new OriGramGestureFollow(0f, .001f, this::render);
        panel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> render(reveal.get()));
    }

    private int computeTop() {
        anchor.getLocationOnScreen(anchorLocation);
        host.getLocationOnScreen(hostLocation);
        return Math.max(0, anchorLocation[1] - hostLocation[1] + anchor.getHeight() + dp(4));
    }

    private int panelWidth(int width) {
        return Math.max(1, Math.min(dp(340), width - dp(24)));
    }

    private int listHeight(int height) {
        return Math.max(dp(52), Math.min(dp(280), height - panelTop - dp(114)));
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelTop = computeTop();
        LayoutParams lp = (LayoutParams) panel.getLayoutParams();
        int width = panelWidth(w);
        if (lp.width != width || lp.topMargin != panelTop) {
            lp.width = width;
            lp.topMargin = panelTop;
            panel.setLayoutParams(lp);
        }
        panel.setListHeight(listHeight(h));
    }

    public void attach() {
        host.addView(this, new FrameLayout.LayoutParams(-1, -1));
        bringToFront();
    }

    public void track(float distance, float x, float y) {
        if (closing || disposed || opened) return;
        rawX = x;
        rawY = y;
        tracking = true;
        int height = panel.getHeight() > 0 ? panel.getHeight() : listHeight(host.getHeight()) + dp(102);
        reveal.setTarget(Math.max(0f, Math.min(1f, distance / Math.max(1, height))));
        updateHover(reveal.get());
    }

    private long updateHover(float fraction) {
        if (!tracking || fraction <= 0f || panel.getHeight() <= 0) return panel.hoverAt(0, 0, false);
        panel.getLocationOnScreen(panelLocation);
        boolean inside = rawX >= panelLocation[0] && rawX < panelLocation[0] + panel.getWidth()
                && rawY >= panelLocation[1] && rawY < panelLocation[1] + panel.getHeight() * fraction;
        return panel.hoverAt(rawX, rawY, inside);
    }

    public long releaseTarget(float x, float y) {
        rawX = x;
        rawY = y;
        long id = updateHover(reveal.get());
        tracking = false;
        panel.hoverAt(0, 0, false);
        return id;
    }

    public void open() {
        if (closing || disposed) return;
        opened = true;
        tracking = false;
        panel.hoverAt(0, 0, false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        reveal.setTarget(1f);
    }

    private void render(float fraction) {
        if (disposed) return;
        int height = Math.round(panel.getHeight() * fraction);
        clip.set(0, 0, panel.getWidth(), height);
        panel.setClipBounds(fraction >= 1f ? null : clip);
        panel.setVisibility(fraction > 0f ? VISIBLE : INVISIBLE);
        panel.setAlpha(Math.min(1f, fraction * 4f));
        dim.setAlpha(.16f * fraction);
        if (tracking) updateHover(fraction);
        if (closing && fraction == 0f) dispose();
    }

    public void dismiss(boolean animated) {
        if (disposed || closing && animated) return;
        closing = true;
        tracking = false;
        panel.hoverAt(0, 0, false);
        if (opened) panel.hideKeyboard();
        if (!animated || reveal.get() <= .001f) dispose();
        else reveal.setTarget(0f);
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        reveal.stop();
        if (getParent() == host) host.removeView(this);
        if (onDismiss != null) onDismiss.run();
    }

    @Override protected void onDetachedFromWindow() {
        reveal.stop();
        if (!disposed) {
            disposed = true;
            if (onDismiss != null) onDismiss.run();
        }
        super.onDetachedFromWindow();
    }
}
