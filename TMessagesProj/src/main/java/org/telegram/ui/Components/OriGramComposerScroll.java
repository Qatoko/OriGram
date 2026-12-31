package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Editable;
import android.text.Layout;
import android.text.TextWatcher;
import android.text.TextUtils;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.OverScroller;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig.MessageOption;
import org.telegram.ui.ActionBar.Theme;

/** Composer-only, native counterpart of the former SlopGram scroll hook. */
final class OriGramComposerScroll implements TextWatcher {
    private final EditText editor;
    private final FrameLayout host;
    private final java.util.function.BooleanSupplier isCurrentEditor;
    private final java.util.function.Supplier<View> sendButton;
    private final boolean preview;
    private final Theme.ResourcesProvider resourcesProvider;
    private final int slop;
    private final int minSpeed, maxSpeed;
    private VelocityTracker tracker;
    private OverScroller scroller;
    private ValueAnimator jump;
    private boolean attached, browsing, dragging, moved, flinging;
    private int pointer = -1, caret = -1, startScroll, releaseScroll;
    private float downX, downY, lastY;
    private long lastMove;
    private Arrow arrow;
    private int direction;
    private final int[] hostPosition = new int[2], buttonPosition = new int[2];
    private final ViewTreeObserver.OnPreDrawListener preDraw = this::onPreDraw;
    private ViewTreeObserver observer;
    private static final int MAX_DRAFTS = 64;
    // UI-thread only; no draft text, views or disk files are retained.
    private static final LinkedHashMap<String, DraftPosition> draftPositions =
            new LinkedHashMap<String, DraftPosition>(16, .75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, DraftPosition> entry) {
                    return size() > MAX_DRAFTS;
                }
            };
    private static final class DraftPosition {
        final byte[] fingerprint;
        final int anchor, lineOffset, caret;
        final boolean browsing;
        DraftPosition(byte[] fingerprint, int anchor, int lineOffset, int caret, boolean browsing) {
            this.fingerprint = fingerprint;
            this.anchor = anchor;
            this.lineOffset = lineOffset;
            this.caret = caret;
            this.browsing = browsing;
        }
    }
    private DraftPosition pendingPosition;
    private boolean restoredBrowsing;
    private int drawnDirection;

    private static byte[] fingerprint(CharSequence value) {
        if (value == null || value.length() == 0) return null;
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.toString().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            return null;
        }
    }

    void remember(String key, CharSequence savedText) {
        if (!MessageOption.COMPOSER_REMEMBER_POSITION.enabled()) {
            draftPositions.clear();
            return;
        }
        if (TextUtils.isEmpty(savedText) || !TextUtils.equals(savedText, editor.getText())) {
            draftPositions.remove(key);
            return;
        }
        if (pendingPosition != null) return;
        Layout layout = editor.getLayout();
        if (layout == null || visibleHeight() <= 0 || !editor.isLaidOut()) return;
        int selection = editor.getSelectionStart();
        if (selection < 0 || selection != editor.getSelectionEnd()) {
            draftPositions.remove(key);
            return;
        }
        int y = clamp(editor.getScrollY());
        int line = layout.getLineForVertical(y);
        byte[] digest = fingerprint(savedText);
        if (digest != null) draftPositions.put(key, new DraftPosition(digest, layout.getLineStart(line),
                y - layout.getLineTop(line), selection, browsing || restoredBrowsing));
    }

    void restore(String key) {
        cancel();
        if (!MessageOption.COMPOSER_REMEMBER_POSITION.enabled()) {
            draftPositions.clear();
            return;
        }
        DraftPosition saved = draftPositions.get(key);
        if (saved == null) return;
        if (!Arrays.equals(saved.fingerprint, fingerprint(editor.getText()))) {
            draftPositions.remove(key);
            return;
        }
        pendingPosition = saved;
        editor.invalidate();
    }

    private void applyPendingPosition() {
        DraftPosition saved = pendingPosition;
        if (saved == null) return;
        if (!MessageOption.COMPOSER_REMEMBER_POSITION.enabled()) {
            pendingPosition = null;
            return;
        }
        Layout layout = editor.getLayout();
        if (layout == null || visibleHeight() <= 0 || editor.isLayoutRequested()) return;
        pendingPosition = null;
        int length = editor.length();
        if (saved.anchor > length || saved.caret > length) return;
        int line = layout.getLineForOffset(saved.anchor);
        int y = layout.getLineTop(line) + Math.min(saved.lineOffset,
                Math.max(0, layout.getLineBottom(line) - layout.getLineTop(line) - 1));
        restoredBrowsing = saved.browsing;
        if (editor.getSelectionStart() != saved.caret || editor.getSelectionEnd() != saved.caret) {
            editor.setSelection(saved.caret);
        }
        scroll(y);
    }


    OriGramComposerScroll(EditText editor, ChatActivityEnterView host, Theme.ResourcesProvider provider) {
        this(editor, host, provider, () -> host.messageEditText == editor, host::getSendButtonInternal, false);
    }

    OriGramComposerScroll(EditText editor, FrameLayout host, Theme.ResourcesProvider provider,
                          java.util.function.BooleanSupplier isCurrentEditor,
                          java.util.function.Supplier<View> sendButton, boolean preview) {
        this.editor = editor;
        this.host = host;
        this.isCurrentEditor = isCurrentEditor;
        this.sendButton = sendButton;
        this.preview = preview;
        resourcesProvider = provider;
        slop = ViewConfiguration.get(editor.getContext()).getScaledTouchSlop();
        minSpeed = AndroidUtilities.dp(270);
        maxSpeed = AndroidUtilities.dp(11500);
    }

    private boolean inertia() { return MessageOption.COMPOSER_INERTIA.enabled(); }
    private boolean keepCaret() { return MessageOption.COMPOSER_KEEP_CARET.enabled(); }
    private boolean arrowEnabled() { return MessageOption.COMPOSER_CURSOR_ARROW.enabled(); }
    boolean hitsPreviewArrow(MotionEvent event) {
        return preview && ChatActivityEnterView.hitsOriGramPreviewView(arrow, event);
    }
    private boolean active() { return attached && isCurrentEditor.getAsBoolean(); }
    boolean suppressReveal() { return active() && (browsing && (inertia() || keepCaret()) || restoredBrowsing && MessageOption.COMPOSER_REMEMBER_POSITION.enabled()); }

    void attach() {
        if (attached) return;
        attached = true;
        editor.addTextChangedListener(this);
        observer = editor.getViewTreeObserver();
        observer.addOnPreDrawListener(preDraw);
        editor.post(installArrow);
    }

    void detach() {
        attached = false;
        cancel();
        editor.removeCallbacks(installArrow);
        editor.removeTextChangedListener(this);
        if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(preDraw);
        observer = null;
        if (arrow != null) {
            final Arrow oldArrow = arrow;
            arrow = null;
            oldArrow.animate().cancel();
            oldArrow.setEnabled(false);
            oldArrow.setVisibility(View.INVISIBLE);
            // The editor is a descendant of host. Its detach callback can run
            // while host is dispatching detach to its direct children, including
            // this arrow. Removing it synchronously invalidates that traversal.
            AndroidUtilities.runOnUIThread(() -> {
                if (oldArrow.getParent() == host) host.removeView(oldArrow);
            });
        }
        direction = drawnDirection = 0;
    }

    private final Runnable installArrow = this::installArrowNow;

    private void installArrowNow() {
        if (!active() || arrow != null || !arrowEnabled()) return;
        arrow = new Arrow();
        arrow.setVisibility(View.INVISIBLE);
        arrow.setAlpha(0f);
        arrow.setClickable(true);
        arrow.setFocusable(false);
        arrow.setEnabled(false);
        arrow.setContentDescription("ru".equals(OriGramSettingsStrings.language()) ? "К курсору" : "Return to cursor");
        arrow.setOnClickListener(v -> returnToCursor());
        host.addView(arrow, new FrameLayout.LayoutParams(AndroidUtilities.dp(36), AndroidUtilities.dp(42), Gravity.TOP | Gravity.LEFT));
    }

    private int visibleHeight() {
        return Math.max(0, editor.getHeight() - editor.getTotalPaddingTop() - editor.getTotalPaddingBottom());
    }

    private int maxScroll() {
        Layout layout = editor.getLayout();
        return layout == null ? 0 : Math.max(0, layout.getHeight() - visibleHeight());
    }

    private int clamp(int y) { return Math.max(0, Math.min(maxScroll(), y)); }
    private void scroll(int y) { editor.scrollTo(editor.getScrollX(), clamp(y)); }

    private void recycleTracker() {
        if (tracker != null) tracker.recycle();
        tracker = null;
        pointer = -1;
    }

    private void stopMotion() {
        editor.removeCallbacks(frame);
        if (scroller != null) scroller.forceFinished(true);
        flinging = false;
        if (jump != null) {
            jump.cancel();
            jump = null;
        }
    }

    void cancel() {
        stopMotion();
        recycleTracker();
        browsing = dragging = moved = restoredBrowsing = false;
        pendingPosition = null;
        caret = -1;
    }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { cancel(); }
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    @Override public void afterTextChanged(Editable s) {}

    void beforeTouch(MotionEvent event) {
        if (!active()) return;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            cancel();
            if ((!inertia() && !keepCaret()) || maxScroll() == 0 || event.getPointerCount() != 1
                    || editor.getSelectionStart() < 0 || editor.getSelectionStart() != editor.getSelectionEnd()) return;
            caret = editor.getSelectionStart();
            pointer = event.getPointerId(0);
            startScroll = editor.getScrollY();
            releaseScroll = startScroll;
            downX = event.getX();
            downY = lastY = event.getY();
            lastMove = 0;
            tracker = VelocityTracker.obtain();
            tracker.addMovement(event);
        } else if (event.getActionMasked() == MotionEvent.ACTION_UP && tracker != null) {
            releaseScroll = editor.getScrollY();
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE && tracker != null && event.getPointerCount() == 1) {
            float dy = Math.abs(event.getY() - downY);
            float dx = Math.abs(event.getX() - downX);
            // Do not steal long-press selection or gestures starting on selection handles.
            if (!dragging && event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
                recycleTracker();
            } else if (dy > slop && dy > dx * 1.2f && editor.getSelectionStart() == editor.getSelectionEnd()) {
                dragging = browsing = true;
            }
        }
    }

    void afterTouch(MotionEvent event, boolean handled) {
        if (!active() || tracker == null) return;
        if (!handled || (!inertia() && !keepCaret()) || event.getPointerCount() != 1
                || event.getPointerId(0) != pointer || editor.getSelectionStart() != editor.getSelectionEnd()) {
            cancel();
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                tracker.addMovement(event);
                if (Math.abs(event.getY() - lastY) >= AndroidUtilities.dp(1.5f)) {
                    lastMove = event.getEventTime();
                    lastY = event.getY();
                }
                moved |= Math.abs(editor.getScrollY() - startScroll) >= AndroidUtilities.dp(7);
                if (dragging) preserveCaret(editor.getScrollY());
                break;
            case MotionEvent.ACTION_UP:
                tracker.addMovement(event);
                int speed = 0;
                if (dragging && moved && inertia() && lastMove != 0 && event.getEventTime() - lastMove <= 105
                        && Math.abs(event.getY() - downY) > Math.abs(event.getX() - downX) * 1.2f) {
                    tracker.computeCurrentVelocity(1000, maxSpeed);
                    int measured = Math.round(-tracker.getYVelocity(pointer));
                    if (Math.abs(measured) >= minSpeed) speed = measured;
                }
                recycleTracker();
                if (dragging) {
                    preserveCaret(releaseScroll);
                    dragging = false;
                    if (speed != 0 && startFling(speed)) return;
                    settleCaret();
                } else {
                    browsing = false;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                cancel();
                break;
        }
    }

    private void preserveCaret(int y) {
        if (caret >= 0 && caret <= editor.length() && editor.getSelectionStart() == editor.getSelectionEnd()) {
            if (editor.getSelectionStart() != caret) editor.setSelection(caret);
            scroll(y);
        }
    }

    private boolean startFling(int speed) {
        int limit = maxScroll();
        if (limit == 0 || (editor.getScrollY() <= 0 && speed < 0)
                || (editor.getScrollY() >= limit && speed > 0)) return false;
        if (scroller == null) scroller = new OverScroller(editor.getContext());
        scroller.fling(0, clamp(editor.getScrollY()), 0, speed, 0, 0, 0, limit);
        flinging = true;
        editor.postOnAnimation(frame);
        return true;
    }

    private final Runnable frame = new Runnable() {
        @Override public void run() {
            if (!active() || !inertia() || !editor.isShown() || maxScroll() == 0 || !flinging) {
                cancel();
                return;
            }
            if (scroller.computeScrollOffset()) scroll(scroller.getCurrY());
            if (scroller.isFinished()) {
                flinging = false;
                settleCaret();
            } else {
                editor.postOnAnimation(this);
            }
        }
    };

    private void settleCaret() {
        if (!inertia() || keepCaret() || !browsing) return;
        Layout layout = editor.getLayout();
        if (layout == null || visibleHeight() == 0 || editor.getSelectionStart() != editor.getSelectionEnd()) {
            browsing = false;
            return;
        }
        int y = editor.getScrollY();
        int line = layout.getLineForVertical(y + visibleHeight() / 2);
        float x = editor.getScrollX() + Math.max(0, editor.getWidth() - editor.getTotalPaddingLeft() - editor.getTotalPaddingRight()) / 2f;
        int offset = Math.max(0, Math.min(editor.length(), layout.getOffsetForHorizontal(line, x)));
        editor.setSelection(offset);
        scroll(y);
        browsing = false;
    }

    private boolean onPreDraw() {
        if (!active()) return true;
        if (!MessageOption.COMPOSER_REMEMBER_POSITION.enabled()) {
            if (!preview && !draftPositions.isEmpty()) draftPositions.clear();
            restoredBrowsing = false;
        }
        if ((!inertia() && flinging) || (!inertia() && !keepCaret() && browsing)) cancel();
        if (arrow == null && arrowEnabled()) {
            editor.removeCallbacks(installArrow);
            editor.post(installArrow);
        }
        applyPendingPosition();
        updateArrow();
        return true;
    }

    void optionsChanged() {
        cancel();
        editor.invalidate();
        host.invalidate();
    }

    private void updateArrow() {
        if (arrow == null) return;
        int next = 0;
        Layout layout = editor.getLayout();
        if (arrowEnabled() && editor.isShown() && layout != null && maxScroll() > 0 && visibleHeight() > 0
                && editor.getSelectionStart() >= 0 && editor.getSelectionStart() == editor.getSelectionEnd()) {
            int line = layout.getLineForOffset(Math.min(editor.length(), editor.getSelectionStart()));
            if (layout.getLineBottom(line) <= editor.getScrollY()) next = -1;
            else if (layout.getLineTop(line) >= editor.getScrollY() + visibleHeight()) next = 1;
        }
        if (next != 0) {
            View send = sendButton.get();
            int w = arrow.getLayoutParams().width, h = arrow.getLayoutParams().height;
            int x = host.getWidth() - AndroidUtilities.dp(22) - w / 2;
            int y = host.getHeight() - h - AndroidUtilities.dp(48);
            if (send != null && send.isShown() && send.getHeight() > 0) {
                host.getLocationOnScreen(hostPosition);
                send.getLocationOnScreen(buttonPosition);
                y = buttonPosition[1] - hostPosition[1] - h - AndroidUtilities.dp(11);
            }
            arrow.setTranslationX(Math.max(0, Math.min(host.getWidth() - w, x)));
            arrow.setTranslationY(Math.max(0, Math.min(host.getHeight() - h, y)));
        }
        if (next == direction) return;
        int old = direction;
        direction = next;
        if (next != 0) drawnDirection = next;
        arrow.invalidate();
        if (old != 0 && next != 0) return;
        arrow.animate().cancel();
        arrow.setEnabled(next != 0);
        if (!OriGramPressMotion.canAnimate(host)) {
            arrow.setAlpha(next != 0 ? .88f : 0f);
            arrow.setVisibility(next != 0 ? View.VISIBLE : View.INVISIBLE);
            return;
        }
        if (next != 0) {
            arrow.setVisibility(View.VISIBLE);
            arrow.animate().alpha(.88f).setDuration(180).withEndAction(null).start();
        } else {
            arrow.animate().alpha(0f).setDuration(160).withEndAction(() -> {
                if (arrow != null && direction == 0) arrow.setVisibility(View.INVISIBLE);
            }).start();
        }
    }

    private void returnToCursor() {
        cancel();
        Layout layout = editor.getLayout();
        int index = editor.getSelectionStart();
        if (!active() || layout == null || index < 0 || index > editor.length()) return;
        int line = layout.getLineForOffset(index);
        int target = clamp((layout.getLineTop(line) + layout.getLineBottom(line) - visibleHeight()) / 2);
        int distance = target - editor.getScrollY();
        int maxTail = AndroidUtilities.dp(24);
        int tail = Math.max(-maxTail, Math.min(maxTail, distance));
        scroll(target - tail);
        if (tail == 0 || (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            scroll(target);
            return;
        }
        jump = ValueAnimator.ofInt(target - tail, target);
        jump.setDuration(115);
        jump.setInterpolator(new DecelerateInterpolator());
        jump.addUpdateListener(a -> {
            if (active() && arrowEnabled() && editor.getSelectionStart() == index) scroll((Integer) a.getAnimatedValue());
            else a.cancel();
        });
        jump.start();
    }

    private final class Arrow extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        Arrow() {
            super(editor.getContext());
            ink.setStrokeWidth(AndroidUtilities.dp(2));
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (drawnDirection == 0) return;
            ink.setColor(Theme.getColor(Theme.key_chat_messagePanelCursor, resourcesProvider));
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float wing = AndroidUtilities.dp(5), tip = AndroidUtilities.dp(3) * drawnDirection;
            canvas.drawLine(x - wing, y - tip, x, y + tip, ink);
            canvas.drawLine(x, y + tip, x + wing, y - tip, ink);
        }
    }
}
