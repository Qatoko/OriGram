package org.telegram.ui;

import android.animation.Animator;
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
import java.util.ArrayList;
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
import android.graphics.drawable.ColorDrawable;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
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
import org.telegram.ui.Components.OriGramFireworksEngine;
import org.telegram.ui.Components.OriGramNativeHolidayEffects;
import org.telegram.ui.Components.OriGramDecorColors;
import org.telegram.ui.Components.OriGramDecorColorSheet;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.Components.OriGramPreviewBackground;
import org.telegram.ui.Components.OriGramPreviewTransition;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramControlMorph;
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
                R.drawable.ori_native_storm, text("effects_title"));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1) { if (effectsPanel != null) closeEffectsEditor(true); else finishFragment(); }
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
                GradientDrawable capsule = new GradientDrawable();
                capsule.setCornerRadius(dp(16));
                capsule.setColor(getThemedColor(Theme.key_windowBackgroundWhite));
                group.setBackground(new android.graphics.drawable.InsetDrawable(capsule,
                        dp(12), dp(12), dp(12), dp(6)));
                org.telegram.ui.ActionBar.ThemeBind.drawableColorFilter(group, capsule,
                        Theme.key_windowBackgroundWhite, getResourceProvider(), PorterDuff.Mode.SRC_IN);
                group.setPadding(dp(12), dp(12), dp(12), dp(6));
                group.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                // Same heading + passive native chat preview pattern as chat personalization.
                TextView heading = centered(context, text("effects_title"), 14, true, Theme.key_windowBackgroundWhiteBlueHeader);
                heading.setIncludeFontPadding(false);
                org.telegram.ui.ActionBar.ThemeBind.textColor(heading, Theme.key_windowBackgroundWhiteBlueHeader, getResourceProvider());
                group.addView(heading, new LinearLayout.LayoutParams(-1, dp(34)));
                FrameLayout previewCard = new OriGramPreviewLayout.WallpaperCard(context) {
                    @Override protected void dispatchDraw(Canvas canvas) {
                        super.dispatchDraw(canvas);
                        if (getChildCount() > 0 && getChildAt(0) instanceof ThemePreviewMessagesCell) {
                            org.telegram.ui.Components.OriGramStaticWeatherPreview.draw(canvas, this,
                                    (ThemePreviewMessagesCell) getChildAt(0));
                        }
                    }
                };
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
                OriGramPreviewLayout.OverviewViewport viewport = new OriGramPreviewLayout.OverviewViewport(
                        context, () -> effectsPanel == null);
                viewport.roundOverview(12);
                viewport.addView(previewCard, new android.widget.ScrollView.LayoutParams(-1, -2));
                group.addView(viewport, OriGramPreviewLayout.wallpaperCardParams());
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
        final int[] icons = {R.drawable.ori_trial_snow, R.drawable.ori_native_rain, R.drawable.ori_native_storm, R.drawable.ori_native_frost, R.drawable.ori_trial_leaf, R.drawable.ori_native_fog};
        View icon = new View(context) {
            private final android.graphics.drawable.Drawable drawable = context.getDrawable(org.telegram.ui.Components.OriGramInlineLabelIcon.resolveSettingsIcon(icons[kind])).mutate();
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
        if (effectsPanel != panel || panel.disposed || panel.closing) return;
        if (panel.background.detach()) panel.background.hideHeader(panel.host);
    }

    private void restoreEffectsBackground(EffectsPanel panel) {
        if (effectsPanel != panel || !panel.background.restore()) return;
        panel.background.restoreHeader();
        if (listView != null) {
            for (int i = 0; i < listView.getChildCount(); i++) {
                View row = listView.getChildAt(i);
                if (row instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) row;
                    group.invalidate();
                    for (int j = 0; j < group.getChildCount(); j++) {
                        View child = group.getChildAt(j);
                        child.invalidate();
                        if (child instanceof OriGramPreviewLayout.OverviewViewport && ((ViewGroup) child).getChildCount() > 0)
                            ((ViewGroup) child).getChildAt(0).invalidate();
                    }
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
        if (getParentActivity() == null || effectsPanel != null || !(fragmentView instanceof FrameLayout)
                || listView == null || listView.getParent() != fragmentView) return;
        FrameLayout root = (FrameLayout) fragmentView;
        RectF anchor = effectsPreviewBounds();
        EffectsPanel panel = new EffectsPanel(root.getContext());
        effectsPanel = panel;
        panel.host = new EffectsHost(root.getContext(), panel);
        root.addView(panel.host, root.indexOfChild(listView) + 1, LayoutHelper.createFrame(-1, -1));
        panel.background.coverHeader(panel.host);
        panel.overlay = new SimpleActionBarMenuOverlay(root.getContext());
        root.addView(panel.overlay, LayoutHelper.createFrame(-1, -1));
        panel.overlay.setTranslationZ(panel.host.getZ() + 1f);
        panel.start();
        panel.host.updateInsets();
        OriGramPreviewTransition.open(panel.host, panel, panel.chatPreview, panel.host.surface,
                -1, anchor, panel.background, () -> effectsPanel == panel && !panel.closing,
                panel::fadeIntoLivePreview);
    }

    private void closeEffectsEditor(boolean animated) {
        EffectsPanel panel = effectsPanel;
        if (panel == null || panel.closing && animated) return;
        panel.closing = true;
        panel.background.cancelFade();
        if (panel.overlay != null) panel.overlay.close(false);
        panel.setLivePreview(false);
        panel.background.coverHeader(panel.host);
        restoreEffectsBackground(panel);
        Runnable finish = () -> {
            if (effectsPanel != panel) return;
            panel.dispose();
            if (panel.overlay != null && panel.overlay.getParent() instanceof ViewGroup)
                ((ViewGroup) panel.overlay.getParent()).removeView(panel.overlay);
            if (panel.host.getParent() instanceof ViewGroup)
                ((ViewGroup) panel.host.getParent()).removeView(panel.host);
            panel.background.finish();
            effectsPanel = null;
        };
        if (!animated || !panel.host.isAttachedToWindow() || panel.chatPreview == null) {
            finish.run();
            return;
        }
        FrameLayout root = (FrameLayout) fragmentView;
        panel.background.awaitClosingLayout(panel.host, 4,
                () -> effectsPanel != panel || !listView.isLayoutRequested(), () -> {
                    if (effectsPanel == panel && panel.host.getParent() == root) {
                        OriGramPreviewTransition.close(panel.host, panel, panel.chatPreview, panel.host.surface,
                                -1, effectsPreviewBounds(), panel.background, finish);
                    }
                });
    }

    @Override public OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        EffectsPanel panel = effectsPanel;
        if (panel == null || hasShownSheet()) return super.createOriGramBackMotion();
        if (panel.closing || panel.resetMode || panel.isMenuOpen()) return null;
        OriGramSheetMotion.BackMotion motion = OriGramPreviewTransition.beginBack(panel, panel.background, () -> {
            closeEffectsEditor(true);
            return true;
        });
        if (motion != null) {
            panel.background.prepareBack(motion, () -> restoreEffectsBackground(panel), () -> {
                if (panel.weatherScreenFade == null) detachEffectsBackground(panel);
            });
        }
        return motion;
    }

    @Override public boolean onBackPressed(boolean invoked) {
        EffectsPanel panel = effectsPanel;
        if (panel == null || hasShownSheet()) return super.onBackPressed(invoked);
        if (invoked && !panel.closing) {
            if (panel.isMenuOpen()) panel.overlay.close(true);
            else if (panel.resetMode) panel.setResetMode(false);
            else closeEffectsEditor(true);
        }
        return false;
    }

    @Override public boolean isSwipeBackEnabled(MotionEvent event) {
        return effectsPanel == null && super.isSwipeBackEnabled(event);
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (effectsPanel != null) effectsPanel.host.updateInsets();
    }

    @Override public void onFragmentDestroy() {
        closeEffectsEditor(false);
        super.onFragmentDestroy();
    }

    /** Same vertical preview host as personalization. The live chat retains its
     * own aspect ratio and is measured at its natural width before fitting. */
    private final class EffectsHost extends OriGramPreviewLayout.Host {
        final EffectsPanel panel;
        final FrameLayout previewArea;
        final ColorDrawable surface = new ColorDrawable();
        int cap;

        EffectsHost(Context context, EffectsPanel panel) {
            super(context);
            this.panel = panel;
            setClickable(true);
            setClipChildren(false);
            setClipToPadding(false);
            surface.setColor(OriGramPreviewLayout.previewBackdropColor(getResourceProvider()));
            surface.setAlpha(0);
            setBackground(surface);
            previewArea = new FrameLayout(context) {
                @Override protected void onMeasure(int widthSpec, int heightSpec) {
                    int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
                    measurePreview(width);
                    setMeasuredDimension(width, height);
                }
                @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                    View preview = panel.chatPreview;
                    if (preview == null) return;
                    int width = preview.getMeasuredWidth(), height = preview.getMeasuredHeight();
                    int x = (getWidth() - width) / 2;
                    int y = Math.max(dp(OriGramPreviewLayout.PREVIEW_TOP_DP),
                            getHeight() - dp(OriGramPreviewLayout.PREVIEW_BOTTOM_DP) - height);
                    preview.layout(x, y, x + width, y + height);
                }
            };
            previewArea.setClipChildren(true);
            previewArea.setClipToPadding(false);
            previewArea.setOnClickListener(v -> closeEffectsEditor(true));
            addView(previewArea, new LinearLayout.LayoutParams(-1, 0, 1f));
            addView(panel, new LinearLayout.LayoutParams(-1, -2));
        }

        void updateInsets() {
            int top = OriGramPreviewLayout.topInset(listView, simpleActionBar != null);
            if (getPaddingTop() != top) setPadding(0, top, 0, 0);
            View decor = getParentActivity() == null ? null : getParentActivity().getWindow().getDecorView();
            int bottom = OriGramPreviewLayout.bottomInset(this, decor, getBottomInset());
            OriGramPreviewLayout.setBottomPadding(panel.scroll, OriGramPreviewLayout.contentBottom(bottom));
        }

        private void measurePreview(int width) {
            if (panel.chatPreview == null) return;
            int naturalWidth = Math.max(1, width - dp(2 * OriGramPreviewLayout.PREVIEW_SIDE_DP));
            panel.chatPreview.measure(MeasureSpec.makeMeasureSpec(naturalWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            updateInsets();
            int height = OriGramPreviewLayout.availableHeight(heightSpec, this);
            int chrome = OriGramPreviewLayout.panelChrome(0);
            int minimumBody = panel.scroll.getPaddingBottom() + dp(44);
            int defaultCap = OriGramPreviewLayout.fitPreview(height,
                    Math.round(MeasureSpec.getSize(heightSpec) * .42f), chrome, minimumBody);
            int fullCap = OriGramPreviewLayout.fitPreview(height, height, chrome, minimumBody);
            cap = hasManualPreviewHeight() ? fullCap : defaultCap;
            measurePreview(MeasureSpec.getSize(widthSpec));
            int naturalPreviewHeight = panel.chatPreview == null ? 0 : panel.chatPreview.getMeasuredHeight();
            int previewHeight = smoothPreviewHeight(widthSpec, fullCap, naturalPreviewHeight,
                    OriGramPreviewLayout.adaptiveMinimum(naturalPreviewHeight, 144));
            cap = previewHeight;
            panel.getLayoutParams().height = OriGramPreviewLayout.panelHeight(height, previewHeight);
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    private final class EffectsPanel extends OriGramPreviewEditor.Panel implements Theme.Colorable {
        private final LinearLayout[] tabs = new LinearLayout[EFFECT_LABELS.length];
        private final boolean[] activeStates = new boolean[EFFECT_LABELS.length];
        private final float[] effectFill = new float[EFFECT_LABELS.length];
        private final float[] selectionFill = new float[EFFECT_LABELS.length];
        private final OriGramPreviewEditor.TabStrip tabStrip;
        private final GradientDrawable stripSurface = new GradientDrawable();
        private ValueAnimator tabColorAnimator;
        private float commonFill;
        private final ScrollView scroll;
        private final View commonButton;
        private final OriGramPreviewEditor.ResetButton resetButton;
        private final OriGramPreviewEditor.TitleView headerTitle;
        private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
        private boolean resetMode;
        private final OriGramPreviewBackground background;
        private View resetTarget;
        private float resetDownX, resetDownY;
        private boolean resetMoved;
        private EffectsHost host;
        private SimpleActionBarMenuOverlay overlay;
        private boolean closing;
        private final GradientDrawable panelSurface = new GradientDrawable();
        private final OriGramSheetMotion.TopRim topRim = new OriGramSheetMotion.TopRim();
        private OriGramWeatherPreview.ChatPreview chatPreview;
        private ValueAnimator weatherScreenFade;
        private int current = -1;
        private int pendingEffect = -1;
        private ValueAnimator bodyAnimator;
        private OriGramControlMorph.Motion bodyMorph;
        private int bodyGeneration;
        private androidx.core.view.OneShotPreDrawListener bodyStart, scrollRestore;
        private Runnable scrollRetry;
        private int restoreEffect = -1;
        private int restoreAppliedY;
        private Runnable rainRefresh;
        private final ArrayList<Runnable> weatherDependencies = new ArrayList<>();
        private boolean listening, disposed;
        private final Runnable floodListener = () -> {
            if (disposed) return;
            if (rainRefresh != null) rainRefresh.run();
            refreshTabs();
        };

        EffectsPanel(Context context) {
            super(context, () -> closeEffectsEditor(true), () -> effectsPanel != null && effectsPanel.closing);
            background = new OriGramPreviewBackground((FrameLayout) fragmentView, listView, simpleActionBar, null);
            setOrientation(VERTICAL);
            setPadding(dp(12), 0, dp(12), 0);
            float corner = dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
            panelSurface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
            panelSurface.setColor(org.telegram.ui.Components.OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
            setBackground(panelSurface);
            View handle = new View(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    OriGramSheetMotion.drawPanelHandle(canvas, paint, EffectsPanel.this, getWidth() / 2f, dp(5),
                            getThemedColor(Theme.key_dialogTextGray2), getThemedColor(Theme.key_featuredStickers_addButton));
                }
            };
            handle.setContentDescription(org.telegram.messenger.LocaleController.getString(R.string.Close));
            handle.setClickable(true);
            handle.setOnClickListener(v -> {});
            addView(handle, new LinearLayout.LayoutParams(-1, dp(OriGramPreviewLayout.HANDLE_DP)));
            FrameLayout header = new FrameLayout(context);
            OriGramPreviewEditor.TitleView title = headerTitle = new OriGramPreviewEditor.TitleView(context);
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
                private final org.telegram.ui.Components.OriGramPressMotion pressMotion =
                        new org.telegram.ui.Components.OriGramPressMotion(this);
                @Override public void setPressed(boolean pressed) {
                    super.setPressed(pressed);
                    if (pressMotion != null) pressMotion.setPressed(pressed && isEnabled());
                }
                @Override protected void onDetachedFromWindow() {
                    pressMotion.reset();
                    super.onDetachedFromWindow();
                }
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
                            accent, commonFill));
                    int save = pressMotion.begin(canvas, .12f);
                    canvas.rotate(30f * commonFill, getWidth() / 2f, getHeight() / 2f);
                    drawable.draw(canvas);
                    canvas.restoreToCount(save);
                }
            };
            commonButton.setContentDescription(text("effects_common"));
            commonButton.setClickable(true);
            commonButton.setFocusable(true);
            commonButton.setOnClickListener(v -> switchEffect((pendingEffect >= 0 ? pendingEffect : current) == COMMON ? selectedEffect : COMMON));
            FrameLayout.LayoutParams commonParams = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            header.addView(commonButton, commonParams);
            resetButton = new OriGramPreviewEditor.ResetButton(context, getResourceProvider());
            resetButton.setOnClickListener(v -> { if (bodyMorph != null) return; if (resetMode) setResetMode(false); else showResetMenu(); });
            resetButton.setVisibility(View.GONE);
            addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
            OriGramPreviewEditor.TabStrip strip = new OriGramPreviewEditor.TabStrip(context,
                    () -> org.telegram.ui.Components.OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
            strip.setTabGestures(this::switchEffect);
            tabStrip = strip;
            strip.setOrientation(HORIZONTAL);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            stripSurface.setCornerRadius(dp(OriGramPreviewEditor.TAB_RADIUS));
            // Same theme-aware contrast fallback as the Chats editor.
            stripSurface.setColor(tabSurfaceColor());
            strip.setBackground(stripSurface);
            strip.setClipToOutline(true);
            strip.setPadding(dp(3), dp(3), dp(3), dp(3));
            LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
            stripParams.bottomMargin = dp(OriGramPreviewLayout.TAB_BOTTOM_DP);
            addView(strip, stripParams);
            for (int i = 0; i < tabs.length; i++) {
                final int kind = i;
                tabs[i] = weatherButton(context, i, () -> {
                    if (pendingEffect >= 0 || bodyMorph != null) {
                        switchEffect(kind);
                    } else if (current == kind) {
                        if (resetMode) {
                            rebuildCurrent(() -> resetSetting(kind, primaryKey(kind)));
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
                @Override protected void dispatchDraw(Canvas canvas) {
                    if (bodyMorph == null) {
                        super.dispatchDraw(canvas);
                        return;
                    }
                    OriGramControlMorph.drawScroll(canvas, this, bodyMorph);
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
                                int kind = current;
                                rebuildCurrent(() -> resetSetting(kind, key));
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
            setResetHold((x, y) -> {
                View control = findResetTarget(scroll, x, y);
                if (control == null || !OriGramPreviewEditor.resetHit(control, x, y)
                        || !(control instanceof OriGramToggleButton
                        || control instanceof OriGramDropdown
                        || control instanceof OriGramCapsuleSlider)) return null;
                final int kind = current;
                final String key = (String) control.getTag();
                return new OriGramPreviewEditor.ResetTarget(control,
                        () -> { if (current == kind) rebuildCurrent(() -> resetSetting(kind, key)); });
            }, target -> {
                final int kind = current;
                OriGramPreviewEditor.ResetMenu.showControlOnOverlay(overlay, target, getResourceProvider(),
                        () -> { if (current == kind) rebuildCurrent(() -> resetTabSettings(kind)); },
                        () -> rebuildCurrent(() -> resetAllSettings()));
            }, () -> current >= 0 && !closing && !disposed && pendingEffect < 0 && bodyMorph == null
                    && overlay != null && !isMenuOpen());
            setBodyTabGestures(scroll, tabStrip, () -> current, this::switchEffect,
                    () -> !closing && !disposed && !resetMode && pendingEffect < 0 && bodyMorph == null
                            && current != COMMON && !isMenuOpen(),
                    view -> view.getClass().getSimpleName().contains("SeekBar")
                            || view.getClass().getSimpleName().contains("Slider"));
        }

        boolean isMenuOpen() {
            return overlay != null && overlay.getVisibility() == View.VISIBLE;
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (OriGramSnowEngine.decorationsBelowSnow())
                OriGramSnowEngine.drawSheetGarland(canvas, this, 0, 0, getWidth(), 1f, dp(28));
            OriGramSnowEngine.drawSurfaceCap(canvas, this, 0, 0, getWidth(), getHeight(),
                    dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), 1f);
            if (!OriGramSnowEngine.decorationsBelowSnow())
                OriGramSnowEngine.drawSheetGarland(canvas, this, 0, 0, getWidth(), 1f, dp(28));
            topRim.drawNativeSheet(canvas, 0, 0, getWidth(), getThemedColor(Theme.key_dialogBackground));
        }

        @Override protected void onDetachedFromWindow() {
            OriGramSnowEngine.clearFallOccluder(this);
            OriGramSnowEngine.releaseWeatherOverlay(this);
            super.onDetachedFromWindow();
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
            titleMotion.show(headerTitle, resetMode ? text("effects_reset_hint") :
                    text(target == COMMON ? "effects_common" : EFFECT_LABELS[target]), resetMode ? 15 : 20, target);
            resetButton.setActive(resetMode);
        }

        private int tabSurfaceColor() {
            return org.telegram.ui.Components.OriGramSettingsCapsules.sectionSurfaceColor(getResourceProvider());
        }

        @Override public void updateColors() {
            panelSurface.setColor(org.telegram.ui.Components.OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
            if (host != null) {
                int alpha = host.surface.getAlpha();
                host.surface.setColor(OriGramPreviewLayout.previewBackdropColor(getResourceProvider()));
                host.surface.setAlpha(alpha);
            }
            stripSurface.setColor(tabSurfaceColor());
            if (scroll != null) org.telegram.ui.Components.OriGramSettingsCapsules.refreshGroups(scroll);
            headerTitle.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
            resetButton.updateColors();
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
            if (isMenuOpen()) return;
            OriGramPreviewEditor.ResetMenu.showOnOverlay(overlay, resetButton,
                    getResourceProvider(), new String[]{"effects_reset_tab", "effects_reset_all", "effects_reset_one"}, action -> {
                        if (action == 0) { setResetMode(false); int kind = current; rebuildCurrent(() -> resetTabSettings(kind)); }
                        else if (action == 1) { setResetMode(false); rebuildCurrent(() -> resetAllSettings()); }
                        else setResetMode(true);
                    });
        }

        private void rebuildCurrent(Runnable change) {
            if (disposed || closing || current < 0) return;
            int kind = current;
            pendingEffect = -1;
            cancelBodyMorph();
            startBodyMorph(kind, change);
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
            for (Runnable update : weatherDependencies) update.run();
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
            tabStrip.select(target == COMMON ? -1 : target, !immediate);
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
            if (disposed || closing || kind < 0 || kind > COMMON) return;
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
        private ArrayList<OriGramControlMorph.Tile> captureTiles() {
            return OriGramControlMorph.captureScroll(scroll, org.telegram.ui.Components.OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()), view -> {
                if (view instanceof org.telegram.ui.Components.OriGramSettingsCapsules.Group) return OriGramControlMorph.SECTION_SURFACE;
                if (view instanceof OriGramToggleButton) return OriGramControlMorph.LABEL_CAPSULE;
                if (view instanceof OriGramCapsuleSlider || view instanceof OriGramDropdown) return OriGramControlMorph.CAPSULE;
                return view instanceof ViewGroup && !(view.getTag() instanceof String)
                        ? OriGramControlMorph.GROUP : OriGramControlMorph.ARTWORK;
            });
        }

        private void startBodyMorph(int kind) {
            startBodyMorph(kind, null);
        }

        private void startBodyMorph(int kind, Runnable change) {
            boolean animate = isAttachedToWindow() && isShown() && getWindowVisibility() == View.VISIBLE
                    && (android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
            ArrayList<OriGramControlMorph.Tile> from = animate ? captureTiles() : null;
            int generation = ++bodyGeneration;
            pendingEffect = -1;
            if (from != null && !from.isEmpty()) {
                bodyMorph = new OriGramControlMorph.Motion(from);
                bodyMorph.setSequentialLabelChanges(true);
            }
            if (change != null) change.run();
            replaceEffect(kind);
            if (bodyMorph == null) return;
            OriGramControlMorph.Motion morph = bodyMorph;
            scroll.invalidate();
            bodyStart = androidx.core.view.OneShotPreDrawListener.add(scroll, () -> {
                if (generation != bodyGeneration || bodyMorph != morph) return;
                bodyStart = null;
                if (disposed || closing || !isAttachedToWindow()) {
                    cancelBodyMorph();
                    return;
                }
                ArrayList<OriGramControlMorph.Tile> to = captureTiles();
                if (to == null) {
                    finishBodyMorph(morph);
                    return;
                }
                morph.setTarget(to);
                ValueAnimator animator = OriGramControlMorph.animator();
                bodyAnimator = animator;
                animator.addUpdateListener(a -> {
                    if (bodyAnimator != a || bodyMorph != morph || generation != bodyGeneration) return;
                    morph.setProgress((Float) a.getAnimatedValue());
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

        private void finishBodyMorph(OriGramControlMorph.Motion morph) {
            if (bodyMorph != morph) return;
            bodyMorph = null;
            scroll.invalidate();
            int next = pendingEffect;
            pendingEffect = -1;
            if (!disposed && !closing && next >= 0 && next != current && isAttachedToWindow()) {
                startBodyMorph(next);
            } else if (!disposed) {
                updateHeader();
                animateTabColors(false);
            }
        }

        private void cancelBodyMorph() {
            bodyGeneration++;
            if (bodyStart != null) {
                bodyStart.removeListener();
                bodyStart = null;
            }
            ValueAnimator previous = bodyAnimator;
            bodyAnimator = null;
            bodyMorph = null;
            if (previous != null) previous.cancel();
            scroll.invalidate();
        }

        private void rememberEffectScroll() {
            if (current < 0) return;
            // Do not save an incoming page's temporary zero before its restore.
            if (restoreEffect != current || scrollRestore == null && scroll.getScrollY() != restoreAppliedY)
                effectScrollY[current] = scroll.getScrollY();
        }

        private void cancelEffectScrollRestore() {
            if (scrollRestore != null) {
                scrollRestore.removeListener();
                scrollRestore = null;
            }
            if (scrollRetry != null) {
                scroll.removeCallbacks(scrollRetry);
                scrollRetry = null;
            }
            restoreEffect = -1;
        }

        private void replaceEffect(int kind) {
            boolean first = current < 0;
            rememberEffectScroll();
            cancelEffectScrollRestore();
            current = kind;
            OriGramSnowEngine.rememberWeatherTab(kind);
            if (kind != COMMON) selectedEffect = kind;
            rainRefresh = null;
            weatherDependencies.clear();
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
            arrangeWeatherControls(content, kind);
            applyWeatherControlSpacing(content);
            applyWeatherControlIcons(content);
            org.telegram.ui.Components.OriGramSettingsCapsules.wrapHeadedSections(content, getResourceProvider(), WEATHER_SECTION, WEATHER_SECTION_BREAK);
            if (kind >= 0 && kind < COMMON) {
                View primary = content.findViewWithTag(primaryKey(kind));
                if (primary != null && primary.getParent() == content) {
                    org.telegram.ui.Components.OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, primary);
                }
            }
            configureWeatherDependencies(this, content, kind);
            if (chatPreview == null) {
                chatPreview = new OriGramWeatherPreview.ChatPreview(getContext(), parentLayout, getResourceProvider(),
                        selectedEffect, text("effects_preview"), text("effects_preview_hint"), text("effects_preview_lightning"));
                host.previewArea.addView(chatPreview, new FrameLayout.LayoutParams(-2, -2));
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
                restoreEffect = kind;
                scrollRestore = androidx.core.view.OneShotPreDrawListener.add(scroll, () -> {
                    scrollRestore = null;
                    if (disposed || closing || current != kind || scroll.getChildAt(0) != content) {
                        restoreEffect = -1;
                        return;
                    }
                    scroll.scrollTo(0, savedY);
                    restoreAppliedY = scroll.getScrollY();
                    // A shorter tab may still be resizing. Retry only while
                    // this exact page is present and the user has not scrolled.
                    if (restoreAppliedY == savedY) {
                        restoreEffect = -1;
                    } else {
                        scrollRetry = () -> {
                            scrollRetry = null;
                            restoreEffect = -1;
                            if (!disposed && !closing && current == kind && scroll.getChildAt(0) == content
                                    && scroll.getScrollY() == restoreAppliedY) scroll.scrollTo(0, savedY);
                        };
                        scroll.postDelayed(scrollRetry, OriGramSheetMotion.HEIGHT_DURATION + 32L);
                    }
                });
            }
        }

        void fadeIntoLivePreview() {
            if (weatherScreenFade != null) return;
            if (closing || disposed) return;
            OriGramSnowEngine.setEditorDecorationPanel(this);
            final ValueAnimator fade = ValueAnimator.ofFloat(1f, 0f);
            weatherScreenFade = fade;
            fade.setDuration(300L);
            fade.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            fade.addUpdateListener(animation -> OriGramSnowEngine.setEditorScreenAlpha((float) animation.getAnimatedValue()));
            fade.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (weatherScreenFade != fade) return;
                    weatherScreenFade = null;
                    if (!disposed && !closing && effectsPanel == EffectsPanel.this) {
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
            if (chatPreview != null) chatPreview.setLive(enabled, enabled ? this : null);
            if (!enabled) OriGramSnowEngine.setEditorDecorationPanel(null);
        }

        void dispose() {
            if (disposed) return;
            setLivePreview(false);
            if (chatPreview != null && chatPreview.getParent() instanceof ViewGroup)
                ((ViewGroup) chatPreview.getParent()).removeView(chatPreview);
            disposed = true;
            pendingEffect = -1;
            cancelBodyMorph();
            OriGramPreviewEditor.resetPage(scroll);
            titleMotion.cancel(headerTitle);
            if (tabColorAnimator != null) { tabColorAnimator.cancel(); tabColorAnimator = null; }
            rememberEffectScroll();
            cancelEffectScrollRestore();
            if (listening) OriGramFloodEngine.removeStateListener(floodListener);
            listening = false;
            rainRefresh = null;
        }
    }

    /** A stationary, feathered viewport; the two title runs slide through it at full opacity. */
    private static final Object WEATHER_SECTION = new Object();
    private static final Object WEATHER_SECTION_BREAK = new Object();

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
        if (key.contains("_target_")) return R.drawable.ori_native_weather_targets;
        if (key.startsWith("weather_haptic_")) return R.drawable.ori_native_weather_haptics;
        if (key.startsWith("weather_audio_")) return R.drawable.settings_sounds;
        switch (key) {
            case "native_holiday_snow":
            case "snow_fall": return R.drawable.ori_trial_snow;
            case "native_holiday_fireworks": return R.drawable.ori_native_fireworks;
            case "native_holiday_hat": return R.drawable.newyear;
            case "native_holiday_drawer_newyear": return R.drawable.msg_groups_ny;
            case "native_holiday_drawer_valentine": return R.drawable.msg_groups_14;
            case "native_holiday_drawer_halloween": return R.drawable.msg_groups_hw;
            case "flood_rain_enabled": case "flood_glass_drops": return R.drawable.ori_native_rain;
            case "weather_storm": return R.drawable.ori_native_storm;
            case "weather_frost": return R.drawable.ori_native_frost;
            case "weather_leaves": return R.drawable.ori_trial_leaf;
            case "weather_fog": return R.drawable.ori_native_fog;
            case "snow_caps": return R.drawable.ori_native_snow_cap;
            case "flood_accumulate": return R.drawable.ori_native_water_level;
            case "leaf_accumulate": return R.drawable.ori_trial_leaf;
            case "snow_posts": case "snow_messages": case "snow_fall_over_messages": return R.drawable.msg_msgbubble;
            case "weather_placement": case "native_snow_placement": case "native_fireworks_placement":
            case "weather_over_interface": return R.drawable.ori_native_weather_targets;
            case "weather_over_media": return R.drawable.msg_photos;
            case "snow_regrow_caps": case "fog_restore": return R.drawable.msg_reset;
            case "snow_particle_type": return R.drawable.ori_native_snow_types;
            case "snow_palette": return R.drawable.msg_palette;
            case "leaf_types": return R.drawable.ori_native_leaf_types;
            case "storm_scorch_style": case "leaf_palette": case "fog_style": return R.drawable.msg_palette;
            case "snow_intensity": case "flood_intensity": case "leaf_density": case "fog_density":
                return R.drawable.ori_native_weather_density;
            case "snow_cap_growth": case "snow_fall_speed": case "fog_speed": case "snow_frame_rate": return R.drawable.msg_speed;
            case "leaf_motion": return R.drawable.ori_native_phone_tilt;
            case "flood_shake_action": case "snow_shake_caps": return R.drawable.ori_native_phone_shake;
            case "flood_flip_action": return R.drawable.ori_native_phone_flip;
            case "storm_scorch_size": case "leaf_size": return R.drawable.ori_native_resize;
            case "snow_gesture_strength": return R.drawable.msg_speed;
            case "storm_scorch_duration": case "frost_duration": case "fog_shake_time": case "storm_frequency": return R.drawable.msg_stories_timer;
            case "flood_water_level": case "flood_max_level": return R.drawable.ori_native_water_level;
            case "flood_refraction": return R.drawable.ori_native_refraction;
            case "weather_wipe_area": return R.drawable.ori_native_wipe;
            case "frost_break_mode": case "frost_break_area": return R.drawable.ori_native_ice_break;
            case "storm_burn_ui": return R.drawable.ori_native_flame;
            case "storm_brightness": return R.drawable.msg_brightness_high;
            case "leaf_opacity": return R.drawable.ori_native_opacity;
            case "frost_maximum": return R.drawable.ori_native_frost;
            case "flood_rubber_duck": return R.drawable.ori_native_duck;
            case "fireworks_enabled": return R.drawable.ori_native_fireworks;
            case "fireworks_auto": case "fireworks_frequency": return R.drawable.msg_stories_timer;
            case "fireworks_shake": return R.drawable.ori_native_phone_shake;
            case "fireworks_over_messages": return R.drawable.msg_msgbubble;
            case "fireworks_over_media": return R.drawable.msg_photos;
            case "fireworks_density": case "fireworks_volley": return R.drawable.ori_native_weather_density;
            case "fireworks_size": return R.drawable.ori_native_resize;
            case "fireworks_opacity": return R.drawable.ori_native_opacity;
            case "fireworks_palette": return R.drawable.msg_palette;
            case "garland_enabled": return R.drawable.ori_trial_garland;
            case "garland_palette": case "pine_palette": return R.drawable.msg_palette;
            case "pine_enabled": return R.drawable.ori_native_pine;
            case "snow_targets": case "pine_placement": case "garland_placement": return R.drawable.ori_native_weather_targets;
            case "garland_density": case "pine_density": return R.drawable.ori_native_weather_density;
            case "pine_wrap": case "garland_wrap": return R.drawable.ori_native_weather_targets;
            default: return 0;
        }
    }

    private void applyWeatherControlIcons(View view) {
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
                    } else if ("fireworks_frequency".equals(key)) {
                        dropdown.setChoiceAccents(.08f, .50f, 1f);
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

    /** Consecutive short controls share a row; narrow screens and large fonts stay vertical. */
    private void compactWeatherRow(LinearLayout parent, String... keys) {
        android.content.res.Configuration config = parent.getResources().getConfiguration();
        if (config.fontScale > 1.2f || config.screenWidthDp < (keys.length == 3 ? 440 : 340)) return;
        View[] controls = new View[keys.length];
        int index = -1;
        for (int i = 0; i < keys.length; i++) {
            controls[i] = parent.findViewWithTag(keys[i]);
            if (controls[i] == null || controls[i].getParent() != parent) return;
            if (i == 0) index = parent.indexOfChild(controls[i]);
            else if (parent.indexOfChild(controls[i]) != index + i) return;
        }
        LinearLayout row = new LinearLayout(parent.getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setBaselineAligned(false);
        for (View control : controls) {
            parent.removeView(control);
            if (control instanceof OriGramDropdown) ((OriGramDropdown) control).setCompact(true);
            if (control instanceof OriGramCapsuleSlider) ((OriGramCapsuleSlider) control).setCompact(true);
            if (control instanceof OriGramToggleButton) ((OriGramToggleButton) control).setMaxLines(4);
            row.addView(control, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        parent.addView(row, index, new LinearLayout.LayoutParams(-1, -2));
    }

    private void arrangeWeatherControls(LinearLayout content, int kind) {
        switch (kind) {
            case 0:
                compactWeatherRow(content, "snow_particle_type", "snow_palette");
                compactWeatherRow(content, "snow_gesture_strength", "snow_fall_speed");
                break;
            case 1:
                compactWeatherRow(content, "flood_max_level", "flood_water_level");
                compactWeatherRow(content, "flood_rubber_duck", "flood_refraction");
                compactWeatherRow(content, "flood_shake_action", "flood_flip_action");
                break;
            case 2:
                compactWeatherRow(content, "storm_scorch_size", "storm_scorch_duration");
                break;
            case 3:
                compactWeatherRow(content, "frost_duration", "frost_maximum");
                compactWeatherRow(content, "weather_wipe_area", "frost_break_area");
                break;
            case 4:
                compactWeatherRow(content, "leaf_types", "leaf_palette");
                compactWeatherRow(content, "leaf_size", "leaf_opacity");
                break;
            case 5:
                compactWeatherRow(content, "weather_placement", "fog_style");
                compactWeatherRow(content, "fog_density", "fog_speed");
                compactWeatherRow(content, "weather_wipe_area", "fog_shake_time");
                break;
            case COMMON:
                compactWeatherRow(content, "fireworks_frequency", "fireworks_palette");
                compactWeatherRow(content, "native_holiday_drawer_newyear", "native_holiday_drawer_valentine", "native_holiday_drawer_halloween");
                compactWeatherRow(content, "native_holiday_drawer_newyear", "native_holiday_drawer_valentine");
                break;
        }
    }

    private LinearLayout weatherGroup(View control) {
        if (control == null) return null;
        for (android.view.ViewParent parent = control.getParent(); parent instanceof View; parent = parent.getParent()) {
            if (parent instanceof org.telegram.ui.Components.OriGramSettingsCapsules.Group) return (LinearLayout) parent;
        }
        return null;
    }

    private View directWeatherRow(LinearLayout parent, View control) {
        if (control == null) return null;
        while (control.getParent() instanceof View && control.getParent() != parent) {
            control = (View) control.getParent();
        }
        return control.getParent() == parent ? control : null;
    }

    private void bindWeatherRows(EffectsPanel owner, LinearLayout parent, View anchor, int end,
                                 java.util.function.BooleanSupplier enabled) {
        if (parent == null || anchor == null) return;
        int start = parent.indexOfChild(anchor) + 1;
        if (start <= 0 || start >= end || end > parent.getChildCount()) return;
        View[] children = new View[end - start];
        for (int i = 0; i < children.length; i++) children[i] = parent.getChildAt(start + i);
        org.telegram.ui.Components.OriGramSettingsCapsules.Dependency dependency =
                org.telegram.ui.Components.OriGramSettingsCapsules.dependentRows(parent, anchor, false, children);
        dependency.setExpanded(enabled.getAsBoolean(), false);
        owner.weatherDependencies.add(() -> dependency.setExpanded(enabled.getAsBoolean(), true));
    }

    private void bindWeatherGroup(EffectsPanel owner, LinearLayout content, String parentKey, String lastKey,
                                  java.util.function.BooleanSupplier enabled) {
        View control = content.findViewWithTag(parentKey);
        LinearLayout group = weatherGroup(control);
        if (group == null) return;
        View anchor = directWeatherRow(group, control);
        View last = lastKey == null ? null : directWeatherRow(group, content.findViewWithTag(lastKey));
        if (lastKey != null && last == null) return;
        bindWeatherRows(owner, group, anchor, last == null ? group.getChildCount() : group.indexOfChild(last) + 1, enabled);
    }

    private void configureWeatherDependencies(EffectsPanel owner, LinearLayout content, int kind) {
        if (kind == COMMON) {
            bindWeatherGroup(owner, content, "garland_enabled", null, OriGramSnowEngine::garlandEnabled);
            bindWeatherGroup(owner, content, "pine_enabled", null, OriGramSnowEngine::pineEnabled);
            bindWeatherGroup(owner, content, "fireworks_enabled", null, OriGramFireworksEngine::enabled);
            bindWeatherGroup(owner, content, "native_holiday_snow", "native_snow_placement",
                    () -> OriGramNativeHolidayEffects.getMode(OriGramNativeHolidayEffects.SNOW) != OriGramNativeHolidayEffects.OFF);
            bindWeatherGroup(owner, content, "native_holiday_fireworks", "native_fireworks_placement",
                    () -> OriGramNativeHolidayEffects.getMode(OriGramNativeHolidayEffects.FIREWORKS) != OriGramNativeHolidayEffects.OFF);
            return;
        }
        if (kind == 0) {
            // Falling snow and accumulation are independent effects; keep their master switches accessible.
            bindWeatherGroup(owner, content, "snow_caps", null,
                    () -> OriGramSnowEngine.getOption(2) || OriGramSnowEngine.getOption(3));
            LinearLayout accumulation = weatherGroup(content.findViewWithTag("snow_caps"));
            if (accumulation != null && accumulation.getParent() == content) {
                content.removeView(accumulation);
                content.addView(accumulation, 0, accumulation.getLayoutParams());
            }
        } else if (kind == 1) {
            bindWeatherGroup(owner, content, "flood_accumulate", null, () -> OriGramFloodEngine.getOption(4));
        } else if (kind == 2) {
            bindWeatherGroup(owner, content, "storm_burn_ui", "storm_scorch_style", () -> OriGramStormEngine.getOption(4));
        }
        View primary = directWeatherRow(content, content.findViewWithTag(primaryKey(kind)));
        bindWeatherRows(owner, content, primary, content.getChildCount(), () -> effectEnabled(kind));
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

    private void addWeatherPlacement(Context context, LinearLayout panel, int effect) {
        addWeatherPlacement(context, panel, effect, "weather_placement");
    }

    private void addWeatherPlacement(Context context, LinearLayout panel, int effect, String label) {
        addSelector(context, panel, label, new String[]{
                text("weather_chat_behind"), text("weather_chat_front"),
                text("weather_everywhere_behind"), text("weather_everywhere_front")
        }, () -> OriGramSnowEngine.getPlacement(effect),
                mode -> OriGramSnowEngine.setPlacement(effect, mode));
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
                i -> get.getAsInt() == i, i -> {
                    set.accept(i);
                    refreshEffectTabs();
                }, false, null);
        selector.setStandaloneOverlay(effectsPanel.overlay);
        selector.setTag(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(selector, lp);
        return selector;
    }

    private OriGramDropdown addColorSelector(Context context,LinearLayout panel,String label,String key,int defaultIndex,int accentIndex,
                                           java.util.function.IntConsumer set){
        String[] choices={text("decor_color_default"),text("garland_accent"),text("decor_custom_color")};
        final OriGramDropdown[] holder=new OriGramDropdown[1];
        holder[0]=addSelector(context,panel,label,choices,
                () -> OriGramDecorColors.mode(key),
                i -> {
                    if(i==OriGramDecorColors.CUSTOM){
                        android.view.View anchor=holder[0];
                        anchor.post(()->{if(anchor.isAttachedToWindow())OriGramDecorColorSheet.show(context,getResourceProvider(),key,color->{
                            if(color==OriGramDecorColors.APPLY_ALL_SAVED)OriGramDecorColors.applyAllSaved(key);
                            else OriGramDecorColors.apply(key,color);
                            set.accept(accentIndex);holder[0].refresh();
                        });});
                    }else if(i==OriGramDecorColors.DEFAULT){OriGramDecorColors.useDefault(key);set.accept(defaultIndex);}
                    else{OriGramDecorColors.useAccent(key);set.accept(accentIndex);}
                });
        return holder[0];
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
        columns.setTag(WEATHER_SECTION_BREAK);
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
            refreshEffectTabs();
        });
        section(context, pineColumn, "pine_enabled");
        OriGramToggleButton pine = new OriGramToggleButton(context, getResourceProvider(), text("pine_enabled"));
        pine.setTag("pine_enabled");
        pine.setChecked(OriGramSnowEngine.pineEnabled());
        placeToggle(pineColumn, pine);
        pine.setOnClickListener(v -> {
            OriGramSnowEngine.setPineEnabled(!OriGramSnowEngine.pineEnabled());
            pine.setChecked(OriGramSnowEngine.pineEnabled());
            refreshEffectTabs();
        });
        OriGramDropdown garlandTargets = addDecorTargets(context, lightsColumn, "garland_placement", OriGramSnowEngine::getGarlandPlacement, OriGramSnowEngine::setGarlandPlacement);
        OriGramDropdown pineTargets = addDecorTargets(context, pineColumn, "pine_placement", OriGramSnowEngine::getPinePlacement, OriGramSnowEngine::setPinePlacement);
        OriGramDropdown garlandWrap = addSelector(context, lightsColumn, "garland_wrap",
                new String[]{text("decor_top"), text("decor_around")}, OriGramSnowEngine::getGarlandWrap, OriGramSnowEngine::setGarlandWrap);
        OriGramDropdown pineWrap = addSelector(context, pineColumn, "pine_wrap",
                new String[]{text("decor_top"), text("decor_around")}, OriGramSnowEngine::getPineWrap, OriGramSnowEngine::setPineWrap);
        OriGramDropdown palette = addColorSelector(context, lightsColumn, "garland_palette",OriGramDecorColors.GARLAND,2,1, OriGramSnowEngine::setGarlandPalette);
        OriGramDropdown pinePalette = addColorSelector(context, pineColumn, "pine_palette",OriGramDecorColors.PINE,0,6, OriGramSnowEngine::setPinePalette);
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
        buildFireworksPanel(context,panel);
        buildNativeHolidayPanel(context,panel);
    }

    private void buildNativeHolidayPanel(Context context, LinearLayout panel) {
        section(context, panel, "native_holiday_effects");
        String[] choices = {text("native_holiday_seasonal"), text("native_holiday_always"), text("native_holiday_off")};
        String[] labels = {"native_holiday_snow", "native_holiday_fireworks", "native_holiday_hat", "native_holiday_drawer_newyear", "native_holiday_drawer_valentine", "native_holiday_drawer_halloween"};
        for (int i = 0; i < labels.length; i++) {
            final int effect = i;
            addSelector(context, panel, labels[i], choices,
                    () -> OriGramNativeHolidayEffects.getMode(effect),
                    mode -> OriGramNativeHolidayEffects.setMode(effect, mode));
            if (effect == OriGramNativeHolidayEffects.SNOW)
                addWeatherPlacement(context, panel, OriGramSnowEngine.NATIVE_SNOW, "native_snow_placement");
            else if (effect == OriGramNativeHolidayEffects.FIREWORKS)
                addWeatherPlacement(context, panel, OriGramSnowEngine.NATIVE_FIREWORKS, "native_fireworks_placement");
        }
    }

    private void buildFireworksPanel(Context context, LinearLayout panel) {
        section(context,panel,"fireworks_enabled");
        OriGramToggleButton enabled=addFireworksToggle(context,panel,"fireworks_auto",OriGramFireworksEngine::enabled,
                v -> OriGramFireworksEngine.setOption(0,v));
        enabled.setTag("fireworks_enabled");
        addWeatherPlacement(context, panel, OriGramSnowEngine.FIREWORKS);
        addSelector(context,panel,"fireworks_frequency",
                new String[]{text("storm_rare"),text("fireworks_medium"),text("storm_frequent")},
                OriGramFireworksEngine::getFrequency,OriGramFireworksEngine::setFrequency);
        addColorSelector(context,panel,"fireworks_palette",OriGramDecorColors.FIREWORKS,3,3,v -> OriGramFireworksEngine.setValue(5,v));
    }

    private OriGramToggleButton addFireworksToggle(Context context,LinearLayout panel,String key,
                                    java.util.function.BooleanSupplier get,java.util.function.Consumer<Boolean> set) {
        OriGramToggleButton button=new OriGramToggleButton(context,getResourceProvider(),text(key));
        button.setTag(key);button.setChecked(get.getAsBoolean());
        button.setOnClickListener(v -> {set.accept(!get.getAsBoolean());button.setChecked(get.getAsBoolean());refreshEffectTabs();});
        placeToggle(panel,button);
        return button;
    }

    private static final String[] DECOR_TARGET_LABELS = {"decor_avatars", "pine_round", "pine_capsules", "decor_content"};
    private static final int[] DECOR_TARGET_BITS = {OriGramSnowEngine.DECOR_AVATARS, OriGramSnowEngine.DECOR_ROUND, OriGramSnowEngine.DECOR_CAPSULES, OriGramSnowEngine.DECOR_CONTENT};

    private OriGramDropdown addDecorTargets(Context context, LinearLayout column, String key,
                                  java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        // Snow only collects on round controls and capsules; festive trim also supports content.
        final boolean snow = "snow_targets".equals(key);
        final int offset = snow ? 1 : 0;
        String[] choices = new String[snow ? 2 : DECOR_TARGET_LABELS.length];
        for (int i = 0; i < choices.length; i++) choices[i] = text(DECOR_TARGET_LABELS[i + offset]);
        OriGramDropdown dropdown = new OriGramDropdown(context, getResourceProvider(), text("pine_placement"), choices,
                i -> (get.getAsInt() & DECOR_TARGET_BITS[i + offset]) != 0,
                i -> set.accept(get.getAsInt() ^ DECOR_TARGET_BITS[i + offset]), true, null);
        dropdown.setStandaloneOverlay(effectsPanel.overlay);
        dropdown.setTag(key);
        dropdown.setAccentBySelectedFraction(true);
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
        addWeatherPlacement(context, panel, OriGramSnowEngine.FOG);
        addColorSelector(context, panel, "fog_style",OriGramDecorColors.FOG,0,3, OriGramFogEngine::setStyle);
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
            refreshEffectTabs();
        });
        placeToggle(panel, button);
    }

    private void buildLeafPanel(Context context, LinearLayout panel) {
        addLeafToggle(context, panel, "weather_leaves", 0);
        section(context, panel, "effects_display");
        String[] types = {text("leaf_maple"), text("leaf_oak"), text("leaf_birch"), text("leaf_ginkgo"),
                text("leaf_sakura"), text("leaf_willow")};
        OriGramDropdown leafTypes = new OriGramDropdown(context, getResourceProvider(), text("leaf_types"), types,
                OriGramLeafEngine::hasType, OriGramLeafEngine::toggleType, true, null);
        leafTypes.setStandaloneOverlay(effectsPanel.overlay);
        leafTypes.setTag("leaf_types");
        LinearLayout.LayoutParams typesParams = new LinearLayout.LayoutParams(-1, -2);
        panel.addView(leafTypes, typesParams);
        addColorSelector(context, panel, "leaf_palette",OriGramDecorColors.LEAVES,3,4, OriGramLeafEngine::setPalette);
        addWeatherPlacement(context, panel, OriGramSnowEngine.LEAVES);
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
        addWeatherPlacement(context, panel, OriGramSnowEngine.FROST);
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
        addWeatherPlacement(context, panel, OriGramSnowEngine.STORM);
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
                refreshEffectTabs();
            });
            cells[i] = cell;
        }
        placeToggle(panel, cells[0]);
        if (rain) {
            section(context, panel, "effects_display");
            addWeatherPlacement(context, panel, OriGramSnowEngine.RAIN);
            section(context, panel, "effects_physics");
        } else {
            section(context, panel, "effects_accumulation");
            LinearLayout accumulation = pair(context, panel);
            placeToggle(accumulation, cells[1]);
            placeToggle(accumulation, cells[2]);
            addDecorTargets(context, panel, "snow_targets", OriGramSnowEngine::getSnowTargets, OriGramSnowEngine::setSnowTargets);
            placeToggle(panel, cells[7]);
            OriGramCapsuleSlider growth = new OriGramCapsuleSlider(context, getResourceProvider(), text("snow_cap_growth"),
                    n -> n + "%", OriGramSnowEngine::setCapGrowthSpeed, true, true);
            growth.setTag("snow_cap_growth");
            growth.setState(1, 100, OriGramSnowEngine.getCapGrowthSpeed());
            LinearLayout.LayoutParams growthParams = new LinearLayout.LayoutParams(-1, -2);
            panel.addView(growth, growthParams);
            section(context, panel, "effects_display");
            addWeatherPlacement(context, panel, OriGramSnowEngine.SNOW);
            addSelector(context, panel, "snow_particle_type",
                    new String[]{text("snow_type_circles"), text("snow_type_flakes"), text("snow_type_fireflies")},
                    OriGramSnowEngine::getParticleType, OriGramSnowEngine::setParticleType);
            addColorSelector(context,panel,"snow_palette",OriGramDecorColors.SNOW,0,1, v -> OriGramSnowEngine.setAccentSnow(v==1));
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
            panel.addView(intensity, new LinearLayout.LayoutParams(-1, -2));
            section(context, panel, "effects_accumulation");
            placeToggle(panel, cells[1]);
            for (OriGramCapsuleSlider slider : new OriGramCapsuleSlider[]{max, water}) {
                panel.addView(slider, new LinearLayout.LayoutParams(-1, -2));
            }
            placeToggle(panel, cells[3]);
            placeToggle(panel, cells[4]);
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
        if (kind == 0 && "snow_targets".equals(key)) { OriGramSnowEngine.setSnowTargets(OriGramSnowEngine.SNOW_TARGETS_ALL); return; }
        if (key == null) return;
        if (kind >= 0 && kind < COMMON) {
            int[] effects={OriGramSnowEngine.SNOW,OriGramSnowEngine.RAIN,OriGramSnowEngine.STORM,OriGramSnowEngine.FROST,OriGramSnowEngine.LEAVES,OriGramSnowEngine.FOG};
            if ("weather_placement".equals(key) || "weather_over_interface".equals(key)) {
                OriGramSnowEngine.resetPlacement(effects[kind]); return;
            }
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
                    case "snow_palette": OriGramDecorColors.useDefault(OriGramDecorColors.SNOW); OriGramSnowEngine.setAccentSnow(false); break;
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
                    case "leaf_palette": OriGramDecorColors.useDefault(OriGramDecorColors.LEAVES); OriGramLeafEngine.setPalette(3); break;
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
                if("fog_style".equals(key)) {OriGramDecorColors.useDefault(OriGramDecorColors.FOG); OriGramFogEngine.setStyle(0);}
                if("fog_shake_time".equals(key)) OriGramFogEngine.setShakeSeconds(5);
                break;
            case COMMON:
                String[] nativeKeys={"native_holiday_snow", "native_holiday_fireworks", "native_holiday_hat", "native_holiday_drawer_newyear", "native_holiday_drawer_valentine", "native_holiday_drawer_halloween"};
                for(int i=0;i<nativeKeys.length;i++) if(nativeKeys[i].equals(key)) { OriGramNativeHolidayEffects.setMode(i, OriGramNativeHolidayEffects.SEASONAL); return; }
                String[] fireOptions={"fireworks_enabled"};
                for(int i=0;i<fireOptions.length;i++)if(fireOptions[i].equals(key)){OriGramFireworksEngine.resetOption(i);return;}
                if("fireworks_frequency".equals(key)){OriGramFireworksEngine.setFrequency(OriGramFireworksEngine.MEDIUM);return;}
                if("fireworks_palette".equals(key)){OriGramDecorColors.useDefault(OriGramDecorColors.FIREWORKS);return;}
                if("weather_placement".equals(key) || "weather_over_interface".equals(key)) OriGramSnowEngine.resetPlacement(OriGramSnowEngine.FIREWORKS);
                if("native_snow_placement".equals(key)) OriGramSnowEngine.resetPlacement(OriGramSnowEngine.NATIVE_SNOW);
                if("native_fireworks_placement".equals(key)) OriGramSnowEngine.resetPlacement(OriGramSnowEngine.NATIVE_FIREWORKS);
                if("fireworks_over_messages".equals(key))OriGramSnowEngine.setOverMessages(OriGramSnowEngine.FIREWORKS,false);
                if("fireworks_over_media".equals(key))OriGramSnowEngine.setOverMedia(OriGramSnowEngine.FIREWORKS,false);
                if("snow_frame_rate".equals(key)) OriGramSnowEngine.setFrameRateMode(1);
                if("garland_enabled".equals(key)) OriGramSnowEngine.setGarlandEnabled(false);
                if("garland_palette".equals(key)) {OriGramDecorColors.useDefault(OriGramDecorColors.GARLAND); OriGramSnowEngine.setGarlandPalette(2);}
                if("pine_enabled".equals(key)) OriGramSnowEngine.setPineEnabled(false);
                if("pine_palette".equals(key)) {OriGramDecorColors.useDefault(OriGramDecorColors.PINE); OriGramSnowEngine.setPinePalette(0);}
                if("pine_placement".equals(key)) OriGramSnowEngine.setPinePlacement(OriGramSnowEngine.FESTIVE_ALL & ~OriGramSnowEngine.DECOR_AVATARS);
                if("garland_density".equals(key)) OriGramSnowEngine.setGarlandDensity(100);
                if("pine_density".equals(key)) OriGramSnowEngine.setPineDensity(130);
                if("pine_wrap".equals(key)) OriGramSnowEngine.setPineWrap(0);
                if("garland_wrap".equals(key)) OriGramSnowEngine.setGarlandWrap(0);
                if("garland_placement".equals(key)) OriGramSnowEngine.setGarlandPlacement(OriGramSnowEngine.FESTIVE_ALL & ~OriGramSnowEngine.DECOR_AVATARS);
                break;
        }
    }

    private static void resetTabSettings(int kind) {
        String[][] keys={
            {"leaf_motion","flood_shake_action","snow_particle_type","snow_palette","snow_targets","snow_cap_growth","snow_intensity","snow_gesture_strength","snow_fall_speed","weather_audio_snow","weather_haptic_snow"},
            {"leaf_motion","flood_intensity","flood_max_level","flood_water_level","flood_shake_action","flood_flip_action","weather_audio_rain","weather_audio_water","weather_audio_duck","weather_haptic_water"},
            {"weather_storm","storm_bolts","weather_over_media","storm_frequency","storm_brightness","storm_burn_ui","storm_scorch_duration","storm_scorch_size","storm_scorch_style","weather_audio_thunder","weather_haptic_thunder"},
            {"weather_frost","frost_break","frost_duration","frost_maximum","weather_wipe_area","frost_break_area","frost_break_mode","weather_audio_ice","weather_haptic_ice"},
            {"weather_leaves","leaf_accumulate","leaf_interact","weather_over_media","leaf_motion","leaf_types","leaf_palette","leaf_density","leaf_size","leaf_opacity","weather_audio_leaves","weather_haptic_leaves"},
            {"weather_fog","fog_touch","fog_scroll","weather_over_media","fog_banks","fog_density","fog_speed","fog_restore","weather_wipe_area","fog_style","fog_shake_time","weather_audio_fog","weather_haptic_fog"},
            {"weather_audio_volume","snow_frame_rate","weather_audio_underwater","garland_enabled","garland_palette","garland_density","garland_placement","pine_enabled","pine_placement","pine_palette","pine_density","pine_wrap","garland_wrap","fireworks_enabled","weather_placement","native_snow_placement","native_fireworks_placement","fireworks_frequency","fireworks_palette","native_holiday_snow","native_holiday_fireworks","native_holiday_hat","native_holiday_drawer_newyear","native_holiday_drawer_valentine","native_holiday_drawer_halloween"}
        };
        if (kind < 0 || kind >= keys.length) return;
        if (kind == 0) for(String key:SNOW_LABELS) resetSetting(kind,key);
        if (kind == 1) for(String key:FLOOD_LABELS) resetSetting(kind,key);
        for(String key:keys[kind]) resetSetting(kind,key);
        if (kind >= 0 && kind < COMMON) {
            resetSetting(kind,"weather_placement");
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
