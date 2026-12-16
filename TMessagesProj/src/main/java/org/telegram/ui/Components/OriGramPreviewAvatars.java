package org.telegram.ui.Components;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.SparseArray;

import org.telegram.messenger.R;

/** Offline photo pool for synthetic settings previews only. */
public final class OriGramPreviewAvatars {
    private static final int SIZE = 256;
    public static final int ORIGINAL = R.drawable.origram_weather_preview_cat;
    private static final int[] SAMPLES = {
            R.drawable.origram_preview_cat_gray_white,
            R.drawable.origram_preview_cat_tabby,
            ORIGINAL,
            R.drawable.origram_preview_cat_ginger,
            R.drawable.origram_preview_cat_sleepy
    };
    private static final SparseArray<Bitmap> CACHE = new SparseArray<>(SAMPLES.length);

    private OriGramPreviewAvatars() {}

    public static int forSample(int index) {
        return SAMPLES[Math.floorMod(index, SAMPLES.length)];
    }

    /** Decode once per portrait at avatar resolution, rather than at photo or screen resolution. */
    public static synchronized Bitmap bitmap(Context context, int resource) {
        Bitmap cached = CACHE.get(resource);
        if (cached != null && !cached.isRecycled()) return cached;
        Resources res = context.getResources();
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(res, resource, options);
        int shortest = Math.min(options.outWidth, options.outHeight);
        if (shortest <= 0) return null;
        options.inSampleSize = 1;
        while (shortest / (options.inSampleSize * 2) >= SIZE) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        Bitmap photo = BitmapFactory.decodeResource(res, resource, options);
        if (photo == null) return null;
        // Face-centered crops calibrated on each source, before native circular/forum clipping.
        float x = .5f, y = .5f;
        if (resource == R.drawable.origram_preview_cat_gray_white) { x = .42f; y = .51f; }
        else if (resource == R.drawable.origram_preview_cat_sleepy) { x = .36f; y = .40f; }
        else if (resource == R.drawable.origram_preview_cat_ginger) { x = .36f; y = .49f; }
        else if (resource == R.drawable.origram_preview_cat_tabby) { x = .48f; y = .46f; }
        int side = Math.min(photo.getWidth(), photo.getHeight());
        int left = Math.max(0, Math.min(photo.getWidth() - side, Math.round(x * photo.getWidth() - side / 2f)));
        int top = Math.max(0, Math.min(photo.getHeight() - side, Math.round(y * photo.getHeight() - side / 2f)));
        Bitmap result = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        result.setDensity(Bitmap.DENSITY_NONE);
        new Canvas(result).drawBitmap(photo, new Rect(left, top, left + side, top + side),
                new Rect(0, 0, SIZE, SIZE), new Paint(Paint.FILTER_BITMAP_FLAG));
        photo.recycle();
        CACHE.put(resource, result);
        return result;
    }
}
