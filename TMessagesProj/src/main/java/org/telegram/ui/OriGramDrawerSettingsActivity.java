package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDrawerItems;
import org.telegram.ui.Components.OriGramDrawerContent;
import org.telegram.ui.Components.OriGramPreviewSampleSection;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;

/** Local drawer configuration. Long press a row to change its position. */
public final class OriGramDrawerSettingsActivity extends BaseFragment {
    private final ArrayList<OriGramDrawerItems.Item> items = new ArrayList<>();
    private RecyclerListView list;
    private Adapter adapter;
    private ItemTouchHelper drag;
    private OriGramPreviewSampleSection preview;
    private boolean dragging;

    @Override protected boolean useSimpleActionBar() { return true; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return list; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.OriGramDrawerTitle));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        items.clear();
        items.addAll(OriGramDrawerItems.order());
        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()));
        list = new RecyclerListView(context);
        list.setVerticalScrollBarEnabled(false);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter = new Adapter());
        root.addView(list, LayoutHelper.createFrame(-1, -1));
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public int getDragDirs(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder holder) {
                int position = holder.getBindingAdapterPosition();
                return position > 0 && position <= items.size() ? super.getDragDirs(recycler, holder) : 0;
            }

            @Override public boolean onMove(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder from,
                                            @NonNull RecyclerView.ViewHolder to) {
                int old = from.getBindingAdapterPosition() - 1, next = to.getBindingAdapterPosition() - 1;
                if (old < 0 || next < 0 || old >= items.size() || next >= items.size() || old == next) return false;
                items.add(next, items.remove(old));
                adapter.notifyItemMoved(old + 1, next + 1);
                OriGramDrawerItems.setOrder(items);
                return true;
            }

            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int actionState) {
                super.onSelectedChanged(holder, actionState);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) dragging = true;
            }

            @Override public void clearView(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder holder) {
                super.clearView(recycler, holder);
                if (!dragging) return;
                dragging = false;
                OriGramDrawerItems.normalizeGroups();
                refreshPreview(true);
                if (adapter != null) adapter.notifyItemRangeChanged(1, items.size());
            }

            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {}
            @Override public boolean isLongPressDragEnabled() { return false; }
        });
        drag.attachToRecyclerView(list);
        return root;
    }

    private void refreshPreview(boolean animate) {
        if (preview == null) return;
        if (animate) preview.beginContentChange();
        OriGramDrawerContent.populate(preview, getResourceProvider(), Theme.isCurrentThemeDark(), item -> true, null);
    }

    @Override public void onFragmentDestroy() {
        if (drag != null) drag.attachToRecyclerView(null);
        drag = null;
        preview = null;
        super.onFragmentDestroy();
    }

    private final class Adapter extends RecyclerListView.SelectionAdapter {
        @Override public int getItemCount() { return items.size() + 2; }
        @Override public int getItemViewType(int position) { return position == 0 ? 2 : position == items.size() + 1 ? 1 : 0; }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) { return false; }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(OriGramSettingsCapsules.SECTION_SIDE_DP), dp(3),
                    dp(OriGramSettingsCapsules.SECTION_SIDE_DP), dp(3));
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            if (type == 2) {
                OriGramPreviewSampleSection sample = new OriGramPreviewSampleSection(parent.getContext(), 800_000L, false);
                sample.setOrientation(LinearLayout.VERTICAL);
                sample.setPadding(dp(12), dp(12), dp(12), dp(12));
                sample.setBackground(Theme.createRoundRectDrawable(dp(24),
                        Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider())));
                int width = Math.max(dp(160), Math.min(dp(320), org.telegram.messenger.AndroidUtilities.displaySize.x - dp(24)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, -2);
                lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                row.addView(sample, lp);
            } else if (type == 1) {
                OriGramActionButton reset = new OriGramActionButton(parent.getContext(), getResourceProvider(),
                        OriGramActionButton.Kind.ACTION, getString(R.string.ThemeResetToDefaults));
                reset.setOnClickListener(v -> {
                    if (dragging) return;
                    OriGramDrawerItems.reset();
                    items.clear();
                    items.addAll(OriGramDrawerItems.order());
                    refreshPreview(true);
                    notifyItemRangeChanged(1, items.size());
                });
                row.addView(reset, new LinearLayout.LayoutParams(-1, -2));
            } else {
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                OriGramToggleButton toggle = new OriGramToggleButton(parent.getContext(), getResourceProvider(), "");
                row.addView(toggle, new LinearLayout.LayoutParams(0, -2, 2f));
                OriGramToggleButton join = new OriGramToggleButton(parent.getContext(), getResourceProvider(),
                        getString(R.string.OriGramDrawerJoinPrevious));
                LinearLayout.LayoutParams joinParams = new LinearLayout.LayoutParams(0, -2, 1f);
                joinParams.leftMargin = dp(6);
                row.addView(join, joinParams);
            }
            return new RecyclerListView.Holder(row);
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position == 0) {
                preview = (OriGramPreviewSampleSection) ((LinearLayout) holder.itemView).getChildAt(0);
                refreshPreview(false);
                return;
            }
            if (position > items.size()) return;
            OriGramDrawerItems.Item item = items.get(position - 1);
            OriGramToggleButton toggle = (OriGramToggleButton) ((LinearLayout) holder.itemView).getChildAt(0);
            boolean dark = Theme.isCurrentThemeDark();
            toggle.setText(getString(item.label(dark)));
            toggle.setLabelIcon(item.icon(dark));
            toggle.setChecked(OriGramDrawerItems.isVisible(item));
            OriGramToggleButton join = (OriGramToggleButton) ((LinearLayout) holder.itemView).getChildAt(1);
            join.setChecked(OriGramDrawerItems.joinsPrevious(item));
            join.setEnabled(OriGramDrawerItems.canJoinPrevious(item));
            join.setOnClickListener(v -> {
                if (dragging || holder.getBindingAdapterPosition() == RecyclerView.NO_POSITION) return;
                OriGramDrawerItems.setJoinedPrevious(item, !OriGramDrawerItems.joinsPrevious(item));
                refreshPreview(true);
                notifyItemRangeChanged(1, items.size());
            });
            toggle.setOnClickListener(v -> {
                if (dragging || holder.getBindingAdapterPosition() == RecyclerView.NO_POSITION) return;
                boolean visible = !OriGramDrawerItems.isVisible(item);
                OriGramDrawerItems.setVisible(item, visible);
                toggle.setChecked(visible);
                refreshPreview(true);
            });
            toggle.setOnLongClickListener(v -> {
                if (drag != null && holder.getBindingAdapterPosition() != RecyclerView.NO_POSITION) {
                    drag.startDrag(holder);
                    return true;
                }
                return false;
            });
        }
    }
}
