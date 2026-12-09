package org.telegram.ui.Cells;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.text.Spannable;
import android.text.SpannableString;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.ColoredImageSpan;
import org.telegram.ui.Components.Easings;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.HorizontalGestureListView;
import org.telegram.ui.LauncherIconController;
import org.telegram.ui.OriGramSystemIconInstaller;
import org.telegram.ui.PremiumPreviewFragment;
import org.telegram.ui.ThemeActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AppIconsSelectorCell extends HorizontalGestureListView implements NotificationCenter.NotificationCenterDelegate {
    public final static float ICONS_ROUND_RADIUS = 18;
    // Hidden until a trusted custom-icon APK signing service is available.
    private static final int CUSTOM_ICON_COUNT = 0;
    private static final int VISIBLE_ICONS = 5;
    private int iconViewportWidth;

    private List<LauncherIconController.LauncherIcon> availableIcons = new ArrayList<>();
    private LinearLayoutManager linearLayoutManager;
    private int currentAccount;
    private Runnable cancelIconLookup = () -> {};
    private int iconLookupGeneration;
    private final Runnable iconProgressChanged = () -> {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate();
    };

    public AppIconsSelectorCell(Context context, BaseFragment fragment, int currentAccount) {
        super(context);
        this.currentAccount = currentAccount;
        setPadding(0, AndroidUtilities.dp(7), 0, AndroidUtilities.dp(12));

        setFocusable(false);
        setItemAnimator(null);
        setLayoutAnimation(null);

        setLayoutManager(linearLayoutManager = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false));
        linearLayoutManager.setMeasurementCacheEnabled(false);
        setAdapter(new Adapter() {

            @NonNull
            @Override
            public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                return new RecyclerListView.Holder(new IconHolderView(parent.getContext()));
            }

            @Override
            public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
                IconHolderView holderView = (IconHolderView) holder.itemView;
                LauncherIconController.LauncherIcon icon = position >= CUSTOM_ICON_COUNT ? availableIcons.get(position - CUSTOM_ICON_COUNT) : null;
                holderView.bind(icon);
                ThemeBind.selectorBackground(holderView.iconView, Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(ICONS_ROUND_RADIUS), Color.TRANSPARENT, Theme.getColor(Theme.key_listSelector), Color.BLACK), null, ThemeBind.of(Theme.key_listSelector));
                holderView.iconView.setForeground(icon == null ? 0 : icon.foreground);
            }

            @Override
            public int getItemCount() {
                return availableIcons.size() + CUSTOM_ICON_COUNT;
            }
        });
        setOnItemClickListener((view, position) -> {
            cancelIconLookup.run();
            final int generation = ++iconLookupGeneration;
            if (position >= 0 && position < CUSTOM_ICON_COUNT) {
                if (fragment instanceof ThemeActivity) {
                    ((ThemeActivity) fragment).chooseCustomAppIcon();
                }
                return;
            }
            if (position < CUSTOM_ICON_COUNT || position >= availableIcons.size() + CUSTOM_ICON_COUNT) return;
            LauncherIconController.LauncherIcon icon = availableIcons.get(position - CUSTOM_ICON_COUNT);
            if (OriGramSystemIconInstaller.isIconReady(icon)) {
                OriGramSystemIconInstaller.request(fragment, currentAccount, icon);
                return;
            }
            if (isSelectedIcon(icon)) return;
            if (OriGramSystemIconInstaller.isIconDownloading(icon)) {
                org.telegram.ui.Components.ItemOptions.makeOptions(fragment, view)
                        .setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)
                        .add(LocaleController.getString(R.string.Cancel), () -> OriGramSystemIconInstaller.cancelIcon(icon))
                        .show();
                return;
            }
            cancelIconLookup = OriGramSystemIconInstaller.previewIcon(fragment, currentAccount, icon, offer -> {
                if (generation != iconLookupGeneration || !isAttachedToWindow()
                        || !view.isAttachedToWindow() || view.getParent() != this
                        || !(view instanceof IconHolderView) || ((IconHolderView) view).boundIcon != icon
                        || fragment.isPaused() || fragment.getParentActivity() == null) return;
                org.telegram.ui.Components.ItemOptions menu = org.telegram.ui.Components.ItemOptions.makeOptions(fragment, view)
                        .setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
                if (offer == null) {
                    menu.addText(LocaleController.getString(R.string.Unavailable), 16);
                } else {
                    menu.addText(org.telegram.messenger.OriGramSettingsStrings.ogText("apk_size",
                            AndroidUtilities.formatFileSize(offer.getSize())), 14);
                    menu.add(LocaleController.getString(R.string.Cancel), () -> {});
                    menu.add(LocaleController.getString(R.string.WebDownloadAlertYes), offer::download);
                }
                menu.show();
            });
        });
        updateIconsVisibility();
    }

    public void refreshIconSelection() {
        updateIconsVisibility();
    }

    private static boolean isSelectedIcon(LauncherIconController.LauncherIcon icon) {
        return LauncherIconController.getSystemIcon() == icon;
    }

    @SuppressLint("NotifyDataSetChanged")
    private void updateIconsVisibility() {
        availableIcons.clear();
        availableIcons.addAll(Arrays.asList(
            LauncherIconController.LauncherIcon.DEFAULT,
            LauncherIconController.LauncherIcon.SHADOW,
            LauncherIconController.LauncherIcon.RETRO,
            LauncherIconController.LauncherIcon.ORIGRAM_VINTAGE,
            LauncherIconController.LauncherIcon.VINTAGE,
            LauncherIconController.LauncherIcon.KRAFT));
        getAdapter().notifyDataSetChanged();

        for (int i = 0; i < availableIcons.size(); i++) {
            LauncherIconController.LauncherIcon icon = availableIcons.get(i);
            if (isSelectedIcon(icon)) {
                int first = Math.min(i + CUSTOM_ICON_COUNT,
                        Math.max(0, getAdapter().getItemCount() - VISIBLE_ICONS));
                linearLayoutManager.scrollToPositionWithOffset(first, 0);
                break;
            }
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        iconViewportWidth = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY), heightSpec);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.premiumStatusChangedGlobal);
        OriGramSystemIconInstaller.addUpdateListener(iconProgressChanged);
    }

    @Override
    protected void onDetachedFromWindow() {
        ++iconLookupGeneration;
        cancelIconLookup.run();
        cancelIconLookup = () -> {};
        super.onDetachedFromWindow();

        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.premiumStatusChangedGlobal);
        OriGramSystemIconInstaller.removeUpdateListener(iconProgressChanged);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.premiumStatusChangedGlobal) {
            updateIconsVisibility();
        }
    }

    private final class IconHolderView extends LinearLayout implements Theme.Colorable {
        private Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint plusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean custom;
        private LauncherIconController.LauncherIcon boundIcon;
        private final Paint downloadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF downloadBounds = new android.graphics.RectF();
        private final Path downloadPath = new Path(), downloadSegment = new Path();
        private final android.graphics.PathMeasure downloadMeasure = new android.graphics.PathMeasure();
        private ValueAnimator selectionAnimator;

        private AdaptiveIconImageView iconView;
        private TextView titleView;

        private float progress;

        private IconHolderView(@NonNull Context context) {
            super(context);

            setOrientation(VERTICAL);

            setWillNotDraw(false);
            iconView = new AdaptiveIconImageView(context);
            iconView.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
            addView(iconView, LayoutHelper.createLinear(58, 58, Gravity.CENTER_HORIZONTAL));

            titleView = new TextView(context);
            titleView.setSingleLine();
            titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titleView.setGravity(Gravity.CENTER);
            titleView.setPadding(AndroidUtilities.dp(2), 0, AndroidUtilities.dp(2), 0);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 4, 0, 0));

            outlinePaint.setStyle(Paint.Style.STROKE);
            outlinePaint.setStrokeWidth(Math.max(2, AndroidUtilities.dp(0.5f)));

            fillPaint.setColor(Color.WHITE);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int position = Math.max(0, AppIconsSelectorCell.this.getChildLayoutPosition(this));
            int viewport = iconViewportWidth > 0 ? iconViewportWidth : AndroidUtilities.dp(380);
            int slot = viewport / VISIBLE_ICONS + (position % VISIBLE_ICONS < viewport % VISIBLE_ICONS ? 1 : 0);
            // Preserve the usual 58dp icon and its vertical slot. Only narrow
            // screens need a smaller icon; the capsule height stays unchanged.
            int fullSize = AndroidUtilities.dp(58);
            int iconSize = Math.max(1, Math.min(fullSize, slot - AndroidUtilities.dp(6)));
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) iconView.getLayoutParams();
            params.width = params.height = iconSize;
            params.topMargin = (fullSize - iconSize) / 2;
            params.bottomMargin = fullSize - iconSize - params.topMargin;
            super.onMeasure(MeasureSpec.makeMeasureSpec(Math.max(1, slot), MeasureSpec.EXACTLY), heightMeasureSpec);
        }

        @Override
        public void draw(Canvas canvas) {
            float stroke = outlinePaint.getStrokeWidth();
            AndroidUtilities.rectTmp.set(iconView.getLeft() + stroke, iconView.getTop() + stroke, iconView.getRight() - stroke, iconView.getBottom() - stroke);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, AndroidUtilities.dp(ICONS_ROUND_RADIUS), AndroidUtilities.dp(ICONS_ROUND_RADIUS), fillPaint);

            super.draw(canvas);

            AndroidUtilities.rectTmp.set(iconView.getLeft() + stroke, iconView.getTop() + stroke, iconView.getRight() - stroke, iconView.getBottom() - stroke);
            canvas.drawRoundRect(AndroidUtilities.rectTmp, AndroidUtilities.dp(ICONS_ROUND_RADIUS), AndroidUtilities.dp(ICONS_ROUND_RADIUS), outlinePaint);
            if (boundIcon != null && OriGramSystemIconInstaller.isIconDownloading(boundIcon)) {
                float inset = AndroidUtilities.dp(2);
                downloadBounds.set(iconView.getLeft() + inset, iconView.getTop() + inset, iconView.getRight() - inset, iconView.getBottom() - inset);
                float r = AndroidUtilities.dp(ICONS_ROUND_RADIUS);
                downloadPaint.setStyle(Paint.Style.FILL);
                downloadPaint.setColor(0xAA000000);
                canvas.drawRoundRect(downloadBounds, r, r, downloadPaint);
                downloadPath.reset();
                float l = downloadBounds.left, t = downloadBounds.top, rr = downloadBounds.right, bb = downloadBounds.bottom;
                downloadPath.moveTo(downloadBounds.centerX(), t);
                downloadPath.lineTo(rr-r,t);
                downloadPath.quadTo(rr,t,rr,t+r);
                downloadPath.lineTo(rr,bb-r);
                downloadPath.quadTo(rr,bb,rr-r,bb);
                downloadPath.lineTo(l+r,bb);
                downloadPath.quadTo(l,bb,l,bb-r);
                downloadPath.lineTo(l,t+r);
                downloadPath.quadTo(l,t,l+r,t);
                downloadPath.close();
                downloadPaint.setStyle(Paint.Style.STROKE);
                downloadPaint.setStrokeWidth(AndroidUtilities.dp(2.5f));
                downloadPaint.setStrokeCap(Paint.Cap.ROUND);
                downloadPaint.setColor(0x55FFFFFF);
                canvas.drawPath(downloadPath, downloadPaint);
                downloadMeasure.setPath(downloadPath, true);
                downloadSegment.reset();
                int pct = OriGramSystemIconInstaller.getIconProgress(boundIcon);
                downloadMeasure.getSegment(0, downloadMeasure.getLength() * pct / 100f, downloadSegment, true);
                downloadPaint.setColor(Color.WHITE);
                canvas.drawPath(downloadSegment, downloadPaint);
                downloadPaint.setStyle(Paint.Style.FILL);
                downloadPaint.setTypeface(AndroidUtilities.bold());
                if (OriGramSystemIconInstaller.isIconReady(boundIcon)) {
                    float cx = downloadBounds.centerX(), cy = downloadBounds.centerY();
                    downloadPaint.setStyle(Paint.Style.STROKE);
                    downloadPaint.setStrokeWidth(AndroidUtilities.dp(2.5f));
                    canvas.drawLine(cx, cy-AndroidUtilities.dp(9), cx, cy+AndroidUtilities.dp(5), downloadPaint);
                    canvas.drawLine(cx-AndroidUtilities.dp(5),cy,cx,cy+AndroidUtilities.dp(5),downloadPaint);
                    canvas.drawLine(cx+AndroidUtilities.dp(5),cy,cx,cy+AndroidUtilities.dp(5),downloadPaint);
                    float tray = cy + AndroidUtilities.dp(10), half = AndroidUtilities.dp(9);
                    canvas.drawLine(cx-half, tray, cx+half, tray, downloadPaint);
                    canvas.drawLine(cx-half, tray, cx-half, cy+AndroidUtilities.dp(3), downloadPaint);
                    canvas.drawLine(cx+half, tray, cx+half, cy+AndroidUtilities.dp(3), downloadPaint);
                } else {
                    downloadPaint.setTextSize(AndroidUtilities.dp(14));
                    downloadPaint.setTextAlign(Paint.Align.CENTER);
                    canvas.drawText(pct + "%", downloadBounds.centerX(), downloadBounds.centerY() - (downloadPaint.ascent()+downloadPaint.descent())/2f, downloadPaint);
                }
            }
            if (custom) {
                plusPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteValueText));
                plusPaint.setStrokeWidth(AndroidUtilities.dp(2.5f));
                plusPaint.setStrokeCap(Paint.Cap.ROUND);
                float x = (iconView.getLeft() + iconView.getRight()) / 2f;
                float y = (iconView.getTop() + iconView.getBottom()) / 2f;
                float r = AndroidUtilities.dp(10);
                canvas.drawLine(x - r, y, x + r, y, plusPaint);
                canvas.drawLine(x, y - r, x, y + r, plusPaint);
            }
        }

        private boolean progressApplied;

        @Override
        public void updateColors() {
            try {
                if (progressApplied && titleView != null) {
                    setProgress(progress);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        private void setProgress(float progress) {
            this.progress = progress;
            progressApplied = true;

            fillPaint.setColor(custom ? Theme.getColor(Theme.key_windowBackgroundGray) : Color.WHITE);
            titleView.setTextColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), Theme.getColor(Theme.key_windowBackgroundWhiteValueText), progress));
            outlinePaint.setColor(ColorUtils.blendARGB(ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_switchTrack), 0x3F), Theme.getColor(Theme.key_windowBackgroundWhiteValueText), progress));
            outlinePaint.setStrokeWidth(Math.max(2, AndroidUtilities.dp(AndroidUtilities.lerp(0.5f, 2f, progress))));
            invalidate();
        }

        private void setSelected(boolean selected, boolean animate) {
            if (selectionAnimator != null) {
                selectionAnimator.cancel();
                selectionAnimator = null;
            }
            float to = selected && !custom ? 1 : 0;
            if (to == progress && animate) {
                return;
            }

            if (animate) {
                selectionAnimator = ValueAnimator.ofFloat(progress, to).setDuration(250);
                selectionAnimator.setInterpolator(Easings.easeInOutQuad);
                selectionAnimator.addUpdateListener(animation -> setProgress((Float) animation.getAnimatedValue()));
                selectionAnimator.start();
            } else {
                setProgress(to);
            }
        }

        private void bind(LauncherIconController.LauncherIcon icon) {
            boundIcon = icon;
            custom = icon == null;
            MarginLayoutParams params = (MarginLayoutParams) titleView.getLayoutParams();
            if (custom) {
                iconView.setImageDrawable(null);
                iconView.setForeground(0);
                params.rightMargin = 0;
                titleView.setText(OriGramSystemIconInstaller.text(R.string.OriGramCustomIcon));
                setSelected(false, false);
                return;
            }
            iconView.setImageResource(icon.background);

            if (icon.premium && !UserConfig.hasPremiumOnAccounts()) {
                SpannableString str = new SpannableString("d " + LocaleController.getString(icon.title));
                ColoredImageSpan span = new ColoredImageSpan(R.drawable.msg_mini_premiumlock);
                span.setTopOffset(1);
                span.setSize(AndroidUtilities.dp(13));
                str.setSpan(span, 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

                params.rightMargin = AndroidUtilities.dp(4);
                titleView.setText(str);
            } else {
                params.rightMargin = 0;
                titleView.setText(LocaleController.getString(icon.title));
            }
            setSelected(isSelectedIcon(icon), false);
        }
    }

    public static class AdaptiveIconImageView extends ImageView {
        private Drawable foreground;
        private Path path = new Path();
        private int outerPadding = AndroidUtilities.dp(5);
        private int backgroundOuterPadding = AndroidUtilities.dp(42);

        public AdaptiveIconImageView(Context context) {
            super(context);
        }

        public void setForeground(int res) {
            foreground = res == 0 ? null : ContextCompat.getDrawable(getContext(), res);
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updatePath();
        }

        public void setPadding(int padding) {
            setPadding(padding, padding, padding, padding);
        }

        public void setOuterPadding(int outerPadding) {
            this.outerPadding = outerPadding;
        }

        public void setBackgroundOuterPadding(int backgroundOuterPadding) {
            this.backgroundOuterPadding = backgroundOuterPadding;
        }

        @Override
        public void draw(Canvas canvas) {
            canvas.save();
            canvas.clipPath(path);
            canvas.scale(1f + backgroundOuterPadding / (float) getWidth(), 1f + backgroundOuterPadding / (float) getHeight(), getWidth() / 2f, getHeight() / 2f);
            super.draw(canvas);
            canvas.restore();

            if (foreground != null) {
                foreground.setBounds(-outerPadding, -outerPadding, getWidth() + outerPadding, getHeight() + outerPadding);
                foreground.draw(canvas);
            }
        }

        private void updatePath() {
            path.rewind();
            path.addCircle(getWidth() / 2f, getHeight() / 2f, Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom()) / 2f, Path.Direction.CW);
        }
    }
}
