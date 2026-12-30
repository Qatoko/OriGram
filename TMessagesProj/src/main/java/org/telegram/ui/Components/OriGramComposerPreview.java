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
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.messenger.LocaleController;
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
    private final OriGramComposerHistory history;
    private final ImageView undo, redo, demoEdit;
    private boolean historyEnabled;
    private ItemOptions sampleMenu;
    private AlertDialog mediaSample;
    private int sampleActionIcon;
    private final Runnable updateHistory = this::refreshHistoryButtons;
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
        reset.setFocusable(true);
        reset.setOnClickListener(v -> resetSample());
        addView(reset, new LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.RIGHT));
        scroll = new OriGramComposerScroll(field, this, provider, () -> field.isShown(), () -> reset, true);
        history = new OriGramComposerHistory(field, () -> MessageOption.COMPOSER_UNDO.enabled(), (text, start, end) -> {
            scroll.cancel();
            field.setText(text);
            field.setSelection(start, end);
            field.invalidate();
        });
        undo = historyButton(R.drawable.iv_undo, LocaleController.getString(R.string.Undo), 88, () -> history.step(false));
        redo = historyButton(R.drawable.iv_redo, LocaleController.getString(R.string.Redo), 44, () -> history.step(true));
        demoEdit = historyButton(R.drawable.outline_profile_edit_24,
                OriGramSettingsStrings.ogText("composer_preview_demo_edit"), 132, this::openSampleActions);
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { queueHistoryUpdate(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        resetSample();
        refreshOptions();
    }

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    private ImageView historyButton(int icon, CharSequence label, int right, Runnable action) {
        ImageView button = new OriGramPressMotion.Image(getContext());
        button.setImageResource(icon);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setContentDescription(label);
        button.setFocusable(true);
        button.setOnClickListener(v -> {
            if (!isAttachedToWindow() || !isShown() || !button.isEnabled()) return;
            action.run();
            refreshHistoryButtons();
        });
        // A single bottom row leaves the cursor-return arrow above reset unobstructed.
        LayoutParams params = new LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.RIGHT);
        params.rightMargin = dp(right);
        addView(button, params);
        return button;
    }

    private void dismissSampleMenu() {
        ItemOptions menu = sampleMenu;
        sampleMenu = null;
        if (menu != null) menu.dismiss();
    }

    private void openSampleActions() {
        boolean calculator = MessageOption.COMPOSER_CALCULATOR.enabled();
        boolean media = MessageOption.COMPOSER_QUICK_MEDIA.enabled();
        if (!calculator && !media) {
            if (MessageOption.COMPOSER_UNDO.enabled()) editSample();
            return;
        }
        if (!(getRootView() instanceof android.view.ViewGroup)) return;
        dismissSampleMenu();
        final ItemOptions menu = ItemOptions.makeOptions((android.view.ViewGroup) getRootView(), provider, demoEdit);
        if (MessageOption.COMPOSER_UNDO.enabled()) {
            menu.add(R.drawable.outline_profile_edit_24, OriGramSettingsStrings.ogText("composer_preview_demo_edit"), () -> {
                if (isAttachedToWindow() && isShown() && MessageOption.COMPOSER_UNDO.enabled()) editSample();
            });
        }
        final Editable text = field.getText();
        if (calculator && text != null) {
            int a = field.getSelectionStart(), b = field.getSelectionEnd();
            final int start = a < 0 || b < 0 || a == b ? 0 : Math.min(a, b);
            final int end = a < 0 || b < 0 || a == b ? text.length() : Math.max(a, b);
            if (text.length() <= 16384 && end - start <= 256 && OriGramComposerTextRange.isPlain(text, start, end)) {
                final String draft = text.toString();
                final String result = OriGramComposerCalculator.evaluate(draft.substring(start, end));
                if (result != null) menu.add(R.drawable.iv_math,
                        OriGramSettingsStrings.ogText("composer_preview_calc_result") + " " + result,
                        () -> applySampleCalculation(draft, start, end, result));
            }
        }
        if (calculator) {
            menu.add(R.drawable.iv_math, "12 × (3 + 2)", () -> insertCalculation("12 × (3 + 2)"));
            menu.add(R.drawable.iv_math, "2.5 km → m", () -> insertCalculation("2.5 km → m"));
        }
        OriGramComposerQuickMediaMenu.add(menu, media, () -> showMediaSample(false),
                media, () -> showMediaSample(true));
        menu.forceTop(true);
        sampleMenu = menu;
        menu.setOnDismiss(() -> { if (sampleMenu == menu) sampleMenu = null; });
        menu.show();
    }

    private void dismissMediaSample() {
        AlertDialog old = mediaSample;
        mediaSample = null;
        if (old != null) old.dismiss();
    }

    /** Demonstration only: never opens a gallery, EmojiView, or a sending flow. */
    private void showMediaSample(boolean stickers) {
        if (!isAttachedToWindow() || !isShown() || !MessageOption.COMPOSER_QUICK_MEDIA.enabled()) return;
        dismissSampleMenu();
        dismissMediaSample();
        Context context = getContext();
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(8));
        if (stickers) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER);
            for (String emoji : new String[]{"😺", "🐈", "🐾"}) {
                TextView sample = new TextView(context);
                sample.setText(emoji);
                sample.setTextSize(32);
                sample.setGravity(Gravity.CENTER);
                row.addView(sample, new LinearLayout.LayoutParams(0, dp(72), 1f));
            }
            content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        } else {
            ImageView photo = new ImageView(context);
            photo.setImageBitmap(OriGramPreviewAvatars.bitmap(context, OriGramPreviewAvatars.ORIGINAL));
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setContentDescription(OriGramSettingsStrings.ogText("composer_recent_photo"));
            content.addView(photo, new LinearLayout.LayoutParams(-1, dp(136)));
        }
        TextView hint = new TextView(context);
        hint.setTextSize(14);
        hint.setTextColor(Theme.getColor(Theme.key_dialogTextGray2, provider));
        hint.setGravity(Gravity.CENTER);
        hint.setText(OriGramSettingsStrings.ogText(stickers ? "composer_preview_sticker_hint" : "composer_preview_photo_hint"));
        content.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        final AlertDialog dialog = new AlertDialog.Builder(context, provider)
                .setTitle(OriGramSettingsStrings.ogText(stickers ? "composer_recent_stickers" : "composer_recent_photo"))
                .setView(content).setPositiveButton(LocaleController.getString(R.string.OK), null).create();
        mediaSample = dialog;
        dialog.setOnDismissListener(d -> { if (mediaSample == dialog) mediaSample = null; });
        dialog.show();
    }

    private boolean canSampleCalculate() {
        return isAttachedToWindow() && isShown() && MessageOption.COMPOSER_CALCULATOR.enabled();
    }

    private void insertCalculation(String expression) {
        if (!canSampleCalculate()) return;
        Editable text = field.getText();
        if (text == null || text.length() + expression.length() + 1 > 4096) return;
        scroll.cancel();
        history.boundary();
        if (text.length() > 0) text.append('\n');
        int start = text.length();
        text.append(expression);
        field.requestFocus();
        field.setSelection(start, text.length());
        history.boundary();
        field.bringPointIntoView(text.length());
        refreshHistoryButtons();
    }

    private void applySampleCalculation(String draft, int start, int end, String result) {
        if (!canSampleCalculate()) return;
        Editable text = field.getText();
        if (text == null || !draft.equals(text.toString()) || !OriGramComposerTextRange.isPlain(text, start, end)) return;
        scroll.cancel();
        history.boundary();
        text.replace(start, end, result);
        field.setSelection(start + result.length());
        history.boundary();
        refreshHistoryButtons();
    }

    private void editSample() {
        Editable text = field.getText();
        if (text == null) return;
        scroll.cancel();
        history.boundary();
        int a = Math.max(0, Math.min(text.length(), field.getSelectionStart()));
        int b = Math.max(0, Math.min(text.length(), field.getSelectionEnd()));
        int start = Math.min(a, b), end = Math.max(a, b);
        String addition = OriGramSettingsStrings.ogText("composer_preview_demo_insert");
        if (text.length() - (end - start) + addition.length() > 4096) return;
        text.replace(start, end, addition);
        field.setSelection(start + addition.length());
        history.boundary();
    }

    private void queueHistoryUpdate() {
        if (!isAttachedToWindow()) return;
        removeCallbacks(updateHistory);
        post(updateHistory);
    }

    private void refreshHistoryButtons() {
        boolean enabled = MessageOption.COMPOSER_UNDO.enabled();
        boolean canUndo = enabled && history.canStep(false), canRedo = enabled && history.canStep(true);
        LayoutParams fieldParams = (LayoutParams) field.getLayoutParams();
        boolean calculator = MessageOption.COMPOSER_CALCULATOR.enabled();
        boolean media = MessageOption.COMPOSER_QUICK_MEDIA.enabled();
        int bottomMargin = enabled || calculator || media ? dp(44) : 0;
        if (fieldParams.bottomMargin != bottomMargin) {
            scroll.cancel();
            fieldParams.bottomMargin = bottomMargin;
            field.setLayoutParams(fieldParams);
        }
        undo.setVisibility(enabled ? VISIBLE : GONE);
        redo.setVisibility(enabled ? VISIBLE : GONE);
        demoEdit.setVisibility(enabled || calculator || media ? VISIBLE : GONE);
        int icon = media ? R.drawable.msg_input_attach2 : calculator ? R.drawable.iv_math : R.drawable.outline_profile_edit_24;
        if (sampleActionIcon != icon) {
            sampleActionIcon = icon;
            demoEdit.setImageResource(icon);
            demoEdit.setContentDescription(OriGramSettingsStrings.ogText(media || calculator
                    ? "composer_preview_actions" : "composer_preview_demo_edit"));
        }
        LayoutParams demoParams = (LayoutParams) demoEdit.getLayoutParams();
        int right = dp(enabled ? 132 : 44);
        if (demoParams.rightMargin != right) {
            demoParams.rightMargin = right;
            demoEdit.setLayoutParams(demoParams);
        }
        undo.setColorFilter(cursorColor);
        redo.setColorFilter(cursorColor);
        demoEdit.setColorFilter(cursorColor);
        undo.setEnabled(canUndo);
        undo.setAlpha(canUndo ? 1f : .35f);
        redo.setEnabled(canRedo);
        redo.setAlpha(canRedo ? 1f : .35f);
    }

    private void resetSample() {
        dismissMediaSample();
        dismissSampleMenu();
        scroll.cancel();
        field.setText(OriGramSettingsStrings.ogText("composer_preview_text"));
        field.setSelection(0);
        field.scrollTo(0, 0);
        field.invalidate();
        history.reset();
        refreshHistoryButtons();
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
        boolean nextHistory = MessageOption.COMPOSER_UNDO.enabled();
        if (nextHistory != historyEnabled) {
            historyEnabled = nextHistory;
            history.reset();
        }
        if (!MessageOption.COMPOSER_CALCULATOR.enabled() && !MessageOption.COMPOSER_QUICK_MEDIA.enabled()) dismissSampleMenu();
        if (!MessageOption.COMPOSER_QUICK_MEDIA.enabled()) dismissMediaSample();
        refreshHistoryButtons();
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
        history.attach();
        refreshOptions();
    }

    @Override protected void onDetachedFromWindow() {
        if (draftStyleAnimator != null) {
            draftStyleAnimator.cancel();
            draftStyleAnimator = null;
        }
        draftStyleProgress = floatingDrafts ? 1f : 0f;
        dismissMediaSample();
        dismissSampleMenu();
        removeCallbacks(updateHistory);
        history.detach();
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

        @Override protected boolean updateComposerHistoryMenu(Menu menu) {
            return history != null && MessageOption.COMPOSER_UNDO.enabled() && history.updateMenu(menu);
        }

        @Override public boolean performMenuAction(int id) {
            if (history != null && MessageOption.COMPOSER_UNDO.enabled()
                    && (id == android.R.id.undo || id == android.R.id.redo)) {
                history.step(id == android.R.id.redo);
                refreshHistoryButtons();
                return true;
            }
            return super.performMenuAction(id);
        }

        @Override protected void onSelectionChanged(int start, int end) {
            super.onSelectionChanged(start, end);
            if (history != null) history.selectionChanged(start, end);
        }

        @Override public boolean onTextContextMenuItem(int id) {
            if (history != null && (id == android.R.id.cut || id == android.R.id.paste || id == android.R.id.pasteAsPlainText)) history.boundary();
            return super.onTextContextMenuItem(id);
        }

        @Override public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (scroll != null) scroll.cancel();
                if (history != null && MessageOption.COMPOSER_UNDO.enabled() && event.isCtrlPressed() && !event.isAltPressed()
                        && (event.getKeyCode() == KeyEvent.KEYCODE_Z || event.getKeyCode() == KeyEvent.KEYCODE_Y)) {
                    history.step(event.isShiftPressed() || event.getKeyCode() == KeyEvent.KEYCODE_Y);
                    refreshHistoryButtons();
                    return true;
                }
            }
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
