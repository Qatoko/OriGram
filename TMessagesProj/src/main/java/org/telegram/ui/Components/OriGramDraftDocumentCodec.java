package org.telegram.ui.Components;

import android.text.SpannableStringBuilder;
import org.telegram.tgnet.SerializedData;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Local picker documents retain original paths, never own or delete the user's files. */
final class OriGramDraftDocumentCodec {
    static final int VERSION = 2;
    static boolean supportsVersion(int version) { return version == 1 || version == VERSION; }
    private static final int MAX_FILES = 4096;

    static final class Source {
        final String path, canonicalPath;
        final long size, modified;

        Source(String path, String canonicalPath, long size, long modified) {
            if (path == null || canonicalPath == null || !new File(path).isAbsolute()
                    || !new File(canonicalPath).isAbsolute() || size <= 0) {
                throw new IllegalArgumentException("Invalid document source");
            }
            this.path = path;
            this.canonicalPath = canonicalPath;
            this.size = size;
            this.modified = modified;
        }

        static Source capture(String path) {
            try {
                File file = new File(path);
                if (!file.isFile() || !file.canRead() || file.length() <= 0) return null;
                return new Source(path, file.getCanonicalPath(), file.length(), file.lastModified());
            } catch (IOException | RuntimeException error) {
                return null;
            }
        }

        boolean available() {
            Source current = capture(path);
            return current != null && canonicalPath.equals(current.canonicalPath)
                    && size == current.size && modified == current.modified;
        }

        String name() {
            return new File(path).getName();
        }
    }

    /** References only: never serialize cached messages, credentials or file contents. */
    static final class Remote {
        final long dialog, channel, document;
        final int message;
        final String name;

        Remote(long dialog, long channel, int message, long document, String name) {
            if (dialog == 0 || DialogObject.isEncryptedDialog(dialog) || channel < 0
                    || channel != 0 && dialog != -channel || message <= 0 || document == 0 || name == null) {
                throw new IllegalArgumentException("Invalid document message identity");
            }
            this.dialog = dialog;
            this.channel = channel;
            this.message = message;
            this.document = document;
            this.name = name;
        }

        static Remote capture(MessageObject object, int account) {
            return capture(object, account, false);
        }

        static Remote capture(MessageObject object, int account, boolean music) {
            if (object == null || object.messageOwner == null || object.messageOwner.peer_id == null
                    || object.getId() <= 0 || !object.isSent() || !(music ? object.isMusic() : object.isDocument())
                    || object.isEphemeral() || object.isSecretMedia() || !object.canForwardMessage()
                    || MessagesController.getInstance(account).isPeerNoForwards(object.getDialogId())
                    || DialogObject.isEncryptedDialog(object.getDialogId())
                    || object.getDocument() == null || object.getDocument().id == 0) return null;
            String name = object.getDocumentName();
            return new Remote(object.getDialogId(), object.messageOwner.peer_id.channel_id,
                    object.getId(), object.getDocument().id, name == null ? "" : name);
        }

        boolean matches(MessageObject object, int account) {
            return matches(object, account, false);
        }

        boolean matches(MessageObject object, int account, boolean music) {
            Remote actual = capture(object, account, music);
            return actual != null && dialog == actual.dialog && channel == actual.channel
                    && message == actual.message && document == actual.document;
        }
    }

    static final class Snapshot {
        final List<Source> files;
        final List<Remote> messages;
        final CharSequence caption;

        Snapshot(List<Source> files, List<Remote> messages, CharSequence caption) {
            if (files.size() + messages.size() == 0 || files.size() > MAX_FILES || messages.size() > 100)
                throw new IllegalArgumentException("Invalid file count");
            HashSet<String> paths = new HashSet<>();
            for (Source source : files) {
                if (source == null || !paths.add(source.path)) throw new IllegalArgumentException("Duplicate document");
            }
            HashSet<String> ids = new HashSet<>();
            for (Remote remote : messages) {
                if (remote == null || !ids.add(remote.dialog + ":" + remote.message))
                    throw new IllegalArgumentException("Duplicate message");
            }
            this.files = Collections.unmodifiableList(new ArrayList<>(files));
            this.messages = Collections.unmodifiableList(new ArrayList<>(messages));
            this.caption = new SpannableStringBuilder(caption == null ? "" : caption);
        }

        int count() { return files.size() + messages.size(); }

        boolean available() {
            for (Source source : files) if (!source.available()) return false;
            return true;
        }
    }

    static Snapshot capture(List<String> paths, List<MessageObject> selected, CharSequence caption, int account) {
        return capture(paths, selected, caption, account, Collections.emptyMap());
    }

    static Snapshot capture(List<String> paths, List<MessageObject> selected, CharSequence caption, int account,
                            java.util.Map<String, Source> restoredSources) {
        if (paths.size() + selected.size() == 0 || paths.size() > MAX_FILES || selected.size() > 100) return null;
        ArrayList<Source> files = new ArrayList<>();
        for (String path : paths) {
            // Re-saving a restored selection must not silently adopt a replacement at the same path.
            Source source = restoredSources.get(path);
            if (source == null) source = Source.capture(path);
            if (source == null) return null;
            files.add(source);
        }
        ArrayList<Remote> messages = new ArrayList<>();
        for (MessageObject object : selected) {
            Remote remote = Remote.capture(object, account);
            if (remote == null) return null;
            messages.add(remote);
        }
        return new Snapshot(files, messages, caption);
    }

    static byte[] encode(Snapshot snapshot, int account) {
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(snapshot.files.size());
            for (Source source : snapshot.files) {
                out.writeString(source.path);
                out.writeString(source.canonicalPath);
                out.writeInt64(source.size);
                out.writeInt64(source.modified);
            }
            out.writeInt32(snapshot.messages.size());
            for (Remote remote : snapshot.messages) {
                out.writeInt64(remote.dialog);
                out.writeInt64(remote.channel);
                out.writeInt32(remote.message);
                out.writeInt64(remote.document);
                out.writeString(remote.name);
            }
            OriGramDraftFormCodec.richText(out, snapshot.caption, account);
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static Snapshot decode(byte[] payload) {
        SerializedData in = new SerializedData(payload);
        try {
            int version = in.readInt32(true);
            if (!supportsVersion(version)) throw new IllegalArgumentException("Unknown document draft version");
            int count = in.readInt32(true);
            if (count < 0 || count > MAX_FILES) throw new IllegalArgumentException("Invalid document count");
            ArrayList<Source> files = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                files.add(new Source(in.readString(true), in.readString(true), in.readInt64(true), in.readInt64(true)));
            }
            ArrayList<Remote> messages = new ArrayList<>();
            if (version >= 2) {
                int n = in.readInt32(true);
                if (n < 0 || n > 100) throw new IllegalArgumentException("Invalid remote document count");
                for (int i = 0; i < n; i++) {
                    messages.add(new Remote(in.readInt64(true), in.readInt64(true), in.readInt32(true),
                            in.readInt64(true), in.readString(true)));
                }
            }
            return new Snapshot(files, messages, OriGramDraftFormCodec.richText(in));
        } finally {
            in.cleanup();
        }
    }

    private OriGramDraftDocumentCodec() {}
}
