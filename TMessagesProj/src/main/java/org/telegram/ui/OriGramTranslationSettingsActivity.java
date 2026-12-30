package org.telegram.ui;

import android.content.Context;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.view.View;
import android.view.Gravity;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.style.RelativeSizeSpan;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramPreviewTransition;
import org.telegram.ui.Components.OriGramPreviewBackground;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.RecyclerListView;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.ViewGroup;
import android.app.Activity;
import android.app.Dialog;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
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
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramTranslationEngine;
import org.telegram.ui.Components.OriGramTranslationLanguages;
import org.telegram.ui.Components.TranslateAlert2;
import org.telegram.ui.Components.OriGramTranslationProviderSheet;

/** Sends only a fixed public sample through the selected real translation engine. */
public final class OriGramTranslationSettingsActivity extends BaseFragment {
    private LinearLayout content;
    private LanguageSelectActivity inlineOwner;
    private OriGramPreviewLayout.Host editorHost;
    private OriGramPreviewEditor.Panel editorPanel;
    private LinearLayout previewArea;
    private ScrollView settingsScroll;
    private ColorDrawable cover;
    private OriGramPreviewBackground background;
    private boolean closing;
    private Runnable inlineClosed;

    private BaseFragment editorOwner() {
        return inlineOwner == null ? this : inlineOwner;
    }

    private Activity editorActivity() { return editorOwner().getParentActivity(); }
    private Dialog editorDialog(Dialog dialog) { return editorOwner().showDialog(dialog); }

    void openInline(LanguageSelectActivity owner, FrameLayout root, RecyclerListView list, View header, Runnable onClosed) {
        inlineOwner = owner;
        inlineClosed = onClosed;
        setCurrentAccount(owner.getCurrentAccount());
        setResourceProvider(owner.getResourceProvider());
        background = new OriGramPreviewBackground(root, list, header, null);
        buildEditor(root.getContext());
        cover.setAlpha(0);
        root.addView(editorHost, root.indexOfChild(list) + 1, new FrameLayout.LayoutParams(-1, -1));
        background.coverHeader(editorHost);
        installDropdownOverlay();
        updateInlineInsets(list);
        // Render the same initial sample as the overview before the opening layout.
        // A live translation can complete immediately (e.g. from a provider cache)
        // and must not replace the message hierarchy during the entrance.
        result = initialPreviewText(currentAccount, SharedConfig.translationProvider(),
                sourceIndex, TranslateAlert2.getToLanguage());
        renderPreview();
        final int openingGeneration = generation;
        OriGramPreviewTransition.open(editorHost, editorPanel, previewArea, cover, -1, background,
                () -> !closing && editorHost != null, () -> {
                    if (background.detach()) background.hideHeader(editorHost);
                    if (editorHost != null) editorHost.postOnAnimation(() -> {
                        if (!closing && editorHost != null && generation == openingGeneration) {
                            requestPreview(true);
                        }
                    });
                });
    }

    void updateInlineInsets(RecyclerListView list) {
        if (inlineOwner == null || editorHost == null) return;
        int top = OriGramPreviewLayout.topInset(list, true);
        editorHost.setPadding(0, top, 0, 0);
        View decor = editorActivity() == null ? null : editorActivity().getWindow().getDecorView();
        int bottom = OriGramPreviewLayout.bottomInset(editorHost, decor, inlineOwner.getBottomInset());
        OriGramPreviewLayout.setBottomPadding(settingsScroll, OriGramPreviewLayout.contentBottom(bottom));
    }

    void closeInline(boolean animated) {
        if (inlineOwner == null || editorHost == null || closing && animated) return;
        closing = true;
        if (dropdownOverlay != null) dropdownOverlay.close(false);
        cancelPending();
        background.cancelFade();
        background.coverHeader(editorHost);
        background.restore();
        Runnable finish = () -> {
            if (editorHost == null) return;
            background.finish();
            if (dropdownOverlay != null) dropdownOverlay.setTranslationZ(oldOverlayZ);
            dropdownOverlay = null;
            if (editorHost.getParent() instanceof ViewGroup) ((ViewGroup) editorHost.getParent()).removeView(editorHost);
            previewHost = null;
            editorHost = null;
            if (inlineClosed != null) inlineClosed.run();
            inlineOwner = null;
        };
        if (animated && editorHost.isAttachedToWindow() && editorHost.getHeight() > 0) {
            OriGramPreviewTransition.close(editorHost, editorPanel, previewArea, cover, -1, background, finish);
        } else finish.run();
    }

    OriGramSheetMotion.BackMotion inlineBackMotion() {
        if (closing || editorPanel == null || editorOwner().closeOpenMenuOverlay(false)) return null;
        OriGramSheetMotion.BackMotion motion = OriGramPreviewTransition.beginBack(editorPanel, background, () -> {
            closeInline(true);
            return true;
        });
        if (motion != null) background.prepareBack(motion, () -> {
            background.restore();
            background.coverHeader(editorHost);
        }, () -> {});
        return motion;
    }

    void refreshInline() {
        if (!closing && previewHost != null) refreshNativeControls();
    }

    private void dismissEditor() {
        if (editorOwner().closeOpenMenuOverlay(true)) return;
        if (inlineOwner != null) closeInline(true);
        else finishFragment();
    }
    private FrameLayout previewHost;
    private int previewHeightLimit;
    private OriGramActionButton credentialsCell, restrictedCell;
    private OriGramDropdown providerCell, languageCell, inputLanguageCell;
    private ArrayList<TranslateController.Language> availableLanguages = new ArrayList<>();
    private int languageOffset;
    private SimpleActionBarMenuOverlay dropdownOverlay;
    private float oldOverlayZ;
    private ChoiceStrip sourceChoices, displayChoices, positionChoices;
    private OriGramSettingsCapsules.Dependency positionDependency;
    private EditorToggle manualCell, chatCell;
    private int sourceIndex, generation;
    private static int lastPreviewSource;
    private static final android.util.SparseArray<PreviewResult> previewResults = new android.util.SparseArray<>();
    private static final class PreviewResult {
        final int provider, source;
        final String target, text;
        PreviewResult(int provider, int source, String target, String text) {
            this.provider = provider; this.source = source; this.target = target; this.text = text;
        }
    }
    private CancellationSignal signal, replySignal;
    private static final android.util.LruCache<String, String> replyCache = new android.util.LruCache<>(64);
    private Runnable timeout;
    private String result, status;
    private boolean failed, savingCredentials;
    private static final String[] SOURCE_CODES = {"eo", "en", "ja"};
    private static final String[] SOURCE_TEXTS = {
        "Mi amas vin en ĉiuj disponeblaj lingvoj. Eĉ se ni parolas malsamajn lingvojn, ni ĉiam povas kompreni unu la alian.",
        "I love you in every available language. Even when we speak different languages, we can always find a way to understand each other.",
        "どんな言語でも君を愛している。たとえ違う言葉を話していても、きっとお互いを理解する方法を見つけられる。"
    };

