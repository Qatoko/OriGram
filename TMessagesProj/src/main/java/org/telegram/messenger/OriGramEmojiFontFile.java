package org.telegram.messenger;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.HashMap;
import java.util.Map;

/** Structural preflight only. Android's font parser still validates actual glyph data. */
public final class OriGramEmojiFontFile {
    public static final long MAX_BYTES = 64L * 1024 * 1024;
    private static final int MAX_TABLES = 128;
    private OriGramEmojiFontFile() {}

    public static void validate(File file) throws IOException { validate(file, true); }
    public static void validateText(File file) throws IOException { validate(file, false); }

    private static void validate(File file, boolean emoji) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            long length = in.length();
            if (length < 12 || length > MAX_BYTES) throw new IOException("Font size");
            int magic = in.readInt();
            if (magic != 0x00010000 && magic != 0x4f54544f) throw new IOException("Not a single SFNT font");
            int count = in.readUnsignedShort();
            long directoryEnd = 12L + 16L * count;
            if (count < 1 || count > MAX_TABLES || directoryEnd > length) throw new IOException("Table count");
            in.seek(12);
            Map<Integer, long[]> tables = new HashMap<>();
            for (int i = 0; i < count; i++) {
                int tag = in.readInt();
                in.readInt(); // checksum; Android validates font contents
                long offset = Integer.toUnsignedLong(in.readInt());
                long size = Integer.toUnsignedLong(in.readInt());
                if (offset > length || size > length - offset || (size != 0 && offset < directoryEnd))
                    throw new IOException("Table outside font");
                if (tables.put(tag, new long[]{offset, size}) != null) throw new IOException("Duplicate table");
            }
            for (long[] a : tables.values()) for (long[] b : tables.values()) {
                if (a != b && a[1] > 0 && b[1] > 0 && a[0] < b[0] + b[1] && b[0] < a[0] + a[1])
                    throw new IOException("Overlapping tables");
            }
            if (!has(tables, "cmap", 4) || !has(tables, "head", 54) || !has(tables, "maxp", 6))
                throw new IOException("Missing required tables");
            boolean color = has(tables, "CBDT", 4) && has(tables, "CBLC", 8)
                    || has(tables, "COLR", 14) && has(tables, "CPAL", 12)
                    || has(tables, "sbix", 8);
            if (emoji && !color) throw new IOException("No supported color tables");
            if (!emoji && (color || !(has(tables, "glyf", 1) && has(tables, "loca", 2)
                    || has(tables, "CFF ", 4) || has(tables, "CFF2", 5))))
                throw new IOException("Not an outline text font");
        }
    }

    private static boolean has(Map<Integer, long[]> tables, String name, int min) {
        int tag = 0;
        for (int i = 0; i < 4; i++) tag = (tag << 8) | name.charAt(i);
        long[] entry = tables.get(tag);
        return entry != null && entry[1] >= min;
    }
}
