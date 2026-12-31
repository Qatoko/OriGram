package org.telegram.ui.Components;

import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import org.telegram.utils.recorder.audio.OriGramVoicePresets;
import java.util.ArrayList;
import android.widget.TextView;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.utils.recorder.audio.OriGramVoiceEffects;

import java.util.Locale;

/** The same effect renderer is used for auditioning and for the final Telegram file. */
public final class OriGramVoiceEffectSheet extends BottomSheet {
    public interface Selection { void apply(int effect, int speed); }
    private final String source;
    private final long startMs, endMs, selectedDurationMs;
    private final Theme.ResourcesProvider provider;
    private final ArrayList<OriGramVoicePresets.Preset> presets = OriGramVoicePresets.all();
    private final TextView[] chips = new TextView[presets.size()];
    private OriGramCapsuleSlider speedSlider;
    private final TextView duration;
    private final OriGramActionButton listen, apply;
    private int effect, speed, generation;
    private boolean closed, loading;
    private ExoPlayer player;
    private OriGramVoiceEffects.Result audition;

    private static int px(float v) { return AndroidUtilities.dp(v); }
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }

    public OriGramVoiceEffectSheet(Context context, Theme.ResourcesProvider provider,
                                   String source, long startMs, long endMs, long selectedDurationMs,
                                   int effect, int speed, Selection selection) {
        super(context, false, provider);
        this.provider = provider;
        this.source = source;
        this.startMs = startMs;
        this.endMs = endMs;
        this.selectedDurationMs = selectedDurationMs;
        this.effect = OriGramVoicePresets.get(effect).id;
        this.speed = speed;
        setOriGramDragHandle(true);
        setOriGramCompactHandlePadding(true);
        setOriGramPredictiveBackRequested(true);
        fixNavigationBar();
        setBackgroundColor(OriGramSettingsCapsules.controlSurfaceColor(provider));

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(px(12), px(8), px(12), px(12));
        TextView title = label(context, text("voice_effect_title"), 18);
        title.setTypeface(AndroidUtilities.bold());
        content.addView(title, new LinearLayout.LayoutParams(-1, px(42)));

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(grid, new ScrollView.LayoutParams(-1, -2));
        for (int row = 0; row < (presets.size() + 2) / 3; row++) {
            LinearLayout strip = new LinearLayout(context);
            for (int column = 0; column < 3; column++) {
                final int index = row * 3 + column;
                if (index >= presets.size()) {
                    strip.addView(new View(context), new LinearLayout.LayoutParams(0, px(48), 1f));
                    continue;
                }
                final OriGramVoicePresets.Preset preset = presets.get(index);
                TextView chip = chips[index] = label(context, preset.title(), 15);
                chip.setMaxLines(2);
                chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chip.setFocusable(true);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(48), 1f);
                if (column > 0) lp.leftMargin = px(5);
                strip.addView(chip, lp);
                chip.setOnClickListener(v -> {
                    if (this.effect == preset.id) return;
                    stopAudition();
                    this.effect = preset.id;
                    this.speed = preset.speed;
                    speedSlider.setState(0, OriGramVoiceEffects.SPEED_COUNT - 1, this.speed);
                    refresh();
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = px(5);
            grid.addView(strip, lp);
        }
        content.addView(scroll, new LinearLayout.LayoutParams(-1, Math.min(px(53 * ((presets.size() + 2) / 3)), Math.max(px(106), Math.min(px(212), AndroidUtilities.displaySize.y / 3)))));
        setOriGramNavigationScroll(scroll);

        OriGramCapsuleSlider slider = speedSlider = new OriGramCapsuleSlider(context, provider, text("voice_effect_speed"),
                OriGramVoiceEffects::speedLabel, v -> {
                    if (this.speed == v) return;
                    stopAudition();
                    this.speed = v;
                    refresh();
                }, true, true);
        slider.setState(0, OriGramVoiceEffects.SPEED_COUNT - 1, speed);
        content.addView(slider, new LinearLayout.LayoutParams(-1, -2));

        duration = label(context, "", 13);
        duration.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
        content.addView(duration, new LinearLayout.LayoutParams(-1, px(36)));

        LinearLayout actions = new LinearLayout(context);
        listen = new OriGramActionButton(context, provider, OriGramActionButton.Kind.ACTION, text("voice_effect_listen"));
        apply = new OriGramActionButton(context, provider, OriGramActionButton.Kind.ACTION, text("voice_effect_apply"));
        actions.addView(listen, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        applyParams.leftMargin = px(5);
        actions.addView(apply, applyParams);
        content.addView(actions);
        listen.setOnClickListener(v -> {
            if (loading || player != null) {
                stopAudition();
                refresh();
            } else {
                startAudition();
            }
        });
        apply.setOnClickListener(v -> {
            selection.apply(this.effect, this.speed);
            dismiss();
        });
        refresh();
        setCustomView(content);
        setOnDismissListener((Runnable) this::closeAudition);
    }

    private TextView label(Context context, String value, int sp) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        return view;
    }

    private void refresh() {
        int base = OriGramSettingsCapsules.sectionSurfaceColor(provider);
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, provider);
        int normal = Theme.getColor(Theme.key_dialogTextBlack, provider);
        int selected = androidx.core.graphics.ColorUtils.blendARGB(base, accent, .18f);
        for (int i = 0; i < chips.length; i++) {
            boolean checked = presets.get(i).id == effect;
            chips[i].setBackground(Theme.createRoundRectDrawable(px(16), checked ? selected : base));
            chips[i].setTextColor(checked ? accent : normal);
            chips[i].setSelected(checked);
        }
        long ms = audition != null ? audition.durationMs : Math.round(selectedDurationMs / OriGramVoiceEffects.speed(speed));
        long seconds = Math.max(0, Math.round(ms / 1000.0));
        duration.setText(text("voice_effect_duration", String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)));
        listen.setText(text(loading ? "voice_effect_processing" : player != null ? "voice_effect_stop" : "voice_effect_listen"));
    }

    private void startAudition() {
        loading = true;
        final int request = ++generation;
        refresh();
        OriGramVoiceEffects.renderAsync(source, startMs, endMs, effect, speed, result -> {
            if (closed || generation != request) {
                if (result != null) result.discard();
                return;
            }
            loading = false;
            if (result == null) {
                refresh();
                duration.setText(text("voice_effect_error"));
                return;
            }
            audition = result;
            try {
                player = new ExoPlayer.Builder(getContext()).build();
                player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true);
                player.addListener(new Player.Listener() {
                    @Override public void onPlaybackStateChanged(int state) {
                        if (state == Player.STATE_ENDED) { stopAudition(); refresh(); }
                    }
                    @Override public void onPlayerError(PlaybackException error) {
                        stopAudition(); refresh(); duration.setText(text("voice_effect_error"));
                    }
                });
                player.setMediaItem(MediaItem.fromUri(Uri.fromFile(result.file)));
                player.prepare();
                player.play();
                refresh();
            } catch (Throwable error) {
                org.telegram.messenger.FileLog.e(error);
                stopAudition();
                refresh();
                duration.setText(text("voice_effect_error"));
            }
        });
    }

    private void stopAudition() {
        generation++;
        loading = false;
        ExoPlayer previous = player;
        player = null;
        if (previous != null) previous.release();
        if (audition != null) { audition.discard(); audition = null; }
    }

    private void closeAudition() {
        closed = true;
        stopAudition();
    }

    @Override public void dismiss() {
        closeAudition();
        super.dismiss();
    }
}
