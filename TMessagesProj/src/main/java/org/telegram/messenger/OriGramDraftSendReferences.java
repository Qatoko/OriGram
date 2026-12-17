package org.telegram.messenger;

import android.util.Base64;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLiteException;
import org.telegram.tgnet.NativeByteBuffer;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Read-only snapshot for future working-copy reclamation. Not sufficient by
 * itself to authorize deletion: live editor/send queues are separate owners.
 * No periodic scanning is started here.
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
                    read(database, query, 2, generations);
                }
                read(database, "SELECT data FROM pending_tasks", 1, generations);
                snapshot = Collections.unmodifiableSet(generations);
            } catch (SQLiteException | RuntimeException error) {
                FileLog.e(error);
            }
            callback.accept(snapshot);
        });
    }

    /**
     * Serial aggregation without starting unused account slots. An existing
     * unopened database (including WAL sidecars) makes the result unavailable.
     * Each account is read on its own storage queue, never on the UI thread.
     * This is not a transactional snapshot across accounts.
     */
    public static void collectAll(Executor coordinator, Consumer<Set<String>> callback) {
        coordinator.execute(() -> collectNext(coordinator, 0, new HashSet<>(), callback));
    }

    private static void collectNext(Executor coordinator, int account, Set<String> result,
                                    Consumer<Set<String>> callback) {
        int next = account;
        try {
            while (next < UserConfig.MAX_ACCOUNT_COUNT) {
                MessagesStorage storage = MessagesStorage.peekOriGramDraftStorage(next);
                if (storage != null) {
                    final int following = next + 1;
                    collect(storage, snapshot -> coordinator.execute(() -> {
                        if (snapshot == null) {
                            callback.accept(null);
                            return;
                        }
                        result.addAll(snapshot);
                        collectNext(coordinator, following, result, callback);
                    }));
                    return;
                }
                if (!hasNoDatabase(next)) {
                    callback.accept(null);
                    return;
                }
                next++;
            }
        } catch (RuntimeException error) {
            FileLog.e(error);
            callback.accept(null);
            return;
        }
        callback.accept(Collections.unmodifiableSet(result));
    }

    private static boolean hasNoDatabase(int account) {
        File root = ApplicationLoader.getFilesDirFixed();
        String[] rootEntries = root.list();
        if (rootEntries == null) return false;
        String accountName = "account" + account;
        String[] entries = rootEntries;
        if (account != 0) {
            boolean found = false;
            for (String name : rootEntries) {
                if (accountName.equals(name)) {
                    found = true;
                    break;
                }
            }
            if (!found) return MessagesStorage.peekOriGramDraftStorage(account) == null;
            entries = new File(root, accountName).list();
            if (entries == null) return false;
        }
        for (String name : entries) {
            if (name.equals("cache4.db") || name.startsWith("cache4.db-")) return false;
        }
        // Also fail closed if the slot was initialized during enumeration.
        return MessagesStorage.peekOriGramDraftStorage(account) == null;
    }

    private static void read(SQLiteDatabase database, String query, int columns, Set<String> result) throws SQLiteException {
        SQLiteCursor cursor = database.queryFinalized(query);
        try {
            while (cursor.next()) {
                for (int column = 0; column < columns; column++) {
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
