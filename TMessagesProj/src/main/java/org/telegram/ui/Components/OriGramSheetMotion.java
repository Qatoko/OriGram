package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import androidx.core.widget.NestedScrollView;
import org.telegram.messenger.AndroidUtilities;

/** Shared motion for OriGram's opt-in sheets. Ordinary Telegram sheets are unchanged. */
public final class OriGramSheetMotion {
    private OriGramSheetMotion() {}

    public static final int HEIGHT_DURATION = 240;
    public static final int NATIVE_SHEET_CORNER_DP = 24;
    private static final float BACK_TRAVEL = .65f;
    private static final int BACK_CLOSE_DURATION = 240;

    /** Normalized travel for every sheet. Keep part of the panel visible until
     * Android confirms the gesture; do not make a short panel move faster. */
    private static float backTravel(float progress) {
        return BACK_TRAVEL * clamp(progress, 0f, 1f);
    }

    /** Continue from the actual release position, using the same target as
     * the interactive motion. A fully open sheet keeps its normal duration. */
    public static int backCloseDuration(View panel, float targetY) {
        if (panel == null || !Float.isFinite(targetY)) return BACK_CLOSE_DURATION;
        float remaining = Math.max(0f, targetY - panel.getTranslationY());
        if (remaining <= .5f) return 0;
        float fraction = clamp(remaining / Math.max(1f, targetY), 0f, 1f);
        return Math.round(clamp(BACK_CLOSE_DURATION * fraction, 90f, BACK_CLOSE_DURATION));
    }

    private static int backReturnDuration(float distance) {
        return settleDuration(distance, 0f);
    }

    /** One system-back gesture owns the panel's vertical translation until
     * cancellation or commit. Neither the host screen nor the system's
     * horizontal page transition is moved along with it. */
    public static final class BackMotion {
        private static final java.util.WeakHashMap<View, java.lang.ref.WeakReference<BackMotion>> active =
                new java.util.WeakHashMap<>();
        // Value deliberately contains no View reference. Preserve the handle
        // through the normal closing animation without keeping a sheet alive.
        private static final java.util.WeakHashMap<View, ClosingHandle> closingHandles =
                new java.util.WeakHashMap<>();

        private static final class ClosingHandle {
            final float releaseY, endY, progress;
            ClosingHandle(float releaseY, float endY, float progress) {
                this.releaseY = releaseY;
                this.endY = endY;
                this.progress = progress;
            }
        }
        private final View panel;
        private float start;
        private final float end, restY;
        private final android.graphics.drawable.Drawable dim;
        private int dimStart;
        private final int restDim;
        private boolean openingTakeover;
        private final Runnable frame;
        private final java.util.function.BooleanSupplier commit;
        private ValueAnimator settle;
        private float progress, maximumProgress;
        private boolean finished, committed, consumeOnly;
        private boolean hintInitialized, lastHint;
        private int frameCount, slowCallbacks;
        private long totalCallbackNs, maxCallbackNs;
        private java.util.function.Consumer<Boolean> hint;
        private Runnable restored;

        /** Optional host cleanup when a cancelled gesture has settled. */
        public BackMotion withRestoredCallback(Runnable callback) {
            restored = callback;
            return this;
        }

        public BackMotion withDismissHint(java.util.function.Consumer<Boolean> hint) {
            this.hint = hint;
            hintInitialized = false;
            updateHint();
            return this;
        }

        private void updateHint() {
            if (consumeOnly || hintInitialized && lastHint == committed) return;
            hintInitialized = true;
            lastHint = committed;
            // A hint is a state change, not a per-frame animation.
            if (panel instanceof OriGramPreviewEditor.Panel) {
                ((OriGramPreviewEditor.Panel) panel).setBackDismissHint(committed);
            }
            if (hint != null) hint.accept(committed);
            panel.invalidate();
        }

        private BackMotion(View panel, float end, android.graphics.drawable.Drawable dim,
                           Runnable frame, java.util.function.BooleanSupplier commit) {
            this.panel = panel;
            this.start = this.restY = panel.getTranslationY();
            this.end = Math.max(start, end);
            this.dim = dim;
            this.dimStart = this.restDim = dim == null ? 0 : dim.getAlpha();
            this.frame = frame;
            this.commit = commit;
        }

