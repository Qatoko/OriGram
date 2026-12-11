package org.telegram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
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
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramSnowEngine;
import org.telegram.ui.Components.OriGramFloodEngine;
import org.telegram.ui.Components.RecyclerListView;

/** Full settings destination for the winter mode, rather than a modal sheet. */
public class OriGramSnowSettingsActivity extends BaseFragment {
    private RecyclerListView listView;
    private Adapter adapter;
    private static final String[] LABELS = {"snow_fall", "snow_caps", "snow_posts", "snow_messages", "snow_fall_over_messages"};
    private static final String[] FLOOD_LABELS = {"flood_enabled", "flood_shake", "flood_flip", "flood_refraction"};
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
        fragmentView = root;
        listView = new RecyclerListView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(adapter = new Adapter(context));
        listView.setOnItemClickListener((view, position) -> {
            if (position >= 1 && position <= 5) {
                OriGramSnowEngine.setOption(position, !OriGramSnowEngine.getOption(position));
                adapter.notifyItemRangeChanged(1, 9);
            } else if (position >= 11 && position <= 14 && (position != 14 || OriGramFloodEngine.refractionSupported())) {
                int option = position - 11;
                OriGramFloodEngine.setOption(option, !OriGramFloodEngine.getOption(option));
                adapter.notifyItemRangeChanged(11, 4);
            }
        });
        root.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        return root;
    }

    private final class Adapter extends RecyclerListView.SelectionAdapter {
        private final Context context;
        Adapter(Context context) { this.context = context; }
        @Override public int getItemCount() { return 15; }
        @Override public int getItemViewType(int position) {
            return position == 0 || position == 10 ? 0 : position >= 6 && position <= 9 ? 2 : 1;
        }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            final int p = holder.getAdapterPosition();
            return p >= 1 && p <= 5 || p >= 11 && p <= 14 && (p != 14 || OriGramFloodEngine.refractionSupported());
        }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View view = type == 0 ? new HeaderCell(context) : type == 1 ? new TextCheckCell(context) : new SnowSliderCell(context);
            view.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerListView.Holder(view);
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position == 0) {
                ((HeaderCell) holder.itemView).setText(text("snow_title"));
            } else if (position == 10) {
                ((HeaderCell) holder.itemView).setText(text("flood_title"));
            } else if (position >= 11) {
                final int option = position - 11;
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                boolean supported = option != 3 || OriGramFloodEngine.refractionSupported();
                cell.setTextAndCheck(text(FLOOD_LABELS[option]), supported && OriGramFloodEngine.getOption(option), false);
                cell.setAlpha(supported ? 1f : .45f);
            } else if (position >= 6) {
                ((SnowSliderCell) holder.itemView).bind(position - 6);
            } else {
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                cell.setTextAndCheck(text(LABELS[position - 1]), OriGramSnowEngine.getOption(position), false);
                cell.setAlpha(1f);
            }
        }
    }

    private final class SnowSliderCell extends LinearLayout {
        private final TextView label;
        private final SeekBar slider;
        private final TextView minus, plus;
        private int kind;
        private boolean binding;

        SnowSliderCell(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(20), dp(12), dp(20), dp(12));
            label = new TextView(context);
            label.setGravity(Gravity.CENTER);
            label.setTextSize(15);
            label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            addView(label, new LinearLayout.LayoutParams(-1, -2));

            final LinearLayout controls = new LinearLayout(context);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            minus = arrow(context, "−");
            plus = arrow(context, "+");
            slider = new SeekBar(context);
            int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
            slider.setProgressTintList(ColorStateList.valueOf(accent));
            slider.setThumbTintList(ColorStateList.valueOf(accent));
            controls.addView(minus, new LinearLayout.LayoutParams(dp(40), dp(40)));
            controls.addView(slider, new LinearLayout.LayoutParams(0, dp(40), 1f));
            controls.addView(plus, new LinearLayout.LayoutParams(dp(40), dp(40)));
            addView(controls, new LinearLayout.LayoutParams(-1, dp(44)));
            minus.setOnClickListener(v -> step(-1));
            plus.setOnClickListener(v -> step(1));
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    if (binding) return;
                    if (fromUser) apply(value);
                    updateLabel(value);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {
                    bar.getParent().requestDisallowInterceptTouchEvent(true);
                }
                @Override public void onStopTrackingTouch(SeekBar bar) {
                    bar.getParent().requestDisallowInterceptTouchEvent(false);
                }
            });
        }

        private TextView arrow(Context context, String glyph) {
            TextView button = new TextView(context);
            button.setText(glyph);
            button.setTextSize(22);
            button.setGravity(Gravity.CENTER);
            button.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            return button;
        }

        private void step(int direction) {
            if (!slider.isEnabled()) return;
            final int value = Math.max(0, Math.min(slider.getMax(), slider.getProgress() + direction));
            slider.setProgress(value);
            apply(value);
            updateLabel(value);
        }

        private String titleKey() {
            return kind == 0 ? "snow_intensity" : kind == 1 ? "snow_gesture_strength"
                    : kind == 2 ? "snow_fall_speed" : "snow_frame_rate";
        }
        private int percent(int value) { return kind == 1 ? value * 10 : 25 + value * 25; }
        private void apply(int value) {
            if (kind == 0) OriGramSnowEngine.setIntensity(value);
            else if (kind == 1) OriGramSnowEngine.setGestureStrength(percent(value));
            else if (kind == 2) OriGramSnowEngine.setFallSpeed(percent(value));
            else OriGramSnowEngine.setFrameRateMode(value);
        }
        void bind(int kind) {
            binding = true;
            this.kind = kind;
            slider.setMax(kind == 0 || kind == 3 ? 2 : kind == 1 ? 50 : 39);
            int value = kind == 0 ? OriGramSnowEngine.getIntensity()
                    : kind == 1 ? OriGramSnowEngine.getGestureStrength() / 10
                    : kind == 2 ? (OriGramSnowEngine.getFallSpeed() - 25) / 25
                    : OriGramSnowEngine.getFrameRateMode();
            slider.setProgress(value);
            slider.setContentDescription(text(titleKey()));
            minus.setContentDescription(text(titleKey()) + " −");
            plus.setContentDescription(text(titleKey()) + " +");
            boolean enabled = OriGramSnowEngine.fallEnabled();
            slider.setEnabled(enabled);
            minus.setEnabled(enabled);
            plus.setEnabled(enabled);
            setAlpha(enabled ? 1f : .45f);
            binding = false;
            updateLabel(value);
        }
        private void updateLabel(int value) {
            final String display = kind == 0 ? text(LEVELS[value])
                    : kind == 3 ? (value == 0 ? "30 FPS" : value == 1 ? "60 FPS" : text("snow_display_rate"))
                    : percent(value) + "%";
            label.setText(text(titleKey()) + " · " + display);
            minus.setAlpha(value == 0 ? .35f : 1f);
            plus.setAlpha(value == slider.getMax() ? .35f : 1f);
        }
    }
}
