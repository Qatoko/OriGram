package org.telegram.messenger;

import android.util.Base64;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLiteException;
import org.telegram.tgnet.NativeByteBuffer;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Read-only snapshot for future working-copy reclamation. Not sufficient by
 * itself to authorize deletion: live editor/send queues and pending tasks
 * are separate owners. No periodic scanning is started here.
 */
public final class OriGramDraftSendReferences {
    private static final String[] QUERIES = {
            "SELECT data, replydata FROM messages_v2 WHERE mid < 0 OR send_state != 0",
            "SELECT data, replydata FROM messages_topics WHERE mid < 0 OR send_state != 0",
            "SELECT data, replydata FROM scheduled_messages_v2",
            "SELECT data, replydata FROM quick_replies_messages",
            "SELECT data, replydata FROM welcome_messages"
    };

    private OriGramDraftSendReferences() {}

    /**
     * Runs on the supplied account's storage queue, including the callback.
     * Null means that the entire snapshot is unavailable; never interpret it
     * as an empty reference set. The caller must aggregate accounts and
     * coordinate live ownership before enabling any destructive sweep.
     */
    public static void collect(MessagesStorage storage, Consumer<Set<String>> callback) {
        storage.getStorageQueue().postRunnable(() -> {
            Set<String> snapshot = null;
            try {
                SQLiteDatabase database = storage.getDatabase();
                if (database == null) {
                    throw new IllegalStateException("Message storage unavailable");
                }
                Set<String> generations = new HashSet<>();
                for (String query : QUERIES) {
                    read(database, query, generations);
                }
                snapshot = Collections.unmodifiableSet(generations);
            } catch (SQLiteException | RuntimeException error) {
                FileLog.e(error);
            }
            callback.accept(snapshot);
        });
    }

    private static void read(SQLiteDatabase database, String query, Set<String> result) throws SQLiteException {
        SQLiteCursor cursor = database.queryFinalized(query);
        try {
            while (cursor.next()) {
                for (int column = 0; column < 2; column++) {
                    if (column == 1 && cursor.isNull(column)) continue;
                    NativeByteBuffer blob = cursor.byteBufferValue(column);
                    if (blob == null) {
                        throw new IllegalStateException("Missing serialized message reference");
                    }
                    try {
                        OriGramDraftWorkingReferences.collect(blob.buffer, result,
                                encoded -> Base64.decode(encoded, Base64.DEFAULT));
                    } finally {
                        blob.reuse();
                    }
                }
            }
        } finally {
            cursor.dispose();
        }
    }
}
