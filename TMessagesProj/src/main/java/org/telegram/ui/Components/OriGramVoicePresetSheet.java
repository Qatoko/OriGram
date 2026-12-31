package org.telegram.ui.Components;

import android.content.Context;
import android.text.InputFilter;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.utils.recorder.audio.OriGramVoiceEffects;
import org.telegram.utils.recorder.audio.OriGramVoicePresets;
import org.telegram.utils.recorder.audio.OriGramVoicePresets.Preset;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** The shared editor for built-in and custom presets. Changes commit only on Save. */
public final class OriGramVoicePresetSheet extends BottomSheet {
    private final Theme.ResourcesProvider provider;
    private final LinearLayout content;
    private final ScrollView scroll;

    private static int px(float v) { return AndroidUtilities.dp(v); }
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }

    public OriGramVoicePresetSheet(Context context, Theme.ResourcesProvider provider) {
        super(context, true, provider);
        this.provider = provider;
        setOriGramDragHandle(true);
        setOriGramCompactHandlePadding(true);
        setOriGramPredictiveBackRequested(true);
        fixNavigationBar();
        setBackgroundColor(OriGramSettingsCapsules.controlSurfaceColor(provider));
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(px(12), px(8), px(12), px(12));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        setCustomView(scroll);
        setOriGramNavigationScroll(scroll);
        showList();
    }

    private void heading(String title) {
        TextView view = new TextView(getContext());
        view.setText(title);
        view.setTextSize(18);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(AndroidUtilities.bold());
        view.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        content.addView(view, new LinearLayout.LayoutParams(-1, px(42)));
    }

    private OriGramActionButton action(String label, OriGramActionButton.Kind kind, Runnable click) {
        OriGramActionButton button = new OriGramActionButton(getContext(), provider, kind, label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(4);
        content.addView(button, lp);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    private void showList() {
        content.removeAllViews();
        heading(text("voice_effect_manage"));
        for (Preset preset : OriGramVoicePresets.all()) {
            if (preset.id == OriGramVoiceEffects.ORIGINAL) continue; // neutral reference stays untouched
            action(preset.title(), OriGramActionButton.Kind.PAGE, () -> showEditor(preset));
        }
        action(text("voice_effect_create"), OriGramActionButton.Kind.ACTION,
                () -> showEditor(OriGramVoicePresets.defaults(-1))).setAccentLabel(true);
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private void slider(String key, int min, int max, int value, IntFunction<CharSequence> formatter, IntConsumer change) {
        OriGramCapsuleSlider slider = new OriGramCapsuleSlider(getContext(), provider, text(key),
                formatter, change, true, true);
        slider.setState(min, max, value);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(4);
        content.addView(slider, lp);
    }

    private void showEditor(Preset preset) {
        content.removeAllViews();
        heading(preset.id < 0 ? text("voice_effect_create") : preset.title());
        final EditText name = new EditText(getContext());
        if (!preset.builtin()) {
            name.setSingleLine(true);
            name.setText(preset.customName);
            name.setHint(text("voice_effect_name"));
            name.setFilters(new InputFilter[] { new InputFilter.LengthFilter(32) });
            name.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
            name.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
            name.setTextSize(16);
            name.setGravity(Gravity.CENTER);
            name.setPadding(px(12), 0, px(12), 0);
            name.setBackground(Theme.createRoundRectDrawable(px(16), OriGramSettingsCapsules.sectionSurfaceColor(provider)));
            content.addView(name, new LinearLayout.LayoutParams(-1, px(48)));
        }
        final int[] values = {preset.pitch, preset.speed, preset.modulation, preset.frequency, preset.echo, preset.delay};
        slider("voice_effect_pitch", 50, 180, values[0], v -> v + "%", v -> values[0] = v);
        slider("voice_effect_speed", 0, OriGramVoiceEffects.SPEED_COUNT - 1, values[1],
                OriGramVoiceEffects::speedLabel, v -> values[1] = v);
        slider("voice_effect_modulation", 0, 100, values[2], v -> v + "%", v -> values[2] = v);
        slider("voice_effect_frequency", 10, 100, values[3], v -> text("voice_effect_hz").replace("%s", Integer.toString(v)), v -> values[3] = v);
        slider("voice_effect_echo", 0, 80, values[4], v -> v + "%", v -> values[4] = v);
        slider("voice_effect_delay", 50, 600, values[5], v -> text("voice_effect_ms").replace("%s", Integer.toString(v)), v -> values[5] = v);
        action(text("voice_effect_save"), OriGramActionButton.Kind.ACTION, () -> {
            String title = preset.builtin() ? "" : name.getText().toString().trim();
            if (!preset.builtin() && title.isEmpty()) {
                name.setError(text("voice_effect_name"));
                return;
            }
            OriGramVoicePresets.save(new Preset(preset.id, title, values[0], values[1], values[2],
                    values[3], values[4], values[5]));
            AndroidUtilities.hideKeyboard(name);
            showList();
        }).setAccentLabel(true);
        if (preset.id > 0) {
            action(text(preset.builtin() ? "voice_effect_reset" : "voice_effect_delete"),
                    preset.builtin() ? OriGramActionButton.Kind.ACTION : OriGramActionButton.Kind.DESTRUCTIVE, () -> {
                        if (preset.builtin()) {
                            // Reset the draft only; Save still controls commitment.
                            showEditor(OriGramVoicePresets.defaults(preset.id));
                        } else {
                            new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext(), provider)
                                    .setTitle(text("voice_effect_delete"))
                                    .setMessage(preset.title())
                                    .setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null)
                                    .setPositiveButton(text("voice_effect_delete"), (dialog, which) -> {
                                        OriGramVoicePresets.resetOrDelete(preset.id);
                                        AndroidUtilities.hideKeyboard(name);
                                        showList();
                                    }).show();
                        }
                    });
        }
        action(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel),
                OriGramActionButton.Kind.ACTION, () -> {
                    AndroidUtilities.hideKeyboard(name);
                    showList();
                });
        content.setFocusableInTouchMode(true);
        content.requestFocus();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }
}
