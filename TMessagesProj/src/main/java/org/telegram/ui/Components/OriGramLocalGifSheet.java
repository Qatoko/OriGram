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
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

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
    private boolean closed;
    private int loadGeneration;

    private static int px(float value) { return AndroidUtilities.dp(value); }
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }

    public OriGramLocalGifSheet(Context context, int account, Theme.ResourcesProvider provider, Selection selection) {
        super(context, false, provider);
        this.account = account;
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
            if (closed || generation != loadGeneration || !isShowing()) return;
            entries.clear();
            entries.addAll(result);
            grid.getAdapter().notifyDataSetChanged();
            empty.setText(text("local_gif_empty"));
            empty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void remove(OriGramLocalGifs.Entry entry) {
        if (closed || !entry.belongsTo(account)) return;
        new AlertDialog.Builder(getContext(), provider)
                .setTitle(text("local_gif_remove"))
                .setMessage(text("local_gif_remove_confirm"))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setPositiveButton(LocaleController.getString(R.string.Delete), (dialog, which) -> {
                    if (closed || !entry.belongsTo(account)) return;
                    OriGramLocalGifs.remove(account, entry.document, key -> {
                        if (closed || !isShowing()) return;
                        if (!"local_gif_removed".equals(key)) {
                            new AlertDialog.Builder(getContext(), provider)
                                    .setMessage(text(key))
                                    .setPositiveButton(LocaleController.getString(R.string.OK), null).show();
                        }
                        refresh();
                    });
                }).show();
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
            cell.setFocusable(true);
            return new GifHolder(cell, image);
        }

        @Override public void onBindViewHolder(@NonNull GifHolder holder, int position) {
            OriGramLocalGifs.Entry entry = entries.get(position);
            holder.image.setImage("vthumb://" + entry.document.id + ":" + entry.file.getAbsolutePath(),
                    "120_120", (Drawable) null);
            holder.itemView.setContentDescription("GIF " + (position + 1));
            holder.itemView.setOnClickListener(view -> {
                if (closed || !entry.belongsTo(account)) return;
                dismiss();
                selection.selected(view, entry);
            });
            holder.itemView.setOnLongClickListener(view -> {
                remove(entry);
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

        GifHolder(View cell, BackupImageView image) {
            super(cell);
            this.image = image;
        }
    }
}
