package org.telegram.ui.Components;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.util.LruCache;
import android.widget.ImageView;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/** An inline, text-tinted icon that participates in centered text measurement. */
public final class OriGramInlineLabelIcon {
    private OriGramInlineLabelIcon() {}

    /** Prefer the actual Telegram outline resources, including the native msg2
     * settings family. Only OriGram-specific meanings without a native outline
     * use our own artwork. Do not recolor or replace native media/badge icons
     * outside of settings. All mappings resolve in one step. */
    public static int resolveSettingsIcon(int resource) {
        if (resource == R.drawable.outline_header_qr_24) return R.drawable.ori_settings_outline_qr;
        if (resource == R.drawable.msg_filled_datausage) return R.drawable.msg2_data;
        if (resource == R.drawable.msg_filled_sdcard) return R.drawable.menu_storage_path;
        if (resource == R.drawable.msg_filled_data_files) return R.drawable.msg_sendfile;
        if (resource == R.drawable.msg_filled_data_music) return R.drawable.msg_tone_on;
        if (resource == R.drawable.msg_filled_data_videos) return R.drawable.outline_profile_video_24;
        if (resource == R.drawable.settings_sounds) return R.drawable.msg_voice_speaker;
        if (resource == R.drawable.filled_access_location) return R.drawable.msg_location;
        if (resource == R.drawable.input_mic) return R.drawable.msg_voice_unmuted;
        if (resource == R.drawable.origram_pack_native_menu_smile_add) return R.drawable.menu_smile_add;
        if (resource == R.drawable.origram_pack_native_msg_notifications) return R.drawable.msg_notifications;
        if (resource == R.drawable.origram_pack_native_msg_block) return R.drawable.msg_block;
        if (resource == R.drawable.settings_devices) return R.drawable.msg2_devices;
        if (resource == R.drawable.settings_folders) return R.drawable.msg2_folder;
        if (resource == R.drawable.settings_gift) return R.drawable.menu_gift;
        if (resource == R.drawable.settings_language) return R.drawable.msg2_language;
        if (resource == R.drawable.settings_premium) return R.drawable.msg_fave;
        if (resource == R.drawable.settings_stars) return R.drawable.msg_fave;
        if (resource == R.drawable.settings_ask) return R.drawable.msg2_ask_question;
        if (resource == R.drawable.menu_premium_tools) return R.drawable.msg_customize;
        if (resource == R.drawable.ori_native_settings_fun) return R.drawable.ori_settings_outline_fun;
        if (resource == R.drawable.settings_privacy) return R.drawable.msg2_secret;
        if (resource == R.drawable.settings_policy) return R.drawable.msg_policy;
        if (resource == R.drawable.settings_data) return R.drawable.msg2_data;
        if (resource == R.drawable.settings_faq) return R.drawable.msg2_help;
        if (resource == R.drawable.settings_features) return R.drawable.menu_lightbulb;
        if (resource == R.drawable.filled_fab_compose_32) return R.drawable.outline_profile_edit_24;
        if (resource == R.drawable.ori_native_settings_record) return R.drawable.msg_video;
        if (resource == R.drawable.msg2_speech) return R.drawable.msg_voice_unmuted;
        if (resource == R.drawable.msg2_discussion) return R.drawable.msg_discussion;
        if (resource == R.drawable.smiles_tab_smiles) return R.drawable.msg_emoji_smiles;
        if (resource == R.drawable.ori_settings_data_usage) return R.drawable.msg2_data;
        if (resource == R.drawable.ori_settings_file) return R.drawable.msg_sendfile;
        if (resource == R.drawable.ori_settings_music) return R.drawable.msg_tone_on;
        if (resource == R.drawable.ori_settings_sdcard) return R.drawable.menu_storage_path;
        if (resource == R.drawable.ori_logic_volume) return R.drawable.msg_voice_speaker;
        if (resource == R.drawable.ori_logic_video) return R.drawable.outline_profile_video_24;
        if (resource == R.drawable.ori_logic_play_circle) return R.drawable.msg2_animations;
        if (resource == R.drawable.ori_settings_outline_animation) return R.drawable.msg2_animations;
        if (resource == R.drawable.ori_settings_outline_compose) return R.drawable.outline_profile_edit_24;
        if (resource == R.drawable.ori_settings_outline_devices) return R.drawable.msg2_devices;
        if (resource == R.drawable.ori_settings_outline_faq) return R.drawable.msg2_help;
        if (resource == R.drawable.ori_settings_outline_features) return R.drawable.menu_lightbulb;
        if (resource == R.drawable.ori_settings_outline_folders) return R.drawable.msg2_folder;
        if (resource == R.drawable.ori_settings_outline_fun) return R.drawable.ori_settings_outline_fun;
        if (resource == R.drawable.ori_settings_outline_gift) return R.drawable.menu_gift;
        if (resource == R.drawable.ori_settings_outline_help) return R.drawable.msg2_ask_question;
        if (resource == R.drawable.ori_settings_outline_language) return R.drawable.msg2_language;
        if (resource == R.drawable.ori_settings_outline_privacy) return R.drawable.msg_policy;
        if (resource == R.drawable.ori_settings_outline_record) return R.drawable.msg_video;
        if (resource == R.drawable.ori_settings_outline_star) return R.drawable.msg_fave;
        if (resource == R.drawable.ori_settings_outline_tools) return R.drawable.msg_customize;
        if (resource == R.drawable.origram_control_list) return R.drawable.msg_list;
        if (resource == R.drawable.origram_control_text) return R.drawable.msg_text_outlined;
        if (resource == R.drawable.origram_control_swipe_left) return R.drawable.msg_arrow_back;
        if (resource == R.drawable.origram_control_swipe_right) return R.drawable.msg_arrow_forward;
        if (resource == R.drawable.origram_filter_custom) return R.drawable.msg_customize;

        // No equivalent native outline: keep a purpose-built OriGram glyph.
        if (resource == R.drawable.msg_filled_storageusage) return R.drawable.ori_settings_storage;
        if (resource == R.drawable.origram_pack_native_ic_action_play) return R.drawable.ori_logic_play;
        if (resource == R.drawable.origram_pack_native_ic_action_pause) return R.drawable.ori_logic_pause;
        if (resource == R.drawable.ori_native_settings_logic) return R.drawable.ori_settings_outline_logic;
        if (resource == R.drawable.ori_native_settings_playlist) return R.drawable.ori_settings_outline_playlist;
        if (resource == R.drawable.ori_trial_garland) return R.drawable.ori_settings_outline_garland;
        if (resource == R.drawable.ori_native_storm) return R.drawable.ori_settings_outline_storm;
        if (resource == R.drawable.ori_native_frost) return R.drawable.ori_settings_outline_frost;
        if (resource == R.drawable.ori_native_weather_haptics) return R.drawable.ori_settings_outline_haptics;
        if (resource == R.drawable.ori_native_weather_targets) return R.drawable.ori_settings_outline_targets;
        if (resource == R.drawable.ori_native_duck) return R.drawable.ori_settings_outline_duck;
        if (resource == R.drawable.ori_native_flame) return R.drawable.ori_settings_outline_flame;
        if (resource == R.drawable.filled_limit_boost) return R.drawable.ori_settings_outline_boost;
        return resource;
    }


