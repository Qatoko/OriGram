package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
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
        if (title instanceof Spanned) {
            Spanned spanned = (Spanned) title;
            IconSpan[] icons = spanned.getSpans(0, title.length(), IconSpan.class);
            if (icons.length > 0 && spanned.getSpanStart(icons[0]) == 0) {
                title = title.subSequence(spanned.getSpanEnd(icons[0]), title.length());
            }
        }
        Drawable icon = view.getContext().getDrawable(resource);
        if (icon == null) return;
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder("\uFFFC");
        label.append(title);
        label.setSpan(new IconSpan(icon.mutate()), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(label);
        view.setContentDescription(title);
    }

    private static final class IconSpan extends ReplacementSpan {
        private final Drawable drawable;
        private final int size = AndroidUtilities.dp(18), gap = AndroidUtilities.dp(5);
        IconSpan(Drawable drawable) { this.drawable = drawable; }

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
    }
}
