package org.telegram.messenger;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded OpenType fvar reader, independent of Android's font renderer. */
public final class OriGramFontAxes {
    private OriGramFontAxes() {}
    public static final int STEPS = 200;

    public static final class Axis {
        public final String tag;
        public final float min, normal, max;

        Axis(String tag, float min, float normal, float max) {
            this.tag = tag; this.min = min; this.normal = normal; this.max = max;
        }
        public float clamp(float value) {
            return Float.isFinite(value) ? Math.max(min, Math.min(max, value)) : normal;
        }
        public int position(float value) {
            return Math.max(0, Math.min(STEPS, (int) Math.round((clamp(value) - (double) min) / (max - (double) min) * STEPS)));
        }
        public float value(int position) {
            if (position == position(normal)) return normal;
            return clamp((float) (min + (max - (double) min) * Math.max(0, Math.min(STEPS, position)) / STEPS));
        }
    }

    public static List<Axis> read(File file) {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            long length = in.length();
            if (length < 12 || length > OriGramEmojiFontFile.MAX_BYTES) return Collections.emptyList();
            int magic = in.readInt();
            if (magic != 0x00010000 && magic != 0x4f54544f) return Collections.emptyList();
            int tables = in.readUnsignedShort();
            if (tables < 1 || tables > 128 || 12L + 16L * tables > length) return Collections.emptyList();
            long offset = 0, size = 0;
            for (int i = 0; i < tables; i++) {
                in.seek(12L + i * 16L);
                if (in.readInt() != 0x66766172) continue;
                in.readInt();
                offset = Integer.toUnsignedLong(in.readInt());
                size = Integer.toUnsignedLong(in.readInt());
                break;
            }
            if (size < 16 || offset < 12L + tables * 16L || offset > length || size > length - offset)
                return Collections.emptyList();
            in.seek(offset);
            if (in.readUnsignedShort() != 1 || in.readUnsignedShort() != 0) return Collections.emptyList();
            int start = in.readUnsignedShort();
            in.readUnsignedShort();
            int count = in.readUnsignedShort(), axisSize = in.readUnsignedShort();
            if (count < 1 || count > 64 || axisSize < 20 || start < 16
                    || start + (long) count * axisSize > size) return Collections.emptyList();
            ArrayList<Axis> axes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                in.seek(offset + start + (long) i * axisSize);
                byte[] tagBytes = new byte[4];
                in.readFully(tagBytes);
                String tag = new String(tagBytes, java.nio.charset.StandardCharsets.US_ASCII);
                float min = in.readInt() / 65536f;
                float normal = in.readInt() / 65536f;
                float max = in.readInt() / 65536f;
                int flags = in.readUnsignedShort();
                if (!tag.matches("[A-Za-z0-9 ]{4}") || min >= max || normal < min || normal > max
                        || (flags & 1) != 0) continue;
                boolean duplicate = false;
                for (Axis axis : axes) if (axis.tag.equals(tag)) { duplicate = true; break; }
                if (!duplicate) axes.add(new Axis(tag, min, normal, max));
            }
            return Collections.unmodifiableList(axes);
        } catch (IOException | RuntimeException e) {
            return Collections.emptyList();
        }
    }
}
