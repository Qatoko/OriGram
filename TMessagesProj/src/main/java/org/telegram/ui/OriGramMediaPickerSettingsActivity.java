package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
import org.telegram.messenger.OriGramMediaPickerSettings;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramActionButton;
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
public final class OriGramMediaPickerSettingsActivity extends BaseFragment {
    private SampleGrid grid;
    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }
    public static String title() { return tr("Медиапикер", "Media picker"); }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(title());
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        Theme.ResourcesProvider provider = getResourceProvider();
        grid = new SampleGrid(context, provider, true);
        View sample = createPanel(context, provider, grid, true);
        root.addView(sample, new LinearLayout.LayoutParams(-1, 0, 1f));

        OriGramToggleButton pinch = new OriGramToggleButton(context, provider, tr("Щипок", "Pinch to zoom"));
        pinch.setChecked(OriGramMediaPickerSettings.pinchEnabled());
        OriGramDropdown transition = new OriGramDropdown(context, provider, tr("Переход сетки", "Grid transition"),
                new String[]{tr("Плавный", "Soft"), "Telegram"},
                i -> OriGramMediaPickerSettings.softTransition() == (i == 0),
                i -> { grid.cancelZoom(); OriGramMediaPickerSettings.setSoftTransition(i == 0); }, false, null);
        transition.setStandaloneOverlay(getSimpleMenuOverlay());
        OriGramDropdown feedback = new OriGramDropdown(context, provider, tr("Вибрация", "Haptic feedback"),
                new String[]{tr("Выключена", "Off"), tr("Мягкая", "Soft"), tr("Обычная", "Normal"), tr("Выраженная", "Strong")},
                i -> OriGramMediaPickerSettings.haptic() == i,
                i -> { OriGramMediaPickerSettings.setHaptic(i); OriGramMediaPickerSettings.tick(grid); }, false, null);
        feedback.setStandaloneOverlay(getSimpleMenuOverlay());
        pinch.setOnClickListener(v -> {
            grid.cancelZoom();
            OriGramMediaPickerSettings.setPinchEnabled(!OriGramMediaPickerSettings.pinchEnabled());
            pinch.setChecked(OriGramMediaPickerSettings.pinchEnabled());
        });
        OriGramActionButton reset = new OriGramActionButton(context, provider, OriGramActionButton.Kind.ACTION,
                tr("Сбросить настройки", "Reset settings"));
        reset.setOnClickListener(v -> {
            grid.cancelZoom();
            OriGramMediaPickerSettings.reset();
            pinch.setChecked(OriGramMediaPickerSettings.pinchEnabled());
            transition.refresh();
            feedback.refresh();
        });
        LinearLayout controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        for (View control : new View[]{pinch, transition, feedback, reset}) controls.addView(control, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(controls, provider, null, pinch, transition, feedback, reset);
        android.widget.ScrollView settingsScroll = new android.widget.ScrollView(context);
        settingsScroll.setVerticalScrollBarEnabled(false);
        settingsScroll.addView(controls, new android.widget.ScrollView.LayoutParams(-1, -2));
        // Bound the controls in a short landscape window, keeping the sample touchable.
        int screenDp = context.getResources().getConfiguration().screenHeightDp;
        root.addView(settingsScroll, new LinearLayout.LayoutParams(-1, dp(Math.min(250, Math.max(100, screenDp / 2)))));
        fragmentView = root;
        return root;
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider) {
        return createPanel(context, provider, new SampleGrid(context, provider, false), false);
    }

    private static View createPanel(Context context, Theme.ResourcesProvider provider, SampleGrid grid, boolean expanded) {
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Theme.createRoundRectDrawable(dp(16), Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
        panel.setClipToOutline(true);
        FrameLayout handle = new FrameLayout(context);
        View grip = new View(context);
        grip.setBackground(Theme.createRoundRectDrawable(dp(2), Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider)));
        handle.addView(grip, new FrameLayout.LayoutParams(dp(32), dp(4), Gravity.CENTER));
        panel.addView(handle, new LinearLayout.LayoutParams(-1, dp(12)));
        TextView header = new TextView(context);
        header.setText(LocaleController.getString(R.string.ChatGallery) + "  ▾");
        header.setTextSize(15);
        header.setTypeface(AndroidUtilities.bold());
        header.setGravity(Gravity.CENTER);
        header.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
        panel.addView(header, new LinearLayout.LayoutParams(-1, dp(36)));
        panel.addView(grid, expanded ? new LinearLayout.LayoutParams(-1, 0, 1f) : new LinearLayout.LayoutParams(-1, dp(142)));
        MainTabsLayout footer = new MainTabsLayout(context, provider);
        footer.setPadding(dp(4), dp(3), dp(4), dp(3));
        org.telegram.ui.Components.glass.GlassTabView gallery = org.telegram.ui.Components.glass.GlassTabView.createMainTab(
                context, provider, org.telegram.ui.Components.glass.GlassTabView.TabAnimation.GALLERY, R.string.ChatGallery);
        org.telegram.ui.Components.glass.GlassTabView files = org.telegram.ui.Components.glass.GlassTabView.createMainTab(
                context, provider, org.telegram.ui.Components.glass.GlassTabView.TabAnimation.FILES, R.string.ChatDocument);
        org.telegram.ui.Components.glass.GlassTabView music = org.telegram.ui.Components.glass.GlassTabView.createMainTab(
                context, provider, org.telegram.ui.Components.glass.GlassTabView.TabAnimation.MUSIC, R.string.AttachMusic);
        org.telegram.ui.Components.glass.GlassTabView contacts = org.telegram.ui.Components.glass.GlassTabView.createMainTab(
                context, provider, org.telegram.ui.Components.glass.GlassTabView.TabAnimation.CONTACTS, R.string.AttachContact);
        for (View tab : new View[]{gallery, files, music, contacts}) {
            footer.addView(tab);
            footer.addTabToIgnoreClick(tab);
            footer.setViewVisible(tab, true, false);
        }
        footer.setTabSelected(gallery, false);
        panel.addView(footer, new LinearLayout.LayoutParams(-1, dp(52)));
        return panel;
    }

    @Override public void onPause() {
        if (grid != null) grid.cancelZoom();
        super.onPause();
    }

    /** The same native spacing, model, gesture and renderer as the actual gallery.
     * Only the adapter is synthetic; it neither scans the device nor sends attachments. */
    private static final class SampleGrid extends RecyclerView implements GridZoomController.Host {
        private static final int ITEMS = 72;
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
                    Tile tile = new Tile(parent.getContext());
                    tile.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                    return new RecyclerView.ViewHolder(tile) {};
                }
                @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                    ((Tile) holder.itemView).bind(position);
                }
                @Override public int getItemCount() { return ITEMS; }
            });
            zoom = new GridZoomController(this, this, OriGramMediaPickerSettings.MIN_COLUMNS, OriGramMediaPickerSettings.MAX_COLUMNS);
            renderer = new GridZoomRenderer(this, zoom, new GridZoomRenderer.Host() {
                @Override public int keyOf(@NonNull View child) { return SampleGrid.this.keyOf(child); }
                @Override public void drawChild(@NonNull Canvas canvas, @NonNull View child, long time) {
                    SampleGrid.this.drawZoomChild(canvas, child, time);
                }
                @Override public boolean useSoftPinchTransition() { return OriGramMediaPickerSettings.softTransition(); }
            });
            if (interactive) addOnItemTouchListener(zoom.getGesture());
        }
        private int gap(int count) {
            return GridSpacing.scaledGap(width, dp(ChatAttachAlertPhotoLayout.PADDING), count, dp(ChatAttachAlertPhotoLayout.GAP), 1f / 56f);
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
        }
        @Override protected boolean drawChild(Canvas canvas, View child, long time) {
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
        @Override public void onPinchColumnChanged(int count) { OriGramMediaPickerSettings.tick(this); }
        @Override public void fillModel(@NonNull GridZoomModel model) {
            model.setContent(false, 0, ITEMS, 0, 0);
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
        @Override public Object identityOf(int key) { return key >= 0 ? Integer.valueOf(key) : null; }
        @Override public int findKey(@NonNull Object identity) { return identity instanceof Integer ? (Integer) identity : GridZoomModel.KEY_NONE; }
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
        @Override public void onZoomFrame() { invalidate(); }
        @Override public void onZoomEnd(int columns, boolean changed) { invalidate(); }
        @Override public void onListReleased() {}
        void cancelZoom() { if (zoom != null) zoom.cancel(); }
        @Override protected void onDetachedFromWindow() {
            cancelZoom();
            super.onDetachedFromWindow();
        }
    }

    /** Stable, permission-free sample thumbnails; no per-frame bitmap allocation. */
    private static final class Tile extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path hills = new Path();
        private static final int[] SKY = {0xff94b5bb,0xffaeb2cb,0xffd0b38b,0xff879f9b,0xff8e93b4,0xffc7b1a4};
        private static final int[] LAND = {0xff496a58,0xff5d687e,0xff896b4c,0xff41665e,0xff5b5776,0xff80605c};
        private int index;
        Tile(Context context) { super(context); }
        void bind(int index) { this.index = index; invalidate(); }
        @Override protected void onMeasure(int w, int h) {
            int size = MeasureSpec.getSize(w);
            setMeasuredDimension(size, size);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            int i = index % SKY.length;
            c.drawColor(SKY[i]);
            paint.setColor(0xffe6d9ac);
            c.drawCircle(w * (.25f + (index % 5) * .12f), h * .24f, w * .1f, paint);
            hills.reset();
            hills.moveTo(0, h);
            hills.lineTo(0, h * .72f);
            hills.lineTo(w * .3f, h * (.34f + (index % 4) * .07f));
            hills.lineTo(w * .67f, h * .68f);
            hills.lineTo(w, h * .38f);
            hills.lineTo(w, h);
            hills.close();
            paint.setColor(LAND[i]);
            c.drawPath(hills, paint);
            float radius = Math.min(dp(9), w * .13f);
            if (radius > 2) {
                paint.setColor(0x55000000);
                c.drawCircle(w - radius - dp(3), radius + dp(3), radius, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.3f));
                paint.setColor(0xffeeeeee);
                c.drawCircle(w - radius - dp(3), radius + dp(3), radius - dp(1), paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }
}
