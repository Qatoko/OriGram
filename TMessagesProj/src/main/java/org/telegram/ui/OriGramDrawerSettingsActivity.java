package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.R;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDrawerItems;
import org.telegram.ui.Components.OriGramDrawerChats;
import org.telegram.ui.Components.OriGramDrawerLayout;
import org.telegram.ui.Components.OriGramControlMorph;
import org.telegram.ui.Components.OriGramDrawerContent;
import org.telegram.ui.Components.OriGramReorderFollow;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;

/** Edit the action grid directly. The preview never invokes real destinations. */
public final class OriGramDrawerSettingsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {
    private static final int SPANS = 12, ACTIVE = 0, RESET = 3, CAPTIONS = 4, SIDE = 5, EDGE = 6, ADD_ITEM = 10, LEFT_HEADING = 12, RIGHT_HEADING = 13, SIDE_HINT = 14, CLEAR_HISTORY = 16, ADD_ITEM_LEFT = 18, ADD_ITEM_RIGHT = 19, PROFILE_SAMPLE = 21, INDICATORS = 22, REMEMBER_SECTIONS = 23, CELL_SURFACES = 24, TALL_CELLS = 25, SCRIM = 26, SCRIM_SAMPLE = 27, WIDTH = 28, CORNERS = 29, APPEARANCE_GROUP = 30;
    private static final class Entry {
        final OriGramDrawerItems.Item item;
        final int type, count;
        final long dialogId;
        final String blockKey;
        Entry(OriGramDrawerItems.Item item, int type, int count) {
            this(item, type, count, 0);
        }
        Entry(OriGramDrawerItems.Item item, int type, int count, long dialogId) {
            this.item = item;
            this.type = type;
            this.count = count;
            this.dialogId = dialogId;
            this.blockKey = null;
        }
        Entry(String blockKey) {
            this.item = null;
            this.type = ACTIVE;
            this.count = 1;
            this.dialogId = 0;
            this.blockKey = blockKey;
        }
        String key() {
            return blockKey != null ? blockKey : item != null ? item.key : dialogId == 0 ? null : OriGramDrawerLayout.chatKey(dialogId);
        }
    }

    private static final class Drop {
        final String target;
        final boolean join, before;
        final int panel;
        Drop(String target, boolean join, boolean before) {
            this.target = target;
            this.join = join;
            this.before = before;
            this.panel = OriGramDrawerItems.BOTH;
        }
        Drop(int panel) {
            this.target = null;
            this.join = false;
            this.before = true;
            this.panel = panel;
        }
    }

    private final ArrayList<Entry> entries = new ArrayList<>();
    private final ArrayList<Entry> settingsEntries = new ArrayList<>();
    private BaseFragment inlineOwner;
    private SimpleActionBarMenuOverlay inlineOverlay;
    private OriGramPreviewLayout.SinglePage inlineEditor;
    private Adapter controlsAdapter;
    private LinearLayout inlineControls;
    private OriGramSettingsCapsules.Dependency appearanceDependency;
    private final java.util.LinkedHashMap<Integer, RecyclerView.ViewHolder> inlineControlHolders = new java.util.LinkedHashMap<>();
    private final OriGramReorderFollow follow = new OriGramReorderFollow();
    private RecyclerListView list;
    private GridLayoutManager grid;
    private Adapter adapter;
    private ItemTouchHelper drag;
    private RecyclerView.ViewHolder lifted;
    private String source;
    private Drop candidate, released;
    private float touchX, touchY, startX, startY;
    private boolean cancelled, destroyed;
    private int dragGeneration, dragAccount;
    private long dragOwner;
    private boolean appearanceExpanded;
    private int previewDraftGeneration, previewObservedAccount = -1;
    private long previewOwner;
    private boolean previewDraftLoading, previewDraftPending, previewStatePending, previewUpdateQueued;
    private java.util.Set<Long> previewDraftIds = java.util.Collections.emptySet();
    private static final int[] PREVIEW_EVENTS = {NotificationCenter.updateInterfaces,
            NotificationCenter.dialogsNeedReload, NotificationCenter.dialogsUnreadCounterChanged,
            NotificationCenter.notificationsSettingsUpdated, NotificationCenter.newDraftReceived,
            NotificationCenter.oriGramDraftInventoryChanged};
    private OriGramControlMorph.Motion morph;
    private OneShotPreDrawListener morphStart;
    private ValueAnimator morphAnimator;
    private final Runnable previewUpdate = () -> {
        previewUpdateQueued = false;
        if (!previewOwnerIsCurrent() || list == null || destroyed || lifted != null || morph != null) return;
        if (previewDraftPending && !previewDraftLoading) {
            previewDraftPending = false;
            loadPreviewDrafts();
        }
        if (previewStatePending) {
            previewStatePending = false;
            for (int i = 0; i < list.getChildCount(); i++) {
                View child = list.getChildAt(i);
                if (child instanceof ActionRow) ((ActionRow) child).refreshPreviewDraft();
            }
        }
    };

    @Override protected boolean useSimpleActionBar() { return true; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override protected RecyclerListView getListViewForSimpleGlass() { return list; }

    private Entry entry(int position) {
        return position < 0 || position >= entries.size() ? null : entries.get(position);
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider, int account) {
        LinearLayout sample = new LinearLayout(context);
        sample.setOrientation(LinearLayout.VERTICAL);
        int side = OriGramDrawerItems.side();
        int[] panels = side == OriGramDrawerItems.SPLIT
                ? new int[]{OriGramDrawerItems.LEFT, OriGramDrawerItems.RIGHT}
                : new int[]{OriGramDrawerItems.BOTH};
        for (int panel : panels) {
            LinearLayout body = new LinearLayout(context);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(8), dp(8), dp(8), dp(8));
            body.setBackground(Theme.createRoundRectDrawable(dp(OriGramDrawerItems.cornerRadiusDp()),
                    OriGramSettingsCapsules.controlSurfaceColor(provider)));
            if (panel != OriGramDrawerItems.BOTH) {
                TextView heading = OriGramSettingsCapsules.heading(context, provider, getString(panel == OriGramDrawerItems.LEFT
                        ? R.string.OriGramDrawerLeftPanel : R.string.OriGramDrawerRightPanel));
                body.addView(heading, new LinearLayout.LayoutParams(-1, -2));
            }
            if (panel == OriGramDrawerItems.BOTH || OriGramDrawerItems.profileSide() == panel) {
                LinearLayout profile = org.telegram.ui.Components.OriGramDrawer.createProfileCard(
                        context, provider, account, OriGramDrawerItems.compactProfile());
                body.addView(profile, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout destinations = new LinearLayout(context);
            destinations.setOrientation(LinearLayout.VERTICAL);
            org.telegram.ui.Components.OriGramDrawerContent.populate(destinations, provider, account,
                    provider != null ? provider.isDark() : Theme.isCurrentThemeDark(), panel,
                    item -> true, item -> {}, did -> {}, null, java.util.Collections.emptyList(),
                    new java.util.HashSet<>(OriGramDrawerLayout.collapsedSections(account, panel)), null);
            body.addView(destinations, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            if (sample.getChildCount() != 0) lp.topMargin = dp(6);
            sample.addView(body, lp);
        }
        return sample;
    }

    private void appendPanel(int panel) {
        if (panel == OriGramDrawerItems.BOTH || OriGramDrawerItems.profileSide() == panel)
            entries.add(new Entry(null, PROFILE_SAMPLE, 1));
        for (ArrayList<String> group : OriGramDrawerLayout.rowsForPanel(currentAccount, panel)) {
            ArrayList<String> shown = new ArrayList<>();
            for (String key : group) {
                if (OriGramDrawerLayout.visible(currentAccount, key)) shown.add(key);
            }
            for (String key : shown) {
                OriGramDrawerItems.Item item = OriGramDrawerLayout.action(key);
                entries.add(OriGramDrawerLayout.isBlock(key) ? new Entry(key)
                        : new Entry(item, ACTIVE, shown.size(), OriGramDrawerLayout.dialogId(key)));
            }
        }
    }

    private static final String[] BLOCK_KEYS = {OriGramDrawerLayout.RECENT, OriGramDrawerLayout.UNREAD, OriGramDrawerLayout.DRAFTS};

    private boolean hasDisabledBlocks() {
        for (String key : BLOCK_KEYS) {
            if (OriGramDrawerLayout.blockLimit(currentAccount, key) == 0) return true;
        }
        return false;
    }

    private boolean canAddItem() {
        if (hasDisabledBlocks() || OriGramDrawerChats.pinned(currentAccount).size() < OriGramDrawerChats.MAX_PINNED)
            return true;
        for (OriGramDrawerItems.Item item : OriGramDrawerItems.order()) {
            if (!OriGramDrawerItems.isVisible(item)) return true;
        }
        return false;
    }

    private final org.telegram.ui.Components.OriGramPreviewEditor.ResetMenu standaloneResetMenu = new org.telegram.ui.Components.OriGramPreviewEditor.ResetMenu();

    @Override public boolean onBackPressed(boolean invoked) {
        if (standaloneResetMenu.handleBack(invoked)) return false;
        return super.onBackPressed(invoked);
    }

    private void rebuild() {
        entries.clear();
        settingsEntries.clear();
        boolean canAdd = canAddItem();
        if (OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT) {
            OriGramDrawerLayout.ensureSplitLayout(currentAccount);
            entries.add(new Entry(null, SIDE_HINT, 1));
            entries.add(new Entry(null, LEFT_HEADING, 1));
            appendPanel(OriGramDrawerItems.LEFT);
            if (canAdd) entries.add(new Entry(null, ADD_ITEM_LEFT, 1));
            entries.add(new Entry(null, RIGHT_HEADING, 1));
            appendPanel(OriGramDrawerItems.RIGHT);
            if (canAdd) entries.add(new Entry(null, ADD_ITEM_RIGHT, 1));
        } else {
            appendPanel(OriGramDrawerItems.BOTH);
            if (canAdd) entries.add(new Entry(null, ADD_ITEM, 1));
        }
        ArrayList<Entry> controlRows = inlineOwner == null ? entries : settingsEntries;
        controlRows.add(new Entry(null, APPEARANCE_GROUP, 1));
        if (appearanceExpanded || inlineOwner != null) {
            controlRows.add(new Entry(null, SCRIM_SAMPLE, 1));
            controlRows.add(new Entry(null, CAPTIONS, 1));
            controlRows.add(new Entry(null, CELL_SURFACES, 1));
            controlRows.add(new Entry(null, TALL_CELLS, 1));
            controlRows.add(new Entry(null, SCRIM, 1));
            controlRows.add(new Entry(null, WIDTH, 1));
            controlRows.add(new Entry(null, CORNERS, 1));
        }
        controlRows.add(new Entry(null, INDICATORS, 1));
        controlRows.add(new Entry(null, SIDE, 1));
        controlRows.add(new Entry(null, EDGE, 1));
        if (inlineOwner != null || OriGramDrawerChats.hasHistory(currentAccount))
            controlRows.add(new Entry(null, CLEAR_HISTORY, 1));
        controlRows.add(new Entry(null, REMEMBER_SECTIONS, 1));
        if (grid != null) {
            grid.getSpanSizeLookup().invalidateSpanIndexCache();
            grid.getSpanSizeLookup().invalidateSpanGroupIndexCache();
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        refreshInlineControls(true);
    }

    @Override public View createView(Context context) {
        cancelDrawerDrag(false);
        detachDrawerDrag();
        destroyed = false;
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.OriGramDrawerTitle));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider()));
        root.addView(buildEditorList(context), LayoutHelper.createFrame(-1, -1));
        return root;
    }

