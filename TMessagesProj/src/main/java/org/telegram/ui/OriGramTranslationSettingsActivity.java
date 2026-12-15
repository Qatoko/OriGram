package org.telegram.ui;

import android.content.Context;
import android.os.Build;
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
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.TranslateAlert2;

/** Local, deterministic translation preview: never calls a network or system translator. */
public final class OriGramTranslationSettingsActivity extends BaseFragment {
    private LinearLayout content;
    private FrameLayout previewHost;
    private TextSettingsCell providerCell, languageCell, positionCell;
    private TextInfoPrivacyCell previewInfo;

    private static String og(String key) { return OriGramSettingsStrings.ogText(key); }

    private static String normalize(String code) {
        if (code == null) return "";
        code = code.toLowerCase(Locale.ROOT).replace('-', '_');
        if (code.startsWith("zh_hant") || code.equals("zh_tw") || code.equals("zh_hk") || code.equals("zh_mo")) return "zh_tw";
        int separator = code.indexOf('_');
        if (separator > 0) code = code.substring(0, separator);
        switch (code) {
            case "iw": return "he";
            case "in": return "id";
            case "tl": return "fil";
            case "no": return "nb";
            default: return code;
        }
    }

    private static String sampleFor(String code) {
        switch (normalize(code)) {
            case "en": return "I'm not lazy, I'm in power-saving mode.";
            case "ru": return "Я не ленивый, я в энергосберегающем режиме.";
            case "ar": return "أنا لست كسولًا، أنا في وضع توفير الطاقة.";
            case "de": return "Ich bin nicht faul, ich bin im Energiesparmodus.";
            case "es": return "No soy perezoso, estoy en modo ahorro de energía.";
            case "it": return "Non sono pigro, sono in modalità risparmio energetico.";
            case "nl": return "Ik ben niet lui, ik sta in de energiebesparingsmodus.";
            case "pt": return "Não sou preguiçoso, estou no modo de economia de energia.";
            case "ko": return "게으른 게 아니라 절전 모드인 거야.";
            case "uk": return "Я не лінивий, я в режимі енергозбереження.";
            case "fr": return "Je ne suis pas paresseux, je suis en mode économie d’énergie.";
            case "tr": return "Tembel değilim, enerji tasarrufu modundayım.";
            case "fa": return "من تنبل نیستم، در حالت صرفه‌جویی انرژی هستم.";
            case "he": return "אני לא עצלן, אני במצב חיסכון באנרגיה.";
            case "ja": return "怠けてるんじゃない、省エネモードなだけ。";
            case "zh": return "我不是懒，我只是开启了省电模式。";
            case "zh_tw": return "我不是懶，我只是開啟了省電模式。";
            case "pl": return "Nie jestem leniwy, jestem w trybie oszczędzania energii.";
            case "id": return "Aku bukan malas, aku sedang dalam mode hemat energi.";
            case "ms": return "Saya bukan malas, saya dalam mod jimat tenaga.";
            case "vi": return "Tôi không lười, tôi đang ở chế độ tiết kiệm năng lượng.";
            case "fi": return "En ole laiska, olen virransäästötilassa.";
            case "sv": return "Jag är inte lat, jag är i energisparläge.";
            case "cs": return "Nejsem líný, jsem v úsporném režimu.";
            case "ro": return "Nu sunt leneș, sunt în modul de economisire a energiei.";
            case "uz": return "Men dangasa emasman, energiya tejash rejimidaman.";
            case "kk": return "Мен жалқау емеспін, энергия үнемдеу режиміндемін.";
            case "be": return "Я не лянівы, я ў рэжыме энергазберажэння.";
            case "ca": return "No soc gandul, estic en mode d'estalvi d'energia.";
            case "hr": return "Nisam lijen, u načinu sam štednje energije.";
            case "fil": return "Hindi ako tamad, nasa power-saving mode lang ako.";
            case "hu": return "Nem vagyok lusta, energiatakarékos módban vagyok.";
            case "ga": return "Níl mé leisciúil, tá mé i mód coigilte fuinnimh.";
            case "nb": return "Jeg er ikke lat, jeg er i strømsparingsmodus.";
            case "sr": return "Нисам лењ, у режиму сам уштеде енергије.";
            case "sk": return "Nie som lenivý, som v úspornom režime.";
            case "ta": return "நான் சோம்பேறி இல்லை, மின்சாரச் சேமிப்பு பயன்முறையில் இருக்கிறேன்.";
            case "eo": return "Mi ne estas pigra, mi estas en energiŝpara reĝimo.";
            default: return null;
        }
    }

    private static String sampleLanguage() {
        String target = normalize(TranslateAlert2.getToLanguage());
        if (sampleFor(target) != null) return target;
        String locale = OriGramSettingsStrings.language();
        return sampleFor(locale) != null ? locale : "en";
    }

    public static String sampleOriginal() {
        return "eo".equals(sampleLanguage()) ? sampleFor("en") : sampleFor("eo");
    }

    public static String sampleTranslation() {
        return sampleFor(sampleLanguage());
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
        content.addView(previewInfo, LayoutHelper.createLinear(-1, -2));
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
        });
        content.addView(fallback, LayoutHelper.createLinear(-1, -2));
        refresh();
        return scroll;
    }

    private TextSettingsCell row(Context context, Runnable action) {
        TextSettingsCell cell = new TextSettingsCell(context, 16, resourceProvider);
        cell.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourceProvider));
        cell.setOnClickListener(v -> action.run());
        content.addView(cell, LayoutHelper.createLinear(-1, -2));
        return cell;
    }

    private void refresh() {
        if (previewHost == null) return;
        String[] providers = labels(true);
        providerCell.setTextAndValue(og("translator"), providers[Math.min(providers.length - 1, SharedConfig.translationProvider())], true);
        String target = TranslateAlert2.getToLanguage();
        languageCell.setTextAndValue(LocaleController.getString(R.string.TranslateTo), TranslateAlert2.languageNameCapital(target), true);
        positionCell.setTextAndValue(og("translation_position"), labels(false)[SharedConfig.translationPosition()], true);
        previewHost.removeAllViews();
        ThemePreviewMessagesCell preview = new ThemePreviewMessagesCell(previewHost.getContext(), parentLayout,
                ThemePreviewMessagesCell.TYPE_ORIGRAM_TRANSLATION, 0, resourceProvider) {
            @Override protected boolean isPassiveAppearancePreview() { return true; }
        };
        previewHost.addView(preview, LayoutHelper.createFrame(-1, -2));
        String actual = sampleLanguage();
        boolean russian = "ru".equals(OriGramSettingsStrings.language());
        String hint = russian ? "Пример без обращения к переводчику." : "Offline example; no translator request.";
        if (!actual.equals(normalize(target))) {
            hint += " " + (russian ? "Язык примера: " : "Preview language: ") + TranslateAlert2.languageNameCapital(actual);
        }
        previewInfo.setText(hint);
    }

    private void chooseMode(boolean provider) {
        if (getParentActivity() == null) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(og(provider ? "translator" : "translation_position"));
        builder.setItems(labels(provider), (dialog, index) -> {
            SharedConfig.setTranslationOption(provider, index);
            refresh();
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
            refresh();
        });
        showDialog(builder.create());
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (fragmentView != null) fragmentView.setPadding(left, 0, right, bottom + AndroidUtilities.dp(8));
    }
}
