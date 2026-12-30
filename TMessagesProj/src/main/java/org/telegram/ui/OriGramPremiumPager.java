package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EdgeToEdgeSupportMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.ViewPagerFixed;
import org.telegram.ui.Components.OriGramPressMotion;

import java.util.ArrayList;

/** A single settings destination with two retained native premium pages. */
public final class OriGramPremiumPager extends BaseFragment {
    private final PremiumPreviewFragment[] pages = new PremiumPreviewFragment[2];
    private ViewPagerFixed pager;
    private FrameLayout tabs;
    private View selection;
    private final TextView[] labels = new TextView[2];
    private WindowInsetsCompat lastInsets;
    private int selected;
    private int topInset, leftInset, rightInset;
    private boolean resumed, fullyVisible;
    private int activePage = -1;

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    @Override public boolean onFragmentCreate() {
        return !getMessagesController().premiumFeaturesBlocked() && super.onFragmentCreate();
    }

    @Override public View createView(Context context) {
        releasePages();
        hasOwnBackground = true;
        if (actionBar != null) actionBar.setAddToContainer(false);
        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pager = new ViewPagerFixed(context, getResourceProvider()) {
            @Override protected float getAvailableTranslationX() {
                return Math.max(1, getWidth());
            }
            @Override protected boolean canScroll(MotionEvent e) {
                PremiumPreviewFragment page = pages[selected];
                return page == null || page.canBeginSlide();
            }
            @Override protected void onItemSelected(View currentPage, View oldPage, int position, int oldPosition) {
                selectPage(position);
            }
            @Override public void onTabAnimationUpdate(boolean manual) {
                updateIndicator();
            }
        };
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        tabs = new FrameLayout(context);
        tabs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabs.setBackground(rounded(Theme.getColor(Theme.key_dialogBackground, getResourceProvider()), 19));
        selection = new View(context);
        selection.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tabs.addView(selection, new FrameLayout.LayoutParams(0, -1, Gravity.LEFT));
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        tabs.addView(row, new FrameLayout.LayoutParams(-1, -1));
        String[] titles = {"Premium", LocaleController.getString(R.string.TelegramBusiness)};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView label = new TextView(context);
            labels[i] = label;
            label.setText(titles[i]);
            label.setTextSize(13);
            label.setTypeface(AndroidUtilities.bold());
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(dp(4), 0, dp(4), 0);
            label.setFocusable(true);
            label.setOnClickListener(v -> {
                if (pager == null || pager.getCurrentPosition() == index) return;
                if (OriGramPressMotion.canAnimate(pager)) pager.scrollToPosition(index);
                else pager.setPosition(index);
            });
            row.addView(label, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        root.addView(tabs, new FrameLayout.LayoutParams(-1, dp(36), Gravity.TOP | Gravity.LEFT));
        tabs.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, orr, ob) -> updateIndicator());
        topInset = AndroidUtilities.statusBarHeight;
        updateTabsPosition();
        updateTabColors();

