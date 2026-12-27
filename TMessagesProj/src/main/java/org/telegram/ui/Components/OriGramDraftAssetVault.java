package org.telegram.ui.Components;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Immutable disk snapshots of draft-owned temporary assets. The root must be
 * a private, non-cache, non-backup directory. Planning does no filesystem I/O;
 * materialization and cleanup run on the serial disk queue.
 *
 * Never pass a committed snapshot file to a mutable editor or uploader: they
 * may rename/delete files. Restore working copies before transferring ownership.
 */
final class OriGramDraftAssetVault {
    // Reserved at the generation root; named user documents live in item-N slots.
    private static final String UNCLAIMED_MARKER = ".origram-unclaimed-v1";
    static final class Plan {
        final String generation;
        private final File root;
        private final List<String> sources;
        private final List<String> names;
        private final java.util.Map<String, Integer> sourceIndices;
        private final java.util.Set<String> trustedWorkingSources, namedSources;

        private Plan(File root, List<String> paths, java.util.Map<String, String> originalNames,
                     java.util.Set<String> trustedWorkingSources) {
            this.trustedWorkingSources = Collections.unmodifiableSet(new java.util.HashSet<>(trustedWorkingSources));
            java.util.HashSet<String> named = new java.util.HashSet<>();
            for (java.util.Map.Entry<String, String> entry : originalNames.entrySet()) {
                if (entry.getValue() != null) named.add(entry.getKey());
            }
            this.namedSources = Collections.unmodifiableSet(named);
            if (paths == null || paths.isEmpty()) throw new IllegalArgumentException("Empty draft asset plan");
            this.root = root;
            generation = UUID.randomUUID().toString();
            ArrayList<String> sourceList = new ArrayList<>();
            ArrayList<String> nameList = new ArrayList<>();
            java.util.HashMap<String, Integer> indices = new java.util.HashMap<>();
            for (String path : paths) {
                if (path == null || (!new File(path).isAbsolute()
                        && !(path.startsWith("content://") && namedSources.contains(path)))) {
                    throw new IllegalArgumentException("Invalid asset path");
                }
                if (indices.containsKey(path)) continue;
                String name = new File(path).getName();
                int dot = name.lastIndexOf('.');
                String extension = dot >= 0 ? name.substring(dot) : "";
                if (!extension.matches("\\.[a-zA-Z0-9]{1,12}")) extension = "";
                String destinationName = originalNames.get(path);
                if (destinationName == null) destinationName = sourceList.size() + extension;
                if (!validName(destinationName)) {
                    throw new IllegalArgumentException("Invalid draft asset name");
                }
                // Independent slots keep the original basename even when
                // two selected documents have exactly the same name.
                nameList.add(namedSources.contains(path)
                        ? "item-" + sourceList.size() + "/" + destinationName : destinationName);
                indices.put(path, sourceList.size());
                sourceList.add(path);
            }
            sources = Collections.unmodifiableList(sourceList);
            names = Collections.unmodifiableList(nameList);
            sourceIndices = Collections.unmodifiableMap(indices);
        }

        String destination(String source) {
            Integer i = sourceIndices.get(source);
            if (i == null) throw new IllegalArgumentException("Asset was not planned");
            return new File(new File(root, generation), names.get(i)).getAbsolutePath();
        }
    }

    private final File root;

    OriGramDraftAssetVault(File noBackupDir) {
        root = new File(noBackupDir, "origram_draft_assets");
    }

    Plan plan(List<String> paths) {
        return plan(paths, java.util.Collections.emptyMap());
    }

    Plan plan(List<String> paths, java.util.Map<String, String> originalNames) {
        return plan(paths, originalNames, java.util.Collections.emptySet());
    }

    Plan plan(List<String> paths, java.util.Map<String, String> originalNames,
              java.util.Set<String> trustedWorkingSources) {
        return new Plan(root, paths, originalNames, trustedWorkingSources);
    }

    private static boolean validName(String name) {
        return name != null && !name.isEmpty() && !name.equals(".") && !name.equals("..")
                && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf(0) < 0
                && name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 255;
    }

