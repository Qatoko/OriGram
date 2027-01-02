package org.telegram.messenger;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.text.TextUtils;
import android.util.SparseArray;

import java.util.HashMap;
import java.util.Iterator;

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
    private static final SparseArray<String> RESOURCE_KEYS = new SparseArray<>();
    private static final HashMap<String, String> NAMED_KEYS = new HashMap<>();
    static {
        register(R.string.OriGramLoadingDevices, "OriGramLoadingDevices", "loading_devices");
        register(R.string.OriGramLoadingWebSessions, "OriGramLoadingWebSessions", "loading_web_sessions");
        register(R.string.OriGramSessionsLoadFailed, "OriGramSessionsLoadFailed", "sessions_load_failed");
        register(R.string.OriGramNoOtherDevices, "OriGramNoOtherDevices", "no_other_devices");
        register(R.string.OriGramNoWebSessions, "OriGramNoWebSessions", "no_web_sessions");
        register(R.string.OriGramPredictiveBackStyle, "OriGramPredictiveBackStyle", "predictive_back_style");
        register(R.string.OriGramPredictiveBackClassic, "OriGramPredictiveBackClassic", "predictive_back_classic");
        register(R.string.OriGramStyleInstalled, "OriGramStyleInstalled", "style_installed");
        register(R.string.OriGramMapStyleAuto, "OriGramMapStyleAuto", "map_style_auto");
        register(R.string.OriGramMapStyle, "OriGramMapStyle", "map_style");
        register(R.string.OriGramChooseLocation, "OriGramChooseLocation", "choose_location");
        register(R.string.OriGramIconDark, "OriGramIconDark", "icon_dark");
        register(R.string.OriGramIconLight, "OriGramIconLight", "icon_light");
        register(R.string.OriGramIconSky, "OriGramIconSky", "icon_sky");
        register(R.string.OriGramIconKraft, "OriGramIconKraft", "icon_kraft");
        register(R.string.OriGramIconPaper, "OriGramIconPaper", "icon_paper");
        register(R.string.OriGramIconShadow, "OriGramIconShadow", "icon_shadow");
        register(R.string.OriGramIconRetro, "OriGramIconRetro", "icon_retro");
        register(R.string.OriGramIconVintage, "OriGramIconVintage", "icon_vintage");
        register(R.string.OriGramSystemIcon, "OriGramSystemIcon", "system_icon");
        register(R.string.OriGramSystemIconInfo, "OriGramSystemIconInfo", "system_icon_info");
        register(R.string.OriGramSystemIconConfirm, "OriGramSystemIconConfirm", "icon_confirm");
        register(R.string.OriGramSystemIconDownload, "OriGramSystemIconDownload", "download_apk");
        register(R.string.OriGramSystemIconSearching, "OriGramSystemIconSearching", "apk_searching");
        register(R.string.OriGramSystemIconDownloading, "OriGramSystemIconDownloading", "apk_downloading");
        register(R.string.OriGramSystemIconChecking, "OriGramSystemIconChecking", "apk_checking");
        register(R.string.OriGramSystemIconUnavailable, "OriGramSystemIconUnavailable", "icon_unavailable");
        register(R.string.OriGramSystemIconNoChannel, "OriGramSystemIconNoChannel", "apk_no_channel");
        register(R.string.OriGramSystemIconInvalid, "OriGramSystemIconInvalid", "apk_invalid");
        register(R.string.OriGramSystemIconDownloadFailed, "OriGramSystemIconDownloadFailed", "apk_failed");
        register(R.string.OriGramUpdateDownloading, "OriGramUpdateDownloading", "update_downloading");
        register(R.string.OriGramUpdateCheck, "OriGramUpdateCheck", "check_updates");
        register(R.string.OriGramUpdateCurrent, "OriGramUpdateCurrent", "update_current");
        register(R.string.OriGramUpdateAvailable, "OriGramUpdateAvailable", "update_available");
        register(R.string.OriGramUpdateChecking, "OriGramUpdateChecking", "update_checking");
        register(R.string.OriGramUpdateStatusError, "OriGramUpdateStatusError", "updates_not_found");
        register(R.string.OriGramUpdateInstalledVersion, "OriGramUpdateInstalledVersion", "installed_version");
        register(R.string.OriGramUpdateTitle, "OriGramUpdateTitle", "update_title");
        register(R.string.OriGramUpdateNotAvailable, "OriGramUpdateNotAvailable", "update_not_available");
        register(R.string.OriGramUpdateCheckFailed, "OriGramUpdateCheckFailed", "update_check_failed");
        register(R.string.OriGramUpdatePreserve, "OriGramUpdatePreserve", "update_preserve");
        register(R.string.OriGramUpdateFallback, "OriGramUpdateFallback", "update_fallback");
        register(R.string.OriGramCustomIcon, "OriGramCustomIcon", "icon_custom");
        register(R.string.OriGramCustomIconNotImplemented, "OriGramCustomIconNotImplemented", "icon_custom_soon");
        register(R.string.OriGramCustomIconPickerFailed, "OriGramCustomIconPickerFailed", "icon_picker_failed");
        register(R.string.OriGramDownloadSpeed, "OriGramDownloadSpeed", "speed");
        register(R.string.OriGramDownloadRemaining, "OriGramDownloadRemaining", "remaining");
        register(R.string.OriGramUpdateChanges, "OriGramUpdateChanges", "version_changes");
        register(R.string.OriGramUpdateAllVersions, "OriGramUpdateAllVersions", "all_versions");
        register(R.string.OriGramUpdateVersionsSoon, "OriGramUpdateVersionsSoon", "versions_soon");
        register(R.string.OriGramUpdateHide, "OriGramUpdateHide", "hide");
        register(R.string.OriGramUpdateInstall, "OriGramUpdateInstall", "update");
        register(R.string.OriGramBackgroundDownloads, "OriGramBackgroundDownloads", "background_downloads");
        register(R.string.OriGramBackgroundDownloadInfo, "OriGramBackgroundDownloadInfo", "background_download_info");
        register(R.string.OriGramBackgroundDownloadPause, "OriGramBackgroundDownloadPause", "background_download_pause");
        register(R.string.OriGramBackgroundDownloadProgress, "OriGramBackgroundDownloadProgress", "background_download_progress");
        register(R.string.OriGramStreamCompactHint, "OriGramStreamCompactHint", "stream_compact_hint");
        register(R.string.OriGramDraftCleanupTitle, "OriGramDraftCleanupTitle", "draft_cleanup_title");
        register(R.string.OriGramDraftCleanupEmpty, "OriGramDraftCleanupEmpty", "draft_cleanup_empty");
        register(R.string.OriGramDraftCleanupLoading, "OriGramDraftCleanupLoading", "draft_cleanup_loading");
        register(R.string.OriGramDraftCleanupConfirm, "OriGramDraftCleanupConfirm", "draft_cleanup_confirm");
        register(R.string.OriGramDraftCleanupScope, "OriGramDraftCleanupScope", "draft_cleanup_scope");
        register(R.string.OriGramDraftCleanupRemoved, "OriGramDraftCleanupRemoved", "draft_cleanup_removed");
        register(R.string.OriGramSpeakMessage, "OriGramSpeakMessage", "speak_message");
        register(R.string.OriGramStopSpeech, "OriGramStopSpeech", "stop_speech");
        register(R.string.OriGramSpeechUnavailable, "OriGramSpeechUnavailable", "speech_unavailable");
        // Interactive message actions also survive locale-filtered APKs.
        register(R.string.OriGramFirstMessage, "OriGramFirstMessage", "first_message");
        register(R.string.OriGramDownloadPack, "OriGramDownloadPack", "download_pack");
        register(R.string.OriGramPackExportProgress, "OriGramPackExportProgress", "pack_export_progress");
        register(R.string.OriGramPackExportWriting, "OriGramPackExportWriting", "pack_export_writing");
        register(R.string.OriGramPackExportSaved, "OriGramPackExportSaved", "pack_export_saved");
        register(R.string.OriGramPackExportFailed, "OriGramPackExportFailed", "pack_export_failed");
        register(R.string.OriGramInlineCurrencyLoading, "OriGramInlineCurrencyLoading", "inline_currency_loading");
        register(R.string.OriGramInlineCurrencyUnavailable, "OriGramInlineCurrencyUnavailable", "inline_currency_unavailable");
        register(R.string.OriGramInlineCurrencySource, "OriGramInlineCurrencySource", "inline_currency_source");
        register(R.string.OriGramInlineActionsSettings, "OriGramInlineActionsSettings", "inline_actions_settings");
        register(R.string.OriGramInlineCurrencySetting, "OriGramInlineCurrencySetting", "inline_currency_setting");
        register(R.string.OriGramInlineCurrencySample, "OriGramInlineCurrencySample", "inline_currency_sample");
        register(R.string.OriGramInlineUnitsSetting, "OriGramInlineUnitsSetting", "inline_units_setting");
        register(R.string.OriGramInlineMathSetting, "OriGramInlineMathSetting", "inline_math_setting");
        register(R.string.OriGramInlineTimeZoneSetting, "OriGramInlineTimeZoneSetting", "inline_time_zone_setting");
        register(R.string.OriGramInlineTimeZoneToday, "OriGramInlineTimeZoneToday", "inline_time_zone_today");
        register(R.string.OriGramInlineTimeZoneInvalid, "OriGramInlineTimeZoneInvalid", "inline_time_zone_invalid");
        // Drawer strings must follow the in-app language even in locale-filtered APKs.
        register(R.string.OriGramDrawerTitle, "OriGramDrawerTitle", "drawer_resource_title");
        register(R.string.OriGramDrawerAddActions, "OriGramDrawerAddActions", "drawer_resource_add_actions");
        register(R.string.OriGramDrawerHideAction, "OriGramDrawerHideAction", "drawer_resource_hide_action");
        register(R.string.OriGramDrawerHorizontalCaptions, "OriGramDrawerHorizontalCaptions", "drawer_resource_horizontal_captions");
        register(R.string.OriGramDrawerSide, "OriGramDrawerSide", "drawer_resource_side");
        register(R.string.OriGramDrawerLeft, "OriGramDrawerLeft", "drawer_resource_left");
        register(R.string.OriGramDrawerRight, "OriGramDrawerRight", "drawer_resource_right");
        register(R.string.OriGramDrawerBoth, "OriGramDrawerBoth", "drawer_resource_both");
        register(R.string.OriGramDrawerEdgeGesture, "OriGramDrawerEdgeGesture", "drawer_resource_edge_gesture");
        register(R.string.OriGramDrawerRecentChats, "OriGramDrawerRecentChats", "drawer_resource_recent_chats");
        register(R.string.OriGramDrawerRecentOff, "OriGramDrawerRecentOff", "drawer_resource_recent_off");
        register(R.string.OriGramDrawerPinnedChats, "OriGramDrawerPinnedChats", "drawer_resource_pinned_chats");
        register(R.string.OriGramDrawerAddChat, "OriGramDrawerAddChat", "drawer_resource_add_chat");
        register(R.string.OriGramDrawerUnavailableChat, "OriGramDrawerUnavailableChat", "drawer_resource_unavailable_chat");
        register(R.string.OriGramDrawerUnreadChats, "OriGramDrawerUnreadChats", "drawer_resource_unread_chats");
        register(R.string.OriGramDrawerSplit, "OriGramDrawerSplit", "drawer_resource_split");
        register(R.string.OriGramDrawerMarkedUnread, "OriGramDrawerMarkedUnread", "drawer_resource_marked_unread");
        register(R.string.OriGramDrawerLeftPanel, "OriGramDrawerLeftPanel", "drawer_resource_left_panel");
        register(R.string.OriGramDrawerRightPanel, "OriGramDrawerRightPanel", "drawer_resource_right_panel");
        register(R.string.OriGramDrawerMoveHint, "OriGramDrawerMoveHint", "drawer_resource_move_hint");
        register(R.string.OriGramDrawerProfileSide, "OriGramDrawerProfileSide", "drawer_resource_profile_side");
        register(R.string.OriGramDrawerPinShortcut, "OriGramDrawerPinShortcut", "drawer_resource_pin_shortcut");
        register(R.string.OriGramDrawerUnpinShortcut, "OriGramDrawerUnpinShortcut", "drawer_resource_unpin_shortcut");
        register(R.string.OriGramDrawerForgetRecent, "OriGramDrawerForgetRecent", "drawer_resource_forget_recent");
        register(R.string.OriGramDrawerClearHistory, "OriGramDrawerClearHistory", "drawer_resource_clear_history");
        register(R.string.OriGramDrawerDraftChats, "OriGramDrawerDraftChats", "drawer_resource_draft_chats");
        register(R.string.OriGramDrawerDraftInventory, "OriGramDrawerDraftInventory", "drawer_resource_draft_inventory");
        register(R.string.OriGramDrawerMoveLeft, "OriGramDrawerMoveLeft", "drawer_resource_move_left");
        register(R.string.OriGramDrawerMoveRight, "OriGramDrawerMoveRight", "drawer_resource_move_right");
        register(R.string.OriGramDrawerProfileStyle, "OriGramDrawerProfileStyle", "drawer_resource_profile_style");
        register(R.string.OriGramDrawerProfileLarge, "OriGramDrawerProfileLarge", "drawer_resource_profile_large");
        register(R.string.OriGramDrawerProfileCompact, "OriGramDrawerProfileCompact", "drawer_resource_profile_compact");
        register(R.string.OriGramDrawerMutedStatus, "OriGramDrawerMutedStatus", "drawer_resource_muted_status");
        register(R.string.OriGramDrawerHasDraft, "OriGramDrawerHasDraft", "drawer_resource_has_draft");
        register(R.string.OriGramDrawerIndicators, "OriGramDrawerIndicators", "drawer_resource_indicators");
        register(R.string.OriGramDrawerUnreadIndicator, "OriGramDrawerUnreadIndicator", "drawer_resource_unread_indicator");
        register(R.string.OriGramDrawerMuteIndicator, "OriGramDrawerMuteIndicator", "drawer_resource_mute_indicator");
        register(R.string.OriGramDrawerDraftIndicator, "OriGramDrawerDraftIndicator", "drawer_resource_draft_indicator");
        register(R.string.OriGramDrawerRememberSections, "OriGramDrawerRememberSections", "drawer_resource_remember_sections");
        register(R.string.OriGramDrawerBlockMaximum, "OriGramDrawerBlockMaximum", "drawer_resource_block_maximum");
        register(R.string.OriGramDrawerAddBlock, "OriGramDrawerAddBlock", "drawer_resource_add_block");
        register(R.string.OriGramDrawerAddItem, "OriGramDrawerAddItem", "drawer_resource_add_item");
    }

    private static void register(int id, String resourceName, String key) {
        RESOURCE_KEYS.put(id, key);
        NAMED_KEYS.put(resourceName, key);
    }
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
                JSONObject merged = new JSONObject();
                for (String file : new String[] {"settings_strings.json", "update_strings.json", "icon_strings.json", "map_strings.json", "gallery_strings.json", "icon_pack_strings.json", "emoji_pack_strings.json", "system_font_strings.json", "voice_effect_strings.json"}) {
                    try (InputStream input = ApplicationLoader.applicationContext.getAssets().open("origram/" + file);
                         ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[8192];
                        int n;
                        while ((n = input.read(buffer)) != -1) output.write(buffer, 0, n);
                        JSONObject category = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
                        Iterator<String> languages = category.keys();
                        while (languages.hasNext()) {
                            String language = languages.next();
                            JSONObject target = merged.optJSONObject(language);
                            if (target == null) {
                                target = new JSONObject();
                                merged.put(language, target);
                            }
                            JSONObject source = category.getJSONObject(language);
                            Iterator<String> keys = source.keys();
                            while (keys.hasNext()) {
                                String key = keys.next();
                                target.put(key, source.getString(key));
                            }
                        }
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                }
                dictionary = merged;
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
        LocaleController controller = LocaleController.getInstance();
        return language(controller.getCurrentLocaleInfo(), controller.getCurrentLocale(), dictionary());
    }

    /** Keep Telegram's size formatting while localizing the units in OriGram UI. */
    public static String formatFileSize(long bytes) {
        String value = AndroidUtilities.formatFileSize(bytes);
        if (!"ru".equals(language())) return value;
        return value.replace(" GB", " ГБ").replace(" MB", " МБ")
            .replace(" KB", " КБ").replace(" B", " Б");
    }

    private static String language(LocaleController.LocaleInfo info, Locale locale, JSONObject translations) {
        String key = info == null ? null : resolve(info.shortName, translations);
        if (key == null && info != null) key = resolve(info.baseLangCode, translations);
        if (key == null && info != null) key = resolve(info.pluralLangCode, translations);
        if (key == null) {
            if (locale != null) key = resolve(locale.toLanguageTag(), translations);
        }
        return key == null ? "en" : key;
    }

    private static String lookup(String key, String language, JSONObject translations) {
        JSONObject localized = translations.optJSONObject(language);
        JSONObject english = translations.optJSONObject("en");
        String value = localized == null ? "" : localized.optString(key, "");
        if (TextUtils.isEmpty(value) && english != null) value = english.optString(key, "");
        return TextUtils.isEmpty(value) ? null : value;
    }

    // Client dictionary overrides are independent of Telegram's generated localization tables.
    // Android XML must be tried only after those tables: localeFilters can remove its translations.
    static String getResourceText(String name, int res, LocaleController.LocaleInfo info, Locale locale) {
        String key = res != 0 ? RESOURCE_KEYS.get(res) : null;
        if (key == null && name != null && name.startsWith("OriGram")) key = NAMED_KEYS.get(name);
        if (key != null) {
            JSONObject translations = dictionary();
            String language = language(info, locale, translations);
            String value = lookup(key, language, translations);
            if ("update_fallback".equals(key) && value != null) {
                String sky = lookup("icon_sky", language, translations);
                if (sky != null) return String.format(Locale.ROOT, value, sky);
            } else if (value != null) {
                return value;
            }
        }
        return null;
    }

    static String getClientXmlText(String name, int res, Locale locale) {
        Context context = ApplicationLoader.applicationContext;
        if (context == null || (res == 0 && (name == null || !name.startsWith("OriGram")))) return null;
        try {
            Resources resources = context.getResources();
            int id = res;
            if (id == 0) id = resources.getIdentifier(name, "string", context.getPackageName());
            if (id == 0 || !resources.getResourceEntryName(id).startsWith("OriGram")
                    || !"string".equals(resources.getResourceTypeName(id))) return null;
            if (locale != null && !locale.equals(resources.getConfiguration().locale)) {
                Configuration config = new Configuration(resources.getConfiguration());
                config.setLocale(locale);
                resources = context.createConfigurationContext(config).getResources();
            }
            return resources.getString(id);
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }

    public static String ogText(String key, Object... args) {
        String language = language();
        String value = lookup(key, language, dictionary());
        if (value == null) value = key;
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
        if (date == null) return ogText("subscription_active");
        String summary = ogText("next_payment") + ":\n" + date;
        int remaining = daysUntilPayment(date);
        return remaining < 0 ? summary : summary + " (" + LocaleController.formatPluralString("Days", remaining) + ")";
    }

    /** Compare calendar dates in the device time zone, not elapsed 24-hour periods. */
    private static int daysUntilPayment(String date) {
        try {
            String[] parts = date.split("\\P{Nd}+");
            if (parts.length != 3) return -1;
            int first = Integer.parseInt(parts[0]);
            int second = Integer.parseInt(parts[1]);
            int third = Integer.parseInt(parts[2]);
            int year, month, day;
            if (parts[0].length() == 4) {
                year = first;
                month = second;
                day = third;
            } else {
                year = third;
                Locale locale = LocaleController.getInstance().getCurrentLocale();
                java.text.DateFormat format = java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT,
                    locale == null ? Locale.ENGLISH : locale);
                String pattern = format instanceof java.text.SimpleDateFormat
                    ? ((java.text.SimpleDateFormat) format).toPattern() : "d/M/y";
                boolean monthFirst = second > 12 || (first <= 12 && pattern.indexOf('M') >= 0
                    && pattern.indexOf('d') >= 0 && pattern.indexOf('M') < pattern.indexOf('d'));
                month = monthFirst ? first : second;
                day = monthFirst ? second : first;
            }
            java.util.Calendar local = new java.util.GregorianCalendar();
            java.util.TimeZone utc = java.util.TimeZone.getTimeZone("UTC");
            java.util.Calendar today = new java.util.GregorianCalendar(utc);
            today.clear();
            today.set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH),
                local.get(java.util.Calendar.DAY_OF_MONTH));
            java.util.Calendar payment = new java.util.GregorianCalendar(utc);
            payment.clear();
            payment.setLenient(false);
            payment.set(year, month - 1, day);
            long days = (payment.getTimeInMillis() - today.getTimeInMillis()) / 86_400_000L;
            return days >= 0 && days <= Integer.MAX_VALUE ? (int) days : -1;
        } catch (IllegalArgumentException e) {
            return -1;
        }
    }
}
