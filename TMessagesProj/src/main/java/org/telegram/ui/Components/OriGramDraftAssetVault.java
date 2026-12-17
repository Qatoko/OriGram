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
    static final class Plan {
        final String generation;
        private final File root;
        private final List<String> sources;
        private final List<String> names;

        private Plan(File root, List<String> paths, java.util.Map<String, String> originalNames) {
            if (paths == null || paths.isEmpty()) throw new IllegalArgumentException("Empty draft asset plan");
            this.root = root;
            generation = UUID.randomUUID().toString();
            ArrayList<String> sourceList = new ArrayList<>();
            ArrayList<String> nameList = new ArrayList<>();
            for (String path : paths) {
                if (path == null || !new File(path).isAbsolute()) {
                    throw new IllegalArgumentException("Invalid asset path");
                }
                if (sourceList.contains(path)) continue;
                String name = new File(path).getName();
                int dot = name.lastIndexOf('.');
                String extension = dot >= 0 ? name.substring(dot) : "";
                if (!extension.matches("\\.[a-zA-Z0-9]{1,12}")) extension = "";
                String destinationName = originalNames.get(path);
                if (destinationName == null) destinationName = sourceList.size() + extension;
                if (!validName(destinationName) || nameList.contains(destinationName)) {
                    throw new IllegalArgumentException("Invalid or conflicting draft asset name");
                }
                nameList.add(destinationName);
                sourceList.add(path);
            }
            sources = Collections.unmodifiableList(sourceList);
            names = Collections.unmodifiableList(nameList);
        }

        String destination(String source) {
            int i = sources.indexOf(source);
            if (i < 0) throw new IllegalArgumentException("Asset was not planned");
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
        return new Plan(root, paths, originalNames);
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
        File workRoot = new File(root.getParentFile(), "origram_draft_work");
        if (!workRoot.isDirectory() && !workRoot.mkdirs()) throw new IOException("Cannot create draft working directory");
        File target = new File(workRoot.getCanonicalFile(), UUID.randomUUID().toString());
        if (!target.mkdir()) throw new IOException("Cannot create draft working copy");
        java.util.HashMap<String, String> paths = new java.util.HashMap<>();
        boolean success = false;
        try {
            for (File file : files) {
                if (!file.equals(file.getCanonicalFile()) || !file.isFile()) {
                    throw new IOException("Unexpected committed draft asset");
                }
                File copy = new File(target, file.getName());
                copyChecked(file, copy);
                paths.put(new File(new File(root, generation), file.getName()).getAbsolutePath(),
                        copy.getAbsolutePath());
            }
            success = true;
            return paths;
        } finally {
            if (!success) removeFlatDirectory(target);
        }
    }

    /** Lexical membership only; actual existence is checked on the disk queue. */
    boolean belongsToGeneration(String path, String generation) {
        if (path == null || generation == null
                || !generation.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) return false;
        File file = new File(path);
        return new File(root, generation).getAbsoluteFile().equals(file.getParentFile())
                && validName(file.getName());
    }

    /** Publish a complete generation by renaming a staging directory on the same volume. */
    void materialize(Plan plan) throws IOException {
        if (plan == null || !root.equals(plan.root)) throw new IllegalArgumentException("Foreign asset plan");
        if (!root.isDirectory() && !root.mkdirs()) throw new IOException("Cannot create draft asset vault");
        File target = child(plan.generation);
        File staging = child(plan.generation + ".part");
        if (target.exists() || !staging.mkdir()) throw new IOException("Draft asset generation already exists");
        boolean published = false;
        try {
            for (int i = 0; i < plan.sources.size(); i++) {
                File source = new File(plan.sources.get(i)).getCanonicalFile();
                if (!source.isFile() || !source.canRead()) throw new IOException("Draft asset unavailable");
                copyChecked(source, new File(staging, plan.names.get(i)));
            }
            if (!staging.renameTo(target)) throw new IOException("Cannot publish draft asset generation");
            published = true;
        } finally {
            if (!published) removeFlatDirectory(staging);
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
        File base = root.getCanonicalFile();
        File file = new File(base, name);
        if (!file.equals(file.getCanonicalFile())) throw new IOException("Unexpected asset directory link");
        return file;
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
        if (!directory.exists()) return;
        File[] files = directory.listFiles();
        if (files == null) throw new IOException("Cannot list draft assets");
        for (File file : files) {
            if (!file.equals(file.getCanonicalFile()) || !file.isFile()) {
                throw new IOException("Unexpected draft asset entry");
            }
        }
        for (File file : files) {
            if (!file.delete()) throw new IOException("Cannot remove draft asset");
        }
        if (!directory.delete()) throw new IOException("Cannot remove draft asset directory");
    }
}
