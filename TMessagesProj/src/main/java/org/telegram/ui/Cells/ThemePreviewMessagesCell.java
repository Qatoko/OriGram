package org.telegram.ui.Cells;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.ChatBackgroundDrawable;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.AnimatedColor;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackgroundGradientDrawable;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.utils.wallpaper.drawable.MotionBackgroundDrawable;
import org.telegram.ui.Components.Reactions.ReactionsEffectOverlay;
import org.telegram.ui.Components.Reactions.ReactionsLayoutInBubble;
import org.telegram.ui.Stories.recorder.StoryEntry;

import java.util.Calendar;

public class ThemePreviewMessagesCell extends LinearLayout {

    public final static int TYPE_REACTIONS_DOUBLE_TAP = 2;
    public final static int TYPE_PEER_COLOR = 3;
    public final static int TYPE_GROUP_PEER_COLOR = 4;
    public final static int TYPE_ORIGRAM_WEATHER = 5;
    public final static int TYPE_ORIGRAM_TRANSLATION = 6;
    public final static int TYPE_ORIGRAM_POSTS = 7;
    public final static int TYPE_ORIGRAM_MEDIA = 8;

    private final Runnable invalidateRunnable = this::invalidate;

    private BackgroundGradientDrawable.Disposable backgroundGradientDisposable;
    private BackgroundGradientDrawable.Disposable oldBackgroundGradientDisposable;

    private Drawable backgroundDrawable;
    private Drawable oldBackgroundDrawable;
    private ColorDrawable compactBackground;
    private boolean wasCompact;
    private boolean compactAnimation;
    public boolean skipCompactAnimation; // [STYLE-PICKER] the picker reveals the new style itself
    private ChatMessageCell[] cells = new ChatMessageCell[2];
    private Drawable shadowDrawable;
    private INavigationLayout parentLayout;
    private final int type;
    private org.telegram.messenger.ImageReceiver[] weatherAvatars;
    private boolean weatherAvatarsLive;
    private android.graphics.Paint weatherButtonPaint;
    private Drawable weatherSoundIcon, weatherMutedIcon;
    private Theme.ResourcesProvider weatherButtonProvider;

    public BaseFragment fragment;

    private int progress = -1;
    private final Runnable cancelProgress = () -> {
        progress = -1;
        for (int i = 0; i < cells.length; ++i) {
            if (cells[i] != null) {
                cells[i].invalidate();
            }
        }
    };

