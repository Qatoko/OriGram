package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.MediaDataController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;

/** The same selected-reaction control in stickers and chat appearance settings. */
public final class OriGramReactionButton extends OriGramActionButton {
    private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable image;
    private int account = -1;
    private String fallbackReaction;

    public OriGramReactionButton(Context context, Theme.ResourcesProvider provider, CharSequence label) {
        super(context, provider, Kind.ACTION, label);
        setTypeface(AndroidUtilities.bold());
        setMaxLines(2);
        image = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(this, AndroidUtilities.dp(24));
    }

    @Override protected int sidePaddingDp() { return 48; }

    public void update(int currentAccount, boolean animated) {
        if (account != currentAccount) {
            account = currentAccount;
            image.set((Drawable) null, false);
            image.setCurrentAccount(account);
            fallbackReaction = null;
            animated = false;
        }
        String reaction = MediaDataController.getInstance(account).getDoubleTapReaction();
        if (reaction != null && reaction.startsWith("animated_")) {
            try {
                long id = Long.parseLong(reaction.substring(9));
                if (id > 0) {
                    fallbackReaction = null;
                    image.set(id, animated);
                    return;
                }
            } catch (NumberFormatException ignored) {}
        }
        TLGen_AvailableReaction available = reaction == null ? null :
                MediaDataController.getInstance(account).getReactionsMap().get(reaction);
        if (available != null && available.static_icon != null) {
            fallbackReaction = null;
            image.set(available.static_icon, animated);
        } else if (reaction != null && !reaction.startsWith("animated_")) {
            if (!reaction.equals(fallbackReaction)) {
                fallbackReaction = reaction;
                image.set(Emoji.getEmojiDrawable(reaction), animated);
            }
        } else {
            fallbackReaction = null;
            image.set((Drawable) null, animated);
        }
    }

    public void playReaction() { image.play(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (image == null) return;
        int size = image.getIntrinsicWidth();
        int left = AndroidUtilities.dp(21);
        int top = (getHeight() - size) / 2;
        image.setBounds(left, top, left + size, top + size);
        image.draw(canvas);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        image.attach();
        if (account >= 0) update(account, false);
    }

    @Override protected void onDetachedFromWindow() {
        image.detach();
        super.onDetachedFromWindow();
    }
}