        public static BackMotion begin(View panel, float end,
                                       android.graphics.drawable.Drawable dim,
                                       Runnable frame, java.util.function.BooleanSupplier commit) {
            if (panel == null || !panel.isAttachedToWindow() || !panel.isShown()
                    || panel.getHeight() <= 0 || !Float.isFinite(end)) return null;
            closingHandles.remove(panel);
            java.lang.ref.WeakReference<BackMotion> ref = active.get(panel);
            BackMotion old = ref == null ? null : ref.get();
            if (old != null) old.restoreNow();
            panel.animate().cancel();
            BackMotion motion = new BackMotion(panel, end, dim, frame, commit);
            active.put(panel, new java.lang.ref.WeakReference<>(motion));
            android.util.Log.d("OriGramBack", "panel motion begin: " + panel.getClass().getName()
                    + ", root=" + panel.getRootView().getClass().getName() + ", endY=" + motion.end);
            return motion;
        }

        /** The open animator has ended logically, but Back takes over from
         * its last visible frame. Cancellation returns to the fully open state,
         * not the half-open position at which the finger took control. */
        public BackMotion fromOpening(float visibleY, int visibleDim) {
            if (consumeOnly || finished || !Float.isFinite(visibleY)) return this;
            start = clamp(visibleY, restY, end);
            dimStart = Math.max(0, Math.min(255, visibleDim));
            openingTakeover = true;
            render(start, dimStart);
            return this;
        }

        private void render(float translation, int alpha) {
            if (Float.compare(panel.getTranslationY(), translation) != 0) panel.setTranslationY(translation);
            if (dim != null && dim.getAlpha() != alpha) dim.setAlpha(alpha);
            if (!(panel instanceof OriGramPreviewEditor.Panel)) panel.invalidate();
            if (frame != null) frame.run();
        }

        /** Reserve the whole gesture for an input surface. No panel movement,
         * no dismiss hint and no action if Android cancels the gesture. */
        public static BackMotion consume(View root, Runnable action) {
            if (root == null || !root.isAttachedToWindow() || !root.isShown()) return null;
            BackMotion motion = new BackMotion(root, root.getTranslationY(), null, null, () -> {
                action.run();
                return true;
            });
            motion.consumeOnly = true;
            return motion;
        }

        public void progress(float value) {
            if (finished) return;
            float next = clamp(value, 0f, 1f);
            if (consumeOnly) { progress = next; return; }
            if (Float.compare(next, progress) == 0) return;
            progress = next;
            final long startedNs = System.nanoTime();
            if (maximumProgress == 0f && progress > 0f) {
                android.util.Log.d("OriGramBack", "panel motion first nonzero progress=" + progress);
            }
            maximumProgress = Math.max(maximumProgress, progress);
            // Keep the handle visible until Android confirms the dismissal.
            float travel = backTravel(progress);
            render(start + (end - start) * travel, Math.round(dimStart * (1f - travel)));
            final long elapsed = System.nanoTime() - startedNs;
            frameCount++;
            totalCallbackNs += elapsed;
            maxCallbackNs = Math.max(maxCallbackNs, elapsed);
            if (elapsed > 8_333_333L) slowCallbacks++;
        }

        private void logFrameWork(String result) {
            if (consumeOnly || frameCount == 0) return;
            android.util.Log.d("OriGramBack", "motion work " + result + ", samples=" + frameCount
                    + ", avgUs=" + totalCallbackNs / frameCount / 1000L
                    + ", maxUs=" + maxCallbackNs / 1000L + ", over8ms=" + slowCallbacks);
        }

        private void forget() {
            java.lang.ref.WeakReference<BackMotion> ref = active.get(panel);
            if (ref != null && ref.get() == this) active.remove(panel);
            finished = true;
        }

        private void restoreNow() {
            if (finished) return;
            ValueAnimator previous = settle;
            settle = null;
            if (previous != null) previous.cancel();
            committed = false;
            if (openingTakeover) {
                progress = 0f;
                render(restY, restDim);
            } else {
                progress(0f);
            }
            updateHint();
            logFrameWork("restored");
            forget();
            if (restored != null) restored.run();
        }

