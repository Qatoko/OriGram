package org.telegram.ui.Components;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Serial disk queue. Only encoded bytes cross the UI/worker boundary. */
final class OriGramDraftDiskQueue {
    // The existing numeric kinds remain readable; polls may now include
    // supported attachments that do not reference local files.
    static final int TEXT_POLL = 1, TEXT_TODO = 2, CONTACTS = 3, GALLERY = 4;

    interface Loaded {
        void onLoaded(List<OriGramAttachmentDraftStore.Entry> entries);
    }

    private static final ExecutorService queue = Executors.newSingleThreadExecutor(
            runnable -> new Thread(runnable, "OriGramDraftDisk"));
    private static OriGramAttachmentDraftStore store;

    private OriGramDraftDiskQueue() {}

    private static OriGramAttachmentDraftStore store() {
        if (store == null) {
            store = new OriGramAttachmentDraftStore(ApplicationLoader.applicationContext);
        }
        return store;
    }

    static void load(String key, Loaded callback) {
        queue.execute(() -> {
            List<OriGramAttachmentDraftStore.Entry> result = null;
            try {
                ArrayList<OriGramAttachmentDraftStore.Entry> entries = new ArrayList<>();
                for (OriGramAttachmentDraftStore.Header header : store().readHeaders(key)) {
                    if (header.kind != TEXT_POLL && header.kind != TEXT_TODO && header.kind != CONTACTS && header.kind != GALLERY) continue;
                    OriGramAttachmentDraftStore.Entry entry = store().readEntry(key, header.id);
                    if (entry != null) entries.add(entry);
                }
                result = entries;
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final List<OriGramAttachmentDraftStore.Entry> loaded = result;
            AndroidUtilities.runOnUIThread(() -> callback.onLoaded(loaded));
        });
    }

    static void put(String key, OriGramAttachmentDraftStore.Entry entry, long replacedId) {
        if (entry.assetGeneration != null) throw new IllegalArgumentException("Asset plan required");
        queue.execute(() -> {
            try {
                store().putEntry(key, entry, replacedId);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
        });
    }

    private static OriGramDraftAssetVault vault() {
        return new OriGramDraftAssetVault(ApplicationLoader.applicationContext.getNoBackupFilesDir());
    }

    static OriGramDraftAssetVault.Plan planAssets(List<String> paths) {
        return vault().plan(paths);
    }

    static OriGramDraftAssetVault.Plan planAssets(List<String> paths, java.util.Map<String, String> originalNames) {
        return vault().plan(paths, originalNames);
    }

    static OriGramDraftAssetVault.Plan planAssets(List<String> paths, java.util.Map<String, String> originalNames,
                                                  java.util.Set<String> trustedWorkingSources) {
        return vault().plan(paths, originalNames, trustedWorkingSources);
    }

    static boolean belongsToGeneration(String path, String generation) {
        return vault().belongsToGeneration(path, generation);
    }

    interface WorkingCopy {
        void onReady(java.util.Map<String, String> paths);
    }

    static void prepareWorkingCopy(String generation, WorkingCopy callback) {
        queue.execute(() -> {
            java.util.Map<String, String> result = null;
            try {
                result = vault().workingCopy(generation);
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
            final java.util.Map<String, String> paths = result;
            AndroidUtilities.runOnUIThread(() -> callback.onReady(paths));
        });
    }

    interface Saved {
        void onSaved(boolean success);
    }

    /**
     * The encoded payload must reference plan.destination(source), not the
     * source paths. A failed copy cannot overwrite the previous DB snapshot.
     * If commit outcome is uncertain, keep the generation for later cleanup.
     */
    static void putWithAssets(String key, OriGramAttachmentDraftStore.Entry entry, long replacedId,
                              OriGramDraftAssetVault.Plan plan, Saved callback) {
        if (plan == null || !plan.generation.equals(entry.assetGeneration)) {
            throw new IllegalArgumentException("Mismatched draft asset generation");
        }
        queue.execute(() -> {
            boolean success = false;
            try {
                vault().materialize(plan);
                store().putEntry(key, entry, replacedId);
                success = true;
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
            final boolean saved = success;
            AndroidUtilities.runOnUIThread(() -> callback.onSaved(saved));
        });
    }

    static void delete(String key, long id) {
        if (key == null || id == 0) return;
        queue.execute(() -> {
            try {
                store().deleteEntry(key, id);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
        });
    }

    static void clearAccount(int account) {
        queue.execute(() -> {
            try {
                store().clearAccount(account);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
        });
    }
}
