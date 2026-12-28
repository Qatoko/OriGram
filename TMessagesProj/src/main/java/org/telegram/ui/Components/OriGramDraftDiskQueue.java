package org.telegram.ui.Components;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.OriGramDraftSendReferences;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Serial disk queue. Only encoded bytes cross the UI/worker boundary. */
final class OriGramDraftDiskQueue {
    // The existing numeric kinds remain readable; polls may now include
    // supported attachments that do not reference local files.
    static final int TEXT_POLL = 1, TEXT_TODO = 2, CONTACTS = 3, GALLERY = 4, DOCUMENTS = 5, MUSIC = 6, LOCATION = 7, EDIT = 8;

    static boolean supportsKind(int kind) {
        return kind == TEXT_POLL || kind == TEXT_TODO || kind == CONTACTS || kind == GALLERY || kind == DOCUMENTS || kind == MUSIC || kind == LOCATION;
    }

    interface HeadersLoaded {
        void onLoaded(List<OriGramAttachmentDraftStore.Header> headers);
    }

    interface EntryLoaded {
        void onLoaded(OriGramAttachmentDraftStore.Entry entry);
    }

    private static final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor(
            runnable -> new Thread(runnable, "OriGramDraftDisk"));
    private static OriGramAttachmentDraftStore store;
    // Worker-owned, conservative session leases. A preview or image loader
    // may retain an immutable file even after its draft was removed.
    private static final java.util.HashSet<String> readGenerations = new java.util.HashSet<>();
    // A published working copy may reach any editor, image loader or send
    // worker. Retain the entire generation until process death, even if its
    // draft is subsequently deleted. Only pre-handoff cancellation may
    // explicitly delete such a directory.
    private static final java.util.HashSet<String> workingSessionGenerations = new java.util.HashSet<>();
    private static boolean workingLeaseUnknown;
    private static boolean sweepEnabled;
    private static long lastSweep = -1;
    private static ScheduledFuture<?> pendingSweep;
    private static final long SWEEP_INTERVAL = 60_000L;

    private static void maybeSweep(boolean force) {
        if (!sweepEnabled) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (!force && lastSweep >= 0 && now - lastSweep < SWEEP_INTERVAL) {
            // Coalesce bursts without losing the last cleanup request.
            if (pendingSweep == null) {
                pendingSweep = queue.schedule(() -> {
                    pendingSweep = null;
                    maybeSweep(false);
                }, SWEEP_INTERVAL - (now - lastSweep), TimeUnit.MILLISECONDS);
            }
            return;
        }
        if (pendingSweep != null) {
            pendingSweep.cancel(false);
            pendingSweep = null;
        }
        lastSweep = now;
        try {
            java.util.Set<String> retained = store().readAssetGenerations();
            retained.addAll(readGenerations);
            OriGramDraftAssetVault assets = vault();
            assets.sweepUnreferenced(retained);
            assets.sweepWorkingStaging(workingSessionGenerations);
            store().reclaimFreePages();
        } catch (java.io.IOException | RuntimeException error) {
            // A failed reference query must not be interpreted as no drafts.
            FileLog.e(error);
        }
    }

    /** Read-only header access must not schedule recurring filesystem sweeps. */
    private static void firstSuccessfulRead() {
        if (!sweepEnabled) {
            sweepEnabled = true;
            maybeSweep(false);
        }
    }

