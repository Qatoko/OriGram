package org.telegram.ui;

import android.animation.LayoutTransition;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProviderThemed;
import org.telegram.ui.Components.chat.layouts.ChatActivityActionsButtonsLayout;
import org.telegram.utils.glass.source.GlassSourceColor;

/** One selection preview for all conversations. Scenarios are local, not preferences. */
final class OriGramSelectionEditor extends OriGramPreviewLayout.SinglePage {
    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }
    static String title() { return tr("Выделение сообщений", "Message selection"); }

    private enum Scenario {
        INCOMING(1, false, false, true, true, true, true, true),
        OWN_MEDIA(1, true, true, true, true, true, true, true),
        ALBUM(3, true, false, true, true, true, true, true),
        MULTIPLE(3, false, false, true, true, true, false, true),
        CHANNEL(1, true, false, true, true, false, false, true),
        PROTECTED(1, false, false, false, true, false, false, false);

        final int count;
        final boolean save, edit, copy, forward, delete, reply, forwardEnabled;
        Scenario(int count, boolean save, boolean edit, boolean copy, boolean forward,
                 boolean delete, boolean reply, boolean forwardEnabled) {
            this.count = count;
            this.save = save;
            this.edit = edit;
            this.copy = copy;
            this.forward = forward;
            this.delete = delete;
            this.reply = reply;
            this.forwardEnabled = forwardEnabled;
        }
    }

    private final Sample sample;
    private int selected = Scenario.OWN_MEDIA.ordinal();

    OriGramSelectionEditor(Context context, Theme.ResourcesProvider provider, Runnable close,
                           SimpleActionBarMenuOverlay overlay) {
        super(context, provider, title(), close, false);
        sample = new Sample(context, provider);
        setSample(sample);
        String[] names = {
                tr("Входящее сообщение", "Incoming message"),
                tr("Своё медиа с подписью", "Own media with caption"),
                tr("Фотоальбом", "Photo album"),
                tr("Несколько сообщений", "Multiple messages"),
                tr("Пост канала с медиа", "Channel media post"),
                tr("Защищённый пост", "Protected post")
        };
        OriGramDropdown scenario = new OriGramDropdown(context, provider, tr("Ситуация", "Scenario"),
                names, i -> selected == i, i -> {
                    if (i < 0 || i >= Scenario.values().length) return;
                    selected = i;
                    sample.show(Scenario.values()[i], true);
                }, false, null);
        scenario.setLabelIcon(R.drawable.msg_actions);
        scenario.setStandaloneOverlay(overlay);
        LinearLayout controls = new LinearLayout(context);
        controls.setOrientation(VERTICAL);
        controls.setPadding(dp(12), 0, dp(12), 0);
        controls.addView(scenario, new LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(controls, provider, null, scenario);
        setControls(controls);
        sample.show(Scenario.values()[selected], false);
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider) {
        Sample sample = new Sample(context, provider);
        sample.show(Scenario.OWN_MEDIA, false);
        return sample;
    }

    private static final class Sample extends LinearLayout {
        private final Theme.ResourcesProvider provider;
        private final TextView count;
        private final LinearLayout actions;
        private final ImageView[] icons;
        private final ChatActivityActionsButtonsLayout bottom;

        Sample(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setOrientation(VERTICAL);
            setPadding(dp(4), dp(6), dp(4), dp(2));
            setClipChildren(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

            LinearLayout header = new LinearLayout(context);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setOrientation(HORIZONTAL);
            addView(header, new LayoutParams(-1, dp(48)));
            ImageView close = icon(R.drawable.origram_menu_close, LocaleController.getString(R.string.Close));
            capsule(close);
            header.addView(close, new LayoutParams(dp(40), dp(40)));
            count = new TextView(context);
            count.setTextSize(15);
            count.setTypeface(AndroidUtilities.bold());
            count.setGravity(Gravity.CENTER);
            count.setSingleLine(true);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                count.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            count.setTextColor(color(Theme.key_actionBarActionModeDefaultIcon));
            capsule(count);
            LayoutParams countParams = new LayoutParams(0, dp(40), 1f);
            countParams.leftMargin = countParams.rightMargin = dp(4);
            header.addView(count, countParams);

            actions = new LinearLayout(context);
            actions.setOrientation(HORIZONTAL);
            actions.setGravity(Gravity.CENTER);
            capsule(actions);
            header.addView(actions, new LayoutParams(-2, dp(40)));
            int[] resources = {R.drawable.msg_download, R.drawable.msg_edit, R.drawable.msg_copy,
                    R.drawable.msg_forward, R.drawable.msg_delete};
            int[] descriptions = {R.string.SaveToGallery, R.string.Edit, R.string.Copy, R.string.Forward, R.string.Delete};
            icons = new ImageView[resources.length];
            for (int i = 0; i < icons.length; i++) {
                icons[i] = icon(resources[i], LocaleController.getString(descriptions[i]));
                actions.addView(icons[i], new LayoutParams(dp(34), -1));
            }
            LayoutTransition motion = new LayoutTransition();
            motion.setDuration(300);
            for (int type : new int[]{LayoutTransition.APPEARING, LayoutTransition.DISAPPEARING,
                    LayoutTransition.CHANGE_APPEARING, LayoutTransition.CHANGE_DISAPPEARING}) {
                motion.setInterpolator(type, CubicBezierInterpolator.EASE_OUT_QUINT);
            }
            header.setLayoutTransition(motion);
            actions.setLayoutTransition(motionForActions());
            header.setClipChildren(false);

            GlassSourceColor surface = new GlassSourceColor();
            surface.setColor(color(Theme.key_windowBackgroundWhite));
            BlurredBackgroundDrawableViewFactory factory = new BlurredBackgroundDrawableViewFactory(surface);
            bottom = new ChatActivityActionsButtonsLayout(context, provider,
                    new BlurredBackgroundColorProviderThemed(provider, Theme.key_chat_messagePanelBackground), factory);
            bottom.setTotalVisibilityFactor(1f);
            bottom.showForwardButton(true, false);
            addView(bottom, new LayoutParams(-1, dp(56)));
        }

        private LayoutTransition motionForActions() {
            LayoutTransition transition = new LayoutTransition();
            transition.setDuration(300);
            for (int type : new int[]{LayoutTransition.APPEARING, LayoutTransition.DISAPPEARING,
                    LayoutTransition.CHANGE_APPEARING, LayoutTransition.CHANGE_DISAPPEARING}) {
                transition.setInterpolator(type, CubicBezierInterpolator.EASE_OUT_QUINT);
            }
            return transition;
        }

        private int color(int key) { return Theme.getColor(key, provider); }

        private ImageView icon(int resource, CharSequence label) {
            ImageView view = new ImageView(getContext());
            view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            view.setImageResource(resource);
            view.setColorFilter(color(Theme.key_actionBarActionModeDefaultIcon));
            view.setPadding(dp(6), dp(6), dp(6), dp(6));
            view.setContentDescription(label);
            return view;
        }

        private void capsule(View view) {
            OriGramPreviewEditor.styleHeaderCapsule(view, provider);
        }

        void show(Scenario scenario, boolean animate) {
            count.setText(tr("Выбрано ", "Selected ") + scenario.count);
            boolean[] shown = {scenario.save, scenario.edit, scenario.copy, scenario.forward, scenario.delete};
            for (int i = 0; i < icons.length; i++) {
                icons[i].setVisibility(shown[i] ? VISIBLE : GONE);
                icons[i].setAlpha(i == 3 && !scenario.forwardEnabled ? .5f : 1f);
            }
            bottom.showReplyButton(scenario.reply, animate);
            bottom.showForwardButton(scenario.forward, animate);
            bottom.setForwardButtonEnabled(scenario.forwardEnabled, animate);
        }
    }
}
