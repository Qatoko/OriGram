package android.graphics;

public final class Bitmap {
    public enum Config { ARGB_8888 }

    private int[] pixels;
    private final int width, height;

    private Bitmap(int[] pixels, int width, int height) {
        this.pixels = pixels.clone();
        this.width = width;
        this.height = height;
    }

    public static Bitmap createBitmap(int[] pixels, int width, int height, Config config) {
        if (pixels.length < width * height || config != Config.ARGB_8888) throw new AssertionError();
        return new Bitmap(pixels, width, height);
    }

    public void getPixels(int[] output, int offset, int stride, int x, int y, int w, int h) {
        for (int i = 0; i < h; i++) {
            System.arraycopy(pixels, (y + i) * width + x, output, offset + i * stride, w);
        }
    }

    public void recycle() { pixels = null; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
}
