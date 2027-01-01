package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.ActionBar.SimpleButtonMenuHost;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

/** A single centered setting that morphs into the same overlay menu as the gallery title.
 * The anchor remains measured (INVISIBLE while open), so surrounding settings never move.
 * Multiple selections stay open, single selections fold immediately. */
public final class OriGramDropdown extends OriGramPressMotion.Frame implements Theme.Colorable {
    @Override protected boolean pressWholeSurface() { return true; }

    private final Theme.ResourcesProvider provider;
    private final BottomSheet sheet;
    private final String title;
    private String[] choices;
    public void setChoices(String[] values) {
        setChoices(values, false);
    }

    /** Invalidate an open menu when its backing values change, even if labels match. */
    public void setChoices(String[] values, boolean mappingChanged) {
        if (mappingChanged || !java.util.Arrays.equals(choices, values)) {
            choices = values.clone();
            releaseHost();
        }
        refresh();
    }
    public void setDisplayedValue(String value) {
        valueView.setValue(value, 0, true);
        setContentDescription(title + ": " + value);
    }
    private final IntPredicate selected;
    private final IntConsumer choose;
    private final boolean multiple;
    private boolean showChoiceChecks;
    private String leftColumnTitle, rightColumnTitle;
    private int choiceColumnSplit = -1;

    /** Two independently selected sets in one stationary, two-column popup. */
    public void setChoiceColumns(String left, String right, int split) {
        leftColumnTitle = left;
        rightColumnTitle = right;
        choiceColumnSplit = split;
        releaseHost();
    }

