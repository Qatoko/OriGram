package org.telegram.ui.Components;

import android.text.Editable;
import android.text.Spanned;

import org.telegram.messenger.Emoji;

/** Shared guard for local transformations of a plain composer selection. */
final class OriGramComposerTextRange {
    private OriGramComposerTextRange() {}

    static boolean isPlain(Editable text, int start, int end) {
        if (text == null || start < 0 || end > text.length() || start >= end) return false;
        for (Object span : text.getSpans(start, end, Object.class)) {
            if (text.getSpanStart(span) < end && text.getSpanEnd(span) > start
                    && (span instanceof android.text.style.CharacterStyle || span instanceof android.text.style.ParagraphStyle)
                    && !(span instanceof Emoji.EmojiSpan)) return false;
        }
        // Do not transform transient IME composition.
        for (Object span : text.getSpans(start, end, Object.class)) {
            if ((text.getSpanFlags(span) & Spanned.SPAN_COMPOSING) != 0
                    && text.getSpanStart(span) < end && text.getSpanEnd(span) > start) return false;
        }
        return true;
    }
}
