package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.os.Build;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.translation.TranslationContext;
import android.view.translation.TranslationManager;
import android.view.translation.TranslationRequest;
import android.view.translation.TranslationRequestValue;
import android.view.translation.TranslationResponse;
import android.view.translation.TranslationResponseValue;
import android.view.translation.TranslationSpec;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LanguageDetector;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TranslateController;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ChatActivity;

import java.util.Collections;
import java.util.concurrent.Executor;

/** Manual, single-message translations. Cache and outstanding request belong to one chat. */
public final class OriGramInlineTranslation {
    private final ChatActivity chat;
    private final int account;
    private final LruCache<String, TLRPC.TL_textWithEntities> cache = new LruCache<>(24);
    private final Utilities.Callback<MessageObject> redraw;
    private int generation, requestId;
    private Runnable timeout;
    private AlertDialog progress;
    private CancellationSignal signal;

    public OriGramInlineTranslation(ChatActivity chat, Utilities.Callback<MessageObject> redraw) {
        this.chat = chat;
        this.redraw = redraw;
        account = chat.getCurrentAccount();
    }

    public static boolean supported(MessageObject m) {
        return supported(m, SharedConfig.translationProvider());
    }

    public static boolean supported(MessageObject m, int provider) {
        if (m == null || m.messageOwner == null || m.getId() <= 0 || m.isEphemeral() || m.isSecret()
                || m.isSecretMedia() || DialogObject.isEncryptedDialog(m.getDialogId()) || m.isSponsored()
                || m.messageOwner.noforwards || m.isRestrictedMessage || m.scheduled || m.translated || m.summarized
                || m.isVoiceTranscriptionOpen() || m.hasValidGroupId() || m.messageOwner.action != null && !(m.messageOwner.action instanceof TLGen_MessageAction_messageActionEmpty)
                || m.type == MessageObject.TYPE_PAID_MEDIA || m.type == MessageObject.TYPE_ARTICLE
                || m.isStoryMedia() || m.isPaidSuggestedPostProtected() || m.getDialogId() == org.telegram.messenger.UserObject.VERIFY
                || m.type != MessageObject.TYPE_TEXT && TextUtils.isEmpty(m.caption)
                || TextUtils.isEmpty(m.messageOwner.message) || m.messageOwner.message.length() > 8192) return false;
        if (m.messageOwner.entities != null) {
            for (TLRPC.MessageEntity entity : m.messageOwner.entities) {
                // The inline layout has no separate spoiler reveal state.
                if (entity instanceof TLRPC.TL_messageEntitySpoiler) return false;
            }
        }
        if (provider != SharedConfig.TRANSLATE_TELEGRAM
                && !OriGramTranslationMarkup.supports(m.messageOwner.message, m.messageOwner.entities)) return false;
        return !MessagesController.getInstance(m.currentAccount).isPeerNoForwards(m.getDialogId());
    }

    public void toggle(MessageObject m) {
        translate(m, SharedConfig.translationProvider(), TranslateAlert2.getToLanguage(), false);
    }

    public void translateOnce(MessageObject m, int provider, String targetLanguage) {
        translate(m, provider, targetLanguage, true);
    }

    private void translate(MessageObject m, int provider, String targetLanguage, boolean explicitProvider) {
        cancel();
        if (!explicitProvider && m.hasInlineTranslation()) {
            m.setInlineTranslation(null);
            redraw.run(m);
            return;
        }
        if (!supported(m, provider) || chat.getParentActivity() == null) return;
        final String source = m.messageOwner.message;
        final String target = TranslateController.normalizeLanguage(targetLanguage);
        final String identity = OriGramTranslationMarkup.identity(source, m.messageOwner.entities);
        final String key = OriGramTranslationEngine.transportKey(provider) + ":"
                + OriGramTranslationEngine.sourceCode(provider, m.messageOwner.originalLanguage) + ":" + target + ":" + identity;
        TLRPC.TL_textWithEntities cached = cache.get(key);
        if (cached != null) {
            m.setInlineTranslationResult(cached);
            redraw.run(m);
            return;
        }
        int id = generation;
        if (provider == SharedConfig.TRANSLATE_ANDROID) {
            AlertDialog.Builder builder = new AlertDialog.Builder(chat.getParentActivity(), chat.getResourceProvider());
            builder.setTitle(ogText("translator_android"));
            builder.setMessage(ogText("android_translation_consent"));
            builder.setNegativeButton(getString(R.string.Cancel), null);
            builder.setPositiveButton(getString(R.string.TranslateMessage), (dialog, which) -> {
                if (id == generation && supported(m, provider) && identity.equals(OriGramTranslationMarkup.identity(m.messageOwner.message, m.messageOwner.entities))
                        && (explicitProvider || provider == SharedConfig.translationProvider())) {
                    start(id, m, source, identity, target, key, provider, explicitProvider);
                }
            });
            chat.showDialog(builder.create());
        } else {
            start(id, m, source, identity, target, key, provider, explicitProvider);
        }
    }