    private static void notifyInventoryChanged(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return;
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getInstance(account)
                .postNotificationName(NotificationCenter.oriGramDraftInventoryChanged, true));
    }

    private static void notifyInventoryChanged(String key) {
        try {
            notifyInventoryChanged(Integer.parseInt(key.substring(0, key.indexOf(':'))));
        } catch (RuntimeException error) { FileLog.e(error); }
    }

    private OriGramDraftDiskQueue() {}

    private static OriGramAttachmentDraftStore store() {
        if (store == null) {
            store = new OriGramAttachmentDraftStore(ApplicationLoader.applicationContext);
        }
        return store;
    }

    static void deleteInventory(int account, long userId,
                                java.util.Map<String, java.util.Map<Long, String>> selected,
                                java.util.function.Consumer<java.util.Map<String, java.util.Set<Long>>> callback) {
        queue.execute(() -> {
            java.util.Map<String, java.util.Set<Long>> removed = null;
            try {
                removed = store().deleteInventory(account, userId, selected);
                // Settings can be the first entry point after a restart.
                // The cleaner still requires its own successful global
                // reference query and all process leases before deletion.
                sweepEnabled = true;
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final java.util.Map<String, java.util.Set<Long>> result = removed;
            AndroidUtilities.runOnUIThread(() -> callback.accept(result));
            if (result != null && !result.isEmpty()) {
                notifyInventoryChanged(account);
                maybeSweep(true);
            }
        });
    }

    /** Lightweight inventory for shortcuts: no asset measurement or payload decoding. */
    static void loadShortcutInventory(int account, long userId,
                                      java.util.function.Consumer<OriGramDraftInventory.Snapshot> callback) {
        queue.execute(() -> {
            OriGramDraftInventory.Snapshot result = null;
            try {
                List<OriGramAttachmentDraftStore.InventoryRow> stored = store().readInventory(account, userId);
                firstSuccessfulRead();
                List<OriGramDraftInventory.Item> items = new ArrayList<>();
                for (OriGramAttachmentDraftStore.InventoryRow row : stored) {
                    items.add(new OriGramDraftInventory.Item(row.key, row.header.id, row.header.kind,
                            row.header.count, row.header.codecVersion, row.header.title, row.payloadBytes,
                            -1L, row.revision));
                }
                result = new OriGramDraftInventory.Snapshot(items, -1L, -1L, false, -1L);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final OriGramDraftInventory.Snapshot snapshot = result;
            AndroidUtilities.runOnUIThread(() -> callback.accept(snapshot));
        });
    }

    static void loadInventory(int account, long userId,
                              java.util.function.Consumer<OriGramDraftInventory.Snapshot> callback) {
        queue.execute(() -> {
            OriGramDraftInventory.Snapshot result = null;
            try {
                List<OriGramAttachmentDraftStore.InventoryRow> stored = store().readInventory(account, userId);
                firstSuccessfulRead();
                OriGramDraftAssetVault assets = vault();
                java.util.HashMap<String, Long> measured = new java.util.HashMap<>();
                List<OriGramDraftInventory.Item> items = new ArrayList<>();
                long payloadBytes = 0L, assetBytes = 0L;
                boolean complete = true;
                for (OriGramAttachmentDraftStore.InventoryRow row : stored) {
                    long bytes = 0L;
                    if (row.generation != null) {
                        Long known = measured.get(row.generation);
                        if (known == null) {
                            try {
                                known = assets.measureGeneration(row.generation);
                            } catch (java.io.IOException | RuntimeException error) {
                                FileLog.e(error);
                                known = -1L;
                            }
                            measured.put(row.generation, known);
                            if (known >= 0L) assetBytes = Math.addExact(assetBytes, known);
                        }
                        bytes = known;
                        if (bytes < 0L) complete = false;
                    }
                    payloadBytes = Math.addExact(payloadBytes, row.payloadBytes);
                    items.add(new OriGramDraftInventory.Item(row.key, row.header.id, row.header.kind,
                            row.header.count, row.header.codecVersion, row.header.title, row.payloadBytes, bytes, row.revision));
                }
                long workingBytes = -1L;
                try {
                    workingBytes = assets.measureWorkingCopies();
                } catch (java.io.IOException | RuntimeException error) {
                    FileLog.e(error);
                }
                result = new OriGramDraftInventory.Snapshot(items, payloadBytes, assetBytes, complete, workingBytes);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final OriGramDraftInventory.Snapshot snapshot = result;
            AndroidUtilities.runOnUIThread(() -> callback.accept(snapshot));
        });
    }

    static void loadHeaders(String key, HeadersLoaded callback) {
        queue.execute(() -> {
            List<OriGramAttachmentDraftStore.Header> result = null;
            try {
                result = store().readHeaders(key);
                firstSuccessfulRead();
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final List<OriGramAttachmentDraftStore.Header> headers = result;
            AndroidUtilities.runOnUIThread(() -> callback.onLoaded(headers));
        });
    }

    static void loadEntry(String key, long id, EntryLoaded callback) {
        queue.execute(() -> {
            OriGramAttachmentDraftStore.Entry result = null;
            try {
                result = store().readEntry(key, id);
                if (result != null && result.assetGeneration != null) {
                    readGenerations.add(result.assetGeneration);
                }
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final OriGramAttachmentDraftStore.Entry entry = result;
            AndroidUtilities.runOnUIThread(() -> callback.onLoaded(entry));
        });
    }

    static void put(String key, OriGramAttachmentDraftStore.Entry entry, long replacedId, Saved callback) {
        if (entry.assetGeneration != null) throw new IllegalArgumentException("Asset plan required");
        queue.execute(() -> {
            boolean success = false;
            try {
                store().putEntry(key, entry, replacedId);
                sweepEnabled = true;
                success = true;
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            final boolean saved = success;
            AndroidUtilities.runOnUIThread(() -> callback.onSaved(saved));
            if (saved) notifyInventoryChanged(key);
            // Failed asset publication may still have left an orphan generation.
            maybeSweep(false);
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
        void onReady(OriGramAttachmentDraftStore.Entry entry, java.util.Map<String, String> paths);
    }

    static void prepareWorkingCopy(String key, long id, String generation, WorkingCopy callback) {
        queue.execute(() -> {
            java.util.Map<String, String> result = null;
            OriGramAttachmentDraftStore.Entry source = null;
            try {
                // A visible preview may still own the old decoded PhotoEntries.
                source = store().readEntry(key, id);
                if (source == null || !generation.equals(source.assetGeneration)) {
                    AndroidUtilities.runOnUIThread(() -> callback.onReady(null, null));
                    return;
                }
                readGenerations.add(generation);
                OriGramDraftAssetVault assets = vault();
                result = assets.workingCopy(generation);
                try {
                    assets.claimWorkingCopy(result);
                    workingSessionGenerations.add(assets.workingGeneration(result));
                } catch (java.io.IOException | RuntimeException error) {
                    // No path has been exposed yet. On an uncertain claim
                    // fail closed; never allow a marked directory into a send.
                    FileLog.e(error);
                    try {
                        // No paths escaped. A verified deletion makes the failed claim harmless.
                        assets.removeUnclaimedWorkingCopy(result);
                    } catch (java.io.IOException | RuntimeException cleanupError) {
                        workingLeaseUnknown = true;
                        FileLog.e(cleanupError);
                    }
                    result = null;
                }
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
            final java.util.Map<String, String> paths = result;
            final OriGramAttachmentDraftStore.Entry entry = paths == null ? null : source;
            AndroidUtilities.runOnUIThread(() -> callback.onReady(entry, paths));
        });
    }

    /**
     * Inventory only: not a deletion permit. Callback runs on the disk
     * coordinator after all storage queues respond. Merge leases at the
     * end, including copies published while database reads were in flight.
     */
    static void collectWorkingReferences(java.util.function.Consumer<java.util.Set<String>> callback) {
        OriGramDraftSendReferences.collectAll(queue, persisted -> {
            if (persisted == null || workingLeaseUnknown) {
                callback.accept(null);
                return;
            }
            java.util.Set<String> retained = new java.util.HashSet<>(persisted);
            retained.addAll(workingSessionGenerations);
            callback.accept(java.util.Collections.unmodifiableSet(retained));
        });
    }

    /** Explicit diagnostics only; never use the scan to delete claimed copies. */
    static void inspectWorkingCopies(java.util.function.Consumer<OriGramDraftInventory.WorkingReport> callback) {
        collectWorkingReferences(retained -> {
            OriGramDraftInventory.WorkingReport result = null;
            try {
                result = vault().inspectWorkingCopies(retained);
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
            final OriGramDraftInventory.WorkingReport report = result;
            AndroidUtilities.runOnUIThread(() -> callback.accept(report));
        });
    }

    /** Only for a working copy whose UI handoff was cancelled before remapping. */
    static void discardUnclaimedWorkingCopy(java.util.Map<String, String> paths) {
        if (paths == null || paths.isEmpty()) return;
        java.util.Map<String, String> detached = new java.util.HashMap<>(paths);
        queue.execute(() -> {
            try {
                OriGramDraftAssetVault assets = vault();
                String generation = assets.workingGeneration(detached);
                if (!workingSessionGenerations.contains(generation)) return;
                assets.removeUnclaimedWorkingCopy(detached);
                // Only a verified, pre-handoff cancellation releases a lease.
                workingSessionGenerations.remove(generation);
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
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
                entry.checkWritable();
                vault().materialize(plan);
                store().putEntry(key, entry, replacedId);
                sweepEnabled = true;
                success = true;
            } catch (java.io.IOException | RuntimeException error) {
                FileLog.e(error);
            }
            final boolean saved = success;
            AndroidUtilities.runOnUIThread(() -> callback.onSaved(saved));
            if (saved) notifyInventoryChanged(key);
            // Failed asset publication may still have left an orphan generation.
            maybeSweep(false);
        });
    }

    static void delete(String key, long id) {
        if (key == null || id == 0) return;
        queue.execute(() -> {
            try {
                if (store().deleteEntry(key, id) > 0) {
                    sweepEnabled = true;
                    notifyInventoryChanged(key);
                    maybeSweep(false);
                }
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
        });
    }

    static void clearEditDrafts() {
        queue.execute(() -> {
            try {
                store().clearEditDrafts();
                sweepEnabled = true;
                for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                    notifyInventoryChanged(account);
                }
                maybeSweep(false);
            } catch (RuntimeException error) { FileLog.e(error); }
        });
    }

    static void clearAccount(int account) {
        queue.execute(() -> {
            try {
                store().clearAccount(account);
                sweepEnabled = true;
                notifyInventoryChanged(account);
            } catch (RuntimeException error) {
                FileLog.e(error);
            }
            maybeSweep(true);
        });
    }
}
