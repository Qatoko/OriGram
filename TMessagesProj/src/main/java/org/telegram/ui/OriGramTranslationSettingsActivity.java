package org.telegram.ui;

import android.content.Context;
import android.os.Build;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.Locale;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TranslateController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramInlineTranslation;
import org.telegram.ui.Components.TranslateAlert2;

/** Sends only a fixed public sample through the selected real translation engine. */
public final class OriGramTranslationSettingsActivity extends BaseFragment {
    private LinearLayout content;
    private FrameLayout previewHost;
    private TextSettingsCell providerCell, languageCell, positionCell, sourceCell;
    private TextInfoPrivacyCell previewInfo;
    private int sourceIndex, generation, requestId;
    private CancellationSignal signal;
    private Runnable timeout;
    private String result, status;
    private boolean failed;
    private static final String[] SOURCE_CODES = {"eo", "en", "ja"};
    private static final String[] SOURCE_TEXTS = {"mi amas vin en ĉiuj disponeblaj lingvoj", "i love you in every available language", "利用できるすべての言語で君を愛してる"};

    private static String og(String key) { return OriGramSettingsStrings.ogText(key); }

    private boolean russian() { return "ru".equals(OriGramSettingsStrings.language()); }

    private String tr(String ru, String en) { return russian() ? ru : en; }

    private String[] sourceLabels() {
        return new String[]{tr("Эсперанто", "Esperanto"), tr("Английский", "English"), tr("Японский", "Japanese")};
    }

    private String engineName(int provider) {
        return provider == SharedConfig.TRANSLATE_ANDROID ? "Android" : "Telegram";
    }

    private void cancelPending() {
        generation++;
        if (timeout != null) AndroidUtilities.cancelRunOnUIThread(timeout);
        timeout = null;
        if (requestId != 0) ConnectionsManager.getInstance(currentAccount).cancelRequest(requestId, true);
        requestId = 0;
        if (signal != null) signal.cancel();
        signal = null;
    }

    private void finishPreview(int id, String value, String engine) {
        if (id != generation || previewHost == null) return;
        cancelPending();
        result = TextUtils.isEmpty(value) || value.length() > 16384 ? null : value;
        failed = result == null;
        status = engine + " · " + (failed
                ? tr("Перевод недоступен. Нажмите для повтора.", "Translation unavailable. Tap to retry.")
                : tr("Результат переводчика", "Translator result"));
        renderPreview();
    }

