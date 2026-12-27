package org.telegram.ui.Components;

import android.text.SpannableStringBuilder;
import org.telegram.tgnet.SerializedData;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Local picker documents retain original paths, never own or delete the user's files. */
final class OriGramDraftDocumentCodec {
    static final int VERSION = 1;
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

    static final class Snapshot {
        final List<Source> files;
        final CharSequence caption;

        Snapshot(List<Source> files, CharSequence caption) {
            if (files.isEmpty() || files.size() > MAX_FILES) throw new IllegalArgumentException("Invalid file count");
            HashSet<String> paths = new HashSet<>();
            for (Source source : files) {
                if (source == null || !paths.add(source.path)) throw new IllegalArgumentException("Duplicate document");
            }
            this.files = Collections.unmodifiableList(new ArrayList<>(files));
            this.caption = new SpannableStringBuilder(caption == null ? "" : caption);
        }

        boolean available() {
            for (Source source : files) if (!source.available()) return false;
            return true;
        }
    }

    static Snapshot capture(List<String> paths, CharSequence caption) {
        if (paths.isEmpty() || paths.size() > MAX_FILES) return null;
        ArrayList<Source> files = new ArrayList<>();
        for (String path : paths) {
            Source source = Source.capture(path);
            if (source == null) return null;
            files.add(source);
        }
        return new Snapshot(files, caption);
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
            OriGramDraftFormCodec.richText(out, snapshot.caption, account);
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static Snapshot decode(byte[] payload) {
        SerializedData in = new SerializedData(payload);
        try {
            if (in.readInt32(true) != VERSION) throw new IllegalArgumentException("Unknown document draft version");
            int count = in.readInt32(true);
            if (count <= 0 || count > MAX_FILES) throw new IllegalArgumentException("Invalid document count");
            ArrayList<Source> files = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                files.add(new Source(in.readString(true), in.readString(true), in.readInt64(true), in.readInt64(true)));
            }
            return new Snapshot(files, OriGramDraftFormCodec.richText(in));
        } finally {
            in.cleanup();
        }
    }

    private OriGramDraftDocumentCodec() {}
}
