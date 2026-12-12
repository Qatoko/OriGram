package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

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
import org.telegram.ui.ActionBar.BottomSheet;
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
    private final TabIcon[] icons = new TabIcon[4];
    private final TextView title;
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private final String[] titles;
    private int selected = -1;
    private ValueAnimator tabAnimator;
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
    private String tr(String ru, String en) { return russian ? ru : en; }

    public static BottomSheet create(Context context, int account, Theme.ResourcesProvider provider) {
        BottomSheet sheet = new BottomSheet(context, false, provider);
        sheet.setCustomView(new OriGramChatListEditor(context, account, provider));
        sheet.fixNavigationBarKey(Theme.key_dialogBackground);
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramCompactHandlePadding(true);
        sheet.setApplyTopPadding(false);
        return sheet;
    }

    private OriGramChatListEditor(Context context, int account, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        this.account = account;
        titles = new String[]{tr("Компоновка", "Layout"), tr("Аватарки", "Avatars"),
                tr("Отображение", "Display"), tr("Жесты", "Gestures")};
        setOrientation(VERTICAL);
        setBackgroundColor(color(Theme.key_dialogBackground));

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
                DialogCell.CustomDialog dialog = sample(position % CYCLE_COUNT);
                cell.setDialog(dialog);
                cell.setContentDescription(dialog.name + ", " + dialog.message);
                cell.requestLayout();
            }
        };
        preview.setAdapter(adapter);
        addView(preview, new LayoutParams(-1, previewHeight()));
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

        FrameLayout header = new FrameLayout(context);
        title = new TextView(context);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(color(Theme.key_dialogTextBlack));
        header.addView(title, LayoutHelper.createFrame(-1, 48, Gravity.CENTER, 52, 0, 52, 0));
        ImageView reset = new ImageView(context);
        reset.setImageResource(R.drawable.msg_reset);
        reset.setScaleType(ImageView.ScaleType.CENTER);
        reset.setColorFilter(color(Theme.key_dialogTextBlack));
        reset.setContentDescription(LocaleController.getString(R.string.Reset));
        reset.setOnClickListener(v -> resetSelected());
        header.addView(reset, LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        addView(header, new LayoutParams(-1, dp(48)));

        LinearLayout tabs = new LinearLayout(context) {
            final Paint dividers = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                OriGramPreviewEditor.drawTabDividers(canvas, this, dividers, color(Theme.key_dialogTextBlack));
            }
        };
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
        addView(tabs, tabParams);

        controls = new LinearLayout(context);
        controls.setOrientation(VERTICAL);
        controls.setPadding(dp(12), 0, dp(12), dp(12));
        addView(controls, new LayoutParams(-1, -2));
        select(0);
    }

    private int previewHeight() {
        return 4 * (dp(SharedConfig.useThreeLinesLayout ? 76 : 70) + 1);
    }

    private DialogCell.CustomDialog sample(int index) {
        DialogCell.CustomDialog d = new DialogCell.CustomDialog();
        d.id = 100 + index;
        d.date = (int) (System.currentTimeMillis() / 1000) - index * 137;
        d.previewAvatarRes = R.drawable.origram_weather_preview_cat;
        switch (index) {
            case 0:
                d.name = tr("Мастерская", "Workshop");
                d.message = tr("Сегодня наконец-то сложили журавлика 🪽", "We finally folded a paper crane today 🪽");
                d.pinned = true; d.unread_count = 3; break;
            case 1:
                d.name = "Джипти";
                d.message = tr("Ты уже шестой раз сказал «последняя правка»", "You've said ‘one last change’ six times already");
                d.sent = DialogCell.SENT_STATE_READ; break;
            case 2:
                d.name = tr("Палата № 404", "Room 404");
                d.message = tr("Кот: Я случайно удалил интернет", "Cat: I accidentally deleted the internet");
                d.muted = true; d.unread_count = 128; break;
            case 3:
                d.name = tr("Очень длинное название творческого объединения", "A very long name for a creative collective");
                d.message = tr("Иногда одна маленькая идея превращается в огромный проект, и в итоге снова никто не спит", "Sometimes one small idea turns into a huge project and nobody gets any sleep");
                d.unread_count = 9999; break;
            case 4:
                d.name = tr("Бумажные истории", "Paper stories");
                d.message = tr("Фотография", "Photo");
                d.verified = true; d.isMedia = true; break;
            case 5:
                d.name = tr("Аноним", "Anonymous");
                d.message = tr("Пароль от холодильника — секрет", "The fridge password is confidential");
                d.type = 2; break;
            case 6:
                d.name = tr("Ночные мысли", "Night thoughts");
                d.message = tr("А что, если начать всё с чистого листа?", "What if we start with a clean sheet?");
                d.previewDraft = true; break;
            case 7:
                d.name = tr("Звук из ниоткуда", "Sound from nowhere");
                d.message = tr("Голосовое сообщение", "Voice message");
                d.isMedia = true; d.sent = DialogCell.SENT_STATE_SENT; break;
            case 8:
                d.name = tr("Оригами", "Origami");
                d.message = tr("Не разворачивай меня, я только сложился", "Don't unfold me, I've only just folded");
                d.sent = DialogCell.SENT_STATE_PROGRESS; break;
            case 9:
                d.name = tr("Связь с космосом", "Space communications");
                d.message = tr("Алло, Земля?", "Hello, Earth?");
                d.previewError = true; break;
            case 10:
                d.name = tr("Чат без звука", "Silent chat");
                d.message = tr("Здесь подозрительно тихо", "It's suspiciously quiet in here");
                d.muted = true; d.pinned = true; d.date -= 86400 * 2; break;
            default:
                d.name = tr("Кот", "Cat");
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
        if (selected == tab) return;
        selected = tab;
        titleMotion.show(title, titles[tab], 20);
        final float[] from = new float[icons.length];
        for (int i = 0; i < icons.length; i++) {
            from[i] = icons[i].progress;
            icons[i].setSelected(i == tab);
        }
        tabAnimator = OriGramPreviewEditor.selectionAnimator(tabAnimator, animator -> {
            float t = (Float) animator.getAnimatedValue();
            for (int i = 0; i < icons.length; i++) {
                icons[i].progress = from[i] + ((i == selected ? 1f : 0f) - from[i]) * t;
                icons[i].invalidate();
            }
        });
        tabAnimator.start();
        buildControls();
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
            OriGramToggleButton seconds = new OriGramToggleButton(getContext(), provider,
                    LocaleController.getString(R.string.OriGramShowSeconds));
            seconds.setChecked(SharedConfig.oriGramShowSeconds);
            seconds.setOnClickListener(v -> {
                SharedConfig.toggleOriGramShowSeconds();
                seconds.setChecked(SharedConfig.oriGramShowSeconds);
                refreshPreview();
                queueRefreshReal();
            });
            addControl(seconds);
        } else {
            addControl(new SwipeGestureSettingsView(getContext(), account));
        }
        OriGramPreviewEditor.enter(controls);
    }

    private void resetSelected() {
        if (selected == 0) SharedConfig.setUseThreeLinesLayout(false);
        else if (selected == 1) DialogCell.setOriGramAvatarRadius(28);
        else if (selected == 2 && SharedConfig.oriGramShowSeconds) SharedConfig.toggleOriGramShowSeconds();
        else if (selected == 3) SharedConfig.updateChatListSwipeSetting(-1);
        refreshPreview();
        queueRefreshReal();
        buildControls();
    }

    @Override protected void onDetachedFromWindow() {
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
