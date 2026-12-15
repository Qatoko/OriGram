package org.telegram.ui.Components;

import android.text.TextUtils;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TranslateController;

/** Language codes are provider-specific; keep the user's selected language unchanged. */
public final class OriGramTranslationLanguages {
    private OriGramTranslationLanguages() {}

    // Documented text translation catalogs (2026-12-15). Google and Android
    // have no guaranteed catalog for the actual endpoint/device in this build.
    private static final String YANDEX =
            "ab abq af am ar az ba be bg bn bs bua ca ce ceb cs cv cy da de el emj en eo es et eu fa fi fr ga gd gl gu he hi hr ht hu hy id is it ja jv ka kazlat kbd kjh kk km kn ko krc kv ky la lb lo lt lv mdf mg mhr mi mk ml mn mns mr mrj ms mt my myv ne nl no nog os pa pap pl pt-br pt ro ru sah si sk sl sq sr-latn sr su sv sw ta te tg th tl tr tt tyv udm uk ur uz uzbcyr vi xh yi zh zu";
    private static final String MICROSOFT =
            "af sq am ar hy as az bn ba eu bho brx bs bg yue ca hne lzh zh-hans zh-hant sn hr cs da prs dv doi nl en et fo fj fil fi fr fr-ca gl ka de el gu ht ha he hi mww hu is ig id ikt iu iu-latn ga it ja kn ks kk km rw tlh-latn tlh-piqd gom ko ku kmr ky lo lv lt ln dsb lug mk mai mg ms ml mt mni mi mr mn-cyrl mn-mong my ne nb nya or ps fa pl pt pt-pt pa otq ro run ru sm sr-cyrl sr-latn st nso tn sd si sk sl so es sw sv ty ta tt te th bo ti to tr tk uk hsb ur ug uz vi cy xh yo yua zu";
    // Conservative offline subset of documented DeepL Translate target languages.
    private static final String DEEPL = "ar bg cs da de de-ch de-de el en-gb en-us es es-419 et fi fr fr-ca fr-fr he hu id it ja ko lt lv nb nl pl pt-br pt-pt ro ru sk sl sv th tr uk vi zh-hans zh-hant";
    private static final Set<String> DEEPL_CODES = new HashSet<>(Arrays.asList(DEEPL.split(" ")));
    private static final Set<String> YANDEX_CODES = new HashSet<>(Arrays.asList(YANDEX.split(" ")));
    private static final Set<String> MICROSOFT_CODES = new HashSet<>(Arrays.asList(MICROSOFT.split(" ")));

    private static String normalized(String code) {
        return code == null ? "" : code.trim().replace('_', '-').toLowerCase(Locale.ROOT);
    }

    /** Normalize only documented equivalents; retain dialect and script distinctions. */
    public static String apiCode(int provider, String code) {
        String lang = normalized(code);
        if (lang.equals("iw")) lang = "he";
        if (lang.equals("in")) lang = "id";
        if (lang.equals("ji")) lang = "yi";
        if (lang.equals("auto") || lang.equals("und") || lang.isEmpty()) return "auto";
        switch (provider) {
            case SharedConfig.TRANSLATE_DEEPL:
                switch (lang) {
                    case "en": return "EN-US";
                    case "pt": return "PT-PT";
                    case "zh": case "zh-cn": case "zh-hans": return "ZH-HANS";
                    case "zh-tw": case "zh-hk": case "zh-hant": return "ZH-HANT";
                    case "no": return "NB";
                    default: return lang.toUpperCase(Locale.ROOT);
                }
            case SharedConfig.TRANSLATE_MICROSOFT:
                switch (lang) {
                    case "zh": case "zh-cn": case "zh-hans": return "zh-Hans";
                    case "zh-tw": case "zh-hk": case "zh-hant": return "zh-Hant";
                    case "tl": return "fil";
                    case "no": return "nb";
                    case "hmn": return "mww";
                    case "ny": return "nya";
                    case "pt-br": return "pt";
                    case "sr": case "sr-cyrl": return "sr-Cyrl";
                    case "sr-latn": return "sr-Latn";
                    case "mn": case "mn-cyrl": return "mn-Cyrl";
                    case "mn-mong": return "mn-Mong";
                    case "iu-latn": return "iu-Latn";
                    case "tlh-latn": return "tlh-Latn";
                    case "tlh-piqd": return "tlh-Piqd";
                    default: return lang;
                }
            case SharedConfig.TRANSLATE_YANDEX:
                switch (lang) {
                    case "zh-cn": case "zh-hans": return "zh";
                    case "nb": return "no";
                    case "fil": return "tl";
                    case "pt-br": return "pt-BR";
                    case "sr-cyrl": return "sr";
                    case "sr-latn": return "sr-Latn";
                    default: return lang;
                }
            case SharedConfig.TRANSLATE_GOOGLE:
                switch (lang) {
                    case "nb": return "no";
                    case "zh": case "zh-hans": case "zh-cn": return "zh-CN";
                    case "zh-hant": case "zh-tw": return "zh-TW";
                    case "fil": return "tl";
                    default: return lang;
                }
            default:
                return TranslateController.normalizeLanguage(lang);
        }
    }

