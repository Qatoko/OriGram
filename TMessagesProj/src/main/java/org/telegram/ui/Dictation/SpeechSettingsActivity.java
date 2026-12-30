// [DICTATION] Speech to text settings (opened from the ⚙ next to the dictation island): the on-device languages —
// Auto-Detect, and per language its model's download (progress on every language of that model, then a checkmark;
// without Auto-Detect the downloaded ones are switched on / off here) — and on-device transcription of voice messages
// (Premium). The downloaded models (with the VAD and tinylid) can be deleted; betas can also delete the transcriptions
// made on this device.
package org.telegram.ui.Dictation;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.animation.ValueAnimator;
import android.widget.ScrollView;
import android.view.MotionEvent;
import android.text.TextUtils;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.ActionBar.ThemeBind;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SpeechSettingsActivity extends UniversalFragment {

    // [NIGHT-ONE-ACCENT] user 11-25: Night — one accent from the filled buttons for the switch, the Hero demo and the blue
    // section headers on this page (they were three blues: #229AF0 / #61A3D7 / #79C4FC). Day unchanged. Page-scoped trial.
    private Theme.ResourcesProvider accentRp;

    private boolean nightPage() {
        return AndroidUtilities.computePerceivedBrightness(Theme.getColor(Theme.key_windowBackgroundWhite, super.getResourceProvider())) < .5f;
    }

    @Override
    public Theme.ResourcesProvider getResourceProvider() {
        if (accentRp == null) {
            final Theme.ResourcesProvider base = super.getResourceProvider();
            accentRp = key -> {
                if (nightPage() && key == Theme.key_switchTrackChecked) {
                    return Theme.getColor(Theme.key_featuredStickers_addButton, base);
                }
                if (nightPage() && key == Theme.key_windowBackgroundWhiteBlueHeader) {
                    // accent TEXT: the same hue, lifted toward white so it reads lighter on the dark island
                    return androidx.core.graphics.ColorUtils.blendARGB(Theme.getColor(Theme.key_featuredStickers_addButton, base), 0xFFFFFFFF, .28f);
                }
                return Theme.getColor(key, base);
            };
        }
        return accentRp;
    }

    public static final int ID_AUTO = 1;
    public static final int ID_LANGUAGES_HEADER = 2;
    public static final int ID_TRANSCRIPTION_HEADER = 3;
    public static final int ID_DELETE = 4;
    private static final int ID_DELETE_TRANSCRIPTIONS = 5;
    public static final int ID_LIVE_TEXT = 6;
    private static final int ID_SHOW_DETECTED = 8; // betas: tinylid's verdicts over a dictation
    private static final int ID_PARAGRAPHS = 13; // tinypar: long on-device transcriptions in paragraphs
    public static final int ID_TRANSCRIBE_DEVICE = 10, ID_TRANSCRIBE_CLOUD = 11; // [SPEECH-SETTINGS-WHERE]
    private static final int ID_LANGUAGE = 100; // + the row in rowLanguages (the user's languages first)
    private String[] serverLanguages; // DictationAsr.languages() the rows were made from

    private OriGramToggleButton autoRow;
    private UItem languagesItem, whereItem;
    private LinearLayout languageList;
    private ScrollView languageScroll;
    private OriGramActionButton languageExpand;
    private ValueAnimator languageAnimation;
    private boolean languagesExpanded;
    private OriGramDropdown whereDropdown;
    private final android.util.SparseArray<OriGramToggleButton> toggles = new android.util.SparseArray<>();
    private final android.util.SparseArray<UItem> toggleItems = new android.util.SparseArray<>();
    private Row[] languageRows = new Row[0];
    private String[] rowLanguages = new String[0];
    private String highlightLanguage;
    private int highlightItemId;
    private final Runnable onModelsChanged = this::onModelsChanged;

    public SpeechSettingsActivity() {}

    public SpeechSettingsActivity(String highlightLanguage) {
        this.highlightLanguage = highlightLanguage;
    }

    public SpeechSettingsActivity scrollToItemId(int itemId) {
        this.highlightItemId = itemId;
        highlightTargetItem();
        return this;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        autoRow = new OriGramToggleButton(context, getResourceProvider(), LocaleController.getString(R.string.SpeechToTextAutoDetect));
        autoRow.setOnClickListener(v -> {
            DictationAsr.setAutoDetect(!DictationAsr.isAutoDetect());
            updateRows();
        });
        if (languageAnimation != null) languageAnimation.cancel();
        languagesItem = whereItem = null;
        languageList = null;
        languageScroll = null;
        languageExpand = null;
        whereDropdown = null;
        toggles.clear();
        toggleItems.clear();
        createLanguageRows(context);
        fragmentView = super.createView(context);
        ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundGray);
        listView.setSectionsDrawBackground(false);
        listView.setItemAnimator(null);
        listView.setDisableHighlightState(true);
        if (simpleActionBar != null) {
            simpleActionBar.setActionBarMenuOnItemClick(new org.telegram.ui.ActionBar.ActionBar.ActionBarMenuOnItemClick() {
                @Override public void onItemClick(int id) {
                    if (id == -1 && onBackPressed(true)) finishFragment();
                }
            });
        }
        DictationAsr.addListener(onModelsChanged);
        DictationModels.refresh(); // newer models since the last check
        highlightLanguageRow();
        highlightTargetItem();
        return fragmentView;
    }

    private void highlightTargetItem() {
        if (highlightItemId == 0 || listView == null) return;
        final int itemId = highlightItemId == ID_TRANSCRIBE_CLOUD || highlightItemId == ID_TRANSCRIPTION_HEADER ? ID_TRANSCRIBE_DEVICE : highlightItemId == ID_AUTO ? ID_LANGUAGES_HEADER : highlightItemId;
        final int pos = listView.findPositionByItemId(itemId);
        if (pos < 0) return;
        highlightItemId = 0;
        if (listView.getLayoutManager() instanceof androidx.recyclerview.widget.LinearLayoutManager) {
            ((androidx.recyclerview.widget.LinearLayoutManager) listView.getLayoutManager()).scrollToPositionWithOffset(pos, dp(120));
        } else {
            listView.scrollToPosition(pos);
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (listView != null) {
                listView.highlightRow(() -> listView.findPositionByItemId(itemId));
            }
        }, 200);
    }

    private void highlightLanguageRow() {
        if (highlightLanguage == null || listView == null) return;
        int match = -1;
        for (int i = 0; i < rowLanguages.length; i++) {
            if (DictationLanguages.sameLanguage(rowLanguages[i], highlightLanguage)) {
                match = i;
                break;
            }
        }
        if (match < 0) return;
        final int pos = listView.findPositionByItemId(ID_LANGUAGES_HEADER);
        if (pos < 0 || languageScroll == null) return;
        final Row target = languageRows[match];
        highlightLanguage = null;
        setLanguagesExpanded(true, false);
        if (listView.getLayoutManager() instanceof androidx.recyclerview.widget.LinearLayoutManager) {
            ((androidx.recyclerview.widget.LinearLayoutManager) listView.getLayoutManager()).scrollToPositionWithOffset(pos, dp(84));
        } else {
            listView.scrollToPosition(pos);
        }
        final ScrollView scroll = languageScroll;
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                if (scroll != languageScroll || target.getParent() != languageList) {
                    scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    return;
                }
                if (!scroll.isShown() || scroll.getHeight() == 0 || target.getHeight() == 0) return;
                scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                scroll.scrollTo(0, target.getTop());
                target.announceForAccessibility(target.name.getText());
            }
        });
    }

    /** Delete All Languages: only with something to delete. */
    private static boolean showDelete() {
        return DictationAsr.anyDownloaded();
    }

    private boolean deleteShown;

    /** The user's languages first (phone country, app, system, keyboard: DictationLanguages.preferred), then the rest
     *  in the server's order; each language once. */
    private String[] orderLanguages(Context context, String[] server) {
        final ArrayList<String> out = new ArrayList<>(server.length);
        for (String pref : DictationLanguages.preferred(context, currentAccount)) {
            for (String l : server) {
                if (DictationLanguages.sameLanguage(l, pref) && !containsLanguage(out, l)) {
                    out.add(l);
                    break;
                }
            }
        }
        for (String l : server) {
            if (!containsLanguage(out, l)) out.add(l);
        }
        return out.toArray(new String[0]);
    }

    private static boolean containsLanguage(ArrayList<String> list, String lang) {
        for (String s : list) {
            if (s.equalsIgnoreCase(lang) || DictationLanguages.sameLanguage(s, lang)) return true;
        }
        return false;
    }

    /** A row per language of the server's models (they change when its list arrives). */
    private void createLanguageRows(Context context) {
        serverLanguages = DictationAsr.languages();
        rowLanguages = orderLanguages(context, serverLanguages);
        languageRows = new Row[rowLanguages.length];
        for (int i = 0; i < rowLanguages.length; i++) {
            String lang = rowLanguages[i];
            String name = DictationController.languageName(lang);
            languageRows[i] = new Row(context, lang, name == null ? lang : name);
        }
        populateLanguageList();
    }

    private void onModelsChanged() {
        if (!java.util.Arrays.equals(serverLanguages, DictationAsr.languages()) && getContext() != null && listView != null) {
            createLanguageRows(getContext());
            listView.adapter.update(true);
            highlightLanguageRow();
            highlightTargetItem();
            return;
        }
        if (deleteShown != showDelete() && listView != null && listView.adapter != null) {
            listView.adapter.update(true); // the first model came in / the last one went: Delete All Languages with it
            highlightTargetItem();
            return;
        }
        updateRows();
    }

    @Override
    public void onFragmentDestroy() {
        DictationAsr.removeListener(onModelsChanged);
        if (languageAnimation != null) languageAnimation.cancel();
        super.onFragmentDestroy();
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.SpeechToTextPageTitle); // user 11-27: the page is "Transcription"
    }

    private boolean russian() {
        return "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language());
    }

    private String tr(String ru, String en) { return russian() ? ru : en; }

    private CharSequence label(CharSequence title, CharSequence hint) {
        if (TextUtils.isEmpty(hint)) return title;
        android.text.SpannableStringBuilder result = new android.text.SpannableStringBuilder(title);
        result.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, result.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.append('\n');
        int start = result.length();
        result.append(hint);
        result.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), start, result.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, result.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(new android.text.style.ForegroundColorSpan(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider())),
                start, result.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    private UItem custom(int id, View view, boolean tile) {
        UItem item = UItem.asCustom(id, view);
        item.intValue = LayoutHelper.WRAP_CONTENT;
        if (tile) item.setSpanCount(1);
        return item;
    }

    private UItem full(int id, View control) {
        if (control.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) control.getParent()).removeView(control);
        }
        FrameLayout row = new FrameLayout(getContext());
        int side = dp(OriGramSettingsCapsules.SECTION_SIDE_DP + OriGramSettingsCapsules.ROW_SIDE_DP);
        row.setPadding(side, dp(4), side, dp(4));
        row.addView(control, new FrameLayout.LayoutParams(-1, -2));
        return custom(id, row, false);
    }

    private void populateLanguageList() {
        if (languageList == null) return;
        languageList.removeAllViews();
        for (Row row : languageRows) {
            languageList.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        refreshLanguageSummary();
    }

    private void refreshLanguageSummary() {
        if (languageExpand == null) return;
        int installed = 0;
        for (String lang : rowLanguages) {
            if (DictationAsr.isLanguageUserDownloaded(lang)) installed++;
        }
        CharSequence summary = label(tr("Выбор языков", "Choose languages"),
                installed + " / " + rowLanguages.length);
        if (!TextUtils.equals(languageExpand.getText(), summary)) languageExpand.setText(summary);
        languageExpand.setExpanded(languagesExpanded);
    }

    private int languageViewportHeight() {
        return Math.min(dp(320), Math.max(dp(120), (int) (AndroidUtilities.displaySize.y * .42f)));
    }

    private void setLanguagesExpanded(boolean expanded, boolean animated) {
        languagesExpanded = expanded;
        refreshLanguageSummary();
        if (languageScroll == null) return;
        if (languageAnimation != null) {
            ValueAnimator previous = languageAnimation;
            languageAnimation = null;
            previous.cancel();
        }
        final ScrollView scroll = languageScroll;
        int from = scroll.getVisibility() == View.VISIBLE ? Math.max(0, scroll.getHeight()) : 0;
        int to = expanded ? languageViewportHeight() : 0;
        if (!animated || !scroll.isAttachedToWindow() || from == to) {
            scroll.getLayoutParams().height = to;
            scroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
            scroll.requestLayout();
            return;
        }
        scroll.getLayoutParams().height = from;
        scroll.setVisibility(View.VISIBLE);
        languageAnimation = ValueAnimator.ofInt(from, to);
        languageAnimation.setDuration(230);
        languageAnimation.setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.EASE_OUT_QUINT);
        languageAnimation.addUpdateListener(animator -> {
            scroll.getLayoutParams().height = (Integer) animator.getAnimatedValue();
            scroll.requestLayout();
        });
        languageAnimation.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                if (languageAnimation != animator) return;
                languageAnimation = null;
                scroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
            }
        });
        languageAnimation.start();
    }

    private UItem createLanguagesItem() {
        Context context = getContext();
        LinearLayout outer = new LinearLayout(context);
        outer.setOrientation(LinearLayout.VERTICAL);
        int side = dp(OriGramSettingsCapsules.SECTION_SIDE_DP);
        outer.setPadding(side, 0, side, 0);
        languageExpand = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.EXPAND, "");
        languageExpand.setTypeface(android.graphics.Typeface.DEFAULT);
        languageExpand.setOnClickListener(v -> setLanguagesExpanded(!languagesExpanded, true));
        languageScroll = new ScrollView(context) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN && getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                boolean handled = super.dispatchTouchEvent(event);
                if ((!handled || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
                return handled;
            }
        };
        languageScroll.setVerticalScrollBarEnabled(true);
        languageScroll.setFillViewport(false);
        languageScroll.setVerticalFadingEdgeEnabled(true);
        languageScroll.setFadingEdgeLength(dp(12));
        languageList = new LinearLayout(context);
        languageList.setOrientation(LinearLayout.VERTICAL);
        languageScroll.addView(languageList, new ScrollView.LayoutParams(-1, -2));
        outer.addView(autoRow, new LinearLayout.LayoutParams(-1, -2));
        outer.addView(languageExpand, new LinearLayout.LayoutParams(-1, -2));
        outer.addView(languageScroll, new LinearLayout.LayoutParams(-1, 0));
        OriGramSettingsCapsules.wrap(outer, getResourceProvider(),
                OriGramSettingsCapsules.heading(context, getResourceProvider(), LocaleController.getString(R.string.SpeechToTextLanguages)),
                autoRow, languageExpand, languageScroll);
        populateLanguageList();
        setLanguagesExpanded(languagesExpanded, false);
        return custom(ID_LANGUAGES_HEADER, outer, false);
    }

    private UItem toggle(int id, CharSequence title, CharSequence hint, boolean checked, int icon) {
        OriGramToggleButton button = toggles.get(id);
        if (button != null) {
            button.setChecked(checked);
            return toggleItems.get(id);
        }
        button = new OriGramToggleButton(getContext(), getResourceProvider(), label(title, hint));
        button.setTypeface(TextUtils.isEmpty(hint) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
        button.setMaxLines(8);
        button.setLabelIcon(icon);
        button.setChecked(checked);
        button.setOnClickListener(v -> performAction(id));
        UItem item = full(id, button);
        toggles.put(id, button);
        toggleItems.put(id, item);
        return item;
    }

    private UItem deleteAction(int id, CharSequence title) {
        OriGramActionButton button = new OriGramActionButton(getContext(), getResourceProvider(), OriGramActionButton.Kind.DESTRUCTIVE, title);
        button.setTypeface(AndroidUtilities.bold());
        button.setMaxLines(4);
        button.setOnClickListener(v -> performAction(id));
        return full(id, button);
    }

    private void bindOverlay(OriGramDropdown dropdown) {
        Runnable bind = () -> {
            if (dropdown.isAttachedToWindow() && fragmentView != null) dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
        };
        dropdown.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { dropdown.post(bind); }
            @Override public void onViewDetachedFromWindow(View v) { dropdown.setStandaloneOverlay(null); }
        });
        dropdown.post(bind);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(toggle(ID_LIVE_TEXT, LocaleController.getString(R.string.SpeechToTextLiveText),
                LocaleController.getString(R.string.SpeechToTextLiveTextInfo),
                org.telegram.ui.VoiceLive.VoiceLive.isEnabled(), R.drawable.speech_row_mic));
        if (autoRow != null) {
            autoRow.setChecked(DictationAsr.isAutoDetect());
            if (languagesItem == null) languagesItem = createLanguagesItem();
            items.add(languagesItem);
        }
        deleteShown = showDelete();
        if (deleteShown) items.add(deleteAction(ID_DELETE, LocaleController.getString(R.string.SpeechToTextDeleteModels)));
        final boolean beta = BuildVars.DEBUG_VERSION || BuildVars.isBetaApp();
        if (beta) items.add(deleteAction(ID_DELETE_TRANSCRIPTIONS, LocaleController.getString(R.string.SpeechToTextDeleteTranscriptions)));
        if (whereDropdown == null) {
        OriGramDropdown where = new OriGramDropdown(getContext(), getResourceProvider(),
                LocaleController.getString(R.string.SpeechToTextTranscriptionHeader),
                new String[]{LocaleController.getString(R.string.SpeechToTextTranscriptionOnDevice),
                        LocaleController.getString(R.string.SpeechToTextTranscriptionCloud) + " (Premium)"},
                i -> DictationAsr.isLocalTranscription(currentAccount) == (i == 0),
                i -> performAction(i == 0 ? ID_TRANSCRIBE_DEVICE : ID_TRANSCRIBE_CLOUD), false, null);
        where.setUniformSecondaryColor(true);
        bindOverlay(where);
        whereDropdown = where;
        whereItem = full(ID_TRANSCRIBE_DEVICE, where);
        }
        whereDropdown.refresh();
        items.add(whereItem);
        if (beta) {
            items.add(toggle(ID_SHOW_DETECTED, tr("Показывать определённые языки", "Show Detected Languages"),
                    null, DictationAsr.isShowDetected(), R.drawable.speech_row_captions));
        }
        items.add(toggle(ID_PARAGRAPHS, LocaleController.getString(R.string.SpeechToTextParagraphs),
                LocaleController.getString(R.string.SpeechToTextParagraphsInfo), DictationAsr.isParagraphs(), R.drawable.speech_row_captions));
        updateRows();
    }

    private void updateRows() {
        if (autoRow != null) autoRow.setChecked(DictationAsr.isAutoDetect());
        if (whereDropdown != null) whereDropdown.refresh();
        if (toggles.get(ID_LIVE_TEXT) != null) toggles.get(ID_LIVE_TEXT).setChecked(org.telegram.ui.VoiceLive.VoiceLive.isEnabled());
        if (toggles.get(ID_SHOW_DETECTED) != null) toggles.get(ID_SHOW_DETECTED).setChecked(DictationAsr.isShowDetected());
        if (toggles.get(ID_PARAGRAPHS) != null) toggles.get(ID_PARAGRAPHS).setChecked(DictationAsr.isParagraphs());
        for (Row row : languageRows) if (row != null) row.update();
        refreshLanguageSummary();
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        performAction(item.id);
    }

    private void performAction(int id) {
        switch (id) {
            case ID_TRANSCRIBE_DEVICE:
            case ID_TRANSCRIBE_CLOUD: {
                final boolean local = id == ID_TRANSCRIBE_DEVICE;
                if (!local && !UserConfig.getInstance(currentAccount).isPremium()) {
                    // [SPEECH-SETTINGS-WHERE] Premium only: the usual Premium toast, View opens the Premium sheet
                    final org.telegram.ui.Components.Bulletin bulletin = org.telegram.ui.Components.BulletinFactory.of(this).createSimpleBulletin(R.raw.star_premium_2,
                        AndroidUtilities.replaceTags(LocaleController.getString(R.string.SpeechToTextTranscriptionCloudPremium)),
                        LocaleController.getString(R.string.ViewAction), org.telegram.ui.Components.Bulletin.DURATION_LONG,
                        () -> showDialog(new org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet(this, org.telegram.ui.PremiumPreviewFragment.PREMIUM_FEATURE_VOICE_TO_TEXT, true)));
                    if (bulletin.getLayout() instanceof org.telegram.ui.Components.Bulletin.LottieLayout) {
                        ((org.telegram.ui.Components.Bulletin.LottieLayout) bulletin.getLayout()).textView.setMaxLines(5); // beside View the text is narrow: 3 lines cut it
                    }
                    bulletin.show();
                    return;
                }
                if (local == DictationAsr.isLocalTranscription(currentAccount)) return;
                DictationAsr.setLocalTranscription(currentAccount, local);
                // open transcriptions made the other way close; opening one again makes it the new way
                for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                    if (UserConfig.getInstance(a).isClientActivated()) {
                        NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.updateTranscriptionLock);
                    }
                }
                break;
            }
            case ID_LIVE_TEXT:
                org.telegram.ui.VoiceLive.VoiceLive.setEnabled(!org.telegram.ui.VoiceLive.VoiceLive.isEnabled());
                break;
            case ID_SHOW_DETECTED:
                DictationAsr.setShowDetected(!DictationAsr.isShowDetected());
                break;
            case ID_PARAGRAPHS:
                DictationAsr.setParagraphs(!DictationAsr.isParagraphs());
                break;
            case ID_DELETE:
                DictationAsr.deleteAll();
                break; // the row leaves with the models
            case ID_DELETE_TRANSCRIPTIONS:
                org.telegram.ui.Components.VideoPlayerCaptions.forgetHeard(); // and what was heard in videos
                for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                    if (!UserConfig.getInstance(a).isClientActivated()) continue;
                    final boolean current = a == currentAccount;
                    org.telegram.messenger.MessagesStorage.getInstance(a).deleteLocalVoiceTranscriptions(count -> {
                        if (current) {
                            org.telegram.ui.Components.BulletinFactory.of(this).createSimpleBulletin(R.raw.ic_delete, org.telegram.messenger.LocaleController.formatPluralString("SpeechToTextTranscriptionsDeleted", count)).show();
                        }
                    });
                }
                return;
            default:
                return;
        }
        updateRows();
        if (id == ID_DELETE && listView != null) listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    /** One language row in the bounded scrolling list; retains all model actions. */
    private final class Row extends FrameLayout {
        final String lang;
        final DictationAsr.Model model;
        final String[] variants;
        final LinearLayout card;
        final TextView name, status;
        final String languageTitle;
        String displayedTag;
        final OriGramToggleButton select;
        final OriGramActionButton action;
        final OriGramDropdown variant;
        boolean downloaded, modelDownloaded, downloading, updatable, updating, on;

        Row(Context context, String lang, String title) {
            super(context);
            this.lang = lang;
            model = DictationAsr.modelOf(lang);
            variants = model == null ? new String[0] : model.variants(lang);
            setPadding(dp(4), dp(3), dp(4), dp(3));
            card = new LinearLayout(context);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setMinimumHeight(dp(58));
            card.setPadding(dp(6), dp(4), dp(4), dp(4));
            addView(card, new FrameLayout.LayoutParams(-1, -2));
            LinearLayout labels = new LinearLayout(context);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1f);
            labelParams.rightMargin = dp(8);
            card.addView(labels, labelParams);
            LinearLayout actions = new LinearLayout(context);
            actions.setOrientation(LinearLayout.VERTICAL);
            name = new TextView(context);
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            name.setTextSize(15);
            name.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
            name.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            name.setTypeface(AndroidUtilities.bold());
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            languageTitle = title;
            ThemeBind.textColor(name, Theme.key_windowBackgroundWhiteBlackText);
            labels.addView(name, new LinearLayout.LayoutParams(-1, -2));
            if (variants.length > 1) {
                String[] variantLabels = new String[variants.length];
                for (int i = 0; i < variantLabels.length; i++) variantLabels[i] = DictationController.variantFullName(variants[i]);
                variant = new OriGramDropdown(context, getResourceProvider(), title, variantLabels,
                        i -> variants[i].equals(DictationAsr.variant(model, lang)), i -> {
                            DictationAsr.setVariant(lang, variants[i]);
                            update();
                        }, false, null);
                variant.setTileValueOnly();
                variant.setUniformSecondaryColor(true);
                variant.setMenuMaxHeightDp(300);
                labels.addView(variant, new LinearLayout.LayoutParams(-1, dp(32)));
                bindOverlay(variant);
            } else {
                variant = null;
            }
            status = new TextView(context);
            status.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            status.setTextSize(13);
            status.setMaxLines(2);
            status.setEllipsize(TextUtils.TruncateAt.END);
            ThemeBind.textColor(status, Theme.key_windowBackgroundWhiteGrayText);
            labels.addView(status, new LinearLayout.LayoutParams(-1, -2));

            select = new OriGramToggleButton(context, getResourceProvider(), "");
            select.setTextSize(13);
            select.setMaxLines(2);
            select.setPadding(dp(3), dp(3), dp(3), dp(3));
            select.setMinHeight(dp(48));
            select.setOnClickListener(v -> {
                if (!downloaded) return;
                if (DictationAsr.isAutoDetect()) DictationAsr.selectLanguage(lang);
                else DictationAsr.setLanguageEnabled(lang, !DictationAsr.isLanguageEnabled(lang));
                updateRows();
            });
            actions.addView(select, new LinearLayout.LayoutParams(-1, -2));
            action = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, "");
            action.setTextSize(13);
            action.setTypeface(AndroidUtilities.bold());
            action.setMaxLines(2);
            action.setPadding(dp(3), dp(3), dp(3), dp(3));
            action.setMinHeight(dp(48));
            action.setOnClickListener(v -> {
                if (model == null || downloading) return;
                if (!downloaded) {
                    if (modelDownloaded) {
                        DictationAsr.markLanguageDownloaded(lang);
                        if (DictationAsr.isAutoDetect()) DictationAsr.selectLanguage(lang);
                        else DictationAsr.setLanguageEnabled(lang, true);
                    } else DictationAsr.download(model, lang);
                } else if (updatable) {
                    updating = true;
                    DictationAsr.update(DictationAsr.updatableModel(lang));
                }
                updateRows();
            });
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, -2);
            actions.addView(action, actionParams);
            card.addView(actions, new LinearLayout.LayoutParams(dp(108), -2));
            update();
        }

        void update() {
            boolean wasDownloading = downloading;
            modelDownloaded = DictationAsr.isLanguageDownloaded(lang);
            downloaded = DictationAsr.isLanguageUserDownloaded(lang);
            on = downloaded && !DictationAsr.isAutoDetect() && DictationAsr.isLanguageEnabled(lang);
            boolean loading = model != null && (updating ? DictationAsr.isLanguageDownloading(lang) : DictationAsr.isLanguageUserDownloading(lang));
            if (!loading) updating = false;
            downloading = loading && (!downloaded || updating);
            updatable = downloaded && !downloading && DictationAsr.updatableModel(lang) != null;
            float progress = model == null ? 0 : (updating ? DictationAsr.languageProgress(lang) : DictationAsr.userLanguageProgress(lang));

            if (variant != null) variant.refresh();
            String tag = variant == null ? lang : DictationAsr.variant(model, lang);
            if (!TextUtils.equals(displayedTag, tag) || TextUtils.isEmpty(name.getText())) {
                displayedTag = tag;
                String flag = DictationController.languageFlag(tag);
                name.setText(TextUtils.isEmpty(flag) ? languageTitle : flag + " " + languageTitle);
            }
            // The row expands only if both selection and update are available.
            LinearLayout.LayoutParams actionParams = (LinearLayout.LayoutParams) action.getLayoutParams();
            int gap = updatable ? dp(4) : 0;
            if (actionParams.topMargin != gap) {
                actionParams.topMargin = gap;
                action.setLayoutParams(actionParams);
            }
            status.setText(downloading ? tr("Загрузка…", "Downloading…") :
                    modelDownloaded || downloaded ? LocaleController.getString(R.string.SpeechToTextLangDownloaded) :
                    model != null && model.bytes > 0 ? model.size() : "");
            select.setVisibility(downloaded && !downloading ? View.VISIBLE : View.GONE);
            select.setText(on ? tr("Выбран", "Selected") : LocaleController.getString(R.string.SpeechToTextSelect));
            select.setChecked(on);
            select.setEnabled(!downloading);
            action.setVisibility(!downloaded || updatable || downloading ? View.VISIBLE : View.GONE);
            action.setText(downloading ? Math.round(progress * 100) + "%" :
                    LocaleController.getString(downloaded ? R.string.SpeechToTextUpdate : modelDownloaded ? R.string.SpeechToTextSelect : R.string.SpeechToTextDownload));
            action.setEnabled(model != null && !downloading);
            action.setAlpha(downloading ? .65f : 1f);
            if (wasDownloading && !downloading && downloaded && isAttachedToWindow() && AndroidUtilities.isAccessibilityTouchExplorationEnabled()) {
                announceForAccessibility(LocaleController.formatString(R.string.SpeechToTextAccDownloaded, name.getText()));
            }
        }
    }
}
