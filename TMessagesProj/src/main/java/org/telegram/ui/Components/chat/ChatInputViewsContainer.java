package org.telegram.ui.Components.chat;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.inset.InAppKeyboardInsetView;
import org.telegram.ui.Components.inset.WindowInsetsProvider;

public class ChatInputViewsContainer extends FrameLayout implements Theme.Colorable {
    public static final int INPUT_BUBBLE_RADIUS = 22;
    public static final int INPUT_KEYBOARD_RADIUS = 29;

    public static final int INPUT_BUBBLE_BOTTOM = 9;

    private WindowInsetsProvider windowInsetsProvider;

    private final View fadeView;
    private final FrameLayout inputIslandBubbleContainer;
    private final FrameLayout inAppKeyboardBubbleContainer;

    public ChatInputViewsContainer(@NonNull Context context) {
        super(context);

        inputIslandBubbleContainer = new FrameLayout(context);
        addView(inputIslandBubbleContainer,
            LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        inAppKeyboardBubbleContainer = new FrameLayout(context) {
            @Override
            public void addView(View child, int width, int height) {
                super.addView(child, width, height);
                checkViewsPositions();
            }
        };
        addView(inAppKeyboardBubbleContainer,
            LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        fadeView = new View(context) {
            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                if (backgroundWithFadeDrawable != null) {
                    backgroundWithFadeDrawable.draw(canvas);
                }
                super.dispatchDraw(canvas);
            }
        };
    }

    public View getFadeView() {
        return fadeView;
    }

    public void setWindowInsetsProvider(WindowInsetsProvider windowInsetsProvider) {
        this.windowInsetsProvider = windowInsetsProvider;
    }



    public boolean drawInputBackground = true;

    /** [DICTATION] draws the listening / enhancing glow right above the input island's glass. */
    public interface IslandDrawer {
        void draw(Canvas canvas, Rect island);
    }

    public IslandDrawer dictationDrawer; // [DICTATION]
    public IslandDrawer voiceRimDrawer; // [VOICE-RIM-WAVES] Night: the recording's light pulses along the island's rim
    public IslandDrawer aiGlowDrawer; // [AI-ALWAYS] subtle Night glint around the island while the AI rewrite runs
    public BlurredBackgroundDrawable blurredBackgroundDrawable;
    private BlurredBackgroundDrawable underKeyboardBackgroundDrawable;
    public void setInputIslandBubbleDrawable(BlurredBackgroundDrawable drawable) {
        blurredBackgroundDrawable = drawable;
        blurredBackgroundDrawable.setPadding(dp(7));
        blurredBackgroundDrawable.setRadius(dp(INPUT_BUBBLE_RADIUS));
    }

    public void setUnderKeyboardBackgroundDrawable(BlurredBackgroundDrawable drawable) {
        underKeyboardBackgroundDrawable = drawable;
        underKeyboardBackgroundDrawable.enableInAppKeyboardOptimization();
        underKeyboardBackgroundDrawable.setRadius(dp(INPUT_KEYBOARD_RADIUS), dp(INPUT_KEYBOARD_RADIUS), 0, 0);
        underKeyboardBackgroundDrawable.setThickness(dp(32));
        underKeyboardBackgroundDrawable.setIntensity(0.4f);
    }

    /** also called on every theme update (Theme.Colorable) */
    @Override
    public void updateColors() {
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.updateColors();
        }
        if (underKeyboardBackgroundDrawable != null) {
            underKeyboardBackgroundDrawable.updateColors();
        }
        invalidate();
    }


    @NonNull
    public FrameLayout getInputIslandBubbleContainer() {
        return inputIslandBubbleContainer;
    }

    @NonNull
    public FrameLayout getInAppKeyboardBubbleContainer() {
        return inAppKeyboardBubbleContainer;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        checkViewsPositions();
        checkInAppKeyboardChild();
    }



    private void checkInAppKeyboardViewHeight() {
        LayoutParams lp = (LayoutParams) inAppKeyboardBubbleContainer.getLayoutParams();

        final int oldHeight = lp.height;
        final int newHeight = windowInsetsProvider.getInAppKeyboardRecommendedViewHeight();

        if (oldHeight != newHeight) {
            lp.height = newHeight;
            requestLayout();
        }
    }

    private final Path underKeyboardPath = new Path();

