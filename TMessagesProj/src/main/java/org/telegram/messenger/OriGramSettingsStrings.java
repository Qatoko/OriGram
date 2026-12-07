package org.telegram.messenger;

import android.text.TextUtils;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Client-owned strings, selected by Telegram's language rather than the Android system locale. */
public final class OriGramSettingsStrings {
    private static volatile JSONObject dictionary;
    private static final Pattern DATE = Pattern.compile(
        "(?<!\\p{Nd})(?:\\p{Nd}{4}[./\\-]\\p{Nd}{1,2}[./\\-]\\p{Nd}{1,2}|\\p{Nd}{1,2}[./\\-]\\p{Nd}{1,2}[./\\-]\\p{Nd}{4}|\\p{Nd}{4}年\\s*\\p{Nd}{1,2}月\\s*\\p{Nd}{1,2}日?)(?!\\p{Nd})");
    private static final Pattern RENEWAL = Pattern.compile(
        "(?iu)следующ[а-яё]*\\s+плат[её]ж|следующего платежа|наступн\\p{L}*\\s+платіж|наступн\\p{L}*\\s+плацеж|next payment|date of next payment|extension date|renewal|verlänger|nächste\\p{L}*\\s+zahlung|renouvellement|prochain\\p{L}*\\s+paiement|renovaci[oó]n|pr[oó]ximo pago|renovação|próximo pagamento|rinnovo|prossimo pagamento|verlenging|volgende betaling|yenileme|sonraki ödeme|تجديد|الدفعة التالية|تمدید|پرداخت بعدی|חידוש|התשלום הבא|更新日|次回の支払い|续订|续费|下次付款|續訂|續費|갱신|다음 결제|odnowienie|następna płatność|perpanjangan|pembayaran berikutnya|pembaharuan|bayaran seterusnya|gia hạn|thanh toán tiếp theo|uusiminen|seuraava maksu|förnyelse|nästa betalning|prodloužení|další platba|reînnoire|următoarea plată|uzaytir|keyingi to‘lov|келесі төлем|ұзарту|падаўжэнне|renovació|pròxim pagament|obnova|sljedeće plaćanje|susunod na bayad|renew|megújítás|következő fizetés|athnuachan|íocaíocht eile|fornyelse|neste betaling|обнов[аљ]|следећа уплата|obnovenie|ďalšia platba|புதுப்பித்தல்|அடுத்த கட்டணம்");

    private OriGramSettingsStrings() {
    }

    private static JSONObject dictionary() {
        JSONObject current = dictionary;
        if (current != null) return current;
        synchronized (OriGramSettingsStrings.class) {
            if (dictionary == null) {
                try (InputStream input = ApplicationLoader.applicationContext.getAssets().open("origram/settings_strings.json");
                     ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = input.read(buffer)) != -1) output.write(buffer, 0, n);
                    dictionary = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
                } catch (Exception e) {
                    FileLog.e(e);
                    dictionary = new JSONObject();
                }
            }
            return dictionary;
        }
    }

    private static String resolve(String code, JSONObject translations) {
        if (TextUtils.isEmpty(code)) return null;
        code = code.toLowerCase(Locale.ROOT).replace('-', '_');
        if (translations.optJSONObject(code) != null) return code;
        if (code.equals("zh_hant") || code.startsWith("zh_hant_") || code.equals("zh_hk") || code.equals("zh_mo")) return "zh_tw";
        if (code.equals("zh_hans") || code.startsWith("zh_hans_")) return "zh";
        int separator = code.indexOf('_');
        if (separator > 0) code = code.substring(0, separator);
        switch (code) {
            case "iw": code = "he"; break;
            case "in": code = "id"; break;
            case "tl": code = "fil"; break;
            case "no": code = "nb"; break;
            case "ua": code = "uk"; break;
        }
        return translations.optJSONObject(code) != null ? code : null;
    }

    public static String language() {
        JSONObject translations = dictionary();
        LocaleController controller = LocaleController.getInstance();
        LocaleController.LocaleInfo info = controller.getCurrentLocaleInfo();
        String key = info == null ? null : resolve(info.shortName, translations);
        if (key == null && info != null) key = resolve(info.baseLangCode, translations);
        if (key == null && info != null) key = resolve(info.pluralLangCode, translations);
        if (key == null) {
            Locale locale = controller.getCurrentLocale();
            if (locale != null) key = resolve(locale.toLanguageTag(), translations);
        }
        return key == null ? "en" : key;
    }

    public static String ogText(String key, Object... args) {
        JSONObject translations = dictionary();
        JSONObject localized = translations.optJSONObject(language());
        JSONObject english = translations.optJSONObject("en");
        String value = localized == null ? "" : localized.optString(key, "");
        if (TextUtils.isEmpty(value) && english != null) value = english.optString(key, "");
        if (TextUtils.isEmpty(value)) value = key;
        if (args.length == 0) return value;
        try {
            Locale locale = LocaleController.getInstance().getCurrentLocale();
            return String.format(locale == null ? Locale.ENGLISH : locale, value, args);
        } catch (Exception e) {
            FileLog.e(e);
            return value;
        }
    }

    /** Do not mistake an expiration date or unrelated number for the next renewal. */
    public static String premiumStatus(String status) {
        if (TextUtils.isEmpty(status)) return ogText("subscription_active");
        String plain = status.replaceAll("\\p{Cf}", "");
        if (!RENEWAL.matcher(plain).find()) return ogText("subscription_active");
        Matcher matcher = DATE.matcher(plain);
        String date = null;
        while (matcher.find()) {
            String candidate = matcher.group();
            if (date != null && !date.equals(candidate)) return ogText("subscription_active");
            date = candidate;
        }
        return date == null ? ogText("subscription_active") : ogText("next_payment") + ":\n" + date;
    }
}
