package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.ThemePreviewMessagesCell;

/** The real weather engines, rendered into a native sample chat rather than the window. */
public final class OriGramWeatherPreview {
    private OriGramWeatherPreview() {}

    public static final class ChatPreview extends FrameLayout {
        private final NativeScene scene;
        private final ThemePreviewMessagesCell chat;
        private final Theme.ResourcesProvider provider;
        private final View soundButton;
        private int naturalHeight, naturalWidth;
        private float fit = 1f;
        private boolean live;
        private View livePanel;

        public ChatPreview(Context context, INavigationLayout layout, Theme.ResourcesProvider provider,
                           int effect, String title, String hint, String lightningHint) {
            super(context);
            this.provider = provider;
            setClipChildren(true);
            scene = new NativeScene(context);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Theme.getColor(Theme.key_windowBackgroundGray, provider));
            bg.setCornerRadius(AndroidUtilities.dp(16));
            scene.setBackground(bg);
            scene.setClipToOutline(true);
            addView(scene, new FrameLayout.LayoutParams(-1, -2));
            chat = new ThemePreviewMessagesCell(context, layout, ThemePreviewMessagesCell.TYPE_ORIGRAM_WEATHER, 0, provider);
            chat.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            scene.addView(chat, new FrameLayout.LayoutParams(-1, -2));
            scene.setContentDescription(title);
            soundButton = new View(context);
            int size = AndroidUtilities.dp(org.telegram.ui.Components.chat.buttons.ChatActivityBlurredRoundButton.BUTTON_SIZE);
            FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.RIGHT);
            buttonParams.topMargin = buttonParams.rightMargin = AndroidUtilities.dp(4);
            scene.addView(soundButton, buttonParams);
            soundButton.setContentDescription(org.telegram.messenger.OriGramSettingsStrings.ogText("weather_audio_volume"));
            soundButton.setFocusable(true);
            soundButton.setOnClickListener(v -> {
                OriGramWeatherAudio.setMuted(!OriGramWeatherAudio.isMuted());
                refreshSoundButton();
            });
            soundButton.setEnabled(false);
            soundButton.setSelected(!OriGramWeatherAudio.isMuted());
        }

        public void refreshSoundButton() {
            soundButton.setSelected(!OriGramWeatherAudio.isMuted());
            chat.invalidate();
            scene.invalidate();
        }

        // Every enabled effect is shown together, independently of the chosen settings tab.
        public void setEffect(int effect) { scene.invalidate(); }

        /** Switch destinations only when the sheet has completed its open transition. */
        public void setLive(boolean enabled, View panel) {
            live = enabled;
            soundButton.setEnabled(enabled);
            soundButton.setSelected(!OriGramWeatherAudio.isMuted());
            chat.setWeatherAvatarsLive(enabled);
            livePanel = enabled ? panel : null;
            scene.syncLiveRouting();
            scene.invalidate();
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            if (naturalWidth != width || chat.isLayoutRequested() || naturalHeight <= 0) {
                chat.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                naturalWidth = width;
                naturalHeight = Math.max(1, chat.getMeasuredHeight());
            }
            int cap = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED
                    ? naturalHeight : Math.max(1, MeasureSpec.getSize(heightSpec));
            fit = Math.min(1f, cap / (float) naturalHeight);
            scene.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(naturalHeight, MeasureSpec.EXACTLY));
            setMeasuredDimension(Math.max(1, Math.round(width * fit)), Math.max(1, Math.round(naturalHeight * fit)));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            scene.layout(0, 0, naturalWidth, naturalHeight);
            scene.setPivotX(0);
            scene.setPivotY(0);
            scene.setScaleX(fit);
            scene.setScaleY(fit);
        }

        private final class NativeScene extends FrameLayout {
            private final Path messages = new Path(), media = new Path();
            private final float[] snowEdge = new float[5];
            private float lastX, lastY;
            NativeScene(Context context) { super(context); setClickable(true); }

            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                syncLiveRouting();
            }

            private void syncLiveRouting() {
                if (live && isAttachedToWindow()) {
                    OriGramSnowEngine.beginSettingsPreview(this);
                    OriGramSnowEngine.setSettingsPreviewPanel(livePanel);
                } else {
                    OriGramSnowEngine.endSettingsPreview(this);
                }
            }

            @Override protected void onDetachedFromWindow() {
                OriGramSnowEngine.endSettingsPreview(this);
                super.onDetachedFromWindow();
            }

            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                if (!live) {
                    OriGramStaticWeatherPreview.draw(canvas, this, chat);
                    return;
                }
                messages.rewind();
                media.rewind();
                OriGramSnowEngine.beginPostCaps(this);
                for (ChatMessageCell cell : chat.getCells()) {
                    if (cell == null || cell.getMessageObject() == null) continue;
                    // Match ChatActivity: the native snow edge includes the actual
                    // photo/bubble contour, while cell padding is a separate offset.
                    float cellX = chat.getX() + cell.getX();
                    float cellY = chat.getY() + cell.getY();
                    float contentY = cellY + cell.getPaddingTop();
                    if ((OriGramSnowEngine.messagesEnabled() || OriGramSnowEngine.contentDecorEnabled(false) || OriGramSnowEngine.contentDecorEnabled(true)) && !cell.isPinnedTop()
                            && cell.getOriGramSnowTopEdge(snowEdge)) {
                        float left = cellX + snowEdge[0];
                        float right = cellX + snowEdge[2];
                        float top = contentY + snowEdge[1];
                        float bottom = cellY + cell.getHeight();
                        long seed = Long.MIN_VALUE + cell.getMessageObject().getId();
                        if (OriGramSnowEngine.messagesEnabled()) {
                            OriGramSnowEngine.drawPostCap(canvas, this, seed, left, top, right,
                                    snowEdge[3], snowEdge[4], cell.getAlpha());
                            OriGramSnowEngine.registerPostCapTouch(this, seed, left, top, right, bottom);
                        }
                        // Preview posts-only placement too, without drawing duplicate ornaments.
                        boolean postOnly = !OriGramSnowEngine.contentDecorEnabled(false);
                        OriGramSnowEngine.drawContentDecor(canvas, this, left, top, right,
                                snowEdge[3], snowEdge[4], cell.getAlpha(), postOnly, false, false);
                    }
                    OriGramStaticWeatherPreview.appendCellMasks(chat, cell, messages, media);
                }
                OriGramSnowEngine.registerContentMasks(this, messages, media);
                OriGramSnowEngine.drawSettingsPreview(canvas, this, Theme.getColor(Theme.key_windowBackgroundGray, provider));
            }

            private boolean soundGesture;
            @Override public boolean onInterceptTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    soundGesture = live && event.getX() >= soundButton.getLeft()
                            && event.getX() < soundButton.getRight()
                            && event.getY() >= soundButton.getTop()
                            && event.getY() < soundButton.getBottom();
                    if (soundGesture && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                boolean intercept = !soundGesture;
                if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    soundGesture = false;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                }
                return intercept;
            }

            @Override public boolean onTouchEvent(MotionEvent event) {
                if (!live) return true;
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    lastX = event.getX(); lastY = event.getY();
                }
                boolean blocked = OriGramFrostEngine.onTouch(this, event);
                if (!blocked) {
                    OriGramFloodEngine.onOverlayTouch(this, event);
                    OriGramSnowEngine.onObjectTouch(this, event);
                    if (action == MotionEvent.ACTION_MOVE) OriGramSnowEngine.onContentMove(this, event.getX()-lastX, event.getY()-lastY);
                }
                lastX = event.getX(); lastY = event.getY();
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    if (action == MotionEvent.ACTION_UP) performClick();
                }
                invalidate();
                return true;
            }

            @Override public boolean performClick() { super.performClick(); return true; }
        }
    }
}
