package org.telegram.messenger;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Rebuild a validated pack without modifying its original generation. */
public final class OriGramIconEditorArchive {
    private static final long LIMIT = 100L * 1024 * 1024;
    private OriGramIconEditorArchive() {}

    public static void rewrite(File original, OriGramIconArchive.Manifest manifest, File destination,
                               byte[] metadata, String removedPath, String addedPath, byte[] added) throws IOException {
        if ((original == null) != (manifest == null) || (addedPath == null) != (added == null)
                || metadata.length > 256 * 1024 || (added != null && added.length > 10 * 1024 * 1024)) {
            throw new IOException("Invalid edit");
        }
        if (addedPath != null && !addedPath.matches("origram_edit_[a-f0-9-]{36}\\.(png|webp|svg)"))
            throw new IOException("Invalid replacement path");
        if (!destination.createNewFile()) throw new IOException("Destination exists");
        boolean success = false;
        String prefix = manifest == null ? "" : manifest.rootPrefix;
        try {
            try (ZipFile source = original == null ? null : new ZipFile(original);
                 ZipOutputStream output = new ZipOutputStream(new FileOutputStream(destination))) {
                // Avoid excessive compression ratios on highly repetitive vector resources.
                output.setLevel(0);
                long total = metadata.length + (added == null ? 0 : added.length);
                if (source != null) {
                    Enumeration<? extends ZipEntry> entries = source.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry entry = entries.nextElement();
                        String name = entry.getName();
                        if (entry.isDirectory() || name.equals(prefix + "metadata.json")
                                || (removedPath != null && name.equals(prefix + removedPath))) continue;
                        if (addedPath != null && name.equals(prefix + addedPath)) throw new IOException("Replacement collision");
                        total += entry.getSize();
                        if (total > LIMIT) throw new IOException("Pack too large");
                        output.putNextEntry(new ZipEntry(name));
                        try (InputStream input = source.getInputStream(entry)) {
                            byte[] buffer = new byte[16384]; long written = 0; int n;
                            while ((n = input.read(buffer)) != -1) {
                                written += n;
                                if (written > entry.getSize()) throw new IOException("Entry size changed");
                                output.write(buffer, 0, n);
                            }
                            if (written != entry.getSize()) throw new IOException("Entry size changed");
                        }
                        output.closeEntry();
                    }
                }
                put(output, prefix + "metadata.json", metadata);
                if (added != null) put(output, prefix + addedPath, added);
            }
            OriGramIconArchive.validate(destination);
            success = true;
        } finally { if (!success) destination.delete(); }
    }

    private static void put(ZipOutputStream output, String name, byte[] bytes) throws IOException {
        output.putNextEntry(new ZipEntry(name));
        output.write(bytes);
        output.closeEntry();
    }
}
