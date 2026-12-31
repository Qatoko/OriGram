package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.telegram.messenger.AndroidUtilities;
import java.util.ArrayList;

/** Shared, theme-aware control morph used by all OriGram preview editors.
 * Hosts choose which views are individual controls and own their navigation lifecycle. */
public final class OriGramControlMorph {
    public static final long DURATION = 300L;
    public static final int GROUP = 0, ARTWORK = 1, CAPSULE = 2, NATIVE_VIEWPORT = 3;
    public static final int MENU_ROW = 4, MENU_CAPSULE = 5;
    public static final int SECTION_SURFACE = 6, LABEL_CAPSULE = 7;
    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private OriGramControlMorph() {}

    // Limit the complete capture, not just each individual control. Keep
    // normal snapshots at native resolution; an oversized capture falls back
    // to the live layout instead of blurring text or risking a large allocation.
    private static final long CAPTURE_PIXEL_LIMIT = 8_000_000L;

    private static final class CaptureBudget {
        private long pixels;
        private final ArrayList<Bitmap> unpublished = new ArrayList<>();

        Bitmap allocate(int width, int height) {
            long count = (long) width * height;
            if (width <= 0 || height <= 0 || count > CAPTURE_PIXEL_LIMIT - pixels)
                throw new IllegalStateException("Morph capture budget exceeded");
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                unpublished.add(bitmap);
            } catch (OutOfMemoryError error) {
                bitmap.recycle();
                throw error;
            }
            pixels += count;
            return bitmap;
        }

