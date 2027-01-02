package org.telegram.ui.Components;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.ContentPreviewViewer;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;

import java.util.ArrayList;
import java.util.HashSet;

public class TrendingStickersAlert extends BottomSheet {

    private final int topOffset = AndroidUtilities.dp(12);

    private final AlertContainerView alertContainerView;
    private final TrendingStickersLayout layout;

    private int scrollOffsetY;

    public TrendingStickersAlert(@NonNull Context context, BaseFragment parentFragment, TrendingStickersLayout trendingStickersLayout, Theme.ResourcesProvider resourcesProvider) {
        super(context, true, resourcesProvider);
        if (parentFragment != null) setOriGramBackHost(parentFragment.getParentActivity());
        setOriGramDragHandle(true);
        setOriGramCompactHandlePadding(true);
        setOriGramPredictiveBackRequested(true);
        fixNavigationBar();

        alertContainerView = new AlertContainerView(context);
        alertContainerView.addView(trendingStickersLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        containerView = alertContainerView;

        layout = trendingStickersLayout;
        // Let rows scroll behind the gesture indicator, with room to scroll
        // the final row above it. The entire sheet owns the bottom surface.
        setOriGramNavigationContentPadding(layout.getNavigationScrollView());
        layout.getNavigationScrollView().setClipToPadding(false);
        layout.setCompactFeaturedPreviews(true);
        layout.setParentFragment(parentFragment);
        layout.setOnScrollListener(new RecyclerListView.OnScrollListener() {

            private int scrolledY;

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerListView.SCROLL_STATE_IDLE) {
                    scrolledY = 0;
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                scrolledY += dy;
                if (recyclerView.getScrollState() == RecyclerListView.SCROLL_STATE_DRAGGING && Math.abs(scrolledY) > AndroidUtilities.dp(96)) {
                    View view = layout.findFocus();
                    if (view == null) {
                        view = layout;
                    }
                    AndroidUtilities.hideKeyboard(view);
                }
                if (dy != 0) {
                    updateLayout();
                }
            }
        });
    }

    @Override
    public void show() {
        super.show();
        setHeavyOperationsEnabled(false);
    }

    @Override
    public void dismiss() {
        super.dismiss();
        layout.recycle();
        setHeavyOperationsEnabled(true);
    }

    public void setHeavyOperationsEnabled(boolean enabled) {
        NotificationCenter.getGlobalInstance().postNotificationName(enabled ? NotificationCenter.startAllHeavyOperations : NotificationCenter.stopAllHeavyOperations, 2);
    }

