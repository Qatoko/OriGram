package org.telegram.messenger;

import android.app.Notification;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.text.TextUtils;
import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;
import androidx.core.graphics.drawable.IconCompat;
import java.util.List;
import java.util.Objects;

/** Conservative comparison of the visible content of a posted card. Used only
 * during silent media refreshes, never to suppress real incoming messages. */
final class OriGramNotificationVisuals {
    private OriGramNotificationVisuals() {}

    static boolean same(Notification a, Notification b) {
        try {
            if (a == null || b == null || a.when != b.when || a.number != b.number || a.color != b.color
                    || a.visibility != b.visibility || !Objects.equals(a.getChannelId(), b.getChannelId())
                    || !Objects.equals(a.getGroup(), b.getGroup())
                    || !Objects.equals(a.getSortKey(), b.getSortKey())
                    || ((a.flags ^ b.flags) & Notification.FLAG_GROUP_SUMMARY) != 0
                    || !sameIcon(a.getSmallIcon(), b.getSmallIcon()) || !sameIcon(a.getLargeIcon(), b.getLargeIcon())) return false;
            Bundle x = a.extras, y = b.extras;
            if (x == null || y == null) return false;
            for (String key : new String[]{Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT,
                    Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUMMARY_TEXT, Notification.EXTRA_TEMPLATE,
                    Notification.EXTRA_INFO_TEXT, Notification.EXTRA_TITLE_BIG}) {
                if (!TextUtils.equals(x.getCharSequence(key), y.getCharSequence(key))) return false;
            }
            CharSequence[] xl = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            CharSequence[] yl = y.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (xl == null || yl == null) {
                if (xl != yl) return false;
            } else {
                if (xl.length != yl.length) return false;
                for (int i = 0; i < xl.length; i++) if (!TextUtils.equals(xl[i], yl[i])) return false;
            }
            if (!sameActions(a.actions, b.actions)) return false;
            NotificationCompat.MessagingStyle am = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(a);
            NotificationCompat.MessagingStyle bm = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(b);
            if (am == null || bm == null) {
                // A summary is commonly InboxStyle or BigTextStyle. Unknown styles
                // (including image styles) must be republished rather than guessed.
                if (am != bm) return false;
                String template = x.getString(Notification.EXTRA_TEMPLATE);
                return template == null || template.endsWith("InboxStyle") || template.endsWith("BigTextStyle");
            }
            return am.isGroupConversation() == bm.isGroupConversation()
                    && TextUtils.equals(am.getConversationTitle(), bm.getConversationTitle())
                    && samePerson(am.getUser(), bm.getUser())
                    && sameMessages(am.getMessages(), bm.getMessages())
                    && sameMessages(am.getHistoricMessages(), bm.getHistoricMessages());
        } catch (RuntimeException e) {
            return false; // fail open; never suppress an uncertain update
        }
    }

    private static boolean sameActions(Notification.Action[] a, Notification.Action[] b) {
        if (a == null || b == null) return a == b;
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (!TextUtils.equals(a[i].title, b[i].title)
                    || a[i].getSemanticAction() != b[i].getSemanticAction()
                    || !sameIcon(a[i].getIcon(), b[i].getIcon())) return false;
            // Do not skip actionable bot callbacks or remote-input changes.
            if (a[i].getSemanticAction() == Notification.Action.SEMANTIC_ACTION_NONE) return false;
            android.app.RemoteInput[] ar = a[i].getRemoteInputs(), br = b[i].getRemoteInputs();
            if (ar == null || br == null) {
                if (ar != br) return false;
            } else {
                if (ar.length != br.length) return false;
                for (int j = 0; j < ar.length; j++) if (!Objects.equals(ar[j].getResultKey(), br[j].getResultKey())
                        || !TextUtils.equals(ar[j].getLabel(), br[j].getLabel())
                        || ar[j].getAllowFreeFormInput() != br[j].getAllowFreeFormInput()) return false;
            }
        }
        return true;
    }

    private static boolean sameMessages(List<NotificationCompat.MessagingStyle.Message> a,
                                        List<NotificationCompat.MessagingStyle.Message> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            NotificationCompat.MessagingStyle.Message x = a.get(i), y = b.get(i);
            if (x.getTimestamp() != y.getTimestamp() || !TextUtils.equals(x.getText(), y.getText())
                    || !Objects.equals(x.getDataMimeType(), y.getDataMimeType())
                    || !Objects.equals(x.getDataUri(), y.getDataUri())
                    || !samePerson(x.getPerson(), y.getPerson())) return false;
        }
        return true;
    }

    private static boolean samePerson(Person a, Person b) {
        if (a == null || b == null) return a == b;
        return TextUtils.equals(a.getName(), b.getName())
                && Objects.equals(a.getKey(), b.getKey()) && Objects.equals(a.getUri(), b.getUri())
                && a.isBot() == b.isBot() && a.isImportant() == b.isImportant()
                && sameCompatIcon(a.getIcon(), b.getIcon());
    }

    private static boolean sameIcon(Icon a, Icon b) {
        if (a == null || b == null) return a == b;
        return sameCompatIcon(IconCompat.createFromIcon(a), IconCompat.createFromIcon(b));
    }

    private static boolean sameCompatIcon(IconCompat a, IconCompat b) {
        if (a == null || b == null) return a == b;
        int type = a.getType();
        if (type != b.getType()) return false;
        if (type == IconCompat.TYPE_RESOURCE) return a.getResId() == b.getResId()
                && Objects.equals(a.getResPackage(), b.getResPackage());
        if (type == IconCompat.TYPE_BITMAP || type == IconCompat.TYPE_ADAPTIVE_BITMAP) {
            Bitmap x = a.getBitmap(), y = b.getBitmap();
            return x != null && y != null && !x.isRecycled() && !y.isRecycled() && x.sameAs(y);
        }
        return false;
    }
}
