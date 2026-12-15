package org.telegram.ui;

import android.content.Context;
import android.os.Build;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.text.InputType;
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
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramTranslationEngine;
import org.telegram.ui.Components.OriGramTranslationLanguages;
import org.telegram.ui.Components.TranslateAlert2;

/** Sends only a fixed public sample through the selected real translation engine. */
public final class OriGramTranslationSettingsActivity extends BaseFragment {
    private LinearLayout content;
    private FrameLayout previewHost;
    private TextSettingsCell providerCell, languageCell, positionCell, sourceCell, displayCell, credentialsCell, inputLanguageCell;
    private TextInfoPrivacyCell previewInfo;
    private TextCheckCell externalChatCell;
    private int sourceIndex, generation;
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
        return OriGramTranslationEngine.name(provider);
    }

    private void cancelPending() {
        generation++;
        if (timeout != null) AndroidUtilities.cancelRunOnUIThread(timeout);
        timeout = null;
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
        final String target = TranslateAlert2.getToLanguage();
        // Keep the sample when possible; use a different original only if necessary.
        if (!OriGramTranslationLanguages.supports(provider, SOURCE_CODES[sourceIndex])
                || OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[sourceIndex], target)) {
            for (int i = 0; i < SOURCE_CODES.length; i++) {
                if (OriGramTranslationLanguages.supports(provider, SOURCE_CODES[i])
                        && !OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[i], target)) {
                    sourceIndex = i;
                    break;
                }
            }
        }
        final String from = SOURCE_CODES[sourceIndex];
        final String text = SOURCE_TEXTS[sourceIndex];
        final String engine = engineName(provider);
        result = null;
        failed = false;
        if (!OriGramTranslationLanguages.supports(provider, target)) {
            status = engine + " · " + tr("Язык перевода не поддерживается. Выберите другой язык.", "Target language is not supported. Choose another language.");
            renderPreview();
            return;
        }
        if (OriGramTranslationLanguages.sameLanguage(provider, from, target)) {
            status = tr("Выберите другой язык оригинала или перевода", "Choose a different source or target language");
            renderPreview();
            return;
        }
        status = engine + " · " + tr("Переводим…", "Translating…");
        renderPreview();
        timeout = () -> finishPreview(id, null, engine);
        AndroidUtilities.runOnUIThread(timeout, 20000);
        if (!OriGramTranslationEngine.configured(provider)) {
            finishPreview(id, null, engine);
            status = engine + " · " + tr("Нужен API-ключ", "API key required");
            failed = false;
            renderPreview();
            return;
        }
        signal = new CancellationSignal();
        OriGramTranslationEngine.translate(currentAccount, provider, text, from, target, signal,
                value -> finishPreview(id, value, engine));
    }

    private int[] providerIds() {
        if (Build.VERSION.SDK_INT >= 31) return new int[]{SharedConfig.TRANSLATE_TELEGRAM, SharedConfig.TRANSLATE_GOOGLE, SharedConfig.TRANSLATE_YANDEX, SharedConfig.TRANSLATE_MICROSOFT, SharedConfig.TRANSLATE_DEEPL, SharedConfig.TRANSLATE_ANDROID};
        return new int[]{SharedConfig.TRANSLATE_TELEGRAM, SharedConfig.TRANSLATE_GOOGLE, SharedConfig.TRANSLATE_YANDEX, SharedConfig.TRANSLATE_MICROSOFT, SharedConfig.TRANSLATE_DEEPL};
    }

    private String[] positionLabels() {
        return new String[]{og("translation_below"), og("translation_above"), og("translation_replace")};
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
        providerCell = row(context, this::chooseProvider);
        credentialsCell = row(context, this::chooseCredentials);
        languageCell = row(context, this::chooseLanguage);
        inputLanguageCell = row(context, this::chooseInputLanguage);
        displayCell = row(context, this::chooseDisplay);
        positionCell = row(context, this::choosePosition);
        TextCheckCell fallback = new TextCheckCell(context, 16, false, resourceProvider);
        fallback.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        SharedConfig.MessageOption option = SharedConfig.MessageOption.GOOGLE_FALLBACK;
        fallback.setTextAndValueAndCheck(og("google_fallback"), og("google_fallback_info"), option.enabled(), true, false);
        fallback.setOnClickListener(v -> {
            option.set(!option.enabled());
            fallback.setChecked(option.enabled());

        });
        content.addView(fallback, LayoutHelper.createLinear(-1, -2));
        externalChatCell = new TextCheckCell(context, 16, false, resourceProvider);
        externalChatCell.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        externalChatCell.setOnClickListener(v -> {
            if (SharedConfig.translationExternalChat()) {
                setExternalChat(false);
                return;
            }
            AlertDialog.Builder confirm = new AlertDialog.Builder(getParentActivity(), resourceProvider);
            confirm.setTitle(tr("Перевод чатов", "Chat translation"));
            confirm.setMessage(tr("При включении перевода чата обычные сообщения, в том числе с поддерживаемым форматированием, будут автоматически передаваться выбранному поставщику. Это может расходовать лимит API. Защищённые сообщения не отправляются.",
                    "When chat translation is enabled, ordinary messages, including supported formatting, will automatically be sent to the selected provider. API quotas may apply. Protected messages are not sent."));
            confirm.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
            confirm.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> setExternalChat(true));
            showDialog(confirm.create());
        });
        content.addView(externalChatCell, LayoutHelper.createLinear(-1, -2));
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
        sourceCell.setTextAndValue(tr("Язык примера", "Sample language"), sourceLabels()[sourceIndex], true);
        int provider = SharedConfig.translationProvider();
        externalChatCell.setVisibility(provider == SharedConfig.TRANSLATE_TELEGRAM ? View.GONE : View.VISIBLE);
        externalChatCell.setTextAndValueAndCheck(tr("Перевод чатов", "Chat translation"),
                tr("Использовать выбранный движок для обычных сообщений", "Use the selected engine for ordinary messages"),
                SharedConfig.translationExternalChat(), true, false);
        providerCell.setTextAndValue(og("translator"), engineName(provider), true);
        credentialsCell.setVisibility(OriGramTranslationEngine.requiresKey(provider) ? View.VISIBLE : View.GONE);
        credentialsCell.setTextAndValue(tr("Настройка API", "API setup"), OriGramTranslationEngine.configured(provider)
                ? tr("Ключ сохранён", "Key saved") : tr("Нужен ключ", "Key required"), true);
        String target = TranslateAlert2.getToLanguage();
        String targetLabel = OriGramTranslationLanguages.displayName(target);
        if (!OriGramTranslationLanguages.supports(provider, target)) {
            targetLabel += " · " + tr("Не поддерживается", "Unsupported");
        } else if (provider == SharedConfig.TRANSLATE_ANDROID) {
            targetLabel += " · " + tr("Зависит от устройства", "Device dependent");
        }
        languageCell.setTextAndValue(LocaleController.getString(R.string.TranslateTo), targetLabel, true);
        String input = SharedConfig.translationInputLanguage();
        String inputLabel = OriGramTranslationLanguages.displayName(input);
        if (!OriGramTranslationLanguages.supports(provider, input)) inputLabel += " · " + tr("Не поддерживается", "Unsupported");
        inputLanguageCell.setTextAndValue(tr("Язык перед отправкой", "Translate before sending"), inputLabel, true);
        displayCell.setTextAndValue(tr("Способ отображения", "Display mode"), SharedConfig.translationInline()
                ? tr("В сообщении", "In message") : tr("В отдельном окне", "Separate window"), true);
        positionCell.setTextAndValue(og("translation_position"), positionLabels()[SharedConfig.translationPosition()], true);
        positionCell.setVisibility(SharedConfig.translationInline() ? View.VISIBLE : View.GONE);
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
        ArrayList<Integer> available = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        int provider = SharedConfig.translationProvider();
        String target = TranslateAlert2.getToLanguage();
        String[] allLabels = sourceLabels();
        for (int i = 0; i < SOURCE_CODES.length; i++) {
            if (OriGramTranslationLanguages.supports(provider, SOURCE_CODES[i])
                    && !OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[i], target)) {
                available.add(i);
                labels.add(allLabels[i]);
            }
        }
        builder.setItems(labels.toArray(new String[0]), (dialog, index) -> {
            if (sourceIndex == available.get(index)) return;
            sourceIndex = available.get(index);
            requestPreview();
        });
        showDialog(builder.create());
    }

    private void chooseProvider() {
        if (getParentActivity() == null) return;
        int[] ids = providerIds();
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) names[i] = engineName(ids[i]);
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(og("translator"));
        builder.setItems(names, (dialog, index) -> {
            int provider = ids[index];
            if (provider == SharedConfig.translationProvider()) return;
            if (OriGramTranslationEngine.external(provider)) {
                AlertDialog.Builder confirm = new AlertDialog.Builder(getParentActivity(), resourceProvider);
                confirm.setTitle(engineName(provider));
                confirm.setMessage(tr("При переводе выбранный текст передаётся этому поставщику. Защищённые сообщения не отправляются сторонним движкам. Для Yandex, Microsoft и DeepL нужен свой API-ключ; могут действовать платные лимиты.",
                        "When translating, selected text is sent to this provider. Protected messages are not sent to external engines. Yandex, Microsoft and DeepL require your own API key; charges may apply."));
                confirm.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                confirm.setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> selectProvider(provider));
                showDialog(confirm.create());
            } else selectProvider(provider);
        });
        showDialog(builder.create());
    }

    private void notifyChatTranslationChanged() {
        for (int account = 0; account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (org.telegram.messenger.UserConfig.getInstance(account).isClientActivated()) {
                org.telegram.messenger.MessagesController.getInstance(account).getTranslateController().oriGramTranslationSettingsChanged();
            }
        }
    }

    private void setExternalChat(boolean value) {
        SharedConfig.setTranslationExternalChat(value);
        externalChatCell.setChecked(value);
        notifyChatTranslationChanged();
    }

    private void selectProvider(int provider) {
        // Require a separate opt-in for automatic transmission after switching services.
        SharedConfig.setTranslationExternalChat(false);
        SharedConfig.setTranslationOption(true, provider);
        notifyChatTranslationChanged();
        requestPreview();
        if (OriGramTranslationEngine.requiresKey(provider) && !OriGramTranslationEngine.configured(provider)) chooseCredentials();
    }

    private void chooseCredentials() {
        if (getParentActivity() == null) return;
        int provider = SharedConfig.translationProvider();
        if (!OriGramTranslationEngine.requiresKey(provider)) return;
        LinearLayout form = new LinearLayout(getParentActivity());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), 0);
        EditText key = new EditText(getParentActivity());
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("API key");
        key.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        form.addView(key, LayoutHelper.createLinear(-1, -2));
        EditText extra = new EditText(getParentActivity());
        extra.setSingleLine(true);
        extra.setHint(provider == SharedConfig.TRANSLATE_YANDEX ? "Folder ID" : "Azure region");
        extra.setText(OriGramTranslationEngine.extra(provider));
        extra.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        if (provider != SharedConfig.TRANSLATE_DEEPL) form.addView(extra, LayoutHelper.createLinear(-1, -2));
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(engineName(provider));
        builder.setMessage(tr("Ключ хранится на устройстве в зашифрованном виде. Введите новый ключ или удалите сохранённый.", "The key is encrypted on this device. Enter a new key or remove the saved key."));
        builder.setView(form);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setNeutralButton(tr("Удалить ключ", "Remove key"), (dialog, which) -> {
            OriGramTranslationEngine.saveCredentials(provider, "", "");
            requestPreview();
        });
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            String secret = key.getText().toString().trim();
            if (secret.isEmpty()) return;
            if (OriGramTranslationEngine.saveCredentials(provider, secret, provider == SharedConfig.TRANSLATE_DEEPL ? "" : extra.getText().toString())) requestPreview();
            else {
                status = tr("Не удалось сохранить API-ключ", "Could not save API key");
                renderPreview();
            }
        });
        AlertDialog alert = builder.create();
        showDialog(alert);
        if (alert.getWindow() != null) alert.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void chooseDisplay() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(tr("Способ отображения", "Display mode"));
        builder.setItems(new String[]{tr("В отдельном окне", "Separate window"), tr("В сообщении", "In message")}, (dialog, index) -> {
            SharedConfig.setTranslationInline(index == 1);
            renderPreview();
        });
        showDialog(builder.create());
    }

    private void choosePosition() {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(og("translation_position"));
        builder.setItems(positionLabels(), (dialog, index) -> {
            SharedConfig.setTranslationOption(false, index);
            renderPreview();
        });
        showDialog(builder.create());
    }

    private void chooseInputLanguage() {
        if (getParentActivity() == null) return;
        int provider = SharedConfig.translationProvider();
        ArrayList<TranslateController.Language> languages = OriGramTranslationLanguages.languages(provider);
        String[] names = new String[languages.size()];
        for (int i = 0; i < names.length; i++) names[i] = languages.get(i).displayName;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(tr("Язык перед отправкой", "Translate before sending"));
        builder.setItems(names, (dialog, index) -> {
            SharedConfig.setTranslationInputLanguage(languages.get(index).code);
            renderPreview();
        });
        showDialog(builder.create());
    }

    private void chooseLanguage() {
        if (getParentActivity() == null) return;
        int provider = SharedConfig.translationProvider();
        ArrayList<TranslateController.Language> languages = OriGramTranslationLanguages.languages(provider);
        boolean followAppSupported = OriGramTranslationLanguages.supports(provider, LocaleController.getInstance().getCurrentLocale().getLanguage());
        int offset = followAppSupported ? 1 : 0;
        String[] names = new String[languages.size() + offset];
        if (followAppSupported) names[0] = tr("Как в приложении", "Follow app language");
        for (int i = 0; i < languages.size(); i++) names[i + offset] = languages.get(i).displayName;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(LocaleController.getString(R.string.TranslateTo));
        builder.setItems(names, (dialog, index) -> {
            if (offset == 1 && index == 0) TranslateAlert2.resetToLanguage();
            else TranslateAlert2.setToLanguage(languages.get(index - offset).code);
            notifyChatTranslationChanged();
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
