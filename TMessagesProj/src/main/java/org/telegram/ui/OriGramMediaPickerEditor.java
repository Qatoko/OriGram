package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.GalleryPhotoPool;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.Cells.PhotoAttachPhotoCell;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.utils.gallery.GalleryItem;
import org.telegram.utils.gallery.GallerySnapshot;
import org.telegram.utils.gallery.GalleryStore;
import org.telegram.messenger.OriGramMediaPickerSettings;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramPreviewSampleSection;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.ChatAttachAlertPhotoLayout;
import org.telegram.utils.grid.GridSpacing;
import org.telegram.utils.grid.GridSpacingDecoration;
import org.telegram.utils.grid.GridZoomController;
import org.telegram.utils.grid.GridZoomModel;
import org.telegram.utils.grid.GridZoomRenderer;

/** A gallery sample, never a message composer and never a real attachment action. */
final class OriGramMediaPickerEditor extends OriGramPreviewLayout.SinglePage {
    private final SampleGrid grid;
    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }
    public static String title() { return tr("Медиапикер", "Media picker"); }

    OriGramMediaPickerEditor(Context context, Theme.ResourcesProvider provider, Runnable close,
                            SimpleActionBarMenuOverlay dropdownOverlay) {
        super(context, provider, title(), close, true);
        grid = new SampleGrid(context, provider, true);
        setSample(createPanel(context, provider, grid, true));
        OriGramDropdown transition = new OriGramDropdown(context, provider, tr("Переход сетки", "Grid transition"),
                new String[]{tr("Плавный", "Soft"), "Telegram", "OriGram"},
                i -> OriGramMediaPickerSettings.transition() == i,
                i -> { grid.cancelZoom(); OriGramMediaPickerSettings.setTransition(i); }, false, null);
        transition.setStandaloneOverlay(dropdownOverlay);
        OriGramToggleButton feedback = new OriGramToggleButton(context, provider, tr("Вибрация", "Haptic feedback"));
        feedback.setChecked(OriGramMediaPickerSettings.hapticEnabled());
        feedback.setOnClickListener(v -> {
            boolean enabled = !OriGramMediaPickerSettings.hapticEnabled();
            OriGramMediaPickerSettings.setHapticEnabled(enabled);
            feedback.setChecked(enabled);
            if (enabled) OriGramMediaPickerSettings.tick(grid);
        });
        Runnable refresh = () -> {
            transition.refresh();
            feedback.setChecked(OriGramMediaPickerSettings.hapticEnabled());
        };
        LinearLayout controls = new LinearLayout(context);
        controls.setOrientation(VERTICAL);
        controls.setPadding(dp(12), 0, dp(12), 0);
        for (View control : new View[]{transition, feedback}) {
            LayoutParams params = new LayoutParams(-1, -2);
            params.bottomMargin = dp(6);
            controls.addView(control, params);
        }
        OriGramSettingsCapsules.wrap(controls, provider, null, transition, feedback);
        setControls(controls);
        setResetAction(provider, () -> {
            grid.cancelZoom();
            OriGramMediaPickerSettings.reset();
            refresh.run();
        });
        registerReset(transition, () -> {
            grid.cancelZoom();
            OriGramMediaPickerSettings.setTransition(OriGramMediaPickerSettings.SOFT);
            refresh.run();
        });
        registerReset(feedback, () -> {
            grid.cancelZoom();
            OriGramMediaPickerSettings.setHapticEnabled(true);
            refresh.run();
        });
    }

    @Override public void dispose() {
        grid.cancelZoom();
        super.dispose();
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider) {
        return createPanel(context, provider, new SampleGrid(context, provider, false), false);
    }

    private static View createPanel(Context context, Theme.ResourcesProvider provider, SampleGrid grid, boolean expanded) {
        FrameLayout panel = new FrameLayout(context) {
            private int measuredViewport = -1;
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                if (!expanded && MeasureSpec.getMode(heightSpec) != MeasureSpec.EXACTLY) {
                    int cap = OriGramPreviewLayout.overviewFitHeightLimit(this);
                    if (MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) cap = Math.min(cap, MeasureSpec.getSize(heightSpec));
                    int height = grid.overviewHeight(MeasureSpec.getSize(widthSpec), cap);
                    heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
                }
                int viewport = MeasureSpec.getSize(heightSpec);
                if (measuredViewport != viewport) {
                    measuredViewport = viewport;
                    // RecyclerView must consume the new viewport during this
                    // measure, not wait for a later gallery/gesture update.
                    grid.forceLayout();
                    for (int i = 0; i < getChildCount(); i++) getChildAt(i).forceLayout();
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        panel.setBackground(Theme.createRoundRectDrawable(dp(16), Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
        panel.setClipToOutline(true);
        EmptyTextProgressView empty = new EmptyTextProgressView(context, null, provider);
        empty.setText(LocaleController.getString(R.string.NoPhotos));
        empty.setTextSize(16);
        empty.setOnTouchListener(null);
        panel.addView(grid, new FrameLayout.LayoutParams(-1, -1));
        panel.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        grid.emptyView = empty;
        grid.updateEmpty(false);
        return panel;
    }

    /** Reuses the real gallery store, native thumbnail cells and zoom machinery.
     * The preview never opens or selects an attachment and has no permission prompt. */
    private static final class SampleGrid extends RecyclerView implements GridZoomController.Host {
        private static final int MAX_OVERVIEW_ITEMS = 72;
        private GalleryItem[] items = new GalleryItem[0];
        private final GalleryPhotoPool pool = new GalleryPhotoPool();
        private final GalleryStore.Listener galleryListener = GalleryStore.weakListener(this, SampleGrid::onGalleryUpdate);
        private EmptyTextProgressView emptyView;
        private int pendingGuid;
        private boolean observing;
        private int lastAccess = -1;
        private boolean lostWindowFocus;
        private final GridLayoutManager manager;
        private final GridSpacing spacing = new GridSpacing(), modelSpacing = new GridSpacing();
        private final GridZoomController zoom;
        private final GridZoomRenderer renderer;
        private final boolean interactive;
        private int columns;
        private int width;
        SampleGrid(Context context, Theme.ResourcesProvider provider, boolean interactive) {
            super(context);
            this.interactive = interactive;
            columns = OriGramMediaPickerSettings.columns(context.getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 4 : 3);
            manager = new GridLayoutManager(context, columns);
            setLayoutManager(manager);
            setItemAnimator(null);
            setOverScrollMode(OVER_SCROLL_NEVER);
            setVerticalScrollBarEnabled(false);
            setNestedScrollingEnabled(false);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            addItemDecoration(new GridSpacingDecoration(spacing));
            setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                    PhotoAttachPhotoCell tile = new PhotoAttachPhotoCell(parent.getContext(), provider) {
                        @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }
                    };
                    tile.setGridSized();
                    tile.setUnderColor(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
                    tile.setDelegate(cell -> {});
                    tile.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                    return new RecyclerView.ViewHolder(tile) {};
                }
                @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                    PhotoAttachPhotoCell tile = (PhotoAttachPhotoCell) holder.itemView;
                    tile.setPhotoEntry(pool.get(items[position]), false, false, position == items.length - 1, false);
                    tile.setChecked(-1, false, false);
                }
                @Override public int getItemCount() { return items.length; }
            });
            zoom = new GridZoomController(this, this, OriGramMediaPickerSettings.MIN_COLUMNS, OriGramMediaPickerSettings.MAX_COLUMNS);
            renderer = new GridZoomRenderer(this, zoom, new GridZoomRenderer.Host() {
                @Override public int keyOf(@NonNull View child) { return SampleGrid.this.keyOf(child); }
                @Override public void drawChild(@NonNull Canvas canvas, @NonNull View child, long time) {
                    SampleGrid.this.drawZoomChild(canvas, child, time);
                }
                @Override public boolean useSoftGridOpacity() { return OriGramMediaPickerSettings.softTransition(); }
            });
            if (interactive) addOnItemTouchListener(zoom.getGesture());
        }
        private int gap(int count) { return gap(width, count); }
        private int gap(int availableWidth, int count) {
            return GridSpacing.scaledGap(availableWidth, dp(ChatAttachAlertPhotoLayout.PADDING), count,
                    dp(ChatAttachAlertPhotoLayout.GAP), 1f / 56f);
        }

        int overviewHeight(int availableWidth, int cap) {
            if (items.length == 0 || availableWidth <= 0) return Math.min(cap, dp(144));
            GridSpacing geometry = new GridSpacing();
            geometry.update(availableWidth, dp(ChatAttachAlertPhotoLayout.PADDING), columns, gap(availableWidth, columns));
            int pitch = geometry.getCellSize() + geometry.getGap();
            if (pitch <= 0) return Math.min(cap, dp(144));
            int rows = Math.min((items.length + columns - 1) / columns, Math.max(1, cap / pitch));
            // Include the decoration under each row. No sliver of the next row.
            return Math.min(cap, rows * pitch);
        }
        private void updateSpacing(int count) {
            if (spacing.update(width, dp(ChatAttachAlertPhotoLayout.PADDING), count, gap(count))) {
                setPadding(spacing.getPaddingLeft(), 0, spacing.getPaddingRight(), 0);
                if (!isComputingLayout()) invalidateItemDecorations();
            }
        }
        @Override protected void onMeasure(int w, int h) {
            int newWidth = MeasureSpec.getSize(w);
            if (newWidth != width) {
                if (zoom != null) zoom.cancel();
                width = newWidth;
                updateSpacing(columns);
            }
            super.onMeasure(w, h);
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (zoom != null) zoom.onListLayout();
            updateOverlayScales();
        }
        @Override public boolean drawChild(Canvas canvas, View child, long time) {
            if (renderer != null && renderer.skipsChild(child)) return true;
            return super.drawChild(canvas, child, time);
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (renderer != null) renderer.draw(canvas, getDrawingTime(), null);
        }
        // Renderer.Host's callback uses the superclass to draw a scaled child.
        private void drawZoomChild(Canvas canvas, View child, long time) { super.drawChild(canvas, child, time); }
        @Override public boolean canZoom(float x, float y) { return interactive && width > 0 && getChildCount() > 0; }
        @Override public boolean isPinchEnabled() { return OriGramMediaPickerSettings.pinchEnabled(); }
        @Override public boolean useSoftPinchTransition() { return OriGramMediaPickerSettings.softTransition(); }
        @Override public boolean useClassicPinchTransition() { return OriGramMediaPickerSettings.classicTransition(); }
        @Override public void onPinchColumnChanged(int count) { OriGramMediaPickerSettings.tick(this); }
        @Override public void fillModel(@NonNull GridZoomModel model) {
            model.setContent(false, 0, items.length, 0, 0);
            for (int n : model.getCounts()) {
                modelSpacing.update(width, dp(ChatAttachAlertPhotoLayout.PADDING), n, gap(n));
                model.setColumnState(n, modelSpacing.getCellSize(), modelSpacing.getGap(), modelSpacing.getPaddingLeft(), modelSpacing.getContentWidth(), 0);
            }
        }
        @Override public int getLayoutColumns() { return columns; }
        @Override public int keyOf(@NonNull View child) {
            int position = getChildAdapterPosition(child);
            return position == NO_POSITION ? GridZoomModel.KEY_NONE : position;
        }
        @Override public Object identityOf(int key) {
            return key >= 0 && key < items.length ? Long.valueOf(items[key].key()) : null;
        }
        @Override public int findKey(@NonNull Object identity) {
            if (identity instanceof Long) {
                for (int i = 0; i < items.length; i++) if (items[i].key() == (Long) identity) return i;
            }
            return GridZoomModel.KEY_NONE;
        }
        @Override public boolean isCellsTopFixed() { return false; }
        @Override public float getMaxCellsTop() { return 0; }
        @Override public void applyColumns(int count, float cellsTop, int key, float keyTop) {
            columns = count;
            manager.setSpanCount(count);
            updateSpacing(count);
            manager.scrollToPositionWithOffset(key >= 0 ? key : 0, Math.round(key >= 0 ? keyTop : cellsTop));
            requestLayout();
        }
        @Override public void cancelClicks() {}
        @Override public void onZoomStart() {}
        private void updateOverlayScales() {
            final boolean active = zoom != null && zoom.isActive();
            for (int i = 0; i < getChildCount(); i++) {
                final View child = getChildAt(i);
                if (child instanceof PhotoAttachPhotoCell && child.getWidth() > 0) {
                    final float scale = active ? zoom.getModel().getCell() / child.getWidth() : 1f;
                    ((PhotoAttachPhotoCell) child).setZoomScale(scale, 1f);
                }
            }
        }
        @Override public void onZoomFrame() { updateOverlayScales(); invalidate(); }
        @Override public void onZoomEnd(int columns, boolean changed) { updateOverlayScales(); invalidate(); }
        @Override public void onListReleased() {}
        void cancelZoom() { if (zoom != null) zoom.cancel(); }
        private boolean granted(String permission) {
            return Build.VERSION.SDK_INT < 23 || getContext().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        }

        private boolean fullPhotos() {
            return granted(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE);
        }

        private boolean fullVideos() {
            return granted(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_EXTERNAL_STORAGE);
        }

        private boolean partial() {
            return Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        }

        private boolean hasAccess() { return fullPhotos() || fullVideos() || partial(); }

        private void updateEmpty(boolean loading) {
            if (emptyView == null) return;
            emptyView.setVisibility(items.length == 0 ? VISIBLE : GONE);
            if (items.length == 0) {
                if (loading) emptyView.showProgress(false);
                else emptyView.showTextView();
            }
        }

        private void onGalleryUpdate(GallerySnapshot snapshot, int[] guids) {
            if (!observing) return;
            if (pendingGuid != 0) {
                boolean answered = false;
                for (int guid : guids) if (guid == pendingGuid) answered = true;
                if (!answered) return;
                pendingGuid = 0;
            }
            applyGallery(snapshot);
        }

        private void applyGallery(GallerySnapshot snapshot) {
            boolean photos = fullPhotos(), videos = fullVideos(), selected = partial();
            java.util.ArrayList<GalleryItem> rows = new java.util.ArrayList<>();
            if (snapshot != null && snapshot.allMedia != null && (photos || videos || selected)) {
                for (GalleryItem item : snapshot.allMedia.items) {
                    if (item.video ? videos || selected : photos || selected) rows.add(item);
                    if (!interactive && rows.size() >= MAX_OVERVIEW_ITEMS) break;
                }
            }
            GalleryItem[] next = rows.toArray(new GalleryItem[0]);
            if (snapshot != null && hasAccess()) pool.sync(snapshot, entry -> false);
            else pool.clear();
            if (!java.util.Arrays.equals(items, next)) {
                cancelZoom();
                items = next;
                getAdapter().notifyDataSetChanged();
                if (!interactive && getParent() instanceof View) ((View) getParent()).requestLayout();
            }
            updateEmpty(snapshot == null && hasAccess());
        }

        private int accessMask() {
            return (fullPhotos() ? 1 : 0) | (fullVideos() ? 2 : 0) | (partial() ? 4 : 0);
        }

        private void refreshAccess(boolean returnedToWindow) {
            int access = accessMask();
            boolean first = lastAccess < 0;
            boolean changed = lastAccess != access;
            lastAccess = access;
            boolean selectedOnly = (access & 4) != 0 && (access & 3) != 3;
            if (!changed && !(returnedToWindow && selectedOnly)) return;
            if (access == 0) {
                pendingGuid = 0;
                if (observing) GalleryStore.getInstance().removeListener(galleryListener);
                observing = false;
                applyGallery(GallerySnapshot.EMPTY);
                return;
            }
            GalleryStore store = GalleryStore.getInstance();
            if (!observing) {
                observing = true;
                store.addListener(galleryListener);
            }
            if (selectedOnly || !first && changed) {
                // Never expose rows from a wider, previously granted scope while reloading.
                pendingGuid = ConnectionsManager.generateClassGuid();
                applyGallery(null);
                store.reload(pendingGuid);
            } else {
                applyGallery(store.snapshot());
                if (store.snapshot() == null) store.load(0);
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            lastAccess = -1;
            lostWindowFocus = false;
            refreshAccess(false);
        }

        @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
            super.onWindowFocusChanged(hasWindowFocus);
            if (!isAttachedToWindow()) return;
            if (!hasWindowFocus) {
                lostWindowFocus = true;
                cancelZoom();
            } else {
                refreshAccess(lostWindowFocus);
                lostWindowFocus = false;
            }
        }

        @Override protected void onDetachedFromWindow() {
            cancelZoom();
            if (observing) GalleryStore.getInstance().removeListener(galleryListener);
            observing = false;
            pendingGuid = 0;
            lastAccess = -1;
            lostWindowFocus = false;
            pool.clear();
            super.onDetachedFromWindow();
        }
    }
}