    private void start(int id, MessageObject m, String source, String identity, String target, String key, int provider, boolean explicitProvider) {
        Utilities.Callback<TLRPC.TL_textWithEntities> done = value -> {
            if (generation != id) return;
            cancel();
            if (chat.isFinished || chat.getParentActivity() == null
                    || !explicitProvider && (provider != SharedConfig.translationProvider()
                    || !target.equals(TranslateController.normalizeLanguage(TranslateAlert2.getToLanguage())))
                    || !supported(m, provider) || !identity.equals(OriGramTranslationMarkup.identity(m.messageOwner.message, m.messageOwner.entities))
                    || !key.equals(OriGramTranslationEngine.transportKey(provider) + ":"
                    + OriGramTranslationEngine.sourceCode(provider, m.messageOwner.originalLanguage) + ":" + target + ":" + identity)) return;
            if (value == null || TextUtils.isEmpty(value.text) || value.text.length() > 16384) {
                BulletinFactory.of(chat).createErrorBulletin(provider == SharedConfig.TRANSLATE_ANDROID
                        ? ogText("android_translation_error") : getString(R.string.TranslationFailedAlert1)).show();
                return;
            }
            cache.put(key, value);
            m.setInlineTranslationResult(value);
            redraw.run(m);
        };
        progress = new AlertDialog(chat.getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setOnCancelListener(dialog -> { if (id == generation) cancel(); });
        progress.showDelayed(350);
        timeout = () -> done.run(null);
        AndroidUtilities.runOnUIThread(timeout, 20000);
        if (provider == SharedConfig.TRANSLATE_TELEGRAM) {
            TLMethod_messages_translateText req = new TLMethod_messages_translateText();
            req.flags = 1;
            req.peer = MessagesController.getInstance(account).getInputPeer(m.getDialogId());
            req.id.add(m.getId());
            req.to_lang = target;
            requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                TLRPC.TL_textWithEntities result = null;
                if (response instanceof TLGen_messages_TranslatedText) {
                    var items = ((TLGen_messages_TranslatedText) response).result;
                    if (!items.isEmpty() && items.get(0) != null) result = items.get(0);
                }
                TLRPC.TL_textWithEntities value = result;
                AndroidUtilities.runOnUIThread(() -> {
                    if (generation == id) requestId = 0;
                    done.run(value);
                });
            });
        } else {
            signal = new CancellationSignal();
            OriGramTranslationMarkup.translate(account, provider, source, m.messageOwner.entities, m.messageOwner.originalLanguage, target, signal, done);
        }
    }

    private void cancel() {
        generation++;
        if (progress != null) {
            progress.dismiss();
            progress = null;
        }
        if (timeout != null) AndroidUtilities.cancelRunOnUIThread(timeout);
        timeout = null;
        if (requestId != 0) ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
        requestId = 0;
        if (signal != null) signal.cancel();
        signal = null;
    }

    public void destroy() {
        cancel();
        cache.evictAll();
    }

    /** Shared system engine, also used with an explicit public sample in settings. */
    public static void translateSampleWithAndroid(String text, String from, String to, CancellationSignal signal, Utilities.Callback<String> done) {
        if (Build.VERSION.SDK_INT >= 31) SystemTranslator.translate(text, from, to, signal, done);
        else done.run(null);
    }

    @android.annotation.TargetApi(31)
    private static final class SystemTranslator {
        private static TranslationSpec spec(String language) {
            return new TranslationSpec(android.icu.util.ULocale.forLanguageTag(language), TranslationSpec.DATA_FORMAT_TEXT);
        }

        static void translate(String text, String from, String to, CancellationSignal signal, Utilities.Callback<String> done) {
            try {
                TranslationManager manager = ApplicationLoader.applicationContext.getSystemService(TranslationManager.class);
                if (manager == null) {
                    done.run(null);
                    return;
                }
                Executor main = ApplicationLoader.applicationContext.getMainExecutor();
                manager.createOnDeviceTranslator(new TranslationContext.Builder(spec(from), spec(to)).build(), main, translator -> {
                    if (translator == null) {
                        done.run(null);
                        return;
                    }
                    signal.setOnCancelListener(() -> {
                        try { translator.destroy(); } catch (RuntimeException ignored) {}
                    });
                    if (signal.isCanceled()) return;
                    try {
                        TranslationRequest request = new TranslationRequest.Builder()
                                .setTranslationRequestValues(Collections.singletonList(TranslationRequestValue.forText(text))).build();
                        translator.translate(request, signal, main, response -> {
                            if (signal.isCanceled()) return;
                            TranslationResponseValue value = response != null && response.getTranslationStatus() == TranslationResponse.TRANSLATION_STATUS_SUCCESS
                                    ? response.getTranslationResponseValues().get(0) : null;
                            done.run(value != null && value.getStatusCode() == TranslationResponseValue.STATUS_SUCCESS
                                    && value.getText() != null ? value.getText().toString() : null);
                        });
                    } catch (RuntimeException unavailable) {
                        done.run(null);
                    }
                });
            } catch (RuntimeException unavailable) {
                done.run(null);
            }
        }
    }
}