        pager.setAdapter(new ViewPagerFixed.Adapter() {
            @Override public int getItemCount() { return 2; }
            @Override public int getItemViewType(int position) { return position; }
            @Override public View createView(int type) {
                return createPage(context, type);
            }
            @Override public void bindView(View view, int position, int viewType) {}
        });
        if (selected != 0) pager.setPosition(selected);
        updateIndicator();
        return root;
    }

    private View createPage(Context context, int position) {
        if (pages[position] != null) return pages[position].getFragmentView();
        PremiumPreviewFragment page = new PremiumPreviewFragment(position == 0
                ? PremiumPreviewFragment.FEATURES_PREMIUM : PremiumPreviewFragment.FEATURES_BUSINESS,
                "settings").asOriGramTab();
        page.setCurrentAccount(currentAccount);
        page.setResourceProvider(getResourceProvider());
        if (!page.onFragmentCreate()) return new FrameLayout(context);
        page.setParentLayout(parentLayout);
        View view = page.performCreateView(context);
        pages[position] = page;
        WindowInsetsCompat currentInsets = lastInsets != null ? lastInsets : ViewCompat.getRootWindowInsets(fragmentView);
        if (currentInsets != null) page.applyOriGramTabInsets(currentInsets);
        // The second screen is created on demand. Do not keep its particles
        // running while it is merely cached by the pager.
        if (!resumed || selected != position) page.onPause();
        return view;
    }

    private void selectPage(int position) {
        if (position < 0 || position >= pages.length) return;
        selected = position;
        syncActivePage();
        updateTabColors();
        updateIndicator();
        if (resumed) checkSystemBarColors();
    }

    private void syncActivePage() {
        int wanted = resumed && pages[selected] != null ? selected : -1;
        if (wanted == activePage) return;
        if (activePage >= 0 && pages[activePage] != null) {
            PremiumPreviewFragment previous = pages[activePage];
            if (fullyVisible) previous.onBecomeFullyHidden();
            previous.onPause();
        }
        activePage = wanted;
        if (activePage >= 0) {
            PremiumPreviewFragment next = pages[activePage];
            next.onResume();
            if (fullyVisible) next.onBecomeFullyVisible();
        }
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private void updateTabColors() {
        if (tabs == null || selection == null) return;
        tabs.setBackground(rounded(Theme.getColor(Theme.key_dialogBackground, getResourceProvider()), 19));
        selection.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider()), 16));
        int normal = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, getResourceProvider());
        int active = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
        for (int i = 0; i < labels.length; i++) {
            if (labels[i] == null) continue;
            labels[i].setTextColor(i == selected ? active : normal);
            labels[i].setSelected(i == selected);
        }
    }

    private void updateIndicator() {
        if (tabs == null || selection == null || pager == null) return;
        int width = Math.max(0, (tabs.getWidth() - tabs.getPaddingLeft() - tabs.getPaddingRight()) / 2);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) selection.getLayoutParams();
        if (lp.width != width) {
            lp.width = width;
            selection.setLayoutParams(lp);
        }
        float position = Math.max(0f, Math.min(1f, pager.getPositionAnimated()));
        selection.setTranslationX(width * position);
    }

    private void updateTabsPosition() {
        if (tabs == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabs.getLayoutParams();
        lp.leftMargin = leftInset + dp(62);
        lp.rightMargin = rightInset + dp(12);
        lp.topMargin = topInset + Math.max(0, (ActionBar.getCurrentActionBarHeight() - dp(36)) / 2);
        tabs.setLayoutParams(lp);
    }

    @Override public WindowInsetsCompat onInsetsInternal(@NonNull View view, @NonNull WindowInsetsCompat insets) {
        lastInsets = insets;
        androidx.core.graphics.Insets system = AndroidUtilities.getDefaultWindowInsets(insets, false);
        topInset = system.top;
        leftInset = system.left;
        rightInset = system.right;
        updateTabsPosition();
        for (PremiumPreviewFragment page : pages) {
            if (page != null && page.getFragmentView() != null)
                page.applyOriGramTabInsets(insets);
        }
        return super.onInsetsInternal(view, insets);
    }

    @Override public void onResume() {
        super.onResume();
        resumed = true;
        syncActivePage();
    }

    @Override public void onPause() {
        resumed = false;
        syncActivePage();
        super.onPause();
    }

    @Override public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        fullyVisible = true;
        if (activePage >= 0) pages[activePage].onBecomeFullyVisible();
    }

    @Override public void onBecomeFullyHidden() {
        if (fullyVisible && activePage >= 0) pages[activePage].onBecomeFullyHidden();
        fullyVisible = false;
        super.onBecomeFullyHidden();
    }

    @Override public boolean onBackPressed(boolean invoked) {
        PremiumPreviewFragment page = pages[selected];
        return page == null ? super.onBackPressed(invoked) : page.onBackPressed(invoked);
    }

    @Override public boolean isSwipeBackEnabled(MotionEvent event) {
        // A rightward swipe on Business is reserved for returning to Premium.
        return selected == 0 && (pager == null || !pager.isTouch());
    }

    @Override public boolean canBeginSlide() {
        return pages[selected] == null || pages[selected].canBeginSlide();
    }

    @Override public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (pages[selected] != null) pages[selected].onActivityResultFragment(requestCode, resultCode, data);
    }

    @Override public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        if (pages[selected] != null) pages[selected].onRequestPermissionsResultFragment(requestCode, permissions, grantResults);
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        for (PremiumPreviewFragment page : pages) if (page != null) page.onConfigurationChanged(config);
        updateTabsPosition();
    }

    @Override public boolean isLightStatusBar() {
        return pages[selected] != null && pages[selected].isLightStatusBar();
    }

    @Override public boolean isActionBarCrossfadeEnabled() { return false; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override public EdgeToEdgeSupportMode getEdgeToEdgeSupportMode() { return EdgeToEdgeSupportMode.FULL; }
    @Override public boolean drawEdgeNavigationBar() { return false; }

    @Override public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> descriptions = new ArrayList<>();
        for (PremiumPreviewFragment page : pages) {
            if (page != null) descriptions.addAll(page.getThemeDescriptions());
        }
        return descriptions;
    }

    private void releasePages() {
        if (activePage >= 0 && pages[activePage] != null) {
            if (fullyVisible) pages[activePage].onBecomeFullyHidden();
            pages[activePage].onPause();
        }
        activePage = -1;
        for (int i = 0; i < pages.length; i++) {
            PremiumPreviewFragment page = pages[i];
            if (page != null) {
                page.onFragmentDestroy();
                page.setParentLayout(null);
                page.clearViews();
                pages[i] = null;
            }
        }
        pager = null;
        tabs = null;
        selection = null;
        lastInsets = null;
    }

    @Override public void clearViews() {
        releasePages();
        super.clearViews();
    }

    @Override public void onFragmentDestroy() {
        resumed = false;
        releasePages();
        super.onFragmentDestroy();
    }
}
