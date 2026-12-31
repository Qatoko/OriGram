package org.telegram.ui.Components;

import org.telegram.tlgen.*;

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
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.ScrollView;
import android.graphics.drawable.GradientDrawable;

import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MediaDataController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.OriGramUnreadOrder;
import org.telegram.messenger.OriGramFolderLayout;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogCell;

/** Local demo rows, optionally using names and avatars from already loaded dialogs. */
public final class OriGramChatListEditor extends OriGramPreviewLayout.Host {
    private static final int SAMPLE_COUNT = 4;
    private final Theme.ResourcesProvider provider;
    private final int account;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
    private final RecyclerView preview;
    private final LinearLayoutManager manager;
    private final RecyclerView.Adapter<RecyclerView.ViewHolder> adapter;
    private final LinearLayout controls;
    // Logical rows survive reparenting into shared settings capsules.
    private final ArrayList<View> controlRows = new ArrayList<>();
    private final OriGramPreviewEditor.Panel panel;
    private final FrameLayout previewArea;
    private final OriGramPreviewSampleSection previewCard;
    private int previewFolder, rememberedPreviewFolder, folderTarget = -1;
    private android.graphics.Bitmap incomingFolder;
    private final ScrollView controlsScroll;
    private final Runnable close;
    private final TabIcon[] icons;
    private final boolean foldersOnly;
    private final OriGramPreviewEditor.TitleView title;
    private final OriGramPreviewEditor.ResetButton reset;
    private final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
    private boolean resetMode;
    private org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay gestureOverlay;
    private OriGramDropdown leftSwipeDropdown, rightSwipeDropdown, priorityDropdown, folderSelectorDropdown, avatarTapDropdown;
    private FilterTabsView folderPreview;
    private ArrayList<Integer> previewOrder;
    private final PreviewPeer[] previewPeers;
    private final ArrayList<PreviewFolder> previewFolders;
    private DialogCell swipeRow;
    private float swipeDownX, swipeDownY, folderOffset, rawPreviewOffset;
    private final OriGramGestureFollow previewFollow = new OriGramGestureFollow(0f, .5f, this::drawPreviewOffset);

