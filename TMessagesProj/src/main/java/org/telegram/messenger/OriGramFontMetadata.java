package org.telegram.messenger;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** Bounded SFNT metadata reader. Font parsing and validation remain separate. */
public final class OriGramFontMetadata {
    private OriGramFontMetadata() {}

    public static String displayName(File file, String fallback) {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            long length = in.length();
            if (length < 12 || length > OriGramEmojiFontFile.MAX_BYTES) return fallback;
            int magic = in.readInt();
            if (magic != 0x00010000 && magic != 0x4f54544f) return fallback;
            int count = in.readUnsignedShort();
            if (count < 1 || count > 128 || 12L + count * 16L > length) return fallback;
            long offset = 0, size = 0;
            for (int i = 0; i < count; i++) {
                in.seek(12L + i * 16L);
                if (in.readInt() != 0x6e616d65) continue;
                in.readInt();
                offset = Integer.toUnsignedLong(in.readInt());
                size = Integer.toUnsignedLong(in.readInt());
                break;
            }
            if (size < 6 || offset < 12L + count * 16L || offset > length || size > length - offset) return fallback;
            in.seek(offset);
            int format = in.readUnsignedShort();
            int records = in.readUnsignedShort();
            int storage = in.readUnsignedShort();
            if (format > 1 || records > 4096 || 6L + records * 12L > size
                    || storage < 6L + records * 12L || storage > size) return fallback;
            int bestScore = -1;
            String best = fallback;
            for (int i = 0; i < records; i++) {
                in.seek(offset + 6L + i * 12L);
                int platform = in.readUnsignedShort(), encoding = in.readUnsignedShort();
                int language = in.readUnsignedShort(), name = in.readUnsignedShort();
                int bytes = in.readUnsignedShort(), start = in.readUnsignedShort();
                if (name != 4 && name != 16 && name != 1) continue;
                if (platform != 0 && !(platform == 3 && (encoding == 0 || encoding == 1 || encoding == 10))) continue;
                if (bytes < 2 || bytes > 2048 || (bytes & 1) != 0 || (long) storage + start + bytes > size) continue;
                int score = (name == 4 ? 30 : name == 16 ? 20 : 10)
                        + (language == 0x0409 ? 4 : platform == 0 ? 2 : 0);
                if (score <= bestScore) continue;
                byte[] value = new byte[bytes];
                in.seek(offset + storage + start);
                in.readFully(value);
                String label = new String(value, StandardCharsets.UTF_16BE)
                        .replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", " ").trim();
                if (label.isEmpty() || label.indexOf('\ufffd') >= 0) continue;
                best = label.substring(0, Math.min(120, label.length()));
                bestScore = score;
            }
            return best;
        } catch (IOException | RuntimeException e) {
            return fallback;
        }
    }

    public static String exportName(File file, String name) {
        String extension = ".ttf";
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            if (in.readInt() == 0x4f54544f) extension = ".otf";
        } catch (IOException ignored) {}
        String base = name.replaceAll("(?i)\\.(ttf|otf)$", "")
                .replaceAll("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]", "_").trim();
        if (base.isEmpty() || base.equals(".") || base.equals("..")) base = "font";
        return base.substring(0, Math.min(100, base.length())) + extension;
    }

    /** Copies the original validated file, not a reconstructed font. */
    public static void export(File file, OutputStream output) throws IOException {
        if (!file.isFile() || file.length() < 12 || file.length() > OriGramEmojiFontFile.MAX_BYTES)
            throw new IOException("Font unavailable");
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int n; long total = 0;
            while ((n = in.read(buffer)) != -1) {
                total += n;
                if (total > OriGramEmojiFontFile.MAX_BYTES) throw new IOException("Font too large");
                output.write(buffer, 0, n);
            }
        }
        output.flush();
    }
}
