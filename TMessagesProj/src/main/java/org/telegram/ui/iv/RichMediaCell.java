package org.telegram.ui.iv;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.RichMessageLayout;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Cells.TextSelectionHelper;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.Components.spoilers.SpoilerEffect2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.IdentityHashMap;

public class RichMediaCell extends RichBlockCell
    implements Theme.Colorable, TextSelectionHelper.ArticleSelectableView, RichCaptionHost {

    public interface Delegate {
        void onMediaPick(BlockRow row);
        void onAddMedia(BlockRow row);
        default void onSwitchMode(BlockRow row) {}
        void onCancelUpload(BlockRow row, MediaUploadState media);
        default void onReplaceMedia(BlockRow row, MediaUploadState media) {}
        default boolean onMoveMedia(BlockRow row, List<MediaUploadState> group, MediaUploadState anchor, int targetIndex) { return false; }
        default boolean onMoveMediaAcrossRows(BlockRow source, List<MediaUploadState> group, BlockRow target, int targetIndex) { return false; }
        default void onDeleteMedia(BlockRow row, MediaUploadState media) {}
        default void onToggleSpoiler(BlockRow row, MediaUploadState media) {}
        default ItemOptions makeMenu(View anchor) { return null; }
        TextSelectionHelper.ArticleTextSelectionHelper getSelectionHelper();
        default void onCaptionWillChange(BlockRow row, int removed, int added) {}
        default void onCaptionChanged(BlockRow row) {}
        default void onCaptionSpansChanged(BlockRow row) {}
        default void onCaptionEnter(BlockRow row) {}
        default void onRequestWindowFocusable(RichEditText et, boolean showKeyboard) {}
        default void onCaptionLockedInsert(CharSequence text) {}
        default boolean onCaptionSelectAll(BlockRow row) { return false; }
    }

    private static final int DEFAULT_HEIGHT_DP = 200;
    private static final int GAP_DP = 2;

    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mediaCheckPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mediaCheckPath = new Path();
    private final RichCaptionController caption;
    private final ImageView addButton;
    private final ImageView switchModeButton;

    private final ArrayList<RichMediaItem> items = new ArrayList<>();
    private final ArrayList<ImageView> menuButtons = new ArrayList<>();
    private final ArrayList<RectF> collageRects = new ArrayList<>();
    private final ArrayList<RectF> itemRects = new ArrayList<>();

    private final boolean glass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SharedConfig.chatBlurEnabled();
    private GlassSourceRenderNode blurSource;
    private BlurredBackgroundColorProvider blurColors;
    private final ArrayList<ImageView> circleButtons = new ArrayList<>();
    private final HashMap<ImageView, BlurredBackgroundDrawable> circleButtonBg = new HashMap<>();

    private SpoilerEffect2 spoilerEffect;

    private Delegate delegate;
    private boolean attached;
    private int imageW;
    private int imageH;
    private int collageH;
    private int slideW;
    private int slideH;
    private int pressedItem = -1;

    // A collage drag is a visual transaction: the model and other tile bounds
    // are untouched until the finger is released over a valid destination.
    private MediaUploadState reorderCandidate, reorderMedia;
    private final ArrayList<MediaUploadState> reorderGroup = new ArrayList<>();
    private float reorderDownX, reorderDownY, reorderX, reorderY;
    private final RectF reorderSource = new RectF();
    private final RectF reorderFloating = new RectF();
    private final RectF reorderInterpolated = new RectF();
    private final IdentityHashMap<MediaUploadState, RectF> reorderFrom = new IdentityHashMap<>();
    private final AnimatedFloat reorderScale = new AnimatedFloat(this, 0, 170, CubicBezierInterpolator.EASE_OUT_QUINT);
    private ValueAnimator reorderAnimator;
    private float reorderProgress = 1f;
    private boolean reorderSuppressTap;
    private final Runnable beginMediaReorder = this::beginMediaReorder;

    // mode transition: 0 = collage, 1 = slideshow
    private final AnimatedFloat modeProgress = new AnimatedFloat(this, 0, 320, CubicBezierInterpolator.EASE_OUT_QUINT);
    private int lastSwitchIconRes;

    private int currentPage;
    private float pageOffset;
    private boolean dragging;
    private float downX, downY;
    private int touchSlop, minFlingVelocity, maxFlingVelocity;
    private VelocityTracker velocityTracker;
    private ValueAnimator settleAnimator;

    private static Paint slideDotPaint;

    public RichMediaCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);

        setBlockPadding(0, dp(6), 0, dp(4));

        caption = new RichCaptionController(context, resourcesProvider, new RichCaptionController.Host() {
            @Override public BlockRow currentRow() { return currentRow; }
            @Override public TextSelectionHelper.ArticleTextSelectionHelper selectionHelper() { return delegate != null ? delegate.getSelectionHelper() : null; }
            @Override public TextSelectionHelper.ArticleSelectableView cell() { return RichMediaCell.this; }
            @Override public void onCaptionWillChange(int removed, int added) { if (delegate != null) delegate.onCaptionWillChange(currentRow, removed, added); }
            @Override public void onCaptionChanged() { if (delegate != null) delegate.onCaptionChanged(currentRow); }
            @Override public void onCaptionSpansChanged() { if (delegate != null) delegate.onCaptionSpansChanged(currentRow); }
            @Override public void onCaptionEnter() { if (delegate != null) delegate.onCaptionEnter(currentRow); }
            @Override public void onRequestWindowFocusable(RichEditText et, boolean showKeyboard) { if (delegate != null) delegate.onRequestWindowFocusable(et, showKeyboard); }
            @Override public void onCaptionLockedInsert(CharSequence text) { if (delegate != null) delegate.onCaptionLockedInsert(text); }
            @Override public boolean onCaptionSelectAll() { return delegate != null && delegate.onCaptionSelectAll(currentRow); }
        });
        addView(caption.editText, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));

        setClipChildren(false);
        setClipToPadding(false);

        if (glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurSource = new GlassSourceRenderNode(new GlassSourceColor());
            blurSource.setBlur(dp(24));
            blurColors = new BlurredBackgroundColorProvider() {
                @Override public int getShadowColor() { return 0; }
                @Override public int getBackgroundColor() { return 0x66000000; }
                @Override public int getStrokeColorTop() { return 0x33FFFFFF; }
                @Override public int getStrokeColorBottom() { return 0x14FFFFFF; }
            };
        }

        addButton = createCircleButton();
        addButton.setImageResource(R.drawable.iv_media_add);
        addView(addButton, LayoutHelper.createFrame(32, 32, Gravity.RIGHT | Gravity.TOP, 12, 12, 12, 12));
        addButton.setOnClickListener(v -> {
            if (delegate != null && currentRow != null) delegate.onAddMedia(currentRow);
        });

        switchModeButton = createCircleButton();
        switchModeButton.setVisibility(View.GONE);
        addView(switchModeButton, LayoutHelper.createFrame(32, 32, Gravity.RIGHT | Gravity.TOP, 12, 12, 12 + 42 + 12, 12));
        switchModeButton.setOnClickListener(v -> {
            if (delegate != null && currentRow != null) delegate.onSwitchMode(currentRow);
        });

        updateColors();
    }

    private final ArrayList<android.graphics.drawable.Drawable> circleButtonInnerBg = new ArrayList<>();
    private int circleButtonsThemeGeneration = ThemeBind.generation();

    private void checkCircleButtonsThemeColors() {
        if (circleButtonsThemeGeneration == ThemeBind.generation()) {
            return;
        }
        circleButtonsThemeGeneration = ThemeBind.generation();
        try {
            final int color = Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
            if (getBackground() instanceof RichEditor.DraggingDrawable) {
                ((RichEditor.DraggingDrawable) getBackground()).setColor(color);
            }
            final int rippleColor = Theme.blendOver(color, Theme.getColor(Theme.key_listSelector, resourcesProvider));
            for (int i = 0; i < circleButtonInnerBg.size(); ++i) {
                final android.graphics.drawable.Drawable d = circleButtonInnerBg.get(i);
                if (!(d instanceof android.graphics.drawable.RippleDrawable)) continue;
                final android.graphics.drawable.RippleDrawable ripple = (android.graphics.drawable.RippleDrawable) d;
                if (ripple.getNumberOfLayers() > 0 && ripple.getId(0) != android.R.id.mask && ripple.getDrawable(0) instanceof android.graphics.drawable.ShapeDrawable) {
                    final android.graphics.drawable.ShapeDrawable content = (android.graphics.drawable.ShapeDrawable) ripple.getDrawable(0);
                    if (content.getPaint().getColor() != color) {
                        content.getPaint().setColor(color);
                        ripple.setColor(android.content.res.ColorStateList.valueOf(rippleColor));
                        ripple.invalidateSelf();
                    }
                }
            }
        } catch (Exception e) {
            org.telegram.messenger.FileLog.e(e);
        }
    }

    private ImageView createCircleButton() {
        final ImageView b = new ImageView(getContext());
        b.setScaleType(ImageView.ScaleType.CENTER);
        if (glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            b.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
            final BlurredBackgroundDrawable bg = new BlurredBackgroundDrawable(blurSource);
            bg.setColorProvider(blurColors);
            bg.setRadius(dp(16));
            circleButtonBg.put(b, bg);
        } else {
            ThemeBind.colorFilter(b, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider, PorterDuff.Mode.SRC_IN);
            final android.graphics.drawable.Drawable innerBg = Theme.createRadSelectorDrawable(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider), Theme.blendOver(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider), Theme.getColor(Theme.key_listSelector, resourcesProvider)), 20, 20);
            circleButtonInnerBg.add(innerBg);
            b.setBackground(RichEditor.withShadow(innerBg));
        }
        ScaleStateListAnimator.apply(b);
        circleButtons.add(b);
        return b;
    }

    private boolean isSlideshow() {
        return currentRow != null && currentRow.block instanceof TL_iv.pageBlockSlideshow;
    }

    @Override
    protected int nestedContentMargin() {
        return dp(16); // the image is edge-to-edge at top level; inside a quote/list it needs the page margin
    }

    /**
     * The page margin that {@link #nestedContentMargin()} added to this cell's padding when nested — the caption
     * already carries its own equivalent inset, so it must NOT double up: subtract this from the caption's insets.
     */
    private int captionMargin() {
        return RichBlockChrome.insetFor(currentRow) > 0 ? nestedContentMargin() : 0;
    }

    public void bind(BlockRow row, Delegate delegate) {
        resetMediaReorder();
        this.currentRow = row;
        this.delegate = delegate;
        bindBlockInset(row);
        if (row != null && !isGalleryRow() && row.media == null) {
            row.media = new MediaUploadState();
        }
        rebuildItems();
        caption.bind();
        if (currentPage >= items.size()) currentPage = Math.max(0, items.size() - 1);
        pageOffset = 0;
        modeProgress.set(isSlideshow() ? 1f : 0f, true);
        updateSwitchButton(false);
        requestLayout();
        invalidate();
    }

    public void refresh() {
        if (currentRow == null) return;
        // Upload completion can refresh the cell while a finger is down. Keep
        // the transaction only while the same media objects are still present.
        if (reorderMedia != null && !medias().containsAll(reorderGroup)) cancelMediaReorder();
        rebuildItems();
        if (currentPage >= items.size()) currentPage = Math.max(0, items.size() - 1);
        updateSwitchButton(false);
        requestLayout();
        invalidate();
    }

    private boolean isGalleryRow() {
        return currentRow != null
            && (currentRow.block instanceof TL_iv.pageBlockCollage || currentRow.block instanceof TL_iv.pageBlockSlideshow);
    }

    private List<MediaUploadState> medias() {
        if (currentRow == null) return Collections.emptyList();
        if (isGalleryRow()) {
            return currentRow.medias != null ? currentRow.medias : Collections.emptyList();
        }
        if (currentRow.media != null) return Collections.singletonList(currentRow.media);
        return Collections.emptyList();
    }

    private void updateSwitchButton(boolean animated) {
        final boolean show = items.size() >= 2;
        switchModeButton.setVisibility(show ? VISIBLE : GONE);
        if (!show) return;
        final int icon = isSlideshow() ? R.drawable.iv_media_slideshow : R.drawable.iv_media_collage;
        if (icon == lastSwitchIconRes) return;
        lastSwitchIconRes = icon;
        if (animated) {
            AndroidUtilities.updateImageViewImageAnimated(switchModeButton, icon);
        } else {
            switchModeButton.setImageResource(icon);
        }
    }

    public void onModeChanged() {
        resetMediaReorder();
        if (settleAnimator != null) { settleAnimator.cancel(); settleAnimator = null; }
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        currentPage = 0;
        pageOffset = 0;
        updateSwitchButton(true);
        requestLayout();
        invalidate();
    }

    private void rebuildItems() {
        final List<MediaUploadState> ms = medias();
        pruneMediaSelection();
        while (items.size() < ms.size()) {
            final RichMediaItem item = new RichMediaItem(this, resourcesProvider);
            if (attached) item.attach();
            items.add(item);
        }
        while (items.size() > ms.size()) {
            items.remove(items.size() - 1).detach();
        }
        for (int i = 0; i < ms.size(); i++) {
            items.get(i).setMedia(ms.get(i));
        }
        while (menuButtons.size() < ms.size()) {
            final ImageView b = createCircleButton();
            b.setImageResource(R.drawable.iv_media_dots);
            b.setOnClickListener(v -> onMenuClicked(menuButtons.indexOf(v)));
            addView(b, LayoutHelper.createFrame(32, 32, Gravity.LEFT | Gravity.TOP));
            menuButtons.add(b);
        }
        addButton.bringToFront();
        switchModeButton.bringToFront();
        while (menuButtons.size() > ms.size()) {
            final ImageView b = menuButtons.remove(menuButtons.size() - 1);
            removeView(b);
            circleButtons.remove(b);
            circleButtonBg.remove(b);
        }
        if (spoilerEffect != null && !hasAnySpoiler()) {
            spoilerEffect.detach(this);
            spoilerEffect = null;
        }
    }

    private boolean hasAnySpoiler() {
        for (int i = 0; i < items.size(); i++) {
            final MediaUploadState m = items.get(i).getMedia();
            if (m != null && m.hasSpoiler) return true;
        }
        return false;
    }

    private void onMenuClicked(int index) {
        if (delegate == null || currentRow == null) return;
        final List<MediaUploadState> ms = medias();
        if (index < 0 || index >= ms.size() || index >= menuButtons.size()) return;
        final MediaUploadState media = ms.get(index);
        final ItemOptions o = delegate.makeMenu(menuButtons.get(index));
        if (o == null) return;
        final BlockRow menuRow = currentRow;
        if (isGalleryRow() && ms.size() >= 2 && media.state != MediaUploadState.STATE_EMPTY) {
            o.add(LocaleController.getString(isMediaSelected(media) ? R.string.Deselect : R.string.Select), () -> {
                if (currentRow == menuRow && medias().contains(media)) toggleMediaSelection(media);
            });
            if (isMediaSelectionActive()) {
                o.add(LocaleController.getString(R.string.SelectAll), () -> {
                    if (currentRow == menuRow) selectAllMedia();
                });
                o.add(LocaleController.getString(R.string.DeselectAll), () -> {
                    if (currentRow == menuRow) clearMediaSelection();
                });
            }
        }
        if (media.isReady()) {
            final BlockRow row = currentRow;
            o.add(R.drawable.msg_replace, LocaleController.getString(R.string.Replace),
                () -> { if (delegate != null && currentRow == row) delegate.onReplaceMedia(row, media); });
        }
        o.add(
            media.hasSpoiler ? R.drawable.msg_spoiler_off : R.drawable.msg_spoiler,
            LocaleController.getString(media.hasSpoiler ? R.string.DisablePhotoSpoiler : R.string.EnablePhotoSpoiler),
            () -> { if (delegate != null && currentRow != null) delegate.onToggleSpoiler(currentRow, media); }
        );
        o.add(
            R.drawable.msg_delete,
            LocaleController.getString(R.string.Delete),
            true,
            () -> { if (delegate != null && currentRow != null) delegate.onDeleteMedia(currentRow, media); }
        );
        o.translate(0, -dp(38));
        if (glass) {
            o.setBlur(false, true);
            o.setDimAlpha(0);
        }
        o.show();
    }

    private void pruneMediaSelection() {
        if (currentRow == null || currentRow.selectedMedia == null) return;
        if (!isGalleryRow() || medias().size() < 2) {
            currentRow.selectedMedia = null;
            return;
        }
        currentRow.selectedMedia.retainAll(medias());
        if (currentRow.selectedMedia.isEmpty()) currentRow.selectedMedia = null;
    }

    private boolean isMediaSelectionActive() {
        return currentRow != null && currentRow.selectedMedia != null && !currentRow.selectedMedia.isEmpty();
    }

    private boolean isMediaSelected(MediaUploadState media) {
        return isMediaSelectionActive() && currentRow.selectedMedia.contains(media);
    }

    private void toggleMediaSelection(MediaUploadState media) {
        if (currentRow == null || !isGalleryRow() || !medias().contains(media)
                || media.state == MediaUploadState.STATE_EMPTY) return;
        if (currentRow.selectedMedia == null) currentRow.selectedMedia = new HashSet<>();
        if (!currentRow.selectedMedia.add(media)) currentRow.selectedMedia.remove(media);
        if (currentRow.selectedMedia.isEmpty()) currentRow.selectedMedia = null;
        invalidate();
    }

    private void selectAllMedia() {
        if (currentRow == null || !isGalleryRow()) return;
        currentRow.selectedMedia = new HashSet<>();
        for (MediaUploadState media : medias()) {
            if (media.state != MediaUploadState.STATE_EMPTY) currentRow.selectedMedia.add(media);
        }
        pruneMediaSelection();
        invalidate();
    }

    void clearMediaSelection() {
        if (currentRow == null) return;
        currentRow.selectedMedia = null;
        invalidate();
    }

    private void drawMediaSelection(Canvas canvas) {
        if (!isMediaSelectionActive()) return;
        final float left = getPaddingLeft();
        canvas.save();
        canvas.clipRect(left, getPaddingTop(), getWidth() - getPaddingRight(), getPaddingTop() + imageH);
        for (int i = 0; i < items.size() && i < itemRects.size(); i++) {
            final MediaUploadState media = items.get(i).getMedia();
            if (media == null || media.state == MediaUploadState.STATE_EMPTY || reorderGroup.contains(media)) continue;
            final RectF r = animatedMediaBounds(media, itemRects.get(i));
            final float cx = left + r.right - dp(16), cy = r.bottom - dp(16);
            final boolean checked = isMediaSelected(media);
            mediaCheckPaint.setStyle(Paint.Style.FILL);
            mediaCheckPaint.setColor(checked ? Theme.getColor(Theme.key_checkbox, resourcesProvider) : 0x66000000);
            canvas.drawCircle(cx, cy, dp(11), mediaCheckPaint);
            mediaCheckPaint.setStyle(Paint.Style.STROKE);
            mediaCheckPaint.setStrokeWidth(dp(2));
            mediaCheckPaint.setColor(Color.WHITE);
            canvas.drawCircle(cx, cy, dp(10), mediaCheckPaint);
            if (checked) {
                mediaCheckPaint.setStrokeCap(Paint.Cap.ROUND);
                mediaCheckPaint.setStrokeJoin(Paint.Join.ROUND);
                mediaCheckPath.rewind();
                mediaCheckPath.moveTo(cx - dp(5), cy);
                mediaCheckPath.lineTo(cx - dp(1), cy + dp(4));
                mediaCheckPath.lineTo(cx + dp(6), cy - dp(4));
                canvas.drawPath(mediaCheckPath, mediaCheckPaint);
            }
            mediaCheckPaint.setStyle(Paint.Style.FILL);
        }
        canvas.restore();
    }

    @Override
    public BlockRow getRow() {
        return currentRow;
    }

    @Override
    public RichEditText getCaptionEditText() {
        return caption.editText;
    }

    @Override
    public void persistCaption() {
        caption.persist();
    }

    @Override
    public boolean isPressOnCaption(int localX, int localY) {
        return caption.isPressOnCaption(localX, localY);
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        for (int i = 0; i < items.size(); i++) items.get(i).attach();
    }

    @Override
    protected void onDetachedFromWindow() {
        resetMediaReorder();
        super.onDetachedFromWindow();
        attached = false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        dragging = false;
        for (int i = 0; i < items.size(); i++) items.get(i).detach();
        if (spoilerEffect != null) {
            spoilerEffect.detach(this);
            spoilerEffect = null;
        }
        if (settleAnimator != null) { settleAnimator.cancel(); settleAnimator = null; }
    }

    private SpoilerEffect2 getSpoilerEffect() {
        if (!attached || !SpoilerEffect2.supports()) return null;
        if (spoilerEffect != null && spoilerEffect.destroyed) spoilerEffect = null;
        if (spoilerEffect == null) spoilerEffect = SpoilerEffect2.getInstance(this);
        return spoilerEffect;
    }

    @Override
    public void updateColors() {
        backgroundPaint.setColor(Theme.getColor(Theme.key_chat_inFileBackground, resourcesProvider));
        selectionPaint.setColor(Theme.getColor(Theme.key_chat_inTextSelectionHighlight, resourcesProvider));
        if (caption != null) caption.applyColors();
    }
    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_chat_inFileBackground);
        colors.add(Theme.key_chat_inTextSelectionHighlight);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int w = MeasureSpec.getSize(widthMeasureSpec);
        final int insL = getPaddingLeft(), insR = getPaddingRight();
        final int contentW = Math.max(0, w - insL - insR);
        final float p = modeProgress.set(isSlideshow() ? 1f : 0f);
        computeGeometry(contentW);
        imageW = contentW;
        imageH = Math.round(AndroidUtilities.lerp(collageH, slideH, p));
        buildItemRects(p);
        final int cm = captionMargin();
        final int capH = caption.measure(insL - cm, insR - cm, w);
        setMeasuredDimension(w, getPaddingTop() + imageH + capH + getPaddingBottom());
        addButton.measure(MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY));
        switchModeButton.measure(MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY));
        for (int i = 0; i < menuButtons.size(); i++) {
            menuButtons.get(i).measure(MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(32), MeasureSpec.EXACTLY));
        }
        if (modeProgress.isInProgress()) requestLayout();
    }

    private void computeGeometry(int w) {
        collageRects.clear();
        final int top = getPaddingTop();
        final int n = items.size();
        if (n == 0) {
            collageH = slideH = dp(DEFAULT_HEIGHT_DP) - getPaddingTop() - getPaddingBottom();
            slideW = w;
            return;
        }
        if (n == 1) {
            final RichMediaItem it = items.get(0);
            final int natW = it.getWidth();
            final int natH = it.getHeight();
            int width = w;
            int height;
            if (natW > 0 && natH > 0) {
                float scale = width / (float) Math.max(1, natW);
                height = (int) (scale * natH);
                final int maxH = (int) (Math.max(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) * 0.55f);
                if (height > maxH) {
                    height = maxH;
                    scale = height / (float) Math.max(1, natH);
                    width = (int) (scale * natW);
                }
            } else {
                height = dp(DEFAULT_HEIGHT_DP) - getPaddingTop() - getPaddingBottom();
            }
            final int left = (w - width) / 2;
            collageRects.add(new RectF(left, top, left + width, top + height));
            collageH = height;
            slideW = width;
            slideH = height;
            return;
        }

        final float[] ratios = new float[n];
        for (int i = 0; i < n; i++) ratios[i] = aspectRatio(items.get(i));
        final MessageObject.GroupedMessagePosition[] positions = RichMessageLayout.computeGrouped(ratios);

        final int maxSizeWidth = 1000;
        int maxRow = 0;
        for (MessageObject.GroupedMessagePosition p : positions) maxRow = Math.max(maxRow, p.maxY);

        final float[] rowH = new float[maxRow + 1];
        for (MessageObject.GroupedMessagePosition p : positions) {
            if (p.minY == p.maxY) rowH[p.minY] = Math.max(rowH[p.minY], p.ph);
        }
        for (MessageObject.GroupedMessagePosition p : positions) {
            if (p.minY != p.maxY) {
                final int span = p.maxY - p.minY + 1;
                if (p.siblingHeights != null && p.siblingHeights.length == span) {
                    for (int r = 0; r < span; ++r) {
                        rowH[p.minY + r] = Math.max(rowH[p.minY + r], p.siblingHeights[r]);
                    }
                } else {
                    final float per = p.ph / span;
                    for (int r = p.minY; r <= p.maxY; ++r) rowH[r] = Math.max(rowH[r], per);
                }
            }
        }

        final float pixelMaxHeight = Math.max(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) * 0.5f;
        final int[] rowYPx = new int[maxRow + 2];
        float acc = 0f;
        for (int r = 0; r <= maxRow; ++r) {
            rowYPx[r] = Math.round(acc * pixelMaxHeight);
            acc += rowH[r];
        }
        rowYPx[maxRow + 1] = Math.round(acc * pixelMaxHeight);

        final int gap = dp(GAP_DP);
        for (int i = 0; i < positions.length; ++i) {
            final MessageObject.GroupedMessagePosition p = positions[i];
            final int yPx = rowYPx[p.minY];
            int hPx = rowYPx[p.maxY + 1] - yPx;

            int xPx;
            if (p.leftSpanOffset > 0) {
                xPx = Math.round(p.leftSpanOffset * w / (float) maxSizeWidth);
            } else {
                int leftUnits = 0;
                for (int j = 0; j < positions.length; ++j) {
                    if (j == i) continue;
                    final MessageObject.GroupedMessagePosition q = positions[j];
                    if (q.minY <= p.minY && q.maxY >= p.minY && q.minX < p.minX) {
                        leftUnits += q.pw;
                    }
                }
                xPx = Math.round(leftUnits * w / (float) maxSizeWidth);
            }

            int wPx;
            if ((p.flags & MessageObject.POSITION_FLAG_RIGHT) != 0) {
                wPx = w - xPx;
            } else {
                wPx = Math.round(p.pw * w / (float) maxSizeWidth);
                wPx -= gap;
            }
            if ((p.flags & MessageObject.POSITION_FLAG_BOTTOM) == 0) {
                hPx -= gap;
            }

            collageRects.add(new RectF(xPx, top + yPx, xPx + Math.max(0, wPx), top + yPx + Math.max(0, hPx)));
        }
        collageH = rowYPx[maxRow + 1];

        slideW = w;
        float avg = 0f;
        for (int i = 0; i < n; i++) avg += aspectRatio(items.get(i));
        avg /= n;
        int sh = (int) (slideW / Math.max(0.5f, avg));
        final int maxH = (int) (Math.max(AndroidUtilities.displaySize.x, AndroidUtilities.displaySize.y) * 0.55f);
        if (sh > maxH) sh = maxH;
        slideH = sh;
    }

    private void buildItemRects(float p) {
        itemRects.clear();
        final int n = items.size();
        if (n == 0) return;
        final int top = getPaddingTop();
        if (n == 1) {
            itemRects.add(new RectF(collageRects.get(0)));
            return;
        }
        final float dx = -pageOffset * slideW;
        for (int i = 0; i < n && i < collageRects.size(); i++) {
            final RectF c = collageRects.get(i);
            final float sx = (i - currentPage) * slideW + dx;
            itemRects.add(new RectF(
                AndroidUtilities.lerp(c.left, sx, p),
                AndroidUtilities.lerp(c.top, top, p),
                AndroidUtilities.lerp(c.right, sx + slideW, p),
                AndroidUtilities.lerp(c.bottom, top + slideH, p)
            ));
        }
    }

    private static float aspectRatio(RichMediaItem item) {
        final int w = item.getWidth();
        final int h = item.getHeight();
        return (w > 0 && h > 0) ? w / (float) h : 1f;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int insL = getPaddingLeft(), insR = getPaddingRight();
        final int fullW = right - left;
        final int contentW = Math.max(0, fullW - insL - insR);
        final int contentRight = fullW - insR;
        final int cm = captionMargin();
        caption.layout(insL - cm, insR - cm, fullW, getPaddingTop() + imageH);

        final int inset = dp(6);
        addButton.layout(contentRight - inset - addButton.getMeasuredWidth(), getPaddingTop() + inset, contentRight - inset, getPaddingTop() + inset + addButton.getMeasuredHeight());
        switchModeButton.layout(contentRight - inset - inset - addButton.getMeasuredWidth() - switchModeButton.getMeasuredWidth(), getPaddingTop() + inset, contentRight - inset - inset - addButton.getMeasuredWidth(), getPaddingTop() + inset + addButton.getMeasuredHeight());

        final List<MediaUploadState> ms = medias();
        for (int i = 0; i < menuButtons.size(); i++) {
            final ImageView b = menuButtons.get(i);
            final boolean hasContent = i < ms.size() && ms.get(i).state != MediaUploadState.STATE_EMPTY;
            if (!hasContent || i >= itemRects.size()) { b.setVisibility(GONE); continue; }
            final RectF r = itemRects.get(i);
            final boolean visible = r.right > 0 && r.left < contentW && r.bottom > getPaddingTop() && r.top < getPaddingTop() + imageH;
            if (!visible) { b.setVisibility(GONE); continue; }
            final int bx = (int) r.left + inset + insL;
            final int by = (int) r.top + inset;
            b.layout(bx, by, bx + b.getMeasuredWidth(), by + b.getMeasuredHeight());

            float alpha = 1f;
            if (glass) {
                final int clusterLeft = (switchModeButton.getVisibility() == VISIBLE ? switchModeButton.getLeft() : addButton.getLeft()) - dp(4);
                final int br = bx + b.getMeasuredWidth();
                if (br > clusterLeft) {
                    alpha = Math.max(0f, 1f - (br - clusterLeft) / (float) b.getMeasuredWidth());
                }
            }
            b.setAlpha(alpha);
            b.setVisibility(alpha <= 0.01f ? GONE : VISIBLE);
        }
    }

    private boolean isCellSelected() {
        if (delegate == null) return false;
        TextSelectionHelper.ArticleTextSelectionHelper helper = delegate.getSelectionHelper();
        if (helper == null || !helper.isInSelectionMode()) return false;
        if (!(getParent() instanceof RecyclerView)) return false;
        int myPos = ((RecyclerView) getParent()).getChildAdapterPosition(this);
        if (myPos < 0) return false;
        return myPos > helper.getStartCell() && myPos <= helper.getEndCell();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int top = getPaddingTop();
        drawMedia(canvas);

        final float p = modeProgress.get();
        if (items.size() >= 2 && p > 0.001f) {
            drawDots(canvas, p);
        }

        if (isCellSelected()) {
            final int insL = getPaddingLeft();
            canvas.drawRect(insL, top, getWidth() - getPaddingRight(), top + imageH, selectionPaint);
        }

        drawGlassButtons(canvas);

        if (modeProgress.isInProgress()) {
            requestLayout();
        }
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        if (hideReorderMenu(child)) return true;
        if (menuButtons.contains(child) && RichBlockChrome.quoteDepth(currentRow) > 0) {
            canvas.save();
            clipPath.rewind();
            clipPath.addRoundRect(getPaddingLeft(), getPaddingTop(), getPaddingLeft() + Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight()), getPaddingTop() + imageH, dp(8), dp(8), Path.Direction.CW);
            canvas.clipPath(clipPath);
            boolean r = super.drawChild(canvas, child, drawingTime);
            canvas.restore();
            return r;
        }
        return super.drawChild(canvas, child, drawingTime);
    }

    private void drawMedia(Canvas canvas) {
        final int top = getPaddingTop();
        final int insL = getPaddingLeft();
        final int contentW = Math.max(0, getWidth() - insL - getPaddingRight());
        canvas.save();
        canvas.translate(insL, 0);
        if (RichBlockChrome.quoteDepth(currentRow) > 0) {
            clipPath.rewind();
            clipPath.addRoundRect(0, top, contentW, top + imageH, dp(8), dp(8), Path.Direction.CW);
            canvas.clipPath(clipPath);
        } else {
            canvas.clipRect(0, top, contentW, top + imageH);
        }
        final boolean slideshow = isSlideshow() && items.size() >= 2;
        final boolean inQuote = RichBlockChrome.quoteDepth(currentRow) > 0;
        final int roundRadius = inQuote ? dp(8) : 0;
        if (slideshow && (currentPage == 0 && pageOffset < 0 || currentPage == items.size() - 1 && pageOffset > 0)) {
            canvas.drawRect(0, top, contentW, top + imageH, backgroundPaint);
        }
        // singular media that doesn't fill the cell width: fill the side gaps with a blurred copy
        if (items.size() == 1 && itemRects.size() == 1) {
            final RectF r = itemRects.get(0);
            if (r.left > 0.5f || r.right < contentW - 0.5f) {
                AndroidUtilities.rectTmp.set(0, top, contentW, top + imageH);
                items.get(0).drawBlurBackground(canvas, AndroidUtilities.rectTmp);
            }
        }
        for (int i = 0; i < items.size() && i < itemRects.size(); i++) {
            final RichMediaItem item = items.get(i);
            final RectF target = itemRects.get(i);
            final MediaUploadState media = item.getMedia();
            if (reorderMedia != null && reorderGroup.contains(media)) {
                canvas.drawRect(target, backgroundPaint);
                continue;
            }
            final RectF r = animatedMediaBounds(media, target);
            if (slideshow) {
                item.setRoundRadius(
                    i == 0 ? roundRadius : 0,
                    i == items.size() - 1 ? roundRadius : 0,
                    i == items.size() - 1 ? roundRadius : 0,
                    i == 0 ? roundRadius : 0
                );
            } else {
                item.setRoundRadius(0, 0, 0, 0);
            }
            if (!item.hasImage()) {
                canvas.drawRect(r, backgroundPaint);
            }
            item.draw(canvas, r);
            final MediaUploadState m = item.getMedia();
            if (m != null && m.hasSpoiler && item.hasImage()) {
                // overlay the blurred copy + particles on top of the just-drawn image to hide it
                item.drawSpoiler(canvas, r, getSpoilerEffect(), this);
            }
        }
        if (reorderMedia != null && !(getParent() instanceof RichEditorListView)) {
            final int index = medias().indexOf(reorderMedia);
            if (index >= 0 && index < items.size()) drawFloatingMedia(canvas, index);
        }
        canvas.restore();
    }

    private void drawGlassButtons(Canvas canvas) {
        if (!glass || blurSource == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        final int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (canvas.isHardwareAccelerated() && !blurSource.inRecording()) {
            final RecordingCanvas rc = blurSource.beginRecording(w, h);
            try {
                drawMedia(rc);
            } finally {
                blurSource.endRecording();
            }
        }

        for (int i = 0; i < circleButtons.size(); i++) {
            final ImageView b = circleButtons.get(i);
            if (b == addButton || b == switchModeButton) continue;
            drawGlassButton(canvas, b);
        }
        drawGlassButton(canvas, switchModeButton);
        drawGlassButton(canvas, addButton);
    }

    private void drawGlassButton(Canvas canvas, ImageView b) {
        if (b.getVisibility() != VISIBLE || hideReorderMenu(b)) return;
        final BlurredBackgroundDrawable bg = circleButtonBg.get(b);
        if (bg == null) return;
        bg.setBounds(b.getLeft(), b.getTop(), b.getRight(), b.getBottom());
        bg.setAlpha((int) (b.getAlpha() * 255));
        bg.invalidateDisplayList();
        bg.draw(canvas);
    }

    private void drawDots(Canvas canvas, float progress) {
        if (slideDotPaint == null) {
            slideDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            slideDotPaint.setColor(0xFFFFFFFF);
            slideDotPaint.setShadowLayer(dpf2(3), 0, dpf2(1), 0x80000000);
        }
        final int n = items.size();
        final float dotsY = getPaddingTop() + imageH - dp(7 + 16) + dp(5);
        final int totalWidth = n * dp(7) + (n - 1) * dp(6) + dp(4);
        final int insL = getPaddingLeft();
        final int contentW = Math.max(0, getWidth() - insL - getPaddingRight());
        final float selectedPage = currentPage + pageOffset;
        float xOffset;
        if (totalWidth < contentW) {
            xOffset = insL + (contentW - totalWidth) / 2f;
        } else {
            xOffset = insL + dp(4);
            final int size = dp(13);
            final int halfCount = (contentW - dp(8)) / 2 / size;
            final float maxShift = Math.max(0, n - halfCount * 2 - 1);
            xOffset -= Utilities.clamp(selectedPage - halfCount, maxShift, 0) * size;
        }
        canvas.save();
        canvas.clipRect(insL, getPaddingTop() + imageH - dp(7 + 16), insL + contentW, getPaddingTop() + imageH);
        for (int a = 0; a < n; a++) {
            final float selection = Math.max(0, 1f - Math.abs(a - selectedPage));
            final float radius = dp(2) + dp(1) * selection;
            slideDotPaint.setAlpha((int) ((0xA0 + (0xFF - 0xA0) * selection) * progress));
            final float cx = xOffset + dp(4) + dp(13) * a;
            canvas.drawCircle(cx, dotsY, radius, slideDotPaint);
        }
        canvas.restore();
    }

    // Gallery thumbnails own a long hold; ordinary swipe and captions keep their native gestures.
    boolean ownsMediaReorderSurface(float x, float y) {
        return isGalleryRow() && items.size() >= 2 && !modeProgress.isInProgress()
                && insideMediaSurface(x, y);
    }

    private boolean insideMediaSurface(float x, float y) {
        return y >= getPaddingTop() && y < getPaddingTop() + imageH
                && x >= getPaddingLeft() && x < getWidth() - getPaddingRight();
    }

    int mediaDropIndex(float x, float y) {
        if (currentRow == null || !insideMediaSurface(x, y) || modeProgress.isInProgress()) return -1;
        if (isSlideshow() && items.size() >= 2 && y >= getPaddingTop() + imageH - dp(23)) {
            // The dot strip is an explicit destination for pages not currently visible.
            final int n = items.size(), contentW = getWidth() - getPaddingLeft() - getPaddingRight();
            final int totalWidth = n * dp(7) + (n - 1) * dp(6) + dp(4);
            float offset = getPaddingLeft() + dp(4);
            if (totalWidth < contentW) {
                offset = getPaddingLeft() + (contentW - totalWidth) / 2f;
            } else {
                final int halfCount = (contentW - dp(8)) / 2 / dp(13);
                final float maxShift = Math.max(0, n - halfCount * 2 - 1);
                offset -= Utilities.clamp(currentPage + pageOffset - halfCount, maxShift, 0) * dp(13);
            }
            final int index = Math.round((x - offset - dp(4)) / dp(13));
            if (index >= 0 && index < n && Math.abs(x - offset - dp(4) - index * dp(13)) <= dp(7)) return index;
        }
        return itemIndexAt(x, y);
    }

    boolean hasActiveMediaDrag() {
        return reorderMedia != null;
    }

    void drawMediaDragOverlay(Canvas canvas) {
        if (reorderMedia == null) return;
        final int index = medias().indexOf(reorderMedia);
        if (index < 0 || index >= items.size()) return;
        canvas.save();
        canvas.translate(getX() + getPaddingLeft(), getY());
        drawFloatingMedia(canvas, index);
        canvas.restore();
    }

    private void drawFloatingMedia(Canvas canvas, int index) {
        final RichMediaItem item = items.get(index);
        final RectF floating = floatingMediaBounds();
        item.setRoundRadius(dp(8), dp(8), dp(8), dp(8));
        canvas.drawRect(floating, backgroundPaint);
        item.draw(canvas, floating);
        if (reorderMedia.hasSpoiler && item.hasImage()) {
            item.drawSpoiler(canvas, floating, getSpoilerEffect(), this);
        }
        if (reorderGroup.size() > 1) {
            final String count = Integer.toString(reorderGroup.size());
            final float cx = floating.right - dp(8), cy = floating.top + dp(8);
            mediaCheckPaint.setStyle(Paint.Style.FILL);
            mediaCheckPaint.setColor(Theme.getColor(Theme.key_checkbox, resourcesProvider));
            canvas.drawCircle(cx, cy, dp(13), mediaCheckPaint);
            mediaCheckPaint.setColor(Color.WHITE);
            mediaCheckPaint.setTextSize(dp(13));
            mediaCheckPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(count, cx, cy - (mediaCheckPaint.ascent() + mediaCheckPaint.descent()) / 2f, mediaCheckPaint);
        }
        if (reorderScale.isInProgress() && getParent() instanceof View) ((View) getParent()).postInvalidateOnAnimation();
    }

    private boolean hideReorderMenu(View button) {
        final int index = menuButtons.indexOf(button);
        if (index < 0) return false;
        return reorderAnimator != null || reorderMedia != null && index < items.size()
                && reorderGroup.contains(items.get(index).getMedia());
    }

    private RectF animatedMediaBounds(MediaUploadState media, RectF target) {
        final RectF from = reorderFrom.get(media);
        if (from == null || reorderProgress >= 1f) return target;
        reorderInterpolated.set(
                AndroidUtilities.lerp(from.left, target.left, reorderProgress),
                AndroidUtilities.lerp(from.top, target.top, reorderProgress),
                AndroidUtilities.lerp(from.right, target.right, reorderProgress),
                AndroidUtilities.lerp(from.bottom, target.bottom, reorderProgress));
        return reorderInterpolated;
    }

    private RectF floatingMediaBounds() {
        final float scale = reorderScale.set(.72f);
        final float halfW = reorderSource.width() * scale / 2f;
        final float halfH = reorderSource.height() * scale / 2f;
        final float cx = reorderSource.centerX() + reorderX - reorderDownX;
        final float cy = reorderSource.centerY() + reorderY - reorderDownY;
        reorderFloating.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
        return reorderFloating;
    }

    private void beginMediaReorder() {
        final MediaUploadState candidate = reorderCandidate;
        reorderCandidate = null;
        if (candidate == null || !isAttachedToWindow() || !ownsMediaReorderSurface(reorderDownX, reorderDownY)
                || delegate == null || delegate.getSelectionHelper() != null
                && delegate.getSelectionHelper().isInSelectionMode()) return;
        final int index = medias().indexOf(candidate);
        if (index < 0 || index >= itemRects.size() || itemIndexAt(reorderDownX, reorderDownY) != index
                || dragging || settleAnimator != null && settleAnimator.isRunning()) return;
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
        reorderMedia = candidate;
        reorderGroup.clear();
        if (isMediaSelected(candidate)) {
            for (MediaUploadState media : medias()) {
                if (isMediaSelected(media)) reorderGroup.add(media);
            }
        } else {
            reorderGroup.add(candidate);
        }
        reorderSource.set(itemRects.get(index));
        reorderX = reorderDownX;
        reorderY = reorderDownY;
        reorderScale.set(1f, true);
        reorderSuppressTap = true;
        pressedItem = -1;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    }

    private void cancelMediaReorder() {
        removeCallbacks(beginMediaReorder);
        reorderCandidate = null;
        if (reorderMedia == null) return;
        reorderMedia = null;
        reorderGroup.clear();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (getParent() instanceof View) ((View) getParent()).invalidate();
        invalidate();
    }

    private void clearReorderAnimation() {
        if (reorderAnimator != null) {
            final ValueAnimator old = reorderAnimator;
            reorderAnimator = null;
            old.cancel();
        }
        reorderFrom.clear();
        reorderProgress = 1f;
    }

    private void resetMediaReorder() {
        cancelMediaReorder();
        clearReorderAnimation();
        reorderSuppressTap = false;
    }

    private void finishMediaReorder(float x, float y) {
        final MediaUploadState media = reorderMedia;
        if (media == null) return;
        reorderX = x;
        reorderY = y;
        final int destination = mediaDropIndex(x, y);
        final List<MediaUploadState> states = medias();
        final int source = states.indexOf(media);
        final ArrayList<MediaUploadState> moving = new ArrayList<>(reorderGroup);
        clearReorderAnimation();
        if (source >= 0 && getParent() instanceof RichEditorListView && !insideMediaSurface(x, y)) {
            final RichEditorListView list = (RichEditorListView) getParent();
            final RichMediaCell target = list.mediaCellAt(getX() + x, getY() + y, this);
            if (target != null) {
                final int targetIndex = target.mediaDropIndex(getX() + x - target.getX(), getY() + y - target.getY());
                final BlockRow sourceRow = currentRow;
                final BlockRow targetRow = target.getRow();
                final IdentityHashMap<MediaUploadState, RectF> targetFrom = target.snapshotMediaBounds();
                final IdentityHashMap<MediaUploadState, RectF> sourceFrom = snapshotMediaBounds();
                for (MediaUploadState moved : moving) sourceFrom.remove(moved);
                final RectF floating = new RectF(floatingMediaBounds());
                floating.offset(getX() + getPaddingLeft() - target.getX() - target.getPaddingLeft(), getY() - target.getY());
                for (MediaUploadState moved : moving) targetFrom.put(moved, new RectF(floating));
                cancelMediaReorder();
                if (targetIndex >= 0 && delegate != null && delegate.onMoveMediaAcrossRows(sourceRow, moving, targetRow, targetIndex)) {
                    list.animateMediaDrop(sourceRow, sourceFrom);
                    list.animateMediaDrop(targetRow, targetFrom);
                    return;
                }
                return;
            }
        }
        if (source < 0 || source >= itemRects.size() || !ownsMediaReorderSurface(x, y)
                || destination < 0 || destination >= states.size()) {
            cancelMediaReorder();
            return;
        }
        for (int i = 0; i < states.size() && i < itemRects.size(); i++) {
            reorderFrom.put(states.get(i), new RectF(moving.contains(states.get(i)) ? floatingMediaBounds() : itemRects.get(i)));
        }
        cancelMediaReorder();
        final boolean changed = source != destination && delegate != null
                && delegate.onMoveMedia(currentRow, moving, media, destination);
        if (changed) {
            if (isSlideshow()) {
                currentPage = Math.max(0, medias().indexOf(media));
                pageOffset = 0f;
            }
            refresh();
        }
        startReorderAnimation();
    }

    IdentityHashMap<MediaUploadState, RectF> snapshotMediaBounds() {
        final IdentityHashMap<MediaUploadState, RectF> result = new IdentityHashMap<>();
        for (int i = 0; i < items.size() && i < itemRects.size(); i++) {
            result.put(items.get(i).getMedia(), new RectF(itemRects.get(i)));
        }
        return result;
    }

    void animateMediaDrop(IdentityHashMap<MediaUploadState, RectF> from) {
        clearReorderAnimation();
        reorderFrom.putAll(from);
        startReorderAnimation();
    }

    private void startReorderAnimation() {
        reorderProgress = 0f;
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        reorderAnimator = animator;
        animator.setDuration(240);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(a -> {
            reorderProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (reorderAnimator != animator) return;
                reorderAnimator = null;
                reorderFrom.clear();
                reorderProgress = 1f;
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final float x = event.getX();
        final float y = event.getY();
        final int act = event.getActionMasked();
        final boolean inImage = y >= getPaddingTop() && y < getPaddingTop() + imageH;
        final boolean slideMode = isSlideshow() && !modeProgress.isInProgress() && items.size() >= 2;

        if (act == MotionEvent.ACTION_DOWN) {
            resetMediaReorder();
            if (ownsMediaReorderSurface(x, y)) {
                final int index = itemIndexAt(x, y);
                final List<MediaUploadState> states = medias();
                if (index >= 0 && index < states.size() && states.get(index).state != MediaUploadState.STATE_EMPTY) {
                    reorderCandidate = states.get(index);
                    reorderDownX = x;
                    reorderDownY = y;
                    postDelayed(beginMediaReorder, ViewConfiguration.getLongPressTimeout());
                }
            }
        } else if (reorderMedia != null) {
            if (act == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1) {
                reorderX = x;
                reorderY = y;
                if (getParent() instanceof View) ((View) getParent()).invalidate();
                invalidate();
            } else if (act == MotionEvent.ACTION_UP) {
                finishMediaReorder(x, y);
            } else if (act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_POINTER_DOWN) {
                cancelMediaReorder();
            }
            return true;
        } else if (reorderCandidate != null) {
            final float dx = x - reorderDownX, dy = y - reorderDownY;
            final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (act == MotionEvent.ACTION_MOVE && dx * dx + dy * dy > slop * slop
                    || act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_POINTER_DOWN) {
                cancelMediaReorder();
                if ((!slideMode && act == MotionEvent.ACTION_MOVE) || act == MotionEvent.ACTION_POINTER_DOWN) {
                    reorderSuppressTap = true;
                    pressedItem = -1;
                }
            }
        }
        if (reorderSuppressTap) {
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_POINTER_DOWN) {
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
                if (dragging) {
                    dragging = false;
                    settle(0f);
                }
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            }
            return true;
        }

        if (slideMode) {
            if (act == MotionEvent.ACTION_DOWN) {
                if (!inImage) return super.onTouchEvent(event);
                if (touchSlop == 0) {
                    final ViewConfiguration configuration = ViewConfiguration.get(getContext());
                    touchSlop = configuration.getScaledTouchSlop();
                    minFlingVelocity = configuration.getScaledMinimumFlingVelocity();
                    maxFlingVelocity = configuration.getScaledMaximumFlingVelocity();
                }
                downX = x; downY = y;
                dragging = false;
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                else velocityTracker.clear();
                velocityTracker.addMovement(event);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                if (settleAnimator != null) { settleAnimator.cancel(); settleAnimator = null; }
                pressedItem = currentPage;
                return true;
            } else if (act == MotionEvent.ACTION_MOVE) {
                if (velocityTracker != null) velocityTracker.addMovement(event);
                final float ddx = x - downX, ddy = y - downY;
                if (!dragging && Math.abs(ddx) > touchSlop && Math.abs(ddx) > Math.abs(ddy)) {
                    dragging = true;
                    pressedItem = -1;
                }
                if (dragging) {
                    float off = -ddx / slideW;
                    if (currentPage == 0 && off < 0) off *= 0.3f;
                    if (currentPage == items.size() - 1 && off > 0) off *= 0.3f;
                    pageOffset = off;
                    requestLayout();
                    invalidate();
                }
                return true;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                float velocityX = 0;
                if (act == MotionEvent.ACTION_UP && velocityTracker != null) {
                    velocityTracker.addMovement(event);
                    velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
                    final float vx = velocityTracker.getXVelocity();
                    final float vy = velocityTracker.getYVelocity();
                    if (Math.abs(vx) >= minFlingVelocity && Math.abs(vx) > Math.abs(vy)) {
                        velocityX = vx;
                    }
                }
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                if (dragging) {
                    dragging = false;
                    settle(velocityX);
                } else if (act == MotionEvent.ACTION_UP && pressedItem == currentPage) {
                    handleTap(currentPage);
                }
                pressedItem = -1;
                return true;
            }
            return true;
        }

        if (act == MotionEvent.ACTION_DOWN) {
            if (!inImage) return super.onTouchEvent(event);
            pressedItem = itemIndexAt(x, y);
            return true;
        } else if (act == MotionEvent.ACTION_UP) {
            if (inImage && itemIndexAt(x, y) == pressedItem) {
                handleTap(pressedItem);
            }
            final boolean wasPressed = pressedItem != -1 || inImage;
            pressedItem = -1;
            return wasPressed || super.onTouchEvent(event);
        } else if (act == MotionEvent.ACTION_CANCEL) {
            pressedItem = -1;
        }
        return super.onTouchEvent(event);
    }

    private void settle(float velocityX) {
        final int n = items.size();
        int targetDelta = 0;
        if (velocityX < 0 && currentPage < n - 1) targetDelta = 1;
        else if (velocityX > 0 && currentPage > 0) targetDelta = -1;
        else if (pageOffset > 0.5f && currentPage < n - 1) targetDelta = 1;
        else if (pageOffset < -0.5f && currentPage > 0) targetDelta = -1;
        final int target = currentPage + targetDelta;
        final float from = pageOffset;
        final float to = target - currentPage;
        settleAnimator = ValueAnimator.ofFloat(from, to);
        settleAnimator.setDuration(220);
        settleAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        settleAnimator.addUpdateListener(a -> {
            pageOffset = (float) a.getAnimatedValue();
            requestLayout();
            invalidate();
        });
        settleAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                currentPage = target;
                pageOffset = 0;
                requestLayout();
                invalidate();
            }
        });
        settleAnimator.start();
    }

    private int itemIndexAt(float x, float y) {
        for (int i = 0; i < itemRects.size(); i++) {
            if (itemRects.get(i).contains(x - getPaddingLeft(), y)) return i;
        }
        return -1;
    }

    private void handleTap(int index) {
        if (delegate == null || currentRow == null) return;
        final List<MediaUploadState> ms = medias();
        if (isMediaSelectionActive() && index >= 0 && index < ms.size()) {
            toggleMediaSelection(ms.get(index));
            return;
        }
        if (ms.isEmpty() || (ms.size() == 1 && ms.get(0).state == MediaUploadState.STATE_EMPTY)) {
            delegate.onMediaPick(currentRow);
            return;
        }
        if (index >= 0 && index < ms.size() && ms.get(index).isPending()) {
            delegate.onCancelUpload(currentRow, ms.get(index));
        }
    }

    @Override
    public void fillTextLayoutBlocks(ArrayList<TextSelectionHelper.TextLayoutBlock> out) {
        caption.fillTextLayoutBlocks(out);
    }

    private final Path clipPath = new Path();

    @Override
    protected void dispatchDraw(Canvas canvas) {
        checkCircleButtonsThemeColors();
        super.dispatchDraw(canvas);
        drawMediaSelection(canvas);
        caption.drawSelection(canvas);
    }

    public static final class Factory extends UItem.UItemFactory<RichMediaCell> {
        static { setup(new Factory()); }

        @Override
        public RichMediaCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            final RichMediaCell cell = new RichMediaCell(context, resourcesProvider);
            cell.setBackground(new RichEditor.DraggingDrawable(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider)));
            return cell;
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            ((RichMediaCell) view).bind((BlockRow) item.object, (Delegate) item.object2);
        }

        public static UItem of(BlockRow row, Delegate delegate) {
            final UItem item = UItem.ofFactory(Factory.class);
            item.id = (int) row.id;
            item.object = row;
            item.object2 = delegate;
            return item;
        }

        @Override
        public boolean equals(UItem a, UItem b) {
            return a.id == b.id;
        }

        @Override
        public boolean contentsEquals(UItem a, UItem b) {
            return a.id == b.id;
        }

        @Override
        public boolean isClickable() {
            return false;
        }
    }
}