    OriGramPreviewLayout.SinglePage createInline(Context context, BaseFragment owner, Runnable close,
                                                SimpleActionBarMenuOverlay overlay) {
        inlineOwner = owner;
        inlineOverlay = overlay;
        destroyed = false;
        OriGramPreviewLayout.SinglePage editor = inlineEditor = new OriGramPreviewLayout.SinglePage(context,
                getResourceProvider(), ogText("main_tabs_open_drawer"), close, true);
        editor.setSample(buildEditorList(context));
        editor.preview.setBackground(Theme.createRoundRectDrawable(dp(OriGramSettingsCapsules.SECTION_RADIUS_DP),
                OriGramSettingsCapsules.sectionSurfaceColor(getResourceProvider())));

        // A short, fixed set of controls does not need a second RecyclerView.
        // Use the exact same physical groups as every other live editor.
        inlineControls = new LinearLayout(context);
        inlineControls.setOrientation(LinearLayout.VERTICAL);
        inlineControls.setPadding(dp(OriGramSettingsCapsules.SECTION_SIDE_DP), dp(8),
                dp(OriGramSettingsCapsules.SECTION_SIDE_DP), 0);
        controlsAdapter = new Adapter(settingsEntries);
        inlineControlHolders.clear();
        for (Entry entry : settingsEntries) {
            RecyclerView.ViewHolder holder = controlsAdapter.onCreateViewHolder(inlineControls, entry.type);
            inlineControlHolders.put(entry.type, holder);
            inlineControls.addView(holder.itemView, new LinearLayout.LayoutParams(-1, -2));
        }
        View appearance = inlineControl(APPEARANCE_GROUP);
        View[] details = {inlineControl(SCRIM_SAMPLE), inlineControl(CAPTIONS), inlineControl(CELL_SURFACES),
                inlineControl(TALL_CELLS), inlineControl(SCRIM), inlineControl(WIDTH), inlineControl(CORNERS)};
        View[] appearanceRows = new View[details.length + 1];
        appearanceRows[0] = appearance;
        System.arraycopy(details, 0, appearanceRows, 1, details.length);
        OriGramSettingsCapsules.Group appearanceGroup = OriGramSettingsCapsules.wrap(inlineControls,
                getResourceProvider(), null, appearanceRows);
        appearanceDependency = OriGramSettingsCapsules.dependentRows(appearanceGroup, appearance, details);
        OriGramSettingsCapsules.wrap(inlineControls, getResourceProvider(), null, inlineControl(INDICATORS));
        OriGramSettingsCapsules.wrap(inlineControls, getResourceProvider(), null, inlineControl(SIDE), inlineControl(EDGE));
        OriGramSettingsCapsules.wrap(inlineControls, getResourceProvider(), null, inlineControl(REMEMBER_SECTIONS));
        // History is conditional; give it its own group so hiding it leaves no empty margins.
        OriGramSettingsCapsules.wrap(inlineControls, getResourceProvider(), null, inlineControl(CLEAR_HISTORY));
        refreshInlineControls(false);
        editor.setControls(inlineControls);
        list.setClipToPadding(true);
        list.setVerticalFadingEdgeEnabled(true);
        list.setFadingEdgeLength(dp(14));
        editor.setResetAction(getResourceProvider(), this::resetAll);
        editor.setLifecycleActions(this::startEditorUpdates, this::pauseEditorUpdates);
        editor.setOnDispose(() -> {
            disposeEditorUpdates();
            inlineControlHolders.clear();
            appearanceDependency = null;
            inlineControls = null;
            controlsAdapter = null;
            inlineOverlay = null;
            inlineEditor = null;
            inlineOwner = null;
        });
        return editor;
    }

    private View inlineControl(int type) {
        return inlineControlHolders.get(type).itemView;
    }

    private void refreshInlineControls(boolean animated) {
        if (inlineControls == null || controlsAdapter == null) return;
        for (int i = 0; i < settingsEntries.size(); i++) {
            RecyclerView.ViewHolder holder = inlineControlHolders.get(settingsEntries.get(i).type);
            if (holder != null) controlsAdapter.onBindViewHolder(holder, i);
        }
        if (appearanceDependency != null) appearanceDependency.setExpanded(appearanceExpanded, animated);
        View history = inlineControl(CLEAR_HISTORY);
        if (history.getParent() instanceof View) {
            ((View) history.getParent()).setVisibility(OriGramDrawerChats.hasHistory(currentAccount) ? View.VISIBLE : View.GONE);
        }
    }

    private BaseFragment menuOwner() { return inlineOwner == null ? this : inlineOwner; }

    private boolean editorPaused() { return menuOwner().isPaused(); }

    private RecyclerListView buildEditorList(Context context) {
        list = new RecyclerListView(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                if (morph == null || !canvas.isHardwareAccelerated()) {
                    super.dispatchDraw(canvas);
                    return;
                }
                int save = canvas.save();
                canvas.clipRect(getPaddingLeft(), getPaddingTop(),
                        getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
                morph.draw(canvas);
                canvas.restoreToCount(save);
            }

            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                if (list == this && !destroyed) attachDrawerDrag();
            }

            @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
                super.onWindowFocusChanged(hasWindowFocus);
                if (!hasWindowFocus && list == this) cancelDrawerDrag(true);
            }

            @Override protected void onWindowVisibilityChanged(int visibility) {
                super.onWindowVisibilityChanged(visibility);
                if (visibility != View.VISIBLE && list == this) cancelDrawerDrag(true);
            }

