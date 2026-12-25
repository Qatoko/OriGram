package org.telegram.ui.Components;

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
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import java.util.function.IntPredicate;

/** Shared grouped settings surface. Headers belong to the same section as its controls. */
public final class OriGramSettingsCapsules {
    private OriGramSettingsCapsules() {}

    /** Readable, theme-relative secondary text shared across notification controls. */
    public static int secondaryTextColor(Theme.ResourcesProvider provider) {
        return ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider),
                Theme.getColor(Theme.key_windowBackgroundWhite, provider), .25f);
    }

    private static int panelColor(Theme.ResourcesProvider provider) {
        int base = Theme.getColor(Theme.key_dialogBackground, provider);
        int surface = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
        if (surface == base) surface = Theme.getColor(Theme.key_windowBackgroundGray, provider);
        return ColorUtils.blendARGB(base, surface, .48f);
    }

    /** Settings-panel section, not another scroll container. Retains the original controls and listeners. */
    public static final class Group extends LinearLayout implements Theme.Colorable {
        private final Theme.ResourcesProvider provider;
        private final GradientDrawable surface = new GradientDrawable();

        private Group(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setOrientation(VERTICAL);
            setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(8), AndroidUtilities.dp(6), AndroidUtilities.dp(8));
            surface.setCornerRadius(AndroidUtilities.dp(20));
            setBackground(surface);
            updateColors();
        }

        int morphSurfaceColor() { return panelColor(provider); }

        @Override public void updateColors() {
            surface.setColor(panelColor(provider));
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
        title.setTextSize(13);
        title.setGravity(Gravity.CENTER);
        ThemeBind.textColor(title, Theme.key_windowBackgroundWhiteGrayText);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        return title;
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
            lp.topMargin = AndroidUtilities.dp(i == 0 && heading == null ? 0 : 6);
            group.addView(rows.get(i), lp);
        }
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(-1, -2);
        outer.bottomMargin = AndroidUtilities.dp(8);
        parent.addView(group, Math.min(index, parent.getChildCount()), outer);
        return group;
    }

    /**
     * A subordinate block inside a settings capsule. Visibility follows its
     * parent setting without changing any stored preference or replacing rows.
     */
    public static final class Dependency {
        private final Group group;
        private final LinearLayout rows;

        private Dependency(Group group, LinearLayout rows) {
            this.group = group;
            this.rows = rows;
        }

        public void setExpanded(boolean expanded, boolean animated) {
            int visibility = expanded ? View.VISIBLE : View.GONE;
            if (rows.getVisibility() == visibility) return;
            if (animated && group.isShown() && group.isLaidOut() && group.getParent() instanceof ViewGroup) {
                ViewGroup scene = (ViewGroup) group.getParent();
                android.transition.TransitionSet transition = new android.transition.TransitionSet();
                transition.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER);
                android.transition.ChangeBounds bounds = new android.transition.ChangeBounds();
                bounds.addTarget(group);
                android.transition.Fade fade = new android.transition.Fade();
                fade.addTarget(rows);
                transition.addTransition(bounds);
                transition.addTransition(fade);
                transition.setDuration(190);
                transition.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
                android.transition.TransitionManager.beginDelayedTransition(scene, transition);
            }
            rows.setVisibility(visibility);
        }
    }

    /** Attach a consecutive set of existing rows as children of a parent control. */
    public static Dependency dependentRows(Group group, View parentControl, View... children) {
        int index = group.indexOfChild(parentControl) + 1;
        if (index == 0 || children.length == 0) throw new IllegalArgumentException("Missing dependency parent or children");
        for (int i = 0; i < children.length; i++) {
            if (group.indexOfChild(children[i]) != index + i) {
                throw new IllegalArgumentException("Dependent rows must follow their parent");
            }
        }
        LinearLayout rows = new LinearLayout(group.getContext());
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < children.length; i++) {
            View child = children[i];
            group.removeView(child);
            if (child instanceof OriGramToggleButton) ((OriGramToggleButton) child).setDependentStyle(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.leftMargin = lp.rightMargin = AndroidUtilities.dp(8);
            lp.topMargin = AndroidUtilities.dp(i == 0 ? 0 : 6);
            rows.addView(child, lp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = AndroidUtilities.dp(6);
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
        install(list, provider, view -> true, included);
    }

    /** The same section surface also supports mixed grids and lists with custom exclusions. */
    public static void install(RecyclerListView list, Theme.ResourcesProvider provider,
                               java.util.function.Predicate<View> includedView, IntPredicate included) {
        list.setSections(view -> !java.util.Objects.equals(view.getTag(), RecyclerListView.TAG_NOT_SECTION)
                        && includedView.test(view),
                type -> included.test(type), AndroidUtilities.dp(12), AndroidUtilities.dp(20), true);
        list.setSectionsDrawBackground(true);
        // Custom rounded surfaces leave transparent corner pixels. Paint the themed
        // background underneath the entire list instead of skipping section bounds.
        list.setSectionsDrawingMode(RecyclerListView.SectionsDrawingMode.FULL_BACKGROUND);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final float[] radii = new float[8];
        list.setSectionsBackgroundDrawer((canvas, rect, top, bottom, alpha) -> {
            int background = Theme.getColor(Theme.key_windowBackgroundGray, provider);
            int card = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
            if (card == Theme.getColor(Theme.key_dialogBackground, provider)) {
                card = background;
                background = Theme.getColor(Theme.key_dialogBackground, provider);
            }
            paint.setColor(Theme.multAlpha(ColorUtils.blendARGB(background, card, .55f), alpha));
            if (top.equals(bottom)) {
                canvas.drawRoundRect(rect, top, top, paint);
            } else {
                radii[0] = radii[1] = radii[2] = radii[3] = top;
                radii[4] = radii[5] = radii[6] = radii[7] = bottom;
                path.rewind();
                path.addRoundRect(rect, radii, Path.Direction.CW);
                canvas.drawPath(path, paint);
            }
        });
    }
}
