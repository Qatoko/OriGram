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
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import androidx.recyclerview.widget.GridLayoutManager;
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
    private static final int ID_COMPACT = 12; // [SPEECH-SETTINGS-LAYOUT]
    public static final int ID_TRANSCRIBE_DEVICE = 10, ID_TRANSCRIBE_CLOUD = 11; // [SPEECH-SETTINGS-WHERE]
    private static final int ID_LANGUAGE = 100; // + the row in DictationAsr.languages()

    private OriGramToggleButton autoRow;
    private UItem autoItem, whereItem;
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
        autoItem = whereItem = null;
        whereDropdown = null;
        toggles.clear();
        toggleItems.clear();
        createLanguageRows(context);
        fragmentView = super.createView(context);
        ThemeBind.backgroundColor(fragmentView, Theme.key_windowBackgroundGray);
        GridLayoutManager grid = new GridLayoutManager(context, 3);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                UItem item = listView.adapter.getItem(position);
                return item != null && item.spanCount == 1 ? 1 : 3;
            }
        });
        listView.layoutManager = grid;
        listView.setLayoutManager(grid);
        listView.setSectionsDrawBackground(false);
        OriGramSettingsCapsules.installGridSection(listView, getResourceProvider(), position -> {
            UItem item = listView.adapter.getItem(position);
            return item != null && (item.id == ID_LANGUAGES_HEADER || item.id == ID_AUTO
                    || item.spanCount == 1);
        }, dp(12), dp(2));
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
        final int itemId = highlightItemId == ID_TRANSCRIBE_CLOUD || highlightItemId == ID_TRANSCRIPTION_HEADER ? ID_TRANSCRIBE_DEVICE : highlightItemId;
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
        final int itemId = ID_LANGUAGE + match;
        final int pos = listView.findPositionByItemId(itemId);
        if (pos < 0) return;
        highlightLanguage = null;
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

    /** Delete All Languages: only with something to delete. */
    private static boolean showDelete() {
        return DictationAsr.anyDownloaded();
    }

    private boolean deleteShown;

    private void createLanguageRows(Context context) {
        rowLanguages = DictationAsr.languages();
        languageRows = new Row[rowLanguages.length];
        for (int i = 0; i < rowLanguages.length; i++) {
            String lang = rowLanguages[i];
            String name = DictationController.languageName(lang);
            languageRows[i] = new Row(context, lang, name == null ? lang : name);
        }
    }

    private void onModelsChanged() {
        if (!java.util.Arrays.equals(rowLanguages, DictationAsr.languages()) && getContext() != null && listView != null) {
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
        int side = dp(id == ID_AUTO ? OriGramSettingsCapsules.ROW_SIDE_DP : OriGramSettingsCapsules.SECTION_SIDE_DP + OriGramSettingsCapsules.ROW_SIDE_DP);
        row.setPadding(side, dp(4), side, dp(4));
        row.addView(control, new FrameLayout.LayoutParams(-1, -2));
        return custom(id, row, false);
    }

    private UItem heading(int id, CharSequence title) {
        TextView heading = OriGramSettingsCapsules.heading(getContext(), getResourceProvider(), title);
        heading.setPadding(dp(8), dp(12), dp(8), dp(6));
        heading.setTypeface(AndroidUtilities.bold());
        return custom(id, heading, false);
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
        items.add(heading(ID_LANGUAGES_HEADER, LocaleController.getString(R.string.SpeechToTextLanguages)));
        if (autoRow != null) {
            autoRow.setChecked(DictationAsr.isAutoDetect());
            if (autoItem == null) autoItem = full(ID_AUTO, autoRow);
            items.add(autoItem);
        }
        for (int i = 0; i < languageRows.length; i++) {
            if (languageRows[i] != null) items.add(custom(ID_LANGUAGE + i, languageRows[i], true));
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

    /** A compact language card: model state, explicit download/update and independent variant selector. */
    private final class Row extends FrameLayout {
        final String lang;
        final DictationAsr.Model model;
        final String[] variants;
        final LinearLayout card;
        final TextView name, status;
        final OriGramToggleButton select;
        final OriGramActionButton action;
        final OriGramDropdown variant;
        boolean downloaded, modelDownloaded, downloading, updatable, updating, on;

        Row(Context context, String lang, String title) {
            super(context);
            this.lang = lang;
            model = DictationAsr.modelOf(lang);
            variants = model == null ? new String[0] : model.variants(lang);
            setPadding(dp(4), dp(4), dp(4), dp(4));
            card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(5), dp(5), dp(5), dp(5));
            addView(card, new FrameLayout.LayoutParams(-1, dp(108)));
            name = new TextView(context);
            name.setGravity(Gravity.CENTER);
            name.setTextSize(13);
            name.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
            name.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            name.setTypeface(AndroidUtilities.bold());
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setText(title);
            ThemeBind.textColor(name, Theme.key_windowBackgroundWhiteBlackText);
            card.addView(name, new LinearLayout.LayoutParams(-1, 0, 1));
            if (variants.length > 1) {
                String[] labels = new String[variants.length];
                for (int i = 0; i < labels.length; i++) labels[i] = DictationController.variantFullName(variants[i]);
                variant = new OriGramDropdown(context, getResourceProvider(), title, labels,
                        i -> variants[i].equals(DictationAsr.variant(model, lang)), i -> {
                            DictationAsr.setVariant(lang, variants[i]);
                            update();
                        }, false, null);
                variant.setTileValueOnly();
                variant.setUniformSecondaryColor(true);
                variant.setMenuMaxHeightDp(300);
                card.addView(variant, new LinearLayout.LayoutParams(-1, dp(28)));
                bindOverlay(variant);
            } else {
                variant = null;
            }
            status = new TextView(context);
            status.setGravity(Gravity.CENTER);
            status.setTextSize(11);
            status.setMaxLines(2);
            status.setEllipsize(TextUtils.TruncateAt.END);
            ThemeBind.textColor(status, Theme.key_windowBackgroundWhiteGrayText);
            card.addView(status, new LinearLayout.LayoutParams(-1, dp(17)));

            select = new OriGramToggleButton(context, getResourceProvider(), "");
            select.setTextSize(11);
            select.setMaxLines(2);
            select.setPadding(dp(3), dp(3), dp(3), dp(3));
            select.setMinHeight(0);
            select.setOnClickListener(v -> {
                if (!downloaded) return;
                if (DictationAsr.isAutoDetect()) DictationAsr.selectLanguage(lang);
                else DictationAsr.setLanguageEnabled(lang, !DictationAsr.isLanguageEnabled(lang));
                updateRows();
            });
            card.addView(select, new LinearLayout.LayoutParams(-1, dp(30)));
            action = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, "");
            action.setTextSize(11);
            action.setTypeface(AndroidUtilities.bold());
            action.setMaxLines(2);
            action.setPadding(dp(3), dp(3), dp(3), dp(3));
            action.setMinHeight(0);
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
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, dp(30));
            actionParams.topMargin = dp(3);
            card.addView(action, actionParams);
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

            GradientDrawable surface = new GradientDrawable();
            surface.setCornerRadius(dp(16));
            surface.setColor(androidx.core.graphics.ColorUtils.blendARGB(
                    Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()),
                    Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider()), .55f));
            card.setBackground(surface);
            if (variant != null) variant.refresh();
            // Keep the normal grid compact; reserve an extra row only for installed models with an update.
            int height = dp(updatable ? 150 : 120);
            if (card.getLayoutParams().height != height) {
                card.getLayoutParams().height = height;
                card.requestLayout();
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
