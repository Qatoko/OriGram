package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import java.util.ArrayList;
import android.graphics.RectF;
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
    private final TextView title;
    private final OriGramPreviewEditor.ResetButton reset;
    private final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
    private boolean resetMode;
    private float resetDownX, resetDownY;
    private boolean resetTap;
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private final String[] titles;
    private int selected = -1, pendingTab = -1;
    private final OriGramPreviewEditor.TabStrip tabStrip;
    private ValueAnimator tabAnimator, bodyAnimator;
    private ControlMorph bodyMorph;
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
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (getParent() != null) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                    else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                        getParent().requestDisallowInterceptTouchEvent(false);
                }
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
                OriGramSheetMotion.drawHandle(canvas, paint, getWidth() / 2f, dp(5),
                        color(Theme.key_dialogTextGray2), 96);
            }
        };
        handle.setContentDescription(LocaleController.getString(R.string.Close));
        handle.setClickable(true);
        handle.setOnClickListener(v -> {});
        panel.addView(handle, new LayoutParams(-1, dp(12)));
        FrameLayout header = new FrameLayout(context);
        title = new TextView(context);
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
        tabs.setTabGestures(i -> tabs.select(i < 0 ? (pendingTab >= 0 ? pendingTab : selected) : i, true), this::select);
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
                    int save = canvas.save();
                    canvas.translate(getScrollX(), getScrollY());
                    canvas.clipRect(0, 0, getWidth(), getHeight());
                    bodyMorph.draw(canvas);
                    canvas.restoreToCount(save);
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
        controlsScroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
        panel.addView(controlsScroll, new LayoutParams(-1, -2));
        select(0);
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    /** Same four native sample rows, but no gestures or nested scrolling in Personalization. */
    public static final class PassivePreview extends LinearLayout {
        private final DialogCell[] cells = new DialogCell[4];
        private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
        private final Theme.ResourcesProvider provider;
        public PassivePreview(Context context, int account, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setOrientation(VERTICAL);
            setContentDescription(LocaleController.getString(R.string.ChatList));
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
        public void refresh() {
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
            for (int i = 0; i < cells.length; i++) {
                cells[i].setDialog(sample(i, russian));
                cells[i].requestLayout();
                cells[i].invalidate();
            }
            requestLayout();
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }
    }

    public void updateInsets(int top, int bottom) {
        setPadding(0, Math.max(0, top), 0, 0);
        panel.setPadding(0, 0, 0, Math.max(dp(8), bottom));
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

    public void animateClose(int targetY, Runnable finish) {
        pendingTab = -1;
        cancelBodyMorph();
        resetMenuOverlay.close(false);
        panel.animate().cancel();
        preview.animate().cancel();
        panel.animate().translationY(panel.getHeight()).alpha(0).setDuration(240)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        int[] here = new int[2];
        int[] root = new int[2];
        preview.getLocationOnScreen(here);
        getLocationOnScreen(root);
        float destination = targetY < 0 ? preview.getTranslationY() : preview.getTranslationY() + targetY - here[1] + root[1];
        preview.animate().translationY(destination).alpha(targetY < 0 ? 0f : 1f).setDuration(240)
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

    private ArrayList<ControlTile> captureTiles() {
        if (controlsScroll.getChildCount() == 0 || controlsScroll.getWidth() == 0 || controlsScroll.getHeight() == 0) return null;
        ArrayList<ControlTile> tiles = new ArrayList<>();
        View root = controlsScroll.getChildAt(0);
        try {
            collectTiles(root, root.getLeft() - controlsScroll.getScrollX(),
                    root.getTop() - controlsScroll.getScrollY(), tiles);
        } catch (OutOfMemoryError | RuntimeException ignored) {
            return null;
        }
        tiles.sort((a, b) -> {
            int row = Float.compare(a.bounds.top, b.bounds.top);
            return row != 0 ? row : Float.compare(a.bounds.left, b.bounds.left);
        });
        return tiles;
    }

    private void collectTiles(View view, int x, int y, ArrayList<ControlTile> result) {
        int w = view.getWidth(), h = view.getHeight();
        if (view.getVisibility() != View.VISIBLE || w <= 0 || h <= 0
                || x >= controlsScroll.getWidth() || x + w <= 0
                || y >= controlsScroll.getHeight() || y + h <= 0) return;
        boolean capsule = view instanceof OriGramToggleButton
                || view instanceof OriGramCapsuleSlider || view instanceof OriGramDropdown
                || (view instanceof LinearLayout && view.getBackground() != null);
        // Flatten layout rows and columns, but keep compound sliders intact.
        if (!capsule && view instanceof ViewGroup && !(view instanceof SwipeGestureSettingsView) && !(view.getTag() instanceof String)) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                collectTiles(child, x + child.getLeft() - group.getScrollX(),
                        y + child.getTop() - group.getScrollY(), result);
            }
            return;
        }
        if ((long) w * h > 2_000_000L) throw new IllegalStateException("Weather control too large");
        Bitmap image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image));
        int surface = image.getPixel(w / 2, Math.min(dp(2), h - 1));
        if (Color.alpha(surface) != 255) surface = capsuleSurface();
        result.add(new ControlTile(image, new RectF(x, y, x + w, y + h),
                capsule, surface, view.getAlpha()));
    }

    private void startBodyMorph(int tab) {
        ArrayList<ControlTile> from = captureTiles();
        int generation = ++bodyGeneration;
        if (from != null && !from.isEmpty()) bodyMorph = new ControlMorph(from);
        selected = tab;
        pendingTab = -1;
        updateResetHeader();
        buildControls();
        if (bodyMorph == null) return;
        ControlMorph morph = bodyMorph;
        controlsScroll.invalidate();
        androidx.core.view.OneShotPreDrawListener.add(controlsScroll, () -> {
            if (generation != bodyGeneration || bodyMorph != morph || !isAttachedToWindow()) return;
            ArrayList<ControlTile> to = captureTiles();
            if (to == null) {
                finishBodyMorph(morph);
                return;
            }
            morph.setTarget(to);
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            bodyAnimator = animator;
            animator.setDuration(300L);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            animator.addUpdateListener(animation -> {
                morph.progress = (Float) animation.getAnimatedValue();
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

    private void finishBodyMorph(ControlMorph morph) {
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

    private final class ControlTile {
        final Bitmap image;
        final RectF bounds;
        final boolean capsule;
        final int surface;
        final float alpha;

        ControlTile(Bitmap image, RectF bounds, boolean capsule, int surface, float alpha) {
            this.image = image;
            this.bounds = bounds;
            this.capsule = capsule;
            this.surface = surface;
            this.alpha = alpha;
        }
    }

    private final class ControlMorph {
        final ArrayList<ControlTile> from;
        ArrayList<ControlTile> to;
        final ArrayList<ControlTile[]> pairs = new ArrayList<>();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final PorterDuffXfermode additive = new PorterDuffXfermode(PorterDuff.Mode.ADD);
        final RectF rect = new RectF();
        final Path clip = new Path();
        float progress;

        ControlMorph(ArrayList<ControlTile> from) { this.from = from; }

        void setTarget(ArrayList<ControlTile> target) {
            to = target;
            boolean[] used = new boolean[to.size()];
            // Match nearby visual positions. Section labels never morph into buttons.
            for (ControlTile old : from) {
                int best = -1;
                float score = Float.MAX_VALUE;
                for (int i = 0; i < to.size(); i++) {
                    ControlTile next = to.get(i);
                    if (used[i] || old.capsule != next.capsule) continue;
                    float dy = Math.abs(old.bounds.centerY() - next.bounds.centerY());
                    float dx = Math.abs(old.bounds.centerX() - next.bounds.centerX());
                    float cost = dy + dx * .55f + Math.abs(old.bounds.width() - next.bounds.width()) * .10f;
                    if (dy <= dp(100) && cost < score) { best = i; score = cost; }
                }
                ControlTile next = best < 0 ? null : to.get(best);
                if (best >= 0) used[best] = true;
                pairs.add(new ControlTile[]{old, next});
            }
            for (int i = 0; i < to.size(); i++) {
                if (!used[i]) pairs.add(new ControlTile[]{null, to.get(i)});
            }
        }

        private float ease(float t) {
            t = Math.max(0f, Math.min(1f, t));
            return t * t * (3f - 2f * t);
        }

        private float mix(float a, float b, float t) { return a + (b - a) * t; }

        private void image(Canvas canvas, ControlTile tile, RectF bounds, float opacity) {
            paint.setAlpha(Math.round(255f * tile.alpha * opacity));
            // Keep text/icons at natural size while the capsule changes shape.
            canvas.drawBitmap(tile.image, bounds.centerX() - tile.image.getWidth() / 2f,
                    bounds.centerY() - tile.image.getHeight() / 2f, paint);
        }

        void draw(Canvas canvas) {
            if (to == null || progress <= 0f || progress >= 1f) {
                for (ControlTile tile : progress >= 1f && to != null ? to : from) {
                    image(canvas, tile, tile.bounds, 1f);
                }
                return;
            }
            float t = ease(progress);
            for (ControlTile[] pair : pairs) if (pair[1] == null) drawPair(canvas, pair[0], null, t);
            for (ControlTile[] pair : pairs) if (pair[0] != null && pair[1] != null) drawPair(canvas, pair[0], pair[1], t);
            for (ControlTile[] pair : pairs) if (pair[0] == null) drawPair(canvas, null, pair[1], t);
        }

        private void drawPair(Canvas canvas, ControlTile old, ControlTile next, float t) {
            ControlTile tile = old != null ? old : next;
            float opacity = 1f;
            if (old != null && next != null) {
                rect.set(mix(old.bounds.left, next.bounds.left, t),
                        mix(old.bounds.top, next.bounds.top, t),
                        mix(old.bounds.right, next.bounds.right, t),
                        mix(old.bounds.bottom, next.bounds.bottom, t));
            } else {
                opacity = old != null ? 1f - t : t;
                rect.set(tile.bounds);
                if (tile.capsule) rect.inset(0, tile.bounds.height() * .30f * (1f - opacity));
            }
            int save = canvas.save();
            if (tile.capsule) {
                float radius = Math.min(dp(16), Math.min(rect.width(), rect.height()) / 2f);
                clip.rewind();
                clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
                canvas.clipPath(clip);
                if (old != null && next != null) {
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, t));
                    paint.setAlpha(Math.round(255f * mix(old.alpha, next.alpha, t)));
                    canvas.drawRoundRect(rect, radius, radius, paint);
                }
            }
            if (old != null && next != null) {
                // Crossfade the artwork over the entire motion, without the near-empty
                // midpoint of a sequential fade. Add premultiplied samples on an
                // isolated layer so the incoming opaque capsule cannot erase the old text.
                int artwork = canvas.saveLayer(rect, null);
                image(canvas, old, rect, 1f - t);
                paint.setXfermode(additive);
                image(canvas, next, rect, t);
                paint.setXfermode(null);
                canvas.restoreToCount(artwork);
            } else {
                image(canvas, tile, rect, opacity);
            }
            canvas.restoreToCount(save);
        }
    }

    private void addControl(View child) {
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.bottomMargin = dp(6);
        controls.addView(child, lp);
    }

    private void buildControls() {
        controls.removeAllViews();
        if (selected == 0) {
            OriGramToggleButton expanded = new OriGramToggleButton(getContext(), provider,
                    LocaleController.getString(R.string.ChatListExpanded));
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
            addControl(new SwipeGestureSettingsView(getContext(), account));
        }
        controlsScroll.scrollTo(0, 0);
        requestLayout();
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