        // These bitmaps have never been handed to a drawing canvas on screen.
        void discard() {
            for (Bitmap bitmap : unpublished) bitmap.recycle();
            unpublished.clear();
        }
    }

    public interface Classifier {
        int classify(View view);
    }

    /** Optional row surface independent of its text and icon artwork. */
    public interface ShapedRow {
        float morphTopRadius();
        float morphBottomRadius();
        int morphSurface();
        void setMorphArtworkOnly(boolean artworkOnly);
    }

    /** The same animation clock can also drive a host's preview transition. */
    public static ValueAnimator animator() {
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(DURATION);
        animator.setInterpolator(new android.view.animation.LinearInterpolator());
        return animator;
    }

    public static ArrayList<Tile> captureScroll(ScrollView scroll, int fallback, Classifier classifier) {
        return captureScroll(scroll, scroll, fallback, classifier);
    }

    /** The viewport may be the ScrollView itself or its direct containing frame. */
    public static ArrayList<Tile> captureScroll(ScrollView scroll, View viewport, int fallback, Classifier classifier) {
        if (scroll.getChildCount() == 0) return null;
        View root = scroll.getChildAt(0);
        int x = root.getLeft() - scroll.getScrollX();
        int y = root.getTop() - scroll.getScrollY();
        if (viewport != scroll) {
            x += scroll.getLeft();
            y += scroll.getTop();
        }
        return capture(root, viewport, x, y, fallback, classifier);
    }

    public static ArrayList<Tile> capture(View root, View viewport, int x, int y,
                                           int fallback, Classifier classifier) {
        if (viewport.getWidth() <= 0 || viewport.getHeight() <= 0) return null;
        ArrayList<Tile> tiles = new ArrayList<>();
        CaptureBudget budget = new CaptureBudget();
        try {
            collect(root, x, y, viewport.getWidth(), viewport.getHeight(), fallback, classifier, tiles, budget);
            tiles.sort((a, b) -> {
                int row = Float.compare(a.bounds.top, b.bounds.top);
                return row != 0 ? row : Float.compare(a.bounds.left, b.bounds.left);
            });
            return tiles;
        } catch (OutOfMemoryError | RuntimeException ignored) {
            // Keep the new live controls usable if capture or sorting fails.
            budget.discard();
            return null;
        }
    }

    private static void collect(View view, int x, int y, int width, int height,
                                int fallback, Classifier classifier, ArrayList<Tile> tiles, CaptureBudget budget) {
        int w = view.getWidth(), h = view.getHeight();
        if (view.getVisibility() != View.VISIBLE || w <= 0 || h <= 0
                || x >= width || x + w <= 0 || y >= height || y + h <= 0) return;
        int kind = classifier.classify(view);
        if (view instanceof OriGramSettingsCapsules.DependencyRows
                && ((OriGramSettingsCapsules.DependencyRows) view).transitioning) {
            kind = ARTWORK;
        }
        if (kind == SECTION_SURFACE && view instanceof OriGramSettingsCapsules.Group) {
            OriGramSettingsCapsules.Group group = (OriGramSettingsCapsules.Group) view;
            View first = group.getChildCount() == 0 ? null : group.getChildAt(0);
            String key = first instanceof android.widget.TextView
                    ? "morph:section:" + ((android.widget.TextView) first).getText() : null;
            // Analytic rounded surface; no raster artwork is needed.
            Tile section = new Tile(null,
                    new RectF(x, y, x + w, y + h), false, false,
                    group.morphSurfaceColor(), view.getAlpha(), key);
            section.sectionSurface = true;
            section.shaped = true;
            section.topRadius = section.bottomRadius = dp(OriGramSettingsCapsules.SECTION_RADIUS_DP);
            tiles.add(section);
            // Capture the children independently; do not bake their labels into the group.
            kind = GROUP;
        }
        boolean splitToggle = kind == LABEL_CAPSULE && view instanceof OriGramToggleButton;
        if (kind == LABEL_CAPSULE) kind = CAPSULE;
        boolean wholeMenuRow = kind == MENU_ROW || kind == MENU_CAPSULE;
        if (wholeMenuRow) kind = kind == MENU_CAPSULE ? CAPSULE : ARTWORK;
        if (kind == GROUP && view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                collect(child, x + child.getLeft() - group.getScrollX(),
                        y + child.getTop() - group.getScrollY(), width, height, fallback, classifier, tiles, budget);
            }
            return;
        }
        if ((long) w * h > (kind == NATIVE_VIEWPORT ? 4_000_000L : 2_000_000L))
            throw new IllegalStateException("Morph control too large");
        Bitmap image = budget.allocate(w, h);
        ShapedRow shape = view instanceof ShapedRow ? (ShapedRow) view : null;
        // A plain solid capsule can expose its surface independently of the artwork.
        // Never strip ripples, gradients, or custom-drawn controls.
        android.graphics.drawable.GradientDrawable solid = null;
        int solidColor = 0, solidAlpha = 255;
        float solidTopRadius = 0f, solidBottomRadius = 0f;
        if (shape == null && kind == CAPSULE && android.os.Build.VERSION.SDK_INT >= 24
                && view.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
            android.graphics.drawable.GradientDrawable candidate =
                    (android.graphics.drawable.GradientDrawable) view.getBackground();
            android.content.res.ColorStateList fill = candidate.getColor();
            float[] corners = candidate.getCornerRadii();
            // The analytic surface supports independent top and bottom corners.
            // Retain truly asymmetric shapes in the original bitmap.
            boolean symmetric = corners == null || (corners.length == 8
                    && corners[0] == corners[1] && corners[0] == corners[2] && corners[0] == corners[3]
                    && corners[4] == corners[5] && corners[4] == corners[6] && corners[4] == corners[7]);
            if (fill != null && symmetric && candidate.getAlpha() == 255) {
                solidColor = fill.getColorForState(view.getDrawableState(), fill.getDefaultColor());
                if (Color.alpha(solidColor) == 255) {
                    solid = candidate;
                    solidAlpha = solid.getAlpha();
                    solidTopRadius = corners == null ? solid.getCornerRadius() : corners[0];
                    solidBottomRadius = corners == null ? solid.getCornerRadius() : corners[4];
                }
            }
        }
        // A section transition finishes before the next capture. Capture the
        // centered caption and icon separately from changing side markers, so
        // a common action keeps its text and icon opaque while it travels.
        boolean menuAction = view.getTag() instanceof String
                && ((String) view.getTag()).startsWith("morph:action:");
        View menuTitle = wholeMenuRow && menuAction ? view.findViewWithTag("morph:menu-title") : null;
        android.widget.TextView[] textViews = menuTitle instanceof android.widget.TextView
                ? new android.widget.TextView[]{(android.widget.TextView) menuTitle}
                : view instanceof OriGramCapsuleSlider
                ? ((OriGramCapsuleSlider) view).morphLabels()
                : view instanceof OriGramDropdown ? ((OriGramDropdown) view).morphLabels()
                : splitToggle ? new android.widget.TextView[]{(OriGramToggleButton) view}
                : (menuAction || !wholeMenuRow && kind == CAPSULE && shape == null) ? findLabels(view) : null;
        // Keep the main action icon as an independent layer. Its horizontal
        // position changes with the centered title's width, not its identity.
        View menuIcon = menuAction ? view.findViewWithTag("morph:menu-icon") : null;
        Label iconLabel = menuIcon == null ? null : captureMenuIcon(view, menuIcon, budget);
        Label[] labels = textViews == null && !menuAction ? null
                : new Label[(textViews == null ? 0 : textViews.length) + (menuAction ? 1 : 0)];
        if (menuAction && labels != null) labels[labels.length - 1] = iconLabel;
        if (textViews != null) {
            for (int i = 0; i < textViews.length; i++) labels[i] = captureLabel(view, textViews[i], menuAction, budget);
        }
        if (shape != null) shape.setMorphArtworkOnly(true);
        if (solid != null) solid.setAlpha(0);
        try {
            if (textViews != null) {
                for (int i = 0; i < textViews.length; i++)
                    if (labels[i] != null) {
                        if (splitToggle && textViews[i] == view) ((OriGramToggleButton) view).setMorphLabelHidden(true);
                        else textViews[i].setVisibility(View.INVISIBLE);
                    }
            }
            if (iconLabel != null) menuIcon.setVisibility(View.INVISIBLE);
            view.draw(new Canvas(image));
        } finally {
            // Restore only views that were visible when captured. No live label
            // is allowed to be substituted for an animated snapshot.
            if (textViews != null) {
                for (int i = 0; i < textViews.length; i++)
                    if (labels[i] != null) {
                        if (splitToggle && textViews[i] == view) ((OriGramToggleButton) view).setMorphLabelHidden(false);
                        else textViews[i].setVisibility(View.VISIBLE);
                    }
            }
            if (iconLabel != null) menuIcon.setVisibility(View.VISIBLE);
            if (solid != null) solid.setAlpha(solidAlpha);
            if (shape != null) shape.setMorphArtworkOnly(false);
        }
        int surface = shape != null ? shape.morphSurface()
                : solid != null ? solidColor : image.getPixel(w / 2, Math.min(dp(2), h - 1));
        if (Color.alpha(surface) != 255) surface = fallback;
        Tile tile = new Tile(image, new RectF(x, y, x + w, y + h),
                kind == CAPSULE, kind == NATIVE_VIEWPORT, surface, view.getAlpha(),
                view.getTag() instanceof String && ((String) view.getTag()).startsWith("morph:")
                        ? (String) view.getTag() : null);
        if (shape != null) {
            tile.shaped = true;
            tile.topRadius = shape.morphTopRadius();
            tile.bottomRadius = shape.morphBottomRadius();
        } else if (solid != null) {
            tile.shaped = true;
            tile.topRadius = solidTopRadius;
            tile.bottomRadius = solidBottomRadius;
        } else if (tile.capsule) {
            // Ripple/selector and custom backgrounds are kept in the bitmap,
            // but still participate in the same rounded geometry as solid ones.
            tile.topRadius = tile.bottomRadius = dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP);
        }
        tile.labels = labels;
        tiles.add(tile);
    }

    private static android.widget.TextView[] findLabels(View root) {
        ArrayList<android.widget.TextView> result = new ArrayList<>();
        collectLabels(root, result);
        return result.isEmpty() ? null : result.toArray(new android.widget.TextView[0]);
    }

    private static void collectLabels(View parent, ArrayList<android.widget.TextView> result) {
        if (!(parent instanceof ViewGroup) || parent.getVisibility() != View.VISIBLE) return;
        ViewGroup group = (ViewGroup) parent;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            // A custom TextView can also draw its own button/icon/background;
            // keep those intact instead of treating them as plain labels.
            if (child.getClass() == android.widget.TextView.class && child.getBackground() == null
                    && !child.isClickable()) {
                result.add((android.widget.TextView) child);
            } else if (child instanceof ViewGroup) {
                collectLabels(child, result);
            }
        }
    }

    private static Label captureMenuIcon(View root, View icon, CaptureBudget budget) {
        if (icon.getVisibility() != View.VISIBLE || icon.getWidth() <= 0 || icon.getHeight() <= 0) return null;
        float x = 0, y = 0, alpha = 1f;
        View child = icon;
        while (child != root) {
            if (!(child.getParent() instanceof View)) return null;
            View parent = (View) child.getParent();
            if (parent.getVisibility() != View.VISIBLE) return null;
            x += child.getX() - parent.getScrollX();
            y += child.getY() - parent.getScrollY();
            alpha *= child.getAlpha();
            child = parent;
        }
        Bitmap bitmap = budget.allocate(icon.getWidth(), icon.getHeight());
        icon.draw(new Canvas(bitmap));
        return new Label(bitmap, x + icon.getWidth() / 2f - root.getWidth() / 2f,
                y + icon.getHeight() / 2f - root.getHeight() / 2f, alpha, null);
    }

    private static Label captureLabel(View root, android.widget.TextView text, boolean menuAction, CaptureBudget budget) {
        if (text.getVisibility() != View.VISIBLE || text.getWidth() <= 0 || text.getHeight() <= 0
                || text.getText().length() == 0) return null;
        float x = 0, y = 0, alpha = 1f;
        View child = text;
        while (child != root) {
            if (!(child.getParent() instanceof View)) return null;
            View parent = (View) child.getParent();
            if (parent.getVisibility() != View.VISIBLE) return null;
            x += child.getX() - parent.getScrollX();
            y += child.getY() - parent.getScrollY();
            alpha *= child.getAlpha();
            child = parent;
        }
        Bitmap bitmap = budget.allocate(text.getWidth(), text.getHeight());
        Canvas labelCanvas = new Canvas(bitmap);
        // For ordinary one-line labels, capture glyphs directly. A newly laid
        // out TextView can still have stale drawing state on the first pre-draw.
        CharSequence value = text.getText();
        if (text == root && text instanceof OriGramToggleButton) {
            ((OriGramToggleButton) text).drawMorphLabel(labelCanvas);
        } else if ((menuAction || text instanceof OriGramValueText)
                && value.toString().indexOf('\n') < 0) {
            // A TextView can have the correct layout but stale drawing state
            // during RecyclerView rebinding or pre-draw. Rasterize the actual
            // caption or settings value with a fresh paint for both ends of a
            // section morph, including styled values and freshly attached rows.
            android.text.TextPaint ink = new android.text.TextPaint(text.getPaint());
            ink.setShader(null);
            ink.setXfermode(null);
            ink.setColorFilter(null);
            ink.setColor(text.getCurrentTextColor());
            ink.setTextAlign(Paint.Align.LEFT);
            int left = text.getCompoundPaddingLeft();
            int available = Math.max(1, text.getWidth() - left - text.getCompoundPaddingRight());
            android.text.StaticLayout line = android.text.StaticLayout.Builder
                    .obtain(value, 0, value.length(), ink, available)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(1)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .setIncludePad(text.getIncludeFontPadding())
                    .build();
            int baseline = text.getBaseline();
            if (baseline <= 0 || baseline > text.getHeight()) baseline = Math.round(
                    (text.getHeight() - line.getHeight()) / 2f) + line.getLineBaseline(0);
            labelCanvas.translate(left, baseline - line.getLineBaseline(0));
            line.draw(labelCanvas);
        } else if (!(value instanceof android.text.Spanned) && value.toString().indexOf('\n') < 0
                && text.getLayout() != null && text.getLayout().getLineCount() == 1
                && (text.getGravity() & android.view.Gravity.HORIZONTAL_GRAVITY_MASK) == android.view.Gravity.CENTER_HORIZONTAL) {
            android.text.TextPaint ink = new android.text.TextPaint(text.getPaint());
            ink.setShader(null);
            ink.setXfermode(null);
            ink.setColor(text.getCurrentTextColor());
            ink.setTextAlign(Paint.Align.CENTER);
            int left = text.getCompoundPaddingLeft(), right = text.getWidth() - text.getCompoundPaddingRight();
            CharSequence shown = android.text.TextUtils.ellipsize(value, ink, Math.max(1, right - left),
                    android.text.TextUtils.TruncateAt.END);
            labelCanvas.drawText(shown.toString(), (left + right) / 2f, text.getBaseline(), ink);
        } else {
            text.draw(labelCanvas);
        }
        return new Label(bitmap, x + text.getWidth() / 2f - root.getWidth() / 2f,
                y + text.getHeight() / 2f - root.getHeight() / 2f, alpha,
                menuAction ? value.toString() : null);
    }

    private static final class Label {
        Bitmap image;
        final float x, y, alpha;
        final String menuText;
        Label(Bitmap image, float x, float y, float alpha, String menuText) {
            this.image = image;
            this.x = x;
            this.y = y;
            this.alpha = alpha;
            this.menuText = menuText;
        }
    }

    /** Draw a snapshot in stationary viewport coordinates, regardless of scroll position. */
    public static void drawScroll(Canvas canvas, ScrollView scroll, Motion motion) {
        int save = canvas.save();
        canvas.translate(scroll.getScrollX(), scroll.getScrollY());
        canvas.clipRect(0, 0, scroll.getWidth(), scroll.getHeight());
        motion.draw(canvas);
        canvas.restoreToCount(save);
    }

    /** Move independently captured viewports into one overlay coordinate system. */
    public static void appendOffset(ArrayList<Tile> destination, ArrayList<Tile> source,
                                    int x, int y, int width, int height) {
        for (Tile tile : source) {
            RectF bounds = new RectF(tile.bounds);
            bounds.offset(x, y);
            Tile copy = new Tile(tile.image, bounds, tile.capsule, tile.nativeViewport,
                    tile.surface, tile.alpha, tile.key);
            copy.viewport = new RectF(x, y, x + width, y + height);
            copy.labels = tile.labels;
            copy.shaped = tile.shaped;
            copy.sectionSurface = tile.sectionSurface;
            copy.topRadius = tile.topRadius;
            copy.bottomRadius = tile.bottomRadius;
            copy.menuSurfaceAlpha = tile.menuSurfaceAlpha;
            destination.add(copy);
        }
    }

    public static final class Tile {
        Bitmap image;
        final RectF bounds;
        final boolean capsule, nativeViewport;
        final int surface;
        final float alpha;
        final String key;
        RectF viewport;
        boolean shaped;
        boolean sectionSurface;
        Label[] labels;
        float topRadius, bottomRadius;
        // Interrupted menu artwork already contains its opacity; the surface does not.
        float menuSurfaceAlpha = -1f;

        Tile(Bitmap image, RectF bounds, boolean capsule, boolean nativeViewport, int surface, float alpha, String key) {
            this.image = image;
            this.bounds = bounds;
            this.capsule = capsule;
            this.nativeViewport = nativeViewport;
            this.surface = surface;
            this.alpha = alpha;
            this.key = key;
        }
    }

    public static final class Motion {
        final ArrayList<Tile> from;
        ArrayList<Tile> to;
        final ArrayList<Tile[]> pairs = new ArrayList<>();
        final java.util.IdentityHashMap<Tile, Tile> unchangedArtwork = new java.util.IdentityHashMap<>();
        final java.util.IdentityHashMap<Label, Label> unchangedLabels = new java.util.IdentityHashMap<>();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF labelRect = new RectF();
        private final RectF imageRect = new RectF();
        private final RectF blendRect = new RectF();
        private final RectF blendSecond = new RectF();
        final PorterDuffXfermode additive = new PorterDuffXfermode(PorterDuff.Mode.ADD);
        final RectF rect = new RectF();
        final RectF viewport = new RectF();
        final Path clip = new Path();
        final float[] radii = new float[8];
        private float progress;
        private String flyingKey;
        private boolean flyingBehind;
        private boolean orderedSlots;
        private boolean menuRows;
        private boolean sequentialLabelChanges;
        private boolean sectionRows;
        private final ArrayList<SectionBand> sectionBands = new ArrayList<>();
        private final RectF sectionFrame = new RectF(), sectionCell = new RectF();

        /** Settings tabs align whole visual rows, not unrelated nearby controls. */
        public void setSectionRows(boolean value) { sectionRows = value; }
        private String detachedMenuSurfaceKey;
        private final RectF joinedMenuFrom = new RectF(), joinedMenuTo = new RectF();
        private int joinedMenuFromColor, joinedMenuToColor;
        private final ArrayList<MenuSlot> menuSlots = new ArrayList<>();
        private boolean reorderedMenuRows, singleColumnMenu;
        // Scratch rectangles are owned by this UI-thread motion, never by a
        // published snapshot. Keep the union separate from individual cells.
        private final RectF menuRunBounds = new RectF();
        private final RectF joinedMenuFrame = new RectF();
        private final RectF naturalArtworkBounds = new RectF();
        private final RectF behindBounds = new RectF();

        /** Section rows move as indivisible surfaces and artwork. */
        public void setMenuRows(boolean value) { menuRows = value; }

        /** Weather labels fade out/in independently rather than double-exposing text. */
        public void setSequentialLabelChanges(boolean value) { sequentialLabelChanges = value; }

        /** The editor's action card is one surface; the reaction capsule is separate. */
        public void setJoinedMenuSurface(String detachedKey) { detachedMenuSurfaceKey = detachedKey; }

        /** Section switches change the list itself; do not send unrelated rows through one another. */
        public void setOrderedSlots(boolean value) { orderedSlots = value; }

        public void setFlyingKey(String key) { flyingKey = key; }

        public void setFlyingBehind(String key) {
            flyingKey = key;
            flyingBehind = true;
        }

        public void setProgress(float value) { progress = Math.max(0f, Math.min(1f, value)); }

        public Motion(ArrayList<Tile> from) { this.from = from; }

        public void setTarget(ArrayList<Tile> target) {
            to = target;
            pairs.clear();
            unchangedArtwork.clear();
            unchangedLabels.clear();
            menuSlots.clear();
            reorderedMenuRows = false;
            singleColumnMenu = singleColumn(from) && singleColumn(to);
            sectionBands.clear();
            if (sectionRows && flyingKey == null) {
                buildSectionBands();
                return;
            }
            if (menuRows && flyingKey == null) {
                // Keep the ordered insertion/removal slots for moved actions too.
                // Joining them creates intersecting trajectories: the transparent
                // artwork of a moved row then overlaps its neighbours' captions.
                // The sequential slots already ensure that its old and new artwork
                // are never visible simultaneously, while the other rows still morph.
                buildMenuSlots();
                if (detachedMenuSurfaceKey != null) {
                    joinedMenuFromColor = collectJoinedMenuBounds(from, joinedMenuFrom);
                    joinedMenuToColor = collectJoinedMenuBounds(to, joinedMenuTo);
                }
                return;
            }
            if (orderedSlots && flyingKey == null) {
                // Both snapshots are already sorted by visual position. Interpolate each
                // row slot, not the identity of an action in a different section.
                int count = Math.max(from.size(), to.size());
                for (int i = 0; i < count; i++) {
                    Tile old = i < from.size() ? from.get(i) : null;
                    Tile next = i < to.size() ? to.get(i) : null;
                    if (old != null && next != null && (old.capsule != next.capsule
                            || old.nativeViewport != next.nativeViewport || old.shaped != next.shaped)) {
                        addPair(old, null);
                        addPair(null, next);
                    } else addPair(old, next);
                }
                return;
            }
            boolean[] used = new boolean[to.size()];
            // Match nearby visual positions. Section labels never morph into buttons.
            for (Tile old : from) {
                int best = -1;
                float score = Float.MAX_VALUE;
                for (int i = 0; i < to.size(); i++) {
                    Tile next = to.get(i);
                    if (used[i] || old.sectionSurface != next.sectionSurface || old.capsule != next.capsule || old.nativeViewport != next.nativeViewport
                            || (!old.capsule && old.shaped != next.shaped)) continue;
                    // Explicit identity wins over proximity, even across a long reorder.
                    if (old.key != null || next.key != null) {
                        if (old.key != null && old.key.equals(next.key)) {
                            best = i;
                            break;
                        }
                        continue;
                    }
                    float dy = Math.abs(old.bounds.centerY() - next.bounds.centerY());
                    float dx = Math.abs(old.bounds.centerX() - next.bounds.centerX());
                    float cost = dy + dx * .55f + Math.abs(old.bounds.width() - next.bounds.width()) * .10f;
                    if (dy <= dp(100) && cost < score) { best = i; score = cost; }
                }
                Tile next = best < 0 ? null : to.get(best);
                if (best >= 0) used[best] = true;
                addPair(old, next);
            }
            for (int i = 0; i < to.size(); i++) {
                if (!used[i]) addPair(null, to.get(i));
            }
        }

        private void addPair(Tile old, Tile next) {
            if (old != null && next != null && !old.nativeViewport && old.alpha == next.alpha
                    && old.image != null && next.image != null
                    && old.image.getWidth() == next.image.getWidth()
                    && old.image.getHeight() == next.image.getHeight()
                    && (old.image == next.image || old.image.sameAs(next.image))) {
                unchangedArtwork.put(old, next);
                // Both snapshots have identical pixels. Share the bitmap rather
                // than retaining a second copy for the rest of the transition.
                // Never recycle a published bitmap: it may be in a display list
                // or an interrupted transition snapshot.
                next.image = old.image;
            }
            if (old != null && next != null && old.labels != null && next.labels != null) {
                for (int i = 0; i < Math.min(old.labels.length, next.labels.length); i++) {
                    Label a = old.labels[i], b = next.labels[i];
                    if (a != null && b != null && a.image.getWidth() == b.image.getWidth()
                            && a.image.getHeight() == b.image.getHeight()
                            && (a.image == b.image || a.image.sameAs(b.image))) {
                        unchangedLabels.put(a, b);
                        b.image = a.image;
                    }
                }
            }
            pairs.add(new Tile[]{old, next});
        }

        private float ease(float t) {
            t = Math.max(0f, Math.min(1f, t));
            return t * t * (3f - 2f * t);
        }

        private float mix(float a, float b, float t) { return a + (b - a) * t; }

        private void imageBounds(Tile tile, RectF bounds, RectF result) {
            float hw = tile.image.getWidth() / 2f, hh = tile.image.getHeight() / 2f;
            float cx = bounds.centerX(), cy = bounds.centerY();
            result.set(cx - hw, cy - hh, cx + hw, cy + hh);
        }

        private void image(Canvas canvas, Tile tile, RectF bounds, float opacity) {
            if (tile.sectionSurface || tile.image == null) return;
            int alpha = Math.round(255f * tile.alpha * opacity);
            if (alpha <= 0) return;
            paint.setAlpha(alpha);
            // Keep text/icons at natural size while the capsule changes shape.
            imageBounds(tile, bounds, imageRect);
            canvas.drawBitmap(tile.image, null, imageRect, paint);
        }

        /** Only a genuine two-image blend needs an isolated additive layer. */
        private void blendArtwork(Canvas canvas, Tile old, Tile next, RectF bounds, float t) {
            boolean drawOld = !old.sectionSurface && old.image != null
                    && Math.round(255f * old.alpha * (1f - t)) > 0;
            boolean drawNext = !next.sectionSurface && next.image != null
                    && Math.round(255f * next.alpha * t) > 0;
            if (!drawOld && !drawNext) return;
            if (!drawOld || !drawNext) {
                int save = canvas.save();
                canvas.clipRect(bounds);
                if (drawOld) image(canvas, old, bounds, 1f - t);
                else image(canvas, next, bounds, t);
                canvas.restoreToCount(save);
                return;
            }
            imageBounds(old, bounds, blendRect);
            imageBounds(next, bounds, blendSecond);
            blendRect.union(blendSecond);
            if (!blendRect.intersect(bounds)) return;
            int layer = canvas.saveLayer(blendRect, null);
            image(canvas, old, bounds, 1f - t);
            paint.setXfermode(additive);
            image(canvas, next, bounds, t);
            paint.setXfermode(null);
            canvas.restoreToCount(layer);
        }

        private Label labelAt(Tile tile, int i) {
            return tile != null && tile.labels != null && i < tile.labels.length ? tile.labels[i] : null;
        }

        private void labelBounds(Label label, RectF bounds, float x, float y, RectF result) {
            // Keep the entire subtitle visible even when the new capsule is taller.
            // Shrink only if it physically cannot fit, not for ordinary height changes.
            float scale = Math.min(1f, Math.min(bounds.width() / label.image.getWidth(),
                    bounds.height() / label.image.getHeight()));
            float hw = label.image.getWidth() * scale / 2f;
            float hh = label.image.getHeight() * scale / 2f;
            float cx = Math.max(bounds.left + hw, Math.min(bounds.right - hw, bounds.centerX() + x));
            float cy = Math.max(bounds.top + hh, Math.min(bounds.bottom - hh, bounds.centerY() + y));
            result.set(cx - hw, cy - hh, cx + hw, cy + hh);
        }

        private void drawLabel(Canvas canvas, Label label, RectF bounds,
                               float x, float y, float opacity, float tileAlpha) {
            if (label == null || opacity <= 0f || bounds.isEmpty()) return;
            // Explicit destination rectangle avoids density conversion and
            // nested alpha layers, which can suppress fine subtitle glyphs.
            int alpha = Math.round(255f * opacity * label.alpha * tileAlpha);
            if (alpha <= 0) return;
            labelPaint.setAlpha(alpha);
            labelBounds(label, bounds, x, y, labelRect);
            canvas.drawBitmap(label.image, null, labelRect, labelPaint);
        }

        /** Title and value keep their original baseline spacing and one shared
         * opacity/scale. Clamping their individual bitmaps would stack them
         * on the same baseline in a short intermediate capsule. */
        private void drawLabelGroup(Canvas canvas, Tile tile, RectF bounds, float opacity) {
            if (tile == null || tile.labels == null || opacity <= 0f || bounds.isEmpty()) return;
            float halfWidth = 0f, halfHeight = 0f;
            for (Label label : tile.labels) if (label != null) {
                halfWidth = Math.max(halfWidth, Math.abs(label.x) + label.image.getWidth() / 2f);
                halfHeight = Math.max(halfHeight, Math.abs(label.y) + label.image.getHeight() / 2f);
            }
            if (halfWidth <= 0f || halfHeight <= 0f) return;
            float scale = Math.min(1f, Math.min(bounds.width() / (2f * halfWidth), bounds.height() / (2f * halfHeight)));
            int save = canvas.save();
            canvas.clipRect(bounds);
            canvas.scale(scale, scale, bounds.centerX(), bounds.centerY());
            for (Label label : tile.labels) if (label != null) {
                int alpha = Math.round(255f * opacity * tile.alpha * label.alpha);
                if (alpha <= 0) continue;
                labelPaint.setAlpha(alpha);
                float x = bounds.centerX() + label.x, y = bounds.centerY() + label.y;
                float hw = label.image.getWidth() / 2f, hh = label.image.getHeight() / 2f;
                labelRect.set(x - hw, y - hh, x + hw, y + hh);
                canvas.drawBitmap(label.image, null, labelRect, labelPaint);
            }
            canvas.restoreToCount(save);
        }

        private boolean sameSectionLabels(Tile a, Tile b) {
            if (a.labels == null || b.labels == null || a.labels.length != b.labels.length || a.alpha != b.alpha) return false;
            for (int i = 0; i < a.labels.length; i++) {
                Label old = a.labels[i], next = b.labels[i];
                if (old == null && next == null) continue;
                if (old == null || next == null || unchangedLabels.get(old) != next
                        || old.x != next.x || old.y != next.y || old.alpha != next.alpha) return false;
            }
            return true;
        }

        private void drawLabels(Canvas canvas, Tile old, Tile next, RectF bounds, float t) {
            if ((old == null || old.labels == null) && (next == null || next.labels == null)) return;
            if (sectionRows) {
                if (old != null && next != null) {
                    if (sameSectionLabels(old, next)) {
                        drawLabelGroup(canvas, old, bounds, 1f);
                        return;
                    }
                    if (t < .5f) drawLabelGroup(canvas, old, bounds, sectionOutgoing(t));
                    else drawLabelGroup(canvas, next, bounds, sectionIncoming(t));
                } else {
                    drawLabelGroup(canvas, old != null ? old : next, bounds, old != null ? 1f - t : t);
                }
                return;
            }
            int count = Math.max(old == null || old.labels == null ? 0 : old.labels.length,
                    next == null || next.labels == null ? 0 : next.labels.length);
            for (int i = 0; i < count; i++) {
                Label a = labelAt(old, i), b = labelAt(next, i);
                if (a == null && b == null) continue;
                float x = a == null ? b.x : b == null ? a.x : mix(a.x, b.x, t);
                float y = a == null ? b.y : b == null ? a.y : mix(a.y, b.y, t);
                // An unchanged label moves as one layer. Different text gets
                // its own continuous opacity, independent of the surface.
                if (a != null && b != null && unchangedLabels.get(a) == b && a.alpha == b.alpha) {
                    drawLabel(canvas, a, bounds, x, y, 1f, mix(old.alpha, next.alpha, t));
                } else if (sequentialLabelChanges && a != null && b != null) {
                    // The title and subtitle get their own gentle handoff while
                    // the background continues moving for the entire duration.
                    float outgoing = 1f - ease(Math.min(1f, t / .56f));
                    float incoming = ease(Math.max(0f, (t - .44f) / .56f));
                    drawLabel(canvas, a, bounds, x, y - dp(4) * t, outgoing, old.alpha);
                    drawLabel(canvas, b, bounds, x, y + dp(4) * (1f - t), incoming, next.alpha);
                } else {
                    // A settings subtitle follows the same clock as its capsule.
                    // In particular, sqrt(t) gives newly appearing glyphs a steep
                    // onset; use a continuous symmetric envelope instead. The
                    // same rule covers one-sided labels (e.g. toggle to dropdown).
                    float fade = ease(t);
                    float shift = dp(3);
                    if (a != null) drawLabel(canvas, a, bounds, x, y - shift * t, 1f - fade, old.alpha);
                    if (b != null) drawLabel(canvas, b, bounds, x, y + shift * (1f - t),
                            fade, next.alpha);
                }
            }
        }

        public void draw(Canvas canvas) {
            if (to == null || progress <= 0f || progress >= 1f) {
                ArrayList<Tile> endpoint = progress >= 1f && to != null ? to : from;
                // All group backgrounds are behind every control, including
                // controls traveling across a section boundary.
                for (int layer = 0; layer < 2; layer++) for (Tile tile : endpoint) {
                    if (tile.sectionSurface != (layer == 0)) continue;
                    int save = canvas.save();
                    if (tile.viewport != null) canvas.clipRect(tile.viewport);
                    if (tile.shaped) rowSurface(canvas, tile.bounds, tile.topRadius, tile.bottomRadius, tile.surface, surfaceAlpha(tile));
                    image(canvas, tile, tile.bounds, 1f);
                    drawLabels(canvas, tile, null, tile.bounds, 0f);
                    canvas.restoreToCount(save);
                }
                return;
            }
            float t = ease(progress);
            if (sectionRows && flyingKey == null) {
                drawSectionBands(canvas, t);
                return;
            }
            if (menuRows && flyingKey == null) {
                drawMenuSlots(canvas, t);
                return;
            }
            if (flyingBehind) {
                for (Tile[] pair : pairs) if (isFlying(pair)) drawBehind(canvas, pair[0], pair[1], progress);
            }
            for (Tile[] pair : pairs) if (isSectionPair(pair)) drawPair(canvas, pair[0], pair[1], t);
            for (Tile[] pair : pairs) if (!isSectionPair(pair) && pair[1] == null && !isFlying(pair)) drawPair(canvas, pair[0], null, t);
            for (Tile[] pair : pairs) if (!isSectionPair(pair) && pair[0] != null && pair[1] != null && !isFlying(pair)) drawPair(canvas, pair[0], pair[1], t);
            for (Tile[] pair : pairs) if (!isSectionPair(pair) && pair[0] == null && !isFlying(pair)) drawPair(canvas, null, pair[1], t);
            // The transferred row travels above both panels and never under its neighbors.
            if (!flyingBehind) for (Tile[] pair : pairs) if (isFlying(pair)) drawPair(canvas, pair[0], pair[1], t);
        }

        private boolean isSectionPair(Tile[] pair) {
            return (pair[0] != null ? pair[0] : pair[1]).sectionSurface;
        }

        private static final class MenuSlot {
            final Tile old, next;
            final RectF start, end;
            final boolean sequential;
            final RectF frameBounds = new RectF();
            float frameProgress = Float.NaN;
            MenuSlot(Tile old, Tile next, RectF start, RectF end, boolean sequential) {
                this.old = old;
                this.next = next;
                this.start = start;
                this.end = end;
                this.sequential = sequential;
            }
        }

        private boolean sameRow(Tile a, Tile b) {
            return a.key != null && a.key.equals(b.key)
                    && a.capsule == b.capsule && a.nativeViewport == b.nativeViewport
                    && a.shaped == b.shaped;
        }

        private boolean singleColumn(ArrayList<Tile> tiles) {
            for (int i = 1; i < tiles.size(); i++)
                if (tiles.get(i).bounds.top < tiles.get(i - 1).bounds.bottom - .01f) return false;
            return true;
        }

        private RectF collapsed(ArrayList<Tile> rows, int index, Tile tile) {
            float y = index < rows.size() ? rows.get(index).bounds.top
                    : rows.isEmpty() ? tile.bounds.top : rows.get(rows.size() - 1).bounds.bottom;
            // An empty list has a single insertion anchor, not one anchor per action.
            if (rows.isEmpty()) y = 0f;
            return new RectF(tile.bounds.left, y, tile.bounds.right, y);
        }

        private boolean containsRow(ArrayList<Tile> rows, Tile tile) {
            for (Tile row : rows) if (sameRow(row, tile)) return true;
            return false;
        }

        private void matchMenuSlot(Tile a, Tile b, boolean replacement) {
            menuSlots.add(new MenuSlot(a, b, a.bounds, b.bounds, replacement));
            addPair(a, b);
        }

        /** Horizontal cells share a vertical band. Align bands before aligning
         * their cells, so adding a single horizontal group cannot turn the
         * entire menu into two fading snapshots. */
        private ArrayList<ArrayList<Tile>> menuBands(ArrayList<Tile> tiles) {
            ArrayList<ArrayList<Tile>> bands = new ArrayList<>();
            float bottom = -Float.MAX_VALUE;
            for (Tile tile : tiles) {
                if (bands.isEmpty() || tile.bounds.top >= bottom - .01f) {
                    bands.add(new ArrayList<>());
                    bottom = tile.bounds.bottom;
                } else {
                    bottom = Math.max(bottom, tile.bounds.bottom);
                }
                bands.get(bands.size() - 1).add(tile);
            }
            for (ArrayList<Tile> band : bands)
                band.sort((x, y) -> Float.compare(x.bounds.left, y.bounds.left));
            return bands;
        }

        private static final class SectionBand {
            final ArrayList<Tile> old, next;
            final RectF start, end;
            SectionBand(ArrayList<Tile> old, ArrayList<Tile> next, RectF start, RectF end) {
                this.old = old; this.next = next; this.start = start; this.end = end;
            }
        }

        private RectF bandBounds(ArrayList<Tile> band) {
            RectF result = new RectF();
            for (Tile tile : band) result.union(tile.bounds);
            return result;
        }

        private RectF collapsedSectionBand(ArrayList<ArrayList<Tile>> bands, RectF other) {
            float y = bands.isEmpty() ? other.top : bandBounds(bands.get(bands.size() - 1)).bottom;
            return new RectF(other.left, y, other.right, y);
        }

        private ArrayList<Tile> sectionTiles(ArrayList<Tile> source, boolean surfaces) {
            ArrayList<Tile> result = new ArrayList<>();
            for (Tile tile : source) if (tile.sectionSurface == surfaces) result.add(tile);
            return result;
        }

        private void buildSectionBands() {
            // Section surfaces overlap their children by design. Never put
            // them in the same visual band, or the whole page becomes one row.
            ArrayList<Tile> oldSurfaces = sectionTiles(from, true), nextSurfaces = sectionTiles(to, true);
            for (int i = 0; i < Math.max(oldSurfaces.size(), nextSurfaces.size()); i++)
                addPair(i < oldSurfaces.size() ? oldSurfaces.get(i) : null,
                        i < nextSurfaces.size() ? nextSurfaces.get(i) : null);
            ArrayList<ArrayList<Tile>> old = menuBands(sectionTiles(from, false)),
                    next = menuBands(sectionTiles(to, false));
            int count = Math.max(old.size(), next.size());
            for (int i = 0; i < count; i++) {
                ArrayList<Tile> a = i < old.size() ? old.get(i) : null;
                ArrayList<Tile> b = i < next.size() ? next.get(i) : null;
                RectF start = a == null ? null : bandBounds(a);
                RectF end = b == null ? null : bandBounds(b);
                if (start == null) start = collapsedSectionBand(old, end);
                if (end == null) end = collapsedSectionBand(next, start);
                sectionBands.add(new SectionBand(a, b, start, end));
                if (a != null && b != null) {
                    for (int j = 0; j < Math.min(a.size(), b.size()); j++) addPair(a.get(j), b.get(j));
                }
            }
        }

        // A brief, non-overlapping handoff avoids unreadable double exposure.
        // The capsule geometry continues to morph for the whole transition.
        private float sectionOutgoing(float t) { return ease((.5f - t) / .32f); }
        private float sectionIncoming(float t) { return ease((t - .5f) / .32f); }

        private void drawSectionBands(Canvas canvas, float t) {
            // All section surfaces stay behind the moving rows and captions.
            for (Tile[] pair : pairs) if (isSectionPair(pair)) drawPair(canvas, pair[0], pair[1], t);
            for (SectionBand band : sectionBands) {
                sectionFrame.set(mix(band.start.left, band.end.left, t),
                        mix(band.start.top, band.end.top, t),
                        mix(band.start.right, band.end.right, t),
                        mix(band.start.bottom, band.end.bottom, t));
                if (sectionFrame.isEmpty()) continue;
                int save = canvas.save();
                canvas.clipRect(sectionFrame);
                if (band.old != null && band.next != null) {
                    int count = Math.max(band.old.size(), band.next.size());
                    for (int i = 0; i < count; i++) {
                        Tile a = i < band.old.size() ? band.old.get(i) : null;
                        Tile b = i < band.next.size() ? band.next.get(i) : null;
                        if (a != null && b != null) {
                            if (a.capsule != b.capsule || a.shaped != b.shaped) {
                                // A heading and a control do not share an opaque
                                // surface. Hand them off in one interpolated slot.
                                sectionCell.set(mix(a.bounds.left, b.bounds.left, t),
                                        mix(a.bounds.top, b.bounds.top, t),
                                        mix(a.bounds.right, b.bounds.right, t),
                                        mix(a.bounds.bottom, b.bounds.bottom, t));
                                drawSectionCell(canvas, t < .5f ? a : b, sectionCell,
                                        t < .5f ? sectionOutgoing(t) : sectionIncoming(t));
                            } else {
                                drawPair(canvas, a, b, t);
                            }
                        } else {
                            // Extra cells grow from or collapse into the band's
                            // right edge as the preceding cell changes width.
                            // The interpolated cell boundaries cannot intersect.
                            RectF start = a == null ? band.start : a.bounds;
                            RectF end = b == null ? band.end : b.bounds;
                            sectionCell.set(mix(a == null ? start.right : start.left, b == null ? end.right : end.left, t),
                                    mix(start.top, end.top, t), mix(start.right, end.right, t),
                                    mix(start.bottom, end.bottom, t));
                            drawSectionCell(canvas, a != null ? a : b, sectionCell, a != null ? 1f - t : t);
                        }
                    }
                } else {
                    if (band.old != null) drawSectionSide(canvas, band.old, band.start, sectionFrame, 1f - t);
                    if (band.next != null) drawSectionSide(canvas, band.next, band.end, sectionFrame, t);
                }
                canvas.restoreToCount(save);
            }
        }

        private void drawSectionSide(Canvas canvas, ArrayList<Tile> tiles, RectF source, RectF target, float opacity) {
            if (source.isEmpty() || opacity <= 0f) return;
            for (Tile tile : tiles) {
                sectionCell.set(
                        target.left + (tile.bounds.left - source.left) * target.width() / source.width(),
                        target.top + (tile.bounds.top - source.top) * target.height() / source.height(),
                        target.left + (tile.bounds.right - source.left) * target.width() / source.width(),
                        target.top + (tile.bounds.bottom - source.top) * target.height() / source.height());
                drawSectionCell(canvas, tile, sectionCell, opacity);
            }
        }

        private void drawSectionCell(Canvas canvas, Tile tile, RectF bounds, float opacity) {
            if (bounds.isEmpty() || opacity <= 0f) return;
            int save = canvas.save();
            canvas.clipRect(bounds);
            if (tile.shaped || tile.capsule)
                rowSurface(canvas, bounds, tile.topRadius, tile.bottomRadius, tile.surface, tile.alpha * opacity);
            drawMenuSingleArtwork(canvas, tile, bounds, opacity);
            canvas.restoreToCount(save);
        }

        private int sharedBandActions(ArrayList<Tile> a, ArrayList<Tile> b) {
            int shared = 0;
            for (Tile tile : a) if (containsRow(b, tile)) shared++;
            return shared;
        }

        private RectF collapsedBand(ArrayList<ArrayList<Tile>> bands, int index, Tile tile) {
            float y = bands.isEmpty() ? 0f : index < bands.size()
                    ? bands.get(index).get(0).bounds.top
                    : bands.get(bands.size() - 1).get(0).bounds.bottom;
            return new RectF(tile.bounds.left, y, tile.bounds.right, y);
        }

        private RectF collapsedCell(ArrayList<Tile> band, int index) {
            Tile edge = band.get(Math.min(index, band.size() - 1));
            float x = index < band.size() ? edge.bounds.left : edge.bounds.right;
            return new RectF(x, edge.bounds.top, x, edge.bounds.bottom);
        }

        private void matchBandCells(ArrayList<Tile> old, ArrayList<Tile> next) {
            int n = old.size(), k = next.size();
            int[][] lcs = new int[n + 1][k + 1];
            for (int i = n - 1; i >= 0; i--)
                for (int j = k - 1; j >= 0; j--)
                    lcs[i][j] = sameRow(old.get(i), next.get(j))
                            ? 1 + lcs[i + 1][j + 1] : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            int i = 0, j = 0;
            while (i < n || j < k) {
                Tile a = i < n ? old.get(i) : null, b = j < k ? next.get(j) : null;
                if (a != null && b != null && sameRow(a, b)) {
                    matchMenuSlot(a, b, false);
                    i++; j++;
                } else if (a != null && (b == null || lcs[i + 1][j] >= lcs[i][j + 1])) {
                    menuSlots.add(new MenuSlot(a, null, a.bounds, collapsedCell(next, j), containsRow(to, a)));
                    i++;
                } else {
                    menuSlots.add(new MenuSlot(null, b, collapsedCell(old, i), b.bounds, containsRow(from, b)));
                    j++;
                }
            }
        }

        private void buildBandedMenuSlots() {
            ArrayList<ArrayList<Tile>> old = menuBands(from), next = menuBands(to);
            int n = old.size(), k = next.size();
            int[][] score = new int[n + 1][k + 1];
            for (int i = n - 1; i >= 0; i--) {
                for (int j = k - 1; j >= 0; j--) {
                    int shared = sharedBandActions(old.get(i), next.get(j));
                    score[i][j] = Math.max(score[i + 1][j], score[i][j + 1]);
                    if (shared > 0) score[i][j] = Math.max(score[i][j], shared + score[i + 1][j + 1]);
                }
            }
            int i = 0, j = 0;
            while (i < n || j < k) {
                ArrayList<Tile> a = i < n ? old.get(i) : null, b = j < k ? next.get(j) : null;
                int shared = a != null && b != null ? sharedBandActions(a, b) : 0;
                if (shared > 0 && score[i][j] == shared + score[i + 1][j + 1]) {
                    matchBandCells(a, b);
                    i++; j++;
                } else if (a != null && (b == null || score[i + 1][j] >= score[i][j + 1])) {
                    for (Tile tile : a)
                        menuSlots.add(new MenuSlot(tile, null, tile.bounds, collapsedBand(next, j, tile), containsRow(to, tile)));
                    i++;
                } else {
                    for (Tile tile : b)
                        menuSlots.add(new MenuSlot(null, tile, collapsedBand(old, i, tile), tile.bounds, containsRow(from, tile)));
                    j++;
                }
            }
        }

        private void buildMenuSlots() {
            if (!singleColumnMenu) {
                buildBandedMenuSlots();
                return;
            }
            int n = from.size(), k = to.size();
            int[][] lcs = new int[n + 1][k + 1];
            for (int i = n - 1; i >= 0; i--)
                for (int j = k - 1; j >= 0; j--)
                    lcs[i][j] = sameRow(from.get(i), to.get(j))
                            ? 1 + lcs[i + 1][j + 1] : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
            int i = 0, j = 0;
            // Both ends of the merged slot sequence are ordered. Interpolating
            // their edges therefore cannot put two rows in the same vertical space.
            while (i < n || j < k) {
                Tile a = i < n ? from.get(i) : null, b = j < k ? to.get(j) : null;
                if (a != null && b != null && sameRow(a, b)) {
                    matchMenuSlot(a, b, false);
                    i++; j++;
                } else if (a != null && (b == null || lcs[i + 1][j] >= lcs[i][j + 1])) {
                    menuSlots.add(new MenuSlot(a, null, a.bounds, collapsed(to, j, a), containsRow(to, a)));
                    i++;
                } else {
                    menuSlots.add(new MenuSlot(null, b, collapsed(from, i, b), b.bounds, containsRow(from, b)));
                    j++;
                }
            }
        }

        // LCS reserves non-overlapping slots for insertions/removals. A shared
        // action outside that subsequence is a reorder, not a disappearance.
        private void joinReorderedMenuRows() {
            ArrayList<MenuSlot> moving = new ArrayList<>();
            for (int i = 0; i < menuSlots.size(); i++) {
                MenuSlot leaving = menuSlots.get(i);
                if (leaving.old == null || leaving.next != null) continue;
                for (int j = 0; j < menuSlots.size(); j++) {
                    MenuSlot arriving = menuSlots.get(j);
                    if (arriving.old != null || arriving.next == null
                            || !sameRow(leaving.old, arriving.next)) continue;
                    moving.add(new MenuSlot(leaving.old, arriving.next,
                            leaving.old.bounds, arriving.next.bounds, false));
                    addPair(leaving.old, arriving.next);
                    menuSlots.remove(Math.max(i, j));
                    menuSlots.remove(Math.min(i, j));
                    i = -1;
                    break;
                }
            }
            reorderedMenuRows = !moving.isEmpty();
            // The moving rows travel beneath their stationary neighbors.
            menuSlots.addAll(0, moving);
        }

        /** Read-only for callers: the same cell is visited by contour and artwork passes. */
        private RectF menuBounds(MenuSlot slot, float t) {
            if (slot.frameProgress != t) {
                slot.frameProgress = t;
                slot.frameBounds.set(mix(slot.start.left, slot.end.left, t),
                        mix(slot.start.top, slot.end.top, t),
                        mix(slot.start.right, slot.end.right, t),
                        mix(slot.start.bottom, slot.end.bottom, t));
            }
            return slot.frameBounds;
        }

        private float menuOpacity(MenuSlot slot, float t) {
            if (slot.old != null && slot.next != null) return 1f;
            // Reordered actions may occur in two slots, but never in the same
            // frame: their old instance disappears before the new one appears.
            if (slot.sequential)
                return slot.old != null ? ease(1f - 2f * t) : ease(2f * t - 1f);
            // Independent insertion/removal slots open and close together.
            // Avoid an empty middle phase, even when every action changes.
            return slot.old != null ? 1f - t : t;
        }

        private float surfaceAlpha(Tile tile) {
            return tile.menuSurfaceAlpha >= 0f ? tile.menuSurfaceAlpha : tile.alpha;
        }

        private float menuSurfaceOpacity(MenuSlot slot, float t, float opacity) {
            if (slot.old != null && slot.next != null)
                return mix(surfaceAlpha(slot.old), surfaceAlpha(slot.next), t);
            Tile tile = slot.old != null ? slot.old : slot.next;
            // A collapsing vertical row is still part of the menu surface.
            // Its geometry removes the surface, not the artwork's alpha.
            if (!slot.start.equals(slot.end))
                return surfaceAlpha(tile);
            // Grid fallback has no collapsing geometry.
            return surfaceAlpha(tile) * opacity;
        }

        private float menuRadius(MenuSlot slot, float t, boolean top) {
            Tile a = slot.old, b = slot.next, tile = a != null ? a : b;
            return a != null && b != null
                    ? mix(top ? a.topRadius : a.bottomRadius, top ? b.topRadius : b.bottomRadius, t)
                    : top ? tile.topRadius : tile.bottomRadius;
        }

        private int menuSurfaceColor(MenuSlot slot, float t) {
            return slot.old != null && slot.next != null
                    ? androidx.core.graphics.ColorUtils.blendARGB(slot.old.surface, slot.next.surface, t)
                    : (slot.old != null ? slot.old : slot.next).surface;
        }

        private void drawMenuSingleArtwork(Canvas canvas, Tile tile, RectF bounds, float opacity) {
            if (opacity <= 0f || bounds.isEmpty()) return;
            // The center artwork occupies about half the row height. Keep
            // its natural size until necessary, then shrink it as one piece
            // with its icon and controls rather than clipping the caption.
            float scale = Math.min(1f, Math.min(bounds.width() / tile.bounds.width(),
                    2f * bounds.height() / tile.bounds.height()));
            float visible = opacity;
            int layer = canvas.save();
            canvas.clipRect(bounds);
            canvas.scale(scale, scale, bounds.centerX(), bounds.centerY());
            if (scale < 1f) {
                clip.rewind();
                float radius = Math.min(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), Math.min(bounds.width(), bounds.height()) / 2f);
                clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
                canvas.clipPath(clip);
            }
            RectF natural = naturalArtworkBounds;
            natural.set(bounds.centerX() - tile.bounds.width() / 2f,
                    bounds.centerY() - tile.bounds.height() / 2f,
                    bounds.centerX() + tile.bounds.width() / 2f,
                    bounds.centerY() + tile.bounds.height() / 2f);
            image(canvas, tile, natural, visible);
            if (sectionRows) {
                drawLabelGroup(canvas, tile, natural, visible);
            } else if (tile.labels != null) {
                for (Label label : tile.labels) {
                    if (label != null) drawLabel(canvas, label, natural, label.x, label.y,
                            visible, tile.alpha);
                }
            }
            canvas.restoreToCount(layer);
        }

        private void drawMatchedMenuLabels(Canvas canvas, Tile a, Tile b, RectF bounds, float t) {
            int count = Math.max(a.labels == null ? 0 : a.labels.length,
                    b.labels == null ? 0 : b.labels.length);
            for (int i = 0; i < count; i++) {
                Label old = labelAt(a, i), next = labelAt(b, i);
                if (old != null && next != null && old.menuText != null
                        && old.menuText.equals(next.menuText)) {
                    // Keep one opaque raster for an unchanged caption. Blending
                    // two glyph masks through an additive offscreen layer can
                    // lose fine text on hardware canvases during the morph.
                    float x = mix(old.x, next.x, t), y = mix(old.y, next.y, t);
                    Label stable = old.alpha >= next.alpha ? old : next;
                    drawLabel(canvas, stable, bounds, x, y, 1f, mix(a.alpha, b.alpha, t));
                } else if (old != null && next != null && unchangedLabels.get(old) == next) {
                    drawLabel(canvas, old, bounds, mix(old.x, next.x, t),
                            mix(old.y, next.y, t), 1f, mix(a.alpha, b.alpha, t));
                } else if (old != null && next != null && old.menuText == null && next.menuText == null
                        && a.key != null && a.key.startsWith("morph:action:")) {
                    // Same action icon with a different tint or raster size:
                    // blend at one moving center, never fade the whole icon out.
                    float x = mix(old.x, next.x, t), y = mix(old.y, next.y, t);
                    int oldAlpha = Math.round(255f * (1f - t) * old.alpha * a.alpha);
                    int nextAlpha = Math.round(255f * t * next.alpha * b.alpha);
                    if (oldAlpha <= 0 || nextAlpha <= 0) {
                        if (oldAlpha > 0) drawLabel(canvas, old, bounds, x, y, 1f - t, a.alpha);
                        if (nextAlpha > 0) drawLabel(canvas, next, bounds, x, y, t, b.alpha);
                        continue;
                    }
                    labelBounds(old, bounds, x, y, blendRect);
                    labelBounds(next, bounds, x, y, blendSecond);
                    blendRect.union(blendSecond);
                    if (!blendRect.intersect(bounds)) continue;
                    int layer = canvas.saveLayer(blendRect, null);
                    drawLabel(canvas, old, bounds, x, y, 1f - t, a.alpha);
                    labelPaint.setXfermode(additive);
                    drawLabel(canvas, next, bounds, x, y, t, b.alpha);
                    labelPaint.setXfermode(null);
                    canvas.restoreToCount(layer);
                } else if (t < .5f && old != null) {
                    drawLabel(canvas, old, bounds, old.x, old.y, ease(1f - 2f * t), a.alpha);
                } else if (t >= .5f && next != null) {
                    drawLabel(canvas, next, bounds, next.x, next.y, ease(2f * t - 1f), b.alpha);
                }
            }
        }

        private void drawMenuArtwork(Canvas canvas, MenuSlot slot, RectF bounds, float t, float opacity) {
            Tile a = slot.old, b = slot.next;
            if (a != null && b != null) {
                if (!slot.sequential && sameRow(a, b)) {
                    // Same action: the independent caption and icon stay
                    // visible; only the side controls or other artwork blend.
                    // Unsplit rows retain the safe sequential fallback.
                    int layer = canvas.save();
                    canvas.clipRect(bounds);
                    if (unchangedArtwork.get(a) == b) {
                        image(canvas, a, bounds, 1f);
                    } else if (a.key != null && a.key.startsWith("morph:action:")
                            && a.labels == null && b.labels == null) {
                        // A whole row may have different centered text or controls
                        // in the other section. Never double-expose those glyphs.
                        if (t < .5f) image(canvas, a, bounds, ease(1f - 2f * t));
                        else image(canvas, b, bounds, ease(2f * t - 1f));
                    } else {
                        blendArtwork(canvas, a, b, bounds, t);
                    }
                    drawMatchedMenuLabels(canvas, a, b, bounds, t);
                    canvas.restoreToCount(layer);
                } else {
                    // Different actions/layouts never paint two titles or
                    // icons over one another on the same surface.
                    if (t < .5f) drawMenuSingleArtwork(canvas, a, bounds, ease(1f - 2f * t));
                    else drawMenuSingleArtwork(canvas, b, bounds, ease(2f * t - 1f));
                }
            } else {
                drawMenuSingleArtwork(canvas, a != null ? a : b, bounds, opacity);
            }
        }

        private boolean isContinuousMenuSurface(MenuSlot slot, float t) {
            Tile tile = slot.old != null ? slot.old : slot.next;
            return tile.shaped && tile.key != null && tile.key.startsWith("morph:action:")
                    && menuSurfaceOpacity(slot, t, menuOpacity(slot, t)) >= .999f;
        }

        private float originalMenuRadius(MenuSlot slot, boolean top) {
            float a = slot.old == null ? 0f : top ? slot.old.topRadius : slot.old.bottomRadius;
            float b = slot.next == null ? 0f : top ? slot.next.topRadius : slot.next.bottomRadius;
            return Math.max(a, b);
        }

        private boolean inJoinedMenu(Tile tile) {
            return tile != null && tile.shaped && tile.key != null
                    && tile.key.startsWith("morph:action:") && !tile.key.equals(detachedMenuSurfaceKey);
        }

        private int collectJoinedMenuBounds(ArrayList<Tile> tiles, RectF bounds) {
            bounds.setEmpty();
            int color = Color.TRANSPARENT;
            for (Tile tile : tiles) {
                if (!inJoinedMenu(tile)) continue;
                bounds.union(tile.bounds);
                color = tile.surface;
            }
            return color;
        }

        private void drawJoinedMenuSlots(Canvas canvas, float t) {
            RectF bounds = joinedMenuFrame;
            bounds.set(mix(joinedMenuFrom.left, joinedMenuTo.left, t),
                    mix(joinedMenuFrom.top, joinedMenuTo.top, t),
                    mix(joinedMenuFrom.right, joinedMenuTo.right, t),
                    mix(joinedMenuFrom.bottom, joinedMenuTo.bottom, t));
            int save = canvas.save();
            // The common outer contour is independent of row/cell insertion,
            // including the banded grid fallback. No seams between cells.
            rowSurface(canvas, bounds, dp(12), dp(12),
                    androidx.core.graphics.ColorUtils.blendARGB(joinedMenuFromColor, joinedMenuToColor, t), 1f);
            for (MenuSlot slot : menuSlots) {
                Tile tile = slot.old != null ? slot.old : slot.next;
                if (!inJoinedMenu(tile)) continue;
                RectF cell = menuBounds(slot, t);
                float opacity = menuOpacity(slot, t);
                if (cell.isEmpty() || opacity <= 0f) continue;
                int rowSave = canvas.save();
                canvas.clipRect(cell);
                drawMenuArtwork(canvas, slot, cell, t, opacity);
                canvas.restoreToCount(rowSave);
            }
            canvas.restoreToCount(save);
            // The detached reaction capsule and any other non-card artwork
            // keep their own geometry, opacity and spacing.
            for (MenuSlot slot : menuSlots) {
                Tile tile = slot.old != null ? slot.old : slot.next;
                if (!inJoinedMenu(tile)) drawMenuSlot(canvas, slot, t);
            }
        }

        private void drawMenuSlots(Canvas canvas, float t) {
            if (detachedMenuSurfaceKey != null && !joinedMenuFrom.isEmpty() && !joinedMenuTo.isEmpty()) {
                drawJoinedMenuSlots(canvas, t);
                return;
            }
            if (reorderedMenuRows || !singleColumnMenu) {
                for (MenuSlot slot : menuSlots) drawMenuSlot(canvas, slot, t);
                return;
            }
            // The preview card is one continuous surface, even when its last
            // action is changing. Round the outline of each connected run,
            // not the tiny individual rows inside the run.
            int i = 0;
            while (i < menuSlots.size()) {
                MenuSlot first = menuSlots.get(i);
                RectF bounds = menuRunBounds;
                bounds.set(menuBounds(first, t));
                if (bounds.isEmpty() || !isContinuousMenuSurface(first, t)) {
                    drawMenuSlot(canvas, first, t);
                    i++;
                    continue;
                }
                int color = menuSurfaceColor(first, t);
                float top = originalMenuRadius(first, true);
                float bottom = originalMenuRadius(first, false);
                int j = i + 1;
                while (j < menuSlots.size()) {
                    MenuSlot next = menuSlots.get(j);
                    RectF cell = menuBounds(next, t);
                    if (cell.isEmpty()) { j++; continue; }
                    if (!isContinuousMenuSurface(next, t) || menuSurfaceColor(next, t) != color
                            || Math.abs(cell.left - bounds.left) > 1f
                            || Math.abs(cell.right - bounds.right) > 1f
                            || Math.abs(cell.top - bounds.bottom) > 1f) break;
                    bounds.bottom = cell.bottom;
                    top = Math.max(top, originalMenuRadius(next, true));
                    bottom = Math.max(bottom, originalMenuRadius(next, false));
                    j++;
                }
                if (j == i + 1) {
                    drawMenuSlot(canvas, first, t);
                } else {
                    int save = canvas.save();
                    rowSurface(canvas, bounds, top, bottom, color, 1f);
                    for (int k = i; k < j; k++) {
                        MenuSlot slot = menuSlots.get(k);
                        RectF cell = menuBounds(slot, t);
                        float opacity = menuOpacity(slot, t);
                        if (cell.isEmpty() || opacity <= 0f) continue;
                        int rowSave = canvas.save();
                        canvas.clipRect(cell);
                        drawMenuArtwork(canvas, slot, cell, t, opacity);
                        canvas.restoreToCount(rowSave);
                    }
                    canvas.restoreToCount(save);
                }
                i = j;
            }
        }

        private void drawMenuSlot(Canvas canvas, MenuSlot slot, float t) {
            RectF bounds = menuBounds(slot, t);
            float opacity = menuOpacity(slot, t);
            if (bounds.isEmpty()) return;
            Tile tile = slot.old != null ? slot.old : slot.next;
            int save = canvas.save();
            canvas.clipRect(bounds);
            float surfaceOpacity = menuSurfaceOpacity(slot, t, opacity);
            if (tile.shaped && surfaceOpacity > 0f)
                rowSurface(canvas, bounds, menuRadius(slot, t, true), menuRadius(slot, t, false),
                        menuSurfaceColor(slot, t), surfaceOpacity);
            if (opacity > 0f) drawMenuArtwork(canvas, slot, bounds, t, opacity);
            canvas.restoreToCount(save);
        }

        /** Capture the actual intermediate row positions, including fading artwork.
         * Called only on interruption, not on each animation frame. */
        public ArrayList<Tile> snapshotMenuRows() {
            if (!menuRows || to == null || progress <= 0f) return new ArrayList<>(from);
            if (progress >= 1f) return new ArrayList<>(to);
            float t = ease(progress);
            ArrayList<Tile> result = new ArrayList<>();
            CaptureBudget budget = new CaptureBudget();
            try {
                for (MenuSlot slot : menuSlots) {
                    RectF bounds = menuBounds(slot, t);
                    float opacity = menuOpacity(slot, t);
                    float surfaceOpacity = menuSurfaceOpacity(slot, t, opacity);
                    if (bounds.isEmpty()) continue;
                    Tile source = slot.old != null && (slot.next == null || !slot.sequential || t < .5f)
                            ? slot.old : slot.next;
                    if (opacity <= 0f && (!source.shaped || surfaceOpacity <= 0f)) continue;
                    // A collapsing row may still have an analytic surface
                    // after its artwork has disappeared. No bitmap is needed.
                    Bitmap bitmap = null;
                    if (Math.round(255f * opacity) > 0) {
                        int width = Math.max(1, Math.round(bounds.width()));
                        int height = Math.max(1, Math.round(bounds.height()));
                        if ((long) width * height > 2_000_000L)
                            throw new IllegalStateException("Morph row too large");
                        bitmap = budget.allocate(width, height);
                        Canvas canvas = new Canvas(bitmap);
                        canvas.translate(-bounds.left, -bounds.top);
                        drawMenuArtwork(canvas, slot, bounds, t, opacity);
                    }
                    // An interrupted frame must own its geometry; the slot's
                    // cached rectangle will be overwritten by the next frame.
                    Tile tile = new Tile(bitmap, new RectF(bounds), source.capsule, source.nativeViewport,
                            menuSurfaceColor(slot, t), 1f, source.key);
                    tile.shaped = source.shaped;
                    tile.topRadius = menuRadius(slot, t, true);
                    tile.bottomRadius = menuRadius(slot, t, false);
                    tile.menuSurfaceAlpha = surfaceOpacity;
                    result.add(tile);
                }
                result.sort((a, b) -> {
                    int row = Float.compare(a.bounds.top, b.bounds.top);
                    return row != 0 ? row : Float.compare(a.bounds.left, b.bounds.left);
                });
                return result;
            } catch (OutOfMemoryError | RuntimeException ignored) {
                budget.discard();
                return null;
            }
        }

        private void roundedPath(RectF bounds, float top, float bottom) {
            float cap = Math.max(0f, Math.min(bounds.width(), bounds.height()) / 2f);
            top = Math.min(cap, Math.max(0f, top));
            bottom = Math.min(cap, Math.max(0f, bottom));
            for (int i = 0; i < 8; i++) radii[i] = i < 4 ? top : bottom;
            clip.rewind();
            clip.addRoundRect(bounds, radii, Path.Direction.CW);
        }

        private void rowSurface(Canvas canvas, RectF bounds, float top, float bottom, int color, float alpha) {
            roundedPath(bounds, top, bottom);
            paint.setColor(color);
            paint.setAlpha(Math.round(255f * alpha));
            canvas.drawPath(clip, paint);
            canvas.clipPath(clip);
        }

        /** Shrink first, travel underneath the other rows, then unfold in place. */
        private void drawBehind(Canvas canvas, Tile old, Tile next, float p) {
            float travel = ease((p - .14f) / .72f);
            float lift = Math.min(ease(p / .18f), ease((1f - p) / .18f));
            RectF bounds = behindBounds;
            bounds.set(mix(old.bounds.left, next.bounds.left, travel),
                    mix(old.bounds.top, next.bounds.top, travel),
                    mix(old.bounds.right, next.bounds.right, travel),
                    mix(old.bounds.bottom, next.bounds.bottom, travel));
            int save = canvas.save();
            float scale = 1f - .14f * lift;
            canvas.scale(scale, scale, bounds.centerX(), bounds.centerY());
            float radius = mix(mix(old.topRadius, next.topRadius, travel), dp(20), lift);
            float bottom = mix(mix(old.bottomRadius, next.bottomRadius, travel), dp(20), lift);
            rowSurface(canvas, bounds, radius, bottom,
                    androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, travel), 1f);
            if (unchangedArtwork.get(old) == next) {
                image(canvas, old, bounds, 1f);
            } else {
                blendArtwork(canvas, old, next, bounds, travel);
            }
            drawMatchedMenuLabels(canvas, old, next, bounds, travel);
            canvas.restoreToCount(save);
        }

        private boolean isFlying(Tile[] pair) {
            return flyingKey != null && pair[0] != null && pair[1] != null
                    && flyingKey.equals(pair[0].key) && flyingKey.equals(pair[1].key);
        }

        private void drawPair(Canvas canvas, Tile old, Tile next, float t) {
            Tile tile = old != null ? old : next;
            float opacity = 1f;
            if (old != null && next != null) {
                rect.set(mix(old.bounds.left, next.bounds.left, t),
                        mix(old.bounds.top, next.bounds.top, t),
                        mix(old.bounds.right, next.bounds.right, t),
                        mix(old.bounds.bottom, next.bounds.bottom, t));
            } else {
                opacity = old != null ? 1f - t : t;
                rect.set(tile.bounds);
                if (menuRows) {
                    // A small vertical drift, not a crop or a squeeze of the label.
                    rect.offset(0, dp(4) * (old != null ? -t : 1f - t));
                    opacity = old != null ? 1f - ease(Math.min(1f, t * 1.35f))
                            : ease(Math.max(0f, (t - .12f) / .88f));
                } else if (!orderedSlots && !tile.sectionSurface && (tile.capsule || tile.shaped)) {
                    rect.inset(0, tile.bounds.height() * .12f * (1f - opacity));
                }
            }
            int save = canvas.save();
            boolean flying = old != null && next != null && flyingKey != null && flyingKey.equals(old.key);
            if (!flying && tile.viewport != null) {
                viewport.set(tile.viewport);
                if (old != null && next != null && next.viewport != null) {
                    viewport.set(mix(old.viewport.left, next.viewport.left, t),
                            mix(old.viewport.top, next.viewport.top, t),
                            mix(old.viewport.right, next.viewport.right, t),
                            mix(old.viewport.bottom, next.viewport.bottom, t));
                }
                canvas.clipRect(viewport);
            }
            if (flying) {
                // A temporary floating capsule bridges the two row styles without scaling text.
                float radius = Math.min(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), rect.height() / 2f);
                float bridge = Math.min(1f, Math.min(t / .12f, (1f - t) / .12f));
                paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, t));
                paint.setAlpha(Math.round(255f * bridge));
                canvas.drawRoundRect(rect, radius, radius, paint);
                clip.rewind();
                clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
                canvas.clipPath(clip);
            } else if (menuRows && (tile.shaped || (next != null && next.shaped))) {
                // The surface has already been painted behind all moving rows.
            } else if (tile.shaped || (next != null && next.shaped)) {
                if (old != null && next != null) {
                    rowSurface(canvas, rect, mix(old.topRadius, next.topRadius, t),
                            mix(old.bottomRadius, next.bottomRadius, t),
                            androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, t),
                            mix(old.alpha, next.alpha, t));
                } else {
                    rowSurface(canvas, rect, tile.topRadius, tile.bottomRadius, tile.surface, tile.alpha * opacity);
                }
            } else if (tile.capsule) {
                float top = old != null && next != null ? mix(old.topRadius, next.topRadius, t) : tile.topRadius;
                float bottom = old != null && next != null ? mix(old.bottomRadius, next.bottomRadius, t) : tile.bottomRadius;
                if (old != null && next != null) {
                    rowSurface(canvas, rect, top, bottom,
                            androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, t),
                            mix(old.alpha, next.alpha, t));
                } else {
                    roundedPath(rect, top, bottom);
                    canvas.clipPath(clip);
                }
            }
            if (tile.sectionSurface) {
                canvas.restoreToCount(save);
                return;
            }
            if (orderedSlots || sectionRows) canvas.clipRect(rect);
            if (old != null && next != null && unchangedArtwork.get(old) == next) {
                // Stable labels and icons travel as one opaque element rather than double-exposing.
                image(canvas, old, rect, 1f);
            } else if (old != null && next != null && sectionRows) {
                // Some custom controls still carry their text in the artwork.
                // Keep their handoff in phase with split titles and values.
                if (t < .5f) image(canvas, old, rect, sectionOutgoing(t));
                else image(canvas, next, rect, sectionIncoming(t));
            } else if (old != null && next != null) {
                // Crossfade the artwork over the entire motion, without the near-empty
                // midpoint of a sequential fade. Add premultiplied samples on an
                // isolated layer so the incoming opaque capsule cannot erase the old text.
                blendArtwork(canvas, old, next, rect, t);
            } else {
                image(canvas, tile, rect, opacity);
            }
            drawLabels(canvas, old, next, rect, t);
            canvas.restoreToCount(save);
        }
    }

}
