package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramCapsuleSlider;
import org.telegram.ui.Components.OriGramFloodEngine;
import org.telegram.ui.Components.OriGramFrostEngine;
import org.telegram.ui.Components.OriGramLeafEngine;
import org.telegram.ui.Components.OriGramFogEngine;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.OriGramSnowEngine;
import org.telegram.ui.Components.OriGramStormEngine;
import org.telegram.ui.Components.OriGramWeatherAudio;
import org.telegram.ui.Components.RecyclerListView;

/** Weather shortcuts in Fun; each effect has its own ordinary modal sheet. */
public class OriGramSnowSettingsActivity extends BaseFragment {
    private RecyclerListView listView;
    private static final String[] SNOW_LABELS = {"snow_fall", "snow_caps", "snow_posts", "snow_messages", "snow_fall_over_messages", "snow_shake_caps", "weather_over_media", "snow_regrow_caps"};
    private static final String[] FLOOD_LABELS = {"flood_rain_enabled", "flood_accumulate", "flood_glass_drops", "flood_rubber_duck", "flood_refraction", "weather_over_media"};
    private static final int[] FLOOD_OPTIONS = {0, 4, 6, 7, 3, 5};
    private static final String[] LEVELS = {"snow_low", "snow_medium", "snow_high"};
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }

    @Override protected boolean useSimpleActionBar() { return true; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Nullable @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(text("fun"));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        FrameLayout root = new FrameLayout(context);
        // Own-background fragments must supply an opaque surface even before
        // their list has laid out, including during navigation transitions.
        org.telegram.ui.ActionBar.ThemeBind.backgroundColor(root, Theme.key_windowBackgroundGray, getResourceProvider());
        fragmentView = root;
        listView = new RecyclerListView(context);
        org.telegram.ui.ActionBar.ThemeBind.backgroundColor(listView, Theme.key_windowBackgroundGray, getResourceProvider());
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(new RecyclerListView.SelectionAdapter() {
            @Override public int getItemCount() { return 1; }
            @Override public boolean isEnabled(RecyclerView.ViewHolder holder) { return false; }
            @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                LinearLayout group = new LinearLayout(context);
                group.setOrientation(LinearLayout.VERTICAL);
                group.setPadding(dp(12), dp(12), dp(12), dp(6));
                group.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                TextView heading = centered(context, text("weather_effects"), 14, false, Theme.key_windowBackgroundWhiteGrayText4);
                group.addView(heading, new LinearLayout.LayoutParams(-1, dp(36)));
                LinearLayout row = new LinearLayout(context) {
                    @Override protected void dispatchDraw(Canvas canvas) {
                        super.dispatchDraw(canvas);
                        OriGramSnowEngine.drawSurfaceCap(canvas, this, 0, 0, getWidth(), getHeight(), dp(24), 1f);
                    }
                };
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                row.setBackground(Theme.createRoundRectDrawable(dp(24), getThemedColor(Theme.key_windowBackgroundWhite)));
                row.setPadding(dp(4), dp(4), dp(4), dp(4));
                row.setClipChildren(false);
                row.setClipToPadding(false);
                group.setClipChildren(false);
                group.setClipToPadding(false);
                group.addView(row, new LinearLayout.LayoutParams(-1, dp(82)));
                LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, -1, 1f);
                left.rightMargin = dp(3);
                row.addView(weatherButton(context, 0), left);
                LinearLayout.LayoutParams middle = new LinearLayout.LayoutParams(0, -1, 1f);
                middle.leftMargin = dp(3);
                middle.rightMargin = dp(3);
                row.addView(weatherButton(context, 1), middle);
                LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -1, 1f);
                right.leftMargin = dp(3);
                row.addView(weatherButton(context, 2), right);
                LinearLayout second = new LinearLayout(context);
                second.setOrientation(LinearLayout.HORIZONTAL);
                second.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                second.setBackground(Theme.createRoundRectDrawable(dp(24), getThemedColor(Theme.key_windowBackgroundWhite)));
                second.setPadding(dp(4), dp(4), dp(4), dp(4));
                LinearLayout.LayoutParams secondParams = new LinearLayout.LayoutParams(-1, dp(82));
                secondParams.topMargin = dp(6);
                group.addView(second, secondParams);
                LinearLayout.LayoutParams frost = new LinearLayout.LayoutParams(0, -1, 1f);
                frost.rightMargin = dp(3);
                second.addView(weatherButton(context, 3), frost);
                LinearLayout.LayoutParams leaves = new LinearLayout.LayoutParams(0, -1, 1f);
                leaves.leftMargin = dp(3);
                leaves.rightMargin = dp(3);
                second.addView(weatherButton(context, 4), leaves);
                LinearLayout.LayoutParams fog = new LinearLayout.LayoutParams(0, -1, 1f);
                fog.leftMargin = dp(3);
                second.addView(weatherButton(context, 5), fog);
                return new RecyclerListView.Holder(group);
            }
            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {}
        });
        root.addView(listView, LayoutHelper.createFrame(-1, -1));
        return root;
    }

    private TextView centered(Context context, String label, int size, boolean bold, int colorKey) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(getThemedColor(colorKey));
        if (bold) view.setTypeface(AndroidUtilities.bold());
        return view;
    }

    private View weatherButton(Context context, int kind) {
        final boolean rain = kind == 1;
        final boolean storm = kind == 2;
        final boolean frost = kind == 3;
        final boolean leaves = kind == 4;
        final boolean fog = kind == 5;
        final String label = text(fog ? "weather_fog" : leaves ? "weather_leaves" : frost ? "weather_frost" : storm ? "weather_storm" : rain ? "weather_rain" : "weather_snow");
        LinearLayout button = new LinearLayout(context);
        button.setOrientation(LinearLayout.VERTICAL);
        button.setGravity(Gravity.CENTER);
        int surface = getThemedColor(Theme.key_windowBackgroundWhite);
        int ink = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
        int color = androidx.core.graphics.ColorUtils.blendARGB(surface, ink, .025f);
        android.graphics.drawable.GradientDrawable fill = new android.graphics.drawable.GradientDrawable();
        fill.setColor(color);
        fill.setCornerRadius(dp(19));
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setColor(0xffffffff);
        mask.setCornerRadius(dp(19));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Theme.multAlpha(ink, .14f)), fill, mask));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(label);
        View icon = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            @Override protected void onDraw(Canvas canvas) {
                int save = canvas.save();
                canvas.scale(getWidth() / 24f, getHeight() / 24f);
                paint.setColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.7f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                path.rewind();
                if (fog) {
                    canvas.drawLine(4, 6, 18, 6, paint);
                    canvas.drawLine(7, 10, 22, 10, paint);
                    canvas.drawLine(2, 14, 17, 14, paint);
                    canvas.drawLine(6, 18, 21, 18, paint);
                } else if (leaves) {
                    path.moveTo(4, 20); path.cubicTo(5, 6, 12, 3, 21, 3);
                    path.cubicTo(21, 14, 15, 21, 7, 17); path.moveTo(3, 22); path.lineTo(15, 10);
                    canvas.drawPath(path, paint);
                } else if (frost) {
                    path.moveTo(12, 2); path.lineTo(22, 8); path.lineTo(22, 16); path.lineTo(12, 22); path.lineTo(2, 16); path.lineTo(2, 8); path.close();
                    path.moveTo(12, 2); path.lineTo(10, 10); path.lineTo(15, 14); path.lineTo(12, 22);
                    path.moveTo(10, 10); path.lineTo(2, 8); path.moveTo(15, 14); path.lineTo(22, 8);
                    canvas.drawPath(path, paint);
                } else if (storm) {
                    path.moveTo(5, 15); path.cubicTo(0, 15, 1, 7, 6, 8);
                    path.cubicTo(7, 1, 17, 1, 18, 8);
                    path.cubicTo(24, 7, 25, 15, 19, 15);
                    canvas.drawPath(path, paint);
                    path.rewind();
                    path.moveTo(13, 12); path.lineTo(9, 18);
                    path.lineTo(14, 18); path.lineTo(11, 23);
                    canvas.drawPath(path, paint);
                } else if (rain) {
                    path.moveTo(5, 15); path.cubicTo(0, 15, 1, 7, 6, 8);
                    path.cubicTo(7, 1, 17, 1, 18, 8);
                    path.cubicTo(24, 7, 25, 15, 19, 15);
                    canvas.drawPath(path, paint);
                    canvas.drawLine(8, 17, 7, 20, paint);
                    canvas.drawLine(13, 17, 12, 21, paint);
                    canvas.drawLine(18, 17, 17, 20, paint);
                } else {
                    for (int i = 0; i < 6; i++) {
                        canvas.save();
                        canvas.rotate(i * 60, 12, 12);
                        canvas.drawLine(12, 12, 12, 2, paint);
                        canvas.drawLine(12, 6, 9, 3, paint);
                        canvas.drawLine(12, 6, 15, 3, paint);
                        canvas.restore();
                    }
                }
                canvas.restoreToCount(save);
            }
        };
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        button.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView name = centered(context, label, 15, true, Theme.key_windowBackgroundWhiteBlackText);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5);
        button.addView(name, lp);
        button.setOnClickListener(v -> { if (fog) showFogSheet(); else if (leaves) showLeafSheet(); else if (frost) showFrostSheet(); else if (storm) showStormSheet(); else showWeatherSheet(rain); });
        return button;
    }

    private void addMessageLayerToggle(Context context, LinearLayout panel, int effect) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text("snow_fall_over_messages"));
        button.setChecked(OriGramSnowEngine.overMessages(effect));
        button.setOnClickListener(v -> {
            boolean checked = !OriGramSnowEngine.overMessages(effect);
            OriGramSnowEngine.setOverMessages(effect, checked);
            button.setChecked(checked);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        panel.addView(button, lp);
    }

    private void addWeatherAudioToggle(Context context, LinearLayout panel, String key) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(key));
        button.setChecked(OriGramWeatherAudio.getOption(key));
        button.setOnClickListener(v -> {
            boolean checked = !OriGramWeatherAudio.getOption(key);
            OriGramWeatherAudio.setOption(key, checked);
            button.setChecked(checked);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        panel.addView(button, lp);
    }

    private void addWeatherVolume(Context context, LinearLayout panel) {
        OriGramCapsuleSlider volume = new OriGramCapsuleSlider(context, getResourceProvider(), text("weather_audio_volume"),
                v -> (v * 5) + "%", v -> OriGramWeatherAudio.setVolume(v * 5), true, true);
        volume.setState(0, 20, OriGramWeatherAudio.getVolume() / 5);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        panel.addView(volume, lp);
    }

    private void showFogSheet() {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(16));
        panel.addView(centered(context, text("weather_fog"), 20, true, Theme.key_dialogTextBlack),
                new LinearLayout.LayoutParams(-1, dp(44)));
        addFogToggle(context, panel, "weather_fog", 0);
        String[] labels = {"fog_density", "fog_speed", "fog_restore", "weather_wipe_area"};
        for (int i = 0; i < labels.length; i++) {
            final int kind = i;
            OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(labels[i]),
                    v -> (v * 5) + "%", v -> OriGramFogEngine.setValue(kind, v * 5), true, true);
            slider.setState(0, 20, OriGramFogEngine.getValue(kind) / 5);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(6);
            panel.addView(slider, lp);
        }
        String[] styles = {"fog_neutral", "fog_cold", "fog_warm"};
        OriGramCapsuleSlider style = new OriGramCapsuleSlider(context, getResourceProvider(), text("fog_style"),
                v -> text(styles[v]), OriGramFogEngine::setStyle, true, true);
        style.setState(0, 2, OriGramFogEngine.getStyle());
        LinearLayout.LayoutParams styleParams = new LinearLayout.LayoutParams(-1, -2);
        styleParams.setMargins(0, dp(6), 0, dp(8));
        panel.addView(style, styleParams);
        addFogToggle(context, panel, "fog_touch", 1);
        addFogToggle(context, panel, "fog_scroll", 2);
        addMessageLayerToggle(context, panel, OriGramSnowEngine.FOG);
        addFogToggle(context, panel, "weather_over_media", 3);
        addFogToggle(context, panel, "fog_banks", 4);
        addWeatherAudioToggle(context, panel, "weather_audio_fog");
        addWeatherVolume(context, panel);
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        showDialog(sheet);
    }

    private void addFogToggle(Context context, LinearLayout panel, String label, int option) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(label));
        button.setChecked(OriGramFogEngine.getOption(option));
        button.setOnClickListener(v -> {
            OriGramFogEngine.setOption(option, !OriGramFogEngine.getOption(option));
            button.setChecked(OriGramFogEngine.getOption(option));
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        panel.addView(button, lp);
    }

    private void showLeafSheet() {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(16));
        panel.addView(centered(context, text("weather_leaves"), 20, true, Theme.key_dialogTextBlack),
                new LinearLayout.LayoutParams(-1, dp(44)));
        addLeafToggle(context, panel, "weather_leaves", 0);
        panel.addView(centered(context, text("leaf_types"), 14, false, Theme.key_windowBackgroundWhiteGrayText4),
                new LinearLayout.LayoutParams(-1, dp(36)));
        String[] types = {"leaf_maple", "leaf_oak", "leaf_birch", "leaf_ginkgo", "leaf_sakura", "leaf_willow"};
        for (int i = 0; i < types.length; i += 2) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            panel.addView(row, new LinearLayout.LayoutParams(-1, -2));
            for (int j = i; j < i + 2; j++) {
                final int type = j;
                OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(types[j]));
                button.setChecked(OriGramLeafEngine.hasType(type));
                button.setOnClickListener(v -> {
                    OriGramLeafEngine.toggleType(type);
                    button.setChecked(OriGramLeafEngine.hasType(type));
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.setMargins(dp(2), 0, dp(2), dp(6));
                row.addView(button, lp);
            }
        }
        String[] palettes = {"leaf_autumn", "leaf_spring", "leaf_summer", "leaf_mixed"};
        OriGramCapsuleSlider palette = new OriGramCapsuleSlider(context, getResourceProvider(), text("leaf_palette"),
                v -> text(palettes[v]), OriGramLeafEngine::setPalette, true, true);
        palette.setState(0, 3, OriGramLeafEngine.getPalette());
        panel.addView(palette, new LinearLayout.LayoutParams(-1, -2));
        String[] labels = {"leaf_density", "leaf_size", "leaf_opacity"};
        for (int i = 0; i < labels.length; i++) {
            final int kind = i == 0 ? 0 : i + 1; // Preserve the saved size setting index.
            OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(labels[i]),
                    v -> (v * 5) + "%", v -> OriGramLeafEngine.setValue(kind, v * 5), true, true);
            slider.setState(0, 20, OriGramLeafEngine.getValue(kind) / 5);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(6);
            panel.addView(slider, lp);
        }
        addLeafToggle(context, panel, "leaf_accumulate", 1);
        addLeafToggle(context, panel, "leaf_interact", 2);
        addMessageLayerToggle(context, panel, OriGramSnowEngine.LEAVES);
        addLeafToggle(context, panel, "weather_over_media", 3);
        addLeafToggle(context, panel, "leaf_motion", 4);
        addWeatherAudioToggle(context, panel, "weather_audio_leaves");
        addWeatherVolume(context, panel);
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        showDialog(sheet);
    }

    private void addLeafToggle(Context context, LinearLayout panel, String label, int option) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(label));
        button.setChecked(OriGramLeafEngine.getOption(option));
        button.setOnClickListener(v -> {
            OriGramLeafEngine.setOption(option, !OriGramLeafEngine.getOption(option));
            button.setChecked(OriGramLeafEngine.getOption(option));
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        panel.addView(button, lp);
    }

    private void showFrostSheet() {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(16));
        panel.addView(centered(context, text("weather_frost"), 20, true, Theme.key_dialogTextBlack),
                new LinearLayout.LayoutParams(-1, dp(44)));
        TextView hint = centered(context, text("frost_hint"), 13, false, Theme.key_windowBackgroundWhiteGrayText4);
        hint.setPadding(dp(8), dp(4), dp(8), dp(10));
        panel.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        String[] keys = {"weather_frost", "frost_break", "weather_over_media"};
        for (int i = 0; i < keys.length; i++) {
            final int option = i;
            OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(keys[i]));
            button.setChecked(OriGramFrostEngine.getOption(option));
            button.setOnClickListener(v -> {
                boolean checked = !OriGramFrostEngine.getOption(option);
                OriGramFrostEngine.setOption(option, checked);
                button.setChecked(checked);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            panel.addView(button, lp);
        }
        addMessageLayerToggle(context, panel, OriGramSnowEngine.FROST);
        addWeatherAudioToggle(context, panel, "weather_audio_ice");
        addWeatherVolume(context, panel);
        OriGramCapsuleSlider duration = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_duration"),
                v -> (v * 15) + " s", v -> OriGramFrostEngine.setDuration(v * 15), true, true);
        duration.setState(1, 12, OriGramFrostEngine.getDuration() / 15);
        OriGramCapsuleSlider maximum = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_maximum"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setMaximum(v * 5), true, true);
        maximum.setState(0, 20, OriGramFrostEngine.getMaximum() / 5);
        OriGramCapsuleSlider wipeArea = new OriGramCapsuleSlider(context, getResourceProvider(), text("weather_wipe_area"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setWipeArea(v * 5), true, true);
        wipeArea.setState(0, 20, OriGramFrostEngine.getWipeArea() / 5);
        OriGramCapsuleSlider breakArea = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_break_area"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setBreakArea(v * 5), true, true);
        breakArea.setState(0, 20, OriGramFrostEngine.getBreakArea() / 5);
        for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{duration, maximum, wipeArea, breakArea}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(6);
            panel.addView(slider, lp);
        }
        TextView reset = centered(context, text("frost_reset"), 15, true, Theme.key_windowBackgroundWhiteBlackText);
        reset.setClickable(true);
        reset.setFocusable(true);
        reset.setOnClickListener(v -> OriGramFrostEngine.reset());
        panel.addView(reset, new LinearLayout.LayoutParams(-1, dp(48)));
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        showDialog(sheet);
    }

    private void showStormSheet() {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(16));
        panel.addView(centered(context, text("weather_storm"), 20, true, Theme.key_dialogTextBlack),
                new LinearLayout.LayoutParams(-1, dp(44)));
        TextView warning = centered(context, text("storm_warning"), 13, false, Theme.key_windowBackgroundWhiteGrayText4);
        warning.setPadding(dp(8), dp(4), dp(8), dp(10));
        panel.addView(warning, new LinearLayout.LayoutParams(-1, -2));
        String[] keys = {"weather_storm", "storm_bolts", "storm_ambient", "weather_over_media"};
        for (int i = 0; i < keys.length; i++) {
            final int option = i;
            OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(keys[i]));
            button.setChecked(OriGramStormEngine.getOption(option));
            button.setOnClickListener(v -> {
                boolean checked = !OriGramStormEngine.getOption(option);
                OriGramStormEngine.setOption(option, checked);
                button.setChecked(checked);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            panel.addView(button, lp);
        }
        addMessageLayerToggle(context, panel, OriGramSnowEngine.STORM);
        addWeatherAudioToggle(context, panel, "weather_audio_thunder");
        addWeatherAudioToggle(context, panel, "weather_haptic_thunder");
        addWeatherAudioToggle(context, panel, "weather_audio_underwater");
        addWeatherVolume(context, panel);
        OriGramCapsuleSlider frequency = new OriGramCapsuleSlider(context, getResourceProvider(), text("storm_frequency"),
                v -> text(v == 0 ? "storm_rare" : v == 1 ? "storm_normal" : v == 2 ? "storm_frequent" : "storm_dynamic"),
                OriGramStormEngine::setFrequency, true, true);
        frequency.setState(0, 3, OriGramStormEngine.getFrequency());
        OriGramCapsuleSlider brightness = new OriGramCapsuleSlider(context, getResourceProvider(), text("storm_brightness"),
                v -> (v * 10) + "%", v -> OriGramStormEngine.setBrightness(v * 10), true, true);
        brightness.setState(0, 10, OriGramStormEngine.getBrightness() / 10);
        for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{frequency, brightness}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(6);
            panel.addView(slider, lp);
        }
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        showDialog(sheet);
    }

    private void showWeatherSheet(boolean rain) {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(16));
        TextView title = centered(context, text(rain ? "weather_rain" : "weather_snow"), 20, true, Theme.key_dialogTextBlack);
        panel.addView(title, new LinearLayout.LayoutParams(-1, dp(44)));
        OriGramCapsuleSlider[] sliders = new OriGramCapsuleSlider[4];
        String[] labels = rain ? FLOOD_LABELS : SNOW_LABELS;
        OriGramToggleButton[] floodCells = rain ? new OriGramToggleButton[labels.length] : null;
        for (int i = 0; i < labels.length; i++) {
            final int option = rain ? FLOOD_OPTIONS[i] : i + 1;
            OriGramToggleButton cell = new OriGramToggleButton(context, getResourceProvider(), text(labels[i]));
            boolean supported = !rain || option != 3 || OriGramFloodEngine.refractionSupported();
            cell.setChecked(supported && (rain ? OriGramFloodEngine.getOption(option) : OriGramSnowEngine.getOption(option)));
            cell.setAlpha(supported ? 1f : .45f);
            cell.setEnabled(supported);
            cell.setOnClickListener(v -> {
                if (!supported) return;
                boolean checked = !(rain ? OriGramFloodEngine.getOption(option) : OriGramSnowEngine.getOption(option));
                if (rain) OriGramFloodEngine.setOption(option, checked);
                else OriGramSnowEngine.setOption(option, checked);
                cell.setChecked(checked);
                if (!rain && option == 1) {
                    for (OriGramCapsuleSlider slider : sliders) if (slider != null) slider.setEnabled(checked);
                }
            });
            LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(-1, -2);
            cellParams.bottomMargin = dp(6);
            panel.addView(cell, cellParams);
            if (rain) floodCells[i] = cell;
        }
        if (rain) {
            addMessageLayerToggle(context, panel, OriGramSnowEngine.RAIN);
            addWeatherAudioToggle(context, panel, "weather_audio_rain");
            addWeatherAudioToggle(context, panel, "weather_audio_water");
            addWeatherAudioToggle(context, panel, "weather_audio_duck");
            addWeatherAudioToggle(context, panel, "weather_haptic_water");
            addWeatherAudioToggle(context, panel, "weather_audio_underwater");
        } else {
            addWeatherAudioToggle(context, panel, "weather_audio_snow");
            addWeatherAudioToggle(context, panel, "weather_haptic_snow");
        }
        addWeatherVolume(context, panel);
        Runnable floodRefresh = null;
        if (rain) {
            OriGramCapsuleSlider intensity = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_intensity"),
                    v -> (v * 10) + "%", v -> OriGramFloodEngine.setRainIntensity(v * 10), true, true);
            OriGramCapsuleSlider max = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_max_level"),
                    v -> v + "%", OriGramFloodEngine::setMaxPercent, true, true);
            OriGramCapsuleSlider water = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_water_level"),
                    v -> v + "%", OriGramFloodEngine::setWaterPercent, false, true);
            OriGramCapsuleSlider shake = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_shake_action"),
                    v -> text(v == 0 ? "flood_action_none" : v == 1 ? "flood_action_spill" : "flood_action_toggle_rain"),
                    OriGramFloodEngine::setShakeAction, false, true);
            OriGramCapsuleSlider flip = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_flip_action"),
                    v -> text(v == 0 ? "flood_action_none" : v == 1 ? "flood_action_drain" : "flood_action_toggle_rain"),
                    OriGramFloodEngine::setFlipAction, false, true);
            for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{intensity, max, water, shake, flip}) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(6);
                panel.addView(slider, lp);
            }
            floodRefresh = () -> {
                for (int i = 0; i < FLOOD_OPTIONS.length; i++) {
                    int option = FLOOD_OPTIONS[i];
                    floodCells[i].setChecked((option != 3 || OriGramFloodEngine.refractionSupported()) && OriGramFloodEngine.getOption(option));
                }
                intensity.setState(1, 20, OriGramFloodEngine.getRainIntensity() / 10);
                max.setState(0, 100, OriGramFloodEngine.getMaxPercent());
                water.setState(0, 100, OriGramFloodEngine.getWaterPercent());
                shake.setState(0, 2, OriGramFloodEngine.getShakeAction());
                flip.setState(0, 2, OriGramFloodEngine.getFlipAction());
            };
            floodRefresh.run();
        } else {
            String[] keys = {"snow_intensity", "snow_gesture_strength", "snow_fall_speed", "snow_frame_rate"};
            for (int i = 0; i < keys.length; i++) {
                final int kind = i;
                OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(keys[i]),
                        v -> snowValue(kind, v), v -> setSnowValue(kind, v), true, true);
                int max = i == 0 || i == 3 ? 2 : i == 1 ? 50 : 39;
                int value = i == 0 ? OriGramSnowEngine.getIntensity()
                        : i == 1 ? OriGramSnowEngine.getGestureStrength() / 10
                        : i == 2 ? (OriGramSnowEngine.getFallSpeed() - 25) / 25 : OriGramSnowEngine.getFrameRateMode();
                slider.setState(0, max, value);
                slider.setEnabled(OriGramSnowEngine.fallEnabled());
                sliders[i] = slider;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(6);
                panel.addView(slider, lp);
            }
        }
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        if (floodRefresh != null) {
            final Runnable listener = floodRefresh;
            OriGramFloodEngine.addStateListener(listener);
            if (showDialog(sheet, dialog -> OriGramFloodEngine.removeStateListener(listener)) == null) {
                OriGramFloodEngine.removeStateListener(listener);
            }
        } else {
            showDialog(sheet);
        }
    }

    private static String snowValue(int kind, int value) {
        if (kind == 0) return text(LEVELS[value]);
        if (kind == 3) return value == 0 ? "30 FPS" : value == 1 ? "60 FPS" : text("snow_display_rate");
        return (kind == 1 ? value * 10 : 25 + value * 25) + "%";
    }

    private static void setSnowValue(int kind, int value) {
        if (kind == 0) OriGramSnowEngine.setIntensity(value);
        else if (kind == 1) OriGramSnowEngine.setGestureStrength(value * 10);
        else if (kind == 2) OriGramSnowEngine.setFallSpeed(25 + value * 25);
        else OriGramSnowEngine.setFrameRateMode(value);
    }
}
