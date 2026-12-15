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
            case "en": return "i love you in every available language";
            case "ru": return "люблю тебя на всех доступных языках";
            case "ar": return "أحبك بكل اللغات المتاحة";
            case "de": return "ich liebe dich in allen verfügbaren sprachen";
            case "es": return "te quiero en todos los idiomas disponibles";
            case "it": return "ti amo in tutte le lingue disponibili";
            case "nl": return "ik hou van je in alle beschikbare talen";
            case "pt": return "amo-te em todos os idiomas disponíveis";
            case "ko": return "지원되는 모든 언어로 널 사랑해";
            case "uk": return "люблю тебе всіма доступними мовами";
            case "fr": return "je t’aime dans toutes les langues disponibles";
            case "tr": return "seni mevcut tüm dillerde seviyorum";
            case "fa": return "به همه زبان‌های موجود دوستت دارم";
            case "he": return "אני אוהב אותך בכל השפות הזמינות";
            case "ja": return "利用できるすべての言語で君を愛してる";
            case "zh": return "我用所有可用的语言爱你";
            case "zh_tw": return "我用所有可用的語言愛你";
            case "pl": return "kocham cię we wszystkich dostępnych językach";
            case "id": return "aku mencintaimu dalam semua bahasa yang tersedia";
            case "ms": return "aku mencintaimu dalam semua bahasa yang tersedia";
            case "vi": return "yêu bạn bằng tất cả các ngôn ngữ có sẵn";
            case "fi": return "rakastan sinua kaikilla saatavilla olevilla kielillä";
            case "sv": return "jag älskar dig på alla tillgängliga språk";
            case "cs": return "miluju tě ve všech dostupných jazycích";
            case "ro": return "te iubesc în toate limbile disponibile";
            case "uz": return "seni barcha mavjud tillarda sevaman";
            case "kk": return "сені қолжетімді барлық тілде жақсы көремін";
            case "be": return "кахаю цябе на ўсіх даступных мовах";
            case "ca": return "t'estimo en totes les llengües disponibles";
            case "hr": return "volim te na svim dostupnim jezicima";
            case "fil": return "mahal kita sa lahat ng available na wika";
            case "hu": return "szeretlek az összes elérhető nyelven";
            case "ga": return "tá grá agam duit i ngach teanga atá ar fáil";
            case "nb": return "jeg elsker deg på alle tilgjengelige språk";
            case "sr": return "волим те на свим доступним језицима";
            case "sk": return "ľúbim ťa vo všetkých dostupných jazykoch";
            case "ta": return "கிடைக்கும் எல்லா மொழிகளிலும் உன்னை நேசிக்கிறேன்";
            case "eo": return "mi amas vin en ĉiuj disponeblaj lingvoj";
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
