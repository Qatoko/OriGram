package org.telegram.ui.Components;

import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import java.util.function.IntPredicate;

/** Shared grouped settings surface. Headers belong to the same section as its controls. */
public final class OriGramSettingsCapsules {
    private OriGramSettingsCapsules() {}

    public static final int SECTION_SIDE_DP = 12;
    public static final int ROW_SIDE_DP = 6;
    public static final int ROW_HALF_GAP_DP = ROW_SIDE_DP / 2;
    // Opt-in from the standard row helper; weak keys do not retain recycled views.
    private static final java.util.WeakHashMap<View, Boolean> adaptiveRows = new java.util.WeakHashMap<>();
    public static final int SECTION_GAP_DP = 8;
    public static final int SECTION_RADIUS_DP = 20;
    public static final int CONTROL_RADIUS_DP = 16;
    public static final int GRID_CARD_HALF_GAP_DP = 4;
    public static final int GRID_CARD_HORIZONTAL_DP = GRID_CARD_HALF_GAP_DP;
    public static final int GRID_CARD_VERTICAL_DP = GRID_CARD_HALF_GAP_DP;
    public static final int GRID_PREVIEW_GAP_DP = 4;
    public static final int GRID_SECTION_INNER_DP = 2;
    public static final int CONTROL_MIN_HEIGHT_DP = 48;
    public static final int DROPDOWN_MIN_HEIGHT_DP = 54;
    public static final int CONTROL_SIDE_PADDING_DP = 12;
    public static final int CONTROL_VERTICAL_PADDING_DP = 8;
    public static final int MARKED_CONTROL_SIDE_PADDING_DP = 36;
    public static final int CONTROL_TITLE_SP = 15;
    public static final int CONTROL_VALUE_SP = 13;
    public static final int LABEL_ICON_DP = 18;
    public static final int LABEL_ICON_GAP_DP = 5;

    public static void configureCompactControlSheet(BottomSheet sheet, Theme.ResourcesProvider provider) {
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramCompactHandlePadding(true);
        sheet.setOriGramPredictiveBackRequested(true);
        sheet.fixNavigationBar();
        sheet.setBackgroundColor(controlSurfaceColor(provider));
    }

    private static TextView controlSheetTitle(Context context, Theme.ResourcesProvider provider, CharSequence label) {
        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(18);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(AndroidUtilities.bold());
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
        ThemeBind.textColor(title, Theme.key_dialogTextBlack, provider);
        OriGramPreviewEditor.styleHeaderCapsule(title, provider);
        return title;
    }

    public static void addControlSheetTitle(LinearLayout content, Theme.ResourcesProvider provider, CharSequence label) {
        TextView title = controlSheetTitle(content.getContext(), provider, label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, AndroidUtilities.dp(40));
        lp.bottomMargin = AndroidUtilities.dp(8);
        content.addView(title, lp);
    }

    /** Fixed capsule above the scroll viewport; the first row starts below it,
     * content is clipped at the header edge with native protection below it. */
    public static final class FloatingSheetHeader extends android.widget.FrameLayout {
        private final ViewGroup scroll;
        private final TextView title;
        private final Theme.ResourcesProvider provider;
        private final OriGramPreviewEditor.FloatingHeaderGlass headerGlass;
        private final android.graphics.Path sheetClip = new android.graphics.Path();
        private final float[] sheetCorners = new float[8];

        public FloatingSheetHeader(ViewGroup scroll, Theme.ResourcesProvider provider, CharSequence label) {
            super(scroll.getContext());
            this.scroll = scroll;
            this.provider = provider;
            scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop() + AndroidUtilities.dp(60),
                    scroll.getPaddingRight(), scroll.getPaddingBottom());
            scroll.setClipToPadding(false);
            scroll.setVerticalFadingEdgeEnabled(false);
            addView(scroll, new LayoutParams(-1, -2));
            title = controlSheetTitle(getContext(), provider, label);
            title.setClickable(true); // Do not activate controls hidden behind the title.
            LayoutParams params = new LayoutParams(-1, AndroidUtilities.dp(40), Gravity.TOP);
            params.setMargins(AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(12), 0);
            addView(title, params);
            headerGlass = new OriGramPreviewEditor.FloatingHeaderGlass(this, scroll, provider);
            headerGlass.setContentTop(() -> headerGlass.capsuleTop(headerBottom()));
            headerGlass.addCapsule(title, provider);
        }

        public void setTitle(CharSequence label) {
            title.setText(label);
            OriGramPreviewEditor.styleHeaderCapsule(title, provider);
        }

        public void install(BottomSheet sheet) {
            sheet.setOriGramContentBehindHandle(true);
            sheet.setApplyTopPadding(false);
            sheet.setCustomView(this);
            sheet.setOriGramNavigationScroll(scroll);
            scroll.setClipToPadding(false);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            headerGlass.attach();
        }