    // All settings surfaces use the visible silhouette, not the resource's
    // nominal canvas (native Telegram assets have different transparent margins).
    private static final LruCache<Long, OpticalBounds> OPTICAL_CACHE = new LruCache<>(192);

    public static OpticalBounds opticalBounds(int resource, Drawable drawable) {
        final long key = ((long) resource << 32)
                | ((long) (drawable.getIntrinsicWidth() & 0xffff) << 16)
                | (drawable.getIntrinsicHeight() & 0xffff);
        OpticalBounds result = OPTICAL_CACHE.get(key);
        if (result == null) {
            result = OpticalBounds.measure(drawable);
            OPTICAL_CACHE.put(key, result);
        }
        return result;
    }

    // Normalize stroke weight independently of the visible bounds. Work only on
    // static monochrome settings artwork; the original resources remain intact
    // for Telegram UI, animated/stateful icons and the live battery shell.
    private static final float STANDARD_STROKE_DP = 1.70f;
    private static final float MAX_STROKE_DELTA_DP = .60f;
    private static final int WEIGHT_SAMPLE = 144;
    private static final LruCache<Long, WeightProfile> WEIGHT_CACHE = new LruCache<>(96);

    private static final class WeightProfile {
        final Bitmap bitmap;
        WeightProfile(Bitmap bitmap) { this.bitmap = bitmap; }
    }

