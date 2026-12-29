package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

/** A passive, cached-data-only page. Never creates a chat or touches message state. */
public final class OriGramHeaderSwipePreview {
    private final String title, subtitle, message;
    private final boolean outgoing;
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint subtitlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint messagePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint captionPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String caption = OriGramSettingsStrings.ogText("header_swipe_preview");
    private final String unavailable = OriGramSettingsStrings.ogText("header_swipe_preview_unavailable");
    private StaticLayout messageLayout, captionLayout;
    private String fittedTitle, fittedSubtitle;
    private float titleWidth, subtitleWidth;
    private int layoutWidth = -1;

    public OriGramHeaderSwipePreview(String title, CharSequence subtitle, String message, boolean outgoing) {
        this.title = title;
        this.subtitle = subtitle == null ? "" : subtitle.toString();
        this.message = message;
        this.outgoing = outgoing;
        titlePaint.setTypeface(AndroidUtilities.bold());
        titlePaint.setTextSize(dp(17));
        subtitlePaint.setTextSize(dp(13));
        captionPaint.setTextSize(dp(12));
        messagePaint.setTextSize(dp(SharedConfig.fontSize));
    }

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    private static StaticLayout layout(CharSequence text, TextPaint paint, int width, int lines) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(1, width))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(lines).build();
    }

    private void measure(int width) {
        if (width == layoutWidth) return;
        layoutWidth = width;
        fittedTitle = TextUtils.ellipsize(title, titlePaint, Math.max(1, width - dp(28)), TextUtils.TruncateAt.END).toString();
        fittedSubtitle = TextUtils.ellipsize(subtitle, subtitlePaint, Math.max(1, width - dp(28)), TextUtils.TruncateAt.END).toString();
        titleWidth = titlePaint.measureText(fittedTitle);
        subtitleWidth = subtitlePaint.measureText(fittedSubtitle);
        int body = Math.max(1, Math.min(width - dp(48), (int) (width * .80f)));
        messageLayout = TextUtils.isEmpty(message) ? null : layout(message, messagePaint, body, 6);
        if (messageLayout != null) {
            float widest = 0f;
            for (int i = 0; i < messageLayout.getLineCount(); i++) widest = Math.max(widest, messageLayout.getLineWidth(i));
            int fitted = Math.min(body, Math.max(dp(32), (int) Math.ceil(widest) + 1));
            if (fitted < body) messageLayout = layout(message, messagePaint, fitted, 6);
        }
        captionLayout = layout(messageLayout == null ? unavailable : caption, captionPaint,
                Math.max(1, width - dp(32)), 3);
    }

    private static void centerText(Canvas canvas, String text, TextPaint paint, float width, float textWidth, float baseline) {
        if (!TextUtils.isEmpty(text)) canvas.drawText(text, (width - textWidth) / 2f, baseline, paint);
    }

    public void draw(Canvas canvas, int width, int height, int headerHeight) {
        if (width <= 0 || height <= 0) return;
        measure(width);
        canvas.clipRect(0, 0, width, height);
        int header = Math.min(height, Math.max(dp(56), headerHeight));
        surface.setColor(Theme.getColor(Theme.key_windowBackgroundGray) | 0xff000000);
        canvas.drawRect(0, 0, width, height, surface);
        surface.setColor(Theme.getColor(Theme.key_actionBarDefault) | 0xff000000);
        canvas.drawRect(0, 0, width, header, surface);
        titlePaint.setColor(Theme.getColor(Theme.key_actionBarDefaultTitle));
        subtitlePaint.setColor(Theme.getColor(Theme.key_actionBarDefaultSubtitle));
        float center = header - dp(28);
        centerText(canvas, fittedTitle, titlePaint, width, titleWidth, center + (fittedSubtitle.length() == 0 ? dp(5) : -dp(3)));
        centerText(canvas, fittedSubtitle, subtitlePaint, width, subtitleWidth, center + dp(14));
        int bottom = height - dp(28);
        if (messageLayout != null) {
            float bubbleWidth = messageLayout.getWidth() + dp(20);
            float left = outgoing ? width - dp(12) - bubbleWidth : dp(12);
            float top = bottom - messageLayout.getHeight() - dp(20);
            if (top >= header + dp(12)) {
                surface.setColor(Theme.getColor(outgoing ? Theme.key_chat_outBubble : Theme.key_chat_inBubble));
                float radius = Math.max(dp(4), dp(SharedConfig.bubbleRadius));
                canvas.drawRoundRect(left, top, left + bubbleWidth, bottom, radius, radius, surface);
                messagePaint.setColor(Theme.getColor(outgoing ? Theme.key_chat_messageTextOut : Theme.key_chat_messageTextIn));
                int save = canvas.save();
                canvas.translate(left + dp(10), top + dp(10));
                messageLayout.draw(canvas);
                canvas.restoreToCount(save);
                bottom = (int) top - dp(12);
            }
        }
        captionPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        int save = canvas.save();
        canvas.translate(dp(16), Math.max(header + dp(8), bottom - captionLayout.getHeight()));
        captionLayout.draw(canvas);
        canvas.restoreToCount(save);
    }
}