    @Override public OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        if (ContentPreviewViewer.hasInstance() && ContentPreviewViewer.getInstance().isVisible()) return null;
        return super.createOriGramBackMotion();
    }

    @Override public void onBackPressed() {
        if (ContentPreviewViewer.hasInstance() && ContentPreviewViewer.getInstance().isVisible()) {
            ContentPreviewViewer.getInstance().closeWithMenu();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected boolean canDismissWithSwipe() {
        return false;
    }

    private float visibleSheetTop() {
        float fraction = Math.min(1f, Math.max(0f, scrollOffsetY / (topOffset * 2f)));
        return Math.max(0f, scrollOffsetY + fraction * (AndroidUtilities.statusBarHeight - topOffset));
    }

    @Override protected float getOriGramHandleTop() {
        return scrollOffsetY > AndroidUtilities.dp(2) ? visibleSheetTop() : -AndroidUtilities.dp(100);
    }

    @Override protected boolean isTouchOutside(float x, float y) {
        return super.isTouchOutside(x, y) || containerView != null
                && y < containerView.getY() + visibleSheetTop() - AndroidUtilities.dp(2);
    }

    public TrendingStickersLayout getLayout() {
        return layout;
    }

    private void updateLayout() {
        if (layout.update()) {
            scrollOffsetY = layout.getContentTopOffset();
            containerView.invalidate();
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        final ArrayList<ThemeDescription> descriptions = new ArrayList<>();
        layout.getThemeDescriptions(descriptions, layout::updateColors);
        return descriptions;
    }

    @Override
    public void setAllowNestedScroll(boolean allowNestedScroll) {
        this.allowNestedScroll = allowNestedScroll;
    }

    private class AlertContainerView extends SizeNotifierFrameLayout {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private boolean gluedToTop = false;
        private boolean ignoreLayout = false;
        private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final OriGramSheetMotion.TopRim topRim = new OriGramSheetMotion.TopRim();
        private final Path sheetPath = new Path();
        private final RectF sheetBounds = new RectF();

        public AlertContainerView(@NonNull Context context) {
            super(context);
            setWillNotDraw(false);
            setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, 0);
            setDelegate(new SizeNotifierFrameLayoutDelegate() {

                private int lastKeyboardHeight;
                private boolean lastIsWidthGreater;

                @Override
                public void onSizeChanged(int keyboardHeight, boolean isWidthGreater) {
                    if (lastKeyboardHeight != keyboardHeight || lastIsWidthGreater != isWidthGreater) {
                        lastKeyboardHeight = keyboardHeight;
                        lastIsWidthGreater = isWidthGreater;
                        if (keyboardHeight > AndroidUtilities.dp(20) && !gluedToTop) {
                            TrendingStickersAlert.this.setAllowNestedScroll(false);
                            gluedToTop = true;
                        }
                    }
                }
            });
        }

        @Override
        protected void onConfigurationChanged(Configuration newConfig) {
            super.onConfigurationChanged(newConfig);
            AndroidUtilities.runOnUIThread(this::requestLayout, 200);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return !isDismissed() && super.onTouchEvent(e);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int statusBarHeight = AndroidUtilities.statusBarHeight;
            final int height = MeasureSpec.getSize(getMeasuredHeight()) - statusBarHeight;
            final int keyboardHeight = measureKeyboardHeight();
            final int padding = Math.max(0, Math.min(height - AndroidUtilities.dp(120),
                    OriGramSheetMotion.featuredPackTopSpacer() - statusBarHeight));

            ignoreLayout = true;
            if (keyboardHeight > AndroidUtilities.dp(20)) {
                layout.glueToTop(true);
                TrendingStickersAlert.this.setAllowNestedScroll(false);
                gluedToTop = true;
            } else {
                layout.glueToTop(false);
                TrendingStickersAlert.this.setAllowNestedScroll(true);
                gluedToTop = false;
            }
            layout.setContentViewPaddingTop(padding);
            if (getPaddingTop() != statusBarHeight) {
                setPadding(backgroundPaddingLeft, statusBarHeight, backgroundPaddingLeft, 0);
            }
            ignoreLayout = false;
            super.onLayout(changed, l, t, r, b);
        }

        @Override
        public void requestLayout() {
            if (!ignoreLayout) {
                super.requestLayout();
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            updateLayout();
            super.onDraw(canvas);
            final float radius = AndroidUtilities.dpf2(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP) * getFraction();
            final float top = visibleSheetTop();
            paint.setColor(getThemedColor(Theme.key_dialogBackground) | 0xff000000);
            Theme.applyDefaultShadow(paint);
            sheetBounds.set(backgroundPaddingLeft, top, getWidth() - backgroundPaddingLeft, getHeight() + radius);
            sheetPath.rewind();
            sheetPath.addRoundRect(sheetBounds, radius, radius, Path.Direction.CW);
            canvas.drawPath(sheetPath, paint);
        }

        private boolean statusBarOpen;
        private void updateLightStatusBar(boolean open) {
            if (statusBarOpen != open) {
                statusBarOpen = open;
                boolean openBgLight = AndroidUtilities.computePerceivedBrightness(getThemedColor(Theme.key_dialogBackground)) > .721f;
                boolean closedBgLight = AndroidUtilities.computePerceivedBrightness(Theme.blendOver(getThemedColor(Theme.key_actionBarDefault), 0x33000000)) > .721f;
                AndroidUtilities.setLightStatusBar(getWindow(), open ? openBgLight : closedBgLight);
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            final float fraction = getFraction();
            updateLightStatusBar(fraction < .5f && !isDismissed());
            super.dispatchDraw(canvas);
            final float top = visibleSheetTop();
            final int surface = getThemedColor(Theme.key_dialogBackground) | 0xff000000;
            final float radius = AndroidUtilities.dpf2(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP) * fraction;
            topRim.draw(canvas, backgroundPaddingLeft, top, getWidth() - backgroundPaddingLeft,
                    radius, surface, fraction);
            if (fraction > .01f) {
                int save = canvas.saveLayerAlpha(getWidth() / 2f - AndroidUtilities.dp(40), top,
                        getWidth() / 2f + AndroidUtilities.dp(40), top + AndroidUtilities.dp(14),
                        Math.round(fraction * 255));
                drawOriGramSharedHandle(canvas, handlePaint, getWidth() / 2f, top + AndroidUtilities.dp(5));
                canvas.restoreToCount(save);
            }
        }

        @Override public void setTranslationY(float translationY) {
            super.setTranslationY(translationY);
            onContainerTranslationYChanged(translationY);
        }

        private float getFraction() {
            return Math.min(1f, Math.max(0f, scrollOffsetY / (topOffset * 2f)));
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_sheet_scrollUp);
        keys.add(Theme.key_dialogBackground);
    }
}
