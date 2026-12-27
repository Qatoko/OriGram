package org.telegram.ui.Components;

import android.text.Spanned;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;

/** Single presentation mapping shared by composer, overview and selection dialogs. */
public final class OriGramDraftPresentation {
    private OriGramDraftPresentation() {}

    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    public static String label(int kind) {
        switch (kind) {
            case OriGramDraftInventory.POLL: return LocaleController.getString(R.string.Poll);
            case OriGramDraftInventory.TODO: return LocaleController.getString(R.string.Todo);
            case OriGramDraftInventory.CONTACTS: return LocaleController.getString(R.string.AttachContact);
            case OriGramDraftInventory.GALLERY: return LocaleController.getString(R.string.ChatGallery);
            case OriGramDraftInventory.DOCUMENTS: return LocaleController.getString(R.string.ChatDocument);
            case OriGramDraftInventory.MUSIC: return LocaleController.getString(R.string.AttachMusic);
            case OriGramDraftInventory.LOCATION: return LocaleController.getString(R.string.ChatLocation);
            case OriGramDraftInventory.EDIT: return LocaleController.getString(R.string.Edit);
            case OriGramDraftInventory.NATIVE_TEXT: return tr("Текст", "Text");
            case OriGramDraftInventory.NATIVE_VOICE: return tr("Голосовое сообщение", "Voice message");
            default: return tr("Вложение", "Attachment");
        }
    }

    public static int icon(int kind) {
        switch (kind) {
            case OriGramDraftInventory.POLL: return R.drawable.dialog_media_poll_20;
            case OriGramDraftInventory.TODO: return R.drawable.dialog_media_checklist_20;
            case OriGramDraftInventory.CONTACTS: return R.drawable.msg_contact;
            case OriGramDraftInventory.GALLERY: return R.drawable.msg_gallery;
            case OriGramDraftInventory.DOCUMENTS: return R.drawable.msg_filehq;
            case OriGramDraftInventory.MUSIC: return R.drawable.files_music;
            case OriGramDraftInventory.LOCATION: return R.drawable.msg_location;
            case OriGramDraftInventory.EDIT: return R.drawable.msg_edit;
            case OriGramDraftInventory.NATIVE_TEXT: return R.drawable.msg_text_outlined;
            case OriGramDraftInventory.NATIVE_VOICE: return R.drawable.input_mic;
            default: return R.drawable.files_folder;
        }
    }

    public static String title(int kind, int count, String title) {
        String type = label(kind);
        if (title != null && !title.trim().isEmpty()) return type + " · " + oneLine(title, 80);
        if (count > 0) return type + " · " + count;
        return type;
    }

    public static String oneLine(String text, int limit) {
        if (text == null) return "";
        String line = text.replace('\n', ' ').replace('\r', ' ').trim();
        if (line.length() <= limit) return line;
        int end = limit;
        if (end > 0 && Character.isHighSurrogate(line.charAt(end - 1))) end--;
        return line.substring(0, end) + "…";
    }

    /** Plain-text overview must not reveal rich-text spoilers while dropping formatting. */
    public static String safePreview(CharSequence value) {
        if (value == null) return "";
        String text = value.toString();
        if (!(value instanceof Spanned)) return text;
        Spanned spans = (Spanned) value;
        StringBuilder safe = new StringBuilder(text);
        for (Object span : spans.getSpans(0, spans.length(), Object.class)) {
            boolean spoiler = span instanceof TextStyleSpan && ((TextStyleSpan) span).isSpoiler();
            if (span instanceof URLSpanReplacement) {
                TextStyleSpan.TextStyleRun run = ((URLSpanReplacement) span).getTextStyleRun();
                spoiler = run != null && (run.flags & TextStyleSpan.FLAG_STYLE_SPOILER) != 0;
            }
            if (!spoiler) continue;
            int start = Math.max(0, spans.getSpanStart(span));
            int end = Math.min(safe.length(), spans.getSpanEnd(span));
            for (int i = start; i < end; i++) safe.setCharAt(i, '\u2588');
        }
        return safe.toString();
    }
}
