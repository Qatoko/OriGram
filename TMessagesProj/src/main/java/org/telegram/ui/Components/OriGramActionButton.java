package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import java.util.HashSet;

/** Centered settings action. The shape identifies what happens, not a row of unrelated icons. */
public final class OriGramActionButton extends OriGramPressMotion.Text implements Theme.Colorable {
    public enum Kind { ACTION, PANEL, PAGE, COLLECTION, DESTRUCTIVE }
    private final Theme.ResourcesProvider provider;
    private final Kind kind;
    private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    public OriGramActionButton(Context context, Theme.ResourcesProvider provider, Kind kind, CharSequence label) {
        super(context);
        this.provider = provider;
        this.kind = kind;
        setGravity(Gravity.CENTER);
        setTextSize(15);
        setMinHeight(dp(48));
        setClickable(true);
        setFocusable(true);
        setText(label);
        updateColors();
    }

    private int color(int key) { return Theme.getColor(key, provider); }

    @Override public void updateColors() {
        int base = color(Theme.key_windowBackgroundWhite);
        int surrounding = color(Theme.key_dialogBackground);
        if (base == surrounding) base = color(Theme.key_windowBackgroundGray);
        setTextColor(color(kind == Kind.DESTRUCTIVE ? Theme.key_text_RedBold : Theme.key_windowBackgroundWhiteBlackText));
        Drawable front = Theme.createSimpleSelectorRoundRectDrawable(dp(16), base, color(Theme.key_listSelector), 0xFF000000);
        if (kind == Kind.COLLECTION) {
            Drawable far = Theme.createRoundRectDrawable(dp(16), ColorUtils.blendARGB(surrounding, base, .48f));
            Drawable near = Theme.createRoundRectDrawable(dp(16), ColorUtils.blendARGB(surrounding, base, .76f));
            LayerDrawable layers = new LayerDrawable(new Drawable[]{far, near, front});
            layers.setLayerInset(0, dp(12), 0, dp(12), dp(10));
            layers.setLayerInset(1, dp(6), dp(5), dp(6), dp(5));
            layers.setLayerInset(2, 0, dp(10), 0, 0);
            setBackground(layers);
        } else {
            setBackground(front);
        }
        int side = dp(kind == Kind.PAGE ? 30 : 12);
        setPadding(side, dp(kind == Kind.PANEL ? 15 : kind == Kind.COLLECTION ? 18 : 8), side, dp(8));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        marker.setColor(color(Theme.key_windowBackgroundWhiteGrayText));
        if (kind == Kind.PANEL) {
            marker.setStyle(Paint.Style.FILL);
            float x = getWidth() / 2f;
            float y = length() == 0 ? getHeight() / 2f : dp(7);
            canvas.drawRoundRect(x - dp(10), y - dp(1.5f), x + dp(10), y + dp(1.5f), dp(2), dp(2), marker);
        } else if (kind == Kind.PAGE) {
            marker.setStyle(Paint.Style.STROKE);
            marker.setStrokeWidth(dp(1.7f));
            marker.setStrokeCap(Paint.Cap.ROUND);
            marker.setStrokeJoin(Paint.Join.ROUND);
            float x = getWidth() - dp(17), y = getHeight() / 2f;
            arrow.rewind();
            arrow.moveTo(x - dp(2), y - dp(4));
            arrow.lineTo(x + dp(2), y);
            arrow.lineTo(x - dp(2), y + dp(4));
            canvas.drawPath(arrow, marker);
        }
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }

    @Override public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_windowBackgroundGray);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText);
        keys.add(Theme.key_text_RedBold);
        keys.add(Theme.key_listSelector);
    }
}
