package org.telegram.ui.Components;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import java.util.ArrayList;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SharedConfig.MessageOption;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.chat.ChatInputViewsContainer;
import org.telegram.ui.Components.inset.WindowInsetsProvider;
import org.telegram.utils.glass.source.GlassSourceColor;

/** Actual chat input and island with synthetic text/draft metadata, never a live dialog. */
public final class OriGramComposerPreview extends FrameLayout {
    public static final int DRAFT_PREVIEW_HEIGHT_DP = OriGramDraftCapsule.HEIGHT_DP + OriGramDraftCapsule.GAP_DP;
    private final Theme.ResourcesProvider provider;
    private SizeNotifierFrameLayout host;
    private ChatInputViewsContainer island;
    private ChatActivityEnterView composer;
    private GlassSourceColor surface;
    private AlertDialog mediaSample;
    private final ArrayList<ChatAttachAlert.OriGramAttachmentDraftInfo> drafts = new ArrayList<>();
    private int options = -1;
    private int textSize = -1;
    private final Runnable mountPreview = this::mountPreviewNow;
    private final Runnable releasePreview = this::releasePreviewIfDetached;

    public OriGramComposerPreview(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setClipChildren(false);
        setClipToPadding(false);
    }

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        AndroidUtilities.cancelRunOnUIThread(releasePreview);
        AndroidUtilities.cancelRunOnUIThread(mountPreview);
        // RecyclerView can attach/detach the overview while another editor opens.
        // Never mutate its child tree from inside the framework's attach traversal.
        AndroidUtilities.runOnUIThread(mountPreview);
    }

    private void mountPreviewNow() {
        if (!isAttachedToWindow()) return;
        if (composer != null) {
            refreshOptions();
            return;
        }
        Activity activity = AndroidUtilities.findActivity(getContext());
        if (activity == null) return;
        host = new SizeNotifierFrameLayout(getContext());
        host.setClipChildren(false);
        host.setClipToPadding(false);
        island = new ChatInputViewsContainer(getContext());
        island.setClipChildren(false);
        island.setClipToPadding(false);
        island.setWindowInsetsProvider(new WindowInsetsProvider() {
            @Override public float getAnimatedMaxBottomInset() { return 0; }
            @Override public float getAnimatedImeBottomInset() { return 0; }
            @Override public float getAnimatedKeyboardVisibility() { return 0; }
            @Override public int getCurrentMaxBottomInset() { return 0; }
            @Override public Insets getInsets(int type) { return Insets.NONE; }
            @Override public boolean inAppViewIsVisible() { return false; }
            @Override public int getInAppKeyboardRecommendedViewHeight() { return 0; }
        });
        surface = new GlassSourceColor();
        surface.setColor(Theme.getColor(Theme.key_chat_messagePanelBackground, provider));
        BlurredBackgroundDrawable bubble = new BlurredBackgroundDrawable(surface);
        island.setInputIslandBubbleDrawable(bubble);
        island.setUnderKeyboardBackgroundDrawable(new BlurredBackgroundDrawable(surface));
        island.checkInsets();
        island.getInputIslandBubbleContainer().setClipChildren(false);
        final ChatInputViewsContainer inputIsland = island;
        composer = new ChatActivityEnterView(activity, host, null, true, provider, true) {
            @Override protected void onChangedIslandTotalHeight(float height) {
                inputIsland.setInputBubbleHeight(height);
            }
        };
        composer.shouldDrawBackground = false;
        composer.setMinimumHeight(dp(51));
        composer.setViewParentForEmoji(island.getInAppKeyboardBubbleContainer());
        composer.setOriGramPreviewMediaAction(this::showMediaSample);
        composer.setFieldText(OriGramSettingsStrings.ogText("composer_preview_text"), true, true);
        composer.getEditField().setSelection(0);
        // Keep the settings panel visible, like the previous preview; real editing,
        // selection, paste and hardware keys still use the real composer field.
        composer.getEditField().setShowSoftInputOnFocus(false);
        island.getInputIslandBubbleContainer().addView(composer,
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.BOTTOM, 7, 0, 7, 0));
        host.addView(island, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        drafts.clear();
        drafts.add(ChatAttachAlert.OriGramAttachmentDraftInfo.preview(1, false, 3));
        drafts.add(ChatAttachAlert.OriGramAttachmentDraftInfo.preview(2, true, 1));
        applyDrafts();
        addView(host, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        options = textSize = -1;
        refreshOptions();
    }

    private void applyDrafts() {
        if (island == null) return;
        island.setOriGramAttachmentDrafts(drafts, (id, discard, preview) -> {
            if (!discard || id == 0) return;
            drafts.removeIf(info -> info.id == id);
            applyDrafts();
        }, provider);
    }

    public void refreshOptions() {
        if (composer == null || island == null) return;
        int size = SharedConfig.oriGramComposerTextSize();
        int flags = (MessageOption.COMPOSER_INERTIA.enabled() ? 1 : 0)
                | (MessageOption.COMPOSER_KEEP_CARET.enabled() ? 2 : 0)
                | (MessageOption.COMPOSER_CURSOR_ARROW.enabled() ? 4 : 0)
                | (MessageOption.COMPOSER_REMEMBER_POSITION.enabled() ? 8 : 0)
                | (MessageOption.COMPOSER_UNDO.enabled() ? 16 : 0)
                | (MessageOption.COMPOSER_CALCULATOR.enabled() ? 32 : 0)
                | (MessageOption.COMPOSER_QUICK_MEDIA.enabled() ? 64 : 0)
                | (MessageOption.COMPOSER_FLOATING_DRAFTS.enabled() ? 128 : 0);
        if (options != flags || textSize != size) {
            options = flags;
            textSize = size;
            composer.refreshOriGramPreview();
            applyDrafts();
        }
        int color = Theme.getColor(Theme.key_chat_messagePanelBackground, provider);
        if (surface.getColor() != color) {
            surface.setColor(color);
            island.updateColors();
        }
        if (!MessageOption.COMPOSER_QUICK_MEDIA.enabled()) dismissMediaSample();
    }

    private void dismissMediaSample() {
        AlertDialog old = mediaSample;
        mediaSample = null;
        if (old != null) old.dismiss();
    }

    /** Demonstration only: never opens a gallery, EmojiView, or a sending flow. */
    private void showMediaSample(boolean stickers) {
        if (!isAttachedToWindow() || !isShown() || !MessageOption.COMPOSER_QUICK_MEDIA.enabled()) return;
        dismissMediaSample();
        Context context = getContext();
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(8));
        if (stickers) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER);
            for (String emoji : new String[]{"😺", "🐈", "🐾"}) {
                TextView sample = new TextView(context);
                sample.setText(emoji);
                sample.setTextSize(32);
                sample.setGravity(Gravity.CENTER);
                row.addView(sample, new LinearLayout.LayoutParams(0, dp(72), 1f));
            }
            content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        } else {
            ImageView photo = new ImageView(context);
            photo.setImageBitmap(OriGramPreviewAvatars.bitmap(context, OriGramPreviewAvatars.ORIGINAL));
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setContentDescription(OriGramSettingsStrings.ogText("composer_recent_photo"));
            content.addView(photo, new LinearLayout.LayoutParams(-1, dp(136)));
        }
        TextView hint = new TextView(context);
        hint.setTextSize(14);
        hint.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, provider));
        hint.setGravity(Gravity.CENTER);
        hint.setText(OriGramSettingsStrings.ogText(stickers ? "composer_preview_sticker_hint" : "composer_preview_photo_hint"));
        content.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        final AlertDialog dialog = new AlertDialog.Builder(context, provider)
                .setTitle(OriGramSettingsStrings.ogText(stickers ? "composer_recent_stickers" : "composer_recent_photo"))
                .setView(content).setPositiveButton(LocaleController.getString(R.string.OK), null).create();
        mediaSample = dialog;
        dialog.setOnDismissListener(d -> { if (mediaSample == dialog) mediaSample = null; });
        dialog.show();
    }


    @Override protected void onDetachedFromWindow() {
        AndroidUtilities.cancelRunOnUIThread(mountPreview);
        AndroidUtilities.cancelRunOnUIThread(releasePreview);
        super.onDetachedFromWindow();
        // Complete the Android detach traversal before destroying or removing
        // descendants. A recycled row may also be reattached in the same frame.
        AndroidUtilities.runOnUIThread(releasePreview);
    }

    private void releasePreviewIfDetached() {
        if (isAttachedToWindow()) return;
        dismissMediaSample();
        final SizeNotifierFrameLayout oldHost = host;
        final ChatActivityEnterView oldComposer = composer;
        composer = null;
        island = null;
        host = null;
        surface = null;
        drafts.clear();
        if (oldComposer != null) oldComposer.onDestroy();
        if (oldHost != null && oldHost.getParent() == this) removeView(oldHost);
    }
}