        @Override protected void onDetachedFromWindow() {
            headerGlass.detach();
            super.onDetachedFromWindow();
        }

        @Override public void onDescendantInvalidated(View child, View target) {
            super.onDescendantInvalidated(child, target);
            if (headerGlass != null && child == scroll) headerGlass.invalidate();
        }

        @Override protected void dispatchDraw(android.graphics.Canvas canvas) {
            int save = canvas.save();
            float radius = Math.min(AndroidUtilities.dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), getWidth() / 2f);
            sheetCorners[0] = sheetCorners[1] = sheetCorners[2] = sheetCorners[3] = radius;
            sheetClip.rewind();
            sheetClip.addRoundRect(0, 0, getWidth(), getHeight(), sheetCorners, android.graphics.Path.Direction.CW);
            canvas.clipPath(sheetClip);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }

        private int headerBottom() {
            return title.getBottom() + AndroidUtilities.dp(4);
        }

        @Override protected boolean drawChild(android.graphics.Canvas canvas, View child, long drawingTime) {
            if (child != scroll) return super.drawChild(canvas, child, drawingTime);
            int save = canvas.save();
            headerGlass.clipBodyTop(canvas, headerBottom());
            canvas.clipRect(0, 0, getWidth(), Math.max(headerBottom(), scroll.getBottom() - scroll.getPaddingBottom()));
            boolean result = super.drawChild(canvas, child, drawingTime);
            canvas.restoreToCount(save);
            headerGlass.drawContentEdge(canvas, scroll, headerBottom());
            return result;
        }
    }

    public static final class PackActionStyle {
        private boolean initialized;
        private int surface, ripple;

        public void update(ProgressButton add, TextView remove, Theme.ResourcesProvider provider) {
            int label = selectionLabelColor(provider, true);
            add.setTextColor(label);
            add.setProgressColor(label);
            remove.setTextColor(Theme.getColor(Theme.key_text_RedBold, provider));
            int nextSurface = controlSurfaceColor(provider);
            int nextRipple = Theme.getColor(Theme.key_listSelector, provider);
            if (!initialized || surface != nextSurface || ripple != nextRipple) {
                initialized = true;
                surface = nextSurface;
                ripple = nextRipple;
                add.setBackground(gridCardBackground(provider));
                remove.setBackground(gridCardBackground(provider));
                int pad = AndroidUtilities.dp(CONTROL_SIDE_PADDING_DP);
                add.setPadding(pad, 0, pad, 0);
                remove.setPadding(pad, 0, pad, 0);
            }
        }

        public static void setVisible(View button, boolean visible, int hiddenVisibility) {
            float value = visible ? 1f : 0f;
            button.setVisibility(visible ? View.VISIBLE : hiddenVisibility);
            button.setAlpha(value);
            button.setScaleX(value);
            button.setScaleY(value);
        }

        public static void setInstalled(View add, View remove, boolean installed) {
            setVisible(remove, installed, View.INVISIBLE);
            setVisible(add, !installed, View.INVISIBLE);
        }
    }

    /** Outer groups and tab containers are the second neutral surface. */
    public static int sectionSurfaceColor(Theme.ResourcesProvider provider) {
        int base = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
        return base == controlSurfaceColor(provider)
                ? Theme.getColor(Theme.key_dialogBackground, provider) : base;
    }

    /** Page backgrounds and inner controls use exactly the same theme color. */
    public static int controlSurfaceColor(Theme.ResourcesProvider provider) {
        return Theme.getColor(Theme.key_windowBackgroundGray, provider);
    }

    /** The same inset card as a settings control, inside a multi-column section. */
    public static void drawGridCard(android.graphics.Canvas canvas, Paint paint, View view,
                                    Theme.ResourcesProvider provider) {
        float x = AndroidUtilities.dp(GRID_CARD_HORIZONTAL_DP);
        float y = AndroidUtilities.dp(GRID_CARD_VERTICAL_DP);
        float radius = AndroidUtilities.dp(CONTROL_RADIUS_DP);
        if (view.getWidth() <= 2 * x || view.getHeight() <= 2 * y) return;
        paint.setColor(controlSurfaceColor(provider));
        canvas.drawRoundRect(x, y, view.getWidth() - x, view.getHeight() - y, radius, radius, paint);
    }

    /** Shared title region above a settings-grid preview. */
    public static void configureGridPreviewTitle(TextView title) {
        title.setSingleLine(false);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setGravity(Gravity.CENTER);
    }

    public static int gridPreviewTitleHeight(TextView title) {
        return Math.max(AndroidUtilities.dp(34), title.getLineHeight() * 2 + AndroidUtilities.dp(4));
    }

    /** Distribute the outer inset across the spans, without adding any interior gap.
     *  Signed offsets are intentional: adjacent offsets cancel exactly, so the
     *  cards' own equal half-gap is the only space between neighbors.
     */
    public static int gridSpanBoundaryOffset(int edge, int boundary, int columns) {
        return edge - (int) (2L * edge * boundary / Math.max(1, columns));
    }

    /** Pressable counterpart of drawGridCard, for a child already inset by the grid constants. */
    public static android.graphics.drawable.Drawable gridCardBackground(Theme.ResourcesProvider provider) {
        return Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(CONTROL_RADIUS_DP),
                controlSurfaceColor(provider), Theme.getColor(Theme.key_listSelector, provider), 0xFF000000);
    }

    /** Same foreground accent as the preview tabs; selection does not tint the surface. */
    public static int selectionLabelColor(Theme.ResourcesProvider provider, boolean selected) {
        int foreground = Theme.getColor(selected ? Theme.key_featuredStickers_addButton
                : Theme.key_windowBackgroundWhiteBlackText, provider);
        return readableForeground(foreground, controlSurfaceColor(provider), 5.5);
    }

    /** Adjust only low-contrast theme colors, retaining their hue as far as possible. */
    static int readableForeground(int foreground, int surface, double minimumContrast) {
        int background = ColorUtils.setAlphaComponent(surface, 255);
        if (ColorUtils.calculateContrast(foreground, background) >= minimumContrast) return foreground;
        int opaque = ColorUtils.compositeColors(foreground, background);
        double light = ColorUtils.calculateContrast(Color.WHITE, background);
        double dark = ColorUtils.calculateContrast(Color.BLACK, background);
        int target = light >= dark ? Color.WHITE : Color.BLACK;
        if (Math.max(light, dark) < minimumContrast) return target;
        float low = 0f, high = 1f;
        for (int i = 0; i < 10; i++) {
            float mid = (low + high) / 2f;
            int candidate = ColorUtils.blendARGB(opaque, target, mid);
            if (ColorUtils.calculateContrast(candidate, background) >= minimumContrast) high = mid;
            else low = mid;
        }
        return ColorUtils.blendARGB(opaque, target, high);
    }

    /** Secondary labels follow the current (possibly animated) foreground. */
    public static int secondaryTextColor(int primary, int surface) {
        int readable = readableForeground(primary, surface, 5.5);
        return readableForeground(ColorUtils.blendARGB(readable, surface, .25f), surface, 4.5);
    }

    /** A centered two-line label whose hint follows the foreground on every draw. */
    public static CharSequence labelWithHint(CharSequence title, CharSequence hint,
                                             Theme.ResourcesProvider provider) {
        return labelWithHint(title, hint, provider, false);
    }

    /** Preserve bold titles in rows that use a regular base typeface. */
    public static CharSequence labelWithHint(CharSequence title, CharSequence hint,
                                             Theme.ResourcesProvider provider, boolean boldWithoutHint) {
        final boolean hasHint = !android.text.TextUtils.isEmpty(hint);
        if (!hasHint && !boldWithoutHint) return title;
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder(title);
        final int flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        if (label.length() > 0) label.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, label.length(), flags);
        if (!hasHint) return label;
        label.append('\n');
        int start = label.length();
        label.append(hint);
        label.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), start, label.length(), flags);
        label.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, label.length(), flags);
        label.setSpan(new android.text.style.CharacterStyle() {
            @Override public void updateDrawState(android.text.TextPaint paint) {
                int alpha = paint.getAlpha();
                paint.setColor(secondaryTextColor(paint.getColor(), controlSurfaceColor(provider)));
                paint.setAlpha(alpha);
            }
        }, start, label.length(), flags);
        return label;
    }

    /** The section decorator already supplies the outer 12dp inset. */
    public static void applyRowInsets(View row, int topDp, int bottomDp) {
        adaptiveRows.remove(row);
        final int side = AndroidUtilities.dp(ROW_SIDE_DP);
        row.setPadding(side, AndroidUtilities.dp(topDp), side, AndroidUtilities.dp(bottomDp));
    }

    public static void applyRowInsets(View row, boolean last) {
        applyRowInsets(row, ROW_HALF_GAP_DP, last ? ROW_SIDE_DP : ROW_HALF_GAP_DP);
        if (!last) adaptiveRows.put(row, Boolean.TRUE);
    }

    /** Called from the section decorator before measuring a standard recycled row. */
    static void updateAdaptiveRowInsets(View row, boolean first, boolean last) {
        if (!adaptiveRows.containsKey(row)) return;
        int side = AndroidUtilities.dp(ROW_SIDE_DP);
        int top = first ? side : side / 2;
        int bottom = last ? side : side - side / 2;
        if (row.getPaddingLeft() != side || row.getPaddingRight() != side
                || row.getPaddingTop() != top || row.getPaddingBottom() != bottom) {
            row.setPadding(side, top, side, bottom);
        }
    }

    /** Readable, theme-relative secondary text shared across settings controls. */
    public static int secondaryTextColor(Theme.ResourcesProvider provider) {
        return secondaryTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider),
                controlSurfaceColor(provider));
    }

    /** Settings-panel section, not another scroll container. Retains the original controls and listeners. */
    public static final class Group extends LinearLayout implements Theme.Colorable {
        private final Theme.ResourcesProvider provider;
        private final GradientDrawable surface = new GradientDrawable();

        private Group(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setOrientation(VERTICAL);
            applyRowInsets(this, ROW_SIDE_DP, ROW_SIDE_DP);
            surface.setCornerRadius(AndroidUtilities.dp(SECTION_RADIUS_DP));
            setBackground(surface);
            updateColors();
        }

        int morphSurfaceColor() { return sectionSurfaceColor(provider); }

        @Override public void updateColors() {
            surface.setColor(sectionSurfaceColor(provider));
            invalidate();
        }

        @Override public void addColorKeys(HashSet<Integer> keys) {
            keys.add(Theme.key_dialogBackground);
            keys.add(Theme.key_windowBackgroundWhite);
            keys.add(Theme.key_windowBackgroundGray);
            keys.add(Theme.key_windowBackgroundWhiteGrayText);
        }
    }

    public static TextView heading(Context context, Theme.ResourcesProvider provider, CharSequence label) {
        TextView title = new TextView(context);
        title.setText(label);
        title.setTextSize(CONTROL_VALUE_SP);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        ThemeBind.textColor(title, Theme.key_windowBackgroundWhiteGrayText);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        return title;
    }

    /**
     * Arrange two or three consecutive controls without creating a separate style.
     * The actual row width, rather than a device's full screen width, decides whether
     * the compact controls can fit.
     */
    public static boolean compactRow(LinearLayout parent, View... controls) {
        if (controls.length < 2 || controls.length > 3) return false;
        int index = parent.indexOfChild(controls[0]);
        if (index < 0) return false;
        for (int i = 0; i < controls.length; i++) {
            if (parent.indexOfChild(controls[i]) != index + i) return false;
        }
        LinearLayout.LayoutParams original = (LinearLayout.LayoutParams) controls[0].getLayoutParams();
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(-1, -2);
        outer.topMargin = original.topMargin;
        outer.bottomMargin = ((LinearLayout.LayoutParams) controls[controls.length - 1].getLayoutParams()).bottomMargin;
        for (View control : controls) parent.removeView(control);
        AdaptiveControlRow row = new AdaptiveControlRow(parent.getContext(), controls);
        parent.addView(row, index, outer);
        return true;
    }

    private static final class AdaptiveControlRow extends LinearLayout {
        private final View[] controls;
        private int columns;
        private int lastVisibleMask = -1;

        AdaptiveControlRow(Context context, View[] controls) {
            super(context);
            this.controls = controls;
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setBaselineAligned(false);
            setOrientation(VERTICAL);
            for (View control : controls) addView(control, new LinearLayout.LayoutParams(-1, -2));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = View.MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            float fontScale = getResources().getConfiguration().fontScale;
            int visible = 0, visibleMask = 0;
            boolean togglesOnly = true;
            for (int i = 0; i < controls.length; i++) {
                if (controls[i].getVisibility() == GONE) continue;
                visible++;
                visibleMask |= 1 << i;
                togglesOnly &= controls[i] instanceof OriGramToggleButton;
            }
            int minimum = AndroidUtilities.dp(visible == 3 ? (togglesOnly ? 324 : 396) : 300);
            int next = visible > 1 && width >= minimum && fontScale <= 1.2f ? visible : 1;
            if (next != columns || visibleMask != lastVisibleMask) {
                columns = next;
                lastVisibleMask = visibleMask;
                boolean compact = next > 1;
                setOrientation(compact ? HORIZONTAL : VERTICAL);
                boolean first = true;
                for (View control : controls) {
                    if (control instanceof OriGramDropdown) ((OriGramDropdown) control).setCompact(compact);
                    if (control instanceof OriGramCapsuleSlider) ((OriGramCapsuleSlider) control).setCompact(compact);
                    if (control instanceof OriGramToggleButton) ((OriGramToggleButton) control).setMaxLines(compact ? 4 : Integer.MAX_VALUE);
                    LinearLayout.LayoutParams lp = compact
                            ? new LinearLayout.LayoutParams(0, -1, 1f)
                            : new LinearLayout.LayoutParams(-1, -2);
                    if (control.getVisibility() != GONE) {
                        if (!first) {
                            if (compact) lp.leftMargin = AndroidUtilities.dp(ROW_SIDE_DP);
                            else lp.topMargin = AndroidUtilities.dp(ROW_SIDE_DP);
                        }
                        first = false;
                    }
                    control.setLayoutParams(lp);
                }
            }
            super.onMeasure(widthSpec, heightSpec);
            // Equalize the two text regions, not just the outer capsule height.
            // Recompute from the real wrapping each pass (language, width, font scale).
            int titleHeight = 0, valueHeight = 0, dropdowns = 0;
            if (columns > 1) {
                for (View control : controls) {
                    if (control.getVisibility() == GONE || !(control instanceof OriGramDropdown)) continue;
                    OriGramDropdown dropdown = (OriGramDropdown) control;
                    dropdowns++;
                    titleHeight = Math.max(titleHeight, dropdown.naturalLabelHeight(true));
                    valueHeight = Math.max(valueHeight, dropdown.naturalLabelHeight(false));
                }
            }
            boolean changed = false;
            for (View control : controls) {
                if (!(control instanceof OriGramDropdown)) continue;
                boolean align = dropdowns > 1 && control.getVisibility() != GONE;
                changed |= ((OriGramDropdown) control).alignLabelHeights(
                        align ? titleHeight : 0, align ? valueHeight : 0);
            }
            if (changed) super.onMeasure(widthSpec, heightSpec);
        }
    }

    /** Wrap an already-built, consecutive run of controls without changing their identities. */
    public static Group wrap(LinearLayout parent, Theme.ResourcesProvider provider, View heading, View... children) {
        if (children.length == 0) return null;
        int index = parent.indexOfChild(children[0]);
        if (index < 0) throw new IllegalArgumentException("Group controls must be direct children");
        Group group = new Group(parent.getContext(), provider);
        ArrayList<View> rows = new ArrayList<>();
        for (View child : children) {
            if (child.getParent() != parent) throw new IllegalArgumentException("Group controls must share a parent");
            rows.add(child);
        }
        for (View child : rows) parent.removeView(child);
        if (heading != null) {
            if (heading.getParent() == parent) index = Math.min(index, parent.indexOfChild(heading));
            if (heading.getParent() instanceof ViewGroup) ((ViewGroup) heading.getParent()).removeView(heading);
            group.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        }
        for (int i = 0; i < rows.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = AndroidUtilities.dp(i == 0 && heading == null ? 0 : ROW_SIDE_DP);
            group.addView(rows.get(i), lp);
        }
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(-1, -2);
        outer.bottomMargin = AndroidUtilities.dp(SECTION_GAP_DP);
        parent.addView(group, Math.min(index, parent.getChildCount()), outer);
        return group;
    }

    /**
     * A subordinate block inside a settings capsule. Visibility follows its
     * parent setting without changing any stored preference or replacing rows.
     */
    // While its height is changing, capture this clipped block as one piece
    // instead of collecting partially hidden children as independent tiles.
    static final class DependencyRows extends LinearLayout {
        boolean transitioning;
        DependencyRows(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setClipChildren(true);
            setClipToPadding(true);
        }

        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            if (transitioning) return true;
            return super.dispatchTouchEvent(event);
        }

        @Override public void addFocusables(ArrayList<View> views, int direction, int mode) {
            if (!transitioning) super.addFocusables(views, direction, mode);
        }
    }

    public static final class Dependency {
        private final LinearLayout group;
        private final DependencyRows rows;
        private android.animation.ValueAnimator motion;
        private boolean expanded = true;

        private Dependency(LinearLayout group, DependencyRows rows) {
            this.group = group;
            this.rows = rows;
            rows.setClipChildren(true);
            rows.setClipToPadding(true);
            rows.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {}
                @Override public void onViewDetachedFromWindow(View v) { settle(); }
            });
            group.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (motion != null && right - left != oldRight - oldLeft) settle();
            });
        }

        private void settle() {
            android.animation.ValueAnimator previous = motion;
            motion = null;
            if (previous != null) previous.cancel();
            rows.transitioning = false;
            rows.setImportantForAccessibility(expanded ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            rows.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
            rows.setAlpha(1f);
            rows.setVisibility(expanded ? View.VISIBLE : View.GONE);
            rows.requestLayout();
        }

        /** Settle before a structural update changes the target's measured height. */
        void contentWillChange() {
            if (motion != null) settle();
        }

        public void setExpanded(boolean value, boolean animated) {
            if (expanded == value) {
                if (motion != null && (!animated || !OriGramPressMotion.canAnimate(group))) settle();
                return;
            }
            expanded = value;
            boolean visible = rows.getVisibility() == View.VISIBLE;
            // Layout may not yet have consumed the last animator frame.
            int pendingHeight = rows.getLayoutParams().height;
            int start = visible ? (motion != null && pendingHeight >= 0 ? pendingHeight : rows.getHeight()) : 0;
            float startAlpha = visible ? rows.getAlpha() : 0f;
            android.animation.ValueAnimator previous = motion;
            motion = null;
            if (previous != null) previous.cancel();
            if (!animated || !OriGramPressMotion.canAnimate(group) || !group.isLaidOut() || group.getWidth() <= 0) {
                settle();
                return;
            }
            View focused = rows.findFocus();
            if (focused != null) focused.clearFocus();
            // Cancel an ongoing child gesture before taking over its geometry.
            if (visible && !rows.transitioning) {
                long now = android.os.SystemClock.uptimeMillis();
                android.view.MotionEvent cancel = android.view.MotionEvent.obtain(now, now,
                        android.view.MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
                try { rows.dispatchTouchEvent(cancel); } finally { cancel.recycle(); }
            }
            rows.transitioning = true;
            rows.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            rows.setVisibility(View.VISIBLE);
            int width = Math.max(0, group.getWidth() - group.getPaddingLeft() - group.getPaddingRight());
            rows.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int end = value ? rows.getMeasuredHeight() : 0;
            if (start == end && startAlpha == (value ? 1f : 0f)) {
                settle();
                return;
            }
            rows.getLayoutParams().height = start;
            rows.requestLayout();
            rows.setAlpha(startAlpha);
            android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0f, 1f);
            motion = animator;
            animator.setDuration(OriGramSheetMotion.HEIGHT_DURATION);
            animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator.addUpdateListener(animation -> {
                if (motion != animator) return;
                if (!OriGramPressMotion.canAnimate(group)) {
                    settle();
                    return;
                }
                float progress = (Float) animation.getAnimatedValue();
                int height = Math.round(start + (end - start) * progress);
                if (rows.getLayoutParams().height != height) {
                    rows.getLayoutParams().height = height;
                    rows.requestLayout();
                }
                rows.setAlpha(startAlpha + ((value ? 1f : 0f) - startAlpha) * progress);
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (motion == animator) settle();
                }
            });
            animator.start();
        }
    }

    /** Reuse the same height/opacity motion for a dynamically populated drawer section. */
    static Dependency dynamicDependency(LinearLayout group, DependencyRows rows) {
        if (rows.getParent() != group) throw new IllegalArgumentException("Dependency rows must be attached to their group");
        return new Dependency(group, rows);
    }

    /** Attach a consecutive set of existing rows as children of a parent control. */
    public static Dependency dependentRows(Group group, View parentControl, View... children) {
        return dependentRows(group, parentControl, true, children);
    }

    /** Reuse the same motion for full-sized controls without changing their style. */
    public static Dependency dependentRows(LinearLayout group, View parentControl, boolean compactToggles, View... children) {
        int index = group.indexOfChild(parentControl) + 1;
        if (index == 0 || children.length == 0) throw new IllegalArgumentException("Missing dependency parent or children");
        for (int i = 0; i < children.length; i++) {
            if (group.indexOfChild(children[i]) != index + i) {
                throw new IllegalArgumentException("Dependent rows must follow their parent");
            }
        }
        DependencyRows rows = new DependencyRows(group.getContext());
        for (int i = 0; i < children.length; i++) {
            View child = children[i];
            LinearLayout.LayoutParams original = (LinearLayout.LayoutParams) child.getLayoutParams();
            group.removeView(child);
            if (compactToggles && child instanceof OriGramToggleButton) ((OriGramToggleButton) child).setDependentStyle(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            // Whole sections retain their own spacing; individual controls share the group gap.
            lp.topMargin = group instanceof Group ? AndroidUtilities.dp(i == 0 ? 0 : ROW_SIDE_DP) : original.topMargin;
            lp.bottomMargin = group instanceof Group ? 0 : original.bottomMargin;
            rows.addView(child, lp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        rows.setPadding(0, group instanceof Group ? AndroidUtilities.dp(ROW_SIDE_DP) : 0, 0, 0);
        group.addView(rows, index, lp);
        return new Dependency(group, rows);
    }

    /** Weather pages already have explicit headings. Preserve standalone primary switches. */
    public static void wrapHeadedSections(LinearLayout parent, Theme.ResourcesProvider provider, Object headingTag, Object breakTag) {
        if (parent.getClass() != LinearLayout.class || parent.getOrientation() != LinearLayout.VERTICAL) return;
        ArrayList<View> snapshot = new ArrayList<>();
        for (int i = 0; i < parent.getChildCount(); i++) snapshot.add(parent.getChildAt(i));
        View heading = null;
        ArrayList<View> rows = new ArrayList<>();
        for (View child : snapshot) {
            if (child.getTag() == headingTag || child.getTag() == breakTag) {
                if (heading != null && !rows.isEmpty()) wrap(parent, provider, heading, rows.toArray(new View[0]));
                rows.clear();
                heading = child.getTag() == headingTag ? child : null;
                if (child.getTag() == breakTag && child instanceof ViewGroup) {
                    ViewGroup columns = (ViewGroup) child;
                    for (int i = 0; i < columns.getChildCount(); i++) {
                        View column = columns.getChildAt(i);
                        if (column instanceof LinearLayout) wrapHeadedSections((LinearLayout) column, provider, headingTag, breakTag);
                    }
                }
            } else if (heading != null) rows.add(child);
        }
        if (heading != null && !rows.isEmpty()) wrap(parent, provider, heading, rows.toArray(new View[0]));
    }

    public static void refreshGroups(View view) {
        if (view instanceof Group) ((Group) view).updateColors();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) refreshGroups(group.getChildAt(i));
        }
    }

    public static void install(RecyclerListView list, Theme.ResourcesProvider provider, IntPredicate included) {
        // Use the same row-type policy for laid-out children and offscreen
        // neighbours. Otherwise visible separators merge adjacent capsules.
        install(list, provider, view -> {
            if (view.getParent() != null && view.getParent() != list) return false;
            androidx.recyclerview.widget.RecyclerView.ViewHolder holder = list.getChildViewHolder(view);
            return holder != null && included.test(holder.getItemViewType());
        }, included);
    }

    /**
     * A single themed section behind a full-span heading and its multi-column
     * cards. Draw from visible child bounds, not a bitmap of the entire grid.
     * The predicate includes only the rows belonging to the grid section.
     */
    public static void installGridSection(RecyclerListView list, Theme.ResourcesProvider provider,
                                          IntPredicate included, int horizontalInset, int innerInset) {
        installGridSection(list, provider, included, null, horizontalInset, innerInset);
    }

    public static void installGridSection(RecyclerListView list, Theme.ResourcesProvider provider,
                                          IntPredicate included, IntPredicate cards, int horizontalInset, int innerInset) {
        class GridSectionDecoration extends androidx.recyclerview.widget.RecyclerView.ItemDecoration
                implements org.telegram.ui.Components.blur3.capture.IBlur3Capture {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF rect = new android.graphics.RectF();
            private final Path path = new Path();
            private final float[] radii = new float[8];

            @Override public void getItemOffsets(android.graphics.Rect out, View view,
                    androidx.recyclerview.widget.RecyclerView parent, androidx.recyclerview.widget.RecyclerView.State state) {
                int position = parent.getChildAdapterPosition(view);
                androidx.recyclerview.widget.RecyclerView.Adapter adapter = parent.getAdapter();
                if (adapter == null || position < 0 || position >= adapter.getItemCount() || !included.test(position)) return;
                int edge = Math.max(0, horizontalInset - parent.getPaddingLeft());
                if (!(view.getLayoutParams() instanceof androidx.recyclerview.widget.GridLayoutManager.LayoutParams)) return;
                androidx.recyclerview.widget.GridLayoutManager.LayoutParams lp =
                        (androidx.recyclerview.widget.GridLayoutManager.LayoutParams) view.getLayoutParams();
                if (!(parent.getLayoutManager() instanceof androidx.recyclerview.widget.GridLayoutManager)) return;
                androidx.recyclerview.widget.GridLayoutManager grid =
                        (androidx.recyclerview.widget.GridLayoutManager) parent.getLayoutManager();
                int columns = grid.getSpanCount();
                int span = lp.getSpanSize(), column = lp.getSpanIndex();
                if (column < 0 || column >= columns || span < 1 || span > columns) return;
                boolean card = cards != null ? cards.test(position) : span < columns;
                if (!card) {
                    out.left = out.right = edge;
                } else {
                    int extra = edge + innerInset;
                    int start = gridSpanBoundaryOffset(extra, column, columns);
                    int end = -gridSpanBoundaryOffset(extra, column + span, columns);
                    boolean rtl = parent.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                    out.left = rtl ? end : start;
                    out.right = rtl ? start : end;
                }
                int first = Math.max(0, position - column);
                if (first == 0 || !included.test(first - 1)) out.top = AndroidUtilities.dp(8);
                int capacity = columns - column - span;
                int next = position + 1;
                while (capacity > 0 && next < adapter.getItemCount() && included.test(next)) {
                    int nextSpan = grid.getSpanSizeLookup().getSpanSize(next);
                    if (nextSpan <= 0 || nextSpan > capacity) break;
                    capacity -= nextSpan;
                    next++;
                }
                if (next >= adapter.getItemCount() || !included.test(next)) out.bottom = AndroidUtilities.dp(8);
            }

            @Override public void onDraw(android.graphics.Canvas canvas,
                    androidx.recyclerview.widget.RecyclerView parent, androidx.recyclerview.widget.RecyclerView.State state) {
                drawSections(canvas, parent);
            }

            @Override public void capture(android.graphics.Canvas canvas, android.graphics.RectF position) {
                int save = canvas.save();
                canvas.clipRect(position);
                drawSections(canvas, list);
                canvas.restoreToCount(save);
            }

            @Override public void captureCalculateHash(
                    org.telegram.ui.Components.blur3.capture.IBlur3Hash builder, android.graphics.RectF position) {
                builder.add(Theme.getColor(Theme.key_windowBackgroundGray, provider));
                builder.add(Theme.getColor(Theme.key_windowBackgroundWhite, provider));
                builder.add(Theme.getColor(Theme.key_dialogBackground, provider));
                builder.add(list.getWidth());
                builder.add(list.getHeight());
                androidx.recyclerview.widget.RecyclerView.Adapter adapter = list.getAdapter();
                if (adapter == null) return;
                builder.add(adapter.getItemCount());
                for (int i = 0; i < list.getChildCount(); i++) {
                    View child = list.getChildAt(i);
                    int index = list.getChildAdapterPosition(child);
                    if (index >= 0 && index < adapter.getItemCount() && included.test(index)) {
                        builder.add(index);
                        builder.addF(RecyclerListView.top(child));
                        builder.addF(RecyclerListView.bottom(child));
                        builder.add(index == 0 || !included.test(index - 1));
                        builder.add(index == adapter.getItemCount() - 1 || !included.test(index + 1));
                    }
                }
            }

            private void drawSections(android.graphics.Canvas canvas, androidx.recyclerview.widget.RecyclerView parent) {
                androidx.recyclerview.widget.RecyclerView.Adapter adapter = parent.getAdapter();
                if (adapter == null) return;
                int count = adapter.getItemCount();
                int start = -1, end = -1;
                float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
                boolean first = false, last = false;
                for (int i = 0; i < parent.getChildCount(); i++) {
                    View child = parent.getChildAt(i);
                    int position = parent.getChildAdapterPosition(child);
                    if (position < 0 || position >= count || !included.test(position)) continue;
                    if (position < start || position > end) {
                        if (start >= 0) drawSection(canvas, parent, top, bottom, first, last);
                        start = position;
                        end = position;
                        while (start > 0 && included.test(start - 1)) start--;
                        while (end + 1 < count && included.test(end + 1)) end++;
                        top = Float.MAX_VALUE;
                        bottom = -Float.MAX_VALUE;
                        first = last = false;
                    }
                    top = Math.min(top, RecyclerListView.top(child));
                    bottom = Math.max(bottom, RecyclerListView.bottom(child));
                    first |= position == start;
                    last |= position == end;
                }
                if (start >= 0) drawSection(canvas, parent, top, bottom, first, last);
            }

            private void drawSection(android.graphics.Canvas canvas, androidx.recyclerview.widget.RecyclerView parent,
                                     float top, float bottom, boolean first, boolean last) {
                if (bottom <= top) return;
                float radius = AndroidUtilities.dp(20);
                // An offscreen continuation must not acquire artificial rounded corners.
                rect.set(horizontalInset, first ? top : Math.min(top, -radius),
                        parent.getWidth() - horizontalInset, last ? bottom + innerInset : Math.max(bottom, parent.getHeight() + radius));
                paint.setColor(sectionSurfaceColor(provider));
                radii[0] = radii[1] = radii[2] = radii[3] = first ? radius : 0f;
                radii[4] = radii[5] = radii[6] = radii[7] = last ? radius : 0f;
                path.rewind();
                path.addRoundRect(rect, radii, Path.Direction.CW);
                canvas.drawPath(path, paint);
            }
        }
        list.addItemDecoration(new GridSectionDecoration());
    }

    /** The same section surface also supports mixed grids and lists with custom exclusions. */
    public static void install(RecyclerListView list, Theme.ResourcesProvider provider,
                               java.util.function.Predicate<View> includedView, IntPredicate included) {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final float[] radii = new float[8];
        list.setSections(view -> !java.util.Objects.equals(view.getTag(), RecyclerListView.TAG_NOT_SECTION)
                        && includedView.test(view),
                type -> included.test(type), AndroidUtilities.dp(SECTION_SIDE_DP), AndroidUtilities.dp(SECTION_RADIUS_DP),
                (canvas, rect, top, bottom, alpha) -> {
                    // A settings section spans the list, even if its first
                    // attached row is measured at wrap-content width.
                    final int inset = AndroidUtilities.dp(SECTION_SIDE_DP);
                    rect.left = list.getPaddingLeft() + inset;
                    rect.right = list.getWidth() - list.getPaddingRight() - inset;
                    if (rect.right <= rect.left) return;
                    paint.setColor(Theme.multAlpha(sectionSurfaceColor(provider), alpha));
                    if (top.equals(bottom)) {
                        canvas.drawRoundRect(rect, top, top, paint);
                    } else {
                        radii[0] = radii[1] = radii[2] = radii[3] = top;
                        radii[4] = radii[5] = radii[6] = radii[7] = bottom;
                        path.rewind();
                        path.addRoundRect(rect, radii, Path.Direction.CW);
                        canvas.drawPath(path, paint);
                    }
                }, true);
        list.setSectionsDrawBackground(true);
        list.setSectionsDrawingMode(RecyclerListView.SectionsDrawingMode.FULL_BACKGROUND);
    }
}
