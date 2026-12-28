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

import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramDraftCapsule;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.inset.InAppKeyboardInsetView;
import org.telegram.ui.Components.inset.WindowInsetsProvider;

public class ChatInputViewsContainer extends FrameLayout implements Theme.Colorable {
    public static final int ORIGRAM_DRAFT_LIMIT = 32;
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
        blurredBackgroundDrawable.setSnowOwner(this);
        blurredBackgroundDrawable.setSnowfallOcclusion(true);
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
    private float[] oriGramComposerBumpX = new float[3];
    private float[] oriGramComposerBumpHeights = new float[3];
    private boolean[] oriGramComposerBumpJoined = new boolean[3];
    private float oriGramLeftBumpX, oriGramRightBumpX;
    private float oriGramLeftBumpProgress, oriGramRightBumpProgress;

    public interface OriGramAttachmentDraftListener {
        // A preview never commits a replacement or deletes the selected draft.
        void onDraft(long id, boolean discard, boolean preview);
    }

    private final java.util.ArrayList<org.telegram.ui.Components.ChatAttachAlert.OriGramAttachmentDraftInfo> oriGramDrafts = new java.util.ArrayList<>();
    private final java.util.ArrayList<org.telegram.ui.Components.ChatAttachAlert.OriGramAttachmentDraftInfo> oriGramDrawnDrafts = new java.util.ArrayList<>();
    private final java.util.ArrayList<DraftBumpView> oriGramDraftViews = new java.util.ArrayList<>();
    private final RectF oriGramDraftAnchor = new RectF();
    private final RectF oriGramDraftSlotRange = new RectF();
    private OriGramAttachmentDraftListener oriGramDraftListener;
    private Theme.ResourcesProvider oriGramDraftResources;
    private float oriGramDraftProgress;
    private ValueAnimator oriGramDraftAnimator;
    private final java.util.HashMap<Long, Float> oriGramPreviousDraftCenters = new java.util.HashMap<>();
    private final java.util.HashMap<Long, Float> oriGramPreviousDraftProgress = new java.util.HashMap<>();
    private float oriGramDraftRowProgress = 1f;
    private boolean oriGramDraftRowPending;
    private ValueAnimator oriGramDraftRowAnimator;
    // All bound slots are kept by index; only viewport-visible ones draw or hit.
    private int oriGramVisibleDraftSlots;
    private float oriGramDraftScroll, oriGramDraftScrollPeriod;
    private boolean oriGramDraftRevealEnd, oriGramDraftTouchCandidate, oriGramDraftScrolling;
    private boolean oriGramDraftSnapPending;
    private boolean oriGramDraftConsumeTouch;
    private DraftBumpView oriGramDraftTouchTarget;
    private float oriGramDraftTouchX, oriGramDraftTouchY, oriGramDraftScrollStart;
    private android.view.VelocityTracker oriGramDraftVelocity;
    private android.widget.OverScroller oriGramDraftScroller;
    private boolean oriGramDraftReplacement;
    private android.widget.LinearLayout oriGramDraftReplacementHint;
    private TextView oriGramDraftReplacementLabel, oriGramDraftReplacementClose;
    private int oriGramDraftReplacementDesiredWidth;
    private final int[] oriGramDraftTouchLocation = new int[2];
    private boolean oriGramFloatingDrafts = SharedConfig.MessageOption.COMPOSER_FLOATING_DRAFTS.enabled();
    private final Paint oriGramDraftCapsulePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint oriGramDraftContentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics oriGramDraftContentMetrics = new Paint.FontMetrics();

