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
import org.telegram.ui.Components.RecyclerListView;

/** Full settings destination for the winter mode, rather than a modal sheet. */
public class OriGramSnowSettingsActivity extends BaseFragment {
    private RecyclerListView listView;
    private Adapter adapter;
    private static final String[] LABELS = {"snow_enabled", "snow_fall", "snow_caps"};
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
            if (position < 1 || position > 3) return;
            final int option = position - 1;
            if (option != 0 && !OriGramSnowEngine.getOption(0)) return;
            OriGramSnowEngine.setOption(option, !OriGramSnowEngine.getOption(option));
            adapter.notifyItemRangeChanged(1, 4);
        });
        root.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        return root;
    }

    private final class Adapter extends RecyclerListView.SelectionAdapter {
        private final Context context;
        Adapter(Context context) { this.context = context; }
        @Override public int getItemCount() { return 5; }
        @Override public int getItemViewType(int position) { return position == 0 ? 0 : position == 4 ? 2 : 1; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            final int p = holder.getAdapterPosition();
            return p == 1 || (p == 2 || p == 3) && OriGramSnowEngine.getOption(0);
        }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View view = type == 0 ? new HeaderCell(context) : type == 1 ? new TextCheckCell(context) : new IntensityCell(context);
            view.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerListView.Holder(view);
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position == 0) {
                ((HeaderCell) holder.itemView).setText(text("snow_title"));
            } else if (position == 4) {
                ((IntensityCell) holder.itemView).bind();
            } else {
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                cell.setTextAndCheck(text(LABELS[position - 1]), OriGramSnowEngine.getOption(position - 1), false);
                cell.setAlpha(position == 1 || OriGramSnowEngine.getOption(0) ? 1f : .45f);
            }
        }
    }

    private final class IntensityCell extends LinearLayout {
        private final TextView label;
        private final SeekBar slider;
        IntensityCell(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(20), dp(12), dp(20), dp(12));
            label = new TextView(context);
            label.setGravity(Gravity.CENTER);
            label.setTextSize(15);
            label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            addView(label, new LinearLayout.LayoutParams(-1, -2));
            slider = new SeekBar(context);
            slider.setMax(2);
            int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
            slider.setProgressTintList(ColorStateList.valueOf(accent));
            slider.setThumbTintList(ColorStateList.valueOf(accent));
            slider.setContentDescription(text("snow_intensity"));
            addView(slider, new LinearLayout.LayoutParams(-1, dp(40)));
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    if (fromUser) OriGramSnowEngine.setIntensity(value);
                    updateLabel(value);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) { }
                @Override public void onStopTrackingTouch(SeekBar bar) { }
            });
        }
        void bind() {
            int value = OriGramSnowEngine.getIntensity();
            slider.setProgress(value);
            boolean enabled = OriGramSnowEngine.getOption(0) && OriGramSnowEngine.getOption(1);
            slider.setEnabled(enabled);
            setAlpha(enabled ? 1f : .45f);
            updateLabel(value);
        }
        private void updateLabel(int value) { label.setText(text("snow_intensity") + " · " + text(LEVELS[value])); }
    }
}
