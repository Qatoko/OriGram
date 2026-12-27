package org.telegram.ui.Components;

import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.CharacterStyle;
import android.text.style.ParagraphStyle;
import android.view.Menu;
import android.view.MenuItem;

import org.telegram.messenger.Emoji;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;

/** Bounded, view-local undo history. Unknown rich spans form a safe history boundary. */
final class OriGramComposerHistory implements TextWatcher {
    private static final int MAX_STEPS = 32, MAX_TEXT = 16384, MAX_SPANS = 256;
    interface Enabled { boolean get(); }
    interface Restore { void apply(CharSequence text, int start, int end); }

    private final EditTextCaption editor;
    private final Enabled enabled;
    private final Restore restore;
    private final ArrayDeque<State> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private boolean attached, applying, pending;
    private State current, before;
    private final Runnable commit = this::flush;

    OriGramComposerHistory(EditTextCaption editor, Enabled enabled, Restore restore) {
        this.editor = editor;
        this.enabled = enabled;
        this.restore = restore;
    }

    void attach() {
        if (attached) return;
        attached = true;
        editor.addTextChangedListener(this);
        reset();
    }

    void detach() {
        if (attached) editor.removeTextChangedListener(this);
        attached = false;
        reset();
    }

    void reset() {
        if (applying) return;
        editor.removeCallbacks(commit);
        undo.clear();
        redo.clear();
        pending = false;
        before = null;
        current = active() ? capture() : null;
    }

