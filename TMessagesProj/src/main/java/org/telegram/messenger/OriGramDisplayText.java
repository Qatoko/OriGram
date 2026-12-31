package org.telegram.messenger;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;

/** Suppress excess ink only. UTF-16 offsets, selection and clipboard text stay intact. */
public final class OriGramDisplayText {
    private OriGramDisplayText() {}

    public static CharSequence filter(CharSequence text) {
        if (text == null || !SharedConfig.MessageOption.ZALGO.enabled()) return text;
        java.util.ArrayList<int[]> ranges = OriGramTextTools.hiddenRuns(text);
        if (ranges.isEmpty()) return text;
        SpannableString display = new SpannableString(text);
        for (int[] range : ranges) {
            int start = range[0], end = range[1];
            if (display.getSpans(start - 1, end, ReplacementSpan.class).length == 0) {
                display.setSpan(new HiddenMarks(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return display;
    }

    private static final class HiddenMarks extends ReplacementSpan {
        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) { return 0; }
        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {}
    }
}
