package org.telegram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.animation.Animator;
import java.util.ArrayList;
import android.os.Parcelable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.ActionBar.SimpleButtonMenuHost;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OriGramSliderStyle;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramCapsuleSlider;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramFloodEngine;
import org.telegram.ui.Components.OriGramFrostEngine;
import org.telegram.ui.Components.OriGramLeafEngine;
import org.telegram.ui.Components.OriGramFogEngine;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramSnowEngine;
import org.telegram.ui.Components.OriGramStormEngine;
import org.telegram.ui.Components.OriGramWeatherAudio;
import org.telegram.ui.Components.OriGramWeatherPreview;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;
import org.telegram.ui.Cells.ChatMessageCell;

/** One weather settings sheet in Fun, with independent tabs for each effect. */
public class OriGramSnowSettingsActivity extends BaseFragment {
    private RecyclerListView listView;
    private EffectsPanel effectsPanel;
    private Parcelable effectsListState;
    private boolean effectsBackgroundDetached;
    private int effectsActionBarVisibility = View.VISIBLE;
    private int selectedEffect;
    private static final int COMMON = 6;
    private final int[] effectScrollY = new int[COMMON + 1];

    private static final String[] EFFECT_LABELS = {"weather_snow", "weather_rain", "weather_storm", "weather_frost", "weather_leaves", "weather_fog"};
    private static final String[] SNOW_LABELS = {"snow_fall", "snow_caps", "snow_posts", "snow_messages", "snow_fall_over_messages", "snow_shake_caps", "weather_over_media", "snow_regrow_caps"};
    private static final String[] FLOOD_LABELS = {"flood_rain_enabled", "flood_accumulate", "flood_glass_drops", "flood_rubber_duck", "flood_refraction"};
    private static final int[] FLOOD_OPTIONS = {0, 4, 6, 7, 3};
    private static final String[] LEVELS = {"snow_low", "snow_medium", "snow_high"};
    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }

    @Override protected boolean useSimpleActionBar() { return true; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Nullable @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(text("fun"));
        org.telegram.ui.ActionBar.SimpleActionBarMenu menu = simpleActionBar.createMenu();
        menu.addItem(0, R.drawable.ic_ab_other).addSubItem(1,
                R.drawable.origram_weather_lucide_cloud_lightning, text("effects_title"));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) finishFragment();
                else if (id == 1) showEffectsSheet();
            }
        });
        FrameLayout root = new FrameLayout(context);
        // Own-background fragments must supply an opaque surface even before
        // their list has laid out, including during navigation transitions.
        org.telegram.ui.ActionBar.ThemeBind.backgroundColor(root, Theme.key_windowBackgroundGray, getResourceProvider());
        fragmentView = root;
        listView = new RecyclerListView(context);
        org.telegram.ui.ActionBar.ThemeBind.backgroundColor(listView, Theme.key_windowBackgroundGray, getResourceProvider());
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(new RecyclerListView.SelectionAdapter() {
            @Override public int getItemCount() { return 1; }
            @Override public boolean isEnabled(RecyclerView.ViewHolder holder) { return false; }
            @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                LinearLayout group = new LinearLayout(context) {
                    @Override protected void dispatchDraw(Canvas canvas) {
                        super.dispatchDraw(canvas);
                        if (getChildCount() > 1) {
                            org.telegram.ui.Components.OriGramStaticWeatherPreview.drawCardCap(canvas, this, getChildAt(0));
                        }
                    }
                };
                group.setOrientation(LinearLayout.VERTICAL);
                group.setPadding(dp(12), dp(12), dp(12), dp(6));
                group.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                // Same heading + passive native chat preview pattern as chat personalization.
                TextView heading = centered(context, text("effects_title"), 14, true, Theme.key_windowBackgroundWhiteBlueHeader);
                heading.setIncludeFontPadding(false);
                GradientDrawable headingSurface = new GradientDrawable();
                headingSurface.setColor(getThemedColor(Theme.key_windowBackgroundWhite));
                float r = dp(16);
                headingSurface.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
                heading.setBackground(headingSurface);
                group.addView(heading, new LinearLayout.LayoutParams(-1, dp(34)));
                FrameLayout previewCard = new FrameLayout(context) {
                    private final Path previewClip = new Path();
                    @Override protected void dispatchDraw(Canvas canvas) {
                        int save = canvas.save();
                        float r = dp(16);
                        previewClip.rewind();
                        previewClip.addRoundRect(0, 0, getWidth(), getHeight(),
                                new float[]{0,0,0,0,r,r,r,r}, Path.Direction.CW);
                        canvas.clipPath(previewClip);
                        super.dispatchDraw(canvas);
                        if (getChildCount() > 0 && getChildAt(0) instanceof ThemePreviewMessagesCell) {
                            org.telegram.ui.Components.OriGramStaticWeatherPreview.draw(canvas, this,
                                    (ThemePreviewMessagesCell) getChildAt(0));
                        }
                        canvas.restoreToCount(save);
                    }
                };
                GradientDrawable background = new GradientDrawable();
                background.setColor(getThemedColor(Theme.key_windowBackgroundWhite));
                background.setCornerRadii(new float[]{0,0,0,0,r,r,r,r});
                previewCard.setBackground(background);
                ThemePreviewMessagesCell preview = new ThemePreviewMessagesCell(context, parentLayout,
                        ThemePreviewMessagesCell.TYPE_ORIGRAM_WEATHER, 0, getResourceProvider()) {
                    @Override protected boolean isPassiveAppearancePreview() { return true; }
                    @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }
                };
                for (ChatMessageCell cell : preview.getCells()) {
                    if (cell == null) continue;
                    cell.setClickable(false);
                    cell.setLongClickable(false);
                }
                preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                previewCard.addView(preview, new FrameLayout.LayoutParams(-1, -2));
                previewCard.setClickable(true);
                previewCard.setFocusable(true);
                previewCard.setContentDescription(text("effects_title"));
                previewCard.setOnClickListener(v -> showEffectsSheet());
                heading.setOnClickListener(v -> showEffectsSheet());
                group.addView(previewCard, new LinearLayout.LayoutParams(-1, -2));
                return new RecyclerListView.Holder(group);
            }
            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {}
        });
        root.addView(listView, LayoutHelper.createFrame(-1, -1));
        return root;
    }

    private TextView centered(Context context, String label, int size, boolean bold, int colorKey) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(getThemedColor(colorKey));
        if (bold) view.setTypeface(AndroidUtilities.bold());
        return view;
    }

    private boolean effectEnabled(int kind) {
        switch (kind) {
            case 0: return OriGramSnowEngine.getOption(1);
            case 1: return OriGramFloodEngine.getOption(0);
            case 2: return OriGramStormEngine.getOption(0);
            case 3: return OriGramFrostEngine.getOption(0);
            case 4: return OriGramLeafEngine.getOption(0);
            case 5: return OriGramFogEngine.getOption(0);
            default: return false;
        }
    }

    private LinearLayout weatherButton(Context context, int kind, Runnable onClick) {
        final boolean rain = kind == 1;
        final boolean storm = kind == 2;
        final boolean frost = kind == 3;
        final boolean leaves = kind == 4;
        final boolean fog = kind == 5;
        final String label = text(EFFECT_LABELS[kind]);
        LinearLayout button = new LinearLayout(context);
        button.setOrientation(LinearLayout.VERTICAL);
        button.setGravity(Gravity.CENTER);
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(label);
        final int[] icons = {R.drawable.origram_weather_lucide_snowflake, R.drawable.origram_weather_lucide_cloud_rain, R.drawable.origram_weather_lucide_cloud_lightning, R.drawable.origram_weather_lucide_thermometer_snowflake, R.drawable.origram_weather_lucide_leaf, R.drawable.origram_weather_lucide_cloud_fog};
        View icon = new View(context) {
            private final android.graphics.drawable.Drawable drawable = context.getDrawable(icons[kind]).mutate();
            private final android.graphics.Paint dotPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float enabled = getTag() instanceof Float ? (Float) getTag() : 0f;
                int color = ((TextView) button.getChildAt(1)).getCurrentTextColor();
                int size = dp(24);
                int x = (getWidth() - size) / 2;
                int y = Math.round((getHeight() - size) / 2f - dp(3) * enabled);
                drawable.setBounds(x, y, x + size, y + size);
                drawable.setTint(color);
                drawable.draw(canvas);
                if (enabled > .001f) {
                    dotPaint.setColor(color);
                    dotPaint.setAlpha(Math.round(255f * enabled));
                    canvas.drawCircle(getWidth() / 2f, getHeight() / 2f + dp(14),
                            dp(2) * enabled, dotPaint);
                }
            }
        };
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        button.addView(icon, new LinearLayout.LayoutParams(-1, -1));
        TextView name = centered(context, label, 10, true, Theme.key_windowBackgroundWhiteBlackText);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(3);
        button.addView(name, lp);
        name.setVisibility(View.GONE);
        button.setOnClickListener(v -> onClick.run());
        return button;
    }

    private void refreshEffectTabs() {
        if (effectsPanel != null) effectsPanel.refreshTabs();
    }

    private void detachEffectsBackground(EffectsPanel panel) {
        if (effectsPanel != panel || panel.disposed || panel.sheet.isDismissed()
                || effectsBackgroundDetached || !(fragmentView instanceof FrameLayout)
                || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        listView.stopScroll();
        if (listView.getLayoutManager() != null) effectsListState = listView.getLayoutManager().onSaveInstanceState();
        effectsBackgroundDetached = true;
        root.removeView(listView);
        if (simpleActionBar != null) {
            effectsActionBarVisibility = simpleActionBar.getVisibility();
            simpleActionBar.setVisibility(View.INVISIBLE);
        }
    }

    private void restoreEffectsBackground() {
        if (!effectsBackgroundDetached) return;
        effectsBackgroundDetached = false;
        if (simpleActionBar != null) simpleActionBar.setVisibility(effectsActionBarVisibility);
        if (fragmentView instanceof FrameLayout && listView != null && listView.getParent() == null) {
            FrameLayout root = (FrameLayout) fragmentView;
            root.addView(listView, 0, LayoutHelper.createFrame(-1, -1));
            if (effectsListState != null && listView.getLayoutManager() != null) {
                listView.getLayoutManager().onRestoreInstanceState(effectsListState);
            }
            listView.requestLayout();
        }
        effectsListState = null;
        if (listView != null) {
            for (int i = 0; i < listView.getChildCount(); i++) {
                View row = listView.getChildAt(i);
                if (row instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) row;
                    group.invalidate();
                    for (int j = 0; j < group.getChildCount(); j++) group.getChildAt(j).invalidate();
                }
            }
        }
    }

    private RectF effectsPreviewBounds() {
        if (listView == null || !listView.isAttachedToWindow()) return null;
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(0);
        if (holder == null || !(holder.itemView instanceof LinearLayout)) return null;
        View card = ((LinearLayout) holder.itemView).getChildAt(1);
        if (card == null || card.getWidth() == 0 || card.getHeight() == 0) return null;
        int[] location = new int[2];
        card.getLocationOnScreen(location);
        return new RectF(location[0], location[1], location[0] + card.getWidth(), location[1] + card.getHeight());
    }

    private void showEffectsSheet() {
        if (getParentActivity() == null || effectsPanel != null) return;
        Context context = getParentActivity();
        EffectsPanel panel = new EffectsPanel(context);
        final RectF anchor = effectsPreviewBounds();
        BottomSheet sheet = new BottomSheet(context, false, getResourceProvider()) {
            @Override public void onBackPressed() {
                if (panel.resetMode && !isSimpleMenuShown()) { panel.setResetMode(false); return; }
                super.onBackPressed();
            }
            @Override protected void appendOpenAnimator(boolean opening, ArrayList<Animator> animators) {
                super.appendOpenAnimator(opening, animators);
                if (!opening) {
                    panel.setLivePreview(false);
                    restoreEffectsBackground();
                }
                RectF start = opening ? anchor : effectsPreviewBounds();
                if (start == null) start = anchor;
                if (start == null) return;
                beginOriGramPreviewMorph(start, opening);
                ValueAnimator morph = ValueAnimator.ofFloat(opening ? 0f : 1f, opening ? 1f : 0f);
                morph.addUpdateListener(animation -> {
                    RectF destination = opening ? anchor : effectsPreviewBounds();
                    if (destination == null) destination = anchor;
                    updateOriGramPreviewMorph(destination, (Float) animation.getAnimatedValue());
                });
                animators.add(morph);
            }
        };
        sheet.setCustomView(panel);
        sheet.fixNavigationBarKey(Theme.key_dialogBackground);
        sheet.setOriGramContentUnderNavigation(true);
        if (android.os.Build.VERSION.SDK_INT >= 30) sheet.setApplyBottomPadding(false);
        if (anchor != null) sheet.beginOriGramPreviewMorph(anchor, true);
        sheet.setOriGramDragHandle(true);
        sheet.setApplyTopPadding(false);
        sheet.setOriGramCompactHandlePadding(true);
        // Fade to the settings surface, not black, before unloading the old screen.
        sheet.setDimBehind(true);
        sheet.setDimBehindColor(getThemedColor(Theme.key_windowBackgroundGray));
        sheet.setDimBehindAlpha(255);
        sheet.setDelegate(new BottomSheet.BottomSheetDelegate() {
            @Override public void onOpenAnimationEnd() {
                if (effectsPanel != panel || panel.disposed || sheet.isDismissed()) return;
                panel.fadeIntoLivePreview();
            }
        });
        sheet.setOnHideListener(dialog -> {
            panel.setLivePreview(false);
            restoreEffectsBackground();
        });
        effectsPanel = panel;
        panel.sheet = sheet;
        panel.start();
        if (showDialog(sheet, dialog -> {
            restoreEffectsBackground();
            panel.dispose();
            if (effectsPanel == panel) effectsPanel = null;
        }) == null) {
            restoreEffectsBackground();
            panel.dispose();
            if (effectsPanel == panel) effectsPanel = null;
        }
    }

    private final class EffectsPanel extends LinearLayout implements Theme.Colorable {
        private final LinearLayout[] tabs = new LinearLayout[EFFECT_LABELS.length];
        private final boolean[] activeStates = new boolean[EFFECT_LABELS.length];
        private final float[] effectFill = new float[EFFECT_LABELS.length];
        private final float[] selectionFill = new float[EFFECT_LABELS.length];
        private final OriGramPreviewEditor.TabStrip tabStrip;
        private final GradientDrawable stripSurface = new GradientDrawable();
        private ValueAnimator tabColorAnimator;
        private float commonFill;
        private int previewTab = -1;
        private final ScrollView scroll;
        private final View commonButton, resetButton;
        private final MaskedWeatherTitle headerTitle;
        private boolean resetMode;
        private View resetTarget;
        private float resetDownX, resetDownY;
        private boolean resetMoved;
        private BottomSheet sheet;
        private OriGramWeatherPreview.ChatPreview chatPreview;
        private ValueAnimator weatherScreenFade;
        private int current = -1;
        private int pendingEffect = -1;
        private ValueAnimator bodyAnimator;
        private WeatherMorph bodyMorph;
        private int bodyGeneration;
        private Runnable rainRefresh;
        private boolean listening, disposed;
        private final Runnable floodListener = () -> {
            if (disposed) return;
            if (rainRefresh != null) rainRefresh.run();
            refreshTabs();
        };

        EffectsPanel(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(12), 0, dp(12), 0);
            FrameLayout header = new FrameLayout(context);
            TextView title = headerTitle = new MaskedWeatherTitle(context);
            title.setText(text("effects_title"));
            title.setTextSize(20);
            title.setGravity(Gravity.CENTER);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
            FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(-1, -1);
            titleParams.leftMargin = titleParams.rightMargin = dp(52);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            header.addView(title, titleParams);
            commonButton = new View(context) {
                private final android.graphics.drawable.Drawable drawable = context.getDrawable(R.drawable.msg_settings_old).mutate();
                @Override protected void drawableStateChanged() {
                    super.drawableStateChanged();
                    invalidate();
                }
                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    int accent = getThemedColor(Theme.key_featuredStickers_addButton);
                    int size = dp(24), left = (getWidth() - size) / 2, top = (getHeight() - size) / 2;
                    drawable.setBounds(left, top, left + size, top + size);
                    drawable.setTint(androidx.core.graphics.ColorUtils.blendARGB(
                            getThemedColor(Theme.key_windowBackgroundWhiteBlackText),
                            accent, Math.max(commonFill, isPressed() ? .35f : 0f)));
                    drawable.draw(canvas);
                }
            };
            commonButton.setContentDescription(text("effects_common"));
            commonButton.setClickable(true);
            commonButton.setFocusable(true);
            commonButton.setOnClickListener(v -> switchEffect((pendingEffect >= 0 ? pendingEffect : current) == COMMON ? selectedEffect : COMMON));
            FrameLayout.LayoutParams commonParams = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            header.addView(commonButton, commonParams);
            resetButton = new View(context) {
                private final android.graphics.drawable.Drawable drawable = context.getDrawable(R.drawable.msg_reset).mutate();
                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    int size = dp(24), left = (getWidth() - size) / 2, top = (getHeight() - size) / 2;
                    drawable.setBounds(left, top, left + size, top + size);
                    drawable.setTint(getThemedColor(resetMode ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundWhiteBlackText));
                    drawable.draw(canvas);
                }
            };
            resetButton.setContentDescription(text("effects_reset"));
            resetButton.setFocusable(true);
            resetButton.setClickable(true);
            updateResetBackground();
            resetButton.setOnClickListener(v -> { if (bodyMorph != null) return; if (resetMode) setResetMode(false); else showResetMenu(); });
            header.addView(resetButton, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.LEFT | Gravity.CENTER_VERTICAL));
            addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
            OriGramPreviewEditor.TabStrip strip = new OriGramPreviewEditor.TabStrip(context,
                    () -> getThemedColor(Theme.key_windowBackgroundGray));
            strip.setTabGestures(this::setPreviewTab, this::switchEffect);
            tabStrip = strip;
            strip.setOrientation(HORIZONTAL);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            stripSurface.setCornerRadius(dp(OriGramPreviewEditor.TAB_RADIUS));
            // Same theme-aware contrast fallback as the Chats editor.
            int tabSurface = getThemedColor(Theme.key_windowBackgroundWhite);
            if (tabSurface == getThemedColor(Theme.key_dialogBackground)) {
                tabSurface = getThemedColor(Theme.key_windowBackgroundGray);
            }
            stripSurface.setColor(tabSurface);
            strip.setBackground(stripSurface);
            strip.setClipToOutline(true);
            strip.setPadding(dp(3), dp(3), dp(3), dp(3));
            LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
            stripParams.bottomMargin = dp(4);
            addView(strip, stripParams);
            for (int i = 0; i < tabs.length; i++) {
                final int kind = i;
                tabs[i] = weatherButton(context, i, () -> {
                    if (pendingEffect >= 0 || bodyMorph != null) {
                        switchEffect(kind);
                    } else if (current == kind) {
                        if (resetMode) {
                            resetSetting(kind, primaryKey(kind));
                            rebuildCurrent();
                        } else {
                            togglePrimary(kind);
                            syncPrimaryButton();
                            refreshTabs();
                        }
                    } else switchEffect(kind);
                });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1f);
                if (i > 0) params.leftMargin = dp(2);
                strip.addView(tabs[i], params);
            }
            scroll = new OriGramSheetMotion.AnimatedScrollView(context) {
                @Override protected void onMeasure(int widthSpec, int heightSpec) {
                    int bottom = sheet == null ? 0 : sheet.getOriGramContentNavigationInset();
                    if (getPaddingBottom() != bottom) setPadding(0, 0, 0, bottom);
                    super.onMeasure(widthSpec, heightSpec);
                }
                @Override protected void dispatchDraw(Canvas canvas) {
                    if (bodyMorph == null) {
                        super.dispatchDraw(canvas);
                        return;
                    }
                    int save = canvas.save();
                    canvas.translate(getScrollX(), getScrollY());
                    canvas.clipRect(0, 0, getWidth(), getHeight());
                    bodyMorph.draw(canvas);
                    canvas.restoreToCount(save);
                }
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    if ((pendingEffect >= 0 || bodyMorph != null) && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                    if (!resetMode) return super.dispatchTouchEvent(event);
                    switch (event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            resetDownX = event.getRawX(); resetDownY = event.getRawY();
                            resetMoved = false;
                            resetTarget = findResetTarget(this, resetDownX, resetDownY);
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (Math.hypot(event.getRawX()-resetDownX, event.getRawY()-resetDownY)
                                    > ViewConfiguration.get(getContext()).getScaledTouchSlop()) resetMoved = true;
                            break;
                        case MotionEvent.ACTION_UP:
                            if (!resetMoved && resetTarget != null && resetTarget == findResetTarget(this,event.getRawX(),event.getRawY())) {
                                String key = (String) resetTarget.getTag();
                                resetTarget = null;
                                MotionEvent cancel = MotionEvent.obtain(event);
                                cancel.setAction(MotionEvent.ACTION_CANCEL);
                                super.onTouchEvent(cancel); cancel.recycle();
                                resetSetting(current,key);
                                rebuildCurrent();
                                return true;
                            }
                            resetTarget = null;
                            break;
                        case MotionEvent.ACTION_CANCEL:
                        case MotionEvent.ACTION_POINTER_DOWN:
                            resetTarget = null;
                            break;
                    }
                    super.onTouchEvent(event);
                    return true;
                }
            };
            scroll.setFillViewport(false);
            scroll.setClipToPadding(false);
            scroll.setVerticalScrollBarEnabled(false);
            addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            // Fill the preview-aware height supplied by BottomSheet, even on short tabs.
            if (MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) {
                heightSpec = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightSpec), MeasureSpec.EXACTLY);
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        private View findResetTarget(View view, float x, float y) {
            if (view.getVisibility() != View.VISIBLE || view.getWidth() == 0 || view.getHeight() == 0) return null;
            int[] xy = new int[2];
            view.getLocationOnScreen(xy);
            if (x < xy[0] || x >= xy[0]+view.getWidth() || y < xy[1] || y >= xy[1]+view.getHeight()) return null;
            if (view.getTag() instanceof String) return view;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup)view;
                for (int i=group.getChildCount()-1;i>=0;i--) {
                    View hit = findResetTarget(group.getChildAt(i), x, y);
                    if (hit != null) return hit;
                }
            }
            return null;
        }

        private void updateHeader() {
            int target = pendingEffect >= 0 ? pendingEffect : current;
            if (target < 0) return;
            headerTitle.show(resetMode ? text("effects_reset_hint") :
                    text(target == COMMON ? "effects_common" : EFFECT_LABELS[target]), resetMode ? 15 : 20, target);
            resetButton.invalidate();
        }

        private void updateResetBackground() {
            resetButton.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16),
                    android.graphics.Color.TRANSPARENT, getThemedColor(Theme.key_listSelector), 0xff000000));
        }

        private int tabSurfaceColor() {
            int surface = getThemedColor(Theme.key_windowBackgroundWhite);
            return surface == getThemedColor(Theme.key_dialogBackground)
                    ? getThemedColor(Theme.key_windowBackgroundGray) : surface;
        }

        @Override public void updateColors() {
            stripSurface.setColor(tabSurfaceColor());
            headerTitle.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
            updateResetBackground();
            resetButton.invalidate();
            applyTabColorFrame();
        }

        @Override public void addColorKeys(java.util.HashSet<Integer> keys) {
            keys.add(Theme.key_windowBackgroundWhite);
            keys.add(Theme.key_windowBackgroundGray);
            keys.add(Theme.key_dialogBackground);
            keys.add(Theme.key_dialogTextBlack);
            keys.add(Theme.key_windowBackgroundWhiteBlackText);
            keys.add(Theme.key_featuredStickers_addButton);
            keys.add(Theme.key_featuredStickers_buttonText);
            keys.add(Theme.key_listSelector);
        }

        private void setResetMode(boolean value) {
            resetMode = value;
            resetTarget = null;
            updateHeader();
        }

        private void showResetMenu() {
            if (sheet.isSimpleMenuShown()) return;
            SimpleActionBarMenuOverlay overlay = sheet.getSimpleMenuOverlay();
            SimpleButtonMenuHost host = new SimpleButtonMenuHost(overlay, sheet.getSimpleMenuGlass(), getResourceProvider()) {
                @Override public boolean isMenuCentered() { return false; }
                @Override public int getMenuAnchorTint() { return getThemedColor(Theme.key_dialogBackground); }
            };
            host.setButton(resetButton);
            ActionBarPopupWindow.ActionBarPopupWindowLayout popup =
                    new ActionBarPopupWindow.ActionBarPopupWindowLayout(getContext(), getResourceProvider());
            String[] options = {"effects_reset_tab", "effects_reset_all", "effects_reset_one"};
            for (int i=0;i<options.length;i++) {
                final int action = i;
                TextView row = centered(getContext(), text(options[i]), 15, true, Theme.key_windowBackgroundWhiteBlackText);
                row.setMinHeight(dp(48)); row.setMinWidth(dp(190)); row.setPadding(dp(14),dp(8),dp(14),dp(8));
                row.setBackground(Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL));
                row.setOnClickListener(v -> {
                    overlay.close(true);
                    if (action == 0) { setResetMode(false); resetTabSettings(current); rebuildCurrent(); }
                    else if (action == 1) { setResetMode(false); resetAllSettings(); rebuildCurrent(); }
                    else setResetMode(true);
                });
                popup.addView(row,new LinearLayout.LayoutParams(-1,-2));
            }
            overlay.open(host,popup);
        }

        private void rebuildCurrent() {
            if (disposed || current < 0) return;
            int kind=current;
            pendingEffect = -1;
            cancelBodyMorph();
            OriGramPreviewEditor.resetPage(scroll);
            effectScrollY[kind]=scroll.getScrollY();
            current=-1;
            switchEffect(kind);
        }

        void start() {
            if (disposed || listening) return;
            selectedEffect = OriGramSnowEngine.getLastWeatherEffect();
            switchEffect(OriGramSnowEngine.getLastWeatherTab());
            OriGramFloodEngine.addStateListener(floodListener);
            listening = true;
        }

        private void syncPrimaryButton() {
            if (current < 0 || current >= COMMON || scroll.getChildCount() == 0) return;
            View button = scroll.getChildAt(0).findViewWithTag(primaryKey(current));
            if (button instanceof OriGramToggleButton) {
                ((OriGramToggleButton) button).setChecked(effectEnabled(current));
            }
        }

        void refreshTabs() {
            if (disposed) return;
            syncPrimaryButton();
            boolean commonSelected = current == COMMON;
            commonButton.setSelected(commonSelected);
            boolean changed = false, activityChanged = false;
            for (int i = 0; i < tabs.length; i++) {
                LinearLayout tab = tabs[i];
                boolean selected = current == i;
                boolean active = effectEnabled(i);
                if (tab.isSelected() == selected && activeStates[i] == active) continue;
                changed = true;
                boolean animate = isAttachedToWindow() && activeStates[i] != active;
                activityChanged |= activeStates[i] != active;
                activeStates[i] = active;
                tab.setSelected(selected);
                if (animate) {
                    tab.animate().cancel();
                    tab.setScaleX(.92f); tab.setScaleY(.92f);
                    tab.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
                }
            }
            if (changed) animateTabColors(!isAttachedToWindow());
        }

        private void applyTabColorFrame() {
            commonButton.invalidate();
            tabStrip.invalidate();
            int normalText = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
            int accent = getThemedColor(Theme.key_featuredStickers_addButton);
            for (int i = 0; i < tabs.length; i++) {
                ((TextView) tabs[i].getChildAt(1)).setTextColor(
                        androidx.core.graphics.ColorUtils.blendARGB(normalText, accent, selectionFill[i]));
                tabs[i].getChildAt(0).setTag(effectFill[i]);
                tabs[i].getChildAt(0).invalidate();
            }
        }

        private void setPreviewTab(int index) {
            int next = index == (pendingEffect >= 0 ? pendingEffect : current) ? -1 : index;
            if (previewTab == next) return;
            previewTab = next;
            animateTabColors(false);
        }

        private void animateTabColors(boolean immediate) {
            if (tabColorAnimator != null) {
                tabColorAnimator.cancel();
                tabColorAnimator = null;
            }
            float[] effectFrom = effectFill.clone();
            float[] effectTo = new float[effectFill.length];
            for (int i = 0; i < effectTo.length; i++) effectTo[i] = activeStates[i] ? 1f : 0f;
            final float commonFrom = commonFill;
            // During a tab drag only the capsule follows the finger. Keep the
            // committed tab's accent until the new selection is released.
            int target = pendingEffect >= 0 ? pendingEffect : current;
            int capsuleTarget = previewTab >= 0 ? previewTab : target;
            tabStrip.select(capsuleTarget == COMMON ? -1 : capsuleTarget, !immediate);
            final float commonTo = target == COMMON ? 1f : 0f;
            final float[] selectionFrom = selectionFill.clone();
            final float[] selectionTo = new float[selectionFill.length];
            if (target >= 0 && target < selectionTo.length) selectionTo[target] = 1f;
            if (immediate) {
                System.arraycopy(effectTo, 0, effectFill, 0, effectFill.length);
                System.arraycopy(selectionTo, 0, selectionFill, 0, selectionFill.length);
                commonFill = commonTo;
                applyTabColorFrame();
                return;
            }
            tabColorAnimator = OriGramPreviewEditor.selectionAnimator(null, animation -> {
                float t = (Float) animation.getAnimatedValue();
                for (int i = 0; i < effectFill.length; i++) {
                    effectFill[i] = effectFrom[i] + (effectTo[i] - effectFrom[i]) * t;
                    selectionFill[i] = selectionFrom[i] + (selectionTo[i] - selectionFrom[i]) * t;
                }
                commonFill = commonFrom + (commonTo - commonFrom) * t;
                applyTabColorFrame();
            });
            tabColorAnimator.start();
        }

        void switchEffect(int kind) {
            if (disposed || kind < 0 || kind > COMMON) return;
            previewTab = -1;
            if (bodyMorph != null) {
                pendingEffect = kind == current ? -1 : kind;
                updateHeader();
                animateTabColors(false);
                return;
            }
            if (kind == current) {
                pendingEffect = -1;
                updateHeader();
                animateTabColors(false);
                return;
            }
            if (current < 0 || scroll.getChildCount() == 0 || !isAttachedToWindow()) {
                pendingEffect = -1;
                replaceEffect(kind);
                return;
            }
            startBodyMorph(kind);
        }

        // Capture visible control artwork individually, not a full-page screenshot.
        private ArrayList<WeatherTile> captureTiles() {
            if (scroll.getChildCount() == 0 || scroll.getWidth() == 0 || scroll.getHeight() == 0) return null;
            ArrayList<WeatherTile> tiles = new ArrayList<>();
            View root = scroll.getChildAt(0);
            try {
                collectTiles(root, root.getLeft() - scroll.getScrollX(),
                        root.getTop() - scroll.getScrollY(), tiles);
            } catch (OutOfMemoryError | RuntimeException ignored) {
                return null;
            }
            tiles.sort((a, b) -> {
                int row = Float.compare(a.bounds.top, b.bounds.top);
                return row != 0 ? row : Float.compare(a.bounds.left, b.bounds.left);
            });
            return tiles;
        }

        private void collectTiles(View view, int x, int y, ArrayList<WeatherTile> result) {
            int w = view.getWidth(), h = view.getHeight();
            if (view.getVisibility() != View.VISIBLE || w <= 0 || h <= 0
                    || x >= scroll.getWidth() || x + w <= 0
                    || y >= scroll.getHeight() || y + h <= 0) return;
            boolean capsule = view instanceof OriGramToggleButton
                    || view instanceof OriGramCapsuleSlider || view instanceof OriGramDropdown;
            // Flatten layout rows and columns, but keep compound sliders intact.
            if (!capsule && view instanceof ViewGroup && !(view.getTag() instanceof String)) {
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
            if (Color.alpha(surface) != 255) surface = tabSurfaceColor();
            result.add(new WeatherTile(image, new RectF(x, y, x + w, y + h),
                    capsule, surface, view.getAlpha()));
        }

        private void startBodyMorph(int kind) {
            ArrayList<WeatherTile> from = captureTiles();
            int generation = ++bodyGeneration;
            pendingEffect = -1;
            if (from != null && !from.isEmpty()) bodyMorph = new WeatherMorph(from);
            replaceEffect(kind);
            if (bodyMorph == null) return;
            WeatherMorph morph = bodyMorph;
            scroll.invalidate();
            androidx.core.view.OneShotPreDrawListener.add(scroll, () -> {
                if (disposed || generation != bodyGeneration || bodyMorph != morph) return;
                ArrayList<WeatherTile> to = captureTiles();
                if (to == null) {
                    finishBodyMorph(morph);
                    return;
                }
                morph.setTarget(to);
                ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
                bodyAnimator = animator;
                animator.setDuration(300L);
                animator.setInterpolator(new android.view.animation.LinearInterpolator());
                animator.addUpdateListener(a -> {
                    morph.progress = (Float) a.getAnimatedValue();
                    scroll.invalidate();
                });
                animator.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animation) {
                        if (bodyAnimator != animator) return;
                        bodyAnimator = null;
                        finishBodyMorph(morph);
                    }
                });
                animator.start();
            });
        }

        private void finishBodyMorph(WeatherMorph morph) {
            if (bodyMorph != morph) return;
            bodyMorph = null;
            scroll.invalidate();
            int next = pendingEffect;
            pendingEffect = -1;
            if (!disposed && next >= 0 && next != current && isAttachedToWindow()) {
                startBodyMorph(next);
            } else if (!disposed) {
                updateHeader();
                animateTabColors(false);
            }
        }

        private void cancelBodyMorph() {
            bodyGeneration++;
            ValueAnimator previous = bodyAnimator;
            bodyAnimator = null;
            bodyMorph = null;
            if (previous != null) previous.cancel();
            scroll.invalidate();
        }

        private final class WeatherTile {
            final Bitmap image;
            final RectF bounds;
            final boolean capsule;
            final int surface;
            final float alpha;

            WeatherTile(Bitmap image, RectF bounds, boolean capsule, int surface, float alpha) {
                this.image = image;
                this.bounds = bounds;
                this.capsule = capsule;
                this.surface = surface;
                this.alpha = alpha;
            }
        }

        private final class WeatherMorph {
            final ArrayList<WeatherTile> from;
            ArrayList<WeatherTile> to;
            final ArrayList<WeatherTile[]> pairs = new ArrayList<>();
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            final PorterDuffXfermode additive = new PorterDuffXfermode(PorterDuff.Mode.ADD);
            final RectF rect = new RectF();
            final Path clip = new Path();
            float progress;

            WeatherMorph(ArrayList<WeatherTile> from) { this.from = from; }

            void setTarget(ArrayList<WeatherTile> target) {
                to = target;
                boolean[] used = new boolean[to.size()];
                // Match nearby visual positions. Section labels never morph into buttons.
                for (WeatherTile old : from) {
                    int best = -1;
                    float score = Float.MAX_VALUE;
                    for (int i = 0; i < to.size(); i++) {
                        WeatherTile next = to.get(i);
                        if (used[i] || old.capsule != next.capsule) continue;
                        float dy = Math.abs(old.bounds.centerY() - next.bounds.centerY());
                        float dx = Math.abs(old.bounds.centerX() - next.bounds.centerX());
                        float cost = dy + dx * .55f + Math.abs(old.bounds.width() - next.bounds.width()) * .10f;
                        if (dy <= dp(100) && cost < score) { best = i; score = cost; }
                    }
                    WeatherTile next = best < 0 ? null : to.get(best);
                    if (best >= 0) used[best] = true;
                    pairs.add(new WeatherTile[]{old, next});
                }
                for (int i = 0; i < to.size(); i++) {
                    if (!used[i]) pairs.add(new WeatherTile[]{null, to.get(i)});
                }
            }

            private float ease(float t) {
                t = Math.max(0f, Math.min(1f, t));
                return t * t * (3f - 2f * t);
            }

            private float mix(float a, float b, float t) { return a + (b - a) * t; }

            private void image(Canvas canvas, WeatherTile tile, RectF bounds, float opacity) {
                paint.setAlpha(Math.round(255f * tile.alpha * opacity));
                // Keep text/icons at natural size while the capsule changes shape.
                canvas.drawBitmap(tile.image, bounds.centerX() - tile.image.getWidth() / 2f,
                        bounds.centerY() - tile.image.getHeight() / 2f, paint);
            }

            void draw(Canvas canvas) {
                if (to == null || progress <= 0f || progress >= 1f) {
                    for (WeatherTile tile : progress >= 1f && to != null ? to : from) {
                        image(canvas, tile, tile.bounds, 1f);
                    }
                    return;
                }
                float t = ease(progress);
                for (WeatherTile[] pair : pairs) if (pair[1] == null) drawPair(canvas, pair[0], null, t);
                for (WeatherTile[] pair : pairs) if (pair[0] != null && pair[1] != null) drawPair(canvas, pair[0], pair[1], t);
                for (WeatherTile[] pair : pairs) if (pair[0] == null) drawPair(canvas, null, pair[1], t);
            }

            private void drawPair(Canvas canvas, WeatherTile old, WeatherTile next, float t) {
                WeatherTile tile = old != null ? old : next;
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

        private void replaceEffect(int kind) {
            boolean first = current < 0;
            previewTab = -1;
            if (current >= 0) effectScrollY[current] = scroll.getScrollY();
            current = kind;
            OriGramSnowEngine.rememberWeatherTab(kind);
            if (kind != COMMON) selectedEffect = kind;
            rainRefresh = null;
            scroll.scrollTo(0, 0);
            scroll.removeAllViews();
            LinearLayout content = new LinearLayout(getContext());
            content.setOrientation(VERTICAL);
            content.setPadding(0, 0, 0, dp(16));
            // The fixed tab strip stays visible while the original settings scroll.
            switch (kind) {
                case 0: buildWeatherPanel(getContext(), content, false); break;
                case 1: rainRefresh = buildWeatherPanel(getContext(), content, true); break;
                case 2: buildStormPanel(getContext(), content); break;
                case 3: buildFrostPanel(getContext(), content); break;
                case 4: buildLeafPanel(getContext(), content); break;
                case 5: buildFogPanel(getContext(), content); break;
                case COMMON: buildCommonPanel(getContext(), content); break;
            }
            applyWeatherControlSpacing(content);
            applyWeatherControlIcons(content);
            if (chatPreview == null) {
                chatPreview = new OriGramWeatherPreview.ChatPreview(getContext(), parentLayout, getResourceProvider(),
                        selectedEffect, text("effects_preview"), text("effects_preview_hint"), text("effects_preview_lightning"));
                sheet.setOriGramWeatherPreview(chatPreview);
            } else if (kind != COMMON) {
                chatPreview.setEffect(kind);
            }
            scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
            refreshTabs();
            updateHeader();
            animateTabColors(first);
            OriGramPreviewEditor.resetPage(scroll);
            final int savedY = effectScrollY[kind];
            if (savedY > 0) {
                scroll.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        ViewTreeObserver observer = scroll.getViewTreeObserver();
                        if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
                        if (disposed || current != kind || scroll.getChildAt(0) != content) return;
                        scroll.scrollTo(0, savedY);
                        int appliedY = scroll.getScrollY();
                        // A shorter tab can still be resizing; restore after its height settles
                        // only if the user has not scrolled elsewhere in the meantime.
                        if (appliedY != savedY) scroll.postDelayed(() -> {
                            if (!disposed && current == kind && scroll.getChildAt(0) == content
                                    && scroll.getScrollY() == appliedY) scroll.scrollTo(0, savedY);
                        }, OriGramSheetMotion.HEIGHT_DURATION + 32L);
                    }
                });
            }
        }

        void fadeIntoLivePreview() {
            if (weatherScreenFade != null) return;
            if (sheet != null) OriGramSnowEngine.setEditorDecorationPanel(sheet.getContainerView());
            final ValueAnimator fade = ValueAnimator.ofFloat(1f, 0f);
            weatherScreenFade = fade;
            fade.setDuration(300L);
            fade.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            fade.addUpdateListener(animation -> OriGramSnowEngine.setEditorScreenAlpha((float) animation.getAnimatedValue()));
            fade.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (weatherScreenFade != fade) return;
                    weatherScreenFade = null;
                    if (!disposed && effectsPanel == EffectsPanel.this && !sheet.isDismissed()) {
                        setLivePreview(true);
                        detachEffectsBackground(EffectsPanel.this);
                    }
                    OriGramSnowEngine.setEditorScreenAlpha(1f);
                }
            });
            fade.start();
        }

        void setLivePreview(boolean enabled) {
            if (!enabled && weatherScreenFade != null) {
                ValueAnimator fade = weatherScreenFade;
                weatherScreenFade = null;
                fade.cancel();
                OriGramSnowEngine.setEditorScreenAlpha(1f);
            }
            if (chatPreview != null) chatPreview.setLive(enabled,
                    enabled && sheet != null ? sheet.getContainerView() : null);
            if (!enabled) OriGramSnowEngine.setEditorDecorationPanel(null);
        }

        void dispose() {
            if (disposed) return;
            setLivePreview(false);
            if (sheet != null) sheet.setOriGramWeatherPreview(null);
            disposed = true;
            pendingEffect = -1;
            cancelBodyMorph();
            OriGramPreviewEditor.resetPage(scroll);
            headerTitle.cancelMotion();
            if (tabColorAnimator != null) { tabColorAnimator.cancel(); tabColorAnimator = null; }
            if (current >= 0) effectScrollY[current] = scroll.getScrollY();
            if (listening) OriGramFloodEngine.removeStateListener(floodListener);
            listening = false;
            rainRefresh = null;
        }
    }

    /** A stationary, feathered viewport; the two title runs slide through it at full opacity. */
    private static final class MaskedWeatherTitle extends TextView {
        private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator motion;
        private Bitmap outgoing;
        private float progress, oldWidth, newWidth, maskWidth;
        private int lastTab = -1, direction = 1, targetSize;
        private CharSequence target;

        MaskedWeatherTitle(Context context) {
            super(context);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        private float textWidth() {
            if (getLayout() != null && getLayout().getLineCount() > 0) {
                return Math.min(getWidth(), getLayout().getLineWidth(0));
            }
            return Math.min(getWidth(), getPaint().measureText(getText().toString()));
        }

        void show(CharSequence next, int nextSize, int tab) {
            if (TextUtils.equals(target, next) && targetSize == nextSize) {
                lastTab = tab;
                return;
            }
            int nextDirection = lastTab >= 0 && tab < lastTab ? -1 : 1;
            boolean first = target == null || !isAttachedToWindow() || getWidth() <= 0 || getHeight() <= 0;
            lastTab = tab;
            target = next;
            targetSize = nextSize;
            if (first) {
                cancelMotion();
                setText(next);
                setTextSize(nextSize);
                return;
            }

            // If another tab is selected mid-slide, capture the actually visible title,
            // not a fully opaque copy of the previous destination.
            Bitmap previous = null;
            float previousWidth = outgoing == null ? textWidth() : maskWidth;
            try {
                previous = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
                draw(new Canvas(previous));
            } catch (OutOfMemoryError | RuntimeException ignored) {
                previous = null;
            }
            cancelMotion();
            setText(next);
            setTextSize(nextSize);
            if (previous == null) return;

            outgoing = previous;
            oldWidth = Math.max(1f, previousWidth);
            newWidth = Math.min(getWidth(), getPaint().measureText(next.toString()));
            maskWidth = Math.min(getWidth(), Math.max(oldWidth, newWidth) + dp(20));
            direction = nextDirection;
            progress = 0f;
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            motion = animator;
            animator.setDuration(240L);
            animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator.addUpdateListener(a -> {
                progress = (Float) a.getAnimatedValue();
                invalidate();
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (motion != animator) return;
                    motion = null;
                    outgoing = null;
                    invalidate();
                }
            });
            animator.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (outgoing == null || getWidth() <= 0 || getHeight() <= 0) {
                super.onDraw(canvas);
                return;
            }
            float width = Math.min(getWidth(), maskWidth);
            if (width <= 0f) {
                super.onDraw(canvas);
                return;
            }
            float left = (getWidth() - width) / 2f, right = left + width;
            float feather = Math.min(dp(10), width * .25f);
            float oldTravel = (width + oldWidth) / 2f;
            float newTravel = (width + newWidth) / 2f;
            int layer = canvas.saveLayer(left, 0, right, getHeight(), null);
            canvas.clipRect(left, 0, right, getHeight());
            canvas.drawBitmap(outgoing, (getWidth() - outgoing.getWidth()) / 2f
                    - direction * oldTravel * progress, 0, imagePaint);
            int save = canvas.save();
            canvas.translate(direction * newTravel * (1f - progress), 0);
            super.onDraw(canvas);
            canvas.restoreToCount(save);
            // Mask only the edges, never animate the alpha of the whole title.
            maskPaint.setShader(new LinearGradient(left, 0, right, 0,
                    new int[]{Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT},
                    new float[]{0f, feather / width, 1f - feather / width, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(left, 0, right, getHeight(), maskPaint);
            canvas.restoreToCount(layer);
        }

        void cancelMotion() {
            ValueAnimator previous = motion;
            motion = null;
            outgoing = null;
            if (previous != null) previous.cancel();
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            cancelMotion();
            super.onDetachedFromWindow();
        }
    }

    private static final Object WEATHER_SECTION = new Object();

    // A single spacing rule for every weather control, regardless of type or order.
    private void applyWeatherControlSpacing(LinearLayout panel) {
        boolean horizontal = panel.getOrientation() == LinearLayout.HORIZONTAL;
        boolean previousSection = false;
        for (int index = 0; index < panel.getChildCount(); index++) {
            View child = panel.getChildAt(index);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
            boolean section = child.getTag() == WEATHER_SECTION;
            lp.topMargin = horizontal ? 0 : dp(index == 0 ? (section ? 2 : 0) : section ? 14 : previousSection ? 7 : 6);
            lp.bottomMargin = 0;
            lp.leftMargin = horizontal && index > 0 ? dp(6) : 0;
            lp.rightMargin = 0;
            child.setLayoutParams(lp);
            // Only recurse into the plain layout used for paired controls, not widget internals.
            if (child.getClass() == LinearLayout.class) applyWeatherControlSpacing((LinearLayout) child);
            previousSection = section;
        }
    }

    private void section(Context context, LinearLayout panel, String key) {
        TextView heading = centered(context, text(key), 13, false, Theme.key_windowBackgroundWhiteGrayText4);
        heading.setTag(WEATHER_SECTION);
        heading.setTextColor(androidx.core.graphics.ColorUtils.blendARGB(
                getThemedColor(Theme.key_windowBackgroundWhiteGrayText4),
                getThemedColor(Theme.key_windowBackgroundWhiteBlackText), .30f));
        heading.setPadding(dp(6), 0, dp(6), 0);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
    }

    private static int weatherControlIcon(String key) {
        if (key.contains("_target_")) return R.drawable.origram_weather_lucide_shapes;
        if (key.startsWith("weather_haptic_")) return R.drawable.origram_weather_lucide_vibrate;
        if (key.startsWith("weather_audio_")) return R.drawable.origram_weather_lucide_volume_2;
        switch (key) {
            case "snow_fall": return R.drawable.origram_weather_lucide_snowflake;
            case "flood_rain_enabled": return R.drawable.origram_weather_lucide_cloud_rain;
            case "weather_storm": return R.drawable.origram_weather_lucide_cloud_lightning;
            case "weather_frost": return R.drawable.origram_weather_lucide_thermometer_snowflake;
            case "weather_leaves": return R.drawable.origram_weather_lucide_leaf;
            case "weather_fog": return R.drawable.origram_weather_lucide_cloud_fog;
            case "snow_caps": case "flood_accumulate": case "leaf_accumulate": return R.drawable.origram_weather_lucide_layers;
            case "snow_posts": case "snow_messages": case "snow_fall_over_messages": return R.drawable.origram_weather_lucide_message_square;
            case "weather_over_media": return R.drawable.origram_weather_lucide_image;
            case "snow_regrow_caps": case "fog_restore": return R.drawable.origram_weather_lucide_refresh_cw;
            case "snow_avatar_decoration": case "snow_particle_type": case "leaf_types": return R.drawable.origram_weather_lucide_shapes;
            case "storm_scorch_style": case "leaf_palette": case "fog_style": return R.drawable.origram_weather_lucide_palette;
            case "snow_cap_growth": case "snow_intensity": case "snow_fall_speed": case "flood_intensity":
            case "leaf_density": case "fog_density": case "fog_speed": case "snow_frame_rate": return R.drawable.origram_weather_lucide_gauge;
            case "leaf_motion": case "flood_shake_action": case "flood_flip_action": return R.drawable.origram_weather_lucide_smartphone;
            case "storm_scorch_size": case "snow_gesture_strength": case "leaf_size": return R.drawable.origram_weather_lucide_move;
            case "storm_scorch_duration": case "frost_duration": case "fog_shake_time": case "storm_frequency": return R.drawable.origram_weather_lucide_timer;
            case "flood_water_level": case "flood_max_level": case "flood_refraction": return R.drawable.origram_weather_lucide_droplets;
            case "frost_break_mode": case "weather_wipe_area": case "frost_break_area": return R.drawable.origram_weather_lucide_eraser;
            case "storm_burn_ui": return R.drawable.origram_weather_lucide_flame;
            case "storm_brightness": case "leaf_opacity": return R.drawable.origram_weather_lucide_sun;
            case "frost_maximum": return R.drawable.origram_weather_lucide_thermometer_snowflake;
            case "flood_rubber_duck": return R.drawable.origram_weather_lucide_shapes;
            case "garland_enabled": return R.drawable.origram_weather_lucide_sun;
            case "garland_palette": case "pine_palette": return R.drawable.origram_weather_lucide_palette;
            case "pine_enabled": return R.drawable.origram_weather_lucide_leaf;
            case "snow_targets": case "pine_placement": case "garland_placement": return R.drawable.origram_weather_lucide_shapes;
            case "garland_density": case "pine_density": return R.drawable.origram_weather_lucide_gauge;
            case "pine_wrap": case "garland_wrap": return R.drawable.origram_weather_lucide_shapes;
            default: return 0;
        }
    }

    private void applyWeatherControlIcons(View view) {
        // Only weather controls opt in; the tab strip and other app settings retain their style.
        if (view instanceof OriGramToggleButton) ((OriGramToggleButton) view).setMutedAccent(true);
        if (view instanceof OriGramDropdown) ((OriGramDropdown) view).setMutedAccent(true);
        if (view.getTag() instanceof String) {
            int icon = weatherControlIcon((String) view.getTag());
            if (icon != 0) {
                if (view instanceof OriGramToggleButton) {
                    ((OriGramToggleButton) view).setWeatherIcons(icon);
                } else if (view instanceof OriGramCapsuleSlider) {
                    ((OriGramCapsuleSlider) view).setLabelIcon(icon);
                } else if (view instanceof OriGramDropdown) {
                    OriGramDropdown dropdown = (OriGramDropdown) view;
                    dropdown.setLabelIcon(icon);
                    String key = (String) view.getTag();
                    if ("flood_shake_action".equals(key) || "flood_flip_action".equals(key)) {
                        dropdown.setAccentForActiveAction(true);
                    } else if ("storm_frequency".equals(key)) {
                        dropdown.setChoiceAccents(.08f, .35f, .68f, 1f);
                    }
                }
                return;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) applyWeatherControlIcons(group.getChildAt(i));
        }
    }

    private LinearLayout pair(Context context, LinearLayout panel) {
        LinearLayout row = new LinearLayout(context);
        android.content.res.Configuration config = context.getResources().getConfiguration();
        // Keep controls legible on narrow screens and at large system font sizes.
        boolean compact = config.screenWidthDp >= 340 && config.fontScale <= 1.2f;
        row.setOrientation(compact ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setBaselineAligned(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(row, params);
        return row;
    }

    private void placeToggle(LinearLayout panel, OriGramToggleButton button) {
        boolean horizontal = panel.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams lp = horizontal
                ? new LinearLayout.LayoutParams(0, -1, 1f)
                : new LinearLayout.LayoutParams(-1, -2);
        // Long localized labels wrap naturally rather than being clipped in the grid.
        button.setMaxLines(Integer.MAX_VALUE);
        panel.addView(button, lp);
    }

    private void addTiltToggle(Context context, LinearLayout panel, boolean rain) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text("leaf_motion"));
        button.setTag("leaf_motion");
        button.setChecked(rain ? OriGramFloodEngine.getTiltEnabled() : OriGramSnowEngine.getTiltEnabled());
        button.setOnClickListener(v -> {
            boolean checked = !(rain ? OriGramFloodEngine.getTiltEnabled() : OriGramSnowEngine.getTiltEnabled());
            if (rain) OriGramFloodEngine.setTiltEnabled(checked);
            else OriGramSnowEngine.setTiltEnabled(checked);
            button.setChecked(checked);
        });
        placeToggle(panel, button);
    }

    private void addMessageLayerToggle(Context context, LinearLayout panel, int effect) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text("snow_fall_over_messages"));
        button.setTag("snow_fall_over_messages");
        button.setChecked(OriGramSnowEngine.overMessages(effect));
        button.setOnClickListener(v -> {
            boolean checked = !OriGramSnowEngine.overMessages(effect);
            OriGramSnowEngine.setOverMessages(effect, checked);
            button.setChecked(checked);
        });
        placeToggle(panel, button);
    }

    private void addMediaLayerToggle(Context context, LinearLayout panel, int effect) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text("weather_over_media"));
        button.setTag("weather_over_media");
        button.setChecked(OriGramSnowEngine.overMedia(effect));
        button.setOnClickListener(v -> {
            boolean checked = !OriGramSnowEngine.overMedia(effect);
            OriGramSnowEngine.setOverMedia(effect, checked);
            button.setChecked(checked);
        });
        placeToggle(panel, button);
    }

    private void addWeatherLayerToggles(Context context, LinearLayout panel, int effect) {
        LinearLayout layers = pair(context, panel);
        addMessageLayerToggle(context, layers, effect);
        addMediaLayerToggle(context, layers, effect);
    }

    private void addWeatherAudioToggle(Context context, LinearLayout panel, String key) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(key));
        button.setTag(key);
        button.setChecked(OriGramWeatherAudio.getOption(key));
        button.setOnClickListener(v -> {
            boolean checked = !OriGramWeatherAudio.getOption(key);
            OriGramWeatherAudio.setOption(key, checked);
            // The first enabled sound lifts only the initial default mute.
            // Manual master mute, haptics, acoustic processing and reset paths stay independent.
            if (checked && key.startsWith("weather_audio_") && !"weather_audio_underwater".equals(key)) {
                OriGramWeatherAudio.enableInitiallyMutedSound();
                if (effectsPanel != null && effectsPanel.chatPreview != null) {
                    effectsPanel.chatPreview.refreshSoundButton();
                }
            }
            button.setChecked(checked);
        });
        placeToggle(panel, button);
    }

    private void addWeatherVolume(Context context, LinearLayout panel) {
        OriGramCapsuleSlider volume = new OriGramCapsuleSlider(context, getResourceProvider(), text("weather_audio_volume"),
                v -> (v * 5) + "%", v -> OriGramWeatherAudio.setVolume(v * 5), true, true);
        volume.setTag("weather_audio_volume");
        volume.setState(0, 40, OriGramWeatherAudio.getVolume() / 5);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(volume, lp);
    }

    private OriGramDropdown addSelector(Context context, LinearLayout panel, String label, String[] choices,
                                         java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        OriGramDropdown selector = new OriGramDropdown(context, getResourceProvider(), text(label), choices,
                i -> get.getAsInt() == i, set, false, effectsPanel.sheet);
        selector.setTag(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(selector, lp);
        return selector;
    }

    private void buildCommonPanel(Context context, LinearLayout panel) {
        section(context, panel, "performance");
        final int[] frameModes = OriGramSnowEngine.getAvailableFrameRateModes(context);
        String[] frameLabels = new String[frameModes.length];
        float[] frameAccents = new float[frameModes.length];
        for (int i = 0; i < frameModes.length; i++) {
            int mode = frameModes[i];
            frameLabels[i] = mode == 2 ? text("snow_display_rate")
                    : (mode == 0 ? 30 : mode == 1 ? 60 : mode) + " FPS";
            frameAccents[i] = .08f + .92f * i / Math.max(1, frameModes.length - 1);
        }
        OriGramDropdown frameRate = addSelector(context, panel, "snow_frame_rate", frameLabels, () -> {
            int selected = OriGramSnowEngine.getFrameRateMode();
            for (int i = 0; i < frameModes.length; i++) if (frameModes[i] == selected) return i;
            return frameModes.length - 1;
        }, i -> OriGramSnowEngine.setFrameRateMode(frameModes[i]));
        frameRate.setChoiceAccents(frameAccents);
        section(context, panel, "sounds");
        addWeatherVolume(context, panel);
        addWeatherAudioToggle(context, panel, "weather_audio_underwater");
        LinearLayout columns = pair(context, panel);
        boolean twoColumns = columns.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout lightsColumn = new LinearLayout(context);
        LinearLayout pineColumn = new LinearLayout(context);
        for (LinearLayout column : new LinearLayout[]{lightsColumn, pineColumn}) {
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER_HORIZONTAL);
            columns.addView(column, twoColumns ? new LinearLayout.LayoutParams(0, -2, 1f)
                    : new LinearLayout.LayoutParams(-1, -2));
        }
        section(context, lightsColumn, "garland_enabled");
        OriGramToggleButton garland = new OriGramToggleButton(context, getResourceProvider(), text("garland_enabled"));
        garland.setTag("garland_enabled");
        garland.setChecked(OriGramSnowEngine.garlandEnabled());
        placeToggle(lightsColumn, garland);
        garland.setOnClickListener(v -> {
            OriGramSnowEngine.setGarlandEnabled(!OriGramSnowEngine.garlandEnabled());
            garland.setChecked(OriGramSnowEngine.garlandEnabled());
        });
        section(context, pineColumn, "pine_enabled");
        OriGramToggleButton pine = new OriGramToggleButton(context, getResourceProvider(), text("pine_enabled"));
        pine.setTag("pine_enabled");
        pine.setChecked(OriGramSnowEngine.pineEnabled());
        placeToggle(pineColumn, pine);
        pine.setOnClickListener(v -> {
            OriGramSnowEngine.setPineEnabled(!OriGramSnowEngine.pineEnabled());
            pine.setChecked(OriGramSnowEngine.pineEnabled());
        });
        OriGramDropdown garlandTargets = addDecorTargets(context, lightsColumn, "garland_placement", OriGramSnowEngine::getGarlandPlacement, OriGramSnowEngine::setGarlandPlacement);
        OriGramDropdown pineTargets = addDecorTargets(context, pineColumn, "pine_placement", OriGramSnowEngine::getPinePlacement, OriGramSnowEngine::setPinePlacement);
        OriGramDropdown garlandWrap = addSelector(context, lightsColumn, "garland_wrap",
                new String[]{text("decor_top"), text("decor_around")}, OriGramSnowEngine::getGarlandWrap, OriGramSnowEngine::setGarlandWrap);
        OriGramDropdown pineWrap = addSelector(context, pineColumn, "pine_wrap",
                new String[]{text("decor_top"), text("decor_around")}, OriGramSnowEngine::getPineWrap, OriGramSnowEngine::setPineWrap);
        OriGramDropdown palette = addSelector(context, lightsColumn, "garland_palette", new String[]{
                text("garland_warm"), text("garland_accent"), text("garland_multicolor"),
                text("garland_cold"), text("garland_pastel"), text("garland_christmas")},
                OriGramSnowEngine::getGarlandPalette, OriGramSnowEngine::setGarlandPalette);
        OriGramDropdown pinePalette = addSelector(context, pineColumn, "pine_palette", new String[]{
                text("pine_natural"), text("pine_blue"), text("pine_snowy"),
                text("pine_gold"), text("pine_pink"), text("pine_purple")},
                OriGramSnowEngine::getPinePalette, OriGramSnowEngine::setPinePalette);
        OriGramCapsuleSlider lightsDensity = addDecorDensity(context, lightsColumn, "garland_density",
                OriGramSnowEngine::getGarlandDensity, OriGramSnowEngine::setGarlandDensity, 5, 40);
        OriGramCapsuleSlider density = addDecorDensity(context, pineColumn, "pine_density",
                OriGramSnowEngine::getPineDensity, OriGramSnowEngine::setPineDensity, 20, 34);
        if (twoColumns) {
            lightsDensity.setCompact(true);
            garlandWrap.setCompact(true);
            pineWrap.setCompact(true);
            palette.setCompact(true);
            pinePalette.setCompact(true);
            garlandTargets.setCompact(true);
            pineTargets.setCompact(true);
            density.setCompact(true);
        }
    }

    private static final String[] DECOR_TARGET_LABELS = {"decor_avatars", "pine_round", "pine_capsules", "decor_content"};
    private static final int[] DECOR_TARGET_BITS = {OriGramSnowEngine.DECOR_AVATARS, OriGramSnowEngine.DECOR_ROUND, OriGramSnowEngine.DECOR_CAPSULES, OriGramSnowEngine.DECOR_CONTENT};

    private OriGramDropdown addDecorTargets(Context context, LinearLayout column, String key,
                                  java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        String[] choices = new String["snow_targets".equals(key) ? 3 : DECOR_TARGET_LABELS.length];
        for (int i = 0; i < choices.length; i++) choices[i] = text(DECOR_TARGET_LABELS[i]);
        OriGramDropdown dropdown = new OriGramDropdown(context, getResourceProvider(), text("pine_placement"), choices,
                i -> (get.getAsInt() & DECOR_TARGET_BITS[i]) != 0,
                i -> set.accept(get.getAsInt() ^ DECOR_TARGET_BITS[i]), true, effectsPanel.sheet);
        dropdown.setTag(key);
        dropdown.setMutedAccent(true);
        dropdown.setAccentBySelectedFraction(true);
        dropdown.setMultipleSummary(count -> {
            if (count == 0) return text("decor_nowhere");
            if (count == choices.length) return text("pine_everywhere");
            StringBuilder selected = new StringBuilder();
            for (int i = 0; i < choices.length; i++) {
                if ((get.getAsInt() & DECOR_TARGET_BITS[i]) == 0) continue;
                if (selected.length() > 0) selected.append(", ");
                selected.append(choices[i]);
            }
            return selected.toString();
        });
        column.addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
        return dropdown;
    }

    private OriGramCapsuleSlider addDecorDensity(Context context, LinearLayout panel, String key,
                               java.util.function.IntSupplier get, java.util.function.IntConsumer set, int min, int max) {
        OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(key),
                v -> (v * 5) + "%", v -> set.accept(v * 5), true, true);
        slider.setTag(key);
        slider.setState(min, max, get.getAsInt() / 5);
        panel.addView(slider, new LinearLayout.LayoutParams(-1, -2));
        return slider;
    }

    private void buildFogPanel(Context context, LinearLayout panel) {
        addFogToggle(context, panel, "weather_fog", 0);
        section(context, panel, "effects_display");
        addWeatherLayerToggles(context, panel, OriGramSnowEngine.FOG);
        addSelector(context, panel, "fog_style", new String[]{text("fog_neutral"), text("fog_cold"), text("fog_warm")},
                OriGramFogEngine::getStyle, OriGramFogEngine::setStyle);
        section(context, panel, "effects_physics");
        String[] labels = {"fog_density", "fog_speed", "fog_restore", "weather_wipe_area"};
        for (int i = 0; i < labels.length; i++) {
            final int kind = i;
            if (i == 3) section(context, panel, "effects_interaction");
            OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(labels[i]),
                    v -> (v * 5) + "%", v -> OriGramFogEngine.setValue(kind, v * 5), true, true);
            slider.setTag(labels[i]);
            slider.setState(0, 20, OriGramFogEngine.getValue(kind) / 5);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(slider, lp);
        }
        OriGramCapsuleSlider shake = new OriGramCapsuleSlider(context, getResourceProvider(), text("fog_shake_time"),
                v -> v + " s", OriGramFogEngine::setShakeSeconds, true, true);
        shake.setTag("fog_shake_time"); shake.setState(1, 30, OriGramFogEngine.getShakeSeconds());
        LinearLayout.LayoutParams shakeParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(shake, shakeParams);
        section(context, panel, "effects_feedback");
        LinearLayout feedback = pair(context, panel);
        addWeatherAudioToggle(context, feedback, "weather_audio_fog");
        addWeatherAudioToggle(context, feedback, "weather_haptic_fog");
    }

    private void addFogToggle(Context context, LinearLayout panel, String label, int option) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(label));
        button.setTag(label);
        button.setChecked(OriGramFogEngine.getOption(option));
        button.setOnClickListener(v -> {
            OriGramFogEngine.setOption(option, !OriGramFogEngine.getOption(option));
            button.setChecked(OriGramFogEngine.getOption(option));
            if (option == 0) refreshEffectTabs();
        });
        placeToggle(panel, button);
    }

    private void buildLeafPanel(Context context, LinearLayout panel) {
        addLeafToggle(context, panel, "weather_leaves", 0);
        section(context, panel, "effects_display");
        String[] types = {text("leaf_maple"), text("leaf_oak"), text("leaf_birch"), text("leaf_ginkgo"),
                text("leaf_sakura"), text("leaf_willow")};
        OriGramDropdown leafTypes = new OriGramDropdown(context, getResourceProvider(), text("leaf_types"), types,
                OriGramLeafEngine::hasType, OriGramLeafEngine::toggleType, true, effectsPanel.sheet);
        leafTypes.setTag("leaf_types");
        LinearLayout.LayoutParams typesParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(leafTypes, typesParams);
        addSelector(context, panel, "leaf_palette",
                new String[]{text("leaf_autumn"), text("leaf_spring"), text("leaf_summer"), text("leaf_mixed")},
                OriGramLeafEngine::getPalette, OriGramLeafEngine::setPalette);
        addWeatherLayerToggles(context, panel, OriGramSnowEngine.LEAVES);
        section(context, panel, "effects_physics");
        String[] labels = {"leaf_density", "leaf_size", "leaf_opacity"};
        for (int i = 0; i < labels.length; i++) {
            final int kind = i == 0 ? 0 : i + 1; // Preserve the saved size setting index.
            OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(labels[i]),
                    v -> (v * 5) + "%", v -> OriGramLeafEngine.setValue(kind, v * 5), true, true);
            slider.setTag(labels[i]);
            slider.setState(0, 20, OriGramLeafEngine.getValue(kind) / 5);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(slider, lp);
        }
        addLeafToggle(context, panel, "leaf_accumulate", 1);
        View accumulation = panel.getChildAt(panel.getChildCount() - 1);
        LinearLayout.LayoutParams accumulationParams = (LinearLayout.LayoutParams) accumulation.getLayoutParams();
        accumulationParams.topMargin = dp(6);
        accumulation.setLayoutParams(accumulationParams);
        section(context, panel, "effects_interaction");
        addLeafToggle(context, panel, "leaf_motion", 4);
        section(context, panel, "effects_feedback");
        LinearLayout feedback = pair(context, panel);
        addWeatherAudioToggle(context, feedback, "weather_audio_leaves");
        addWeatherAudioToggle(context, feedback, "weather_haptic_leaves");
    }

    private void addLeafToggle(Context context, LinearLayout panel, String label, int option) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(label));
        button.setTag(label);
        button.setChecked(OriGramLeafEngine.getOption(option));
        button.setOnClickListener(v -> {
            OriGramLeafEngine.setOption(option, !OriGramLeafEngine.getOption(option));
            button.setChecked(OriGramLeafEngine.getOption(option));
            if (option == 0) refreshEffectTabs();
        });
        placeToggle(panel, button);
    }

    private void buildFrostPanel(Context context, LinearLayout panel) {
        OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text("weather_frost"));
        button.setTag("weather_frost");
        button.setChecked(OriGramFrostEngine.enabled());
        button.setOnClickListener(v -> {
            OriGramFrostEngine.setOption(0, !OriGramFrostEngine.enabled());
            button.setChecked(OriGramFrostEngine.enabled());
            refreshEffectTabs();
        });
        placeToggle(panel, button);
        section(context, panel, "effects_physics");
        OriGramCapsuleSlider duration = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_duration"),
                v -> (v * 15) + " s", v -> OriGramFrostEngine.setDuration(v * 15), true, true);
        duration.setTag("frost_duration");
        duration.setState(1, 12, OriGramFrostEngine.getDuration() / 15);
        OriGramCapsuleSlider maximum = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_maximum"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setMaximum(v * 5), true, true);
        maximum.setTag("frost_maximum");
        maximum.setState(0, 20, OriGramFrostEngine.getMaximum() / 5);
        OriGramCapsuleSlider wipeArea = new OriGramCapsuleSlider(context, getResourceProvider(), text("weather_wipe_area"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setWipeArea(v * 5), true, true);
        wipeArea.setTag("weather_wipe_area");
        wipeArea.setState(0, 20, OriGramFrostEngine.getWipeArea() / 5);
        OriGramCapsuleSlider breakArea = new OriGramCapsuleSlider(context, getResourceProvider(), text("frost_break_area"),
                v -> (v * 5) + "%", v -> OriGramFrostEngine.setBreakArea(v * 5), true, true);
        breakArea.setTag("frost_break_area");
        breakArea.setState(0, 20, OriGramFrostEngine.getBreakArea() / 5);
        for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{duration, maximum}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(slider, lp);
        }
        section(context, panel, "effects_interaction");
        addSelector(context, panel, "frost_break_mode",
                new String[]{text("frost_break_tap"), text("frost_break_drag")},
                OriGramFrostEngine::getBreakMode, OriGramFrostEngine::setBreakMode);
        for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{wipeArea, breakArea}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(slider, lp);
        }
        section(context, panel, "effects_feedback");
        LinearLayout feedback = pair(context, panel);
        addWeatherAudioToggle(context, feedback, "weather_audio_ice");
        addWeatherAudioToggle(context, feedback, "weather_haptic_ice");
    }

    private void buildStormPanel(Context context, LinearLayout panel) {
        String[] keys = {"weather_storm", "storm_burn_ui"};
        OriGramToggleButton[] cells = new OriGramToggleButton[keys.length];
        for (int i = 0; i < keys.length; i++) {
            final int option = i == 0 ? 0 : 4;
            OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), text(keys[i]));
            button.setTag(keys[i]);
            button.setChecked(OriGramStormEngine.getOption(option));
            button.setOnClickListener(v -> {
                boolean checked = !OriGramStormEngine.getOption(option);
                OriGramStormEngine.setOption(option, checked);
                button.setChecked(checked);
                if (option == 0) refreshEffectTabs();
            });
            cells[i] = button;
        }
        placeToggle(panel, cells[0]);
        section(context, panel, "effects_display");
        addWeatherLayerToggles(context, panel, OriGramSnowEngine.STORM);
        placeToggle(panel, cells[1]);
        OriGramCapsuleSlider scorchSize = new OriGramCapsuleSlider(context, getResourceProvider(), text("storm_scorch_size"),
                n -> (n * 10) + "%", n -> OriGramStormEngine.setScorchSize(n * 10), true, true);
        scorchSize.setTag("storm_scorch_size");
        scorchSize.setState(5, 20, OriGramStormEngine.getScorchSize() / 10);
        LinearLayout.LayoutParams sizeParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(scorchSize, sizeParams);
        OriGramCapsuleSlider scorchDuration = new OriGramCapsuleSlider(context, getResourceProvider(), text("storm_scorch_duration"),
                n -> (n * 10) + " s", n -> OriGramStormEngine.setScorchDuration(n * 10), true, true);
        scorchDuration.setTag("storm_scorch_duration");
        scorchDuration.setState(1, 30, OriGramStormEngine.getScorchDuration() / 10);
        LinearLayout.LayoutParams scorchParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(scorchDuration, scorchParams);
        addSelector(context, panel, "storm_scorch_style",
                new String[]{text("storm_scorch_classic"), text("storm_scorch_warm"), text("storm_scorch_cold"),
                        text("storm_scorch_ash"), text("storm_scorch_oil")},
                OriGramStormEngine::getScorchStyle, OriGramStormEngine::setScorchStyle);
        section(context, panel, "effects_physics");
        addSelector(context, panel, "storm_frequency",
                new String[]{text("storm_rare"), text("storm_normal"), text("storm_frequent"), text("storm_dynamic")},
                OriGramStormEngine::getFrequency, OriGramStormEngine::setFrequency);
        OriGramCapsuleSlider brightness = new OriGramCapsuleSlider(context, getResourceProvider(), text("storm_brightness"),
                v -> (v * 10) + "%", v -> OriGramStormEngine.setBrightness(v * 10), true, true);
        brightness.setTag("storm_brightness");
        brightness.setState(0, 10, OriGramStormEngine.getBrightness() / 10);
        LinearLayout.LayoutParams brightnessParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(brightness, brightnessParams);
        section(context, panel, "effects_feedback");
        LinearLayout feedback = pair(context, panel);
        addWeatherAudioToggle(context, feedback, "weather_audio_thunder");
        addWeatherAudioToggle(context, feedback, "weather_haptic_thunder");
    }

    private Runnable buildWeatherPanel(Context context, LinearLayout panel, boolean rain) {
        OriGramCapsuleSlider[] sliders = new OriGramCapsuleSlider[2];
        OriGramCapsuleSlider[] snowIntensity = new OriGramCapsuleSlider[1];
        String[] labels = rain ? FLOOD_LABELS : SNOW_LABELS;
        OriGramToggleButton[] cells = new OriGramToggleButton[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int option = rain ? FLOOD_OPTIONS[i] : i + 1;
            OriGramToggleButton cell = new OriGramToggleButton(context, getResourceProvider(), text(!rain && option == 3 ? "snow_message_caps" : labels[i]));
            boolean supported = !rain || option != 3 || OriGramFloodEngine.refractionSupported();
            cell.setTag(labels[i]);
            cell.setChecked(supported && (rain ? OriGramFloodEngine.getOption(option) : OriGramSnowEngine.getOption(option)));
            cell.setAlpha(supported ? 1f : .45f);
            cell.setEnabled(supported);
            cell.setOnClickListener(v -> {
                if (!supported) return;
                boolean checked = !(rain ? OriGramFloodEngine.getOption(option) : OriGramSnowEngine.getOption(option));
                if (rain) OriGramFloodEngine.setOption(option, checked);
                else OriGramSnowEngine.setOption(option, checked);
                cell.setChecked(checked);
                if (rain ? option == 0 : option == 1) refreshEffectTabs();
            });
            cells[i] = cell;
        }
        placeToggle(panel, cells[0]);
        if (rain) {
            section(context, panel, "effects_display");
            addWeatherLayerToggles(context, panel, OriGramSnowEngine.RAIN);
            placeToggle(panel, cells[3]);
            placeToggle(panel, cells[4]);
            section(context, panel, "effects_physics");
            placeToggle(panel, cells[1]);
        } else {
            section(context, panel, "effects_accumulation");
            LinearLayout accumulation = pair(context, panel);
            placeToggle(accumulation, cells[1]);
            placeToggle(accumulation, cells[2]);
            addDecorTargets(context, panel, "snow_targets", OriGramSnowEngine::getSnowTargets, OriGramSnowEngine::setSnowTargets);
            placeToggle(panel, cells[7]);
            addSelector(context, panel, "snow_avatar_decoration",
                    new String[]{text("snow_avatar_none"), text("snow_avatar_mounds"), text("snow_avatar_hats")},
                    OriGramSnowEngine::getAvatarDecoration, OriGramSnowEngine::setAvatarDecoration);
            OriGramCapsuleSlider growth = new OriGramCapsuleSlider(context, getResourceProvider(), text("snow_cap_growth"),
                    n -> n + "%", OriGramSnowEngine::setCapGrowthSpeed, true, true);
            growth.setTag("snow_cap_growth");
            growth.setState(1, 100, OriGramSnowEngine.getCapGrowthSpeed());
            LinearLayout.LayoutParams growthParams = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(growth, growthParams);
            section(context, panel, "effects_display");
            LinearLayout layers = pair(context, panel);
            placeToggle(layers, cells[4]);
            placeToggle(layers, cells[6]);
            addSelector(context, panel, "snow_particle_type",
                    new String[]{text("snow_type_circles"), text("snow_type_flakes"), text("snow_type_fireflies")},
                    OriGramSnowEngine::getParticleType, OriGramSnowEngine::setParticleType);
            section(context, panel, "effects_physics");
        }
        Runnable floodRefresh = null;
        if (rain) {
            OriGramCapsuleSlider intensity = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_intensity"),
                    v -> (v * 10) + "%", v -> OriGramFloodEngine.setRainIntensity(v * 10), true, true);
            OriGramCapsuleSlider max = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_max_level"),
                    v -> v + "%", OriGramFloodEngine::setMaxPercent, true, true);
            OriGramCapsuleSlider water = new OriGramCapsuleSlider(context, getResourceProvider(), text("flood_water_level"),
                    v -> v + "%", OriGramFloodEngine::setWaterPercent, false, true);
            intensity.setTag("flood_intensity"); max.setTag("flood_max_level"); water.setTag("flood_water_level");
            for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{intensity, max, water}) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                panel.addView(slider, lp);
            }
            section(context, panel, "effects_interaction");
            addTiltToggle(context, panel, true);
            OriGramDropdown shake = addSelector(context, panel, "flood_shake_action",
                    new String[]{text("flood_action_none"), text("flood_action_spill"), text("flood_action_toggle_rain")},
                    OriGramFloodEngine::getShakeAction, OriGramFloodEngine::setShakeAction);
            OriGramDropdown flip = addSelector(context, panel, "flood_flip_action",
                    new String[]{text("flood_action_none"), text("flood_action_drain"), text("flood_action_toggle_rain")},
                    OriGramFloodEngine::getFlipAction, OriGramFloodEngine::setFlipAction);
            floodRefresh = () -> {
                for (int i = 0; i < FLOOD_OPTIONS.length; i++) {
                    int option = FLOOD_OPTIONS[i];
                    cells[i].setChecked((option != 3 || OriGramFloodEngine.refractionSupported()) && OriGramFloodEngine.getOption(option));
                }
                intensity.setState(1, 20, OriGramFloodEngine.getRainIntensity() / 10);
                max.setState(0, 100, OriGramFloodEngine.getMaxPercent());
                water.setState(0, 100, OriGramFloodEngine.getWaterPercent());
                shake.refresh();
                flip.refresh();
            };
            floodRefresh.run();
            section(context, panel, "effects_feedback");
            LinearLayout sounds = pair(context, panel);
            addWeatherAudioToggle(context, sounds, "weather_audio_rain");
            addWeatherAudioToggle(context, sounds, "weather_audio_water");
            LinearLayout feedback = pair(context, panel);
            addWeatherAudioToggle(context, feedback, "weather_audio_duck");
            addWeatherAudioToggle(context, feedback, "weather_haptic_water");
        } else {
            snowIntensity[0] = new OriGramCapsuleSlider(context, getResourceProvider(), text("snow_intensity"),
                    v -> (v * 10) + "%", v -> OriGramSnowEngine.setIntensity(v * 10), true, true);
            snowIntensity[0].setTag("snow_intensity");
            snowIntensity[0].setState(1, 30, OriGramSnowEngine.getIntensity() / 10);
            LinearLayout.LayoutParams intensityParams = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(snowIntensity[0], intensityParams);
            String[] keys = {"snow_gesture_strength", "snow_fall_speed"};
            for (int i = 0; i < keys.length; i++) {
                final int kind = i + 1;
                OriGramCapsuleSlider slider = new OriGramCapsuleSlider(context, getResourceProvider(), text(keys[i]),
                        v -> snowValue(kind, v), v -> setSnowValue(kind, v), true, true);
                int max = kind == 1 ? 50 : 39;
                int value = kind == 1 ? OriGramSnowEngine.getGestureStrength() / 10
                        : (OriGramSnowEngine.getFallSpeed() - 25) / 25;
                slider.setTag(keys[i]);
                slider.setState(0, max, value);
                sliders[i] = slider;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                panel.addView(slider, lp);
            }
            section(context, panel, "effects_interaction");
            addTiltToggle(context, panel, false);
            addSelector(context, panel, "flood_shake_action",
                    new String[]{text("flood_action_none"), text("snow_shake_caps"), text("snow_action_toggle")},
                    OriGramSnowEngine::getShakeAction, OriGramSnowEngine::setShakeAction);
            section(context, panel, "effects_feedback");
            LinearLayout feedback = pair(context, panel);
            addWeatherAudioToggle(context, feedback, "weather_audio_snow");
            addWeatherAudioToggle(context, feedback, "weather_haptic_snow");
        }
        return floodRefresh;
    }

    private static String primaryKey(int kind) {
        return kind==0 ? SNOW_LABELS[0] : kind==1 ? FLOOD_LABELS[0] : EFFECT_LABELS[kind];
    }

    private void togglePrimary(int kind) {
        boolean enabled = !effectEnabled(kind);
        switch (kind) {
            case 0: OriGramSnowEngine.setOption(1,enabled); break;
            case 1: OriGramFloodEngine.setOption(0,enabled); break;
            case 2: OriGramStormEngine.setOption(0,enabled); break;
            case 3: OriGramFrostEngine.setOption(0,enabled); break;
            case 4: OriGramLeafEngine.setOption(0,enabled); break;
            case 5: OriGramFogEngine.setOption(0,enabled); break;
        }
    }

    private static void resetSetting(int kind, String key) {
        if (kind == 0 && "snow_targets".equals(key)) { OriGramSnowEngine.setSnowTargets(OriGramSnowEngine.DECOR_ALL); return; }
        if (key == null) return;
        if (kind >= 0 && kind < COMMON) {
            int[] effects={OriGramSnowEngine.SNOW,OriGramSnowEngine.RAIN,OriGramSnowEngine.STORM,OriGramSnowEngine.FROST,OriGramSnowEngine.LEAVES,OriGramSnowEngine.FOG};
            if ("snow_fall_over_messages".equals(key)) {
                OriGramSnowEngine.setOverMessages(effects[kind],false); return;
            }
            if ("weather_over_media".equals(key)) {
                OriGramSnowEngine.setOverMedia(effects[kind],false); return;
            }
        }
        if ("weather_audio_volume".equals(key)) { OriGramWeatherAudio.setVolume(100); return; }
        if (key.startsWith("weather_audio_") || key.startsWith("weather_haptic_")) {
            OriGramWeatherAudio.setOption(key, OriGramWeatherAudio.defaultOption(key)); return;
        }
        String[] toggles;
        switch (kind) {
            case 0:
                for(int i=0;i<SNOW_LABELS.length;i++) if(SNOW_LABELS[i].equals(key)) {
                    OriGramSnowEngine.setOption(i+1,i==5); return;
                }
                switch(key) {
                    case "leaf_motion": OriGramSnowEngine.setTiltEnabled(true); break;
                    case "flood_shake_action": OriGramSnowEngine.setShakeAction(1); break;
                    case "snow_cap_growth": OriGramSnowEngine.setCapGrowthSpeed(50); break;
                    case "snow_particle_type": OriGramSnowEngine.setParticleType(1); break;
                    case "snow_avatar_decoration": OriGramSnowEngine.setAvatarDecoration(1); break;
                    case "snow_intensity": OriGramSnowEngine.setIntensity(100); break;
                    case "snow_gesture_strength": OriGramSnowEngine.setGestureStrength(200); break;
                    case "snow_fall_speed": OriGramSnowEngine.setFallSpeed(200); break;
                } break;
            case 1:
                for(int i=0;i<FLOOD_LABELS.length;i++) if(FLOOD_LABELS[i].equals(key)) {
                    int option=FLOOD_OPTIONS[i]; OriGramFloodEngine.setOption(option,option!=0&&option!=4); return;
                }
                switch(key) {
                    case "flood_intensity": OriGramFloodEngine.setRainIntensity(100); break;
                    case "flood_max_level": OriGramFloodEngine.setMaxPercent(100); break;
                    case "flood_water_level": OriGramFloodEngine.setWaterPercent(0); break;
                    case "leaf_motion": OriGramFloodEngine.setTiltEnabled(true); break;
                    case "flood_shake_action": OriGramFloodEngine.setShakeAction(1); break;
                    case "flood_flip_action": OriGramFloodEngine.setFlipAction(1); break;
                } break;
            case 2:
                toggles=new String[]{"weather_storm","storm_bolts","","weather_over_media"};
                for(int i=0;i<toggles.length;i++) if(toggles[i].equals(key)) { OriGramStormEngine.setOption(i,i!=0); return; }
                if("storm_burn_ui".equals(key)) OriGramStormEngine.setOption(4,true);
                if("storm_scorch_duration".equals(key)) OriGramStormEngine.setScorchDuration(90);
                if("storm_scorch_size".equals(key)) OriGramStormEngine.setScorchSize(100);
                if("storm_scorch_style".equals(key)) OriGramStormEngine.setScorchStyle(0);
                if("storm_frequency".equals(key)) OriGramStormEngine.setFrequency(3);
                if("storm_brightness".equals(key)) OriGramStormEngine.setBrightness(100);
                break;
            case 3:
                toggles=new String[]{"weather_frost","frost_break"};
                for(int i=0;i<toggles.length;i++) if(toggles[i].equals(key)) { OriGramFrostEngine.setOption(i,i!=0); return; }
                switch(key) {
                    case "frost_duration": OriGramFrostEngine.setDuration(120); break;
                    case "frost_maximum": OriGramFrostEngine.setMaximum(100); break;
                    case "weather_wipe_area": OriGramFrostEngine.setWipeArea(50); break;
                    case "frost_break_area": OriGramFrostEngine.setBreakArea(50); break;
                    case "frost_break_mode": OriGramFrostEngine.setBreakMode(1); break;
                } break;
            case 4:
                toggles=new String[]{"weather_leaves","leaf_accumulate","leaf_interact","weather_over_media","leaf_motion"};
                for(int i=0;i<toggles.length;i++) if(toggles[i].equals(key)) { OriGramLeafEngine.setOption(i,i!=0&&i!=3); return; }
                switch(key) {
                    case "leaf_types":
                        if(!OriGramLeafEngine.hasType(0)) OriGramLeafEngine.toggleType(0);
                        for(int i=1;i<6;i++) if(OriGramLeafEngine.hasType(i)) OriGramLeafEngine.toggleType(i);
                        break;
                    case "leaf_palette": OriGramLeafEngine.setPalette(3); break;
                    case "leaf_density": OriGramLeafEngine.setValue(0,50); break;
                    case "leaf_size": OriGramLeafEngine.setValue(2,30); break;
                    case "leaf_opacity": OriGramLeafEngine.setValue(3,60); break;
                } break;
            case 5:
                toggles=new String[]{"weather_fog","fog_touch","fog_scroll","weather_over_media","fog_banks"};
                for(int i=0;i<toggles.length;i++) if(toggles[i].equals(key)) { OriGramFogEngine.setOption(i,i!=0&&i!=3); return; }
                String[] values={"fog_density","fog_speed","fog_restore","weather_wipe_area"};
                int[] defaults={50,50,50,50};
                for(int i=0;i<values.length;i++) if(values[i].equals(key)) { OriGramFogEngine.setValue(i,defaults[i]); return; }
                if("fog_style".equals(key)) OriGramFogEngine.setStyle(0);
                if("fog_shake_time".equals(key)) OriGramFogEngine.setShakeSeconds(5);
                break;
            case COMMON:
                if("snow_frame_rate".equals(key)) OriGramSnowEngine.setFrameRateMode(1);
                if("garland_enabled".equals(key)) OriGramSnowEngine.setGarlandEnabled(false);
                if("garland_palette".equals(key)) OriGramSnowEngine.setGarlandPalette(0);
                if("pine_enabled".equals(key)) OriGramSnowEngine.setPineEnabled(false);
                if("pine_palette".equals(key)) OriGramSnowEngine.setPinePalette(0);
                if("pine_placement".equals(key)) OriGramSnowEngine.setPinePlacement(OriGramSnowEngine.FESTIVE_ALL);
                if("garland_density".equals(key)) OriGramSnowEngine.setGarlandDensity(100);
                if("pine_density".equals(key)) OriGramSnowEngine.setPineDensity(130);
                if("pine_wrap".equals(key)) OriGramSnowEngine.setPineWrap(0);
                if("garland_wrap".equals(key)) OriGramSnowEngine.setGarlandWrap(0);
                if("garland_placement".equals(key)) OriGramSnowEngine.setGarlandPlacement(OriGramSnowEngine.FESTIVE_ALL);
                break;
        }
    }

    private static void resetTabSettings(int kind) {
        String[][] keys={
            {"leaf_motion","flood_shake_action","snow_particle_type","snow_avatar_decoration","snow_targets","snow_cap_growth","snow_intensity","snow_gesture_strength","snow_fall_speed","weather_audio_snow","weather_haptic_snow"},
            {"leaf_motion","flood_intensity","flood_max_level","flood_water_level","flood_shake_action","flood_flip_action","weather_audio_rain","weather_audio_water","weather_audio_duck","weather_haptic_water"},
            {"weather_storm","storm_bolts","weather_over_media","storm_frequency","storm_brightness","storm_burn_ui","storm_scorch_duration","storm_scorch_size","storm_scorch_style","weather_audio_thunder","weather_haptic_thunder"},
            {"weather_frost","frost_break","frost_duration","frost_maximum","weather_wipe_area","frost_break_area","frost_break_mode","weather_audio_ice","weather_haptic_ice"},
            {"weather_leaves","leaf_accumulate","leaf_interact","weather_over_media","leaf_motion","leaf_types","leaf_palette","leaf_density","leaf_size","leaf_opacity","weather_audio_leaves","weather_haptic_leaves"},
            {"weather_fog","fog_touch","fog_scroll","weather_over_media","fog_banks","fog_density","fog_speed","fog_restore","weather_wipe_area","fog_style","fog_shake_time","weather_audio_fog","weather_haptic_fog"},
            {"weather_audio_volume","snow_frame_rate","weather_audio_underwater","garland_enabled","garland_palette","garland_density","garland_placement","pine_enabled","pine_placement","pine_palette","pine_density","pine_wrap","garland_wrap"}
        };
        if (kind < 0 || kind >= keys.length) return;
        if (kind == 0) for(String key:SNOW_LABELS) resetSetting(kind,key);
        if (kind == 1) for(String key:FLOOD_LABELS) resetSetting(kind,key);
        for(String key:keys[kind]) resetSetting(kind,key);
        if (kind >= 0 && kind < COMMON && kind != 3) {
            resetSetting(kind,"snow_fall_over_messages");
            resetSetting(kind,"weather_over_media");
        }
        if (kind == 3) OriGramFrostEngine.reset();
    }

    private static void resetAllSettings() {
        for (int kind=0;kind<=COMMON;kind++) resetTabSettings(kind);
    }

    private static String snowValue(int kind, int value) {
        return (kind == 1 ? value * 10 : 25 + value * 25) + "%";
    }

    private static void setSnowValue(int kind, int value) {
        if (kind == 1) OriGramSnowEngine.setGestureStrength(value * 10);
        else if (kind == 2) OriGramSnowEngine.setFallSpeed(25 + value * 25);
    }
}