    /** Settings-only artwork, retaining the native silhouette and tint contract. */
    public static Drawable settingsArtwork(android.content.Context context, int resolved) {
        Drawable source = resolved == 0 ? null : context.getDrawable(resolved);
        if (source == null) return null;
        source = source.mutate();
        if (resolved == R.drawable.ori_settings_battery_outline
                || resolved == R.drawable.ori_settings_outline_qr
                || resolved == R.drawable.origram_icon_sky_foreground
                || source.isStateful() || source instanceof android.graphics.drawable.Animatable) {
            return source;
        }
        long key = ((long) resolved << 32)
                | ((long) (context.getResources().getDisplayMetrics().densityDpi & 0xffff) << 16)
                | (context.getResources().getConfiguration().uiMode & 0xffff);
        WeightProfile profile = WEIGHT_CACHE.get(key);
        if (profile == null) {
            profile = new WeightProfile(normalizeWeight(source, resolved));
            WEIGHT_CACHE.put(key, profile);
        }
        if (profile.bitmap == null) return source;
        android.graphics.drawable.BitmapDrawable result =
                new android.graphics.drawable.BitmapDrawable(context.getResources(), profile.bitmap);
        result.setGravity(android.view.Gravity.FILL);
        result.setFilterBitmap(true);
        return result.mutate();
    }

    // These are known line icons even when a caption, small symbol, or
    // intersecting lines make their alpha coverage unusually high.
    private static boolean isDetailedOutline(int resource) {
        return resource == R.drawable.msg_photos
                || resource == R.drawable.msg_gif
                || resource == R.drawable.msg_sticker
                || resource == R.drawable.msg_emoji_smiles
                || resource == R.drawable.msg2_language
                || resource == R.drawable.msg_log
                || resource == R.drawable.msg2_folder
                || resource == R.drawable.msg2_devices
                || resource == R.drawable.msg_voice_speaker
                || resource == R.drawable.menu_gift
                || resource == R.drawable.msg_fave
                || resource == R.drawable.msg_notifications
                || resource == R.drawable.msg_block
                || resource == R.drawable.msg_customize
                || resource == R.drawable.msg2_ask_question
                || resource == R.drawable.ori_settings_outline_playlist
                || resource == R.drawable.ori_settings_outline_fun
                || resource == R.drawable.ori_settings_outline_wallet
                || resource == R.drawable.ori_settings_outline_earnings;
    }

    private static Bitmap normalizeWeight(Drawable source, int resource) {
        int iw = source.getIntrinsicWidth(), ih = source.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) return null;
        float ratio = (float) iw / ih;
        int w = Math.max(12, Math.round(WEIGHT_SAMPLE * Math.min(1f, ratio)));
        int h = Math.max(12, Math.round(WEIGHT_SAMPLE * Math.min(1f, 1f / ratio)));
        int n = w * h, pad = Math.max(3, Math.min(9, Math.min(w, h) / 8));
        Bitmap sample = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Rect previous = new Rect(source.getBounds());
        int[] pixels = new int[n];
        try {
            source.setBounds(pad, pad, w - pad, h - pad);
            source.draw(new Canvas(sample));
            sample.getPixels(pixels, 0, w, 0, 0, w, h);
        } finally {
            source.setBounds(previous);
            sample.recycle();
        }

        int[] alpha = new int[n], distance = new int[n];
        int l = w, t = h, r = -1, b = -1, count = 0, rgb = 0, maxAlpha = 0;
        for (int i = 0; i < n; i++) {
            int a = pixels[i] >>> 24;
            alpha[i] = a;
            if (a > maxAlpha) { maxAlpha = a; rgb = pixels[i] & 0xffffff; }
            if (a >= 32) {
                int x = i % w, y = i / w;
                l = Math.min(l, x); t = Math.min(t, y);
                r = Math.max(r, x); b = Math.max(b, y);
            }
            if (a >= 128) {
                distance[i] = 100000;
                count++;
            }
        }
        if (r < l || b < t || maxAlpha < 240) return null;
        // Don't reinterpret filled symbols or multicolored artwork as strokes.
        float vw = r - l + 1, vh = b - t + 1;
        if (count / (vw * vh) > (isDetailedOutline(resource) ? .72f : .54f)) return null;
        for (int i = 0; i < n; i++) {
            if (alpha[i] < 200) continue;
            int c = pixels[i];
            if (Math.abs(((c >> 16) & 255) - ((rgb >> 16) & 255)) > 18
                    || Math.abs(((c >> 8) & 255) - ((rgb >> 8) & 255)) > 18
                    || Math.abs((c & 255) - (rgb & 255)) > 18) return null;
        }