    private static String og(String key) { return OriGramSettingsStrings.ogText(key); }

    private static boolean russian() { return "ru".equals(OriGramSettingsStrings.language()); }

    private static String tr(String ru, String en) { return russian() ? ru : en; }

    private static String[] sourceLabels() {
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
        if (replySignal != null) replySignal.cancel();
        replySignal = null;
    }

    private static String localReply(String target) {
        if (TextUtils.isEmpty(target)) return null;
        String code = target.toLowerCase(Locale.ROOT).replace('_', '-');
        if ("zh-hant".equals(code) || "zh-tw".equals(code) || "zh-hk".equals(code)) return "我也愛你";
        if ("sr-latn".equals(code)) return "I ja tebe volim";
        if ("mn-mong".equals(code) || "iu-latn".equals(code) || "tlh-piqd".equals(code)) return null;
        switch (code.split("-")[0]) {
            case "ru": return "И я тебя";
            case "en": return "Love you too";
            case "eo": return "Mi ankaŭ amas vin";
            case "ja": return "私も愛してる";
            case "zh": return "我也爱你";
            case "yue": return "我都愛你";
            case "ko": return "나도 사랑해";
            case "uk": return "Я теж тебе кохаю";
            case "be": return "Я таксама цябе кахаю";
            case "de": return "Ich liebe dich auch";
            case "fr": return "Je t’aime aussi";
            case "es": return "Yo también te quiero";
            case "pt": return "Também te amo";
            case "it": return "Ti amo anch’io";
            case "nl": return "Ik hou ook van jou";
            case "af": return "Ek is ook lief vir jou";
            case "fi": return "Minäkin rakastan sinua";
            case "sv": return "Jag älskar dig också";
            case "da": return "Jeg elsker også dig";
            case "no": case "nb": case "nn": return "Jeg elsker deg også";
            case "is": return "Ég elska þig líka";
            case "et": return "Ma armastan sind ka";
            case "lv": return "Es arī tevi mīlu";
            case "lt": return "Aš irgi tave myliu";
            case "pl": return "Ja też cię kocham";
            case "cs": return "Taky tě miluju";
            case "sk": return "Aj ja ťa ľúbim";
            case "sl": return "Tudi jaz te ljubim";
            case "hr": case "bs": return "I ja tebe volim";
            case "sr": return "И ја тебе волим";
            case "mk": return "И јас те сакам";
            case "bg": return "И аз те обичам";
            case "ro": return "Și eu te iubesc";
            case "hu": return "Én is szeretlek";
            case "el": return "Κι εγώ σ’ αγαπώ";
            case "sq": return "Edhe unë të dua";
            case "tr": return "Ben de seni seviyorum";
            case "az": return "Mən də səni sevirəm";
            case "tt": return "Мин дә сине яратам";
            case "kk": return "Мен де сені жақсы көремін";
            case "uz": return "Men ham seni sevaman";
            case "ky": return "Мен да сени сүйөм";
            case "tk": return "Men hem seni söýýärin";
            case "tg": return "Ман ҳам туро дӯст медорам";
            case "mn": return "Би ч бас чамд хайртай";
            case "ka": return "მეც მიყვარხარ";
            case "hy": return "Ես էլ քեզ եմ սիրում";
            case "ar": return "وأنا أحبك أيضًا";
            case "he": case "iw": return "גם אני אוהב אותך";
            case "fa": case "prs": return "من هم دوستت دارم";
            case "hi": return "मैं भी तुमसे प्यार करता हूँ";
            case "ur": return "میں بھی تم سے محبت کرتا ہوں";
            case "bn": return "আমিও তোমাকে ভালোবাসি";
            case "ne": return "म पनि तिमीलाई माया गर्छु";
            case "ta": return "நானும் உன்னை காதலிக்கிறேன்";
            case "te": return "నేను కూడా నిన్ను ప్రేమిస్తున్నాను";
            case "kn": return "ನಾನೂ ನಿನ್ನನ್ನು ಪ್ರೀತಿಸುತ್ತೇನೆ";
            case "ml": return "ഞാനും നിന്നെ സ്നേഹിക്കുന്നു";
            case "gu": return "હું પણ તને પ્રેમ કરું છું";
            case "mr": return "मीही तुझ्यावर प्रेम करतो";
            case "id": case "in": return "Aku juga mencintaimu";
            case "ms": return "Saya juga sayang awak";
            case "vi": return "Mình cũng yêu bạn";
            case "th": return "รักเหมือนกันนะ";
            case "tl": case "fil": return "Mahal din kita";
            case "sw": return "Nakupenda pia";
            case "ca": return "Jo també t’estimo";
            case "gl": return "Eu tamén te quero";
            case "eu": return "Nik ere maite zaitut";
            case "ga": return "Tá grá agam duit freisin";
            case "cy": return "Dw i’n dy garu di hefyd";
            case "gd": return "Tha gaol agam ort cuideachd";
            case "la": return "Ego quoque te amo";
            case "mi": return "Aroha hoki au ki a koe";
            default: return null;
        }
    }

    private static String replyKey(int account, int provider, String target) {
        return account + ":" + provider + ":" + target;
    }

    private static String previewReply(int account, int provider, String target) {
        String reply = localReply(target);
        if (reply == null) reply = replyCache.get(replyKey(account, provider, target));
        return TextUtils.isEmpty(reply) ? "❤️" : reply + (reply.endsWith("❤️") ? "" : " ❤️");
    }

    private void requestReplyIfNeeded() {
        final int provider = SharedConfig.translationProvider();
        final String target = TranslateAlert2.getToLanguage();
        final String key = replyKey(currentAccount, provider, target);
        if (localReply(target) != null || replyCache.get(key) != null ||
                !OriGramTranslationLanguages.supports(provider, target)) return;
        final int id = generation;
        replySignal = new CancellationSignal();
        OriGramTranslationEngine.translateDetailed(currentAccount, provider, "I love you too", "en", target, replySignal,
                (value, failure) -> {
                    if (id != generation || previewHost == null || closing) return;
                    replySignal = null;
                    if (!TextUtils.isEmpty(value) && value.length() <= 256) {
                        replyCache.put(key, value.trim());
                        renderPreview();
                    }
                });
    }

