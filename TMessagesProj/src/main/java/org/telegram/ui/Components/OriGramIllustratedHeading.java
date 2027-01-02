package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

import static org.telegram.messenger.AndroidUtilities.dp;

/** A semantic section heading, with optional large illustration; never a clickable setting. */
public final class OriGramIllustratedHeading extends LinearLayout implements Theme.Colorable {
    private final Theme.ResourcesProvider provider;
    private final ImageView illustration;
    private final TextView title;
    private int icon;

    public OriGramIllustratedHeading(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        illustration = new ImageView(context);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        illustration.setPadding(dp(13), dp(13), dp(13), dp(13));
        illustration.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        imageParams.bottomMargin = dp(8);
        addView(illustration, imageParams);
        title = new TextView(context);
        title.setTextSize(15);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        addView(title, new LinearLayout.LayoutParams(-1, -2));
        setIcon(0);
        updateColors();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // RecyclerView may give a wrap-content row an AT_MOST width.
        // Section headings are full-width, never sized to their label or icon.
        if (getParent() instanceof androidx.recyclerview.widget.RecyclerView
                && MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.AT_MOST) {
            widthMeasureSpec = MeasureSpec.makeMeasureSpec(
                    MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    public void setText(CharSequence text) {
        title.setText(text);
    }

    public void setIcon(int resource) {
        icon = resource;
        illustration.setVisibility(resource == 0 ? GONE : VISIBLE);
        setPadding(dp(12), dp(resource == 0 ? 12 : 20), dp(12), dp(resource == 0 ? 6 : 12));
        if (resource != 0) illustration.setImageResource(OriGramInlineLabelIcon.resolveSettingsIcon(resource));
        else illustration.setImageDrawable(null);
        updateColors();
    }

    @Override public void updateColors() {
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, provider);
        illustration.setColorFilter(accent);
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(Theme.multAlpha(accent, .10f));
        illustration.setBackground(background);
        title.setTextColor(OriGramSettingsCapsules.secondaryTextColor(provider));
    }

    @Override public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_featuredStickers_addButton);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundGray);
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_dialogBackground);
    }
}