    /** Copy a committed generation to a separate mutable directory on demand.
     * The committed files are never handed to the editor or send pipeline.
     */
    java.util.Map<String, String> workingCopy(String generation) throws IOException {
        File source = child(generation);
        File[] files = source.listFiles();
        if (files == null || files.length == 0) throw new IOException("Missing draft asset generation");
        File workRoot = checkedWorkingRoot();
        ensurePrivateRoot(workRoot);
        File target = new File(workRoot, UUID.randomUUID().toString());
        File staging = new File(workRoot, target.getName() + ".part");
        if (target.exists() || !staging.mkdir()) throw new IOException("Cannot create draft working copy");
        java.util.HashMap<String, String> paths = new java.util.HashMap<>();
        boolean success = false;
        try {
            for (File file : files) {
                if (!file.equals(file.getCanonicalFile())) throw new IOException("Unexpected asset link");
                if (file.isDirectory() && slotName(file.getName())) {
                    File[] children = file.listFiles();
                    if (children == null || children.length != 1) throw new IOException("Invalid asset slot");
                    copyWorkingAsset(source, staging, target, generation, file.getName() + "/" + children[0].getName(), paths);
                } else {
                    copyWorkingAsset(source, staging, target, generation, file.getName(), paths);
                }
            }
            // A crash after publication but before UI handoff must not leak
            // this otherwise complete working copy. A marker is removed
            // durably before any path can escape to the editor.
            File marker = new File(staging, UNCLAIMED_MARKER);
            if (!marker.createNewFile()) throw new IOException("Cannot mark unclaimed working copy");
            syncGenerationDirectories(staging);
            if (!staging.renameTo(target)) throw new IOException("Cannot publish draft working copy");
            // Claim also syncs the parent before exposing any path. Persist
            // this marked publication now so recovery has a stable marker.
            syncDirectory(workRoot);
            success = true;
            return paths;
        } finally {
            if (!success) removeFlatDirectory(staging);
        }
    }

    private static boolean slotName(String name) {
        return name != null && name.matches("item-[0-9]+");
    }

    private void copyWorkingAsset(File source, File staging, File target, String generation, String relative,
                                  java.util.Map<String, String> paths) throws IOException {
        File file = new File(source, relative);
        if (!file.equals(file.getCanonicalFile()) || !file.isFile() || !validName(file.getName())) {
            throw new IOException("Unexpected committed draft asset");
        }
        File copy = new File(staging, relative);
        File parent = copy.getParentFile();
        if (!parent.isDirectory() && !parent.mkdir()) throw new IOException("Cannot create asset slot");
        copyChecked(file, copy);
        paths.put(new File(new File(root, generation), relative).getAbsolutePath(),
                new File(target, relative).getAbsolutePath());
    }

    private File checkedAssetRoot() throws IOException {
        File expected = new File(root.getParentFile().getCanonicalFile(), root.getName());
        if (!expected.equals(root.getCanonicalFile())) throw new IOException("Unexpected asset root link");
        return expected;
    }

    private static void ensurePrivateRoot(File directory) throws IOException {
        if (!directory.equals(directory.getCanonicalFile())) throw new IOException("Unexpected draft root link");
        if (!directory.isDirectory() && !directory.mkdir()) throw new IOException("Cannot create draft root");
        // Sync the parent even if a previous interrupted operation created
        // the root but never persisted its directory entry.
        syncDirectory(directory.getParentFile());
    }

    /** File data is already synced; make every nested name durable too. */
    private static void syncGenerationDirectories(File directory) throws IOException {
        if (!directory.equals(directory.getCanonicalFile()) || !directory.isDirectory()) {
            throw new IOException("Unexpected draft generation directory");
        }
        File[] children = directory.listFiles();
        if (children == null) throw new IOException("Cannot list draft generation");
        for (File child : children) {
            if (!child.equals(child.getCanonicalFile())) throw new IOException("Unexpected draft asset link");
            if (child.isDirectory()) {
                if (!slotName(child.getName())) throw new IOException("Unexpected draft asset directory");
                File[] files = child.listFiles();
                if (files == null || files.length != 1 || !files[0].isFile()
                        || !files[0].equals(files[0].getCanonicalFile())) {
                    throw new IOException("Invalid draft asset slot");
                }
                syncDirectory(child);
            } else if (!child.isFile()) {
                throw new IOException("Unexpected draft asset entry");
            }
        }
        syncDirectory(directory);
    }

