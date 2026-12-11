/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DownloadController;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SaveToGallerySettingsHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.StatsController;
import org.telegram.messenger.voip.Instance;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.LanguageCell;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.voip.VoIPHelper;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;

public class DataSettingsActivity extends BaseFragment {

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    @SuppressWarnings("FieldCanBeLocal")
    private LinearLayoutManager layoutManager;

    private ArrayList<File> storageDirs;

    private int mediaDownloadSectionRow;
    private int mobileRow;
    private int roamingRow;
    private int wifiRow;
    private int storageNumRow;
    @Keep
    private int resetDownloadRow = -1;
    private int mediaDownloadSection2Row;
    private int usageSectionRow;
    private int storageUsageRow;
    private int galleryCacheRow;
    private int dataUsageRow;
    private int usageSection2Row;
    private int streamSectionRow;
    private int enableStreamRow;
    private int enableCacheStreamRow;
    private int enableAllStreamRow;
    private int enableMkvRow;
    private int enableAllStreamInfoRow;
    private int autoplayHeaderRow = -1;
    private int autoplayGifsRow = -1;
    private int autoplayVideoRow = -1;
    private int autoplaySectionRow = -1;
    private int callsSectionRow;
    @Keep
    private int useLessDataForCallsRow;
    private int callsSection2Row;
    private int proxySectionRow;
    @Keep
    private int proxyRow;
    private int proxySection2Row;
    @Keep
    private int clearDraftsRow;
    private int clearDraftsSectionRow;
    private int saveToGallerySectionRow;
    @Keep
    private int saveToGalleryPeerRow;
    @Keep
    private int saveToGalleryChannelsRow;
    @Keep
    private int saveToGalleryGroupsRow;
    private int saveToGalleryDividerRow;

    private int rowCount;

    private boolean updateVoipUseLessData;

    private boolean updateStorageUsageAnimated;
    private boolean storageUsageLoading;
    private long storageUsageSize;

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        DownloadController.getInstance(currentAccount).loadAutoDownloadConfig(true);
        updateRows(true);