    private int currentBlurredHeight;
    private void checkBlurredHeight(boolean force) {
        checkViewsPositions();

        final int blurredHeight = inputBubbleHeightRound + dp(INPUT_BUBBLE_BOTTOM) + Math.round(maxBottomInset);
        if (currentBlurredHeight != blurredHeight || force) {
            currentBlurredHeight = blurredHeight;

            final int r = dp(INPUT_KEYBOARD_RADIUS);
            tmpRectF.set(0, getMeasuredHeight() - imeBottomInset, getMeasuredWidth(), getMeasuredHeight());
            underKeyboardPath.rewind();
            underKeyboardPath.addRoundRect(tmpRectF, new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
            underKeyboardPath.close();
            invalidate();
        }
    }

    private float maxBottomInset;
    private float imeBottomInset;
    private boolean needDrawInAppKeyboard;

    public void checkInsets() {
        maxBottomInset = windowInsetsProvider.getAnimatedMaxBottomInset();
        imeBottomInset = windowInsetsProvider.getAnimatedImeBottomInset();

        needDrawInAppKeyboard = windowInsetsProvider.inAppViewIsVisible();

        if ((inAppKeyboardBubbleContainer.getVisibility() == VISIBLE) != needDrawInAppKeyboard) {
            inAppKeyboardBubbleContainer.setVisibility(needDrawInAppKeyboard ? VISIBLE : GONE);
        }

        checkInAppKeyboardViewHeight();
        checkBlurredHeight(false);
        checkInAppKeyboardChild();

        if (underKeyboardBackgroundDrawable != null) {
            int leftBottomRadius = 0;
            int rightBottomRadius = 0;
            if (Build.VERSION.SDK_INT >= 31) {
                final WindowInsets insets = getRootWindowInsets();
                if (insets != null) {
                    final RoundedCorner bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT);
                    final RoundedCorner bottomRight = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT);
                    leftBottomRadius = bottomLeft == null ? 0 : bottomLeft.getRadius();
                    rightBottomRadius = bottomRight == null ? 0 : bottomRight.getRadius();
                }
            }
            underKeyboardBackgroundDrawable.setRadius(dp(INPUT_KEYBOARD_RADIUS), dp(INPUT_KEYBOARD_RADIUS), rightBottomRadius, leftBottomRadius, true);
        }
    }

    private void checkViewsPositions() {
        inputIslandBubbleContainer.setTranslationY(-maxBottomInset - dp(INPUT_BUBBLE_BOTTOM));
        inAppKeyboardBubbleContainer.setTranslationY(inAppKeyboardBubbleContainer.getMeasuredHeight() - imeBottomInset);
    }


    private void checkInAppKeyboardChild() {
        final int navbarHeight = windowInsetsProvider.getCurrentNavigationBarInset();
        final float keyboardHeight = windowInsetsProvider.getAnimatedImeBottomInset();

        for (int a = 0, N = inAppKeyboardBubbleContainer.getChildCount(); a < N; a++) {
            final View child = inAppKeyboardBubbleContainer.getChildAt(a);
            if (child instanceof InAppKeyboardInsetView) {
                InAppKeyboardInsetView insetView = (InAppKeyboardInsetView) child;
                insetView.applyNavigationBarHeight(navbarHeight);
                insetView.applyInAppKeyboardAnimatedHeight(keyboardHeight);
            }
        }
    }



    /* */

    private float inputBubbleOffsetLeft;
    private float inputBubbleOffsetRight;

    private float inputBubbleHeight;
    private int inputBubbleHeightRound;
    public void setInputBubbleHeight(float height) {
        inputBubbleHeight = height;
        inputBubbleHeightRound = Math.round(inputBubbleHeight);
        checkBlurredHeight(false);
    }

    public void setInputBubbleOffsets(float left, float right) {
        inputBubbleOffsetLeft = left;
        inputBubbleOffsetRight = right;
        invalidate();
    }

    public float getInputBubbleHeight() {
        return inputBubbleHeight;
    }

    public float getInputBubbleTop() {
        return getInputBubbleBottom() - getInputBubbleHeight();
    }

    public float getInputBubbleBottom() {
        return getMeasuredHeight() - maxBottomInset - dp(INPUT_BUBBLE_BOTTOM);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        checkBlurredHeight(true);
        checkDrawableBounds();
        checkViewsPositions();
        checkInAppKeyboardChild();
    }

    /* Render */

    // The minimized attachment is a deformation of the input's own glass,
    // not a second translucent view stacked above it.
    private float oriGramMediaBumpProgress;
    private Runnable oriGramMediaBumpHeightChanged;
    private final float[] oriGramComposerBumpX = new float[3];
    private final float[] oriGramComposerBumpHeights = new float[3];
    private float oriGramLeftBumpX, oriGramRightBumpX;
    private float oriGramLeftBumpProgress, oriGramRightBumpProgress;

    /** Side slots are independent of the gallery's central draft and gesture state. */
    public void setOriGramSideBumps(float leftX, float leftProgress, float rightX, float rightProgress) {
        final int oldHeight = getOriGramComposerBumpHeight();
        leftProgress = Math.max(0f, Math.min(1f, leftProgress));
        rightProgress = Math.max(0f, Math.min(1f, rightProgress));
        if (oriGramLeftBumpX == leftX && oriGramRightBumpX == rightX
                && oriGramLeftBumpProgress == leftProgress && oriGramRightBumpProgress == rightProgress) return;
        oriGramLeftBumpX = leftX;
        oriGramRightBumpX = rightX;
        oriGramLeftBumpProgress = leftProgress;
        oriGramRightBumpProgress = rightProgress;
        notifyOriGramComposerBumpHeight(oldHeight);
    }

    public int getOriGramComposerBumpHeight() {
        if (!drawInputBackground) return 0;
        return Math.max(getOriGramMediaBumpHeight(),
                Math.round(dp(28) * Math.max(oriGramLeftBumpProgress, oriGramRightBumpProgress)));
    }

    private void notifyOriGramComposerBumpHeight(int oldHeight) {
        if (oldHeight != getOriGramComposerBumpHeight() && oriGramMediaBumpHeightChanged != null) {
            oriGramMediaBumpHeightChanged.run();
        }
        postInvalidateOnAnimation();
    }

    public void setOriGramMediaBumpHeightChanged(Runnable listener) {
        oriGramMediaBumpHeightChanged = listener;
    }

    public int getOriGramMediaBumpHeight() {
        return drawInputBackground ? Math.round(dp(32) * oriGramMediaBumpProgress) : 0;
    }

    private void updateOriGramMediaBumpProgress(float progress) {
        final int oldHeight = getOriGramComposerBumpHeight();
        oriGramMediaBumpProgress = Math.max(0f, Math.min(1.75f, progress));
        notifyOriGramComposerBumpHeight(oldHeight);
    }
    private boolean oriGramMediaBumpShown;
    private ValueAnimator oriGramMediaBumpAnimator;
    private TextView oriGramMediaBumpSlideForeground;
    private final RectF oriGramMediaBumpSlideBounds = new RectF();
    private final Paint oriGramMediaBumpTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Render the chip's visual content on the same canvas as the input island,
     * independently of the dialog view's visibility and hardware display list. */
    public void setOriGramMediaBumpSlideForeground(TextView foreground) {
        if (oriGramMediaBumpSlideForeground == foreground) return;
        oriGramMediaBumpSlideForeground = foreground;
        invalidate();
    }

    private void drawOriGramMediaBumpSlideForeground(Canvas canvas, float progress) {
        final TextView chip = oriGramMediaBumpSlideForeground;
        if (chip == null || progress <= .001f
                || !getOriGramMediaBumpAnchor(oriGramMediaBumpSlideBounds)) return;
        final int width = chip.getWidth() > 0 ? chip.getWidth() : dp(58);
        final int height = chip.getHeight() > 0 ? chip.getHeight() : dp(28);
        final float left = oriGramMediaBumpSlideBounds.centerX() - width / 2f;
        final float top = oriGramMediaBumpSlideBounds.top - getOriGramMediaBumpHeight() / 2f - height / 2f;
        final int save = canvas.save();
        canvas.translate(left, top);
        final int alpha = Math.round(255f * progress);
        // Shrink the content with its glass instead of cutting it off at
        // the middle of the collapse.
        final float scale = .65f + .35f * progress;
        canvas.scale(scale, scale, width / 2f, height / 2f);
        if (alpha < 255) canvas.saveLayerAlpha(0, 0, width, height, alpha);
        final Drawable icon = chip.getCompoundDrawables()[1];
        if (icon != null) {
            final Rect bounds = icon.getBounds();
            final int iconSave = canvas.save();
            canvas.translate((width - bounds.width()) / 2f - bounds.left, chip.getPaddingTop() - bounds.top);
            icon.draw(canvas);
            canvas.restoreToCount(iconSave);
        }
        oriGramMediaBumpTextPaint.set(chip.getPaint());
        oriGramMediaBumpTextPaint.setColor(chip.getCurrentTextColor());
        oriGramMediaBumpTextPaint.setTextAlign(Paint.Align.CENTER);
        final float baseline = chip.getBaseline() >= 0 ? chip.getBaseline()
                : height - chip.getPaddingBottom() - oriGramMediaBumpTextPaint.descent();
        canvas.drawText(chip.getText().toString(), width / 2f, baseline, oriGramMediaBumpTextPaint);
        canvas.restoreToCount(save);
    }

    public void setOriGramMediaBump(boolean shown) {
        if (oriGramMediaBumpShown == shown) return;
        oriGramMediaBumpShown = shown;
        animateOriGramMediaBump(shown ? 1f : 0f);
    }

    /** Follow the finger directly without changing whether the attachment is pending. */
    public void setOriGramMediaBumpDragProgress(float progress) {
        if (!oriGramMediaBumpShown) return;
        if (oriGramMediaBumpAnimator != null) {
            oriGramMediaBumpAnimator.cancel();
            oriGramMediaBumpAnimator = null;
        }
        updateOriGramMediaBumpProgress(progress);
    }

    public void restoreOriGramMediaBumpAfterDrag() {
        if (oriGramMediaBumpShown) animateOriGramMediaBump(1f);
    }

    private void animateOriGramMediaBump(float target) {
        if (oriGramMediaBumpAnimator != null) {
            oriGramMediaBumpAnimator.cancel();
        }
        oriGramMediaBumpAnimator = ValueAnimator.ofFloat(oriGramMediaBumpProgress, target);
        oriGramMediaBumpAnimator.setDuration(180);
        oriGramMediaBumpAnimator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        oriGramMediaBumpAnimator.addUpdateListener(animation -> {
            updateOriGramMediaBumpProgress((Float) animation.getAnimatedValue());
        });
        oriGramMediaBumpAnimator.start();
    }

    public float getOriGramMediaBumpProgress() {
        return drawInputBackground ? Math.min(1f, oriGramMediaBumpProgress) : 0f;
    }

    /** The center and unmodified top of the real input island, in this view's coordinates. */
    public boolean getOriGramMediaBumpAnchor(RectF out) {
        if (!drawInputBackground || blurredBackgroundDrawable == null || inputBubbleHeightRound <= 0
                || getMeasuredWidth() <= 0 || !isShown()) return false;
        final float left = Math.round(inputBubbleOffsetLeft) + dp(7);
        final float right = getMeasuredWidth() - Math.round(inputBubbleOffsetRight) - dp(7);
        final float top = getMeasuredHeight() - currentBlurredHeight + (int) bubbleInputTranlationY;
        out.set(left, top, right, top + inputBubbleHeightRound);
        return right > left;
    }

    private final Rect tmpRect = new Rect();
    private final RectF tmpRectF = new RectF();

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        underKeyboardBackgroundDrawable.setBounds(
            0,
            getMeasuredHeight() - (int) imeBottomInset,
            getMeasuredWidth(),
            Math.max(getMeasuredHeight(), getMeasuredHeight() - (int) imeBottomInset + dp(INPUT_KEYBOARD_RADIUS * 2))
        );

        final int blurTop = getMeasuredHeight() - currentBlurredHeight;

        tmpRect.set(
            Math.round(inputBubbleOffsetLeft),
            0,
            getMeasuredWidth() - Math.round(inputBubbleOffsetRight),
            inputBubbleHeightRound
        );
        tmpRect.inset(0, -dp(7));
        tmpRect.offset(0, blurTop + (int) bubbleInputTranlationY);

        final float bump = getOriGramMediaBumpProgress();
        if (drawInputBackground && (oriGramLeftBumpProgress > .001f || oriGramRightBumpProgress > .001f)) {
            int count = 0;
            final float center = tmpRect.exactCenterX();
            final float leftLimit = tmpRect.left + dp(7 + INPUT_BUBBLE_RADIUS + 25);
            final float rightLimit = tmpRect.right - dp(7 + INPUT_BUBBLE_RADIUS + 25);
            if (oriGramLeftBumpProgress > .001f) {
                oriGramComposerBumpX[count] = Math.min(center, Math.max(leftLimit, oriGramLeftBumpX));
                oriGramComposerBumpHeights[count++] = Math.round(dp(28) * oriGramLeftBumpProgress);
            }
            if (bump > .001f) {
                oriGramComposerBumpX[count] = center;
                oriGramComposerBumpHeights[count++] = getOriGramMediaBumpHeight();
            }
            if (oriGramRightBumpProgress > .001f) {
                oriGramComposerBumpX[count] = Math.max(center, Math.min(rightLimit, oriGramRightBumpX));
                oriGramComposerBumpHeights[count++] = Math.round(dp(28) * oriGramRightBumpProgress);
            }
            tmpRect.top -= getOriGramComposerBumpHeight();
            blurredBackgroundDrawable.setTopBumps(oriGramComposerBumpX, oriGramComposerBumpHeights, count);
        } else if (bump > .001f) {
            final int height = getOriGramMediaBumpHeight();
            final float center = tmpRect.exactCenterX();
            tmpRect.top -= height;
            // A rounded, broad shoulder from the same native glass path;
            // its body stays exactly at the original input position.
            blurredBackgroundDrawable.setArrow(BlurredBackgroundDrawable.ARROW_TOP,
                    center, height, height, dp(14) * bump);
        } else {
            blurredBackgroundDrawable.clearArrow();
        }
        blurredBackgroundDrawable.setBounds(tmpRect);
        if (drawInputBackground)
            blurredBackgroundDrawable.draw(canvas);
        if (dictationDrawer != null && drawInputBackground) { // [DICTATION] glow above the island's glass, under its content
            dictationDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }
        if (voiceRimDrawer != null && drawInputBackground) { // [VOICE-RIM-WAVES] the same slot: above the glass, under the content
            voiceRimDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }
        if (aiGlowDrawer != null && drawInputBackground) { // [AI-ALWAYS]
            aiGlowDrawer.draw(canvas, blurredBackgroundDrawable.getPaddedBounds());
        }

        if (needDrawInAppKeyboard) {
            underKeyboardBackgroundDrawable.draw(canvas);
        }

        super.dispatchDraw(canvas);
        drawOriGramMediaBumpSlideForeground(canvas, bump);
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        final boolean needClip = child == inAppKeyboardBubbleContainer;
        if (needClip) {
            canvas.save();
            canvas.clipPath(underKeyboardBackgroundDrawable.getPath());
        }

        final boolean result = super.drawChild(canvas, child, drawingTime);
        if (needClip) {
            canvas.restore();
        }

        return result;
    }





    private BlurredBackgroundWithFadeDrawable backgroundWithFadeDrawable;

    public void setBackgroundWithFadeDrawable(BlurredBackgroundWithFadeDrawable backgroundWithFadeDrawable) {
        this.backgroundWithFadeDrawable = backgroundWithFadeDrawable;
    }

    private float blurredBottomHeight;
    public void setBlurredBottomHeight(float height) {
        if (blurredBottomHeight != height) {
            blurredBottomHeight = height;
            checkDrawableBounds();
        }
    }

    private float bubbleInputTranlationY;
    public void setInputBubbleTranslationY(float translationY) {
        this.bubbleInputTranlationY = translationY;
        invalidate();
    }

    private int inputBubbleBaseAlpha = 255;
    private float inputBubbleExtraAlpha = 1f;

    /** Extra multiplier for the input island (New Voice preview splits it into separate islands). */
    public void setInputBubbleExtraAlpha(float extraAlpha) {
        if (inputBubbleExtraAlpha != extraAlpha) {
            inputBubbleExtraAlpha = extraAlpha;
            if (blurredBackgroundDrawable != null) {
                blurredBackgroundDrawable.setAlpha((int) (inputBubbleBaseAlpha * inputBubbleExtraAlpha));
            }
            invalidate();
        }
    }

    public void setInputBubbleAlpha(int alpha) {
        inputBubbleBaseAlpha = alpha;
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.setAlpha((int) (alpha * inputBubbleExtraAlpha));
        }

    }

    private void checkDrawableBounds() {
        if (backgroundWithFadeDrawable == null) {
            return;
        }

        final int oldBound = backgroundWithFadeDrawable.getBounds().top;
        final int newBound = getMeasuredHeight() - Math.round(blurredBottomHeight);

        if (oldBound != newBound) {
            backgroundWithFadeDrawable.setBounds(0, newBound, getMeasuredWidth(), getMeasuredHeight());
            fadeView.invalidate(0, Math.max(0, Math.min(oldBound, newBound)), getMeasuredWidth(), getMeasuredHeight());
            invalidate(0, Math.max(0, Math.min(oldBound, newBound)), getMeasuredWidth(), getMeasuredHeight());
        }
    }


    private boolean captured;

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getAction();

        if (action == MotionEvent.ACTION_DOWN) {
            final int x = (int) event.getX();
            final int y = (int) event.getY();

            captured = blurredBackgroundDrawable != null && blurredBackgroundDrawable.getAlpha() == 255 && blurredBackgroundDrawable.getBounds().contains(x, y)
                || underKeyboardBackgroundDrawable != null && underKeyboardBackgroundDrawable.getBounds().contains(x, y);

        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            captured = false;
        }

        return captured;
    }
}
