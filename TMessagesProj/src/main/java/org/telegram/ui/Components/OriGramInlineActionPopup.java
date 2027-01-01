package org.telegram.ui.Components;

import android.graphics.Rect;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramCurrencyRates;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.Locale;

/** Shared, touch-anchored inline result surface; new span kinds can provide their own results. */
public final class OriGramInlineActionPopup {
    private PopupWindow popup;
    private int generation;

    public void dismiss() {
        generation++;
        if (popup != null) {
            PopupWindow old = popup;
            popup = null;
            old.dismiss();
        }
    }

    public void show(View anchor, float touchX, float touchY, OriGramInlineActionSpan span,
                     Theme.ResourcesProvider resourcesProvider) {
        dismiss();
        if (!anchor.isAttachedToWindow()) return;
        int request = generation;
        LinearLayout layout = new LinearLayout(anchor.getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(10), AndroidUtilities.dp(14), AndroidUtilities.dp(10));
        layout.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16),
                Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, resourcesProvider)));
        TextView body = new TextView(anchor.getContext());
        body.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        body.setTextSize(15);
        body.setMaxLines(7);
        body.setEllipsize(TextUtils.TruncateAt.END);
        layout.addView(body, new LinearLayout.LayoutParams(-1, -2));
        TextView source = new TextView(anchor.getContext());
        source.setTextSize(11);
        source.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, resourcesProvider));
        source.setPadding(0, AndroidUtilities.dp(5), 0, 0);
        layout.addView(source, new LinearLayout.LayoutParams(-1, -2));
        source.setVisibility(View.GONE);
        body.setText(span.kind == OriGramInlineActionSpan.Kind.UNIT
                ? span.unit.formatResults() : span.kind == OriGramInlineActionSpan.Kind.MATH
                ? "= " + span.math.result : span.kind == OriGramInlineActionSpan.Kind.TIME_ZONE
                ? span.timeZone.formatLocal() : LocaleController.getString(R.string.OriGramInlineCurrencyLoading));
        if (span.kind == OriGramInlineActionSpan.Kind.TIME_ZONE) {
            source.setText(LocaleController.getString(R.string.OriGramInlineTimeZoneToday));
            source.setVisibility(View.VISIBLE);
        }
        Rect frame = new Rect();
        anchor.getWindowVisibleDisplayFrame(frame);
        int maximumWidth = Math.min(AndroidUtilities.dp(232), frame.width() - AndroidUtilities.dp(16));
        if (maximumWidth <= 0) return;
        layout.measure(View.MeasureSpec.makeMeasureSpec(maximumWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(frame.height(), View.MeasureSpec.AT_MOST));
        final int width = span.kind == OriGramInlineActionSpan.Kind.CURRENCY ? maximumWidth
                : Math.min(maximumWidth, Math.max(AndroidUtilities.dp(96), layout.getMeasuredWidth()));
        int[] point = new int[2];
        anchor.getLocationOnScreen(point);
        int x = point[0] + Math.round(touchX);
        int y = point[1] + Math.round(touchY);
        // An explanation is a passive overlay, not a new input window.
        // Leave the composer focused and keep the current IME visible.
        PopupWindow window = new PopupWindow(layout, width, -2, false);
        window.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        window.setBackgroundDrawable(Theme.createRoundRectDrawable(AndroidUtilities.dp(16),
                Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, resourcesProvider)));
        window.setAnimationStyle(R.style.PopupAnimation);
        layout.setClipToOutline(true);
        window.setElevation(AndroidUtilities.dp(8));
        window.setOutsideTouchable(true);
        window.setOnDismissListener(() -> {
            if (popup == window) {
                popup = null;
                generation++;
            }
        });
        popup = window;
        layout.setScaleX(.96f);
        layout.setScaleY(.96f);
        place(window, layout, anchor, frame, width, x, y, true);
        layout.animate().scaleX(1f).scaleY(1f).setDuration(150)
                .setInterpolator(CubicBezierInterpolator.DEFAULT).start();

        if (span.kind == OriGramInlineActionSpan.Kind.CURRENCY) {
            new Thread(() -> {
                OriGramCurrencyRates.Snapshot rates = OriGramCurrencyRates.get();
                String result = null;
                if (rates != null) {
                    LinkedHashSet<String> targets = new LinkedHashSet<>();
                    try { targets.add(Currency.getInstance(Locale.getDefault()).getCurrencyCode()); }
                    catch (Exception ignored) {}
                    targets.add("RUB"); targets.add("USD"); targets.add("EUR"); targets.add("GBP");
                    targets.remove(span.currency.code);
                    StringBuilder lines = new StringBuilder();
                    int count = 0;
                    for (String code : targets) {
                        BigDecimal converted = rates.convert(span.currency.amount, span.currency.code, code);
                        if (converted == null) continue;
                        if (count++ > 0) lines.append('\n');
                        NumberFormat number = NumberFormat.getNumberInstance();
                        number.setMinimumFractionDigits(0);
                        number.setMaximumFractionDigits(converted.signum() != 0 && converted.abs().compareTo(new BigDecimal("0.01")) < 0 ? 6 : 2);
                        lines.append("≈ ").append(number.format(converted)).append(" ").append(code);
                        if (count == 3) break;
                    }
                    if (count > 0) result = lines.toString();
                }
                final String text = result;
                AndroidUtilities.runOnUIThread(() -> {
                    if (generation != request || popup != window || !window.isShowing()) return;
                    body.setText(text == null ? LocaleController.getString(R.string.OriGramInlineCurrencyUnavailable) : text);
                    if (text != null) {
                        source.setText(LocaleController.formatString(R.string.OriGramInlineCurrencySource, rates.date));
                        source.setVisibility(View.VISIBLE);
                    }
                    place(window, layout, anchor, frame, width, x, y, false);
                });
            }, "OriGramCurrencyRates").start();
        }
    }

    private static void place(PopupWindow window, View layout, View anchor, Rect frame, int width, int x, int y, boolean first) {
        layout.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(frame.height(), View.MeasureSpec.AT_MOST));
        int height = layout.getMeasuredHeight(), gap = AndroidUtilities.dp(8);
        int left = Math.max(frame.left + gap, Math.min(x - width / 2, frame.right - gap - width));
        int top = y - gap - height;
        if (top < frame.top + gap) top = Math.min(y + gap, frame.bottom - gap - height);
        top = Math.max(frame.top + gap, top);
        // Translate screen coordinates to the host window coordinates.
        int[] screen = new int[2], inWindow = new int[2];
        anchor.getLocationOnScreen(screen);
        anchor.getLocationInWindow(inWindow);
        left -= screen[0] - inWindow[0];
        top -= screen[1] - inWindow[1];
        if (first) {
            window.setHeight(height);
            window.showAtLocation(anchor, Gravity.TOP | Gravity.LEFT, left, top);
        } else {
            window.update(left, top, width, height);
        }
    }
}
