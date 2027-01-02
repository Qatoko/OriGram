/*
 * This is the source code of Telegram for Android v. 6.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2020.
 */

package org.telegram.ui.Components;

import static android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.lerp;
import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.hardware.Camera;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.util.Pair;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewPropertyAnimator;
import android.view.Window;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnimationNotificationsLocker;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.GalleryPhotoList;
import org.telegram.messenger.GalleryPhotoPool;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.VideoEditedInfo;
import org.telegram.messenger.camera.CameraController;
import org.telegram.messenger.camera.CameraView;
import org.telegram.utils.glass.GlassCaptureSignature;
import org.telegram.utils.glass.GlassEngine;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.BasePermissionsActivity;
import org.telegram.ui.Cells.PhotoAttachCameraCell;
import org.telegram.ui.Cells.PhotoAttachPermissionCell;
import org.telegram.ui.Cells.PhotoAttachPhotoCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.blur3.capture.IBlur3Capture;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.PhotoViewer;
import org.telegram.ui.Stars.StarsIntroActivity;
import org.telegram.ui.Stories.recorder.AlbumButton;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;
import org.telegram.utils.gallery.GalleryAlbum;
import org.telegram.utils.gallery.GalleryDiff;
import org.telegram.utils.gallery.GalleryItem;
import org.telegram.utils.gallery.GallerySnapshot;
import org.telegram.utils.gallery.GalleryStore;
import org.telegram.utils.grid.GridSpacing;
import org.telegram.utils.grid.GridMosaicLayout;
import org.telegram.messenger.OriGramMediaPickerSettings;
import org.telegram.utils.grid.GridSpacingDecoration;
import org.telegram.utils.grid.GridZoomCell;
import org.telegram.utils.grid.GridZoomController;
import org.telegram.utils.grid.GridZoomModel;
import org.telegram.utils.grid.GridZoomRenderer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressLint("ViewConstructor")
public class ChatAttachAlertPhotoLayout extends ChatAttachAlert.AttachAlertLayout implements NotificationCenter.NotificationCenterDelegate {

    private static final float RADIUS = 16f;
    private static final int VIEW_TYPE_AVATAR_CONSTRUCTOR = 4;
    private static final int SHOW_FAST_SCROLL_MIN_COUNT = 30;
    private final boolean needCamera;

    private RecyclerListView cameraPhotoRecyclerView;
    private LinearLayoutManager cameraPhotoLayoutManager;
    private PhotoAttachAdapter cameraAttachAdapter;

    private ActionBarMenuItem dropDownContainer;
    public TextView dropDown;
    private Drawable dropDownDrawable;

    public RecyclerListView gridView;
    private GridLayoutManager layoutManager;
    private PhotoAttachAdapter adapter;
    private EmptyTextProgressView progressView;
    private RecyclerViewItemRangeSelector itemRangeSelector;
    private int gridExtraSpace;
    private int oriGramGridContentHeight;
    private boolean shouldSelect;
    private int alertOnlyOnce;

    private int currentSelectedCount;

    private boolean isHidden;

    private AnimatorSet cameraInitAnimation;
    protected CameraViewInternal cameraView;
    private final CameraViewItemDecoration cameraViewItemDecoration;
    private TextView recordTime;
    private ImageView[] flashModeButton = new ImageView[2];
    private boolean flashAnimationInProgress;
    private float[] cameraViewLocation = new float[2];
    private int[] viewPosition = new int[2];
    private float cameraViewOffsetX;
    private float cameraViewOffsetY;
    private float cameraViewOffsetBottomY;
    public boolean cameraOpened;
    private boolean canSaveCameraPreview;
    private boolean cameraAnimationInProgress;
    private float cameraOpenProgress;
    private int[] animateCameraValues = new int[5];
    private int videoRecordTime;
    private Runnable videoRecordRunnable;
    private DecelerateInterpolator interpolator = new DecelerateInterpolator(1.5f);
    private FrameLayout cameraPanel;
    private ShutterButton shutterButton;
    private ZoomControlView zoomControlView;
    private AnimatorSet zoomControlAnimation;
    private Runnable zoomControlHideRunnable;
    private Runnable afterCameraInitRunnable;
    private Boolean isCameraFrontfaceBeforeEnteringEditMode = null;
    private TextView counterTextView;
    private TextView tooltipTextView;
    private ImageView switchCameraButton;
    private boolean takingPhoto;
    private static boolean mediaFromExternalCamera;
    private boolean articleMediaFromExternalCamera;

    private boolean isPickerMediaFromExternalCamera() {
        return parentAlert.articlePicker ? articleMediaFromExternalCamera : mediaFromExternalCamera;
    }

    private void setPickerMediaFromExternalCamera(boolean value) {
        if (parentAlert.articlePicker) articleMediaFromExternalCamera = value;
        else mediaFromExternalCamera = value;
    }
    // Keep the native reusable chat draft collections, but never let a nested article
    // picker clear the host gallery selection or mutate its editable photo entries.
    private static final ArrayList<Object> sharedCameraPhotos = new ArrayList<>();
    public static HashMap<Object, Object> selectedPhotos = new HashMap<>();
    public static ArrayList<Object> selectedPhotosOrder = new ArrayList<>();
    private final ArrayList<Object> pickerCameraPhotos = parentAlert.articlePicker ? new ArrayList<>() : sharedCameraPhotos;
    private final HashMap<Object, Object> pickerSelectedPhotos = parentAlert.articlePicker ? new HashMap<>() : selectedPhotos;
    private final ArrayList<Object> pickerSelectedPhotosOrder = parentAlert.articlePicker ? new ArrayList<>() : selectedPhotosOrder;
    public static int lastImageId = -1;
    private boolean cancelTakingPhotos;
    private boolean checkCameraWhenShown;
    private static final long OFFSCREEN_CAMERA_RELEASE_DELAY = 350;
    private boolean cameraReleaseScheduled, cameraRestoreScheduled;
    private boolean cameraPreviewExternallyPaused;
    private boolean cameraPreviewPausedForViewer;
    private boolean openCameraWhenReady;
    private boolean awaitingHeaderCameraFrame;
    private boolean headerCameraPermissionRequested;

    private final Runnable headerCameraFrameTimeout = () -> {
        if (awaitingHeaderCameraFrame && cameraOpened) closeCamera(false);
    };

    private void cancelHeaderCameraFrameWait() {
        awaitingHeaderCameraFrame = false;
        AndroidUtilities.cancelRunOnUIThread(headerCameraFrameTimeout);
    }

    private void revealHeaderCameraControls(CameraViewInternal source) {
        if (!awaitingHeaderCameraFrame || !cameraOpened || source != cameraView
                || !source.isInited() || parentAlert.isDismissed()) return;
        cancelHeaderCameraFrameWait();
        // CameraView has received an actual texture update, not merely a session callback.
        // Cancel its independent texture fade and reveal the preview and controls together.
        source.showTexture(true, false);
        cameraPanel.setAlpha(1f);
        cameraPanel.setVisibility(View.VISIBLE);
        counterTextView.setAlpha(1f);
        cameraPhotoRecyclerView.setAlpha(1f);
        if (!pickerCameraPhotos.isEmpty()) {
            counterTextView.setVisibility(View.VISIBLE);
            cameraPhotoRecyclerView.setVisibility(View.VISIBLE);
        }
        for (int i = 0; i < 2; i++) {
            if (flashModeButton[i].getVisibility() == View.VISIBLE) flashModeButton[i].setAlpha(1f);
        }
    }

    boolean hasHeaderCamera() {
        return needCamera && parentAlert.usesSharedAttachmentSheet();
    }

    void openCameraFromHeader() {
        if (!hasHeaderCamera() || !mediaEnabled || parentAlert.destroyed || parentAlert.isDismissed()
                || parentAlert.getCurrentAttachLayout() != this || cameraOpened || openCameraWhenReady) return;
        if ((SharedConfig.inappCamera || parentAlert.articlePicker) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            BaseFragment fragment = parentAlert.baseFragment;
            if (fragment == null || fragment.getParentActivity() == null) return;
            if (ContextCompat.checkSelfPermission(fragment.getParentActivity(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                try {
                    headerCameraPermissionRequested = true;
                    fragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.CAMERA},
                            parentAlert.articlePicker ? ChatAttachAlert.REQUEST_ARTICLE_CAMERA_PERMISSION : 18);
                } catch (Exception ignore) {
                    headerCameraPermissionRequested = false;
                }
                return;
            }
        }
        headerCameraPermissionRequested = false;
        openCameraByClick();
    }

    void onHeaderCameraPermissionResult(boolean granted) {
        if (!headerCameraPermissionRequested) return;
        headerCameraPermissionRequested = false;
        if (granted) AndroidUtilities.runOnUIThread(this::openCameraFromHeader);
    }
    private final Runnable expirePendingCameraOpen = () -> {
        openCameraWhenReady = false;
        updateCameraPreviewVisibility();
    };

    private boolean offscreenCameraPolicy() {
        return parentAlert.usesUnifiedMediaSheet(this);
    }

    private boolean cameraPreviewCanRun() {
        return !parentAlert.destroyed && !parentAlert.isDismissed() && parentAlert.isShowing()
                && !parentAlert.isOriGramAttachmentMinimized()
                && parentAlert.getCurrentAttachLayout() == this && !parentAlert.paused && !isHidden
                && !cameraPreviewExternallyPaused && !cameraPreviewPausedForViewer
                && mediaEnabled && deviceHasGoodCamera && !noCameraPermissions
                && SharedConfig.inappCamera && CameraView.isCameraAllowed();
    }

    /** Test the real camera tile against the same top/bottom occlusion bounds as its live texture. */
    private boolean isCameraTileVisible() {
        if (gridView == null || adapter == null || !adapter.hasCamera || selectedAlbumEntry != galleryAlbumEntry
                || noGalleryPermissions || gridView.getVisibility() != VISIBLE || !gridView.isShown()) return false;
        final AttachSheetMetrics metrics = parentAlert.getSheetMetrics();
        if (metrics.containerHeight <= 0 || itemSize <= 0) return false;
        // The camera is drawn across two rows. If its first cell was recycled,
        // its second row may still be visible (same geometry as CameraViewItemDecoration).
        RecyclerView.ViewHolder holder = gridView.findViewHolderForAdapterPosition(0);
        float tileTop;
        if (holder != null && holder.itemView instanceof PhotoAttachCameraCell) {
            tileTop = holder.itemView.getY();
        } else if (adapter.hasCameraSpaceRow
                && (holder = gridView.findViewHolderForAdapterPosition(itemsPerRow)) != null) {
            tileTop = holder.itemView.getY() - itemSize - dp(GAP);
        } else {
            return false;
        }
        final float top = tileTop + gridView.getY() + getY();
        final float bottom = top + itemSize * 2 + gridSpacing.getGap();
        float visibleTop = Math.max(metrics.headerRowTop + metrics.headerRowHeight,
                metrics.topFadeAlpha > 0 ? metrics.topFadeBottom : metrics.sheetTop);
        float visibleBottom = metrics.bottomFadeAlpha > 0 ? metrics.bottomFadeTop : metrics.containerHeight;
        if (parentAlert.mentionContainer != null) {
            if (parentAlert.mentionContainer.isReversed()) {
                visibleTop = Math.max(visibleTop, parentAlert.mentionContainer.getY() + parentAlert.mentionContainer.clipTop());
            }
            visibleBottom -= Math.max(0, parentAlert.mentionContainer.clipBottom() - dp(6));
        }
        return Math.min(bottom, visibleBottom) > Math.max(top, visibleTop);
    }

    private final Runnable releaseOffscreenCamera = () -> {
        cameraReleaseScheduled = false;
        if (!offscreenCameraPolicy() || cameraOpened || cameraAnimationInProgress || takingPhoto || openCameraWhenReady) return;
        if (!cameraPreviewCanRun() || !isCameraTileVisible()) {
            if (cameraView != null) {
                isCameraFrontfaceBeforeEnteringEditMode = cameraView.isFrontface();
                final CameraViewInternal oldView = cameraView;
                hideCamera(true);
                oldView.setVisibility(INVISIBLE);
            }
        }
    };

    private final Runnable restoreVisibleCamera = () -> {
        cameraRestoreScheduled = false;
        if (offscreenCameraPolicy() && cameraPreviewCanRun() && cameraView == null
                && (isCameraTileVisible() || openCameraWhenReady)) showCamera();
    };

    void updateCameraPreviewVisibility() {
        if (!offscreenCameraPolicy() || cameraOpened || cameraAnimationInProgress || takingPhoto) {
            cancelCameraVisibilityWork();
            return;
        }
        final boolean visible = cameraPreviewCanRun() && (isCameraTileVisible() || openCameraWhenReady);
        if (visible) {
            if (cameraReleaseScheduled) {
                AndroidUtilities.cancelRunOnUIThread(releaseOffscreenCamera);
                cameraReleaseScheduled = false;
            }
            if (cameraView == null && !cameraRestoreScheduled) {
                cameraRestoreScheduled = true;
                AndroidUtilities.runOnUIThread(restoreVisibleCamera);
            }
        } else {
            if (cameraRestoreScheduled) {
                AndroidUtilities.cancelRunOnUIThread(restoreVisibleCamera);
                cameraRestoreScheduled = false;
            }
            if (cameraView != null && !cameraReleaseScheduled && !openCameraWhenReady) {
                cameraReleaseScheduled = true;
                AndroidUtilities.runOnUIThread(releaseOffscreenCamera, OFFSCREEN_CAMERA_RELEASE_DELAY);
            }
        }
    }

    private void cancelCameraVisibilityWork() {
        if (cameraReleaseScheduled) AndroidUtilities.cancelRunOnUIThread(releaseOffscreenCamera);
        if (cameraRestoreScheduled) AndroidUtilities.cancelRunOnUIThread(restoreVisibleCamera);
        cameraReleaseScheduled = cameraRestoreScheduled = false;
    }

    private void openPendingCamera() {
        if (!openCameraWhenReady) return;
        if (hasHeaderCamera()) {
            if (parentAlert.destroyed || parentAlert.isDismissed() || parentAlert.getCurrentAttachLayout() != this) {
                openCameraWhenReady = false;
                return;
            }
            if (!cameraPreviewCanRun()) return; // CameraController may still be discovering cameras.
            if (cameraView == null) {
                showCamera();
                return;
            }
            openCameraWhenReady = false;
            AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
            // A TextureView needs to be attached and sized before receiving frames.
            // Prepare it fullscreen, but do not expose the controls before its first frame.
            openCamera(false);
            if (cameraView != null) {
                cameraView.setAlpha(1f);
                cameraView.setEnabled(true);
            }
            return;
        }
        if (!cameraPreviewCanRun()) {
            openCameraWhenReady = false;
            return;
        }
        if (cameraView != null && cameraView.isInited() && cameraInitAnimation == null) {
            openCameraWhenReady = false;
            AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
            openCamera(true);
        }
    }

    private boolean mediaEnabled;
    private boolean videoEnabled;
    private boolean photoEnabled;
    private boolean includeVideosInGallery;
    private boolean documentsEnabled;

    private float pinchStartDistance;
    private float cameraZoom;
    private boolean zooming;
    private boolean zoomWas;
    private android.graphics.Rect hitRect = new Rect();

    private float lastY;
    private boolean pressed;
    private boolean maybeStartDraging;
    private boolean dragging;
    private float oriGramCameraRawY;
    private final OriGramGestureFollow oriGramCameraFollow = new OriGramGestureFollow(0f, .5f, this::drawOriGramCameraY);

    private void drawOriGramCameraY(float value) {
        if (dragging && cameraView != null) cameraView.setTranslationY(value);
    }

    private boolean cameraPhotoRecyclerViewIgnoreLayout;

    private int itemSize = dp(80);
    private int itemsPerRow = 3;
    /** The grid's columns: the cells' size and the gaps' insets (see GridSpacingDecoration). */
    private final GridSpacing gridSpacing = new GridSpacing();
    private GridMosaicLayout mosaicGeometry;
    private Object mosaicAlbum;
    private int mosaicCount = -1, mosaicColumns, mosaicSize, mosaicGap, mosaicCameraCount, mosaicHeader, mosaicPrefix;
    private boolean mosaicCameraSpace, mosaicActive;

    private static final int MIN_COLUMNS = org.telegram.messenger.OriGramMediaPickerSettings.MIN_COLUMNS,
            MAX_COLUMNS = org.telegram.messenger.OriGramMediaPickerSettings.MAX_COLUMNS;
    private int zoomBaseColumns;
    /** The columns the user zoomed to, as a change from the screen's own count (see restingColumns); absent for none. */
    private static final String COLUMNS_CHANGE_KEY = "attachGridColumnsChange";
    /** Pinch-to-zoom of the grid: while it is active the grid's children are drawn where its model puts them. */
    private GridZoomController gridZoom;
    private GridZoomRenderer gridZoomRenderer;
    private final GridSpacing zoomSpacing = new GridSpacing();
    private int lastAvailableWidth, lastAvailableHeight;

    private boolean deviceHasGoodCamera;
    private boolean noCameraPermissions;
    private boolean noGalleryPermissions;
    private boolean requestingPermissions;

    private boolean ignoreLayout;
    private int lastNotifyWidth;

    private GalleryAlbum selectedAlbumEntry;
    private GalleryAlbum galleryAlbumEntry;
    private ArrayList<GalleryAlbum> dropDownAlbums;
    /** The gallery the grid shows; a newer one waits in {@link #pendingGallery} while the viewer is open. */
    private GallerySnapshot gallery;
    private final HashMap<String, ImageReceiver> galleryPrefetch = new HashMap<>();
    private boolean galleryPrefetchScheduled;
    private final Runnable galleryPrefetchRunnable = () -> {
        galleryPrefetchScheduled = false;
        prefetchGalleryNeighbors();
    };
    private int galleryPrefetchDirection = 1;
    private GallerySnapshot pendingGallery;
    private final Runnable pendingGalleryRunnable = this::applyPendingGallery;
    private final GalleryListener galleryListener = new GalleryListener(this);
    /** Entries of gallery rows of the current picking session: static, as {@link #pickerSelectedPhotos} that holds them is. */
    private static GalleryPhotoPool photoPool = new GalleryPhotoPool();
    private final GalleryPhotoPool articlePhotoPool = parentAlert.articlePicker ? new GalleryPhotoPool() : null;

    private GalleryPhotoPool pickerPhotoPool() {
        return articlePhotoPool != null ? articlePhotoPool : photoPool;
    }

    private boolean loading = true;

    public final static int group = 0;
    public final static int compress = 1;
    public final static int quality = 2;
    public final static int spoiler = 3;
    public final static int open_in = 4;
    public final static int preview_gap = 5;
    public final static int media_gap = 6;
    public final static int preview = 7;
    public final static int caption = 8;
    public final static int stars = 9;

    private ActionBarMenuSubItem spoilerItem;
    private ActionBarMenuSubItem compressItem;
    private ActionBarMenuSubItem qualityItem;
    private ActionBarMenuSubItem starsItem;
    protected ActionBarMenuSubItem previewItem;
    public MessagePreviewView.ToggleButton captionItem;

    boolean forceDarkTheme;
    private AnimationNotificationsLocker notificationsLocker = new AnimationNotificationsLocker();
    private boolean showAvatarConstructor;

    public void updateAvatarPicker() {
        showAvatarConstructor = parentAlert.avatarPicker != 0 && !parentAlert.isPhotoPicker;
    }

    private class BasePhotoProvider extends PhotoViewer.EmptyPhotoViewerProvider {
        @Override
        public boolean isPhotoChecked(int index) {
            MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(index);
            return photoEntry != null && pickerSelectedPhotos.containsKey(photoEntry.imageId);
        }