    private File checkedWorkingRoot() throws IOException {
        File expected = new File(root.getParentFile().getCanonicalFile(), "origram_draft_work");
        if (!expected.equals(expected.getCanonicalFile())) throw new IOException("Unexpected working root link");
        return expected;
    }

    private static boolean workingGenerationName(String name) {
        return name != null && name.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    /**
     * Only the map returned by workingCopy, before any of its paths have
     * been attached to a draft, preview, or send operation, may be used here.
     * All destinations must belong to one verified private directory.
     */
    void removeUnclaimedWorkingCopy(java.util.Map<String, String> paths) throws IOException {
        File directory = checkedWorkingDirectory(paths);
        if (directory != null) removeFlatDirectory(directory);
    }

    /** Verify a freshly published copy before recording its session lease. */
    String workingGeneration(java.util.Map<String, String> paths) throws IOException {
        File directory = checkedWorkingDirectory(paths);
        if (directory == null) throw new IOException("Empty working copy");
        return directory.getName();
    }

    /** Must succeed on the disk queue before paths can be exposed to the UI. */
    void claimWorkingCopy(java.util.Map<String, String> paths) throws IOException {
        File directory = checkedWorkingDirectory(paths);
        if (directory == null) throw new IOException("Empty working copy");
        File marker = new File(directory, UNCLAIMED_MARKER);
        if (!isUnclaimedMarker(marker) || !marker.delete()) {
            throw new IOException("Cannot claim draft working copy");
        }
        // Persist the marker removal and directory rename. Never hand off
        // paths if the filesystem could resurrect an unclaimed marker after
        // an abrupt shutdown while a persisted message still uses the copy.
        syncDirectory(directory);
        syncDirectory(directory.getParentFile());
    }

    private static boolean isUnclaimedMarker(File marker) throws IOException {
        return marker.equals(marker.getCanonicalFile()) && marker.isFile() && marker.length() == 0;
    }

    private static void syncDirectory(File directory) throws IOException {
        try {
            // O_DIRECTORY is not exposed by the public Android SDK.
            // Verify the opened descriptor itself before syncing it instead.
            java.io.FileDescriptor descriptor = android.system.Os.open(directory.getAbsolutePath(),
                    android.system.OsConstants.O_RDONLY, 0);
            try {
                if (!android.system.OsConstants.S_ISDIR(android.system.Os.fstat(descriptor).st_mode)) {
                    throw new IOException("Expected draft working directory");
                }
                android.system.Os.fsync(descriptor);
            } finally {
                android.system.Os.close(descriptor);
            }
        } catch (android.system.ErrnoException error) {
            throw new IOException("Cannot sync draft working directory", error);
        }
    }

    private File checkedWorkingDirectory(java.util.Map<String, String> paths) throws IOException {
        if (paths == null || paths.isEmpty()) return null;
        File workRoot = checkedWorkingRoot();
        File directory = null;
        for (String path : paths.values()) {
            File file = new File(path);
            if (!file.equals(file.getCanonicalFile()) || !file.isFile()) {
                throw new IOException("Unexpected unclaimed working file");
            }
            File parent = file.getParentFile();
            if (parent != null && slotName(parent.getName())) parent = parent.getParentFile();
            if (parent == null || !workingGenerationName(parent.getName())
                    || !workRoot.equals(parent.getParentFile())
                    || (directory != null && !directory.equals(parent))) {
                throw new IOException("Invalid unclaimed working directory");
            }
            directory = parent;
        }
        return directory;
    }

    /** Logical file sizes only, without opening media or following links. */
    long measureGeneration(String generation) throws IOException {
        if (!workingGenerationName(generation)) throw new IOException("Invalid asset generation");
        File expected = new File(root.getParentFile().getCanonicalFile(), root.getName());
        if (!expected.equals(root.getCanonicalFile())) throw new IOException("Unexpected asset root link");
        File directory = child(generation);
        if (!directory.isDirectory()) throw new IOException("Missing asset generation");
        return measureFlatGeneration(directory);
    }

    /** Device-wide working copies are not attributable to a single account. */
    long measureWorkingCopies() throws IOException {
        File directory = checkedWorkingRoot();
        if (!directory.exists()) return 0L;
        File[] children = directory.listFiles();
        if (children == null) throw new IOException("Cannot list working drafts");
        long bytes = 0L;
        for (File child : children) {
            String name = child.getName();
            if (!workingGenerationName(name) && !(name.endsWith(".part")
                    && workingGenerationName(name.substring(0, name.length() - 5)))) continue;
            bytes = Math.addExact(bytes, measureFlatGeneration(child));
        }
        return bytes;
    }

    /** Read-only categorization; an absent reference is not permission to delete. */
    OriGramDraftInventory.WorkingReport inspectWorkingCopies(java.util.Set<String> retained) throws IOException {
        File directory = checkedWorkingRoot();
        long referenced = 0, unverified = 0, unclaimed = 0;
        int referencedCount = 0, unverifiedCount = 0, unclaimedCount = 0;
        File[] children = directory.exists() ? directory.listFiles() : new File[0];
        if (children == null) throw new IOException("Cannot list working drafts");
        for (File child : children) {
            String name = child.getName();
            boolean staging = name.endsWith(".part") && workingGenerationName(name.substring(0, name.length() - 5));
            if (!staging && !workingGenerationName(name)) continue;
            long bytes = measureFlatGeneration(child);
            String generation = staging ? name.substring(0, name.length() - 5) : name;
            if (retained != null && retained.contains(generation)) {
                referenced = Math.addExact(referenced, bytes);
                referencedCount++;
            } else if (staging || isUnclaimedMarker(new File(child, UNCLAIMED_MARKER))) {
                unclaimed = Math.addExact(unclaimed, bytes);
                unclaimedCount++;
            } else {
                unverified = Math.addExact(unverified, bytes);
                unverifiedCount++;
            }
        }
        return new OriGramDraftInventory.WorkingReport(retained != null, referenced, referencedCount,
                unverified, unverifiedCount, unclaimed, unclaimedCount);
    }

    private static long measureFlatGeneration(File directory) throws IOException {
        if (!directory.equals(directory.getCanonicalFile()) || !directory.isDirectory()) {
            throw new IOException("Unexpected draft asset directory");
        }
        File[] files = directory.listFiles();
        if (files == null) throw new IOException("Cannot list draft assets");
        long bytes = 0L;
        for (File file : files) {
            if (!file.equals(file.getCanonicalFile())) throw new IOException("Unexpected asset link");
            if (file.isDirectory() && slotName(file.getName())) {
                File[] children = file.listFiles();
                if (children == null) throw new IOException("Cannot list draft slot");
                for (File child : children) {
                    if (!child.equals(child.getCanonicalFile()) || !child.isFile()) {
                        throw new IOException("Unexpected nested asset");
                    }
                    bytes = Math.addExact(bytes, child.length());
                }
            } else if (file.isFile()) {
                bytes = Math.addExact(bytes, file.length());
            } else {
                throw new IOException("Unexpected asset entry");
            }
        }
        return bytes;
    }

    /** Staging and marked copies never escaped to the editor. */
    void sweepWorkingStaging(java.util.Set<String> sessionGenerations) throws IOException {
        File workRoot = checkedWorkingRoot();
        if (!workRoot.exists()) return;
        File[] children = workRoot.listFiles();
        if (children == null) throw new IOException("Cannot list working drafts");
        for (File directory : children) {
            String name = directory.getName();
            boolean staging = name.endsWith(".part")
                    && workingGenerationName(name.substring(0, name.length() - 5));
            if (!staging && (!workingGenerationName(name) || sessionGenerations.contains(name))) continue;
            try {
                if (!directory.equals(directory.getCanonicalFile()) || !directory.isDirectory()) continue;
                // Old unmarked UUID directories may have been used by sends;
                // their absence from an incomplete reference scan is not proof.
                if (staging || isUnclaimedMarker(new File(directory, UNCLAIMED_MARKER))) {
                    removeFlatDirectory(directory);
                }
            } catch (IOException | RuntimeException error) {
                org.telegram.messenger.FileLog.e(error);
            }
        }
    }

    /** Lexical membership only; actual existence is checked on the disk queue. */
    boolean belongsToGeneration(String path, String generation) {
        if (path == null || generation == null
                || !generation.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) return false;
        File file = new File(path);
        File parent = file.getParentFile();
        File base = new File(root, generation).getAbsoluteFile();
        return validName(file.getName()) && parent != null
                && (base.equals(parent) || (slotName(parent.getName()) && base.equals(parent.getParentFile())));
    }

    /** Publish a complete generation by renaming a staging directory on the same volume. */
    void materialize(Plan plan) throws IOException {
        if (plan == null || !root.equals(plan.root)) throw new IllegalArgumentException("Foreign asset plan");
        File assetRoot = checkedAssetRoot();
        ensurePrivateRoot(assetRoot);
        File target = child(plan.generation);
        File staging = child(plan.generation + ".part");
        if (target.exists() || !staging.mkdir()) throw new IOException("Draft asset generation already exists");
        boolean published = false;
        try {
            for (int i = 0; i < plan.sources.size(); i++) {
                String path = plan.sources.get(i);
                File destination = new File(staging, plan.names.get(i));
                File parent = destination.getParentFile();
                if (!parent.isDirectory() && !parent.mkdir()) throw new IOException("Cannot create asset slot");
                if (path.startsWith("content://")) {
                    copyContentUri(android.net.Uri.parse(path), destination);
                } else {
                    File source = new File(path).getCanonicalFile();
                    if (!source.isFile() || !source.canRead()) throw new IOException("Draft asset unavailable");
                    // Named plans contain user-selected documents/music. Do not
                    // turn a rejected private-file selection into a sendable copy.
                    if (org.telegram.messenger.AndroidUtilities.isInternalUri(android.net.Uri.fromFile(source))
                            && plan.namedSources.contains(path)
                            && !(plan.trustedWorkingSources.contains(path)
                            && org.telegram.ui.Components.poll.attached.PollAttachedMediaFile.isDraftWorkingPath(path))) {
                        throw new IOException("Private document source rejected");
                    }
                    copyChecked(source, destination);
                }
            }
            // A successful DB write must never reference an undurable
            // directory rename or an unsynced document slot.
            syncGenerationDirectories(staging);
            if (!staging.renameTo(target)) throw new IOException("Cannot publish draft asset generation");
            syncDirectory(assetRoot);
            published = true;
        } finally {
            if (!published) removeFlatDirectory(staging);
        }
    }

    private static void copyContentUri(android.net.Uri uri, File target) throws IOException {
        if (!"content".equals(uri.getScheme())
                || org.telegram.messenger.AndroidUtilities.isInternalUri(uri)) {
            throw new IOException("Unsupported draft document URI");
        }
        android.content.ContentResolver resolver = org.telegram.messenger.ApplicationLoader.applicationContext.getContentResolver();
        android.os.ParcelFileDescriptor descriptor = resolver.openFileDescriptor(uri, "r");
        if (descriptor == null) throw new IOException("Draft document URI unavailable");
        // AutoCloseInputStream owns the descriptor. Do not separately close a
        // FileInputStream and ParcelFileDescriptor wrapping the same fd.
        try (java.io.InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            if (org.telegram.messenger.AndroidUtilities.isInternalUri(descriptor.getFd())) {
                throw new IOException("Draft document URI unavailable or private");
            }
            long expected = descriptor.getStatSize();
            if (!target.createNewFile()) throw new IOException("Draft asset already exists");
            long copied = 0;
            // Keep the descriptor open throughout the copy; no URI grant is
            // needed after the protected snapshot is committed.
            try (FileOutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[128 * 1024];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                    copied += n;
                }
                out.flush();
                out.getFD().sync();
            }
            if (expected >= 0 && copied != expected) throw new IOException("Incomplete draft document");
        }
    }