    public ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type) {
        this(context, layout, type, 0);
    }

    public ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId) {
        this(context, layout, type, dialogId, null);
    }

    public ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId, Theme.ResourcesProvider resourcesProvider) {
        this(context, layout, type, dialogId, resourcesProvider, false);
    }

    @SuppressLint("ClickableViewAccessibility")
    protected ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId, Theme.ResourcesProvider resourcesProvider, boolean oriGramAppearance) {
        this(context, layout, type, dialogId, resourcesProvider, oriGramAppearance, null, null);
    }

    public ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId, Theme.ResourcesProvider resourcesProvider, String translationSample) {
        this(context, layout, type, dialogId, resourcesProvider, false, translationSample, null);
    }

    public ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId, Theme.ResourcesProvider resourcesProvider, String translationSample, String translationReply) {
        this(context, layout, type, dialogId, resourcesProvider, false, translationSample, translationReply);
    }

    private ThemePreviewMessagesCell(Context context, INavigationLayout layout, int type, long dialogId, Theme.ResourcesProvider resourcesProvider, boolean oriGramAppearance, String translationSample, String translationReply) {
        super(context);
        this.type = type;
        int currentAccount = UserConfig.selectedAccount;
        parentLayout = layout;

        setWillNotDraw(false);
        setOrientation(LinearLayout.VERTICAL);
        setPadding(0, AndroidUtilities.dp(11), 0, AndroidUtilities.dp(11));

        shadowDrawable = Theme.getThemedDrawableByKey(context, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow, resourcesProvider);

        int date = (int) (System.currentTimeMillis() / 1000) - 60 * 60;
        int incomingDate = date + 60;
        int outgoingDate = date + 960;
        if (oriGramAppearance) {
            // Fixed local clock times: October 24 and November 11, origami days.
            Calendar clock = Calendar.getInstance();
            clock.set(Calendar.HOUR_OF_DAY, 10);
            clock.set(Calendar.MINUTE, 24);
            clock.set(Calendar.SECOND, 5);
            clock.set(Calendar.MILLISECOND, 0);
            incomingDate = (int) (clock.getTimeInMillis() / 1000);
            clock.set(Calendar.HOUR_OF_DAY, 11);
            clock.set(Calendar.MINUTE, 11);
            clock.set(Calendar.SECOND, 8);
            outgoingDate = (int) (clock.getTimeInMillis() / 1000);
        }

        MessageObject message1 = null;
        MessageObject message2 = null;
        MessageObject question = null;
        MessageObject readiness = null;
        final boolean unifiedChat = oriGramAppearance && type == 0;
        if (oriGramAppearance && type != TYPE_ORIGRAM_POSTS) {
            cells = new ChatMessageCell[unifiedChat ? 5 : 3];
            setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
        }
        if (type == TYPE_ORIGRAM_POSTS) {
            cells = new ChatMessageCell[3];
            setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
            message2 = oriGramPostSample(currentAccount, 101, incomingDate,
                    LocaleController.getString(R.string.OriGramPostSampleOne), 1248, 24, 42, 18, 30, false, false);
            message1 = oriGramPostSample(currentAccount, 102, outgoingDate,
                    LocaleController.getString(R.string.OriGramPostSampleTwo), 368, 0, 12, 0, 0, false, false);
        } else if (type == TYPE_ORIGRAM_MEDIA) {
            // Two local photos so the size toggle is visible even while the
            // other sample remains covered by its native spoiler.
            setPadding(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
            message2 = oriGramMediaSample(currentAccount, 201, incomingDate, false);
            message1 = oriGramMediaSample(currentAccount, 202, outgoingDate, true);
        } else if (type == TYPE_ORIGRAM_TRANSLATION) {
            cells = new ChatMessageCell[2];
            TLRPC.Message sample = new TLRPC.TL_message();
            sample.message = translationSample == null ? "mi amas vin en ĉiuj disponeblaj lingvoj" : translationSample;
            sample.date = incomingDate;
            sample.dialog_id = 1;
            sample.flags = 257;
            sample.id = 1;
            sample.from_id = new TLGen_Peer_peerUser();
            sample.peer_id = new TLGen_Peer_peerUser();
            sample.peer_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            sample.media = new TLRPC.TL_messageMediaEmpty();
            sample.out = false;
            message2 = new MessageObject(currentAccount, sample, true, false);
            message2.eventId = 1;

            TLRPC.Message reply = new TLRPC.TL_message();
            reply.message = translationReply == null ? "❤️" : translationReply;
            reply.date = incomingDate + 60;
            reply.dialog_id = 1;
            reply.flags = 257;
            reply.id = 2;
            reply.from_id = new TLGen_Peer_peerUser();
            reply.from_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            reply.peer_id = new TLGen_Peer_peerUser();
            reply.peer_id.user_id = 1;
            reply.media = new TLRPC.TL_messageMediaEmpty();
            reply.out = true;
            message1 = new MessageObject(currentAccount, reply, true, false);
            message1.eventId = 1;
        } else if (type == TYPE_ORIGRAM_WEATHER) {
            weatherButtonProvider = resourcesProvider;
            weatherButtonPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            weatherSoundIcon = ContextCompat.getDrawable(context, R.drawable.filled_sound_on);
            weatherMutedIcon = ContextCompat.getDrawable(context, R.drawable.video_muted);
            if (weatherSoundIcon != null) weatherSoundIcon = weatherSoundIcon.mutate();
            if (weatherMutedIcon != null) weatherMutedIcon = weatherMutedIcon.mutate();
            weatherAvatars = new org.telegram.messenger.ImageReceiver[2];
            TLGen_User self = UserConfig.getInstance(currentAccount).getCurrentUser();
            for (int i = 0; i < weatherAvatars.length; i++) {
                org.telegram.messenger.ImageReceiver image = weatherAvatars[i] = new org.telegram.messenger.ImageReceiver(this);
                image.setCurrentAccount(currentAccount);
                image.setRoundRadius(AndroidUtilities.dp(16));
                image.setSuppressOriGramAvatarSnow(true);
                AvatarDrawable avatar = new AvatarDrawable(resourcesProvider);
                if (i == 0) {
                    image.setImageBitmap(org.telegram.ui.Components.OriGramPreviewAvatars.bitmap(context, org.telegram.ui.Components.OriGramPreviewAvatars.ORIGINAL));
                } else if (self == null) {
                    image.setImageBitmap(org.telegram.ui.Components.OriGramPreviewAvatars.bitmap(context, org.telegram.ui.Components.OriGramPreviewAvatars.forSample(4)));
                } else {
                    avatar.setInfo(currentAccount, self);
                    image.setForUserOrChat(self, avatar);
                }
            }
            // Native chat cells with the dedicated bundled OriGram weather photo.
            // These are synthetic messages; never fetch or send anything.
            TLRPC.Message message = new TLRPC.TL_message();
            message.message = LocaleController.getString(R.string.OriGramPreviewQuestion);
            message.date = incomingDate;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLGen_Peer_peerUser();
            message.from_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = false;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            message2 = new MessageObject(currentAccount, message, true, false);
            message2.eventId = 1;
            message2.resetLayout();

            message = new TLRPC.TL_message();
            message.date = outgoingDate;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLGen_Peer_peerUser();
            message.from_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            message.id = 2;
            message.media = new TLRPC.TL_messageMediaPhoto();
            message.media.flags |= 3;
            message.media.photo = new TLRPC.TL_photo();
            message.media.photo.file_reference = new byte[0];
            message.media.photo.id = 1;
            message.media.photo.date = date;
            TLRPC.TL_photoSize photoSize = new TLRPC.TL_photoSize();
            photoSize.size = 0;
            photoSize.w = 320;
            photoSize.h = 226;
            photoSize.type = "s";
            photoSize.location = new TLRPC.TL_fileLocationUnavailable();
            message.media.photo.sizes.add(photoSize);
            message.message = "";
            message.out = true;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = 0;
            message1 = new MessageObject(currentAccount, message, true, false);
            message1.useCustomPhoto = true;
            message1.customPreviewPhotoResId = R.drawable.origram_weather_preview;
            message1.eventId = 1;
            message1.resetLayout();
        } else if (type == TYPE_PEER_COLOR) {
            final boolean isChannel = dialogId < 0;

            TLRPC.Message message = new TLRPC.TL_message();
            message.message = LocaleController.getString(isChannel ? R.string.ChannelColorPreview : R.string.UserColorPreview);
            message.reply_to = new TLRPC.TL_messageReplyHeader();
            message.reply_to.flags |= 1;
            if (dialogId == 0) {
                message.reply_to.reply_to_peer_id = new TLGen_Peer_peerUser();
                message.reply_to.reply_to_peer_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.reply_to.reply_to_peer_id = new TLGen_Peer_peerChannel();
                message.reply_to.reply_to_peer_id.channel_id = -dialogId;
            }
            message.replyMessage = new TLRPC.Message();
            message.replyMessage.media = new TLRPC.TL_messageMediaEmpty();
            if (dialogId == 0) {
                message.replyMessage.from_id = new TLGen_Peer_peerUser();
                message.replyMessage.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
                message.replyMessage.peer_id = new TLGen_Peer_peerUser();
                message.replyMessage.peer_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.replyMessage.from_id = new TLGen_Peer_peerChannel();
                message.replyMessage.from_id.channel_id = -dialogId;
                message.replyMessage.peer_id = new TLGen_Peer_peerChannel();
                message.replyMessage.peer_id.channel_id = -dialogId;
            }
            message.replyMessage.message = LocaleController.getString(isChannel ? R.string.ChannelColorPreviewReply : R.string.UserColorPreviewReply);
            message.media = new TLRPC.TL_messageMediaWebPage();
            message.media.webpage = new TLGen_WebPage_webPage();
            message.media.webpage.embed_url = "https://telegram.org/";
            message.media.webpage.flags |= 2;
            message.media.webpage.site_name = LocaleController.getString(R.string.AppName);
            message.media.webpage.flags |= 4;
            message.media.webpage.title = LocaleController.getString(isChannel ? R.string.ChannelColorPreviewLinkTitle : R.string.UserColorPreviewLinkTitle);
            message.media.webpage.flags |= 8;
            message.media.webpage.description = LocaleController.getString(isChannel ? R.string.ChannelColorPreviewLinkDescription : R.string.UserColorPreviewLinkDescription);
            message.date = date + 60;
            message.dialog_id = 1;
            message.flags = 259;
            if (dialogId == 0) {
                message.from_id = new TLGen_Peer_peerUser();
                message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.from_id = new TLGen_Peer_peerChannel();
                message.from_id.channel_id = -dialogId;
            }
            message.id = 1;
            message.out = false;
            if (dialogId == 0) {
                message.peer_id = new TLGen_Peer_peerUser();
                message.peer_id.user_id = 0;
            } else {
                message.peer_id = new TLGen_Peer_peerChannel();
                message.peer_id.channel_id = -dialogId;
            }

            message1 = new MessageObject(UserConfig.selectedAccount, message, true, false);
            message1.notime = true;
            message1.forceAvatar = true;
            message1.resetLayout();
            message1.eventId = 1;
        } else if (type == TYPE_REACTIONS_DOUBLE_TAP)  {
            TLRPC.Message message = new TLRPC.TL_message();
            message.message = LocaleController.getString(R.string.DoubleTapPreviewMessage);
            message.date = date + 60;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLGen_Peer_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = false;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = 0;

            message1 = new MessageObject(UserConfig.selectedAccount, message, true, false);
            message1.resetLayout();
            message1.eventId = 1;
            message1.customName = LocaleController.getString(R.string.DoubleTapPreviewSenderName);
            message1.customAvatarDrawable = ContextCompat.getDrawable(context, R.drawable.dino_pic);
            message1.overrideLinkColor = 5;
            message1.overrideLinkEmoji = 0;
        } else {
            TLRPC.Message message = new TLRPC.TL_message();
            if (oriGramAppearance) {
                message.message = LocaleController.getString(R.string.OriGramPreviewQuestion).replace("👀", "").trim();
            } else if (type == 0) {
                message.message = LocaleController.getString(R.string.FontSizePreviewReply);
            } else {
                message.message = LocaleController.getString(R.string.NewThemePreviewReply);
            }
            String greeting = "\uD83D\uDC4B";
            int index = message.message.indexOf(greeting);
            if (index >= 0) {
                TLRPC.TL_messageEntityCustomEmoji entity = new TLRPC.TL_messageEntityCustomEmoji();
                entity.offset = index;
                entity.length = greeting.length();
                entity.document_id = 5386654653003864312L;
                message.entities.add(entity);
            }
            message.date = date + 60;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLGen_Peer_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = true;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = 0;
            if (oriGramAppearance) {
                message.date = incomingDate - 60;
            }
            MessageObject replyMessageObject = new MessageObject(UserConfig.selectedAccount, message, true, false);
            if (oriGramAppearance) {
                question = replyMessageObject;
                question.eventId = 1;
                question.resetLayout();
                TLRPC.Message ready = new TLRPC.TL_message();
                ready.message = LocaleController.getString(R.string.OriGramPreviewReady) + " 😎";
                TLRPC.TL_messageEntitySpoiler sampleSpoiler = new TLRPC.TL_messageEntitySpoiler();
                sampleSpoiler.offset = 0;
                sampleSpoiler.length = ready.message.length() - " 😎".length();
                ready.entities.add(sampleSpoiler);
                ready.flags |= 128;
                ready.date = incomingDate - 30;
                ready.dialog_id = 1;
                ready.flags |= 257;
                ready.from_id = new TLGen_Peer_peerUser();
                ready.peer_id = new TLGen_Peer_peerUser();
                ready.peer_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
                ready.id = 4;
                ready.media = new TLRPC.TL_messageMediaEmpty();
                ready.out = false;
                ready.flags |= 8;
                ready.reply_to = new TLRPC.TL_messageReplyHeader();
                ready.reply_to.flags |= 16;
                ready.reply_to.reply_to_msg_id = message.id;
                // Local preview only: the account owner reacts to the incoming message.
                TLRPC.TL_reactionEmoji confetti = new TLRPC.TL_reactionEmoji();
                confetti.emoticon = "🎉";
                TLRPC.TL_reactionCount confettiCount = new TLRPC.TL_reactionCount();
                confettiCount.reaction = confetti;
                confettiCount.count = 1;
                confettiCount.chosen = true;
                ready.reactions = new TLGen_MessageReactions_messageReactions();
                ready.reactions.can_see_list = true;
                ready.reactions.results.add(confettiCount);
                if (unifiedChat) {
                    // Reuse the existing reply for the paid reaction and counter preview.
                    // All counts are synthetic; no extra row or real channel is needed.
                    TLRPC.TL_reactionCount paidCount = new TLRPC.TL_reactionCount();
                    paidCount.reaction = new TLRPC.TL_reactionPaid();
                    paidCount.count = 12;
                    ready.reactions.results.add(paidCount);
                    ready.post = true;
                    ready.flags |= TLRPC.MESSAGE_FLAG_HAS_VIEWS;
                    ready.views = 1248;
                    ready.forwards = 24;
                }
                TLGen_MessagePeerReaction myReaction = new TLGen_MessagePeerReaction_messagePeerReaction();
                myReaction.peer_id = new TLGen_Peer_peerUser();
                myReaction.peer_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
                myReaction.reaction = confetti;
                ready.reactions.recent_reactions.add(myReaction);
                ready.flags |= 1 << 20;
                readiness = new MessageObject(currentAccount, ready, true, false);
                readiness.eventId = 1;
                readiness.replyMessageObject = question;
                readiness.resetLayout();
            }

            message = new TLRPC.TL_message();
            if (oriGramAppearance) {
                message.message = LocaleController.getString(R.string.OriGramInlineCurrencySample);
            } else if (type == 0) {
                message.message = LocaleController.getString(R.string.FontSizePreviewLine2);
            } else {
                String text = LocaleController.getString(R.string.NewThemePreviewLine3);
                StringBuilder builder = new StringBuilder(text);
                int index1 = text.indexOf('*');
                int index2 = text.lastIndexOf('*');
                if (index1 != -1 && index2 != -1) {
                    builder.replace(index2, index2 + 1, "");
                    builder.replace(index1, index1 + 1, "");
                    TLRPC.TL_messageEntityTextUrl entityUrl = new TLRPC.TL_messageEntityTextUrl();
                    entityUrl.offset = index1;
                    entityUrl.length = index2 - index1 - 1;
                    entityUrl.url = "https://telegram.org";
                    message.entities.add(entityUrl);
                }
                message.message = builder.toString();
            }
            String cool = "\uD83D\uDE0E";
            int index1 = message.message.indexOf(cool);
            if (index1 >= 0) {
                TLRPC.TL_messageEntityCustomEmoji entity = new TLRPC.TL_messageEntityCustomEmoji();
                entity.offset = index1;
                entity.length = cool.length();
                entity.document_id = 5373141891321699086L;
                message.entities.add(entity);
            }
            message.date = outgoingDate;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLGen_Peer_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = oriGramAppearance ? 3 : 1;
            if (oriGramAppearance) {
                message.flags |= TLRPC.MESSAGE_FLAG_EDITED;
                message.edit_date = outgoingDate + 60;
            }
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = true;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = 0;
            message1 = new MessageObject(UserConfig.selectedAccount, message, true, false);
            message1.resetLayout();
            message1.overrideLinkColor = 5;
            message1.overrideLinkEmoji = 0;
            message1.eventId = 1;

            message = new TLRPC.TL_message();
            if (oriGramAppearance) {
                message.message = LocaleController.getString(R.string.OriGramPreviewAnswer);
                // Local sample with no peer link or real forwarding history.
                message.fwd_from = new TLGen_MessageFwdHeader_messageFwdHeader();
                message.fwd_from.from_name = "OriGram";
                message.fwd_from.date = incomingDate - 86400;
                message.fwd_from.flags |= 32;
            } else if (type == 0) {
                message.message = LocaleController.getString(R.string.FontSizePreviewLine1);
            } else {
                message.message = LocaleController.getString(R.string.NewThemePreviewLine1);
            }
            message.date = incomingDate;
            message.dialog_id = 1;
            message.flags = 257 + 8;
            if (oriGramAppearance) message.flags |= TLRPC.MESSAGE_FLAG_FWD;
            message.from_id = new TLGen_Peer_peerUser();
            message.id = oriGramAppearance ? 2 : 1;
            if (oriGramAppearance) {
                // The question is kept only as the quoted reply in readiness.
                message.flags &= ~8;
            } else {
                message.reply_to = new TLRPC.TL_messageReplyHeader();
                message.reply_to.flags |= 16;
                message.reply_to.reply_to_msg_id = 5;
            }
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = false;
            message.peer_id = new TLGen_Peer_peerUser();
            message.peer_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message2 = new MessageObject(UserConfig.selectedAccount, message, true, false);
            if (type == 0) {
//                message2.customReplyName = LocaleController.getString(R.string.FontSizePreviewName);
            } else {
                message2.customReplyName = LocaleController.getString(R.string.NewThemePreviewName);
            }
            message2.eventId = 1;
            message2.resetLayout();
            if (!oriGramAppearance) message2.replyMessageObject = replyMessageObject;
            if (type == 0) {
                // the incoming preview message has a sender, so Plain shows it as in a group: avatar, name, time
                message2.customName = LocaleController.getString(R.string.ChatSettingsPreviewSenderName);
                message2.customAvatarDrawable = ContextCompat.getDrawable(context, R.drawable.widget_avatar_8);
            }
            if (type == TYPE_GROUP_PEER_COLOR) {
                TLGen_User user = new TLGen_User_user();
                user.first_name = LocaleController.getString(R.string.GroupThemePreviewSenderName);
                message2.customName = user.first_name;
                message2.customAvatarDrawable = new AvatarDrawable(user, false);
            }
        }

        for (int a = 0; a < cells.length; a++) {
            cells[a] = new ChatMessageCell(context, currentAccount, false, null, resourcesProvider) {
                private int weatherRowWidth;

                @Override
                public int getParentWidth() {
                    if (type == TYPE_ORIGRAM_MEDIA) {
                        int width = weatherRowWidth > 0 ? weatherRowWidth : super.getParentWidth();
                        return width;
                    }
                    return (unifiedChat || type == TYPE_ORIGRAM_WEATHER || type == TYPE_ORIGRAM_POSTS) && weatherRowWidth > 0
                            ? weatherRowWidth : super.getParentWidth();
                }

                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    if (unifiedChat || type == TYPE_ORIGRAM_WEATHER || type == TYPE_ORIGRAM_POSTS || type == TYPE_ORIGRAM_MEDIA) {
                        int width = MeasureSpec.getSize(widthMeasureSpec);
                        if (width > 0 && weatherRowWidth != width) {
                            weatherRowWidth = width;
                            MessageObject object = getMessageObject();
                            if (object != null) {
                                // Text layout must use the same available width as the native bubble.
                                if (object.type == MessageObject.TYPE_TEXT) {
                                    // The native preview flag hides text in ChatMessageCell.
                                    // Only override the text layout width, not drawing mode.
                                    object.oriGramPreviewLayoutWidth = width;
                                    object.resetLayout();
                                }
                                forceResetMessageObject();
                            }
                        }
                    }
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }

                private GestureDetector gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        if (type != TYPE_REACTIONS_DOUBLE_TAP || MediaDataController.getInstance(currentAccount).getDoubleTapReaction() == null) {
                            return false;
                        }
                        boolean added = getMessageObject().selectReaction(ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(MediaDataController.getInstance(currentAccount).getDoubleTapReaction()), false, false);
                        setMessageObject(getMessageObject(), null, false, false, false);
                        requestLayout();
                        ReactionsEffectOverlay.removeCurrent(false);
                        if (added) {
                            ReactionsEffectOverlay.show(fragment, null, cells[1], null, e.getX(), e.getY(), ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(MediaDataController.getInstance(currentAccount).getDoubleTapReaction()), currentAccount, ReactionsEffectOverlay.LONG_ANIMATION);
                            ReactionsEffectOverlay.startAnimation();
                        }
                        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                            @Override
                            public boolean onPreDraw() {
                                getViewTreeObserver().removeOnPreDrawListener(this);
                                getTransitionParams().resetAnimation();
                                getTransitionParams().animateChange();
                                getTransitionParams().animateChange = true;
                                getTransitionParams().animateChangeProgress = 0f;
                                ValueAnimator valueAnimator = ValueAnimator.ofFloat(0, 1f);
                                valueAnimator.addUpdateListener(valueAnimator1 -> {
                                    getTransitionParams().animateChangeProgress = (float) valueAnimator1.getAnimatedValue();
                                    invalidate();
                                });
                                valueAnimator.addListener(new AnimatorListenerAdapter() {
                                    @Override
                                    public void onAnimationEnd(Animator animation) {
                                        super.onAnimationEnd(animation);
                                        getTransitionParams().resetAnimation();
                                        getTransitionParams().animateChange = false;
                                        getTransitionParams().animateChangeProgress = 1f;
                                    }
                                });
                                valueAnimator.start();
                                return false;
                            }
                        });

                        return true;
                    }
                });

                @Override
                public boolean onTouchEvent(MotionEvent event) {
                    if (allowLoadingOnTouch()) {
                        return super.onTouchEvent(event);
                    }
                    gestureDetector.onTouchEvent(event);
                    return true;
                }

                private final AnimatedColor color1 = new AnimatedColor(this, 0, 180, CubicBezierInterpolator.EASE_OUT);
                private final AnimatedColor color2 = new AnimatedColor(this, 0, 180, CubicBezierInterpolator.EASE_OUT);

                @Override
                protected void dispatchDraw(Canvas canvas) {
                    if (getMessageObject() != null && getMessageObject().overrideLinkColor >= 0) {
                        final int colorId = getMessageObject().overrideLinkColor;
                        final int color1, color2;
                        if (colorId >= 14) {
                            MessagesController messagesController = MessagesController.getInstance(UserConfig.selectedAccount);
                            MessagesController.PeerColors peerColors = messagesController != null ? messagesController.peerColors : null;
                            MessagesController.PeerColor peerColor = peerColors != null ? peerColors.getColor(colorId) : null;
                            if (peerColor != null) {
                                final int peerColorValue = peerColor.getColor1();
                                color1 = getThemedColor(Theme.keys_avatar_background[AvatarDrawable.getPeerColorIndex(peerColorValue)]);
                                color2 = getThemedColor(Theme.keys_avatar_background2[AvatarDrawable.getPeerColorIndex(peerColorValue)]);
                            } else {
                                color1 = getThemedColor(Theme.keys_avatar_background[AvatarDrawable.getColorIndex(colorId)]);
                                color2 = getThemedColor(Theme.keys_avatar_background2[AvatarDrawable.getColorIndex(colorId)]);
                            }
                        } else {
                            color1 = getThemedColor(Theme.keys_avatar_background[AvatarDrawable.getColorIndex(colorId)]);
                            color2 = getThemedColor(Theme.keys_avatar_background2[AvatarDrawable.getColorIndex(colorId)]);
                        }
                        avatarDrawable.setColor(this.color1.set(color1), this.color2.set(color2));
                    } else {
                        color1.set(avatarDrawable.getColor());
                        color2.set(avatarDrawable.getColor2());
                    }
                    if (getAvatarImage() != null && getAvatarImage().getImageHeight() != 0) {
                        getAvatarImage().setImageCoords(getAvatarImage().getImageX(), getMeasuredHeight() - getAvatarImage().getImageHeight() - AndroidUtilities.dp(4), getAvatarImage().getImageWidth(), getAvatarImage().getImageHeight());
                        getAvatarImage().setRoundRadius((int) (getAvatarImage().getImageHeight() / 2f));
                        getAvatarImage().draw(canvas);
                    } else if (type == TYPE_REACTIONS_DOUBLE_TAP) {
                        invalidate();
                    }
                    super.dispatchDraw(canvas);
                }
            };
            cells[a].setDelegate(new ChatMessageCell.ChatMessageCellDelegate() {

                @Override
                public boolean canPerformActions() {
                    return allowLoadingOnTouch();
                }

                @Override
                public void didPressReplyMessage(ChatMessageCell cell, int id, float x, float y, boolean longpress) {
                    if (allowLoadingOnTouch()) {
                        progress = ChatActivity.PROGRESS_REPLY;
                        cell.invalidate();

                        AndroidUtilities.cancelRunOnUIThread(cancelProgress);
                        AndroidUtilities.runOnUIThread(cancelProgress, 5000);
                    }
                }

                @Override
                public void needOpenWebView(MessageObject message, String url, String title, String description, String originalUrl, int w, int h) {
                    if (allowLoadingOnTouch()) {
                        progress = ChatActivity.PROGRESS_INSTANT;
                        AndroidUtilities.cancelRunOnUIThread(cancelProgress);
                        AndroidUtilities.runOnUIThread(cancelProgress, 5000);
                    }
                }

                @Override
                public void didPressInstantButton(ChatMessageCell cell, int type) {
                    if (allowLoadingOnTouch()) {
                        progress = ChatActivity.PROGRESS_INSTANT;
                        cell.invalidate();

                        AndroidUtilities.cancelRunOnUIThread(cancelProgress);
                        AndroidUtilities.runOnUIThread(cancelProgress, 5000);
                    }
                }

                @Override
                public boolean isProgressLoading(ChatMessageCell cell, int type) {
                    return type == progress;
                }
            });
            cells[a].isChat = type == TYPE_REACTIONS_DOUBLE_TAP || type == TYPE_GROUP_PEER_COLOR;
            cells[a].setFullyDraw(true);
            if (type == 0 && (!unifiedChat || a < 3)) {
                cells[a].stylePreview = new ChatMessageCell.StylePreview(); // [STYLE-PICKER] Chat Settings' preview
            }
            MessageObject messageObject;
            if (type == TYPE_ORIGRAM_POSTS && a == 2) {
                messageObject = oriGramPostSample(currentAccount, 103, outgoingDate + 60,
                        "", 5821, 137, 27, 6, 0, true, false);
            } else if (unifiedChat && a >= 3) {
                messageObject = a == 3 ? oriGramMediaSample(currentAccount, 202, outgoingDate + 120, true, false)
                        : oriGramStickerSample(context, currentAccount, outgoingDate + 180);
            } else {
                messageObject = oriGramAppearance && type != TYPE_ORIGRAM_POSTS
                        ? (a == 0 ? readiness : a == 1 ? message2 : message1)
                        : (a == 0 ? message2 : message1);
            }
            if (messageObject == null) {
                continue;
            }
            cells[a].setMessageObject(messageObject, null, false, false, false);
            if ((unifiedChat || type == TYPE_ORIGRAM_POSTS) && messageObject.type == MessageObject.TYPE_PHOTO) {
                cells[a].setOriGramMediaSizePreviewEnabled(
                        org.telegram.messenger.SharedConfig.MessageOption.SHOW_MEDIA_SIZE.enabled(), false);
            }
            LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT);
            if (type == TYPE_ORIGRAM_WEATHER) {
                if (a == 0) row.leftMargin = AndroidUtilities.dp(38);
                else row.rightMargin = AndroidUtilities.dp(38);
            }
            addView(cells[a], row);
        }
    }

    private static MessageObject oriGramStickerSample(Context context, int account, int date) {
        TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = 203;
        message.date = date;
        message.dialog_id = 1;
        message.flags = 257 | 512;
        message.from_id = new TLGen_Peer_peerUser();
        message.from_id.user_id = UserConfig.getInstance(account).getClientUserId();
        message.peer_id = new TLGen_Peer_peerUser();
        message.peer_id.user_id = 0;
        message.out = true;
        message.message = "";
        message.media = new TLRPC.TL_messageMediaDocument();
        message.media.flags = 1;
        TLRPC.TL_document document = new TLRPC.TL_document();
        // Zero ID deliberately denotes a bundled sample, never a remote sticker.
        document.id = 0;
        document.date = date;
        document.mime_type = "image/webp";
        document.file_reference = new byte[0];
        TLRPC.TL_documentAttributeSticker sticker = new TLRPC.TL_documentAttributeSticker();
        sticker.alt = "🐱";
        sticker.stickerset = new TLGen_InputStickerSet_inputStickerSetEmpty();
        document.attributes.add(sticker);
        android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeResource(context.getResources(), R.drawable.origram_preview_cat_gray_white, bounds);
        TLRPC.TL_documentAttributeImageSize size = new TLRPC.TL_documentAttributeImageSize();
        size.w = Math.max(1, bounds.outWidth);
        size.h = Math.max(1, bounds.outHeight);
        document.attributes.add(size);
        message.media.document = document;
        MessageObject sample = new MessageObject(account, message, true, false);
        sample.eventId = 1;
        sample.useCustomPhoto = true;
        sample.customPreviewPhotoResId = R.drawable.origram_preview_cat_gray_white;
        sample.resetLayout();
        return sample;
    }

    private static MessageObject oriGramMediaSample(int account, int id, int date, boolean spoiler) {
        return oriGramMediaSample(account, id, date, spoiler, spoiler);
    }

    private static MessageObject oriGramMediaSample(int account, int id, int date, boolean spoiler, boolean outgoing) {
        TLRPC.TL_message message = new TLRPC.TL_message();
        message.date = date;
        message.dialog_id = 1;
        message.id = id;
        message.flags = 257 | 512;
        message.from_id = new TLGen_Peer_peerUser();
        message.from_id.user_id = outgoing ? UserConfig.getInstance(account).getClientUserId() : 0;
        message.peer_id = new TLGen_Peer_peerUser();
        message.peer_id.user_id = outgoing ? 0 : UserConfig.getInstance(account).getClientUserId();
        message.out = outgoing;
        message.message = "";
        message.media = oriGramPreviewPhoto(id, date, spoiler);
        MessageObject sample = new MessageObject(account, message, true, false);
        sample.eventId = 1;
        sample.useCustomPhoto = true;
        sample.customPreviewPhotoResId = R.drawable.origram_weather_preview;
        sample.resetLayout();
        return sample;
    }

    private static TLRPC.TL_messageMediaPhoto oriGramPreviewPhoto(int id, int date, boolean spoiler) {
        TLRPC.TL_messageMediaPhoto media = new TLRPC.TL_messageMediaPhoto();
        media.flags = 3;
        media.spoiler = spoiler;
        media.photo = new TLRPC.TL_photo();
        media.photo.id = id;
        media.photo.date = date;
        media.photo.file_reference = new byte[0];
        TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
        size.type = "s"; // Local-only thumb; the native cell never requests a full photo.
        size.w = 320;
        size.h = 226;
        size.size = 4140; // Bundled origram_weather_preview.webp at this revision.
        size.location = new TLRPC.TL_fileLocationUnavailable();
        media.photo.sizes.add(size);
        return media;
    }

    private static MessageObject oriGramPostSample(int account, int id, int date, String text,
                                                    int views, int forwards, int hearts, int thumbs, int stars,
                                                    boolean photo, boolean spoiler) {
        // Local synthetic post, deliberately not associated with a real channel.
        TLRPC.TL_message message = new TLRPC.TL_message();
        TLGen_Peer_peerChannel peer = new TLGen_Peer_peerChannel();
        peer.channel_id = 0;
        message.peer_id = peer;
        message.from_id = peer;
        message.dialog_id = 1;
        message.id = id;
        message.date = date;
        message.message = text;
        message.media = photo ? oriGramPreviewPhoto(id, date, spoiler) : new TLRPC.TL_messageMediaEmpty();
        message.post = true;
        message.flags = 257 | TLRPC.MESSAGE_FLAG_HAS_VIEWS | (1 << 20);
        if (photo) message.flags |= 512;
        if (id == 101) {
            message.flags |= TLRPC.MESSAGE_FLAG_EDITED;
            message.edit_date = date + 60;
        }
        if (!photo && spoiler && !text.isEmpty()) {
            TLRPC.TL_messageEntitySpoiler entity = new TLRPC.TL_messageEntitySpoiler();
            entity.offset = 0;
            entity.length = text.length();
            message.entities.add(entity);
            message.flags |= 128;
        }
        message.views = views;
        message.forwards = forwards;
        message.reactions = new TLGen_MessageReactions_messageReactions();
        TLRPC.TL_reactionEmoji heart = new TLRPC.TL_reactionEmoji();
        heart.emoticon = "❤";
        TLRPC.TL_reactionEmoji thumb = new TLRPC.TL_reactionEmoji();
        thumb.emoticon = "👍";
        TLRPC.Reaction[] reactions = {heart, thumb, new TLRPC.TL_reactionPaid()};
        int[] counts = {hearts, thumbs, stars};
        for (int i = 0; i < reactions.length; i++) {
            if (counts[i] <= 0) continue;
            TLRPC.TL_reactionCount count = new TLRPC.TL_reactionCount();
            count.reaction = reactions[i];
            count.count = counts[i];
            message.reactions.results.add(count);
        }
        MessageObject sample = new MessageObject(account, message, true, false);
        sample.eventId = 1;
        sample.viewsReloaded = true;
        if (photo) {
            sample.useCustomPhoto = true;
            sample.customPreviewPhotoResId = R.drawable.origram_weather_preview;
        }
        sample.resetLayout();
        return sample;
    }

    public void setWeatherAvatarsLive(boolean live) {
        weatherAvatarsLive = live;
        invalidate();
    }

    public boolean usesFrozenWeatherDecorations() {
        return weatherAvatars != null && !weatherAvatarsLive;
    }

    private void drawWeatherAvatars(Canvas canvas) {
        if (weatherAvatars == null) return;
        final float size = AndroidUtilities.dp(32);
        for (int i = 0; i < weatherAvatars.length; i++) {
            ChatMessageCell cell = cells[i];
            if (cell == null || cell.getHeight() == 0) continue;
            float x = i == 0 ? AndroidUtilities.dp(4) : getWidth() - size - AndroidUtilities.dp(4);
            float y = cell.getY() + cell.getHeight() - size - AndroidUtilities.dp(4);
            org.telegram.messenger.ImageReceiver avatar = weatherAvatars[i];
            avatar.setImageCoords(x, y, size, size);
            avatar.draw(canvas);
            org.telegram.ui.Components.OriGramSnowEngine.drawPreviewAvatarDecoration(canvas, avatar,
                    this, x, y, size, weatherAvatarsLive);
        }
        drawWeatherSoundButton(canvas);
    }

    /** Weather-only sound control in the upper-right of the sample chat. */
    private void drawWeatherSoundButton(Canvas canvas) {
        Drawable icon = org.telegram.ui.Components.OriGramWeatherAudio.isMuted() ? weatherMutedIcon : weatherSoundIcon;
        if (icon == null) return;
        final float size = AndroidUtilities.dp(org.telegram.ui.Components.chat.buttons.ChatActivityBlurredRoundButton.BUTTON_SIZE);
        final float x = getWidth() - size - AndroidUtilities.dp(4);
        final float y = AndroidUtilities.dp(4);
        weatherButtonPaint.setColor(Theme.getColor(Theme.key_chat_messagePanelBackground, weatherButtonProvider));
        canvas.drawCircle(x + size / 2f, y + size / 2f, size / 2f, weatherButtonPaint);
        icon.setTint(Theme.getColor(Theme.key_glass_defaultIcon, weatherButtonProvider));
        final int iconSize = AndroidUtilities.dp(24);
        final int iconX = Math.round(x + (size - iconSize) / 2f);
        final int iconY = Math.round(y + (size - iconSize) / 2f);
        icon.setBounds(iconX, iconY, iconX + iconSize, iconY + iconSize);
        icon.draw(canvas);
        org.telegram.ui.Components.OriGramSnowEngine.drawRoundControlDecoration(
                canvas, this, x, y, size, 1f, weatherAvatarsLive);
    }

    // [STYLE-PICKER] a message style switch drawn as one morph: each part of a message (bubble, shadow, quote plate,
    // author name, quote, arrow, text, time) is recorded on its own RenderNode, the old style before the switch and the
    // new one every frame, and moved, scaled and faded on its own; the wallpaper goes or comes with a feathered wave
    private StyleMorph styleMorph;

    public boolean beginStyleMorph(float originX) {
        endStyleMorph();
        if (android.os.Build.VERSION.SDK_INT < 29 || !isHardwareAccelerated() || getWidth() <= 0) {
            return false;
        }
        final StyleMorph morph = new StyleMorph();
        if (!morph.capture(originX)) {
            return false;
        }
        styleMorph = morph;
        return true;
    }

    public void setStyleMorphProgress(float progress) {
        if (styleMorph != null) {
            styleMorph.progress = progress;
            invalidate();
        }
    }

    public void endStyleMorph() {
        if (styleMorph == null) {
            return;
        }
        styleMorph = null;
        if (oldBackgroundGradientDisposable != null) {
            oldBackgroundGradientDisposable.dispose();
            oldBackgroundGradientDisposable = null;
        }
        oldBackgroundDrawable = null;
        compactAnimation = false;
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (styleMorph != null && canvas.isHardwareAccelerated()) {
            styleMorph.drawCells(canvas);
            invalidate();
            return;
        }
        super.dispatchDraw(canvas);
        drawWeatherAvatars(canvas);
    }

    @androidx.annotation.RequiresApi(29)
    private final class StyleMorph {
        private static final String MASK =
            "uniform float2 center;" +
            "uniform float radius;" +
            "uniform float feather;" +
            "uniform half rim;" +
            "uniform half mode;" +
            "half4 main(float2 p) {" +
            "  float m = smoothstep(radius - feather, radius, distance(p, center));" +
            "  if (mode < 0.5) return half4(half(1.0 - m));" +
            "  half b = rim * half(1.0 - abs(m * 2.0 - 1.0));" +
            "  return half4(b, b, b, b);" +
            "}";

        private static final int BUBBLE = 0, PLATE = 1, NAME = 2, REPLY = 3, ICON = 4, TEXT = 5, TIME = 6, SHADOW = 7, SENDER = 8, NAME_REST = 9, LAYERS = 10;
        private final int[] flags = {
            ChatMessageCell.MORPH_BUBBLE, ChatMessageCell.MORPH_PLATE, ChatMessageCell.MORPH_NAME, ChatMessageCell.MORPH_REPLY_TEXT,
            ChatMessageCell.MORPH_ICON, ChatMessageCell.MORPH_TEXT, ChatMessageCell.MORPH_TIME, ChatMessageCell.MORPH_SHADOW,
            ChatMessageCell.MORPH_SENDER, ChatMessageCell.MORPH_NAME
        };

        // one message in one style: each part on its own layer, with where it sits in the cell
        private final class State {
            final android.graphics.RenderNode[] nodes = new android.graphics.RenderNode[LAYERS];
            final android.graphics.RectF[] rects = new android.graphics.RectF[LAYERS];
            final android.graphics.RectF curve = new android.graphics.RectF();
            int curveColor;
            android.text.Layout name;
            float sharedLeft, sharedRight; // the part of the name both styles write, in the cell
            float left, top, textX, textY;
            boolean bubble;

            State() {
                for (int k = 0; k < LAYERS; k++) {
                    nodes[k] = new android.graphics.RenderNode("styleMorph");
                    rects[k] = new android.graphics.RectF();
                }
            }

            void record(ChatMessageCell cell) {
                final int w = cell.getWidth(), h = cell.getHeight();
                left = cell.getLeft();
                top = cell.getTop();
                bubble = !SharedConfig.compactMode || cell.getMessageObject().isOutOwner();
                for (int k = 0; k < LAYERS; k++) {
                    final android.graphics.RenderNode node = nodes[k];
                    node.setPosition(0, 0, w, h);
                    final android.graphics.RecordingCanvas rc = node.beginRecording(w, h);
                    cell.morphLayers = flags[k];
                    try {
                        if (k == BUBBLE || k == SHADOW) {
                            cell.drawBackgroundInternal(rc, true);
                        } else {
                            cell.draw(rc);
                        }
                    } finally {
                        cell.morphLayers = ChatMessageCell.MORPH_ALL;
                        node.endRecording();
                    }
                    final android.graphics.RectF r = rects[k];
                    switch (k) {
                        case BUBBLE:
                            if (cell.getCurrentBackgroundDrawable(false) != null) {
                                r.set(cell.getCurrentBackgroundDrawable(false).getBounds());
                            } else {
                                r.setEmpty();
                            }
                            break;
                        case PLATE: r.set(cell.stylePreview.replyPlate); break;
                        case NAME:
                            r.set(cell.stylePreview.replyName);
                            name = cell.stylePreview.replyNameLayout;
                            break;
                        case REPLY: r.set(cell.stylePreview.replyText); break;
                        case ICON: r.set(cell.stylePreview.replyIcon); break;
                        case TIME: r.set(cell.stylePreview.time); break;
                        case SENDER:
                            curve.set(cell.stylePreview.replyCurve);
                            curveColor = cell.stylePreview.replyCurveColor;
                            break;
                        case TEXT:
                            textX = Float.isNaN(cell.stylePreview.textOrigin.x) ? cell.textX : cell.stylePreview.textOrigin.x;
                            textY = Float.isNaN(cell.stylePreview.textOrigin.y) ? cell.textY : cell.stylePreview.textOrigin.y;
                            break;
                    }
                }
            }

            void setSharedName(int length) {
                final float a = name.getPrimaryHorizontal(0), b = name.getPrimaryHorizontal(length), start = rects[NAME].left - name.getLineLeft(0);
                sharedLeft = start + Math.min(a, b);
                sharedRight = start + Math.max(a, b);
            }
        }

        // how much of the name both styles start with: a bubble writes it in full, Plain only the first name
        private int sharedNameLength(State o, State n) {
            if (o.name == null || n.name == null) {
                return 0;
            }
            final CharSequence a = o.name.getText(), b = n.name.getText();
            int length = 0;
            while (length < a.length() && length < b.length() && a.charAt(length) == b.charAt(length)) {
                length++;
            }
            while (length > 0 && Character.isWhitespace(a.charAt(length - 1))) {
                length--;
            }
            return length;
        }

        float progress;
        private float originX;
        private final State[] olds = new State[cells.length], news = new State[cells.length];
        private final android.graphics.RectF from = new android.graphics.RectF(), to = new android.graphics.RectF(), current = new android.graphics.RectF(), bubbleNow = new android.graphics.RectF();
        private android.graphics.RuntimeShader maskShader;
        private android.graphics.Paint maskPaint, rimPaint;

        boolean capture(float originX) {
            this.originX = originX;
            boolean any = false;
            for (int i = 0; i < cells.length; i++) {
                final ChatMessageCell cell = cells[i];
                if (cell == null || cell.stylePreview == null || cell.getMessageObject() == null || cell.getWidth() <= 0 || cell.getCurrentBackgroundDrawable(false) == null) {
                    continue;
                }
                olds[i] = new State();
                olds[i].record(cell);
                news[i] = new State();
                any = true;
            }
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                maskShader = new android.graphics.RuntimeShader(MASK);
                maskPaint = new android.graphics.Paint();
                maskPaint.setShader(maskShader);
                maskPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
                rimPaint = new android.graphics.Paint();
                rimPaint.setShader(maskShader);
            }
            return any;
        }

        void drawOldBackground(Canvas canvas, Drawable old) {
            final float p = progress;
            final int w = getMeasuredWidth(), h = getMeasuredHeight();
            if (maskShader == null || !canvas.isHardwareAccelerated()) {
                drawBackgroundLayer(canvas, old, (int) (255 * (1f - p)));
                return;
            }
            final float feather = AndroidUtilities.dp(28);
            final float cy = h;
            final float far = (float) Math.max(Math.hypot(originX, cy), Math.hypot(w - originX, cy));
            final float radius = p * (far + feather * 2);
            maskShader.setFloatUniform("center", originX, cy);
            maskShader.setFloatUniform("radius", radius);
            maskShader.setFloatUniform("feather", feather);
            maskShader.setFloatUniform("rim", Theme.isCurrentThemeDark() ? .04f : .08f);
            maskShader.setFloatUniform("mode", 0f);
            final int count = canvas.saveLayer(0, 0, w, h, null);
            drawBackgroundLayer(canvas, old, 255);
            canvas.drawRect(0, 0, w, h, maskPaint);
            canvas.restoreToCount(count);
            maskShader.setFloatUniform("mode", 1f);
            canvas.drawRect(0, 0, w, h, rimPaint);
        }

        private float phase(float p, float start, float end) {
            return Math.max(0f, Math.min(1f, (p - start) / (end - start)));
        }

        void drawCells(Canvas canvas) {
            final float p = progress;
            for (int i = 0; i < cells.length; i++) {
                final ChatMessageCell cell = cells[i];
                final State o = olds[i], n = news[i];
                if (cell == null || cell.getVisibility() != VISIBLE) continue;
                if (o == null || cell.getMessageObject() == null || cell.getCurrentBackgroundDrawable(false) == null) {
                    // The unified OriGram preview also contains media and a sticker.
                    drawChild(canvas, cell, getDrawingTime());
                    continue;
                }
                final ChatMessageTransitionParams tp = cell.getTransitionParams();
                if (tp.animateRichLayout || tp.animateMessageText || tp.animateChangeProgress != 1f) {
                    tp.resetAnimation();
                }
                n.record(cell);

                final float dx = (n.left + n.textX) - (o.left + o.textX);
                final float dy = (n.top + n.textY) - (o.top + o.textY);

                // bubble
                from.set(o.rects[BUBBLE]);
                from.offset(o.left, o.top);
                to.set(n.rects[BUBBLE]);
                to.offset(n.left, n.top);
                if (!o.bubble) {
                    from.set(to);
                    from.offset(-dx, -dy);
                    from.inset(from.width() * .06f, 0);
                }
                if (!n.bubble) {
                    to.set(from);
                    to.offset(dx, dy);
                    to.inset(to.width() * .06f, 0);
                }
                lerp(current, from, to, p);
                bubbleNow.set(current);
                if (o.bubble) {
                    // under a bubble of the other style it stays whole until that one covers it, so the wallpaper never
                    // shows through the two; then it goes, with the shadow some bubbles have in their own image
                    drawMapped(canvas, o.nodes[BUBBLE], o.rects[BUBBLE], n.bubble ? 1f - phase(p, .4f, .8f) : 1f - p);
                }
                if (n.bubble) {
                    drawMapped(canvas, n.nodes[BUBBLE], n.rects[BUBBLE], o.bubble ? phase(p, 0f, .5f) : p);
                }
                // the bubble's shadow leaves early and comes back late, so it never lingers on a plain background
                if (o.bubble) {
                    drawMapped(canvas, o.nodes[SHADOW], o.rects[BUBBLE], 1f - phase(p, 0f, .35f));
                }
                if (n.bubble) {
                    drawMapped(canvas, n.nodes[SHADOW], n.rects[BUBBLE], phase(p, .65f, 1f));
                }

                // quote plate (with its striped bar): shrinks into the compact line, or grows out of it
                final boolean oPlate = o.bubble && !o.rects[PLATE].isEmpty(), nPlate = n.bubble && !n.rects[PLATE].isEmpty();
                if (oPlate) {
                    final float pp = phase(p, 0f, .6f);
                    from.set(o.rects[PLATE]);
                    from.offset(o.left, o.top);
                    lineRect(to, n, from);
                    insetToPlate(to, o);
                    lerp(current, from, to, pp);
                    current.left = AndroidUtilities.lerp(from.left, to.left, p); // in step with the name
                    drawMapped(canvas, o.nodes[PLATE], o.rects[PLATE], 1f - pp);
                }
                if (nPlate) {
                    final float pp = phase(p, .25f, 1f);
                    to.set(n.rects[PLATE]);
                    to.offset(n.left, n.top);
                    lineRect(from, o, to);
                    insetToPlate(from, n);
                    lerp(current, from, to, pp);
                    current.left = AndroidUtilities.lerp(from.left, to.left, p); // in step with the name
                    drawMapped(canvas, n.nodes[PLATE], n.rects[PLATE], pp);
                }

                // the author name and the quote part on a curved path: one line in Plain, two in a bubble. Into the bubble
                // they part vertically first and close up sideways after; out of it the other way round, never crossing
                final float py = CubicBezierInterpolator.EASE_BOTH.getInterpolation(n.bubble ? phase(p, 0f, .6f) : phase(p, .4f, 1f));
                final float px = CubicBezierInterpolator.EASE_BOTH.getInterpolation(n.bubble ? phase(p, .3f, 1f) : phase(p, 0f, .7f));
                final android.graphics.RectF no = o.rects[NAME], nn = n.rects[NAME];
                final int shared = no.isEmpty() || nn.isEmpty() ? 0 : sharedNameLength(o, n);
                if (shared > 0) {
                    o.setSharedName(shared);
                    n.setSharedName(shared);
                }
                if (shared > 0 && o.sharedRight > o.sharedLeft && n.sharedRight > n.sharedLeft) {
                    // the first name travels between its two places and sizes; the last name rides along with it, gone
                    // before the quote comes up beside the name and back only after the quote has left
                    final float x = AndroidUtilities.lerp(o.left + o.sharedLeft, n.left + n.sharedLeft, p);
                    final float y = AndroidUtilities.lerp(o.top + no.centerY(), n.top + nn.centerY(), py);
                    final float w = AndroidUtilities.lerp(o.sharedRight - o.sharedLeft, n.sharedRight - n.sharedLeft, p);
                    drawName(canvas, o, x, y, w, 1f - phase(p, .45f, .8f), 1f - phase(p, 0f, .35f));
                    drawName(canvas, n, x, y, w, phase(p, .2f, .55f), phase(p, .55f, .95f));
                } else {
                    drawAt(canvas, o.nodes[NAME], o.left, o.top, 1f - phase(p, 0f, .2f), 1f, 0, 0);
                    drawAt(canvas, n.nodes[NAME], n.left, n.top, phase(p, .8f, 1f), 1f, 0, 0);
                }
                drawAt(canvas, o.nodes[ICON], o.left, o.top, 1f - phase(p, 0f, .6f), 1f, 0, 0);
                if (!n.rects[ICON].isEmpty()) {
                    final float pi = phase(p, .4f, 1f);
                    drawAt(canvas, n.nodes[ICON], n.left, n.top, pi, AndroidUtilities.lerp(.5f, 1f, pi), n.rects[ICON].centerX(), n.rects[ICON].centerY());
                }

                // the quoted text is the same in both styles: it travels, scales and takes the other style's colour on
                // the way, briefly: the two are spaced a little differently and would read double
                final android.graphics.RectF ro = o.rects[REPLY], rn = n.rects[REPLY];
                if (!ro.isEmpty() && !rn.isEmpty()) {
                    final float x = AndroidUtilities.lerp(o.left + ro.left, n.left + rn.left, px);
                    final float y = AndroidUtilities.lerp(o.top + ro.centerY(), n.top + rn.centerY(), py);
                    final float w = AndroidUtilities.lerp(ro.width(), rn.width(), px);
                    drawScaled(canvas, o.nodes[REPLY], x, y, ro.left, ro.centerY(), w / ro.width(), 1f - phase(p, .44f, .58f));
                    drawScaled(canvas, n.nodes[REPLY], x, y, rn.left, rn.centerY(), w / rn.width(), phase(p, .36f, .5f));
                } else {
                    drawAt(canvas, o.nodes[REPLY], o.left, o.top, 1f - p, 1f, 0, 0);
                    drawAt(canvas, n.nodes[REPLY], n.left, n.top, p, 1f, 0, 0);
                }

                // the sender's avatar and name (Plain only): they leave with the shadow's timing, shrinking a little
                // toward the avatar, and come back the same way, travelling with the text
                drawSenderOut(canvas, o, SENDER, dx, dy, p);
                drawSenderIn(canvas, n, SENDER, dx, dy, p);

                // the curved reply line draws back into the avatar, or grows out of it to the author's name
                drawCurve(canvas, o, o.left + dx * p, o.top + dy * p, 1f - phase(p, 0f, .35f));
                drawCurve(canvas, n, n.left - dx * (1f - p), n.top - dy * (1f - p), phase(p, .65f, 1f));

                // the message text, on a path parallel to the quote
                drawAt(canvas, o.nodes[TEXT], o.left + dx * p, o.top + dy * p, 1f - phase(p, .5f, .9f), 1f, 0, 0);
                drawAt(canvas, n.nodes[TEXT], n.left - dx * (1f - p), n.top - dy * (1f - p), phase(p, .1f, .6f), 1f, 0, 0);

                // the time: inside a bubble at both ends it rides the bubble's corner; on the sender's line it goes with
                // the name; otherwise it leaves early and comes back at its place at the end
                final android.graphics.RectF to0 = o.rects[TIME], tn = n.rects[TIME];
                if (o.bubble && n.bubble && !to0.isEmpty() && !tn.isEmpty()) {
                    final float ox = to0.right - o.rects[BUBBLE].right, oy = to0.bottom - o.rects[BUBBLE].bottom;
                    final float nx = tn.right - n.rects[BUBBLE].right, ny = tn.bottom - n.rects[BUBBLE].bottom;
                    final float right = bubbleNow.right + AndroidUtilities.lerp(ox, nx, p);
                    final float bottom = bubbleNow.bottom + AndroidUtilities.lerp(oy, ny, p);
                    drawAt(canvas, o.nodes[TIME], right - to0.right, bottom - to0.bottom, 1f - p, 1f, 0, 0);
                    drawAt(canvas, n.nodes[TIME], right - tn.right, bottom - tn.bottom, p, 1f, 0, 0);
                } else {
                    if (o.bubble) {
                        drawAt(canvas, o.nodes[TIME], o.left, o.top, 1f - phase(p, 0f, .25f), 1f, 0, 0);
                    } else {
                        drawSenderOut(canvas, o, TIME, dx, dy, p);
                    }
                    if (n.bubble) {
                        drawAt(canvas, n.nodes[TIME], n.left, n.top, phase(p, .75f, 1f), 1f, 0, 0);
                    } else {
                        drawSenderIn(canvas, n, TIME, dx, dy, p);
                    }
                }
            }
        }

        // the name with its shared part (x, w wide) and what follows or precedes it, each at its own alpha
        private void drawName(Canvas canvas, State s, float x, float y, float w, float alpha, float restAlpha) {
            final android.graphics.RectF r = s.rects[NAME];
            final float scale = w / (s.sharedRight - s.sharedLeft), gap = AndroidUtilities.dp(1);
            // the outer edges stay open for glyphs that overhang
            final boolean before = s.sharedLeft - r.left > gap, after = r.right - s.sharedRight > gap;
            final float left = before ? x - gap : 0, right = after ? x + w + gap : getWidth();
            canvas.save();
            canvas.clipRect(left, 0, right, getHeight());
            drawScaled(canvas, s.nodes[NAME], x, y, s.sharedLeft, r.centerY(), scale, alpha);
            canvas.restore();
            if (before || after) {
                canvas.save();
                canvas.clipOutRect(left, 0, right, getHeight());
                drawScaled(canvas, s.nodes[NAME_REST], x, y, s.sharedLeft, r.centerY(), scale, restAlpha);
                canvas.restore();
            }
        }

        private void drawSenderOut(Canvas canvas, State o, int layer, float dx, float dy, float p) {
            final float t = phase(p, 0f, .35f);
            drawAt(canvas, o.nodes[layer], o.left + dx * p, o.top + dy * p, 1f - t, AndroidUtilities.lerp(1f, .92f, t), o.textX, o.textY);
        }

        private void drawSenderIn(Canvas canvas, State n, int layer, float dx, float dy, float p) {
            final float t = phase(p, .65f, 1f);
            drawAt(canvas, n.nodes[layer], n.left - dx * (1f - p), n.top - dy * (1f - p), t, AndroidUtilities.lerp(.92f, 1f, t), n.textX, n.textY);
        }

        private final android.graphics.Path curvePath = new android.graphics.Path(), curvePart = new android.graphics.Path();
        private final android.graphics.PathMeasure curveMeasure = new android.graphics.PathMeasure();
        private android.graphics.Paint curvePaint;

        private void drawCurve(Canvas canvas, State s, float x, float y, float shown) {
            if (shown <= 0f || s.curve.isEmpty()) {
                return;
            }
            if (curvePaint == null) {
                curvePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                curvePaint.setStyle(android.graphics.Paint.Style.STROKE);
                curvePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                curvePaint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                curvePaint.setStrokeWidth(AndroidUtilities.dp(2));
            }
            curvePaint.setColor(Theme.multAlpha(s.curveColor, Math.min(1f, shown * 3f)));
            ChatMessageCell.setCompactCurvePath(curvePath, s.curve.left, s.curve.top, s.curve.right, s.curve.bottom);
            curveMeasure.setPath(curvePath, false);
            curvePart.rewind();
            curveMeasure.getSegment(0, curveMeasure.getLength() * shown, curvePart, true);
            canvas.save();
            canvas.translate(x, y);
            canvas.drawPath(curvePart, curvePaint);
            canvas.restore();
        }

        // around the line the plate keeps the room it has before the author's name, so its bar never crosses the name
        private void insetToPlate(android.graphics.RectF line, State bubble) {
            if (!bubble.rects[NAME].isEmpty()) {
                line.left -= Math.max(0, bubble.rects[NAME].left - bubble.rects[PLATE].left);
            }
        }

        // the compact reply line of a state (author, arrow and text), in preview coordinates
        private void lineRect(android.graphics.RectF out, State s, android.graphics.RectF fallback) {
            out.set(s.rects[NAME]);
            if (!s.rects[ICON].isEmpty()) {
                if (out.isEmpty()) {
                    out.set(s.rects[ICON]);
                } else {
                    out.union(s.rects[ICON]);
                }
            }
            if (!s.rects[REPLY].isEmpty()) {
                if (out.isEmpty()) {
                    out.set(s.rects[REPLY]);
                } else {
                    out.union(s.rects[REPLY]);
                }
            }
            if (out.isEmpty()) {
                out.set(fallback);
                out.inset(fallback.width() / 2f - 1, fallback.height() / 2f - 1);
                return;
            }
            out.offset(s.left, s.top);
        }

        private void lerp(android.graphics.RectF out, android.graphics.RectF a, android.graphics.RectF b, float t) {
            out.set(AndroidUtilities.lerp(a.left, b.left, t), AndroidUtilities.lerp(a.top, b.top, t), AndroidUtilities.lerp(a.right, b.right, t), AndroidUtilities.lerp(a.bottom, b.bottom, t));
        }

        private void drawMapped(Canvas canvas, android.graphics.RenderNode node, android.graphics.RectF src, float alpha) {
            if (alpha <= 0f || src.width() <= 0 || src.height() <= 0 || current.width() <= 0 || current.height() <= 0) {
                return;
            }
            final float sx = current.width() / src.width(), sy = current.height() / src.height();
            node.setPivotX(0);
            node.setPivotY(0);
            node.setScaleX(sx);
            node.setScaleY(sy);
            node.setTranslationX(current.left - src.left * sx);
            node.setTranslationY(current.top - src.top * sy);
            node.setAlpha(alpha);
            canvas.drawRenderNode(node);
        }

        private void drawAt(Canvas canvas, android.graphics.RenderNode node, float x, float y, float alpha, float scale, float pivotX, float pivotY) {
            if (alpha <= 0f) {
                return;
            }
            node.setPivotX(pivotX);
            node.setPivotY(pivotY);
            node.setScaleX(scale);
            node.setScaleY(scale);
            node.setTranslationX(x);
            node.setTranslationY(y);
            node.setAlpha(alpha);
            canvas.drawRenderNode(node);
        }

        // draws a node scaled by `scale` around (srcX, srcY), that point landing on (x, y): the quote's left edge and middle
        private void drawScaled(Canvas canvas, android.graphics.RenderNode node, float x, float y, float srcX, float srcY, float scale, float alpha) {
            if (alpha <= 0f) {
                return;
            }
            node.setPivotX(0);
            node.setPivotY(0);
            node.setScaleX(scale);
            node.setScaleY(scale);
            node.setTranslationX(x - srcX * scale);
            node.setTranslationY(y - srcY * scale);
            node.setAlpha(alpha);
            canvas.drawRenderNode(node);
        }
    }

    public ChatMessageCell[] getCells() {
        return cells;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (cells != null) {
            for (ChatMessageCell cell : cells) {
                if (cell != null) cell.invalidate();
            }
        }
    }

    /** Passive previews are refreshed by their owning screen's wallpaper event. */
    protected boolean isPassiveAppearancePreview() {
        return false;
    }

    private Drawable overrideDrawable;
    public void setOverrideBackground(Drawable drawable) {
        overrideDrawable = drawable;
        if (overrideDrawable != null) {
            overrideDrawable.setCallback(this);
        }
        if (overrideDrawable instanceof ChatBackgroundDrawable) {
            if (isAttachedToWindow()) {
                ((ChatBackgroundDrawable) overrideDrawable).onAttachedToWindow(this);
            }
        }
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (weatherAvatars != null) for (org.telegram.messenger.ImageReceiver avatar : weatherAvatars) avatar.onAttachedToWindow();
        if (overrideDrawable instanceof ChatBackgroundDrawable) {
            ((ChatBackgroundDrawable) overrideDrawable).onAttachedToWindow(this);
        }
    }

    @Override
    protected boolean verifyDrawable(@NonNull Drawable who) {
        return who == overrideDrawable || who == oldBackgroundDrawable || super.verifyDrawable(who);
    }

    public boolean customAnimation;
    private final AnimatedFloat overrideDrawableUpdate = new AnimatedFloat(this, 0, 350, CubicBezierInterpolator.EASE_OUT_QUINT);

    private Drawable getCompactBackground() {
        final int color = Theme.getColor(Theme.key_chat_compact_background);
        if (compactBackground == null || compactBackground.getColor() != color) {
            compactBackground = new ColorDrawable(color);
        }
        return compactBackground;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Drawable newDrawable = overrideDrawable != null ? overrideDrawable : Theme.getCachedWallpaperNonBlocking();
        if (Theme.wallpaperLoadTask != null && !isPassiveAppearancePreview()) {
            invalidate();
        }
        final boolean compact = overrideDrawable == null && SharedConfig.compactMode;
        if (compact) {
            newDrawable = getCompactBackground();
        }
        if (wasCompact != compact) {
            wasCompact = compact;
            compactAnimation = backgroundDrawable != null && !skipCompactAnimation; // [STYLE-PICKER]
            skipCompactAnimation = false;
        }
        if (newDrawable != backgroundDrawable && newDrawable != null) {
            if (Theme.isAnimatingColor() || customAnimation || compactAnimation) {
                oldBackgroundDrawable = backgroundDrawable;
                oldBackgroundGradientDisposable = backgroundGradientDisposable;
            } else if (backgroundGradientDisposable != null) {
                backgroundGradientDisposable.dispose();
                backgroundGradientDisposable = null;
            }
            backgroundDrawable = newDrawable;
            overrideDrawableUpdate.set(0, true);
        }
        final boolean morphing = styleMorph != null && backgroundDrawable != null; // [STYLE-PICKER]
        if (morphing) {
            drawBackgroundLayer(canvas, backgroundDrawable, 255);
            if (oldBackgroundDrawable != null) {
                styleMorph.drawOldBackground(canvas, oldBackgroundDrawable);
            }
        }
        float themeAnimationValue = customAnimation || compactAnimation ? overrideDrawableUpdate.set(1) : parentLayout != null ? parentLayout.getThemeAnimationValue() : 1f;
        for (int a = 0; a < 2 && !morphing; a++) {
            Drawable drawable = a == 0 ? oldBackgroundDrawable : backgroundDrawable;
            if (drawable == null) {
                continue;
            }
            int alpha;
            if (a == 1 && oldBackgroundDrawable != null && (parentLayout != null || customAnimation)) {
                alpha = (int) (255 * themeAnimationValue);
            } else {
                alpha = 255;
            }
            if (alpha <= 0) {
                continue;
            }
            drawBackgroundLayer(canvas, drawable, alpha);
            if (a == 0 && oldBackgroundDrawable != null && themeAnimationValue >= 1.0f) {
                if (oldBackgroundGradientDisposable != null) {
                    oldBackgroundGradientDisposable.dispose();
                    oldBackgroundGradientDisposable = null;
                }
                oldBackgroundDrawable = null;
                compactAnimation = false;
                if (isPassiveAppearancePreview()) {
                    super.invalidate();
                } else {
                    invalidate();
                }
            }
        }
        if (type == TYPE_ORIGRAM_WEATHER) {
            if (org.telegram.ui.Components.OriGramSnowEngine.settingsPreviewActive())
                org.telegram.ui.Components.OriGramSnowEngine.drawSettingsPreviewBackground(canvas, this, Theme.getColor(Theme.key_windowBackgroundGray));
            else org.telegram.ui.Components.OriGramStaticWeatherPreview.drawBackground(canvas, this);
        }
        // An inset wallpaper card already has its own complete rounded edge.
        if (!(getParent() instanceof org.telegram.ui.Components.OriGramPreviewLayout.WallpaperCard)
                && !(getParent() instanceof RecyclerListView && ((RecyclerListView) getParent()).hasSections())) {
            shadowDrawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
            shadowDrawable.draw(canvas);
        }
    }

    private void drawBackgroundLayer(Canvas canvas, Drawable drawable, int alpha) {
        drawable.setAlpha(alpha);
        if (drawable instanceof ColorDrawable || drawable instanceof GradientDrawable || drawable instanceof MotionBackgroundDrawable) {
            drawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
            if (drawable instanceof BackgroundGradientDrawable) {
                final BackgroundGradientDrawable backgroundGradientDrawable = (BackgroundGradientDrawable) drawable;
                backgroundGradientDisposable = backgroundGradientDrawable.drawExactBoundsSize(canvas, this);
            } else {
                drawable.draw(canvas);
            }
        } else if (drawable instanceof BitmapDrawable) {
            BitmapDrawable bitmapDrawable = (BitmapDrawable) drawable;
            bitmapDrawable.setFilterBitmap(true);
            if (bitmapDrawable.getTileModeX() == Shader.TileMode.REPEAT) {
                canvas.save();
                float scale = 2.0f / AndroidUtilities.density;
                canvas.scale(scale, scale);
                drawable.setBounds(0, 0, (int) Math.ceil(getMeasuredWidth() / scale), (int) Math.ceil(getMeasuredHeight() / scale));
            } else {
                int viewHeight = getMeasuredHeight();
                float scaleX = (float) getMeasuredWidth() / (float) drawable.getIntrinsicWidth();
                float scaleY = (float) (viewHeight) / (float) drawable.getIntrinsicHeight();
                float scale = Math.max(scaleX, scaleY);
                int width = (int) Math.ceil(drawable.getIntrinsicWidth() * scale);
                int height = (int) Math.ceil(drawable.getIntrinsicHeight() * scale);
                int x = (getMeasuredWidth() - width) / 2;
                int y = (viewHeight - height) / 2;
                canvas.save();
                canvas.clipRect(0, 0, width, getMeasuredHeight());
                drawable.setBounds(x, y, x + width, y + height);
            }
            drawable.draw(canvas);
            canvas.restore();
        } else {
            StoryEntry.drawBackgroundDrawable(canvas, drawable, getWidth(), getHeight());
        }
    }

    private boolean allowLoadingOnTouch() {
        return type == TYPE_PEER_COLOR || type == 0;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (weatherAvatars != null) for (org.telegram.messenger.ImageReceiver avatar : weatherAvatars) avatar.onDetachedFromWindow();
        if (backgroundGradientDisposable != null) {
            backgroundGradientDisposable.dispose();
            backgroundGradientDisposable = null;
        }
        if (oldBackgroundGradientDisposable != null) {
            oldBackgroundGradientDisposable.dispose();
            oldBackgroundGradientDisposable = null;
        }
        if (overrideDrawable instanceof ChatBackgroundDrawable) {
            ((ChatBackgroundDrawable) overrideDrawable).onDetachedFromWindow(this);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (type == TYPE_REACTIONS_DOUBLE_TAP || allowLoadingOnTouch()) {
            return super.onInterceptTouchEvent(ev);
        }
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (type == TYPE_REACTIONS_DOUBLE_TAP || allowLoadingOnTouch()) {
            return super.dispatchTouchEvent(ev);
        }
        return false;
    }

    @Override
    protected void dispatchSetPressed(boolean pressed) {

    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (type == TYPE_REACTIONS_DOUBLE_TAP || allowLoadingOnTouch()) {
            return super.onTouchEvent(event);
        }
        return false;
    }
}
