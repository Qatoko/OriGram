package org.telegram.ui.Components;

import android.content.Context;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static org.telegram.messenger.OriGramSettingsStrings.ogText;

/** Explicit reorder mode, with a working copy committed only by Apply. */
final class OriGramAttachmentOrderDialog {
    private OriGramAttachmentOrderDialog() {}

    static CharSequence headerTitle(int count) {
        return ogText("attachment_order_title") + " · " + count;
    }

    static <T> void show(Context context, Theme.ResourcesProvider provider, List<T> original,
                         Function<T, CharSequence> title, Consumer<ArrayList<T>> apply) {
        show(context, provider, original, title, item -> 0, null, apply);
    }

    static <T> void show(Context context, Theme.ResourcesProvider provider, List<T> original,
                         Function<T, CharSequence> title, ToIntFunction<T> group,
                         CharSequence explanation, Consumer<ArrayList<T>> apply) {
        final ArrayList<T> initial = new ArrayList<>(original);
        final ArrayList<T> working = new ArrayList<>(initial);
        final RecyclerView list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        androidx.recyclerview.widget.DefaultItemAnimator animator = new androidx.recyclerview.widget.DefaultItemAnimator();
        animator.setSupportsChangeAnimations(false);
        list.setItemAnimator(animator);
        list.setNestedScrollingEnabled(false);
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        final int textColor = Theme.getColor(Theme.key_dialogTextBlack, provider);
        final int secondary = Theme.getColor(Theme.key_dialogTextGray2, provider);

        class RowHolder extends RecyclerView.ViewHolder {
            final TextView label, up, down;
            final ImageView handle;

            RowHolder() {
                super(new LinearLayout(context));
                LinearLayout row = (LinearLayout) itemView;
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(8), 0);
                row.setLayoutParams(new RecyclerView.LayoutParams(-1, AndroidUtilities.dp(56)));
                label = new TextView(context);
                label.setTextColor(textColor);
                label.setTextSize(15);
                label.setMaxLines(2);
                label.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
                up = arrow("↑", ogText("attachment_order_up"));
                down = arrow("↓", ogText("attachment_order_down"));
                handle = new ImageView(context);
                handle.setImageResource(R.drawable.list_reorder);
                handle.setColorFilter(secondary);
                handle.setScaleType(ImageView.ScaleType.CENTER);
                handle.setContentDescription(ogText("attachment_order_drag"));
                row.addView(handle, new LinearLayout.LayoutParams(AndroidUtilities.dp(48), -1));
            }

            private TextView arrow(String symbol, String description) {
                TextView view = new TextView(context);
                view.setText(symbol);
                view.setTextSize(20);
                view.setTextColor(secondary);
                view.setGravity(Gravity.CENTER);
                view.setContentDescription(description);
                view.setFocusable(true);
                view.setBackground(Theme.createSelectorDrawable(0x16000000));
                ((LinearLayout) itemView).addView(view, new LinearLayout.LayoutParams(AndroidUtilities.dp(48), -1));
                return view;
            }
        }

