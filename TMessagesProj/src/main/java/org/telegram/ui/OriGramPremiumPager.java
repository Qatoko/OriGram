package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import androidx.core.graphics.ColorUtils;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramSettingsCapsules;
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
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;

/** A single settings destination with two retained native premium pages. */
public final class OriGramPremiumPager extends BaseFragment {
    private final PremiumPreviewFragment[] pages = new PremiumPreviewFragment[2];
    private ViewPagerFixed pager;
    private OriGramPreviewEditor.TabStrip tabs;
    private ImageView backButton;
    private BlurredBackgroundDrawable tabsGlass, backGlass;
    private static final int TAB_HEIGHT_DP = OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP;
    private static final int BACK_SIZE_DP = 46;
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
            @Override protected boolean useFrameReadyTabMotion() { return true; }
            @Override protected void onTabPageSelected(int position, boolean forward) {
                super.onTabPageSelected(position, forward);
                syncArtworkVisibility();
            }
            @Override public void onTabAnimationUpdate(boolean manual) {
                syncArtworkVisibility();
                updateIndicator();
            }
            @Override protected void onScrollEnd() {
                super.onScrollEnd();
                syncArtworkVisibility();
            }
        };
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        backButton = new ImageView(context);
        backButton.setScaleType(ImageView.ScaleType.CENTER);
        backButton.setImageResource(parentLayout != null && parentLayout.isRightLayout()
                ? R.drawable.ic_ab_close : R.drawable.ic_ab_back);
        backButton.setContentDescription(LocaleController.getString(R.string.AccDescrGoBack));
        backButton.setOnClickListener(v -> { if (onBackPressed(true)) finishFragment(); });
        root.addView(backButton, new FrameLayout.LayoutParams(dp(BACK_SIZE_DP), dp(BACK_SIZE_DP), Gravity.TOP | Gravity.LEFT));

        tabs = new OriGramPreviewEditor.TabStrip(context,
                () -> Theme.multAlpha(Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, getResourceProvider()), .12f)) {
            @Override protected void onSelectionProgressChanged(float position) {
                updateLabelColors(position);
            }
        };
        tabs.setClipToOutline(false);
        tabs.setTabGestures(this::navigateToPage);
        String[] titles = {"Premium", LocaleController.getString(R.string.TelegramBusiness)};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView label = new TextView(context);
            labels[i] = label;
            label.setText(titles[i]);
            label.setTextSize(OriGramSettingsCapsules.CONTROL_TITLE_SP);
            label.setTypeface(AndroidUtilities.bold());
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(dp(4), 0, dp(4), 0);
            label.setFocusable(true);
            label.setOnClickListener(v -> navigateToPage(index));
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -1, 1f);
            if (i > 0) labelParams.leftMargin = dp(2);
            tabs.addView(label, labelParams);
        }
        root.addView(tabs, new FrameLayout.LayoutParams(-1, dp(TAB_HEIGHT_DP), Gravity.TOP | Gravity.LEFT));
        tabs.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, orr, ob) -> updateIndicator());
        installHeaderGlass(root);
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
        tabs.select(selected, false);
        updateIndicator();
        return root;
    }

    private void navigateToPage(int index) {
        if (pager == null || pager.isManualScrolling() || pager.getCurrentPosition() == index) return;
        if (OriGramPressMotion.canAnimate(pager)) pager.scrollToPosition(index);
        else pager.setPosition(index);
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
        if (page.listView != null) {
            // The pager owns the header capture; scrolling either retained
            // native list must refresh it, not just horizontal page switches.
            page.listView.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                @Override public void onScrolled(@NonNull androidx.recyclerview.widget.RecyclerView recyclerView, int dx, int dy) {
                    if (dx != 0 || dy != 0) glassEngine.invalidate();
                }
            });
            page.listView.addOnChildAttachStateChangeListener(new androidx.recyclerview.widget.RecyclerView.OnChildAttachStateChangeListener() {
                @Override public void onChildViewAttachedToWindow(@NonNull View view) { glassEngine.invalidate(); }
                @Override public void onChildViewDetachedFromWindow(@NonNull View view) { glassEngine.invalidate(); }
            });
        }
        glassEngine.invalidate();
        WindowInsetsCompat currentInsets = lastInsets != null ? lastInsets : ViewCompat.getRootWindowInsets(fragmentView);
        if (currentInsets != null) page.applyOriGramTabInsets(currentInsets);
        // The second screen is created on demand. Do not keep its particles
        // running while it is merely cached by the pager.
        if (!resumed || selected != position) page.onPause();
        return view;
    }

    private void syncArtworkVisibility() {
        View[] attached = pager == null ? null : pager.getViewPages();
        for (PremiumPreviewFragment page : pages) {
            if (page == null) continue;
            View view = page.getFragmentView();
            boolean visible = resumed && view != null && attached != null
                    && (view == attached[0] || view == attached[1])
                    && view.getParent() == pager && view.getVisibility() == View.VISIBLE;
            page.setOriGramTabArtworkVisible(visible);
        }
    }

    private void selectPage(int position) {
        if (position < 0 || position >= pages.length) return;
        selected = position;
        syncActivePage();
        syncArtworkVisibility();
        for (int i = 0; i < labels.length; i++) if (labels[i] != null) labels[i].setSelected(i == selected);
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

    /** Use exactly the same glass sources, rim and settings fallback as the
     * native SimpleActionBar. Capture the pager only, never the header itself. */
    private void installHeaderGlass(FrameLayout root) {
        BaseFragmentSimpleGlass glass = getBaseSimpleGlass();
        glass.setViews(root, pager, null, getResourceProvider());
        glass.setCapture((Canvas canvas, RectF position) -> {
            ViewPagerFixed content = pager;
            if (content == null || content.getParent() != root || content.getWidth() == 0) return;
            int save = canvas.save();
            canvas.translate(content.getLeft(), content.getTop());
            content.draw(canvas);
            canvas.restoreToCount(save);
        });
        tabsGlass = glass.factory.create(tabs)
                .setColorProvider(BlurredBackgroundProviderImpl.simpleActionBar(getResourceProvider()))
                .setRadius(dp(TAB_HEIGHT_DP / 2f));
        backGlass = glass.factory.create(backButton)
                .setColorProvider(BlurredBackgroundProviderImpl.simpleActionBar(getResourceProvider()))
                .setRadius(dp(BACK_SIZE_DP / 2f));
        tabs.setBackground(tabsGlass);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        backButton.setBackground(backGlass);
        backButton.setPadding(0, 0, 0, 0);
        backButton.setForeground(Theme.createSimpleSelectorRoundRectDrawable(dp(BACK_SIZE_DP / 2f),
                0, Theme.getColor(Theme.key_listSelector, getResourceProvider()), 0xff000000));
    }

    private void updateTabColors() {
        if (tabs == null || backButton == null) return;
        backButton.setColorFilter(OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), false));
        updateLabelColors(tabs.getSelectionPosition());
        glassEngine.invalidate();
        tabs.invalidate();
        backButton.invalidate();
    }

    private void updateLabelColors(float position) {
        int normal = OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), false);
        int active = OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), true);
        for (int i = 0; i < labels.length; i++) {
            if (labels[i] == null) continue;
            float amount = Math.max(0f, 1f - Math.abs(position - i));
            labels[i].setTextColor(ColorUtils.blendARGB(normal, active, amount));
        }
    }

    private void updateIndicator() {
        if (tabs == null || pager == null) return;
        tabs.followPagerPosition(pager.getPositionAnimated(), OriGramPressMotion.canAnimate(pager));
        glassEngine.invalidate();
    }

    private void updateTabsPosition() {
        if (tabs == null || backButton == null) return;
        int barHeight = ActionBar.getCurrentActionBarHeight();
        FrameLayout.LayoutParams back = (FrameLayout.LayoutParams) backButton.getLayoutParams();
        back.leftMargin = leftInset + dp(6);
        back.topMargin = topInset + Math.max(0, (barHeight - dp(BACK_SIZE_DP)) / 2);
        backButton.setLayoutParams(back);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabs.getLayoutParams();
        lp.leftMargin = leftInset + dp(BACK_SIZE_DP + 12);
        lp.rightMargin = rightInset + dp(OriGramSettingsCapsules.SECTION_SIDE_DP);
        lp.topMargin = topInset + Math.max(0, (barHeight - dp(TAB_HEIGHT_DP)) / 2);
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
        updateTabColors();
        syncActivePage();
        syncArtworkVisibility();
    }

    @Override public void onPause() {
        resumed = false;
        syncArtworkVisibility();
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
        if (tabsGlass != null) glassEngine.unregisterDrawable(tabsGlass);
        if (backGlass != null) glassEngine.unregisterDrawable(backGlass);
        if (tabs != null) tabs.setBackground(null);
        if (backButton != null) backButton.setBackground(null);
        tabsGlass = backGlass = null;
        if (activePage >= 0 && pages[activePage] != null) {
            if (fullyVisible) pages[activePage].onBecomeFullyHidden();
            pages[activePage].onPause();
        }
        activePage = -1;
        for (int i = 0; i < pages.length; i++) {
            PremiumPreviewFragment page = pages[i];
            if (page != null) {
                page.setOriGramTabArtworkVisible(false);
                page.onFragmentDestroy();
                page.setParentLayout(null);
                page.clearViews();
                pages[i] = null;
            }
        }
        pager = null;
        tabs = null;
        backButton = null;
        java.util.Arrays.fill(labels, null);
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
