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
    private static final int BATCH = 128;
    // Include successful messages, not just pending sends. Telegram can
    // preserve a local attachPath after upload or duplicate it into media.
    private static final String[][] SOURCES = {
            {"messages_v2", "data", "replydata", "custom_params"},
            {"messages_topics", "data", "replydata", "custom_params"},
            {"scheduled_messages_v2", "data", "replydata"},
            {"quick_replies_messages", "data", "replydata"},
            {"welcome_messages", "data", "replydata"},
            {"media_v4", "data"},
            {"media_topics", "data"},
            {"pending_tasks", "data"}
    };

    private OriGramDraftSendReferences() {}

    /**
     * Explicit, read-only diagnostic. Each batch yields the account storage
     * queue so a large message history does not monopolize it. This is not
     * an atomic snapshot and must never be treated as a deletion permit.
     */
    public static void collect(MessagesStorage storage, Consumer<Set<String>> callback) {
        Scan scan = new Scan(storage, callback);
        scan.schedule();
    }

    private static final class Scan {
        private final MessagesStorage storage;
        private final Consumer<Set<String>> callback;
        private final Set<String> generations = new HashSet<>();
        private SQLiteDatabase database;
        private int source;
        private boolean started;
        private long lastRow;
        private boolean done;

        Scan(MessagesStorage storage, Consumer<Set<String>> callback) {
            this.storage = storage;
            this.callback = callback;
        }

        void schedule() {
            if (!storage.getStorageQueue().postRunnable(this::step)) finish(null);
        }

        private void finish(Set<String> result) {
            if (done) return;
            done = true;
            callback.accept(result);
        }

        private void step() {
            if (done) return;
            try {
                SQLiteDatabase current = storage.getDatabase();
                if (current == null || (database != null && current != database)) {
                    throw new IllegalStateException("Message storage changed during scan");
                }
                database = current;
                String[] columns = SOURCES[source];
                // Search binary TL bytes, not TEXT: embedded NUL must not
                // hide a reference. Only matching blobs cross the JNI boundary.
                StringBuilder sql = new StringBuilder("SELECT rowid");
                for (int i = 1; i < columns.length; i++) {
                    String column = columns[i];
                    sql.append(", CASE WHEN instr(").append(column)
                            .append(", CAST('/origram_draft_work/' AS BLOB)) > 0 OR instr(")
                            .append(column).append(", CAST('||prevMedia|=|' AS BLOB)) > 0 THEN ")
                            .append(column).append(" ELSE NULL END");
                }
                sql.append(" FROM ").append(columns[0]);
                if (started) sql.append(" WHERE rowid > ").append(lastRow);
                sql.append(" ORDER BY rowid LIMIT ").append(BATCH);
                int rows = 0;
                SQLiteCursor cursor = database.queryFinalized(sql.toString());
                try {
                    while (cursor.next()) {
                        lastRow = cursor.longValue(0);
                        started = true;
                        rows++;
                        for (int i = 1; i < columns.length; i++) {
                            if (cursor.isNull(i)) continue;
                            NativeByteBuffer blob = cursor.byteBufferValue(i);
                            if (blob == null) throw new IllegalStateException("Missing serialized reference");
                            try {
                                OriGramDraftWorkingReferences.collect(blob.buffer, generations,
                                        encoded -> Base64.decode(encoded, Base64.DEFAULT));
                            } finally {
                                blob.reuse();
                            }
                        }
                    }
                } finally {
                    cursor.dispose();
                }
                if (rows < BATCH) {
                    source++;
                    started = false;
                    if (source == SOURCES.length) {
                        finish(Collections.unmodifiableSet(generations));
                        return;
                    }
                }
            } catch (SQLiteException | RuntimeException error) {
                FileLog.e(error);
                finish(null);
                return;
            }
            schedule();
        }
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

}
