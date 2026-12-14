package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import java.util.ArrayList;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.graphics.drawable.GradientDrawable;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogCell;

/** A local, repeating list of real dialog cells. Never queries or mutates a real peer. */
public final class OriGramChatListEditor extends LinearLayout {
    private static final int CYCLE_COUNT = 12;
    private static final int VIRTUAL_COUNT = CYCLE_COUNT * 100000;
    private static final int CENTER = VIRTUAL_COUNT / 2;
    private final Theme.ResourcesProvider provider;
    private final int account;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
    private final RecyclerView preview;
    private final LinearLayoutManager manager;
    private final RecyclerView.Adapter<RecyclerView.ViewHolder> adapter;
    private final LinearLayout controls;
    private final LinearLayout panel;
    private final FrameLayout previewArea;
    private final ScrollView controlsScroll;
    private final Runnable close;
    private final TabIcon[] icons = new TabIcon[4];
    private final OriGramPreviewEditor.TitleView title;
    private final OriGramPreviewEditor.ResetButton reset;
    private final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
    private boolean resetMode;
    private org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay gestureOverlay;
    private OriGramDropdown leftSwipeDropdown, rightSwipeDropdown;
    private DialogCell swipeRow;
    private float swipeDownX, swipeDownY, folderOffset;
    private boolean previewSwiping, previewVertical, folderSwipe;
    private ValueAnimator previewSwipeAnimator;
    private float resetDownX, resetDownY;
    private boolean resetTap;
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private final String[] titles;
    private int selected = -1, pendingTab = -1;
    private final OriGramPreviewEditor.TabStrip tabStrip;
    private ValueAnimator tabAnimator, bodyAnimator;
    private OriGramControlMorph.Motion bodyMorph;
    private int bodyGeneration;
    private final Runnable refreshReal = () -> {
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (UserConfig.getInstance(i).isClientActivated()) {
                NotificationCenter.getInstance(i).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            }
        }
    };

    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private int color(int key) { return Theme.getColor(key, provider); }
    private String tr(String ru, String en) { return tr(russian, ru, en); }
    private static String tr(boolean russian, String ru, String en) { return russian ? ru : en; }

    public OriGramChatListEditor(Context context, int account, Theme.ResourcesProvider provider, Runnable close) {
        super(context);
        this.close = close;
        this.provider = provider;
        this.account = account;
        titles = new String[]{tr("Компоновка", "Layout"), tr("Аватарки", "Avatars"),
                tr("Отображение", "Display"), tr("Жесты", "Gestures")};
        setOrientation(VERTICAL);
        setBackgroundColor(color(Theme.key_windowBackgroundGray));
        setClickable(true);
        previewArea = new FrameLayout(context);
        previewArea.setOnClickListener(v -> close.run());
        addView(previewArea, new LayoutParams(-1, 0, 1f));

        preview = new RecyclerView(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                if (folderOffset == 0f) {
                    super.dispatchDraw(canvas);
                    return;
                }
                int save = canvas.save();
                canvas.clipRect(0, 0, getWidth(), getHeight());
                canvas.translate(folderOffset, 0);
                super.dispatchDraw(canvas);
                canvas.translate(folderOffset < 0 ? getWidth() : -getWidth(), 0);
                super.dispatchDraw(canvas);
                canvas.restoreToCount(save);
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (getParent() != null) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                    else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                        getParent().requestDisallowInterceptTouchEvent(false);
                }
                if (handlePreviewSwipe(this, event)) return true;
                return super.dispatchTouchEvent(event);
            }
        };
        preview.setOverScrollMode(OVER_SCROLL_NEVER);
        preview.setVerticalScrollBarEnabled(false);
        preview.setItemAnimator(null);
        preview.setBackgroundColor(color(Theme.key_windowBackgroundWhite));
        manager = new LinearLayoutManager(context);
        preview.setLayoutManager(manager);
        adapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return VIRTUAL_COUNT; }
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                DialogCell cell = new DialogCell(null, parent.getContext(), false, false, account, provider) {
                    @Override public boolean onTouchEvent(MotionEvent event) { return false; }
                };
                cell.useSeparator = true;
                cell.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                return new RecyclerView.ViewHolder(cell) {};
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                DialogCell cell = (DialogCell) holder.itemView;
                DialogCell.CustomDialog dialog = sample(position % CYCLE_COUNT, russian);
                cell.setTranslationX(0f);
                cell.setDialog(dialog);
                cell.setContentDescription(dialog.name + ", " + dialog.message);
                cell.requestLayout();
            }
        };
        preview.setAdapter(adapter);
        preview.setBackground(rounded(color(Theme.key_windowBackgroundWhite), 16));
        preview.setClipToOutline(true);
        previewArea.addView(preview, LayoutHelper.createFrame(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 12, 6, 12, 8));
        preview.getLayoutParams().height = previewHeight();
        manager.scrollToPositionWithOffset(CENTER, 0);
        preview.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView recycler, int state) {
                if (state != RecyclerView.SCROLL_STATE_IDLE) return;
                int first = manager.findFirstVisibleItemPosition();
                if (first < 0 || first >= CYCLE_COUNT * 2 && first < VIRTUAL_COUNT - CYCLE_COUNT * 2) return;
                View view = manager.findViewByPosition(first);
                if (view != null) manager.scrollToPositionWithOffset(CENTER + first % CYCLE_COUNT, view.getTop());
            }
        });

        panel = new OriGramPreviewEditor.Panel(context, close, () -> false);
        panel.setOrientation(VERTICAL);
        panel.setClickable(true);
        GradientDrawable surface = new GradientDrawable();
        float corner = dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
        surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
        surface.setColor(color(Theme.key_dialogBackground));
        panel.setBackground(surface);
        addView(panel, new LayoutParams(-1, -2));
        View handle = new View(context) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                OriGramSheetMotion.drawPanelHandle(canvas, paint, (View) getParent(), getWidth() / 2f, dp(5),
                        color(Theme.key_dialogTextGray2), color(Theme.key_featuredStickers_addButton));
            }
        };
        handle.setContentDescription(LocaleController.getString(R.string.Close));
        handle.setClickable(true);
        handle.setOnClickListener(v -> {});
        panel.addView(handle, new LayoutParams(-1, dp(12)));
        FrameLayout header = new FrameLayout(context);
        title = new OriGramPreviewEditor.TitleView(context);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(color(Theme.key_dialogTextBlack));
        header.addView(title, LayoutHelper.createFrame(-1, 48, Gravity.CENTER, 52, 0, 52, 0));
        reset = new OriGramPreviewEditor.ResetButton(context, provider);
        reset.setOnClickListener(v -> { if (bodyMorph != null) return; if (resetMode) setResetMode(false); else showResetOptions(); });
        header.addView(reset, LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        panel.addView(header, new LayoutParams(-1, dp(48)));

        OriGramPreviewEditor.TabStrip tabs = new OriGramPreviewEditor.TabStrip(context,
                () -> color(Theme.key_windowBackgroundGray));
        tabStrip = tabs;
        tabs.setTabGestures(this::select);
        tabs.setOrientation(HORIZONTAL);
        tabs.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabs.setBackground(OriGramPreviewEditor.tabSurface(color(Theme.key_windowBackgroundWhite)));
        for (int i = 0; i < icons.length; i++) {
            final int index = i;
            icons[i] = new TabIcon(context, i);
            icons[i].setContentDescription(titles[i]);
            icons[i].setOnClickListener(v -> select(index));
            tabs.addView(icons[i], new LinearLayout.LayoutParams(0, -1, 1));
        }
        LayoutParams tabParams = new LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
        tabParams.setMargins(dp(12), 0, dp(12), dp(6));
        panel.addView(tabs, tabParams);

        controls = new LinearLayout(context);
        controls.setOrientation(VERTICAL);
        controls.setPadding(dp(12), 0, dp(12), dp(12));
        controlsScroll = new OriGramSheetMotion.AnimatedScrollView(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                if (bodyMorph != null) {
                    OriGramControlMorph.drawScroll(canvas, this, bodyMorph);
                    return;
                }
                super.dispatchDraw(canvas);
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if ((pendingTab >= 0 || bodyMorph != null) && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                if (!resetMode) return super.dispatchTouchEvent(event);
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        resetDownX = event.getRawX();
                        resetDownY = event.getRawY();
                        resetTap = hitsControl(resetDownX, resetDownY);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.hypot(event.getRawX() - resetDownX, event.getRawY() - resetDownY)
                                > ViewConfiguration.get(getContext()).getScaledTouchSlop()) resetTap = false;
                        return true;
                    case MotionEvent.ACTION_UP:
                        boolean apply = resetTap && hitsControl(event.getRawX(), event.getRawY());
                        resetTap = false;
                        if (apply) resetSettings(false);
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_POINTER_DOWN:
                        resetTap = false;
                        return true;
                    default:
                        return true;
                }
            }
        };
        controlsScroll.setVerticalScrollBarEnabled(false);
        controlsScroll.setFillViewport(false);
        controlsScroll.setClipToPadding(false);
        controlsScroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
        panel.addView(controlsScroll, new LayoutParams(-1, -2));
        select(0);
    }

    private boolean handlePreviewSwipe(RecyclerView list, MotionEvent event) {
        int type = event.getActionMasked();
        if (type == MotionEvent.ACTION_DOWN) {
            clearPreviewSwipe();
            swipeDownX = event.getX();
            swipeDownY = event.getY();
            View child = list.findChildViewUnder(swipeDownX, swipeDownY);
            swipeRow = child instanceof DialogCell ? (DialogCell) child : null;
            previewSwiping = previewVertical = false;
            return false;
        }
        if (type == MotionEvent.ACTION_MOVE && !previewVertical) {
            float dx = event.getX() - swipeDownX, dy = event.getY() - swipeDownY;
            if (!previewSwiping) {
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
                if (Math.abs(dx) <= Math.abs(dy)) { previewVertical = true; return false; }
                int action = SharedConfig.getConfiguredChatSwipeAction(account, dx > 0);
                if (action == SharedConfig.CHAT_SWIPE_NONE || swipeRow == null) {
                    previewVertical = true;
                    return false;
                }
                previewSwiping = true;
                folderSwipe = action == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS;
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                // Cancel native vertical scrolling without dispatching through this override.
                list.onTouchEvent(cancel);
                cancel.recycle();
                list.stopScroll();
            }
            if (folderSwipe) {
                folderOffset = Math.max(-list.getWidth(), Math.min(list.getWidth(), dx));
                list.invalidate();
            } else if (swipeRow != null) {
                int action = SharedConfig.getConfiguredChatSwipeAction(account, dx > 0);
                swipeRow.setTranslationX(action == SharedConfig.CHAT_SWIPE_NONE ? 0f
                        : Math.max(-list.getWidth(), Math.min(list.getWidth(), dx)));
            }
            return true;
        }
        if (type == MotionEvent.ACTION_UP || type == MotionEvent.ACTION_CANCEL
                || type == MotionEvent.ACTION_POINTER_DOWN) {
            if (!previewSwiping) { swipeRow = null; return false; }
            previewSwiping = false;
            final boolean folder = folderSwipe;
            final DialogCell row = swipeRow;
            final float from = folder ? folderOffset : row == null ? 0f : row.getTranslationX();
            final float to = folder && type == MotionEvent.ACTION_UP && Math.abs(from) > list.getWidth() * .28f
                    ? Math.copySign((float) list.getWidth(), from) : 0f;
            previewSwipeAnimator = ValueAnimator.ofFloat(from, to);
            previewSwipeAnimator.setDuration(240);
            previewSwipeAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            previewSwipeAnimator.addUpdateListener(a -> {
                float value = (Float) a.getAnimatedValue();
                if (folder) { folderOffset = value; list.invalidate(); }
                else if (row != null) row.setTranslationX(value);
            });
            previewSwipeAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewSwipeAnimator != animation) return;
                    previewSwipeAnimator = null;
                    folderOffset = 0f;
                    if (row != null) row.setTranslationX(0f);
                    swipeRow = null;
                    list.invalidate();
                }
            });
            previewSwipeAnimator.start();
            return true;
        }
        return previewSwiping;
    }

    private void clearPreviewSwipe() {
        ValueAnimator old = previewSwipeAnimator;
        previewSwipeAnimator = null;
        if (old != null) old.cancel();
        if (swipeRow != null) swipeRow.setTranslationX(0f);
        swipeRow = null;
        folderOffset = 0f;
        previewSwiping = false;
        preview.invalidate();
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    /** A single frozen native list, reused by three local carousel demonstrations. */
    public static final class PassivePreview extends LinearLayout {
        private final DialogCell[] cells = new DialogCell[4];
        private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
        private final Theme.ResourcesProvider provider;
        private final int account, slop;
        private final java.util.function.IntConsumer open;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF bitmapRect = new android.graphics.RectF();
        private final android.graphics.Rect visibleRect = new android.graphics.Rect();
        private final android.graphics.Rect iconBounds = new android.graphics.Rect();
        private final Path cardClip = new Path();
        private final android.graphics.drawable.Drawable[] swipeIcons = new android.graphics.drawable.Drawable[2];
        private final android.view.ViewTreeObserver.OnScrollChangedListener scrollListener = this::invalidate;
        private android.view.ViewTreeObserver observer;
        private android.graphics.Bitmap snapshot;
        private int nativeHeight, rowTop, rowBottom, palette;
        private int selected = 1;
        private float slide, downX, downY;
        private boolean dragging, vertical, touching;
        private long demoStart;
        private ValueAnimator settle;
        private int[] actions = new int[2];

        public PassivePreview(Context context, int account, Theme.ResourcesProvider provider) {
            this(context, account, provider, null);
        }

        public PassivePreview(Context context, int account, Theme.ResourcesProvider provider, java.util.function.IntConsumer open) {
            super(context);
            this.account = account;
            this.provider = provider;
            this.open = open;
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            setOrientation(VERTICAL);
            setClickable(true);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            for (int i = 0; i < cells.length; i++) {
                DialogCell cell = new DialogCell(null, context, false, false, account, provider);
                cell.useSeparator = true;
                cell.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                cells[i] = cell;
                addView(cell, new LayoutParams(-1, -2));
            }
            refresh();
        }

        private int color(int key) { return Theme.getColor(key, provider); }
        private int index(int value) { return (value + 3) % 3; }
        private String pageTitle(int page) {
            return page == 0 ? tr(russian, "Свайп влево", "Swipe left")
                    : page == 2 ? tr(russian, "Свайп вправо", "Swipe right")
                    : tr(russian, "Внешний вид", "Appearance");
        }
        private int action(int page) { return actions[page == 2 ? 1 : 0]; }
        private String actionName(int action) {
            switch (action) {
                case SwipeGestureSettingsView.SWIPE_GESTURE_PIN: return LocaleController.getString(R.string.SwipeSettingsPin);
                case SwipeGestureSettingsView.SWIPE_GESTURE_READ: return LocaleController.getString(R.string.SwipeSettingsRead);
                case SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE: return LocaleController.getString(R.string.SwipeSettingsArchive);
                case SwipeGestureSettingsView.SWIPE_GESTURE_MUTE: return LocaleController.getString(R.string.SwipeSettingsMute);
                case SwipeGestureSettingsView.SWIPE_GESTURE_DELETE: return LocaleController.getString(R.string.SwipeSettingsDelete);
                case SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS: return LocaleController.getString(R.string.SwipeSettingsFolders);
                default: return tr(russian, "Нет действия", "No action");
            }
        }
        private int actionIcon(int action) {
            switch (action) {
                case SwipeGestureSettingsView.SWIPE_GESTURE_PIN: return R.drawable.msg_pin;
                case SwipeGestureSettingsView.SWIPE_GESTURE_READ: return R.drawable.msg_markunread;
                case SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE: return R.drawable.msg_archive;
                case SwipeGestureSettingsView.SWIPE_GESTURE_MUTE: return R.drawable.msg_mute;
                case SwipeGestureSettingsView.SWIPE_GESTURE_DELETE: return R.drawable.msg_delete;
                default: return 0;
            }
        }
        private void describe() {
            setContentDescription(LocaleController.getString(R.string.ChatList) + " · " + pageTitle(selected)
                    + (selected == 1 ? "" : " · " + actionName(action(selected))));
        }

        public void refresh() {
            actions[0] = SharedConfig.getConfiguredChatSwipeAction(account, false);
            actions[1] = SharedConfig.getConfiguredChatSwipeAction(account, true);
            for (int i = 0; i < swipeIcons.length; i++) {
                int res = actionIcon(actions[i]);
                android.graphics.drawable.Drawable drawable = res == 0 ? null : getContext().getDrawable(res);
                swipeIcons[i] = drawable == null ? null : drawable.mutate();
            }
            snapshot = null;
            demoStart = 0;
            for (int i = 0; i < cells.length; i++) {
                cells[i].setDialog(sample(i, russian));
                cells[i].avatarImage.setRoundRadius(dp(DialogCell.getOriGramAvatarRadius()));
                cells[i].requestLayout();
                cells[i].invalidate();
            }
            describe();
            requestLayout();
            invalidate();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            observer = getViewTreeObserver();
            observer.addOnScrollChangedListener(scrollListener);
            refresh();
        }
        @Override protected void onDetachedFromWindow() {
            if (observer != null && observer.isAlive()) observer.removeOnScrollChangedListener(scrollListener);
            observer = null;
            if (settle != null) settle.cancel();
            settle = null;
            slide = 0;
            dragging = vertical = touching = false;
            demoStart = 0;
            snapshot = null;
            super.onDetachedFromWindow();
        }
        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            demoStart = 0;
            if (focused) invalidate();
        }

        private float cardScale() { return .82f; }
        private float cardWidth() { return getWidth() * cardScale(); }
        private float stride() { return cardWidth() + dp(8); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int height = 0;
            for (DialogCell cell : cells) height += cell.getMeasuredHeight();
            if (nativeHeight != height) snapshot = null;
            nativeHeight = height;
            setMeasuredDimension(getMeasuredWidth(), Math.round(nativeHeight * cardScale()) + dp(49));
        }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            snapshot = null;
        }

        private android.graphics.Bitmap getSnapshot() {
            if (snapshot != null) return snapshot;
            if (getWidth() <= 0 || nativeHeight <= 0 || isLayoutRequested()) return null;
            float scale = Math.min(1f, 720f / getWidth());
            android.graphics.Bitmap result = android.graphics.Bitmap.createBitmap(
                    Math.max(1, Math.round(getWidth() * scale)), Math.max(1, Math.round(nativeHeight * scale)),
                    android.graphics.Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(result);
            canvas.scale(result.getWidth() / (float) getWidth(), result.getHeight() / (float) nativeHeight);
            canvas.drawColor(color(Theme.key_windowBackgroundWhite));
            int y = 0;
            for (int i = 0; i < cells.length; i++) {
                DialogCell cell = cells[i];
                canvas.save();
                canvas.translate(0, y);
                cell.draw(canvas);
                canvas.restore();
                if (i == 1) { rowTop = y; rowBottom = y + cell.getHeight(); }
                y += cell.getHeight();
            }
            snapshot = result;
            return result;
        }

        private void drawSnapshot(Canvas canvas, android.graphics.Bitmap bitmap, float dx) {
            bitmapRect.set(dx, 0, dx + getWidth(), nativeHeight);
            paint.setAlpha(255);
            canvas.drawBitmap(bitmap, null, bitmapRect, paint);
        }

        private void drawPage(Canvas canvas, android.graphics.Bitmap bitmap, int page, float center, float emphasis, float demo) {
            float scale = cardScale() * (.92f + .08f * emphasis);
            float width = getWidth() * scale, height = nativeHeight * scale;
            float top = dp(4) + (nativeHeight * cardScale() - height) / 2f;
            canvas.save();
            canvas.translate(center - width / 2f, top);
            canvas.scale(scale, scale);
            cardClip.rewind();
            cardClip.addRoundRect(0, 0, getWidth(), nativeHeight, dp(12), dp(12), Path.Direction.CW);
            canvas.clipPath(cardClip);
            int action = page == 1 ? SharedConfig.CHAT_SWIPE_NONE : action(page);
            float sign = page == 2 ? 1f : -1f;
            if (action == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS && demo > 0) {
                float dx = sign * getWidth() * demo;
                drawSnapshot(canvas, bitmap, dx);
                drawSnapshot(canvas, bitmap, dx - sign * getWidth());
            } else {
                drawSnapshot(canvas, bitmap, 0);
                if (action != SharedConfig.CHAT_SWIPE_NONE && page != 1 && demo > 0) {
                    float dx = sign * getWidth() * .30f * demo;
                    canvas.save();
                    canvas.clipRect(0, rowTop, getWidth(), rowBottom);
                    paint.setColor(color(action == SwipeGestureSettingsView.SWIPE_GESTURE_DELETE
                            ? Theme.key_dialogSwipeRemove : Theme.key_chats_archiveBackground));
                    canvas.drawRect(0, rowTop, getWidth(), rowBottom, paint);
                    android.graphics.drawable.Drawable icon = swipeIcons[page == 2 ? 1 : 0];
                    float x = dx > 0 ? dx / 2 : getWidth() + dx / 2;
                    if (icon != null && Math.abs(dx) > dp(25)) {
                        icon.setTint(color(Theme.key_chats_archiveIcon));
                        int size = dp(24), cy = (rowTop + rowBottom) / 2;
                        iconBounds.set(Math.round(x) - size / 2, cy - size / 2, Math.round(x) + size / 2, cy + size / 2);
                        icon.setBounds(iconBounds);
                        icon.draw(canvas);
                    }
                    drawSnapshot(canvas, bitmap, dx);
                    canvas.restore();
                }
            }
            if (emphasis < 1f) {
                paint.setColor(color(Theme.key_windowBackgroundGray));
                paint.setAlpha(Math.round((1f - emphasis) * 115));
                canvas.drawRect(0, 0, getWidth(), nativeHeight, paint);
                paint.setAlpha(255);
            }
            canvas.restore();
        }

        private float demonstration(long now) {
            if (selected == 1 || action(selected) == SharedConfig.CHAT_SWIPE_NONE) return 0;
            if (demoStart == 0) demoStart = now;
            long time = (now - demoStart) % 4200;
            float phase = time < 800 ? 0f : time < 1500 ? (time - 800) / 700f
                    : time < 2300 ? 1f : time < 3000 ? 1f - (time - 2300) / 700f : 0f;
            if (action(selected) == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS) {
                // Travel to the next identical sample folder and hold there.
                phase = time < 800 ? 0f : time < 1500 ? (time - 800) / 700f : 1f;
            }
            return phase * phase * (3f - 2f * phase);
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            int currentPalette = java.util.Objects.hash(color(Theme.key_windowBackgroundWhite),
                    color(Theme.key_windowBackgroundWhiteBlackText), color(Theme.key_windowBackgroundWhiteGrayText),
                    color(Theme.key_chats_archiveBackground), color(Theme.key_dialogSwipeRemove), Theme.getCurrentTheme());
            if (palette != currentPalette) {
                palette = currentPalette;
                snapshot = null;
            }
            android.graphics.Bitmap bitmap = getSnapshot();
            if (bitmap == null) return;
            long now = android.os.SystemClock.uptimeMillis();
            boolean running = isAttachedToWindow() && isShown() && hasWindowFocus()
                    && getLocalVisibleRect(visibleRect) && !visibleRect.isEmpty();
            float demo = running && !touching && settle == null ? demonstration(now) : 0;
            float center = getWidth() / 2f;
            for (int delta = -2; delta <= 2; delta++) {
                float x = center + delta * stride() + slide;
                if (x + cardWidth() / 2f < 0 || x - cardWidth() / 2f > getWidth()) continue;
                float emphasis = 1f - Math.min(1f, Math.abs(x - center) / stride());
                drawPage(canvas, bitmap, index(selected + delta), x, emphasis, delta == 0 ? demo : 0);
            }
            float bottom = dp(4) + nativeHeight * cardScale();
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(13));
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setColor(color(Theme.key_windowBackgroundWhiteBlackText));
            canvas.drawText(pageTitle(selected), center, bottom + dp(16), paint);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextSize(dp(11));
            paint.setColor(color(Theme.key_windowBackgroundWhiteGrayText));
            if (selected != 1) canvas.drawText(actionName(action(selected)), center, bottom + dp(30), paint);
            for (int i = 0; i < 3; i++) {
                paint.setColor(color(i == selected ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_windowBackgroundWhiteGrayText));
                paint.setAlpha(i == selected ? 255 : 90);
                canvas.drawCircle(center + (i - 1) * dp(12), bottom + dp(40), dp(i == selected ? 3 : 2), paint);
            }
            paint.setAlpha(255);
            paint.setTextAlign(Paint.Align.LEFT);
            if (running && !touching && settle == null && selected != 1 && action(selected) != SharedConfig.CHAT_SWIPE_NONE) {
                long phase = (now - demoStart) % 4200;
                long delay = phase < 800 ? 800 - phase : phase < 1500 ? 33
                        : action(selected) == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS ? 4200 - phase
                        : phase < 2300 ? 2300 - phase : phase < 3000 ? 33 : 4200 - phase;
                postInvalidateDelayed(Math.max(16, delay));
            }
            if (!running) demoStart = 0;
        }

        private void settleTo(int delta) {
            if (settle != null) settle.cancel();
            ValueAnimator animation = ValueAnimator.ofFloat(slide, -delta * stride());
            settle = animation;
            animation.setDuration(240);
            animation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animation.addUpdateListener(a -> { slide = (Float) a.getAnimatedValue(); invalidate(); });
            animation.addListener(new android.animation.AnimatorListenerAdapter() {
                boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (settle != animation) return;
                    settle = null;
                    if (!cancelled) {
                        selected = index(selected + delta);
                        slide = 0;
                        demoStart = 0;
                        describe();
                        invalidate();
                    }
                }
            });
            animation.start();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) { return onTouchEvent(event); }
        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (settle != null) {
                        settle.cancel();
                        if (Math.abs(slide) > stride() / 2) selected = index(selected + (slide < 0 ? 1 : -1));
                        slide = 0;
                    }
                    touching = true;
                    dragging = vertical = false;
                    downX = event.getX(); downY = event.getY();
                    demoStart = 0;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getX() - downX, dy = event.getY() - downY;
                    if (!dragging && !vertical && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
                        if (Math.abs(dx) > Math.abs(dy)) {
                            dragging = true;
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        } else vertical = true;
                    }
                    if (dragging) {
                        slide = Math.max(-stride(), Math.min(stride(), dx));
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) settleTo(Math.abs(slide) > stride() * .22f ? (slide < 0 ? 1 : -1) : 0);
                    else if (!vertical) {
                        if (Math.abs(event.getX() - getWidth() / 2f) > cardWidth() / 2f)
                            settleTo(event.getX() > getWidth() / 2f ? 1 : -1);
                        else performClick();
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (dragging) settleTo(0);
                    break;
                default: return true;
            }
            dragging = vertical = touching = false;
            demoStart = 0;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            invalidate();
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            if (open != null) open.accept(selected);
            return true;
        }
    }

    /** Open the gesture controls directly when a swipe demonstration was tapped. */
    public void openPreviewSection(int page) {
        if (page == 1) return;
        selected = -1;
        select(3);
    }

    public void updateInsets(int top, int bottom) {
        setPadding(0, Math.max(0, top), 0, 0);
        controlsScroll.setPadding(0, 0, 0, Math.max(dp(8), bottom));
        controlsScroll.setClipToPadding(false);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int height = Math.max(0, MeasureSpec.getSize(heightSpec) - getPaddingTop());
        int panelChrome = dp(12 + 48 + OriGramPreviewEditor.TAB_HEIGHT + 6) + panel.getPaddingBottom();
        int reserve = Math.min(previewHeight() + dp(14), Math.max(0, height - panelChrome - dp(44)));
        int maxBody = Math.max(0, height - panelChrome - reserve);
        // Match the weather editor: 6 dp above the preview and 8 dp below.
        controlsScroll.getLayoutParams().height = maxBody;
        preview.getLayoutParams().height = Math.min(previewHeight(), Math.max(0, reserve - dp(14)));
        super.onMeasure(widthSpec, heightSpec);
    }

    public void animateOpen(int sourceY) {
        panel.setAlpha(0f);
        preview.setAlpha(0f);
        addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View view, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (getHeight() == 0) return;
                removeOnLayoutChangeListener(this);
                panel.setTranslationY(panel.getHeight());
                panel.animate().translationY(0).alpha(1).setDuration(300)
                        .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
                if (sourceY >= 0) {
                    int[] here = new int[2];
                    int[] root = new int[2];
                    preview.getLocationOnScreen(here);
                    getLocationOnScreen(root);
                    preview.setTranslationY(sourceY - here[1] + root[1]);
                }
                preview.animate().translationY(0).alpha(1).setDuration(300)
                        .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
            }
        });
    }

    public boolean handleBackOverlay(boolean invoked) {
        if (resetMenuOverlay.isOpen()) {
            if (invoked) resetMenuOverlay.close(true);
            return true;
        }
        if (gestureOverlay != null && gestureOverlay.isOpened()) {
            if (invoked) gestureOverlay.close(true);
            return true;
        }
        return false;
    }

    public OriGramSheetMotion.BackMotion createOriGramBackMotion(Runnable close) {
        if (handleBackOverlay(false)) return null;
        return OriGramSheetMotion.BackMotion.begin(panel, panel.getHeight(),
                null, null, () -> { close.run(); return true; });
    }

    public int getCloseDuration() {
        return OriGramSheetMotion.backCloseDuration(panel, panel.getHeight());
    }

    public void animateClose(int targetY, Runnable finish) {
        pendingTab = -1;
        cancelBodyMorph();
        resetMenuOverlay.close(false);
        panel.animate().cancel();
        preview.animate().cancel();
        final int duration = getCloseDuration();
        panel.animate().translationY(panel.getHeight()).alpha(0).setDuration(duration)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        int[] here = new int[2];
        int[] root = new int[2];
        preview.getLocationOnScreen(here);
        getLocationOnScreen(root);
        float destination = targetY < 0 ? preview.getTranslationY() : preview.getTranslationY() + targetY - here[1] + root[1];
        preview.animate().translationY(destination).alpha(targetY < 0 ? 0f : 1f).setDuration(duration)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).withEndAction(finish).start();
    }

    private int previewHeight() {
        return 4 * (dp(SharedConfig.useThreeLinesLayout ? 76 : 70) + 1);
    }

    private static DialogCell.CustomDialog sample(int index, boolean russian) {
        DialogCell.CustomDialog d = new DialogCell.CustomDialog();
        d.id = 100 + index;
        d.date = (int) (System.currentTimeMillis() / 1000) - index * 137;
        d.previewAvatarRes = R.drawable.origram_weather_preview_cat;
        switch (index) {
            case 0:
                d.name = tr(russian, "Мастерская", "Workshop");
                d.message = tr(russian, "Сегодня наконец-то сложили журавлика 🪽", "We finally folded a paper crane today 🪽");
                d.pinned = true; d.unread_count = 3; break;
            case 1:
                d.name = "Джипти";
                d.message = tr(russian, "Ты уже шестой раз сказал «последняя правка»", "You've said ‘one last change’ six times already");
                d.sent = DialogCell.SENT_STATE_READ; break;
            case 2:
                d.name = tr(russian, "Палата № 404", "Room 404");
                d.message = tr(russian, "Кот: Я случайно удалил интернет", "Cat: I accidentally deleted the internet");
                d.muted = true; d.unread_count = 128; break;
            case 3:
                d.name = tr(russian, "Очень длинное название творческого объединения", "A very long name for a creative collective");
                d.message = tr(russian, "Иногда одна маленькая идея превращается в огромный проект, и в итоге снова никто не спит", "Sometimes one small idea turns into a huge project and nobody gets any sleep");
                d.unread_count = 9999; break;
            case 4:
                d.name = tr(russian, "Бумажные истории", "Paper stories");
                d.message = tr(russian, "Фотография", "Photo");
                d.verified = true; d.isMedia = true; break;
            case 5:
                d.name = tr(russian, "Аноним", "Anonymous");
                d.message = tr(russian, "Пароль от холодильника — секрет", "The fridge password is confidential");
                d.type = 2; break;
            case 6:
                d.name = tr(russian, "Ночные мысли", "Night thoughts");
                d.message = tr(russian, "А что, если начать всё с чистого листа?", "What if we start with a clean sheet?");
                d.previewDraft = true; break;
            case 7:
                d.name = tr(russian, "Звук из ниоткуда", "Sound from nowhere");
                d.message = tr(russian, "Голосовое сообщение", "Voice message");
                d.isMedia = true; d.sent = DialogCell.SENT_STATE_SENT; break;
            case 8:
                d.name = tr(russian, "Оригами", "Origami");
                d.message = tr(russian, "Не разворачивай меня, я только сложился", "Don't unfold me, I've only just folded");
                d.sent = DialogCell.SENT_STATE_PROGRESS; break;
            case 9:
                d.name = tr(russian, "Связь с космосом", "Space communications");
                d.message = tr(russian, "Алло, Земля?", "Hello, Earth?");
                d.previewError = true; break;
            case 10:
                d.name = tr(russian, "Чат без звука", "Silent chat");
                d.message = tr(russian, "Здесь подозрительно тихо", "It's suspiciously quiet in here");
                d.muted = true; d.pinned = true; d.date -= 86400 * 2; break;
            default:
                d.name = tr(russian, "Кот", "Cat");
                d.message = "Мяу 🐾";
                d.type = 1; d.date -= 86400 * 8; break;
        }
        return d;
    }

    private void refreshPreview() {
        int position = manager.findFirstVisibleItemPosition();
        View first = position < 0 ? null : manager.findViewByPosition(position);
        int offset = first == null ? 0 : first.getTop();
        ViewGroup.LayoutParams lp = preview.getLayoutParams();
        if (lp.height != previewHeight()) {
            lp.height = previewHeight();
            preview.setLayoutParams(lp);
        }
        adapter.notifyDataSetChanged();
        manager.scrollToPositionWithOffset(position < 0 ? CENTER : position, Math.max(-dp(69), offset));
    }

    private void queueRefreshReal() {
        AndroidUtilities.cancelRunOnUIThread(refreshReal);
        AndroidUtilities.runOnUIThread(refreshReal, 160);
    }

    private void select(int tab) {
        if (pendingTab == tab) return;
        tabStrip.select(tab, true);
        final float[] from = new float[icons.length];
        for (int i = 0; i < icons.length; i++) {
            from[i] = icons[i].progress;
            icons[i].setSelected(i == tab);
        }
        tabAnimator = OriGramPreviewEditor.selectionAnimator(tabAnimator, animator -> {
            float t = (Float) animator.getAnimatedValue();
            for (int i = 0; i < icons.length; i++) {
                icons[i].progress = from[i] + ((i == tab ? 1f : 0f) - from[i]) * t;
                icons[i].invalidate();
            }
        });
        tabAnimator.start();
        if (bodyMorph != null) {
            pendingTab = selected == tab ? -1 : tab;
            updateResetHeader();
            return;
        }
        if (selected == tab) {
            pendingTab = -1;
            updateResetHeader();
            return;
        }
        if (selected < 0 || !isAttachedToWindow()) {
            selected = tab;
            pendingTab = -1;
            updateResetHeader();
            buildControls();
            return;
        }
        startBodyMorph(tab);
    }

    private int capsuleSurface() {
        int surface = color(Theme.key_windowBackgroundWhite);
        return surface == color(Theme.key_dialogBackground)
                ? color(Theme.key_windowBackgroundGray) : surface;
    }

    private ArrayList<OriGramControlMorph.Tile> captureTiles() {
        return OriGramControlMorph.captureScroll(controlsScroll, capsuleSurface(), view -> {
            if (view instanceof OriGramToggleButton || view instanceof OriGramCapsuleSlider
                    || view instanceof OriGramDropdown
                    || (view instanceof LinearLayout && view.getBackground() != null))
                return OriGramControlMorph.CAPSULE;
            return view instanceof ViewGroup && !(view instanceof SwipeGestureSettingsView)
                    && !(view.getTag() instanceof String)
                    ? OriGramControlMorph.GROUP : OriGramControlMorph.ARTWORK;
        });
    }

    private void startBodyMorph(int tab) {
        ArrayList<OriGramControlMorph.Tile> from = captureTiles();
        int generation = ++bodyGeneration;
        if (from != null && !from.isEmpty()) bodyMorph = new OriGramControlMorph.Motion(from);
        selected = tab;
        pendingTab = -1;
        updateResetHeader();
        buildControls();
        if (bodyMorph == null) return;
        OriGramControlMorph.Motion morph = bodyMorph;
        controlsScroll.invalidate();
        androidx.core.view.OneShotPreDrawListener.add(controlsScroll, () -> {
            if (generation != bodyGeneration || bodyMorph != morph || !isAttachedToWindow()) return;
            ArrayList<OriGramControlMorph.Tile> to = captureTiles();
            if (to == null) {
                finishBodyMorph(morph);
                return;
            }
            morph.setTarget(to);
            ValueAnimator animator = OriGramControlMorph.animator();
            bodyAnimator = animator;
            animator.addUpdateListener(animation -> {
                morph.setProgress((Float) animation.getAnimatedValue());
                controlsScroll.invalidate();
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (bodyAnimator != animator) return;
                    bodyAnimator = null;
                    finishBodyMorph(morph);
                }
            });
            animator.start();
        });
    }

    private void finishBodyMorph(OriGramControlMorph.Motion morph) {
        if (bodyMorph != morph) return;
        bodyMorph = null;
        controlsScroll.invalidate();
        int next = pendingTab;
        pendingTab = -1;
        if (next >= 0 && next != selected && isAttachedToWindow()) startBodyMorph(next);
        else updateResetHeader();
    }

    private void cancelBodyMorph() {
        bodyGeneration++;
        ValueAnimator old = bodyAnimator;
        bodyAnimator = null;
        bodyMorph = null;
        if (old != null) old.cancel();
        controlsScroll.invalidate();
    }

    private void addControl(View child) {
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        controls.addView(child, lp);
    }

    private void buildControls() {
        leftSwipeDropdown = rightSwipeDropdown = null;
        controls.removeAllViews();
        if (selected == 0) {
            OriGramToggleButton expanded = new OriGramToggleButton(getContext(), provider,
                    LocaleController.getString(R.string.ChatListExpanded));
            expanded.setLabelIcon(R.drawable.origram_control_list);
            expanded.setChecked(SharedConfig.useThreeLinesLayout);
            expanded.setOnClickListener(v -> {
                SharedConfig.setUseThreeLinesLayout(!SharedConfig.useThreeLinesLayout);
                expanded.setChecked(SharedConfig.useThreeLinesLayout);
                refreshPreview();
            });
            addControl(expanded);
        } else if (selected == 1) {
            OriGramCapsuleSlider slider = new OriGramCapsuleSlider(getContext(), provider,
                    tr("Округлость", "Roundness"), value -> Math.round(value * 100f / 28) + "%", value -> {
                DialogCell.setOriGramAvatarRadius(value);
                for (int i = 0; i < preview.getChildCount(); i++) {
                    DialogCell cell = (DialogCell) preview.getChildAt(i);
                    cell.avatarImage.setRoundRadius(dp(value));
                    cell.invalidate();
                }
                queueRefreshReal();
            }, true, true);
            slider.setLabelIcon(R.drawable.origram_control_roundness);
            slider.setState(0, 28, DialogCell.getOriGramAvatarRadius());
            addControl(slider);
        } else if (selected == 2) {
            OriGramSecondsControl seconds = new OriGramSecondsControl(getContext(), provider,
                    SharedConfig.SECONDS_CHAT_LIST, () -> {
                refreshPreview();
                queueRefreshReal();
            });
            addControl(seconds);
        } else {
            String[] actions = {
                    LocaleController.getString(R.string.SwipeSettingsPin),
                    LocaleController.getString(R.string.SwipeSettingsRead),
                    LocaleController.getString(R.string.SwipeSettingsArchive),
                    LocaleController.getString(R.string.SwipeSettingsMute),
                    LocaleController.getString(R.string.SwipeSettingsDelete),
                    LocaleController.getString(R.string.SwipeSettingsFolders),
                    tr("Нет действия", "No action")
            };
            leftSwipeDropdown = gestureDropdown(false, actions);
            rightSwipeDropdown = gestureDropdown(true, actions);
            addControl(leftSwipeDropdown);
            addControl(rightSwipeDropdown);
        }
        controlsScroll.scrollTo(0, 0);
        requestLayout();
    }

    private OriGramDropdown gestureDropdown(boolean right, String[] actions) {
        if (gestureOverlay == null && getParent() instanceof FrameLayout) {
            gestureOverlay = new org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay(getContext());
            ((FrameLayout) getParent()).addView(gestureOverlay, new FrameLayout.LayoutParams(-1, -1));
        }
        OriGramDropdown dropdown = new OriGramDropdown(getContext(), provider,
                right ? tr("Свайп вправо", "Swipe right") : tr("Свайп влево", "Swipe left"), actions,
                i -> SharedConfig.getConfiguredChatSwipeAction(account, right) == i, i -> {
                    clearPreviewSwipe();
                    SharedConfig.updateChatListSwipeSetting(right, i);
                    if (leftSwipeDropdown != null) leftSwipeDropdown.refresh();
                    if (rightSwipeDropdown != null) rightSwipeDropdown.refresh();
                    queueRefreshReal();
                }, false, null);
        dropdown.setLabelIcon(right ? R.drawable.origram_control_swipe_right : R.drawable.origram_control_swipe_left);
        dropdown.setStandaloneOverlay(gestureOverlay);
        return dropdown;
    }

    private void updateResetHeader() {
        if (selected < 0) return;
        int target = pendingTab >= 0 ? pendingTab : selected;
        titleMotion.show(title, resetMode ? OriGramSettingsStrings.ogText("effects_reset_hint") : titles[target],
                resetMode ? 15 : 20, target);
        reset.setActive(resetMode);
    }

    private void setResetMode(boolean enabled) {
        resetMode = enabled;
        resetTap = false;
        updateResetHeader();
    }

    private boolean hitsControl(float x, float y) {
        for (int i = 0; i < controls.getChildCount(); i++) {
            View child = controls.getChildAt(i);
            int[] location = new int[2];
            child.getLocationOnScreen(location);
            if (child.getVisibility() == VISIBLE && x >= location[0] && x < location[0] + child.getWidth()
                    && y >= location[1] && y < location[1] + child.getHeight()) return true;
        }
        return false;
    }

    private void showResetOptions() {
        if (!(getParent() instanceof FrameLayout)) return;
        resetMenuOverlay.show((FrameLayout) getParent(), reset, provider,
                new String[]{"effects_reset_tab", "effects_reset_all", "effects_reset_one"}, action -> {
                    if (action == 2) setResetMode(true);
                    else {
                        setResetMode(false);
                        resetSettings(action == 1);
                    }
                });
    }

    private void resetSettings(boolean all) {
        if (all || selected == 0) SharedConfig.setUseThreeLinesLayout(false);
        if (all || selected == 1) DialogCell.setOriGramAvatarRadius(28);
        if (all || selected == 2) SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT_LIST, false);
        if (all || selected == 3) SharedConfig.updateChatListSwipeSetting(-1);
        refreshPreview();
        queueRefreshReal();
        buildControls();
    }

    @Override protected void onDetachedFromWindow() {
        resetMenuOverlay.dispose();
        clearPreviewSwipe();
        if (gestureOverlay != null) {
            gestureOverlay.close(false);
            if (gestureOverlay.getParent() instanceof ViewGroup)
                ((ViewGroup) gestureOverlay.getParent()).removeView(gestureOverlay);
            gestureOverlay = null;
        }
        pendingTab = -1;
        cancelBodyMorph();
        OriGramPreviewEditor.resetPage(controlsScroll);
        if (tabAnimator != null) tabAnimator.cancel();
        titleMotion.cancel(title);
        super.onDetachedFromWindow();
    }

    private final class TabIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int kind;
        float progress;
        TabIcon(Context context, int kind) { super(context); this.kind = kind; setFocusable(true); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            c.save();
            c.translate(getWidth() / 2f - dp(12), getHeight() / 2f - dp(12));
            c.scale(dp(24) / 24f, dp(24) / 24f);
            paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(
                    color(Theme.key_windowBackgroundWhiteGrayText), color(Theme.key_featuredStickers_addButton), progress));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            path.reset();
            switch (kind) {
                case 0:
                    for (int y : new int[]{5, 12, 19}) {
                        c.drawCircle(4, y, 1, paint);
                        c.drawLine(9, y, 21, y, paint);
                    } break;
                case 1:
                    c.drawCircle(12, 8, 4, paint);
                    c.drawRoundRect(4, 14, 20, 22, 4, 4, paint); break;
                case 2:
                    path.moveTo(2, 12); path.quadTo(12, -1, 22, 12);
                    path.quadTo(12, 25, 2, 12); c.drawPath(path, paint);
                    c.drawCircle(12, 12, 3, paint); break;
                default:
                    c.drawLine(3, 12, 21, 12, paint);
                    path.moveTo(7, 8); path.lineTo(3, 12); path.lineTo(7, 16);
                    path.moveTo(17, 8); path.lineTo(21, 12); path.lineTo(17, 16);
                    c.drawPath(path, paint); break;
            }
            c.restore();
        }
    }
}
