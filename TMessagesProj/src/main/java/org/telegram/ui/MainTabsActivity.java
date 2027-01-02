package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.FileLog;
import android.animation.Animator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ShapeDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextPaint;
import android.text.style.ReplacementSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EdgeToEdgeSupportMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FolderDrawable;
import org.telegram.ui.Components.HintsController;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.chat.ViewPositionWatcher;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.Stories.recorder.HintView2;
import org.telegram.ui.Wallet.WalletActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;

public class MainTabsActivity extends ViewPagerActivity implements NotificationCenter.NotificationCenterDelegate, FactorAnimator.Target {

    public static final int TABS_COUNT = 5;
    /**
     * The first two pages follow the news_feed app config: News, Chats when it lets this user have News; Chats, Contacts
     * when it doesn't. The app starts at Chats either way ({@link #getStartPosition}).
     */
    private int positionChats() {
        return newsTabShown ? 1 : 0;
    }
    private int positionNewsOrContacts() {
        return newsTabShown ? 0 : 1;
    }
    private static final int POSITION_CALLS = 2;
    private int positionProfile() {
        return callsTabShown ? 3 : 2;
    }

    private int positionSettings() {
        return positionProfile() + 1;
    }

    private static final int INDEX_CHATS = org.telegram.messenger.OriGramMainTabOrder.CHATS;
    private static final int INDEX_NEWS = org.telegram.messenger.OriGramMainTabOrder.NEWS;
    private static final int INDEX_CONTACTS = org.telegram.messenger.OriGramMainTabOrder.CONTACTS;
    private static final int INDEX_SETTINGS = org.telegram.messenger.OriGramMainTabOrder.SETTINGS;
    private static final int INDEX_CALLS = org.telegram.messenger.OriGramMainTabOrder.CALLS;
    private static final int INDEX_PROFILE = org.telegram.messenger.OriGramMainTabOrder.PROFILE;
    private static final int INDEX_SAVED = org.telegram.messenger.OriGramMainTabOrder.SAVED;
    private static final int INDEX_DRAFTS = org.telegram.messenger.OriGramMainTabOrder.DRAFTS;
    private static final String ORIGRAM_TAB_ORDER = "origram_main_tab_order";
    private static final String ORIGRAM_TAB_HIDDEN = "origram_main_tab_hidden";
    private static final String ORIGRAM_TAB_ACTIONS = "origram_main_tab_actions";
    private static final String ORIGRAM_CAPSULE_HIDDEN = "origram_main_capsule_hidden";
    private static final String ORIGRAM_TAB_LABELS = "origram_main_tab_labels";
    private boolean oriGramCapsuleHidden = isOriGramCapsuleHidden();

    static boolean isOriGramCapsuleHidden() {
        MessagesController controller = MessagesController.getInstance(UserConfig.selectedAccount);
        return !org.telegram.messenger.OriGramMainTabOrder.anyVisible(controller.newsFeedAllowed(),
                controller.callsTabShown(), oriGramTabVisibilityOverrides());
    }

    static void setOriGramCapsuleHidden(boolean hidden) {
        MessagesController.getGlobalMainSettings().edit().putBoolean(ORIGRAM_CAPSULE_HIDDEN, hidden).apply();
    }

    static boolean oriGramTabLabelsVisible() {
        return MessagesController.getGlobalMainSettings().getBoolean(ORIGRAM_TAB_LABELS, true);
    }

    static void setOriGramTabLabelsVisible(boolean visible) {
        MessagesController.getGlobalMainSettings().edit().putBoolean(ORIGRAM_TAB_LABELS, visible).apply();
    }

    static int oriGramCapsuleSpaceDp(boolean hasMainTabs) {
        return hasMainTabs && !isOriGramCapsuleHidden() ? DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS : 0;
    }

    static int oriGramCapsuleFloatingOffsetDp(boolean hasMainTabs) {
        return hasMainTabs && !isOriGramCapsuleHidden() ? DialogsActivity.MAIN_TABS_HEIGHT + DialogsActivity.MAIN_TABS_MARGIN : 0;
    }

    static int oriGramTabVisibilityOverrides() {
        if (MessagesController.getGlobalMainSettings().getBoolean(ORIGRAM_CAPSULE_HIDDEN, false)) {
            return org.telegram.messenger.OriGramMainTabOrder.allHidden();
        }
        return org.telegram.messenger.OriGramMainTabOrder.normalizeHidden(
                MessagesController.getGlobalMainSettings().getInt(ORIGRAM_TAB_HIDDEN, 0))
                | org.telegram.messenger.OriGramMainTabOrder.normalizeActions(
                MessagesController.getGlobalMainSettings().getInt(ORIGRAM_TAB_ACTIONS, 0));
    }

    static void saveOriGramTabVisibilityOverrides(int mask) {
        MessagesController.getGlobalMainSettings().edit()
                .putInt(ORIGRAM_TAB_HIDDEN, org.telegram.messenger.OriGramMainTabOrder.normalizeHidden(mask))
                .putInt(ORIGRAM_TAB_ACTIONS, org.telegram.messenger.OriGramMainTabOrder.normalizeActions(mask))
                .remove(ORIGRAM_CAPSULE_HIDDEN).apply();
    }

    static boolean hasExternalSettingsRoute(int account) {
        if (OriGramChatListHeaderSettingsActivity.settingsInMenu()
                || MessagesController.getInstance(account).callsTabShown()) return true;
        int side = org.telegram.ui.Components.OriGramDrawerItems.side();
        if (side != org.telegram.ui.Components.OriGramDrawerItems.SPLIT) {
            // Profile header is always present in the regular drawer.
            return true;
        }
        if (org.telegram.ui.Components.OriGramDrawerItems.profileSide() == org.telegram.ui.Components.OriGramDrawerItems.LEFT) return true;
        if (org.telegram.ui.Components.OriGramDrawerItems.isVisible(org.telegram.ui.Components.OriGramDrawerItems.Item.SETTINGS)
                && org.telegram.ui.Components.OriGramDrawerLayout.panelFor(account,
                org.telegram.ui.Components.OriGramDrawerItems.Item.SETTINGS.key) == org.telegram.ui.Components.OriGramDrawerItems.LEFT) return true;
        return org.telegram.ui.Components.OriGramDrawerItems.edgeGesture();
    }

    static boolean needsSettingsRecovery(int account) {
        MessagesController controller = MessagesController.getInstance(account);
        return !org.telegram.messenger.OriGramMainTabOrder.settingsRouteVisible(controller.newsFeedAllowed(),
                controller.callsTabShown(), oriGramTabVisibilityOverrides()) && !hasExternalSettingsRoute(account);
    }

    static int[] oriGramTabOrder() {
        return org.telegram.messenger.OriGramMainTabOrder.parse(
                MessagesController.getGlobalMainSettings().getString(ORIGRAM_TAB_ORDER, ""));
    }

    static void saveOriGramTabOrder(int[] order) {
        MessagesController.getGlobalMainSettings().edit().putString(ORIGRAM_TAB_ORDER,
                org.telegram.messenger.OriGramMainTabOrder.encode(order)).apply();
    }

    static void resetOriGramTabOrder() {
        MainTabsLayout.setOriGramSelectorStyle(0);
        MessagesController.getGlobalMainSettings().edit().remove(ORIGRAM_TAB_ORDER).remove(ORIGRAM_TAB_HIDDEN)
                .remove(ORIGRAM_TAB_ACTIONS).remove(ORIGRAM_CAPSULE_HIDDEN).remove(ORIGRAM_TAB_LABELS).apply();
    }

    static void applyOriGramTabOrder(MainTabsLayout layout, GlassTabView[] tabs, int[] order) {
        if (layout == null || tabs == null || layout.getChildCount() != order.length) return;
        boolean changed = false;
        for (int i = 0; i < order.length; i++) {
            if (layout.getChildAt(i) != tabs[order[i]]) { changed = true; break; }
        }
        if (!changed) return;
        // Reorder existing children, not their holders, counters or pager fragments.
        for (int id : order) layout.bringChildToFront(tabs[id]);
        layout.requestLayout();
    }

