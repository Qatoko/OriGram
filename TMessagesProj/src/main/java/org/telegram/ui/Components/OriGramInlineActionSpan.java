package org.telegram.ui.Components;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.View;

import org.telegram.messenger.OriGramCurrencyText;
import org.telegram.messenger.OriGramUnitText;
import org.telegram.messenger.SharedConfig;
import org.telegram.utils.code.highlight.CodeHighlighting;

/** Local display-only semantic spans. They never become Telegram message entities. */
public final class OriGramInlineActionSpan extends ClickableSpan {
    public enum Kind { CURRENCY, UNIT, MATH, TIME_ZONE }
    public final Kind kind;
    public final OriGramCurrencyText.Match currency;
    public final OriGramUnitText.Match unit;
    public final OriGramMathText.Match math;
    public final OriGramTimeZoneText.Match timeZone;

    private OriGramInlineActionSpan(OriGramCurrencyText.Match currency) {
        this.kind = Kind.CURRENCY;
        this.currency = currency;
        this.unit = null;
        this.math = null;
        this.timeZone = null;
    }

    private OriGramInlineActionSpan(OriGramUnitText.Match unit) {
        this.kind = Kind.UNIT;
        this.currency = null;
        this.unit = unit;
        this.math = null;
        this.timeZone = null;
    }

    private OriGramInlineActionSpan(OriGramMathText.Match math) {
        this.kind = Kind.MATH;
        this.currency = null;
        this.unit = null;
        this.math = math;
        this.timeZone = null;
    }

    private OriGramInlineActionSpan(OriGramTimeZoneText.Match timeZone) {
        this.kind = Kind.TIME_ZONE;
        this.currency = null;
        this.unit = null;
        this.math = null;
        this.timeZone = timeZone;
    }

    public static CharSequence decorate(CharSequence text) {
        if (SharedConfig.inlineActionMask() == 0 || text == null || text.length() == 0) return text;
        SpannableString output = null;
        if (SharedConfig.MessageOption.INLINE_CURRENCY.enabled()) for (OriGramCurrencyText.Match match : OriGramCurrencyText.find(text)) {
            if (text instanceof Spanned && overlaps((Spanned) text, match.start, match.end)) continue;
            if (output == null) output = new SpannableString(text);
            output.setSpan(new OriGramInlineActionSpan(match), match.start, match.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (SharedConfig.MessageOption.INLINE_UNITS.enabled()) for (OriGramUnitText.Match match : OriGramUnitText.find(text)) {
            CharSequence existing = output == null ? text : output;
            if (existing instanceof Spanned && overlaps((Spanned) existing, match.start, match.end)) continue;
            if (output == null) output = new SpannableString(text);
            output.setSpan(new OriGramInlineActionSpan(match), match.start, match.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (SharedConfig.MessageOption.INLINE_TIME_ZONES.enabled()) for (OriGramTimeZoneText.Match match : OriGramTimeZoneText.find(text)) {
            CharSequence existing = output == null ? text : output;
            if (existing instanceof Spanned && overlaps((Spanned) existing, match.start, match.end)) continue;
            if (output == null) output = new SpannableString(text);
            output.setSpan(new OriGramInlineActionSpan(match), match.start, match.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (SharedConfig.MessageOption.INLINE_MATH.enabled()) for (OriGramMathText.Match match : OriGramMathText.find(text)) {
            CharSequence existing = output == null ? text : output;
            if (existing instanceof Spanned && overlaps((Spanned) existing, match.start, match.end)) continue;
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
        // A second semantic kind remains distinguishable even in monochrome themes.
        paint.setUnderlineText(kind == Kind.UNIT || kind == Kind.TIME_ZONE);
        if (kind == Kind.MATH) paint.setFakeBoldText(true);
    }

    @Override public void onClick(View widget) {
        // ChatMessageCell delegates to ChatActivity with the actual touch anchor.
    }
}
