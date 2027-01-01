/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ImageSpan;
import android.util.LongSparseArray;
import android.util.Property;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.MimeTypeMap;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.math.MathUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessageSuggestionParams;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.VideoEditedInfo;
import org.telegram.messenger.utils.EphemeralMessagesHelper;
import org.telegram.messenger.utils.FBool;
import org.telegram.messenger.utils.GradientProtectionDrawable;
import org.telegram.messenger.utils.ViewOutlineProviderImpl;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.SimpleActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.BasePermissionsActivity;
import org.telegram.ui.Business.ChatAttachAlertQuickRepliesLayout;
import org.telegram.ui.Business.QuickRepliesController;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.DownscaleScrollableNoiseSuppressor;
import org.telegram.ui.Components.blur3.capture.IBlur3Capture;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProviderBuilder;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.utils.glass.source.GlassSourceEmpty;
import org.telegram.utils.glass.source.GlassSource;
import org.telegram.utils.glass.GlassCaptureSourceCanvas;
import org.telegram.utils.glass.GlassCaptureSignature;
import org.telegram.utils.glass.fade.GlassFadeBlurredDrawable;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceCrossfade;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.blur3.utils.Blur3Utils;
import org.telegram.ui.Components.chat.layouts.ChatActivityFadeView;
import org.telegram.ui.Components.glass.GlassTabView;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.GradientClip;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MessageSendPreview;
import org.telegram.ui.PassportActivity;
import org.telegram.ui.PaymentFormActivity;
import org.telegram.ui.PhotoPickerActivity;
import org.telegram.ui.PhotoPickerSearchActivity;
import org.telegram.ui.PhotoViewer;
import org.telegram.ui.PremiumPreviewFragment;
import org.telegram.ui.Stars.StarsController;
import org.telegram.ui.Stars.StarsIntroActivity;
import org.telegram.ui.Stars.MessageSuggestionOfferSheet;
import org.telegram.ui.Stories.recorder.HintView2;
import org.telegram.ui.Stories.recorder.StoryEntry;
import org.telegram.ui.WebAppDisclaimerAlert;
import org.telegram.ui.iv.ChatAttachAlertRichLayout;
import org.telegram.ui.web.BotWebViewContainer;
import org.telegram.ui.bots.BotWebViewMenuContainer;
import org.telegram.ui.bots.ChatAttachAlertBotWebViewLayout;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.utils.glass.positions.GlassPositionsArray;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import me.vkryl.android.animator.ListAnimator;
import me.vkryl.android.animator.ReplaceAnimator;
import me.vkryl.core.BitwiseUtils;

public class ChatAttachAlert extends AttachSheetDialog implements NotificationCenter.NotificationCenterDelegate, BottomSheet.BottomSheetDelegateInterface, FactorAnimator.Target {
    @Override protected boolean weatherOverlayActive() {
        return super.weatherOverlayActive() && !oriGramAttachmentMinimized
                && (photoLayout == null || !photoLayout.cameraOpened)
                && (passcodeView == null || passcodeView.getVisibility() != View.VISIBLE);
    }


    public static final int LAYOUT_TYPE_PHOTO = 1;
    public static final int LAYOUT_TYPE_MUSIC = 3;
    public static final int LAYOUT_TYPE_DOCUMENTS = 4;
    public static final int LAYOUT_TYPE_CONTACTS = 5;
    public static final int LAYOUT_TYPE_LOCATION = 6;
    public static final int LAYOUT_TYPE_POLL = 9;
    public static final int LAYOUT_TYPE_REPLIES = 11;
    public static final int LAYOUT_TYPE_TODO = 12;
    public static final int LAYOUT_TYPE_STICKERS = 13;
    public static final int LAYOUT_TYPE_EMOJI = 14;
    public static final int LAYOUT_TYPE_LINK = 15;
    public static final int LAYOUT_TYPE_RICH = 16;
    public static final int LAYOUT_TYPE_MONEY = 17;

    private static final int ANIMATOR_ID_CAPTION_ABOVE = 0;
    private static final int ANIMATOR_ID_CAPTION_VISIBLE = 1;
    private static final int ANIMATOR_ID_ACTIONBAR_VISIBLE = 2;
    private static final int ANIMATOR_ID_CAPTION_NOT_EMPTY = 3;
    private static final int ANIMATOR_ID_TOGGLE_CAPTION_SUPPORTED = 4;
    private static final int ANIMATOR_ID_EPHEMERAL_MESSAGE_VISIBILITY = 5;
    private static final int ANIMATOR_ID_HALF_SHOWN = 6;

    private final BoolAnimator animatorCaptionAbove = new BoolAnimator(ANIMATOR_ID_CAPTION_ABOVE, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L);
    private final BoolAnimator animatorCaptionVisible = new BoolAnimator(ANIMATOR_ID_CAPTION_VISIBLE, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L);
    private final BoolAnimator animatorActionBarVisible = new BoolAnimator(ANIMATOR_ID_ACTIONBAR_VISIBLE, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L);
    private final BoolAnimator animatorCaptionNotEmpty = new BoolAnimator(ANIMATOR_ID_CAPTION_NOT_EMPTY, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L);
    private final BoolAnimator animatorToggleCaptionSupported = new BoolAnimator(ANIMATOR_ID_TOGGLE_CAPTION_SUPPORTED, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L, true);
    private final BoolAnimator animatorEphemeralMessageVisibility = new BoolAnimator(ANIMATOR_ID_EPHEMERAL_MESSAGE_VISIBILITY, this,
        CubicBezierInterpolator.EASE_OUT_QUINT, 320);

    private final ReplaceAnimator<Long> animatorCurrentVisibleLayout = new ReplaceAnimator<>(this::onCurrentLayoutAnimatorChanged,
        CubicBezierInterpolator.EASE_OUT_QUINT, 380L);

    public ChatActivity.ThemeDelegate parentThemeDelegate;

    private final AnimatedTextView captionLimitView;
    private final AnimatedTextView topCaptionLimitView;
    private final ImageView aiButton;
    private final AiButtonDrawable aiButtonIcon;
    private final ImageView topAiButton;
    private final AiButtonDrawable topAiButtonIcon;
    public boolean forUser;
    public boolean isPhotoPicker;
    public boolean isStickerMode;
    public boolean isPollAttach;
    private int pollAllowedLayouts;
    public Utilities.Callback2<String, TLGen_InputDocument> customStickerHandler;
    private int currentLimit;
    private int codepointCount;

    public boolean canOpenPreview = false;
    private boolean isSoundPicker = false;
    public boolean isStoryLocationPicker = false;
    public boolean isBizLocationPicker = false;
    public boolean isAutoThemeLocationPicker;
    public double autoThemePickerLatitude = Double.NaN, autoThemePickerLongitude = Double.NaN;
    public boolean isLocationPicker = false;
    public boolean isStoryAudioPicker = false;
    private ImageUpdater.AvatarFor setAvatarFor;
    public boolean pinnedToTop;

    private PasscodeView passcodeView;
    private ChatAttachRestrictedLayout restrictedLayout;
    public ImageUpdater parentImageUpdater;
    public boolean destroyed;
    public boolean allowEnterCaption;
    private ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate documentsDelegate;
    private ChatAttachAlertAudioLayout.AudioSelectDelegate audioSelectDelegate;
    public long dialogId;
    private boolean overrideBackgroundColor;
    /**
     * The content fading out under the header (and the caption above) and behind the bottom panels. The navigation bar
     * has no fade of its own: without a bottom panel nothing fades at the bottom.
     */
    private GlassFadeBlurredDrawable topFadeDrawable;
    private GlassFadeBlurredDrawable bottomFadeDrawable;
    /**
     * Draws the fades above the layouts and below the panels and the header, inside the sheet's body; never moved,
     * faded or translated as a view: each fade's place and alpha are its drawable's (see applySheetMetrics).
     */
    private View fadeHost;
    private final Rect fadeBounds = new Rect();
    /** The top fades of the layouts with their own panels over the list (LayoutTopFadeView). */
    private final ArrayList<GlassFadeBlurredDrawable> layoutTopFades = new ArrayList<>();

    /** The fades cache the sheet's color: they take it again after it changed. */
    private void updateFadeColors() {
        if (bottomFadeDrawable != null) {
            bottomFadeDrawable.updateColors();
            bottomFadeDrawable.invalidateSelf();
        }
        if (topFadeDrawable != null) {
            topFadeDrawable.updateColors();
            topFadeDrawable.invalidateSelf();
        }
        for (int i = 0; i < layoutTopFades.size(); i++) {
            layoutTopFades.get(i).updateColors();
            layoutTopFades.get(i).invalidateSelf();
        }
    }

    public boolean captionAbove;

    public TLGen_Chat getChat() {
        if (baseFragment instanceof ChatActivity) {
            return ((ChatActivity) baseFragment).getCurrentChat();
        } else {
            return MessagesController.getInstance(currentAccount).getChat(-dialogId);
        }
    }
    public void setCanOpenPreview(boolean canOpenPreview) {
        this.canOpenPreview = canOpenPreview;
        invalidateHeaderSpec();
    }

    public float getClipLayoutBottom() {
        float alphaOffset = (frameLayout2.getMeasuredHeight() - dp(84)) * (1f - frameLayout2.getAlpha());
        return frameLayout2.getMeasuredHeight() - alphaOffset;
    }

    public void showBotLayout(long id, boolean animated) {
        showBotLayout(id, null, false, animated);
    }

    public void showBotLayout(long id, String startCommand, boolean justAdded, boolean animated) {
        if (botAttachLayouts.get(id) == null || !Objects.equals(startCommand, botAttachLayouts.get(id).getStartCommand()) || botAttachLayouts.get(id).needReload()) {
            if (baseFragment instanceof ChatActivity) {
                ChatAttachAlertBotWebViewLayout webViewLayout = new ChatAttachAlertBotWebViewLayout(this, getContext(), resourcesProvider);
                retireBotLayout(botAttachLayouts.get(id));
                botAttachLayouts.put(id, webViewLayout);
                botAttachLayouts.get(id).setDelegate(new BotWebViewContainer.Delegate() {
                    private ValueAnimator botButtonAnimator;

                    @Override
                    public void onWebAppSetupClosingBehavior(boolean needConfirmation) {
                        webViewLayout.setNeedCloseConfirmation(needConfirmation);
                    }

                    @Override
                    public void onWebAppSwipingBehavior(boolean allowSwipes) {
                        webViewLayout.setAllowSwipes(allowSwipes);
                    }

                    @Override
                    public void onCloseRequested(Runnable callback) {
                        if (currentAttachLayout != webViewLayout) {
                            return;
                        }
                        ChatAttachAlert.this.setFocusable(false);

                        dismiss();
                        AndroidUtilities.runOnUIThread(() -> {
                            if (callback != null) {
                                callback.run();
                            }
                        }, 150);
                    }

                    @Override
                    public void onWebAppSetActionBarColor(int colorKey, int color, boolean isOverrideColor) {
                        webViewLayout.setCustomActionBarColorKey(isOverrideColor ? -1 : colorKey);
                        if (currentAttachLayout != webViewLayout && nextAttachLayout != webViewLayout) {
                            // a bot in the background only remembers its color, the shown header is not its
                            webViewLayout.setCustomActionBarBackground(color);
                            webViewLayout.setCustomActionBarColorsOverride(isOverrideColor);
                            return;
                        }
                        int from = iBlur3SourceColor.getColor();
                        int to = color;

                        BotWebViewMenuContainer.ActionBarColorsAnimating actionBarColorsAnimating = new BotWebViewMenuContainer.ActionBarColorsAnimating();
                        actionBarColorsAnimating.setFrom(overrideBackgroundColor ? from : 0, resourcesProvider);
                        overrideBackgroundColor = isOverrideColor;
                       // actionBarIsLight = ColorUtils.calculateLuminance(color) < 0.5f;
                        actionBarColorsAnimating.setTo(overrideBackgroundColor ? to : 0, resourcesProvider);

                        ValueAnimator animator = ValueAnimator.ofFloat(0, 1).setDuration(200);
                        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                        animator.addUpdateListener(animation -> {
                            final float progress = (float) animation.getAnimatedValue();
                            final int bgColor = ColorUtils.blendARGB(from, to, progress);
                            if (currentAttachLayout != webViewLayout && nextAttachLayout != webViewLayout) {
                                // the bot was left meanwhile: its color stays with it, the shown header keeps its own
                                webViewLayout.setCustomActionBarBackground(to);
                                webViewLayout.setCustomActionBarColorsOverride(isOverrideColor);
                                animation.cancel();
                                return;
                            }

                            overridenWebviewBackgroundColor = bgColor;
                            hasOverridenWebviewBackgroundColor = true;
                            if (actionBar != null) {
                                actionBar.updateColors();
                                actionBar.invalidate();
                            }

                            iBlur3SourceColor.setColor(bgColor);
                            updateFadeColors();
                            if (fadeHost != null) {
                                fadeHost.invalidate();
                            }
                            webViewLayout.setCustomActionBarBackground(bgColor);
                            webViewLayout.setCustomActionBarColorsOverride(overrideBackgroundColor);
                            currentAttachLayout.invalidate();
                            sizeNotifierFrameLayout.invalidate();
                            actionBarColorsAnimating.updateActionBar(actionBar, progress);
                            if (simpleActionBar != null) {
                                final int textColor = actionBarColorsAnimating.getColor(Theme.key_windowBackgroundWhiteBlackText);
                                simpleActionBar.setTitleColor(textColor);
                                simpleActionBar.setItemsColor(textColor, false);
                                simpleActionBar.setItemsBackgroundColor(actionBarColorsAnimating.getColor(Theme.key_actionBarWhiteSelector), false);
                                simpleActionBar.updateButtonsGlassColors();
                            }
                        });
                        animator.start();
                    }

                    @Override
                    public void onWebAppSetBackgroundColor(int color) {
                        webViewLayout.setCustomBackground(color);
                    }

                    @Override
                    public void onWebAppOpenInvoice(TLGen_InputInvoice inputInvoice, String slug, TLObject response) {
                        BaseFragment parentFragment = baseFragment;
                        PaymentFormActivity paymentFormActivity = null;
                        if (response instanceof TLGen_payments_PaymentForm_paymentFormStars) {
                            final AlertDialog progressDialog = new AlertDialog(getContext(), AlertDialog.ALERT_TYPE_SPINNER);
                            progressDialog.showDelayed(150);
                            StarsController.getInstance(currentAccount).openPaymentForm(null, inputInvoice, (TLGen_payments_PaymentForm_paymentFormStars) response, () -> {
                                progressDialog.dismiss();
                            }, status -> {
                                webViewLayout.getWebViewContainer().onInvoiceStatusUpdate(slug, status);
                            });
                            AndroidUtilities.hideKeyboard(webViewLayout);
                            return;
                        } else if (response instanceof TLGen_payments_PaymentForm) {
                            TLGen_payments_PaymentForm form = (TLGen_payments_PaymentForm) response;
                            MessagesController.getInstance(currentAccount).putUsers(form.users, false);
                            paymentFormActivity = new PaymentFormActivity(form, slug, parentFragment);
                        } else if (response instanceof TLGen_payments_PaymentReceipt) {
                            paymentFormActivity = new PaymentFormActivity((TLGen_payments_PaymentReceipt) response);
                        }

                        if (paymentFormActivity != null) {
                            webViewLayout.scrollToTop();

                            AndroidUtilities.hideKeyboard(webViewLayout);
                            OverlayActionBarLayoutDialog overlayActionBarLayoutDialog = new OverlayActionBarLayoutDialog(parentFragment.getParentActivity(), resourcesProvider);
                            overlayActionBarLayoutDialog.show();
                            paymentFormActivity.setPaymentFormCallback(status -> {
                                if (status != PaymentFormActivity.InvoiceStatus.PENDING) {
                                    overlayActionBarLayoutDialog.dismiss();
                                }

                                webViewLayout.getWebViewContainer().onInvoiceStatusUpdate(slug, status.name().toLowerCase(Locale.ROOT));
                            });
                            paymentFormActivity.setResourcesProvider(resourcesProvider);
                            overlayActionBarLayoutDialog.addFragment(paymentFormActivity);
                        }
                    }

                    @Override
                    public void onWebAppExpand() {
                        if (currentAttachLayout != webViewLayout) {
                            return;
                        }

                        if (webViewLayout.canExpandByRequest()) {
                            webViewLayout.scrollToTop();
                        }
                    }

                    @Override
                    public void onWebAppSwitchInlineQuery(TLGen_User botUser, String query, List<String> chatTypes) {
                        if (chatTypes.isEmpty()) {
                            if (baseFragment instanceof ChatActivity) {
                                ((ChatActivity) baseFragment).getChatActivityEnterView().setFieldText("@" + UserObject.getPublicUsername(botUser) + " " + query);
                            }
                            dismiss(true);
                        } else {
                            Bundle args = new Bundle();
                            args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_START_ATTACH_BOT);
                            args.putBoolean("onlySelect", true);

                            args.putBoolean("allowGroups", chatTypes.contains("groups"));
                            args.putBoolean("allowLegacyGroups", chatTypes.contains("groups"));
                            args.putBoolean("allowMegagroups", chatTypes.contains("groups"));
                            args.putBoolean("allowUsers", chatTypes.contains("users"));
                            args.putBoolean("allowChannels", chatTypes.contains("channels"));
                            args.putBoolean("allowBots", chatTypes.contains("bots"));

                            DialogsActivity dialogsActivity = new DialogsActivity(args);
                            OverlayActionBarLayoutDialog overlayActionBarLayoutDialog = new OverlayActionBarLayoutDialog(getContext(), resourcesProvider);
                            dialogsActivity.setDelegate((fragment, dids, message1, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
                                long did = dids.get(0).dialogId;

                                Bundle args1 = new Bundle();
                                args1.putBoolean("scrollToTopOnResume", true);
                                if (DialogObject.isEncryptedDialog(did)) {
                                    args1.putInt("enc_id", DialogObject.getEncryptedChatId(did));
                                } else if (DialogObject.isUserDialog(did)) {
                                    args1.putLong("user_id", did);
                                } else {
                                    args1.putLong("chat_id", -did);
                                }
                                args1.putString("start_text", "@" + UserObject.getPublicUsername(botUser) + " " + query);

                                BaseFragment lastFragment = baseFragment;
                                if (MessagesController.getInstance(currentAccount).checkCanOpenChat(args1, lastFragment)) {
                                    overlayActionBarLayoutDialog.dismiss();
                                    dismiss(true);

                                    lastFragment.presentFragment(new INavigationLayout.NavigationParams(new ChatActivity(args1)).setRemoveLast(true));
                                }
                                return true;
                            });
                            overlayActionBarLayoutDialog.show();
                            overlayActionBarLayoutDialog.addFragment(dialogsActivity);
                        }
                    }

                    @Override
                    public void onSetupSecondaryButton(boolean isVisible, boolean isActive, String text, long emojiId, int color, int textColor, boolean isProgressVisible, boolean hasShineEffect, String position) {

                    }

                    @Override
                    public void onSetupMainButton(boolean isVisible, boolean isActive, String text, long emojiId, int color, int textColor, boolean isProgressVisible, boolean hasShineEffect) {
                        if (currentAttachLayout != webViewLayout || !webViewLayout.isBotButtonAvailable() && startCommand == null) {
                            return;
                        }
                        botMainButtonTextView.setClickable(isActive);
                        SpannableStringBuilder ssb = new SpannableStringBuilder();
                        if (emojiId != 0) {
                            ssb.append("* ");
                            ssb.append(text);
                            ssb.setSpan(new AnimatedEmojiSpan(emojiId, 1.4f, botMainButtonTextView.getPaint().getFontMetricsInt()), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                            botMainButtonTextView.setText(ssb);
                        } else {
                            botMainButtonTextView.setText(text);
                        }
                        botMainButtonTextView.setTextColor(textColor);
                        botMainButtonTextView.setEmojiColor(textColor);
                        botMainButtonTextView.setBackground(BotWebViewContainer.getMainButtonRippleDrawable(color));
                        if (botButtonWasVisible != isVisible) {
                            botButtonWasVisible = isVisible;

                            if (botButtonAnimator != null) {
                                botButtonAnimator.cancel();
                            }
                            botButtonAnimator = ValueAnimator.ofFloat(isVisible ? 0 : 1, isVisible ? 1 : 0).setDuration(250);
                            botButtonAnimator.addUpdateListener(animation -> {
                                float value = (float) animation.getAnimatedValue();
                                buttonsRecyclerViewWrapper.setAlpha(1f - value);
                                botMainButtonTextView.setAlpha(value);
                                botMainButtonOffsetY = value * dp(36);
                                buttonsRecyclerViewWrapper.setTranslationY(botMainButtonOffsetY);
                            });
                            botButtonAnimator.addListener(new AnimatorListenerAdapter() {
                                @Override
                                public void onAnimationStart(Animator animation) {
                                    if (isVisible) {
                                        botMainButtonTextView.setAlpha(0f);
                                        botMainButtonTextView.setVisibility(View.VISIBLE);

                                        int offsetY = dp(36);
                                        for (int i = 0; i < botAttachLayouts.size(); i++) {
                                            botAttachLayouts.valueAt(i).setMeasureOffsetY(offsetY);
                                        }
                                    } else {
                                        buttonsRecyclerViewWrapper.setAlpha(0f);
                                        buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
                                    }
                                }

                                @Override
                                public void onAnimationEnd(Animator animation) {
                                    if (!isVisible) {
                                        botMainButtonTextView.setVisibility(View.GONE);
                                    } else {
                                        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
                                    }

                                    int offsetY = isVisible ? dp(36) : 0;
                                    for (int i = 0; i < botAttachLayouts.size(); i++) {
                                        botAttachLayouts.valueAt(i).setMeasureOffsetY(offsetY);
                                    }

                                    if (botButtonAnimator == animation) {
                                        botButtonAnimator = null;
                                    }
                                }
                            });
                            botButtonAnimator.start();
                        }
                        botProgressView.setProgressColor(textColor);
                        if (botButtonProgressWasVisible != isProgressVisible) {
                            botProgressView.animate().cancel();
                            if (isProgressVisible) {
                                botProgressView.setAlpha(0f);
                                botProgressView.setVisibility(View.VISIBLE);
                            }
                            botProgressView.animate().alpha(isProgressVisible ? 1f : 0f)
                                    .scaleX(isProgressVisible ? 1f : 0.1f)
                                    .scaleY(isProgressVisible ? 1f : 0.1f)
                                    .setDuration(250)
                                    .setListener(new AnimatorListenerAdapter() {
                                        @Override
                                        public void onAnimationEnd(Animator animation) {
                                            botButtonProgressWasVisible = isProgressVisible;
                                            if (!isProgressVisible) {
                                                botProgressView.setVisibility(View.GONE);
                                            }
                                        }
                                    }).start();
                        }
                    }

                    @Override
                    public void onSetBackButtonVisible(boolean visible) {
                        AndroidUtilities.updateImageViewImageAnimated(actionBar.getBackButton(), visible ? R.drawable.ic_ab_back : R.drawable.ic_close_white);
                        // the glass header shows it through the bot's spec (written only while the bot owns the header)
                        webViewLayout.setHeaderBackIcon(visible ? 0 : R.drawable.ic_close_white);
                    }

                    @Override
                    public void onSetSettingsButtonVisible(boolean visible) {
                        if (webViewLayout.settingsItem != null) {
                            webViewLayout.settingsItem.setVisibility(visible ? View.VISIBLE : View.GONE);
                        }
                    }

                    @Override
                    public boolean isClipboardAvailable() {
                        return MediaDataController.getInstance(currentAccount).botInAttachMenu(id) || MessagesController.getInstance(currentAccount).whitelistedBots.contains(id);
                    }
                });
                MessageObject replyingObject = ((ChatActivity) baseFragment).getChatActivityEnterView().getReplyingMessageObject();
                botAttachLayouts.get(id).requestWebView(currentAccount, ((ChatActivity) baseFragment).getDialogId(), id, false, replyingObject != null ? replyingObject.messageOwner.id : 0, startCommand, ((ChatActivity) baseFragment).getSendMonoForumPeerId());
            }
        }
        if (botAttachLayouts.get(id) != null) {
            botAttachLayouts.get(id).disallowSwipeOffsetAnimation();
            showLayout(botAttachLayouts.get(id), -id, animated);

            if (justAdded) {
                botAttachLayouts.get(id).showJustAddedBulletin();
            }
        }
    }

    public boolean checkCaption(CharSequence text) {
        if (baseFragment instanceof ChatActivity) {
            long dialogId = ((ChatActivity) baseFragment).getDialogId();
            return ChatActivityEnterView.checkPremiumAnimatedEmoji(currentAccount, dialogId, baseFragment, sizeNotifierFrameLayout, text);
        } else {
            return false;
        }
    }

    public void avatarFor(ImageUpdater.AvatarFor avatarFor) {
        setAvatarFor = avatarFor;
    }

    public ImageUpdater.AvatarFor getAvatarFor() {
        return setAvatarFor;
    }

    public void setImageUpdater(ImageUpdater imageUpdater) {
        parentImageUpdater = imageUpdater;
    }

    public void setupPhotoPicker(String title) {
        avatarPicker = 1;
        isPhotoPicker = true;
        avatarSearch = false;
        typeButtonsAvailable = false;
        videosEnabled = false;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
        selectedTextView.setText(title);
        if (photoLayout != null) {
            photoLayout.updateAvatarPicker();
        }
    }

    public void presentFragment(PhotoPickerActivity fragment) {
        if (baseFragment != null) {
            baseFragment.presentFragment(fragment);
        } else {
            BaseFragment lastFragment = LaunchActivity.getLastFragment();
            if (lastFragment != null) {
                lastFragment.presentFragment(fragment);
            }
        }
    }

    public void setDialogId(long dialogId) {
        this.dialogId = dialogId;
    }

    public long getDialogId() {
        if (articlePicker) return 0;
        if (baseFragment instanceof ChatActivity) {
            return ((ChatActivity) baseFragment).getDialogId();
        }
        return dialogId;
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_CAPTION_ABOVE) {
            checkUi_writeButtonContainerY();
        } else if (id == ANIMATOR_ID_CAPTION_NOT_EMPTY) {
            checkUi_moveCaptionButtonVisibility();
        } else if (id == ANIMATOR_ID_TOGGLE_CAPTION_SUPPORTED) {
            checkUi_moveCaptionButtonVisibility();
        } else if (id == ANIMATOR_ID_EPHEMERAL_MESSAGE_VISIBILITY) {
            checkUi_moveCaptionButtonVisibility();
            if (writeButton != null) {
                writeButton.setEphemeralFactor(factor);
                writeButton.setSameWidthFactor(factor);
            }
        } else if (id == ANIMATOR_ID_HALF_SHOWN) {
            onHalfShownChanged(factor);
        }
    }

    @Override
    public void onFactorChangeFinished(int id, float finalFactor, FactorAnimator callee) {
        if (id == ANIMATOR_ID_HALF_SHOWN) {
            onHalfShownFinished(finalFactor);
        }
    }

    public void checkUi_moveCaptionButtonVisibility() {
        final float factor1 = animatorCaptionNotEmpty.getFloatValue();
        final float factor2 = animatorToggleCaptionSupported.getFloatValue();
        final float factor3 = FBool.not(animatorEphemeralMessageVisibility.getFloatValue());
        final float factor4 = restrictEphemeralMessageTypes ? 0 : 1;
        final float factor = factor1 * factor2 * factor3 * factor4;

        FragmentFloatingButton.setAnimatedVisibility(moveCaptionButton, factor);
    }

    public interface ChatAttachViewDelegate {
        default boolean selectItemOnClicking() {
            return false;
        }

        void didPressedButton(int button, boolean arg, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia, boolean forceDocument, long payStars);

        default void onCameraOpened() {
        }

        default View getRevealView() {
            return null;
        }

        default void didSelectBot(TLGen_User user) {

        }

        default boolean needEnterComment() {
            return false;
        }

        default void doOnIdle(Runnable runnable) {
            runnable.run();
        }

        default void openAvatarsSearch() {

        }

        default void onWallpaperSelected(Object object) {

        }

        default void sendAudio(ArrayList<MessageObject> audios, CharSequence caption, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia, long payStars) {

        }
    }

    public float translationProgress = 0;
    public final Property<AttachAlertLayout, Float> ATTACH_ALERT_LAYOUT_TRANSLATION = new AnimationProperties.FloatProperty<AttachAlertLayout>("translation") {
        @Override
        public void setValue(AttachAlertLayout object, float value) {
            translationProgress = value;
            if (nextAttachLayout == null) {
                return;
            }
            if (nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview || currentAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview) {
                int width = Math.max(nextAttachLayout.getWidth(), currentAttachLayout.getWidth());
                if (nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview) {
                    currentAttachLayout.setTranslationX(value * -width);
                    nextAttachLayout.setTranslationX((1f - value) * width);
                } else {
                    currentAttachLayout.setTranslationX(value * width);
                    nextAttachLayout.setTranslationX(-width * (1f - value));
                }
            } else {
                // one sheet, one background: the layouts cross-fade over it whatever their order, nothing vanishes at once;
                // their place follows the sheet's edge (see applySheetMetrics)
                nextAttachLayout.setAlpha(value);
                currentAttachLayout.setAlpha(1f - value);
                nextAttachLayout.onHideShowProgress(value);
                currentAttachLayout.onHideShowProgress(1.0f - Math.min(1.0f, value / 0.7f));
                if (sheetMetrics.switching) {
                    sheetMetrics.switchFade = value;
                    sheetMetrics.switchDip = value;
                }
            }
            containerView.invalidate();
        }

        @Override
        public Float get(AttachAlertLayout object) {
            return translationProgress;
        }
    };

    public void updateDoneItemEnabled() {
        invalidateHeaderSpec();
    }

    /**
     * What a layout shows in the sheet's one header, in the pinned state and in the half state. Made anew by the layout
     * when its state changes (see invalidateHeaderSpec); the header is written only from it (see applyHeaderSpec).
     */
    public static final class HeaderSpec {
        /** The pinned state's title; a tap on it opens the layout's title menu when titleClick is set (the albums). */
        public CharSequence title;
        public Runnable titleClick;
        /** The half state's title (shown in a band above the content), null for none: "N selected", a picker's title. */
        public CharSequence halfTitle;
        public Runnable halfTitleClick;
        /** The half title's arrow while it can be tapped: a plain title with a chevron (SimpleActionBar.TITLE_ARROW_*). */
        public int halfTitleArrow;
        /** The back button's icon, 0 for the back arrow. */
        public int backIcon;
        /** The gallery's pill buttons, the pickers' search and options. */
        public boolean more, motion, search, options, camera;
        /** A done button ("Create" of the poll), shown in both states; doneEnabled: it can be done. */
        public boolean done, doneEnabled;
        public CharSequence doneText;
    }

    /** A list-backed attachment whose header can temporarily own the sheet height. */
    public interface SharedListHeight {
        boolean isHeightLocked();
        boolean hasManualHeight();
        void toggleHeightMode();
        void beginHeaderResize(float top);
        void resizeHeader(float top);
        void finishHeaderResize();
    }

    private boolean isSharedListAttachment(View layout) {
        return layout instanceof ChatAttachAlertRichLayout && isOriGramChatAttachment()
                || layout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) layout).usesOriGramDocumentSheet()
                || layout instanceof ChatAttachAlertContactsLayout
                || layout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) layout).usesOriGramAudioSheet()
                || layout instanceof ChatAttachAlertPollLayout
                && ((ChatAttachAlertPollLayout) layout).usesOriGramPollSheet();
    }

    public static class AttachAlertLayout extends FrameLayout {

        /** The pinned state's title and back icon of the default header spec. */
        private CharSequence headerTitle;
        private int headerBackIcon;

        protected final void setHeaderTitle(CharSequence title) {
            headerTitle = title;
            parentAlert.invalidateHeaderSpec();
        }

        protected final CharSequence getHeaderTitle() {
            return headerTitle;
        }

        protected final void setHeaderBackIcon(int icon) {
            headerBackIcon = icon;
            parentAlert.invalidateHeaderSpec();
        }

        /** What this layout shows in the header now; by default its title, back icon and done button. */
        @NonNull
        public HeaderSpec getHeaderSpec() {
            final HeaderSpec spec = new HeaderSpec();
            spec.title = headerTitle;
            spec.backIcon = headerBackIcon;
            spec.done = hasDoneItem();
            spec.doneEnabled = isDoneItemEnabled();
            return spec;
        }

        protected final Theme.ResourcesProvider resourcesProvider;
        protected ChatAttachAlert parentAlert;

        /** The list under the sheet's glass, see {@link #setBlur3Capture}. */
        private RecyclerListView captureList;
        protected int listPaddingBottom;
        /** The keyboard's room in listPaddingBottom, as it was measured (see getListKeyboardRoom). */
        protected int listKeyboardRoom;
        protected boolean occupyNavigationBar;
        protected boolean occupyStatusBar;

        public AttachAlertLayout(ChatAttachAlert alert, Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;
            parentAlert = alert;
        }

        public boolean onSheetKeyDown(int keyCode, KeyEvent event) {
            return false;
        }

        public boolean onDismiss() {
            return false;
        }

        public boolean shouldRestoreKeyboardOnDismiss() {
            return true;
        }

        public boolean onCustomMeasure(View view, int width, int height) {
            return false;
        }

        public boolean onCustomLayout(View view, int left, int top, int right, int bottom) {
            return false;
        }

        public boolean isDoneItemEnabled() {
            return false;
        }

        /** The header has a done button (the poll's "Create"), enabled by {@link #isDoneItemEnabled}. */
        public boolean hasDoneItem() {
            return false;
        }

        /** The glass header; false keeps the old one (the wallet, the rich editor), switched while the header is hidden. */
        public boolean usesSimpleHeader() {
            return true;
        }

        public boolean onContainerViewTouchEvent(MotionEvent event) {
            return false;
        }

        public void onPreMeasure(int availableWidth, int availableHeight) {

        }

        public void onMenuItemClick(int id) {

        }

        public boolean hasCustomBackground() {
            return false;
        }

        public int getCustomBackground() {
            return 0;
        }

        public boolean hasCustomActionBarBackground() {
            return false;
        }

        public int getCustomActionBarBackground() {
            return 0;
        }


        public void onButtonsTranslationYUpdated() {

        }

        public boolean canScheduleMessages() {
            return true;
        }

        public void checkColors() {

        }

        public ArrayList<ThemeDescription> getThemeDescriptions() {
            return null;
        }

        public void onPause() {

        }

        public void onResume() {

        }

        public boolean onDismissWithTouchOutside() {
            return true;
        }

        public boolean canDismissWithTouchOutside() {
            return true;
        }

        public boolean canDismissWithSwipe() {
            return false;
        }

        public void onDismissWithButtonClick(int item) {

        }

        /** The sheet moved (its translation, the keyboard's shift of its bottom panels): what follows them updates. */
        public void onContainerTranslationUpdated() {

        }

        public void onHideShowProgress(float progress) {

        }

        public void onOpenAnimationEnd() {

        }

        public void onInit(boolean hasVideo, boolean hasPhoto, boolean hasDocuments) {

        }

        public int getSelectedItemsCount() {
            return 0;
        }

        public void onSelectedItemsCountChanged(int count) {

        }

        public void applyCaption(CharSequence text) {

        }

        public void onDestroy() {

        }

        public void onHide() {

        }

        /**
         * The header shows this layout's spec (true) or another's (false): a layout that adds its own items to the
         * header's menu shows them only while it owns the header (the owner changes once the header is hidden).
         */
        protected void onHeaderOwned(boolean owned) {
        }

        public void onHidden() {

        }

        public int getCurrentItemTop() {
            return 0;
        }

        public int getFirstOffset() {
            return 0;
        }

        /**
         * How much farther than the sheet's own header offset (see {@link ChatAttachAlert#getSheetHeaderOffset}) the
         * sheet's top goes up to meet the header as it reaches it.
         */
        public int getSheetTopMoveDelta() {
            return dp(4);
        }

        public int getButtonsHideOffset() {
            return dp(needsActionBar() != 0 ? 12 : 17);
        }

        public int getListTopPadding() {
            return 0;
        }

        public int needsActionBar() {
            return 0;
        }

        public boolean sendSelectedItems(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
            return false;
        }

        public void onShow(AttachAlertLayout previousLayout) {

        }

        public void onShown() {

        }

        public void scrollToTop() {

        }

        /** Pure query: Back is owned by a local page, search, or discard prompt,
         * rather than by the sheet. Never open dialogs or change state here. */
        public boolean hasLocalBackAction() {
            return false;
        }

        public boolean onBackPressed() {
            return false;
        }

        public int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }

        /**
         * The sheet's geometry changed (see {@link AttachSheetMetrics}), once per change, while this layout is shown or
         * being switched to. What the layout places from the sheet follows it here, never by its own computation.
         */
        public void onSheetMetricsChanged(@NonNull AttachSheetMetrics metrics) {

        }

        public boolean shouldHideBottomButtons() {
            return true;
        }

        /** The layout has an emoji panel of its own (the poll's) instead of the caption's. */
        public boolean hasOwnEmojiPanel() {
            return false;
        }

        /** That panel's view once created; the sheet measures it and lays it out at its bottom. */
        @Nullable
        public View getOwnEmojiPanelView() {
            return null;
        }

        /** That panel is shown: the sheet does not animate its height with the keyboard meanwhile. */
        public boolean isOwnEmojiPanelVisible() {
            return false;
        }

        /** The height that panel takes at the bottom of the sheet. */
        public int getOwnEmojiPadding() {
            return 0;
        }

        /** Room kept under the content for that panel's search over the keyboard. */
        public int getOwnEmojiSearchPadding() {
            return 0;
        }

        /** Closes that panel unless it is being opened, shown or closed; called on every measure of the sheet. */
        public void hideOwnEmojiPanelIfIdle() {

        }

        public boolean disableTopFade() {
            return false;
        }

        public boolean disableBottomFade() {
            return false;
        }

        /** The keyboard covers the layout's bottom; the lists keep room under their content for it (the default). */
        public static final int IME_OVERLAY = 0;
        /**
         * The layout is measured above the keyboard's target as soon as it is known; what sits at its bottom follows the
         * keyboard through {@link #onKeyboardTransition} (editors whose layout depends on the keyboard).
         */
        public static final int IME_RESIZE = 1;
        /** The layout is measured above the keyboard once it stopped moving (a web view: its viewport changes once). */
        public static final int IME_RESIZE_ON_SETTLE = 2;

        public int getImeMode() {
            return IME_OVERLAY;
        }

        /**
         * Below API 30 a hide of the keyboard may be predicted for this layout (it moves before the keyboard's inset
         * comes); a resized layout opts in only if it moves its content itself from the predicted start.
         */
        public boolean allowsImePrediction() {
            return getImeMode() == IME_OVERLAY;
        }

        /** The keyboard's state starts over (a dismissed or reused sheet): a move of the layout's own stops at its end. */
        public void onKeyboardReset() {
        }

        /** The window's size changed (a rotation, a fold): what the layout kept of the old geometry is forgotten. */
        public void onSheetWindowSizeChanged() {
        }

        /** The keyboard starts to move towards {@code visible}; the layout is already laid out for that target. */
        public void onKeyboardTransitionStart(boolean visible) {
        }

        /**
         * A frame of the keyboard's move: {@code visibility} from 0 (hidden) to 1 (at its height), {@code lag} how far
         * (px) it still is below its target (negative while it goes down).
         */
        public void onKeyboardTransition(float visibility, float lag) {
        }

        /** The keyboard stopped moving. */
        public void onKeyboardTransitionEnd() {
        }

        /** The tabs ride over the keyboard; false keeps them behind it (a search, a form: the keyboard is for them). */
        public boolean tabsFollowKeyboard() {
            return true;
        }

        /** The list a rising keyboard scrolls to pin the sheet (see ChatAttachAlert#updateKeyboardPin); null: none. */
        @Nullable
        public RecyclerView getKeyboardList() {
            return captureList;
        }

        /** Hides the layout's own emoji panel if it is shown (a drag down with the keyboard up); true if it was. */
        public boolean hideOwnEmojiPanel() {
            return false;
        }

        private final ArrayList<View> captureViews = new ArrayList<>();
        private final ArrayList<View> captureAncestors = new ArrayList<>();
        private final RectF captureBounds = new RectF();
        /** The view {@link #captureView} draws now (by its rows or by its display list) and the next ancestor to apply. */
        private View captureTarget;
        private boolean captureTargetRows;
        private int captureAncestorIndex;
        // made once: a capture runs on every frame of a move
        private final Blur3Utils.LocalCapture captureStep = this::captureStep;
        private final Blur3Utils.LocalCapture captureRows = this::captureRows;
        final Blur3Utils.LocalCapture contentCapture = this::captureContent;

        /**
         * Draws what of this layout is under the sheet's glass, in this layout's coordinates ({@code position} is the
         * captured area there); the sheet applies the layout's own position, transform and alpha and draws its
         * background under it. By default the views of {@link #collectCaptureViews} in that order.
         * Never a view with a glass of this sheet inside (a search field, a fast scroll): its glass would be drawn from a
         * capture that holds it.
         */
        protected void captureContent(@NonNull Canvas canvas, @NonNull RectF position) {
            captureViews.clear();
            collectCaptureViews(captureViews);
            for (int a = 0, N = captureViews.size(); a < N; a++) {
                captureView(canvas, position, captureViews.get(a));
            }
            captureViews.clear();
        }

        /**
         * The views the capture draws, back to front; the sheet watches their place, transform, alpha and visibility
         * and captures again on a change (their content: the scroll hooks and {@link #invalidateGlass}). By default the
         * list of {@link #setBlur3Capture}.
         */
        protected void collectCaptureViews(ArrayList<View> out) {
            if (captureList != null) {
                out.add(captureList);
            }
        }

        /**
         * Values this layout draws into the capture by hand (a direct draw's edge, a stand-in's state), written after
         * its views: a change captures again in that frame, as a move of a view does.
         */
        protected void writeCaptureSignature(GlassCaptureSignature out) {
        }

        /**
         * Draws one view inside this layout with its real place, transform and alpha (and those of the views between
         * it and this layout). The view is recorded as it is drawn on the screen (its display list), so its later
         * redraws show in the capture without capturing again.
         */
        protected final void captureView(Canvas canvas, RectF position, @Nullable View view) {
            captureView(canvas, position, view, false);
        }

        /**
         * Draws a list that redraws itself while it rests (a live camera cell) by its rows that meet
         * {@code position}, not by its display list: the screen and the capture would both hold the list's node, and a
         * node held twice in a frame redraws every glass over it whole on each redraw of anything in it. A row's own
         * redraw reaches only the glass over that row. Of what the list draws besides its rows only its IBlur3Capture
         * decorations are in it.
         */
        protected final void captureListRows(Canvas canvas, RectF position, @Nullable RecyclerListView list) {
            captureView(canvas, position, list, true);
        }

        private void captureView(Canvas canvas, RectF position, @Nullable View view, boolean rows) {
            if (view == null || view.getVisibility() != VISIBLE || view.getAlpha() <= 0f) {
                return;
            }
            captureAncestors.clear();
            ViewParent parent = view.getParent();
            while (parent instanceof View && parent != this) {
                captureAncestors.add((View) parent);
                parent = parent.getParent();
            }
            if (parent != this) {
                captureAncestors.clear();
                return;
            }
            if (BuildVars.DEBUG_PRIVATE_VERSION && parentAlert.glassEngine.hasDrawableInside(view)) {
                // drawn from a capture that holds it: a RenderNode cycle, a RenderThread overflow without a Java trace
                throw new IllegalStateException("a glass of the sheet inside a captured view: " + view);
            }
            captureTarget = view;
            captureTargetRows = rows;
            captureAncestorIndex = captureAncestors.size() - 1;
            try {
                captureStep(canvas, position);
            } finally {
                captureTarget = null;
                captureAncestors.clear();
            }
        }

        /** {@code canvas} in the coordinates of the ancestor after {@link #captureAncestorIndex} (this layout past the last). */
        private void captureStep(@NonNull Canvas canvas, @NonNull RectF position) {
            if (captureAncestorIndex >= 0) {
                final View next = captureAncestors.get(captureAncestorIndex--);
                Blur3Utils.captureTransformed(canvas, position, next, captureStep);
                return;
            }
            final View view = captureTarget;
            captureBounds.set(0, 0, view.getWidth(), view.getHeight());
            final Matrix matrix = view.getMatrix();
            if (!matrix.isIdentity()) {
                matrix.mapRect(captureBounds);
            }
            captureBounds.offset(view.getLeft(), view.getTop());
            if (!RectF.intersects(captureBounds, position)) {
                return;
            }
            if (captureTargetRows) {
                Blur3Utils.captureTransformed(canvas, position, view, captureRows);
                return;
            }
            // the view's own display list, as the screen draws it: it carries the view's place, transform and alpha,
            // and of a list also what the list draws besides its rows (section backgrounds, decorations, edge effects)
            drawChild(canvas, view, getDrawingTime());
        }

        /** The rows of {@link #captureTarget}, in its coordinates, clipped as the screen clips them. */
        private void captureRows(@NonNull Canvas canvas, @NonNull RectF local) {
            final RecyclerListView list = (RecyclerListView) captureTarget;
            final int width = list.getWidth(), height = list.getHeight();
            if (list.getParent() instanceof ViewGroup && ((ViewGroup) list.getParent()).getClipChildren()) {
                canvas.clipRect(0, 0, width, height);
            }
            if (list.getClipToPadding()) {
                canvas.clipRect(list.getPaddingLeft(), list.getPaddingTop(), width - list.getPaddingRight(), height - list.getPaddingBottom());
            }
            list.capture(canvas, local);
        }

        /** What this layout draws under the sheet's glass changed without a move of its views (e.g. a direct draw): captured again. */
        protected void invalidateGlass() {
            parentAlert.glassEngine.invalidate();
        }

        protected void setBlur3Capture(RecyclerListView list) {
            // the scroll hooks only feed the capture
            if (hasGlassCapture()) {
                parentAlert.glassEngine.addScrolledView(list);
            }
            this.captureList = list;
        }

        /**
         * A list drawn into the capture (see {@link #collectCaptureViews}) that is not the layout's main list: its scroll
         * keeps the capture on the downsample grid and captures again, as the main list's does.
         */
        protected void addCaptureScrolledView(@Nullable RecyclerListView list) {
            if (hasGlassCapture()) {
                parentAlert.glassEngine.addScrolledView(list);
            }
        }

        /** Whether the sheet captures what is under its glass at all (API 31+ with the blur on). */
        protected boolean hasGlassCapture() {
            return parentAlert.glassCaptureSourceCanvas != null;
        }
    }

    @Nullable
    public final BaseFragment baseFragment;
    public boolean inBubbleMode;
    private MessageSendPreview messageSendPreview;
    /** The schedule picker this sheet opened over itself, while it may be shown. */
    @Nullable
    private BottomSheet scheduleDatePicker;
    public boolean allowLivePhotos = false;

    private ChatAttachAlertPhotoLayout photoLayout;
    private ChatAttachAlertContactsLayout contactsLayout;
    private ChatAttachAlertAudioLayout audioLayout;
    private ChatAttachAlertPollLayout pollLayout;
    private ChatAttachAlertPollLayout todoLayout;
    private ChatAttachAlertLocationLayout locationLayout;
    private ChatAttachAlertDocumentLayout documentLayout;
    private ChatAttachAlertPhotoLayoutPreview photoPreviewLayout;
    public ChatAttachAlertColorsLayout colorsLayout;
    private ChatAttachAlertQuickRepliesLayout quickRepliesLayout;
    private ChatAttachAlertEmojiLayout emojiLayout;
    private ChatAttachAlertEmojiLayout stickersLayout;
    private ChatAttachAlertRichLayout richLayout;
    private ChatAttachAlertGramLayout gramLayout;
    private boolean gramSendDismissalInProgress;
    private float gramSendExitTranslationY;
    // one slot per layout: they all get the lifecycle calls (pause, colors, dismiss, destroy)
    private AttachAlertLayout[] layouts = new AttachAlertLayout[14];
    private LongSparseArray<ChatAttachAlertBotWebViewLayout> botAttachLayouts = new LongSparseArray<>();
    private AttachAlertLayout currentAttachLayout;
    private AttachAlertLayout nextAttachLayout;

    private BlurredBackgroundDrawable emojiViewChildBg;
    private BlurredBackgroundDrawable captionContainerBg;
    private FrameLayout captionContainer;
    private FrameLayout frameLayout2;
    public EditTextEmoji commentTextView;
    public ImageView moveCaptionButton;
    private int[] commentTextViewLocation = new int[2];
    private FrameLayout writeButtonContainer;
    private ChatActivityEnterView.SendButton writeButton;
    private View selectedCountView;
    private TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private RectF rect = new RectF();
    private Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private AnimatorSet commentsAnimator;

    private long effectId;

    public FrameLayout topCommentContainer;
    public EditTextEmoji topCommentTextView;
    public ImageView topCommentMoveButton;

    protected int avatarPicker;
    protected boolean avatarSearch;
    protected Utilities.Callback0Return<PhotoViewer.PlaceProviderObject> avatarWithBulletin;
    protected boolean typeButtonsAvailable;

    private boolean stories;
    public boolean storyMediaPicker;

    boolean sendButtonEnabled = true;
    private float sendButtonEnabledProgress = 1f;
    private ValueAnimator sendButtonColorAnimator;

    private long selectedId;


    public ActionBar actionBar;
    /**
     * The header of all the layouts but the wallet and the rich editor, which keep {@link #actionBar}. The header's
     * state (alpha, pinned, translation) is in {@link #header}, which shows one of the two bars and hides the other.
     */
    public SimpleActionBar simpleActionBar;
    /** The header's state: how much it is shown, pinned, available; drives {@link #actionBar} and {@link #simpleActionBar}. */
    private ChatAttachAlertHeader header;
    private final ChatAttachAlertHeader.Listener headerListener = new ChatAttachAlertHeader.Listener() {
        @Override
        public void onHeaderAlphaChanged(float oldAlpha, float alpha) {
            if (alpha == 0) {
                // hidden: the next layout's header takes over
                updateHeaderOwner(nextAttachLayout != null ? nextAttachLayout : currentAttachLayout);
            }
            if ((oldAlpha < 0.5f) != (alpha < 0.5f) || alpha == 0) {
                // The gallery's title already follows its geometric fullscreen
                // transition. Do not start a sliding title on an automatic scroll.
                applyHeaderSpec(!(isFullscreenGalleryOwner() && manualMediaTop < 0f
                        && keyboardPinList == null && !isKeyboardUp() && !isKeyboardAnimating()));
            }
            if (containerView != null) {
                containerView.invalidate();
            }
            if (frameLayout2 != null && buttonsRecyclerViewWrapper != null) {
                if (frameLayout2.getTag() == null) {
                    if (!articleControlsButtons() && (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons())) {
                        if (!hasIndependentFullscreenTabs()) {
                            buttonsRecyclerViewWrapper.setAlpha(1.0f - alpha);
                            buttonsRecyclerViewWrapper.setTranslationY(dp(44) * alpha);
                        }
                    }
                    frameLayout2.setTranslationY(dp(48) * alpha);
                } else if (currentAttachLayout == null) {
                    float value = alpha == 0.0f ? 1.0f : 0.0f;
                    if (buttonsRecyclerViewWrapper.getAlpha() != value) {
                        buttonsRecyclerViewWrapper.setAlpha(value);
                    }
                }
            }
            if (gramLayout != null && currentAttachLayout == gramLayout) {
                // the inline Money menu crossfades with the header, alpha updates alone don't redraw it
                gramLayout.invalidate();
            }
        }

    };
    private boolean simpleHeader = true;
    private SimpleActionBarMenuOverlay headerMenuOverlay;
    /** The ⋮ and the live photos buttons of the gallery in the header's pill, their floating copies are under it. */
    private SimpleActionBarMenuItem headerMoreItem, headerMotionItem;
    private SimpleActionBarMenuItem headerSearchItem, headerOptionsItem;
    private TextView oriGramGalleryHeaderCount;
    private boolean appliedHeaderCamera;
    private static final int HEADER_MORE = -100, HEADER_MOTION = -101, HEADER_SEARCH = -102, HEADER_OPTIONS = -103, HEADER_DONE = 40;
    // private View actionBarShadow;
    private AnimatorSet actionBarAnimation;
    protected ActionBarMenuItem selectedMenuItem;
    private MotionPhotoDrawable motionIcon, headerMotionIcon;
    protected ActionBarMenuItem motionItem;
    private HintView2 motionHint;
    @Nullable
    protected ActionBarMenuItem searchItem;
    /** The half state's title of the gallery and the pickers, as text (see getPhotoHalfTitle). */
    protected TextView selectedTextView;
    /** The picker's options (create a sticker), opened from the header's options button. */
    protected ActionBarMenuItem optionsItem;
    private boolean menuShowed;
    public SizeNotifierFrameLayout sizeNotifierFrameLayout;
    private boolean openTransitionFinished;

    private Object viewChangeAnimator;

    private boolean enterCommentEventSent;
    private int attachmentFocusGeneration;
    private AttachAlertLayout sharedSearchOwner;
    private float sharedSearchHighestTop = -1f;
    private float sharedSearchShift;
    private AttachAlertLayout sharedSearchRestoringOwner;


    protected FrameLayout buttonsRecyclerViewWrapper;
    protected RecyclerListView buttonsRecyclerView;

    private LinearLayoutManager buttonsLayoutManager;
    private ButtonsAdapter buttonsAdapter;

    private boolean botButtonProgressWasVisible = false;
    private RadialProgressView botProgressView;

    private boolean botButtonWasVisible = false;
    private AnimatedTextView botMainButtonTextView;
    private float botMainButtonOffsetY;

    private int editType;
    protected MessageObject editingMessageObject;

    private boolean buttonPressed;

    public final int currentAccount = UserConfig.selectedAccount;

    private boolean documentsEnabled = true;
    private boolean photosEnabled = true;
    private boolean videosEnabled = true;
    private boolean musicEnabled = true;
    private boolean pollsEnabled = true;
    private boolean todoEnabled = true;
    private boolean plainTextEnabled = true;

    public boolean restrictEphemeralMessageTypes;

    protected int maxSelectedPhotos = -1;
    protected boolean allowOrder = true;
    protected boolean openWithFrontFaceCamera;
    private float captionEditTextTopOffset;
    private float chatActivityEnterViewAnimateFromTop;
    private ValueAnimator topBackgroundAnimator;

    private int attachItemSize = dp(85);

    private DecelerateInterpolator decelerateInterpolator = new DecelerateInterpolator();

    protected ChatAttachViewDelegate delegate;
    private EmojiView.EmojiViewDelegate emojiViewDelegate;

    /** The sheet's geometry of the frame (see computeSheetMetrics); the layouts read it, never compute their own. */
    private final AttachSheetMetrics sheetMetrics = new AttachSheetMetrics();
    /** How far a tab switch takes the sheet's edge down before it springs to the next layout's top (upstream's look). */
    private static final int SWITCH_DIP_DP = 78;
    private static final float SWITCH_SPRING_DAMPING = 0.75f, SWITCH_SPRING_STIFFNESS = 500f;

    protected boolean paused;

    private final Paint attachButtonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean forceDarkTheme;
    private final boolean showingFromDialog;

    protected boolean captionLimitBulletinShown = false;

    private abstract static class AttachButtonBase extends FrameLayout {
        protected GlassTabView glassTabView;
        public AttachButtonBase(@NonNull Context context) {
            super(context);
        }
    }

    private class AttachButton extends AttachButtonBase {
        private int currentId;

        public AttachButton(Context context) {
            super(context);
            setWillNotDraw(false);
            setFocusable(true);

            glassTabView = GlassTabView.createAttachTab(context, resourcesProvider);
            addView(glassTabView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }

        void updateCheckedState(boolean animate) {
            final boolean checked = currentId == selectedId;
            glassTabView.setSelected(checked, animate);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateCheckedState(false);
        }

        public void setTextAndIcon(int id, CharSequence text, GlassTabView.TabAnimation tabAnimation) {
            glassTabView.setText(text);
            glassTabView.setTabAnimation(tabAnimation);
            currentId = id;
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }
    }

    private class AttachBotButton extends AttachButtonBase {
        private TLGen_User currentUser;
        private TLGen_AttachMenuBot attachMenuBot;

        public AttachBotButton(Context context) {
            super(context);

            setWillNotDraw(false);
            setFocusable(true);
            setFocusableInTouchMode(true);

            glassTabView = GlassTabView.createAttachBotTab(context, resourcesProvider);
            glassTabView.getBackupImageView().imageReceiver.setDelegate((imageReceiver1, set, thumb, memCache) -> {
                Drawable drawable = imageReceiver1.getDrawable();
                if (drawable instanceof RLottieDrawable) {
                    ((RLottieDrawable) drawable).setCustomEndFrame(0);
                    ((RLottieDrawable) drawable).stop();
                    ((RLottieDrawable) drawable).setProgress(0, false);
                }
            });
            addView(glassTabView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateCheckedState(false);
        }

        void updateCheckedState(boolean animate) {
            final boolean checked = attachMenuBot != null && -currentUser.id == selectedId;
            glassTabView.setSelected(checked, animate);

            RLottieDrawable drawable = glassTabView.getBackupImageView().getImageReceiver().getLottieAnimation();
            if (animate) {
                if (checked && drawable != null) {
                    drawable.setAutoRepeat(0);
                    drawable.setCustomEndFrame(-1);
                    drawable.setProgress(0, false);
                    drawable.start();
                }
            } else {
                if (drawable != null) {
                    drawable.stop();
                    drawable.setProgress(0, false);
                }
            }
        }

        public void setUser(TLGen_User user) {
            if (user == null) {
                return;
            }
            glassTabView.setAttachBotUser(user, currentAccount);
            currentUser = user;
            attachMenuBot = null;
            glassTabView.setSelected(false, false);
            invalidate();
        }

        public void setAttachBot(TLGen_User user, TLGen_AttachMenuBot bot) {
            if (user == null || bot == null) {
                return;
            }
            glassTabView.setAttachBot(user, bot, currentAccount);
            currentUser = user;
            attachMenuBot = bot;
            glassTabView.setSelected(false, false);
            invalidate();
        }
    }

    public ChatAttachAlert(Context context, final BaseFragment parentFragment, boolean forceDarkTheme, boolean showingFromDialog) {
        this(context, parentFragment, forceDarkTheme, showingFromDialog, true, null);
    }

    public ChatAttachAlert(Context context, final @Nullable BaseFragment parentFragment, boolean forceDarkTheme, boolean showingFromDialog, boolean needCamera, Theme.ResourcesProvider resourcesProvider) {
        this(context, parentFragment, forceDarkTheme, showingFromDialog, needCamera, resourcesProvider, false);
    }

    final boolean articlePicker;
    public static final int REQUEST_ARTICLE_CAMERA_PERMISSION = 24073;
    public static final int REQUEST_ARTICLE_AUDIO_PERMISSION = 24074;
    private boolean articleAudioPermissionRequested;

    public static ChatAttachAlert forArticle(Context context, BaseFragment host, Theme.ResourcesProvider provider, int layouts) {
        ChatAttachAlert alert = new ChatAttachAlert(context, host, false, false, true, provider, true);
        alert.configureNestedPicker(layouts);
        return alert;
    }

    /** One-shot local shape import; reuse the native gallery and its lifecycle. */
    public static ChatAttachAlert forAvatarShape(Context context, BaseFragment host, Theme.ResourcesProvider provider, String title) {
        ChatAttachAlert alert = new ChatAttachAlert(context, host, false, true, false, provider, true);
        alert.configureNestedPicker(1 << LAYOUT_TYPE_PHOTO);
        alert.setupPhotoPicker(title);
        alert.setMaxSelectedPhotos(1, false);
        alert.setAllowEnterCaption(false);
        return alert;
    }

    @SuppressLint("ClickableViewAccessibility")
    private ChatAttachAlert(Context context, @Nullable BaseFragment parentFragment, boolean forceDarkTheme, boolean showingFromDialog, boolean needCamera, Theme.ResourcesProvider resourcesProvider, boolean articlePicker) {
        super(context, resourcesProvider);
        this.articlePicker = articlePicker;

        iBlur3SourceColor = new GlassSourceColor();
        iBlur3SourceColor.setColor(getThemedColor(Theme.key_windowBackgroundWhite));
        glassEngine.addColorSource(iBlur3SourceColor, () -> getThemedColor(Theme.key_windowBackgroundWhite));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SharedConfig.chatBlurEnabled()) {
            // one capture of what is under the glass (the shown layouts' content), as in the simple screens
            glassCaptureSourceCanvas = new GlassCaptureSourceCanvas();

            iBlur3SourceGlass = new GlassSourceRenderNode(iBlur3SourceColor);
            iBlur3SourceGlass.setUnderSource(iBlur3SourceColor);
            iBlur3SourceGlass.setGlassCaptureSourceCanvas(glassCaptureSourceCanvas, GlassCaptureSourceCanvas.SourceIndex.GLASS);

            iBlur3SourceGlassFrosted = new GlassSourceRenderNode(null);
            iBlur3SourceGlassFrosted.setUnderSource(iBlur3SourceColor);
            iBlur3SourceGlassFrosted.setGlassCaptureSourceCanvas(glassCaptureSourceCanvas, GlassCaptureSourceCanvas.SourceIndex.FROSTED_GLASS);

            glassBlurredSource = glassCaptureSourceCanvas.getSource(GlassCaptureSourceCanvas.SourceIndex.BLURRED);

            iBlur3FactoryLiquidGlass = new BlurredBackgroundDrawableViewFactory(iBlur3SourceGlass, iBlur3SourceGlassFrosted, iBlur3SourceColor);
            iBlur3FactoryLiquidGlass.setLiquidGlassEffectAllowed(true);
            iBlur3FactoryLiquidGlass.setOutset(LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS) ? dp(8) : dp(48));

            iBlur3FactoryFrostedLiquidGlass = new BlurredBackgroundDrawableViewFactory(iBlur3SourceGlassFrosted, iBlur3SourceGlassFrosted, iBlur3SourceColor);
            iBlur3FactoryFrostedLiquidGlass.setLiquidGlassEffectAllowed(true);
            iBlur3FactoryFrostedLiquidGlass.setOutset(dp(48));
        } else {
            glassCaptureSourceCanvas = null;
            glassBlurredSource = GlassSourceEmpty.INSTANCE;
            iBlur3SourceGlassFrosted = null;
            iBlur3SourceGlass = null;
            iBlur3FactoryLiquidGlass = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
            iBlur3FactoryFrostedLiquidGlass = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);
        }
        iBlur3FactoryFade = new BlurredBackgroundDrawableViewFactory(iBlur3SourceColor);

        iBlur3Capture = this::captureSheetContent;
        sheetChrome = new AttachSheetChrome(shadowDrawable, backgroundPaddingTop);
        sheetBackgroundColor = getThemedColor(Theme.key_dialogBackground);

        this.forceDarkTheme = forceDarkTheme;
        this.showingFromDialog = showingFromDialog;
        inBubbleMode = parentFragment instanceof ChatActivity && parentFragment.isInBubbleMode();
        openInterpolator = new OvershootInterpolator(0.7f);
        baseFragment = parentFragment;
        setDelegate(this);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.reloadInlineHints);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.attachMenuBotsDidLoad);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.quickRepliesUpdated);
        if (articlePicker) NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.onRequestPermissionResultReceived);

        sizeNotifierFrameLayout = new SizeNotifierFrameLayout(context) {

            private Bulletin.Delegate bulletinDelegate = new Bulletin.Delegate() {
                @Override
                public int getBottomOffset(int tag) {
                    return getHeight() - frameLayout2.getTop() + dp(52);
                }
            };
            private int lastNotifyWidth;
            private RectF rect = new RectF();
            private boolean ignoreLayout;
            private float initialTranslationY;

            {
                setChildrenDrawingOrderEnabled(true);
            }

            @Override
            protected int getChildDrawingOrder(int childCount, int drawingPosition) {
                // In the compact state the header is above the bottom controls,
                // both visually and in ViewGroup's touch hit testing.
                if (isOriGramCompactAttachment(sheetMetrics)
                        && simpleActionBar != null
                        && (headerMenuOverlay == null || headerMenuOverlay.getVisibility() != View.VISIBLE)) {
                    int headerIndex = indexOfChild(simpleActionBar);
                    if (headerIndex >= 0) {
                        if (drawingPosition == childCount - 1) return headerIndex;
                        if (drawingPosition >= headerIndex) return drawingPosition + 1;
                    }
                }
                return drawingPosition;
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if ((!galleryBodyDragCandidate && sharedListBodyOwner == null)
                        || event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    if (onAttachmentHeaderGesture(event, cancel -> super.dispatchTouchEvent(cancel), false)) return true;
                }
                final boolean handled = super.dispatchTouchEvent(event);
                return handled || attachmentHeaderCandidate;
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE) {
                    return false;
                }
                if (currentAttachLayout.onContainerViewTouchEvent(ev)) {
                    return true;
                }
                // the lists cover the area above the sheet's edge: a tap there is a tap outside (see isTouchOutsideSheet)
                if (ev.getAction() == MotionEvent.ACTION_DOWN && sheetMetrics.itemTop[0] != 0 && isTouchOutsideSheet(ev.getX() + getX(), ev.getY() + getY())) {
                    onDismissWithTouchOutside();
                    return true;
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (currentAttachLayout.onContainerViewTouchEvent(event)) {
                    return true;
                }
                return !isDismissed() && super.onTouchEvent(event);
            }

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int totalHeight;
                if (getLayoutParams().height > 0) {
                    totalHeight = getLayoutParams().height;
                } else {
                    totalHeight = MeasureSpec.getSize(heightMeasureSpec);
                }
                if (!inBubbleMode) {
                    ignoreLayout = true;
                    setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, 0);
                    ignoreLayout = false;
                }
                int availableWidth = MeasureSpec.getSize(widthMeasureSpec) - backgroundPaddingLeft * 2;

                ignoreLayout = true;
                int newSize = (int) (availableWidth / Math.min(4.5f, buttonsAdapter.getItemCount()));
                if (attachItemSize != newSize) {
                    attachItemSize = newSize;
                    AndroidUtilities.runOnUIThread(() -> buttonsAdapter.notifyDataSetChanged());
                }
                ignoreLayout = false;
                onMeasureInternal(widthMeasureSpec, MeasureSpec.makeMeasureSpec(totalHeight, MeasureSpec.EXACTLY));
            }

            private void onMeasureInternal(int widthMeasureSpec, int heightMeasureSpec) {
                int widthSize = MeasureSpec.getSize(widthMeasureSpec);
                int heightSize = MeasureSpec.getSize(heightMeasureSpec);

                setMeasuredDimension(widthSize, heightSize);
                widthSize -= backgroundPaddingLeft * 2;

                // an emoji panel the keyboard replaces stays under it until the keyboard is up
                final boolean emojiRoomHeld = !isKeyboardIdle();
                if (!emojiRoomHeld && !commentTextView.isWaitingForKeyboardOpen() && !commentTextView.isPopupShowing() && !commentTextView.isAnimatePopupClosing()) {
                    ignoreLayout = true;
                    commentTextView.hideEmojiView();
                    ignoreLayout = false;
                }
                if (!emojiRoomHeld && !topCommentTextView.isWaitingForKeyboardOpen() && !topCommentTextView.isPopupShowing() && !topCommentTextView.isAnimatePopupClosing()) {
                    ignoreLayout = true;
                    topCommentTextView.hideEmojiView();
                    ignoreLayout = false;
                }

                ignoreLayout = true;
                for (AttachAlertLayout layout : layouts) {
                    if (layout != null) {
                        layout.hideOwnEmojiPanelIfIdle();
                    }
                }
                ignoreLayout = false;

                postInAppKeyboardSync();

                // the keyboard (or an emoji panel) never shortens the layouts: the lists keep room under their content
                // for it, an emoji search over the keyboard adds its own
                final int bottomRoom = Math.max(getSafeInsetBottom(), keyboardMetrics.listObstruction) + (keyboardVisible ? currentAttachLayout.getOwnEmojiSearchPadding() : 0);

                ignoreLayout = true;
                for (int a = 0; a < 2; a++) {
                    final AttachAlertLayout layout = a == 0 ? currentAttachLayout : nextAttachLayout;
                    if (layout == null) {
                        continue;
                    }
                    final int resize = getImeResize(layout);
                    if (layout.occupyNavigationBar) {
                        layout.listPaddingBottom = (resize > 0 ? 0 : bottomRoom) + dp(48 + 7 + 7);
                        layout.listKeyboardRoom = resize > 0 ? 0 : getListKeyboardRoom();
                    } else {
                        layout.listPaddingBottom = getSafeInsetBottom();
                        layout.listKeyboardRoom = 0;
                    }
                    if (layout == sharedSearchOwner) {
                        // The search list is translated as a unit; keep its last row scrollable above the IME.
                        layout.listPaddingBottom += Math.round(sharedSearchShift);
                    }
                    if (layout == photoLayout && layout.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                        // The grid no longer moves by an extra header-sized distance
                        // at fullscreen. Its bounds stay stable across the morph.
                        ((FrameLayout.LayoutParams) layout.getLayoutParams()).bottomMargin = 0;
                        if (galleryFullscreenBottomPadding && !galleryFullscreenBottomControls) {
                            layout.listPaddingBottom = Math.max(0, layout.listPaddingBottom - dp(48 + 7 + 7));
                        }
                    }
                    layout.onPreMeasure(widthSize, heightSize - resize);
                }
                ignoreLayout = false;

                int childCount = getChildCount();
                for (int i = 0; i < childCount; i++) {
                    View child = getChildAt(i);
                    if (child == null || child.getVisibility() == GONE) {
                        continue;
                    }

                    if (child == fadeHost || child == headerMenuOverlay) {
                        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
                        continue;
                    }

                    int paddingTop = getSafeInsetTop();
                    int paddingBottom = getSafeInsetBottom();
                    if (child instanceof AttachAlertLayout) {
                        AttachAlertLayout alertLayout = (AttachAlertLayout) child;
                        if (alertLayout.occupyStatusBar) {
                            paddingTop = 0;
                        }
                        if (alertLayout.occupyNavigationBar) {
                            paddingBottom = 0;
                        }
                        final int resize = getImeResize(alertLayout);
                        if (resize > 0) {
                            paddingBottom = resize;
                        }
                    }

                    if (commentTextView != null && commentTextView.isPopupView(child) || topCommentTextView != null && topCommentTextView.isPopupView(child) || isLayoutEmojiPanelView(child)) {
                        final boolean hosted = commentTextView.isPopupView(child) || topCommentTextView.isPopupView(child);
                        if (hosted) {
                            // the caption's panel: as high as its in-app keyboard room (see emojiKeyboardHost)
                            child.measure(MeasureSpec.makeMeasureSpec(widthSize, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(child.getLayoutParams().height, MeasureSpec.EXACTLY));
                        } else if (inBubbleMode) {
                            child.measure(MeasureSpec.makeMeasureSpec(widthSize, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(heightSize + getPaddingTop(), MeasureSpec.EXACTLY));
                        } else if (AndroidUtilities.isInMultiwindow || isLargeScreen()) {
                            if (isLargeScreen()) {
                                child.measure(MeasureSpec.makeMeasureSpec(widthSize, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.min(dp(200), heightSize - getSafeInsetTop() + getPaddingTop()), MeasureSpec.EXACTLY));
                            } else {
                                child.measure(MeasureSpec.makeMeasureSpec(widthSize, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(heightSize - getSafeInsetTop() + getPaddingTop(), MeasureSpec.EXACTLY));
                            }
                        } else {
                            child.measure(MeasureSpec.makeMeasureSpec(widthSize, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(child.getLayoutParams().height, MeasureSpec.EXACTLY));
                        }
                    } else {
                        measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, paddingTop + paddingBottom);
                    }
                }
            }

            @Override
            public int measureKeyboardHeight() {
                // the keyboard's settled inset (see SheetInsets), without the navigation bar under it: the emoji
                // panels add the navigation bar themselves
                final int keyboard = Math.max(0, getImeInsetBottom() - getSafeInsetBottom());
                return keyboardHeight = keyboard < dp(20) ? 0 : keyboard;
            }

            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                if (lastNotifyWidth != r - l) {
                    lastNotifyWidth = r - l;
                    if (messageSendPreview != null && messageSendPreview.isShowing()) {
                        messageSendPreview.dismiss();
                    }
                }
                final int count = getChildCount();

                for (int i = 0; i < count; i++) {
                    final View child = getChildAt(i);
                    if (child.getVisibility() == GONE) {
                        continue;
                    }
                    int paddingTop = getSafeInsetTop();
                    int paddingBottom2 = getSafeInsetBottom();
                    if (child instanceof AttachAlertLayout) {
                        AttachAlertLayout alertLayout = (AttachAlertLayout) child;
                        if (alertLayout.occupyStatusBar) {
                            paddingTop = 0;
                        }
                        if (alertLayout.occupyNavigationBar) {
                            paddingBottom2 = 0;
                        }
                    }
                    final LayoutParams lp = (LayoutParams) child.getLayoutParams();

                    final int width = child.getMeasuredWidth();
                    final int height = child.getMeasuredHeight();

                    int childLeft;
                    int childTop;

                    int gravity = lp.gravity;
                    if (gravity == -1) {
                        gravity = Gravity.TOP | Gravity.LEFT;
                    }

                    final int absoluteGravity = gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
                    final int verticalGravity = gravity & Gravity.VERTICAL_GRAVITY_MASK;

                    switch (absoluteGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                        case Gravity.CENTER_HORIZONTAL:
                            childLeft = (r - l - width) / 2 + lp.leftMargin - lp.rightMargin;
                            break;
                        case Gravity.RIGHT:
                            childLeft = (r - l) - width - lp.rightMargin - getPaddingRight() - backgroundPaddingLeft;
                            break;
                        case Gravity.LEFT:
                        default:
                            childLeft = lp.leftMargin + getPaddingLeft();
                    }

                    switch (verticalGravity) {
                        case Gravity.TOP:
                            childTop = lp.topMargin + paddingTop;
                            break;
                        case Gravity.CENTER_VERTICAL:
                            childTop = ((b - paddingBottom2) - t - height) / 2 + lp.topMargin - lp.bottomMargin;
                            break;
                        case Gravity.BOTTOM:
                            childTop = ((b - paddingBottom2) - t) - height - lp.bottomMargin;
                            break;
                        default:
                            childTop = lp.topMargin;
                    }

                    if (child == actionBar || child == simpleActionBar || child == fadeHost || child == headerMenuOverlay) {
                        childTop = 0;
                    }

                    if (commentTextView != null && commentTextView.isPopupView(child) || topCommentTextView != null && topCommentTextView.isPopupView(child) || isLayoutEmojiPanelView(child)) {
                        // the emoji panels at the window's bottom, as the keyboard
                        childTop = getMeasuredHeight() - child.getMeasuredHeight();
                    } else if (child == mentionContainer) {
                        if (captionAbove) {
                            childTop = getSafeInsetTop() + getHeaderRowHeight();
                        }
                    }
                    if (isBottomPanel(child)) {
                        // above the keyboard as it is now, see applyKeyboardShift
                        childTop -= getBottomPanelShiftOf(child);
                        childTop += compactBottomPanelOffset;
                    }
                    child.layout(childLeft, childTop, childLeft + width, childTop + height);
                }

                notifyHeightChanged();
                updateLayout(currentAttachLayout, false, 0);
                updateLayout(nextAttachLayout, false, 0);
                if (keyboardTransitionPending) {
                    startKeyboardTransition();
                }
                if (captionAbove) {
                    updateCommentTextViewPosition();
                }
                // the emoji panels are placed from where they are laid out: a layout with no keyboard frame after it
                // (a new panel height for the same room) places them again
                updateEmojiPanels(getLastKeyboardObstruction());
            }

            @Override
            public void requestLayout() {
                if (ignoreLayout) {
                    return;
                }
                super.requestLayout();
            }

            /** The line the old header is clipped at while it fades: the sheet's handle. */
            private float getHeaderClipTop() {
                return sheetMetrics.sheetTop - backgroundPaddingTop + dp(20);
            }

            @Override
            protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
                final AttachSheetMetrics m = sheetMetrics;
                if (child == headerMenuOverlay && child.getVisibility() == View.VISIBLE) {
                    // Keep the sheet chrome unchanged, below the menu rather than above it.
                    drawAttachmentTopRim(canvas);
                    drawAttachmentSnowCap(canvas);
                }
                if (isOriGramCompactAttachment(m) && (isBottomPanel(child)
                        || child == topCommentContainer || child == mentionContainer)) {
                    final float bodyTop = m.headerRowTop + m.headerRowHeight;
                    if (bodyTop >= m.containerHeight - m.insetBottom) return false;
                    canvas.save();
                    canvas.clipRect(m.columnLeft, bodyTop, m.columnRight, m.containerHeight);
                    boolean result = super.drawChild(canvas, child, drawingTime);
                    canvas.restore();
                    return result;
                }
                if (child instanceof AttachAlertLayout) {
                    if (child.getAlpha() <= 0f) {
                        return false;
                    }
                    final boolean unifiedMedia = usesUnifiedMediaSheet((AttachAlertLayout) child);
                    final boolean compact = isOriGramCompactAttachment(sheetMetrics);
                    if (sheetMetrics.switching || unifiedMedia || compact || isSharedListAttachment(child)) {
                        canvas.save();
                        if (unifiedMedia && child == photoLayout) {
                            // The compact sheet stays clipped; only as its header
                            // turns into capsules does the gallery extend behind them.
                            clipFullscreenGallery(canvas, m);
                        } else if (child instanceof ChatAttachAlertRichLayout && isSharedListAttachment(child)) {
                            // The article owns undo/redo inside its layout, not in the simple bar.
                            sheetChrome.clipToBody(canvas, m, attachmentVisualTop(m));
                        } else if (isSharedListAttachment(child) && usesSharedAttachmentSheet()) {
                            clipFullscreenSharedList(canvas, m);
                        } else {
                            sheetChrome.clipToBody(canvas, m);
                            if (unifiedMedia || compact || isSharedListAttachment(child)) {
                                canvas.clipRect(m.columnLeft, m.headerRowTop + m.headerRowHeight,
                                        m.columnRight, compact ? getHeight() - m.insetBottom : getHeight());
                            }
                        }
                        final boolean result = super.drawChild(canvas, child, drawingTime);
                        canvas.restore();
                        return result;
                    }
                    return super.drawChild(canvas, child, drawingTime);
                } else if (child == actionBar || child == simpleActionBar) {
                    final float alpha = child.getAlpha();
                    if (alpha <= 0) {
                        return false;
                    }
                    // the glass bar rides the sheet's edge, its buttons under it: only the old bar keeps the clip
                    if (alpha >= 1 || child == simpleActionBar) {
                        return super.drawChild(canvas, child, drawingTime);
                    }
                    canvas.save();
                    canvas.clipRect(child.getX(), getHeaderClipTop(), child.getX() + child.getWidth(), child.getY() + child.getHeight());
                    boolean result = super.drawChild(canvas, child, drawingTime);
                    canvas.restore();
                    return result;
                } else if (child instanceof EmojiView) {
                    if (emojiViewChildBg != null) {
                        canvas.save();
                        emojiViewChildBg.setBounds(backgroundPaddingLeft, (int) child.getY(), getMeasuredWidth() - backgroundPaddingLeft, getMeasuredHeight());
                        canvas.clipPath(emojiViewChildBg.getPath());
                        emojiViewChildBg.draw(canvas);
                        boolean r = super.drawChild(canvas, child, drawingTime);
                        canvas.restore();
                        return r;
                    }
                }

                return super.drawChild(canvas, child, drawingTime);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                if (inBubbleMode) {
                    return;
                }
            }

            private void drawAttachmentTopRim(Canvas canvas) {
                if (!usesSharedAttachmentSheet() || !hasSharedAttachmentHandle() || currentAttachLayout == null
                        || (photoLayout != null && photoLayout.cameraOpened)) return;
                final AttachSheetMetrics m = sheetMetrics;
                oriGramTopRim.draw(canvas, m.columnLeft, attachmentVisualTop(m), m.columnRight,
                        dp(AttachSheetChrome.CORNER_DP) * m.round, m.backgroundColor,
                        m.round);
            }

            private void drawAttachmentSnowCap(Canvas canvas) {
                if (!usesSharedAttachmentSheet() || !hasSharedAttachmentHandle() || currentAttachLayout == null
                        || (photoLayout != null && photoLayout.cameraOpened)) return;
                final AttachSheetMetrics m = sheetMetrics;
                if (OriGramSnowEngine.decorationsBelowSnow()) {
                OriGramSnowEngine.drawGarland(canvas, this, m.columnLeft, attachmentVisualTop(m), m.columnRight,
                        m.round, dp(28), false, null);
                }
                OriGramSnowEngine.drawSurfaceCap(canvas, this, m.columnLeft, attachmentVisualTop(m), m.columnRight,
                        m.containerHeight, dp(AttachSheetChrome.CORNER_DP) * m.round,
                        m.round);
                if (!OriGramSnowEngine.decorationsBelowSnow()) {
                OriGramSnowEngine.drawGarland(canvas, this, m.columnLeft, attachmentVisualTop(m), m.columnRight,
                        m.round, dp(28), false, null);
                }
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                if (oriGramAttachmentMinimized) {
                    OriGramSnowEngine.clearFallOccluder(this);
                    if (passcodeView != null && passcodeView.getVisibility() == View.VISIBLE) {
                        drawChild(canvas, passcodeView, getDrawingTime());
                    }
                    return;
                }
                final float visibleBottom = oriGramChatKeyboardClipBottom(sheetMetrics);
                if (currentAttachLayout != null) {
                    final AttachSheetMetrics m = sheetMetrics;
                    OriGramSnowEngine.registerSheetFallOccluder(this, m.columnLeft,
                            attachmentVisualTop(m), m.columnRight,
                            Math.min(visibleBottom, m.containerHeight), dp(AttachSheetChrome.CORNER_DP) * m.round);
                } else {
                    OriGramSnowEngine.clearFallOccluder(this);
                }
                final boolean typingClip = visibleBottom < getHeight();
                if (typingClip) {
                    canvas.save();
                    canvas.clipRect(0f, 0f, getWidth(), visibleBottom);
                }
                if (currentAttachLayout != null) {
                    // the dim of the sheet's column above its edge (the root dims the sides), riding the sheet's moves
                    final AttachSheetMetrics m = sheetMetrics;
                    final boolean continuousChrome = hasFullscreenChromeMorph() && m.backgroundOpaque;
                    final float visualTop = attachmentVisualTop(m);
                    if (m.backgroundOpaque) {
                        // Dim to the same edge that the single backing will cover.
                        final float edge = visualTop + dp(1);
                        drawDim(canvas, m.columnLeft, -m.windowHeight, m.columnRight, edge);
                        if (m.round > 0) {
                            final int extent = dp(AttachSheetChrome.CORNER_EXTENT_DP);
                            drawDim(canvas, m.columnLeft, edge, m.columnLeft + extent, visualTop + extent);
                            drawDim(canvas, m.columnRight - extent, edge, m.columnRight, visualTop + extent);
                        }
                    } else {
                        drawDim(canvas, m.columnLeft, -m.windowHeight, m.columnRight, m.containerHeight + dp(45));
                    }
                    final boolean sharedHandle = hasSharedAttachmentHandle();
                    final float handle = sharedHandle ? 0f : 1f - halfShown;
                    // Do not draw the native nine-patch at the old edge under
                    // the moving rounded backing: its corners remain visible.
                    if (!continuousChrome) {
                        sheetChrome.drawBehind(canvas, sheetMetrics, getMeasuredWidth(), handle, getThemedColor(Theme.key_sheet_scrollUp), getSheetBackgroundHole(), false);
                    }
                    if (continuousChrome || usesUnifiedMediaSheet(currentAttachLayout) && !inBubbleMode) {
                        // A single opaque backing follows the same rounded edge as
                        // the content. Never paint a second strip from y=0 down.
                        canvas.save();
                        sheetChrome.clipToBody(canvas, m, visualTop);
                        navigationBarFillPaint.setColor(m.backgroundColor);
                        canvas.drawRect(m.columnLeft, visualTop, m.columnRight, m.containerHeight, navigationBarFillPaint);
                        canvas.restore();
                    }
                    if (!continuousChrome) {
                        final float statusFill = unifiedStatusBarFactor(m);
                        if (statusFill > 0f) {
                            unifiedStatusBarPaint.setColor(m.backgroundColor);
                            unifiedStatusBarPaint.setAlpha(Math.round(Color.alpha(m.backgroundColor) * statusFill));
                            canvas.drawRect(m.columnLeft, 0, m.columnRight, m.insetTop + dp(1), unifiedStatusBarPaint);
                        }
                    }
                }
                super.dispatchDraw(canvas);
                if (usesSharedAttachmentSheet() && hasSharedAttachmentHandle() && currentAttachLayout != null
                        && (photoLayout == null || !photoLayout.cameraOpened)
                        && (headerMenuOverlay == null || headerMenuOverlay.getVisibility() != View.VISIBLE)) {
                    drawAttachmentTopRim(canvas);
                    drawAttachmentSnowCap(canvas);
                }
                // The handle belongs to the chrome, not to the asynchronously appearing header or map/grid.
                if (currentAttachLayout != null && hasSharedAttachmentHandle()
                        && (headerMenuOverlay == null || headerMenuOverlay.getVisibility() != View.VISIBLE)) {
                    drawOriGramAttachmentHandle(canvas, 1f - attachmentHandleFullscreenProgress(sheetMetrics));
                }
                // Keep gesture navigation transparent independently of the sheet height.
                // Keep the normal themed backing for three-button navigation.
                if (usesSharedAttachmentSheet() && currentAttachLayout != null
                        && (photoLayout == null || !photoLayout.cameraOpened)) {
                    final AttachSheetMetrics m = sheetMetrics;
                    final float top = Math.max(m.sheetTop, m.containerHeight - m.insetBottom);
                    if (top < m.containerHeight) {
                        final float nav = galleryNavigationReveal(m);
                        if (nav < 1f) {
                            navigationBarFillPaint.setColor(m.backgroundColor | 0xff000000);
                            navigationBarFillPaint.setAlpha(Math.round(255f * (1f - nav)));
                            canvas.drawRect(m.columnLeft, top, m.columnRight, m.containerHeight, navigationBarFillPaint);
                        }
                    }
                }
                drawEmojiPanelPlaceholder(canvas);
                drawEmojiPanelNavigationBar(canvas);
                if (typingClip) canvas.restore();
            }

            /**
             * Under a navigation bar with buttons the caption's emoji panel shows its background, not its emojis: the
             * buttons are not drawn over content.
             */
            private final Paint navigationBarFillPaint = new Paint();

            private void drawEmojiPanelNavigationBar(Canvas canvas) {
                final int bar = getSafeInsetBottom();
                if (emojiViewChildBg == null || bar <= 0 || AndroidUtilities.getNavigationBarThirdButtonsFactor(bar) <= 0) {
                    return;
                }
                for (int a = 0; a < 2; a++) {
                    final EditTextEmoji edit = a == 0 ? commentTextView : topCommentTextView;
                    final EmojiView view = edit != null ? edit.getEmojiView() : null;
                    if (view == null || view.getVisibility() != View.VISIBLE) {
                        continue;
                    }
                    final int top = Math.max(getMeasuredHeight() - bar, (int) view.getY());
                    if (top >= getMeasuredHeight()) {
                        continue;
                    }
                    // the panel's background is see-through: an opaque fill of its color under the buttons
                    navigationBarFillPaint.setColor(Theme.multAlpha(getThemedColor(Theme.key_chat_emojiPanelBackground), AndroidUtilities.getNavigationBarThirdButtonsFactor(bar)));
                    canvas.save();
                    emojiViewChildBg.setBounds(backgroundPaddingLeft, (int) view.getY(), getMeasuredWidth() - backgroundPaddingLeft, getMeasuredHeight());
                    canvas.clipPath(emojiViewChildBg.getPath());
                    canvas.drawRect(backgroundPaddingLeft, top, getMeasuredWidth() - backgroundPaddingLeft, getMeasuredHeight(), navigationBarFillPaint);
                    canvas.restore();
                }
            }

            /**
             * The caption's emoji panel shown for the first time is laid out a frame or more after its room opened (its
             * creation is heavy): meanwhile the room has the panel's background, not the content under it.
             */
            private void drawEmojiPanelPlaceholder(Canvas canvas) {
                if (emojiViewChildBg == null || keyboardInsets.getInAppKeyboardHeight() <= 0) {
                    return;
                }
                final EditTextEmoji edit = getCommentView();
                final EmojiView view = edit != null && edit.isPopupShowing() ? edit.getEmojiView() : null;
                if (view == null || view.isLaidOut() && view.getHeight() > 0) {
                    return;
                }
                final int top = (int) (getMeasuredHeight() - getLastKeyboardObstruction());
                if (top >= getMeasuredHeight()) {
                    return;
                }
                canvas.save();
                emojiViewChildBg.setBounds(backgroundPaddingLeft, top, getMeasuredWidth() - backgroundPaddingLeft, getMeasuredHeight());
                canvas.clipPath(emojiViewChildBg.getPath());
                emojiViewChildBg.draw(canvas);
                canvas.restore();
            }

            @Override
            public void setTranslationY(float translationY) {
                if (currentSheetAnimationType == 0) {
                    initialTranslationY = translationY;
                }
                // the open spring's rise above the rest is the sheet's edge going up, not the sheet: the layout rides it
                if (currentSheetAnimationType == 1) {
                    sheetMetrics.openOvershoot = Math.max(0, -translationY);
                } else if (openOvershootSettle == null) {
                    sheetMetrics.openOvershoot = 0;
                }
                if (currentSheetAnimationType == 1) {
                    if (translationY < 0) {
                        currentAttachLayout.setTranslationY(translationY);
                        translationY = 0;
                        buttonsRecyclerViewWrapper.setTranslationY(0);
                    } else {
                        currentAttachLayout.setTranslationY(0);
                        buttonsRecyclerViewWrapper.setTranslationY(-translationY + buttonsRecyclerViewWrapper.getMeasuredHeight() * (translationY / initialTranslationY));
                    }
                    containerView.invalidate();
                }
                // the wallet's send exit moves the sheet on its own
                super.setTranslationY(translationY + gramSendExitTranslationY);
                if (currentSheetAnimationType != 1) {
                    currentAttachLayout.onContainerTranslationUpdated();
                }
            }


            @Override
            protected void onSizeChanged(int w, int h, int oldw, int oldh) {
                super.onSizeChanged(w, h, oldw, oldh);
                updateEmojiBackgroundCorners();
            }
        };
        sizeNotifierFrameLayout.setDelegate(new SizeNotifierFrameLayout.SizeNotifierFrameLayoutDelegate() {
            @Override
            public void onSizeChanged(int keyboardHeight, boolean isWidthGreater) {
                if (currentAttachLayout == photoPreviewLayout) {
                    currentAttachLayout.invalidate();
                }
            }
        });
        containerView = sizeNotifierFrameLayout;
        // each window the sheet is shown in has its own tree observer
        containerView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                v.getViewTreeObserver().addOnPreDrawListener(sheetMetricsPreDraw);
                setAnchorHostListened(true);
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(sheetMetricsPreDraw);
                setAnchorHostListened(false);
            }
        });
        containerView.setWillNotDraw(false);
        containerView.setClipChildren(false);
        containerView.setClipToPadding(false);
        containerView.setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, 0);

        actionBar = new ActionBar(context, resourcesProvider);
        actionBar.alwaysApplyColorFilterToBackButton();
        actionBar.setForcedMenuWidth(dp(46));
        // actionBar.setBackgroundColor(getThemedColor(Theme.key_dialogBackground));
        actionBar.setBackButtonDrawable(new BackDrawable(false));
        ThemeBind.actionBarItemsColor(actionBar, Theme.key_dialogTextBlack, resourcesProvider, false);
        ThemeBind.actionBarItemsBackgroundColor(actionBar, Theme.key_dialogButtonSelector, resourcesProvider, false);
        ThemeBind.actionBarTitleColor(actionBar, Theme.key_dialogTextBlack, resourcesProvider);
        actionBar.setOccupyStatusBar(true);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (currentAttachLayout.onBackPressed() || minimizeOriGramGalleryOnBack()) {
                        return;
                    }
                    dismiss();
                } else {
                    currentAttachLayout.onMenuItemClick(id);
                }
            }
        });

        simpleActionBar = new SimpleActionBar(context, resourcesProvider);
        simpleActionBar.setBackButtonDrawable(new BackDrawable(false));
        // over the photos of the sheet, not under a blur: the title is on glass, as the buttons
        simpleActionBar.setTitleGlass(true);
        simpleActionBar.setAlpha(0.0f);
        simpleActionBar.setVisibility(View.INVISIBLE);
        simpleActionBar.setMenuOverlayProvider(this::getHeaderMenuOverlay);
        oriGramGalleryHeaderCount = new TextView(context);
        oriGramGalleryHeaderCount.setGravity(Gravity.CENTER);
        oriGramGalleryHeaderCount.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        oriGramGalleryHeaderCount.setTypeface(AndroidUtilities.bold());
        oriGramGalleryHeaderCount.setIncludeFontPadding(false);
        oriGramGalleryHeaderCount.setSingleLine(true);
        oriGramGalleryHeaderCount.setMinWidth(dp(22));
        oriGramGalleryHeaderCount.setPadding(dp(4), 0, dp(4), 0);
        oriGramGalleryHeaderCount.setVisibility(View.GONE);
        oriGramGalleryHeaderCount.setOnClickListener(v -> {
            if (currentAttachLayout == photoLayout && nextAttachLayout == null
                    && photoLayout.getSelectedItemsCount() > 0) {
                openOriGramSendPreview(true, v);
            }
        });
        simpleActionBar.addView(oriGramGalleryHeaderCount,
                LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.LEFT | Gravity.TOP, 0, 0, 0, 0));
        simpleActionBar.setTitleLeadingView(oriGramGalleryHeaderCount);
        header = new ChatAttachAlertHeader(actionBar, simpleActionBar, headerListener);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1 && appliedHeaderCamera) {
                    if (currentAttachLayout == photoLayout && nextAttachLayout == null && photoLayout != null) {
                        finishOriGramChatKeyboard(true);
                        photoLayout.openCameraFromHeader();
                    }
                } else if (id == HEADER_MORE) {
                    simpleActionBar.openMenu(headerMoreItem, selectedMenuItem);
                } else if (id == HEADER_MOTION) {
                    motionItem.callOnClick();
                } else if (id == HEADER_SEARCH) {
                    if (searchItem != null) {
                        searchItem.callOnClick();
                    }
                } else if (id == HEADER_OPTIONS) {
                    simpleActionBar.openMenu(headerOptionsItem, optionsItem);
                } else if (id != -1 && appliedSpecOwner != null) {
                    // the items shown are the header owner's (during a switch the next layout may own it already)
                    appliedSpecOwner.onMenuItemClick(id);
                } else {
                    actionBar.getActionBarMenuOnItemClick().onItemClick(id);
                }
            }
        });
        headerMoreItem = simpleActionBar.createMenu().addItem(HEADER_MORE, R.drawable.ic_ab_other);
        headerMoreItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        headerMoreItem.setShown(false, false);
        headerMotionItem = simpleActionBar.getMenu().addItem(HEADER_MOTION, headerMotionIcon = new MotionPhotoDrawable());
        headerMotionItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        headerMotionItem.setShown(false, false);
        headerSearchItem = simpleActionBar.getMenu().addItem(HEADER_SEARCH, R.drawable.outline_header_search);
        headerSearchItem.setContentDescription(getString(R.string.Search));
        headerSearchItem.setShown(false, false);
        headerOptionsItem = simpleActionBar.getMenu().addItem(HEADER_OPTIONS, R.drawable.ic_ab_other);
        headerOptionsItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        headerOptionsItem.setShown(false, false);
        updateSimpleHeaderColors();

        // the ⋮ menu's items (the gallery toggles them); never shown itself, the header's ⋮ opens them as its glass menu
        selectedMenuItem = new ActionBarMenuItem(context, null, 0, getThemedColor(Theme.key_dialogTextBlack), false, resourcesProvider);
        selectedMenuItem.setLongClickEnabled(false);
        selectedMenuItem.setIcon(R.drawable.ic_ab_other);
        selectedMenuItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        selectedMenuItem.setVisibility(View.INVISIBLE);
        selectedMenuItem.setAlpha(0.0f);
        selectedMenuItem.setScaleX(0.6f);
        selectedMenuItem.setScaleY(0.6f);
        selectedMenuItem.setSubMenuOpenSide(2);
        selectedMenuItem.setDelegate(id -> actionBar.getActionBarMenuOnItemClick().onItemClick(id));
        selectedMenuItem.setAdditionalYOffset(dp(72));
        selectedMenuItem.setTranslationX(dp(1));
        ThemeBind.selectorBackground(selectedMenuItem, Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), 6), null, ThemeBind.of(Theme.key_dialogButtonSelector), resourcesProvider);

        // the live photos switch's action; the header's button is the one shown
        motionItem = new ActionBarMenuItem(context, null, 0, getThemedColor(Theme.key_dialogTextBlack), false, resourcesProvider);
        motionItem.setLongClickEnabled(false);
        motionItem.setIcon(motionIcon = new MotionPhotoDrawable());
        motionItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        motionItem.setVisibility(View.GONE);
        motionItem.setAlpha(0.0f);
        motionItem.setScaleX(0.6f);
        motionItem.setScaleY(0.6f);
        motionItem.setAdditionalYOffset(dp(72));
        motionItem.setTranslationX(-dp(3));
        ThemeBind.selectorBackground(motionItem, Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), 6), null, ThemeBind.of(Theme.key_dialogButtonSelector), resourcesProvider);
        motionItem.setOnClickListener(v -> {
            if (photoLayout == null) return;

            final boolean enable = !photoLayout.areLivePhotosEnabled();
            photoLayout.toggleLivePhotos(enable);
            updateMotionItem(true);

            showMotionHint(enable);
        });


        if (baseFragment != null) {
            searchItem = new ActionBarMenuItem(context, null, 0, getThemedColor(Theme.key_dialogTextBlack), false, resourcesProvider);
            searchItem.setLongClickEnabled(false);
            searchItem.setIcon(R.drawable.outline_header_search);
            searchItem.setContentDescription(getString(R.string.Search));
            searchItem.setVisibility(View.INVISIBLE);
            searchItem.setAlpha(0.0f);
            searchItem.setTranslationX(-dp(42));
            ThemeBind.selectorBackground(searchItem, Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), 6), null, ThemeBind.of(Theme.key_dialogButtonSelector), resourcesProvider);
            searchItem.setOnClickListener(v -> {
                if (avatarPicker != 0) {
                    delegate.openAvatarsSearch();
                    dismiss();
                    return;
                }
                final HashMap<Object, Object> photos = new HashMap<>();
                final ArrayList<Object> order = new ArrayList<>();
                PhotoPickerSearchActivity fragment = new PhotoPickerSearchActivity(photos, order, 0, true, (ChatActivity) baseFragment);
                fragment.setDelegate(new PhotoPickerActivity.PhotoPickerActivityDelegate() {

                    private boolean sendPressed;

                    @Override
                    public void selectedPhotosChanged() {

                    }

                    @Override
                    public void actionButtonPressed(boolean canceled, boolean notify, int scheduleDate, int scheduleRepeatPeriod) {
                        if (canceled) {
                            return;
                        }
                        if (photos.isEmpty() || sendPressed) {
                            return;
                        }
                        sendPressed = true;

                        ArrayList<SendMessagesHelper.SendingMediaInfo> media = new ArrayList<>();
                        for (int a = 0; a < order.size(); a++) {
                            Object object = photos.get(order.get(a));
                            SendMessagesHelper.SendingMediaInfo info = new SendMessagesHelper.SendingMediaInfo();
                            media.add(info);
                            MediaController.SearchImage searchImage = (MediaController.SearchImage) object;
                            if (searchImage.imagePath != null) {
                                info.path = searchImage.imagePath;
                            } else {
                                info.searchImage = searchImage;
                            }
                            info.thumbPath = searchImage.thumbPath;
                            info.videoEditedInfo = searchImage.editedInfo;
                            info.caption = searchImage.caption != null ? searchImage.caption.toString() : null;
                            info.entities = searchImage.entities;
                            info.masks = searchImage.stickers;
                            info.ttl = searchImage.ttl;
                            if (searchImage.inlineResult != null && searchImage.type == 1) {
                                info.inlineResult = searchImage.inlineResult;
                                info.params = searchImage.params;
                            }

                            searchImage.date = (int) (System.currentTimeMillis() / 1000);
                        }
                        ((ChatActivity) baseFragment).didSelectSearchPhotos(media, notify, scheduleDate);
                    }

                    @Override
                    public void onCaptionChanged(CharSequence text) {

                    }
                });
                fragment.setMaxSelectedPhotos(maxSelectedPhotos, allowOrder);
                if (showingFromDialog) {
                    baseFragment.showAsSheet(fragment);
                } else {
                    baseFragment.presentFragment(fragment);
                }
                dismiss();
            });
        }

        optionsItem = new ActionBarMenuItem(context, null, 0, getThemedColor(Theme.key_dialogTextBlack), false, resourcesProvider);
        optionsItem.setLongClickEnabled(false);
        optionsItem.setIcon(R.drawable.ic_ab_other);
        optionsItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        optionsItem.setVisibility(View.GONE);
        ThemeBind.selectorBackground(optionsItem, Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), Theme.RIPPLE_MASK_CIRCLE_TO_BOUND_EDGE), null, ThemeBind.of(Theme.key_dialogButtonSelector), resourcesProvider);
        optionsItem.addSubItem(1, R.drawable.msg_addbot, getString(R.string.StickerCreateEmpty)).setOnClickListener(v -> {
            simpleActionBar.closeMenuOverlay(true);
            PhotoViewer.getInstance().setParentActivity(baseFragment, resourcesProvider);
            PhotoViewer.getInstance().setParentAlert(this);
            PhotoViewer.getInstance().setMaxSelectedPhotos(maxSelectedPhotos, allowOrder);
            if (!delegate.needEnterComment()) {
                AndroidUtilities.hideKeyboard(baseFragment.getFragmentView().findFocus());
                hideSoftInput(getContainer().findFocus());
            }
            File file = StoryEntry.makeCacheFile(currentAccount, "webp");
            int w = AndroidUtilities.displaySize.x, h = AndroidUtilities.displaySize.y;
            if (w > 1080 || h > 1080) {
                float scale = Math.min(w, h) / 1080f;
                w = (int) (w * scale);
                h = (int) (h * scale);
            }
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            try {
                b.compress(Bitmap.CompressFormat.WEBP, 100, new FileOutputStream(file));
            } catch (Throwable e) {
                FileLog.e(e);
            }
            b.recycle();

            ArrayList<Object> arrayList = new ArrayList<>();
            final MediaController.PhotoEntry entry = new MediaController.PhotoEntry(0, 0, 0, file.getAbsolutePath(), 0, false, 0, 0, 0);
            arrayList.add(entry);
            PhotoViewer.getInstance().openPhotoForSelect(arrayList, 0, PhotoViewer.SELECT_TYPE_STICKER, false, new PhotoViewer.EmptyPhotoViewerProvider() {
                @Override
                public boolean allowCaption() {
                    return false;
                }
                @Override
                public void sendButtonPressed(int index, VideoEditedInfo videoEditedInfo, boolean notify, int scheduleDate, int scheduleRepeatPeriod, boolean forceDocument) {
                    sent = true;
                    if (delegate == null) {
                        return;
                    }
                    entry.editedInfo = videoEditedInfo;
                    AlertsCreator.ensurePaidMessageConfirmation(currentAccount, getDialogId(), 1 + getAdditionalMessagesCount(), payStars -> {
                        photoLayout.getSelectedPhotosOrder().clear();
                        photoLayout.getSelectedPhotos().clear();
                        photoLayout.getSelectedPhotosOrder().add(0);
                        photoLayout.getSelectedPhotos().put(0, entry);
                        delegate.didPressedButton(7, true, notify, scheduleDate, 0, 0, isCaptionAbove(), forceDocument, payStars);
                    });
                }
            }, baseFragment instanceof ChatActivity ? (ChatActivity) baseFragment : null);
            if (isStickerMode) {
                PhotoViewer.getInstance().enableStickerMode(null, null, true, customStickerHandler);
            }
        });
        optionsItem.setMenuYOffset(dp(-12));
        optionsItem.setAdditionalXOffset(dp(12));


        // the half state's title of the gallery and the pickers ("N selected", "Choose photo"): shown by the header
        // (see getPhotoHalfTitle), never itself
        selectedTextView = new TextView(context) {
            @Override
            public void setText(CharSequence text, BufferType type) {
                super.setText(text, type);
                invalidateHeaderSpec();
            }
        };
        selectedTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);

        layouts[0] = photoLayout = new ChatAttachAlertPhotoLayout(this, context, forceDarkTheme, needCamera, resourcesProvider);
        photoLayout.setTranslationX(0);
        currentAttachLayout = photoLayout;
        selectedId = 1;

        containerView.addView(photoLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        // above the layouts (a next layout is added right after the current one), below the panels and the header
        fadeHost = new View(context) {
            @Override
            public void draw(@NonNull Canvas canvas) {
                super.draw(canvas);
                if (topFadeDrawable == null) {
                    return;
                }
                // a fade is the sheet's content fading: inside its body, never over the dim
                canvas.save();
                canvas.translate(-getLeft(), -getTop());
                // One uninterrupted fade moves with the body into the status bar.
                final AttachSheetMetrics m = sheetMetrics;
                sheetChrome.clipToBody(canvas, m, attachmentVisualTop(m));
                canvas.translate(getLeft(), getTop());
                topFadeDrawable.draw(canvas);
                // The content-controls fade must not tint Android gesture navigation.
                // Three-button navigation keeps its separate themed inset backing.
                if (usesSharedAttachmentSheet()) {
                    final float nav = galleryNavigationReveal(m);
                    if (nav > 0f) {
                        canvas.clipRect(m.columnLeft - getLeft(), -getTop(),
                                m.columnRight - getLeft(), m.containerHeight - m.insetBottom * nav - getTop());
                    }
                }
                bottomFadeDrawable.draw(canvas);
                canvas.restore();
            }

            @Override
            public boolean hasOverlappingRendering() {
                return false;
            }
        };
        containerView.addView(fadeHost, LayoutHelper.createFrameMatchParent());


        topCommentContainer = new FrameLayout(context) {
            private final Path path = new Path();
            private final GradientClip clip = new GradientClip();
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                final float r = dp(20);
                AndroidUtilities.rectTmp.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
                path.rewind();
                path.addRoundRect(AndroidUtilities.rectTmp, r, r, Path.Direction.CW);
                canvas.save();
                canvas.clipRect(0, 0, getWidth(), getHeight() * getAlpha());
                canvas.clipPath(path);
                canvas.saveLayerAlpha(AndroidUtilities.rectTmp, 0xFF, Canvas.ALL_SAVE_FLAG);
                super.dispatchDraw(canvas);
                AndroidUtilities.rectTmp.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getPaddingTop() + dp(6));
                clip.draw(canvas, AndroidUtilities.rectTmp, GradientClip.TOP, 1.0f);
                AndroidUtilities.rectTmp.set(getPaddingLeft(), getHeight() - getPaddingBottom() - dp(6), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
                clip.draw(canvas, AndroidUtilities.rectTmp, GradientClip.BOTTOM, 1.0f);
                canvas.restore();
                canvas.restore();
            }
        };
        containerView.addView(topCommentContainer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL));
        containerView.addView(actionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        containerView.addView(simpleActionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        //actionBarShadow = new View(context);
        //actionBarShadow.setAlpha(0.0f);
        //actionBarShadow.setBackgroundColor(getThemedColor(Theme.key_dialogShadowLine));
        //containerView.addView(actionBarShadow, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 1));

        buttonsRecyclerViewWrapper = new FrameLayout(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                if ((articlePicker || isPollAttach) && pollAllowedLayouts != 0) {
                    final int width = MeasureSpec.getSize(widthMeasureSpec);
                    final int tWidth = Integer.bitCount(pollAllowedLayouts) * dp(80) + dp(36);
                    super.onMeasure(MeasureSpec.makeMeasureSpec(Math.min(width, tWidth), MeasureSpec.EXACTLY), heightMeasureSpec);
                } else {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                }
            }

            @Override
            public void setTranslationY(float translationY) {
                super.setTranslationY(translationY);
                currentAttachLayout.onButtonsTranslationYUpdated();
            }
        };
        buttonsRecyclerView = new RecyclerListView(context) {
            private final BoolAnimator hasFadeLeft = new BoolAnimator(this, CubicBezierInterpolator.EASE_OUT_QUINT, 320L);
            private final BoolAnimator hasFadeRight = new BoolAnimator(this, CubicBezierInterpolator.EASE_OUT_QUINT, 320L);
            private final Shader shaderLeft = new LinearGradient(0, 0, dp(8), 0, new int[]{0, Color.BLACK}, null, Shader.TileMode.CLAMP);
            private final Shader shaderRight = new LinearGradient(0, 0, dp(8), 0, new int[]{Color.BLACK, 0}, null, Shader.TileMode.CLAMP);
            private final Paint paintLeft = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint paintRight = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                paintLeft.setShader(shaderLeft);
                paintLeft.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
                paintRight.setShader(shaderRight);
                paintRight.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            }

            private boolean mHasFadeLeft, mHasFadeRight;

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                mHasFadeLeft = mHasFadeRight = false;
                super.dispatchDraw(canvas);
                hasFadeLeft.setValue(mHasFadeLeft, true);
                hasFadeRight.setValue(mHasFadeRight, true);
            }

            @Override
            public boolean drawChild(Canvas canvas, View child, long drawingTime) {
                final float left = child.getX();
                final float right = left + child.getWidth();
                final boolean isFadedLeft = left < dp(10);
                final boolean isFadedRight = right > getMeasuredWidth() - dp(10);
                final boolean drawFaded = isFadedLeft || isFadedRight;

                mHasFadeLeft |= isFadedLeft;
                mHasFadeRight |= isFadedRight;

                canvas.save();
                if (drawFaded) {
                    canvas.clipRect(dp(19), 0, getMeasuredWidth() - dp(19), getMeasuredHeight());
                }
                final boolean result = super.drawChild(canvas, child, drawingTime);
                canvas.restore();

                if (isFadedLeft) {
                    final int x = dp(11);
                    canvas.saveLayer(x, getPaddingTop(), dp(19), getMeasuredHeight() - getPaddingBottom(), null);
                    super.drawChild(canvas, child, drawingTime);
                    canvas.save();
                    canvas.translate(x - dp(8) * (1f - hasFadeLeft.getFloatValue()), 0);
                    canvas.drawPaint(paintLeft);
                    canvas.restore();
                    canvas.restore();
                }

                if (isFadedRight) {
                    final int x = getMeasuredWidth() - dp(19);
                    canvas.saveLayer(x, getPaddingTop(), getMeasuredWidth() - dp(11), getMeasuredHeight() - getPaddingBottom(), null);
                    super.drawChild(canvas, child, drawingTime);
                    canvas.save();
                    canvas.translate(x + dp(8) * (1f - hasFadeRight.getFloatValue()), 0);
                    canvas.drawPaint(paintRight);
                    canvas.restore();
                    canvas.restore();
                }

                return result;
            }

            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                final int targetWidth = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
                if (buttonsAdapter != null) {
                    // the free width is spread over all the tabs of the adapter, whether laid out now or not: every tab
                    // has the same width in every pass, and they fill the strip exactly when they fit
                    buttonsAdapter.spreadWidth(targetWidth);
                    for (int a = 0, N = getChildCount(); a < N; a++) {
                        final View child = getChildAt(a);
                        if (child instanceof AttachButtonBase) {
                            ((AttachButtonBase) child).glassTabView.setAdditionalWidth(buttonsAdapter.getAdditionalWidth(getChildAdapterPosition(child)));
                        }
                    }
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        buttonsRecyclerView.setClipChildren(true);
        buttonsRecyclerView.setClipToPadding(false);
        buttonsRecyclerView.setAdapter(buttonsAdapter = new ButtonsAdapter(context));
        buttonsRecyclerView.setLayoutManager(buttonsLayoutManager = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false));
        buttonsRecyclerView.setVerticalScrollBarEnabled(false);
        buttonsRecyclerView.setHorizontalScrollBarEnabled(false);
        buttonsRecyclerView.setItemAnimator(null);
        buttonsRecyclerView.setLayoutAnimation(null);
        ThemeBind.listGlowColor(buttonsRecyclerView, Theme.key_dialogScrollGlow, resourcesProvider);
        buttonsRecyclerView.setAdaptiveOverScroll();

        iBlur3FactoryLiquidGlass.setGlassEngine(glassEngine);
        iBlur3FactoryFrostedLiquidGlass.setGlassEngine(glassEngine);
        iBlur3FactoryFade.setGlassEngine(glassEngine);


        topFadeDrawable = (GlassFadeBlurredDrawable) BaseFragmentSimpleGlass.createActionBarFadeDrawable(glassEngine, glassBlurredSource, iBlur3SourceColor, fadeHost);
        // the content fades out behind the tabs and the caption, blurred more and more towards the bottom
        bottomFadeDrawable = BaseFragmentSimpleGlass.createBottomFadeDrawable(glassEngine, glassBlurredSource, iBlur3SourceColor,
            fadeHost, dp(72), dp(96), dp(80));
        topFadeDrawable.setAlpha(0);
        bottomFadeDrawable.setAlpha(0);

        oriGramTabsCapsule = new FrameLayout(context);
        BlurredBackgroundDrawable tabsViewBackground = iBlur3FactoryLiquidGlass.create(oriGramTabsCapsule, BlurredBackgroundProviderImpl.mainTabs(resourcesProvider));
        tabsViewBackground.setRadius(dp(56 / 2f));
        tabsViewBackground.setPadding(dp(7));
        oriGramTabsCapsule.setBackground(tabsViewBackground);
        buttonsRecyclerView.setPadding(dp(11), dp(11), dp(11), dp(11));
        buttonsRecyclerView.setClipToOutline(true);
        buttonsRecyclerView.setOutlineProvider(ViewOutlineProviderImpl.boundsWithPaddingRoundRect(dp(11), dp(56 / 2f)));

        buttonsRecyclerView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        oriGramTabsCapsule.addView(buttonsRecyclerView, LayoutHelper.createFrameMatchParent());
        oriGramBottomAlbum = new TextView(context);
        oriGramBottomAlbum.setGravity(Gravity.CENTER);
        oriGramBottomAlbum.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        oriGramBottomAlbum.setTypeface(AndroidUtilities.bold());
        oriGramBottomAlbum.setSingleLine(true);
        oriGramBottomAlbum.setEllipsize(TextUtils.TruncateAt.END);
        oriGramBottomAlbum.setPadding(dp(12), 0, dp(12), 0);
        oriGramBottomAlbum.setVisibility(View.GONE);
        oriGramBottomAlbum.setOnClickListener(v -> {
            if (useOriGramBottomGalleryActions() && photoLayout != null) {
                photoLayout.openOriGramAlbumsFromTab(v);
            }
        });
        oriGramTabsCapsule.addView(oriGramBottomAlbum,
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 56, Gravity.CENTER, 7, 0, 7, 0));
        buttonsRecyclerViewWrapper.addView(oriGramTabsCapsule, LayoutHelper.createFrameMatchParent());
        oriGramBottomCamera = createOriGramPickerAction(context, R.drawable.camera,
                getString(R.string.AccDescrInstantCamera), Gravity.LEFT);
        oriGramBottomMore = createOriGramPickerAction(context, R.drawable.ic_ab_other,
                getString(R.string.AccDescrMoreOptions), Gravity.RIGHT);
        oriGramBottomCamera.setOnClickListener(v -> {
            if (photoLayout != null && currentAttachLayout == photoLayout && nextAttachLayout == null) {
                finishOriGramChatKeyboard(true);
                photoLayout.openCameraFromHeader();
            }
        });
        oriGramBottomMore.setOnClickListener(this::openOriGramPickerMore);
        containerView.addView(buttonsRecyclerViewWrapper, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 70, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        buttonsRecyclerView.setOnItemClickListener((view, position) -> {
            BaseFragment lastFragment = baseFragment;
            if (lastFragment == null) {
                lastFragment = LaunchActivity.getLastFragment();
            }
            if (lastFragment == null || lastFragment.getParentActivity() == null) {
                return;
            }
            if (view instanceof AttachButton) {
                final Activity activity = lastFragment.getParentActivity();
                int num = view.getTag() instanceof Integer ? (Integer) view.getTag() : -1;
                if (num == 1) {
                    if (!photosEnabled && !videosEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (!photosEnabled && !videosEnabled) {
                        showLayout(restrictedLayout = new ChatAttachRestrictedLayout(1, this, getContext(), resourcesProvider));
                    }
                    if (useOriGramBottomGalleryActions() && currentAttachLayout == photoLayout && nextAttachLayout == null
                            && photoLayout.openOriGramAlbumsFromTab(view)) return;
                    showLayout(photoLayout);
                } else if (num == LAYOUT_TYPE_MONEY) {
                    if (gramLayout == null && baseFragment instanceof ChatActivity) {
                        final TLGen_User recipient = ((ChatActivity) baseFragment).getCurrentUser();
                        if (isMoneyTabRecipient(recipient)) {
                            layouts[11] = gramLayout = new ChatAttachAlertGramLayout(
                                    this,
                                    getContext(),
                                    currentAccount,
                                    recipient,
                                    resourcesProvider
                            );
                        }
                    }
                    if (gramLayout != null) {
                        showLayout(gramLayout);
                    }
                } else if (num == 3) {
                    if (articlePicker) {
                        openArticleAudioWithPermission();
                        return;
                    }
                    if (!musicEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        if (activity.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            activity.requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                            return;
                        }
                    } else if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        AndroidUtilities.findActivity(getContext()).requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                        return;
                    }
                    openAudioLayout(true);
                } else if (num == 4) {
                    if (articlePicker) {
                        if (documentsEnabled || !checkCanRemoveRestrictionsByBoosts()) openDocumentsLayout(true);
                        return;
                    }
                    if (!documentsEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        if (activity.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED ||
                                activity.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                            activity.requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                            return;
                        }
                    } else if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        AndroidUtilities.findActivity(getContext()).requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                        return;
                    }
                    openDocumentsLayout(true);
                } else if (num == 5) {
                    if (!plainTextEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 23 && plainTextEnabled) {
                        if (getContext().checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                            AndroidUtilities.findActivity(getContext()).requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, BasePermissionsActivity.REQUEST_CODE_ATTACH_CONTACT);
                            return;
                        }
                    }
                    openContactsLayout();
                } else if (num == 6) {
                    if (!plainTextEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (!AndroidUtilities.isMapsInstalled(baseFragment)) {
                        return;
                    }
                    if (!plainTextEnabled) {
                        restrictedLayout = new ChatAttachRestrictedLayout(6, this, getContext(), resourcesProvider);
                        showLayout(restrictedLayout);
                    } else {
                        if (locationLayout == null) {
                            layouts[5] = locationLayout = new ChatAttachAlertLocationLayout(this, getContext(), resourcesProvider, !articlePicker && !isPollAttach && !restrictEphemeralMessageTypes);
                            if (locationActivityDelegate != null) {
                                locationLayout.setDelegate(locationActivityDelegate);
                            } else {
                                locationLayout.setDelegate((location, live, notify, scheduleDate, payStars) -> ((ChatActivity) baseFragment).didSelectLocation(location, live, notify, scheduleDate, payStars));
                            }
                        }
                        showLayout(locationLayout);
                    }
                } else if (num == LAYOUT_TYPE_POLL) {
                    if (!pollsEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (!pollsEnabled) {
                        restrictedLayout = new ChatAttachRestrictedLayout(9, this, getContext(), resourcesProvider);
                        showLayout(restrictedLayout);
                    } else {
                        showPollLayout(true, null);
                    }
                } else if (num == 11) {
                    openQuickRepliesLayout();
                } else if (num == 12) {
                    if (!todoEnabled && checkCanRemoveRestrictionsByBoosts()) {
                        return;
                    }
                    if (!todoEnabled) {
                        restrictedLayout = new ChatAttachRestrictedLayout(9, this, getContext(), resourcesProvider);
                        showLayout(restrictedLayout);
                    } else {
                        showTodoLayout(true);
                    }
                } else if (num == LAYOUT_TYPE_STICKERS) {
                    if (stickersLayout == null) {
                        layouts[8] = stickersLayout = new ChatAttachAlertEmojiLayout(this, getContext(), resourcesProvider, true);
                        stickersLayout.setDelegate(emojiViewDelegate);
                    }
                    showLayout(stickersLayout);
                } else if (num == LAYOUT_TYPE_EMOJI) {
                    if (emojiLayout == null) {
                        layouts[9] = emojiLayout = new ChatAttachAlertEmojiLayout(this, getContext(), resourcesProvider, false);
                        emojiLayout.setDelegate(emojiViewDelegate);
                    }
                    showLayout(emojiLayout);
                } else if (num == LAYOUT_TYPE_RICH) {
                    if (richLayout == null) {
                        layouts[10] = richLayout = new ChatAttachAlertRichLayout(this, getContext(), currentAccount, resourcesProvider);
                    }
                    showLayout(richLayout);
                } else if (view.getTag() instanceof Integer) {
                    delegate.didPressedButton((Integer) view.getTag(), true, true, 0, 0, 0, isCaptionAbove(), false, 0);
                }
            } else if (view instanceof AttachBotButton) {
                AttachBotButton button = (AttachBotButton) view;
                openOriGramPickerBot(button.attachMenuBot, button.currentUser);
            }

            int left = view.getLeft();
            int right = view.getRight();
            int extra = dp(70);
            if (left - extra < 0) {
                buttonsRecyclerView.smoothScrollBy(left - extra, 0);
            } else if (right + extra > buttonsRecyclerView.getMeasuredWidth()) {
                buttonsRecyclerView.smoothScrollBy(right + extra - buttonsRecyclerView.getMeasuredWidth(), 0);
            }
        });
        buttonsRecyclerView.setOnItemLongClickListener((view, position) -> {
            if (view instanceof AttachBotButton) {
                AttachBotButton button = (AttachBotButton) view;
                if (destroyed || button.currentUser == null) {
                    return false;
                }
                onLongClickBotButton(button.attachMenuBot, button.currentUser);
                return true;
            }
            return false;
        });

        botMainButtonTextView = new AnimatedTextView(context, true, false, true);
        botMainButtonTextView.setVisibility(View.GONE);
        botMainButtonTextView.setAlpha(0f);
        botMainButtonTextView.setGravity(Gravity.CENTER);
        botMainButtonTextView.setTypeface(AndroidUtilities.bold());
        int padding = dp(16);
        botMainButtonTextView.setPadding(padding, 0, padding, 0);
        botMainButtonTextView.setTextSize(dp(14));
        botMainButtonTextView.setOnClickListener(v -> {
            if (selectedId < 0) {
                ChatAttachAlertBotWebViewLayout webViewLayout = botAttachLayouts.get(-selectedId);
                if (webViewLayout != null) {
                    webViewLayout.getWebViewContainer().onMainButtonPressed();
                }
            }
        });
        containerView.addView(botMainButtonTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.BOTTOM | Gravity.LEFT));

        botProgressView = new RadialProgressView(context);
        botProgressView.setSize(dp(18));
        botProgressView.setAlpha(0f);
        botProgressView.setScaleX(0.1f);
        botProgressView.setScaleY(0.1f);
        botProgressView.setVisibility(View.GONE);
        containerView.addView(botProgressView, LayoutHelper.createFrame(28, 28, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, 10, 10));

        moveCaptionButton = new ImageView(context);
        moveCaptionButton.setScaleType(ImageView.ScaleType.CENTER);
        ThemeBind.colorFilter(moveCaptionButton, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider, PorterDuff.Mode.SRC_IN);
        moveCaptionButton.setImageResource(R.drawable.menu_link_above);
        moveCaptionButton.setVisibility(View.GONE);
        moveCaptionButton.setOnClickListener(v -> {
            if (!captionAbove) {
                toggleCaptionAbove();
            }
        });



        frameLayout2 = new FrameLayout(context) {
            @Override
            public void setAlpha(float alpha) {
                super.setAlpha(alpha);
                invalidate();
            }

            @Override
            protected void onDraw(Canvas canvas) {
                if (captionContainer.getAlpha() <= 0) {
                    return;
                }
                // the panel's top without the keyboard's shift: a line change while the keyboard moves animates the line only
                final int panelTop = frameLayout2.getTop() + keyboardMetrics.bottomPanelShift;
                if (chatActivityEnterViewAnimateFromTop != 0 && chatActivityEnterViewAnimateFromTop != panelTop + chatActivityEnterViewAnimateFromTop) {
                    if (topBackgroundAnimator != null) {
                        topBackgroundAnimator.cancel();
                    }
                    captionEditTextTopOffset = chatActivityEnterViewAnimateFromTop - (panelTop + captionEditTextTopOffset);
                    topBackgroundAnimator = ValueAnimator.ofFloat(captionEditTextTopOffset, 0);
                    topBackgroundAnimator.addUpdateListener(valueAnimator -> {
                        captionEditTextTopOffset = (float) valueAnimator.getAnimatedValue();
                        captionContainer.invalidate();
                        frameLayout2.invalidate();
                        invalidate();
                    });
                    topBackgroundAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                    topBackgroundAnimator.setDuration(200);
                    topBackgroundAnimator.start();
                    chatActivityEnterViewAnimateFromTop = 0;
                }
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                canvas.save();
                canvas.clipRect(0, captionEditTextTopOffset, getMeasuredWidth(), getMeasuredHeight());
                super.dispatchDraw(canvas);
                canvas.restore();
            }
        };

        captionContainer = new FrameLayout(context) {
            private final Path path = new Path();
            private final GradientClip clip = new GradientClip();

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (captionContainerBg != null) {
                    captionContainerBg.setBounds(0, (int) captionEditTextTopOffset, getMeasuredWidth(), getMeasuredHeight());
                    captionContainerBg.draw(canvas);
                }

                final float r = dp(20);
                final int pt = dp(7);
                final int pb = dp(7);

                AndroidUtilities.rectTmp.set(getPaddingLeft(), pt, getWidth() - getPaddingRight(), getHeight() - pb);
                path.rewind();
                path.addRoundRect(AndroidUtilities.rectTmp, r, r, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(path);
                canvas.saveLayerAlpha(AndroidUtilities.rectTmp, 0xFF, Canvas.ALL_SAVE_FLAG);
                super.dispatchDraw(canvas);
                AndroidUtilities.rectTmp.set(getPaddingLeft(), pt, getWidth() - getPaddingRight(), pt + dp(6));
                clip.draw(canvas, AndroidUtilities.rectTmp, GradientClip.TOP, 1.0f);
                AndroidUtilities.rectTmp.set(getPaddingLeft(), getHeight() - pb - dp(6), getWidth() - getPaddingRight(), getHeight() - pb);
                clip.draw(canvas, AndroidUtilities.rectTmp, GradientClip.BOTTOM, 1.0f);
                canvas.restore();
                canvas.restore();
            }

            private int lastHeight;
            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                final int aiButtonWasTop = lastHeight - aiButton.getTop();
                super.onLayout(changed, left, top, right, bottom);
                lastHeight = getHeight();
                if (aiButton.getVisibility() == View.VISIBLE && getHeight() - aiButton.getTop() != aiButtonWasTop) {
                    aiButton.setTranslationY((getHeight() - aiButton.getTop()) - aiButtonWasTop + aiButton.getTranslationY());
                    aiButton.animate().translationY(0).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
                }
            }
        };
        frameLayout2.addView(captionContainer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));

        emojiViewChildBg = iBlur3FactoryFrostedLiquidGlass.create(sizeNotifierFrameLayout, BlurredBackgroundProviderImpl.inputFieldDialogActivity(resourcesProvider));
        emojiViewChildBg.enableInAppKeyboardOptimization();
        emojiViewChildBg.setRadius(dp(29), dp(29), 0, 0);
        emojiViewChildBg.setThickness(dp(32));
        emojiViewChildBg.setIntensity(0.4f);

        captionContainerBg = iBlur3FactoryLiquidGlass.create(captionContainer, BlurredBackgroundProviderImpl.inputFieldDialogActivity(resourcesProvider));
        captionContainerBg.setRadius(dp(22));
        captionContainerBg.setPadding(dp(7));
        captionContainer.setPadding(dp(7), dp(5), dp(7), dp(5));

        frameLayout2.setWillNotDraw(false);
        frameLayout2.setVisibility(View.INVISIBLE);
        frameLayout2.setAlpha(0.0f);
        containerView.addView(frameLayout2, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.BOTTOM));
        frameLayout2.setOnTouchListener((v, event) -> true);

        captionLimitView = new AnimatedTextView(context);
        captionLimitView.setAllowCancel(true);
        captionLimitView.setScaleProperty(0.6f);
        captionLimitView.setVisibility(View.GONE);
        captionLimitView.setTextSize(dp(15));
        ThemeBind.textColor(captionLimitView, Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
        captionLimitView.setTypeface(AndroidUtilities.bold());
        captionLimitView.setGravity(Gravity.CENTER);
        captionContainer.addView(captionLimitView, LayoutHelper.createFrame(56, 20, Gravity.BOTTOM | Gravity.RIGHT, 3, 0, 3, 50));

        aiButton = new ImageView(context);
        aiButton.setImageDrawable(aiButtonIcon = new AiButtonDrawable(context));
        aiButton.setScaleType(ImageView.ScaleType.CENTER);
        ThemeBind.colorFilter(aiButton, Theme.key_glass_defaultIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        ThemeBind.selectorBackground(aiButton, Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP, dp(16)), null, ThemeBind.of(Theme.key_listSelector), resourcesProvider);
        captionContainer.addView(aiButton, LayoutHelper.createFrame(44, 44, Gravity.TOP | Gravity.RIGHT, 0, 1, 0, 0));
        aiButton.setContentDescription(getString(R.string.AIEditor));
        ScaleStateListAnimator.apply(aiButton);
        aiButton.setOnClickListener(v -> {
            if (commentTextView == null) return;
            MessagesController.getGlobalMainSettings().edit().putInt("aihintshown", 3).apply();
            new AIEditorAlert(getContext(), resourcesProvider)
                .setText(commentTextView.getText())
                .setOnUse(text -> {
                    commentTextView.setText(text);
                    commentTextView.setSelection(text.length(), text.length());
                })
                .setOnSend(dialogId, editingMessageObject != null, (text, scheduleDate, scheduleRepeatPeriod, notify) -> {
                    commentTextView.setText(text);
                    commentTextView.setSelection(text.length(), text.length());
                    onWriteButtonPressed();
                })
                .show();
        });
        aiButton.setVisibility(View.GONE);
        aiButton.setAlpha(0.0f);
        aiButton.setScaleX(0.6f);
        aiButton.setScaleY(0.6f);

        currentLimit = MessagesController.getInstance(UserConfig.selectedAccount).getCaptionMaxLengthLimit();

        commentTextView = new EditTextEmoji(context, sizeNotifierFrameLayout, null, EditTextEmoji.STYLE_DIALOG, true, resourcesProvider) {

            private boolean shouldAnimateEditTextWithBounds;
            private int messageEditTextPredrawHeigth;
            private int messageEditTextPredrawScrollY;
            private ValueAnimator messageEditTextAnimator;

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (!enterCommentEventSent) {
                    if (ev.getX() > commentTextView.getEditText().getLeft() && ev.getX() < commentTextView.getEditText().getRight()
                            && ev.getY() > commentTextView.getEditText().getTop() && ev.getY() < commentTextView.getEditText().getBottom()) {
                        makeFocusable(commentTextView.getEditText(), true);
                    } else {
                        makeFocusable(commentTextView.getEditText(), false);
                    }
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                if (shouldAnimateEditTextWithBounds) {
                    EditTextCaption editText = commentTextView.getEditText();
                    float dy = (messageEditTextPredrawHeigth - editText.getMeasuredHeight()) + (messageEditTextPredrawScrollY - editText.getScrollY());
                    editText.setOffsetY(editText.getOffsetY() - dy);
                    ValueAnimator a = ValueAnimator.ofFloat(editText.getOffsetY(), 0);
                    a.addUpdateListener(animation -> {
                        editText.setOffsetY((float) animation.getAnimatedValue());
                        updateCommentTextViewPosition();
                        if (currentAttachLayout == photoLayout) {
                            photoLayout.onContainerTranslationUpdated();
                        }
                    });
                    if (messageEditTextAnimator != null) {
                        messageEditTextAnimator.cancel();
                    }
                    messageEditTextAnimator = a;
                    a.setDuration(200);
                    a.setInterpolator(CubicBezierInterpolator.DEFAULT);
                    a.start();
                    shouldAnimateEditTextWithBounds = false;
                }
                super.dispatchDraw(canvas);
            }

            @Override
            protected void onLineCountChanged(int oldLineCount, int newLineCount) {
                if (!TextUtils.isEmpty(getEditText().getText())) {
                    shouldAnimateEditTextWithBounds = true;
                    messageEditTextPredrawHeigth = getEditText().getMeasuredHeight();
                    messageEditTextPredrawScrollY = getEditText().getScrollY();
                    invalidate();
                } else {
                    getEditText().animate().cancel();
                    getEditText().setOffsetY(0);
                    shouldAnimateEditTextWithBounds = false;
                }
                if (!captionAbove) {
                    showAiButton(newLineCount > 2 && !TextUtils.isEmpty(getEditText().getText().toString().trim()));
                }
                chatActivityEnterViewAnimateFromTop = frameLayout2.getTop() + keyboardMetrics.bottomPanelShift + captionEditTextTopOffset;
                frameLayout2.invalidate();
                updateCommentTextViewPosition();
            }

            @Override
            protected void bottomPanelTranslationY(float translation) {
                // the panel rides the in-app keyboard's height (see syncInAppKeyboard), not this translation
                frameLayout2.invalidate();
            }

            @Override
            protected void onEmojiKeyboardUpdate() {
                super.onEmojiKeyboardUpdate();
                syncInAppKeyboard();
            }

            @Override
            protected void onWaitingForKeyboard() {
                super.onWaitingForKeyboard();
                inAppKeyboardWaitsForIme = true;
            }

            @Override
            protected void closeParent() {
                ChatAttachAlert.super.dismiss();
            }

            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                updateCommentTextViewPosition();
            }

            @Override
            protected void extendActionMode(ActionMode actionMode, Menu menu) {
                if (baseFragment instanceof ChatActivity) {
                    ChatActivity.fillActionModeMenu(menu, ((ChatActivity) baseFragment).getCurrentEncryptedChat(), true, true);
                }
                super.extendActionMode(actionMode, menu);
            }

            @Override
            protected void createEmojiView() {
                super.createEmojiView();
                EmojiView emojiView = getEmojiView();
                if (emojiView != null) {
                    emojiView.shouldLightenBackground = false;
                    emojiView.fixBottomTabContainerTranslation = false;
                    emojiView.setShouldDrawBackground(false);
                    emojiView.setBottomInset(getSafeInsetBottom());
                }
            }
        };
        commentTextView.includeNavigationBar = true;
        commentTextView.setKeyboardHost(emojiKeyboardHost);
        commentTextView.setHint(getString("AddCaption", R.string.AddCaption));
        commentTextView.onResume();
        commentTextView.getEditText().setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL, 48, 0, 36, 0));
        commentTextView.getEditText().addTextChangedListener(new TextWatcher() {

            private boolean processChange;
            private boolean wasEmpty;

            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {

            }

            @Override
            public void onTextChanged(CharSequence charSequence, int start, int before, int count) {
                if ((count - before) >= 1) {
                    processChange = true;
                }
                if (mentionContainer == null) {
                    createMentionsContainer();
                }
                if (mentionContainer.getAdapter() != null) {
                    mentionContainer.setReversed(false);
                    mentionContainer.getAdapter().searchUsernameOrHashtag(charSequence, commentTextView.getEditText().getSelectionStart(), null, false, false);
                    updateCommentTextViewPosition();
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
                if (wasEmpty != TextUtils.isEmpty(editable)) {
                    if (currentAttachLayout != null) {
                        currentAttachLayout.onSelectedItemsCountChanged(currentAttachLayout.getSelectedItemsCount());
                    }
                    wasEmpty = !wasEmpty;
                }
                if (processChange) {
                    ImageSpan[] spans = editable.getSpans(0, editable.length(), ImageSpan.class);
                    for (int i = 0; i < spans.length; i++) {
                        editable.removeSpan(spans[i]);
                    }
                    Emoji.replaceEmoji(editable, commentTextView.getEditText().getPaint().getFontMetricsInt(), false);
                    processChange = false;
                }
                int beforeLimit;
                codepointCount = Character.codePointCount(editable, 0, editable.length());
                animatorCaptionNotEmpty.setValue(codepointCount > 0, true);
                boolean sendButtonEnabledLocal = true;
                if (currentLimit > 0 && (beforeLimit = currentLimit - codepointCount) <= 100) {
                    if (beforeLimit < -9999) {
                        beforeLimit = -9999;
                    }
                    captionLimitView.setText(LocaleController.formatNumber(beforeLimit, ','), captionLimitView.getVisibility() == View.VISIBLE);
                    if (captionLimitView.getVisibility() != View.VISIBLE) {
                        captionLimitView.setVisibility(View.VISIBLE);
                        captionLimitView.setAlpha(0);
                        captionLimitView.setScaleX(0.5f);
                        captionLimitView.setScaleY(0.5f);
                    }
                    captionLimitView.animate().setListener(null).cancel();
                    captionLimitView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(100).start();
                    if (beforeLimit < 0) {
                        sendButtonEnabledLocal = false;
                        ThemeBind.textColor(captionLimitView, Theme.key_text_RedRegular, ChatAttachAlert.this.resourcesProvider);
                    } else {
                        ThemeBind.textColor(captionLimitView, Theme.key_windowBackgroundWhiteGrayText, ChatAttachAlert.this.resourcesProvider);
                    }
                    topCaptionLimitView.setText(LocaleController.formatNumber(beforeLimit, ','), false);
                    topCaptionLimitView.setAlpha(1.0f);
                } else {
                    captionLimitView.animate().alpha(0).scaleX(0.5f).scaleY(0.5f).setDuration(100).setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            captionLimitView.setVisibility(View.GONE);
                        }
                    });
                    topCaptionLimitView.setAlpha(0.0f);
                }

                if (sendButtonEnabled != sendButtonEnabledLocal) {
                    sendButtonEnabled = sendButtonEnabledLocal;
                    writeButton.invalidate();
                }

                if (!captionAbove) {
                    showAiButton(commentTextView.getEditText().getLineCount() > 2 && !TextUtils.isEmpty(commentTextView.getText().toString().trim()));
                }
                checkIsEphemeralMessage(true);
            }
        });
        captionContainer.addView(commentTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT, 0, 0, 84, 0));
        captionContainer.setClipChildren(false);
        frameLayout2.setClipChildren(false);
        commentTextView.setClipChildren(false);

        topCommentContainer.setPadding(dp(10), dp(2), dp(10), dp(10));
        topCommentContainer.setWillNotDraw(false);
        topCommentTextView = new EditTextEmoji(context, sizeNotifierFrameLayout, null, EditTextEmoji.STYLE_DIALOG, true, resourcesProvider) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (!enterCommentEventSent) {
                    if (ev.getX() > topCommentTextView.getEditText().getLeft() && ev.getX() < topCommentTextView.getEditText().getRight()
                            && ev.getY() > topCommentTextView.getEditText().getTop() && ev.getY() < topCommentTextView.getEditText().getBottom()) {
                        makeFocusable(topCommentTextView.getEditText(), true);
                    } else {
                        makeFocusable(topCommentTextView.getEditText(), false);
                    }
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            protected void onEmojiKeyboardUpdate() {
                super.onEmojiKeyboardUpdate();
                syncInAppKeyboard();
            }

            @Override
            protected void onWaitingForKeyboard() {
                super.onWaitingForKeyboard();
                inAppKeyboardWaitsForIme = true;
            }

            @Override
            protected void onLineCountChanged(int oldLineCount, int newLineCount) {
                super.onLineCountChanged(oldLineCount, newLineCount);
                updatedTopCaptionHeight();
                if (captionAbove) {
                    showAiButton(newLineCount > 2 && !TextUtils.isEmpty(getEditText().getText().toString().trim()));
                }
            }

            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                updatedTopCaptionHeight();
            }

            @Override
            protected void extendActionMode(ActionMode actionMode, Menu menu) {
                if (baseFragment instanceof ChatActivity) {
                    ChatActivity.fillActionModeMenu(menu, ((ChatActivity) baseFragment).getCurrentEncryptedChat(), true, true);
                }
                super.extendActionMode(actionMode, menu);
            }

            @Override
            protected void createEmojiView() {
                super.createEmojiView();
                EmojiView emojiView = getEmojiView();
                if (emojiView != null) {
                    emojiView.shouldLightenBackground = false;
                    emojiView.fixBottomTabContainerTranslation = false;
                    emojiView.setShouldDrawBackground(false);
                    emojiView.setBottomInset(getSafeInsetBottom());
                }
            }
        };
        topCommentTextView.includeNavigationBar = true;
        topCommentTextView.setKeyboardHost(emojiKeyboardHost);
        topCommentTextView.getEditText().addTextChangedListener(new TextWatcher() {

            private boolean processChange;
            private boolean wasEmpty;

            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {

            }

            @Override
            public void onTextChanged(CharSequence charSequence, int start, int before, int count) {
                if ((count - before) >= 1) {
                    processChange = true;
                }
                if (mentionContainer == null) {
                    createMentionsContainer();
                }
                if (mentionContainer.getAdapter() != null) {
                    mentionContainer.setReversed(true);
                    mentionContainer.getAdapter().searchUsernameOrHashtag(charSequence, topCommentTextView.getEditText().getSelectionStart(), null, false, false);
                    updateCommentTextViewPosition();
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
                if (wasEmpty != TextUtils.isEmpty(editable)) {
                    if (currentAttachLayout != null) {
                        currentAttachLayout.onSelectedItemsCountChanged(currentAttachLayout.getSelectedItemsCount());
                    }
                    wasEmpty = !wasEmpty;
                }
                if (processChange) {
                    ImageSpan[] spans = editable.getSpans(0, editable.length(), ImageSpan.class);
                    for (int i = 0; i < spans.length; i++) {
                        editable.removeSpan(spans[i]);
                    }
                    Emoji.replaceEmoji(editable, topCommentTextView.getEditText().getPaint().getFontMetricsInt(), false);
                    processChange = false;
                }
                int beforeLimit;
                codepointCount = Character.codePointCount(editable, 0, editable.length());
                animatorCaptionNotEmpty.setValue(codepointCount > 0, true);
                boolean sendButtonEnabledLocal = true;
                if (currentLimit > 0 && (beforeLimit = currentLimit - codepointCount) <= 100) {
                    if (beforeLimit < -9999) {
                        beforeLimit = -9999;
                    }
                    topCaptionLimitView.setText(LocaleController.formatNumber(beforeLimit, ','), topCaptionLimitView.getVisibility() == View.VISIBLE);
                    if (topCaptionLimitView.getVisibility() != View.VISIBLE) {
                        topCaptionLimitView.setVisibility(View.VISIBLE);
                        topCaptionLimitView.setAlpha(0);
                        topCaptionLimitView.setScaleX(0.5f);
                        topCaptionLimitView.setScaleY(0.5f);
                    }
                    topCaptionLimitView.animate().setListener(null).cancel();
                    topCaptionLimitView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(100).start();
                    if (beforeLimit < 0) {
                        sendButtonEnabledLocal = false;
                        ThemeBind.textColor(topCaptionLimitView, Theme.key_text_RedRegular, ChatAttachAlert.this.resourcesProvider);
                    } else {
                        ThemeBind.textColor(topCaptionLimitView, Theme.key_windowBackgroundWhiteGrayText, ChatAttachAlert.this.resourcesProvider);
                    }
                    captionLimitView.setText(LocaleController.formatNumber(beforeLimit, ','), false);
                    captionLimitView.setAlpha(1.0f);
                } else {
                    topCaptionLimitView.animate().alpha(0).scaleX(0.5f).scaleY(0.5f).setDuration(100).setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            topCaptionLimitView.setVisibility(View.GONE);
                        }
                    });
                    captionLimitView.setAlpha(0.0f);
                }

                if (sendButtonEnabled != sendButtonEnabledLocal) {
                    sendButtonEnabled = sendButtonEnabledLocal;
                    writeButton.invalidate();
                }

                if (!captionLimitBulletinShown && !MessagesController.getInstance(currentAccount).premiumFeaturesBlocked() && !UserConfig.getInstance(currentAccount).isPremium() && codepointCount > MessagesController.getInstance(currentAccount).config.captionLengthLimitDefault.get() && codepointCount < MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get()) {
                    captionLimitBulletinShown = true;
                    showCaptionLimitBulletin(parentFragment);
                }

                if (captionAbove) {
                    showAiButton(topCommentTextView.getEditText().getLineCount() > 2 && !TextUtils.isEmpty(topCommentTextView.getText().toString().trim()));
                }
                checkIsEphemeralMessage(true);
            }
        });
        topCommentTextView.getEditText().setPadding(0, dp(9), 0, dp(9));
        topCommentTextView.getEditText().setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.CENTER_VERTICAL, 48, 0, 96, 0));
        topCommentTextView.getEditText().setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        topCommentTextView.getEmojiButton().setLayoutParams(LayoutHelper.createFrame(40, 40, Gravity.BOTTOM | Gravity.LEFT, 0, 0, 0, 0));
        topCommentTextView.setHint(getString("AddCaption", R.string.AddCaption));
        topCommentContainer.addView(topCommentTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL));
        topCommentContainer.setAlpha(0.0f);
        topCommentContainer.setVisibility(View.GONE);

        commentTextView.addView(moveCaptionButton, LayoutHelper.createFrame(40, 40, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, 0, 4));

        BlurredBackgroundDrawable drawable2 = iBlur3FactoryLiquidGlass.create(topCommentContainer, BlurredBackgroundProviderImpl.inputFieldDialogActivity(resourcesProvider));
        drawable2.setRadius(dp(22));
        drawable2.setPadding(dp(7));
        topCommentContainer.setBackground(drawable2);
        topCommentContainer.setPadding(dp(11), dp(9), dp(11), dp(9));

        topCaptionLimitView = new AnimatedTextView(context);
        topCaptionLimitView.setScaleProperty(0.6f);
        topCaptionLimitView.setVisibility(View.GONE);
        topCaptionLimitView.setTextSize(dp(15));
        ThemeBind.textColor(topCaptionLimitView, Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
        topCaptionLimitView.setTypeface(AndroidUtilities.bold());
        topCaptionLimitView.setGravity(Gravity.CENTER);
        topCaptionLimitView.setAllowCancel(true);
        topCommentContainer.addView(topCaptionLimitView, LayoutHelper.createFrame(56, 20, Gravity.TOP | Gravity.RIGHT, 3, 45, 3, 0));

        topCommentMoveButton = new ImageView(context);
        topCommentMoveButton.setScaleType(ImageView.ScaleType.CENTER);
        topCommentMoveButton.setImageResource(R.drawable.menu_link_below);
        ThemeBind.colorFilter(topCommentMoveButton, Theme.key_chat_messagePanelIcons, resourcesProvider, PorterDuff.Mode.SRC_IN);
        topCommentTextView.addView(topCommentMoveButton, LayoutHelper.createFrame(40, 40, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, 60, 0));
        topCommentMoveButton.setOnClickListener(v -> {
            if (captionAbove) {
                toggleCaptionAbove();
            }
        });

        topAiButton = new ImageView(context);
        topAiButton.setImageDrawable(topAiButtonIcon = new AiButtonDrawable(context));
        topAiButton.setScaleType(ImageView.ScaleType.CENTER);
        ThemeBind.colorFilter(topAiButton, Theme.key_glass_defaultIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        ThemeBind.selectorBackground(topAiButton, Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector), Theme.RIPPLE_MASK_CIRCLE_20DP, dp(16)), null, ThemeBind.of(Theme.key_listSelector), resourcesProvider);
        topCommentContainer.addView(topAiButton, LayoutHelper.createFrame(44, 44, Gravity.BOTTOM | Gravity.RIGHT, 0, 1, 0, 0));
        topAiButton.setContentDescription(getString(R.string.AIEditor));
        ScaleStateListAnimator.apply(topAiButton);
        topAiButton.setOnClickListener(v -> {
            if (topCommentTextView == null) return;
            MessagesController.getGlobalMainSettings().edit().putInt("aihintshown", 3).apply();
            new AIEditorAlert(getContext(), resourcesProvider)
                .setText(topCommentTextView.getText())
                .setOnUse(text -> {
                    topCommentTextView.setText(text);
                    topCommentTextView.setSelection(text.length(), text.length());
                })
                .setOnSend(dialogId, editingMessageObject != null, (text, scheduleDate, scheduleRepeatPeriod, notify) -> {
                    topCommentTextView.setText(text);
                    topCommentTextView.setSelection(text.length(), text.length());
                    onWriteButtonPressed();
                })
                .show();
        });
        topAiButton.setVisibility(View.GONE);
        topAiButton.setAlpha(0.0f);
        topAiButton.setScaleX(0.6f);
        topAiButton.setScaleY(0.6f);

        writeButtonContainer = new FrameLayout(context) {
            @Override
            public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                if (currentAttachLayout == photoLayout) {
                    info.setText(LocaleController.formatPluralString("AccDescrSendPhotos", photoLayout.getSelectedItemsCount()));
                } else if (currentAttachLayout == documentLayout) {
                    info.setText(LocaleController.formatPluralString("AccDescrSendFiles", documentLayout.getSelectedItemsCount()));
                } else if (currentAttachLayout == audioLayout) {
                    info.setText(LocaleController.formatPluralString("AccDescrSendAudio", audioLayout.getSelectedItemsCount()));
                }
                info.setClassName(Button.class.getName());
                info.setLongClickable(true);
                info.setClickable(true);
            }
        };
        writeButtonContainer.setFocusable(true);
        writeButtonContainer.setFocusableInTouchMode(true);
        writeButtonContainer.setVisibility(View.INVISIBLE);
        writeButtonContainer.setScaleX(0.2f);
        writeButtonContainer.setScaleY(0.2f);
        writeButtonContainer.setAlpha(0.0f);
        writeButtonContainer.setClipChildren(false);
        writeButtonContainer.setClipToPadding(false);
        containerView.addView(writeButtonContainer, LayoutHelper.createFrame(110, 50, Gravity.RIGHT | Gravity.BOTTOM));

        writeButton = new ChatActivityEnterView.SendButton(context, R.drawable.send_plane_24, resourcesProvider) {
            @Override
            public boolean isOpen() {
                return true;
            }

            @Override
            public boolean isInScheduleMode() {
                return super.isInScheduleMode();
            }

            @Override
            public boolean isInactive() {
                return !sendButtonEnabled;
            }

            @Override
            public boolean shouldDrawBackground() {
                return true;
            }

            @Override
            public int getFillColor() {
                return getThemedColor(Theme.key_dialogFloatingButton);
            }
        };
        writeButton.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        writeButtonContainer.addView(writeButton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
        writeButton.setTranslationX(backgroundPaddingLeft);
        writeButton.setCircleSize(dp(52), dp(38));
        writeButton.setCirclePadding(dp(7), dp(6));
        writeButton.newCounterPos = true;
        writeButton.setOnClickListener(v -> {
            onWriteButtonPressed();
        });
        if (!articlePicker) writeButton.setOnLongClickListener(view -> openOriGramSendPreview(false, view));

        textPaint.setTextSize(dp(12));
        textPaint.setTypeface(AndroidUtilities.bold());

        selectedCountView = new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                String text = String.format("%d", Math.max(1, currentAttachLayout.getSelectedItemsCount()));
                int textSize = (int) Math.ceil(textPaint.measureText(text));
                int size = Math.max(dp(16) + textSize, dp(24));
                int cx = getMeasuredWidth() / 2;

                int color = getThemedColor(Theme.key_dialogRoundCheckBoxCheck);
                textPaint.setColor(ColorUtils.setAlphaComponent(color, (int) (Color.alpha(color) * (0.58 + 0.42 * sendButtonEnabledProgress))));
                paint.setColor(getThemedColor(Theme.key_dialogBackground));
                rect.set(cx - size / 2, 0, cx + size / 2, getMeasuredHeight());
                canvas.drawRoundRect(rect, dp(12), dp(12), paint);

                paint.setColor(getThemedColor(Theme.key_chat_attachCheckBoxBackground));
                rect.set(cx - size / 2 + dp(2), dp(2), cx + size / 2 - dp(2), getMeasuredHeight() - dp(2));
                canvas.drawRoundRect(rect, dp(10), dp(10), paint);

                canvas.drawText(text, cx - textSize / 2, dp(16.2f), textPaint);
            }
        };
        selectedCountView.setAlpha(0.0f);
        selectedCountView.setScaleX(0.2f);
        selectedCountView.setScaleY(0.2f);
//        containerView.addView(selectedCountView, LayoutHelper.createFrame(42, 24, Gravity.RIGHT | Gravity.BOTTOM, 0, 0, -8, 9));

        if (forceDarkTheme) {
            checkColors();
        }

        passcodeView = new PasscodeView(context);
        containerView.addView(passcodeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        BlurredBackgroundProvider colorProvider = new BlurredBackgroundProviderBuilder(resourcesProvider)
            .setBackgroundColor((r, isDark) -> {
                final float alpha = LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS) ? 0.85f : 0.76f;
                final int colorBg = Theme.getColor(isDark ? Theme.key_windowBackgroundGray : Theme.key_dialogBackgroundGray, r);
                final int colorTarget = Theme.getColor(Theme.key_windowBackgroundWhite, r);
                if (hasOverridenWebviewBackgroundColor) {
                    return //overridenWebviewBackgroundColor;
                             ColorUtils.blendARGB(colorTarget, overridenWebviewBackgroundColor, 0.75f);
                }

                return BlurredBackgroundProviderImpl.solveSrcColor(colorBg, colorTarget, alpha);
            })
            .setStrokeColorTop((r, isDark) -> hasOverridenWebviewBackgroundColor ? 0 : isDark ? 0x28FFFFFF : 0xFFFFFFFF)
            .setStrokeColorBottom((r, isDark) -> hasOverridenWebviewBackgroundColor ? 0 : isDark ? 0x14FFFFFF : 0xFFFFFFFF)
            .setShadowColor((r, isDark) -> {
                if (hasOverridenWebviewBackgroundColor) {
                    return AndroidUtilities.computePerceivedBrightness(overridenWebviewBackgroundColor) > 0.72f ? 0x20000000 : 0x40FFFFFF;
                }
                return isDark ? 0 : 0x20000000;
            })
            .setShadowLayer(dpf2(10 / 3f), 0, dpf2(2 / 3f))
            .setStrokeWidth(dpf2(1), dpf2(2 / 3f))
            .build();

        actionBar.setupGlass(iBlur3FactoryLiquidGlass, colorProvider);
        simpleActionBar.setupGlass(iBlur3FactoryLiquidGlass, colorProvider);
        // the buttons' glass is the sheet's, the menus are the simple screens' ones
        simpleActionBar.setMenuGlassColorProvider(BlurredBackgroundProviderImpl.simpleActionBar(resourcesProvider));
        if (photoLayout != null) {
            // the gallery's fast scroll on the glass of the header's buttons, with their rim
            photoLayout.gridView.getFastScroll().applyBlurDrawables(iBlur3FactoryLiquidGlass, colorProvider);
        }
        if (iBlur3SourceGlass != null && iBlur3SourceGlassFrosted != null) {
            // the menus go over from the glass of the buttons to frosted glass, as in the simple screens
            final GlassSourceCrossfade menuSource = new GlassSourceCrossfade(iBlur3SourceGlass, iBlur3SourceGlassFrosted);
            final BlurredBackgroundDrawableViewFactory menuFactory = new BlurredBackgroundDrawableViewFactory(menuSource, iBlur3SourceGlassFrosted, iBlur3SourceColor);
            menuFactory.setLiquidGlassEffectAllowed(true);
            menuFactory.setOutset(dp(48));
            menuFactory.setGlassEngine(glassEngine);
            simpleActionBar.setMenuGlass(menuFactory, menuSource);
        }
        animatorCurrentVisibleLayout.replace((long) LAYOUT_TYPE_PHOTO, false);

        glassEngine.setRoot(containerView);
        glassEngine.setGlassInvalidationListener(this::invalidateBlurCaptures);
        if (glassCaptureSourceCanvas != null) {
            // what moves under the glass is captured again in the frame it moved, by whatever moved it
            glassEngine.setCaptureSignatureWriter(this::writeCaptureSignature);
        }
    }

    private boolean hasOverridenWebviewBackgroundColor;
    private int overridenWebviewBackgroundColor;

    /** Whether a layout's own emoji panel (see {@link AttachAlertLayout#getOwnEmojiPanelView}) is this view. */
    private boolean isLayoutEmojiPanelView(View view) {
        for (AttachAlertLayout layout : layouts) {
            if (layout != null && layout.getOwnEmojiPanelView() == view) {
                return true;
            }
        }
        return false;
    }

    public boolean hasCaption() {
        if (photoLayout == null) {
            return false;
        }
        boolean hasCaption = false;
        HashMap<Object, Object> selectedPhotos = photoLayout.getSelectedPhotos();
        ArrayList<Object> selectedPhotosOrder = photoLayout.getSelectedPhotosOrder();
        if (!selectedPhotos.isEmpty()) {
            for (int i = 0; i < Math.ceil(selectedPhotos.size() / 10f); ++i) {
                int count = Math.min(10, selectedPhotos.size() - (i * 10));
                long group_id = Utilities.random.nextLong();
                for (int a = 0; a < count; a++) {
                    if (i * 10 + a >= selectedPhotosOrder.size()) {
                        continue;
                    }
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) selectedPhotos.get(selectedPhotosOrder.get(i * 10 + a));
                    CharSequence caption = photoEntry.caption == null ? "" : photoEntry.caption.toString();
                    if (getCommentView() != null && TextUtils.isEmpty(caption) && a == 0) {
                        caption = getCommentView().getText().toString();
                    }
                    if (!TextUtils.isEmpty(caption)) {
                        if (hasCaption) return false;
                        hasCaption = true;
                    }
                }
            }
        }
        return hasCaption;
    }

    private void checkUi_attachButtonsVisibility() {
        if (buttonsRecyclerViewWrapper == null) {
            return;
        }
    }

    private void checkUi_writeButtonContainerY() {
        if (topCommentContainer == null || topCommentContainer.getVisibility() != View.VISIBLE || topCommentContainer.getAlpha() == 0) {
            writeButtonContainer.setTranslationY(0);
            writeButton.setAlpha(1f);
            return;
        }

        final float topCommentFactor = animatorCaptionAbove.getFloatValue();
        float alpha = Math.abs(lerp(-1f, 1f, topCommentFactor));
        alpha *= alpha * alpha * alpha;

        writeButton.setAlpha(alpha);
        writeButtonContainer.setTranslationY(lerp(0, (topCommentContainer.getTop() + topCommentContainer.getTranslationY()) - writeButtonContainer.getTop() + dp(8), CubicBezierInterpolator.EASE_BOTH.getInterpolation(topCommentFactor)));
    }

    public boolean isCaptionAbove() {
        return captionAbove && (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout);
    }

    @Override
    protected void onStart() {
        super.onStart();
        oriGramBackWindowStarted = true;
        if (supportsOriGramAttachmentBack()) {
            if (oriGramBackCleanup != null) oriGramBackCleanup.run();
            oriGramBackCleanup = OriGramSheetMotion.registerPredictiveBack(
                    getWindow(), baseFragment == null ? null : baseFragment.getParentActivity(),
                    this::createOriGramBackMotion, this::onBackPressed);
        }
        updateOriGramHostPriorityBack();

        Context context = getContext();
        if (context instanceof ContextWrapper && !(context instanceof LaunchActivity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (context instanceof LaunchActivity) {
            ((LaunchActivity) context).addOverlayPasscodeView(passcodeView);
        }
    }

    private void updateOriGramHostPriorityBack() {
        // A non-focusable attachment is above the host IME, but the Activity
        // still owns Android Back. Claim overlay priority only while the
        // expanded chat attachment owns navigation, not while typing in its
        // own search/caption or while a draft is minimized.
        final Activity owner = baseFragment == null ? null : baseFragment.getParentActivity();
        final boolean hostOwnsWindowFocus = getWindow() != null
                && (getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0;
        // Without an IME the established Activity animation callback is
        // sufficient. Only compete with the IME while the host owns input.
        final boolean needed = oriGramBackWindowStarted && !isDismissed()
                && isOriGramChatAttachment() && !isFocusable() && hostOwnsWindowFocus
                && !oriGramAttachmentMinimized && owner instanceof LaunchActivity
                && (oriGramChatKeyboardMode || isOriGramHostImeVisible());
        if (!needed) {
            if (oriGramHostPriorityBackCleanup != null) {
                oriGramHostPriorityBackCleanup.run();
                oriGramHostPriorityBackCleanup = null;
            }
        } else if (oriGramHostPriorityBackCleanup == null) {
            oriGramHostPriorityBackCleanup = OriGramSheetMotion.registerActivityOverlayBack(owner,
                    this::createOriGramBackMotion, this::onBackPressed);
        }
    }

    private void refreshOriGramHostPriorityBack() {
        if (oriGramHostPriorityBackCleanup != null) {
            oriGramHostPriorityBackCleanup.run();
            oriGramHostPriorityBackCleanup = null;
        }
        updateOriGramHostPriorityBack();
    }

    @Override
    protected void onStop() {
        oriGramBackWindowStarted = false;
        updateOriGramHostPriorityBack();
        releaseMediaHeaderDrag();
        oriGramChipFollow.stop();
        if (oriGramBackCleanup != null) {
            oriGramBackCleanup.run();
            oriGramBackCleanup = null;
        }
        oriGramBackCloseTarget = Float.NaN;
        oriGramPredictiveDismissHint = false;
        super.onStop();

        Context context = getContext();
        if (context instanceof ContextWrapper && !(context instanceof LaunchActivity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (context instanceof LaunchActivity) {
            ((LaunchActivity) context).removeOverlayPasscodeView(passcodeView);
        }
    }

    private void onWriteButtonPressed() {
        if (editingMessageObject != null && editingMessageObject.needResendWhenEdit() && !ChatObject.canManageMonoForum(currentAccount, editingMessageObject.getDialogId())) {
            if (baseFragment instanceof ChatActivity) {
                final ChatActivity chatActivity = (ChatActivity) baseFragment;
                final MessageSuggestionParams params = chatActivity.messageSuggestionParams != null ?
                        chatActivity.messageSuggestionParams :
                        MessageSuggestionParams.of(editingMessageObject.messageOwner.suggested_post);

                if (!StarsController.isEnoughAmount(currentAccount, params.amount)) {
                    chatActivity.showSuggestionOfferForEditMessage(params);
                    return;
                }
            }
        }

        if (currentLimit - codepointCount < 0) {
            AndroidUtilities.shakeView(captionLimitView);
            AndroidUtilities.shakeView(topCaptionLimitView);
            try {
                writeButton.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            } catch (Exception ignored) {}

            if (!MessagesController.getInstance(currentAccount).premiumFeaturesBlocked() && MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get() > codepointCount) {
                showCaptionLimitBulletin(baseFragment);
            }
            return;
        }
        if (!articlePicker && editingMessageObject == null && baseFragment instanceof ChatActivity && ((ChatActivity) baseFragment).isInScheduleMode()) {
            trackScheduleDatePicker(AlertsCreator.createScheduleDatePickerDialog(getContext(), ((ChatActivity) baseFragment).getDialogId(), (notify, scheduleDate, scheduleRepeatPeriod) -> {
                if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                    sendPressed(notify, scheduleDate, 0, effectId, isCaptionAbove());
                } else {
                    if (!currentAttachLayout.sendSelectedItems(notify, scheduleDate, scheduleRepeatPeriod, 0, isCaptionAbove())) {
                        allowPassConfirmationAlert = true;
                        dismiss();
                    }
                }
            }, resourcesProvider));
        } else {
            if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                sendPressed(true, 0, 0, effectId, isCaptionAbove());
            } else {
                if (!currentAttachLayout.sendSelectedItems(true, 0, 0, effectId, isCaptionAbove())) {
                    allowPassConfirmationAlert = true;
                    dismiss();
                }
            }
        }
    }

    public void updateCommentTextViewPosition() {
        commentTextView.getLocationOnScreen(commentTextViewLocation);
        if (mentionContainer != null) {
            float y;
            final boolean above = (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) && captionAbove;
            if (above) {
                y = topCommentContainer.getY() - mentionContainer.getTop() + topCommentContainer.getMeasuredHeight() * topCommentContainer.getAlpha();
            } else {
                y = -commentTextView.getHeight() - keyboardMetrics.bottomPanelShift;
            }
            if (Math.abs(mentionContainer.getTranslationY() - y) > 0.5f) {
                mentionContainer.setTranslationY(y);
                mentionContainer.invalidate();
                if (photoLayout != null) {
                    photoLayout.checkCameraViewPosition();
                }
            }
        }
        checkUi_writeButtonContainerY();
    }

    public int getCommentTextViewTop() {
        return commentTextViewLocation[1];
    }

    // External pickers keep the text being edited as the caption, without this sheet's send-time limit check
    public boolean checkEditingCaptionLimit() {
        if (editingMessageObject == null || currentLimit - codepointCount >= 0) {
            return true;
        }
        if (!MessagesController.getInstance(currentAccount).premiumFeaturesBlocked() && MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get() > codepointCount) {
            BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider).createCaptionLimitBulletin(MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get(), () -> {
                dismiss(true);
                if (baseFragment != null) {
                    baseFragment.presentFragment(new PremiumPreviewFragment("caption_limit"));
                }
            }).show();
        } else {
            BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider).createErrorBulletin(getString(R.string.TooLongError), resourcesProvider).show();
        }
        return false;
    }

    private void showCaptionLimitBulletin(BaseFragment parentFragment) {
        if (!(parentFragment instanceof ChatActivity) || !ChatObject.isChannelAndNotMegaGroup(((ChatActivity) parentFragment).getCurrentChat())) {
            return;
        }

        BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider).createCaptionLimitBulletin(MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get(), () -> {
            dismiss(true);
            if (parentFragment != null) {
                parentFragment.presentFragment(new PremiumPreviewFragment("caption_limit"));
            }
        }).show();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (baseFragment != null) {
            AndroidUtilities.setLightStatusBar(this, baseFragment.isLightStatusBar());
        }
    }

    private boolean isLightStatusBar() {
        int color = getThemedColor(forceDarkTheme ? Theme.key_voipgroup_listViewBackground : Theme.key_dialogBackground);
        return ColorUtils.calculateLuminance(color) > 0.7f;
    }

    public void onLongClickBotButton(TLGen_AttachMenuBot attachMenuBot, TLGen_User currentUser) {
        String botName = attachMenuBot != null ? attachMenuBot.short_name : UserObject.getUserName(currentUser);
        String description;
        TLGen_AttachMenuBot currentBot = null;
        for (TLGen_AttachMenuBot bot : MediaDataController.getInstance(currentAccount).getAttachMenuBots().bots) {
            if (bot.bot_id == currentUser.id) {
                currentBot = bot;
                break;
            }
        }
        description = LocaleController.formatString("BotRemoveFromMenu", R.string.BotRemoveFromMenu, botName);
        new AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.BotRemoveFromMenuTitle))
                .setMessage(AndroidUtilities.replaceTags(attachMenuBot != null ? description : LocaleController.formatString("BotRemoveInlineFromMenu", R.string.BotRemoveInlineFromMenu, botName)))
                .setPositiveButton(getString("OK", R.string.OK), (dialogInterface, i) -> {
                    if (attachMenuBot != null) {
                        TLMethod_messages_toggleBotInAttachMenu req = new TLMethod_messages_toggleBotInAttachMenu();
                        req.bot = MessagesController.getInstance(currentAccount).getInputUser(currentUser);
                        req.enabled = false;
                        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            MediaDataController.getInstance(currentAccount).loadAttachMenuBots(false, true);
                            if (currentAttachLayout == botAttachLayouts.get(attachMenuBot.bot_id)) {
                                showLayout(photoLayout);
                            }
                        }), ConnectionsManager.RequestFlagInvokeAfter | ConnectionsManager.RequestFlagFailOnServerErrors);
                    } else {
                        MediaDataController.getInstance(currentAccount).removeInline(currentUser.id);
                    }
                })
                .setNegativeButton(getString("Cancel", R.string.Cancel), null)
                .show();
    }

    // Experimental bottom-first navigation for the regular chat attachment sheet.
    private FrameLayout oriGramTabsCapsule;
    private ImageView oriGramBottomCamera, oriGramBottomMore;
    private TextView oriGramBottomAlbum;
    private boolean oriGramFullscreenAlbumMode;

    private boolean useOriGramBottomPicker() {
        return isOriGramChatAttachment() && !isPollAttach && editingMessageObject == null;
    }

    private boolean useOriGramBottomGalleryActions() {
        return useOriGramBottomPicker() && typeButtonsAvailable && photoLayout != null
                && currentAttachLayout == photoLayout && nextAttachLayout == null
                && photoLayout.getSelectedItemsCount() == 0 && !menuShowed
                && (frameLayout2 == null || frameLayout2.getTag() == null);
    }

    private ImageView createOriGramPickerAction(Context context, int icon, CharSequence label, int gravity) {
        ImageView view = new ImageView(context);
        view.setImageResource(icon);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setColorFilter(getThemedColor(Theme.key_dialogTextBlack));
        view.setContentDescription(label);
        view.setBackground(iBlur3FactoryLiquidGlass.create(view, BlurredBackgroundProviderImpl.mainTabs(resourcesProvider))
                .setRadius(dp(28)));
        view.setVisibility(View.GONE);
        buttonsRecyclerViewWrapper.addView(view, LayoutHelper.createFrame(56, 56, gravity | Gravity.CENTER_VERTICAL, 7, 0, 7, 0));
        return view;
    }

    private void updateOriGramBottomPickerActions() {
        if (oriGramTabsCapsule == null || oriGramBottomCamera == null || oriGramBottomMore == null || oriGramBottomAlbum == null) return;
        final boolean gallery = useOriGramBottomGalleryActions();
        final boolean album = gallery && oriGramFullscreenAlbumMode;
        updateOriGramBottomAlbum(album);
        final boolean camera = gallery && photoLayout.hasHeaderCamera() && (photosEnabled || videosEnabled);
        final boolean more = useOriGramBottomPicker() && typeButtonsAvailable
                && (gallery && (photosEnabled || videosEnabled) || buttonsAdapter != null && buttonsAdapter.hasOverflowBots());
        final int left = camera ? dp(60) : 0, right = more ? dp(60) : 0;
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) oriGramTabsCapsule.getLayoutParams();
        if (lp.leftMargin != left || lp.rightMargin != right) {
            lp.leftMargin = left;
            lp.rightMargin = right;
            oriGramTabsCapsule.setLayoutParams(lp);
        }
        if (oriGramBottomCamera.getVisibility() != (camera ? View.VISIBLE : View.GONE))
            oriGramBottomCamera.setVisibility(camera ? View.VISIBLE : View.GONE);
        if (oriGramBottomMore.getVisibility() != (more ? View.VISIBLE : View.GONE))
            oriGramBottomMore.setVisibility(more ? View.VISIBLE : View.GONE);
        final int color = getThemedColor(Theme.key_dialogTextBlack);
        oriGramBottomCamera.setColorFilter(color);
        oriGramBottomMore.setColorFilter(color);
    }

    /** In fullscreen the gallery owns the centre pill; keep the two side actions in place. */
    private void updateOriGramBottomAlbum(boolean album) {
        if (oriGramBottomAlbum == null || buttonsRecyclerView == null) return;
        if (album && photoLayout != null) {
            final CharSequence title = photoLayout.getHeaderSpec().title;
            final CharSequence label = (TextUtils.isEmpty(title) ? getString(R.string.ChatGallery) : title) + "  \u25BE";
            if (!TextUtils.equals(oriGramBottomAlbum.getText(), label)) {
                oriGramBottomAlbum.setText(label);
                oriGramBottomAlbum.setContentDescription(TextUtils.isEmpty(title) ? getString(R.string.ChatGallery) : title);
            }
            oriGramBottomAlbum.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        }
        final int albumVisibility = album ? View.VISIBLE : View.GONE;
        if (oriGramBottomAlbum.getVisibility() != albumVisibility) {
            oriGramBottomAlbum.setVisibility(albumVisibility);
        }
        final int tabsVisibility = album ? View.INVISIBLE : View.VISIBLE;
        if (buttonsRecyclerView.getVisibility() != tabsVisibility) {
            buttonsRecyclerView.setVisibility(tabsVisibility);
        }
    }

    private void openOriGramPickerMore(View anchor) {
        if (!useOriGramBottomPicker() || buttonsAdapter == null) return;
        final ItemOptions options = ItemOptions.makeOptions(containerView, resourcesProvider, anchor, false, true)
                .setMenuOverlay(getHeaderMenuOverlay(), new OriGramPickerMenuHost(anchor));
        if (useOriGramBottomGalleryActions() && selectedMenuItem != null && selectedMenuItem.getPopupLayout() != null) {
            selectedMenuItem.prepareSubMenu();
            options.addFrom(selectedMenuItem.getPopupLayout(), actionBar.getActionBarMenuOnItemClick());
        }
        for (TLGen_AttachMenuBot bot : buttonsAdapter.attachMenuBots) {
            TLGen_User user = MessagesController.getInstance(currentAccount).getUser(bot.bot_id);
            if (user != null) options.addBot(bot, () -> openOriGramPickerBot(bot, user), () -> onLongClickBotButton(bot, user));
        }
        if (buttonsAdapter.hasOverflowInlineBots()) {
            for (TLGen_TopPeer peer : MediaDataController.getInstance(currentAccount).inlineBots) {
                TLGen_User user = MessagesController.getInstance(currentAccount).getUser(peer.peer.user_id);
                if (user != null) options.addChecked(false, UserObject.getUserName(user),
                        () -> openOriGramPickerBot(null, user), () -> onLongClickBotButton(null, user));
            }
        }
        options.show();
    }

    private void openOriGramPickerBot(TLGen_AttachMenuBot bot, TLGen_User user) {
        if (destroyed || user == null) return;
        if (bot != null) {
            if (bot.inactive) {
                WebAppDisclaimerAlert.show(getContext(), (allowSendMessage) -> {
                    TLMethod_messages_toggleBotInAttachMenu botRequest = new TLMethod_messages_toggleBotInAttachMenu();
                    botRequest.bot = MessagesController.getInstance(currentAccount).getInputUser(bot.bot_id);
                    botRequest.enabled = true;
                    botRequest.write_allowed = true;
                    ConnectionsManager.getInstance(currentAccount).sendRequest(botRequest, (response2, error2) -> AndroidUtilities.runOnUIThread(() -> {
                        bot.inactive = bot.side_menu_disclaimer_needed = false;
                        showBotLayout(bot.bot_id, true);
                        MediaDataController.getInstance(currentAccount).updateAttachMenuBotsInCache();
                    }), ConnectionsManager.RequestFlagInvokeAfter | ConnectionsManager.RequestFlagFailOnServerErrors);
                }, null, null);
            } else {
                showBotLayout(bot.bot_id, true);
            }
        } else {
            delegate.didSelectBot(user);
            dismiss();
        }
    }

    boolean openOriGramPickerAlbumMenu(View anchor, ActionBarPopupWindow.ActionBarPopupWindowLayout content) {
        if (!useOriGramBottomGalleryActions() || anchor == null || content == null) return false;
        final SimpleActionBarMenuOverlay overlay = getHeaderMenuOverlay();
        if (overlay == null) return false;
        overlay.open(new OriGramPickerMenuHost(anchor), content);
        return true;
    }

    void closeOriGramPickerAlbumMenu() {
        if (headerMenuOverlay != null && headerMenuOverlay.isOpened()) headerMenuOverlay.close(true);
    }

    private final class OriGramPickerMenuHost implements org.telegram.ui.ActionBar.MenuOverlayHost {
        private final View anchor;
        private SimpleActionBarMenuOverlay overlay;
        OriGramPickerMenuHost(View anchor) { this.anchor = anchor; }
        @Override public View getMenuHostView() { return anchor; }
        @Override public BlurredBackgroundDrawable createMenuGlass(View owner) { return simpleActionBar.createMenuGlass(owner); }
        @Override public org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider getMenuGlassColorProvider() { return simpleActionBar.getMenuGlassColorProvider(); }
        @Override public org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider getButtonsGlassColorProvider() { return BlurredBackgroundProviderImpl.mainTabs(resourcesProvider); }
        @Override public int getButtonsGlassBackgroundColor() { return simpleActionBar.getButtonsGlassBackgroundColor(); }
        @Override public boolean hasMenuGlassStroke() { return simpleActionBar.hasMenuGlassStroke(); }
        @Override public void setMenuGlassFrostedProgress(float progress) {}
        @Override public boolean getMenuItemGlassRect(ActionBarMenuItem item, RectF out) {
            out.set(0, 0, anchor.getWidth(), anchor.getHeight());
            return true;
        }
        @Override public View getMenuView() { return anchor; }
        @Override public void setMenuOverlay(SimpleActionBarMenuOverlay overlay, ActionBarMenuItem item) { this.overlay = overlay; }
        @Override public SimpleActionBarMenuOverlay getOpenMenuOverlay() { return overlay; }
        @Override public Theme.ResourcesProvider getMenuResourcesProvider() { return resourcesProvider; }
        @Override public boolean isMenuFromPillBelow() { return true; }
        @Override public float getMenuAnchorCornerRadius() { return dp(28); }
        @Override public boolean keepsButtonGlassUnderMenu() { return true; }
    }

    public boolean usesSharedAttachmentSheet() {
        return articlePicker || isOriGramChatAttachment();
    }

    public boolean isOriGramChatAttachment() {
        return !articlePicker && baseFragment instanceof ChatActivity && avatarPicker == 0
                && !storyMediaPicker && !isPhotoPicker && !isSoundPicker && !isStickerMode;
    }

    private boolean oriGramClosingHeaderMenuGesture;
    private final int[] oriGramMenuTouchOrigin = new int[2];
    private boolean oriGramClosingChatMenuGesture;
    private boolean oriGramChatInputGesture;
    private View oriGramComposerTapTarget, oriGramDeferredComposerTarget;
    private boolean oriGramComposerTapCancelled;
    private float oriGramComposerTapX, oriGramComposerTapY;
    private float oriGramChatInputDownX, oriGramChatInputDownY;
    private boolean oriGramChatKeyboardMode, oriGramChatKeyboardSeen, oriGramChatKeyboardClosing;
    private long oriGramChatKeyboardStarted;
    private float oriGramChatKeyboardProgress, oriGramChatKeyboardDockTop;
    private float oriGramComposerRestInset, oriGramRestClipBottom;
    private boolean oriGramAttachmentMinimized, oriGramMinimizedChipGesture, oriGramMinimizedChipSwipe;
    private final OriGramGestureFollow oriGramChipFollow = new OriGramGestureFollow(1f, .001f, this::drawOriGramChipProgress);

    private void drawOriGramChipProgress(float progress) {
        if (oriGramAttachmentMinimized && oriGramMinimizedChipSwipe && oriGramMinimizedInputIsland != null) {
            oriGramMinimizedInputIsland.setOriGramMediaBumpDragProgress(progress);
            positionOriGramMinimizedChip();
        }
    }
    private Runnable oriGramBackCleanup, oriGramHostPriorityBackCleanup;
    private boolean oriGramBackWindowStarted;
    private float oriGramBackCloseTarget = Float.NaN;
    private boolean oriGramPredictiveDismissHint;
    private boolean oriGramGalleryMinimizing, oriGramGalleryExpanding;
    private ChatAttachAlertPollLayout oriGramFormDraftTransferred;
    private final java.util.HashSet<AttachAlertLayout> oriGramDraftReservations = new java.util.HashSet<>();
    // UI thread only. Weak picker keys do not pin windows or activities.
    private static final java.util.WeakHashMap<ChatAttachAlert, String> oriGramDraftReservationHosts =
            new java.util.WeakHashMap<>();
    private static final java.util.HashMap<String, Integer> oriGramUnsupportedDraftCounts = new java.util.HashMap<>();
    // Detached drafts belong to a chat/topic, not to the current attachment window.
    private static final java.util.HashMap<String, java.util.ArrayList<OriGramAttachmentDraft>> oriGramChatMediaDrafts = new java.util.HashMap<>();
    private static long newOriGramAttachmentDraftId() {
        long id;
        do {
            id = java.util.UUID.randomUUID().getLeastSignificantBits() & Long.MAX_VALUE;
        } while (id == 0);
        return id;
    }

    // File-free forms, Telegram contacts and unedited MediaStore selections are disk-backed.
    // These maps are UI-thread owned. The token invalidates in-flight loads on logout.
    private static final java.util.HashSet<String> oriGramDiskLoaded = new java.util.HashSet<>();
    private static final java.util.HashMap<String, java.util.WeakHashMap<ChatActivity, Boolean>>
            oriGramDiskLoading = new java.util.HashMap<>();
    private static final java.util.HashMap<String, Long> oriGramDiskRetryAfter = new java.util.HashMap<>();
    private static final int ORIGRAM_INACTIVE_DRAFT_CACHE = 12;
    private static final java.util.LinkedHashSet<String> oriGramInactiveDraftKeys = new java.util.LinkedHashSet<>();
    private static final java.util.HashMap<String, java.util.WeakHashMap<ChatActivity, Boolean>>
            oriGramDraftHosts = new java.util.HashMap<>();

    // UI-owned locks prevent a pending management transaction from racing
    // with an editor or resurrecting a deleted row from a header callback.
    private static final class OriGramManagementDelete {
        final java.util.Map<Long, String> ids = new java.util.HashMap<>();
        final java.util.WeakHashMap<ChatActivity, Boolean> waiting = new java.util.WeakHashMap<>();
    }
    private static final java.util.HashMap<String, OriGramManagementDelete> oriGramManagementDeleting =
            new java.util.HashMap<>();

    static boolean isOriGramManagementDeleting(String key, long id) {
        OriGramManagementDelete pending = oriGramManagementDeleting.get(key);
        return pending != null && pending.ids.containsKey(id);
    }

    public static void retainOriGramDraftCache(String key, ChatActivity host) {
        if (key == null || host == null) return;
        oriGramInactiveDraftKeys.remove(key);
        oriGramDraftHosts.computeIfAbsent(key, k -> new java.util.WeakHashMap<>()).put(host, Boolean.TRUE);
    }

    private static boolean hasOriGramDraftHost(String key) {
        java.util.WeakHashMap<ChatActivity, Boolean> hosts = oriGramDraftHosts.get(key);
        if (hosts == null) return false;
        if (!hosts.isEmpty()) return true;
        oriGramDraftHosts.remove(key);
        return false;
    }

    private static boolean canEvictOriGramDraftHeaders(String key) {
        if (hasOriGramDraftHost(key) || oriGramPendingDraftReplacements.containsKey(key)
                || oriGramManagementDeleting.containsKey(key)) return false;
        java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts == null) return true;
        for (OriGramAttachmentDraft draft : drafts) {
            if (!draft.diskCommitted || draft.savingAssets || draft.loadingContent
                    || draft.preparingWorkingCopy || draft.hasContent()) return false;
        }
        return true;
    }

    private static void trimOriGramDraftCache() {
        java.util.Iterator<String> iterator = oriGramInactiveDraftKeys.iterator();
        while (oriGramInactiveDraftKeys.size() > ORIGRAM_INACTIVE_DRAFT_CACHE && iterator.hasNext()) {
            String key = iterator.next();
            if (!canEvictOriGramDraftHeaders(key)) continue;
            iterator.remove();
            oriGramChatMediaDrafts.remove(key);
            oriGramDiskLoaded.remove(key);
            oriGramDiskLoading.remove(key);
            oriGramDiskRetryAfter.remove(key);
            oriGramUnsupportedDraftCounts.remove(key);
        }
    }

    private static void touchOriGramInactiveDraftKey(String key) {
        if (key == null || hasOriGramDraftHost(key)) return;
        oriGramInactiveDraftKeys.remove(key);
        oriGramInactiveDraftKeys.add(key);
        trimOriGramDraftCache();
    }

    public static void loadOriGramAttachmentDrafts(String key, ChatActivity chat) {
        if (key == null) return;
        OriGramManagementDelete deleting = oriGramManagementDeleting.get(key);
        if (deleting != null) {
            deleting.waiting.put(chat, Boolean.TRUE);
            return;
        }
        if (oriGramDiskLoaded.contains(key)) return;
        Long retry = oriGramDiskRetryAfter.get(key);
        if (retry != null && android.os.SystemClock.elapsedRealtime() < retry) return;
        final int account;
        try {
            final String[] parts = key.split(":", -1);
            if (parts.length != 5) return;
            account = Integer.parseInt(parts[0]);
            if (!UserConfig.getInstance(account).isClientActivated()
                    || UserConfig.getInstance(account).getClientUserId() != Long.parseLong(parts[1])) return;
        } catch (RuntimeException error) {
            return;
        }
        java.util.WeakHashMap<ChatActivity, Boolean> waiting = oriGramDiskLoading.get(key);
        if (waiting != null) {
            waiting.put(chat, Boolean.TRUE);
            return;
        }
        final java.util.WeakHashMap<ChatActivity, Boolean> token = new java.util.WeakHashMap<>();
        token.put(chat, Boolean.TRUE);
        oriGramDiskLoading.put(key, token);
        // Remember identities already owned by the UI. A delete or editor
        // handoff while this query is in flight must win over its old rows.
        final java.util.Set<Long> knownAtStart = oriGramOpenedDraftIds(key);
        java.util.ArrayList<OriGramAttachmentDraft> known = oriGramChatMediaDrafts.get(key);
        if (known != null) {
            for (OriGramAttachmentDraft draft : known) knownAtStart.add(draft.info.id);
        }
        OriGramDraftDiskQueue.loadHeaders(key, entries -> {
            if (oriGramDiskLoading.get(key) != token) return;
            oriGramDiskLoading.remove(key);
            if (entries == null) {
                oriGramDiskRetryAfter.put(key, android.os.SystemClock.elapsedRealtime() + 5000L);
                touchOriGramInactiveDraftKey(key);
                return;
            }
            oriGramDiskRetryAfter.remove(key);
            oriGramDiskLoaded.add(key);
            int unsupported = 0;
            for (OriGramAttachmentDraftStore.Header header : entries) {
                if (!OriGramDraftDiskQueue.supportsKind(header.kind)) unsupported++;
            }
            if (unsupported == 0) oriGramUnsupportedDraftCounts.remove(key);
            else oriGramUnsupportedDraftCounts.put(key, unsupported);
            final java.util.ArrayList<OriGramAttachmentDraft> existing = oriGramChatMediaDrafts.get(key);
            final java.util.Set<Long> opened = oriGramOpenedDraftIds(key);
            java.util.ArrayList<OriGramAttachmentDraft> restored = OriGramDraftHeaderMerge.merge(
                    entries, header -> header.id, existing, draft -> draft.info.id,
                    knownAtStart, opened, header -> {
                        if (!OriGramDraftDiskQueue.supportsKind(header.kind)) return null;
                        OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
                        draft.info = new OriGramAttachmentDraftInfo(header.id, header.kind, header.count, header.title);
                        draft.diskCommitted = true;
                        return draft;
                    });
            if (restored.isEmpty()) oriGramChatMediaDrafts.remove(key);
            else oriGramChatMediaDrafts.put(key, restored);
            for (ChatActivity target : new java.util.ArrayList<>(token.keySet())) {
                if (target != null) target.refreshOriGramAttachmentDrafts();
            }
            touchOriGramInactiveDraftKey(key);
        });
    }

    private static java.util.Set<Long> oriGramOpenedDraftIds(String key) {
        java.util.Set<Long> ids = new java.util.HashSet<>();
        java.util.WeakHashMap<ChatActivity, Boolean> hosts = oriGramDraftHosts.get(key);
        if (hosts != null) {
            java.util.ArrayList<OriGramAttachmentDraftInfo> infos = new java.util.ArrayList<>();
            for (ChatActivity host : new java.util.ArrayList<>(hosts.keySet())) {
                if (host != null) host.appendOriGramOpenedDraftForInventory(key, infos);
            }
            for (OriGramAttachmentDraftInfo info : infos) ids.add(info.id);
        }
        return ids;
    }

    private static OriGramAttachmentDraft decodeOriGramDraft(OriGramAttachmentDraftStore.Entry entry, int account) {
        if (!OriGramDraftDiskQueue.supportsKind(entry.header.kind)) return null;
        OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        if (entry.header.kind == OriGramDraftDiskQueue.LOCATION) {
            if (entry.header.codecVersion != OriGramDraftLocationCodec.VERSION || entry.header.count != 1
                    || entry.assetGeneration != null) return null;
            draft.location = OriGramDraftLocationCodec.decode(entry.copyPayload());
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, entry.header.kind, 1, null);
        } else if (entry.header.kind == OriGramDraftDiskQueue.MUSIC) {
            if (entry.header.codecVersion != OriGramDraftMusicCodec.VERSION || entry.assetGeneration != null) return null;
            draft.music = OriGramDraftMusicCodec.decode(entry.copyPayload());
            if (draft.music.tracks.size() != entry.header.count) return null;
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, entry.header.kind, entry.header.count, entry.header.title);
        } else if (entry.header.kind == OriGramDraftDiskQueue.DOCUMENTS) {
            if (!OriGramDraftDocumentCodec.supportsVersion(entry.header.codecVersion) || entry.assetGeneration != null) return null;
            draft.documents = OriGramDraftDocumentCodec.decode(entry.copyPayload());
            if (draft.documents.count() != entry.header.count) return null;
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, entry.header.kind, entry.header.count, entry.header.title);
        } else if (entry.header.kind == OriGramDraftDiskQueue.GALLERY) {
            if (entry.header.codecVersion != OriGramDraftGalleryCodec.VERSION) return null;
            draft.gallery = OriGramDraftGalleryCodec.decode(entry.copyPayload());
            if (entry.assetGeneration == null) {
                if (!OriGramDraftGalleryCodec.canPersistOriginals(draft.gallery)) {
                    java.util.ArrayList<String> assets = OriGramDraftGalleryCodec.assetPaths(draft.gallery);
                    if (assets == null || !assets.isEmpty()) return null;
                    draft.assetBackedGallery = true;
                }
            } else {
                java.util.ArrayList<String> assets = OriGramDraftGalleryCodec.assetPaths(draft.gallery);
                if (assets == null || assets.isEmpty()) return null;
                boolean valid = true;
                for (String path : assets) {
                    if (!OriGramDraftDiskQueue.belongsToGeneration(path, entry.assetGeneration)) {
                        valid = false;
                        break;
                    }
                }
                if (!valid) return null;
                draft.protectedAssetGeneration = entry.assetGeneration;
                draft.assetBackedGallery = true;
            }
            draft.restoredGalleryFromDisk = true;
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, false, false,
                    draft.gallery.order.size(), null);
        } else if (entry.header.kind == OriGramDraftDiskQueue.CONTACTS) {
            if (entry.header.codecVersion > OriGramDraftFormCodec.VERSION) return null;
            draft.contacts = OriGramDraftFormCodec.decodeContacts(entry.copyPayload());
            if (!canPersistOriGramContacts(draft.contacts)) return null;
            draft.restoredContactsFromDisk = true;
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, false, false, true,
                    draft.contacts.contacts.size(), null);
        } else {
            if (entry.header.codecVersion > OriGramDraftFormCodec.VERSION) return null;
            ChatAttachAlertPollLayout.OriGramPollDraft form =
                    OriGramDraftFormCodec.decodePoll(entry.copyPayload(), account);
            java.util.Map<String, String> assets = OriGramDraftPollMediaCodec.assetNames(form);
            if (assets == null || form.todo != (entry.header.kind == OriGramDraftDiskQueue.TEXT_TODO)) return null;
            if (assets.isEmpty()) {
                if (entry.assetGeneration != null) return null;
            } else {
                boolean valid = entry.assetGeneration != null;
                for (String path : assets.keySet()) {
                    if (!OriGramDraftDiskQueue.belongsToGeneration(path, entry.assetGeneration)) {
                        valid = false;
                        break;
                    }
                }
                if (!valid) return null;
                draft.protectedAssetGeneration = entry.assetGeneration;
            }
            draft.poll = form;
            draft.restoredPollFromDisk = true;
            draft.info = new OriGramAttachmentDraftInfo(entry.header.id, !form.todo, form.todo,
                    entry.header.count, entry.header.title);
        }
        draft.diskCommitted = true;
        return draft;
    }

    /** Reads one payload, only in response to an explicit preview/edit request. */
    public static boolean loadOriGramDraftContent(String key, long id, Runnable ready) {
        final OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft == null || draft.hasContent() || !draft.diskCommitted) return false;
        // The latest explicit request wins. Do not retain a chain of activities.
        draft.releaseWhenSaved = false;
        draft.afterContentLoad = ready;
        if (draft.loadingContent) return true;
        draft.loadingContent = true;
        OriGramDraftDiskQueue.loadEntry(key, id, entry -> {
            draft.loadingContent = false;
            Runnable callback = draft.afterContentLoad;
            draft.afterContentLoad = null;
            if (entry == null || callback == null || findOriGramDraft(key, id) != draft) {
                trimOriGramDraftCache();
                return;
            }
            try {
                int account = Integer.parseInt(key.substring(0, key.indexOf(':')));
                OriGramAttachmentDraft decoded = decodeOriGramDraft(entry, account);
                if (decoded == null) return;
                draft.adoptDecodedContent(decoded);
                if ((draft.restoredGalleryFromDisk || (draft.restoredPollFromDisk
                        && OriGramDraftPollMediaCodec.hasGalleryOriginals(draft.poll)))
                        && org.telegram.utils.gallery.GalleryStore.getInstance().snapshot() == null) {
                    MediaController.loadGalleryPhotosAlbums(0);
                }
                runOriGramDraftReady(key, draft, callback);
            } catch (RuntimeException error) {
                FileLog.e(error);
                releaseOriGramIdleDraftContent(key, id);
            }
        });
        return true;
    }

    // A continuation either transfers the draft, opens a preview, or
    // starts another asynchronous stage. Otherwise it owns nothing.
    private static void runOriGramDraftReady(String key, OriGramAttachmentDraft draft, Runnable callback) {
        long epoch = draft.previewEpoch;
        try {
            callback.run();
        } finally {
            if (findOriGramDraft(key, draft.info.id) == draft && draft.previewEpoch == epoch) {
                releaseOriGramIdleDraftContent(key, draft.info.id);
            }
        }
    }

    public static void releaseOriGramIdleDraftContent(String key, long id) {
        OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft != null && !draft.loadingContent && !draft.preparingWorkingCopy
                && !draft.savingAssets && draft.afterAssetSave == null
                && draft.afterContentLoad == null && draft.afterWorkingCopy == null) {
            draft.releaseCommittedContent();
            trimOriGramDraftCache();
        }
    }

    /** Evict decoded snapshots, never delete files or uncommitted content. */
    public static void releaseOriGramDraftContent(String key, ChatActivity host, boolean keepHeaders) {
        if (key == null) return;
        java.util.WeakHashMap<ChatActivity, Boolean> hosts = oriGramDraftHosts.get(key);
        // A hidden editor can still own a DB row removed from the list.
        // Keep its header cache pinned until the host actually releases it.
        if (keepHeaders) {
            retainOriGramDraftCache(key, host);
        } else if (hosts != null) {
            hosts.remove(host);
        }
        if (!keepHeaders && hasOriGramDraftHost(key)) return;
        java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts != null) {
            for (OriGramAttachmentDraft draft : drafts) {
                draft.afterContentLoad = null;
                draft.afterAssetSave = null;
                draft.afterWorkingCopy = null;
                draft.workingCopyWanted = null;
                draft.afterDocumentResolve = null;
                draft.documentResolveWanted = null;
                draft.documentResolveFailed = null;
                draft.releaseWhenSaved = true;
                draft.releaseCommittedContent();
            }
        }
        if (!keepHeaders) touchOriGramInactiveDraftKey(key);
    }

    private static boolean canPersistOriGramContacts(ChatAttachAlertContactsLayout.OriGramContactsDraft draft) {
        if (draft == null || draft.contacts.isEmpty()) return false;
        for (Object item : draft.contacts) {
            if (item instanceof org.telegram.messenger.ContactsController.Contact) {
                org.telegram.messenger.ContactsController.Contact contact =
                        (org.telegram.messenger.ContactsController.Contact) item;
                // Numeric phonebook IDs are allocated afresh during imports.
                // Never use them as the durable lookup identity.
                if (TextUtils.isEmpty(contact.key) || contact.shortPhones.isEmpty()) return false;
            } else if (item instanceof TLGen_User) {
                if (((TLGen_User) item).id == 0) return false;
            } else {
                return false;
            }
        }
        return true;
    }

    private static void persistOriGramDraft(String key, OriGramAttachmentDraft draft, long replacedId) {
        final java.util.LinkedHashMap<String, String> pollAssets = OriGramDraftPollMediaCodec.assetNames(draft.poll);
        final boolean form = pollAssets != null;
        final boolean assetForm = form && !pollAssets.isEmpty();
        final boolean contacts = canPersistOriGramContacts(draft.contacts);
        final boolean originals = OriGramDraftGalleryCodec.canPersistOriginals(draft.gallery);
        final java.util.ArrayList<String> assets = originals ? null : OriGramDraftGalleryCodec.assetPaths(draft.gallery);
        final boolean assetGallery = assets != null && !assets.isEmpty();
        final boolean gallery = originals || assets != null;
        final boolean documents = draft.documents != null;
        final boolean music = draft.music != null;
        final boolean location = draft.location != null;
        if (!form && !contacts && !gallery && !assetGallery && !documents && !music && !location) {
            // A process-local replacement must not erase the last durable
            // snapshot. Keep the same ID until a later successful save or
            // an explicit discard/consumption of this logical draft.
            return;
        }
        try {
            int account = Integer.parseInt(key.substring(0, key.indexOf(':')));
            if (assetGallery || assetForm) {
                java.util.ArrayList<String> sources = assetGallery ? assets : new java.util.ArrayList<>(pollAssets.keySet());
                OriGramDraftAssetVault.Plan plan = assetGallery ? OriGramDraftDiskQueue.planAssets(sources)
                        : OriGramDraftDiskQueue.planAssets(sources, pollAssets,
                                OriGramDraftPollMediaCodec.trustedWorkingSources(draft.poll));
                java.util.HashMap<String, String> remapped = new java.util.HashMap<>();
                for (String path : sources) remapped.put(path, plan.destination(path));
                byte[] payload = assetGallery ? OriGramDraftGalleryCodec.encode(draft.gallery, account, remapped)
                        : OriGramDraftFormCodec.encodePoll(draft.poll, account, remapped);
                int kind = assetGallery ? OriGramDraftDiskQueue.GALLERY
                        : draft.poll.todo ? OriGramDraftDiskQueue.TEXT_TODO : OriGramDraftDiskQueue.TEXT_POLL;
                int version = assetGallery ? OriGramDraftGalleryCodec.VERSION : OriGramDraftFormCodec.VERSION;
                OriGramAttachmentDraftStore.Header header = new OriGramAttachmentDraftStore.Header(
                        draft.info.id, kind, draft.info.count, version, draft.info.title);
                draft.savingAssets = true;
                OriGramDraftDiskQueue.putWithAssets(key,
                        new OriGramAttachmentDraftStore.Entry(header, payload, plan.generation),
                        replacedId, plan, saved -> {
                            draft.savingAssets = false;
                            draft.diskCommitted = saved;
                            if (draft.discardAfterSave) {
                                draft.discard();
                                return;
                            }
                            Runnable ready = draft.afterAssetSave;
                            draft.afterAssetSave = null;
                            if (ready != null && findOriGramDraft(key, draft.info.id) == draft) runOriGramDraftReady(key, draft, ready);
                            else if (draft.releaseWhenSaved) draft.releaseCommittedContent();
                            trimOriGramDraftCache();
                        });
                return;
            }
            byte[] payload = location ? OriGramDraftLocationCodec.encode(draft.location)
                    : music ? OriGramDraftMusicCodec.encode(draft.music, account)
                    : documents ? OriGramDraftDocumentCodec.encode(draft.documents, account)
                    : gallery ? OriGramDraftGalleryCodec.encode(draft.gallery, account)
                    : form ? OriGramDraftFormCodec.encodePoll(draft.poll, account)
                    : OriGramDraftFormCodec.encodeContacts(draft.contacts, account);
            int kind = location ? OriGramDraftDiskQueue.LOCATION : music ? OriGramDraftDiskQueue.MUSIC : documents ? OriGramDraftDiskQueue.DOCUMENTS
                    : gallery ? OriGramDraftDiskQueue.GALLERY : contacts ? OriGramDraftDiskQueue.CONTACTS
                    : draft.poll.todo ? OriGramDraftDiskQueue.TEXT_TODO : OriGramDraftDiskQueue.TEXT_POLL;
            int version = location ? OriGramDraftLocationCodec.VERSION : music ? OriGramDraftMusicCodec.VERSION : documents ? OriGramDraftDocumentCodec.VERSION
                    : gallery ? OriGramDraftGalleryCodec.VERSION : OriGramDraftFormCodec.VERSION;
            OriGramAttachmentDraftStore.Header header = new OriGramAttachmentDraftStore.Header(
                    draft.info.id, kind, draft.info.count, version, draft.info.title);
            draft.savingAssets = true;
            OriGramDraftDiskQueue.put(key, new OriGramAttachmentDraftStore.Entry(header, payload), replacedId, saved -> {
                draft.savingAssets = false;
                draft.diskCommitted = saved;
                if (draft.discardAfterSave) {
                    draft.discard();
                    return;
                }
                Runnable ready = draft.afterAssetSave;
                draft.afterAssetSave = null;
                if (ready != null && findOriGramDraft(key, draft.info.id) == draft) runOriGramDraftReady(key, draft, ready);
                else if (draft.releaseWhenSaved) draft.releaseCommittedContent();
                trimOriGramDraftCache();
            });
        } catch (RuntimeException error) {
            // Keep the in-memory draft and any previously saved snapshot.
            FileLog.e(error);
        }
    }

    // The restored editor owns the actual selection. Keep only a visual
    // slot here, never a second snapshot or another capacity reservation.
    private OriGramAttachmentDraftInfo oriGramOpenedDraftInfo;
    private AttachAlertLayout oriGramOpenedDraftOwner;
    private OriGramAttachmentDraftInfo oriGramOpenedCommittedInfo;
    private boolean oriGramPreserveOpenedOnHostDismiss;
    private String oriGramOpenedDraftKey;
    private int oriGramOpenedDraftIndex;

    public void appendOriGramOpenedDraft(String key, java.util.ArrayList<OriGramAttachmentDraftInfo> infos) {
        if (oriGramOpenedDraftInfo == null || !java.util.Objects.equals(key, oriGramOpenedDraftKey)) return;
        for (OriGramAttachmentDraftInfo info : infos) {
            if (info.id == oriGramOpenedDraftInfo.id) return;
        }
        infos.add(Math.min(oriGramOpenedDraftIndex, infos.size()), oriGramOpenedDraftInfo);
    }

    private boolean clearOriGramOpenedDraft() {
        final boolean had = oriGramOpenedDraftInfo != null;
        oriGramOpenedDraftInfo = null;
        oriGramOpenedCommittedInfo = null;
        oriGramOpenedDraftOwner = null;
        oriGramOpenedDraftKey = null;
        oriGramOpenedDraftIndex = 0;
        return had;
    }

    private void updateOriGramOpenedDraftCount() {
        if (oriGramOpenedDraftInfo == null || oriGramOpenedDraftOwner == null
                || (oriGramOpenedDraftOwner != photoLayout && oriGramOpenedDraftOwner != contactsLayout && oriGramOpenedDraftOwner != documentLayout && oriGramOpenedDraftOwner != audioLayout)) return;
        final int count = oriGramOpenedDraftOwner.getSelectedItemsCount();
        if (count == oriGramOpenedDraftInfo.count) return;
        oriGramOpenedDraftInfo = new OriGramAttachmentDraftInfo(oriGramOpenedDraftInfo.id,
                oriGramOpenedDraftInfo.kind, count, oriGramOpenedDraftInfo.title);
        if (baseFragment instanceof ChatActivity) ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
    }
    void updateOriGramOpenedFormDraftCount(ChatAttachAlertPollLayout form) {
        if (oriGramOpenedDraftInfo == null || oriGramOpenedDraftOwner != form) return;
        final int count = form.getOriGramFilledAnswerCount();
        final String title = form.getOriGramDraftTitle();
        if (count == oriGramOpenedDraftInfo.count && java.util.Objects.equals(title, oriGramOpenedDraftInfo.title)) return;
        oriGramOpenedDraftInfo = new OriGramAttachmentDraftInfo(oriGramOpenedDraftInfo.id,
                oriGramOpenedDraftInfo.kind, count, title);
        if (baseFragment instanceof ChatActivity) ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
    }
    // At most one temporary replacement candidate per chat. It is not
    // counted as a saved draft and is discarded on leaving replacement mode.
    private static final java.util.HashMap<String, OriGramAttachmentDraft> oriGramPendingDraftReplacements = new java.util.HashMap<>();

    public static boolean hasOriGramPendingDraftReplacement(String key) {
        return oriGramPendingDraftReplacements.containsKey(key);
    }

    public static void cancelOriGramPendingDraftReplacement(String key) {
        final OriGramAttachmentDraft pending = oriGramPendingDraftReplacements.remove(key);
        if (pending != null) pending.discard();
    }

    public static boolean replaceOriGramAttachmentDraft(String key, long id) {
        final OriGramAttachmentDraft pending = oriGramPendingDraftReplacements.get(key);
        final OriGramAttachmentDraft old = findOriGramDraft(key, id);
        final java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (pending == null || old == null || drafts == null) return false;
        final int index = drafts.indexOf(old);
        if (index < 0) return false;
        // Replace the logical slot, not its identity. If the new payload
        // cannot be saved, the previous disk snapshot remains its fallback.
        final OriGramAttachmentDraftInfo info = pending.info;
        pending.info = info.withId(old.info.id);
        drafts.set(index, pending);
        oriGramPendingDraftReplacements.remove(key);
        persistOriGramDraft(key, pending, 0);
        old.discard();
        return true;
    }

    public static final class OriGramAttachmentDraftInfo {
        public final long id;
        public final int kind;
        // Derived compatibility fields for the existing chip renderer.
        public final boolean poll, todo, contacts, documents, music, location;
        public final int count;
        public final String title;

        private OriGramAttachmentDraftInfo(long id, boolean poll, boolean todo, int count, String title) {
            this(id, poll ? OriGramDraftDiskQueue.TEXT_POLL : todo ? OriGramDraftDiskQueue.TEXT_TODO
                    : OriGramDraftDiskQueue.GALLERY, count, title);
        }

        private OriGramAttachmentDraftInfo(long id, boolean poll, boolean todo, boolean contacts, int count, String title) {
            this(id, poll ? OriGramDraftDiskQueue.TEXT_POLL : todo ? OriGramDraftDiskQueue.TEXT_TODO
                    : contacts ? OriGramDraftDiskQueue.CONTACTS : OriGramDraftDiskQueue.GALLERY, count, title);
        }

        private OriGramAttachmentDraftInfo(long id, int kind, int count, String title) {
            this.id = id;
            this.kind = kind;
            this.contacts = kind == OriGramDraftDiskQueue.CONTACTS;
            this.documents = kind == OriGramDraftDiskQueue.DOCUMENTS;
            this.music = kind == OriGramDraftDiskQueue.MUSIC;
            this.location = kind == OriGramDraftDiskQueue.LOCATION;
            this.poll = kind == OriGramDraftDiskQueue.TEXT_POLL;
            this.todo = kind == OriGramDraftDiskQueue.TEXT_TODO;
            this.count = count;
            this.title = title;
        }

        /** Synthetic metadata for settings only; does not allocate or restore a real draft. */
        public static OriGramAttachmentDraftInfo preview(long id, boolean documents, int count) {
            return new OriGramAttachmentDraftInfo(id, documents ? OriGramDraftDiskQueue.DOCUMENTS
                    : OriGramDraftDiskQueue.GALLERY, count, null);
        }

        private OriGramAttachmentDraftInfo withId(long id) {
            return new OriGramAttachmentDraftInfo(id, kind, count, title);
        }
    }

    private static final class OriGramAttachmentDraft {
        OriGramAttachmentDraftInfo info;
        ChatAttachAlertPhotoLayout.OriGramGalleryDraft gallery;
        ChatAttachAlertPollLayout.OriGramPollDraft poll;
        ChatAttachAlertContactsLayout.OriGramContactsDraft contacts;
        OriGramDraftDocumentCodec.Snapshot documents;
        OriGramDraftMusicCodec.Snapshot music;
        OriGramDraftLocationCodec.Point location;
        ArrayList<MessageObject> resolvedDocuments;
        boolean resolvingDocuments;
        Runnable afterDocumentResolve;
        java.util.function.BooleanSupplier documentResolveWanted;
        Runnable documentResolveFailed;
        boolean restoredGalleryFromDisk, restoredContactsFromDisk, restoredPollFromDisk;

        ChatAttachAlertContactsLayout.OriGramContactsDraft contactsForUse(int account) {
            return restoredContactsFromDisk
                    ? ChatAttachAlertContactsLayout.resolveOriGramContactsDraft(contacts, account)
                    : contacts;
        }
        boolean assetBackedGallery, preparingWorkingCopy, savingAssets, discardAfterSave;
        Runnable afterAssetSave, afterContentLoad, afterWorkingCopy;
        java.util.function.BooleanSupplier workingCopyWanted;
        boolean diskCommitted, loadingContent, releaseWhenSaved;
        long previewEpoch;
        String protectedAssetGeneration;

        boolean hasContent() {
            return gallery != null || poll != null || contacts != null || documents != null || music != null || location != null;
        }

        void adoptDecodedContent(OriGramAttachmentDraft decoded) {
            gallery = decoded.gallery;
            poll = decoded.poll;
            contacts = decoded.contacts;
            documents = decoded.documents;
            music = decoded.music;
            location = decoded.location;
            restoredGalleryFromDisk = decoded.restoredGalleryFromDisk;
            restoredContactsFromDisk = decoded.restoredContactsFromDisk;
            restoredPollFromDisk = decoded.restoredPollFromDisk;
            assetBackedGallery = decoded.assetBackedGallery;
            protectedAssetGeneration = decoded.protectedAssetGeneration;
        }

        void releaseCommittedContent() {
            if (!diskCommitted || savingAssets || preparingWorkingCopy || resolvingDocuments) return;
            // Do not call discard(): a preview or uploader may still hold
            // these paths, and an immutable DB snapshot already exists.
            gallery = null;
            poll = null;
            contacts = null;
            documents = null;
            music = null;
            location = null;
            resolvedDocuments = null;
            protectedAssetGeneration = null;
        }

        boolean hasCurrentGalleryOriginals() {
            if (restoredPollFromDisk && OriGramDraftPollMediaCodec.hasGalleryOriginals(poll)) {
                org.telegram.utils.gallery.GallerySnapshot snapshot =
                        org.telegram.utils.gallery.GalleryStore.getInstance().snapshot();
                if (snapshot == null) MediaController.loadGalleryPhotosAlbums(0);
                return OriGramDraftPollMediaCodec.matchesGalleryOriginals(poll, snapshot);
            }
            if (!restoredGalleryFromDisk) return true;
            org.telegram.utils.gallery.GallerySnapshot snapshot =
                    org.telegram.utils.gallery.GalleryStore.getInstance().snapshot();
            if (snapshot == null) MediaController.loadGalleryPhotosAlbums(0);
            return assetBackedGallery ? OriGramDraftGalleryCodec.matchesAssetOriginals(gallery, snapshot)
                    : OriGramDraftGalleryCodec.matchesCurrentOriginals(gallery, snapshot);
        }

        void discard() {
            afterDocumentResolve = null;
            documentResolveWanted = null;
            documentResolveFailed = null;
            if (savingAssets) {
                discardAfterSave = true;
                afterAssetSave = null;
                return;
            }
            // A disk-backed preview may still use the immutable snapshot.
            // Only the vault sweeper may delete committed generations.
            if (gallery != null && protectedAssetGeneration == null) gallery.discard();
        }
    }

    private String oriGramChatDraftKey() {
        if (!isOriGramChatAttachment() || isPollAttach) return null;
        final ChatActivity chat = (ChatActivity) baseFragment;
        final long userId = UserConfig.getInstance(currentAccount).getClientUserId();
        if (userId == 0) return null;
        return OriGramDraftIdentity.chatKey(currentAccount, userId, chat.getDialogId(), chat.getThreadId(), chat.getChatMode());
    }

    public static java.util.ArrayList<OriGramAttachmentDraftInfo> getOriGramChatAttachmentDrafts(String key) {
        final java.util.ArrayList<OriGramAttachmentDraftInfo> infos = new java.util.ArrayList<>();
        final java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts != null) for (OriGramAttachmentDraft draft : drafts) {
            if (!isOriGramManagementDeleting(key, draft.info.id)) infos.add(draft.info);
        }
        return infos;
    }

    public static boolean hasOriGramChatMediaDraft(String key) {
        final java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        return drafts != null && !drafts.isEmpty();
    }

    /** Returns true when a restored gallery must first obtain mutable files. */
    public static boolean prepareOriGramDraftForEditing(String key, long id,
            java.util.function.BooleanSupplier wanted, Runnable ready, Runnable failed) {
        final OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft == null) return false;
        draft.releaseWhenSaved = false;
        ++draft.previewEpoch;
        if (loadOriGramDraftContent(key, id, ready)) return true;
        if (draft.savingAssets) {
            draft.afterAssetSave = ready;
            return true;
        }
        final java.util.List<OriGramDraftDocumentCodec.Remote> remoteFiles = draft.music != null
                ? draft.music.remotes() : draft.documents != null ? draft.documents.messages : java.util.Collections.emptyList();
        if (!remoteFiles.isEmpty() && draft.resolvedDocuments == null) {
            draft.afterDocumentResolve = ready;
            draft.documentResolveWanted = wanted;
            draft.documentResolveFailed = failed;
            if (draft.resolvingDocuments) return true;
            draft.resolvingDocuments = true;
            int account = Integer.parseInt(key.substring(0, key.indexOf(':')));
            OriGramDraftDocumentResolver.resolve(account, remoteFiles, draft.music != null, messages -> {
                draft.resolvingDocuments = false;
                Runnable callback = draft.afterDocumentResolve, failure = draft.documentResolveFailed;
                java.util.function.BooleanSupplier stillWanted = draft.documentResolveWanted;
                draft.afterDocumentResolve = null;
                draft.documentResolveFailed = null;
                draft.documentResolveWanted = null;
                if (findOriGramDraft(key, id) != draft || stillWanted == null || !stillWanted.getAsBoolean()
                        || draft.releaseWhenSaved) {
                    releaseOriGramIdleDraftContent(key, id);
                    return;
                }
                if (messages == null) {
                    if (failure != null) failure.run();
                    releaseOriGramIdleDraftContent(key, id);
                    return;
                }
                draft.resolvedDocuments = messages;
                if (callback != null) runOriGramDraftReady(key, draft, callback);
            });
            return true;
        }
        if (draft.protectedAssetGeneration == null) return false;
        draft.afterWorkingCopy = ready;
        draft.workingCopyWanted = wanted;
        if (draft.preparingWorkingCopy) return true;
        draft.preparingWorkingCopy = true;
        final String generation = draft.protectedAssetGeneration;
        OriGramDraftDiskQueue.prepareWorkingCopy(key, id, generation, (entry, paths) -> {
            draft.preparingWorkingCopy = false;
            Runnable callback = draft.afterWorkingCopy;
            java.util.function.BooleanSupplier stillWanted = draft.workingCopyWanted;
            draft.afterWorkingCopy = null;
            draft.workingCopyWanted = null;
            if (entry == null || paths == null || callback == null || stillWanted == null
                    || !stillWanted.getAsBoolean() || draft.releaseWhenSaved
                    || findOriGramDraft(key, id) != draft || !draft.hasContent()
                    || !generation.equals(draft.protectedAssetGeneration)) {
                // No paths were handed to the editor: this copy cannot be
                // referenced by a pending send or a preview.
                OriGramDraftDiskQueue.discardUnclaimedWorkingCopy(paths);
                if (findOriGramDraft(key, id) == draft) releaseOriGramIdleDraftContent(key, id);
                trimOriGramDraftCache();
                return;
            }
            OriGramAttachmentDraft mutable;
            try {
                int account = Integer.parseInt(key.substring(0, key.indexOf(':')));
                mutable = decodeOriGramDraft(entry, account);
                if (mutable == null || !generation.equals(mutable.protectedAssetGeneration)) {
                    throw new IllegalStateException("Missing committed draft generation");
                }
                if (mutable.gallery != null) {
                    OriGramDraftGalleryCodec.remapWorkingFiles(mutable.gallery, paths);
                } else if (mutable.poll != null) {
                    OriGramDraftPollMediaCodec.remapWorkingFiles(mutable.poll, paths);
                } else {
                    throw new IllegalStateException("Unsupported mutable draft");
                }
            } catch (RuntimeException error) {
                // Nothing escaped: even a partially remapped object was local.
                FileLog.e(error);
                OriGramDraftDiskQueue.discardUnclaimedWorkingCopy(paths);
                releaseOriGramIdleDraftContent(key, id);
                return;
            }
            mutable.protectedAssetGeneration = null;
            draft.adoptDecodedContent(mutable);
            try {
                runOriGramDraftReady(key, draft, callback);
            } catch (RuntimeException error) {
                // Handoff may already have happened. Never delete on uncertainty.
                FileLog.e(error);
            }
        });
        return true;
    }

    private static OriGramAttachmentDraft findOriGramDraft(String key, long id) {
        if (isOriGramManagementDeleting(key, id)) return null;
        final java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts != null) for (OriGramAttachmentDraft draft : drafts) {
            if (draft.info.id == id) return draft;
        }
        return null;
    }

    private static void removeOriGramDraft(String key, OriGramAttachmentDraft draft) {
        final java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts == null) return;
        drafts.remove(draft);
        if (drafts.isEmpty()) oriGramChatMediaDrafts.remove(key);
    }

    public static void discardOriGramChatAttachmentDraft(String key, long id) {
        final OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft == null) return;
        removeOriGramDraft(key, draft);
        OriGramDraftDiskQueue.delete(key, id);
        draft.discard();
    }

    /** Independent read-only preview. Disk queue retains immutable asset leases
     * before handing the entry to the UI. No editor receives any of these paths. */
    static void loadOriGramInventoryPreview(int account, long userId, OriGramDraftInventory.Item item,
            java.util.function.Consumer<OriGramDraftInventory.Preview> callback) {
        if (isOriGramManagementDeleting(item.chatKey, item.id)) {
            callback.accept(null);
            return;
        }
        OriGramDraftDiskQueue.loadEntry(item.chatKey, item.id, entry -> {
            OriGramDraftInventory.Preview result = null;
            if (entry != null && java.util.Objects.equals(item.revision, entry.revision)
                    && UserConfig.getInstance(account).getClientUserId() == userId
                    && !isOriGramManagementDeleting(item.chatKey, item.id)) {
                try {
                    // Unknown kinds are visible in inventory, not decoded as forms.
                    if (entry.header.kind == OriGramDraftDiskQueue.EDIT && entry.header.codecVersion == OriGramEditDraftCodec.VERSION && entry.assetGeneration == null && !OriGramEditDrafts.isActive(item.chatKey)) {
                        OriGramEditDraftCodec.Snapshot edit = OriGramEditDraftCodec.decode(entry.copyPayload());
                        java.util.ArrayList<OriGramDraftInventory.PreviewLine> lines = new java.util.ArrayList<>();
                        lines.add(new OriGramDraftInventory.PreviewLine(edit.edited.previewText(), null, false, false, 0));
                        result = new OriGramDraftInventory.Preview(lines, 0, false);
                    } else if (OriGramDraftDiskQueue.supportsKind(entry.header.kind)) {
                        OriGramAttachmentDraft draft = decodeOriGramDraft(entry, account);
                        if (draft != null) result = buildOriGramInventoryPreview(draft, account);
                    }
                } catch (RuntimeException error) {
                    FileLog.e(error);
                }
            }
            callback.accept(result);
        });
    }

    private static OriGramDraftInventory.Preview buildOriGramInventoryPreview(OriGramAttachmentDraft draft, int account) {
        final int limit = 48;
        java.util.ArrayList<OriGramDraftInventory.PreviewLine> lines = new java.util.ArrayList<>();
        int omitted = 0;
        boolean unavailable = false;
        if (draft.location != null) {
            lines.add(new OriGramDraftInventory.PreviewLine(draft.location.label(), null, false, false, 0));
        } else if (draft.music != null) {
            unavailable = !draft.music.available();
            if (!TextUtils.isEmpty(draft.music.caption)) {
                lines.add(new OriGramDraftInventory.PreviewLine(draft.music.caption, null, false, false, 0));
            }
            for (OriGramDraftMusicCodec.Track track : draft.music.tracks) {
                if (lines.size() >= limit) { omitted++; continue; }
                lines.add(new OriGramDraftInventory.PreviewLine(track.name(), null, false, false, 0));
            }
        } else if (draft.documents != null) {
            unavailable = !draft.documents.available();
            if (!TextUtils.isEmpty(draft.documents.caption)) {
                lines.add(new OriGramDraftInventory.PreviewLine(draft.documents.caption, null, false, false, 0));
            }
            for (OriGramDraftDocumentCodec.Source source : draft.documents.files) {
                if (lines.size() >= limit) { omitted++; continue; }
                lines.add(new OriGramDraftInventory.PreviewLine(source.name(), null, false, false, 0));
            }
            for (OriGramDraftDocumentCodec.Remote remote : draft.documents.messages) {
                if (lines.size() >= limit) { omitted++; continue; }
                lines.add(new OriGramDraftInventory.PreviewLine(TextUtils.isEmpty(remote.name)
                        ? getString(R.string.ChatDocument) : remote.name, null, false, false, 0));
            }
        } else if (draft.gallery != null) {
            boolean originalsValid = draft.hasCurrentGalleryOriginals();
            unavailable = !originalsValid;
            for (Object selected : draft.gallery.order) {
                if (lines.size() >= limit) {
                    omitted++;
                    continue;
                }
                Object value = draft.gallery.photos.get(selected);
                if (!(value instanceof MediaController.PhotoEntry)) {
                    unavailable = true;
                    continue;
                }
                MediaController.PhotoEntry photo = (MediaController.PhotoEntry) value;
                String thumbnail = null;
                if (originalsValid && !photo.hasSpoiler) {
                    if (photo.isVideo) {
                        thumbnail = photo.coverPath != null ? photo.coverPath : photo.thumbPath;
                        if (TextUtils.isEmpty(thumbnail) && !TextUtils.isEmpty(photo.path)) {
                            thumbnail = "vthumb://" + photo.imageId + ":" + photo.path;
                        }
                    } else {
                        thumbnail = photo.imagePath != null ? photo.imagePath : photo.path;
                    }
                }
                lines.add(new OriGramDraftInventory.PreviewLine(photo.caption, thumbnail,
                        photo.isVideo, photo.hasSpoiler, 0));
            }
        } else if (draft.poll != null) {
            ChatAttachAlertPollLayout.OriGramPollDraft form = draft.poll;
            lines.add(new OriGramDraftInventory.PreviewLine(form.question, null, false, false, 0));
            if (!TextUtils.isEmpty(form.description)) {
                lines.add(new OriGramDraftInventory.PreviewLine(form.description, null, false, false, 0));
            }
            if (form.answers != null) {
                for (int i = 0; i < Math.min(form.answersCount, form.answers.length); i++) {
                    if (TextUtils.isEmpty(form.answers[i]) && form.medias.get(i) == null) continue;
                    if (lines.size() >= limit) {
                        omitted++;
                        continue;
                    }
                    String answer = (form.todo ? "☐ " : "• ") + OriGramDraftPresentation.safePreview(form.answers[i]);
                    lines.add(new OriGramDraftInventory.PreviewLine(answer, null, false, false, 0));
                }
            }
            if (!TextUtils.isEmpty(form.solution) && lines.size() < limit) {
                lines.add(new OriGramDraftInventory.PreviewLine(form.solution, null, false, false, 0));
            }
            if (form.medias.size() > 0) {
                lines.add(new OriGramDraftInventory.PreviewLine("", null, false, false, form.medias.size()));
            }
        } else if (draft.contacts != null) {
            if (!TextUtils.isEmpty(draft.contacts.caption)) {
                lines.add(new OriGramDraftInventory.PreviewLine(draft.contacts.caption, null, false, false, 0));
            }
            ChatAttachAlertContactsLayout.OriGramContactsDraft resolved = draft.contactsForUse(account);
            if (resolved == null) {
                unavailable = true;
            } else {
                for (TLGen_User contact : ChatAttachAlertContactsLayout.getOriGramDraftPreviewUsers(resolved, account)) {
                    if (lines.size() >= limit) {
                        omitted++;
                        continue;
                    }
                    lines.add(new OriGramDraftInventory.PreviewLine(
                            org.telegram.messenger.UserObject.getUserName(contact), null, false, false, 0));
                }
            }
        }
        return new OriGramDraftInventory.Preview(lines, omitted, unavailable);
    }

    /** Combine the disk snapshot and current UI-owned headers without decoding any payload. */
    static OriGramDraftInventory.Snapshot mergeOriGramLiveInventory(int account, long userId,
                                                                    OriGramDraftInventory.Snapshot disk) {
        final String prefix = account + ":" + userId + ":";
        java.util.TreeMap<String, java.util.LinkedHashMap<Long, OriGramDraftInventory.Item>> groups =
                new java.util.TreeMap<>();
        for (OriGramDraftInventory.Item item : disk.items) {
            if (item.chatKey.startsWith(prefix)) {
                OriGramDraftInventory.Item shown = item;
                if (item.kind == OriGramDraftDiskQueue.EDIT && OriGramEditDrafts.isActive(item.chatKey)) {
                    shown = new OriGramDraftInventory.Item(item.chatKey, item.id, item.kind, item.count,
                            item.codecVersion, item.title, item.payloadBytes, item.assetBytes,
                            OriGramDraftInventory.State.EDITING, item.persisted, item.revision);
                }
                groups.computeIfAbsent(item.chatKey, k -> new java.util.LinkedHashMap<>()).put(item.id, shown);
            }
        }
        for (java.util.Map.Entry<String, java.util.ArrayList<OriGramAttachmentDraft>> entry : oriGramChatMediaDrafts.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(prefix)) continue;
            java.util.LinkedHashMap<Long, OriGramDraftInventory.Item> group =
                    groups.computeIfAbsent(key, k -> new java.util.LinkedHashMap<>());
            for (OriGramAttachmentDraft draft : entry.getValue()) {
                OriGramAttachmentDraftInfo info = draft.info;
                OriGramDraftInventory.Item stored = group.get(info.id);
                OriGramDraftInventory.State state = draft.savingAssets ? OriGramDraftInventory.State.SAVING
                        : draft.loadingContent || draft.preparingWorkingCopy || isOriGramManagementDeleting(key, info.id)
                        ? OriGramDraftInventory.State.BUSY
                        : !draft.diskCommitted || stored == null ? OriGramDraftInventory.State.MEMORY
                        : OriGramDraftInventory.State.SAVED;
                group.put(info.id, oriGramLiveInventoryItem(key, info, stored, state));
            }
        }
        // A restored editor temporarily owns the selection instead of the
        // detached cache. Its old disk row can coexist with the newer header.
        for (java.util.Map.Entry<String, java.util.WeakHashMap<ChatActivity, Boolean>> entry : oriGramDraftHosts.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(prefix)) continue;
            java.util.ArrayList<OriGramAttachmentDraftInfo> opened = new java.util.ArrayList<>();
            for (ChatActivity host : new java.util.ArrayList<>(entry.getValue().keySet())) {
                if (host != null) host.appendOriGramOpenedDraftForInventory(key, opened);
            }
            if (opened.isEmpty()) continue;
            java.util.LinkedHashMap<Long, OriGramDraftInventory.Item> group =
                    groups.computeIfAbsent(key, k -> new java.util.LinkedHashMap<>());
            for (OriGramAttachmentDraftInfo info : opened) {
                group.put(info.id, oriGramLiveInventoryItem(key, info, group.get(info.id),
                        OriGramDraftInventory.State.EDITING));
            }
        }
        java.util.ArrayList<OriGramDraftInventory.Item> merged = new java.util.ArrayList<>();
        for (java.util.LinkedHashMap<Long, OriGramDraftInventory.Item> group : groups.values()) {
            merged.addAll(group.values());
        }
        return new OriGramDraftInventory.Snapshot(merged, disk.payloadBytes, disk.assetBytes,
                disk.assetBytesComplete, disk.deviceWorkingBytes, disk.savedCount);
    }

    private static OriGramDraftInventory.Item oriGramLiveInventoryItem(String key, OriGramAttachmentDraftInfo info,
            OriGramDraftInventory.Item stored, OriGramDraftInventory.State state) {
        boolean persisted = stored != null && stored.persisted;
        int kind = info.kind;
        return new OriGramDraftInventory.Item(key, info.id, kind, info.count,
                persisted ? stored.codecVersion : 0, info.title,
                persisted ? stored.payloadBytes : -1L, persisted ? stored.assetBytes : -1L,
                state, persisted, persisted ? stored.revision : null);
    }

    /**
     * Settings deletes only committed, detached records. An active host may
     * own a restored editor not present in the cached list, so skip its key
     * entirely. Never discard decoded media or working paths from settings.
     */
    static void deleteOriGramInventory(int account, long userId, java.util.List<OriGramDraftInventory.Item> items,
                                      java.util.function.Consumer<OriGramDraftInventory.DeletionResult> callback) {
        final String prefix = account + ":" + userId + ":";
        final java.util.Map<String, OriGramManagementDelete> locks = new java.util.HashMap<>();
        int skipped = 0;
        for (OriGramDraftInventory.Item item : items) {
            if (item == null || !item.canDelete() || item.id <= 0 || item.chatKey == null || !item.chatKey.startsWith(prefix)) {
                skipped++;
                continue;
            }
            final String key = item.chatKey;
            if (OriGramEditDrafts.isActive(key) || hasOriGramDraftHost(key) || oriGramDiskLoading.containsKey(key)
                    || oriGramPendingDraftReplacements.containsKey(key) || oriGramManagementDeleting.containsKey(key)) {
                skipped++;
                continue;
            }
            // A replacement may be writing a different ID while the old
            // committed row still exists. Do not delete from that chat until
            // its pending writes settle (including process-local replacements).
            boolean unsettled = false;
            java.util.ArrayList<OriGramAttachmentDraft> cachedDrafts = oriGramChatMediaDrafts.get(key);
            if (cachedDrafts != null) {
                for (OriGramAttachmentDraft draft : cachedDrafts) {
                    if (draft.savingAssets || !draft.diskCommitted) {
                        unsettled = true;
                        break;
                    }
                }
            }
            if (unsettled) {
                skipped++;
                continue;
            }
            OriGramAttachmentDraft cached = findOriGramDraft(key, item.id);
            if (cached != null && (!cached.diskCommitted || cached.savingAssets || cached.loadingContent
                    || cached.preparingWorkingCopy || cached.hasContent())) {
                skipped++;
                continue;
            }
            locks.computeIfAbsent(key, k -> new OriGramManagementDelete()).ids.put(item.id, item.revision);
        }
        final int skippedCount = skipped;
        if (locks.isEmpty()) {
            callback.accept(new OriGramDraftInventory.DeletionResult(0, skippedCount, true));
            return;
        }
        final java.util.Map<String, java.util.Map<Long, String>> selected = new java.util.HashMap<>();
        int requested = 0;
        for (java.util.Map.Entry<String, OriGramManagementDelete> entry : locks.entrySet()) {
            oriGramManagementDeleting.put(entry.getKey(), entry.getValue());
            selected.put(entry.getKey(), new java.util.HashMap<>(entry.getValue().ids));
            requested += entry.getValue().ids.size();
        }
        final int requestedCount = requested;
        OriGramDraftDiskQueue.deleteInventory(account, userId, selected, removed -> {
            int removedCount = 0;
            if (removed != null) {
                for (java.util.Set<Long> ids : removed.values()) removedCount += ids.size();
            }
            boolean sameAccount = UserConfig.getInstance(account).getClientUserId() == userId;
            for (java.util.Map.Entry<String, OriGramManagementDelete> entry : locks.entrySet()) {
                String key = entry.getKey();
                OriGramManagementDelete lock = entry.getValue();
                if (oriGramManagementDeleting.get(key) != lock) continue;
                oriGramManagementDeleting.remove(key);
                if (!sameAccount) continue;
                if (removed != null) {
                    java.util.Set<Long> deletedIds = removed.get(key);
                    if (deletedIds == null) deletedIds = java.util.Collections.emptySet();
                    for (long id : deletedIds) {
                        OriGramAttachmentDraft cached = findOriGramDraft(key, id);
                        if (cached != null) {
                            cached.afterContentLoad = null;
                            cached.afterAssetSave = null;
                            cached.afterWorkingCopy = null;
                            cached.previewEpoch++;
                            removeOriGramDraft(key, cached);
                        }
                    }
                    // Force a fresh header snapshot, preserving unrelated
                    // in-memory records and any new draft created meanwhile.
                    oriGramDiskLoaded.remove(key);
                    oriGramDiskRetryAfter.remove(key);
                }
                java.util.HashSet<ChatActivity> refresh = new java.util.HashSet<>(lock.waiting.keySet());
                java.util.WeakHashMap<ChatActivity, Boolean> hosts = oriGramDraftHosts.get(key);
                if (hosts != null) refresh.addAll(hosts.keySet());
                for (ChatActivity host : refresh) {
                    if (host != null) host.refreshOriGramAttachmentDrafts();
                }
                touchOriGramInactiveDraftKey(key);
            }
            callback.accept(new OriGramDraftInventory.DeletionResult(removedCount,
                    skippedCount + requestedCount - removedCount, sameAccount && removed != null));
        });
    }

    /** Called on the UI thread after the account's authorization is cleared. */
    public static void clearOriGramChatMediaDrafts(int account) {
        OriGramEditDrafts.clearAccount(account);
        final String prefix = OriGramDraftIdentity.accountPrefix(account);
        oriGramInactiveDraftKeys.removeIf(key -> key.startsWith(prefix));
        oriGramDraftHosts.keySet().removeIf(key -> key.startsWith(prefix));
        oriGramDiskLoaded.removeIf(key -> key.startsWith(prefix));
        oriGramDiskLoading.keySet().removeIf(key -> key.startsWith(prefix));
        oriGramDiskRetryAfter.keySet().removeIf(key -> key.startsWith(prefix));
        oriGramManagementDeleting.keySet().removeIf(key -> key.startsWith(prefix));
        oriGramUnsupportedDraftCounts.keySet().removeIf(key -> key.startsWith(prefix));
        oriGramDraftReservationHosts.entrySet().removeIf(entry -> entry.getValue().startsWith(prefix));
        OriGramDraftDiskQueue.clearAccount(account);
        final java.util.Iterator<java.util.Map.Entry<String, OriGramAttachmentDraft>> pendingIterator =
                oriGramPendingDraftReplacements.entrySet().iterator();
        while (pendingIterator.hasNext()) {
            final java.util.Map.Entry<String, OriGramAttachmentDraft> entry = pendingIterator.next();
            if (entry.getKey().startsWith(prefix)) {
                entry.getValue().discard();
                pendingIterator.remove();
            }
        }
        final java.util.Iterator<java.util.Map.Entry<String, java.util.ArrayList<OriGramAttachmentDraft>>> iterator =
                oriGramChatMediaDrafts.entrySet().iterator();
        while (iterator.hasNext()) {
            final java.util.Map.Entry<String, java.util.ArrayList<OriGramAttachmentDraft>> entry = iterator.next();
            if (entry.getKey().startsWith(prefix)) {
                for (OriGramAttachmentDraft draft : entry.getValue()) draft.discard();
                iterator.remove();
            }
        }
    }

    private AttachAlertLayout oriGramDraftOwner(AttachAlertLayout layout) {
        if (layout == null) return null;
        if (layout == photoLayout || layout == photoPreviewLayout) return photoLayout;
        return layout == pollLayout || layout == todoLayout || layout == contactsLayout || layout == documentLayout || layout == audioLayout || layout == locationLayout ? layout : null;
    }

    private boolean hasOriGramDraftContent(AttachAlertLayout owner) {
        if (owner == null) return false;
        if (owner == photoLayout || owner == contactsLayout) return owner.getSelectedItemsCount() > 0;
        if (owner == documentLayout) return documentLayout.hasOriGramDocumentSelection();
        if (owner == audioLayout) return audioLayout.hasOriGramMusicSelection();
        if (owner == locationLayout) return locationLayout.hasOriGramLocationDraft();
        return owner instanceof ChatAttachAlertPollLayout && ((ChatAttachAlertPollLayout) owner).hasOriGramPollDraft();
    }

    boolean canKeepOriGramDocumentSelection() {
        return usesOriGramDraftLimit() && documentLayout != null
                && documentLayout.hasOriGramDocumentSelection();
    }

    boolean canKeepOriGramMusicSelection() {
        return usesOriGramDraftLimit() && audioLayout != null && audioLayout.hasOriGramMusicSelection();
    }

    private boolean usesOriGramDraftLimit() {
        return isOriGramChatAttachment() && !isPollAttach && !restrictEphemeralMessageTypes
                && editingMessageObject == null && oriGramChatDraftKey() != null;
    }

    private boolean ownsOriGramOpenedSlot(String key, AttachAlertLayout owner) {
        return oriGramOpenedDraftInfo != null && oriGramOpenedDraftOwner == owner
                && java.util.Objects.equals(key, oriGramOpenedDraftKey);
    }

    private void clearOriGramDraftReservations() {
        oriGramDraftReservations.clear();
        oriGramDraftReservationHosts.remove(this);
    }

    private static boolean oriGramDraftSlotsReady(String key) {
        return key != null && oriGramDiskLoaded.contains(key)
                && !oriGramManagementDeleting.containsKey(key);
    }

    public static boolean isOriGramAttachmentDraftListReady(String key) {
        return oriGramDraftSlotsReady(key);
    }

    /** Only the exact detached committed record may enter the existing restore path. */
    public static boolean canContinueOriGramSavedAttachment(String key, long id, int kind) {
        if (!oriGramDraftSlotsReady(key) || id == 0) return false;
        OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        return draft != null && draft.diskCommitted && !draft.savingAssets
                && draft.info.kind == kind && !oriGramOpenedDraftIds(key).contains(id);
    }

    // Reserve room across every attachment window for the same chat/topic.
    private boolean reserveOriGramDraftSlot(AttachAlertLayout layout) {
        final AttachAlertLayout owner = oriGramDraftOwner(layout);
        if (owner == null || !usesOriGramDraftLimit()) return false;
        final String key = oriGramChatDraftKey();
        if (!java.util.Objects.equals(key, oriGramDraftReservationHosts.get(this))) {
            clearOriGramDraftReservations();
        }
        oriGramDraftReservationHosts.put(this, key);
        if (ownsOriGramOpenedSlot(key, owner)) return true;
        if (!oriGramDraftSlotsReady(key)) {
            loadOriGramAttachmentDrafts(key, (ChatActivity) baseFragment);
            return false;
        }

        // Opened logical drafts count even when their editor becomes empty.
        // Its own reservation does not count a second time.
        java.util.Set<Long> opened = oriGramOpenedDraftIds(key);
        int reservations = 0;
        for (java.util.Map.Entry<ChatAttachAlert, String> entry :
                new java.util.ArrayList<>(oriGramDraftReservationHosts.entrySet())) {
            ChatAttachAlert picker = entry.getKey();
            if (picker == null || !key.equals(entry.getValue())) continue;
            if (picker.oriGramOpenedDraftInfo != null
                    && key.equals(picker.oriGramOpenedDraftKey)) {
                opened.add(picker.oriGramOpenedDraftInfo.id);
            }
            java.util.Iterator<AttachAlertLayout> it = picker.oriGramDraftReservations.iterator();
            while (it.hasNext()) {
                AttachAlertLayout other = it.next();
                if (picker.ownsOriGramOpenedSlot(key, other)) continue;
                if (other != picker.oriGramDraftOwner(picker.currentAttachLayout)
                        && !(picker == this && other == owner)
                        && !picker.hasOriGramDraftContent(other)) {
                    it.remove();
                    continue;
                }
                reservations++;
            }
        }
        java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        int detached = 0;
        if (drafts != null) {
            for (OriGramAttachmentDraft draft : drafts) if (!opened.contains(draft.info.id)) detached++;
        }
        int unknown = oriGramUnsupportedDraftCounts.getOrDefault(key, 0);
        if (!OriGramDraftCapacity.canReserve(true, detached + unknown, opened.size(), reservations,
                oriGramDraftReservations.contains(owner), false,
                ((ChatActivity) baseFragment).getOriGramAttachmentDraftCapacity())) return false;
        oriGramDraftReservations.add(owner);
        return true;
    }

    boolean isOriGramDraftLimitReached(AttachAlertLayout layout) {
        return usesOriGramDraftLimit() && oriGramDraftOwner(layout) != null && !reserveOriGramDraftSlot(layout);
    }

    private void showOriGramDraftLimitNotice() {
        BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider)
                .createErrorBulletin(getString(R.string.OriGramAttachmentDraftLimitTitle), resourcesProvider).show();
    }

    public void notifyOriGramDraftLimitOnOpen() {
        // Reserve capacity if available, but don't cover the picker with an
        // advisory bulletin. A replacement is offered when saving instead.
        reserveOriGramDraftSlot(currentAttachLayout);
    }

    private void storeOriGramDraft(String key, OriGramAttachmentDraft draft, AttachAlertLayout owner) {
        java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.get(key);
        if (drafts == null) {
            drafts = new java.util.ArrayList<>();
            oriGramChatMediaDrafts.put(key, drafts);
        }
        if (oriGramOpenedDraftInfo != null && oriGramOpenedDraftOwner == owner
                && java.util.Objects.equals(key, oriGramOpenedDraftKey)) {
            final OriGramAttachmentDraftInfo info = draft.info;
            draft.info = info.withId(oriGramOpenedDraftInfo.id);
            drafts.add(Math.min(oriGramOpenedDraftIndex, drafts.size()), draft);
            clearOriGramOpenedDraft();
        } else {
            // New drafts appear at the right end of the composer row.
            // Appending leaves the restored editor's original index intact.
            drafts.add(draft);
        }
        persistOriGramDraft(key, draft, 0);
    }

    private OriGramAttachmentDraft captureOriGramFormDraft(ChatAttachAlertPollLayout layout) {
        final ChatAttachAlertPollLayout.OriGramPollDraft snapshot = layout.captureOriGramPollDraft();
        if (snapshot == null) return null;
        final OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        draft.poll = snapshot;
        draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(), !snapshot.todo, snapshot.todo, layout.getOriGramFilledAnswerCount(), snapshot.title);
        return draft;
    }

    private boolean storeOriGramPollDraft(String key, ChatAttachAlertPollLayout layout) {
        if (key == null || layout == null || !layout.hasOriGramPollDraft() || !reserveOriGramDraftSlot(layout)) return false;
        final OriGramAttachmentDraft draft = captureOriGramFormDraft(layout);
        if (draft == null) return false;
        storeOriGramDraft(key, draft, layout);
        oriGramDraftReservations.remove(layout);
        return true;
    }

    private OriGramAttachmentDraft captureOriGramContactsDraft(ChatAttachAlertContactsLayout layout, CharSequence caption) {
        final ChatAttachAlertContactsLayout.OriGramContactsDraft snapshot = layout.captureOriGramContactsDraft(caption);
        if (snapshot == null) return null;
        final OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        draft.contacts = snapshot;
        draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(), false, false, true, snapshot.contacts.size(), null);
        return draft;
    }

    private OriGramAttachmentDraft captureOriGramDocumentsDraft(CharSequence caption) {
        final OriGramDraftDocumentCodec.Snapshot snapshot = documentLayout.captureOriGramDocumentDraft(caption);
        if (snapshot == null) return null;
        final OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        draft.documents = snapshot;
        draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(),
                OriGramDraftDiskQueue.DOCUMENTS, snapshot.count(), null);
        return draft;
    }

    private OriGramAttachmentDraft captureOriGramMusicDraft(CharSequence caption) {
        final OriGramDraftMusicCodec.Snapshot snapshot = audioLayout.captureOriGramMusicDraft(caption);
        if (snapshot == null) return null;
        final OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        draft.music = snapshot;
        draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(),
                OriGramDraftDiskQueue.MUSIC, snapshot.tracks.size(), null);
        return draft;
    }

    private OriGramAttachmentDraft captureOriGramLocationDraft() {
        final OriGramDraftLocationCodec.Point point = locationLayout.captureOriGramLocationDraft();
        if (point == null) return null;
        final OriGramAttachmentDraft draft = new OriGramAttachmentDraft();
        draft.location = point;
        draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(),
                OriGramDraftDiskQueue.LOCATION, 1, null);
        return draft;
    }

    public boolean saveOriGramChatMediaDraft() {
        if (!isShowing() || isDismissed() || sent || editingMessageObject != null
                || restrictEphemeralMessageTypes || isPollAttach) return false;
        final boolean gallery = photoLayout != null && photoLayout.getSelectedItemsCount() > 0
                && (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout);
        final ChatAttachAlertPollLayout form = currentAttachLayout == pollLayout ? pollLayout
                : currentAttachLayout == todoLayout ? todoLayout : null;
        final boolean hasForm = form != null && form.hasOriGramPollDraft();
        final boolean hasContacts = contactsLayout != null && currentAttachLayout == contactsLayout
                && contactsLayout.getSelectedItemsCount() > 0;
        final boolean hasDocuments = documentLayout != null && currentAttachLayout == documentLayout
                && documentLayout.hasOriGramDocumentSelection();
        final boolean hasMusic = audioLayout != null && currentAttachLayout == audioLayout
                && audioLayout.hasOriGramMusicSelection();
        final boolean hasLocation = locationLayout != null && currentAttachLayout == locationLayout
                && locationLayout.hasOriGramLocationDraft();
        if (!gallery && !hasForm && !hasContacts && !hasDocuments && !hasMusic && !hasLocation) return false;
        final String key = oriGramChatDraftKey();
        if (key == null) {
            if (gallery && isOriGramChatAttachment() && !UserConfig.getInstance(currentAccount).isClientActivated()) {
                photoLayout.discardOriGramGallerySelection();
            }
            return false;
        }
        // Never interpret an unfinished header query as an empty chat.
        // The current selection stays in the picker until the user retries.
        if (!oriGramDraftSlotsReady(key) && !ownsOriGramOpenedSlot(key, oriGramDraftOwner(currentAttachLayout))) {
            loadOriGramAttachmentDrafts(key, (ChatActivity) baseFragment);
            return false;
        }
        final boolean replace = !reserveOriGramDraftSlot(currentAttachLayout);
        // No replacement is possible when all slots are held by editors.
        if (replace && (!hasOriGramChatMediaDraft(key) || hasOriGramPendingDraftReplacement(key))) return false;
        final OriGramAttachmentDraft draft;
        if (hasForm) {
            draft = captureOriGramFormDraft(form);
            if (draft == null) return false;
            oriGramFormDraftTransferred = form;
            oriGramDraftReservations.remove(form);
        } else if (hasContacts) {
            draft = captureOriGramContactsDraft(contactsLayout, getCommentView().getText());
            if (draft == null) return false;
            oriGramDraftReservations.remove(contactsLayout);
        } else if (hasDocuments) {
            draft = captureOriGramDocumentsDraft(getCommentView().getText());
            if (draft == null) return false;
            oriGramDraftReservations.remove(documentLayout);
        } else if (hasMusic) {
            draft = captureOriGramMusicDraft(getCommentView().getText());
            if (draft == null) return false;
            oriGramDraftReservations.remove(audioLayout);
        } else if (hasLocation) {
            draft = captureOriGramLocationDraft();
            if (draft == null) return false;
            oriGramDraftReservations.remove(locationLayout);
        } else {
            final int count = photoLayout.getSelectedItemsCount();
            if (!oriGramAttachmentMinimized && !oriGramGalleryMinimizing && currentAttachLayout == photoLayout) {
                photoLayout.gridView.stopScroll();
                photoLayout.rememberOriGramGalleryPosition();
            }
            draft = new OriGramAttachmentDraft();
            draft.gallery = photoLayout.takeOriGramGalleryDraft();
            draft.info = new OriGramAttachmentDraftInfo(newOriGramAttachmentDraftId(), false, false, count, null);
            oriGramDraftReservations.remove(photoLayout);
        }
        if (replace) {
            oriGramDeferredComposerTarget = null;
            oriGramPendingDraftReplacements.put(key, draft);
        } else {
            storeOriGramDraft(key, draft, oriGramDraftOwner(currentAttachLayout));
        }
        // Transfer ownership before removing the window. The chat can open an
        // entirely new attachment session while the saved draft remains in its composer.
        dismissForHostRecreation();
        ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
        return true;
    }

    private static TLRPC.TL_textWithEntities oriGramFormPreviewText(CharSequence text, int account) {
        final TLRPC.TL_textWithEntities result = new TLRPC.TL_textWithEntities();
        final CharSequence fixed = ChatAttachAlertPollLayout.getFixedString(text);
        if (TextUtils.isEmpty(fixed)) {
            result.text = "";
            result.entities = new ArrayList<>();
            return result;
        }
        // Entity extraction operates on an independent copy, never on a saved draft.
        final CharSequence[] copy = {AnimatedEmojiSpan.cloneSpans(new SpannableStringBuilder(fixed))};
        final ArrayList<TLRPC.MessageEntity> entities = MediaDataController.getInstance(account).getEntities(copy, true);
        result.text = copy[0].toString();
        result.entities = entities == null ? new ArrayList<>() : entities;
        for (int i = result.entities.size() - 1; i >= 0; i--) {
            final TLRPC.MessageEntity entity = result.entities.get(i);
            if (entity.offset < 0 || entity.offset >= result.text.length()) {
                result.entities.remove(i);
            } else {
                entity.length = Math.min(entity.length, result.text.length() - entity.offset);
                if (entity.length <= 0) result.entities.remove(i);
            }
        }
        return result;
    }

    private static MessageObject buildOriGramFormDraftPreview(OriGramAttachmentDraft draft, ChatActivity chat) {
        final ChatAttachAlertPollLayout.OriGramPollDraft form = draft.poll;
        final int account = chat.getCurrentAccount();
        final TLRPC.TL_message msg = new TLRPC.TL_message();
        msg.id = -1;
        msg.date = (int) (System.currentTimeMillis() / 1000L);
        msg.out = true;
        msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
        msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
        msg.message = "";
        final TLRPC.TL_textWithEntities title = oriGramFormPreviewText(form.question, account);
        if (TextUtils.isEmpty(title.text)) title.text = getString(form.todo ? R.string.Todo : R.string.Poll);
        final ArrayList<TLRPC.TL_textWithEntities> answers = new ArrayList<>();
        final ArrayList<Integer> answerSourceIndexes = new ArrayList<>();
        if (form.answers != null) {
            for (int i = 0; i < Math.min(form.answersCount, form.answers.length); i++) {
                final TLRPC.TL_textWithEntities answer = oriGramFormPreviewText(form.answers[i], account);
                if (!TextUtils.isEmpty(answer.text) || (!form.todo && form.medias.get(i) != null)) {
                    if (TextUtils.isEmpty(answer.text)) answer.text = "…";
                    answers.add(answer);
                    answerSourceIndexes.add(i);
                }
            }
        }
        if (form.todo) {
            final TLRPC.TL_messageMediaToDo media = new TLRPC.TL_messageMediaToDo();
            media.todo = new TLGen_TodoList();
            media.todo.title = title;
            media.todo.others_can_append = form.allowMarking && form.allowAdding;
            media.todo.others_can_complete = form.allowMarking;
            for (TLRPC.TL_textWithEntities answer : answers) {
                final TLGen_TodoItem task = new TLGen_TodoItem();
                task.title = answer;
                task.id = media.todo.list.size() + 1;
                media.todo.list.add(task);
            }
            msg.media = media;
        } else {
            final TLRPC.TL_messageMediaPoll media = new TLRPC.TL_messageMediaPoll();
            media.poll = new TLGen_Poll_poll();
            media.poll.id = -draft.info.id;
            media.poll.question = title;
            media.poll.public_voters = !form.anonymousPoll;
            media.poll.multiple_choice = form.multipleChoice;
            media.poll.quiz = form.quizPoll;
            media.poll.open_answers = form.allowAddingOptions;
            media.poll.revoting_disabled = !form.allowRevoting;
            media.poll.shuffle_answers = form.shuffleOptions;
            media.poll.subscribers_only = form.subscribersOnly;
            media.poll.creator = true;
            media.poll.hide_results_until_close = form.hideResults;
            for (TLRPC.TL_textWithEntities text : answers) {
                final TLRPC.PollAnswer answer = new TLRPC.TL_pollAnswer();
                answer.text = text;
                answer.option = new byte[] {(byte) (48 + media.poll.answers.size())};
                media.poll.answers.add(answer);
            }
            media.results = new TLGen_PollResults_pollResults();
            // The editor's row indexes include empty answers; the preview's do not.
            form.applyPreviewMedia(msg, media, answerSourceIndexes);
            final TLRPC.TL_textWithEntities solution = oriGramFormPreviewText(form.solution, account);
            if (!TextUtils.isEmpty(solution.text)) {
                media.results.solution = solution.text;
                media.results.solution_entities = solution.entities;
                media.results.flags |= 16;
            }
            final TLRPC.TL_textWithEntities description = oriGramFormPreviewText(form.description, account);
            msg.message = description.text;
            msg.entities = description.entities;
            msg.media = media;
        }
        final MessageObject object = new MessageObject(account, msg, true, false);
        object.sendPreview = true;
        object.notime = true;
        object.isOutOwnerCached = true;
        return object;
    }

    /** Read-only preview uses the same chat cells and blur as the picker counter. */
    public static boolean showOriGramAttachmentDraftPreview(String key, long id, ChatActivity chat, Theme.ResourcesProvider resources) {
        final OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft == null || !draft.hasContent() || chat.getParentActivity() == null
                || chat.getChatActivityEnterView() == null) return false;
        if (!draft.hasCurrentGalleryOriginals()) return false;
        final View anchor = chat.getChatActivityEnterView().getSendButtonInternal();
        if (!(anchor instanceof ChatActivityEnterView.SendButton) || anchor.getWidth() <= 0 || anchor.getHeight() <= 0) return false;
        final int account = chat.getCurrentAccount();
        final ArrayList<MessageObject> messages = new ArrayList<>();
        if (draft.location != null) {
            final TLRPC.TL_message msg = new TLRPC.TL_message();
            msg.id = 1;
            msg.out = true;
            msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
            msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
            // Read-only preview: no map tile request just to inspect a draft.
            msg.message = getString(R.string.ChatLocation) + "\n" + draft.location.label();
            final MessageObject object = new MessageObject(account, msg, true, false);
            object.sendPreview = true;
            object.notime = true;
            object.isOutOwnerCached = true;
            messages.add(object);
        } else if (draft.music != null) {
            final StringBuilder names = new StringBuilder();
            for (OriGramDraftMusicCodec.Track track : draft.music.tracks) {
                if (names.length() > 3500) { names.append("\n…"); break; }
                if (names.length() != 0) names.append('\n');
                names.append(track.name());
            }
            final TLRPC.TL_message msg = new TLRPC.TL_message();
            msg.id = 1;
            msg.out = true;
            msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
            msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
            msg.message = TextUtils.isEmpty(draft.music.caption) ? names.toString()
                    : OriGramDraftPresentation.safePreview(draft.music.caption) + "\n\n" + names;
            final MessageObject object = new MessageObject(account, msg, true, false);
            object.sendPreview = true;
            object.notime = true;
            object.isOutOwnerCached = true;
            messages.add(object);
        } else if (draft.documents != null) {
            // Read-only filename preview; never try to upload or render a local file.
            final StringBuilder names = new StringBuilder();
            for (OriGramDraftDocumentCodec.Source source : draft.documents.files) {
                if (names.length() > 3500) { names.append("\n…"); break; }
                if (names.length() != 0) names.append('\n');
                names.append(source.name());
            }
            for (OriGramDraftDocumentCodec.Remote remote : draft.documents.messages) {
                if (names.length() > 3500) { names.append("\n…"); break; }
                if (names.length() != 0) names.append('\n');
                names.append(TextUtils.isEmpty(remote.name) ? getString(R.string.ChatDocument) : remote.name);
            }
            final TLRPC.TL_message msg = new TLRPC.TL_message();
            msg.id = 1;
            msg.out = true;
            msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
            msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
            msg.message = TextUtils.isEmpty(draft.documents.caption) ? names.toString()
                    : OriGramDraftPresentation.safePreview(draft.documents.caption) + "\n\n" + names;
            final MessageObject object = new MessageObject(account, msg, true, false);
            object.sendPreview = true;
            object.notime = true;
            object.isOutOwnerCached = true;
            messages.add(object);
        } else if (draft.poll != null) {
            messages.add(buildOriGramFormDraftPreview(draft, chat));
        } else if (draft.contacts != null) {
            if (!TextUtils.isEmpty(draft.contacts.caption)) {
                final TLRPC.TL_message msg = new TLRPC.TL_message();
                msg.id = messages.size() + 1;
                msg.out = true;
                msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
                msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
                final CharSequence[] caption = { new android.text.SpannableStringBuilder(draft.contacts.caption) };
                msg.entities = MediaDataController.getInstance(account).getEntities(caption, true);
                msg.message = caption[0].toString();
                final MessageObject object = new MessageObject(account, msg, true, false);
                object.sendPreview = true;
                object.notime = true;
                object.isOutOwnerCached = true;
                messages.add(object);
            }
            ChatAttachAlertContactsLayout.OriGramContactsDraft resolved = draft.contactsForUse(account);
            if (resolved == null) return false;
            for (TLGen_User contact : ChatAttachAlertContactsLayout.getOriGramDraftPreviewUsers(resolved, account)) {
                final TLRPC.TL_message msg = new TLRPC.TL_message();
                msg.id = messages.size() + 1;
                msg.out = true;
                msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
                msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
                msg.media = new TLRPC.TL_messageMediaContact();
                msg.media.phone_number = contact.phone == null ? "" : contact.phone;
                msg.media.first_name = contact.first_name == null ? "" : contact.first_name;
                msg.media.last_name = contact.last_name == null ? "" : contact.last_name;
                msg.media.user_id = contact.id;
                msg.media.vcard = !contact.restriction_reason.isEmpty()
                        && contact.restriction_reason.get(0).text.startsWith("BEGIN:VCARD")
                        ? contact.restriction_reason.get(0).text : "";
                final MessageObject object = new MessageObject(account, msg, true, false);
                object.sendPreview = true;
                object.notime = true;
                object.isOutOwnerCached = true;
                messages.add(object);
            }
        } else {
            long group = 0;
            for (Object selected : draft.gallery.order) {
                final Object entry = draft.gallery.photos.get(selected);
                if (!(entry instanceof MediaController.PhotoEntry)) continue;
                final MediaController.PhotoEntry photo = (MediaController.PhotoEntry) entry;
                final String path = !photo.isVideo && photo.imagePath != null ? photo.imagePath : photo.path;
                if (TextUtils.isEmpty(path)) continue;
                if (messages.size() % 10 == 0) group = Utilities.random.nextLong();
                final TLRPC.TL_message msg = new TLRPC.TL_message();
                msg.id = messages.size() + 1;
                msg.out = true;
                msg.from_id = MessagesController.getInstance(account).getPeer(UserConfig.getInstance(account).getClientUserId());
                msg.peer_id = MessagesController.getInstance(account).getPeer(chat.getDialogId());
                msg.attachPath = path;
                msg.grouped_id = draft.gallery.order.size() > 1 ? group : 0;
                final int orientation = photo.isVideo && photo.videoOrientation >= 0 ? photo.videoOrientation : photo.orientation;
                final int w = Math.max(1, orientation / 90 % 2 != 0 ? photo.height : photo.width);
                final int h = Math.max(1, orientation / 90 % 2 != 0 ? photo.width : photo.height);
                if (photo.isVideo) {
                    msg.media = new TLRPC.TL_messageMediaDocument();
                    msg.media.document = new TLRPC.TL_document();
                    msg.media.document.mime_type = "video/mp4";
                    final TLRPC.TL_documentAttributeVideo attr = new TLRPC.TL_documentAttributeVideo();
                    attr.w = w;
                    attr.h = h;
                    attr.duration = photo.duration;
                    msg.media.document.attributes.add(attr);
                } else {
                    msg.media = new TLRPC.TL_messageMediaPhoto();
                    msg.media.photo = new TLRPC.TL_photo();
                    final TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
                    size.w = w;
                    size.h = h;
                    size.location = new TLRPC.TL_fileLocationToBeDeprecated();
                    msg.media.photo.sizes.add(size);
                }
                msg.media.spoiler = photo.hasSpoiler;
                msg.message = OriGramDraftPresentation.safePreview(photo.caption);
                final MessageObject object = new MessageObject(account, msg, true, false);
                object.sendPreviewEntry = photo;
                object.sendPreview = true;
                object.notime = true;
                object.isOutOwnerCached = true;
                messages.add(object);
            }
        }
        if (messages.isEmpty()) return false;
        final MessageSendPreview preview = new MessageSendPreview(chat.getParentActivity(), resources);
        preview.setEditOnly(true);
        preview.setReleaseTouchesOnDismiss(true);
        preview.setSendButton((ChatActivityEnterView.SendButton) anchor, false, v -> {});
        preview.setMessageObjects(messages);
        final long previewEpoch = ++draft.previewEpoch;
        preview.setOnDismissListener(dialog -> {
            if (findOriGramDraft(key, id) == draft && draft.previewEpoch == previewEpoch
                    && !draft.loadingContent && !draft.preparingWorkingCopy && draft.afterAssetSave == null) {
                // The fading dialog owns its own MessageObjects. Never discard
                // media here: another reader or uploader may still use the files.
                draft.releaseCommittedContent();
                trimOriGramDraftCache();
            }
        });
        preview.show();
        return true;
    }

    public boolean restoreOriGramAttachmentDraft(long id) {
        final String key = oriGramChatDraftKey();
        if (key == null || !isShowing() || isDismissed() || restrictEphemeralMessageTypes
                || editingMessageObject != null || currentAttachLayout != photoLayout) return false;
        final OriGramAttachmentDraft draft = findOriGramDraft(key, id);
        if (draft == null || !draft.hasContent() || draft.savingAssets
                || draft.protectedAssetGeneration != null || !draft.hasCurrentGalleryOriginals()) return false;
        sent = false;
        if (draft.poll != null) {
            final ChatAttachAlertPollLayout form;
            if (draft.poll.todo) {
                if (!todoEnabled || !UserConfig.getInstance(currentAccount).isPremium()) return false;
                showTodoLayout(false);
                form = todoLayout;
            } else {
                if (!pollsEnabled) return false;
                showPollLayout(false, draft.poll.quizOnly ? Boolean.TRUE : null);
                form = pollLayout;
            }
            if (form == null || currentAttachLayout != form || !form.restoreOriGramPollDraft(draft.poll)) return false;
        } else if (draft.contacts != null) {
            if (!plainTextEnabled) return false;
            final TLGen_Chat currentChat = ((ChatActivity) baseFragment).getCurrentChat();
            if (currentChat != null && !ChatObject.hasAdminRights(currentChat) && currentChat.slowmode_enabled) return false;
            ChatAttachAlertContactsLayout.OriGramContactsDraft resolved = draft.contactsForUse(currentAccount);
            if (resolved == null) return false;
            openContactsLayout(false);
            if (contactsLayout == null || currentAttachLayout != contactsLayout
                    || !contactsLayout.restoreOriGramContactsDraft(resolved)) return false;
            updateCountButton(0);
            getCommentView().setText(draft.contacts.caption);
        } else if (draft.location != null) {
            if (!plainTextEnabled || !AndroidUtilities.isMapsInstalled(baseFragment)) return false;
            if (locationLayout == null) {
                layouts[5] = locationLayout = new ChatAttachAlertLocationLayout(this, getContext(), resourcesProvider, true);
                locationLayout.setDelegate((location, live, notify, scheduleDate, payStars) ->
                        ((ChatActivity) baseFragment).didSelectLocation(location, live, notify, scheduleDate, payStars));
            }
            showLayout(locationLayout, LAYOUT_TYPE_LOCATION, false);
            if (currentAttachLayout != locationLayout || !locationLayout.restoreOriGramLocationDraft(draft.location)) return false;
        } else if (draft.music != null) {
            if (!musicEnabled) return false;
            openAudioLayout(false);
            if (audioLayout == null || !audioLayout.canRestoreOriGramMusicDraft(draft.music)) {
                BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider)
                        .createErrorBulletin(getString(R.string.AccessError), resourcesProvider).show();
                return false;
            }
            showLayout(audioLayout, LAYOUT_TYPE_MUSIC, false);
            if (currentAttachLayout != audioLayout || !audioLayout.restoreOriGramMusicDraft(draft.music,
                    draft.resolvedDocuments == null && draft.music.remotes().isEmpty() ? new ArrayList<>() : draft.resolvedDocuments)) return false;
            updateCountButton(0);
            getCommentView().setText(draft.music.caption);
        } else if (draft.documents != null) {
            if (!documentsEnabled) return false;
            openDocumentsLayout(false);
            if (documentLayout == null || !documentLayout.canRestoreOriGramDocumentDraft(draft.documents)) {
                BulletinFactory.of(sizeNotifierFrameLayout, resourcesProvider)
                        .createErrorBulletin(getString(R.string.AccessError), resourcesProvider).show();
                return false;
            }
            showLayout(documentLayout, LAYOUT_TYPE_DOCUMENTS, false);
            if (currentAttachLayout != documentLayout || !documentLayout.restoreOriGramDocumentDraft(draft.documents,
                    draft.resolvedDocuments == null && draft.documents.messages.isEmpty() ? new ArrayList<>() : draft.resolvedDocuments)) return false;
            updateCountButton(0);
            getCommentView().setText(draft.documents.caption);
        } else if (draft.gallery != null) {
            if (!photosEnabled && !videosEnabled) return false;
            photoLayout.restoreOriGramGalleryDraft(draft.gallery);
            updateCountButton(0);
        } else {
            return false;
        }
        // Record its original position before transferring ownership.
        final java.util.ArrayList<OriGramAttachmentDraft> saved = oriGramChatMediaDrafts.get(key);
        oriGramOpenedDraftIndex = saved == null ? 0 : Math.max(0, saved.indexOf(draft));
        oriGramOpenedDraftInfo = draft.info;
        oriGramOpenedCommittedInfo = draft.diskCommitted ? draft.info : null;
        oriGramOpenedDraftKey = key;
        oriGramOpenedDraftOwner = oriGramDraftOwner(currentAttachLayout);
        removeOriGramDraft(key, draft);
        // A reopened draft retains its slot even after a width reduction.
        clearOriGramDraftReservations();
        oriGramDraftReservationHosts.put(this, key);
        final AttachAlertLayout owner = oriGramDraftOwner(currentAttachLayout);
        if (owner != null) oriGramDraftReservations.add(owner);
        ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
        return true;
    }

    private EditTextCaption oriGramMinimizedToolbarField;
    private float oriGramMinimizedChipDownX, oriGramMinimizedChipDownY;
    private float oriGramHeaderGestureStartTop;
    private boolean oriGramHeaderGestureStartAutomatic;
    private float oriGramMinimizedRestoreTop = -1f;
    private boolean oriGramMinimizedRestoreAutomatic;
    private TextView oriGramMinimizedChip;
    private org.telegram.ui.Components.chat.ChatInputViewsContainer oriGramMinimizedInputIsland;
    private final RectF oriGramMinimizedInputBounds = new RectF();
    private ViewTreeObserver oriGramComposerObserver;
    private final ViewTreeObserver.OnPreDrawListener oriGramComposerPreDraw = () -> {
        positionOriGramMinimizedChip();
        return true;
    };
    private ValueAnimator oriGramChatKeyboardAnimator;
    private final int[] oriGramChatInputPosition = new int[2];
    private final int[] oriGramChatSheetPosition = new int[2];
    private final Runnable oriGramChatKeyboardFrame = this::followOriGramChatKeyboard;

    public boolean isOriGramChatKeyboardMode() {
        return oriGramChatKeyboardMode || oriGramAttachmentMinimized;
    }

    public boolean isOriGramAttachmentMinimized() {
        return oriGramAttachmentMinimized;
    }

    private boolean canMinimizeOriGramGallery() {
        return isOriGramChatAttachment() && currentAttachLayout == photoLayout
                && photoLayout != null && !photoLayout.cameraOpened
                && nextAttachLayout == null && !isDismissed()
                && getOriGramChatInput() != null
                && getOriGramChatInput().getEditField() != null
                && getOriGramChatInput().getEditField().isShown();
    }

    private void updateOriGramMinimizedChip() {
        if (oriGramMinimizedChip == null || photoLayout == null) return;
        final int count = photoLayout.getSelectedItemsCount();
        oriGramMinimizedChip.setText(Integer.toString(count));
        oriGramMinimizedChip.setContentDescription(getString(R.string.ChatGallery) + ", " + count);
        final int color = getThemedColor(Theme.key_glass_defaultIcon);
        oriGramMinimizedChip.setTextColor(color);
        final Drawable icon = ContextCompat.getDrawable(getContext(), R.drawable.msg_media_gallery);
        if (icon != null) {
            icon.mutate();
            icon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            icon.setBounds(0, 0, dp(15), dp(15));
            oriGramMinimizedChip.setCompoundDrawables(null, icon, null, null);
        }
        // The dialog keeps the touch target; the chat draws its foreground and background.
        if (oriGramMinimizedInputIsland != null) oriGramMinimizedInputIsland.invalidate();
    }

    private void positionOriGramMinimizedChip() {
        if (oriGramMinimizedChip == null) return;
        final ChatActivityEnterView input = getOriGramChatInput();
        final org.telegram.ui.Components.chat.ChatInputViewsContainer island = baseFragment instanceof ChatActivity
                ? ((ChatActivity) baseFragment).chatInputViewsContainer : null;
        if (oriGramMinimizedInputIsland != island) {
            if (oriGramMinimizedInputIsland != null) {
                oriGramMinimizedInputIsland.setOriGramMediaBumpSlideForeground(null);
                oriGramMinimizedInputIsland.setOriGramMediaBump(false);
            }
            oriGramMinimizedInputIsland = island;
        }
        if (input == null || !input.isAttachedToWindow() || !input.isShown()
                || input.getEditField() == null || !input.getEditField().isShown()
                || island == null || !island.getOriGramMediaBumpAnchor(oriGramMinimizedInputBounds)
                || passcodeView != null && passcodeView.getVisibility() == View.VISIBLE) {
            if (island != null) {
                island.setOriGramMediaBumpSlideForeground(null);
                island.setOriGramMediaBump(false);
            }
            oriGramMinimizedChip.setVisibility(View.INVISIBLE);
            return;
        }
        island.setOriGramMediaBump(true);
        // Keep the foreground in the chat from the start, including when a
        // predictive-back gesture captures the chat in a hardware layer.
        island.setOriGramMediaBumpSlideForeground(oriGramMinimizedChip);
        island.getLocationOnScreen(oriGramChatInputPosition);
        container.getLocationOnScreen(oriGramChatSheetPosition);
        final float progress = island.getOriGramMediaBumpProgress();
        final float left = oriGramChatInputPosition[0] - oriGramChatSheetPosition[0]
                + oriGramMinimizedInputBounds.centerX() - oriGramMinimizedChip.getWidth() / 2f;
        final float top = oriGramChatInputPosition[1] - oriGramChatSheetPosition[1]
                + oriGramMinimizedInputBounds.top - island.getOriGramMediaBumpHeight() / 2f - oriGramMinimizedChip.getHeight() / 2f;
        oriGramMinimizedChip.setTranslationX(left - oriGramMinimizedChip.getLeft());
        oriGramMinimizedChip.setTranslationY(top - oriGramMinimizedChip.getTop());
        // A transparent, visible view still receives taps and swipe-to-dismiss.
        oriGramMinimizedChip.setAlpha(0f);
        // While expanded, only the underlying chat draws the bump. The
        // transparent dialog touch target must not intercept gallery touches.
        oriGramMinimizedChip.setVisibility(oriGramAttachmentMinimized
                && (oriGramMinimizedChipGesture || progress > .15f) ? View.VISIBLE : View.INVISIBLE);
    }

    private boolean minimizeOriGramGalleryOnBack() {
        if (oriGramGalleryMinimizing) return true;
        if (oriGramAttachmentMinimized || !canMinimizeOriGramGallery()
                || photoLayout.getSelectedItemsCount() <= 0) return false;
        if (isOriGramDraftLimitReached(photoLayout) && !hasOriGramChatMediaDraft(oriGramChatDraftKey())) {
            oriGramDeferredComposerTarget = null;
            dismiss();
            return true;
        }
        computeSheetMetrics();
        // Capture the intended landing before cancelling its animation. The
        // currently drawn edge can still be in the non-resting fullscreen morph.
        final float previousTop = getGalleryRestorableTop(sheetMetrics.sheetTop, sheetMetrics);
        oriGramHeaderGestureStartAutomatic = getGalleryRestorableAutomatic(previousTop, sheetMetrics);
        stopMediaHeaderFling();
        cancelGalleryListFling();
        releaseMediaHeaderDrag();
        minimizeOriGramGallery(previousTop);
        return true;
    }

    private void minimizeOriGramGallery(float previousTop) {
        minimizeOriGramGallery(previousTop, 0f);
    }

    private void minimizeOriGramGallery(float previousTop, float edgeSpeed) {
        if (!canMinimizeOriGramGallery()) return;
        if (photoLayout.getSelectedItemsCount() <= 0) {
            dismiss();
            return;
        }
        if (oriGramGalleryMinimizing || oriGramAttachmentMinimized) return;
        if (isOriGramDraftLimitReached(photoLayout) && !hasOriGramChatMediaDraft(oriGramChatDraftKey())) {
            oriGramDeferredComposerTarget = null;
            computeSheetMetrics();
            setAttachmentHeaderTop(clampManualTop(Float.MAX_VALUE, sheetMetrics, false));
            dismiss();
            return;
        }
        // Keep the actual release edge, including the overshoot below the
        // minimum. Do not clamp it back to the minimum before the exit.
        final float from = sheetMetrics.sheetTop;
        oriGramMinimizedRestoreTop = getGalleryRestorableTop(previousTop, sheetMetrics);
        oriGramMinimizedRestoreAutomatic = oriGramHeaderGestureStartAutomatic
                || isFullscreenGalleryOwner() && oriGramMinimizedRestoreTop <= sheetMetrics.insetTop + .5f;
        stopMediaHeaderFling();
        cancelGalleryListFling();
        finishOriGramChatKeyboard(true);
        cancelKeyboardPin();
        photoLayout.gridView.stopScroll();
        photoLayout.rememberOriGramGalleryPosition();
        if (manualGalleryAnchorTop < 0f || manualMediaTop < 0f) {
            manualGalleryAnchorTop = getGallerySavedNaturalTop(sheetMetrics);
        }
        final float to = Math.max(from, sheetMetrics.containerHeight);
        oriGramGalleryMinimizing = true;
        manualMediaTop = from;
        if (to - from <= .5f) {
            oriGramGalleryMinimizing = false;
            finishMinimizeOriGramGallery();
            return;
        }
        final ValueAnimator collapse = ValueAnimator.ofFloat(from, to);
        mediaHeaderFling = collapse;
        if (edgeSpeed > 0f) {
            collapse.setDuration(attachmentExitDuration(to - from, edgeSpeed));
            collapse.setInterpolator(attachmentExitCurve(to - from, collapse.getDuration(), edgeSpeed));
        } else {
            collapse.setDuration(Math.max(140L, Math.min(300L, Math.round(300f * (to - from)
                    / Math.max(1f, sheetMetrics.containerHeight - sheetMetrics.insetTop)))));
            collapse.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        }
        final int startDim = backDrawable.getAlpha();
        collapse.addUpdateListener(animation -> {
            if (mediaHeaderFling != collapse || isDismissed()) return;
            setAttachmentHeaderTop((Float) animation.getAnimatedValue());
            backDrawable.setAlpha(Math.round(startDim * (1f - animation.getAnimatedFraction())));
        });
        collapse.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (mediaHeaderFling != collapse) return;
                mediaHeaderFling = null;
                oriGramGalleryMinimizing = false;
                if (!isDismissed() && currentAttachLayout == photoLayout && nextAttachLayout == null) {
                    finishMinimizeOriGramGallery();
                }
            }
        });
        collapse.start();
    }

    private void finishMinimizeOriGramGallery() {
        // A minimized draft no longer needs its own modal window. Its bump is
        // owned by the chat, allowing a fresh picker and other saved drafts.
        if (saveOriGramChatMediaDraft()) return;
        if (isOriGramDraftLimitReached(photoLayout)) {
            oriGramDeferredComposerTarget = null;
            computeSheetMetrics();
            setAttachmentHeaderTop(clampManualTop(Float.MAX_VALUE, sheetMetrics, false));
            dismiss();
            return;
        }
        final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, false);
        if (manualMediaTop < 0f || manualGalleryAnchorTop < 0f) {
            manualGalleryAnchorTop = getGallerySavedNaturalTop(sheetMetrics);
            manualMediaTop = minimumTop;
            computeSheetMetrics();
        } else {
            setAttachmentHeaderTop(minimumTop);
        }
        setFocusable(false, false);
        oriGramAttachmentMinimized = true;
        updateOriGramHostPriorityBack();
        backDrawable.setAlpha(0);
        setOriGramChatKeyboardPassthrough(true);
        ((ChatActivity) baseFragment).onOriGramAttachmentKeyboardModeChanged(true);
        if (oriGramMinimizedChip == null) {
            oriGramMinimizedChip = new TextView(getContext());
            oriGramMinimizedChip.setGravity(Gravity.CENTER);
            oriGramMinimizedChip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
            oriGramMinimizedChip.setTypeface(AndroidUtilities.bold());
            oriGramMinimizedChip.setIncludeFontPadding(false);
            oriGramMinimizedChip.setCompoundDrawablePadding(dp(1));
            oriGramMinimizedChip.setPadding(dp(6), 0, dp(6), 0);
            oriGramMinimizedChip.setSingleLine(true);
            oriGramMinimizedChip.setOnClickListener(view -> restoreOriGramAttachment());
            oriGramMinimizedChip.setFocusable(true);
            oriGramMinimizedChip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            container.addView(oriGramMinimizedChip, new FrameLayout.LayoutParams(dp(58), dp(28), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        }
        updateOriGramMinimizedChip();
        final ChatActivityEnterView input = getOriGramChatInput();
        // The text-edit popup must be a subwindow of the attachment dialog,
        // just like message context menus. Otherwise our foreground count is
        // rendered above the chat's Copy/Paste toolbar.
        oriGramMinimizedToolbarField = input.getEditField();
        if (oriGramMinimizedToolbarField != null && getWindow() != null) {
            oriGramMinimizedToolbarField.hideActionMode();
            oriGramMinimizedToolbarField.setWindowView(getWindow().getDecorView());
        }
        if (oriGramComposerObserver == null || !oriGramComposerObserver.isAlive()) {
            oriGramComposerObserver = input.getViewTreeObserver();
            if (oriGramComposerObserver.isAlive()) oriGramComposerObserver.addOnPreDrawListener(oriGramComposerPreDraw);
        }
        containerView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        positionOriGramMinimizedChip();
        // Foreground follows the progress of the actual glass deformation.
        photoLayout.updateCameraPreviewVisibility();
        containerView.invalidate();
        container.invalidate();
        runOriGramDeferredComposerTap();
    }

    private void clearOriGramMinimizedAttachment() {
        clearOriGramMinimizedAttachment(false);
    }

    private void clearOriGramMinimizedAttachment(boolean keepBump) {
        oriGramChipFollow.stop();
        if (!oriGramAttachmentMinimized) {
            if (!keepBump) releaseOriGramMediaBump();
            return;
        }
        oriGramAttachmentMinimized = false;
        updateOriGramHostPriorityBack();
        oriGramMinimizedChipGesture = oriGramMinimizedChipSwipe = false;
        oriGramMinimizedRestoreTop = -1f;
        if (oriGramMinimizedToolbarField != null) {
            oriGramMinimizedToolbarField.hideActionMode();
            oriGramMinimizedToolbarField.setWindowView(oriGramMinimizedToolbarField.getRootView());
            oriGramMinimizedToolbarField = null;
        }
        if (keepBump) {
            if (oriGramMinimizedChip != null) oriGramMinimizedChip.setVisibility(View.INVISIBLE);
            if (oriGramMinimizedInputIsland != null) oriGramMinimizedInputIsland.restoreOriGramMediaBumpAfterDrag();
        } else {
            releaseOriGramMediaBump();
        }
        setOriGramChatKeyboardPassthrough(false);
        if (containerView != null) {
            containerView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            containerView.invalidate();
        }
        if (baseFragment instanceof ChatActivity) {
            ((ChatActivity) baseFragment).onOriGramAttachmentKeyboardModeChanged(false);
        }
    }

    private void releaseOriGramMediaBump() {
        oriGramChipFollow.stop();
        if (oriGramComposerObserver != null && oriGramComposerObserver.isAlive()) {
            oriGramComposerObserver.removeOnPreDrawListener(oriGramComposerPreDraw);
        }
        oriGramComposerObserver = null;
        if (oriGramMinimizedInputIsland != null) {
            oriGramMinimizedInputIsland.setOriGramMediaBumpSlideForeground(null);
            oriGramMinimizedInputIsland.setOriGramMediaBump(false);
            oriGramMinimizedInputIsland = null;
        }
        if (oriGramMinimizedChip != null) {
            oriGramMinimizedChip.animate().cancel();
            container.removeView(oriGramMinimizedChip);
            oriGramMinimizedChip = null;
        }
    }

    public void restoreOriGramAttachment() {
        if (!oriGramAttachmentMinimized || isDismissed() || photoLayout == null
                || currentAttachLayout != photoLayout) return;
        stopMediaHeaderFling();
        cancelGalleryListFling();
        releaseMediaHeaderDrag();
        cancelKeyboardPin();
        photoLayout.gridView.stopScroll();

        // Restore the edge that was visible before the collapse, not the
        // default opening height. Keep the hidden list and the edge independent
        // during the animation, then hand the edge back to the automatic list.
        updateLayout(photoLayout, false, 0);
        computeSheetMetrics();
        final float from = Math.max(sheetMetrics.containerHeight, clampManualTop(Float.MAX_VALUE, sheetMetrics, false));
        final float target = oriGramMinimizedRestoreTop >= 0f
                ? getGalleryRestorableTop(oriGramMinimizedRestoreTop, sheetMetrics)
                : getGalleryNativeOpeningTop(sheetMetrics);
        final boolean automatic = oriGramMinimizedRestoreAutomatic
                || isFullscreenGalleryOwner() && target <= sheetMetrics.insetTop + .5f;
        oriGramMinimizedRestoreTop = -1f;
        final float natural = getGalleryNaturalTopForItem(sheetMetrics, photoLayout.getCurrentItemTop());
        if (automatic && photoLayout.gridView.findViewHolderForAdapterPosition(0) != null) {
            // The automatic spacer must end at the restored height, not at
            // fullscreen. Release its manual clamp before changing its scroll.
            manualMediaTop = manualGalleryAnchorTop = -1f;
            mediaSheetOffset = 0f;
            galleryListControlsHeight = false;
            final int shift = Math.round(natural - target);
            if (shift != 0) photoLayout.gridView.scrollBy(0, shift);
            updateLayout(photoLayout, false, 0);
        }
        manualGalleryAnchorTop = getGalleryNaturalTopForItem(sheetMetrics, photoLayout.getCurrentItemTop());
        galleryListControlsHeight = automatic;
        // The minimized sheet is invisible below the window, not at the minimum stop.
        // Permit the reverse of the collapse flight until the saved edge is reached.
        oriGramGalleryExpanding = true;
        manualMediaTop = from;
        photoLayout.setVisibility(View.VISIBLE);
        photoLayout.gridView.setVisibility(View.VISIBLE);
        // The returning sheet covers the bump naturally; do not collapse
        // the chat's composer or remove its pending selection foreground.
        updateOriGramAttachmentWindowBackOwner();
        clearOriGramMinimizedAttachment(true);
        updateOriGramHostPriorityBack();
        computeSheetMetrics();
        if (Math.abs(from - target) < .5f) {
            oriGramGalleryExpanding = false;
            backDrawable.setAlpha(dimBehind ? dimBehindAlpha : 0);
            finishOriGramGalleryRestore(target, automatic);
        } else {
            final ValueAnimator opening = ValueAnimator.ofFloat(from, target);
            mediaHeaderFling = opening;
            opening.setDuration(220);
            opening.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            opening.addUpdateListener(animator -> {
                if (mediaHeaderFling != opening || currentAttachLayout != photoLayout
                        || nextAttachLayout != null || isDismissed()) return;
                manualMediaTop = (Float) animator.getAnimatedValue();
                backDrawable.setAlpha(dimBehind ? Math.round(dimBehindAlpha * animator.getAnimatedFraction()) : 0);
                computeSheetMetrics();
                containerView.invalidate();
            });
            opening.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (mediaHeaderFling != opening) return;
                    mediaHeaderFling = null;
                    oriGramGalleryExpanding = false;
                    if (currentAttachLayout == photoLayout && nextAttachLayout == null && !isDismissed()) {
                        finishOriGramGalleryRestore(target, automatic);
                    }
                }
            });
            opening.start();
        }
        updateLayout(photoLayout, false, 0);
        photoLayout.updateCameraPreviewVisibility();
        containerView.invalidate();
    }

    private void finishOriGramGalleryRestore(float target, boolean automatic) {
        updateLayout(photoLayout, false, 0);
        final float edge = clampManualTop(target, sheetMetrics, false);
        float natural = getGalleryNaturalTopForItem(sheetMetrics, photoLayout.getCurrentItemTop());
        if (automatic && Math.abs(natural - edge) > .5f
                && photoLayout.gridView.findViewHolderForAdapterPosition(0) != null) {
            // Transfer the translated edge into the list's own opening spacer.
            // The automatic mode must not retain the settling animation's anchor.
            galleryReturnStopsAtMinimum = false;
            manualMediaTop = manualGalleryAnchorTop = -1f;
            mediaSheetOffset = 0f;
            galleryListControlsHeight = false;
            photoLayout.gridView.scrollBy(0, Math.round(natural - edge));
            updateLayout(photoLayout, false, 0);
            natural = getGalleryNaturalTopForItem(sheetMetrics, photoLayout.getCurrentItemTop());
        }
        if (automatic && Math.abs(natural - edge) <= dp(1)) {
            // One owner again: subsequent scrolls use the native automatic
            // geometry rather than a translated, manually anchored grid.
            manualMediaTop = manualGalleryAnchorTop = -1f;
            mediaSheetOffset = 0f;
            galleryListControlsHeight = false;
        } else {
            manualMediaTop = edge;
            manualGalleryAnchorTop = natural;
            galleryListControlsHeight = automatic;
        }
        computeSheetMetrics();
        containerView.invalidate();
    }

    private ChatActivityEnterView getOriGramChatInput() {
        return !articlePicker && baseFragment instanceof ChatActivity ? ((ChatActivity) baseFragment).getChatActivityEnterView() : null;
    }

    private boolean canUseOriGramChatKeyboard() {
        return isOriGramChatAttachment() && nextAttachLayout == null && !isFocusable()
                && (currentAttachLayout == photoLayout || currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet()))
                && currentAttachLayout != null && (photoLayout == null || !photoLayout.cameraOpened)
                && (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible())
                && locationSearchTop < 0f && getOriGramBackgroundActivity() != null;
    }

    /**
     * The message menu is a popup subwindow. Give it this dialog's token,
     * rather than the underlying Activity's token, so Android puts it above
     * the attachment window and delivers touches to its real menu items.
     */
    @Nullable
    public View getOriGramMessagePopupAnchor() {
        if (!isShowing() || isDismissed() || getOriGramBackgroundActivity() == null
                || getWindow() == null) return null;
        final View decor = getWindow().getDecorView();
        return decor.isAttachedToWindow() && decor.getWindowToken() != null ? decor : null;
    }

    private float oriGramComposerRestBottom(AttachSheetMetrics m) {
        if (!isOriGramChatAttachment() || nextAttachLayout != null || isFocusable()
                || !(currentAttachLayout == photoLayout || currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet()))
                || photoLayout != null && photoLayout.cameraOpened
                || simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                || locationSearchTop >= 0f || m.containerHeight <= 0) return m.containerHeight;
        final ChatActivityEnterView input = getOriGramChatInput();
        final View field = input == null ? null : input.getEditField();
        if (field == null || !field.isShown() || !input.isShown()
                || !input.isAttachedToWindow() || input.getHeight() <= 0) return m.containerHeight;
        final WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(field);
        final boolean imeVisible = insets != null && insets.isVisible(WindowInsetsCompat.Type.ime());
        // Keep the keyboard-free geometry while the host's composer follows
        // the IME; otherwise the saved manual height would shrink with it.
        if (!oriGramChatKeyboardMode && !imeVisible) {
            input.getLocationOnScreen(oriGramChatInputPosition);
            containerView.getLocationOnScreen(oriGramChatSheetPosition);
            final float top = oriGramChatInputPosition[1] - oriGramChatSheetPosition[1]
                    + containerView.getTranslationY() - dp(6);
            final float reserve = m.containerHeight - top;
            if (top >= m.insetTop + m.headerRowHeight + dp(11)
                    && reserve > m.insetBottom && reserve <= m.containerHeight / 2f) {
                oriGramComposerRestInset = reserve;
            }
        }
        return Math.max(m.insetTop, m.containerHeight - oriGramComposerRestInset);
    }

    private float computeOriGramRestClipBottom(AttachSheetMetrics m) {
        if (!isManualChatAttachment() || currentAttachLayout == photoLayout || currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet())) {
            return m.containerHeight;
        }
        final float composerTop = oriGramComposerRestBottom(m);
        if (composerTop >= m.containerHeight) return m.containerHeight;
        final float headerBottom = m.sheetTop + m.headerRowHeight + dp(11);
        final float reveal = Math.max(0f, Math.min(1f, (headerBottom - composerTop + dp(44)) / dp(44)));
        // At the minimum only the header remains; let the actual chat
        // composer show through below it. A drag past the stop can still close.
        return AndroidUtilities.lerp(m.containerHeight,
                Math.min(m.containerHeight, Math.max(composerTop, headerBottom)), reveal);
    }

    private boolean handleOriGramComposerTransition(MotionEvent event) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            oriGramComposerTapTarget = null;
            oriGramComposerTapCancelled = false;
            if (oriGramAttachmentMinimized || oriGramChatKeyboardMode || currentAttachLayout != photoLayout
                    || !canUseOriGramChatKeyboard() || container == null) return false;
            container.getLocationOnScreen(oriGramMenuTouchOrigin);
            final float x = event.getRawX() - oriGramMenuTouchOrigin[0];
            final float y = event.getRawY() - oriGramMenuTouchOrigin[1];
            if (!isTouchOutsideSheet(x, y) && !isOriGramBackgroundTouchBelowSheet(y)) return false;
            final ChatActivityEnterView input = getOriGramChatInput();
            if (input == null) return false;
            oriGramComposerTapTarget = input.findOriGramComposerControl(event.getRawX(), event.getRawY());
            oriGramComposerTapX = event.getRawX();
            oriGramComposerTapY = event.getRawY();
            if (oriGramComposerTapTarget != null) clearOriGramHostSwipeDown();
            return oriGramComposerTapTarget != null;
        }
        if (oriGramComposerTapTarget == null) return false;
        if (event.getPointerCount() != 1 || Math.hypot(event.getRawX() - oriGramComposerTapX,
                event.getRawY() - oriGramComposerTapY) > ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2f) {
            oriGramComposerTapCancelled = true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            final View target = oriGramComposerTapTarget;
            oriGramComposerTapTarget = null;
            final ChatActivityEnterView input = getOriGramChatInput();
            if (action == MotionEvent.ACTION_UP && !oriGramComposerTapCancelled && input != null
                    && input.findOriGramComposerControl(event.getRawX(), event.getRawY()) == target
                    && canUseOriGramChatKeyboard() && currentAttachLayout == photoLayout) {
                // A second paperclip tap already points to this exact gallery.
                // Do not tear it down just to reopen the same single draft.
                if (target == input.getAttachButton()) return true;
                if (photoLayout.getSelectedItemsCount() > 0) {
                    if (canMinimizeOriGramGallery()) {
                        oriGramDeferredComposerTarget = target;
                        minimizeOriGramGalleryOnBack();
                    }
                } else {
                    oriGramDeferredComposerTarget = target;
                    dismiss();
                    if (!isDismissed()) oriGramDeferredComposerTarget = null;
                }
            }
        }
        return true;
    }

    private void runOriGramDeferredComposerTap() {
        final View target = oriGramDeferredComposerTarget;
        oriGramDeferredComposerTarget = null;
        final ChatActivityEnterView input = getOriGramChatInput();
        if (target == null || input == null) return;
        input.post(() -> {
            if (baseFragment == null || !baseFragment.isLastFragment() || getOriGramChatInput() != input
                    || !input.isAttachedToWindow()) return;
            input.performOriGramDeferredComposerTap(target);
        });
    }

    private boolean hitsOriGramChatInput(MotionEvent event) {
        final ChatActivityEnterView input = getOriGramChatInput();
        final View field = input == null ? null : input.getEditField();
        if (field == null || !field.isShown()) return false;
        field.getLocationOnScreen(oriGramChatInputPosition);
        final float x = event.getRawX() - oriGramChatInputPosition[0];
        final float y = event.getRawY() - oriGramChatInputPosition[1];
        return x >= 0f && x < field.getWidth() && y >= 0f && y < field.getHeight();
    }

    private void startOriGramChatKeyboard() {
        if (oriGramChatKeyboardMode || !canUseOriGramChatKeyboard() || isDismissed()) return;
        final ChatActivityEnterView input = getOriGramChatInput();
        if (input == null || input.getEditField() == null) return;
        stopMediaHeaderFling();
        final RecyclerView list = currentAttachLayout.getKeyboardList();
        if (list != null) list.stopScroll();
        computeSheetMetrics();
        oriGramChatKeyboardMode = true;
        oriGramChatKeyboardSeen = false;
        oriGramChatKeyboardClosing = false;
        oriGramChatKeyboardStarted = android.os.SystemClock.uptimeMillis();
        oriGramChatKeyboardDockTop = getOriGramHeaderDockTop(sheetMetrics);
        setOriGramChatKeyboardPassthrough(true);
        updateOriGramHostPriorityBack();
        ((ChatActivity) baseFragment).onOriGramAttachmentKeyboardModeChanged(true);
        animateOriGramChatKeyboard(1f);
        followOriGramChatKeyboard();
        // Wait for the activity to regain actual window focus before requesting its IME.
        containerView.postDelayed(() -> {
            if (!oriGramChatKeyboardMode || oriGramChatKeyboardClosing || isDismissed()) return;
            input.getEditField().requestFocus();
            AndroidUtilities.showKeyboard(input.getEditField());
        }, 80);
        containerView.postDelayed(() -> {
            if (!oriGramChatKeyboardMode || oriGramChatKeyboardSeen || oriGramChatKeyboardClosing || isDismissed()) return;
            input.getEditField().requestFocus();
            AndroidUtilities.showKeyboard(input.getEditField());
        }, 280);
    }

    private void followOriGramChatKeyboard() {
        if (!oriGramChatKeyboardMode || containerView == null || isDismissed()) return;
        final ChatActivityEnterView input = getOriGramChatInput();
        final View field = input == null ? null : input.getEditField();
        if (field == null || !field.isAttachedToWindow()) {
            finishOriGramChatKeyboard(false);
            return;
        }
        final WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(field);
        final int ime = insets == null ? 0 : insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
        final boolean keyboardVisible = ime > getSafeInsetBottom() + dp(20)
                || ((ChatActivity) baseFragment).isKeyboardVisible();
        if (keyboardVisible && !oriGramChatKeyboardSeen) {
            oriGramChatKeyboardSeen = true;
            // The IME may register its Back callback after the sheet has
            // switched windows. Reassert overlay ownership once, not per frame.
            refreshOriGramHostPriorityBack();
        }
        if (!oriGramChatKeyboardClosing && !keyboardVisible
                && (oriGramChatKeyboardSeen || android.os.SystemClock.uptimeMillis() - oriGramChatKeyboardStarted > 1500)) {
            oriGramChatKeyboardClosing = true;
            animateOriGramChatKeyboard(0f);
        }
        if (!oriGramChatKeyboardClosing) {
            field.getLocationOnScreen(oriGramChatInputPosition);
            containerView.getLocationOnScreen(oriGramChatSheetPosition);
            final float fieldTop = oriGramChatInputPosition[1] - oriGramChatSheetPosition[1];
            // Leave the actual message composer and the entire system keyboard
            // unobstructed. The collapsed header sits just above the composer.
            final float estimatedTop = sheetMetrics.containerHeight - Math.max(ime, getSafeInsetBottom())
                    - field.getHeight() - dp(22);
            final float dockBottom = Math.min(fieldTop - dp(10), estimatedTop);
            final float top = Math.max(sheetMetrics.insetTop, dockBottom - sheetMetrics.headerRowHeight - dp(12));
            if (Math.abs(top - oriGramChatKeyboardDockTop) >= .5f) {
                oriGramChatKeyboardDockTop = top;
                computeSheetMetrics();
                containerView.invalidate();
            }
        }
        if (oriGramChatKeyboardMode) {
            containerView.removeCallbacks(oriGramChatKeyboardFrame);
            containerView.postOnAnimation(oriGramChatKeyboardFrame);
        }
    }

    private void animateOriGramChatKeyboard(float target) {
        if (oriGramChatKeyboardAnimator != null) {
            final ValueAnimator old = oriGramChatKeyboardAnimator;
            oriGramChatKeyboardAnimator = null;
            old.cancel();
        }
        final ValueAnimator animator = ValueAnimator.ofFloat(oriGramChatKeyboardProgress, target);
        oriGramChatKeyboardAnimator = animator;
        animator.setDuration(target > 0f ? 240 : 280);
        animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(animation -> {
            oriGramChatKeyboardProgress = (Float) animation.getAnimatedValue();
            computeSheetMetrics();
            containerView.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (oriGramChatKeyboardAnimator != animator) return;
                oriGramChatKeyboardAnimator = null;
                if (target == 0f) finishOriGramChatKeyboard(false);
            }
        });
        animator.start();
    }

    public void hideOriGramChatKeyboard() {
        if (oriGramAttachmentMinimized) {
            final ChatActivityEnterView input = getOriGramChatInput();
            if (input != null) input.closeKeyboard();
            return;
        }
        if (!oriGramChatKeyboardMode) return;
        final ChatActivityEnterView input = getOriGramChatInput();
        if (input != null) input.closeKeyboard();
        if (!oriGramChatKeyboardClosing) {
            oriGramChatKeyboardClosing = true;
            animateOriGramChatKeyboard(0f);
        }
    }

    private void finishOriGramChatKeyboard(boolean hideKeyboard) {
        if (!oriGramChatKeyboardMode && oriGramChatKeyboardProgress == 0f) return;
        oriGramChatKeyboardMode = false;
        oriGramChatKeyboardClosing = false;
        oriGramChatKeyboardProgress = 0f;
        if (oriGramChatKeyboardAnimator != null) {
            final ValueAnimator old = oriGramChatKeyboardAnimator;
            oriGramChatKeyboardAnimator = null;
            old.cancel();
        }
        if (containerView != null) containerView.removeCallbacks(oriGramChatKeyboardFrame);
        if (hideKeyboard) {
            final ChatActivityEnterView input = getOriGramChatInput();
            if (input != null) input.closeKeyboard();
        }
        setOriGramChatKeyboardPassthrough(false);
        updateOriGramHostPriorityBack();
        if (baseFragment instanceof ChatActivity) ((ChatActivity) baseFragment).onOriGramAttachmentKeyboardModeChanged(false);
        if (containerView != null && !isDismissed()) {
            computeSheetMetrics();
            containerView.invalidate();
        }
    }

    @Override
    public void setFocusable(boolean value, boolean showKeyboard) {
        if (value && oriGramChatKeyboardMode) finishOriGramChatKeyboard(true);
        super.setFocusable(value, showKeyboard);
        updateOriGramHostPriorityBack();
    }

    private float oriGramChatKeyboardClipBottom(AttachSheetMetrics m) {
        final float restBottom = oriGramRestClipBottom > 0f
                ? Math.min(m.containerHeight, oriGramRestClipBottom) : m.containerHeight;
        return AndroidUtilities.lerp(restBottom,
                Math.min(m.containerHeight, m.sheetTop + m.headerRowHeight + dp(12)), oriGramChatKeyboardProgress);
    }

    @Override
    protected boolean isOriGramBackgroundTouchBelowSheet(float y) {
        if (containerView == null || isOpening()) return false;
        if (oriGramAttachmentMinimized) return true;
        final float visibleBottom = oriGramChatKeyboardClipBottom(sheetMetrics);
        return visibleBottom < sheetMetrics.containerHeight
                && y >= containerView.getY() + visibleBottom;
    }

    private MotionEvent oriGramHostSwipeDown;
    private ActionBarLayout oriGramHostSwipeOwner;
    private final int[] oriGramHostSwipeLocation = new int[2];

    public boolean canFollowOriGramHostSlide() {
        return isShowing() && !isDismissed() && getOriGramBackgroundActivity() != null;
    }

    public void setOriGramHostSlideX(float x) {
        if (container != null) container.setTranslationX(x);
        positionOriGramMinimizedChip();
    }

    private void clearOriGramHostSwipeDown() {
        if (oriGramHostSwipeDown != null) {
            oriGramHostSwipeDown.recycle();
            oriGramHostSwipeDown = null;
        }
    }

    private boolean forwardOriGramHostSwipe(ActionBarLayout owner, MotionEvent event) {
        final MotionEvent local = MotionEvent.obtain(event);
        try {
            owner.getLocationOnScreen(oriGramHostSwipeLocation);
            local.offsetLocation(event.getRawX() - event.getX() - oriGramHostSwipeLocation[0],
                    event.getRawY() - event.getY() - oriGramHostSwipeLocation[1]);
            return owner.dispatchOriGramAttachmentSwipe(local);
        } finally {
            local.recycle();
        }
    }

    private boolean hitsOriGramAttachmentTabs(MotionEvent event) {
        if (buttonsRecyclerViewWrapper == null || !buttonsRecyclerViewWrapper.isShown()
                || buttonsRecyclerViewWrapper.getAlpha() <= .01f) return false;
        buttonsRecyclerViewWrapper.getLocationOnScreen(oriGramHostSwipeLocation);
        final float x = event.getRawX() - oriGramHostSwipeLocation[0];
        final float y = event.getRawY() - oriGramHostSwipeLocation[1];
        return x >= 0f && x < buttonsRecyclerViewWrapper.getWidth()
                && y >= 0f && y < buttonsRecyclerViewWrapper.getHeight();
    }

    private boolean dispatchOriGramHostSwipe(MotionEvent event) {
        final int action = event.getActionMasked();
        if (oriGramHostSwipeOwner != null) {
            final ActionBarLayout owner = oriGramHostSwipeOwner;
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                oriGramHostSwipeOwner = null;
            }
            forwardOriGramHostSwipe(owner, event);
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            clearOriGramHostSwipeDown();
            // The attachment selector owns the entire gesture, even at its scroll ends.
            // Never replay its DOWN into the underlying chat's back recognizer.
            if (hitsOriGramAttachmentTabs(event)) return false;
            if (!canFollowOriGramHostSlide() || !(baseFragment.getParentLayout() instanceof ActionBarLayout)
                    || !(currentAttachLayout == photoLayout || oriGramAttachmentMinimized)) return false;
            container.getLocationOnScreen(oriGramHostSwipeLocation);
            final float x = event.getRawX() - oriGramHostSwipeLocation[0];
            final float y = event.getRawY() - oriGramHostSwipeLocation[1];
            boolean onPanel = !oriGramAttachmentMinimized && !isTouchOutsideSheet(x, y)
                    && !isOriGramBackgroundTouchBelowSheet(y);
            if (oriGramAttachmentMinimized && oriGramMinimizedChip != null && oriGramMinimizedChip.isShown()) {
                oriGramMinimizedChip.getLocationOnScreen(oriGramHostSwipeLocation);
                final float cx = event.getRawX() - oriGramHostSwipeLocation[0];
                final float cy = event.getRawY() - oriGramHostSwipeLocation[1];
                onPanel = cx >= 0 && cy >= 0 && cx < oriGramMinimizedChip.getWidth()
                        && cy < oriGramMinimizedChip.getHeight();
            }
            if (onPanel) oriGramHostSwipeDown = MotionEvent.obtain(event);
        } else if (oriGramHostSwipeDown != null) {
            if (action == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1) {
                final float dx = event.getRawX() - oriGramHostSwipeDown.getRawX();
                final float dy = Math.abs(event.getRawY() - oriGramHostSwipeDown.getRawY());
                final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (dy > slop && dy >= Math.abs(dx) || dx < -slop) {
                    clearOriGramHostSwipeDown();
                } else if (dx >= AndroidUtilities.getPixelsInCM(0.4f, true) && dx / 3f > dy
                        && canFollowOriGramHostSlide() && baseFragment.getParentLayout() instanceof ActionBarLayout) {
                    final ActionBarLayout owner = (ActionBarLayout) baseFragment.getParentLayout();
                    forwardOriGramHostSwipe(owner, oriGramHostSwipeDown);
                    clearOriGramHostSwipeDown();
                    if (forwardOriGramHostSwipe(owner, event)) {
                        // Cancel the original picker/chip target without handing it the remaining swipe.
                        final MotionEvent cancel = MotionEvent.obtain(event);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        try {
                            dispatchTouchEvent(cancel);
                        } finally {
                            cancel.recycle();
                        }
                        oriGramHostSwipeOwner = owner;
                        return true;
                    }
                    owner.dispatchOriGramAttachmentSwipe(null);
                }
            } else if (action != MotionEvent.ACTION_MOVE || event.getPointerCount() != 1) {
                clearOriGramHostSwipeDown();
            }
        }
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(@NonNull MotionEvent event) {
        if (oriGramGalleryMinimizing || oriGramGalleryExpanding) return true;
        final int action = event.getActionMasked();
        // The album menu can extend above the sheet's visible edge. Route
        // its complete gesture directly to the overlay before background
        // forwarding, outside-dismiss and chat swipe handling.
        if (action == MotionEvent.ACTION_DOWN) {
            oriGramClosingHeaderMenuGesture = headerMenuOverlay != null
                    && headerMenuOverlay.getVisibility() == View.VISIBLE;
        }
        if (oriGramClosingHeaderMenuGesture) {
            if (headerMenuOverlay != null && headerMenuOverlay.isOpened()) {
                headerMenuOverlay.getLocationOnScreen(oriGramMenuTouchOrigin);
                final MotionEvent menuEvent = MotionEvent.obtain(event);
                try {
                    menuEvent.offsetLocation(event.getRawX() - event.getX() - oriGramMenuTouchOrigin[0],
                            event.getRawY() - event.getY() - oriGramMenuTouchOrigin[1]);
                    headerMenuOverlay.dispatchTouchEvent(menuEvent);
                } finally {
                    menuEvent.recycle();
                }
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                oriGramClosingHeaderMenuGesture = false;
            }
            return true;
        }
        if (dispatchOriGramHostSwipe(event)) return true;
        if (action == MotionEvent.ACTION_DOWN) {
            oriGramChatInputGesture = !oriGramAttachmentMinimized
                    && canUseOriGramChatKeyboard() && hitsOriGramChatInput(event);
            oriGramChatInputDownX = event.getRawX();
            oriGramChatInputDownY = event.getRawY();
            oriGramClosingChatMenuGesture = false;
        }
        // A message popup belongs to a different window. Activity.dispatchTouchEvent
        // does not generate its normal outside-touch notification.
        if (action == MotionEvent.ACTION_DOWN && oriGramAttachmentMinimized && isOriGramChatAttachment()
                && baseFragment instanceof ChatActivity
                && (currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet()) || usesUnifiedMediaSheet(currentAttachLayout))) {
            final ChatActivity chat = (ChatActivity) baseFragment;
            if (chat.scrimPopupWindow != null && chat.scrimPopupWindow.isShowing()) {
                final View popup = chat.scrimPopupWindow.getContentView();
                if (popup != null) {
                    popup.getLocationOnScreen(oriGramMenuTouchOrigin);
                    final float x = event.getRawX() - oriGramMenuTouchOrigin[0];
                    final float y = event.getRawY() - oriGramMenuTouchOrigin[1];
                    if (x < 0 || y < 0 || x >= popup.getWidth() || y >= popup.getHeight()) {
                        oriGramClosingChatMenuGesture = true;
                        chat.closeMenu();
                    }
                }
            }
        }
        if (oriGramClosingChatMenuGesture) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                oriGramClosingChatMenuGesture = false;
            }
            return true;
        }
        if (handleOriGramComposerTransition(event)) {
            oriGramChatInputGesture = false;
            return true;
        }
        if (oriGramAttachmentMinimized && oriGramMinimizedChip != null) {
            final View chip = oriGramMinimizedChip;
            chip.getLocationOnScreen(oriGramMenuTouchOrigin);
            final float x = event.getRawX() - oriGramMenuTouchOrigin[0];
            final float y = event.getRawY() - oriGramMenuTouchOrigin[1];
            if (action == MotionEvent.ACTION_DOWN) {
                oriGramMinimizedChipGesture = chip.isShown() && x >= 0 && x < chip.getWidth()
                        && y >= 0 && y < chip.getHeight();
                oriGramMinimizedChipSwipe = false;
                oriGramMinimizedChipDownX = event.getRawX();
                oriGramMinimizedChipDownY = event.getRawY();
            }
            if (oriGramMinimizedChipGesture) {
                final float dx = event.getRawX() - oriGramMinimizedChipDownX;
                final float dy = event.getRawY() - oriGramMinimizedChipDownY;
                final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                final boolean startSwipe = action == MotionEvent.ACTION_MOVE
                        && !oriGramMinimizedChipSwipe && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx);
                if (startSwipe) {
                    oriGramMinimizedChipSwipe = true;
                    oriGramChipFollow.snap(1f);
                }
                if (!oriGramMinimizedChipSwipe || startSwipe) {
                    final MotionEvent local = MotionEvent.obtain(event);
                    local.offsetLocation(x - event.getX(), y - event.getY());
                    if (startSwipe) local.setAction(MotionEvent.ACTION_CANCEL);
                    try {
                        chip.dispatchTouchEvent(local);
                    } finally {
                        local.recycle();
                    }
                }
                // The touch slop is a dead zone, not part of the visual travel.
                // Give the deformation a full, finger-sized range after it.
                final float dismissDistance = slop + dp(56);
                if (oriGramMinimizedChipSwipe && action == MotionEvent.ACTION_MOVE
                        && oriGramMinimizedInputIsland != null) {
                    // The same threshold drives the visible deformation and the
                    // release decision. Reversing the gesture restores the bump.
                    final float travel = dismissDistance - slop;
                    final float drag = Math.max(0f, Math.abs(dy) - slop);
                    // Upward movement stretches the same glass; reversing the
                    // gesture returns it through its normal resting shape.
                    final float progress = dy < 0f
                            ? 1f + .75f * (1f - (float) Math.exp(-2f * drag / travel))
                            : 1f - Math.min(1f, drag / travel);
                    oriGramChipFollow.setTarget(progress);
                }
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    oriGramChipFollow.stop();
                    final boolean wasSwipe = oriGramMinimizedChipSwipe;
                    final boolean discard = action == MotionEvent.ACTION_UP
                            && wasSwipe && dy >= dismissDistance;
                    final boolean expand = action == MotionEvent.ACTION_UP
                            && wasSwipe && dy <= -dismissDistance;
                    oriGramMinimizedChipGesture = oriGramMinimizedChipSwipe = false;
                    if (expand) {
                        restoreOriGramAttachment();
                    } else if (discard) {
                        // This explicit gesture discards the entire pending attachment.
                        // Release the picking state now instead of retaining it
                        // until the next open.
                        if (oriGramMinimizedInputIsland != null) {
                            oriGramMinimizedInputIsland.setOriGramMediaBumpDragProgress(0f);
                        }
                        if (photoLayout != null) {
                            photoLayout.discardOriGramGallerySelection();
                        }
                        dismiss(true);
                    } else if (wasSwipe && oriGramMinimizedInputIsland != null) {
                        oriGramMinimizedInputIsland.restoreOriGramMediaBumpAfterDrag();
                    }
                }
                return true;
            }
        }
        final boolean handled = super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            final boolean inputTap = action == MotionEvent.ACTION_UP && oriGramChatInputGesture
                    && wasLastOriGramGestureOnBackground() && hitsOriGramChatInput(event)
                    && Math.hypot(event.getRawX() - oriGramChatInputDownX, event.getRawY() - oriGramChatInputDownY)
                        <= ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2f;
            oriGramChatInputGesture = false;
            if (inputTap) startOriGramChatKeyboard();
        }
        return handled;
    }

    @Override
    protected Activity getOriGramBackgroundActivity() {
        // Only a genuinely minimized gallery may forward touches to the chat.
        if (!oriGramAttachmentMinimized || !isOriGramChatAttachment() || !baseFragment.isLastFragment()
                || passcodeView != null && passcodeView.getVisibility() == View.VISIBLE
                || currentAttachLayout == null
                || !(currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet()) || usesUnifiedMediaSheet(currentAttachLayout))
                || (currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet())) && simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                || nextAttachLayout != null || confirmationAlertShown
                || photoLayout != null && photoLayout.cameraOpened
                || headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE
                || messageSendPreview != null && messageSendPreview.isShowing()
                || getCommentView() != null && getCommentView().isPopupShowing()) {
            return null;
        }
        return baseFragment.getParentActivity();
    }

    private boolean oriGramShowWithoutAnimation, oriGramSkipCurrentOpenAnimation;

    private boolean isOriGramHostImeVisible() {
        final ChatActivityEnterView input = getOriGramChatInput();
        final View field = input == null ? null : input.getEditField();
        final WindowInsetsCompat insets = field == null ? null : ViewCompat.getRootWindowInsets(field);
        return isOriGramChatAttachment() && input != null
                && (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())
                || ((ChatActivity) baseFragment).isKeyboardVisible());
    }

    private void updateOriGramAttachmentWindowBackOwner() {
        // Keep predictive progress on the Activity, including when its
        // keyboard is already visible. The overlay callback, not a change
        // of window focus, gives the attachment priority over the host IME.
        setOriGramActivityBackRouting(supportsOriGramAttachmentBack() && baseFragment != null
                && baseFragment.getParentActivity() instanceof LaunchActivity);
    }

    public void setShowWithoutAnimation(boolean value) {
        oriGramShowWithoutAnimation = value;
    }

    @Override
    public void show() {
        // AttachSheetDialog starts its open after layout/insets. Latch the
        // request here, because the caller resets it as soon as show returns.
        oriGramSkipCurrentOpenAnimation = oriGramShowWithoutAnimation;
        // The host Activity supplies the predictive gesture frames; it
        // keeps its input connection even when opening above a visible IME.
        updateOriGramAttachmentWindowBackOwner();
        if (isOriGramChatAttachment()) {
            dimBehind = true;
            // Keep the chat IME owned by the Activity while the sheet opens.
        }
        openTransitionFinished = false;
        super.show();
        reserveOriGramDraftSlot(currentAttachLayout);
        // Dialog.show applies its final window flags after onStart. Check the
        // actual owner again rather than relying on pre-attachment attributes.
        refreshOriGramHostPriorityBack();
        buttonPressed = false;
        updateDoneItemEnabled();
        applyNavigationBar();
        if (hasOverridenWebviewBackgroundColor) {
            hasOverridenWebviewBackgroundColor = false;
            overrideBackgroundColor = false;
            actionBar.updateColors();
            actionBar.invalidate();
            updateSimpleHeaderColors();
            onCurrentLayoutAnimatorChanged();
        }
    }

    public static final int EDITMEDIA_TYPE_ANY = -1;
    public static final int EDITMEDIA_TYPE_PHOTOVIDEO = 0;
    public static final int EDITMEDIA_TYPE_FILE = 1;
    public static final int EDITMEDIA_TYPE_MUSIC = 2;

    public void setEditingMessageObject(int type, MessageObject messageObject) {
        if (messageObject != null) {
            if (photoLayout != null) {
                photoLayout.clearSelectedPhotos();
            }
        }
        if (editingMessageObject == messageObject && editType == type) {
            return;
        }
        editingMessageObject = messageObject;
        if (editingMessageObject != null && editingMessageObject.hasValidGroupId()) {
            if (editingMessageObject.isMusic())
                type = EDITMEDIA_TYPE_MUSIC;
            else if (editingMessageObject.isDocument())
                type = EDITMEDIA_TYPE_FILE;
            else
                type = EDITMEDIA_TYPE_PHOTOVIDEO;
        }
        editType = type;
        if (editingMessageObject != null) {
            maxSelectedPhotos = 1;
            allowOrder = false;
        } else {
            maxSelectedPhotos = -1;
            allowOrder = true;
        }
        buttonsAdapter.notifyDataSetChanged();
        updateCountButton(0);
    }

    public MessageObject getEditingMessageObject() {
        return editingMessageObject;
    }

    protected void applyCaption() {
        if (getCommentView().length() <= 0) {
            return;
        }
        currentAttachLayout.applyCaption(getCommentView().getText());
    }

    private boolean sendPressed(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (buttonPressed) {
            return false;
        }
        if (articlePicker) {
            setButtonPressed(true);
            delegate.didPressedButton(7, true, true, 0, 0, 0, false, false, 0);
            return false;
        }
        if (baseFragment instanceof ChatActivity) {
            ChatActivity chatActivity = (ChatActivity) baseFragment;
            TLGen_Chat chat = chatActivity.getCurrentChat();
            TLGen_User user = chatActivity.getCurrentUser();
            if (user != null || ChatObject.isChannel(chat) && chat.megagroup || !ChatObject.isChannel(chat)) {
                MessagesController.getNotificationsSettings(currentAccount).edit().putBoolean("silent_" + chatActivity.getDialogId(), !notify).commit();
            }
        }
        if (checkCaption(getCommentView().getText())) {
            return true;
        }
        applyCaption();

        if (animatorEphemeralMessageVisibility.getValue()) {
            setButtonPressed(true);
            delegate.didPressedButton(7, true, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, false, 0);
            return true;
        } else {
            return AlertsCreator.ensurePaidMessageConfirmation(currentAccount, getDialogId(), (currentAttachLayout == null ? 1 : currentAttachLayout.getSelectedItemsCount()) + getAdditionalMessagesCount(), payStars -> {
                setButtonPressed(true);
                delegate.didPressedButton(7, true, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, false, payStars);
            });
        }
    }

    public void setButtonPressed(boolean pressed) {
        buttonPressed = pressed;
    }

    private void openArticleAudioWithPermission() {
        if (destroyed || articleAudioPermissionRequested) return;
        if (!musicEnabled && checkCanRemoveRestrictionsByBoosts()) return;
        final Activity activity = baseFragment == null ? null : baseFragment.getParentActivity();
        if (activity == null) return;
        final String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            try {
                articleAudioPermissionRequested = true;
                activity.requestPermissions(new String[]{permission}, REQUEST_ARTICLE_AUDIO_PERMISSION);
            } catch (Exception e) {
                articleAudioPermissionRequested = false;
                FileLog.e(e);
            }
            return;
        }
        openAudioLayout(true);
    }

    public void openAttachLayoutForType(int layoutType) {
        if (layoutType == LAYOUT_TYPE_MUSIC) {
            if (articlePicker) {
                openArticleAudioWithPermission();
                return;
            }
            if (!musicEnabled && checkCanRemoveRestrictionsByBoosts()) {
                return;
            }
            final Activity activity = baseFragment != null ? baseFragment.getParentActivity() : null;
            if (activity != null) {
                if (Build.VERSION.SDK_INT >= 33) {
                    if (activity.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        activity.requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                        return;
                    }
                } else if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    activity.requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                    return;
                }
            }
            openAudioLayout(true);
        } else if (layoutType == LAYOUT_TYPE_LOCATION) {
            if (!AndroidUtilities.isMapsInstalled(baseFragment)) {
                return;
            }
            if (locationLayout == null) {
                layouts[5] = locationLayout = new ChatAttachAlertLocationLayout(this, getContext(), resourcesProvider, !articlePicker && !isPollAttach && !restrictEphemeralMessageTypes);
                if (locationActivityDelegate != null) {
                    locationLayout.setDelegate(locationActivityDelegate);
                } else if (baseFragment instanceof ChatActivity) {
                    locationLayout.setDelegate((location, live, notify, scheduleDate, payStars) -> ((ChatActivity) baseFragment).didSelectLocation(location, live, notify, scheduleDate, payStars));
                }
            }
            showLayout(locationLayout);
        }
    }

    public void showLayout(AttachAlertLayout layout) {
        long newId = selectedId;
        if (layout == restrictedLayout) {
            newId = restrictedLayout.id;
        } else if (layout == photoLayout) {
            newId = LAYOUT_TYPE_PHOTO;
        } else if (layout == audioLayout) {
            newId = LAYOUT_TYPE_MUSIC;
        } else if (layout == documentLayout) {
            newId = LAYOUT_TYPE_DOCUMENTS;
        } else if (layout == contactsLayout) {
            newId = LAYOUT_TYPE_CONTACTS;
        } else if (layout == locationLayout) {
            newId = LAYOUT_TYPE_LOCATION;
        } else if (layout == pollLayout) {
            newId = LAYOUT_TYPE_POLL;
        } else if (layout == colorsLayout) {
            newId = 10;
        } else if (layout == quickRepliesLayout) {
            newId = LAYOUT_TYPE_REPLIES;
        } else if (layout == todoLayout) {
            newId = LAYOUT_TYPE_TODO;
        } else if (layout == emojiLayout) {
            newId = LAYOUT_TYPE_EMOJI;
        } else if (layout == stickersLayout) {
            newId = LAYOUT_TYPE_STICKERS;
        } else if (layout == richLayout) {
            newId = LAYOUT_TYPE_RICH;
        } else if (layout == gramLayout) {
            newId = LAYOUT_TYPE_MONEY;
        }
        showLayout(layout, newId);
    }

    private void showPollLayout(boolean animated, Boolean quiz) {
        if (pollLayout == null) {
            layouts[1] = pollLayout = new ChatAttachAlertPollLayout(this, getContext(), false, resourcesProvider, quiz);
            pollLayout.setDelegate((poll, caption, media, params, notify, scheduleDate, payStars) ->
                ((ChatActivity) baseFragment).sendPoll((TLRPC.TL_messageMediaPoll) poll, caption, media, params, notify, scheduleDate, payStars)
            );
        }
        showLayout(pollLayout, LAYOUT_TYPE_POLL, animated);
    }

    private void showTodoLayout(boolean animated) {
        if (todoLayout == null) {
            layouts[12] = todoLayout = new ChatAttachAlertPollLayout(this, getContext(), true, resourcesProvider, null);
            todoLayout.setDelegate((poll, caption, media, params, notify, scheduleDate, payStars) ->
                ((ChatActivity) baseFragment).sendTodo((TLRPC.TL_messageMediaToDo) poll, notify, scheduleDate, payStars)
            );
        }
        showLayout(todoLayout, LAYOUT_TYPE_TODO, animated);
    }

    public void setupPoll(Boolean quiz) {
        typeButtonsAvailable = false;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
        showPollLayout(false, quiz);
    }

    private void showLayout(AttachAlertLayout layout, long newId) {
        showLayout(layout, newId, true);
    }

    private void updateButtonsCheckedState() {
        final int count = buttonsRecyclerView.getChildCount();
        for (int a = 0; a < count; a++) {
            View child = buttonsRecyclerView.getChildAt(a);
            if (child instanceof AttachButton) {
                ((AttachButton) child).updateCheckedState(true);
            } else if (child instanceof AttachBotButton) {
                ((AttachBotButton) child).updateCheckedState(true);
            }
        }
    }

    // Only remember which file picker was visited, not its scroll/height geometry.
    private final java.util.HashSet<AttachAlertLayout> sharedVisitedTabs = new java.util.HashSet<>();

    boolean isReturningToSharedAttachment(AttachAlertLayout layout) {
        return usesSharedAttachmentSheet() && sharedVisitedTabs.contains(layout);
    }

    private void leaveSharedAttachmentTab(AttachAlertLayout layout) {
        if (!usesSharedAttachmentSheet() || layout == null
                || !(layout == locationLayout || isSharedListAttachment(layout))) return;
        final RecyclerView list = layout.getKeyboardList();
        if (list != null) list.stopScroll();
        sharedVisitedTabs.add(layout);
    }

    private void showLayout(AttachAlertLayout layout, long newId, boolean animated) {
        // a switch runs, also before its animator starts (the preview's slide waits for a pre-draw)
        if (viewChangeAnimator != null || nextAttachLayout != null || commentsAnimator != null) {
            return;
        }
        if (currentAttachLayout == layout) {
            currentAttachLayout.scrollToTop();
            return;
        }
        if (isShowing() && usesOriGramDraftLimit()) {
            final AttachAlertLayout from = oriGramDraftOwner(currentAttachLayout);
            final AttachAlertLayout to = oriGramDraftOwner(layout);
            if (from != to && hasOriGramDraftContent(from) && !reserveOriGramDraftSlot(from)) {
                showOriGramDraftLimitNotice();
                return;
            }
        }
        finishOriGramChatKeyboard(true);
        if (layout == todoLayout && !UserConfig.getInstance(currentAccount).isPremium()) {
            new PremiumFeatureBottomSheet(baseFragment, PremiumPreviewFragment.PREMIUM_FEATURE_TODO, false).show();
            return;
        }

        if (isShowing() && usesOriGramDraftLimit()) reserveOriGramDraftSlot(layout);

        if (currentAttachLayout == photoLayout && usesUnifiedMediaSheet(photoLayout)
                && !usesUnifiedMediaSheet(layout)) {
            cancelGalleryListFling();
            stopMediaHeaderFling();
        }

        // A tab change ends the previous header gesture; never combine taps across tabs.
        if (isSharedListAttachment(currentAttachLayout) && (mediaHeaderFling != null || attachmentHeaderDragging)) {
            stopMediaHeaderFling();
            settleSharedListHeader((SharedListHeight) currentAttachLayout,
                    clampManualTop(sheetMetrics.sheetTop, sheetMetrics, false));
        }
        leaveSharedAttachmentTab(currentAttachLayout);
        releaseMediaHeaderDrag();
        oriGramLastHeaderTap = 0L;

        animatorToggleCaptionSupported.setValue(newId == LAYOUT_TYPE_PHOTO, animated);
        animatorCurrentVisibleLayout.replace(newId, animated);

        botButtonWasVisible = false;
        botButtonProgressWasVisible = false;
        botMainButtonOffsetY = 0;
        botMainButtonTextView.setVisibility(View.GONE);
        botProgressView.setAlpha(0f);
        botProgressView.setScaleX(0.1f);
        botProgressView.setScaleY(0.1f);
        botProgressView.setVisibility(View.GONE);
        buttonsRecyclerViewWrapper.setAlpha(1f);
        buttonsRecyclerViewWrapper.setTranslationY(botMainButtonOffsetY);
        for (int i = 0; i < botAttachLayouts.size(); i++) {
            botAttachLayouts.valueAt(i).setMeasureOffsetY(0);
        }

        selectedId = newId;
        updateButtonsCheckedState();
        nextAttachLayout = layout;
        if (simpleActionBar != null) {
            simpleActionBar.closeMenuOverlay(false);
        }
        if (header.getAlpha() == 0) {
            updateHeaderOwner(nextAttachLayout);
        }
        header.setAvailable(nextAttachLayout.needsActionBar() != 0);
        // actionBarShadow.setVisibility(actionBar.getVisibility());
        closeHeaderSearch();
        currentAttachLayout.onHide();
        if (currentAttachLayout instanceof ChatAttachAlertRichLayout) {
            setTypeButtonsHidden(false, false);
        }
        if (nextAttachLayout == photoLayout) {
            photoLayout.setCheckCameraWhenShown(true);
        }
        nextAttachLayout.onShow(currentAttachLayout);
        nextAttachLayout.setVisibility(View.VISIBLE);
        onLayoutSwitchStart();

        if (layout.getParent() != null) {
            containerView.removeView(nextAttachLayout);
        }
        int index = containerView.indexOfChild(currentAttachLayout);
        if (nextAttachLayout.getParent() != containerView) {
            refreshDetachedLayoutColors(nextAttachLayout);
            containerView.addView(nextAttachLayout, nextAttachLayout == locationLayout ? index : index + 1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }

        Runnable onEnd = () -> {
            viewChangeAnimator = null;
            if ((currentAttachLayout != photoLayout && nextAttachLayout != photoPreviewLayout) && (currentAttachLayout != nextAttachLayout && currentAttachLayout != photoPreviewLayout)) {
                containerView.removeView(currentAttachLayout);
            }
            currentAttachLayout.setVisibility(View.GONE);
            currentAttachLayout.onHidden();
            nextAttachLayout.onShown();
            currentAttachLayout = nextAttachLayout;
            nextAttachLayout = null;
            sheetMetrics.itemTop[0] = sheetMetrics.itemTop[1];
            onLayoutSwitchEnd();

            updateHeaderOwner(currentAttachLayout);
            setCaptionAbove(captionAbove, false);
            applyHeaderSpec(true);
            destroyRetiredBotLayouts();
            // shown now: the layout decides the pin (see updatePinned)
            pinTestItemTop = Integer.MAX_VALUE;
            updateLayout(currentAttachLayout, true, 0);
        };

        if (!(currentAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview || nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview)) {
            if (animated) {
                // the sheet's edge goes from where it is down past the next layout's top, then springs to it; the layouts
                // ride it and cross-fade (see AttachSheetMetrics: switchFade, switchDip)
                final AttachSheetMetrics m = sheetMetrics;
                unpinForSwitch();
                computeSheetMetrics();
                m.switchFromTop = Math.max(m.restTop[0], 0);
                m.switchFromEdge = m.sheetTop;
                m.switchFade = 0;
                m.switchDip = 0;
                m.switching = true;
                nextAttachLayout.setAlpha(0.0f);
                final AttachAlertLayout fromLayout = currentAttachLayout;
                AnimatorSet animator = new AnimatorSet();
                animator.playTogether(
                        ObjectAnimator.ofFloat(currentAttachLayout, ATTACH_ALERT_LAYOUT_TRANSLATION, 0.0f, 1.0f),
                        ObjectAnimator.ofFloat(header, ChatAttachAlertHeader.ALPHA, header.getAlpha(), 0f)
                );
                animator.setDuration(180);
                animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                animator.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (viewChangeAnimator != animation) {
                            // replaced or reset (see resetForOpen): not this switch's to finish
                            return;
                        }
                        ATTACH_ALERT_LAYOUT_TRANSLATION.set(currentAttachLayout, 1.0f);
                        header.setAlpha(0f);
                        final float dip = dp(SWITCH_DIP_DP);
                        SpringAnimation springAnimation = new SpringAnimation(new FloatValueHolder(dip));
                        springAnimation.setSpring(new SpringForce(0));
                        springAnimation.getSpring().setDampingRatio(SWITCH_SPRING_DAMPING);
                        springAnimation.getSpring().setStiffness(SWITCH_SPRING_STIFFNESS);
                        springAnimation.addUpdateListener((animation12, value, velocity) -> {
                            m.switchDip = value / dip;
                            containerView.invalidate();
                        });
                        springAnimation.addEndListener((animation1, canceled, value, velocity) -> {
                            if (viewChangeAnimator != animation1) {
                                return;
                            }
                            m.switching = false;
                            m.switchDip = 0;
                            nextAttachLayout.setTranslationY(0);
                            nextAttachLayout.onContainerTranslationUpdated();
                            containerView.invalidate();
                            onEnd.run();
                            // hidden now: shown again it starts from its own place
                            fromLayout.setTranslationY(0);
                            updateSelectedPosition();
                        });
                        viewChangeAnimator = springAnimation;
                        springAnimation.start();
                    }
                });
                viewChangeAnimator = animator;
                ATTACH_ALERT_LAYOUT_TRANSLATION.set(currentAttachLayout, 0f);
                // Like the photo preview, a freshly attached tab needs its
                // first measure/layout before we start the animation clock.
                // Keep the outgoing tab visible while the incoming one lays out.
                containerView.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                    @Override
                    public boolean onPreDraw() {
                        containerView.getViewTreeObserver().removeOnPreDrawListener(this);
                        if (viewChangeAnimator != animator || nextAttachLayout != layout || isDismissed()) {
                            return true;
                        }
                        updateLayout(layout, false, 0);
                        computeSheetMetrics();
                        animator.start();
                        return true;
                    }
                });
            } else {
                currentAttachLayout.setAlpha(0.0f);
                onEnd.run();
                updateSelectedPosition();
                containerView.invalidate();
            }
        } else {
            int width = Math.max(nextAttachLayout.getWidth(), currentAttachLayout.getWidth());
            if (nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview) {
                nextAttachLayout.setTranslationX(width);
                if (currentAttachLayout instanceof ChatAttachAlertPhotoLayout) {
                    ChatAttachAlertPhotoLayout photoLayout = (ChatAttachAlertPhotoLayout) currentAttachLayout;
                    if (photoLayout.cameraView != null) {
                        photoLayout.cameraView.setVisibility(View.INVISIBLE);
                    }
                }
            } else {
                currentAttachLayout.setTranslationX(-width);
                if (nextAttachLayout == photoLayout) {
                    ChatAttachAlertPhotoLayout photoLayout = (ChatAttachAlertPhotoLayout) nextAttachLayout;
                    if (photoLayout.cameraView != null) {
                        photoLayout.cameraView.setVisibility(View.VISIBLE);
                    }
                }
            }
            nextAttachLayout.setAlpha(1);
            currentAttachLayout.setAlpha(1);
            if (animated) {
                ATTACH_ALERT_LAYOUT_TRANSLATION.set(currentAttachLayout, 0.0f);
                // started once the next layout is measured and laid out (the preview at its anchor), before its first
                // frame: the pin is decided from where it is, and the slide is the only writer of the header's alpha
                containerView.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                    @Override
                    public boolean onPreDraw() {
                        containerView.getViewTreeObserver().removeOnPreDrawListener(this);
                        if (nextAttachLayout != layout) {
                            return true;
                        }
                        startPreviewSlide(layout, onEnd);
                        return true;
                    }
                });
            } else {
                currentAttachLayout.onHideShowProgress(1f);
                nextAttachLayout.onHideShowProgress(1f);
                currentAttachLayout.onContainerTranslationUpdated();
                nextAttachLayout.onContainerTranslationUpdated();
                containerView.invalidate();
                ATTACH_ALERT_LAYOUT_TRANSLATION.set(currentAttachLayout, 1.0f);
                onEnd.run();
            }
        }

        if (actionBar != null) {
            final ChatAttachAlertBotWebViewLayout bot = layout instanceof ChatAttachAlertBotWebViewLayout ? (ChatAttachAlertBotWebViewLayout) layout : null;
            if (bot != null && bot.hasCustomActionBarBackground()) {
                // each bot keeps the header color it set: shown again, the header takes it back
                final int colorKey = bot.getCustomActionBarColorKey();
                // a color of the theme is taken again from the theme, it may have changed
                applyBotHeaderColor(colorKey >= 0 ? getThemedColor(colorKey) : bot.getCustomActionBarBackground(), bot.isCustomActionBarColorsOverride());
            } else if (hasOverridenWebviewBackgroundColor) {
                hasOverridenWebviewBackgroundColor = false;
                overrideBackgroundColor = false;
                actionBar.updateColors();
                actionBar.invalidate();
                updateSimpleHeaderColors();
                onCurrentLayoutAnimatorChanged();
            }

            final int menuWidth;
            if (newId == LAYOUT_TYPE_PHOTO || newId == LAYOUT_TYPE_LOCATION || newId == LAYOUT_TYPE_MONEY || layout instanceof ChatAttachAlertBotWebViewLayout) {
                menuWidth = dp(46);
            } else if (newId == LAYOUT_TYPE_DOCUMENTS) {
                menuWidth = dp(84);
            } else {
                menuWidth = 0;
            }
            actionBar.setForcedMenuWidth(menuWidth);
        }
    }


    /** The gallery and the preview slide over each other; the header goes to the next layout's pin state meanwhile. */
    private void startPreviewSlide(AttachAlertLayout layout, Runnable onEnd) {
        if (actionBarAnimation != null) {
            final AnimatorSet animator = actionBarAnimation;
            actionBarAnimation = null;
            animator.cancel();
        }
        final int itemTop = layout.getCurrentItemTop();
        final boolean showActionBar = itemTop != Integer.MAX_VALUE ? isPinnedAt(layout, itemTop) : header.isPinned();
        final float fromActionBarAlpha = header.getAlpha();
        final float toActionBarAlpha = showActionBar ? 1f : 0f;
        SpringAnimation springAnimation = new SpringAnimation(new FloatValueHolder(0));
        springAnimation.addUpdateListener((animation, value, velocity) -> {
            float f = value / 500f;
            ATTACH_ALERT_LAYOUT_TRANSLATION.set(currentAttachLayout, f);
            header.setAlpha(AndroidUtilities.lerp(fromActionBarAlpha, toActionBarAlpha, f));
            updateLayout(currentAttachLayout, false, 0);
            updateLayout(nextAttachLayout, false, 0);
        });
        springAnimation.addEndListener((animation, canceled, value, velocity) -> {
            if (viewChangeAnimator != animation) {
                return;
            }
            currentAttachLayout.onHideShowProgress(1f);
            nextAttachLayout.onHideShowProgress(1f);
            currentAttachLayout.onContainerTranslationUpdated();
            nextAttachLayout.onContainerTranslationUpdated();
            containerView.invalidate();
            onEnd.run();
        });
        springAnimation.setSpring(new SpringForce(500f));
        springAnimation.getSpring().setDampingRatio(1f);
        springAnimation.getSpring().setStiffness(1000.0f);
        springAnimation.start();

        viewChangeAnimator = springAnimation;
    }

    private void onCurrentLayoutAnimatorChanged(ReplaceAnimator<?> animator) {
        onCurrentLayoutAnimatorChanged();
    }

    private void onCurrentLayoutAnimatorChanged() {
        if (shadowDrawable == null || containerView == null) {
            return;
        }

        final int color = getShadowDrawableColor();
        Theme.setDrawableColor(shadowDrawable, color);
        sheetBackgroundColor = color;
        checkColorSourceColor(color);

        updateDoneItemEnabled();
        containerView.invalidate();
    }

    private void applyBotHeaderColor(int color, boolean override) {
        overrideBackgroundColor = override;
        overridenWebviewBackgroundColor = color;
        hasOverridenWebviewBackgroundColor = true;
        final BotWebViewMenuContainer.ActionBarColorsAnimating colors = new BotWebViewMenuContainer.ActionBarColorsAnimating();
        colors.setFrom(override ? color : 0, resourcesProvider);
        colors.setTo(override ? color : 0, resourcesProvider);
        actionBar.updateColors();
        colors.updateActionBar(actionBar, 1f);
        actionBar.invalidate();
        if (simpleActionBar != null) {
            final int textColor = colors.getColor(Theme.key_windowBackgroundWhiteBlackText);
            simpleActionBar.setTitleColor(textColor);
            simpleActionBar.setItemsColor(textColor, false);
            simpleActionBar.setItemsBackgroundColor(colors.getColor(Theme.key_actionBarWhiteSelector), false);
            simpleActionBar.updateButtonsGlassColors();
        }
        checkColorSourceColor(color);
    }

    private void checkColorSourceColor(int color) {
        if (hasOverridenWebviewBackgroundColor) {
            // a bot's header color stays under its header, whatever the sheet's own color; a color of the theme follows it
            final AttachAlertLayout shown = nextAttachLayout != null ? nextAttachLayout : currentAttachLayout;
            if (shown instanceof ChatAttachAlertBotWebViewLayout) {
                final int colorKey = ((ChatAttachAlertBotWebViewLayout) shown).getCustomActionBarColorKey();
                if (colorKey >= 0) {
                    overridenWebviewBackgroundColor = getThemedColor(colorKey);
                }
            }
            color = overridenWebviewBackgroundColor;
        }
        if (iBlur3SourceColor.getColor() != color) {
            iBlur3SourceColor.setColor(color);
            updateFadeColors();
            if (fadeHost != null) {
                fadeHost.invalidate();
            }
        }
    }

    private int getShadowDrawableColor() {
        return getShadowDrawableColor(false);
    }

    private int getShadowDrawableColor(boolean applyActionBar) {
        if (forceDarkTheme) {
            return getThemedColor(Theme.key_voipgroup_listViewBackground);
        }

        final boolean isDark = resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
        float isGray = 0;
        for (ListAnimator.Entry<Long> entry : animatorCurrentVisibleLayout) {
            long id = entry.item;
            if (id == LAYOUT_TYPE_PHOTO || id == LAYOUT_TYPE_MUSIC || id == LAYOUT_TYPE_DOCUMENTS || id == LAYOUT_TYPE_CONTACTS || id == LAYOUT_TYPE_LOCATION || id == LAYOUT_TYPE_POLL || id == LAYOUT_TYPE_REPLIES || id == LAYOUT_TYPE_TODO) {
                isGray += entry.getVisibility();
            }
        }
        isGray = MathUtils.clamp(isGray, 0f, 1f);
        if (applyActionBar && header != null && header.isAvailable()) {
            isGray *= (1f - header.getAlpha());
        }
        return ColorUtils.blendARGB(getThemedColor(Theme.key_dialogBackground), getThemedColor(isDark ? Theme.key_windowBackgroundGray : Theme.key_dialogBackgroundGray), isGray);
    }

    private int getActionBarDrawableColor() {
        return getShadowDrawableColor(true);
    }

    public AttachAlertLayout getCurrentAttachLayout() {
        return currentAttachLayout;
    }

    /** Bot layouts replaced or dropped while they may still be on screen; destroyed once neither current nor next. */
    private final ArrayList<ChatAttachAlertBotWebViewLayout> retiredBotLayouts = new ArrayList<>();

    private void retireBotLayout(@Nullable ChatAttachAlertBotWebViewLayout layout) {
        if (layout != null && !retiredBotLayouts.contains(layout)) {
            retiredBotLayouts.add(layout);
        }
    }

    private void destroyRetiredBotLayouts() {
        for (int i = retiredBotLayouts.size() - 1; i >= 0; i--) {
            final ChatAttachAlertBotWebViewLayout layout = retiredBotLayouts.get(i);
            if (layout == currentAttachLayout && !isDismissed() || layout == nextAttachLayout) {
                continue;
            }
            retiredBotLayouts.remove(i);
            layout.onDestroy();
            if (layout.getParent() == containerView) {
                containerView.removeView(layout);
            }
        }
    }

    /**
     * How far above the first item's top the sheet's background starts: the handle's room, the title of the half open
     * sheet ("N selected") and the caption above the media, as they are shown now.
     */
    public int getSheetHeaderOffset() {
        // The unified gallery always owns a full compact header band. Its
        // clipping edge must not use a stale half-band animation from the
        // previous fullscreen session (especially on the first upward drag).
        return (isFullscreenGalleryOwner() ? getHalfBandHeight() : (int) getHalfBand())
            + (topCommentContainer != null ? (int) (topCommentContainer.getAlpha() * topCommentContainer.getMeasuredHeight()) : 0);
    }

    /** How much the glass header is shown (0 for the layouts with the old header, which has a background of its own). */
    private float getSimpleHeaderShown() {
        return header != null ? header.getSimpleAlpha() : 0f;
    }

    @Override
    protected void onWindowInsetsChanged(@NonNull SheetInsets old, @NonNull SheetInsets insets) {
        if (insets.ime - insets.bottom > dp(50)) {
            if (isWindowLandscape()) {
                lastKeyboardHeightLandscape = insets.ime - insets.bottom;
            } else {
                lastKeyboardHeight = insets.ime - insets.bottom;
            }
        }
        if (old.ime != insets.ime) {
            // a resized layout already moves with a predicted hide (laid out for it, see onImePredictionChanged)
            if (!isImeChangePredicted() || currentAttachLayout == null || currentAttachLayout.getImeMode() != AttachAlertLayout.IME_RESIZE) {
                keyboardTransitionPending = true;
            }
            if (insets.ime > 0) {
                inAppKeyboardWaitsForIme = false;
            }
            if (insets.ime < old.ime) {
                onKeyboardGoingDown();
            }
            growListObstruction(getTargetObstruction());
        }
        if ((old.ime > 0) != (insets.ime > 0)) {
            // the caption fields keep no keyboard state of their own (see EditTextEmoji.KeyboardHost)
            if (commentTextView != null) {
                commentTextView.onHostKeyboardChanged(insets.ime > 0);
            }
            if (topCommentTextView != null) {
                topCommentTextView.onHostKeyboardChanged(insets.ime > 0);
            }
        }
        if (simpleActionBar != null) {
            // a bubble has no status bar above it: the same top inset as the metrics (insetTop)
            simpleActionBar.setStatusBarInset(inBubbleMode ? 0 : insets.top);
        }
        if (actionBar != null) {
            actionBar.setStatusBarInsetOverride(inBubbleMode ? 0 : insets.top);
        }
        updateEmojiBackgroundCorners();
    }

    /* The keyboard. The sheet is always laid out at the window's full height; per frame one obstruction (the animated
     * IME or the in-app keyboard, an emoji panel, whichever is higher) moves the panels at its bottom up, and a keyboard
     * that rises pins the sheet with it (see updateKeyboardPin). */

    /** Where the keyboard puts the sheet's parts now; forgotten with the keyboard state (see onKeyboardStateReset). */
    private static final class KeyboardMetrics {
        /** How far the bottom panels are moved up (px above the navigation bar), see applyKeyboardShift. */
        int bottomPanelShift;
        /** The same for the tabs: none in the layouts whose tabs stay behind the keyboard (see tabsFollowKeyboard). */
        int tabsShift;
        /**
         * The keyboard's room under the lists: grows with the target at once, shrinks once the keyboard settled and
         * only by what of the list's content is below its viewport (the content never drops).
         */
        int listObstruction;
        /** The keyboard taken from IME_RESIZE_ON_SETTLE layouts: comes once the keyboard settled up, goes as it starts down. */
        int settledImeResize;
        /** The keyboard's target over the navigation bar in the last frame: a rise from nothing pins the sheet. */
        int lastTargetShift;

        void reset() {
            bottomPanelShift = 0;
            tabsShift = 0;
            listObstruction = 0;
            settledImeResize = 0;
            lastTargetShift = 0;
        }
    }

    private final KeyboardMetrics keyboardMetrics = new KeyboardMetrics();
    // The caption IME lifts the gallery visually, never by scrolling its
    // automatic opening spacer or changing its manual/automatic mode.
    private float oriGramCaptionGalleryLift;
    /** The panels at the sheet's bottom that the keyboard moves up (see applyKeyboardShift); set once they all exist. */
    private View[] bottomPanels;
    /** The caption's field asked for the keyboard while its emoji panel was shown: the panel's room waits for it. */
    private boolean inAppKeyboardWaitsForIme;
    /** The in-app keyboard's room was let go (see syncInAppKeyboard): not again until it is requested anew. */
    private boolean inAppKeyboardReset;
    private boolean inAppKeyboardSyncPosted;
    private final Runnable inAppKeyboardSync = () -> {
        inAppKeyboardSyncPosted = false;
        syncInAppKeyboard();
    };
    /** The layout told about the keyboard's move (see AttachAlertLayout#onKeyboardTransitionStart), null between moves. */
    private AttachAlertLayout keyboardTransitionLayout;
    private boolean keyboardTransitionPending;

    /** The keyboard's target changed and the layout is not told yet (its new layout runs first, see onLayout). */
    public boolean isKeyboardTransitionPending() {
        return keyboardTransitionPending;
    }
    private int keyboardTransitionExtent;
    /** Where the panels were as the move started (a show may start with them partly up), and the move's direction. */
    private int keyboardTransitionFrom;
    private boolean keyboardTransitionShowing;

    /** How far the panels at the sheet's bottom are moved up for the keyboard now. */
    public int getBottomPanelShift() {
        return keyboardMetrics.bottomPanelShift;
    }

    @Nullable
    private View[] getBottomPanels() {
        if (bottomPanels == null && frameLayout2 != null && writeButtonContainer != null && buttonsRecyclerViewWrapper != null
            && botMainButtonTextView != null && botProgressView != null) {
            bottomPanels = new View[] {frameLayout2, writeButtonContainer, buttonsRecyclerViewWrapper, botMainButtonTextView, botProgressView};
        }
        return bottomPanels;
    }

    private boolean isBottomPanel(View view) {
        final View[] panels = getBottomPanels();
        if (panels != null) {
            for (View panel : panels) {
                if (panel == view) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Where the keyboard (or the in-app one) is going, from the window's bottom. */
    private int getTargetObstruction() {
        return Math.max(getObstructionImeInset(), keyboardInsets.getInAppKeyboardHeight());
    }

    /** How much of the window's height {@code layout} gives to the keyboard (its IME mode). */
    private int getImeResize(AttachAlertLayout layout) {
        if (layout == null) {
            return 0;
        }
        switch (layout.getImeMode()) {
            case AttachAlertLayout.IME_RESIZE:
                // a predicted hide gives the height back at once (the layout then moves with it, see onImePredictionChanged)
                return isImeTargetVisible() ? getObstructionImeInset() : 0;
            case AttachAlertLayout.IME_RESIZE_ON_SETTLE:
                return keyboardMetrics.settledImeResize;
            default:
                return 0;
        }
    }

    /** The lists' room under their content grows to {@code target} (never shrinks here, see shrinkListObstruction). */
    private void growListObstruction(int target) {
        if (target > keyboardMetrics.listObstruction) {
            keyboardMetrics.listObstruction = target;
            if (containerView != null) {
                containerView.requestLayout();
            }
        }
    }

    /** A measure saw the emoji panels: their state goes to the keyboard after it (never a keyboard frame inside a measure). */
    private void postInAppKeyboardSync() {
        if (!inAppKeyboardSyncPosted && containerView != null) {
            inAppKeyboardSyncPosted = true;
            containerView.post(inAppKeyboardSync);
        }
    }

    /**
     * The emoji panel of the caption (or a layout's own) is the in-app keyboard: its height goes to the keyboard's state
     * holder, which moves the panels with it as with the IME. Switching to the IME keeps that room until the IME is up.
     */
    private void syncInAppKeyboard() {
        if (commentTextView == null || topCommentTextView == null || currentAttachLayout == null) {
            return;
        }
        final int height;
        if (currentAttachLayout.getOwnEmojiPanelView() != null) {
            height = currentAttachLayout.isOwnEmojiPanelVisible() ? currentAttachLayout.getOwnEmojiPadding() : 0;
        } else {
            final EditTextEmoji edit = getCommentView();
            height = edit.isPopupShowing() ? edit.getEmojiPadding() : 0;
            if (edit.isWaitingForKeyboardOpen()) {
                inAppKeyboardWaitsForIme = true;
            }
        }
        if (height > 0) {
            inAppKeyboardWaitsForIme = false;
            if (keyboardInsets.getInAppKeyboardHeight() != height || !keyboardInsets.inAppViewIsVisible() || inAppKeyboardReset) {
                inAppKeyboardReset = false;
                keyboardInsets.requestInAppKeyboardHeight(height);
                growListObstruction(getTargetObstruction());
            }
        } else if (keyboardInsets.getInAppKeyboardHeight() != 0 && !inAppKeyboardReset) {
            // switching to the IME keeps the panel's room until the IME is up (or a second has passed)
            inAppKeyboardReset = true;
            keyboardInsets.resetInAppKeyboardHeight(inAppKeyboardWaitsForIme && !keyboardVisible);
        }
    }

    /** Moves the panels at the sheet's bottom {@code shift} px above their place (the layout keeps it, see onLayout). */
    private void applyKeyboardShift(int shift) {
        final View[] panels = getBottomPanels();
        if (panels == null) {
            return;
        }
        if (shift == 0 && tabsFollowAnimator == null) {
            tabsFollowFraction = tabsFollowOf(currentAttachLayout);
        }
        final int tabsShift = Math.round(shift * tabsFollowFraction);
        if (shift == keyboardMetrics.bottomPanelShift && tabsShift == keyboardMetrics.tabsShift) {
            return;
        }
        for (View panel : panels) {
            panel.offsetTopAndBottom(getBottomPanelShiftOf(panel) - (panel == buttonsRecyclerViewWrapper ? tabsShift : shift));
        }
        keyboardMetrics.bottomPanelShift = shift;
        keyboardMetrics.tabsShift = tabsShift;
        containerView.invalidate();
        glassEngine.invalidate();
    }

    /** How much the tabs follow the keyboard now: 1 over it, 0 behind it; it goes over with a layout switch. */
    private float tabsFollowFraction = 1f;
    @Nullable
    private ValueAnimator tabsFollowAnimator;

    private static float tabsFollowOf(AttachAlertLayout layout) {
        return layout == null || layout.tabsFollowKeyboard() ? 1f : 0f;
    }

    /** The tabs go over to {@code layout}'s place with the keyboard up (the switch's time), at once with it down. */
    private void animateTabsFollow(AttachAlertLayout layout) {
        final float to = tabsFollowOf(layout);
        if (tabsFollowAnimator != null) {
            final ValueAnimator animator = tabsFollowAnimator;
            tabsFollowAnimator = null;
            animator.cancel();
        }
        if (tabsFollowFraction == to) {
            return;
        }
        if (keyboardMetrics.bottomPanelShift == 0) {
            tabsFollowFraction = to;
            return;
        }
        final ValueAnimator animator = ValueAnimator.ofFloat(tabsFollowFraction, to);
        animator.addUpdateListener(a -> {
            tabsFollowFraction = (float) a.getAnimatedValue();
            applyKeyboardShift(keyboardMetrics.bottomPanelShift);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (tabsFollowAnimator == animation) {
                    tabsFollowAnimator = null;
                }
            }
        });
        animator.setDuration(250);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        tabsFollowAnimator = animator;
        animator.start();
    }

    /** How far {@code panel} is moved up for the keyboard now (the tabs stay behind it in some layouts). */
    private int getBottomPanelShiftOf(View panel) {
        return panel == buttonsRecyclerViewWrapper ? keyboardMetrics.tabsShift : keyboardMetrics.bottomPanelShift;
    }

    /** The keyboard room the lists keep over the navigation bar now (the location's cards keep off it). */
    public int getListKeyboardRoom() {
        return Math.max(0, keyboardMetrics.listObstruction - getSafeInsetBottom());
    }

    /** No keyboard, in-app or not, is moving or kept: what waited for it (the caption's emoji panel) may go. */
    boolean isOriGramGalleryKeyboardRelayout() {
        return isFullscreenGalleryOwner() && !oriGramAttachmentMinimized
                && (isKeyboardUp() || isKeyboardAnimating() || keyboardMetrics.bottomPanelShift > 0
                    || keyboardMetrics.listObstruction > getSafeInsetBottom());
    }

    private boolean isKeyboardIdle() {
        return !isKeyboardAnimating() && keyboardInsets.getInAppKeyboardHeight() == 0
            && Math.abs(getLastKeyboardObstruction() - getTargetObstruction()) < 1;
    }

    /**
     * The caption's emoji panels are the in-app keyboard: they slide with its room and stay under a keyboard that
     * replaces them until it is up; one no longer shown goes once the keyboard is idle.
     */
    private void updateEmojiPanels(float obstruction) {
        for (int a = 0; a < 2; a++) {
            final EditTextEmoji edit = a == 0 ? commentTextView : topCommentTextView;
            final EmojiView view = edit != null ? edit.getEmojiView() : null;
            if (view == null || view.getVisibility() != View.VISIBLE) {
                continue;
            }
            // the panel's top at the room's top, from where it is laid out (a new measure of it may not be laid out
            // yet); a room within the navigation bar is none: the panel's top row would show under the bar
            final int bottom = containerView.getHeight();
            final float translation = obstruction <= getSafeInsetBottom() ? bottom - view.getTop() : Math.max(0, bottom - obstruction - view.getTop());
            if (view.getTranslationY() != translation) {
                view.setTranslationY(translation);
                containerView.invalidate();
            }
        }
    }

    private void hideIdleEmojiPanels() {
        for (int a = 0; a < 2; a++) {
            final EditTextEmoji edit = a == 0 ? commentTextView : topCommentTextView;
            if (edit != null && edit.getEmojiView() != null && edit.getEmojiView().getVisibility() != View.GONE
                && !edit.isPopupShowing() && !edit.isWaitingForKeyboardOpen()) {
                edit.hideEmojiView();
                edit.getEmojiView().setTranslationY(0);
            }
        }
    }

    /** The keyboard's height the caption's emoji panel takes: the last one seen in this window, per orientation. */
    private int lastKeyboardHeight, lastKeyboardHeightLandscape;

    private final EditTextEmoji.KeyboardHost emojiKeyboardHost = new EditTextEmoji.KeyboardHost() {
        @Override
        public int getEmojiPanelHeight(boolean expanded) {
            int keyboard = isWindowLandscape() ? lastKeyboardHeightLandscape : lastKeyboardHeight;
            if (keyboard <= 0) {
                // before any keyboard in this window: the height the app saw last
                keyboard = MessagesController.getGlobalEmojiSettings().getInt(isWindowLandscape() ? "kbd_height_land3" : "kbd_height", dp(200));
            }
            int height = keyboard + getSafeInsetBottom();
            if (expanded) {
                height += dp(200);
            }
            // never over the header and the caption: the panel is the keyboard of a field that stays shown
            final int windowHeight = getWindowHeight();
            if (windowHeight > 0) {
                final EditTextEmoji caption = getCommentView();
                final int captionHeight = caption != null ? caption.getMeasuredHeight() : 0;
                height = Math.max(dp(100), Math.min(height, windowHeight - getSafeInsetTop() - getHeaderRowHeight() - captionHeight));
            }
            return height;
        }

        @Override
        public boolean isKeyboardVisible() {
            return ChatAttachAlert.this.isKeyboardVisible();
        }

        @Override
        public void hideKeyboard(View view) {
            hideSoftInput(view);
        }

        @Override
        public void showKeyboard(View view) {
            showSoftInput(view);
        }
    };

    @Override
    protected void onKeyboardFrame() {
        if (containerView == null || getBottomPanels() == null || currentAttachLayout == null) {
            return;
        }
        final float obstruction = getKeyboardObstruction();
        final int shift = Math.max(0, Math.round(obstruction) - getSafeInsetBottom());
        applyKeyboardShift(shift);
        updateEmojiPanels(obstruction);
        updateCommentTextViewPosition();
        if (photoLayout != null && currentAttachLayout == photoLayout) {
            photoLayout.checkCameraViewPosition();
        }
        final int targetShift = Math.max(0, getTargetObstruction() - getSafeInsetBottom());
        updateKeyboardPin(shift, targetShift);
        if (isFullscreenGalleryOwner() || oriGramCaptionGalleryLift != 0f) {
            computeSheetMetrics();
        }
        if (currentAttachLayout == locationLayout && locationSearchTop >= 0f
                || sharedSearchOwner != null) {
            // Follow every IME animation frame, not only its final inset.
            computeSheetMetrics();
            containerView.invalidate();
        }
        if (keyboardTransitionLayout != null) {
            final float visibility;
            if (keyboardTransitionShowing && keyboardTransitionExtent > keyboardTransitionFrom) {
                // a show that starts with the panels partly up goes from there (0) to the keyboard (1)
                visibility = MathUtils.clamp((shift - keyboardTransitionFrom) / (float) (keyboardTransitionExtent - keyboardTransitionFrom), 0f, 1f);
            } else {
                visibility = keyboardTransitionExtent > 0 ? MathUtils.clamp(shift / (float) keyboardTransitionExtent, 0f, 1f) : (isImeTargetVisible() ? 1f : 0f);
            }
            // what sits on the keyboard goes with the panels (one number for all of them, see getKeyboardTransitionLag)
            keyboardTransitionLayout.onKeyboardTransition(visibility, getKeyboardTransitionLag());
        }
        checkKeyboardSettled(obstruction);
    }

    /** The keyboard reached its target: the lists' room and the resized layouts follow, the layout's move ends. */
    private void checkKeyboardSettled(float obstruction) {
        final int target = getTargetObstruction();
        growListObstruction(target);
        if (keyboardTransitionPending && containerView != null && !containerView.isLayoutRequested()) {
            // the layout that tells the layout about the keyboard's move is due (see onLayout)
            containerView.requestLayout();
        }
        if (isKeyboardAnimating() || Math.abs(obstruction - target) >= 1) {
            return;
        }
        growListObstruction(target);
        if (keyboardInsets.getInAppKeyboardHeight() == 0) {
            if (inAppKeyboardReset) {
                // the panel's room is let go: a caption field waiting for the keyboard keeps it no longer
                if (commentTextView != null) {
                    commentTextView.clearHostKeyboardWait();
                }
                if (topCommentTextView != null) {
                    topCommentTextView.clearHostKeyboardWait();
                }
            }
            hideIdleEmojiPanels();
        }
        shrinkListObstruction(target);
        if (keyboardVisible && keyboardMetrics.settledImeResize != getImeInsetBottom()) {
            keyboardMetrics.settledImeResize = getImeInsetBottom();
            containerView.requestLayout();
            onKeyboardSettledUp();
        }
        if (keyboardTransitionLayout != null) {
            final AttachAlertLayout layout = keyboardTransitionLayout;
            keyboardTransitionLayout = null;
            layout.onKeyboardTransitionEnd();
            // what waited for the keyboard to stop (an emoji panel under it) is laid out again
            containerView.requestLayout();
        }
    }

    /**
     * After the keyboard went down the lists' room goes, but only by what of the current list's content is below its
     * viewport: a list scrolled into that room keeps it until it is scrolled back (see onLayoutScrolled).
     */
    private void shrinkListObstruction(int target) {
        final KeyboardMetrics metrics = keyboardMetrics;
        int shrink = metrics.listObstruction - target;
        if (shrink <= 0) {
            return;
        }
        final RecyclerView list = currentAttachLayout != null ? currentAttachLayout.getKeyboardList() : null;
        if (isFullscreenGalleryOwner()) {
            // A hidden caption keyboard must not leave a second scrolling
            // range behind. Remove its room once, outside the user's gesture.
            if (list != null && list.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return;
            metrics.listObstruction = target;
            containerView.requestLayout();
            return;
        }
        if (list != null && list.isShown() && list.getLayoutManager() != null) {
            final int below = list.canScrollVertically(1) ? list.computeVerticalScrollRange() - list.computeVerticalScrollOffset() - list.computeVerticalScrollExtent() : 0;
            shrink = Math.min(shrink, Math.max(0, below));
        }
        if (shrink > 0) {
            metrics.listObstruction -= shrink;
            containerView.requestLayout();
        }
    }

    /** The IME's target changed: the layout is told after its new layout (see the sheet's onLayout). */
    private void startKeyboardTransition() {
        startKeyboardTransition(isImeTargetVisible());
    }

    /** The keyboard goes up (or stays): its inset, or a predicted hide's, is a keyboard's. */
    public boolean isImeTargetVisible() {
        return getObstructionImeInset() > dp(20);
    }

    /** How far the IME's target is above the panels' place over the navigation bar (where a predicted hide goes). */
    private int getImeTargetShift() {
        return Math.max(0, getObstructionImeInset() - getSafeInsetBottom());
    }

    /**
     * How far (px) the keyboard still is below its target now, negative while it goes down: what a resized layout puts
     * on the keyboard goes there by as much as the panels, from where they are (see AttachAlertLayout#onKeyboardTransition).
     */
    public int getKeyboardTransitionLag() {
        return getImeTargetShift() - keyboardMetrics.bottomPanelShift;
    }

    private void startKeyboardTransition(boolean visible) {
        keyboardTransitionPending = false;
        if (keyboardTransitionLayout != null) {
            // a move started before the last one ended: that one ends first, never two starts in a row
            final AttachAlertLayout layout = keyboardTransitionLayout;
            keyboardTransitionLayout = null;
            layout.onKeyboardTransitionEnd();
        }
        if (currentAttachLayout == null) {
            return;
        }
        keyboardTransitionLayout = currentAttachLayout;
        keyboardTransitionExtent = Math.max(keyboardMetrics.bottomPanelShift, getImeTargetShift());
        keyboardTransitionFrom = keyboardMetrics.bottomPanelShift;
        keyboardTransitionShowing = visible;
        if (currentAttachLayout instanceof ChatAttachAlertBotWebViewLayout && !botButtonWasVisible) {
            buttonsRecyclerViewWrapper.setVisibility(visible ? View.GONE : View.VISIBLE);
        }
        keyboardTransitionLayout.onKeyboardTransitionStart(visible);
    }

    /** The keyboard stopped at its height: a web view's viewport shrinks now, a focused field comes above the keyboard. */
    private void onKeyboardSettledUp() {
        if (currentAttachLayout instanceof ChatAttachAlertBotWebViewLayout && !botButtonWasVisible) {
            for (int i = 0; i < botAttachLayouts.size(); i++) {
                botAttachLayouts.valueAt(i).setMeasureOffsetY(dp(84));
            }
        }
        if (currentAttachLayout != null) {
            // a field of the layout (the poll's options, a search) is brought above the keyboard
            final View focus = currentAttachLayout.findFocus();
            if (focus instanceof android.widget.EditText) {
                focus.requestRectangleOnScreen(new Rect(0, 0, focus.getWidth(), focus.getHeight()), false);
            }
        }
    }

    /** The keyboard starts down: a web view's viewport grows at once, so no empty band shows while it leaves. */
    private void onKeyboardGoingDown() {
        if (keyboardMetrics.settledImeResize != 0) {
            keyboardMetrics.settledImeResize = 0;
            if (containerView != null) {
                containerView.requestLayout();
            }
        }
        for (int i = 0; i < botAttachLayouts.size(); i++) {
            botAttachLayouts.valueAt(i).setMeasureOffsetY(0);
        }
    }

    /**
     * The keyboard pins the sheet: a keyboard (or the in-app one) that rises from nothing while the sheet is not pinned
     * scrolls the layout's list up with it, frame by frame, to where the sheet is pinned (see getKeyboardPinTop); the
     * move ends with the keyboard's. A keyboard that comes at once (no motion of its own) is followed by a short scroll,
     * and one that goes before the move ended leaves the rest to it. The sheet stays pinned when the keyboard goes; a
     * drag down while it is up hides it first (see onSheetContentPreScroll). Only the layouts laid out over the keyboard
     * (IME_OVERLAY) with a list: those that resize with it (the article, the wallet, a web view) keep their place.
     */
    private void updateKeyboardPin(int shift, int targetShift) {
        final KeyboardMetrics metrics = keyboardMetrics;
        final boolean rose = metrics.lastTargetShift == 0 && targetShift > 0;
        metrics.lastTargetShift = targetShift;
        final AttachAlertLayout layout = currentAttachLayout;
        // The chat's own keyboard must not pin or scroll the hidden gallery.
        // Keep the minimized album's grid and geometry intact.
        if (oriGramAttachmentMinimized) {
            cancelKeyboardPin();
            return;
        }
        if (rose && isFullscreenGalleryOwner()) {
            // The caption keyboard takes exclusive ownership of the grid's
            // vertical motion. Stop native inertia and invalidate deferred
            // compact-edge snaps before the keyboard starts pinning.
            galleryReturnStopsAtMinimum = false;
            cancelGalleryListFling();
            stopMediaHeaderFling();
            releaseMediaHeaderDrag();
            photoLayout.gridView.stopScroll();
            cancelGalleryListFling();
            cancelKeyboardPin();
        }
        if (isFullscreenGalleryOwner()) {
            // No IME-driven scrollBy/smoothScrollBy on the same list that
            // determines sheet height. Its visual lift follows the IME inset.
            if (keyboardPinList != null || keyboardFlingGuardList != null) cancelKeyboardPin();
            return;
        }
        if (layout == sharedSearchOwner || layout == sharedSearchRestoringOwner) {
            // Header search owns the edge; never scroll the results to the native fullscreen pin.
            if (keyboardPinList != null || keyboardFlingGuardList != null) cancelKeyboardPin();
            return;
        }
        if (rose && usesUnifiedMediaSheet(layout) && manualMediaTop >= 0f) {
            stopMediaHeaderFling();
            manualMediaTop = manualGalleryAnchorTop = -1f;
            galleryListControlsHeight = false;
            mediaSheetOffset = 0f;
            computeSheetMetrics();
        }
        setKeyboardFlingGuard(targetShift > 0 && canKeyboardPin(layout) ? layout.getKeyboardList() : null);
        if (rose && keyboardPinList == null && (!pinnedToTop || isFullscreenGalleryOwner())
                && nextAttachLayout == null && viewChangeAnimator == null && canKeyboardPin(layout)) {
            final int top = layout.getCurrentItemTop();
            final int to = getKeyboardPinTop(layout);
            if (top != Integer.MAX_VALUE && top > to) {
                final RecyclerView list = layout.getKeyboardList();
                list.stopScroll();
                keyboardPinList = list;
                keyboardPinFrom = top;
                keyboardPinTo = to;
                keyboardPinExtent = Math.max(1, targetShift - shift);
                keyboardPinStart = shift;
                keyboardPinSmooth = false;
                // the header pins as the move starts: its animation runs with the keyboard's (see updatePinned)
                updatePinned();
                final boolean keyboardMoving = isKeyboardAnimating() || keyboardInsets.isAnimating();
                if (!keyboardMoving && Math.abs(getLastKeyboardObstruction() - getTargetObstruction()) < 1) {
                    // the keyboard is at its place already: the list goes there in a short scroll
                    finishKeyboardPinSmoothly(list, top);
                    return;
                }
            }
        }
        final RecyclerView list = keyboardPinList;
        if (list == null) return;
        if (keyboardPinSmooth) {
            if (isFullscreenGalleryOwner() && targetShift == 0) {
                keyboardPinList = null;
                keyboardPinSmooth = false;
                list.stopScroll();
            }
            return;
        }
        if (layout == null || layout.getKeyboardList() != list || nextAttachLayout != null || !list.isAttachedToWindow()) {
            keyboardPinList = null;
            return;
        }
        final int top = layout.getCurrentItemTop();
        if (top == Integer.MAX_VALUE) {
            return;
        }
        if (targetShift == 0) {
            if (isFullscreenGalleryOwner()) {
                // A reversed keyboard gesture must not leave a second scroll
                // running underneath the next automatic height gesture.
                keyboardPinList = null;
                keyboardPinSmooth = false;
                list.stopScroll();
                return;
            }
            finishKeyboardPinSmoothly(list, top);
            return;
        }
        final float progress = MathUtils.clamp((shift - keyboardPinStart) / (float) keyboardPinExtent, 0f, 1f);
        final int want = Math.round(AndroidUtilities.lerp(keyboardPinFrom, keyboardPinTo, progress));
        if (top > want) {
            list.scrollBy(0, top - want);
        }
        if (progress >= 1f) {
            keyboardPinList = null;
        }
    }

    /** The rest of the pinning move in a short scroll; the move ends where the list gets there (see onKeyboardPinScrolled). */
    private void finishKeyboardPinSmoothly(@NonNull RecyclerView list, int top) {
        if (top <= keyboardPinTo) {
            keyboardPinList = null;
            return;
        }
        keyboardPinSmooth = true;
        list.smoothScrollBy(0, top - keyboardPinTo, 250, CubicBezierInterpolator.EASE_OUT_QUINT);
    }

    /** The current layout's item top changed: a pinning move ends once the list is where it pins the sheet. */
    private void onKeyboardPinScrolled(int itemTop) {
        if (keyboardPinList != null && (itemTop <= keyboardPinTo || keyboardPinSmooth && keyboardPinList.getScrollState() == RecyclerView.SCROLL_STATE_IDLE)) {
            keyboardPinList = null;
            keyboardPinSmooth = false;
        }
    }

    /** The pinning move runs as a short scroll (not frame by frame with the keyboard). */
    private boolean keyboardPinSmooth;

    /** The list a rising keyboard scrolls to pin the sheet, while it does (see updateKeyboardPin). */
    @Nullable
    private RecyclerView keyboardPinList;
    /** The move: the list's item top from where to where, over how much of the keyboard's rise from where it started. */
    private int keyboardPinFrom, keyboardPinTo, keyboardPinExtent, keyboardPinStart;

    /** Whether a rising keyboard pins the sheet in {@code layout} (see updateKeyboardPin). */
    private boolean canKeyboardPin(@Nullable AttachAlertLayout layout) {
        return layout != null && layout != locationLayout && layout.getImeMode() == AttachAlertLayout.IME_OVERLAY && layout.getKeyboardList() != null;
    }

    /** The item top at which the sheet is pinned (the pin rule, isPinnedAt); the gallery's own rest under the header. */
    private int getKeyboardPinTop(@NonNull AttachAlertLayout layout) {
        if (layout instanceof ChatAttachAlertPollLayout && isSharedListAttachment(layout)) {
            return ((ChatAttachAlertPollLayout) layout).fullscreenItemTop();
        }
        final int pinned = layout.getButtonsHideOffset() + getSheetHeaderOffset() - dp(13);
        if (layout == photoLayout && usesUnifiedMediaSheet(layout) && !inBubbleMode) {
            // The unified gallery is fullscreen only when its real edge reaches
            // the status bar, not when the legacy header considers itself pinned.
            final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) layout.getLayoutParams();
            final int edgeTop = getSheetHeaderOffset() + dp(23) - (lp == null ? 0 : lp.topMargin);
            // Pin to the native row boundary, without scrolling away another
            // header-sized strip of thumbnails.
            return Math.max(dp(7), edgeTop);
        }
        return layout == photoLayout ? Math.min(pinned, getGalleryRestTop()) : pinned;
    }

    private void cancelKeyboardPin() {
        keyboardPinList = null;
        keyboardPinSmooth = false;
        setKeyboardFlingGuard(null);
    }

    /** The list the fling guard watches while a keyboard is up (see keyboardFlingGuard). */
    @Nullable
    private RecyclerView keyboardFlingGuardList;

    private void setKeyboardFlingGuard(@Nullable RecyclerView list) {
        if (keyboardFlingGuardList == list) {
            return;
        }
        if (keyboardFlingGuardList != null) {
            keyboardFlingGuardList.removeOnScrollListener(keyboardFlingGuard);
        }
        keyboardFlingGuardList = list;
        if (list != null) {
            list.addOnScrollListener(keyboardFlingGuard);
        }
    }

    /** While a keyboard is up, a fling of the list (not the finger) stops where the sheet is still pinned. */
    private final RecyclerView.OnScrollListener keyboardFlingGuard = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
            final AttachAlertLayout layout = currentAttachLayout;
            if (dy >= 0 || recyclerView.getScrollState() != RecyclerView.SCROLL_STATE_SETTLING || !pinnedToTop
                || !isKeyboardDragTarget(recyclerView) || keyboardPinList != null) {
                return;
            }
            final int top = layout.getCurrentItemTop();
            final int to = getKeyboardPinTop(layout);
            if (top != Integer.MAX_VALUE && top > to) {
                recyclerView.stopScroll();
                recyclerView.scrollBy(0, top - to);
            }
        }
    };

    /** A keyboard, the IME or the in-app one, is up or going up. */
    private boolean isKeyboardUp() {
        return getTargetObstruction() > getSafeInsetBottom();
    }

    /** The keyboard moved, or is moving, for {@code target}, the current layout's list: a drag down of it hides the keyboard. */
    private boolean isKeyboardDragTarget(@NonNull View target) {
        final AttachAlertLayout layout = currentAttachLayout;
        return isKeyboardUp() && nextAttachLayout == null && canKeyboardPin(layout) && layout.getKeyboardList() == target;
    }

    /** A drag of the current gesture hid the keyboard: the rest of its drag down is taken (the sheet stays). */
    private boolean keyboardDragHid;

    /** Hides the keyboard for a drag down: the IME, the caption's emoji panel, a layout's own. */
    private void hideKeyboardForDrag() {
        keyboardDragHid = true;
        cancelKeyboardPin();
        final View focus = containerView != null ? containerView.findFocus() : null;
        if (focus != null && keyboardVisible) {
            hideSoftInput(focus);
        }
        if (currentAttachLayout != null && currentAttachLayout.hideOwnEmojiPanel()) {
            return;
        }
        final EditTextEmoji edit = getCommentView();
        if (edit != null && edit.isPopupShowing()) {
            edit.hidePopup(true);
        }
    }

    @Override
    protected void onSheetContentDragStart(@NonNull View target) {
        keyboardDragHid = false;
        if (isManualMediaScrollTarget(target)) stopMediaHeaderFling();
    }

    /**
     * A drag down of the list while a keyboard is up: the list scrolls as long as the sheet stays pinned; the drag that
     * would unpin it hides the keyboard instead, and the rest of that gesture's drag down is taken (only a later drag
     * moves or collapses the sheet).
     */
    @Override
    protected int onSheetContentPreScroll(@NonNull View target, int dy) {
        if (currentAttachLayout == locationLayout && locationLayout != null
                && locationLayout.isSheetResizeList(target) && !usesSharedAttachmentSheet()) {
            stopMediaHeaderFling();
            moveAttachmentHeader(dy);
            return dy;
        }
        if (dy >= 0) {
            return 0;
        }
        if (keyboardDragHid) {
            return dy;
        }
        if (!isKeyboardDragTarget(target)) {
            return 0;
        }
        final AttachAlertLayout layout = currentAttachLayout;
        final int top = layout.getCurrentItemTop();
        if (top == Integer.MAX_VALUE) {
            return 0;
        }
        // as far as the sheet is pinned with the keyboard (the gallery: its rest under the header)
        final int room = Math.max(0, getKeyboardPinTop(layout) - top);
        if (-dy <= room) {
            return 0;
        }
        hideKeyboardForDrag();
        return dy + room;
    }

    /** The gesture that hid the keyboard ends where it took the list: no fling of it unpins the sheet. */
    @Override
    protected boolean onSheetContentPreFling(@NonNull View target, float velocityY) {
        return currentAttachLayout == locationLayout && locationLayout != null
                && locationLayout.isSheetResizeList(target) && !usesSharedAttachmentSheet()
                || keyboardDragHid && velocityY < 0;
    }

    /** A manually sized gallery owns its scrolling until the user moves the header again. */
    private boolean isManualMediaScrollTarget(@NonNull View target) {
        final AttachAlertLayout layout = currentAttachLayout;
        return hasManualMediaHeight(layout) && nextAttachLayout == null && layout.getKeyboardList() == target;
    }

    /** The keyboard and manually sized media lists consume their own downward gestures. */
    @Override
    protected boolean canSheetContentTakeDragDown(@NonNull View target) {
        return isOriGramGalleryDragTarget(target) || isManualMediaScrollTarget(target)
                || isSharedAttachmentScrollTarget(target)
                || currentAttachLayout == locationLayout && locationLayout != null
                && locationLayout.isSheetResizeList(target) || keyboardDragHid || isKeyboardDragTarget(target);
    }

    @Override
    protected int onSheetContentDraggedDown(@NonNull View target, int distance) {
        if (currentAttachLayout == locationLayout && locationLayout != null
                && locationLayout.isSheetResizeList(target)) {
            // The chat map now uses the raw shared gesture, including release velocity.
            if (!usesSharedAttachmentSheet()) moveAttachmentHeader(-distance);
            return distance;
        }
        if (keyboardDragHid || isKeyboardDragTarget(target)) {
            if (!keyboardDragHid) hideKeyboardForDrag();
            return distance;
        }
        if (isOriGramGalleryDragTarget(target)) {
            // Only report the list boundary; raw touch owns the height.
            if (galleryBodyDragCandidate && !attachmentHeaderDragging && galleryCanResizeFromList(sheetMetrics)) {
                galleryListReachedBoundary = true;
            }
            return distance;
        }
        // A shared picker never falls through to the legacy whole-dialog translation.
        // Its raw list gesture decides if the panel may cross the minimum or the fullscreen stop.
        return isManualMediaScrollTarget(target) || isSharedAttachmentScrollTarget(target) ? distance : 0;
    }

    /**
     * A layout switch starts: the tabs go over to the next layout's place, a pinning move of the list stops.
     */
    private void onLayoutSwitchStart() {
        cancelGalleryListFling();
        stopMediaHeaderFling();
        animateTabsFollow(nextAttachLayout);
        cancelKeyboardPin();
    }

    private float getGalleryNaturalTopForItem(AttachSheetMetrics m, int itemTop) {
        // Match updateLayout(): getCurrentItemTop() is local to the list,
        // whereas sheetMetrics.itemTop also includes the layout's reserve.
        final int metricTop = itemTop == Integer.MAX_VALUE ? m.itemTop[0]
                : itemTop + getMediaSheetReserve(photoLayout) - dp(11);
        return Math.max(m.insetTop, Math.min(m.containerHeight,
                m.insetTop + metricTop - getSheetHeaderOffset() - dp(12)));
    }

    private float getGalleryNativeOpeningTop(AttachSheetMetrics m) {
        return Math.min(getGalleryMinimumTop(m.containerHeight, m.insetTop,
                m.insetBottom, m.headerRowHeight), getGalleryNaturalTopForItem(m, photoLayout.getOriGramNativeOpeningItemTop()));
    }

    // Chat draft and minimized gallery restoration still need the saved grid anchor.
    private float getGallerySavedNaturalTop(AttachSheetMetrics m) {
        return getGalleryNaturalTopForItem(m, photoLayout.getOriGramSavedItemTop());
    }

    private float getGalleryTabReturnTop(AttachSheetMetrics m) {
        return getGalleryNativeOpeningTop(m);
    }

    private float getGalleryTabReturnAnchor(AttachSheetMetrics m) {
        return getGalleryNativeOpeningTop(m);
    }

    /** A layout switch ended: the tabs follow the layout shown; a keyboard up pins the sheet there too. */
    private void onLayoutSwitchEnd() {
        if (currentAttachLayout == photoLayout && photoLayout != null && photoLayout.isOriGramGalleryReturning()) {
            manualMediaTop = manualGalleryAnchorTop = -1f;
            mediaSheetOffset = 0f;
            galleryListControlsHeight = false;
            photoLayout.finishOriGramGalleryReturn();
            updateLayout(photoLayout, false, 0);
            computeSheetMetrics();
        } else if (!usesUnifiedMediaSheet(currentAttachLayout)) {
            mediaSheetOffset = 0;
            manualMediaTop = -1f;
            manualGalleryAnchorTop = -1f;
            galleryListControlsHeight = false;
        }
        if (currentAttachLayout != locationLayout) {
            cancelLocationSearchReturn();
            manualLocationTop = -1f;
            locationHeightLocked = false;
            locationSearchTop = locationSearchHighestTop = -1f;
            locationSearchActive = locationSearchManualResize = false;
        }
        if (tabsFollowAnimator == null && tabsFollowFraction != tabsFollowOf(currentAttachLayout)) {
            animateTabsFollow(currentAttachLayout);
        }
        pinForKeyboardUp();
    }

    /** A keyboard is up while the sheet is not pinned (a layout shown, a prompt answered): the list goes there in a short scroll. */
    private void pinForKeyboardUp() {
        if (isFullscreenGalleryOwner() || keyboardPinList != null || !isKeyboardUp() || pinnedToTop && !isFullscreenGalleryOwner()
                || nextAttachLayout != null || !canKeyboardPin(currentAttachLayout)) {
            return;
        }
        final int top = currentAttachLayout.getCurrentItemTop();
        final int to = getKeyboardPinTop(currentAttachLayout);
        if (top != Integer.MAX_VALUE && top > to) {
            currentAttachLayout.getKeyboardList().smoothScrollBy(0, top - to, 250, CubicBezierInterpolator.EASE_OUT_QUINT);
        }
    }

    /** A dismiss prompt was answered with Cancel and the sheet stays: a keyboard still up keeps it pinned. */
    void onDismissPromptCancelled() {
        if (!isDismissed() && containerView != null && currentAttachLayout != null) {
            pinForKeyboardUp();
        }
    }

    private boolean sharesListPosition(AttachAlertLayout a, AttachAlertLayout b) {
        return photoPreviewLayout != null && (a == photoLayout && b == photoPreviewLayout || a == photoPreviewLayout && b == photoLayout);
    }

    /** The current layout's list scrolled by {@code dy}. */
    private void onLayoutScrolled(int dy) {
        final RecyclerView list = currentAttachLayout != null ? currentAttachLayout.getKeyboardList() : null;
        final boolean byUser = list != null && list.getScrollState() != RecyclerView.SCROLL_STATE_IDLE;
        if (byUser && !isFullscreenGalleryOwner() && !isKeyboardAnimating() && keyboardMetrics.listObstruction > getTargetObstruction()) {
            // the room kept for a list scrolled into it goes as it is scrolled back
            shrinkListObstruction(getTargetObstruction());
        }
    }

    /** A native attachment list settles only inside the fullscreen transition. */
    public void onOriGramAttachmentListIdle(AttachAlertLayout layout, RecyclerView list) {
        if (!usesSharedAttachmentSheet() || currentAttachLayout != layout) return;
        list.post(() -> {
            if (isDismissed() || currentAttachLayout != layout || nextAttachLayout != null
                    || attachmentHeaderCandidate || attachmentHeaderDragging || sharedListBodyOwner != null
                    || mediaHeaderFling != null && mediaHeaderFling.isRunning()
                    || isKeyboardUp() || isKeyboardAnimating()
                    || simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                    || layout == locationLayout && hasManualLocationHeight()
                    || isSharedListAttachment(layout)
                        && ((SharedListHeight) layout).hasManualHeight()
                    || layout instanceof ChatAttachAlertRichLayout && ((ChatAttachAlertRichLayout) layout).isArticleInputPanelVisible()
                    || list.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return;
            computeSheetMetrics();
            final float edge = sheetMetrics.sheetTop;
            final float target = galleryFullscreenLandingTop(edge, sheetMetrics);
            final int dy = Math.round(edge - target);
            if (dy != 0) {
                if (layout instanceof ChatAttachAlertRichLayout && !list.canScrollVertically(Integer.signum(dy))) {
                    final SharedListHeight height = (SharedListHeight) layout;
                    height.beginHeaderResize(edge);
                    settleSharedListHeader(height, target);
                } else {
                    list.smoothScrollBy(0, dy);
                }
            }
        });
    }

    void onOriGramGalleryScrollIdle(ChatAttachAlertPhotoLayout layout) {
        if (layout != photoLayout || !isFullscreenGalleryOwner() || isKeyboardAnimating()) return;
        // Every native fling must leave the fullscreen morph at a stable edge,
        // not only a return gesture from a scrolled fullscreen grid.
        final int generation = galleryFlingGeneration;
        containerView.post(() -> {
            if (generation != galleryFlingGeneration || isDismissed()
                    || attachmentHeaderCandidate || attachmentHeaderDragging
                    || mediaHeaderFling != null && mediaHeaderFling.isRunning()
                    || !isOriGramGalleryDragTarget(layout.gridView)
                    || layout.gridView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return;
            computeSheetMetrics();
            if (!galleryCanResizeFromList(sheetMetrics)) return;
            final float edge = Float.isNaN(nativeGalleryRawTop) ? sheetMetrics.sheetTop : nativeGalleryRawTop;
            final float landing = galleryReturnLandingTop(edge, sheetMetrics);
            if (Math.abs(edge - landing) > .5f) snapGalleryToEdge(landing);
        });
        if (keyboardMetrics.listObstruction <= getTargetObstruction()) return;
        // Changing bottom padding during each scroll delta relays out the
        // translated automatic grid while RecyclerView is tracking the finger.
        containerView.post(() -> {
            if (currentAttachLayout == layout && !isDismissed() && !isKeyboardAnimating()
                    && layout.gridView.getScrollState() == RecyclerView.SCROLL_STATE_IDLE) {
                shrinkListObstruction(getTargetObstruction());
            }
        });
    }

    @Override
    protected boolean allowsImePrediction() {
        return (currentAttachLayout == null || currentAttachLayout.allowsImePrediction())
            && (nextAttachLayout == null || nextAttachLayout.allowsImePrediction());
    }

    @Override
    protected void onImePredictionChanged(boolean visible) {
        if (containerView == null) {
            return;
        }
        if (currentAttachLayout != null && currentAttachLayout.getImeMode() == AttachAlertLayout.IME_RESIZE) {
            // a resized layout is laid out for the predicted keyboard first, then moves with it from where it was seen
            keyboardTransitionPending = true;
            containerView.requestLayout();
        } else {
            // the layout moves with the predicted keyboard
            startKeyboardTransition(visible);
        }
    }

    @Override
    protected void onKeyboardStateReset() {
        resetKeyboardMetrics();
    }

    /** Everything that follows the keyboard back to its place (a dismissed sheet, a reused one before its next open). */
    private void resetKeyboardMetrics() {
        cancelKeyboardPin();
        keyboardDragHid = false;
        if (getBottomPanels() != null) {
            applyKeyboardShift(0);
        }
        keyboardMetrics.reset();
        oriGramCaptionGalleryLift = 0f;
        if (tabsFollowAnimator != null) {
            final ValueAnimator animator = tabsFollowAnimator;
            tabsFollowAnimator = null;
            animator.cancel();
        }
        tabsFollowFraction = tabsFollowOf(currentAttachLayout);
        if (keyboardTransitionLayout != null) {
            final AttachAlertLayout layout = keyboardTransitionLayout;
            keyboardTransitionLayout = null;
            layout.onKeyboardTransitionEnd();
        }
        keyboardTransitionPending = false;
        if (currentAttachLayout != null) {
            currentAttachLayout.onKeyboardReset();
        }
        if (nextAttachLayout != null && nextAttachLayout != currentAttachLayout) {
            nextAttachLayout.onKeyboardReset();
        }
        inAppKeyboardWaitsForIme = false;
        inAppKeyboardReset = false;
        if (inAppKeyboardSyncPosted && containerView != null) {
            containerView.removeCallbacks(inAppKeyboardSync);
        }
        inAppKeyboardSyncPosted = false;
        if (commentTextView != null && mentionContainer != null) {
            updateCommentTextViewPosition();
        }
        // the keyboard's state starts over in the caption fields too (see EditTextEmoji.KeyboardHost)
        if (commentTextView != null) {
            commentTextView.onHostKeyboardChanged(false);
            commentTextView.clearHostKeyboardWait();
        }
        if (topCommentTextView != null) {
            topCommentTextView.onHostKeyboardChanged(false);
            topCommentTextView.clearHostKeyboardWait();
        }
    }

    @Override
    protected void onWindowSizeChanged() {
        // the keyboard's heights seen belong to the other size
        lastKeyboardHeight = 0;
        lastKeyboardHeightLandscape = 0;
        if (currentAttachLayout != null) {
            currentAttachLayout.onSheetWindowSizeChanged();
        }
        if (nextAttachLayout != null && nextAttachLayout != currentAttachLayout) {
            nextAttachLayout.onSheetWindowSizeChanged();
        }
        // a rotation or a fold: a pinning move's measure is gone
        cancelKeyboardPin();
    }

    /** The emoji panel's background follows the screen's rounded bottom corners. */
    private void updateEmojiBackgroundCorners() {
        if (emojiViewChildBg != null) {
            final SheetInsets insets = getSheetInsets();
            emojiViewChildBg.setRadius(dp(29), dp(29), insets.cornerBottomRight, insets.cornerBottomLeft, true);
        }
    }

    private final int[] anchorLocation = new int[2], rootLocation = new int[2];

    /** The host fragment's view: on a large screen with panes the chat's pane, the sheet stays over it. */
    @Override
    protected boolean getSheetAnchor(@NonNull Rect out) {
        final View host = baseFragment != null ? baseFragment.getFragmentView() : null;
        if (host == null || !host.isAttachedToWindow() || host.getWidth() <= 0) {
            return false;
        }
        host.getLocationOnScreen(anchorLocation);
        // the sheet's window before its first layout: the host's window (the first measure already takes the host's width)
        final View origin = container.getWidth() > 0 ? container : host.getRootView();
        origin.getLocationOnScreen(rootLocation);
        final int left = anchorLocation[0] - rootLocation[0];
        out.set(left, 0, left + host.getWidth(), origin.getHeight());
        return true;
    }

    /** The host moved or resized (rotation, a pane's resize): the sheet is laid out over it again. */
    private final View.OnLayoutChangeListener anchorHostLayoutListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
        if (container != null && (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom)) {
            container.requestLayout();
        }
    };
    @Nullable
    private View anchorHost;

    private void setAnchorHostListened(boolean listen) {
        if (anchorHost != null) {
            anchorHost.removeOnLayoutChangeListener(anchorHostLayoutListener);
            anchorHost = null;
        }
        if (listen && baseFragment != null && baseFragment.getFragmentView() != null) {
            anchorHost = baseFragment.getFragmentView();
            anchorHost.addOnLayoutChangeListener(anchorHostLayoutListener);
        }
    }

    @Override
    protected float getSheetVisibleTop() {
        if (oriGramAttachmentMinimized) return 0f;
        computeSheetMetrics();
        return attachmentVisualTop(sheetMetrics);
    }

    /** The layout being switched to, null outside of a switch; set before the current one's {@link AttachAlertLayout#onHide}. */
    @Nullable
    public AttachAlertLayout getNextAttachLayout() {
        return nextAttachLayout;
    }

    public ChatAttachAlertPhotoLayoutPreview getPhotoPreviewLayout() {
        return photoPreviewLayout;
    }

    /** Both gallery entry points use the same native outgoing-message preview. */
    private boolean openOriGramSendPreview(boolean editOnly, View view) {
        final Context context = getContext();
        if (editOnly && (currentAttachLayout != photoLayout || photoLayout.getSelectedItemsCount() == 0
                || nextAttachLayout != null || oriGramAttachmentMinimized)) return false;
        if ((dialogId == 0 && !(baseFragment instanceof ChatActivity)) || (!editOnly && currentLimit - codepointCount < 0) || animatorEphemeralMessageVisibility.getValue()) {
            return false;
        }
        ChatActivity chatActivity = null;
        TLGen_User user = null;
        long dialogId = this.dialogId;
        MessageObject replyMessage = null;
        MessageObject replyTopMessage = null;
        if (baseFragment instanceof ChatActivity) {
            chatActivity = (ChatActivity) baseFragment;
            TLGen_Chat chat = chatActivity.getCurrentChat();
            user = chatActivity.getCurrentUser();
            replyMessage = chatActivity.getReplyMessage();
            replyTopMessage = chatActivity.getReplyTopMessage();
            if (!editOnly && (chatActivity.isInScheduleMode() || chatActivity.getChatMode() == ChatActivity.MODE_QUICK_REPLIES)) {
                return false;
            }
            dialogId = chatActivity.getDialogId();
        } else {
            user = MessagesController.getInstance(currentAccount).getUser(dialogId);
        }

        if (messageSendPreview != null) {
            messageSendPreview.dismiss();
        }
        messageSendPreview = new MessageSendPreview(context, resourcesProvider) {
            @Override
            protected void onEffectChange(long effectId) {
                writeButton.setEffect(ChatAttachAlert.this.effectId = effectId);
                super.onEffectChange(effectId);
            }
        };
        messageSendPreview.setEditOnly(editOnly);
        messageSendPreview.setSendButton(writeButton, false, v -> {
            if (editOnly) return;
            final long effectId = messageSendPreview != null ? messageSendPreview.getSelectedEffect() : 0;
            writeButton.setEffect(ChatAttachAlert.this.effectId = effectId);
            if (currentLimit - codepointCount < 0) {
                AndroidUtilities.shakeView(captionLimitView);
                AndroidUtilities.shakeView(topCaptionLimitView);
                try {
                    writeButton.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                } catch (Exception ignored) {}
                if (!MessagesController.getInstance(currentAccount).premiumFeaturesBlocked() && MessagesController.getInstance(currentAccount).config.captionLengthLimitPremium.get() > codepointCount) {
                    showCaptionLimitBulletin(baseFragment);
                }
                if (messageSendPreview != null) {
                    messageSendPreview.dismiss(false);
                    messageSendPreview = null;
                }
                return;
            }
            if (!articlePicker && editingMessageObject == null && baseFragment instanceof ChatActivity && ((ChatActivity) baseFragment).isInScheduleMode()) {
                trackScheduleDatePicker(AlertsCreator.createScheduleDatePickerDialog(getContext(), ((ChatActivity) baseFragment).getDialogId(), (notify, scheduleDate, scheduleRepeatPeriod) -> {
                    boolean shownDialog = false;
                    if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                        shownDialog = sendPressed(notify, scheduleDate, scheduleRepeatPeriod, effectId, isCaptionAbove());
                    } else {
                        if (!currentAttachLayout.sendSelectedItems(notify, scheduleDate, scheduleRepeatPeriod, effectId, isCaptionAbove())) {
                            allowPassConfirmationAlert = true;
                            dismiss();
                        }
                    }
                    if (messageSendPreview != null) {
                        messageSendPreview.dismiss(!shownDialog);
                        messageSendPreview = null;
                    }
                }, resourcesProvider));
            } else {
                boolean shownDialog = false;
                if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                    shownDialog = sendPressed(true, 0, 0, effectId, isCaptionAbove());
                } else {
                    if (!currentAttachLayout.sendSelectedItems(true, 0, 0, effectId, isCaptionAbove())) {
                        allowPassConfirmationAlert = true;
                        dismiss();
                    }
                }
                if (messageSendPreview != null) {
                    messageSendPreview.dismiss(!shownDialog);
                    messageSendPreview = null;
                }
            }
            setCaptionAbove(false, false);
        });

        boolean hasMessageToEffect = false;
        MessageObject messageWithCaption = null;

        boolean canHaveStars = false;
        ArrayList<MessageObject> messageObjects = new ArrayList<>();
        int id = 0;
        if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
            HashMap<Object, Object> selectedPhotos = photoLayout.getSelectedPhotos();
            ArrayList<Object> selectedPhotosOrder = photoLayout.getSelectedPhotosOrder();
            if (!selectedPhotos.isEmpty()) {
                final int albumsCount = (int) Math.ceil(selectedPhotos.size() / 10f);
                for (int i = 0; i < albumsCount; ++i) {
                    int count = Math.min(10, selectedPhotos.size() - (i * 10));
                    long group_id = Utilities.random.nextLong();
                    for (int a = 0; a < count; a++) {
                        if (i * 10 + a >= selectedPhotosOrder.size()) {
                            continue;
                        }
                        MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) selectedPhotos.get(selectedPhotosOrder.get(i * 10 + a));
                        TLRPC.TL_message msg = new TLRPC.TL_message();
                        msg.id = id++;
                        msg.out = true;
                        msg.from_id = MessagesController.getInstance(currentAccount).getPeer(UserConfig.getInstance(currentAccount).getClientUserId());
                        msg.peer_id = MessagesController.getInstance(currentAccount).getPeer(dialogId);
                        if (!photoEntry.isVideo && photoEntry.imagePath != null) {
                            msg.attachPath = photoEntry.imagePath;
                        } else if (photoEntry.path != null) {
                            msg.attachPath = photoEntry.path;
                        }
                        if (count > 0) {
                            msg.grouped_id = group_id;
                        }
                        int w = photoEntry.width;
                        int h = photoEntry.height;
                        int orientation = photoEntry.orientation;
                        if (photoEntry.isVideo) {
                            if (photoEntry.videoOrientation == -1) {
                                MediaMetadataRetriever retriever = null;
                                ParcelFileDescriptor fd = null;
                                try {
                                    retriever = new MediaMetadataRetriever();
                                    if (photoEntry.isLivePhoto() && photoEntry.livePhotoVideoOffset > 0) {
                                        final File file = new File(photoEntry.path);
                                        fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                                        retriever.setDataSource(fd.getFileDescriptor(), photoEntry.livePhotoVideoOffset, file.length() - photoEntry.livePhotoVideoOffset);
                                    } else {
                                        retriever.setDataSource(photoEntry.path);
                                    }
                                    photoEntry.videoOrientation = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
                                } catch (Exception e) {
                                    photoEntry.videoOrientation = 0;
                                    FileLog.e(e);
                                } finally {
                                    if (retriever != null) {
                                        try {
                                            retriever.release();
                                        } catch (IOException e) {
                                            FileLog.e(e);
                                        }
                                    }
                                    if (fd != null) {
                                        try {
                                            fd.close();
                                        } catch (IOException e) {
                                            FileLog.e(e);
                                        }
                                    }
                                }
                            }
                            orientation = photoEntry.videoOrientation;
                        }
                        if (orientation / 90 % 2 != 0) {
                            int _w = w;
                            w = h;
                            h = _w;
                        }
                        if (photoEntry.isLivePhoto()) {
                            msg.media = new TLRPC.TL_messageMediaPhoto();
                            msg.media.live_photo = true;
                            msg.media.photo = new TLRPC.TL_photo();
                            TLRPC.TL_photoSize photoSize = new TLRPC.TL_photoSize();
                            photoSize.w = w;
                            photoSize.h = h;
                            photoSize.location = new TLRPC.TL_fileLocationToBeDeprecated();
                            msg.media.photo.sizes.add(photoSize);
                            msg.media.document = new TLRPC.TL_document();
                            msg.media.document.mime_type = MimeTypeMap.getSingleton().getExtensionFromMimeType(msg.attachPath);
                            TLRPC.TL_documentAttributeVideo attr = new TLRPC.TL_documentAttributeVideo();
                            attr.w = w;
                            attr.h = h;
                            attr.duration = photoEntry.duration;
                            msg.media.document.attributes.add(attr);
                        } else if (photoEntry.isVideo) {
                            msg.media = new TLRPC.TL_messageMediaDocument();
                            msg.media.document = new TLRPC.TL_document();
                            msg.media.document.mime_type = MimeTypeMap.getSingleton().getExtensionFromMimeType(msg.attachPath);
                            TLRPC.TL_documentAttributeVideo attr = new TLRPC.TL_documentAttributeVideo();
                            attr.w = w;
                            attr.h = h;
                            attr.duration = photoEntry.duration;
                            msg.media.document.attributes.add(attr);
                        } else {
                            msg.media = new TLRPC.TL_messageMediaPhoto();
                            msg.media.photo = new TLRPC.TL_photo();
                            TLRPC.TL_photoSize photoSize = new TLRPC.TL_photoSize();
                            photoSize.w = w;
                            photoSize.h = h;
                            photoSize.location = new TLRPC.TL_fileLocationToBeDeprecated();
                            msg.media.photo.sizes.add(photoSize);
                        }
                        msg.media.spoiler = photoEntry.hasSpoiler;
                        msg.message = photoEntry.caption == null ? "" : photoEntry.caption.toString();
                        if (TextUtils.isEmpty(msg.message) && i == 0 && a == 0) {
                            CharSequence[] message = new CharSequence[]{ getCommentView().getText() };
                            MessageObject.addLinks(true, message[0]);
                            msg.entities = MediaDataController.getInstance(currentAccount).getEntities(message, true);
                            msg.message = message[0].toString();
                        }
                        if (i == 0 && replyMessage != null && !replyMessage.isTopicMainMessage) {
                            TLRPC.TL_messageReplyHeader reply_to = new TLRPC.TL_messageReplyHeader();
                            if (replyTopMessage != null) {
                                reply_to.flags |= 2;
                                reply_to.reply_to_top_id = replyTopMessage.getId();
                            }
                            reply_to.flags |= 16;
                            reply_to.reply_to_msg_id = replyMessage.getId();
                            msg.reply_to = reply_to;
                        }
                        MessageObject messageObject = new MessageObject(currentAccount, msg, true, false);
                        if (i == 0 && replyMessage != null && !replyMessage.isTopicMainMessage) {
                            messageObject.replyMessageObject = replyMessage;
                        }
                        messageObject.sendPreviewEntry = photoEntry;
                        messageObject.sendPreview = true;
                        messageObject.notime = true;
                        messageObject.isOutOwnerCached = true;
                        hasMessageToEffect = true;
                        messageObjects.add(messageObject);
                        if (messageWithCaption == null && !TextUtils.isEmpty(msg.message)) {
                            messageWithCaption = messageObject;
                        }
                        canHaveStars = true;
                    }
                }
            }
        } else {
            if (currentAttachLayout == contactsLayout) {
                if (!TextUtils.isEmpty(getCommentView().getText())) {
                    hasMessageToEffect = true;
                    TLRPC.TL_message msg = new TLRPC.TL_message();
                    msg.id = id++;
                    msg.out = true;
                    msg.from_id = MessagesController.getInstance(currentAccount).getPeer(UserConfig.getInstance(currentAccount).getClientUserId());
                    msg.peer_id = MessagesController.getInstance(currentAccount).getPeer(dialogId);
                    CharSequence[] message = new CharSequence[]{ getCommentView().getText() };
                    MessageObject.addLinks(true, message[0]);
                    msg.entities = MediaDataController.getInstance(currentAccount).getEntities(message, true);
                    msg.message = message[0].toString();
                    MessageObject messageObject = new MessageObject(currentAccount, msg, true, false);
                    messageObject.sendPreview = true;
                    messageObject.notime = true;
                    messageObject.isOutOwnerCached = true;
                    messageObjects.add(messageObject);
                }
                ArrayList<TLGen_User> users = contactsLayout.getSelected();
                for (int i = 0; i < users.size(); ++i) {
                    TLGen_User contact = users.get(i);
                    hasMessageToEffect = true;
                    TLRPC.TL_message msg = new TLRPC.TL_message();
                    msg.id = id++;
                    msg.out = true;
                    msg.from_id = MessagesController.getInstance(currentAccount).getPeer(UserConfig.getInstance(currentAccount).getClientUserId());
                    msg.peer_id = MessagesController.getInstance(currentAccount).getPeer(dialogId);
                    msg.media = new TLRPC.TL_messageMediaContact();
                    msg.media.phone_number = contact.phone;
                    msg.media.first_name = contact.first_name;
                    msg.media.last_name = contact.last_name;
                    if (!contact.restriction_reason.isEmpty() && contact.restriction_reason.get(0).text.startsWith("BEGIN:VCARD")) {
                        msg.media.vcard = contact.restriction_reason.get(0).text;
                    } else {
                        msg.media.vcard = "";
                    }
                    msg.media.user_id = contact.id;
                    MessageObject messageObject = new MessageObject(currentAccount, msg, true, false);
                    messageObject.sendPreview = true;
                    messageObject.notime = true;
                    messageObject.isOutOwnerCached = true;
                    messageObjects.add(messageObject);
                }
            } else if (currentAttachLayout == documentLayout) {
                for (int i = 0; i < documentLayout.selectedFilesOrder.size(); ++i) {
                    final String path = documentLayout.selectedFilesOrder.get(i);
                    if (path == null) continue;
                    int index = path.lastIndexOf(File.separator);
                    String filename = index < 0 ? path : path.substring(index + 1);
                    if (TextUtils.isEmpty(filename)) continue;
                    TLRPC.TL_message msg = new TLRPC.TL_message();
                    msg.id = id++;
                    msg.out = true;
                    msg.from_id = MessagesController.getInstance(currentAccount).getPeer(UserConfig.getInstance(currentAccount).getClientUserId());
                    msg.peer_id = MessagesController.getInstance(currentAccount).getPeer(dialogId);
                    msg.media = new TLRPC.TL_messageMediaDocument();
                    msg.attachPath = path;
                    msg.media.document = new TLRPC.TL_document();
                    msg.media.document.file_name = filename;
                    msg.media.document.size = new File(path).length();
                    if (TextUtils.isEmpty(msg.message) && i == 0) {
                        CharSequence[] message = new CharSequence[]{ getCommentView().getText() };
                        msg.entities = MediaDataController.getInstance(currentAccount).getEntities(message, true);
                        msg.message = message[0].toString();
                    }
                    MessageObject messageObject = new MessageObject(currentAccount, msg, true, false);
                    messageObject.attachPathExists = true;
                    messageObject.sendPreview = true;
                    messageObject.notime = true;
                    messageObject.isOutOwnerCached = true;
                    messageObjects.add(messageObject);
                    hasMessageToEffect = true;
                    if (i == 0 && messageWithCaption == null && !TextUtils.isEmpty(msg.message)) {
                        messageWithCaption = messageObject;
                    }
                }
            } else if (currentAttachLayout == audioLayout) {
                hasMessageToEffect = true;
                messageObjects.addAll(audioLayout.getSelected());
                if (!messageObjects.isEmpty()) {
                    MessageObject firstMessageObject = messageObjects.get(0);
                    CharSequence[] message = new CharSequence[]{ getCommentView().getText() };
                    MessageObject.addLinks(true, message[0]);
                    firstMessageObject.messageOwner.entities = MediaDataController.getInstance(currentAccount).getEntities(message, true);
                    firstMessageObject.messageOwner.message = message[0].toString();
                    if (!TextUtils.isEmpty(firstMessageObject.messageOwner.message)) {
                        messageWithCaption = firstMessageObject;
                        firstMessageObject.generateCaption();
                    }
                }
                if (messageObjects.size() > 1) {
                    for (int i = 0; i < Math.ceil(messageObjects.size() / 10f); ++i) {
                        int count = Math.min(10, messageObjects.size() - (i * 10));
                        long group_id = Utilities.random.nextLong();
                        for (int a = 0; a < count; a++) {
                            final int j = i * 10 + a;
                            if (j >= messageObjects.size()) {
                                continue;
                            }
                            messageObjects.get(j).messageOwner.grouped_id = group_id;
                        }
                    }
                }
            }
        }

        if (messageObjects.isEmpty()) {
            messageSendPreview = null;
            return false;
        }

        ItemOptions options = ItemOptions.makeOptions(containerView, resourcesProvider, writeButton);
        if (messageWithCaption != null && (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout)) {
            MessagePreviewView.ToggleButton button = new MessagePreviewView.ToggleButton(
                context,
                R.raw.position_below, getString(R.string.CaptionAbove),
                R.raw.position_above, getString(R.string.CaptionBelow),
                resourcesProvider
            );
            final MessageObject msg = messageWithCaption;
            button.setState(!(msg.messageOwner.invert_media = captionAbove), false);
            button.setOnClickListener(v -> {
                setCaptionAbove(!captionAbove);
                msg.messageOwner.invert_media = captionAbove;
                button.setState(!captionAbove, true);
                messageSendPreview.changeMessage(msg);
                if (photoLayout != null && photoLayout.captionItem != null) {
                    photoLayout.captionItem.setState(!captionAbove, true);
                }
                messageSendPreview.scrollTo(!captionAbove);
            });
            options.addView(button);
            if (!editOnly && editingMessageObject == null) {
                options.addGap();
            }
        }
        final boolean self = UserObject.isUserSelf(user);
        if (!editOnly && editingMessageObject == null && (chatActivity == null || !ChatObject.isMonoForum(chatActivity.getCurrentChat())) && ((chatActivity != null && chatActivity.canScheduleMessage()) || currentAttachLayout.canScheduleMessages())) {
            final long finalDialogId = dialogId;
            options.add(R.drawable.msg_calendar2, getString(self ? R.string.SetReminder : R.string.ScheduleMessage), () -> {
                trackScheduleDatePicker(AlertsCreator.createScheduleDatePickerDialog(getContext(), finalDialogId, (notify, scheduleDate, scheduleRepeatPeriod) -> {
                    final long effectId = messageSendPreview != null ? messageSendPreview.getSelectedEffect() : 0;
                    writeButton.setEffect(ChatAttachAlert.this.effectId = effectId);
                    boolean shownDialog = false;
                    if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                        shownDialog = sendPressed(notify, scheduleDate, scheduleRepeatPeriod, effectId, isCaptionAbove());
                    } else {
                        if (!currentAttachLayout.sendSelectedItems(notify, scheduleDate, scheduleRepeatPeriod, effectId, isCaptionAbove())) {
                            dismiss();
                        }
                    }
                    if (messageSendPreview != null) {
                        messageSendPreview.dismiss(!shownDialog);
                        messageSendPreview = null;
                    }
                }, resourcesProvider));
            });
        }
        if (!editOnly && (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) && currentAttachLayout.getSelectedItemsCount() == 1 && chatActivity != null && ChatObject.isMonoForum(chatActivity.getCurrentChat())) {
            final ChatActivity finalChatActivity = chatActivity;
            final long finalDialogId1 = dialogId;
            options.add(R.drawable.input_suggest_paid_24, getString(R.string.PostSuggestionsSendWithOffer), () -> {
                new MessageSuggestionOfferSheet(getContext(), currentAccount, finalDialogId1,
                        finalChatActivity.messageSuggestionParams != null ? finalChatActivity.messageSuggestionParams: MessageSuggestionParams.empty(),
                        finalChatActivity, resourcesProvider, MessageSuggestionOfferSheet.MODE_INPUT, (params) -> {

                    finalChatActivity.messageSuggestionParams = params;
                    final boolean shownDialog = sendPressed(true, 0, 0, effectId, isCaptionAbove());
                    if (messageSendPreview != null) {
                        messageSendPreview.dismiss(!shownDialog);
                        messageSendPreview = null;
                    }
                }).show();
            });
        }
        if (!editOnly && editingMessageObject == null && !self) {
            options.add(R.drawable.input_notify_off, getString(R.string.SendWithoutSound), () -> {
                final long effectId = messageSendPreview != null ? messageSendPreview.getSelectedEffect() : 0;
                writeButton.setEffect(ChatAttachAlert.this.effectId = effectId);
                boolean shownDialog = false;
                if (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) {
                    shownDialog = sendPressed(false, 0, 0, effectId, isCaptionAbove());
                } else {
                    if (!currentAttachLayout.sendSelectedItems(false, 0, 0, effectId, isCaptionAbove())) {
                        dismiss();
                    }
                }
                if (messageSendPreview != null) {
                    messageSendPreview.dismiss(!shownDialog);
                    messageSendPreview = null;
                }
            });
        }
        if (editingMessageObject == null && canHaveStars && chatActivity != null && ChatObject.isChannelAndNotMegaGroup(chatActivity.getCurrentChat()) && chatActivity.getCurrentChatInfo() != null && chatActivity.getCurrentChatInfo().paid_media_allowed) {
            ActionBarMenuSubItem item = options.add(R.drawable.menu_feature_paid, getString(R.string.PaidMediaButton), null).getLast();
            item.setOnClickListener(v -> {
                if (photoLayout == null) return;
                StarsIntroActivity.showMediaPriceSheet(context, photoLayout.getStarsPrice(), true, (amount, done) -> {
                    done.run();
                    photoLayout.setStarsPrice(amount);
                    if (amount != null && amount > 0) {
                        item.setText(getString(R.string.PaidMediaPriceButton));
                        item.setSubtext(formatPluralString("Stars", (int) (long) amount));
                        messageSendPreview.setStars(amount);
                    } else {
                        item.setText(getString(R.string.PaidMediaButton));
                        item.setSubtext(null);
                        messageSendPreview.setStars(0);
                    }
                }, resourcesProvider);
            });
            long amount = photoLayout.getStarsPrice();
            if (amount > 0) {
                item.setText(getString(R.string.PaidMediaPriceButton));
                item.setSubtext(formatPluralString("Stars", (int) amount));
            } else {
                item.setText(getString(R.string.PaidMediaButton));
                item.setSubtext(null);
            }
            messageSendPreview.setStars(amount);
        }
        if (options.getItemsCount() > 0) {
            options.setupSelectors();
            messageSendPreview.setItemOptions(options);
        }

        messageSendPreview.setMessageObjects(messageObjects);
        if (editingMessageObject == null && dialogId >= 0 && hasMessageToEffect) {
            messageSendPreview.allowEffectSelector(baseFragment);
            messageSendPreview.setEffectId(effectId);
        }

        messageSendPreview.show();

        try {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        } catch (Exception ignored) {}

        return true;
    }

    public void updatePhotoPreview(boolean show) {
        if (show && currentAttachLayout == photoLayout && usesUnifiedMediaSheet(photoLayout)) {
            openOriGramSendPreview(true, oriGramGalleryHeaderCount);
            return;
        }
        if (show) {
            if (!canOpenPreview) {
                return;
            }
            if (photoPreviewLayout == null) {
                photoPreviewLayout = new ChatAttachAlertPhotoLayoutPreview(this, getContext(), (parentThemeDelegate != null ? parentThemeDelegate : resourcesProvider));
                photoPreviewLayout.bringToFront();
            }
            showLayout(currentAttachLayout == photoPreviewLayout ? photoLayout : photoPreviewLayout);
        } else {
            showLayout(photoLayout);
        }
    }

    public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == 18 && photoLayout != null) {
            photoLayout.onHeaderCameraPermissionResult(grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED);
        }
        if (requestCode == BasePermissionsActivity.REQUEST_CODE_ATTACH_CONTACT && grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openContactsLayout();
        }
    }

    private void openContactsLayout() {
        openContactsLayout(true);
    }

    private void openContactsLayout(boolean animated) {
        if (!plainTextEnabled) {
            restrictedLayout = new ChatAttachRestrictedLayout(5, this, getContext(), resourcesProvider);
            showLayout(restrictedLayout);
        }
        if (contactsLayout == null) {
            layouts[2] = contactsLayout = new ChatAttachAlertContactsLayout(this, getContext(), resourcesProvider);
            contactsLayout.setDelegate(new ChatAttachAlertContactsLayout.PhonebookShareAlertDelegate() {
                @Override
                public void didSelectContact(TLGen_User user, boolean notify, int scheduleDate, long effectId, boolean invertMedia, long payStars) {
                    ((ChatActivity) baseFragment).sendContact(user, notify, scheduleDate, effectId, invertMedia, payStars);
                }

                @Override
                public void didSelectContacts(ArrayList<TLGen_User> users, String caption, boolean notify, int scheduleDate, long effectId, boolean invertMedia, long payStars) {
                    ((ChatActivity) baseFragment).sendContacts(users, caption, notify, scheduleDate, effectId, invertMedia, 0);
                }
            });
        }
        if (baseFragment instanceof ChatActivity) {
            ChatActivity chatActivity = (ChatActivity) baseFragment;
            TLGen_Chat currentChat = chatActivity.getCurrentChat();
            contactsLayout.setMultipleSelectionAllowed(!(currentChat != null && !ChatObject.hasAdminRights(currentChat) && currentChat.slowmode_enabled));
        }
        showLayout(contactsLayout, LAYOUT_TYPE_CONTACTS, animated);
    }

    private void openQuickRepliesLayout() {
        if (quickRepliesLayout == null) {
            layouts[7] = quickRepliesLayout = new ChatAttachAlertQuickRepliesLayout(this, getContext(), resourcesProvider);
            quickRepliesLayout.setupBlurredSearchField(iBlur3FactoryLiquidGlass);
        }
        showLayout(quickRepliesLayout);
    }

    public boolean checkCanRemoveRestrictionsByBoosts() {
        return (baseFragment instanceof ChatActivity) && ((ChatActivity) baseFragment).checkCanRemoveRestrictionsByBoosts();
    }

    private void openAudioLayout(boolean show) {
        if (!musicEnabled) {
            if (show) {
                restrictedLayout = new ChatAttachRestrictedLayout(3, this, getContext(), resourcesProvider);
                showLayout(restrictedLayout);
            }
        }
        if (audioLayout == null) {
            layouts[3] = audioLayout = new ChatAttachAlertAudioLayout(this, getContext(), resourcesProvider);
            audioLayout.setupBlurredSearchField(iBlur3FactoryLiquidGlass);
            audioLayout.setDelegate(new ChatAttachAlertAudioLayout.AudioSelectDelegate() {
                @Override
                public void didSelectAudio(ArrayList<MessageObject> audios, CharSequence caption, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia, long payStars) {
                    if (audioSelectDelegate != null) {
                        audioSelectDelegate.didSelectAudio(audios, caption, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
                    } else if (baseFragment != null && baseFragment instanceof ChatActivity) {
                        ((ChatActivity) baseFragment).sendAudio(audios, caption, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
                    } else if (delegate != null) {
                        delegate.sendAudio(audios, caption, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
                    }
                }

                @Override
                public boolean didSelectArticleAudio(ArrayList<MessageObject> audios, CharSequence caption) {
                    return audioSelectDelegate != null && audioSelectDelegate.didSelectArticleAudio(audios, caption);
                }
            });
            if (isPollAttach) audioLayout.setMaxSelectedFiles(1);
        }
        if (articlePicker) {
            audioLayout.setMaxSelectedFiles(maxSelectedPhotos);
        }
        if (!articlePicker && baseFragment instanceof ChatActivity) {
            ChatActivity chatActivity = (ChatActivity) baseFragment;
            TLGen_Chat currentChat = chatActivity.getCurrentChat();
            audioLayout.setMaxSelectedFiles(currentChat != null && !ChatObject.hasAdminRights(currentChat) && currentChat.slowmode_enabled || editingMessageObject != null ? 1 : -1);
        }
        if (show) {
            showLayout(audioLayout);
        }
    }

    public void openColorsLayout() {
        if (colorsLayout == null) {
            layouts[13] = colorsLayout = new ChatAttachAlertColorsLayout(this, getContext(), resourcesProvider);
            colorsLayout.setDelegate((wallpaper -> {
                if (delegate != null) {
                    delegate.onWallpaperSelected(wallpaper);
                }
            }));
        }
        showLayout(colorsLayout);
    }

    private void openDocumentsLayout(boolean show) {
        if (!documentsEnabled) {
            if (show) {
                restrictedLayout = new ChatAttachRestrictedLayout(4, this, getContext(), resourcesProvider);
                showLayout(restrictedLayout);
            }
        }
        if (documentLayout == null) {
            int type = isSoundPicker ? ChatAttachAlertDocumentLayout.TYPE_RINGTONE : ChatAttachAlertDocumentLayout.TYPE_DEFAULT;
            layouts[4] = documentLayout = new ChatAttachAlertDocumentLayout(this, getContext(), type, resourcesProvider);
            documentLayout.setDelegate(new ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate() {
                @Override
                public void didSelectFiles(ArrayList<String> files, String caption, ArrayList<TLRPC.MessageEntity> captionEntities, ArrayList<MessageObject> fmessages, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia, long payStars) {
                    if (documentsDelegate != null) {
                        documentsDelegate.didSelectFiles(files, caption, captionEntities, fmessages, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
                    } else if (baseFragment instanceof ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate) {
                        ((ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate) baseFragment).didSelectFiles(files, caption, captionEntities, fmessages, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
                    } else if (baseFragment instanceof PassportActivity) {
                        ((PassportActivity) baseFragment).didSelectFiles(files, caption, notify, scheduleDate, effectId, invertMedia);
                    }
                }

                @Override
                public boolean didSelectArticleFiles(ArrayList<Object> ordered, CharSequence caption) {
                    return documentsDelegate != null && documentsDelegate.didSelectArticleFiles(ordered, caption);
                }

                @Override
                public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long payStars) {
                    if (documentsDelegate != null) {
                        documentsDelegate.didSelectPhotos(photos, notify, scheduleDate, scheduleRepeatPeriod, payStars);
                    } else if (baseFragment instanceof ChatActivity) {
                        ((ChatActivity) baseFragment).didSelectPhotos(photos, notify, scheduleDate, scheduleRepeatPeriod, payStars);
                    } else if (baseFragment instanceof PassportActivity) {
                        ((PassportActivity) baseFragment).didSelectPhotos(photos, notify, scheduleDate);
                    }
                }

                @Override
                public void startDocumentSelectActivity() {
                    if (documentsDelegate != null) {
                        documentsDelegate.startDocumentSelectActivity();
                    } else if (baseFragment instanceof ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate) {
                        ((ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate) baseFragment).startDocumentSelectActivity();
                    } else if (baseFragment instanceof PassportActivity) {
                        ((PassportActivity) baseFragment).startDocumentSelectActivity();
                    }
                }

                @Override
                public void startMusicSelectActivity() {
                    if (articlePicker) openArticleAudioWithPermission();
                    else openAudioLayout(true);
                }
            });
        }
        if (articlePicker) {
            documentLayout.setMaxSelectedFiles(maxSelectedPhotos);
        } else if (isPollAttach) {
            documentLayout.setMaxSelectedFiles(1);
        } else if (baseFragment instanceof ChatActivity) {
            ChatActivity chatActivity = (ChatActivity) baseFragment;
            TLGen_Chat currentChat = chatActivity.getCurrentChat();
            documentLayout.setMaxSelectedFiles(currentChat != null && !ChatObject.hasAdminRights(currentChat) && currentChat.slowmode_enabled || editingMessageObject != null ? 1 : -1);
        } else {
            documentLayout.setMaxSelectedFiles(maxSelectedPhotos);
            documentLayout.setCanSelectOnlyImageFiles(!isSoundPicker && !allowEnterCaption);
        }
        documentLayout.isSoundPicker = isSoundPicker;
        if (show) {
            showLayout(documentLayout);
        }
    }

    public boolean showSendButtonOnly(boolean show, boolean animated) {
        if (show == (frameLayout2.getTag() != null)) {
            return false;
        }
        if (commentsAnimator != null) {
            commentsAnimator.cancel();
        }
        frameLayout2.setTag(show ? 1 : null);
        if (show) {
            writeButtonContainer.setVisibility(View.VISIBLE);
        } else if (typeButtonsAvailable && !header.isPinned()) {
            buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        }
        if (animated) {
            commentsAnimator = new AnimatorSet();
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.SCALE_X, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.SCALE_Y, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.ALPHA, show ? 1.0f : 0.0f));
            animators.add(ObjectAnimator.ofFloat(writeButton, View.SCALE_X, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButton, View.SCALE_Y, show ? 1.0f : 0.2f));
            if (typeButtonsAvailable) {
                animators.add(ObjectAnimator.ofFloat(buttonsRecyclerViewWrapper, View.TRANSLATION_Y, show ? dp(36) : 0));
                animators.add(ObjectAnimator.ofFloat(buttonsRecyclerViewWrapper, View.ALPHA, show ? 0 : 1f));
            }
            commentsAnimator.playTogether(animators);
            commentsAnimator.setInterpolator(new DecelerateInterpolator());
            commentsAnimator.setDuration(180);
            commentsAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (animation.equals(commentsAnimator)) {
                        if (!show) {
                            writeButtonContainer.setVisibility(View.INVISIBLE);
                        } else if (typeButtonsAvailable) {
                            if (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons()) {
                                buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                            }
                        }
                        commentsAnimator = null;
                    }
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (animation.equals(commentsAnimator)) {
                        commentsAnimator = null;
                    }
                }
            });
            commentsAnimator.start();
        } else {
            writeButtonContainer.setScaleX(show ? 1.0f : 0.2f);
            writeButtonContainer.setScaleY(show ? 1.0f : 0.2f);
            writeButtonContainer.setAlpha(show ? 1.0f : 0.0f);
            writeButton.setScaleX(show ? 1.0f : 0.2f);
            writeButton.setScaleY(show ? 1.0f : 0.2f);
            if (typeButtonsAvailable) {
                buttonsRecyclerViewWrapper.setTranslationY(show ? dp(36) : 0);
                buttonsRecyclerViewWrapper.setAlpha(show ? 0 : 1f);
                if (show && (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons())) {
                    buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                }
            }
            if (!show) {
                writeButtonContainer.setVisibility(View.INVISIBLE);
            }
        }
        writeButton.setCount(0, animated);
        return true;
    }

    /** The immediate caption path must settle the same tabs as the animated path. */
    private void settleCaptionTypeButtons(boolean show) {
        if (!typeButtonsAvailable || (currentAttachLayout != null && !currentAttachLayout.shouldHideBottomButtons())) {
            return;
        }
        final boolean pinned = header.isPinned() && !useOriGramBottomGalleryActions();
        final boolean hidden = show || pinned;
        buttonsRecyclerViewWrapper.setAlpha(hidden ? 0f : 1f);
        buttonsRecyclerViewWrapper.setTranslationY(show ? dp(36) : pinned ? dp(44) : 0f);
        buttonsRecyclerViewWrapper.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
    }

    private boolean showCommentTextView(boolean show, boolean animated) {
        animatorCaptionVisible.setValue(show, animated);

        if (show == (frameLayout2.getTag() != null)) {
            if (show && !animated && commentsAnimator == null) {
                settleCaptionTypeButtons(true);
            }
            return false;
        }
        if (commentsAnimator != null) {
            commentsAnimator.cancel();
        }
        frameLayout2.setTag(show ? 1 : null);
        if (commentTextView.getEditText().isFocused()) {
            hideSoftInput(commentTextView.getEditText());
        }
        commentTextView.hidePopup(true);
        topCommentTextView.hidePopup(true);
        if (show) {
            if (!isSoundPicker) {
                frameLayout2.setVisibility(View.VISIBLE);
            }
            writeButtonContainer.setVisibility(View.VISIBLE);
        } else if (typeButtonsAvailable && !header.isPinned()) {
            // not over a sheet opened up to its header: the tabs are hidden there
            buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        }
        final boolean allowAbove = (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout);
        final boolean above = allowAbove && captionAbove;
        if (animated) {
            commentsAnimator = new AnimatorSet();
            if (above) {
                topCommentContainer.setVisibility(View.VISIBLE);
            }
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(frameLayout2, View.ALPHA, show ? 1.0f : 0.0f));
            animators.add(ObjectAnimator.ofFloat(captionContainer, View.ALPHA, show && !above ? 1.0f : 0.0f));
            if (show && !above) {
                captionContainer.setVisibility(View.VISIBLE);
                animators.add(ObjectAnimator.ofFloat(captionContainer, View.TRANSLATION_Y, 0));
            }
            animators.add(ObjectAnimator.ofFloat(topCommentContainer, View.ALPHA, show && above ? 1.0f : 0.0f));
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.SCALE_X, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.SCALE_Y, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButtonContainer, View.ALPHA, show ? 1.0f : 0.0f));
            animators.add(ObjectAnimator.ofFloat(writeButton, View.SCALE_X, show ? 1.0f : 0.2f));
            animators.add(ObjectAnimator.ofFloat(writeButton, View.SCALE_Y, show ? 1.0f : 0.2f));
            if (header.isPinned()) {
                animators.add(ObjectAnimator.ofFloat(frameLayout2, View.TRANSLATION_Y, show ? 0.0f : dp(48)));
            } else if (typeButtonsAvailable) {
                animators.add(ObjectAnimator.ofFloat(buttonsRecyclerViewWrapper, View.TRANSLATION_Y, show ? dp(36) : 0));
                animators.add(ObjectAnimator.ofFloat(buttonsRecyclerViewWrapper, View.ALPHA, show ? 0 : 1f));
            }

            if (above) {
                ValueAnimator va = ValueAnimator.ofFloat(0, 1);
                va.addUpdateListener(a -> {
                    updatedTopCaptionHeight();
                });
                animators.add(va);
            }
            commentsAnimator.playTogether(animators);
            commentsAnimator.setInterpolator(new DecelerateInterpolator());
            commentsAnimator.setDuration(180);
            commentsAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (animation.equals(commentsAnimator)) {
                        if (!show) {
                            if (!isSoundPicker) {
                                frameLayout2.setVisibility(View.INVISIBLE);
                            }
                            writeButtonContainer.setVisibility(View.INVISIBLE);
                        } else if (typeButtonsAvailable) {
                            if (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons()) {
                                buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                            }
                        }
                        if (above) {
                            updatedTopCaptionHeight();
                            topCommentContainer.setVisibility(show ? View.VISIBLE : View.GONE);
                        }
                        commentsAnimator = null;
                    }
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (animation.equals(commentsAnimator)) {
                        commentsAnimator = null;
                    }
                }
            });
            commentsAnimator.start();
        } else {
            frameLayout2.setAlpha(show ? 1.0f : 0.0f);
            captionContainer.setAlpha(show && !above ? 1.0f : 0.0f);
            if (show && !above) {
                captionContainer.setVisibility(View.VISIBLE);
                captionContainer.setTranslationY(0);
            }
            writeButtonContainer.setScaleX(show ? 1.0f : 0.2f);
            writeButtonContainer.setScaleY(show ? 1.0f : 0.2f);
            writeButtonContainer.setAlpha(show ? 1.0f : 0.0f);
            topCommentContainer.setVisibility(show && above ? View.VISIBLE : View.GONE);
            topCommentContainer.setAlpha(show && above ? 1.0f : 0.0f);
            writeButton.setScaleX(show ? 1.0f : 0.2f);
            writeButton.setScaleY(show ? 1.0f : 0.2f);
            if (header.isPinned()) {
                frameLayout2.setTranslationY(show ? 0.0f : dp(48));
            }
            settleCaptionTypeButtons(show);
            if (!show) {
                frameLayout2.setVisibility(View.INVISIBLE);
                writeButtonContainer.setVisibility(View.INVISIBLE);
            }
            if (above) {
                updatedTopCaptionHeight();
            }
        }
        writeButton.setCount(show ? Math.max(1, currentAttachLayout.getSelectedItemsCount()) : 0, animated);
        final long starsPrice = editingMessageObject != null ? 0 : MessagesController.getInstance(currentAccount).getSendPaidMessagesStars(getDialogId());
        final int messagesCount = currentAttachLayout.getSelectedItemsCount() + getAdditionalMessagesCount();
        writeButton.setStarsPrice(starsPrice, messagesCount);
        if (commentTextView != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) commentTextView.getLayoutParams();
            final int newRightMargin = Math.max(dp(48), writeButton.width());
            if (lp.rightMargin != newRightMargin) {
                lp.rightMargin = newRightMargin;
                commentTextView.setLayoutParams(lp);
            }
        }
        return true;
    }

    public int getAdditionalMessagesCount() {
        if (baseFragment instanceof ChatActivity) {
            ChatActivity chatActivity = (ChatActivity) baseFragment;
            if (chatActivity.messagePreviewParams != null) {
                return chatActivity.messagePreviewParams.getForwardedMessagesCount();
            }
        }
        return 0;
    }

    private final Property<ChatAttachAlert, Float> ATTACH_ALERT_PROGRESS = new AnimationProperties.FloatProperty<ChatAttachAlert>("openProgress") {

        private float openProgress;

        @Override
        public void setValue(ChatAttachAlert object, float value) {
            for (int a = 0, N = buttonsRecyclerView.getChildCount(); a < N; a++) {
                float startTime = 32.0f * (3 - a);
                View child = buttonsRecyclerView.getChildAt(a);
                float scale;
                if (value > startTime) {
                    float elapsedTime = value - startTime;
                    if (elapsedTime <= 200.0f) {
                        scale = 1.1f * CubicBezierInterpolator.EASE_OUT.getInterpolation(elapsedTime / 200.0f);
                        child.setAlpha(CubicBezierInterpolator.EASE_BOTH.getInterpolation(elapsedTime / 200.0f));
                    } else {
                        child.setAlpha(1.0f);
                        elapsedTime -= 200.0f;
                        if (elapsedTime <= 100.0f) {
                            scale = 1.1f - 0.1f * CubicBezierInterpolator.EASE_IN.getInterpolation(elapsedTime / 100.0f);
                        } else {
                            scale = 1.0f;
                        }
                    }
                } else {
                    scale = 0;
                }

                if (child instanceof AttachButtonBase) {
                    AttachButtonBase attachButton = (AttachButtonBase) child;
                    attachButton.glassTabView.setAttachScale(scale);
                }
            }
        }

        @Override
        public Float get(ChatAttachAlert object) {
            return openProgress;
        }
    };

    @Override
    protected void cancelSheetAnimation() {
        // a close during the open: the open ends first (its end runs once, the overshoot settles, see finishOpenAnimationNow)
        finishOpenAnimationNow();
        if (currentSheetAnimation != null) {
            currentSheetAnimation.cancel();
            if (appearSpringAnimation != null) {
                appearSpringAnimation.cancel();
            }
            if (buttonsAnimation != null) {
                buttonsAnimation.cancel();
            }
            currentSheetAnimation = null;
            currentSheetAnimationType = 0;
        }
    }

    private SpringAnimation appearSpringAnimation;
    private AnimatorSet buttonsAnimation;
    /** The open spring's damping for a nested sheet: about 0.5 % of the travel as overshoot instead of 2.8 % (0.75). */
    private static final float NESTED_OPEN_DAMPING = 0.86f;
    /** The open's end (heavy operations, the delegate); run exactly once per open, see runOpenAnimationEnd. */
    private Runnable openAnimationEnd;
    /** Takes what is left of the open spring's overshoot to 0 after the open was ended early. */
    private ValueAnimator openOvershootSettle;

    private void runOpenAnimationEnd() {
        final Runnable end = openAnimationEnd;
        openAnimationEnd = null;
        if (end != null) {
            end.run();
        }
    }

    @Override
    protected void onSheetDragged() {
        finishOpenAnimationNow();
    }

    /**
     * Ends the open now: the finger (a drag) or a close takes the sheet over. The spring and the tabs' animation stop,
     * their values go to the end, the dim is ended, the open's end runs once. The overshoot the spring had lifted the
     * edge by goes back to 0 in a short animation of its own, never at once.
     */
    private void finishOpenAnimationNow() {
        if (currentSheetAnimationType != 1) {
            return;
        }
        final float overshoot = sheetMetrics.openOvershoot;
        if (appearSpringAnimation != null) {
            final SpringAnimation animator = appearSpringAnimation;
            appearSpringAnimation = null;
            animator.cancel();
        }
        if (buttonsAnimation != null) {
            final AnimatorSet animator = buttonsAnimation;
            buttonsAnimation = null;
            animator.cancel();
        }
        ATTACH_ALERT_PROGRESS.set(this, 400.0f);
        currentSheetAnimationType = 0;
        if (currentSheetAnimation != null) {
            final AnimatorSet animator = currentSheetAnimation;
            currentSheetAnimation = null;
            animator.end();
        }
        runOpenAnimationEnd();
        buttonsRecyclerViewWrapper.setTranslationY(0);
        if (openOvershootSettle != null) {
            final ValueAnimator animator = openOvershootSettle;
            openOvershootSettle = null;
            animator.cancel();
        }
        if (overshoot <= 0 || currentAttachLayout == null) {
            sheetMetrics.openOvershoot = 0;
            if (currentAttachLayout != null) {
                currentAttachLayout.setTranslationY(0);
            }
            return;
        }
        final AttachAlertLayout layout = currentAttachLayout;
        final ValueAnimator settle = ValueAnimator.ofFloat(overshoot, 0);
        settle.addUpdateListener(a -> {
            if (openOvershootSettle != a) {
                return;
            }
            final float value = (float) a.getAnimatedValue();
            sheetMetrics.openOvershoot = value;
            layout.setTranslationY(-value);
            if (containerView != null) {
                containerView.invalidate();
            }
        });
        settle.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (openOvershootSettle == animation) {
                    openOvershootSettle = null;
                    sheetMetrics.openOvershoot = 0;
                    layout.setTranslationY(0);
                    layout.onContainerTranslationUpdated();
                }
            }
        });
        settle.setDuration(120);
        settle.setInterpolator(CubicBezierInterpolator.DEFAULT);
        openOvershootSettle = settle;
        settle.start();
    }

    @Override
    protected boolean onCustomOpenAnimation() {
        if (oriGramSkipCurrentOpenAnimation) {
            oriGramSkipCurrentOpenAnimation = false;
            ATTACH_ALERT_PROGRESS.set(this, 400f);
            // AttachSheetDialog positions the sheet and invokes the normal
            // open-end callback when this method returns false.
            return false;
        }
        photoLayout.setTranslationX(0);

        int fromTranslationY = super.containerView.getMeasuredHeight();
        super.containerView.setTranslationY(fromTranslationY);

        buttonsAnimation = new AnimatorSet();
        buttonsAnimation.playTogether(ObjectAnimator.ofFloat(this, ATTACH_ALERT_PROGRESS, 0.0f, 400.0f));
        buttonsAnimation.setDuration(400);
        buttonsAnimation.setStartDelay(20);
        ATTACH_ALERT_PROGRESS.set(this, 0.0f);
        buttonsAnimation.start();

        if (appearSpringAnimation != null) {
            appearSpringAnimation.cancel();
        }
        appearSpringAnimation = new SpringAnimation(super.containerView, DynamicAnimation.TRANSLATION_Y, 0);
        // a sheet opened over another one (the poll's attach) rises with a smaller overshoot, in about the same time
        appearSpringAnimation.getSpring().setDampingRatio(articlePicker || isPollAttach ? NESTED_OPEN_DAMPING : 0.75f);
        appearSpringAnimation.getSpring().setStiffness(350.0f);
        appearSpringAnimation.start();

        currentSheetAnimationType = 1;
        currentSheetAnimation = new AnimatorSet();
        currentSheetAnimation.playTogether(
                ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, dimBehind ? dimBehindAlpha : 0)
        );
        currentSheetAnimation.setDuration(400);
        currentSheetAnimation.setStartDelay(20);
        currentSheetAnimation.setInterpolator(openInterpolator);
        AnimationNotificationsLocker locker = new AnimationNotificationsLocker();
        BottomSheet.BottomSheetDelegateInterface delegate = super.delegate;
        openAnimationEnd = () -> {
            currentSheetAnimation = null;
            appearSpringAnimation = null;
            locker.unlock();
            currentSheetAnimationType = 0;
            if (delegate != null) {
                delegate.onOpenAnimationEnd();
            }
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
        };
        appearSpringAnimation.addEndListener((animation, cancelled, value, velocity) -> {
            if (appearSpringAnimation == animation && currentSheetAnimation != null && !currentSheetAnimation.isRunning()) {
                runOpenAnimationEnd();
            }
        });
        currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    if (appearSpringAnimation != null && !appearSpringAnimation.isRunning()) {
                        runOpenAnimationEnd();
                    }
                }
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    currentSheetAnimation = null;
                    currentSheetAnimationType = 0;
                }
            }
        });
        locker.lock();
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
        currentSheetAnimation.start();

//        AndroidUtilities.runOnUIThread(() -> {
//            if (currentSheetAnimation != null) {
//                // closes keyboard so navigation bar buttons can be accessible
//                ChatAttachAlert.this.delegate.needEnterComment();
//            }
//        }, 75);
        ValueAnimator navigationBarAnimator = ValueAnimator.ofFloat(0, 1);
        setNavBarAlpha(0);
        navigationBarAnimator.addUpdateListener(a -> {
            setNavBarAlpha((float) a.getAnimatedValue());
        });
        navigationBarAnimator.setStartDelay(25);
        navigationBarAnimator.setDuration(200);
        navigationBarAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        navigationBarAnimator.start();

        return true;
    }

    private void setNavBarAlpha(float alpha) {
        applyNavigationBar();
        getContainer().invalidate();
    }

    /**
     * Edge to edge: the window's navigation bar stays transparent, the sheet under it protects its buttons itself
     * (the navigation bar fade); only the buttons follow the sheet's color.
     */
    private void applyNavigationBar() {
        AndroidUtilities.setNavigationBarColor(this, 0, false);
        AndroidUtilities.setLightNavigationBar(this, AndroidUtilities.computePerceivedBrightness(getShadowDrawableColor()) > 0.721);
    }

    @Override
    protected boolean onContainerTouchEvent(MotionEvent event) {
        return currentAttachLayout.onContainerViewTouchEvent(event);
    }

    private boolean isAttachmentHeaderSearch(EditTextBoldCursor field) {
        return simpleActionBar != null && simpleActionBar.isSearchFieldVisible()
                && simpleActionBar.getSearchField() == field;
    }

    private void clearSharedSearchHeight() {
        if (sharedSearchOwner == null) return;
        final AttachAlertLayout owner = sharedSearchOwner;
        sharedSearchOwner = null;
        sharedSearchHighestTop = -1f;
        sharedSearchShift = 0f;
        setLayoutTranslationY(owner, 0f);
        if (containerView != null) {
            containerView.requestLayout();
            containerView.invalidate();
        }
    }

    boolean isRestoringSharedSearchHeight(AttachAlertLayout owner) {
        return sharedSearchRestoringOwner == owner;
    }

    void endSharedHeaderSearch(AttachAlertLayout owner) {
        if (sharedSearchOwner != owner) return;
        stopMediaHeaderFling();
        releaseMediaHeaderDrag();
        final float top = clampManualTop(sharedSearchHighestTop, sheetMetrics, false);
        clearSharedSearchHeight();
        if (owner != currentAttachLayout || nextAttachLayout != null || isDismissed()) return;
        sharedSearchRestoringOwner = owner;
        final SharedListHeight height = (SharedListHeight) owner;
        height.beginHeaderResize(top);
        height.finishHeaderResize();
        computeSheetMetrics();
        containerView.requestLayout();
    }

    public void makeFocusable(EditTextBoldCursor editText, boolean showKeyboard) {
        final boolean headerSearch = isAttachmentHeaderSearch(editText);
        if (headerSearch && usesSharedAttachmentSheet() && isSharedListAttachment(currentAttachLayout)
                && nextAttachLayout == null && sharedSearchOwner != currentAttachLayout) {
            // Capture the displayed edge before the searching list replaces its native opening anchor.
            clearSharedSearchHeight();
            sharedSearchRestoringOwner = null;
            stopMediaHeaderFling();
            cancelKeyboardPin();
            final RecyclerView list = currentAttachLayout.getKeyboardList();
            if (list != null) list.stopScroll();
            sharedSearchOwner = currentAttachLayout;
            sharedSearchHighestTop = Math.max(sheetMetrics.insetTop, sheetMetrics.sheetTop);
            updateLayout(currentAttachLayout, false, 0);
            computeSheetMetrics();
            containerView.requestLayout();
        }
        if (delegate == null && !headerSearch) return;
        final boolean articleInput = articleControlsButtons();
        if (!enterCommentEventSent || headerSearch || articleInput && (!editText.hasFocus() || !editText.hasWindowFocus() || !isFocusable())) {
            final boolean composerKeyboard = !enterCommentEventSent && delegate != null && delegate.needEnterComment();
            enterCommentEventSent = true;
            final int generation = ++attachmentFocusGeneration;
            AndroidUtilities.runOnUIThread(() -> focusWhenShown(editText, showKeyboard, headerSearch, generation, 30),
                    composerKeyboard && !headerSearch && !articleInput ? 200 : 0);
        }
    }

    /** The dialog's window gains focus asynchronously after FLAG_NOT_FOCUSABLE is removed. */
    private void focusWhenShown(EditTextBoldCursor editText, boolean showKeyboard, boolean headerSearch,
                                int generation, int attempts) {
        if (isDismissed() || generation != attachmentFocusGeneration
                || headerSearch && !isAttachmentHeaderSearch(editText)) return;
        if (editText.isFocusable() && editText.isShown()) {
            setFocusable(true);
            editText.requestFocus();
            if (editText.hasFocus() && (!showKeyboard
                    || editText.hasWindowFocus() && editText.getWindowToken() != null)) {
                if (showKeyboard) showSoftInput(editText);
                return;
            }
        }
        if (attempts > 0) {
            AndroidUtilities.runOnUIThread(() -> focusWhenShown(editText, showKeyboard, headerSearch,
                    generation, attempts - 1), 32);
        } else {
            enterCommentEventSent = false;
        }
    }

    private void applyAttachButtonColors(View view) {
        if (view instanceof AttachButton) {
            AttachButton button = (AttachButton) view;
            //button.textView.setTextColor(ColorUtils.blendARGB(getThemedColor(Theme.key_dialogTextGray2), getThemedColor(button.textKey), button.animatorChecked.getFloatValue()));
        } else if (view instanceof AttachBotButton) {
            AttachBotButton button = (AttachBotButton) view;
            //button.nameTextView.setTextColor(ColorUtils.blendARGB(getThemedColor(Theme.key_dialogTextGray2), button.textColor, button.animatorChecked.getFloatValue()));
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> descriptions = new ArrayList<>();
        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null) {
                ArrayList<ThemeDescription> arrayList = layouts[a].getThemeDescriptions();
                if (arrayList != null) {
                    descriptions.addAll(arrayList);
                }
            }
        }
        descriptions.add(new ThemeDescription(container, 0, null, null, null, null, Theme.key_dialogBackgroundGray));
        return descriptions;
    }

    private int lastOptionsItemColor, lastItemsIconColor;
    private boolean itemsIconColorApplied;

    @Override
    public void onThemeColorsChanged() {
        super.onThemeColorsChanged();
        try {
            checkColors();
            updateFadeColors();
            final int optionsColor = getThemedColor(Theme.key_dialogTextBlack);
            if (optionsItem != null && optionsColor != lastOptionsItemColor) {
                lastOptionsItemColor = optionsColor;
                optionsItem.setIconColor(optionsColor);
            }
    
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /**
     * A layout that was detached (another attach tab shown) while the theme changed missed those updates: the theme walk only
     * reaches views attached to a window. Recolor it once when it is attached again (nothing to do if no theme pass happened).
     */
    private void refreshDetachedLayoutColors(AttachAlertLayout layout) {
        if (layout == null) {
            return;
        }
        final int generation = ThemeBind.generation();
        final Object tag = layout.getTag(R.id.theme_generation);
        if (tag instanceof Integer && (Integer) tag == generation) {
            return;
        }
        layout.setTag(R.id.theme_generation, generation);
        try {
            ThemeBind.updateTree(layout, true);
            layout.checkColors();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public void checkColors() {
        if (buttonsRecyclerView == null) {
            return;
        }
        int count = buttonsRecyclerView.getChildCount();
        for (int a = 0; a < count; a++) {
            applyAttachButtonColors(buttonsRecyclerView.getChildAt(a));
        }
        ThemeBind.textColor(selectedTextView, forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack, resourcesProvider);

        final int itemsIconColor = forceDarkTheme ? getThemedColor(Theme.key_voipgroup_actionBarItems) : getThemedColor(Theme.key_dialogTextBlack);
        final boolean itemsIconColorChanged = !itemsIconColorApplied || itemsIconColor != lastItemsIconColor;
        itemsIconColorApplied = true;
        lastItemsIconColor = itemsIconColor;
        if (itemsIconColorChanged) {
            selectedMenuItem.setIconColor(itemsIconColor);
        }
        Theme.setDrawableColor(selectedMenuItem.getBackground(), forceDarkTheme ? getThemedColor(Theme.key_voipgroup_actionBarItemsSelector) : getThemedColor(Theme.key_dialogButtonSelector));
        selectedMenuItem.setPopupItemsColor(getThemedColor(Theme.key_actionBarDefaultSubmenuItem), false);
        selectedMenuItem.setPopupItemsColor(getThemedColor(Theme.key_actionBarDefaultSubmenuItem), true);
        selectedMenuItem.redrawPopup(getThemedColor(Theme.key_actionBarDefaultSubmenuBackground));

        if (motionItem != null && itemsIconColorChanged) {
            motionItem.setIconColor(itemsIconColor);
        }

        if (searchItem != null) {
            if (itemsIconColorChanged) {
                searchItem.setIconColor(itemsIconColor);
            }
            Theme.setDrawableColor(searchItem.getBackground(), forceDarkTheme ? getThemedColor(Theme.key_voipgroup_actionBarItemsSelector) : getThemedColor(Theme.key_dialogButtonSelector));
        }

        commentTextView.updateColors();

        // actionBarShadow.setBackgroundColor(getThemedColor(Theme.key_dialogShadowLine));

        ThemeBind.listGlowColor(buttonsRecyclerView, Theme.key_dialogScrollGlow, resourcesProvider);

        // captionContainer.setBackgroundColor(getThemedColor(forceDarkTheme ? Theme.key_voipgroup_listViewBackground : Theme.key_dialogBackground));
        // topCommentContainer.setBackgroundColor(getThemedColor(Theme.key_dialogBackground));

        // actionBar.setBackgroundColor(forceDarkTheme ? getThemedColor(Theme.key_voipgroup_actionBar) : getThemedColor(Theme.key_dialogBackground));
        ThemeBind.actionBarItemsColor(actionBar, forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack, resourcesProvider, false);
        ThemeBind.actionBarItemsBackgroundColor(actionBar, forceDarkTheme ? Theme.key_voipgroup_actionBarItemsSelector : Theme.key_dialogButtonSelector, resourcesProvider, false);
        ThemeBind.actionBarTitleColor(actionBar, forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack, resourcesProvider);
        updateSimpleHeaderColors();

        final int color = getShadowDrawableColor();
        Theme.setDrawableColor(shadowDrawable, color);
        sheetBackgroundColor = color;
        checkColorSourceColor(color);

        containerView.invalidate();

        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null) {
                layouts[a].checkColors();
            }
        }

        applyNavigationBar();
    }

    @Override
    protected boolean onCustomMeasure(View view, int width, int height) {
        if (photoLayout.onCustomMeasure(view, width, height)) {
            return true;
        }
        return false;
    }

    @Override
    protected boolean onCustomLayout(View view, int left, int top, int right, int bottom) {
        if (photoLayout.onCustomLayout(view, left, top, right, bottom)) {
            return true;
        }
        return false;
    }

    public void onPause() {
        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null) {
                layouts[a].onPause();
            }
        }
        paused = true;
    }

    public void onResume() {
        paused = false;
        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null) {
                layouts[a].onResume();
            }
        }
        if (isShowing()) {
            delegate.needEnterComment();
        }
        if (buttonsAdapter != null) {
            buttonsAdapter.notifyDataSetChanged();
        }
    }

    public void onActivityResultFragment(int requestCode, Intent data, String currentPicturePath) {
        photoLayout.onActivityResultFragment(requestCode, data, currentPicturePath);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.onRequestPermissionResultReceived && articlePicker && args.length >= 3) {
            if ((Integer) args[0] == REQUEST_ARTICLE_AUDIO_PERMISSION && articleAudioPermissionRequested) {
                articleAudioPermissionRequested = false;
                final int[] results = (int[]) args[2];
                if (results != null && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!destroyed && isShowing() && !isDismissed()) openArticleAudioWithPermission();
                    });
                }
            }
            return;
        }
        if (id == NotificationCenter.reloadInlineHints || id == NotificationCenter.attachMenuBotsDidLoad || id == NotificationCenter.quickRepliesUpdated) {
            if (buttonsAdapter != null) {
                buttonsAdapter.notifyDataSetChanged();
            }
        } else if (id == NotificationCenter.currentUserPremiumStatusChanged) {
            currentLimit = MessagesController.getInstance(UserConfig.selectedAccount).getCaptionMaxLengthLimit();
        }
    }

    public AttachSheetMetrics getSheetMetrics() {
        return sheetMetrics;
    }

    /** The current layout's item top of the last updateLayout, for the pin rule. */
    private int pinTestItemTop = Integer.MAX_VALUE;
    /** The sheet's header offset the pin was last decided with. */
    private int pinTestHeaderOffset = Integer.MIN_VALUE;

    private final ViewTreeObserver.OnPreDrawListener sheetMetricsPreDraw = () -> {
        if (oriGramAttachmentMinimized) {
            positionOriGramMinimizedChip();
            return true;
        }
        ensureOriGramGalleryHeader();
        computeSheetMetrics();
        if (currentAttachLayout != null) {
            if (sheetMetrics.headerOffset != pinTestHeaderOffset) {
                // the band or the caption above changed the edge's distance to the list: pinned by the same rule
                updatePinned();
            }
            // the bar re-shows its back button when it re-applies its own state (done button, search): placed again
            // before every frame
            applyHeaderPlacement(sheetMetrics);
        }
        updateSheetBackgroundHole();
        updateUnifiedStatusBar();
        if (photoLayout != null && currentAttachLayout == photoLayout) {
            photoLayout.updateSheetFastScroll(sheetMetrics);
            photoLayout.updateCameraPreviewVisibility();
        }
        return true;
    };

    private void ensureOriGramGalleryHeader() {
        // A gallery data/layout update can leave the header owner or band
        // in a transitional state without a tab switch or another scroll.
        // Repair the gallery's spec before calculating its edge.
        if (isFullscreenGalleryOwner() && header != null && simpleActionBar != null
                && (appliedSpecOwner != photoLayout || !header.isAvailable()
                || !header.isSimple() || halfShown < 1f
                || simpleActionBar.getVisibility() != View.VISIBLE)) {
            applyHeaderSpec(false);
            header.setAvailable(true);
            header.setSimple(true);
            setHalfShown(true, false);
            header.setHalfShown(1f);
            header.refresh();
        }
    }

    /** Draws the sheet's background, handle and the layouts' clip from {@link #sheetMetrics}. */
    private AttachSheetChrome sheetChrome;

    /**
     * The sheet's geometry of this frame, from its inputs (each written by its one owner) into {@link #sheetMetrics};
     * it only reads them. Runs before every frame the sheet draws, and before a touch reads the geometry. What follows
     * the geometry is updated once per change (see applySheetMetrics).
     */
    void computeSheetMetrics() {
        if (containerView == null || currentAttachLayout == null) {
            return;
        }
        if (applyingMetrics) {
            // what follows the geometry asked for it again: it is the one being applied
            return;
        }
        final AttachSheetMetrics m = sheetMetrics;
        m.begin();
        m.headerRowHeight = readHeaderRowHeight();
        // the window's width: a new frame of the geometry, as its height
        m.put(container.getWidth());
        m.windowHeight = container.getHeight();
        m.containerWidth = containerView.getWidth();
        m.containerHeight = containerView.getHeight();
        m.insetTop = inBubbleMode ? 0 : getSafeInsetTop();
        m.insetBottom = getSafeInsetBottom();
        m.columnLeft = backgroundPaddingLeft;
        m.columnRight = containerView.getWidth() - backgroundPaddingLeft;
        m.headerOffset = getSheetHeaderOffset();
        if (isFullscreenGalleryOwner() && photoLayout.isOriGramGalleryOpening()) {
            // The retained RecyclerView may still contain rows from the last
            // session. Until its new layout commits, use its opening anchor.
            m.itemTop[0] = photoLayout.getOriGramNativeOpeningItemTop()
                    + getMediaSheetReserve(photoLayout) - dp(11);
        }
        if (manualMediaTop >= 0f && usesUnifiedMediaSheet(currentAttachLayout) && m.containerHeight > 0) {
            manualMediaTop = clampDraggedAttachmentTop(manualMediaTop, m, false);
            final float naturalTop = Math.max(m.insetTop, m.insetTop + m.itemTop[0] - m.headerOffset - dp(12));
            if (currentAttachLayout == photoLayout) {
                if (manualGalleryAnchorTop < 0f) manualGalleryAnchorTop = naturalTop;
                mediaSheetOffset = manualMediaTop - manualGalleryAnchorTop;
            } else {
                mediaSheetOffset = manualMediaTop - naturalTop;
            }
        } else if (manualMediaTop < 0f && usesUnifiedMediaSheet(currentAttachLayout) && nextAttachLayout == null) {
            // The automatic list is the geometry owner; a stale translation
            // from a previous manual resize must never survive the handoff.
            mediaSheetOffset = 0f;
            manualGalleryAnchorTop = -1f;
        }
        m.put(mediaSheetOffset);
        m.put(manualLocationTop);
        m.put(locationSearchTop);
        m.put(locationSearchReturnTop);
        if (sharedSearchOwner != null && (sharedSearchOwner != currentAttachLayout || nextAttachLayout != null)) {
            clearSharedSearchHeight();
        }
        if (sharedSearchRestoringOwner != null && (sharedSearchRestoringOwner != currentAttachLayout || nextAttachLayout != null
                || !isKeyboardUp() && !isKeyboardAnimating() && isKeyboardIdle())) {
            sharedSearchRestoringOwner = null;
            containerView.requestLayout();
        }
        for (int i = 0; i < 2; i++) {
            m.restTop[i] = m.insetTop + m.itemTop[i] - m.headerOffset;
            final AttachAlertLayout layout = i == 0 ? currentAttachLayout : nextAttachLayout;
            if (usesUnifiedMediaSheet(layout)) {
                m.restTop[i] = i == 1 && layout == photoLayout && photoLayout.isOriGramGalleryReturning()
                        ? getGalleryTabReturnTop(m) : manualMediaTop >= 0f
                        ? manualMediaTop : Math.max(m.insetTop, m.restTop[i] - dp(12));
            } else if (isSharedListAttachment(layout)) {
                // Shared list attachments have a real header-sized spacer. Do not count the old
                // Telegram half-band again on top of the shared header.
                final boolean manualContacts = ((SharedListHeight) layout).hasManualHeight();
                final float maximumTop = manualContacts
                        ? Math.max(m.insetTop, m.containerHeight - dp(8))
                        : getSharedListMinimumTop(m.containerHeight, m.insetTop, m.insetBottom, m.headerRowHeight);
                m.restTop[i] = Math.max(m.insetTop, Math.min(maximumTop,
                        m.insetTop + m.itemTop[i] - dp(11)));
            }
        }
        m.sliding = nextAttachLayout != null && (currentAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview || nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview);
        m.slide = m.sliding ? translationProgress : 0;
        m.pin = header != null ? header.getAlpha() : 0;
        m.put(halfShown);
        final float base;
        if (m.switching) {
            base = AttachSheetMetrics.lerp(m.switchFromTop, m.restTop[1], m.switchFade) + dp(SWITCH_DIP_DP) * m.switchDip;
        } else if (m.sliding) {
            base = AttachSheetMetrics.lerp(m.restTop[0], m.restTop[1], m.slide);
        } else {
            base = m.restTop[0];
        }
        // pinned, the body's edge is at the container's top
        m.sheetTop = AttachSheetMetrics.lerp(Math.max(base, 0), 0, m.pin) - m.openOvershoot;
        m.round = 1f - m.pin;
        final boolean mediaCurrent = usesUnifiedMediaSheet(currentAttachLayout);
        final boolean mediaNext = usesUnifiedMediaSheet(nextAttachLayout);
        if (mediaCurrent && (!m.switching && !m.sliding || mediaNext)) {
            // The native pin still controls albums, selection and fast scrolling, not the sheet's edge.
            final float minTop = m.insetTop;
            m.sheetTop = Math.max(minTop, base - m.openOvershoot);
            if (isFullscreenGalleryOwner() && manualMediaTop < 0f && !closingBelowAttachmentMinimum) {
                // The automatic list cannot pass the compact stop. A stale row
                // anchor must not clip the grid or imitate a dismiss gesture.
                m.sheetTop = Math.min(m.sheetTop, getGalleryMinimumTop(m.containerHeight,
                        m.insetTop, m.insetBottom, m.headerRowHeight));
            }
            m.round = 1f;
        } else if (mediaCurrent || mediaNext) {
            final float progress = m.switching ? m.switchFade : m.sliding ? m.slide : 0f;
            final float weight = AttachSheetMetrics.lerp(mediaCurrent ? 1f : 0f, mediaNext ? 1f : 0f, progress);
            m.sheetTop = Math.max(m.sheetTop, m.insetTop * weight);
            m.round = Math.max(m.round, weight);
        }
        if (isSharedListAttachment(currentAttachLayout) && !m.switching && !m.sliding) {
            // Like the gallery, the actual edge owns the pin, not a second
            // independently animated legacy ActionBar.
            m.sheetTop = Math.max(m.insetTop, base - m.openOvershoot);
            if (sharedSearchOwner == currentAttachLayout) {
                final float obstruction = Math.max(m.insetBottom, getLastKeyboardObstruction());
                final float keyboardTop = m.containerHeight - obstruction - m.headerRowHeight - dp(11);
                final float lifted = Math.max(m.insetTop, Math.min(sharedSearchHighestTop, keyboardTop));
                // As with location search, hiding the IME does not lower the results.
                sharedSearchHighestTop = lifted;
                // Search lists have their own compact padding; do not use a stale native row anchor.
                final float shift = Math.max(0f, lifted - m.insetTop);
                if (Math.round(sharedSearchShift) != Math.round(shift)) containerView.requestLayout();
                sharedSearchShift = shift;
                m.sheetTop = lifted;
            }
            m.round = 1f;
            final float full = smoothGalleryProgress(1f - Math.max(0f, m.sheetTop - m.insetTop)
                    / dp(ATTACHMENT_FULLSCREEN_TRANSITION_DP));
            if (header != null && appliedSpecOwner == currentAttachLayout) {
                syncGalleryPin(full);
                m.pin = header.getAlpha();
            }
        }
        m.put(sharedSearchShift);
        // The location picker remains a rounded sheet even at its upper stop.
        if (currentAttachLayout == locationLayout && locationLayout != null && !m.switching && !m.sliding) {
            // The first row drives the sheet in both directions, without full-screen pinning.
            final float minTop = m.insetTop;
            final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) locationLayout.getLayoutParams();
            final int itemMin = locationLayout.getButtonsHideOffset() + (lp == null ? 0 : lp.topMargin) - dp(11);
            final float naturalLocationTop = minTop + Math.max(0, m.itemTop[0] - itemMin);
            m.sheetTop = manualLocationTop >= 0f ? clampDraggedAttachmentTop(manualLocationTop, m, true) : naturalLocationTop;
            if (locationSearchTop >= 0f) {
                // The header's bottom may not sit under the IME. Lift only
                // as far as necessary, in sync with its animated obstruction.
                final float obstruction = Math.max(m.insetBottom, getLastKeyboardObstruction());
                final float keyboardTop = m.containerHeight - obstruction - m.headerRowHeight - dp(11);
                final float lifted = clampManualTop(Math.min(locationSearchTop, keyboardTop), m, true);
                if (locationSearchActive) {
                    if (locationSearchManualResize) {
                        // A deliberate resize owns the height; the opening height
                        // is only a return target, never a ceiling for this gesture.
                        m.sheetTop = Math.max(m.insetTop, Math.min(manualLocationTop,
                                getLocationSearchResizeMaxTop(m)));
                        locationSearchHighestTop = m.sheetTop;
                    } else {
                        locationSearchHighestTop = Math.min(locationSearchHighestTop, lifted);
                        // Hiding the IME alone must not lower the results.
                        m.sheetTop = locationSearchHighestTop;
                    }
                } else {
                    m.sheetTop = locationSearchReturnTop >= 0f ? Math.min(lifted, locationSearchReturnTop) : lifted;
                    if (locationSearchReturnAnimator == null && !isKeyboardUp() && !isKeyboardAnimating()
                            && obstruction <= m.insetBottom + 1f) {
                        manualLocationTop = clampManualTop(locationSearchTop, m, true);
                        m.sheetTop = manualLocationTop;
                        locationSearchTop = locationSearchHighestTop = -1f;
                    }
                }
            }
            m.round = 1f;
        }
        recordNativeGalleryRawTop(m);
        oriGramCaptionGalleryLift = 0f;
        if (isFullscreenGalleryOwner() && !oriGramAttachmentMinimized && !oriGramChatKeyboardMode
                && !oriGramGalleryMinimizing && !oriGramGalleryExpanding && keyboardMetrics.bottomPanelShift > 0) {
            oriGramCaptionGalleryLift = Math.min(Math.max(0f, m.sheetTop - m.insetTop), keyboardMetrics.bottomPanelShift);
            m.sheetTop -= oriGramCaptionGalleryLift;
        }
        m.put(oriGramCaptionGalleryLift);
        oriGramRestClipBottom = computeOriGramRestClipBottom(m);
        m.put(oriGramRestClipBottom);
        // Typing is a temporary visual override. Do not write manualMediaTop,
        // manualLocationTop or the RecyclerView anchor: closing IME restores
        // exactly the same automatic/manual sizing mode and selection.
        if (oriGramChatKeyboardProgress > 0f && nextAttachLayout == null
                && (currentAttachLayout == photoLayout || currentAttachLayout == locationLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout || (currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet()) || (currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet()))) {
            m.sheetTop = AndroidUtilities.lerp(m.sheetTop, oriGramChatKeyboardDockTop, oriGramChatKeyboardProgress);
        }
        m.put(oriGramChatKeyboardProgress);
        if (hasFullscreenChromeMorph()) {
            updateFullscreenTabs(attachmentFullscreenChromeProgress(m));
        }
        if (hasSharedAttachmentHandle()) {
            // Square the corners as the header meets the status bar; restore them on the way down.
            final float rounded = hasFullscreenChromeMorph() ? 1f - attachmentFullscreenChromeProgress(m)
                    : Math.max(0f, Math.min(1f, (m.sheetTop - m.insetTop) / dp(ATTACHMENT_FULLSCREEN_TRANSITION_DP)));
            m.round = Math.min(m.round, rounded);
        }
        m.backgroundColor = (usesUnifiedMediaSheet(currentAttachLayout)
                || isSharedListAttachment(currentAttachLayout)) && !inBubbleMode
                ? sheetBackgroundColor | 0xff000000 : sheetBackgroundColor;
        m.backgroundOpaque = Color.alpha(m.backgroundColor) == 255 && !inBubbleMode;
        if (isFullscreenGalleryOwner() && manualMediaTop < 0f && appliedSpecOwner == photoLayout) {
            syncGalleryPin(galleryFullscreenProgress(m));
            m.pin = header.getAlpha();
        }
        updateCompactBottomPanels(m);
        m.put(compactBottomPanelOffset);
        computeSheetPanels(m);
        if (m.commit(currentAttachLayout, nextAttachLayout)) {
            applyingMetrics = true;
            try {
                applySheetMetrics();
            } finally {
                applyingMetrics = false;
            }
        }
    }

    private float attachmentBottomFadeWeight(AttachAlertLayout layout) {
        return layout.disableBottomFade() || (isOriGramChatAttachment() && usesUnifiedMediaSheet(layout)) ? 0f : 1f;
    }

    /** The panels' glass as they are now (translation and alpha applied) and the fades sized from them. */
    private void computeSheetPanels(AttachSheetMetrics m) {
        final int glass = dp(7);
        m.topPanel.setEmpty();
        m.topPanelAlpha = 0;
        if (topCommentContainer != null && topCommentContainer.getVisibility() == View.VISIBLE && topCommentContainer.getAlpha() > 0) {
            final float y = topCommentContainer.getTop() + getTopCommentTranslation(m);
            m.topPanel.set(topCommentContainer.getX() + glass, y + glass, topCommentContainer.getX() + topCommentContainer.getWidth() - glass, y + topCommentContainer.getHeight() - glass);
            m.topPanelAlpha = topCommentContainer.getAlpha();
        }
        m.bottomPanel.setEmpty();
        m.bottomPanelAlpha = 0;
        if (frameLayout2 != null && captionContainer != null && captionContainer.getAlpha() > 0) {
            // the caption below fades out when it goes above: its fade with it
            addBottomPanel(m, frameLayout2, frameLayout2.getY(), captionContainer.getTop() + (int) captionEditTextTopOffset + glass, 0, frameLayout2.getAlpha() * captionContainer.getAlpha());
        }
        if (writeButtonContainer != null) {
            // the send button belongs to the caption: at the bottom with the caption below, at its place there while it
            // travels to the caption above (weighted out as it goes), never a bottom panel next to the caption above
            final float above = getSendButtonAboveFactor();
            if (above < 1f) {
                addBottomPanel(m, writeButtonContainer, writeButtonContainer.getTop(), 0, 0, writeButtonContainer.getAlpha() * (1f - above));
            }
        }
        if (botMainButtonTextView != null) {
            addBottomPanel(m, botMainButtonTextView, 0, 0);
        }
        // Floating attachment tabs already have their own glass background.
        // On every shared sheet, only actual content controls may request a fade.
        final float contentControlsFadeTop = m.bottomPanel.isEmpty() ? m.containerHeight : m.bottomPanel.top - dp(9);
        final float contentControlsFadeAlpha = m.bottomPanelAlpha;
        if (buttonsRecyclerViewWrapper != null) {
            addBottomPanel(m, buttonsRecyclerViewWrapper, glass, glass);
        }
        // the keyboard's room: what moves with it changes the frame
        m.put((int) getLastKeyboardObstruction());
        m.headerRowTop = Math.max(m.insetTop, m.sheetTop - dp(1));

        // the top fade is the header's: its owner's (the same rule as applyHeaderSpec); the bottom one cross-fades with
        // the layouts
        final AttachAlertLayout headerOwner = nextAttachLayout != null && header != null && header.getAlpha() == 0 ? nextAttachLayout : currentAttachLayout;
        if (headerOwner == locationLayout || isSharedListAttachment(headerOwner) || usesUnifiedMediaSheet(headerOwner)) {
            final float full = headerOwner == currentAttachLayout && hasFullscreenChromeMorph()
                    ? attachmentFullscreenChromeProgress(m)
                    : headerOwner == locationLayout && usesSharedAttachmentSheet()
                    ? attachmentEdgeFullscreenProgress(m)
                    : headerOwner == photoLayout ? galleryFullscreenProgress(m) : isSharedListAttachment(headerOwner) ? m.pin : 0f;
            m.headerRowTop += dp(12) * (1f - full);
        }
        // The chat gallery and its preview use independently backed caption/send
        // capsules. Do not shade the grid behind them, including restored drafts.
        float bottomWeight = attachmentBottomFadeWeight(currentAttachLayout);
        if (nextAttachLayout != null) {
            final float t = m.switching ? m.switchFade : m.sliding ? m.slide : 1f;
            bottomWeight = AttachSheetMetrics.lerp(bottomWeight, attachmentBottomFadeWeight(nextAttachLayout), t);
        }
        final boolean sharedListGlass = isSharedListAttachment(headerOwner) && usesSharedAttachmentSheet();
        final float noPanelBottom = usesUnifiedMediaSheet(headerOwner) || sharedListGlass
                ? m.headerRowTop + getHeaderRowHeight() + dp(6)
                : m.insetTop + getHeaderRowHeight() + dp(6);
        m.topFadeBottom = m.topPanel.isEmpty() ? noPanelBottom :
                AttachSheetMetrics.lerp(noPanelBottom, m.topPanel.bottom + dp(5.33f), m.topPanelAlpha);
        if (usesUnifiedMediaSheet(headerOwner) || sharedListGlass) {
            m.topFadeBottom = Math.max(noPanelBottom, m.topFadeBottom);
        }
        if (headerOwner == photoLayout && isFullscreenGalleryOwner()) {
            m.topFadeAlpha = photoLayout.cameraOpened ? 0f : attachmentFullscreenChromeProgress(m);
        } else if (sharedListGlass && headerOwner instanceof ChatAttachAlertRichLayout) {
            // The article editor uses individually backed controls, not a full-width header fade.
            m.topFadeAlpha = 0f;
        } else if (sharedListGlass) {
            m.topFadeAlpha = hasFullscreenChromeMorph() ? attachmentFullscreenChromeProgress(m)
                    : attachmentEdgeFullscreenProgress(m);
        } else {
            m.topFadeAlpha = headerOwner.disableTopFade() || usesUnifiedMediaSheet(headerOwner)
                    || headerOwner == locationLayout ? 0 : getSimpleHeaderShown();
        }
        final boolean sharedSheet = usesSharedAttachmentSheet();
        m.bottomFadeTop = sharedSheet ? contentControlsFadeTop
                : m.bottomPanel.isEmpty() ? m.containerHeight : m.bottomPanel.top - dp(9);
        m.bottomFadeAlpha = (sharedSheet ? contentControlsFadeAlpha : m.bottomPanelAlpha) * bottomWeight;
        if (isOriGramCompactAttachment(m)) {
            final float bodyTop = m.headerRowTop + m.headerRowHeight;
            if (bodyTop >= m.containerHeight - m.insetBottom) {
                m.bottomPanel.setEmpty();
                m.bottomPanelAlpha = 0f;
                m.bottomFadeAlpha = 0f;
            } else {
                m.bottomFadeTop = Math.max(bodyTop, m.bottomFadeTop);
            }
        }
    }

    /**
     * A shown bottom panel's glass, {@code top}/{@code bottom} inside its bounds, joins the union. Which panels are at the
     * bottom is decided by state (see computeSheetPanels), never by where they are: the keyboard can lift them high.
     */
    private static void addBottomPanel(AttachSheetMetrics m, View view, int top, int bottom) {
        addBottomPanel(m, view, view.getY(), top, bottom, view.getAlpha());
    }

    private static void addBottomPanel(AttachSheetMetrics m, View view, float y, int top, int bottom, float alpha) {
        if (view.getVisibility() != View.VISIBLE || alpha <= 0) {
            return;
        }
        final float t = y + top, b = Math.min(m.containerHeight, y + view.getHeight() - bottom);
        if (t >= b) return;
        if (m.bottomPanel.isEmpty()) {
            m.bottomPanel.set(view.getX(), t, view.getX() + view.getWidth(), b);
        } else {
            m.bottomPanel.union(view.getX(), t, view.getX() + view.getWidth(), b);
        }
        m.bottomPanelAlpha = Math.max(m.bottomPanelAlpha, alpha);
    }

    /** 0..1: how far the send button has gone to the caption above (as checkUi_writeButtonContainerY places it). */
    private float getSendButtonAboveFactor() {
        if (topCommentContainer == null || topCommentContainer.getVisibility() != View.VISIBLE || topCommentContainer.getAlpha() == 0) {
            return 0f;
        }
        return animatorCaptionAbove.getFloatValue();
    }

    /** The fades' bounds and alphas from the metrics, in the fade host's coordinates. */
    private void applySheetFades(AttachSheetMetrics m) {
        if (fadeHost == null || topFadeDrawable == null) {
            return;
        }
        final int dx = fadeHost.getLeft(), dy = fadeHost.getTop();
        final float topFadeStart = attachmentVisualTop(m);
        fadeBounds.set(m.columnLeft, (int) Math.max(topFadeStart, 0), m.columnRight, (int) Math.ceil(m.topFadeBottom));
        fadeBounds.offset(-dx, -dy);
        topFadeDrawable.setBounds(fadeBounds);
        topFadeDrawable.setAlpha((int) (255 * m.topFadeAlpha));
        fadeBounds.set(m.columnLeft, (int) Math.floor(m.bottomFadeTop), m.columnRight, m.containerHeight);
        fadeBounds.offset(-dx, -dy);
        bottomFadeDrawable.setBounds(fadeBounds);
        // A map is a continuous backdrop under its cards and attachment tabs.
        final boolean locationBackdrop = currentAttachLayout == locationLayout && locationLayout != null;
        bottomFadeDrawable.setAlpha(locationBackdrop ? 0 : (int) (255 * m.bottomFadeAlpha));
        fadeHost.invalidate();

    }

    /** applySheetMetrics runs: a computation it causes (a layout reading the geometry) returns at once. */
    private boolean applyingMetrics;

    /** What follows the sheet's geometry, once per change of it; never writes an input of it. */
    private void applySheetMetrics() {
        final AttachSheetMetrics m = sheetMetrics;
        if (simpleActionBar != null) {
            simpleActionBar.setRowHeight(m.headerRowHeight);
        }
        applySheetFades(m);
        applyHeaderPlacement(m);
        if (topCommentContainer != null && topCommentContainer.getVisibility() == View.VISIBLE) {
            updateSelectedPosition();
        }
        if (m.switching && nextAttachLayout != null) {
            // both layouts ride the one edge: the current one from where it started, the next one from its own rest
            setLayoutTranslationY(currentAttachLayout, m.sheetTop - m.switchFromEdge
                    + (usesUnifiedMediaSheet(currentAttachLayout) ? mediaSheetOffset : 0));
            if (nextAttachLayout == photoLayout && photoLayout.isOriGramGalleryReturning()) {
                setLayoutTranslationY(nextAttachLayout, m.sheetTop - getGalleryTabReturnAnchor(m));
            } else {
                setLayoutTranslationY(nextAttachLayout, m.sheetTop - m.restTop[1]
                        + (usesUnifiedMediaSheet(nextAttachLayout) ? mediaSheetOffset : 0));
            }
        } else if (currentSheetAnimationType != 1 && openOvershootSettle == null) {
            if (usesUnifiedMediaSheet(currentAttachLayout)) {
                setLayoutTranslationY(currentAttachLayout, mediaSheetOffset
                        + (currentAttachLayout == photoLayout ? -oriGramCaptionGalleryLift : 0f));
            }
            if (usesUnifiedMediaSheet(nextAttachLayout)) {
                final float natural = Math.max(m.insetTop, m.insetTop + m.itemTop[1] - m.headerOffset - dp(12));
                final float anchor = nextAttachLayout == photoLayout && manualGalleryAnchorTop >= 0f ? manualGalleryAnchorTop : natural;
                setLayoutTranslationY(nextAttachLayout, manualMediaTop >= 0f ? manualMediaTop - anchor : 0f);
            }
        }
        if (sharedSearchOwner == currentAttachLayout && nextAttachLayout == null) {
            setLayoutTranslationY(currentAttachLayout, sharedSearchShift);
        }
        updateGalleryFullscreenBottomPadding(m);
        // The scroll thumb uses the translated grid's coordinates, not the sheet's absolute top.
        if (photoLayout != null && (currentAttachLayout == photoLayout || nextAttachLayout == photoLayout)) {
            photoLayout.updateSheetFastScroll(m);
        }
        for (int a = 0; a < 2; a++) {
            final AttachAlertLayout layout = a == 0 ? currentAttachLayout : nextAttachLayout;
            if (layout != null) {
                layout.onSheetMetricsChanged(m);
            }
        }
        containerView.invalidate();
    }

    private static void setLayoutTranslationY(AttachAlertLayout layout, float translationY) {
        if (layout.getTranslationY() != translationY) {
            layout.setTranslationY(translationY);
            layout.onContainerTranslationUpdated();
        }
    }

    /* Glass capture: the sheet composes what is under its glass as the screen draws it */

    private final Paint captureBackgroundPaint = new Paint();
    private final ArrayList<View> captureSignatureViews = new ArrayList<>();
    /** The color of the sheet's background drawable (see onCurrentLayoutAnimatorChanged). */
    private int sheetBackgroundColor;

    /**
     * What is under the sheet's glass at {@code position} (container coordinates): the layouts in the container's
     * order (what is above covers what is below), each with its real position, transform and alpha, over the sheet's
     * background as it is drawn for it. The header, panels, fades and other chrome are never in it.
     */
    private void captureSheetContent(Canvas canvas, RectF position) {
        if (containerView == null) {
            return;
        }
        final AttachSheetMetrics m = sheetMetrics;
        // the one background of the sheet, as drawn (see AttachSheetChrome.drawBehind)
        final float backdropTop = attachmentVisualTop(m);
        drawCaptureBackground(canvas, m.columnLeft, backdropTop, m.columnRight, Math.max(backdropTop, position.bottom), 1f);
        for (int i = 0, N = containerView.getChildCount(); i < N; i++) {
            final View child = containerView.getChildAt(i);
            if (!(child instanceof AttachAlertLayout)) {
                continue;
            }
            final AttachAlertLayout layout = (AttachAlertLayout) child;
            if (layout.getVisibility() != View.VISIBLE || layout.getAlpha() <= 0f) {
                continue;
            }
            if (layout == photoLayout && usesUnifiedMediaSheet(layout)) {
                canvas.save();
                clipFullscreenGallery(canvas, m);
                Blur3Utils.captureTransformed(canvas, position, layout, layout.contentCapture);
                canvas.restore();
            } else if (isSharedListAttachment(layout) && usesSharedAttachmentSheet()) {
                canvas.save();
                if (layout instanceof ChatAttachAlertRichLayout) {
                    sheetChrome.clipToBody(canvas, m, attachmentVisualTop(m));
                } else {
                    clipFullscreenSharedList(canvas, m);
                }
                Blur3Utils.captureTransformed(canvas, position, layout, layout.contentCapture);
                canvas.restore();
            } else if (m.switching) {
                // as drawChild: the layouts are clipped to the body while they are switched
                canvas.save();
                canvas.clipRect(m.columnLeft, m.sheetTop, m.columnRight, Math.max(m.sheetTop, position.bottom));
                Blur3Utils.captureTransformed(canvas, position, layout, layout.contentCapture);
                canvas.restore();
            } else {
                Blur3Utils.captureTransformed(canvas, position, layout, layout.contentCapture);
            }
        }
    }

    private void drawCaptureBackground(Canvas canvas, float left, float top, float right, float bottom, float alpha) {
        if (bottom <= top || right <= left || alpha <= 0f) {
            return;
        }
        captureBackgroundPaint.setColor(sheetBackgroundColor);
        captureBackgroundPaint.setAlpha((int) (Color.alpha(sheetBackgroundColor) * alpha));
        canvas.drawRect(left, top, right, bottom, captureBackgroundPaint);
    }

    /** What {@link #captureSheetContent} depends on besides the layouts' content: a change captures again in that frame. */
    private void writeCaptureSignature(GlassCaptureSignature out) {
        if (containerView == null) {
            return;
        }
        // the sheet's geometry (its edge, the switch) and the background's color
        out.add(sheetMetrics.generation);
        for (int i = 0, N = containerView.getChildCount(); i < N; i++) {
            final View child = containerView.getChildAt(i);
            if (!(child instanceof AttachAlertLayout)) {
                continue;
            }
            final AttachAlertLayout layout = (AttachAlertLayout) child;
            out.add(i);
            out.add(layout);
            if (layout.getVisibility() != View.VISIBLE || layout.getAlpha() <= 0f) {
                continue;
            }
            captureSignatureViews.clear();
            layout.collectCaptureViews(captureSignatureViews);
            for (int a = 0, M = captureSignatureViews.size(); a < M; a++) {
                out.add(captureSignatureViews.get(a));
            }
            captureSignatureViews.clear();
            layout.writeCaptureSignature(out);
        }
    }

    /**
     * The caption above follows the sheet's edge under the half state's band and docks under the header's buttons.
     * Under the band's title it is where it docks under the header (the band's row is the header's row, dp(1) above the
     * edge): pinning moves the row and the caption together.
     */
    private float getTopCommentTranslation(AttachSheetMetrics m) {
        // docked, its glass is the simple screens' first pill under the header: 7 dp under the buttons (BaseFragmentSimpleGlass.getPillGlassTop)
        final float docked = getTopCommentDocked();
        final float underBand = AndroidUtilities.lerp(getHalfBand() + dp(9), docked - dp(1), halfShown);
        return Math.max(docked, m.sheetTop - topCommentContainer.getTop() + underBand
                + (usesUnifiedMediaSheet(currentAttachLayout) ? dp(12) : 0));
    }

    /** The caption above's top under the header's row, from the row's top. */
    private float getTopCommentDocked() {
        final int rowHeight = getHeaderRowHeight();
        return rowHeight - (rowHeight - dp(46)) / 2f;
    }

    /**
     * Where the gallery's first row rests under the pinned header, from the layout's top: dp(7) under the header's row;
     * with the caption above, as far under the row as in the half state (the band's title, the caption above's height
     * and the content dp(11) under the band; the band's row starts dp(1) above the edge), so that pinning keeps them
     * in place to each other.
     */
    int getGalleryRestTop() {
        final int top = dp(7) + getHeaderRowHeight();
        if (!captionAbove || topCommentContainer == null || topCommentContainer.getVisibility() != View.VISIBLE || topCommentContainer.getAlpha() <= 0) {
            return top;
        }
        final int captionTop = getHalfBandHeight() + dp(1) + dp(11) + topCommentContainer.getMeasuredHeight();
        return (int) AndroidUtilities.lerp(top, captionTop, topCommentContainer.getAlpha());
    }

    /** What is placed under the header's band: the caption above, the send button next to it, the mentions. */
    private void updateSelectedPosition() {
        if (topCommentContainer == null) {
            return;
        }
        topCommentContainer.setTranslationY(getTopCommentTranslation(sheetMetrics));
        if (captionAbove) {
            updateCommentTextViewPosition();
        }
        checkUi_writeButtonContainerY();
    }

    private void updateSimpleHeaderColors() {
        if (simpleActionBar == null) {
            return;
        }
        final int textColor = getThemedColor(forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack);
        simpleActionBar.setTitleColor(textColor);
        simpleActionBar.setItemsColor(textColor, false);
        simpleActionBar.setItemsBackgroundColor(getThemedColor(forceDarkTheme ? Theme.key_voipgroup_actionBarItemsSelector : Theme.key_dialogButtonSelector), false);
        if (oriGramGalleryHeaderCount != null) oriGramGalleryHeaderCount.setTextColor(textColor);
        simpleActionBar.updateColors();
    }

    private void closeHeaderSearch() {
        if (actionBar.isSearchFieldVisible()) {
            actionBar.closeSearchField();
        }
        if (simpleActionBar != null && simpleActionBar.isSearchFieldVisible()) {
            simpleActionBar.closeSearchField();
        }
    }

    /** The wallet and the rich editor keep the old header; it is switched while hidden, between the layouts. */
    private void updateHeaderOwner(@Nullable AttachAlertLayout layout) {
        final boolean simple = layout == null || layout.usesSimpleHeader();
        if (header != null) {
            header.setSimple(simple);
        }
        if (simpleHeader != simple) {
            simpleHeader = simple;
            if (!simple && simpleActionBar != null) {
                simpleActionBar.closeMenuOverlay(false);
            }
            actionBar.invalidate();
        }
    }

    /** The header's state for the layouts: how much it is shown (whichever bar shows it). */
    public float getHeaderAlpha() {
        return header != null ? header.getAlpha() : 0f;
    }

    /** 0..1: the half state's band shows the owner's half title (see HeaderSpec.halfTitle); animatorHalfShown's value. */
    private float halfShown;
    /** The band grows and shrinks by time, as the other animations of the sheet. */
    private final BoolAnimator animatorHalfShown = new BoolAnimator(ANIMATOR_ID_HALF_SHOWN, this, CubicBezierInterpolator.DEFAULT, 180);
    private boolean halfShownSilent;
    /** The layout whose spec the header shows now. */
    private AttachAlertLayout appliedSpecOwner;
    private CharSequence appliedTitle;
    private Runnable appliedTitleClick;
    private int appliedTitleArrow;
    private int appliedBackIcon;

    /**
     * The header row's height, by the rule of the action bars (58 dp on a large screen, 48 dp in landscape, else 56 dp)
     * applied to the sheet's own window, not to the display: the one source of the row height for the sheet's geometry
     * (written into the metrics, see AttachSheetMetrics.headerRowHeight) and for the glass header (setRowHeight).
     * Before the first measure the window's configuration gives its size.
     */
    private int readHeaderRowHeight() {
        int w = getWindowWidth(), h = getWindowHeight();
        if (w <= 0 || h <= 0) {
            final android.content.res.Configuration c = getContext().getResources().getConfiguration();
            w = dp(c.screenWidthDp);
            h = dp(c.screenHeightDp);
        }
        return Math.min(w, h) >= dp(600) ? dp(58) : w > h ? dp(48) : dp(56);
    }

    /** The header row's height for the layouts' geometry (see readHeaderRowHeight); a function of the window alone. */
    public int getHeaderRowHeight() {
        return readHeaderRowHeight();
    }

    private final Paint unifiedStatusBarPaint = new Paint();
    private Boolean unifiedStatusBarLight;

    private boolean hasUnifiedStatusBar() {
        return currentAttachLayout != null && (currentAttachLayout == locationLayout
                || isSharedListAttachment(currentAttachLayout) || usesUnifiedMediaSheet(currentAttachLayout))
                && !inBubbleMode && (photoLayout == null || !photoLayout.cameraOpened);
    }

    private float unifiedStatusBarFactor(AttachSheetMetrics m) {
        if (!hasUnifiedStatusBar() || m.insetTop <= 0 || !m.backgroundOpaque) return 0f;
        if (hasFullscreenChromeMorph()) {
            final float top = attachmentVisualTop(m) + containerView.getY();
            return Math.max(0f, Math.min(1f, 1f - top / m.insetTop));
        }
        final float distance = Math.max(0, m.sheetTop + containerView.getY() - m.insetTop);
        return Math.max(0f, 1f - distance / dp(12));
    }

    private void updateUnifiedStatusBar() {
        if (!hasUnifiedStatusBar()) {
            if (unifiedStatusBarLight != null && baseFragment != null && (photoLayout == null || !photoLayout.cameraOpened)) {
                AndroidUtilities.setLightStatusBar(this, header != null && header.isPinned()
                        ? isLightStatusBar() : baseFragment.isLightStatusBar());
            }
            unifiedStatusBarLight = null;
            return;
        }
        final boolean light = unifiedStatusBarFactor(sheetMetrics) >= 0.5f
                ? ColorUtils.calculateLuminance(sheetMetrics.backgroundColor) > 0.7f
                : baseFragment != null && baseFragment.isLightStatusBar();
        if (unifiedStatusBarLight == null || unifiedStatusBarLight != light) {
            unifiedStatusBarLight = light;
            AndroidUtilities.setLightStatusBar(this, light);
        }
    }

    private final OriGramSheetMotion.TopRim oriGramTopRim = new OriGramSheetMotion.TopRim();
    private final Paint oriGramWaveHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path oriGramWaveHandlePath = new Path();
    private float oriGramHandleWaveFrom, oriGramHandleWaveTo;
    private float oriGramHandleAccentFrom, oriGramHandleAccentTo;
    private long oriGramHandleWaveStarted, oriGramHandleAccentStarted;

    private void drawOriGramAttachmentHandle(Canvas canvas, float alpha) {
        final AttachSheetMetrics m = sheetMetrics;
        final long now = android.os.SystemClock.uptimeMillis();
        final boolean gallery = isFullscreenGalleryOwner() && !oriGramChatKeyboardMode;
        final boolean location = usesSharedAttachmentSheet() && currentAttachLayout == locationLayout
                && locationLayout != null && nextAttachLayout == null && !oriGramChatKeyboardMode;
        final boolean contacts = isSharedListAttachment(currentAttachLayout) && nextAttachLayout == null && !oriGramChatKeyboardMode;
        final boolean galleryOpening = gallery && (!openTransitionFinished || photoLayout.isOriGramGalleryOpening());
        final boolean beyondMinimum = (gallery && !galleryOpening
                && (manualMediaTop >= 0f || closingBelowAttachmentMinimum) || location || contacts)
                && isAttachmentPastCollapseThreshold(m, location);
        final int normalHandle = getThemedColor(Theme.key_sheet_scrollUp);
        if (OriGramSheetMotion.drawPredictiveHandle(canvas, oriGramWaveHandlePaint, containerView,
                (m.columnLeft + m.columnRight) / 2f, attachmentVisualTop(m) - backgroundPaddingTop + dp(20),
                normalHandle, getThemedColor(Theme.key_chat_attachCheckBoxBackground),
                Math.round(Color.alpha(normalHandle) * alpha))) return;
        final boolean locked = (gallery && manualMediaTop >= 0f && !galleryListControlsHeight
                || contacts && ((SharedListHeight) currentAttachLayout).isHeightLocked()
                || location && locationHeightLocked)
                && m.sheetTop > m.insetTop + dp(1);
        // Shape follows the height mode; the collapse threshold only changes color.
        final float target = locked ? 1f : 0f;
        final float accentTarget = beyondMinimum || oriGramPredictiveDismissHint ? 1f : 0f;
        final float accentT = Math.min(1f, (now - oriGramHandleAccentStarted) / 180f);
        final float accent = AndroidUtilities.lerp(oriGramHandleAccentFrom, oriGramHandleAccentTo,
                accentT * accentT * (3f - 2f * accentT));
        if (accentTarget != oriGramHandleAccentTo) {
            oriGramHandleAccentFrom = accent;
            oriGramHandleAccentTo = accentTarget;
            oriGramHandleAccentStarted = now;
        }
        final int color = ColorUtils.blendARGB(getThemedColor(Theme.key_sheet_scrollUp),
                getThemedColor(Theme.key_chat_attachCheckBoxBackground), gallery || location || contacts || oriGramPredictiveDismissHint ? accent : 0f);
        if (accentT < 1f || accentTarget != accent) containerView.postInvalidateOnAnimation();
        final float t = Math.min(1f, (now - oriGramHandleWaveStarted) / 180f);
        final float wave = AndroidUtilities.lerp(oriGramHandleWaveFrom, oriGramHandleWaveTo,
                t * t * (3f - 2f * t));
        if (target != oriGramHandleWaveTo) {
            oriGramHandleWaveFrom = wave;
            oriGramHandleWaveTo = target;
            oriGramHandleWaveStarted = now;
        }
        if (t < 1f || target != wave) containerView.postInvalidateOnAnimation();
        if (wave <= .001f || !isFullscreenGalleryOwner() && !contacts && !location) {
            canvas.save();
            canvas.translate(0f, attachmentVisualTop(m) - m.sheetTop);
            sheetChrome.drawSharedHandle(canvas, m, color, alpha);
            canvas.restore();
            return;
        }
        final float cx = (m.columnLeft + m.columnRight) / 2f;
        final float cy = attachmentVisualTop(m) - backgroundPaddingTop + dp(22);
        final float w = dp(14), a = dpf2(2.5f) * wave;
        oriGramWaveHandlePaint.setColor(color);
        oriGramWaveHandlePaint.setAlpha(Math.round(Color.alpha(color) * alpha));
        oriGramWaveHandlePaint.setStyle(Paint.Style.STROKE);
        oriGramWaveHandlePaint.setStrokeWidth(dp(4));
        oriGramWaveHandlePaint.setStrokeCap(Paint.Cap.ROUND);
        oriGramWaveHandlePath.rewind();
        oriGramWaveHandlePath.moveTo(cx - w, cy);
        oriGramWaveHandlePath.cubicTo(cx - w * .67f, cy - a, cx - w * .33f, cy - a, cx, cy);
        oriGramWaveHandlePath.cubicTo(cx + w * .33f, cy + a, cx + w * .67f, cy + a, cx + w, cy);
        canvas.drawPath(oriGramWaveHandlePath, oriGramWaveHandlePaint);
    }

    /** Shared chrome for chat attachments, independent of how far the panel is expanded. */
    private boolean hasSharedAttachmentHandle() {
        return currentAttachLayout != null && (currentAttachLayout == locationLayout || isSharedListAttachment(currentAttachLayout) || usesUnifiedMediaSheet(currentAttachLayout))
                || nextAttachLayout != null && (nextAttachLayout == locationLayout || isSharedListAttachment(nextAttachLayout) || usesUnifiedMediaSheet(nextAttachLayout));
    }

    boolean usesUnifiedMediaSheet(AttachAlertLayout layout) {
        return layout != null && (layout == photoLayout || layout == photoPreviewLayout)
                && usesSharedAttachmentSheet();
    }

    int getMediaSheetReserve(AttachAlertLayout layout) {
        // Only the grab-handle band remains reserved; no chat-header-sized gap.
        return usesUnifiedMediaSheet(layout) ? dp(12) : 0;
    }

    private boolean isFullscreenGalleryOwner() {
        return currentAttachLayout == photoLayout && usesUnifiedMediaSheet(photoLayout)
                && nextAttachLayout == null && !inBubbleMode;
    }

    private static float smoothGalleryProgress(float value) {
        final float t = Math.max(0f, Math.min(1f, value));
        return t * t * (3f - 2f * t);
    }

    // Match the location sheet's short edge transition. Intermediate heights
    // should remain freely adjustable almost all the way to the status bar.
    private static final int ATTACHMENT_FULLSCREEN_TRANSITION_DP = 12;
    // The full-screen threshold coincides with the start of the visual morph.
    // Outside that range, the released height stays freely adjustable.
    private static final int ATTACHMENT_FULLSCREEN_CHROME_DP = 48;

    private float nativeGalleryRawTop = Float.NaN;

    private void recordNativeGalleryRawTop(AttachSheetMetrics m) {
        final boolean nativeGallery = isFullscreenGalleryOwner() && manualMediaTop < 0f
                && !photoLayout.isOriGramGalleryOpening() && !m.switching && !m.sliding
                && !oriGramAttachmentMinimized && !oriGramGalleryMinimizing && !oriGramGalleryExpanding
                && !oriGramChatKeyboardMode && !isKeyboardUp() && !isKeyboardAnimating()
                && keyboardMetrics.bottomPanelShift == 0 && !closingBelowAttachmentMinimum
                && !attachmentHeaderDragging && currentSheetAnimationType != 1 && openOvershootSettle == null;
        // The native row and visible edge must share the same position.
        // Apply the fullscreen landing threshold only when scrolling settles.
        // Otherwise 48dp of real list movement is hidden behind the fixed edge.
        nativeGalleryRawTop = nativeGallery ? Math.max(m.insetTop, m.sheetTop) : Float.NaN;
    }

    private boolean hasFullscreenChromeMorph() {
        return usesSharedAttachmentSheet() && nextAttachLayout == null && !inBubbleMode
                && currentAttachLayout != null && (isFullscreenGalleryOwner()
                || currentAttachLayout == locationLayout || isSharedListAttachment(currentAttachLayout));
    }

    private float attachmentFullscreenChromeProgress(AttachSheetMetrics m) {
        return smoothGalleryProgress(1f - Math.max(0f, m.sheetTop - m.insetTop)
                / dp(ATTACHMENT_FULLSCREEN_CHROME_DP));
    }

    float galleryFullscreenProgress(AttachSheetMetrics m) {
        if (!isFullscreenGalleryOwner()) return 0f;
        return smoothGalleryProgress(1f - Math.max(0f, m.sheetTop - m.insetTop) / dp(ATTACHMENT_FULLSCREEN_TRANSITION_DP));
    }

    // Single fullscreen landing threshold, used only at rest or on release.
    // During a gesture the edge remains continuous in both directions.
    private float galleryFullscreenLandingTop(float top, AttachSheetMetrics m) {
        if (!usesSharedAttachmentSheet() || nextAttachLayout != null || inBubbleMode
                || !(isFullscreenGalleryOwner() || currentAttachLayout == locationLayout
                || isSharedListAttachment(currentAttachLayout))) return top;
        final float full = m.insetTop;
        return top < full + dp(ATTACHMENT_FULLSCREEN_CHROME_DP) ? full : top;
    }

    private float attachmentEdgeFullscreenProgress(AttachSheetMetrics m) {
        return smoothGalleryProgress(1f - Math.max(0f, m.sheetTop - m.insetTop) / dp(ATTACHMENT_FULLSCREEN_TRANSITION_DP));
    }

    private float attachmentHandleFullscreenProgress(AttachSheetMetrics m) {
        if (hasFullscreenChromeMorph()) return attachmentFullscreenChromeProgress(m);
        if (isSharedListAttachment(currentAttachLayout)) return m.pin;
        if (currentAttachLayout == locationLayout && locationLayout != null && usesSharedAttachmentSheet()) {
            return attachmentEdgeFullscreenProgress(m);
        }
        return galleryFullscreenProgress(m);
    }

    /** One visual edge for the backing, clipping, glass and dismissal.
     * Keep the actual gesture/list landing geometry at sheetTop; only reveal
     * the inset progressively as the shared chrome morphs. */
    private float attachmentVisualTop(AttachSheetMetrics m) {
        if (!hasFullscreenChromeMorph()) return m.sheetTop;
        return Math.max(0f, m.sheetTop - m.insetTop * attachmentFullscreenChromeProgress(m));
    }

    private boolean galleryFullscreenBottomPadding, galleryFullscreenBottomControls;
    private boolean galleryBottomRelayoutPosted;

    private void updateGalleryFullscreenBottomPadding(AttachSheetMetrics m) {
        final boolean owner = isFullscreenGalleryOwner();
        final float progress = galleryFullscreenProgress(m);
        // Switch only at either end of the morph, not on every drag frame.
        final boolean full = owner && (progress >= .999f
                || galleryFullscreenBottomPadding && progress > .001f);
        final boolean controls = full && !m.bottomPanel.isEmpty();
        if (full == galleryFullscreenBottomPadding && controls == galleryFullscreenBottomControls) return;
        galleryFullscreenBottomPadding = full;
        galleryFullscreenBottomControls = controls;
        if (!galleryBottomRelayoutPosted && containerView != null) {
            galleryBottomRelayoutPosted = true;
            containerView.post(() -> {
                galleryBottomRelayoutPosted = false;
                if (!isDismissed()) containerView.requestLayout();
            });
        }
    }

    /** Reveal the list behind both the glass header and the status bar, as in the gallery. */
    private void clipFullscreenSharedList(Canvas canvas, AttachSheetMetrics m) {
        final float full = hasFullscreenChromeMorph() ? attachmentFullscreenChromeProgress(m) : attachmentEdgeFullscreenProgress(m);
        final float bodyTop = attachmentVisualTop(m);
        sheetChrome.clipToBody(canvas, m, bodyTop);
        final float top = bodyTop + Math.max(0f, m.headerRowTop + m.headerRowHeight - bodyTop) * (1f - full);
        final float bottom = isOriGramCompactAttachment(m) ? m.containerHeight - m.insetBottom : m.containerHeight;
        canvas.clipRect(m.columnLeft, top, m.columnRight, bottom);
    }

    private float galleryNavigationReveal(AttachSheetMetrics m) {
        if (inBubbleMode || m.insetBottom <= 0) return 0f;
        return 1f - AndroidUtilities.getNavigationBarThirdButtonsFactor(m.insetBottom);
    }

    private void clipFullscreenGallery(Canvas canvas, AttachSheetMetrics m) {
        final float full = hasFullscreenChromeMorph() ? attachmentFullscreenChromeProgress(m) : galleryFullscreenProgress(m);
        final float bodyTop = attachmentVisualTop(m);
        sheetChrome.clipToBody(canvas, m, bodyTop);
        // Interpolate the reveal relative to the moving edge, not the
        // absolute screen origin (which exposed the grid too early).
        final float top = bodyTop + Math.max(0f, m.headerRowTop + m.headerRowHeight - bodyTop) * (1f - full);
        final float nav = galleryNavigationReveal(m);
        canvas.clipRect(m.columnLeft, top, m.columnRight, m.containerHeight - m.insetBottom * (1f - nav));
    }

    private float mediaSheetOffset;
    // The gallery's native top at the last resize, not a moving scroll position.
    private float manualGalleryAnchorTop = -1f;
    private float manualMediaTop = -1f, manualLocationTop = -1f;
    private boolean locationHeightLocked;
    // Explicit header resize locks an intermediate height. A gallery-driven
    // resize keeps automatic expansion enabled, even with a translated grid.
    private boolean galleryListControlsHeight;
    private ValueAnimator mediaHeaderFling;
    private float locationSearchTop = -1f;
    private float locationSearchHighestTop = -1f;
    private boolean locationSearchActive, locationSearchManualResize;
    private ValueAnimator locationSearchReturnAnimator;
    private float locationSearchReturnTop = -1f;

    private void cancelLocationSearchReturn() {
        if (locationSearchReturnAnimator != null) {
            final ValueAnimator animator = locationSearchReturnAnimator;
            locationSearchReturnAnimator = null;
            animator.cancel();
        }
        locationSearchReturnTop = -1f;
    }

    private void animateLocationSearchReturn() {
        cancelLocationSearchReturn();
        if (locationSearchTop < 0f || currentAttachLayout != locationLayout) return;
        final float from = sheetMetrics.sheetTop;
        final float to = clampManualTop(locationSearchTop, sheetMetrics, true);
        if (Math.abs(to - from) <= .5f) return;
        locationSearchReturnTop = from;
        final ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        locationSearchReturnAnimator = animator;
        animator.setDuration(280);
        animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(animation -> {
            if (locationSearchReturnAnimator != animator || currentAttachLayout != locationLayout || nextAttachLayout != null) return;
            locationSearchReturnTop = (Float) animation.getAnimatedValue();
            computeSheetMetrics();
            containerView.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (locationSearchReturnAnimator != animator) return;
                locationSearchReturnAnimator = null;
                locationSearchReturnTop = -1f;
                if (currentAttachLayout == locationLayout && !isDismissed()) {
                    computeSheetMetrics();
                    containerView.invalidate();
                }
            }
        });
        animator.start();
    }

    private float getLocationSearchResizeMaxTop(AttachSheetMetrics m) {
        final float max = clampManualTop(Float.MAX_VALUE, m, true);
        final float obstruction = Math.max(m.insetBottom, getLastKeyboardObstruction());
        if (obstruction <= m.insetBottom + 1f) return max;
        return Math.max(m.insetTop, Math.min(max,
                m.containerHeight - obstruction - m.headerRowHeight - dp(11)));
    }

    void beginLocationSearch() {
        if (currentAttachLayout != locationLayout || locationLayout == null) return;
        finishOriGramChatKeyboard(true);
        stopMediaHeaderFling();
        locationLayout.cancelAutomaticSheetHeightRestore();
        cancelLocationSearchReturn();
        cancelKeyboardPin();
        final RecyclerView list = locationLayout.getKeyboardList();
        if (list != null) list.stopScroll();
        computeSheetMetrics();
        locationSearchTop = locationSearchHighestTop = sheetMetrics.sheetTop;
        locationSearchActive = true;
        locationSearchManualResize = false;
        containerView.invalidate();
    }

    void endLocationSearch(boolean hadQuery) {
        final boolean manuallyResized = locationSearchManualResize;
        locationSearchActive = locationSearchManualResize = false;
        if (locationSearchTop >= 0f && hadQuery) {
            // Preserve a deliberate resize even if it is lower than the opening.
            manualLocationTop = manuallyResized ? sheetMetrics.sheetTop
                    : Math.min(locationSearchTop, locationSearchHighestTop);
            locationSearchTop = locationSearchHighestTop = -1f;
            cancelLocationSearchReturn();
        } else if (locationSearchTop >= 0f) {
            // System Back may have already hidden the IME. Animate from the actual displayed height in either case.
            animateLocationSearchReturn();
        }
        if (containerView != null) {
            computeSheetMetrics();
            containerView.invalidate();
        }
    }

    private int compactBottomPanelOffset;

    int getCompactBottomPanelOffset() {
        return compactBottomPanelOffset;
    }

    private boolean closingBelowAttachmentMinimum;
    private float inertialAttachmentExitSpeed;

    private boolean isManualChatAttachment() {
        return usesSharedAttachmentSheet() && nextAttachLayout == null && currentAttachLayout != null
                && (currentAttachLayout == locationLayout ? manualLocationTop >= 0f
                        : isSharedListAttachment(currentAttachLayout)
                        ? ((SharedListHeight) currentAttachLayout).hasManualHeight()
                        : usesUnifiedMediaSheet(currentAttachLayout) && manualMediaTop >= 0f);
    }

    private void updateCompactBottomPanels(AttachSheetMetrics m) {
        final View[] panels = getBottomPanels();
        if (panels == null) return;
        int offset = 0;
        if (isManualChatAttachment()) {
            final float headerBottom = m.sheetTop + dp(11) + m.headerRowHeight;
            final float tabsTop = m.containerHeight - m.insetBottom - dp(70);
            final float groupTop = currentAttachLayout == locationLayout && locationLayout != null
                    ? Math.min(tabsTop, locationLayout.getCompactCardsRestTop()) : tabsTop;
            final float progress = Math.max(0f, Math.min(1f, (headerBottom - groupTop + dp(44)) / dp(44)));
            if (progress > 0) {
                float distance = Math.max(dp(70) + m.insetBottom, m.containerHeight - groupTop);
                for (View panel : panels) {
                    if (panel.getVisibility() == View.VISIBLE && panel.getAlpha() > 0f) {
                        distance = Math.max(distance, m.containerHeight - panel.getY() + compactBottomPanelOffset);
                    }
                }
                offset = Math.round(distance * progress);
            }
        }
        if (compactBottomPanelOffset == offset) return;
        int delta = offset - compactBottomPanelOffset;
        compactBottomPanelOffset = offset;
        for (View panel : panels) panel.offsetTopAndBottom(delta);
    }

    private boolean isOriGramCompactAttachment(AttachSheetMetrics m) {
        if (!isManualChatAttachment()) return false;
        // The bottom controls no longer reserve a minimum height. They pass
        // under the header and are clipped when their area overlaps it.
        final float headerBottom = m.headerRowTop + m.headerRowHeight;
        final float bottomControlsTop = m.containerHeight - m.insetBottom - dp(70);
        return headerBottom >= bottomControlsTop
                || !m.bottomPanel.isEmpty() && headerBottom >= m.bottomPanel.top;
    }

    private boolean isGalleryBeyondMinimum(AttachSheetMetrics m) {
        return m.sheetTop > clampManualTop(Float.MAX_VALUE, m, false) + .5f;
    }

    private boolean isGalleryPastCollapseThreshold(AttachSheetMetrics m) {
        return isAttachmentPastCollapseThreshold(m, false);
    }

    private boolean isAttachmentPastCollapseThreshold(AttachSheetMetrics m, boolean location) {
        return m.sheetTop >= clampManualTop(Float.MAX_VALUE, m, location) + dp(32);
    }

    private boolean galleryMinimumSnapBack;
    private float galleryPendingLandingTop = -1f;
    private boolean galleryPendingLandingAutomatic;

    // A draft may preserve any ordinary height, but never a frame inside
    // the fullscreen morph or the elastic return past its compact edge.
    private float getGalleryRestorableTop(float top, AttachSheetMetrics m) {
        if (isFullscreenGalleryOwner() && galleryPendingLandingTop >= 0f && mediaHeaderFling != null) {
            top = galleryPendingLandingTop;
        }
        return galleryReturnLandingTop(clampManualTop(top, m, false), m);
    }

    private boolean getGalleryRestorableAutomatic(float top, AttachSheetMetrics m) {
        if (isFullscreenGalleryOwner()) {
            if (top <= m.insetTop + .5f) return true;
            if (galleryPendingLandingTop >= 0f && mediaHeaderFling != null) {
                return galleryPendingLandingAutomatic;
            }
        }
        return isGalleryHeightAutomatic(photoLayout);
    }

    private float galleryReturnLandingTop(float top, AttachSheetMetrics m) {
        return galleryFullscreenLandingTop(top, m);
    }

    private static float attachmentReleaseSpeed(float velocity) {
        return Math.max(dp(600), Math.min(dp(4500), Math.abs(velocity)));
    }

    private static long attachmentExitDuration(float distance, float speed) {
        return Math.max(120L, Math.min(420L, Math.round(1800f * Math.max(1f, distance) / speed)));
    }

    private static android.view.animation.Interpolator attachmentExitCurve(float distance, long duration, float speed) {
        final float slope = Math.max(1.5f, Math.min(3f, speed * duration / (1000f * Math.max(1f, distance))));
        // Monotonic deceleration: no intermediate zero speed or second acceleration.
        return t -> t * t * (3f - 2f * t) + slope * t * (1f - t) * (1f - t);
    }

    private boolean isOriGramLocationMotion() {
        return usesSharedAttachmentSheet() && currentAttachLayout == locationLayout
                && nextAttachLayout == null && locationSearchTop < 0f
                && (simpleActionBar == null || !simpleActionBar.isSearchFieldVisible())
                && !isKeyboardUp() && !isKeyboardAnimating();
    }

    private void snapLocationToMinimum(float minimumTop) {
        final float from = sheetMetrics.sheetTop;
        stopMediaHeaderFling();
        galleryMinimumSnapBack = true; // Allow the shared geometry to keep the overshoot during the return.
        final ValueAnimator animator = ValueAnimator.ofFloat(from, minimumTop);
        mediaHeaderFling = animator;
        animator.setDuration(180);
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
        animator.addUpdateListener(animation -> {
            if (mediaHeaderFling == animator && currentAttachLayout == locationLayout && nextAttachLayout == null) {
                setAttachmentHeaderTop((Float) animation.getAnimatedValue());
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (mediaHeaderFling != animator) return;
                mediaHeaderFling = null;
                galleryMinimumSnapBack = false;
                if (currentAttachLayout == locationLayout && nextAttachLayout == null && !isDismissed()) {
                    setAttachmentHeaderTop(minimumTop);
                    restoreAutomaticLocationHeight(minimumTop);
                }
            }
        });
        animator.start();
    }

    private void snapGalleryToMinimum(float minimumTop) {
        snapGalleryToEdge(minimumTop);
    }

    private void snapGalleryToEdge(float target) {
        final float from = sheetMetrics.sheetTop;
        final boolean automatic = manualMediaTop < 0f || galleryListControlsHeight
                || target <= sheetMetrics.insetTop + .5f;
        stopMediaHeaderFling();
        if (manualMediaTop < 0f || manualGalleryAnchorTop < 0f) {
            manualGalleryAnchorTop = getGalleryNaturalTopForItem(sheetMetrics, photoLayout.getCurrentItemTop());
            manualMediaTop = from;
        }
        // Header drags preserve the selected mode. Fullscreen still hands
        // control back to the grid when the handle is no longer visible.
        galleryListControlsHeight = automatic;
        galleryMinimumSnapBack = true;
        galleryPendingLandingTop = target;
        galleryPendingLandingAutomatic = automatic;
        mediaHeaderFling = ValueAnimator.ofFloat(from, target);
        final boolean fullscreen = target <= sheetMetrics.insetTop + .5f;
        mediaHeaderFling.setDuration(fullscreen ? 280 : 180);
        mediaHeaderFling.setInterpolator(fullscreen ? CubicBezierInterpolator.EASE_BOTH
                : new android.view.animation.DecelerateInterpolator(1.5f));
        mediaHeaderFling.addUpdateListener(animation -> {
            if (currentAttachLayout == photoLayout && nextAttachLayout == null) {
                final float top = (Float) animation.getAnimatedValue();
                setAttachmentHeaderTop(top);
            }
        });
        mediaHeaderFling.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (mediaHeaderFling != animation) return;
                mediaHeaderFling = null;
                galleryPendingLandingTop = -1f;
                galleryMinimumSnapBack = false;
                finishOriGramGalleryRestore(target, automatic);
            }
        });
        mediaHeaderFling.start();
    }

    private float getOriGramHeaderDockTop(AttachSheetMetrics m) {
        final float bottom = Math.min(m.containerHeight - m.insetBottom, oriGramComposerRestBottom(m));
        return Math.max(m.insetTop, bottom - m.headerRowHeight - dp(11));
    }

    /** Native Telegram half-sheet spacer, before the individual picker offsets. */
    private int getNativeAttachmentSpacer(int height) {
        height = Math.max(0, height);
        return isLandscapeSheet() ? (int) (height / 3.5f) : height / 5 * 2;
    }

    private float clampNativeAttachmentStop(float stop, int height, int insetTop, int insetBottom, int headerHeight) {
        // Keep a usable viewport on unusually short windows.
        return Math.max(insetTop, Math.min(stop, height - insetBottom - headerHeight - dp(112)));
    }

    private float getGalleryMinimumTop(int height, int insetTop, int insetBottom, int headerHeight) {
        // Convert the native gallery opening spacer to the actual edge, using
        // the same offsets as PhotoLayout.onPreMeasure and updateLayout.
        final int reserve = getMediaSheetReserve(photoLayout);
        final int additionalTop = insetBottom + dp(48);
        final int padding = Math.max(0, getNativeAttachmentSpacer(height)
                + headerHeight - dp(52) + additionalTop - reserve);
        final int itemTop = Math.max(dp(7), padding - additionalTop);
        final float stop = insetTop + itemTop + reserve - dp(23) - getHalfBandHeight();
        return clampNativeAttachmentStop(stop, height, insetTop, insetBottom, headerHeight);
    }

    private float getLocationMinimumTop(int height, int insetTop, int insetBottom, int headerHeight) {
        final float stop = insetTop + Math.max(0, getNativeAttachmentSpacer(height) - dp(52));
        return clampNativeAttachmentStop(stop, height, insetTop, insetBottom, headerHeight);
    }

    private float getSharedListMinimumTop(int height, int insetTop, int insetBottom, int headerHeight) {
        // Match the native-style opening anchor used by contacts, audio,
        // documents, polls and the article editor; no extra collapse range.
        final float stop = insetTop + Math.max(0, height - insetTop)
                * (isLandscapeSheet() ? 1f / 3.5f : .4f);
        return clampNativeAttachmentStop(stop, height, insetTop, insetBottom, headerHeight);
    }

    public int getContactsMinimumTop(int availableHeight) {
        return Math.round(getSharedListMinimumTop(availableHeight, getSafeInsetTop(),
                getSafeInsetBottom(), getHeaderRowHeight()));
    }

    int getGalleryOpeningPadding(int availableHeight, int nativePadding, int additionalTop, int reserve) {
        if (!usesUnifiedMediaSheet(photoLayout)) return nativePadding;
        final int top = inBubbleMode ? 0 : getSafeInsetTop();
        final float stop = getGalleryMinimumTop(availableHeight, top, getSafeInsetBottom(), getHeaderRowHeight());
        final int maximum = Math.round(stop - top + additionalTop - reserve + dp(23) + getHalfBandHeight());
        return Math.max(0, Math.min(nativePadding, maximum));
    }

    int getGalleryAutomaticPadding(int availableHeight, int nativePadding, int additionalTop, int reserve) {
        if (!usesUnifiedMediaSheet(photoLayout)) return nativePadding;
        final int top = inBubbleMode ? 0 : getSafeInsetTop();
        final float stop = getGalleryMinimumTop(availableHeight, top, getSafeInsetBottom(), getHeaderRowHeight());
        // The native first row determines the panel edge. Extend that
        // actual scroll range instead of intercepting the native half stop.
        final int headerOffset = Math.max(getHalfBandHeight(), getSheetHeaderOffset());
        return Math.max(nativePadding, Math.round(stop - top + additionalTop - reserve + dp(23) + headerOffset));
    }

    private float clampManualTop(float top, AttachSheetMetrics m, boolean location) {
        if (usesSharedAttachmentSheet()) {
            float maximumTop = getOriGramHeaderDockTop(m);
            if (location) {
                maximumTop = getLocationMinimumTop(m.containerHeight, m.insetTop, m.insetBottom, m.headerRowHeight);
            } else if (currentAttachLayout == photoLayout) {
                maximumTop = getGalleryMinimumTop(m.containerHeight, m.insetTop, m.insetBottom, m.headerRowHeight);
            } else if (isSharedListAttachment(currentAttachLayout)) {
                maximumTop = getSharedListMinimumTop(m.containerHeight, m.insetTop, m.insetBottom, m.headerRowHeight);
            }
            return Math.max(m.insetTop, Math.min(top, maximumTop));
        }
        final int content = location && locationLayout != null
                ? locationLayout.getMinimumMapSheetContentHeight() : dp(120);
        return Math.max(m.insetTop, Math.min(top, m.containerHeight - m.headerRowHeight - dp(12) - content));
    }

    boolean hasManualLocationHeight() {
        return currentAttachLayout == locationLayout && (manualLocationTop >= 0f || locationSearchTop >= 0f);
    }

    private void stopMediaHeaderFling() {
        oriGramGalleryMinimizing = false;
        oriGramGalleryExpanding = false;
        galleryPendingLandingTop = -1f;
        if (mediaHeaderFling != null) {
            final ValueAnimator old = mediaHeaderFling;
            mediaHeaderFling = null;
            old.cancel();
        }
        galleryMinimumSnapBack = false;
    }

    private float galleryFlingRemaining = -1f;
    private int galleryFlingGeneration;

    private float getGalleryFlingDistance(float velocityY) {
        final android.widget.OverScroller scroller = new android.widget.OverScroller(getContext());
        final int max = ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity();
        final int velocity = Math.round(Math.max(-max, Math.min(max, velocityY)));
        scroller.fling(0, 0, 0, velocity, 0, 0, -10000000, 10000000);
        return Math.abs((float) scroller.getFinalY());
    }

    private void cancelGalleryListFling() {
        galleryFlingRemaining = -1f;
        galleryFlingGeneration++;
    }

    void beginGalleryListFling(ChatAttachAlertPhotoLayout layout, int velocityY) {
        if (layout != photoLayout) return;
        cancelGalleryListFling();
        if (galleryReturnStopsAtMinimum || velocityY >= -dp(100) || !isOriGramGalleryDragTarget(layout.gridView)
                || !galleryCanResizeFromList(sheetMetrics) || manualMediaTop >= 0f) return;
        computeSheetMetrics();
        galleryFlingRemaining = getGalleryFlingDistance(velocityY);
    }

    void updateGalleryListFling(ChatAttachAlertPhotoLayout layout, int dy, boolean finished) {
        if (layout != photoLayout) return;
        if (galleryFlingRemaining < 0f) return;
        if (!isOriGramGalleryDragTarget(layout.gridView) || !galleryCanResizeFromList(sheetMetrics)
                || manualMediaTop >= 0f || dy > 0) {
            cancelGalleryListFling();
            return;
        }
        galleryFlingRemaining -= Math.abs(dy);
        if (finished) {
            computeSheetMetrics();
            final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, false);
            final float distance = minimumTop - sheetMetrics.sheetTop;
            final boolean snap = distance > .5f && distance <= dp(32);
            cancelGalleryListFling();
            if (snap) {
                final int generation = galleryFlingGeneration;
                containerView.post(() -> {
                    if (generation != galleryFlingGeneration || !isOriGramGalleryDragTarget(layout.gridView)
                            || !galleryCanResizeFromList(sheetMetrics) || manualMediaTop >= 0f) return;
                    computeSheetMetrics();
                    final int remaining = Math.round(clampManualTop(Float.MAX_VALUE, sheetMetrics, false) - sheetMetrics.sheetTop);
                    if (remaining > 0 && remaining <= dp(32)) layout.gridView.smoothScrollBy(0, -remaining);
                });
            }
        } else {
            // Keep the weak fling registered until IDLE, even when the
            // estimated travel is exhausted, so its final position can snap.
            galleryFlingRemaining = Math.max(0f, galleryFlingRemaining);
        }
    }

    private void setAttachmentHeaderTop(float top) {
        if (currentAttachLayout == locationLayout) {
            manualLocationTop = locationSearchActive && locationSearchManualResize
                    ? Math.max(sheetMetrics.insetTop, Math.min(top, getLocationSearchResizeMaxTop(sheetMetrics)))
                    : top;
            if (locationSearchTop >= 0f) {
                // Keep the pre-search return target separate from the drag.
                locationSearchHighestTop = manualLocationTop;
            }
        } else {
            final float natural = Math.max(sheetMetrics.insetTop, sheetMetrics.insetTop
                    + sheetMetrics.itemTop[0] - getSheetHeaderOffset() - dp(12));
            final boolean firstManualGalleryFrame = currentAttachLayout == photoLayout
                    && (manualMediaTop < 0f || manualGalleryAnchorTop < 0f);
            manualMediaTop = top;
            final RecyclerView list = currentAttachLayout.getKeyboardList();
            if (currentAttachLayout == photoLayout) {
                if (firstManualGalleryFrame) {
                    manualGalleryAnchorTop = natural;
                    // Normalize only the empty native opening padding once.
                    // Compensate its movement with the sheet translation; all
                    // later drag and fling frames change translation alone.
                    final int blank = Math.max(0, (int) (natural - sheetMetrics.insetTop));
                    if (list != null && blank > 0 && !galleryBodyDragCandidate) {
                        list.scrollBy(0, blank);
                        final float after = Math.max(sheetMetrics.insetTop, sheetMetrics.insetTop
                                + sheetMetrics.itemTop[0] - getSheetHeaderOffset() - dp(12));
                        manualGalleryAnchorTop = Math.min(natural, after);
                    }
                }
            } else if (list != null && natural > top) {
                list.scrollBy(0, Math.round(natural - top));
            }
        }
        computeSheetMetrics();
        containerView.invalidate();
    }

    void beginOriGramGalleryFastScroll(ChatAttachAlertPhotoLayout layout) {
        if (layout != photoLayout || !isFullscreenGalleryOwner()) return;
        stopMediaHeaderFling();
        cancelGalleryListFling();
        releaseMediaHeaderDrag();
        if (layout.gridView != null) layout.gridView.stopScroll();
        computeSheetMetrics();
        if (manualMediaTop < 0f) {
            // Keep the sheet and the thumb's coordinate space fixed while
            // the list jumps, including when position zero reappears.
            manualMediaTop = sheetMetrics.sheetTop;
            manualGalleryAnchorTop = manualMediaTop;
            galleryListControlsHeight = true;
            computeSheetMetrics();
        }
    }

    private void unlockGalleryAtFullHeight() {
        if (!isFullscreenGalleryOwner() || manualMediaTop < 0f
                || sheetMetrics.sheetTop > sheetMetrics.insetTop + .5f) return;
        final RecyclerView list = photoLayout.gridView;
        if (list == null) return;
        // The manual anchor is a translation reference, not the current
        // first-row position. The grid may have scrolled since it was captured.
        // Transfer the actual edge and keep a scrolled-away first row untouched.
        finishOriGramGalleryRestore(sheetMetrics.insetTop, true);
    }

    private float clampDraggedAttachmentTop(float top, AttachSheetMetrics m, boolean location) {
        if (usesSharedAttachmentSheet() && (attachmentHeaderDragging || galleryMinimumSnapBack || closingBelowAttachmentMinimum || oriGramGalleryMinimizing || oriGramGalleryExpanding)) {
            return Math.max(m.insetTop, Math.min(top, m.containerHeight));
        }
        return clampManualTop(top, m, location);
    }

    private void moveAttachmentHeader(float dy) {
        if (attachmentFollowOwner == currentAttachLayout && !Float.isNaN(rawAttachmentHeaderTop)) {
            rawAttachmentHeaderTop = nextAttachmentHeaderTop(rawAttachmentHeaderTop, dy);
            updateAttachmentDragTop();
            return;
        }
        setAttachmentHeaderTop(nextAttachmentHeaderTop(sheetMetrics.sheetTop, dy));
    }

    private float nextAttachmentHeaderTop(float edge, float dy) {
        final boolean location = currentAttachLayout == locationLayout;
        if (!usesSharedAttachmentSheet() || !attachmentHeaderDragging) {
            return clampDraggedAttachmentTop(edge - dy, sheetMetrics, location);
        }
        final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, location);
        // Integrate the visible edge, not a second accumulated raw position.
        // Consume crossing deltas in two pieces, so reversing below the stop
        // has exactly the same resistance and never accumulates hidden travel.
        final float resistance = currentAttachLayout == photoLayout || location ? 1f : .20f;
        final float maximumTop = attachmentGestureMaximumTop(location);
        final float delta = -dy;
        final float from = Math.max(sheetMetrics.insetTop, Math.min(maximumTop, edge));
        final float top;
        if (delta >= 0f) {
            final float free = Math.min(delta, Math.max(0f, minimumTop - from));
            top = from + free + (delta - free) * resistance;
        } else {
            final float resisted = Math.min(-delta, Math.max(0f, from - minimumTop) / resistance);
            top = from - resisted * resistance + delta + resisted;
        }
        float result = Math.max(sheetMetrics.insetTop, Math.min(maximumTop, top));
        if (location && locationSearchActive && locationSearchManualResize) {
            result = Math.min(result, getLocationSearchResizeMaxTop(sheetMetrics));
        }
        return result;
    }

    boolean hasManualMediaHeight(AttachAlertLayout layout) {
        return manualMediaTop >= 0f && usesUnifiedMediaSheet(layout);
    }

    boolean isGalleryHeightAutomatic(AttachAlertLayout layout) {
        return usesUnifiedMediaSheet(layout) && (manualMediaTop < 0f
                || layout == photoLayout && (galleryListControlsHeight || sheetMetrics.sheetTop <= sheetMetrics.insetTop + dp(1)));
    }

    /** Local first-row position for an album reset without resizing the gallery. */
    int getOriGramAlbumFirstRowTop(int listAdditionalTop, int defaultTop) {
        if (currentAttachLayout != photoLayout || !usesUnifiedMediaSheet(photoLayout) || nextAttachLayout != null) return defaultTop;
        galleryReturnStopsAtMinimum = false;
        cancelGalleryListFling();
        stopMediaHeaderFling();
        computeSheetMetrics();
        if (manualMediaTop >= 0f) {
            // A new album starts at a new row zero. The old album's translation
            // anchor is no longer meaningful: carrying a negative offset over
            // also moves the measured bottom of the grid above the sheet's bottom.
            // Rebase at the visible edge without changing the height mode.
            manualMediaTop = clampManualTop(sheetMetrics.sheetTop, sheetMetrics, false);
            manualGalleryAnchorTop = manualMediaTop;
            mediaSheetOffset = 0f;
            return getManualMediaFirstRowLimit(photoLayout, listAdditionalTop);
        }
        if (sheetMetrics.sheetTop <= sheetMetrics.insetTop + dp(1)) return defaultTop;
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) photoLayout.getLayoutParams();
        return Math.max(0, Math.round(sheetMetrics.sheetTop - sheetMetrics.insetTop + getSheetHeaderOffset()
                + dp(23) - (lp == null ? 0 : lp.topMargin) + listAdditionalTop));
    }

    int getManualMediaFirstRowLimit(AttachAlertLayout layout, int listAdditionalTop) {
        if (!hasManualMediaHeight(layout)) return Integer.MAX_VALUE;
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) layout.getLayoutParams();
        final float anchor = layout == photoLayout && manualGalleryAnchorTop >= 0f
                ? manualGalleryAnchorTop : manualMediaTop;
        return Math.max(0, Math.round(anchor - sheetMetrics.insetTop + getSheetHeaderOffset()
                + dp(23) - (lp == null ? 0 : lp.topMargin) + listAdditionalTop));
    }

    private VelocityTracker mediaHeaderVelocity;
    private boolean attachmentHeaderCandidate, attachmentHeaderDragging, galleryBodyDragCandidate;
    private boolean galleryListReachedBoundary;
    private boolean galleryReturnStopsAtMinimum;

    private int getGalleryFullscreenFirstRowLimit(int listAdditionalTop) {
        if (manualMediaTop >= 0f) return getManualMediaFirstRowLimit(photoLayout, listAdditionalTop);
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) photoLayout.getLayoutParams();
        return listAdditionalTop + Math.max(dp(7), getSheetHeaderOffset() + dp(11) + dp(12)
                - (lp == null ? 0 : lp.topMargin));
    }

    int getOriGramGalleryFastScrollFirstRowTop(ChatAttachAlertPhotoLayout layout, int listAdditionalTop) {
        if (layout != photoLayout || !usesUnifiedMediaSheet(layout)) return Integer.MAX_VALUE;
        // The thumb must end at the same row-zero boundary as normal scrolling,
        // not at the thumb track (which begins below the glass header).
        return getGalleryFullscreenFirstRowLimit(listAdditionalTop);
    }

    private boolean isGalleryAtFullscreenListStart(RecyclerView list) {
        final RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(0);
        if (first == null) return !list.canScrollVertically(-1);
        final int additionalTop = -((FrameLayout.LayoutParams) list.getLayoutParams()).topMargin;
        return first.itemView.getTop() >= getGalleryFullscreenFirstRowLimit(additionalTop) - 1;
    }

    void beginOriGramGalleryScrollGesture(ChatAttachAlertPhotoLayout layout) {
        galleryReturnStopsAtMinimum = false;
        if (layout != photoLayout) return;
        if (keyboardPinList == layout.gridView) {
            keyboardPinList = null;
            keyboardPinSmooth = false;
            layout.gridView.stopScroll();
        }
        cancelGalleryListFling();
        if (!isOriGramGalleryDragTarget(layout.gridView)) return;
        computeSheetMetrics();
        // A gesture begun above the compact stop may return to it, but a
        // subsequent gesture is required to cross it.
        galleryReturnStopsAtMinimum = !startsAtAttachmentMinimum(false);
        if (sheetMetrics.sheetTop <= sheetMetrics.insetTop + dp(1)) unlockGalleryAtFullHeight();
    }

    int getOriGramGalleryScrollReturnLimit(ChatAttachAlertPhotoLayout layout, int listAdditionalTop) {
        if (layout != photoLayout || currentAttachLayout != photoLayout || !galleryReturnStopsAtMinimum) {
            return Integer.MAX_VALUE;
        }
        // Allow the same scroll/fling to leave fullscreen and reach the compact
        // minimum. Keep the gesture's dismiss guard until the next DOWN.
        final AttachSheetMetrics m = sheetMetrics;
        final float minimumTop = getGalleryMinimumTop(m.containerHeight,
                m.insetTop, m.insetBottom, m.headerRowHeight);
        final int limit = getGalleryFullscreenFirstRowLimit(listAdditionalTop)
                + Math.round(Math.max(0f, minimumTop - m.insetTop));
        return Math.min(layout.gridView.getPaddingTop(), limit);
    }
    private float mediaHeaderY, mediaHeaderStartX, mediaHeaderStartY;
    private boolean oriGramEmptyHeaderTap;
    private long oriGramLastHeaderTap;
    private float oriGramLastHeaderTapX, oriGramLastHeaderTapY;
    private final RectF oriGramHeaderTapBounds = new RectF();

    private boolean isEmptyGalleryHeader(float x, float y) {
        final boolean contacts = isSharedListAttachment(currentAttachLayout);
        final boolean location = currentAttachLayout == locationLayout && locationLayout != null && usesSharedAttachmentSheet();
        if (contacts && simpleActionBar.isSearchFieldVisible()) return false;
        if (currentAttachLayout instanceof ChatAttachAlertRichLayout && contacts) {
            final AttachSheetMetrics m = sheetMetrics;
            // Double-tap only the grab band, not the editor's undo/redo controls.
            return x >= m.columnLeft && x <= m.columnRight && y >= m.sheetTop
                    && y < m.headerRowTop + dp(3);
        }
        if (location && (locationSearchTop >= 0f || simpleActionBar.isSearchFieldVisible()
                || oriGramChatKeyboardMode || isKeyboardUp() || isKeyboardAnimating())) return false;
        if (!contacts && !location && (currentAttachLayout != photoLayout || !isFullscreenGalleryOwner())) return false;
        final AttachSheetMetrics m = sheetMetrics;
        if (x < m.columnLeft || x > m.columnRight || y < m.sheetTop
                || y > m.headerRowTop + m.headerRowHeight) return false;
        if (y < m.headerRowTop) return true;
        final float bx = x - simpleActionBar.getX(), by = y - simpleActionBar.getY();
        simpleActionBar.getMenuItemGlassRect(null, oriGramHeaderTapBounds);
        // The title receives taps over its whole row, including its leading count.
        if (bx >= oriGramHeaderTapBounds.left && bx <= oriGramHeaderTapBounds.right) return false;
        final View back = simpleActionBar.getBackButton();
        if (back != null && back.getVisibility() == View.VISIBLE && back.getAlpha() > .01f
                && bx >= back.getX() && bx <= back.getX() + back.getWidth()
                && by >= back.getY() && by <= back.getY() + back.getHeight()) return false;
        if (location) {
            return !isGalleryHeaderMenuHit(locationLayout.getHeightTapSearchItem(), bx, by)
                    && !isGalleryHeaderMenuHit(locationLayout.getHeightTapMapTypeItem(), bx, by);
        }
        if (currentAttachLayout instanceof ChatAttachAlertContactsLayout) {
            return !isGalleryHeaderMenuHit(((ChatAttachAlertContactsLayout) currentAttachLayout).getHeaderSearchItem(), bx, by);
        }
        if ((currentAttachLayout instanceof ChatAttachAlertAudioLayout && ((ChatAttachAlertAudioLayout) currentAttachLayout).usesOriGramAudioSheet())) {
            return !isGalleryHeaderMenuHit(((ChatAttachAlertAudioLayout) currentAttachLayout).getHeaderSearchItem(), bx, by);
        }
        if ((currentAttachLayout instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) currentAttachLayout).usesOriGramDocumentSheet())) {
            final ChatAttachAlertDocumentLayout files = (ChatAttachAlertDocumentLayout) currentAttachLayout;
            return !isGalleryHeaderMenuHit(files.getHeaderSearchItem(), bx, by)
                    && !isGalleryHeaderMenuHit(files.getHeaderSortItem(), bx, by);
        }
        if (contacts) {
            final View done = simpleActionBar.getDoneButton();
            return done == null || done.getVisibility() != View.VISIBLE
                    || bx < done.getX() || bx > done.getX() + done.getWidth()
                    || by < done.getY() || by > done.getY() + done.getHeight();
        }
        return !isGalleryHeaderMenuHit(headerMoreItem, bx, by)
                && !isGalleryHeaderMenuHit(headerMotionItem, bx, by)
                && !isGalleryHeaderMenuHit(headerSearchItem, bx, by)
                && !isGalleryHeaderMenuHit(headerOptionsItem, bx, by);
    }

    private boolean isGalleryHeaderMenuHit(ActionBarMenuItem item, float x, float y) {
        if (item == null || item.getVisibility() != View.VISIBLE || item.getAlpha() <= .01f) return false;
        simpleActionBar.getMenuItemGlassRect(item, oriGramHeaderTapBounds);
        return oriGramHeaderTapBounds.contains(x, y);
    }

    boolean isLocationHeightLocked() {
        return currentAttachLayout == locationLayout && locationHeightLocked;
    }

    private void restoreAutomaticLocationHeight(float top) {
        if (!isOriGramLocationMotion() || locationHeightLocked || locationLayout == null) return;
        // Keep the manual edge alive while RecyclerView installs its new row anchor.
        manualLocationTop = clampManualTop(top, sheetMetrics, true);
        locationLayout.restoreAutomaticSheetHeight(Math.max(0, Math.round(manualLocationTop - sheetMetrics.insetTop)));
    }

    void onLocationAutomaticHeightRestored(ChatAttachAlertLocationLayout layout) {
        if (currentAttachLayout != layout || nextAttachLayout != null || !isOriGramLocationMotion()
                || locationHeightLocked || attachmentHeaderDragging || isDismissed()) return;
        manualLocationTop = -1f;
        updateLayout(layout, false, 0);
        computeSheetMetrics();
        containerView.invalidate();
    }

    private void toggleLocationHeightMode() {
        if (!isOriGramLocationMotion() || locationLayout == null) return;
        computeSheetMetrics();
        final float top = sheetMetrics.sheetTop;
        if (!locationHeightLocked && top <= sheetMetrics.insetTop + dp(1)) return;
        stopMediaHeaderFling();
        final RecyclerView list = locationLayout.getKeyboardList();
        if (list != null) list.stopScroll();
        locationHeightLocked = !locationHeightLocked;
        if (locationHeightLocked) {
            locationLayout.cancelAutomaticSheetHeightRestore();
            setAttachmentHeaderTop(top);
        } else {
            restoreAutomaticLocationHeight(top);
        }
        locationLayout.requestLayout();
        containerView.invalidate();
    }

    private void toggleGalleryHeightMode() {
        final float top = sheetMetrics.sheetTop;
        if (top <= sheetMetrics.insetTop + dp(1)) return;
        stopMediaHeaderFling();
        cancelGalleryListFling();
        photoLayout.gridView.stopScroll();
        if (isGalleryHeightAutomatic(photoLayout)) {
            galleryListControlsHeight = false;
            setAttachmentHeaderTop(top);
        } else {
            finishOriGramGalleryRestore(top, true);
        }
        containerView.invalidate();
    }

    private boolean attachmentGestureMayDismiss;

    /** No new resize for upward motion at an already fully expanded edge. */
    private boolean ignoreUpwardFullscreenResize(float dy) {
        if (dy >= 0f || !hasFullscreenChromeMorph()
                || sheetMetrics.sheetTop > sheetMetrics.insetTop + .5f) return false;
        // Rebase so a subsequent downward reversal can still start a drag.
        if (mediaHeaderVelocity != null) mediaHeaderVelocity.clear();
        return true;
    }

    private boolean startsAtAttachmentMinimum(boolean location) {
        return sheetMetrics.sheetTop >= clampManualTop(Float.MAX_VALUE, sheetMetrics, location) - dp(2);
    }

    private float attachmentGestureMaximumTop(boolean location) {
        final float minimum = clampManualTop(Float.MAX_VALUE, sheetMetrics, location);
        return attachmentGestureMayDismiss ? Math.max(minimum, sheetMetrics.containerHeight - dp(8)) : minimum;
    }

    private AttachAlertLayout sharedListBodyOwner;
    private boolean sharedListBodyReturningFromFullscreen, sharedListBodyCanResize;

    // Header drags and exclusively captured body resizes have an independent
    // raw edge. Native nested scrolling remains immediate while sharing deltas.
    private float rawAttachmentHeaderTop = Float.NaN;
    private AttachAlertLayout attachmentFollowOwner;
    private SharedListHeight attachmentFollowList;

    private void renderAttachmentDragTop() {
        if (!attachmentHeaderDragging || attachmentFollowOwner != currentAttachLayout
                || nextAttachLayout != null || isDismissed()) return;
        final float top = Math.max(sheetMetrics.insetTop,
                Math.min(attachmentGestureMaximumTop(currentAttachLayout == locationLayout),
                        rawAttachmentHeaderTop));
        if (Math.abs(top - sheetMetrics.sheetTop) <= .01f) return;
        if (attachmentFollowList != null) {
            attachmentFollowList.resizeHeader(top);
            computeSheetMetrics();
            containerView.invalidate();
        } else {
            setAttachmentHeaderTop(top);
        }
    }

    private void updateAttachmentDragTop() {
        // No threshold correction while the finger owns the edge.
        // Reversing at fullscreen immediately moves the visible panel.
        renderAttachmentDragTop();
    }

    private void beginAttachmentFollow(SharedListHeight list) {
        attachmentFollowOwner = null;
        rawAttachmentHeaderTop = sheetMetrics.sheetTop;
        attachmentFollowOwner = currentAttachLayout;
        attachmentFollowList = list;
    }

    private float stopAttachmentFollow() {
        final float raw = Float.isNaN(rawAttachmentHeaderTop) ? sheetMetrics.sheetTop : rawAttachmentHeaderTop;
        rawAttachmentHeaderTop = Float.NaN;
        attachmentFollowOwner = null;
        attachmentFollowList = null;
        return raw;
    }

    private void releaseMediaHeaderDrag() {
        stopAttachmentFollow();
        sharedListBodyOwner = null;
        sharedListBodyReturningFromFullscreen = sharedListBodyCanResize = false;
        attachmentHeaderCandidate = attachmentHeaderDragging = galleryBodyDragCandidate = galleryListReachedBoundary = false;
        oriGramEmptyHeaderTap = false;
        if (mediaHeaderVelocity != null) {
            mediaHeaderVelocity.recycle();
            mediaHeaderVelocity = null;
        }
    }

    private boolean isOriGramGalleryDragTarget(View target) {
        return usesSharedAttachmentSheet() && currentAttachLayout == photoLayout
                && photoLayout != null && !photoLayout.cameraOpened && nextAttachLayout == null
                && !oriGramAttachmentMinimized && !oriGramChatKeyboardMode
                && !isKeyboardUp() && !isKeyboardAnimating()
                && simpleActionBar != null && !simpleActionBar.isSearchFieldVisible()
                && (headerMenuOverlay == null || headerMenuOverlay.getVisibility() != View.VISIBLE)
                && photoLayout.gridView == target;
    }

    private boolean galleryCanResizeFromList(AttachSheetMetrics m) {
        return manualMediaTop < 0f || galleryListControlsHeight || m.sheetTop <= m.insetTop + dp(1);
    }

    private boolean isGalleryAtScrollStart(RecyclerView list) {
        if (!list.canScrollVertically(-1)) return true;
        final RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(0);
        if (first == null) return false;
        if (manualMediaTop < 0f) {
            // Let RecyclerView drive the entire automatic range, including
            // the newly extended part below its former opening position.
            return first.itemView.getTop() >= list.getPaddingTop() - dp(2);
        }
        if (!(list.getLayoutParams() instanceof FrameLayout.LayoutParams)) return false;
        // The manually translated grid stops its first row before its native
        // padding boundary, so RecyclerView.canScrollVertically can still be true.
        final int additionalTop = -((FrameLayout.LayoutParams) list.getLayoutParams()).topMargin;
        return first.itemView.getTop() >= Math.min(list.getPaddingTop(),
                getManualMediaFirstRowLimit(photoLayout, additionalTop)) - dp(2);
    }

    /** Gallery events are delivered directly by the thumbnail grid, not inferred from header hit testing. */
    boolean onOriGramGalleryGesture(ChatAttachAlertPhotoLayout layout, MotionEvent event,
                                     java.util.function.Consumer<MotionEvent> cancelGrid) {
        if (layout != photoLayout) return false;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // A real header candidate must never become a list gesture just
            // because the transparent grid also received the DOWN.
            if (attachmentHeaderCandidate && !galleryBodyDragCandidate) return false;
            if (!isOriGramGalleryDragTarget(layout.gridView) || !galleryCanResizeFromList(sheetMetrics)) return false;
        } else if (!galleryBodyDragCandidate) return false;
        return onAttachmentHeaderGesture(event, cancelGrid, true);
    }

    /** The real RecyclerView owns the scroll until it reaches its lower edge.
     * Beyond that edge, the same header physics own the gesture and the handle. */
    private final SharedListHeight locationBodyHeight = new SharedListHeight() {
        @Override public boolean isHeightLocked() { return locationHeightLocked; }
        @Override public boolean hasManualHeight() { return manualLocationTop >= 0f; }
        @Override public void toggleHeightMode() { toggleLocationHeightMode(); }
        @Override public void beginHeaderResize(float top) {
            if (locationLayout == null) return;
            locationLayout.cancelAutomaticSheetHeightRestore();
            final RecyclerView list = locationLayout.getKeyboardList();
            if (list != null) list.stopScroll();
            setAttachmentHeaderTop(top);
        }
        @Override public void resizeHeader(float top) { setAttachmentHeaderTop(top); }
        @Override public void finishHeaderResize() {
            if (!locationHeightLocked) restoreAutomaticLocationHeight(sheetMetrics.sheetTop);
        }
    };

    private SharedListHeight getBodyHeightOwner(AttachAlertLayout owner) {
        return owner == locationLayout ? locationBodyHeight : (SharedListHeight) owner;
    }

    public boolean onOriGramSharedListGesture(AttachAlertLayout owner, RecyclerView list,
                                      MotionEvent event, java.util.function.Consumer<MotionEvent> cancelList,
                                      boolean returningFromFullscreen, int firstRow) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (attachmentHeaderCandidate || currentAttachLayout != owner || nextAttachLayout != null
                    || !usesSharedAttachmentSheet()
                    || !(isSharedListAttachment(owner) || owner == locationLayout && isOriGramLocationMotion())
                    || owner.getKeyboardList() != list || simpleActionBar == null
                    || simpleActionBar.isSearchFieldVisible() || isKeyboardUp() || isKeyboardAnimating()
                    || oriGramChatKeyboardMode || owner.isOwnEmojiPanelVisible()
                    || headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE) return false;
            releaseMediaHeaderDrag();
            final SharedListHeight height = getBodyHeightOwner(owner);
            if (mediaHeaderFling != null) {
                stopMediaHeaderFling();
                settleSharedListHeader(height, clampManualTop(sheetMetrics.sheetTop, sheetMetrics, owner == locationLayout));
            }
            computeSheetMetrics();
            attachmentGestureMayDismiss = startsAtAttachmentMinimum(owner == locationLayout);
            sharedListBodyOwner = owner;
            sharedListBodyReturningFromFullscreen = returningFromFullscreen;
            sharedListBodyCanResize = !height.isHeightLocked();
            mediaHeaderStartX = event.getRawX();
            mediaHeaderStartY = mediaHeaderY = event.getRawY();
            mediaHeaderVelocity = VelocityTracker.obtain();
            mediaHeaderVelocity.addMovement(event);
            return false;
        }
        if (sharedListBodyOwner != owner) return false;
        final SharedListHeight height = getBodyHeightOwner(owner);
        final boolean location = owner == locationLayout;
        if (currentAttachLayout != owner || nextAttachLayout != null || isDismissed()
                || isKeyboardUp() || isKeyboardAnimating() || owner.isOwnEmojiPanelVisible()
                || simpleActionBar.isSearchFieldVisible()) {
            if (attachmentHeaderDragging && currentAttachLayout == owner && nextAttachLayout == null && !isDismissed()) {
                settleSharedListHeader(height, clampManualTop(sheetMetrics.sheetTop, sheetMetrics, location));
            }
            releaseMediaHeaderDrag();
            return false;
        }
        if (mediaHeaderVelocity != null) mediaHeaderVelocity.addMovement(event);
        final float rawY = event.getRawY();
        final float totalY = rawY - mediaHeaderStartY;
        final float dx = Math.abs(event.getRawX() - mediaHeaderStartX);
        final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        final float step = rawY - mediaHeaderY;
        mediaHeaderY = rawY;
        if (action == MotionEvent.ACTION_MOVE) {
            if (!attachmentHeaderDragging) {
                if (dx > slop && dx >= Math.abs(totalY)) {
                    releaseMediaHeaderDrag();
                    return false;
                }
                // A short article may have no forward scroll range. Let the same
                // shared body solver expand it instead of requiring a header drag.
                final boolean expandArticle = owner instanceof ChatAttachAlertRichLayout
                        && totalY < -slop && -totalY > dx && step < 0f && !list.canScrollVertically(1)
                        && sheetMetrics.sheetTop > sheetMetrics.insetTop + dp(1);
                if (!sharedListBodyCanResize || sharedListBodyReturningFromFullscreen
                        || !expandArticle && (totalY <= slop || totalY <= dx || step <= 0f)) return false;
                computeSheetMetrics();
                final RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(firstRow);
                final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, location);
                if (!expandArticle && (first == null || (sheetMetrics.sheetTop < minimumTop - dp(2)
                        && list.canScrollVertically(-1) && first.itemView.getTop() < list.getPaddingTop() - dp(2)))) {
                    return false;
                }
                attachmentHeaderDragging = true;
                final MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                cancelList.accept(cancel);
                cancel.recycle();
                stopMediaHeaderFling();
                finishOpenAnimationNow();
                height.beginHeaderResize(sheetMetrics.sheetTop);
                beginAttachmentFollow(location ? null : height);
                list.requestDisallowInterceptTouchEvent(true);
            }
            if (location) {
                moveAttachmentHeader(-step);
            } else if (attachmentFollowOwner == owner && !Float.isNaN(rawAttachmentHeaderTop)) {
                rawAttachmentHeaderTop = Math.max(sheetMetrics.insetTop, Math.min(rawAttachmentHeaderTop + step,
                        attachmentGestureMaximumTop(false)));
                updateAttachmentDragTop();
            } else {
                height.resizeHeader(Math.min(attachmentGestureMaximumTop(false), sheetMetrics.sheetTop + step));
                computeSheetMetrics();
                containerView.invalidate();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            final boolean released = action == MotionEvent.ACTION_UP;
            float velocity = 0f;
            if (released && mediaHeaderVelocity != null) {
                mediaHeaderVelocity.computeCurrentVelocity(1000, ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity());
                velocity = mediaHeaderVelocity.getYVelocity();
            }
            final boolean handled = attachmentHeaderDragging;
            final float rawTop = stopAttachmentFollow();
            // Keep the map's overshoot alive until the shared release solver has read it.
            if (handled && location && Math.max(rawTop, sheetMetrics.sheetTop) > clampManualTop(Float.MAX_VALUE, sheetMetrics, true)) {
                galleryMinimumSnapBack = true;
            }
            releaseMediaHeaderDrag();
            if (handled) finishListHeaderResize(height, released, velocity, rawTop);
            else if (list.getScrollState() == RecyclerView.SCROLL_STATE_IDLE) onOriGramAttachmentListIdle(owner, list);
            return handled;
        }
        return attachmentHeaderDragging;
    }

    private boolean isSharedAttachmentScrollTarget(View target) {
        return usesSharedAttachmentSheet() && nextAttachLayout == null
                && isSharedListAttachment(currentAttachLayout)
                && currentAttachLayout.getKeyboardList() == target;
    }

    /** Complete a list drag in the same height mode as the gallery. Fullscreen releases the lock. */
    private void settleSharedListHeader(SharedListHeight list, float top) {
        list.resizeHeader(top);
        if (top <= sheetMetrics.insetTop + .5f && list.isHeightLocked()) {
            list.toggleHeightMode();
        } else {
            list.finishHeaderResize();
        }
        computeSheetMetrics();
        containerView.invalidate();
    }

    private boolean dismissSharedListFromHeader(float edgeSpeed) {
        if ((currentAttachLayout instanceof ChatAttachAlertPollLayout || currentAttachLayout instanceof ChatAttachAlertContactsLayout
                || currentAttachLayout instanceof ChatAttachAlertDocumentLayout || currentAttachLayout instanceof ChatAttachAlertAudioLayout
                || currentAttachLayout instanceof ChatAttachAlertLocationLayout)
                && saveOriGramChatMediaDraft()) return true;
        if (currentAttachLayout instanceof ChatAttachAlertPollLayout
                && !((ChatAttachAlertPollLayout) currentAttachLayout).confirmHeaderDismiss()
                || currentAttachLayout instanceof ChatAttachAlertRichLayout
                && !((ChatAttachAlertRichLayout) currentAttachLayout).confirmHeaderDismiss()) {
            return false;
        }
        closingBelowAttachmentMinimum = true;
        inertialAttachmentExitSpeed = edgeSpeed;
        dismiss();
        if (isDismissed()) return true;
        closingBelowAttachmentMinimum = false;
        inertialAttachmentExitSpeed = 0f;
        return false;
    }

    private void finishListHeaderResize(SharedListHeight contacts, boolean released, float velocity) {
        finishListHeaderResize(contacts, released, velocity, Float.NaN);
    }

    private void finishListHeaderResize(SharedListHeight contacts, boolean released, float velocity, float rawTop) {
        final AttachAlertLayout owner = currentAttachLayout;
        final boolean location = owner == locationLayout;
        computeSheetMetrics();
        final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, location);
        final float from = sheetMetrics.sheetTop;
        final float decisionTop = released && !Float.isNaN(rawTop) ? rawTop : from;
        // A reversed fling cancels the exit even if the raw edge is still beyond it.
        final boolean returningUp = released && velocity <= -dp(100);
        final boolean pastThreshold = released && !returningUp && attachmentGestureMayDismiss
                && decisionTop >= minimumTop + dp(32);
        if (pastThreshold && dismissSharedListFromHeader(velocity > dp(100) ? attachmentReleaseSpeed(velocity) : 0f)) {
            galleryMinimumSnapBack = false;
            return;
        }
        final float fullTop = clampManualTop(-Float.MAX_VALUE, sheetMetrics, location);
        final boolean overshot = decisionTop > minimumTop + .5f || from > minimumTop + .5f;
        final boolean elasticReturn = decisionTop > minimumTop + .5f && !returningUp;
        final float travel = released && !elasticReturn
                ? OriGramSheetMotion.attachmentTravel(velocity,
                        Math.max(minimumTop, decisionTop) - fullTop) : 0f;
        final float projected = clampManualTop(decisionTop + travel, sheetMetrics, location);
        final float target = elasticReturn ? minimumTop : galleryFullscreenLandingTop(projected, sheetMetrics);
        if (Math.abs(from - target) <= .5f) {
            galleryMinimumSnapBack = false;
            settleSharedListHeader(contacts, target);
            return;
        }
        // Free deceleration with a fullscreen threshold and an elastic lower limit.
        stopMediaHeaderFling();
        galleryMinimumSnapBack = location && overshot;
        final ValueAnimator animator = ValueAnimator.ofFloat(from, target);
        mediaHeaderFling = animator;
        final boolean fullscreenTransition = hasFullscreenChromeMorph()
                && (target <= fullTop + .5f || from <= fullTop + .5f);
        final int duration = travel == 0f ? 180
                : OriGramSheetMotion.attachmentFlingDuration(Math.abs(target - from), velocity);
        animator.setDuration(fullscreenTransition ? Math.max(280, duration) : duration);
        animator.setInterpolator(fullscreenTransition ? CubicBezierInterpolator.EASE_BOTH
                : new android.view.animation.DecelerateInterpolator(1.5f));
        animator.addUpdateListener(animation -> {
            if (mediaHeaderFling != animator || currentAttachLayout != owner || nextAttachLayout != null) return;
            contacts.resizeHeader((Float) animation.getAnimatedValue());
            computeSheetMetrics();
            containerView.invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (mediaHeaderFling != animator) return;
                mediaHeaderFling = null;
                galleryMinimumSnapBack = false;
                if (currentAttachLayout == owner && nextAttachLayout == null && !isDismissed()) {
                    settleSharedListHeader(contacts, target);
                }
            }
        });
        animator.start();
    }

    /** Buttons keep taps; only a vertical drag past touch slop takes over the whole header. */
    private boolean onListHeaderGesture(MotionEvent event, java.util.function.Consumer<MotionEvent> cancelChild) {
        final SharedListHeight contacts = (SharedListHeight) currentAttachLayout;
        final boolean searching = sharedSearchOwner == currentAttachLayout;
        if (nextAttachLayout != null || simpleActionBar == null || simpleActionBar.isSearchFieldVisible() && !searching
                || currentAttachLayout instanceof ChatAttachAlertPollLayout
                    && (isKeyboardUp() || isKeyboardAnimating() || currentAttachLayout.isOwnEmojiPanelVisible())
                || currentAttachLayout instanceof ChatAttachAlertRichLayout
                    && (isKeyboardUp() || isKeyboardAnimating() || ((ChatAttachAlertRichLayout) currentAttachLayout).isArticleInputPanelVisible())
                || oriGramChatKeyboardMode || headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE) {
            if (attachmentHeaderDragging && !searching) {
                contacts.resizeHeader(clampManualTop(sheetMetrics.sheetTop, sheetMetrics, false));
                contacts.finishHeaderResize();
            }
            releaseMediaHeaderDrag();
            oriGramLastHeaderTap = 0L;
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                releaseMediaHeaderDrag();
                computeSheetMetrics();
                attachmentGestureMayDismiss = startsAtAttachmentMinimum(false);
                oriGramEmptyHeaderTap = isEmptyGalleryHeader(event.getX(), event.getY());
                attachmentHeaderCandidate = event.getX() >= sheetMetrics.columnLeft
                        && event.getX() <= sheetMetrics.columnRight && event.getY() >= sheetMetrics.sheetTop
                        && event.getY() <= sheetMetrics.headerRowTop + sheetMetrics.headerRowHeight;
                mediaHeaderStartX = event.getRawX();
                mediaHeaderY = mediaHeaderStartY = event.getRawY();
                if (attachmentHeaderCandidate) {
                    if (mediaHeaderFling != null) {
                        stopMediaHeaderFling();
                        if (!searching) settleSharedListHeader(contacts, clampManualTop(sheetMetrics.sheetTop, sheetMetrics, false));
                    }
                    mediaHeaderVelocity = VelocityTracker.obtain();
                    mediaHeaderVelocity.addMovement(event);
                }
                if (!oriGramEmptyHeaderTap) oriGramLastHeaderTap = 0L;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!attachmentHeaderCandidate) return false;
                if (mediaHeaderVelocity != null) mediaHeaderVelocity.addMovement(event);
                final float dx = Math.abs(event.getRawX() - mediaHeaderStartX);
                final float dy = event.getRawY() - mediaHeaderStartY;
                final int touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (dx > touchSlop || Math.abs(dy) > touchSlop) {
                    oriGramEmptyHeaderTap = false;
                    oriGramLastHeaderTap = 0L;
                }
                if (!attachmentHeaderDragging) {
                    // Once horizontal intent wins, the list/header can never steal that gesture back.
                    if (dx > touchSlop && dx >= Math.abs(dy)) {
                        releaseMediaHeaderDrag();
                        return false;
                    }
                    if (Math.abs(dy) <= touchSlop || Math.abs(dy) <= dx) return false;
                    if (!searching && ignoreUpwardFullscreenResize(dy)) {
                        mediaHeaderStartY = mediaHeaderY = event.getRawY();
                        return false;
                    }
                    attachmentHeaderDragging = true;
                    final MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    cancelChild.accept(cancel);
                    cancel.recycle();
                    stopMediaHeaderFling();
                    finishOpenAnimationNow();
                    if (!searching) {
                        contacts.beginHeaderResize(sheetMetrics.sheetTop);
                        beginAttachmentFollow(contacts);
                    }
                }
                final float step = event.getRawY() - mediaHeaderY;
                final float target = sheetMetrics.sheetTop + step;
                if (searching) {
                    final float obstruction = Math.max(sheetMetrics.insetBottom, getLastKeyboardObstruction());
                    final float max = Math.min(clampManualTop(Float.MAX_VALUE, sheetMetrics, false),
                            sheetMetrics.containerHeight - obstruction - sheetMetrics.headerRowHeight - dp(11));
                    sharedSearchHighestTop = Math.max(sheetMetrics.insetTop, Math.min(target, max));
                } else if (attachmentFollowOwner == currentAttachLayout && !Float.isNaN(rawAttachmentHeaderTop)) {
                    rawAttachmentHeaderTop = Math.max(sheetMetrics.insetTop, Math.min(rawAttachmentHeaderTop + step,
                            attachmentGestureMaximumTop(false)));
                    updateAttachmentDragTop();
                } else {
                    contacts.resizeHeader(Math.min(attachmentGestureMaximumTop(false), target));
                }
                mediaHeaderY = event.getRawY();
                computeSheetMetrics();
                containerView.invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (attachmentHeaderDragging) {
                    float velocity = 0f;
                    if (mediaHeaderVelocity != null) {
                        mediaHeaderVelocity.addMovement(event);
                        mediaHeaderVelocity.computeCurrentVelocity(1000);
                        velocity = mediaHeaderVelocity.getYVelocity();
                    }
                    final float rawTop = stopAttachmentFollow();
                    releaseMediaHeaderDrag();
                    if (!searching) finishListHeaderResize(contacts, true, velocity, rawTop);
                    return true;
                }
                releaseMediaHeaderDrag();
                return false;
            case MotionEvent.ACTION_CANCEL:
                final boolean wasDragging = attachmentHeaderDragging;
                oriGramLastHeaderTap = 0L;
                releaseMediaHeaderDrag();
                if (wasDragging && !searching) finishListHeaderResize(contacts, false, 0f);
                return wasDragging;
            default:
                return false;
        }
    }

    private boolean onAttachmentHeaderGesture(MotionEvent event, java.util.function.Consumer<MotionEvent> cancelChild, boolean fromGallery) {
        if (event != null && !fromGallery && usesSharedAttachmentSheet() && isSharedListAttachment(currentAttachLayout)) {
            return onListHeaderGesture(event, cancelChild);
        }
        if (event == null || currentAttachLayout == null
                || !(currentAttachLayout == locationLayout || usesUnifiedMediaSheet(currentAttachLayout))
                || nextAttachLayout != null || photoLayout != null && photoLayout.cameraOpened
                || isFullscreenGalleryOwner() && (isKeyboardUp() || isKeyboardAnimating() || keyboardMetrics.bottomPanelShift > 0)
                || simpleActionBar == null
                || (currentAttachLayout != locationLayout && simpleActionBar.isSearchFieldVisible())
                || headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE) {
            releaseMediaHeaderDrag();
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelGalleryListFling();
                releaseMediaHeaderDrag();
                computeSheetMetrics();
                final AttachSheetMetrics m = sheetMetrics;
                attachmentGestureMayDismiss = startsAtAttachmentMinimum(currentAttachLayout == locationLayout);
                final boolean withinSheet = event.getX() >= m.columnLeft && event.getX() <= m.columnRight
                        && event.getY() >= m.sheetTop;
                galleryBodyDragCandidate = fromGallery;
                if (!fromGallery && withinSheet && event.getY() <= m.headerRowTop + m.headerRowHeight) {
                    galleryReturnStopsAtMinimum = false;
                    OriGramSnowEngine.shedSurfaceCap(containerView);
                    oriGramEmptyHeaderTap = isEmptyGalleryHeader(event.getX(), event.getY());
                    if (!oriGramEmptyHeaderTap) oriGramLastHeaderTap = 0L;
                } else {
                    oriGramLastHeaderTap = 0L;
                }
                final boolean onLocationSearchField = currentAttachLayout == locationLayout
                        && locationSearchActive && locationLayout.isSearchFieldResizeRegion(event);
                attachmentHeaderCandidate = fromGallery || onLocationSearchField || withinSheet && (
                        event.getY() <= m.headerRowTop + m.headerRowHeight
                        || currentAttachLayout == locationLayout && !locationLayout.shouldStopBodyReturnAtFullscreen()
                                && locationLayout.isSheetResizeRegion(
                                event.getX() - locationLayout.getX(), event.getY() - locationLayout.getY()));
                if (attachmentHeaderCandidate) {
                    oriGramHeaderGestureStartTop = currentAttachLayout == photoLayout
                            ? getGalleryRestorableTop(m.sheetTop, m) : m.sheetTop;
                    oriGramHeaderGestureStartAutomatic = currentAttachLayout == photoLayout
                            && getGalleryRestorableAutomatic(oriGramHeaderGestureStartTop, m);
                    stopMediaHeaderFling();
                    mediaHeaderStartX = event.getRawX();
                    mediaHeaderY = mediaHeaderStartY = event.getRawY();
                    mediaHeaderVelocity = VelocityTracker.obtain();
                    mediaHeaderVelocity.addMovement(event);
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!attachmentHeaderCandidate) return false;
                if (galleryBodyDragCandidate && !attachmentHeaderDragging) computeSheetMetrics();
                mediaHeaderVelocity.addMovement(event);
                if (!attachmentHeaderDragging) {
                    final float dy = event.getRawY() - mediaHeaderStartY;
                    final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                    final float dx = Math.abs(event.getRawX() - mediaHeaderStartX);
                    if (dx > slop || Math.abs(dy) > slop) {
                        oriGramEmptyHeaderTap = false;
                        oriGramLastHeaderTap = 0L;
                    }
                    if (galleryBodyDragCandidate) {
                        if (dx > slop && dx >= Math.abs(dy)) {
                            releaseMediaHeaderDrag();
                            return false;
                        }
                        final RecyclerView galleryList = photoLayout.gridView;
                        final float step = event.getRawY() - mediaHeaderY;
                        final boolean lift = step < 0f && manualMediaTop >= 0f
                                && galleryListControlsHeight && sheetMetrics.sheetTop > sheetMetrics.insetTop + .5f;
                        // In native automatic mode the opening spacer already
                        // covers fullscreen down to the minimum. Only take over
                        // at its real end, not at the fullscreen first row.
                        final boolean lower = step > 0f && galleryList != null && !galleryReturnStopsAtMinimum
                                && (isGalleryAtScrollStart(galleryList)
                                || manualMediaTop >= 0f && (galleryListReachedBoundary
                                || sheetMetrics.sheetTop <= sheetMetrics.insetTop + dp(1)
                                && isGalleryAtFullscreenListStart(galleryList)));
                        if (step < 0f) galleryListReachedBoundary = false;
                        if (galleryList == null || !isOriGramGalleryDragTarget(galleryList)
                                || !galleryCanResizeFromList(sheetMetrics)
                                || Math.abs(dy) <= slop || !(lift || lower)) {
                            mediaHeaderY = event.getRawY();
                            return false;
                        }
                        oriGramHeaderGestureStartTop = getGalleryRestorableTop(sheetMetrics.sheetTop, sheetMetrics);
                        oriGramHeaderGestureStartAutomatic = true;
                        galleryListControlsHeight = true;
                    } else {
                        if (dx > slop && dx >= Math.abs(dy)) {
                            releaseMediaHeaderDrag();
                            return false;
                        }
                        if (Math.abs(dy) <= slop || Math.abs(dy) <= dx) return false;
                        if (!locationSearchActive && ignoreUpwardFullscreenResize(dy)) {
                            mediaHeaderStartY = mediaHeaderY = event.getRawY();
                            return false;
                        }
                        if (currentAttachLayout == photoLayout)
                            galleryListControlsHeight = true;
                    }
                    attachmentHeaderDragging = true;
                    galleryListReachedBoundary = false;
                    if (currentAttachLayout == locationLayout) locationLayout.cancelAutomaticSheetHeightRestore();
                    if (currentAttachLayout == locationLayout && locationSearchActive) {
                        manualLocationTop = sheetMetrics.sheetTop;
                        locationSearchManualResize = true;
                    }
                    if (locationSearchReturnAnimator != null) {
                        manualLocationTop = sheetMetrics.sheetTop;
                        locationSearchTop = locationSearchHighestTop = -1f;
                        cancelLocationSearchReturn();
                    }
                    if (oriGramChatKeyboardMode) {
                        // Start the drag from the header the finger actually
                        // grabbed, not from its saved, pre-keyboard height.
                        final float visibleTop = sheetMetrics.sheetTop;
                        setAttachmentHeaderTop(visibleTop);
                        finishOriGramChatKeyboard(true);
                    }
                    final MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    cancelChild.accept(cancel);
                    cancel.recycle();
                    finishOpenAnimationNow();
                    final RecyclerView list = currentAttachLayout.getKeyboardList();
                    if (list != null) list.stopScroll();
                    if (galleryBodyDragCandidate && currentAttachLayout == photoLayout) {
                        setAttachmentHeaderTop(sheetMetrics.sheetTop);
                        beginAttachmentFollow(null);
                    } else if (!galleryBodyDragCandidate && usesSharedAttachmentSheet()) {
                        beginAttachmentFollow(null);
                    }
                }
                final float delta = mediaHeaderY - event.getRawY();
                if (galleryBodyDragCandidate && currentAttachLayout == photoLayout) {
                    final RecyclerView list = photoLayout.getKeyboardList();
                    final float rawEdge = Float.isNaN(rawAttachmentHeaderTop) ? sheetMetrics.sheetTop : rawAttachmentHeaderTop;
                    final float room = Math.max(0f, rawEdge - sheetMetrics.insetTop);
                    if (delta > 0f && delta > room) {
                        if (room > .01f) moveAttachmentHeader(room);
                        if (list != null) list.scrollBy(0, Math.round(delta - room));
                    } else if (delta < 0f && room <= .5f && list != null && !isGalleryAtScrollStart(list)) {
                        list.scrollBy(0, Math.round(delta));
                    } else {
                        moveAttachmentHeader(delta);
                    }
                } else {
                    moveAttachmentHeader(delta);
                }
                mediaHeaderY = event.getRawY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                final boolean handled = attachmentHeaderDragging;
                final float rawTop = stopAttachmentFollow();
                final boolean released = event.getActionMasked() == MotionEvent.ACTION_UP;
                final float decisionTop = released ? rawTop : sheetMetrics.sheetTop;
                float releaseVelocity = 0f;
                if (handled && released && mediaHeaderVelocity != null) {
                    mediaHeaderVelocity.addMovement(event);
                    mediaHeaderVelocity.computeCurrentVelocity(1000,
                            ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity());
                    releaseVelocity = -mediaHeaderVelocity.getYVelocity();
                }
                // Resolve upward momentum before the position-based exit or minimization.
                final boolean returningFromExit = released && releaseVelocity >= dp(100);
                // Native list gestures settle only when scrolling (including inertia) is idle.
                if (handled && usesSharedAttachmentSheet() && !returningFromExit) {
                    final float minimumTop = clampManualTop(Float.MAX_VALUE, sheetMetrics, currentAttachLayout == locationLayout);
                    final boolean up = event.getActionMasked() == MotionEvent.ACTION_UP;
                    final boolean emptyGallery = currentAttachLayout == photoLayout && photoLayout != null
                            && photoLayout.getSelectedItemsCount() == 0;
                    final boolean gallery = currentAttachLayout == photoLayout;
                    // Overshooting the lower limit is elastic; only a clear
                    // crossing of the dismissal threshold closes or minimizes.
                    if (gallery && decisionTop > minimumTop + .5f
                            && (!up || !attachmentGestureMayDismiss || decisionTop < minimumTop + dp(32))) {
                        // Start while dragging is still true so the first
                        // overshot frame is not clamped before animation.
                        snapGalleryToMinimum(minimumTop);
                        releaseMediaHeaderDrag();
                        return true;
                    }
                    if (up && attachmentGestureMayDismiss && emptyGallery && decisionTop >= minimumTop + dp(32)) {
                        closingBelowAttachmentMinimum = true;
                        releaseMediaHeaderDrag();
                        dismiss();
                        if (!isDismissed()) {
                            closingBelowAttachmentMinimum = false;
                            setAttachmentHeaderTop(Math.min(minimumTop, sheetMetrics.sheetTop));
                        }
                        return true;
                    }
                    if (up && attachmentGestureMayDismiss && canMinimizeOriGramGallery()
                            && decisionTop >= minimumTop + dp(32)) {
                        final float previousTop = oriGramHeaderGestureStartTop;
                        releaseMediaHeaderDrag();
                        minimizeOriGramGallery(previousTop);
                        return true;
                    }
                    if (currentAttachLayout == locationLayout && decisionTop > minimumTop + .5f
                            && (!up || !attachmentGestureMayDismiss || decisionTop < minimumTop + dp(32))) {
                        snapLocationToMinimum(minimumTop);
                        releaseMediaHeaderDrag();
                        return true;
                    }
                    if (decisionTop > minimumTop + .5f) {
                        final boolean close = up && attachmentGestureMayDismiss && decisionTop >= minimumTop + dp(32);
                        closingBelowAttachmentMinimum = close;
                        releaseMediaHeaderDrag();
                        if (close) dismiss();
                        if (!close || !isDismissed()) {
                            closingBelowAttachmentMinimum = false;
                            setAttachmentHeaderTop(minimumTop);
                        }
                        return true;
                    }
                }
                if (handled && released && mediaHeaderVelocity != null) {
                    final float vy = releaseVelocity;
                    final AttachAlertLayout owner = currentAttachLayout;
                    final float from = sheetMetrics.sheetTop;
                    final float min = clampManualTop(-Float.MAX_VALUE, sheetMetrics, owner == locationLayout);
                    final float max = owner == locationLayout && locationSearchActive
                            ? getLocationSearchResizeMaxTop(sheetMetrics)
                            : clampManualTop(Float.MAX_VALUE, sheetMetrics, owner == locationLayout);
                    final float travel = OriGramSheetMotion.attachmentTravel(vy, Math.max(max, decisionTop) - min);
                    final boolean gallery = owner == photoLayout && usesSharedAttachmentSheet();
                    final boolean automaticGalleryDrag = gallery && galleryListControlsHeight;
                    final boolean locationMotion = isOriGramLocationMotion();
                    final float projected = Math.min(max, clampManualTop(decisionTop - travel, sheetMetrics, owner == locationLayout));
                    final float to = gallery || locationMotion ? galleryFullscreenLandingTop(projected, sheetMetrics) : projected;
                    if (galleryBodyDragCandidate && owner == photoLayout && from <= min + .5f && vy > dp(100)) {
                        unlockGalleryAtFullHeight();
                        final RecyclerView list = photoLayout.getKeyboardList();
                        if (list != null) list.fling(0, Math.round(vy));
                    } else if (Math.abs(to - from) > .5f) {
                        // Do not clamp the first returning frame to the minimum height.
                        galleryMinimumSnapBack = from > max + .5f;
                        mediaHeaderFling = ValueAnimator.ofFloat(from, to);
                        final boolean fullscreenTransition = hasFullscreenChromeMorph()
                                && (to <= min + .5f || from <= min + .5f);
                        final int duration = OriGramSheetMotion.attachmentFlingDuration(Math.abs(to - from), vy);
                        mediaHeaderFling.setDuration(fullscreenTransition ? Math.max(280, duration) : duration);
                        mediaHeaderFling.setInterpolator(fullscreenTransition ? CubicBezierInterpolator.EASE_BOTH
                                : new android.view.animation.DecelerateInterpolator(1.5f));
                        mediaHeaderFling.addUpdateListener(animation -> {
                            if (currentAttachLayout != owner || nextAttachLayout != null) return;
                            final float top = (Float) animation.getAnimatedValue();
                            setAttachmentHeaderTop(top);
                        });
                        mediaHeaderFling.addListener(new AnimatorListenerAdapter() {
                            @Override public void onAnimationEnd(Animator animation) {
                                if (mediaHeaderFling != animation) return;
                                mediaHeaderFling = null;
                                galleryMinimumSnapBack = false;
                                if (attachmentHeaderDragging || currentAttachLayout != owner
                                        || nextAttachLayout != null || isDismissed()) return;
                                if (owner == locationLayout && locationMotion && !locationHeightLocked) {
                                    restoreAutomaticLocationHeight(to);
                                } else if (owner == photoLayout && (automaticGalleryDrag || to <= min + .5f)) {
                                    if (automaticGalleryDrag) {
                                        finishOriGramGalleryRestore(to, true);
                                    } else {
                                        unlockGalleryAtFullHeight();
                                    }
                                }
                            }
                        });
                        mediaHeaderFling.start();
                    } else if (owner == locationLayout && locationMotion && !locationHeightLocked) {
                        restoreAutomaticLocationHeight(from);
                    } else if (owner == photoLayout) {
                        if (automaticGalleryDrag) {
                            finishOriGramGalleryRestore(from, true);
                        } else {
                            unlockGalleryAtFullHeight();
                        }
                    }
                }
                if (handled && !released && currentAttachLayout == photoLayout
                        && usesSharedAttachmentSheet()) {
                    final float target = galleryFullscreenLandingTop(clampManualTop(rawTop, sheetMetrics, false), sheetMetrics);
                    if (Math.abs(target - sheetMetrics.sheetTop) > .5f) snapGalleryToEdge(target);
                }
                releaseMediaHeaderDrag();
                if (handled && event.getActionMasked() == MotionEvent.ACTION_CANCEL
                        && currentAttachLayout == locationLayout && !locationHeightLocked) {
                    restoreAutomaticLocationHeight(sheetMetrics.sheetTop);
                }
                return handled;
            default:
                return attachmentHeaderDragging;
        }
    }

    /** Gram and Rich keep the old ActionBar: their header row is that bar's own height, which reads the display. */
    public int getLegacyHeaderRowHeight() {
        return ActionBar.getCurrentActionBarHeight();
    }

    /** The half state's band above the content: the handle's room, or the header's row with the half title. */
    private float getHalfBand() {
        return AndroidUtilities.lerp(dp(13), getHalfBandHeight(), halfShown);
    }

    /**
     * The height of the half state's band with a title. The header's row starts dp(1) above the edge and its pill
     * (46 dp, centred in the row) is dp(6) from the column's side (SimpleActionBar); the content starts dp(11) under the
     * band (see updateLayout). The pill keeps the same gap to the content under it as to the column's side.
     */
    private int getHalfBandHeight() {
        return getHeaderRowHeight() / 2 - dp(1) + dp(23) + dp(6) - dp(11);
    }

    public SimpleActionBarMenu getHeaderMenu() {
        return simpleActionBar.createMenu();
    }

    /** The shown layout's header spec changed: the header follows it. */
    public void invalidateHeaderSpec() {
        applyHeaderSpec(true);
    }

    /**
     * Writes the header from the owner's spec: the current layout, during a switch the next one once the header is
     * hidden. The title is the half title while the header is less than half pinned, the pinned title after.
     */
    private void applyHeaderSpec(boolean animated) {
        if (simpleActionBar == null || header == null || currentAttachLayout == null) {
            return;
        }
        final AttachAlertLayout owner = nextAttachLayout != null && header.getAlpha() == 0 ? nextAttachLayout : currentAttachLayout;
        final HeaderSpec spec = owner.getHeaderSpec();
        if (owner == photoLayout && useOriGramBottomGalleryActions()) {
            spec.camera = false;
            spec.more = false;
        }
        updateOriGramBottomPickerActions();
        final boolean locationCapsules = owner instanceof ChatAttachAlertLocationLayout;
        simpleActionBar.setFlatSheetHeader(locationCapsules || isSharedListAttachment(owner) || usesUnifiedMediaSheet(owner));
        // A map shares the same flat-to-glass header morph as the gallery.
        // The title needs a capsule even without a clickable title menu.
        simpleActionBar.setPersistentTitleBackground(locationCapsules || isSharedListAttachment(owner));
        simpleActionBar.setOpaqueButtonBackgrounds(false);
        // the gallery and its preview share the list's place and both have a band: it stays, only its title changes
        final boolean ownerChanged = owner != appliedSpecOwner && !(appliedSpecOwner != null && sharesListPosition(owner, appliedSpecOwner));
        if (header.getAlpha() == 0 && halfShown > 0 && (spec.halfTitle == null || ownerChanged || !owner.usesSimpleHeader())) {
            // a band that goes away, or whose owner changes, keeps what it shows until it has faded out; the spec is
            // written then (see setHalfShown), or as soon as the header starts to show
            setHalfShown(false, animated);
            if (halfShown > 0) {
                return;
            }
        }
        if (appliedSpecOwner != owner) {
            final AttachAlertLayout old = appliedSpecOwner;
            appliedSpecOwner = owner;
            if (old != null) {
                old.onHeaderOwned(false);
            }
            owner.onHeaderOwned(true);
        }
        final boolean pinned = header.getAlpha() >= 0.5f;
        final CharSequence title = !pinned && spec.halfTitle != null ? spec.halfTitle : spec.title;
        final boolean half = !pinned && spec.halfTitle != null;
        final Runnable click = half ? spec.halfTitleClick : spec.titleClick;
        // the drop down (on glass) marks the title's menu (the albums); the half title's way to the preview and back
        // is plain text with its chevron
        final int titleArrow = click == null ? SimpleActionBar.TITLE_ARROW_NONE : half ? spec.halfTitleArrow : SimpleActionBar.TITLE_ARROW_MENU;
        if (!TextUtils.equals(title, appliedTitle)) {
            appliedTitle = title;
            if (animated && simpleActionBar.getAlpha() > 0) {
                // each title fades with its own chevron
                simpleActionBar.setTitleAnimated(title, titleArrow, !pinned, 150);
                appliedTitleArrow = titleArrow;
            } else {
                simpleActionBar.setTitle(title);
            }
        }
        if (click != appliedTitleClick || titleArrow != appliedTitleArrow) {
            appliedTitleClick = click;
            appliedTitleArrow = titleArrow;
            simpleActionBar.setTitleClickListener(click, titleArrow);
        }
        final boolean locationHeader = owner == locationLayout;
        // Keep the search layout's left inset stable while its field animates.
        final int backIcon = spec.camera ? R.drawable.camera : spec.backIcon != 0 ? spec.backIcon : R.drawable.ic_ab_back;
        appliedHeaderCamera = spec.camera;
        simpleActionBar.setFlatSheetBackButtonVisible(spec.camera || owner instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) owner).hasSharedFolderBack());
        if (oriGramGalleryHeaderCount != null) {
            final int count = owner == photoLayout && usesUnifiedMediaSheet(owner)
                    ? photoLayout.getSelectedItemsCount() : 0;
            final boolean showCount = count > 0;
            if (showCount) {
                final String countText = Integer.toString(count);
                if (!TextUtils.equals(oriGramGalleryHeaderCount.getText(), countText)) {
                    oriGramGalleryHeaderCount.setText(countText);
                }
                oriGramGalleryHeaderCount.setContentDescription(selectedTextView != null
                        ? selectedTextView.getText() : countText);
                oriGramGalleryHeaderCount.setClickable(true);
                oriGramGalleryHeaderCount.setTextColor(getThemedColor(forceDarkTheme
                        ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack));
            }
            oriGramGalleryHeaderCount.setVisibility(showCount ? View.VISIBLE : View.GONE);
            // The action bar measures the count and the album title as one pill.
        }
        simpleActionBar.getBackButton().setContentDescription(getString(spec.camera ? R.string.AccDescrInstantCamera : R.string.AccDescrGoBack));
        if (backIcon != appliedBackIcon || locationHeader && ownerChanged) {
            if (backIcon != 0 && appliedBackIcon != 0 && animated) {
                simpleActionBar.setBackButtonImageAnimated(backIcon);
            } else {
                simpleActionBar.setBackButtonImage(backIcon);
            }
            appliedBackIcon = backIcon;
        }
        headerMoreItem.setShown(spec.more, animated);
        headerMotionItem.setShown(spec.motion, animated);
        headerSearchItem.setShown(spec.search, animated);
        headerOptionsItem.setShown(spec.options, animated);
        if (spec.done) {
            if (simpleActionBar.getDoneButton() == null) {
                // the poll's "Create": a blue text button whatever the settings, always shown (dimmer until it can be done)
                simpleActionBar.createDoneButton(HEADER_DONE, spec.doneText != null ? spec.doneText : getString(R.string.Create), SimpleActionBarDoneButton.Style.ACCENT, SimpleActionBarDoneButton.Shape.TEXT);
                simpleActionBar.setDoneButtonCompact(1f - sheetMetrics.pin, getHalfBandHeight() - dp(7), dp(7));
            }
            simpleActionBar.getDoneButton().setActive(spec.doneEnabled, animated);
        } else {
            simpleActionBar.removeDoneButton();
        }
        setHalfShown(spec.halfTitle != null && owner.usesSimpleHeader(), animated);
    }

    private void setHalfShown(boolean show, boolean animated) {
        if (animatorHalfShown.getValue() == show && (animatorHalfShown.isAnimating() || animatorHalfShown.getFloatValue() == (show ? 1f : 0f))) {
            return;
        }
        final boolean animate = animated && containerView != null && containerView.isAttachedToWindow();
        // a set without animation is not the band's fade-out finishing: the caller writes the spec itself
        halfShownSilent = !animate;
        try {
            // a reversal goes on from where the band is
            animatorHalfShown.setValue(show, animate);
        } finally {
            halfShownSilent = false;
        }
    }

    /** The band's value changed (see animatorHalfShown). */
    private void onHalfShownChanged(float value) {
        halfShown = value;
        if (header != null) {
            header.setHalfShown(value);
        }
        if (containerView != null) {
            containerView.invalidate();
        }
    }

    /** The band's animation has ended. */
    private void onHalfShownFinished(float value) {
        if (value == 0 && !halfShownSilent) {
            // the band has faded out with what it showed: the owner's spec now
            applyHeaderSpec(true);
        }
    }

    /**
     * The header's place follows the sheet's edge: its row at metrics.headerRowTop, never above the sheet. Only the
     * simple bar moves; the old bar of the wallet and the rich editor keeps its place and clip.
     */
    private void applyHeaderPlacement(AttachSheetMetrics m) {
        if (simpleActionBar == null) {
            return;
        }
        final float full = appliedSpecOwner == photoLayout ? galleryFullscreenProgress(m) : isSharedListAttachment(appliedSpecOwner) ? m.pin : 0f;
        final float glass = appliedSpecOwner instanceof ChatAttachAlertLocationLayout
                ? smoothGalleryProgress(1f - Math.max(0f, m.sheetTop - m.insetTop) / dp(ATTACHMENT_FULLSCREEN_TRANSITION_DP))
                : full;
        // Header chrome follows the same edge as the handle, corners and tabs.
        simpleActionBar.setFlatSheetGlassProgress(hasFullscreenChromeMorph() && appliedSpecOwner == currentAttachLayout
                ? attachmentFullscreenChromeProgress(m) : glass);
        simpleActionBar.setTranslationY(m.headerRowTop - m.insetTop);
        if (isFullscreenGalleryOwner() && manualMediaTop >= 0f) {
            syncGalleryPin(full);
        }
        final View back = simpleActionBar.getBackButton();
        if (back != null) {
            final boolean locationHeader = appliedSpecOwner == locationLayout && locationLayout != null;
            final float backAlpha = appliedHeaderCamera || appliedSpecOwner instanceof ChatAttachAlertDocumentLayout && ((ChatAttachAlertDocumentLayout) appliedSpecOwner).hasSharedFolderBack() ? 1f : locationHeader || isSharedListAttachment(appliedSpecOwner) ? simpleActionBar.getSearchFactor()
                    : usesUnifiedMediaSheet(appliedSpecOwner) ? 0f : m.pin;
            if (back.getAlpha() != backAlpha) {
                back.setAlpha(backAlpha);
            }
            final int visibility = backAlpha > 0 ? View.VISIBLE : View.INVISIBLE;
            if (back.getVisibility() != visibility) {
                back.setVisibility(visibility);
            }
        }
        // the half state's band is part of the sheet: a drag that starts on it (not on its buttons) moves the sheet
        simpleActionBar.setForceSkipTouches(appliedSpecOwner == locationLayout && locationLayout != null
                || usesUnifiedMediaSheet(appliedSpecOwner) || m.pin < 0.5f);
        if (simpleActionBar.getDoneButton() != null) {
            // in the band the done button fits it: as far under the sheet's edge as from the column's side (the bar's
            // 6 dp), as far above the band's end; it grows to its own size as the header pins
            simpleActionBar.setDoneButtonCompact(1f - m.pin, getHalfBandHeight() - dp(7), dp(7));
        }
    }

    /** The gallery's and the pickers' part of a header spec; {@code preview}: the preview of the selection. */
    void fillPhotoHeaderSpec(HeaderSpec spec, boolean preview) {
        final boolean pickerTitle = avatarPicker != 0 || storyMediaPicker || isPhotoPicker || isSoundPicker;
        // the selection and its preview lead to each other: plain titles with a chevron, as the old header had
        if (preview) {
            spec.halfTitle = getString(R.string.AttachMediaPreview);
            spec.halfTitleClick = () -> updatePhotoPreview(false);
            spec.halfTitleArrow = SimpleActionBar.TITLE_ARROW_BACK;
        } else if (menuShowed || pickerTitle) {
            spec.halfTitle = selectedTextView != null ? selectedTextView.getText() : null;
            if (canOpenPreview && avatarPicker != 2 && menuShowed && !pickerTitle) {
                spec.halfTitleClick = () -> updatePhotoPreview(true);
                spec.halfTitleArrow = SimpleActionBar.TITLE_ARROW_FORWARD;
            }
        }
        final boolean photo = !preview && photoLayout != null;
        spec.camera = photo && photoLayout.hasHeaderCamera() && (photosEnabled || videosEnabled);
        if (photo && usesUnifiedMediaSheet(photoLayout)) {
            spec.halfTitle = TextUtils.isEmpty(spec.title) ? getString(R.string.ChatGallery) : spec.title;
            spec.halfTitleClick = spec.titleClick;
            spec.halfTitleArrow = SimpleActionBar.TITLE_ARROW_MENU;
            // Keep the album selector accessible at every height.
            spec.title = spec.halfTitle;
        }
        spec.more = !articlePicker && (photo || preview) && menuShowed && avatarPicker == 0 && !storyMediaPicker
            || photo && !isPhotoPicker && !storyMediaPicker && (!articlePicker || photoLayout.getSelectedItemsCount() == 0) && (avatarPicker != 0 || !menuShowed) && (photosEnabled || videosEnabled);
        if (articlePicker && pollAllowedLayouts == (1 << LAYOUT_TYPE_PHOTO)) spec.more = false;
        spec.motion = photo && menuShowed && allowLivePhotos && photoLayout.hasLivePhotos();
        // the pickers' web search is not offered in the header (its chat delegate has no search)
        spec.search = false;
        spec.options = photo && isStickerMode && optionsItem != null;
    }

    /** The layer of the simple header's menus, in the sheet. */
    @Nullable
    private SimpleActionBarMenuOverlay getHeaderMenuOverlay() {
        if (containerView == null) {
            return null;
        }
        if (headerMenuOverlay == null) {
            headerMenuOverlay = new SimpleActionBarMenuOverlay(getContext());
            headerMenuOverlay.setUnderlayDrawer(canvas -> {
                if (currentAttachLayout == null || !hasSharedAttachmentHandle()) return;
                canvas.save();
                canvas.translate(-headerMenuOverlay.getX(), -headerMenuOverlay.getY());
                // The menu covers the handle only where it actually overlaps it.
                drawOriGramAttachmentHandle(canvas, 1f - attachmentHandleFullscreenProgress(sheetMetrics));
                canvas.restore();
            });
            containerView.addView(headerMenuOverlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }
        return headerMenuOverlay;
    }

    /**
     * A switch fades the header out itself: the pin animation stops (one writer of the header's alpha) and the sheet is
     * not pinned any more, so the next layout pins it again once shown if it reaches the header.
     */
    private void unpinForSwitch() {
        if (actionBarAnimation != null) {
            actionBarAnimation.cancel();
            actionBarAnimation = null;
        }
        pinnedToTop = false;
        if (!header.isPinned()) {
            return;
        }
        header.setPinned(false);
        animatorActionBarVisible.setValue(false, true);
        if (typeButtonsAvailable && frameLayout2.getTag() == null && !articleControlsButtons()) {
            buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        }
        unifiedStatusBarLight = null;
        if (baseFragment != null) {
            AndroidUtilities.setLightStatusBar(this, baseFragment.isLightStatusBar());
        }
    }

    private void updateActionBarVisibility(boolean show, boolean animated) {
        animatorActionBarVisible.setValue(show, animated);

        if (show != header.isPinned()) {
            header.setPinned(show);
            if (actionBarAnimation != null) {
                actionBarAnimation.cancel();
                actionBarAnimation = null;
            }

            if (!show && typeButtonsAvailable && frameLayout2.getTag() == null && !articleControlsButtons()) {
                buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
            }

            if (baseFragment != null && !hasUnifiedStatusBar()) {
                if (show) {
                    AndroidUtilities.setLightStatusBar(this, isLightStatusBar());
                } else {
                    AndroidUtilities.setLightStatusBar(this, baseFragment.isLightStatusBar());
                }
            }
            if (animated) {
                actionBarAnimation = new AnimatorSet();
                actionBarAnimation.setDuration((long) (180 * Math.abs((show ? 1.0f : 0.0f) - header.getAlpha())));
                ArrayList<Animator> animators = new ArrayList<>();
                animators.add(ObjectAnimator.ofFloat(header, ChatAttachAlertHeader.ALPHA, show ? 1.0f : 0.0f));
                actionBarAnimation.playTogether(animators);
                actionBarAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (actionBarAnimation != null) {
                            if (show && typeButtonsAvailable && (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons())) {
                                buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                            }
                        }
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        actionBarAnimation = null;
                    }
                });
                // the pin moves the sheet's edge all the way to the top: no steep start, it would leap in the first frames
                actionBarAnimation.setInterpolator(CubicBezierInterpolator.EASE_OUT);
                actionBarAnimation.setDuration(220);
                actionBarAnimation.start();
            } else {
                if (show) {
                    if (typeButtonsAvailable && (currentAttachLayout == null || currentAttachLayout.shouldHideBottomButtons())) {
                        buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                    }
                }
                header.setAlpha(show ? 1.0f : 0.0f);
            }
        }
    }

    private boolean hasIndependentFullscreenTabs() {
        return usesSharedAttachmentSheet() && nextAttachLayout == null && !inBubbleMode
                && currentAttachLayout != null && !articleControlsButtons()
                && (isFullscreenGalleryOwner() || isSharedListAttachment(currentAttachLayout))
                && currentAttachLayout.shouldHideBottomButtons();
    }

    private boolean canAnimateFullscreenTabs() {
        return hasIndependentFullscreenTabs() && typeButtonsAvailable && frameLayout2 != null
                && frameLayout2.getTag() == null && commentsAnimator == null
                && buttonsRecyclerViewWrapper != null && !isDismissed();
    }

    /** Fade the fixed bottom tabs in place: the sheet's upper edge is the only moving boundary. */
    private void updateFullscreenTabs(float progress) {
        final boolean gallery = useOriGramBottomGalleryActions();
        // Keep the normal tabs until the gallery reaches fullscreen. A small
        // hysteresis prevents repeated swaps at the edge while dragging.
        final boolean albumMode = gallery && progress >= (oriGramFullscreenAlbumMode ? .85f : .98f);
        if (oriGramFullscreenAlbumMode != albumMode) {
            oriGramFullscreenAlbumMode = albumMode;
            updateOriGramBottomPickerActions();
        }
        if (!canAnimateFullscreenTabs()) return;
        final float hidden = gallery ? 0f : Math.max(0f, Math.min(1f, progress));
        buttonsRecyclerViewWrapper.setAlpha(1f - hidden);
        buttonsRecyclerViewWrapper.setTranslationY(0f);
        final int visibility = hidden >= 1f ? View.INVISIBLE : View.VISIBLE;
        if (buttonsRecyclerViewWrapper.getVisibility() != visibility) {
            buttonsRecyclerViewWrapper.setVisibility(visibility);
        }
    }

    /**
     * Pinned once the sheet's edge (above the item by the half state's band and the caption above) reaches the header.
     * Decided again when the item moves (updateLayout) and when the header offset changes (the pre-draw); not while the
     * layouts are switched: the switch hides the header and the next layout decides once it is shown.
     */
    private void syncGalleryPin(float full) {
        if (header == null) return;
        // The gallery always has a visible header, also when the fullscreen
        // pin drops to zero. Do not leave a transient half-band fade in charge
        // of its visibility after a rapid resize or an interrupted animation.
        if (isFullscreenGalleryOwner() && appliedSpecOwner == photoLayout) {
            header.setAvailable(true);
            header.setSimple(true);
            setHalfShown(true, false);
        }
        // Both the automatic list-driven expansion and a manually sized
        // gallery use the actual sheet edge, not a second timed animation.
        if (actionBarAnimation != null) {
            final AnimatorSet old = actionBarAnimation;
            actionBarAnimation = null;
            old.cancel();
        }
        final boolean pinned = full >= .5f;
        pinnedToTop = pinned;
        header.setPinned(pinned);
        animatorActionBarVisible.setValue(pinned, false);
        if (!hasIndependentFullscreenTabs()) {
            if (typeButtonsAvailable && frameLayout2 != null && frameLayout2.getTag() == null
                    && buttonsRecyclerViewWrapper != null && !articleControlsButtons() && currentAttachLayout.shouldHideBottomButtons()) {
                final int visibility = full >= 1f ? View.INVISIBLE : View.VISIBLE;
                if (buttonsRecyclerViewWrapper.getVisibility() != visibility) {
                    buttonsRecyclerViewWrapper.setVisibility(visibility);
                }
            }
        }
        header.setAlpha(full);
    }

    private void updatePinned() {
        if (currentAttachLayout == null || header == null || pinTestItemTop == Integer.MAX_VALUE || sheetMetrics.switching || isPreviewSlide()) {
            return;
        }
        pinTestHeaderOffset = getSheetHeaderOffset();
        if (isFullscreenGalleryOwner() || isSharedListAttachment(currentAttachLayout)) {
            // The first row moves the automatic sheet. The same geometry
            // owns the header pin and tabs; a legacy timed pin races that scroll.
            return;
        }
        // a pinning move of the keyboard pins the sheet from its start (see updateKeyboardPin)
        final boolean show = keyboardPinList != null || isPinnedAt(currentAttachLayout, pinTestItemTop);
        pinnedToTop = show;
        updateActionBarVisibility(show, true);
    }

    /** The one pin rule: the sheet's edge, {@code itemTop} less the header offset, has reached the header. */
    private boolean isPinnedAt(AttachAlertLayout layout, int itemTop) {
        if (layout == locationLayout) {
            // Location has its own upper stop and never uses the full-screen header.
            return false;
        }
        return itemTop - (getSheetHeaderOffset() - dp(13)) <= layout.getButtonsHideOffset();
    }

    private final RectF sheetBackgroundHole = new RectF();
    private final RectF sheetBackgroundHoleNext = new RectF();
    private boolean sheetBackgroundHoleActive;
    /** The top of what the gallery's grid fills itself, in the grid's coordinates (see getGridBackgroundTop). */
    private float gridBackgroundTop = Float.NaN;

    /**
     * Where the sheet's background is not drawn, in the container's coordinates: the gallery's grid from under the
     * rounded corners down, which fills the background itself between and around its photos (see
     * ChatAttachAlertPhotoLayout's GridBackgroundDecoration). Decided before each frame (updateSheetBackgroundHole),
     * the same for the background and the grid; null while the grid is not alone and opaque on the sheet: a switch, the
     * preview slide, a grid or layout with an alpha, scale or sideways move of its own, the gallery without access.
     */
    @Nullable
    private RectF getSheetBackgroundHole() {
        return sheetBackgroundHoleActive ? sheetBackgroundHole : null;
    }

    /** The color of the sheet's background, for what draws it in its place. */
    int getSheetBackgroundColor() {
        return sheetBackgroundColor;
    }

    /** The grid fills its background from this y (its coordinates) down; NaN while the sheet draws it whole. */
    float getGridBackgroundTop() {
        return sheetBackgroundHoleActive ? gridBackgroundTop : Float.NaN;
    }

    /**
     * Decides the hole for this frame; a change redraws both the background (the container) and the grid in this frame,
     * so neither draws with the other's previous decision.
     */
    private void updateSheetBackgroundHole() {
        final AttachSheetMetrics m = sheetMetrics;
        final ChatAttachAlertPhotoLayout layout = photoLayout;
        final RecyclerListView grid = layout != null ? layout.gridView : null;
        // A translated/clipped gallery cannot guarantee that every pixel
        // in a rectangular background hole is actually drawn. Keep the
        // sheet's own continuous opaque backing for OriGram's gallery.
        boolean active = layout != null && grid != null && !usesUnifiedMediaSheet(layout)
            && !inBubbleMode && m.backgroundOpaque && currentAttachLayout == layout
            && nextAttachLayout == null && !m.switching && layout.canGridDrawBackground()
            && layout.getVisibility() == View.VISIBLE && layout.getAlpha() == 1f && layout.getTranslationX() == 0
            && layout.getScaleX() == 1f && layout.getScaleY() == 1f
            && grid.getVisibility() == View.VISIBLE && grid.getAlpha() == 1f && grid.getTranslationX() == 0
            && grid.getScaleX() == 1f && grid.getScaleY() == 1f && grid.getWidth() > 0 && grid.getHeight() > 0
            // an overscroll stretch moves the grid's whole drawing, the unfilled part above its fill too
            && !grid.hasActiveEdgeEffects();
        float top = 0;
        if (active) {
            final float left = layout.getX() + grid.getX();
            top = layout.getY() + grid.getY();
            // one pixel inside the grid on every side: the background and the grid's own fill overlap there
            final float holeTop = Math.max(m.sheetTop + dp(AttachSheetChrome.CORNER_EXTENT_DP) + 1,
                    usesUnifiedMediaSheet(layout) ? m.headerRowTop + m.headerRowHeight + 1 : m.sheetTop);
            sheetBackgroundHoleNext.set(left + 1, holeTop, left + grid.getWidth() - 1, top + grid.getHeight() - 1);
            active = !sheetBackgroundHoleNext.isEmpty();
        }
        final boolean changed = active != sheetBackgroundHoleActive || active && !sheetBackgroundHoleNext.equals(sheetBackgroundHole);
        if (!changed) {
            return;
        }
        sheetBackgroundHoleActive = active;
        if (active) {
            sheetBackgroundHole.set(sheetBackgroundHoleNext);
            gridBackgroundTop = sheetBackgroundHole.top - 1 - top - 1;
        } else {
            gridBackgroundTop = Float.NaN;
        }
        containerView.invalidate();
        if (grid != null) {
            grid.invalidate();
        }
    }

    /** The gallery and the preview slide over each other (the slide owns the header's alpha meanwhile). */
    private boolean isPreviewSlide() {
        return nextAttachLayout != null && (currentAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview || nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview);
    }

    public void updateLayout(AttachAlertLayout layout, boolean animated, int dy) {
        if (layout == null || usesSharedAttachmentSheet() && (isSharedListAttachment(layout) || layout == locationLayout)
                && layout != currentAttachLayout && layout != nextAttachLayout) {
            return;
        }

        int newOffset = layout.getCurrentItemTop();
        if (newOffset == Integer.MAX_VALUE) {
            return;
        }
        if (currentAttachLayout != photoPreviewLayout && keyboardVisible && animated && !(currentAttachLayout instanceof ChatAttachAlertBotWebViewLayout)) {
            animated = false;
        }
        if (layout == currentAttachLayout) {
            pinTestItemTop = newOffset;
            onKeyboardPinScrolled(newOffset);
            updatePinned();
        }
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) layout.getLayoutParams();
        newOffset += (layoutParams == null ? 0 : layoutParams.topMargin) - dp(11);
        int idx = currentAttachLayout == layout ? 0 : 1;
        boolean previewAnimationIsRunning = (currentAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview || nextAttachLayout instanceof ChatAttachAlertPhotoLayoutPreview) && (viewChangeAnimator instanceof SpringAnimation && ((SpringAnimation) viewChangeAnimator).isRunning());
        if (sheetMetrics.itemTop[idx] != newOffset || previewAnimationIsRunning) {
            sheetMetrics.itemTop[idx] = newOffset;
            containerView.invalidate();
        }
        if (dy != 0 && layout == currentAttachLayout) {
            onLayoutScrolled(dy);
        }
    }

    public void updateCountButton(int animated) {
        if (viewChangeAnimator != null) {
            return;
        }
        int count = currentAttachLayout.getSelectedItemsCount();
        updateOriGramOpenedDraftCount();
        if (oriGramAttachmentMinimized) {
            if (count == 0) {
                dismiss();
                return;
            }
        }
        if (oriGramMinimizedChip != null && photoLayout != null) {
            if (photoLayout.getSelectedItemsCount() == 0) {
                releaseOriGramMediaBump();
            } else {
                updateOriGramMinimizedChip();
            }
        }

        if (articlePicker) {
            showSendButtonOnly(count > 0, animated != 0);
            writeButton.setCount(count, animated != 0);
            currentAttachLayout.onSelectedItemsCountChanged(count);
            invalidateHeaderSpec();
            return;
        }

        if (count == 0) {
            writeButton.setCount(0, animated != 0);
            showCommentTextView(false, animated != 0);
        } else {
            if (!showCommentTextView(true, animated != 0) && animated != 0) {
                writeButton.setCount(count, true);
                writeButton.bounceCount();
            } else {
                writeButton.setCount(count, animated != 0);
                writeButton.bounceCount();
            }
        }
        currentAttachLayout.onSelectedItemsCountChanged(count);
        checkIsEphemeralMessage(animated != 0);

        if (currentAttachLayout == photoLayout && ((baseFragment instanceof ChatActivity) || avatarPicker != 0 || storyMediaPicker) && (count == 0 && menuShowed || (count != 0 || avatarPicker != 0 || storyMediaPicker) && !menuShowed)) {
            menuShowed = count != 0 || avatarPicker != 0 || storyMediaPicker;
        }
        invalidateHeaderSpec();
        updateMotionItem(animated != 0);

        final long starsPrice = editingMessageObject != null && !editingMessageObject.needResendWhenEdit() ? 0 : MessagesController.getInstance(currentAccount).getSendPaidMessagesStars(getDialogId());
        final int messagesCount = (currentAttachLayout == null ? 0 : currentAttachLayout.getSelectedItemsCount()) + getAdditionalMessagesCount();
        writeButton.setStarsPrice(starsPrice, messagesCount);
        if (commentTextView != null) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) commentTextView.getLayoutParams();
            final int newRightMargin = Math.max(dp(48), writeButton.width());
            if (lp.rightMargin != newRightMargin) {
                lp.rightMargin = newRightMargin;
                commentTextView.setLayoutParams(lp);
            }
        }
    }

    private void updateMotionItem(boolean animated) {
        if (photoLayout == null || headerMotionIcon == null) return;
        headerMotionIcon.setDisabled(!photoLayout.areLivePhotosEnabled(), animated);
        invalidateHeaderSpec();
    }

    private void showMotionHint(boolean enable) {
        if (motionHint != null) {
            motionHint.hide();
        }

        final HintView2 thisHint = motionHint = new HintView2(getContext(), HintView2.DIRECTION_TOP);
        motionHint.setText(AndroidUtilities.replaceTags(getString(enable ? R.string.LivePhotosOn : R.string.LivePhotosOff)));
        motionHint.setPadding(dp(8), 0, dp(8), 0);
        // under the button in the header's pill
        final float motionX = simpleActionBar.getMenu().getX() + simpleActionBar.getMenu().getTranslationX() + headerMotionItem.getX() + headerMotionItem.getWidth() / 2f;
        motionHint.setJointPx(1.0f, -(containerView.getWidth() - motionX - dp(14)));
        motionHint.setTranslationY(simpleActionBar.getTranslationY() + sheetMetrics.insetTop + getHeaderRowHeight() - dp(46 + 8));
        motionHint.setOnHiddenListener(() -> containerView.removeView(thisHint));
        containerView.addView(motionHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 60, Gravity.TOP, 0, 46, 0, 0));
        motionHint.show();
    }

    public void setDelegate(ChatAttachViewDelegate chatAttachViewDelegate) {
        delegate = chatAttachViewDelegate;
    }

    public void setEmojiViewDelegate(EmojiView.EmojiViewDelegate delegate) {
        emojiViewDelegate = delegate;
    }

    /** The current layout was set by resetForOpen: init() shows it as it shows a layout it selects itself. */
    private boolean reshowCurrentOnInit;

    /**
     * A dismissed sheet is opened again on the same instance: what a dismiss in any state leaves behind (a switch, the
     * preview, the pin, the half band, a menu, a search, a pinning move) goes back to a fresh sheet's values before init()
     * sets the new open up. Animators are detached from their fields before they are cancelled, so their end
     * listeners find nothing of theirs to finish.
     */
    private void resetForOpen() {
        ++attachmentFocusGeneration;
        // A predictive close may interrupt the open spring's settling animation.
        // Its last frames must never translate the retained gallery on a new open.
        if (openOvershootSettle != null) {
            final ValueAnimator animator = openOvershootSettle;
            openOvershootSettle = null;
            animator.cancel();
        }
        sheetMetrics.openOvershoot = 0f;
        oriGramBackCloseTarget = Float.NaN;
        oriGramPredictiveDismissHint = false;
        clearSharedSearchHeight();
        oriGramComposerTapTarget = oriGramDeferredComposerTarget = null;
        oriGramFormDraftTransferred = null;
        clearOriGramOpenedDraft();
        clearOriGramDraftReservations();
        cancelGalleryListFling();
        clearOriGramMinimizedAttachment();
        finishOriGramChatKeyboard(false);
        oriGramComposerRestInset = oriGramRestClipBottom = 0f;
        stopMediaHeaderFling();
        releaseMediaHeaderDrag();
        mediaSheetOffset = 0;
        galleryFullscreenBottomPadding = galleryFullscreenBottomControls = false;
        manualMediaTop = manualLocationTop = -1f;
        locationHeightLocked = false;
        manualGalleryAnchorTop = -1f;
        sharedVisitedTabs.clear();
        galleryListControlsHeight = false;
        galleryReturnStopsAtMinimum = false;
        attachmentGestureMayDismiss = false;
        closingBelowAttachmentMinimum = false;
        inertialAttachmentExitSpeed = 0f;
        oriGramLastHeaderTap = 0L;
        oriGramHandleWaveFrom = oriGramHandleWaveTo = 0f;
        oriGramHandleAccentFrom = oriGramHandleAccentTo = 0f;
        oriGramHandleWaveStarted = oriGramHandleAccentStarted = 0L;
        if (compactBottomPanelOffset != 0) {
            final View[] panels = getBottomPanels();
            if (panels != null) for (View panel : panels) panel.offsetTopAndBottom(-compactBottomPanelOffset);
            compactBottomPanelOffset = 0;
        }
        unifiedStatusBarLight = null;
        cancelLocationSearchReturn();
        locationSearchTop = locationSearchHighestTop = -1f;
        locationSearchActive = locationSearchManualResize = false;
        oriGramClosingHeaderMenuGesture = false;
        // 1. animators
        if (viewChangeAnimator != null) {
            final Object animator = viewChangeAnimator;
            viewChangeAnimator = null;
            if (animator instanceof Animator) {
                ((Animator) animator).cancel();
            } else if (animator instanceof SpringAnimation) {
                ((SpringAnimation) animator).cancel();
            }
        }
        if (actionBarAnimation != null) {
            final AnimatorSet animator = actionBarAnimation;
            actionBarAnimation = null;
            animator.cancel();
        }
        // the band back at 0 at once, not finishing as a fade-out (this reset writes the spec itself)
        halfShownSilent = true;
        try {
            animatorHalfShown.setValue(false, false);
        } finally {
            halfShownSilent = false;
        }
        if (tabsFollowAnimator != null) {
            final ValueAnimator animator = tabsFollowAnimator;
            tabsFollowAnimator = null;
            animator.cancel();
        }
        cancelKeyboardPin();
        if (appearSpringAnimation != null) {
            final SpringAnimation animator = appearSpringAnimation;
            appearSpringAnimation = null;
            animator.cancel();
        }
        if (buttonsAnimation != null) {
            final AnimatorSet animator = buttonsAnimation;
            buttonsAnimation = null;
            animator.cancel();
        }

        // 2. layouts: a switch is not finished through the callbacks of a layout that may be destroyed; the gallery,
        // which is never destroyed, is the only one kept from it. The preview never writes its groups back here.
        if (nextAttachLayout != null) {
            final AttachAlertLayout next = nextAttachLayout;
            nextAttachLayout = null;
            if (next == photoLayout) {
                if (currentAttachLayout != null && currentAttachLayout != photoLayout) {
                    dropLayoutForOpen(currentAttachLayout);
                }
                currentAttachLayout = photoLayout;
                reshowCurrentOnInit = true;
            } else if (next != currentAttachLayout) {
                dropLayoutForOpen(next);
                if (currentAttachLayout == photoLayout) {
                    // the switch's start hid the gallery (onHide): it is shown again as a new open shows it
                    reshowCurrentOnInit = true;
                }
            }
        }
        if (currentAttachLayout == photoPreviewLayout && photoPreviewLayout != null) {
            dropLayoutForOpen(photoPreviewLayout);
            currentAttachLayout = photoLayout;
            reshowCurrentOnInit = true;
        }
        translationProgress = 0;
        for (AttachAlertLayout layout : new AttachAlertLayout[] {photoLayout, photoPreviewLayout}) {
            if (layout != null) {
                layout.setTranslationX(0);
                layout.setTranslationY(0);
                layout.setAlpha(1f);
            }
        }

        // 3. header
        closeHeaderSearch();
        if (simpleActionBar != null) {
            simpleActionBar.closeMenuOverlay(false);
        }
        if (header != null) {
            header.setPinned(false);
            header.setAlpha(0f);
            header.setHalfShown(0f);
        }
        animatorActionBarVisible.setValue(false, false);
        halfShown = 0f;
        releaseHeaderOwner();
        appliedTitle = null;
        appliedTitleClick = null;
        appliedTitleArrow = SimpleActionBar.TITLE_ARROW_NONE;
        appliedBackIcon = 0;
        if (typeButtonsAvailable && buttonsRecyclerViewWrapper != null) {
            buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        }

        // 4. metrics: an item top of 0 is "not laid out yet", as in a new sheet; the first layout writes it
        pinnedToTop = false;
        pinTestItemTop = Integer.MAX_VALUE;
        pinTestHeaderOffset = Integer.MIN_VALUE;
        sheetMetrics.switching = false;
        sheetMetrics.sliding = false;
        sheetMetrics.switchFade = 0;
        sheetMetrics.switchDip = 0;
        sheetMetrics.slide = 0;
        sheetMetrics.openOvershoot = 0;
        sheetMetrics.itemTop[0] = 0;
        sheetMetrics.itemTop[1] = 0;

        // 5. prompts and the rest
        confirmationAlertShown = false;
        allowPassConfirmationAlert = false;
        captionLimitBulletinShown = false;

        if (currentAttachLayout == photoLayout && !reshowCurrentOnInit) {
            // init() keeps the gallery as it is: the header is written from its spec here, from the values above
            applyHeaderSpec(false);
        }
    }

    /** The header's owner gives its items up (before the layouts are destroyed or the sheet is set up again). */
    private void releaseHeaderOwner() {
        final AttachAlertLayout owner = appliedSpecOwner;
        appliedSpecOwner = null;
        if (owner != null) {
            owner.onHeaderOwned(false);
        }
    }

    /** Takes a layout out of the sheet without its onHide (which would act on the sheet as if it were still shown). */
    private void dropLayoutForOpen(@NonNull AttachAlertLayout layout) {
        if (layout == photoPreviewLayout) {
            photoPreviewLayout.resetForOpen();
        }
        layout.setVisibility(View.GONE);
        if (layout != photoLayout && layout.getParent() == containerView) {
            containerView.removeView(layout);
        }
        layout.onHidden();
    }

    public void init() {
        final boolean freshOpen = !isShowing();
        if (freshOpen) {
            openTransitionFinished = false;
            resetForOpen();
            resetKeyboardMetrics();
        }
        writeButton.setEffect(effectId = 0);
        botButtonWasVisible = false;
        botButtonProgressWasVisible = false;
        botMainButtonOffsetY = 0;
        botMainButtonTextView.setVisibility(View.GONE);
        botProgressView.setAlpha(0f);
        botProgressView.setScaleX(0.1f);
        botProgressView.setScaleY(0.1f);
        botProgressView.setVisibility(View.GONE);
        buttonsRecyclerViewWrapper.setAlpha(1f);
        buttonsRecyclerViewWrapper.setTranslationY(0);
        for (int i = 0; i < botAttachLayouts.size(); i++) {
            botAttachLayouts.valueAt(i).setMeasureOffsetY(0);
        }

        TLGen_Chat chat = null;
        TLGen_User user = null;
        if (avatarPicker != 2) {
            if (baseFragment instanceof ChatActivity) {
                chat = ((ChatActivity) baseFragment).getCurrentChat();
                user = ((ChatActivity) baseFragment).getCurrentUser();
            } else if (dialogId >= 0) {
                user = MessagesController.getInstance(currentAccount).getUser(dialogId);
            } else if (dialogId < 0) {
                chat = MessagesController.getInstance(currentAccount).getChat(-dialogId);
            }
        }

        if (baseFragment instanceof ChatActivity && avatarPicker != 2 || (chat != null || user != null)) {
            if (chat != null) {
                // mediaEnabled = ChatObject.canSendMedia(chat);
                photosEnabled = ChatObject.canSendPhoto(chat);
                videosEnabled = ChatObject.canSendVideo(chat);
                musicEnabled = ChatObject.canSendMusic(chat);
                pollsEnabled = ChatObject.canSendPolls(chat);
                todoEnabled = !ChatObject.isChannelAndNotMegaGroup(chat) && ChatObject.canSendPolls(chat);
                plainTextEnabled = ChatObject.canSendPlain(chat);
                documentsEnabled = ChatObject.canSendDocument(chat);
            } else {
                pollsEnabled = UserObject.isBot(user) || UserObject.isUserSelf(user);
                todoEnabled = !(baseFragment instanceof ChatActivity) || ((ChatActivity) baseFragment).getCurrentEncryptedChat() == null;
            }
        }

        if (isStickerMode) {
            // the picked photo is only the source of a new sticker and is never sent to the chat
            photosEnabled = true;
            videosEnabled = true;
        }

        if (restrictEphemeralMessageTypes) {
            pollsEnabled = false;
            todoEnabled = false;
        }

        if (!(baseFragment instanceof ChatActivity && avatarPicker != 2)) {
            commentTextView.setVisibility(allowEnterCaption ? View.VISIBLE : View.INVISIBLE);
        }
        photoLayout.onInit(videosEnabled, photosEnabled, documentsEnabled);
        commentTextView.hidePopup(true);
        topCommentTextView.hidePopup(true);
        enterCommentEventSent = false;
        setFocusable(false);
        ChatAttachAlert.AttachAlertLayout layoutToSet;
        if (isStoryLocationPicker || isBizLocationPicker || isLocationPicker) {
            if (locationLayout == null) {
                layouts[5] = locationLayout = new ChatAttachAlertLocationLayout(this, getContext(), resourcesProvider, !articlePicker && !isPollAttach && !isLocationPicker && !restrictEphemeralMessageTypes);
                if (locationActivityDelegate != null) {
                    locationLayout.setDelegate(locationActivityDelegate);
                } else {
                    locationLayout.setDelegate((location, live, notify, scheduleDate, payStars) -> ((ChatActivity) baseFragment).didSelectLocation(location, live, notify, scheduleDate, 0));
                }
            }
            if (isAutoThemeLocationPicker) typeButtonsAvailable = false;
            selectedId = 5;
            layoutToSet = locationLayout;
        } else if (isStoryAudioPicker) {
            openAudioLayout(false);
            layoutToSet = audioLayout;
            selectedId = 3;
        } else if (isSoundPicker) {
            openDocumentsLayout(false);
            layoutToSet = documentLayout;
            selectedId = 4;
        } else if (editingMessageObject != null) {
            if (editType == EDITMEDIA_TYPE_ANY) {
                typeButtonsAvailable = true;
                if (editingMessageObject.isMusic()) {
                    openAudioLayout(false);
                    layoutToSet = audioLayout;
                    selectedId = 3;
                } else if (editingMessageObject.isDocument()) {
                    openDocumentsLayout(false);
                    layoutToSet = documentLayout;
                    selectedId = 4;
                } else {
                    layoutToSet = photoLayout;
                    selectedId = 1;
                }
            } else {
                if (editType == EDITMEDIA_TYPE_MUSIC) {
                    openAudioLayout(false);
                    layoutToSet = audioLayout;
                    selectedId = 3;
                } else if (editType == EDITMEDIA_TYPE_FILE) {
                    openDocumentsLayout(false);
                    layoutToSet = documentLayout;
                    selectedId = 4;
                } else {
                    layoutToSet = photoLayout;
                    selectedId = 1;
                }
                typeButtonsAvailable = false;
            }
        } else {
            layoutToSet = photoLayout;
            typeButtonsAvailable = avatarPicker == 0 && !storyMediaPicker;
            selectedId = 1;
        }
        buttonsRecyclerViewWrapper.setVisibility(typeButtonsAvailable ? View.VISIBLE : View.GONE);
        if (currentAttachLayout != layoutToSet || reshowCurrentOnInit) {
            closeHeaderSearch();
            if (currentAttachLayout != layoutToSet) {
                containerView.removeView(currentAttachLayout);
                currentAttachLayout.onHide();
                currentAttachLayout.setVisibility(View.GONE);
                currentAttachLayout.onHidden();
            }
            reshowCurrentOnInit = false;
            currentAttachLayout = layoutToSet;
            setAllowNestedScroll(true);
            if (currentAttachLayout.getParent() == null) {
                refreshDetachedLayoutColors(currentAttachLayout);
                containerView.addView(currentAttachLayout, 0, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            }
            layoutToSet.setAlpha(1.0f);
            layoutToSet.setVisibility(View.VISIBLE);
            layoutToSet.onShow(null);
            layoutToSet.onShown();
            updateHeaderOwner(layoutToSet);
            header.setAvailable(layoutToSet.needsActionBar() != 0);
            applyHeaderSpec(false);

            setCaptionAbove(captionAbove, false);
            updateDoneItemEnabled();
        }
        // the tabs follow the keyboard as the layout shown now does
        tabsFollowFraction = tabsFollowOf(currentAttachLayout);
        if (currentAttachLayout != photoLayout) {
            photoLayout.setCheckCameraWhenShown(true);
        }
        updateCountButton(0);

        buttonsAdapter.notifyDataSetChanged();
        getCommentView().setText("");
        buttonsLayoutManager.scrollToPositionWithOffset(0, 1000000);
        if (freshOpen && isFullscreenGalleryOwner()) {
            // Resolve the header before the first gallery measurement, not
            // after the first frame has already calculated the content clip.
            ensureOriGramGalleryHeader();
            updateLayout(photoLayout, false, 0);
            containerView.requestLayout();
        }
    }

    public void onDestroy() {
        if (destroyed) return;
        clearOriGramDraftReservations();
        if (clearOriGramOpenedDraft() && baseFragment instanceof ChatActivity) {
            ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
        }
        releaseMediaHeaderDrag();
        clearOriGramMinimizedAttachment();
        finishOriGramChatKeyboard(true);
        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null) {
                layouts[a].onDestroy();
            }
        }
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.reloadInlineHints);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.attachMenuBotsDidLoad);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.quickRepliesUpdated);
        if (articlePicker) NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.onRequestPermissionResultReceived);
        articleAudioPermissionRequested = false;
        destroyed = true;
        if (commentTextView != null) {
            commentTextView.onDestroy();
        }
        if (topCommentTextView != null) {
            topCommentTextView.onDestroy();
        }
    }

    @Override
    public void onOpenAnimationEnd() {
        currentAttachLayout.onOpenAnimationEnd();
        if (simpleActionBar != null) {
            // added now, while nothing moves: adding it on the first menu relayouts the sheet under the menu's first frames
            getHeaderMenuOverlay();
        }
        AndroidUtilities.makeAccessibilityAnnouncement(getString("AccDescrAttachButton", R.string.AccDescrAttachButton));
        openTransitionFinished = true;
        if (!videosEnabled && !photosEnabled) {
            checkCanRemoveRestrictionsByBoosts();
        }
    }

    @Override
    public void onOpenAnimationStart() {
        sent = false;
    }

    @Override
    public boolean canDismiss() {
        return true;
    }

    private boolean allowDrawContent = true;
    public boolean sent = false;

    public void setAllowDrawContent(boolean value) {
        currentAttachLayout.onContainerTranslationUpdated();
        if (allowDrawContent != value) {
            allowDrawContent = value;
            if (currentAttachLayout == photoLayout && photoLayout != null && !photoLayout.cameraExpanded) {
                photoLayout.pauseCamera(!allowDrawContent || sent);
            }
        }
    }

    public void setStories(boolean value) {
        stories = value;
    }

    public void setAvatarPicker(int type, boolean search, Utilities.Callback0Return<PhotoViewer.PlaceProviderObject> withBulletinClosingAnimation) {
        avatarPicker = type;
        avatarSearch = search;
        avatarWithBulletin = withBulletinClosingAnimation;
        if (avatarPicker != 0) {
            typeButtonsAvailable = false;
            if (currentAttachLayout == null || currentAttachLayout == photoLayout) {
                buttonsRecyclerViewWrapper.setVisibility(View.GONE);
            }
            if (avatarPicker == 2) {
                selectedTextView.setText(getString(R.string.ChoosePhotoOrVideo));
            } else {
                selectedTextView.setText(getString(R.string.ChoosePhoto));
            }
        } else {
            typeButtonsAvailable = true;
        }
        if (photoLayout != null) {
            photoLayout.updateAvatarPicker();
        }
    }

    public void setStoryMediaPicker() {
        storyMediaPicker = true;
        typeButtonsAvailable = false;
        selectedTextView.setText(getString(R.string.ChoosePhotoOrVideo));
    }

    public void enableStickerMode(Utilities.Callback2<String, TLGen_InputDocument> customStickerHandler) {
        selectedTextView.setText(getString(R.string.ChoosePhotoForSticker));
        typeButtonsAvailable = false;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
        avatarPicker = 1;
        isPhotoPicker = true;
        isStickerMode = true;
        allowLivePhotos = false;
        this.customStickerHandler = customStickerHandler;
        if (optionsItem != null) {
            selectedTextView.setTranslationY(-dp(8));
            optionsItem.setVisibility(View.VISIBLE);
            optionsItem.setClickable(true);
            optionsItem.setAlpha(1f);
            optionsItem.setScaleX(1f);
            optionsItem.setScaleY(1f);
        }
    }

    private ChatAttachAlertLocationLayout.LocationActivityDelegate locationActivityDelegate;

    public void enablePollAttachMode(int allowedLayouts) {
        isPollAttach = true;
        configureNestedPicker(allowedLayouts);
    }

    private void configureNestedPicker(int allowedLayouts) {
        typeButtonsAvailable = true;
        buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        pollAllowedLayouts = allowedLayouts;
        avatarPicker = 0;
        isPhotoPicker = false;
        isStickerMode = false;
        customStickerHandler = null;
        if (optionsItem != null) {
            selectedTextView.setTranslationY(0);
            optionsItem.setVisibility(View.GONE);
        }
    }

    public void setLocationActivityDelegate(ChatAttachAlertLocationLayout.LocationActivityDelegate locationActivityDelegate) {
        this.locationActivityDelegate = locationActivityDelegate;
    }

    public void enableDefaultMode() {
        typeButtonsAvailable = true;
        buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        avatarPicker = 0;
        isPhotoPicker = false;
        isStickerMode = false;
        allowLivePhotos = true;
        customStickerHandler = null;
        if (optionsItem != null) {
            selectedTextView.setTranslationY(0);
            optionsItem.setVisibility(View.GONE);
        }
    }

    public TextView getSelectedTextView() {
        return selectedTextView;
    }

    private boolean typeButtonsHidden;

    private boolean articleControlsButtons() {
        return (nextAttachLayout != null ? nextAttachLayout : currentAttachLayout) instanceof ChatAttachAlertRichLayout;
    }

    /** Height (px) occupied by the bottom attach-type buttons row, or 0 when unavailable. */
    public int getTypeButtonsHeight() {
        return typeButtonsAvailable ? dp(48 + 7 + 7) : 0;
    }

    /** Hide/show the bottom attach-type buttons row without affecting the write/send button. */
    public void setTypeButtonsHidden(boolean hidden, boolean animated) {
        if (typeButtonsHidden == hidden) {
            // The article's other layout paths may have re-shown the strip despite the flag.
            // Do not interrupt a genuine in-flight show/hide animation.
            if (!articleControlsButtons() || !typeButtonsAvailable
                    || buttonsRecyclerViewWrapper == null || buttonsRecyclerViewWrapper.hasTransientState()
                    || (buttonsRecyclerViewWrapper.getVisibility() == (hidden ? View.INVISIBLE : View.VISIBLE)
                    && (hidden || (buttonsRecyclerViewWrapper.getAlpha() == 1f && buttonsRecyclerViewWrapper.getTranslationY() == 0f)))) {
                return;
            }
            animated = false;
        }
        typeButtonsHidden = hidden;
        if (!typeButtonsAvailable) {
            return;
        }
        buttonsRecyclerViewWrapper.animate().cancel();
        if (!hidden) {
            buttonsRecyclerViewWrapper.setVisibility(View.VISIBLE);
        }
        if (animated) {
            buttonsRecyclerViewWrapper.animate()
                .alpha(hidden ? 0f : 1f)
                .translationY(hidden ? dp(48) : 0)
                .setDuration(180)
                .withEndAction(() -> {
                    if (hidden) {
                        buttonsRecyclerViewWrapper.setVisibility(View.INVISIBLE);
                    }
                })
                .start();
        } else {
            buttonsRecyclerViewWrapper.setAlpha(hidden ? 0f : 1f);
            buttonsRecyclerViewWrapper.setTranslationY(hidden ? dp(48) : 0);
            buttonsRecyclerViewWrapper.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
        }
    }

    public void setSoundPicker() {
        isSoundPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
        selectedTextView.setText(getString(R.string.ChoosePhotoOrVideo));
    }

    public boolean storyLocationPickerFileIsVideo;
    public File storyLocationPickerPhotoFile;
    public double[] storyLocationPickerLatLong;

    public void setAutoThemeLocationPicker(double latitude, double longitude) {
        isAutoThemeLocationPicker = true;
        setBusinessLocationPicker();
        if (Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180) {
            autoThemePickerLatitude = latitude;
            autoThemePickerLongitude = longitude;
        }
    }

    public void setBusinessLocationPicker() {
        isBizLocationPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
    }

    public void setLocationPicker() {
        isLocationPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
    }

    public void setStoryLocationPicker() {
        isStoryLocationPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
    }

    public void setStoryLocationPicker(boolean isVideo, File photo) {
        storyLocationPickerFileIsVideo = isVideo;
        storyLocationPickerPhotoFile = photo;
        isStoryLocationPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
    }

    public void setStoryLocationPicker(double lat, double lon) {
        storyLocationPickerLatLong = new double[]{lat, lon};
        isStoryLocationPicker = true;
        buttonsRecyclerViewWrapper.setVisibility(View.GONE);
    }

    public void setStoryAudioPicker() {
        isStoryAudioPicker = true;
    }

    public void setMaxSelectedPhotos(int value, boolean order) {
        if (editingMessageObject != null) {
            return;
        }
        maxSelectedPhotos = value;
        allowOrder = order;
    }

    public void setOpenWithFrontFaceCamera(boolean value) {
        openWithFrontFaceCamera = value;
    }

    public ChatAttachAlertPhotoLayout getPhotoLayout() {
        return photoLayout;
    }

    public ChatAttachAlertLocationLayout getLocationLayout() {
        return locationLayout;
    }


    private static boolean checkPhotoAndCameraPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        } else if (Build.VERSION.SDK_INT >= 23) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }

        return true;
    }

    private static boolean checkPhotoAndDocumentsPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        } else if (Build.VERSION.SDK_INT >= 23) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }

        return true;
    }


    private boolean shownAiButton;
    private void showAiButton(boolean show_) {
        final boolean show = show_ && (baseFragment instanceof ChatActivity && !((ChatActivity) baseFragment).isSecretChat());

        if (shownAiButton == show) return;
        if (show) {
            MessagesController.getInstance(currentAccount).getTonesController().load();
        }
        shownAiButton = show;
        aiButton.setVisibility(View.VISIBLE);
        topAiButton.setVisibility(View.VISIBLE);
        aiButton.animate()
            .alpha(show ? 1.0f : 0.0f)
            .scaleX(show ? 1.0f : 0.6f)
            .scaleY(show ? 1.0f : 0.6f)
            .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
            .setDuration(420)
            .withEndAction(() -> {
                if (!show) {
                    aiButton.setVisibility(View.GONE);
                }
            })
            .start();
        topAiButton.animate()
            .alpha(show ? 1.0f : 0.0f)
            .scaleX(show ? 1.0f : 0.6f)
            .scaleY(show ? 1.0f : 0.6f)
            .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
            .setDuration(420)
            .withEndAction(() -> {
                if (!show) {
                    topAiButton.setVisibility(View.GONE);
                }
            })
            .start();
        if (show) {
            aiButton.postDelayed(aiButtonIcon::animate, 220);
            topAiButton.postDelayed(topAiButtonIcon::animate, 220);
        }
//
//            if (aiHint != null) {
//                aiHint.hide();
//                aiHint = null;
//            }
//
//            if (
//                MessagesController.getGlobalMainSettings().getInt("aihintshown", 0) < 3
//            ) {
//                final HintView2 thisHint = aiHint = new HintView2(getContext(), HintView2.DIRECTION_BOTTOM);
//                aiHint.setText(getString(R.string.AIEditorHint));
//                aiHint.setJointPx(1f, -aiButton.getWidth() / 2f + dp(4));
//                addView(aiHint, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 200, Gravity.TOP, 0, -200 + 4, 0, 0));
//                aiHint.setOnHiddenListener(() -> removeView(thisHint));
//                aiHint.setDuration(4000L);
//                aiHint.show();
//                MessagesController.getGlobalMainSettings().edit().putInt("aihintshown",
//                        MessagesController.getGlobalMainSettings().getInt("aihintshown", 0) + 1
//                ).apply();
//            }
//        } else {
//            if (aiHint != null) {
//                aiHint.hide();
//                aiHint = null;
//            }
//        }
    }

    private static boolean checkContactsPermission(Context context) {
        return Build.VERSION.SDK_INT < 23 || ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean isMoneyTabRecipient(TLGen_User user) {
        return user != null
                && !UserObject.isUserSelf(user)
                && !UserObject.isBot(user)
                && !UserObject.isDeleted(user)
                && !UserObject.isService(user.id)
                && !UserObject.isReplyUser(user)
                && !UserObject.isAnonymous(user)
                && user.id != UserObject.VERIFY
                && !MessagesController.isSupportUser(user);
    }

    private static boolean checkMusicPermission(Context context) {
        return Build.VERSION.SDK_INT < 23 || ContextCompat.checkSelfPermission(context, Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private class ButtonsAdapter extends RecyclerListView.SelectionAdapter {
        private final static int VIEW_TYPE_BUTTON = 0, VIEW_TYPE_BOT_BUTTON = 1;

        private Context mContext;
        private int galleryButton;

        private int attachBotsStartRow;
        private int attachBotsEndRow;
        private List<TLGen_AttachMenuBot> attachMenuBots = new ArrayList<>();

        private int documentButton;
        private int moneyButton;
        private int musicButton;
        private int pollButton;
        private int todoButton;
        private int contactButton;
        private int quickRepliesButton;
        private int locationButton;
        private int stickerButton;
        private int emojiButton;
        private int linksButton;
        private int richButton;
        private int buttonsCount;

        public ButtonsAdapter(Context context) {
            mContext = context;
        }

        /** Each tab's own width (its label by the tab's rule), by position; emptied with the data. */
        private final android.util.SparseIntArray naturalWidths = new android.util.SparseIntArray();
        /** Measures labels of tabs that were never laid out; never attached. */
        private AttachButton scratchButton;
        private int spreadAdd, spreadRemainder, spreadCount;

        private CharSequence getTabLabel(int position) {
            if (getItemViewType(position) == VIEW_TYPE_BOT_BUTTON) {
                if (position >= attachBotsStartRow && position < attachBotsEndRow) {
                    return attachMenuBots.get(position - attachBotsStartRow).short_name;
                }
                final int index = position - buttonsCount;
                final ArrayList<TLGen_TopPeer> inlineBots = MediaDataController.getInstance(currentAccount).inlineBots;
                final TLGen_User user = index >= 0 && index < inlineBots.size() ? MessagesController.getInstance(currentAccount).getUser(inlineBots.get(index).peer.user_id) : null;
                return user != null ? org.telegram.messenger.ContactsController.formatName(user.first_name, user.last_name) : "";
            }
            if (position == galleryButton) return getString(R.string.ChatGallery);
            if (position == moneyButton) return getString(R.string.WalletAttachMoney);
            if (position == documentButton) return getString(R.string.ChatDocument);
            if (position == locationButton) return getString(R.string.ChatLocation);
            if (position == musicButton) return getString(R.string.AttachMusic);
            if (position == pollButton) return getString(R.string.Poll);
            if (position == contactButton) return getString(R.string.AttachContact);
            if (position == quickRepliesButton) return getString(R.string.AttachQuickReplies);
            if (position == todoButton) return getString(R.string.Todo);
            if (position == stickerButton) return getString(R.string.ChatSticker);
            if (position == linksButton) return getString(R.string.ChatLink);
            if (position == emojiButton) return getString(R.string.ChatEmoji);
            if (position == richButton) return getString(R.string.AttachArticle);
            return "";
        }

        /** The tab's width without the spread: from its bind, or from its label for a tab not laid out yet. */
        int getNaturalWidth(int position) {
            int width = naturalWidths.get(position, -1);
            if (width < 0) {
                if (scratchButton == null) {
                    scratchButton = new AttachButton(mContext);
                }
                scratchButton.glassTabView.setText(getTabLabel(position));
                width = (int) scratchButton.glassTabView.measureAttachTabWidth();
                naturalWidths.put(position, width);
            }
            return width;
        }

        /** Spreads what is left of {@code targetWidth} over all the tabs; the rest of the division goes to the last. */
        void spreadWidth(int targetWidth) {
            final int count = getItemCount();
            int total = 0;
            for (int i = 0; i < count; i++) {
                total += getNaturalWidth(i);
            }
            spreadCount = count;
            if (count > 0 && total < targetWidth) {
                spreadAdd = (targetWidth - total) / count;
                spreadRemainder = targetWidth - total - spreadAdd * count;
            } else {
                // wider than the strip: the tabs scroll, as they are
                spreadAdd = 0;
                spreadRemainder = 0;
            }
        }

        int getAdditionalWidth(int position) {
            if (position < 0 || position >= spreadCount) {
                return spreadAdd;
            }
            return spreadAdd + (position == spreadCount - 1 ? spreadRemainder : 0);
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_TYPE_BUTTON:
                    view = new AttachButton(mContext);
                    break;
                case VIEW_TYPE_BOT_BUTTON:
                default:
                    view = new AttachBotButton(mContext);
                    break;
            }
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            view.setFocusable(true);
            view.setLayoutParams(new RecyclerView.LayoutParams(LayoutHelper.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case VIEW_TYPE_BUTTON:
                    AttachButton attachButton = (AttachButton) holder.itemView;
                    attachButton.glassTabView.onPreBind();
                    boolean err = false;
                    boolean needPremium = false;
                    if (position == galleryButton) {
                        attachButton.setTextAndIcon(1, getString(R.string.ChatGallery), GlassTabView.TabAnimation.GALLERY);
                        attachButton.setTag(1);
                        err = !checkPhotoAndCameraPermission(mContext);
                    } else if (position == moneyButton) {
                        attachButton.setTextAndIcon(LAYOUT_TYPE_MONEY, getString(R.string.WalletAttachMoney), GlassTabView.TabAnimation.GRAM);
                        attachButton.setTag(LAYOUT_TYPE_MONEY);
                    } else if (position == documentButton) {
                        attachButton.setTextAndIcon(4, getString(R.string.ChatDocument), GlassTabView.TabAnimation.FILES);
                        attachButton.setTag(4);
                        err = !checkPhotoAndDocumentsPermission(mContext);
                    } else if (position == locationButton) {
                        attachButton.setTextAndIcon(6, getString(R.string.ChatLocation), GlassTabView.TabAnimation.LOCATION);
                        attachButton.setTag(6);
                    } else if (position == musicButton) {
                        attachButton.setTextAndIcon(3, getString(R.string.AttachMusic), GlassTabView.TabAnimation.MUSIC);
                        attachButton.setTag(3);
                        err = !checkMusicPermission(mContext);
                    } else if (position == pollButton) {
                        attachButton.setTextAndIcon(9, getString(R.string.Poll), GlassTabView.TabAnimation.POLL);
                        attachButton.setTag(9);
                    } else if (position == contactButton) {
                        attachButton.setTextAndIcon(5, getString(R.string.AttachContact), GlassTabView.TabAnimation.CONTACTS);
                        attachButton.setTag(5);
                        err = !checkContactsPermission(mContext);
                    } else if (position == quickRepliesButton) {
                        attachButton.setTextAndIcon(11, getString(R.string.AttachQuickReplies), GlassTabView.TabAnimation.REPLIES);
                        attachButton.setTag(11);
                        needPremium = true;
                    } else if (position == todoButton) {
                        attachButton.setTextAndIcon(12, getString(R.string.Todo), GlassTabView.TabAnimation.CHECKLIST);
                        attachButton.setTag(12);
                        needPremium = true;
                    } else if (position == stickerButton) {
                        attachButton.setTextAndIcon(LAYOUT_TYPE_STICKERS, getString(R.string.ChatSticker), GlassTabView.TabAnimation.STICKER);
                        attachButton.setTag(LAYOUT_TYPE_STICKERS);
                    } else if (position == linksButton) {
                        attachButton.setTextAndIcon(LAYOUT_TYPE_LINK, getString(R.string.ChatLink), GlassTabView.TabAnimation.LINK);
                        attachButton.setTag(LAYOUT_TYPE_LINK);
                    } else if (position == emojiButton) {
                        attachButton.setTextAndIcon(LAYOUT_TYPE_EMOJI, getString(R.string.ChatEmoji), GlassTabView.TabAnimation.EMOJI);
                        attachButton.setTag(LAYOUT_TYPE_EMOJI);
                    } else if (position == richButton) {
                        attachButton.setTextAndIcon(LAYOUT_TYPE_RICH, getString(R.string.AttachArticle), GlassTabView.TabAnimation.ARTICLE);
                        attachButton.setTag(LAYOUT_TYPE_RICH);
                        needPremium = !MessagesController.getInstance(currentAccount).storyEntitiesAllowed();
                    }
                    naturalWidths.put(position, (int) attachButton.glassTabView.measureAttachTabWidth());
                    attachButton.glassTabView.setAdditionalWidth(getAdditionalWidth(position));
                    attachButton.glassTabView.setCounter(err ? "!" : null, err, false);
                    attachButton.glassTabView.setPremiumBadge(needPremium && !UserConfig.getInstance(currentAccount).isPremium());
                    // a recycled button (a rebind of all, e.g. after a permission prompt) takes this tab's selection
                    attachButton.updateCheckedState(false);
                    break;
                case VIEW_TYPE_BOT_BUTTON:
                    AttachBotButton child = (AttachBotButton) holder.itemView;
                    child.glassTabView.onPreBind();
                    if (position >= attachBotsStartRow && position < attachBotsEndRow) {
                        position -= attachBotsStartRow;
                        child.setTag(position);
                        TLGen_AttachMenuBot bot = attachMenuBots.get(position);
                        child.setAttachBot(MessagesController.getInstance(currentAccount).getUser(bot.bot_id), bot);
                        naturalWidths.put(position + attachBotsStartRow, (int) child.glassTabView.measureAttachTabWidth());
                        child.glassTabView.setAdditionalWidth(getAdditionalWidth(position + attachBotsStartRow));
                        child.updateCheckedState(false);
                        break;
                    }

                    position -= buttonsCount;
                    child.setTag(position);
                    child.setUser(MessagesController.getInstance(currentAccount).getUser(MediaDataController.getInstance(currentAccount).inlineBots.get(position).peer.user_id));
                    naturalWidths.put(position + buttonsCount, (int) child.glassTabView.measureAttachTabWidth());
                    child.glassTabView.setAdditionalWidth(getAdditionalWidth(position + buttonsCount));
                    child.updateCheckedState(false);
                    break;
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            applyAttachButtonColors(holder.itemView);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false;
        }

        @Override
        public int getItemCount() {
            int count = buttonsCount;
            if (!useOriGramBottomPicker() && editingMessageObject == null && baseFragment instanceof ChatActivity && !articlePicker && !isPollAttach) {
                count += MediaDataController.getInstance(currentAccount).inlineBots.size();
            }
            return count;
        }

        boolean hasOverflowInlineBots() {
            return useOriGramBottomPicker() && !MediaDataController.getInstance(currentAccount).inlineBots.isEmpty();
        }

        boolean hasOverflowBots() {
            return useOriGramBottomPicker() && (!attachMenuBots.isEmpty() || hasOverflowInlineBots());
        }

        @Override
        public void notifyDataSetChanged() {
            attachMenuBots.clear();
            buttonsCount = 0;
            galleryButton = -1;
            documentButton = -1;
            moneyButton = -1;
            musicButton = -1;
            pollButton = -1;
            todoButton = -1;
            contactButton = -1;
            quickRepliesButton = -1;
            locationButton = -1;
            stickerButton = -1;
            linksButton = -1;
            richButton = -1;
            emojiButton = -1;
            attachBotsStartRow = -1;
            attachBotsEndRow = -1;
            moneyButton = -1;

            if (articlePicker || isPollAttach) {
                galleryButton = buttonsCount++;
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_DOCUMENTS)) {
                    documentButton = buttonsCount++;
                }
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_STICKERS)) {
                    stickerButton = buttonsCount++;
                }
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_EMOJI)) {
                    emojiButton = buttonsCount++;
                }
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_MUSIC)) {
                    musicButton = buttonsCount++;
                }
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_LOCATION)) {
                    locationButton = buttonsCount++;
                }
                if (pollAllowedLayouts == 0 || BitwiseUtils.hasFlag(pollAllowedLayouts, 1 << LAYOUT_TYPE_LINK)) {
                    linksButton = buttonsCount++;
                }
            } else if (!(baseFragment instanceof ChatActivity)) {
                galleryButton = buttonsCount++;
                documentButton = buttonsCount++;
                if (allowEnterCaption) {
                    musicButton = buttonsCount++;
                }
            } else if (editingMessageObject != null) {
                if (editType == EDITMEDIA_TYPE_ANY) {
                    galleryButton = buttonsCount++;
                    documentButton = buttonsCount++;
                    musicButton = buttonsCount++;
                } else {
                    if (editType == EDITMEDIA_TYPE_PHOTOVIDEO) {
                        galleryButton = buttonsCount++;
                    }
                    if (editType == EDITMEDIA_TYPE_FILE) {
                        documentButton = buttonsCount++;
                    }
                    if (editType == EDITMEDIA_TYPE_MUSIC) {
                        musicButton = buttonsCount++;
                    }
                }
            } else {
                TLGen_User user = baseFragment instanceof ChatActivity ? ((ChatActivity) baseFragment).getCurrentUser() : null;
                TLGen_Chat chat = baseFragment instanceof ChatActivity ? ((ChatActivity) baseFragment).getCurrentChat() : null;
                final boolean paidUser = user != null && ((ChatActivity) baseFragment).getMessagesController().getSendPaidMessagesStars(user.id) > 0;
                galleryButton = buttonsCount++;
                documentButton = buttonsCount++;
                if (MessagesController.getInstance(currentAccount).config.walletAvailable.get() && ((ChatActivity) baseFragment).getChatMode() == ChatActivity.MODE_DEFAULT && isMoneyTabRecipient(user)) {
                    moneyButton = buttonsCount++;
                }

                if (plainTextEnabled) {
                    locationButton = buttonsCount++;
                }
                if (plainTextEnabled && MessagesController.getInstance(currentAccount).richEditorAvailable()) {
                    richButton = buttonsCount++;
                }

                if (pollsEnabled) {
                    pollButton = buttonsCount++;
                }
                if (plainTextEnabled) {
                    contactButton = buttonsCount++;
                }
                musicButton = buttonsCount++;
                if (todoEnabled) {
                    todoButton = buttonsCount++;
                }
                if (baseFragment instanceof ChatActivity && ((ChatActivity) baseFragment).getChatMode() == 0 && user != null && !paidUser && !user.bot && QuickRepliesController.getInstance(currentAccount).hasReplies()) {
                    quickRepliesButton = buttonsCount++;
                }

                if ((photosEnabled || videosEnabled) && !paidUser && (chat == null || !ChatObject.isMonoForum(chat))) {
                    if (baseFragment instanceof ChatActivity && !((ChatActivity) baseFragment).isInScheduleMode() && !((ChatActivity) baseFragment).isSecretChat() && ((ChatActivity) baseFragment).getChatMode() != ChatActivity.MODE_QUICK_REPLIES) {
                        ChatActivity chatActivity = (ChatActivity) baseFragment;

                        attachBotsStartRow = buttonsCount;
                        attachMenuBots.clear();
                        for (TLGen_AttachMenuBot bot : MediaDataController.getInstance(currentAccount).getAttachMenuBots().bots) {
                            if (bot.show_in_attach_menu && MediaDataController.canShowAttachMenuBot(bot, chatActivity.getCurrentChat() != null ? chatActivity.getCurrentChat() : chatActivity.getCurrentUser())) {
                                attachMenuBots.add(bot);
                            }
                        }

                        if (!useOriGramBottomPicker()) buttonsCount += attachMenuBots.size();
                        attachBotsEndRow = buttonsCount;
                    }
                }
            }
            naturalWidths.clear();
            super.notifyDataSetChanged();
            updateOriGramBottomPickerActions();
        }

        public int getButtonsCount() {
            return buttonsCount;
        }

        @Override
        public int getItemViewType(int position) {
            if (position < buttonsCount) {
                if (position >= attachBotsStartRow && position < attachBotsEndRow) {
                    return VIEW_TYPE_BOT_BUTTON;
                }
                return VIEW_TYPE_BUTTON;
            }
            return VIEW_TYPE_BOT_BUTTON;
        }
    }

    /** Absolute translation at which even the edge-to-edge content has left the window. */
    private float getSharedAttachmentCloseTarget(AttachSheetMetrics m) {
        final float drawnTop = Math.max(0f, attachmentVisualTop(m));
        // The fullscreen body starts above sheetTop. Leave enough travel to
        // carry its last visible pixels through the system navigation inset.
        return Math.max(containerView.getTranslationY(),
                m.containerHeight - drawnTop + Math.max(dp(10), m.insetBottom));
    }

    @Override
    protected long getCloseAnimationDuration() {
        if (!Float.isNaN(oriGramBackCloseTarget) && containerView != null) {
            return OriGramSheetMotion.backCloseDuration(containerView, oriGramBackCloseTarget);
        }
        if (closingBelowAttachmentMinimum && inertialAttachmentExitSpeed > 0f && containerView != null) {
            return attachmentExitDuration(getCloseAnimationTranslationY() - containerView.getTranslationY(),
                    inertialAttachmentExitSpeed);
        }
        return closingBelowAttachmentMinimum ? 360 : super.getCloseAnimationDuration();
    }

    @Override
    protected android.view.animation.Interpolator getCloseAnimationInterpolator() {
        if (Float.isFinite(oriGramBackCloseTarget)) {
            // Avoid exhausting almost all motion before the last strip has
            // passed the navigation bar. Keep the standard close deceleration.
            return usesSharedAttachmentSheet() ? CubicBezierInterpolator.EASE_OUT
                    : CubicBezierInterpolator.EASE_OUT_QUINT;
        }
        if (closingBelowAttachmentMinimum && inertialAttachmentExitSpeed > 0f && containerView != null) {
            final float distance = getCloseAnimationTranslationY() - containerView.getTranslationY();
            return attachmentExitCurve(distance, attachmentExitDuration(distance, inertialAttachmentExitSpeed),
                    inertialAttachmentExitSpeed);
        }
        return closingBelowAttachmentMinimum ? CubicBezierInterpolator.EASE_BOTH : super.getCloseAnimationInterpolator();
    }

    @Override
    protected float getCloseAnimationTranslationY() {
        if (!Float.isNaN(oriGramBackCloseTarget)) return oriGramBackCloseTarget;
        if (closingBelowAttachmentMinimum && containerView != null) {
            // The manually lowered sheet is already almost offscreen. Animate only the remaining visible distance.
            return containerView.getTranslationY() + Math.max(dp(8), sheetMetrics.containerHeight - sheetMetrics.sheetTop) + dp(10);
        }
        return super.getCloseAnimationTranslationY();
    }

    @Override
    protected boolean onCustomCloseAnimation() {
        if (gramLayout != null && currentAttachLayout == gramLayout) {
            AnimatorSet animation = gramLayout.createSendTransition(() -> {
                currentSheetAnimation = null;
                currentSheetAnimationType = 0;
                dismissInternal();
            });
            if (animation != null) {
                currentSheetAnimation = animation;
                currentSheetAnimationType = 2;
                return true;
            }
        }
        return super.onCustomCloseAnimation();
    }

    public boolean isGramSendDismissalInProgress() {
        return gramSendDismissalInProgress;
    }

    public float getGramSendExitTranslationY() {
        return gramSendExitTranslationY;
    }

    public void setGramSendTransitionProgress(float progress) {
        float keyboardTranslation = containerView.getTranslationY() - gramSendExitTranslationY;
        gramSendExitTranslationY = containerView.getHeight() * progress;
        containerView.setTranslationY(keyboardTranslation);
        if (gramLayout != null) gramLayout.setSendTransitionProgress(progress);
        backDrawable.setAlpha(dimBehind ? Math.round(dimBehindAlpha * (1f - progress)) : 0);
        getContainer().invalidate();
    }

    /** dismissInternal removes the window at once, not on the host's idle (see dismissForHostRecreation). */
    private boolean removeFromRootNow;
    /** The window's removal that waits for the host's idle (see dismissInternal). */
    @Nullable
    private Runnable pendingRemoveFromRoot;

    @Override
    public void dismissInternal() {
        if (delegate != null && !removeFromRootNow) {
            final Runnable remove = new Runnable() {
                @Override
                public void run() {
                    if (pendingRemoveFromRoot == this) {
                        pendingRemoveFromRoot = null;
                        removeFromRoot();
                    }
                }
            };
            pendingRemoveFromRoot = remove;
            delegate.doOnIdle(remove);
        } else {
            pendingRemoveFromRoot = null;
            removeFromRoot();
        }
    }

    private void removeFromRoot() {
        clearOriGramHostSwipeDown();
        oriGramHostSwipeOwner = null;
        if (container != null) container.setTranslationX(0f);
        clearOriGramMinimizedAttachment();
        if (baseFragment instanceof ChatActivity) {
            ((ChatActivity) baseFragment).closeOriGramAttachmentMessagePopup();
        }
        finishOriGramChatKeyboard(true);
        if (containerView != null) {
            containerView.setVisibility(View.INVISIBLE);
        }
        // a switch that outlives the close does not finish through destroyed layouts: the next open sets it apart
        // (see resetForOpen)
        if (viewChangeAnimator != null) {
            final Object animator = viewChangeAnimator;
            viewChangeAnimator = null;
            if (animator instanceof Animator) {
                ((Animator) animator).cancel();
            } else if (animator instanceof SpringAnimation) {
                ((SpringAnimation) animator).cancel();
            }
        }
        cancelKeyboardPin();
        releaseHeaderOwner();
        closeHeaderSearch();
        if (simpleActionBar != null) {
            simpleActionBar.closeMenuOverlay(false);
        }
        // Independently preserve unfinished forms in other tabs, including
        // when the active form was sent or transferred into its own draft.
        if (!restrictEphemeralMessageTypes && editingMessageObject == null) {
            final String key = oriGramChatDraftKey();
            boolean stored = false;
            if (pollLayout != null && currentAttachLayout != pollLayout && oriGramFormDraftTransferred != pollLayout) {
                stored = storeOriGramPollDraft(key, pollLayout);
            }
            if (todoLayout != null && currentAttachLayout != todoLayout && oriGramFormDraftTransferred != todoLayout) {
                stored |= storeOriGramPollDraft(key, todoLayout);
            }
            if (key != null && contactsLayout != null && currentAttachLayout != contactsLayout
                    && contactsLayout.getSelectedItemsCount() > 0 && reserveOriGramDraftSlot(contactsLayout)) {
                // The comment field is shared between tabs; do not attach another tab's text.
                final OriGramAttachmentDraft contacts = captureOriGramContactsDraft(contactsLayout, null);
                if (contacts != null) {
                    storeOriGramDraft(key, contacts, contactsLayout);
                    oriGramDraftReservations.remove(contactsLayout);
                    stored = true;
                }
            }
            if (key != null && documentLayout != null && currentAttachLayout != documentLayout
                    && documentLayout.hasOriGramDocumentSelection() && reserveOriGramDraftSlot(documentLayout)) {
                final OriGramAttachmentDraft documents = captureOriGramDocumentsDraft(null);
                if (documents != null) {
                    storeOriGramDraft(key, documents, documentLayout);
                    oriGramDraftReservations.remove(documentLayout);
                    stored = true;
                }
            }
            if (key != null && audioLayout != null && currentAttachLayout != audioLayout
                    && audioLayout.hasOriGramMusicSelection() && reserveOriGramDraftSlot(audioLayout)) {
                final OriGramAttachmentDraft music = captureOriGramMusicDraft(null);
                if (music != null) {
                    storeOriGramDraft(key, music, audioLayout);
                    oriGramDraftReservations.remove(audioLayout);
                    stored = true;
                }
            }
            if (key != null && locationLayout != null && currentAttachLayout != locationLayout
                    && locationLayout.hasOriGramLocationDraft() && reserveOriGramDraftSlot(locationLayout)) {
                final OriGramAttachmentDraft location = captureOriGramLocationDraft();
                if (location != null) {
                    storeOriGramDraft(key, location, locationLayout);
                    oriGramDraftReservations.remove(locationLayout);
                    stored = true;
                }
            }
            if (stored) ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
        }
        oriGramFormDraftTransferred = null;
        // A reopened draft retains its last committed disk snapshot while the
        // editor owns it. A completed send or explicit dismissal consumes it.
        if (oriGramOpenedDraftInfo != null) {
            if (oriGramPreserveOpenedOnHostDismiss && oriGramOpenedCommittedInfo != null
                    && java.util.Objects.equals(oriGramOpenedDraftKey, oriGramChatDraftKey())) {
                // A failed autosave during host destruction is not an explicit discard.
                java.util.ArrayList<OriGramAttachmentDraft> drafts = oriGramChatMediaDrafts.computeIfAbsent(
                        oriGramOpenedDraftKey, k -> new java.util.ArrayList<>());
                boolean exists = false;
                for (OriGramAttachmentDraft draft : drafts) {
                    if (draft.info.id == oriGramOpenedCommittedInfo.id) { exists = true; break; }
                }
                if (!exists) {
                    OriGramAttachmentDraft previous = new OriGramAttachmentDraft();
                    previous.info = oriGramOpenedCommittedInfo;
                    previous.diskCommitted = true;
                    drafts.add(Math.min(oriGramOpenedDraftIndex, drafts.size()), previous);
                }
            } else {
                OriGramDraftDiskQueue.delete(oriGramOpenedDraftKey, oriGramOpenedDraftInfo.id);
            }
        }
        oriGramPreserveOpenedOnHostDismiss = false;
        final boolean hadOpenedDraft = clearOriGramOpenedDraft();
        clearOriGramDraftReservations();
        if (hadOpenedDraft && baseFragment instanceof ChatActivity) {
            ((ChatActivity) baseFragment).refreshOriGramAttachmentDrafts();
        }
        contactsLayout = null;
        quickRepliesLayout = null;
        audioLayout = null;
        pollLayout = null;
        todoLayout = null;
        locationLayout = null;
        documentLayout = null;
        gramLayout = null;
        stickersLayout = null;
        emojiLayout = null;
        richLayout = null;
        colorsLayout = null;
        for (int i = 0; i < botAttachLayouts.size(); i++) {
            retireBotLayout(botAttachLayouts.valueAt(i));
        }
        botAttachLayouts.clear();
        destroyRetiredBotLayouts();
        for (int a = 1; a < layouts.length; a++) {
            if (layouts[a] == null) {
                continue;
            }
            layouts[a].onDestroy();
            containerView.removeView(layouts[a]);
            layouts[a] = null;
        }
        updateActionBarVisibility(false, false);
        super.dismissInternal();
        // Article pickers are freshly allocated for each open, unlike the reusable chat picker.
        // Destroy their remaining photo layout (index 0) and observers after final removal.
        if (articlePicker) onDestroy();
        runOriGramDeferredComposerTap();
        if (gramSendDismissalInProgress) {
            gramSendDismissalInProgress = false;
            gramSendExitTranslationY = 0f;
            if (baseFragment != null && baseFragment.getFragmentView() != null) {
                ViewCompat.requestApplyInsets(baseFragment.getFragmentView());
            }
        }
    }

    /** Shared attachment sheets plus the standalone map used by auto-theme.
     * Other specialized pickers retain their own window/navigation contracts. */
    public boolean supportsOriGramAttachmentBack() {
        return usesSharedAttachmentSheet() || isAutoThemeLocationPicker;
    }

    private boolean isOriGramAttachmentImeVisible() {
        return isFocusable() && OriGramSheetMotion.isImeVisible(containerView, isKeyboardUp());
    }

    private void hideOriGramAttachmentIme() {
        if (oriGramChatKeyboardMode) {
            hideOriGramChatKeyboard();
            return;
        }
        if (containerView == null) return;
        View focus = containerView.findFocus();
        AndroidUtilities.hideKeyboard(focus != null ? focus : containerView);
    }

    public OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        if (supportsOriGramAttachmentBack() && !isDismissed() && passcodeView.getVisibility() != View.VISIBLE
                && (isOriGramAttachmentImeVisible() || oriGramAttachmentMinimized && oriGramChatKeyboardMode)) {
            return OriGramSheetMotion.BackMotion.consume(container, this::hideOriGramAttachmentIme);
        }
        // An expanded attachment above the chat IME is still a sheet,
        // not an input action. It must receive the full predictive motion.
        if (!supportsOriGramAttachmentBack() || isDismissed() || currentSheetAnimationType == 2
                || currentAttachLayout == null || nextAttachLayout != null
                || oriGramGalleryMinimizing || oriGramGalleryExpanding || oriGramAttachmentMinimized
                || passcodeView.getVisibility() == View.VISIBLE
                || currentAttachLayout == gramLayout || confirmationAlertShown) {
            return null;
        }
        // Latch the local owner for the entire gesture, not only its first
        // frame. Closing a search or a draft must not turn into sheet motion.
        if (headerMenuOverlay != null && headerMenuOverlay.isOpened()
                || simpleHeader && simpleActionBar != null && simpleActionBar.hasBackAction()
                || actionBar.isSearchFieldVisible()
                || getCommentView() != null && getCommentView().isPopupShowing()
                || currentAttachLayout == photoLayout && photoLayout.cameraOpened
                || currentAttachLayout.hasLocalBackAction()
                || currentAttachLayout.getSelectedItemsCount() > 0) {
            final AttachAlertLayout owner = currentAttachLayout;
            return OriGramSheetMotion.BackMotion.consume(container, () -> {
                if (!isDismissed() && currentAttachLayout == owner && nextAttachLayout == null) onBackPressed();
            });
        }
        final boolean opening = currentSheetAnimationType == 1;
        final float visibleY = containerView.getTranslationY();
        final int visibleDim = backDrawable.getAlpha();
        if (!prepareOpeningForOriGramBack()) return null;
        if (currentSheetAnimationType == 1) {
            finishOpenAnimationNow();
            // The spring is no longer writing this translation. Its settled
            // position is the cancellation destination of the Back motion.
            containerView.setTranslationY(0f);
        }
        if (isDismissed() || currentSheetAnimationType != 0) return null;
        computeSheetMetrics();
        // Chat attachments use the live edge; standalone map keeps its
        // normal close geometry rather than borrowing a chat-specific height.
        final float end = Math.max(containerView.getTranslationY(), usesSharedAttachmentSheet()
                ? getSharedAttachmentCloseTarget(sheetMetrics)
                : super.getCloseAnimationTranslationY());
        OriGramSheetMotion.BackMotion motion = OriGramSheetMotion.BackMotion.begin(containerView, end, backDrawable, () -> {
            containerView.invalidate();
            container.invalidate();
        }, () -> {
            oriGramBackCloseTarget = end;
            try {
                onBackPressed();
                return isDismissed();
            } finally {
                oriGramBackCloseTarget = Float.NaN;
            }
        });
        if (motion != null && opening) motion.fromOpening(visibleY, visibleDim);
        return motion == null ? null : motion.withDismissHint(value -> {
            oriGramPredictiveDismissHint = value;
            containerView.invalidate();
        });
    }

    @Override
    public void onBackPressed() {
        if (oriGramGalleryMinimizing || oriGramGalleryExpanding) return;
        if (passcodeView.getVisibility() == View.VISIBLE) {
            if (getOwnerActivity() != null) {
                getOwnerActivity().finish();
            }
            return;
        }
        if (oriGramAttachmentMinimized && oriGramChatKeyboardMode
                || supportsOriGramAttachmentBack() && isOriGramAttachmentImeVisible()) {
            hideOriGramAttachmentIme();
            return;
        }
        if (simpleHeader && simpleActionBar != null && simpleActionBar.onBackPressed()) {
            return;
        }
        if (actionBar.isSearchFieldVisible()) {
            actionBar.closeSearchField();
            return;
        }
        if (getCommentView() != null && getCommentView().isPopupShowing()) {
            getCommentView().hidePopup(true);
            return;
        }
        if (currentAttachLayout == null || currentAttachLayout.onBackPressed()) {
            return;
        }
        // Back exits the expanded attachment, not the underlying composer.
        // Leave the host IME alone even when the attachment was docked to it.
        if (oriGramChatKeyboardMode && !oriGramAttachmentMinimized) {
            final boolean predictive = Float.isFinite(oriGramBackCloseTarget) && containerView != null
                    && usesSharedAttachmentSheet();
            final float visibleTop = predictive ? attachmentVisualTop(sheetMetrics) + containerView.getTranslationY() : 0f;
            finishOriGramChatKeyboard(false);
            if (predictive) {
                // Leaving the temporary IME dock changes the sheet geometry.
                // Keep the release edge in place, then finish the dismissal
                // from that exact position using the restored close target.
                final float restoredTop = attachmentVisualTop(sheetMetrics);
                containerView.setTranslationY(visibleTop - restoredTop);
                oriGramBackCloseTarget = getSharedAttachmentCloseTarget(sheetMetrics);
            }
        }
        if (minimizeOriGramGalleryOnBack()) {
            return;
        }
        super.onBackPressed();
    }

    public EditTextEmoji getCommentView() {
        return captionAbove && (currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout) ? topCommentTextView : commentTextView;
    }

    @Override
    public void dismissWithButtonClick(int item) {
        super.dismissWithButtonClick(item);
        currentAttachLayout.onDismissWithButtonClick(item);
    }

    @Override
    protected boolean canDismissWithTouchOutside() {
        return currentAttachLayout.canDismissWithTouchOutside();
    }

    @Override
    protected void onDismissWithTouchOutside() {
        if (headerMenuOverlay != null && headerMenuOverlay.getVisibility() == View.VISIBLE) {
            headerMenuOverlay.close(true);
            return;
        }
        if (oriGramAttachmentMinimized) return;
        if (currentAttachLayout.onDismissWithTouchOutside()) {
            // Outside taps close the modal sheet; retain a selected gallery as
            // a minimized draft rather than delivering the tap to the chat.
            if (!minimizeOriGramGalleryOnBack()) dismiss();
        }
    }

    private boolean confirmationAlertShown = false;
    /** The "Discard selection?" prompt while it is shown. */
    private AlertDialog dismissPrompt;

    /**
     * The host's view is rebuilt (ChatActivity on a fold or unfold) and this sheet is destroyed with it: it closes now,
     * with no prompt (an open one is dismissed, the selection and the caption are lost), no camera animation, no close
     * animation, and its window is removed at once (not on the host's idle, which the rebuild may not reach). The
     * close runs the hooks of a normal one (onDismissAnimationStart, dismissInternal), so the host restores its own
     * window. The windows this sheet opened over itself close first: the photo viewer opened from the gallery, the send
     * options and the schedule picker.
     */
    public void dismissForHostRecreation() {
        oriGramPreserveOpenedOnHostDismiss = true;
        if (dismissPrompt != null) {
            final AlertDialog dialog = dismissPrompt;
            dismissPrompt = null;
            dialog.dismiss();
        }
        if (pollLayout != null) {
            pollLayout.dismissForHostRecreation();
        }
        if (todoLayout != null) {
            todoLayout.dismissForHostRecreation();
        }
        closeWindowsOverSheet();
        allowPassConfirmationAlert = true;
        if (photoLayout != null) {
            photoLayout.closeCamera(false);
        }
        if (commentTextView != null) {
            AndroidUtilities.hideKeyboard(commentTextView.getEditText());
        }
        if (topCommentTextView != null) {
            AndroidUtilities.hideKeyboard(topCommentTextView.getEditText());
        }
        finishOpenAnimationNow();
        if (pendingRemoveFromRoot != null) {
            // closed already: only the window's removal waits for the host's idle
            pendingRemoveFromRoot = null;
            removeFromRoot();
        } else {
            beginDismissNow();
            removeFromRootNow = true;
            try {
                dismissInternal();
            } finally {
                removeFromRootNow = false;
            }
        }
        if (photoLayout != null) {
            photoLayout.hideCamera(true);
        }
    }

    /** Closes the windows this sheet opened over itself, which act on it (see dismissForHostRecreation). */
    private void closeWindowsOverSheet() {
        if (PhotoViewer.hasInstance() && PhotoViewer.getInstance().isVisible() && PhotoViewer.getInstance().getParentAlert() == this) {
            PhotoViewer.getInstance().closePhoto(false, true);
        }
        if (messageSendPreview != null) {
            final MessageSendPreview preview = messageSendPreview;
            messageSendPreview = null;
            preview.dismiss(false);
        }
        if (scheduleDatePicker != null) {
            final BottomSheet picker = scheduleDatePicker;
            scheduleDatePicker = null;
            if (picker.isShowing()) {
                picker.dismiss();
            }
        }
    }

    private void trackScheduleDatePicker(@Nullable BottomSheet.Builder picker) {
        scheduleDatePicker = picker != null ? picker.create() : null;
    }
    protected boolean allowPassConfirmationAlert = false;

    public void dismiss(boolean passConfirmationAlert) {
        if (passConfirmationAlert) {
            this.allowPassConfirmationAlert = passConfirmationAlert;
        }
        this.dismiss();
    }

    @Override
    public void dismiss() {
        // An ordinary dismissal of the minimized gallery is navigation,
        // not the explicit downward swipe (which calls dismiss(true)).
        if (!allowPassConfirmationAlert && (oriGramAttachmentMinimized || currentAttachLayout instanceof ChatAttachAlertPollLayout
                || currentAttachLayout instanceof ChatAttachAlertContactsLayout || currentAttachLayout instanceof ChatAttachAlertDocumentLayout
                || currentAttachLayout instanceof ChatAttachAlertAudioLayout || currentAttachLayout instanceof ChatAttachAlertLocationLayout)
                && saveOriGramChatMediaDraft()) return;
        if (!allowPassConfirmationAlert && currentAttachLayout instanceof ChatAttachAlertPollLayout
                && hasOriGramDraftContent(currentAttachLayout) && isOriGramDraftLimitReached(currentAttachLayout)
                && !((ChatAttachAlertPollLayout) currentAttachLayout).confirmHeaderDismiss()) return;
        stopMediaHeaderFling();
        releaseMediaHeaderDrag();
        if (locationSearchReturnAnimator != null) {
            manualLocationTop = sheetMetrics.sheetTop;
            locationSearchTop = locationSearchHighestTop = -1f;
            cancelLocationSearchReturn();
        }
        // The map's onDismiss destroys the provider; keep it alive if the
        // user is still deciding whether to discard an unsaved pin.
        final boolean locationDismiss = currentAttachLayout == locationLayout && locationLayout != null;
        if ((!locationDismiss && currentAttachLayout.onDismiss()) || isDismissed()) {
            return;
        }
        gramSendDismissalInProgress = currentAttachLayout == gramLayout && gramLayout != null && gramLayout.hasQueuedSend();
        final boolean ownsInput = !isOriGramChatAttachment() || isFocusable();
        if (ownsInput && !gramSendDismissalInProgress && commentTextView != null) {
            hideSoftInput(commentTextView.getEditText());
        }
        if (ownsInput && !gramSendDismissalInProgress && topCommentTextView != null) {
            hideSoftInput(topCommentTextView.getEditText());
        }
        BaseFragment baseFragment = this.baseFragment;
        if (baseFragment == null) {
            baseFragment = LaunchActivity.getLastFragment();
        }
        if (!allowPassConfirmationAlert && baseFragment != null && !isPhotoPicker
                && (currentAttachLayout.getSelectedItemsCount() > 0
                    || locationDismiss && usesOriGramDraftLimit() && locationLayout.hasOriGramLocationDraft())) {
            if (confirmationAlertShown) {
                return;
            }
            confirmationAlertShown = true;
            final AlertDialog dialog =
                new AlertDialog.Builder(baseFragment.getParentActivity(), resourcesProvider)
                    .setTitle(getString(isOriGramDraftLimitReached(currentAttachLayout)
                            ? R.string.OriGramAttachmentDraftLimitTitle : R.string.DiscardSelectionAlertTitle))
                    .setMessage(getString(isOriGramDraftLimitReached(currentAttachLayout)
                            ? R.string.OriGramAttachmentDraftLimitDiscard : R.string.DiscardSelectionAlertMessage))
                    .setPositiveButton(getString(R.string.Discard), (dialogInterface, i) -> {
                        allowPassConfirmationAlert = true;
                        dismiss();
                    })
                    .setNegativeButton(getString(R.string.Cancel), (di, which) -> onDismissPromptCancelled())
                    // the sheet is back at rest behind the prompt already (a refused drag-dismiss returns it)
                    .setOnCancelListener(di -> onDismissPromptCancelled())
                    .setOnPreDismissListener(di -> {
                        confirmationAlertShown = false;
                        if (dismissPrompt == di) {
                            dismissPrompt = null;
                        }
                    })
                    .create();
            dismissPrompt = dialog;
            dialog.show();
            TextView button = (TextView) dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            if (button != null) {
                ThemeBind.textColor(button, Theme.key_text_RedBold, resourcesProvider);
            }
            return;
        }
        if (locationDismiss && (currentAttachLayout.onDismiss() || isDismissed())) return;
        for (int a = 0; a < layouts.length; a++) {
            if (layouts[a] != null && currentAttachLayout != layouts[a]) {
                layouts[a].onDismiss();
            }
        }
        AndroidUtilities.setNavigationBarColor(this, ColorUtils.setAlphaComponent(getThemedColor(Theme.key_windowBackgroundGray), 0), true, tcolor -> {
            containerView.invalidate();
        });
        if (baseFragment != null) {
            AndroidUtilities.setLightStatusBar(this, baseFragment.isLightStatusBar());
        }
        captionLimitBulletinShown = false;
        super.dismiss();
        allowPassConfirmationAlert = false;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (currentAttachLayout.onSheetKeyDown(keyCode, event)) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void setAllowNestedScroll(boolean allowNestedScroll) {
        this.allowNestedScroll = allowNestedScroll;
    }

    public BaseFragment getBaseFragment() {
        return baseFragment;
    }

    public EditTextEmoji getCommentTextView() {
        return commentTextView;
    }

    public ChatAttachAlertDocumentLayout getDocumentLayout() {
        return documentLayout;
    }

    public void setAllowEnterCaption(boolean allowEnterCaption) {
        this.allowEnterCaption = allowEnterCaption;
    }

    public void setAudioSelectDelegate(ChatAttachAlertAudioLayout.AudioSelectDelegate audioSelectDelegate) {
        this.audioSelectDelegate = audioSelectDelegate;
    }

    public void setDocumentsDelegate(ChatAttachAlertDocumentLayout.DocumentSelectActivityDelegate documentsDelegate) {
        this.documentsDelegate = documentsDelegate;
    }

    private void replaceWithText(int start, int len, CharSequence text, boolean parseEmoji) {
        if (getCommentView() == null) {
            return;
        }
        try {
            SpannableStringBuilder builder = new SpannableStringBuilder(getCommentView().getText());
            builder.replace(start, start + len, text);
            if (parseEmoji) {
                Emoji.replaceEmoji(builder, getCommentView().getEditText().getPaint().getFontMetricsInt(), false);
            }
            getCommentView().setText(builder);
            getCommentView().setSelection(start + text.length());
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public MentionsContainerView mentionContainer;
    private void createMentionsContainer() {
        mentionContainer = new MentionsContainerView(getContext(), dialogId, 0, LaunchActivity.getLastFragment(), resourcesProvider) {
            @Override
            protected void onScrolled(boolean atTop, boolean atBottom) {
                if (photoLayout != null) {
                    photoLayout.checkCameraViewPosition();
                }
            }

            @Override
            protected void onAnimationScroll() {
                if (photoLayout != null) {
                    photoLayout.checkCameraViewPosition();
                }
            }
        };
        mentionContainer.withDelegate(new MentionsContainerView.Delegate() {
            @Override
            public void replaceText(int start, int len, CharSequence replacingString, boolean allowShort) {
                replaceWithText(start, len, replacingString, allowShort);
            }
            @Override
            public Paint.FontMetricsInt getFontMetrics() {
                return commentTextView.getEditText().getPaint().getFontMetricsInt();
            }
        });
        containerView.addView(mentionContainer, containerView.indexOfChild(frameLayout2), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.LEFT | Gravity.BOTTOM));
        setupMentionContainer(mentionContainer);
        updateCommentTextViewPosition();
    }

    protected void setupMentionContainer(MentionsContainerView mentionContainer) {
        mentionContainer.getAdapter().setAllowStickers(false);
        mentionContainer.getAdapter().setAllowBots(false);
        mentionContainer.getAdapter().setAllowChats(false);
        if (baseFragment instanceof ChatActivity) {
            mentionContainer.getAdapter().setSearchInDialogs(false);
            final ChatActivity chatActivity = (ChatActivity) baseFragment;
            mentionContainer.getAdapter().setUserOrChat(chatActivity.getCurrentUser(), chatActivity.getCurrentChat());
            mentionContainer.getAdapter().setChatInfo(chatActivity.getCurrentChatInfo());
            mentionContainer.getAdapter().setNeedUsernames(chatActivity.getCurrentChat() != null);
        } else {
            mentionContainer.getAdapter().setSearchInDialogs(true);
            mentionContainer.getAdapter().setChatInfo(null);
            mentionContainer.getAdapter().setNeedUsernames(false);
        }
        mentionContainer.getAdapter().setNeedBotContext(false);
    }

    /**
     * Closes the header's open menu, animated. Every item of a header menu closes it: a closing menu no longer takes
     * touches, so nothing under it (the caption above) can be reached through one of its rows.
     */
    public void closeHeaderMenu() {
        if (simpleActionBar != null) {
            simpleActionBar.closeMenuOverlay(true);
        }
        if (selectedMenuItem != null) {
            selectedMenuItem.closeSubMenu();
        }
    }

    public void setCaptionAbove(boolean above) {
        setCaptionAbove(above, true);
    }
    public void setCaptionAbove(boolean above, boolean animated) {
        animatorCaptionAbove.setValue(above, animated);

        final EditTextEmoji fromView = getCommentView();
        captionAbove = above;
        final EditTextEmoji toView = getCommentView();

        final boolean allowCaption = (frameLayout2.getTag() != null);
        final boolean allowCaptionAbove = currentAttachLayout == photoLayout || currentAttachLayout == photoPreviewLayout;
        final boolean showAbove = captionAbove && allowCaptionAbove;
        if (animated) {
            topCommentContainer.setVisibility(allowCaption ? View.VISIBLE : View.GONE);
            topCommentContainer.animate()
                .alpha(showAbove && allowCaption ? 1.0f : 0.0f)
                .setDuration(320)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .setUpdateListener(a -> {
                    updatedTopCaptionHeight();
                })
                .withEndAction(() -> {
                    if (!(showAbove && allowCaption)) {
                        topCommentContainer.setVisibility(View.GONE);
                    }
                    updatedTopCaptionHeight();
                })
                .start();

            captionContainer.setVisibility(View.VISIBLE);
            captionContainer.animate()
                .translationY(!showAbove && allowCaption ? 0 : captionContainer.getMeasuredHeight())
                .alpha(!showAbove && allowCaption ? 1.0f : 0.0f)
                .setDuration(320)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .setUpdateListener(a -> {
                    frameLayout2.invalidate();
                })
                .withEndAction(() -> {
                    if (showAbove || !allowCaption) {
                        captionContainer.setVisibility(View.GONE);
                    }
                })
                .start();
        } else {
            topCommentContainer.setVisibility(showAbove && allowCaption ? View.VISIBLE : View.GONE);
            topCommentContainer.setAlpha(showAbove && allowCaption ? 1.0f : 0.0f);
            updatedTopCaptionHeight();

            captionContainer.setAlpha(!showAbove && allowCaption ? 1.0f : 0.0f);
            captionContainer.setTranslationY(!showAbove && allowCaption ? 0 : captionContainer.getMeasuredHeight());
            captionContainer.setVisibility(!showAbove && allowCaption ? View.VISIBLE : View.GONE);
        }

        if (fromView != toView) {
            fromView.hidePopup(true);
            toView.setText(AnimatedEmojiSpan.cloneSpans(fromView.getText()));
            toView.getEditText().setAllowTextEntitiesIntersection(fromView.getEditText().getAllowTextEntitiesIntersection());
            if (fromView.getEditText().isFocused()) {
                toView.getEditText().requestFocus();
                toView.getEditText().setSelection(
                        fromView.getEditText().getSelectionStart(),
                        fromView.getEditText().getSelectionEnd()
                );
            }
        }

        AndroidUtilities.runOnUIThread(() -> {
            final EditTextEmoji editText = captionAbove ? topCommentTextView : commentTextView;
            showAiButton(editText.getEditText().getLineCount() > 2 && !TextUtils.isEmpty(editText.getText().toString().trim()));
        });
    }

    private void updatedTopCaptionHeight() {
        updateSelectedPosition();
        sizeNotifierFrameLayout.invalidate();
        topCommentContainer.invalidate();
        if (photoLayout != null) {
            photoLayout.checkCameraViewPosition();
        }
        updateCommentTextViewPosition();
        checkUi_writeButtonContainerY();
    }

    private void toggleCaptionAbove() {
        setCaptionAbove(!captionAbove);
    }

    private void checkIsEphemeralMessage(boolean animated) {
        if (baseFragment == null || !(baseFragment instanceof ChatActivity)) {
            return;
        }

        final ChatActivity chatActivity = (ChatActivity) baseFragment;
        final EditTextEmoji textView = (captionAbove ? topCommentTextView : commentTextView);
        final String text = textView != null ? textView.getText().toString() : null;

        final boolean isVisible = editingMessageObject == null
            && (currentAttachLayout == null || currentAttachLayout.getSelectedItemsCount() <= 1)
            && (EphemeralMessagesHelper.getInstance(currentAccount).isEphemeralCommand(text, chatActivity.botInfo)
                || chatActivity.getReplyMessage() != null && chatActivity.getReplyMessage().isEphemeral());

        animatorEphemeralMessageVisibility.setValue(isVisible, animated);
        if (isVisible && isCaptionAbove()) {
            setCaptionAbove(false, animated);
        }
    }



    /* Blur */

    /** What is under the glass of the sheet, captured once per frame; null before Android 12 or with the blur off. */
    private final @Nullable GlassCaptureSourceCanvas glassCaptureSourceCanvas;
    /** The progressive blur of the fades (the header, the bottom): the capture's blurred source, or none. */
    private final @NonNull GlassSource glassBlurredSource;
    /** The navigation bar's protection when no bottom panel covers it (the sheet expanded). */
    private final @Nullable GlassSourceRenderNode iBlur3SourceGlassFrosted;
    private final @Nullable GlassSourceRenderNode iBlur3SourceGlass;
    private final @NonNull GlassSourceColor iBlur3SourceColor;
    private final @NonNull BlurredBackgroundDrawableViewFactory iBlur3FactoryLiquidGlass;
    private final @NonNull BlurredBackgroundDrawableViewFactory iBlur3FactoryFrostedLiquidGlass;
    private final @NonNull BlurredBackgroundDrawableViewFactory iBlur3FactoryFade;

    private final IBlur3Capture iBlur3Capture;

    @SuppressLint("ViewConstructor")
    public static class SearchFadeView extends View {
        private final int bgKeyColor;
        private final Theme.ResourcesProvider resourcesProvider;
        private final GradientProtectionDrawable gradientProtectionDrawable = new GradientProtectionDrawable(WindowInsetsCompat.Side.TOP);
        private final GradientProtectionDrawable gradientProtectionDrawable2 = new GradientProtectionDrawable(WindowInsetsCompat.Side.TOP);

        private int boundsWidth = -1, boundsStatusBar = -1;

        public SearchFadeView(Context context, int bgKeyColor, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;
            this.bgKeyColor = bgKeyColor;
        }

        private int getStatusBarInset() {
            final androidx.core.view.WindowInsetsCompat rootInsets = androidx.core.view.ViewCompat.getRootWindowInsets(this);
            return rootInsets != null ? AndroidUtilities.getDefaultWindowInsets(rootInsets, false).top : AndroidUtilities.statusBarHeight;
        }

        private void updateBounds() {
            final int w = getWidth();
            final int statusBar = getStatusBarInset();
            if (w == boundsWidth && statusBar == boundsStatusBar) {
                return;
            }
            boundsWidth = w;
            boundsStatusBar = statusBar;
            gradientProtectionDrawable.setInsets(0, statusBar + dp(12), 0, 0);
            gradientProtectionDrawable.setBounds(0, 0, w, statusBar + dp(12 + 40));
            gradientProtectionDrawable2.setInsets(0, statusBar / 3, 0, 0);
            gradientProtectionDrawable2.setBounds(0, 0, w, statusBar);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updateBounds();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            updateBounds();
            gradientProtectionDrawable.setColor(Theme.multAlpha(Theme.getColor(bgKeyColor, resourcesProvider), 0.5f));
            gradientProtectionDrawable.draw(canvas);
            gradientProtectionDrawable2.setColor(Theme.multAlpha(Theme.getColor(bgKeyColor, resourcesProvider), 0.95f));
            gradientProtectionDrawable2.draw(canvas);
        }
    }

    /**
     * The top fade of a layout whose panels float over its list (a search field) instead of the header: the sheet's
     * progressive blur, from the view's top to 5.33 dp under the panels' glass (as under the caption above). The layout
     * places it right under the panels and shows it while its list goes under them.
     */
    public static class LayoutTopFadeView extends View {

        public interface GlassBottom {
            /** The lowest bottom of the panels' glass, in this view's coordinates. */
            float get();
        }

        private final ChatAttachAlert parentAlert;
        private final GlassFadeBlurredDrawable drawable;
        private final GlassBottom glassBottom;

        public LayoutTopFadeView(Context context, @NonNull ChatAttachAlert parentAlert, @NonNull GlassBottom glassBottom) {
            super(context);
            this.parentAlert = parentAlert;
            this.glassBottom = glassBottom;
            drawable = (GlassFadeBlurredDrawable) BaseFragmentSimpleGlass.createActionBarFadeDrawable(parentAlert.glassEngine, parentAlert.glassBlurredSource, parentAlert.iBlur3SourceColor, this);
            drawable.setCallback(this);
            drawable.setAlpha(0);
            parentAlert.layoutTopFades.add(drawable);
            setVisibility(INVISIBLE);
        }

        /** 0..1: how much the fade is shown (the drawable's alpha, not the view's). */
        public void setFadeAlpha(float alpha) {
            final int a = (int) (255 * alpha);
            if (drawable.getAlpha() != a) {
                drawable.setAlpha(a);
            }
            setVisibility(a > 0 ? VISIBLE : INVISIBLE);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            final int bottom = Math.min(getHeight(), (int) Math.ceil(glassBottom.get() + dp(5.33f)));
            final Rect bounds = drawable.getBounds();
            if (bounds.right != getWidth() || bounds.bottom != bottom || bounds.left != 0 || bounds.top != 0) {
                drawable.setBounds(0, 0, getWidth(), bottom);
            }
            drawable.draw(canvas);
        }

        @Override
        protected boolean verifyDrawable(@NonNull Drawable who) {
            return who == drawable || super.verifyDrawable(who);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }
    }

    public void onPollAttachFilePicker(Intent data) {
        if (pollLayout != null) {
            pollLayout.onPollAttachFilePicker(data);
        }
    }

    private void invalidateBlurCaptures(int flags) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || glassCaptureSourceCanvas == null || !GlassEngine.getCurrentGlassSettings().isBlurEnabled) {
            return;
        }
        if (BitwiseUtils.hasFlag(flags, GlassEngine.FLAG_INVALIDATED_POSITIONS) || BitwiseUtils.hasFlag(flags, GlassEngine.FLAG_INVALIDATED_SCROLL_EDGES)) {
            final GlassPositionsArray glassPositionsArray = glassEngine.getAllVisibleDrawablesWithDisplayListPositionsMerged();
            // the positions are in the sheet's coordinates (the engine's root)
            glassPositionsArray.clip(0, 0, containerView.getWidth(), containerView.getHeight());
            glassCaptureSourceCanvas.setPositions(glassPositionsArray);
        }
        glassCaptureSourceCanvas.setCapture(iBlur3Capture);
        glassCaptureSourceCanvas.setRootView(containerView);
        glassCaptureSourceCanvas.setAllowDownsample(!glassEngine.hasScrollEdges());
        glassCaptureSourceCanvas.setOffset(glassEngine.getScrollOffsetX(), glassEngine.getScrollOffsetY());
        glassCaptureGeneration++;
        glassCaptureSourceCanvas.invalidate();
    }

    /** Counts the recordings of the capture: what a layout learns in one (e.g. that a part of it is under a glass) is per recording. */
    private int glassCaptureGeneration;

    int getGlassCaptureGeneration() {
        return glassCaptureGeneration;
    }

    @SuppressLint("ViewConstructor")
    public static class AttachSearchField extends FragmentSearchField {
        private final ChatAttachAlert parentAlert;

        public AttachSearchField(Context context, ChatAttachAlert parentAlert, Theme.ResourcesProvider resourcesProvider) {
            super(context, resourcesProvider);
            this.parentAlert = parentAlert;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            parentAlert.makeFocusable(editText, true);
            return super.onInterceptTouchEvent(ev);
        }

        /**
         * Back leaves the search first, as the app's other search fields: a query goes (and the keyboard with it), true;
         * an empty search only loses its focus and Back goes on (false), it closes the sheet.
         */
        public boolean leaveSearch() {
            final boolean keyboard = editText.isFocused() && parentAlert.isKeyboardVisible();
            if (editText.length() == 0 && !keyboard) {
                parentAlert.clearInputFocus(editText);
                return false;
            }
            if (editText.length() > 0) {
                editText.setText("");
            }
            parentAlert.hideSoftInput(editText);
            parentAlert.clearInputFocus(editText);
            return true;
        }
    }
}
