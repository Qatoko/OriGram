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
            cells = new ChatMessageCell[unifiedChat ? 6 : 3];
            setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
        }
        if (type == TYPE_ORIGRAM_POSTS) {
            cells = new ChatMessageCell[4];
            setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
            message2 = oriGramPostSample(currentAccount, 101, incomingDate,
                    LocaleController.getString(R.string.OriGramPostSampleOne), 1248, 24, 42, 18, 30, false, false);
            message1 = oriGramPostSample(currentAccount, 102, outgoingDate,
                    LocaleController.getString(R.string.OriGramPostSampleTwo), 368, 0, 12, 0, 0, false, true);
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
            sample.from_id = new TLRPC.TL_peerUser();
            sample.peer_id = new TLRPC.TL_peerUser();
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
            reply.from_id = new TLRPC.TL_peerUser();
            reply.from_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            reply.peer_id = new TLRPC.TL_peerUser();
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
            TLRPC.User self = UserConfig.getInstance(currentAccount).getCurrentUser();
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
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = false;
            message.peer_id = new TLRPC.TL_peerUser();
            message.peer_id.user_id = UserConfig.getInstance(currentAccount).getClientUserId();
            message2 = new MessageObject(currentAccount, message, true, false);
            message2.eventId = 1;
            message2.resetLayout();

            message = new TLRPC.TL_message();
            message.date = outgoingDate;
            message.dialog_id = 1;
            message.flags = 259;
            message.from_id = new TLRPC.TL_peerUser();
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
            message.peer_id = new TLRPC.TL_peerUser();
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
                message.reply_to.reply_to_peer_id = new TLRPC.TL_peerUser();
                message.reply_to.reply_to_peer_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.reply_to.reply_to_peer_id = new TLRPC.TL_peerChannel();
                message.reply_to.reply_to_peer_id.channel_id = -dialogId;
            }
            message.replyMessage = new TLRPC.Message();
            message.replyMessage.media = new TLRPC.TL_messageMediaEmpty();
            if (dialogId == 0) {
                message.replyMessage.from_id = new TLRPC.TL_peerUser();
                message.replyMessage.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
                message.replyMessage.peer_id = new TLRPC.TL_peerUser();
                message.replyMessage.peer_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.replyMessage.from_id = new TLRPC.TL_peerChannel();
                message.replyMessage.from_id.channel_id = -dialogId;
                message.replyMessage.peer_id = new TLRPC.TL_peerChannel();
                message.replyMessage.peer_id.channel_id = -dialogId;
            }
            message.replyMessage.message = LocaleController.getString(isChannel ? R.string.ChannelColorPreviewReply : R.string.UserColorPreviewReply);
            message.media = new TLRPC.TL_messageMediaWebPage();
            message.media.webpage = new TLRPC.TL_webPage();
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
                message.from_id = new TLRPC.TL_peerUser();
                message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            } else {
                message.from_id = new TLRPC.TL_peerChannel();
                message.from_id.channel_id = -dialogId;
            }
            message.id = 1;
            message.out = false;
            if (dialogId == 0) {
                message.peer_id = new TLRPC.TL_peerUser();
                message.peer_id.user_id = 0;
            } else {
                message.peer_id = new TLRPC.TL_peerChannel();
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
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = false;
            message.peer_id = new TLRPC.TL_peerUser();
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
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = 1;
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = true;
            message.peer_id = new TLRPC.TL_peerUser();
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
                ready.from_id = new TLRPC.TL_peerUser();
                ready.peer_id = new TLRPC.TL_peerUser();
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
                ready.reactions = new TLRPC.TL_messageReactions();
                ready.reactions.can_see_list = true;
                ready.reactions.results.add(confettiCount);
                TLRPC.TL_messagePeerReaction myReaction = new TLRPC.TL_messagePeerReaction();
                myReaction.peer_id = new TLRPC.TL_peerUser();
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
                message.message = LocaleController.getString(R.string.OriGramPreviewPunchline);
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
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
            message.id = oriGramAppearance ? 3 : 1;
            if (oriGramAppearance) {
                message.flags |= TLRPC.MESSAGE_FLAG_EDITED;
                message.edit_date = outgoingDate + 60;
            }
            message.media = new TLRPC.TL_messageMediaEmpty();
            message.out = true;
            message.peer_id = new TLRPC.TL_peerUser();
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
                message.fwd_from = new TLRPC.TL_messageFwdHeader();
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
            message.from_id = new TLRPC.TL_peerUser();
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
            message.peer_id = new TLRPC.TL_peerUser();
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
            if (type == TYPE_GROUP_PEER_COLOR) {
                TLRPC.User user = new TLRPC.TL_user();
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
            MessageObject messageObject;
            if (type == TYPE_ORIGRAM_POSTS && a >= 2) {
                messageObject = oriGramPostSample(currentAccount, 103 + a - 2, outgoingDate + (a - 1) * 60,
                        "", a == 2 ? 5821 : 2345, a == 2 ? 137 : 8, 27, 6, 0, true, a == 3);
            } else if (unifiedChat && a >= 3) {
                messageObject = a == 3 ? oriGramMediaSample(currentAccount, 201, outgoingDate + 60, false)
                        : a == 4 ? oriGramMediaSample(currentAccount, 202, outgoingDate + 120, true)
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
        message.from_id = new TLRPC.TL_peerUser();
        message.from_id.user_id = UserConfig.getInstance(account).getClientUserId();
        message.peer_id = new TLRPC.TL_peerUser();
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
        sticker.stickerset = new TLRPC.TL_inputStickerSetEmpty();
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
        TLRPC.TL_message message = new TLRPC.TL_message();
        message.date = date;
        message.dialog_id = 1;
        message.id = id;
        message.flags = 257 | 512;
        message.from_id = new TLRPC.TL_peerUser();
        message.from_id.user_id = spoiler ? UserConfig.getInstance(account).getClientUserId() : 0;
        message.peer_id = new TLRPC.TL_peerUser();
        message.peer_id.user_id = spoiler ? 0 : UserConfig.getInstance(account).getClientUserId();
        message.out = spoiler;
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
        TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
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
        message.reactions = new TLRPC.TL_messageReactions();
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

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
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
            compactAnimation = backgroundDrawable != null;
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
        float themeAnimationValue = customAnimation || compactAnimation ? overrideDrawableUpdate.set(1) : parentLayout != null ? parentLayout.getThemeAnimationValue() : 1f;
        for (int a = 0; a < 2; a++) {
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
        // An inset wallpaper card already has its own complete rounded edge.
        if (!(getParent() instanceof org.telegram.ui.Components.OriGramPreviewLayout.WallpaperCard)
                && !(getParent() instanceof RecyclerListView && ((RecyclerListView) getParent()).hasSections())) {
            shadowDrawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
            shadowDrawable.draw(canvas);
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
