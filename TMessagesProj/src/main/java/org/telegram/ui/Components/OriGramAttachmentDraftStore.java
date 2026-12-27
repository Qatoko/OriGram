package org.telegram.ui.Components;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Looper;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Local attachment-draft database. All operations (including construction and
 * close) belong to the same background queue. No View, media bitmap, or live
 * picker object is stored here. Payloads are versioned by their own codecs.
 *
 * The chat key includes account slot, user id, dialog, thread and chat mode.
 * Only committed drafts belong here; a pending replacement is not a draft.
 */
final class OriGramAttachmentDraftStore implements AutoCloseable {
    private static final String TABLE = "attachment_drafts";
    private final SQLiteOpenHelper helper;
    private final Thread owner;

    static final class Header {
        final long id;
        final int kind, count, codecVersion;
        final String title;

        Header(long id, int kind, int count, int codecVersion, String title) {
            if (id <= 0 || count < 0 || codecVersion <= 0) {
                throw new IllegalArgumentException("Invalid attachment draft header");
            }
            this.id = id;
            this.kind = kind;
            this.count = count;
            this.codecVersion = codecVersion;
            this.title = title;
        }
    }

    static final class Entry {
        final Header header;
        private final byte[] payload;
        final String assetGeneration;
        final String revision;

        Entry(Header header, byte[] payload) {
            this(header, payload, null);
        }

        Entry(Header header, byte[] payload, String assetGeneration) {
            this(header, payload, assetGeneration, null);
        }

        Entry(Header header, byte[] payload, String assetGeneration, String revision) {
            this(header, payload, assetGeneration, revision, false);
        }

        private Entry(Header header, byte[] payload, String assetGeneration, String revision, boolean ownedPayload) {
            this.revision = revision;
            if (header == null || payload == null) {
                throw new IllegalArgumentException("Missing attachment draft data");
            }
            this.header = header;
            this.payload = ownedPayload ? payload : payload.clone();
            this.assetGeneration = assetGeneration;
        }

        void checkWritable() {
            OriGramDraftStoragePolicy.checkedLength(payload.length);
        }

        byte[] copyPayload() {
            return payload.clone();
        }
    }

