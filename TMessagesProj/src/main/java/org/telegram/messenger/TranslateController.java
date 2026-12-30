package org.telegram.messenger;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.res.Resources;
import android.icu.text.Collator;
import android.text.TextUtils;
import android.util.LongSparseArray;
import android.util.Pair;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

import androidx.annotation.Nullable;


import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.InputSerializedData;
import org.telegram.tgnet.OutputSerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.TranslateAlert2;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.PremiumPreviewFragment;
import org.telegram.ui.RestrictedLanguagesSelectActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class TranslateController extends BaseController {

    public static final String UNKNOWN_LANGUAGE = "und";

    private static final int REQUIRED_TOTAL_MESSAGES_CHECKED = 6;
    private static final int REQUIRED_TOTAL_MESSAGES_CHECKED_AUTOTRANSLATE = 2;
    private static final float REQUIRED_PERCENTAGE_MESSAGES_TRANSLATABLE = .60F;
    private static final float REQUIRED_MIN_MESSAGES_TRANSLATABLE_AUTOTRANSLATE = 2;
    private static final float REQUIRED_MIN_PERCENTAGE_MESSAGES_UNKNOWN = .65F;
    private static final float REQUIRED_MIN_PERCENTAGE_MESSAGES_UNKNOWN_AUTOTRANSLATE = .80F;

    private static final int MAX_SYMBOLS_PER_REQUEST = 25000;
    private static final int MAX_MESSAGES_PER_REQUEST = 20;
    private static final int GROUPING_TRANSLATIONS_TIMEOUT = 80;

    private final LongSparseArray<Boolean> translatingDialogs = new LongSparseArray<>();
    private final Set<Long> translatableDialogs = new HashSet<>();
    private final HashMap<Long, TranslatableDecision> translatableDialogMessages = new HashMap<>();
    private final HashMap<Long, String> translateDialogLanguage = new HashMap<>();
    private final HashMap<Long, String> detectedDialogLanguage = new HashMap<>();
    private final HashMap<Long, HashMap<Integer, MessageObject>> keptReplyMessageObjects = new HashMap<>();
    private final Set<Long> hideTranslateDialogs = new HashSet<>();

    static class TranslatableDecision {
        Set<Integer> certainlyTranslatable = new HashSet<>();
        Set<Integer> unknown = new HashSet<>();
        Set<Integer> certainlyNotTranslatable = new HashSet<>();
    }

    private MessagesController messagesController;

    public TranslateController(MessagesController messagesController) {
        super(messagesController.currentAccount);
        this.messagesController = messagesController;

        AndroidUtilities.runOnUIThread(this::loadTranslatingDialogsCached, 150);
    }

    private boolean oriGramExternalChatEnabled() {
        return SharedConfig.translationExternalChat() && SharedConfig.translationProvider() != SharedConfig.TRANSLATE_TELEGRAM;
    }

    private boolean oriGramSafeText(MessageObject m) {
        return m != null && m.messageOwner != null && m.getId() > 0
                && !m.isSecret() && !m.isSecretMedia() && !m.isEphemeral()
                && !DialogObject.isEncryptedDialog(m.getDialogId()) && !m.messageOwner.noforwards
                && m.getDialogId() != UserObject.VERIFY && m.getDialogId() != 777000L
                && !m.isRestrictedMessage && !m.isSponsored() && !m.isPaidSuggestedPostProtected()
                && !m.isStoryMedia() && !getMessagesController().isPeerNoForwards(m.getDialogId());
    }

    private boolean oriGramExternalText(MessageObject m) {
        return oriGramExternalChatEnabled() && oriGramSafeText(m)
                && m.type != MessageObject.TYPE_ARTICLE && m.type != MessageObject.TYPE_POLL
                && !m.messageOwner.voiceTranscriptionOpen && !isMessageSummaryOpen(m)
                && m.messageOwner.rich_message == null && !TextUtils.isEmpty(m.messageOwner.message)
                && org.telegram.ui.Components.OriGramTranslationMarkup.supports(m.messageOwner.message, m.messageOwner.entities);
    }

    private String oriGramKey(MessageObject m, String language) {
        if (!oriGramExternalText(m)) return null;
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(org.telegram.ui.Components.OriGramTranslationMarkup.identity(m.messageOwner.message, m.messageOwner.entities)
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            int provider = SharedConfig.translationProvider();
            return org.telegram.ui.Components.OriGramTranslationEngine.transportKey(provider) + ":"
                    + org.telegram.ui.Components.OriGramTranslationEngine.sourceCode(provider, m.messageOwner.originalLanguage) + ":"
                    + org.telegram.ui.Components.OriGramTranslationLanguages.apiCode(provider, language) + ":"
                    + android.util.Base64.encodeToString(digest, android.util.Base64.NO_WRAP);
        } catch (java.security.NoSuchAlgorithmException e) {
            return null;
        }
    }

    /** Native cached results have no external marker. External results must match the exact engine, target and source. */
    public boolean isOriGramTranslationValid(MessageObject message) {
        if (message == null || message.messageOwner == null) return false;
        if (!oriGramExternalChatEnabled()) return message.messageOwner.oriGramTranslationKey == null;
        String key = oriGramKey(message, getDialogTranslateTo(message.getDialogId()));
        return key != null && TextUtils.equals(message.messageOwner.oriGramTranslationKey, key);
    }

    private static final class OriGramPending {
        final android.os.CancellationSignal signal = new android.os.CancellationSignal();
        final String key;
        final long dialogId;
        Runnable timeout;
        OriGramPending(String key, long dialogId) { this.key = key; this.dialogId = dialogId; }
        void cancel() {
            if (timeout != null) AndroidUtilities.cancelRunOnUIThread(timeout);
            signal.cancel();
        }
    }

    private final HashMap<String, OriGramPending> oriGramPending = new HashMap<>();
    private final android.util.LruCache<String, Long> oriGramFailures = new android.util.LruCache<>(256);

    private String oriGramMessageId(MessageObject message) {
        return message.getDialogId() + ":" + message.getId();
    }

    private void cancelOriGramTranslations(Long dialogId) {
        synchronized (this) {
            java.util.Iterator<OriGramPending> it = oriGramPending.values().iterator();
            while (it.hasNext()) {
                OriGramPending pending = it.next();
                if (dialogId == null || pending.dialogId == dialogId) {
                    it.remove();
                    pending.cancel();
                }
            }
            oriGramFailures.evictAll();
        }
    }

    public void oriGramTranslationSettingsChanged() {
        cancelAllTranslations();
        HashSet<Long> affected = new HashSet<>(translatableDialogs);
        for (int i = 0; i < translatingDialogs.size(); i++) affected.add(translatingDialogs.keyAt(i));
        for (long dialogId : affected) {
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, isTranslatingDialog(dialogId));
        }
    }

    private void checkOriGramTranslation(MessageObject message, String language, boolean onScreen, boolean keepReply) {
        String key = oriGramKey(message, language);
        if (key == null) return;
        if (key.equals(message.messageOwner.oriGramTranslationKey) && message.messageOwner.translatedText != null
                && TextUtils.equals(language, message.messageOwner.translatedToLanguage)) {
            if (keepReply) keepReplyMessage(message);
            return;
        }
        if (!onScreen || !org.telegram.ui.Components.OriGramTranslationLanguages.supports(SharedConfig.translationProvider(), language)) return;
        String id = oriGramMessageId(message);
        String failureKey = id + ":" + key;
        Long failedAt = oriGramFailures.get(failureKey);
        if (failedAt != null && android.os.SystemClock.elapsedRealtime() - failedAt < 30000) return;
        final OriGramPending pending = new OriGramPending(key, message.getDialogId());
        synchronized (this) {
            OriGramPending previous = oriGramPending.get(id);
            if (previous != null) {
                if (previous.key.equals(key)) return;
                previous.cancel();
            }
            oriGramPending.put(id, pending);
        }
        int provider = SharedConfig.translationProvider();
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslating, message);
        Utilities.Callback<TLRPC.TL_textWithEntities> done = value -> {
            synchronized (TranslateController.this) {
                if (oriGramPending.get(id) != pending) return;
                oriGramPending.remove(id);
            }
            pending.cancel();
            if (!key.equals(oriGramKey(message, getDialogTranslateTo(message.getDialogId())))
                    || !isTranslatingDialog(message.getDialogId()) || isTranslateDialogHidden(message.getDialogId())) return;
            if (value == null || TextUtils.isEmpty(value.text)) {
                oriGramFailures.put(failureKey, android.os.SystemClock.elapsedRealtime());
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, message);
                return;
            }
            TLRPC.TL_textWithEntities result = value;
            message.messageOwner.oriGramTranslationKey = key;
            message.messageOwner.translatedToLanguage = language;
            message.messageOwner.translatedText = result;
            message.messageOwner.translatedPoll = null;
            if (keepReply) keepReplyMessage(message);
            getMessagesStorage().updateMessageCustomParams(message.getDialogId(), message.messageOwner);
            message.updateTranslation(true);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, message);
            ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(message.getDialogId());
            if (dialogMessages != null) {
                for (MessageObject copy : dialogMessages) {
                    if (copy != null && copy.getId() == message.getId() && key.equals(oriGramKey(copy, language))) {
                        copy.messageOwner.oriGramTranslationKey = key;
                        copy.messageOwner.translatedToLanguage = language;
                        copy.messageOwner.translatedText = result;
                        if (copy.updateTranslation(true)) NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                        break;
                    }
                }
            }
        };
        pending.timeout = () -> done.run(null);
        AndroidUtilities.runOnUIThread(pending.timeout, 25000);
        org.telegram.ui.Components.OriGramTranslationMarkup.translate(currentAccount, provider,
                message.messageOwner.message, message.messageOwner.entities, message.messageOwner.originalLanguage,
                normalizeLanguage(language), pending.signal, done);
    }

    public boolean isFeatureAvailable() {
        return isChatTranslateEnabled() && (UserConfig.getInstance(currentAccount).isPremium() || oriGramExternalChatEnabled());
    }

    /** The user's per-account switch is separate from server and provider availability. */
    public boolean isChatTranslateRequested() {
        if (chatTranslateEnabled == null) {
            chatTranslateEnabled = messagesController.getMainSettings().getBoolean("translate_chat_button", true);
        }
        return chatTranslateEnabled;
    }

    public boolean isFeatureAvailable(long dialogId) {
        if (!isChatTranslateEnabled()) {
            return false;
        }
        if (oriGramExternalChatEnabled()) {
            return !DialogObject.isEncryptedDialog(dialogId) && !getMessagesController().isPeerNoForwards(dialogId);
        }
        return hasDialogAccess(dialogId);
    }

    /**
     * Whether this user may translate the whole chat: with Premium, in a channel with autotranslation, or in one opened
     * from News translated (feed_translations_neighbors_nopremium).
     */
    public boolean hasDialogAccess(long dialogId) {
        if (getUserConfig().isPremium()) return true;
        final TLGen_Chat chat = getMessagesController().getChat(-dialogId);
        if (chat != null && chat.autotranslation) return true;
        return newsDialogs.contains(dialogId) && getMessagesController().newsNeighborsTranslationAllowed();
    }

    private Boolean chatTranslateEnabled;
    private Boolean contextTranslateEnabled;

    public boolean isChatTranslateEnabled() {
        // A selected external engine requires consent; never fall back silently
        // to the native whole-chat translator when that consent is absent.
        if (SharedConfig.translationProvider() != SharedConfig.TRANSLATE_TELEGRAM) {
            return oriGramExternalChatEnabled() && isChatTranslateRequested();
        }
        return getMessagesController().isTranslationsAutoEnabled() && isChatTranslateRequested();
    }

    public boolean isContextTranslateEnabled() {
        if (!getMessagesController().isTranslationsManualEnabled()) {
            return false;
        }
        if (contextTranslateEnabled == null) {
            contextTranslateEnabled = messagesController.getMainSettings().getBoolean("translate_button", MessagesController.getGlobalMainSettings().getBoolean("translate_button", false));
        }
        return contextTranslateEnabled;
    }

    public void setContextTranslateEnabled(boolean enable) {
        messagesController.getMainSettings().edit().putBoolean("translate_button", contextTranslateEnabled = enable).apply();
    }

    public void setChatTranslateEnabled(boolean enable) {
        messagesController.getMainSettings().edit().putBoolean("translate_chat_button", chatTranslateEnabled = enable).apply();
    }

    public static boolean isMessageSummaryOpen(MessageObject messageObject) {
        return !SharedConfig.MessageOption.HIDE_MESSAGE_SUMMARY.enabled() && messageObject != null
                && messageObject.messageOwner != null && messageObject.messageOwner.summarizedOpen;
    }

    public static boolean isSummarizable(MessageObject messageObject) {
        return (
            !SharedConfig.MessageOption.HIDE_MESSAGE_SUMMARY.enabled() &&
            messageObject != null &&
            messageObject.messageOwner != null &&
            messageObject.messageOwner.summary_from_language != null &&
            !messageObject.isOutOwner() &&
            !messageObject.isRestrictedMessage &&
            !messageObject.isSponsored() &&
            (
                messageObject.type == MessageObject.TYPE_TEXT ||
                messageObject.type == MessageObject.TYPE_VIDEO ||
                messageObject.type == MessageObject.TYPE_PHOTO ||
//                messageObject.type == MessageObject.TYPE_VOICE ||
//                messageObject.type == MessageObject.TYPE_ROUND_VIDEO ||
                messageObject.type == MessageObject.TYPE_FILE ||
                messageObject.type == MessageObject.TYPE_MUSIC ||
                messageObject.type == MessageObject.TYPE_POLL
            ) && (
                !TextUtils.isEmpty(messageObject.messageOwner.message) &&
                messageObject.messageOwner.message.length() > 100
            )
        );
    }

    public static boolean isTranslatable(MessageObject messageObject) {
        return (
            messageObject != null &&
            messageObject.messageOwner != null &&
            !messageObject.isOutOwner() &&
            !messageObject.isRestrictedMessage &&
            !messageObject.isSponsored() &&
            !(MessageObject.getMedia(messageObject) instanceof TLRPC.TL_messageMediaWidget) &&
            (
                messageObject.type == MessageObject.TYPE_TEXT ||
                messageObject.type == MessageObject.TYPE_VIDEO ||
                messageObject.type == MessageObject.TYPE_PHOTO ||
                messageObject.type == MessageObject.TYPE_VOICE ||
                messageObject.type == MessageObject.TYPE_ROUND_VIDEO ||
                messageObject.type == MessageObject.TYPE_FILE ||
                messageObject.type == MessageObject.TYPE_MUSIC ||
                messageObject.type == MessageObject.TYPE_POLL ||
                messageObject.type == MessageObject.TYPE_ARTICLE
            ) && (
                !TextUtils.isEmpty(messageObject.messageOwner.message) ||
                MessageObject.getMedia(messageObject) instanceof TLRPC.TL_messageMediaPoll ||
                messageObject.messageOwner.rich_message != null ||
                (
                    messageObject.messageOwner.voiceTranscriptionOpen &&
                    !TextUtils.isEmpty(messageObject.messageOwner.voiceTranscription) &&
                    messageObject.messageOwner.voiceTranscriptionFinal
                )
            )
        );
    }

    public boolean isDialogTranslatable(long dialogId) {
        return (
            translatableDialogs.contains(dialogId) &&
            isFeatureAvailable(dialogId) &&
            !DialogObject.isEncryptedDialog(dialogId) &&
            getUserConfig().getClientUserId() != dialogId
            /* DialogObject.isChatDialog(dialogId) &&*/
        );
    }

    public boolean isTranslateDialogHidden(long dialogId) {
        if (hideTranslateDialogs.contains(dialogId)) {
            return true;
        }
        TLGen_ChatFull chatFull = getMessagesController().getChatFull(-dialogId);
        if (chatFull != null) {
            return chatFull.translations_disabled;
        }
        TLGen_UserFull userFull = getMessagesController().getUserFull(dialogId);
        if (userFull != null) {
            return userFull.translations_disabled;
        }
        return false;
    }

    private boolean isChatAutoTranslated(long dialogId) {
        if (!isDialogTranslatable(dialogId)) {
            return false;
        }
        final TLGen_Chat chat = getMessagesController().getChat(-dialogId);
        return chat != null && chat.autotranslation;
    }

    public boolean isTranslatingDialog(long dialogId) {
        return isFeatureAvailable(dialogId) && translatingDialogs.get(dialogId, isChatAutoTranslated(dialogId));
    }

    public void toggleTranslatingDialog(long dialogId) {
        toggleTranslatingDialog(dialogId, !isTranslatingDialog(dialogId));
    }

    public boolean toggleTranslatingDialog(long dialogId, boolean value) {
        boolean currentValue = isTranslatingDialog(dialogId), notified = false;
        if (value && !currentValue) {
            translatingDialogs.put(dialogId, true);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, true);
            notified = true;
        } else if (!value && currentValue) {
            translatingDialogs.put((Long) dialogId, false);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, false);
            cancelTranslations(dialogId);
            notified = true;
        }
        saveTranslatingDialogsCache();
        return notified;
    }

    // MARK: [NEWS-TRANSLATE] a post opened from News translated

    private static class NewsTranslation {
        int editDate;
        String from, to;
        TLRPC.TL_textWithEntities text;
    }

    /** News's translations of the posts opened from it, by dialog and message: their chat shows them without asking again */
    private final java.util.LinkedHashMap<String, NewsTranslation> newsTranslations = new java.util.LinkedHashMap<String, NewsTranslation>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<String, NewsTranslation> eldest) {
            return size() > 100;
        }
    };

    /** Channels opened from News translated, this session: translated without Premium too, their requests marked as News's. Any thread. */
    private final Set<Long> newsDialogs = java.util.Collections.synchronizedSet(new HashSet<>());
    /** the ref of messages.translateText and translateRichMessage for these channels, for statistics only */
    private static final String NEWS_REF = "news";

    /**
     * A post News shows translated (from → to) is opened, or previewed, in its chat: its translation is kept for the
     * chat's copies of the message, and a channel with no translation choice of its own (never turned on or off, never
     * hidden) is translated, as long as Translate Entire Chats is on and the language isn't on Do Not Translate. Premium's, or
     * feed_translations_neighbors_nopremium's (then for this session: hasDialogAccess).
     */
    public void openedNewsTranslation(MessageObject post, String from, String to) {
        if (post == null || post.messageOwner == null || TextUtils.isEmpty(from) || TextUtils.isEmpty(to) || from.equals(to)) return;
        final TLRPC.Message m = post.messageOwner;
        if (m.translatedText == null || TextUtils.isEmpty(m.translatedText.text) || !to.equals(m.translatedToLanguage)) return;
        final long dialogId = post.getDialogId();
        final NewsTranslation t = new NewsTranslation();
        t.editDate = m.edit_date;
        t.from = from;
        t.to = to;
        t.text = m.translatedText;
        synchronized (newsTranslations) {
            newsTranslations.put(dialogId + "_" + m.id, t);
        }
        if (!getMessagesController().newsNeighborsTranslationAllowed() || !isChatTranslateEnabled()) return;
        if (isTranslateDialogHidden(dialogId) || isLanguageRestricted(from)) return;
        final boolean wasTranslating = isTranslatingDialog(dialogId);
        newsDialogs.add(dialogId);
        if (translatingDialogs.indexOfKey(dialogId) >= 0) {
            // the channel's own choice stays; without Premium it may only now have come into effect
            if (!wasTranslating && isTranslatingDialog(dialogId)) {
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, true);
            }
            return;
        }
        synchronized (this) {
            translatableDialogs.add(dialogId);
            detectedDialogLanguage.put(dialogId, from);
            // the chat goes on in the language News translated it into
            if (!to.equals(getDialogTranslateTo(dialogId))) translateDialogLanguage.put(dialogId, to);
            translatingDialogs.put(dialogId, true);
        }
        saveTranslatingDialogsCache();
        // the chat's list preview, if it is this post
        ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(dialogId);
        if (dialogMessages != null) {
            for (MessageObject dialogMessage : dialogMessages) {
                if (dialogMessage != null && applyNewsTranslation(dialogMessage.messageOwner) && dialogMessage.updateTranslation()) {
                    NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                }
            }
        }
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, true);
    }

    /**
     * A copy of a post opened from News translated (not edited since) takes News's translation when its chat is
     * translated into the same language, kept with the message; whether it took it. Any thread.
     */
    public boolean applyNewsTranslation(TLRPC.Message m) {
        if (m == null || m.id <= 0 || oriGramExternalChatEnabled()) return false;
        final NewsTranslation t;
        synchronized (newsTranslations) {
            if (newsTranslations.isEmpty()) return false;
            t = newsTranslations.get(MessageObject.getDialogId(m) + "_" + m.id);
        }
        if (t == null || t.editDate != m.edit_date) return false;
        if (m.translatedText != null && t.to.equals(m.translatedToLanguage)) return false;
        // only into the language the chat is translated into
        if (!t.to.equals(getDialogTranslateTo(MessageObject.getDialogId(m)))) return false;
        m.translatedText = t.text;
        m.translatedToLanguage = t.to;
        m.translatedPoll = null;
        if (m.originalLanguage == null) m.originalLanguage = t.from;
        getMessagesStorage().updateMessageCustomParams(MessageObject.getDialogId(m), m);
        return true;
    }

    public static String currentLanguage() {
        String lang = LocaleController.getInstance().getCurrentLocaleInfo().pluralLangCode;
        if (lang != null) {
            lang = lang.split("_")[0];
        }
        return lang;
    }

    public String getDialogTranslateTo(long dialogId) {
        String lang = translateDialogLanguage.get(dialogId);
        if (lang == null) {
            lang = TranslateAlert2.getToLanguage();
            if (lang == null || lang.equals(getDialogDetectedLanguage(dialogId))) {
                lang = currentLanguage();
            }
        }
        if ("nb".equals(lang)) {
            lang = "no";
        }
        return lang;
    }

    public void setDialogTranslateTo(long dialogId, String language) {
        if (TextUtils.equals(getDialogTranslateTo(dialogId), language)) {
            return;
        }

        boolean wasTranslating = isTranslatingDialog(dialogId);

        if (wasTranslating) {
            AndroidUtilities.runOnUIThread(() -> {
                synchronized (TranslateController.this) {
                    translateDialogLanguage.put(dialogId, language);
                    translatingDialogs.put(dialogId, true);
                    saveTranslatingDialogsCache();
                }
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, true);
            }, 150);
        } else {
            synchronized (TranslateController.this) {
                translateDialogLanguage.put(dialogId, language);
            }
        }

        cancelTranslations(dialogId);
        synchronized (this) {
            translatingDialogs.put(dialogId, false);
        }
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, false);

        TranslateAlert2.setToLanguage(language);
    }

    public void updateDialogFull(long dialogId) {
        if (!isFeatureAvailable(dialogId) || !isDialogTranslatable(dialogId)) {
            return;
        }

        final boolean wasHidden = hideTranslateDialogs.contains(dialogId);

        boolean hidden = false;
        TLGen_ChatFull chatFull = getMessagesController().getChatFull(-dialogId);
        if (chatFull != null) {
            hidden = chatFull.translations_disabled;
        } else {
            TLGen_UserFull userFull = getMessagesController().getUserFull(dialogId);
            if (userFull != null) {
                hidden = userFull.translations_disabled;
            }
        }

        synchronized (this) {
            if (hidden) {
                hideTranslateDialogs.add(dialogId);
                translatingDialogs.remove(dialogId);
            } else {
                hideTranslateDialogs.remove(dialogId);
            }
        }

        if (wasHidden != hidden) {
            saveTranslatingDialogsCache();
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, isTranslatingDialog(dialogId));
        }
    }

    public void setHideTranslateDialog(long dialogId, boolean hide) {
        setHideTranslateDialog(dialogId, hide, false);
    }

    public void setHideTranslateDialog(long dialogId, boolean hide, boolean doNotNotify) {
        TLMethod_messages_togglePeerTranslations req = new TLMethod_messages_togglePeerTranslations();
        req.peer = getMessagesController().getInputPeer(dialogId);
        req.disabled = hide;
        getConnectionsManager().sendRequest(req, null);

        TLGen_ChatFull chatFull = getMessagesController().getChatFull(-dialogId);
        if (chatFull != null) {
            chatFull.translations_disabled = hide;
            getMessagesStorage().updateChatInfo(chatFull, true);
        }
        TLGen_UserFull userFull = getMessagesController().getUserFull(dialogId);
        if (userFull != null) {
            userFull.translations_disabled = hide;
            getMessagesStorage().updateUserInfo(userFull, true);
        }

        synchronized (this) {
            if (hide) {
                hideTranslateDialogs.add(dialogId);
                translatingDialogs.remove(dialogId);
            } else {
                hideTranslateDialogs.remove(dialogId);
            }
        }
        saveTranslatingDialogsCache();

        if (!doNotNotify) {
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, isTranslatingDialog(dialogId));
        }
    }

    private static final List<String> languagesOrder = Arrays.asList(
        "en", "ar", "zh", "fr", "de", "it", "ja", "ko", "pt", "ru", "es", "uk"
    );

    private static final List<String> allLanguages = Arrays.asList(
        "af", "sq", "am", "ar", "hy", "az", "eu", "be", "bn", "bs", "bg", "ca",
        "ceb", "zh-cn", "zh", "zh-tw", "co", "hr", "cs", "da", "nl", "en", "eo",
        "et", "fi", "fr", "fy", "gl", "ka", "de", "el", "gu", "ht", "ha", "haw",
        "he", "hi", "hmn", "hu", "is", "ig", "id", "ga", "it", "ja", "jv",
        "kn", "kk", "km", "rw", "ko", "ku", "ky", "lo", "la", "lv", "lt", "lb",
        "mk", "mg", "ms", "ml", "mt", "mi", "mr", "mn", "my", "ne", "no", "ny",
        "or", "ps", "fa", "pl", "pt", "pt-br", "pa", "ro", "ru", "sm", "gd", "sr", "st",
        "sn", "sd", "si", "sk", "sl", "so", "es", "su", "sw", "sv", "tl", "tg",
        "ta", "tt", "te", "th", "tr", "tk", "uk", "ur", "ug", "uz", "vi", "cy",
        "xh", "yi", "yo", "zu"
    );

    public static class Language {
        public String code;
        public String displayName;
        public String ownDisplayName;

        public String q;
    }

    public static ArrayList<Language> getLanguages() {
        ArrayList<Language> result = new ArrayList<>();
        for (int i = 0; i < allLanguages.size(); ++i) {
            Language language = new Language();
            language.code = allLanguages.get(i);
            if ("no".equals(language.code)) {
                language.code = "nb";
            }
            language.displayName = TranslateAlert2.capitalFirst(TranslateAlert2.languageName(language.code));
            language.ownDisplayName = TranslateAlert2.capitalFirst(TranslateAlert2.systemLanguageName(language.code, true));
            if (language.displayName == null) {
                continue;
            }
            language.q = (language.displayName + " " + (language.ownDisplayName == null ? "" : language.ownDisplayName)).toLowerCase();
            result.add(language);
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            Collator collator = Collator.getInstance(Locale.getDefault());
            Collections.sort(result, (lng1, lng2) -> collator.compare(lng1.displayName, lng2.displayName));
        } else {
            Collections.sort(result, Comparator.comparing(lng -> lng.displayName));
        }
        return result;
    }

    private static LinkedHashSet<String> suggestedLanguageCodes = null;
    public static void invalidateSuggestedLanguageCodes() {
        suggestedLanguageCodes = null;
    }
    public static void analyzeSuggestedLanguageCodes() {
        LinkedHashSet<String> langs = new LinkedHashSet<>();
        try {
            langs.add(LocaleController.getInstance().getCurrentLocaleInfo().pluralLangCode);
        } catch (Exception e1) {
            FileLog.e(e1);
        }
        try {
            langs.add(Resources.getSystem().getConfiguration().locale.getLanguage());
        } catch (Exception e2) {
            FileLog.e(e2);
        }
        try {
            langs.addAll(RestrictedLanguagesSelectActivity.getRestrictedLanguages());
        } catch (Exception e3) {
            FileLog.e(e3);
        }
        try {
            InputMethodManager imm = (InputMethodManager) ApplicationLoader.applicationContext.getSystemService(Context.INPUT_METHOD_SERVICE);
            List<InputMethodInfo> ims = imm.getEnabledInputMethodList();
            for (InputMethodInfo method : ims) {
                List<InputMethodSubtype> submethods = imm.getEnabledInputMethodSubtypeList(method, true);
                for (InputMethodSubtype submethod : submethods) {
                    if ("keyboard".equals(submethod.getMode())) {
                        String currentLocale = submethod.getLocale();
                        if (currentLocale != null && currentLocale.contains("_")) {
                            currentLocale = currentLocale.split("_")[0];
                        }
                        if (TranslateAlert2.languageName(currentLocale) != null) {
                            langs.add(currentLocale);
                        }
                    }
                }
            }
        } catch (Exception e4) {
            FileLog.e(e4);
        }
        suggestedLanguageCodes = langs;
    }

    public static ArrayList<Language> getSuggestedLanguages(String except) {
        ArrayList<Language> result = new ArrayList<>();
        if (suggestedLanguageCodes == null) {
            analyzeSuggestedLanguageCodes();
            if (suggestedLanguageCodes == null) {
                return result;
            }
        }
        Iterator<String> i = suggestedLanguageCodes.iterator();
        while (i.hasNext()) {
            final String code = i.next();
            if (TextUtils.equals(code, except) || "no".equals(except) && "nb".equals(code) || "nb".equals(except) && "no".equals(code)) {
                continue;
            }
            Language language = new Language();
            language.code = code;
            if ("no".equals(language.code)) {
                language.code = "nb";
            }
            language.displayName = TranslateAlert2.capitalFirst(TranslateAlert2.languageName(language.code));
            language.ownDisplayName = TranslateAlert2.capitalFirst(TranslateAlert2.systemLanguageName(language.code, true));
            if (language.displayName == null) {
                continue;
            }
            language.q = (language.displayName + " " + language.ownDisplayName).toLowerCase();
            result.add(language);
        }
        return result;
    }

    public static ArrayList<LocaleController.LocaleInfo> getLocales() {
        HashMap<String, LocaleController.LocaleInfo> languages = LocaleController.getInstance().languagesDict;
        ArrayList<LocaleController.LocaleInfo> locales = new ArrayList<>(languages.values());
        for (int i = 0; i < locales.size(); ++i) {
            LocaleController.LocaleInfo locale = locales.get(i);
            if (locale == null || locale.shortName != null && locale.shortName.endsWith("_raw") || !"remote".equals(locale.pathToFile)) {
                locales.remove(i);
                i--;
            }
        }

        final LocaleController.LocaleInfo currentLocale = LocaleController.getInstance().getCurrentLocaleInfo();
        Comparator<LocaleController.LocaleInfo> comparator = (o, o2) -> {
            if (o == currentLocale) {
                return -1;
            } else if (o2 == currentLocale) {
                return 1;
            }
            final int index1 = languagesOrder.indexOf(o.pluralLangCode);
            final int index2 = languagesOrder.indexOf(o2.pluralLangCode);
            if (index1 >= 0 && index2 >= 0) {
                return index1 - index2;
            } else if (index1 >= 0) {
                return -1;
            } else if (index2 >= 0) {
                return 1;
            }
            if (o.serverIndex == o2.serverIndex) {
                return o.name.compareTo(o2.name);
            }
            if (o.serverIndex > o2.serverIndex) {
                return 1;
            } else if (o.serverIndex < o2.serverIndex) {
                return -1;
            }
            return 0;
        };
        Collections.sort(locales, comparator);

        return locales;
    }

    public void checkRestrictedLanguagesUpdate() {
        synchronized (this) {
            translatableDialogMessages.clear();

            ArrayList<Long> toNotify = new ArrayList<>();
            for (long dialogId : translatableDialogs) {
                String language = detectedDialogLanguage.get(dialogId);
                if (language != null && isLanguageRestricted(language)) {
                    cancelTranslations(dialogId);
                    translatingDialogs.remove(dialogId);
                    toNotify.add(dialogId);
                }
            }
            translatableDialogs.clear();
            saveTranslatingDialogsCache();

            for (long dialogId : toNotify) {
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogTranslate, dialogId, false);
            }
        }
    }

    @Nullable
    public String getDialogDetectedLanguage(long dialogId) {
        return detectedDialogLanguage.get(dialogId);
    }

    public void checkTranslation(MessageObject messageObject, boolean onScreen) {
        checkTranslation(messageObject, onScreen, false);
    }

    private void checkTranslation(MessageObject messageObject, boolean onScreen, boolean keepReply) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return;
        }

        final long dialogId = messageObject.getDialogId();

        if (onScreen && isMessageSummaryOpen(messageObject) && messageObject.messageOwner.summaryText == null && !isTranslatingDialog(messageObject.getDialogId())) {
            final MessageObject finalMessageObject = messageObject;
            pushToSummarize(finalMessageObject, null, (text) -> {
                finalMessageObject.messageOwner.summaryText = text;
                if (text == null) {
                    finalMessageObject.messageOwner.summarizedOpen = false;
                }

                getMessagesStorage().updateMessageCustomParams(dialogId, finalMessageObject.messageOwner);
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject, true);
            });
        }

        if (!isFeatureAvailable(dialogId)) {
            return;
        }

        if (!keepReply && messageObject.replyMessageObject != null) {
            checkTranslation(messageObject.replyMessageObject, onScreen, true);
        }

        if (!isTranslatable(messageObject)) {
            return;
        }

        if (!isTranslatingDialog(dialogId)) {
            checkLanguage(messageObject);
            return;
        }

        if (isTranslateDialogHidden(dialogId)) {
            return;
        }

        final String language = getDialogTranslateTo(dialogId);
        if (oriGramExternalText(messageObject)) {
            checkOriGramTranslation(messageObject, language, onScreen, keepReply);
            return;
        }
        if (messageObject.messageOwner.oriGramTranslationKey != null) {
            messageObject.messageOwner.oriGramTranslationKey = null;
            messageObject.messageOwner.translatedText = null;
            messageObject.messageOwner.translatedToLanguage = null;
        }
        // The selected external engine handles only eligible text. Unsupported or
        // protected messages stay original rather than silently switching providers.
        if (oriGramExternalChatEnabled()) return;
        MessageObject potentialReplyMessageObject;
        if (!keepReply && messageObject.type != MessageObject.TYPE_ARTICLE && (
                (messageObject.messageOwner.voiceTranscriptionOpen && messageObject.messageOwner.voiceTranscriptionFinal ? messageObject.messageOwner.translatedVoiceTranscription : messageObject.messageOwner.translatedText) == null && messageObject.messageOwner.translatedPoll == null ||
                messageObject.messageOwner.translatedPoll != null && !PollText.isFullyTranslated(messageObject, messageObject.messageOwner.translatedPoll) ||
                !language.equals(messageObject.messageOwner.translatedToLanguage)
            ) &&
            (potentialReplyMessageObject = findReplyMessageObject(dialogId, messageObject.getId())) != null && potentialReplyMessageObject.messageOwner.oriGramTranslationKey == null
        ) {
            messageObject.messageOwner.translatedToLanguage = potentialReplyMessageObject.messageOwner.translatedToLanguage;
            messageObject.messageOwner.translatedText = potentialReplyMessageObject.messageOwner.translatedText;
            messageObject.messageOwner.translatedPoll = potentialReplyMessageObject.messageOwner.translatedPoll;
            messageObject = potentialReplyMessageObject;
        }

        if (onScreen && isTranslatingDialog(dialogId)) {
            final MessageObject finalMessageObject = messageObject;
            if (finalMessageObject.type == MessageObject.TYPE_ARTICLE) {
                if (finalMessageObject.messageOwner.translatedRichMessage == null || !language.equals(finalMessageObject.messageOwner.translatedToLanguage)) {
                    NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslating, finalMessageObject);
                    pushRichMessageToTranslate(finalMessageObject, language, (id, rich, lang) -> {
                        if (finalMessageObject.getId() != id) {
                            FileLog.e("wtf, asked to translate " + finalMessageObject.getId() + " rich message but got " + id + "!");
                        }
                        finalMessageObject.messageOwner.translatedToLanguage = lang;
                        finalMessageObject.messageOwner.translatedText = null;
                        finalMessageObject.messageOwner.translatedVoiceTranscription = null;
                        finalMessageObject.messageOwner.translatedPoll = null;
                        finalMessageObject.messageOwner.translatedRichMessage = rich;
                        if (keepReply) {
                            keepReplyMessage(finalMessageObject);
                        }

                        getMessagesStorage().updateMessageCustomParams(dialogId, finalMessageObject.messageOwner);
                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject);

                        ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(dialogId);
                        if (dialogMessages != null) {
                            for (int i = 0; i < dialogMessages.size(); ++i) {
                                MessageObject dialogMessage = dialogMessages.get(i);
                                if (dialogMessage != null && dialogMessage.getId() == finalMessageObject.getId()) {
                                    dialogMessage.messageOwner.translatedToLanguage = lang;
                                    dialogMessage.messageOwner.translatedRichMessage = rich;
                                    if (dialogMessage.updateTranslation()) {
                                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                                    }
                                    break;
                                }
                            }
                        }
                    });
                }
            } else if (isMessageSummaryOpen(finalMessageObject)) {
                if (finalMessageObject.messageOwner.translatedSummaryText == null || !language.equals(finalMessageObject.messageOwner.translatedSummaryLanguage)) {
                    pushToSummarize(finalMessageObject, language, text -> {
                        finalMessageObject.messageOwner.translatedSummaryLanguage = text != null ? language : null;
                        finalMessageObject.messageOwner.translatedSummaryText = text;
                        if (text == null) {
                            finalMessageObject.messageOwner.summarizedOpen = false;
                        }

                        getMessagesStorage().updateMessageCustomParams(dialogId, finalMessageObject.messageOwner);
                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject, true);
                    });
                }
            } else if (
                (finalMessageObject.messageOwner.voiceTranscriptionOpen && finalMessageObject.messageOwner.voiceTranscriptionFinal ? finalMessageObject.messageOwner.translatedVoiceTranscription : finalMessageObject.messageOwner.translatedText) == null &&
                finalMessageObject.messageOwner.translatedPoll == null ||
                finalMessageObject.messageOwner.translatedPoll != null && !PollText.isFullyTranslated(finalMessageObject, finalMessageObject.messageOwner.translatedPoll) ||
                !language.equals(finalMessageObject.messageOwner.translatedToLanguage)
            ) {
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslating, finalMessageObject);
                if (MessageObject.getMedia(finalMessageObject) instanceof TLRPC.TL_messageMediaPoll) {
                    pushPollToTranslate(finalMessageObject, language, (id, poll, lang) -> {
                        if (finalMessageObject.getId() != id) {
                            FileLog.e("wtf, asked to translate " + finalMessageObject.getId() + " poll but got " + id + "!");
                        }
                        finalMessageObject.messageOwner.translatedToLanguage = lang;
                        finalMessageObject.messageOwner.translatedText = null;
                        finalMessageObject.messageOwner.translatedVoiceTranscription = null;
                        finalMessageObject.messageOwner.translatedPoll = poll;
                        if (keepReply) {
                            keepReplyMessage(finalMessageObject);
                        }

                        getMessagesStorage().updateMessageCustomParams(dialogId, finalMessageObject.messageOwner);
                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject);

                        ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(dialogId);
                        if (dialogMessages != null) {
                            for (int i = 0; i < dialogMessages.size(); ++i) {
                                MessageObject dialogMessage = dialogMessages.get(i);
                                if (dialogMessage != null && dialogMessage.getId() == finalMessageObject.getId()) {
                                    dialogMessage.messageOwner.translatedToLanguage = lang;
                                    dialogMessage.messageOwner.translatedText = null;
                                    dialogMessage.messageOwner.translatedVoiceTranscription = null;
                                    dialogMessage.messageOwner.translatedPoll = poll;
                                    if (dialogMessage.updateTranslation()) {
                                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                                    }
                                    break;
                                }
                            }
                        }
                    });
                } else if (!(finalMessageObject.messageOwner.voiceTranscriptionOpen && finalMessageObject.messageOwner.voiceTranscriptionFinal) && applyNewsTranslation(finalMessageObject.messageOwner)) {
                    // [NEWS-TRANSLATE] News has this post translated already
                    if (keepReply) {
                        keepReplyMessage(finalMessageObject);
                    }
                    NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject);
                } else {
                    pushToTranslate(finalMessageObject, language, (isTranscription, id, text, lang) -> {
                        if (finalMessageObject.getId() != id) {
                            FileLog.e("wtf, asked to translate " + finalMessageObject.getId() + " but got " + id + "!");
                        }
                        finalMessageObject.messageOwner.translatedToLanguage = lang;
                        if (isTranscription) {
                            finalMessageObject.messageOwner.translatedVoiceTranscription = text;
                        } else {
                            finalMessageObject.messageOwner.translatedText = text;
                        }
                        finalMessageObject.messageOwner.translatedPoll = null;
                        if (keepReply) {
                            keepReplyMessage(finalMessageObject);
                        }

                        getMessagesStorage().updateMessageCustomParams(dialogId, finalMessageObject.messageOwner);
                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, finalMessageObject);

                        ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(dialogId);
                        if (dialogMessages != null) {
                            for (int i = 0; i < dialogMessages.size(); ++i) {
                                MessageObject dialogMessage = dialogMessages.get(i);
                                if (dialogMessage != null && dialogMessage.getId() == finalMessageObject.getId()) {
                                    dialogMessage.messageOwner.translatedToLanguage = lang;
                                    if (isTranscription) {
                                        dialogMessage.messageOwner.translatedVoiceTranscription = text;
                                    } else {
                                        dialogMessage.messageOwner.translatedText = text;
                                    }
                                    dialogMessage.messageOwner.translatedPoll = null;
                                    if (dialogMessage.updateTranslation()) {
                                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                                    }
                                    break;
                                }
                            }
                        }
                    });
                }
            } else if (keepReply) {
                keepReplyMessage(messageObject);
            }
        }
    }

    public void invalidateTranslation(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return;
        }
        final long dialogId = messageObject.getDialogId();
        if (!isFeatureAvailable(dialogId)) {
            return;
        }
        messageObject.messageOwner.translatedToLanguage = null;
        messageObject.messageOwner.translatedText = null;
        messageObject.messageOwner.translatedVoiceTranscription = null;
        messageObject.messageOwner.translatedPoll = null;
        messageObject.messageOwner.summaryText = null;
        messageObject.messageOwner.translatedSummaryText = null;
        messageObject.messageOwner.translatedSummaryLanguage = null;
        getMessagesStorage().updateMessageCustomParams(dialogId, messageObject.messageOwner);
        AndroidUtilities.runOnUIThread(() -> {
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messageTranslated, messageObject, false, isTranslatingDialog(dialogId));
        });
    }

    public void checkDialogMessage(long dialogId) {
        if (isFeatureAvailable(dialogId)) {
            checkDialogMessageSure(dialogId);
        }
    }

    public void checkDialogMessageSure(long dialogId) {
        if (!translatingDialogs.get(dialogId, isChatAutoTranslated(dialogId))) {
            return;
        }
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            final ArrayList<MessageObject> dialogMessages = messagesController.dialogMessage.get(dialogId);
            if (dialogMessages == null) {
                return;
            }
            ArrayList<TLRPC.Message> customProps = new ArrayList<>();
            for (int i = 0; i < dialogMessages.size(); ++i) {
                MessageObject dialogMessage = dialogMessages.get(i);
                if (dialogMessage == null || dialogMessage.messageOwner == null) {
                    customProps.add(null);
                    continue;
                }
                customProps.add(getMessagesStorage().getMessageWithCustomParamsOnlyInternal(dialogMessage.getId(), dialogMessage.getDialogId()));
            }
            AndroidUtilities.runOnUIThread(() -> {
                boolean updated = false;
                for (int i = 0; i < Math.min(customProps.size(), dialogMessages.size()); ++i) {
                    MessageObject dialogMessage = dialogMessages.get(i);
                    TLRPC.Message props = customProps.get(i);
                    if (dialogMessage == null || dialogMessage.messageOwner == null || props == null) {
                        continue;
                    }
                    dialogMessage.messageOwner.translatedText = props.translatedText;
                    dialogMessage.messageOwner.translatedPoll = props.translatedPoll;
                    dialogMessage.messageOwner.translatedToLanguage = props.translatedToLanguage;
                    if (dialogMessage.updateTranslation(false)) {
                        updated = true;
                    }
                }
                if (updated) {
                    NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateInterfaces, 0);
                }
            });
        });
    }


    public void cleanup() {
        cancelAllTranslations();
        resetTranslatingDialogsCache();

        translatingDialogs.clear();
        translatableDialogs.clear();
        translatableDialogMessages.clear();
        translateDialogLanguage.clear();
        detectedDialogLanguage.clear();
        keptReplyMessageObjects.clear();
        hideTranslateDialogs.clear();
        synchronized (newsTranslations) { newsTranslations.clear(); }
        session++;
        pendingLanguageChecks.clear();
        loadingSummarizations.clear();
        detectingCaptions.clear();
        for (var caption : translatingCaptions.values()) getConnectionsManager().cancelRequest(caption.requestId, true);
        translatingCaptions.clear();
        org.telegram.ui.Components.OriGramTranslationEngine.clearAccount(currentAccount);
        newsDialogs.clear();
    }

    public void reset() {
        translatableDialogMessages.clear();
        detectedDialogLanguage.clear();
    }

    private static String getDetectLanguageText(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return null;
        }
        if (!TextUtils.isEmpty(messageObject.messageOwner.message)) {
            return messageObject.messageOwner.message;
        }
        if (messageObject.type == MessageObject.TYPE_ARTICLE && !TextUtils.isEmpty(messageObject.messageText)) {
            return messageObject.messageText.toString();
        }
        return null;
    }

    private int session;
    private final HashSet<String> pendingLanguageChecks = new HashSet<>();
    private void checkLanguage(MessageObject messageObject) {
        if (!LanguageDetector.hasSupport()) {
            return;
        }
        final String detectText = getDetectLanguageText(messageObject);
        if (!isTranslatable(messageObject) || messageObject.messageOwner == null || TextUtils.isEmpty(detectText)) {
            return;
        }
        if (messageObject.messageOwner.originalLanguage != null) {
            checkDialogTranslatable(messageObject);
            return;
        }

        final long dialogId = messageObject.getDialogId();
        final int generation = session;
        if (isDialogTranslatable(dialogId)) return;
        final String key = oriGramMessageId(messageObject);
        if (!pendingLanguageChecks.add(key)) return;

        Utilities.stageQueue.postRunnable(() -> {
            LanguageDetector.StringCallback finish = lng -> AndroidUtilities.runOnUIThread(() -> {
                if (generation != session) return;
                pendingLanguageChecks.remove(key);
                if (!TextUtils.equals(detectText, getDetectLanguageText(messageObject))) return;
                messageObject.messageOwner.originalLanguage = lng != null ? lng : UNKNOWN_LANGUAGE;
                getMessagesStorage().updateMessageCustomParams(dialogId, messageObject.messageOwner);
                if (lng != null) checkDialogTranslatable(messageObject);
            });
            LanguageDetector.detectLanguage(detectText, finish, err -> finish.run(null));
        });
    }

    private void checkDialogTranslatable(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return;
        }

        final long dialogId = messageObject.getDialogId();
        TranslatableDecision translatableMessages = translatableDialogMessages.get(dialogId);
        if (translatableMessages == null) {
            translatableDialogMessages.put(dialogId, translatableMessages = new TranslatableDecision());
        }

        final boolean isUnknown = isTranslatable(messageObject) && (
            messageObject.messageOwner.originalLanguage == null ||
            UNKNOWN_LANGUAGE.equals(messageObject.messageOwner.originalLanguage)
        );
        final boolean translatable = (
            isTranslatable(messageObject) &&
            messageObject.messageOwner.originalLanguage != null &&
            !UNKNOWN_LANGUAGE.equals(messageObject.messageOwner.originalLanguage) &&
            !isLanguageRestricted(messageObject.messageOwner.originalLanguage)
        );

        if (isUnknown) {
            translatableMessages.unknown.add(messageObject.getId());
        } else {
            (translatable ? translatableMessages.certainlyTranslatable : translatableMessages.certainlyNotTranslatable).add(messageObject.getId());
        }

        if (!isUnknown) {
            detectedDialogLanguage.put(dialogId, messageObject.messageOwner.originalLanguage);
        }

        final int translatableCount = translatableMessages.certainlyTranslatable.size();
        final int unknownCount = translatableMessages.unknown.size();
        final int notTranslatableCount = translatableMessages.certainlyNotTranslatable.size();
        final int totalCount = translatableCount + unknownCount + notTranslatableCount;
        final boolean autotranslation = isChatAutoTranslated(dialogId);
        if (
            totalCount >= (autotranslation ? REQUIRED_TOTAL_MESSAGES_CHECKED_AUTOTRANSLATE : REQUIRED_TOTAL_MESSAGES_CHECKED) &&
            (autotranslation ?
                translatableCount >= REQUIRED_MIN_MESSAGES_TRANSLATABLE_AUTOTRANSLATE :
                (translatableCount / (float) (translatableCount + notTranslatableCount)) >= REQUIRED_PERCENTAGE_MESSAGES_TRANSLATABLE
            ) &&
            (unknownCount / (float) totalCount) < (autotranslation ? REQUIRED_MIN_PERCENTAGE_MESSAGES_UNKNOWN_AUTOTRANSLATE : REQUIRED_MIN_PERCENTAGE_MESSAGES_UNKNOWN)
        ) {
            translatableDialogs.add(dialogId);
            translatableDialogMessages.remove((Long) dialogId);
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.dialogIsTranslatable, dialogId);
            }, 450);
        }
    }

    private final TranslationBatches<PendingTranslation> pendingTranslations = new TranslationBatches<>(PendingTranslation::new);
    private final TranslationBatches<PendingTranslation> pendingTranscriptionsTranslations = new TranslationBatches<>(PendingTranslation::new);

    private final HashSet<String> loadingSummarizations = new HashSet<>();

    private void pushToSummarize(
        MessageObject message,
        @Nullable String language,
        Utilities.Callback<TLRPC.TL_textWithEntities> callback
    ) {
        final int generation = session;
        if (!isMessageSummaryOpen(message)) return;
        final String id = oriGramMessageId(message) + ":" + language;
        if (!loadingSummarizations.add(id)) return;

        final TLMethod_messages_summarizeText req = new TLMethod_messages_summarizeText();
        req.peer = MessagesController.getInstance(currentAccount).getInputPeer(message.getDialogId());
        req.id = message.getId();
        if (language != null) {
            req.to_lang = normalizeLanguage(language);
        }
        ConnectionsManager.getInstance(currentAccount).sendRequestTyped(req, AndroidUtilities::runOnUIThread, (res, err) -> {
            if (generation != session || !loadingSummarizations.remove(id)) return;
            if (SharedConfig.MessageOption.HIDE_MESSAGE_SUMMARY.enabled()) return;
            if (res != null) {
                callback.run(res);
            } else {
                if (err != null && "SUMMARY_FLOOD_PREMIUM".equalsIgnoreCase(err.text)) {
                    final BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
                    if (lastFragment != null) {
                        BulletinFactory.of(lastFragment)
                            .createSimpleBulletin(R.raw.star_premium_2, getString(R.string.SummaryLimit), getString(R.string.SummaryLimitUpgrade), () -> {
                                lastFragment.presentFragment(new PremiumPreviewFragment("summarize_limit"));
                            })
                            .setDuration(Bulletin.DURATION_PROLONG)
                            .show(true);
                    }
                }
                callback.run(null);
            }
        });
    }

    private static class PendingTranslation extends TranslationBatches.Batch {
        ArrayList<TLRPC.TL_textWithEntities> messageTexts = new ArrayList<>();
        ArrayList<Utilities.Callback4<Boolean, Integer, TLRPC.TL_textWithEntities, String>> callbacks = new ArrayList<>();
        boolean allowExternalFallback = true;
        ArrayList<android.os.CancellationSignal> fallback;
        int remaining;
        int delay = GROUPING_TRANSLATIONS_TIMEOUT;
    }

    private synchronized boolean startFallback(TranslationBatches<PendingTranslation> queue,
            PendingTranslation batch, long dialogId, boolean transcription) {
        if (batch.cancelled) return true;
        if (!batch.allowExternalFallback || !SharedConfig.MessageOption.GOOGLE_FALLBACK.enabled()
                || getMessagesController().isPeerNoForwards(dialogId)) return false;

        batch.remaining = batch.messageIds.size();
        batch.fallback = new ArrayList<>(batch.remaining);
        batch.runnable = () -> failFallback(queue, batch, dialogId, false);
        AndroidUtilities.runOnUIThread(batch.runnable, 20000);
        for (int i = 0; i < batch.messageIds.size(); i++) {
            final int index = i;
            android.os.CancellationSignal signal = new android.os.CancellationSignal();
            batch.fallback.add(signal);
            org.telegram.ui.Components.OriGramTranslationEngine.translateDetailed(currentAccount,
                    SharedConfig.TRANSLATE_GOOGLE, batch.messageTexts.get(i).text, null, normalizeLanguage(batch.language),
                    signal, (value, failure) -> {
                        if (TextUtils.isEmpty(value)) {
                            failFallback(queue, batch, dialogId, "HTTP 429".equals(failure) || "paused".equals(failure));
                            return;
                        }
                        synchronized (TranslateController.this) {
                            if (batch.cancelled) return;
                            if (--batch.remaining == 0) {
                                if (!queue.finish(dialogId, batch)) return;
                                AndroidUtilities.cancelRunOnUIThread(batch.runnable);
                            }
                        }
                        TLRPC.TL_textWithEntities result = new TLRPC.TL_textWithEntities();
                        result.text = value;
                        batch.callbacks.get(index).run(transcription, batch.messageIds.get(index), result, batch.language);
                    });
        }
        return true;
    }

    private void failFallback(TranslationBatches<PendingTranslation> queue, PendingTranslation batch,
                              long dialogId, boolean rateLimit) {
        synchronized (this) {
            if (!queue.finish(dialogId, batch)) return;
            batch.cancelled = true;
            cancelBatch(batch);
        }
        toggleTranslatingDialog(dialogId, false);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR,
                getString(rateLimit ? R.string.TranslationFailedAlert1 : R.string.TranslationFailedAlert2));
    }

    private void pushToTranslate(
        MessageObject message,
        String language,
        Utilities.Callback4<Boolean, Integer, TLRPC.TL_textWithEntities, String> callback
    ) {
        if (message == null || message.messageOwner == null || message.getId() < 0 || callback == null) {
            return;
        }

        final boolean isTranscription = message.messageOwner.voiceTranscription != null && message.messageOwner.voiceTranscriptionFinal && message.messageOwner.voiceTranscriptionOpen;
        final long dialogId = message.getDialogId();

        final TranslationBatches<PendingTranslation> pendingTranslations = isTranscription ? pendingTranscriptionsTranslations : this.pendingTranslations;

        final TLRPC.TL_textWithEntities source = new TLRPC.TL_textWithEntities();
        if (isTranscription) {
            source.text = message.messageOwner.voiceTranscription;
            if (TextUtils.isEmpty(source.text)) return;
        } else {
            source.text = message.messageOwner.message;
            source.entities = message.messageOwner.entities;
        }

        synchronized (this) {
            int messageSymbolsCount = 0;
            if (isTranscription) {
                messageSymbolsCount = message.messageOwner.voiceTranscription == null ? 0 : message.messageOwner.voiceTranscription.length();
            } else if (message.messageOwner != null && message.messageOwner.message != null) {
                messageSymbolsCount = message.messageOwner.message.length();
            } else if (message.caption != null) {
                messageSymbolsCount = message.caption.length();
            } else if (message.messageText != null) {
                messageSymbolsCount = message.messageText.length();
            }

            final PendingTranslation pendingTranslation = pendingTranslations.enqueue(dialogId, message.getId(),
                    language, messageSymbolsCount, MAX_SYMBOLS_PER_REQUEST, MAX_MESSAGES_PER_REQUEST, TranslateController::flushTranslation);
            if (pendingTranslation == null) return;
            if (pendingTranslation.runnable != null) AndroidUtilities.cancelRunOnUIThread(pendingTranslation.runnable);
            pendingTranslation.messageTexts.add(source);
            pendingTranslation.allowExternalFallback &= oriGramSafeText(message) && (source.entities == null || source.entities.isEmpty());
            pendingTranslation.callbacks.add(callback);
            pendingTranslation.runnable = () -> {
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled || pendingTranslation.sent) return;
                    pendingTranslation.sent = true;
                }

                final String method = getMessagesController().config.translationsAutoEnabled.get();
                if (("alternative".equals(method) || "system".equals(method))
                        && startFallback(pendingTranslations, pendingTranslation, dialogId, isTranscription)) return;

                final TLMethod_messages_translateText req = new TLMethod_messages_translateText();
                if (isTranscription) {
                    req.flags |= 2;
                    req.text.addAll(pendingTranslation.messageTexts);
                } else {
                    req.flags |= 1;
                    req.peer = getMessagesController().getInputPeer(dialogId);
                    req.id = pendingTranslation.messageIds;
                }
                if (newsDialogs.contains(dialogId)) req.ref = NEWS_REF;
                req.to_lang = normalizeLanguage(pendingTranslation.language);

                final int reqId = getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                    synchronized (TranslateController.this) {
                        if (pendingTranslation.cancelled) return;
                        pendingTranslation.reqId = -1;
                    }
                    if (err != null && "TRANSLATIONS_DISABLED_ALT".equalsIgnoreCase(err.text)
                            && startFallback(pendingTranslations, pendingTranslation, dialogId, isTranscription)) return;
                    synchronized (TranslateController.this) {
                        if (!pendingTranslations.finish(dialogId, pendingTranslation)) return;
                    }
                    final var ids = pendingTranslation.messageIds;
                    final var callbacks = pendingTranslation.callbacks;
                    final var texts = pendingTranslation.messageTexts;
                    if (res instanceof TLGen_messages_TranslatedText) {
                        ArrayList<TLRPC.TL_textWithEntities> translated = ((TLGen_messages_TranslatedText) res).result;
                        final int count = Math.min(callbacks.size(), translated.size());
                        for (int i = 0; i < count; ++i) {
                            callbacks.get(i).run(isTranscription, ids.get(i), TranslateAlert2.preprocess(texts.get(i), translated.get(i)), pendingTranslation.language);
                        }
                    } else if (err != null && "TO_LANG_INVALID".equals(err.text)) {
                        toggleTranslatingDialog(dialogId, false);
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert2));
                    } else {
                        if (err != null && "QUOTA_EXCEEDED".equals(err.text)) {
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert1));
                        }
                        for (int i = 0; i < callbacks.size(); ++i) {
                            callbacks.get(i).run(isTranscription, ids.get(i), null, pendingTranslation.language);
                        }
                    }
                }));
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled) getConnectionsManager().cancelRequest(reqId, true);
                    else pendingTranslation.reqId = reqId;
                }
            };
            AndroidUtilities.runOnUIThread(pendingTranslation.runnable, pendingTranslation.delay);
            pendingTranslation.delay /= 2;
        }
    }

    private final TranslationBatches<PendingPollTranslation> pendingPollTranslations = new TranslationBatches<>(PendingPollTranslation::new);

    private static class PendingPollTranslation extends TranslationBatches.Batch {
        ArrayList<Pair<PollText, PollText>> messageTexts = new ArrayList<>();
        ArrayList<Utilities.Callback3<Integer, PollText, String>> callbacks = new ArrayList<>();
        int delay = GROUPING_TRANSLATIONS_TIMEOUT;
    }

    private void pushPollToTranslate(
        MessageObject message,
        String language,
        Utilities.Callback3<Integer, PollText, String> callback
    ) {
        if (message == null || message.messageOwner == null || message.getId() < 0 || callback == null) {
            return;
        }

        long dialogId = message.getDialogId();

        synchronized (this) {
            final TLRPC.MessageMedia media = MessageObject.getMedia(message);
            if (!(media instanceof TLRPC.TL_messageMediaPoll)) {
                return;
            }
            final TLRPC.TL_messageMediaPoll mediaPoll = (TLRPC.TL_messageMediaPoll) media;
            if (mediaPoll.poll == null) return;
            final PollText pollText = PollText.fromPoll(mediaPoll);
            final PollText translatedText = TextUtils.equals(language, message.messageOwner.translatedToLanguage)
                    ? message.messageOwner.translatedPoll : null;
            final int messageSymbolsCount = pollText.length();

            final PendingPollTranslation pendingTranslation = pendingPollTranslations.enqueue(dialogId, message.getId(),
                    language, messageSymbolsCount, MAX_SYMBOLS_PER_REQUEST, MAX_MESSAGES_PER_REQUEST, TranslateController::flushTranslation);
            if (pendingTranslation == null) return;
            if (pendingTranslation.runnable != null) AndroidUtilities.cancelRunOnUIThread(pendingTranslation.runnable);
            pendingTranslation.messageTexts.add(new Pair<>(pollText, translatedText));
            pendingTranslation.callbacks.add(callback);
            pendingTranslation.runnable = () -> {
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled || pendingTranslation.sent) return;
                    pendingTranslation.sent = true;
                }
                final TLMethod_messages_translateText req = new TLMethod_messages_translateText();
                req.flags |= 2;
                for (Pair<PollText, PollText> pair : pendingTranslation.messageTexts) {
                    final PollText src = pair.first;
                    final PollText alreadyTranslated = pair.second;
                    if (src.question != null && (alreadyTranslated == null || alreadyTranslated.question == null)) {
                        req.text.add(src.question);
                    }
                    if (src.answers.size() != (alreadyTranslated == null ? 0 : alreadyTranslated.answers.size())) {
                        for (TLRPC.PollAnswer answer : src.answers) {
                            req.text.add(answer.text);
                        }
                    }
                    if (src.solution != null && (alreadyTranslated == null || alreadyTranslated.solution == null)) {
                        req.text.add(src.solution);
                    }
                }
                if (newsDialogs.contains(dialogId)) req.ref = NEWS_REF;
                req.to_lang = normalizeLanguage(pendingTranslation.language);

                final int reqId = getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                    synchronized (TranslateController.this) {
                        if (!pendingPollTranslations.finish(dialogId, pendingTranslation)) return;
                    }
                    final var ids = pendingTranslation.messageIds;
                    final var callbacks = pendingTranslation.callbacks;
                    final var texts = pendingTranslation.messageTexts;
                    if (res instanceof TLGen_messages_TranslatedText response && response.result.size() == req.text.size()) {
                        final ArrayList<TLRPC.TL_textWithEntities> translated = ((TLGen_messages_TranslatedText) res).result;
                        final ArrayList<PollText> result = new ArrayList<>();
                        int i = 0;
                        for (Pair<PollText, PollText> pair : texts) {
                            final PollText src = pair.first;
                            final PollText alreadyTranslated = pair.second;

                            final PollText dst = new PollText();
                            if (alreadyTranslated != null && alreadyTranslated.question != null) {
                                dst.question = alreadyTranslated.question;
                            } else if (src.question != null) {
                                final TLRPC.TL_textWithEntities text = translated.get(i++);
                                dst.question = TranslateAlert2.preprocess(src.question, text);
                            }
                            if (src.answers.size() != (alreadyTranslated == null ? 0 : alreadyTranslated.answers.size())) {
                                for (TLRPC.PollAnswer answer : src.answers) {
                                    final TLRPC.TL_textWithEntities text = translated.get(i++);
                                    TLRPC.PollAnswer dstAnswer = new TLRPC.TL_pollAnswer();
                                    dstAnswer.text = text;
                                    dstAnswer.option = answer.option;
                                    dst.answers.add(dstAnswer);
                                }
                            } else if (alreadyTranslated != null) {
                                dst.answers = alreadyTranslated.answers;
                            }
                            if (alreadyTranslated != null && alreadyTranslated.solution != null) {
                                dst.solution = alreadyTranslated.solution;
                            } else if (src.solution != null) {
                                final TLRPC.TL_textWithEntities text = translated.get(i++);
                                dst.solution = TranslateAlert2.preprocess(src.solution, text);
                            }
                            result.add(dst);
                        }
                        final int count = Math.min(callbacks.size(), result.size());
                        for (int j = 0; j < count; ++j) {
                            callbacks.get(j).run(ids.get(j), result.get(j), pendingTranslation.language);
                        }
                    } else if (err != null && "TO_LANG_INVALID".equals(err.text)) {
                        toggleTranslatingDialog(dialogId, false);
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert2));
                    } else {
                        if (err != null && "QUOTA_EXCEEDED".equals(err.text)) {
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert1));
                        }
                        for (int i = 0; i < callbacks.size(); ++i) {
                            callbacks.get(i).run(ids.get(i), null, pendingTranslation.language);
                        }
                    }
                }));
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled) getConnectionsManager().cancelRequest(reqId, true);
                    else pendingTranslation.reqId = reqId;
                }
            };
            AndroidUtilities.runOnUIThread(pendingTranslation.runnable, pendingTranslation.delay);
            pendingTranslation.delay /= 2;
        }
    }

    private final TranslationBatches<PendingRichTranslation> pendingRichTranslations = new TranslationBatches<>(PendingRichTranslation::new);

    private static class PendingRichTranslation extends TranslationBatches.Batch {
        ArrayList<Utilities.Callback3<Integer, TLGen_RichMessage, String>> callbacks = new ArrayList<>();
        int delay = GROUPING_TRANSLATIONS_TIMEOUT;
    }

    private void pushRichMessageToTranslate(
        MessageObject message,
        String language,
        Utilities.Callback3<Integer, TLGen_RichMessage, String> callback
    ) {
        if (message == null || message.messageOwner == null || message.getId() < 0 || callback == null) {
            return;
        }
        if (message.messageOwner.rich_message == null) {
            return;
        }

        final long dialogId = message.getDialogId();

        synchronized (this) {
            final PendingRichTranslation pendingTranslation = pendingRichTranslations.enqueue(dialogId, message.getId(),
                    language, 0, MAX_SYMBOLS_PER_REQUEST, MAX_MESSAGES_PER_REQUEST, TranslateController::flushTranslation);
            if (pendingTranslation == null) return;
            if (pendingTranslation.runnable != null) AndroidUtilities.cancelRunOnUIThread(pendingTranslation.runnable);
            pendingTranslation.callbacks.add(callback);
            pendingTranslation.runnable = () -> {
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled || pendingTranslation.sent) return;
                    pendingTranslation.sent = true;
                }
                final TLMethod_messages_translateRichMessage req = new TLMethod_messages_translateRichMessage();
                req.flags |= TLObject.FLAG_0;
                req.peer = getMessagesController().getInputPeer(dialogId);
                req.id = pendingTranslation.messageIds;
                if (newsDialogs.contains(dialogId)) req.ref = NEWS_REF;
                req.to_lang = normalizeLanguage(pendingTranslation.language);

                final int reqId = getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                    synchronized (TranslateController.this) {
                        if (!pendingRichTranslations.finish(dialogId, pendingTranslation)) return;
                    }
                    final var ids = pendingTranslation.messageIds;
                    final var callbacks = pendingTranslation.callbacks;
                    if (res instanceof TLGen_messages_TranslatedRichMessage) {
                        final ArrayList<TLGen_RichMessage> translated = ((TLGen_messages_TranslatedRichMessage) res).result;
                        final int count = Math.min(callbacks.size(), translated.size());
                        for (int i = 0; i < count; ++i) {
                            callbacks.get(i).run(ids.get(i), translated.get(i), pendingTranslation.language);
                        }
                    } else if (err != null && "TO_LANG_INVALID".equals(err.text)) {
                        toggleTranslatingDialog(dialogId, false);
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert2));
                    } else {
                        if (err != null && "QUOTA_EXCEEDED".equals(err.text)) {
                            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, getString(R.string.TranslationFailedAlert1));
                        }
                        for (int i = 0; i < callbacks.size(); ++i) {
                            callbacks.get(i).run(ids.get(i), null, pendingTranslation.language);
                        }
                    }
                }));
                synchronized (TranslateController.this) {
                    if (pendingTranslation.cancelled) getConnectionsManager().cancelRequest(reqId, true);
                    else pendingTranslation.reqId = reqId;
                }
            };
            AndroidUtilities.runOnUIThread(pendingTranslation.runnable, pendingTranslation.delay);
            pendingTranslation.delay /= 2;
        }
    }

    public boolean isTranslating(MessageObject messageObject) {
        if (isMessageSummaryOpen(messageObject))
            return loadingSummarizations.contains(oriGramMessageId(messageObject) + ":"
                    + (isTranslatingDialog(messageObject.getDialogId()) ? getDialogTranslateTo(messageObject.getDialogId()) : null));
        return isTranslating(messageObject, null);
    }

    private boolean hasTranslationRequest(MessageObject message) {
        if (message == null || message.messageOwner == null) return false;
        long dialogId = message.getDialogId();
        int id = message.getId();
        if (!oriGramPending.isEmpty() && oriGramPending.containsKey(oriGramMessageId(message))) return true;
        if (message.messageOwner.voiceTranscriptionOpen && message.messageOwner.voiceTranscriptionFinal) {
            return pendingTranscriptionsTranslations.contains(dialogId, id);
        }
        return pendingTranslations.contains(dialogId, id) || pendingPollTranslations.contains(dialogId, id)
                || pendingRichTranslations.contains(dialogId, id);
    }

    public boolean isTranslating(MessageObject messageObject, MessageObject.GroupedMessages group) {
        if (messageObject == null || messageObject.messageOwner == null || !isTranslatingDialog(messageObject.getDialogId())) return false;
        synchronized (this) {
            if (hasTranslationRequest(messageObject)) return true;
            if (group != null) {
                for (MessageObject message : group.messages) {
                    if (hasTranslationRequest(message)) return true;
                }
            }
        }
        return false;
    }

    private static void flushTranslation(Runnable runnable) {
        AndroidUtilities.cancelRunOnUIThread(runnable);
        AndroidUtilities.runOnUIThread(runnable);
    }

    private void cancelBatch(TranslationBatches.Batch batch) {
        AndroidUtilities.cancelRunOnUIThread(batch.runnable);
        if (batch.reqId != -1) getConnectionsManager().cancelRequest(batch.reqId, true);
        if (batch instanceof PendingTranslation text && text.fallback != null) {
            for (android.os.CancellationSignal signal : text.fallback) signal.cancel();
        }
    }

    private synchronized void cancelBatches(Long dialogId) {
        cancelOriGramTranslations(dialogId);
        pendingTranslations.cancel(dialogId, this::cancelBatch);
        pendingTranscriptionsTranslations.cancel(dialogId, this::cancelBatch);
        pendingPollTranslations.cancel(dialogId, this::cancelBatch);
        pendingRichTranslations.cancel(dialogId, this::cancelBatch);
    }

    public void cancelAllTranslations() {
        cancelBatches(null);
    }

    public void cancelTranslations(long dialogId) {
        cancelBatches(dialogId);
    }

    private void keepReplyMessage(MessageObject messageObject) {
        if (messageObject == null) {
            return;
        }
        HashMap<Integer, MessageObject> map = keptReplyMessageObjects.get(messageObject.getDialogId());
        if (map == null) {
            keptReplyMessageObjects.put(messageObject.getDialogId(), map = new HashMap<>());
        }
        map.put(messageObject.getId(), messageObject);
    }

    public MessageObject findReplyMessageObject(long dialogId, int messageId) {
        HashMap<Integer, MessageObject> map = keptReplyMessageObjects.get(dialogId);
        if (map == null) {
            return null;
        }
        return map.get(messageId);
    }

    private void clearAllKeptReplyMessages(long dialogId) {
        keptReplyMessageObjects.remove(dialogId);
    }

    private boolean isLanguageRestricted(String lng) {
        if (getUserConfig().isPremium() || oriGramExternalChatEnabled()) {
            return RestrictedLanguagesSelectActivity.getRestrictedLanguages().contains(lng);
        }
        try {
            return TextUtils.equals(LocaleController.getInstance().getCurrentLocaleInfo().pluralLangCode, lng);
        } catch (Exception ignore) {
            return false;
        }
    }

    private void loadTranslatingDialogsCached() {
        String translatingDialogsCache = messagesController.getMainSettings().getString("translating_dialog_languages2", null);
        String[] dialogs = translatingDialogsCache == null ? new String[0] : translatingDialogsCache.split(";");

        for (int i = 0; i < dialogs.length; ++i) {
            String[] keyval = dialogs[i].split("=");
            if (keyval.length < 2) {
                continue;
            }
            long did;
            try {
                did = Long.parseLong(keyval[0]);
            } catch (NumberFormatException malformed) {
                continue;
            }
            String[] langs = keyval[1].split(">");
            if (langs.length != 2) {
                continue;
            }
            String from = langs[0], to = langs[1];
            boolean disabled = false;
            if (to.length() > 0 && to.charAt(to.length() - 1) == '!') {
                disabled = true;
                to = to.substring(0, to.length() - 1);
            }
            if ("null".equals(from)) from = null;
            if ("null".equals(to)) to = null;
            if (from != null) {
                detectedDialogLanguage.put(did, from);
                if (!isLanguageRestricted(from)) {
                    translatingDialogs.put(did, !disabled);
                    translatableDialogs.add(did);
                }
                if (to != null) {
                    translateDialogLanguage.put(did, to);
                }
            }
        }

        Set<String> hidden = messagesController.getMainSettings().getStringSet("hidden_translation_at", null);
        if (hidden != null) {
            Iterator<String> i = hidden.iterator();
            while (i.hasNext()) {
                try {
                    hideTranslateDialogs.add(Long.parseLong(i.next()));
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        }
    }

    private void saveTranslatingDialogsCache() {
        StringBuilder langset = new StringBuilder();

        boolean first = true;
        for (int i = 0; i < translatingDialogs.size(); ++i) {
            try {
                final long did = translatingDialogs.keyAt(i);
                if (!first) {
                    langset.append(";");
                }
                if (first) {
                    first = false;
                }
                String lang = detectedDialogLanguage.get(did);
                if (lang == null) {
                    lang = "null";
                }
                String tolang = getDialogTranslateTo(did);
                if (tolang == null) {
                    tolang = "null";
                }
                langset.append(did).append("=").append(lang).append(">").append(tolang);
                if (!translatingDialogs.valueAt(i)) {
                    langset.append("!");
                }
            } catch (Exception e) {}
        }

        Set<String> hidden = new HashSet<>();
        Iterator<Long> i = hideTranslateDialogs.iterator();
        while (i.hasNext()) {
            try {
                hidden.add("" + i.next());
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        MessagesController.getMainSettings(currentAccount).edit().putString("translating_dialog_languages2", langset.toString()).putStringSet("hidden_translation_at", hidden).apply();
    }

    private void resetTranslatingDialogsCache() {
        MessagesController.getMainSettings(currentAccount).edit().remove("translating_dialog_languages2").remove("hidden_translation_at").apply();
    }

    // Caption requests are UI-owned. Multiple viewers can hold copies of the same
    // story or photo. Deliver the result to all copies still showing this source.
    private static class CaptionRequest<T> {
        final String source, target;
        final ArrayList<Utilities.Callback<T>> listeners = new ArrayList<>();
        int requestId;
        CaptionRequest(String source, String target) {
            this.source = source;
            this.target = target;
        }
    }

    private final HashMap<String, CaptionRequest<String>> detectingCaptions = new HashMap<>();
    private final HashMap<String, CaptionRequest<TLRPC.TL_textWithEntities>> translatingCaptions = new HashMap<>();

    private void detectCaption(String key, String source, Utilities.Callback<String> listener) {
        CaptionRequest<String> previous = detectingCaptions.get(key);
        if (previous != null && TextUtils.equals(source, previous.source)) {
            previous.listeners.add(listener);
            return;
        }
        CaptionRequest<String> request = new CaptionRequest<>(source, null);
        detectingCaptions.put(key, request);
        request.listeners.add(listener);
        LanguageDetector.StringCallback finish = language -> AndroidUtilities.runOnUIThread(() -> {
            if (!detectingCaptions.remove(key, request)) return;
            for (var callback : request.listeners) callback.run(language == null ? UNKNOWN_LANGUAGE : language);
        });
        LanguageDetector.detectLanguage(source, finish, e -> finish.run(null));
    }

    private void translateCaption(String key, String source, ArrayList<TLRPC.MessageEntity> entities, String target,
                                  Utilities.Callback<TLRPC.TL_textWithEntities> listener) {
        String identity = org.telegram.ui.Components.OriGramTranslationMarkup.identity(source, entities);
        var previous = translatingCaptions.get(key);
        if (previous != null) {
            if (TextUtils.equals(identity, previous.source) && TextUtils.equals(target, previous.target)) {
                previous.listeners.add(listener);
                return;
            }
            getConnectionsManager().cancelRequest(previous.requestId, true);
        }
        CaptionRequest<TLRPC.TL_textWithEntities> request = new CaptionRequest<>(identity, target);
        translatingCaptions.put(key, request);
        request.listeners.add(listener);
        TLRPC.TL_textWithEntities text = new TLRPC.TL_textWithEntities();
        text.text = source;
        if (entities != null) text.entities.addAll(entities);
        TLMethod_messages_translateText req = new TLMethod_messages_translateText();
        req.flags = 2;
        req.text.add(text);
        req.to_lang = normalizeLanguage(target);
        request.requestId = getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (!translatingCaptions.remove(key, request)) return;
            TLRPC.TL_textWithEntities result = res instanceof TLGen_messages_TranslatedText translated
                    && !translated.result.isEmpty() ? TranslateAlert2.preprocess(text, translated.result.get(0)) : null;
            for (var callback : request.listeners) callback.run(result);
        }));
    }

    private static String storyKey(TL_stories.StoryItem item) {
        return "story:" + item.dialogId + ":" + item.id;
    }

    public void detectStoryLanguage(TL_stories.StoryItem storyItem) {
        if (storyItem == null || storyItem.detectedLng != null || TextUtils.isEmpty(storyItem.caption) || !LanguageDetector.hasSupport()) return;
        String source = storyItem.caption;
        detectCaption(storyKey(storyItem), source, language -> {
            if (!TextUtils.equals(source, storyItem.caption) || storyItem.detectedLng != null) return;
            storyItem.detectedLng = language;
            getMessagesController().getStoriesController().getStoriesStorage().putStoryInternal(storyItem.dialogId, storyItem);
        });
    }

    public boolean canTranslateStory(TL_stories.StoryItem storyItem) {
        return storyItem != null && !TextUtils.isEmpty(storyItem.caption) && !Emoji.fullyConsistsOfEmojis(storyItem.caption) && (
            storyItem.detectedLng == null && storyItem.translatedText != null && TextUtils.equals(storyItem.translatedLng, TranslateAlert2.getToLanguage()) ||
            storyItem.detectedLng != null && !isLanguageRestricted(storyItem.detectedLng)
        );
    }

    public void translateStory(TL_stories.StoryItem storyItem, Runnable done) {
        if (storyItem == null) return;
        String toLang = TranslateAlert2.getToLanguage();
        if (TextUtils.isEmpty(storyItem.caption) || storyItem.translatedText != null && TextUtils.equals(storyItem.translatedLng, toLang)) {
            if (done != null) done.run();
            return;
        }
        String source = storyItem.caption;
        translateCaption(storyKey(storyItem), source, storyItem.entities, toLang, result -> {
            if (TextUtils.equals(source, storyItem.caption) && TextUtils.equals(toLang, TranslateAlert2.getToLanguage())) {
                storyItem.translatedLng = toLang;
                storyItem.translatedText = result;
                getMessagesController().getStoriesController().getStoriesStorage().putStoryInternal(storyItem.dialogId, storyItem);
            }
            if (done != null) done.run();
        });
    }

    public boolean isTranslatingStory(TL_stories.StoryItem storyItem) {
        return storyItem != null && translatingCaptions.containsKey(storyKey(storyItem));
    }

    public void detectPhotoLanguage(MessageObject messageObject, Utilities.Callback<String> done) {
        if (messageObject == null || messageObject.messageOwner == null || !LanguageDetector.hasSupport()
                || TextUtils.isEmpty(messageObject.messageOwner.message)) return;
        TLRPC.Message owner = messageObject.messageOwner;
        if (!TextUtils.isEmpty(owner.originalLanguage)) {
            if (done != null) done.run(owner.originalLanguage);
            return;
        }
        String source = owner.message;
        detectCaption(oriGramMessageId(messageObject), source, language -> {
            if (owner != messageObject.messageOwner || !TextUtils.equals(source, owner.message)) return;
            if (TextUtils.isEmpty(owner.originalLanguage)) {
                owner.originalLanguage = language;
                getMessagesStorage().updateMessageCustomParams(messageObject.getDialogId(), owner);
            }
            if (done != null) done.run(owner.originalLanguage);
        });
    }

    public boolean canTranslatePhoto(MessageObject messageObject, String detectedLanguage) {
        if (messageObject != null && messageObject.messageOwner != null && messageObject.messageOwner.originalLanguage != null) {
            detectedLanguage = messageObject.messageOwner.originalLanguage;
        }
        return messageObject != null && messageObject.messageOwner != null && !TextUtils.isEmpty(messageObject.messageOwner.message) && (
            detectedLanguage == null && messageObject.messageOwner.translatedText != null && TextUtils.equals(messageObject.messageOwner.translatedToLanguage, TranslateAlert2.getToLanguage()) ||
            detectedLanguage != null && !isLanguageRestricted(detectedLanguage)
        ) && !messageObject.translated;
    }

    public void translatePhoto(MessageObject messageObject, Runnable done) {
        if (messageObject == null || messageObject.messageOwner == null) return;
        TLRPC.Message owner = messageObject.messageOwner;
        String toLang = TranslateAlert2.getToLanguage();
        if (TextUtils.isEmpty(owner.message) || owner.translatedText != null && TextUtils.equals(owner.translatedToLanguage, toLang)) {
            if (done != null) done.run();
            return;
        }
        String source = owner.message;
        long start = android.os.SystemClock.elapsedRealtime();
        translateCaption(oriGramMessageId(messageObject), source, owner.entities, toLang, result -> {
            if (owner == messageObject.messageOwner && TextUtils.equals(source, owner.message)
                    && TextUtils.equals(toLang, TranslateAlert2.getToLanguage())) {
                owner.translatedToLanguage = toLang;
                owner.translatedText = result;
                owner.oriGramTranslationKey = null;
                getMessagesStorage().updateMessageCustomParams(messageObject.getDialogId(), owner);
            }
            if (done != null) AndroidUtilities.runOnUIThread(done, Math.max(0, 400L - (android.os.SystemClock.elapsedRealtime() - start)));
        });
    }

    public static String normalizeLanguage(String lng) {
        if (lng == null) return null;
        int separator = lng.indexOf('_');
        if (separator < 0) separator = lng.indexOf('-');
        if (separator < 0) return lng;
        return lng.substring(0, separator).toLowerCase(java.util.Locale.ROOT) + "-"
                + lng.substring(separator + 1).toUpperCase(java.util.Locale.ROOT);
    }

    public static class PollText extends TLObject {
        public static final int constructor = 0x24953ab8;

        public TLRPC.TL_textWithEntities question;
        public ArrayList<TLRPC.PollAnswer> answers = new ArrayList<>();
        public TLRPC.TL_textWithEntities solution;

        public static PollText TLdeserialize(InputSerializedData stream, int constructor, boolean exception) {
            final PollText result = PollText.constructor != constructor ? null : new PollText();
            return TLdeserialize(PollText.class, result, stream, constructor, exception);
        }

        @Override
        public void readParams(InputSerializedData stream, boolean exception) {
            int flags = stream.readInt32(exception);
            if ((flags & 1) != 0) {
                question = TLRPC.TL_textWithEntities.TLdeserialize(stream, stream.readInt32(exception), exception);
            }
            if ((flags & 2) != 0) {
                answers = Vector.deserialize(stream, TLRPC.PollAnswer::TLdeserialize, exception);
            }
            if ((flags & 4) != 0) {
                solution = TLRPC.TL_textWithEntities.TLdeserialize(stream, stream.readInt32(exception), exception);
            }
        }

        @Override
        public void serializeToStream(OutputSerializedData stream) {
            stream.writeInt32(constructor);
            int flags = 0;
            if (question != null) {
                flags |= 1;
            }
            if (answers != null && !answers.isEmpty()) {
                flags |= 2;
            }
            if (solution != null) {
                flags |= 4;
            }
            stream.writeInt32(flags);
            if ((flags & 1) != 0) {
                question.serializeToStream(stream);
            }
            if ((flags & 2) != 0) {
                Vector.serialize(stream, answers);
            }
            if ((flags & 4) != 0) {
                solution.serializeToStream(stream);
            }
        }

        public int length() {
            int length = 0;
            if (question != null) {
                length += question.text.length();
            }
            for (int i = 0; i < answers.size(); ++i) {
                length += answers.get(i).text.text.length();
            }
            if (solution != null) {
                length += solution.text.length();
            }
            return length;
        }


        public static PollText fromMessage(MessageObject messageObject) {
            final TLRPC.MessageMedia media = MessageObject.getMedia(messageObject);
            if (media instanceof TLRPC.TL_messageMediaPoll) {
                return PollText.fromPoll((TLRPC.TL_messageMediaPoll) media);
            }
            return null;
        }

        public static PollText fromPoll(TLRPC.TL_messageMediaPoll mediaPoll) {
            final TLGen_Poll poll = mediaPoll.poll;
            final PollText pollText = new PollText();
            pollText.question = poll.question;
            for (int i = 0; i < poll.answers.size(); ++i) {
                TLRPC.PollAnswer answer = poll.answers.get(i);
                TLRPC.TL_pollAnswer answerText = new TLRPC.TL_pollAnswer();
                answerText.text = answer.text;
                answerText.option = answer.option;
                pollText.answers.add(answerText);
            }
            if (mediaPoll.results != null && !TextUtils.isEmpty(mediaPoll.results.solution)) {
                pollText.solution = new TLRPC.TL_textWithEntities();
                pollText.solution.text = mediaPoll.results.solution;
                pollText.solution.entities = mediaPoll.results.solution_entities;
            }
            return pollText;
        }

        public static boolean isFullyTranslated(MessageObject messageObject, PollText b) {
            final TLRPC.MessageMedia media = MessageObject.getMedia(messageObject);
            final TLRPC.TL_messageMediaPoll poll;
            if (media instanceof TLRPC.TL_messageMediaPoll) {
                poll = (TLRPC.TL_messageMediaPoll) media;
            } else {
                return true;
            }
            if (poll.poll == null) {
                return true;
            }

            if ((poll.poll.question != null) != (b.question != null)) return false;
            if ((poll.results != null && !TextUtils.isEmpty(poll.results.solution)) != (b.solution != null)) return false;

            if (poll.poll.answers.size() != b.answers.size()) return false;

            return true;
        }
    }
}