        return true;
    }

    private static String galleryText(String key) {
        return org.telegram.messenger.OriGramSettingsStrings.ogText(key);
    }

    private static String galleryLimitLabel(int limit) {
        if (limit < 0) return galleryText("gallery_cache_off");
        if (limit == 0) return galleryText("gallery_cache_unlimited");
        // These are discrete binary storage budgets, not measured decimal file sizes.
        boolean gigabytes = limit >= 1024 && limit % 1024 == 0;
        return org.telegram.messenger.OriGramSettingsStrings.ogText(
            gigabytes ? "gallery_cache_limit_gb" : "gallery_cache_limit_mb",
            java.text.NumberFormat.getIntegerInstance().format(gigabytes ? limit / 1024 : limit));
    }

    private static final int[] GALLERY_CACHE_LIMITS = {-1, 512, 1024, 2048, 4096, 8192, 16384, 0};

    private interface GalleryLimitConfirmation {
        void request(int oldLimit, int newLimit, Runnable apply, Runnable cancel);
    }

    /** Two centered OriGram capsules, with a discrete slider and a live clear-cache summary. */
    private static final class GalleryCacheControls extends LinearLayout {
        private final TextView limitValue, clearValue, cacheStatus;
        private final FrameLayout slider;
        private final CacheStepButton minus, plus;
        private final LinearLayout strip, clear;
        private int[] limits = GALLERY_CACHE_LIMITS;
        private int index;
        private boolean dragging, confirmationPending;
        private final GalleryLimitConfirmation requestLimitConfirmation;
        private float displayedProgress = Float.NaN;
        private float targetProgress = Float.NaN;
        private android.animation.ValueAnimator progressAnimator;
        private float downX, downY;
        private final Runnable refresh = new Runnable() {
            @Override public void run() {
                if (!isAttachedToWindow() || getWindowVisibility() != View.VISIBLE) return;
                refreshStats();
                postDelayed(this, 750);
            }
        };

        GalleryCacheControls(Context context, Runnable requestClear, GalleryLimitConfirmation requestLimitConfirmation) {
            super(context);
            this.requestLimitConfirmation = requestLimitConfirmation;
            setOrientation(VERTICAL);
            setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(5), AndroidUtilities.dp(12), AndroidUtilities.dp(5));
            int h = AndroidUtilities.dp(54);
            strip = new LinearLayout(context);
            strip.setOrientation(HORIZONTAL);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            strip.setGravity(Gravity.CENTER_VERTICAL);
            addView(strip, new LinearLayout.LayoutParams(-1, h));
            minus = new CacheStepButton(context, -1);
            plus = new CacheStepButton(context, 1);
            strip.addView(minus, new LinearLayout.LayoutParams(AndroidUtilities.dp(42), -1));
            slider = new FrameLayout(context) {
                private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                private final android.graphics.RectF bounds = new android.graphics.RectF();
                private final android.graphics.Path clip = new android.graphics.Path();

                @Override protected void onDraw(android.graphics.Canvas canvas) {
                    super.onDraw(canvas);
                    float radius = AndroidUtilities.dp(16);
                    bounds.set(0, 0, getWidth(), getHeight());
                    paint.setColor(trackColor());
                    canvas.drawRoundRect(bounds, radius, radius, paint);
                    float progress = Float.isNaN(displayedProgress) ? 0f : displayedProgress;
                    if (progress > 0) {
                        clip.rewind();
                        clip.addRoundRect(bounds, radius, radius, android.graphics.Path.Direction.CW);
                        canvas.save();
                        canvas.clipPath(clip);
                        paint.setColor(org.telegram.ui.Components.OriGramSliderStyle.fillColor(surface(), accent()));
                        canvas.drawRect(0, 0, getWidth() * progress, getHeight(), paint);
                        canvas.restore();
                    }
                }
            };
            slider.setWillNotDraw(false);
            strip.addView(slider, new LinearLayout.LayoutParams(0, h, 1));
            strip.addView(plus, new LinearLayout.LayoutParams(AndroidUtilities.dp(42), -1));
            LinearLayout labels = labels(context, galleryText("gallery_cache_title"));
            limitValue = value(context);
            labels.addView(limitValue, new LinearLayout.LayoutParams(-1, -2));
            slider.addView(labels, new FrameLayout.LayoutParams(-1, -1));
            slider.setClickable(true);
            slider.setFocusable(true);
            slider.setOnTouchListener((v, event) -> {
                if (confirmationPending) return true;
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downX = event.getX();
                        downY = event.getY();
                        dragging = false;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        float dx = Math.abs(event.getX() - downX), dy = Math.abs(event.getY() - downY);
                        int slop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
                        if (!dragging && dx > slop && dx > dy) {
                            dragging = true;
                            getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        if (dragging) previewPosition(event.getX());
                        return true;
                    case android.view.MotionEvent.ACTION_UP:
                        previewPosition(event.getX());
                        getParent().requestDisallowInterceptTouchEvent(false);
                        dragging = false;
                        commit();
                        v.performClick();
                        return true;
                    case android.view.MotionEvent.ACTION_CANCEL:
                        dragging = false;
                        getParent().requestDisallowInterceptTouchEvent(false);
                        reload();
                        return true;
                }
                return true;
            });
            minus.setOnClickListener(v -> step(-1));
            plus.setOnClickListener(v -> step(1));
            slider.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob) -> {
                if (r-l != orr-ol) renderLimit();
            });
            cacheStatus = value(context);
            cacheStatus.setSingleLine(false);
            cacheStatus.setEllipsize(null);
            cacheStatus.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(6), AndroidUtilities.dp(4), AndroidUtilities.dp(3));
            addView(cacheStatus, new LinearLayout.LayoutParams(-1, -2));
            clear = labels(context, galleryText("gallery_cache_clear"));
            clearValue = value(context);
            clear.addView(clearValue, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(-1, h);
            clearLp.topMargin = AndroidUtilities.dp(5);
            addView(clear, clearLp);
            clear.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(16), trackColor(),
                Theme.multAlpha(accent(), .20f)));
            clear.setClickable(true);
            clear.setFocusable(true);
            clear.setOnClickListener(v -> requestClear.run());
            reload();
        }

        private int surface() {
            int color = Theme.getColor(Theme.key_windowBackgroundWhite);
            if (color == Theme.getColor(Theme.key_dialogBackground)) {
                color = Theme.getColor(Theme.key_windowBackgroundGray);
            }
            return color;
        }

        private int accent() { return Theme.getColor(Theme.key_featuredStickers_addButton); }

        private int trackColor() {
            return androidx.core.graphics.ColorUtils.blendARGB(surface(),
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), .055f);
        }

        private int secondaryText() {
            return androidx.core.graphics.ColorUtils.blendARGB(
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), surface(), .10f);
        }

        private final class CacheStepButton extends View {
            private final android.graphics.Paint arrow = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path chevron = new android.graphics.Path();
            private final int direction;

            CacheStepButton(Context context, int direction) {
                super(context);
                this.direction = direction;
                setMinimumHeight(AndroidUtilities.dp(54));
                setFocusable(true);
                setClickable(true);
                setContentDescription(galleryText("gallery_cache_title") + (direction < 0 ? ": −" : ": +"));
                arrow.setStyle(android.graphics.Paint.Style.STROKE);
                arrow.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                arrow.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                arrow.setStrokeWidth(AndroidUtilities.dp(2));
                updateColors();
            }

            void updateColors() {
                arrow.setColor(accent());
                android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
                shape.setColor(surface());
                shape.setCornerRadius(AndroidUtilities.dp(16));
                android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
                mask.setColor(0xFFFFFFFF);
                mask.setCornerRadius(AndroidUtilities.dp(16));
                setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(Theme.multAlpha(accent(), .20f)), shape, mask));
                invalidate();
            }

            @Override protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                chevron.rewind();
                chevron.moveTo(cx - direction * AndroidUtilities.dp(3), cy - AndroidUtilities.dp(5));
                chevron.lineTo(cx + direction * AndroidUtilities.dp(2), cy);
                chevron.lineTo(cx - direction * AndroidUtilities.dp(3), cy + AndroidUtilities.dp(5));
                canvas.drawPath(chevron, arrow);
            }
        }

        private LinearLayout labels(Context context, String title) {
            LinearLayout v = new LinearLayout(context);
            v.setOrientation(VERTICAL);
            v.setGravity(Gravity.CENTER);
            TextView label = new TextView(context);
            label.setGravity(Gravity.CENTER);
            label.setTextSize(15);
            label.setTypeface(AndroidUtilities.bold());
            label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            label.setText(title);
            v.addView(label, new LinearLayout.LayoutParams(-1, -2));
            return v;
        }

        private TextView value(Context context) {
            TextView v = new TextView(context);
            v.setGravity(Gravity.CENTER);
            v.setTextSize(13);
            v.setTextColor(secondaryText());
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            return v;
        }

        private void previewPosition(float x) {
            if (slider.getWidth() > 0) {
                index = Math.max(0, Math.min(limits.length - 1,
                    Math.round(x / slider.getWidth() * (limits.length - 1))));
                renderLimit();
            }
        }

        private void step(int delta) {
            if (confirmationPending) return;
            index = Math.max(0, Math.min(limits.length - 1, index + delta));
            commit();
        }

        private void commit() {
            if (confirmationPending) return;
            final int value = limits[index];
            final int old = org.telegram.utils.gallery.GalleryThumbnailCache.limitMb();
            renderLimit();
            if (old == value) return;
            final long size = org.telegram.utils.gallery.GalleryThumbnailCache.sizeBytes();
            final boolean reducing = value < 0 || value > 0 && (old == 0 || old > value);
            final long cap = value < 0 ? 0L : value * 1024L * 1024L;
            final boolean mayRemove = reducing && (size > cap || size < 0
                && org.telegram.utils.gallery.GalleryThumbnailCache.existsOnDisk());
            if (!mayRemove) {
                org.telegram.utils.gallery.GalleryThumbnailCache.setLimitMb(value);
                org.telegram.utils.gallery.GalleryThumbnailCache.prepareFromSettings();
                reload();
                return;
            }
            confirmationPending = true;
            requestLimitConfirmation.request(old, value, () -> {
                if (!confirmationPending) return;
                org.telegram.utils.gallery.GalleryThumbnailCache.setLimitMb(value);
                org.telegram.utils.gallery.GalleryThumbnailCache.prepareFromSettings();
                confirmationPending = false;
                reload();
            }, () -> {
                if (!confirmationPending) return;
                confirmationPending = false;
                reload();
            });
        }

        void reload() {
            if (!dragging && !confirmationPending) {
                int current = org.telegram.utils.gallery.GalleryThumbnailCache.limitMb();
                // Preserve an existing retired limit until the user chooses
                // another value. Do not silently increase their disk budget.
                limits = current == 128 || current == 256
                    ? new int[]{-1, current, 512, 1024, 2048, 4096, 8192, 16384, 0}
                    : GALLERY_CACHE_LIMITS;
                index = limits.length - 1;
                for (int i = 0; i < limits.length; i++) {
                    if (limits[i] == current) { index = i; break; }
                }
                renderLimit();
            }
            refreshStats();
            if (isAttachedToWindow() && getWindowVisibility() == View.VISIBLE) {
                removeCallbacks(refresh);
                postDelayed(refresh, 750);
            }
        }

        private void animateProgress(float target) {
            if (Float.isNaN(displayedProgress) || !isAttachedToWindow()) {
                if (progressAnimator != null) progressAnimator.cancel();
                progressAnimator = null;
                displayedProgress = targetProgress = target;
                slider.invalidate();
                return;
            }
            if (targetProgress == target) return;
            if (progressAnimator != null) progressAnimator.cancel();
            targetProgress = target;
            progressAnimator = android.animation.ValueAnimator.ofFloat(displayedProgress, target);
            progressAnimator.setDuration(180);
            progressAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            progressAnimator.addUpdateListener(animation -> {
                displayedProgress = (Float) animation.getAnimatedValue();
                slider.invalidate();
            });
            progressAnimator.start();
        }

        private void renderLimit() {
            animateProgress(index / (float) (limits.length - 1));
            String label = galleryLimitLabel(limits[index]);
            limitValue.setText(label);
            slider.setContentDescription(galleryText("gallery_cache_title") + ", " + label);
            strip.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16), surface()));
            minus.updateColors();
            plus.updateColors();
            limitValue.setTextColor(secondaryText());
            clearValue.setTextColor(secondaryText());
            cacheStatus.setTextColor(secondaryText());
            slider.invalidate();
        }

        private void refreshStats() {
            long bytes = org.telegram.utils.gallery.GalleryThumbnailCache.sizeBytes();
            int count = org.telegram.utils.gallery.GalleryThumbnailCache.thumbnailCount();
            String size = bytes < 0 ? (org.telegram.utils.gallery.GalleryThumbnailCache.existsOnDisk() ? "—" : "0") :
                org.telegram.messenger.OriGramSettingsStrings.formatFileSize(bytes);
            String n = count < 0 ? (org.telegram.utils.gallery.GalleryThumbnailCache.existsOnDisk() ? "—" : "0") :
                java.text.NumberFormat.getIntegerInstance().format(count);
            String text = org.telegram.messenger.OriGramSettingsStrings.ogText("gallery_cache_stats", size, n);
            if (!TextUtils.equals(clearValue.getText(), text)) clearValue.setText(text);
            String key = org.telegram.utils.gallery.GalleryThumbnailCache.statusKey();
            String status = "gallery_cache_status_filling".equals(key)
                ? org.telegram.messenger.OriGramSettingsStrings.ogText(key,
                    org.telegram.utils.gallery.GalleryThumbnailCache.progressPercent() + "%")
                : "gallery_cache_status_preparing".equals(key)
                    ? org.telegram.messenger.OriGramSettingsStrings.ogText("gallery_cache_status_preparing_progress",
                        org.telegram.utils.gallery.GalleryThumbnailCache.preparationPercent() + "%")
                    : galleryText(key);
            if (!TextUtils.equals(cacheStatus.getText(), status)) cacheStatus.setText(status);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            org.telegram.utils.gallery.GalleryThumbnailCache.prepareFromSettings();
            reload();
            removeCallbacks(refresh);
            post(refresh);
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (refresh == null || cacheStatus == null || clearValue == null) return;
            removeCallbacks(refresh);
            if (visibility == View.VISIBLE && isAttachedToWindow()) {
                refreshStats();
                postDelayed(refresh, 750);
            }
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(refresh);
            if (progressAnimator != null) progressAnimator.cancel();
            progressAnimator = null;
            displayedProgress = targetProgress = Float.NaN;
            super.onDetachedFromWindow();
        }
    }

    private void confirmGalleryCacheLimit(int oldLimit, int newLimit, Runnable apply, Runnable cancel) {
        if (getParentActivity() == null || getParentActivity().isFinishing()) {
            cancel.run();
            return;
        }
        Context context = getParentActivity();
        org.telegram.ui.ActionBar.BottomSheet.Builder builder =
            new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(16), AndroidUtilities.dp(20), AndroidUtilities.dp(16));

        TextView title = new TextView(context);
        title.setGravity(Gravity.CENTER);
        title.setTextSize(20);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
        title.setText(galleryText("gallery_cache_limit_confirm_title"));
        panel.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));

        TextView description = new TextView(context);
        description.setTextSize(15);
        description.setGravity(Gravity.CENTER);
        description.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, getResourceProvider()));
        description.setText(galleryText(newLimit < 0 ? "gallery_cache_disable_confirm_info" : "gallery_cache_limit_confirm_info"));
        panel.addView(description, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));

        TextView change = new TextView(context);
        change.setGravity(Gravity.CENTER);
        change.setTextSize(15);
        change.setTypeface(AndroidUtilities.bold());
        change.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
        change.setText(galleryLimitLabel(oldLimit) + " → " + galleryLimitLabel(newLimit));
        panel.addView(change, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));

        TextView confirm = new TextView(context);
        confirm.setText(galleryText("gallery_cache_limit_apply"));
        confirm.setTextSize(15);
        confirm.setTypeface(AndroidUtilities.bold());
        confirm.setGravity(Gravity.CENTER);
        confirm.setMinHeight(AndroidUtilities.dp(48));
        int red = Theme.getColor(Theme.key_text_RedRegular, getResourceProvider());
        confirm.setTextColor(red);
        int background = Theme.getColor(Theme.key_dialogBackground, getResourceProvider());
        confirm.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(16),
            androidx.core.graphics.ColorUtils.blendARGB(background, red, .13f),
            androidx.core.graphics.ColorUtils.blendARGB(background, red, .25f)));
        panel.addView(confirm, LayoutHelper.createLinear(-1, -2));

        builder.setCustomView(panel);
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(true);
        org.telegram.ui.ActionBar.BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        final boolean[] accepted = {false};
        confirm.setOnClickListener(v -> {
            if (accepted[0]) return;
            accepted[0] = true;
            confirm.setEnabled(false);
            apply.run();
            sheet.dismiss();
        });
        if (showDialog(sheet, dialog -> {
            if (!accepted[0]) cancel.run();
        }) == null) cancel.run();
    }

    private void confirmClearGalleryCache() {
        if (getParentActivity() == null || getParentActivity().isFinishing()) return;
        Context context = getParentActivity();
        org.telegram.ui.ActionBar.BottomSheet.Builder builder =
            new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(16), AndroidUtilities.dp(20), AndroidUtilities.dp(16));

        TextView title = new TextView(context);
        title.setGravity(Gravity.CENTER);
        title.setTextSize(20);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
        title.setText(galleryText("gallery_cache_confirm_title"));
        panel.addView(title, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));

        TextView description = new TextView(context);
        description.setTextSize(15);
        description.setGravity(Gravity.CENTER);
        description.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, getResourceProvider()));
        description.setText(galleryText("gallery_cache_confirm_info"));
        panel.addView(description, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));

        long bytes = org.telegram.utils.gallery.GalleryThumbnailCache.sizeBytes();
        int count = org.telegram.utils.gallery.GalleryThumbnailCache.thumbnailCount();
        if (bytes >= 0 && count >= 0) {
            TextView stats = new TextView(context);
            stats.setGravity(Gravity.CENTER);
            stats.setTextSize(14);
            stats.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, getResourceProvider()));
            stats.setText(org.telegram.messenger.OriGramSettingsStrings.ogText("gallery_cache_stats",
                org.telegram.messenger.OriGramSettingsStrings.formatFileSize(bytes),
                java.text.NumberFormat.getIntegerInstance().format(count)));
            panel.addView(stats, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 12));
        }

        TextView confirm = new TextView(context);
        confirm.setText(galleryText("gallery_cache_clear"));
        confirm.setTextSize(15);
        confirm.setTypeface(AndroidUtilities.bold());
        confirm.setGravity(Gravity.CENTER);
        confirm.setMinHeight(AndroidUtilities.dp(48));
        int red = Theme.getColor(Theme.key_text_RedRegular, getResourceProvider());
        confirm.setTextColor(red);
        int background = Theme.getColor(Theme.key_dialogBackground, getResourceProvider());
        confirm.setBackground(Theme.createSimpleSelectorRoundRectDrawable(AndroidUtilities.dp(16),
            androidx.core.graphics.ColorUtils.blendARGB(background, red, .13f),
            androidx.core.graphics.ColorUtils.blendARGB(background, red, .25f)));
        panel.addView(confirm, LayoutHelper.createLinear(-1, -2));

        builder.setCustomView(panel);
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(true);
        org.telegram.ui.ActionBar.BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        confirm.setOnClickListener(v -> {
            confirm.setEnabled(false);
            org.telegram.utils.gallery.GalleryThumbnailCache.clear();
            sheet.dismiss();
        });
        showDialog(sheet);
    }

    private void updateRows(boolean fullNotify) {

        rowCount = 0;
        usageSectionRow = rowCount++;
        storageUsageRow = rowCount++;
        galleryCacheRow = rowCount++;
        dataUsageRow = rowCount++;
        storageNumRow = -1;
        storageDirs = AndroidUtilities.getRootDirs();
        if (storageDirs.size() > 1) {
            storageNumRow = rowCount++;
        }
        usageSection2Row = rowCount++;
        mediaDownloadSectionRow = rowCount++;
        mobileRow = rowCount++;
        wifiRow = rowCount++;
        roamingRow = rowCount++;
        DownloadController dc = getDownloadController();
        boolean isDefault = !(
            !dc.lowPreset.equals(dc.getCurrentRoamingPreset()) || dc.lowPreset.isEnabled() != dc.roamingPreset.enabled ||
            !dc.mediumPreset.equals(dc.getCurrentMobilePreset()) || dc.mediumPreset.isEnabled() != dc.mobilePreset.enabled ||
            !dc.highPreset.equals(dc.getCurrentWiFiPreset()) || dc.highPreset.isEnabled() != dc.wifiPreset.enabled
        );
        int wasResetDownloadRow = resetDownloadRow;
        resetDownloadRow = isDefault ? -1 : rowCount++;
        if (listAdapter != null && !fullNotify) {
            if (wasResetDownloadRow < 0 && resetDownloadRow >= 0) {
                listAdapter.notifyItemChanged(roamingRow);
                listAdapter.notifyItemInserted(resetDownloadRow);
            } else if (wasResetDownloadRow >= 0 && resetDownloadRow < 0) {
                listAdapter.notifyItemChanged(roamingRow);
                listAdapter.notifyItemRemoved(wasResetDownloadRow);
            } else {
                fullNotify = true;
            }
        }
        mediaDownloadSection2Row = rowCount++;

        saveToGallerySectionRow = rowCount++;
        saveToGalleryPeerRow = rowCount++;
        saveToGalleryGroupsRow = rowCount++;
        saveToGalleryChannelsRow = rowCount++;
        saveToGalleryDividerRow = rowCount++;

//        autoplayHeaderRow = rowCount++;
//        autoplayGifsRow = rowCount++;
//        autoplayVideoRow = rowCount++;
//        autoplaySectionRow = rowCount++;
        streamSectionRow = rowCount++;
        enableStreamRow = rowCount++;
        if (SharedConfig.isOriGramDeveloperMode()) {
            enableMkvRow = rowCount++;
            enableAllStreamRow = rowCount++;
        } else {
            enableAllStreamRow = -1;
            enableMkvRow = -1;
        }
        enableAllStreamInfoRow = rowCount++;

        enableCacheStreamRow = -1;//rowCount++;
        callsSectionRow = rowCount++;
        useLessDataForCallsRow = rowCount++;
//        quickRepliesRow = rowCount++;
        callsSection2Row = rowCount++;
        proxySectionRow = rowCount++;
        proxyRow = rowCount++;
        proxySection2Row = rowCount++;
        clearDraftsRow = rowCount++;
        clearDraftsSectionRow = rowCount++;

        if (listAdapter != null && fullNotify) {
            listAdapter.notifyDataSetChanged();
        }
    }

    private void loadCacheSize() {
        final Runnable fireLoading = () -> {
            storageUsageLoading = true;
            if (listAdapter != null && storageUsageRow >= 0) {
                rebind(storageUsageRow);
            }
        };
        AndroidUtilities.runOnUIThread(fireLoading, 100);

        final long start = System.currentTimeMillis();
        CacheControlActivity.calculateTotalSize(size -> {
            AndroidUtilities.cancelRunOnUIThread(fireLoading);
            updateStorageUsageAnimated = updateStorageUsageAnimated || (System.currentTimeMillis() - start) > 120;
            storageUsageSize = size;
            storageUsageLoading = false;
            if (listAdapter != null && storageUsageRow >= 0) {
                rebind(storageUsageRow);
            }
        });

    }

    private void rebind(int position) {
        if (listView == null || listAdapter == null) {
            return;
        }
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            RecyclerView.ViewHolder holder = listView.getChildViewHolder(child);
            if (holder != null && holder.getAdapterPosition() == position) {
                listAdapter.onBindViewHolder(holder, position);
                return;
            }
        }
    }

    private void rebindAll() {
        if (listView == null || listAdapter == null) {
            return;
        }
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            RecyclerView.ViewHolder holder = listView.getChildViewHolder(child);
            if (holder != null) {
                listAdapter.onBindViewHolder(holder, listView.getChildAdapterPosition(child));
            }
        }
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        CacheControlActivity.canceled = true;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.DataSettings));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        listAdapter = new ListAdapter(context);

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new RecyclerListView(context) {
            @Override
            public Integer getSelectorColor(int position) {
                if (position == resetDownloadRow) {
                    return Theme.multAlpha(getThemedColor(Theme.key_text_RedRegular), .1f);
                }
                return getThemedColor(Theme.key_listSelector);
            }
        };
        listView.setSections();
        listView.setVerticalScrollBarEnabled(false);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT));
        listView.setAdapter(listAdapter);
        listView.setSectionsDrawBackground(true);
        listView.setOnItemClickListener((view, position, x, y) -> {
            if (position == saveToGalleryGroupsRow || position == saveToGalleryChannelsRow || position == saveToGalleryPeerRow) {
                int flag;
                if (position == saveToGalleryGroupsRow) {
                    flag = SharedConfig.SAVE_TO_GALLERY_FLAG_GROUP;
                } else if (position == saveToGalleryChannelsRow) {
                    flag = SharedConfig.SAVE_TO_GALLERY_FLAG_CHANNELS;
                } else {
                    flag = SharedConfig.SAVE_TO_GALLERY_FLAG_PEER;
                }
                if (LocaleController.isRTL && x <= AndroidUtilities.dp(76) || !LocaleController.isRTL && x >= view.getMeasuredWidth() - AndroidUtilities.dp(76)) {
                    SaveToGallerySettingsHelper.getSettings(flag).toggle();
                    AndroidUtilities.updateVisibleRows(listView);
                } else {
                    Bundle bundle = new Bundle();
                    bundle.putInt("type", flag);
                    presentFragment(new SaveToGallerySettingsActivity(bundle));
                }

            } else if (position == mobileRow || position == roamingRow || position == wifiRow) {
                if (LocaleController.isRTL && x <= AndroidUtilities.dp(76) || !LocaleController.isRTL && x >= view.getMeasuredWidth() - AndroidUtilities.dp(76)) {
                    boolean wasEnabled = listAdapter.isRowEnabled(resetDownloadRow);

                    NotificationsCheckCell cell = (NotificationsCheckCell) view;
                    boolean checked = cell.isChecked();

                    DownloadController.Preset preset;
                    DownloadController.Preset defaultPreset;
                    String key;
                    String key2;
                    int num;
                    if (position == mobileRow) {
                        preset = DownloadController.getInstance(currentAccount).mobilePreset;
                        defaultPreset = DownloadController.getInstance(currentAccount).mediumPreset;
                        key = "mobilePreset";
                        key2 = "currentMobilePreset";
                        num = 0;
                    } else if (position == wifiRow) {
                        preset = DownloadController.getInstance(currentAccount).wifiPreset;
                        defaultPreset = DownloadController.getInstance(currentAccount).highPreset;
                        key = "wifiPreset";
                        key2 = "currentWifiPreset";
                        num = 1;
                    } else {
                        preset = DownloadController.getInstance(currentAccount).roamingPreset;
                        defaultPreset = DownloadController.getInstance(currentAccount).lowPreset;
                        key = "roamingPreset";
                        key2 = "currentRoamingPreset";
                        num = 2;
                    }
                    if (!checked && preset.enabled) {
                        preset.set(defaultPreset);
                    } else {
                        preset.enabled = !preset.enabled;
                    }
                    SharedPreferences.Editor editor = MessagesController.getMainSettings(currentAccount).edit();
                    editor.putString(key, preset.toString());
                    editor.putInt(key2, 3);
                    editor.commit();

                    cell.setChecked(!checked);
                    RecyclerView.ViewHolder holder = listView.findContainingViewHolder(view);
                    if (holder != null) {
                        listAdapter.onBindViewHolder(holder, position);
                    }
                    DownloadController.getInstance(currentAccount).checkAutodownloadSettings();
                    DownloadController.getInstance(currentAccount).savePresetToServer(num);
                    updateRows(false);
                } else {
                    int type;
                    if (position == mobileRow) {
                        type = 0;
                    } else if (position == wifiRow) {
                        type = 1;
                    } else {
                        type = 2;
                    }
                    presentFragment(new DataAutoDownloadActivity(type));
                }
            } else if (position == resetDownloadRow) {
                if (getParentActivity() == null || !view.isEnabled()) {
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(LocaleController.getString(R.string.ResetAutomaticMediaDownloadAlertTitle));
                builder.setMessage(LocaleController.getString(R.string.ResetAutomaticMediaDownloadAlert));
                builder.setPositiveButton(LocaleController.getString(R.string.Reset), (dialogInterface, i) -> {
                    DownloadController.Preset preset;
                    DownloadController.Preset defaultPreset;
                    String key;

                    SharedPreferences.Editor editor = MessagesController.getMainSettings(currentAccount).edit();
                    for (int a = 0; a < 3; a++) {
                        if (a == 0) {
                            preset = DownloadController.getInstance(currentAccount).mobilePreset;
                            defaultPreset = DownloadController.getInstance(currentAccount).mediumPreset;
                            key = "mobilePreset";
                        } else if (a == 1) {
                            preset = DownloadController.getInstance(currentAccount).wifiPreset;
                            defaultPreset = DownloadController.getInstance(currentAccount).highPreset;
                            key = "wifiPreset";
                        } else {
                            preset = DownloadController.getInstance(currentAccount).roamingPreset;
                            defaultPreset = DownloadController.getInstance(currentAccount).lowPreset;
                            key = "roamingPreset";
                        }
                        preset.set(defaultPreset);
                        preset.enabled = defaultPreset.isEnabled();
                        editor.putInt("currentMobilePreset", DownloadController.getInstance(currentAccount).currentMobilePreset = 3);
                        editor.putInt("currentWifiPreset", DownloadController.getInstance(currentAccount).currentWifiPreset = 3);
                        editor.putInt("currentRoamingPreset", DownloadController.getInstance(currentAccount).currentRoamingPreset = 3);
                        editor.putString(key, preset.toString());
                    }
                    editor.commit();
                    DownloadController.getInstance(currentAccount).checkAutodownloadSettings();
                    for (int a = 0; a < 3; a++) {
                        DownloadController.getInstance(currentAccount).savePresetToServer(a);
                    }
                    listAdapter.notifyItemRangeChanged(mobileRow, 4);
                    updateRows(false);
                });
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                AlertDialog dialog = builder.create();
                showDialog(dialog);
                TextView button = (TextView) dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            } else if (position == storageUsageRow) {
                presentFragment(new CacheControlActivity());
            } else if (position == useLessDataForCallsRow) {
                final SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                int selected = 0;
                switch (preferences.getInt("VoipDataSaving", VoIPHelper.getDataSavingDefault())) {
                    case Instance.DATA_SAVING_NEVER:
                        selected = 0;
                        break;
                    case Instance.DATA_SAVING_ROAMING:
                        selected = 1;
                        break;
                    case Instance.DATA_SAVING_MOBILE:
                        selected = 2;
                        break;
                    case Instance.DATA_SAVING_ALWAYS:
                        selected = 3;
                        break;
                }
                Dialog dlg = AlertsCreator.createSingleChoiceDialog(getParentActivity(), new String[]{
                                LocaleController.getString(R.string.UseLessDataNever),
                                LocaleController.getString(R.string.UseLessDataOnRoaming),
                                LocaleController.getString(R.string.UseLessDataOnMobile),
                                LocaleController.getString(R.string.UseLessDataAlways)},
                        LocaleController.getString(R.string.VoipUseLessData), selected, (dialog, which) -> {
                            int val = -1;
                            switch (which) {
                                case 0:
                                    val = Instance.DATA_SAVING_NEVER;
                                    break;
                                case 1:
                                    val = Instance.DATA_SAVING_ROAMING;
                                    break;
                                case 2:
                                    val = Instance.DATA_SAVING_MOBILE;
                                    break;
                                case 3:
                                    val = Instance.DATA_SAVING_ALWAYS;
                                    break;
                            }
                            if (val != -1) {
                                preferences.edit().putInt("VoipDataSaving", val).commit();
                                updateVoipUseLessData = true;
                            }
                            if (listAdapter != null) {
                                listAdapter.notifyItemChanged(position);
                            }
                        });
                setVisibleDialog(dlg);
                dlg.show();
            } else if (position == dataUsageRow) {
                presentFragment(new DataUsage2Activity());
            } else if (position == storageNumRow) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(LocaleController.getString(R.string.StoragePath));
                final LinearLayout linearLayout = new LinearLayout(getParentActivity());
                linearLayout.setOrientation(LinearLayout.VERTICAL);
                builder.setView(linearLayout);

                String dir = storageDirs.get(0).getAbsolutePath();
                if (!TextUtils.isEmpty(SharedConfig.storageCacheDir)) {
                    for (int a = 0, N = storageDirs.size(); a < N; a++) {
                        String path = storageDirs.get(a).getAbsolutePath();
                        if (path.startsWith(SharedConfig.storageCacheDir)) {
                            dir = path;
                            break;
                        }
                    }
                }

                boolean fullString = true;
                try {
                    fullString = storageDirs.size() != 2 || storageDirs.get(0).getAbsolutePath().contains("/storage/emulated/") == storageDirs.get(1).getAbsolutePath().contains("/storage/emulated/");
                } catch (Exception ignore) {}

                for (int a = 0, N = storageDirs.size(); a < N; a++) {
                    File file = storageDirs.get(a);
                    String storageDir = file.getAbsolutePath();
                    LanguageCell cell = new LanguageCell(context);
                    cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
                    cell.setTag(a);
                    String description;
                    boolean isInternal = storageDir.contains("/storage/emulated/");
                    if (fullString && !isInternal) {
                        description = LocaleController.formatString(R.string.StoragePathFreeValueExternal, AndroidUtilities.formatFileSize(file.getFreeSpace()), storageDir);
                    } else {
                        if (isInternal) {
                            description = LocaleController.formatString(R.string.StoragePathFreeInternal, AndroidUtilities.formatFileSize(file.getFreeSpace()));
                        } else {
                            description = LocaleController.formatString(R.string.StoragePathFreeExternal, AndroidUtilities.formatFileSize(file.getFreeSpace()));
                        }
                    }

                    cell.setValue(
                            isInternal ? LocaleController.getString(R.string.InternalStorage) : LocaleController.getString(R.string.SdCard),
                            description
                    );
                    cell.setLanguageSelected(storageDir.startsWith(dir), false);
                    cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_dialogButtonSelector), 2));
                    linearLayout.addView(cell);
                    cell.setOnClickListener(v -> {
                        if (!TextUtils.equals(SharedConfig.storageCacheDir, storageDir)) {
                            if (!isInternal) {
                                AlertDialog.Builder confirAlert = new AlertDialog.Builder(getContext());
                                confirAlert.setTitle(LocaleController.getString(R.string.DecreaseSpeed));
                                confirAlert.setMessage(LocaleController.getString(R.string.SdCardAlert));
                                confirAlert.setPositiveButton(LocaleController.getString(R.string.Proceed), (dialog, which) -> {
                                   setStorageDirectory(storageDir);
                                   builder.getDismissRunnable().run();
                                });
                                confirAlert.setNegativeButton(LocaleController.getString(R.string.Back), null);
                                confirAlert.show();
                            } else {
                                setStorageDirectory(storageDir);
                                builder.getDismissRunnable().run();
                            }

                        }
                    });
                }
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                showDialog(builder.create());
            } else if (position == proxyRow) {
                presentFragment(new ProxyListActivity());
            } else if (position == enableStreamRow) {
                SharedConfig.toggleStreamMedia();
                TextCheckCell textCheckCell = (TextCheckCell) view;
                textCheckCell.setChecked(SharedConfig.streamMedia);
            } else if (position == enableAllStreamRow) {
                SharedConfig.toggleStreamAllVideo();
                TextCheckCell textCheckCell = (TextCheckCell) view;
                textCheckCell.setChecked(SharedConfig.streamAllVideo);
            } else if (position == enableMkvRow) {
                SharedConfig.toggleStreamMkv();
                TextCheckCell textCheckCell = (TextCheckCell) view;
                textCheckCell.setChecked(SharedConfig.streamMkv);
            } else if (position == enableCacheStreamRow) {
                SharedConfig.toggleSaveStreamMedia();
                TextCheckCell textCheckCell = (TextCheckCell) view;
                textCheckCell.setChecked(SharedConfig.saveStreamMedia);
            } else if (position == autoplayGifsRow) {
                SharedConfig.toggleAutoplayGifs();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.isAutoplayGifs());
                }
            } else if (position == autoplayVideoRow) {
                SharedConfig.toggleAutoplayVideo();
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(SharedConfig.isAutoplayVideo());
                }
            } else if (position == clearDraftsRow) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(LocaleController.getString(R.string.AreYouSureClearDraftsTitle));
                builder.setMessage(LocaleController.getString(R.string.AreYouSureClearDrafts));
                builder.setPositiveButton(LocaleController.getString(R.string.Delete), (dialogInterface, i) -> {
                    TLRPC.TL_messages_clearAllDrafts req = new TLRPC.TL_messages_clearAllDrafts();
                    getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> getMediaDataController().clearAllDrafts(true)));
                });
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            }
        });
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setDurations(350);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);

        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    private void setStorageDirectory(String storageDir) {
        SharedConfig.storageCacheDir = storageDir;
        SharedConfig.saveConfig();
        if (storageDir != null) {
            SharedConfig.readOnlyStorageDirAlertShowed = false;
        }
        rebind(storageNumRow);
        ImageLoader.getInstance().checkMediaPaths(() -> {
            CacheControlActivity.resetCalculatedTotalSIze();
            loadCacheSize();
        });
    }

    @Override
    protected void onDialogDismiss(Dialog dialog) {
        DownloadController.getInstance(currentAccount).checkAutodownloadSettings();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCacheSize();
        rebindAll();
        updateRows(false);
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case 0: {
                    break;
                }
                case 7: {
                    ((GalleryCacheControls) holder.itemView).reload();
                    break;
                }
                case 6: {
                    TextCell textCell = (TextCell) holder.itemView;
                    if (position == storageUsageRow) {
                        if (storageUsageLoading) {
                            textCell.setTextAndValueAndColorfulIcon(LocaleController.getString(R.string.StorageUsage), "", false, R.drawable.msg_filled_storageusage, 0xFF4F85F6, 0xFF3568E8, false);
                            textCell.setDrawLoading(true, 45, updateStorageUsageAnimated);
                        } else {
                            textCell.setTextAndValueAndColorfulIcon(LocaleController.getString(R.string.StorageUsage), storageUsageSize <= 0 ? "" : AndroidUtilities.formatFileSize(storageUsageSize), true, R.drawable.msg_filled_storageusage, 0xFF4F85F6, 0xFF3568E8, false);
                            textCell.setDrawLoading(false, 45, updateStorageUsageAnimated);
                        }
                        updateStorageUsageAnimated = false;
                    } else if (position == dataUsageRow) {
                        StatsController statsController = StatsController.getInstance(currentAccount);
                        long size = (
                            statsController.getReceivedBytesCount(0, StatsController.TYPE_TOTAL) +
                            statsController.getReceivedBytesCount(1, StatsController.TYPE_TOTAL) +
                            statsController.getReceivedBytesCount(2, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(0, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(1, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(2, StatsController.TYPE_TOTAL)
                        );
                        textCell.setTextAndValueAndColorfulIcon(LocaleController.getString(R.string.NetworkUsage), AndroidUtilities.formatFileSize(size), true, R.drawable.msg_filled_datausage, 0xFF55CA47, 0xFF27B434, false);
                    } else if (position == storageNumRow) {
                        String dir = storageDirs.get(0).getAbsolutePath();
                        if (!TextUtils.isEmpty(SharedConfig.storageCacheDir)) {
                            for (int a = 0, N = storageDirs.size(); a < N; a++) {
                                String path = storageDirs.get(a).getAbsolutePath();
                                if (path.startsWith(SharedConfig.storageCacheDir)) {
                                    dir = path;
                                    break;
                                }
                            }
                        }
                        final String value = dir == null || dir.contains("/storage/emulated/") ? LocaleController.getString(R.string.InternalStorage) : LocaleController.getString(R.string.SdCard);
                        textCell.setTextAndValueAndColorfulIcon(LocaleController.getString(R.string.StoragePath), value, true, R.drawable.msg_filled_sdcard, 0xFFF09F1B, 0xFFE18A11, false);
                    }
                    // the same text inset as the colorful rows of the main settings screen, which have no dividers
                    textCell.setOffsetFromImage(64);
                    break;
                }
                case 1: {
                    TextSettingsCell textCell = (TextSettingsCell) holder.itemView;
                    textCell.setCanDisable(false);
                    ThemeBind.textColor(textCell.getTextView(), Theme.key_windowBackgroundWhiteBlackText);
                    if (position == useLessDataForCallsRow) {
                        textCell.setIcon(0);
                        SharedPreferences preferences = MessagesController.getGlobalMainSettings();
                        String value = null;
                        switch (preferences.getInt("VoipDataSaving", VoIPHelper.getDataSavingDefault())) {
                            case Instance.DATA_SAVING_NEVER:
                                value = LocaleController.getString(R.string.UseLessDataNever);
                                break;
                            case Instance.DATA_SAVING_MOBILE:
                                value = LocaleController.getString(R.string.UseLessDataOnMobile);
                                break;
                            case Instance.DATA_SAVING_ROAMING:
                                value = LocaleController.getString(R.string.UseLessDataOnRoaming);
                                break;
                            case Instance.DATA_SAVING_ALWAYS:
                                value = LocaleController.getString(R.string.UseLessDataAlways);
                                break;
                        }
                        textCell.setTextAndValue(LocaleController.getString(R.string.VoipUseLessData), value, updateVoipUseLessData, true);
                        updateVoipUseLessData = false;
                    } else if (position == proxyRow) {
                        textCell.setIcon(0);
                        textCell.setText(LocaleController.getString(R.string.ProxySettings), false);
                    } else if (position == resetDownloadRow) {
                        textCell.setIcon(0);
                        textCell.setCanDisable(true);
                        ThemeBind.textColor(textCell.getTextView(), Theme.key_text_RedRegular);
                        textCell.setText(LocaleController.getString(R.string.ResetAutomaticMediaDownload), false);
                    } else if (position == clearDraftsRow) {
                        textCell.setIcon(0);
                        textCell.setText(LocaleController.getString(R.string.PrivacyDeleteCloudDrafts), false);
                    }
                    break;
                }
                case 2: {
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    if (position == mediaDownloadSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.AutomaticMediaDownload));
                    } else if (position == usageSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.DataUsage));
                    } else if (position == callsSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Calls));
                    } else if (position == proxySectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Proxy));
                    } else if (position == streamSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Streaming));
                    } else if (position == autoplayHeaderRow) {
                        headerCell.setText(LocaleController.getString(R.string.AutoplayMedia));
                    } else if (position == saveToGallerySectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.SaveToGallerySettings));
                    }
                    break;
                }
                case 3: {
                    TextCheckCell checkCell = (TextCheckCell) holder.itemView;
                    if (position == enableStreamRow) {
                        checkCell.setTextAndCheck(LocaleController.getString(R.string.EnableStreaming), SharedConfig.streamMedia, enableAllStreamRow != -1);
                    } else if (position == enableCacheStreamRow) {
                        //checkCell.setTextAndCheck(LocaleController.getString(R.string.CacheStreamFile), SharedConfig.saveStreamMedia, true);
                    } else if (position == enableMkvRow) {
                        checkCell.setTextAndCheck("(beta only) Show MKV as Video", SharedConfig.streamMkv, true);
                    } else if (position == enableAllStreamRow) {
                        checkCell.setTextAndCheck("(beta only) Stream All Videos", SharedConfig.streamAllVideo, false);
                    } else if (position == autoplayGifsRow) {
                        checkCell.setTextAndCheck(LocaleController.getString(R.string.AutoplayGIF), SharedConfig.isAutoplayGifs(), true);
                    } else if (position == autoplayVideoRow) {
                        checkCell.setTextAndCheck(LocaleController.getString(R.string.AutoplayVideo), SharedConfig.isAutoplayVideo(), false);
                    }
                    break;
                }
                case 4: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    if (position == enableAllStreamInfoRow) {
                        cell.setText(LocaleController.getString(R.string.EnableAllStreamingInfo));
                    }
                    break;
                }
                case 5: {
                    NotificationsCheckCell checkCell = (NotificationsCheckCell) holder.itemView;

                    String text;
                    CharSequence description = null;
                    DownloadController.Preset preset = null;
                    boolean enabled, divider = true;
                    if (position == saveToGalleryPeerRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryPrivate);
                        description = SaveToGallerySettingsHelper.user.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.user.enabled();
                    } else if (position == saveToGalleryGroupsRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryGroups);
                        description = SaveToGallerySettingsHelper.groups.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.groups.enabled();
                    } else if (position == saveToGalleryChannelsRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryChannels);
                        description = SaveToGallerySettingsHelper.channels.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.channels.enabled();
                        divider = false;
                    } else if (position == mobileRow) {
                        text = LocaleController.getString(R.string.WhenUsingMobileData);
                        enabled = DownloadController.getInstance(currentAccount).mobilePreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentMobilePreset();
                    } else if (position == wifiRow) {
                        text = LocaleController.getString(R.string.WhenConnectedOnWiFi);
                        enabled = DownloadController.getInstance(currentAccount).wifiPreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentWiFiPreset();
                    } else {
                        text = LocaleController.getString(R.string.WhenRoaming);
                        enabled = DownloadController.getInstance(currentAccount).roamingPreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentRoamingPreset();
                        divider = resetDownloadRow >= 0;
                    }
                    boolean checked;
                    if (preset != null) {
                        StringBuilder builder = new StringBuilder();
                        boolean photos = false;
                        boolean videos = false;
                        boolean files = false;
                        int count = 0;
                        for (int a = 0; a < preset.mask.length; a++) {
                            if (!photos && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_PHOTO) != 0) {
                                photos = true;
                                count++;
                            }
                            if (!videos && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_VIDEO) != 0) {
                                videos = true;
                                count++;
                            }
                            if (!files && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_DOCUMENT) != 0) {
                                files = true;
                                count++;
                            }
                        }
                        if (preset.enabled && count != 0) {
                            if (photos) {
                                builder.append(LocaleController.getString(R.string.AutoDownloadPhotosOn));
                            }
                            if (videos) {
                                if (builder.length() > 0) {
                                    builder.append(", ");
                                }
                                builder.append(LocaleController.getString(R.string.AutoDownloadVideosOn));
                                builder.append(String.format(" (%1$s)", AndroidUtilities.formatFileSize(preset.sizes[DownloadController.typeToIndex(DownloadController.AUTODOWNLOAD_TYPE_VIDEO)], true, false)));
                            }
                            if (files) {
                                if (builder.length() > 0) {
                                    builder.append(", ");
                                }
                                builder.append(LocaleController.getString(R.string.AutoDownloadFilesOn));
                                builder.append(String.format(" (%1$s)", AndroidUtilities.formatFileSize(preset.sizes[DownloadController.typeToIndex(DownloadController.AUTODOWNLOAD_TYPE_DOCUMENT)], true, false)));
                            }
                        } else {
                            builder.append(LocaleController.getString(R.string.NoMediaAutoDownload));
                        }
                        checked = (photos || videos || files) && enabled;
                        description = builder;
                    } else {
                        checked = enabled;
                    }
                    checkCell.setAnimationsEnabled(true);
                    checkCell.setTextAndValueAndCheck(text, description, checked, 0, true, divider);
                    break;
                }
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            int viewType = holder.getItemViewType();
            if (viewType == 3) {
                TextCheckCell checkCell = (TextCheckCell) holder.itemView;
                int position = holder.getAdapterPosition();
                if (position == enableCacheStreamRow) {
                    checkCell.setChecked(SharedConfig.saveStreamMedia);
                } else if (position == enableStreamRow) {
                    checkCell.setChecked(SharedConfig.streamMedia);
                } else if (position == enableAllStreamRow) {
                    checkCell.setChecked(SharedConfig.streamAllVideo);
                } else if (position == enableMkvRow) {
                    checkCell.setChecked(SharedConfig.streamMkv);
                } else if (position == autoplayGifsRow) {
                    checkCell.setChecked(SharedConfig.isAutoplayGifs());
                } else if (position == autoplayVideoRow) {
                    checkCell.setChecked(SharedConfig.isAutoplayVideo());
                }
            }
        }

        public boolean isRowEnabled(int position) {
            return position == mobileRow || position == roamingRow || position == wifiRow || position == storageUsageRow || position == useLessDataForCallsRow || position == dataUsageRow || position == proxyRow || position == clearDraftsRow ||
                    position == enableCacheStreamRow || position == enableStreamRow || position == enableAllStreamRow || position == enableMkvRow || position == autoplayVideoRow || position == autoplayGifsRow ||
                    position == storageNumRow || position == saveToGalleryGroupsRow || position == saveToGalleryPeerRow || position == saveToGalleryChannelsRow || position == resetDownloadRow;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return isRowEnabled(holder.getAdapterPosition());
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0:
                    view = new ShadowSectionCell(mContext);
                    break;
                case 1:
                    view = new TextSettingsCell(mContext);
                    break;
                case 2:
                    view = new HeaderCell(mContext, 22);
                    break;
                case 3:
                    view = new TextCheckCell(mContext);
                    break;
                case 4:
                    view = new TextInfoPrivacyCell(mContext);
                    break;
                case 5:
                    view = new NotificationsCheckCell(mContext);
                    break;
                case 7:
                    view = new GalleryCacheControls(mContext, DataSettingsActivity.this::confirmClearGalleryCache, DataSettingsActivity.this::confirmGalleryCacheLimit);
                    break;
                case 6:
                default:
                    view = new TextCell(mContext);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == galleryCacheRow) return 7;
            if (position == mediaDownloadSection2Row || position == usageSection2Row || position == callsSection2Row || position == proxySection2Row || position == autoplaySectionRow || position == clearDraftsSectionRow || position == saveToGalleryDividerRow) {
                return 0;
            } else if (position == mediaDownloadSectionRow || position == streamSectionRow || position == callsSectionRow || position == usageSectionRow || position == proxySectionRow || position == autoplayHeaderRow || position == saveToGallerySectionRow) {
                return 2;
            } else if (position == enableCacheStreamRow || position == enableStreamRow || position == enableAllStreamRow || position == enableMkvRow || position == autoplayGifsRow || position == autoplayVideoRow) {
                return 3;
            } else if (position == enableAllStreamInfoRow) {
                return 4;
            } else if (position == mobileRow || position == wifiRow || position == roamingRow || position == saveToGalleryGroupsRow || position == saveToGalleryPeerRow || position == saveToGalleryChannelsRow) {
                return 5;
            } else if (position == storageUsageRow || position == dataUsageRow || position == storageNumRow) {
                return 6;
            } else {
                return 1;
            }
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{TextSettingsCell.class, TextCheckCell.class, HeaderCell.class, NotificationsCheckCell.class}, null, null, null, Theme.key_windowBackgroundWhite));

//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));

        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{NotificationsCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));





        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));


        return themeDescriptions;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }


    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_windowBackgroundWhiteValueText);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
