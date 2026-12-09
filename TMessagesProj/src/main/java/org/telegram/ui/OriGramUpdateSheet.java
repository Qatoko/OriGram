package org.telegram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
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
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LineProgressView;

public final class OriGramUpdateSheet extends BottomSheet {
    private final Theme.ResourcesProvider resources;
    private final boolean iconChange;
    private final String iconName;
    private final LinearLayout content;
    private final LinearLayout actions;
    private final LinearLayout download;
    private final TextView title, updateButton, allButton, status, percent, cancelButton;
    private final TextView amount, speed, remaining;
    private final LinearLayout progressTop, progressBottom;
    private final LineProgressView line;

    private static int dp(float value) {
        return AndroidUtilities.dp(value);
    }

    private static String text(int id) {
        return OriGramSystemIconInstaller.text(id);
    }

    public OriGramUpdateSheet(Context context, Theme.ResourcesProvider resources, String version,
                              String commit, String changes, boolean fallback) {
        this(context, resources, version, commit, changes, fallback, null, 0);
    }

    public OriGramUpdateSheet(Context context, Theme.ResourcesProvider resources, String version,
                              String commit, String changes, boolean fallback,
                              LauncherIconController.LauncherIcon selectedIcon, long apkSize) {
        super(context, false, resources);
        this.resources = resources;
        iconChange = selectedIcon != null;
        iconName = iconChange ? text(selectedIcon.title) : "";
        setOriGramDragHandle(true);
        setApplyTopPadding(false);
        setApplyBottomPadding(true);
        ScrollView scroll = new AnimatedHeightScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(16));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        ImageView icon = createSheetIcon(context, resources, R.drawable.msg_download);
        if (iconChange) {
            org.telegram.ui.Cells.AppIconsSelectorCell.AdaptiveIconImageView preview =
                new org.telegram.ui.Cells.AppIconsSelectorCell.AdaptiveIconImageView(context);
            preview.setImageResource(selectedIcon.background);
            preview.setForeground(selectedIcon.foreground);
            preview.setPadding(dp(10));
            content.addView(preview, LayoutHelper.createLinear(88, 88, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 12));
        } else content.addView(icon, LayoutHelper.createLinear(60, 60, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 12));
        title = label(iconChange ? iconName : text(R.string.OriGramUpdateTitle), 21, Theme.key_dialogTextBlack, true);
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
        if (!iconChange || !BuildVars.ORIGRAM_VERSION.equals(version)) {
            content.addView(versions, LayoutHelper.createLinear(-1, -2, Gravity.CENTER_HORIZONTAL, 0, 6, 0, 16));
        }
        if (iconChange) {
            TextView explanation = label(ogText("icon_confirm"),
                14, Theme.key_dialogTextGray2, false);
            explanation.setGravity(Gravity.CENTER);
            content.addView(explanation, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 8, 0, 10));
            TextView size = label(ogText("apk_size", AndroidUtilities.formatFileSize(apkSize)),
                14, Theme.key_dialogTextBlack, true);
            size.setGravity(Gravity.CENTER);
            content.addView(size, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 0, 0, 16));
        }

        if (changes != null && !changes.isEmpty()) {
            TextView changesTitle = label(text(R.string.OriGramUpdateChanges), 16, Theme.key_dialogTextBlack, true);
            changesTitle.setGravity(Gravity.CENTER);
            content.addView(changesTitle, LayoutHelper.createLinear(-1, -2));
            TextView changesText = label(changes, 14, Theme.key_dialogTextGray2, false);
            changesText.setGravity(Gravity.CENTER);
            content.addView(changesText, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 5, 0, 16));
        }
        if (fallback) {
            TextView fallbackText = label(text(R.string.OriGramUpdateFallback), 14, Theme.key_dialogTextGray2, false);
            fallbackText.setGravity(Gravity.CENTER);
            content.addView(fallbackText, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 0, 0, 16));
        }

        actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.VERTICAL);
        content.addView(actions, LayoutHelper.createLinear(-1, -2));
        allButton = button(text(R.string.OriGramUpdateAllVersions), false);
        allButton.setOnClickListener(v -> android.widget.Toast.makeText(context,
                text(R.string.OriGramUpdateVersionsSoon), android.widget.Toast.LENGTH_SHORT).show());
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(row, LayoutHelper.createLinear(-1, 48));
        updateButton = button(text(R.string.OriGramUpdateInstall), true);
        row.addView(allButton, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, dp(48), 1f);
        right.leftMargin = iconChange ? 0 : dp(10);
        if (iconChange) allButton.setVisibility(View.GONE);
        row.addView(updateButton, right);

        download = new LinearLayout(context);
        download.setOrientation(LinearLayout.VERTICAL);
        download.setVisibility(View.GONE);
        content.addView(download, LayoutHelper.createLinear(-1, -2));
        status = label("", 14, Theme.key_dialogTextGray2, false);
        status.setGravity(Gravity.CENTER);
        download.addView(status, LayoutHelper.createLinear(-1, -2));

        amount = metric("—", false, false);
        percent = metric("0%", true, true);
        progressTop = metricRow(amount, percent);
        download.addView(progressTop, LayoutHelper.createLinear(-1, -2, Gravity.TOP, 0, 10, 0, 0));

        line = new LineProgressView(context);
        line.setProgressColor(color(Theme.key_windowBackgroundWhiteValueText));
        line.setBackColor(color(Theme.key_windowBackgroundGray));
        line.setProgress(0, false);
        download.addView(line, LayoutHelper.createLinear(-1, 4, Gravity.TOP, 0, 6, 0, 6));

        speed = metric("—", false, false);
        remaining = metric("—", true, false);
        progressBottom = metricRow(speed, remaining);
        download.addView(progressBottom, LayoutHelper.createLinear(-1, -2));
        cancelButton = button(text(R.string.Cancel), false);
        download.addView(cancelButton, LayoutHelper.createLinear(-1, 48, Gravity.TOP, 0, 10, 0, 0));
        setCustomView(scroll);
    }

    // Animate the measured viewport, not a translation of the whole sheet:
    // the bottom remains anchored and the background follows its actual height.
    private final class AnimatedHeightScrollView extends ScrollView {
        private ValueAnimator heightAnimator;
        private int targetHeight = -1;
        private int displayedHeight = -1;
        private int lastWidthSpec, lastHeightSpec;

        AnimatedHeightScrollView(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            int naturalHeight = getMeasuredHeight();
            boolean sameConstraints = lastWidthSpec == widthMeasureSpec && lastHeightSpec == heightMeasureSpec;
            lastWidthSpec = widthMeasureSpec;
            lastHeightSpec = heightMeasureSpec;

            if (targetHeight < 0 || !sameConstraints || !isLaidOut()
                    || !OriGramUpdateSheet.this.isShowing() || OriGramUpdateSheet.this.isDismissed()
                    || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
                if (heightAnimator != null) heightAnimator.cancel();
                targetHeight = displayedHeight = naturalHeight;
                return;
            }

            if (targetHeight != naturalHeight) {
                if (heightAnimator != null) heightAnimator.cancel();
                targetHeight = naturalHeight;
                heightAnimator = ValueAnimator.ofInt(displayedHeight, targetHeight);
                heightAnimator.setDuration(240);
                heightAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                heightAnimator.addUpdateListener(animation -> {
                    int next = (Integer) animation.getAnimatedValue();
                    if (displayedHeight != next) {
                        displayedHeight = next;
                        requestLayout();
                    }
                });
                heightAnimator.start();
            }
            int height = displayedHeight;
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
                height = Math.min(height, MeasureSpec.getSize(heightMeasureSpec));
            }
            setMeasuredDimension(getMeasuredWidth(), height);
        }

        @Override
        protected void onDetachedFromWindow() {
            if (heightAnimator != null) heightAnimator.cancel();
            targetHeight = displayedHeight = -1;
            super.onDetachedFromWindow();
        }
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
        actions.setVisibility(View.GONE);
        download.setVisibility(View.VISIBLE);
        setCanDismissWithSwipe(true);
        setCanDismissWithTouchOutside(true);
        String nextTitle = ogText(iconChange ? "icon_downloading" : "update_downloading");
        if (!TextUtils.equals(title.getText(), nextTitle)) {
            title.animate().cancel();
            title.setText(nextTitle);
            title.setAlpha(1f);
        }
        cancelButton.setOnClickListener(v -> cancel.run());
        setDownloadMessage(value);
    }

    public void showReady(Runnable install) {
        title.animate().cancel();
        title.setAlpha(1f);
        title.setText(ogText(iconChange ? "install_ready" : "update_ready"));
        download.setVisibility(View.GONE);
        actions.setVisibility(View.VISIBLE);
        allButton.setVisibility(View.GONE);
        updateButton.setOnClickListener(v -> install.run());
        updateButton.setText(text(R.string.OriGramUpdateInstall));
    }

    public void setNewerUpdate(String value, Runnable action) {
        allButton.setText(value);
        allButton.setVisibility(View.VISIBLE);
        allButton.setOnClickListener(v -> action.run());
    }

    public void setDownloadMessage(String value) {
        boolean downloading = text(R.string.OriGramUpdateDownloading).equals(value);
        status.setText(value);
        status.setVisibility(downloading || TextUtils.isEmpty(value) ? View.GONE : View.VISIBLE);
        progressTop.setVisibility(downloading ? View.VISIBLE : View.GONE);
        progressBottom.setVisibility(downloading ? View.VISIBLE : View.GONE);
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
        line.setProgress(value / 100f, true);
        percent.setText(value + "%");
    }
}