    OriGramAttachmentDraftStore(Context context) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException("Attachment draft database on main thread");
        }
        owner = Thread.currentThread();
        Context app = context.getApplicationContext();
        // Device-local draft paths must never be restored by Android cloud backup.
        File path = new File(app.getNoBackupFilesDir(), "origram_attachment_drafts.db");
        helper = new SQLiteOpenHelper(app, path.getAbsolutePath(), null, 3) {
            @Override
            public void onConfigure(SQLiteDatabase db) {
                super.onConfigure(db);
                // Only new databases can enable incremental vacuum without a rewrite.
                if (db.getVersion() == 0 && !db.isReadOnly()) {
                    db.execSQL("PRAGMA auto_vacuum=INCREMENTAL");
                }
            }

            @Override
            public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE " + TABLE + " ("
                        + "chat_key TEXT NOT NULL, draft_id INTEGER NOT NULL,"
                        + "position INTEGER NOT NULL, kind INTEGER NOT NULL,"
                        + "item_count INTEGER NOT NULL, codec_version INTEGER NOT NULL,"
                        + "title TEXT, payload BLOB NOT NULL, asset_generation TEXT, revision TEXT NOT NULL DEFAULT '',"
                        + "PRIMARY KEY (chat_key, draft_id))");
                db.execSQL("CREATE INDEX attachment_drafts_order ON " + TABLE
                        + " (chat_key, position)");
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
                if (oldVersion == 1 && newVersion == 3) {
                    db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN asset_generation TEXT");
                    oldVersion = 2;
                }
                if (oldVersion == 2 && newVersion == 3) {
                    // Legacy rows have revision ""; every later write gets a new token.
                    db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN revision TEXT NOT NULL DEFAULT ''");
                    return;
                }
                // Never destroy user drafts as a fallback.
                throw new IllegalStateException("Unsupported attachment draft schema upgrade");
            }
        };
    }

    private void checkThread() {
        if (Thread.currentThread() != owner) {
            throw new IllegalStateException("Attachment draft database accessed outside owner queue");
        }
    }

    private static void checkKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("Missing attachment draft chat key");
        }
    }

    private static Header readHeader(Cursor cursor) {
        return new Header(cursor.getLong(0), cursor.getInt(1), cursor.getInt(2),
                cursor.getInt(3), cursor.isNull(4) ? null : cursor.getString(4));
    }

    /** Lightweight composer list: no payloads are read or decoded. */
    List<Header> readHeaders(String chatKey) {
        checkThread();
        checkKey(chatKey);
        List<Header> result = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query(TABLE,
                new String[]{"draft_id", "kind", "item_count", "codec_version", "title"},
                "chat_key = ?", new String[]{chatKey}, null, null, "position ASC")) {
            while (cursor.moveToNext()) {
                result.add(readHeader(cursor));
            }
        }
        return result;
    }

    static final class InventoryRow {
        final String key, generation, revision;
        final Header header;
        final long payloadBytes;

        InventoryRow(String key, String generation, Header header, long payloadBytes, String revision) {
            this.revision = revision;
            this.key = key;
            this.generation = generation;
            this.header = header;
            this.payloadBytes = payloadBytes;
        }
    }

    /** Header-only management inventory, scoped to a specific authorization. */
    List<InventoryRow> readInventory(int account, long userId) {
        checkThread();
        if (account < 0 || userId <= 0) throw new IllegalArgumentException("Invalid draft account");
        List<InventoryRow> result = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().query(TABLE,
                new String[]{"draft_id", "kind", "item_count", "codec_version", "title",
                        "chat_key", "asset_generation", "length(payload)", "revision"},
                "chat_key LIKE ?", new String[]{OriGramDraftIdentity.userPrefix(account, userId) + "%"},
                null, null, "chat_key ASC, position ASC, draft_id ASC")) {
            while (cursor.moveToNext()) {
                result.add(new InventoryRow(cursor.getString(5),
                        cursor.isNull(6) ? null : cursor.getString(6),
                        readHeader(cursor), cursor.getLong(7), cursor.getString(8)));
            }
        }
        return result;
    }

    /** Load one draft only when its editor or preview needs the full state. */
    Entry readEntry(String chatKey, long id) {
        checkThread();
        checkKey(chatKey);
        SQLiteDatabase db = helper.getReadableDatabase();
        String[] args = {chatKey, Long.toString(id)};
        Header header;
        String generation, revision;
        int length;
        // A large BLOB may not fit in Android's CursorWindow.
        try (Cursor cursor = db.query(TABLE,
                new String[]{"draft_id", "kind", "item_count", "codec_version", "title",
                        "length(payload)", "asset_generation", "revision",
                        "CASE WHEN length(payload) <= " + OriGramDraftStoragePolicy.READ_CHUNK_BYTES + " THEN payload ELSE NULL END"},
                "chat_key = ? AND draft_id = ?", args, null, null, null)) {
            if (!cursor.moveToFirst()) return null;
            header = readHeader(cursor);
            length = OriGramDraftStoragePolicy.checkedLength(cursor.getLong(5));
            generation = cursor.isNull(6) ? null : cursor.getString(6);
            revision = cursor.getString(7);
            if (!cursor.isNull(8)) {
                byte[] data = cursor.getBlob(8);
                if (data.length != length) throw new IllegalStateException("Incomplete draft payload");
                return new Entry(header, data, generation, revision, true);
            }
        }
        byte[] payload = new byte[length];
        for (int offset = 0; offset < length;) {
            int count = OriGramDraftStoragePolicy.chunkLength(length, offset);
            try (Cursor cursor = db.rawQuery("SELECT substr(payload, ?, ?) FROM " + TABLE
                            + " WHERE chat_key = ? AND draft_id = ? AND revision = ?",
                    new String[]{Integer.toString(offset + 1), Integer.toString(count), chatKey, Long.toString(id), revision})) {
                if (!cursor.moveToFirst() || cursor.isNull(0)) throw new IllegalStateException("Draft changed during read");
                byte[] chunk = cursor.getBlob(0);
                if (chunk.length != count) throw new IllegalStateException("Incomplete draft chunk");
                System.arraycopy(chunk, 0, payload, offset, count);
            }
            offset += count;
        }
        return new Entry(header, payload, generation, revision, true);
    }

    /**
     * Replace the committed ordered snapshot of one chat, atomically.
     * The caller must encode every entry successfully before calling this.
     * A failed write rolls back and leaves the previous snapshot intact.
     */
    void replaceChat(String chatKey, List<Entry> entries) {
        checkThread();
        checkKey(chatKey);
        HashSet<Long> ids = new HashSet<>();
        for (Entry entry : entries) {
            if (entry == null || !ids.add(entry.header.id)) {
                throw new IllegalArgumentException("Duplicate or missing attachment draft");
            }
            entry.checkWritable();
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE, "chat_key = ?", new String[]{chatKey});
            for (int i = 0; i < entries.size(); i++) {
                Entry entry = entries.get(i);
                Header header = entry.header;
                ContentValues values = new ContentValues();
                values.put("chat_key", chatKey);
                values.put("draft_id", header.id);
                values.put("position", i);
                values.put("kind", header.kind);
                values.put("item_count", header.count);
                values.put("codec_version", header.codecVersion);
                values.put("title", header.title);
                values.put("payload", entry.payload);
                values.put("asset_generation", entry.assetGeneration);
                values.put("revision", java.util.UUID.randomUUID().toString());
                db.insertOrThrow(TABLE, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Insert or replace one committed entry, retaining its position when edited. */
    void putEntry(String chatKey, Entry entry, long replacedId) {
        checkThread();
        checkKey(chatKey);
        entry.checkWritable();
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            long position = -1;
            try (Cursor cursor = db.query(TABLE, new String[]{"position"},
                    "chat_key = ? AND draft_id = ?",
                    new String[]{chatKey, Long.toString(replacedId != 0 ? replacedId : entry.header.id)},
                    null, null, null)) {
                if (cursor.moveToFirst()) position = cursor.getLong(0);
            }
            if (position < 0) {
                try (Cursor cursor = db.rawQuery("SELECT COALESCE(MAX(position), -1) + 1 FROM "
                        + TABLE + " WHERE chat_key = ?", new String[]{chatKey})) {
                    if (cursor.moveToFirst()) position = cursor.getLong(0);
                }
            }
            if (replacedId != 0) {
                db.delete(TABLE, "chat_key = ? AND draft_id = ?",
                        new String[]{chatKey, Long.toString(replacedId)});
            }
            Header header = entry.header;
            ContentValues values = new ContentValues();
            values.put("chat_key", chatKey);
            values.put("draft_id", header.id);
            values.put("position", position);
            values.put("kind", header.kind);
            values.put("item_count", header.count);
            values.put("codec_version", header.codecVersion);
            values.put("title", header.title);
            values.put("payload", entry.payload);
            values.put("asset_generation", entry.assetGeneration);
            values.put("revision", java.util.UUID.randomUUID().toString());
            if (db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
                throw new IllegalStateException("Attachment draft write failed");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    int deleteEntry(String chatKey, long id) {
        checkThread();
        checkKey(chatKey);
        return helper.getWritableDatabase().delete(TABLE, "chat_key = ? AND draft_id = ?",
                new String[]{chatKey, Long.toString(id)});
    }

    /** Compare-and-delete: a stale settings snapshot cannot delete a newer edit. */
    java.util.Map<String, java.util.Set<Long>> deleteInventory(int account, long userId,
            java.util.Map<String, java.util.Map<Long, String>> selected) {
        checkThread();
        if (account < 0 || userId <= 0) throw new IllegalArgumentException("Invalid draft account");
        String prefix = OriGramDraftIdentity.userPrefix(account, userId);
        SQLiteDatabase db = helper.getWritableDatabase();
        java.util.Map<String, java.util.Set<Long>> removed = new java.util.HashMap<>();
        db.beginTransaction();
        try {
            for (java.util.Map.Entry<String, java.util.Map<Long, String>> entry : selected.entrySet()) {
                String key = entry.getKey();
                if (key == null || !key.startsWith(prefix)) throw new IllegalArgumentException("Wrong draft account");
                for (java.util.Map.Entry<Long, String> row : entry.getValue().entrySet()) {
                    long id = row.getKey();
                    String revision = row.getValue();
                    if (id <= 0 || revision == null) throw new IllegalArgumentException("Invalid draft identity");
                    if (db.delete(TABLE, "chat_key = ? AND draft_id = ? AND revision = ?",
                            new String[]{key, Long.toString(id), revision}) == 1) {
                        removed.computeIfAbsent(key, k -> new java.util.HashSet<>()).add(id);
                    }
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return removed;
    }

    /** Read references from every account and every codec version, without BLOBs. */
    java.util.Set<String> readAssetGenerations() {
        checkThread();
        java.util.HashSet<String> result = new java.util.HashSet<>();
        try (Cursor cursor = helper.getReadableDatabase().query(true, TABLE,
                new String[]{"asset_generation"}, "asset_generation IS NOT NULL",
                null, null, null, null, null)) {
            while (cursor.moveToNext()) result.add(cursor.getString(0));
        }
        return result;
    }

    /** Reference check for a later vault sweep; unknown rows must count too. */
    boolean referencesAssetGeneration(String generation) {
        checkThread();
        try (Cursor cursor = helper.getReadableDatabase().query(TABLE, new String[]{"draft_id"},
                "asset_generation = ?", new String[]{generation}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    /** Return a safe starting point for the process-wide draft id counter. */
    long maxDraftId() {
        checkThread();
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(draft_id), 0) FROM " + TABLE, null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    /** Bounded incremental reclaim; no full VACUUM of existing databases. */
    void reclaimFreePages() {
        checkThread();
        SQLiteDatabase db = helper.getWritableDatabase();
        try (Cursor mode = db.rawQuery("PRAGMA auto_vacuum", null)) {
            if (!mode.moveToFirst() || mode.getInt(0) != 2) return;
        }
        try (Cursor free = db.rawQuery("PRAGMA freelist_count", null)) {
            if (!free.moveToFirst() || !OriGramDraftStoragePolicy.shouldReclaimPages(free.getLong(0))) return;
        }
        try (Cursor result = db.rawQuery("PRAGMA incremental_vacuum(" + OriGramDraftStoragePolicy.VACUUM_PAGES + ")", null)) {
            while (result.moveToNext()) { /* drain SQLite pragma */ }
        }
    }

    void clearEditDrafts() {
        checkThread();
        helper.getWritableDatabase().delete(TABLE, "kind = ?", new String[]{Integer.toString(OriGramDraftDiskQueue.EDIT)});
    }

    /** Called only on explicit account removal, after pending writes are drained. */
    void clearAccount(int account) {
        checkThread();
        if (account < 0) {
            throw new IllegalArgumentException("Invalid attachment draft account");
        }
        helper.getWritableDatabase().delete(TABLE, "chat_key LIKE ?", new String[]{account + ":%"});
    }

    @Override
    public void close() {
        checkThread();
        helper.close();
    }
}
