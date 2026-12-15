package org.telegram.messenger;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.io.OutputStream;
import java.io.FileOutputStream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** First-pass validation of an untrusted .icons ZIP, before parsing or installing it. */
public final class OriGramIconArchive {
    private static final long MAX_ARCHIVE = 100L * 1024 * 1024;
    private static final long MAX_TOTAL = MAX_ARCHIVE;
    private static final long MAX_FILE = 10L * 1024 * 1024;
    private static final int MAX_METADATA = 256 * 1024;
    private static final int MAX_ENTRIES = 3000;
    private static final int MAX_RATIO = 250;

    private OriGramIconArchive() {}

    public static final class Manifest {
        public final String rootPrefix;
        public final String json;
        private final Set<String> entries;
        private Manifest(String rootPrefix, String json, Set<String> entries) {
            this.rootPrefix = rootPrefix;
            this.json = json;
            this.entries = Collections.unmodifiableSet(new HashSet<>(entries));
        }
    }

    // Run off the UI thread, on a private immutable copy of the input archive.
    public static Manifest validate(File archive) throws IOException {
        if (!archive.isFile() || archive.length() > MAX_ARCHIVE) {
            throw new IOException("Invalid icon archive size");
        }
        try (ZipFile zip = new ZipFile(archive)) {
            Map<String, ZipEntry> files = new HashMap<>();
            Map<String, Boolean> names = new HashMap<>();
            Enumeration<? extends ZipEntry> entries = zip.entries();
            int count = 0;
            long total = 0;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (++count > MAX_ENTRIES) throw new IOException("Too many archive entries");
                String name = checkedPath(entry.getName(), entry.isDirectory());
                if (names.put(name, entry.isDirectory()) != null) {
                    throw new IOException("Duplicate archive entry");
                }
                if (entry.isDirectory()) {
                    if (entry.getSize() != 0) throw new IOException("Invalid directory entry");
                    continue;
                }
                long size = entry.getSize();
                long compressed = entry.getCompressedSize();
                if (size < 0 || compressed < 0 || size > MAX_FILE || total + size > MAX_TOTAL
                        || (size > 0 && (compressed == 0 || size > compressed * (long) MAX_RATIO))) {
                    throw new IOException("Archive size or compression limit exceeded");
                }
                total += size;
                files.put(name, entry);
            }
            for (String name : names.keySet()) {
                for (int slash = name.indexOf('/'); slash >= 0; slash = name.indexOf('/', slash + 1)) {
                    if (Boolean.FALSE.equals(names.get(name.substring(0, slash)))) {
                        throw new IOException("File/directory collision");
                    }
                }
            }
            String prefix = "";
            if (!files.containsKey("metadata.json")) {
                String folder = null;
                for (String name : files.keySet()) {
                    int slash = name.indexOf('/');
                    if (slash < 0) throw new IOException("Missing metadata.json");
                    String first = name.substring(0, slash + 1);
                    if (folder != null && !folder.equals(first)) throw new IOException("Ambiguous pack root");
                    folder = first;
                }
                if (folder == null) throw new IOException("Empty archive");
                prefix = folder;
            }
            ZipEntry metadata = files.get(prefix + "metadata.json");
            if (metadata == null || metadata.getSize() > MAX_METADATA) {
                throw new IOException("Missing or oversized metadata.json");
            }
            ByteArrayOutputStream manifest = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            total = 0;
            for (ZipEntry entry : files.values()) {
                long written = 0;
                CRC32 crc = new CRC32();
                try (InputStream input = zip.getInputStream(entry)) {
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        written += read;
                        total += read;
                        if (written > MAX_FILE || total > MAX_TOTAL || written > entry.getSize()
                                || (entry == metadata && written > MAX_METADATA)) {
                            throw new IOException("Actual decompressed size exceeds limit");
                        }
                        crc.update(buffer, 0, read);
                        if (entry == metadata) manifest.write(buffer, 0, read);
                    }
                }
                if (written != entry.getSize() || crc.getValue() != entry.getCrc()) {
                    throw new IOException("Corrupt archive entry");
                }
            }
            return new Manifest(prefix, StandardCharsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(manifest.toByteArray())).toString(), files.keySet());
        }
    }

    /** Only paths relative to the validated pack root may be referenced by metadata. */
    public static String requireEntry(Manifest manifest, String relativePath) throws IOException {
        String path = checkedPath(relativePath, false);
        if ("metadata.json".equals(path) || !manifest.entries.contains(manifest.rootPrefix + path)) {
            throw new IOException("Missing or invalid icon entry");
        }
        return manifest.rootPrefix + path;
    }

    /** Extract one referenced file into an exclusively owned staging directory.
     * Caller must keep the archive private and immutable since validate(). */
    public static void extractEntry(ZipFile zip, Manifest manifest, String path, File destination) throws IOException {
        ZipEntry entry = zip.getEntry(requireEntry(manifest, path));
        if (entry == null || entry.isDirectory() || entry.getSize() < 0 || entry.getSize() > MAX_FILE) {
            throw new IOException("Invalid icon entry");
        }
        if (!destination.createNewFile()) throw new IOException("Destination already exists");
        boolean success = false;
        try {
            long written = 0;
            CRC32 crc = new CRC32();
            try (InputStream input = zip.getInputStream(entry); OutputStream out = new FileOutputStream(destination)) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    written += read;
                    if (written > MAX_FILE || written > entry.getSize()) throw new IOException("Icon exceeds size limit");
                    crc.update(buffer, 0, read);
                    out.write(buffer, 0, read);
                }
            }
            if (written != entry.getSize() || crc.getValue() != entry.getCrc()) throw new IOException("Corrupt icon entry");
            success = true;
        } finally {
            if (!success) destination.delete();
        }
    }

    private static String checkedPath(String name, boolean directory) throws IOException {
        if (directory && name.endsWith("/")) name = name.substring(0, name.length() - 1);
        if (name.length() > 512 || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0) {
            throw new IOException("Unsafe archive path");
        }
        for (String component : name.split("/", -1)) {
            if (component.isEmpty() || component.equals(".") || component.equals("..")) {
                throw new IOException("Unsafe archive path");
            }
            for (int i = 0; i < component.length(); i++) {
                if (Character.isISOControl(component.charAt(i))) throw new IOException("Unsafe archive path");
            }
        }
        return name;
    }
}