        @Override
        public int setPhotoChecked(int index, VideoEditedInfo videoEditedInfo) {
            if (parentAlert.maxSelectedPhotos >= 0 && pickerSelectedPhotos.size() >= parentAlert.maxSelectedPhotos && !isPhotoChecked(index)) {
                return -1;
            }
            MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(index);
            if (photoEntry == null) {
                return -1;
            }
            if (checkSendMediaEnabled(photoEntry)) {
                return -1;
            }
            if (pickerSelectedPhotos.size() + 1 > maxCount()) {
                return -1;
            }
            boolean add = true;
            int num;
            if ((num = addToSelectedPhotos(photoEntry, -1)) == -1) {
                num = pickerSelectedPhotosOrder.indexOf(photoEntry.imageId);
            } else {
                add = false;
                photoEntry.editedInfo = null;
            }
            photoEntry.editedInfo = videoEditedInfo;

            int count = gridView.getChildCount();
            for (int a = 0; a < count; a++) {
                View view = gridView.getChildAt(a);
                if (view instanceof PhotoAttachPhotoCell) {
                    if (!(view.getTag() instanceof Integer)) continue;
                    int tag = (Integer) view.getTag();
                    if (tag == index) {
                        if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                            ((PhotoAttachPhotoCell) view).setChecked(num, add, false);
                        } else {
                            ((PhotoAttachPhotoCell) view).setChecked(-1, add, false);
                        }
                        break;
                    }
                }
            }
            count = cameraPhotoRecyclerView.getChildCount();
            for (int a = 0; a < count; a++) {
                View view = cameraPhotoRecyclerView.getChildAt(a);
                if (view instanceof PhotoAttachPhotoCell) {
                    if (!(view.getTag() instanceof Integer)) continue;
                    int tag = (Integer) view.getTag();
                    if (tag == index) {
                        if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                            ((PhotoAttachPhotoCell) view).setChecked(num, add, false);
                        } else {
                            ((PhotoAttachPhotoCell) view).setChecked(-1, add, false);
                        }
                        break;
                    }
                }
            }
            parentAlert.updateCountButton(add ? 1 : 2);
            return num;
        }

        @Override
        public int getSelectedCount() {
            return pickerSelectedPhotos.size();
        }

        @Override
        public ArrayList<Object> getSelectedPhotosOrder() {
            return pickerSelectedPhotosOrder;
        }

        @Override
        public HashMap<Object, Object> getSelectedPhotos() {
            return pickerSelectedPhotos;
        }

        @Override
        public int getPhotoIndex(int index) {
            MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(index);
            if (photoEntry == null) {
                return -1;
            }
            return pickerSelectedPhotosOrder.indexOf(photoEntry.imageId);
        }

        @Override
        public boolean allowLivePhotos() {
            return parentAlert != null && parentAlert.allowLivePhotos;
        }

        @Override
        public void updatedLivePhotos() {
            ChatAttachAlertPhotoLayout.this.updateCells();
        }
    }

    private void setCurrentSpoilerVisible(int i, boolean visible) {
        PhotoViewer photoViewer = PhotoViewer.getInstance();
        int index = i == -1 ? photoViewer.getCurrentIndex() : i;
        List<Object> photos = photoViewer.getImagesArrLocals();
        boolean hasSpoiler = photos != null && !photos.isEmpty() && index < photos.size() && photos.get(index) instanceof MediaController.PhotoEntry && ((MediaController.PhotoEntry) photos.get(index)).hasSpoiler;

        if (hasSpoiler) {
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) photos.get(index);

            gridView.forAllChild(view -> {
                if (view instanceof PhotoAttachPhotoCell) {
                    PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                    if (cell.getPhotoEntry() == entry) {
                        cell.setHasSpoiler(visible, 250f);
                        cell.setStarsPrice(getStarsPrice(), pickerSelectedPhotos.size() > 1);
                    }
                }
            });
        }
    }

    /** The viewer closed: the sheet it scaled is at its size, the cell it hid shows its image again. */
    private void restoreAfterViewer() {
        final View container = parentAlert.getContainer();
        if (container != null) {
            container.setScaleX(1f);
            container.setScaleY(1f);
        }
        for (int a = 0, count = gridView.getChildCount(); a < count; a++) {
            final View view = gridView.getChildAt(a);
            if (view instanceof PhotoAttachPhotoCell) {
                final PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                cell.getImageView().getImageReceiver().setVisible(true, true);
                cell.showCheck(true);
            }
        }
    }

    public PhotoViewer.PhotoViewerProvider photoViewerProvider = new BasePhotoProvider() {
        @Override
        public void onOpen() {
            pauseCameraPreview();
            setCurrentSpoilerVisible(-1, true);
        }

        @Override
        public void onPreClose() {
            setCurrentSpoilerVisible(-1, false);
        }

        @Override
        public void onClose() {
            restoreAfterViewer();
            resumeCameraPreview();
            AndroidUtilities.runOnUIThread(()-> setCurrentSpoilerVisible(-1, true), 150);
            onSelectedItemsCountChanged(getSelectedCount());
        }

        @Override
        public void onEditModeChanged(boolean isEditMode) {
            onPhotoEditModeChanged(isEditMode);
        }

        @Override
        public PhotoViewer.PlaceProviderObject getPlaceForPhoto(MessageObject messageObject, TLRPC.FileLocation fileLocation, int index, boolean needPreview, boolean closing) {
            if (closing && parentAlert.avatarWithBulletin != null) {
                final PhotoViewer.PlaceProviderObject object = parentAlert.avatarWithBulletin.run();
                if (object != null) {
                    return object;
                }
            }
            final PhotoAttachPhotoCell cell = getCellForIndex(index);
            if (cell != null) {
                final int[] coords = new int[2];
                cell.getImageView().getLocationInWindow(coords);
                final PhotoViewer.PlaceProviderObject object = new PhotoViewer.PlaceProviderObject();
                object.viewX = coords[0];
                object.viewY = coords[1];
                object.parentView = gridView;
                object.imageReceiver = cell.getImageView().getImageReceiver();
                object.thumb = object.imageReceiver.getBitmapSafe();
                object.scale = cell.getScale();
                object.clipBottomAddition = (int) parentAlert.getClipLayoutBottom();
                cell.showCheck(false);
                return object;
            }

            return null;
        }

        @Override
        public void updatePhotoAtIndex(int index) {
            PhotoAttachPhotoCell cell = getCellForIndex(index);
            if (cell != null) {
                cell.getImageView().setOrientation(0, true);
                MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(index);
                if (photoEntry == null) {
                    return;
                }
                if (photoEntry.coverPath != null) {
                    cell.getImageView().setImage(photoEntry.coverPath, null, cell.getPlaceholder());
                } else if (photoEntry.thumbPath != null) {
                    cell.getImageView().setImage(photoEntry.thumbPath, null, cell.getPlaceholder());
                } else if (photoEntry.path != null) {
                    cell.getImageView().setOrientation(photoEntry.orientation, photoEntry.invert, true);
                    if (photoEntry.isVideo) {
                        cell.getImageView().setImage("vthumb://" + photoEntry.imageId + ":" + photoEntry.path, null, cell.getPlaceholder());
                    } else {
                        cell.getImageView().setImage("thumb://" + photoEntry.imageId + ":" + photoEntry.path, null, cell.getPlaceholder());
                    }
                } else {
                    cell.getImageView().setImageDrawable(cell.getPlaceholder());
                }
            }
        }

        @Override
        public ImageReceiver.BitmapHolder getThumbForPhoto(MessageObject messageObject, TLRPC.FileLocation fileLocation, int index) {
            PhotoAttachPhotoCell cell = getCellForIndex(index);
            if (cell != null) {
                return cell.getImageView().getImageReceiver().getBitmapSafe();
            }
            return null;
        }

        @Override
        public void willSwitchFromPhoto(MessageObject messageObject, TLRPC.FileLocation fileLocation, int index) {
            PhotoAttachPhotoCell cell = getCellForIndex(index);
            if (cell != null) {
                cell.showCheck(true);
            }
        }

        @Override
        public void willHidePhotoViewer() {
            int count = gridView.getChildCount();
            for (int a = 0; a < count; a++) {
                View view = gridView.getChildAt(a);
                if (view instanceof PhotoAttachPhotoCell) {
                    PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                    cell.showCheck(true);
                }
            }
        }

        @Override
        public void onApplyCaption(CharSequence caption) {
            if (pickerSelectedPhotos.size() > 0 && pickerSelectedPhotosOrder.size() > 0) {
                Object o = pickerSelectedPhotos.get(pickerSelectedPhotosOrder.get(0));
                CharSequence firstPhotoCaption = null;
                ArrayList<TLRPC.MessageEntity> entities = null;
                if (o instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry1 = (MediaController.PhotoEntry) o;
                    firstPhotoCaption = photoEntry1.caption;
                    entities = photoEntry1.entities;
                }
                if (o instanceof MediaController.SearchImage) {
                    MediaController.SearchImage photoEntry1 = (MediaController.SearchImage) o;
                    firstPhotoCaption = photoEntry1.caption;
                    entities = photoEntry1.entities;
                }
                if (firstPhotoCaption != null) {
                    if (entities != null) {
                        if (!(firstPhotoCaption instanceof Spannable)) {
                            firstPhotoCaption = new SpannableStringBuilder(firstPhotoCaption);
                        }
                        MessageObject.addEntitiesToText(firstPhotoCaption, entities, false, false, false, false);
                    }
                }
                parentAlert.getCommentView().setText(AnimatedEmojiSpan.cloneSpans(firstPhotoCaption, AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW));
            }
        }

        @Override
        public boolean cancelButtonPressed() {
            return false;
        }

        @Override
        public void sendButtonPressed(int index, VideoEditedInfo videoEditedInfo, boolean notify, int scheduleDate, int scheduleRepeatPeriod, boolean forceDocument) {
            parentAlert.sent = true;
            MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(index);
            if (photoEntry != null) {
                photoEntry.editedInfo = videoEditedInfo;
            }
            if (pickerSelectedPhotos.isEmpty() && photoEntry != null) {
                addToSelectedPhotos(photoEntry, -1);
            }
            if (parentAlert.checkCaption(parentAlert.getCommentView().getText())) {
                return;
            }
            parentAlert.applyCaption();
            if (PhotoViewer.getInstance().hasCaptionForAllMedia) {
                HashMap<Object, Object> pickerSelectedPhotos = getSelectedPhotos();
                ArrayList<Object> pickerSelectedPhotosOrder = getSelectedPhotosOrder();
                if (!pickerSelectedPhotos.isEmpty()) {
                    for (int a = 0; a < pickerSelectedPhotosOrder.size(); a++) {
                        Object o = pickerSelectedPhotos.get(pickerSelectedPhotosOrder.get(a));
                        if (o instanceof MediaController.PhotoEntry) {
                            MediaController.PhotoEntry photoEntry1 = (MediaController.PhotoEntry) o;
                            if (a == 0) {
                                CharSequence[] caption = new CharSequence[]{PhotoViewer.getInstance().captionForAllMedia};
                                photoEntry1.entities = MediaDataController.getInstance(UserConfig.selectedAccount).getEntities(caption, false);
                                photoEntry1.caption = caption[0];
                                if (parentAlert.checkCaption(photoEntry1.caption)) {
                                    return;
                                }
                            } else {
                                photoEntry1.caption = null;
                            }
                        }
                    }
                }
            }
            if (parentAlert != null) {
                parentAlert.setButtonPressed(false);
            }
            if (PhotoViewer.getInstance() != null) {
                PhotoViewer.getInstance().closePhotoAfterSelect = false;
                PhotoViewer.getInstance().doneButtonPressed = false;
            }
            AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), getSelectedPhotos().size() + parentAlert.getAdditionalMessagesCount(), payStars -> {
                if (parentAlert != null) {
                    parentAlert.setButtonPressed(true);
                }
                parentAlert.delegate.didPressedButton(7, true, notify, scheduleDate, 0, 0, parentAlert.isCaptionAbove(), forceDocument, payStars);
                pickerSelectedPhotos.clear();
                pickerCameraPhotos.clear();
                pickerSelectedPhotosOrder.clear();
                pickerSelectedPhotos.clear();
                if (PhotoViewer.getInstance() != null) {
                    PhotoViewer.getInstance().closePhoto(PhotoViewer.getInstance().closePhotoAfterSelectWithAnimation, false);
                    PhotoViewer.getInstance().doneButtonPressed = true;
                }
            });
        }

        @Override
        public boolean allowCaption() {
            return !parentAlert.isPhotoPicker && !parentAlert.articlePicker && !parentAlert.isPollAttach;
        }

        @Override
        public long getDialogId() {
            if (parentAlert.articlePicker) return 0;
            if (parentAlert.baseFragment instanceof ChatActivity)
                return ((ChatActivity) parentAlert.baseFragment).getDialogId();
            return super.getDialogId();
        }

        @Override
        public boolean canMoveCaptionAbove() {
            return parentAlert != null && !parentAlert.articlePicker && parentAlert.baseFragment instanceof ChatActivity;
        }
        @Override
        public boolean isCaptionAbove() {
            return parentAlert != null && parentAlert.captionAbove;
        }
        @Override
        public void moveCaptionAbove(boolean above) {
            if (parentAlert == null || parentAlert.captionAbove == above) return;
            parentAlert.setCaptionAbove(above);
            captionItem.setState(!parentAlert.captionAbove, true);
        }

        @Override
        public boolean isEditingMessage() {
            return parentAlert != null && parentAlert.editingMessageObject != null;
        }

        @Override
        public boolean isEditingMessageResend() {
            return parentAlert != null && parentAlert.editingMessageObject != null && parentAlert.editingMessageObject.needResendWhenEdit();
        }
    };

    protected void updateCheckedPhotoIndices() {
        if (!parentAlert.articlePicker && !(parentAlert.baseFragment instanceof ChatActivity)) {
            return;
        }
        int count = gridView.getChildCount();
        for (int a = 0; a < count; a++) {
            View view = gridView.getChildAt(a);
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                MediaController.PhotoEntry photoEntry = cell.getTag() instanceof Integer
                        ? getPhotoEntryAtPosition((Integer) cell.getTag()) : null;
                if (photoEntry != null) {
                    cell.setNum(pickerSelectedPhotosOrder.indexOf(photoEntry.imageId));
                }
            }
        }
        count = cameraPhotoRecyclerView.getChildCount();
        for (int a = 0; a < count; a++) {
            View view = cameraPhotoRecyclerView.getChildAt(a);
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                MediaController.PhotoEntry photoEntry = cell.getTag() instanceof Integer
                        ? getPhotoEntryAtPosition((Integer) cell.getTag()) : null;
                if (photoEntry != null) {
                    cell.setNum(pickerSelectedPhotosOrder.indexOf(photoEntry.imageId));
                }
            }
        }
    }

    protected void updateCheckedPhotos() {
        if (!parentAlert.articlePicker && !(parentAlert.baseFragment instanceof ChatActivity)) {
            return;
        }
        int count = gridView.getChildCount();
        for (int a = 0; a < count; a++) {
            View view = gridView.getChildAt(a);
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                int position = gridView.getChildAdapterPosition(view);
                MediaController.PhotoEntry photoEntry = adapter.getPhoto(position);
                cell.setHasSpoiler(photoEntry != null && photoEntry.hasSpoiler);
                cell.setHighQuality(photoEntry != null && photoEntry.isHighQuality());
                if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                    cell.setChecked(photoEntry != null ? pickerSelectedPhotosOrder.indexOf(photoEntry.imageId) : -1, photoEntry != null && pickerSelectedPhotos.containsKey(photoEntry.imageId), true);
                } else {
                    cell.setChecked(-1, photoEntry != null && pickerSelectedPhotos.containsKey(photoEntry.imageId), true);
                }
            }
        }
        count = cameraPhotoRecyclerView.getChildCount();
        for (int a = 0; a < count; a++) {
            View view = cameraPhotoRecyclerView.getChildAt(a);
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                int position = cameraPhotoRecyclerView.getChildAdapterPosition(view);
                MediaController.PhotoEntry photoEntry = cameraAttachAdapter.getPhoto(position);
                cell.setHasSpoiler(photoEntry != null && photoEntry.hasSpoiler);
                cell.setHighQuality(photoEntry != null && photoEntry.isHighQuality());
                if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                    cell.setChecked(photoEntry != null ? pickerSelectedPhotosOrder.indexOf(photoEntry.imageId) : -1, photoEntry != null && pickerSelectedPhotos.containsKey(photoEntry.imageId), true);
                } else {
                    cell.setChecked(-1, photoEntry != null && pickerSelectedPhotos.containsKey(photoEntry.imageId), true);
                }
            }
        }
    }

    // Prefetch only nearby media bitmaps, not additional RecyclerView children: attaching
    // extra cells would change the sheet's first-child geometry and its drag anchors.
    private void scheduleGalleryPrefetch(int dy) {
        if (dy != 0) {
            galleryPrefetchDirection = dy > 0 ? 1 : -1;
            org.telegram.utils.gallery.GalleryThumbnailCache.noteGalleryScroll();
        }
        // Throttle rather than debounce: a scrolling grid produces a new
        // delta every frame, and must not postpone prefetch until it stops.
        if (galleryPrefetchScheduled) return;
        galleryPrefetchScheduled = true;
        AndroidUtilities.runOnUIThread(galleryPrefetchRunnable, 32);
    }

    private void clearGalleryPrefetch() {
        AndroidUtilities.cancelRunOnUIThread(galleryPrefetchRunnable);
        galleryPrefetchScheduled = false;
        for (ImageReceiver receiver : galleryPrefetch.values()) receiver.clearImage();
        galleryPrefetch.clear();
    }

    private void prefetchGalleryNeighbors() {
        if (isHidden || parentAlert.destroyed || !parentAlert.isShowing() || parentAlert.getCurrentAttachLayout() != this
                || noGalleryPermissions || gridView == null || layoutManager == null || selectedAlbumEntry == null
                || org.telegram.utils.gallery.GalleryThumbnailCache.limitMb() < 0
                || adapter.isInFastScroll()) {
            clearGalleryPrefetch();
            return;
        }
        int first = layoutManager.findFirstVisibleItemPosition();
        int last = layoutManager.findLastVisibleItemPosition();
        if (first < 0 || last < first) return;
        int screen = Math.max(itemsPerRow * 2, Math.min(18, last - first + 1));
        int ahead = Math.min(24, Math.max(itemsPerRow * 3, screen * 2));
        int behind = Math.min(9, Math.max(itemsPerRow, screen / 2));
        int before = galleryPrefetchDirection < 0 ? ahead : behind;
        int after = galleryPrefetchDirection > 0 ? ahead : behind;
        HashMap<String, ImageReceiver> next = new HashMap<>();
        // Queue the scrolling direction first, then the opposite direction.
        // Keep already requested visible previews until they leave the
        // window; don't cancel a decode just as its real cell appears.
        for (int pass = 0; pass < 3; pass++) {
            boolean visible = pass == 2;
            boolean forward = pass == 0 ? galleryPrefetchDirection > 0 : galleryPrefetchDirection < 0;
            int amount = visible ? last - first + 1 : forward ? after : before;
            for (int offset = 1; offset <= amount; offset++) {
                int position = visible ? first + offset - 1 : forward ? last + offset : first - offset;
                if (position < 0 || position >= adapter.getItemCount()) continue;
                position = adapter.photoIndexOf(position);
                if (position < 0) continue;
                position -= pickerCameraPhotos.size();
                if (position < 0 || position >= selectedAlbumEntry.items.length) continue;
                GalleryItem item = selectedAlbumEntry.items[position];
                if (item.path == null) continue;
                String path = (item.video ? "vthumb://" : "thumb://") + item.id + ":" + item.path;
                ImageReceiver receiver = galleryPrefetch.remove(path);
                if (receiver == null) {
                    if (visible) continue; // Real cells own newly visible requests.
                    receiver = new ImageReceiver();
                    receiver.setFileLoadingPriority(FileLoader.PRIORITY_LOW);
                    receiver.setImage(path, null, null, null, 0);
                }
                next.put(path, receiver);
            }
        }
        for (ImageReceiver receiver : galleryPrefetch.values()) receiver.clearImage();
        galleryPrefetch.clear();
        galleryPrefetch.putAll(next);
    }

    private MediaController.PhotoEntry getPhotoEntryAtPosition(int position) {
        if (position < 0) {
            return null;
        }
        int cameraCount = pickerCameraPhotos.size();
        if (position < cameraCount) {
            return (MediaController.PhotoEntry) pickerCameraPhotos.get(position);
        }
        position -= cameraCount;
        if (selectedAlbumEntry != null && position < selectedAlbumEntry.items.length) {
            return pickerPhotoPool().get(selectedAlbumEntry.items[position]);
        }
        return null;
    }

    private RecyclerListView.OnItemClickListenerExtended gridItemClickListener;
    private MediaController.PhotoEntry pendingClickEntry;

    /** Photos the viewer swipes through: entries of album rows are created only when it reaches them. */
    protected List<Object> getAllPhotosArray() {
        if (selectedAlbumEntry != null) {
            return new GalleryPhotoList(pickerCameraPhotos, selectedAlbumEntry.items, pickerPhotoPool());
        } else if (!pickerCameraPhotos.isEmpty()) {
            return pickerCameraPhotos;
        }
        return new ArrayList<>(0);
    }

    public ChatAttachAlertPhotoLayout(ChatAttachAlert alert, Context context, boolean forceDarkTheme, boolean needCamera, Theme.ResourcesProvider resourcesProvider) {
        super(alert, context, resourcesProvider);
        this.forceDarkTheme = forceDarkTheme;
        this.needCamera = needCamera;
        GalleryStore.getInstance().addListener(galleryListener);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.cameraInitied);
        if (parentAlert.articlePicker) {
            NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.onRequestPermissionResultReceived);
        }
        FrameLayout container = alert.getContainer();
        showAvatarConstructor = parentAlert.avatarPicker != 0;

        ActionBarMenu menu = parentAlert.actionBar.createMenu();
        dropDownContainer = new ActionBarMenuItem(context, menu, 0, 0, resourcesProvider) {
            @Override
            public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                info.setText(dropDown.getText());
            }
        };
        // the albums' list and the shown album's name: never shown itself, the header's title opens the list as its menu
        dropDownContainer.setSubMenuOpenSide(1);

        dropDown = new TextView(context);
        dropDown.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        dropDown.setGravity(Gravity.LEFT);
        dropDown.setSingleLine(true);
        dropDown.setLines(1);
        dropDown.setMaxLines(1);
        dropDown.setEllipsize(TextUtils.TruncateAt.END);
        ThemeBind.textColor(dropDown, Theme.key_dialogTextBlack, resourcesProvider);
        dropDown.setText(LocaleController.getString(R.string.ChatGallery));
        dropDown.setTypeface(AndroidUtilities.bold());
        dropDownDrawable = context.getResources().getDrawable(R.drawable.ic_arrow_drop_down).mutate();
        ThemeBind.drawableColorFilter(this, dropDownDrawable, Theme.key_dialogTextBlack, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        // dropDown.setCompoundDrawablePadding(dp(2));
        dropDown.setPadding(0, 0, dp(10), 0);
        dropDownContainer.addView(dropDown, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 16, 0, 0, 0));
        updateHeaderTitle(false);

        checkCamera(false);

        captionItem = new MessagePreviewView.ToggleButton(
            context,
            R.raw.position_below, getString(R.string.CaptionAbove),
            R.raw.position_above, getString(R.string.CaptionBelow),
            resourcesProvider
        );
        captionItem.setState(!parentAlert.captionAbove, false);

        previewItem = parentAlert.selectedMenuItem.addSubItem(preview, R.drawable.msg_view_file, LocaleController.getString(R.string.AttachMediaPreviewButton));

        parentAlert.selectedMenuItem.addColoredGap(preview_gap);
        parentAlert.selectedMenuItem.addSubItem(open_in, R.drawable.msg_openin, LocaleController.getString(R.string.OpenInExternalApp));
        compressItem = parentAlert.selectedMenuItem.addSubItem(compress, R.drawable.msg_filehq, LocaleController.getString(R.string.SendWithoutCompression));
        parentAlert.selectedMenuItem.addSubItem(group, R.drawable.msg_ungroup, LocaleController.getString(R.string.SendWithoutGrouping));
        parentAlert.selectedMenuItem.addColoredGap(media_gap);
        spoilerItem = parentAlert.selectedMenuItem.addSubItem(spoiler, R.drawable.msg_spoiler, LocaleController.getString(R.string.EnablePhotoSpoiler));
        qualityItem = parentAlert.selectedMenuItem.addSubItem(quality, R.drawable.menu_quality_hd, getString(R.string.SendInHighQuality));
        parentAlert.selectedMenuItem.addSubItem(caption, captionItem);
        starsItem = parentAlert.selectedMenuItem.addSubItem(stars, R.drawable.menu_feature_paid, getString(R.string.PaidMediaButton));
        parentAlert.selectedMenuItem.setFitSubItems(true);

        gridView = new RecyclerListView(context, resourcesProvider) {
            private boolean stabilizeAutomaticScroll;
            private float scrollGestureOriginY;

            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                final int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    // User scrolling takes ownership from the opening anchor.
                    // Invalidate any deferred opening retry from this session.
                    if (resetGalleryOpeningOffset && galleryOpeningMeasured) {
                        resetGalleryOpeningOffset = false;
                        galleryOpeningGeneration++;
                        parentAlert.updateLayout(ChatAttachAlertPhotoLayout.this, false, 0);
                    }
                    parentAlert.beginOriGramGalleryScrollGesture(ChatAttachAlertPhotoLayout.this);
                    // Freeze the coordinate space for this entire gesture,
                    // including a keyboard pin or a manual-to-auto handoff.
                    stabilizeAutomaticScroll = parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this);
                    scrollGestureOriginY = event.getRawY() - event.getY();
                }
                try {
                    // Keep the gallery's resize gesture on the actual grid
                    // for its whole lifetime; the header has its own owner.
                    if (parentAlert.onOriGramGalleryGesture(ChatAttachAlertPhotoLayout.this, event,
                            cancel -> super.dispatchTouchEvent(cancel))) return true;
                    // Child hit testing still receives the true view-local event.
                    return super.dispatchTouchEvent(event);
                } finally {
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        stabilizeAutomaticScroll = false;
                    }
                }
            }

            @Override
            public boolean fling(int velocityX, int velocityY) {
                parentAlert.beginGalleryListFling(ChatAttachAlertPhotoLayout.this, velocityY);
                final boolean started = super.fling(velocityX, velocityY);
                if (!started) parentAlert.updateGalleryListFling(ChatAttachAlertPhotoLayout.this, 0, true);
                return started;
            }

            private MotionEvent stableScrollEvent(MotionEvent event) {
                if (!stabilizeAutomaticScroll || event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    return event;
                }
                // During automatic expansion the gallery itself is translated.
                // RecyclerView otherwise counts that translation as finger motion,
                // sending the next scroll delta in the opposite direction.
                // Keep its drag/velocity coordinates in the initial screen frame.
                final float dy = event.getRawY() - event.getY() - scrollGestureOriginY;
                if (Math.abs(dy) < .01f) return event;
                final MotionEvent stable = MotionEvent.obtain(event);
                stable.offsetLocation(0f, dy);
                return stable;
            }

            private boolean startsAboveGrid(MotionEvent e) {
                if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return false;
                final AttachSheetMetrics metrics = parentAlert.getSheetMetrics();
                if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                    final float y = e.getY() + getY() + ChatAttachAlertPhotoLayout.this.getY();
                    return y < metrics.headerRowTop + metrics.headerRowHeight;
                }
                return e.getY() < metrics.itemTop[0] - dp(80);
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                if (startsAboveGrid(e)) return false;
                final MotionEvent stable = stableScrollEvent(e);
                try {
                    return super.onTouchEvent(stable);
                } finally {
                    if (stable != e) stable.recycle();
                }
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent e) {
                if (startsAboveGrid(e)) return false;
                final MotionEvent stable = stableScrollEvent(e);
                try {
                    return super.onInterceptTouchEvent(stable);
                } finally {
                    if (stable != e) stable.recycle();
                }
            }

            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                // A retained grid can lay out old holders before the new opening
                // padding and adapter snapshot are committed. Only release the
                // opening anchor after the new row zero reaches its expected top.
                if (resetGalleryOpeningOffset && galleryOpeningMeasured) {
                    final View first = layoutManager.findViewByPosition(0);
                    if (first != null && getChildAdapterPosition(first) == 0
                            && Math.abs(layoutManager.getDecoratedTop(first) - galleryOpeningPadding) <= dp(2)) {
                        resetGalleryOpeningOffset = false;
                    } else if (getChildCount() > 0 && galleryOpeningRetries < 2) {
                        galleryOpeningRetries++;
                        final int generation = galleryOpeningGeneration;
                        post(() -> {
                            if (generation != galleryOpeningGeneration || !resetGalleryOpeningOffset
                                    || parentAlert.isDismissed() || parentAlert.getCurrentAttachLayout() != ChatAttachAlertPhotoLayout.this) return;
                            layoutManager.scrollToPositionWithOffset(0, galleryOpeningPadding - getPaddingTop());
                            requestLayout();
                        });
                    } else if (adapter.getItemCount() == 0) {
                        // A genuinely empty adapter has no opening row.
                        resetGalleryOpeningOffset = false;
                    }
                }
                oriGramGalleryRestorePending = false;
                // Adapter updates need not emit a nonzero scroll delta. Read
                // the settled row position after layout, not a transient
                // holder position while the gallery snapshot is being rebound.
                if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        && parentAlert.getCurrentAttachLayout() == ChatAttachAlertPhotoLayout.this) {
                    parentAlert.updateLayout(ChatAttachAlertPhotoLayout.this, false, 0);
                }
                if (gridZoom != null) {
                    gridZoom.onListLayout();
                }
                // the cells laid out anew (or at another count) take their scale
                updateCellScales();
                PhotoViewer.getInstance().checkCurrentImageVisibility();
            }

            @Override
            public boolean drawChild(Canvas canvas, View child, long drawingTime) {
                // while zooming a child is drawn by the zoom (see GridZoomRenderer), not where it is laid out
                if (gridZoomRenderer != null && gridZoomRenderer.skipsChild(child)) {
                    return false;
                }
                return super.drawChild(canvas, child, drawingTime);
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                super.dispatchDraw(canvas);
                if (gridZoomRenderer != null) {
                    gridZoomRenderer.draw(canvas, getDrawingTime(), null);
                }
            }

            @Override
            protected void captureChildren(Canvas canvas, RectF position, long drawingTime) {
                if (!isZooming()) {
                    super.captureChildren(canvas, position, drawingTime);
                    return;
                }
                for (int a = 0, N = getItemDecorationCount(); a < N; a++) {
                    final ItemDecoration decoration = getItemDecorationAt(a);
                    if (decoration instanceof IBlur3Capture) {
                        ((IBlur3Capture) decoration).capture(canvas, position);
                    }
                }
                gridZoomRenderer.draw(canvas, drawingTime, position);
            }

            @Override
            public void captureCalculateHash(IBlur3Hash builder, RectF position) {
                if (isZooming()) {
                    // every frame of a zoom moves the cells: captured again each time
                    builder.unsupported();
                    return;
                }
                super.captureCalculateHash(builder, position);
            }
        };
        gridView.setFastScrollEnabled(RecyclerListView.FastScroll.DATE_TYPE);
        gridView.setFastScrollVisible(true);
        gridView.getFastScroll().setAlpha(0f);
        gridView.getFastScroll().usePadding = false;
        // its handle sticks out at the edge, cut by the screen in portrait: the sheet's edge cuts it the same way where
        // the sheet is narrower than the screen (landscape, tablets)
        gridView.getFastScroll().setOutlineProvider(ViewOutlineProvider.BOUNDS);
        gridView.getFastScroll().setClipToOutline(true);
        gridView.getFastScroll().topOffset = parentAlert.getHeaderRowHeight(); // + parentAlert.getSafeInsetTop();
        gridView.setAdapter(adapter = new PhotoAttachAdapter(context, needCamera));
        gridView.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View view) {
                // a cell back from the view cache is not bound again: its outline is of the place it had (or of no zoom)
                if (view instanceof PhotoAttachPhotoCell && view.getTag() instanceof Integer) {
                    adapter.bindCellOutline((PhotoAttachPhotoCell) view, (Integer) view.getTag());
                }
                // a cell let go at a zoom's end keeps that zoom's scale (the scales are set to the children only)
                updateCellScale(view);
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View view) {
            }
        });
        // a fast-scroll jump replaces every visible cell in one layout, a zoom back from the most columns lets go of
        // most of them: the pool has to hold a screenful at the most columns, otherwise the rest are created anew
        gridView.getRecycledViewPool().setMaxRecycledViews(0, 120);
        // first: under everything the grid draws
        gridView.addItemDecoration(new GridBackgroundDecoration());
        gridView.addItemDecoration(new GridSpacingDecoration(gridSpacing) {
            @Override
            protected boolean isCell(@NonNull View view, @NonNull RecyclerView parent) {
                // In a one-column grid both full-width rows and ordinary cells span one column.
                final int type = parent.getChildViewHolder(view).getItemViewType();
                return type != 2 && type != PhotoAttachAdapter.VIEW_TYPE_EMPTY
                        && type != PhotoAttachAdapter.VIEW_TYPE_CAMERA_PERMISSION_BUTTON;
            }
        });
        gridView.addItemDecoration(cameraViewItemDecoration = new CameraViewItemDecoration(gridView));
        adapter.createCache();
        gridView.setClipToPadding(false);
        gridView.setItemAnimator(null);
        gridView.setLayoutAnimation(null);
        gridView.setVerticalScrollBarEnabled(false);
        ThemeBind.listGlowColor(gridView, Theme.key_dialogScrollGlow, resourcesProvider);
        addView(gridView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL, 0, 0, 0, -48));
        gridView.setOnScrollListener(new RecyclerView.OnScrollListener() {

            boolean parentPinnedToTop;
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                if (gridView.getChildCount() <= 0 || isZooming()) {
                    // a zoom lays the grid out where it does not draw it: the sheet stays as it is until it ends
                    return;
                }
                scheduleGalleryPrefetch(dy);
                parentAlert.updateLayout(ChatAttachAlertPhotoLayout.this, true, dy);
                parentAlert.updateGalleryListFling(ChatAttachAlertPhotoLayout.this, dy, false);
                if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                    // Only a real scroll reveals the thumb; a resize can
                    // also reposition the list without a user scroll.
                    if (dy != 0 && (recyclerView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE
                            || adapter.isInFastScroll())) {
                        showGalleryScrollThumb();
                    }
                } else if (adapter.getTotalItemsCount() > SHOW_FAST_SCROLL_MIN_COUNT) {
                    if (parentPinnedToTop != parentAlert.pinnedToTop) {
                        parentPinnedToTop = parentAlert.pinnedToTop;
                        animateFastScrollAlpha(parentPinnedToTop ? 1f : 0f);
                    }
                } else {
                    if (fastScrollAlphaAnimator != null) {
                        fastScrollAlphaAnimator.cancel();
                    }
                    gridView.getFastScroll().setAlpha(0);
                }
                if (dy != 0) {
                    checkCameraViewPosition();
                }
            }

            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    parentAlert.updateGalleryListFling(ChatAttachAlertPhotoLayout.this, 0, true);
                    parentAlert.onOriGramGalleryScrollIdle(ChatAttachAlertPhotoLayout.this);
                    scheduleGalleryPrefetch(0);
                }
                if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        scheduleGalleryScrollThumbHide();
                    } else if (galleryScrollThumbProgress > 0f) {
                        showGalleryScrollThumb();
                    }
                }
                if (newState == RecyclerView.SCROLL_STATE_IDLE && !parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        && (gridZoom == null || !gridZoom.isHoldingList()) && !parentAlert.hasManualMediaHeight(ChatAttachAlertPhotoLayout.this)) {
                    snapSheetTop();
                }
            }
        });
        layoutManager = new GridLayoutManager(context, itemsPerRow) {
            @Override
            public void onLayoutChildren(RecyclerView.Recycler recycler, RecyclerView.State state) {
                if (resetGalleryOpeningOffset && galleryOpeningMeasured
                        && !oriGramGalleryRestorePending && !state.isPreLayout() && state.getItemCount() > 0) {
                    // A reused layout manager may consume the pending offset in an
                    // earlier measure pass. Reassert it with the actual padding
                    // immediately before laying out the new session's rows.
                    scrollToPositionWithOffset(0, galleryOpeningPadding - gridView.getPaddingTop());
                }
                super.onLayoutChildren(recycler, state);
                if (resetGalleryOpeningOffset && galleryOpeningMeasured
                        && !oriGramGalleryRestorePending && !state.isPreLayout()) {
                    final View first = findViewByPosition(0);
                    if (first != null) {
                        // Gap correction for a short grid can move the requested
                        // opening row. The compact sheet and the grid must agree.
                        final int delta = galleryOpeningPadding - getDecoratedTop(first);
                        if (delta != 0) offsetChildrenVertical(delta);
                    }
                }
            }

            @Override
            public int scrollVerticallyBy(int dy, RecyclerView.Recycler recycler, RecyclerView.State state) {
                // RecyclerView may perform gap correction during the opening layout.
                // Its internal scroll must not be clamped against the old sheet edge.
                if (resetGalleryOpeningOffset) return super.scrollVerticallyBy(dy, recycler, state);
                if (dy > 0 && parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        && oriGramGridContentHeight > 0 && !noGalleryPermissions) {
                    final AttachSheetMetrics m = parentAlert.getSheetMetrics();
                    final float visibleBottom = Math.min(m.containerHeight - m.insetBottom,
                            m.bottomPanel.isEmpty() ? m.containerHeight : m.bottomPanel.top);
                    final float viewport = visibleBottom - m.headerRowTop - m.headerRowHeight - dp(12);
                    if (oriGramGridContentHeight <= viewport + dp(2)) {
                        final View first = findViewByPosition(0);
                        final int limit = parentAlert.getOriGramGalleryFastScrollFirstRowTop(
                                ChatAttachAlertPhotoLayout.this, listAdditionalH);
                        if (first != null && limit != Integer.MAX_VALUE) {
                            dy = Math.min(dy, Math.max(0, first.getTop() - limit));
                            if (dy == 0) return 0;
                        }
                    }
                }
                if (dy < 0) {
                    final int returnLimit = parentAlert.getOriGramGalleryScrollReturnLimit(ChatAttachAlertPhotoLayout.this, listAdditionalH);
                    final View edgeRow = findViewByPosition(0);
                    if (edgeRow != null && returnLimit != Integer.MAX_VALUE) {
                        dy = Math.max(dy, -Math.max(0, returnLimit - edgeRow.getTop()));
                        if (dy == 0) return 0;
                    }
                }
                int consumed = super.scrollVerticallyBy(dy, recycler, state);
                if (dy < 0) {
                    final int limit = Math.min(parentAlert.getOriGramGalleryScrollReturnLimit(ChatAttachAlertPhotoLayout.this, listAdditionalH),
                            parentAlert.getManualMediaFirstRowLimit(ChatAttachAlertPhotoLayout.this, listAdditionalH));
                    final View first = findViewByPosition(0);
                    if (first != null && limit != Integer.MAX_VALUE) {
                        final int excess = first.getTop() - limit;
                        if (excess > 0 && consumed < 0) {
                            consumed += super.scrollVerticallyBy(Math.min(-consumed, excess), recycler, state);
                        }
                    }
                }
                return consumed;
            }

            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }

            @Override
            protected void calculateExtraLayoutSpace(@NonNull RecyclerView.State state, @NonNull int[] extraLayoutSpace) {
                if (isZooming()) {
                    // a zoom draws the cells elsewhere than they are laid out (a denser layout around the same point holds
                    // them): a little more each way for the anchor's moves
                    extraLayoutSpace[0] = extraLayoutSpace[1] = gridView.getHeight() / 4;
                    return;
                }
                super.calculateExtraLayoutSpace(state, extraLayoutSpace);
            }

            @Override
            public boolean canScrollVertically() {
                // without access to the photos the gallery is one placeholder: the sheet stays half open, it would
                // scroll it under the glass header
                return !noGalleryPermissions && super.canScrollVertically();
            }

            @Override
            public void smoothScrollToPosition(RecyclerView recyclerView, RecyclerView.State state, int position) {
                LinearSmoothScroller linearSmoothScroller = new LinearSmoothScroller(recyclerView.getContext()) {
                    @Override
                    public int calculateDyToMakeVisible(View view, int snapPreference) {
                        int dy = super.calculateDyToMakeVisible(view, snapPreference);
                        dy -= (gridView.getPaddingTop() - getTopScrollOffset());
                        return dy;
                    }

                    @Override
                    protected int calculateTimeForDeceleration(int dx) {
                        return super.calculateTimeForDeceleration(dx) * 2;
                    }
                };
                linearSmoothScroller.setTargetPosition(position);
                startSmoothScroll(linearSmoothScroller);
            }
        };
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                GridMosaicLayout geometry = mosaicGeometry();
                return adapter.isFullWidth(position) ? layoutManager.getSpanCount() : geometry == null ? 1 : geometry.spanSize(position);
            }
            @Override public int getSpanIndex(int position, int spanCount) {
                GridMosaicLayout geometry = mosaicGeometry();
                return geometry == null ? super.getSpanIndex(position, spanCount) : geometry.spanIndex(position);
            }
            @Override public int getSpanGroupIndex(int position, int spanCount) {
                GridMosaicLayout geometry = mosaicGeometry();
                return geometry == null ? super.getSpanGroupIndex(position, spanCount) : geometry.groupIndex(position);
            }
        });
        gridView.setLayoutManager(layoutManager);
        gridView.setOnItemClickListener(gridItemClickListener = (view, position, x, y) -> {
            final int originalPosition = position;
            if (!mediaEnabled || parentAlert.destroyed) {
                return;
            }
            BaseFragment fragment = parentAlert.baseFragment;
            if (fragment == null) {
                fragment = LaunchActivity.getLastFragment();
            }
            if (fragment == null) {
                return;
            }
            if (view instanceof GalleryEmptyView) {
                return;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                if (adapter.needsCameraTile() && selectedAlbumEntry == galleryAlbumEntry && position == 0 && noCameraPermissions) {
                    try {
                        fragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.CAMERA}, 18);
                    } catch (Exception ignore) {

                    }
                    return;
                } else if (noGalleryPermissions) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        try {
                            fragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                        } catch (Exception ignore) {}
                    } else {
                        try {
                            fragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                        } catch (Exception ignore) {}
                    }
                    return;
                }
            }
            if (adapter.hasCameraSpaceRow && position == itemsPerRow) {
                openCameraByClick();
                return;
            }

            if (position != 0 || !adapter.needsCameraTile() || selectedAlbumEntry != galleryAlbumEntry) {
                if (view instanceof AvatarConstructorPreviewCell) {
                    showAvatarConstructorFragment((AvatarConstructorPreviewCell) view, null);
                    parentAlert.dismiss();
                    return;
                }
                if (!(view instanceof PhotoAttachPhotoCell)) return;
                position = adapter.photoIndexOf(position);
                if (position < 0) return;
                MediaController.PhotoEntry boundEntry = ((PhotoAttachPhotoCell) view).getPhotoEntry();
                MediaController.PhotoEntry currentEntry = getPhotoEntryAtPosition(position);
                if (boundEntry == null || currentEntry == null || boundEntry.imageId != currentEntry.imageId) return;
                List<Object> arrayList = getAllPhotosArray();
                if (position < 0 || position >= arrayList.size()) {
                    return;
                }
                if (arrayList.get(position) instanceof MediaController.PhotoEntry) {
                    final MediaController.PhotoEntry clickedEntry = (MediaController.PhotoEntry) arrayList.get(position);
                    if (!clickedEntry.isLivePhotoLoaded()) {
                        // the viewer needs to know whether it is a live photo: open it when the parse ends, unless the alert changed meanwhile
                        final int clickedIndex = position;
                        pendingClickEntry = clickedEntry;
                        clickedEntry.loadLivePhoto(() -> {
                            if (pendingClickEntry != clickedEntry) {
                                return;
                            }
                            pendingClickEntry = null;
                            if (parentAlert.destroyed || !parentAlert.isShowing() || parentAlert.getCurrentAttachLayout() != this || PhotoViewer.getInstance().isVisible()) {
                                return;
                            }
                            final List<Object> photos = getAllPhotosArray();
                            if (clickedIndex >= photos.size() || photos.get(clickedIndex) != clickedEntry) {
                                return;
                            }
                            gridItemClickListener.onItemClick(view, originalPosition, x, y);
                        }, true);
                        return;
                    }
                }
                if (parentAlert.delegate != null && parentAlert.delegate.selectItemOnClicking() && arrayList.get(position) instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) arrayList.get(position);
                    pickerSelectedPhotos.clear();
                    if (photoEntry != null) {
                        addToSelectedPhotos(photoEntry, -1);
                    }
                    parentAlert.applyCaption();
                    parentAlert.delegate.didPressedButton(7, true, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, 0);
                    pickerSelectedPhotos.clear();
                    pickerCameraPhotos.clear();
                    pickerSelectedPhotosOrder.clear();
                    pickerSelectedPhotos.clear();
                    return;
                }
                PhotoViewer.getInstance().setParentActivity(fragment, resourcesProvider);
                PhotoViewer.getInstance().setParentAlert(parentAlert);
                PhotoViewer.getInstance().setMaxSelectedPhotos(parentAlert.maxSelectedPhotos, parentAlert.allowOrder);
                ChatActivity chatActivity;
                int type;
                if (parentAlert.isPhotoPicker && parentAlert.isStickerMode) {
                    type = PhotoViewer.SELECT_TYPE_STICKER;
                    if (parentAlert.baseFragment instanceof ChatActivity) {
                        chatActivity = (ChatActivity) parentAlert.baseFragment;
                    } else {
                        chatActivity = null;
                    }
                } else if (parentAlert.avatarPicker != 0) {
                    chatActivity = null;
                    type = PhotoViewer.SELECT_TYPE_AVATAR;
                } else if (parentAlert.articlePicker) {
                    chatActivity = null;
                    type = 0;
                } else if (parentAlert.baseFragment instanceof ChatActivity) {
                    chatActivity = (ChatActivity) parentAlert.baseFragment;
                    type = 0;
                } else if (parentAlert.allowEnterCaption) {
                    chatActivity = null;
                    type = 0;
                } else {
                    chatActivity = null;
                    type = 4;
                }
                if (!parentAlert.delegate.needEnterComment()) {
                    AndroidUtilities.hideKeyboard(fragment.getFragmentView().findFocus());
                    parentAlert.hideSoftInput(parentAlert.getContainer().findFocus());
                }
                if (pickerSelectedPhotos.size() > 0 && pickerSelectedPhotosOrder.size() > 0) {
                    Object o = pickerSelectedPhotos.get(pickerSelectedPhotosOrder.get(0));
                    if (o instanceof MediaController.PhotoEntry) {
                        MediaController.PhotoEntry photoEntry1 = (MediaController.PhotoEntry) o;
                        photoEntry1.caption = parentAlert.getCommentView().getText();
                    }
                    if (o instanceof MediaController.SearchImage) {
                        MediaController.SearchImage photoEntry1 = (MediaController.SearchImage) o;
                        photoEntry1.caption = parentAlert.getCommentView().getText();
                    }
                }
                if (parentAlert.getAvatarFor() != null) {
                    boolean isVideo = false;
                    if (arrayList.get(position) instanceof MediaController.PhotoEntry) {
                        isVideo = ((MediaController.PhotoEntry) arrayList.get(position)).isVideo;
                    }
                    parentAlert.getAvatarFor().isVideo = isVideo;
                }

                boolean hasSpoiler = arrayList.get(position) instanceof MediaController.PhotoEntry && ((MediaController.PhotoEntry) arrayList.get(position)).hasSpoiler;
                Object object = arrayList.get(position);
                if (object instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) object;
                    if (checkSendMediaEnabled(photoEntry)) {
                        return;
                    }
                }
                if (hasSpoiler) {
                    setCurrentSpoilerVisible(position, false);
                }
                int finalPosition = position;
                BaseFragment finalFragment = fragment;
                AndroidUtilities.runOnUIThread(() -> {
                    int avatarType = type;
                    if (parentAlert.isPhotoPicker && !parentAlert.isStickerMode) {
                        PhotoViewer.getInstance().setParentActivity(finalFragment);
                        PhotoViewer.getInstance().setMaxSelectedPhotos(0, false);
                        avatarType = PhotoViewer.SELECT_TYPE_WALLPAPER;
                    }
                    if (parentAlert.isPollAttach) {
                        avatarType = PhotoViewer.SELECT_TYPE_POLL_MEDIA;
                    }
                    PhotoViewer.getInstance().openPhotoForSelect(arrayList, finalPosition, avatarType, false, photoViewerProvider, parentAlert.articlePicker || parentAlert.isPollAttach ? null : chatActivity);
                    PhotoViewer.getInstance().setAvatarFor(parentAlert.getAvatarFor());
                    if (parentAlert.isPhotoPicker && !parentAlert.isStickerMode) {
                        PhotoViewer.getInstance().closePhotoAfterSelect = false;
                    } else if (parentAlert.avatarPicker != 0) {
                        PhotoViewer.getInstance().closePhotoAfterSelect = true;
                        PhotoViewer.getInstance().closePhotoAfterSelectWithAnimation = parentAlert.avatarWithBulletin != null;
                    }
                    if (parentAlert.isStickerMode) {
                        PhotoViewer.getInstance().enableStickerMode(null, null, false, parentAlert.customStickerHandler);
                    }
                    if (captionForAllMedia()) {
                        PhotoViewer.getInstance().setCaption(parentAlert.getCommentView().getText());
                    }
                }, hasSpoiler ? 250 : 0);
            } else {
                openCameraByClick();
            }
        });
        gridView.setOnItemLongClickListener((view, position) -> {
            if (parentAlert.storyMediaPicker) {
                return false;
            }
            if (position == 0 && adapter.needsCameraTile() && selectedAlbumEntry == galleryAlbumEntry) {
                if (parentAlert.delegate != null) {
                    parentAlert.delegate.didPressedButton(0, false, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, 0);
                }
                return true;
            } else if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                itemRangeSelector.setIsActive(view, true, position, shouldSelect = !cell.isChecked());
            }
            return false;
        });
        itemRangeSelector = new RecyclerViewItemRangeSelector(new RecyclerViewItemRangeSelector.RecyclerViewItemRangeSelectorDelegate() {
            @Override
            public int getItemCount() {
                return adapter.getItemCount();
            }

            @Override
            public void setSelected(View view, int index, boolean selected) {
                if (selected != shouldSelect || !(view instanceof PhotoAttachPhotoCell)) {
                    return;
                }
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                cell.callDelegate();
            }

            @Override
            public boolean isSelected(int index) {
                MediaController.PhotoEntry entry = adapter.getPhoto(index);
                return entry != null && pickerSelectedPhotos.containsKey(entry.imageId);
            }

            @Override
            public boolean isIndexSelectable(int index) {
                return adapter.getItemViewType(index) == 0;
            }

            @Override
            public void onStartStopSelection(boolean start) {
                alertOnlyOnce = start ? 1 : 0;
                gridView.hideSelector(true);
            }
        });
        gridView.addOnItemTouchListener(itemRangeSelector);
        // after the item listeners: a pinch takes the touch from them once it is told from a scroll
        gridZoom = new GridZoomController(gridView, new GridZoomHost(), MIN_COLUMNS, MAX_COLUMNS);
        gridZoomRenderer = new GridZoomRenderer(gridView, gridZoom, new GridZoomDrawing());
        gridView.addOnItemTouchListener(gridZoom.getGesture());

        setBlur3Capture(gridView);
        occupyNavigationBar = true;

        progressView = new EmptyTextProgressView(context, null, resourcesProvider);
        progressView.setText(LocaleController.getString(R.string.NoPhotos));
        progressView.setOnTouchListener(null);
        progressView.setTextSize(16);
        addView(progressView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        if (loading) {
            progressView.showProgress();
        } else {
            progressView.showTextView();
        }

        Paint recordPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        recordPaint.setColor(0xffda564d);
        recordTime = new TextView(context) {

            float alpha = 0f;
            boolean isIncr;

            @Override
            protected void onDraw(Canvas canvas) {

                recordPaint.setAlpha((int) (125 + 130 * alpha));

                if (!isIncr) {
                    alpha -= 16 / 600.0f;
                    if (alpha <= 0) {
                        alpha = 0;
                        isIncr = true;
                    }
                } else {
                    alpha += 16 / 600.0f;
                    if (alpha >= 1) {
                        alpha = 1;
                        isIncr = false;
                    }
                }
                super.onDraw(canvas);
                canvas.drawCircle(dp(14), getMeasuredHeight() / 2, dp(4), recordPaint);
                invalidate();
            }
        };
        AndroidUtilities.updateViewVisibilityAnimated(recordTime, false, 1f, false);
        recordTime.setBackgroundResource(R.drawable.system);
        recordTime.getBackground().setColorFilter(new PorterDuffColorFilter(0x66000000, PorterDuff.Mode.MULTIPLY));
        recordTime.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        recordTime.setTypeface(AndroidUtilities.bold());
        recordTime.setAlpha(0.0f);
        recordTime.setTextColor(0xffffffff);
        recordTime.setPadding(dp(24), dp(5), dp(10), dp(5));
        container.addView(recordTime, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 16, 0, 0));

        cameraPanel = new FrameLayout(context) {
            @Override
            protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                int cx;
                int cy;
                int cx2;
                int cy2;
                int cx3;
                int cy3;

                if (getMeasuredWidth() == dp(126)) {
                    cx = getMeasuredWidth() / 2;
                    cy = getMeasuredHeight() / 2;
                    cx3 = cx2 = getMeasuredWidth() / 2;
                    cy2 = cy + cy / 2 + dp(17);
                    cy3 = cy / 2 - dp(17);
                } else {
                    cx = getMeasuredWidth() / 2;
                    cy = getMeasuredHeight() / 2 - dp(13);
                    cx2 = cx + cx / 2 + dp(17);
                    cx3 = cx / 2 - dp(17);
                    cy3 = cy2 = getMeasuredHeight() / 2 - dp(13);
                }

                int y = getMeasuredHeight() - tooltipTextView.getMeasuredHeight() - dp(12);
                if (getMeasuredWidth() == dp(126)) {
                    tooltipTextView.layout(cx - tooltipTextView.getMeasuredWidth() / 2, getMeasuredHeight(), cx + tooltipTextView.getMeasuredWidth() / 2, getMeasuredHeight() + tooltipTextView.getMeasuredHeight());
                } else {
                    tooltipTextView.layout(cx - tooltipTextView.getMeasuredWidth() / 2, y, cx + tooltipTextView.getMeasuredWidth() / 2, y + tooltipTextView.getMeasuredHeight());
                }
                shutterButton.layout(cx - shutterButton.getMeasuredWidth() / 2, cy - shutterButton.getMeasuredHeight() / 2, cx + shutterButton.getMeasuredWidth() / 2, cy + shutterButton.getMeasuredHeight() / 2);
                switchCameraButton.layout(cx2 - switchCameraButton.getMeasuredWidth() / 2, cy2 - switchCameraButton.getMeasuredHeight() / 2, cx2 + switchCameraButton.getMeasuredWidth() / 2, cy2 + switchCameraButton.getMeasuredHeight() / 2);
                for (int a = 0; a < 2; a++) {
                    flashModeButton[a].layout(cx3 - flashModeButton[a].getMeasuredWidth() / 2, cy3 - flashModeButton[a].getMeasuredHeight() / 2, cx3 + flashModeButton[a].getMeasuredWidth() / 2, cy3 + flashModeButton[a].getMeasuredHeight() / 2);
                }
            }
        };
        cameraPanel.setVisibility(View.GONE);
        cameraPanel.setAlpha(0.0f);
        container.addView(cameraPanel, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 126, Gravity.LEFT | Gravity.BOTTOM));

        counterTextView = new TextView(context);
        counterTextView.setBackgroundResource(R.drawable.photos_rounded);
        counterTextView.setVisibility(View.GONE);
        counterTextView.setTextColor(0xffffffff);
        counterTextView.setGravity(Gravity.CENTER);
        counterTextView.setPivotX(0);
        counterTextView.setPivotY(0);
        counterTextView.setTypeface(AndroidUtilities.bold());
        counterTextView.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.photos_arrow, 0);
        counterTextView.setCompoundDrawablePadding(dp(4));
        counterTextView.setPadding(dp(16), 0, dp(16), 0);
        container.addView(counterTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 38, Gravity.LEFT | Gravity.TOP, 0, 0, 0, 100 + 16));
        counterTextView.setOnClickListener(v -> {
            if (cameraView == null) {
                return;
            }
            openPhotoViewer(null, false, false);
            CameraController.getInstance().stopPreview(cameraView.getCameraSessionObject());
        });

        zoomControlView = new ZoomControlView(context);
        zoomControlView.setVisibility(View.GONE);
        zoomControlView.setAlpha(0.0f);
        container.addView(zoomControlView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 50, Gravity.LEFT | Gravity.TOP, 0, 0, 0, 100 + 16));
        zoomControlView.setDelegate(zoom -> {
            if (cameraView != null) {
                cameraView.setZoom(cameraZoom = zoom);
            }
            showZoomControls(true, true);
        });

        shutterButton = new ShutterButton(context);
        cameraPanel.addView(shutterButton, LayoutHelper.createFrame(84, 84, Gravity.CENTER));
        shutterButton.setDelegate(new ShutterButton.ShutterButtonDelegate() {

            private File outputFile;
            private boolean zoomingWas;

            @Override
            public boolean shutterLongPressed() {
                if (!parentAlert.articlePicker && parentAlert.avatarPicker != 2 && !(parentAlert.baseFragment instanceof ChatActivity) || takingPhoto || parentAlert.destroyed || cameraView == null) {
                    return false;
                }
                if (parentAlert.isStickerMode) {
                    return false;
                }
                BaseFragment baseFragment = parentAlert.baseFragment;
                if (baseFragment == null) {
                    baseFragment = LaunchActivity.getLastFragment();
                }
                if (baseFragment == null || baseFragment.getParentActivity() == null) {
                    return false;
                }
                if (!videoEnabled) {
                    BulletinFactory.of(cameraView, resourcesProvider).createErrorBulletin(LocaleController.getString(R.string.GlobalAttachVideoRestricted)).show();
                    return false;
                }
                if (Build.VERSION.SDK_INT >= 23) {
                    if (getContext().checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        requestingPermissions = true;
                        baseFragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 21);
                        return false;
                    }
                }
                for (int a = 0; a < 2; a++) {
                    flashModeButton[a].animate().alpha(0f).translationX(dp(30)).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
                }
                switchCameraButton.animate().alpha(0f).translationX(-dp(30)).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
                tooltipTextView.animate().alpha(0f).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
                outputFile = AndroidUtilities.generateVideoPath(parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).isSecretChat());
                AndroidUtilities.updateViewVisibilityAnimated(recordTime, true);
                recordTime.setText(AndroidUtilities.formatLongDuration(0));
                videoRecordTime = 0;
                videoRecordRunnable = () -> {
                    if (videoRecordRunnable == null) {
                        return;
                    }
                    videoRecordTime++;
                    recordTime.setText(AndroidUtilities.formatLongDuration(videoRecordTime));
                    AndroidUtilities.runOnUIThread(videoRecordRunnable, 1000);
                };
                AndroidUtilities.lockOrientation(baseFragment.getParentActivity());
                CameraController.getInstance().recordVideo(cameraView.getCameraSessionObject(), outputFile, parentAlert.avatarPicker != 0, (thumbPath, duration) -> {
                    if (outputFile == null || parentAlert.destroyed || cameraView == null) {
                        return;
                    }
                    setPickerMediaFromExternalCamera(false);
                    int width = 0, height = 0;
                    try {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(new File(thumbPath).getAbsolutePath(), options);
                        width = options.outWidth;
                        height = options.outHeight;
                    } catch (Exception ignore) {}
                    MediaController.PhotoEntry photoEntry = new MediaController.PhotoEntry(0, lastImageId--, 0, outputFile.getAbsolutePath(), 0, true, width, height, 0);
                    photoEntry.duration = (int) (duration / 1000f);
                    // This is the file created by our own recorder, not a
                    // video returned by an external camera or MediaStore.
                    if (parentAlert.isOriGramChatAttachment() || parentAlert.isPollAttach) {
                        photoEntry.canDeleteAfter = true;
                    }
                    photoEntry.thumbPath = thumbPath;
                    if (parentAlert.avatarPicker != 0 && cameraView.isFrontface()) {
                        photoEntry.cropState = new MediaController.CropState();
                        photoEntry.cropState.mirrored = true;
                        photoEntry.cropState.freeform = false;
                        photoEntry.cropState.lockedAspectRatio = 1.0f;
                    }
                    openPhotoViewer(photoEntry, false, false);
                }, () -> AndroidUtilities.runOnUIThread(videoRecordRunnable, 1000), cameraView);
                shutterButton.setState(ShutterButton.State.RECORDING, true);
                cameraView.runHaptic();
                return true;
            }

            @Override
            public void shutterCancel() {
                if (outputFile != null) {
                    outputFile.delete();
                    outputFile = null;
                }
                resetRecordState();
                CameraController.getInstance().stopVideoRecording(cameraView.getCameraSession(), true);
            }

            @Override
            public void shutterReleased() {
                if (takingPhoto || cameraView == null || cameraView.getCameraSession() == null) {
                    return;
                }
                if (shutterButton.getState() == ShutterButton.State.RECORDING) {
                    resetRecordState();
                    CameraController.getInstance().stopVideoRecording(cameraView.getCameraSession(), false);
                    shutterButton.setState(ShutterButton.State.DEFAULT, true);
                    return;
                }
                if (!photoEnabled) {
                    BulletinFactory.of(cameraView, resourcesProvider).createErrorBulletin(LocaleController.getString(R.string.GlobalAttachPhotoRestricted)).show();
                    return;
                }
                final File cameraFile = AndroidUtilities.generatePicturePath(parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).isSecretChat(), null);
                final boolean sameTakePictureOrientation = cameraView.getCameraSession().isSameTakePictureOrientation();
                cameraView.getCameraSession().setFlipFront(parentAlert.baseFragment instanceof ChatActivity || parentAlert.avatarPicker == 2);
                takingPhoto = CameraController.getInstance().takePicture(cameraFile, false, cameraView.getCameraSessionObject(), (orientation) -> {
                    takingPhoto = false;
                    if (cameraFile == null || parentAlert.destroyed) {
                        return;
                    }
//                    Pair<Integer, Integer> orientation = AndroidUtilities.getImageOrientation(cameraFile);
                    setPickerMediaFromExternalCamera(false);
                    int width = 0, height = 0;
                    try {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(new File(cameraFile.getAbsolutePath()).getAbsolutePath(), options);
                        width = options.outWidth;
                        height = options.outHeight;
                    } catch (Exception ignore) {}
                    MediaController.PhotoEntry photoEntry = new MediaController.PhotoEntry(0, lastImageId--, 0, cameraFile.getAbsolutePath(), orientation == -1 ? 0 : orientation, false, width, height, 0);
                    photoEntry.canDeleteAfter = true;
                    openPhotoViewer(photoEntry, sameTakePictureOrientation, false);
                });
                cameraView.startTakePictureAnimation(true);
            }


            @Override
            public boolean onTranslationChanged(float x, float y) {
                boolean isPortrait = container.getWidth() < container.getHeight();
                float val1 = isPortrait ? x : y;
                float val2 = isPortrait ? y : x;
                if (!zoomingWas && Math.abs(val1) > Math.abs(val2)) {
                    return zoomControlView.getTag() == null;
                }
                if (val2 < 0) {
                    showZoomControls(true, true);
                    zoomControlView.setZoom(-val2 / dp(200), true);
                    zoomingWas = true;
                    return false;
                }
                if (zoomingWas) {
                    zoomControlView.setZoom(0, true);
                }
                if (x == 0 && y == 0) {
                    zoomingWas = false;
                }
                return !zoomingWas && (x != 0 || y != 0);
            }
        });
        shutterButton.setFocusable(true);
        shutterButton.setContentDescription(LocaleController.getString(R.string.AccDescrShutter));

        switchCameraButton = new ImageView(context);
        switchCameraButton.setScaleType(ImageView.ScaleType.CENTER);
        cameraPanel.addView(switchCameraButton, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        switchCameraButton.setOnClickListener(v -> {
            if (takingPhoto || cameraView == null || !cameraView.isInited()) {
                return;
            }
            canSaveCameraPreview = false;
            cameraView.switchCamera();
            ObjectAnimator animator = ObjectAnimator.ofFloat(switchCameraButton, View.SCALE_X, 0.0f).setDuration(100);
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animator) {
                    switchCameraButton.setImageResource(cameraView != null && cameraView.isFrontface() ? R.drawable.camera_revert1 : R.drawable.camera_revert2);
                    ObjectAnimator.ofFloat(switchCameraButton, View.SCALE_X, 1.0f).setDuration(100).start();
                }
            });
            animator.start();

        });
        switchCameraButton.setContentDescription(LocaleController.getString(R.string.AccDescrSwitchCamera));

        for (int a = 0; a < 2; a++) {
            flashModeButton[a] = new ImageView(context);
            flashModeButton[a].setScaleType(ImageView.ScaleType.CENTER);
            flashModeButton[a].setVisibility(View.INVISIBLE);
            cameraPanel.addView(flashModeButton[a], LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.TOP));
            flashModeButton[a].setOnClickListener(currentImage -> {
                if (flashAnimationInProgress || cameraView == null || !cameraView.isInited() || !cameraOpened) {
                    return;
                }
                String current = cameraView.getCameraSession().getCurrentFlashMode();
                String next = cameraView.getCameraSession().getNextFlashMode();
                if (current.equals(next)) {
                    return;
                }
                cameraView.getCameraSession().setCurrentFlashMode(next);
                flashAnimationInProgress = true;
                ImageView nextImage = flashModeButton[0] == currentImage ? flashModeButton[1] : flashModeButton[0];
                nextImage.setVisibility(View.VISIBLE);
                setCameraFlashModeIcon(nextImage, next);
                AnimatorSet animatorSet = new AnimatorSet();
                animatorSet.playTogether(
                    ObjectAnimator.ofFloat(currentImage, View.TRANSLATION_Y, 0, dp(48)),
                    ObjectAnimator.ofFloat(nextImage, View.TRANSLATION_Y, -dp(48), 0),
                    ObjectAnimator.ofFloat(currentImage, View.ALPHA, 1.0f, 0.0f),
                    ObjectAnimator.ofFloat(nextImage, View.ALPHA, 0.0f, 1.0f));
                animatorSet.setDuration(220);
                animatorSet.setInterpolator(CubicBezierInterpolator.DEFAULT);
                animatorSet.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animator) {
                        flashAnimationInProgress = false;
                        currentImage.setVisibility(View.INVISIBLE);
                        nextImage.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
                    }
                });
                animatorSet.start();
            });
            flashModeButton[a].setContentDescription("flash mode " + a);
        }

        tooltipTextView = new TextView(context);
        tooltipTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        tooltipTextView.setTextColor(0xffffffff);
        tooltipTextView.setText(LocaleController.getString(R.string.TapForVideo));
        tooltipTextView.setShadowLayer(dp(3.33333f), 0, dp(0.666f), 0x4c000000);
        tooltipTextView.setPadding(dp(6), 0, dp(6), 0);
        cameraPanel.addView(tooltipTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM, 0, 0, 0, 16));

        cameraPhotoRecyclerView = new RecyclerListView(context, resourcesProvider) {
            @Override
            public void requestLayout() {
                if (cameraPhotoRecyclerViewIgnoreLayout) {
                    return;
                }
                super.requestLayout();
            }
        };
        cameraPhotoRecyclerView.setVerticalScrollBarEnabled(true);
        cameraPhotoRecyclerView.setAdapter(cameraAttachAdapter = new PhotoAttachAdapter(context, false));
        cameraAttachAdapter.createCache();
        cameraPhotoRecyclerView.setClipToPadding(false);
        cameraPhotoRecyclerView.setPadding(dp(8), 0, dp(8), 0);
        cameraPhotoRecyclerView.setItemAnimator(null);
        cameraPhotoRecyclerView.setLayoutAnimation(null);
        cameraPhotoRecyclerView.setOverScrollMode(RecyclerListView.OVER_SCROLL_NEVER);
        cameraPhotoRecyclerView.setVisibility(View.INVISIBLE);
        cameraPhotoRecyclerView.setAlpha(0.0f);
        container.addView(cameraPhotoRecyclerView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 80));
        cameraPhotoLayoutManager = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        };
        cameraPhotoRecyclerView.setLayoutManager(cameraPhotoLayoutManager);
        cameraPhotoRecyclerView.setOnItemClickListener((view, position) -> {
            if (view instanceof PhotoAttachPhotoCell) {
                ((PhotoAttachPhotoCell) view).callDelegate();
            }
        });
    }



    private void requestGalleryPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                parentAlert.baseFragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                parentAlert.baseFragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
            }
        } catch (Exception ignore) {}
    }

    private void openCameraWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(parentAlert.baseFragment.getParentActivity(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                try {
                    parentAlert.baseFragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.CAMERA}, 18);
                } catch (Exception ignore) {
                }
                return;
            }
        }
        openCameraByClick();
    }

    private void openCameraByClick() {
        if (SharedConfig.inappCamera) {
            if (offscreenCameraPolicy() && (cameraView == null || !cameraView.isInited() || cameraInitAnimation != null)) {
                openCameraWhenReady = true;
                AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
                AndroidUtilities.runOnUIThread(expirePendingCameraOpen, hasHeaderCamera() ? 10000 : 4000);
                checkCamera(true);
                if (cameraView != null) cameraView.initTexture();
                openPendingCamera();
            } else {
                openCamera(true);
            }
        } else {
            if (parentAlert.delegate != null) {
                parentAlert.delegate.didPressedButton(0, false, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, 0);
            }
        }
    }

    public void showAvatarConstructorFragment(AvatarConstructorPreviewCell view, TLRPC.VideoSize emojiMarkupStrat) {
        showAvatarConstructorFragment(view, emojiMarkupStrat, 0);
    }

    public void showAvatarConstructorFragment(AvatarConstructorPreviewCell view, TLRPC.VideoSize emojiMarkupStrat, long docId) {
        AvatarConstructorFragment avatarConstructorFragment = new AvatarConstructorFragment(parentAlert.parentImageUpdater, parentAlert.getAvatarFor());
        avatarConstructorFragment.finishOnDone = !(parentAlert.getAvatarFor() != null && parentAlert.getAvatarFor().type == ImageUpdater.TYPE_SUGGEST_PHOTO_FOR_USER);
        parentAlert.baseFragment.presentFragment(avatarConstructorFragment);
        if (view != null) {
            avatarConstructorFragment.startFrom(view);
        }
        if (emojiMarkupStrat != null) {
            avatarConstructorFragment.startFrom(emojiMarkupStrat);
        }
        if (docId != 0) {
            avatarConstructorFragment.startFrom(docId, parentAlert.forUser);
        }
        avatarConstructorFragment.setDelegate((gradient, documentId, document, previewView) -> {
            pickerSelectedPhotos.clear();
            Bitmap bitmap = Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            GradientTools gradientTools = new GradientTools();
            if (gradient != null) {
                gradientTools.setColors(gradient.color1, gradient.color2, gradient.color3, gradient.color4);
            } else {
                gradientTools.setColors(AvatarConstructorFragment.defaultColors[0][0], AvatarConstructorFragment.defaultColors[0][1],  AvatarConstructorFragment.defaultColors[0][2], AvatarConstructorFragment.defaultColors[0][3]);
            }
            gradientTools.setBounds(0, 0, 800, 800);
            canvas.drawRect(0, 0, 800, 800, gradientTools.paint);

            File file = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), SharedConfig.getLastLocalId() + "avatar_background.png");
            try {
                file.createNewFile();

                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 0, bos);
                byte[] bitmapdata = bos.toByteArray();

                FileOutputStream fos = new FileOutputStream(file);
                fos.write(bitmapdata);
                fos.flush();
                fos.close();
            } catch (IOException e) {
                e.printStackTrace();
            }

            float scale = AvatarConstructorFragment.STICKER_DEFAULT_SCALE;
            int imageX, imageY;
            imageX = imageY = (int) (800 * (1f - scale) / 2f);
            int imageSize = (int) (800 * scale);

            ImageReceiver imageReceiver = previewView.getImageReceiver();
            if (imageReceiver.getAnimation() != null) {
                Bitmap firstFrame = imageReceiver.getAnimation().getFirstFrame(null);
                ImageReceiver firstFrameReceiver = new ImageReceiver();
                firstFrameReceiver.setImageBitmap(firstFrame);
                firstFrameReceiver.setImageCoords(imageX, imageY, imageSize, imageSize);
                firstFrameReceiver.setRoundRadius((int) (imageSize * AvatarConstructorFragment.STICKER_DEFAULT_ROUND_RADIUS));
                firstFrameReceiver.draw(canvas);
                firstFrameReceiver.clearImage();
                firstFrame.recycle();
            } else {
                if (imageReceiver.getLottieAnimation() != null) {
                    imageReceiver.getLottieAnimation().setCurrentFrame(0, false, true);
                }
                imageReceiver.setImageCoords(imageX, imageY, imageSize, imageSize);
                imageReceiver.setRoundRadius((int) (imageSize * AvatarConstructorFragment.STICKER_DEFAULT_ROUND_RADIUS));
                imageReceiver.draw(canvas);
            }

            File thumb = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), SharedConfig.getLastLocalId() + "avatar_background.png");
            try {
                thumb.createNewFile();

                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 0, bos);
                byte[] bitmapdata = bos.toByteArray();

                FileOutputStream fos = new FileOutputStream(thumb);
                fos.write(bitmapdata);
                fos.flush();
                fos.close();
            } catch (IOException e) {
                e.printStackTrace();
            }

            MediaController.PhotoEntry photoEntry;
            if (previewView.hasAnimation()) {
                photoEntry = new MediaController.PhotoEntry(0, 0, 0, file.getPath(), 0, false, 0, 0, 0);
                photoEntry.thumbPath = thumb.getPath();

                if (previewView.documentId != 0) {
                    TLRPC.TL_videoSizeEmojiMarkup emojiMarkup = new TLRPC.TL_videoSizeEmojiMarkup();
                    emojiMarkup.emoji_id = previewView.documentId;
                    emojiMarkup.background_colors.add(previewView.backgroundGradient.color1);
                    if (previewView.backgroundGradient.color2 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color2);
                    }
                    if (previewView.backgroundGradient.color3 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color3);
                    }
                    if (previewView.backgroundGradient.color4 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color4);
                    }
                    photoEntry.emojiMarkup = emojiMarkup;
                } else if (previewView.document != null) {
                    TLRPC.TL_videoSizeStickerMarkup emojiMarkup = new TLRPC.TL_videoSizeStickerMarkup();
                    emojiMarkup.sticker_id = previewView.document.id;
                    emojiMarkup.stickerset = MessageObject.getInputStickerSet(previewView.document);
                    emojiMarkup.background_colors.add(previewView.backgroundGradient.color1);
                    if (previewView.backgroundGradient.color2 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color2);
                    }
                    if (previewView.backgroundGradient.color3 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color3);
                    }
                    if (previewView.backgroundGradient.color4 != 0) {
                        emojiMarkup.background_colors.add(previewView.backgroundGradient.color4);
                    }
                    photoEntry.emojiMarkup = emojiMarkup;
                }

                photoEntry.editedInfo = new VideoEditedInfo();
                photoEntry.editedInfo.originalPath = file.getPath();
                photoEntry.editedInfo.resultWidth = 800;
                photoEntry.editedInfo.resultHeight = 800;
                photoEntry.editedInfo.originalWidth = 800;
                photoEntry.editedInfo.originalHeight = 800;
                photoEntry.editedInfo.isPhoto = true;
                photoEntry.editedInfo.bitrate = -1;
                photoEntry.editedInfo.muted = true;

                photoEntry.editedInfo.start = photoEntry.editedInfo.startTime = 0;
                photoEntry.editedInfo.endTime = previewView.getDuration();
                photoEntry.editedInfo.framerate = 30;

                photoEntry.editedInfo.avatarStartTime = 0;
                photoEntry.editedInfo.estimatedSize = (int) (photoEntry.editedInfo.endTime / 1000.0f * 115200);
                photoEntry.editedInfo.estimatedDuration = photoEntry.editedInfo.endTime;

                VideoEditedInfo.MediaEntity mediaEntity = new VideoEditedInfo.MediaEntity();
                mediaEntity.type = 0;

                if (document == null) {
                    document = AnimatedEmojiDrawable.findDocument(UserConfig.selectedAccount, documentId);
                }
                if (document == null) {
                    return;
                }
                mediaEntity.viewWidth = (int) (800 * scale);
                mediaEntity.viewHeight = (int) (800 * scale);
                mediaEntity.width = scale;
                mediaEntity.height = scale;
                mediaEntity.x = (1f - scale) / 2f;
                mediaEntity.y = (1f - scale) / 2f;
                mediaEntity.document = document;
                mediaEntity.parentObject = null;
                mediaEntity.text = FileLoader.getInstance(UserConfig.selectedAccount).getPathToAttach(document, true).getAbsolutePath();
                mediaEntity.roundRadius = AvatarConstructorFragment.STICKER_DEFAULT_ROUND_RADIUS;
                if (MessageObject.isAnimatedStickerDocument(document, true) || MessageObject.isVideoStickerDocument(document)) {
                    boolean isAnimatedSticker = MessageObject.isAnimatedStickerDocument(document, true);
                    mediaEntity.subType |= isAnimatedSticker ? 1 : 4;
                }
                if (MessageObject.isTextColorEmoji(document)) {
                    mediaEntity.color = 0xFFFFFFFF;
                    mediaEntity.subType |= 8;
                }

                photoEntry.editedInfo.mediaEntities = new ArrayList<>();
                photoEntry.editedInfo.mediaEntities.add(mediaEntity);
            } else {
                photoEntry = new MediaController.PhotoEntry(0, 0, 0, thumb.getPath(), 0, false, 0, 0, 0);
            }
            pickerSelectedPhotos.put(-1, photoEntry);
            pickerSelectedPhotosOrder.add(-1);
            parentAlert.delegate.didPressedButton(7, true, false, 0, 0, 0, parentAlert.isCaptionAbove(), false, 0);
            if (!avatarConstructorFragment.finishOnDone) {
                if (parentAlert.baseFragment != null) {
                    parentAlert.baseFragment.removeSelfFromStack();
                }
                avatarConstructorFragment.finishFragment();
            }
        });
    }

    private boolean checkSendMediaEnabled(MediaController.PhotoEntry photoEntry) {
        if (!videoEnabled && photoEntry.isVideo) {
            if (parentAlert.checkCanRemoveRestrictionsByBoosts()) {
                return true;
            }
            BulletinFactory.of(parentAlert.sizeNotifierFrameLayout, resourcesProvider).createErrorBulletin(
                LocaleController.getString(R.string.GlobalAttachVideoRestricted)
            ).show();
            return true;
        } else if (!photoEnabled && !photoEntry.isVideo) {
            if (parentAlert.checkCanRemoveRestrictionsByBoosts()) {
                return true;
            }
            BulletinFactory.of(parentAlert.sizeNotifierFrameLayout, resourcesProvider).createErrorBulletin(
                LocaleController.getString(R.string.GlobalAttachPhotoRestricted)
            ).show();
            return true;
        }
        return false;
    }

    private int maxCount() {
        if (parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).getChatMode() == ChatActivity.MODE_QUICK_REPLIES) {
            return parentAlert.baseFragment.getMessagesController().config.quickReplyMessagesLimit.get() - ((ChatActivity) parentAlert.baseFragment).messages.size();
        }
        return Integer.MAX_VALUE;
    }

    private int addToSelectedPhotos(MediaController.PhotoEntry object, int index) {
        Object key = object.imageId;
        if (pickerSelectedPhotos.containsKey(key)) {
            object.starsAmount = 0;
            object.hasSpoiler = false;
            object.discardLivePhoto = null;
            object.highQuality = null;

            pickerSelectedPhotos.remove(key);
            int position = pickerSelectedPhotosOrder.indexOf(key);
            if (position >= 0) {
                pickerSelectedPhotosOrder.remove(position);
            }
            updatePhotosCounter(false);
            updateCheckedPhotoIndices();
            if (index >= 0) {
                object.reset();
                photoViewerProvider.updatePhotoAtIndex(index);
            }
            return position;
        } else {
            object.starsAmount = getStarsPrice();
            object.hasSpoiler = getStarsPrice() > 0;
            object.isChatPreviewSpoilerRevealed = false;
            object.isAttachSpoilerRevealed = false;
            if (hasLivePhotos()) {
                object.discardLivePhoto = !areLivePhotosEnabled();
            }
            object.highQuality = object.isHighQuality();

            boolean changed = checkSelectedCount(true);
            pickerSelectedPhotos.put(key, object);
            pickerSelectedPhotosOrder.add(key);
            if (changed) {
                updateCheckedPhotos();
            } else {
                updatePhotosCounter(true);
            }
            return -1;
        }
    }

    private boolean checkSelectedCount(boolean beforeAdding) {
        boolean changed = false;
        if (getStarsPrice() > 0) {
            while (pickerSelectedPhotos.size() > 10 - (beforeAdding ? 1 : 0) && !pickerSelectedPhotosOrder.isEmpty()) {
                Object key = pickerSelectedPhotosOrder.get(0);
                Object firstPhoto = pickerSelectedPhotos.get(key);
                if (!(firstPhoto instanceof MediaController.PhotoEntry)) {
                    break;
                }
                addToSelectedPhotos((MediaController.PhotoEntry) firstPhoto, -1);
                changed = true;
            }
        }
        return changed;
    }

    public long getStarsPrice() {
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
            return photoEntry.starsAmount;
        }
        return 0;
    }

    public void setStarsPrice(long stars) {
        if (!pickerSelectedPhotos.isEmpty()) {
            for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
                MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                photoEntry.starsAmount = stars;
                photoEntry.hasSpoiler = stars > 0;
                photoEntry.isChatPreviewSpoilerRevealed = false;
                photoEntry.isAttachSpoilerRevealed = false;
            }
        }
        onSelectedItemsCountChanged(getSelectedItemsCount());
        if (checkSelectedCount(false)) {
            updateCheckedPhotos();
        }
    }

    private void updatePhotoStarsPrice() {
        gridView.forAllChild(view -> {
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                cell.setHasSpoiler(cell.getPhotoEntry() != null && cell.getPhotoEntry().hasSpoiler, 250f);
                cell.setHighQuality(cell.getPhotoEntry() != null && cell.getPhotoEntry().isHighQuality());
                cell.setStarsPrice(cell.getPhotoEntry() != null ? cell.getPhotoEntry().starsAmount : 0, pickerSelectedPhotos.size() > 1);
            }
        });
    }

    public void clearSelectedPhotos() {
        spoilerItem.setText(LocaleController.getString(R.string.EnablePhotoSpoiler));
        spoilerItem.setAnimatedIcon(R.raw.photo_spoiler);
        parentAlert.selectedMenuItem.showSubItem(compress);
        if (!pickerSelectedPhotos.isEmpty()) {
            for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
                MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                photoEntry.reset();
            }
            pickerSelectedPhotos.clear();
            pickerSelectedPhotosOrder.clear();
        }
        if (!pickerCameraPhotos.isEmpty()) {
            for (int a = 0, size = pickerCameraPhotos.size(); a < size; a++) {
                MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) pickerCameraPhotos.get(a);
                new File(photoEntry.path).delete();
                if (photoEntry.imagePath != null) {
                    new File(photoEntry.imagePath).delete();
                }
                if (photoEntry.thumbPath != null) {
                    new File(photoEntry.thumbPath).delete();
                }
            }
            pickerCameraPhotos.clear();
        }
        adapter.notifyDataSetChanged();
        cameraAttachAdapter.notifyDataSetChanged();
    }

    private void updateAlbumsDropDown() {
        dropDownContainer.removeAllSubItems();
        oriGramAlbumGrid = null;
        if (mediaEnabled) {
            final List<GalleryAlbum> albums;
            if (gallery == null) {
                albums = Collections.emptyList();
            } else if (shouldLoadAllMedia()) {
                albums = gallery.mediaAlbums;
            } else {
                albums = gallery.photoAlbums;
            }
            dropDownAlbums = new ArrayList<>(albums);
            // Stable sort preserves the gallery's default folder order.
            Collections.sort(dropDownAlbums, (o1, o2) ->
                    Integer.compare(o1.bucketId == 0 ? 0 : 1, o2.bucketId == 0 ? 0 : 1));
            if (gallery != null && shouldLoadAllMedia()
                    && parentAlert.usesUnifiedMediaSheet(this)) {
                // Virtual type albums always precede the user's actual folders.
                dropDownAlbums.remove(gallery.allMedia);
                dropDownAlbums.remove(gallery.allVideos);
                int index = 0;
                if (gallery.allMedia != null) dropDownAlbums.add(index++, gallery.allMedia);
                if (gallery.allStillPhotos != null) dropDownAlbums.add(index++, gallery.allStillPhotos);
                if (gallery.allVideos != null) dropDownAlbums.add(index++, gallery.allVideos);
                if (gallery.allGifs != null) dropDownAlbums.add(index, gallery.allGifs);
            }
        } else {
            dropDownAlbums = new ArrayList<>();
        }
        if (dropDownAlbums.isEmpty()) {
            dropDown.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
        } else {
            dropDown.setCompoundDrawablesWithIntrinsicBounds(null, null, dropDownDrawable, null);
            if (parentAlert.usesUnifiedMediaSheet(this)) {
                OriGramMediaPickerSettings.applyAlbumOrder(dropDownAlbums);
                oriGramAlbumGrid = new OriGramAlbumGrid(getContext());
                final OriGramAlbumGrid albumGrid = oriGramAlbumGrid;
                for (GalleryAlbum album : dropDownAlbums) {
                    OriGramAlbumTile tile = new OriGramAlbumTile(getContext(), album);
                    albumGrid.addView(tile, new ViewGroup.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
                    tile.setOnClickListener(v -> {
                        int index = dropDownAlbums.indexOf(album);
                        if (index >= 0) selectAlbumFromMenu(index + 10);
                    });
                    tile.setOnLongClickListener(v -> albumGrid.startAlbumDrag(tile));
                }
                oriGramAlbumGrid.updateColors();
                dropDownContainer.getPopupLayout().addView(oriGramAlbumGrid);
            } else {
                for (int a = 0; a < dropDownAlbums.size(); a++) {
                    GalleryAlbum album = dropDownAlbums.get(a);
                    AlbumButton btn = new AlbumButton(getContext(), pickerPhotoPool().get(album.cover), album.name, album.size(), resourcesProvider);
                    dropDownContainer.getPopupLayout().addView(btn);
                    final int i = a + 10;
                    btn.setOnClickListener(v -> selectAlbumFromMenu(i));
                }
            }
        }
        updateHeaderTitle(false);
    }

    private OriGramAlbumGrid oriGramAlbumGrid;

    private void selectAlbumFromMenu(int id) {
        if (dropDownAlbums == null || id < 10 || id - 10 >= dropDownAlbums.size()) return;
        parentAlert.actionBar.getActionBarMenuOnItemClick().onItemClick(id);
        if (oriGramAlbumGrid != null) oriGramAlbumGrid.updateColors();
        parentAlert.simpleActionBar.closeMenuOverlay(true);
    }

    private final Runnable openAlbums = () -> {
        if (oriGramAlbumGrid != null) oriGramAlbumGrid.updateColors();
        final org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup = dropDownContainer.getPopupLayout();
        popup.setRememberOverlayScroll(oriGramAlbumGrid != null);
        parentAlert.simpleActionBar.openTitleMenu(popup);
    };

    /** A three-column album grid inside the existing, scrollable title popup. */
    private final class OriGramAlbumGrid extends ViewGroup implements Theme.Colorable {
        private static final int COLUMNS = 3;
        private final int gap = dp(8);
        private final int inset = dp(4);
        private int cellWidth, cellHeight;
        private OriGramAlbumTile draggedTile;
        private int dragFrom, dragTo;
        private boolean fingerDown, childTouchCancelled;
        private float rawX, rawY, grabX, grabY;
        private final int[] screenPosition = new int[2];
        private ScrollView dragScroll;

        private final Runnable scrollDuringDrag = new Runnable() {
            @Override
            public void run() {
                if (draggedTile == null || dragScroll == null) return;
                dragScroll.getLocationOnScreen(screenPosition);
                final float y = rawY - screenPosition[1];
                final int edge = Math.min(dp(48), dragScroll.getHeight() / 3);
                final int speed = dp(12);
                int delta = 0;
                if (edge > 0 && y < edge) {
                    delta = -Math.max(1, Math.round(speed * Math.min(1f, (edge - y) / edge)));
                } else if (edge > 0 && y > dragScroll.getHeight() - edge) {
                    delta = Math.max(1, Math.round(speed * Math.min(1f, (y - dragScroll.getHeight() + edge) / edge)));
                }
                if (delta != 0) {
                    final int oldY = dragScroll.getScrollY();
                    dragScroll.scrollBy(0, delta);
                    if (oldY != dragScroll.getScrollY()) moveDraggedAlbum();
                }
                postOnAnimation(this);
            }
        };

        OriGramAlbumGrid(Context context) {
            super(context);
            setClipChildren(false);
        }

        boolean startAlbumDrag(OriGramAlbumTile tile) {
            if (!fingerDown || draggedTile != null || getChildCount() < 2) return false;
            dragFrom = indexOfChild(tile);
            if (dragFrom < 0) return false;
            dragTo = dragFrom;
            draggedTile = tile;
            childTouchCancelled = false;
            getLocationOnScreen(screenPosition);
            grabX = rawX - screenPosition[0] - tile.getLeft();
            grabY = rawY - screenPosition[1] - tile.getTop();
            requestDisallowInterceptTouchEvent(true);
            tile.setPressed(false);
            tile.setTranslationZ(dp(8));
            tile.animate().scaleX(1.05f).scaleY(1.05f).setDuration(120).start();
            OriGramMediaPickerSettings.tick(tile);
            android.view.ViewParent ancestor = getParent();
            while (ancestor != null && !(ancestor instanceof ScrollView)) {
                ancestor = ancestor.getParent();
            }
            dragScroll = ancestor instanceof ScrollView ? (ScrollView) ancestor : null;
            if (dragScroll != null) postOnAnimation(scrollDuringDrag);
            return true;
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            final int action = event.getActionMasked();
            rawX = event.getRawX();
            rawY = event.getRawY();
            if (action == MotionEvent.ACTION_DOWN) {
                if (draggedTile != null) finishAlbumDrag(false);
                fingerDown = true;
            }
            if (draggedTile != null) {
                // A long press originates in the tile. Cancel its click stream once,
                // then own the gesture until release, even outside the original tile.
                if (!childTouchCancelled) {
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    childTouchCancelled = true;
                    requestDisallowInterceptTouchEvent(true);
                }
                if (action == MotionEvent.ACTION_MOVE) {
                    moveDraggedAlbum();
                } else if (action == MotionEvent.ACTION_UP) {
                    moveDraggedAlbum();
                    finishAlbumDrag(true);
                } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                    finishAlbumDrag(false);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_POINTER_DOWN) fingerDown = false;
            return super.dispatchTouchEvent(event);
        }

        private void moveDraggedAlbum() {
            if (draggedTile == null || cellWidth <= 0 || cellHeight <= 0) return;
            getLocationOnScreen(screenPosition);
            final float x = rawX - screenPosition[0] - grabX;
            final float y = rawY - screenPosition[1] - grabY;
            draggedTile.setTranslationX(x - draggedTile.getLeft());
            draggedTile.setTranslationY(y - draggedTile.getTop());
            final int start = (getWidth() - COLUMNS * cellWidth - (COLUMNS - 1) * gap) / 2;
            final int column = Math.max(0, Math.min(COLUMNS - 1, Math.round((x - start) / (cellWidth + gap))));
            final int row = Math.max(0, Math.round((y - inset) / (cellHeight + gap)));
            final int next = Math.min(getChildCount() - 1, row * COLUMNS + column);
            if (next == dragTo) return;
            dragTo = next;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child == draggedTile) continue;
                int slot = i;
                if (dragFrom < dragTo && i > dragFrom && i <= dragTo) slot--;
                else if (dragFrom > dragTo && i >= dragTo && i < dragFrom) slot++;
                child.animate().translationX(start + slot % COLUMNS * (cellWidth + gap) - child.getLeft())
                        .translationY(inset + slot / COLUMNS * (cellHeight + gap) - child.getTop())
                        .setDuration(120).start();
            }
            OriGramMediaPickerSettings.tick(draggedTile);
        }

        private void finishAlbumDrag(boolean save) {
            if (draggedTile == null) return;
            final OriGramAlbumTile tile = draggedTile;
            draggedTile = null;
            fingerDown = false;
            childTouchCancelled = false;
            removeCallbacks(scrollDuringDrag);
            dragScroll = null;
            requestDisallowInterceptTouchEvent(false);
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                child.animate().cancel();
                child.setTranslationX(0);
                child.setTranslationY(0);
                child.setTranslationZ(0);
                child.setScaleX(1f);
                child.setScaleY(1f);
            }
            if (save && dragFrom != dragTo && dropDownAlbums != null
                    && dragFrom >= 0 && dragTo < dropDownAlbums.size()
                    && dropDownAlbums.get(dragFrom) == tile.album) {
                final ViewGroup.LayoutParams params = tile.getLayoutParams();
                dropDownAlbums.add(dragTo, dropDownAlbums.remove(dragFrom));
                removeViewAt(dragFrom);
                addView(tile, dragTo, params);
                OriGramMediaPickerSettings.saveAlbumOrder(dropDownAlbums);
                requestLayout();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            finishAlbumDrag(false);
            super.onDetachedFromWindow();
        }

        @Override
        public void updateColors() {
            for (int i = 0; i < getChildCount(); i++) {
                ((OriGramAlbumTile) getChildAt(i)).updateColors();
            }
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            final int mode = MeasureSpec.getMode(widthSpec);
            final int available = mode == MeasureSpec.UNSPECIFIED
                    ? Math.max(0, AndroidUtilities.displaySize.x - dp(32))
                    : MeasureSpec.getSize(widthSpec);
            final int width = mode == MeasureSpec.EXACTLY ? available : Math.min(dp(440), available);
            cellWidth = Math.max(0, (width - inset * 2 - gap * (COLUMNS - 1)) / COLUMNS);
            cellHeight = cellWidth + dp(43);
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(cellHeight, MeasureSpec.EXACTLY));
            }
            final int rows = (getChildCount() + COLUMNS - 1) / COLUMNS;
            final int height = inset * 2 + rows * cellHeight + Math.max(0, rows - 1) * gap;
            setMeasuredDimension(width, resolveSize(height, heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int start = (getWidth() - COLUMNS * cellWidth - (COLUMNS - 1) * gap) / 2;
            for (int i = 0; i < getChildCount(); i++) {
                final int column = i % COLUMNS;
                final int row = i / COLUMNS;
                final int x = start + column * (cellWidth + gap);
                final int y = inset + row * (cellHeight + gap);
                getChildAt(i).layout(x, y, x + cellWidth, y + cellHeight);
            }
        }
    }

    private final class OriGramAlbumTile extends ViewGroup implements Theme.Colorable {
        private final GalleryAlbum album;
        private final BackupImageView coverView;
        private final TextView nameView, countView;
        private final int coverRadius = dp(12);
        private final int selectionStroke = dp(3);
        private final Paint selectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        OriGramAlbumTile(Context context, GalleryAlbum album) {
            super(context);
            this.album = album;
            setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12), 0x00000000,
                    Theme.getColor(Theme.key_listSelector, resourcesProvider), 0xFF000000));
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(12));
                }
            });
            setClipToOutline(true);
            selectionPaint.setStyle(Paint.Style.STROKE);
            selectionPaint.setStrokeWidth(selectionStroke);
            coverView = new BackupImageView(context) {
                private final android.graphics.Path roundedCover = new android.graphics.Path();
                private final android.graphics.RectF roundedBounds = new android.graphics.RectF();

                @Override
                protected void onDraw(Canvas canvas) {
                    final int save = canvas.save();
                    roundedBounds.set(0, 0, getWidth(), getHeight());
                    roundedCover.reset();
                    roundedCover.addRoundRect(roundedBounds, coverRadius, coverRadius, android.graphics.Path.Direction.CW);
                    canvas.clipPath(roundedCover);
                    super.onDraw(canvas);
                    canvas.restoreToCount(save);
                    if (OriGramAlbumTile.this.isSelected() && getWidth() > selectionStroke && getHeight() > selectionStroke) {
                        final float half = selectionStroke / 2f;
                        final float radius = Math.max(0f, coverRadius - half);
                        canvas.drawRoundRect(half, half, getWidth() - half, getHeight() - half,
                                radius, radius, selectionPaint);
                    }
                }
            };
            coverView.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), coverRadius);
                }
            });
            coverView.setClipToOutline(true);
            coverView.setRoundRadius(coverRadius);
            coverView.setAspectFit(false);
            final Drawable icon = context.getResources().getDrawable(R.drawable.msg_media_gallery).mutate();
            icon.setColorFilter(new PorterDuffColorFilter(0x66FFFFFF, PorterDuff.Mode.MULTIPLY));
            final CombinedDrawable placeholder = new CombinedDrawable(Theme.createRoundRectDrawable(dp(12), 0xFF2E2E2F), icon);
            placeholder.setFullsize(false);
            placeholder.setIconSize(dp(26), dp(26));
            final MediaController.PhotoEntry cover = pickerPhotoPool().get(album.cover);
            if (cover != null && cover.thumbPath != null) {
                coverView.setImage(cover.thumbPath, "120_120", placeholder);
            } else if (cover != null && cover.path != null) {
                coverView.setImage((cover.isVideo ? "vthumb://" : "thumb://") + cover.imageId + ":" + cover.path,
                        "120_120", placeholder);
            } else {
                coverView.setImageDrawable(placeholder);
            }
            addView(coverView, new ViewGroup.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            nameView = new TextView(context);
            nameView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            nameView.setSingleLine(true);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            nameView.setGravity(Gravity.CENTER);
            nameView.setText(album.name);
            addView(nameView, new ViewGroup.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            countView = new TextView(context);
            countView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            countView.setSingleLine(true);
            countView.setGravity(Gravity.CENTER);
            countView.setText(Integer.toString(album.size()));
            addView(countView, new ViewGroup.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            setContentDescription(album.name + " " + LocaleController.formatPluralStringComma("Media", album.size()));
        }

        @Override
        public void updateColors() {
            final boolean selected = album.sameAlbum(selectedAlbumEntry);
            final int color = Theme.getColor(Theme.key_actionBarDefaultSubmenuItem, resourcesProvider);
            final int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider);
            nameView.setTextColor(selected ? accent : color);
            countView.setTextColor(Theme.multAlpha(color, .5f));
            selectionPaint.setColor(accent);
            setSelected(selected);
            coverView.invalidate();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            final int width = MeasureSpec.getSize(widthSpec);
            final int exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            final int square = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
            coverView.measure(exactWidth, square);
            nameView.measure(exactWidth, MeasureSpec.makeMeasureSpec(dp(20), MeasureSpec.EXACTLY));
            countView.measure(exactWidth, MeasureSpec.makeMeasureSpec(dp(17), MeasureSpec.EXACTLY));
            setMeasuredDimension(width, MeasureSpec.getSize(heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int width = getWidth();
            coverView.layout(0, 0, width, width);
            final int titleTop = width + dp(4);
            nameView.layout(0, titleTop, width, titleTop + dp(20));
            countView.layout(0, titleTop + dp(20), width, titleTop + dp(37));
        }
    }

    /** The album shown is the header's title; a tap on it lists the albums, growing out of it (see getHeaderSpec). */
    private void updateHeaderTitle(boolean animated) {
        parentAlert.invalidateHeaderSpec();
    }

    @NonNull
    @Override
    public ChatAttachAlert.HeaderSpec getHeaderSpec() {
        final ChatAttachAlert.HeaderSpec spec = super.getHeaderSpec();
        spec.title = dropDown != null ? dropDown.getText() : null;
        final boolean albums = dropDownAlbums != null && !dropDownAlbums.isEmpty();
        spec.titleClick = albums ? openAlbums : null;
        parentAlert.fillPhotoHeaderSpec(spec, false);
        return spec;
    }

    /** The thumb's track is expressed in grid-local coordinates after the sheet has moved. */
    void updateSheetFastScroll(AttachSheetMetrics metrics) {
        if (gridView == null || gridView.getFastScroll() == null) return;
        final RecyclerListView.FastScroll fastScroll = gridView.getFastScroll();
        final boolean unified = parentAlert.usesUnifiedMediaSheet(this);
        // Stretch at the first row shifts the grid independently of the
        // shared header and camera tile. Keep the upper edge fixed.
        final int overscrollMode = unified ? View.OVER_SCROLL_NEVER : View.OVER_SCROLL_IF_CONTENT_SCROLLS;
        if (gridView.getOverScrollMode() != overscrollMode) gridView.setOverScrollMode(overscrollMode);
        final int topOffset;
        final int bottomOffset;
        if (unified) {
            final float gridTop = getY() + gridView.getY();
            topOffset = Math.max(0, Math.round(metrics.topFadeBottom - gridTop));
            final float bottom = metrics.bottomPanel.isEmpty()
                    ? metrics.containerHeight - metrics.insetBottom : metrics.bottomFadeTop;
            bottomOffset = Math.max(0, Math.round(gridTop + gridView.getMeasuredHeight()
                    - gridView.getPaddingBottom() - bottom));
        } else {
            topOffset = Math.max(0, (int) (metrics.topFadeBottom - metrics.insetTop) + listAdditionalH
                    - parentAlert.getMediaSheetReserve(this));
            bottomOffset = 0;
        }
        if (unified) {
            if (fastScrollAlphaAnimator != null) {
                fastScrollAlphaAnimator.cancel();
                fastScrollAlphaAnimator = null;
            }
            final float viewport = Math.max(0f, gridView.getMeasuredHeight() - topOffset
                    - gridView.getPaddingBottom() - bottomOffset);
            final float room = Math.max(0f, Math.min(1f, (viewport - dp(54)) / dp(24)));
            // Both automatic fullscreen and locked height use the same timed
            // reveal. Fullscreen geometry only gates it during sheet movement.
            fastScroll.setThumbFollowsFloatingDate(false);
            final float reveal = getGalleryScrollThumbReveal(metrics);
            final float alpha = adapter != null && adapter.hasFastScrollContent() ? reveal * room : 0f;
            fastScroll.setExternalVisibilityProgress(alpha);
        } else {
            fastScroll.setThumbFollowsFloatingDate(false);
            fastScroll.setExternalVisibilityProgress(-1f);
        }
        // A pressed thumb owns its track until UP/CANCEL. Re-measuring it
        // during a jump changes the coordinates used by the same gesture.
        if (!fastScroll.isPressed() && (fastScroll.topOffset != topOffset || fastScroll.bottomOffset != bottomOffset)) {
            fastScroll.topOffset = topOffset;
            fastScroll.bottomOffset = bottomOffset;
            gridView.relayoutFastScroll();
            if (adapter != null && !fastScroll.isPressed()) {
                fastScroll.setIsVisible(adapter.fastScrollIsVisible(gridView));
                fastScroll.setProgress(adapter.getScrollProgress(gridView));
            }
        }
    }

    private int getFastScrollViewport(RecyclerListView list) {
        final RecyclerListView.FastScroll scroll = list.getFastScroll();
        return Math.max(0, list.getMeasuredHeight() - scroll.topOffset - list.getPaddingBottom() - scroll.bottomOffset);
    }

    private int getGalleryFastScrollFirstRowTop(RecyclerListView list) {
        final int top = parentAlert.getOriGramGalleryFastScrollFirstRowTop(this, listAdditionalH);
        return top == Integer.MAX_VALUE ? list.getFastScroll().topOffset : top;
    }

    private int getGalleryFastScrollContentViewport(RecyclerListView list) {
        // The track starts below the header; the content starts at the native
        // fullscreen row boundary. Use the same content origin in both maps.
        return Math.max(0, getFastScrollViewport(list) + list.getFastScroll().topOffset
                - getGalleryFastScrollFirstRowTop(list));
    }

    private float getGalleryScrollThumbReveal(AttachSheetMetrics metrics) {
        final boolean locked = parentAlert.hasManualMediaHeight(this) && !parentAlert.isGalleryHeightAutomatic(this);
        return galleryScrollThumbProgress * (locked ? 1f : parentAlert.galleryFullscreenProgress(metrics));
    }

    private ObjectAnimator fastScrollAlphaAnimator;
    private ValueAnimator galleryScrollThumbAnimator;
    private float galleryScrollThumbProgress;
    private float galleryScrollThumbTarget;
    private final Runnable hideGalleryScrollThumb = () -> {
        if (parentAlert.usesUnifiedMediaSheet(this)
                && gridView != null && gridView.getScrollState() == RecyclerView.SCROLL_STATE_IDLE
                && adapter != null && !adapter.isInFastScroll()) {
            animateGalleryScrollThumb(0f);
        }
    };

    private void showGalleryScrollThumb() {
        if (!parentAlert.usesUnifiedMediaSheet(this) || parentAlert.isDismissed()
                || parentAlert.getCurrentAttachLayout() != this || adapter == null
                || !adapter.hasFastScrollContent()) return;
        AndroidUtilities.cancelRunOnUIThread(hideGalleryScrollThumb);
        animateGalleryScrollThumb(1f);
        if (gridView.getScrollState() == RecyclerView.SCROLL_STATE_IDLE && !adapter.isInFastScroll()) {
            scheduleGalleryScrollThumbHide();
        }
    }

    private void scheduleGalleryScrollThumbHide() {
        AndroidUtilities.cancelRunOnUIThread(hideGalleryScrollThumb);
        if (parentAlert.usesUnifiedMediaSheet(this)
                && (galleryScrollThumbTarget > 0f || galleryScrollThumbProgress > 0f)) {
            AndroidUtilities.runOnUIThread(hideGalleryScrollThumb, 1100);
        }
    }

    private void animateGalleryScrollThumb(float target) {
        if (galleryScrollThumbTarget == target && (galleryScrollThumbAnimator != null
                || galleryScrollThumbProgress == target)) return;
        if (galleryScrollThumbAnimator != null) galleryScrollThumbAnimator.cancel();
        galleryScrollThumbTarget = target;
        final ValueAnimator animator = ValueAnimator.ofFloat(galleryScrollThumbProgress, target);
        galleryScrollThumbAnimator = animator;
        animator.setDuration(target > 0f ? 180 : 240);
        animator.setInterpolator(CubicBezierInterpolator.EASE_BOTH);
        animator.addUpdateListener(animation -> {
            galleryScrollThumbProgress = (Float) animation.getAnimatedValue();
            // The parent pre-draw applies opacity together with fresh track geometry.
            if (parentAlert.getContainerView() != null) parentAlert.getContainerView().invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (galleryScrollThumbAnimator == animator) galleryScrollThumbAnimator = null;
            }
        });
        animator.start();
    }

    private void resetGalleryScrollThumb() {
        if (gridView != null && gridView.getFastScroll() != null) gridView.getFastScroll().cancelInertia();
        AndroidUtilities.cancelRunOnUIThread(hideGalleryScrollThumb);
        if (galleryScrollThumbAnimator != null) {
            galleryScrollThumbAnimator.cancel();
            galleryScrollThumbAnimator = null;
        }
        galleryScrollThumbProgress = galleryScrollThumbTarget = 0f;
        if (gridView != null && gridView.getFastScroll() != null && parentAlert.usesUnifiedMediaSheet(this)) {
            gridView.getFastScroll().setExternalVisibilityProgress(0f);
        }
    }

    /**
     * Through {@link View#ALPHA}, not {@code animate()}: a view property animator sets the alpha past the fast
     * scroll's {@code setAlpha} (and its visibility alpha), its {@code getAlpha} stays 0 and the glass engine
     * takes its glass for hidden.
     */
    private void animateFastScrollAlpha(float alpha) {
        if (fastScrollAlphaAnimator != null) {
            fastScrollAlphaAnimator.cancel();
        }
        final RecyclerListView.FastScroll fastScroll = gridView.getFastScroll();
        if (alpha > 0) {
            // the list sets its visibility on a scroll before the sheet is pinned: set again once it is
            fastScroll.setIsVisible(adapter.fastScrollIsVisible(gridView));
        }
        fastScrollAlphaAnimator = ObjectAnimator.ofFloat(fastScroll, View.ALPHA, fastScroll.getAlpha(), alpha);
        fastScrollAlphaAnimator.setDuration(100);
        fastScrollAlphaAnimator.start();
    }

    private boolean processTouchEvent(MotionEvent event) {
        if (event == null) {
            return false;
        }
        if (!pressed && event.getActionMasked() == MotionEvent.ACTION_DOWN || event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
            zoomControlView.getHitRect(hitRect);
            if (zoomControlView.getTag() != null && hitRect.contains((int) event.getX(), (int) event.getY())) {
                return false;
            }
            if (!takingPhoto && !dragging) {
                if (event.getPointerCount() == 2) {
                    pinchStartDistance = (float) Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
                    zooming = true;
                } else {
                    maybeStartDraging = true;
                    lastY = event.getY();
                    zooming = false;
                }
                zoomWas = false;
                pressed = true;
            }
        } else if (pressed) {
            if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                if (zooming && event.getPointerCount() == 2 && !dragging) {
                    float newDistance = (float) Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
                    if (!zoomWas) {
                        if (Math.abs(newDistance - pinchStartDistance) >= AndroidUtilities.getPixelsInCM(0.4f, false)) {
                            pinchStartDistance = newDistance;
                            zoomWas = true;
                        }
                    } else {
                        if (cameraView != null) {
                            float diff = (newDistance - pinchStartDistance) / dp(100);
                            pinchStartDistance = newDistance;
                            cameraZoom += diff;
                            if (cameraZoom < 0.0f) {
                                cameraZoom = 0.0f;
                            } else if (cameraZoom > 1.0f) {
                                cameraZoom = 1.0f;
                            }
                            zoomControlView.setZoom(cameraZoom, false);
                            parentAlert.getSheetContainer().invalidate();
                            cameraView.setZoom(cameraZoom);
                            showZoomControls(true, true);
                        }
                    }
                } else {
                    float newY = event.getY();
                    float dy = (newY - lastY);
                    if (maybeStartDraging) {
                        if (Math.abs(dy) > AndroidUtilities.getPixelsInCM(0.4f, false)) {
                            maybeStartDraging = false;
                            dragging = true;
                            oriGramCameraRawY = cameraView != null ? cameraView.getTranslationY() : 0f;
                            oriGramCameraFollow.snap(oriGramCameraRawY);
                        }
                    } else if (dragging) {
                        if (cameraView != null) {
                            oriGramCameraRawY += dy;
                            oriGramCameraFollow.setTarget(oriGramCameraRawY);
                            lastY = newY;
                            zoomControlView.setTag(null);
                            if (zoomControlHideRunnable != null) {
                                AndroidUtilities.cancelRunOnUIThread(zoomControlHideRunnable);
                                zoomControlHideRunnable = null;
                            }
                            if (cameraPanel.getTag() == null) {
                                cameraPanel.setTag(1);
                                AnimatorSet animatorSet = new AnimatorSet();
                                animatorSet.playTogether(
                                    ObjectAnimator.ofFloat(cameraPanel, View.ALPHA, 0.0f),
                                    ObjectAnimator.ofFloat(zoomControlView, View.ALPHA, 0.0f),
                                    ObjectAnimator.ofFloat(counterTextView, View.ALPHA, 0.0f),
                                    ObjectAnimator.ofFloat(flashModeButton[0], View.ALPHA, 0.0f),
                                    ObjectAnimator.ofFloat(flashModeButton[1], View.ALPHA, 0.0f),
                                    ObjectAnimator.ofFloat(cameraPhotoRecyclerView, View.ALPHA, 0.0f));
                                animatorSet.setDuration(220);
                                animatorSet.setInterpolator(CubicBezierInterpolator.DEFAULT);
                                animatorSet.start();
                            }
                        }
                    }
                }
            } else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL || event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_POINTER_UP) {
                pressed = false;
                zooming = false;
                if (zooming) {
                    zooming = false;
                } else if (dragging) {
                    oriGramCameraFollow.stop();
                    dragging = false;
                    if (cameraView != null) {
                        if (event.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(oriGramCameraRawY) > cameraView.getMeasuredHeight() / 6.0f) {
                            closeCamera(true);
                        } else {
                            AnimatorSet animatorSet = new AnimatorSet();
                            animatorSet.playTogether(
                                ObjectAnimator.ofFloat(cameraView, View.TRANSLATION_Y, 0.0f),
                                ObjectAnimator.ofFloat(cameraPanel, View.ALPHA, 1.0f),
                                ObjectAnimator.ofFloat(counterTextView, View.ALPHA, 1.0f),
                                ObjectAnimator.ofFloat(flashModeButton[0], View.ALPHA, 1.0f),
                                ObjectAnimator.ofFloat(flashModeButton[1], View.ALPHA, 1.0f),
                                ObjectAnimator.ofFloat(cameraPhotoRecyclerView, View.ALPHA, 1.0f));
                            animatorSet.setDuration(250);
                            animatorSet.setInterpolator(interpolator);
                            animatorSet.start();
                            cameraPanel.setTag(null);
                        }
                    }
                } else if (cameraView != null && !zoomWas) {
                    cameraView.getLocationOnScreen(viewPosition);
                    float viewX = event.getRawX() - viewPosition[0];
                    float viewY = event.getRawY() - viewPosition[1];
                    cameraView.focusToPoint((int) viewX, (int) viewY);
                }
            }
        }
        return true;
    }

    private void resetRecordState() {
        if (parentAlert.destroyed) {
            return;
        }

        for (int a = 0; a < 2; a++) {
            flashModeButton[a].animate().alpha(1f).translationX(0).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
        }
        switchCameraButton.animate().alpha(1f).translationX(0).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
        tooltipTextView.animate().alpha(1f).setDuration(150).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
        AndroidUtilities.updateViewVisibilityAnimated(recordTime, false);

        AndroidUtilities.cancelRunOnUIThread(videoRecordRunnable);
        videoRecordRunnable = null;
        AndroidUtilities.unlockOrientation(AndroidUtilities.findActivity(getContext()));
    }

    protected void openPhotoViewer(MediaController.PhotoEntry entry, final boolean sameTakePictureOrientation, boolean external) {
        if (entry != null) {
            pickerCameraPhotos.add(entry);
            pickerSelectedPhotos.put(entry.imageId, entry);
            pickerSelectedPhotosOrder.add(entry.imageId);
            parentAlert.updateCountButton(0);
            adapter.notifyDataSetChanged();
            cameraAttachAdapter.notifyDataSetChanged();
        }
        if (entry != null && !external && pickerCameraPhotos.size() > 1) {
            updatePhotosCounter(false);
            if (cameraView != null) {
                zoomControlView.setZoom(0.0f, false);
                cameraZoom = 0.0f;
                cameraView.setZoom(0.0f);
                CameraController.getInstance().startPreview(cameraView.getCameraSessionObject());
            }
            return;
        }
        if (pickerCameraPhotos.isEmpty()) {
            return;
        }
        cancelTakingPhotos = true;

        BaseFragment fragment = parentAlert.baseFragment;
        if (fragment == null) {
            fragment = LaunchActivity.getLastFragment();
        }
        if (fragment == null) {
            return;
        }
        PhotoViewer.getInstance().setParentActivity(fragment.getParentActivity(), resourcesProvider);
        PhotoViewer.getInstance().setParentAlert(parentAlert);
        PhotoViewer.getInstance().setMaxSelectedPhotos(parentAlert.maxSelectedPhotos, parentAlert.allowOrder);

        ChatActivity chatActivity;
        int type;
        if (parentAlert.isPhotoPicker && parentAlert.isStickerMode) {
            type = PhotoViewer.SELECT_TYPE_STICKER;
            chatActivity = (ChatActivity) parentAlert.baseFragment;
        } else if (parentAlert.avatarPicker != 0) {
            type = PhotoViewer.SELECT_TYPE_AVATAR;
            chatActivity = null;
        } else if (parentAlert.articlePicker) {
            chatActivity = null;
            type = 2;
        } else if (parentAlert.baseFragment instanceof ChatActivity) {
            chatActivity = (ChatActivity) parentAlert.baseFragment;
            type = 2;
        } else {
            chatActivity = null;
            type = 5;
        }
        if (parentAlert.isPollAttach) {
            type = PhotoViewer.SELECT_TYPE_POLL_MEDIA;
            chatActivity = null;
        }

        List<Object> arrayList;
        int index;
        if (parentAlert.avatarPicker != 0 || parentAlert.isPollAttach) {
            arrayList = new ArrayList<>();
            arrayList.add(entry);
            index = 0;
        } else {
            arrayList = getAllPhotosArray();
            index = pickerCameraPhotos.size() - 1;
        }
        if (parentAlert.getAvatarFor() != null && entry != null) {
            parentAlert.getAvatarFor().isVideo = entry.isVideo;
        }
        PhotoViewer.getInstance().openPhotoForSelect(arrayList, index, type, false, new BasePhotoProvider() {

            @Override
            public void onOpen() {
                pauseCameraPreview();
            }

            @Override
            public void onClose() {
                resumeCameraPreview();
                onSelectedItemsCountChanged(getSelectedCount());
            }

            public void onEditModeChanged(boolean isEditMode) {
                onPhotoEditModeChanged(isEditMode);
            }

            @Override
            public ImageReceiver.BitmapHolder getThumbForPhoto(MessageObject messageObject, TLRPC.FileLocation fileLocation, int index) {
                return null;
            }

            @Override
            public boolean cancelButtonPressed() {
                if (cameraOpened && cameraView != null) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (cameraView != null && !parentAlert.isDismissed()) {
                            cameraView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN);
                        }
                    }, 1000);
                    zoomControlView.setZoom(0.0f, false);
                    cameraZoom = 0.0f;
                    cameraView.setZoom(0.0f);
                    CameraController.getInstance().startPreview(cameraView.getCameraSession());
                }
                if (cancelTakingPhotos && pickerCameraPhotos.size() == 1) {
                    for (int a = 0, size = pickerCameraPhotos.size(); a < size; a++) {
                        MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) pickerCameraPhotos.get(a);
                        new File(photoEntry.path).delete();
                        if (photoEntry.imagePath != null) {
                            new File(photoEntry.imagePath).delete();
                        }
                        if (photoEntry.thumbPath != null) {
                            new File(photoEntry.thumbPath).delete();
                        }
                    }
                    pickerCameraPhotos.clear();
                    pickerSelectedPhotosOrder.clear();
                    pickerSelectedPhotos.clear();
                    counterTextView.setVisibility(View.INVISIBLE);
                    cameraPhotoRecyclerView.setVisibility(View.GONE);
                    adapter.notifyDataSetChanged();
                    cameraAttachAdapter.notifyDataSetChanged();
                    parentAlert.updateCountButton(0);
                }
                return true;
            }

            @Override
            public void needAddMorePhotos() {
                cancelTakingPhotos = false;
                if (isPickerMediaFromExternalCamera()) {
                    parentAlert.delegate.didPressedButton(0, true, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, 0);
                    return;
                }
                if (!cameraOpened) {
                    openCamera(false);
                }
                counterTextView.setVisibility(View.VISIBLE);
                cameraPhotoRecyclerView.setVisibility(View.VISIBLE);
                counterTextView.setAlpha(1.0f);
                updatePhotosCounter(false);
            }

            @Override
            public void sendButtonPressed(int index, VideoEditedInfo videoEditedInfo, boolean notify, int scheduleDate, int scheduleRepeatPeriod, boolean forceDocument) {
                if (pickerCameraPhotos.isEmpty() || parentAlert.destroyed) {
                    return;
                }
                if (videoEditedInfo != null && index >= 0 && index < pickerCameraPhotos.size()) {
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) pickerCameraPhotos.get(index);
                    photoEntry.editedInfo = videoEditedInfo;
                }
                if (!(parentAlert.baseFragment instanceof ChatActivity) || !((ChatActivity) parentAlert.baseFragment).isSecretChat()) {
                    for (int a = 0, size = pickerCameraPhotos.size(); a < size; a++) {
                        MediaController.PhotoEntry entry = (MediaController.PhotoEntry) pickerCameraPhotos.get(a);
                        if (entry.ttl > 0) {
                            continue;
                        }
                        AndroidUtilities.addMediaToGallery(entry.path);
                    }
                }
                parentAlert.applyCaption();
                if (PhotoViewer.getInstance() != null) {
                    PhotoViewer.getInstance().closePhotoAfterSelect = false;
                    PhotoViewer.getInstance().doneButtonPressed = false;
                }
                final java.util.function.LongConsumer finishCapture = payStars -> {
                    if (PhotoViewer.getInstance() != null) {
                        PhotoViewer.getInstance().closePhotoAfterSelect = false;
                        PhotoViewer.getInstance().doneButtonPressed = false;
                    }
                    parentAlert.sent = true;
                    if (parentAlert != null) {
                        parentAlert.setButtonPressed(true);
                    }
                    closeCamera(false);
                    parentAlert.delegate.didPressedButton(forceDocument ? 4 : 8, true, notify, scheduleDate, 0, 0, parentAlert.isCaptionAbove(), forceDocument, payStars);
                    pickerCameraPhotos.clear();
                    pickerSelectedPhotosOrder.clear();
                    pickerSelectedPhotos.clear();
                    adapter.notifyDataSetChanged();
                    cameraAttachAdapter.notifyDataSetChanged();
                    parentAlert.dismiss(true);
                    if (PhotoViewer.getInstance() != null) {
                        PhotoViewer.getInstance().closePhoto(PhotoViewer.getInstance().closePhotoAfterSelectWithAnimation, false);
                        PhotoViewer.getInstance().doneButtonPressed = true;
                    }
                };
                if (parentAlert.articlePicker) {
                    finishCapture.accept(0L);
                } else {
                    AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), getSelectedCount() + parentAlert.getAdditionalMessagesCount(), payStars -> finishCapture.accept(payStars));
                }
            }

            @Override
            public boolean scaleToFill() {
                if (parentAlert.destroyed) {
                    return false;
                }
                int locked = Settings.System.getInt(getContext().getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                return sameTakePictureOrientation || locked == 1;
            }

            @Override
            public void willHidePhotoViewer() {
                int count = gridView.getChildCount();
                for (int a = 0; a < count; a++) {
                    View view = gridView.getChildAt(a);
                    if (view instanceof PhotoAttachPhotoCell) {
                        PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                        cell.showImage();
                        cell.showCheck(true);
                    }
                }
            }

            @Override
            public boolean canScrollAway() {
                return false;
            }

            @Override
            public boolean canCaptureMorePhotos() {
                return parentAlert.maxSelectedPhotos != 1;
            }

            @Override
            public boolean allowCaption() {
                return !parentAlert.isPhotoPicker && !parentAlert.articlePicker && !parentAlert.isPollAttach;
            }
        }, chatActivity);
        PhotoViewer.getInstance().setAvatarFor(parentAlert.getAvatarFor());
        if (parentAlert.isStickerMode) {
            PhotoViewer.getInstance().enableStickerMode(null, null, false, parentAlert.customStickerHandler);
            PhotoViewer.getInstance().prepareSegmentImage();
        }
    }

    private void showZoomControls(boolean show, boolean animated) {
        if (zoomControlView.getTag() != null && show || zoomControlView.getTag() == null && !show) {
            if (show) {
                if (zoomControlHideRunnable != null) {
                    AndroidUtilities.cancelRunOnUIThread(zoomControlHideRunnable);
                }
                AndroidUtilities.runOnUIThread(zoomControlHideRunnable = () -> {
                    showZoomControls(false, true);
                    zoomControlHideRunnable = null;
                }, 2000);
            }
            return;
        }
        if (zoomControlAnimation != null) {
            zoomControlAnimation.cancel();
        }
        zoomControlView.setTag(show ? 1 : null);
        zoomControlAnimation = new AnimatorSet();
        zoomControlAnimation.setDuration(180);
        zoomControlAnimation.playTogether(ObjectAnimator.ofFloat(zoomControlView, View.ALPHA, show ? 1.0f : 0.0f));
        zoomControlAnimation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                zoomControlAnimation = null;
            }
        });
        zoomControlAnimation.start();
        if (show) {
            AndroidUtilities.runOnUIThread(zoomControlHideRunnable = () -> {
                showZoomControls(false, true);
                zoomControlHideRunnable = null;
            }, 2000);
        }
    }

    protected void updatePhotosCounter(boolean added) {
        if (counterTextView == null || parentAlert.avatarPicker != 0 || parentAlert.storyMediaPicker || parentAlert.isPollAttach) {
            return;
        }
        boolean hasVideo = false;
        boolean hasPhotos = false;
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
            if (photoEntry.isVideo) {
                hasVideo = true;
            } else {
                hasPhotos = true;
            }
            if (hasVideo && hasPhotos) {
                break;
            }
        }
        int newSelectedCount = Math.max(1, pickerSelectedPhotos.size());
        if (hasVideo && hasPhotos) {
            counterTextView.setText(LocaleController.formatPluralString("Media", pickerSelectedPhotos.size()).toUpperCase());
            if (newSelectedCount != currentSelectedCount || added) {
                parentAlert.selectedTextView.setText(LocaleController.formatPluralString("MediaSelected", newSelectedCount));
            }
        } else if (hasVideo) {
            counterTextView.setText(LocaleController.formatPluralString("Videos", pickerSelectedPhotos.size()).toUpperCase());
            if (newSelectedCount != currentSelectedCount || added) {
                parentAlert.selectedTextView.setText(LocaleController.formatPluralString("VideosSelected", newSelectedCount));
            }
        } else {
            counterTextView.setText(LocaleController.formatPluralString("Photos", pickerSelectedPhotos.size()).toUpperCase());
            if (newSelectedCount != currentSelectedCount || added) {
                parentAlert.selectedTextView.setText(LocaleController.formatPluralString("PhotosSelected", newSelectedCount));
            }
        }
        parentAlert.setCanOpenPreview(newSelectedCount > 1);
        currentSelectedCount = newSelectedCount;
    }

    private PhotoAttachPhotoCell getCellForIndex(int index) {
        int count = gridView.getChildCount();
        for (int a = 0; a < count; a++) {
            View view = gridView.getChildAt(a);
            if (view.getTop() >= gridView.getMeasuredHeight() - parentAlert.getClipLayoutBottom()) {
                continue;
            }
            if (view instanceof PhotoAttachPhotoCell) {
                PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                if (cell.getImageView().getTag() != null && (Integer) cell.getImageView().getTag() == index) {
                    return cell;
                }
            }
        }
        return null;
    }

    private void setCameraFlashModeIcon(ImageView imageView, String mode) {
        switch (mode) {
            case Camera.Parameters.FLASH_MODE_OFF:
                imageView.setImageResource(R.drawable.flash_off);
                imageView.setContentDescription(LocaleController.getString(R.string.AccDescrCameraFlashOff));
                break;
            case Camera.Parameters.FLASH_MODE_ON:
                imageView.setImageResource(R.drawable.flash_on);
                imageView.setContentDescription(LocaleController.getString(R.string.AccDescrCameraFlashOn));
                break;
            case Camera.Parameters.FLASH_MODE_AUTO:
                imageView.setImageResource(R.drawable.flash_auto);
                imageView.setContentDescription(LocaleController.getString(R.string.AccDescrCameraFlashAuto));
                break;
        }
    }

    public void checkCamera(boolean request) {
        if (parentAlert.destroyed || !needCamera || hasHeaderCamera() && !openCameraWhenReady && !cameraOpened) {
            return;
        }
        boolean old = deviceHasGoodCamera;
        boolean old2 = noCameraPermissions;
        BaseFragment fragment = parentAlert.baseFragment;
        if (fragment == null) {
            fragment = LaunchActivity.getLastFragment();
        }
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        if (!SharedConfig.inappCamera) {
            deviceHasGoodCamera = false;
        } else {
            if (Build.VERSION.SDK_INT >= 23) {
                if (noCameraPermissions = (fragment.getParentActivity().checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)) {
                    if (request) {
                        try {
                            parentAlert.baseFragment.getParentActivity().requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.READ_EXTERNAL_STORAGE}, 17);
                        } catch (Exception ignore) {

                        }
                    }
                    deviceHasGoodCamera = false;
                } else {
                    if (request || SharedConfig.hasCameraCache) {
                        CameraController.getInstance().initCamera(null);
                    }
                    deviceHasGoodCamera = CameraController.getInstance().isCameraInitied();
                }
            } else {
                if (request || SharedConfig.hasCameraCache) {
                    CameraController.getInstance().initCamera(null);
                }
                deviceHasGoodCamera = CameraController.getInstance().isCameraInitied();
            }
        }
        if ((old != deviceHasGoodCamera || old2 != noCameraPermissions) && adapter != null) {
            adapter.notifyDataSetChanged();
        }
        if (!parentAlert.destroyed && parentAlert.isShowing() && deviceHasGoodCamera && (hasHeaderCamera() || parentAlert.getBackDrawable().getAlpha() != 0) && !cameraOpened) {
            if (hasHeaderCamera() && openCameraWhenReady) {
                openPendingCamera();
            } else if (offscreenCameraPolicy()) {
                updateCameraPreviewVisibility();
            } else {
                showCamera();
            }
        }
    }

    boolean cameraExpanded;
    private void openCamera(boolean animated) {
        if (cameraView == null || cameraInitAnimation != null || parentAlert.isDismissed()) {
            return;
        }
        cameraView.initTexture();
        awaitingHeaderCameraFrame = hasHeaderCamera() && !cameraView.isInited();
        AndroidUtilities.cancelRunOnUIThread(headerCameraFrameTimeout);
        if (awaitingHeaderCameraFrame) {
            animated = false;
            AndroidUtilities.runOnUIThread(headerCameraFrameTimeout, 10000);
        }
        if (shouldLoadAllMedia()) {
            tooltipTextView.setVisibility(VISIBLE);
        } else {
            tooltipTextView.setVisibility(GONE);
        }
        if (pickerCameraPhotos.isEmpty()) {
            counterTextView.setVisibility(View.INVISIBLE);
            cameraPhotoRecyclerView.setVisibility(View.GONE);
        } else {
            counterTextView.setVisibility(View.VISIBLE);
            cameraPhotoRecyclerView.setVisibility(View.VISIBLE);
        }
        if (parentAlert.getCommentView().isKeyboardVisible() && isFocusable()) {
            parentAlert.getCommentView().closeKeyboard();
        }
        zoomControlView.setVisibility(View.VISIBLE);
        zoomControlView.setAlpha(0.0f);
        cameraPanel.setVisibility(View.VISIBLE);
        cameraPanel.setTag(null);
        animateCameraValues[0] = 0;
        animateCameraValues[1] = itemSize;
        animateCameraValues[2] = itemSize * 2 + gridSpacing.getGap();
        additionCloseCameraY = 0;
        cameraExpanded = true;
        if (cameraView != null) {
            cameraView.setFpsLimit(-1);
        }
        parentAlert.hideSoftInput(this);
        AndroidUtilities.setLightNavigationBar(parentAlert, false);
        setAlertKeepScreenOn(true);
        if (animated) {
            setCameraOpenProgress(0);
            cameraAnimationInProgress = true;
            if (gridView != null) {
                gridView.invalidate();
            }
            notificationsLocker.lock();
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(this, "cameraOpenProgress", 0.0f, 1.0f));
            animators.add(ObjectAnimator.ofFloat(cameraPanel, View.ALPHA, 1.0f));
            animators.add(ObjectAnimator.ofFloat(counterTextView, View.ALPHA, 1.0f));
            animators.add(ObjectAnimator.ofFloat(cameraPhotoRecyclerView, View.ALPHA, 1.0f));
            for (int a = 0; a < 2; a++) {
                if (flashModeButton[a].getVisibility() == View.VISIBLE) {
                    animators.add(ObjectAnimator.ofFloat(flashModeButton[a], View.ALPHA, 1.0f));
                    break;
                }
            }
            AnimatorSet animatorSet = new AnimatorSet();
            animatorSet.playTogether(animators);
            animatorSet.setDuration(350);
            animatorSet.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animatorSet.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animator) {
                    notificationsLocker.unlock();
                    cameraAnimationInProgress = false;
                    if (cameraView != null) {
                        cameraView.invalidateOutline();
                        cameraView.invalidate();
                    }
                    if (cameraOpened) {
                        parentAlert.delegate.onCameraOpened();
                    }
                    if (cameraView != null) {
                        cameraView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN);
                    }
                    if (gridView != null) {
                        gridView.invalidate();
                    }
                }
            });
            animatorSet.start();
        } else {
            setCameraOpenProgress(1.0f);
            final float controlsAlpha = awaitingHeaderCameraFrame ? 0f : 1f;
            cameraPanel.setAlpha(controlsAlpha);
            counterTextView.setAlpha(controlsAlpha);
            cameraPhotoRecyclerView.setAlpha(controlsAlpha);
            if (awaitingHeaderCameraFrame) {
                cameraPanel.setVisibility(View.INVISIBLE);
                counterTextView.setVisibility(View.INVISIBLE);
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    cameraPhotoRecyclerView.setVisibility(View.INVISIBLE);
                }
            }
            for (int a = 0; a < 2; a++) {
                if (flashModeButton[a].getVisibility() == View.VISIBLE) {
                    flashModeButton[a].setAlpha(controlsAlpha);
                    break;
                }
            }
            parentAlert.delegate.onCameraOpened();
            if (cameraView != null) {
                cameraView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN);
            }
        }
        cameraOpened = true;
        OriGramSnowEngine.setCameraActive(this, true);
        if (cameraViewItemDecoration != null) {
            cameraViewItemDecoration.forgetCameraGlassFrame();
        }
        if (cameraView != null) {
            cameraView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        gridView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        gridView.invalidate();

        if (!LiteMode.isEnabled(LiteMode.FLAGS_CHAT) && cameraView != null && cameraView.isInited()) {
            cameraView.showTexture(true, animated);
        }
    }

    private GalleryAlbum galleryAlbum(GallerySnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }
        return shouldLoadAllMedia() ? snapshot.allMedia : snapshot.allPhotos;
    }

    /** Holds the layout weakly, as the NotificationCenter observer it replaces did: the store outlives alerts. */
    private static final class GalleryListener implements GalleryStore.Listener {
        private final WeakReference<ChatAttachAlertPhotoLayout> layout;

        GalleryListener(ChatAttachAlertPhotoLayout layout) {
            this.layout = new WeakReference<>(layout);
        }

        @Override
        public void onGalleryUpdate(GallerySnapshot previous, GallerySnapshot current, Object prepared, int[] guids) {
            final ChatAttachAlertPhotoLayout l = layout.get();
            if (l == null) {
                GalleryStore.getInstance().removeListener(this);
                return;
            }
            l.onGalleryUpdate(current);
        }
    }

    private void onGalleryUpdate(GallerySnapshot current) {
        if (adapter == null) {
            return;
        }
        if (current == gallery && pendingGallery == null) {
            return;
        }
        pendingGallery = current;
        AndroidUtilities.cancelRunOnUIThread(pendingGalleryRunnable);
        applyPendingGallery();
    }

    private void applyPendingGallery() {
        if (pendingGallery == null) {
            return;
        }
        if (PhotoViewer.getInstance().isVisible() && !MediaController.forceBroadcastNewPhotos) {
            // the open viewer indexes the photo list it was given: the grid follows once it closes
            AndroidUtilities.runOnUIThread(pendingGalleryRunnable, 500);
            return;
        }
        final GallerySnapshot current = pendingGallery;
        pendingGallery = null;
        applyGallery(current);
    }

    /** More inserted and removed rows than this: the grid is rebound as a whole instead of animating each change. */
    private static final int GALLERY_DIFF_LIMIT = 300;

    private void applyGallery(GallerySnapshot current) {
        if (gridView.getFastScroll() != null) gridView.getFastScroll().cancelInertia();
        clearGalleryPrefetch();
        scheduleGalleryPrefetch(0);
        final GalleryAlbum oldSelected = selectedAlbumEntry;
        final boolean selectedWasGallery = selectedAlbumEntry == galleryAlbumEntry;
        final Object[] oldKeys = adapter.itemKeys();
        // The grid's scroll is also the height of the sheet: nothing on screen may move when rows change.
        // The first visible cell stays at its offset. Scrolled into the album, that is the same photo; at
        // the top (camera, first row) it is the same position, so the sheet stays and a new photo shows first.
        int anchorPosition = RecyclerView.NO_POSITION;
        GalleryItem anchorItem = null;
        int anchorOffset = 0;
        // In the unified picker the opening spacer and translated grid are
        // visible outside RecyclerView's padded viewport. Its first *visible*
        // position may skip row zero even while row zero drives the sheet edge.
        // Preserve the actual first attached row in that case.
        final View firstAttached = parentAlert.usesUnifiedMediaSheet(this) && gridView.getChildCount() > 0
                ? gridView.getChildAt(0) : null;
        final int attachedPosition = firstAttached != null
                ? gridView.getChildAdapterPosition(firstAttached) : RecyclerView.NO_POSITION;
        final int firstVisible = attachedPosition != RecyclerView.NO_POSITION
                ? attachedPosition : layoutManager.findFirstVisibleItemPosition();
        final View firstView = attachedPosition != RecyclerView.NO_POSITION
                ? firstAttached : firstVisible != RecyclerView.NO_POSITION ? layoutManager.findViewByPosition(firstVisible) : null;
        if (firstView != null && firstVisible != RecyclerView.NO_POSITION) {
            anchorPosition = firstVisible;
            anchorOffset = layoutManager.getDecoratedTop(firstView) - gridView.getPaddingTop();
            if (firstVisible > 0 && firstVisible < oldKeys.length && oldKeys[firstVisible] instanceof GalleryItem
                && selectedAlbumEntry != null && selectedAlbumEntry.items.length > 0 && oldKeys[firstVisible] != selectedAlbumEntry.items[0]) {
                anchorItem = (GalleryItem) oldKeys[firstVisible];
            }
        }

        gallery = current;
        // selected rows that were deleted stay selected, as they always did; entries of changed rows follow them
        pickerPhotoPool().sync(current, entry -> pickerSelectedPhotos.containsValue(entry));
        galleryAlbumEntry = galleryAlbum(current);
        if (selectedAlbumEntry == null || selectedWasGallery || parentAlert != null && parentAlert.isStickerMode) {
            selectedAlbumEntry = galleryAlbumEntry;
        } else {
            final GalleryAlbum same = current.findAlbum(selectedAlbumEntry);
            selectedAlbumEntry = same != null ? same : galleryAlbumEntry;
            if (same == null) {
                dropDown.setText(LocaleController.getString(R.string.ChatGallery));
            }
        }
        loading = false;
        progressView.showTextView();

        final boolean sameAlbum = oldSelected != null && selectedAlbumEntry != null && oldSelected.sameAlbum(selectedAlbumEntry);
        // the diff keeps cells in place on screen; a layout that is not shown is simply rebound, as its
        // RecyclerView may not have seen the last state the keys come from
        final boolean shown = gridView.isAttachedToWindow() && parentAlert.isShowing() && parentAlert.getCurrentAttachLayout() == this;
        final GalleryDiff albumDiff = sameAlbum && shown ? GalleryDiff.compute(oldSelected.items, selectedAlbumEntry.items) : null;
        final Object[] newKeys = adapter.itemKeys();
        if (albumDiff != null && albumDiff.removed + albumDiff.inserted <= GALLERY_DIFF_LIMIT) {
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldKeys.length;
                }

                @Override
                public int getNewListSize() {
                    return newKeys.length;
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    final Object a = oldKeys[oldItemPosition], b = newKeys[newItemPosition];
                    if (a instanceof GalleryItem && b instanceof GalleryItem) {
                        return ((GalleryItem) a).sameRow((GalleryItem) b);
                    }
                    return a == b || a instanceof Integer && a.equals(b);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    final Object a = oldKeys[oldItemPosition], b = newKeys[newItemPosition];
                    return a == b || a instanceof Integer && a.equals(b);
                }
            }, false).dispatchUpdatesTo(adapter);
            // cells keep their place but not their bindings: each cell holds its index in its tags (the viewer,
            // checks and order numbers look cells up by it) and the last-cell flag; the grid has no item
            // animator, so this rebind of the visible cells does not flash
            adapter.notifyItemRangeChanged(0, adapter.getItemCount());
        } else {
            adapter.notifyDataSetChanged();
        }
        // a zoom keeps the row under the fingers in place itself (see GridZoomController)
        if (anchorPosition != RecyclerView.NO_POSITION && sameAlbum && shown && !isZooming()) {
            int position = anchorPosition;
            if (anchorItem != null) {
                for (int p = 0; p < newKeys.length; p++) {
                    if (newKeys[p] instanceof GalleryItem && ((GalleryItem) newKeys[p]).sameRow(anchorItem)) {
                        position = p;
                        break;
                    }
                }
            }
            if (position < newKeys.length) {
                layoutManager.scrollToPositionWithOffset(position, anchorOffset);
            }
        }
        cameraAttachAdapter.notifyDataSetChanged();
        updateAlbumsDropDown();
    }

    /** Explicit shortcut only: select one cached photo in the normal gallery, never send it. */
    public void selectOriGramLatestPhoto() {
        if (!mediaEnabled || !photoEnabled || noGalleryPermissions || isNoGalleryPermissions()
                || parentAlert.avatarPicker != 0 || parentAlert.isPollAttach || parentAlert.articlePicker
                || parentAlert.maxSelectedPhotos == 0 || maxCount() < 1
                || !pickerSelectedPhotos.isEmpty() || !pickerCameraPhotos.isEmpty()
                || selectedAlbumEntry != galleryAlbumEntry || gallery == null || gallery.photos.length == 0
                || !parentAlert.isShowing() || parentAlert.getCurrentAttachLayout() != this) return;
        MediaController.PhotoEntry photo = pickerPhotoPool().get(gallery.photos[0]);
        if (photo == null || photo.isVideo || checkSendMediaEnabled(photo)) return;
        addToSelectedPhotos(photo, -1);
        updateCheckedPhotos();
        parentAlert.updateCountButton(1);
    }

    public void loadGalleryPhotos() {
        if (GalleryStore.getInstance().snapshot() == null) {
            MediaController.loadGalleryPhotosAlbums(0);
        }
    }

    public void setIncludeVideosInGallery(boolean includeVideosInGallery) {
        this.includeVideosInGallery = includeVideosInGallery;
    }

    private boolean shouldLoadAllMedia() {
        return includeVideosInGallery || !parentAlert.isPhotoPicker && (parentAlert.baseFragment instanceof ChatActivity || parentAlert.storyMediaPicker || parentAlert.avatarPicker == 2);
    }

    public void showCamera() {
        if (parentAlert.paused || !mediaEnabled || !CameraView.isCameraAllowed()
                || hasHeaderCamera() && !cameraOpened && !openCameraWhenReady) {
            return;
        }
        if (offscreenCameraPolicy() && !cameraOpened
                && (!cameraPreviewCanRun() || !isCameraTileVisible() && !openCameraWhenReady)) return;
        if (cameraView == null) {
            final boolean lazy = !LiteMode.isEnabled(LiteMode.FLAGS_CHAT);
            cameraView = new CameraViewInternal(getContext(), isCameraFrontfaceBeforeEnteringEditMode != null ? isCameraFrontfaceBeforeEnteringEditMode : parentAlert.openWithFrontFaceCamera, lazy);
            //if (lazy) {
            //    cameraView.setThumbDrawable(cameraViewItemDecoration.placeholderDrawable);
            //}
            cameraView.setRecordFile(AndroidUtilities.generateVideoPath(parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).isSecretChat()));
            cameraView.setFocusable(true);
            cameraView.setFpsLimit(30);
            cameraView.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int maxY = (int) Math.min(parentAlert.getCommentTextViewTop() - (parentAlert.mentionContainer != null ? parentAlert.mentionContainer.clipBottom() + dp(RADIUS) : 0) + parentAlert.getContainerView().getTranslationY() - view.getTranslationY(), view.getMeasuredHeight());
                    if (cameraOpened) {
                        maxY = view.getMeasuredHeight();
                    } else if (cameraAnimationInProgress) {
                        maxY = AndroidUtilities.lerp(maxY, view.getMeasuredHeight(), cameraOpenProgress);
                    }
                    if (cameraAnimationInProgress) {
                        AndroidUtilities.rectTmp.set(animationClipLeft + cameraViewOffsetX * (1f - cameraOpenProgress), Math.max(animationClipTop, getCameraFadeClipTop(view)), animationClipRight, Math.min(animationClipBottom, getCameraFadeClipBottom(view)));
                        outline.setRect((int) AndroidUtilities.rectTmp.left, (int) AndroidUtilities.rectTmp.top, (int) AndroidUtilities.rectTmp.right, Math.min(maxY, (int) AndroidUtilities.rectTmp.bottom));
                    } else if (!cameraAnimationInProgress && !cameraOpened) {
                        int rad = dp(RADIUS);
                        outline.setRoundRect((int) cameraViewOffsetX, (int) cameraViewOffsetY, view.getMeasuredWidth() + rad, Math.min(maxY, view.getMeasuredHeight()) + rad, rad);
                    } else {
                        outline.setRect(0, 0, view.getMeasuredWidth(), Math.min(maxY, view.getMeasuredHeight()));
                    }
                }
            });
            cameraView.setClipToOutline(true);
            cameraView.setContentDescription(LocaleController.getString(R.string.AccDescrInstantCamera));
            // right above the sheet
            final ViewGroup root = parentAlert.getContainer();
            root.addView(cameraView, root.indexOfChild(parentAlert.getSheetContainer()) + 1, new FrameLayout.LayoutParams(itemSize, itemSize));
            final CameraViewInternal initializingView = cameraView;
            cameraView.setDelegate(new CameraView.CameraViewDelegate() {
                @Override
                public void onCameraInit() {
                    if (cameraView != initializingView || cameraView.getCameraSession() == null) {
                        // the camera was released (another tab) before it finished opening
                        return;
                    }
                    String current = cameraView.getCameraSession().getCurrentFlashMode();
                    String next = cameraView.getCameraSession().getNextFlashMode();
                    if (current == null || next == null || current.equals(next)) {
                        for (int a = 0; a < 2; a++) {
                            flashModeButton[a].setVisibility(View.INVISIBLE);
                            flashModeButton[a].setAlpha(0.0f);
                            flashModeButton[a].setTranslationY(0.0f);
                        }
                    } else {
                        setCameraFlashModeIcon(flashModeButton[0], cameraView.getCameraSession().getCurrentFlashMode());
                        for (int a = 0; a < 2; a++) {
                            flashModeButton[a].setVisibility(a == 0 ? View.VISIBLE : View.INVISIBLE);
                            flashModeButton[a].setAlpha(a == 0 && cameraOpened ? 1.0f : 0.0f);
                            flashModeButton[a].setTranslationY(0.0f);
                        }
                    }
                    switchCameraButton.setImageResource(cameraView.isFrontface() ? R.drawable.camera_revert1 : R.drawable.camera_revert2);
                    switchCameraButton.setVisibility(cameraView.hasFrontFaceCamera() ? View.VISIBLE : View.INVISIBLE);
                    if (!cameraOpened && !hasHeaderCamera()) {
                        cameraInitAnimation = new AnimatorSet();
                        cameraInitAnimation.playTogether(
                            ObjectAnimator.ofFloat(cameraView, View.ALPHA, 0.0f, 1.0f)
                        );
                        cameraInitAnimation.setDuration(180);
                        cameraInitAnimation.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                if (animation.equals(cameraInitAnimation)) {
                                    canSaveCameraPreview = true;
                                    cameraInitAnimation = null;
                                    openPendingCamera();
                                }
                            }

                            @Override
                            public void onAnimationCancel(Animator animation) {
                                cameraInitAnimation = null;
                            }
                        });
                        cameraInitAnimation.start();
                    }
                    if (afterCameraInitRunnable != null) {
                        afterCameraInitRunnable.run();
                    }
                    if (openCameraWhenReady) AndroidUtilities.runOnUIThread(ChatAttachAlertPhotoLayout.this::openPendingCamera);
                    // CameraView marks isInited only after returning from this delegate.
                    if (awaitingHeaderCameraFrame) {
                        AndroidUtilities.runOnUIThread(() -> revealHeaderCameraControls(initializingView));
                    }
                }
            });

            cameraView.setAlpha(mediaEnabled ? 1.0f : 0.2f);
            cameraView.setEnabled(mediaEnabled);
            if (openCameraWhenReady) cameraView.initTexture();
            if (isHidden) {
                cameraView.setVisibility(GONE);

            }
            if (!cameraOpened && !hasHeaderCamera()) {
                checkCameraViewPosition();
            }
            if (gridView != null) {
                gridView.invalidate();
            }
            invalidate();
        }
        if (zoomControlView != null) {
            zoomControlView.setZoom(0.0f, false);
            cameraZoom = 0.0f;
        }
        if (!cameraOpened) {
            if (hasHeaderCamera() && openCameraWhenReady) {
                openPendingCamera();
            } else {
                cameraView.setTranslationX(cameraViewLocation[0]);
                // cameraView.setTranslationY(cameraViewLocation[1]);
            }
        }
    }

    public void hideCamera(boolean async) {
        cancelHeaderCameraFrameWait();
        oriGramCameraFollow.stop();
        cancelCameraVisibilityWork();
        AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
        openCameraWhenReady = false;
        if (cameraView == null) {
            return;
        }
        if (!hasHeaderCamera()) {
            saveLastCameraBitmap();
            cameraViewItemDecoration.updateBitmap();
        }
        cameraViewItemDecoration.releaseCameraGlassFrames();
        final CameraViewInternal view = cameraView;
        if (hasHeaderCamera()) view.setVisibility(INVISIBLE);
        // its late callbacks (the camera may still be opening) are not about the shown camera any more
        view.setDelegate(null);
        view.destroy(async, null);
        if (cameraInitAnimation != null) {
            cameraInitAnimation.cancel();
            cameraInitAnimation = null;
        }
        // forgotten at once, so that a camera shown again within the delay is a new view; the destroyed one is removed later
        cameraView = null;
        AndroidUtilities.runOnUIThread(() -> parentAlert.getContainer().removeView(view), 300);
        canSaveCameraPreview = false;
    }

    private void saveLastCameraBitmap() {
        if (!canSaveCameraPreview) {
            return;
        }
        try {
            TextureView textureView = cameraView.getTextureView();
            Bitmap bitmap = textureView.getBitmap();
            if (bitmap != null) {
                Bitmap newBitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), cameraView.getMatrix(), true);
                bitmap.recycle();
                bitmap = newBitmap;
                Bitmap lastBitmap = Bitmap.createScaledBitmap(bitmap, 80, (int) (bitmap.getHeight() / (bitmap.getWidth() / 80.0f)), true);
                if (lastBitmap != null) {
                    if (lastBitmap != bitmap) {
                        bitmap.recycle();
                    }
                    Utilities.blurBitmap(lastBitmap, 7);
                    File file = new File(ApplicationLoader.getFilesDirFixed(), "cthumb.jpg");
                    FileOutputStream stream = new FileOutputStream(file);
                    lastBitmap.compress(Bitmap.CompressFormat.JPEG, 87, stream);
                    lastBitmap.recycle();
                    stream.close();
                }
            }
        } catch (Throwable ignore) {

        }
    }

    public void onActivityResultFragment(int requestCode, Intent data, String currentPicturePath) {
        if (parentAlert.destroyed) {
            return;
        }
        setPickerMediaFromExternalCamera(true);
        if (requestCode == 0) {
            PhotoViewer.getInstance().setParentActivity(parentAlert.baseFragment.getParentActivity(), resourcesProvider);
            PhotoViewer.getInstance().setMaxSelectedPhotos(parentAlert.maxSelectedPhotos, parentAlert.allowOrder);
            Pair<Integer, Integer> orientation = AndroidUtilities.getImageOrientation(currentPicturePath);
            int width = 0, height = 0;
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(new File(currentPicturePath).getAbsolutePath(), options);
                width = options.outWidth;
                height = options.outHeight;
            } catch (Exception ignore) {}
            MediaController.PhotoEntry photoEntry = new MediaController.PhotoEntry(0, lastImageId--, 0, currentPicturePath, orientation.first, false, width, height, 0).setOrientation(orientation);
            photoEntry.canDeleteAfter = true;
            openPhotoViewer(photoEntry, false, true);
        } else if (requestCode == 2) {
            String videoPath = null;
            if (BuildVars.LOGS_ENABLED) {
                FileLog.d("pic path " + currentPicturePath);
            }
            if (data != null && currentPicturePath != null) {
                if (new File(currentPicturePath).exists()) {
                    data = null;
                }
            }
            if (data != null) {
                Uri uri = data.getData();
                if (uri != null) {
                    if (BuildVars.LOGS_ENABLED) {
                        FileLog.d("video record uri " + uri.toString());
                    }
                    videoPath = AndroidUtilities.getPath(uri);
                    if (BuildVars.LOGS_ENABLED) {
                        FileLog.d("resolved path = " + videoPath);
                    }
                    if (videoPath == null || !(new File(videoPath).exists())) {
                        videoPath = currentPicturePath;
                    }
                } else {
                    videoPath = currentPicturePath;
                }
                if (!(parentAlert.baseFragment instanceof ChatActivity) || !((ChatActivity) parentAlert.baseFragment).isSecretChat()) {
                    AndroidUtilities.addMediaToGallery(currentPicturePath);
                }
                currentPicturePath = null;
            }
            if (videoPath == null && currentPicturePath != null) {
                File f = new File(currentPicturePath);
                if (f.exists()) {
                    videoPath = currentPicturePath;
                }
            }

            MediaMetadataRetriever mediaMetadataRetriever = null;
            long duration = 0;
            try {
                mediaMetadataRetriever = new MediaMetadataRetriever();
                mediaMetadataRetriever.setDataSource(videoPath);
                String d = mediaMetadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (d != null) {
                    duration = (int) Math.ceil(Long.parseLong(d) / 1000.0f);
                }
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                try {
                    if (mediaMetadataRetriever != null) {
                        mediaMetadataRetriever.release();
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
            final Bitmap bitmap = SendMessagesHelper.createVideoThumbnail(videoPath, MediaStore.Video.Thumbnails.MINI_KIND);
            String fileName = Integer.MIN_VALUE + "_" + SharedConfig.getLastLocalId() + ".jpg";
            final File cacheFile = new File(FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE), fileName);
            try {
                FileOutputStream stream = new FileOutputStream(cacheFile);
                bitmap.compress(Bitmap.CompressFormat.JPEG, 55, stream);
            } catch (Throwable e) {
                FileLog.e(e);
            }
            SharedConfig.saveConfig();

            MediaController.PhotoEntry entry = new MediaController.PhotoEntry(0, lastImageId--, 0, videoPath, 0, true, bitmap.getWidth(), bitmap.getHeight(), 0);
            entry.duration = (int) duration;
            entry.thumbPath = cacheFile.getAbsolutePath();
            openPhotoViewer(entry, false, true);
        }
    }

    float additionCloseCameraY;

    private void setAlertKeepScreenOn(boolean keep) {
        Window window = parentAlert.getWindow();
        if (window == null) {
            return;
        }
        View decorView = window.peekDecorView();
        if (decorView != null && !decorView.isAttachedToWindow()) {
            // the activity is gone (fold, multi-window drag) and took the alert window with it
            return;
        }
        if (keep) {
            window.addFlags(FLAG_KEEP_SCREEN_ON);
        } else {
            window.clearFlags(FLAG_KEEP_SCREEN_ON);
        }
    }

    public void closeCamera(boolean animated) {
        oriGramCameraFollow.stop();
        if (takingPhoto || cameraView == null) {
            return;
        }
        // There is no grid tile to animate back into in the OriGram chat gallery.
        if (hasHeaderCamera()) animated = false;
        animateCameraValues[1] = itemSize;
        animateCameraValues[2] = itemSize * 2 + gridSpacing.getGap();
        if (zoomControlHideRunnable != null) {
            AndroidUtilities.cancelRunOnUIThread(zoomControlHideRunnable);
            zoomControlHideRunnable = null;
        }
        AndroidUtilities.setLightNavigationBar(parentAlert, AndroidUtilities.computePerceivedBrightness(getThemedColor(Theme.key_windowBackgroundGray)) > 0.721);
        if (animated) {
            additionCloseCameraY = cameraView.getTranslationY();

            cameraAnimationInProgress = true;
            if (gridView != null) {
                gridView.invalidate();
            }
            ArrayList<Animator> animators = new ArrayList<>();
            animators.add(ObjectAnimator.ofFloat(this, "cameraOpenProgress", 0.0f));
            animators.add(ObjectAnimator.ofFloat(cameraPanel, View.ALPHA, 0.0f));
            animators.add(ObjectAnimator.ofFloat(zoomControlView, View.ALPHA, 0.0f));
            animators.add(ObjectAnimator.ofFloat(counterTextView, View.ALPHA, 0.0f));
            animators.add(ObjectAnimator.ofFloat(cameraPhotoRecyclerView, View.ALPHA, 0.0f));
            for (int a = 0; a < 2; a++) {
                if (flashModeButton[a].getVisibility() == View.VISIBLE) {
                    animators.add(ObjectAnimator.ofFloat(flashModeButton[a], View.ALPHA, 0.0f));
                    break;
                }
            }

            notificationsLocker.lock();
            AnimatorSet animatorSet = new AnimatorSet();
            animatorSet.playTogether(animators);
            animatorSet.setDuration(220);
            animatorSet.setInterpolator(CubicBezierInterpolator.DEFAULT);
            animatorSet.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animator) {
                    notificationsLocker.unlock();
                    cameraExpanded = false;
                    setAlertKeepScreenOn(false);
                    setCameraOpenProgress(0f);
                    cameraAnimationInProgress = false;
                    if (gridView != null) {
                        gridView.invalidate();
                    }
                    if (cameraView != null) {
                        cameraView.invalidateOutline();
                        cameraView.invalidate();
                    }
                    cameraOpened = false;
                    OriGramSnowEngine.setCameraActive(ChatAttachAlertPhotoLayout.this, false);

                    if (cameraPanel != null) {
                        cameraPanel.setVisibility(View.GONE);
                    }
                    if (zoomControlView != null) {
                        zoomControlView.setVisibility(View.GONE);
                        zoomControlView.setTag(null);
                    }
                    if (cameraPhotoRecyclerView != null) {
                        cameraPhotoRecyclerView.setVisibility(View.GONE);
                    }
                    if (cameraView != null) {
                        cameraView.setFpsLimit(30);
                        cameraView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                    }
                }
            });
            animatorSet.start();
        } else {
            cameraExpanded = false;
            setAlertKeepScreenOn(false);
            setCameraOpenProgress(0f);
            animateCameraValues[0] = 0;
            setCameraOpenProgress(0);
            cameraPanel.setAlpha(0);
            cameraPanel.setVisibility(View.GONE);
            zoomControlView.setAlpha(0);
            zoomControlView.setTag(null);
            zoomControlView.setVisibility(View.GONE);
            cameraPhotoRecyclerView.setAlpha(0);
            counterTextView.setAlpha(0);
            cameraPhotoRecyclerView.setVisibility(View.GONE);
            for (int a = 0; a < 2; a++) {
                if (flashModeButton[a].getVisibility() == View.VISIBLE) {
                    flashModeButton[a].setAlpha(0.0f);
                    break;
                }
            }
            cameraOpened = false;
            OriGramSnowEngine.setCameraActive(this, false);
            if (cameraView != null) {
                cameraView.setFpsLimit(30);
                cameraView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            }
            if (gridView != null) {
                gridView.invalidate();
            }
        }
        if (cameraView != null) {
            cameraView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
        gridView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);

        if (!LiteMode.isEnabled(LiteMode.FLAGS_CHAT) && cameraView != null) {
            cameraView.showTexture(false, animated);
        }
        if (hasHeaderCamera()) hideCamera(true);
    }

    float animationClipTop;
    float animationClipBottom;
    float animationClipRight;
    float animationClipLeft;

    @Keep
    public void setCameraOpenProgress(float value) {
        if (cameraView == null) {
            return;
        }
        cameraOpenProgress = value;
        float startWidth = animateCameraValues[1];
        float startHeight = animateCameraValues[2];
        boolean isPortrait = !parentAlert.isWindowLandscape();
        // the expanded camera starts at x = 0, so it takes the whole width (as it takes the whole height
        // under the system bars); without the insets it left a strip of the chat at the right in landscape
        float endWidth = parentAlert.getContainer().getWidth();
        float endHeight = parentAlert.getContainer().getHeight();

        float fromX = cameraViewLocation[0];
        float fromY = cameraViewLocation[1];
        float toX = 0;
        float toY = additionCloseCameraY;

        int cameraViewW, cameraViewH;
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) cameraView.getLayoutParams();

        float textureStartHeight = cameraView.getTextureHeight(startWidth, startHeight);
        float textureEndHeight = cameraView.getTextureHeight(endWidth, endHeight);

        float fromScale = textureStartHeight / textureEndHeight;
        float fromScaleY = startHeight / endHeight;
        float fromScaleX = startWidth/ endWidth;

        if (cameraExpanded) {
            cameraViewW = (int) endWidth;
            cameraViewH = (int) endHeight;
            final float s = fromScale * (1f - value) + value;
            cameraView.getTextureView().setScaleX(s);
            cameraView.getTextureView().setScaleY(s);

            final float sX = fromScaleX * (1f - value) + value;
            final float sY = fromScaleY * (1f - value) + value;

            final float scaleOffsetY = (1 - sY) * endHeight / 2;
            final float scaleOffsetX =  (1 - sX) * endWidth / 2;

            cameraView.setTranslationX(fromX * (1f - value) + toX * value - scaleOffsetX);
            cameraView.setTranslationY(fromY * (1f - value) + toY * value - scaleOffsetY);
            animationClipTop = fromY * (1f - value) - cameraView.getTranslationY();
            animationClipBottom =  ((fromY + startHeight) * (1f - value) - cameraView.getTranslationY()) + endHeight * value;

            animationClipLeft = fromX * (1f - value) - cameraView.getTranslationX();
            animationClipRight =  ((fromX + startWidth) * (1f - value) - cameraView.getTranslationX()) + endWidth * value;
        } else {
            cameraViewW = (int) startWidth;
            cameraViewH = (int) startHeight;
            cameraView.getTextureView().setScaleX(1f);
            cameraView.getTextureView().setScaleY(1f);
            animationClipTop = 0;
            animationClipBottom = endHeight;
            animationClipLeft = 0;
            animationClipRight = endWidth;

            cameraView.setTranslationX(fromX);
            cameraView.setTranslationY(fromY);
        }

        if (layoutParams.width != cameraViewW || layoutParams.height != cameraViewH) {
            layoutParams.width = cameraViewW;
            layoutParams.height = cameraViewH;
            cameraView.requestLayout();
        }
        cameraView.invalidateOutline();
        cameraView.invalidate();
    }

    /**
     * While the camera opens or closes over the sheet, the camera's view is never drawn over the sheet's fades: at the
     * cell it is cut where the top fade ends (the sheet's edge without one) and where the bottom fade starts; full screen
     * it is not cut. In {@code view}'s coordinates.
     */
    private float getCameraFadeClipTop(View view) {
        final AttachSheetMetrics metrics = parentAlert.getSheetMetrics();
        final float line = parentAlert.usesUnifiedMediaSheet(this)
                ? Math.max(metrics.headerRowTop + metrics.headerRowHeight, metrics.topFadeBottom)
                : metrics.topFadeAlpha > 0 ? metrics.topFadeBottom : metrics.sheetTop;
        return lerp(parentAlert.getContainerView().getY() + line, 0, cameraOpenProgress) - view.getY();
    }

    private float getCameraFadeClipBottom(View view) {
        final AttachSheetMetrics metrics = parentAlert.getSheetMetrics();
        final float line = metrics.bottomFadeAlpha > 0 ? metrics.bottomFadeTop : metrics.containerHeight;
        final float rootHeight = parentAlert.getContainer().getHeight();
        return lerp(parentAlert.getContainerView().getY() + line, rootHeight, cameraOpenProgress) - view.getY();
    }

    @Keep
    public float getCameraOpenProgress() {
        return cameraOpenProgress;
    }

    protected void checkCameraViewPosition() {
        if (PhotoViewer.hasInstance() && PhotoViewer.getInstance().stickerMakerView != null && PhotoViewer.getInstance().stickerMakerView.isThanosInProgress) {
            return;
        }
        if (cameraView != null) {
            cameraView.invalidateOutline();
        }
        RecyclerView.ViewHolder holder = gridView.findViewHolderForAdapterPosition(itemsPerRow - 1);
        if (holder != null) {
            holder.itemView.invalidateOutline();
        }
        if (!adapter.needsCameraTile() || !deviceHasGoodCamera || selectedAlbumEntry != galleryAlbumEntry) {
            holder = gridView.findViewHolderForAdapterPosition(0);
            if (holder != null) {
                holder.itemView.invalidateOutline();
            }
        }
        if (cameraView != null) {
            cameraView.invalidate();
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && recordTime != null) {
            MarginLayoutParams params = (MarginLayoutParams) recordTime.getLayoutParams();
            params.topMargin = parentAlert.getSafeInsetTop() + dp(2);
        }

        if (!deviceHasGoodCamera) {
            return;
        }
        int count = gridView.getChildCount();
        for (int a = 0; a < count; a++) {
            View child = gridView.getChildAt(a);
            if (child instanceof PhotoAttachCameraCell) {
                if (!child.isAttachedToWindow()) {
                    break;
                }

                float topLocal = child.getY() + gridView.getY() + getY();
                float top = topLocal + parentAlert.getSheetContainer().getY();
                float left = child.getX() + gridView.getX() + getX() + parentAlert.getSheetContainer().getX();
                left -= parentAlert.getSafeInsetLeft();

                // the camera's own view (not in the capture) never stands over a fade: it is cut where the fades end
                parentAlert.computeSheetMetrics();
                final AttachSheetMetrics metrics = parentAlert.getSheetMetrics();
                float maxY = parentAlert.usesUnifiedMediaSheet(this)
                        ? Math.max(metrics.headerRowTop + metrics.headerRowHeight, metrics.topFadeBottom)
                        : metrics.topFadeAlpha > 0 ? metrics.topFadeBottom : metrics.sheetTop;
                if (parentAlert.mentionContainer != null && parentAlert.mentionContainer.isReversed()) {
                    maxY = Math.max(maxY, parentAlert.mentionContainer.getY() + parentAlert.mentionContainer.clipTop());
                }
                float newCameraViewOffsetY;
                if (topLocal < maxY) {
                    newCameraViewOffsetY = maxY - topLocal;
                } else {
                    newCameraViewOffsetY = 0;
                }

                if (newCameraViewOffsetY != cameraViewOffsetY) {
                    cameraViewOffsetY = newCameraViewOffsetY;
                    if (cameraView != null) {
                        cameraView.invalidateOutline();
                        cameraView.invalidate();
                    }
                }

                maxY = metrics.bottomFadeAlpha > 0 ? metrics.bottomFadeTop : metrics.containerHeight;
                if (parentAlert.mentionContainer != null) {
                    maxY -= parentAlert.mentionContainer.clipBottom() - dp(6);
                }

                // the cell's row: the cell and the gap under it
                final int rowHeight = child.getMeasuredHeight() + gridSpacing.getGap();
                if (topLocal + rowHeight > maxY) {
                    cameraViewOffsetBottomY = Math.min(-dp(5), topLocal - maxY) + rowHeight;
                } else {
                    cameraViewOffsetBottomY = 0;
                }

                cameraViewLocation[0] = left;
                cameraViewLocation[1] = top;
                applyCameraViewPosition();
                updateCameraPreviewVisibility();
                return;
            }
        }


        if (cameraViewOffsetY != 0 || cameraViewOffsetX != 0) {
            cameraViewOffsetX = 0;
            cameraViewOffsetY = 0;
            if (cameraView != null) {
                cameraView.invalidateOutline();
                cameraView.invalidate();
            }
        }

        cameraViewLocation[0] = dp(-400);
        cameraViewLocation[1] = 0;

        applyCameraViewPosition();
        updateCameraPreviewVisibility();
    }

    private void applyCameraViewPosition() {
        if (cameraView != null) {
            if (!cameraOpened) {
                cameraView.setTranslationX(cameraViewLocation[0]);
                // cameraView.setTranslationY(cameraViewLocation[1]);
            }
            int finalWidth = itemSize;
            int finalHeight = itemSize * 2 + gridSpacing.getGap();
            if (isZooming()) {
                // the camera renders at its view's size: while zooming at the largest tile, drawn scaled to the tile
                final int largest = gridZoom.getModel().getCellSize(MIN_COLUMNS);
                if (largest > finalWidth) {
                    finalWidth = largest;
                    finalHeight = largest * 2 + gapAt(MIN_COLUMNS);
                }
            }

            LayoutParams layoutParams;
            if (!cameraOpened) {
                cameraView.setClipTop((int) cameraViewOffsetY);
                cameraView.setClipBottom((int) cameraViewOffsetBottomY);
                layoutParams = (LayoutParams) cameraView.getLayoutParams();
                if (layoutParams.height != finalHeight || layoutParams.width != finalWidth) {
                    layoutParams.width = finalWidth;
                    layoutParams.height = finalHeight;
                    cameraView.setLayoutParams(layoutParams);
                    final LayoutParams layoutParamsFinal = layoutParams;
                    AndroidUtilities.runOnUIThread(() -> {
                        if (cameraView != null) {
                            cameraView.setLayoutParams(layoutParamsFinal);
                        }
                    });
                }
            }
        }
    }

    public HashMap<Object, Object> getSelectedPhotos() {
        return pickerSelectedPhotos;
    }

    public ArrayList<Object> getSelectedPhotosOrder() {
        return pickerSelectedPhotosOrder;
    }

    public void updateSelected(HashMap<Object, Object> newSelectedPhotos, ArrayList<Object> newPhotosOrder, boolean updateLayout) {
        pickerSelectedPhotos.clear();
        pickerSelectedPhotos.putAll(newSelectedPhotos);
        pickerSelectedPhotosOrder.clear();
        pickerSelectedPhotosOrder.addAll(newPhotosOrder);
        if (updateLayout) {
            updatePhotosCounter(false);
            updateCheckedPhotoIndices();

            final int count = gridView.getChildCount();
            for (int i = 0; i < count; ++i) {
                View child = gridView.getChildAt(i);
                if (child instanceof PhotoAttachPhotoCell) {
                    int position = adapter.photoIndexOf(gridView.getChildAdapterPosition(child));

                    PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) child;
                    if (parentAlert.avatarPicker != 0 || parentAlert.isPollAttach) {
                        cell.getCheckBox().setVisibility(GONE);
                    }
                    MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(position);
                    if (photoEntry != null) {
                        cell.setPhotoEntry(photoEntry, pickerSelectedPhotos.size() > 1, adapter.needsCameraTile() && selectedAlbumEntry == galleryAlbumEntry, position == adapter.getItemCount() - 1, parentAlert != null && parentAlert.allowLivePhotos);
                        if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                            cell.setChecked(pickerSelectedPhotosOrder.indexOf(photoEntry.imageId), pickerSelectedPhotos.containsKey(photoEntry.imageId), false);
                        } else {
                            cell.setChecked(-1, pickerSelectedPhotos.containsKey(photoEntry.imageId), false);
                        }
                    }
                }
            }
        }
    }

    private boolean isNoGalleryPermissions() {
        Activity activity = AndroidUtilities.findActivity(getContext());
        if (activity == null) {
            activity = parentAlert.baseFragment.getParentActivity();
        }
        return Build.VERSION.SDK_INT >= 23 && (
            activity == null ||
                Build.VERSION.SDK_INT >= 33 && (
                    activity.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED ||
                        activity.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED
                ) ||
                Build.VERSION.SDK_INT < 33 && activity.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        );
    }

    public void checkStorage() {
        if (noGalleryPermissions && Build.VERSION.SDK_INT >= 23) {
            noGalleryPermissions = isNoGalleryPermissions();
            if (!noGalleryPermissions) {
                loadGalleryPhotos();
            }
            adapter.notifyDataSetChanged();
            cameraAttachAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void scrollToTop() {
        gridView.smoothScrollToPosition(0);
    }

    @Override
    protected void collectCaptureViews(ArrayList<View> out) {
        // the fast scroll is the grid's sibling, outside of what is captured (it has the sheet's glass)
        super.collectCaptureViews(out);
        out.add(progressView);
    }

    /** The grid by its rows: the live camera cell redraws it on every camera frame (see captureListRows). */
    @Override
    protected void captureContent(@NonNull Canvas canvas, @NonNull RectF position) {
        captureListRows(canvas, position, gridView);
        captureView(canvas, position, progressView);
    }

    @Override
    protected void writeCaptureSignature(GlassCaptureSignature out) {
        // what the camera cell draws into the capture (see CameraViewItemDecoration)
        out.add(cameraAnimationInProgress || cameraOpened || !adapter.hasCamera || noCameraPermissions || noGalleryPermissions);
        out.add(cameraView != null && cameraView.isInited() && !isHidden);
        out.add(cameraView != null);
    }

    @Override
    public int needsActionBar() {
        return 1;
    }

    @Override
    public void onMenuItemClick(int id) {
        if (id == caption) {
            parentAlert.setCaptionAbove(!parentAlert.captionAbove);
            captionItem.setState(!parentAlert.captionAbove, true);
            parentAlert.closeHeaderMenu();
            return;
        }
        if (id == group || id == compress) {
            if (parentAlert.maxSelectedPhotos > 0 && pickerSelectedPhotosOrder.size() > 1) {
                TLGen_Chat chat = parentAlert.getChat();
                if (chat != null && !ChatObject.hasAdminRights(chat) && chat.slowmode_enabled) {
                    AlertsCreator.createSimpleAlert(getContext(), LocaleController.getString(R.string.Slowmode), LocaleController.getString(R.string.SlowmodeSendError), resourcesProvider).show();
                    return;
                }
            }
        }
        if (id == group) {
            if (parentAlert.editingMessageObject == null && parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).isInScheduleMode()) {
                AlertsCreator.createScheduleDatePickerDialog(getContext(), ((ChatActivity) parentAlert.baseFragment).getDialogId(), (notify, scheduleDate, scheduleRepeatPeriod) -> {
                    parentAlert.applyCaption();
                    parentAlert.delegate.didPressedButton(7, false, notify, scheduleDate, 0, 0, parentAlert.isCaptionAbove(), false, 0);
                }, resourcesProvider);
            } else {
                AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), pickerSelectedPhotos.size() + parentAlert.getAdditionalMessagesCount(), payStars -> {
                    parentAlert.applyCaption();
                    parentAlert.delegate.didPressedButton(7, false, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, payStars);
                });
            }
        } else if (id == compress) {
            if (parentAlert.editingMessageObject == null && parentAlert.baseFragment instanceof ChatActivity && ((ChatActivity) parentAlert.baseFragment).isInScheduleMode()) {
                AlertsCreator.createScheduleDatePickerDialog(getContext(), ((ChatActivity) parentAlert.baseFragment).getDialogId(), (notify, scheduleDate, scheduleRepeatPeriod) -> {
                    parentAlert.applyCaption();
                    parentAlert.delegate.didPressedButton(4, true, notify, scheduleDate, 0, 0, parentAlert.isCaptionAbove(), false, 0);
                }, resourcesProvider);
            } else {
                AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), pickerSelectedPhotos.size() + parentAlert.getAdditionalMessagesCount(), payStars -> {
                    parentAlert.applyCaption();
                    parentAlert.delegate.didPressedButton(4, true, true, 0, 0, 0, parentAlert.isCaptionAbove(), false, payStars);
                });
            }
        } else if (id == spoiler) {
            if (parentAlert.getPhotoPreviewLayout() != null) {
                parentAlert.getPhotoPreviewLayout().startMediaCrossfade();
            }

            boolean spoilersEnabled = false;
            for (Map.Entry<Object, Object> en : pickerSelectedPhotos.entrySet()) {
                MediaController.PhotoEntry entry = (MediaController.PhotoEntry) en.getValue();
                if (entry.hasSpoiler) {
                    spoilersEnabled = true;
                    break;
                }
            }
            spoilersEnabled = !spoilersEnabled;
            boolean finalSpoilersEnabled = spoilersEnabled;
            AndroidUtilities.runOnUIThread(()-> {
                spoilerItem.setText(LocaleController.getString(finalSpoilersEnabled ? R.string.DisablePhotoSpoiler : R.string.EnablePhotoSpoiler));
                if (finalSpoilersEnabled) {
                    spoilerItem.setIcon(R.drawable.msg_spoiler_off);
                } else {
                    spoilerItem.setAnimatedIcon(R.raw.photo_spoiler);
                }
                if (finalSpoilersEnabled) {
                    parentAlert.selectedMenuItem.hideSubItem(compress);
                    if (getSelectedItemsCount() <= 1) {
                        parentAlert.selectedMenuItem.hideSubItem(media_gap);
                    }
                } else {
                    parentAlert.selectedMenuItem.showSubItem(compress);
                    if (getSelectedItemsCount() <= 1) {
                        parentAlert.selectedMenuItem.showSubItem(media_gap);
                    }
                }
            }, 200);

            List<Integer> selectedIds = new ArrayList<>();
            for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
                if (entry.getValue() instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                    photoEntry.hasSpoiler = spoilersEnabled;
                    photoEntry.isChatPreviewSpoilerRevealed = false;
                    photoEntry.isAttachSpoilerRevealed = false;
                    selectedIds.add(photoEntry.imageId);
                }
            }

            gridView.forAllChild(view -> {
                if (view instanceof PhotoAttachPhotoCell) {
                    MediaController.PhotoEntry entry = ((PhotoAttachPhotoCell) view).getPhotoEntry();
                    ((PhotoAttachPhotoCell) view).setHasSpoiler(entry != null && selectedIds.contains(entry.imageId) && finalSpoilersEnabled);
                }
            });
            if (parentAlert.getCurrentAttachLayout() != this) {
                adapter.notifyDataSetChanged();
            }

            if (parentAlert.getPhotoPreviewLayout() != null) {
                parentAlert.getPhotoPreviewLayout().invalidateGroupsView();
            }
        } else if (id == quality) {
            if (parentAlert.getPhotoPreviewLayout() != null) {
                parentAlert.getPhotoPreviewLayout().startMediaCrossfade();
            }

            boolean highQualityEnabled = false;
            for (Map.Entry<Object, Object> en : pickerSelectedPhotos.entrySet()) {
                MediaController.PhotoEntry entry = (MediaController.PhotoEntry) en.getValue();
                if (entry.isHighQuality()) {
                    highQualityEnabled = true;
                    break;
                }
            }
            highQualityEnabled = !highQualityEnabled;
            boolean finalHighQualityEnabled = highQualityEnabled;
            AndroidUtilities.runOnUIThread(()-> {
                qualityItem.setText(LocaleController.getString(finalHighQualityEnabled ? R.string.SendInStandardQuality : R.string.SendInHighQuality));
                if (finalHighQualityEnabled) {
                    qualityItem.setIcon(R.drawable.menu_quality_sd);
                } else {
                    qualityItem.setIcon(R.drawable.menu_quality_hd);
                }
            }, 200);

            List<Integer> selectedIds = new ArrayList<>();
            for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
                if (entry.getValue() instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                    photoEntry.highQuality = highQualityEnabled;
                    photoEntry.isChatPreviewSpoilerRevealed = false;
                    photoEntry.isAttachSpoilerRevealed = false;
                    selectedIds.add(photoEntry.imageId);
                }
            }

            gridView.forAllChild(view -> {
                if (view instanceof PhotoAttachPhotoCell) {
                    MediaController.PhotoEntry entry = ((PhotoAttachPhotoCell) view).getPhotoEntry();
                    ((PhotoAttachPhotoCell) view).setHighQuality(entry != null && selectedIds.contains(entry.imageId) && finalHighQualityEnabled);
                }
            });
            if (parentAlert.getCurrentAttachLayout() != this) {
                adapter.notifyDataSetChanged();
            }

            if (parentAlert.getPhotoPreviewLayout() != null) {
                parentAlert.getPhotoPreviewLayout().invalidateGroupsView();
            }
        } else if (id == open_in) {
            try {
                if (shouldLoadAllMedia()) {
                    Intent videoPickerIntent = new Intent();
                    videoPickerIntent.setType("video/*");
                    videoPickerIntent.setAction(Intent.ACTION_GET_CONTENT);
                    videoPickerIntent.putExtra(MediaStore.EXTRA_SIZE_LIMIT, FileLoader.DEFAULT_MAX_FILE_SIZE);

                    Intent photoPickerIntent = new Intent(Intent.ACTION_PICK);
                    photoPickerIntent.setType("image/*");
                    Intent chooserIntent = Intent.createChooser(photoPickerIntent, null);
                    chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{videoPickerIntent});

                    if (parentAlert.avatarPicker != 0) {
                        parentAlert.baseFragment.startActivityForResult(chooserIntent, 14);
                    } else {
                        parentAlert.baseFragment.startActivityForResult(chooserIntent, 1);
                    }
                } else {
                    Intent photoPickerIntent = new Intent(Intent.ACTION_PICK);
                    photoPickerIntent.setType("image/*");
                    if (parentAlert.avatarPicker != 0) {
                        parentAlert.baseFragment.startActivityForResult(photoPickerIntent, 14);
                    } else {
                        parentAlert.baseFragment.startActivityForResult(photoPickerIntent, 1);
                    }
                }
                parentAlert.dismiss(true);
            } catch (Exception e) {
                FileLog.e(e);
            }
        } else if (id == preview) {
            parentAlert.updatePhotoPreview(parentAlert.getCurrentAttachLayout() != parentAlert.getPhotoPreviewLayout());
        } else if (id == stars) {
            StarsIntroActivity.showMediaPriceSheet(getContext(), getStarsPrice(), true, (price, done) -> {
                done.run();
                setStarsPrice(price);
            }, resourcesProvider);
        } else if (id >= 10) {
            if (gridView.getFastScroll() != null) gridView.getFastScroll().cancelInertia();
            gridView.stopScroll();
            final int albumFirstRowTop = parentAlert.getOriGramAlbumFirstRowTop(listAdditionalH, getTopScrollOffset());
            clearGalleryPrefetch();
            if (gridZoom != null) {
                // another album is other content, not a change of this one
                gridZoom.cancel();
            }
            selectedAlbumEntry = dropDownAlbums.get(id - 10);
            scheduleGalleryPrefetch(0);
            if (selectedAlbumEntry == galleryAlbumEntry) {
                dropDown.setText(LocaleController.getString(R.string.ChatGallery));
            } else {
                dropDown.setText(selectedAlbumEntry.name);
            }
            updateHeaderTitle(true);
            adapter.notifyDataSetChanged();
            cameraAttachAdapter.notifyDataSetChanged();
            layoutManager.scrollToPositionWithOffset(0, albumFirstRowTop - gridView.getPaddingTop());
        }
    }

    private int getTopScrollOffset() {
        return parentAlert.getGalleryRestTop() + listAdditionalH;
    }

    @Override
    public int getSelectedItemsCount() {
        return pickerSelectedPhotosOrder.size();
    }

    public int getSelectedPhotosCount() {
        int count = 0;
        for (Object o : pickerSelectedPhotos.values()) {
            if (o instanceof MediaController.PhotoEntry) {
                MediaController.PhotoEntry entry = (MediaController.PhotoEntry) o;
                if (!entry.isVideo && entry.editedInfo == null) {
                    count++;
                }
            }
        }
        return count;
    }

    public int getSelectedPhotosHighQualityCount() {
        int count = 0;
        for (Object o : pickerSelectedPhotos.values()) {
            if (o instanceof MediaController.PhotoEntry) {
                MediaController.PhotoEntry entry = (MediaController.PhotoEntry) o;
                if (entry.isHighQuality() && !entry.isVideo && entry.editedInfo == null) {
                    count++;
                }
            }
        }
        return count;
    }

    @Override
    public void onSelectedItemsCountChanged(int count) {
        final boolean hasCompress;
        final boolean hasGroup;
        if (count <= 1 || parentAlert.editingMessageObject != null) {
            hasGroup = false;
            parentAlert.selectedMenuItem.hideSubItem(group);
            if (count == 0) {
                parentAlert.selectedMenuItem.showSubItem(open_in);
                hasCompress = false;
                parentAlert.selectedMenuItem.hideSubItem(compress);
            } else if (documentsEnabled && getStarsPrice() <= 0 && parentAlert.editingMessageObject == null) {
                hasCompress = true;
                parentAlert.selectedMenuItem.showSubItem(compress);
            } else {
                hasCompress = false;
                parentAlert.selectedMenuItem.hideSubItem(compress);
            }
        } else {
            if (getStarsPrice() <= 0) {
                hasGroup = true;
                parentAlert.selectedMenuItem.showSubItem(group);
            } else {
                hasGroup = false;
                parentAlert.selectedMenuItem.hideSubItem(group);
            }
            if (documentsEnabled && getStarsPrice() <= 0) {
                hasCompress = true;
                parentAlert.selectedMenuItem.showSubItem(compress);
            } else {
                hasCompress = false;
                parentAlert.selectedMenuItem.hideSubItem(compress);
            }
        }
        if (count != 0) {
            parentAlert.selectedMenuItem.hideSubItem(open_in);
        }
        if (count > 1) {
            parentAlert.selectedMenuItem.showSubItem(preview_gap);
            parentAlert.selectedMenuItem.showSubItem(preview);
            compressItem.setText(LocaleController.getString(R.string.SendAsFiles));
        } else {
            parentAlert.selectedMenuItem.hideSubItem(preview_gap);
            parentAlert.selectedMenuItem.hideSubItem(preview);
            if (count != 0) {
                compressItem.setText(LocaleController.getString(R.string.SendAsFile));
            }
        }
        final boolean hasSpoiler = count > 0 && getStarsPrice() <= 0 && (parentAlert == null || parentAlert.baseFragment instanceof ChatActivity && !((ChatActivity) parentAlert.baseFragment).isSecretChat());
        final boolean hasCaption = count > 0 && parentAlert != null && parentAlert.hasCaption() && parentAlert.baseFragment instanceof ChatActivity;
        final boolean hasStars = count > 0 && (parentAlert != null && parentAlert.baseFragment instanceof ChatActivity && ChatObject.isChannelAndNotMegaGroup(((ChatActivity) parentAlert.baseFragment).getCurrentChat()) && ((ChatActivity) parentAlert.baseFragment).getCurrentChatInfo() != null && ((ChatActivity) parentAlert.baseFragment).getCurrentChatInfo().paid_media_allowed);
        if (!hasSpoiler) {
            spoilerItem.setText(LocaleController.getString(R.string.EnablePhotoSpoiler));
            spoilerItem.setAnimatedIcon(R.raw.photo_spoiler);
            parentAlert.selectedMenuItem.hideSubItem(spoiler);
        } else if (parentAlert != null) {
            parentAlert.selectedMenuItem.showSubItem(spoiler);
        }
        if (parentAlert != null) {
            if (getSelectedPhotosCount() == count) {
                if (getSelectedPhotosHighQualityCount() > 0) {
                    qualityItem.setText(LocaleController.getString(R.string.SendInStandardQuality));
                    qualityItem.setIcon(R.drawable.menu_quality_sd);
                } else {
                    qualityItem.setText(LocaleController.getString(R.string.SendInHighQuality));
                    qualityItem.setIcon(R.drawable.menu_quality_hd);
                }
                parentAlert.selectedMenuItem.showSubItem(quality);
            } else {
                parentAlert.selectedMenuItem.hideSubItem(quality);
            }
        }
        if (hasCaption) {
            captionItem.setVisibility(View.VISIBLE);
        } else {
            captionItem.setVisibility(View.GONE);
        }
        if ((hasSpoiler || hasCaption) && (hasCompress || hasGroup)) {
            parentAlert.selectedMenuItem.showSubItem(media_gap);
        } else {
            parentAlert.selectedMenuItem.hideSubItem(media_gap);
        }
        if (hasStars) {
            updateStarsItem();
            updatePhotoStarsPrice();
            parentAlert.selectedMenuItem.showSubItem(stars);
        } else {
            parentAlert.selectedMenuItem.hideSubItem(stars);
        }
    }

    private void updateStarsItem() {
        if (starsItem == null) return;
        long amount = getStarsPrice();
        if (amount > 0) {
            starsItem.setText(getString(R.string.PaidMediaPriceButton));
            starsItem.setSubtext(formatPluralString("Stars", (int) amount));
        } else {
            starsItem.setText(getString(R.string.PaidMediaButton));
            starsItem.setSubtext(null);
        }
    }

    @Override
    public void applyCaption(CharSequence text) {
        for (int a = 0; a < pickerSelectedPhotosOrder.size(); a++) {
            if (a == 0) {
                final Object key = pickerSelectedPhotosOrder.get(a);
                Object o = pickerSelectedPhotos.get(key);
                if (o instanceof MediaController.PhotoEntry) {
                    MediaController.PhotoEntry photoEntry1 = (MediaController.PhotoEntry) o;
                    photoEntry1 = photoEntry1.clone();
                    CharSequence[] caption = new CharSequence[] { text };
                    photoEntry1.entities = MediaDataController.getInstance(UserConfig.selectedAccount).getEntities(caption, false);
                    photoEntry1.caption = caption[0];
                    o = photoEntry1;
                } else if (o instanceof MediaController.SearchImage) {
                    MediaController.SearchImage photoEntry1 = (MediaController.SearchImage) o;
                    photoEntry1 = photoEntry1.clone();
                    CharSequence[] caption = new CharSequence[] { text };
                    photoEntry1.entities = MediaDataController.getInstance(UserConfig.selectedAccount).getEntities(caption, false);
                    photoEntry1.caption = caption[0];
                    o = photoEntry1;
                }
                pickerSelectedPhotos.put(key, o);
            }
        }
    }

    public boolean captionForAllMedia() {
        int captionCount = 0;
        for (int a = 0; a < pickerSelectedPhotosOrder.size(); a++) {
            Object o = pickerSelectedPhotos.get(pickerSelectedPhotosOrder.get(a));
            CharSequence caption = null;
            if (o instanceof MediaController.PhotoEntry) {
                MediaController.PhotoEntry photoEntry1 = (MediaController.PhotoEntry) o;
                caption = photoEntry1.caption;
            } else if (o instanceof MediaController.SearchImage) {
                MediaController.SearchImage photoEntry1 = (MediaController.SearchImage) o;
                caption = photoEntry1.caption;
            }
            if (!TextUtils.isEmpty(caption)) {
                captionCount++;
            }
        }
        return captionCount <= 1;
    }

    @Override
    public void onDestroy() {
        cancelHeaderCameraFrameWait();
        oriGramCameraFollow.stop();
        clearGalleryPrefetch();
        resetGalleryScrollThumb();
        cancelCameraVisibilityWork();
        AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
        openCameraWhenReady = false;
        headerCameraPermissionRequested = false;
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.cameraInitied);
        if (parentAlert.articlePicker) {
            NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.onRequestPermissionResultReceived);
        }
        GalleryStore.getInstance().removeListener(galleryListener);
        // a gallery waiting for the viewer to close must not reach the shared pool from a closed layout
        AndroidUtilities.cancelRunOnUIThread(pendingGalleryRunnable);
        pendingGallery = null;
        if (parentAlert.articlePicker) {
            pickerSelectedPhotos.clear();
            pickerSelectedPhotosOrder.clear();
            pickerCameraPhotos.clear();
            articlePhotoPool.clear();
        }
    }

    @Override
    public void onPause() {
        resetGalleryScrollThumb();
        cancelCameraVisibilityWork();
        AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
        openCameraWhenReady = false;
        if (gridZoom != null) {
            gridZoom.cancel();
        }
        if (shutterButton == null) {
            return;
        }
        if (!requestingPermissions) {
            if (cameraView != null && shutterButton.getState() == ShutterButton.State.RECORDING) {
                resetRecordState();
                CameraController.getInstance().stopVideoRecording(cameraView.getCameraSession(), false);
                shutterButton.setState(ShutterButton.State.DEFAULT, true);
            }
            if (cameraOpened) {
                closeCamera(false);
            }
            hideCamera(true);
        } else {
            if (cameraView != null && shutterButton.getState() == ShutterButton.State.RECORDING) {
                shutterButton.setState(ShutterButton.State.DEFAULT, true);
            }
            requestingPermissions = false;
        }
    }

    @Override
    public void onResume() {
        if (parentAlert.isShowing() && !parentAlert.isDismissed() && !PhotoViewer.getInstance().isVisible()) {
            if (headerCameraPermissionRequested && parentAlert.baseFragment != null && parentAlert.baseFragment.getParentActivity() != null
                    && ContextCompat.checkSelfPermission(parentAlert.baseFragment.getParentActivity(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                onHeaderCameraPermissionResult(true);
            } else {
                checkCamera(false);
            }
        }
    }

    @Override
    public int getListTopPadding() {
        return gridView.getPaddingTop();
    }

    public int currentItemTop = 0;

    @Override
    public int getCurrentItemTop() {
        if (resetGalleryOpeningOffset && parentAlert.usesUnifiedMediaSheet(this)) {
            // Until the new layout commits, the old fullscreen holders are not
            // valid anchors for the new sheet's header or content clip.
            return getOriGramNativeOpeningItemTop();
        }
        if (isZooming()) {
            // the grid is drawn by the zoom, not where it is laid out: the sheet stays where it was
            return currentItemTop;
        }
        if (gridView.getChildCount() <= 0) {
            gridView.setTopGlowOffset(currentItemTop = gridView.getPaddingTop());
            progressView.setTranslationY(0);
            return Integer.MAX_VALUE;
        }
        View child = gridView.getChildAt(0);
        if (parentAlert.usesUnifiedMediaSheet(this)) {
            // The first attached child need not be row zero after a relayout.
            // Read the actual opening row whenever it is attached.
            final View first = layoutManager.findViewByPosition(0);
            if (first != null && gridView.getChildAdapterPosition(first) == 0) {
                child = first;
            }
        }
        RecyclerListView.Holder holder = (RecyclerListView.Holder) gridView.findContainingViewHolder(child);
        if (parentAlert.usesUnifiedMediaSheet(this)
                && (holder == null || holder.getAdapterPosition() == RecyclerView.NO_POSITION)) {
            // Keep the last valid sheet geometry until RecyclerView has
            // finished applying the new snapshot.
            return Integer.MAX_VALUE;
        }
        int top = child.getTop() - listAdditionalH;
        int newOffset = dp(7);
        if (top >= dp(7) && holder != null && holder.getAdapterPosition() == 0) {
            newOffset = top;
        }
        // with the list's keyboard lift (its translation)
        progressView.setTranslationY(newOffset + (getMeasuredHeight() - newOffset - dp(50) - progressView.getMeasuredHeight()) / 2f + gridView.getTranslationY());
        gridView.setTopGlowOffset(newOffset);
        return currentItemTop = newOffset;
    }

    @Override
    public int getButtonsHideOffset() {
        return super.getButtonsHideOffset() + parentAlert.getHeaderRowHeight(); // + parentAlert.getSafeInsetTop();
    }

    @Override
    public int getFirstOffset() {
        return getListTopPadding() + dp(56);
    }

    @Override
    public void checkColors() {
        int textColor = forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_dialogTextBlack;
        progressView.setTextColor(getThemedColor(Theme.key_emptyListPlaceholder));
        ThemeBind.listGlowColor(gridView, Theme.key_dialogScrollGlow, resourcesProvider);
        RecyclerView.ViewHolder holder = gridView.findViewHolderForAdapterPosition(0);

        ThemeBind.textColor(dropDown, textColor, resourcesProvider);
        dropDownContainer.setPopupItemsColor(getThemedColor(forceDarkTheme ? Theme.key_voipgroup_actionBarItems : Theme.key_actionBarDefaultSubmenuItem), false);
        dropDownContainer.setPopupItemsColor(getThemedColor(forceDarkTheme ? Theme.key_voipgroup_actionBarItems :Theme.key_actionBarDefaultSubmenuItem), true);
        dropDownContainer.redrawPopup(getThemedColor(forceDarkTheme ? Theme.key_voipgroup_actionBarUnscrolled : Theme.key_actionBarDefaultSubmenuBackground));
        Theme.setDrawableColor(dropDownDrawable, getThemedColor(textColor));
        final int sheetColor = parentAlert.getSheetBackgroundColor();
        for (int i = 0, count = gridView.getChildCount(); i < count; i++) {
            final View child = gridView.getChildAt(i);
            if (child instanceof PhotoAttachPhotoCell) {
                ((PhotoAttachPhotoCell) child).setUnderColor(sheetColor);
            }
        }
    }

    @Override
    public void onInit(boolean hasVideo, boolean hasPhoto, boolean hasDocuments) {
        gridView.stopScroll();
        resetGalleryScrollThumb();
        cancelCameraVisibilityWork();
        AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
        openCameraWhenReady = false;
        cameraPreviewPausedForViewer = false;
        cameraPreviewExternallyPaused = false;
        mediaEnabled = hasVideo || hasPhoto;
        videoEnabled = hasVideo;
        photoEnabled = hasPhoto;
        documentsEnabled = hasDocuments;
        if (cameraView != null) {
            cameraView.setAlpha(mediaEnabled ? 1.0f : 0.2f);
            cameraView.setEnabled(mediaEnabled);
        }
        gallery = GalleryStore.getInstance().snapshot();
        pendingGallery = null;
        AndroidUtilities.cancelRunOnUIThread(pendingGalleryRunnable);
        if ((parentAlert.baseFragment instanceof ChatActivity || parentAlert.getChat() != null) && parentAlert.avatarPicker == 0) {
            galleryAlbumEntry = gallery != null ? gallery.allMedia : null;
            if (mediaEnabled) {
                progressView.setText(LocaleController.getString(R.string.NoPhotos));
                progressView.setLottie(0, 0, 0);
            } else {
                TLGen_Chat chat = parentAlert.getChat();
                progressView.setLottie(R.raw.media_forbidden, 150, 150);
                if (ChatObject.isActionBannedByDefault(chat, ChatObject.ACTION_SEND_MEDIA)) {
                    progressView.setText(LocaleController.getString(R.string.GlobalAttachMediaRestricted));
                } else if (AndroidUtilities.isBannedForever(chat.banned_rights)) {
                    progressView.setText(LocaleController.formatString("AttachMediaRestrictedForever", R.string.AttachMediaRestrictedForever));
                } else {
                    progressView.setText(LocaleController.formatString("AttachMediaRestricted", R.string.AttachMediaRestricted, LocaleController.formatDateForBan(chat.banned_rights.until_date)));
                }
            }
        } else {
            galleryAlbumEntry = galleryAlbum(gallery);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            noGalleryPermissions = isNoGalleryPermissions();
        }
        clearSelectedPhotos();
        // a new picking session: edits of the previous one (also of photos left unselected) are gone with their
        // entries. Not while a viewer is open: an alert opened from it (paint "add image") is a nested session,
        // and the viewer of the outer one still edits these entries
        if (!PhotoViewer.getInstance().isVisible()) {
            pickerPhotoPool().clear();
        }
        updatePhotosCounter(false);
        cameraPhotoLayoutManager.scrollToPositionWithOffset(0, 1000000);
        oriGramGallerySavedPosition = RecyclerView.NO_POSITION;
        oriGramGalleryReturning = oriGramGalleryRestorePending = false;
        beginGalleryOpening();
        layoutManager.scrollToPositionWithOffset(0, resetGalleryOpeningOffset ? -galleryAutomaticExtraPadding : 1000000);
        if (resetGalleryOpeningOffset) {
            // A reused RecyclerView can still hold the previous fullscreen rows.
            // Force a fresh measure/layout even if the window size did not change.
            requestLayout();
            gridView.requestLayout();
        }

        dropDown.setText(LocaleController.getString(R.string.ChatGallery));
        updateHeaderTitle(false);

        selectedAlbumEntry = galleryAlbumEntry;
        if (selectedAlbumEntry != null || gallery != null) {
            // a loaded gallery without this album (no photos at all, a photo picker with videos only) shows "no photos"
            loading = false;
            if (progressView != null) {
                progressView.showTextView();
            }
        }
        updateAlbumsDropDown();
        if (resetGalleryOpeningOffset && !parentAlert.isShowing()) {
            // A new picking session must not lay out the attached fullscreen
            // holders from the last session. Recycle them after the new album
            // snapshot is installed, keeping the same adapter and recycled pool.
            gridView.swapAdapter(adapter, true);
            layoutManager.scrollToPositionWithOffset(0, -galleryAutomaticExtraPadding);
            gridView.requestLayout();
            requestLayout();
        }
    }

    @Override
    public boolean canScheduleMessages() {
        boolean hasTtl = false;
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            Object object = entry.getValue();
            if (object instanceof MediaController.PhotoEntry) {
                MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) object;
                if (photoEntry.ttl != 0) {
                    hasTtl = true;
                    break;
                }
            } else if (object instanceof MediaController.SearchImage) {
                MediaController.SearchImage searchImage = (MediaController.SearchImage) object;
                if (searchImage.ttl != 0) {
                    hasTtl = true;
                    break;
                }
            }
        }
        if (hasTtl) {
            return false;
        }
        return true;
    }

    @Override
    public void onButtonsTranslationYUpdated() {
        checkCameraViewPosition();
        invalidate();
    }

    @Override
    public void setTranslationY(float translationY) {
        if (parentAlert.getSheetAnimationType() == 1) {
            float scale = -0.1f * (translationY / 40.0f);
            for (int a = 0, N = gridView.getChildCount(); a < N; a++) {
                View child = gridView.getChildAt(a);
                if (child instanceof PhotoAttachPhotoCell) {
                    // on top of the check box's own scale (the column count's, the zoom's)
                    ((PhotoAttachPhotoCell) child).setMarkPulse(1.0f + scale);
                }
            }
        }
        super.setTranslationY(translationY);
        parentAlert.getSheetContainer().invalidate();
        invalidate();
    }

    @Override
    public void requestLayout() {
        if (ignoreLayout) {
            return;
        }
        super.requestLayout();
    }

    private ViewPropertyAnimator headerAnimator;

    @Override
    public void onShow(ChatAttachAlert.AttachAlertLayout previousLayout) {
        if (headerAnimator != null) {
            headerAnimator.cancel();
        }
        dropDownContainer.setVisibility(VISIBLE);
        if (!(previousLayout instanceof ChatAttachAlertPhotoLayoutPreview)) {
            clearSelectedPhotos();
            dropDown.setAlpha(1);
        } else {
            headerAnimator = dropDown.animate().alpha(1f).setDuration(150).setInterpolator(CubicBezierInterpolator.EASE_BOTH);
            headerAnimator.start();
        }
        parentAlert.actionBar.setTitle("");
        updateHeaderTitle(previousLayout instanceof ChatAttachAlertPhotoLayoutPreview);

        if (!(previousLayout instanceof ChatAttachAlertPhotoLayoutPreview)) {
            oriGramGalleryReturning = previousLayout != null && parentAlert.usesUnifiedMediaSheet(this);
            oriGramGalleryRestorePending = false;
            beginGalleryOpening();
            layoutManager.scrollToPositionWithOffset(0, -galleryAutomaticExtraPadding);
        }
        // back from the preview the gallery keeps its own scroll: it stayed in the sheet meanwhile, and the slide brings
        // the sheet's edge back to it (see ChatAttachAlertPhotoLayoutPreview.setAnchor for the way in)

        checkCameraViewPosition();

        resumeCameraPreview();
    }

    @Override
    public void onShown() {
        isHidden = false;
        scheduleGalleryPrefetch(0);
        cameraPreviewPausedForViewer = false;
        updateCameraPreviewVisibility();
        if (cameraView != null) {
            cameraView.setVisibility(VISIBLE);
        }
        if (checkCameraWhenShown) {
            checkCameraWhenShown = false;
            checkCamera(true);
        }
    }

    public void setCheckCameraWhenShown(boolean checkCameraWhenShown) {
        this.checkCameraWhenShown = checkCameraWhenShown;
    }

    @Override
    public void onHideShowProgress(float progress) {
        if (cameraView != null) {
            cameraView.setAlpha(progress);
            if (progress != 0 && cameraView.getVisibility() != VISIBLE) {
                cameraView.setVisibility(VISIBLE);
            } else if (progress == 0 && cameraView.getVisibility() != INVISIBLE) {
                cameraView.setVisibility(INVISIBLE);
            }
        }
    }

    @Override
    public void onHide() {
        clearGalleryPrefetch();
        if (!(parentAlert.getNextAttachLayout() instanceof ChatAttachAlertPhotoLayoutPreview)
                && parentAlert.usesUnifiedMediaSheet(this)) {
            gridView.stopScroll();
        }
        resetGalleryScrollThumb();
        cancelCameraVisibilityWork();
        AndroidUtilities.cancelRunOnUIThread(expirePendingCameraOpen);
        openCameraWhenReady = false;
        if (gridZoom != null) {
            gridZoom.cancel();
        }
        isHidden = true;
        // the preview of the selected photos is still the gallery: the camera only pauses there; another tab releases it
        final boolean releaseCamera = !(parentAlert.getNextAttachLayout() instanceof ChatAttachAlertPhotoLayoutPreview) && !cameraOpened;
        if (!releaseCamera && !hasHeaderCamera()) {
            // The header-only camera has no grid thumbnail. For the legacy
            // tile, capture and decode at most once, not once per visible row.
            if (cameraView != null) {
                for (int a = 0, count = gridView.getChildCount(); a < count; a++) {
                    if (gridView.getChildAt(a) instanceof PhotoAttachCameraCell) {
                        saveLastCameraBitmap();
                        break;
                    }
                }
            }
            cameraViewItemDecoration.updateBitmap();
        }

        if (headerAnimator != null) {
            headerAnimator.cancel();
        }
        headerAnimator = dropDown.animate().alpha(0f).setDuration(150).setInterpolator(CubicBezierInterpolator.EASE_BOTH).withEndAction(() -> dropDownContainer.setVisibility(GONE));
        headerAnimator.start();

        if (releaseCamera) {
            final CameraViewInternal view = cameraView;
            // saves the last frame for the camera cell, which shows it instead of the live preview
            hideCamera(true);
            if (view != null) {
                // the switch moves and fades only the shown camera: the released one would stay over it, frozen
                view.setVisibility(INVISIBLE);
            }
        } else {
            pauseCameraPreview();
        }
    }

    private void pauseCameraPreview() {
        cameraPreviewPausedForViewer = true;
        updateCameraPreviewVisibility();
        try {
            if (cameraView != null) {
                CameraController.getInstance().stopPreview(cameraView.getCameraSessionObject());
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void resumeCameraPreview() {
        cameraPreviewPausedForViewer = false;
        try {
            checkCamera(false);
            if (cameraView != null) {
                CameraController.getInstance().startPreview(cameraView.getCameraSessionObject());
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void onPhotoEditModeChanged(boolean isEditMode) {
//        if (needCamera && !noCameraPermissions) {
//            if (isEditMode) {
//                if (cameraView != null) {
//                    isCameraFrontfaceBeforeEnteringEditMode = cameraView.isFrontface();
//                    hideCamera(true);
//                }
//            } else {
//                afterCameraInitRunnable = () -> {
//                    pauseCameraPreview();
//                    afterCameraInitRunnable = null;
//                    isCameraFrontfaceBeforeEnteringEditMode = null;
//                };
//                showCamera();
//            }
//        }
    }

    public void pauseCamera(boolean pause) {
        cameraPreviewExternallyPaused = pause;
        if (pause) {
            cancelCameraVisibilityWork();
            openCameraWhenReady = false;
        }
        if (needCamera && !noCameraPermissions) {
            if (pause) {
                if (cameraView != null) {
                    isCameraFrontfaceBeforeEnteringEditMode = cameraView.isFrontface();
                    hideCamera(true);
                }
            } else {
//                afterCameraInitRunnable = () -> {
//                    pauseCameraPreview();
//                    afterCameraInitRunnable = null;
//                    isCameraFrontfaceBeforeEnteringEditMode = null;
//                };
                showCamera();
            }
        }
    }

    @Override
    public void onHidden() {
        if (cameraView != null) {
            cameraView.setVisibility(GONE);
        }
        boolean resetSpoilers = false;
        for (Map.Entry<Object, Object> en : pickerSelectedPhotos.entrySet()) {
            if (en.getValue() instanceof MediaController.PhotoEntry) {
                MediaController.PhotoEntry entry = (MediaController.PhotoEntry) en.getValue();
                if (entry.isAttachSpoilerRevealed) {
                    entry.isAttachSpoilerRevealed = false;
                    resetSpoilers = true;
                }
            }
        }
        // Avoid rebinding the entire grid behind the new attachment tab.
        if (resetSpoilers) adapter.notifyDataSetChanged();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (lastNotifyWidth != right - left) {
            lastNotifyWidth = right - left;
            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }
        }
        super.onLayout(changed, left, top, right, bottom);
        checkCameraViewPosition();
    }

    public static final int PADDING = 2;
    public static final int GAP = 2;
    /** The gap's share of a cell: the most columns have thinner gaps, up to {@link #GAP} (see gapAt). */


    public int listAdditionalH;
    private int galleryAutomaticExtraPadding;
    private boolean resetGalleryOpeningOffset;
    private boolean galleryOpeningMeasured;
    private int galleryOpeningPadding, galleryOpeningRetries, galleryOpeningGeneration;

    private void beginGalleryOpening() {
        galleryOpeningGeneration++;
        resetGalleryOpeningOffset = parentAlert.usesUnifiedMediaSheet(this);
        galleryOpeningMeasured = false;
        galleryOpeningRetries = 0;
    }
    private int oriGramGallerySavedPosition = RecyclerView.NO_POSITION;
    private int oriGramGallerySavedTop, oriGramGallerySavedItemTop;
    private boolean oriGramGalleryReturning, oriGramGalleryRestorePending;

    // Detached picking state: never retain a View, Activity, or adapter in a chat draft.
    static final class OriGramGalleryDraft {
        final HashMap<Object, Object> photos;
        final ArrayList<Object> order;
        final ArrayList<Object> camera;
        final GalleryPhotoPool pool;
        long albumId;
        int albumKind;
        int position, top, itemTop;

        OriGramGalleryDraft() {
            photos = new HashMap<>(selectedPhotos);
            order = new ArrayList<>(selectedPhotosOrder);
            camera = new ArrayList<>(sharedCameraPhotos);
            final java.util.Set<Object> retained = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            retained.addAll(photos.values());
            pool = photoPool.copyKeeping(retained::contains);
        }

        // Disk decoding must not capture the currently active picker's state.
        OriGramGalleryDraft(HashMap<Object, Object> photos, ArrayList<Object> order,
                            ArrayList<Object> camera, GalleryPhotoPool pool) {
            this.photos = photos;
            this.order = order;
            this.camera = camera;
            this.pool = pool;
        }

        void discard() {
            // Only delete originals that the picker explicitly owns. An external
            // camera may return a path to an existing gallery video.
            for (Object item : camera) {
                if (!(item instanceof MediaController.PhotoEntry)) continue;
                final MediaController.PhotoEntry entry = (MediaController.PhotoEntry) item;
                if (entry.thumbPath != null) {
                    try {
                        new File(entry.thumbPath).delete();
                    } catch (Exception ignore) {}
                }
                if (entry.canDeleteAfter) {
                    entry.deleteAll();
                }
            }
            for (Object item : photos.values()) {
                if (item instanceof MediaController.PhotoEntry) {
                    ((MediaController.PhotoEntry) item).reset();
                }
            }
            photos.clear();
            order.clear();
            camera.clear();
            pool.clear();
        }
    }

    void discardOriGramGallerySelection() {
        takeOriGramGalleryDraft().discard();
    }

    OriGramGalleryDraft takeOriGramGalleryDraft() {
        final OriGramGalleryDraft draft = new OriGramGalleryDraft();
        draft.albumId = selectedAlbumEntry == null ? 0 : selectedAlbumEntry.bucketId;
        draft.albumKind = selectedAlbumEntry == null ? GalleryAlbum.KIND_ALL_MEDIA : selectedAlbumEntry.kind;
        draft.position = oriGramGallerySavedPosition;
        draft.top = oriGramGallerySavedTop;
        draft.itemTop = oriGramGallerySavedItemTop;
        // Transfer selected entries rather than clearSelectedPhotos(): that
        // resets edits and deletes unsent camera files. Unselected gallery
        // rows are not retained by the detached draft.
        pickerSelectedPhotos.clear();
        pickerSelectedPhotosOrder.clear();
        pickerCameraPhotos.clear();
        photoPool = new GalleryPhotoPool();
        return draft;
    }

    void restoreOriGramGalleryDraft(OriGramGalleryDraft draft) {
        // Camera ids are negative and process-local; a restored draft can
        // contain ids allocated before this process started.
        for (Object item : draft.camera) {
            if (item instanceof MediaController.PhotoEntry) {
                int id = ((MediaController.PhotoEntry) item).imageId;
                if (id < 0 && id > Integer.MIN_VALUE) {
                    lastImageId = Math.min(lastImageId, id - 1);
                }
            }
        }
        for (Object key : draft.order) {
            if (key instanceof Integer) {
                int id = (Integer) key;
                if (id < 0 && id > Integer.MIN_VALUE) {
                    lastImageId = Math.min(lastImageId, id - 1);
                }
            }
        }
        pickerSelectedPhotos.clear();
        pickerSelectedPhotos.putAll(draft.photos);
        pickerSelectedPhotosOrder.clear();
        pickerSelectedPhotosOrder.addAll(draft.order);
        pickerCameraPhotos.clear();
        pickerCameraPhotos.addAll(draft.camera);
        photoPool = draft.pool;
        if (gallery != null) pickerPhotoPool().sync(gallery, entry -> pickerSelectedPhotos.containsValue(entry));
        if (dropDownAlbums != null) {
            for (GalleryAlbum album : dropDownAlbums) {
                if (album.bucketId == draft.albumId && album.kind == draft.albumKind) {
                    selectedAlbumEntry = album;
                    break;
                }
            }
        }
        dropDown.setText(selectedAlbumEntry == null || selectedAlbumEntry == galleryAlbumEntry
                ? LocaleController.getString(R.string.ChatGallery) : selectedAlbumEntry.name);
        oriGramGallerySavedPosition = selectedAlbumEntry != null && selectedAlbumEntry.bucketId == draft.albumId
                && selectedAlbumEntry.kind == draft.albumKind
                ? draft.position : RecyclerView.NO_POSITION;
        oriGramGallerySavedTop = draft.top;
        oriGramGallerySavedItemTop = draft.itemTop;
        updateAlbumsDropDown();
        adapter.notifyDataSetChanged();
        cameraAttachAdapter.notifyDataSetChanged();
        restoreOriGramGalleryPosition();
        updatePhotosCounter(false);
        updateHeaderTitle(false);
    }

    void rememberOriGramGalleryPosition() {
        if (!parentAlert.usesUnifiedMediaSheet(this)) return;
        final int position = layoutManager.findFirstVisibleItemPosition();
        final View first = position == RecyclerView.NO_POSITION ? null : layoutManager.findViewByPosition(position);
        if (first == null) return;
        oriGramGallerySavedPosition = position;
        oriGramGallerySavedTop = layoutManager.getDecoratedTop(first);
        oriGramGallerySavedItemTop = getCurrentItemTop();
    }

    void restoreOriGramGalleryPosition() {
        if (oriGramGallerySavedPosition == RecyclerView.NO_POSITION || adapter.getItemCount() == 0) return;
        resetGalleryOpeningOffset = false;
        final int position = Math.min(oriGramGallerySavedPosition, adapter.getItemCount() - 1);
        final View first = layoutManager.findViewByPosition(position);
        if (first != null && layoutManager.getDecoratedTop(first) == oriGramGallerySavedTop) return;
        oriGramGalleryRestorePending = true;
        layoutManager.scrollToPositionWithOffset(position, oriGramGallerySavedTop - gridView.getPaddingTop());
    }

    boolean isOriGramGalleryOpening() {
        return resetGalleryOpeningOffset && !oriGramGalleryRestorePending;
    }

    int getOriGramNativeOpeningItemTop() {
        final int padding = resetGalleryOpeningOffset && galleryOpeningMeasured
                ? galleryOpeningPadding : gridView.getPaddingTop() - galleryAutomaticExtraPadding;
        return Math.max(dp(7), padding - listAdditionalH);
    }

    int getOriGramSavedItemTop() {
        return oriGramGallerySavedPosition == RecyclerView.NO_POSITION ? getCurrentItemTop() : oriGramGallerySavedItemTop;
    }

    boolean isOriGramGalleryReturning() {
        return oriGramGalleryReturning;
    }

    void finishOriGramGalleryReturn() {
        oriGramGalleryReturning = false;
    }

    @Override
    public void onPreMeasure(int availableWidth, int availableHeight) {
        ignoreLayout = true;
        final int sheetReserve = parentAlert.getMediaSheetReserve(this);
        ((FrameLayout.LayoutParams) getLayoutParams()).topMargin = sheetReserve;
        if (isZooming() && (availableWidth != lastAvailableWidth || availableHeight != lastAvailableHeight)) {
            gridZoom.cancel();
        }
        lastAvailableWidth = availableWidth;
        lastAvailableHeight = availableHeight;
        int oldItemsPerRow = itemsPerRow;
        if (!isZooming()) {
            // while zooming the count is the zoom's layout
            itemsPerRow = restingColumns();
        }

        listAdditionalH = parentAlert.getSafeInsetBottom() + dp(48);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) gridView.getLayoutParams();
        lp.topMargin = -listAdditionalH;

        final boolean spacingChanged = gridSpacing.update(availableWidth, dp(PADDING), itemsPerRow, gapAt(itemsPerRow));
        itemSize = gridSpacing.getCellSize();
        if (spacingChanged && !gridView.isComputingLayout()) gridView.invalidateItemDecorations();

        // the cells take their size from the layout; the columns move the camera's space row (a position per column count)
        if (oldItemsPerRow != itemsPerRow) {
            AndroidUtilities.runOnUIThread(() -> adapter.notifyDataSetChanged());
        }

        configureMosaic(!isZooming() && OriGramMediaPickerSettings.mosaicEnabled(itemsPerRow), oldItemsPerRow == itemsPerRow);
        oriGramGridContentHeight = gridContentHeight(itemsPerRow, itemSize, true);
        final int insetsTop = parentAlert.getHeaderRowHeight(); // + parentAlert.getSafeInsetTop();
        final int newSize = gridExtraSpaceFor(itemsPerRow, itemSize, availableHeight - sheetReserve, true);
        if (gridExtraSpace != newSize && !isZooming()) {
            gridExtraSpace = newSize;
            adapter.notifyDataSetChanged();
        }
        int paddingTop;
        if (parentAlert.isLandscapeSheet()) {
            paddingTop = (int) (availableHeight / 3.5f);
        } else {
            paddingTop = (availableHeight / 5 * 2);
        }
        paddingTop += insetsTop;
        paddingTop -= dp(52);
        paddingTop += listAdditionalH;
        paddingTop -= sheetReserve;
        if (paddingTop < 0) {
            paddingTop = 0;
        }
        final int nativePadding = paddingTop;
        int openingPadding = nativePadding;
        if (parentAlert.usesUnifiedMediaSheet(this)) {
            openingPadding = parentAlert.getGalleryOpeningPadding(availableHeight, nativePadding, listAdditionalH, sheetReserve);
            paddingTop = parentAlert.getGalleryAutomaticPadding(availableHeight, openingPadding, listAdditionalH, sheetReserve);
        }
        final int extraPadding = paddingTop - openingPadding;
        // Keep the original opening position inside the longer scroll range.
        // Do not change the user's scroll position on subsequent measures.
        final boolean resetOpening = !oriGramGalleryRestorePending && (resetGalleryOpeningOffset || galleryAutomaticExtraPadding != extraPadding && gridView.getChildCount() == 0);
        if (resetOpening) {
            galleryOpeningPadding = openingPadding;
            galleryOpeningMeasured = true;
            layoutManager.scrollToPositionWithOffset(0, -extraPadding);
        }
        galleryAutomaticExtraPadding = extraPadding;
        // the bottom padding is listPaddingBottom + 48dp (the grid's -48dp bottom margin): compared as set, not re-set on every measure
        final int paddingLeft = gridSpacing.getPaddingLeft();
        final int paddingRight = gridSpacing.getPaddingRight();
        if (gridView.getPaddingTop() != paddingTop || gridView.getPaddingBottom() != listPaddingBottom + dp(48)
            || gridView.getPaddingLeft() != paddingLeft || gridView.getPaddingRight() != paddingRight) {
            // IME room and the automatic opening spacer are independent. A
            // padding relayout must not reposition the first visible grid row
            // while keyboard pinning or the next user gesture is moving it.
            int anchorPosition = RecyclerView.NO_POSITION;
            int anchorTop = 0;
            if (!oriGramGalleryRestorePending && !resetOpening
                    && parentAlert.usesUnifiedMediaSheet(this)
                    && (parentAlert.isOriGramGalleryKeyboardRelayout()
                    || gridView.getPaddingBottom() != listPaddingBottom + dp(48))) {
                final View anchor = gridView.getChildCount() > 0 ? gridView.getChildAt(0) : null;
                if (anchor != null) {
                    anchorPosition = gridView.getChildAdapterPosition(anchor);
                    anchorTop = layoutManager.getDecoratedTop(anchor);
                }
            }
            gridView.setPadding(paddingLeft, paddingTop, paddingRight, listPaddingBottom + dp(48));
            if (anchorPosition != RecyclerView.NO_POSITION && anchorPosition < adapter.getItemCount()) {
                layoutManager.scrollToPositionWithOffset(anchorPosition, anchorTop - paddingTop);
            }
        }
        if (oriGramGalleryRestorePending && oriGramGallerySavedPosition != RecyclerView.NO_POSITION && adapter.getItemCount() > 0) {
            layoutManager.scrollToPositionWithOffset(Math.min(oriGramGallerySavedPosition, adapter.getItemCount() - 1),
                    oriGramGallerySavedTop - paddingTop);
        }
        dropDown.setTextSize(17);
        ignoreLayout = false;
    }

    /** The screen's own column count: 3, 4 where it is wide. */
    private int baseColumns() {
        return parentAlert.isLargeScreen() || parentAlert.isWindowLandscape() ? 4 : 3;
    }

    /** The count the grid rests at: the screen's own, changed by the user's zoom (kept as a change, so it follows the screen). */
    private int restingColumns() {
        return org.telegram.messenger.OriGramMediaPickerSettings.columns(baseColumns());
    }

    /** The gap between the cells at {@code columns}: smaller with smaller cells, {@link #GAP} at most. */
    private int gapAt(int columns) {
        return OriGramMediaPickerSettings.gridGap(lastAvailableWidth, dp(PADDING), columns, dp(GAP));
    }

    private void configureMosaic(boolean enabled, boolean preserveAnchor) {
        enabled = enabled && mediaEnabled && !noGalleryPermissions && itemSize > 0;
        int spanCount = enabled ? itemsPerRow * (itemSize + gridSpacing.getGap()) : itemsPerRow;
        if (mosaicActive == enabled && layoutManager.getSpanCount() == spanCount) return;
        int anchor = preserveAnchor ? layoutManager.findFirstVisibleItemPosition() : RecyclerView.NO_POSITION;
        View first = anchor == RecyclerView.NO_POSITION ? null : layoutManager.findViewByPosition(anchor);
        int top = first == null ? 0 : layoutManager.getDecoratedTop(first) - gridView.getPaddingTop();
        mosaicActive = enabled;
        mosaicGeometry = null;
        layoutManager.setSpanCount(spanCount);
        if (!gridView.isComputingLayout()) gridView.invalidateItemDecorations();
        for (int i = 0; i < gridView.getChildCount(); i++) gridView.getChildAt(i).requestLayout();
        if (first != null) layoutManager.scrollToPositionWithOffset(anchor, top);
    }

    private GridMosaicLayout mosaicGeometry() {
        if (!mosaicActive || adapter == null) return null;
        final int count = Math.max(0, adapter.getItemCount() - 1);
        final int header = adapter.hasCamera && noCameraPermissions ? 1 : 0;
        final int cameraCount = pickerCameraPhotos.size(), prefix = adapter.photoPrefix();
        final boolean space = adapter.hasCameraSpaceRow;
        final int gap = gridSpacing.getGap();
        if (mosaicGeometry == null || mosaicAlbum != selectedAlbumEntry || mosaicCount != count
                || mosaicColumns != itemsPerRow || mosaicSize != itemSize || mosaicGap != gap
                || mosaicCameraCount != cameraCount || mosaicHeader != header || mosaicPrefix != prefix || mosaicCameraSpace != space) {
            mosaicAlbum = selectedAlbumEntry;
            mosaicCount = count;
            mosaicColumns = itemsPerRow;
            mosaicSize = itemSize;
            mosaicGap = gap;
            mosaicCameraCount = cameraCount;
            mosaicHeader = header;
            mosaicPrefix = prefix;
            mosaicCameraSpace = space;
            mosaicGeometry = new GridMosaicLayout(count, itemsPerRow, itemSize, gap, header, cameraPermissionRowHeight(), position -> {
                int index = adapter.photoIndexOf(position);
                if (index < 0) return 0;
                if (index < cameraCount) {
                    MediaController.PhotoEntry photo = (MediaController.PhotoEntry) pickerCameraPhotos.get(index);
                    return GridMosaicLayout.aspect(photo.width, photo.height, photo.isVideo && photo.videoOrientation >= 0 ? photo.videoOrientation : photo.orientation);
                }
                GalleryItem item = selectedAlbumEntry.items[index - cameraCount];
                return GridMosaicLayout.aspect(item.width, item.height, item.orientation);
            });
        }
        return mosaicGeometry;
    }

    private int mosaicCellHeight(int position) {
        GridMosaicLayout geometry = mosaicGeometry();
        return geometry == null ? 0 : geometry.height(position);
    }

    private int gridContentHeight(int columns, int cellSize, boolean allowMosaic) {
        if (noGalleryPermissions) return dp(400);
        GridMosaicLayout geometry = allowMosaic && columns == itemsPerRow ? mosaicGeometry() : null;
        if (geometry != null) return geometry.contentHeight();
        return (int) Math.ceil(gridPositionsFor(columns) / (float) columns) * (cellSize + gapAt(columns));
    }

    private int cameraPermissionRowHeight() {
        return dp(44 + 10 + 10 - 8);
    }

    /**
     * The space under the grid's last row at {@code columns} (its last position, full width): the grid reaches past the
     * screen's bottom with the sheet at its top.
     */
    private int gridExtraSpaceFor(int columns, int cellSize, int availableHeight, boolean allowMosaic) {
        final int contentSize = gridContentHeight(columns, cellSize, allowMosaic);
        // the layout sits under the status bar; the list's content ends above its bottom padding (the tabs' room, the
        // keyboard's): with the space the list stops where the cells rest under the header with the sheet at the top
        final int layoutHeight = availableHeight - (occupyStatusBar ? 0 : parentAlert.getSafeInsetTop());
        final int cellsTop = parentAlert.getHeaderRowHeight() + dp(6);
        return Math.max(0, layoutHeight - listPaddingBottom - cellsTop - contentSize);
    }

    /** The grid's positions before its extra space at {@code columns}: the camera's space row is there past one row. */
    private int gridPositionsFor(int columns) {
        final int count = adapter.getItemCount() - 1;
        if (!mediaEnabled || noGalleryPermissions || !adapter.hasCamera || noCameraPermissions) {
            return count;
        }
        return adapter.photosEndRow + (adapter.photosEndRow > columns ? 1 : 0);
    }

    private boolean isZooming() {
        return gridZoom != null && gridZoom.isActive();
    }

    /** The list at rest with the sheet's top in the header's zone: the sheet goes up under the header. */
    private void snapSheetTop() {
        if (gridView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE || gridView.isLayoutRequested()) {
            return;
        }
        int offset = parentAlert.getSheetHeaderOffset();
        int backgroundPaddingTop = parentAlert.getBackgroundPaddingTop();
        int top = parentAlert.getSheetMetrics().itemTop[0] - backgroundPaddingTop - offset;
        // the caption above is already in the sheet's header offset
        if (top + backgroundPaddingTop < parentAlert.getHeaderRowHeight()) {
            RecyclerListView.Holder holder = (RecyclerListView.Holder) gridView.findViewHolderForAdapterPosition(0);
            if (holder != null && holder.itemView.getTop() > getTopScrollOffset()) {
                gridView.smoothScrollBy(0, holder.itemView.getTop() - getTopScrollOffset());
            }
        }
    }

    /** Cells derive their overlay sizes from the actual displayed width, including intermediate pinch frames. */
    private void updateCellScales() {
        for (int i = 0, count = gridView.getChildCount(); i < count; i++) {
            updateCellScale(gridView.getChildAt(i));
        }
    }

    private void updateCellScale(View child) {
        if (!(child instanceof GridZoomCell)) {
            return;
        }
        if (!isZooming()) {
            ((GridZoomCell) child).setZoomScale(1f, 1f);
        } else if (child.getWidth() > 0) {
            ((GridZoomCell) child).setZoomScale(gridZoom.getModel().getCell() / child.getWidth(), 1f);
        }
    }

    /** The zoom model's key of a grid child: a photo's index, the camera tile, the avatar cell, the camera access row. */
    private int zoomKeyOf(View child) {
        if (!(child.getLayoutParams() instanceof RecyclerView.LayoutParams)) {
            return GridZoomModel.KEY_NONE;
        }
        final RecyclerView.ViewHolder holder = gridView.getChildViewHolder(child);
        if (holder == null) {
            return GridZoomModel.KEY_NONE;
        }
        switch (holder.getItemViewType()) {
            case 0: {
                // the position as of the data now (a change moves cells before it rebinds them), not the bound index
                final int position = holder.getAdapterPosition();
                if (position == RecyclerView.NO_POSITION) {
                    return GridZoomModel.KEY_NONE;
                }
                final int index = adapter.photoIndexOf(position);
                return index >= 0 && index < adapter.photosEndRow - adapter.photosStartRow ? index : GridZoomModel.KEY_NONE;
            }
            case 1:
                return GridZoomModel.KEY_TILE;
            case VIEW_TYPE_AVATAR_CONSTRUCTOR:
                return GridZoomModel.leadKey(0);
            case PhotoAttachAdapter.VIEW_TYPE_CAMERA_PERMISSION_BUTTON:
                return GridZoomModel.KEY_HEADER;
        }
        return GridZoomModel.KEY_NONE;
    }

    /** How the zoom draws the grid: the camera's tile, the first row's corners on the sheet. */
    private final class GridZoomDrawing implements GridZoomRenderer.Host {
        @Override public boolean useSoftGridOpacity() {
            return org.telegram.messenger.OriGramMediaPickerSettings.softTransition();
        }

        @Override
        public int keyOf(@NonNull View child) {
            return zoomKeyOf(child);
        }

        @Override
        public void drawChild(@NonNull Canvas canvas, @NonNull View child, long drawingTime) {
            gridView.drawChild(canvas, child, drawingTime);
        }

        @Override
        public void drawTile(@NonNull Canvas canvas, float left, float top, float width, float height, boolean capture) {
            cameraViewItemDecoration.drawZoomedTile(canvas, left, top, width, height, capture);
        }

        @Override
        public int getFirstRowCornerRadius() {
            // the cells there change all the time, their own rounded outlines are off (see bindCellOutline)
            return dp(RADIUS);
        }

        @Override
        public int getBackgroundColor() {
            return parentAlert.getSheetBackgroundColor();
        }
    }

    /**
     * The grid's side of the zoom. While it is active the sheet, the fast scroll, the gallery's updates and the camera
     * cell's outline stay as they were; the grid is laid out at the zoom's counts (the camera's space row moves, the
     * cells take their size from the layout) and drawn by its model.
     */
    private final class GridZoomHost implements GridZoomController.Host {
        @Override public boolean isPinchEnabled() {
            return org.telegram.messenger.OriGramMediaPickerSettings.pinchEnabled();
        }
        @Override public boolean useSoftPinchTransition() {
            return org.telegram.messenger.OriGramMediaPickerSettings.softTransition();
        }
        @Override public boolean useClassicPinchTransition() {
            return org.telegram.messenger.OriGramMediaPickerSettings.classicTransition();
        }
        @Override public void onPinchColumnChanged(int columns) {
            org.telegram.messenger.OriGramMediaPickerSettings.tick(gridView);
        }

        @Override
        public boolean canZoom(float x, float y) {
            return mediaEnabled && !noGalleryPermissions && selectedAlbumEntry != null && lastAvailableWidth > 0
                && !cameraOpened && !cameraAnimationInProgress && !isHidden
                && !parentAlert.isDismissed() && parentAlert.getCurrentAttachLayout() == ChatAttachAlertPhotoLayout.this && parentAlert.getNextAttachLayout() == null
                // the keyboard lifts the grid
                && gridView.getTranslationY() == 0
                && !gridView.getFastScroll().isPressed() && !gridView.getFastScroll().isMoving
                && !PhotoViewer.getInstance().isVisible();
        }

        @Override
        public void fillModel(@NonNull GridZoomModel model) {
            adapter.getItemCount();
            final boolean cameraRow = adapter.hasCamera;
            final int header = cameraRow && noCameraPermissions ? cameraPermissionRowHeight() : 0;
            final int lead = showAvatarConstructor ? 1 : 0;
            final int items = Math.max(0, adapter.photosEndRow - adapter.photosStartRow);
            model.setContent(cameraRow && !noCameraPermissions, lead, items, header, gridView.getPaddingBottom());
            for (int n = model.minColumns; n <= model.maxColumns; n++) {
                zoomSpacing.update(lastAvailableWidth, dp(PADDING), n, gapAt(n));
                final int cell = zoomSpacing.getCellSize();
                model.setColumnState(n, cell, zoomSpacing.getGap(), zoomSpacing.getPaddingLeft(), zoomSpacing.getContentWidth(), gridExtraSpaceFor(n, cell, lastAvailableHeight, false));
            }
        }

        @Override
        public int getLayoutColumns() {
            return itemsPerRow;
        }

        @Override
        public int keyOf(@NonNull View child) {
            return zoomKeyOf(child);
        }

        @Nullable
        @Override
        public Object identityOf(int key) {
            if (key < 0) {
                return null;
            }
            final int cameraCount = pickerCameraPhotos.size();
            if (key < cameraCount) {
                return pickerCameraPhotos.get(key);
            }
            final int index = key - cameraCount;
            return selectedAlbumEntry != null && index < selectedAlbumEntry.items.length ? selectedAlbumEntry.items[index] : null;
        }

        @Override
        public int findKey(@NonNull Object identity) {
            if (identity instanceof GalleryItem) {
                if (selectedAlbumEntry != null) {
                    final GalleryItem item = (GalleryItem) identity;
                    final GalleryItem[] items = selectedAlbumEntry.items;
                    for (int i = 0; i < items.length; i++) {
                        if (items[i] == item || items[i].sameRow(item)) {
                            return pickerCameraPhotos.size() + i;
                        }
                    }
                }
                return GridZoomModel.KEY_NONE;
            }
            final int index = pickerCameraPhotos.indexOf(identity);
            return index >= 0 ? index : GridZoomModel.KEY_NONE;
        }

        @Override
        public boolean isCellsTopFixed() {
            // the sheet's top follows the grid's first row until it is pinned under the header
            final RecyclerView.ViewHolder first = gridView.findViewHolderForAdapterPosition(0);
            return first != null && first.itemView.getTop() > getTopScrollOffset();
        }

        @Override
        public float getMaxCellsTop() {
            return getTopScrollOffset() + gridZoom.getModel().getHeaderHeight();
        }

        @Override
        public void applyColumns(int columns, float cellsTop, int key, float keyTop) {
            adapter.getItemCount();
            final int old = itemsPerRow;
            final boolean oldSpace = adapter.hasCameraSpaceRow;
            itemsPerRow = columns;
            adapter.getItemCount();
            final boolean newSpace = adapter.hasCameraSpaceRow;

            gridSpacing.update(lastAvailableWidth, dp(PADDING), columns, gapAt(columns));
            itemSize = gridSpacing.getCellSize();
            configureMosaic(false, false);
            final int paddingLeft = gridSpacing.getPaddingLeft(), paddingRight = gridSpacing.getPaddingRight();
            if (gridView.getPaddingLeft() != paddingLeft || gridView.getPaddingRight() != paddingRight) {
                gridView.setPadding(paddingLeft, gridView.getPaddingTop(), paddingRight, gridView.getPaddingBottom());
            }
            // the camera's space row is the position at the count: it moves, the cells keep their binding
            if (old != columns) {
                if (oldSpace && newSpace) {
                    adapter.notifyItemMoved(old, columns);
                } else if (oldSpace) {
                    adapter.notifyItemRemoved(old);
                } else if (newSpace) {
                    adapter.notifyItemInserted(columns);
                }
            }
            final int extra = gridExtraSpaceFor(columns, itemSize, lastAvailableHeight, false);
            if (extra != gridExtraSpace) {
                gridExtraSpace = extra;
                adapter.notifyItemChanged(adapter.getItemCount() - 1);
            }

            final int firstCell = adapter.hasCamera ? 1 : 0;
            int position;
            float top;
            if (key >= 0) {
                // Convert using the same mapping as binding, but defer the space-row adjustment below.
                position = adapter.photoPrefix() + key;
                top = keyTop;
            } else if (key <= GridZoomModel.leadKey(0)) {
                position = firstCell + (GridZoomModel.leadKey(0) - key);
                top = keyTop;
            } else {
                position = 0;
                top = cellsTop - gridZoom.getModel().getHeaderHeight();
            }
            if (position > 0 && newSpace && position >= columns) {
                position++;
            }
            layoutManager.scrollToPositionWithOffset(position, Math.round(top) - gridView.getPaddingTop());
        }

        @Override
        public void cancelClicks() {
            gridView.cancelClickRunnables(true);
        }

        @Override
        public void onZoomStart() {
            zoomBaseColumns = baseColumns();
            // The existing pinch engine uses a square intermediate lattice; restore aspect-aware rows on settle.
            configureMosaic(false, true);
            // the fast scroll takes no touch while zooming: a finger on it would take the pinch's from the list
            final RecyclerListView.FastScroll fastScroll = gridView.getFastScroll();
            if (fastScroll.getAlpha() > 0) {
                animateFastScrollAlpha(0f);
                fastScrollAlphaAnimator.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (isZooming()) {
                            fastScroll.setIsVisible(false);
                        }
                    }
                });
            } else {
                fastScroll.setIsVisible(false);
            }
            applyCameraViewPosition();
            for (int i = 0, count = gridView.getChildCount(); i < count; i++) {
                final View child = gridView.getChildAt(i);
                if (child instanceof PhotoAttachPhotoCell) {
                    child.setClipToOutline(false);
                }
            }
            gridView.invalidate();
            invalidateGlass();
        }

        @Override
        public void onZoomFrame() {
            updateCellScales();
            invalidateGlass();
        }

        @Override
        public void onZoomEnd(int columns, boolean changed) {
            if (changed) {
                // against the base the zoom started at: a cancel by a rotation ends it after the base has changed
                final int change = columns - zoomBaseColumns;
                final SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
                if (change == 0) {
                    editor.remove(COLUMNS_CHANGE_KEY);
                } else {
                    editor.putInt(COLUMNS_CHANGE_KEY, change);
                }
                editor.apply();
            }
            for (int i = 0, count = gridView.getChildCount(); i < count; i++) {
                final View child = gridView.getChildAt(i);
                if (child instanceof PhotoAttachPhotoCell && child.getTag() instanceof Integer) {
                    adapter.bindCellOutline((PhotoAttachPhotoCell) child, (Integer) child.getTag());
                }
            }
            if (adapter.getTotalItemsCount() > SHOW_FAST_SCROLL_MIN_COUNT && parentAlert.pinnedToTop) {
                animateFastScrollAlpha(1f);
            }
            updateCellScales();
            gridView.post(() -> {
                if (!isZooming()) {
                    configureMosaic(OriGramMediaPickerSettings.mosaicEnabled(itemsPerRow), true);
                    ChatAttachAlertPhotoLayout.this.requestLayout();
                }
            });
            checkCameraViewPosition();
            parentAlert.updateLayout(ChatAttachAlertPhotoLayout.this, false, 0);
            applyPendingGallery();
            gridView.invalidate();
            invalidateGlass();
            snapSheetTop();
        }

        @Override
        public void onListReleased() {
            snapSheetTop();
        }
    }

    @Override
    public boolean canDismissWithTouchOutside() {
        return !cameraOpened;
    }

    @Override
    public void onKeyboardTransitionStart(boolean visible) {
        super.onKeyboardTransitionStart(visible);
        checkCameraViewPosition();
        if (cameraView != null) {
            cameraView.invalidateOutline();
            cameraView.invalidate();
        }
    }

    @Override
    public void onContainerTranslationUpdated() {
        checkCameraViewPosition();
        if (cameraView != null) {
            cameraView.invalidateOutline();
            cameraView.invalidate();
        }
        invalidate();
    }

    @Override
    public void onOpenAnimationEnd() {
        checkCamera(parentAlert != null && parentAlert.baseFragment instanceof ChatActivity);
    }

    @Override
    public void onDismissWithButtonClick(int item) {
        hideCamera(item != 0 && item != 2);
    }

    @Override
    public boolean onDismiss() {
        if (gridView != null && gridView.getFastScroll() != null) gridView.getFastScroll().cancelInertia();
        if (cameraAnimationInProgress) {
            return true;
        }
        if (cameraOpened) {
            closeCamera(true);
            return true;
        }
        if (gridZoom != null) {
            gridZoom.cancel();
        }
        hideCamera(true);
        return false;
    }

    @Override
    public boolean onSheetKeyDown(int keyCode, KeyEvent event) {
        if (cameraOpened && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_HEADSETHOOK || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
            if (!awaitingHeaderCameraFrame) shutterButton.getDelegate().shutterReleased();
            return true;
        }
        return false;
    }

    @Override
    public boolean onContainerViewTouchEvent(MotionEvent event) {
        if (cameraAnimationInProgress || awaitingHeaderCameraFrame) {
            return true;
        } else if (cameraOpened) {
            return processTouchEvent(event);
        }
        return false;
    }

    @Override
    public boolean onCustomMeasure(View view, int width, int height) {
        boolean isPortrait = width < height;
        if (view == cameraView) {
            if (cameraOpened && !cameraAnimationInProgress) {
                cameraView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                return true;
            }
        } else if (view == cameraPanel) {
            if (isPortrait) {
                cameraPanel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(dp(126), View.MeasureSpec.EXACTLY));
            } else {
                cameraPanel.measure(View.MeasureSpec.makeMeasureSpec(dp(126), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            }
            return true;
        } else if (view == zoomControlView) {
            if (isPortrait) {
                zoomControlView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(dp(50), View.MeasureSpec.EXACTLY));
            } else {
                zoomControlView.measure(View.MeasureSpec.makeMeasureSpec(dp(50), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            }
            return true;
        } else if (view == cameraPhotoRecyclerView) {
            cameraPhotoRecyclerViewIgnoreLayout = true;
            if (isPortrait) {
                cameraPhotoRecyclerView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(dp(80), View.MeasureSpec.EXACTLY));
                if (cameraPhotoLayoutManager.getOrientation() != LinearLayoutManager.HORIZONTAL) {
                    cameraPhotoRecyclerView.setPadding(dp(8), 0, dp(8), 0);
                    cameraPhotoLayoutManager.setOrientation(LinearLayoutManager.HORIZONTAL);
                    cameraAttachAdapter.notifyDataSetChanged();
                }
            } else {
                cameraPhotoRecyclerView.measure(View.MeasureSpec.makeMeasureSpec(dp(80), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                if (cameraPhotoLayoutManager.getOrientation() != LinearLayoutManager.VERTICAL) {
                    cameraPhotoRecyclerView.setPadding(0, dp(8), 0, dp(8));
                    cameraPhotoLayoutManager.setOrientation(LinearLayoutManager.VERTICAL);
                    cameraAttachAdapter.notifyDataSetChanged();
                }
            }
            cameraPhotoRecyclerViewIgnoreLayout = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean onCustomLayout(View view, int left, int top, int right, int bottom) {
        int width = (right - left);
        int height = (bottom - top);
        boolean isPortrait = width < height;
        int navbar = parentAlert.getSafeInsetBottom();
        if (!isPortrait) {
            // the edge to edge window spans under a navigation bar or a cutout at the side: the controls keep off it
            right -= parentAlert.getSafeInsetRight();
        }
        if (view == cameraPanel) {
            if (isPortrait) {
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    cameraPanel.layout(0, bottom - dp(126 + 96) - navbar, width, bottom - dp(96) - navbar);
                } else {
                    cameraPanel.layout(0, bottom - dp(126) - navbar, width, bottom - navbar);
                }
            } else {
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    cameraPanel.layout(right - dp(126 + 96) - navbar, 0, right - dp(96), height - navbar);
                } else {
                    cameraPanel.layout(right - dp(126) - navbar, 0, right, height - navbar);
                }
            }
            return true;
        } else if (view == zoomControlView) {
            if (isPortrait) {
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    zoomControlView.layout(0, bottom - dp(126 + 96 + 38 + 50) - navbar, width, bottom - dp(126 + 96 + 38) - navbar);
                } else {
                    zoomControlView.layout(0, bottom - dp(126 + 50) - navbar, width, bottom - dp(126) - navbar);
                }
            } else {
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    zoomControlView.layout(right - dp(126 + 96 + 38 + 50) - navbar, 0, right - dp(126 + 96 + 38), height - navbar);
                } else {
                    zoomControlView.layout(right - dp(126 + 50) - navbar, 0, right - dp(126), height - navbar);
                }
            }
            return true;
        } else if (view == counterTextView) {
            int cx;
            int cy;
            if (isPortrait) {
                cx = (width - counterTextView.getMeasuredWidth()) / 2;
                cy = bottom - dp(113 + 16 + 38);
                counterTextView.setRotation(0);
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    cy -= dp(96);
                }
                cy -= navbar;
            } else {
                cx = right - dp(113 + 16 + 38);
                cy = height / 2 + counterTextView.getMeasuredWidth() / 2;
                counterTextView.setRotation(-90);
                if (cameraPhotoRecyclerView.getVisibility() == View.VISIBLE) {
                    cx -= dp(96);
                }
            }
            counterTextView.layout(cx, cy, cx + counterTextView.getMeasuredWidth(), cy + counterTextView.getMeasuredHeight());
            return true;
        } else if (view == cameraPhotoRecyclerView) {
            if (isPortrait) {
                int cy = height - dp(88) - navbar;
                view.layout(0, cy, view.getMeasuredWidth(), cy + view.getMeasuredHeight());
            } else {
                int cx = left + width - dp(88);
                view.layout(cx, 0, cx + view.getMeasuredWidth(), view.getMeasuredHeight());
            }
            return true;
        }
        return false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.cameraInitied) {
            checkCamera(false);
        } else if (id == NotificationCenter.onRequestPermissionResultReceived && parentAlert.articlePicker && args.length >= 3) {
            final int requestCode = (Integer) args[0];
            final int[] results = (int[]) args[2];
            if (requestCode == ChatAttachAlert.REQUEST_ARTICLE_CAMERA_PERMISSION) {
                onHeaderCameraPermissionResult(results != null && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED);
            } else if (requestCode == BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE && parentAlert.isShowing() && !parentAlert.isDismissed()) {
                checkStorage();
            }
        }
    }

    private class PhotoAttachAdapter extends RecyclerListView.FastScrollAdapter {
        private static final int VIEW_TYPE_CELL_PERMISSION = 3;
        private static final int VIEW_TYPE_CAMERA_PERMISSION_BUTTON = 8;
        private static final int VIEW_TYPE_EMPTY = 7;

        private final Context mContext;
        private final boolean needCamera;
        private boolean hasCamera;
        private boolean hasCameraSpaceRow;
        private final ArrayList<RecyclerListView.Holder> viewsCache = new ArrayList<>(8);
        private int itemsCount;
        private int photosStartRow;
        private int photosEndRow;

        public PhotoAttachAdapter(Context context, boolean camera) {
            mContext = context;
            needCamera = camera;
        }

        private boolean needsCameraTile() {
            return needCamera && !hasHeaderCamera();
        }

        public void createCache() {
            for (int a = 0; a < 8; a++) {
                viewsCache.add(createHolder());
            }
        }

        private boolean isInFastScroll;

        @Override
        public boolean supportsFastScrollInertia(RecyclerListView listView) {
            return listView == gridView;
        }

        @Override
        public void onStartFastScroll() {
            super.onStartFastScroll();
            isInFastScroll = true;
            parentAlert.beginOriGramGalleryFastScroll(ChatAttachAlertPhotoLayout.this);
            showGalleryScrollThumb();
        }

        @Override
        public void onFinishFastScroll(RecyclerListView listView) {
            super.onFinishFastScroll(listView);
            isInFastScroll = false;
            if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                updateSheetFastScroll(parentAlert.getSheetMetrics());
                scheduleGalleryScrollThumbHide();
            }
            if (listView != null) {
                for (int a = 0, N = listView.getChildCount(); a < N; a++) {
                    final View child = listView.getChildAt(a);
                    if (child instanceof PhotoAttachPhotoCell) {
                        ((PhotoAttachPhotoCell) child).onParentFastScrollFinished();
                    }
                    child.invalidate();
                }
            }
        }

        public boolean isInFastScroll() {
            return isInFastScroll;
        }

        /** The first row's outer cells round the grid's top corners; every other cell is a plain square, with no outline. */
        private final ViewOutlineProvider cornerCellOutline = new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                final int rad = dp(RADIUS);
                if (itemsPerRow == 1) {
                    outline.setRoundRect(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight() + rad, rad);
                } else if (isFirstGridCell(view)) {
                    outline.setRoundRect(0, 0, view.getMeasuredWidth() + rad, view.getMeasuredHeight() + rad, rad);
                } else {
                    outline.setRoundRect(-rad, 0, view.getMeasuredWidth(), view.getMeasuredHeight() + rad, rad);
                }
            }
        };

        private boolean isFirstGridCell(View cell) {
            return cell.getTag() instanceof Integer && gridPositionOf((Integer) cell.getTag()) == 0;
        }

        /** The cell's place in the grid: its photo position with the camera and avatar cells before it. */
        private int gridPositionOf(int photoPosition) {
            int position = photoPosition;
            if (needsCameraTile() && selectedAlbumEntry == galleryAlbumEntry && !noCameraPermissions) {
                position++;
            }
            if (showAvatarConstructor) {
                position++;
            }
            return position;
        }

        private void bindCellOutline(PhotoAttachPhotoCell cell, int photoPosition) {
            final int gridPosition = gridPositionOf(photoPosition);
            // while zooming the corners are drawn over the cells (see GridZoomRenderer)
            final boolean corner = this == adapter && !isZooming() && (gridPosition == 0 || gridPosition == itemsPerRow - 1);
            if (corner) {
                cell.setOutlineProvider(cornerCellOutline);
                cell.setClipToOutline(true);
                cell.invalidateOutline();
            } else {
                cell.setClipToOutline(false);
                cell.setOutlineProvider(null);
            }
        }

        public RecyclerListView.Holder createHolder() {
            PhotoAttachPhotoCell cell = new PhotoAttachPhotoCell(mContext, resourcesProvider);
            cell.setFastScrollDelegate(this::isInFastScroll);
            cell.setDelegate(v -> {
                if (!mediaEnabled || parentAlert.avatarPicker != 0 || parentAlert.isPollAttach) {
                    return;
                }
                RecyclerView list = PhotoAttachAdapter.this == adapter ? gridView : cameraPhotoRecyclerView;
                int index = photoIndexOf(list.getChildAdapterPosition(v));
                MediaController.PhotoEntry photoEntry = v.getPhotoEntry();
                MediaController.PhotoEntry currentEntry = getPhotoEntryAtPosition(index);
                if (photoEntry == null || currentEntry == null || photoEntry.imageId != currentEntry.imageId) return;
                if (checkSendMediaEnabled(photoEntry)) {
                    return;
                }
                if (pickerSelectedPhotos.size() + 1 > maxCount()) {
                    BulletinFactory.of(parentAlert.sizeNotifierFrameLayout, resourcesProvider).createErrorBulletin(AndroidUtilities.replaceTags(LocaleController.formatPluralString("BusinessRepliesToastLimit", parentAlert.baseFragment.getMessagesController().config.quickReplyMessagesLimit.get()))).show();
                    return;
                }
                boolean added = !pickerSelectedPhotos.containsKey(photoEntry.imageId);
                if (added && parentAlert.maxSelectedPhotos >= 0 && pickerSelectedPhotos.size() >= parentAlert.maxSelectedPhotos) {
                    if (parentAlert.allowOrder && parentAlert.baseFragment instanceof ChatActivity) {
                        ChatActivity chatActivity = (ChatActivity) parentAlert.baseFragment;
                        TLGen_Chat chat = chatActivity.getCurrentChat();
                        if (chat != null && !ChatObject.hasAdminRights(chat) && chat.slowmode_enabled) {
                            if (alertOnlyOnce != 2) {
                                AlertsCreator.createSimpleAlert(getContext(), LocaleController.getString(R.string.Slowmode), LocaleController.getString(R.string.SlowmodeSelectSendError), resourcesProvider).show();
                                if (alertOnlyOnce == 1) {
                                    alertOnlyOnce = 2;
                                }
                            }
                        }
                    }
                    return;
                }
                int num = added ? pickerSelectedPhotosOrder.size() : -1;
                if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                    v.setChecked(num, added, true);
                } else {
                    v.setChecked(-1, added, true);
                }
                addToSelectedPhotos(photoEntry, index);
                PhotoAttachAdapter other = PhotoAttachAdapter.this == cameraAttachAdapter ? adapter : cameraAttachAdapter;
                int updateIndex = other.adapterPositionOfPhoto(index);
                if (updateIndex != RecyclerView.NO_POSITION) other.notifyItemChanged(updateIndex);
                parentAlert.updateCountButton(added ? 1 : 2);
                cell.setHasSpoiler(photoEntry.hasSpoiler);
                cell.setHighQuality(photoEntry.isHighQuality());
                cell.setStarsPrice(photoEntry.starsAmount, pickerSelectedPhotos.size() > 1);
            });
            return new RecyclerListView.Holder(cell);
        }

        /**
         * What sits at each position, for diffing two states of the grid: the row key for gallery photos,
         * the object for photos just taken, the view type for everything else. Creates no entries.
         */
        Object[] itemKeys() {
            final int count = getItemCount();
            final Object[] keys = new Object[count];
            for (int position = 0; position < count; position++) {
                final int type = getItemViewType(position);
                Object key = null;
                if (type == 0) {
                    int index = photoIndexOf(position);
                    if (index >= 0 && index < pickerCameraPhotos.size()) {
                        key = pickerCameraPhotos.get(index);
                    } else if (selectedAlbumEntry != null && index >= pickerCameraPhotos.size() && index - pickerCameraPhotos.size() < selectedAlbumEntry.items.length) {
                        key = selectedAlbumEntry.items[index - pickerCameraPhotos.size()];
                    }
                }
                keys[position] = key != null ? key : Integer.valueOf(-1 - type);
            }
            return keys;
        }

        // needCamera describes capability; only a camera entry actually present
        // in this adapter may occupy an index. The header camera occupies none.
        private boolean hasCameraEntry() {
            return mediaEnabled && !noGalleryPermissions
                    && needsCameraTile() && selectedAlbumEntry == galleryAlbumEntry;
        }

        private int photoCount() {
            return !mediaEnabled || noGalleryPermissions ? 0 : pickerCameraPhotos.size()
                    + (selectedAlbumEntry == null ? 0 : selectedAlbumEntry.items.length);
        }

        private int photoPrefix() {
            return (hasCameraEntry() ? 1 : 0) + (showAvatarConstructor ? 1 : 0);
        }

        private boolean hasPhotoSpaceRow() {
            return hasCameraEntry() && !noCameraPermissions
                    && photoPrefix() + photoCount() > itemsPerRow;
        }

        /** Adapter positions and media indices are inverse mappings; special cells have no media index. */
        int photoIndexOf(int position) {
            if (position < 0) return RecyclerView.NO_POSITION;
            if (hasPhotoSpaceRow()) {
                if (position == itemsPerRow) return RecyclerView.NO_POSITION;
                if (position > itemsPerRow) position--;
            }
            int index = position - photoPrefix();
            return index >= 0 && index < photoCount() ? index : RecyclerView.NO_POSITION;
        }

        int adapterPositionOfPhoto(int index) {
            if (index < 0 || index >= photoCount()) return RecyclerView.NO_POSITION;
            int position = photoPrefix() + index;
            if (hasPhotoSpaceRow() && position >= itemsPerRow) position++;
            return position;
        }

        private MediaController.PhotoEntry getPhoto(int position) {
            return getPhotoEntryAtPosition(photoIndexOf(position));
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case 0: {
                    final int adapterPosition = position;
                    position = photoIndexOf(position);
                    PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) holder.itemView;
                    if (this == adapter) {
                        cell.setGridSized();
                        cell.setGridHeightProvider(ChatAttachAlertPhotoLayout.this::mosaicCellHeight);
                    } else {
                        cell.setIsVertical(cameraPhotoLayoutManager.getOrientation() == LinearLayoutManager.VERTICAL);
                    }
                    if (parentAlert.avatarPicker != 0 || parentAlert.storyMediaPicker || parentAlert.isPollAttach) {
                        cell.getCheckBox().setVisibility(GONE);
                    } else {
                        cell.getCheckBox().setVisibility(VISIBLE);
                    }

                    MediaController.PhotoEntry photoEntry = getPhotoEntryAtPosition(position);
                    if (photoEntry == null) {
                        cell.setTag(null);
                        cell.getImageView().setTag(null);
                        cell.getImageView().getImageReceiver().clearImage();
                        cell.setChecked(-1, false, false);
                        return;
                    }
                    cell.setPhotoEntry(photoEntry, pickerSelectedPhotos.size() > 1, hasCameraEntry(), adapterPosition == getItemCount() - 1, parentAlert != null && parentAlert.allowLivePhotos);
                    if ((parentAlert.articlePicker || parentAlert.baseFragment instanceof ChatActivity) && parentAlert.allowOrder) {
                        cell.setChecked(pickerSelectedPhotosOrder.indexOf(photoEntry.imageId), pickerSelectedPhotos.containsKey(photoEntry.imageId), false);
                    } else {
                        cell.setChecked(-1, pickerSelectedPhotos.containsKey(photoEntry.imageId), false);
                    }
                    if (!videoEnabled && photoEntry.isVideo) {
                        cell.setAlpha(0.3f);
                    } else if (!photoEnabled && !photoEntry.isVideo) {
                        cell.setAlpha(0.3f);
                    } else {
                        cell.setAlpha(1f);
                    }
                    cell.setUnderColor(parentAlert.getSheetBackgroundColor());
                    cell.getImageView().setTag(position);
                    cell.setTag(position);
                    bindCellOutline(cell, position);
                    break;
                }
                case 1: {
                    PhotoAttachCameraCell cameraCell = (PhotoAttachCameraCell) holder.itemView;
                    cameraCell.setItemSize(itemSize);
                    break;
                }
                case VIEW_TYPE_CELL_PERMISSION: {
                    PhotoAttachPermissionCell cell = (PhotoAttachPermissionCell) holder.itemView;
                    cell.setItemSize(itemSize);
                    cell.setType(needsCameraTile() && noCameraPermissions && position == 0 ? 0 : 1);
                    break;
                }
                case VIEW_TYPE_EMPTY: {
                    GalleryEmptyView cell = (GalleryEmptyView) holder.itemView;
                    cell.setUseAnEmojiVisible(showAvatarConstructor);
                }
            }
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            RecyclerListView.Holder holder;
            switch (viewType) {
                case 0:
                    if (!viewsCache.isEmpty()) {
                        holder = viewsCache.get(0);
                        viewsCache.remove(0);
                    } else {
                        holder = createHolder();
                    }
                    break;
                case 1:
                    holder = new RecyclerListView.Holder(new PhotoAttachCameraCell(mContext));
                    break;
                case 2:
                    holder = new RecyclerListView.Holder(new View(mContext) {
                        @Override
                        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(gridExtraSpace, MeasureSpec.EXACTLY));
                        }
                    });
                    break;
                case VIEW_TYPE_CELL_PERMISSION:
                default:
                    holder = new RecyclerListView.Holder(new PhotoAttachPermissionCell(mContext, resourcesProvider));
                    break;
                case 4:
                    AvatarConstructorPreviewCell avatarConstructorPreviewCell = new AvatarConstructorPreviewCell(mContext, parentAlert.forUser) {
                        @Override
                        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                            // a square as wide as the grid lays it out
                            final int size = MeasureSpec.getSize(widthMeasureSpec);
                            super.onMeasure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
                        }
                    };
                    holder = new RecyclerListView.Holder(avatarConstructorPreviewCell);
                    break;
                case 5:
                    holder = new RecyclerListView.Holder(new View(mContext));
                    break;
                case VIEW_TYPE_EMPTY: {
                    GalleryEmptyView emptyView = new GalleryEmptyView(mContext, parentAlert.currentAccount, parentAlert.forUser);
                    emptyView.setLayoutParams(new RecyclerView.LayoutParams(LayoutHelper.MATCH_PARENT, dp(400)));
                    emptyView.setGravity(Gravity.CENTER);
                    emptyView.isClickable();
                    emptyView.doOnCameraAccess(ChatAttachAlertPhotoLayout.this::openCameraWithPermissionCheck);
                    emptyView.doOnGalleryAccessClick(ChatAttachAlertPhotoLayout.this::requestGalleryPermission);
                    emptyView.doOnEmojiButton(d -> {
                        showAvatarConstructorFragment(null, null, d);
                        parentAlert.dismiss();
                    });
                    holder = new RecyclerListView.Holder(emptyView);
                    break;
                }
                case VIEW_TYPE_CAMERA_PERMISSION_BUTTON: {
                    FrameLayout frameLayout = new FrameLayout(mContext);
                    frameLayout.setLayoutParams(new RecyclerView.LayoutParams(LayoutHelper.MATCH_PARENT, cameraPermissionRowHeight()));
                    ButtonWithCounterView button = new ButtonWithCounterView(mContext, resourcesProvider);
                    button.setUseWrapContent(true);
                    button.setRound();
                    button.setPadding(dp(28), 0, dp(28), 0);
                    SpannableStringBuilder ssb = new SpannableStringBuilder("c");
                    ssb.setSpan(new ColoredImageSpan(R.drawable.camera), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.append("  ").append(getString(R.string.GalleryAccessAllowAccessCamera));
                    button.setText(ssb, false);
                    frameLayout.addView(button, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 44, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 10, 0, 10, 12));
                    holder = new RecyclerListView.Holder(frameLayout);
                    break;
                }
            }
            return holder;
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            if (holder.itemView instanceof PhotoAttachCameraCell) {
                cameraViewItemDecoration.updateBitmap();
            }
        }

        @Override
        public int getItemCount() {
            hasCamera = false;
            hasCameraSpaceRow = false;
            photosStartRow = photosEndRow = 0;
            if (!mediaEnabled) {
                return itemsCount = 1;
            }

            if (noGalleryPermissions && this == adapter) {
                return itemsCount = 2;
            }

            int count = 0;
            if (hasCameraEntry()) {
                hasCamera = true;
                count++;
            }
            if (showAvatarConstructor) {
                count++;
            }
            if (noGalleryPermissions && this == adapter) {
                count++;
            }
            photosStartRow = count;
            if (!noGalleryPermissions) {
                count += pickerCameraPhotos.size();
                if (selectedAlbumEntry != null) {
                    count += selectedAlbumEntry.items.length;
                }
            }
            photosEndRow = count;

            if (hasPhotoSpaceRow()) {
                hasCameraSpaceRow = true;
                count++;
            }

            if (this == adapter) {
                count++;
            }
            return itemsCount = count;
        }

        /** A row of its own over all the columns: the extra space at the end, the access requests at the top. */
        public boolean isFullWidth(int position) {
            final int type = getItemViewType(position);
            return type == 2 || type == VIEW_TYPE_EMPTY || type == VIEW_TYPE_CAMERA_PERMISSION_BUTTON;
        }

        @Override
        public int getItemViewType(int position) {
            if (!mediaEnabled) {
                return 2;
            }

            if (noGalleryPermissions && this == adapter) {
                return position == 0 ? VIEW_TYPE_EMPTY : 2;
            }

            int localPosition = position;
            if (hasCameraEntry() && position == 0) {
                if (noCameraPermissions) {
                    return VIEW_TYPE_CAMERA_PERMISSION_BUTTON;
                } else {
                    return 1;
                }
            }
            if (hasCameraSpaceRow && position == itemsPerRow) {
                return 5;
            }
            if (hasCameraSpaceRow && position > itemsPerRow) {
                localPosition--;
            }
            if (hasCameraEntry()) {
                localPosition--;
            }
            if (showAvatarConstructor && localPosition == 0) {
                return VIEW_TYPE_AVATAR_CONSTRUCTOR;
            }
            if (this == adapter && position == itemsCount - 1) {
                return 2;
            } else if (noGalleryPermissions) {
                return VIEW_TYPE_CELL_PERMISSION;
            }
            return 0;
        }

        @Override
        public void notifyDataSetChanged() {
            if (this == adapter) mosaicGeometry = null;
            super.notifyDataSetChanged();
            if (this == adapter) {
                progressView.setVisibility(getItemCount() == 1 && !noGalleryPermissions && selectedAlbumEntry == null || !mediaEnabled ? View.VISIBLE : View.INVISIBLE);
            }
        }

        @Override
        public float getScrollProgress(RecyclerListView listView) {
            GridMosaicLayout geometry = listView == gridView ? mosaicGeometry() : null;
            if (geometry != null) {
                if (listView.getChildCount() == 0 || !listView.canScrollVertically(-1)) return 0f;
                if (!listView.canScrollVertically(1)) return 1f;
                View first = listView.getChildAt(0);
                int position = listView.getChildAdapterPosition(first);
                if (position < 0) return 0f;
                int firstTop = parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        ? getGalleryFastScrollFirstRowTop(listView) : parentAlert.getHeaderRowHeight();
                int viewport = parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        ? getGalleryFastScrollContentViewport(listView) : listView.getHeight() - firstTop;
                return Utilities.clamp((geometry.top(position) + firstTop - first.getTop()) /
                        (float) Math.max(1, geometry.contentHeight() - viewport), 1f, 0f);
            }
            if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                if (listView.getChildCount() == 0 || !listView.canScrollVertically(-1)) return 0f;
                if (!listView.canScrollVertically(1)) return 1f;
                final View first = listView.getChildAt(0);
                final int position = listView.getChildAdapterPosition(first);
                if (position < 0) return 0f;
                final int stride = Math.max(1, itemSize + gridSpacing.getGap());
                final int rows = (int) Math.ceil(Math.max(0, itemsCount - 1) / (float) itemsPerRow);
                final float range = Math.max(1, rows * stride - getGalleryFastScrollContentViewport(listView));
                final float offset = (position / itemsPerRow) * stride + getGalleryFastScrollFirstRowTop(listView) - first.getTop();
                return Utilities.clamp(offset / range, 1f, 0f);
            }
            int parentCount = itemsPerRow;
            int cellCount = (int) Math.ceil(itemsCount / (float) parentCount);
            if (listView.getChildCount() == 0) {
                return 0;
            }
            // a row: the cell and the gap under it (GridSpacingDecoration)
            int cellHeight = itemSize + gridSpacing.getGap();
            View firstChild = listView.getChildAt(0);
            int firstPosition = listView.getChildAdapterPosition(firstChild);
            if (firstPosition < 0) {
                return 0;
            }
            float childTop = firstChild.getTop();
            float listH = listView.getMeasuredHeight() - parentAlert.getHeaderRowHeight(); // - parentAlert.getSafeInsetTop();;
            float scrollY = (firstPosition / parentCount) * cellHeight - childTop;
            return Utilities.clamp(scrollY / (((float) cellCount) * cellHeight - listH), 1f, 0f);
        }

        @Override
        public String getLetter(int position) {
            MediaController.PhotoEntry entry = getPhoto(position);
            if (entry == null) {
                if (position <= photosStartRow) {
                    if (!pickerCameraPhotos.isEmpty()) {
                        entry = (MediaController.PhotoEntry) pickerCameraPhotos.get(0);
                    } else if (selectedAlbumEntry != null && selectedAlbumEntry.items.length > 0) {
                        entry = pickerPhotoPool().get(selectedAlbumEntry.items[0]);
                    }
                } else if (selectedAlbumEntry != null && selectedAlbumEntry.items.length > 0) {
                    entry = pickerPhotoPool().get(selectedAlbumEntry.items[selectedAlbumEntry.items.length - 1]);
                }
            }
            if (entry != null) {
                if (entry == null) return null;
                long date = entry.dateTaken;
                if (Build.VERSION.SDK_INT <= 28) {
                    date /= 1000;
                }
                return LocaleController.formatYearMont(date, true);
            }
            return "";
        }

        private boolean hasFastScrollContent() {
            return (!pickerCameraPhotos.isEmpty() || selectedAlbumEntry != null && selectedAlbumEntry.items.length > 0)
                    && getTotalItemsCount() > SHOW_FAST_SCROLL_MIN_COUNT;
        }

        @Override
        public boolean fastScrollIsVisible(RecyclerListView listView) {
            if (isZooming() || !hasFastScrollContent()) return false;
            if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                final float reveal = getGalleryScrollThumbReveal(parentAlert.getSheetMetrics());
                return reveal > 0f && getFastScrollViewport(listView) > dp(54);
            }
            return parentAlert.pinnedToTop;
        }

        @Override
        public void getPositionForScrollProgress(RecyclerListView listView, float progress, int[] position) {
            GridMosaicLayout geometry = listView == gridView ? mosaicGeometry() : null;
            if (geometry != null) {
                int firstTop = parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        ? getGalleryFastScrollFirstRowTop(listView) : parentAlert.getHeaderRowHeight();
                int viewport = parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)
                        ? getGalleryFastScrollContentViewport(listView) : listView.getHeight() - firstTop;
                float offset = Utilities.clamp(progress, 1f, 0f) * Math.max(0, geometry.contentHeight() - viewport);
                position[0] = geometry.positionAt(offset);
                position[1] = Math.round(offset - geometry.top(position[0])) + listView.getPaddingTop() - firstTop;
                return;
            }
            if (parentAlert.usesUnifiedMediaSheet(ChatAttachAlertPhotoLayout.this)) {
                final int stride = Math.max(1, itemSize + gridSpacing.getGap());
                final int count = Math.max(0, getTotalItemsCount() - 1);
                final int rows = (int) Math.ceil(count / (float) itemsPerRow);
                final int firstRowTop = getGalleryFastScrollFirstRowTop(listView);
                final float offset = Utilities.clamp(progress, 1f, 0f)
                        * Math.max(0, rows * stride - getGalleryFastScrollContentViewport(listView));
                final int row = Math.min(Math.max(0, rows - 1), (int) (offset / stride));
                position[0] = Math.min(Math.max(0, count - 1), row * itemsPerRow);
                position[1] = Math.round(offset - row * stride) + listView.getPaddingTop() - firstRowTop;
                return;
            }
            int topH = parentAlert.getHeaderRowHeight(); // + parentAlert.getSafeInsetTop();

            int viewHeight = itemSize + gridSpacing.getGap();
            int totalHeight = (int) (Math.ceil(getTotalItemsCount() / (float) itemsPerRow) * viewHeight);
            int listHeight = listView.getMeasuredHeight() - topH;
            position[0] = (int) ((progress * (totalHeight - listHeight)) / viewHeight) * itemsPerRow;
            position[1] = (int) ((progress * (totalHeight - listHeight)) % viewHeight) + listView.getPaddingTop() + (int)(topH * (1f - progress));
            if (position[0] == 0 && position[1] < getListTopPadding()) {
                position[1] = getListTopPadding() + topH;
            }
        }
    }

    /** The grid fills its own background (see GridBackgroundDecoration) unless the gallery shows its access request. */
    public boolean canGridDrawBackground() {
        return !noGalleryPermissions;
    }

    /**
     * The sheet's background under the grid while the sheet leaves it out (ChatAttachAlert#getGridBackgroundTop): from
     * that top down to the grid's bottom, everything a cell does not cover opaquely (a cell covers its square in any
     * state of its picture, see PhotoAttachPhotoCell#coversOpaquely). The frame around a selected, scaled picture is
     * filled here with the cell's color (the cell then draws none, see PhotoAttachPhotoCell#setSquareFilledByGrid).
     * Then the areas above and below the cells, one rect for each line of
     * gaps between columns over its whole height, and one full width rect for each gap between rows: each pixel once,
     * besides the lines' crossings, every rect reaching a pixel under the cells around it.
     */
    private final class GridBackgroundDecoration extends RecyclerView.ItemDecoration {

        private final Paint paint = new Paint();
        private final Paint squarePaint = new Paint();
        /** The cells' squares that are covered (by their picture or by a fill here), as left, top, right, bottom. */
        private float[] rects = new float[64];
        private int rectCount;
        private float[] ys = new float[32];
        private int[] order = new int[16];
        /** The vertical lines being built: left, right, top, bottom. */
        private float[] lines = new float[32];
        private int lineCount;

        @Override
        public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            final float from = parentAlert.getGridBackgroundTop();
            final float width = parent.getWidth();
            final float bottom = parent.getHeight();
            if (isZooming()) {
                // the cells are drawn elsewhere than laid out: one fill under all of them, each cell draws its own frame
                for (int i = 0, count = parent.getChildCount(); i < count; i++) {
                    final View child = parent.getChildAt(i);
                    if (child instanceof PhotoAttachPhotoCell) {
                        ((PhotoAttachPhotoCell) child).setSquareFilledByGrid(false);
                    }
                }
                if (!Float.isNaN(from) && from < bottom) {
                    paint.setColor(parentAlert.getSheetBackgroundColor());
                    c.drawRect(0, from, width, bottom, paint);
                }
                return;
            }
            if (Float.isNaN(from) || from >= bottom) {
                for (int i = 0, count = parent.getChildCount(); i < count; i++) {
                    final View child = parent.getChildAt(i);
                    if (child instanceof PhotoAttachPhotoCell) {
                        ((PhotoAttachPhotoCell) child).setSquareFilledByGrid(false);
                    }
                }
                return;
            }
            paint.setColor(parentAlert.getSheetBackgroundColor());
            collect(c, parent, from, bottom);
            if (rectCount == 0) {
                c.drawRect(0, from, width, bottom, paint);
                return;
            }
            int yCount = 0;
            ys = ensure(ys, rectCount * 2);
            float minTop = Float.MAX_VALUE, maxBottom = -Float.MAX_VALUE;
            for (int i = 0; i < rectCount; i++) {
                ys[yCount++] = rects[i * 4 + 1];
                ys[yCount++] = rects[i * 4 + 3];
                minTop = Math.min(minTop, rects[i * 4 + 1]);
                maxBottom = Math.max(maxBottom, rects[i * 4 + 3]);
            }
            java.util.Arrays.sort(ys, 0, yCount);
            // above and below the cells
            if (minTop > from) {
                c.drawRect(0, from, width, minTop + 1, paint);
            }
            if (maxBottom < bottom) {
                c.drawRect(0, maxBottom - 1, width, bottom, paint);
            }
            // the gaps beside the cells, band by band, joined into one rect per line of gaps: a band without cells (a gap
            // between rows) does not end a line
            lineCount = 0;
            for (int b = 0; b + 1 < yCount; b++) {
                final float top = ys[b], end = ys[b + 1];
                if (end <= top) {
                    continue;
                }
                final int n = cellsIn(top, end);
                if (n == 0) {
                    continue;
                }
                float x = 0;
                for (int k = 0; k <= n; k++) {
                    final float left = k < n ? rects[order[k] * 4] : width;
                    if (left > x) {
                        addLine(c, x == 0 ? 0 : x - 1, left < width ? left + 1 : width, top, end);
                    }
                    if (k < n) {
                        x = Math.max(x, rects[order[k] * 4 + 2]);
                    }
                }
                closeLines(c, end);
            }
            for (int l = 0; l < lineCount; l++) {
                c.drawRect(lines[l * 4], lines[l * 4 + 2], lines[l * 4 + 1], lines[l * 4 + 3], paint);
            }
            // the gaps between the rows, full width
            for (int b = 0; b + 1 < yCount; b++) {
                final float top = ys[b], end = ys[b + 1];
                if (end > top && cellsIn(top, end) == 0) {
                    c.drawRect(0, top - 1, width, end + 1, paint);
                }
            }
        }

        /** A line of gaps in a band: one with the same sides continues down to the band's end, any other starts here. */
        private void addLine(Canvas c, float left, float right, float top, float end) {
            for (int l = 0; l < lineCount; l++) {
                if (lines[l * 4] == left && lines[l * 4 + 1] == right && lines[l * 4 + 2] <= top) {
                    // continues: through the gap between rows above it, down to this band's end
                    lines[l * 4 + 3] = end;
                    return;
                }
            }
            lines = ensure(lines, (lineCount + 1) * 4);
            lines[lineCount * 4] = left;
            lines[lineCount * 4 + 1] = right;
            lines[lineCount * 4 + 2] = top;
            lines[lineCount * 4 + 3] = end;
            lineCount++;
        }

        /** Draws and drops the lines that did not reach {@code end}: their column has a cell in this band. */
        private void closeLines(Canvas c, float end) {
            int w = 0;
            for (int l = 0; l < lineCount; l++) {
                if (lines[l * 4 + 3] < end) {
                    c.drawRect(lines[l * 4], lines[l * 4 + 2], lines[l * 4 + 1], lines[l * 4 + 3], paint);
                } else {
                    if (w != l) {
                        System.arraycopy(lines, l * 4, lines, w * 4, 4);
                    }
                    w++;
                }
            }
            lineCount = w;
        }

        /** The covered squares over the band from top to end, by their left edges into {@link #order}; their count. */
        private int cellsIn(float top, float end) {
            int n = 0;
            for (int i = 0; i < rectCount; i++) {
                if (rects[i * 4 + 1] <= top && rects[i * 4 + 3] >= end) {
                    order = ensure(order, n + 1);
                    int k = n++;
                    while (k > 0 && rects[order[k - 1] * 4] > rects[i * 4]) {
                        order[k] = order[k - 1];
                        k--;
                    }
                    order[k] = i;
                }
            }
            return n;
        }

        /**
         * The cells' squares that end up covered, clipped to the filled part: by what the cell draws
         * (PhotoAttachPhotoCell#coversOpaquely), or filled here with its background color (a scaled picture's frame; the
         * cell is told so before it draws). A rounded corner cell is covered only below its corner's arc.
         */
        private void collect(Canvas c, RecyclerView parent, float from, float bottom) {
            rectCount = 0;
            for (int i = 0, count = parent.getChildCount(); i < count; i++) {
                final View child = parent.getChildAt(i);
                if (!(child instanceof PhotoAttachPhotoCell)) {
                    continue;
                }
                final PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) child;
                final float left = child.getX();
                float top = child.getY();
                final float right = left + child.getWidth();
                final float end = top + child.getHeight();
                final boolean covers = cell.coversOpaquely();
                final int fill = covers ? 0 : cell.getGridSquareColor();
                cell.setSquareFilledByGrid(fill != 0);
                if (!covers && fill == 0) {
                    continue;
                }
                if (child.getClipToOutline()) {
                    // the rounded corner leaves its square to the background
                    top += dp(RADIUS);
                }
                final float clippedTop = Math.max(top, from), clippedEnd = Math.min(end, bottom);
                if (clippedEnd <= clippedTop || right <= left) {
                    continue;
                }
                if (fill != 0) {
                    // whole, the part above the filled area too: the cell draws no background of its own there
                    squarePaint.setColor(fill);
                    c.drawRect(left, top, right, Math.min(end, bottom), squarePaint);
                }
                rects = ensure(rects, (rectCount + 1) * 4);
                rects[rectCount * 4] = left;
                rects[rectCount * 4 + 1] = clippedTop;
                rects[rectCount * 4 + 2] = right;
                rects[rectCount * 4 + 3] = clippedEnd;
                rectCount++;
            }
        }

        private float[] ensure(float[] array, int size) {
            return array.length >= size ? array : java.util.Arrays.copyOf(array, Math.max(size, array.length * 2));
        }

        private int[] ensure(int[] array, int size) {
            return array.length >= size ? array : java.util.Arrays.copyOf(array, Math.max(size, array.length * 2));
        }
    }

    private class CameraViewItemDecoration extends RecyclerView.ItemDecoration implements IBlur3Capture {
        private Drawable placeholderDrawable;
        private final Path clipPath = new Path();
        private final Drawable cameraDrawable;
        private final @NonNull RecyclerView parent;

        public CameraViewItemDecoration(@NonNull RecyclerView parent) {
            this.parent = parent;
            this.cameraDrawable = getContext().getResources().getDrawable(R.drawable.camera).mutate();
        }


        @Override
        public void capture(Canvas canvas, RectF position) {
            draw(canvas, parent, null, position);
        }

        @Override
        public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            draw(c, parent, null, null);
        }

        @Override
        public void captureCalculateHash(IBlur3Hash builder, RectF position) {
            draw(null, parent, builder, position);
        }

        private void draw(@Nullable Canvas c, @NonNull RecyclerView parent, @Nullable IBlur3Hash builder, @Nullable RectF position) {
            // while the camera's own view moves between the cell and the screen, the capture keeps the cell's stand-in:
            // the part of the cell under a fade is never a hole (the screen shows the camera's view, cut at the fades);
            // both ways: cameraOpened is already set for the whole open animation
            final boolean standIn = cameraAnimationInProgress && c != null && position != null;
            if (!standIn && (cameraAnimationInProgress || cameraOpened) || !adapter.hasCamera || noCameraPermissions || noGalleryPermissions) {
                if (builder != null) {
                    builder.unsupported();
                }
                return;
            }

            if (isZooming()) {
                // the grid draws the tile with its cells (see drawZoomedTile)
                if (builder != null) {
                    builder.unsupported();
                }
                return;
            }

            final int top;
            RecyclerView.ViewHolder viewHolder = parent.findViewHolderForAdapterPosition(0);
            if (viewHolder != null) {
                top = viewHolder.itemView.getTop();
            } else {
                viewHolder = parent.findViewHolderForAdapterPosition(itemsPerRow);
                if (viewHolder != null) {
                    top = viewHolder.itemView.getTop() - gridSpacing.getGap() - itemSize;
                } else {
                    if (builder != null) {
                        builder.unsupported();
                    }
                    return;
                }
            }

            final int left = viewHolder.itemView.getLeft();
            final int right = left + itemSize;
            final int bottom = top + itemSize * 2 + gridSpacing.getGap();

            if (builder != null) {
                builder.add(left);
                builder.add(top);
                builder.add(right);
                builder.add(bottom);
            }

            if (position != null && !position.intersects(left, top, right, bottom)) {
                return;
            }

            if (builder != null) {
                builder.add(placeholderDrawable != null && !(cameraView != null && cameraView.isInited() && !isHidden));
                builder.add(cameraView != null);
                builder.add(cameraDrawable != null);
            }

            if (c == null) {
                return;
            }

            final float r = dp(RADIUS);
            clipPath.rewind();
            clipPath.addRoundRect(left, top , right + r, bottom + r, r, r, Path.Direction.CW);
            c.save();
            c.clipPath(clipPath);

            if (standIn) {
                if (placeholderDrawable != null) {
                    placeholderDrawable.setBounds(left, top, right, bottom);
                    placeholderDrawable.draw(c);
                }
                c.restore();
                return;
            }

            if (placeholderDrawable != null && !(cameraView != null && cameraView.isInited() && !isHidden)) {
                placeholderDrawable.setBounds(left, top, right, bottom);
                placeholderDrawable.draw(c);
            }

            if (cameraView != null && position != null) {
                drawCameraGlassFrame(c, left, top, right, bottom);
            } else if (cameraView != null) {
                drawCameraInTile(c, left, top, right - left, bottom - top, null);
            }

            if (cameraDrawable != null) {
                final int s = dp(24);
                final int x = right - dp(7) - s;
                final int y = top + dp(7);
                cameraDrawable.setBounds(x, y, x + s, y + s);
                cameraDrawable.draw(c);
            }

            c.restore();

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O && cameraView != null) {
                // no onDescendantInvalidated below O: a new preview frame can't be noticed, so redraw every frame
                gridView.invalidate();
            }
        }


        /*
         * In the glass capture the camera is its TextureView itself, drawn into the capture's recording at its place and
         * with its transform in the cell: on a hardware canvas a texture view records its layer, which is updated once
         * per frame, so the blur follows the preview frame by frame. It is drawn only while the cell is under a glass
         * (it met a glass in the capture's latest recording), not while the camera is hidden, opened, moving, paused or
         * dismissed, nor with the blur off; until the camera is inited the placeholder stands in. A camera frame records
         * the capture again only while the cell is under a glass (see onCameraFrame).
         */
        private int cameraUnderGlassGeneration = -1;

        /** The tile where the zoom has it: the camera scaled from its size, in the glass capture its texture as at rest. */
        void drawZoomedTile(@NonNull Canvas c, float left, float top, float cell, float height, boolean capture) {
            final float right = left + cell, bottom = top + height;
            final float r = dp(RADIUS);
            clipPath.rewind();
            clipPath.addRoundRect(left, top, right + r, bottom + r, r, r, Path.Direction.CW);
            c.save();
            c.clipPath(clipPath);
            final boolean inited = cameraView != null && cameraView.isInited() && !isHidden && cameraView.getWidth() > 0;
            if (capture && cameraView != null) {
                cameraUnderGlassGeneration = parentAlert.getGlassCaptureGeneration();
            }
            final TextureView texture = capture && inited ? capturableTexture(c) : null;
            final boolean live = capture ? texture != null : inited;
            if (placeholderDrawable != null && !live) {
                placeholderDrawable.setBounds((int) left, (int) top, (int) Math.ceil(right), (int) Math.ceil(bottom));
                placeholderDrawable.draw(c);
            }
            if (live) {
                drawCameraInTile(c, left, top, cell, height, texture);
            }
            if (cameraDrawable != null) {
                final int s = dp(24);
                final int x = (int) (right - dp(7) - s);
                final int y = (int) (top + dp(7));
                cameraDrawable.setBounds(x, y, x + s, y + s);
                cameraDrawable.draw(c);
            }
            c.restore();
        }

        private void drawCameraGlassFrame(@NonNull Canvas c, int left, int top, int right, int bottom) {
            cameraUnderGlassGeneration = parentAlert.getGlassCaptureGeneration();
            if (!cameraView.isInited() || isHidden) {
                // the placeholder is drawn under it
                return;
            }
            final TextureView texture = capturableTexture(c);
            if (texture == null) {
                if (placeholderDrawable != null) {
                    placeholderDrawable.setBounds(left, top, right, bottom);
                    placeholderDrawable.draw(c);
                }
                return;
            }
            drawCameraInTile(c, left, top, right - left, bottom - top, texture);
        }

        /** The camera's texture when the glass capture can hold it (the canvas records it live), else null. */
        @Nullable
        private TextureView capturableTexture(@NonNull Canvas c) {
            final TextureView texture = cameraView.getTextureView();
            if (!c.isHardwareAccelerated() || !isCameraGlassLive() || texture == null || !texture.isAvailable() || texture.getWidth() <= 0 || texture.getHeight() <= 0) {
                return null;
            }
            return texture;
        }

        /**
         * The camera view in a tile, or only its {@code texture} (for the glass capture: at its place in the camera
         * view, its layer carries its transform). The view's size is not the tile's while zooming (see
         * applyCameraViewPosition) and until its own next layout after the grid's: it is scaled to the tile on each axis.
         */
        private void drawCameraInTile(@NonNull Canvas c, float left, float top, float width, float height, @Nullable TextureView texture) {
            c.save();
            c.clipRect(left, top, left + width, top + height);
            c.translate(left, top);
            final int cameraWidth = cameraView.getWidth(), cameraHeight = cameraView.getHeight();
            if (cameraWidth > 0 && cameraHeight > 0 && (cameraWidth != width || cameraHeight != height)) {
                c.scale(width / cameraWidth, height / cameraHeight);
            }
            if (texture != null) {
                c.translate(texture.getLeft(), texture.getTop());
                texture.draw(c);
            } else {
                cameraView.drawInDecoration = true;
                cameraView.draw(c);
                cameraView.drawInDecoration = false;
            }
            c.restore();
        }

        /** The camera is live in the cell and the glass blurs: the capture can hold the texture. */
        private boolean isCameraGlassLive() {
            return hasGlassCapture() && cameraView != null && !isHidden && !cameraOpened && !cameraAnimationInProgress
                && !parentAlert.paused && !parentAlert.isDismissed()
                && (parentAlert.getCurrentAttachLayout() == ChatAttachAlertPhotoLayout.this || parentAlert.getNextAttachLayout() == ChatAttachAlertPhotoLayout.this)
                && GlassEngine.getCurrentGlassSettings().isBlurEnabled;
        }

        /** A new camera frame: the capture is recorded again with it while the cell is under a glass. */
        public void onCameraFrame() {
            if (cameraUnderGlassGeneration != parentAlert.getGlassCaptureGeneration() || !isCameraGlassLive()) {
                return;
            }
            invalidateGlass();
        }

        /** The cell is not under a glass until the capture meets it again (the camera opened full screen). */
        public void forgetCameraGlassFrame() {
            cameraUnderGlassGeneration = -1;
        }

        /** The camera went away (see onCameraFrame). */
        public void releaseCameraGlassFrames() {
            cameraUnderGlassGeneration = -1;
        }

        public void updateBitmap() {
            Bitmap bitmap = null;
            try {
                File file = new File(ApplicationLoader.getFilesDirFixed(), "cthumb.jpg");
                bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
            } catch (Throwable ignore) {

            }
            if (bitmap != null) {
                placeholderDrawable = new BitmapDrawable(getContext().getResources(), bitmap);
            } else {
                placeholderDrawable = getContext().getResources().getDrawable(R.drawable.icplaceholder).mutate();
            }

            if (gridView != null) {
                gridView.invalidate();
            }
        }
    }


    protected class CameraViewInternal extends CameraView {
        Bulletin.Delegate bulletinDelegate = new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                return dp(126);
            }
        };

        public CameraViewInternal(Context context, boolean frontface, boolean lazy) {
            super(context, frontface, lazy);
        }

        public boolean drawInDecoration;

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (AndroidUtilities.makingGlobalBlurBitmap) {
                return;
            }

            if (drawInDecoration || !cameraAnimationInProgress && cameraOpened) {
                super.dispatchDraw(canvas);
                return;
            }

            int maxY = (int) Math.min(parentAlert.getCommentTextViewTop() + parentAlert.getContainerView().getTranslationY() - getTranslationY() - (parentAlert.mentionContainer != null ? parentAlert.mentionContainer.clipBottom() + dp(8) : 0), getMeasuredHeight());
            if (cameraAnimationInProgress) {
                AndroidUtilities.rectTmp.set(
                    animationClipLeft + cameraViewOffsetX * (1f - cameraOpenProgress),
                    Math.max(animationClipTop, getCameraFadeClipTop(this)),
                    animationClipRight,
                    Math.min(lerp(Math.min(maxY, animationClipBottom), getMeasuredHeight(), cameraOpenProgress), getCameraFadeClipBottom(this))
                );
            } else if (!cameraAnimationInProgress && !cameraOpened) {
                AndroidUtilities.rectTmp.set(cameraViewOffsetX, cameraViewOffsetY, getMeasuredWidth(), Math.min(maxY, getMeasuredHeight()));
                return;
            } else {
                AndroidUtilities.rectTmp.set(0 , 0, getMeasuredWidth(), Math.min(maxY, getMeasuredHeight()));
            }
            canvas.save();
            canvas.clipRect(AndroidUtilities.rectTmp);
            super.dispatchDraw(canvas);
            canvas.restore();
        }

        @Override
        public void setVisibility(int visibility) {
            super.setVisibility(visibility);
            gridView.invalidate();
        }

        @Override
        public void showTexture(boolean show, boolean animated) {
            super.showTexture(show, animated);
            gridView.invalidate();
        }

        @Override
        public void onDescendantInvalidated(@NonNull View child, @NonNull View target) {
            super.onDescendantInvalidated(child, target);
            // while the camera is a grid cell, CameraViewItemDecoration draws it: a new preview frame
            // or a texture animation has to redraw the grid
            if (!cameraOpened && !cameraAnimationInProgress) {
                gridView.invalidate();
                if (cameraViewItemDecoration != null) {
                    cameraViewItemDecoration.onCameraFrame();
                }
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Bulletin.addDelegate(cameraView, bulletinDelegate);
            gridView.invalidate();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            Bulletin.removeDelegate(cameraView);
        }
    }

    public boolean hasLivePhotos() {
        if (pickerSelectedPhotos.isEmpty()) return false;
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            if (entry.getValue() instanceof MediaController.PhotoEntry) {
                final MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                if (photoEntry.isLivePhoto()) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean areLivePhotosEnabled() {
        if (pickerSelectedPhotos.isEmpty()) return false;
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            if (entry.getValue() instanceof MediaController.PhotoEntry) {
                final MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                if (photoEntry.isLivePhoto()) {
                    if (photoEntry.isUnalivePhoto())
                        return false;
                }
            }
        }
        return true;
    }

    public void toggleLivePhotos(boolean enable) {
        if (pickerSelectedPhotos.isEmpty()) return;
        for (HashMap.Entry<Object, Object> entry : pickerSelectedPhotos.entrySet()) {
            if (entry.getValue() instanceof MediaController.PhotoEntry) {
                final MediaController.PhotoEntry photoEntry = (MediaController.PhotoEntry) entry.getValue();
                if (photoEntry.isLivePhoto()) {
                    photoEntry.discardLivePhoto = !enable;

                    for (int a = 0; a < gridView.getChildCount(); a++) {
                        final View view = gridView.getChildAt(a);
                        if (view instanceof PhotoAttachPhotoCell) {
                            final PhotoAttachPhotoCell cell = (PhotoAttachPhotoCell) view;
                            if (cell.getPhotoEntry() == photoEntry) {
                                cell.getImageView().invalidate();
                            }
                        }
                    }
                }
            }
        }

        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE)
            .edit().putBoolean("photoLiveDefault", SharedConfig.photoLiveDefault = enable).apply();
        updateCells();
    }

    private void updateCells() {
        if (gridView != null) {
            for (int i = 0; i < gridView.getChildCount(); ++i) {
                final View child = gridView.getChildAt(i);
                if (child instanceof PhotoAttachPhotoCell) {
                    ((PhotoAttachPhotoCell) child).imageView.invalidate();
                }
            }
        }
    }
}