    private String failureLabel(String code) {
        if (code == null) code = "empty";
        switch (code) {
            case "HTTP 429": return tr("Слишком много запросов (HTTP 429).", "Too many requests (HTTP 429).");
            case "google-verification": return tr("Google требует проверку трафика. Повторите позже.", "Google requires traffic verification. Retry later.");
            case "redirect-blocked": return tr("Перенаправление за пределы API заблокировано.", "Redirect outside the API was blocked.");
            case "redirect-missing": return tr("Сервер не указал корректный адрес перенаправления.", "Server returned an invalid redirect address.");
            case "redirect-loop": return tr("Слишком много перенаправлений.", "Too many redirects.");
            case "HTTP 301": case "HTTP 302": case "HTTP 303": case "HTTP 307": case "HTTP 308":
                return tr("Перенаправление не поддерживается", "Redirect not supported") + " (" + code + ").";
            case "HTTP 401": case "HTTP 403":
                return tr("Доступ отклонён", "Access denied") + " (" + code + ").";
            case "HTTP 404": case "HTTP 410":
                return tr("Адрес API недоступен", "API endpoint unavailable") + " (" + code + ").";
            case "timeout": return tr("Время ожидания истекло.", "Request timed out.");
            case "dns": return tr("Не удалось найти сервер (DNS).", "Server not found (DNS).");
            case "tls": return tr("Ошибка защищённого соединения (TLS).", "Secure connection failed (TLS).");
            case "network": return tr("Ошибка соединения.", "Connection error.");
            case "response": return tr("Некорректный ответ сервера.", "Invalid server response.");
            case "paused": return tr("Поставщик временно на паузе. Повторите позже.", "Provider temporarily paused. Retry later.");
            case "busy": return tr("Очередь запросов занята.", "Request queue is busy.");
            case "invalid": return tr("Неподдерживаемый запрос.", "Unsupported request.");
            case "changed": return tr("Настройки переводчика изменились.", "Translator settings changed.");
            default:
                return code.startsWith("HTTP ") ? tr("Ошибка сервера", "Server error") + " (" + code + ")."
                        : tr("Перевод недоступен.", "Translation unavailable.");
        }
    }

    private void finishPreview(int id, String value, String engine, String failure) {
        if (id != generation || previewHost == null || closing) return;
        cancelPending();
        final String oldResult = result, oldStatus = status;
        final boolean oldFailed = failed;
        result = TextUtils.isEmpty(value) || value.length() > 16384 ? null : value;
        failed = result == null;
        if (!failed) previewResults.put(currentAccount, new PreviewResult(SharedConfig.translationProvider(), sourceIndex, TranslateAlert2.getToLanguage(), result));
        status = failed ? failureLabel(failure) + " " + tr("Нажмите для повтора.", "Tap to retry.") : null;
        if (!TextUtils.equals(oldResult, result) || !TextUtils.equals(oldStatus, status) || oldFailed != failed) {
            renderPreview();
        }
        if (!failed) requestReplyIfNeeded();
    }

    private void requestPreview() {
        requestPreview(false);
    }

    private void requestPreview(boolean keepInitialSample) {
        if (closing || previewHost == null) return;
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
        lastPreviewSource = sourceIndex;
        final String from = SOURCE_CODES[sourceIndex];
        final String text = SOURCE_TEXTS[sourceIndex];
        final String engine = engineName(provider);
        if (!keepInitialSample) result = null;
        failed = false;
        if (!OriGramTranslationLanguages.supports(provider, target)) {
            result = null;
            failed = true;
            status = tr("Язык перевода не поддерживается. Выберите другой язык.", "Target language is not supported. Choose another language.");
            renderPreview();
            return;
        }
        if (OriGramTranslationLanguages.sameLanguage(provider, from, target)) {
            result = null;
            failed = true;
            status = tr("Выберите другой язык оригинала или перевода", "Choose a different source or target language");
            renderPreview();
            return;
        }
        status = null;
        if (!keepInitialSample) renderPreview();
        timeout = () -> finishPreview(id, null, engine, "timeout");
        AndroidUtilities.runOnUIThread(timeout, 20000);
        signal = new CancellationSignal();
        OriGramTranslationEngine.translateDetailed(currentAccount, provider, text, from, target, signal,
                (value, failure) -> finishPreview(id, value, engine, failure));
    }

    private int[] providerIds() {
        return new int[]{SharedConfig.TRANSLATE_TELEGRAM, SharedConfig.TRANSLATE_GOOGLE, SharedConfig.TRANSLATE_YANDEX, SharedConfig.TRANSLATE_MICROSOFT, SharedConfig.TRANSLATE_DEEPL};
    }

    private String[] positionLabels() {
        return new String[]{og("translation_below"), og("translation_above"), og("translation_replace")};
    }

