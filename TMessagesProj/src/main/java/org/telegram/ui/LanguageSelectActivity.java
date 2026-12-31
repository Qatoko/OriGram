/*
 * This is the source code of Telegram for Android v. 1.3.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import android.content.Context;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.View;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

//import com.google.mlkit.common.model.RemoteModelManager;
//import com.google.mlkit.nl.translate.TranslateRemoteModel;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.TranslateController;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.LanguageCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextRadioCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.TranslateAlert2;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Timer;

public class LanguageSelectActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    private ListAdapter searchListViewAdapter;
    private EmptyTextProgressView emptyView;

    private boolean searchWas;
    private boolean searching;

    private Timer searchTimer;
    private ArrayList<LocaleController.LocaleInfo> searchResult;
    private ArrayList<LocaleController.LocaleInfo> sortedLanguages;
    private ArrayList<LocaleController.LocaleInfo> unofficialLanguages;

//    private ArrayList<String> translationModels;

    private ActionBarMenuItem searchItem;
    private int translateSettingsBackgroundHeight;
    private OriGramTranslationSettingsActivity translationEditor;

    @Override
    public boolean onFragmentCreate() {
        fillLanguages();
        LocaleController.getInstance().loadRemoteLanguages(currentAccount, false);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.suggestedLangpack);

//        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class)
//            .addOnSuccessListener(res -> {
//                translationModels = new ArrayList<>();
//                for (TranslateRemoteModel model : res) {
//                    if (!"en".equalsIgnoreCase(model.getLanguage())) {
//                        translationModels.add(model.getLanguage());
//                    }
//                }
//                if (translationModels.isEmpty()) {
//                    translationModels = null;
//                    return;
//                }
//                if (listAdapter != null) {
//                    listAdapter.notifyDataSetChanged();
//                }
//            });

        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        if (translationEditor != null) translationEditor.closeInline(false);
        super.onFragmentDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.suggestedLangpack);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);

        searching = false;
        searchWas = false;

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.Language));
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) {
                    finishFragment();
                }
            }
        });

        SimpleActionBarMenu menu = simpleActionBar.createMenu();
        searchItem = menu.addItem(0, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchExpand() {
                searching = true;
            }

            @Override
            public void onSearchCollapse() {
                search(null);
                searching = false;
                searchWas = false;
                if (listView != null) {
                    emptyView.setVisibility(View.GONE);
                    listView.setAdapter(listAdapter);
                }
            }

            @Override
            public void onTextChanged(EditText editText) {
                String text = editText.getText().toString();
                search(text);
                if (text.length() != 0) {
                    searchWas = true;
                    if (listView != null) {
                        listView.setAdapter(searchListViewAdapter);
                    }
                } else {
                    searching = false;
                    searchWas = false;
                    if (listView != null) {
                        emptyView.setVisibility(View.GONE);
                        listView.setAdapter(listAdapter);
                    }
                }
            }
        });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));

        listAdapter = new ListAdapter(context, false);
        searchListViewAdapter = new ListAdapter(context, true);

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;
        ThemeBind.backgroundColor(frameLayout, Theme.key_windowBackgroundGray);

        emptyView = new EmptyTextProgressView(context);
        emptyView.setText(LocaleController.getString(R.string.NoResult));
        emptyView.showTextView();
        emptyView.setShowAtCenter(true);

        listView = new RecyclerListView(context) {
            @Override
            protected boolean canHighlightChildAt(View child, float x, float y) {
                // Language tiles already have their own rounded press surface.
                return !(child instanceof LanguageTile) && super.canHighlightChildAt(child, x, y);
            }
        };
        listView.setItemSelectorColorProvider(position -> {
            RecyclerView.Adapter adapter = listView.getAdapter();
            return adapter != null && position >= 0 && position < adapter.getItemCount()
                    && adapter.getItemViewType(position) == VIEW_TYPE_LANGUAGE ? 0x00000000 : null;
        });
        listView.setEmptyView(emptyView);
        listView.setSectionsDrawBackground(false);
        GridLayoutManager grid = new GridLayoutManager(context, 3);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                RecyclerView.Adapter adapter = listView.getAdapter();
                return adapter != null && position < adapter.getItemCount()
                        && adapter.getItemViewType(position) == VIEW_TYPE_LANGUAGE ? 1 : grid.getSpanCount();
            }
        });
        listView.setLayoutManager(grid);
        listView.setPadding(AndroidUtilities.dp(9), 0, AndroidUtilities.dp(9), AndroidUtilities.dp(8));
        listView.setClipToPadding(false);
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(listAdapter);
        org.telegram.ui.Components.OriGramSettingsGridZoom.install(listView, "languages", position ->
                listAdapter.getItemViewType(position) == VIEW_TYPE_LANGUAGE);
        OriGramSettingsCapsules.installGridSection(listView, getResourceProvider(), position -> {
            RecyclerView.Adapter adapter = listView.getAdapter();
            if (adapter == null || position < 0 || position >= adapter.getItemCount()) return false;
            int type = adapter.getItemViewType(position);
            return type == VIEW_TYPE_LANGUAGE || type == VIEW_TYPE_HEADER;
        }, position -> listAdapter.getItemViewType(position) == VIEW_TYPE_LANGUAGE,
                AndroidUtilities.dp(OriGramSettingsCapsules.SECTION_SIDE_DP),
                AndroidUtilities.dp(OriGramSettingsCapsules.GRID_SECTION_INNER_DP));
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator() {
            @Override
            protected void onMoveAnimationUpdate(RecyclerView.ViewHolder holder) {
                listView.invalidate();
                listView.updateSelector();
            }
        };
        itemAnimator.setDurations(400);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        listView.setItemAnimator(itemAnimator);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            try {
                if (view instanceof TranslationPreviewRow) {
                    if (translationEditor == null && fragmentView instanceof FrameLayout) {
                        OriGramTranslationSettingsActivity editor = new OriGramTranslationSettingsActivity();
                        translationEditor = editor;
                        editor.openInline(this, (FrameLayout) fragmentView, listView, simpleActionBar, () -> {
                            if (translationEditor == editor) translationEditor = null;
                            if (listAdapter != null) listAdapter.notifyDataSetChanged();
                        });
                    }
                    return;
                }
                if (getParentActivity() == null || parentLayout == null || !(view instanceof LanguageTile)) {
                    return;
                }
                boolean search = listView.getAdapter() == searchListViewAdapter;
                if (!search) {
                    position -= languagesStartsPosition;
                }
                LocaleController.LocaleInfo localeInfo;
                if (search) {
                    if (searchResult == null || position < 0 || position >= searchResult.size()) return;
                    localeInfo = searchResult.get(position);
                } else if (!unofficialLanguages.isEmpty() && position >= 0 && position < unofficialLanguages.size()) {
                    localeInfo = unofficialLanguages.get(position);
                } else {
                    if (!unofficialLanguages.isEmpty()) {
                        position -= unofficialLanguages.size() + 1;
                    }
                    localeInfo = sortedLanguages.get(position);
                }
                if (localeInfo != null) {
                    LocaleController.LocaleInfo prevLocale = LocaleController.getInstance().getCurrentLocaleInfo();
                    boolean sameLang = prevLocale == localeInfo;

                    final AlertDialog progressDialog = new AlertDialog(getContext(), AlertDialog.ALERT_TYPE_SPINNER);
                    if (!sameLang) {
                        progressDialog.showDelayed(500);
                    }
                    getMessagesController().getTranslateController().reset();
                    int reqId = LocaleController.getInstance().applyLanguage(localeInfo, true, false, false, true, currentAccount, () -> {
                        progressDialog.dismiss();
                        if (!sameLang) {
                            AndroidUtilities.runOnUIThread(() -> {
                                simpleActionBar.closeSearchField();
                                updateLanguage();
                            }, 10);
                        }
                    });
                    if (reqId != 0) {
                        progressDialog.setOnCancelListener(di -> {
                            LocaleController.getInstance().cancelRemoteLanguageRequest(reqId);
                        });
                    }

                    String langCode = localeInfo.pluralLangCode,
                            prevLangCode = prevLocale.pluralLangCode;
                    HashSet<String> selectedLanguages = RestrictedLanguagesSelectActivity.getRestrictedLanguages();
                    HashSet<String> newSelectedLanguages = new HashSet<String>(selectedLanguages);

                    if (selectedLanguages.contains(prevLangCode) && !selectedLanguages.contains(langCode)) {
                        newSelectedLanguages.removeIf(s -> s != null && s.equals(prevLangCode));
                    }
                    if (langCode != null && !"null".equals(langCode)) {
                        newSelectedLanguages.add(langCode);
                    }
                    RestrictedLanguagesSelectActivity.updateRestrictedLanguages(newSelectedLanguages, false);
                    MessagesController.getInstance(currentAccount).getTranslateController().checkRestrictedLanguagesUpdate();
                    MessagesController.getInstance(currentAccount).getTranslateController().cleanup();

                    TranslateController.invalidateSuggestedLanguageCodes();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });

        listView.setOnItemLongClickListener((view, position) -> {
            try {
                if (getParentActivity() == null || parentLayout == null || !(view instanceof LanguageTile)) {
                    return false;
                }
                boolean search = listView.getAdapter() == searchListViewAdapter;
                if (!search) {
                    position -= languagesStartsPosition;
                }
                LocaleController.LocaleInfo localeInfo;
                if (search) {
                    localeInfo = searchResult.get(position);
                } else if (!unofficialLanguages.isEmpty() && position >= 0 && position < unofficialLanguages.size()) {
                    localeInfo = unofficialLanguages.get(position);
                } else {
                    if (!unofficialLanguages.isEmpty()) {
                        position -= unofficialLanguages.size() + 1;
                    }
                    localeInfo = sortedLanguages.get(position);
                }
                if (localeInfo == null || localeInfo.pathToFile == null || localeInfo.isRemote() && localeInfo.serverIndex != Integer.MAX_VALUE) {
                    return false;
                }
                final LocaleController.LocaleInfo finalLocaleInfo = localeInfo;
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(LocaleController.getString(R.string.DeleteLocalizationTitle));
                builder.setMessage(AndroidUtilities.replaceTags(LocaleController.formatString("DeleteLocalizationText", R.string.DeleteLocalizationText, localeInfo.name)));
                builder.setPositiveButton(LocaleController.getString(R.string.Delete), (dialogInterface, i) -> {
                    if (LocaleController.getInstance().deleteLanguage(finalLocaleInfo, currentAccount)) {
                        fillLanguages();
                        if (searchResult != null) {
                            searchResult.remove(finalLocaleInfo);
                        }
                        if (listAdapter != null) {
                            listAdapter.notifyDataSetChanged();
                        }
                        if (searchListViewAdapter != null) {
                            searchListViewAdapter.notifyDataSetChanged();
                        }
                    }
                });
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            return true;
        });

        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    AndroidUtilities.hideKeyboard(getParentActivity().getCurrentFocus());
                }
            }
        });

        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.suggestedLangpack) {
            if (listAdapter != null) {
                fillLanguages();
                AndroidUtilities.runOnUIThread(() -> { listAdapter.notifyDataSetChanged(); });
            }
        }
    }

    private void fillLanguages() {
        final LocaleController.LocaleInfo currentLocale = LocaleController.getInstance().getCurrentLocaleInfo();
        Comparator<LocaleController.LocaleInfo> comparator = (o, o2) -> {
            if (o == currentLocale) {
                return -1;
            } else if (o2 == currentLocale) {
                return 1;
            } else if (o.serverIndex == o2.serverIndex) {
                return o.name.compareTo(o2.name);
            }
            if (o.serverIndex > o2.serverIndex) {
                return 1;
            } else if (o.serverIndex < o2.serverIndex) {
                return -1;
            }
            return 0;
        };

        sortedLanguages = new ArrayList<>();
        unofficialLanguages = new ArrayList<>(LocaleController.getInstance().unofficialLanguages);

        ArrayList<LocaleController.LocaleInfo> arrayList = LocaleController.getInstance().languages;
        for (int a = 0, size = arrayList.size(); a < size; a++) {
            LocaleController.LocaleInfo info = arrayList.get(a);
            if (info.serverIndex != Integer.MAX_VALUE) {
                sortedLanguages.add(info);
            } else {
                unofficialLanguages.add(info);
            }
        }
        Collections.sort(sortedLanguages, comparator);
        Collections.sort(unofficialLanguages, comparator);
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        LocaleController.getInstance().checkForcePatchLangpack(currentAccount, () -> {
            if (!isPaused) {
                updateLanguage();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (translationEditor != null) translationEditor.refreshInline();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override public boolean onBackPressed(boolean invoked) {
        if (closeOpenMenuOverlay(invoked)) return false;
        if (translationEditor == null || hasShownSheet()) return super.onBackPressed(invoked);
        if (invoked) translationEditor.closeInline(true);
        return false;
    }

    @Override public org.telegram.ui.Components.OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        if (translationEditor == null || hasShownSheet()) return super.createOriGramBackMotion();
        return translationEditor.inlineBackMotion();
    }

    @Override public boolean isSwipeBackEnabled(android.view.MotionEvent event) {
        return translationEditor == null && super.isSwipeBackEnabled(event);
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (translationEditor != null) translationEditor.updateInlineInsets(listView);
    }

    public void search(final String query) {
        if (query == null) {
            searching = false;
            searchResult = null;
            if (listView != null) {
                emptyView.setVisibility(View.GONE);
                listView.setAdapter(listAdapter);
            }
        } else {
            processSearch(query);
        }
    }

    private void updateLanguage() {
        if (simpleActionBar != null) {
            String newTitle = LocaleController.getString(R.string.Language);
            if (!TextUtils.equals(simpleActionBar.getTitle(), newTitle)) {
                simpleActionBar.setTitleAnimated(newTitle, true, 350, CubicBezierInterpolator.EASE_OUT_QUINT);
            }
        }
        if (listAdapter != null) {
            listAdapter.notifyItemRangeChanged(0, listAdapter.getItemCount());
//            for (int i = 0; i < listView.getChildCount(); ++i) {
//                View child = listView.getChildAt(i);
//                listAdapter.onBindViewHolder(listView.getChildViewHolder(child), listView.getChildAdapterPosition(child));
//                if (child instanceof TextRadioCell) {
//                    ((TextRadioCell) child).updateRTL();
//                } else if (child instanceof TextInfoPrivacyCell) {
//                    ((TextInfoPrivacyCell) child).updateRTL();
//                }
//            }
        }
    }

    private void processSearch(final String query) {
        Utilities.searchQueue.postRunnable(() -> {

            String q = query.trim().toLowerCase();
            if (q.length() == 0) {
                updateSearchResults(new ArrayList<>());
                return;
            }
            long time = System.currentTimeMillis();
            ArrayList<LocaleController.LocaleInfo> resultArray = new ArrayList<>();

            for (int a = 0, N = unofficialLanguages.size(); a < N; a++) {
                LocaleController.LocaleInfo c = unofficialLanguages.get(a);
                if (c.name.toLowerCase().startsWith(q) || c.nameEnglish.toLowerCase().startsWith(q)) {
                    resultArray.add(c);
                }
            }

            for (int a = 0, N = sortedLanguages.size(); a < N; a++) {
                LocaleController.LocaleInfo c = sortedLanguages.get(a);
                if (c.name.toLowerCase().startsWith(q) || c.nameEnglish.toLowerCase().startsWith(q)) {
                    resultArray.add(c);
                }
            }

            updateSearchResults(resultArray);
        });
    }

    private void updateSearchResults(final ArrayList<LocaleController.LocaleInfo> arrCounties) {
        AndroidUtilities.runOnUIThread(() -> {
            searchResult = arrCounties;
            searchListViewAdapter.notifyDataSetChanged();
        });
    }

    public static final int VIEW_TYPE_LANGUAGE = 0;
    public static final int VIEW_TYPE_SHADOW = 1;
    public static final int VIEW_TYPE_SWITCH = 2;
    public static final int VIEW_TYPE_HEADER = 3;
    public static final int VIEW_TYPE_SETTINGS = 4;
    public static final int VIEW_TYPE_SETTINGS_2 = 5;
    public static final int VIEW_TYPE_INFO = 6;

    // The full-width preview and language heading precede the grid.
    private final int languagesStartsPosition = 2;

    private final class LanguageTile extends LinearLayout {
        final OriGramToggleButton button;

        LanguageTile(Context context) {
            super(context);
            setOrientation(VERTICAL);
            int horizontal = AndroidUtilities.dp(OriGramSettingsCapsules.GRID_CARD_HORIZONTAL_DP);
            int vertical = AndroidUtilities.dp(OriGramSettingsCapsules.GRID_CARD_VERTICAL_DP);
            setPadding(horizontal, vertical, horizontal, vertical);
            button = new OriGramToggleButton(context, getResourceProvider(), "");
            button.setTextSize(14);
            button.setMaxLines(5);
            button.setGravity(Gravity.CENTER);
            button.setPadding(AndroidUtilities.dp(5), AndroidUtilities.dp(7), AndroidUtilities.dp(5), AndroidUtilities.dp(7));
            button.setClickable(false);
            button.setFocusable(false);
            button.setDuplicateParentStateEnabled(true);
            button.setClipToOutline(true);
            button.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(button, new LinearLayout.LayoutParams(-1, -1));
            setLayoutParams(new RecyclerView.LayoutParams(-1, AndroidUtilities.dp(90)));
        }

        void bind(LocaleController.LocaleInfo locale) {
            boolean checked = locale == LocaleController.getInstance().getCurrentLocaleInfo();
            String title = locale.name;
            String subtitle = locale.nameEnglish;
            if (locale.isLocal()) {
                subtitle = TextUtils.isEmpty(subtitle) ? LocaleController.getString(R.string.LanguageCustom)
                        : subtitle + " · " + LocaleController.getString(R.string.LanguageCustom);
            }
            SpannableStringBuilder label = new SpannableStringBuilder(title);
            label.setSpan(new StyleSpan(Typeface.BOLD), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!TextUtils.isEmpty(subtitle) && !TextUtils.equals(title, subtitle)) {
                label.append('\n');
                int from = label.length();
                label.append(subtitle);
                label.setSpan(new RelativeSizeSpan(.84f), from, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                label.setSpan(new android.text.style.CharacterStyle() {
                    @Override public void updateDrawState(android.text.TextPaint paint) {
                        paint.setAlpha(Math.round(paint.getAlpha() * .70f));
                    }
                }, from, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            button.setTypeface(Typeface.DEFAULT);
            button.setText(label);
            button.setEllipsize(TextUtils.TruncateAt.END);
            button.setChecked(checked);
            setContentDescription(label);
        }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(button.isChecked());
        }
    }

    private final class TranslationPreviewRow extends LinearLayout {
        final TextView heading;
        final FrameLayout previewHost;

        TranslationPreviewRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(AndroidUtilities.dp(3), AndroidUtilities.dp(8), AndroidUtilities.dp(3), AndroidUtilities.dp(8));
            heading = OriGramSettingsCapsules.heading(context, getResourceProvider(), "");
            heading.setTypeface(AndroidUtilities.bold());
            heading.setPadding(0, AndroidUtilities.dp(3), 0, AndroidUtilities.dp(3));
            addView(heading, new LinearLayout.LayoutParams(-1, -2));
            previewHost = new FrameLayout(context) {
                @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) { return false; }
            };
            previewHost.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16),
                    Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider())));
            previewHost.setClipToOutline(true);
            org.telegram.ui.Components.OriGramPreviewLayout.OverviewViewport viewport =
                    new org.telegram.ui.Components.OriGramPreviewLayout.OverviewViewport(context, () -> translationEditor == null);
            viewport.roundOverview(16);
            viewport.addView(previewHost, new android.widget.ScrollView.LayoutParams(-1, -2));
            addView(viewport, new LinearLayout.LayoutParams(-1, -2));
            OriGramSettingsCapsules.wrap(this, getResourceProvider(), heading, viewport);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        }

        void bind() {
            heading.setText(LocaleController.getString(R.string.TranslateMessages));
            setContentDescription(heading.getText());
            previewHost.removeAllViews();
            ThemePreviewMessagesCell preview = OriGramTranslationSettingsActivity.createOverviewPreview(
                    getContext(), parentLayout, getResourceProvider(), getCurrentAccount());
            previewHost.addView(preview, LayoutHelper.createFrame(-1, -2));
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context mContext;
        private final boolean search;

        ListAdapter(Context context, boolean isSearch) {
            mContext = context;
            search = isSearch;
        }

        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getItemViewType() == VIEW_TYPE_LANGUAGE || holder.getItemViewType() == VIEW_TYPE_SETTINGS_2;
        }

        @Override public int getItemCount() {
            if (search) return searchResult == null ? 0 : searchResult.size();
            return languagesStartsPosition + sortedLanguages.size() + unofficialLanguages.size()
                    + (unofficialLanguages.isEmpty() ? 0 : 1);
        }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            if (viewType == VIEW_TYPE_LANGUAGE) {
                view = new LanguageTile(mContext);
            } else if (viewType == VIEW_TYPE_SETTINGS_2) {
                view = new TranslationPreviewRow(mContext);
            } else if (viewType == VIEW_TYPE_HEADER) {
                TextView heading = OriGramSettingsCapsules.heading(mContext, getResourceProvider(), LocaleController.getString(R.string.Language));
                heading.setTypeface(AndroidUtilities.bold());
                heading.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(6));
                view = heading;
            } else {
                view = new View(mContext);
                view.setLayoutParams(new RecyclerView.LayoutParams(-1, AndroidUtilities.dp(8)));
            }
            return new RecyclerListView.Holder(view);
        }

        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (holder.itemView instanceof TranslationPreviewRow) {
                ((TranslationPreviewRow) holder.itemView).bind();
            } else if (holder.itemView instanceof LanguageTile) {
                LocaleController.LocaleInfo locale;
                if (search) {
                    locale = searchResult.get(position);
                } else {
                    int index = position - languagesStartsPosition;
                    if (index < unofficialLanguages.size()) locale = unofficialLanguages.get(index);
                    else locale = sortedLanguages.get(index - (unofficialLanguages.isEmpty() ? 0 : unofficialLanguages.size() + 1));
                }
                ((LanguageTile) holder.itemView).bind(locale);
            } else if (holder.getItemViewType() == VIEW_TYPE_HEADER) {
                ((TextView) holder.itemView).setText(LocaleController.getString(R.string.Language));
            }
        }

        @Override public int getItemViewType(int position) {
            if (search) return VIEW_TYPE_LANGUAGE;
            if (position == 0) return VIEW_TYPE_SETTINGS_2;
            if (position == 1) return VIEW_TYPE_HEADER;
            if (!unofficialLanguages.isEmpty() && position == languagesStartsPosition + unofficialLanguages.size()) return VIEW_TYPE_SHADOW;
            return VIEW_TYPE_LANGUAGE;
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();


//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));


        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_TEXTCOLOR, null, null, null, null, Theme.key_emptyListPlaceholder));



        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{LanguageCell.class}, new String[]{"checkImage"}, null, null, null, Theme.key_featuredStickers_addedIcon));

        return themeDescriptions;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }


    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_windowBackgroundWhiteGrayText3);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundGrayShadow);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
        keys.add(Theme.key_windowBackgroundWhite);
    }
}