    private LinearLayout choiceColumn(String heading) {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        TextView label = OriGramSettingsCapsules.heading(getContext(), provider, heading);
        label.setTextColor(OriGramSettingsCapsules.secondaryTextColor(
                Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, provider),
                Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, provider)));
        label.setPadding(dp(4), dp(6), dp(4), dp(6));
        label.setClickable(false);
        label.setFocusable(false);
        column.addView(label, new LinearLayout.LayoutParams(-1, -2));
        return column;
    }

    /** Optional visible checkmarks for a multi-select whose choices need explicit state. */
    public void setShowChoiceChecks(boolean show) {
        if (showChoiceChecks == show) return;
        showChoiceChecks = show;
        releaseHost();
    }
    private final LinearLayout labels;
    private final TextView titleView;
    private final OriGramValueText valueView;
    private final View arrow, leftArrow;
    private SimpleButtonMenuHost host;
    private SimpleActionBarMenuOverlay hostOverlay;
    private SimpleActionBarMenuOverlay standaloneOverlay;

    private void releaseHost() {
        SimpleButtonMenuHost previousHost = host;
        SimpleActionBarMenuOverlay previousOverlay = hostOverlay;
        host = null;
        hostOverlay = null;
        if (previousHost != null && previousOverlay != null) {
            previousOverlay.releaseMenuHost(previousHost);
        }
    }

    public void setStandaloneOverlay(SimpleActionBarMenuOverlay overlay) {
        if (standaloneOverlay == overlay) return;
        // A retained/recycled control may have moved to another fragment root.
        if (sheet == null) releaseHost();
        standaloneOverlay = overlay;
    }
    private static final int MENU_MIN_WIDTH_DP = 144;
    private static final int MENU_MAX_WIDTH_DP = 336;
    private static final int MENU_COLUMNS_MAX_WIDTH_DP = 480;
    private int menuMaxHeightDp = 0;
    public void setMenuMaxHeightDp(int value) { menuMaxHeightDp = Math.max(0, value); }
    private boolean accentForActiveAction;
    private boolean accentBySelectedFraction;
    private float accentProgress, accentTarget;
    private android.animation.ValueAnimator accentAnimator;
    private float[] choiceAccents;
    private int[] choiceIcons;
    private int[] choiceColors;
    private java.util.function.IntFunction<String> multipleSummary;
    private java.util.function.Consumer<ActionBarPopupWindow.ActionBarPopupWindowLayout> customPopup;
    private java.util.function.Supplier<String> customSummary;

    /** A compact editor can reuse the same stationary anchor and overlay morph. */
    public void setCustomPopup(java.util.function.Consumer<ActionBarPopupWindow.ActionBarPopupWindowLayout> builder,
                               java.util.function.Supplier<String> summary) {
        releaseHost();
        customPopup = builder;
        customSummary = summary;
        refresh();
    }

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    public OriGramDropdown(Context context, Theme.ResourcesProvider provider, String title, String[] choices,
                           IntPredicate selected, IntConsumer choose, boolean multiple, BottomSheet sheet) {
        super(context);
        this.provider = provider;
        this.title = title;
        this.choices = choices.clone();
        this.selected = selected;
        this.choose = choose;
        this.multiple = multiple;
        this.sheet = sheet;

        setMinimumHeight(dp(OriGramSettingsCapsules.DROPDOWN_MIN_HEIGHT_DP));
        setClickable(true);
        setFocusable(true);
        labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setGravity(Gravity.CENTER);
        int side = dp(OriGramSettingsCapsules.MARKED_CONTROL_SIDE_PADDING_DP);
        labels.setPadding(side, dp(6), side, dp(6));
        titleView = label(context, OriGramSettingsCapsules.CONTROL_TITLE_SP, true);
        titleView.setText(title);
        valueView = new OriGramValueText(context);
        valueView.setGravity(Gravity.CENTER);
        valueView.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        valueView.setSingleLine(true);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
        labels.addView(valueView, new LinearLayout.LayoutParams(-1, -2));
        addView(labels, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        arrow = createArrow(context);
        leftArrow = createArrow(context);
        FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        arrowParams.rightMargin = dp(10);
        addView(arrow, arrowParams);
        FrameLayout.LayoutParams leftArrowParams = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        leftArrowParams.leftMargin = dp(10);
        addView(leftArrow, leftArrowParams);
        labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        leftArrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setOnClickListener(v -> open());
        updateColors();
        refresh();
    }

    TextView[] morphLabels() { return new TextView[]{titleView, valueView}; }

    private View createArrow(Context context) {
        return new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            @Override protected void onDraw(Canvas canvas) {
                paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(
                        OriGramSettingsCapsules.secondaryTextColor(provider),
                        OriGramSettingsCapsules.selectionLabelColor(provider, true), accentProgress));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.7f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                drawChoiceIndicator(canvas, paint, path, getWidth() / 2f, getHeight() / 2f);
            }
        };

    }

    /** A selector opens an overlay, rather than expanding the surrounding layout. */
    private static void drawChoiceIndicator(Canvas canvas, Paint paint, Path path, float x, float y) {
        drawChevron(canvas, paint, path, x, y - dp(4), true);
        drawChevron(canvas, paint, path, x, y + dp(4), false);
    }

    /** Shared centered chevron; a single chevron indicates an expandable section. */
    public static void drawChevron(Canvas canvas, Paint paint, Path path, float x, float y, boolean expanded) {
        drawChevron(canvas, paint, path, x, y, expanded ? 1f : 0f);
    }

    static void drawChevron(Canvas canvas, Paint paint, Path path, float x, float y, float expansion) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.7f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        float offset = dp(2) * (1f - 2f * expansion);
        path.rewind();
        path.moveTo(x - dp(4), y - offset);
        path.lineTo(x, y + offset);
        path.lineTo(x + dp(4), y - offset);
        canvas.drawPath(path, paint);
    }

    /** Compatibility: all values now follow their title's foreground. */
    @Deprecated public void setUniformSecondaryColor(boolean enabled) {}

    public void setCompact(boolean compact) {
        int pad = dp(compact ? 23 : OriGramSettingsCapsules.MARKED_CONTROL_SIDE_PADDING_DP);
        labels.setPadding(pad, dp(6), pad, dp(6));
        for (View side : new View[]{leftArrow, arrow}) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) side.getLayoutParams();
            lp.width = dp(compact ? 18 : 24);
            if (side == leftArrow) lp.leftMargin = dp(compact ? 3 : 10);
            else lp.rightMargin = dp(compact ? 3 : 10);
            side.setLayoutParams(lp);
        }
    }

    /** For a narrow grid tile whose title is already rendered above the control. */
    public void setTileValueOnly() {
        titleView.setVisibility(GONE);
        leftArrow.setVisibility(GONE);
        labels.setPadding(dp(14), dp(3), dp(14), dp(3));
        valueView.setTextSize(11);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) arrow.getLayoutParams();
        lp.width = dp(14);
        lp.rightMargin = 0;
        arrow.setLayoutParams(lp);
        setMinimumHeight(dp(28));
    }

    public void setMultipleSummary(java.util.function.IntFunction<String> formatter) {
        multipleSummary = formatter;
        refresh();
    }

    /** Optional inline icon; the title and selected value retain their center alignment. */
    public void setLabelIcon(int resId) { OriGramInlineLabelIcon.apply(titleView, resId); }

    /** Optional native drawable per menu choice; zero leaves a text-only row. */
    /** Optional colored swatches, without replacing the standard selection animation. */
    public void setChoiceColors(int... colors) {
        if (java.util.Arrays.equals(choiceColors, colors)) return;
        choiceColors = colors == null ? null : colors.clone();
        releaseHost();
        refresh();
    }

    private CharSequence choiceLabel(int index) {
        if (choiceColors == null || index >= choiceColors.length || choiceColors[index] == 0) return choices[index];
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder("●  ").append(choices[index]);
        label.setSpan(new android.text.style.ForegroundColorSpan(choiceColors[index]), 0, 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return label;
    }

    public void setChoiceIcons(int... resources) {
        if (java.util.Arrays.equals(choiceIcons, resources)) return;
        choiceIcons = resources == null ? null : resources.clone();
        releaseHost();
    }

    private TextView label(Context context, int size, boolean bold) {
        TextView text = new TextView(context);
        text.setGravity(Gravity.CENTER);
        text.setTextSize(size);
        if (bold) text.setTypeface(AndroidUtilities.bold());
        return text;
    }

    /** Only selectors with an explicit inactive option (index zero) opt in. */
    public void setAccentForActiveAction(boolean enabled) {
        accentForActiveAction = enabled;
        refresh();
    }

    /** Optional intensity per choice; ordinary and binary selectors keep their own semantics. */
    public void setChoiceAccents(float... levels) {
        choiceAccents = levels.clone();
        refresh();
    }

    /** Opt in to a proportional accent for independent multiple-choice targets. */
    public void setAccentBySelectedFraction(boolean enabled) {
        accentBySelectedFraction = enabled;
        refresh();
    }

    /** Compatibility with older callers; all selectors now share the label-only accent. */
    @Deprecated public void setMutedAccent(boolean muted) {}

    private int baseSurface() {
        return OriGramSettingsCapsules.controlSurfaceColor(provider);
    }

    private int surface() { return baseSurface(); }

    @Override public void updateColors() {
        cancelAccentAnimation();
        accentProgress = accentTarget;
        setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), surface(),
                Theme.getColor(Theme.key_listSelector, provider), 0xff000000));
        renderColors();
    }

    private void renderColors() {
        int normal = surface();
        int titleColor = androidx.core.graphics.ColorUtils.blendARGB(
                OriGramSettingsCapsules.selectionLabelColor(provider, false),
                OriGramSettingsCapsules.selectionLabelColor(provider, true), accentProgress);
        titleView.setTextColor(titleColor);
        valueView.setTextColor(OriGramSettingsCapsules.secondaryTextColor(titleColor, normal));
        arrow.invalidate();
        leftArrow.invalidate();
    }

    @Override public void addColorKeys(HashSet<Integer> keys) {
        keys.add(Theme.key_windowBackgroundWhite);
        keys.add(Theme.key_windowBackgroundGray);
        keys.add(Theme.key_dialogBackground);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_featuredStickers_addButton);
        keys.add(Theme.key_featuredStickers_addButtonPressed);
        keys.add(Theme.key_featuredStickers_buttonText);
        keys.add(Theme.key_listSelector);
    }

    public void refresh() {
        if (customSummary != null) {
            setDisplayedValue(customSummary.get());
            return;
        }
        float nextAccent = 0f;
        StringBuilder value = new StringBuilder();
        int selectedCount = 0;
        int selectedIndex = -1;
        for (int i = 0; i < choices.length; i++) {
            if (selected.test(i)) {
                selectedCount++;
                selectedIndex = i;
                if (choiceAccents != null && i < choiceAccents.length) {
                    nextAccent = Math.max(nextAccent, Math.max(0f, Math.min(1f, choiceAccents[i])));
                } else if (accentForActiveAction && i != 0) nextAccent = 1f;
                if (value.length() > 0) value.append(", ");
                value.append(choices[i]);
            }
        }
        if (multiple && accentBySelectedFraction) {
            nextAccent = choices.length == 0 ? 0f : selectedCount / (float) choices.length;
        } else if (multiple && choiceAccents == null && !accentForActiveAction) {
            // Like a toggle: any enabled option gives the shared label accent.
            nextAccent = selectedCount > 0 ? 1f : 0f;
        }
        setAccentTarget(nextAccent);
        CharSequence text = multiple
                ? (multipleSummary != null ? multipleSummary.apply(selectedCount)
                        : LocaleController.formatString("Of", R.string.Of, selectedCount, choices.length))
                : selectedCount == 1 && choiceColors != null ? choiceLabel(selectedIndex) : value.toString();
        if (!TextUtils.equals(valueView.getText(), text)) {
            valueView.setValue(text, 0, true);
            setContentDescription(title + ": " + text);
        }
        if (multiple) {
            setContentDescription(title + ": " + text
                    + (selectedCount == 0 ? "" : ". " + value));
        }
    }

    private void cancelAccentAnimation() {
        android.animation.ValueAnimator previous = accentAnimator;
        accentAnimator = null;
        if (previous != null) previous.cancel();
    }

    private void setAccentTarget(float target) {
        if (accentTarget == target) {
            if (accentAnimator != null && (!isEnabled() || !OriGramPressMotion.canAnimate(this))) updateColors();
            return;
        }
        accentTarget = target;
        cancelAccentAnimation();
        // While the anchor is hidden the menu overlay owns its transition.
        if (!isEnabled() || !OriGramPressMotion.canAnimate(this) || accentProgress == target) {
            updateColors();
            return;
        }
        accentAnimator = OriGramPreviewTransition.stateAnimator(accentProgress, target);
        accentAnimator.addUpdateListener(a -> {
            if (accentAnimator != a) return;
            accentProgress = (Float) a.getAnimatedValue();
            renderColors();
        });
        accentAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (accentAnimator != animation) return;
                updateColors();
            }
        });
        accentAnimator.start();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && accentAnimator != null) updateColors();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && accentAnimator != null) updateColors();
    }

    @Override protected void onDetachedFromWindow() {
        releaseHost();
        updateColors();
        super.onDetachedFromWindow();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : .45f);
        if (!enabled) {
            releaseHost();
            if (accentAnimator != null) updateColors();
        }
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }

    private void updateRows(ChoiceRow[] rows) {
        for (int i = 0; i < rows.length; i++) rows[i].setChecked(selected.test(i));
    }

    private final class ChoiceRow extends OriGramPressMotion.Text {
        @Override protected boolean pressWholeSurface() { return true; }
        private android.animation.ValueAnimator selectionAnimator;
        private float selectionProgress;
        private boolean checked;
        private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path checkPath = new Path();

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!multiple || !showChoiceChecks || selectionProgress <= 0f) return;
            float x = getWidth() - dp(21), y = getHeight() / 2f;
            checkPaint.setColor(Theme.multAlpha(OriGramSettingsCapsules.selectionLabelColor(provider, true), selectionProgress));
            checkPaint.setStyle(Paint.Style.STROKE);
            checkPaint.setStrokeWidth(dp(2));
            checkPaint.setStrokeCap(Paint.Cap.ROUND);
            checkPaint.setStrokeJoin(Paint.Join.ROUND);
            checkPath.reset();
            checkPath.moveTo(x - dp(6), y);
            checkPath.lineTo(x - dp(2), y + dp(4));
            checkPath.lineTo(x + dp(6), y - dp(5));
            canvas.drawPath(checkPath, checkPaint);
        }

        ChoiceRow(Context context, String title) {
            super(context);
            setGravity(Gravity.CENTER);
            setTextSize(OriGramSettingsCapsules.CONTROL_TITLE_SP);
            setTypeface(AndroidUtilities.bold());
            setText(title);




            renderSelection();
        }

        void setChecked(boolean value) {
            if (checked == value) return;
            checked = value;
            setSelected(value);
            cancelSelectionAnimation();
            float target = value ? 1f : 0f;
            if (!OriGramPressMotion.canAnimate(this)) {
                selectionProgress = target;
                renderSelection();
                return;
            }
            selectionAnimator = OriGramPreviewTransition.stateAnimator(selectionProgress, target);
            selectionAnimator.addUpdateListener(a -> {
                if (selectionAnimator != a) return;
                selectionProgress = (Float) a.getAnimatedValue();
                renderSelection();
            });
            selectionAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (selectionAnimator == animation) selectionAnimator = null;
                }
            });
            selectionAnimator.start();
        }

        private void renderSelection() {
            setTextColor(androidx.core.graphics.ColorUtils.blendARGB(
                    Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, provider),
                    OriGramSettingsCapsules.selectionLabelColor(provider, true), selectionProgress));
            invalidate();
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(multiple && choiceColumnSplit <= 0 ? "android.widget.CheckBox" : "android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(checked);
        }

        private void cancelSelectionAnimation() {
            android.animation.ValueAnimator old = selectionAnimator;
            selectionAnimator = null;
            if (old != null) old.cancel();
        }

        private void settleSelection() {
            cancelSelectionAnimation();
            selectionProgress = checked ? 1f : 0f;
            renderSelection();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility != VISIBLE && selectionAnimator != null) settleSelection();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility != VISIBLE && selectionAnimator != null) settleSelection();
        }

        @Override protected void onDetachedFromWindow() {
            settleSelection();
            super.onDetachedFromWindow();
        }
    }

    private void drawAnchorChild(Canvas canvas, View child) {
        if (child.getVisibility() != View.VISIBLE || child.getWidth() <= 0 || child.getHeight() <= 0) return;
        int save = canvas.save();
        canvas.translate(child.getX(), child.getY());
        child.draw(canvas);
        canvas.restoreToCount(save);
    }

    /** A non-interactive section caption, not another selectable choice. */
    private TextView addPopupHeading(ActionBarPopupWindow.ActionBarPopupWindowLayout popup) {
        if (TextUtils.isEmpty(title)) return null;
        TextView heading = OriGramSettingsCapsules.heading(getContext(), provider, title);
        heading.setTypeface(android.graphics.Typeface.DEFAULT);
        heading.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        heading.setTextColor(OriGramSettingsCapsules.secondaryTextColor(
                Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, provider),
                Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, provider)));
        heading.setGravity(Gravity.CENTER);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setPadding(dp(14), dp(7), dp(14), dp(5));
        heading.setClickable(false);
        heading.setLongClickable(false);
        heading.setFocusable(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(4);
        popup.addView(heading, params);
        View divider = new View(getContext()) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float inset = dp(14), y = getHeight() / 2f;
                if (getWidth() <= inset * 2f) return;
                stylePopupDivider(paint);
                canvas.drawLine(inset, y, getWidth() - inset, y, paint);
            }
        };
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        popup.addView(divider, new LinearLayout.LayoutParams(-1, dp(7)));
        return heading;
    }

    private void stylePopupDivider(Paint paint) {
        paint.setColor(Theme.multAlpha(Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, provider), .24f));
        paint.setStrokeWidth(dp(1));
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Measure real styled labels, including replacement spans (icons), swatches and padding. */
    private static int naturalLabelWidth(TextView label) {
        if (label == null) return 0;
        return (int) Math.ceil(android.text.Layout.getDesiredWidth(label.getText(), label.getPaint()))
                + label.getCompoundPaddingLeft() + label.getCompoundPaddingRight();
    }

    /** The overlay provides the available window width on every measure. Standard
     * choices use their intrinsic content width, never the source capsule width.
     * Custom editors retain their own content measurement within the shared cap. */
    private final class ChoicePopup extends ActionBarPopupWindow.ActionBarPopupWindowLayout {
        private final boolean columns;
        private int preferredContentWidth = -1;

        ChoicePopup(boolean columns) {
            super(OriGramDropdown.this.getContext(), OriGramDropdown.this.provider);
            this.columns = columns;
        }

        void setPreferredContentWidth(int width) {
            preferredContentWidth = width;
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int cap = dp(columns || preferredContentWidth < 0
                    ? MENU_COLUMNS_MAX_WIDTH_DP : MENU_MAX_WIDTH_DP);
            if (View.MeasureSpec.getMode(widthSpec) != View.MeasureSpec.UNSPECIFIED) {
                cap = Math.min(cap, View.MeasureSpec.getSize(widthSpec));
            }
            cap = Math.max(1, cap);
            if (preferredContentWidth < 0) {
                super.onMeasure(View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST), heightSpec);
                return;
            }
            int padding = getPaddingLeft() + getPaddingRight();
            int width = Math.min(cap, Math.max(dp(MENU_MIN_WIDTH_DP), preferredContentWidth + padding));
            // Give MATCH_PARENT headings, dividers and weighted columns the same
            // bounded content width, including after a window or inset change.
            linearLayout.getLayoutParams().width = Math.max(1, width - padding);
            super.onMeasure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), heightSpec);
        }
    }

    public void open() {
        if (!isEnabled() || !isAttachedToWindow() || getWidth() <= 0) return;
        SimpleActionBarMenuOverlay overlay = sheet == null ? standaloneOverlay : sheet.getSimpleMenuOverlay();
        if (overlay == null || overlay.getVisibility() == View.VISIBLE && overlay.isOpened()) return;
        if (hostOverlay != overlay) releaseHost();
        if (host == null) {
            host = new SimpleButtonMenuHost(overlay, sheet == null ? null : sheet.getSimpleMenuGlass(), provider) {
                @Override public org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable createMenuGlass(View owner) {
                    return sheet == null ? null : super.createMenuGlass(owner);
                }
                @Override public void setMenuGlassFrostedProgress(float progress) {
                    if (sheet != null) super.setMenuGlassFrostedProgress(progress);
                }
                @Override public int getMenuMaxHeight() { return menuMaxHeightDp > 0 ? dp(menuMaxHeightDp) : 0; }
                @Override public boolean isMenuCentered() { return true; }
                @Override public boolean isMenuContentFadeByShape() { return true; }
                @Override public float getMenuAnchorCornerRadius() { return dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP); }
                @Override public int getMenuAnchorTint() { return surface(); }
                @Override public View getMenuView() { return OriGramDropdown.this; }
                @Override public void drawMenuAnchor(Canvas canvas, View anchor) {
                    // The overlay owns the surface and fade. Include the two side
                    // indicators in that same transition, not just the labels.
                    drawAnchorChild(canvas, labels);
                    drawAnchorChild(canvas, leftArrow);
                    drawAnchorChild(canvas, arrow);
                }
                @Override public boolean hasGlassUnderMenu(org.telegram.ui.ActionBar.ActionBarMenuItem item) { return false; }
                @Override public boolean getMenuItemGlassRect(org.telegram.ui.ActionBar.ActionBarMenuItem item, RectF out) {
                    out.set(0, 0, OriGramDropdown.this.getWidth(), OriGramDropdown.this.getHeight());
                    return true;
                }
            };
            host.setButton(this);
            hostOverlay = overlay;
        }
        final boolean columns = choiceColumnSplit > 0 && choiceColumnSplit < choices.length;
        ChoicePopup popup = new ChoicePopup(columns);
        final SimpleButtonMenuHost menuHost = host;
        TextView heading = addPopupHeading(popup);
        if (customPopup != null) {
            customPopup.accept(popup);
            overlay.open(menuHost, popup);
            return;
        }
        ChoiceRow[] rows = new ChoiceRow[choices.length];
        int preferredWidth = naturalLabelWidth(heading);
        int columnWidth = 0;
        LinearLayout leftColumn = null, rightColumn = null;
        if (columns) {
            LinearLayout body = new LinearLayout(getContext()) {
                private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    if (getChildCount() != 2) return;
                    View column = getChildAt(0);
                    View heading = ((LinearLayout) column).getChildAt(0);
                    float x = getWidth() / 2f;
                    float top = column.getTop() + heading.getBottom() + dp(5);
                    float bottom = getHeight() - dp(12);
                    if (bottom <= top) return;
                    stylePopupDivider(dividerPaint);
                    canvas.drawLine(x, top, x, bottom, dividerPaint);
                }
            };
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            body.setGravity(Gravity.TOP);
            leftColumn = choiceColumn(leftColumnTitle);
            rightColumn = choiceColumn(rightColumnTitle);
            columnWidth = Math.max(naturalLabelWidth((TextView) leftColumn.getChildAt(0)),
                    naturalLabelWidth((TextView) rightColumn.getChildAt(0)));
            LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, -2, 1f);
            left.rightMargin = dp(3);
            body.addView(leftColumn, left);
            LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, -2, 1f);
            right.leftMargin = dp(3);
            body.addView(rightColumn, right);
            popup.addView(body, new LinearLayout.LayoutParams(-1, -2));
        }
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            ChoiceRow row = rows[i] = new ChoiceRow(getContext(), choices[i]);
            if (choiceColors != null) row.setText(choiceLabel(i));
            if (choiceIcons != null && i < choiceIcons.length && choiceIcons[i] != 0) {
                OriGramInlineLabelIcon.apply(row, choiceIcons[i]);
            }
            row.setMinHeight(dp(46));
            row.setMaxLines(Integer.MAX_VALUE);
            if (columns) {
                row.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
                row.setMinHeight(dp(48));
            }
            int sidePadding = dp(columns ? 4 : multiple && showChoiceChecks ? 36 : OriGramSettingsCapsules.CONTROL_RADIUS_DP);
            row.setPadding(sidePadding, dp(columns ? 5 : 10), sidePadding, dp(columns ? 5 : 10));
            if (columns) columnWidth = Math.max(columnWidth, naturalLabelWidth(row));
            else preferredWidth = Math.max(preferredWidth, naturalLabelWidth(row));
            row.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), 0x00000000,
                    Theme.multAlpha(Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, provider), .12f), 0xFF000000));
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                if (!isEnabled() || !isAttachedToWindow() || host != menuHost
                        || hostOverlay != overlay || !overlay.isOpenMenu(menuHost, popup)) return;
                choose.accept(index);
                refresh();
                // The callback may replace the choices, remove this control or reopen a menu.
                if (host != menuHost || hostOverlay != overlay || !overlay.isOpenMenu(menuHost, popup)) return;
                updateRows(rows);
                if (!multiple) overlay.close(true);
            });
            if (columns) {
                (i < choiceColumnSplit ? leftColumn : rightColumn).addView(row, new LinearLayout.LayoutParams(-1, -2));
            } else {
                popup.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
        }
        if (columns) preferredWidth = Math.max(preferredWidth, 2 * columnWidth + dp(6));
        popup.setPreferredContentWidth(preferredWidth);
        updateRows(rows);
        overlay.open(menuHost, popup);
    }
}
