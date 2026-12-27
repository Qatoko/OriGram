package org.telegram.ui.Components;

import android.os.SystemClock;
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
import org.telegram.tgnet.SerializedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;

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
    private static final long GROUP_GAP_MS = 650, GROUP_MAX_MS = 2200;
    private static final int INSERT = 1, BACKSPACE = 2, DELETE_FORWARD = 3;
    private int groupKind;
    private long groupStarted, lastChange;
    private boolean groupEndedWithSpace, separatePending;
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
        separatePending = false;
        endGroup();
        current = active() ? capture() : null;
    }

    private boolean active() { return attached && enabled.get(); }

    private void endGroup() {
        groupKind = 0;
        groupStarted = lastChange = 0;
        groupEndedWithSpace = false;
    }

    /** Explicit actions (paste, formatting, leaving the chat) must not merge with typing. */
    void boundary() {
        if (applying) return;
        flush();
        endGroup();
    }

    private boolean composing() {
        Editable text = editor.getText();
        if (text == null) return false;
        for (Object span : text.getSpans(0, text.length(), Object.class)) {
            if ((text.getSpanFlags(span) & Spanned.SPAN_COMPOSING) != 0) return true;
        }
        return false;
    }

    boolean canStep(boolean forward) {
        if (!active()) { reset(); return false; }
        if (applying || composing()) return false;
        flush();
        if ((forward ? redo : undo).isEmpty()) return false;
        State now = capture();
        if (current == null || !current.same(now)) {
            reset();
            return false;
        }
        return true;
    }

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
        separatePending = true;
        editor.removeCallbacks(commit);
        editor.post(commit);
    }

    void selectionChanged(int start, int end) {
        if (!pending && !applying && current != null) {
            if (current.start != start || current.end != end) endGroup();
            current.start = start;
            current.end = end;
        }
    }

    private void flush() {
        editor.removeCallbacks(commit);
        if (!active()) { reset(); return; }
        if (!pending || applying) return;
        State old = before, next = capture();
        boolean separate = separatePending;
        pending = false;
        separatePending = false;
        before = null;
        current = next;
        if (old == null || next == null) {
            undo.clear();
            redo.clear();
            endGroup();
            return;
        }
        if (old.same(next)) return;
        Change change = separate ? null : simpleChange(old, next);
        long now = SystemClock.uptimeMillis();
        boolean merge = change != null && groupKind == change.kind && !undo.isEmpty() && redo.isEmpty()
                && now - lastChange <= GROUP_GAP_MS && now - groupStarted <= GROUP_MAX_MS
                && !(change.kind == INSERT && groupEndedWithSpace && !change.space);
        if (!merge) {
            push(undo, old);
            endGroup();
            if (change != null) {
                groupKind = change.kind;
                groupStarted = now;
            }
        }
        if (change != null) {
            lastChange = now;
            groupEndedWithSpace = change.space;
        }
        redo.clear();
    }

    private static final class Change {
        final int kind;
        final boolean space;
        Change(int kind, int codePoint) {
            this.kind = kind;
            space = Character.isWhitespace(codePoint);
        }
    }

    // Only adjacent one-code-point plain-text edits may coalesce. A replacement,
    // a selection, a newline, a multi-character paste or rich formatting is atomic.
    private static Change simpleChange(State old, State next) {
        if (!old.spans.isEmpty() || !next.spans.isEmpty()
                || old.start < 0 || old.start != old.end || next.start < 0 || next.start != next.end) return null;
        int a = old.start, b = next.start;
        if (a > old.text.length() || b > next.text.length()) return null;
        int delta = next.text.length() - old.text.length();
        String longer, shorter;
        int offset, size, kind;
        if (delta > 0 && b == a + delta) {
            longer = next.text; shorter = old.text; offset = a; size = delta; kind = INSERT;
        } else if (delta < 0 && b == a + delta) {
            longer = old.text; shorter = next.text; offset = b; size = -delta; kind = BACKSPACE;
        } else if (delta < 0 && b == a) {
            longer = old.text; shorter = next.text; offset = a; size = -delta; kind = DELETE_FORWARD;
        } else {
            return null;
        }
        if (size > 2 || offset < 0 || offset + size > longer.length() || offset > shorter.length()) return null;
        int cp = longer.codePointAt(offset);
        if (Character.charCount(cp) != size || cp == '\n' || cp == '\r'
                || !longer.regionMatches(0, shorter, 0, offset)
                || !longer.regionMatches(offset + size, shorter, offset, shorter.length() - offset)) return null;
        // Never group an incomplete surrogate pair (some IMEs deliver them separately).
        if (cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE) return null;
        return new Change(kind, cp);
    }

    private void push(ArrayDeque<State> stack, State state) {
        if (stack.size() == MAX_STEPS) stack.removeFirst();
        stack.addLast(state);
    }

    boolean step(boolean forward) {
        if (!active() || applying || composing()) return false;
        flush();
        endGroup();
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
        boolean a = updateItem(menu, android.R.id.undo, R.string.Undo, canStep(false));
        boolean b = updateItem(menu, android.R.id.redo, R.string.Redo, canStep(true));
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

    private State capture() { return snapshot(editor); }

    static State snapshot(EditTextCaption editor) {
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

    // The durable edit codec uses the same bounded, detached spans as undo.
    private static void writeRun(SerializedData out, TextStyleSpan.TextStyleRun run) {
        out.writeBool(run != null);
        if (run == null) return;
        out.writeInt32(run.flags);
        out.writeInt32(run.start);
        out.writeInt32(run.end);
        out.writeBool(run.header);
        out.writeBool(run.lng != null);
        if (run.lng != null) out.writeString(run.lng);
    }

    private static TextStyleSpan.TextStyleRun readRun(SerializedData in) {
        if (!in.readBool(true)) return null;
        TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
        run.flags = in.readInt32(true);
        run.start = in.readInt32(true);
        run.end = in.readInt32(true);
        run.header = in.readBool(true);
        run.lng = in.readBool(true) ? in.readString(true) : null;
        return run;
    }

    static void writeState(SerializedData out, State state) {
        out.writeString(state.text);
        out.writeInt32(state.start);
        out.writeInt32(state.end);
        out.writeInt32(state.spans.size());
        for (SpanState span : state.spans) {
            out.writeInt32(span.start);
            out.writeInt32(span.end);
            out.writeInt32(span.flags);
            if (span.value instanceof TextStyleSpan) {
                TextStyleSpan value = (TextStyleSpan) span.value;
                out.writeInt32(1);
                writeRun(out, value.getTextStyleRun());
                out.writeInt32(value.composerHistorySize());
                out.writeInt32(value.composerHistoryColor());
            } else if (span.value instanceof URLSpanReplacement) {
                URLSpanReplacement value = (URLSpanReplacement) span.value;
                out.writeInt32(2);
                out.writeString(value.getURL());
                writeRun(out, value.getTextStyleRun());
            } else if (span.value instanceof AnimatedEmojiSpan) {
                out.writeInt32(3);
                out.writeInt64(((AnimatedEmojiSpan) span.value).getDocumentId());
            } else if (span.value instanceof Boolean) {
                out.writeInt32(4);
                out.writeBool((Boolean) span.value);
            } else {
                throw new IllegalArgumentException("Unsupported edit span");
            }
        }
    }

    static State readState(SerializedData in) {
        String text = in.readString(true);
        int start = in.readInt32(true), end = in.readInt32(true), count = in.readInt32(true);
        if (text.length() > MAX_TEXT || count < 0 || count > MAX_SPANS
                || start < -1 || end < -1 || start > text.length() || end > text.length())
            throw new IllegalArgumentException("Invalid edit state");
        ArrayList<SpanState> spans = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int a = in.readInt32(true), b = in.readInt32(true), flags = in.readInt32(true);
            if (a < 0 || b <= a || b > text.length() || (flags & Spanned.SPAN_COMPOSING) != 0)
                throw new IllegalArgumentException("Invalid edit span");
            int type = in.readInt32(true);
            Object value;
            String key;
            if (type == 1) {
                TextStyleSpan.TextStyleRun run = readRun(in);
                if (run == null) throw new IllegalArgumentException("Missing style");
                TextStyleSpan style = new TextStyleSpan(run, in.readInt32(true), in.readInt32(true));
                value = style;
                key = style.composerHistoryKey();
            } else if (type == 2) {
                String url = in.readString(true);
                TextStyleSpan.TextStyleRun run = readRun(in);
                value = new URLSpanReplacement(url, run);
                key = url + ":" + (run == null ? "" : run.flags + ":" + run.header);
            } else if (type == 3) {
                long id = in.readInt64(true);
                if (id == 0) throw new IllegalArgumentException("Missing emoji");
                value = new AnimatedEmojiSpan(id, null);
                key = Long.toString(id);
            } else if (type == 4) {
                boolean quote = in.readBool(true);
                value = quote;
                key = Boolean.toString(quote);
            } else {
                throw new IllegalArgumentException("Unknown edit span");
            }
            spans.add(new SpanState(a, b, flags, key, value));
        }
        return new State(text, spans, start, end);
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

    static final class State {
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

        String previewText() {
            StringBuilder safe = new StringBuilder(text);
            for (SpanState span : spans) {
                boolean spoiler = span.value instanceof TextStyleSpan && ((TextStyleSpan) span.value).isSpoiler();
                if (span.value instanceof URLSpanReplacement) {
                    TextStyleSpan.TextStyleRun run = ((URLSpanReplacement) span.value).getTextStyleRun();
                    spoiler = run != null && (run.flags & TextStyleSpan.FLAG_STYLE_SPOILER) != 0;
                }
                if (spoiler) {
                    for (int i = span.start; i < span.end; i++) safe.setCharAt(i, '\u2588');
                }
            }
            return safe.toString();
        }
        SpannableStringBuilder materialize(EditTextCaption editor) {
            SpannableStringBuilder result = new SpannableStringBuilder(text);
            for (SpanState span : spans) span.apply(result, editor);
            Emoji.replaceEmoji(result, editor.getPaint().getFontMetricsInt(), false, null);
            return result;
        }
    }
}
