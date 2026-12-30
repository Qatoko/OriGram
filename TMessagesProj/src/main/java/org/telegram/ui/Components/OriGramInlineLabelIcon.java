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

    public static void setImage(ImageView view, int resource) {
        int resolved = resolveSettingsIcon(resource);
        Drawable drawable = resolved == 0 ? null : view.getContext().getDrawable(resolved);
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
        Drawable icon = resolved == 0 ? null : view.getContext().getDrawable(resolved);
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
