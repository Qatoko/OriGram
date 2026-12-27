package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig.MessageOption;
import org.telegram.ui.ActionBar.Theme;

/** Isolated sample editor using the same scroll/caret controller as a real chat. */
public final class OriGramComposerPreview extends FrameLayout {
    private final Theme.ResourcesProvider provider;
    private final PreviewField field;
    private final View reset;
    private final OriGramComposerScroll scroll;
    private int scrollOptions = -1;
    private boolean colorsInitialized;
    private int backgroundColor, textColor, cursorColor;

    public OriGramComposerPreview(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setClipChildren(true);
        field = new PreviewField(context, provider);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setSingleLine(false);
        field.setHorizontallyScrolling(false);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setTextSize(15);
        field.setBackground(null);
        field.setPadding(dp(13), dp(10), dp(10), dp(10));
        field.setShowSoftInputOnFocus(false);
        field.setCursorVisible(true);
        field.setCursorSize(dp(19));
        field.setCursorWidth(1.5f);
        field.setVerticalScrollBarEnabled(false);
        LayoutParams textParams = new LayoutParams(-1, -1, Gravity.TOP | Gravity.LEFT);
        textParams.rightMargin = dp(44);
        addView(field, textParams);
        reset = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path head = new Path();
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                paint.setColor(Theme.getColor(Theme.key_chat_messagePanelCursor, provider));
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStyle(Paint.Style.STROKE);
                float x = getWidth() / 2f, y = getHeight() / 2f, r = dp(7);
                canvas.drawArc(x-r, y-r, x+r, y+r, -45, 290, false, paint);
                head.reset();
                head.moveTo(x+r, y-r-dp(2));
                head.lineTo(x+r, y-dp(3));
                head.lineTo(x+dp(2), y-dp(3));
                canvas.drawPath(head, paint);
            }
        };
        reset.setContentDescription(OriGramSettingsStrings.ogText("composer_preview_reset"));
        reset.setOnClickListener(v -> resetSample());
        addView(reset, new LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.RIGHT));
        scroll = new OriGramComposerScroll(field, this, provider, () -> field.isShown(), () -> reset, true);
        resetSample();
        refreshOptions();
    }

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    private void resetSample() {
        scroll.cancel();
        field.setText(OriGramSettingsStrings.ogText("composer_preview_text"));
        field.setSelection(0);
        field.scrollTo(0, 0);
        field.invalidate();
    }

    public void refreshOptions() {
        int background = Theme.getColor(Theme.key_chat_messagePanelBackground, provider);
        int text = Theme.getColor(Theme.key_chat_messagePanelText, provider);
        int cursor = Theme.getColor(Theme.key_chat_messagePanelCursor, provider);
        if (!colorsInitialized || backgroundColor != background) {
            backgroundColor = background;
            setBackground(Theme.createRoundRectDrawable(dp(16), background));
        }
        if (!colorsInitialized || textColor != text) {
            textColor = text;
            field.setTextColor(text);
        }
        if (!colorsInitialized || cursorColor != cursor) {
            cursorColor = cursor;
            field.setCursorColor(cursor);
            reset.invalidate();
            invalidate();
        }
        colorsInitialized = true;
        int options = (MessageOption.COMPOSER_INERTIA.enabled() ? 1 : 0)
                | (MessageOption.COMPOSER_KEEP_CARET.enabled() ? 2 : 0)
                | (MessageOption.COMPOSER_CURSOR_ARROW.enabled() ? 4 : 0)
                | (MessageOption.COMPOSER_REMEMBER_POSITION.enabled() ? 8 : 0);
        if (scrollOptions != options) {
            scrollOptions = options;
            scroll.optionsChanged();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scroll.attach();
        refreshOptions();
    }

    @Override protected void onDetachedFromWindow() {
        scroll.detach();
        super.onDetachedFromWindow();
    }

    private final class PreviewField extends EditTextCaption {
        PreviewField(Context context, Theme.ResourcesProvider provider) { super(context, provider); }

        @Override public boolean bringPointIntoView(int offset) {
            return scroll != null && scroll.suppressReveal() ? false : super.bringPointIntoView(offset);
        }

        @Override public boolean requestRectangleOnScreen(Rect rect) {
            // The preview scrolls internally; never jump the outer settings list.
            return false;
        }

        @Override public boolean dispatchKeyEvent(KeyEvent event) {
            if (scroll != null && event.getAction() == KeyEvent.ACTION_DOWN) scroll.cancel();
            return super.dispatchKeyEvent(event);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            if (scroll != null) scroll.beforeTouch(event);
            boolean handled = false;
            try {
                handled = super.onTouchEvent(event);
                return handled;
            } finally {
                if (scroll != null) scroll.afterTouch(event, handled);
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) getParent().requestDisallowInterceptTouchEvent(false);
            }
        }
    }
}
