package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared section surface, independent of the settings screen's content and data lifecycle. */
public final class OriGramSettingsSectionPanel extends LinearLayout {
    private final FrameLayout hero;
    private final INavigationLayout navigation;
    private final BaseFragment root;
    private final Theme.ResourcesProvider provider;
    private final ImageView illustration;

    public OriGramSettingsSectionPanel(Context context, Theme.ResourcesProvider provider,
                                       INavigationLayout navigation, BaseFragment root, int icon) {
        super(context);
        this.provider = provider;
        this.navigation = navigation;
        this.root = root;
        setOrientation(VERTICAL);
        setClipToPadding(true);
        hero = new FrameLayout(context);
        illustration = new ImageView(context);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        illustration.setPadding(dp(14), dp(14), dp(14), dp(14));
        illustration.setImageResource(icon);
        illustration.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER);
        hero.addView(illustration, imageParams);
        addView(hero, new LinearLayout.LayoutParams(-1, dp(88)));
        ViewGroup nav = navigation.getView();
        nav.setPadding(0, 0, 0, 0);
        addView(nav, new LinearLayout.LayoutParams(-1, 0, 1));
        navigation.setFragmentStackChangedListener(this::updateSection);
        updateSection();
        updateColors();
    }

    private void updateColors() {
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, provider);
        illustration.setColorFilter(accent);
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(Theme.multAlpha(accent, .10f));
        illustration.setBackground(background);
    }

    private void updateSection() {
        BaseFragment current = navigation.getLastFragment();
        if (current != null && current.getSimpleActionBar() != null) {
            current.getSimpleActionBar().setOccupyStatusBar(false);
        }
        hero.setVisibility(current == root ? VISIBLE : GONE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int available = MeasureSpec.getSize(heightSpec);
        if (available > 0) {
            // Leave a visible strip of the main settings behind the panel.
            int height = Math.round(available * .88f);
            boolean showHero = navigation.getLastFragment() == root && height >= dp(420);
            hero.setVisibility(showHero ? VISIBLE : GONE);
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        } else {
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    public void release() {
        navigation.setFragmentStackChangedListener(null);
    }
}
