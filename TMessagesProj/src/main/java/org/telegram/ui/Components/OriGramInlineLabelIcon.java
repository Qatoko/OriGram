package org.telegram.ui.Components;

import android.graphics.Canvas;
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

    /** Settings captions use outline artwork, never filled data counters or hardcoded pack assets.
     * Keep this scoped to settings labels so existing Telegram media and badges are unaffected. */
    public static int resolveSettingsIcon(int resource) {
        if (resource == R.drawable.msg_filled_storageusage) return R.drawable.ori_settings_storage;
        if (resource == R.drawable.msg_filled_datausage) return R.drawable.ori_settings_data_usage;
        if (resource == R.drawable.msg_filled_sdcard) return R.drawable.ori_settings_sdcard;
        if (resource == R.drawable.msg_filled_data_files) return R.drawable.ori_settings_file;
        if (resource == R.drawable.msg_filled_data_music) return R.drawable.ori_settings_music;
        if (resource == R.drawable.msg_filled_data_videos) return R.drawable.ori_logic_video;
        if (resource == R.drawable.settings_sounds) return R.drawable.ori_logic_volume;
        if (resource == R.drawable.filled_access_location) return R.drawable.msg_location;
        if (resource == R.drawable.input_mic) return R.drawable.speech_row_mic;
        if (resource == R.drawable.origram_pack_native_menu_smile_add) return R.drawable.menu_smile_add;
        if (resource == R.drawable.origram_pack_native_msg_notifications) return R.drawable.msg_notifications;
        if (resource == R.drawable.origram_pack_native_msg_block) return R.drawable.msg_block;
        if (resource == R.drawable.origram_pack_native_ic_action_play) return R.drawable.ori_logic_play;
        if (resource == R.drawable.origram_pack_native_ic_action_pause) return R.drawable.ori_logic_pause;
        if (resource == R.drawable.settings_devices) return R.drawable.ori_settings_outline_devices;
        if (resource == R.drawable.settings_folders) return R.drawable.ori_settings_outline_folders;
        if (resource == R.drawable.settings_gift) return R.drawable.ori_settings_outline_gift;
        if (resource == R.drawable.settings_language) return R.drawable.ori_settings_outline_language;
        if (resource == R.drawable.settings_premium) return R.drawable.ori_settings_outline_star;
        if (resource == R.drawable.settings_stars) return R.drawable.ori_settings_outline_star;
        if (resource == R.drawable.settings_ask) return R.drawable.ori_settings_outline_help;
        if (resource == R.drawable.menu_premium_tools) return R.drawable.ori_settings_outline_tools;
        if (resource == R.drawable.ori_native_settings_logic) return R.drawable.ori_settings_outline_logic;
        if (resource == R.drawable.ori_native_settings_playlist) return R.drawable.ori_settings_outline_playlist;
        if (resource == R.drawable.ori_native_settings_fun) return R.drawable.ori_settings_outline_fun;
        if (resource == R.drawable.ori_trial_garland) return R.drawable.ori_settings_outline_garland;
        if (resource == R.drawable.ori_native_storm) return R.drawable.ori_settings_outline_storm;
        if (resource == R.drawable.ori_native_frost) return R.drawable.ori_settings_outline_frost;
        if (resource == R.drawable.settings_privacy) return R.drawable.ori_settings_outline_privacy;
        if (resource == R.drawable.settings_policy) return R.drawable.ori_settings_outline_privacy;
        if (resource == R.drawable.settings_data) return R.drawable.ori_settings_data_usage;
        if (resource == R.drawable.settings_faq) return R.drawable.ori_settings_outline_faq;
        if (resource == R.drawable.settings_features) return R.drawable.ori_settings_outline_features;
        if (resource == R.drawable.filled_fab_compose_32) return R.drawable.ori_settings_outline_compose;
        if (resource == R.drawable.ori_native_weather_haptics) return R.drawable.ori_settings_outline_haptics;
        if (resource == R.drawable.ori_native_weather_targets) return R.drawable.ori_settings_outline_targets;
        if (resource == R.drawable.ori_native_duck) return R.drawable.ori_settings_outline_duck;
        if (resource == R.drawable.ori_native_flame) return R.drawable.ori_settings_outline_flame;
        if (resource == R.drawable.ori_native_settings_record) return R.drawable.ori_settings_outline_record;
        if (resource == R.drawable.msg2_folder) return R.drawable.ori_settings_outline_folders;
        if (resource == R.drawable.msg2_notifications) return R.drawable.msg_notifications;
        if (resource == R.drawable.msg2_secret) return R.drawable.ori_settings_outline_privacy;
        if (resource == R.drawable.msg2_data) return R.drawable.ori_settings_data_usage;
        if (resource == R.drawable.msg2_devices) return R.drawable.ori_settings_outline_devices;
        if (resource == R.drawable.msg2_language) return R.drawable.ori_settings_outline_language;
        if (resource == R.drawable.msg2_permissions) return R.drawable.msg_permissions;
        if (resource == R.drawable.msg2_speech) return R.drawable.speech_row_mic;
        if (resource == R.drawable.msg2_discussion) return R.drawable.msg_discussion;
        if (resource == R.drawable.msg2_sticker) return R.drawable.msg_sticker;
        if (resource == R.drawable.msg2_animations) return R.drawable.ori_settings_outline_animation;
        if (resource == R.drawable.filled_limit_boost) return R.drawable.ori_settings_outline_boost;
        if (resource == R.drawable.smiles_tab_smiles) return R.drawable.msg_emoji_smiles;
        return resource;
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
        private final int size = AndroidUtilities.dp(OriGramSettingsCapsules.LABEL_ICON_DP);
        private final int gap = AndroidUtilities.dp(OriGramSettingsCapsules.LABEL_ICON_GAP_DP);
        IconSpan(Drawable drawable, int resource) {
            this.drawable = drawable;
            this.resource = resource;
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
            drawable.setBounds(0, 0, size, size);
            drawable.setTint(paint.getColor());
            drawable.setAlpha(paint.getAlpha());
            drawable.draw(canvas);
            canvas.restoreToCount(save);
        }
    }
}
