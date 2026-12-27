package org.telegram.ui.Components;

import android.text.SpannableStringBuilder;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.SerializedData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Ordered music selections; shares document source identities and remote resolver. */
final class OriGramDraftMusicCodec {
    static final int VERSION = 1;
    private static final int MAX_TRACKS = 100;

    static final class Track {
        final OriGramDraftDocumentCodec.Source local;
        final OriGramDraftDocumentCodec.Remote remote;
        final String title, artist;
        final int duration;

        Track(OriGramDraftDocumentCodec.Source local, OriGramDraftDocumentCodec.Remote remote,
              String title, String artist, int duration) {
            if ((local == null) == (remote == null) || duration < 0)
                throw new IllegalArgumentException("Invalid audio source");
            this.local = local;
            this.remote = remote;
            this.title = title == null ? "" : title;
            this.artist = artist == null ? "" : artist;
            this.duration = duration;
        }

        String key() {
            return local != null ? "l:" + local.path : "r:" + remote.dialog + ":" + remote.message;
        }

        String name() {
            String name = title.isEmpty() ? (local != null ? local.name() : remote.name) : title;
            return artist.isEmpty() ? name : artist + " — " + name;
        }

        static Track capture(MediaController.AudioEntry entry, int account,
                             java.util.Map<String, OriGramDraftDocumentCodec.Source> restoredSources) {
            MessageObject object = entry.messageObject;
            if (object == null || !object.isMusic() || object.getDocument() == null) return null;
            if (object.getId() < 0 && object.getDocument().id == 0 && entry.path != null) {
                OriGramDraftDocumentCodec.Source local = restoredSources.get(entry.path);
                if (local == null) local = OriGramDraftDocumentCodec.Source.capture(entry.path);
                return local == null ? null : new Track(local, null, entry.title, entry.author, Math.max(0, entry.duration));
            }
            OriGramDraftDocumentCodec.Remote remote = OriGramDraftDocumentCodec.Remote.capture(object, account, true);
            return remote == null ? null : new Track(null, remote, entry.title, entry.author, Math.max(0, entry.duration));
        }
    }

    static final class Snapshot {
        final List<Track> tracks;
        final CharSequence caption;

        Snapshot(List<Track> tracks, CharSequence caption) {
            if (tracks.isEmpty() || tracks.size() > MAX_TRACKS) throw new IllegalArgumentException("Invalid music count");
            HashSet<String> keys = new HashSet<>();
            for (Track track : tracks) {
                if (track == null || !keys.add(track.key())) throw new IllegalArgumentException("Duplicate audio");
            }
            this.tracks = Collections.unmodifiableList(new ArrayList<>(tracks));
            this.caption = new SpannableStringBuilder(caption == null ? "" : caption);
        }

        boolean available() {
            for (Track track : tracks) if (track.local != null && !track.local.available()) return false;
            return true;
        }

        ArrayList<OriGramDraftDocumentCodec.Remote> remotes() {
            ArrayList<OriGramDraftDocumentCodec.Remote> result = new ArrayList<>();
            for (Track track : tracks) if (track.remote != null) result.add(track.remote);
            return result;
        }
    }

    static Snapshot capture(Collection<MediaController.AudioEntry> entries, CharSequence caption, int account,
                            java.util.Map<String, OriGramDraftDocumentCodec.Source> restoredSources) {
        if (entries.isEmpty() || entries.size() > MAX_TRACKS) return null;
        ArrayList<Track> tracks = new ArrayList<>();
        HashSet<String> keys = new HashSet<>();
        for (MediaController.AudioEntry entry : entries) {
            Track track = Track.capture(entry, account, restoredSources);
            if (track == null || !keys.add(track.key())) return null;
            tracks.add(track);
        }
        return new Snapshot(tracks, caption);
    }

    static byte[] encode(Snapshot snapshot, int account) {
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(snapshot.tracks.size());
            for (Track track : snapshot.tracks) {
                out.writeBool(track.local != null);
                if (track.local != null) {
                    out.writeString(track.local.path);
                    out.writeString(track.local.canonicalPath);
                    out.writeInt64(track.local.size);
                    out.writeInt64(track.local.modified);
                } else {
                    out.writeInt64(track.remote.dialog);
                    out.writeInt64(track.remote.channel);
                    out.writeInt32(track.remote.message);
                    out.writeInt64(track.remote.document);
                    out.writeString(track.remote.name);
                }
                out.writeString(track.title);
                out.writeString(track.artist);
                out.writeInt32(track.duration);
            }
            OriGramDraftFormCodec.richText(out, snapshot.caption, account);
            return out.toByteArray();
        } finally { out.cleanup(); }
    }

    static Snapshot decode(byte[] payload) {
        SerializedData in = new SerializedData(payload);
        try {
            if (in.readInt32(true) != VERSION) throw new IllegalArgumentException("Unknown music draft version");
            int count = in.readInt32(true);
            if (count <= 0 || count > MAX_TRACKS) throw new IllegalArgumentException("Invalid music count");
            ArrayList<Track> tracks = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                OriGramDraftDocumentCodec.Source local = null;
                OriGramDraftDocumentCodec.Remote remote = null;
                if (in.readBool(true)) {
                    local = new OriGramDraftDocumentCodec.Source(in.readString(true), in.readString(true),
                            in.readInt64(true), in.readInt64(true));
                } else {
                    remote = new OriGramDraftDocumentCodec.Remote(in.readInt64(true), in.readInt64(true),
                            in.readInt32(true), in.readInt64(true), in.readString(true));
                }
                tracks.add(new Track(local, remote, in.readString(true), in.readString(true), in.readInt32(true)));
            }
            return new Snapshot(tracks, OriGramDraftFormCodec.richText(in));
        } finally { in.cleanup(); }
    }

    private OriGramDraftMusicCodec() {}
}
