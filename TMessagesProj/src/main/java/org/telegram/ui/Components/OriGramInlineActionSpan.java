package org.telegram.ui.Components;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.View;

import org.telegram.messenger.OriGramCurrencyText;
import org.telegram.utils.code.highlight.CodeHighlighting;

/** Local display-only semantic spans. They never become Telegram message entities. */
public final class OriGramInlineActionSpan extends ClickableSpan {
    public enum Kind { CURRENCY }
    public final Kind kind;
    public final OriGramCurrencyText.Match currency;

    private OriGramInlineActionSpan(OriGramCurrencyText.Match currency) {
        this.kind = Kind.CURRENCY;
        this.currency = currency;
    }

    public static CharSequence decorate(CharSequence text) {
        if (!org.telegram.messenger.SharedConfig.MessageOption.INLINE_CURRENCY.enabled()
                || text == null || text.length() == 0) return text;
        SpannableString output = null;
        for (OriGramCurrencyText.Match match : OriGramCurrencyText.find(text)) {
            if (text instanceof Spanned && overlaps((Spanned) text, match.start, match.end)) continue;
            if (output == null) output = new SpannableString(text);
            output.setSpan(new OriGramInlineActionSpan(match), match.start, match.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return output == null ? text : output;
    }

    private static boolean overlaps(Spanned text, int start, int end) {
        if (text.getSpans(start, end, ClickableSpan.class).length != 0
                || text.getSpans(start, end, CodeHighlighting.Span.class).length != 0) return true;
        for (TextStyleSpan style : text.getSpans(start, end, TextStyleSpan.class)) {
            TextStyleSpan.TextStyleRun run = style.getTextStyleRun();
            if (run != null && (run.flags & (TextStyleSpan.FLAG_STYLE_MONO | TextStyleSpan.FLAG_STYLE_CODE
                    | TextStyleSpan.FLAG_STYLE_SPOILER | TextStyleSpan.FLAG_STYLE_SPOILER_REVEALED)) != 0) return true;
        }
        return false;
    }

    @Override public void updateDrawState(TextPaint paint) {
        paint.setColor(paint.linkColor);
        paint.setUnderlineText(false);
    }

    @Override public void onClick(View widget) {
        // ChatMessageCell delegates to ChatActivity with the actual touch anchor.
    }
}