    public static boolean hasKnownCatalog(int provider) {
        return provider == SharedConfig.TRANSLATE_YANDEX || provider == SharedConfig.TRANSLATE_MICROSOFT || provider == SharedConfig.TRANSLATE_DEEPL;
    }

    public static boolean supports(int provider, String code) {
        if (TextUtils.isEmpty(code)) return false;
        String lang = normalized(apiCode(provider, code));
        if ("auto".equals(lang)) return false;
        if (provider == SharedConfig.TRANSLATE_YANDEX) return YANDEX_CODES.contains(lang);
        if (provider == SharedConfig.TRANSLATE_MICROSOFT) return MICROSOFT_CODES.contains(lang);
        if (provider == SharedConfig.TRANSLATE_DEEPL) return DEEPL_CODES.contains(lang);
        // Do not falsely reject a language on the basis of an unofficial or device-dependent list.
        return true;
    }

    public static boolean sameLanguage(int provider, String a, String b) {
        return !TextUtils.isEmpty(a) && !TextUtils.isEmpty(b)
                && apiCode(provider, a).equalsIgnoreCase(apiCode(provider, b));
    }

    public static String displayName(String code) {
        String name = TranslateAlert2.languageNameCapital(code);
        if (!TextUtils.isEmpty(name)) return name;
        Locale locale = Locale.forLanguageTag(code.replace('_', '-'));
        String localized = locale.getDisplayName(Locale.getDefault());
        return TextUtils.isEmpty(localized) ? code : TranslateAlert2.capitalFirst(localized);
    }

    public static ArrayList<TranslateController.Language> languages(int provider) {
        ArrayList<TranslateController.Language> result = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        for (TranslateController.Language language : TranslateController.getLanguages()) {
            if (supports(provider, language.code) && seen.add(normalized(apiCode(provider, language.code)))) {
                result.add(language);
            }
        }
        String catalog = provider == SharedConfig.TRANSLATE_YANDEX ? YANDEX
                : provider == SharedConfig.TRANSLATE_MICROSOFT ? MICROSOFT
                : provider == SharedConfig.TRANSLATE_DEEPL ? DEEPL : "";
        for (String code : catalog.split(" ")) {
            if (code.isEmpty() || !seen.add(normalized(apiCode(provider, code)))) continue;
            TranslateController.Language language = new TranslateController.Language();
            language.code = apiCode(provider, code);
            language.displayName = displayName(language.code);
            language.ownDisplayName = Locale.forLanguageTag(language.code).getDisplayName(Locale.forLanguageTag(language.code));
            language.q = (language.displayName + " " + language.ownDisplayName + " " + language.code).toLowerCase(Locale.ROOT);
            result.add(language);
        }
        Collator collator = Collator.getInstance(Locale.getDefault());
        result.sort((a, b) -> collator.compare(a.displayName, b.displayName));
        return result;
    }
}
