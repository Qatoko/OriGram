package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramLocalGifs;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashSet;

/** A device-only collection. The grid decodes thumbnails only for attached/recycled cells. */
public final class OriGramLocalGifSheet extends BottomSheet {
    public interface Selection {
        void selected(View view, OriGramLocalGifs.Entry entry);
    }

    private final int account;
    private final Selection selection;
    private final Theme.ResourcesProvider provider;
    private final RecyclerView grid;
    private final TextView empty;
    private final ArrayList<OriGramLocalGifs.Entry> entries = new ArrayList<>();
    private final long owner;
    private final OriGramActionButton selectButton, deleteButton;
    private final HashSet<Long> selectedIds = new HashSet<>();
    private boolean closed, selecting, removing;
    private int loadGeneration;

    private static int px(float value) { return AndroidUtilities.dp(value); }
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }

    public OriGramLocalGifSheet(Context context, int account, Theme.ResourcesProvider provider, Selection selection) {
        super(context, false, provider);
        setOriGramDragHandle(true);
        setOriGramCompactHandlePadding(true);
        setOriGramPredictiveBackRequested(true);
        fixNavigationBar();
        this.account = account;
        this.owner = UserConfig.getInstance(account).getClientUserId();
        this.provider = provider;
        this.selection = selection;
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(px(8), px(8), px(8), px(8));

        TextView title = new TextView(context);
        title.setText(text("local_gif_collection"));
        title.setTextSize(20);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, provider));
        content.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView subtitle = new TextView(context);
        subtitle.setText(text("local_gif_collection_info"));
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
        subtitle.setPadding(px(12), px(6), px(12), px(12));
        content.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout body = new FrameLayout(context);
        int height = Math.min(px(360), Math.max(px(160), (int) (AndroidUtilities.displaySize.y * .48f)));
        content.addView(body, new LinearLayout.LayoutParams(-1, height));
        grid = new RecyclerView(context);
        grid.setLayoutManager(new GridLayoutManager(context, 3));
        grid.setAdapter(new GifAdapter());
        grid.setItemAnimator(null);
        body.addView(grid, new FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(context);
        empty.setText(LocaleController.getString(R.string.Loading));
        empty.setTextSize(15);
        empty.setGravity(Gravity.CENTER);
        empty.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
        empty.setPadding(px(20), 0, px(20), 0);
        body.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        selectButton = new OriGramActionButton(context, provider, OriGramActionButton.Kind.ACTION,
                text("local_gif_select"));
        deleteButton = new OriGramActionButton(context, provider, OriGramActionButton.Kind.DESTRUCTIVE,
                LocaleController.getString(R.string.Delete));
        actions.addView(selectButton, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(0, -2, 1);
        deleteParams.leftMargin = px(6);
        actions.addView(deleteButton, deleteParams);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, -2);
        actionParams.topMargin = px(6);
        content.addView(actions, actionParams);
        selectButton.setOnClickListener(v -> {
            if (!activeOwner() || removing || entries.isEmpty()) return;
            selecting = !selecting;
            selectedIds.clear();
            grid.getAdapter().notifyDataSetChanged();
            refreshActions();
        });
        deleteButton.setOnClickListener(v -> {
            if (!selecting || selectedIds.isEmpty() || removing || !activeOwner()) return;
            ArrayList<OriGramLocalGifs.Entry> selected = new ArrayList<>();
            for (OriGramLocalGifs.Entry entry : entries) {
                if (selectedIds.contains(entry.document.id)) selected.add(entry);
            }
            confirmRemove(selected);
        });
        refreshActions();
        setCustomView(content);
    }

    @Override public void show() {
        super.show();
        refresh();
    }

    @Override public void dismiss() {
        closed = true;
        loadGeneration++;
        super.dismiss();
    }

    private void refresh() {
        final int generation = ++loadGeneration;
        OriGramLocalGifs.load(account, result -> {
            if (closed || generation != loadGeneration || !isShowing() || !activeOwner()) return;
            entries.clear();
            entries.addAll(result);
            HashSet<Long> available = new HashSet<>();
            for (OriGramLocalGifs.Entry entry : entries) available.add(entry.document.id);
            selectedIds.retainAll(available);
            if (entries.isEmpty()) selecting = false;
            removing = false;
            grid.getAdapter().notifyDataSetChanged();
            refreshActions();
            empty.setText(text("local_gif_empty"));
            empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private boolean activeOwner() {
        return owner != 0 && owner == UserConfig.getInstance(account).getClientUserId();
    }

    private void refreshActions() {
        selectButton.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
        selectButton.setEnabled(!removing && activeOwner());
        selectButton.setText(selecting ? LocaleController.getString(R.string.Cancel) : text("local_gif_select"));
        deleteButton.setVisibility(selecting ? View.VISIBLE : View.GONE);
        deleteButton.setEnabled(!removing && !selectedIds.isEmpty() && activeOwner());
        deleteButton.setText(LocaleController.getString(R.string.Delete) + " · " + selectedIds.size());
    }

    private void confirmRemove(ArrayList<OriGramLocalGifs.Entry> selected) {
        if (closed || removing || !activeOwner() || selected.isEmpty()) return;
        for (OriGramLocalGifs.Entry entry : selected) if (!entry.belongsTo(account)) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext(), provider)
                .setTitle(text("local_gif_remove") + (selected.size() > 1 ? " · " + selected.size() : ""))
                .setMessage(text(selected.size() == 1 ? "local_gif_remove_confirm" : "local_gif_remove_selected_confirm"))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setPositiveButton(LocaleController.getString(R.string.Delete), (dialog, which) -> {
                    if (closed || removing || !activeOwner()) return;
                    for (OriGramLocalGifs.Entry entry : selected) if (!entry.belongsTo(account)) return;
                    removing = true;
                    refreshActions();
                    OriGramLocalGifs.removeEntries(account, selected, key -> {
                        if (closed || !isShowing() || !activeOwner()) return;
                        if ("local_gif_removed".equals(key)) {
                            selecting = false;
                            selectedIds.clear();
                        } else {
                            new AlertDialog.Builder(getContext(), provider)
                                    .setMessage(text("local_gif_remove_some_failed"))
                                    .setPositiveButton(LocaleController.getString(R.string.OK), null).show();
                        }
                        refresh();
                    });
                });
        builder.makeRed(android.content.DialogInterface.BUTTON_POSITIVE).show();
    }

    private void toggleSelection(GifHolder holder, OriGramLocalGifs.Entry entry) {
        if (!selectedIds.add(entry.document.id)) selectedIds.remove(entry.document.id);
        bindSelection(holder, entry);
        refreshActions();
    }

    private void bindSelection(GifHolder holder, OriGramLocalGifs.Entry entry) {
        boolean checked = selecting && selectedIds.contains(entry.document.id);
        holder.check.setVisibility(selecting ? View.VISIBLE : View.GONE);
        holder.check.setText(checked ? "✓" : "");
        holder.check.setBackground(Theme.createRoundRectDrawable(px(12), Theme.getColor(
                checked ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundGray, provider)));
        holder.itemView.setSelected(checked);
        holder.itemView.setContentDescription("GIF " + (holder.getAdapterPosition() + 1)
                + (checked ? " · " + text("local_gif_selected") : ""));
    }

    private final class GifAdapter extends RecyclerView.Adapter<GifHolder> {
        @NonNull @Override public GifHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            FrameLayout cell = new FrameLayout(parent.getContext()) {
                @Override protected void onMeasure(int width, int height) {
                    int size = MeasureSpec.getSize(width);
                    super.onMeasure(width, MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
                }
            };
            cell.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            cell.setPadding(px(2), px(2), px(2), px(2));
            BackupImageView image = new BackupImageView(parent.getContext());
            image.setRoundRadius(px(10));
            cell.addView(image, new FrameLayout.LayoutParams(-1, -1));
            TextView check = new TextView(parent.getContext());
            check.setGravity(Gravity.CENTER);
            check.setTextSize(15);
            check.setTextColor(Theme.getColor(Theme.key_chats_unreadCounterText, provider));
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(px(24), px(24), Gravity.TOP | Gravity.RIGHT);
            checkParams.topMargin = checkParams.rightMargin = px(4);
            cell.addView(check, checkParams);
            cell.setFocusable(true);
            return new GifHolder(cell, image, check);
        }

        @Override public void onBindViewHolder(@NonNull GifHolder holder, int position) {
            OriGramLocalGifs.Entry entry = entries.get(position);
            holder.image.setImage("vthumb://" + entry.document.id + ":" + entry.file.getAbsolutePath(),
                    "120_120", (Drawable) null);
            bindSelection(holder, entry);
            holder.itemView.setOnClickListener(view -> {
                if (closed || removing || !activeOwner() || !entry.belongsTo(account)
                        || holder.getAdapterPosition() == RecyclerView.NO_POSITION) return;
                if (selecting) {
                    toggleSelection(holder, entry);
                    return;
                }
                dismiss();
                selection.selected(view, entry);
            });
            holder.itemView.setOnLongClickListener(view -> {
                if (closed || removing || !activeOwner() || !entry.belongsTo(account)
                        || holder.getAdapterPosition() == RecyclerView.NO_POSITION) return true;
                if (selecting) toggleSelection(holder, entry);
                else {
                    ArrayList<OriGramLocalGifs.Entry> single = new ArrayList<>();
                    single.add(entry);
                    confirmRemove(single);
                }
                return true;
            });
        }

        @Override public void onViewRecycled(@NonNull GifHolder holder) {
            holder.image.setImageDrawable(null);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setOnLongClickListener(null);
            super.onViewRecycled(holder);
        }

        @Override public int getItemCount() { return entries.size(); }
    }

    private static final class GifHolder extends RecyclerView.ViewHolder {
        final BackupImageView image;
        final TextView check;

        GifHolder(View cell, BackupImageView image, TextView check) {
            super(cell);
            this.image = image;
            this.check = check;
        }
    }
}