        final ItemTouchHelper[] touch = new ItemTouchHelper[1];
        final View[] reverseButton = new View[1], applyButton = new View[1];
        final boolean[] dragging = new boolean[1];
        final boolean canReverse = OriGramAttachmentOrder.canReverseWithinGroups(initial, group);
        final Runnable refreshButtons = () -> {
            if (reverseButton[0] != null) reverseButton[0].setEnabled(!dragging[0] && canReverse);
            if (applyButton[0] != null) applyButton[0].setEnabled(!dragging[0] && !initial.equals(working));
        };
        RecyclerView.Adapter<RowHolder> adapter = new RecyclerView.Adapter<RowHolder>() {
            @NonNull @Override
            public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                RowHolder holder = new RowHolder();
                holder.handle.setOnTouchListener((v, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !dragging[0] && holder.handle.isEnabled()
                            && holder.getAdapterPosition() != RecyclerView.NO_POSITION) {
                        list.getParent().requestDisallowInterceptTouchEvent(true);
                        touch[0].startDrag(holder);
                        return true;
                    }
                    return false;
                });
                holder.up.setOnClickListener(v -> move(holder, -1));
                holder.down.setOnClickListener(v -> move(holder, 1));
                return holder;
            }

            private void move(RowHolder holder, int delta) {
                if (dragging[0]) return;
                int from = holder.getAdapterPosition();
                if (OriGramAttachmentOrder.canMoveWithinGroup(working, from, from + delta, group)
                        && OriGramAttachmentOrder.move(working, from, from + delta)) {
                    notifyItemMoved(from, from + delta);
                    notifyItemRangeChanged(Math.min(from, from + delta), 2, Boolean.TRUE);
                    refreshButtons.run();
                }
            }

            @Override
            public void onBindViewHolder(@NonNull RowHolder holder, int position) {
                bindOrder(holder, position);
            }

            @Override
            public void onBindViewHolder(@NonNull RowHolder holder, int position, @NonNull List<Object> payloads) {
                if (payloads.isEmpty()) onBindViewHolder(holder, position);
                else bindOrder(holder, position);
            }

            private void bindOrder(RowHolder holder, int position) {
                holder.label.setText(new android.text.SpannableStringBuilder()
                        .append(String.valueOf(position + 1)).append(". ").append(title.apply(working.get(position))));
                boolean canUp = OriGramAttachmentOrder.canMoveWithinGroup(working, position, position - 1, group);
                boolean canDown = OriGramAttachmentOrder.canMoveWithinGroup(working, position, position + 1, group);
                holder.up.setEnabled(canUp);
                holder.up.setAlpha(canUp ? 1f : .3f);
                holder.down.setEnabled(canDown);
                holder.down.setAlpha(canDown ? 1f : .3f);
                holder.handle.setAlpha(canUp || canDown ? 1f : .3f);
                holder.handle.setEnabled(canUp || canDown);
            }

            @Override public int getItemCount() { return working.size(); }
        };
        touch[0] = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int actionState) {
                super.onSelectedChanged(holder, actionState);
                dragging[0] = actionState == ItemTouchHelper.ACTION_STATE_DRAG;
                refreshButtons.run();
            }
            @Override public boolean isLongPressDragEnabled() { return false; }
            @Override public boolean isItemViewSwipeEnabled() { return false; }
            @Override public boolean canDropOver(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder from,
                                                @NonNull RecyclerView.ViewHolder to) {
                return OriGramAttachmentOrder.canMoveWithinGroup(working, from.getAdapterPosition(), to.getAdapterPosition(), group);
            }
            @Override public boolean onMove(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder from,
                                            @NonNull RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (!OriGramAttachmentOrder.canMoveWithinGroup(working, a, b, group)
                        || !OriGramAttachmentOrder.move(working, a, b)) return false;
                adapter.notifyItemMoved(a, b);
                adapter.notifyItemRangeChanged(Math.min(a, b), Math.abs(a - b) + 1, Boolean.TRUE);
                return true;
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {}
            @Override public void clearView(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder holder) {
                super.clearView(recycler, holder);
                if (recycler.getParent() != null) recycler.getParent().requestDisallowInterceptTouchEvent(false);
                recycler.post(() -> {
                    if (recycler.isAttachedToWindow() && recycler.getAdapter() == adapter) {
                        adapter.notifyItemRangeChanged(0, working.size(), Boolean.TRUE);
                        refreshButtons.run();
                    }
                });
            }
        });
        list.setAdapter(adapter);
        touch[0].attachToRecyclerView(list);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, provider)
                .setTitle(ogText("attachment_order_title"));
        if (!TextUtils.isEmpty(explanation)) builder.setMessage(explanation);
        AlertDialog shown = builder.setView(list, Math.min(336, working.size() * 56))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setNeutralButton(ogText("attachment_order_reverse"), null)
                .setPositiveButton(ogText("attachment_order_apply"), (dialog, which) -> {
                    if (!dragging[0] && !initial.equals(working) && initial.equals(original)
                            && OriGramAttachmentOrder.isGroupedPermutation(initial, working, group)) {
                        apply.accept(new ArrayList<>(working));
                    }
                }).show();
        // This is an editor action, not a dialog result. Keep the working copy open.
        View reverse = shown.getButton(DialogInterface.BUTTON_NEUTRAL);
        reverseButton[0] = reverse;
        applyButton[0] = shown.getButton(DialogInterface.BUTTON_POSITIVE);
        if (reverse != null) {
            reverse.setOnClickListener(v -> {
                if (dragging[0] || !canReverse) return;
                final ArrayList<T> before = new ArrayList<>(working);
                if (!OriGramAttachmentOrder.reverseWithinGroups(working, group)) return;
                if (OriGramAttachmentOrder.isPermutation(before, working)) {
                    DiffUtil.calculateDiff(new DiffUtil.Callback() {
                        @Override public int getOldListSize() { return before.size(); }
                        @Override public int getNewListSize() { return working.size(); }
                        @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                            return java.util.Objects.equals(before.get(oldPosition), working.get(newPosition));
                        }
                        @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                            return oldPosition == newPosition;
                        }
                        @Override public Object getChangePayload(int oldPosition, int newPosition) {
                            return Boolean.TRUE;
                        }
                    }, true).dispatchUpdatesTo(adapter);
                } else {
                    adapter.notifyDataSetChanged();
                }
                refreshButtons.run();
            });
        }
        refreshButtons.run();
    }
}
