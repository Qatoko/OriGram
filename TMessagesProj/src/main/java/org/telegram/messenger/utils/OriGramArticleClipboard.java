package org.telegram.messenger.utils;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Spanned;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.ui.iv.RichMessageConvert;

import java.util.ArrayList;
import java.util.UUID;

/** Session-local native article payload; the Android clipboard contains only text and HTML. */
public final class OriGramArticleClipboard {
    private static final int MAX_BYTES = 1024 * 1024;
    private static byte[] payload;
    private static String htmlKey, plainKey;
    private static int sourceAccount = -1;

    private OriGramArticleClipboard() {}

    public static ArrayList<TL_iv.PageBlock> textBlocks(CharSequence text) {
        if (text instanceof Spanned) {
            String html = CustomHtml.toHtml((Spanned) text);
            CharSequence restored = CopyUtilities.fromHTML(html, text);
            if (restored != null) text = restored;
        }
        return RichMessageConvert.blocksFromCharSequence(text);
    }

    public static boolean copy(int account, CharSequence plain, TL_iv.RichMessage rich) {
        if (TextUtils.isEmpty(plain) || plain.length() > MAX_BYTES / 4) return false;
        SerializedData out = null;
        try {
            if (rich.getObjectSize() > MAX_BYTES) return false;
            out = new SerializedData();
            rich.serializeToStream(out);
            byte[] data = out.toByteArray();
            if (data.length > MAX_BYTES) return false;
            String html = plain instanceof Spanned ? CustomHtml.toHtml((Spanned) plain)
                    : android.text.Html.escapeHtml(plain);
            html += "<!--origram-native-article:" + UUID.randomUUID() + "-->";
            if (!AndroidUtilities.addToClipboard(plain.toString(), html)) return false;
            payload = data;
            sourceAccount = account;
            htmlKey = html;
            plainKey = plain.toString();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (out != null) out.cleanup();
        }
    }

    public static TL_iv.RichMessage read(Context context, int account, CharSequence keyboardText) {
        if (payload == null || sourceAccount != account || keyboardText != null && !TextUtils.equals(plainKey, keyboardText)) return null;
        SerializedData in = null;
        try {
            ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = manager == null ? null : manager.getPrimaryClip();
            if (clip == null || clip.getItemCount() != 1
                    || !TextUtils.equals(plainKey, clip.getItemAt(0).getText())
                    || !TextUtils.equals(htmlKey, clip.getItemAt(0).getHtmlText())) return null;
            in = new SerializedData(payload);
            return TL_iv.RichMessage.TLdeserialize(in, in.readInt32(true), true);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) in.cleanup();
        }
    }
}