    static GlassTabView createOriGramTab(Context context, Theme.ResourcesProvider provider, int account, int id) {
        switch (id) {
            case INDEX_CHATS: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.CHATS, R.string.MainTabsChats);
            case INDEX_NEWS: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.NEWS, R.string.NewsTitle);
            case INDEX_CONTACTS: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.CONTACTS, R.string.MainTabsContacts);
            case INDEX_SETTINGS: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.SETTINGS, R.string.Settings);
            case INDEX_CALLS: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.CALLS, R.string.MainTabsCalls);
            case INDEX_PROFILE: return GlassTabView.createAvatar(context, provider, account, R.string.MainTabsProfile);
            case INDEX_SAVED: return GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.ORIGRAM_SAVED, R.string.SavedMessages);
            case INDEX_DRAFTS: {
                GlassTabView tab = GlassTabView.createMainTab(context, provider, GlassTabView.TabAnimation.ORIGRAM_DRAFTS, R.string.OriGramDrawerDraftInventory);
                tab.setText(OriGramAttachmentDraftsActivity.title());
                return tab;
            }
            default: throw new IllegalArgumentException("Unknown main tab " + id);
        }
    }

    private void refreshOriGramTabOrder() {
        applyOriGramTabOrder(tabsView, tabs, oriGramTabOrder());
        if (tabs != null) {
            boolean labels = oriGramTabLabelsVisible();
            for (GlassTabView tab : tabs) if (tab != null) tab.setOriGramMainTabLabelsVisible(labels);
        }
    }

    @Override
    protected boolean usesOriGramSystemTransitions() { return true; }

    @Override
    protected boolean isForwardTabTransition(int from, int to) {
        final int[] order = oriGramTabOrder();
        int fromRank = -1, toRank = -1;
        for (int i = 0; i < order.length; i++) {
            final int id = order[i];
            if (id == (newsTabShown ? INDEX_CONTACTS : INDEX_NEWS)) continue;
            final int position = indexToPosition(id);
            if (position == from) fromRank = i;
            if (position == to) toRank = i;
        }
        return fromRank >= 0 && toRank >= 0 ? fromRank < toRank : super.isForwardTabTransition(from, to);
    }

    private int indexToPosition(int index) {
        switch (index) {
            case INDEX_CHATS: return positionChats();
            case INDEX_NEWS:
            case INDEX_CONTACTS: return positionNewsOrContacts();
            case INDEX_CALLS: return callsTabShown ? POSITION_CALLS : -1;
            case INDEX_PROFILE: return positionProfile();
            case INDEX_SETTINGS: return positionSettings();
            default: return -1;
        }
    }

    /**
     * What the first two pages and the page at {@link #POSITION_CALLS} are now. Known from the constructor on:
     * {@link #prepareDialogsActivity} places Chats before the fragment is created.
     */
    private boolean newsTabShown, callsTabShown;
    /** A News change came while the pager moved: it is applied at the scroll's end. */
    private boolean optionalTabsPending;
    /** Pages of a kind that is no longer theirs: each is dropped once the pager rests on another page, see {@link #checkReplacedFragments}. */
    private final boolean[] replaceFragmentAtPosition = new boolean[TABS_COUNT];

    private static final int ANIMATOR_ID_TABS_VISIBLE = 0;
    private final BoolAnimator animatorTabsVisible = new BoolAnimator(ANIMATOR_ID_TABS_VISIBLE,
        this, CubicBezierInterpolator.EASE_OUT_QUINT, 380, true);

    /** A modal hosted inside a pager page would be drawn under our navigation.
     * Use a regular sheet window instead, exactly as with the Help panel. */
    public static boolean needsWindowForModalSheet(BaseFragment host) {
        if (host == null || host.getParentLayout() == null) return false;
        BaseFragment root = host.getParentLayout().getLastFragment();
        if (!(root instanceof MainTabsActivity) || root == host) return false;
        View rootView = root.getFragmentView();
        if (rootView == null) return false;
        View container = host.getLayoutContainer();
        if (container == rootView) return true;
        android.view.ViewParent parent = container == null ? null : container.getParent();
        while (parent != null) {
            if (parent == rootView) return true;
            parent = parent.getParent();
        }
        return false;
    }

    private IUpdateLayout updateLayout;

    private UpdateLayoutWrapper updateLayoutWrapper;
    private FrameLayout tabsViewWrapper;
    private MainTabsLayout tabsView;
    private BlurredBackgroundDrawable tabsViewBackground;
    private View fadeView;

    public MainTabsActivity() {
        super();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            iBlur3SourceTabGlass = createTabSource(false);
            iBlur3SourceTabFrosted = createTabSource(true);
        } else {
            iBlur3SourceTabGlass = null;
            iBlur3SourceTabFrosted = null;
        }

        iBlur3SourceColor = new GlassSourceColor();

        // the pages are made by these two, and checkOptionalTabs() keeps them, the tabs and the pages together
        newsTabShown = getMessagesController().newsFeedAllowed();
        callsTabShown = getMessagesController().callsTabShown();

        Bulletin.Delegate delegate = new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                return navigationBarHeight + (oriGramCapsuleHidden ? 0 : dp(DialogsActivity.MAIN_TABS_HEIGHT + DialogsActivity.MAIN_TABS_MARGIN));
            }
        };

        Bulletin.addDelegate(this, delegate);
        Bulletin.addDelegate(contentView, delegate);
    }

    /** The pages under the tabs: an intermediate node over one or two of them, their glass or their frosted glass. */
    @RequiresApi(api = Build.VERSION_CODES.S)
    private GlassSourceRenderNode createTabSource(boolean frosted) {
        final GlassSourceRenderNode source = new GlassSourceRenderNode(null);
        source.setupRenderer(new RenderNodeWithHash.Renderer() {
            @Override
            public void renderNodeCalculateHash(IBlur3Hash hash) {
                hash.add(getThemedColor(Theme.key_windowBackgroundWhite));
                hash.add(SharedConfig.chatBlurEnabled());

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            hash.addF(fragmentPosition.left);
                            hash.addF(fragmentPosition.top);
                            hash.add(fragment.getClassGuid());
                        }
                    }
                }
            }

            @Override
            public void renderNodeUpdateDisplayList(Canvas canvas) {
                final int width = fragmentView.getMeasuredWidth();
                final int height = fragmentView.getMeasuredHeight();

                canvas.drawColor(getThemedColor(Theme.key_windowBackgroundWhite));

                for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
                    final FragmentState state = fragmentsArr.valueAt(a);
                    final BaseFragment fragment = state.fragment;
                    if (fragment.fragmentView == null) {
                        continue;
                    }
                    if (!ViewPositionWatcher.computeRectInParent(fragment.fragmentView, contentView, fragmentPosition)) {
                        continue;
                    }
                    if (fragmentPosition.right <= 0 || fragmentPosition.left >= fragmentView.getMeasuredWidth()) {
                        continue;
                    }

                    if (fragment instanceof TabFragmentDelegate) {
                        TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
                        final GlassSourceRenderNode pageSource = frosted ? delegate.getFrostedGlassSource() : delegate.getGlassSource();
                        if (pageSource != null) {
                            canvas.save();
                            canvas.translate(fragmentPosition.left, fragmentPosition.top);
                            pageSource.draw(canvas, 0, 0, width, height);
                            canvas.restore();
                        }
                    }
                }
            }
        });
        return source;
    }

    @Override
    protected FrameLayout createContentView(Context context) {
        return new FrameLayout(context) {
            private boolean edgeTracking, edgeCaptured, rightEdge;
            private float edgeX, edgeY;
            private org.telegram.ui.Components.OriGramDrawer edgeDrawer;

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    edgeTracking = edgeCaptured = false;
                    edgeDrawer = null;
                    if (oriGramDrawer == null && org.telegram.ui.Components.OriGramDrawerItems.edgeGesture()
                            && canOpenDrawerFromEdge()) {
                        edgeX = event.getX();
                        edgeY = event.getY();
                        // Start just inside the system Back region. Never request
                        // gesture exclusion or steal Android's actual edge.
                        WindowInsetsCompat insets = androidx.core.view.ViewCompat.getRootWindowInsets(this);
                        androidx.core.graphics.Insets gestures = insets == null ? androidx.core.graphics.Insets.NONE
                                : insets.getInsets(WindowInsetsCompat.Type.systemGestures());
                        float left = Math.max(dp(8), gestures.left);
                        float right = getWidth() - Math.max(dp(8), gestures.right);
                        int side = org.telegram.ui.Components.OriGramDrawerItems.side();
                        rightEdge = side != org.telegram.ui.Components.OriGramDrawerItems.LEFT
                                && edgeX <= right && edgeX >= right - dp(24);
                        edgeTracking = rightEdge || side != org.telegram.ui.Components.OriGramDrawerItems.RIGHT
                                && edgeX >= left && edgeX <= left + dp(24);
                    }
                }
                if (edgeCaptured) {
                    if (edgeDrawer == oriGramDrawer && edgeDrawer != null) {
                        if (action == MotionEvent.ACTION_MOVE) {
                            edgeDrawer.followOpening((event.getX() - edgeX) * (rightEdge ? -1 : 1));
                        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                                || action == MotionEvent.ACTION_POINTER_DOWN) {
                            edgeDrawer.releaseOpening(action != MotionEvent.ACTION_UP);
                            edgeDrawer = null;
                        }
                    }
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) edgeCaptured = false;
                    return true;
                }
                if (edgeTracking && action == MotionEvent.ACTION_MOVE) {
                    float dx = (event.getX() - edgeX) * (rightEdge ? -1 : 1);
                    float dy = Math.abs(event.getY() - edgeY);
                    int slop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
                    if (dx > slop && dx > dy * 1.5f && canOpenDrawerFromEdge()) {
                        edgeTracking = false;
                        BaseFragment visible = getCurrentVisibleFragment();
                        if (visible instanceof DialogsActivity
                                && openOriGramDrawer((DialogsActivity) visible, rightEdge, true)) {
                            MotionEvent cancel = MotionEvent.obtain(event);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                            edgeCaptured = true;
                            edgeDrawer = oriGramDrawer;
                            if (edgeDrawer != null) edgeDrawer.followOpening(dx);
                            return true;
                        }
                    } else if (dy > slop || dx < -slop) edgeTracking = false;
                }
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_POINTER_DOWN) edgeTracking = false;
                return super.dispatchTouchEvent(event);
            }

            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                checkUi_tabsPosition();
                checkUi_fadeView();
                blur3_updateFragmentsGlass();
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                final int color = getEstBackgroundColor();
                if (insetLeft != 0) {
                    canvas.drawRect(0, 0, insetLeft, getHeight(), Theme.fillingPaint(color));
                }
                if (insetRight != 0) {
                    canvas.drawRect(getWidth() - insetRight, 0, getWidth(), getHeight(), Theme.fillingPaint(color));
                }

                super.dispatchDraw(canvas);
                blur3_invalidateBlur();
                blur3_updateFadeColors();
            }
        };
    }

    private int getEstBackgroundColor() {
        return ColorUtils.blendARGB(
                getThemedColor(Theme.key_windowBackgroundGray),
                getThemedColor(Theme.key_windowBackgroundWhite),
                viewPager != null ? viewPager.getPositionVisibility(positionChats()) : 1);
    }

    /** The fade over the content behind the tabs; a menu's item lifted out of the content passes under it too. */
    private static class FadeView extends View implements ItemOptions.ScrimOverlay {
        FadeView(Context context) {
            super(context);
        }
    }

    private boolean tabletLayout;
    public void updateLayout() {
//        if (tabletLayout == AndroidUtilities.isTablet()) return;
//        tabletLayout = AndroidUtilities.isTablet();
//
//        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
//        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
//        int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
//        if (tabletLayout) {
//            bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
//        }
//        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL);
//        if (tabletLayout) {
//            lp.leftMargin = dp(6);
//            lp.rightMargin = dp(6);
//            lp.topMargin = dp(6);
//        }
//        lp.bottomMargin = bottomMargin;
//
//        viewPager.setLayoutParams(lp);
//        viewPager.setTabletLayout(tabletLayout);
//        checkUi_fadeView();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateLayout();
    }

    @Override
    public void onResume() {
        oriGramCapsuleHidden = isOriGramCapsuleHidden();
        super.onResume();
        checkUi_tabsPosition();
        checkUi_fadeView();
        if (contentView != null) androidx.core.view.ViewCompat.requestApplyInsets(contentView);
        blur3_updateColors();
        refreshOriGramTabOrder();
        checkContactsTabBadge();
        checkUnreadCount(true);
        checkOptionalTabs();
        checkUi_optionalTabsVisible(false);
        checkReplacedFragments(false);

        showAccountChangeHint();
        OriGramSystemIconInstaller.addUpdateListener(origramBadgeChanged);
        refreshOrigramBadge(false);
        AndroidUtilities.cancelRunOnUIThread(origramBadgePoll);
        AndroidUtilities.runOnUIThread(origramBadgePoll, 500);
    }

    private final Runnable origramBadgeChanged = () -> refreshOrigramBadge(true);
    private final Runnable origramBadgePoll = new Runnable() {
        @Override public void run() {
            if (isPaused() || destroyed) return;
            OriGramSystemIconInstaller.refreshUpdateStatus(MainTabsActivity.this, currentAccount, false);
            AndroidUtilities.runOnUIThread(this, OriGramSystemIconInstaller.UPDATE_POLL_MS);
        }
    };
    // Navigation priority is independent of order and of the active tab.
    static int oriGramUpdateTab(int account) {
        MessagesController controller = MessagesController.getInstance(account);
        int hidden = oriGramTabVisibilityOverrides();
        if (org.telegram.messenger.OriGramMainTabOrder.visible(INDEX_SETTINGS, controller.newsFeedAllowed(), controller.callsTabShown(), hidden))
            return INDEX_SETTINGS;
        if (org.telegram.messenger.OriGramMainTabOrder.visible(INDEX_PROFILE, controller.newsFeedAllowed(), controller.callsTabShown(), hidden))
            return INDEX_PROFILE;
        return -1;
    }

    private int updateBadgeTab = -2;
    private void refreshOrigramBadge(boolean animated) {
        if (tabs == null || tabs[INDEX_PROFILE] == null || tabs[INDEX_SETTINGS] == null) return;
        boolean unseen = OriGramSystemIconInstaller.hasUnseenUpdate(currentAccount);
        int target = unseen && !oriGramCapsuleHidden ? oriGramUpdateTab(currentAccount) : -1;
        if (updateBadgeTab != target) {
            tabs[INDEX_SETTINGS].setCounter(target == INDEX_SETTINGS ? "!" : null, false, animated);
            tabs[INDEX_PROFILE].setCounter(target == INDEX_PROFILE ? "!" : null, false, animated);
            updateBadgeTab = target;
        }
        if (dialogsActivity != null) dialogsActivity.setOriGramUpdateNavigationBadge(unseen && target < 0 && oriGramDrawer == null);
        if (oriGramDrawer != null) oriGramDrawer.setUpdateNavigationBadge(unseen && target < 0);
    }

    private void checkContactsTabBadge() {
        if (tabsView == null || tabs[INDEX_CONTACTS] == null) {
            return;
        }
        if (newsTabShown) {
            tabs[INDEX_CONTACTS].setCounter(null, true, false);
            return;
        }
        final boolean hasPermission = ContactsController.hasContactsPermission();
        if (hasPermission) {
            MessagesController.getGlobalNotificationsSettings().edit().putBoolean("askAboutContacts2", true).apply();
        }
        if (UserConfig.getInstance(currentAccount).syncContacts && !hasPermission && MessagesController.getGlobalNotificationsSettings().getBoolean("askAboutContacts2", true)) {
            tabs[INDEX_CONTACTS].setCounter("!", true, true);
        } else {
            tabs[INDEX_CONTACTS].setCounter(null, true, true);
        }
    }

    @Override
    public void onPause() {
        dismissOriGramDrawer();
        super.onPause();
        OriGramSystemIconInstaller.removeUpdateListener(origramBadgeChanged);
        AndroidUtilities.cancelRunOnUIThread(origramBadgePoll);
        if (accountSwitchHint != null) {
            accountSwitchHint.hide();
        }
    }

    @Override
    public View createView(Context context) {
        oriGramCapsuleHidden = isOriGramCapsuleHidden();
        dismissOriGramDrawer();
        super.createView(context);
        tabletLayout = false;

        tabsView = new MainTabsLayout(context, resourceProvider);
        tabsView.configureMainCapsuleGeometry();

        updateBadgeTab = -2;
        tabs = new GlassTabView[org.telegram.messenger.OriGramMainTabOrder.COUNT];
        boolean labels = oriGramTabLabelsVisible();
        for (int i = 0; i < tabs.length; i++) {
            tabs[i] = createOriGramTab(context, resourceProvider, currentAccount, i);
            tabs[i].setOriGramMainTabLabelsVisible(labels);
        }
        tabs[INDEX_CHATS].setOnLongClickListener(this::openFoldersSelector);
        tabs[INDEX_NEWS].setOnLongClickListener(this::openNewsSettings);
        tabs[INDEX_CONTACTS].setOnLongClickListener(this::openContactsSelector);
        tabs[INDEX_CALLS].setOnLongClickListener(this::openCallsSelector);
        tabs[INDEX_PROFILE].setOnLongClickListener(this::openAccountSelector);

        tabsView.addTabToIgnoreClick(tabs[INDEX_CHATS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_NEWS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_CONTACTS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_CALLS]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_PROFILE]);
        tabsView.addTabToIgnoreClick(tabs[INDEX_SETTINGS]);

        for (final int index : oriGramTabOrder()) {
            final GlassTabView view = tabs[index];
            if (index != INDEX_SETTINGS && org.telegram.messenger.OriGramMainTabOrder.isAction(index)) {
                tabsView.addOriGramActionTab(view);
                view.setOnClickListener(v -> openOriGramTabAction(index, v));
                tabsView.addView(view);
                tabsView.setViewVisible(view, false, false);
                continue;
            }

            tabs[index].setOnClickListener(v -> {
                if (viewPager.isManualScrolling() || viewPager.isTouch() || !tabsView.isViewVisible(v)) {
                    return;
                }

                final int position = indexToPosition(index); // News moves Chats: the position is the one now
                if (position < 0) return;

                if (viewPager.getCurrentPosition() == position) {
                    final BaseFragment fragment = getCurrentVisibleFragment();
                    if (fragment instanceof MainTabsActivity.TabFragmentDelegate) {
                        ((MainTabsActivity.TabFragmentDelegate) fragment).onParentScrollToTop();
                    }
                    return;
                }

                // Keep the stock tap transition for all tabs, including the profile.
                selectTab(position, true);
                viewPager.scrollToPosition(position);
            });

            tabsView.addView(tabs[index]);
            tabsView.setViewVisible(view, true, false);
        }
        checkUi_optionalTabsVisible(false);

        selectTab(viewPager.getCurrentPosition(), false);

        iBlur3SourceColor.setColor(getThemedColor(Theme.key_windowBackgroundWhite));

        final ViewPositionWatcher viewPositionWatcher = new ViewPositionWatcher(contentView);

        BlurredBackgroundDrawableViewFactory iBlur3FactoryGlass = new BlurredBackgroundDrawableViewFactory(
            iBlur3SourceTabGlass != null ? iBlur3SourceTabGlass : iBlur3SourceColor,
            iBlur3SourceTabFrosted != null ? iBlur3SourceTabFrosted : iBlur3SourceColor,
            iBlur3SourceColor);
        iBlur3FactoryGlass.setSourceRootView(viewPositionWatcher, contentView);
        tabsViewBackground = tabsView.installMainCapsuleBackground(iBlur3FactoryGlass);

        BlurredBackgroundDrawableViewFactory iBlur3FactoryFade = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        iBlur3FactoryFade.setSourceRootView(viewPositionWatcher, contentView);

        fadeView = new FadeView(context);
        BlurredBackgroundWithFadeDrawable fadeDrawable = new BlurredBackgroundWithFadeDrawable(iBlur3FactoryFade.create(fadeView, null));
        fadeDrawable.setFadeHeight(dp(60), true);
        fadeView.setBackground(fadeDrawable);

        contentView.addView(fadeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM));

        tabsViewWrapper = new FrameLayout(context);
        tabsViewWrapper.setOnClickListener(v -> {});
        tabsViewWrapper.addView(tabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        tabsViewWrapper.setClipToPadding(false);
        tabsViewWrapper.setClipChildren(false);
        contentView.addView(tabsViewWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayoutWrapper = new UpdateLayoutWrapper(context);
        contentView.addView(updateLayoutWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        updateLayout = ApplicationLoader.applicationLoaderInstance.takeUpdateLayout(getParentActivity(), updateLayoutWrapper);
        if (updateLayout != null) {
            updateLayout.updateAppUpdateViews(currentAccount, false);
        }

        updateLayout();
        checkUi_tabsPosition();
        checkUi_fadeView();
        checkUnreadCount(false);
        return contentView;
    }

    private void openOriGramTabAction(int id, View anchor) {
        if (destroyed || isPaused() || hasShownSheet() || viewPager == null
                || anchor != null && (oriGramCapsuleHidden || tabsView == null || !tabsView.isViewVisible(anchor))
                || viewPager.isTouch() || viewPager.isManualScrolling()
                || getParentLayout() == null || getParentLayout().isTransitionAnimationInProgress()) return;
        BaseFragment destination;
        if (id == INDEX_SETTINGS) {
            destination = new SettingsActivity();
        } else if (id == INDEX_SAVED) {
            long self = getUserConfig().getClientUserId();
            if (self == 0) return;
            Bundle args = new Bundle();
            args.putLong("user_id", self);
            destination = new ChatActivity(args);
        } else if (id == INDEX_DRAFTS) {
            if (getUserConfig().getClientUserId() == 0) return;
            destination = new OriGramAttachmentDraftsActivity();
        } else {
            return;
        }
        destination.setCurrentAccount(currentAccount);
        presentFragment(destination);
    }

    private void checkUnreadCount(boolean animated) {
        if (tabsView == null) {
            return;
        }

        final int unreadCount = MessagesStorage.getInstance(currentAccount).getMainUnreadCount();
        if (unreadCount > 0) {
            final String unreadCountFmt = LocaleController.formatNumber(unreadCount, ',');
            tabs[INDEX_CHATS].setCounter(unreadCountFmt, false, animated);
        } else {
            tabs[INDEX_CHATS].setCounter(null, false, animated);
        }
    }

    public boolean openContactsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.msg_contact_add, getString(R.string.NewContact), () -> {
            new NewContactBottomSheet(this, getContext()).show();
        });
        o.add(R.drawable.msg_calls, getString(R.string.VoipChatRecentCalls), () -> {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            presentFragment(new CallLogActivity(args));
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        o.setGravity(Gravity.LEFT);
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    /** [NEWS-SETTINGS] A long press on News opens its settings, through the feed when it is open (it follows a change). */
    private boolean openNewsSettings(View anchor) {
        if (getContext() == null || getParentActivity() == null || !newsTabShown) return false;
        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            if (fragment instanceof NewsActivity) {
                ((NewsActivity) fragment).openNewsSettings();
                return true;
            }
        }
        presentFragment(new NewsSettingsActivity(null));
        return true;
    }

    public boolean openCallsSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        o.add(R.drawable.menu_call_create, getString(R.string.GroupCallCreate2), () -> CallLogActivity.openCreateCall(this));
        o.add(R.drawable.msg_archive_hide, getString(R.string.HideCallTab), () -> {
            getUserConfig().setShowCallsTab(false);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
        });
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();
        return true;
    }

    private Integer pendingFolderId;

    private boolean openFoldersSelector(View anchor) {
        if (getContext() == null || getParentActivity() == null) return false;
        final ArrayList<MessagesController.DialogFilter> filters = getMessagesController().getDialogFilters();
        final int hidden = oriGramTabVisibilityOverrides();
        final java.util.ArrayList<Integer> hiddenDestinations = new java.util.ArrayList<>();
        for (int id : oriGramTabOrder()) {
            if (!org.telegram.messenger.OriGramMainTabOrder.isAction(id)
                    && org.telegram.messenger.OriGramMainTabOrder.available(id, newsTabShown, callsTabShown)
                    && !org.telegram.messenger.OriGramMainTabOrder.visible(id, newsTabShown, callsTabShown, hidden)) {
                hiddenDestinations.add(id);
            }
        }
        final boolean hasFolders = filters != null && filters.size() > 1;
        if (!hasFolders && hiddenDestinations.isEmpty()) return false;

        final ItemOptions o = ItemOptions.makeOptions(this, anchor);
        for (final int id : hiddenDestinations) {
            final int title = id == INDEX_NEWS ? R.string.NewsTitle
                    : id == INDEX_CONTACTS ? R.string.MainTabsContacts
                    : id == INDEX_PROFILE ? R.string.MainTabsProfile
                    : id == INDEX_CHATS ? R.string.MainTabsChats : R.string.MainTabsCalls;
            o.add(getString(title), () -> {
                if (viewPager == null || viewPager.isTouch() || viewPager.isManualScrolling()
                        || !org.telegram.messenger.OriGramMainTabOrder.available(id, newsTabShown, callsTabShown)) return;
                final int position = indexToPosition(id);
                selectTab(position, true);
                viewPager.scrollToPosition(position);
            });
        }
        if (hasFolders && !hiddenDestinations.isEmpty()) o.addGap();
        for (int i = 0; hasFolders && i < filters.size(); i++) {
            final MessagesController.DialogFilter folder = filters.get(i);
            final ActionBarMenuSubItem folderItem = new ActionBarMenuSubItem(getParentActivity(), 2, false, false, getResourceProvider());
            folderItem.setPadding(dp(18), 0, dp(18), 0);
            CharSequence title = folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name;
            title = Emoji.replaceEmoji(title, folderItem.getTextView().getPaint().getFontMetricsInt(), false);
            if (!folder.isDefault()) {
                title = MessageObject.replaceAnimatedEmoji(title, folder.entities, folderItem.getTextView().getPaint().getFontMetricsInt());
            }
            final int unreadCount = folder.isDefault()
                    ? MessagesStorage.getInstance(currentAccount).getMainUnreadCount()
                    : folder.unreadCount;
            if (unreadCount > 0) {
                final SpannableStringBuilder titleWithCounter = new SpannableStringBuilder(title);
                final int counterStart = titleWithCounter.length();
                titleWithCounter.append(String.valueOf(unreadCount));
                titleWithCounter.setSpan(
                        new FolderCounterSpan(unreadCount, hasUnmutedUnreadDialogs(folder)),
                        counterStart,
                        titleWithCounter.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                title = titleWithCounter;
                folderItem.setContentDescription(
                        TextUtils.concat(
                                folder.isDefault() ? getString(R.string.FilterAllChats) : folder.name,
                                "\n",
                                LocaleController.formatPluralString("AccDescrUnreadCount", unreadCount)
                        )
                );
            }
            folderItem.setEmojiCacheType(folder.title_noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES);
            final int color = getMessagesController().folderTags ? folder.color : -1;
            folderItem.setTextAndIcon(title, 0, new FolderDrawable(getContext(), R.drawable.msg_folders, color));
            folderItem.getTextView().setEmojiColor(getThemedColor(Theme.key_featuredStickers_addButton));
            folderItem.setMinimumWidth(160);
            folderItem.setOnClickListener(e -> {
                o.dismiss();
                openFolder(folder.id);
            });
            o.addView(folderItem, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
//        o.setBlur(true);
        o.translate(-dp(8), -dp(4));
        o.setMaxHeight(dp(400));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.setGravity(Gravity.LEFT);
        o.show();

        return true;
    }

    private boolean hasUnmutedUnreadDialogs(MessagesController.DialogFilter folder) {
        final MessagesController messagesController = getMessagesController();
        final ArrayList<TLGen_Dialog> dialogs = folder.isDefault()
                ? messagesController.getDialogs(0)
                : messagesController.getAllDialogs();
        for (int i = 0; i < dialogs.size(); i++) {
            final TLGen_Dialog dialog = dialogs.get(i);
            if (!folder.isDefault()) {
                long dialogId = dialog.id;
                if (DialogObject.isEncryptedDialog(dialogId)) {
                    final TLRPC.EncryptedChat encryptedChat = messagesController.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
                    if (encryptedChat != null) {
                        dialogId = encryptedChat.user_id;
                    }
                }
                if (!folder.includesDialog(getAccountInstance(), dialogId, dialog)) {
                    continue;
                }
            }
            if ((messagesController.getDialogUnreadCount(dialog) > 0 || dialog.unread_mark)
                    && !messagesController.isDialogMuted(dialog.id, 0)) {
                return true;
            }
        }
        return false;
    }

    private class FolderCounterSpan extends ReplacementSpan {

        private static final float HEIGHT_DP = 17.333f;
        private final String count;
        private final boolean hasUnmutedUnreadDialogs;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float counterWidth;

        FolderCounterSpan(int count, boolean hasUnmutedUnreadDialogs) {
            this.count = String.valueOf(count);
            this.hasUnmutedUnreadDialogs = hasUnmutedUnreadDialogs;
            textPaint.setTextSize(AndroidUtilities.dpf2(11));
            textPaint.setTypeface(AndroidUtilities.bold());
            counterWidth = Math.max(dp(HEIGHT_DP - 10), textPaint.measureText(this.count)) + dp(10);
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            return (int) Math.ceil(dp(5) + counterWidth);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            final float left = x + dp(5);
            final float centerY = (top + bottom) / 2f + dp(1);
            final float halfHeight = dp(HEIGHT_DP) / 2f;
            backgroundPaint.setColor(getThemedColor(
                hasUnmutedUnreadDialogs ?
                    Theme.key_featuredStickers_addButton :
                    Theme.key_chats_tabUnreadUnactiveBackground
            ));
            textPaint.setColor(getThemedColor(Theme.key_actionBarDefault));
            AndroidUtilities.rectTmp.set(left, centerY - halfHeight, left + counterWidth, centerY + halfHeight);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, halfHeight, halfHeight, backgroundPaint);
            final Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            final float baseline = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f;
            canvas.drawText(count, left + (counterWidth - textPaint.measureText(count)) / 2f, baseline, textPaint);
        }
    }

    private void openFolder(int folderId) {
        if (viewPager.getCurrentPosition() == positionChats() && dialogsActivity != null) {
            dialogsActivity.scrollToFolder(folderId);
        } else {
            if (dialogsActivity == null) {
                prepareDialogsActivity(null);
            }
            pendingFolderId = folderId;
            selectTab(positionChats(), true);
            viewPager.scrollToPosition(positionChats());
        }
    }

    private ArrayList<Integer> activeAccounts() {
        final ArrayList<Integer> accountNumbers = new ArrayList<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                accountNumbers.add(a);
            }
        }
        Collections.sort(accountNumbers, (o1, o2) -> {
            long l1 = UserConfig.getInstance(o1).loginTime;
            long l2 = UserConfig.getInstance(o2).loginTime;
            if (l1 > l2) {
                return 1;
            } else if (l1 < l2) {
                return -1;
            }
            return 0;
        });

        return accountNumbers;
    }

    private void addNextAccount() {
        if (destroyed) return;
        final int slot = UserConfig.findFreeAccountSlot();
        if (slot >= 0) presentFragment(new LoginActivity(slot));
    }

    private void switchExistingAccount(int account) {
        if (!destroyed && account != currentAccount && UserConfig.getInstance(account).isClientActivated()
                && LaunchActivity.instance != null) {
            LaunchActivity.instance.switchToAccount(account, true);
        }
    }

    public boolean openAccountSelector(View button) {
        final ArrayList<Integer> accountNumbers = activeAccounts();
        ItemOptions o = ItemOptions.makeOptions(this, button);
        if (UserConfig.canAddAccount()) {
            o.add(R.drawable.msg_addbot, getString(R.string.AddAccount), this::addNextAccount);
        }

        if (SharedConfig.isOriGramDeveloperMode()) {
            o.add(R.drawable.menu_download_round, "Dump Canvas", () -> AndroidUtilities.runOnUIThread(this::dumpCanvas, 1000));
            o.add(R.drawable.menu_feature_paid, "Test", () -> presentFragment(new NestedRecyclerCoordinatorTestActivity()));
        }

        if (accountNumbers.size() > 0) {
            if (o.getItemsCount() > 0) o.addGap();
            for (int acc : accountNumbers) {
                final int account = acc;
                final View btn = accountView(acc, currentAccount == acc);
                btn.setOnClickListener(v -> {
                    if (currentAccount == account) return;
                    o.dismiss();
                    switchExistingAccount(account);
                });
                o.addView(btn, LayoutHelper.createLinear(230, 48));
            }
        }

        o.setMaxHeight(dp(400));
        o.setBlur(true);
        o.translate(0, -dp(4));
        final ShapeDrawable bg = Theme.createRoundRectDrawable(dp(28), getThemedColor(Theme.key_windowBackgroundWhite));
        bg.getPaint().setShadowLayer(dp(6), 0, dp(1), Theme.multAlpha(0xFF000000, 0.15f));
        o.setScrimViewBackground(bg);
        o.show();

        HintsController.Hint.AccountSwitchHint.doNotShowAgain();

        return true;
    }

    public LinearLayout accountView(int account, boolean selected) {
        final LinearLayout btn = new LinearLayout(getContext());
        btn.setOrientation(LinearLayout.HORIZONTAL);
        ThemeBind.selectorBackground(btn, Theme.createRadSelectorDrawable(getThemedColor(Theme.key_listSelector), 0, 0), null, ThemeBind.of(Theme.key_listSelector), getResourceProvider());

        final TLGen_User user = UserConfig.getInstance(account).getCurrentUser();

        final AvatarDrawable avatarDrawable = new AvatarDrawable();
        avatarDrawable.setInfo(account, user);

        final FrameLayout avatarContainer = new FrameLayout(getContext()) {
            private final Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (selected) {
                    selectedPaint.setStyle(Paint.Style.STROKE);
                    selectedPaint.setStrokeWidth(dp(1.33f));
                    selectedPaint.setColor(getThemedColor(Theme.key_featuredStickers_addButton));
                    canvas.drawCircle(getWidth() / 2.0f, getHeight() / 2.0f, dp(16), selectedPaint);
                }
                super.dispatchDraw(canvas);
            }
        };
        btn.addView(avatarContainer, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));

        final BackupImageView avatarView = new BackupImageView(getContext());
        if (selected) {
            avatarView.setScaleX(0.833f);
            avatarView.setScaleY(0.833f);
        }
        avatarView.setRoundRadius(dp(16));
        avatarView.getImageReceiver().setCurrentAccount(account);
        avatarView.setForUserOrChat(user, avatarDrawable);
        avatarContainer.addView(avatarView, LayoutHelper.createLinear(32, 32, Gravity.CENTER, 1, 1, 1, 1));

        final TextView textView = new TextView(getContext());
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        ThemeBind.textColor(textView, Theme.key_dialogTextBlack, getResourceProvider());
        textView.setText(UserObject.getUserName(user));
        textView.setMaxLines(2);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        btn.addView(textView, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 13, 0, 14, 0));

        return btn;
    }

    @Override
    protected void onViewPagerScrollEnd() {
        onMainTabsScrollEnd();
    }

    private void onMainTabsScrollEnd() {
        if (tabsView != null) {
            selectTab(viewPager.getCurrentPosition(), true);
            setGestureSelectedOverride(0, false);
        }
        blur3_invalidateBlur();

        if (viewPager != null) {
            final int currentPosition = viewPager.getCurrentPosition();
            checkReplacedFragments(true);
            // Keep the stock lifecycle: profile is released on exit; News uses the normal pager cache.
            if (currentPosition != positionProfile()) {
                dropFragmentAtPosition(positionProfile());
            }
            if (pendingFolderId != null && currentPosition == positionChats() && dialogsActivity != null) {
                dialogsActivity.scrollToFolder(pendingFolderId);
                pendingFolderId = null;
            }
        }
        if (optionalTabsPending) {
            // the pager is still ending its scroll: the pages swap after that
            optionalTabsPending = false;
            AndroidUtilities.runOnUIThread(this::checkOptionalTabs);
        }
    }

    @Override
    protected void onViewPagerTabAnimationUpdate(boolean manual) {
        final boolean isDragByGesture = !manual;

        if (tabsView != null) {
            final float position = viewPager.getPositionAnimated();
            setGestureSelectedOverride(position, isDragByGesture);
            if (isDragByGesture) {
                selectTab(Math.round(position), true);
            }
        }

        checkUi_fadeView();
        blur3_invalidateBlur();
        contentView.invalidate();
    }


    @Override
    protected int getFragmentsCount() {
        return callsTabShown ? TABS_COUNT : TABS_COUNT - 1;
    }

    @Override
    protected int getStartPosition() {
        return positionChats();
    }

    private boolean openProfileInitially;
    private int settingsOriginTab = -1;
    private boolean keepNextProfileActionsPosition;

    void markProfileAccountSwitch() {
        keepNextProfileActionsPosition = true;
    }

    MainTabsActivity openProfileInitially() {
        openProfileInitially = true;
        return this;
    }

    boolean isOpeningProfileInitially() {
        return openProfileInitially;
    }

    // Preserve the logical tab, not its position (News and Calls can differ by account).
    int getSettingsOriginTab() {
        if (viewPager == null) return INDEX_PROFILE;
        final int position = viewPager.getCurrentPosition();
        if (position == positionProfile()) return INDEX_PROFILE;
        if (position == positionChats()) return INDEX_CHATS;
        if (position == positionNewsOrContacts()) return newsTabShown ? INDEX_NEWS : INDEX_CONTACTS;
        if (callsTabShown && position == POSITION_CALLS) return INDEX_CALLS;
        return INDEX_CHATS;
    }

    MainTabsActivity openSettingsOriginInitially(int tab) {
        settingsOriginTab = tab;
        if (tab == INDEX_PROFILE) openProfileInitially = true;
        return this;
    }

    static int defaultSettingsOriginTab() {
        return INDEX_PROFILE;
    }

    @Override
    protected int getInitialPosition() {
        if (openProfileInitially) return positionProfile();
        if (settingsOriginTab == INDEX_CHATS
                || settingsOriginTab == INDEX_NEWS && !newsTabShown
                || settingsOriginTab == INDEX_CONTACTS && newsTabShown
                || settingsOriginTab == INDEX_CALLS && !callsTabShown) return positionChats();
        if (settingsOriginTab != -1) {
            int position = indexToPosition(settingsOriginTab);
            return position < 0 ? positionChats() : position;
        }
        return super.getInitialPosition();
    }

    private DialogsActivity dialogsActivity;
    private org.telegram.ui.Components.OriGramDrawer oriGramDrawer;

    private boolean canOpenDrawerFromEdge() {
        if (destroyed || isPaused() || hasShownSheet() || getVisibleDialog() != null && getVisibleDialog().isShowing()
                || !(getParentActivity() instanceof LaunchActivity)
                || ((LaunchActivity) getParentActivity()).getActionBarLayout().getLastFragment() != this) return false;
        BaseFragment visible = getCurrentVisibleFragment();
        return visible instanceof DialogsActivity && ((DialogsActivity) visible).oriGramCanOpenDrawer();
    }

    /** A guaranteed navigation route, independent of the user's custom drawer composition. */
    boolean openOriGramHeaderNavigation(DialogsActivity source, View anchor) {
        if (!oriGramCapsuleHidden) return openOriGramDrawer(source);
        if (destroyed || isPaused() || anchor == null || getParentActivity() == null
                || source != getCurrentVisibleFragment() || !source.oriGramCanOpenDrawer()
                || hasShownSheet() || oriGramDrawer != null) return false;
        ItemOptions menu = ItemOptions.makeOptions(this, anchor);
        for (final int id : oriGramTabOrder()) {
            if (id == INDEX_CHATS || org.telegram.messenger.OriGramMainTabOrder.isAction(id)
                    || !org.telegram.messenger.OriGramMainTabOrder.available(id, newsTabShown, callsTabShown)) continue;
            int title = id == INDEX_PROFILE ? R.string.MainTabsProfile
                    : id == INDEX_NEWS ? R.string.NewsTitle
                    : id == INDEX_CONTACTS ? R.string.MainTabsContacts : R.string.MainTabsCalls;
            menu.add(getString(title), () -> {
                if (destroyed || isPaused() || viewPager == null || viewPager.isTouch() || viewPager.isManualScrolling()
                        || !org.telegram.messenger.OriGramMainTabOrder.available(id, newsTabShown, callsTabShown)) return;
                int position = indexToPosition(id);
                selectTab(position, true);
                viewPager.scrollToPosition(position);
            });
        }
        menu.addGap();
        menu.add(R.drawable.msg_settings_old, getString(R.string.Settings), () -> openOriGramTabAction(INDEX_SETTINGS, null));
        OriGramSystemIconInstaller.setNavigationBadge(menu.getLast(),
                OriGramSystemIconInstaller.hasUnseenUpdate(currentAccount) && oriGramUpdateTab(currentAccount) < 0, getResourceProvider());
        menu.add(R.drawable.outline_saved_24, getString(R.string.SavedMessages), () -> openOriGramTabAction(INDEX_SAVED, null));
        if (org.telegram.messenger.OriGramMainTabOrder.visible(INDEX_DRAFTS, newsTabShown, callsTabShown, oriGramTabVisibilityOverrides())) {
            menu.add(R.drawable.filled_fab_compose_32, OriGramAttachmentDraftsActivity.title(),
                    () -> openOriGramTabAction(INDEX_DRAFTS, null));
        }
        menu.addGap();
        menu.add(org.telegram.messenger.OriGramSettingsStrings.ogText("main_tabs_open_drawer"), () -> openOriGramDrawer(source));
        menu.setGravity(Gravity.LEFT);
        menu.show();
        return true;
    }

    boolean openOriGramDrawer(DialogsActivity source) {
        return openOriGramDrawer(source, org.telegram.ui.Components.OriGramDrawerItems.side()
                == org.telegram.ui.Components.OriGramDrawerItems.RIGHT, false);
    }

    boolean openOriGramChatPanel(DialogsActivity source) {
        return org.telegram.ui.Components.OriGramDrawerItems.side()
                == org.telegram.ui.Components.OriGramDrawerItems.SPLIT
                && openOriGramDrawer(source, true, false);
    }

    private boolean openOriGramDrawer(DialogsActivity source, boolean fromRight, boolean gesture) {
        if (destroyed || contentView == null || !contentView.isAttachedToWindow()
                || getCurrentVisibleFragment() != source || hasShownSheet() || !source.oriGramCanOpenDrawer()) return false;
        if (oriGramDrawer != null) return true;
        org.telegram.ui.Components.OriGramDrawer drawer =
                new org.telegram.ui.Components.OriGramDrawer(contentView.getContext(), resourceProvider,
                        currentAccount, fromRight, () -> {
                            oriGramDrawer = null;
                            refreshOrigramBadge(false);
                        });
        oriGramDrawer = drawer;
        final int drawerAccount = currentAccount;
        final long drawerOwner = UserConfig.getInstance(drawerAccount).getClientUserId();
        drawer.setActionGuard(() -> !destroyed && !isPaused() && currentAccount == drawerAccount
                && drawerOwner != 0 && UserConfig.getInstance(drawerAccount).getClientUserId() == drawerOwner
                && getCurrentVisibleFragment() == source);
        Runnable editDrawer = () -> {
            OriGramDrawerSettingsActivity editor = new OriGramDrawerSettingsActivity();
            editor.setCurrentAccount(drawerAccount);
            presentFragment(editor);
        };
        boolean split = org.telegram.ui.Components.OriGramDrawerItems.side()
                == org.telegram.ui.Components.OriGramDrawerItems.SPLIT;
        if (split) org.telegram.ui.Components.OriGramDrawerLayout.ensureSplitLayout(currentAccount);
        boolean showProfile = !split || (fromRight
                ? org.telegram.ui.Components.OriGramDrawerItems.RIGHT
                : org.telegram.ui.Components.OriGramDrawerItems.LEFT)
                == org.telegram.ui.Components.OriGramDrawerItems.profileSide();
        if (!showProfile) {
            drawer.setPanelHeader();
        } else {
            ArrayList<View> accountRows = new ArrayList<>();
            for (int account : activeAccounts()) {
                boolean selected = account == currentAccount;
                View row = accountView(account, selected);
                row.setSelected(selected);
                row.setFocusable(true);
                row.setOnClickListener(v -> drawer.close(selected ? null : () -> switchExistingAccount(account)));
                accountRows.add(row);
            }
            drawer.setAccountSection(accountRows,
                    UserConfig.canAddAccount() ? this::addNextAccount : null);
        }
        boolean dark = source.oriGramIsCurrentThemeDark();
        java.util.EnumMap<org.telegram.ui.Components.OriGramDrawerItems.Item, Runnable> actions =
                new java.util.EnumMap<>(org.telegram.ui.Components.OriGramDrawerItems.Item.class);
        for (org.telegram.ui.Components.OriGramDrawerItems.Item item :
                org.telegram.ui.Components.OriGramDrawerItems.visibleItems()) {
            Runnable action;
            switch (item) {
                case COMPOSE: action = source::openWriteContacts; break;
                case SAVED: action = () -> {
                    Bundle args = new Bundle();
                    args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
                    presentFragment(new ChatActivity(args));
                }; break;
                case ARCHIVE:
                    if (!source.oriGramHasArchive()) continue;
                    action = source::oriGramOpenArchiveFromDrawer; break;
                case GROUP: action = source::oriGramCreateGroup; break;
                case CHANNEL: action = source::oriGramCreateChannel; break;
                case CONTACTS: action = () -> presentFragment(new ContactsActivity(null)); break;
                case CALLS: action = () -> presentFragment(new CallLogActivity()); break;
                case SETTINGS: action = () -> presentFragment(new SettingsActivity()); break;
                case THEME: action = source::oriGramToggleDayNight; break;
                case FOLDERS: action = () -> presentFragment(new FiltersSetupActivity()); break;
                case APPEARANCE: action = () -> presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)); break;
                case NOTIFICATIONS: action = () -> presentFragment(new NotificationsSettingsActivity()); break;
                case PRIVACY: action = () -> presentFragment(new PrivacySettingsActivity()); break;
                case DATA: action = () -> presentFragment(new DataSettingsActivity()); break;
                case STORAGE: action = () -> presentFragment(new CacheControlActivity()); break;
                case PROXY: action = () -> presentFragment(new ProxyListActivity()); break;
                case DEVICES: action = () -> presentFragment(new SessionsActivity(0)); break;
                case LANGUAGE: action = () -> presentFragment(new LanguageSelectActivity()); break;
                case EDIT_DRAWER: action = editDrawer; break;
                case DRAFT_INVENTORY: action = () -> {
                    OriGramAttachmentDraftsActivity page = new OriGramAttachmentDraftsActivity();
                    page.setCurrentAccount(currentAccount);
                    presentFragment(page);
                }; break;
                default: continue;
            }
            actions.put(item, action);
        }
        int panel = !split ? org.telegram.ui.Components.OriGramDrawerItems.BOTH
                : fromRight ? org.telegram.ui.Components.OriGramDrawerItems.RIGHT
                : org.telegram.ui.Components.OriGramDrawerItems.LEFT;
        boolean hasEditor = false;
        if (actions.containsKey(org.telegram.ui.Components.OriGramDrawerItems.Item.EDIT_DRAWER)) {
            for (ArrayList<String> row : org.telegram.ui.Components.OriGramDrawerLayout.rowsForPanel(currentAccount, panel)) {
                if (row.contains(org.telegram.ui.Components.OriGramDrawerItems.Item.EDIT_DRAWER.key)) {
                    hasEditor = true;
                    break;
                }
            }
        }
        if (!hasEditor) drawer.setEditorAction(editDrawer);
        drawer.setDestinations(currentAccount, dark, panel, actions, did -> {
            Bundle args = org.telegram.ui.Components.OriGramDrawerChats.chatArguments(currentAccount, did);
            if (args == null || destroyed || !getMessagesController().checkCanOpenChat(args, this)) return;
            ChatActivity chat = new ChatActivity(args);
            chat.setCurrentAccount(currentAccount);
            presentFragment(chat);
        });
        drawer.setReadStateAction((did, read) -> {
            if (destroyed || currentAccount != drawerAccount || getCurrentVisibleFragment() != source) return;
            source.oriGramSetDrawerReadState(did, read);
        });
        drawer.setMuteStateAction((did, mute) -> {
            if (destroyed || currentAccount != drawerAccount || getCurrentVisibleFragment() != source) return;
            source.oriGramSetDrawerMuteState(did, mute);
        });
        if (showProfile) drawer.setProfileAction(this::openProfileFromSettings);
        refreshOrigramBadge(false);
        contentView.addView(drawer, LayoutHelper.createFrame(-1, -1));
        drawer.bringToFront();
        if (!gesture) drawer.open();
        return true;
    }

    private void dismissOriGramDrawer() {
        if (oriGramDrawer != null) oriGramDrawer.dismissImmediately();
    }

    @Override public org.telegram.ui.Components.OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        if (oriGramDrawer != null) {
            org.telegram.ui.Components.OriGramDrawer drawer = oriGramDrawer;
            return org.telegram.ui.Components.OriGramSheetMotion.BackMotion.consume(drawer, drawer::close);
        }
        return super.createOriGramBackMotion();
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (oriGramDrawer != null) {
            if (invoked) oriGramDrawer.close();
            return false;
        }
        final boolean result = super.onBackPressed(invoked);
        if (result) {
            final int startPosition = getStartPosition();
            if (viewPager.getCurrentPosition() != startPosition) {
                if (invoked) {
                    viewPager.scrollToPosition(startPosition);
                }
                return false;
            }
        }
        return result;
    }

    public DialogsActivity prepareDialogsActivity(Bundle bundle) {
        if (bundle == null) {
            bundle = new Bundle();
        }

        bundle.putBoolean("hasMainTabs", true);
        dialogsActivity = new DialogsActivity(bundle);
        dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
        putFragmentAtPosition(positionChats(), dialogsActivity);
        return dialogsActivity;
    }

    @Override
    protected BaseFragment createBaseFragmentAt(int position) {
        if (position == positionNewsOrContacts()) {
            if (newsTabShown) {
                return new NewsActivity();
            }
            Bundle args = new Bundle();
            args.putBoolean("needPhonebook", true);
            args.putBoolean("needFinishFragment", false);
            args.putBoolean("hasMainTabs", true);
            return new ContactsActivity(args);
        } else if (callsTabShown && position == POSITION_CALLS) {
            Bundle args = new Bundle();
            args.putBoolean("needFinishFragment", false);
            args.putBoolean("hasMainTabs", true);
            return new CallLogActivity(args);
        } else if (position == positionChats()) {
            Bundle args = new Bundle();
            args.putBoolean("hasMainTabs", true);
            dialogsActivity = new DialogsActivity(args);
            dialogsActivity.setMainTabsActivityController(new MainTabsActivityControllerImpl());
            return dialogsActivity;
        } else if (position == positionSettings()) {
            Bundle args = new Bundle();
            args.putBoolean("hasMainTabs", true);
            SettingsActivity settings = new SettingsActivity(args);
            settings.setCurrentAccount(currentAccount);
            return settings;
        } else if (position == positionProfile()) {
            Bundle args = new Bundle();
            args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
            args.putBoolean("my_profile", true);
            // args.putBoolean("expandPhoto", true);
            args.putBoolean("hasMainTabs", true);
            args.putBoolean("ori_keep_profile_actions_position", keepNextProfileActionsPosition);
            keepNextProfileActionsPosition = false;
            return new ProfileActivity(args);
        }
        return null;
    }

    void closeSettingsTab() {
        if (viewPager != null && viewPager.getCurrentPosition() == positionSettings()) {
            selectTab(positionChats(), true);
            viewPager.scrollToPosition(positionChats());
        }
    }

    void openProfileFromSettings() {
        if (viewPager != null && viewPager.getCurrentPosition() != positionProfile()) {
            viewPager.setPosition(positionProfile());
            selectTab(positionProfile(), false);
        }
    }

    /** [NEWS-PREVIEW] A tab (News) hides the tab bar while its preview stands over the blurred screen. */
    public void setTabsVisibleByTab(boolean visible) {
        animatorTabsVisible.setValue(visible, true);
    }

    public DialogsActivity getDialogsActivity() {
        return dialogsActivity;
    }

    /* */

    public GlassTabView[] tabs;

    public void selectTab(int position, boolean animated) {
        for (int a = 0; a < tabs.length; a++) {
            GlassTabView tab = tabs[a];
            tab.setSelected(indexToPosition(a) == position, animated);
        }
    }

    public void setGestureSelectedOverride(float animatedPosition, boolean allow) {
        for (int index = 0; index < tabs.length; index++) {
            final int position = indexToPosition(index);
            if (position < 0) {
                tabs[index].setGestureSelectedOverride(0f, false);
                continue;
            }
            final float visibility = Math.max(0, 1f - Math.abs(position - animatedPosition));
            tabs[index].setGestureSelectedOverride(visibility, allow);
        }
        tabsView.invalidate();
    }


    /* * */

    public interface TabFragmentDelegate {
        default boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
            return false;
        }

        default void onParentScrollToTop() {

        }

        default void onParentTabAppear() {

        }

        default GlassSourceRenderNode getGlassSource() {
            return null;
        }

        default GlassSourceRenderNode getFrostedGlassSource() {
            return null;
        }
    }

    @Override
    protected boolean canScrollForward(MotionEvent ev) {
        if (viewPager != null && viewPager.getCurrentPosition() == positionProfile()
                && !org.telegram.messenger.OriGramMainTabOrder.visible(INDEX_SETTINGS, newsTabShown, callsTabShown, oriGramTabVisibilityOverrides())) return false;
        return canScrollInternal(ev, true);
    }

    @Override
    protected boolean canScrollBackward(MotionEvent ev) {
        return canScrollInternal(ev, false);
    }

    private boolean canScrollInternal(MotionEvent ev, boolean forward) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment instanceof TabFragmentDelegate) {
            final TabFragmentDelegate delegate = (TabFragmentDelegate) fragment;
            return delegate.canParentTabsSlide(ev, forward);

        }

        return false;
    }


    /* * */

    private int navigationBarHeight;
    private int insetLeft;
    private int insetRight;

    @NonNull
    @Override
    protected WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);

        insetLeft = systemInsets.left;
        insetRight = systemInsets.right;

        navigationBarHeight = systemInsets.bottom;
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        updateLayoutWrapper.setPadding(0, 0, 0, navigationBarHeight);

        ViewGroup.MarginLayoutParams lp;
        {
            final int height = navigationBarHeight + updateLayoutHeight + (oriGramCapsuleHidden ? 0 : dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
            lp = (ViewGroup.MarginLayoutParams) fadeView.getLayoutParams();
            if (lp.height != height) {
                lp.height = height;
                fadeView.setLayoutParams(lp);
            }
        }
        {
            int bottomMargin = isUpdateLayoutVisible ? (navigationBarHeight + updateLayoutHeight) : 0;
            if (tabletLayout && !oriGramCapsuleHidden) {
                bottomMargin = Math.max(bottomMargin, navigationBarHeight + dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
            }
            lp = (ViewGroup.MarginLayoutParams) viewPager.getLayoutParams();
            if (lp.bottomMargin != bottomMargin || lp.leftMargin != systemInsets.left || lp.rightMargin != systemInsets.right) {
                lp.leftMargin = systemInsets.left;
                lp.rightMargin = systemInsets.right;
                lp.bottomMargin = bottomMargin;
                viewPager.setLayoutParams(lp);
            }
        }

        tabsViewWrapper.setPadding(systemInsets.left, 0, systemInsets.right, navigationBarHeight);

        final WindowInsetsCompat consumed = isUpdateLayoutVisible ?
            insets.inset(0, 0, 0, navigationBarHeight) : insets;

        checkUi_tabsPosition();
        checkUi_fadeView();

        return super.onApplyWindowInsets(v, consumed);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.notificationsCountUpdated || id == NotificationCenter.updateInterfaces) {
            checkUnreadCount(fragmentView != null && fragmentView.isAttachedToWindow());
        } else if (id == NotificationCenter.appUpdateLoading) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(null);
                updateLayout.updateAppUpdateViews(currentAccount, true);
            }
        } else if (id == NotificationCenter.fileLoaded) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            String path = (String) args[0];
            if (SharedConfig.isAppUpdateAvailable()) {
                String name = FileLoader.getAttachFileName(SharedConfig.pendingAppUpdate.document);
                if (name.equals(path) && updateLayout != null) {
                    updateLayout.updateAppUpdateViews(currentAccount, true);
                }
            }
        } else if (id == NotificationCenter.fileLoadProgressChanged) {
            if (updateLayout != null) {
                updateLayout.updateFileProgress(args);
            }
        } else if (id == NotificationCenter.appUpdateAvailable) {
            if (updateLayout != null && LaunchActivity.instance != null) {
                updateLayout.updateAppUpdateViews(currentAccount, LaunchActivity.instance.getMainFragmentsStackSize() == 1);
            }
        } else if (id == NotificationCenter.needSetDayNightTheme) {
            clearAllHiddenFragments();
        } else if (id == NotificationCenter.mainUserInfoChanged) {
            if (tabs != null && tabs[INDEX_PROFILE] != null) {
                tabs[INDEX_PROFILE].updateUserAvatar(currentAccount);
            }
        } else if (id == NotificationCenter.contactsPermissionBadgeCheck) {
            checkContactsTabBadge();
        } else if (id == NotificationCenter.appConfigUpdated || id == NotificationCenter.currentUserPremiumStatusChanged || id == NotificationCenter.callTabsVisibleToggled) {
            checkOptionalTabs(); // news_feed changed (or Premium, for "premium"), or the user's Calls tab
        }
    }

    /** News or Contacts, optional Calls: the tabs and their pages follow the news_feed app config and the user's Calls tab setting. */
    private void checkOptionalTabs() {
        final boolean news = getMessagesController().newsFeedAllowed();
        final boolean calls = getMessagesController().callsTabShown();
        final boolean newsChanged = news != newsTabShown, callsChanged = calls != callsTabShown;
        if (!newsChanged && !callsChanged) {
            return;
        }
        if (destroyed) {
            return; // a deferred check after the tabs were closed
        }
        if ((newsChanged || callsChanged) && fragmentView != null && viewPager != null && (viewPager.isTouch() || viewPager.isManualScrolling())) {
            // News moves Chats between the first and the second page: the pages swap only while the pager rests. A second
            // page left from a drag the pager refused doesn't hold it up: setPosition() removes it.
            optionalTabsPending = true;
            return;
        }
        if (callsChanged && callsTabShown && fragmentView != null && viewPager != null
                && viewPager.getCurrentPosition() == POSITION_CALLS) {
            viewPager.setPosition(positionChats());
        }
        newsTabShown = news;
        callsTabShown = calls;
        if (newsChanged) {
            // Chats and the page that was News or Contacts change places, each with its fragment (Chats keeps its state
            // and stays on screen if it was); then that page, of the wrong kind now, is replaced when its kind changes.
            swapFragmentPositions(0, 1);
            final boolean replaceFirst = replaceFragmentAtPosition[0];
            replaceFragmentAtPosition[0] = replaceFragmentAtPosition[1];
            replaceFragmentAtPosition[1] = replaceFirst;
            replaceFragmentAtPosition[positionNewsOrContacts()] = true;
        }
        if (callsChanged) {
            // Profile and Settings both shift when Calls is inserted or removed.
            if (callsTabShown) {
                swapFragmentPositions(3, 4);
                swapFragmentPositions(2, 3);
            } else {
                swapFragmentPositions(2, 3);
                swapFragmentPositions(3, 4);
                dropFragmentAtPosition(4);
            }
        }
        if (fragmentView != null && tabsView != null) {
            checkUi_optionalTabsVisible(fragmentView.isAttachedToWindow());
            checkContactsTabBadge();
            if (newsChanged || callsChanged) selectTab(viewPager.getCurrentPosition(), false);
        }
        checkReplacedFragments(false);
    }

    /**
     * Drops the pages marked in {@link #replaceFragmentAtPosition}: each is made anew, of its new kind, when it is next opened.
     * A page is never dropped while the pager shows it: the one the pager rests on first gives way to Chats, and while the pager
     * moves (a swipe, or a scroll to a tab, may hold the page as one of its two) the scroll's end comes back here.
     */
    private void checkReplacedFragments(boolean fromScrollEnd) {
        if (fragmentView == null || viewPager == null) {
            // no views: the pager made with them binds the new page
            for (int position = 0; position < replaceFragmentAtPosition.length; position++) {
                if (replaceFragmentAtPosition[position]) {
                    dropFragmentAtPosition(position);
                    replaceFragmentAtPosition[position] = false;
                }
            }
            return;
        }
        if (viewPager.isTouch() || viewPager.isManualScrolling() || viewPager.getViewPages()[1] != null) {
            return;
        }
        final int currentPosition = viewPager.getCurrentPosition();
        for (int position = 0; position < replaceFragmentAtPosition.length; position++) {
            if (!replaceFragmentAtPosition[position]) {
                continue;
            }
            if (currentPosition != position) {
                dropFragmentAtPosition(position);
                replaceFragmentAtPosition[position] = false;
            } else if (fromScrollEnd) {
                // the pager is still ending its scroll: it starts the next one after that
                AndroidUtilities.runOnUIThread(() -> checkReplacedFragments(false));
            } else {
                viewPager.scrollToPosition(positionChats());
                selectTab(positionChats(), true);
            }
        }
    }

    private void checkUi_optionalTabsVisible(boolean animated) {
        if (tabsView != null) {
            final boolean hiddenCapsule = isOriGramCapsuleHidden();
            if (oriGramCapsuleHidden != hiddenCapsule) {
                oriGramCapsuleHidden = hiddenCapsule;
                checkUi_tabsPosition();
                checkUi_fadeView();
                if (contentView != null) androidx.core.view.ViewCompat.requestApplyInsets(contentView);
            }
            final int hidden = oriGramTabVisibilityOverrides();
            if (viewPager != null && viewPager.getCurrentPosition() == positionSettings()
                    && !org.telegram.messenger.OriGramMainTabOrder.visible(INDEX_SETTINGS, newsTabShown, callsTabShown, hidden)
                    && !viewPager.isTouch() && !viewPager.isManualScrolling()) {
                viewPager.setPosition(positionChats());
                selectTab(positionChats(), false);
            }
            for (int id = 0; id < tabs.length; id++) {
                boolean visible = org.telegram.messenger.OriGramMainTabOrder.visible(id, newsTabShown, callsTabShown, hidden);
                tabsView.setViewVisible(tabs[id], visible, animated);
                tabs[id].setEnabled(visible);
                tabs[id].setImportantForAccessibility(visible ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                        : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            refreshOrigramBadge(animated);
        }
    }

    private NotificationCenter.ObserversGroup observersGroup;

    @Override
    public boolean onFragmentCreate() {
        observersGroup = NotificationCenter.getInstance(currentAccount)
            .createObserversGroup(this)
            .add(NotificationCenter.fileLoaded)
            .add(NotificationCenter.fileLoadProgressChanged)
            .add(NotificationCenter.fileLoadFailed)
            .add(NotificationCenter.notificationsCountUpdated)
            .add(NotificationCenter.updateInterfaces)
            .add(NotificationCenter.mainUserInfoChanged)
            .add(NotificationCenter.contactsPermissionBadgeCheck)
            .add(NotificationCenter.appConfigUpdated)
            .add(NotificationCenter.currentUserPremiumStatusChanged)
            .add(NotificationCenter.callTabsVisibleToggled)
            .addGlobal(NotificationCenter.appUpdateAvailable)
            .addGlobal(NotificationCenter.appUpdateLoading)
            .addGlobal(NotificationCenter.needSetDayNightTheme);

        // newsTabShown and callsTabShown are set in the constructor (Chats may already be placed); a change since then
        // goes through checkOptionalTabs(), which moves the pages with them
        checkOptionalTabs();

        return super.onFragmentCreate();
    }

    private boolean destroyed;

    @Override
    public void onFragmentDestroy() {
        dismissOriGramDrawer();
        destroyed = true;
        OriGramSystemIconInstaller.removeUpdateListener(origramBadgeChanged);
        AndroidUtilities.cancelRunOnUIThread(origramBadgePoll);
        Bulletin.removeDelegate(this);
        Bulletin.removeDelegate(contentView);

        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }

        super.onFragmentDestroy();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_TABS_VISIBLE) {
            checkUi_tabsPosition();
            checkUi_fadeView();
        }
    }

    private void checkUi_fadeView() {
        if (viewPager == null || fadeView == null) {
            return;
        }

        final float animatedPosition = viewPager.getPositionAnimated();
        final float isProfile = 1f - MathUtils.clamp(Math.abs(positionProfile() - animatedPosition), 0, 1);
        final float hide = 1f - AndroidUtilities.getNavigationBarThirdButtonsFactor(0, 1f, navigationBarHeight);
        float alpha = (1f - isProfile * hide) * animatorTabsVisible.getFloatValue();
        if (tabletLayout || oriGramCapsuleHidden) {
            alpha = 0.0f;
        }

        fadeView.setAlpha(alpha);
        fadeView.setTranslationY(isProfile * dp(48));
        fadeView.setVisibility(alpha > 0 ? View.VISIBLE : View.GONE);
    }

    private void checkUi_tabsPosition() {
        if (tabsViewWrapper == null || tabsView == null || updateLayoutWrapper == null) return;
        final boolean isUpdateLayoutVisible = updateLayoutWrapper.isUpdateLayoutVisible();
        final int updateLayoutHeight = isUpdateLayoutVisible ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int normalY = -(updateLayoutHeight);
        final int hiddenY = normalY + dp(40);

        final float factor = oriGramCapsuleHidden ? 0f : animatorTabsVisible.getFloatValue();
        final float scale = lerp(0.85f, 1f, factor);

        tabsViewWrapper.setTranslationY(lerp(hiddenY, normalY, factor));
        tabsView.setClickable(factor > 1);
        tabsView.setEnabled(factor > 1);
        tabsView.setAlpha(factor);
        tabsView.setVisibility(factor > 0 ? View.VISIBLE : View.GONE);
        tabsViewWrapper.setVisibility(oriGramCapsuleHidden || factor <= 0f ? View.GONE : View.VISIBLE);
        tabsViewWrapper.setImportantForAccessibility(oriGramCapsuleHidden || factor <= 0f
                ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = super.getThemeDescriptions();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::blur3_updateColors;

        return themeDescriptions;
    }

    /* * */

    private class MainTabsActivityControllerImpl implements MainTabsActivityController {
        @Override
        public void setTabsVisible(boolean visible) {
            animatorTabsVisible.setValue(visible, true);
        }
    }


    /* Slide */

    @Override
    public boolean canBeginSlide() {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null && fragment.canBeginSlide();
    }

    @Override
    public void onBeginSlide() {
        super.onBeginSlide();
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onBeginSlide();
        }
    }

    @Override
    public void onSlideProgress(boolean isOpen, float progress) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.onSlideProgress(isOpen, progress);
        }
    }

    @Override
    public Animator getCustomSlideTransition(boolean topFragment, boolean backAnimation, float distanceToMove) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        return fragment != null ? fragment.getCustomSlideTransition(topFragment, backAnimation, distanceToMove) : null;
    }

    @Override
    public void prepareFragmentToSlide(boolean topFragment, boolean beginSlide) {
        final BaseFragment fragment = getCurrentVisibleFragment();
        if (fragment != null) {
            fragment.prepareFragmentToSlide(topFragment, beginSlide);
        }
    }


    private HintView2 accountSwitchHint;
    private boolean accountSwitchHintShown;

    private void showAccountChangeHint() {
        if (accountSwitchHintShown || oriGramCapsuleHidden || UserConfig.getActivatedAccountsCount() < 2) return;

        if (accountSwitchHint == null && HintsController.Hint.AccountSwitchHint.show()) {
            AndroidUtilities.runOnUIThread(() -> {
                if (getContext() == null || tabs == null || oriGramCapsuleHidden || isPaused()) return;

                final View v = tabs[INDEX_PROFILE];
                final float translate = (contentView.getWidth() - ((tabsView.getX() + v.getX()) + v.getWidth()) + v.getWidth() / 2f) / AndroidUtilities.density;

                accountSwitchHint = new HintView2(getContext(), HintView2.DIRECTION_BOTTOM);
                accountSwitchHint.setTranslationY(-navigationBarHeight + dp(4));
                accountSwitchHint.setPadding(dp(7.33f), 0, dp(7.33f), 0);
                accountSwitchHint.setMultilineText(false);
                accountSwitchHint.setCloseButton(true);
                accountSwitchHint.setText(getString(R.string.SwitchAccountHint));
                accountSwitchHint.setJoint(1, -translate + 7.33f);
                contentView.addView(accountSwitchHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL, 0, 0, 0, DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
                accountSwitchHint.setOnHiddenListener(() -> AndroidUtilities.removeFromParent(accountSwitchHint));
                accountSwitchHint.setDuration(8000);
                accountSwitchHint.show();

                HintsController.Hint.AccountSwitchHint.increment();
            }, 1500);
        }

        accountSwitchHintShown = true;
    }


    /* * */

    private final @NonNull GlassSourceColor iBlur3SourceColor;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabGlass;
    private final @Nullable GlassSourceRenderNode iBlur3SourceTabFrosted;

    /** The one the tabs draw now; null with the blur off, they are on the color then. */
    @Nullable
    private GlassSourceRenderNode getActiveTabSource() {
        if (oriGramCapsuleHidden) return null;
        final GlassSettings settings = GlassEngine.getCurrentGlassSettings();
        if (!settings.isBlurEnabled) {
            return null;
        }
        return settings.isLiquidGlassEnabled && Build.VERSION.SDK_INT >= 33 ? iBlur3SourceTabGlass : iBlur3SourceTabFrosted;
    }

    private final RectF fragmentPosition = new RectF();
    private final RectF tabsCapturePosition = new RectF();
    private final Runnable onFragmentGlassCaptured = this::blur3_onFragmentGlassCaptured;

    private void blur3_onFragmentGlassCaptured() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && iBlur3SourceTabGlass != null) {
            iBlur3SourceTabGlass.invalidateRenderer();
            iBlur3SourceTabFrosted.invalidateRenderer();
            blur3_invalidateBlur();
        }
    }

    /** The tabs go to the capture of the page under them: the full width, the place of the shown tabs whatever they do. */
    private void blur3_updateFragmentsGlass() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || contentView == null) {
            return;
        }

        final int updateLayoutHeight = updateLayoutWrapper != null && updateLayoutWrapper.isUpdateLayoutVisible() ? dp(UpdateLayoutWrapper.HEIGHT) : 0;
        final int bottom = contentView.getHeight() - navigationBarHeight - updateLayoutHeight - dp(DialogsActivity.MAIN_TABS_MARGIN);
        final int top = bottom - dp(DialogsActivity.MAIN_TABS_HEIGHT);

        for (int a = 0, N = fragmentsArr.size(); a < N; a++) {
            final BaseFragment fragment = fragmentsArr.valueAt(a).fragment;
            final View view = fragment.fragmentView;
            if (view == null || view.getWidth() <= 0 || !(fragment instanceof TabFragmentDelegate)) {
                continue;
            }
            if (oriGramCapsuleHidden || top >= view.getHeight()) {
                fragment.setParentGlass(null, null);
            } else {
                tabsCapturePosition.set(0, top - dp(1), view.getWidth(), bottom + dp(1));
                fragment.setParentGlass(tabsCapturePosition, onFragmentGlassCaptured);
            }
        }
    }

    private void blur3_invalidateBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || iBlur3SourceTabGlass == null || fragmentView == null) {
            return;
        }

        final int width = fragmentView.getMeasuredWidth();
        final int height = fragmentView.getMeasuredHeight();

        blur3_updateFragmentsGlass();
        final GlassSourceRenderNode source = getActiveTabSource();
        if (source != null) {
            source.setSize(width, height);
            source.updateDisplayListIfNeeded();
        }
    }

    private void blur3_updateFadeColors() {
        iBlur3SourceColor.setColor(getEstBackgroundColor());
        if (fadeView != null) {
            fadeView.invalidate();
        }
    }

    private void blur3_updateColors() {
        blur3_updateFadeColors();
        if (tabsViewBackground != null) {
            tabsViewBackground.updateColors();
        }
        blur3_invalidateBlur();
        if (fadeView != null) {
            fadeView.invalidate();
        }
        if (tabsView != null) {
            tabsView.invalidate();
        }
        if (tabs != null) {
            for (GlassTabView tabView : tabs) {
                tabView.updateColorsLottie();
            }
        }
    }

    @Override
    public EdgeToEdgeSupportMode getEdgeToEdgeSupportMode() {
        return EdgeToEdgeSupportMode.FULL;
    }

    @Override
    public void onThemeColorsChanged() {
        try {
            super.onThemeColorsChanged();
            blur3_updateColors();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhite);
    }
}
