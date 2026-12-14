package org.telegram.ui;

import android.animation.ValueAnimator;
import android.view.animation.LinearInterpolator;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.core.graphics.ColorUtils;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.R;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

public final class OriGramUpdateSheet extends BottomSheet {
    private final Theme.ResourcesProvider resources;
    private final LinearLayout content;
    private final LinearLayout actions;
    private final LinearLayout download;
    private final TextView title, updateButton, newerButton, status, percent, cancelButton;
    private final TextView amount, speed, remaining;
    private final LinearLayout progressBottom;
    private final FrameLayout actionSlot;
    private int completionDownloadHeight;
    private boolean readyTransition;
    private Runnable pendingNewerUpdate;
    private boolean showDownloadPercent;
    private final UpdateProgressRing ring;
    private final ImageView downloadIcon;

    private static int dp(float value) {
        return AndroidUtilities.dp(value);
    }

    private static String text(int id) {
        return OriGramSystemIconInstaller.text(id);
    }

    public OriGramUpdateSheet(Context context, Theme.ResourcesProvider resources, String version,
                              boolean fallback) {
        super(context, false, resources);
        this.resources = resources;
        setOriGramDragHandle(true);
        setOriGramModalHostRequested(true);
        setApplyTopPadding(false);
        setApplyBottomPadding(false);
        // Completion drives the body's actual height on the same animator as the ring.
        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), 0);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        downloadIcon = createSheetIcon(context, resources, R.drawable.msg_download);
        downloadIcon.setBackground(null);
        FrameLayout iconContainer = new FrameLayout(context);
        ring = new UpdateProgressRing(context);
        iconContainer.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        iconContainer.addView(downloadIcon, new FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER));
        percent = metric("0%", false, true);
        percent.setGravity(Gravity.CENTER);
        percent.setTextSize(22);
        percent.setTextColor(color(Theme.key_windowBackgroundWhiteValueText));
        percent.setPadding(dp(2), 0, dp(2), 0);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            percent.setAutoSizeTextTypeUniformWithConfiguration(14, 22, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        percent.setVisibility(View.INVISIBLE);
        percent.setAlpha(0f);
        iconContainer.addView(percent, new FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER));
        content.addView(iconContainer, LayoutHelper.createLinear(68, 68, Gravity.CENTER_HORIZONTAL, 0, 4, 0, 8));
        title = label(text(R.string.OriGramUpdateTitle), 21, Theme.key_dialogTextBlack, true);
        title.setGravity(Gravity.CENTER);
        content.addView(title, LayoutHelper.createLinear(-1, -2));
        String currentVersion = displayVersion(BuildVars.ORIGRAM_VERSION);
        String targetVersion = displayVersion(version);
        LinearLayout versions = new LinearLayout(context);
        versions.setGravity(Gravity.CENTER);
        versions.setOrientation(LinearLayout.HORIZONTAL);
        {
            versions.addView(label(currentVersion, 14, Theme.key_dialogTextGray2, false));
            TextView arrow = label("→", 14, Theme.key_dialogTextGray2, false);
            versions.addView(arrow, LayoutHelper.createLinear(-2, -2, Gravity.CENTER_VERTICAL, 8, 0, 8, 0));
        }
        versions.addView(label(targetVersion, 14, Theme.key_windowBackgroundWhiteValueText, true));
        content.addView(versions, LayoutHelper.createLinear(-1, -2, Gravity.CENTER_HORIZONTAL, 0, 6, 0, 16));

        if (fallback) {
            TextView fallbackText = label(text(R.string.OriGramUpdateFallback), 14, Theme.key_dialogTextGray2, false);
            fallbackText.setGravity(Gravity.CENTER);
            content.addView(fallbackText, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 0, 0, 16));
        }

        actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setPadding(dp(20), 0, dp(20), dp(16));
        setOriGramNavigationContentPadding(actions);
        newerButton = button("", false);
        newerButton.setVisibility(View.GONE);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        actions.addView(row, LayoutHelper.createLinear(-1, -2));
        updateButton = button(text(R.string.OriGramUpdateInstall), true);
        row.addView(newerButton, new LinearLayout.LayoutParams(-1, dp(56)));
        actionSlot = new FrameLayout(context);
        row.addView(actionSlot, new LinearLayout.LayoutParams(-1, dp(48)));
        actionSlot.addView(updateButton, new FrameLayout.LayoutParams(-1, -1));

        download = new LinearLayout(context);
        download.setOrientation(LinearLayout.VERTICAL);
        download.setVisibility(View.GONE);
        content.addView(download, LayoutHelper.createLinear(-1, -2));
        status = label("", 14, Theme.key_dialogTextGray2, false);
        status.setGravity(Gravity.CENTER);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);

        amount = metric("—", false, false);
        amount.setGravity(Gravity.CENTER);
        speed = metric("—", false, false);
        remaining = metric("—", true, false);
        fitMetric(amount);
        fitMetric(speed);
        fitMetric(remaining);
        progressBottom = metricRow(speed, amount, remaining);
        // Keep status and metrics in the same compact row so switching
        // between connection and download states does not jump in height.
        FrameLayout progressHeader = new FrameLayout(context);
        progressHeader.addView(progressBottom, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        progressHeader.addView(status, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        download.addView(progressHeader, LayoutHelper.createLinear(-1, 24));
        download.setPadding(0, 0, 0, dp(12));
        cancelButton = button(text(R.string.Cancel), false);
        cancelButton.setVisibility(View.GONE);
        actionSlot.addView(cancelButton, new FrameLayout.LayoutParams(-1, -1));

        // Measure the fixed action footer first. The scrollable body alone changes height,
        // so its animated measure cannot briefly move or clip the bottom button.
        FrameLayout root = new FrameLayout(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                final int width = MeasureSpec.getSize(widthSpec);
                final int exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
                final int limit = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                        ? AndroidUtilities.displaySize.y : MeasureSpec.getSize(heightSpec);
                actions.measure(exactWidth, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST));
                scroll.measure(exactWidth, MeasureSpec.makeMeasureSpec(
                        Math.max(0, limit - actions.getMeasuredHeight()), MeasureSpec.AT_MOST));
                setMeasuredDimension(width, resolveSize(
                        scroll.getMeasuredHeight() + actions.getMeasuredHeight(), heightSpec));
            }

            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                final int width = right - left;
                final int footerTop = bottom - top - actions.getMeasuredHeight();
                scroll.layout(0, 0, width, footerTop);
                actions.layout(0, footerTop, width, bottom - top);
            }
        };
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -2));
        root.addView(actions, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setCustomView(root);
    }

    private static String displayVersion(String value) {
        if (value == null || value.isEmpty()) return "—";
        return value.startsWith("v") || value.startsWith("V") ? value : "v" + value;
    }

    private TextView metric(String value, boolean right, boolean bold) {
        TextView view = label(value, 13, Theme.key_dialogTextGray2, bold);
        view.setGravity((right ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setFontFeatureSettings("tnum");
        return view;
    }

    private void fitMetric(TextView view) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            view.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
    }

    private LinearLayout metricRow(TextView left, TextView center, TextView right) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(metricSide(left, false), new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams centerParams = new LinearLayout.LayoutParams(0, -1, 1.65f);
        centerParams.leftMargin = centerParams.rightMargin = dp(4);
        row.addView(center, centerParams);
        row.addView(metricSide(right, true), new LinearLayout.LayoutParams(0, -1, 1f));
        return row;
    }

    private LinearLayout metricSide(TextView value, boolean clock) {
        LinearLayout side = new LinearLayout(getContext());
        side.setOrientation(LinearLayout.HORIZONTAL);
        side.setGravity((clock ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        final View icon;
        if (clock) {
            icon = new View(getContext()) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override
                protected void onDraw(Canvas canvas) {
                    paint.setColor(color(Theme.key_dialogTextGray2));
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(AndroidUtilities.dpf2(1.35f));
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    final float x = getWidth() / 2f, y = getHeight() / 2f;
                    canvas.drawCircle(x, y, AndroidUtilities.dpf2(5.5f), paint);
                    canvas.drawLine(x, y, x, y - AndroidUtilities.dpf2(3), paint);
                    canvas.drawLine(x, y, x + AndroidUtilities.dpf2(2.5f), y + AndroidUtilities.dpf2(1.4f), paint);
                }
            };
        } else {
            ImageView image = new ImageView(getContext());
            image.setImageResource(R.drawable.msg_download);
            image.setColorFilter(color(Theme.key_dialogTextGray2), PorterDuff.Mode.SRC_IN);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon = image;
        }
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(15), dp(15));
        iconParams.rightMargin = dp(4);
        side.addView(icon, iconParams);
        // A wrap-content value is measured against the remaining width
        // of its column, keeping the icon adjacent to the text at both ends.
        side.addView(value, new LinearLayout.LayoutParams(-2, -1));
        return side;
    }

    private int color(int key) {
        return Theme.getColor(key, resources);
    }

    private TextView label(String value, int size, int key, boolean bold) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color(key));
        if (bold) view.setTypeface(AndroidUtilities.bold());
        return view;
    }

    private TextView button(String value, boolean primary) {
        return createActionButton(getContext(), resources, value, primary);
    }

    static ImageView createSheetIcon(Context context, Theme.ResourcesProvider resources, int drawable) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(drawable);
        icon.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteValueText, resources), PorterDuff.Mode.SRC_IN);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        int background = Theme.getColor(Theme.key_windowBackgroundGray, resources);
        icon.setBackground(Theme.createSimpleSelectorCircleDrawable(dp(60), background, background));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    static TextView createActionButton(Context context, Theme.ResourcesProvider resources, String value, boolean primary) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(16);
        view.setTypeface(AndroidUtilities.bold());
        view.setTextColor(Theme.getColor(primary ? Theme.key_featuredStickers_buttonText : Theme.key_windowBackgroundWhiteValueText, resources));
        int normal = Theme.getColor(primary ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundGray, resources);
        int pressed = Theme.getColor(primary ? Theme.key_featuredStickers_addButtonPressed : Theme.key_listSelector, resources);
        view.setGravity(Gravity.CENTER);
        view.setMaxLines(2);
        view.setPadding(dp(6), 0, dp(6), 0);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            view.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), normal, pressed, Color.BLACK));
        return view;
    }

    public void setActions(Runnable update, Runnable hide) {
        updateButton.setOnClickListener(v -> update.run());
    }

    public void showDownloading(String value, Runnable cancel) {
        readyTransition = false;
        pendingNewerUpdate = null;
        newerButton.setVisibility(View.GONE);
        updateButton.setAlpha(1f);
        updateButton.setVisibility(View.GONE);
        cancelButton.setAlpha(1f);
        download.setAlpha(1f);
        download.getLayoutParams().height = -2;
        actionSlot.getLayoutParams().height = dp(48);
        ((LinearLayout.LayoutParams) actionSlot.getLayoutParams()).topMargin = 0;
        actionSlot.requestLayout();
        cancelButton.setVisibility(View.VISIBLE);
        cancelButton.setEnabled(true);
        download.setVisibility(View.VISIBLE);
        ring.start();
        setCanDismissWithSwipe(true);
        setCanDismissWithTouchOutside(true);
        String nextTitle = ogText("update_downloading");
        if (!TextUtils.equals(title.getText(), nextTitle)) {
            title.animate().cancel();
            title.setText(nextTitle);
            title.setAlpha(1f);
        }
        cancelButton.setOnClickListener(v -> {
            ring.cancelDownload();
            cancel.run();
        });
        setDownloadMessage(value);
    }

    public void showReady(Runnable install) {
        updateButton.setOnClickListener(v -> install.run());
        if (readyTransition) return;
        cancelButton.setEnabled(false);
        newerButton.setVisibility(View.GONE);
        ((LinearLayout.LayoutParams) actionSlot.getLayoutParams()).topMargin = 0;
        actionSlot.requestLayout();
        updateButton.setText(text(R.string.OriGramUpdateInstall));
        final boolean wasDownloading = ring.isFinishingDownload();
        if (wasDownloading) {
            readyTransition = true;
            completionDownloadHeight = download.getHeight() > 0 ? download.getHeight() : dp(36);
            percent.setText("100%");
            showDownloadPercent = true;
            ring.updateIconColor();
            updateButton.setAlpha(0f);
            updateButton.setEnabled(false);
            updateButton.setVisibility(View.VISIBLE);
        }
        ring.finish(() -> {
            readyTransition = false;
            title.setText(ogText("update_ready"));
            title.setAlpha(1f);
            download.setVisibility(View.GONE);
            download.setAlpha(1f);
            download.getLayoutParams().height = -2;
            cancelButton.setVisibility(View.GONE);
            cancelButton.setAlpha(1f);
            updateButton.setAlpha(1f);
            updateButton.setEnabled(true);
            updateButton.setVisibility(View.VISIBLE);
            final Runnable newer = pendingNewerUpdate;
            pendingNewerUpdate = null;
            if (newer != null) newer.run();
        });
    }

    private void applyReadyTransition(float fraction) {
        if (!readyTransition) return;
        // The icon, labels, footer and actual sheet height share one timeline.
        if (fraction >= .5f) title.setText(ogText("update_ready"));
        title.setAlpha(Math.abs(1f - 2f * fraction));
        cancelButton.setAlpha(1f - fraction);
        updateButton.setAlpha(fraction);
        download.setAlpha(1f - fraction);
        int height = Math.round(completionDownloadHeight * (1f - fraction));
        if (download.getLayoutParams().height != height) {
            download.getLayoutParams().height = height;
            download.requestLayout();
        }
    }

    /** Initial content must be measured before the opening animation, not
     * animated from the as-yet unlaid-out container's top (zero). */
    private void animateVisibleHeightChange() {
        final View sheet = getContainerView();
        if (isShowing() && sheet != null && sheet.isLaidOut() && sheet.isShown()
                && currentSheetAnimationType == 0 && Math.abs(sheet.getTranslationY()) < .5f) {
            smoothContainerViewLayout();
        }
    }

    public void setNewerUpdate(String value, Runnable action) {
        if (readyTransition) {
            pendingNewerUpdate = () -> setNewerUpdate(value, action);
            return;
        }
        animateVisibleHeightChange();
        newerButton.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));
        LinearLayout.LayoutParams installParams = new LinearLayout.LayoutParams(-1, dp(48));
        installParams.topMargin = dp(8);
        actionSlot.setLayoutParams(installParams);
        newerButton.setText(value);
        newerButton.setVisibility(View.VISIBLE);
        newerButton.setOnClickListener(v -> action.run());
    }

    public void setDownloadMessage(String value) {
        boolean downloading = text(R.string.OriGramUpdateDownloading).equals(value);
        status.setText(value);
        status.setVisibility(downloading || TextUtils.isEmpty(value) ? View.INVISIBLE : View.VISIBLE);
        // Verification happens after transfer, but the APK is not ready yet.
        // Keep 100% in the ring until the verified-ready transition starts.
        showDownloadPercent = downloading || text(R.string.OriGramSystemIconChecking).equals(value);
        ring.updateIconColor();
        progressBottom.setVisibility(downloading ? View.VISIBLE : View.INVISIBLE);
        if (!downloading) {
            speed.setText("—");
            remaining.setText("—");
        }
    }

    public void setDownloadAmount(String value) {
        if (!TextUtils.equals(amount.getText(), value)) amount.setText(value);
    }

    public void setDownloadStats(String speedText, String remainingText) {
        speed.setText(speedText);
        remaining.setText(remainingText);
    }

    public void setDownloadProgress(int value) {
        int clamped = Math.max(0, Math.min(100, value));
        ring.setProgress(clamped / 100f);
        percent.setText(clamped + "%");
    }

    private final class UpdateProgressRing extends View {
        private static final long RING_FINISH_MS = 100;
        private static final long COLOR_SWAP_MS = 320;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private ValueAnimator progressAnimator;
        private ValueAnimator completionAnimator;
        private float progress;
        private float targetProgress;
        private float completion;
        private boolean active;
        private boolean completed;
        private Runnable readyAction;

        UpdateProgressRing(Context context) {
            super(context);
            paint.setStrokeWidth(dp(2.5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        boolean isFinishingDownload() {
            return active || completionAnimator != null;
        }

        void start() {
            if (active) return;
            final boolean reset = completed || completionAnimator != null;
            cancelCompletion();
            if (reset) {
                resetProgress();
            }
            active = true;
            completed = false;
            completion = 0f;
            updateIconColor();
            invalidate();
        }

        void cancelDownload() {
            cancelCompletion();
            resetProgress();
            active = completed = false;
            completion = 0f;
            showDownloadPercent = false;
            updateIconColor();
            invalidate();
        }

        void finish(Runnable action) {
            readyAction = action;
            if (completionAnimator != null) return;
            if (!active) {
                // Already downloaded when opening the sheet: show the final
                // colors immediately, without replaying the success animation.
                resetProgress();
                complete();
                return;
            }
            active = false;
            if (progressAnimator != null) progressAnimator.cancel();
            progressAnimator = null;
            final float from = progress;
            targetProgress = 1f;
            final long finishMs = from >= .999f ? 0 : RING_FINISH_MS;
            final long duration = finishMs + COLOR_SWAP_MS;
            completionAnimator = ValueAnimator.ofFloat(0f, duration);
            completionAnimator.setDuration(duration);
            completionAnimator.setInterpolator(new LinearInterpolator());
            completionAnimator.addUpdateListener(animation -> {
                final float elapsed = (float) animation.getAnimatedValue();
                final float ringFraction = finishMs == 0 ? 1f : Math.min(1f, elapsed / finishMs);
                final float ringEase = 1f - (1f - ringFraction) * (1f - ringFraction);
                progress = from + (1f - from) * ringEase;
                final float swapFraction = Math.max(0f, Math.min(1f, (elapsed - finishMs) / COLOR_SWAP_MS));
                completion = swapFraction * swapFraction * (3f - 2f * swapFraction);
                applyReadyTransition(completion);
                updateIconColor();
                invalidate();
            });
            completionAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (completionAnimator != animation) return;
                    completionAnimator = null;
                    complete();
                }
            });
            completionAnimator.start();
        }

        private void complete() {
            active = false;
            completed = true;
            progress = targetProgress = completion = 1f;
            updateIconColor();
            invalidate();
            final Runnable action = readyAction;
            readyAction = null;
            if (action != null) action.run();
        }

        private void cancelCompletion() {
            readyAction = null;
            if (completionAnimator != null) {
                final ValueAnimator animator = completionAnimator;
                completionAnimator = null;
                animator.cancel();
            }
        }

        void setProgress(float value) {
            if (completed || completionAnimator != null || Float.compare(targetProgress, value) == 0) return;
            targetProgress = value;
            if (progressAnimator != null) progressAnimator.cancel();
            if (!active) {
                progress = value;
                invalidate();
                return;
            }
            progressAnimator = ValueAnimator.ofFloat(progress, value);
            progressAnimator.setDuration(180);
            progressAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            progressAnimator.addUpdateListener(animation -> {
                progress = (float) animation.getAnimatedValue();
                invalidate();
            });
            progressAnimator.start();
        }

        private void resetProgress() {
            if (progressAnimator != null) progressAnimator.cancel();
            progressAnimator = null;
            progress = targetProgress = 0f;
        }

        private void updateIconColor() {
            final int accent = color(Theme.key_windowBackgroundWhiteValueText);
            final int background = color(Theme.key_windowBackgroundGray);
            final int foreground = ColorUtils.blendARGB(accent, background, completion);
            downloadIcon.setColorFilter(foreground, PorterDuff.Mode.SRC_IN);
            percent.setTextColor(foreground);
            // At 100% the number crossfades back into the download icon
            // during the existing accent/background color inversion.
            final float numberAlpha = showDownloadPercent ? 1f - completion : 0f;
            percent.setAlpha(numberAlpha);
            percent.setVisibility(numberAlpha > 0f ? View.VISIBLE : View.INVISIBLE);
            downloadIcon.setAlpha(1f - numberAlpha);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            final float radius = Math.min(getWidth(), getHeight()) / 2f - dp(2);
            if (radius <= 0f) return;
            final float cx = getWidth() / 2f, cy = getHeight() / 2f;
            final int accent = color(Theme.key_windowBackgroundWhiteValueText);
            final int background = color(Theme.key_windowBackgroundGray);
            // Grow the fill into the ring as their colors converge, so the
            // completed badge is one solid accent-colored circle.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ColorUtils.blendARGB(background, accent, completion));
            final float fillRadius = dp(30) + Math.max(0f, radius - dp(30)) * completion;
            canvas.drawCircle(cx, cy, Math.min(radius, fillRadius), paint);
            if (!active && !completed && completionAnimator == null) return;
            paint.setStyle(Paint.Style.STROKE);
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
            paint.setColor(accent);
            paint.setAlpha(Math.round(Color.alpha(accent) * 0.20f));
            canvas.drawCircle(cx, cy, radius, paint);
            if (progress > 0f) {
                paint.setColor(accent);
                canvas.drawArc(bounds, -90f, 360f * progress, false, paint);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (progressAnimator != null) progressAnimator.cancel();
            progressAnimator = null;
            progress = targetProgress;
            if (completionAnimator != null) {
                final ValueAnimator animator = completionAnimator;
                completionAnimator = null;
                animator.cancel();
                complete();
            }
        }
    }
}
