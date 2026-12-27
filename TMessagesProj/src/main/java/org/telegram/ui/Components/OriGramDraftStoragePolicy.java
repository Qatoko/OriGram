package org.telegram.ui.Components;

/** Limits apply to serialized metadata only, never original media. */
final class OriGramDraftStoragePolicy {
    static final int MAX_PAYLOAD_BYTES = 16 * 1024 * 1024;
    static final int READ_CHUNK_BYTES = 256 * 1024;
    static final int VACUUM_PAGES = 128;

    static int checkedLength(long bytes) {
        if (bytes < 0 || bytes > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("Draft metadata exceeds safe read/write limit");
        }
        return (int) bytes;
    }

    static int chunkLength(int total, int offset) {
        if (total < 0 || offset < 0 || offset > total) throw new IllegalArgumentException("Invalid draft chunk");
        return Math.min(READ_CHUNK_BYTES, total - offset);
    }

    static boolean shouldReclaimPages(long freePages) {
        return freePages >= VACUUM_PAGES;
    }

    private OriGramDraftStoragePolicy() {}
}
