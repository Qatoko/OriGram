package org.telegram.ui.web;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatPluralStringComma;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.CombinedDrawable;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.Text;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class WebBrowserSettings extends UniversalFragment implements NotificationCenter.NotificationCenterDelegate {

    private Drawable addIcon;

    private Utilities.Callback<BrowserHistory.Entry> whenHistoryClicked;
    public WebBrowserSettings(Utilities.Callback<BrowserHistory.Entry> whenHistoryClicked) {
        this.whenHistoryClicked = whenHistoryClicked;
    }

    private long cacheSize, cookiesSize, historySize;
    private BaseFragment panelOwner;
    private BottomSheet browserPanel;
    private LinearLayout panelContent;
    private OriGramSheetMotion.AnimatedScrollView panelScroll;
    private Runnable afterPanelClosed;
    private Runnable onPanelClosed;
    private boolean panelRefreshPending;

    public static void showPanel(BaseFragment owner, Runnable onClosed) {
        if (owner == null || owner.isFinished || owner.getParentActivity() == null) return;
        WebBrowserSettings settings = new WebBrowserSettings(null);
        settings.setCurrentAccount(owner.getCurrentAccount());
        settings.setResourceProvider(owner.getResourceProvider());
        settings.panelOwner = owner;
        settings.onPanelClosed = onClosed;
        settings.openPanel();
    }

    private Context browserContext() {
        return panelOwner == null ? getContext() : panelOwner.getParentActivity();
    }

    private void refreshBrowserUi() {
        if (browserPanel != null) {
            if (panelRefreshPending || panelContent == null) return;
            panelRefreshPending = true;
            panelContent.post(() -> {
                panelRefreshPending = false;
                if (browserPanel != null && panelContent != null) rebuildPanel();
            });
        } else if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    private void openPanel() {
        Context context = browserContext();
        if (context == null) return;
        final BaseFragment owner = panelOwner;
        final BottomSheet sheet = browserPanel = new BottomSheet(context, false, getResourceProvider());
        sheet.setOriGramDragHandle(true);
        sheet.setAllowNestedScroll(true);
        sheet.setTitle(getString(R.string.BrowserSettingsTitle), true);
        panelScroll = new OriGramSheetMotion.AnimatedScrollView(context);
        panelScroll.setVerticalScrollBarEnabled(false);
        panelScroll.setFillViewport(false);
        panelScroll.setClipToPadding(false);
        panelContent = new LinearLayout(context);
        panelContent.setOrientation(LinearLayout.VERTICAL);
        panelContent.setPadding(dp(12), dp(4), dp(12), dp(8));
        panelScroll.addView(panelContent, new android.widget.ScrollView.LayoutParams(-1, -2));
        sheet.setCustomView(panelScroll);
        rebuildPanel();
        getNotificationCenter().addWeakObserver(this, NotificationCenter.webBrowserSettingsUpdate);
        if (owner.showDialog(sheet, dialog -> {
            getNotificationCenter().removeObserver(this, NotificationCenter.webBrowserSettingsUpdate);
            browserPanel = null;
            panelContent = null;
            panelScroll = null;
            Runnable next = afterPanelClosed;
            afterPanelClosed = null;
            if (onPanelClosed != null && !owner.isFinished) onPanelClosed.run();
            onPanelClosed = null;
            if (next != null && !owner.isFinished) AndroidUtilities.runOnUIThread(next);
        }) == null) {
            getNotificationCenter().removeObserver(this, NotificationCenter.webBrowserSettingsUpdate);
            browserPanel = null;
            panelContent = null;
            panelScroll = null;
            return;
        }
        loadSizes();
    }

    private CharSequence panelLabel(CharSequence title, CharSequence subtitle) {
        if (TextUtils.isEmpty(subtitle)) return title;
        android.text.SpannableStringBuilder text = new android.text.SpannableStringBuilder(title);
        text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, text.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append('\n');
        int start = text.length();
        text.append(subtitle);
        text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), start, text.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, text.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.ForegroundColorSpan(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider())),
                start, text.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private OriGramToggleButton panelToggle(int id, CharSequence title, CharSequence subtitle, boolean checked, int icon) {
        OriGramToggleButton button = new OriGramToggleButton(panelContent.getContext(), getResourceProvider(), panelLabel(title, subtitle));
        button.setMaxLines(8);
        button.setTypeface(TextUtils.isEmpty(subtitle) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
        if (icon != 0) button.setLabelIcon(icon);
        button.setChecked(checked);
        button.setOnClickListener(v -> performAction(id, null, null));
        return button;
    }

    private OriGramActionButton panelAction(CharSequence title, CharSequence subtitle, int icon,
                                           OriGramActionButton.Kind kind, Runnable action) {
        OriGramActionButton button = new OriGramActionButton(panelContent.getContext(), getResourceProvider(), kind, panelLabel(title, subtitle));
        button.setMaxLines(8);
        button.setTypeface(TextUtils.isEmpty(subtitle) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
        if (icon != 0) OriGramInlineLabelIcon.apply(button, icon);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void panelGroup(CharSequence title, View... controls) {
        if (controls.length == 0) return;
        for (View control : controls) panelContent.addView(control, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(panelContent, getResourceProvider(),
                TextUtils.isEmpty(title) ? null : OriGramSettingsCapsules.heading(panelContent.getContext(), getResourceProvider(), title),
                controls);
    }

    private String panelText(String ru, String en) {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? ru : en;
    }

    private void rebuildPanel() {
        if (browserPanel == null || panelContent == null) return;
        final int y = panelScroll.getScrollY();
        final Context context = panelContent.getContext();
        panelContent.removeAllViews();
        final boolean enabled = getMessagesController().isWebBrowserInAppEnabled();
        ArrayList<View> general = new ArrayList<>();
        general.add(panelToggle(BUTTON_TOGGLE, getString(R.string.BrowserSettingsEnable),
                getString(R.string.BrowserSettingsEnableInfo), enabled, R.drawable.msg2_language));
        if (!enabled) {
            general.add(panelToggle(BUTTON_BROWSER_CLOSE_BUTTON, getString(R.string.WebBrowserShowCloseButton),
                    getString(R.string.WebBrowserShowCloseButtonInfo), getMessagesController().isWebBrowserUseCustomTabs(), 0));
        } else {
            ArrayList<SearchEngine> engines = SearchEngine.getSearchEngines();
            String[] names = new String[engines.size()];
            for (int i = 0; i < names.length; i++) names[i] = engines.get(i).name;
            OriGramDropdown search = new OriGramDropdown(context, getResourceProvider(), getString(R.string.SearchEngine),
                    names, i -> SharedConfig.searchEngineType == i, SharedConfig::setSearchEngineType, false, browserPanel);
            search.setLabelIcon(R.drawable.msg_search);
            search.setUniformSecondaryColor(true);
            search.setMenuMaxHeightDp(300);
            general.add(search);
        }
        panelGroup(null, general.toArray(new View[0]));

        if (enabled) {
            ArrayList<View> data = new ArrayList<>();
            data.add(panelAction(getString(R.string.BrowserSettingsCookiesClear), cookiesSize > 0 ? AndroidUtilities.formatFileSize(cookiesSize) : null,
                    R.drawable.menu_clear_cookies, OriGramActionButton.Kind.DESTRUCTIVE, () -> performAction(BUTTON_CLEAR_COOKIES, null, null)));
            data.add(panelAction(getString(R.string.BrowserSettingsCacheClear), cacheSize > 0 ? AndroidUtilities.formatFileSize(cacheSize) : null,
                    R.drawable.menu_clear_cache, OriGramActionButton.Kind.DESTRUCTIVE, () -> performAction(BUTTON_CLEAR_CACHE, null, null)));
            if (historySize > 0) {
                data.add(panelAction(getString(R.string.BrowserSettingsHistoryShow), null, R.drawable.menu_clear_recent,
                        OriGramActionButton.Kind.PAGE, () -> performAction(BUTTON_OPEN_HISTORY, null, null)));
                data.add(panelAction(getString(R.string.BrowserSettingsHistoryClear),
                        formatPluralStringComma("BrowserSettingsHistoryPages", (int) historySize, ','),
                        R.drawable.menu_clear_cache, OriGramActionButton.Kind.DESTRUCTIVE, () -> performAction(BUTTON_CLEAR_HISTORY, null, null)));
            }
            panelGroup(panelText("Данные браузера", "Browser data"), data.toArray(new View[0]));
        }

        ArrayList<View> sites = new ArrayList<>();
        sites.add(panelAction(getString(R.string.BrowserSettingsNeverOpenInAdd), null, 0,
                OriGramActionButton.Kind.ACTION, () -> performAction(enabled ? BUTTON_ADD_IN_APP_EXCEPTION : BUTTON_ADD_EXTERNAL_EXCEPTION, null, null)));
        final List<TL_account.WebDomainException> exceptions = getMessagesController().getWebBrowserExceptionsList(enabled);
        for (TL_account.WebDomainException exception : exceptions) {
            final String domain = exception.domain;
            CharSequence title = TextUtils.isEmpty(exception.title) ? domain : exception.title;
            sites.add(panelAction(title, TextUtils.equals(title, domain) ? null : domain, 0, OriGramActionButton.Kind.ACTION, () ->
                    new AlertDialog.Builder(context, getResourceProvider())
                            .setTitle(getString(R.string.Remove))
                            .setMessage(domain)
                            .setPositiveButton(getString(R.string.Remove), (d, w) -> {
                                getMessagesController().removeWebBrowserException(domain);
                                refreshBrowserUi();
                            })
                            .setNegativeButton(getString(R.string.Cancel), null)
                            .makeRed(AlertDialog.BUTTON_POSITIVE).show()));
        }
        if (!exceptions.isEmpty()) {
            sites.add(panelAction(getString(R.string.BrowserSettingsNeverOpenInClearList2), null, 0,
                    OriGramActionButton.Kind.DESTRUCTIVE, () -> performAction(BUTTON_CLEAR_LIST, null, null)));
        }
        panelGroup(getString(enabled ? R.string.BrowserSettingsNeverOpenInTitle2 : R.string.BrowserSettingsAlwaysOpenInTitle2), sites.toArray(new View[0]));
        if (enabled && BuildVars.DEBUG_PRIVATE_VERSION) {
            panelGroup(panelText("Отладка", "Debug"),
                    panelToggle(12, "adaptable colors", null, SharedConfig.adaptableColorInBrowser, 0),
                    panelToggle(13, "only local IV", null, SharedConfig.onlyLocalInstantView, 0));
        }
        final OriGramSheetMotion.AnimatedScrollView scroll = panelScroll;
        scroll.post(() -> { if (panelScroll == scroll) scroll.scrollTo(0, y); });
    }

    @Override
    public boolean onFragmentCreate() {
        loadSizes();
        getNotificationCenter().addWeakObserver(this, NotificationCenter.webBrowserSettingsUpdate);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        getNotificationCenter().removeObserver(this, NotificationCenter.webBrowserSettingsUpdate);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.webBrowserSettingsUpdate) refreshBrowserUi();
    }

    private void loadSizes() {
        ArrayList<BrowserHistory.Entry> history = BrowserHistory.getHistory(loadedHistory -> {
            this.historySize = loadedHistory.size();
            refreshBrowserUi();
        });
        if (history != null) {
            this.historySize = history.size();
            refreshBrowserUi();
        }

        Utilities.globalQueue.postRunnable(() -> {
            long cacheSize = 0;
            File cache1 = ApplicationLoader.applicationContext.getDatabasePath("webview.db");
            if (cache1 != null && cache1.exists()) {
                cacheSize += cache1.length();
            }
            File cache2 = ApplicationLoader.applicationContext.getDatabasePath("webviewCache.db");
            if (cache2 != null && cache2.exists()) {
                cacheSize += cache2.length();
            }
            File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "app_webview");
            if (dir.exists()) {
                cacheSize += getDirectorySize(dir, false);
            }
            File dir2 = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "cache/WebView");
            if (dir2.exists()) {
                cacheSize += getDirectorySize(dir2, null);
            }

            long cookieSize = 0;
            File dir3 = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "app_webview");
            if (dir3.exists()) {
                cookieSize += getDirectorySize(dir3, true);
            }

            final long finalCacheSize = cacheSize;
            final long finalCookiesSize = cookieSize;

            AndroidUtilities.runOnUIThread(() -> {
                this.cacheSize = finalCacheSize;
                this.cookiesSize = finalCookiesSize;
                refreshBrowserUi();
            });
        });
    }

    private int lastAddIconBgColor, lastAddIconColor;

    @Override
    public void onThemeColorsChanged() {
        super.onThemeColorsChanged();
        try {
            if (addIcon instanceof CombinedDrawable) {
                final CombinedDrawable combinedDrawable = (CombinedDrawable) addIcon;
                final int bgColor = getThemedColor(Theme.key_switchTrackChecked);
                final int iconColor = getThemedColor(Theme.key_checkboxCheck);
                if (bgColor != lastAddIconBgColor || iconColor != lastAddIconColor) {
                    lastAddIconBgColor = bgColor;
                    lastAddIconColor = iconColor;
                    if (combinedDrawable.getBackground() != null) {
                        combinedDrawable.getBackground().setColorFilter(new PorterDuffColorFilter(bgColor, PorterDuff.Mode.MULTIPLY));
                    }
                    if (combinedDrawable.getIcon() != null) {
                        combinedDrawable.getIcon().setColorFilter(new PorterDuffColorFilter(iconColor, PorterDuff.Mode.MULTIPLY));
                    }
                    if (listView != null) {
                        listView.invalidateViews();
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);

//        if (parentLayout != null && parentLayout.isSheet()) {
//            actionBar.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundWhite));
//            actionBar.setActionModeColor(Theme.getColor(Theme.key_windowBackgroundWhite));
//            actionBar.setBackButtonImage(R.drawable.ic_ab_back);
//            actionBar.setTitleColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
//            actionBar.setItemsBackgroundColor(getThemedColor(Theme.key_actionBarActionModeDefaultSelector), false);
//            actionBar.setItemsColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText), false);
//            actionBar.setItemsColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText), true);
//            actionBar.setCastShadows(true);
//        }

        Drawable drawable1 = context.getResources().getDrawable(R.drawable.poll_add_circle).mutate();
        Drawable drawable2 = context.getResources().getDrawable(R.drawable.poll_add_plus).mutate();
        drawable1.setColorFilter(new PorterDuffColorFilter(getThemedColor(Theme.key_switchTrackChecked), PorterDuff.Mode.MULTIPLY));
        drawable2.setColorFilter(new PorterDuffColorFilter(getThemedColor(Theme.key_checkboxCheck), PorterDuff.Mode.MULTIPLY));
        addIcon = new CombinedDrawable(drawable1, drawable2) {
            { translateX = dp(2); }
            @Override
            public void setColorFilter(ColorFilter colorFilter) {

            }
        };

        fragmentView = super.createView(context);

        listView.setSections();
        listView.setSectionsDrawBackground(true);

        // ((ViewGroup) fragmentView).addView(actionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
        // listView.setPadding(0, AndroidUtilities.statusBarHeight + ActionBar.getCurrentActionBarHeight(), 0, 0);
        // actionBar.setAddToContainer(false);

        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isLightStatusBar() {
//        if (parentLayout != null && parentLayout.isSheet()) {
//            return AndroidUtilities.computePerceivedBrightness(getThemedColor(Theme.key_windowBackgroundWhite)) > .721f;
//        }
        return super.isLightStatusBar();
    }

    @Override
    protected CharSequence getTitle() {
        return LocaleController.getString(R.string.BrowserSettingsTitle);
    }

    public static final int BUTTON_TOGGLE = 1;
    public static final int BUTTON_CLEAR_CACHE = 2;
    public static final int BUTTON_CLEAR_COOKIES = 3;
    public static final int BUTTON_CLEAR_LIST = 5;
    public static final int BUTTON_SEARCH_ENGINE = 6;
    public static final int BUTTON_CLEAR_HISTORY = 7;
    public static final int BUTTON_OPEN_HISTORY = 9;
    public static final int BUTTON_CUSTOMTABS_ON = 10;
    public static final int BUTTON_CUSTOMTABS_OFF = 11;
    public static final int BUTTON_ADD_IN_APP_EXCEPTION = 15;
    public static final int BUTTON_ADD_EXTERNAL_EXCEPTION = 16;
    public static final int BUTTON_BROWSER_CLOSE_BUTTON = 17;

    public int enableRow;
    public int clearCookiesRow;
    public int clearCacheRow;
    public int historyRow;
    public int clearHistoryRow;
    public int neverOpenRow;
    public int clearListRow;
    public int searchRow;

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        enableRow = -1;
        clearCookiesRow = -1;
        clearCacheRow = -1;
        historyRow = -1;
        clearHistoryRow = -1;
        clearListRow = -1;
        searchRow = -1;

        final boolean inAppBrowserEnabled = getMessagesController().isWebBrowserInAppEnabled();

        enableRow = items.size();
        items.add(UItem.asRippleCheck(BUTTON_TOGGLE, getString(R.string.BrowserSettingsEnable)).setChecked(inAppBrowserEnabled));
        items.add(UItem.asShadow(LocaleController.getString(R.string.BrowserSettingsEnableInfo)));
        if (!inAppBrowserEnabled) {
            final boolean customTabs = getMessagesController().isWebBrowserUseCustomTabs();

            /*
            items.add(UItem.asHeader(getString(R.string.BrowserSettingsCustomTabsTitle)));
            items.add(UItem.asRadio(BUTTON_CUSTOMTABS_ON, getString(R.string.BrowserSettingsCustomTabs)).setChecked(customTabs));
            items.add(UItem.asRadio(BUTTON_CUSTOMTABS_OFF, getString(R.string.BrowserSettingsNoCustomTabs)).setChecked(!customTabs));
            items.add(UItem.asShadow(getString(R.string.BrowserSettingsNoCustomTabsInfo)));
            */

            items.add(UItem.asCheck(BUTTON_BROWSER_CLOSE_BUTTON, getString(R.string.WebBrowserShowCloseButton)).setChecked(getMessagesController().isWebBrowserUseCustomTabs()));
            items.add(UItem.asShadow(LocaleController.getString(R.string.WebBrowserShowCloseButtonInfo)));

            items.add(UItem.asHeader(LocaleController.getString(R.string.BrowserSettingsAlwaysOpenInTitle2)));
            neverOpenRow = items.size();
            items.add(UItem.asButton(BUTTON_ADD_EXTERNAL_EXCEPTION, addIcon, LocaleController.getString(R.string.BrowserSettingsNeverOpenInAdd)).accent());
            final List<TL_account.WebDomainException> exceptions = getMessagesController().getWebBrowserExceptionsList(false);
            for (TL_account.WebDomainException exception : exceptions) {
                items.add(WebsiteView.Factory.as(exception.domain, exception.title, exception.favicon));
            }

            items.add(UItem.asShadow(LocaleController.getString(R.string.BrowserSettingsAlwaysOpenInInfo2)));
            if (!exceptions.isEmpty()) {
                clearListRow = items.size();
                items.add(UItem.asButton(BUTTON_CLEAR_LIST, LocaleController.getString(R.string.BrowserSettingsNeverOpenInClearList2)).red());
                items.add(UItem.asShadow(null));
            }
        } else {
            clearCookiesRow = items.size();
            items.add(UItem.asButton(BUTTON_CLEAR_COOKIES, R.drawable.menu_clear_cookies, LocaleController.getString(R.string.BrowserSettingsCookiesClear), cookiesSize > 0 ? AndroidUtilities.formatFileSize(cookiesSize) : ""));
            clearCacheRow = items.size();
            items.add(UItem.asButton(BUTTON_CLEAR_CACHE, R.drawable.menu_clear_cache, LocaleController.getString(R.string.BrowserSettingsCacheClear), cacheSize > 0 ? AndroidUtilities.formatFileSize(cacheSize) : ""));
            items.add(UItem.asShadow(getString(R.string.BrowserSettingsCookiesInfo)));
            if (historySize > 0) {
                historyRow = items.size();
                items.add(UItem.asButton(BUTTON_OPEN_HISTORY, R.drawable.menu_clear_recent, getString(R.string.BrowserSettingsHistoryShow)));
                clearHistoryRow = items.size();
                items.add(UItem.asButton(BUTTON_CLEAR_HISTORY, R.drawable.menu_clear_cache, getString(R.string.BrowserSettingsHistoryClear), formatPluralStringComma("BrowserSettingsHistoryPages", (int) historySize, ',')));
                items.add(UItem.asShadow(null));
            }

            items.add(UItem.asHeader(LocaleController.getString(R.string.BrowserSettingsNeverOpenInTitle2)));
            neverOpenRow = items.size();
            items.add(UItem.asButton(BUTTON_ADD_IN_APP_EXCEPTION, addIcon, LocaleController.getString(R.string.BrowserSettingsNeverOpenInAdd)).accent());
            final List<TL_account.WebDomainException> exceptions = getMessagesController().getWebBrowserExceptionsList(true);
            for (TL_account.WebDomainException exception : exceptions) {
                items.add(WebsiteView.Factory.as(exception.domain, exception.title, exception.favicon));
            }

            items.add(UItem.asShadow(LocaleController.getString(R.string.BrowserSettingsNeverOpenInInfo2)));
            if (!exceptions.isEmpty()) {
                clearListRow = items.size();
                items.add(UItem.asButton(BUTTON_CLEAR_LIST, LocaleController.getString(R.string.BrowserSettingsNeverOpenInClearList2)).red());
                items.add(UItem.asShadow(null));
            }

            searchRow = items.size();
            items.add(UItem.asButton(BUTTON_SEARCH_ENGINE, R.drawable.msg_search, LocaleController.getString(R.string.SearchEngine), SearchEngine.getCurrent().name));
            items.add(UItem.asShadow(LocaleController.getString(R.string.BrowserSettingsSearchEngineInfo)));

            if (BuildVars.DEBUG_PRIVATE_VERSION) {
                items.add(UItem.asCheck(12, "adaptable colors").setChecked(SharedConfig.adaptableColorInBrowser));
                items.add(UItem.asCheck(13, "only local IV").setChecked(SharedConfig.onlyLocalInstantView));
            }
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        performAction(item.id, item, view);
    }

    private void performAction(int id, UItem item, View view) {
        if (browserContext() == null) return;
        if (id == 12) {
            SharedConfig.toggleBrowserAdaptableColors();
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(SharedConfig.adaptableColorInBrowser);
            else refreshBrowserUi();
        } else if (id == 13) {
            SharedConfig.toggleLocalInstantView();
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(SharedConfig.onlyLocalInstantView);
            else refreshBrowserUi();
        } else if (id == BUTTON_BROWSER_CLOSE_BUTTON) {
            final boolean newUseCustomTabs = !getMessagesController().isWebBrowserUseCustomTabs();

            getMessagesController().toggleWebBrowserUseCustomTabs(newUseCustomTabs);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(newUseCustomTabs);
            refreshBrowserUi();
        } else if (id == BUTTON_TOGGLE) {
            getMessagesController().toggleWebBrowserInAppEnabled();
            final boolean inAppBrowserEnabled = getMessagesController().isWebBrowserInAppEnabled();

            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(inAppBrowserEnabled);
                ((TextCheckCell) view).setBackgroundColorAnimated(inAppBrowserEnabled, Theme.getColor(inAppBrowserEnabled ? Theme.key_windowBackgroundChecked : Theme.key_windowBackgroundUnchecked));
            }
            refreshBrowserUi();
        } else if (id == BUTTON_CUSTOMTABS_ON) {
            getMessagesController().toggleWebBrowserUseCustomTabs(true);
            refreshBrowserUi();
        } else if (id == BUTTON_CUSTOMTABS_OFF) {
            getMessagesController().toggleWebBrowserUseCustomTabs(false);
            refreshBrowserUi();
        } else if (id == BUTTON_CLEAR_CACHE) {
            new AlertDialog.Builder(browserContext(), getResourceProvider())
                .setTitle(getString(R.string.BrowserSettingsCacheClear))
                .setMessage(formatString(R.string.BrowserSettingsCacheClearText, cacheSize == 0 ? "" : " (" + AndroidUtilities.formatFileSize(cacheSize)+")"))
                .setPositiveButton(getString(R.string.Clear), (di, w) -> {
                    ApplicationLoader.applicationContext.deleteDatabase("webview.db");
                    ApplicationLoader.applicationContext.deleteDatabase("webviewCache.db");
                    WebStorage.getInstance().deleteAllData();
                    try {
                        WebView webView = new WebView(browserContext());
                        webView.clearCache(true);
                        webView.clearHistory();
                        webView.destroy();
                    } catch (Exception e) {}
                    try {
                        File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "app_webview");
                        if (dir.exists()) {
                            deleteDirectory(dir, false);
                        }
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                    try {
                        File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "cache/WebView");
                        if (dir.exists()) {
                            deleteDirectory(dir, null);
                        }
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                    WebMetadataCache.getInstance().clear();
                    loadSizes();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .makeRed(AlertDialog.BUTTON_POSITIVE)
                .show();
        } else if (id == BUTTON_CLEAR_COOKIES) {
            new AlertDialog.Builder(browserContext(), getResourceProvider())
                .setTitle(getString(R.string.BrowserSettingsCookiesClear))
                .setMessage(formatString(R.string.BrowserSettingsCookiesClearText, cookiesSize == 0 ? "" : " (" + AndroidUtilities.formatFileSize(cookiesSize)+")"))
                .setPositiveButton(getString(R.string.Clear), (di, w) -> {
                    CookieManager cookieManager = CookieManager.getInstance();
                    cookieManager.removeAllCookies(null);
                    cookieManager.flush();
                    try {
                        File dir = new File(ApplicationLoader.applicationContext.getApplicationInfo().dataDir, "app_webview");
                        if (dir.exists()) {
                            deleteDirectory(dir, true);
                        }
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                    loadSizes();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .makeRed(AlertDialog.BUTTON_POSITIVE)
                .show();
        } else if (id == BUTTON_CLEAR_HISTORY) {
            long firstDate = Long.MAX_VALUE;
            ArrayList<BrowserHistory.Entry> entries = BrowserHistory.getHistory();
            if (entries == null || entries.isEmpty()) { historySize = 0; refreshBrowserUi(); return; }
            for (BrowserHistory.Entry e : entries) {
                firstDate = Math.min(firstDate, e.time);
            }
            new AlertDialog.Builder(browserContext(), getResourceProvider())
                .setTitle(getString(R.string.BrowserSettingsHistoryClear))
                .setMessage(formatString(R.string.BrowserSettingsHistoryClearText, LocaleController.formatDateChat(firstDate / 1000L)))
                .setPositiveButton(getString(R.string.Clear), (di, w) -> {
                    BrowserHistory.clearHistory();
                    historySize = 0;
                    refreshBrowserUi();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .makeRed(AlertDialog.BUTTON_POSITIVE)
                .show();
        } else if (id == BUTTON_OPEN_HISTORY) {
            if (browserPanel != null && panelOwner != null) {
                final BaseFragment owner = panelOwner;
                afterPanelClosed = () -> {
                    final HistoryFragment[] history = new HistoryFragment[1];
                    history[0] = new HistoryFragment(null, entry -> {
                        history[0].finishFragment();
                        if (owner.getParentActivity() != null) Browser.openUrl(owner.getParentActivity(), entry.url);
                    });
                    history[0].setCurrentAccount(owner.getCurrentAccount());
                    owner.presentFragment(history[0]);
                };
                browserPanel.dismiss();
                return;
            }
            final HistoryFragment[] fragment = new HistoryFragment[] { null };
            fragment[0] = new HistoryFragment(null, e -> {
                fragment[0].finishFragment();
                if (whenHistoryClicked != null) {
                    finishFragment();
                    whenHistoryClicked.run(e);
                } else {
                    Browser.openUrl(getContext(), e.url);
                }
            });
            presentFragment(fragment[0]);
        } else if (id == BUTTON_CLEAR_LIST) {
            new AlertDialog.Builder(browserContext(), getResourceProvider())
                .setTitle(getString(R.string.WebBrowserDeleteAllExceptionsTitle))
                .setMessage(getString(R.string.WebBrowserDeleteAllExceptionsMessage))
                .setPositiveButton(getString(R.string.Delete), (di, w) -> {
                    getMessagesController().clearAllWebBrowserExceptions();
                    refreshBrowserUi();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .makeRed(AlertDialog.BUTTON_POSITIVE)
                .show();
        } else if (item != null && item.instanceOf(WebsiteView.Factory.class)) {
            final WebsiteView websiteView = (WebsiteView) view;
            final String domain = websiteView.domain;
            ItemOptions.makeOptions((ViewGroup) fragmentView, websiteView)
                .setDimAlpha(40)
                .add(R.drawable.menu_delete_old, LocaleController.getString(R.string.Remove), () -> {
                    getMessagesController().removeWebBrowserException(domain);
                    refreshBrowserUi();
                })
                .show();
        } else if (id == BUTTON_SEARCH_ENGINE) {
            if (getParentActivity() == null) {
                return;
            }
            AtomicReference<Dialog> dialogRef = new AtomicReference<>();

            LinearLayout linearLayout = new LinearLayout(getContext());
            linearLayout.setOrientation(LinearLayout.VERTICAL);

            ArrayList<SearchEngine> searchEngines = SearchEngine.getSearchEngines();
            CharSequence[] items = new CharSequence[ searchEngines.size() ];

            for (int i = 0; i < items.length; ++i) {
                final SearchEngine engine = searchEngines.get(i);
                items[i] = engine.name;

                final int index = i;
                RadioColorCell cell = new RadioColorCell(getParentActivity());
                cell.setPadding(dp(4), 0, dp(4), 0);
                cell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                cell.setTextAndValue(items[index], index == SharedConfig.searchEngineType);
                ThemeBind.selectorBackground(cell, Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector));
                linearLayout.addView(cell);
                cell.setOnClickListener(v -> {
                    SharedConfig.setSearchEngineType(index);
                    ((TextCell) view).setValue(SearchEngine.getCurrent().name, true);
                    dialogRef.get().dismiss();
                });
            }

            Dialog dialog = new AlertDialog.Builder(getParentActivity())
                    .setTitle(getString(R.string.SearchEngine))
                    .setView(linearLayout)
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .create();
            dialogRef.set(dialog);
            showDialog(dialog);
        } else if (id == BUTTON_ADD_IN_APP_EXCEPTION || id == BUTTON_ADD_EXTERNAL_EXCEPTION) {
            final boolean inAppBrowserEnabled = getMessagesController().isWebBrowserInAppEnabled();
            if (getMessagesController().isWebBrowserExceptionsLimitReached(inAppBrowserEnabled)) {
                AlertsCreator.showSimpleAlert(panelOwner == null ? this : panelOwner,
                    getString(R.string.WebBrowserExceptionsLimitTitle),
                    getString(R.string.WebBrowserExceptionsLimitMessage));
            } else {
                AlertsCreator.showAddBrowserException(browserContext(), getResourceProvider(), inAppBrowserEnabled, domain -> {
                    getMessagesController().addWebBrowserException(domain, inAppBrowserEnabled);
                    refreshBrowserUi();
                });
            }
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    public static class WebsiteView extends FrameLayout implements Theme.Colorable {
        public final ImageView imageView;
        public final TextView titleView;
        public final TextView subtitleView;
        public final ImageView optionsView;

        public WebsiteView(Context context) {
            super(context);

            imageView = new ImageView(context);
            addView(imageView, LayoutHelper.createFrame(32, 32, Gravity.CENTER_VERTICAL | Gravity.LEFT, 16, 0, 0, 0));

            titleView = new TextView(context);
            ThemeBind.textColor(titleView, Theme.key_windowBackgroundWhiteBlackText);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            titleView.setMaxLines(1);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL, 64 + 4, 7, 54, 0));

            subtitleView = new TextView(context) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                    subtitleView.setPivotY(getMeasuredHeight() / 2f);
                }
            };
            ThemeBind.textColor(subtitleView, Theme.key_windowBackgroundWhiteGrayText);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            subtitleView.setMaxLines(1);
            subtitleView.setEllipsize(TextUtils.TruncateAt.END);
            subtitleView.setPivotX(0);
            addView(subtitleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL, 64 + 4, 30, 54, 0));

            optionsView = new ImageView(context);
            optionsView.setScaleType(ImageView.ScaleType.CENTER);
            optionsView.setImageResource(R.drawable.ic_ab_other);
            ThemeBind.colorFilter(optionsView, Theme.key_windowBackgroundWhiteGrayText3, PorterDuff.Mode.SRC_IN);
            addView(optionsView, LayoutHelper.createFrame(32, 32, Gravity.CENTER_VERTICAL | Gravity.RIGHT, 0, 0, 18, 0));
        }

        private AnimatedEmojiDrawable animatedEmojiDrawable;
        private String domain;
        private boolean needDivider;
        public void set(
            CharSequence title,
            String domain,
            long favicon,
            boolean divider
        ) {
            titleView.setText(title);
            subtitleView.setText(domain);
            if (TextUtils.isEmpty(title)) {
                subtitleView.setTranslationY(-dp(14));
                subtitleView.setScaleX(1.3f);
                subtitleView.setScaleY(1.3f);
            } else {
                subtitleView.setTranslationY(0);
                subtitleView.setScaleX(1f);
                subtitleView.setScaleY(1f);
            }
            this.domain = domain;
            String s = (TextUtils.isEmpty(title) ? domain.isEmpty() || TextUtils.isEmpty(domain) ? "" : domain : title).toString();

            if (animatedEmojiDrawable != null) {
                animatedEmojiDrawable.removeView(imageView);
                animatedEmojiDrawable = null;
            }

            letterBackground = null;
            if (favicon != 0) {
                animatedEmojiDrawable = AnimatedEmojiDrawable.make(UserConfig.selectedAccount, AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES_LARGE, favicon);
                animatedEmojiDrawable.addView(imageView);
                imageView.setImageDrawable(animatedEmojiDrawable);
            } else {
                CombinedDrawable drawable = new CombinedDrawable(
                    letterBackground = Theme.createRoundRectDrawable(dp(6), Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), .1f)),
                    new Drawable() {
                        private final Text text = new Text(s.substring(0, !s.isEmpty() ? 1 : 0), 14, AndroidUtilities.bold());
                        @Override
                        public void draw(@NonNull Canvas canvas) {
                            text.draw(canvas, getBounds().centerX() - text.getCurrentWidth() / 2f, getBounds().centerY(), Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), 1f);
                        }
                        @Override
                        public void setAlpha(int alpha) {}
                        @Override
                        public void setColorFilter(@Nullable ColorFilter colorFilter) {}
                        @Override
                        public int getOpacity() {
                            return PixelFormat.TRANSPARENT;
                        }
                    }
                );
                drawable.setCustomSize(dp(28), dp(28));
                imageView.setImageDrawable(drawable);
            }
            needDivider = divider;
            invalidate();
        }

        private Drawable letterBackground;

        @Override
        public void updateColors() {
            try {
                if (letterBackground != null) {
                    Theme.setDrawableColor(letterBackground, Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), .1f));
                    if (imageView != null) {
                        imageView.invalidate();
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        @Override
        protected void dispatchDraw(@NonNull Canvas canvas) {
            super.dispatchDraw(canvas);
            if (needDivider) {
                canvas.drawRect(dp(64), getHeight() - 1, getWidth(), getHeight(), Theme.dividerPaint);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(56), MeasureSpec.EXACTLY)
            );
        }

        public static class Factory extends UItem.UItemFactory<WebsiteView> {
            static { setup(new Factory()); }
            @Override
            public WebsiteView createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
                return new WebsiteView(context);
            }

            @Override
            public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
                final WebsiteView websiteView = (WebsiteView) view;
                websiteView.set(item.textValue, (String) item.text, item.longValue, divider);
            }

            public static UItem as(String domain, String title, long favicon) {
                UItem i = UItem.ofFactory(WebsiteView.Factory.class);
                i.text = domain;
                i.textValue = title;
                i.longValue = favicon;
                return i;
            }
        }
    }

    private static long getDirectorySize(File dir, Boolean cookies) {
        if (dir == null || !dir.exists()) {
            return 0;
        }
        long size = 0;
        if (dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    size += getDirectorySize(file, cookies);
                }
            }
        } else {
            if (cookies != null && (cookies != dir.getName().startsWith("Cookies"))) {
                return size;
            }
            size += dir.length();
        }
        return size;
    }

    private static boolean deleteDirectory(File dir, Boolean cookies) {
        if (dir == null || !dir.exists()) {
            return false;
        }
        if (dir.isDirectory()) {
            boolean allDeleted = true;
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (cookies != null && (cookies != file.getName().startsWith("Cookies"))) {
                        continue;
                    }
                    if (!deleteDirectory(file, cookies)) {
                        allDeleted = false;
                    }
                }
            }
            if (allDeleted) {
                dir.delete();
            }
        } else {
            if (cookies != null && (cookies != dir.getName().startsWith("Cookies"))) {
                return false;
            }
            dir.delete();
        }
        return true;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }
}
