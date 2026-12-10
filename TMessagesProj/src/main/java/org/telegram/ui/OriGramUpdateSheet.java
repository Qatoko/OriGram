package org.telegram.ui;

import android.animation.ValueAnimator;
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
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.LayoutHelper;

public final class OriGramUpdateSheet extends BottomSheet {
    private final Theme.ResourcesProvider resources;
    private final LinearLayout content;
    private final LinearLayout actions;
    private final LinearLayout download;
    private final TextView title, updateButton, newerButton, status, percent, cancelButton;
    private final TextView amount, speed, remaining;
    private final LinearLayout progressTop, progressBottom;
    private final UpdateProgressRing ring;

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
        setApplyTopPadding(false);
        setApplyBottomPadding(true);
        ScrollView scroll = new OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), 0);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        ImageView icon = createSheetIcon(context, resources, R.drawable.msg_download);
        FrameLayout iconContainer = new FrameLayout(context);
        iconContainer.addView(icon, new FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER));
        ring = new UpdateProgressRing(context);
        iconContainer.addView(ring, new FrameLayout.LayoutParams(-1, -1));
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
        newerButton = button("", false);
        newerButton.setVisibility(View.GONE);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        actions.addView(row, LayoutHelper.createLinear(-1, -2));
        updateButton = button(text(R.string.OriGramUpdateInstall), true);
        row.addView(newerButton, new LinearLayout.LayoutParams(-1, dp(56)));
        row.addView(updateButton, new LinearLayout.LayoutParams(-1, dp(48)));

        download = new LinearLayout(context);
        download.setOrientation(LinearLayout.VERTICAL);
        download.setVisibility(View.GONE);
        content.addView(download, LayoutHelper.createLinear(-1, -2));
        status = label("", 14, Theme.key_dialogTextGray2, false);
        status.setGravity(Gravity.CENTER);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);

        amount = metric("—", false, false);
        percent = metric("0%", true, true);
        progressTop = metricRow(amount, percent);
        FrameLayout progressHeader = new FrameLayout(context);
        progressHeader.addView(progressTop, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        progressHeader.addView(status, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        download.addView(progressHeader, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 10, 0, 0));

        speed = metric("—", false, false);
        remaining = metric("—", true, false);
        progressBottom = metricRow(speed, remaining);
        download.addView(progressBottom, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 8, 0, 0));
        download.setPadding(0, 0, 0, dp(10));
        cancelButton = button(text(R.string.Cancel), false);
        cancelButton.setVisibility(View.GONE);
        row.addView(cancelButton, new LinearLayout.LayoutParams(-1, dp(48)));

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

    private LinearLayout metricRow(TextView left, TextView right) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(right, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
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
        newerButton.setVisibility(View.GONE);
        updateButton.setVisibility(View.GONE);
        cancelButton.setVisibility(View.VISIBLE);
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
            ring.stop(false);
            cancel.run();
        });
        setDownloadMessage(value);
    }

    public void showReady(Runnable install) {
        ring.stop(true);
        title.animate().cancel();
        title.setAlpha(1f);
        title.setText(ogText("update_ready"));
        download.setVisibility(View.GONE);
        cancelButton.setVisibility(View.GONE);
        updateButton.setVisibility(View.VISIBLE);
        newerButton.setVisibility(View.GONE);
        updateButton.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(48)));
        updateButton.setOnClickListener(v -> install.run());
        updateButton.setText(text(R.string.OriGramUpdateInstall));
    }

    public void setNewerUpdate(String value, Runnable action) {
        smoothContainerViewLayout();
        newerButton.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));
        LinearLayout.LayoutParams installParams = new LinearLayout.LayoutParams(-1, dp(48));
        installParams.topMargin = dp(8);
        updateButton.setLayoutParams(installParams);
        newerButton.setText(value);
        newerButton.setVisibility(View.VISIBLE);
        newerButton.setOnClickListener(v -> action.run());
    }

    public void setDownloadMessage(String value) {
        boolean downloading = text(R.string.OriGramUpdateDownloading).equals(value);
        status.setText(value);
        status.setVisibility(downloading || TextUtils.isEmpty(value) ? View.INVISIBLE : View.VISIBLE);
        progressTop.setVisibility(downloading ? View.VISIBLE : View.INVISIBLE);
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
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private ValueAnimator progressAnimator;
        private float progress;
        private float targetProgress;
        private boolean active;
        private boolean finishPending;

        UpdateProgressRing(Context context) {
            super(context);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            setAlpha(0f);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void start() {
            if (active) return;
            active = true;
            finishPending = false;
            animate().cancel();
            animate().alpha(1f).setStartDelay(0).setDuration(150).start();
        }

        void stop(boolean completed) {
            if (!active) return;
            active = false;
            finishPending = true;
            if (completed) {
                setProgress(1f);
            } else {
                setProgress(0f);
            }
            animate().cancel();
            animate().alpha(0f).setStartDelay(180).setDuration(160).withEndAction(() -> {
                if (!active && finishPending) {
                    finishPending = false;
                    resetProgress();
                }
            }).start();
        }

        void setProgress(float value) {
            if (Float.compare(targetProgress, value) == 0) return;
            targetProgress = value;
            if (progressAnimator != null) progressAnimator.cancel();
            if (!active && !finishPending) {
                progress = value;
                invalidate();
                return;
            }
            progressAnimator = ValueAnimator.ofFloat(progress, value);
            progressAnimator.setDuration(180);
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
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float radius = Math.min(getWidth(), getHeight()) / 2f - dp(2);
            if (radius <= 0f) return;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
            int accent = color(Theme.key_windowBackgroundWhiteValueText);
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
            animate().cancel();
            if (progressAnimator != null) progressAnimator.cancel();
            progressAnimator = null;
            progress = targetProgress;
            finishPending = false;
            setAlpha(active ? 1f : 0f);
        }
    }
}
