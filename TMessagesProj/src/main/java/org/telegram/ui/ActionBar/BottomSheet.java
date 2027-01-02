/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.ActionBar;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.Interpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.NestedScrollingParent;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.camera.CameraView;
import org.telegram.messenger.utils.LeakDetector;
import org.telegram.messenger.utils.WindowVisibilityManager;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.AnimationProperties;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OriGramSheetMotion;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LaunchActivity;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.utils.glass.GlassEngine;

import java.util.ArrayList;
import java.util.HashSet;

public class BottomSheet extends Dialog implements BaseFragment.AttachedSheet {
    private final static boolean AVOID_SYSTEM_CUTOUT_FULLSCREEN = false;

    protected int currentAccount = UserConfig.selectedAccount;
    protected ViewGroup containerView;

    public final ContainerView container;
    protected boolean keyboardVisible;
    private int lastKeyboardHeight;
    protected int keyboardHeight;
    private WindowInsets lastInsets;
    public boolean drawNavigationBar;
    public boolean doNotOverlayNavigationBar;
    public boolean drawDoubleNavigationBar;
    public boolean scrollNavBar;
    public boolean occupyNavigationBar;
    public boolean occupyNavigationBarWithoutKeyboard;
    protected boolean waitingKeyboard;
    public FrameLayout topBulletinContainer;
    protected int navigationBarHeight;

    protected boolean useSmoothKeyboard;

    protected Runnable startAnimationRunnable;
    private Runnable cancelSheetFirstFrame;
    private int layoutCount;

    private boolean dismissed;
    private int tag;

    protected boolean useHardwareLayer = true;

    private DialogInterface.OnClickListener onClickListener;

    private CharSequence[] items;
    private int[] itemIcons;
    private View customView;
    private CharSequence title;
    private boolean bigTitle;
    private boolean multipleLinesTitle;
    private int bottomInset;
    private int leftInset;
    private int rightInset;
    protected boolean fullWidth;
    protected boolean isFullscreen;
    private boolean fullHeight;
    private int cellType;
    private Integer selectedPos;
    protected SheetBackDrawable backDrawable = new SheetBackDrawable();

    protected static class SheetBackDrawable extends Drawable {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public SheetBackDrawable() {
            bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            bgPaint.setColor(0xFF000000);
        }

        public void setColor(int color) {
            int alpha = bgPaint.getAlpha();
            bgPaint.setColor(color | 0xff000000);
            bgPaint.setAlpha(alpha);
            invalidateSelf();
        }

        public final Rect insets = new Rect();
        public final Rect boundsWithInsets = new Rect();

