import android.graphics.Bitmap;
import org.telegram.messenger.EmojiPack;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Arrays;

public final class Test {
    public static void main(String[] args) throws Exception {
        System.setProperty("fixture.failOpen", "true");
        try {
            EmojiPack.getInstance();
            throw new AssertionError("Expected failed open");
        } catch (IOException expected) {
            // A transient read failure must not poison the class initializer.
        } finally {
            System.clearProperty("fixture.failOpen");
        }
        EmojiPack pack = EmojiPack.getInstance();
        if (pack != EmojiPack.getInstance() || pack.getEmoji(-1, 0) != null || pack.getEmoji(0, 4096) != null) {
            throw new AssertionError("Loader identity or invalid key handling");
        }
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(new FileInputStream(args[0])))) {
            int count = input.readInt();
            int[] pixels = new int[64 * 64];
            int[] expected = new int[pixels.length];
            int masks = 0;
            Bitmap first = null;
            int[] firstPixels = null;
            for (int i = 0; i < count; i++) {
                int key = input.readUnsignedShort();
                if (input.readUnsignedShort() != 65535) masks++;
                if (i % 97 == 0) pack.clearCache();
                Bitmap bitmap = pack.getEmoji(key / 4096, key % 4096);
                if (bitmap == null) throw new AssertionError("Missing emoji " + key);
                bitmap.getPixels(pixels, 0, 64, 0, 0, 64, 64);
                for (int j = 0; j < pixels.length; j++) expected[j] = input.readInt();
                int mismatch = Arrays.mismatch(pixels, expected);
                if (mismatch >= 0) throw new AssertionError("Emoji " + key + ", pixel " + mismatch);
                if (i == 0) {
                    first = bitmap;
                    firstPixels = pixels.clone();
                } else bitmap.recycle();
            }
            if (first == null || input.read() != -1) throw new AssertionError("Incorrect record count");
            first.getPixels(pixels, 0, 64, 0, 0, 64, 64);
            if (!Arrays.equals(pixels, firstPixels)) throw new AssertionError("Returned bitmap changed");
            System.out.println("Verified " + count + " emoji, including " + masks + " with masks");
        }
    }
}
