/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Base64;
import android.webkit.WebView;

import androidx.annotation.IntDef;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.content.pm.ShortcutManagerCompat;

import org.json.JSONObject;
import org.telegram.utils.proxy.ProxySettings;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.InputSerializedData;
import org.telegram.tgnet.OutputSerializedData;
import org.telegram.tgnet.SerializedData;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.SwipeGestureSettingsView;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.io.RandomAccessFile;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class SharedConfig {

    public static boolean isOriGramDeveloperMode() {
        return ApplicationLoader.applicationContext != null &&
            ApplicationLoader.applicationContext.getSharedPreferences("origram_developer", android.content.Context.MODE_PRIVATE)
                .getBoolean("enabled", false);
    }

    public static void setOriGramDeveloperMode(boolean enabled) {
        ApplicationLoader.applicationContext.getSharedPreferences("origram_developer", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", enabled).apply();
    }

    /**
     * V2: Ping and check time serialized
     */
    private final static int PROXY_SCHEMA_V2 = 2;
    private final static int PROXY_SCHEMA_V3 = 3;
    private final static int PROXY_CURRENT_SCHEMA_VERSION = PROXY_SCHEMA_V3;

    public final static int PASSCODE_TYPE_PIN = 0,
            PASSCODE_TYPE_PASSWORD = 1;
    private static int legacyDevicePerformanceClass = -1;

    public static boolean loopStickers() {
        return LiteMode.isEnabled(LiteMode.FLAG_ANIMATED_STICKERS_CHAT);
    }

    public static boolean readOnlyStorageDirAlertShowed;

    public static void checkSdCard(File file) {
        if (file == null || SharedConfig.storageCacheDir == null || readOnlyStorageDirAlertShowed) {
            return;
        }
        if (file.getPath().startsWith(SharedConfig.storageCacheDir)) {
            AndroidUtilities.runOnUIThread(() -> {
                if (readOnlyStorageDirAlertShowed) {
                    return;
                }
                BaseFragment fragment = LaunchActivity.getLastFragment();
                if (fragment != null && fragment.getParentActivity() != null) {
                    SharedConfig.storageCacheDir = null;
                    SharedConfig.saveConfig();
                    ImageLoader.getInstance().checkMediaPaths(() -> {

                    });

                    readOnlyStorageDirAlertShowed = true;
                    AlertDialog.Builder dialog = new AlertDialog.Builder(fragment.getParentActivity());
                    dialog.setTitle(LocaleController.getString(R.string.SdCardError));
                    dialog.setSubtitle(LocaleController.getString(R.string.SdCardErrorDescription));
                    dialog.setPositiveButton(LocaleController.getString(R.string.DoNotUseSDCard), (dialog1, which) -> {

                    });
                    Dialog dialogFinal = dialog.create();
                    dialogFinal.setCanceledOnTouchOutside(false);
                    dialogFinal.show();
                }
            });
        }
    }

    static Boolean allowPreparingHevcPlayers;

    public static boolean allowPreparingHevcPlayers() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            return false;
        }
        if (allowPreparingHevcPlayers == null) {
            int codecCount = MediaCodecList.getCodecCount();
            int maxInstances = 0;
            int capabilities = 0;

            for (int i = 0; i < codecCount; i++) {
                MediaCodecInfo codecInfo = MediaCodecList.getCodecInfoAt(i);
                if (codecInfo.isEncoder()) {
                    continue;
                }

                boolean found = false;
                for (int k = 0; k < codecInfo.getSupportedTypes().length; k++) {
                    if (codecInfo.getSupportedTypes()[k].contains("video/hevc")) {
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    continue;
                }
                capabilities = codecInfo.getCapabilitiesForType("video/hevc").getMaxSupportedInstances();
                if (capabilities > maxInstances) {
                    maxInstances = capabilities;
                }
            }
            allowPreparingHevcPlayers = maxInstances >= 8;
        }
        return allowPreparingHevcPlayers;
    }

    public static void togglePaymentByInvoice() {
        payByInvoice = !payByInvoice;
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE)
                .edit()
                .putBoolean("payByInvoice", payByInvoice)
                .apply();
    }

    public static void toggleSurfaceInStories() {
        useSurfaceInStories = !useSurfaceInStories;
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE)
                .edit()
                .putBoolean("useSurfaceInStories", useSurfaceInStories)
                .apply();
    }

    public static void togglePhotoViewerBlur() {
        photoViewerBlur = !photoViewerBlur;
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE)
                .edit()
                .putBoolean("photoViewerBlur", photoViewerBlur)
                .apply();
    }

    private static String goodHevcEncoder;
    private static HashSet<String> hevcEncoderWhitelist = new HashSet<>();
    static {
        hevcEncoderWhitelist.add("c2.exynos.hevc.encoder");
        hevcEncoderWhitelist.add("OMX.Exynos.HEVC.Encoder".toLowerCase());
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    public static String findGoodHevcEncoder() {
        if (goodHevcEncoder == null) {
            int codecCount = MediaCodecList.getCodecCount();
            for (int i = 0; i < codecCount; i++) {
                MediaCodecInfo codecInfo = MediaCodecList.getCodecInfoAt(i);
                if (!codecInfo.isEncoder()) {
                    continue;
                }

                for (int k = 0; k < codecInfo.getSupportedTypes().length; k++) {
                    if (codecInfo.getSupportedTypes()[k].contains("video/hevc") && codecInfo.isHardwareAccelerated() && isWhitelisted(codecInfo)) {
                        return goodHevcEncoder = codecInfo.getName();
                    }
                }
            }
            goodHevcEncoder = "";
        }
        return TextUtils.isEmpty(goodHevcEncoder) ? null : goodHevcEncoder;
    }

    private static boolean isWhitelisted(MediaCodecInfo codecInfo) {
        if (BuildVars.DEBUG_PRIVATE_VERSION) {
            return true;
        }
        return hevcEncoderWhitelist.contains(codecInfo.getName().toLowerCase());
    }

    @Retention(RetentionPolicy.SOURCE)
    @IntDef({
            PASSCODE_TYPE_PIN,
            PASSCODE_TYPE_PASSWORD
    })
    public @interface PasscodeType {}

    public final static int SAVE_TO_GALLERY_FLAG_PEER = 1;
    public final static int SAVE_TO_GALLERY_FLAG_GROUP = 2;
    public final static int SAVE_TO_GALLERY_FLAG_CHANNELS = 4;

    @PushListenerController.PushType
    public static int pushType = PushListenerController.PUSH_TYPE_FIREBASE;
    public static String pushString = "";
    public static String pushStringStatus = "";
    public static long pushStringGetTimeStart;
    public static long pushStringGetTimeEnd;
    public static boolean pushStatSent;
    public static byte[] pushAuthKey;
    public static byte[] pushAuthKeyId;
    public static boolean forceForumTabs;
    public static boolean frameMetricsEnabled;

    public static String directShareHash;

    @PasscodeType
    public static int passcodeType;
    public static String passcodeHash = "";
    public static long passcodeRetryInMs;
    public static long lastUptimeMillis;
    public static int badPasscodeTries;
    public static byte[] passcodeSalt = new byte[0];
    public static boolean appLocked;
    public static int autoLockIn = 60 * 60;

    public static boolean saveIncomingPhotos;
    public static boolean allowScreenCapture;
    public static int lastPauseTime;
    public static boolean isWaitingForPasscodeEnter;
    public static boolean useFingerprintLock = true;
    public static boolean useFaceLock = true;
    public static int suggestStickers;
    public static boolean suggestAnimatedEmoji;
    public static int keepMedia = CacheByChatsController.KEEP_MEDIA_ONE_MONTH; //deprecated
    public static int lastKeepMediaCheckTime;
    public static int lastLogsCheckTime;
    public static int textSelectionHintShows;
    public static int scheduledOrNoSoundHintShows;
    public static long scheduledOrNoSoundHintSeenAt;
    public static int scheduledHintShows;
    public static long scheduledHintSeenAt;
    public static int lockRecordAudioVideoHint;
    public static boolean forwardingOptionsHintShown, replyingOptionsHintShown;
    public static boolean searchMessagesAsListUsed;
    public static boolean stickersReorderingHintUsed;
    public static int dayNightWallpaperSwitchHint;
    public static boolean storyReactionsLongPressHint;
    public static boolean storiesIntroShown;
    public static boolean disableVoiceAudioEffects;
    public static boolean forceDisableTabletMode;
    public static boolean updateStickersOrderOnSend = true;
    public static boolean useSurfaceInStories;
    public static boolean photoViewerBlur = true;
    public static boolean payByInvoice;
    public static int stealthModeSendMessageConfirm = 2;
    private static int lastLocalId = -210000;
    public static boolean walletUseFingerprintLock = true;

    public static String storageCacheDir;

    private static String passportConfigJson = "";
    private static HashMap<String, String> passportConfigMap;
    public static int passportConfigHash;

    private static boolean configLoaded;
    private static final Object sync = new Object();
    private static final Object localIdSync = new Object();

//    public static int saveToGalleryFlags;
    public static int mapPreviewType = 2;
    public static int searchEngineType = 0;
    public static String searchEngineCustomURLQuery, searchEngineCustomURLAutocomplete;
    public static boolean chatBubbles = Build.VERSION.SDK_INT >= 30;
    public static boolean raiseToSpeak = false;
    public static boolean raiseToListen = true;
    public static boolean nextMediaTap = true;
    public static boolean recordViaSco = false;
    public static boolean adaptableColorInBrowser = true;
    public static boolean onlyLocalInstantView = false;
    public static boolean directShare = true;
    public static boolean inappCamera = true;
    public static boolean noSoundHintShowed = false;
    public static boolean streamMedia = true;
    public static boolean streamAllVideo = false;
    public static boolean streamMkv = false;
    public static boolean saveStreamMedia = true;
    public static boolean pauseMusicOnRecord = false;
    public static boolean pauseMusicOnMedia = false;
    public static boolean compactMode = false;
    private static volatile int oriGramUnreadPriority;
    private static volatile boolean oriGramReverseDialogOrder, oriGramUnreadUnmutedOnly = true;
    private static volatile boolean oriGramSenderAvatars;
    private static volatile boolean oriGramOnlineIndicator = true;
    private static volatile int oriGramFolderMode;
    private static volatile boolean oriGramCompactFolders;
    private static volatile boolean oriGramFolderCounterVisible = true;
    private static volatile boolean oriGramFolderCounterUnmutedOnly;
    private static volatile boolean oriGramLoopFolders;
    private static volatile boolean oriGramHideAllChats;
    private static volatile boolean oriGramQuickArchive, oriGramPreventSwipeUnarchive;
    private static volatile boolean oriGramArchiveInFolderMenu;

    // Value 3 belonged to the removed no-preview mode; never reuse it.
    public static final int BACK_TELEGRAM = 0, BACK_CLASSIC = 2, BACK_BOOK = 4,
            BACK_DEPTH = 10, BACK_VERTICAL = 11, BACK_LIQUID = 12, BACK_CUBE = 13, BACK_SPACE = 14;
    // Values 8, 9 and 15 are retired; never reuse them.
    public static final int BACK_PARALLAX = BACK_CLASSIC;
    public static final int TRANSITION_ENTER = 0, TRANSITION_EXIT = 1, TRANSITION_SYSTEM = 2;
    private static volatile int oriGramEnterStyle = BACK_PARALLAX, oriGramExitStyle = BACK_PARALLAX, oriGramSystemStyle = BACK_TELEGRAM;

    // Compatibility for callers that set the former global style.
    public static int getOriGramBackStyle() { return oriGramEnterStyle; }
    public static void setOriGramBackStyle(int style) {
        setOriGramCustomTransition(TRANSITION_ENTER, style);
        setOriGramCustomTransition(TRANSITION_EXIT, style);
        setOriGramCustomTransition(TRANSITION_SYSTEM, style);
    }
    private static int normalizeOriGramBackStyle(int style) {
        // Retired styles fall back to Parallax.
        return style == BACK_TELEGRAM || style == BACK_PARALLAX || style == BACK_BOOK || style == BACK_DEPTH
                || style == BACK_VERTICAL || style == BACK_LIQUID || style == BACK_CUBE || style == BACK_SPACE
                ? style : BACK_PARALLAX;
    }

    public static int[] oriGramTransitionStyles() {
        return new int[]{BACK_TELEGRAM, BACK_PARALLAX, BACK_DEPTH, BACK_VERTICAL, BACK_BOOK, BACK_LIQUID, BACK_CUBE, BACK_SPACE};
    }

    public static int getOriGramCustomTransition(int scope) {
        switch (scope) {
            case TRANSITION_ENTER: return oriGramEnterStyle;
            case TRANSITION_EXIT: return oriGramExitStyle;
            case TRANSITION_SYSTEM: return oriGramSystemStyle;
            default: throw new IllegalArgumentException("Invalid transition scope");
        }
    }

    public static void setOriGramCustomTransition(int scope, int style) {
        style = normalizeOriGramBackStyle(style);
        final String key;
        switch (scope) {
            case TRANSITION_ENTER: oriGramEnterStyle = style; key = "oriGramEnterStyle"; break;
            case TRANSITION_EXIT: oriGramExitStyle = style; key = "oriGramExitStyle"; break;
            case TRANSITION_SYSTEM: oriGramSystemStyle = style; key = "oriGramSystemStyle"; break;
            default: throw new IllegalArgumentException("Invalid transition scope");
        }
        MessagesController.getGlobalMainSettings().edit().putInt(key, style).apply();
    }

    public static int resolveOriGramTransitionStyle(boolean forward) {
        return getOriGramCustomTransition(forward ? TRANSITION_ENTER : TRANSITION_EXIT);
    }

    public static int resolveOriGramSystemTransitionStyle() {
        return oriGramSystemStyle;
    }

    public static boolean isOriGramArchiveInFolderMenu() { return oriGramArchiveInFolderMenu; }
    public static void setOriGramArchiveInFolderMenu(boolean enabled) {
        oriGramArchiveInFolderMenu = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramArchiveInFolderMenu", enabled).apply();
    }

    public static boolean isOriGramQuickArchive() { return oriGramQuickArchive; }
    public static void setOriGramQuickArchive(boolean enabled) {
        oriGramQuickArchive = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramQuickArchive", enabled).apply();
    }

    public static boolean isOriGramPreventSwipeUnarchive() { return oriGramPreventSwipeUnarchive; }
    public static void setOriGramPreventSwipeUnarchive(boolean enabled) {
        oriGramPreventSwipeUnarchive = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramPreventSwipeUnarchive", enabled).apply();
    }
    public static final int AVATAR_TAP_DEFAULT = 0, AVATAR_TAP_PROFILE = 1, AVATAR_TAP_PREVIEW = 2;
    private static volatile int oriGramAvatarTapAction;

    public static int getOriGramAvatarTapAction() { return oriGramAvatarTapAction; }
    public static void setOriGramAvatarTapAction(int action) {
        oriGramAvatarTapAction = Math.max(AVATAR_TAP_DEFAULT, Math.min(AVATAR_TAP_PREVIEW, action));
        MessagesController.getGlobalMainSettings().edit().putInt("oriGramAvatarTapAction", oriGramAvatarTapAction).apply();
    }
    private static volatile int oriGramFolderSelectorStyle;
    public static final int FOLDER_SELECTOR_FILL = 0, FOLDER_SELECTOR_OUTLINE = 1, FOLDER_SELECTOR_LINE = 2,
            FOLDER_SELECTOR_FILL_OUTLINE = 3;
    private static volatile int oriGramFolderNamePosition = OriGramFolderLayout.RIGHT;
    private static volatile int oriGramFolderCounterPosition = OriGramFolderLayout.RIGHT;
    public enum MessageOption {
        GOOGLE_FALLBACK("google_fallback"),
        CLEAN_LINKS("clean_tracking_links"),
        ZALGO("hide_zalgo"),
        INLINE_CURRENCY("inline_currency"),
        INLINE_UNITS("inline_units"),
        INLINE_MATH("inline_math"),
        INLINE_TIME_ZONES("inline_time_zones"),
        REVEAL_TEXT_SPOILERS("reveal_text_spoilers"),
        REVEAL_MEDIA_SPOILERS("reveal_media_spoilers"),
        SHOW_MEDIA_SIZE("show_media_size"),
        HIDE_TRENDING("hide_trending"),
        HIDE_GREETING_STICKER("hide_greeting_sticker"),
        HIDE_AI_EDITOR("hide_ai_editor"),
        HIDE_MESSAGE_SUMMARY("hide_message_summary"),
        HIDE_IV_SUMMARY("hide_iv_summary"),
        MANUAL_WIDGET_LAUNCH("manual_widget_launch"),
        HIDE_SPONSORED_MESSAGES("hide_sponsored_messages"),
        KEEP_POSITION("keep_chat_position"),
        REVERSE_MESSAGE_HISTORY("reverse_message_history"),
        SELECT_MESSAGE_RANGE("select_message_range"),
        NO_PREVIEWS("no_link_previews"),
        DISMISS_KEYBOARD("keyboard_on_scroll"),
        COMPOSER_INERTIA("composer_input_scroll_inertia"),
        COMPOSER_KEEP_CARET("composer_keep_caret"),
        COMPOSER_CURSOR_ARROW("composer_cursor_arrow"),
        COMPOSER_REMEMBER_POSITION("composer_remember_position"),
        COMPOSER_UNDO("composer_undo"),
        COMPOSER_CALCULATOR("composer_calculator"),
        COMPOSER_EDIT_DRAFTS("composer_edit_drafts"),
        COMPOSER_QUICK_MEDIA("composer_quick_media"),
        VOLUME_KEY_PLAYBACK("volume_key_playback"),
        DIALOG_ACTIVITY_STATUS("dialog_activity_status"),
        NO_TAILS("no_bubble_tails"),
        FORWARD_DATE("original_forward_date"),
        LARGE_REACTION_EFFECTS("large_reaction_effects"),
        EDITED_ICON("edited_message_icon"),
        POLL_RESULTS("available_poll_results"),
        EXACT_COUNTS("exact_counts"),
        POST_FORWARD_COUNT("post_forward_count"),
        POST_REACTION_TOTAL("post_reaction_total"),
        POST_REACTION_MULTIPLE_TYPES("post_reaction_multiple_types"),
        POST_REACTION_PAID("post_reaction_paid"),
        RELATIVE_SEEN("relative_last_seen"),
        HEADER_REGULAR_TITLE("header_regular_title"),
        COMPOSER_FLOATING_DRAFTS("composer_floating_drafts"),
        HEADER_SWIPE_HORIZONTAL("header_swipe_horizontal"),
        HEADER_SWIPE_DOWN("header_swipe_down"),
        HEADER_SWIPE_DOWN_SEARCH("header_swipe_down_search"),
        HEADER_SWIPE_RECENT("header_swipe_recent"),
        HEADER_SWIPE_REVERSE("header_swipe_reverse"),
        HEADER_SWIPE_UNREAD("header_swipe_unread"),
        HEADER_SWIPE_SCREEN("header_swipe_screen");

        public final String key;
        private volatile boolean enabled;

        MessageOption(String key) {
            this.key = key;
        }

        public boolean defaultEnabled() {
            return this == GOOGLE_FALLBACK || this == COMPOSER_INERTIA || this == COMPOSER_KEEP_CARET
                    || this == COMPOSER_CURSOR_ARROW || this == COMPOSER_REMEMBER_POSITION
                    || this == COMPOSER_UNDO || this == COMPOSER_CALCULATOR || this == COMPOSER_EDIT_DRAFTS
                    || this == COMPOSER_QUICK_MEDIA || this == SELECT_MESSAGE_RANGE
                    || this == HEADER_SWIPE_HORIZONTAL || this == HEADER_SWIPE_DOWN
                    || this == INLINE_CURRENCY || this == INLINE_UNITS || this == INLINE_MATH || this == INLINE_TIME_ZONES;
        }

        // Automatic client behavior has no user-facing toggle. Ads in chats use the account-aware policy.
        private boolean automaticBehavior() {
            return this == COMPOSER_REMEMBER_POSITION || this == COMPOSER_EDIT_DRAFTS
                    || this == HIDE_SPONSORED_MESSAGES;
        }

        public boolean enabled() {
            return automaticBehavior() || enabled;
        }

        public void set(boolean value) {
            if (automaticBehavior() || value == enabled) return;
            enabled = value;
            if (this == HEADER_SWIPE_RECENT || this == HEADER_SWIPE_HORIZONTAL) OriGramQuickSwipe.RECENT.clear();
            MessagesController.getGlobalMainSettings().edit().putBoolean("oriGram_" + key, value).apply();
            if (this == MANUAL_WIDGET_LAUNCH) org.telegram.utils.twidget.WidgetMedia.onManualLaunchChanged();
        }
    }

    public static int inlineActionMask() {
        return (MessageOption.INLINE_CURRENCY.enabled() ? 1 : 0)
                | (MessageOption.INLINE_UNITS.enabled() ? 2 : 0)
                | (MessageOption.INLINE_MATH.enabled() ? 4 : 0)
                | (MessageOption.INLINE_TIME_ZONES.enabled() ? 8 : 0);
    }

    private static final int[] VIDEO_SEEK_INTERVALS = {3, 5, 10, 15, 20, 30, 60};
    private static volatile int videoSeekSeconds = 10;

    public static int[] videoSeekIntervals() { return VIDEO_SEEK_INTERVALS.clone(); }
    public static int videoSeekSeconds() { return videoSeekSeconds; }
    public static long videoSeekIntervalMs() { return videoSeekSeconds * 1000L; }

    private static int normalizeVideoSeekSeconds(int seconds) {
        for (int value : VIDEO_SEEK_INTERVALS) if (value == seconds) return value;
        return 10;
    }

    public static void setVideoSeekSeconds(int seconds) {
        int value = normalizeVideoSeekSeconds(seconds);
        if (value == videoSeekSeconds) return;
        videoSeekSeconds = value;
        MessagesController.getGlobalMainSettings().edit().putInt("oriGramVideoSeekSeconds", value).apply();
    }

    /** The target of a discrete seek, not the continuous hold/drag gesture. */
    public static long videoSeekTarget(long position, long duration, boolean forward) {
        if (position < 0 || duration <= 0 || position > duration) return position;
        long step = videoSeekIntervalMs();
        return forward ? position + Math.min(step, duration - position) : Math.max(0, position - step);
    }

    // 0 was the legacy native window, not a translation engine.
    public static final int TRANSLATE_SHEET = 0, TRANSLATE_TELEGRAM = 1, TRANSLATE_ANDROID = 2,
            TRANSLATE_GOOGLE = 3, TRANSLATE_YANDEX = 4, TRANSLATE_MICROSOFT = 5, TRANSLATE_DEEPL = 6;
    public static final int TRANSLATE_BELOW = 0, TRANSLATE_ABOVE = 1, TRANSLATE_REPLACE = 2;
    private static volatile int translationProvider = TRANSLATE_TELEGRAM, translationPosition;
    private static volatile boolean translationInline, translationExternalChat;
    public static int translationProvider() { return translationProvider; }
    public static int translationPosition() { return translationPosition; }
    public static boolean translationInline() { return translationInline; }
    public static boolean translationExternalChat() { return translationExternalChat; }

    public static String translationInputLanguage() {
        return MessagesController.getGlobalMainSettings().getString("oriGramTranslationInputLanguage", "en");
    }

    public static void setTranslationInputLanguage(String language) {
        if (language == null || language.isEmpty()) return;
        MessagesController.getGlobalMainSettings().edit().putString("oriGramTranslationInputLanguage", language).apply();
    }

    public static void setTranslationExternalChat(boolean value) {
        translationExternalChat = value;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramTranslationExternalChat", value).apply();
    }

    public static void setTranslationInline(boolean value) {
        translationInline = value;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramTranslationInline", value).apply();
    }

    public static void setTranslationOption(boolean provider, int value) {
        if (provider ? value < TRANSLATE_TELEGRAM || value > TRANSLATE_DEEPL || value == TRANSLATE_ANDROID : value < 0 || value > 2) return;
        if (provider) translationProvider = value;
        else translationPosition = value;
        MessagesController.getGlobalMainSettings().edit()
                .putInt(provider ? "oriGramTranslationEngine" : "oriGramTranslationPosition", value).apply();
    }

    private static volatile boolean commentAfterForward;
    private static volatile boolean oriGramQuickChannelSwipe;
    private static volatile boolean oriGramQuickTopicSwipe;
    // The legacy value covers other time labels until their editors exist.
    public static volatile boolean oriGramShowSeconds = false;
    public static volatile boolean oriGramChatSeconds = false;
    public static volatile boolean oriGramChatListSeconds = false;
    public static final int SECONDS_CHAT = 0, SECONDS_CHAT_LIST = 1, SECONDS_OTHER = 2;
    private static int bubblesForced;
    private static boolean bubblesForcedSaved;

    /** Lays out and draws what follows as bubbles whatever the message style (previews built for bubbles); pair with {@link #popBubbles()}. */
    public static void pushBubbles() {
        if (bubblesForced++ == 0) {
            bubblesForcedSaved = compactMode;
            compactMode = false;
        }
    }

    public static void popBubbles() {
        if (bubblesForced > 0 && --bubblesForced == 0) {
            compactMode = bubblesForcedSaved;
        }
    }

    public static boolean noiseSupression;
    public static boolean debugWebView;
    /** Experimental: a widget frame unchanged for a third of a second is drawn from a compositing layer. */
    public static boolean widgetStaticLayers = true;
    public static boolean sortContactsByName;
    public static boolean sortFilesByName;
    public static boolean shuffleMusic;
    public static boolean playOrderReversed;
    public static boolean hasCameraCache;
    public static boolean showNotificationsForAllAccounts = true;
    public static boolean debugVideoQualities = false;
    public static int repeatMode;
    public static boolean allowBigEmoji;
    public static boolean useSystemEmoji;
    public static boolean useSystemBoldFont;
    public static int fontSize = 16;
    public static boolean fontSizeIsDefault;
    public static int bubbleRadius = 17;
    private static volatile int oriGramStickerSize = 100;
    private static volatile int oriGramStickerRadius;
    public static final int ORIGRAM_COMPOSER_TEXT_DEFAULT = 18;
    public static final int ORIGRAM_COMPOSER_TEXT_MIN = 14;
    public static final int ORIGRAM_COMPOSER_TEXT_MAX = 22;
    private static volatile int oriGramComposerTextSize = ORIGRAM_COMPOSER_TEXT_DEFAULT;

    public static int oriGramComposerTextSize() { return oriGramComposerTextSize; }

    private static int clampOriGramComposerTextSize(int value) {
        return Math.max(ORIGRAM_COMPOSER_TEXT_MIN, Math.min(ORIGRAM_COMPOSER_TEXT_MAX, value));
    }

    public static void setOriGramComposerTextSize(int value) {
        value = clampOriGramComposerTextSize(value);
        if (oriGramComposerTextSize == value) return;
        oriGramComposerTextSize = value;
        MessagesController.getGlobalMainSettings().edit().putInt("oriGramComposerTextSize", value).apply();
    }

    public static int oriGramStickerSize() { return oriGramStickerSize; }
    public static int oriGramStickerRadius() { return oriGramStickerRadius; }

    public static void setOriGramStickerSize(int value) {
        value = Math.max(50, Math.min(100, value));
        if (oriGramStickerSize == value) return;
        oriGramStickerSize = value;
        MessagesController.getGlobalMainSettings().edit().putInt("oriGramStickerSize", value).apply();
    }

    public static void setOriGramStickerRadius(int value) {
        value = Math.max(0, Math.min(32, value));
        if (oriGramStickerRadius == value) return;
        oriGramStickerRadius = value;
        MessagesController.getGlobalMainSettings().edit().putInt("oriGramStickerRadius", value).apply();
    }
    public static int ivFontSize = 16;
    public static boolean proxyRotationEnabled;
    public static int proxyRotationTimeout;
    public static int messageSeenHintCount;
    public static int emojiInteractionsHintCount;
    public static int dayNightThemeSwitchHintCount;
    public static int callEncryptionHintDisplayedCount;
    public static boolean debugViewMetrics;
    public static boolean photoHighQualityDefault;
    public static boolean photoLiveDefault;

    public static TLGen_help_AppUpdate_appUpdate pendingAppUpdate;
    public static int pendingAppUpdateBuildVersion;
    public static long lastUpdateCheckTime;

    public static boolean hasEmailLogin;

    @PerformanceClass
    private static int devicePerformanceClass;
    @PerformanceClass
    private static int overrideDevicePerformanceClass;

    public static boolean drawDialogIcons;
    public static boolean useThreeLinesLayout;
    public static boolean archiveHidden;

    private static int chatSwipeAction;
    private static int oriGramRightSwipeAction = -1;
    public static final int CHAT_SWIPE_NONE = 6;

    public static int distanceSystemType;
    public static int mediaColumnsCount = 3;
    public static int storiesColumnsCount = 3;
    public static int fastScrollHintCount = 3;
    public static boolean dontAskManageStorage;
    public static boolean multipleReactionsPromoShowed;

    public static boolean isFloatingDebugActive;
    public static LiteMode liteMode;

    private static final int[] LOW_SOC = {
            -1775228513, // EXYNOS 850
            802464304,  // EXYNOS 7872
            802464333,  // EXYNOS 7880
            802464302,  // EXYNOS 7870
            2067362118, // MSM8953
            2067362060, // MSM8937
            2067362084, // MSM8940
            2067362241, // MSM8992
            2067362117, // MSM8952
            2067361998, // MSM8917
            -1853602818 // SDM439
    };

    static {
        loadConfig();
    }

    public static class ProxyInfo {
        public @NonNull ProxySettings settings;
        public long ping;
        public boolean checking;
        public boolean available;
        public long availableCheckTime;

        public ProxyInfo(@NonNull ProxySettings proxySettings) {
            settings = proxySettings;
        }

        private static ProxyInfo fromSerializedData(int version, InputSerializedData data) {
            ProxySettings.Builder builder = ProxySettings.builder()
                    .setAddress(data.readString(false))
                    .setPort(data.readInt32(false))
                    .setUser(data.readString(false))
                    .setPassword(data.readString(false));

            final String secret = data.readString(false);
            builder.setSecret(secret);

            final long ping, availableCheckTime;
            if (version >= PROXY_SCHEMA_V2) {
                ping = data.readInt64(false);
                availableCheckTime = data.readInt64(false);
            } else {
                ping = availableCheckTime = 0;
            }

            if (version >= PROXY_SCHEMA_V3) {
                builder.setType(ProxySettings.intToType(data.readInt32(false)));
            } else {
                builder.setType(TextUtils.isEmpty(secret) ? ProxySettings.Type.SOCKS5 : ProxySettings.Type.MTPROTO);
            }

            final ProxyInfo info = new ProxyInfo(builder.build());
            info.availableCheckTime = availableCheckTime;
            info.ping = ping;
            info.available = ping > 0;

            return info;
        }

        private void toSerializedData(OutputSerializedData data) {
            data.writeString(settings.getAddress());
            data.writeInt32(settings.getPort());
            data.writeString(settings.getUser());
            data.writeString(settings.getPassword());
            data.writeString(settings.getSecret());
            data.writeInt64(ping);
            data.writeInt64(availableCheckTime);
            data.writeInt32(ProxySettings.typeToInt(settings.getType()));
        }
    }

    public static ArrayList<ProxyInfo> proxyList = new ArrayList<>();
    private static boolean proxyListLoaded;
    public static ProxyInfo currentProxy;

    public static void saveConfig() {
        synchronized (sync) {
            try {
                SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("userconfing", Context.MODE_PRIVATE);
                SharedPreferences.Editor editor = preferences.edit();
                editor.putBoolean("saveIncomingPhotos", saveIncomingPhotos);
                editor.putString("passcodeHash1", passcodeHash);
                editor.putString("passcodeSalt", passcodeSalt.length > 0 ? Base64.encodeToString(passcodeSalt, Base64.DEFAULT) : "");
                editor.putBoolean("appLocked", appLocked);
                editor.putInt("passcodeType", passcodeType);
                editor.putLong("passcodeRetryInMs", passcodeRetryInMs);
                editor.putLong("lastUptimeMillis", lastUptimeMillis);
                editor.putInt("badPasscodeTries", badPasscodeTries);
                editor.putInt("autoLockIn", autoLockIn);
                editor.putInt("lastPauseTime", lastPauseTime);
                editor.putBoolean("useFingerprint", useFingerprintLock);
                editor.putBoolean("walletUseFingerprintLock", walletUseFingerprintLock);
                editor.putBoolean("allowScreenCapture", allowScreenCapture);
                editor.putString("pushString2", pushString);
                editor.putInt("pushType", pushType);
                editor.putBoolean("pushStatSent", pushStatSent);
                editor.putString("pushAuthKey", pushAuthKey != null ? Base64.encodeToString(pushAuthKey, Base64.DEFAULT) : "");
                editor.putInt("lastLocalId", lastLocalId);
                editor.putString("passportConfigJson", passportConfigJson);
                editor.putInt("passportConfigHash", passportConfigHash);
                editor.putBoolean("sortContactsByName", sortContactsByName);
                editor.putBoolean("sortFilesByName", sortFilesByName);
                editor.putInt("textSelectionHintShows", textSelectionHintShows);
                editor.putInt("scheduledOrNoSoundHintShows", scheduledOrNoSoundHintShows);
                editor.putLong("scheduledOrNoSoundHintSeenAt", scheduledOrNoSoundHintSeenAt);
                editor.putInt("scheduledHintShows", scheduledHintShows);
                editor.putLong("scheduledHintSeenAt", scheduledHintSeenAt);
                editor.putBoolean("forwardingOptionsHintShown", forwardingOptionsHintShown);
                editor.putBoolean("replyingOptionsHintShown", replyingOptionsHintShown);
                editor.putInt("lockRecordAudioVideoHint", lockRecordAudioVideoHint);
                editor.putString("storageCacheDir", !TextUtils.isEmpty(storageCacheDir) ? storageCacheDir : "");
                editor.putBoolean("proxyRotationEnabled", proxyRotationEnabled);
                editor.putInt("proxyRotationTimeout", proxyRotationTimeout);

                if (pendingAppUpdate != null) {
                    try {
                        SerializedData data = new SerializedData(pendingAppUpdate.getObjectSize());
                        pendingAppUpdate.serializeToStream(data);
                        String str = Base64.encodeToString(data.toByteArray(), Base64.DEFAULT);
                        editor.putString("appUpdate", str);
                        editor.putInt("appUpdateBuild", pendingAppUpdateBuildVersion);
                        data.cleanup();
                    } catch (Exception ignore) {

                    }
                } else {
                    editor.remove("appUpdate");
                }
                editor.putLong("appUpdateCheckTime", lastUpdateCheckTime);

                editor.apply();

                editor = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Context.MODE_PRIVATE).edit();
                editor.putBoolean("hasEmailLogin", hasEmailLogin);
                editor.putBoolean("floatingDebugActive", isFloatingDebugActive);
                editor.putBoolean("record_via_sco", recordViaSco);
                editor.apply();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    public static int getLastLocalId() {
        int value;
        synchronized (localIdSync) {
            value = lastLocalId--;
        }
        return value;
    }

    public static void loadConfig() {
        synchronized (sync) {
            if (configLoaded || ApplicationLoader.applicationContext == null) {
                return;
            }

            BackgroundActivityPrefs.prefs = ApplicationLoader.applicationContext.getSharedPreferences("background_activity", Context.MODE_PRIVATE);

            SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("userconfing", Context.MODE_PRIVATE);
            saveIncomingPhotos = preferences.getBoolean("saveIncomingPhotos", false);
            passcodeHash = preferences.getString("passcodeHash1", "");
            appLocked = preferences.getBoolean("appLocked", false);
            passcodeType = preferences.getInt("passcodeType", 0);
            passcodeRetryInMs = preferences.getLong("passcodeRetryInMs", 0);
            lastUptimeMillis = preferences.getLong("lastUptimeMillis", 0);
            badPasscodeTries = preferences.getInt("badPasscodeTries", 0);
            autoLockIn = preferences.getInt("autoLockIn", 60 * 60);
            lastPauseTime = preferences.getInt("lastPauseTime", 0);
            useFingerprintLock = preferences.getBoolean("useFingerprint", true);
            walletUseFingerprintLock = preferences.getBoolean("walletUseFingerprintLock", true);
            allowScreenCapture = preferences.getBoolean("allowScreenCapture", false);
            lastLocalId = preferences.getInt("lastLocalId", -210000);
            pushString = preferences.getString("pushString2", "");
            pushType = preferences.getInt("pushType", PushListenerController.PUSH_TYPE_FIREBASE);
            pushStatSent = preferences.getBoolean("pushStatSent", false);
            passportConfigJson = preferences.getString("passportConfigJson", "");
            passportConfigHash = preferences.getInt("passportConfigHash", 0);
            storageCacheDir = preferences.getString("storageCacheDir", null);
            proxyRotationEnabled = preferences.getBoolean("proxyRotationEnabled", false);
            proxyRotationTimeout = preferences.getInt("proxyRotationTimeout", ProxyRotationController.DEFAULT_TIMEOUT_INDEX);
            String authKeyString = preferences.getString("pushAuthKey", null);
            if (!TextUtils.isEmpty(authKeyString)) {
                pushAuthKey = Base64.decode(authKeyString, Base64.DEFAULT);
            }

            if (passcodeHash.length() > 0 && lastPauseTime == 0) {
                lastPauseTime = (int) (SystemClock.elapsedRealtime() / 1000 - 60 * 10);
            }

            String passcodeSaltString = preferences.getString("passcodeSalt", "");
            if (passcodeSaltString.length() > 0) {
                passcodeSalt = Base64.decode(passcodeSaltString, Base64.DEFAULT);
            } else {
                passcodeSalt = new byte[0];
            }
            lastUpdateCheckTime = preferences.getLong("appUpdateCheckTime", System.currentTimeMillis());
            try {
                String update = preferences.getString("appUpdate", null);
                if (update != null) {
                    pendingAppUpdateBuildVersion = preferences.getInt("appUpdateBuild", buildVersion());
                    byte[] arr = Base64.decode(update, Base64.DEFAULT);
                    if (arr != null) {
                        SerializedData data = new SerializedData(arr);
                        pendingAppUpdate = (TLGen_help_AppUpdate_appUpdate) TLGen_help_AppUpdate.TLdeserialize(data, data.readInt32(false), false);
                        data.cleanup();
                    }
                }
                if (pendingAppUpdate != null) {
                    long updateTime = 0;
                    int updateVersion = 0;
                    String updateVersionString = null;
                    try {
                        PackageInfo packageInfo = ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
                        updateVersion = packageInfo.versionCode;
                        updateVersionString = packageInfo.versionName;
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                    if (updateVersion == 0) {
                        updateVersion = buildVersion();
                    }
                    if (updateVersionString == null) {
                        updateVersionString = BuildVars.BUILD_VERSION_STRING;
                    }
                    if (pendingAppUpdateBuildVersion != updateVersion || pendingAppUpdate.version == null || updateVersionString.compareTo(pendingAppUpdate.version) >= 0 || BuildVars.DEBUG_PRIVATE_VERSION) {
                        pendingAppUpdate = null;
                        AndroidUtilities.runOnUIThread(SharedConfig::saveConfig);
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }

            preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
            SaveToGallerySettingsHelper.load(preferences);
            mapPreviewType = preferences.getInt("mapPreviewType", 2);
            searchEngineType = preferences.getInt("searchEngineType", 0);
            raiseToListen = preferences.getBoolean("raise_to_listen", true);
            raiseToSpeak = preferences.getBoolean("raise_to_speak", false);
            nextMediaTap = preferences.getBoolean("next_media_on_tap", true);
            recordViaSco = preferences.getBoolean("record_via_sco", false);
            adaptableColorInBrowser = preferences.getBoolean("adaptableBrowser", false);
            onlyLocalInstantView = preferences.getBoolean("onlyLocalInstantView", BuildVars.DEBUG_PRIVATE_VERSION);
            directShare = preferences.getBoolean("direct_share", true);
            shuffleMusic = preferences.getBoolean("shuffleMusic", false);
            playOrderReversed = !shuffleMusic && preferences.getBoolean("playOrderReversed", false);
            inappCamera = preferences.getBoolean("inappCamera", true);
            hasCameraCache = preferences.contains("cameraCache");
            repeatMode = preferences.getInt("repeatMode", 0);
            fontSize = preferences.getInt("fons_size", AndroidUtilities.isTablet() && !AndroidUtilities.isFold() ? 18 : 16);
            fontSizeIsDefault = !preferences.contains("fons_size");
            bubbleRadius = preferences.getInt("bubbleRadius", 17);
            oriGramStickerSize = Math.max(50, Math.min(100, preferences.getInt("oriGramStickerSize", 100)));
            oriGramStickerRadius = Math.max(0, Math.min(32, preferences.getInt("oriGramStickerRadius", 0)));
            oriGramComposerTextSize = clampOriGramComposerTextSize(preferences.getInt("oriGramComposerTextSize", ORIGRAM_COMPOSER_TEXT_DEFAULT));
            ivFontSize = preferences.getInt("iv_font_size", fontSize);
            allowBigEmoji = preferences.getBoolean("allowBigEmoji", true);
            useSystemEmoji = preferences.getBoolean("useSystemEmoji", false);
            useSystemBoldFont = preferences.getBoolean("useSystemBoldFont", false);
            forceForumTabs = preferences.getBoolean("forceForumTabs", false);
            frameMetricsEnabled = preferences.getBoolean("frameMetricsEnabled", false);
            if (useSystemBoldFont) {
                AndroidUtilities.mediumTypeface = null;
            }
            streamMedia = preferences.getBoolean("streamMedia", true);
            saveStreamMedia = preferences.getBoolean("saveStreamMedia", true);
            pauseMusicOnRecord = preferences.getBoolean("pauseMusicOnRecord", true);
            pauseMusicOnMedia = preferences.getBoolean("pauseMusicOnMedia", false);
            compactMode = preferences.getBoolean("compactMode", false);
            int legacyDialogOrder = OriGramUnreadOrder.normalize(preferences.getInt("oriGramUnreadPriority", 0));
            oriGramReverseDialogOrder = preferences.getBoolean("oriGramReverseDialogOrder", legacyDialogOrder == OriGramUnreadOrder.REVERSED);
            oriGramUnreadPriority = legacyDialogOrder == OriGramUnreadOrder.REVERSED ? OriGramUnreadOrder.STANDARD : legacyDialogOrder;
            oriGramUnreadUnmutedOnly = preferences.getBoolean("oriGramUnreadUnmutedOnly", true);
            oriGramSenderAvatars = preferences.getBoolean("oriGramSenderAvatars", false);
            oriGramOnlineIndicator = preferences.getBoolean("oriGramOnlineIndicator", true);
            oriGramFolderMode = OriGramFolderLayout.normalize(preferences.getInt("oriGramFolderMode", 0));
            oriGramCompactFolders = preferences.getBoolean("oriGramCompactFolders", false);
            oriGramFolderCounterVisible = preferences.getBoolean("oriGramFolderCounterVisible", true);
            oriGramFolderCounterUnmutedOnly = preferences.getBoolean("oriGramFolderCounterUnmutedOnly", false);
            oriGramLoopFolders = preferences.getBoolean("oriGramLoopFolders", false);
            oriGramHideAllChats = preferences.getBoolean("oriGramHideAllChats", false);
            oriGramQuickArchive = preferences.getBoolean("oriGramQuickArchive", false);
            oriGramArchiveInFolderMenu = preferences.getBoolean("oriGramArchiveInFolderMenu", false);
            // Migrate the former global selector only once. A previously active custom set
            // keeps all three saved choices; a single selected effect keeps its behavior.
            if (preferences.contains("oriGramBackStyle")) {
                int legacyStyle = preferences.getInt("oriGramBackStyle", BACK_PARALLAX);
                SharedPreferences.Editor transitionMigration = preferences.edit().remove("oriGramBackStyle");
                if (legacyStyle != 15) {
                    int style = normalizeOriGramBackStyle(legacyStyle);
                    transitionMigration.putInt("oriGramEnterStyle", style)
                            .putInt("oriGramExitStyle", style).putInt("oriGramSystemStyle", style);
                }
                transitionMigration.apply();
            }
            oriGramEnterStyle = normalizeOriGramBackStyle(preferences.getInt("oriGramEnterStyle", BACK_PARALLAX));
            oriGramExitStyle = normalizeOriGramBackStyle(preferences.getInt("oriGramExitStyle", BACK_PARALLAX));
            oriGramSystemStyle = normalizeOriGramBackStyle(preferences.getInt("oriGramSystemStyle", BACK_TELEGRAM));
            if (preferences.contains("oriGramBackPreview")) preferences.edit().remove("oriGramBackPreview").apply();
            oriGramPreventSwipeUnarchive = preferences.getBoolean("oriGramPreventSwipeUnarchive", false);
            oriGramAvatarTapAction = Math.max(AVATAR_TAP_DEFAULT, Math.min(AVATAR_TAP_PREVIEW, preferences.getInt("oriGramAvatarTapAction", AVATAR_TAP_DEFAULT)));
            oriGramFolderSelectorStyle = normalizeFolderSelectorStyle(preferences.getInt("oriGramFolderSelectorStyle", FOLDER_SELECTOR_FILL));
            oriGramFolderNamePosition = OriGramFolderLayout.normalizeNamePosition(
                    preferences.getInt("oriGramFolderNamePosition", OriGramFolderLayout.RIGHT));
            oriGramFolderCounterPosition = OriGramFolderLayout.normalizeCounterPosition(
                    preferences.getInt("oriGramFolderCounterPosition", oriGramCompactFolders && oriGramFolderMode != OriGramFolderLayout.TEXT
                            ? OriGramFolderLayout.BOTTOM_RIGHT : OriGramFolderLayout.RIGHT));
            int legacyTranslation = preferences.getInt("oriGramTranslationProvider", TRANSLATE_SHEET);
            translationProvider = Math.max(TRANSLATE_TELEGRAM, Math.min(TRANSLATE_DEEPL,
                    preferences.getInt("oriGramTranslationEngine", legacyTranslation == TRANSLATE_ANDROID ? TRANSLATE_ANDROID : TRANSLATE_TELEGRAM)));
            translationInline = preferences.getBoolean("oriGramTranslationInline", legacyTranslation != TRANSLATE_SHEET);
            translationExternalChat = preferences.getBoolean("oriGramTranslationExternalChat", false);
            if (translationProvider == TRANSLATE_ANDROID) {
                translationProvider = TRANSLATE_TELEGRAM;
                translationExternalChat = false;
                preferences.edit().putInt("oriGramTranslationEngine", TRANSLATE_TELEGRAM)
                        .putBoolean("oriGramTranslationExternalChat", false).apply();
            }
            // Endpoint changes require renewed consent for automatic external translation.
            if (!preferences.getBoolean("oriGramPublicTranslationV1", false)) {
                translationExternalChat = false;
                preferences.edit().putBoolean("oriGramTranslationExternalChat", false)
                        .putBoolean("oriGramPublicTranslationV1", true).apply();
            }
            translationPosition = Math.max(0, Math.min(2, preferences.getInt("oriGramTranslationPosition", 0)));
            videoSeekSeconds = normalizeVideoSeekSeconds(preferences.getInt("oriGramVideoSeekSeconds", 10));
            for (MessageOption option : MessageOption.values()) {
                option.enabled = option.automaticBehavior()
                        || preferences.getBoolean("oriGram_" + option.key, option.defaultEnabled());
            }
            commentAfterForward = preferences.getBoolean("oriGramCommentAfterForward", false);
            oriGramQuickChannelSwipe = preferences.getBoolean("oriGramQuickChannelSwipe", false);
            oriGramQuickTopicSwipe = preferences.getBoolean("oriGramQuickTopicSwipe", false);
            oriGramShowSeconds = preferences.getBoolean("oriGramShowSeconds", false);
            // Merge the former per-editor preferences without losing an enabled setting.
            oriGramChatSeconds = oriGramChatListSeconds =
                    preferences.getBoolean("oriGramChatSeconds", oriGramShowSeconds)
                    || preferences.getBoolean("oriGramChatListSeconds", oriGramShowSeconds);
            forceDisableTabletMode = preferences.getBoolean("forceDisableTabletMode", false);
            streamAllVideo = preferences.getBoolean("streamAllVideo", BuildVars.DEBUG_VERSION);
            streamMkv = preferences.getBoolean("streamMkv", false);
            suggestStickers = preferences.getInt("suggestStickers", 0);
            suggestAnimatedEmoji = preferences.getBoolean("suggestAnimatedEmoji", true);
            overrideDevicePerformanceClass = preferences.getInt("overrideDevicePerformanceClass", -1);
            devicePerformanceClass = preferences.getInt("devicePerformanceClass", -1);
            sortContactsByName = preferences.getBoolean("sortContactsByName", false);
            sortFilesByName = preferences.getBoolean("sortFilesByName", false);
            noSoundHintShowed = preferences.getBoolean("noSoundHintShowed", false);
            directShareHash = preferences.getString("directShareHash2", null);
            useThreeLinesLayout = preferences.getBoolean("useThreeLinesLayout", false);
            archiveHidden = preferences.getBoolean("archiveHidden", false);
            distanceSystemType = preferences.getInt("distanceSystemType", 0);
            keepMedia = preferences.getInt("keep_media", CacheByChatsController.KEEP_MEDIA_ONE_MONTH);
            debugWebView = preferences.getBoolean("debugWebView", false);
            widgetStaticLayers = preferences.getBoolean("widgetStaticLayers", true);
            lastKeepMediaCheckTime = preferences.getInt("lastKeepMediaCheckTime", 0);
            lastLogsCheckTime = preferences.getInt("lastLogsCheckTime", 0);
            searchMessagesAsListUsed = preferences.getBoolean("searchMessagesAsListUsed", false);
            stickersReorderingHintUsed = preferences.getBoolean("stickersReorderingHintUsed", false);
            storyReactionsLongPressHint = preferences.getBoolean("storyReactionsLongPressHint", false);
            storiesIntroShown = preferences.getBoolean("storiesIntroShown", false);
            textSelectionHintShows = preferences.getInt("textSelectionHintShows", 0);
            scheduledOrNoSoundHintShows = preferences.getInt("scheduledOrNoSoundHintShows", 0);
            scheduledOrNoSoundHintSeenAt = preferences.getLong("scheduledOrNoSoundHintSeenAt", 0);
            scheduledHintShows = preferences.getInt("scheduledHintShows", 0);
            scheduledHintSeenAt = preferences.getLong("scheduledHintSeenAt", 0);
            forwardingOptionsHintShown = preferences.getBoolean("forwardingOptionsHintShown", false);
            replyingOptionsHintShown = preferences.getBoolean("replyingOptionsHintShown", false);
            lockRecordAudioVideoHint = preferences.getInt("lockRecordAudioVideoHint", 0);
            disableVoiceAudioEffects = preferences.getBoolean("disableVoiceAudioEffects", false);
            noiseSupression = preferences.getBoolean("noiseSupression", false);
            chatSwipeAction = preferences.getInt("ChatSwipeAction", -1);
            oriGramRightSwipeAction = preferences.getInt("OriGramRightSwipeAction", -1);
            messageSeenHintCount = preferences.getInt("messageSeenCount", 3);
            emojiInteractionsHintCount = preferences.getInt("emojiInteractionsHintCount", 3);
            dayNightThemeSwitchHintCount = preferences.getInt("dayNightThemeSwitchHintCount", 3);
            stealthModeSendMessageConfirm = preferences.getInt("stealthModeSendMessageConfirm", 2);
            mediaColumnsCount = preferences.getInt("mediaColumnsCount", 3);
            storiesColumnsCount = preferences.getInt("storiesColumnsCount", 3);
            fastScrollHintCount = preferences.getInt("fastScrollHintCount", 3);
            dontAskManageStorage = preferences.getBoolean("dontAskManageStorage", false);
            hasEmailLogin = preferences.getBoolean("hasEmailLogin", false);
            isFloatingDebugActive = preferences.getBoolean("floatingDebugActive", false);
            updateStickersOrderOnSend = preferences.getBoolean("updateStickersOrderOnSend", true);
            dayNightWallpaperSwitchHint = preferences.getInt("dayNightWallpaperSwitchHint", 0);
            useSurfaceInStories = preferences.getBoolean("useSurfaceInStories", Build.VERSION.SDK_INT >= 30);
            payByInvoice = preferences.getBoolean("payByInvoice", false);
            photoViewerBlur = preferences.getBoolean("photoViewerBlur", true);
            multipleReactionsPromoShowed = preferences.getBoolean("multipleReactionsPromoShowed", false);
            callEncryptionHintDisplayedCount = preferences.getInt("callEncryptionHintDisplayedCount", 0);
            debugVideoQualities = preferences.getBoolean("debugVideoQualities", false);
            debugViewMetrics = preferences.getBoolean("debugViewMetrics", false);
            photoHighQualityDefault = preferences.getBoolean("photoHighQualityDefault", false);
            photoLiveDefault = preferences.getBoolean("photoLiveDefault", false);

            loadDebugConfig(preferences);

            preferences = ApplicationLoader.applicationContext.getSharedPreferences("Notifications", Activity.MODE_PRIVATE);
            showNotificationsForAllAccounts = preferences.getBoolean("AllAccounts", true);

            configLoaded = true;
        }
    }

    public static int buildVersion() {
        try {
            return ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            FileLog.e(e);
            return 0;
        }
    }

    public static void updateTabletConfig() {
        if (fontSizeIsDefault) {
            SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
            fontSize = preferences.getInt("fons_size", AndroidUtilities.isTablet() && !AndroidUtilities.isFold() ? 18 : 16);
            ivFontSize = preferences.getInt("iv_font_size", fontSize);
        }
    }

    public static void increaseBadPasscodeTries() {
        badPasscodeTries++;
        if (badPasscodeTries >= 3) {
            switch (badPasscodeTries) {
                case 3:
                    passcodeRetryInMs = 5000;
                    break;
                case 4:
                    passcodeRetryInMs = 10000;
                    break;
                case 5:
                    passcodeRetryInMs = 15000;
                    break;
                case 6:
                    passcodeRetryInMs = 20000;
                    break;
                case 7:
                    passcodeRetryInMs = 25000;
                    break;
                default:
                    passcodeRetryInMs = 30000;
                    break;
            }
            lastUptimeMillis = SystemClock.elapsedRealtime();
        }
        saveConfig();
    }

    public static boolean isAutoplayVideo() {
        return LiteMode.isEnabled(LiteMode.FLAG_AUTOPLAY_VIDEOS);
    }

    public static boolean isAutoplayGifs() {
        return LiteMode.isEnabled(LiteMode.FLAG_AUTOPLAY_GIFS);
    }

    public static boolean isPassportConfigLoaded() {
        return passportConfigMap != null;
    }

    public static void setPassportConfig(String json, int hash) {
        passportConfigMap = null;
        passportConfigJson = json;
        passportConfigHash = hash;
        saveConfig();
        getCountryLangs();
    }

    public static HashMap<String, String> getCountryLangs() {
        if (passportConfigMap == null) {
            passportConfigMap = new HashMap<>();
            try {
                JSONObject object = new JSONObject(passportConfigJson);
                Iterator<String> iter = object.keys();
                while (iter.hasNext()) {
                    String key = iter.next();
                    passportConfigMap.put(key.toUpperCase(), object.getString(key).toUpperCase());
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        return passportConfigMap;
    }

    public static boolean isAppUpdateAvailable() {
        if (pendingAppUpdate == null || pendingAppUpdate.document == null || !ApplicationLoader.isStandaloneBuild()) {
            return false;
        }
        int currentVersion;
        try {
            PackageInfo pInfo = ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            currentVersion = pInfo.versionCode;
        } catch (Exception e) {
            FileLog.e(e);
            currentVersion = buildVersion();
        }
        return pendingAppUpdateBuildVersion == currentVersion;
    }

    public static boolean setNewAppVersionAvailable(TLGen_help_AppUpdate_appUpdate update) {
        String updateVersionString = null;
        int versionCode = 0;
        try {
            PackageInfo packageInfo = ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            versionCode = packageInfo.versionCode;
            updateVersionString = packageInfo.versionName;
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (versionCode == 0) {
            versionCode = buildVersion();
        }
        if (updateVersionString == null) {
            updateVersionString = BuildVars.BUILD_VERSION_STRING;
        }
        if (update.version == null || versionBiggerOrEqual(updateVersionString, update.version)) {
            return false;
        }
        pendingAppUpdate = update;
        pendingAppUpdateBuildVersion = versionCode;
        saveConfig();
        return true;
    }

    // returns a >= b
    public static boolean versionBiggerOrEqual(String a, String b) {
        String[] partsA = a.split("\\.");
        String[] partsB = b.split("\\.");
        for (int i = 0; i < Math.min(partsA.length, partsB.length); ++i) {
            int numA = Integer.parseInt(partsA[i]);
            int numB = Integer.parseInt(partsB[i]);
            if (numA < numB) {
                return false;
            } else if (numA > numB) {
                return true;
            }
        }
        return true;
    }

    public static boolean checkPasscode(String passcode) {
        if (passcodeSalt.length == 0) {
            boolean result = Utilities.MD5(passcode).equals(passcodeHash);
            if (result) {
                try {
                    passcodeSalt = new byte[16];
                    Utilities.random.nextBytes(passcodeSalt);
                    byte[] passcodeBytes = passcode.getBytes("UTF-8");
                    byte[] bytes = new byte[32 + passcodeBytes.length];
                    System.arraycopy(passcodeSalt, 0, bytes, 0, 16);
                    System.arraycopy(passcodeBytes, 0, bytes, 16, passcodeBytes.length);
                    System.arraycopy(passcodeSalt, 0, bytes, passcodeBytes.length + 16, 16);
                    passcodeHash = Utilities.bytesToHex(Utilities.computeSHA256(bytes, 0, bytes.length));
                    saveConfig();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
            return result;
        } else {
            try {
                byte[] passcodeBytes = passcode.getBytes("UTF-8");
                byte[] bytes = new byte[32 + passcodeBytes.length];
                System.arraycopy(passcodeSalt, 0, bytes, 0, 16);
                System.arraycopy(passcodeBytes, 0, bytes, 16, passcodeBytes.length);
                System.arraycopy(passcodeSalt, 0, bytes, passcodeBytes.length + 16, 16);
                String hash = Utilities.bytesToHex(Utilities.computeSHA256(bytes, 0, bytes.length));
                return passcodeHash.equals(hash);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        return false;
    }

    public static void clearConfig() {
        saveIncomingPhotos = false;
        appLocked = false;
        passcodeType = PASSCODE_TYPE_PIN;
        passcodeRetryInMs = 0;
        lastUptimeMillis = 0;
        badPasscodeTries = 0;
        passcodeHash = "";
        passcodeSalt = new byte[0];
        autoLockIn = 60 * 60;
        lastPauseTime = 0;
        useFingerprintLock = true;
        walletUseFingerprintLock = true;
        isWaitingForPasscodeEnter = false;
        allowScreenCapture = false;
        textSelectionHintShows = 0;
        scheduledOrNoSoundHintShows = 0;
        scheduledOrNoSoundHintSeenAt = 0;
        scheduledHintShows = 0;
        scheduledHintSeenAt = 0;
        lockRecordAudioVideoHint = 0;
        forwardingOptionsHintShown = false;
        replyingOptionsHintShown = false;
        messageSeenHintCount = 3;
        emojiInteractionsHintCount = 3;
        dayNightThemeSwitchHintCount = 3;
        stealthModeSendMessageConfirm = 2;
        dayNightWallpaperSwitchHint = 0;
        saveConfig();
    }

    public static void setMultipleReactionsPromoShowed(boolean val) {
        multipleReactionsPromoShowed = val;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("multipleReactionsPromoShowed", multipleReactionsPromoShowed);
        editor.apply();
    }

    public static void setSuggestStickers(int type) {
        suggestStickers = type;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("suggestStickers", suggestStickers);
        editor.apply();
    }

    public static void setSearchMessagesAsListUsed(boolean value) {
        searchMessagesAsListUsed = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("searchMessagesAsListUsed", searchMessagesAsListUsed);
        editor.apply();
    }

    public static void setStickersReorderingHintUsed(boolean value) {
        stickersReorderingHintUsed = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("stickersReorderingHintUsed", stickersReorderingHintUsed);
        editor.apply();
    }

    public static void setStoriesReactionsLongPressHintUsed(boolean value) {
        storyReactionsLongPressHint = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("storyReactionsLongPressHint", storyReactionsLongPressHint);
        editor.apply();
    }

    public static void setStoriesIntroShown(boolean isShown) {
        storiesIntroShown = isShown;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("storiesIntroShown", storiesIntroShown);
        editor.apply();
    }

    public static void increaseTextSelectionHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textSelectionHintShows", ++textSelectionHintShows);
        editor.apply();
    }

    public static void increaseDayNightWallpaperSiwtchHint() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("dayNightWallpaperSwitchHint", ++dayNightWallpaperSwitchHint);
        editor.apply();
    }

    public static void removeTextSelectionHint() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("textSelectionHintShows", 3);
        editor.apply();
    }

    public static void increaseScheduledOrNoSoundHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        scheduledOrNoSoundHintSeenAt = System.currentTimeMillis();
        editor.putInt("scheduledOrNoSoundHintShows", ++scheduledOrNoSoundHintShows);
        editor.putLong("scheduledOrNoSoundHintSeenAt", scheduledOrNoSoundHintSeenAt);
        editor.apply();
    }

    public static void increaseScheduledHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        scheduledHintSeenAt = System.currentTimeMillis();
        editor.putInt("scheduledHintShows", ++scheduledHintShows);
        editor.putLong("scheduledHintSeenAt", scheduledHintSeenAt);
        editor.apply();
    }

    public static void forwardingOptionsHintHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        forwardingOptionsHintShown = true;
        editor.putBoolean("forwardingOptionsHintShown", forwardingOptionsHintShown);
        editor.apply();
    }

    public static void replyingOptionsHintHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        replyingOptionsHintShown = true;
        editor.putBoolean("replyingOptionsHintShown", replyingOptionsHintShown);
        editor.apply();
    }

    public static void removeScheduledOrNoSoundHint() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("scheduledOrNoSoundHintShows", 3);
        editor.apply();
    }

    public static void removeScheduledHint() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("scheduledHintShows", 3);
        editor.apply();
    }

    public static void increaseLockRecordAudioVideoHintShowed() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("lockRecordAudioVideoHint", ++lockRecordAudioVideoHint);
        editor.apply();
    }

    public static void removeLockRecordAudioVideoHint() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("lockRecordAudioVideoHint", 3);
        editor.apply();
    }

    public static void setKeepMedia(int value) {
        keepMedia = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("keep_media", keepMedia);
        editor.apply();
    }

    public static void toggleUpdateStickersOrderOnSend() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("updateStickersOrderOnSend", updateStickersOrderOnSend = !updateStickersOrderOnSend);
        editor.apply();
    }

    public static void checkLogsToDelete() {
        if (!BuildVars.LOGS_ENABLED) {
            return;
        }
        int time = (int) (System.currentTimeMillis() / 1000);
        if (Math.abs(time - lastLogsCheckTime) < 60 * 60) {
            return;
        }
        lastLogsCheckTime = time;
        Utilities.cacheClearQueue.postRunnable(() -> {
            long currentTime = time - 60 * 60 * 24 * 10;
            try {
                File dir = AndroidUtilities.getLogsDir();
                if (dir == null) {
                    return;
                }
                Utilities.clearDir(dir.getAbsolutePath(), 0, currentTime, false);
            } catch (Throwable e) {
                FileLog.e(e);
            }
            SharedPreferences preferences = MessagesController.getGlobalMainSettings();
            SharedPreferences.Editor editor = preferences.edit();
            editor.putInt("lastLogsCheckTime", lastLogsCheckTime);
            editor.apply();
        });
    }

    public static void toggleDisableVoiceAudioEffects() {
        disableVoiceAudioEffects = !disableVoiceAudioEffects;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("disableVoiceAudioEffects", disableVoiceAudioEffects);
        editor.apply();
    }

    public static void toggleNoiseSupression() {
        noiseSupression = !noiseSupression;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("noiseSupression", noiseSupression);
        editor.apply();
    }

    public static void toggleWidgetStaticLayers() {
        widgetStaticLayers = !widgetStaticLayers;
        MessagesController.getGlobalMainSettings().edit().putBoolean("widgetStaticLayers", widgetStaticLayers).apply();
    }

    public static void toggleDebugWebView() {
        debugWebView = !debugWebView;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(debugWebView);
        }
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("debugWebView", debugWebView);
        editor.apply();
    }

    public static void incrementCallEncryptionHintDisplayed(int count) {
        callEncryptionHintDisplayedCount += count;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("callEncryptionHintDisplayedCount", callEncryptionHintDisplayedCount);
        editor.apply();
    }

    public static void toggleLoopStickers() {
        LiteMode.toggleFlag(LiteMode.FLAG_ANIMATED_STICKERS_CHAT);
    }

    public static void toggleBigEmoji() {
        allowBigEmoji = !allowBigEmoji;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("allowBigEmoji", allowBigEmoji);
        editor.apply();
    }

    public static void toggleUseSystemBoldFont() {
        useSystemBoldFont = !useSystemBoldFont;
        AndroidUtilities.mediumTypeface = null;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("useSystemBoldFont", useSystemBoldFont);
        editor.apply();
    }

    public static void toggleForceForumTabs() {
        forceForumTabs = !forceForumTabs;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("forceForumTabs", forceForumTabs);
        editor.apply();
    }

    public static void toggleFrameMetricsEnabled() {
        frameMetricsEnabled = !frameMetricsEnabled;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("frameMetricsEnabled", frameMetricsEnabled);
        editor.apply();
    }

    public static void toggleSuggestAnimatedEmoji() {
        suggestAnimatedEmoji = !suggestAnimatedEmoji;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("suggestAnimatedEmoji", suggestAnimatedEmoji);
        editor.apply();
    }

    public static void setPlaybackOrderType(int type) {
        if (type == 2) {
            shuffleMusic = true;
            playOrderReversed = false;
        } else if (type == 1) {
            playOrderReversed = true;
            shuffleMusic = false;
        } else {
            playOrderReversed = false;
            shuffleMusic = false;
        }
        MediaController.getInstance().checkIsNextMediaFileDownloaded();
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("shuffleMusic", shuffleMusic);
        editor.putBoolean("playOrderReversed", playOrderReversed);
        editor.apply();
    }

    public static void setRepeatMode(int mode) {
        repeatMode = mode;
        if (repeatMode < 0 || repeatMode > 2) {
            repeatMode = 0;
        }
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("repeatMode", repeatMode);
        editor.apply();
    }

    public static void overrideDevicePerformanceClass(int performanceClass) {
        MessagesController.getGlobalMainSettings().edit().putInt("overrideDevicePerformanceClass", overrideDevicePerformanceClass = performanceClass).remove("lite_mode").apply();
        if (liteMode != null) {
            liteMode.loadPreference();
        }
    }

    public static void toggleAutoplayGifs() {
        LiteMode.toggleFlag(LiteMode.FLAG_AUTOPLAY_GIFS);
    }

    public static void setUseThreeLinesLayout(boolean value) {
        useThreeLinesLayout = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("useThreeLinesLayout", useThreeLinesLayout);
        editor.apply();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
    }

    public static void toggleArchiveHidden() {
        archiveHidden = !archiveHidden;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("archiveHidden", archiveHidden);
        editor.apply();
    }

    public static void toggleAutoplayVideo() {
        LiteMode.toggleFlag(LiteMode.FLAG_AUTOPLAY_VIDEOS);
    }

    public static boolean isSecretMapPreviewSet() {
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        return preferences.contains("mapPreviewType");
    }

    public static void setSecretMapPreviewType(int value) {
        mapPreviewType = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("mapPreviewType", mapPreviewType);
        editor.apply();
    }

    public static void setSearchEngineType(int value) {
        searchEngineType = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("searchEngineType", searchEngineType);
        editor.apply();
    }

    public static void setNoSoundHintShowed(boolean value) {
        if (noSoundHintShowed == value) {
            return;
        }
        noSoundHintShowed = value;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("noSoundHintShowed", noSoundHintShowed);
        editor.apply();
    }

    public static void toggleRaiseToSpeak() {
        raiseToSpeak = !raiseToSpeak;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("raise_to_speak", raiseToSpeak);
        editor.apply();
    }

    public static void toggleRaiseToListen() {
        raiseToListen = !raiseToListen;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("raise_to_listen", raiseToListen);
        editor.apply();
    }

    public static void toggleNextMediaTap() {
        nextMediaTap = !nextMediaTap;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("next_media_on_tap", nextMediaTap);
        editor.apply();
    }

    public static boolean enabledRaiseTo(boolean speak) {
        return raiseToListen && (!speak || raiseToSpeak);
    }

    public static void toggleBrowserAdaptableColors() {
        adaptableColorInBrowser = !adaptableColorInBrowser;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("adaptableBrowser", adaptableColorInBrowser);
        editor.apply();
    }

    public static void toggleDebugVideoQualities() {
        debugVideoQualities = !debugVideoQualities;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("debugVideoQualities", debugVideoQualities);
        editor.apply();
    }

    public static void toggleLocalInstantView() {
        onlyLocalInstantView = !onlyLocalInstantView;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("onlyLocalInstantView", onlyLocalInstantView);
        editor.apply();
    }

    public static void toggleDirectShare() {
        directShare = !directShare;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("direct_share", directShare);
        editor.apply();
        ShortcutManagerCompat.removeAllDynamicShortcuts(ApplicationLoader.applicationContext);
        MediaDataController.getInstance(UserConfig.selectedAccount).buildShortcuts();
    }

    public static void toggleStreamMedia() {
        streamMedia = !streamMedia;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("streamMedia", streamMedia);
        editor.apply();
    }

    public static void toggleSortContactsByName() {
        sortContactsByName = !sortContactsByName;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("sortContactsByName", sortContactsByName);
        editor.apply();
    }

    public static void toggleSortFilesByName() {
        sortFilesByName = !sortFilesByName;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("sortFilesByName", sortFilesByName);
        editor.apply();
    }

    public static void toggleStreamAllVideo() {
        streamAllVideo = !streamAllVideo;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("streamAllVideo", streamAllVideo);
        editor.apply();
    }

    public static void toggleStreamMkv() {
        streamMkv = !streamMkv;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("streamMkv", streamMkv);
        editor.apply();
    }

    public static void toggleSaveStreamMedia() {
        saveStreamMedia = !saveStreamMedia;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("saveStreamMedia", saveStreamMedia);
        editor.apply();
    }

    public static void togglePauseMusicOnRecord() {
        pauseMusicOnRecord = !pauseMusicOnRecord;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("pauseMusicOnRecord", pauseMusicOnRecord);
        editor.apply();
    }

    public static void togglePauseMusicOnMedia() {
        pauseMusicOnMedia = !pauseMusicOnMedia;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("pauseMusicOnMedia", pauseMusicOnMedia);
        editor.apply();
    }

    // [STYLE-PICKER] Bubbles: every chat in bubbles, Plain: every chat without bubbles; the values are the picker's order
    public static final int MESSAGE_STYLE_BUBBLES = 0;
    public static final int MESSAGE_STYLE_PLAIN = 1;

    public static int getMessageStyle() {
        return compactMode ? MESSAGE_STYLE_PLAIN : MESSAGE_STYLE_BUBBLES;
    }

    public static void setMessageStyle(int style) {
        compactMode = style == MESSAGE_STYLE_PLAIN;
        MessagesController.getGlobalMainSettings().edit()
            .putBoolean("compactMode", compactMode)
            .apply();
    }

    public static boolean getOriGramSeconds(int area) {
        switch (area) {
            case SECONDS_CHAT: return oriGramChatSeconds;
            case SECONDS_CHAT_LIST: return oriGramChatListSeconds;
            case SECONDS_OTHER: return oriGramShowSeconds;
            default: throw new IllegalArgumentException("Unknown seconds area");
        }
    }

    /** 0 = nowhere, 1 = mixed, 2 = everywhere. */
    public static int getOriGramSecondsState() {
        if (oriGramChatSeconds && oriGramChatListSeconds && oriGramShowSeconds) return 2;
        return oriGramChatSeconds || oriGramChatListSeconds || oriGramShowSeconds ? 1 : 0;
    }

    public static int getOriGramUnreadPriority() {
        return oriGramUnreadPriority;
    }

    public static boolean isOriGramReverseDialogOrder() {
        return oriGramReverseDialogOrder;
    }

    public static void setOriGramReverseDialogOrder(boolean enabled) {
        oriGramReverseDialogOrder = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramReverseDialogOrder", enabled).apply();
    }

    public static boolean isOriGramUnreadUnmutedOnly() {
        return oriGramUnreadUnmutedOnly;
    }

    public static void setOriGramUnreadUnmutedOnly(boolean enabled) {
        oriGramUnreadUnmutedOnly = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramUnreadUnmutedOnly", enabled).apply();
    }

    public static void setOriGramUnreadPriority(int mode) {
        oriGramUnreadPriority = mode == OriGramUnreadOrder.BELOW_PINNED || mode == OriGramUnreadOrder.ABOVE_PINNED
                ? mode : OriGramUnreadOrder.STANDARD;
        // Persist the independent reverse flag together with the legacy key, even
        // if the user changes unread priority first after upgrading from mode 3.
        MessagesController.getGlobalMainSettings().edit()
                .putInt("oriGramUnreadPriority", oriGramUnreadPriority)
                .putBoolean("oriGramReverseDialogOrder", oriGramReverseDialogOrder).apply();
    }

    public static boolean isOriGramSenderAvatars() {
        return oriGramSenderAvatars;
    }

    public static void setOriGramSenderAvatars(boolean enabled) {
        oriGramSenderAvatars = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramSenderAvatars", enabled).apply();
    }

    public static boolean isOriGramOnlineIndicator() {
        return oriGramOnlineIndicator;
    }

    public static void setOriGramOnlineIndicator(boolean enabled) {
        oriGramOnlineIndicator = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramOnlineIndicator", enabled).apply();
    }

    public static int getOriGramFolderMode() {
        return oriGramFolderMode;
    }

    public static void setOriGramFolderMode(int mode) {
        oriGramFolderMode = OriGramFolderLayout.normalize(mode);
        MessagesController.getGlobalMainSettings().edit()
                .putInt("oriGramFolderMode", oriGramFolderMode).apply();
    }

    private static int normalizeFolderSelectorStyle(int style) {
        return style >= FOLDER_SELECTOR_FILL && style <= FOLDER_SELECTOR_FILL_OUTLINE ? style : FOLDER_SELECTOR_FILL;
    }

    public static int getOriGramFolderSelectorStyle() { return oriGramFolderSelectorStyle; }
    public static void setOriGramFolderSelectorStyle(int style) {
        oriGramFolderSelectorStyle = normalizeFolderSelectorStyle(style);
        MessagesController.getGlobalMainSettings().edit()
                .putInt("oriGramFolderSelectorStyle", oriGramFolderSelectorStyle).apply();
    }

    public static boolean isOriGramHideAllChats() { return oriGramHideAllChats; }
    public static void setOriGramHideAllChats(boolean enabled) {
        oriGramHideAllChats = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramHideAllChats", enabled).apply();
    }

    public static boolean isOriGramLoopFolders() { return oriGramLoopFolders; }
    public static void setOriGramLoopFolders(boolean enabled) {
        oriGramLoopFolders = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramLoopFolders", enabled).apply();
    }

    public static boolean isOriGramFolderCounterVisible() { return oriGramFolderCounterVisible; }
    public static boolean isOriGramFolderCounterUnmutedOnly() { return oriGramFolderCounterUnmutedOnly; }
    public static void setOriGramFolderCounterUnmutedOnly(boolean value) {
        oriGramFolderCounterUnmutedOnly = value;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramFolderCounterUnmutedOnly", value).apply();
    }
    public static int getOriGramFolderNamePosition() { return oriGramFolderNamePosition; }
    public static int getOriGramFolderCounterPosition() { return oriGramFolderCounterPosition; }

    public static void setOriGramFolderArrangement(int mode, boolean counterVisible, int namePosition, int counterPosition) {
        oriGramFolderMode = OriGramFolderLayout.normalize(mode);
        oriGramFolderCounterVisible = counterVisible;
        oriGramFolderNamePosition = OriGramFolderLayout.normalizeNamePosition(namePosition);
        oriGramFolderCounterPosition = OriGramFolderLayout.normalizeCounterPosition(counterPosition);
        MessagesController.getGlobalMainSettings().edit()
                .putInt("oriGramFolderMode", oriGramFolderMode)
                .putBoolean("oriGramFolderCounterVisible", counterVisible)
                .putInt("oriGramFolderNamePosition", oriGramFolderNamePosition)
                .putInt("oriGramFolderCounterPosition", oriGramFolderCounterPosition).apply();
    }

    public static void resetOriGramFolderArrangement() {
        setOriGramFolderCounterUnmutedOnly(false);
        setOriGramFolderArrangement(OriGramFolderLayout.TEXT, true, OriGramFolderLayout.RIGHT, OriGramFolderLayout.RIGHT);
    }

    public static boolean isOriGramCompactFolders() {
        return oriGramCompactFolders;
    }

    public static void setOriGramCompactFolders(boolean enabled) {
        oriGramCompactFolders = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramCompactFolders", enabled).apply();
    }

    public static boolean commentAfterForward() {
        return commentAfterForward;
    }

    public static void setCommentAfterForward(boolean enabled) {
        commentAfterForward = enabled;
        MessagesController.getGlobalMainSettings().edit().putBoolean("oriGramCommentAfterForward", enabled).apply();
    }

    public static boolean isOriGramQuickChannelSwipe() {
        return oriGramQuickChannelSwipe;
    }

    public static void setOriGramQuickChannelSwipe(boolean enabled) {
        oriGramQuickChannelSwipe = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramQuickChannelSwipe", enabled).apply();
    }

    public static boolean isOriGramQuickTopicSwipe() {
        return oriGramQuickTopicSwipe;
    }

    public static void setOriGramQuickTopicSwipe(boolean enabled) {
        oriGramQuickTopicSwipe = enabled;
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramQuickTopicSwipe", enabled).apply();
    }

    private static void saveOriGramSeconds() {
        // Persist all three keys even after the first local change, so the legacy fallback
        // cannot change the other two areas on the next launch.
        MessagesController.getGlobalMainSettings().edit()
                .putBoolean("oriGramShowSeconds", oriGramShowSeconds)
                .putBoolean("oriGramChatSeconds", oriGramChatSeconds)
                .putBoolean("oriGramChatListSeconds", oriGramChatListSeconds).apply();
    }

    public static void setOriGramSeconds(int area, boolean enabled) {
        switch (area) {
            case SECONDS_CHAT:
            case SECONDS_CHAT_LIST:
                oriGramChatSeconds = oriGramChatListSeconds = enabled;
                break;
            case SECONDS_OTHER: oriGramShowSeconds = enabled; break;
            default: throw new IllegalArgumentException("Unknown seconds area");
        }
        saveOriGramSeconds();
    }

    public static void setAllOriGramSeconds(boolean enabled) {
        oriGramChatSeconds = oriGramChatListSeconds = oriGramShowSeconds = enabled;
        saveOriGramSeconds();
    }

    public static void toggleOriGramShowSeconds() {
        setAllOriGramSeconds(getOriGramSecondsState() != 2);
    }

    public static void toggleCompactMode() {
        compactMode = !compactMode;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("compactMode", compactMode);
        editor.apply();
    }

    public static void toggleForceDisableTabletMode() {
        forceDisableTabletMode = !forceDisableTabletMode;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("forceDisableTabletMode", forceDisableTabletMode);
        editor.apply();
    }

    public static void toggleInappCamera() {
        inappCamera = !inappCamera;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("inappCamera", inappCamera);
        editor.apply();
    }

    public static void setDistanceSystemType(int type) {
        distanceSystemType = type;
        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("distanceSystemType", distanceSystemType);
        editor.apply();
        LocaleController.resetImperialSystemType();
    }

    public static void loadProxyList() {
        if (proxyListLoaded) {
            return;
        }
        final SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        final ProxySettings proxySettings = ProxySettings.fromSharedPreferences(preferences);

        proxyListLoaded = true;
        proxyList.clear();
        currentProxy = null;
        String list = preferences.getString("proxy_list", null);
        if (!TextUtils.isEmpty(list)) {
            byte[] bytes = Base64.decode(list, Base64.DEFAULT);
            SerializedData data = new SerializedData(bytes);
            int count = data.readInt32(false);
            if (count == -1) { // V2 or newer
                int version = data.readByte(false);

                if (version == PROXY_SCHEMA_V2 || version == PROXY_SCHEMA_V3) {
                    count = data.readInt32(false);

                    for (int i = 0; i < count; i++) {
                        final ProxyInfo info = ProxyInfo.fromSerializedData(version, data);
                        proxyList.add(0, info);
                        if (currentProxy == null && proxySettings.isValid()) {
                            if (Objects.equals(proxySettings, info.settings)) {
                                currentProxy = info;
                            }
                        }
                    }
                } else {
                    FileLog.e("Unknown proxy schema version: " + version);
                }
            } else {
                for (int a = 0; a < count; a++) {
                    final ProxyInfo info = ProxyInfo.fromSerializedData(0, data);
                    proxyList.add(0, info);
                    if (currentProxy == null && proxySettings.isValid()) {
                        if (Objects.equals(proxySettings, info.settings)) {
                            currentProxy = info;
                        }
                    }
                }
            }
            data.cleanup();
        }
        if (currentProxy == null && proxySettings.isValid()) {
            ProxyInfo info = currentProxy = new ProxyInfo(proxySettings);
            proxyList.add(0, info);
        }
    }

    public static void saveProxyList() {
        List<ProxyInfo> infoToSerialize = new ArrayList<>(proxyList);
        Collections.sort(infoToSerialize, (o1, o2) -> {
            long bias1 = SharedConfig.currentProxy == o1 ? -200000 : 0;
            if (!o1.available) {
                bias1 += 100000;
            }
            long bias2 = SharedConfig.currentProxy == o2 ? -200000 : 0;
            if (!o2.available) {
                bias2 += 100000;
            }
            return Long.compare(o1.ping + bias1, o2.ping + bias2);
        });
        SerializedData serializedData = new SerializedData();
        serializedData.writeInt32(-1);
        serializedData.writeByte(PROXY_CURRENT_SCHEMA_VERSION);
        int count = infoToSerialize.size();
        serializedData.writeInt32(count);
        for (int a = count - 1; a >= 0; a--) {
            ProxyInfo info = infoToSerialize.get(a);
            info.toSerializedData(serializedData);
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putString("proxy_list", Base64.encodeToString(serializedData.toByteArray(), Base64.NO_WRAP)).apply();
        serializedData.cleanup();
    }

    public static ProxyInfo addProxy(ProxyInfo proxyInfo) {
        loadProxyList();
        int count = proxyList.size();
        for (int a = 0; a < count; a++) {
            ProxyInfo info = proxyList.get(a);
            if (Objects.equals(proxyInfo.settings, info.settings)) {
                return info;
            }
        }
        proxyList.add(0, proxyInfo);
        saveProxyList();
        return proxyInfo;
    }

    public static boolean isProxyEnabled() {
        return MessagesController.getGlobalMainSettings().getBoolean("proxy_enabled", false) && currentProxy != null;
    }

    public static void deleteProxy(ProxyInfo proxyInfo) {
        if (currentProxy == proxyInfo) {
            currentProxy = null;
            SharedPreferences preferences = MessagesController.getGlobalMainSettings();
            boolean enabled = preferences.getBoolean("proxy_enabled", false);
            SharedPreferences.Editor editor = preferences.edit();
            editor.putString("proxy_ip", "");
            editor.putString("proxy_pass", "");
            editor.putString("proxy_user", "");
            editor.putString("proxy_secret", "");
            editor.putInt("proxy_type", 0);
            editor.putInt("proxy_port", 1080);
            editor.putBoolean("proxy_enabled", false);
            editor.apply();
            if (enabled) {
                ConnectionsManager.setProxySettings(false, null);
            }
        }
        proxyList.remove(proxyInfo);
        saveProxyList();
    }

    public static void checkSaveToGalleryFiles() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                File telegramPath = new File(Environment.getExternalStorageDirectory(), BuildVars.ORIGRAM_MEDIA_FOLDER);
                File imagePath = new File(telegramPath, BuildVars.ORIGRAM_MEDIA_FOLDER + " Images");
                imagePath.mkdir();
                File videoPath = new File(telegramPath, BuildVars.ORIGRAM_MEDIA_FOLDER + " Video");
                videoPath.mkdir();

                if (!BuildVars.NO_SCOPED_STORAGE) {
                    if (imagePath.isDirectory()) {
                        new File(imagePath, ".nomedia").delete();
                    }
                    if (videoPath.isDirectory()) {
                        new File(videoPath, ".nomedia").delete();
                    }
                } else {
                    if (imagePath.isDirectory()) {
                        AndroidUtilities.createEmptyFile(new File(imagePath, ".nomedia"));
                    }
                    if (videoPath.isDirectory()) {
                        AndroidUtilities.createEmptyFile(new File(videoPath, ".nomedia"));
                    }
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        });
    }

    public static int getConfiguredChatSwipeAction(int currentAccount, boolean right) {
        final int folders = SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS;
        if (chatSwipeAction == folders || oriGramRightSwipeAction == folders
                || chatSwipeAction < 0 && oriGramRightSwipeAction < 0
                && !MessagesController.getInstance(currentAccount).dialogFilters.isEmpty()) return folders;
        if (right) return oriGramRightSwipeAction < 0 ? CHAT_SWIPE_NONE : oriGramRightSwipeAction;
        return chatSwipeAction < 0 ? SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE : chatSwipeAction;
    }

    public static int getChatSwipeAction(int currentAccount) {
        return getChatSwipeAction(currentAccount, false);
    }

    public static int getChatSwipeAction(int currentAccount, boolean right) {
        int action = getConfiguredChatSwipeAction(currentAccount, right);
        if (action == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS
                && MessagesController.getInstance(currentAccount).dialogFilters.isEmpty()) {
            return right ? CHAT_SWIPE_NONE : SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE;
        }
        return action;
    }

    public static void updateChatListSwipeSetting(int newAction) {
        updateChatListSwipeSetting(false, newAction);
    }

    public static void updateChatListSwipeSetting(boolean right, int newAction) {
        final int folders = SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS;
        if (newAction < 0) {
            chatSwipeAction = oriGramRightSwipeAction = -1;
        } else if (newAction == folders) {
            chatSwipeAction = oriGramRightSwipeAction = folders;
        } else {
            if (chatSwipeAction == folders) chatSwipeAction = SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE;
            if (oriGramRightSwipeAction == folders) oriGramRightSwipeAction = CHAT_SWIPE_NONE;
            if (right) oriGramRightSwipeAction = newAction;
            else chatSwipeAction = newAction;
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putInt("ChatSwipeAction", chatSwipeAction)
                .putInt("OriGramRightSwipeAction", oriGramRightSwipeAction).apply();
    }

    public static void updateMessageSeenHintCount(int count) {
        messageSeenHintCount = count;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putInt("messageSeenCount", messageSeenHintCount).apply();
    }

    public static void updateEmojiInteractionsHintCount(int count) {
        emojiInteractionsHintCount = count;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putInt("emojiInteractionsHintCount", emojiInteractionsHintCount).apply();
    }

    public static void updateDayNightThemeSwitchHintCount(int count) {
        dayNightThemeSwitchHintCount = count;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putInt("dayNightThemeSwitchHintCount", dayNightThemeSwitchHintCount).apply();
    }

    public static void updateStealthModeSendMessageConfirm(int count) {
        stealthModeSendMessageConfirm = count;
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        preferences.edit().putInt("stealthModeSendMessageConfirm", stealthModeSendMessageConfirm).apply();
    }

    public final static int PERFORMANCE_CLASS_LOW = 0;
    public final static int PERFORMANCE_CLASS_AVERAGE = 1;
    public final static int PERFORMANCE_CLASS_HIGH = 2;

    @Retention(RetentionPolicy.SOURCE)
    @IntDef({
            PERFORMANCE_CLASS_LOW,
            PERFORMANCE_CLASS_AVERAGE,
            PERFORMANCE_CLASS_HIGH
    })
    public @interface PerformanceClass {}

    @PerformanceClass
    public static int getDevicePerformanceClass() {
        if (overrideDevicePerformanceClass != -1) {
            return overrideDevicePerformanceClass;
        }
        if (devicePerformanceClass == -1) {
            devicePerformanceClass = measureDevicePerformanceClass();
        }
        return devicePerformanceClass;
    }

    public static int measureDevicePerformanceClass() {
        int androidVersion = Build.VERSION.SDK_INT;
        int cpuCount = ConnectionsManager.CPU_COUNT;
        int memoryClass = ((ActivityManager) ApplicationLoader.applicationContext.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryClass();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != null) {
            int hash = Build.SOC_MODEL.toUpperCase().hashCode();
            for (int i = 0; i < LOW_SOC.length; ++i) {
                if (LOW_SOC[i] == hash) {
                    return PERFORMANCE_CLASS_LOW;
                }
            }
        }

        int totalCpuFreq = 0;
        int freqResolved = 0;
        for (int i = 0; i < cpuCount; i++) {
            try {
                RandomAccessFile reader = new RandomAccessFile(String.format(Locale.ENGLISH, "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", i), "r");
                String line = reader.readLine();
                if (line != null) {
                    totalCpuFreq += Utilities.parseInt(line) / 1000;
                    freqResolved++;
                }
                reader.close();
            } catch (Throwable ignore) {}
        }
        int maxCpuFreq = freqResolved == 0 ? -1 : (int) Math.ceil(totalCpuFreq / (float) freqResolved);

        long ram = -1;
        try {
            ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
            ((ActivityManager) ApplicationLoader.applicationContext.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(memoryInfo);
            ram = memoryInfo.totalMem;
        } catch (Exception ignore) {}

        int performanceClass;
        if (
            androidVersion < 21 ||
            cpuCount <= 2 ||
            memoryClass <= 100 ||
            cpuCount <= 4 && maxCpuFreq != -1 && maxCpuFreq <= 1250 ||
            cpuCount <= 4 && maxCpuFreq <= 1600 && memoryClass <= 128 && androidVersion <= 21 ||
            cpuCount <= 4 && maxCpuFreq <= 1300 && memoryClass <= 128 && androidVersion <= 24 ||
            ram != -1 && ram < 2L * 1024L * 1024L * 1024L
        ) {
            performanceClass = PERFORMANCE_CLASS_LOW;
        } else if (
            cpuCount < 8 ||
            memoryClass <= 160 ||
            maxCpuFreq != -1 && maxCpuFreq <= 2055 ||
            maxCpuFreq == -1 && cpuCount == 8 && androidVersion <= 23
        ) {
            performanceClass = PERFORMANCE_CLASS_AVERAGE;
        } else {
            performanceClass = PERFORMANCE_CLASS_HIGH;
        }
        if (BuildVars.LOGS_ENABLED) {
            FileLog.d("device performance info selected_class = " + performanceClass + " (cpu_count = " + cpuCount + ", freq = " + maxCpuFreq + ", memoryClass = " + memoryClass + ", android version " + androidVersion + ", manufacture " + Build.MANUFACTURER + ", screenRefreshRate=" + AndroidUtilities.screenRefreshRate + ", screenMaxRefreshRate=" + AndroidUtilities.screenMaxRefreshRate + ")");
        }

        return performanceClass;
    }

    public static String performanceClassName(int perfClass) {
        switch (perfClass) {
            case PERFORMANCE_CLASS_HIGH: return "HIGH";
            case PERFORMANCE_CLASS_AVERAGE: return "AVERAGE";
            case PERFORMANCE_CLASS_LOW: return "LOW";
            default: return "UNKNOWN";
        }
    }

    public static void setMediaColumnsCount(int count) {
        if (mediaColumnsCount != count) {
            mediaColumnsCount = count;
            ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putInt("mediaColumnsCount", mediaColumnsCount).apply();
        }
    }

    public static void setStoriesColumnsCount(int count) {
        if (storiesColumnsCount != count) {
            storiesColumnsCount = count;
            ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putInt("storiesColumnsCount", storiesColumnsCount).apply();
        }
    }

    public static void setFastScrollHintCount(int count) {
        if (fastScrollHintCount != count) {
            fastScrollHintCount = count;
            ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putInt("fastScrollHintCount", fastScrollHintCount).apply();
        }
    }

    public static void setDontAskManageStorage(boolean b) {
        dontAskManageStorage = b;
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE).edit().putBoolean("dontAskManageStorage", dontAskManageStorage).apply();
    }

    public static boolean canBlurChat() {
        return LiteMode.isBlurSupported() && (getDevicePerformanceClass() >= PERFORMANCE_CLASS_AVERAGE || BuildVars.DEBUG_PRIVATE_VERSION);
    }

    public static boolean chatBlurEnabled() {
        return canBlurChat() && LiteMode.isEnabled(LiteMode.FLAG_CHAT_BLUR);
    }

    public static class BackgroundActivityPrefs {
        private static SharedPreferences prefs;

        public static long getLastCheckedBackgroundActivity() {
            return prefs.getLong("last_checked", 0);
        }

        public static void setLastCheckedBackgroundActivity(long l) {
            prefs.edit().putLong("last_checked", l).apply();
        }

        public static int getDismissedCount() {
            return prefs.getInt("dismissed_count", 0);
        }

        public static void increaseDismissedCount() {
            prefs.edit().putInt("dismissed_count", getDismissedCount() + 1).apply();
        }
    }

    private static Boolean animationsEnabled;

    public static void setAnimationsEnabled(boolean b) {
        animationsEnabled = b;
    }

    public static boolean animationsEnabled() {
        if (animationsEnabled == null) {
            animationsEnabled = MessagesController.getGlobalMainSettings().getBoolean("view_animations", true);
        }
        return animationsEnabled;
    }

    public static SharedPreferences getPreferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("userconfing", Context.MODE_PRIVATE);
    }

    public static boolean deviceIsLow() {
        return getDevicePerformanceClass() == PERFORMANCE_CLASS_LOW;
    }

    public static boolean deviceIsAboveAverage() {
        return getDevicePerformanceClass() >= PERFORMANCE_CLASS_AVERAGE;
    }

    public static boolean deviceIsHigh() {
        return getDevicePerformanceClass() >= PERFORMANCE_CLASS_HIGH;
    }

    public static boolean deviceIsAverage() {
        return getDevicePerformanceClass() <= PERFORMANCE_CLASS_AVERAGE;
    }




    @Deprecated
    public static int getLegacyDevicePerformanceClass() {
        if (legacyDevicePerformanceClass == -1) {
            int androidVersion = Build.VERSION.SDK_INT;
            int cpuCount = ConnectionsManager.CPU_COUNT;
            int memoryClass = ((ActivityManager) ApplicationLoader.applicationContext.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryClass();
            int totalCpuFreq = 0;
            int freqResolved = 0;
            for (int i = 0; i < cpuCount; i++) {
                try {
                    RandomAccessFile reader = new RandomAccessFile(String.format(Locale.ENGLISH, "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", i), "r");
                    String line = reader.readLine();
                    if (line != null) {
                        totalCpuFreq += Utilities.parseInt(line) / 1000;
                        freqResolved++;
                    }
                    reader.close();
                } catch (Throwable ignore) {}
            }
            int maxCpuFreq = freqResolved == 0 ? -1 : (int) Math.ceil(totalCpuFreq / (float) freqResolved);

            if (androidVersion < 21 || cpuCount <= 2 || memoryClass <= 100 || cpuCount <= 4 && maxCpuFreq != -1 && maxCpuFreq <= 1250 || cpuCount <= 4 && maxCpuFreq <= 1600 && memoryClass <= 128 && androidVersion <= 21 || cpuCount <= 4 && maxCpuFreq <= 1300 && memoryClass <= 128 && androidVersion <= 24) {
                legacyDevicePerformanceClass = PERFORMANCE_CLASS_LOW;
            } else if (cpuCount < 8 || memoryClass <= 160 || maxCpuFreq != -1 && maxCpuFreq <= 2050 || maxCpuFreq == -1 && cpuCount == 8 && androidVersion <= 23) {
                legacyDevicePerformanceClass = PERFORMANCE_CLASS_AVERAGE;
            } else {
                legacyDevicePerformanceClass = PERFORMANCE_CLASS_HIGH;
            }
        }
        return legacyDevicePerformanceClass;
    }


    //DEBUG
    public static boolean drawActionBarShadow = true;

    private static void loadDebugConfig(SharedPreferences preferences) {
        drawActionBarShadow = preferences.getBoolean("drawActionBarShadow", true);
    }

    public static void saveDebugConfig() {
        SharedPreferences pref = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE);
        pref.edit().putBoolean("drawActionBarShadow", drawActionBarShadow);
    }



}