    private boolean active() { return attached && enabled.get(); }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        if (applying) return;
        if (!active()) { reset(); return; }
        if (!pending) {
            before = capture();
            pending = true;
        }
    }

    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

    @Override public void afterTextChanged(Editable s) {
        if (applying || !active() || !pending) return;
        editor.removeCallbacks(commit);
        editor.post(commit);
    }

    void spansChanged() {
        if (applying) return;
        if (!active()) { reset(); return; }
        if (!pending) {
            before = current;
            pending = true;
        }
        editor.removeCallbacks(commit);
        editor.post(commit);
    }

    void selectionChanged(int start, int end) {
        if (!pending && !applying && current != null) {
            current.start = start;
            current.end = end;
        }
    }

    private void flush() {
        editor.removeCallbacks(commit);
        if (!active()) { reset(); return; }
        if (!pending || applying) return;
        State old = before, next = capture();
        pending = false;
        before = null;
        current = next;
        if (old == null || next == null) {
            undo.clear();
            redo.clear();
            return;
        }
        if (old.same(next)) return;
        push(undo, old);
        redo.clear();
    }

    private void push(ArrayDeque<State> stack, State state) {
        if (stack.size() == MAX_STEPS) stack.removeFirst();
        stack.addLast(state);
    }

    boolean step(boolean forward) {
        if (!active() || applying) return false;
        flush();
        State now = capture();
        ArrayDeque<State> source = forward ? redo : undo;
        ArrayDeque<State> destination = forward ? undo : redo;
        if (now == null || current == null || !now.same(current)) {
            reset();
            return false;
        }
        if (source.isEmpty()) return false;
        State target = source.peekLast();
        SpannableStringBuilder text = target.materialize(editor);
        applying = true;
        try {
            restore.apply(text, clamp(target.start, text.length()), clamp(target.end, text.length()));
        } finally {
            applying = false;
        }
        State result = capture();
        if (result == null || !result.same(target)) {
            reset();
            return false;
        }
        source.removeLast();
        push(destination, now);
        current = result;
        return true;
    }

    private static int clamp(int x, int length) { return x < 0 ? length : Math.min(x, length); }

    boolean updateMenu(Menu menu) {
        if (!active() || menu == null) return false;
        flush();
        boolean a = updateItem(menu, android.R.id.undo, R.string.Undo, !undo.isEmpty());
        boolean b = updateItem(menu, android.R.id.redo, R.string.Redo, !redo.isEmpty());
        return a || b;
    }

    private boolean updateItem(Menu menu, int id, int title, boolean show) {
        MenuItem item = menu.findItem(id);
        if (item == null) {
            if (!show) return false;
            item = menu.add(Menu.NONE, id, Menu.NONE, LocaleController.getString(title));
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            return true;
        }
        boolean changed = item.isVisible() != show || item.isEnabled() != show;
        item.setVisible(show).setEnabled(show);
        return changed;
    }

    private State capture() {
        Editable text = editor.getText();
        if (text == null || text.length() > MAX_TEXT) return null;
        ArrayList<SpanState> spans = new ArrayList<>();
        for (Object span : text.getSpans(0, text.length(), Object.class)) {
            int a = text.getSpanStart(span), b = text.getSpanEnd(span), flags = text.getSpanFlags(span);
            if (a < 0 || b <= a || (flags & Spanned.SPAN_COMPOSING) != 0) continue;
            if (span instanceof Emoji.EmojiSpan || span instanceof QuoteSpan.QuoteStyleSpan
                    || span instanceof QuoteSpan.QuoteCollapsedPart) continue;
            SpanState state;
            if (span.getClass() == TextStyleSpan.class) {
                TextStyleSpan style = (TextStyleSpan) span;
                if (style.getTextStyleRun().urlEntity != null) return null;
                state = new SpanState(a, b, flags, style.composerHistoryKey(), style.copyForComposerHistory());
            } else if (span.getClass() == URLSpanReplacement.class) {
                URLSpanReplacement url = (URLSpanReplacement) span;
                TextStyleSpan.TextStyleRun run = url.getTextStyleRun();
                if (run != null && run.urlEntity != null) return null;
                state = new SpanState(a, b, flags, url.getURL() + ":" + (run == null ? "" : run.flags + ":" + run.header),
                        new URLSpanReplacement(url.getURL(), copyRun(run)));
            } else if (span.getClass() == AnimatedEmojiSpan.class) {
                AnimatedEmojiSpan emoji = (AnimatedEmojiSpan) span;
                if (emoji.getDocumentId() == 0) return null;
                state = new SpanState(a, b, flags, Long.toString(emoji.getDocumentId()), AnimatedEmojiSpan.cloneSpan(emoji, null));
            } else if (span instanceof QuoteSpan) {
                QuoteSpan quote = (QuoteSpan) span;
                state = new SpanState(a, b, flags, Boolean.toString(quote.isCollapsing), quote.isCollapsing);
            } else if (span instanceof CharacterStyle || span instanceof ParagraphStyle) {
                // Do not turn a rich/unknown entity into ordinary text on undo.
                return null;
            } else {
                continue;
            }
            spans.add(state);
            if (spans.size() > MAX_SPANS) return null;
        }
        return new State(text.toString(), spans, editor.getSelectionStart(), editor.getSelectionEnd());
    }

    private static TextStyleSpan.TextStyleRun copyRun(TextStyleSpan.TextStyleRun run) {
        if (run == null) return null;
        TextStyleSpan.TextStyleRun copy = new TextStyleSpan.TextStyleRun(run);
        copy.lng = run.lng;
        return copy;
    }

    private static final class SpanState {
        final int start, end, flags;
        final Object value;
        final String key;
        SpanState(int start, int end, int flags, String key, Object value) {
            this.start = start;
            this.end = end;
            this.flags = flags;
            this.value = value;
            this.key = value.getClass().getName() + ":" + start + ":" + end + ":" + flags + ":" + key;
        }
        void apply(SpannableStringBuilder text, EditTextCaption editor) {
            Object span;
            if (value instanceof TextStyleSpan) {
                span = ((TextStyleSpan) value).copyForComposerHistory();
            } else if (value instanceof URLSpanReplacement) {
                URLSpanReplacement url = (URLSpanReplacement) value;
                span = new URLSpanReplacement(url.getURL(), copyRun(url.getTextStyleRun()));
            } else if (value instanceof AnimatedEmojiSpan) {
                span = AnimatedEmojiSpan.cloneSpan((AnimatedEmojiSpan) value, editor.getPaint().getFontMetricsInt());
            } else {
                QuoteSpan.QuoteStyleSpan style = new QuoteSpan.QuoteStyleSpan();
                QuoteSpan quote = new QuoteSpan(true, (Boolean) value, style);
                style.span = quote;
                quote.start = start;
                quote.end = end;
                text.setSpan(style, start, end, flags);
                span = quote;
            }
            text.setSpan(span, start, end, flags);
        }
    }

    private static final class State {
        final String text;
        final ArrayList<SpanState> spans;
        final ArrayList<String> keys = new ArrayList<>();
        int start, end;
        State(String text, ArrayList<SpanState> spans, int start, int end) {
            this.text = text;
            this.spans = spans;
            this.start = start;
            this.end = end;
            for (SpanState span : spans) keys.add(span.key);
            Collections.sort(keys);
        }
        boolean same(State other) { return other != null && text.equals(other.text) && keys.equals(other.keys); }
        SpannableStringBuilder materialize(EditTextCaption editor) {
            SpannableStringBuilder result = new SpannableStringBuilder(text);
            for (SpanState span : spans) span.apply(result, editor);
            Emoji.replaceEmoji(result, editor.getPaint().getFontMetricsInt(), false, null);
            return result;
        }
    }
}