    private void requestPreview() {
        cancelPending();
        int id = generation;
        final int provider = SharedConfig.translationProvider();
        final String from = SOURCE_CODES[sourceIndex];
        final String text = SOURCE_TEXTS[sourceIndex];
        final String target = TranslateController.normalizeLanguage(TranslateAlert2.getToLanguage());
        final String engine = engineName(provider);
        result = null;
        failed = false;
        if (TextUtils.isEmpty(target) || from.equalsIgnoreCase(target)) {
            status = tr("Выберите другой язык оригинала или перевода", "Choose a different source or target language");
            renderPreview();
            return;
        }
        status = engine + " · " + tr("Переводим…", "Translating…");
        renderPreview();
        timeout = () -> finishPreview(id, null, engine);
        AndroidUtilities.runOnUIThread(timeout, 20000);
        if (provider == SharedConfig.TRANSLATE_ANDROID) {
            signal = new CancellationSignal();
            OriGramInlineTranslation.translateSampleWithAndroid(text, from, target, signal,
                    value -> AndroidUtilities.runOnUIThread(() -> finishPreview(id, value, engine)));
            return;
        }
        TLRPC.TL_messages_translateText req = new TLRPC.TL_messages_translateText();
        req.flags = 2;
        TLRPC.TL_textWithEntities sample = new TLRPC.TL_textWithEntities();
        sample.text = text;
        req.text.add(sample);
        req.to_lang = target;
        requestId = ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> {
            AndroidUtilities.runOnUIThread(() -> {
                if (id != generation) return;
                requestId = 0;
                if (response instanceof TLRPC.TL_messages_translateResult) {
                    var items = ((TLRPC.TL_messages_translateResult) response).result;
                    if (!items.isEmpty() && items.get(0) != null && !TextUtils.isEmpty(items.get(0).text)) {
                        finishPreview(id, items.get(0).text, engine);
                        return;
                    }
                }
                // Mirror the native sheet's explicitly enabled fallback. Never pass it off as Telegram.
                if (provider == SharedConfig.TRANSLATE_SHEET && error != null
                        && "TRANSLATIONS_DISABLED_ALT".equalsIgnoreCase(error.text)
                        && SharedConfig.MessageOption.GOOGLE_FALLBACK.enabled()) {
                    status = "Google · " + tr("Переводим…", "Translating…");
                    previewInfo.setText(status);
                    String googleTarget = "nb".equals(target) ? "no" : target;
                    TranslateAlert2.alternativeTranslate(text, from, googleTarget,
                            (value, rateLimit) -> AndroidUtilities.runOnUIThread(() -> finishPreview(id, value, "Google")));
                } else {
                    finishPreview(id, null, engine);
                }
            });
        });
    }

    private String[] labels(boolean provider) {
        if (!provider) return new String[]{og("translation_below"), og("translation_above"), og("translation_replace")};
        if (Build.VERSION.SDK_INT < 31) return new String[]{og("translator_sheet"), og("telegram_inline")};
        return new String[]{og("translator_sheet"), og("telegram_inline"), og("translator_android")};
    }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(og("translation_tools"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));
        fragmentView = scroll;
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        previewHost = new FrameLayout(context);
        content.addView(previewHost, LayoutHelper.createLinear(-1, -2, 12, 8, 12, 0));
        previewInfo = new TextInfoPrivacyCell(context);
        previewInfo.setOnClickListener(v -> { if (failed) requestPreview(); });
        content.addView(previewInfo, LayoutHelper.createLinear(-1, -2));
        sourceCell = row(context, this::chooseSource);
        providerCell = row(context, () -> chooseMode(true));
        languageCell = row(context, this::chooseLanguage);
        positionCell = row(context, () -> chooseMode(false));
        TextCheckCell fallback = new TextCheckCell(context, 16, false, resourceProvider);
        fallback.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        SharedConfig.MessageOption option = SharedConfig.MessageOption.GOOGLE_FALLBACK;
        fallback.setTextAndValueAndCheck(og("google_fallback"), og("google_fallback_info"), option.enabled(), true, false);
        fallback.setOnClickListener(v -> {
            option.set(!option.enabled());
            fallback.setChecked(option.enabled());
            if (SharedConfig.translationProvider() == SharedConfig.TRANSLATE_SHEET) requestPreview();
        });
        content.addView(fallback, LayoutHelper.createLinear(-1, -2));
        if ("eo".equalsIgnoreCase(TranslateAlert2.getToLanguage())) sourceIndex = 1;
        requestPreview();
        return scroll;
    }

    private TextSettingsCell row(Context context, Runnable action) {
        TextSettingsCell cell = new TextSettingsCell(context, 16, resourceProvider);
        cell.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        cell.setOnClickListener(v -> action.run());
        content.addView(cell, LayoutHelper.createLinear(-1, -2));
        return cell;
    }

    private void renderPreview() {
        if (previewHost == null) return;
        String[] providers = labels(true);
        sourceCell.setTextAndValue(tr("Язык примера", "Sample language"), sourceLabels()[sourceIndex], true);
        providerCell.setTextAndValue(og("translator"), providers[Math.min(providers.length - 1, SharedConfig.translationProvider())], true);
        String target = TranslateAlert2.getToLanguage();
        languageCell.setTextAndValue(LocaleController.getString(R.string.TranslateTo), TranslateAlert2.languageNameCapital(target), true);
        positionCell.setTextAndValue(og("translation_position"), labels(false)[SharedConfig.translationPosition()], true);
        previewHost.removeAllViews();
        ThemePreviewMessagesCell preview = new ThemePreviewMessagesCell(previewHost.getContext(), parentLayout,
                ThemePreviewMessagesCell.TYPE_ORIGRAM_TRANSLATION, 0, resourceProvider, SOURCE_TEXTS[sourceIndex]) {
            @Override protected boolean isPassiveAppearancePreview() { return true; }
        };
        if (result != null) {
            for (org.telegram.ui.Cells.ChatMessageCell cell : preview.getCells()) {
                if (cell != null && cell.getMessageObject() != null) {
                    cell.getMessageObject().setInlineTranslation(result);
                    cell.forceResetMessageObject();
                    cell.requestLayout();
                }
            }
        }
        previewHost.addView(preview, LayoutHelper.createFrame(-1, -2));
        previewInfo.setText(status);
        previewInfo.setClickable(failed);
    }

    private void chooseSource() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(tr("Язык примера", "Sample language"));
        builder.setItems(sourceLabels(), (dialog, index) -> {
            if (sourceIndex == index) return;
            sourceIndex = index;
            requestPreview();
        });
        showDialog(builder.create());
    }

    private void chooseMode(boolean provider) {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(og(provider ? "translator" : "translation_position"));
        builder.setItems(labels(provider), (dialog, index) -> {
            SharedConfig.setTranslationOption(provider, index);
            if (provider) requestPreview();
            else renderPreview();
        });
        showDialog(builder.create());
    }

    private void chooseLanguage() {
        if (getParentActivity() == null) return;
        ArrayList<TranslateController.Language> languages = TranslateController.getLanguages();
        String[] names = new String[languages.size()];
        for (int i = 0; i < names.length; i++) names[i] = languages.get(i).displayName;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(LocaleController.getString(R.string.TranslateTo));
        builder.setItems(names, (dialog, index) -> {
            TranslateAlert2.setToLanguage(languages.get(index).code);
            requestPreview();
        });
        showDialog(builder.create());
    }

    @Override public void onFragmentDestroy() {
        cancelPending();
        previewHost = null;
        super.onFragmentDestroy();
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (fragmentView != null) fragmentView.setPadding(left, 0, right, bottom + AndroidUtilities.dp(8));
    }
}