    @Override protected boolean useSimpleActionBar() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(og("translation_tools"));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        buildEditor(context);
        FrameLayout root = new FrameLayout(context);
        root.addView(editorHost, new FrameLayout.LayoutParams(-1, -1));
        fragmentView = root;
        installDropdownOverlay();
        requestPreview();
        return fragmentView;
    }

    private void buildEditor(Context context) {
        closing = false;
        cover = new ColorDrawable(Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));
        editorHost = new OriGramPreviewLayout.Host(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int available = OriGramPreviewLayout.availableHeight(heightSpec, this);
                previewHeightLimit = OriGramPreviewLayout.fitPreview(available, Math.round(available * .52f),
                        OriGramPreviewLayout.panelChrome(0), AndroidUtilities.dp(84));
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        editorHost.setBackground(cover);
        editorHost.setClickable(true);
        editorHost.setClipChildren(false);
        editorHost.setClipToPadding(false);

        previewArea = new OriGramPreviewLayout.AnimatedPreviewArea(context);
        previewArea.setOnClickListener(v -> dismissEditor());
        previewHost = new FrameLayout(context);
        previewHost.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16),
                Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider)));
        previewHost.setClipToOutline(true);
        ScrollView viewport = new ScrollView(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(Math.max(0, previewHeightLimit), MeasureSpec.AT_MOST));
            }
        };
        viewport.setVerticalScrollBarEnabled(false);
        viewport.setOverScrollMode(View.OVER_SCROLL_NEVER);
        viewport.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16),
                Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider)));
        viewport.setClipToOutline(true);
        viewport.addView(previewHost, new ScrollView.LayoutParams(-1, -2));
        previewArea.addView(viewport, LayoutHelper.createLinear(-1, -2,
                OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_TOP_DP,
                OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_BOTTOM_DP));
        editorHost.addView(previewArea, new LinearLayout.LayoutParams(-1, -2));

        editorPanel = new OriGramPreviewEditor.Panel(context, this::dismissEditor, () -> closing);
        editorPanel.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
        GradientDrawable panelSurface = new GradientDrawable();
        panelSurface.setColor(Theme.getColor(Theme.key_dialogBackground, resourceProvider));
        float corner = AndroidUtilities.dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
        panelSurface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
        editorPanel.setBackground(panelSurface);
        View handle = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                OriGramSheetMotion.drawPanelHandle(canvas, paint, editorPanel, getWidth() / 2f, AndroidUtilities.dp(5),
                        Theme.getColor(Theme.key_dialogTextGray2, resourceProvider),
                        Theme.getColor(Theme.key_featuredStickers_addButton, resourceProvider));
            }
        };
        handle.setContentDescription(LocaleController.getString(R.string.Close));
        handle.setOnClickListener(v -> dismissEditor());
        editorPanel.addView(handle, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(OriGramPreviewLayout.HANDLE_DP)));
        OriGramPreviewEditor.TitleView title = new OriGramPreviewEditor.TitleView(context);
        title.setText(og("translation_tools"));
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        editorPanel.addView(title, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(OriGramPreviewLayout.HEADER_DP)));

        settingsScroll = new OriGramSheetMotion.AnimatedScrollView(context);
        settingsScroll.setFillViewport(false);
        settingsScroll.setClipToPadding(false);
        settingsScroll.setVerticalScrollBarEnabled(false);
        settingsScroll.setPadding(0, 0, 0, AndroidUtilities.dp(8));
        editorPanel.addView(settingsScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        settingsScroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        editorHost.addView(editorPanel, new LinearLayout.LayoutParams(-1, 0, 1));
        manualCell = toggle(context, R.drawable.msg_message);
        manualCell.setOnClickListener(v -> {
            boolean value = !getMessagesController().getTranslateController().isContextTranslateEnabled();
            getMessagesController().getTranslateController().setContextTranslateEnabled(value);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateSearchSettings);
            refreshNativeControls();
        });
        chatCell = toggle(context, R.drawable.msg_groups);
        chatCell.setOnClickListener(v -> toggleChatTranslation());
        restrictedCell = row(context, R.drawable.msg_disable, OriGramActionButton.Kind.PAGE, () -> {
            RestrictedLanguagesSelectActivity next = new RestrictedLanguagesSelectActivity();
            next.setCurrentAccount(currentAccount);
            editorOwner().presentFragment(next);
        });
        OriGramSettingsCapsules.wrap(content, resourceProvider,
                OriGramSettingsCapsules.heading(context, resourceProvider, LocaleController.getString(R.string.TranslateMessages)),
                manualCell, chatCell, restrictedCell);

        sourceChoices = choices(context, tr("Язык примера", "Sample language"), sourceLabels(), index -> {
            int provider = SharedConfig.translationProvider();
            if (!OriGramTranslationLanguages.supports(provider, SOURCE_CODES[index])
                    || OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[index], TranslateAlert2.getToLanguage())) {
                sourceChoices.select(sourceIndex);
                return;
            }
            if (sourceIndex != index) {
                sourceIndex = index;
                requestPreview();
            }
        });
        int[] providers = providerIds();
        String[] providerNames = new String[providers.length];
        for (int i = 0; i < providers.length; i++) providerNames[i] = engineName(providers[i]);
        providerCell = dropdown(context, R.drawable.msg_settings, og("translator"), providerNames,
                index -> providers[index] == SharedConfig.translationProvider(),
                index -> chooseProvider(providers[index]));
        credentialsCell = row(context, R.drawable.msg2_permissions, OriGramActionButton.Kind.PANEL, this::chooseCredentials);
        languageCell = dropdown(context, R.drawable.settings_language, LocaleController.getString(R.string.TranslateTo),
                new String[0], this::isTargetLanguageSelected, this::chooseLanguage);
        inputLanguageCell = dropdown(context, R.drawable.msg_message, tr("Язык перед отправкой", "Translate before sending"),
                new String[0], index -> index < availableLanguages.size() &&
                        SharedConfig.translationInputLanguage().equalsIgnoreCase(availableLanguages.get(index).code),
                this::chooseInputLanguage);
        languageCell.setMenuMaxHeightDp(320);
        inputLanguageCell.setMenuMaxHeightDp(320);
        OriGramSettingsCapsules.wrap(content, resourceProvider,
                OriGramSettingsCapsules.heading(context, resourceProvider, og("translator")),
                sourceChoices, providerCell, credentialsCell, languageCell, inputLanguageCell);

        displayChoices = choices(context, tr("Способ отображения", "Display mode"),
                new String[]{tr("В окне", "In window"), tr("В сообщении", "In message")}, index -> {
                    SharedConfig.setTranslationInline(index == 1);
                    renderPreview();
                });
        positionChoices = choices(context, tr("Расположение перевода", "Translation position"), positionLabels(), index -> {
            SharedConfig.setTranslationOption(false, index);
            renderPreview();
        });
        OriGramSettingsCapsules.Group appearance = OriGramSettingsCapsules.wrap(content, resourceProvider,
                OriGramSettingsCapsules.heading(context, resourceProvider, tr("Внешний вид", "Appearance")), displayChoices, positionChoices);
        positionDependency = OriGramSettingsCapsules.dependentRows(appearance, displayChoices, positionChoices);
        refreshNativeControls();
        sourceIndex = selectSample(SharedConfig.translationProvider(), TranslateAlert2.getToLanguage(), lastPreviewSource);
    }

    private void refreshNativeControls() {
        if (manualCell == null) return;
        boolean manualAllowed = getMessagesController().isTranslationsManualEnabled();
        boolean external = OriGramTranslationEngine.external(SharedConfig.translationProvider());
        boolean chatAllowed = external || getMessagesController().isTranslationsAutoEnabled() && !getMessagesController().premiumFeaturesBlocked();
        boolean manual = getMessagesController().getTranslateController().isContextTranslateEnabled();
        boolean chat = getMessagesController().getTranslateController().isChatTranslateEnabled();
        manualCell.setVisibility(manualAllowed ? View.VISIBLE : View.GONE);
        manualCell.setTextAndValueAndCheck(LocaleController.getString(R.string.ShowTranslateButton), null, manual, false, false);
        chatCell.setVisibility(chatAllowed ? View.VISIBLE : View.GONE);
        chatCell.icon = !external && !getUserConfig().isPremium() ? R.drawable.permission_locked : R.drawable.msg_groups;
        chatCell.setTextAndValueAndCheck(LocaleController.getString(R.string.ShowTranslateChatButton),
                chat ? engineName(SharedConfig.translationProvider()) : null, chat, false, false);
        restrictedCell.setVisibility(manual || chat ? View.VISIBLE : View.GONE);
        java.util.HashSet<String> codes = RestrictedLanguagesSelectActivity.getRestrictedLanguages();
        String value = "";
        if (codes.size() == 1) {
            String name = TranslateAlert2.languageName(codes.iterator().next(), new boolean[1]);
            value = name == null ? codes.iterator().next() : TranslateAlert2.capitalFirst(name);
        } else if (codes.size() > 1) {
            value = String.format(LocaleController.getPluralString("Languages", codes.size()), codes.size());
        }
        setActionValue(restrictedCell, LocaleController.getString(R.string.DoNotTranslate), value, false);
        if (manualCell.getParent() instanceof View) ((View) manualCell.getParent()).setVisibility(manualAllowed || chatAllowed || manual || chat ? View.VISIBLE : View.GONE);
    }

    private void toggleChatTranslation() {
        if (savingCredentials) return;
        org.telegram.messenger.TranslateController controller = getMessagesController().getTranslateController();
        if (controller.isChatTranslateEnabled()) {
            controller.setChatTranslateEnabled(false);
            notifyChatTranslationChanged();
            refreshNativeControls();
            return;
        }
        int provider = SharedConfig.translationProvider();
        if (!OriGramTranslationEngine.external(provider)) {
            if (!getUserConfig().isPremium()) {
                editorDialog(new PremiumFeatureBottomSheet(editorOwner(), PremiumPreviewFragment.PREMIUM_FEATURE_TRANSLATIONS, false));
                return;
            }
            enableChatTranslation(provider);
            return;
        }
        AlertDialog.Builder confirm = new AlertDialog.Builder(editorActivity(), resourceProvider);
        confirm.setTitle(engineName(provider));
        confirm.setMessage(tr("При использовании перевода чатов обычные сообщения будут передаваться выбранному сервису. Возможен расход лимита API. Защищённые сообщения не отправляются.", "When chat translation is used, ordinary messages are sent to the selected service. API quotas may apply. Protected messages are not sent."));
        confirm.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        confirm.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> enableChatTranslation(provider));
        editorDialog(confirm.create());
    }

    private void enableChatTranslation(int provider) {
        if (provider != SharedConfig.translationProvider() || isFinished || closing) return;
        if (OriGramTranslationEngine.external(provider)) SharedConfig.setTranslationExternalChat(true);
        getMessagesController().getTranslateController().setChatTranslateEnabled(true);
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateSearchSettings);
        notifyChatTranslationChanged();
        refreshNativeControls();
    }

    private final class ChoiceStrip extends LinearLayout {
        final org.telegram.ui.Components.OriGramPreviewEditor.TabStrip strip;
        int selected = -1;

        ChoiceStrip(Context context, String title, String[] labels, java.util.function.IntConsumer change) {
            super(context);
            setOrientation(VERTICAL);
            TextView heading = OriGramSettingsCapsules.heading(context, resourceProvider, title);
            heading.setPadding(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
            addView(heading, new LinearLayout.LayoutParams(-1, -2));
            strip = new org.telegram.ui.Components.OriGramPreviewEditor.TabStrip(context,
                    () -> Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));
            int base = Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider);
            if (base == Theme.getColor(Theme.key_dialogBackground, resourceProvider)) base = Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider);
            strip.setBackground(OriGramPreviewEditor.tabSurface(base));
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                TextView tab = new TextView(context);
                tab.setGravity(Gravity.CENTER);
                tab.setText(labels[i]);
                tab.setTextSize(13);
                tab.setTypeface(AndroidUtilities.bold());
                tab.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourceProvider));
                tab.setPadding(AndroidUtilities.dp(3), 0, AndroidUtilities.dp(3), 0);
                tab.setMaxLines(2);
                tab.setOnClickListener(v -> change.accept(index));
                strip.addView(tab, new LinearLayout.LayoutParams(0, -1, 1));
            }
            strip.setTabGestures(change);
            strip.setClipToOutline(true);
            strip.setPadding(AndroidUtilities.dp(3), AndroidUtilities.dp(3), AndroidUtilities.dp(3), AndroidUtilities.dp(3));
            addView(strip, new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(OriGramPreviewEditor.TAB_HEIGHT)));
        }

        void select(int index) {
            boolean animate = selected >= 0;
            selected = index;
            strip.select(index, animate);
            for (int i = 0; i < strip.getChildCount(); i++) strip.getChildAt(i).setSelected(i == index);
        }
    }

    private ChoiceStrip choices(Context context, String title, String[] labels, java.util.function.IntConsumer change) {
        ChoiceStrip row = new ChoiceStrip(context, title, labels, change);
        content.addView(row, LayoutHelper.createLinear(-1, -2));
        return row;
    }

    @Override public void onResume() {
        super.onResume();
        refreshNativeControls();
    }

    private static CharSequence label(CharSequence title, CharSequence value) {
        if (TextUtils.isEmpty(value)) return title;
        SpannableStringBuilder text = new SpannableStringBuilder(title);
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append('\n');
        int from = text.length();
        text.append(value);
        text.setSpan(new RelativeSizeSpan(.83f), from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.CharacterStyle() {
            @Override public void updateDrawState(android.text.TextPaint paint) {
                paint.setAlpha(Math.round(paint.getAlpha() * .75f));
            }
        }, from, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private void setActionValue(OriGramActionButton button, CharSequence title, CharSequence value, boolean divider) {
        button.setTypeface(TextUtils.isEmpty(value) ? AndroidUtilities.bold() : Typeface.DEFAULT);
        button.setText(label(title, value));
        if (button.getTag() instanceof Integer) OriGramInlineLabelIcon.apply(button, (Integer) button.getTag());
        button.setContentDescription(label(title, value));
    }

    private final class EditorToggle extends OriGramToggleButton {
        int icon;
        EditorToggle(Context context, int icon) {
            super(context, OriGramTranslationSettingsActivity.this.resourceProvider, "");
            this.icon = icon;
            setMaxLines(12);
        }
        void setTextAndValueAndCheck(CharSequence title, CharSequence value, boolean checked, boolean multiline, boolean divider) {
            setTypeface(TextUtils.isEmpty(value) ? AndroidUtilities.bold() : Typeface.DEFAULT);
            setText(label(title, value));
            setLabelIcon(icon);
            setContentDescription(label(title, value));
            setChecked(checked);
        }
    }

    private EditorToggle toggle(Context context, int icon) {
        EditorToggle cell = new EditorToggle(context, icon);
        content.addView(cell, LayoutHelper.createLinear(-1, -2));
        return cell;
    }

    private OriGramDropdown dropdown(Context context, int icon, String title, String[] choices,
                                      java.util.function.IntPredicate selected, java.util.function.IntConsumer choose) {
        OriGramDropdown cell = new OriGramDropdown(context, resourceProvider, title, choices, selected, choose, false, null);
        cell.setLabelIcon(icon);
        cell.setUniformSecondaryColor(true);
        content.addView(cell, LayoutHelper.createLinear(-1, -2));
        return cell;
    }

    private void installDropdownOverlay() {
        dropdownOverlay = editorOwner().getSimpleMenuOverlay();
        if (dropdownOverlay == null) return;
        oldOverlayZ = dropdownOverlay.getTranslationZ();
        dropdownOverlay.bringToFront();
        dropdownOverlay.setTranslationZ(editorHost.getZ() + 2f);
        providerCell.setStandaloneOverlay(dropdownOverlay);
        languageCell.setStandaloneOverlay(dropdownOverlay);
        inputLanguageCell.setStandaloneOverlay(dropdownOverlay);
    }

    private boolean isTargetLanguageSelected(int index) {
        boolean followsApp = !org.telegram.messenger.MessagesController.getGlobalMainSettings().contains("translate_to_language");
        if (languageOffset == 1 && index == 0) return followsApp;
        int languageIndex = index - languageOffset;
        return !(followsApp && languageOffset == 1) && languageIndex >= 0 && languageIndex < availableLanguages.size()
                && TranslateAlert2.getToLanguage().equalsIgnoreCase(availableLanguages.get(languageIndex).code);
    }

    private void refreshLanguageDropdowns(int provider) {
        ArrayList<TranslateController.Language> nextLanguages = OriGramTranslationLanguages.languages(provider);
        int nextOffset = OriGramTranslationLanguages.supports(provider,
                LocaleController.getInstance().getCurrentLocale().getLanguage()) ? 1 : 0;
        boolean mappingChanged = availableLanguages.size() != nextLanguages.size();
        if (!mappingChanged) {
            for (int i = 0; i < nextLanguages.size(); i++) {
                if (!availableLanguages.get(i).code.equals(nextLanguages.get(i).code)) {
                    mappingChanged = true;
                    break;
                }
            }
        }
        boolean targetMappingChanged = mappingChanged || languageOffset != nextOffset;
        availableLanguages = nextLanguages;
        languageOffset = nextOffset;
        String[] targetNames = new String[availableLanguages.size() + languageOffset];
        String[] inputNames = new String[availableLanguages.size()];
        if (languageOffset == 1) targetNames[0] = tr("Как в приложении", "Follow app language");
        for (int i = 0; i < availableLanguages.size(); i++) {
            targetNames[i + languageOffset] = inputNames[i] = availableLanguages.get(i).displayName;
        }
        languageCell.setChoices(targetNames, targetMappingChanged);
        inputLanguageCell.setChoices(inputNames, mappingChanged);
    }

    private OriGramActionButton row(Context context, int icon, OriGramActionButton.Kind kind, Runnable action) {
        OriGramActionButton cell = new OriGramActionButton(context, resourceProvider, kind, "");
        cell.setTag(icon);
        cell.setMaxLines(8);
        cell.setOnClickListener(v -> action.run());
        content.addView(cell, LayoutHelper.createLinear(-1, -2));
        return cell;
    }

    private void renderPreview() {
        if (previewHost == null || closing) return;
        refreshNativeControls();
        sourceChoices.select(sourceIndex);
        int provider = SharedConfig.translationProvider();
        for (int i = 0; i < SOURCE_CODES.length; i++) {
            boolean available = OriGramTranslationLanguages.supports(provider, SOURCE_CODES[i])
                    && !OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[i], TranslateAlert2.getToLanguage());
            sourceChoices.strip.getChildAt(i).setAlpha(available ? 1f : .45f);
        }
        providerCell.refresh();
        providerCell.setEnabled(!savingCredentials);
        refreshLanguageDropdowns(provider);
        credentialsCell.setVisibility(OriGramTranslationEngine.supportsCredentials(provider) ? View.VISIBLE : View.GONE);
        setActionValue(credentialsCell, tr("Настройка API", "API setup"), OriGramTranslationEngine.hasCredential(provider)
                ? tr("Ключ сохранён", "Key saved") : tr("Необязательно", "Optional"), true);
        String target = TranslateAlert2.getToLanguage();
        String targetLabel = OriGramTranslationLanguages.displayName(target);
        if (!OriGramTranslationLanguages.supports(provider, target)) {
            targetLabel += " · " + tr("Не поддерживается", "Unsupported");
        } else if (provider == SharedConfig.TRANSLATE_ANDROID) {
            targetLabel += " · " + tr("Зависит от устройства", "Device dependent");
        }
        languageCell.setDisplayedValue(targetLabel);
        String input = SharedConfig.translationInputLanguage();
        String inputLabel = OriGramTranslationLanguages.displayName(input);
        if (!OriGramTranslationLanguages.supports(provider, input)) inputLabel += " · " + tr("Не поддерживается", "Unsupported");
        inputLanguageCell.setDisplayedValue(inputLabel);
        displayChoices.select(SharedConfig.translationInline() ? 1 : 0);
        positionChoices.select(SharedConfig.translationPosition());
        positionDependency.setExpanded(SharedConfig.translationInline(), editorHost.isLaidOut());
        boolean animatePreview = previewHost.isLaidOut() && previewHost.isShown() && previewHost.getChildCount() != 0;
        android.transition.TransitionManager.endTransitions(previewHost);
        if (animatePreview) {
            android.transition.Fade fade = new android.transition.Fade();
            fade.setDuration(160);
            fade.setInterpolator(org.telegram.ui.Components.CubicBezierInterpolator.DEFAULT);
            android.transition.TransitionManager.beginDelayedTransition(previewHost, fade);
        }
        previewHost.removeAllViews();
        final String previewTargetLabel = targetLabel;
        ThemePreviewMessagesCell preview = buildTranslationPreview(previewHost.getContext(), editorOwner().getParentLayout(),
                resourceProvider, sourceIndex, provider, targetLabel, previewReply(currentAccount, provider, target), result, status, failed,
                title -> {
                    int[] ids = providerIds();
                    String[] names = new String[ids.length];
                    for (int i = 0; i < ids.length; i++) names[i] = engineName(ids[i]);
                    TranslateAlert2.setProviderHeader(title, engineName(provider), resourceProvider,
                            () -> TranslateAlert2.openHeaderChoices(title, resourceProvider, names,
                                    index -> ids[index] == SharedConfig.translationProvider(),
                                    index -> chooseProvider(ids[index])));
                },
                languages -> {
                    ArrayList<TranslateController.Language> previewLanguages = new ArrayList<>(availableLanguages);
                    previewLanguages.removeIf(language -> OriGramTranslationLanguages.sameLanguage(provider, language.code, SOURCE_CODES[sourceIndex]));
                    String[] namesForPreview = new String[previewLanguages.size()];
                    for (int i = 0; i < namesForPreview.length; i++) namesForPreview[i] = previewLanguages.get(i).displayName;
                    TranslateAlert2.setHeaderLink(languages, sourceLabels()[sourceIndex] + " → ", previewTargetLabel,
                            Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourceProvider), () ->
                                    TranslateAlert2.openHeaderChoices(languages, resourceProvider, namesForPreview,
                                            index -> OriGramTranslationLanguages.sameLanguage(provider, target, previewLanguages.get(index).code),
                                            index -> {
                                                TranslateAlert2.setToLanguage(previewLanguages.get(index).code);
                                                notifyChatTranslationChanged();
                                                requestPreview();
                                            }));
                }, this::requestPreview);
        previewHost.addView(preview, LayoutHelper.createFrame(-1, -2));
    }

    private static int selectSample(int provider, String target, int preferred) {
        if (preferred >= 0 && preferred < SOURCE_CODES.length &&
                OriGramTranslationLanguages.supports(provider, SOURCE_CODES[preferred]) &&
                !OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[preferred], target)) return preferred;
        for (int i = 0; i < SOURCE_CODES.length; i++) {
            if (OriGramTranslationLanguages.supports(provider, SOURCE_CODES[i]) &&
                    !OriGramTranslationLanguages.sameLanguage(provider, SOURCE_CODES[i], target)) return i;
        }
        return 0;
    }

    /** Passive overview: reuse the last actual result, or a local equivalent of the sample.
     * Never contact an external translator merely because the user opens Language settings. */
    static ThemePreviewMessagesCell createOverviewPreview(Context context,
            org.telegram.ui.ActionBar.INavigationLayout navigation, Theme.ResourcesProvider resources,
            int account) {
        int provider = SharedConfig.translationProvider();
        String target = TranslateAlert2.getToLanguage();
        int source = selectSample(provider, target, lastPreviewSource);
        String translated = initialPreviewText(account, provider, source, target);
        return buildTranslationPreview(context, navigation, resources, source, provider,
                OriGramTranslationLanguages.displayName(target), previewReply(account, provider, target), translated, null, false, null, null, null);
    }

    private static String initialPreviewText(int account, int provider, int source, String target) {
        PreviewResult cached = previewResults.get(account);
        String translated = null;
        if (cached != null && cached.provider == provider && cached.source == source &&
                TextUtils.equals(cached.target, target)) {
            translated = cached.text;
        } else if (target != null) {
            switch (target.toLowerCase(Locale.ROOT).split("[-_]")[0]) {
                case "ru": translated = "Я люблю тебя на всех доступных языках. Даже если мы говорим на разных языках, мы всегда можем понять друг друга."; break;
                case "en": translated = SOURCE_TEXTS[1]; break;
                case "eo": translated = SOURCE_TEXTS[0]; break;
                case "ja": translated = SOURCE_TEXTS[2]; break;
            }
        }
        return translated;
    }

    private static ThemePreviewMessagesCell buildTranslationPreview(Context context,
            org.telegram.ui.ActionBar.INavigationLayout navigation, Theme.ResourcesProvider resourceProvider,
            int sourceIndex, int provider, String targetLabel, String reply, String result, String status, boolean failed,
            java.util.function.Consumer<TextView> titleBinder, java.util.function.Consumer<TextView> languageBinder,
            Runnable retry) {
        ThemePreviewMessagesCell preview = new ThemePreviewMessagesCell(context, navigation,
                ThemePreviewMessagesCell.TYPE_ORIGRAM_TRANSLATION, 0, resourceProvider, SOURCE_TEXTS[sourceIndex], reply) {
            @Override protected boolean isPassiveAppearancePreview() { return true; }
        };
        if (result != null && SharedConfig.translationInline()) {
            for (org.telegram.ui.Cells.ChatMessageCell cell : preview.getCells()) {
                if (cell != null && cell.getMessageObject() != null && !cell.getMessageObject().isOutOwner()) {
                    cell.getMessageObject().setInlineTranslation(result);
                    cell.getMessageObject().generateLayout(null);
                    cell.forceResetMessageObject();
                    cell.requestLayout();
                }
            }
        }
        if (!SharedConfig.translationInline()) {
            preview.setPadding(preview.getPaddingLeft(), preview.getPaddingTop(), preview.getPaddingRight(), 0);
            // The chat wallpaper is drawn by ThemePreviewMessagesCell behind ALL its children,
            // including the rounded translation panel. Do not put an opaque rectangle behind it.
            LinearLayout panel = new LinearLayout(context);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(4), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
            GradientDrawable surface = new GradientDrawable();
            surface.setColor(Theme.getColor(Theme.key_dialogBackground, resourceProvider));
            float corner = AndroidUtilities.dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
            surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
            panel.setBackground(surface);
            panel.setClipToOutline(true);
            View handle = new View(context);
            handle.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(2),
                    Theme.multAlpha(Theme.getColor(Theme.key_dialogTextGray2, resourceProvider), .55f)));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(AndroidUtilities.dp(32), AndroidUtilities.dp(4));
            hp.gravity = Gravity.CENTER_HORIZONTAL;
            hp.topMargin = AndroidUtilities.dp(3);
            hp.bottomMargin = AndroidUtilities.dp(7);
            panel.addView(handle, hp);
            TextView title = new TextView(context);
            if (titleBinder != null) titleBinder.accept(title);
            else TranslateAlert2.setProviderHeader(title, OriGramTranslationEngine.name(provider), resourceProvider, null);
            title.setTextSize(17);
            title.setTypeface(AndroidUtilities.bold());
            title.setGravity(Gravity.CENTER);
            title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
            panel.addView(title, new LinearLayout.LayoutParams(-1, -2));
            TextView languages = new TextView(context);
            if (languageBinder != null) languageBinder.accept(languages);
            else TranslateAlert2.setHeaderLink(languages, sourceLabels()[sourceIndex] + " → ", targetLabel,
                    Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourceProvider), null);
            languages.setTextSize(13);
            languages.setGravity(Gravity.CENTER);
            languages.setTextColor(OriGramSettingsCapsules.secondaryTextColor(resourceProvider));
            panel.addView(languages, new LinearLayout.LayoutParams(-1, -2));
            TextView translated = new TextView(context);
            translated.setTextSize(15);
            translated.setGravity(Gravity.START);
            translated.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
            translated.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(10), AndroidUtilities.dp(4), AndroidUtilities.dp(10));
            translated.setText(result == null ? (failed ? status : (retry == null ? "—" : LocaleController.getString(R.string.Loading))) : result);
            if (failed && retry != null) translated.setOnClickListener(v -> retry.run());
            panel.addView(translated, new LinearLayout.LayoutParams(-1, -2));
            preview.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        }
        if (!TextUtils.isEmpty(status) && (SharedConfig.translationInline() || result != null)) {
            TextView error = new TextView(preview.getContext());
            error.setText(status);
            error.setTextSize(13);
            error.setGravity(Gravity.CENTER);
            error.setTextColor(OriGramSettingsCapsules.secondaryTextColor(resourceProvider));
            error.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(6), AndroidUtilities.dp(8), AndroidUtilities.dp(6));
            if (retry != null) error.setOnClickListener(v -> retry.run());
            preview.addView(error, new LinearLayout.LayoutParams(-1, -2));
        }
        return preview;
    }


    private void chooseProvider(int provider) {
        if (editorActivity() == null || savingCredentials || closing) return;
        if (provider == SharedConfig.translationProvider()) return;
        boolean keepChat = getMessagesController().getTranslateController().isChatTranslateEnabled();
        if (OriGramTranslationEngine.external(provider)) {
            AlertDialog.Builder confirm = new AlertDialog.Builder(editorActivity(), resourceProvider);
            confirm.setTitle(engineName(provider));
            confirm.setMessage(tr("При переводе выбранный текст передаётся этому поставщику. Защищённые сообщения не отправляются сторонним движкам. Личный ключ не требуется. Неофициальные интерфейсы могут быть недоступны; для DeepL можно настроить официальный API.",
                    "When translating, selected text is sent to this provider. Protected messages are not sent to external engines. A personal key is not required. Unofficial endpoints may be unavailable; an official API is optional for DeepL."));
            confirm.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
            if (keepChat) confirm.setMessage(tr("Выбранный сервис будет использоваться и для перевода чатов. Обычные сообщения при переводе передаются ему; защищённые не отправляются. Возможен расход лимита API.", "The selected service will also translate chats. Ordinary messages are sent to it when translated; protected messages are not sent. API quotas may apply."));
            confirm.setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> selectProvider(provider, keepChat));
            editorDialog(confirm.create());
        } else selectProvider(provider, keepChat);
    }

    private void notifyChatTranslationChanged() {
        for (int account = 0; account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (org.telegram.messenger.UserConfig.getInstance(account).isClientActivated()) {
                org.telegram.messenger.MessagesController.getInstance(account).getTranslateController().oriGramTranslationSettingsChanged();
            }
        }
    }

    private void selectProvider(int provider, boolean keepChat) {
        if (savingCredentials) return;
        getMessagesController().getTranslateController().setChatTranslateEnabled(keepChat);
        OriGramTranslationProviderSheet.setDefaultProvider(provider, keepChat);
        requestPreview();
    }

    private void saveCredentials(int provider, String secret) {
        if (savingCredentials) return;
        savingCredentials = true;
        credentialsCell.setEnabled(false);
        providerCell.setEnabled(false);
        chatCell.setEnabled(false);
        cancelPending();
        // Revoke automatic translation before changing between public and paid transport.
        if (SharedConfig.translationExternalChat()) {
            SharedConfig.setTranslationExternalChat(false);
            notifyChatTranslationChanged();
            refreshNativeControls();
        }
        new Thread(() -> {
            boolean saved = OriGramTranslationEngine.saveCredentials(provider, secret);
            AndroidUtilities.runOnUIThread(() -> {
                savingCredentials = false;
                if (previewHost == null || isFinished || closing) return;
                credentialsCell.setEnabled(true);
                providerCell.setEnabled(true);
                chatCell.setEnabled(true);
                if (provider != SharedConfig.translationProvider()) return;
                if (saved) {
                    requestPreview();
                } else {
                    status = secret.isEmpty() ? tr("Не удалось удалить API-ключ", "Could not remove API key")
                            : tr("Не удалось сохранить API-ключ", "Could not save API key");
                    renderPreview();
                }
            });
        }, "OriGramTranslationKey").start();
    }

    private void chooseCredentials() {
        if (editorActivity() == null) return;
        int provider = SharedConfig.translationProvider();
        if (!OriGramTranslationEngine.supportsCredentials(provider)) return;
        LinearLayout form = new LinearLayout(editorActivity());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), 0);
        EditText key = new EditText(editorActivity());
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("API key");
        key.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        form.addView(key, LayoutHelper.createLinear(-1, -2));
        AlertDialog.Builder builder = new AlertDialog.Builder(editorActivity(), resourceProvider);
        builder.setTitle(engineName(provider));
        builder.setMessage(tr("Без ключа используется обычный перевод. Личный ключ включает официальный DeepL API (возможна тарификация), хранится на устройстве в зашифрованном виде.", "Without a key, ordinary translation is used. A personal key enables the official DeepL API (charges may apply) and is encrypted on this device."));
        builder.setView(form);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        builder.setNeutralButton(tr("Удалить ключ", "Remove key"), (dialog, which) -> saveCredentials(provider, ""));
        builder.setPositiveButton(LocaleController.getString(R.string.OK), (dialog, which) -> {
            String secret = key.getText().toString().trim();
            if (!secret.isEmpty()) saveCredentials(provider, secret);
        });
        AlertDialog alert = builder.create();
        editorDialog(alert);
        if (alert.getWindow() != null) alert.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void chooseInputLanguage(int index) {
        if (closing || index < 0 || index >= availableLanguages.size()) return;
        SharedConfig.setTranslationInputLanguage(availableLanguages.get(index).code);
        renderPreview();
    }

    private void chooseLanguage(int index) {
        if (closing || index < 0 || index >= availableLanguages.size() + languageOffset) return;
        if (languageOffset == 1 && index == 0) TranslateAlert2.resetToLanguage();
        else TranslateAlert2.setToLanguage(availableLanguages.get(index - languageOffset).code);
        notifyChatTranslationChanged();
        requestPreview();
    }

    @Override public void onFragmentDestroy() {
        cancelPending();
        previewHost = null;
        super.onFragmentDestroy();
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (fragmentView != null) fragmentView.setPadding(left, 0, right, 0);
        if (settingsScroll != null) OriGramPreviewLayout.setBottomPadding(settingsScroll, OriGramPreviewLayout.contentBottom(bottom));
    }
}