        public void cancel() {
            if (finished || settle != null) return;
            android.util.Log.d("OriGramBack", "panel motion cancelled, maxProgress=" + maximumProgress);
            if (consumeOnly || !panel.isAttachedToWindow() || !openingTakeover && progress <= .001f) {
                restoreNow();
                return;
            }
            final float releaseY = panel.getTranslationY(), releaseProgress = progress;
            final int releaseDim = dim == null ? 0 : dim.getAlpha();
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            settle = animator;
            animator.setDuration(backReturnDuration(Math.abs(releaseY - restY)));
            animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animator.addUpdateListener(a -> {
                float f = (Float) a.getAnimatedValue();
                if (openingTakeover) {
                    progress = releaseProgress * (1f - f);
                    render(releaseY + (restY - releaseY) * f, Math.round(releaseDim + (restDim - releaseDim) * f));
                } else {
                    progress(releaseProgress * (1f - f));
                }
            });
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (settle == animator) {
                        settle = null;
                        restoreNow();
                    }
                }
            });
            animator.start();
        }

        public void invoke() {
            if (finished) return;
            android.util.Log.d("OriGramBack", "panel motion invoked, maxProgress=" + maximumProgress
                    + ", translationY=" + panel.getTranslationY());
            // Keep the actual release offset. The normal dismissal continues
            // from it, including its listeners and confirmation rules.
            committed = true;
            updateHint();
            if (commit.getAsBoolean()) {
                if (!consumeOnly) {
                    closingHandles.put(panel, new ClosingHandle(panel.getTranslationY(), end, progress));
                    panel.invalidate();
                }
                logFrameWork("committed");
                forget();
            } else {
                committed = false;
                updateHint();
                cancel();
            }
        }
    }

    // Some OEMs deliver the Activity callback while a dialog window is on
    // top. Keep a window-scoped route so that callback still reaches the
    // visible panel instead of starting navigation on the screen beneath it.
    private static final java.util.ArrayList<WindowBackRoute> windowBackRoutes = new java.util.ArrayList<>();

    private static final class WindowBackRoute {
        final android.view.Window window;
        final android.app.Activity owner;
        final java.util.function.Supplier<BackMotion> begin;
        final Runnable fallback;

        WindowBackRoute(android.view.Window window, java.util.function.Supplier<BackMotion> begin,
                        Runnable fallback) {
            this(window, null, begin, fallback);
        }

        WindowBackRoute(android.view.Window window, android.app.Activity owner,
                        java.util.function.Supplier<BackMotion> begin, Runnable fallback) {
            this.window = window;
            this.owner = owner;
            this.begin = begin;
            this.fallback = fallback;
        }
    }

    private static WindowBackRoute activityWindowRoute(android.app.Activity activity) {
        if (activity == null) return null;
        for (int i = windowBackRoutes.size() - 1; i >= 0; i--) {
            WindowBackRoute route = windowBackRoutes.get(i);
            View decor = route.window.peekDecorView();
            if (decor != null && decor.isAttachedToWindow() && decor.isShown()
                    && (route.owner == activity || AndroidUtilities.findActivity(decor.getContext()) == activity
                    || AndroidUtilities.findActivity(route.window.getContext()) == activity)) {
                return route;
            }
        }
        // Some dialogs are constructed with a themed context that cannot be
        // unwrapped to the Activity. LaunchActivity also tracks shown dialogs.
        if (activity instanceof org.telegram.ui.LaunchActivity) {
            org.telegram.ui.LaunchActivity launch = (org.telegram.ui.LaunchActivity) activity;
            for (int i = launch.visibleDialogs.size() - 1; i >= 0; i--) {
                android.app.Dialog dialog = launch.visibleDialogs.get(i);
                if (!dialog.isShowing()) continue;
                if (dialog instanceof org.telegram.ui.ActionBar.BottomSheet) {
                    org.telegram.ui.ActionBar.BottomSheet sheet = (org.telegram.ui.ActionBar.BottomSheet) dialog;
                    if (sheet.supportsOriGramPredictiveBack())
                        return new WindowBackRoute(sheet.getWindow(), sheet::createOriGramBackMotion, sheet::onBackPressed);
                } else if (dialog instanceof ChatAttachAlert) {
                    ChatAttachAlert sheet = (ChatAttachAlert) dialog;
                    if (sheet.supportsOriGramAttachmentBack())
                        return new WindowBackRoute(sheet.getWindow(), sheet::createOriGramBackMotion, sheet::onBackPressed);
                }
                // Do not navigate an underlying branded sheet through a native dialog.
                break;
            }
        }
        return null;
    }

    /** An attached modal uses the Activity's existing animation callback.
     * Register only a route, not a second platform callback on the same window,
     * so root-screen navigation cannot claim the gesture before the panel. */
    public static Runnable registerAttachedActivityBack(android.app.Activity activity,
            java.util.function.Supplier<BackMotion> begin, Runnable fallback) {
        if (android.os.Build.VERSION.SDK_INT < 34 || activity == null
                || activity.getWindow() == null) return () -> {};
        WindowBackRoute route = new WindowBackRoute(activity.getWindow(), activity, begin, fallback);
        windowBackRoutes.add(route);
        return () -> windowBackRoutes.remove(route);
    }

    public static boolean hasWindowBackRoute(android.app.Activity activity) {
        return activityWindowRoute(activity) != null;
    }

    public static BackMotion beginWindowBack(android.app.Activity activity) {
        WindowBackRoute route = activityWindowRoute(activity);
        if (route == null) return null;
        android.util.Log.d("OriGramBack", "activity route begin, dialogFlags=0x"
                + Integer.toHexString(route.window.getAttributes().flags)
                + ", dialogFocus=" + route.window.getDecorView().hasWindowFocus());
        BackMotion motion = route.begin.get();
        if (motion != null) return motion;
        // A gesture begun while a menu or an opening animation owns Back
        // must not acquire a different panel halfway through its progress.
        View decor = route.window.peekDecorView();
        return BackMotion.consume(decor, () -> {
            WindowBackRoute current = activityWindowRoute(activity);
            if (current != null && current.window == route.window) route.fallback.run();
        });
    }

    public static boolean invokeWindowBack(android.app.Activity activity) {
        WindowBackRoute route = activityWindowRoute(activity);
        if (route == null) return false;
        android.util.Log.d("OriGramBack", "activity route invoke fallback");
        route.fallback.run();
        return true;
    }

    /** Dialog windows have a separate Android back dispatcher. Use the same
     * motion as attached panels, falling back to ordinary back for menus,
     * keyboards and older Android versions. The returned cleanup is paired
     * with the window's onStop. */
    public static Runnable registerPredictiveBack(android.view.Window window,
            java.util.function.Supplier<BackMotion> begin, Runnable fallback) {
        return registerPredictiveBack(window, null, begin, fallback);
    }

    /** Explicit Activity owner for overlay windows whose themed context or
     * focus state cannot reliably identify the Activity dispatcher. */
    public static Runnable registerPredictiveBack(android.view.Window window, android.app.Activity owner,
            java.util.function.Supplier<BackMotion> begin, Runnable fallback) {
        if (android.os.Build.VERSION.SDK_INT < 34 || window == null) return () -> {};
        WindowBackRoute route = new WindowBackRoute(window, owner, begin, fallback);
        windowBackRoutes.add(route);
        Runnable cleanup = PredictiveBackApi34.register(window, begin, fallback);
        return () -> {
            windowBackRoutes.remove(route);
            cleanup.run();
        };
    }

    @androidx.annotation.RequiresApi(34)
    private static final class PredictiveBackApi34 {
        static Runnable register(android.view.Window window,
                java.util.function.Supplier<BackMotion> begin, Runnable fallback) {
            // Register on the dialog window itself, including before ViewRoot
            // attachment, then reassert after attachment and window focus.
            final View decor = window.getDecorView();
            final class Registration implements android.window.OnBackAnimationCallback,
                    View.OnAttachStateChangeListener, android.view.ViewTreeObserver.OnWindowFocusChangeListener {
                private android.window.OnBackInvokedDispatcher dispatcher;
                private android.view.ViewTreeObserver observer;
                private BackMotion motion;
                private boolean disposed, loggedProgress, gestureStarted;
                private int progressFrames;
                private float maxProgress, lastProgress, maxTravel, maxFingerTravel, startTouchX;
                private long lastProgressLog;
                private int registeredPriority = Integer.MIN_VALUE;
                private final Runnable connect = this::connect;

                private void connect() {
                    if (disposed) return;
                    android.window.OnBackInvokedDispatcher next = window.getOnBackInvokedDispatcher();
                    if (next == null && decor.isAttachedToWindow()) next = decor.findOnBackInvokedDispatcher();
                    if (next == null) return;
                    final int flags = window.getAttributes().flags;
                    // A focusable non-input dialog is placed above the IME. It must
                    // receive Back before the IME's callback from the screen below.
                    final boolean aboveIme = (flags & android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM) != 0
                            && (flags & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0;
                    final int priority = aboveIme ? android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY
                            : android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT;
                    if (dispatcher != null) dispatcher.unregisterOnBackInvokedCallback(this);
                    dispatcher = next;
                    registeredPriority = priority;
                    dispatcher.registerOnBackInvokedCallback(priority, this);
                    android.util.Log.d("OriGramBack", "dialog callback registered, focus=" + decor.hasWindowFocus()
                            + ", priority=" + priority + ", floating=" + window.isFloating());
                }

                private void watchFocus() {
                    if (observer != null && observer.isAlive())
                        observer.removeOnWindowFocusChangeListener(this);
                    observer = decor.getViewTreeObserver();
                    observer.addOnWindowFocusChangeListener(this);
                }

                @Override public void onViewAttachedToWindow(View view) {
                    watchFocus();
                    connect();
                    decor.removeCallbacks(connect);
                    decor.post(connect);
                }

                @Override public void onViewDetachedFromWindow(View view) {
                    disconnect();
                }

                @Override public void onWindowFocusChanged(boolean hasFocus) {
                    if (hasFocus && !disposed && motion == null) {
                        decor.removeCallbacks(connect);
                        decor.post(connect);
                    }
                }

                @Override public void onBackStarted(android.window.BackEvent event) {
                    if (motion != null) motion.restoreNow();
                    gestureStarted = true;
                    loggedProgress = false;
                    progressFrames = 0;
                    maxProgress = lastProgress = maxTravel = maxFingerTravel = 0f;
                    startTouchX = event.getTouchX();
                    lastProgressLog = 0;
                    motion = begin.get();
                    android.util.Log.d("OriGramBack", "dialog back started, motion=" + (motion != null)
                            + (motion == null ? "" : ", panel=" + motion.panel.getClass().getName()
                            + ", startY=" + motion.start + ", endY=" + motion.end + ", height=" + motion.panel.getHeight()));
                    if (motion != null) motion.progress(event.getProgress());
                }

                @Override public void onBackProgressed(android.window.BackEvent event) {
                    // Some devices deliver progress before start. Initialize once,
                    // but do not switch a local/fallback gesture into panel motion.
                    if (!gestureStarted) onBackStarted(event);
                    progressFrames++;
                    lastProgress = event.getProgress();
                    maxProgress = Math.max(maxProgress, lastProgress);
                    maxFingerTravel = Math.max(maxFingerTravel, Math.abs(event.getTouchX() - startTouchX));
                    if (motion != null) {
                        motion.progress(lastProgress);
                        maxTravel = Math.max(maxTravel, Math.abs(motion.panel.getTranslationY() - motion.start));
                    }
                    final long now = android.os.SystemClock.uptimeMillis();
                    if (!loggedProgress || now - lastProgressLog >= 250) {
                        loggedProgress = true;
                        lastProgressLog = now;
                        android.util.Log.d("OriGramBack", "dialog back progress=" + lastProgress
                                + ", frames=" + progressFrames + ", fingerPx=" + maxFingerTravel
                                + ", panelY=" + (motion == null ? "none" : motion.panel.getTranslationY())
                                + ", expectedY=" + (motion == null ? "none" : motion.start + (motion.end - motion.start) * backTravel(lastProgress)));
                    }
                }

                @Override public void onBackCancelled() {
                    if (motion != null) motion.cancel();
                    motion = null;
                    gestureStarted = false;
                    logGestureResult("cancelled");
                }

                @Override public void onBackInvoked() {
                    BackMotion old = motion;
                    motion = null;
                    gestureStarted = false;
                    logGestureResult("invoked, motion=" + (old != null));
                    if (old != null) old.invoke();
                    else fallback.run();
                }

                private void logGestureResult(String result) {
                    android.util.Log.d("OriGramBack", "dialog back " + result + ", frames=" + progressFrames
                            + ", maxProgress=" + maxProgress + ", lastProgress=" + lastProgress
                            + ", maxFingerPx=" + maxFingerTravel + ", maxPanelTravelPx=" + maxTravel
                            + ", priority=" + registeredPriority);
                }

                private void disconnect() {
                    decor.removeCallbacks(connect);
                    if (motion != null) motion.restoreNow();
                    motion = null;
                    gestureStarted = false;
                    if (dispatcher != null) {
                        dispatcher.unregisterOnBackInvokedCallback(this);
                        dispatcher = null;
                    }
                    if (observer != null && observer.isAlive())
                        observer.removeOnWindowFocusChangeListener(this);
                    observer = null;
                }

                void dispose() {
                    disposed = true;
                    decor.removeOnAttachStateChangeListener(this);
                    disconnect();
                }
            }
            Registration registration = new Registration();
            decor.addOnAttachStateChangeListener(registration);
            if (decor.isAttachedToWindow()) registration.onViewAttachedToWindow(decor);
            else registration.connect();
            return registration::dispose;
        }
    }

    /** Handle feedback for standalone preview panels, including system Back. */
    public static void drawPanelHandle(Canvas canvas, Paint paint, View panel, float center, float top,
                                       int normalColor, int accentColor) {
        if (drawPredictiveHandle(canvas, paint, panel, center, top, normalColor, accentColor, 96)) return;
        float fraction = panel instanceof OriGramPreviewEditor.Panel
                ? ((OriGramPreviewEditor.Panel) panel).getDragDismissFraction() : 0f;
        int color = androidx.core.graphics.ColorUtils.blendARGB(normalColor, accentColor, fraction);
        drawHandle(canvas, paint, center, top, color, Math.round(96 + 159 * fraction));
    }

    /** During system Back, show progress without predicting the system's decision. */
    public static boolean drawPredictiveHandle(Canvas canvas, Paint paint, View panel, float center, float top,
                                               int normalColor, int accentColor, int baseAlpha) {
        java.lang.ref.WeakReference<BackMotion> ref = BackMotion.active.get(panel);
        BackMotion motion = ref == null ? null : ref.get();
        final float p;
        final boolean committed;
        if (motion != null && !motion.finished) {
            p = motion.progress;
            committed = motion.committed;
        } else {
            BackMotion.ClosingHandle close = BackMotion.closingHandles.get(panel);
            if (close == null) return false;
            float y = panel.getTranslationY();
            if (!panel.isAttachedToWindow() || y < close.releaseY - 1f || y >= close.endY - .5f) {
                BackMotion.closingHandles.remove(panel);
                return false;
            }
            float remaining = clamp((close.endY - y) / Math.max(1f, close.endY - close.releaseY), 0f, 1f);
            p = close.progress * remaining;
            committed = true;
        }
        int color = committed ? accentColor : normalColor;
        int alpha = committed ? 255 : Math.round(baseAlpha + (255 - baseAlpha) * p * .75f);
        float half = AndroidUtilities.dpf2(16f + 24f * p);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(alpha);
        float radius = AndroidUtilities.dpf2(2f);
        canvas.drawRoundRect(center - half, top, center + half, top + AndroidUtilities.dp(4), radius, radius, paint);
        return true;
    }

    public static boolean isImeVisible(View view, boolean fallback) {
        if (android.os.Build.VERSION.SDK_INT >= 30 && view != null) {
            android.view.WindowInsets insets = view.getRootWindowInsets();
            if (insets != null) return insets.isVisible(android.view.WindowInsets.Type.ime());
        }
        return fallback;
    }

    public static void drawHandle(Canvas canvas, Paint paint, float center, float top, int color, int alpha) {
        final int half = AndroidUtilities.dp(16);
        final int radius = AndroidUtilities.dp(2);
        paint.setColor(color);
        paint.setAlpha(alpha);
        canvas.drawRoundRect(center - half, top, center + half, top + AndroidUtilities.dp(4), radius, radius, paint);
    }

    /** A lightweight opaque-surface highlight, no backdrop capture or blur. */
    public static final class TopRim {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float oldWidth = -1f, oldRadius = -1f;
        private int oldColor;
        private boolean oldNativeShape;

        // sheet_shadow_round.9.png has a fixed 24 dp corner on its body,
        // outside the nine-patch's shadow padding. Attach sheets use the
        // same curve with a radius animated towards zero at full height.
        public void drawNativeSheet(Canvas canvas, float left, float top, float right, int surfaceColor) {
            draw(canvas, left, top, right, AndroidUtilities.dpf2(NATIVE_SHEET_CORNER_DP), surfaceColor, 1f, true);
        }

        public void draw(Canvas canvas, float left, float top, float right,
                         float radius, int surfaceColor, float opacity) {
            draw(canvas, left, top, right, radius, surfaceColor, opacity, true);
        }

        private void draw(Canvas canvas, float left, float top, float right,
                          float radius, int surfaceColor, float opacity, boolean nativeShape) {
            if (opacity <= .001f || right <= left) return;
            final float stroke = Math.max(1f, AndroidUtilities.dpf2(.65f));
            final float width = right - left;
            final float r = Math.max(stroke, Math.min(radius, width / 2f));
            final float fade = nativeShape ? r + AndroidUtilities.dp(12) : Math.max(r + stroke, AndroidUtilities.dp(28));
            final boolean light = androidx.core.graphics.ColorUtils.calculateLuminance(surfaceColor | 0xff000000) > .55;
            final int edge = light ? 0x30000000 : 0x40ffffff;
            if (width != oldWidth || r != oldRadius || edge != oldColor || nativeShape != oldNativeShape) {
                oldWidth = width;
                oldRadius = r;
                oldColor = edge;
                oldNativeShape = nativeShape;
                final float half = stroke / 2f;
                path.rewind();
                path.moveTo(half, fade);
                path.lineTo(half, r);
                if (nativeShape) {
                    // Follow the broader rounded nine-patch, rather than the
                    // tighter quadratic curve used by the attachment chrome.
                    final float k = (r - half) * .5f;
                    path.cubicTo(half, r - k, r - k, half, r, half);
                    path.lineTo(width - r, half);
                    path.cubicTo(width - r + k, half, width - half, r - k, width - half, r);
                } else {
                    path.quadTo(half, half, r, half);
                    path.lineTo(width - r, half);
                    path.quadTo(width - half, half, width - half, r);
                }
                path.lineTo(width - half, fade);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setShader(new LinearGradient(0f, 0f, 0f, fade,
                        new int[]{edge, (edge & 0x00ffffff) | (Color.alpha(edge) / 2 << 24), edge & 0x00ffffff},
                        new float[]{0f, .43f, 1f}, Shader.TileMode.CLAMP));
            }
            paint.setAlpha(Math.round(255f * Math.min(1f, opacity)));
            canvas.save();
            canvas.translate(left, top);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Project a short, bounded deceleration in the direction of the finger. */
    public static float projectedTravel(float velocity) {
        if (Math.abs(velocity) < AndroidUtilities.dp(180)) return 0f;
        return clamp(velocity * 0.13f, -AndroidUtilities.dp(320), AndroidUtilities.dp(320));
    }

    /** Attachment panels travel freely between the two real height limits.
     * A decisive flick reaches the corresponding end even on tall screens. */
    public static float attachmentTravel(float velocity, float range) {
        final float speed = Math.abs(velocity);
        if (speed < AndroidUtilities.dp(100) || range <= 0f) return 0f;
        if (speed >= AndroidUtilities.dp(1650)) return Math.signum(velocity) * range;
        return Math.signum(velocity) * Math.min(range,
                speed * .23f + speed * speed / Math.max(1f, AndroidUtilities.dp(6500)));
    }

    public static int attachmentFlingDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        final float speed = Math.max(AndroidUtilities.dp(220), Math.abs(velocity));
        // A longer, gentler coast; avoid the abrupt 280 ms ceiling.
        return Math.round(clamp(2500f * distance / speed, 180f, 680f));
    }

    /** Locate the innermost scrolling surface under a sheet-body gesture. */
    public static View scrollTargetAt(View view, float rawX, float rawY) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        if (rawX < location[0] || rawY < location[1]
                || rawX >= location[0] + view.getWidth()
                || rawY >= location[1] + view.getHeight()) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View target = scrollTargetAt(group.getChildAt(i), rawX, rawY);
                if (target != null) return target;
            }
        }
        if (view instanceof ScrollView || view instanceof NestedScrollView
                || view instanceof androidx.recyclerview.widget.RecyclerView
                || view instanceof android.widget.AbsListView
                || view.canScrollVertically(-1) || view.canScrollVertically(1)) return view;
        return null;
    }

    public static final int BODY_WAIT = 0, BODY_CONTENT = 1, BODY_REBASE = 2, BODY_SHEET = 3;

    /** Scroll to the top first, then hand the downward drag to the sheet. */
    public static int bodyDragDecision(View scroll, float dx, float dy, int slop) {
        if (Math.abs(dx) > slop && Math.abs(dx) >= Math.abs(dy)) return BODY_CONTENT;
        if (dy > 0 && scroll != null && scroll.canScrollVertically(-1)) return BODY_REBASE;
        if (dy > slop && dy > Math.abs(dx)) return BODY_SHEET;
        if (dy < -slop) return BODY_CONTENT;
        return BODY_WAIT;
    }

    public static float dismissThreshold(int height) {
        return Math.max(AndroidUtilities.dp(32), Math.min(AndroidUtilities.dp(52), height * .18f));
    }

    public static boolean shouldDismiss(float offset, float vx, float vy, float threshold) {
        final float vertical = Math.abs(vy) > Math.abs(vx) ? vy : 0f;
        if (vertical < -AndroidUtilities.dp(700)) return false;
        return offset + projectedTravel(vertical) >= threshold;
    }

    public static int settleDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        float speed = Math.max(AndroidUtilities.dp(650), Math.abs(velocity));
        return Math.round(clamp(1000f * distance / speed, 120f, 280f));
    }

    public static int flingDuration(float distance, float velocity) {
        if (distance <= 0f) return 0;
        return Math.round(clamp(2000f * distance / Math.max(AndroidUtilities.dp(180), Math.abs(velocity)), 100f, 280f));
    }

    /** The measured height, not the translation, changes with the content. */
    private static final class HeightMotion {
        private ValueAnimator animator;
        private int target = -1, displayed = -1, previousWidthSpec, previousHeightSpec;

        int measure(View view, int widthSpec, int heightSpec, int natural) {
            boolean sameConstraints = previousWidthSpec == widthSpec && previousHeightSpec == heightSpec;
            previousWidthSpec = widthSpec;
            previousHeightSpec = heightSpec;
            if (target < 0 || !sameConstraints || !view.isLaidOut() || !view.isShown()
                    || View.MeasureSpec.getMode(heightSpec) == View.MeasureSpec.EXACTLY) {
                reset();
                return target = displayed = natural;
            }
            if (target != natural) {
                if (animator != null) animator.cancel();
                target = natural;
                animator = ValueAnimator.ofInt(displayed, target);
                animator.setDuration(HEIGHT_DURATION);
                animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                animator.addUpdateListener(animation -> {
                    int next = (Integer) animation.getAnimatedValue();
                    if (next != displayed) {
                        displayed = next;
                        view.requestLayout();
                    }
                });
                animator.start();
            }
            return View.MeasureSpec.getMode(heightSpec) == View.MeasureSpec.AT_MOST
                    ? Math.min(displayed, View.MeasureSpec.getSize(heightSpec)) : displayed;
        }

        void reset() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            target = displayed = -1;
        }
    }

    public static class AnimatedScrollView extends ScrollView {
        private final HeightMotion heightMotion = new HeightMotion();
        public AnimatedScrollView(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (heightMotion != null) setMeasuredDimension(getMeasuredWidth(),
                    heightMotion.measure(this, widthSpec, heightSpec, getMeasuredHeight()));
        }
        @Override protected void onDetachedFromWindow() {
            heightMotion.reset();
            super.onDetachedFromWindow();
        }
    }

    public static final class AnimatedNestedScrollView extends NestedScrollView {
        private final HeightMotion heightMotion = new HeightMotion();
        public AnimatedNestedScrollView(Context context) { super(context); }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            if (heightMotion != null) setMeasuredDimension(getMeasuredWidth(),
                    heightMotion.measure(this, widthSpec, heightSpec, getMeasuredHeight()));
        }
        @Override protected void onDetachedFromWindow() {
            heightMotion.reset();
            super.onDetachedFromWindow();
        }
    }
}
