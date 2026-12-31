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
        android.text.SpannableStringBuilder inline = new android.text.SpannableStringBuilder("\uFFFC").append(label);
        inline.setSpan(new android.text.style.ReplacementSpan() {
            @Override public int getSize(android.graphics.Paint paint, CharSequence text, int start, int end,
                                         android.graphics.Paint.FontMetricsInt fm) {
                return AndroidUtilities.dp(30);
            }

            @Override public void draw(Canvas canvas, CharSequence text, int start, int end,
                                       float x, int top, int y, int bottom, android.graphics.Paint paint) {
                int size = AndroidUtilities.dp(24);
                int left = Math.round(x);
                int center = (top + bottom) / 2;
                image.setBounds(left, center - size / 2, left + size, center - size / 2 + size);
                image.draw(canvas);
            }
        }, 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        setText(inline);
        setContentDescription(label);
    }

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

    /** The inline emoji is drawn in TextView layout coordinates, not row coordinates. */
    public android.graphics.Rect getReactionAnchorBounds() {
        android.graphics.Rect bounds = new android.graphics.Rect(image.getBounds());
        if (!bounds.isEmpty()) {
            bounds.offset(getCompoundPaddingLeft() - getScrollX(), getTotalPaddingTop() - getScrollY());
        } else {
            android.text.Layout layout = getLayout();
            int size = AndroidUtilities.dp(24);
            int x = layout == null ? getWidth() / 2 - size / 2
                    : getCompoundPaddingLeft() + Math.round(Math.min(layout.getPrimaryHorizontal(0),
                            layout.getPrimaryHorizontal(1))) - getScrollX();
            int y = getHeight() / 2 - size / 2;
            bounds.set(x, y, x + size, y + size);
        }
        return bounds;
    }

    public void playReaction() { image.play(); }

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
