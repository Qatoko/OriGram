package org.telegram.ui.Components;

import org.telegram.tgnet.SerializedData;

/** Original and edited states are kept together so a stale edit cannot be silently applied. */
final class OriGramEditDraftCodec {
    static final int VERSION = 1;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    static final class Snapshot {
        final int revision;
        final String source;
        final OriGramComposerHistory.State original, edited;
        Snapshot(int revision, String source, OriGramComposerHistory.State original,
                 OriGramComposerHistory.State edited) {
            if (source == null || source.length() > 16384 || original == null || edited == null
                    || original.same(edited)) throw new IllegalArgumentException("Invalid edit draft");
            this.revision = revision;
            this.source = source;
            this.original = original;
            this.edited = edited;
        }
    }

    static byte[] encode(Snapshot snapshot) {
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(snapshot.revision);
            out.writeString(snapshot.source);
            OriGramComposerHistory.writeState(out, snapshot.original);
            OriGramComposerHistory.writeState(out, snapshot.edited);
            byte[] data = out.toByteArray();
            if (data.length > MAX_BYTES) throw new IllegalArgumentException("Edit draft too large");
            return data;
        } finally { out.cleanup(); }
    }

    static Snapshot decode(byte[] data) {
        if (data == null || data.length > MAX_BYTES) throw new IllegalArgumentException("Invalid edit draft size");
        SerializedData in = new SerializedData(data);
        try {
            if (in.readInt32(true) != VERSION) throw new IllegalArgumentException("Unknown edit draft version");
            return new Snapshot(in.readInt32(true), in.readString(true),
                    OriGramComposerHistory.readState(in), OriGramComposerHistory.readState(in));
        } finally { in.cleanup(); }
    }

    private OriGramEditDraftCodec() {}
}