        public void setBackgroundInsets(int l, int t, int r, int b) {
            if (insets.left != l || insets.top != t || insets.right != r || insets.bottom != b) {
                insets.set(l, t, r, b);
                onBoundsChange(getBounds());
                invalidateSelf();
            }
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            boundsWithInsets.set(bounds);
            boundsWithInsets.left += Math.max(0, insets.left);
            boundsWithInsets.top += Math.max(0, insets.top);
            boundsWithInsets.right -= Math.max(0, insets.right);
            boundsWithInsets.bottom -= Math.max(0, insets.bottom);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (boundsWithInsets.isEmpty() || getAlpha() == 0 || AndroidUtilities.makingGlobalBlurBitmap) {
                return;
            }
            canvas.drawRect(boundsWithInsets, bgPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            bgPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public int getAlpha() {
            return bgPaint.getAlpha();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            bgPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.UNKNOWN;
        }
    }

    protected boolean useLightStatusBar = true;
    protected boolean useLightNavBar;

    protected int behindKeyboardColorKey = Theme.key_dialogBackground;
    protected int behindKeyboardColor;

    private boolean canDismissWithSwipe = true;
    private boolean canDismissWithTouchOutside = true;

    private boolean allowCustomAnimation = true;
    private boolean showWithoutAnimation;
    boolean showing;

    private int statusBarHeight = AndroidUtilities.statusBarHeight;

    protected boolean calcMandatoryInsets;

    private int touchSlop;
    private boolean useFastDismiss;
    public int openDuration = 400;
    public Interpolator openInterpolator = CubicBezierInterpolator.EASE_OUT_QUINT;

    private TextView titleView;

    private boolean focusable;
    private int focusableSoftInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

    protected boolean dimBehind = true;
    protected int dimBehindAlpha = 51;

    protected boolean allowNestedScroll = true;

    protected Drawable shadowDrawable;

    /**
     * NinePatchDrawable does not report the color filter it was given (getColorFilter() returns null), which made the
     * "is the sheet background still the themed one" check fail, so default sheet backgrounds never followed theme switches.
     */
    private static class FilterTrackingDrawable extends android.graphics.drawable.DrawableWrapper {
        private ColorFilter colorFilter;

        FilterTrackingDrawable(Drawable drawable) {
            super(drawable);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            this.colorFilter = colorFilter;
            super.setColorFilter(colorFilter);
        }

        @Override
        public ColorFilter getColorFilter() {
            return colorFilter;
        }
    }
    protected int backgroundPaddingTop;
    protected int backgroundPaddingLeft;

    private boolean applyTopPadding = true;
    private boolean oriGramDragHandle;
    private boolean oriGramCompactHandlePadding;
    private boolean oriGramContentBehindHandle;
    private boolean oriGramContentUnderNavigation;
    private ViewGroup oriGramNavigationContent;
    private int oriGramNavigationContentBasePadding;
    private boolean oriGramInteractiveBackground;
    private boolean oriGramInteractiveAttached;
    private boolean oriGramModalAttached;
    private BottomSheet oriGramModalParent, oriGramModalChild;
    private boolean oriGramModalHostRequested;
    private BaseFragment oriGramWindowHost;
    private BottomSheet oriGramWindowParent;
    private android.app.Activity oriGramWindowGestureActivity;
    private BottomSheet oriGramWindowGestureParent;
    private final int[] oriGramWindowTouchOrigin = new int[2];
    private OnDismissListener oriGramAttachedDismissListener;
    private OnDismissListener oriGramDirectDismissListener;
    private float oriGramDismissVelocity;
    private Runnable oriGramBackCleanup;
    private boolean oriGramBackCommit;
    private float oriGramBackCloseTarget = Float.NaN;
    private boolean oriGramPredictiveBackRequested;
    private Activity oriGramActivityBackOwner;
    private Activity oriGramBackHost;
    private float oriGramHandleAccentFrom, oriGramHandleAccentTo;
    private long oriGramHandleAccentStarted;
    private boolean applyBottomPadding = true;

    private ArrayList<BottomSheetCell> itemViews = new ArrayList<>();

    private Runnable dismissRunnable = this::dismiss;

    protected BottomSheetDelegateInterface delegate;

    protected AnimatorSet currentSheetAnimation;
    protected int currentSheetAnimationType;
    protected ValueAnimator navigationBarAnimation;
    protected float navigationBarAlpha = 0;

    protected View nestedScrollChild;
    private boolean disableScroll;
    private float currentPanTranslationY;

    protected int navBarColorKey = Theme.key_windowBackgroundGray;
    protected int navBarColor;

    private OnDismissListener onHideListener;
    protected Theme.ResourcesProvider resourcesProvider;
    protected boolean isPortrait;
    public boolean pauseAllHeavyOperations = true;
    private AnimationNotificationsLocker notificationsLocker = new AnimationNotificationsLocker();
    protected int playingImagesLayerNum;
    protected int openedLayerNum;
    private boolean skipDismissAnimation;

    public void skipDismissAnimation() {
        skipDismissAnimation = true;
    }

    public void setDisableScroll(boolean b) {
        disableScroll = b;
    }

    public ValueAnimator keyboardContentAnimator;
    public boolean smoothKeyboardAnimationEnabled;
    public boolean smoothKeyboardByBottom;
    private boolean openNoDelay;

    private float hideSystemVerticalInsetsProgress;
    public boolean useBackgroundTopPadding = true;
    protected int customViewGravity = Gravity.LEFT | Gravity.TOP;
    private boolean transitionFromRight;

    public void transitionFromRight(boolean transitionFromRight) {
        this.transitionFromRight = transitionFromRight;
    }

    public void onOpenAnimationEnd() {

    }

    /**
     * Called on every theme color update (each frame of a theme animation, and after a theme change) while the sheet is
     * shown: recolor whatever is not a ThemeBind binding or a Theme.Colorable view (drawables drawn manually, popups, ...).
     */
    public void onThemeColorsChanged() {
        if (this instanceof Theme.Colorable && !dispatchingThemeColors) {
            dispatchingThemeColors = true;
            try {
                ((Theme.Colorable) this).updateColors();
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                dispatchingThemeColors = false;
            }
        }
    }
    private boolean dispatchingThemeColors;

    /** theme editor: color keys this sheet shows that no ThemeBind binding / Theme.Colorable view reports (see ContainerView) */
    public void addThemeColorKeys(HashSet<Integer> keys) {
    }

    public class ContainerView extends FrameLayout implements NestedScrollingParent, Theme.Colorable {
        /** The Activity host must not reserve or paint over our own navigation inset. */
        public boolean ownsOriGramNavigationInset() {
            return oriGramContentUnderNavigation;
        }

        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            addThemeColorKeys(colors);
        }

        @Override
        public void updateColors() {
            try {
                updateThemedSheetColors();
            } catch (Exception e) {
                FileLog.e(e);
            }
            onThemeColorsChanged();
        }

        private VelocityTracker velocityTracker = null;
        private int startedTrackingX;
        private int startedTrackingY;
        private int startedTrackingPointerId = -1;
        private boolean maybeStartTracking = false;
        private boolean startedTracking = false;
        private AnimatorSet currentAnimation = null;
        private NestedScrollingParentHelper nestedScrollingParentHelper;
        private Rect rect = new Rect();
        private Paint backgroundPaint = new Paint();
        private boolean keyboardChanged;
        private float oriGramNestedVelocity;
        private boolean oriGramHandleGesture;
        private boolean oriGramHandleDrag, oriGramEdgeCandidate, oriGramEdgeOutside;
        private float oriGramEdgeStartX, oriGramEdgeStartY;
        private final int[] oriGramPanelTouchOrigin=new int[2];
        private int oriGramHandlePointer;
        private float oriGramHandleStartY, oriGramHandleStartOffset;
        private VelocityTracker oriGramHandleVelocity;
        private boolean oriGramBodyCandidate, oriGramBodyConsumed, oriGramOutsideGesture;
        private boolean oriGramMenuGesture;
        private final int[] oriGramMenuLocation = new int[2];
        private float oriGramBodyStartX, oriGramBodyStartY;
        private View oriGramBodyScrollTarget;

        private boolean usesOriGramModalGestures() {
            return oriGramDragHandle && !oriGramInteractiveBackground && !oriGramInteractiveAttached;
        }

        // Find the scrollable ancestor under the initial touch, not an unrelated list.
        private View oriGramScrollTargetAt(View view, float rawX, float rawY) {
            return OriGramSheetMotion.scrollTargetAt(view, rawX, rawY);
        }

        private void beginOriGramHandleDrag(MotionEvent event, float startY) {
            oriGramHandleDrag = true;
            cancelCurrentAnimation();
            oriGramHandleStartY = startY;
            oriGramHandleStartOffset = Math.max(0f, containerView.getTranslationY());
            oriGramHandlePointer = event.getPointerId(0);
            if (oriGramHandleVelocity != null) oriGramHandleVelocity.recycle();
            oriGramHandleVelocity = VelocityTracker.obtain();
            trackOriGramHandle(event);
            updateOriGramDismissHint();
        }

        private boolean oriGramShouldDismiss(float translation, float vx, float vy) {
            final float threshold = OriGramSheetMotion.dismissThreshold(Math.max(1, containerView.getHeight() - Math.round(getOriGramHandleTop() - backgroundPaddingTop)));
            return OriGramSheetMotion.shouldDismiss(translation, vx, vy, threshold);
        }

        private void updateOriGramDismissHint() {
            if (oriGramDragHandle) {
                setOriGramDismissHint(oriGramShouldDismiss(containerView.getTranslationY(), 0f, 0f));
            }
        }

        private boolean hasOriGramScrollableBody() {
            return oriGramDragHandle && (customView instanceof android.widget.ScrollView
                    || customView instanceof androidx.core.widget.NestedScrollView
                    || customView instanceof androidx.recyclerview.widget.RecyclerView);
        }

        private void trackOriGramHandle(MotionEvent event) {
            MotionEvent raw=MotionEvent.obtain(event);
            raw.offsetLocation(event.getRawX()-event.getX(),event.getRawY()-event.getY());
            oriGramHandleVelocity.addMovement(raw);
            raw.recycle();
        }

        private void moveOriGramHandle(MotionEvent event){
            containerView.setTranslationY(OriGramSheetMotion.dragOffset(oriGramHandleStartOffset,oriGramHandleStartY,event.getRawY()));
            updateOriGramDismissHint();
            onContainerViewTranslation();
            invalidate();
        }

        // Ordinary sheets have exactly one resting height. A handle gesture
        // translates the whole sheet; only content measurement changes height.
        private boolean dispatchOriGramHandleDrag(MotionEvent event) {
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                oriGramHandleDrag = oriGramHandleGesture && !dismissed && currentSheetAnimationType == 0;
                if (!oriGramHandleDrag) return false;
                beginOriGramHandleDrag(event, event.getRawY());
                return true;
            }
            if (!oriGramHandleDrag) return false;
            trackOriGramHandle(event);
            if (action == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1
                    && event.getPointerId(0) == oriGramHandlePointer) {
                moveOriGramHandle(event);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
                final boolean released = action == MotionEvent.ACTION_UP && event.getPointerId(0) == oriGramHandlePointer;
                if(released)moveOriGramHandle(event);
                oriGramHandleVelocity.computeCurrentVelocity(1000);
                final float vx = oriGramHandleVelocity.getXVelocity(oriGramHandlePointer);
                final float vy = oriGramHandleVelocity.getYVelocity(oriGramHandlePointer);
                oriGramHandleVelocity.recycle();
                oriGramHandleVelocity = null;
                oriGramHandleDrag = oriGramHandleGesture = false;
                checkDismiss(released ? vx : 0f, released ? vy : 0f, !released);
            }
            return true;
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            final int action = event.getActionMasked();
            // The same overlay as the gallery menu may extend outside a modal sheet.
            // Route the entire gesture to it before outside-dismiss and sheet dragging.
            if (action == MotionEvent.ACTION_DOWN) {
                oriGramMenuGesture = usesOriGramModalGestures() && isSimpleMenuShown();
            }
            if (oriGramMenuGesture) {
                if (simpleMenuOverlay != null && simpleMenuOverlay.isOpened()) {
                    simpleMenuOverlay.getLocationOnScreen(oriGramMenuLocation);
                    MotionEvent menuEvent = MotionEvent.obtain(event);
                    try {
                        menuEvent.offsetLocation(event.getRawX() - event.getX() - oriGramMenuLocation[0],
                                event.getRawY() - event.getY() - oriGramMenuLocation[1]);
                        simpleMenuOverlay.dispatchTouchEvent(menuEvent);
                    } finally {
                        menuEvent.recycle();
                    }
                }
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    oriGramMenuGesture = false;
                }
                return true;
            }
            if (action == MotionEvent.ACTION_DOWN) {
                oriGramBodyCandidate = oriGramBodyConsumed = oriGramOutsideGesture = false;
                oriGramBodyScrollTarget = null;
                oriGramHandleGesture = oriGramEdgeCandidate = oriGramEdgeOutside = false;
                if (oriGramDragHandle && !dismissed && containerView != null
                        && containerView.getVisibility()==View.VISIBLE && currentSheetAnimationType==0) {
                    containerView.getLocationOnScreen(oriGramPanelTouchOrigin);
                    float x=event.getRawX()-oriGramPanelTouchOrigin[0];
                    float y=event.getRawY()-oriGramPanelTouchOrigin[1];
                    float top=getOriGramHandleTop();
                    boolean insideWidth=x>=backgroundPaddingLeft&&x<containerView.getWidth()-backgroundPaddingLeft;
                    // The grip itself owns touch immediately. The full visible
                    // rim is also draggable, but taps on compact header buttons
                    // still go to the actual button.
                    oriGramHandleGesture=insideWidth&&top>=0
                            &&Math.abs(x-containerView.getWidth()*.5f)<=dp(36)
                            &&y>=top-dp(8)&&y<=top+dp(oriGramCompactHandlePadding?14:28);
                    oriGramEdgeCandidate=!oriGramHandleGesture&&insideWidth
                            &&OriGramSheetMotion.isTopDragBand(y,top);
                    oriGramEdgeOutside=oriGramEdgeCandidate&&y<top-dp(2);
                    oriGramEdgeStartX=event.getRawX();oriGramEdgeStartY=event.getRawY();
                }
                if (oriGramInteractiveAttached && !oriGramHandleGesture && !oriGramEdgeCandidate
                        && (dismissed || containerView == null || containerView.getVisibility() != View.VISIBLE
                        || event.getY() < containerView.getY() + backgroundPaddingTop
                        || event.getY() >= containerView.getY() + containerView.getHeight()
                        || event.getX() < containerView.getX() + backgroundPaddingLeft
                        || event.getX() >= containerView.getX() + containerView.getWidth() - backgroundPaddingLeft)) {
                    return false;
                }
            }
            if(oriGramEdgeCandidate){
                if(action==MotionEvent.ACTION_MOVE&&event.getPointerCount()==1){
                    float dx=event.getRawX()-oriGramEdgeStartX,dy=event.getRawY()-oriGramEdgeStartY;
                    int decision=OriGramSheetMotion.bodyDragDecision(null,dx,dy,Math.min(touchSlop,dp(4)));
                    if(decision==OriGramSheetMotion.BODY_SHEET){
                        if(!oriGramEdgeOutside){
                            MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);cancel.recycle();
                        }
                        oriGramEdgeCandidate=oriGramEdgeOutside=false;
                        oriGramBodyCandidate=false;oriGramBodyConsumed=true;
                        beginOriGramHandleDrag(event,oriGramEdgeStartY);
                        return dispatchOriGramHandleDrag(event);
                    }else if(decision==OriGramSheetMotion.BODY_CONTENT){
                        oriGramEdgeCandidate=false;
                        if(oriGramEdgeOutside){oriGramEdgeOutside=false;oriGramBodyConsumed=true;return true;}
                    }
                }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
                    boolean outside=oriGramEdgeOutside;
                    oriGramEdgeCandidate=oriGramEdgeOutside=false;
                    if(outside){
                        if(action==MotionEvent.ACTION_UP&&usesOriGramModalGestures()&&canDismissWithTouchOutside()
                                &&Math.abs(event.getRawY()-oriGramEdgeStartY)<=touchSlop
                                &&Math.abs(event.getRawX()-oriGramEdgeStartX)<=touchSlop)onDismissWithTouchOutside();
                        return true;
                    }
                }
                if(oriGramEdgeOutside)return true;
            }
            if (usesOriGramModalGestures() && !dismissed && containerView != null
                    && containerView.getVisibility() == View.VISIBLE) {
                if (action == MotionEvent.ACTION_DOWN) {
                    oriGramBodyStartX = event.getRawX();
                    oriGramBodyStartY = event.getRawY();
                    oriGramOutsideGesture = !oriGramHandleGesture && !oriGramEdgeCandidate && isTouchOutside(event.getX(), event.getY())
                            && canDismissWithTouchOutside();
                    if (oriGramOutsideGesture) return true;
                    oriGramBodyCandidate = !oriGramHandleGesture && !oriGramEdgeCandidate && !disableScroll
                            && currentSheetAnimationType == 0 && !isTouchOutside(event.getX(), event.getY());
                    if (oriGramBodyCandidate) {
                        oriGramBodyScrollTarget = oriGramScrollTargetAt(containerView, event.getRawX(), event.getRawY());
                    }
                } else if (oriGramOutsideGesture) {
                    if (action == MotionEvent.ACTION_UP) {
                        oriGramOutsideGesture = false;
                        if (Math.abs(event.getRawX() - oriGramBodyStartX) <= touchSlop
                                && Math.abs(event.getRawY() - oriGramBodyStartY) <= touchSlop
                                && isTouchOutside(event.getX(), event.getY())) onDismissWithTouchOutside();
                    } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                        oriGramOutsideGesture = false;
                        oriGramBodyConsumed = true;
                    }
                    return true;
                } else if (oriGramBodyCandidate && action == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1) {
                    float dx = event.getRawX() - oriGramBodyStartX;
                    float dy = event.getRawY() - oriGramBodyStartY;
                    int decision = OriGramSheetMotion.bodyDragDecision(oriGramBodyScrollTarget, dx, dy, touchSlop);
                    if (decision == OriGramSheetMotion.BODY_CONTENT) {
                        oriGramBodyCandidate = false;
                    } else if (decision == OriGramSheetMotion.BODY_REBASE) {
                        // Let the list reach its top before moving the sheet.
                        oriGramBodyStartX = event.getRawX();
                        oriGramBodyStartY = event.getRawY();
                    } else if (decision == OriGramSheetMotion.BODY_SHEET) {
                        MotionEvent cancel = MotionEvent.obtain(event);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        oriGramBodyCandidate = false;
                        oriGramBodyConsumed = true;
                        beginOriGramHandleDrag(event, oriGramBodyStartY);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                        || action == MotionEvent.ACTION_POINTER_DOWN) {
                    oriGramBodyCandidate = false;
                    oriGramBodyScrollTarget = null;
                }
            }
            if (dispatchOriGramHandleDrag(event)) return true;
            if (oriGramBodyConsumed) return true;
            boolean handled = super.dispatchTouchEvent(event);
            if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                oriGramHandleGesture = false;
            }
            // An in-panel gesture belongs to the panel, including empty padding.
            return oriGramInteractiveAttached || usesOriGramModalGestures() || handled;
        }

        public ContainerView(Context context) {
            super(context);
            nestedScrollingParentHelper = new NestedScrollingParentHelper(this);
            setWillNotDraw(false);
        }

        @Override
        public boolean onStartNestedScroll(@NonNull View child, @NonNull View target, int nestedScrollAxes) {
            return !oriGramEdgeCandidate && !oriGramHandleDrag && !usesOriGramModalGestures() && !hasOriGramScrollableBody() && !(nestedScrollChild != null && child != nestedScrollChild) &&
                    !dismissed && allowNestedScroll && nestedScrollAxes == ViewCompat.SCROLL_AXIS_VERTICAL && !canDismissWithSwipe();
        }

        @Override
        public void onNestedScrollAccepted(@NonNull View child, @NonNull View target, int nestedScrollAxes) {
            nestedScrollingParentHelper.onNestedScrollAccepted(child, target, nestedScrollAxes);
            oriGramNestedVelocity = 0f;
            setOriGramDismissHint(false);
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
        }

        @Override
        public void onStopNestedScroll(@NonNull View target) {
            nestedScrollingParentHelper.onStopNestedScroll(target);
            if (dismissed || !allowNestedScroll) {
                return;
            }
            checkDismiss(0, oriGramDragHandle ? oriGramNestedVelocity : 0);
            oriGramNestedVelocity = 0f;
        }

        @Override
        public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
            if (dyUnconsumed != 0) {
                float currentTranslation = containerView.getTranslationY();
                currentTranslation -= dyUnconsumed;
                if (currentTranslation < 0) {
                    currentTranslation = 0;
                }
                containerView.setTranslationY(currentTranslation);
                updateOriGramDismissHint();
                onContainerViewTranslation();
                container.invalidate();
            }
        }

        @Override
        public void onNestedPreScroll(@NonNull View target, int dx, int dy, @NonNull int[] consumed) {
            if (dismissed || !allowNestedScroll) {
                return;
            }
            cancelCurrentAnimation();
            float currentTranslation = containerView.getTranslationY();
            if (currentTranslation > 0 && dy > 0) {
                currentTranslation -= dy;
                consumed[1] = dy;
                if (currentTranslation < 0) {
                    currentTranslation = 0;
                }
                containerView.setTranslationY(currentTranslation);
                updateOriGramDismissHint();
                onContainerViewTranslation();
                container.invalidate();
            }
        }

        @Override
        public boolean onNestedFling(@NonNull View target, float velocityX, float velocityY, boolean consumed) {
            return false;
        }

        @Override
        public boolean onNestedPreFling(@NonNull View target, float velocityX, float velocityY) {
            if (oriGramDragHandle && containerView.getTranslationY() > 0f
                    && Math.abs(velocityY) > Math.abs(velocityX)) {
                oriGramNestedVelocity = -velocityY;
                return true;
            }
            return false;
        }

        @Override
        public int getNestedScrollAxes() {
            return nestedScrollingParentHelper.getNestedScrollAxes();
        }

        private void checkDismiss(float velX, float velY) {checkDismiss(velX,velY,false);}
        private void checkDismiss(float velX, float velY,boolean forceReturn) {
            float translationY = containerView.getTranslationY();
            boolean backAnimation = translationY < AndroidUtilities.getPixelsInCM(0.8f, false) && (velY < 3500 || Math.abs(velY) < Math.abs(velX)) || velY < 0 && Math.abs(velY) >= 3500;
            if (oriGramDragHandle) {
                backAnimation = forceReturn || !oriGramShouldDismiss(translationY, velX, velY);
                setOriGramDismissHint(!backAnimation);
            }
            if (!backAnimation) {
                if (oriGramDragHandle) oriGramDismissVelocity = Math.max(0, velY);
                boolean allowOld = allowCustomAnimation;
                allowCustomAnimation = false;
                useFastDismiss = true;
                dismiss();
                oriGramDismissVelocity = 0f;
                allowCustomAnimation = allowOld;
            } else {
                maybeStartTracking = false;
                currentAnimation = new AnimatorSet();
                ValueAnimator invalidateContainer = ValueAnimator.ofFloat(0, 1);
                invalidateContainer.addUpdateListener(a -> {
                    if (container != null) {
                        container.invalidate();
                    }
                    onContainerViewTranslation();
                });
                currentAnimation.playTogether(
                    ObjectAnimator.ofFloat(containerView, "translationY", 0),
                    invalidateContainer
                );
                currentAnimation.setDuration(oriGramDragHandle
                        ? OriGramSheetMotion.settleDuration(Math.max(0, translationY), velY)
                        : (int) (250 * (Math.max(0, translationY) / AndroidUtilities.getPixelsInCM(0.8f, false))));
                currentAnimation.setInterpolator(oriGramDragHandle ? CubicBezierInterpolator.EASE_OUT_QUINT : CubicBezierInterpolator.DEFAULT);
                currentAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentAnimation != null && currentAnimation.equals(animation)) {
                            currentAnimation = null;
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }
                });
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
                currentAnimation.start();
            }
        }

        private void cancelCurrentAnimation() {
            if (currentAnimation != null) {
                currentAnimation.cancel();
                currentAnimation = null;
            }
            onSwipeStarts();
        }


        private int internalPaddingBottom;

        private float y = 0f;
        private float swipeBackX = 0f;
        private boolean allowedSwipeToBack;
        public boolean processTouchEvent(MotionEvent ev, boolean intercept) {
            if (dismissed) {
                return false;
            }
            if (onContainerTouchEvent(ev)) {
                return true;
            }
            if (canSwipeToBack(ev) || allowedSwipeToBack) {
                if (ev != null && (ev.getAction() == MotionEvent.ACTION_DOWN || ev.getAction() == MotionEvent.ACTION_MOVE) && (!startedTracking && !maybeStartTracking && ev.getPointerCount() == 1)) {
                    allowedSwipeToBack = true;
                    startedTrackingX = (int) ev.getX();
                    startedTrackingY = (int) ev.getY();
                    startedTrackingPointerId = ev.getPointerId(0);
                    maybeStartTracking = true;
                    cancelCurrentAnimation();
                } else if (ev != null && ev.getAction() == MotionEvent.ACTION_MOVE && ev.getPointerId(0) == startedTrackingPointerId) {
                    float dx = ev.getX() - startedTrackingX;
                    float dy = ev.getY() - startedTrackingY;
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    velocityTracker.addMovement(ev);
                    if (!disableScroll && maybeStartTracking && !startedTracking && (dx > 0 && dx / 3.0f > Math.abs(dy) && Math.abs(dx) >= touchSlop)) {
                        startedTrackingX = (int) ev.getX();
                        maybeStartTracking = false;
                        startedTracking = true;
                    } else if (startedTracking) {
                        swipeBackX += dx;
                        containerView.setTranslationX(Math.max(swipeBackX, 0));
                        startedTrackingX = (int) ev.getX();
                        container.invalidate();
                    }
                } else if (ev == null || ev.getPointerId(0) == startedTrackingPointerId && (ev.getAction() == MotionEvent.ACTION_CANCEL || ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_POINTER_UP)) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    float velX = velocityTracker.getXVelocity();
                    float velY = velocityTracker.getYVelocity();
                    final boolean backAnimation = swipeBackX < containerView.getMeasuredWidth() / 3.0f && (velX < 3500 || velX < velY);
                    if (backAnimation) {
                        swipeBackX = Math.max(swipeBackX, 0);
                        ValueAnimator animator = ValueAnimator.ofFloat(swipeBackX, 0);
                        animator.addUpdateListener(animation -> {
                            swipeBackX = (float) animation.getAnimatedValue();
                            containerView.setTranslationX(swipeBackX);
                            container.invalidate();
                        });
                        animator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                swipeBackX = 0;
                                containerView.setTranslationX(0);
                                container.invalidate();
                            }
                        });
                        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                        animator.setDuration(220);
                        animator.start();
                    } else {
                        ValueAnimator animator = ValueAnimator.ofFloat(swipeBackX, getMeasuredWidth());
                        animator.addUpdateListener(animation -> {
                            swipeBackX = (float) animation.getAnimatedValue();
                            containerView.setTranslationX(swipeBackX);
                            container.invalidate();
                        });
                        animator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                skipDismissAnimation = true;
                                containerView.setTranslationX(getMeasuredWidth());
                                dismiss();
                                container.invalidate();
                            }
                        });
                        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                        animator.setDuration(320);
                        animator.start();

                        ValueAnimator dimAnimator = ValueAnimator.ofFloat(1f, 0f);
                        dimAnimator.addUpdateListener(animation -> {
                            final float t = (float) animation.getAnimatedValue();
                            backDrawable.setAlpha(dimBehind ? (int) (dimBehindAlpha * t) : 0);
                        });
                        dimAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                        dimAnimator.setDuration(320);
                        dimAnimator.start();
                    }
                    maybeStartTracking = false;
                    startedTracking = false;
                    startedTrackingPointerId = -1;
                    allowedSwipeToBack = false;
                }
            } else {
                if ((canDismissWithTouchOutside() || oriGramInteractiveAttached) && ev != null && (ev.getAction() == MotionEvent.ACTION_DOWN || ev.getAction() == MotionEvent.ACTION_MOVE) && (!startedTracking && !maybeStartTracking && ev.getPointerCount() == 1)) {
                    startedTrackingX = (int) ev.getX();
                    startedTrackingY = (int) ev.getY();
                    if (isTouchOutside(startedTrackingX, startedTrackingY)) {
                        if (oriGramInteractiveAttached) return false;
                        onDismissWithTouchOutside();
                        return true;
                    }
                    onScrollUpBegin(y);
                    startedTrackingPointerId = ev.getPointerId(0);
                    maybeStartTracking = true;
                    cancelCurrentAnimation();
                    if (oriGramDragHandle) {
                        y = Math.max(0f, containerView.getTranslationY());
                        updateOriGramDismissHint();
                        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                    }
                    if (velocityTracker != null) {
                        velocityTracker.clear();
                        if (oriGramDragHandle) velocityTracker.addMovement(ev);
                    }
                } else if ((canDismissWithSwipe() || oriGramHandleGesture) && ev != null && ev.getAction() == MotionEvent.ACTION_MOVE && ev.getPointerId(0) == startedTrackingPointerId) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    float dx = Math.abs((int) (ev.getX() - startedTrackingX));
                    float dy = (int) ev.getY() - startedTrackingY;
                    boolean canScrollUp = onScrollUp(y + dy);
                    velocityTracker.addMovement(ev);
                    if (!disableScroll && maybeStartTracking && !startedTracking && (dy > 0 && dy / 3.0f > Math.abs(dx) && Math.abs(dy) >= touchSlop)) {
                        startedTrackingY = (int) ev.getY();
                        maybeStartTracking = false;
                        startedTracking = true;
                        requestDisallowInterceptTouchEvent(true);
                    } else if (startedTracking) {
                        y += dy;
                        if (!canScrollUp)
                            y = Math.max(y, 0);
                        containerView.setTranslationY(Math.max(y, 0));
                        updateOriGramDismissHint();
                        onContainerViewTranslation();
                        startedTrackingY = (int) ev.getY();
                        container.invalidate();
                    }
                } else if (ev == null || ev.getPointerId(0) == startedTrackingPointerId && (ev.getAction() == MotionEvent.ACTION_CANCEL || ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_POINTER_UP)) {
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain();
                    }
                    if (oriGramDragHandle && ev != null) velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    onScrollUpEnd(y);
                    if (startedTracking || y > 0) {
                        if (oriGramDragHandle && (ev == null || ev.getActionMasked() == MotionEvent.ACTION_CANCEL)) {
                            checkDismiss(0f, -AndroidUtilities.dp(1000));
                        } else {
                            checkDismiss(velocityTracker.getXVelocity(), velocityTracker.getYVelocity());
                        }
                    } else {
                        maybeStartTracking = false;
                    }
                    startedTracking = false;
                    if (velocityTracker != null) {
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                    startedTrackingPointerId = -1;
                }
            }
            return (!intercept && maybeStartTracking) || startedTracking || !(canDismissWithSwipe() || oriGramHandleGesture || canSwipeToBack(ev));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (usesOriGramModalGestures() || hasOriGramScrollableBody() && !oriGramHandleGesture) return true;
            return processTouchEvent(ev, false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = MeasureSpec.getSize(heightMeasureSpec);
            int containerHeight = height;
            View rootView = getRootView();
            getWindowVisibleDisplayFrame(rect);
            int oldKeyboardHeight = keyboardHeight;
            if (rect.bottom != 0 && rect.top != 0) {
                int usableViewHeight = (int) (rootView.getHeight() - (rect.top != 0 ? AndroidUtilities.statusBarHeight * (1f - hideSystemVerticalInsetsProgress) : 0) - AndroidUtilities.getViewInset(rootView) * (1f - hideSystemVerticalInsetsProgress));
                keyboardHeight = Math.max(0, usableViewHeight - (rect.bottom - rect.top));
                if (keyboardHeight < dp(20)) {
                    keyboardHeight = 0;
                } else {
                    lastKeyboardHeight = keyboardHeight;
                }
                bottomInset -= keyboardHeight;
            } else {
                keyboardHeight = 0;
            }
            if (oldKeyboardHeight != keyboardHeight) {
                keyboardChanged = true;
            }
            keyboardVisible = keyboardHeight > dp(20);
            if (lastInsets != null) {
                bottomInset = lastInsets.getSystemWindowInsetBottom();
                leftInset = lastInsets.getSystemWindowInsetLeft();
                rightInset = lastInsets.getSystemWindowInsetRight();
                if (Build.VERSION.SDK_INT >= 29) {
                    bottomInset += getAdditionalMandatoryOffsets();
                }
                if (keyboardVisible && rect.bottom != 0 && rect.top != 0) {
                    bottomInset -= keyboardHeight;
                }
                if (!drawNavigationBar && !occupyNavigationBar && !occupyNavigationBarWithoutKeyboard) {
                    containerHeight -= getBottomInset();
                }
            }
            internalPaddingBottom = height - containerHeight;
            setMeasuredDimension(width, height);
            navigationBarHeight = 0;
            if (lastInsets != null && !occupyNavigationBar) {
                int inset = (int) (lastInsets.getSystemWindowInsetBottom() * (1f - hideSystemVerticalInsetsProgress));
                if (Build.VERSION.SDK_INT >= 29) {
                    inset += getAdditionalMandatoryOffsets();
                }
                if (!occupyNavigationBarWithoutKeyboard || inset > AndroidUtilities.navigationBarHeight + dp(10)) {
                    height -= inset;
                }
                navigationBarHeight = Math.min(inset, AndroidUtilities.navigationBarHeight);
            }
            // The edge-to-edge panel owns the physical bottom of the window.
            // Only its content reserves the navigation inset, not its surface.
            if (oriGramContentUnderNavigation && !keyboardVisible) {
                internalPaddingBottom = 0;
                height = getMeasuredHeight();
            }
            updateOriGramNavigationContentPadding();
            // A branded panel may paint its surface behind the navigation
            // bar, but its actual content must fit above the safe bottom edge.
            int safeBottom = getOriGramPanelSafeBottomInset();
            if (safeBottom > 0) {
                height = Math.min(height, Math.max(0, getMeasuredHeight() - safeBottom));
            }
            if (lastInsets != null) {
                width -= getRightInset() + getLeftInset();
            }
            isPortrait = width < height;

            if (containerView != null) {
                if (!fullWidth) {
                    int widthSpec;
                    if (AndroidUtilities.isTablet()) {
                        widthSpec = MeasureSpec.makeMeasureSpec((int) Math.min(dp(500), Math.min(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) * 0.8f) + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY);
                    } else {
                        widthSpec = MeasureSpec.makeMeasureSpec((getBottomSheetWidth(isPortrait, width, height)) + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY);
                    }
                    containerView.measure(widthSpec, MeasureSpec.makeMeasureSpec(Math.max(0, height), MeasureSpec.AT_MOST));
                } else {
                    containerView.measure(MeasureSpec.makeMeasureSpec(width + backgroundPaddingLeft * 2, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(Math.max(0, height), MeasureSpec.AT_MOST));
                }
            }
            int childCount = getChildCount();
            for (int i = 0; i < childCount; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE || child == containerView) {
                    continue;
                }
                if (child instanceof ItemOptions.DimView) {
                    measureChildWithMargins(child, MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), 0, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY), 0);
                    continue;
                }
                if (!onCustomMeasure(child, width, height)) {
                    measureChildWithMargins(child, MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), 0, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY), 0);
                }
            }
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            bottom -= internalPaddingBottom;

            onContainerLayout(left, top, right, bottom);

            layoutCount--;
            if (containerView != null) {
                int t = (bottom - top) - containerView.getMeasuredHeight();
                if (lastInsets != null) {
                    left += getLeftInset();
                    right -= getRightInset();
                    if (useSmoothKeyboard) {
                        t = 0;
                    } else if (!occupyNavigationBar) {
                        t -= lastInsets.getSystemWindowInsetBottom() * (1f - hideSystemVerticalInsetsProgress) - (drawNavigationBar ? 0 : getBottomInset());
                        if (Build.VERSION.SDK_INT >= 29) {
                            t -= getAdditionalMandatoryOffsets();
                        }
                    }
                }
                if (oriGramContentUnderNavigation && !keyboardVisible && !useSmoothKeyboard) {
                    t = bottom - top - containerView.getMeasuredHeight();
                }
                int safeBottom = getOriGramPanelSafeBottomInset();
                if (safeBottom > 0 && !useSmoothKeyboard) {
                    // The legacy drawNavigationBar path cancels the bottom
                    // inset in the position calculation. Clamp the panel to
                    // the physical safe edge instead, without counting an
                    // inset already reserved by internalPaddingBottom twice.
                    int safeEdge = bottom - top - Math.max(0, safeBottom - internalPaddingBottom);
                    t = Math.min(t, safeEdge - containerView.getMeasuredHeight());
                }
                int l = ((right - left) - containerView.getMeasuredWidth()) / 2;
                if (lastInsets != null) {
                    l += getLeftInset();
                }
                if (smoothKeyboardAnimationEnabled && startAnimationRunnable == null && keyboardChanged && !dismissed && (smoothKeyboardByBottom ? containerView.getBottom() != t + containerView.getMeasuredHeight() : containerView.getTop() != t) || smoothContainerViewLayoutUntil > 0 && System.currentTimeMillis() < smoothContainerViewLayoutUntil) {
                    containerView.setTranslationY(smoothKeyboardByBottom ? containerView.getBottom() - (t + containerView.getMeasuredHeight()) : containerView.getTop() - t);
                    onContainerViewTranslation();
                    onSmoothContainerViewLayout(containerView.getTranslationY());
                    if (keyboardContentAnimator != null) {
                        keyboardContentAnimator.cancel();
                    }
                    keyboardContentAnimator = ValueAnimator.ofFloat(containerView.getTranslationY(), 0);
                    keyboardContentAnimator.addUpdateListener(valueAnimator -> {
                        containerView.setTranslationY((Float) valueAnimator.getAnimatedValue());
                        onContainerViewTranslation();
                        onSmoothContainerViewLayout(containerView.getTranslationY());
                        invalidate();
                    });
                    keyboardContentAnimator.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            containerView.setTranslationY(0);
                            onContainerViewTranslation();
                            onSmoothContainerViewLayout(containerView.getTranslationY());
                            invalidate();
                        }
                    });
                    keyboardContentAnimator.setDuration(AdjustPanLayoutHelper.keyboardDuration).setInterpolator(AdjustPanLayoutHelper.keyboardInterpolator);
                    keyboardContentAnimator.start();
                    smoothContainerViewLayoutUntil = -1;
                }
                containerView.layout(l, t, l + containerView.getMeasuredWidth(), t + containerView.getMeasuredHeight());
            }

            final int count = getChildCount();
            for (int i = 0; i < count; i++) {
                final View child = getChildAt(i);
                if (child.getVisibility() == GONE || child == containerView) {
                    continue;
                }
                if (!onCustomLayout(child, left, top, right, bottom - (drawNavigationBar ? getBottomInset() : 0))) {
                    final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) child.getLayoutParams();

                    final int width = child.getMeasuredWidth();
                    final int height = child.getMeasuredHeight();

                    int childLeft;
                    int childTop;

                    int gravity = lp.gravity;
                    if (gravity == -1) {
                        gravity = Gravity.TOP | Gravity.LEFT;
                    }

                    final int absoluteGravity = gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
                    final int verticalGravity = gravity & Gravity.VERTICAL_GRAVITY_MASK;

                    switch (absoluteGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                        case Gravity.CENTER_HORIZONTAL:
                            childLeft = (right - left - width) / 2 + lp.leftMargin - lp.rightMargin;
                            break;
                        case Gravity.RIGHT:
                            childLeft = right - width - lp.rightMargin;
                            break;
                        case Gravity.LEFT:
                        default:
                            childLeft = lp.leftMargin;
                    }

                    switch (verticalGravity) {
                        case Gravity.CENTER_VERTICAL:
                            childTop = (bottom - top - height) / 2 + lp.topMargin - lp.bottomMargin;
                            break;
                        case Gravity.BOTTOM:
                            childTop = (bottom - top) - height - lp.bottomMargin;
                            break;
                        default:
                            childTop = lp.topMargin;
                    }
                    if (lastInsets != null) {
                        childLeft += getLeftInset();
                    }
                    child.layout(childLeft, childTop, childLeft + width, childTop + height);
                }
            }
            if (layoutCount == 0 && startAnimationRunnable != null && !waitingKeyboard) {
                AndroidUtilities.cancelRunOnUIThread(startAnimationRunnable);
                startAnimationRunnable.run();
                startAnimationRunnable = null;
            }
            if (waitingKeyboard && keyboardVisible) {
                if (startAnimationRunnable != null) {
                    AndroidUtilities.cancelRunOnUIThread(startAnimationRunnable);
                    startAnimationRunnable.run();
                }
                waitingKeyboard = false;
            }
            keyboardChanged = false;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent event) {
            if (usesOriGramModalGestures() || hasOriGramScrollableBody() && !oriGramHandleGesture) return false;
            if (canDismissWithSwipe() || oriGramHandleGesture || canSwipeToBack(event)) {
                return processTouchEvent(event, true);
            }
            return super.onInterceptTouchEvent(event);
        }

        @Override
        public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
            if (maybeStartTracking && !startedTracking) {
                onTouchEvent(null);
            }
            super.requestDisallowInterceptTouchEvent(disallowIntercept);
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        private final Paint internalBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (containerView != null && internalPaddingBottom > 0) {
                internalBackgroundPaint.setColor(internalBackgroundColor);
                canvas.drawRect(0,
                    getMeasuredHeight() - internalPaddingBottom + containerView.getTranslationY() - 1,
                    getMeasuredWidth(),
                    getMeasuredHeight() + containerView.getTranslationY(),
                    internalBackgroundPaint);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (navBarColorKey >= 0) {
                    backgroundPaint.setColor(getThemedColor(navBarColorKey));
                } else {
                    backgroundPaint.setColor(navBarColor);
                }
            } else {
                backgroundPaint.setColor(0xff000000);
            }
            // A navigation surface is a background, not a mask. When a
            // branded panel travels downward, its controls can pass behind
            // the system gesture indicator without being painted over.
            boolean contentOverNavigation = drawsOriGramContentOverNavigation();
            if (contentOverNavigation && !doNotOverlayNavigationBar
                    && !shouldOverlayCameraViewOverNavBar()) {
                drawNavigationBar(canvas, 1f);
            } else if (drawDoubleNavigationBar && !shouldOverlayCameraViewOverNavBar()) {
                drawNavigationBar(canvas, 1f);
            }
            if (!contentOverNavigation && backgroundPaint.getAlpha() < 255 && drawNavigationBar) {
                float translation = 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                    translation = Math.max(0, getBottomInset() - dist);
                }
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                canvas.save();
                canvas.clipRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, Region.Op.DIFFERENCE);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }

            if (!doNotOverlayNavigationBar) {
                if (!contentOverNavigation && !shouldOverlayCameraViewOverNavBar()) {
                    drawNavigationBar(canvas, (drawDoubleNavigationBar ? 0.7f * navigationBarAlpha : 1f));
                }
                if (drawNavigationBar && rightInset != 0 && rightInset > leftInset && fullWidth && AndroidUtilities.displaySize.x > AndroidUtilities.displaySize.y) {
                    canvas.drawRect(containerView.getRight() - backgroundPaddingLeft, containerView.getTranslationY(), containerView.getRight() + rightInset, getMeasuredHeight(), backgroundPaint);
                }

                if (drawNavigationBar && leftInset != 0 && leftInset > rightInset && fullWidth && AndroidUtilities.displaySize.x > AndroidUtilities.displaySize.y) {
                    canvas.drawRect(0, containerView.getTranslationY(), containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }
                if (containerView.getY() + containerView.getMeasuredHeight() < getMeasuredHeight()) {
                    backgroundPaint.setColor(getOriGramPanelSafeBottomInset() > 0
                            ? internalBackgroundColor : behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                    canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, containerView.getY() + containerView.getMeasuredHeight(), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }
            } else {
                if ((getMeasuredHeight() - containerView.getY() - containerView.getMeasuredHeight()) > dp(48)) {
                    backgroundPaint.setColor(behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                    canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, containerView.getY() + containerView.getMeasuredHeight(), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight(), backgroundPaint);
                }
            }
        }

        @Override
        protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
            if (child instanceof CameraView) {
                if (shouldOverlayCameraViewOverNavBar()) {
                    drawNavigationBar(canvas, 1f);
                }
                return super.drawChild(canvas, child, drawingTime);
            }
            return super.drawChild(canvas, child, drawingTime);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            boolean restore = false;
            if (!drawsOriGramContentOverNavigation() && backgroundPaint.getAlpha() < 255 && drawNavigationBar) {
                float translation = 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                    translation = Math.max(0, getBottomInset() - dist);
                }
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                canvas.save();
                canvas.clipRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, Region.Op.DIFFERENCE);
                restore = true;
            }
            super.onDraw(canvas);
            if (drawNavigationBar && lastInsets != null && keyboardHeight != 0) {
                backgroundPaint.setColor(behindKeyboardColorKey >= 0 ? getThemedColor(behindKeyboardColorKey) : behindKeyboardColor);
                canvas.drawRect(containerView.getLeft() + backgroundPaddingLeft, getMeasuredHeight() - keyboardHeight - (drawNavigationBar ? getBottomInset() : 0), containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() - (drawNavigationBar ? getBottomInset() : 0), backgroundPaint);
            }
            onContainerDraw(canvas);
            if (restore) {
                canvas.restore();
            }
        }

        public void drawNavigationBar(Canvas canvas, float alpha) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (navBarColorKey >= 0) {
                    backgroundPaint.setColor(getThemedColor(navBarColorKey));
                } else {
                    backgroundPaint.setColor(navBarColor);
                }
            } else {
                backgroundPaint.setColor(0xff000000);
            }
            if (transitionFromRight && containerView.getVisibility() != View.VISIBLE) {
                return;
            }
            if ((drawNavigationBar && bottomInset != 0) || currentPanTranslationY != 0) {
                float translation = 0;
                int navBarHeight = drawNavigationBar ? getBottomInset() : 0;
                if (scrollNavBar || Build.VERSION.SDK_INT >= 29 && getAdditionalMandatoryOffsets() > 0) {
                    if (drawDoubleNavigationBar) {
                        translation = Math.max(0, Math.min(navBarHeight - currentPanTranslationY, containerView.getTranslationY()));
                    } else {
                        float dist = containerView.getMeasuredHeight() - containerView.getTranslationY();
                        translation = Math.max(0, getBottomInset() - dist);
                    }
                }
                int wasAlpha = backgroundPaint.getAlpha();
                if (transitionFromRight) {
                    alpha *= containerView.getAlpha();
                }
                int left = transitionFromRight ? (int) containerView.getX() : containerView.getLeft();
                if (alpha < 1f) {
                    backgroundPaint.setAlpha((int) (wasAlpha * alpha));
                }
                canvas.drawRect(left + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, backgroundPaint);
                backgroundPaint.setAlpha(wasAlpha);

                if (overlayDrawNavBarColor != 0) {
                    backgroundPaint.setColor(overlayDrawNavBarColor);
                    wasAlpha = backgroundPaint.getAlpha();
                    float addAlpha = AndroidUtilities.getNavigationBarThirdButtonsFactor(navBarHeight);
                    if (alpha < 1f) {
                        backgroundPaint.setAlpha((int) (wasAlpha * alpha * addAlpha));
                        translation = 0;
                    }
                    if (backgroundPaint.getAlpha() > 0) {
                        canvas.drawRect(left + backgroundPaddingLeft, getMeasuredHeight() - navBarHeight + translation - currentPanTranslationY, containerView.getRight() - backgroundPaddingLeft, getMeasuredHeight() + translation, backgroundPaint);
                    }
                    backgroundPaint.setAlpha(wasAlpha);
                }
            }
        }
    }

    protected int getBottomSheetWidth(boolean isPortrait, int width,int height) {
        return isPortrait ? width : (int) Math.max(width * 0.8f, Math.min(dp(480), width));
    }

    protected boolean shouldOverlayCameraViewOverNavBar() {
        return false;
    }

    public void setHideSystemVerticalInsets(boolean hideSystemVerticalInsets) {
        ValueAnimator animator = ValueAnimator.ofFloat(hideSystemVerticalInsetsProgress, hideSystemVerticalInsets ? 1f : 0f).setDuration(180);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(animation -> {
            hideSystemVerticalInsetsProgress = (float) animation.getAnimatedValue();
            container.requestLayout();
            containerView.requestLayout();
        });
        animator.start();
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private int getAdditionalMandatoryOffsets() {
        if (!calcMandatoryInsets || lastInsets == null) {
            return 0;
        }
        Insets insets = lastInsets.getSystemGestureInsets();
        return !keyboardVisible && drawNavigationBar && insets != null && (insets.left != 0 || insets.right != 0) ? insets.bottom : 0;
    }

    protected void onContainerLayout(int l, int t, int r, int b) {

    }

    public boolean isKeyboardVisible() {
        return keyboardVisible;
    }

    public int getSystemBottomInset() {
        return lastInsets != null ? lastInsets.getSystemWindowInsetBottom() : 0;
    }

    public interface BottomSheetDelegateInterface {
        void onOpenAnimationStart();
        void onOpenAnimationEnd();
        boolean canDismiss();
    }

    public void setCalcMandatoryInsets(boolean value) {
        calcMandatoryInsets = value;
        drawNavigationBar = value;
    }

    protected final GlassEngine glassEngine = new GlassEngine();

    /* Glass menus: a menu growing out of a button of the sheet, as the menus of the simple headers */

    @Nullable
    private SimpleActionBarMenuOverlay simpleMenuOverlay;
    @Nullable
    private BaseFragmentSimpleGlass simpleMenuGlass;
    @Nullable
    private SimpleButtonMenuHost simpleButtonMenuHost;

    /**
     * The layer where the glass menus of this sheet open, above the sheet. Its glass has its own engine (the sheets'
     * {@link #glassEngine} has their own listeners) and blurs the sheet under the menu.
     */
    public SimpleActionBarMenuOverlay getSimpleMenuOverlay() {
        if (simpleMenuOverlay == null) {
            final GlassEngine engine = new GlassEngine();
            engine.setRoot(container);
            simpleMenuGlass = new BaseFragmentSimpleGlass(engine, () -> getThemedColor(Theme.key_dialogBackground));
            simpleMenuGlass.setViews(container, null, resourcesProvider);
            simpleMenuGlass.setCapture((canvas, position) -> {
                final View sheet = containerView;
                if (sheet == null || sheet.getVisibility() != View.VISIBLE || sheet.getParent() != container) {
                    return;
                }
                canvas.save();
                canvas.translate(sheet.getX(), sheet.getY());
                sheet.draw(canvas);
                canvas.restore();
            });
            simpleMenuOverlay = new SimpleActionBarMenuOverlay(getContext());
            container.addView(simpleMenuOverlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        }
        return simpleMenuOverlay;
    }

    /** The glass of {@link #getSimpleMenuOverlay()}, for hosts of its menus. */
    public BaseFragmentSimpleGlass getSimpleMenuGlass() {
        getSimpleMenuOverlay();
        return simpleMenuGlass;
    }

    /**
     * Shows the menu of {@code options} growing out of {@code button}, a button without glass of its own (an icon);
     * the rows dismissing it pour it back into the button. Without the button laid out, as a popup.
     */
    public void showSimpleMenu(View button, ItemOptions options) {
        showSimpleMenu(button, options, false);
    }

    /**
     * As {@link #showSimpleMenu(View, ItemOptions)}; with {@code down} the menu always grows down out of the button
     * and rises over it only as far as it has to, staying on the screen.
     */
    public void showSimpleMenu(View button, ItemOptions options, boolean down) {
        if (!(options.getLayout() instanceof ActionBarPopupWindow.ActionBarPopupWindowLayout) || !button.isAttachedToWindow() || button.getWidth() <= 0 || !container.isAttachedToWindow()) { // not isLaidOut(): reset when the sheet's screen comes back
            options.show();
            return;
        }
        final SimpleActionBarMenuOverlay overlay = getSimpleMenuOverlay();
        if (overlay.isOpened()) {
            return;
        }
        if (simpleButtonMenuHost == null) {
            simpleButtonMenuHost = new SimpleButtonMenuHost(overlay, simpleMenuGlass, resourcesProvider);
        }
        simpleButtonMenuHost.setButton(button);
        simpleButtonMenuHost.setMenuDown(down);
        // without a popup window ItemOptions#dismiss only runs this
        options.setOnDismiss(() -> overlay.close(true));
        overlay.open(simpleButtonMenuHost, (ActionBarPopupWindow.ActionBarPopupWindowLayout) options.getLayout());
    }

    /** Whether a glass menu of this sheet is on screen (opening, open or closing). */
    public boolean isSimpleMenuShown() {
        return simpleMenuOverlay != null && simpleMenuOverlay.getVisibility() == View.VISIBLE;
    }

    public static class BottomSheetDelegate implements BottomSheetDelegateInterface {
        @Override
        public void onOpenAnimationStart() {

        }

        @Override
        public void onOpenAnimationEnd() {

        }

        @Override
        public boolean canDismiss() {
            return true;
        }
    }

    public static class BottomSheetCell extends FrameLayout {

        private final Theme.ResourcesProvider resourcesProvider;
        private AnimatedEmojiSpan.TextViewEmojis textView;
        private ImageView imageView;
        private ImageView imageView2;
        int currentType;

        public BottomSheetCell(Context context, int type) {
            this(context, type, null);
        }

        public BottomSheetCell(Context context, int type, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            currentType = type;
            if (type != Builder.CELL_TYPE_CALL) {
                setBackgroundDrawable(Theme.getSelectorDrawable(false, resourcesProvider));
            }
            //setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView, Theme.key_dialogIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
            addView(imageView, LayoutHelper.createFrame(56, 48, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT)));

            imageView2 = new ImageView(context);
            imageView2.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView2, Theme.key_radioBackgroundChecked, resourcesProvider, PorterDuff.Mode.SRC_IN);
            addView(imageView2, LayoutHelper.createFrame(56, 48, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)));

            textView = new AnimatedEmojiSpan.TextViewEmojis(context);
            textView.setLines(1);
            textView.setSingleLine(true);
            textView.setGravity(Gravity.CENTER_HORIZONTAL);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            if (type == 0 || type == Builder.CELL_TYPE_CALL) {
                ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL));
            } else if (type == 1) {
                textView.setGravity(Gravity.CENTER);
                ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                textView.setTypeface(AndroidUtilities.bold());
                addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            } else if (type == 2) {
                textView.setGravity(Gravity.CENTER);
                ThemeBind.textColor(textView, Theme.key_featuredStickers_buttonText, resourcesProvider);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                textView.setTypeface(AndroidUtilities.bold());
                textView.setBackground(Theme.AdaptiveRipple.filledRect(getThemedColor(Theme.key_featuredStickers_addButton), 6));
                addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, 16, 16, 16, 16));
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int height = currentType == 2 ? 80 : 48;
            if (currentType == 0) {
                widthMeasureSpec = MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY);
            }
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(height), MeasureSpec.EXACTLY));
        }

        public void setTextColor(int color) {
            textView.setTextColor(color);
        }

        public void setIconColor(int color) {
            imageView.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
        }

        public void setGravity(int gravity) {
            textView.setGravity(gravity);
        }

        public void setTextAndIcon(CharSequence text, int icon) {
            setTextAndIcon(text, icon, null, false);
        }

        public void setTextAndIcon(CharSequence text, Drawable icon) {
            setTextAndIcon(text, 0, icon, false);
        }

        public void setTextAndIcon(CharSequence text, int icon, Drawable drawable, boolean bigTitle) {
            textView.setText(text);
            if (icon != 0 || drawable != null) {
                if (drawable != null) {
                    imageView.setImageDrawable(drawable);
                } else {
                    imageView.setImageResource(icon);
                }
                imageView.setVisibility(VISIBLE);
                if (bigTitle) {
                    textView.setPadding(dp(LocaleController.isRTL ? 21 : 72), 0, dp(LocaleController.isRTL ? 72 : 21), 0);
                    imageView.setPadding(LocaleController.isRTL ? 0 : dp(5), 0, LocaleController.isRTL ? dp(5) : 5, 0);
                } else {
                    textView.setPadding(dp(LocaleController.isRTL ? 16 : 72), 0, dp(LocaleController.isRTL ? 72 : 16), 0);
                    imageView.setPadding(0, 0, 0, 0);
                }
            } else {
                imageView.setVisibility(INVISIBLE);
                textView.setPadding(dp(bigTitle ? 21 : 16), 0, dp(bigTitle ? 21 : 16), 0);
            }
        }

        private boolean checked;
        public void setChecked(boolean checked) {
            imageView2.setImageResource((this.checked = checked) ? R.drawable.checkbig : 0);
        }

        public boolean isChecked() {
            return checked;
        }

        public AnimatedEmojiSpan.TextViewEmojis getTextView() {
            return textView;
        }

        public ImageView getImageView() {
            return imageView;
        }

        protected int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }

        public boolean isSelected = false;

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (isSelected) {
                info.setSelected(true);
            }
        }
    }

    public void setAllowNestedScroll(boolean value) {
        allowNestedScroll = value;
        if (!allowNestedScroll && containerView != null) {
            containerView.setTranslationY(0);
            onContainerViewTranslation();
        }
    }

    public BottomSheet(Context context, boolean needFocus) {
        this(context, needFocus, null);
    }
    
    public BottomSheet(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider) {
        this(context, needFocus, false, resourcesProvider);
    }

    public BottomSheet(Context context, boolean needFocus, boolean edgeToEdge, Theme.ResourcesProvider resourcesProvider) {
        this(context, needFocus, edgeToEdge ? EdgeToEdge.V1 : EdgeToEdge.NONE, resourcesProvider);
    }

    public BottomSheet(Context context, boolean needFocus, EdgeToEdge edgeToEdge, Theme.ResourcesProvider resourcesProvider) {
        super(context, R.style.TransparentDialog);
        this.resourcesProvider = resourcesProvider;
        if (BuildConfig.DEBUG_PRIVATE_VERSION) {
            LeakDetector.getInstance().add(this);
        }

        if (edgeToEdge == EdgeToEdge.V2) {
            AndroidUtilities.enableEdgeToEdge(getWindow());
            drawNavigationBar = false;
            doNotOverlayNavigationBar = false;
            drawDoubleNavigationBar = false;
        }

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            if (edgeToEdge != EdgeToEdge.NONE) {
                focusableSoftInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            }
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        }
        ViewConfiguration vc = ViewConfiguration.get(context);
        touchSlop = vc.getScaledTouchSlop();

        Rect padding = new Rect();
        shadowDrawable = new FilterTrackingDrawable(context.getResources().getDrawable(R.drawable.sheet_shadow_round).mutate());
        shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(internalBackgroundColor = getThemedColor(Theme.key_dialogBackground), PorterDuff.Mode.MULTIPLY));
        shadowDrawable.getPadding(padding);
        backgroundPaddingLeft = padding.left;
        backgroundPaddingTop = padding.top;

        container = new ContainerView(getContext()) {
            @Override
            public boolean drawChild(Canvas canvas, View child, long drawingTime) {
                // The resting layout keeps controls above the navigation inset.
                // During a downward drag or dismiss animation the whole sheet
                // must travel behind the transparent system gesture indicator,
                // rather than disappearing at a stationary clipping boundary.
                int safeBottom = child == containerView && child.getTranslationY() <= 0f
                        ? getOriGramPanelSafeBottomInset() : 0;
                int save = canvas.save();
                try {
                    if (safeBottom > 0) {
                        canvas.clipRect(0, 0, getWidth(), Math.max(0, getHeight() - safeBottom));
                    }
                    return super.drawChild(canvas, child, drawingTime);
                } catch (Exception e) {
                    FileLog.e(e);
                } finally {
                    canvas.restoreToCount(save);
                }
                return true;
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                mainContainerDispatchDraw(canvas);
                // Separate dialog windows own the rain and lightning layer.
                // Attached sheets share the activity weather canvas.
                if (containerView != null) {
                    if (containerView.getVisibility() == View.VISIBLE && attachedFragment != null) {
                        org.telegram.ui.Components.OriGramSnowEngine.registerSheetFallOccluder(containerView,
                                backgroundPaddingLeft, backgroundPaddingTop, containerView.getWidth() - backgroundPaddingLeft,
                                containerView.getHeight(), dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP));
                    } else {
                        org.telegram.ui.Components.OriGramSnowEngine.clearFallOccluder(containerView);
                    }
                }
                boolean media = org.telegram.ui.PhotoViewer.hasInstance() && org.telegram.ui.PhotoViewer.getInstance().hasOpaqueWeatherOverlay();
                org.telegram.ui.Components.OriGramSnowEngine.drawSheetWeather(canvas, this,
                        attachedFragment == null && !media && containerView != null && containerView.getVisibility() == View.VISIBLE
                                && containerView.getY() < getHeight() && containerView.getY() + containerView.getHeight() > 0,
                        containerView, backgroundPaddingLeft, backgroundPaddingTop);
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if (org.telegram.ui.Components.OriGramFrostEngine.onTouch(this, event)) return true;
                org.telegram.ui.Components.OriGramFloodEngine.onOverlayTouch(this, event);
                // Scope snow interaction to the actual foreground panel, not the
                // full-screen scrim or a smaller capsule behind this sheet.
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    final boolean inside = containerView != null && containerView.getVisibility() == View.VISIBLE
                            && event.getX() >= containerView.getX() + backgroundPaddingLeft
                            && event.getX() < containerView.getX() + containerView.getWidth() - backgroundPaddingLeft
                            && event.getY() >= containerView.getY() + backgroundPaddingTop - dp(2)
                            && event.getY() < containerView.getY() + containerView.getHeight();
                    org.telegram.ui.Components.OriGramSnowEngine.onSheetObjectTouch(containerView, event,
                            inside, !oriGramInteractiveBackground && !oriGramInteractiveAttached);
                }
                return super.dispatchTouchEvent(event);
            }

            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                lastInsets = null;
                container.requestApplyInsets();
            }

            @Override
            protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                Bulletin.addDelegate(this, new Bulletin.Delegate() {
                    @Override
                    public int getTopOffset(int tag) {
                        return AndroidUtilities.statusBarHeight;
                    }

                    @Override
                    public int getBottomOffset(int tag) {
                        return getBulletinBottomOffset();
                    }
                });
            }

            @Override
            protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                org.telegram.ui.Components.OriGramSnowEngine.releaseWeatherOverlay(this);
                Bulletin.removeDelegate(this);
            }
        };
        container.setClipChildren(false);
        container.setClipToPadding(false);
        container.setBackground(backDrawable);
        focusable = needFocus;
        if (edgeToEdge == EdgeToEdge.NONE) {
            container.setFitsSystemWindows(true);
            container.setOnApplyWindowInsetsListener((v, insets) -> {
                processLegacyContainerInsets(insets);
                if (Build.VERSION.SDK_INT >= 30) {
                    return WindowInsets.CONSUMED;
                } else {
                    return insets.consumeSystemWindowInsets();
                }
            });
        }
        if (Build.VERSION.SDK_INT >= 30) {
            container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } else {
            container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }

        backDrawable.setAlpha(0);

        if (edgeToEdge == EdgeToEdge.V2) {
            ViewCompat.setOnApplyWindowInsetsListener(container, this::onApplyWindowInsetsToRoot);
        }
    }

    protected void processLegacyContainerInsets(WindowInsets insets) {
        if (insets == null) {
            return;
        }

        int newTopInset = insets.getSystemWindowInsetTop();
        if ((newTopInset != 0 || AndroidUtilities.isInMultiwindow) && statusBarHeight != newTopInset) {
            statusBarHeight = newTopInset;
        }
        lastInsets = insets;
        container.requestLayout();
        onInsetsChanged();
    }

    protected void onInsetsChanged() {

    }

    @Nullable
    protected WindowInsets getLastInsets() {
        return lastInsets;
    }

    protected void mainContainerDispatchDraw(Canvas canvas) {

    }

    public void fixNavigationBar() {
        fixNavigationBarKey(Theme.key_windowBackgroundGray);
    }

    public void fixNavigationBar(int bgColor) {
        drawNavigationBar = !occupyNavigationBar;
        drawDoubleNavigationBar = true;
        scrollNavBar = true;
        navBarColorKey = -1;
        fixedNavBarColorKey = -1;
        setOverlayNavBarColor(navBarColor = bgColor);
    }

    private int fixedNavBarColorKey = -1;

    /** like fixNavigationBar(int), but the color follows theme switches (until the navigation bar color is set otherwise) */
    public void fixNavigationBarKey(int key) {
        fixNavigationBar(getThemedColor(key));
        fixedNavBarColorKey = key;
    }

    /** re-reads the background / navigation bar colors that came from theme keys */
    private boolean usesOriGramNavigationSurface() {
        return oriGramDragHandle && !oriGramInteractiveBackground && !occupyNavigationBar
                && !occupyNavigationBarWithoutKeyboard && !doNotOverlayNavigationBar;
    }

    /** Bottom content edge for standard OriGram panels. Explicit edge-to-edge
     * scroll hosts own their own content inset and must not be padded twice. */
    private int getOriGramPanelSafeBottomInset() {
        if (!keepsOriGramStateOnActivityPause() || oriGramContentUnderNavigation
                || occupyNavigationBar || occupyNavigationBarWithoutKeyboard) return 0;
        return resolveOriGramNavigationInset();
    }

    /** Read actual window navigation insets, even for custom containers and
     * fragment-hosted dialogs whose own insets may have been consumed. */
    private int resolveOriGramNavigationInset() {
        if (keyboardVisible) return 0;
        int inset = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsets root = container == null ? null : container.getRootWindowInsets();
            if (root != null && root.isVisible(WindowInsets.Type.ime())) return 0;
            if (lastInsets != null && lastInsets.isVisible(WindowInsets.Type.ime())) return 0;
            final int types = WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout();
            if (root != null) inset = root.getInsets(types).bottom;
            if (lastInsets != null) inset = Math.max(inset, lastInsets.getInsets(types).bottom);
            if (inset == 0) {
                Activity host = attachedFragment != null ? attachedFragment.getParentActivity()
                        : oriGramBackHost != null ? oriGramBackHost
                        : oriGramActivityBackOwner != null ? oriGramActivityBackOwner
                        : AndroidUtilities.findActivity(getContext());
                WindowInsets hostInsets = host == null || host.getWindow() == null ? null
                        : host.getWindow().getDecorView().getRootWindowInsets();
                if (hostInsets != null && !hostInsets.isVisible(WindowInsets.Type.ime())) {
                    inset = hostInsets.getInsets(types).bottom;
                }
                if (inset == 0 && root == null && lastInsets == null && hostInsets == null) {
                    inset = AndroidUtilities.navigationBarHeight;
                }
            }
        } else if (lastInsets != null) {
            inset = lastInsets.getSystemWindowInsetBottom();
        }
        return Math.max(0, Math.round(inset * (1f - hideSystemVerticalInsetsProgress)));
    }

    /** The system gesture indicator stays above the app, but the app must
     * not mask translating panel content with a second navigation surface. */
    private boolean drawsOriGramContentOverNavigation() {
        return Build.VERSION.SDK_INT >= 30 && getOriGramPanelSafeBottomInset() > 0;
    }

    /** Draw under the system gesture inset using the sheet's actual surface, not the host screen. */
    private void syncOriGramNavigationSurface() {
        if (oriGramContentUnderNavigation) {
            // The scroll surface itself owns the gesture inset. Do not paint a
            // separate opaque strip or reduce its measured height.
            occupyNavigationBarWithoutKeyboard = true;
            drawNavigationBar = false;
            drawDoubleNavigationBar = false;
            doNotOverlayNavigationBar = true;
            scrollNavBar = false;
            navBarColorKey = fixedNavBarColorKey = -1;
            navBarColor = internalBackgroundColor | 0xff000000;
            overlayDrawNavBarColor = 0;
            if (container != null) container.invalidate();
            if (attachedFragment == null && getWindow() != null) {
                AndroidUtilities.setNavigationBarColor(this, Color.TRANSPARENT, false);
                if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
                AndroidUtilities.setLightNavigationBar(this, AndroidUtilities.computePerceivedBrightness(navBarColor) > .721);
            }
            return;
        }
        if (!usesOriGramNavigationSurface()) return;
        drawNavigationBar = true;
        drawDoubleNavigationBar = false;
        scrollNavBar = true;
        navBarColorKey = -1;
        fixedNavBarColorKey = -1;
        navBarColor = internalBackgroundColor | 0xff000000;
        overlayDrawNavBarColor = 0;
        if (container != null) container.invalidate();
        if (attachedFragment == null && getWindow() != null) {
            // Modern edge-to-edge windows draw the inset themselves; older windows need the actual bar color.
            AndroidUtilities.setNavigationBarColor(this, Build.VERSION.SDK_INT >= 30 ? android.graphics.Color.TRANSPARENT : navBarColor, false);
            if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
            AndroidUtilities.setLightNavigationBar(this, AndroidUtilities.computePerceivedBrightness(navBarColor) > .721);
        }
    }

    private void updateThemedSheetColors() {
        if (backgroundColorKey >= 0 && shadowDrawable != null && themedBackgroundFilter != null && shadowDrawable.getColorFilter() == themedBackgroundFilter) {
            final int themed = getThemedColor(backgroundColorKey);
            final int color = oriGramDragHandle ? themed | 0xff000000 : themed;
            if (color != internalBackgroundColor) {
                shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
                internalBackgroundColor = color;
                syncOriGramNavigationSurface();
                if (container != null) {
                    container.invalidate();
                }
                if (containerView != null) {
                    containerView.invalidate();
                }
            }
        }
        if (fixedNavBarColorKey >= 0 && navBarColorKey < 0 && overlayDrawNavBarColor == navBarColor) {
            final int color = getThemedColor(fixedNavBarColorKey);
            if (color != navBarColor) {
                overlayDrawNavBarColor = navBarColor = color;
                if (container != null) {
                    container.invalidate();
                }
                final boolean light = AndroidUtilities.computePerceivedBrightness(color) > .721;
                if (attachedFragment != null) {
                    AndroidUtilities.setLightNavigationBar(getWindowView(), light);
                } else {
                    AndroidUtilities.setNavigationBarColor(this, color, false);
                    AndroidUtilities.setLightNavigationBar(this, light);
                }
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        onCreateInternal();
    }

    private void onCreateInternal() {

        Window window = null;
        if (attachedFragment != null) {
            attachedFragment.addSheet(this);
            if (attachedFragment.getLayoutContainer() == null) return;

            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (oriGramInteractiveAttached || oriGramModalAttached) {
                AndroidUtilities.removeFromParent(container);
                attachedFragment.getLayoutContainer().addView(container, new FrameLayout.LayoutParams(-1, -1));
                container.requestApplyInsets();
            } else if (imm.hideSoftInputFromWindow(attachedFragment.getLayoutContainer().getWindowToken(), InputMethodManager.HIDE_NOT_ALWAYS)) {
                AndroidUtilities.runOnUIThread(() -> {
                    AndroidUtilities.removeFromParent(container);
                    attachedFragment.getLayoutContainer().addView(container);
                }, 80);
            } else {
                AndroidUtilities.removeFromParent(container);
                attachedFragment.getLayoutContainer().addView(container);
            }

        } else {
            window = getWindow();
            window.setWindowAnimations(R.style.DialogNoAnimation);
            setContentView(container, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (useLightStatusBar && Build.VERSION.SDK_INT >= 23) {
            int color = Theme.getColor(Theme.key_actionBarDefault, null, true);
            if (color == 0xffffffff) {
                int flags = container.getSystemUiVisibility();
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                container.setSystemUiVisibility(flags);
            }
        }
        if (useLightNavBar && Build.VERSION.SDK_INT >= 26) {
            AndroidUtilities.setLightNavigationBar(this, false);
        }

        if (containerView == null) {
            containerView = new FrameLayout(getContext()) {
                private final Paint dragHandlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                private final OriGramSheetMotion.TopRim topRim = new OriGramSheetMotion.TopRim();

                @Override
                protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    if (org.telegram.ui.Components.OriGramSnowEngine.decorationsBelowSnow()) {
                    org.telegram.ui.Components.OriGramSnowEngine.drawSheetGarland(canvas, this,
                            backgroundPaddingLeft, backgroundPaddingTop, getWidth() - backgroundPaddingLeft,
                            1f, oriGramDragHandle ? dp(28) : 0f);
                    }
                    org.telegram.ui.Components.OriGramSnowEngine.drawSurfaceCap(canvas, this,
                            backgroundPaddingLeft, backgroundPaddingTop, getWidth() - backgroundPaddingLeft,
                            getHeight(), dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), 1f);
                    if (!org.telegram.ui.Components.OriGramSnowEngine.decorationsBelowSnow()) {
                    org.telegram.ui.Components.OriGramSnowEngine.drawSheetGarland(canvas, this,
                            backgroundPaddingLeft, backgroundPaddingTop, getWidth() - backgroundPaddingLeft,
                            1f, oriGramDragHandle ? dp(28) : 0f);
                    }
                    if (oriGramDragHandle) {
                        topRim.drawNativeSheet(canvas, backgroundPaddingLeft, backgroundPaddingTop,
                                getWidth() - backgroundPaddingLeft, internalBackgroundColor);
                        drawOriGramSharedHandle(canvas, dragHandlePaint, getWidth() / 2f, backgroundPaddingTop + dp(5));
                    }
                }

                @Override
                public boolean hasOverlappingRendering() {
                    return false;
                }

                @Override
                public void setTranslationY(float translationY) {
                    super.setTranslationY(translationY);
                    if (topBulletinContainer != null) {
                        topBulletinContainer.setTranslationY(-(container.getHeight() - containerView.getY()) + backgroundPaddingTop);
                    }
                    onContainerTranslationYChanged(translationY);
                }
            };
            containerView.setBackgroundDrawable(shadowDrawable);
            containerView.setPadding(backgroundPaddingLeft,
                    (applyTopPadding ? dp(8) : 0) + backgroundPaddingTop - 1 + (oriGramDragHandle && !oriGramContentBehindHandle ? dp(oriGramCompactHandlePadding ? 12 : 16) : 0),
                    backgroundPaddingLeft, (applyBottomPadding ? dp(8) : 0));
        }
        containerView.setVisibility(View.INVISIBLE);
        container.addView(containerView, 0, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        if (topBulletinContainer == null) {
            topBulletinContainer = new FrameLayout(getContext());
            container.addView(topBulletinContainer, container.indexOfChild(containerView) + 1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));
        }

        int topOffset = 0;
        if (title != null) {
            titleView = new TextView(getContext()) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                    if (multipleLinesTitle) {
                        int topOffset = getMeasuredHeight() + (oriGramDragHandle ? dp(8) : 0);
                        if (customView != null) {
                            ((ViewGroup.MarginLayoutParams) customView.getLayoutParams()).topMargin = topOffset;
                        } else if (containerView != null) {
                            for (int i = 1; i < containerView.getChildCount(); ++i) {
                                View child = containerView.getChildAt(i);
                                if (child instanceof BottomSheetCell) {
                                    ((ViewGroup.MarginLayoutParams) child.getLayoutParams()).topMargin = topOffset;
                                    topOffset += dp(48);
                                }
                            }
                        }
                    }
                }
            };
            int height = 48;
            titleView.setText(title);
            if (bigTitle) {
                ThemeBind.textColor(titleView, Theme.key_dialogTextBlack, resourcesProvider);
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
                titleView.setTypeface(AndroidUtilities.bold());
                titleView.setPadding(dp(21), dp(multipleLinesTitle ? 14 : 6), dp(21), dp(8));
            } else {
                ThemeBind.textColor(titleView, Theme.key_dialogTextGray2, resourcesProvider);
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
                titleView.setPadding(dp(16), dp(multipleLinesTitle ? 8 : 0), dp(16), dp(8));
            }
            if (multipleLinesTitle) {
                titleView.setSingleLine(false);
                titleView.setMaxLines(5);
                titleView.setEllipsize(TextUtils.TruncateAt.END);
            } else {
                titleView.setLines(1);
                titleView.setSingleLine(true);
                titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            }
            titleView.setGravity(Gravity.CENTER_VERTICAL);
            if (oriGramDragHandle) {
                titleView.setGravity(Gravity.CENTER);
                titleView.setTypeface(AndroidUtilities.bold());
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
                titleView.setPadding(dp(12), multipleLinesTitle ? dp(8) : 0, dp(12), multipleLinesTitle ? dp(8) : 0);
                ThemeBind.textColor(titleView, Theme.key_dialogTextBlack, resourcesProvider);
                org.telegram.ui.Components.OriGramPreviewEditor.styleHeaderCapsule(titleView, resourcesProvider);
                containerView.addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT,
                        multipleLinesTitle ? ViewGroup.LayoutParams.WRAP_CONTENT : 40, Gravity.TOP, 12, 0, 12, 8));
            } else {
                containerView.addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, multipleLinesTitle ? ViewGroup.LayoutParams.WRAP_CONTENT : height));
            }
            titleView.setOnTouchListener((v, event) -> true);
            topOffset += height;
        }
        if (customView != null) {
            if (customView.getParent() != null) {
                ViewGroup viewGroup = (ViewGroup) customView.getParent();
                viewGroup.removeView(customView);
            }
            if (!useBackgroundTopPadding) {
                containerView.setClipToPadding(false);
                containerView.setClipChildren(false);
                container.setClipToPadding(false);
                container.setClipChildren(false);
                containerView.addView(customView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, customViewGravity, 0, topOffset, 0, 0));
                ((ViewGroup.MarginLayoutParams) customView.getLayoutParams()).topMargin = -backgroundPaddingTop + dp(topOffset);
            } else {
                containerView.addView(customView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, customViewGravity, 0, topOffset, 0, 0));
            }
        } else {
            if (items != null) {
                FrameLayout rowLayout = null;
                int lastRowLayoutNum = 0;
                for (int a = 0; a < items.length; a++) {
                    if (items[a] == null) {
                        continue;
                    }
                    BottomSheetCell cell = new BottomSheetCell(getContext(), cellType, resourcesProvider);
                    cell.setTextAndIcon(items[a], itemIcons != null ? itemIcons[a] : 0, null, bigTitle);
                    containerView.addView(cell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.LEFT | Gravity.TOP, 0, topOffset, 0, 0));
                    topOffset += 48;
                    cell.setTag(a);
                    cell.setOnClickListener(v -> dismissWithButtonClick((Integer) v.getTag()));
                    itemViews.add(cell);
                }
            }
        }

        if (attachedFragment != null) {

        } else if (window != null) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = ViewGroup.LayoutParams.MATCH_PARENT;
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.dimAmount = 0;
            params.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            if (focusable) {
                params.softInputMode = focusableSoftInputMode;
            } else if (oriGramActivityBackOwner != null) {
                params.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                params.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            } else {
                params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            }
            if (isFullscreen) {
                params.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                    WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR |
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
                params.flags |= WindowManager.LayoutParams.FLAG_FULLSCREEN;
                container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN);
            }
            params.height = ViewGroup.LayoutParams.MATCH_PARENT;
            // same as the activity window: SHORT_EDGES keeps the window out of a cutout on a long edge (e.g. top in landscape), so it ends up below the status bar
            AndroidUtilities.applyEdgeToEdgeLayoutParams(params);
            window.setAttributes(params);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (supportsOriGramPredictiveBack() && attachedFragment == null) {
            clearOriGramBackRoute();
            Activity owner = oriGramActivityBackOwner != null ? oriGramActivityBackOwner : oriGramBackHost;
            if (owner == null && oriGramWindowHost != null) owner = oriGramWindowHost.getParentActivity();
            if (owner == null) owner = AndroidUtilities.findActivity(getContext());
            oriGramBackCleanup = OriGramSheetMotion.registerPredictiveBack(
                    getWindow(), owner, this::createOriGramBackMotion, this::onBackPressed);
        }
    }

    private void clearOriGramBackRoute() {
        if (oriGramBackCleanup != null) {
            Runnable cleanup = oriGramBackCleanup;
            oriGramBackCleanup = null;
            cleanup.run();
        }
    }

    @Override
    protected void onStop() {
        clearOriGramBackRoute();
        super.onStop();
    }

    /** Route Back to this dialog even when its themed context hides the host.
     * Unlike setOriGramActivityBackOwner this does not change window focus or IME flags. */
    public void setOriGramBackHost(Activity host) {
        oriGramBackHost = host;
    }

    /** Keep a non-input window above the Activity's navigation chrome while
     * allowing the Activity to receive the actual predictive gesture. */
    public void setOriGramActivityBackOwner(Activity owner) {
        oriGramActivityBackOwner = Build.VERSION.SDK_INT >= 34 && owner instanceof LaunchActivity ? owner : null;
        if (getWindow() != null && !focusable && oriGramActivityBackOwner != null) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        }
    }

    public void setOriGramPredictiveBackRequested(boolean requested) {
        oriGramPredictiveBackRequested = requested;
    }

    public boolean supportsOriGramPredictiveBack() {
        return oriGramPredictiveBackRequested || keepsOriGramStateOnActivityPause();
    }

    private boolean isOriGramInputImeVisible() {
        return focusable && OriGramSheetMotion.isImeVisible(container, isKeyboardVisible());
    }

    private void hideOriGramInputIme() {
        if (container == null) return;
        View focus = container.findFocus();
        AndroidUtilities.hideKeyboard(focus != null ? focus : container);
    }

    public OriGramSheetMotion.BackMotion createOriGramBackMotion() {
        boolean imeVisible = isOriGramInputImeVisible();
        if (oriGramModalChild != null) return null;
        if (supportsOriGramPredictiveBack() && !dismissed && imeVisible) {
            // On some devices the Activity/dialog receives Back instead of the IME.
            // Latch the keyboard as owner until this gesture commits or cancels.
            return OriGramSheetMotion.BackMotion.consume(container, this::hideOriGramInputIme);
        }
        if (!supportsOriGramPredictiveBack() || dismissed || currentSheetAnimationType == 2
                || transitionFromRight || simpleMenuOverlay != null && simpleMenuOverlay.isOpened()) {
            return null;
        }
        // No artificial Back delay: if the opening is already on screen,
        // finish its lifecycle and let the finger take over its visible frame.
        final boolean opening = currentSheetAnimationType == 1 || startAnimationRunnable != null || cancelSheetFirstFrame != null;
        final float visibleY = containerView == null ? 0f : containerView.getTranslationY();
        final int visibleDim = backDrawable.getAlpha();
        if (startAnimationRunnable != null) {
            if (containerView == null || containerView.getHeight() <= 0 || waitingKeyboard) return null;
            Runnable pending = startAnimationRunnable;
            AndroidUtilities.cancelRunOnUIThread(pending);
            pending.run();
        }
        if (cancelSheetFirstFrame != null) {
            cancelSheetFirstFrame.run();
            cancelSheetFirstFrame = null;
            startOpenAnimation();
        }
        if (currentSheetAnimationType == 1 && currentSheetAnimation != null) {
            currentSheetAnimation.end();
        }
        if (dismissed || currentSheetAnimationType != 0 || startAnimationRunnable != null) return null;
        float end = getContainerViewHeight() + dp(10)
                + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset()));
        // setTranslationY already invalidates the container via
        // onContainerTranslationYChanged; retain only the translation hook.
        OriGramSheetMotion.BackMotion motion = OriGramSheetMotion.BackMotion.begin(containerView, end, backDrawable,
                this::onContainerViewTranslation, () -> {
            oriGramBackCommit = true;
            oriGramBackCloseTarget = end;
            try {
                onBackPressed();
                return dismissed;
            } finally {
                oriGramBackCommit = false;
                oriGramBackCloseTarget = Float.NaN;
            }
        });
        if (motion != null && opening) motion.fromOpening(visibleY, visibleDim);
        return motion == null ? null : motion.withDismissHint(this::setOriGramDismissHint);
    }

    public void setUseLightStatusBar(boolean value) {
        useLightStatusBar = value;
        if (Build.VERSION.SDK_INT >= 23) {
            int color = Theme.getColor(Theme.key_actionBarDefault, null, true);
            int flags = container.getSystemUiVisibility();
            if (useLightStatusBar && color == 0xffffffff) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &=~ View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            container.setSystemUiVisibility(flags);
        }
        if (attachedFragment != null) {
            LaunchActivity.instance.checkSystemBarColors(true, true, true);
        }
    }

    @Override
    public boolean isAttachedLightStatusBar() {
        return useLightStatusBar;
    }

    public boolean isFocusable() {
        return focusable;
    }

    public void setFocusable(boolean value) {
        if (focusable == value) {
            return;
        }
        focusable = value;
        Window window = getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        if (focusable) {
            params.softInputMode = focusableSoftInputMode;
            params.flags &= ~(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        } else {
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            if (oriGramActivityBackOwner != null) {
                params.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                params.flags &= ~WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            } else {
                params.flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
            }
        }
        window.setAttributes(params);
    }

    public void setShowWithoutAnimation(boolean value) {
        showWithoutAnimation = value;
    }

    private int internalBackgroundColor;
    private int backgroundColorKey = Theme.key_dialogBackground;
    private PorterDuffColorFilter themedBackgroundFilter;

    /** like setBackgroundColor(int), but the color follows theme switches (until something else recolors the sheet) */
    public void setBackgroundColorKey(int key) {
        setBackgroundColor(getThemedColor(key));
        shadowDrawable.setColorFilter(themedBackgroundFilter = new PorterDuffColorFilter(internalBackgroundColor, PorterDuff.Mode.MULTIPLY));
        backgroundColorKey = key;
    }

    public void setBackgroundColor(int color) {
        if (oriGramDragHandle) color |= 0xff000000;
        shadowDrawable.setColorFilter(color, PorterDuff.Mode.MULTIPLY);
        if (internalBackgroundColor != color) {
            internalBackgroundColor = color;
            syncOriGramNavigationSurface();
            if (container != null) {
                container.invalidate(0,
                    container.getMeasuredHeight() - container.internalPaddingBottom,
                    container.getMeasuredWidth(),
                    container.getMeasuredHeight()
                );
            }
        }
    }

    @Override
    public void show() {
        if (!AndroidUtilities.isSafeToShow(getContext())) return;
        oriGramHandleAccentFrom = oriGramHandleAccentTo = 0f;
        oriGramHandleAccentStarted = 0L;
        syncOriGramNavigationSurface();
        if (oriGramInteractiveBackground) {
            dimBehind = false;
            backDrawable.setAlpha(0);
        }
        if (oriGramInteractiveBackground && oriGramWindowHost != null) {
            oriGramWindowGestureActivity = null;
            oriGramWindowGestureParent = null;
            setCanceledOnTouchOutside(false);
        }
        // Nonmodal panels may attach automatically. Modal attachment is
        // explicitly selected by BaseFragment.showDialog before this call.
        if (wantsOriGramInteractiveBackground() && !oriGramInteractiveAttached) {
            BaseFragment host = attachedFragment != null ? attachedFragment : LaunchActivity.getSafeLastFragment();
            if (host != null && host.getParentActivity() == AndroidUtilities.findActivity(getContext())) {
                attachOriGramInteractive(host, null);
            }
        }
        if (attachedFragment != null) {
            onCreateInternal();
        } else {
            super.show();
        }
        setShowing(true);
        if (attachedFragment != null && supportsOriGramPredictiveBack()) {
            clearOriGramBackRoute();
            oriGramBackCleanup = OriGramSheetMotion.registerAttachedActivityBack(
                    attachedFragment.getParentActivity(), container,
                    this::createOriGramBackMotion, this::onAttachedBackPressed);
        }
        syncOriGramNavigationSurface();
        if (focusable && !oriGramInteractiveAttached) {
            getWindow().setSoftInputMode(focusableSoftInputMode);
        }
        dismissed = false;
        cancelSheetAnimation();
        containerView.measure(
            View.MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.x + backgroundPaddingLeft * 2, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.y, View.MeasureSpec.AT_MOST)
        );
        if (showWithoutAnimation) {
            backDrawable.setAlpha(dimBehind ? dimBehindAlpha : 0);
            containerView.setTranslationY(0);
            onContainerViewTranslation();
            return;
        }
        backDrawable.setAlpha(0);
        layoutCount = 2;
        containerView.setTranslationY(AndroidUtilities.statusBarHeight * (1f - hideSystemVerticalInsetsProgress) + containerView.getMeasuredHeight() + (scrollNavBar ? Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())) : 0));
        onContainerViewTranslation();
        long delay = openNoDelay ? 0 : 150;
        if (waitingKeyboard) {
            delay = 500;
        }
        AndroidUtilities.runOnUIThread(startAnimationRunnable = new Runnable() {
            @Override
            public void run() {
                if (startAnimationRunnable != this || dismissed) {
                    return;
                }
                startAnimationRunnable = null;
                cancelSheetFirstFrame = org.telegram.ui.Components.OriGramPreviewTransition.afterFirstFrame(container, () -> {
                    cancelSheetFirstFrame = null;
                    if (!dismissed) startOpenAnimation();
                });
            }
        }, delay);
    }

    public Drawable getBackDrawable() {
        return backDrawable;
    }

    public int getBackgroundPaddingTop() {
        return backgroundPaddingTop ;
    }

    protected boolean canDismissWithSwipe() {
        return canDismissWithSwipe;
    }

    public void setCanDismissWithSwipe(boolean value) {
        canDismissWithSwipe = value;
    }

    protected boolean onContainerTouchEvent(MotionEvent event) {
        return false;
    }
    protected boolean onScrollUp(float translationY) {
        return false;
    }
    protected void onScrollUpEnd(float translationY) {
    }
    protected void onScrollUpBegin(float translationY) {}

    public void setCustomView(View view) {
        customView = view;
    }

    public void setTitle(CharSequence value) {
        setTitle(value, false);
    }

    public void setTitle(CharSequence value, boolean big) {
        title = value;
        bigTitle = big;
    }

    /** Custom scrolling panels can expose their actual visible upper edge. */
    protected float getOriGramHandleTop() {
        return backgroundPaddingTop;
    }

    protected final void drawOriGramSharedHandle(Canvas canvas, Paint paint, float center, float top) {
        float accent = oriGramHandleAccent();
        int normal = getThemedColor(Theme.key_dialogTextGray2);
        int active = getThemedColor(Theme.key_featuredStickers_addButton);
        if (!OriGramSheetMotion.drawPredictiveHandle(canvas, paint, containerView, center, top, normal, active, 96)) {
            OriGramSheetMotion.drawHandle(canvas, paint, center, top,
                    ColorUtils.blendARGB(normal, active, accent), Math.round(96 + 159 * accent));
        }
        if (accent != oriGramHandleAccentTo && containerView != null) containerView.postInvalidateOnAnimation();
    }

    private float oriGramHandleAccent() {
        float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - oriGramHandleAccentStarted) / 180f);
        return AndroidUtilities.lerp(oriGramHandleAccentFrom, oriGramHandleAccentTo, t * t * (3f - 2f * t));
    }

    private void setOriGramDismissHint(boolean willDismiss) {
        if (!oriGramDragHandle) return;
        float target = willDismiss ? 1f : 0f;
        if (target == oriGramHandleAccentTo) return;
        oriGramHandleAccentFrom = oriGramHandleAccent();
        oriGramHandleAccentTo = target;
        oriGramHandleAccentStarted = android.os.SystemClock.uptimeMillis();
        if (containerView != null) containerView.postInvalidateOnAnimation();
    }

    /** Shared handle and gesture physics are independent of background interaction. */
    /** Opt-in for scrolling content visible beneath the system gesture indicator. */
    public void setOriGramContentUnderNavigation(boolean value) {
        oriGramContentUnderNavigation = value && Build.VERSION.SDK_INT >= 30;
        if (oriGramContentUnderNavigation) syncOriGramNavigationSurface();
    }

    /** Keep scrollable panel content above the system navigation inset. */
    public void setOriGramNavigationScroll(ViewGroup scroll) {
        // The last row must remain above the gesture indicator, including
        // while scrolling. The panel background may still fill the system inset.
        scroll.setClipToPadding(true);
        setOriGramNavigationContentPadding(scroll);
    }

    /** For a fixed footer, reserve the same inset without making it scroll. */
    public void setOriGramNavigationContentPadding(ViewGroup content) {
        oriGramNavigationContent = content;
        oriGramNavigationContentBasePadding = content.getPaddingBottom();
        setOriGramContentUnderNavigation(true);
    }

    private void updateOriGramNavigationContentPadding() {
        if (oriGramNavigationContent == null) return;
        int bottom = oriGramNavigationContentBasePadding + getOriGramContentNavigationInset();
        if (oriGramNavigationContent.getPaddingBottom() != bottom) {
            oriGramNavigationContent.setPadding(oriGramNavigationContent.getPaddingLeft(),
                    oriGramNavigationContent.getPaddingTop(), oriGramNavigationContent.getPaddingRight(), bottom);
        }
    }

    public int getOriGramContentNavigationInset() {
        return oriGramContentUnderNavigation ? resolveOriGramNavigationInset() : 0;
    }

    /** The floating header owns the content inset; the handle is drawn above it. */
    public void setOriGramContentBehindHandle(boolean value) {
        oriGramContentBehindHandle = value;
    }

    public void setOriGramCompactHandlePadding(boolean value) {
        oriGramCompactHandlePadding = value;
    }

    public void setOriGramDragHandle(boolean value) {
        oriGramDragHandle = value;
        if (value && Color.alpha(internalBackgroundColor) != 255) {
            if (backgroundColorKey >= 0) setBackgroundColorKey(backgroundColorKey);
            else setBackgroundColor(internalBackgroundColor);
        }
    }

    /** Explicit opt-in before showing a sheet; ordinary settings sheets remain modal. */
    public void setOriGramInteractiveBackground(boolean value) {
        oriGramInteractiveBackground = value;
        dimBehind = !value;
        if (value) backDrawable.setAlpha(0);
        if (oriGramWindowHost != null) setCanDismissWithTouchOutside(!value);
    }

    /** Keep a real dialog window for hosts that need one, optionally forwarding background touches. */
    public void setOriGramWindowHost(BaseFragment host, BottomSheet parent) {
        oriGramWindowHost = host;
        oriGramWindowParent = parent;
        if (oriGramInteractiveBackground) setCanDismissWithTouchOutside(false);
    }

    /** Preserve branded panels across temporary Activity pauses, not navigation. */
    public boolean keepsOriGramStateOnActivityPause() {
        return oriGramDragHandle || oriGramInteractiveBackground || oriGramInteractiveAttached;
    }

    public boolean wantsOriGramInteractiveBackground() {
        return oriGramInteractiveBackground && oriGramWindowHost == null;
    }

    public boolean isOriGramInteractiveAttached() {
        return oriGramInteractiveAttached;
    }

    public boolean attachOriGramInteractive(BaseFragment host, OnDismissListener listener) {
        if (!wantsOriGramInteractiveBackground() || host == null || host.getLayoutContainer() == null) return false;
        attachedFragment = host;
        oriGramInteractiveAttached = true;
        oriGramAttachedDismissListener = listener;
        dimBehind = false;
        backDrawable.setAlpha(0);
        backDrawable.bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        // Do not suppress the host's UI work while its controls remain interactive.
        pauseAllHeavyOperations = false;
        return true;
    }

    /** Opt-in modal host for a simple non-input OriGram panel. Unlike the
     * interactive host, this retains dimming and consumes outside touches. */
    public void setOriGramModalHostRequested(boolean requested) {
        oriGramModalHostRequested = requested;
    }

    public boolean wantsOriGramModalHost() {
        return oriGramModalHostRequested;
    }

    public boolean attachOriGramModal(BaseFragment host, OnDismissListener listener) {
        return attachOriGramModal(host, null, listener);
    }

    /** Explicitly stack a non-input child over its Activity-hosted modal parent.
     * Never attach over an unrelated or window-hosted sheet. */
    public boolean attachOriGramModalChild(BaseFragment host, BottomSheet parent) {
        return parent != null && attachOriGramModal(host, parent, null);
    }

    private boolean attachOriGramModal(BaseFragment host, BottomSheet parent, OnDismissListener listener) {
        if (Build.VERSION.SDK_INT < 34 || AndroidUtilities.isTablet() || focusable
                || !oriGramDragHandle || oriGramInteractiveBackground || attachedFragment != null
                || host == null || host.getLayoutContainer() == null) return false;
        // A pager-local container is below the floating navigation capsule.
        // Fall through to the same full-screen dialog layer as Help rather than
        // hiding navigation or reparenting a live fragment's sheet.
        if (org.telegram.ui.MainTabsActivity.needsWindowForModalSheet(host)) return false;
        if (parent == null ? host.hasShownSheet() :
                !parent.oriGramModalAttached || parent.attachedFragment != host || !parent.isShowing()
                        || parent.oriGramModalChild != null || host.getLastSheet() != parent) return false;
        if (parent != null) {
            oriGramModalParent = parent;
            parent.oriGramModalChild = this;
        }
        attachedFragment = host;
        oriGramModalAttached = true;
        oriGramAttachedDismissListener = listener;
        backDrawable.bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        return true;
    }

    public boolean isOriGramModalAttached() {
        return oriGramModalAttached;
    }

    @Override
    public boolean isShowing() {
        return oriGramInteractiveAttached || oriGramModalAttached ? showing && !dismissed : super.isShowing();
    }

    public void setApplyTopPadding(boolean value) {
        applyTopPadding = value;
    }

    public void setApplyBottomPadding(boolean value) {
        applyBottomPadding = value;
    }

    protected boolean onCustomMeasure(View view, int width, int height) {
        return false;
    }

    protected boolean onCustomLayout(View view, int left, int top, int right, int bottom) {
        return false;
    }

    protected void onDismissWithTouchOutside() {
        dismiss();
    }

    protected boolean canDismissWithTouchOutside() {
        return canDismissWithTouchOutside;
    }

    protected boolean isTouchOutside(float x, float y) {
        if (topBulletinContainer != null && topBulletinContainer.getChildCount() > 0) {
            View bulletinLayout = topBulletinContainer.getChildAt(0);
            if (
                y >= topBulletinContainer.getY() + bulletinLayout.getY() &&
                y <= topBulletinContainer.getY() + bulletinLayout.getY() + bulletinLayout.getHeight() &&
                x >= topBulletinContainer.getX() + bulletinLayout.getX() &&
                x <= topBulletinContainer.getX() + bulletinLayout.getX() + bulletinLayout.getWidth()
            )
                return false;
        }
        return y < containerView.getTop() || x < containerView.getLeft() || x > containerView.getRight();
    }

    public void setCanDismissWithTouchOutside(boolean value) {
        canDismissWithTouchOutside = value;
    }

    public TextView getTitleView() {
        return titleView;
    }

    protected void onContainerTranslationYChanged(float translationY) {
        if (container != null) {
            container.invalidate();
        }
    }

    protected void cancelSheetAnimation() {
        if (cancelSheetFirstFrame != null) {
            cancelSheetFirstFrame.run();
            cancelSheetFirstFrame = null;
        }
        if (startAnimationRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(startAnimationRunnable);
            startAnimationRunnable = null;
        }
        if (currentSheetAnimation != null) {
            currentSheetAnimation.cancel();
            currentSheetAnimation = null;
        }
        currentSheetAnimationType = 0;
    }

    public void setOnHideListener(OnDismissListener listener) {
        onHideListener = listener;
    }

    protected int getTargetOpenTranslationY() {
        return 0;
    }

    private void startOpenAnimation() {
        if (dismissed) {
            return;
        }
        containerView.setVisibility(View.VISIBLE);

        if (!onCustomOpenAnimation()) {
            if (useHardwareLayer) {
                container.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
            if (transitionFromRight) {
                containerView.setTranslationX(dp(48));
                containerView.setAlpha(0);
                containerView.setTranslationY(0);
            } else {
                containerView.setTranslationY(getContainerViewHeight()
                    + keyboardHeight
                    + dp(10)
                    + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())));
            }
            onContainerViewTranslation();
            currentSheetAnimationType = 1;
            if (navigationBarAnimation != null) {
                navigationBarAnimation.cancel();
            }
            navigationBarAnimation = ValueAnimator.ofFloat(navigationBarAlpha, 1f);
            navigationBarAnimation.addUpdateListener(a -> {
                navigationBarAlpha = (float) a.getAnimatedValue();
                if (container != null) {
                    container.invalidate();
                }
            });
            currentSheetAnimation = new AnimatorSet();
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, 0));
            animators.add(ObjectAnimator.ofFloat(containerView, View.ALPHA, 1f));
            final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, 0);
            anim.addUpdateListener(a -> onContainerViewTranslation());
            animators.add(anim);
            animators.add(ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, dimBehind ? dimBehindAlpha : 0));
            animators.add(navigationBarAnimation);
            appendOpenAnimator(true, animators);
            currentSheetAnimation.playTogether(animators);
            if (transitionFromRight) {
                currentSheetAnimation.setDuration(250);
                currentSheetAnimation.setInterpolator(CubicBezierInterpolator.DEFAULT);
            } else {
                currentSheetAnimation.setDuration(openDuration);
                currentSheetAnimation.setInterpolator(openInterpolator);
            }
            currentSheetAnimation.setStartDelay(waitingKeyboard ? 0 : 20);
            currentSheetAnimation.setInterpolator(openInterpolator);
            int finalAccount = currentAccount;
            notificationsLocker.lock();
            currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                        currentSheetAnimation = null;
                        currentSheetAnimationType = 0;
                        onOpenAnimationEnd();
                        if (delegate != null) {
                            delegate.onOpenAnimationEnd();
                        }
                        if (useHardwareLayer) {
                            container.setLayerType(View.LAYER_TYPE_NONE, null);
                        }

                        if (isFullscreen) {
                            WindowManager.LayoutParams params = getWindow().getAttributes();
                            params.flags &= ~WindowManager.LayoutParams.FLAG_FULLSCREEN;
                            getWindow().setAttributes(params);
                        }
                    }
                    if (pauseAllHeavyOperations) {
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }
                    notificationsLocker.unlock();
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                        currentSheetAnimation = null;
                        currentSheetAnimationType = 0;
                    }
                }
            });
            if (pauseAllHeavyOperations) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
            }
            currentSheetAnimation.start();
        }
    }

    public void setDelegate(BottomSheetDelegateInterface bottomSheetDelegate) {
        delegate = bottomSheetDelegate;
    }

    public ContainerView getContainer() {
        return container;
    }

    public ViewGroup getSheetContainer() {
        return containerView;
    }

    public int getTag() {
        return tag;
    }

    public BottomSheet setDimBehind(boolean value) {
        dimBehind = value && !oriGramInteractiveBackground;
        return this;
    }

    public void setDimBehindAlpha(int value) {
        dimBehindAlpha = value;
    }

    /** Optional themed backdrop; ordinary sheets keep their default black scrim. */
    public void setDimBehindColor(int color) {
        backDrawable.setColor(color);
    }

    public void setItemText(int item, CharSequence text) {
        if (item < 0 || item >= itemViews.size()) {
            return;
        }
        BottomSheetCell cell = itemViews.get(item);
        cell.textView.setText(text);
    }

    public void setItemColor(int item, int color, int icon) {
        if (item < 0 || item >= itemViews.size()) {
            return;
        }
        BottomSheetCell cell = itemViews.get(item);
        cell.textView.setTextColor(color);
        cell.imageView.setColorFilter(new PorterDuffColorFilter(icon, PorterDuff.Mode.MULTIPLY));
    }

    public ArrayList<BottomSheetCell> getItemViews() {
        return itemViews;
    }

    public void setItems(CharSequence[] i, int[] icons, final OnClickListener listener) {
        items = i;
        itemIcons = icons;
        onClickListener = listener;
    }

    public void setTitleColor(int color) {
        if (titleView == null) {
            return;
        }
        titleView.setTextColor(color);
    }

    public boolean isDismissed() {
        return dismissed;
    }

    public void dismissWithButtonClick(final int item) {
        if (dismissed) {
            return;
        }
        dismissed = true;
        cancelSheetAnimation();
        currentSheetAnimationType = 2;
        currentSheetAnimation = new AnimatorSet();
        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, getContainerViewHeight()
                + keyboardHeight
                + dp(10)
                + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())));
        anim.addUpdateListener(a -> onContainerViewTranslation());
        currentSheetAnimation.playTogether(
                anim,
                ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, 0)
        );
        currentSheetAnimation.setDuration(cellType == Builder.CELL_TYPE_CALL ? 330 : 180);
        currentSheetAnimation.setInterpolator(CubicBezierInterpolator.EASE_OUT);
        currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    currentSheetAnimation = null;
                    currentSheetAnimationType = 0;
                    if (onClickListener != null) {
                        onClickListener.onClick(BottomSheet.this, item);
                    }
                    AndroidUtilities.runOnUIThread(() -> {
                        if (onHideListener != null) {
                            onHideListener.onDismiss(BottomSheet.this);
                        }
                        try {
                            dismissInternal();
                        } catch (Exception e) {
                            FileLog.e(e);
                        }
                    });
                }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                    currentSheetAnimation = null;
                    currentSheetAnimationType = 0;
                }
            }
        });
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
        currentSheetAnimation.start();

        if (cellType == Builder.CELL_TYPE_CALL && selectedPos != null) {
            int color1 = getItemViews().get(selectedPos).getTextView().getCurrentTextColor();
            int color2 = getItemViews().get(item).getTextView().getCurrentTextColor();
            ValueAnimator animator = ValueAnimator.ofArgb(color1, color2);
            animator.addUpdateListener(a -> {
                int color = (int) a.getAnimatedValue();
                setItemColor(selectedPos, color, color);
            });
            animator.setDuration(130);
            animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator.start();
            ValueAnimator animator2 = ValueAnimator.ofArgb(color2, color1);
            animator2.addUpdateListener(a -> {
                int color = (int) a.getAnimatedValue();
                setItemColor(item, color, color);
            });
            animator2.setDuration(130);
            animator2.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animator2.start();
        }
    }

    private boolean dispatchOriGramWindowBackground(MotionEvent ev) {
        if (!oriGramInteractiveBackground || oriGramWindowHost == null) return false;
        final int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            oriGramWindowGestureActivity = null;
            oriGramWindowGestureParent = null;
            if (containerView == null || containerView.getVisibility() != View.VISIBLE) return false;
            containerView.getLocationOnScreen(oriGramWindowTouchOrigin);
            final float x = ev.getRawX() - oriGramWindowTouchOrigin[0];
            final float y = ev.getRawY() - oriGramWindowTouchOrigin[1];
            if (x >= backgroundPaddingLeft && x < containerView.getWidth() - backgroundPaddingLeft
                    && (y >= backgroundPaddingTop && y < containerView.getHeight()
                    || oriGramDragHandle && OriGramSheetMotion.isTopDragBand(y,getOriGramHandleTop()))) return false;
            if (oriGramWindowParent != null && oriGramWindowParent.isShowing()) {
                oriGramWindowGestureParent = oriGramWindowParent;
            } else if (oriGramWindowHost.isLastFragment()) {
                android.app.Activity activity = oriGramWindowHost.getParentActivity();
                if (activity != null && !activity.isFinishing()) oriGramWindowGestureActivity = activity;
            }
        }
        android.app.Activity activity = oriGramWindowGestureActivity;
        BottomSheet parent = oriGramWindowGestureParent;
        if (activity == null && parent == null) return false;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            oriGramWindowGestureActivity = null;
            oriGramWindowGestureParent = null;
        }
        Window target = parent != null ? parent.getWindow() : activity.getWindow();
        if (target == null) return true;
        target.getDecorView().getLocationOnScreen(oriGramWindowTouchOrigin);
        MotionEvent forwarded = MotionEvent.obtain(ev);
        try {
            forwarded.offsetLocation(ev.getRawX() - ev.getX() - oriGramWindowTouchOrigin[0],
                    ev.getRawY() - ev.getY() - oriGramWindowTouchOrigin[1]);
            if (parent != null) parent.dispatchTouchEvent(forwarded);
            else activity.dispatchTouchEvent(forwarded);
        } finally {
            forwarded.recycle();
        }
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(@NonNull MotionEvent ev) {
        if (dismissed) {
            return false;
        }
        if (dispatchOriGramWindowBackground(ev)) return true;
        return super.dispatchTouchEvent(ev);
    }

    public void onDismissAnimationStart() {}

    public int getContainerViewHeight() {
        if (containerView == null) {
            return 0;
        }
        return containerView.getMeasuredHeight();
    }

    protected boolean canSwipeToBack(MotionEvent event) {
        return false;
    }

    private boolean forceKeyboardOnDismiss;
    public void forceKeyboardOnDismiss() {
        forceKeyboardOnDismiss = true;
    }

    @Override
    public View getWindowView() {
        return container;
    }

    @Override
    public boolean isShown() {
        return !dismissed;
    }

    protected void appendOpenAnimator(boolean opening, ArrayList<Animator> animators) {

    }

    @Override
    public void dismiss() {
        if (delegate != null && !delegate.canDismiss()) {
            return;
        }
        if (dismissed) {
            return;
        }
        dismissed = true;
        if (oriGramModalChild != null) oriGramModalChild.dismiss();
        if (simpleMenuOverlay != null) {
            simpleMenuOverlay.close(false);
        }
        if (onHideListener != null) {
            onHideListener.onDismiss(this);
        }
        cancelSheetAnimation();
        long duration = 0;
        onDismissAnimationStart();
        if (skipDismissAnimation) {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    dismissInternal();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            });
        } else {
            if (!allowCustomAnimation || !onCustomCloseAnimation()) {
                AndroidUtilities.hideKeyboard(container);
                currentSheetAnimationType = 2;
                if (navigationBarAnimation != null) {
                    navigationBarAnimation.cancel();
                }
                navigationBarAnimation = ValueAnimator.ofFloat(navigationBarAlpha, 0f);
                navigationBarAnimation.addUpdateListener(a -> {
                    navigationBarAlpha = (float) a.getAnimatedValue();
                    if (container != null) {
                        container.invalidate();
                    }
                });
                currentSheetAnimation = new AnimatorSet();
                ArrayList<Animator> animators = new ArrayList<>();
                if (containerView != null) {
                    if (transitionFromRight) {
                        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_X, dp(48));
                        anim.addUpdateListener(a -> onContainerViewTranslation());
                        animators.add(anim);
                        animators.add(ObjectAnimator.ofFloat(containerView, View.ALPHA, 0));
                    } else {
                        final float closeTarget = oriGramBackCommit && Float.isFinite(oriGramBackCloseTarget)
                                ? oriGramBackCloseTarget : getContainerViewHeight()
                                + (forceKeyboardOnDismiss ? lastKeyboardHeight : keyboardHeight)
                                + dp(10) + Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset()));
                        final ObjectAnimator anim = ObjectAnimator.ofFloat(containerView, View.TRANSLATION_Y, closeTarget);
                        anim.addUpdateListener(a -> onContainerViewTranslation());
                        animators.add(anim);
                    }
                }
                animators.add(ObjectAnimator.ofInt(backDrawable, AnimationProperties.COLOR_DRAWABLE_ALPHA, 0));
                animators.add(navigationBarAnimation);
                appendOpenAnimator(false, animators);
                currentSheetAnimation.playTogether(animators);

                if (transitionFromRight) {
                    currentSheetAnimation.setDuration(200);
                    currentSheetAnimation.setInterpolator(CubicBezierInterpolator.DEFAULT);
                } else {
                    currentSheetAnimation.setDuration(duration = oriGramBackCommit && containerView != null
                            ? OriGramSheetMotion.backCloseDuration(containerView, oriGramBackCloseTarget)
                            : oriGramDragHandle && oriGramDismissVelocity > 0f
                            ? OriGramSheetMotion.settleDuration(Math.max(0, getContainerViewHeight() - containerView.getTranslationY()), oriGramDismissVelocity)
                            : 250);
                    currentSheetAnimation.setInterpolator(oriGramBackCommit || oriGramDragHandle
                            ? CubicBezierInterpolator.EASE_OUT_QUINT : CubicBezierInterpolator.EASE_OUT);
                }
                currentSheetAnimation.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                            currentSheetAnimation = null;
                            currentSheetAnimationType = 0;
                            AndroidUtilities.runOnUIThread(() -> {
                                try {
                                    dismissInternal();
                                } catch (Exception e) {
                                    FileLog.e(e);
                                }
                            });
                        }
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, 512);
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        if (currentSheetAnimation != null && currentSheetAnimation.equals(animation)) {
                            currentSheetAnimation = null;
                            currentSheetAnimationType = 0;
                        }
                    }
                });
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, 512);
                currentSheetAnimation.start();
            }
        }

        Bulletin bulletin = Bulletin.getVisibleBulletin();
        if (bulletin != null && bulletin.isShowing() && bulletin.hideAfterBottomSheet) {
            if (duration > 0) {
                bulletin.hide((long) (duration * 0.6f));
            } else {
                bulletin.hide();
            }
        }
        setShowing(false);
    }

    @Override
    public void dismiss(boolean tabs) {
        this.dismiss();
    }

    @Override
    public void release() {
        dismissInternal();
    }

    @Override
    public boolean isFullyVisible() {
        return false;
    }

    @Override
    public boolean attachedToParent() {
        return container != null && container.isAttachedToWindow();
    }

    @Override
    public boolean showDialog(Dialog dialog) {
        return false;
    }

    @Override
    public void setKeyboardHeightFromParent(int keyboardHeight) {

    }

    protected void onContainerViewTranslation() {

    }

    @Override
    public int getNavigationBarColor(int color) {
        final float t;
        if (!attachedToParent() || containerView == null) {
            t = 0;
        } else if (transitionFromRight) {
            t = containerView.getAlpha();
        } else {
            final float fullHeight = getContainerViewHeight() + keyboardHeight + dp(10) + (scrollNavBar ? Math.max(0, Math.min(AndroidUtilities.navigationBarHeight, getBottomInset())) : 0);
            t = Utilities.clamp01(1f - containerView.getTranslationY() / fullHeight);
        }
        return ColorUtils.blendARGB(color, navBarColor, t);
    }

    @Override
    public void setOnDismissListener(Runnable onDismiss) {
        if (onDismiss != null) {
            setOnHideListener(d -> onDismiss.run());
        }
    }

    @Override
    public void setOnDismissListener(@Nullable OnDismissListener listener) {
        oriGramDirectDismissListener = listener;
        super.setOnDismissListener(listener);
    }

    public int getSheetAnimationType() {
        return currentSheetAnimationType;
    }

    public void dismissInternal() {
        // Keep ownership during the closing animation; release only when removed.
        if (attachedFragment != null) clearOriGramBackRoute();
        if (oriGramModalParent != null) {
            if (oriGramModalParent.oriGramModalChild == this) oriGramModalParent.oriGramModalChild = null;
            oriGramModalParent = null;
        }
        if (attachedFragment != null) {
            attachedFragment.removeSheet(this);
            AndroidUtilities.removeFromParent(container);
            if (oriGramInteractiveAttached || oriGramModalAttached) {
                setShowing(false);
                OnDismissListener listener = oriGramAttachedDismissListener != null
                        ? oriGramAttachedDismissListener : oriGramDirectDismissListener;
                oriGramAttachedDismissListener = null;
                if (listener != null) listener.onDismiss(this);
            }
        } else {
            try {
                super.dismiss();
            } catch (Exception e) {
                //ignore: not attached to window manager
                FileLog.e(e, false);
            }
        }
    }

    protected boolean onCustomCloseAnimation() {
        return false;
    }

    protected boolean onCustomOpenAnimation() {
        return false;
    }

    public static class Builder {

        public static int CELL_TYPE_CALL = 4;

        public BottomSheet bottomSheet;

        public Builder(Context context) {
            this(context, false);
        }

        public Builder(Context context, int bgColor) {
            this(context, false, null, bgColor);
        }

        public Builder(Context context, boolean needFocus) {
            this(context, needFocus, null);
        }

        public Builder(Context context, boolean needFocus, int bgColor) {
            this(context, needFocus, null, bgColor);
        }

        public Builder(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider) {
            bottomSheet = new BottomSheet(context, needFocus, resourcesProvider);
            bottomSheet.fixNavigationBar();
        }

        public Builder(Context context, boolean needFocus, Theme.ResourcesProvider resourcesProvider, int bgColor) {
            bottomSheet = new BottomSheet(context, needFocus, resourcesProvider);
            bottomSheet.setBackgroundColor(bgColor);
            bottomSheet.fixNavigationBar(bgColor);
        }

        public Builder setItems(CharSequence[] items, final OnClickListener onClickListener) {
            bottomSheet.items = items;
            bottomSheet.onClickListener = onClickListener;
            return this;
        }

        public Builder setItems(CharSequence[] items, int[] icons, final OnClickListener onClickListener) {
            bottomSheet.items = items;
            bottomSheet.itemIcons = icons;
            bottomSheet.onClickListener = onClickListener;
            return this;
        }

        public Builder setCustomView(View view) {
            bottomSheet.customView = view;
            return this;
        }

        public Builder setCustomView(View view, int gravity) {
            bottomSheet.customView = view;
            bottomSheet.customViewGravity = gravity;
            return this;
        }

        public View getCustomView() {
            return bottomSheet.customView;
        }

        public Builder setTitle(CharSequence title) {
            return setTitle(title, false);
        }

        public Builder setTitle(CharSequence title, boolean big) {
            bottomSheet.title = title;
            bottomSheet.bigTitle = big;
            return this;
        }

        public Builder selectedPos(Integer pos) {
            bottomSheet.selectedPos = pos;
            return this;
        }

        public Builder setCellType(int cellType) {
            bottomSheet.cellType = cellType;
            return this;
        }

        public Builder setTitleMultipleLines(boolean allowMultipleLines) {
            bottomSheet.multipleLinesTitle = allowMultipleLines;
            return this;
        }

        public BottomSheet create() {
            return bottomSheet;
        }

        public BottomSheet setDimBehind(boolean value) {
            bottomSheet.setDimBehind(value);
            return bottomSheet;
        }

        public BottomSheet show() {
            bottomSheet.show();
            return bottomSheet;
        }

        public Builder setTag(int tag) {
            bottomSheet.tag = tag;
            return this;
        }

        public Builder setUseHardwareLayer(boolean value) {
            bottomSheet.useHardwareLayer = value;
            return this;
        }

        public Builder setDelegate(BottomSheetDelegate delegate) {
            bottomSheet.setDelegate(delegate);
            return this;
        }

        public Builder setApplyTopPadding(boolean value) {
            bottomSheet.applyTopPadding = value;
            return this;
        }

        public Builder setApplyBottomPadding(boolean value) {
            bottomSheet.applyBottomPadding = value;
            return this;
        }

        public Runnable getDismissRunnable() {
            return bottomSheet.dismissRunnable;
        }

        public BottomSheet setUseFullWidth(boolean value) {
            bottomSheet.fullWidth = value;
            return bottomSheet;
        }

        public BottomSheet setUseFullscreen(boolean value) {
            bottomSheet.isFullscreen = value;
            return bottomSheet;
        }

        public Builder setOnPreDismissListener(OnDismissListener onDismissListener) {
            bottomSheet.setOnHideListener(onDismissListener);
            return this;
        }
    }

    public int getLeftInset() {
        if (lastInsets != null) {
            float inset;
            if (AVOID_SYSTEM_CUTOUT_FULLSCREEN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lastInsets.getDisplayCutout() != null) {
                inset = lastInsets.getDisplayCutout().getSafeInsetLeft() + (lastInsets.getSystemWindowInsetLeft() - lastInsets.getDisplayCutout().getSafeInsetLeft()) * (1f - hideSystemVerticalInsetsProgress);
            } else {
                inset = lastInsets.getSystemWindowInsetLeft() * (1f - hideSystemVerticalInsetsProgress);
            }
            return (int) inset;
        }
        return 0;
    }

    public int getRightInset() {
        if (lastInsets != null) {
            float inset;
            if (AVOID_SYSTEM_CUTOUT_FULLSCREEN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lastInsets.getDisplayCutout() != null) {
                inset = lastInsets.getDisplayCutout().getSafeInsetRight() + (lastInsets.getSystemWindowInsetRight() - lastInsets.getDisplayCutout().getSafeInsetRight()) * (1f - hideSystemVerticalInsetsProgress);
            } else {
                inset = lastInsets.getSystemWindowInsetRight() * (1f - hideSystemVerticalInsetsProgress);
            }
            return (int) inset;
        }
        return 0;
    }

    public int getStatusBarHeight() {
        return (int) (statusBarHeight * (1f - hideSystemVerticalInsetsProgress));
    }

    public int getBottomInset() {
        return (int) (bottomInset * (1f - hideSystemVerticalInsetsProgress));
    }

    public void onConfigurationChanged(android.content.res.Configuration newConfig) {

    }

    public void onContainerDraw(Canvas canvas) {

    }

    public ArrayList<ThemeDescription> getThemeDescriptions() {
        return null;
    }

    public void setCurrentPanTranslationY(float currentPanTranslationY) {
        this.currentPanTranslationY = currentPanTranslationY;
        container.invalidate();
    }

    private int overlayDrawNavBarColor;

    public void setOverlayNavBarColor(int color) {
        overlayDrawNavBarColor = color;
        if (container != null) {
            container.invalidate();
        }

        if (attachedFragment != null) {
            LaunchActivity.instance.checkSystemBarColors(true, true, true);
            AndroidUtilities.setLightNavigationBar(getWindowView(), AndroidUtilities.computePerceivedBrightness(getNavigationBarColor(getThemedColor(Theme.key_windowBackgroundGray))) >= .721f);
//            AndroidUtilities.setLightStatusBar(dialog != null ? dialog.windowView : windowView, attachedToActionBar && AndroidUtilities.computePerceivedBrightness(actionBar.getBackgroundColor()) > .721f);
            return;
        }
//        if (Color.alpha(color) > 120) {
//            AndroidUtilities.setLightStatusBar(getWindow(), false);
//            AndroidUtilities.setLightNavigationBar(getWindow(), false);
//        } else {
//            AndroidUtilities.setLightStatusBar(getWindow(), !useLightStatusBar);
//            AndroidUtilities.setLightNavigationBar(getWindow(), !useLightNavBar);
//        }
        AndroidUtilities.setNavigationBarColor(this, overlayDrawNavBarColor);
        AndroidUtilities.setLightNavigationBar(this, AndroidUtilities.computePerceivedBrightness(overlayDrawNavBarColor) > .721);
    }

    /** How much higher than the container's bottom its bulletins stand: for a sheet that goes under the navigation bar. */
    protected int getBulletinBottomOffset() {
        return 0;
    }

    public ViewGroup getContainerView() {
        return containerView;
    }

    public int getCurrentAccount() {
        return currentAccount;
    }

    protected int getThemedColor(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    public void setOpenNoDelay(boolean openNoDelay) {
        this.openNoDelay = openNoDelay;
    }

    public int getBackgroundPaddingLeft() {
        return this.backgroundPaddingLeft;
    }

    private void setShowing(boolean showing) {
        if (this.showing == showing) {
            return;
        }
        this.showing = showing;
        if (openedLayerNum > 0) {
            if (showing) {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.stopAllHeavyOperations, openedLayerNum);
            } else {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.startAllHeavyOperations, openedLayerNum);
            }
        }
    }

    @Override
    public boolean dispatchKeyEvent(@NonNull KeyEvent event) {
        return super.dispatchKeyEvent(event);
    }

    public void setImageReceiverNumLevel(int playingImages, int onShowing) {
        this.playingImagesLayerNum = playingImages;
        this.openedLayerNum = onShowing;
    }

    private long smoothContainerViewLayoutUntil = -1;
    public void smoothContainerViewLayout() {
        smoothContainerViewLayoutUntil = System.currentTimeMillis() + 80;
    }

    protected void onSmoothContainerViewLayout(float ty) {
        if (container != null) {
            container.invalidate();
        }
    }


    public BaseFragment attachedFragment;

    public void makeAttached(BaseFragment fragment) {
        if (AndroidUtilities.isTablet()) return;
        if (fragment != null && fragment.isSupportEdgeToEdge()) return;
        this.attachedFragment = fragment;
        if (backDrawable != null) {
            backDrawable.bgPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        }
    }

    @Override
    public boolean onAttachedBackPressed() {
        if (oriGramModalChild != null) {
            if (oriGramModalChild.isShowing()) oriGramModalChild.onBackPressed();
            return true;
        }
        onBackPressed();
        return true;
    }

    @Override
    public void onBackPressed() {
        if (supportsOriGramPredictiveBack() && isOriGramInputImeVisible()) {
            hideOriGramInputIme();
            return;
        }
        if (simpleMenuOverlay != null && simpleMenuOverlay.isOpened()) {
            simpleMenuOverlay.close(true);
            return;
        }
        if (attachedFragment == null) {
            super.onBackPressed();
        } else {
            dismiss();
        }
    }

    private WindowVisibilityManager windowVisibilityManager;

    public WindowVisibilityManager.Controller obtainWindowVisibilityController() {
        if (windowVisibilityManager == null) {
            windowVisibilityManager = new WindowVisibilityManager(getWindow());
        }
        return windowVisibilityManager.obtainController();
    }

    public Theme.ResourcesProvider getResourcesProvider() {
        return resourcesProvider;
    }

    protected void onSwipeStarts() {}

    @Override
    public BulletinFactory getBulletinFactory() {
        return BulletinFactory.of(topBulletinContainer, resourcesProvider);
    }

    public enum EdgeToEdge {
        NONE,
        V1,
        V2
    }

    @NonNull
    protected WindowInsetsCompat onApplyWindowInsetsToRoot(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        return insets;
    }
}
