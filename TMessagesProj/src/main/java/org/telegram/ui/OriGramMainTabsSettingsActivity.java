package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.animation.ValueAnimator;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OriGramCapsuleSlider;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.OriGramMainTabOrder;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.FragmentFloatingButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.glass.GlassTabView;

/** One interactive native capsule preview; taps edit the selection, never open real pages. */
public final class OriGramMainTabsSettingsActivity extends BaseFragment {
    private int[] order;
    private int overrides;
    private boolean capsuleHidden;
    private OriGramToggleButton labelsToggle;
    private OriGramDropdown floatingButtonsDropdown;
    private OriGramDropdown buttonsDropdown, selectorDropdown;
    private OriGramCapsuleSlider composeSize, storySize;
    private FloatingPreview floatingPreview;
    private int[] optionalIds = new int[0];
    private SimpleActionBarMenuOverlay dropdownOverlay;
    private int selected = OriGramMainTabOrder.CHATS;
    private boolean news, calls;
    private MainTabsLayout preview;
    private GlassTabView[] tabs;
    private OriGramActionButton reset;

    private final OriGramPreviewEditor.ResetMenu standaloneResetMenu = new OriGramPreviewEditor.ResetMenu();

    @Override public boolean onBackPressed(boolean invoked) {
        if (dropdownOverlay != null && dropdownOverlay.isOpened()) {
            if (invoked) dropdownOverlay.close(true);
            return false;
        }
        if (standaloneResetMenu.isOpen()) {
            if (invoked) standaloneResetMenu.close(true);
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override public void onFragmentDestroy() {
        cancelPreviewDrag();
        detachDropdownOverlay();
        standaloneResetMenu.dispose();
        super.onFragmentDestroy();
    }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(ogText("main_tabs_editor"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView root = new ScrollView(context);
        root.setFillViewport(true);
        root.setVerticalScrollBarEnabled(false);
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(16));
        root.addView(content, new ScrollView.LayoutParams(-1, -2));
        View sample = buildContent(context, content, false);
        content.addView(sample, 0, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout host = new FrameLayout(context);
        host.addView(root, new FrameLayout.LayoutParams(-1, -1));
        attachDropdownOverlay(host);
        registerControlResets((control, action) -> standaloneResetMenu.bindControl(host, control,
                getResourceProvider(), action, () -> reset.performClick()));
        fragmentView = host;
        return host;
    }

    OriGramPreviewLayout.SinglePage createInline(Context context, Runnable close) {
        OriGramPreviewLayout.SinglePage editor = new OriGramPreviewLayout.SinglePage(context,
                getResourceProvider(), ogText("main_tabs_editor"), close, false) {
            @Override protected int minimumSampleHeight(int natural) { return natural; }
            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                post(() -> {
                    if (isAttachedToWindow() && getParent() instanceof FrameLayout)
                        attachDropdownOverlay((FrameLayout) getParent());
                });
            }
            @Override public boolean handleBack(boolean invoked) {
                if (dropdownOverlay != null && dropdownOverlay.isOpened()) {
                    if (invoked) dropdownOverlay.close(true);
                    return true;
                }
                return super.handleBack(invoked);
            }
            @Override protected void onDetachedFromWindow() {
                detachDropdownOverlay();
                super.onDetachedFromWindow();
            }
        };
        editor.preview.setBackground(null);
        editor.preview.setClipToOutline(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), 0, dp(12), 0);
        editor.setSample(buildContent(context, content, true));
        editor.setControls(content);
        editor.setResetAction(getResourceProvider(), () -> reset.performClick());
        registerControlResets(editor::registerReset);
        editor.setOnDispose(() -> { detachDropdownOverlay(); cancelPreviewDrag(); });
        return editor;
    }

    private void registerControlResets(java.util.function.BiConsumer<View, Runnable> register) {
         register.accept(labelsToggle, () -> {
            cancelPreviewDrag();
            MainTabsActivity.setOriGramTabLabelsVisible(true);
            refresh(true);
        });
        register.accept(buttonsDropdown, () -> {
            cancelPreviewDrag();
            overrides = 0;
            MainTabsActivity.saveOriGramTabVisibilityOverrides(overrides);
            refresh(true);
        });
        register.accept(selectorDropdown, () -> {
            MainTabsLayout.setOriGramSelectorStyle(0);
            refresh(true);
        });
        register.accept(floatingButtonsDropdown, () -> {
            cancelPreviewDrag();
            OriGramFloatingButtons.resetVisibility();
            refresh(true);
        });
        register.accept(composeSize, () -> { OriGramFloatingButtons.setSize(OriGramFloatingButtons.COMPOSE, 48); refresh(true); });
        register.accept(storySize, () -> { OriGramFloatingButtons.setSize(OriGramFloatingButtons.STORY, 48); refresh(true); });
    }

    private void attachDropdownOverlay(FrameLayout host) {
        if (dropdownOverlay != null && dropdownOverlay.getParent() == host) return;
        detachDropdownOverlay();
        dropdownOverlay = new SimpleActionBarMenuOverlay(host.getContext());
        host.addView(dropdownOverlay, new FrameLayout.LayoutParams(-1, -1));
        buttonsDropdown.setStandaloneOverlay(dropdownOverlay);
        selectorDropdown.setStandaloneOverlay(dropdownOverlay);
        floatingButtonsDropdown.setStandaloneOverlay(dropdownOverlay);
    }

    private void detachDropdownOverlay() {
        if (dropdownOverlay == null) return;
        SimpleActionBarMenuOverlay overlay = dropdownOverlay;
        dropdownOverlay = null;
        if (buttonsDropdown != null) buttonsDropdown.setStandaloneOverlay(null);
        if (selectorDropdown != null) selectorDropdown.setStandaloneOverlay(null);
        if (floatingButtonsDropdown != null) floatingButtonsDropdown.setStandaloneOverlay(null);
        overlay.close(false);
        if (overlay.getParent() instanceof android.view.ViewGroup)
            ((android.view.ViewGroup) overlay.getParent()).removeView(overlay);
    }

    private static int tabTitle(int id) {
        switch (id) {
            case OriGramMainTabOrder.CHATS: return R.string.MainTabsChats;
            case OriGramMainTabOrder.PROFILE: return R.string.MainTabsProfile;
            case OriGramMainTabOrder.NEWS: return R.string.NewsTitle;
            case OriGramMainTabOrder.CONTACTS: return R.string.MainTabsContacts;
            case OriGramMainTabOrder.CALLS: return R.string.MainTabsCalls;
            case OriGramMainTabOrder.SETTINGS: return R.string.Settings;
            default: return R.string.SavedMessages;
        }
    }

    private static int tabIcon(int id) {
        switch (id) {
            case OriGramMainTabOrder.CHATS: return R.drawable.msg_discussion;
            case OriGramMainTabOrder.PROFILE: return R.drawable.msg_contacts;
            case OriGramMainTabOrder.NEWS: return R.drawable.msg_list;
            case OriGramMainTabOrder.CONTACTS: return R.drawable.msg_contacts;
            case OriGramMainTabOrder.CALLS: return R.drawable.msg_calls_regular;
            case OriGramMainTabOrder.SETTINGS: return R.drawable.msg_settings_old;
            default: return R.drawable.outline_saved_24;
        }
    }

    private void updateOptionalIds() {
        int[] next = java.util.stream.IntStream.of(OriGramMainTabOrder.CHATS, OriGramMainTabOrder.NEWS, OriGramMainTabOrder.CONTACTS,
                OriGramMainTabOrder.CALLS, OriGramMainTabOrder.PROFILE, OriGramMainTabOrder.SETTINGS, OriGramMainTabOrder.SAVED)
                .filter(id -> OriGramMainTabOrder.available(id, news, calls)).toArray();
        boolean changed = !java.util.Arrays.equals(optionalIds, next);
        optionalIds = next;
        if (buttonsDropdown != null && changed) {
            buttonsDropdown.setChoices(optionalTitles(), true);
            buttonsDropdown.setChoiceIcons(optionalIcons());
        }
    }

    private String[] optionalTitles() {
        String[] result = new String[optionalIds.length];
        for (int i = 0; i < result.length; i++) result[i] = org.telegram.messenger.LocaleController.getString(tabTitle(optionalIds[i]));
        return result;
    }

    private int[] optionalIcons() {
        int[] result = new int[optionalIds.length];
        for (int i = 0; i < result.length; i++) result[i] = tabIcon(optionalIds[i]);
        return result;
    }

    private View buildContent(Context context, LinearLayout content, boolean inline) {
        order = MainTabsActivity.oriGramTabOrder();
        overrides = MainTabsActivity.oriGramTabVisibilityOverrides();
        capsuleHidden = MainTabsActivity.isOriGramCapsuleHidden();
        news = getMessagesController().newsFeedAllowed();
        calls = getMessagesController().callsTabShown();

        labelsToggle = new OriGramToggleButton(context, getResourceProvider(), ogText("main_tabs_labels"));
        labelsToggle.setLabelIcon(R.drawable.origram_control_text);
        labelsToggle.setOnClickListener(v -> {
            cancelPreviewDrag();
            MainTabsActivity.setOriGramTabLabelsVisible(!MainTabsActivity.oriGramTabLabelsVisible());
            refresh(true);
        });
        content.addView(labelsToggle, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, labelsToggle);

        FloatingPreview host = floatingPreview = new FloatingPreview(context, getResourceProvider(), true);
        host.onChanged = () -> refresh(true);
        preview = new ReorderPreview(context);
        styleSample(preview, host, getResourceProvider());
        tabs = new GlassTabView[OriGramMainTabOrder.COUNT];
        for (final int id : order) {
            GlassTabView tab = MainTabsActivity.createOriGramTab(context, getResourceProvider(), currentAccount, id);
            tabs[id] = tab;
            preview.addView(tab);
            preview.addTabToIgnoreClick(tab);
            preview.setViewVisible(tab, isTabShown(id), false);
            tab.setOnClickListener(v -> {
                if (!isTabShown(id)) return;
                selected = id;
                refresh(true);
            });
        }
        host.addView(preview, 0, new FrameLayout.LayoutParams(-1, dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS), Gravity.BOTTOM));

        reset = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_reset"));
        reset.setOnClickListener(v -> {
            cancelPreviewDrag();
            MainTabsActivity.resetOriGramTabOrder();
            OriGramFloatingButtons.reset();
            order = MainTabsActivity.oriGramTabOrder();
            overrides = MainTabsActivity.oriGramTabVisibilityOverrides();
            capsuleHidden = MainTabsActivity.isOriGramCapsuleHidden();
            refresh(true);
        });

        updateOptionalIds();
        buttonsDropdown = new OriGramDropdown(context, getResourceProvider(), ogText("main_tabs_buttons"),
                optionalTitles(), i -> isTabShown(optionalIds[i]), i -> {
            if (i < 0 || i >= optionalIds.length) return;
            int id = optionalIds[i];
            cancelPreviewDrag();
            int next = OriGramMainTabOrder.setVisible(overrides, id, !isTabShown(id));
            if (OriGramMainTabOrder.anyVisible(news, calls, next)
                    && !OriGramMainTabOrder.settingsRouteVisible(news, calls, next)
                    && OriGramMainTabOrder.settingsRouteVisible(news, calls, overrides)
                    && !MainTabsActivity.hasExternalSettingsRoute(currentAccount)) {
                android.widget.Toast.makeText(context, ogText("main_tabs_last_settings_route"), android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            overrides = next;
            MainTabsActivity.saveOriGramTabVisibilityOverrides(overrides);
            if (isTabShown(id)) selected = id;
            else if (!isTabShown(selected)) selected = OriGramMainTabOrder.CHATS;
            refresh(true);
        }, true, null);
        buttonsDropdown.setLabelIcon(R.drawable.msg_list);
        buttonsDropdown.setChoiceIcons(optionalIcons());
        buttonsDropdown.setShowChoiceChecks(true);
        selectorDropdown = new OriGramDropdown(context, getResourceProvider(), ogText("main_tabs_selector_style"),
                new String[]{ogText("folder_selector_fill"), ogText("folder_selector_outline"),
                        ogText("folder_selector_line"), ogText("folder_selector_fill_outline")},
                i -> MainTabsLayout.oriGramSelectorStyle() == i, i -> {
                    MainTabsLayout.setOriGramSelectorStyle(i);
                    refresh(true);
                }, false, null);
        selectorDropdown.setLabelIcon(R.drawable.origram_filter_custom);
        content.addView(buttonsDropdown, new LinearLayout.LayoutParams(-1, -2));
        content.addView(selectorDropdown, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, buttonsDropdown, selectorDropdown);

        floatingButtonsDropdown = new OriGramDropdown(context, getResourceProvider(), ogText("main_tabs_floating_visible"),
                new String[]{getString(R.string.NewMessageTitle), getString(R.string.AddStory)},
                i -> OriGramFloatingButtons.visible(i), i -> {
            cancelPreviewDrag();
            OriGramFloatingButtons.setVisible(i, !OriGramFloatingButtons.visible(i));
            refresh(true);
        }, true, null);
        floatingButtonsDropdown.setChoiceIcons(R.drawable.filled_fab_compose_32, R.drawable.outline_fab_story_24);
        floatingButtonsDropdown.setShowChoiceChecks(true);
        floatingButtonsDropdown.setLabelIcon(R.drawable.msg_customize);
        content.addView(floatingButtonsDropdown, new LinearLayout.LayoutParams(-1, -2));
        composeSize = sizeSlider(context, OriGramFloatingButtons.COMPOSE, "main_tabs_compose_size", R.drawable.filled_fab_compose_32);
        storySize = sizeSlider(context, OriGramFloatingButtons.STORY, "main_tabs_story_size", R.drawable.outline_fab_story_24);
        content.addView(composeSize, new LinearLayout.LayoutParams(-1, -2));
        content.addView(storySize, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("main_tabs_floating_buttons")), floatingButtonsDropdown, composeSize, storySize);

        refresh(false);
        return host;
    }

    private OriGramCapsuleSlider sizeSlider(Context context, int id, String label, int icon) {
        OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), ogText(label),
                value -> value + " dp", value -> {
            cancelPreviewDrag();
            OriGramFloatingButtons.setSize(id, value);
            refresh(true);
        }, true, true);
        slider.setLabelIcon(icon);
        slider.setStepButtonsVisible(false);
        slider.setState(OriGramFloatingButtons.MIN_SIZE, OriGramFloatingButtons.MAX_SIZE, OriGramFloatingButtons.size(id));
        return slider;
    }

    private static void styleSample(MainTabsLayout sample, FrameLayout host, Theme.ResourcesProvider provider) {
        sample.configureMainCapsuleGeometry();
        // A theme-colored local source, not a capture of the user's real chat list.
        org.telegram.utils.glass.source.GlassSourceColor source = new org.telegram.utils.glass.source.GlassSourceColor();
        int background = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
        source.setColor(background);
        // The sample's capsule supplies its own surface; no rectangular host background.
        org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory factory =
                new org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory(source);
        sample.installMainCapsuleBackground(factory);
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider, int account) {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        FloatingPreview host = new FloatingPreview(context, provider, false);
        MainTabsLayout sample = new MainTabsLayout(context, provider);
        styleSample(sample, host, provider);
        org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(account);
        int overrides = MainTabsActivity.oriGramTabVisibilityOverrides();
        boolean labels = MainTabsActivity.oriGramTabLabelsVisible();
        GlassTabView selected = null;
        for (int id : MainTabsActivity.oriGramTabOrder()) {
            GlassTabView tab = MainTabsActivity.createOriGramTab(context, provider, account, id);
            sample.addView(tab);
            sample.addTabToIgnoreClick(tab);
            tab.setOriGramMainTabLabelsVisible(labels, false);
            sample.setViewVisible(tab, OriGramMainTabOrder.visible(id, controller.newsFeedAllowed(), controller.callsTabShown(), overrides), false);
            if (id == OriGramMainTabOrder.CHATS) selected = tab;
        }
        if (selected != null && sample.isViewVisible(selected)) sample.setTabSelected(selected, false);
        boolean hidden = !OriGramMainTabOrder.anyVisible(controller.newsFeedAllowed(), controller.callsTabShown(), overrides);
        sample.setVisibility(hidden ? View.GONE : View.VISIBLE);
        host.addView(sample, 0, new FrameLayout.LayoutParams(-1, dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS), Gravity.BOTTOM));
        content.addView(host, new LinearLayout.LayoutParams(-1, -2));
        if (hidden) {
            TextView label = OriGramSettingsCapsules.heading(context, provider, ogText("main_tabs_preview_hidden"));
            content.addView(label, new LinearLayout.LayoutParams(-1, -2));
        }
        return content;
    }

    private boolean isTabShown(int id) {
        return OriGramMainTabOrder.visible(id, news, calls, overrides);
    }

    private void refresh(boolean animated) {
        if (preview == null) return;
        animated = animated && preview.isShown() && preview.hasWindowFocus()
                && (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
        MainTabsActivity.applyOriGramTabOrder(preview, tabs, order);
        capsuleHidden = !OriGramMainTabOrder.anyVisible(news, calls, overrides);
        if (!isTabShown(selected)) {
            selected = -1;
            for (int id : order) if (isTabShown(id)) { selected = id; break; }
        }
        boolean labels = MainTabsActivity.oriGramTabLabelsVisible();
        labelsToggle.setChecked(labels);
        for (int id : order) {
            tabs[id].setOriGramMainTabLabelsVisible(labels, animated);
            boolean shown = isTabShown(id);
            preview.setViewVisible(tabs[id], shown, animated);
            tabs[id].setEnabled(shown);
            tabs[id].setImportantForAccessibility(shown ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        preview.setTabSelected(selected < 0 ? null : tabs[selected], animated);
        updateOptionalIds();
        buttonsDropdown.refresh();
        selectorDropdown.refresh();
        floatingButtonsDropdown.refresh();
        composeSize.setEnabled(OriGramFloatingButtons.visible(OriGramFloatingButtons.COMPOSE));
        storySize.setEnabled(OriGramFloatingButtons.visible(OriGramFloatingButtons.STORY));
        composeSize.setState(OriGramFloatingButtons.MIN_SIZE, OriGramFloatingButtons.MAX_SIZE, OriGramFloatingButtons.size(OriGramFloatingButtons.COMPOSE));
        storySize.setState(OriGramFloatingButtons.MIN_SIZE, OriGramFloatingButtons.MAX_SIZE, OriGramFloatingButtons.size(OriGramFloatingButtons.STORY));
        if (floatingPreview != null) floatingPreview.refreshGeometry();
        preview.setVisibility(capsuleHidden ? View.GONE : View.VISIBLE);
        float targetAlpha = 1f;
        preview.animate().cancel();
        if (animated && preview.isLaidOut()) {
            if (preview.getAlpha() != targetAlpha) preview.animate().alpha(targetAlpha)
                    .setDuration(org.telegram.ui.Components.OriGramPreviewTransition.CONTENT_DURATION)
                    .setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT).start();
        } else {
            preview.setAlpha(targetAlpha);
        }
        reset.setEnabled(OriGramFloatingButtons.customized() || capsuleHidden || !labels || overrides != 0 || MainTabsLayout.oriGramSelectorStyle() != 0
                || !java.util.Arrays.equals(order, OriGramMainTabOrder.parse("")));
    }

    private void cancelPreviewDrag() {
        if (floatingPreview != null) floatingPreview.cancelDrag();
        if (preview instanceof ReorderPreview) ((ReorderPreview) preview).finish(false);
    }

    @Override public void onPause() {
        if (floatingPreview != null) floatingPreview.cancelDrag();
        if (preview instanceof ReorderPreview) ((ReorderPreview) preview).cancelInteraction();
        super.onPause();
    }

    /** Native floating buttons; only a deliberate long hold begins a move. */
    private static final class FloatingPreview extends FrameLayout {
        private final FragmentFloatingButton[] buttons = new FragmentFloatingButton[2];
        private final int slop;
        private final boolean editable;
        private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF target = new RectF();
        private final RectF markerRect = new RectF();
        private final RectF[] settleFrom = {new RectF(), new RectF()};
        private boolean destinationLeft, destinationBelow, settling;
        private ValueAnimator markerAnimator;
        private final ValueAnimator[] buttonMotion = new ValueAnimator[2];
        private int source = -1;
        private float rawX, rawY;
        private boolean dragging;
        private Runnable hold;
        private Runnable onChanged;

        FloatingPreview(Context context, Theme.ResourcesProvider provider, boolean editable) {
            super(context);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            this.editable = editable;
            marker.setColor(Theme.getColor(Theme.key_featuredStickers_addButton, provider));
            marker.setStrokeWidth(dp(1.5f));
            marker.setStyle(Paint.Style.STROKE);
            buttons[OriGramFloatingButtons.STORY] = new FragmentFloatingButton(context, provider, true);
            buttons[OriGramFloatingButtons.COMPOSE] = new FragmentFloatingButton(context, provider);
            buttons[OriGramFloatingButtons.STORY].setImageResource(R.drawable.outline_fab_story_24);
            buttons[OriGramFloatingButtons.COMPOSE].setImageResource(R.drawable.filled_fab_compose_32);
            buttons[OriGramFloatingButtons.STORY].setContentDescription(org.telegram.messenger.LocaleController.getString(R.string.StoryPrivacyButtonPost));
            buttons[OriGramFloatingButtons.COMPOSE].setContentDescription(org.telegram.messenger.LocaleController.getString(R.string.NewMessageTitle));
            for (int i = 0; i < buttons.length; i++) {
                final int id = i;
                FragmentFloatingButton button = buttons[i];
                addView(button, FragmentFloatingButton.createDefaultLayoutParams());
                if (editable) {
                    button.setClickable(true);
                    button.setOnTouchListener((v, event) -> touch(id, event));
                }
            }
            refreshGeometry();
        }

        private int capsuleOffset() {
            return MainTabsActivity.oriGramCapsuleFloatingOffsetDp(true);
        }

        void refreshGeometry() {
            int a = OriGramFloatingButtons.visible(0) ? OriGramFloatingButtons.size(0) : 0;
            int b = OriGramFloatingButtons.visible(1) ? OriGramFloatingButtons.size(1) : 0;
            boolean stacked = a > 0 && b > 0 && (editable || OriGramFloatingButtons.left(0) == OriGramFloatingButtons.left(1));
            int content = stacked ? a + b + OriGramFloatingButtons.GAP : Math.max(a, b);
            int height = content == 0 ? dp(capsuleOffset() == 0 ? 0 : DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS)
                    : dp(capsuleOffset() + OriGramFloatingButtons.BOTTOM + content + 4);
            if (getMinimumHeight() != height) setMinimumHeight(height);
            for (int i = 0; i < buttons.length; i++) {
                buttons[i].setVisibility(OriGramFloatingButtons.visible(i) ? View.VISIBLE : View.GONE);
                OriGramFloatingButtons.apply(buttons[i], i, capsuleOffset() + OriGramFloatingButtons.offset(i));
            }
        }

        private RectF slot(int id, boolean left, int offset) {
            int size = dp(OriGramFloatingButtons.size(id));
            int inset = dp(OriGramFloatingButtons.CENTER_INSET) - size / 2;
            int x = left ? inset : getWidth() - inset - size;
            int bottom = getHeight() - dp(capsuleOffset() + OriGramFloatingButtons.BOTTOM + offset);
            return new RectF(x, bottom - size, x + size, bottom);
        }

        private void updateDestination(float cx, float cy, boolean first) {
            int otherId = 1 - source;
            boolean left = cx < getWidth() / 2f;
            boolean sameSide = OriGramFloatingButtons.visible(otherId) && left == OriGramFloatingButtons.left(otherId);
            float threshold = slot(source, left, 0).centerY()
                    - dp(OriGramFloatingButtons.size(otherId) + OriGramFloatingButtons.GAP) / 2f;
            boolean below = !sameSide || cy >= threshold;
            if (!first && left == destinationLeft && below == destinationBelow) return;
            destinationLeft = left;
            destinationBelow = below;
            int offset = sameSide && !below ? OriGramFloatingButtons.size(otherId) + OriGramFloatingButtons.GAP : 0;
            target.set(slot(source, left, offset));
            if (markerAnimator != null) markerAnimator.cancel();
            if (first) {
                markerRect.set(target);
            } else {
                RectF from = new RectF(markerRect);
                markerAnimator = ValueAnimator.ofFloat(0f, 1f);
                markerAnimator.setDuration(180);
                markerAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                markerAnimator.addUpdateListener(a -> {
                    float t = (Float) a.getAnimatedValue();
                    markerRect.set(from.left + (target.left - from.left) * t,
                            from.top + (target.top - from.top) * t,
                            from.right + (target.right - from.right) * t,
                            from.bottom + (target.bottom - from.bottom) * t);
                    invalidate();
                });
                markerAnimator.start();
                buttons[source].performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
            FragmentFloatingButton other = buttons[otherId];
            int otherOffset = sameSide && below ? OriGramFloatingButtons.size(source) + OriGramFloatingButtons.GAP : 0;
            RectF next = slot(otherId, OriGramFloatingButtons.left(otherId), otherOffset);
            animateButton(otherId, next.left - other.getLeft(), next.top - other.getTop(), 1f, 180);
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (dragging) {
                marker.setStyle(Paint.Style.FILL);
                marker.setAlpha(32);
                canvas.drawOval(markerRect, marker);
                marker.setStyle(Paint.Style.STROKE);
                marker.setAlpha(210);
                canvas.drawOval(markerRect, marker);
            }
            super.dispatchDraw(canvas);
        }

        private void stopButtonMotion(int id) {
            if (buttonMotion[id] != null) {
                buttonMotion[id].cancel();
                buttonMotion[id] = null;
            }
        }

        // FragmentFloatingButton keeps internal and additional translationY
        // separately; use its setter rather than a render-node property animator.
        private void animateButton(int id, float x, float y, float alpha, int duration) {
            stopButtonMotion(id);
            FragmentFloatingButton button = buttons[id];
            if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
                button.setTranslationX(x);
                button.setTranslationY(y);
                button.setAlpha(alpha);
                return;
            }
            float fromX = button.getTranslationX(), fromY = button.getTranslationY(), fromAlpha = button.getAlpha();
            ValueAnimator motion = ValueAnimator.ofFloat(0f, 1f);
            buttonMotion[id] = motion;
            motion.setDuration(duration);
            motion.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            motion.addUpdateListener(a -> {
                float t = (Float) a.getAnimatedValue();
                button.setTranslationX(fromX + (x - fromX) * t);
                button.setTranslationY(fromY + (y - fromY) * t);
                button.setAlpha(fromAlpha + (alpha - fromAlpha) * t);
            });
            motion.start();
        }

        private void settleButton(int id) {
            animateButton(id, 0, 0, 1f, 220);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (settling) {
                settling = false;
                for (int i = 0; i < buttons.length; i++) {
                    FragmentFloatingButton button = buttons[i];
                    button.setTranslationX(settleFrom[i].left - button.getLeft());
                    button.setTranslationY(settleFrom[i].top - button.getTop());
                    settleButton(i);
                }
            }
        }

        private boolean touch(int id, MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                cancelDrag();
                for (int i = 0; i < buttons.length; i++) {
                    stopButtonMotion(i);
                    buttons[i].setTranslationX(0);
                    buttons[i].setTranslationY(0);
                    buttons[i].setAlpha(1f);
                }
                source = id;
                rawX = event.getRawX();
                rawY = event.getRawY();
                getParent().requestDisallowInterceptTouchEvent(true);
                hold = () -> {
                    hold = null;
                    if (source != id || !isShown()) return;
                    dragging = true;
                    buttons[id].performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    buttons[id].setTranslationZ(dp(8));
                    buttons[id].setAlpha(.82f);
                    updateDestination(buttons[id].getX() + buttons[id].getWidth() / 2f,
                            buttons[id].getY() + buttons[id].getHeight() / 2f, true);
                };
                postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                return true;
            }
            if (source != id) return true;
            if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1
                    || action == MotionEvent.ACTION_POINTER_DOWN) {
                cancelDrag();
                return true;
            }
            float dx = event.getRawX() - rawX, dy = event.getRawY() - rawY;
            if (action == MotionEvent.ACTION_MOVE) {
                if (!dragging && Math.hypot(dx, dy) > slop) {
                    cancelDrag();
                    return true;
                }
                if (dragging) {
                    FragmentFloatingButton button = buttons[id];
                    button.setTranslationX(Math.max(-button.getLeft(), Math.min(getWidth() - button.getRight(), dx)));
                    button.setTranslationY(Math.max(-button.getTop(), Math.min(getHeight() - dp(capsuleOffset()) - button.getBottom(), dy)));
                    updateDestination(button.getX() + button.getWidth() / 2f,
                            button.getY() + button.getHeight() / 2f, false);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                boolean moved = dragging;
                if (moved) {
                    FragmentFloatingButton button = buttons[id];
                    updateDestination(button.getX() + button.getWidth() / 2f,
                            button.getY() + button.getHeight() / 2f, false);
                    for (int i = 0; i < buttons.length; i++) {
                        FragmentFloatingButton item = buttons[i];
                        stopButtonMotion(i);
                        settleFrom[i].set(item.getX(), item.getY(), item.getX() + item.getWidth(), item.getY() + item.getHeight());
                    }
                    OriGramFloatingButtons.move(id, destinationLeft, destinationBelow);
                    clearDragState();
                    settling = true;
                    refreshGeometry();
                    requestLayout();
                    if (onChanged != null) onChanged.run();
                } else {
                    cancelDrag();
                }
                return true;
            }
            return true;
        }

        private void clearDragState() {
            if (hold != null) { removeCallbacks(hold); hold = null; }
            if (markerAnimator != null) { markerAnimator.cancel(); markerAnimator = null; }
            if (source >= 0) buttons[source].setTranslationZ(source == OriGramFloatingButtons.STORY ? 0 : org.telegram.messenger.AndroidUtilities.dpf2(.5f));
            source = -1;
            dragging = false;
            invalidate();
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }

        void cancelDrag() {
            boolean active = source >= 0 || settling;
            clearDragState();
            settling = false;
            if (!active) return;
            for (int i = 0; i < buttons.length; i++) settleButton(i);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (!focused) cancelDrag();
        }

        @Override protected void onDetachedFromWindow() {
            clearDragState();
            settling = false;
            for (int i = 0; i < buttons.length; i++) {
                stopButtonMotion(i);
                buttons[i].setTranslationX(0);
                buttons[i].setTranslationY(0);
                buttons[i].setAlpha(1f);
            }
            super.onDetachedFromWindow();
        }
    }

    /** Editor-only recognizer: native capsule long-press navigation is never dispatched here.
     * Slots are captured once, so animation of the surrounding buttons cannot move the drop threshold. */
    private final class ReorderPreview extends MainTabsLayout {
        private final int slop;
        private int source = -1, destination = -1;
        private int initialSelection;
        private int[] initialOrder;
        private final float[] centers = new float[OriGramMainTabOrder.COUNT];
        private float startRawX, startRawY;
        private boolean dragging;

        ReorderPreview(Context context) {
            super(context, OriGramMainTabsSettingsActivity.this.getResourceProvider());
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        private int hit(float x, float y) {
            for (int i = getChildCount() - 1; i >= 0; i--) {
                View child = getChildAt(i);
                if (!isViewVisible(child) || child.getVisibility() != View.VISIBLE || child.getAlpha() < .5f) continue;
                if (x < child.getX() || x > child.getX() + child.getWidth()
                        || y < child.getY() || y > child.getY() + child.getHeight()) continue;
                for (int id : order) if (tabs[id] == child) return id;
            }
            return -1;
        }

        private void track(float rawX) {
            float x = centers[source] + rawX - startRawX;
            int nearest = source;
            float best = Math.abs(x - centers[source]);
            for (int id : initialOrder) {
                if (!isTabShown(id)) continue;
                float distance = Math.abs(x - centers[id]);
                if (distance < best) {
                    nearest = id;
                    best = distance;
                }
            }
            if (nearest == destination) return;
            destination = nearest;
            order = initialOrder.clone();
            OriGramMainTabOrder.moveTo(order, source, destination, news, calls, overrides);
            refresh(true);
        }

        void finish(boolean commit) {
            finish(commit, true);
        }

        private void finish(boolean commit, boolean animated) {
            if (source < 0 || initialOrder == null) return;
            boolean changed = dragging && !java.util.Arrays.equals(order, initialOrder);
            int[] before = initialOrder;
            source = destination = -1;
            initialOrder = null;
            boolean wasDragging = dragging;
            dragging = false;
            if (wasDragging && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            if (commit) {
                if (changed) MainTabsActivity.saveOriGramTabOrder(order);
            } else if (wasDragging) {
                order = before;
                selected = initialSelection;
                refresh(animated);
            }
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                finish(false);
                source = hit(event.getX(), event.getY());
                if (source < 0) return false;
                destination = source;
                initialOrder = order.clone();
                initialSelection = selected;
                startRawX = event.getRawX();
                startRawY = event.getRawY();
                // Use the real laid-out slots, not the animated position of a moving child.
                for (int id : initialOrder) centers[id] = tabs[id].getLeft() + tabs[id].getWidth() / 2f;
                return true;
            }
            if (source < 0) return true;
            if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1
                    || action == MotionEvent.ACTION_POINTER_DOWN) {
                finish(false);
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                float dx = event.getRawX() - startRawX, dy = event.getRawY() - startRawY;
                if (!dragging && Math.abs(dx) >= slop && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                    dragging = true;
                    selected = source;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_PRESS);
                    refresh(true);
                } else if (!dragging && Math.abs(dy) >= slop && Math.abs(dy) > Math.abs(dx)) {
                    finish(false);
                    return true;
                }
                if (dragging) track(event.getRawX());
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                final int tapped = source;
                final boolean wasDragging = dragging;
                if (wasDragging) track(event.getRawX());
                boolean tap = !wasDragging && Math.abs(event.getRawX() - startRawX) < slop
                        && Math.abs(event.getRawY() - startRawY) < slop
                        && hit(event.getX(), event.getY()) == tapped;
                finish(wasDragging);
                if (tap) tabs[tapped].performClick();
                return true;
            }
            return true;
        }

        @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
            super.onWindowFocusChanged(hasWindowFocus);
            if (!hasWindowFocus) cancelInteraction();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != View.VISIBLE && !isShown()) cancelInteraction();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != View.VISIBLE) cancelInteraction();
        }

        private void cancelInteraction() {
            finish(false, false);
            // A cancelled fade must not leave the editor in an intermediate state.
            animate().cancel();
            setAlpha(1f);
        }

        @Override protected void onDetachedFromWindow() {
            cancelInteraction();
            super.onDetachedFromWindow();
        }
    }

    @Override public void onResume() {
        super.onResume();
        if (preview == null) return;
        news = getMessagesController().newsFeedAllowed();
        calls = getMessagesController().callsTabShown();
        order = MainTabsActivity.oriGramTabOrder();
        overrides = MainTabsActivity.oriGramTabVisibilityOverrides();
        capsuleHidden = MainTabsActivity.isOriGramCapsuleHidden();
        refresh(false);
    }
}