        // Chamfer distance to the transparent background. Opposing-neighbor
        // maxima approximate the centerlines of the existing outline; the
        // median is insensitive to corners and a few thicker intersections.
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
            int i = y * w + x, d = distance[i];
            if (d == 0) continue;
            d = Math.min(d, distance[i - 1] + 1000);
            d = Math.min(d, distance[i - w] + 1000);
            d = Math.min(d, distance[i - w - 1] + 1414);
            distance[i] = Math.min(d, distance[i - w + 1] + 1414);
        }
        for (int y = h - 2; y >= 1; y--) for (int x = w - 2; x >= 1; x--) {
            int i = y * w + x, d = distance[i];
            if (d == 0) continue;
            d = Math.min(d, distance[i + 1] + 1000);
            d = Math.min(d, distance[i + w] + 1000);
            d = Math.min(d, distance[i + w - 1] + 1414);
            distance[i] = Math.min(d, distance[i + w + 1] + 1414);
        }
        int[] ridges = new int[count];
        int used = 0;
        for (int y = 2; y < h - 2; y++) for (int x = 2; x < w - 2; x++) {
            int i = y * w + x, d = distance[i];
            if (d < 1400) continue;
            if (ridge(d, distance[i - 2], distance[i + 2])
                    || ridge(d, distance[i - 2 * w], distance[i + 2 * w])
                    || ridge(d, distance[i - 2 * w - 2], distance[i + 2 * w + 2])
                    || ridge(d, distance[i - 2 * w + 2], distance[i + 2 * w - 2])) {
                ridges[used++] = d;
            }
        }
        if (used < 8) return null;
        java.util.Arrays.sort(ridges, 0, used);
        float opticalScale = Math.min(24f * .79f / (float) Math.sqrt(vw * vh),
                24f * .90f / Math.max(vw, vh));
        float actual = 2f * (ridges[used / 2] / 1000f - .5f) * opticalScale;
        if (actual < .65f || actual > 3.4f) return null;
        float delta = Math.max(-MAX_STROKE_DELTA_DP,
                Math.min(MAX_STROKE_DELTA_DP, STANDARD_STROKE_DP - actual));
        if (Math.abs(delta) < .05f) return null;

        // Small symmetric subpixel dilation/erosion of alpha, not resizing.
        // Fractional sampling keeps antialiasing and round native corners.
        float radius = Math.abs(delta) / (2f * opticalScale);
        float[] dx = new float[12], dy = new float[12];
        for (int j = 0; j < dx.length; j++) {
            double angle = j * Math.PI * 2 / dx.length;
            dx[j] = radius * (float) Math.cos(angle);
            dy[j] = radius * (float) Math.sin(angle);
        }
        boolean grow = delta > 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            float a = alpha[i];
            for (int j = 0; j < dx.length; j++) {
                float v = sampleAlpha(alpha, w, h, x + dx[j], y + dy[j]);
                a = grow ? Math.max(a, v) : Math.min(a, v);
            }
            pixels[i] = (Math.round(a) << 24) | rgb;
        }
        Bitmap corrected = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
        corrected.setDensity(Bitmap.DENSITY_NONE);
        return corrected;
    }

    private static boolean ridge(int center, int a, int b) {
        return center - a >= 650 && center - b >= 650;
    }

    private static float sampleAlpha(int[] alpha, int w, int h, float x, float y) {
        if (x < 0 || y < 0 || x >= w - 1 || y >= h - 1) return 0;
        int ix = (int) x, iy = (int) y, i = iy * w + ix;
        float fx = x - ix, fy = y - iy;
        return (alpha[i] * (1 - fx) + alpha[i + 1] * fx) * (1 - fy)
                + (alpha[i + w] * (1 - fx) + alpha[i + w + 1] * fx) * fy;
    }

    public static void setImage(ImageView view, int resource) {
        int resolved = resolveSettingsIcon(resource);
        Drawable drawable = settingsArtwork(view.getContext(), resolved);
        view.setImageDrawable(drawable == null ? null : new OpticalDrawable(
                drawable.mutate(), resolved, AndroidUtilities.dp(24)));
    }

    public static final class OpticalBounds {
        private final float width, height, left, top, right, bottom;

        private OpticalBounds(float width, float height, float left, float top, float right, float bottom) {
            this.width = width;
            this.height = height;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        private static OpticalBounds measure(Drawable drawable) {
            final int sample = 96;
            int iw = drawable.getIntrinsicWidth(), ih = drawable.getIntrinsicHeight();
            float ratio = iw > 0 && ih > 0 ? (float) iw / ih : 1f;
            int w = Math.max(1, Math.round(sample * Math.min(1f, ratio)));
            int h = Math.max(1, Math.round(sample * Math.min(1f, 1f / ratio)));
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Rect previous = new Rect(drawable.getBounds());
            try {
                drawable.setBounds(0, 0, w, h);
                drawable.draw(new Canvas(bitmap));
                int[] pixels = new int[w * h];
                bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
                int l = w, t = h, r = -1, b = -1;
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        if ((pixels[y * w + x] >>> 24) < 32) continue;
                        l = Math.min(l, x);
                        t = Math.min(t, y);
                        r = Math.max(r, x);
                        b = Math.max(b, y);
                    }
                }
                if (r >= l && b >= t) {
                    return new OpticalBounds(w, h, l, t, r + 1, b + 1);
                }
                return new OpticalBounds(w, h, 0, 0, w, h);
            } finally {
                drawable.setBounds(previous);
                bitmap.recycle();
            }
        }

        public void place(Drawable drawable, float cx, float cy, float size) {
            if (size <= 0) {
                drawable.setBounds(0, 0, 0, 0);
                return;
            }
            float visibleWidth = right - left, visibleHeight = bottom - top;
            // Keep similar apparent sizes, while never stretching or forcing a
            // horizontal symbol (e.g. battery) into a square.
            float scale = Math.min(size * .79f / (float) Math.sqrt(visibleWidth * visibleHeight),
                    size * .90f / Math.max(visibleWidth, visibleHeight));
            float x = cx - (left + right) * .5f * scale;
            float y = cy - (top + bottom) * .5f * scale;
            drawable.setBounds(Math.round(x), Math.round(y),
                    Math.round(x + width * scale), Math.round(y + height * scale));
        }
    }

    private static final class OpticalDrawable extends Drawable {
        private final Drawable artwork;
        private final OpticalBounds geometry;
        private final int size;

        OpticalDrawable(Drawable artwork, int resource, int size) {
            this.artwork = artwork;
            this.size = size;
            geometry = opticalBounds(resource, artwork);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override protected void onBoundsChange(Rect bounds) {
            geometry.place(artwork, bounds.exactCenterX(), bounds.exactCenterY(),
                    Math.min(bounds.width(), bounds.height()));
        }
        @Override public void draw(Canvas canvas) { artwork.draw(canvas); }
        @Override public void setAlpha(int alpha) { artwork.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { artwork.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setTintList(ColorStateList tint) { artwork.setTintList(tint); invalidateSelf(); }
        @Override public void setTintMode(PorterDuff.Mode mode) { artwork.setTintMode(mode); invalidateSelf(); }
        @Override public boolean isStateful() { return artwork.isStateful(); }
        @Override protected boolean onStateChange(int[] state) {
            boolean changed = artwork.setState(state);
            if (changed) invalidateSelf();
            return changed;
        }
    }

    public static void apply(TextView view, int resource) {
        CharSequence title = view.getText();
        if (title == null || title.length() == 0) return;
        int resolved = resource == 0 ? 0 : resolveSettingsIcon(resource);
        boolean hadIcon = false;
        if (title instanceof Spanned) {
            Spanned spanned = (Spanned) title;
            IconSpan[] icons = spanned.getSpans(0, title.length(), IconSpan.class);
            if (icons.length > 0 && spanned.getSpanStart(icons[0]) == 0) {
                if (icons[0].resource == resolved) return;
                hadIcon = true;
                title = title.subSequence(spanned.getSpanEnd(icons[0]), title.length());
            }
        }
        Drawable icon = settingsArtwork(view.getContext(), resolved);
        if (icon == null) {
            if (hadIcon) {
                view.setText(title);
                view.setContentDescription(title);
            }
            return;
        }
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder("\uFFFC");
        label.append(title);
        label.setSpan(new IconSpan(icon.mutate(), resolved), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(label);
        view.setContentDescription(title);
    }

    private static final class IconSpan extends ReplacementSpan {
        private final Drawable drawable;
        private final int resource;
        private final OpticalBounds geometry;
        private final int size = AndroidUtilities.dp(OriGramSettingsCapsules.LABEL_ICON_DP);
        private final int gap = AndroidUtilities.dp(OriGramSettingsCapsules.LABEL_ICON_GAP_DP);
        IconSpan(Drawable drawable, int resource) {
            this.drawable = drawable;
            this.resource = resource;
            geometry = opticalBounds(resource, drawable);
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return size + gap;
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end,
                                   float x, int top, int y, int bottom, Paint paint) {
            Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
            float center = y + (metrics.ascent + metrics.descent) / 2f;
            int save = canvas.save();
            canvas.translate(x, center - size / 2f);
            geometry.place(drawable, size / 2f, size / 2f, size);
            drawable.setTint(paint.getColor());
            drawable.setAlpha(paint.getAlpha());
            drawable.draw(canvas);
            canvas.restoreToCount(save);
        }
    }
}
