package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;

/** An inline, text-tinted icon that participates in centered text measurement. */
public final class OriGramInlineLabelIcon {
    private OriGramInlineLabelIcon() {}

    public static void apply(TextView view, int resource) {
        CharSequence title = view.getText();
        if (title == null || title.length() == 0) return;
        Drawable icon = view.getContext().getDrawable(resource);
        if (icon == null) return;
        icon = icon.mutate();
        SpannableString label = new SpannableString("\uFFFC\u00A0" + title);
        final Drawable drawable = icon;
        final int size = AndroidUtilities.dp(18), gap = AndroidUtilities.dp(3);
        label.setSpan(new ReplacementSpan() {
            @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
                return size + gap;
            }
            @Override public void draw(Canvas canvas, CharSequence text, int start, int end,
                                       float x, int top, int y, int bottom, Paint paint) {
                Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
                float center = y + (metrics.ascent + metrics.descent) / 2f;
                int save = canvas.save();
                canvas.translate(x, center - size / 2f);
                drawable.setBounds(0, 0, size, size);
                drawable.setTint(paint.getColor());
                drawable.setAlpha(paint.getAlpha());
                drawable.draw(canvas);
                canvas.restoreToCount(save);
            }
        }, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(label);
        view.setContentDescription(title);
    }
}