    private void drawPreviewOffset(float value) {
        if (folderSwipe) {
            folderOffset = value;
            updateFolderDragIndicator();
            if (preview != null) preview.invalidate();
        } else if (swipeRow != null) {
            movePreviewRow(swipeRow, value);
        }
    }
    private boolean previewSwiping, previewVertical, folderSwipe;
    private ValueAnimator previewSwipeAnimator;
    private float resetDownX, resetDownY;
    private int resetRow = -1;
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private final String[] titles;
    private int selected = -1, pendingTab = -1;
    private final OriGramPreviewEditor.TabStrip tabStrip;
    private ValueAnimator tabAnimator, bodyAnimator;
    private OriGramControlMorph.Motion bodyMorph;
    private int bodyGeneration;
    private androidx.core.view.OneShotPreDrawListener bodyStart, scrollRestore;
    private final android.util.SparseIntArray savedControlScroll = new android.util.SparseIntArray();
    private int builtControlPage = -1;
    private int restoreControlPage = -1;
    private int avatarEditType=-1;
    private final OriGramAvatarShapeEditor[] avatarEditors=new OriGramAvatarShapeEditor[DialogCell.ORIGRAM_AVATAR_COUNT];
    private int lastChatAvatarType=DialogCell.ORIGRAM_AVATAR_PERSON;
    private int lastSystemAvatarType=DialogCell.ORIGRAM_AVATAR_SAVED;
    private boolean refreshRealPending;
    private final Runnable refreshReal = () -> {
        refreshRealPending = false;
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.dialogsNeedReload, true);
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (UserConfig.getInstance(i).isClientActivated()) {
                NotificationCenter.getInstance(i).postNotificationName(NotificationCenter.dialogsNeedReload, true);
                NotificationCenter.getInstance(i).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            }
        }
    };

    private static int dp(float v) { return AndroidUtilities.dp(v); }
    private int color(int key) { return Theme.getColor(key, provider); }
    private String tr(String ru, String en) { return tr(russian, ru, en); }
    private static String tr(boolean russian, String ru, String en) { return russian ? ru : en; }

    public OriGramChatListEditor(Context context, int account, Theme.ResourcesProvider provider, Runnable close) {
        this(context, account, provider, close, false);
    }

    public OriGramChatListEditor(Context context, int account, Theme.ResourcesProvider provider, Runnable close, boolean foldersOnly) {
        super(context);
        this.foldersOnly = foldersOnly;
        icons = new TabIcon[foldersOnly ? 0 : 4];
        this.close = close;
        this.provider = provider;
        this.account = account;
        previewPeers = selectPreviewPeers(account, russian, !foldersOnly);
        previewFolders = selectPreviewFolders(account, russian, foldersOnly);
        titles = new String[]{tr("Компоновка", "Layout"), tr("Аватарки", "Avatars"),
                tr("Отображение", "Display"), tr("Жесты", "Gestures"), tr("Папки", "Folders")};
        setOrientation(VERTICAL);
        setBackgroundColor(OriGramPreviewLayout.previewBackdropColor(provider));
        setClickable(true);
        previewArea = new FrameLayout(context);
        previewArea.setOnClickListener(v -> {if(avatarEditType>=0)openAvatarEditor(-1);else close.run();});
        addView(previewArea, new LayoutParams(-1, 0, 1f));

        previewCard = new OriGramPreviewSampleSection(context, 1_500_000L, false);
        previewCard.setOrientation(VERTICAL);
        previewCard.setBackground(rounded(color(Theme.key_windowBackgroundWhite), 16));
        previewCard.setClipToOutline(true);
        previewCard.setClickable(true);
        previewArea.addView(previewCard, LayoutHelper.createFrame(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL,
                OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_TOP_DP,
                OriGramPreviewLayout.PREVIEW_SIDE_DP, OriGramPreviewLayout.PREVIEW_BOTTOM_DP));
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
                if (incomingFolder != null) canvas.drawBitmap(incomingFolder, 0f, 0f, null);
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
        previewOrder = folderOrder(0);
        adapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return previewOrder.size(); }
            @Override public int getItemViewType(int position) {
                int role=previewOrder.get(position);
                return role+(previewDialog(role,previewPeers,account)!=null?16:0);
            }
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                DialogCell cell = newPreviewCell(parent.getContext(),account,provider);
                cell.useSeparator = true;
                cell.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                return new RecyclerView.ViewHolder(cell) {};
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                DialogCell cell = (DialogCell) holder.itemView;
                cell.setTranslationX(0f);
                bindPreviewCell(cell,previewOrder.get(position),russian,previewPeers,account);
                cell.requestLayout();
            }

            @Override public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
                super.onViewAttachedToWindow(holder);
                // A cached row can return without a rebind after an avatar edit.
                ((DialogCell) holder.itemView).refreshOriGramPreviewAvatarRadius();
            }
        };
        preview.setAdapter(adapter);
        if (!foldersOnly) previewCard.addView(preview, new LayoutParams(-1, 0, 1f));
        previewCard.getLayoutParams().height = previewHeight();
        manager.scrollToPositionWithOffset(0, 0);

        panel = new OriGramPreviewEditor.Panel(context, close, () -> false);
        panel.setOrientation(VERTICAL);
        panel.setClickable(true);
        GradientDrawable surface = new GradientDrawable();
        float corner = dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
        surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
        surface.setColor(OriGramSettingsCapsules.controlSurfaceColor(provider));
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
        reset.setOnClickListener(v -> { if (bodyMorph != null) return; if(avatarEditType>=0){openAvatarEditor(-1);return;} if (resetMode) setResetMode(false); else showResetOptions(); });
        reset.setVisibility(View.GONE);
        panel.addView(header, new LayoutParams(-1, dp(48)));

        OriGramPreviewEditor.TabStrip tabs = new OriGramPreviewEditor.TabStrip(context,
                () -> OriGramSettingsCapsules.controlSurfaceColor(provider));
        tabStrip = tabs;
        tabs.setTabGestures(this::select);
        tabs.setOrientation(HORIZONTAL);
        tabs.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabs.setBackground(OriGramPreviewEditor.tabSurface(OriGramSettingsCapsules.sectionSurfaceColor(provider)));
        for (int i = 0; i < icons.length; i++) {
            final int index = i;
            icons[i] = new TabIcon(context, i);
            icons[i].setContentDescription(titles[i]);
            icons[i].setOnClickListener(v -> select(index));
            tabs.addView(icons[i], new LinearLayout.LayoutParams(0, -1, 1));
        }
        LayoutParams tabParams = new LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
        tabParams.setMargins(dp(12), 0, dp(12), dp(6));
        if (!foldersOnly) panel.addView(tabs, tabParams);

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
                        resetRow = hitControl(resetDownX, resetDownY);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.hypot(event.getRawX() - resetDownX, event.getRawY() - resetDownY)
                                > ViewConfiguration.get(getContext()).getScaledTouchSlop()) resetRow = -1;
                        return true;
                    case MotionEvent.ACTION_UP:
                        boolean apply = resetRow >= 0 && resetRow == hitControl(event.getRawX(), event.getRawY());
                        resetRow = -1;
                        if (apply) {
                            if (selected == 1) resetAvatarAt(event.getRawX(), event.getRawY());
                            else if (selected == 0) resetLayoutAt(event.getRawY());
                            else if (selected == 4) resetFolderAt(event.getRawY());
                            else if (selected == 3) resetGestureAt(event.getRawY());
                            else if (selected == 2) resetDisplayAt(event.getRawY());
                            else resetSettings(false);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_POINTER_DOWN:
                        resetRow = -1;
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
        panel.setResetHold((x, y) -> {
            if (!OriGramPreviewEditor.resetHit(controlsScroll, x, y)) return null;
            int index = hitControl(x, y);
            if (index < 0 || index >= controlRows.size()) return null;
            View control = controlRows.get(index);
            if (!OriGramPreviewEditor.resetHit(control, x, y)) return null;
            int tab = selected;
            if (tab == 1 && (index == 0 || index >= 3) || tab == 4 && index < 3) return null;
            if (!(control instanceof OriGramToggleButton || control instanceof OriGramDropdown
                    || control instanceof OriGramSecondsControl || control instanceof OriGramCapsuleSlider)) return null;
            return new OriGramPreviewEditor.ResetTarget(control, () -> {
                if (selected != tab || !controlRows.contains(control)) return;
                int[] location = new int[2];
                control.getLocationOnScreen(location);
                float cy = location[1] + control.getHeight() / 2f;
                if (tab == 1) resetAvatarAt(location[0] + control.getWidth() / 2f, cy);
                else if (tab == 0) resetLayoutAt(cy);
                else if (tab == 4) resetFolderAt(cy);
                else if (tab == 3) resetGestureAt(cy);
                else if (tab == 2) resetDisplayAt(cy);
            });
        }, target -> {
            if (getParent() instanceof FrameLayout)
                resetMenuOverlay.showControl((FrameLayout) getParent(), target, provider,
                        () -> resetSettings(false), foldersOnly ? null : () -> resetSettings(true));
        }, () -> avatarEditType < 0 && pendingTab < 0 && bodyMorph == null && !resetMenuOverlay.isOpen()
                && (gestureOverlay == null || !gestureOverlay.isOpened()) && getParent() instanceof FrameLayout);
        if (!foldersOnly) panel.setBodyTabGestures(controlsScroll, tabStrip,
                () -> selected, this::select,
                () -> avatarEditType<0 && !resetMode && pendingTab < 0 && bodyMorph == null && !resetMenuOverlay.isOpen()
                        && (gestureOverlay == null || !gestureOverlay.isOpened()),
                view -> view instanceof FolderArrangementPreview);
        select(foldersOnly ? 4 : 0);
    }

    private static void movePreviewRow(DialogCell row, float offset) {
        if (row.getTranslationX() != 0f && offset != 0f
                && Math.signum(row.getTranslationX()) != Math.signum(offset)) {
            row.resetOriGramPreviewSwipe();
        }
        row.setSliding(offset != 0f);
        row.setTranslationX(offset);
    }

    private static boolean previewSwipeReachedThreshold(DialogCell row, float offset) {
        return row != null && Math.abs(offset) >= row.getMeasuredWidth() * DialogCell.SWIPE_REVEAL_THRESHOLD;
    }

    private boolean handlePreviewSwipe(RecyclerView list, MotionEvent event) {
        int type = event.getActionMasked();
        if (type == MotionEvent.ACTION_DOWN) {
            previewCard.finishContentChange();
            clearPreviewSwipe();
            swipeDownX = event.getX();
            swipeDownY = event.getY();
            View child = list.findChildViewUnder(swipeDownX, swipeDownY);
            swipeRow = child instanceof DialogCell ? (DialogCell) child : null;
            previewSwiping = false;
            previewVertical = folderPreview != null && folderPreview.isAnimatingIndicator();
            return false;
        }
        if (type == MotionEvent.ACTION_MOVE && !previewVertical) {
            float dx = event.getX() - swipeDownX, dy = event.getY() - swipeDownY;
            if (!previewSwiping) {
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
                if (Math.abs(dx) <= Math.abs(dy)) { previewVertical = true; return false; }
                int action = foldersOnly ? SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS
                        : SharedConfig.getConfiguredChatSwipeAction(account, dx > 0);
                if (action == SharedConfig.CHAT_SWIPE_NONE
                        || swipeRow == null && action != SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS) {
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
                int count = previewFolders.size();
                int target = count <= 1 ? -1 : previewFolder + (dx < 0 ? 1 : -1);
                if (folderPreview != null) {
                    target = folderPreview.getNextPageId(dx < 0, SharedConfig.isOriGramLoopFolders());
                } else if (count > 1 && SharedConfig.isOriGramLoopFolders()) {
                    target = (target + count) % count;
                }
                if (target >= count) target = -1;
                if (target < 0 || dx == 0f) {
                    resetFolderDrag();
                } else {
                    if (target != folderTarget) {
                        resetFolderDrag();
                        folderTarget = target;
                        incomingFolder = renderFolderPage(target, list.getWidth(), list.getHeight());
                    }
                    rawPreviewOffset = Math.max(-list.getWidth(), Math.min(list.getWidth(), dx));
                    previewFollow.setTarget(rawPreviewOffset);
                }
                list.invalidate();
            } else if (swipeRow != null) {
                int action = SharedConfig.getConfiguredChatSwipeAction(account, dx > 0);
                rawPreviewOffset = action == SharedConfig.CHAT_SWIPE_NONE || action == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS ? 0f
                        : Math.max(-list.getWidth(), Math.min(list.getWidth(), dx));
                previewFollow.setTarget(rawPreviewOffset);
            }
            return true;
        }
        if (type == MotionEvent.ACTION_UP || type == MotionEvent.ACTION_CANCEL
                || type == MotionEvent.ACTION_POINTER_DOWN) {
            if (!previewSwiping) { swipeRow = null; return false; }
            previewSwiping = false;
            previewVertical = true;
            previewFollow.stop();
            final boolean folder = folderSwipe;
            final DialogCell row = swipeRow;
            final float from = folder ? folderOffset : row == null ? 0f : row.getTranslationX();
            final int target = folderTarget;
            final float releaseDx = event.getX() - swipeDownX;
            final float raw = folder ? releaseDx : rawPreviewOffset;
            final float to = folder && target >= 0 && type == MotionEvent.ACTION_UP
                    && Math.signum(raw) == Math.signum(rawPreviewOffset) && Math.abs(raw) > list.getWidth() * .28f
                    ? Math.copySign((float) list.getWidth(), raw) : 0f;
            if (!folder && row != null) row.swipeCanceled = type == MotionEvent.ACTION_UP
                    && Math.signum(releaseDx) == Math.signum(raw) && previewSwipeReachedThreshold(row, releaseDx)
                    && raw != 0f;
            previewSwipeAnimator = ValueAnimator.ofFloat(from, to);
            previewSwipeAnimator.setDuration(folder ? 240 : 200);
            if (folder) previewSwipeAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            previewSwipeAnimator.addUpdateListener(a -> {
                float value = (Float) a.getAnimatedValue();
                if (folder) { folderOffset = value; updateFolderDragIndicator(); list.invalidate(); }
                else if (row != null) row.setTranslationX(value);
            });
            previewSwipeAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewSwipeAnimator != animation) return;
                    previewSwipeAnimator = null;
                    if (folder && to != 0f && target >= 0) {
                        if (folderPreview != null) folderPreview.selectTabWithId(target, 1f);
                        folderTarget = -1;
                        setPreviewFolder(target);
                    }
                    resetFolderDrag();
                    if (row != null) row.resetOriGramPreviewSwipe();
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
        previewFollow.stop();
        ValueAnimator old = previewSwipeAnimator;
        previewSwipeAnimator = null;
        if (old != null) old.cancel();
        if (swipeRow != null) swipeRow.resetOriGramPreviewSwipe();
        swipeRow = null;
        resetFolderDrag();
        previewSwiping = false;
        preview.invalidate();
    }

    private void updateFolderDragIndicator() {
        if (folderPreview != null && folderTarget >= 0 && preview.getWidth() > 0) {
            // A completed selection is committed only by the settle callback.
            folderPreview.selectTabWithId(folderTarget, Math.min(.999f, Math.abs(folderOffset) / preview.getWidth()));
        }
    }

    private void resetFolderDrag() {
        if (folderPreview != null && folderTarget >= 0) folderPreview.selectTabWithId(previewFolder, 0f);
        folderTarget = -1;
        previewFollow.snap(0f);
        rawPreviewOffset = 0f;
        folderOffset = 0f;
        incomingFolder = null;
    }

    private ArrayList<Integer> folderOrder(int folder) {
        // All list-editor tabs share five examples in a four-row viewport.
        if (selected == 1 && avatarEditType >= DialogCell.ORIGRAM_AVATAR_SAVED) {
            ArrayList<Integer> order = new ArrayList<>();
            order.add(12);order.add(13);
            return order;
        }
        ArrayList<Integer> order = buildPreviewOrder(previewPeers);
        if (!foldersOnly) order.add(0, 13);
        if (!order.contains(4)) order.add(4);
        return order;
    }

    private void setPreviewFolder(int folder) {
        if (previewFolder == folder) return;
        previewFolder = folder;
        // All demo folders currently share the same rows. Changing the folder
        // indicator must not disturb their vertical scroll position.
        updatePreviewOrder(false);
        preview.invalidate();
    }

    /** Render the synthetic incoming page once per swipe direction, never per frame. */
    private android.graphics.Bitmap renderFolderPage(int folder, int width, int height) {
        if (width <= 0 || height <= 0) return null;
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(color(Theme.key_windowBackgroundWhite));
        int y = 0;
        for (int i : folderOrder(folder)) {
            DialogCell cell = newPreviewCell(getContext(),account,provider);
            cell.useSeparator = true;
            bindPreviewCell(cell,i,russian,previewPeers,account);
            cell.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            cell.layout(0, 0, width, cell.getMeasuredHeight());
            canvas.save();
            canvas.translate(0, y);
            cell.draw(canvas);
            canvas.restore();
            y += cell.getMeasuredHeight();
            // Temporary snapshot cells must not retain an asynchronous avatar request.
            cell.avatarImage.clearImage();
        }
        return bitmap;
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    /** A frozen native list; only the row being swiped is drawn live. */
    public static final class PassivePreview extends LinearLayout implements OriGramPreviewLayout.WholeRows {
        private final DialogCell[] cells = new DialogCell[4];
        private final long[] boundRealIds=new long[cells.length];
        private final boolean russian = "ru".equals(OriGramSettingsStrings.language());
        private final Theme.ResourcesProvider provider;
        private final int account, slop;
        private final java.util.function.IntConsumer open;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF bitmapRect = new android.graphics.RectF();
        private android.graphics.Bitmap snapshot;
        // A raster is needed only while demonstrating a folder-page swipe.
        private boolean snapshotFailed;
        private PreviewPeer[] previewPeers;
        private int nativeHeight;
        private int selected = 1;
        private float slide, downX, downY;
        private boolean dragging, vertical;
        private ValueAnimator settle;
        private float rawSlide;
        private final OriGramGestureFollow swipeFollow = new OriGramGestureFollow(0f, .5f, this::setSwipeOffset);
        private final int[] actions = new int[2];
        private DialogCell activeRow;
        private int activeAction = SharedConfig.CHAT_SWIPE_NONE;

        public PassivePreview(Context context, int account, Theme.ResourcesProvider provider) {
            this(context, account, provider, null);
        }

        public PassivePreview(Context context, int account, Theme.ResourcesProvider provider, java.util.function.IntConsumer open) {
            super(context);
            this.account = account;
            this.provider = provider;
            this.open = open;
            previewPeers = selectPreviewPeers(account, russian, false);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            setOrientation(VERTICAL);
            setClickable(true);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            for (int i = 0; i < cells.length; i++) {
                DialogCell cell = newPreviewCell(context,account,provider);
                cell.useSeparator = true;
                cell.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                cells[i] = cell;
                addView(cell, new LayoutParams(-1, -2));
            }
            refresh();
        }

        private int color(int key) { return Theme.getColor(key, provider); }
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
        private void describe() {
            setContentDescription(LocaleController.getString(R.string.ChatList) + " · " + pageTitle(selected)
                    + (selected == 1 ? "" : " · " + actionName(action(selected))));
        }

        public void refresh() {
            resetSwipe();
            actions[0] = SharedConfig.getConfiguredChatSwipeAction(account, false);
            actions[1] = SharedConfig.getConfiguredChatSwipeAction(account, true);
            ArrayList<Integer> order = buildPreviewOrder(previewPeers);
            for (int i = 0; i < cells.length; i++) {
                int role=order.get(i);
                DialogCell.OriGramPreviewSnapshot real=previewDialog(role,previewPeers,account);
                long realId=real==null?0:real.dialog.id;
                // Do not recycle a native row into a synthetic row (or vice versa).
                if(boundRealIds[i]!=realId){
                    DialogCell replacement=newPreviewCell(getContext(),account,provider);
                    replacement.useSeparator=true;
                    replacement.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                    removeViewAt(i);cells[i]=replacement;addView(replacement,i,new LayoutParams(-1,-2));
                    boundRealIds[i]=realId;
                }
                bindPreviewCell(cells[i],role,russian,previewPeers,account);
                // No separator after the last sample row.
                cells[i].useSeparator = i + 1 < cells.length;
                cells[i].refreshOriGramPreviewAvatarRadius();
                cells[i].requestLayout();
                cells[i].invalidate();
            }
            describe();
            requestLayout();
            invalidate();
        }

        private void refreshFromDialogs() {
            previewPeers = selectPreviewPeers(account, russian, true);
            refresh();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            passivePreviews.put(this, Boolean.TRUE);
            refreshFromDialogs();
        }
        @Override protected void onDetachedFromWindow() {
            passivePreviews.remove(this);
            resetSwipe();
            super.onDetachedFromWindow();
        }
        private float stride() { return Math.max(1, getWidth()); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int height = 0;
            for (DialogCell cell : cells) height += cell.getMeasuredHeight();
            if (nativeHeight != height) {
                snapshot = null;
                snapshotFailed = false;
            }
            nativeHeight = height;
            setMeasuredDimension(getMeasuredWidth(), nativeHeight);
        }
        @Override public int wholeRowsHeight(int limit) {
            int total = 0;
            for (DialogCell cell : cells) {
                int next = cell.getMeasuredHeight();
                if (total + next > limit) break;
                total += next;
            }
            return total > 0 ? total : limit;
        }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            snapshot = null;
            snapshotFailed = false;
        }

        private android.graphics.Bitmap getSnapshot() {
            if (snapshot != null) return snapshot;
            if (snapshotFailed || getWidth() <= 0 || nativeHeight <= 0 || isLayoutRequested()) return null;
            for (DialogCell cell : cells) {
                if (cell.isLayoutRequested() || cell.getHeight() <= 0) return null;
            }
            // Capture at native resolution once for this gesture. Never allocate
            // an oversized snapshot or retry a failed allocation every frame.
            if ((long) getWidth() * nativeHeight > 4_000_000L) {
                snapshotFailed = true;
                return null;
            }
            android.graphics.Bitmap result = null;
            try {
                result = android.graphics.Bitmap.createBitmap(
                        getWidth(), nativeHeight, android.graphics.Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(result);
                canvas.drawColor(color(Theme.key_windowBackgroundWhite));
                int y = 0;
                for (DialogCell cell : cells) {
                    int save = canvas.save();
                    canvas.translate(0, y);
                    cell.draw(canvas);
                    canvas.restoreToCount(save);
                    y += cell.getHeight();
                }
                snapshot = result;
                return snapshot;
            } catch (OutOfMemoryError | RuntimeException ignored) {
                if (result != null) result.recycle();
                snapshotFailed = true;
                return null;
            }
        }

        private void drawSnapshot(Canvas canvas, android.graphics.Bitmap bitmap, float dx) {
            bitmapRect.set(dx, 0, dx + getWidth(), nativeHeight);
            paint.setAlpha(255);
            canvas.drawBitmap(bitmap, null, bitmapRect, paint);
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            // At rest and during ordinary row gestures, native children own
            // their invalidations, animated avatars and asynchronous image loads.
            if (activeAction != SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS || slide == 0f) {
                super.dispatchDraw(canvas);
                return;
            }
            android.graphics.Bitmap bitmap = getSnapshot();
            if (bitmap == null) {
                // Allocation failed or layout is pending: keep a live visible
                // preview rather than drawing an empty or partially built page.
                super.dispatchDraw(canvas);
                return;
            }
            int save = canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            drawSnapshot(canvas, bitmap, slide);
            drawSnapshot(canvas, bitmap, slide + (slide > 0f ? -stride() : stride()));
            canvas.restoreToCount(save);
        }

        private void resetSwipe() {
            swipeFollow.stop();
            ValueAnimator previous = settle;
            settle = null;
            if (previous != null) previous.cancel();
            if (activeRow != null) activeRow.resetOriGramPreviewSwipe();
            activeRow = null;
            activeAction = SharedConfig.CHAT_SWIPE_NONE;
            // Do not recycle a published bitmap: a hardware display list may
            // still reference it. Releasing our reference is sufficient.
            snapshot = null;
            snapshotFailed = false;
            rawSlide = 0f;
            swipeFollow.snap(0f);
            dragging = vertical = false;
            invalidate();
        }

        private void setSwipeOffset(float value) {
            slide = value;
            if (activeRow != null) {
                movePreviewRow(activeRow, activeAction == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS
                        || activeAction == SharedConfig.CHAT_SWIPE_NONE ? 0f : slide);
            }
            invalidate();
        }

        private void settleSwipe(boolean commit, float releaseDx) {
            swipeFollow.stop();
            if (activeAction == SharedConfig.CHAT_SWIPE_NONE || slide == 0f && rawSlide == 0f) {
                resetSwipe();
                return;
            }
            boolean folder = activeAction == SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS;
            boolean reached = Math.signum(releaseDx) == Math.signum(rawSlide) && (folder ? Math.abs(releaseDx) > stride() * .28f
                    : previewSwipeReachedThreshold(activeRow, releaseDx));
            if (commit && reached) {
                selected = releaseDx < 0f ? 0 : 2;
                describe();
            }
            if (!folder && activeRow != null) activeRow.swipeCanceled = commit && reached;
            float target = folder && commit && reached
                    ? Math.copySign(stride(), releaseDx) : 0f;
            ValueAnimator animation = ValueAnimator.ofFloat(slide, target);
            settle = animation;
            animation.setDuration(folder ? 240 : 200);
            if (folder) animation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animation.addUpdateListener(a -> {
                if (settle == animation) setSwipeOffset((Float) a.getAnimatedValue());
            });
            animation.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (settle == animation) resetSwipe();
                }
            });
            animation.start();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) { return onTouchEvent(event); }
        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    resetSwipe();
                    actions[0] = SharedConfig.getConfiguredChatSwipeAction(account, false);
                    actions[1] = SharedConfig.getConfiguredChatSwipeAction(account, true);
                    downX = event.getX();
                    downY = event.getY();
                    for (DialogCell cell : cells) {
                        if (downY >= cell.getTop() && downY < cell.getBottom()) {
                            activeRow = cell;
                            break;
                        }
                    }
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
                        activeAction = actions[dx > 0f ? 1 : 0];
                        if (activeRow == null && activeAction != SwipeGestureSettingsView.SWIPE_GESTURE_FOLDERS) {
                            activeAction = SharedConfig.CHAT_SWIPE_NONE;
                        }
                        rawSlide = activeAction == SharedConfig.CHAT_SWIPE_NONE ? 0f
                                : Math.max(-stride(), Math.min(stride(), dx));
                        swipeFollow.setTarget(rawSlide);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) settleSwipe(true, event.getX() - downX);
                    else if (!vertical) performClick();
                    break;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (dragging) settleSwipe(false, 0f);
                    break;
                default: return true;
            }
            dragging = vertical = false;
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
        if (foldersOnly || page == 1) return;
        selected = -1;
        select(3);
    }

    public void updateInsets(int top, int bottom) {
        setPadding(0, Math.max(0, top), 0, 0);
        OriGramPreviewLayout.setBottomPadding(controlsScroll, OriGramPreviewLayout.contentBottom(bottom));
        controlsScroll.setClipToPadding(false);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int height = OriGramPreviewLayout.availableHeight(heightSpec, this);
        int panelChrome = OriGramPreviewLayout.panelChrome(panel.getPaddingBottom());
        if (foldersOnly) panelChrome -= dp(OriGramPreviewEditor.TAB_HEIGHT + OriGramPreviewLayout.TAB_BOTTOM_DP);
        // Use the available space as the stable cap, not the changing
        // natural height: HeightMotion snaps only on real constraint changes.
        int cap = OriGramPreviewLayout.fitPreview(height, height, panelChrome,
                controlsScroll.getPaddingBottom() + dp(44));
        int sampleWidth = Math.max(1, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight()
                - dp(2 * OriGramPreviewLayout.PREVIEW_SIDE_DP));
        int[] rowHeights = measurePreviewRows(sampleWidth);
        int folderHeight = previewFolderHeight();
        int natural = folderHeight;
        for (int rowHeight : rowHeights) natural += rowHeight;
        int minimum = folderHeight + (rowHeights.length > 0 ? rowHeights[0] : 0);
        // Keep the natural viewport on a row boundary whenever space is limited.
        if (natural > cap && !hasManualPreviewHeight()) {
            int complete = folderHeight;
            for (int rowHeight : rowHeights) {
                if (complete + rowHeight > cap) break;
                complete += rowHeight;
            }
            natural = Math.max(minimum, complete);
        }
        int previewSize = smoothPreviewHeight(widthSpec, cap, natural, minimum);
        int bodySize = OriGramPreviewLayout.bodyHeight(height, previewSize, panelChrome);
        if (controlsScroll.getLayoutParams().height != bodySize) {
            controlsScroll.getLayoutParams().height = bodySize;
            controlsScroll.forceLayout();
            panel.forceLayout();
        }
        int cardSize = hasManualPreviewHeight() ? Math.min(previewSize, natural) : previewSize;
        if (previewCard.getLayoutParams().height != cardSize) {
            previewCard.getLayoutParams().height = cardSize;
            previewCard.forceLayout();
            preview.forceLayout();
            previewArea.forceLayout();
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    public void animateOpen(int sourceY, OriGramPreviewBackground background,
                            java.util.function.BooleanSupplier valid, Runnable finish) {
        OriGramPreviewTransition.open(this, panel, previewCard, getBackground(), sourceY, background, valid, finish);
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
        if(avatarEditType>=0){if(invoked)openAvatarEditor(-1);return true;}
        return false;
    }

    public OriGramSheetMotion.BackMotion createOriGramBackMotion(OriGramPreviewBackground background, Runnable close) {
        if (handleBackOverlay(false)) return null;
        return OriGramPreviewTransition.beginBack(panel, background, () -> { close.run(); return true; });
    }

    public void animateClose(int targetY, OriGramPreviewBackground background, Runnable finish) {
        flushRefreshReal();
        pendingTab = -1;
        cancelBodyMorph();
        resetMenuOverlay.close(false);
        OriGramPreviewTransition.close(this, panel, previewCard, getBackground(), targetY, background, finish);
    }

    private int previewFolderHeight() {
        return folderPreview == null ? 0 : dp(folderPreview.getFolderBarHeightDp())
                + folderPreview.getPaddingTop() + folderPreview.getPaddingBottom();
    }

    private int[] measurePreviewRows(int width) {
        if (foldersOnly || previewOrder == null) return new int[0];
        int[] heights = new int[Math.min(SAMPLE_COUNT, previewOrder.size())];
        for (int i = 0; i < heights.length; i++) {
            // Use the exact same bound native row as the adapter; forum/tag rows
            // may be taller than the usual 70/76 dp. Reuse an up-to-date attached
            // row when possible and release any temporary avatar request.
            RecyclerView.ViewHolder holder = preview.findViewHolderForAdapterPosition(i);
            DialogCell cell = holder != null && holder.itemView instanceof DialogCell
                    ? (DialogCell) holder.itemView : null;
            boolean temporary = cell == null || cell.isLayoutRequested();
            if (temporary) {
                cell = newPreviewCell(getContext(), account, provider);
                cell.useSeparator = true;
                bindPreviewCell(cell, previewOrder.get(i), russian, previewPeers, account);
                cell.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            }
            heights[i] = cell.getMeasuredHeight();
            if (temporary) cell.avatarImage.clearImage();
        }
        return heights;
    }

    private int previewHeight() {
        int folderHeight = previewFolderHeight();
        return foldersOnly ? folderHeight
                // Five examples share the same four-row scrollable viewport.
                : SAMPLE_COUNT * (dp(SharedConfig.useThreeLinesLayout ? 76 : 70) + 1) + folderHeight;
    }

    /** One session, one snapshot per visible role, including the offline examples. */
    private static final java.util.WeakHashMap<PassivePreview, Boolean> passivePreviews = new java.util.WeakHashMap<>();

    private static final class PreviewPeer {
        final DialogCell.OriGramPreviewSnapshot real;
        final DialogCell.CustomDialog demo;
        PreviewPeer(DialogCell.OriGramPreviewSnapshot real, DialogCell.CustomDialog demo) {
            this.real = real;
            this.demo = demo;
        }
    }

    private static int previewRole(int type){
        if(type==DialogCell.ORIGRAM_AVATAR_GROUP)return 0;
        if(type==DialogCell.ORIGRAM_AVATAR_PERSON)return 1;
        if(type==DialogCell.ORIGRAM_AVATAR_FORUM)return 2;
        if(type==DialogCell.ORIGRAM_AVATAR_CHANNEL)return 3;
        if(type==DialogCell.ORIGRAM_AVATAR_BOT)return 4;
        return -1;
    }

    private static boolean onlineForPreview(TLGen_User user,MessagesController controller,int now){
        return user.status!=null&&(user.status.expires>now
                ||user.status.expires<=0&&controller.onlinePrivacy.containsKey(user.id));
    }

    private static MessageObject topPreviewMessage(MessagesController controller,TLGen_Dialog dialog){
        ArrayList<MessageObject> list=controller.dialogMessage.get(dialog.id);
        if(list!=null)for(MessageObject message:list)
            if(message!=null&&!message.deleted&&message.getId()==dialog.top_message)return message;
        return null;
    }

    private static int scorePreviewRole(int role, TLObject peer, TLGen_Dialog dialog,
                                        MessagesController controller, int now) {
        // Category is the requirement; visual diversity is a preference.
        MessageObject message = topPreviewMessage(controller, dialog);
        int score = message == null ? 0 : 16;
        int unread = dialog.unread_count;
        boolean muted = controller.isDialogMuted(dialog.id, 0);
        boolean verified = peer instanceof TLGen_User ? ((TLGen_User) peer).verified : ((TLGen_Chat) peer).verified;
        if (dialog.pinned == (role == 0)) score += 3;
        if (muted == (role == 2)) score += 2;
        if ((unread > 0) == (role == 0 || role == 2 || role == 3)) score += 2;
        if (role == 0 && unread >= 1 && unread <= 9) score += 2;
        if (role == 2 && unread >= 10 && unread <= 999) score += 2;
        if (role == 3 && unread >= 1000) score += 2;
        if (role == 3 && verified) score += 2;
        if (role == 1 && onlineForPreview((TLGen_User) peer, controller, now)) score += 3;
        if (role == 1 && message != null && message.isOutOwner() && dialog.read_outbox_max_id >= message.getId()) score += 2;
        if (role == 2) {
            TLGen_Chat chat = (TLGen_Chat) peer;
            java.util.List<TLRPC.TL_forumTopic> topics = controller.getTopicsController().getTopics(chat.id);
            if (topics != null && !topics.isEmpty()) score += 4;
        }
        if (peer instanceof TLGen_User ? ((TLGen_User) peer).photo != null : ((TLGen_Chat) peer).photo != null) score += 2;
        return score;
    }

    private static PreviewPeer[] selectPreviewPeers(int account, boolean russian, boolean useReal) {
        PreviewPeer[] result = new PreviewPeer[14];
        for (int i = 0; i < result.length; i++) result[i] = new PreviewPeer(null, sample(i, russian));
        if (!useReal || !UserConfig.getInstance(account).isClientActivated()) return result;
        MessagesController controller = MessagesController.getInstance(account);
        int now = ConnectionsManager.getInstance(account).getCurrentTime();
        TLGen_Dialog[] best = new TLGen_Dialog[5];
        TLObject[] bestPeers = new TLObject[5];
        int[] scores = {-1,-1,-1,-1,-1};
        TLGen_Dialog[] unmutedBest = new TLGen_Dialog[SAMPLE_COUNT];
        TLObject[] unmutedPeers = new TLObject[SAMPLE_COUNT];
        int[] unmutedScores = {-1,-1,-1,-1};
        for (TLGen_Dialog dialog : controller.getAllDialogs()) {
            if (dialog == null || dialog.id == 0 || dialog instanceof TLGen_Dialog_dialogFolder
                    || dialog instanceof TLGen_Dialog_dialogCommunity || DialogObject.isEncryptedDialog(dialog.id)) continue;
            TLObject peer = dialog.id > 0 ? controller.getUser(dialog.id) : controller.getChat(-dialog.id);
            if (peer instanceof TLGen_User) {
                TLGen_User user = (TLGen_User) peer;
                if (UserObject.isUserSelf(user) || UserObject.isDeleted(user)
                        || UserObject.isReplyUser(user) || UserObject.isAnonymous(user)
                        || android.text.TextUtils.isEmpty(user.first_name) && android.text.TextUtils.isEmpty(user.last_name)) continue;
            } else if (peer instanceof TLGen_Chat) {
                TLGen_Chat chat = (TLGen_Chat) peer;
                if (ChatObject.isNotInChat(chat) || android.text.TextUtils.isEmpty(chat.title)) continue;
            } else continue;
            int role = previewRole(OriGramAvatarShape.typeForPeer(peer));
            if (role < 0) continue;
            int score = scorePreviewRole(role, peer, dialog, controller, now);
            if (role < SAMPLE_COUNT && score > unmutedScores[role]) {
                int unread = dialog.unread_count;
                boolean muted = controller.isDialogMuted(dialog.id, 0);
                if (peer instanceof TLGen_Chat && ((TLGen_Chat) peer).forum) {
                    int[] counts = controller.getTopicsController().getForumUnreadCount(((TLGen_Chat) peer).id);
                    unread = counts == null ? 0 : counts[0];
                    muted = muted && (counts == null || counts[3] == 0);
                }
                if (unread > 0 && !muted) {
                    unmutedBest[role] = dialog;
                    unmutedPeers[role] = peer;
                    unmutedScores[role] = score;
                }
            }
            if (score > scores[role]) {
                best[role] = dialog;
                bestPeers[role] = peer;
                scores[role] = score;
            }
        }
        for (int i = 0; i < best.length; i++) {
            if (best[i] == null) continue;
            try {
                DialogCell.OriGramPreviewSnapshot frozen = new DialogCell.OriGramPreviewSnapshot(account, best[i], bestPeers[i]);
                if (frozen.valid()) result[i] = new PreviewPeer(frozen, result[i].demo);
            } catch (Exception ex) {
                org.telegram.messenger.FileLog.e(ex);
            }
        }
        // The four visible roles must demonstrate at least one unread, unmuted
        // counter. Prefer a real candidate; keep other roles unchanged.
        boolean realUnreadUnmuted = false;
        for (int i = 0; i < SAMPLE_COUNT; i++) {
            DialogCell.OriGramPreviewSnapshot real = result[i].real;
            if (real != null && real.unreadCount() > 0 && !real.muted()) {
                realUnreadUnmuted = true;
                break;
            }
        }
        if (!realUnreadUnmuted) {
            int bestRole = -1;
            int bestLoss = Integer.MAX_VALUE;
            for (int i = 0; i < SAMPLE_COUNT; i++) {
                if (unmutedBest[i] == null) continue;
                int loss = scores[i] - unmutedScores[i];
                if (loss < bestLoss) { bestLoss = loss; bestRole = i; }
            }
            if (bestRole >= 0) {
                try {
                    DialogCell.OriGramPreviewSnapshot real = new DialogCell.OriGramPreviewSnapshot(account, unmutedBest[bestRole], unmutedPeers[bestRole]);
                    if (real.valid() && real.unreadCount() > 0 && !real.muted()) {
                        result[bestRole] = new PreviewPeer(real, result[bestRole].demo);
                        realUnreadUnmuted = true;
                    }
                } catch (Exception ex) {
                    org.telegram.messenger.FileLog.e(ex);
                }
            }
            if (!realUnreadUnmuted) {
                boolean demoUnreadUnmuted = false;
                for (int i = 0; i < SAMPLE_COUNT; i++) {
                    if (result[i].real == null && result[i].demo.unread_count > 0 && !result[i].demo.muted) {
                        demoUnreadUnmuted = true;
                        break;
                    }
                }
                // Do not fabricate unread counts for a real conversation.
                if (!demoUnreadUnmuted) result[0] = new PreviewPeer(null, result[0].demo);
            }
        }
        return result;
    }

    private static DialogCell newPreviewCell(Context context,int account,Theme.ResourcesProvider provider){
        return new DialogCell(null,context,false,false,account,provider){
            @Override public boolean dispatchTouchEvent(MotionEvent event){return false;}
            @Override public boolean onTouchEvent(MotionEvent event){return false;}
        };
    }

    private static DialogCell.OriGramPreviewSnapshot previewDialog(int role,PreviewPeer[] peers,int account){
        return role >= 0 && role < peers.length ? peers[role].real : null;
    }

    private static void bindPreviewCell(DialogCell cell,int role,boolean russian,PreviewPeer[] peers,int account){
        DialogCell.OriGramPreviewSnapshot real=previewDialog(role,peers,account);
        if(real!=null){
            cell.setContentDescription(null);
            cell.setOriGramPreviewDialog(real);
        }else{
            DialogCell.CustomDialog demo=peers[role].demo;
            cell.setDialog(demo);cell.setContentDescription(demo.name+", "+demo.message);
        }
    }

    private static DialogCell.CustomDialog sample(int index, boolean russian) {
        DialogCell.CustomDialog d = new DialogCell.CustomDialog();
        d.id = 100 + index;
        d.date = (int) (System.currentTimeMillis() / 1000) - index * 137;
        d.previewAvatarRes = index >= 12 ? 0 : OriGramPreviewAvatars.forSample(index);
        switch (index) {
            case 0:
                d.previewAvatarType = DialogCell.ORIGRAM_AVATAR_GROUP;
                d.name = tr(russian, "Группа бездельников", "Slackers group");
                d.message = tr(russian, "Сегодня наконец-то сложили журавлика 🪽", "We finally folded a paper crane today 🪽");
                d.previewSenderName = tr(russian, "Мира", "Mira");
                d.message = d.previewSenderName + ": " + d.message;
                d.pinned = true; d.unread_count = 3; break;
            case 1:
                d.name = tr(russian, "Дымок ЛС", "Dymok DM");
                d.previewOnline = true;
                d.message = tr(russian, "Ты уже шестой раз сказал «последняя правка»", "You've said ‘one last change’ six times already");
                d.sent = DialogCell.SENT_STATE_READ; break;
            case 2:
                d.name = tr(russian, "Форум «Палата № 404»", "Room 404 forum");
                d.previewForum = true;
                d.previewSenderName = tr(russian, "Кот", "Cat");
                d.message = tr(russian, "Общее · Кот: Я случайно удалил интернет", "General · Cat: I accidentally deleted the internet");
                d.muted = true; d.unread_count = 128; break;
            case 3:
                d.previewAvatarType = DialogCell.ORIGRAM_AVATAR_CHANNEL;
                d.name = tr(russian, "Канал дармоедов", "Freeloaders channel");
                d.verified = true;
                d.message = tr(russian, "Иногда одна маленькая идея превращается в огромный проект, и в итоге снова никто не спит", "Sometimes one small idea turns into a huge project and nobody gets any sleep");
                d.unread_count = 9999; break;
            case 4:
                d.previewAvatarType = DialogCell.ORIGRAM_AVATAR_BOT;
                d.name = tr(russian, "Кот-бот", "Cat bot");
                d.message = tr(russian, "Мяу! Чем могу помочь?", "Meow! How can I help?");
                break;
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
            case 12:
                d.previewAvatarType=DialogCell.ORIGRAM_AVATAR_SAVED;
                d.name=tr(russian,"Избранное","Saved Messages");
                d.message=tr(russian,"Заметки для себя","Notes to myself");
                d.pinned=true;break;
            case 13:
                d.previewAvatarType=DialogCell.ORIGRAM_AVATAR_ARCHIVE;
                d.name=tr(russian,"Архив","Archived Chats");
                d.message=tr(russian,"Скрытые чаты","Archived conversations");
                break;
            default:
                d.name = tr(russian, "Кот", "Cat");
                d.message = "Мяу 🐾";
                d.type = 1; d.date -= 86400 * 8; break;
        }
        return d;
    }

    private static ArrayList<Integer> buildPreviewOrder(PreviewPeer[] peers) {
        // A real top boundary: one group, personal chat, forum and channel.
        ArrayList<Integer> indices = new ArrayList<>(SAMPLE_COUNT);
        for (int i = 0; i < SAMPLE_COUNT; i++) indices.add(i);
        int mode = SharedConfig.getOriGramUnreadPriority();
        boolean reverse = SharedConfig.isOriGramReverseDialogOrder();
        if (reverse) {
            // Include the fifth example before reversal so it cannot remain below pins.
            indices.add(4);
            indices.sort((left, right) -> {
                PreviewPeer a = peers[left], b = peers[right];
                boolean ap = a.real == null ? a.demo.pinned : a.real.dialog.pinned;
                boolean bp = b.real == null ? b.demo.pinned : b.real.dialog.pinned;
                if (ap != bp) return ap ? -1 : 1;
                int ad = a.real == null ? a.demo.date : a.real.dialog.last_message_date;
                int bd = b.real == null ? b.demo.date : b.real.dialog.last_message_date;
                return Integer.compare(bd, ad);
            });
        }
        return OriGramUnreadOrder.arrange(indices, mode, reverse, i -> false,
                i -> peers[i].real == null ? peers[i].demo.pinned : peers[i].real.dialog.pinned,
                i -> {
                    PreviewPeer peer = peers[i];
                    DialogCell.OriGramPreviewSnapshot real = peer.real;
                    int unread = real == null ? peer.demo.unread_count : real.unreadCount();
                    boolean muted = real == null ? peer.demo.muted : real.muted();
                    return unread > 0 && (!SharedConfig.isOriGramUnreadUnmutedOnly() || !muted);
                });
    }

    /** Discrete settings changes only. Native drag/scroll rendering stays live. */
    private void beginPreviewChange() {
        if (previewSwiping || previewSwipeAnimator != null || folderOffset != 0f
                || preview.getScrollState() != RecyclerView.SCROLL_STATE_IDLE
                || bodyMorph != null || pendingTab >= 0) {
            previewCard.finishContentChange();
            return;
        }
        previewCard.beginContentChange();
    }

    private void refreshPreview() {
        updatePreviewOrder(true);
    }

    private void updatePreviewOrder(boolean rebind) {
        final ArrayList<Integer> oldOrder = previewOrder;
        final ArrayList<Integer> nextOrder = folderOrder(previewFolder);
        final boolean orderChanged = !oldOrder.equals(nextOrder);
        if (!rebind && !orderChanged) return;
        clearPreviewSwipe();
        preview.stopScroll();
        // Keep the first visible role, except at the actual top where a newly
        // inserted archive or newly ordered unread chat must remain visible.
        int first = manager.findFirstVisibleItemPosition();
        View anchor = first == RecyclerView.NO_POSITION ? null : manager.findViewByPosition(first);
        int role = first >= 0 && first < oldOrder.size() ? oldOrder.get(first) : -1;
        int offset = anchor == null ? 0 : manager.getDecoratedTop(anchor) - preview.getPaddingTop();
        boolean atTop = first == 0 && offset >= 0;
        DiffUtil.DiffResult diff = null;
        if (!rebind) {
            // Roles and their native/demo peers are immutable for this editor
            // session. Only their positions changed, not their content.
            diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override public int getOldListSize() { return oldOrder.size(); }
                @Override public int getNewListSize() { return nextOrder.size(); }
                @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return oldOrder.get(oldPosition).equals(nextOrder.get(newPosition));
                }
                @Override public boolean areContentsTheSame(int oldPosition, int newPosition) { return true; }
            }, true);
        }
        previewOrder = nextOrder;
        if (diff != null) diff.dispatchUpdatesTo(adapter);
        else adapter.notifyDataSetChanged();
        if (atTop) manager.scrollToPositionWithOffset(0, 0);
        else if (anchor != null && role >= 0) {
            int target = nextOrder.indexOf(role);
            if (target >= 0) manager.scrollToPositionWithOffset(target, offset);
            else manager.scrollToPositionWithOffset(0, 0);
        }
        // Layout requests from the preview already propagate to its parent.
        // The panel's settings themselves do not need to be rebuilt.
        preview.requestLayout();
        if (rebind) requestLayout();
    }

    private void refreshPreviewAvatarType(int type) {
        int wantedRole = type == DialogCell.ORIGRAM_AVATAR_SAVED ? 12
                : type == DialogCell.ORIGRAM_AVATAR_ARCHIVE ? 13 : previewRole(type);
        for (int i = 0; i < preview.getChildCount(); i++) {
            View child = preview.getChildAt(i);
            int position = preview.getChildAdapterPosition(child);
            if (child instanceof DialogCell && (type < 0 || position == RecyclerView.NO_POSITION
                    || position < previewOrder.size() && previewOrder.get(position) == wantedRole)) {
                ((DialogCell) child).refreshOriGramPreviewAvatarRadius();
            }
        }
    }

    private void queueRefreshReal() {
        AndroidUtilities.cancelRunOnUIThread(refreshReal);
        refreshRealPending = true;
        AndroidUtilities.runOnUIThread(refreshReal, 160);
    }

    private void flushRefreshReal() {
        AndroidUtilities.cancelRunOnUIThread(refreshReal);
        if (refreshRealPending) refreshReal.run();
    }

    private void select(int tab) {
        if (foldersOnly) {
            if (selected != 4) {
                selected = 4;
                updateResetHeader();
                buildControls();
            }
            return;
        }
        if (tab < 0 || tab >= icons.length || pendingTab == tab) return;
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
            if(avatarEditType>=0){openAvatarEditor(-1);return;}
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
        previewCard.finishContentChange();
        startBodyMorph(tab);
    }

    private int capsuleSurface() {
        return OriGramSettingsCapsules.controlSurfaceColor(provider);
    }

    private ArrayList<OriGramControlMorph.Tile> captureTiles() {
        return OriGramControlMorph.captureScroll(controlsScroll, capsuleSurface(), view -> {
            if (view instanceof OriGramSettingsCapsules.Group) return OriGramControlMorph.ARTWORK;
            if (view instanceof OriGramToggleButton) return OriGramControlMorph.LABEL_CAPSULE;
            if (view instanceof OriGramActionButton || view instanceof OriGramCapsuleSlider
                    || view instanceof OriGramDropdown
                    || (view instanceof LinearLayout && view.getBackground() != null))
                return OriGramControlMorph.CAPSULE;
            return view instanceof ViewGroup && !(view instanceof SwipeGestureSettingsView) && !(view instanceof HorizontalScrollView)
                    && !(view.getTag() instanceof String)
                    ? OriGramControlMorph.GROUP : OriGramControlMorph.ARTWORK;
        });
    }

    private void startBodyMorph(int tab) {startBodyMorph(tab,-1);}

    private void startBodyMorph(int tab,int editType) {
        restoreControlsNow();
        ArrayList<OriGramControlMorph.Tile> from = OriGramPressMotion.canAnimate(this) ? captureTiles() : null;
        int generation = ++bodyGeneration;
        if (from != null && !from.isEmpty()) {
            bodyMorph = new OriGramControlMorph.Motion(from);
            bodyMorph.setSectionRows(true);
        }
        selected = tab;
        avatarEditType=editType;
        if(editType<0)java.util.Arrays.fill(avatarEditors,null);
        pendingTab = -1;
        updateResetHeader();
        buildControls();
        if (bodyMorph == null) return;
        OriGramControlMorph.Motion morph = bodyMorph;
        controlsScroll.invalidate();
        bodyStart = androidx.core.view.OneShotPreDrawListener.add(controlsScroll, () -> {
            bodyStart = null;
            if (generation != bodyGeneration || bodyMorph != morph || !isAttachedToWindow()) return;
            restoreControlsNow();
            ArrayList<OriGramControlMorph.Tile> to = captureTiles();
            if (to == null) {
                finishBodyMorph(morph);
                return;
            }
            morph.setTarget(to);
            ValueAnimator animator = OriGramControlMorph.animator();
            bodyAnimator = animator;
            animator.addUpdateListener(animation -> {
                if (bodyAnimator != animator || bodyMorph != morph) return;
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
        if (bodyStart != null) {
            bodyStart.removeListener();
            bodyStart = null;
        }
        cancelControlScrollRestore();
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
        controlRows.add(child);
    }

    private void groupControls(int from, int to) {
        if (from < 0 || from >= to || to > controlRows.size()) return;
        View[] rows = controlRows.subList(from, to).toArray(new View[0]);
        OriGramSettingsCapsules.wrap(controls, provider, null, rows);
    }

    private int controlPage() {
        if (selected == 1 && avatarEditType >= 0)
            return avatarEditType >= DialogCell.ORIGRAM_AVATAR_SAVED ? 6 : 5;
        return selected;
    }

    private void cancelControlScrollRestore() {
        if (scrollRestore != null) {
            scrollRestore.removeListener();
            scrollRestore = null;
        }
        restoreControlPage = -1;
    }

    private void restoreControlsNow() {
        int page = restoreControlPage;
        cancelControlScrollRestore();
        if (page >= 0 && page == builtControlPage && page == controlPage()) {
            controlsScroll.scrollTo(0, savedControlScroll.get(page, 0));
        }
    }

    private void buildControls() {
        // Preserve the outgoing page, including rebuilds after a single reset.
        // Do not save an incoming page's temporary zero before its first layout.
        if (builtControlPage >= 0 && restoreControlPage != builtControlPage) {
            savedControlScroll.put(builtControlPage, controlsScroll.getScrollY());
        }
        cancelControlScrollRestore();
        builtControlPage = controlPage();
        leftSwipeDropdown = rightSwipeDropdown = priorityDropdown = folderSelectorDropdown = avatarTapDropdown = null;
        clearPreviewSwipe();
        if (folderPreview != null) {
            rememberedPreviewFolder = previewFolder;
            folderPreview.stopAnimatingIndicator();
            previewCard.removeView(folderPreview);
            folderPreview = null;
        }
        setPreviewFolder(0);
        // Rebuilding controls does not change chat rows. Leave the live
        // preview (including its scroll anchor) alone during tab morphs.
        controls.removeAllViews();
        controlRows.clear();
        if (selected == 4) {
            createFolderPreview();
            selectVisiblePreviewFolder(rememberedPreviewFolder);
        }
        if (selected == 0) {
            OriGramToggleButton expanded = new OriGramToggleButton(getContext(), provider,
                    LocaleController.getString(R.string.ChatListExpanded));
            expanded.setLabelIcon(R.drawable.origram_control_list);
            expanded.setChecked(SharedConfig.useThreeLinesLayout);
            expanded.setOnClickListener(v -> {
                beginPreviewChange();
                SharedConfig.setUseThreeLinesLayout(!SharedConfig.useThreeLinesLayout);
                expanded.setChecked(SharedConfig.useThreeLinesLayout);
                refreshPreview();
                queueRefreshReal();
            });
            addControl(expanded);
            ensureGestureOverlay();
            OriGramToggleButton reverseOrder = new OriGramToggleButton(getContext(), provider,
                    tr("Обратный порядок чатов", "Reverse chat order"));
            reverseOrder.setLabelIcon(R.drawable.origram_control_list);
            reverseOrder.setChecked(SharedConfig.isOriGramReverseDialogOrder());
            reverseOrder.setOnClickListener(v -> {
                beginPreviewChange();
                SharedConfig.setOriGramReverseDialogOrder(!SharedConfig.isOriGramReverseDialogOrder());
                reverseOrder.setChecked(SharedConfig.isOriGramReverseDialogOrder());
                updatePreviewOrder(false);
                queueRefreshReal();
            });
            addControl(reverseOrder);
            priorityDropdown = new OriGramDropdown(getContext(), provider,
                    tr("Приоритет непрочитанных", "Unread priority"),
                    new String[]{tr("Без приоритета", "No priority"),
                            tr("Под закреплёнными", "Below pinned"),
                            tr("Над закреплёнными", "Above pinned")},
                    i -> SharedConfig.getOriGramUnreadPriority() == i, i -> {
                        if (SharedConfig.getOriGramUnreadPriority() != i) beginPreviewChange();
                        SharedConfig.setOriGramUnreadPriority(i);
                        updatePreviewOrder(false);
                        queueRefreshReal();
                    }, false, null);
            priorityDropdown.setLabelIcon(R.drawable.msg_markunread);
            priorityDropdown.setChoiceIcons(R.drawable.origram_control_list, R.drawable.msg_pin, R.drawable.msg_pinnedlist);
            priorityDropdown.setStandaloneOverlay(gestureOverlay);
            addControl(priorityDropdown);
            OriGramToggleButton unmutedPriority = new OriGramToggleButton(getContext(), provider,
                    tr("Приоритет только чатам со звуком", "Prioritize unmuted chats only"));
            unmutedPriority.setLabelIcon(R.drawable.settings_sounds);
            unmutedPriority.setChecked(SharedConfig.isOriGramUnreadUnmutedOnly());
            unmutedPriority.setOnClickListener(v -> {
                beginPreviewChange();
                SharedConfig.setOriGramUnreadUnmutedOnly(!SharedConfig.isOriGramUnreadUnmutedOnly());
                unmutedPriority.setChecked(SharedConfig.isOriGramUnreadUnmutedOnly());
                updatePreviewOrder(false);
                queueRefreshReal();
            });
            addControl(unmutedPriority);
            OriGramToggleButton archiveMenu = new OriGramToggleButton(getContext(), provider,
                    OriGramSettingsStrings.ogText("archive_in_folder_menu"));
            archiveMenu.setLabelIcon(R.drawable.msg_archive);
            archiveMenu.setChecked(SharedConfig.isOriGramArchiveInFolderMenu());
            archiveMenu.setOnClickListener(v -> {
                SharedConfig.setOriGramArchiveInFolderMenu(!SharedConfig.isOriGramArchiveInFolderMenu());
                archiveMenu.setChecked(SharedConfig.isOriGramArchiveInFolderMenu());
                queueRefreshReal();
            });
            addControl(archiveMenu);

        } else if (selected == 1 && avatarEditType>=0) {
            buildAvatarEditor();
        } else if (selected == 1) {
            LinearLayout categories=new LinearLayout(getContext());
            categories.setOrientation(HORIZONTAL);categories.setLayoutDirection(LAYOUT_DIRECTION_LTR);
            LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,dp(54),1f);left.rightMargin=dp(6);
            categories.addView(avatarCategory(tr("Чаты","Chats"),R.drawable.msg_groups,()->openAvatarEditor(lastChatAvatarType)),left);
            categories.addView(avatarCategory(tr("Системные","System"),R.drawable.msg_archive,()->openAvatarEditor(lastSystemAvatarType)),new LinearLayout.LayoutParams(0,dp(54),1f));
            addControl(categories);
            OriGramToggleButton senders = new OriGramToggleButton(getContext(), provider,
                    tr("Мини-аватарки отправителей", "Sender mini avatars"));
            senders.setLabelIcon(R.drawable.msg_groups);
            senders.setChecked(SharedConfig.isOriGramSenderAvatars());
            senders.setOnClickListener(v -> {
                beginPreviewChange();
                SharedConfig.setOriGramSenderAvatars(!SharedConfig.isOriGramSenderAvatars());
                senders.setChecked(SharedConfig.isOriGramSenderAvatars());
                refreshPreview();
                queueRefreshReal();
            });
            addControl(senders);
            OriGramToggleButton online = new OriGramToggleButton(getContext(), provider,
                    tr("Индикатор онлайна", "Online indicator"));
            online.setLabelIcon(R.drawable.msg_online);
            online.setChecked(SharedConfig.isOriGramOnlineIndicator());
            online.setOnClickListener(v -> {
                beginPreviewChange();
                SharedConfig.setOriGramOnlineIndicator(!SharedConfig.isOriGramOnlineIndicator());
                online.setChecked(SharedConfig.isOriGramOnlineIndicator());
                refreshPreview();
                queueRefreshReal();
            });
            addControl(online);
            OriGramActionButton exceptions=new OriGramActionButton(getContext(),provider,OriGramActionButton.Kind.COLLECTION, "");
            exceptions.setExceptionStyle(true);
            exceptions.setMinHeight(dp(54));
            Runnable updateExceptions=()-> {
                exceptions.setText(tr("Индивидуальные формы","Individual shapes")
                        +" · "+OriGramAvatarExceptions.count());
                OriGramInlineLabelIcon.apply(exceptions, R.drawable.origram_control_roundness);
            };
            updateExceptions.run();
            exceptions.setOnClickListener(v->OriGramAvatarExceptionsDialog.show(getContext(),account,provider,russian,()->{
                updateExceptions.run();
                beginPreviewChange();
                refreshPreviewAvatarType(-1);
                queueRefreshReal();
            }));
            addControl(exceptions);
        } else if (selected == 2) {
            OriGramSecondsControl seconds = new OriGramSecondsControl(getContext(), provider,
                    SharedConfig.SECONDS_CHAT_LIST, this::beginPreviewChange, () -> {
                refreshPreview();
                queueRefreshReal();
            });
            addControl(seconds);
            OriGramToggleButton activity = new OriGramToggleButton(getContext(), provider,
                    org.telegram.messenger.OriGramSettingsStrings.ogText("dialog_activity_status"));
            activity.setLabelIcon(R.drawable.msg_stories_timer);
            activity.setChecked(SharedConfig.MessageOption.DIALOG_ACTIVITY_STATUS.enabled());
            activity.setOnClickListener(v -> {
                SharedConfig.MessageOption option = SharedConfig.MessageOption.DIALOG_ACTIVITY_STATUS;
                beginPreviewChange();
                option.set(!option.enabled());
                activity.setChecked(option.enabled());
                refreshPreview();
                queueRefreshReal();
            });
            addControl(activity);
        } else if (selected == 4) {
            addFolderControls();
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
            avatarTapDropdown = new OriGramDropdown(getContext(), provider,
                    OriGramSettingsStrings.ogText("avatar_tap_action"),
                    new String[]{OriGramSettingsStrings.ogText("avatar_tap_default"),
                            OriGramSettingsStrings.ogText("avatar_tap_profile"),
                            OriGramSettingsStrings.ogText("avatar_tap_preview")},
                    i -> SharedConfig.getOriGramAvatarTapAction() == i,
                    SharedConfig::setOriGramAvatarTapAction, false, null);
            avatarTapDropdown.setLabelIcon(R.drawable.msg_contacts);
            avatarTapDropdown.setChoiceIcons(R.drawable.msg_message, R.drawable.msg_openprofile, R.drawable.msg_message);
            avatarTapDropdown.setStandaloneOverlay(gestureOverlay);
            addControl(avatarTapDropdown);
            OriGramToggleButton quickArchive = new OriGramToggleButton(getContext(), provider,
                    OriGramSettingsStrings.ogText("quick_archive"));
            quickArchive.setLabelIcon(R.drawable.msg_archive);
            quickArchive.setChecked(SharedConfig.isOriGramQuickArchive());
            quickArchive.setOnClickListener(v -> {
                SharedConfig.setOriGramQuickArchive(!SharedConfig.isOriGramQuickArchive());
                quickArchive.setChecked(SharedConfig.isOriGramQuickArchive());
            });
            addControl(quickArchive);
            OriGramToggleButton preventUnarchive = new OriGramToggleButton(getContext(), provider,
                    OriGramSettingsStrings.ogText("prevent_swipe_unarchive"));
            preventUnarchive.setLabelIcon(R.drawable.msg_block);
            preventUnarchive.setChecked(SharedConfig.isOriGramPreventSwipeUnarchive());
            preventUnarchive.setOnClickListener(v -> {
                SharedConfig.setOriGramPreventSwipeUnarchive(!SharedConfig.isOriGramPreventSwipeUnarchive());
                preventUnarchive.setChecked(SharedConfig.isOriGramPreventSwipeUnarchive());
            });
            addControl(preventUnarchive);
        }
        // Keep related controls together; the specialized avatar editor owns its
        // own nested layout and must not be wrapped again.
        if (selected == 4) {
            groupControls(0, 4); // arrangement and counter
            groupControls(4, 7); // remembering and cycling folders
            groupControls(7, 9); // strip appearance
        } else if (selected == 3) {
            groupControls(0, 3); // swipe and avatar gestures
            groupControls(3, 5); // archive gestures
        } else if (selected != 1 || avatarEditType < 0) {
            groupControls(0, controlRows.size());
        }
        updatePreviewOrder(false);
        controlsScroll.scrollTo(0, 0);
        restoreControlPage = builtControlPage;
        scrollRestore = androidx.core.view.OneShotPreDrawListener.add(controlsScroll, this::restoreControlsNow);
        requestLayout();
    }

    private void selectVisiblePreviewFolder(int id) {
        if (folderPreview == null) return;
        if (!folderPreview.hasTab(id)) id = folderPreview.getFirstTabId();
        setPreviewFolder(id);
        folderPreview.selectTabWithId(id, 1f);
    }

    private void rebuildVisibleFolderPreview() {
        if (folderPreview == null) return;
        int selectedFolder = previewFolder;
        clearPreviewSwipe();
        folderPreview.stopAnimatingIndicator();
        previewCard.removeView(folderPreview);
        createFolderPreview();
        selectVisiblePreviewFolder(selectedFolder);
        requestLayout();
    }

    private void createFolderPreview() {
        // Frozen account folders: no filter selection, edits or network requests.
        folderPreview = createFolderStripPreview(getContext(), provider, previewFolders, id -> {
            previewCard.finishContentChange();
            if (!foldersOnly) {
                clearPreviewSwipe();
                setPreviewFolder(id);
            } else {
                previewFolder = id;
            }
        }, () -> !previewSwiping && previewSwipeAnimator == null);
        previewCard.addView(folderPreview, 0, new LayoutParams(-1, -2));
    }

    private static final class PreviewFolder {
        final int stableId, iconRes, count, unmuted;
        final String name, iconChoice;
        final ArrayList<TLRPC.MessageEntity> entities;
        final boolean isDefault, noanimate, locked;

        PreviewFolder(int stableId, String name, ArrayList<TLRPC.MessageEntity> entities,
                      boolean isDefault, boolean noanimate, boolean locked,
                      int iconRes, String iconChoice, int count, int unmuted) {
            this.stableId = stableId;
            this.name = name;
            this.entities = entities == null ? null : new ArrayList<>(entities);
            this.isDefault = isDefault;
            this.noanimate = noanimate;
            this.locked = locked;
            this.iconRes = iconRes;
            this.iconChoice = iconChoice;
            this.count = Math.max(0, count);
            this.unmuted = Math.max(0, unmuted);
        }
    }

    private static ArrayList<PreviewFolder> selectPreviewFolders(int account, boolean russian, boolean extended) {
        ArrayList<PreviewFolder> folders = new ArrayList<>();
        if (UserConfig.getInstance(account).isClientActivated()) {
            MessagesController controller = MessagesController.getInstance(account);
            boolean hasCustom = false;
            for (MessagesController.DialogFilter filter : controller.getDialogFilters()) {
                if (filter != null && !filter.isDefault()) { hasCustom = true; break; }
            }
            if (hasCustom) {
                boolean hasDefault = false;
                org.telegram.messenger.MessagesStorage storage = org.telegram.messenger.MessagesStorage.getInstance(account);
                for (MessagesController.DialogFilter filter : controller.getDialogFilters()) {
                    if (filter == null) continue;
                    boolean all = filter.isDefault();
                    hasDefault |= all;
                    folders.add(new PreviewFolder(all ? 0 : filter.localId,
                            all ? LocaleController.getString(R.string.FilterAllChats) : filter.name,
                            all ? null : filter.entities, all, filter.title_noanimate, filter.locked,
                            FilterTabsView.oriGramFolderIcon(filter.flags, all),
                            all ? "" : FilterTabsView.getFolderIconChoice(account, filter.id),
                            all ? storage.getMainUnreadCount() : filter.unreadCount,
                            storage.getOriGramUnmutedFolderCount(all ? 0 : filter.id)));
                }
                if (!hasDefault) folders.add(0, new PreviewFolder(0, LocaleController.getString(R.string.FilterAllChats),
                        null, true, false, false, R.drawable.origram_filter_all, "", storage.getMainUnreadCount(),
                        storage.getOriGramUnmutedFolderCount(0)));
                return folders;
            }
        }
        String[] names = {LocaleController.getString(R.string.FilterAllChats), tr(russian, "Личные", "Personal"),
                tr(russian, "Каналы", "Channels"), tr(russian, "Группы", "Groups"), tr(russian, "Мемы", "Memes"),
                tr(russian, "Развлечения", "Fun"), tr(russian, "Работа", "Work"), tr(russian, "Боты", "Bots")};
        int[] icons = {R.drawable.origram_filter_all, R.drawable.origram_filter_private, R.drawable.origram_filter_channels,
                R.drawable.origram_filter_group, R.drawable.origram_filter_mask, R.drawable.origram_filter_party,
                R.drawable.origram_filter_work, R.drawable.origram_filter_bots};
        int[] counts = extended ? new int[]{123, 1, 60, 128, 28, 98, 15, 9999} : new int[]{10130, 1, 9999, 131};
        int[] unmuted = extended ? new int[]{3, 1, 0, 2, 0, 0, 0, 0} : new int[]{3, 1, 0, 2};
        for (int i = 0; i < counts.length; i++) {
            folders.add(new PreviewFolder(i, names[i], null, i == 0, false, false, icons[i], "", counts[i], unmuted[i]));
        }
        return folders;
    }

    /** Native folder strip, reusable in the main folder settings without any chat rows. */
    public static FilterTabsView createFolderStripPreview(Context context, Theme.ResourcesProvider provider, int account,
            boolean russian, java.util.function.IntConsumer onSelected, java.util.function.BooleanSupplier canSelect) {
        return createFolderStripPreview(context, provider, selectPreviewFolders(account, russian, true), onSelected, canSelect);
    }

    private static FilterTabsView createFolderStripPreview(Context context, Theme.ResourcesProvider provider,
            ArrayList<PreviewFolder> folders, java.util.function.IntConsumer onSelected, java.util.function.BooleanSupplier canSelect) {
        FilterTabsView strip = new FilterTabsView(context, provider);
        strip.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
        strip.setPadding(0, dp(7), 0, dp(7));
        strip.setOriGramFolderPresentationEnabled(true);
        strip.setDelegate(new FilterTabsView.FilterTabsViewDelegate() {
            @Override public int getTabCounter(int id) { return id >= 0 && id < folders.size() ? folders.get(id).count : 0; }
            @Override public int getUnmutedTabCounter(int id) { return id >= 0 && id < folders.size() ? folders.get(id).unmuted : 0; }
            @Override public void onPageSelected(FilterTabsView.Tab tab, boolean forward) {
                if (onSelected != null) onSelected.accept(tab.id);
            }
            @Override public void onPageScrolled(float progress) {}
            @Override public void onSamePageSelected() {}
            @Override public boolean didSelectTab(FilterTabsView.TabView tab, boolean selected) { return false; }
            @Override public boolean isTabMenuVisible() { return false; }
            @Override public void onDeletePressed(int id) {}
            @Override public void onPageReorder(int fromId, int toId) {}
            @Override public boolean canPerformActions() { return canSelect == null || canSelect.getAsBoolean(); }
        });
        boolean hideAll = false;
        if (SharedConfig.isOriGramHideAllChats()) {
            for (PreviewFolder folder : folders) {
                if (!folder.isDefault && !folder.locked) { hideAll = true; break; }
            }
        }
        for (int i = 0; i < folders.size(); i++) {
            PreviewFolder folder = folders.get(i);
            if (hideAll && folder.isDefault) continue;
            strip.addTab(i, folder.stableId, folder.name, folder.entities, folder.noanimate,
                    folder.isDefault, folder.locked, folder.iconRes, folder.iconChoice);
        }
        strip.finishAddingTabs(false);
        return strip;
    }

    private void addFolderControls() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        OriGramToggleButton name = new OriGramToggleButton(getContext(), provider, tr("Название", "Name"));
        OriGramToggleButton icon = new OriGramToggleButton(getContext(), provider, tr("Иконка", "Icon"));
        OriGramToggleButton counter = new OriGramToggleButton(getContext(), provider, tr("Счётчик", "Counter"));
        name.setLabelIcon(R.drawable.origram_control_text);
        icon.setLabelIcon(R.drawable.msg_folders);
        counter.setLabelIcon(R.drawable.msg_markunread);
        OriGramToggleButton[] buttons = {name, icon, counter};
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].setPadding(dp(4), dp(8), dp(4), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(4);
            row.addView(buttons[i], lp);
        }
        final FolderArrangementPreview sample = new FolderArrangementPreview();
        Runnable sync = () -> {
            int mode = SharedConfig.getOriGramFolderMode();
            name.setChecked(OriGramFolderLayout.hasName(mode));
            icon.setChecked(OriGramFolderLayout.hasIcon(mode));
            name.setEnabled(mode != OriGramFolderLayout.TEXT);
            icon.setEnabled(mode != OriGramFolderLayout.ICONS);
            counter.setChecked(SharedConfig.isOriGramFolderCounterVisible());
            sample.invalidate();
        };
        View.OnClickListener toggle = v -> {
            int mode = SharedConfig.getOriGramFolderMode();
            int next = v == name ? OriGramFolderLayout.toggleName(mode)
                    : v == icon ? OriGramFolderLayout.toggleIcon(mode) : mode;
            if (v != counter && mode == next) return;
            beginPreviewChange();
            SharedConfig.setOriGramFolderArrangement(next,
                    v == counter ? !SharedConfig.isOriGramFolderCounterVisible() : SharedConfig.isOriGramFolderCounterVisible(),
                    SharedConfig.getOriGramFolderNamePosition(), SharedConfig.getOriGramFolderCounterPosition());
            sync.run();
            refreshFolderPreview();
            queueRefreshReal();
        };
        for (OriGramToggleButton button : buttons) button.setOnClickListener(toggle);
        sync.run();
        addControl(row);
        addControl(sample);
        TextView hint = new TextView(getContext());
        hint.setText(tr("Зажмите название или счётчик и перетащите на нужную сторону", "Hold and drag the name or counter to a new position"));
        hint.setTextSize(13);
        hint.setTextColor(color(Theme.key_dialogTextGray2));
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(8), 0, dp(8), dp(4));
        addControl(hint);
        OriGramToggleButton onlyUnmuted = new OriGramToggleButton(getContext(), provider,
                tr("Только с уведомлениями", "Only chats with notifications"));
        onlyUnmuted.setLabelIcon(R.drawable.msg_notifications);
        onlyUnmuted.setChecked(SharedConfig.isOriGramFolderCounterUnmutedOnly());
        onlyUnmuted.setOnClickListener(v -> {
            boolean enabled = !SharedConfig.isOriGramFolderCounterUnmutedOnly();
            beginPreviewChange();
            SharedConfig.setOriGramFolderCounterUnmutedOnly(enabled);
            onlyUnmuted.setChecked(enabled);
            refreshFolderPreview();
            queueRefreshReal();
        });
        addControl(onlyUnmuted);
        OriGramToggleButton remember = new OriGramToggleButton(getContext(), provider,
                OriGramSettingsStrings.ogText("remember_folder_scroll"));
        remember.setLabelIcon(R.drawable.msg_stories_timer);
        remember.setChecked(org.telegram.ui.DialogsActivity.isOriFolderScrollEnabled());
        remember.setOnClickListener(v -> {
            boolean enabled = !org.telegram.ui.DialogsActivity.isOriFolderScrollEnabled();
            org.telegram.ui.DialogsActivity.setOriFolderScrollEnabled(enabled);
            remember.setChecked(enabled);
        });
        addControl(remember);
        OriGramToggleButton lastFolder = new OriGramToggleButton(getContext(), provider,
                OriGramSettingsStrings.ogText("remember_last_folder"));
        lastFolder.setLabelIcon(R.drawable.origram_filter_custom);
        lastFolder.setChecked(org.telegram.ui.DialogsActivity.isOriGramLastFolderEnabled());
        lastFolder.setOnClickListener(v -> {
            boolean enabled = !org.telegram.ui.DialogsActivity.isOriGramLastFolderEnabled();
            org.telegram.ui.DialogsActivity.setOriGramLastFolderEnabled(enabled);
            lastFolder.setChecked(enabled);
        });
        addControl(lastFolder);
        OriGramToggleButton loopFolders = new OriGramToggleButton(getContext(), provider,
                OriGramSettingsStrings.ogText("loop_folders"));
        loopFolders.setLabelIcon(R.drawable.msg_forward);
        loopFolders.setChecked(SharedConfig.isOriGramLoopFolders());
        loopFolders.setOnClickListener(v -> {
            boolean enabled = !SharedConfig.isOriGramLoopFolders();
            SharedConfig.setOriGramLoopFolders(enabled);
            loopFolders.setChecked(enabled);
            refreshFolderPreview();
        });
        addControl(loopFolders);
        ensureGestureOverlay();
        folderSelectorDropdown = new OriGramDropdown(getContext(), provider,
                OriGramSettingsStrings.ogText("folder_selector_style"),
                new String[]{OriGramSettingsStrings.ogText("folder_selector_fill"),
                        OriGramSettingsStrings.ogText("folder_selector_outline"),
                        OriGramSettingsStrings.ogText("folder_selector_line"),
                        OriGramSettingsStrings.ogText("folder_selector_fill_outline")},
                i -> SharedConfig.getOriGramFolderSelectorStyle() == i, i -> {
                    if (SharedConfig.getOriGramFolderSelectorStyle() != i) beginPreviewChange();
                    SharedConfig.setOriGramFolderSelectorStyle(i);
                    refreshFolderPreview();
                    queueRefreshReal();
                }, false, null);
        folderSelectorDropdown.setLabelIcon(R.drawable.origram_filter_custom);
        folderSelectorDropdown.setStandaloneOverlay(gestureOverlay);
        addControl(folderSelectorDropdown);
        OriGramToggleButton hideAll = new OriGramToggleButton(getContext(), provider,
                OriGramSettingsStrings.ogText("hide_all_chats_tab"));
        hideAll.setLabelIcon(R.drawable.origram_filter_all);
        hideAll.setChecked(SharedConfig.isOriGramHideAllChats());
        hideAll.setOnClickListener(v -> {
            boolean enabled = !SharedConfig.isOriGramHideAllChats();
            beginPreviewChange();
            SharedConfig.setOriGramHideAllChats(enabled);
            hideAll.setChecked(enabled);
            rebuildVisibleFolderPreview();
            queueRefreshReal();
        });
        addControl(hideAll);
    }

    private void refreshFolderPreview() {
        clearPreviewSwipe();
        if (folderPreview != null) {
            folderPreview.refreshOriGramFolderPresentation();
            folderPreview.requestLayout();
        }
        requestLayout();
    }

    private void resetGestureAt(float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View child = controlRows.get(i);
            child.getLocationOnScreen(location);
            if (y < location[1] || y >= location[1] + child.getHeight()) continue;
            if (i == 2) SharedConfig.setOriGramAvatarTapAction(SharedConfig.AVATAR_TAP_DEFAULT);
            else if (i == 3) SharedConfig.setOriGramQuickArchive(false);
            else if (i == 4) SharedConfig.setOriGramPreventSwipeUnarchive(false);
            else if (i < 2) SharedConfig.updateChatListSwipeSetting(i == 1, i == 1 ? SharedConfig.CHAT_SWIPE_NONE : SwipeGestureSettingsView.SWIPE_GESTURE_ARCHIVE);
            else return;
            refreshPreview();
            queueRefreshReal();
            buildControls();
            return;
        }
    }

    private void resetFolderAt(float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View child = controlRows.get(i);
            child.getLocationOnScreen(location);
            if (y < location[1] || y >= location[1] + child.getHeight()) continue;
            if (i <= 2) SharedConfig.resetOriGramFolderArrangement();
            else if (i == 3) SharedConfig.setOriGramFolderCounterUnmutedOnly(false);
            else if (i == 4) org.telegram.ui.DialogsActivity.setOriFolderScrollEnabled(true);
            else if (i == 5) org.telegram.ui.DialogsActivity.setOriGramLastFolderEnabled(true);
            else if (i == 6) SharedConfig.setOriGramLoopFolders(false);
            else if (i == 7) SharedConfig.setOriGramFolderSelectorStyle(SharedConfig.FOLDER_SELECTOR_FILL);
            else if (i == 8) SharedConfig.setOriGramHideAllChats(false);
            else return;
            queueRefreshReal();
            buildControls();
            return;
        }
    }

    /** Enlarged version of the same geometry used by the native folder strip. */
    private final class FolderArrangementPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.drawable.Drawable icon;
        private final String label;
        private final String number;
        private float scale = 2.2f;
        private OriGramFolderLayout.Geometry layout;
        private float originX, originY, downX, downY, fingerX, fingerY;
        private final OriGramGestureFollow fingerFollowX = new OriGramGestureFollow(0f, .5f, value -> invalidate());
        private final OriGramGestureFollow fingerFollowY = new OriGramGestureFollow(0f, .5f, value -> invalidate());
        private int held = -1, candidate, namePosition, counterPosition;
        private boolean dragMoved;
        private final float[] dropX = new float[8], dropY = new float[8];
        private boolean dragging, settling;
        private float grabX, grabY, lift, releaseProgress;
        private ValueAnimator slotAnimator, floatAnimator;
        // Coordinates in unscaled preview space, relative to the card center.
        private final android.graphics.RectF[] slots = rects(), fromSlots = rects(), toSlots = rects();
        private final android.graphics.RectF floating = new android.graphics.RectF();
        private final android.graphics.RectF releaseFrom = new android.graphics.RectF();
        private final Runnable hold = () -> {
            if (held < 0) return;
            // The panel has a manual dispatch-level drag recognizer. Lock
            // that recognizer as well as Android's normal parent interception.
            panel.claimChildDrag();
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            dragging = true;
            dragMoved = false;
            prepareDropTargets();
            fingerFollowX.snap(fingerX);
            fingerFollowY.snap(fingerY);
            android.graphics.RectF part = slots[held];
            grabX = part.centerX() - (fingerX - getWidth() / 2f) / scale;
            grabY = part.centerY() - (fingerY - getHeight() / 2f) / scale;
            lift = 0f;
            floatAnimator = ValueAnimator.ofFloat(0f, 1f);
            floatAnimator.setDuration(180);
            floatAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            floatAnimator.addUpdateListener(a -> {
                lift = (float) a.getAnimatedValue();
                invalidate();
            });
            floatAnimator.start();
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        };

        FolderArrangementPreview() {
            super(OriGramChatListEditor.this.getContext());
            PreviewFolder example = previewFolders.get(0);
            for (PreviewFolder folder : previewFolders) {
                if (!folder.isDefault) { example = folder; break; }
            }
            label = example.name;
            // Keep the drag handle available even if the user's folder is read.
            number = example.count > 0 ? String.valueOf(example.count) : "12";
            icon = getContext().getDrawable(FilterTabsView.folderIconResource(example.iconChoice, example.iconRes)).mutate();
            setBackground(rounded(color(Theme.key_windowBackgroundWhite), 16));
            setMinimumHeight(dp(154));
            setContentDescription(tr("Компоновка папки. Удерживайте иконку, название или счётчик для перемещения",
                    "Folder layout. Hold the icon, name or counter to move it"));
        }

        private OriGramFolderLayout.Geometry geometry(int np, int cp) {
            int mode = SharedConfig.getOriGramFolderMode();
            boolean showIcon = OriGramFolderLayout.hasIcon(mode), showName = OriGramFolderLayout.hasName(mode);
            boolean showCounter = SharedConfig.isOriGramFolderCounterVisible();
            boolean corner = showIcon && cp >= OriGramFolderLayout.TOP_LEFT;
            paint.setTypeface(AndroidUtilities.bold());
            paint.setTextSize(dp(14));
            float nw = showName ? paint.measureText(label) : 0;
            paint.setTextSize(dp(corner ? 10 : 12));
            float cw = showCounter ? Math.max(dp(corner ? 13 : 17), paint.measureText(number) + dp(corner ? 5 : 10)) : 0;
            return OriGramFolderLayout.arrange(showIcon ? dp(29) : 0, showIcon ? dp(29) : 0,
                    nw, showName ? dp(17) : 0, cw, showCounter ? dp(corner ? 13 : 17.333f) : 0,
                    dp(showIcon ? 2 : 4), np, cp);
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), dp(154));
        }

        private android.graphics.RectF[] rects() {
            return new android.graphics.RectF[] {new android.graphics.RectF(), new android.graphics.RectF(), new android.graphics.RectF()};
        }

        private void fillSlots(OriGramFolderLayout.Geometry g, android.graphics.RectF[] out) {
            setSlot(out[0], g.icon, g);
            setSlot(out[1], g.name, g);
            setSlot(out[2], g.counter, g);
        }

        private void setSlot(android.graphics.RectF r, OriGramFolderLayout.Element part, OriGramFolderLayout.Geometry g) {
            float x = part.x - g.width / 2f, y = part.y - g.height / 2f;
            r.set(x, y, x + part.width, y + part.height);
        }

        private void mixRect(android.graphics.RectF out, android.graphics.RectF a, android.graphics.RectF b, float t) {
            out.set(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t,
                    a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t);
        }

        private void animateSlots(OriGramFolderLayout.Geometry target) {
            if (slotAnimator != null) slotAnimator.cancel();
            for (int i = 0; i < slots.length; i++) fromSlots[i].set(slots[i]);
            fillSlots(target, toSlots);
            slotAnimator = ValueAnimator.ofFloat(0f, 1f);
            slotAnimator.setDuration(200);
            slotAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            slotAnimator.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                for (int i = 0; i < slots.length; i++) mixRect(slots[i], fromSlots[i], toSlots[i], t);
                invalidate();
            });
            slotAnimator.start();
        }

        private void updateFloating() {
            android.graphics.RectF part = slots[held];
            float hw = part.width() / 2f, hh = part.height() / 2f;
            float cx = (fingerFollowX.get() - getWidth() / 2f) / scale + grabX;
            // Lift a little farther above the fingertip, independent of preview scale.
            float cy = (fingerFollowY.get() - getHeight() / 2f) / scale + grabY - dp(44) / scale * lift;
            float maxX = Math.max(0, (getWidth() / 2f - dp(4)) / scale - hw);
            float maxY = Math.max(0, (getHeight() / 2f - dp(4)) / scale - hh);
            cx = Math.max(-maxX, Math.min(maxX, cx));
            cy = Math.max(-maxY, Math.min(maxY, cy));
            floating.set(cx - hw, cy - hh, cx + hw, cy + hh);
        }

        private void drawElement(Canvas canvas, android.graphics.RectF part, int type, int alpha) {
            if (part.isEmpty() || alpha <= 0) return;
            float x = part.left, y = part.top, width = part.width(), height = part.height();
            int foreground = color(Theme.key_chats_tabUnreadActiveBackground);
            if (type == 1) {
                paint.setTypeface(AndroidUtilities.bold());
                paint.setTextSize(dp(14));
                paint.setColor(color(Theme.key_windowBackgroundWhiteBlackText));
                paint.setAlpha(alpha);
                canvas.drawText(label, x, y + height / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            } else if (type == 2) {
                paint.setColor(foreground);
                paint.setAlpha(alpha);
                canvas.drawRoundRect(x, y, x + width, y + height, height / 2f, height / 2f, paint);
                paint.setTextSize(dp(10) + (dp(12) - dp(10)) * Math.max(0f, Math.min(1f, (height - dp(13)) / Math.max(1f, dp(17.333f) - dp(13)))));
                paint.setColor(color(Theme.key_windowBackgroundWhite));
                paint.setAlpha(alpha);
                canvas.drawText(number, x + (width - paint.measureText(number)) / 2f,
                        y + height / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            } else {
                icon.setTint(color(Theme.key_windowBackgroundWhiteBlackText));
                icon.setAlpha(alpha);
                icon.setBounds(Math.round(x), Math.round(y), Math.round(x + width), Math.round(y + height));
                icon.draw(canvas);
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!dragging && !settling) {
                namePosition = SharedConfig.getOriGramFolderNamePosition();
                counterPosition = SharedConfig.getOriGramFolderCounterPosition();
                layout = geometry(namePosition, counterPosition);
                // Fit every possible arrangement at one scale, but center the
                // entire composition rather than pinning the icon to the middle.
                float maxWidth = 1f, maxHeight = 1f;
                for (int np = OriGramFolderLayout.LEFT; np <= OriGramFolderLayout.BOTTOM; np++) {
                    for (int cp = OriGramFolderLayout.LEFT; cp <= OriGramFolderLayout.BOTTOM_RIGHT; cp++) {
                        if (cp == OriGramFolderLayout.TOP || cp == OriGramFolderLayout.BOTTOM) continue;
                        OriGramFolderLayout.Geometry option = geometry(np, cp);
                        maxWidth = Math.max(maxWidth, option.width);
                        maxHeight = Math.max(maxHeight, option.height);
                    }
                }
                scale = Math.max(.01f, Math.min(2.2f, Math.min((getWidth() - dp(16)) / maxWidth,
                        (getHeight() - dp(16)) / maxHeight)));
                originX = (getWidth() - layout.width * scale) / 2f;
                originY = (getHeight() - layout.height * scale) / 2f;
                fillSlots(layout, slots);
            }
            if (dragging) {
                updateFloating();
                if (dragMoved) updateDropCandidate();
            }
            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            canvas.scale(scale, scale);
            for (int i = 0; i < slots.length; i++) {
                int alpha = (dragging || settling) && held == i ? (settling ? Math.round(70 * (1f - releaseProgress)) : 70) : 255;
                drawElement(canvas, slots[i], i, alpha);
            }
            if (dragging || settling) {
                if (settling) mixRect(floating, releaseFrom, slots[held], releaseProgress);
                drawElement(canvas, floating, held, 255);
            }
            canvas.restore();
        }

        private boolean hit(OriGramFolderLayout.Element part, float x, float y) {
            float px = (x - originX) / scale, py = (y - originY) / scale;
            return part.visible() && px >= part.x - dp(3) && px <= part.x + part.width + dp(3)
                    && py >= part.y - dp(3) && py <= part.y + part.height + dp(3);
        }

        // Moving the icon changes the relative position of the name (or the
        // counter in icon-only mode). The persisted arrangement needs no new fields.
        private boolean movesName() {
            return held == 1 || held == 0 && layout.name.visible();
        }

        private boolean validDrop(int position) {
            if (movesName()) return position <= OriGramFolderLayout.BOTTOM;
            return position == OriGramFolderLayout.LEFT || position == OriGramFolderLayout.RIGHT
                    || layout.icon.visible() && position >= OriGramFolderLayout.TOP_LEFT;
        }

        private int initialPosition() {
            if (movesName()) return namePosition;
            if (!layout.icon.visible() && counterPosition >= OriGramFolderLayout.TOP_LEFT) {
                return counterPosition == OriGramFolderLayout.TOP_LEFT || counterPosition == OriGramFolderLayout.BOTTOM_LEFT
                        ? OriGramFolderLayout.LEFT : OriGramFolderLayout.RIGHT;
            }
            return counterPosition;
        }

        private OriGramFolderLayout.Geometry candidateGeometry(int position) {
            return geometry(movesName() ? position : namePosition, movesName() ? counterPosition : position);
        }

        private void prepareDropTargets() {
            // Fixed centers of the actual preview slots: no angular sectors,
            // no empty strips between them and no moving reference point.
            for (int position = 0; position < dropX.length; position++) {
                if (!validDrop(position)) continue;
                OriGramFolderLayout.Geometry g = candidateGeometry(position);
                OriGramFolderLayout.Element part = held == 0 ? g.icon : held == 1 ? g.name : g.counter;
                dropX[position] = part.centerX() - g.width / 2f;
                dropY[position] = part.centerY() - g.height / 2f;
            }
        }

        private float dropDistance(int position) {
            return (float) Math.hypot(floating.centerX() - dropX[position], floating.centerY() - dropY[position]);
        }

        private void updateDropCandidate() {
            int best = candidate;
            float bestDistance = dropDistance(candidate);
            for (int position = 0; position < dropX.length; position++) {
                if (!validDrop(position)) continue;
                float distance = dropDistance(position);
                if (distance < bestDistance) {
                    best = position;
                    bestDistance = distance;
                }
            }
            // Tiny hysteresis avoids flicker without creating a broad dead zone.
            if (best != candidate && bestDistance + dp(2) / scale < dropDistance(candidate)) {
                candidate = best;
                animateSlots(candidateGeometry(candidate));
            }
        }

        private int hitPart(float x, float y) {
            // The counter is painted above the icon, so the exact badge
            // bounds take priority when the two interactive areas overlap.
            float px = (x - originX) / scale, py = (y - originY) / scale;
            OriGramFolderLayout.Element badge = layout.counter;
            if (badge.visible() && px >= badge.x && px <= badge.x + badge.width
                    && py >= badge.y && py <= badge.y + badge.height) return 2;
            int result = -1;
            float best = Float.MAX_VALUE;
            OriGramFolderLayout.Element[] parts = {layout.icon, layout.name, layout.counter};
            for (int i = 0; i < parts.length; i++) {
                if (i == 0 && !layout.name.visible() && !layout.counter.visible()) continue;
                if (i == 1 && !layout.icon.visible()) continue;
                if (!hit(parts[i], x, y)) continue;
                float distance = (float) Math.hypot((x - originX) / scale - parts[i].centerX(),
                        (y - originY) / scale - parts[i].centerY());
                if (distance < best) {
                    best = distance;
                    result = i;
                }
            }
            return result;
        }

        private void stopFloatAnimation() {
            if (floatAnimator != null) {
                floatAnimator.removeAllListeners();
                floatAnimator.cancel();
                floatAnimator = null;
            }
        }

        private void finish(boolean apply) {
            removeCallbacks(hold);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            if (!dragging) {
                if (!settling) held = -1;
                return;
            }
            updateFloating();
            if (apply && dragMoved) updateDropCandidate();
            fingerFollowX.stop();
            fingerFollowY.stop();
            releaseFrom.set(floating);
            stopFloatAnimation();
            dragging = false;
            settling = true;
            releaseProgress = 0f;
            if (apply && candidate != initialPosition()) {
                beginPreviewChange();
                SharedConfig.setOriGramFolderArrangement(SharedConfig.getOriGramFolderMode(),
                        SharedConfig.isOriGramFolderCounterVisible(),
                        movesName() ? candidate : namePosition, movesName() ? counterPosition : candidate);
                refreshFolderPreview();
                queueRefreshReal();
            }
            animateSlots(geometry(SharedConfig.getOriGramFolderNamePosition(), SharedConfig.getOriGramFolderCounterPosition()));
            floatAnimator = ValueAnimator.ofFloat(0f, 1f);
            floatAnimator.setDuration(220);
            floatAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            floatAnimator.addUpdateListener(a -> {
                releaseProgress = (float) a.getAnimatedValue();
                if (releaseProgress >= 1f) {
                    settling = false;
                    held = -1;
                }
                invalidate();
            });
            floatAnimator.start();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (settling) return false;
                    if (layout == null) return false;
                    held = hitPart(event.getX(), event.getY());
                    if (held < 0) return false;
                    downX = fingerX = event.getX();
                    downY = fingerY = event.getY();
                    candidate = initialPosition();
                    postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (held < 0) return false;
                    fingerX = event.getX(); fingerY = event.getY();
                    if (dragging) {
                        fingerFollowX.setTarget(fingerX);
                        fingerFollowY.setTarget(fingerY);
                        dragMoved |= Math.hypot(fingerX - downX, fingerY - downY) > dp(3);
                        invalidate();
                    } else if (Math.hypot(fingerX - downX, fingerY - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                        removeCallbacks(hold);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    finish(true);
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL:
                    finish(false);
                    return true;
            }
            return held >= 0;
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(hold);
            fingerFollowX.stop();
            fingerFollowY.stop();
            stopFloatAnimation();
            if (slotAnimator != null) {
                slotAnimator.cancel();
                slotAnimator = null;
            }
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            dragging = settling = false;
            held = -1;
            super.onDetachedFromWindow();
        }
    }

    private TextView avatarCategory(String label,int icon,Runnable open){
        OriGramActionButton item = new OriGramActionButton(getContext(), provider,
                OriGramActionButton.Kind.ACTION, label);
        OriGramInlineLabelIcon.apply(item, icon);
        item.setOnClickListener(v -> open.run());
        return item;
    }

    private void openAvatarEditor(int type){
        if(bodyMorph!=null||selected!=1||avatarEditType==type)return;
        if(type>=DialogCell.ORIGRAM_AVATAR_SAVED)lastSystemAvatarType=type;
        else if(type>=0)lastChatAvatarType=type;
        resetMode=false;
        startBodyMorph(1,type);
    }

    private void buildAvatarEditor(){
        final boolean system=avatarEditType>=DialogCell.ORIGRAM_AVATAR_SAVED;
        final int first=system?DialogCell.ORIGRAM_AVATAR_SAVED:DialogCell.ORIGRAM_AVATAR_PERSON;
        final int count=system?2:5;
        LinearLayout row=new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);row.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        View back=new View(getContext()){
            private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path chevron=new Path();
            @Override protected void onDraw(Canvas canvas){
                super.onDraw(canvas);
                float x=getWidth()/2f,y=getHeight()/2f;
                ink.setColor(color(Theme.key_dialogTextBlack));ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(dp(1.8f));ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
                chevron.rewind();chevron.moveTo(x+dp(2),y-dp(5));chevron.lineTo(x-dp(2),y);chevron.lineTo(x+dp(2),y+dp(5));
                canvas.drawPath(chevron,ink);
            }
        };
        back.setContentDescription(tr("Назад к аватаркам","Back to avatars"));
        back.setFocusable(true);
        back.setOnClickListener(v->openAvatarEditor(-1));
        row.addView(back,new LayoutParams(dp(28),dp(OriGramPreviewEditor.TAB_HEIGHT)));
        OriGramPreviewEditor.TabStrip tabs=new OriGramPreviewEditor.TabStrip(getContext(),()->OriGramSettingsCapsules.controlSurfaceColor(provider));
        tabs.setBackground(OriGramPreviewEditor.tabSurface(OriGramSettingsCapsules.sectionSurfaceColor(provider)));
        row.addView(tabs,new LinearLayout.LayoutParams(0,dp(OriGramPreviewEditor.TAB_HEIGHT),1f));
        final LinearLayout host=new LinearLayout(getContext());host.setOrientation(VERTICAL);
        java.util.function.IntConsumer selectType=index->{
            if(index<0||index>=count)return;
            int type=first+index;
            if(avatarEditType!=type){
                avatarEditType=type;
                if(system)lastSystemAvatarType=type;else lastChatAvatarType=type;
                bindAvatarEditor(host,type);
            }
            tabs.select(index,true);
            for(int i=0;i<tabs.getChildCount();i++){
                TextView item=(TextView)tabs.getChildAt(i);
                item.setSelected(i==index);
                item.setTextColor(color(i==index?Theme.key_featuredStickers_addButton:Theme.key_dialogTextBlack));
            }
        };
        tabs.setTabGestures(selectType);
        for(int i=0;i<count;i++){
            final int index=i;
            TextView item=new TextView(getContext());
            item.setText(OriGramAvatarShapeEditor.label(first+i,russian));
            item.setTextSize(13);item.setGravity(Gravity.CENTER);item.setSingleLine(true);
            item.setPadding(dp(2),0,dp(2),0);
            androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(item,10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            item.setOnClickListener(v->selectType.accept(index));
            tabs.addView(item,new LinearLayout.LayoutParams(0,-1,1f));
        }
        selectType.accept(avatarEditType-first);tabs.select(avatarEditType-first,false);
        addControl(row);addControl(host);bindAvatarEditor(host,avatarEditType);
    }

    private void bindAvatarEditor(LinearLayout host,int type){
        OriGramAvatarShapeEditor editor=avatarEditors[type];
        if(editor==null){
            editor=OriGramAvatarShapeEditor.inline(getContext(),provider,russian,type,account,previewAvatarPeer(type),(shape,radius)->{
                DialogCell.setOriGramTypedAvatarRadius(type,radius);
                OriGramAvatarShape.set(type,shape);
                refreshPreviewAvatarType(type);
                queueRefreshReal();
            });
            avatarEditors[type]=editor;
        }
        if(editor.getParent() instanceof ViewGroup)((ViewGroup)editor.getParent()).removeView(editor);
        host.removeAllViews();
        host.addView(editor,new LinearLayout.LayoutParams(-1,-2));
    }

    private TLObject previewAvatarPeer(int type){
        int role=previewRole(type);
        DialogCell.OriGramPreviewSnapshot real=previewDialog(role,previewPeers,account);
        return real==null?null:real.avatarPeer();
    }

    private View avatarRadiusSlider(int type) {
        return OriGramAvatarShapeEditor.thumbnail(getContext(),provider,russian,type,account,previewAvatarPeer(type),()->openAvatarEditor(type));
    }

    private void invalidateAvatarThumbnail(View view) {
        view.invalidate();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) invalidateAvatarThumbnail(group.getChildAt(i));
        }
    }

    private void ensureGestureOverlay() {
        if (gestureOverlay == null && getParent() instanceof FrameLayout) {
            gestureOverlay = new org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay(getContext());
            ((FrameLayout) getParent()).addView(gestureOverlay, new FrameLayout.LayoutParams(-1, -1));
        }
    }

    private OriGramDropdown gestureDropdown(boolean right, String[] actions) {
        ensureGestureOverlay();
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
        dropdown.setChoiceIcons(R.drawable.msg_pin, R.drawable.msg_markread,
                R.drawable.msg_archive, R.drawable.msg_mute, R.drawable.msg_delete,
                R.drawable.msg_folders, R.drawable.msg_block);
        dropdown.setStandaloneOverlay(gestureOverlay);
        return dropdown;
    }

    private void updateResetHeader() {
        if (selected < 0) return;
        int target = pendingTab >= 0 ? pendingTab : selected;
        titleMotion.show(title, resetMode ? OriGramSettingsStrings.ogText("effects_reset_hint") : titles[target],
                resetMode ? 15 : 20, target);
        reset.setActive(resetMode);
        reset.setVisibility(View.GONE);
    }

    private void setResetMode(boolean enabled) {
        resetMode = enabled;
        resetRow = -1;
        updateResetHeader();
    }

    private int hitControl(float x, float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View child = controlRows.get(i);
            if (!child.isShown()) continue;
            child.getLocationOnScreen(location);
            if (x >= location[0] && x < location[0] + child.getWidth()
                    && y >= location[1] && y < location[1] + child.getHeight()) return i;
        }
        return -1;
    }

    private void showResetOptions() {
        if (!(getParent() instanceof FrameLayout)) return;
        resetMenuOverlay.show((FrameLayout) getParent(), reset, provider,
                foldersOnly ? new String[]{"effects_reset_tab", "effects_reset_one"}
                        : new String[]{"effects_reset_tab", "effects_reset_all", "effects_reset_one"}, action -> {
                    if (action == (foldersOnly ? 1 : 2)) setResetMode(true);
                    else {
                        setResetMode(false);
                        resetSettings(action == 1);
                    }
                });
    }

    private void resetLayoutAt(float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View child = controlRows.get(i);
            child.getLocationOnScreen(location);
            if (y < location[1] || y >= location[1] + child.getHeight()) continue;
            if (i == 0) SharedConfig.setUseThreeLinesLayout(false);
            else if (i == 1) SharedConfig.setOriGramReverseDialogOrder(false);
            else if (i == 2) SharedConfig.setOriGramUnreadPriority(0);
            else if (i == 3) SharedConfig.setOriGramUnreadUnmutedOnly(true);
            else if (i == 4) SharedConfig.setOriGramArchiveInFolderMenu(false);
            else return;
            refreshPreview();
            queueRefreshReal();
            buildControls();
            break;
        }
    }

    private void resetAvatarAt(float x, float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View row = controlRows.get(i);
            row.getLocationOnScreen(location);
            if (y < location[1] || y >= location[1] + row.getHeight()) continue;
            View target = row;
            if (i == 0) {
                boolean system = x >= location[0] + row.getWidth() / 2f;
                int first=system?DialogCell.ORIGRAM_AVATAR_SAVED:DialogCell.ORIGRAM_AVATAR_PERSON;
                int end=system?DialogCell.ORIGRAM_AVATAR_COUNT:DialogCell.ORIGRAM_AVATAR_SAVED;
                for(int type=first;type<end;type++){
                    DialogCell.setOriGramTypedAvatarRadius(type,DialogCell.defaultOriGramTypedAvatarRadius(type));
                    OriGramAvatarShape.set(type,null);
                }
            } else if (i == 1) {
                SharedConfig.setOriGramSenderAvatars(false);
            } else if (i == 2) {
                SharedConfig.setOriGramOnlineIndicator(true);
            }
            refreshPreview();
            queueRefreshReal();
            buildControls();
            return;
        }
    }

    private void resetDisplayAt(float y) {
        int[] location = new int[2];
        for (int i = 0; i < controlRows.size(); i++) {
            View child = controlRows.get(i);
            child.getLocationOnScreen(location);
            if (y < location[1] || y >= location[1] + child.getHeight()) continue;
            if (i == 0) SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT_LIST, false);
            else if (i == 1) SharedConfig.MessageOption.DIALOG_ACTIVITY_STATUS.set(false);
            refreshPreview();
            queueRefreshReal();
            buildControls();
            break;
        }
    }

    private void resetSettings(boolean all) {
        avatarEditType=-1;java.util.Arrays.fill(avatarEditors,null);
        if (!foldersOnly && (all || selected == 0)) {
            SharedConfig.setUseThreeLinesLayout(false);
            SharedConfig.setOriGramUnreadPriority(0);
            SharedConfig.setOriGramReverseDialogOrder(false);
            SharedConfig.setOriGramUnreadUnmutedOnly(true);
            SharedConfig.setOriGramArchiveInFolderMenu(false);
        }
        if (!foldersOnly && (all || selected == 1)) {
            for (int type = DialogCell.ORIGRAM_AVATAR_PERSON; type < DialogCell.ORIGRAM_AVATAR_COUNT; type++) {
                DialogCell.setOriGramTypedAvatarRadius(type, DialogCell.defaultOriGramTypedAvatarRadius(type));
                OriGramAvatarShape.set(type, null);
            }
            SharedConfig.setOriGramSenderAvatars(false);
            SharedConfig.setOriGramOnlineIndicator(true);
        }
        if (!foldersOnly && (all || selected == 2)) {
            SharedConfig.setOriGramSeconds(SharedConfig.SECONDS_CHAT_LIST, false);
            SharedConfig.MessageOption.DIALOG_ACTIVITY_STATUS.set(false);
        }
        if (!foldersOnly && (all || selected == 3)) {
            SharedConfig.updateChatListSwipeSetting(-1);
            SharedConfig.setOriGramAvatarTapAction(SharedConfig.AVATAR_TAP_DEFAULT);
            SharedConfig.setOriGramQuickArchive(false);
            SharedConfig.setOriGramPreventSwipeUnarchive(false);
        }
        if (foldersOnly) {
            SharedConfig.resetOriGramFolderArrangement();
            org.telegram.ui.DialogsActivity.setOriFolderScrollEnabled(true);
            org.telegram.ui.DialogsActivity.setOriGramLastFolderEnabled(true);
            SharedConfig.setOriGramLoopFolders(false);
            SharedConfig.setOriGramFolderSelectorStyle(SharedConfig.FOLDER_SELECTOR_FILL);
            SharedConfig.setOriGramHideAllChats(false);
        }
        refreshPreview();
        queueRefreshReal();
        buildControls();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Install the sibling overlay after the parent has finished dispatching attachment.
        post(() -> {
            if (!isAttachedToWindow()) return;
            ensureGestureOverlay();
            if (priorityDropdown != null) priorityDropdown.setStandaloneOverlay(gestureOverlay);
            if (folderSelectorDropdown != null) folderSelectorDropdown.setStandaloneOverlay(gestureOverlay);
            if (leftSwipeDropdown != null) leftSwipeDropdown.setStandaloneOverlay(gestureOverlay);
            if (rightSwipeDropdown != null) rightSwipeDropdown.setStandaloneOverlay(gestureOverlay);
            if (avatarTapDropdown != null) avatarTapDropdown.setStandaloneOverlay(gestureOverlay);
        });
    }

    @Override protected void onDetachedFromWindow() {
        flushRefreshReal();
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
        if (!foldersOnly) {
            // Leaving the editor is a new session for the underlying settings preview.
            for (PassivePreview passive : new ArrayList<>(passivePreviews.keySet())) {
                if (passive != null && passive.account == account && passive.isAttachedToWindow()) {
                    passive.refreshFromDialogs();
                }
            }
        }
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
                case 4:
                    path.moveTo(3, 7);
                    path.lineTo(3, 5);
                    path.quadTo(3, 3, 5, 3);
                    path.lineTo(9, 3);
                    path.lineTo(12, 6);
                    path.lineTo(19, 6);
                    path.quadTo(21, 6, 21, 8);
                    path.lineTo(21, 18);
                    path.quadTo(21, 20, 19, 20);
                    path.lineTo(5, 20);
                    path.quadTo(3, 20, 3, 18);
                    path.close();
                    c.drawPath(path, paint); break;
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