    public void setOriGramDraftReplacement(boolean pending) {
        if (oriGramDraftReplacement == pending) return;
        final int oldHeight = getOriGramComposerBumpHeight();
        oriGramDraftReplacement = pending;
        if (pending && oriGramDraftReplacementHint == null) {
            oriGramDraftReplacementHint = new android.widget.LinearLayout(getContext());
            oriGramDraftReplacementHint.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            oriGramDraftReplacementHint.setGravity(Gravity.CENTER_VERTICAL);
            oriGramDraftReplacementLabel = new TextView(getContext());
            oriGramDraftReplacementLabel.setTextSize(13);
            oriGramDraftReplacementLabel.setGravity(Gravity.CENTER);
            oriGramDraftReplacementLabel.setSingleLine(true);
            oriGramDraftReplacementLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
            oriGramDraftReplacementLabel.setPadding(dp(12), 0, 0, 0);
            oriGramDraftReplacementHint.addView(oriGramDraftReplacementLabel,
                    new android.widget.LinearLayout.LayoutParams(0, -1, 1f));
            oriGramDraftReplacementClose = new TextView(getContext()) {
                private final Paint closePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

                @Override
                protected void onDraw(Canvas canvas) {
                    final float cx = getWidth() / 2f;
                    final float cy = getHeight() / 2f;
                    final float radius = dp(3.5f);
                    closePaint.setColor(getCurrentTextColor());
                    closePaint.setStrokeWidth(dp(1.5f));
                    closePaint.setStrokeCap(Paint.Cap.ROUND);
                    canvas.drawLine(cx - radius, cy - radius, cx + radius, cy + radius, closePaint);
                    canvas.drawLine(cx + radius, cy - radius, cx - radius, cy + radius, closePaint);
                }
            };
            oriGramDraftReplacementClose.setContentDescription(org.telegram.messenger.LocaleController.getString(
                    org.telegram.messenger.R.string.Cancel));
            oriGramDraftReplacementClose.setOnClickListener(v -> {
                if (oriGramDraftListener != null) oriGramDraftListener.onDraft(0, true, false);
            });
            oriGramDraftReplacementHint.addView(oriGramDraftReplacementClose,
                    new android.widget.LinearLayout.LayoutParams(dp(36), -1));
            addView(oriGramDraftReplacementHint, new FrameLayout.LayoutParams(
                    LayoutHelper.WRAP_CONTENT, dp(32), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        }
        if (oriGramDraftReplacementHint != null) {
            if (pending) {
                oriGramDraftReplacementLabel.setText(org.telegram.messenger.LocaleController.getString(
                        org.telegram.messenger.R.string.OriGramDraftTapToReplace));
                oriGramDraftReplacementDesiredWidth = (int) Math.ceil(oriGramDraftReplacementLabel.getPaint()
                        .measureText(oriGramDraftReplacementLabel.getText().toString())) + dp(48);
                final int color = Theme.getColor(Theme.key_dialogTextBlack, oriGramDraftResources);
                oriGramDraftReplacementLabel.setTextColor(color);
                oriGramDraftReplacementClose.setTextColor(color);
                final android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(Theme.getColor(Theme.key_dialogBackground, oriGramDraftResources));
                bg.setCornerRadius(dp(16));
                oriGramDraftReplacementHint.setBackground(bg);
            }
            oriGramDraftReplacementHint.setVisibility(pending ? VISIBLE : GONE);
        }
        notifyOriGramComposerBumpHeight(oldHeight);
    }

    private boolean hitsOriGramDraftView(View view, float rawX, float rawY) {
        if (view == null || !view.isShown() || view.getAlpha() <= .01f) return false;
        view.getLocationOnScreen(oriGramDraftTouchLocation);
        final float width = view.getWidth() * Math.abs(view.getScaleX());
        final float height = view.getHeight() * Math.abs(view.getScaleY());
        return rawX >= oriGramDraftTouchLocation[0] && rawX < oriGramDraftTouchLocation[0] + width
                && rawY >= oriGramDraftTouchLocation[1] && rawY < oriGramDraftTouchLocation[1] + height;
    }

    public boolean hitsOriGramDraftReplacement(float rawX, float rawY) {
        if (!oriGramDraftReplacement) return false;
        if (hitsOriGramDraftView(oriGramDraftReplacementHint, rawX, rawY)) return true;
        for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
            if (hitsOriGramDraftView(oriGramDraftViews.get(i), rawX, rawY)) return true;
        }
        return false;
    }

    public void setOriGramAttachmentDrafts(
            java.util.List<org.telegram.ui.Components.ChatAttachAlert.OriGramAttachmentDraftInfo> drafts,
            OriGramAttachmentDraftListener listener, Theme.ResourcesProvider resources) {
        oriGramDraftListener = listener;
        oriGramDraftResources = resources;
        boolean floating = SharedConfig.MessageOption.COMPOSER_FLOATING_DRAFTS.enabled();
        if (oriGramFloatingDrafts != floating) {
            final int oldHeight = getOriGramComposerBumpHeight();
            oriGramFloatingDrafts = floating;
            notifyOriGramComposerBumpHeight(oldHeight);
        }
        boolean same = oriGramDrafts.size() == drafts.size();
        if (same) for (int i = 0; i < drafts.size(); i++) {
            if (oriGramDrafts.get(i).id != drafts.get(i).id) { same = false; break; }
        }
        if (same) {
            // Live counters can change while a restored editor is open.
            // Keep the row identity and all its animations intact.
            boolean changed = false;
            for (int i = 0; i < drafts.size(); i++) {
                final org.telegram.ui.Components.ChatAttachAlert.OriGramAttachmentDraftInfo old = oriGramDrafts.get(i), now = drafts.get(i);
                if (old.count != now.count || old.kind != now.kind
                        || !java.util.Objects.equals(old.title, now.title)) {
                    changed = true;
                    break;
                }
            }
            if (changed) {
                oriGramDrafts.clear();
                oriGramDrafts.addAll(drafts);
                oriGramDrawnDrafts.clear();
                oriGramDrawnDrafts.addAll(drafts);
                postInvalidateOnAnimation();
            }
            return;
        }
        // Reveal newly appended drafts on the right, but not restored or
        // replaced identities. The row can be hidden behind the picker.
        boolean appended = !oriGramDrafts.isEmpty() && drafts.size() > oriGramDrafts.size();
        if (appended) {
            for (int i = 0; i < oriGramDrafts.size(); i++) {
                if (oriGramDrafts.get(i).id != drafts.get(i).id) {
                    appended = false;
                    break;
                }
            }
        }
        // Keep a surviving visible identity stationary if entries before it
        // were removed/reinserted. Appending intentionally reveals the end.
        if (!appended && oriGramDraftScrollPeriod > 0f) {
            float bestDistance = Float.MAX_VALUE;
            int shift = 0;
            for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
                final DraftBumpView candidate = oriGramDraftViews.get(i);
                if (candidate.getVisibility() != VISIBLE || candidate.draftId == 0) continue;
                final float distance = Math.abs(candidate.center - oriGramDraftAnchor.centerX());
                if (distance >= bestDistance) continue;
                for (int j = 0; j < drafts.size(); j++) {
                    if (drafts.get(j).id == candidate.draftId) {
                        bestDistance = distance;
                        shift = j - i;
                        break;
                    }
                }
            }
            oriGramDraftScroll += shift * dp(BlurredBackgroundDrawable.COMPOSER_BUMP_SPACING_DP);
        }
        oriGramDraftRevealEnd |= appended;
        if (drafts.isEmpty()) {
            oriGramDraftRevealEnd = false;
            oriGramDraftScroll = 0f;
        }
        if (oriGramDraftScroller != null) oriGramDraftScroller.forceFinished(true);
        oriGramDraftSnapPending = false;
        // Capture the last actually rendered row by identity, not slot index.
        // Start only once the row is visible (the picker can cover it).
        if (oriGramDraftRowAnimator != null) {
            oriGramDraftRowAnimator.cancel();
            oriGramDraftRowAnimator = null;
        }
        oriGramPreviousDraftCenters.clear();
        oriGramPreviousDraftProgress.clear();
        for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
            final DraftBumpView view = oriGramDraftViews.get(i);
            if (!view.bound || view.getVisibility() != VISIBLE) continue;
            oriGramPreviousDraftCenters.put(view.draftId, view.center);
            oriGramPreviousDraftProgress.put(view.draftId, view.rowVisibility);
        }
        // A row temporarily hidden by the legacy attachment overlay should
        // not cause all previously saved drafts to grow again.
        if (oriGramVisibleDraftSlots == 0) {
            for (int i = 0; i < oriGramDrafts.size(); i++) {
                oriGramPreviousDraftProgress.put(oriGramDrafts.get(i).id, 1f);
            }
        }
        oriGramDraftRowProgress = drafts.isEmpty() ? 1f : 0f;
        oriGramDraftRowPending = !drafts.isEmpty();
        oriGramDrafts.clear();
        oriGramDrafts.addAll(drafts);
        if (!drafts.isEmpty()) {
            oriGramDrawnDrafts.clear();
            oriGramDrawnDrafts.addAll(drafts);
            // A stable child per draft avoids rebinding an active gesture
            // when the viewport moves. Legacy excess entries retain +N.
            final int count = Math.min(ORIGRAM_DRAFT_LIMIT, drafts.size());
            while (oriGramDraftViews.size() < count) {
                final DraftBumpView view = new DraftBumpView(getContext());
                oriGramDraftViews.add(view);
                addView(view, new FrameLayout.LayoutParams(dp(48), dp(28), Gravity.TOP | Gravity.LEFT));
            }
        }
        final float target = drafts.isEmpty() ? 0f : 1f;
        if (oriGramDraftAnimator != null) {
            oriGramDraftAnimator.cancel();
            oriGramDraftAnimator = null;
        }
        if (target != oriGramDraftProgress) {
            final ValueAnimator animator = ValueAnimator.ofFloat(oriGramDraftProgress, target);
            oriGramDraftAnimator = animator;
            animator.setDuration(180);
            animator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            animator.addUpdateListener(a -> {
                final int oldHeight = getOriGramComposerBumpHeight();
                oriGramDraftProgress = (Float) a.getAnimatedValue();
                notifyOriGramComposerBumpHeight(oldHeight);
                if (oriGramDraftProgress == 0f && oriGramDrafts.isEmpty()) {
                    oriGramDrawnDrafts.clear();
                }
            });
            animator.start();
        } else if (drafts.isEmpty()) {
            oriGramDrawnDrafts.clear();
        }
        postInvalidateOnAnimation();
    }

    private void startOriGramDraftRowAnimation() {
        if (!oriGramDraftRowPending) return;
        oriGramDraftRowPending = false;
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        oriGramDraftRowAnimator = animator;
        animator.setDuration(240);
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a -> {
            oriGramDraftRowProgress = (Float) a.getAnimatedValue();
            postInvalidateOnAnimation();
        });
        animator.start();
    }

    private final class DraftBumpView extends TextView {
        long draftId;
        float center;
        float rowVisibility = 1f;
        float viewportVisibility = 1f;
        private int iconRes, iconColor, overflowCount = -1;
        private boolean bound;
        private float startX, startY;
        private boolean swiping, previewClaimed, touchIdentityValid;
        private float gestureCollapseProgress;
        private ValueAnimator gestureRestoreAnimator;

        // Positive progress sinks into the composer; negative progress lifts
        // the same contour to indicate restoring the attachment.
        private Drawable draftIcon;
        private String draftLabel = "";
        private int boundCount = -1, boundKind = -1;
        private String boundTitle;
        private boolean settlingDiscard;

        private void setGestureCollapseProgress(float progress) {
            final int oldHeight = getOriGramComposerBumpHeight();
            gestureCollapseProgress = Math.max(-.65f, Math.min(1f, progress));
            notifyOriGramComposerBumpHeight(oldHeight);
        }

        private float getContourHeight() {
            return getOriGramDraftBumpHeight() * rowVisibility * viewportVisibility * (1f - gestureCollapseProgress);
        }

        @Override protected void onDraw(Canvas canvas) {
            // This child owns accessibility and touch only. Its foreground
            // is drawn in composer coordinates together with the contour.
        }

        private void drawContent(Canvas canvas) {
            final float height = getContourHeight();
            if (height <= .01f) return;
            final float gap = oriGramFloatingDrafts ? OriGramDraftCapsule.gap(height) : 0f;
            final float centerY = oriGramDraftAnchor.top - gap - height / 2f;
            if (oriGramFloatingDrafts) {
                OriGramDraftCapsule.drawSurface(canvas, oriGramDraftCapsulePaint,
                        center, centerY, height, oriGramDraftAnchor.width(),
                        Theme.getColor(Theme.key_chat_messagePanelBackground, oriGramDraftResources), 1f);
            }
            final Paint paint = oriGramDraftContentPaint;
            paint.set(getPaint());
            paint.setColor(getCurrentTextColor());
            OriGramDraftCapsule.drawContent(canvas, paint, oriGramDraftContentMetrics,
                    draftIcon, draftLabel, center, centerY, height);
        }

        private void stopGestureRestore() {
            if (gestureRestoreAnimator != null) {
                gestureRestoreAnimator.cancel();
                gestureRestoreAnimator = null;
            }
        }

        private void restoreGestureCollapseProgress() {
            stopGestureRestore();
            if (gestureCollapseProgress == 0f) return;
            gestureRestoreAnimator = ValueAnimator.ofFloat(gestureCollapseProgress, 0f);
            gestureRestoreAnimator.setDuration(160);
            gestureRestoreAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
            gestureRestoreAnimator.addUpdateListener(a -> setGestureCollapseProgress((Float) a.getAnimatedValue()));
            gestureRestoreAnimator.start();
        }

        private boolean canSwipeDraft() {
            return draftId != 0 && !oriGramDraftReplacement && oriGramDraftListener != null
                    && !oriGramDrafts.isEmpty();
        }

        private float gestureCollapseProgressFor(float dy) {
            final float slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (dy < -slop) {
                return -.65f * Math.min(1f, (-dy - slop) / Math.max(1f, dp(36) - slop));
            }
            // A longer visual travel leaves content visible until the
            // committed deletion settles; the activation threshold is unchanged.
            return Math.max(0f, Math.min(.9f, (dy - slop) / Math.max(1f, dp(64) - slop)));
        }

        DraftBumpView(Context context) {
            super(context);
            setVisibility(INVISIBLE);
            setGravity(Gravity.CENTER);
            setTextSize(10);
            setTypeface(org.telegram.messenger.AndroidUtilities.bold());
            setIncludeFontPadding(false);
            setSingleLine(true);
            setCompoundDrawablePadding(0);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setOnClickListener(v -> activate(false));
            setOnLongClickListener(v -> {
                if (!isEnabled() || oriGramDraftListener == null || oriGramDrafts.isEmpty()) return false;
                // A long press owns this stream; subsequent movement must
                // not turn a preview into a scroll or a destructive swipe.
                previewClaimed = true;
                oriGramDraftListener.onDraft(draftId, false, true);
                return true;
            });
        }

        void activate(boolean discard) {
            if (isEnabled() && !oriGramDrafts.isEmpty() && oriGramDraftListener != null) {
                if (oriGramDraftReplacement && discard) return;
                oriGramDraftListener.onDraft(draftId, discard && draftId != 0, false);
            }
        }

        void bind(long id, String label, int icon, String description, int color) {
            if (draftId != id) {
                touchIdentityValid = false;
                swiping = false;
                cancelLongPress();
                setPressed(false);
                settlingDiscard = false;
                stopGestureRestore();
                gestureCollapseProgress = 0f;
            }
            draftId = id;
            draftLabel = label;
            if (!android.text.TextUtils.equals(getText(), label)) setText(label);
            if (!android.text.TextUtils.equals(getContentDescription(), description)) setContentDescription(description);
            if (iconRes != icon || iconColor != color) {
                iconRes = icon;
                iconColor = color;
                setTextColor(color);
                final Drawable drawable = icon == 0 ? null : getContext().getDrawable(icon);
                if (drawable != null) {
                    drawable.mutate();
                    drawable.setTint(color);
                    final int size = dp(14);
                    drawable.setBounds(0, 0, size, size);
                }
                draftIcon = drawable;
                setCompoundDrawables(null, drawable, null, null);
            }
        }

        private void finishSwipeDiscard() {
            stopGestureRestore();
            final long removedId = draftId;
            settlingDiscard = true;
            final ValueAnimator animator = ValueAnimator.ofFloat(gestureCollapseProgress, 1f);
            gestureRestoreAnimator = animator;
            animator.setDuration(150);
            animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
            animator.addUpdateListener(a -> setGestureCollapseProgress((Float) a.getAnimatedValue()));
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (!settlingDiscard || draftId != removedId || gestureRestoreAnimator != animator) return;
                    settlingDiscard = false;
                    gestureRestoreAnimator = null;
                    if (!oriGramDraftReplacement && oriGramDraftListener != null) {
                        for (int i = 0; i < oriGramDrafts.size(); i++) {
                            if (oriGramDrafts.get(i).id == removedId) {
                                oriGramDraftListener.onDraft(removedId, true, false);
                                break;
                            }
                        }
                    }
                    for (int i = 0; i < oriGramDrafts.size(); i++) {
                        if (oriGramDrafts.get(i).id == removedId) {
                            restoreGestureCollapseProgress();
                            break;
                        }
                    }
                }
            });
            animator.start();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            final int action = event.getActionMasked();
            if (settlingDiscard) return true;
            if (action == MotionEvent.ACTION_DOWN) {
                startX = event.getRawX();
                startY = event.getRawY();
                previewClaimed = false;
                touchIdentityValid = true;
                swiping = false;
                stopGestureRestore();
                setGestureCollapseProgress(0f);
            } else if (action != MotionEvent.ACTION_CANCEL && (!touchIdentityValid || previewClaimed)) {
                if (action == MotionEvent.ACTION_UP) {
                    setPressed(false);
                    final MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(cancel);
                    cancel.recycle();
                    restoreGestureCollapseProgress();
                }
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                final float dx = event.getRawX() - startX, dy = event.getRawY() - startY;
                if (!swiping && Math.abs(dy) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()
                        && Math.abs(dy) > Math.abs(dx)) {
                    swiping = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    cancelLongPress();
                    final MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(cancel);
                    cancel.recycle();
                    setPressed(false);
                }
                if (swiping) {
                    if (canSwipeDraft()) setGestureCollapseProgress(gestureCollapseProgressFor(dy));
                    return true;
                }
            } else if (action == MotionEvent.ACTION_UP && swiping) {
                final float dy = event.getRawY() - startY;
                swiping = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                setPressed(false);
                if (canSwipeDraft() && dy >= dp(36)) {
                    finishSwipeDiscard();
                } else if (canSwipeDraft() && dy <= -dp(24)) {
                    // Open the restored picker with its normal opening
                    // animation from the currently stretched bump.
                    setGestureCollapseProgress(gestureCollapseProgressFor(dy));
                    activate(false);
                    restoreGestureCollapseProgress();
                } else {
                    restoreGestureCollapseProgress();
                    if (draftId == 0 && !oriGramDraftReplacement && dy <= -dp(24)) activate(false);
                }
                return true;
            } else if (action == MotionEvent.ACTION_CANCEL) {
                swiping = false;
                touchIdentityValid = false;
                restoreGestureCollapseProgress();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            }
            return super.onTouchEvent(event);
        }
    }

    private int getOriGramDraftBumpHeight() {
        return drawInputBackground ? Math.round(dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP) * oriGramDraftProgress) : 0;
    }

    /** The outer two slots always belong to composer controls, raised or not. */
    public static float getOriGramComposerSideCenter(RectF anchor, boolean left) {
        final float edge = Math.min(Math.max(0f, anchor.width() / 2f),
                dp(INPUT_BUBBLE_RADIUS + BlurredBackgroundDrawable.COMPOSER_BUMP_HALF_WIDTH_DP));
        return left ? anchor.left + edge : anchor.right - edge;
    }

    /** Geometry only: screen width no longer controls admission. */
    private int calculateOriGramDraftCapacity(RectF anchor, RectF range) {
        final int spacing = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_SPACING_DP);
        final float left = getOriGramComposerSideCenter(anchor, true) + spacing;
        final float right = getOriGramComposerSideCenter(anchor, false) - spacing;
        if (left > right) {
            // A single overflow control still exposes all drafts when
            // the window becomes too narrow for a separate row.
            range.set(anchor.centerX(), 0, anchor.centerX(), 0);
            return 0;
        }
        range.set(left, 0, right, 0);
        return Math.min(32, 1 + (int) ((right - left) / spacing));
    }

    public int getOriGramAttachmentDraftCapacity() {
        return ORIGRAM_DRAFT_LIMIT;
    }

    private static float wrapOriGramDraftScroll(float value, float period) {
        if (period <= 0f) return 0f;
        final float wrapped = value % period;
        return wrapped < 0f ? wrapped + period : wrapped;
    }

    private void setOriGramDraftScroll(float value) {
        final float wrapped = wrapOriGramDraftScroll(value, oriGramDraftScrollPeriod);
        if (oriGramDraftScroll == wrapped) return;
        oriGramDraftScroll = wrapped;
        postInvalidateOnAnimation();
    }

    private void settleOriGramDraftScroll() {
        oriGramDraftSnapPending = false;
        if (oriGramDraftScrollPeriod <= 0f) return;
        final int spacing = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_SPACING_DP);
        final int from = Math.round(oriGramDraftScroll);
        final int to = Math.round(oriGramDraftScroll / spacing) * spacing;
        if (from == to) {
            setOriGramDraftScroll(to);
            return;
        }
        if (oriGramDraftScroller == null) oriGramDraftScroller = new android.widget.OverScroller(getContext());
        oriGramDraftScroller.startScroll(from, 0, to - from, 0, 180);
        postInvalidateOnAnimation();
    }

    @Override public void computeScroll() {
        super.computeScroll();
        if (oriGramDraftScroller != null && oriGramDraftScroller.computeScrollOffset()) {
            setOriGramDraftScroll(oriGramDraftScroller.getCurrX());
            postInvalidateOnAnimation();
        }
        if (oriGramDraftSnapPending && oriGramDraftScroller != null && oriGramDraftScroller.isFinished()) {
            settleOriGramDraftScroll();
        }
    }

    private void resetOriGramDraftTouch() {
        if ((oriGramDraftTouchCandidate || oriGramDraftScrolling || oriGramDraftConsumeTouch) && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        if (oriGramDraftVelocity != null) {
            oriGramDraftVelocity.recycle();
            oriGramDraftVelocity = null;
        }
        oriGramDraftTouchCandidate = false;
        oriGramDraftScrolling = false;
        oriGramDraftConsumeTouch = false;
        oriGramDraftTouchTarget = null;
    }

    private void cancelOriGramDraftChild(MotionEvent event) {
        final MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
    }

    @Override protected void onDetachedFromWindow() {
        resetOriGramDraftTouch();
        if (oriGramDraftScroller != null) oriGramDraftScroller.forceFinished(true);
        oriGramDraftSnapPending = false;
        if (oriGramDraftAnimator != null) {
            oriGramDraftAnimator.cancel();
            oriGramDraftAnimator = null;
        }
        if (oriGramDraftRowAnimator != null) {
            oriGramDraftRowAnimator.cancel();
            oriGramDraftRowAnimator = null;
        }
        oriGramDraftProgress = oriGramDrafts.isEmpty() ? 0f : 1f;
        oriGramDraftRowProgress = 1f;
        oriGramDraftRowPending = false;
        oriGramPreviousDraftCenters.clear();
        oriGramPreviousDraftProgress.clear();
        if (oriGramDrafts.isEmpty()) oriGramDrawnDrafts.clear();
        for (DraftBumpView view : oriGramDraftViews) {
            view.settlingDiscard = false;
            view.touchIdentityValid = false;
            view.swiping = false;
            view.stopGestureRestore();
            view.gestureCollapseProgress = 0f;
            view.cancelLongPress();
            view.setPressed(false);
        }
        super.onDetachedFromWindow();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            resetOriGramDraftTouch();
            if (oriGramDraftScrollPeriod > 0f) {
                // Same top-to-bottom order as normal child hit dispatch.
                for (int i = oriGramVisibleDraftSlots - 1; i >= 0; i--) {
                    final DraftBumpView candidate = oriGramDraftViews.get(i);
                    if (candidate.isEnabled() && hitsOriGramDraftView(candidate, event.getRawX(), event.getRawY())) {
                        oriGramDraftTouchTarget = candidate;
                        oriGramDraftTouchCandidate = true;
                        break;
                    }
                }
            }
            if (oriGramDraftTouchCandidate) {
                final boolean wasMoving = oriGramDraftScroller != null && !oriGramDraftScroller.isFinished();
                if (oriGramDraftScroller != null) oriGramDraftScroller.forceFinished(true);
                oriGramDraftSnapPending = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                oriGramDraftTouchX = event.getRawX();
                oriGramDraftTouchY = event.getRawY();
                oriGramDraftScrollStart = oriGramDraftScroll;
                oriGramDraftVelocity = android.view.VelocityTracker.obtain();
                oriGramDraftVelocity.addMovement(event);
                if (wasMoving) {
                    // A tap on an inertial row only stops movement.
                    oriGramDraftConsumeTouch = true;
                    return true;
                }
            }
        } else if (oriGramDraftTouchCandidate || oriGramDraftConsumeTouch) {
            if (oriGramDraftVelocity != null) oriGramDraftVelocity.addMovement(event);
            if (action == MotionEvent.ACTION_POINTER_DOWN) {
                if (!oriGramDraftConsumeTouch && !oriGramDraftScrolling) cancelOriGramDraftChild(event);
                oriGramDraftConsumeTouch = true;
                oriGramDraftTouchCandidate = false;
                oriGramDraftScrolling = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            if (oriGramDraftTouchCandidate && action == MotionEvent.ACTION_MOVE) {
                final float dx = event.getRawX() - oriGramDraftTouchX;
                final float dy = event.getRawY() - oriGramDraftTouchY;
                final int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (!oriGramDraftScrolling && oriGramDraftTouchTarget != null && oriGramDraftTouchTarget.previewClaimed) {
                    oriGramDraftTouchCandidate = false;
                } else if (!oriGramDraftScrolling && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                    oriGramDraftScrolling = true;
                    if (!oriGramDraftConsumeTouch) cancelOriGramDraftChild(event);
                    oriGramDraftConsumeTouch = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    if (oriGramDraftRowAnimator != null) oriGramDraftRowAnimator.cancel();
                    oriGramDraftRowPending = false;
                    oriGramDraftRowProgress = 1f;
                    postInvalidateOnAnimation();
                } else if (!oriGramDraftScrolling && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) {
                    if (oriGramDraftConsumeTouch) {
                        oriGramDraftTouchCandidate = false;
                    } else {
                        // Vertical gesture belongs to the original child.
                        resetOriGramDraftTouch();
                    }
                }
                if (oriGramDraftScrolling) {
                    setOriGramDraftScroll(oriGramDraftScrollStart - dx);
                    return true;
                }
            }
            if (oriGramDraftConsumeTouch) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (action == MotionEvent.ACTION_UP && oriGramDraftScrolling && oriGramDraftVelocity != null) {
                        final android.view.ViewConfiguration config = android.view.ViewConfiguration.get(getContext());
                        oriGramDraftVelocity.computeCurrentVelocity(1000, config.getScaledMaximumFlingVelocity());
                        final int velocity = Math.round(-oriGramDraftVelocity.getXVelocity());
                        if (Math.abs(velocity) >= config.getScaledMinimumFlingVelocity()) {
                            if (oriGramDraftScroller == null) oriGramDraftScroller = new android.widget.OverScroller(getContext());
                            // Keep the scroller in continuous coordinates; only the
                            // rendered row wraps, so inertia crosses the seam naturally.
                            oriGramDraftScroller.fling(Math.round(oriGramDraftScroll), 0, velocity, 0,
                                    -100000000, 100000000, 0, 0);
                            oriGramDraftSnapPending = true;
                            postInvalidateOnAnimation();
                        } else {
                            settleOriGramDraftScroll();
                        }
                    } else {
                        settleOriGramDraftScroll();
                    }
                    resetOriGramDraftTouch();
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) resetOriGramDraftTouch();
        }
        return super.dispatchTouchEvent(event);
    }

    private void layoutOriGramDraftBumps(boolean show) {
        oriGramVisibleDraftSlots = 0;
        if (show && !oriGramDrawnDrafts.isEmpty() && getOriGramDraftBumpHeight() > 0
                && getOriGramMediaBumpAnchor(oriGramDraftAnchor)) {
            final int capacity = calculateOriGramDraftCapacity(oriGramDraftAnchor, oriGramDraftSlotRange);
            final float center = oriGramDraftAnchor.centerX();
            final int count = Math.min(oriGramDraftViews.size(), Math.min(capacity == 0 ? 1 : ORIGRAM_DRAFT_LIMIT, oriGramDrawnDrafts.size()));
            oriGramVisibleDraftSlots = count;
            final boolean overflow = capacity == 0 || oriGramDrawnDrafts.size() > count;
            final float spacing = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_SPACING_DP);
            final int slots = Math.min(Math.max(1, capacity), count);
            final float span = Math.max(0f, (slots - 1) * spacing);
            // The viewport is centered on the island, not its left edge.
            // Every identity retains its own view; wrap only its position.
            final float left = center - span / 2f, right = center + span / 2f;
            final float period = capacity > 0 && count > slots ? count * spacing : 0f;
            if (oriGramDraftScrollPeriod != period) {
                if (oriGramDraftScroller != null) oriGramDraftScroller.forceFinished(true);
                oriGramDraftSnapPending = false;
            }
            oriGramDraftScrollPeriod = period;
            oriGramDraftScroll = wrapOriGramDraftScroll(oriGramDraftScroll, period);
            if (oriGramDraftRevealEnd && capacity > 0) {
                oriGramDraftRevealEnd = false;
                if (period > 0f && !oriGramDraftTouchCandidate && !oriGramDraftConsumeTouch) {
                    final int from = Math.round(oriGramDraftScroll);
                    final float target = (count - slots) * spacing;
                    final float delta = wrapOriGramDraftScroll(target - from + period / 2f, period) - period / 2f;
                    if (Math.round(delta) != 0) {
                        if (oriGramDraftScroller == null) oriGramDraftScroller = new android.widget.OverScroller(getContext());
                        oriGramDraftScroller.startScroll(from, 0, Math.round(delta), 0, 260);
                        postInvalidateOnAnimation();
                    }
                }
            }
            final float start = left;
            final int color = Theme.getColor(oriGramFloatingDrafts
                    ? Theme.key_chat_messagePanelText : Theme.key_glass_defaultIcon, oriGramDraftResources);
            startOriGramDraftRowAnimation();
            for (int i = 0; i < count; i++) {
                final DraftBumpView view = oriGramDraftViews.get(i);
                final org.telegram.ui.Components.ChatAttachAlert.OriGramAttachmentDraftInfo draft = oriGramDrawnDrafts.get(i);
                final int overflowCount = overflow && i == count - 1 ? oriGramDrawnDrafts.size() - i : 0;
                final long id = overflowCount > 0 ? 0 : draft.id;
                if (!view.bound || view.draftId != id || view.overflowCount != overflowCount || view.iconColor != color
                        || view.boundCount != draft.count || view.boundKind != draft.kind
                        || !java.util.Objects.equals(view.boundTitle, draft.title)) {
                    if (overflowCount > 0) {
                        final String label = "+" + overflowCount;
                        view.bind(0, label, 0, label, color);
                    } else {
                        view.bind(draft.id, draft.count > 0 ? Integer.toString(draft.count) : "",
                                org.telegram.ui.Components.OriGramDraftPresentation.icon(draft.kind),
                                org.telegram.ui.Components.OriGramDraftPresentation.title(draft.kind, draft.count, draft.title), color);
                    }
                    view.bound = true;
                    view.overflowCount = overflowCount;
                    view.boundCount = draft.count;
                    view.boundKind = draft.kind;
                    view.boundTitle = draft.title;
                }
                final float targetCenter = period > 0f
                        ? start + wrapOriGramDraftScroll(i * spacing - oriGramDraftScroll + spacing / 2f, period) - spacing / 2f
                        : start + i * spacing;
                final Float oldCenter = oriGramDraftRowProgress < 1f ? oriGramPreviousDraftCenters.get(id) : null;
                final Float oldProgress = oriGramDraftRowProgress < 1f ? oriGramPreviousDraftProgress.get(id) : null;
                // A new draft grows vertically at its final slot. Old
                // positions are only used for already rendered identities.
                final float origin = oldCenter == null || oldCenter < left - spacing || oldCenter > right + spacing
                        ? targetCenter : Math.max(targetCenter - spacing, Math.min(targetCenter + spacing, oldCenter));
                final float animatedCenter = origin + (targetCenter - origin) * oriGramDraftRowProgress;
                // Shrink edge items before they leave the center range so
                // neither contour nor hit target overlaps the reserved slots.
                final float outside = Math.max(0f, Math.max(left - animatedCenter, animatedCenter - right));
                view.viewportVisibility = capacity == 0 ? 1f : Math.max(0f, 1f - outside / Math.max(1f, spacing * .45f));
                view.center = Math.max(left, Math.min(right, animatedCenter));
                view.rowVisibility = oriGramDraftRowProgress >= 1f ? 1f
                        : (oldProgress == null ? 0f : oldProgress) * (1f - oriGramDraftRowProgress) + oriGramDraftRowProgress;
                final float tx = view.center - view.getLeft() - dp(48) / 2f;
                if (view.getTranslationX() != tx) view.setTranslationX(tx);
                // The hit area stays above the input while the foreground
                // shrinks or stretches. It must not move onto composer controls.
                final float ty = oriGramDraftAnchor.top - dp(28)
                        - (oriGramFloatingDrafts ? OriGramDraftCapsule.gap(dp(28)) : 0f) - view.getTop();
                if (view.getTranslationY() != ty) view.setTranslationY(ty);
                if (view.getAlpha() != 1f) view.setAlpha(1f);
                final boolean visible = view.viewportVisibility > .01f;
                // The visual and touch widths shrink together at the edge.
                // Full-size adjacent targets also must not overlap.
                final float hitWidth = oriGramFloatingDrafts
                        ? Math.min(spacing, oriGramDraftAnchor.width()) : spacing;
                final float sx = Math.min(1f, hitWidth / Math.max(1f, dp(48))) * view.viewportVisibility;
                if (view.getScaleX() != sx) view.setScaleX(sx);
                // An exiting/recycled contour must not accept a touch for a stale draft.
                boolean current = id == 0;
                for (int j = 0; !current && j < oriGramDrafts.size(); j++) current = oriGramDrafts.get(j).id == id;
                final boolean enabled = visible && view.viewportVisibility >= .5f && view.rowVisibility >= .5f
                        && current && !oriGramDrafts.isEmpty();
                if (view.isEnabled() != enabled) view.setEnabled(enabled);
                final int visibility = visible ? VISIBLE : INVISIBLE;
                if (view.getVisibility() != visibility) view.setVisibility(visibility);
            }
        }
        if (oriGramVisibleDraftSlots == 0) {
            oriGramDraftScrollPeriod = 0f;
            oriGramDraftSnapPending = false;
            if (oriGramDraftScroller != null) oriGramDraftScroller.forceFinished(true);
        }
        for (int i = oriGramVisibleDraftSlots; i < oriGramDraftViews.size(); i++) {
            DraftBumpView view = oriGramDraftViews.get(i);
            if (view.getVisibility() != INVISIBLE) view.setVisibility(INVISIBLE);
        }
        if (oriGramDraftReplacementHint != null) {
            final boolean visible = oriGramDraftReplacement && oriGramVisibleDraftSlots > 0;
            final int visibility = visible ? VISIBLE : INVISIBLE;
            if (oriGramDraftReplacementHint.getVisibility() != visibility) {
                oriGramDraftReplacementHint.setVisibility(visibility);
            }
            if (visible) {
                final int width = Math.max(dp(48), Math.min(oriGramDraftReplacementDesiredWidth, (int) oriGramDraftAnchor.width()));
                if (oriGramDraftReplacementHint.getLayoutParams().width != width) {
                    oriGramDraftReplacementHint.getLayoutParams().width = width;
                    oriGramDraftReplacementHint.requestLayout();
                }
                final float ty = oriGramDraftAnchor.top
                        - (oriGramFloatingDrafts ? getOriGramDraftRowReserve() : getOriGramDraftBumpHeight())
                        - dp(38) - oriGramDraftReplacementHint.getTop();
                if (oriGramDraftReplacementHint.getTranslationY() != ty) oriGramDraftReplacementHint.setTranslationY(ty);
                // bringToFront requests layout; do not call it on every rendered frame.
                if (getChildAt(getChildCount() - 1) != oriGramDraftReplacementHint) oriGramDraftReplacementHint.bringToFront();
            }
        }
    }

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

    private float oriGramDraftExtent(float height) {
        return height + (oriGramFloatingDrafts ? OriGramDraftCapsule.gap(height) : 0f);
    }

    private int getOriGramDraftRowReserve() {
        int draftHeight = Math.round(oriGramDraftExtent(getOriGramDraftBumpHeight()));
        for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
            if (oriGramDraftViews.get(i).getVisibility() == VISIBLE) {
                draftHeight = Math.max(draftHeight,
                        Math.round(oriGramDraftExtent(oriGramDraftViews.get(i).getContourHeight())));
            }
        }
        return draftHeight;
    }

    public int getOriGramComposerBumpHeight() {
        if (!drawInputBackground) return 0;
        int draftHeight = getOriGramDraftRowReserve();
        final int bumps = Math.max(Math.max(getOriGramMediaBumpHeight(), draftHeight),
                Math.round(dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP) * Math.max(oriGramLeftBumpProgress, oriGramRightBumpProgress)));
        return bumps + (oriGramDraftReplacement ? dp(38) : 0);
    }

    private final RectF oriGramAvatarBumpAnchor = new RectF();

    /** Unlike the list's full-width reserve, a floating avatar only needs the
     * height of a contour that actually intersects its horizontal bounds. */
    public int getOriGramAvatarBumpReserve(float left, float right) {
        if (!getOriGramMediaBumpAnchor(oriGramAvatarBumpAnchor)) return 0;
        final float center = oriGramAvatarBumpAnchor.centerX();
        final float height = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP);
        float reserve = intersectOriGramAvatarBump(left, right, center, getOriGramMediaBumpHeight());
        reserve = Math.max(reserve, intersectOriGramAvatarBump(left, right,
                Math.min(center, oriGramLeftBumpX), height * oriGramLeftBumpProgress));
        reserve = Math.max(reserve, intersectOriGramAvatarBump(left, right,
                Math.max(center, oriGramRightBumpX), height * oriGramRightBumpProgress));
        if (getOriGramMediaBumpProgress() <= .001f) {
            for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
                final DraftBumpView draft = oriGramDraftViews.get(i);
                if (draft.getVisibility() == VISIBLE) {
                    final float draftHeight = draft.getContourHeight();
                    if (oriGramFloatingDrafts) {
                        final float half = OriGramDraftCapsule.halfWidth(draftHeight, oriGramAvatarBumpAnchor.width());
                        if (half > 0f && left < draft.center + half && right > draft.center - half)
                            reserve = Math.max(reserve, oriGramDraftExtent(draftHeight));
                    } else {
                        reserve = Math.max(reserve, intersectOriGramAvatarBump(left, right, draft.center, draftHeight));
                    }
                }
            }
        }
        if (oriGramDraftReplacement && oriGramDraftReplacementHint != null
                && oriGramDraftReplacementHint.getVisibility() == VISIBLE
                && left < oriGramDraftReplacementHint.getX() + oriGramDraftReplacementHint.getWidth()
                && right > oriGramDraftReplacementHint.getX()) {
            reserve = Math.max(reserve, (oriGramFloatingDrafts
                    ? getOriGramDraftRowReserve() : getOriGramDraftBumpHeight()) + dp(38));
        }
        return Math.round(reserve);
    }

    private static float intersectOriGramAvatarBump(float left, float right, float center, float height) {
        final float half = height * ((float) BlurredBackgroundDrawable.COMPOSER_BUMP_HALF_WIDTH_DP
                / BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP);
        return height > 0f && left < center + half && right > center - half ? height : 0f;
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
        return drawInputBackground ? Math.round(dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP) * oriGramMediaBumpProgress) : 0;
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
        layoutOriGramDraftBumps(bump <= .001f);
        if (drawInputBackground && (bump > .001f || oriGramVisibleDraftSlots > 0 || oriGramLeftBumpProgress > .001f || oriGramRightBumpProgress > .001f)) {
            final int capacity = oriGramVisibleDraftSlots + 3;
            if (oriGramComposerBumpX.length < capacity) {
                oriGramComposerBumpX = new float[capacity];
                oriGramComposerBumpHeights = new float[capacity];
                oriGramComposerBumpJoined = new boolean[capacity];
            }
            int count = 0;
            final float center = tmpRect.exactCenterX();
            if (oriGramLeftBumpProgress > .001f) {
                oriGramComposerBumpX[count] = Math.min(center, oriGramLeftBumpX);
                oriGramComposerBumpJoined[count] = false;
                oriGramComposerBumpHeights[count++] = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP) * oriGramLeftBumpProgress;
            }
            if (bump > .001f) {
                oriGramComposerBumpX[count] = center;
                oriGramComposerBumpJoined[count] = false;
                oriGramComposerBumpHeights[count++] = getOriGramMediaBumpHeight();
            }
            for (int i = 0; !oriGramFloatingDrafts && i < oriGramVisibleDraftSlots; i++) {
                final DraftBumpView draft = oriGramDraftViews.get(i);
                if (draft.getVisibility() != VISIBLE) continue;
                final float height = draft.getContourHeight();
                if (height <= .01f) continue;
                oriGramComposerBumpX[count] = draft.center;
                oriGramComposerBumpJoined[count] = true;
                oriGramComposerBumpHeights[count++] = height;
            }
            if (oriGramRightBumpProgress > .001f) {
                oriGramComposerBumpX[count] = Math.max(center, oriGramRightBumpX);
                oriGramComposerBumpJoined[count] = false;
                oriGramComposerBumpHeights[count++] = dp(BlurredBackgroundDrawable.COMPOSER_BUMP_HEIGHT_DP) * oriGramRightBumpProgress;
            }
            // The path builder consumes positions from left to right.
            for (int i = 1; i < count; i++) {
                final float x = oriGramComposerBumpX[i], h = oriGramComposerBumpHeights[i];
                final boolean joined = oriGramComposerBumpJoined[i];
                int j = i;
                while (j > 0 && oriGramComposerBumpX[j - 1] > x) {
                    oriGramComposerBumpX[j] = oriGramComposerBumpX[j - 1];
                    oriGramComposerBumpHeights[j] = oriGramComposerBumpHeights[j - 1];
                    oriGramComposerBumpJoined[j] = oriGramComposerBumpJoined[j - 1];
                    j--;
                }
                oriGramComposerBumpX[j] = x;
                oriGramComposerBumpHeights[j] = h;
                oriGramComposerBumpJoined[j] = joined;
            }
            int height = 0;
            for (int i = 0; i < count; i++) height = Math.max(height, Math.round(oriGramComposerBumpHeights[i]));
            tmpRect.top -= height;
            if (count > 0) {
                blurredBackgroundDrawable.setTopBumps(oriGramComposerBumpX, oriGramComposerBumpHeights, oriGramComposerBumpJoined, count);
            } else {
                blurredBackgroundDrawable.clearArrow();
            }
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
        if (oriGramVisibleDraftSlots > 0) {
            final int save = canvas.save();
            if (!oriGramFloatingDrafts) canvas.clipPath(blurredBackgroundDrawable.getPath());
            for (int i = 0; i < oriGramVisibleDraftSlots; i++) {
                if (oriGramDraftViews.get(i).getVisibility() == VISIBLE) oriGramDraftViews.get(i).drawContent(canvas);
            }
            canvas.restoreToCount(save);
        }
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
