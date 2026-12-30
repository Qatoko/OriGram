package org.telegram.messenger.utils;

import org.telegram.tlgen.*;

import android.content.Context;
import android.util.Base64;
import android.text.Spanned;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.ui.iv.RichMessageConvert;

import java.util.ArrayList;
import java.security.MessageDigest;

/** Native article payloads share OriGram's encrypted clipboard history. */
public final class OriGramArticleClipboard {
    private static final int MAX_BYTES = 1024 * 1024;

    private OriGramArticleClipboard() {}

    public static ArrayList<TL_iv.PageBlock> textBlocks(CharSequence text) {
        if (text instanceof Spanned) {
            String html = CustomHtml.toHtml((Spanned) text);
            CharSequence restored = CopyUtilities.fromHTML(html, text);
            if (restored != null) text = restored;
        }
        return RichMessageConvert.blocksFromCharSequence(text);
    }

    public static boolean copy(int account, CharSequence plain, TLGen_RichMessage rich) {
        return copy(account, plain, rich, null);
    }

    /** Keep the editor's structural HTML as the portable fallback, and the original TL blocks privately. */
    public static boolean copy(int account, CharSequence plain, TLGen_RichMessage rich, String structuralHtml) {
        if (rich == null || rich.blocks == null || rich.blocks.isEmpty() || TextUtils.isEmpty(plain) || plain.length() > MAX_BYTES / 4) return false;
        SerializedData out = null;
        try {
            if (rich.getObjectSize() > MAX_BYTES) return false;
            out = new SerializedData();
            rich.serializeToStream(out);
            byte[] data = out.toByteArray();
            if (data.length > MAX_BYTES) return false;
            String html = !TextUtils.isEmpty(structuralHtml) ? structuralHtml : plain instanceof Spanned ? CustomHtml.toHtml((Spanned) plain)
                    : android.text.Html.escapeHtml(plain);
            long userId = UserConfig.getInstance(account).getClientUserId();
            if (userId == 0) return false;
            html += "<!--origram-native-article:" + Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(data), Base64.NO_WRAP) + "-->";
            // The native descriptors never leave the private encrypted history.
            return AndroidUtilities.addToClipboard(plain.toString(), html, data, userId);
        } catch (Exception e) {
            return false;
        } finally {
            if (out != null) out.cleanup();
        }
    }

    public static TLGen_RichMessage read(Context context, int account, CharSequence keyboardText) {
        byte[] payload = OriGramRichClipboard.readNative(context, UserConfig.getInstance(account).getClientUserId(), keyboardText);
        if (payload == null) return null;
        SerializedData in = null;
        try {
            in = new SerializedData(payload);
            return TLGen_RichMessage.TLdeserialize(in, in.readInt32(true), true);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) in.cleanup();
        }
    }
}