            @Override protected void onDetachedFromWindow() {
                if (list == this) {
                    cancelDrawerDrag(false);
                    detachDrawerDrag();
                    finishMorph();
                }
                super.onDetachedFromWindow();
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (morph != null && event.getActionMasked() == MotionEvent.ACTION_DOWN) finishMorph();
                touchX = event.getX();
                touchY = event.getY();
                int action = event.getActionMasked();
                if (lifted != null) {
                    if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN
                            || event.getPointerCount() != 1) {
                        cancelled = true;
                        candidate = released = null;
                        invalidateTargets();
                    } else if (!cancelled && action == MotionEvent.ACTION_MOVE) {
                        candidate = findDrop();
                        invalidateTargets();
                    } else if (action == MotionEvent.ACTION_UP) {
                        released = cancelled ? null : findDrop();
                        candidate = null;
                        invalidateTargets();
                    }
                }
                return super.dispatchTouchEvent(event);
            }
        };
        list.setVerticalScrollBarEnabled(false);
        list.setPadding(dp(12), 0, dp(12), 0);
        list.setClipToPadding(false);
        grid = new GridLayoutManager(context, SPANS);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                Entry e = entry(position);
                return e == null ? SPANS : SPANS / e.count;
            }
        });
        list.setLayoutManager(grid);
        // A single owner for geometry and artwork: native item animations
        // must not run underneath the shared snapshot transition.
        list.setItemAnimator(null);
        adapter = null;
        rebuild();
        adapter = new Adapter(entries);
        adapter.setHasStableIds(true);
        list.setAdapter(adapter);
        attachDrawerDrag();
        return list;
    }

    private void attachDrawerDrag() {
        if (drag != null || list == null || destroyed) return;
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {
            @Override public int getDragDirs(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder holder) {
                Entry e = entry(holder.getAdapterPosition());
                return e != null && e.type == ACTIVE ? super.getDragDirs(recycler, holder) : 0;
            }

            // Do not mutate spans while ItemTouchHelper is holding a view.
            // A drop is applied once, after recovery, to the actual row model.
            @Override public boolean onMove(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder from,
                                            @NonNull RecyclerView.ViewHolder to) { return false; }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {}
            @Override public boolean isLongPressDragEnabled() { return false; }

            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int state) {
                super.onSelectedChanged(holder, state);
                if (state != ItemTouchHelper.ACTION_STATE_DRAG || holder == null) return;
                Entry e = entry(holder.getAdapterPosition());
                if (e == null || e.type != ACTIVE) return;
                lifted = holder;
                dragGeneration++;
                dragAccount = currentAccount;
                dragOwner = UserConfig.getInstance(dragAccount).getClientUserId();
                source = e.key();
                startX = touchX;
                startY = touchY;
                candidate = released = null;
                cancelled = false;
                holder.itemView.setAlpha(.86f);
            }

            @Override public void onChildDraw(Canvas canvas, RecyclerView recycler, RecyclerView.ViewHolder holder,
                                              float dx, float dy, int state, boolean active) {
                super.onChildDraw(canvas, recycler, holder, dx, dy, state, active);
                follow.draw(recycler, holder, dx, dy, state, active);
                if (active && holder == lifted && !cancelled) {
                    Drop next = findDrop();
                    if (candidate == null ? next != null : next == null
                            || !java.util.Objects.equals(candidate.target, next.target)
                            || candidate.join != next.join || candidate.before != next.before
                            || candidate.panel != next.panel) {
                        candidate = next;
                        invalidateTargets();
                    }
                }
            }

            @Override public void clearView(@NonNull RecyclerView recycler, @NonNull RecyclerView.ViewHolder holder) {
                follow.clear(holder);
                super.clearView(recycler, holder);
                holder.itemView.setAlpha(1f);
                if (lifted != holder) return;
                final String moved = source;
                final int generation = dragGeneration, account = dragAccount;
                final long owner = dragOwner;
                final Drop drop = cancelled ? null : released;
                candidate = released = null;
                invalidateTargets();
                // Keep the editor locked until the native helper has left its callback.
                recycler.post(() -> {
                    if (destroyed || list != recycler || lifted != holder || generation != dragGeneration) return;
                    lifted = null;
                    source = null;
                    if (drop != null && !cancelled && !editorPaused() && recycler.isAttachedToWindow()
                            && recycler.isShown() && recycler.hasWindowFocus() && currentAccount == account
                            && owner != 0 && UserConfig.getInstance(account).getClientUserId() == owner) {
                        animateChange(moved, () -> {
                            boolean changed = drop.target == null
                                    ? OriGramDrawerLayout.moveToPanel(account, moved, drop.panel)
                                    : OriGramDrawerLayout.move(account, moved, drop.target, drop.join, drop.before);
                            if (changed) rebuild();
                        });
                    }
                    schedulePreviewUpdate();
                });
            }
        });
        drag.attachToRecyclerView(list);
    }

    private void detachDrawerDrag() {
        ItemTouchHelper previous = drag;
        drag = null;
        if (previous != null) previous.attachToRecyclerView(null);
    }

    /** Invalidate pending recovery callbacks before resetting the native drag helper. */
    private void cancelDrawerDrag(boolean reattach) {
        dragGeneration++;
        cancelled = true;
        candidate = released = null;
        RecyclerView.ViewHolder previous = lifted;
        lifted = null;
        source = null;
        if (previous == null) return;
        // Do not reuse a helper that may still hold its native selected item.
        detachDrawerDrag();
        follow.reset();
        ItemTouchHelper.Callback.getDefaultUIUtil().clearView(previous.itemView);
        previous.itemView.setAlpha(1f);
        invalidateTargets();
        if (reattach && list != null && list.isAttachedToWindow() && !destroyed) attachDrawerDrag();
        schedulePreviewUpdate();
    }

    private Drop findDrop() {
        if (list == null || source == null || Math.hypot(touchX - startX, touchY - startY) < dp(14)) return null;
        for (int i = 0; i < list.getChildCount(); i++) {
            View view = list.getChildAt(i);
            Entry e = entry(list.getChildAdapterPosition(view));
            if (e == null || view.getWidth() == 0 || view.getHeight() == 0) continue;
            if (e.type != ACTIVE && e.type != LEFT_HEADING && e.type != RIGHT_HEADING) continue;
            // Use the laid-out cells, not the floating item's translation.
            if (touchX < view.getLeft() || touchX > view.getRight()
                    || touchY < view.getTop() || touchY > view.getBottom()) continue;
            if (e.type == LEFT_HEADING || e.type == RIGHT_HEADING) {
                int side = e.type == LEFT_HEADING ? OriGramDrawerItems.LEFT : OriGramDrawerItems.RIGHT;
                return OriGramDrawerLayout.canMoveToPanel(currentAccount, source, side) ? new Drop(side) : null;
            }
            float y = (touchY - view.getTop()) / view.getHeight();
            boolean join = !OriGramDrawerLayout.isBlock(source) && !OriGramDrawerLayout.isBlock(e.key())
                    && OriGramReorderFollow.isMergeTarget(view, touchX, touchY);
            boolean before = join ? touchX < (view.getLeft() + view.getRight()) / 2f : y < .5f;
            if (join) {
                if (OriGramDrawerLayout.canMove(currentAccount, source, e.key(), true)) return new Drop(e.key(), true, before);
                return null;
            }
            if (OriGramDrawerLayout.canMove(currentAccount, source, e.key(), false)) return new Drop(e.key(), false, before);
            return null;
        }
        return null;
    }

    private void invalidateTargets() {
        if (list == null) return;
        for (int i = 0; i < list.getChildCount(); i++) {
            View view = list.getChildAt(i);
            Entry e = entry(list.getChildAdapterPosition(view));
            if (e != null && (e.type == LEFT_HEADING || e.type == RIGHT_HEADING)) {
                boolean targeted = candidate != null && candidate.target == null
                        && candidate.panel == (e.type == LEFT_HEADING ? OriGramDrawerItems.LEFT : OriGramDrawerItems.RIGHT);
                setHeadingTarget(view, targeted);
            }
            view.invalidate();
        }
    }

    private void setHeadingTarget(View view, boolean targeted) {
        if (view.isSelected() == targeted) return;
        view.setSelected(targeted);
        view.setBackground(targeted ? Theme.createRoundRectDrawable(dp(12),
                Theme.getColor(Theme.key_listSelector, getResourceProvider())) : null);
    }

    private ArrayList<OriGramControlMorph.Tile> captureTiles() {
        RecyclerListView host = list;
        if (host == null || !host.isAttachedToWindow() || !host.isShown()
                || host.getWindowVisibility() != View.VISIBLE || !host.isHardwareAccelerated()
                || android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return null;
        return OriGramControlMorph.capture(host, host, 0, 0,
                Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider()),
                view -> view == host ? OriGramControlMorph.GROUP
                        : view instanceof android.widget.TextView && !(view instanceof OriGramToggleButton)
                        && !(view instanceof OriGramActionButton) ? OriGramControlMorph.ARTWORK
                        : OriGramControlMorph.CAPSULE);
    }

    private void finishMorph() {
        if (morphStart != null) {
            morphStart.removeListener();
            morphStart = null;
        }
        ValueAnimator old = morphAnimator;
        morphAnimator = null;
        if (old != null) old.cancel();
        morph = null;
        if (list != null) list.invalidate();
        schedulePreviewUpdate();
    }

    private void animateChange(String moved, Runnable change) {
        finishMorph();
        final RecyclerListView host = list;
        if (host != null) host.stopScroll();
        ArrayList<OriGramControlMorph.Tile> old = captureTiles();
        if (old == null || old.isEmpty()) {
            change.run();
            return;
        }
        OriGramControlMorph.Motion motion = new OriGramControlMorph.Motion(old);
        if (moved != null) motion.setFlyingKey("morph:drawer:" + moved);
        morph = motion;
        change.run();
        morphStart = OneShotPreDrawListener.add(host, () -> {
            if (morph != motion || list != host) return;
            morphStart = null;
            ArrayList<OriGramControlMorph.Tile> next = captureTiles();
            if (next == null || next.isEmpty() || destroyed) {
                finishMorph();
                return;
            }
            motion.setTarget(next);
            ValueAnimator animator = OriGramControlMorph.animator();
            morphAnimator = animator;
            animator.addUpdateListener(a -> {
                if (morphAnimator != a || morph != motion) return;
                motion.setProgress((Float) a.getAnimatedValue());
                host.invalidate();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (morphAnimator == animation) finishMorph();
                }
            });
            animator.start();
        });
        host.postInvalidateOnAnimation();
    }

    private boolean canAddToPanel(int account, long owner, int panel) {
        return !destroyed && lifted == null && currentAccount == account
                && UserConfig.getInstance(account).getClientUserId() == owner
                && (OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT) == (panel != OriGramDrawerItems.BOTH);
    }

    private void chooseProfileAppearance(View anchor) {
        if (destroyed || lifted != null) return;
        final int account = currentAccount;
        final long owner = UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return;
        ItemOptions options = ItemOptions.makeOptions(menuOwner(), anchor);
        for (boolean compact : new boolean[]{false, true}) {
            options.addChecked(OriGramDrawerItems.compactProfile() == compact,
                    getString(compact ? R.string.OriGramDrawerProfileCompact : R.string.OriGramDrawerProfileLarge), () -> {
                        if (destroyed || lifted != null || currentAccount != account
                                || UserConfig.getInstance(account).getClientUserId() != owner
                                || OriGramDrawerItems.compactProfile() == compact) return;
                        animateChange(null, () -> {
                            OriGramDrawerItems.setCompactProfile(compact);
                            rebuild();
                        });
                    });
        }
        options.addGap();
        options.addChecked(OriGramDrawerItems.profileSurface(), ogText("drawer_profile_surface"), () -> {
            if (destroyed || lifted != null || currentAccount != account
                    || UserConfig.getInstance(account).getClientUserId() != owner) return;
            animateChange(null, () -> {
                OriGramDrawerItems.setProfileSurface(!OriGramDrawerItems.profileSurface());
                rebuild();
            });
        });
        if (OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT) {
            options.addGap();
            for (int side : new int[]{OriGramDrawerItems.LEFT, OriGramDrawerItems.RIGHT}) {
                options.addChecked(OriGramDrawerItems.profileSide() == side,
                        getString(side == OriGramDrawerItems.LEFT
                                ? R.string.OriGramDrawerLeftPanel : R.string.OriGramDrawerRightPanel), () -> {
                            if (destroyed || lifted != null || currentAccount != account
                                    || UserConfig.getInstance(account).getClientUserId() != owner
                                    || OriGramDrawerItems.side() != OriGramDrawerItems.SPLIT
                                    || OriGramDrawerItems.profileSide() == side) return;
                            animateChange(null, () -> {
                                OriGramDrawerItems.setProfileSide(side);
                                rebuild();
                            });
                        });
            }
        }
        options.show();
    }

    private void chooseItem(View anchor, int panel) {
        if (lifted != null || destroyed || !canAddItem()) return;
        final int account = currentAccount;
        final long owner = UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return;
        // The native popup has an actual scroll container for long action lists.
        ItemOptions options = ItemOptions.makeOptions(menuOwner(), anchor, false, false);
        boolean hasChat = OriGramDrawerChats.pinned(account).size() < OriGramDrawerChats.MAX_PINNED;
        boolean hasBlocks = hasDisabledBlocks();
        boolean hasActions = false;
        boolean dark = Theme.isCurrentThemeDark();
        if (hasChat) {
            options.add(R.drawable.msg_contacts, getString(R.string.OriGramDrawerAddChat), () -> {
                if (canAddToPanel(account, owner, panel)) choosePinnedChat(panel);
            });
        }
        if (hasBlocks) {
            if (hasChat) options.addGap();
            for (String key : BLOCK_KEYS) {
                if (OriGramDrawerLayout.blockLimit(account, key) != 0) continue;
                int icon = OriGramDrawerLayout.RECENT.equals(key) ? R.drawable.msg_contacts
                        : OriGramDrawerLayout.DRAFTS.equals(key) ? R.drawable.filled_fab_compose_32
                        : R.drawable.msg_markread;
                options.add(icon, getString(OriGramDrawerLayout.blockTitle(key)), () -> {
                    if (!canAddToPanel(account, owner, panel)
                            || OriGramDrawerLayout.blockLimit(account, key) != 0) return;
                    animateChange(key, () -> {
                        OriGramDrawerLayout.setBlockLimit(account, key, 5);
                        OriGramDrawerLayout.appendToPanel(account, java.util.Collections.singletonList(key), panel);
                        rebuild();
                    });
                });
            }
        }
        for (OriGramDrawerItems.Item item : OriGramDrawerItems.order()) {
            if (OriGramDrawerItems.isVisible(item)) continue;
            if (!hasActions && (hasChat || hasBlocks)) options.addGap();
            hasActions = true;
            options.add(item.icon(dark), getString(item.label(dark)), () -> {
                if (!canAddToPanel(account, owner, panel) || OriGramDrawerItems.isVisible(item)) return;
                animateChange(item.key, () -> {
                    OriGramDrawerItems.setVisible(item, true);
                    OriGramDrawerLayout.appendToPanel(account, java.util.Collections.singletonList(item.key), panel);
                    rebuild();
                });
            });
        }
        options.show();
    }

    private void choosePinnedChat(int panel) {
        if (lifted != null || destroyed || OriGramDrawerChats.pinned(currentAccount).size() >= OriGramDrawerChats.MAX_PINNED) return;
        final int account = currentAccount;
        final long owner = org.telegram.messenger.UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return;
        android.os.Bundle args = new android.os.Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("oriGramDrawerPeerSelection", true);
        args.putBoolean("checkCanWrite", false);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
        args.putString("oriGramAvatarSelectionTitle", getString(R.string.OriGramDrawerAddChat));
        DialogsActivity picker = new DialogsActivity(args);
        picker.setCurrentAccount(account);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (destroyed || currentAccount != account
                    || org.telegram.messenger.UserConfig.getInstance(account).getClientUserId() != owner) return false;
            ArrayList<String> added = new ArrayList<>();
            for (org.telegram.messenger.MessagesStorage.TopicKey key : dids) {
                if (key.topicId == 0 && OriGramDrawerChats.pin(account, key.dialogId))
                    added.add(OriGramDrawerLayout.chatKey(key.dialogId));
            }
            if (added.isEmpty()) return false;
            OriGramDrawerLayout.appendToPanel(account, added, panel);
            OriGramDrawerLayout.persist(account);
            rebuild();
            fragment.finishFragment();
            return true;
        });
        menuOwner().presentFragment(picker);
    }

    private void setVisible(OriGramDrawerItems.Item item, boolean visible) {
        if (lifted != null || destroyed || OriGramDrawerItems.isVisible(item) == visible) return;
        animateChange(item.key, () -> {
            OriGramDrawerItems.setVisible(item, visible);
            rebuild();
        });
    }

    private boolean previewOwnerIsCurrent() {
        return previewObservedAccount == currentAccount && previewOwner != 0
                && previewOwner == UserConfig.getInstance(currentAccount).getClientUserId();
    }

    private void schedulePreviewUpdate() {
        if (destroyed || !previewOwnerIsCurrent() || list == null || lifted != null || morph != null
                || previewUpdateQueued || !previewStatePending && (!previewDraftPending || previewDraftLoading)) return;
        previewUpdateQueued = true;
        AndroidUtilities.runOnUIThread(previewUpdate, 120L);
    }

    private void refreshPreviewDrafts() {
        previewDraftPending = true;
        previewStatePending = true;
        schedulePreviewUpdate();
    }

    private void loadPreviewDrafts() {
        if (!OriGramDrawerItems.draftIndicator() || OriGramDrawerChats.pinned(currentAccount).isEmpty()) {
            previewDraftIds = java.util.Collections.emptySet();
            return;
        }
        final int generation = ++previewDraftGeneration;
        final int account = currentAccount;
        final long owner = previewOwner;
        previewDraftLoading = true;
        OriGramDrawerChats.loadPreviewDraftDialogs(account, ids -> {
            if (destroyed || generation != previewDraftGeneration || !previewOwnerIsCurrent()
                    || account != currentAccount || owner != previewOwner) return;
            previewDraftLoading = false;
            previewDraftIds = OriGramDrawerItems.draftIndicator() ? ids : java.util.Collections.emptySet();
            previewStatePending = true;
            schedulePreviewUpdate();
        });
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (account != previewObservedAccount || !previewOwnerIsCurrent() || destroyed) return;
        if (id == NotificationCenter.newDraftReceived || id == NotificationCenter.oriGramDraftInventoryChanged) {
            if (OriGramDrawerItems.draftIndicator()) previewDraftPending = true;
        }
        previewStatePending = true;
        schedulePreviewUpdate();
    }

    private void stopPreviewUpdates() {
        previewDraftGeneration++;
        AndroidUtilities.cancelRunOnUIThread(previewUpdate);
        previewUpdateQueued = previewDraftLoading = previewDraftPending = previewStatePending = false;
        if (previewObservedAccount >= 0) {
            for (int event : PREVIEW_EVENTS)
                NotificationCenter.getInstance(previewObservedAccount).removeObserver(this, event);
            previewObservedAccount = -1;
        }
        previewOwner = 0;
        previewDraftIds = java.util.Collections.emptySet();
    }

    @Override public void onResume() {
        super.onResume();
        startEditorUpdates();
    }

    private void startEditorUpdates() {
        stopPreviewUpdates();
        if (destroyed) return;
        if (list != null && list.isAttachedToWindow()) attachDrawerDrag();
        previewOwner = UserConfig.getInstance(currentAccount).getClientUserId();
        if (previewOwner == 0) return;
        previewObservedAccount = currentAccount;
        for (int event : PREVIEW_EVENTS)
            NotificationCenter.getInstance(currentAccount).addObserver(this, event);
        refreshPreviewDrafts();
    }

    private void disposeEditorUpdates() {
        destroyed = true;
        stopPreviewUpdates();
        finishMorph();
        cancelDrawerDrag(false);
        detachDrawerDrag();
        follow.reset();
    }

    private void pauseEditorUpdates() {
        stopPreviewUpdates();
        cancelDrawerDrag(false);
        finishMorph();
    }

    @Override public void onPause() {
        pauseEditorUpdates();
        super.onPause();
    }

    @Override public void onFragmentDestroy() {
        standaloneResetMenu.dispose();
        disposeEditorUpdates();
        super.onFragmentDestroy();
    }

    private final class ActionRow extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LinearLayout content;
        private View previewLabel;
        String key;

        ActionRow(Context context) {
            super(context);
            setPadding(dp(2), dp(2), dp(2), dp(2));
            content = new LinearLayout(context);
            content.setBackground(Theme.createRoundRectDrawable(dp(16),
                    OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider())));
            addView(content, new FrameLayout.LayoutParams(-1, -1));
        }

        void refreshPreviewDraft() {
            OriGramDrawerChats.applyPreviewDraftState(previewLabel, previewDraftIds);
        }

        void bind(Entry e, RecyclerView.ViewHolder holder) {
            key = e.key();
            setTag("morph:drawer:" + key);
            OriGramDrawerItems.Item item = e.item;
            boolean compact = e.count > 1;
            boolean dark = Theme.isCurrentThemeDark();
            content.removeAllViews();
            content.setOrientation(compact ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            content.setGravity(Gravity.CENTER);
            View label = e.blockKey != null
                    ? OriGramDrawerContent.createCell(getContext(), getResourceProvider(),
                            OriGramDrawerLayout.RECENT.equals(e.blockKey) ? R.drawable.msg_contacts
                                    : OriGramDrawerLayout.DRAFTS.equals(e.blockKey) ? R.drawable.filled_fab_compose_32
                                    : R.drawable.msg_markread,
                            getString(OriGramDrawerLayout.blockTitle(e.blockKey)) + " · "
                                    + org.telegram.messenger.LocaleController.formatString(
                                    R.string.OriGramDrawerBlockMaximum, OriGramDrawerLayout.blockLimit(currentAccount, e.blockKey)), false, null)
                    : item != null ? OriGramDrawerContent.createCell(getContext(), getResourceProvider(),
                    item.icon(dark), getString(item.label(dark)), compact, null)
                    : OriGramDrawerChats.createCell(getContext(), getResourceProvider(), currentAccount,
                            e.dialogId, compact, null);
            if (label == null) {
                label = OriGramDrawerContent.createCell(getContext(), getResourceProvider(), R.drawable.msg_contacts,
                        getString(R.string.OriGramDrawerUnavailableChat), compact, null);
            }
            previewLabel = label;
            refreshPreviewDraft();
            View.OnLongClickListener hold = v -> {
                if (drag == null || lifted != null || destroyed || editorPaused() || list == null
                        || !list.isAttachedToWindow() || !list.hasWindowFocus()
                        || holder.getAdapterPosition() == RecyclerView.NO_POSITION) return false;
                drag.startDrag(holder);
                return lifted == holder;
            };
            if (e.blockKey != null || OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT) {
                label.setOnClickListener(v -> {
                    if (lifted != null || destroyed || holder.getAdapterPosition() == RecyclerView.NO_POSITION) return;
                    ItemOptions options = ItemOptions.makeOptions(menuOwner(), v);
                    if (e.blockKey != null) {
                        for (int limit : new int[]{3, 5, 10}) {
                            options.addChecked(OriGramDrawerLayout.blockLimit(currentAccount, e.blockKey) == limit,
                                    org.telegram.messenger.LocaleController.formatString(R.string.OriGramDrawerBlockMaximum, limit),
                                    () -> {
                                        if (destroyed || lifted != null
                                                || OriGramDrawerLayout.blockLimit(currentAccount, e.blockKey) == 0
                                                || OriGramDrawerLayout.blockLimit(currentAccount, e.blockKey) == limit) return;
                                        animateChange(e.key(), () -> {
                                            OriGramDrawerLayout.setBlockLimit(currentAccount, e.blockKey, limit);
                                            rebuild();
                                        });
                                    });
                        }
                    }
                    if (OriGramDrawerItems.side() == OriGramDrawerItems.SPLIT) {
                        if (e.blockKey != null) options.addGap();
                        int current = OriGramDrawerLayout.panelFor(currentAccount, e.key());
                        for (int side : new int[]{OriGramDrawerItems.LEFT, OriGramDrawerItems.RIGHT}) {
                            options.addChecked(current == side,
                                    getString(side == OriGramDrawerItems.LEFT ? R.string.OriGramDrawerLeftPanel : R.string.OriGramDrawerRightPanel),
                                    () -> {
                                        if (destroyed || lifted != null || side == OriGramDrawerLayout.panelFor(currentAccount, e.key())) return;
                                        animateChange(e.key(), () -> {
                                            if (OriGramDrawerLayout.moveToPanel(currentAccount, e.key(), side)) rebuild();
                                        });
                                    });
                        }
                    }
                    options.show();
                });
            }
            label.setOnLongClickListener(hold);
            label.setFocusable(true);
            setOnLongClickListener(hold);
            content.addView(label, compact ? new LinearLayout.LayoutParams(-1, 0, 1f)
                    : new LinearLayout.LayoutParams(0, -1, 1f));
            ImageView remove = new ImageView(getContext());
            remove.setImageResource(R.drawable.origram_menu_close);
            remove.setColorFilter(Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
            remove.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            remove.setPadding(dp(5), dp(5), dp(5), dp(5));
            remove.setContentDescription(getString(R.string.OriGramDrawerHideAction) + ": " + label.getContentDescription());
            remove.setOnClickListener(v -> {
                if (lifted != null || destroyed) return;
                if (e.blockKey != null) {
                    animateChange(e.key(), () -> {
                        OriGramDrawerLayout.setBlockLimit(currentAccount, e.blockKey, 0);
                        rebuild();
                    });
                } else if (e.item != null) setVisible(e.item, false);
                else animateChange(e.key(), () -> {
                    OriGramDrawerLayout.setPanel(currentAccount, e.key(), OriGramDrawerItems.RIGHT);
                    OriGramDrawerChats.unpin(currentAccount, e.dialogId);
                    OriGramDrawerLayout.persist(currentAccount);
                    rebuild();
                });
            });
            remove.setFocusable(true);
            ImageView grip = new ImageView(getContext());
            grip.setPadding(dp(5), dp(5), dp(5), dp(5));
            OriGramReorderFollow.bindHandle(grip,
                    Theme.getColor(Theme.key_dialogTextGray2, getResourceProvider()),
                    "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language())
                            ? "Изменить порядок" : "Reorder",
                    () -> hold.onLongClick(grip));
            if (compact) {
                LinearLayout footer = new LinearLayout(getContext());
                footer.setOrientation(LinearLayout.HORIZONTAL);
                footer.setGravity(Gravity.CENTER);
                footer.addView(grip, new LinearLayout.LayoutParams(0, -1, 1f));
                footer.addView(remove, new LinearLayout.LayoutParams(0, -1, 1f));
                content.addView(footer, new LinearLayout.LayoutParams(-1, dp(28)));
            } else {
                // Keep the action's original leading icon. Editing affordances
                // occupy their own trailing area and never overlay the label.
                content.addView(grip, new LinearLayout.LayoutParams(dp(32), -1));
                content.addView(remove, new LinearLayout.LayoutParams(dp(36), -1));
            }
            ViewGroup.LayoutParams lp = getLayoutParams();
            int height = dp(OriGramDrawerContent.cellHeightDp(compact) + (compact ? 32 : 4));
            if (lp.height != height) {
                lp.height = height;
                setLayoutParams(lp);
            }
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            Drop drop = candidate;
            if (drop == null || !drop.join || drop.target == null || !drop.target.equals(key) || key.equals(source)) return;
            OriGramReorderFollow.drawDropOutline(canvas, paint, this,
                    Theme.getColor(Theme.key_featuredStickers_addButton, getResourceProvider()), dp(2), dp(14));
        }
    }

    /** Schematic, theme-aware sample; never contains actual chat content. */
    private final class ScrimSample extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator appearanceAnimator;
        private int dimAlpha = -1;
        private float widthDp = -1f, radiusDp = -1f;
        private float profileCompact = -1f, rowHeightDp = -1f, rowGapDp = -1f;

        ScrimSample(Context context) {
            super(context);
            setMinimumHeight(dp(176));
            setClipToOutline(true);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        void bind() {
            setBackground(Theme.createRoundRectDrawable(dp(18),
                    Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider())));
            int mode = OriGramDrawerItems.scrimMode();
            setContentDescription(ogText("drawer_scrim_preview") + " · " + ogText(
                    mode == 0 ? "drawer_scrim_none" : mode == 2 ? "drawer_scrim_strong" : "drawer_scrim_default")
                    + " · " + ogText("drawer_width") + " " + OriGramDrawerItems.preferredWidthDp() + " dp"
                    + " · " + ogText("drawer_corners") + " " + OriGramDrawerItems.cornerRadiusDp() + " dp"
                    + " · " + getString(OriGramDrawerItems.compactProfile() ? R.string.OriGramDrawerProfileCompact : R.string.OriGramDrawerProfileLarge)
                    + " · " + OriGramDrawerContent.cellHeightDp(false) + " dp");
            final int targetAlpha = android.graphics.Color.alpha(OriGramDrawerItems.scrimColor());
            final float targetWidth = OriGramDrawerItems.preferredWidthDp();
            final float targetRadius = OriGramDrawerItems.cornerRadiusDp();
            final float targetCompact = OriGramDrawerItems.compactProfile() ? 1f : 0f;
            final float targetRowHeight = OriGramDrawerContent.cellHeightDp(false);
            final float targetRowGap = OriGramDrawerItems.cellSurfaces() ? 4f : 0f;
            cancelAppearanceAnimation();
            if (dimAlpha < 0 || widthDp < 0 || radiusDp < 0 || profileCompact < 0 || rowHeightDp < 0 || rowGapDp < 0 || !isAttachedToWindow()
                    || android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
                dimAlpha = targetAlpha;
                widthDp = targetWidth;
                radiusDp = targetRadius;
                profileCompact = targetCompact;
                rowHeightDp = targetRowHeight;
                rowGapDp = targetRowGap;
            } else if (dimAlpha != targetAlpha || widthDp != targetWidth || radiusDp != targetRadius
                    || profileCompact != targetCompact || rowHeightDp != targetRowHeight || rowGapDp != targetRowGap) {
                final int startAlpha = dimAlpha;
                final float startWidth = widthDp;
                final float startRadius = radiusDp;
                final float startCompact = profileCompact, startRowHeight = rowHeightDp, startRowGap = rowGapDp;
                appearanceAnimator = ValueAnimator.ofFloat(0f, 1f);
                appearanceAnimator.setDuration(180);
                appearanceAnimator.addUpdateListener(a -> {
                    float progress = (Float) a.getAnimatedValue();
                    dimAlpha = Math.round(startAlpha + (targetAlpha - startAlpha) * progress);
                    widthDp = startWidth + (targetWidth - startWidth) * progress;
                    radiusDp = startRadius + (targetRadius - startRadius) * progress;
                    profileCompact = startCompact + (targetCompact - startCompact) * progress;
                    rowHeightDp = startRowHeight + (targetRowHeight - startRowHeight) * progress;
                    rowGapDp = startRowGap + (targetRowGap - startRowGap) * progress;
                    invalidate();
                });
                appearanceAnimator.start();
            }
            invalidate();
        }

        private void cancelAppearanceAnimation() {
            if (appearanceAnimator != null) {
                appearanceAnimator.cancel();
                appearanceAnimator = null;
            }
        }

        private void rounded(Canvas canvas, float left, float top, float right, float bottom, float radius, int color) {
            if (right <= left || bottom <= top) return;
            paint.setColor(color);
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int surface = Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider());
            int gray = Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider());
            int ink = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
            int soft = Theme.multAlpha(ink, .14f);
            int faint = Theme.multAlpha(ink, .08f);
            for (int i = 0; i < 6; i++) {
                float y = dp(12 + i * 30);
                rounded(canvas, dp(12), y, dp(34), y + dp(22), dp(11), soft);
                rounded(canvas, dp(42), y + dp(3), w - dp(22), y + dp(8), dp(3), soft);
                rounded(canvas, dp(42), y + dp(13), w * .74f, y + dp(17), dp(2), faint);
            }
            canvas.drawColor((Math.max(0, dimAlpha) << 24));
            int side = OriGramDrawerItems.side();
            boolean right = side == OriGramDrawerItems.RIGHT
                    || side == OriGramDrawerItems.SPLIT && OriGramDrawerItems.profileSide() == OriGramDrawerItems.RIGHT;
            View root = menuOwner().getFragmentView();
            int hostWidth = root == null ? 0 : root.getWidth();
            if (hostWidth <= 0) hostWidth = dp(400);
            float shownWidth = widthDp >= 0 ? widthDp : OriGramDrawerItems.preferredWidthDp();
            float panelWidth = w * org.telegram.ui.Components.OriGramDrawer.resolvePanelWidthPx(hostWidth, shownWidth) / hostWidth;
            if (panelWidth <= 0) return;
            float x = right ? w - panelWidth : 0;
            int panelSave = canvas.save();
            canvas.clipRect(x, 0, x + panelWidth, h);
            float shownRadius = radiusDp >= 0 ? radiusDp : OriGramDrawerItems.cornerRadiusDp();
            float radius = Math.min(Math.min(panelWidth, h) / 2f, dp(shownRadius / 2f));
            rounded(canvas, x, 0, x + panelWidth, h, radius, surface);
            // Square only the edge attached to the screen.
            paint.setColor(surface);
            if (radius > 0) canvas.drawRect(right ? w - radius : 0, 0, right ? w : radius, h, paint);
            float left = x + dp(8), end = x + panelWidth - dp(8);
            float compact = profileCompact >= 0 ? profileCompact : (OriGramDrawerItems.compactProfile() ? 1f : 0f);
            float profileTop = dp(8), profileHeight = dp(70) - dp(32) * compact;
            float center = (left + end) / 2f;
            float avatarSize = dp(30) - dp(10) * compact;
            float avatarX = center - avatarSize / 2f;
            avatarX += (left + dp(7) - avatarX) * compact;
            float avatarY = profileTop + dp(9);
            if (OriGramDrawerItems.profileSurface())
                rounded(canvas, left, profileTop, end, profileTop + profileHeight, dp(9), gray);
            rounded(canvas, avatarX, avatarY, avatarX + avatarSize, avatarY + avatarSize, avatarSize / 2f, soft);
            float nameWidth = Math.max(0, end - left) * .46f;
            float nameX = center - nameWidth / 2f;
            nameX += (left + dp(34) - nameX) * compact;
            float nameY = profileTop + dp(48) - dp(32) * compact;
            rounded(canvas, nameX, nameY, Math.min(end - dp(5), nameX + nameWidth), nameY + dp(6), dp(3), soft);
            float rowHeight = dp(rowHeightDp >= 0 ? rowHeightDp / 2f : OriGramDrawerContent.cellHeightDp(false) / 2f);
            float rowGap = dp(rowGapDp >= 0 ? rowGapDp / 2f : (OriGramDrawerItems.cellSurfaces() ? 2f : 0f));
            float firstRow = profileTop + profileHeight + dp(5);
            for (int i = 0; i < 5; i++) {
                float y = firstRow + i * (rowHeight + rowGap);
                if (y >= h) break;
                if (OriGramDrawerItems.cellSurfaces())
                    rounded(canvas, left, y, end, y + rowHeight, dp(9), gray);
                float midY = y + rowHeight / 2f;
                rounded(canvas, left + dp(7), midY - dp(5), left + dp(18), midY + dp(5), dp(4), soft);
                rounded(canvas, left + dp(25), midY - dp(2), end - dp(12), midY + dp(3), dp(3), soft);
            }
            canvas.restoreToCount(panelSave);
        }

        @Override protected void onDetachedFromWindow() {
            cancelAppearanceAnimation();
            dimAlpha = android.graphics.Color.alpha(OriGramDrawerItems.scrimColor());
            widthDp = OriGramDrawerItems.preferredWidthDp();
            radiusDp = OriGramDrawerItems.cornerRadiusDp();
            profileCompact = OriGramDrawerItems.compactProfile() ? 1f : 0f;
            rowHeightDp = OriGramDrawerContent.cellHeightDp(false);
            rowGapDp = OriGramDrawerItems.cellSurfaces() ? 4f : 0f;
            super.onDetachedFromWindow();
        }
    }

    private Runnable resetForType(int type) {
        switch (type) {
            case CAPTIONS: return () -> OriGramDrawerItems.setHorizontalCaptions(false);
            case CELL_SURFACES: return () -> OriGramDrawerItems.setCellSurfaces(false);
            case TALL_CELLS: return () -> OriGramDrawerItems.setTallCells(false);
            case SCRIM: return () -> OriGramDrawerItems.setScrimMode(1);
            case WIDTH: return () -> OriGramDrawerItems.setWidthMode(1);
            case CORNERS: return () -> OriGramDrawerItems.setCornersMode(1);
            case SIDE: return () -> OriGramDrawerItems.setSide(OriGramDrawerItems.LEFT);
            case EDGE: return () -> OriGramDrawerItems.setEdgeGesture(false);
            case INDICATORS: return () -> {
                OriGramDrawerItems.setUnreadBadges(true);
                OriGramDrawerItems.setMuteIndicator(true);
                OriGramDrawerItems.setDraftIndicator(true);
            };
            case REMEMBER_SECTIONS: return () -> OriGramDrawerLayout.setRememberCollapsedSections(currentAccount, false);
            default: return null;
        }
    }

    private void resetAll() {
        if (lifted != null || destroyed) return;
        animateChange(null, () -> {
            OriGramDrawerItems.reset();
            OriGramDrawerChats.setLimit(currentAccount, 0);
            OriGramDrawerChats.setUnreadLimit(currentAccount, 0);
            OriGramDrawerChats.setDraftLimit(currentAccount, 0);
            OriGramDrawerChats.resetPinned(currentAccount);
            OriGramDrawerLayout.reset(currentAccount);
            rebuild();
        });
        refreshPreviewDrafts();
    }

    private final class Adapter extends RecyclerListView.SelectionAdapter {
        final ArrayList<Entry> rows;
        Adapter(ArrayList<Entry> rows) { this.rows = rows; }
        @Override public int getItemCount() { return rows.size(); }
        @Override public int getItemViewType(int position) { return rows.get(position).type; }
        @Override public long getItemId(int position) {
            Entry e = rows.get(position);
            if (e.blockKey != null) return OriGramDrawerLayout.RECENT.equals(e.blockKey) ? -100L
                    : OriGramDrawerLayout.DRAFTS.equals(e.blockKey) ? -102L : -101L;
            if (e.dialogId != 0) return Long.MIN_VALUE ^ e.dialogId;
            return e.item != null ? e.item.ordinal() + 1L : -1L - e.type;
        }
        @Override public boolean isEnabled(RecyclerView.ViewHolder holder) {
            // RecyclerListView applies this value to the actual child view.
            // Interactive controls own their pressed state and must remain enabled.
            View view = holder.itemView;
            return view instanceof OriGramActionButton || view instanceof OriGramToggleButton
                    || view instanceof org.telegram.ui.Components.OriGramDropdown;
        }

        private void notifyScrimSampleChanged() {
            if (this == controlsAdapter && inlineControls != null) {
                ((ScrimSample) inlineControl(SCRIM_SAMPLE)).bind();
                return;
            }
            for (int position = 0; position < rows.size(); position++) {
                if (rows.get(position).type == SCRIM_SAMPLE) {
                    notifyItemChanged(position);
                    break;
                }
            }
        }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            Context context = parent.getContext();
            View view;
            if (type == ACTIVE) view = new ActionRow(context);
            else if (type == LEFT_HEADING || type == RIGHT_HEADING || type == SIDE_HINT)
                view = OriGramSettingsCapsules.heading(context, getResourceProvider(),
                        getString(type == LEFT_HEADING ? R.string.OriGramDrawerLeftPanel
                                : type == RIGHT_HEADING ? R.string.OriGramDrawerRightPanel
                                : R.string.OriGramDrawerMoveHint));
            else if (type == ADD_ITEM || type == ADD_ITEM_LEFT || type == ADD_ITEM_RIGHT) {
                int panel = type == ADD_ITEM_LEFT ? OriGramDrawerItems.LEFT
                        : type == ADD_ITEM_RIGHT ? OriGramDrawerItems.RIGHT : OriGramDrawerItems.BOTH;
                OriGramActionButton add = new OriGramActionButton(context, getResourceProvider(),
                        OriGramActionButton.Kind.ACTION, getString(R.string.OriGramDrawerAddItem));
                add.setOnClickListener(v -> chooseItem(v, panel));
                view = add;
            }
            else if (type == SIDE) {
                view = new org.telegram.ui.Components.OriGramDropdown(context, getResourceProvider(),
                        getString(R.string.OriGramDrawerSide), new String[]{
                        getString(R.string.OriGramDrawerLeft), getString(R.string.OriGramDrawerRight),
                        getString(R.string.OriGramDrawerBoth), getString(R.string.OriGramDrawerSplit)},
                        i -> OriGramDrawerItems.side() == i, i -> {
                            if (lifted != null || destroyed || OriGramDrawerItems.side() == i) return;
                            animateChange(null, () -> {
                                OriGramDrawerItems.setSide(i);
                                rebuild();
                            });
                        }, false, null);
            } else if (type == APPEARANCE_GROUP) {
                OriGramActionButton group = new OriGramActionButton(context, getResourceProvider(),
                        OriGramActionButton.Kind.EXPAND, ogText("drawer_appearance_group"));
                group.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    if (inlineOwner != null) {
                        appearanceExpanded = !appearanceExpanded;
                        group.setExpanded(appearanceExpanded);
                        if (appearanceDependency != null) appearanceDependency.setExpanded(appearanceExpanded, true);
                    } else {
                        animateChange(null, () -> {
                            appearanceExpanded = !appearanceExpanded;
                            rebuild();
                        });
                    }
                });
                view = group;
            } else if (type == SCRIM_SAMPLE) {
                view = new ScrimSample(context);
            } else if (type == SCRIM) {
                view = new org.telegram.ui.Components.OriGramDropdown(context, getResourceProvider(),
                        ogText("drawer_scrim"), new String[]{ogText("drawer_scrim_none"),
                        ogText("drawer_scrim_default"), ogText("drawer_scrim_strong")},
                        i -> OriGramDrawerItems.scrimMode() == i, i -> {
                            if (lifted != null || destroyed || OriGramDrawerItems.scrimMode() == i) return;
                            OriGramDrawerItems.setScrimMode(i);
                            notifyScrimSampleChanged();
                        }, false, null);
            } else if (type == WIDTH) {
                view = new org.telegram.ui.Components.OriGramDropdown(context, getResourceProvider(),
                        ogText("drawer_width"), new String[]{ogText("drawer_width_narrow"),
                        ogText("drawer_width_default"), ogText("drawer_width_wide")},
                        i -> OriGramDrawerItems.widthMode() == i, i -> {
                            if (lifted != null || destroyed || OriGramDrawerItems.widthMode() == i) return;
                            OriGramDrawerItems.setWidthMode(i);
                            notifyScrimSampleChanged();
                        }, false, null);
            } else if (type == CORNERS) {
                view = new org.telegram.ui.Components.OriGramDropdown(context, getResourceProvider(),
                        ogText("drawer_corners"), new String[]{ogText("drawer_corners_square"),
                        ogText("drawer_corners_default"), ogText("drawer_corners_round")},
                        i -> OriGramDrawerItems.cornersMode() == i, i -> {
                            if (lifted != null || destroyed || OriGramDrawerItems.cornersMode() == i) return;
                            OriGramDrawerItems.setCornersMode(i);
                            notifyScrimSampleChanged();
                        }, false, null);
            } else if (type == PROFILE_SAMPLE) {
                LinearLayout sample = new LinearLayout(context);
                sample.setOrientation(LinearLayout.VERTICAL);
                sample.setGravity(Gravity.CENTER_HORIZONTAL);
                view = sample;
            } else if (type == INDICATORS) {
                view = new org.telegram.ui.Components.OriGramDropdown(context, getResourceProvider(),
                        getString(R.string.OriGramDrawerIndicators), new String[]{
                        getString(R.string.OriGramDrawerUnreadIndicator),
                        getString(R.string.OriGramDrawerMuteIndicator),
                        getString(R.string.OriGramDrawerDraftIndicator)},
                        i -> i == 0 ? OriGramDrawerItems.unreadBadges()
                                : i == 1 ? OriGramDrawerItems.muteIndicator() : OriGramDrawerItems.draftIndicator(),
                        i -> {
                            if (lifted != null || destroyed) return;
                            animateChange(null, () -> {
                                if (i == 0) OriGramDrawerItems.setUnreadBadges(!OriGramDrawerItems.unreadBadges());
                                else if (i == 1) OriGramDrawerItems.setMuteIndicator(!OriGramDrawerItems.muteIndicator());
                                else OriGramDrawerItems.setDraftIndicator(!OriGramDrawerItems.draftIndicator());
                                rebuild();
                            });
                            if (i == 2) refreshPreviewDrafts();
                        }, true, null);
            } else if (type == CLEAR_HISTORY) {
                OriGramActionButton clear = new OriGramActionButton(context, getResourceProvider(),
                        OriGramActionButton.Kind.ACTION, getString(R.string.OriGramDrawerClearHistory));
                clear.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    ItemOptions.makeOptions(menuOwner(), v)
                            .add(0, getString(R.string.OriGramDrawerClearHistory), true, () -> {
                                if (lifted != null || destroyed) return;
                                animateChange(null, () -> {
                                    OriGramDrawerChats.clearHistory(currentAccount);
                                    rebuild();
                                });
                            }).show();
                });
                view = clear;
            } else if (type == CAPTIONS || type == EDGE || type == REMEMBER_SECTIONS || type == CELL_SURFACES || type == TALL_CELLS) {
                OriGramToggleButton toggle = new OriGramToggleButton(context, getResourceProvider(),
                        type == CAPTIONS ? getString(R.string.OriGramDrawerHorizontalCaptions)
                                : type == EDGE ? getString(R.string.OriGramDrawerEdgeGesture)
                                : type == REMEMBER_SECTIONS ? getString(R.string.OriGramDrawerRememberSections)
                                : type == CELL_SURFACES ? ogText("drawer_cell_surfaces")
                                : ogText("drawer_tall_cells"));
                view = toggle;
            } else {
                OriGramActionButton reset = new OriGramActionButton(context, getResourceProvider(),
                        OriGramActionButton.Kind.ACTION, getString(R.string.ThemeResetToDefaults));
                reset.setOnClickListener(v -> resetAll());
                view = reset;
            }
            if (view instanceof org.telegram.ui.Components.OriGramDropdown) {
                org.telegram.ui.Components.OriGramDropdown dropdown = (org.telegram.ui.Components.OriGramDropdown) view;
                if (inlineOwner != null) dropdown.setStandaloneOverlay(inlineOverlay);
                if (type == SIDE) dropdown.setLabelIcon(R.drawable.origram_filter_custom);
                else if (type == INDICATORS) dropdown.setLabelIcon(R.drawable.msg2_notifications);
                else if (type == SCRIM) dropdown.setLabelIcon(R.drawable.msg_theme);
                else if (type == WIDTH) dropdown.setLabelIcon(R.drawable.ori_native_resize);
                else if (type == CORNERS) dropdown.setLabelIcon(R.drawable.origram_control_roundness);
            } else if (view instanceof OriGramToggleButton) {
                OriGramToggleButton toggle = (OriGramToggleButton) view;
                if (type == CAPTIONS) toggle.setLabelIcon(R.drawable.origram_control_text);
                else if (type == EDGE) toggle.setLabelIcon(R.drawable.origram_control_list);
                else if (type == REMEMBER_SECTIONS) toggle.setLabelIcon(R.drawable.msg_archive);
                else if (type == CELL_SURFACES) toggle.setLabelIcon(R.drawable.msg_customize);
                else if (type == TALL_CELLS) toggle.setLabelIcon(R.drawable.ori_native_resize);
            }
            Runnable settingReset = resetForType(type);
            if (settingReset != null) {
                Runnable action = () -> {
                    if (lifted != null || destroyed) return;
                    animateChange(null, () -> {
                        settingReset.run();
                        rebuild();
                    });
                    refreshPreviewDrafts();
                };
                if (inlineEditor != null && rows == settingsEntries) {
                    inlineEditor.registerReset(view, action);
                } else if (inlineOwner == null && fragmentView instanceof FrameLayout) {
                    standaloneResetMenu.bindControl((FrameLayout) fragmentView, view,
                            getResourceProvider(), action, OriGramDrawerSettingsActivity.this::resetAll);
                }
            }
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, type == ACTIVE ? dp(54) : -2);
            if (type == LEFT_HEADING || type == RIGHT_HEADING) {
                view.setMinimumHeight(dp(44));
            }
            if (type != ACTIVE) { lp.topMargin = dp(6); lp.bottomMargin = dp(2); }
            view.setLayoutParams(lp);
            return new RecyclerListView.Holder(view);
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Entry e = rows.get(position);
            holder.itemView.setTag(e.key() == null ? "morph:drawer:control:" + e.type : "morph:drawer:" + e.key());
            if (e.type == ACTIVE) ((ActionRow) holder.itemView).bind(e, holder);
            else if (e.type == LEFT_HEADING || e.type == RIGHT_HEADING) {
                int side = e.type == LEFT_HEADING ? OriGramDrawerItems.LEFT : OriGramDrawerItems.RIGHT;
                String title = getString(side == OriGramDrawerItems.LEFT
                        ? R.string.OriGramDrawerLeftPanel : R.string.OriGramDrawerRightPanel);
                if (OriGramDrawerItems.profileSide() == side) {
                    title += " · " + getString(R.string.OriGramDrawerProfileSide);
                }
                ((android.widget.TextView) holder.itemView).setText(title);
                setHeadingTarget(holder.itemView, candidate != null && candidate.target == null
                        && candidate.panel == side);
            }
            else if (e.type == PROFILE_SAMPLE) {
                LinearLayout sample = (LinearLayout) holder.itemView;
                sample.removeAllViews();
                LinearLayout card = org.telegram.ui.Components.OriGramDrawer.createProfileCard(
                        sample.getContext(), getResourceProvider(), currentAccount, OriGramDrawerItems.compactProfile());
                sample.addView(card, new LinearLayout.LayoutParams(-1, -2));
                card.setFocusable(true);
                card.setContentDescription(getString(R.string.OriGramDrawerProfileStyle) + " · "
                        + getString(OriGramDrawerItems.compactProfile()
                                ? R.string.OriGramDrawerProfileCompact : R.string.OriGramDrawerProfileLarge));
                card.setOnClickListener(v -> chooseProfileAppearance(v));
            }
            else if (e.type == APPEARANCE_GROUP) {
                OriGramActionButton group = (OriGramActionButton) holder.itemView;
                group.setExpanded(appearanceExpanded);
            }
            else if (e.type == SCRIM_SAMPLE) {
                ((ScrimSample) holder.itemView).bind();
            } else if (e.type == SIDE || e.type == INDICATORS || e.type == SCRIM || e.type == WIDTH || e.type == CORNERS) {
                ((org.telegram.ui.Components.OriGramDropdown) holder.itemView).refresh();
            } else if (e.type == EDGE) {
                OriGramToggleButton toggle = (OriGramToggleButton) holder.itemView;
                toggle.setChecked(OriGramDrawerItems.edgeGesture());
                toggle.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    boolean enabled = !OriGramDrawerItems.edgeGesture();
                    OriGramDrawerItems.setEdgeGesture(enabled);
                    toggle.setChecked(enabled);
                });
            } else if (e.type == REMEMBER_SECTIONS) {
                OriGramToggleButton toggle = (OriGramToggleButton) holder.itemView;
                toggle.setChecked(OriGramDrawerLayout.rememberCollapsedSections(currentAccount));
                toggle.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    boolean enabled = !OriGramDrawerLayout.rememberCollapsedSections(currentAccount);
                    OriGramDrawerLayout.setRememberCollapsedSections(currentAccount, enabled);
                    toggle.setChecked(enabled);
                });
            } else if (e.type == CELL_SURFACES) {
                OriGramToggleButton toggle = (OriGramToggleButton) holder.itemView;
                toggle.setChecked(OriGramDrawerItems.cellSurfaces());
                toggle.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    animateChange(null, () -> {
                        OriGramDrawerItems.setCellSurfaces(!OriGramDrawerItems.cellSurfaces());
                        rebuild();
                    });
                });
            } else if (e.type == TALL_CELLS) {
                OriGramToggleButton toggle = (OriGramToggleButton) holder.itemView;
                toggle.setChecked(OriGramDrawerItems.tallCells());
                toggle.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    animateChange(null, () -> {
                        OriGramDrawerItems.setTallCells(!OriGramDrawerItems.tallCells());
                        rebuild();
                    });
                });
            } else if (e.type == CAPTIONS) {
                OriGramToggleButton captions = (OriGramToggleButton) holder.itemView;
                captions.setChecked(OriGramDrawerItems.horizontalCaptions());
                captions.setOnClickListener(v -> {
                    if (lifted != null || destroyed) return;
                    boolean enabled = !OriGramDrawerItems.horizontalCaptions();
                    animateChange(null, () -> {
                        OriGramDrawerItems.setHorizontalCaptions(enabled);
                        captions.setChecked(enabled);
                        for (int i = 0; i < entries.size(); i++) {
                            Entry item = entries.get(i);
                            if (item.type == ACTIVE && item.count > 1 && adapter != null) adapter.notifyItemChanged(i);
                        }
                    });
                });
            }
        }
    }
}
