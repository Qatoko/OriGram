package android.graphics;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Require byte-for-byte agreement with the Python reader's encoded image. */
public final class BitmapFactory {
    public static final class Options {
        public Bitmap.Config inPreferredConfig;
        public boolean inScaled, inPremultiplied;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options options) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(data, offset, length);
            String key = HexFormat.of().formatHex(digest.digest());
            byte[] rgba = Files.readAllBytes(Paths.get(System.getProperty("fixture.dir"), key));
            if (rgba.length != 64 * 64 * 4 || options.inScaled) throw new AssertionError(key);
            int[] pixels = new int[64 * 64];
            for (int i = 0; i < pixels.length; i++) {
                int j = i * 4;
                pixels[i] = (rgba[j + 3] << 24) | ((rgba[j] & 255) << 16)
                        | ((rgba[j + 1] & 255) << 8) | (rgba[j + 2] & 255);
            }
            return Bitmap.createBitmap(pixels, 64, 64, options.inPreferredConfig);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