    private static void copyChecked(File source, File target) throws IOException {
        long expectedLength = source.length();
        long expectedModified = source.lastModified();
        long copied = 0;
        byte[] buffer = new byte[128 * 1024];
        if (!target.createNewFile()) throw new IOException("Draft asset already exists");
        try (FileInputStream in = new FileInputStream(source);
             FileOutputStream out = new FileOutputStream(target)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                copied += n;
            }
            out.flush();
            out.getFD().sync();
        }
        if (copied != expectedLength || source.length() != expectedLength
                || source.lastModified() != expectedModified) {
            throw new IOException("Draft asset changed during copy");
        }
    }

    private File child(String name) throws IOException {
        if (!name.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(\\.part)?")) {
            throw new IllegalArgumentException("Invalid draft asset generation");
        }
        File base = checkedAssetRoot();
        File file = new File(base, name);
        if (!file.equals(file.getCanonicalFile())) throw new IOException("Unexpected asset directory link");
        return file;
    }

    /**
     * Called on the serial disk queue only, after a successful complete
     * reference query. The caller also keeps all generations read during
     * this process: previews may outlive their list entries.
     * Never inspect the mutable working directory or original media here.
     */
    void sweepUnreferenced(java.util.Set<String> retained) throws IOException {
        if (retained == null) throw new IllegalArgumentException("Missing draft references");
        File expected = new File(root.getParentFile().getCanonicalFile(), root.getName());
        if (!expected.equals(root.getCanonicalFile())) throw new IOException("Unexpected asset root link");
        if (!expected.exists()) return;
        File[] children = expected.listFiles();
        if (children == null) throw new IOException("Cannot list draft asset vault");
        for (File directory : children) {
            String name = directory.getName();
            if (!name.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(\\.part)?")) continue;
            if (retained.contains(name)) continue;
            String generation = name.endsWith(".part") ? name.substring(0, name.length() - 5) : name;
            if (retained.contains(generation)) continue;
            try {
                if (!directory.equals(directory.getCanonicalFile()) || !directory.isDirectory()) continue;
                // Staging is never in flight here: materialization and the
                // sweep run on the same single-thread executor.
                removeFlatDirectory(child(name));
            } catch (IOException | RuntimeException error) {
                org.telegram.messenger.FileLog.e(error);
            }
        }
    }

    /**
     * Only for a generation proven unreferenced by the DB and by active readers.
     * Never follows directory links or deletes a source file outside the vault.
     */
    void removeGeneration(String generation) throws IOException {
        if (generation == null || generation.endsWith(".part")) throw new IllegalArgumentException("Invalid generation");
        removeFlatDirectory(child(generation));
    }

    private static void removeFlatDirectory(File directory) throws IOException {
        if (!directory.equals(directory.getCanonicalFile())) throw new IOException("Unexpected cleanup directory link");
        if (!directory.exists()) return;
        if (!directory.isDirectory()) throw new IOException("Expected cleanup directory");
        File[] files = directory.listFiles();
        if (files == null) throw new IOException("Cannot list draft assets");
        for (File file : files) {
            if (!file.equals(file.getCanonicalFile())) throw new IOException("Unexpected draft asset link");
            if (file.isDirectory() && slotName(file.getName())) {
                File[] children = file.listFiles();
                if (children == null) throw new IOException("Cannot list draft asset slot");
                for (File child : children) {
                    if (!child.equals(child.getCanonicalFile()) || !child.isFile()) {
                        throw new IOException("Unexpected nested draft asset");
                    }
                }
            } else if (!file.isFile()) {
                throw new IOException("Unexpected draft asset entry");
            }
        }
        for (File file : files) {
            if (file.isDirectory()) {
                for (File child : file.listFiles()) {
                    if (!child.delete()) throw new IOException("Cannot remove draft asset");
                }
            }
            if (!file.delete()) throw new IOException("Cannot remove draft asset");
        }
        if (!directory.delete()) throw new IOException("Cannot remove draft asset directory");
    }
}
