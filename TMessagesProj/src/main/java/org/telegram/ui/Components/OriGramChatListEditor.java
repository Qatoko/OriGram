package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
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
    private BodyMorph bodyMorph;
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
                    bodyMorph.draw(canvas);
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

    private Bitmap captureControl(View view) {
        if (view == null || view.getWidth() <= 0 || view.getHeight() <= 0) return null;
        try {
            Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(bitmap));
            return bitmap;
        } catch (OutOfMemoryError | RuntimeException ignored) {
            // Fall back to an immediate replacement rather than a blank frame.
            return null;
        }
    }

    private void startBodyMorph(int tab) {
        View old = controls.getChildCount() == 0 ? null : controls.getChildAt(0);
        Bitmap from = captureControl(old);
        int generation = ++bodyGeneration;
        if (from != null) {
            bodyMorph = new BodyMorph(from, old.getLeft(), old.getTop() - controlsScroll.getScrollY());
        }
        selected = tab;
        pendingTab = -1;
        updateResetHeader();
        buildControls();
        if (bodyMorph == null) return;
        BodyMorph morph = bodyMorph;
        controlsScroll.invalidate();
        androidx.core.view.OneShotPreDrawListener.add(controlsScroll, () -> {
            if (generation != bodyGeneration || bodyMorph != morph || !isAttachedToWindow()) return;
            View incoming = controls.getChildCount() == 0 ? null : controls.getChildAt(0);
            morph.to = captureControl(incoming);
            if (morph.to == null) {
                finishBodyMorph(morph);
                return;
            }
            morph.toX = incoming.getLeft();
            morph.toY = incoming.getTop();
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            bodyAnimator = animator;
            animator.setDuration(300);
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

    private void finishBodyMorph(BodyMorph morph) {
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
        if (old != null) old.cancel();
        bodyMorph = null;
        controlsScroll.invalidate();
    }

    /** Morph the stable outer capsule independently of the changing control artwork.
     * Text and icons fade through the solid surface rather than through an empty page. */
    private final class BodyMorph {
        final Bitmap from;
        Bitmap to;
        final float fromX, fromY;
        float toX, toY, progress;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF bounds = new RectF();
        final Path clip = new Path();

        BodyMorph(Bitmap from, float x, float y) {
            this.from = from;
            fromX = x;
            fromY = y;
        }

        private float ease(float t) {
            t = Math.max(0f, Math.min(1f, t));
            return t * t * (3f - 2f * t);
        }

        private float mix(float a, float b, float t) { return a + (b - a) * t; }

        private int surface(Bitmap bitmap) {
            int sample = bitmap.getPixel(bitmap.getWidth() / 2, Math.min(dp(2), bitmap.getHeight() - 1));
            return android.graphics.Color.alpha(sample) == 255 ? sample : color(Theme.key_windowBackgroundWhite);
        }

        void draw(Canvas canvas) {
            if (to == null || progress <= 0f) {
                paint.setAlpha(255);
                canvas.drawBitmap(from, fromX, fromY, paint);
                return;
            }
            if (progress >= 1f) {
                paint.setAlpha(255);
                canvas.drawBitmap(to, toX, toY, paint);
                return;
            }
            float t = ease(progress);
            float x = mix(fromX, toX, t);
            float y = mix(fromY, toY, t);
            float w = mix(from.getWidth(), to.getWidth(), t);
            float h = mix(from.getHeight(), to.getHeight(), t);
            bounds.set(x, y, x + w, y + h);
            float radius = Math.min(dp(16), h / 2f);
            int save = canvas.save();
            clip.rewind();
            clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            canvas.clipPath(clip);
            paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(surface(from), surface(to), t));
            // Where a control is a composite (seconds or gestures), let its
            // actual artwork take over the temporary capsule at each endpoint.
            float bridge = Math.min(1f, Math.min(progress / .18f, (1f - progress) / .18f));
            paint.setAlpha(Math.round(255f * bridge));
            canvas.drawRoundRect(bounds, radius, radius, paint);
            // Keep each control's text and icons at their natural size.
            // Only the capsule geometry changes; there is no squashing.
            paint.setAlpha(Math.round(255f * (1f - ease(progress / .5f))));
            canvas.drawBitmap(from, x + (w - from.getWidth()) / 2f,
                    y + (h - from.getHeight()) / 2f, paint);
            paint.setAlpha(Math.round(255f * ease((progress - .5f) / .5f)));
            canvas.drawBitmap(to, x + (w - to.getWidth()) / 2f,
                    y + (h - to.getHeight()) / 2f, paint);
            canvas.restoreToCount(save);
            paint.setAlpha(255);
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
