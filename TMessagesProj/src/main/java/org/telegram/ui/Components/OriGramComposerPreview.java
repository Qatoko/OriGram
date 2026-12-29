package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.animation.ValueAnimator;
import androidx.core.graphics.ColorUtils;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SharedConfig.MessageOption;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.messenger.R;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.utils.glass.source.GlassSourceColor;

/** Isolated sample editor using the same scroll/caret controller as a real chat. */
public final class OriGramComposerPreview extends FrameLayout {
    private final Theme.ResourcesProvider provider;
    private final PreviewField field;
    private final View reset;
    private final OriGramComposerScroll scroll;
    private int scrollOptions = -1;
    private int composerTextSize = -1;
    private boolean colorsInitialized;
    private int backgroundColor, textColor, cursorColor;
    public static final int DRAFT_PREVIEW_HEIGHT_DP = OriGramDraftCapsule.HEIGHT_DP + OriGramDraftCapsule.GAP_DP;
    private final Paint draftSurface = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint draftText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics draftMetrics = new Paint.FontMetrics();
    private final Drawable[] draftIcons = new Drawable[2];
    private final float[] draftCenters = new float[2], draftHeights = new float[2];
    private final boolean[] draftJoined = {true, true};
    // Reuse the real joined contour path; this sample deliberately does not run a blur engine.
    private final BlurredBackgroundDrawable joinedDraftShape =
            new BlurredBackgroundDrawable(new GlassSourceColor());
    private boolean draftStyleInitialized, floatingDrafts;
    private float draftStyleProgress;
    private ValueAnimator draftStyleAnimator;

    public OriGramComposerPreview(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        setClipChildren(true);
        joinedDraftShape.setRadius(dp(16));
        draftText.setTypeface(AndroidUtilities.bold());
        draftText.setTextSize(dp(10));
        int[] icons = {R.drawable.msg_gallery, R.drawable.msg_filehq};
        for (int i = 0; i < icons.length; i++) {
            Drawable icon = context.getDrawable(icons[i]);
            if (icon != null) {
                draftIcons[i] = icon.mutate();
                draftIcons[i].setBounds(0, 0, dp(14), dp(14));
            }
        }
        field = new PreviewField(context, provider);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setSingleLine(false);
        field.setHorizontallyScrolling(false);
        field.setGravity(Gravity.TOP | Gravity.START);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, SharedConfig.oriGramComposerTextSize());
        field.setBackground(null);
        field.setPadding(dp(13), dp(10), dp(10), dp(10));
        field.setShowSoftInputOnFocus(false);
        field.setCursorVisible(true);
        field.setCursorSize(dp(19));
        field.setCursorWidth(1.5f);
        field.setVerticalScrollBarEnabled(false);
        LayoutParams textParams = new LayoutParams(-1, -1, Gravity.TOP | Gravity.LEFT);
        textParams.rightMargin = dp(44);
        textParams.topMargin = dp(DRAFT_PREVIEW_HEIGHT_DP);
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
        int size = SharedConfig.oriGramComposerTextSize();
        if (composerTextSize != size) {
            composerTextSize = size;
            scroll.cancel();
            field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        }
        int background = Theme.getColor(Theme.key_chat_messagePanelBackground, provider);
        int text = Theme.getColor(Theme.key_chat_messagePanelText, provider);
        int cursor = Theme.getColor(Theme.key_chat_messagePanelCursor, provider);
        if (!colorsInitialized || backgroundColor != background) {
            backgroundColor = background;
            invalidate();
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
        refreshDraftStyle();
        invalidate();
        int options = (MessageOption.COMPOSER_INERTIA.enabled() ? 1 : 0)
                | (MessageOption.COMPOSER_KEEP_CARET.enabled() ? 2 : 0)
                | (MessageOption.COMPOSER_CURSOR_ARROW.enabled() ? 4 : 0)
                | (MessageOption.COMPOSER_REMEMBER_POSITION.enabled() ? 8 : 0);
        if (scrollOptions != options) {
            scrollOptions = options;
            scroll.optionsChanged();
        }
    }

    private void refreshDraftStyle() {
        boolean next = MessageOption.COMPOSER_FLOATING_DRAFTS.enabled();
        if (draftStyleInitialized && next == floatingDrafts) return;
        floatingDrafts = next;
        if (draftStyleAnimator != null) {
            draftStyleAnimator.cancel();
            draftStyleAnimator = null;
        }
        float target = floatingDrafts ? 1f : 0f;
        if (!draftStyleInitialized || !OriGramPressMotion.canAnimate(this)) {
            draftStyleProgress = target;
        } else {
            draftStyleAnimator = OriGramPreviewTransition.contentAnimator(draftStyleProgress, target);
            draftStyleAnimator.addUpdateListener(a -> {
                draftStyleProgress = (Float) a.getAnimatedValue();
                invalidate();
            });
            draftStyleAnimator.start();
        }
        draftStyleInitialized = true;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        final float top = dp(DRAFT_PREVIEW_HEIGHT_DP);
        final float width = getWidth();
        final float height = dp(OriGramDraftCapsule.HEIGHT_DP);
        if (width > 0 && getHeight() > top) {
            draftSurface.setColor(backgroundColor);
            draftSurface.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(0, top, width, getHeight(), dp(16), dp(16), draftSurface);
            int count = width >= dp(296) ? 2 : 1;
            float spacing = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_SPACING_DP);
            for (int i = 0; i < count; i++) {
                draftCenters[i] = width / 2f + (i - (count - 1) / 2f) * spacing;
                draftHeights[i] = height;
            }
            if (draftStyleProgress < 1f) {
                joinedDraftShape.setTopBumps(draftCenters, draftHeights, draftJoined, count);
                joinedDraftShape.setBounds(0, Math.round(top - height), getWidth(), getHeight());
                int save = canvas.save();
                canvas.clipRect(0, 0, width, top);
                draftSurface.setAlpha(Math.round(android.graphics.Color.alpha(backgroundColor) * (1f - draftStyleProgress)));
                canvas.drawPath(joinedDraftShape.getPath(), draftSurface);
                canvas.restoreToCount(save);
            }
            int ink = ColorUtils.blendARGB(Theme.getColor(Theme.key_glass_defaultIcon, provider),
                    textColor, draftStyleProgress);
            for (int i = 0; i < count; i++) {
                float centerY = top - height / 2f - OriGramDraftCapsule.gap(height) * draftStyleProgress;
                OriGramDraftCapsule.drawSurface(canvas, draftSurface, draftCenters[i], centerY, height,
                        width, backgroundColor, draftStyleProgress);
                if (draftIcons[i] != null) draftIcons[i].setTint(ink);
                draftText.setColor(ink);
                OriGramDraftCapsule.drawContent(canvas, draftText, draftMetrics, draftIcons[i],
                        i == 0 ? "3" : "1", draftCenters[i], centerY, height);
            }
        }
        super.dispatchDraw(canvas);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scroll.attach();
        refreshOptions();
    }

    @Override protected void onDetachedFromWindow() {
        if (draftStyleAnimator != null) {
            draftStyleAnimator.cancel();
            draftStyleAnimator = null;
        }
        draftStyleProgress = floatingDrafts ? 1f : 0f;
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
