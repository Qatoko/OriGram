package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.replaceSingleTag;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;
import static org.telegram.ui.PremiumPreviewFragment.applyNewSpan;
import static org.telegram.ui.PremiumPreviewFragment.applyNewSpanTimed;
import static org.telegram.ui.Stars.StarGiftSheet.replaceUnderstood;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ConfigurationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.LongSparseArray;
import androidx.core.graphics.Insets;
import androidx.core.math.MathUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.PhoneFormat.PhoneFormat;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AuthTokensHelper;
import org.telegram.messenger.BirthdayController;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ChatThemeController;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SharedPrefsHelper;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.ui.Components.ProfileButtonsGlass;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Wallet.GramWallet;
import org.telegram.ui.Wallet.WalletActivity;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stars;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.SettingsSearchCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.StarRatingView;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FloatingDebug.FloatingDebugController;
import org.telegram.ui.Components.HintsController;
import org.telegram.ui.Components.IconBackgroundColors;
import org.telegram.ui.Components.ImageUpdater;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.Paint.PersistColorPalette;
import org.telegram.ui.Gifts.GiftRecipientSheet;
import org.telegram.ui.Components.ProfileGooeyView;
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.Components.SizeNotifierFrameLayout;
import org.telegram.ui.Components.TextHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.voip.VoIPHelper;
import org.telegram.ui.Stars.StarsController;
import org.telegram.ui.Stars.StarGiftSheet;
import org.telegram.ui.Stars.StarsIntroActivity;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;
import org.telegram.ui.Stories.recorder.DualCameraView;
import org.telegram.ui.TON.TONIntroActivity;
import org.telegram.ui.bots.BotBiometry;
import org.telegram.ui.bots.BotDownloads;
import org.telegram.ui.QrShare.QrShareActivity;
import org.telegram.ui.bots.BotLocation;
import org.telegram.ui.bots.BotWebViewSheet;
import org.telegram.ui.bots.SetupEmojiStatusSheet;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;
import java.util.HashSet;

public class SettingsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate, ImageUpdater.ImageUpdaterDelegate, MainTabsActivity.TabFragmentDelegate, FactorAnimator.Target {

    private static final int ANIMATOR_ID_SEARCH_PAGE_VISIBLE = 0;

    private final BoolAnimator animatorSearchPageVisible = new BoolAnimator(ANIMATOR_ID_SEARCH_PAGE_VISIBLE,
            this, CubicBezierInterpolator.EASE_OUT_QUINT, 350);

    private SizeNotifierFrameLayout contentView;
    private UniversalRecyclerView listView;
    private boolean origramStatusVisible;
    private MessagesController.SavedMusicList mosaicMusicList;
    private final Runnable origramStatusChanged = () -> {
        if (origramStatusVisible && this.oriSettingsMosaic != null) {
            this.oriSettingsMosaic.updateVersionStatus(currentAccount);
        }
    };
    private final Runnable origramStatusPoll = new Runnable() {
        @Override
        public void run() {
            if (!origramStatusVisible) return;
            OriGramSystemIconInstaller.refreshUpdateStatus(SettingsActivity.this, currentAccount, false);
            AndroidUtilities.runOnUIThread(this, OriGramSystemIconInstaller.UPDATE_POLL_MS);
        }
    };

    private final Runnable mosaicMetricsPoll = new Runnable() {
        @Override
        public void run() {
            if (!origramStatusVisible) return;
            if (oriSettingsMosaic != null) {
                oriSettingsMosaic.refreshStorage();
                oriSettingsMosaic.refreshPremium(currentAccount);
            }
            AndroidUtilities.runOnUIThread(this, 30_000L);
        }
    };

    private void stopOrigramStatus() {
        origramStatusVisible = false;
        OriGramSystemIconInstaller.removeUpdateListener(origramStatusChanged);
        AndroidUtilities.cancelRunOnUIThread(origramStatusPoll);
        AndroidUtilities.cancelRunOnUIThread(mosaicDeviceExpiry);
        AndroidUtilities.cancelRunOnUIThread(mosaicMetricsPoll);
    }

    private ActionBarMenuItem searchItem, otherItem;
    private String query;
    private ProfileActivity.SearchAdapter search;

    private ImageUpdater imageUpdater;
    private AnimatorSet avatarAnimation;
    private RadialProgressView avatarProgressView;
    private TLRPC.FileLocation avatar;
    private TLRPC.FileLocation avatarBig;
    private ImageLocation uploadingImageLocation;

    private MosaicProfileHeader topView;
    private long[] mosaicDeviceCreated;
    private boolean mosaicDevicesLoading;
    private boolean mosaicDevicesRefreshPending;
    private final Runnable mosaicDeviceExpiry = this::updateMosaicDeviceCount;
    private int mosaicStatusBarInset;
    private OriSettingsMosaic oriSettingsMosaic;
    private FrameLayout avatarContainer;
    private FrameLayout avatarTouchView;
    private AccountCarousel accountCarousel;
    private ProfileGooeyView avatarGooey;
    private AvatarDrawable avatarDrawable;
    private BackupImageView avatarView;
    private TextView titleView;
    private StarRatingView titleRatingView;
    private ImageView titleStatusView;
    private SelectAnimatedEmojiDialog.SelectAnimatedEmojiDialogWindow titleStatusPopup;
    private AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable titleStatusDrawable;
    private Drawable titlePremiumDrawable;
    private TextView subtitleView;
    private TextView usernameView;
    private TextView versionView;
    // Match the expanded profile's larger avatar-to-name spacing; the mosaic
    // automatically absorbs the extra header height into its five gaps.
    private static final int SETTINGS_NAME_OFFSET = 10;
    private static final int SETTINGS_PROFILE_HEIGHT = 200 - 12 + SETTINGS_NAME_OFFSET;
    private ProfileButtonsGlass settingsButtonsGlass;
    private BlurredBackgroundColorProvider settingsSimpleGlassColors;
    private float settingsGlassProgress;
    public boolean hasMainTabs;

    private View navigationBar;
    private View actionBarFadeView;


    public SettingsActivity() {
        this(null);
    }

    public SettingsActivity(Bundle args) {
        super(args);
    }

    private NotificationCenter.ObserversGroup observersGroup;

    @Override
    public boolean onFragmentCreate() {
        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }

        observersGroup = getNotificationCenter()
            .createObserversGroup(this)
            .add(NotificationCenter.updateInterfaces)
            .add(NotificationCenter.starBalanceUpdated)
            .add(NotificationCenter.dialogFiltersUpdated)
            .add(NotificationCenter.blockedUsersDidLoad)
            .add(NotificationCenter.musicListLoaded)
            .add(NotificationCenter.profileMusicUpdated)
            .add(NotificationCenter.stickersDidLoad)
            .add(NotificationCenter.recentDocumentsDidLoad)
            .add(NotificationCenter.premiumPromoUpdated)
            .add(NotificationCenter.currentUserPremiumStatusChanged)
            .add(NotificationCenter.userInfoDidLoad)
            .add(NotificationCenter.newSessionReceived)
            .add(NotificationCenter.newSuggestionsAvailable);

        if (arguments != null) {
            hasMainTabs = arguments.getBoolean("hasMainTabs", false);
        }

        additionNavigationBarHeight = hasMainTabs ? dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS) : 0;
        return super.onFragmentCreate();
    }

    private boolean ignoreClearViews;
    @Override
    public void clearViews() {
        if (ignoreClearViews) return;
        super.clearViews();
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        contentView = new SizeNotifierFrameLayout(context) {
            @Override
            protected void dispatchDraw(Canvas canvas) {
                // the place of the avatar in the list also changes without scroll: item animations, adapter updates
                updateAvatarHide();
                super.dispatchDraw(canvas);
                glassEngine.invalidate();
                if (!hasMainTabs) {
                    AndroidUtilities.drawNavigationBarProtection(canvas, this, getThemedColor(Theme.key_windowBackgroundWhite), navigationBarHeight);
                }
            }

            @Override
            public void updateColors() {
                try {
                    super.updateColors();
                    SettingsActivity.this.updateColors();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }
        };

        simpleActionBar.setBackButtonImage(0);
        simpleActionBar.setForceSkipTouches(true);
        simpleActionBar.setTitle("");
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                handleSettingsMenu(id);
            }
        });
        simpleActionBar.setBackground(null);

        final SimpleActionBarMenu menu = simpleActionBar.createMenu();
        searchItem = menu.addItem(0, R.drawable.outline_header_search, resourceProvider).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {

            @Override
            public void onSearchCollapse() {
                animatorSearchPageVisible.setValue(false, true);
                updateActionBarVisible();
                listView.adapter.update(false);
            }

            @Override
            public void onSearchExpand() {
                animatorSearchPageVisible.setValue(true, true);
                search.search(query = "");
                updateActionBarVisible();
                listView.adapter.update(false);
            }

            @Override
            public void onTextChanged(EditText editText) {
                search.search(query = editText.getText().toString());
            }
        });
        searchItem.setSearchFieldHint(getString(R.string.Search));
        simpleActionBar.setMenuOverlayProvider(this::getSimpleMenuOverlay);
        otherItem = simpleActionBar.createLeftMenuItem(context,
            getThemedColor(Theme.key_windowBackgroundWhiteBlackText), getResourceProvider());
        otherItem.getIconView().setImageResource(R.drawable.ic_ab_other);
        otherItem.setSubMenuOpenSide(1);
        otherItem.setDelegate(this::handleSettingsMenu);
        otherItem.setOnClickListener(v -> otherItem.toggleSubMenu());
        simpleActionBar.addView(otherItem, LayoutHelper.createFrame(46, 46, Gravity.LEFT | Gravity.CENTER_VERTICAL, 6, 0, 0, 0));
        simpleActionBar.setLeftGlassAnchor(otherItem);
        // Use the very same glass source and lens as ProfileActivity.
        simpleActionBar.setOpaqueButtonBackgrounds(false);
        settingsButtonsGlass = new ProfileButtonsGlass(glassEngine, getBaseSimpleGlass());
        settingsSimpleGlassColors = BlurredBackgroundProviderImpl.simpleActionBar(getResourceProvider());
        simpleActionBar.setButtonsGlass(settingsButtonsGlass.headerFactory);
        simpleActionBar.setButtonsGlassColorProvider(new BlurredBackgroundColorProvider() {
            @Override public int getShadowColor() {
                return Theme.multAlpha(settingsSimpleGlassColors.getShadowColor(), settingsGlassProgress);
            }
            @Override public int getBackgroundColor() {
                return Theme.multAlpha(settingsSimpleGlassColors.getBackgroundColor(), settingsGlassProgress);
            }
            @Override public int getStrokeColorTop() {
                return OriSettingsMosaic.mix(0x20FFFFFF, settingsSimpleGlassColors.getStrokeColorTop(), settingsGlassProgress);
            }
            @Override public int getStrokeColorBottom() {
                return OriSettingsMosaic.mix(0x14FFFFFF, settingsSimpleGlassColors.getStrokeColorBottom(), settingsGlassProgress);
            }
        });
        otherItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        otherItem.addSubItem(3, R.drawable.outline_header_qr_24, getString(R.string.QrCode));
        otherItem.addSubItem(4, R.drawable.settings_gift, getString(R.string.SendAGift));
        otherItem.addSubItem(28, 0, OriSettingsMosaic.dividerLabels()[0]);
        otherItem.addSubItem(2, R.drawable.msg_leave, getString(R.string.LogOut))
            .setColorKeys(Theme.key_text_RedBold, Theme.key_text_RedBold);

        search = new ProfileActivity.SearchAdapter(this, context) {
            @Override
            public void notifyDataSetChanged() {
                listView.adapter.update(true);
            }
        };
        search.loadFaqWebPage();

        oriSettingsMosaic = new OriSettingsMosaic(context, getResourceProvider(),
            () -> presentSettingFragment(new LanguageSelectActivity()),
            () -> presentSettingFragment(new DataSettingsActivity()),
            () -> presentSettingFragment(new NotificationsSettingsActivity()),
            () -> presentSettingFragment(new FiltersSetupActivity()),
            () -> presentSettingFragment(new PremiumPreviewFragment("settings")),
            () -> presentSettingFragment(new PremiumPreviewFragment(PremiumPreviewFragment.FEATURES_BUSINESS, "settings")),
            () -> presentSettingFragment(new StarsIntroActivity()),
            () -> presentSettingFragment(new SessionsActivity(0)),
            () -> presentSettingFragment(new PrivacySettingsActivity()),
            () -> presentSettingFragment(new LiteModeSettingsActivity()),
            this::openOrigramUpdate, this::openAutoUpdateSettings, this::openMosaicHelp,
            this::openMosaicInterface, this::openMosaicMusic, this::openMosaicLogic, this::openMosaicUtilities,
            () -> presentSettingFragment(new OriGramSnowSettingsActivity()),
            () -> presentSettingFragment(new PrivacyUsersActivity()),
            () -> presentSettingFragment(new StickersActivity(MediaDataController.TYPE_EMOJIPACKS, null)),
            () -> presentSettingFragment(new StickersActivity(MediaDataController.TYPE_IMAGE, null)));
        updateMosaicDeviceCount();
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                // Establish the final gaps before measuring any RecyclerView
                // items, not in a posted callback after the first frame.
                updateSettingsSpacing(
                    View.MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight(),
                    View.MeasureSpec.getSize(heightMeasureSpec) - getPaddingTop() - getPaddingBottom());
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }

            @Override
            public void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                // Paint over the opaque native sections backdrop, before the list children.
                if (topView == null || searchItem == null || searchItem.isSearchFieldVisible2()) return;
                float y;
                if (topView.isAttachedToWindow()) {
                    y = getListItemTop(topView);
                } else if (oriSettingsMosaic != null && oriSettingsMosaic.isAttachedToWindow()) {
                    y = getListItemTop(oriSettingsMosaic) - topView.getHeight();
                } else {
                    return;
                }
                // Fade to the first row of tiles, rather than the section heading.
                float end = y + topView.getHeight() + dp(38);
                if (oriSettingsMosaic != null && oriSettingsMosaic.isAttachedToWindow()
                        && !oriSettingsMosaic.sections.isEmpty()) {
                    LinearLayout section = oriSettingsMosaic.sections.get(0);
                    if (section.getChildCount() > 1) {
                        View firstRow = section.getChildAt(1);
                        if (firstRow.isLaidOut()) end = getListItemTop(firstRow);
                    }
                }
                topView.drawProfileBackground(canvas, getWidth(), y, end);
            }
        };
        listView.setCaptureSectionsDecoratorAllowed(true);
        listView.adapter.setApplyBackground(false);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.setTopBottomSelectorRadius(0);
        listView.setSelectorRadius(dp(14));
        listView.setSelectorDrawableColor(listView.getSelectorDrawableColor());
        BaseFragmentSimpleGlass.setListViewParams(listView, 0, 0, dp(12), additionNavigationBarHeight);
        listView.setClipToPadding(false);
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                updateActionBarVisible();
                updateAvatarHide();
                if (listView.scrollingByUser) {
                    AndroidUtilities.hideKeyboard(fragmentView);
                }
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    snapAvatarHide();
                }
            }
        });
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));

        actionBarFadeView = new View(context);
        actionBarFadeView.setBackground(getBaseSimpleGlass().createActionBarFadeDrawable(actionBarFadeView));
        contentView.addView(actionBarFadeView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.TOP));
        contentView.addView(simpleActionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP));

        imageUpdater = new ImageUpdater(true, ImageUpdater.FOR_TYPE_USER, true);
        imageUpdater.setOpenWithFrontfaceCamera(true);
        imageUpdater.parentFragment = this;
        imageUpdater.setDelegate(this);

        topView = new MosaicProfileHeader(context);

        // the avatar is drawn above the list, where it can hide into the camera cutout as in the profile;
        // this view in the list takes its touches, its place and its press scale
        avatarTouchView = new FrameLayout(context) {
            @Override
            public void setScaleX(float scaleX) {
                super.setScaleX(scaleX);
                updateAvatarHide();
            }
        };
        topView.addView(avatarTouchView, LayoutHelper.createFrame(120, 120, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 0, 23 - 12, 0, 0));
        avatarTouchView.setContentDescription(getString(R.string.MainTabsProfile));
        avatarTouchView.setOnClickListener(v -> openCurrentProfile());
        ScaleStateListAnimator.apply(avatarTouchView);
        accountCarousel = new AccountCarousel(context);
        topView.addView(accountCarousel, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 120, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 23 - 12, 0, 0));
        accountCarousel.refreshAccounts();
        topView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateAvatarHide());

        avatarGooey = new ProfileGooeyView(context) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                return false;
            }
        };
        // The circular photo remains clipped by ImageReceiver, not by its parent views.
        avatarGooey.setClipChildren(false);
        avatarGooey.setClipToPadding(false);
        avatarContainer = new FrameLayout(context);
        avatarContainer.setClipChildren(false);
        avatarContainer.setClipToPadding(false);
        avatarContainer.setPivotX(0);
        avatarContainer.setPivotY(0);
        avatarGooey.addView(avatarContainer, LayoutHelper.createFrame(90, 90, Gravity.TOP | Gravity.LEFT));
        avatarGooey.setVisibility(accountCarousel.isCarouselVisible() ? View.INVISIBLE : View.VISIBLE);
        contentView.addView(avatarGooey, contentView.indexOfChild(listView) + 1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        avatarDrawable = new AvatarDrawable();
        avatarView = new BackupImageView(context);
        avatarView.setClipToOutline(false);
        avatarView.setRoundRadius(dp(90));
        avatarContainer.addView(avatarView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        avatarProgressView = new RadialProgressView(context) {
            private Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                paint.setColor(0x55000000);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                if (avatarView != null && avatarView.getImageReceiver().hasNotThumb()) {
                    paint.setAlpha((int) (0x55 * avatarView.getImageReceiver().getCurrentAlpha()));
                    canvas.drawCircle(getMeasuredWidth() / 2.0f, getMeasuredHeight() / 2.0f, getMeasuredWidth() / 2.0f, paint);
                }
                super.onDraw(canvas);
            }
        };
        avatarProgressView.setSize(AndroidUtilities.dp(26));
        avatarProgressView.setProgressColor(0xffffffff);
        avatarProgressView.setNoProgress(false);
        avatarContainer.addView(avatarProgressView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        showAvatarProgress(false, false);

        final LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER);

        titleRatingView = new StarRatingView(context);
        titleRatingView.setResourcesProvider(getResourceProvider());
        titleRatingView.setOnClickListener(v -> {
            final long selfId = getUserConfig().getClientUserId();
            ProfileActivity.showStarRatingBottomSheet(getContext(),
                    getMessagesController().getUserFull(selfId), currentAccount, selfId, getResourceProvider());
        });
        titleRatingView.setVisibility(View.GONE);
        titleRow.addView(titleRatingView, new LinearLayout.LayoutParams(dp(32), dp(32)));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine();
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(dp(2), 0, dp(2), 0);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 1f));

        titleStatusView = new ImageView(context);
        titleStatusView.setScaleType(ImageView.ScaleType.CENTER);
        titleStatusView.setContentDescription(getString(R.string.AccDescrPremium));
        titleStatusDrawable = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(
                titleStatusView, dp(24), AnimatedEmojiDrawable.CACHE_TYPE_KEYBOARD);
        titleStatusView.setImageDrawable(titleStatusDrawable);
        final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable status = titleStatusDrawable;
        titleStatusView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                status.attach();
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                status.detach();
                dismissTitleStatusPopup();
            }
        });
        titleStatusView.setOnClickListener(v -> showTitleStatusSelect());
        titleStatusView.setVisibility(View.GONE);
        titlePremiumDrawable = null;
        titleRow.addView(titleStatusView, new LinearLayout.LayoutParams(dp(32), dp(32)));
        topView.addView(titleRow, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 32, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 16, 130.333f - 12 + SETTINGS_NAME_OFFSET - 2, 16, 0));

        LinearLayout identityRow = new LinearLayout(context);
        identityRow.setOrientation(LinearLayout.HORIZONTAL);
        identityRow.setGravity(Gravity.CENTER);
        subtitleView = createIdentityCapsule(context, true);
        usernameView = createIdentityCapsule(context, false);
        titleView.setOnClickListener(v -> showIdentityOptions(titleView));
        subtitleView.setOnClickListener(v -> showIdentityOptions(subtitleView));
        usernameView.setOnClickListener(v -> showIdentityOptions(usernameView));
        identityRow.addView(subtitleView, new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, dp(26), 1f));
        LinearLayout.LayoutParams usernameParams = new LinearLayout.LayoutParams(LayoutHelper.WRAP_CONTENT, dp(26), 1f);
        usernameParams.setMarginStart(dp(5));
        identityRow.addView(usernameView, usernameParams);
        topView.addView(identityRow, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 26, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 16, 164 - 12 + SETTINGS_NAME_OFFSET, 16, 0));

        versionView = new TextView(context);
        versionView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        ThemeBind.textColor(versionView, Theme.key_windowBackgroundWhiteGrayText4, getResourceProvider());
        versionView.setPadding(dp(21), dp(2), dp(21), dp(10));
        versionView.setGravity(Gravity.CENTER);
        ThemeBind.selectorBackground(versionView, Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector), getResourceProvider());
        versionView.setOnClickListener(v -> {
            Toast.makeText(getParentActivity(), ogText("debug_hold"), Toast.LENGTH_SHORT).show();
        });
        versionView.setOnLongClickListener(v -> {
            presentFragment(new DebugSettingsActivity());
            return true;
        });

        navigationBar = new View(context);
//        fragmentView.addView(navigationBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL));

        updateActionBarVisible(true, false);
        listView.adapter.update(false);
        setInfo();
        updateColors();
        simpleActionBar.setBackground(null);
        updateActionBarFadeHeight(mSystemInsets.top);
        updateActionBarVisible(true, false);

        ViewCompat.setOnApplyWindowInsetsListener(contentView, this::onApplyWindowInsets);
        return fragmentView = contentView;
    }

    @Override
    public void onFragmentDestroy() {
        dismissTitleStatusPopup();
        stopOrigramStatus();
        super.onFragmentDestroy();
        if (observersGroup != null) {
            observersGroup.removeAllObservers();
            observersGroup = null;
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.starBalanceUpdated) {
            if (oriSettingsMosaic != null) oriSettingsMosaic.refreshStars(currentAccount);
            setInfo();
            if (listView != null) {
                listView.adapter.update(true);
            }
        } else if (id == NotificationCenter.blockedUsersDidLoad || id == NotificationCenter.dialogFiltersUpdated || id == NotificationCenter.premiumPromoUpdated || id == NotificationCenter.currentUserPremiumStatusChanged) {
            if (oriSettingsMosaic != null) oriSettingsMosaic.refreshAccountDetails(currentAccount);
            if (id == NotificationCenter.currentUserPremiumStatusChanged) {
                updateTitleStatus(getUserConfig().getCurrentUser());
            }
        } else if (id == NotificationCenter.userInfoDidLoad) {
            if (account == currentAccount && args.length > 0 && args[0] instanceof Long
                    && ((Long) args[0]) == getUserConfig().getClientUserId()) {
                updateTitleRating();
            }
        } else if (id == NotificationCenter.musicListLoaded) {
            if (mosaicMusicList != null && args.length > 0 && args[0] == mosaicMusicList) {
                refreshMosaicMusicCount();
            }
        } else if (id == NotificationCenter.stickersDidLoad || id == NotificationCenter.recentDocumentsDidLoad && args.length > 0 && Boolean.TRUE.equals(args[0])) {
            if (account == currentAccount && oriSettingsMosaic != null) oriSettingsMosaic.refreshMediaCounts(currentAccount);
        } else if (id == NotificationCenter.profileMusicUpdated) {
            mosaicMusicList = null;
            refreshMosaicMusic();
        } else if (id == NotificationCenter.newSessionReceived) {
            refreshMosaicDevices();
        } else if (id == NotificationCenter.updateInterfaces) {
            setInfo();
        } else if (id == NotificationCenter.newSuggestionsAvailable) {
            if (listView != null) {
                listView.adapter.update(true);
            }
        }
    }

    private void refreshMosaicDevices() {
        if (mosaicDevicesLoading) {
            mosaicDevicesRefreshPending = true;
            return;
        }
        mosaicDevicesLoading = true;
        org.telegram.tgnet.tl.TL_account.getAuthorizations request = new org.telegram.tgnet.tl.TL_account.getAuthorizations();
        int requestId = getConnectionsManager().sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            mosaicDevicesLoading = false;
            if (response instanceof org.telegram.tgnet.tl.TL_account.authorizations) {
                org.telegram.tgnet.tl.TL_account.authorizations authorizations =
                    (org.telegram.tgnet.tl.TL_account.authorizations) response;
                mosaicDeviceCreated = new long[authorizations.authorizations.size()];
                for (int i = 0; i < mosaicDeviceCreated.length; i++) {
                    mosaicDeviceCreated[i] = authorizations.authorizations.get(i).date_created;
                }
                updateMosaicDeviceCount();
            }
            if (mosaicDevicesRefreshPending) {
                mosaicDevicesRefreshPending = false;
                if (origramStatusVisible) refreshMosaicDevices();
            }
        }));
        getConnectionsManager().bindRequestToGuid(requestId, classGuid);
    }

    private void updateMosaicDeviceCount() {
        AndroidUtilities.cancelRunOnUIThread(mosaicDeviceExpiry);
        if (mosaicDeviceCreated == null) {
            if (oriSettingsMosaic != null) oriSettingsMosaic.setDeviceCount(-1, 0);
            return;
        }
        long recentSeconds = SessionsActivity.getRecentSessionSeconds();
        if (recentSeconds == 0) {
            if (oriSettingsMosaic != null) oriSettingsMosaic.setDeviceCount(mosaicDeviceCreated.length, 0);
            return;
        }
        long now = getConnectionsManager().getCurrentTime();
        long nextExpiry = Long.MAX_VALUE;
        int recent = 0;
        for (long created : mosaicDeviceCreated) {
            if (created <= 0) continue;
            long expiry = created + recentSeconds;
            if (expiry > now) {
                recent++;
                nextExpiry = Math.min(nextExpiry, expiry);
            }
        }
        if (oriSettingsMosaic != null) {
            oriSettingsMosaic.setDeviceCount(mosaicDeviceCreated.length - recent, recent);
        }
        // Reclassify at the next actual anniversary without polling the network.
        // On resume the cached timestamps are re-evaluated immediately.
        if (origramStatusVisible && nextExpiry != Long.MAX_VALUE) {
            AndroidUtilities.runOnUIThread(mosaicDeviceExpiry, Math.max(1000L, (nextExpiry - now) * 1000L));
        }
    }

    private TextView createIdentityCapsule(Context context, boolean phone) {
        TextView view = phone ? new HiddenPhoneLabel(context) : new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setPadding(dp(10), 0, dp(10), 0);
        return view;
    }

    // A compact centered label can use a BoringLayout or a horizontally
    // scrolling single-line layout. Neither is required to expose the
    // selection rectangles used by ordinary span-based spoilers.
    private static final class HiddenPhoneLabel extends TextView {
        private boolean hidden;
        private org.telegram.ui.Components.spoilers.SpoilerEffect effect;

        HiddenPhoneLabel(Context context) {
            super(context);
        }

        void setPhone(String phone, boolean hidden) {
            this.hidden = hidden;
            // Use the same fixed placeholder as the profile, regardless of phone format.
            String text = hidden ? ProfileActivity.ORI_HIDDEN_PHONE_PLACEHOLDER : phone;
            if (!TextUtils.equals(getText(), text)) setText(text);
            setContentDescription(hidden ? LocaleController.getString(R.string.PhoneHidden) : null);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!hidden) {
                super.onDraw(canvas);
                return;
            }
            // Never call TextView.onDraw for the hidden digits, even when the
            // particle bounds are not ready or the label is captured by ItemOptions.
            if (getWidth() <= 0 || getHeight() <= 0 || TextUtils.isEmpty(getText())) return;
            int contentLeft = getCompoundPaddingLeft();
            int contentRight = getWidth() - getCompoundPaddingRight();
            int contentWidth = contentRight - contentLeft;
            if (contentWidth <= 0) return;
            int width = Math.min(contentWidth, (int) Math.ceil(getPaint().measureText(getText().toString())));
            Paint.FontMetricsInt fm = getPaint().getFontMetricsInt();
            int top = Math.max(getExtendedPaddingTop(), getBaseline() + fm.ascent);
            int bottom = Math.min(getHeight() - getExtendedPaddingBottom(), getBaseline() + fm.descent);
            int left = contentLeft + (contentWidth - width) / 2;
            if (width <= 0 || bottom <= top) return;
            if (effect == null) {
                effect = new org.telegram.ui.Components.spoilers.SpoilerEffect();
                effect.setParentView(this);
            }
            android.graphics.Rect bounds = effect.getBounds();
            if (bounds.left != left || bounds.top != top || bounds.right != left + width || bounds.bottom != bottom) {
                effect.setBounds(left, top, left + width, bottom);
                effect.updateMaxParticles();
            }
            effect.setColor(getCurrentTextColor());
            // TextView's drawing canvas includes scroll offsets.
            canvas.save();
            canvas.translate(getScrollX(), getScrollY());
            effect.draw(canvas);
            canvas.restore();
        }
    }

    private void showIdentityOptions(TextView anchor) {
        TLRPC.User user = getUserConfig().getCurrentUser();
        if (user == null || getParentActivity() == null || !anchor.isShown()) return;

        final boolean phone = anchor == subtitleView;
        final boolean username = anchor == usernameView;
        String publicUsername = UserObject.getPublicUsername(user);
        final String value = phone ? user.phone
                : username ? (TextUtils.isEmpty(publicUsername) ? null : "@" + publicUsername)
                : UserObject.getUserName(user);
        final int copied = phone ? R.string.PhoneCopied
                : username ? R.string.UsernameCopied : R.string.TextCopied;
        final ItemOptions options = ItemOptions.makeOptions(this, anchor);
        options.setStableScrimFade();
        options.setLongPressSelectionEnabled(false);
        options.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        // Highlight just the tapped label, not the whole header/identity row.
        options.setScrimViewBackground(Theme.createRoundRectDrawable(dp(18),
                getThemedColor(Theme.key_windowBackgroundWhite)));
        options.setViewAdditionalOffsets(dp(4), dp(2), dp(4), dp(2));
        if (!TextUtils.isEmpty(value)) {
            options.add(R.drawable.msg_copy, getString(username ? R.string.ProfileCopyUsername : R.string.Copy), () -> {
                // In particular, never copy the masked zeros from subtitleView.
                if (AndroidUtilities.addToClipboard(value)) {
                    BulletinFactory.of(this).createCopyBulletin(getString(copied)).show();
                }
            });
        }
        options.add(phone ? R.drawable.menu_storage_path : R.drawable.msg_edit,
                getString(phone ? R.string.ProfilePhoneEdit : username ? R.string.ProfileUsernameEdit : R.string.EditName),
                () -> {
                    if (phone) {
                        presentFragment(new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_CHANGE_PHONE_NUMBER));
                    } else if (username) {
                        presentFragment(new ChangeUsernameActivity());
                    } else {
                        presentFragment(new ChangeNameActivity(getResourceProvider()));
                    }
                });
        if (phone && !TextUtils.isEmpty(user.phone)) {
            boolean hidden = ProfileActivity.isOriPhoneHidden(currentAccount, user.id);
            boolean ru = "ru".equals(LocaleController.getInstance().getCurrentLocale().getLanguage());
            options.add(R.drawable.msg_archive_hide,
                    hidden ? (ru ? "Показать номер" : "Show number") : (ru ? "Скрыть номер" : "Hide number"), () -> {
                        TLRPC.User current = getUserConfig().getCurrentUser();
                        if (current == null || current.id != user.id) return;
                        getMessagesController().getMainSettings().edit()
                                .putBoolean("origram_hide_profile_phone_" + current.id,
                                        !ProfileActivity.isOriPhoneHidden(currentAccount, current.id)).apply();
                        getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_PHONE);
                        refreshOriPhone(current);
                    });
        }
        options.show();
    }

    public void setInfo() {
        setInfo(getUserConfig().getCurrentUser());
    }

    public void setInfo(TLRPC.User user) {
        if (avatarView == null) return;
        updateTitleStatus(user);
        updateTitleRating();
        if (avatarUploadingRequest != -1) return;

        avatarDrawable.setInfo(user);
        avatarView.setForUserOrChat(user, avatarDrawable);
        titleView.setText(UserObject.getUserName(user));
        refreshOriPhone(user);
        final String username = UserObject.getPublicUsername(user);
        usernameView.setText(TextUtils.isEmpty(username) ? "" : "@" + username);
        usernameView.setVisibility(TextUtils.isEmpty(username) ? View.GONE : View.VISIBLE);
        ((LinearLayout.LayoutParams) usernameView.getLayoutParams()).setMarginStart(subtitleView.getVisibility() == View.GONE ? 0 : dp(5));

        versionView.setText(getVersionName());
        if (listView != null) listView.requestLayout();
        if (accountCarousel != null) accountCarousel.refreshAccounts();
        updateMosaicProfileBackground();
    }

    private void updateTitleRating() {
        if (titleRatingView == null) return;
        final TLRPC.UserFull info = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        final boolean visible = info != null && info.stars_rating != null;
        titleRatingView.set(visible ? info.stars_rating : null);
        titleRatingView.setVisibility(visible ? View.VISIBLE : View.GONE);
        titleRatingView.setVisibility(visible);
        TLRPC.User user = getUserConfig().getCurrentUser();
        MessagesController.PeerColor color = user == null ? null : MessagesController.PeerColor.fromCollectible(user.emoji_status);
        if (color == null && user != null && getMessagesController().profilePeerColors != null) {
            color = getMessagesController().profilePeerColors.getColor(UserObject.getProfileColorId(user));
        }
        titleRatingView.updateColors(color);
    }

    private void updateTitleStatus(TLRPC.User user) {
        if (titleStatusView == null || titleStatusDrawable == null) return;
        titleStatusDrawable.setCurrentAccount(currentAccount);
        titleStatusDrawable.setColor(getThemedColor(Theme.key_profile_verifiedBackground));
        final Long emojiId = UserObject.getEmojiStatusDocumentId(user);
        final boolean premium = user != null && getMessagesController().isPremiumUser(user);
        final boolean animated = !titleStatusDrawable.isEmpty() && titleStatusView.isShown();
        if (emojiId != null) {
            titleStatusDrawable.set(emojiId, animated);
            titleStatusDrawable.setParticles(user.emoji_status instanceof TLRPC.TL_emojiStatusCollectible, animated);
        } else if (premium) {
            if (titlePremiumDrawable == null) {
                titlePremiumDrawable = titleView.getResources().getDrawable(R.drawable.msg_premium_liststar).mutate();
            }
            titleStatusDrawable.set(titlePremiumDrawable, animated);
            titleStatusDrawable.setParticles(false, animated);
        } else {
            titleStatusDrawable.set((Drawable) null, false);
            titleStatusDrawable.setParticles(false, false);
        }
        titleStatusView.setVisibility(titleStatusDrawable.isEmpty() ? View.GONE : View.VISIBLE);
        titleStatusView.setClickable(premium);
        titleStatusView.invalidate();
    }

    private void dismissTitleStatusPopup() {
        if (titleStatusPopup != null) {
            final SelectAnimatedEmojiDialog.SelectAnimatedEmojiDialogWindow popup = titleStatusPopup;
            titleStatusPopup = null;
            popup.dismiss();
        }
    }

    private void showTitleStatusSelect() {
        final TLRPC.User user = getUserConfig().getCurrentUser();
        if (titleStatusPopup != null || user == null || !getMessagesController().isPremiumUser(user)
                || getContext() == null || fragmentView == null || !titleStatusView.isShown()) return;
        final int[] anchor = new int[2];
        final int[] root = new int[2];
        titleStatusView.getLocationOnScreen(anchor);
        fragmentView.getLocationOnScreen(root);
        final int centerX = anchor[0] - root[0] + titleStatusView.getWidth() / 2;
        final int centerY = anchor[1] - root[1] + titleStatusView.getHeight() / 2;
        final int popupWidth = (int) Math.min(dp(340 - 16), fragmentView.getWidth() * .95f);
        final int xoff = MathUtils.clamp(centerX - popupWidth / 2, 0, Math.max(0, fragmentView.getWidth() - popupWidth));
        final int yoff = centerY - fragmentView.getHeight() - dp(16);
        final SelectAnimatedEmojiDialog picker = new SelectAnimatedEmojiDialog(this, getContext(), true,
                Math.max(0, centerX - xoff), SelectAnimatedEmojiDialog.TYPE_EMOJI_STATUS, true, getResourceProvider(), 16) {
            @Override
            protected boolean willApplyEmoji(View view, Long documentId, TLRPC.Document document, TL_stars.TL_starGiftUnique gift, Integer until) {
                if (gift != null) {
                    final TL_stars.SavedStarGift saved = StarsController.getInstance(currentAccount).findUserStarGift(gift.id);
                    return saved == null || MessagesController.getGlobalMainSettings().getInt("statusgiftpage", 0) >= 2;
                }
                return true;
            }

            @Override
            protected void onEmojiSelected(View view, Long documentId, TLRPC.Document document, TL_stars.TL_starGiftUnique gift, Integer until) {
                final TLRPC.EmojiStatus status;
                if (gift != null) {
                    final TL_stars.SavedStarGift saved = StarsController.getInstance(currentAccount).findUserStarGift(gift.id);
                    if (saved != null && MessagesController.getGlobalMainSettings().getInt("statusgiftpage", 0) < 2) {
                        MessagesController.getGlobalMainSettings().edit().putInt("statusgiftpage",
                                MessagesController.getGlobalMainSettings().getInt("statusgiftpage", 0) + 1).apply();
                        dismissTitleStatusPopup();
                        new StarGiftSheet(SettingsActivity.this.getContext(), currentAccount,
                                getUserConfig().getClientUserId(), getResourceProvider()).set(saved, null).setupWearPage().show();
                        return;
                    }
                    final TLRPC.TL_inputEmojiStatusCollectible collectible = new TLRPC.TL_inputEmojiStatusCollectible();
                    collectible.collectible_id = gift.id;
                    if (until != null) {
                        collectible.flags |= 1;
                        collectible.until = until;
                    }
                    status = collectible;
                } else if (documentId == null) {
                    status = new TLRPC.TL_emojiStatusEmpty();
                } else {
                    final TLRPC.TL_emojiStatus emoji = new TLRPC.TL_emojiStatus();
                    emoji.document_id = documentId;
                    if (until != null) {
                        emoji.flags |= 1;
                        emoji.until = until;
                    }
                    status = emoji;
                }
                getMessagesController().updateEmojiStatus(status, gift);
                updateTitleStatus(getUserConfig().getCurrentUser());
                dismissTitleStatusPopup();
            }
        };
        picker.setExpireDateHint(DialogObject.getEmojiStatusUntil(user.emoji_status));
        if (user.emoji_status instanceof TLRPC.TL_emojiStatusCollectible && UserObject.getEmojiStatusDocumentId(user) != null) {
            picker.setSelected(((TLRPC.TL_emojiStatusCollectible) user.emoji_status).collectible_id);
        } else {
            picker.setSelected(UserObject.getEmojiStatusDocumentId(user));
        }
        picker.setSaveState(3);
        picker.setScrimDrawable(titleStatusDrawable, titleStatusView);
        titleStatusPopup = new SelectAnimatedEmojiDialog.SelectAnimatedEmojiDialogWindow(picker,
                LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT) {
            @Override
            public void dismiss() {
                super.dismiss();
                if (titleStatusPopup == this) titleStatusPopup = null;
            }
        };
        titleStatusPopup.showAsDropDown(fragmentView, xoff, yoff, Gravity.TOP | Gravity.LEFT);
        titleStatusPopup.dimBehind();
    }

    private void refreshOriPhone(TLRPC.User user) {
        if (subtitleView == null) return;
        final String phone = user != null && !TextUtils.isEmpty(user.phone)
            ? PhoneFormat.getInstance().format("+" + user.phone) : "";
        final boolean hidden = user != null && !TextUtils.isEmpty(phone) && ProfileActivity.isOriPhoneHidden(currentAccount, user.id);
        ((HiddenPhoneLabel) subtitleView).setPhone(phone, hidden);
        subtitleView.setVisibility(TextUtils.isEmpty(phone) ? View.GONE : View.VISIBLE);
    }

    private void openCurrentProfile() {
        // Reuse the actual tab when Settings is above MainTabs, keeping its navigation capsule.
        if (getParentLayout() != null) {
            java.util.List<BaseFragment> stack = getParentLayout().getFragmentStack();
            int index = stack.indexOf(this);
            if (index > 0 && stack.get(index - 1) instanceof MainTabsActivity) {
                ((MainTabsActivity) stack.get(index - 1)).openProfileFromSettings();
                finishFragment();
                return;
            }
        }
        Bundle args = new Bundle();
        args.putLong("user_id", UserConfig.getInstance(currentAccount).getClientUserId());
        args.putBoolean("my_profile", true);
        presentFragment(new ProfileActivity(args));
    }

    private boolean carouselSwitchPending;
    private int[] incomingProfileColors;
    private long incomingProfileEmojiId;
    private int incomingProfileEmojiAccount;

    private void switchFromCarousel(int account) {
        if (carouselSwitchPending || account == currentAccount || !UserConfig.getInstance(account).isClientActivated()) return;
        LaunchActivity launch = LaunchActivity.instance;
        if (launch == null || isFinished) return;
        carouselSwitchPending = true;
        // The account switch rebuilds the navigation stack. A transient window snapshot
        // keeps the settled avatar and old account data in place until the new screen is ready.
        if (Build.VERSION.SDK_INT < 26 || contentView == null || !contentView.isAttachedToWindow()
            || contentView.getWidth() <= 0 || contentView.getHeight() <= 0
            || !(launch.getWindow().getDecorView() instanceof ViewGroup)) {
            completeCarouselSwitch(launch, account, null, null);
            return;
        }
        final ViewGroup decor = (ViewGroup) launch.getWindow().getDecorView();
        final int[] location = new int[2];
        final int[] decorLocation = new int[2];
        contentView.getLocationInWindow(location);
        decor.getLocationInWindow(decorLocation);
        final android.graphics.Rect bounds = new android.graphics.Rect(location[0], location[1],
            location[0] + contentView.getWidth(), location[1] + contentView.getHeight());
        try {
            final android.graphics.Bitmap snapshot = android.graphics.Bitmap.createBitmap(
                bounds.width(), bounds.height(), android.graphics.Bitmap.Config.ARGB_8888);
            android.view.PixelCopy.request(launch.getWindow(), bounds, snapshot, result -> {
                if (!carouselSwitchPending || isFinished || !contentView.isAttachedToWindow()) {
                    carouselSwitchPending = false;
                    snapshot.recycle();
                    return;
                }
                if (result != android.view.PixelCopy.SUCCESS || !decor.isAttachedToWindow()) {
                    snapshot.recycle();
                    completeCarouselSwitch(launch, account, null, null);
                    return;
                }
                ImageView previous = new ImageView(launch);
                previous.setImageBitmap(snapshot);
                previous.setScaleType(ImageView.ScaleType.FIT_XY);
                previous.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                previous.layout(bounds.left - decorLocation[0], bounds.top - decorLocation[1],
                    bounds.right - decorLocation[0], bounds.bottom - decorLocation[1]);
                decor.getOverlay().add(previous);
                completeCarouselSwitch(launch, account, decor, previous);
            }, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException | OutOfMemoryError e) {
            FileLog.e(e);
            completeCarouselSwitch(launch, account, null, null);
        }
    }

    private void completeCarouselSwitch(LaunchActivity launch, int account, ViewGroup decor, ImageView previous) {
        if (!carouselSwitchPending) return;
        carouselSwitchPending = false;
        final Runnable clear = () -> {
            if (previous != null && decor != null) {
                decor.getOverlay().remove(previous);
                previous.setImageDrawable(null);
            }
        };
        try {
            if (isFinished || !UserConfig.getInstance(account).isClientActivated()) {
                clear.run();
                return;
            }
            final int previousAccount = currentAccount;
            final int[] previousColors = topView != null ? topView.visibleProfileColors() : null;
            final long previousEmoji = topView != null ? topView.emojiId : 0;
            final String[] previousMetrics = oriSettingsMosaic != null ? oriSettingsMosaic.accountMetrics() : null;
            int sourceTab = MainTabsActivity.defaultSettingsOriginTab();
            if (getParentLayout() != null) {
                java.util.List<BaseFragment> stack = getParentLayout().getFragmentStack();
                for (int i = stack.indexOf(this) - 1; i >= 0; i--) {
                    if (stack.get(i) instanceof MainTabsActivity) {
                        sourceTab = ((MainTabsActivity) stack.get(i)).getSettingsOriginTab();
                        break;
                    }
                }
            }
            final int originTab = sourceTab;
            launch.switchToAccount(account, true, ignored -> new MainTabsActivity().openSettingsOriginInitially(originTab));
            SettingsActivity next = new SettingsActivity();
            next.setCurrentAccount(account);
            next.incomingProfileColors = previousColors;
            next.incomingProfileEmojiId = previousEmoji;
            next.incomingProfileEmojiAccount = previousAccount;
            if (UserConfig.selectedAccount != account || !launch.presentFragment(next, false, true)) {
                clear.run();
                return;
            }
            View nextView = next.getFragmentView();
            final boolean[] revealed = {false};
            Runnable reveal = () -> {
                clear.run();
                if (revealed[0]) return;
                revealed[0] = true;
                if (next.topView != null) next.topView.animateIncomingProfileColors();
                if (next.oriSettingsMosaic != null) next.oriSettingsMosaic.revealAccountMetrics(previousMetrics);
            };
            // Keep the old frame until the replacement has been measured and
            // laid out. postOnAnimation could run before that first layout.
            if (nextView != null) {
                androidx.core.view.OneShotPreDrawListener.add(nextView, reveal);
                nextView.invalidate();
            } else reveal.run();
            if (previous != null) AndroidUtilities.runOnUIThread(reveal, 500);
        } catch (RuntimeException e) {
            clear.run();
            FileLog.e(e);
        }
    }

    private void addAccountFromCarousel() {
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) {
                presentFragment(new LoginActivity(a));
                return;
            }
        }
    }

    private final class AccountCarousel extends FrameLayout {
        private View addAccountButton;
        private final ArrayList<Integer> accounts = new ArrayList<>();
        private final ArrayList<BackupImageView> avatars = new ArrayList<>();
        private final int touchSlop;
        private int currentIndex;
        private float position, downX, downY, downPosition;
        private boolean dragging, vertical, settling;
        private android.view.VelocityTracker velocityTracker;
        private ValueAnimator settleAnimator;
        private BackupImageView reorderAvatar;
        private int reorderOriginalIndex = -1;
        private float reorderX, reorderOffset;
        private float carouselDirection() {
            return LocaleController.isRTL ? -1f : 1f;
        }
        private final Runnable reorderEdgeTick = new Runnable() {
            @Override
            public void run() {
                if (reorderAvatar == null) return;
                float edge = dp(38);
                float next = position;
                if (reorderX < -getWidth() / 2f + edge) next -= .18f * carouselDirection();
                else if (reorderX > getWidth() / 2f - edge) next += .18f * carouselDirection();
                next = MathUtils.clamp(next, 0f, accounts.size() - 1f);
                if (next != position) {
                    position = next;
                    moveReorderedAvatar();
                }
                postDelayed(this, 32);
            }
        };

        AccountCarousel(Context context) {
            super(context);
            touchSlop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
            setClipChildren(false);
            setClipToPadding(false);
        }

        boolean isCarouselVisible() {
            return accounts.size() > 1 || addAccountButton != null;
        }

        void refreshAccounts() {
            ArrayList<Integer> next = new ArrayList<>();
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                if (UserConfig.getInstance(a).isClientActivated()) next.add(a);
            }
            if (!next.contains(currentAccount)) next.add(currentAccount);
            Collections.sort(next, (a, b) -> {
                int order = Long.compare(UserConfig.getInstance(a).loginTime, UserConfig.getInstance(b).loginTime);
                return order != 0 ? order : Integer.compare(a, b);
            });
            if (reorderAvatar != null) return;
            ArrayList<String> savedOrder = new ArrayList<>(java.util.Arrays.asList(
                getContext().getSharedPreferences("origram_account_carousel", Context.MODE_PRIVATE)
                    .getString("order", "").split(",")));
            Collections.sort(next, (a, b) -> {
                int first = savedOrder.indexOf(Long.toString(UserConfig.getInstance(a).getClientUserId()));
                int second = savedOrder.indexOf(Long.toString(UserConfig.getInstance(b).getClientUserId()));
                return Integer.compare(first < 0 ? Integer.MAX_VALUE : first, second < 0 ? Integer.MAX_VALUE : second);
            });
            if (accounts.equals(next)) {
                if (!dragging && !settling) updateImages();
                return;
            }
            cancelSettle();
            dragging = vertical = false;
            accounts.clear();
            accounts.addAll(next);
            currentIndex = accounts.indexOf(currentAccount);
            position = currentIndex;
            removeAllViews();
            avatars.clear();
            for (int i = 0; i < accounts.size(); i++) {
                BackupImageView avatar = new BackupImageView(getContext()) {
                    @Override public boolean dispatchTouchEvent(MotionEvent event) {
                        // Extra recording space is decorative, not a wider tap target.
                        if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                                && Math.abs(event.getX() - getWidth() / 2f) > dp(45)) return false;
                        return super.dispatchTouchEvent(event);
                    }
                };
                avatar.setRoundRadius(dp(45));
                avatar.setSize(dp(90), dp(90));
                avatar.setClipToOutline(false);
                avatar.setClickable(true);
                avatar.setFocusable(true);
                avatar.setOnClickListener(v -> {
                    int index = avatars.indexOf(avatar);
                    if (index < 0 || reorderAvatar != null) return;
                    if (index == currentIndex) openCurrentProfile();
                    else settleTo(index, true);
                });
                avatar.setOnLongClickListener(v -> beginReorder(avatar));
                avatars.add(avatar);
                // Reserve recording space for both the hat and the outer wreath.
                // The actual photo remains 90 dp and centered in this view.
                addView(avatar, LayoutHelper.createFrame(106, 120, Gravity.CENTER));
            }
            addAccountButton = null;
            if (accounts.size() < UserConfig.MAX_ACCOUNT_COUNT) {
                addAccountButton = new View(getContext()) {
                    private final Paint plusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

                    @Override
                    protected void onDraw(Canvas canvas) {
                        super.onDraw(canvas);
                        plusPaint.setColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
                        plusPaint.setStrokeWidth(dp(3));
                        plusPaint.setStrokeCap(Paint.Cap.ROUND);
                        float cx = getWidth() / 2f, cy = getHeight() / 2f;
                        float arm = dp(15);
                        canvas.drawLine(cx - arm, cy, cx + arm, cy, plusPaint);
                        canvas.drawLine(cx, cy - arm, cx, cy + arm, plusPaint);
                    }
                };
                addAccountButton.setContentDescription(getString(R.string.AddAccount));
                addAccountButton.setFocusable(true);
                addAccountButton.setOnClickListener(v -> {
                    if (!dragging && !settling) addAccountFromCarousel();
                });
                addView(addAccountButton, LayoutHelper.createFrame(90, 90, Gravity.CENTER));
            }
            updateImages();
            setVisibility(isCarouselVisible() ? VISIBLE : GONE);
            if (avatarGooey != null) {
                avatarGooey.setVisibility(isCarouselVisible() ? INVISIBLE : VISIBLE);
            }
            applyPosition();
        }

        private void updateImages() {
            if (addAccountButton != null) {
                int ink = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
                int surface = getThemedColor(Theme.key_windowBackgroundWhite);
                addAccountButton.setBackground(OriSettingsMosaic.flatRipple(surface, (ink & 0x00FFFFFF) | 0x24000000, 45));
                addAccountButton.invalidate();
            }
            for (int i = 0; i < accounts.size(); i++) {
                int account = accounts.get(i);
                TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();
                if (user == null) continue;
                BackupImageView avatar = avatars.get(i);
                AvatarDrawable fallback = new AvatarDrawable();
                fallback.setInfo(account, user);
                avatar.getImageReceiver().setCurrentAccount(account);
                avatar.setForUserOrChat(user, fallback);
                avatar.setContentDescription(UserObject.getUserName(user));
            }
        }

        private float slot(float distance) {
            if (distance <= 1f) return 82f * distance;
            if (distance <= 2f) return 82f + 59f * (distance - 1f);
            return 141f + 46f * (distance - 2f);
        }

        private float slotScale(float distance) {
            if (distance <= 1f) return AndroidUtilities.lerp(1f, .65f, distance);
            if (distance <= 2f) return AndroidUtilities.lerp(.65f, .50f, distance - 1f);
            return AndroidUtilities.lerp(.50f, .45f, Math.min(1f, distance - 2f));
        }

        private float slotAlpha(float distance) {
            if (distance <= 1f) return AndroidUtilities.lerp(1f, .75f, distance);
            if (distance <= 2f) return AndroidUtilities.lerp(.75f, .50f, distance - 1f);
            if (distance <= 3f) return AndroidUtilities.lerp(.50f, .30f, distance - 2f);
            return Math.max(0, .30f * (4f - distance));
        }

        private float spacingFactor() {
            return Math.max(.80f, getWidth() / (float) dp(360));
        }

        private void applyPosition() {
            float spacing = spacingFactor();
            for (int i = 0; i < avatars.size(); i++) {
                BackupImageView avatar = avatars.get(i);
                applySlot(avatar, i, spacing);
                if (avatar == reorderAvatar) {
                    avatar.setTranslationX(reorderX);
                    avatar.setScaleX(.88f);
                    avatar.setScaleY(.88f);
                    avatar.setAlpha(1f);
                    avatar.setTranslationZ(10f);
                    avatar.setVisibility(VISIBLE);
                }
            }
            if (addAccountButton != null) {
                applySlot(addAccountButton, accounts.size(), spacing);
            }
            invalidate();
        }

        private void applySlot(View child, int index, float spacing) {
            float delta = index - position;
            float distance = Math.abs(delta);
            float scale = slotScale(distance);
            child.setTranslationX(carouselDirection() * Math.signum(delta) * dp(slot(distance)) * spacing);
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setAlpha(slotAlpha(distance));
            child.setTranslationZ(4f - Math.min(4f, distance));
            child.setVisibility(distance < 4f ? VISIBLE : INVISIBLE);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            applyPosition();
        }

        private void cancelSettle() {
            if (settleAnimator != null) {
                settleAnimator.removeAllListeners();
                settleAnimator.cancel();
                settleAnimator = null;
            }
            settling = false;
        }

        private void settleTo(int index, boolean commit) {
            cancelSettle();
            final int target = Math.max(0, Math.min(accounts.size() - 1, index));
            settling = true;
            settleAnimator = ValueAnimator.ofFloat(position, target);
            settleAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            settleAnimator.setDuration((long) Math.min(360, 170 + Math.abs(target - position) * 55));
            settleAnimator.addUpdateListener(a -> {
                position = (float) a.getAnimatedValue();
                applyPosition();
            });
            settleAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    settleAnimator = null;
                    settling = false;
                    position = target;
                    applyPosition();
                    if (commit && target != currentIndex && isAttachedToWindow()) {
                        performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                        switchFromCarousel(accounts.get(target));
                    }
                }
            });
            settleAnimator.start();
        }

        private boolean beginReorder(BackupImageView avatar) {
            if (settling || dragging || vertical || carouselSwitchPending || accounts.size() < 2) return false;
            int index = avatars.indexOf(avatar);
            if (index < 0) return false;
            reorderOriginalIndex = index;
            reorderX = avatar.getTranslationX();
            reorderOffset = reorderX - (downX - getWidth() / 2f);
            // Cancel the original child's click gesture before taking over the drag.
            long now = android.os.SystemClock.uptimeMillis();
            MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, downX, downY, 0);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            reorderAvatar = avatar;
            getParent().requestDisallowInterceptTouchEvent(true);
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            applyPosition();
            removeCallbacks(reorderEdgeTick);
            postDelayed(reorderEdgeTick, 32);
            return true;
        }

        private void moveReorderedAvatar() {
            if (reorderAvatar == null) return;
            int from = avatars.indexOf(reorderAvatar);
            if (from < 0) return;
            int target = from;
            float best = Float.MAX_VALUE;
            for (int i = 0; i < accounts.size(); i++) {
                float delta = i - position;
                float x = carouselDirection() * Math.signum(delta) * dp(slot(Math.abs(delta))) * spacingFactor();
                float distance = Math.abs(reorderX - x);
                if (distance < best) {
                    best = distance;
                    target = i;
                }
            }
            if (from != target) {
                accounts.add(target, accounts.remove(from));
                avatars.add(target, avatars.remove(from));
                currentIndex = accounts.indexOf(currentAccount);
                performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            }
            applyPosition();
        }

        private void finishReorder(boolean save) {
            if (reorderAvatar == null) return;
            removeCallbacks(reorderEdgeTick);
            int index = avatars.indexOf(reorderAvatar);
            if (!save && index >= 0 && reorderOriginalIndex >= 0 && index != reorderOriginalIndex) {
                accounts.add(reorderOriginalIndex, accounts.remove(index));
                avatars.add(reorderOriginalIndex, avatars.remove(index));
            }
            if (save) {
                ArrayList<String> ids = new ArrayList<>();
                for (int account : accounts) ids.add(Long.toString(UserConfig.getInstance(account).getClientUserId()));
                getContext().getSharedPreferences("origram_account_carousel", Context.MODE_PRIVATE)
                    .edit().putString("order", TextUtils.join(",", ids)).apply();
            }
            reorderAvatar = null;
            reorderOriginalIndex = -1;
            currentIndex = accounts.indexOf(currentAccount);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            if (isAttachedToWindow()) settleTo(currentIndex, false);
            else {
                position = currentIndex;
                applyPosition();
            }
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (carouselSwitchPending) return true;
            if (reorderAvatar != null) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_MOVE) {
                    reorderX = MathUtils.clamp(event.getX() - getWidth() / 2f + reorderOffset, -getWidth() / 2f, getWidth() / 2f);
                    moveReorderedAvatar();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    finishReorder(action == MotionEvent.ACTION_UP);
                    if (velocityTracker != null) {
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                }
                return true;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (velocityTracker != null) velocityTracker.recycle();
                velocityTracker = android.view.VelocityTracker.obtain();
            }
            if (velocityTracker != null) velocityTracker.addMovement(event);
            boolean handled = super.dispatchTouchEvent(event);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (velocityTracker != null) {
                    velocityTracker.recycle();
                    velocityTracker = null;
                }
            }
            return handled;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    downPosition = position;
                    dragging = vertical = false;
                    if (settling) return true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (!vertical && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                        dragging = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) vertical = true;
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (settling) return true;
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (!dragging && !vertical && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                        dragging = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) {
                        position = MathUtils.clamp(downPosition - carouselDirection() * dx / (dp(82) * spacingFactor()), 0f, accounts.size() - 1f);
                        applyPosition();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        float velocity = 0f;
                        if (velocityTracker != null) {
                            velocityTracker.computeCurrentVelocity(1000);
                            velocity = velocityTracker.getXVelocity();
                        }
                        float projected = position - MathUtils.clamp(carouselDirection() * velocity * .12f / (dp(82) * spacingFactor()), -2f, 2f);
                        settleTo(Math.round(projected), true);
                    }
                    dragging = false;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) settleTo(currentIndex, false);
                    dragging = false;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
            }
            return true;
        }

        @Override
        protected void onDetachedFromWindow() {
            finishReorder(false);
            removeCallbacks(reorderEdgeTick);
            cancelSettle();
            dragging = false;
            position = currentIndex;
            if (velocityTracker != null) {
                velocityTracker.recycle();
                velocityTracker = null;
            }
            super.onDetachedFromWindow();
        }
    }

    private void handleSettingsMenu(int id) {
        if (id == -1) {
            finishFragment();
        } else if (id == 2) {
            presentSettingFragment(new LogoutActivity());
        } else if (id == 3) {
            Bundle args = new Bundle();
            args.putLong("user_id", getUserConfig().getClientUserId());
            args.putBoolean(QrShareActivity.ARG_IMMEDIATE, true);
            presentFragment(new QrShareActivity(args));
        } else if (id == 4) {
            GiftRecipientSheet.open(BirthdayController.getInstance(currentAccount).getState());
        } else if (id == 28 && oriSettingsMosaic != null) {
            oriSettingsMosaic.showDividerChoices();
        }
    }

    private void openMosaicRecording() {
        presentSettingFragment(new OriGramRecordingSettingsActivity());
    }

    private void openMosaicInterface() {
        presentSettingFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)
            .withSettingsTitle(OriSettingsMosaic.personalizationTitle()));
    }

    private void openMosaicLogic() {
        presentSettingFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_LOGIC)
            .withSettingsTitle(ogText("behavior")));
    }

    private void openMosaicUtilities() {
        presentSettingFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_UTILITIES)
            .withSettingsTitle(OriSettingsMosaic.utilitiesTitle()));
    }

    private void refreshMosaicMusic() {
        long self = getUserConfig().getClientUserId();
        if (mosaicMusicList == null || mosaicMusicList.dialogId != self || mosaicMusicList.currentAccount != currentAccount) {
            mosaicMusicList = new MessagesController.SavedMusicList(currentAccount, self);
            mosaicMusicList.load();
        }
        refreshMosaicMusicCount();
    }

    private void refreshMosaicMusicCount() {
        if (oriSettingsMosaic != null && mosaicMusicList != null) {
            int count = mosaicMusicList.totalCount;
            oriSettingsMosaic.setMusicCount(count > 0 || mosaicMusicList.endReached ? count : -1);
        }
    }

    private void openMosaicMusic() {
        if (getParentActivity() == null) return;
        refreshMosaicMusic();
        if (mosaicMusicList == null) return;
        org.telegram.messenger.MediaController media = org.telegram.messenger.MediaController.getInstance();
        MessagesController.SavedMusicList active = media.currentSavedMusicList;
        if (active != null && active.currentAccount == currentAccount && active.dialogId == mosaicMusicList.dialogId
                && media.getPlayingMessageObject() != null && media.getPlayingMessageObject().isMusic()) {
            showDialog(new org.telegram.ui.Components.AudioPlayerAlert(getParentActivity(), getResourceProvider()));
        } else {
            showDialog(new org.telegram.ui.Components.AudioPlayerAlert(getParentActivity(), getResourceProvider(), mosaicMusicList));
        }
    }

    private void openAutoUpdateSettings() {
        if (getParentActivity() == null) return;
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(12), dp(20), dp(16));

        TextView title = new TextView(context);
        title.setText(ogText("auto_update_title"));
        title.setTextSize(17);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        title.setGravity(Gravity.CENTER);
        panel.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView description = new TextView(context);
        description.setText(ogText("auto_update_description"));
        description.setTextSize(14);
        description.setTextColor(getThemedColor(Theme.key_dialogTextGray2));
        description.setGravity(Gravity.CENTER);
        description.setPadding(0, dp(12), 0, dp(16));
        panel.addView(description, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        panel.addView(actions, new LinearLayout.LayoutParams(-1, dp(48)));
        TextView channel = new TextView(context);
        channel.setText("@kripimir404");
        channel.setTextSize(15);
        channel.setTypeface(AndroidUtilities.bold());
        channel.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteValueText));
        channel.setGravity(Gravity.CENTER);
        channel.setBackground(OriSettingsMosaic.flatRipple(getThemedColor(Theme.key_windowBackgroundGray), 0x22000000, 12));
        actions.addView(channel, new LinearLayout.LayoutParams(0, dp(48), 1f));

        TextView toggle = new TextView(context);
        toggle.setTextSize(15);
        toggle.setTypeface(AndroidUtilities.bold());
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(dp(6), 0, dp(6), 0);
        toggle.setMaxLines(2);
        toggle.setContentDescription(ogText("auto_update_title"));
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        toggleParams.setMarginStart(dp(8));
        actions.addView(toggle, toggleParams);
        Runnable updateToggle = () -> {
            boolean enabled = OriGramSystemIconInstaller.isAutoUpdateEnabled();
            toggle.setText(ogText(enabled ? "auto_update_on" : "auto_update_off"));
            toggle.setContentDescription(ogText("auto_update_title") + ": " + toggle.getText());
            toggle.setTextColor(getThemedColor(enabled ? Theme.key_featuredStickers_buttonText : Theme.key_dialogTextBlack));
            toggle.setBackground(OriSettingsMosaic.flatRipple(
                getThemedColor(enabled ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundGray),
                0x22000000, 12));
        };
        updateToggle.run();
        toggle.setOnClickListener(v -> {
            OriGramSystemIconInstaller.setAutoUpdateEnabled(!OriGramSystemIconInstaller.isAutoUpdateEnabled(), this, currentAccount);
            updateToggle.run();
            if (oriSettingsMosaic != null) oriSettingsMosaic.updateVersionStatus(currentAccount);
        });

        android.widget.ScrollView scroll = new org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView(context);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(false);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramNavigationScroll(scroll);
        channel.setOnClickListener(v -> {
            sheet.dismiss();
            Browser.openUrl(context, "https://t.me/kripimir404");
        });
        sheet.setOriGramModalHostRequested(true);
        showDialog(sheet);
    }

    private void openOrigramUpdate() {
        if (getParentActivity() == null) return;
        if (OriGramSystemIconInstaller.isDownloading(currentAccount)) {
            OriGramSystemIconInstaller.openAvailableUpdate(this, currentAccount, origramStatusChanged);
            return;
        }
        OriGramSystemIconInstaller.acknowledgeUpdate(currentAccount);
        Context context = getParentActivity();
        BottomSheet.Builder builder = new BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(12), dp(20), dp(16));
        ImageView sheetIcon = new ImageView(context);
        sheetIcon.setImageResource(R.drawable.origram_icon_sky_foreground);
        sheetIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sheetIcon.setColorFilter(getThemedColor(Theme.key_dialogTextGray2), android.graphics.PorterDuff.Mode.SRC_IN);
        sheetIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sheetIconParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        sheetIconParams.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(sheetIcon, sheetIconParams);
        TextView sheetTitle = new TextView(context);
        sheetTitle.setText("OriGram");
        sheetTitle.setTextSize(17);
        sheetTitle.setTextColor(getThemedColor(Theme.key_dialogTextGray2));
        sheetTitle.setGravity(Gravity.CENTER);
        panel.addView(sheetTitle, new LinearLayout.LayoutParams(-1, dp(36)));
        TextView version = new TextView(context);
        version.setTextSize(17);
        version.setTypeface(AndroidUtilities.bold());
        version.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        version.setText((ogText("version") + " ") + BuildVars.ORIGRAM_VERSION);
        version.setGravity(Gravity.CENTER);
        panel.addView(version, new LinearLayout.LayoutParams(-1, -2));
        TextView status = new TextView(context);
        status.setTextSize(15);
        status.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        status.setPadding(0, dp(4), 0, dp(12));
        status.setGravity(Gravity.CENTER);
        panel.addView(status, new LinearLayout.LayoutParams(-1, -2));
        TextView check = new TextView(context);
        check.setGravity(Gravity.CENTER);
        check.setTypeface(AndroidUtilities.bold());
        check.setTextSize(15);
        check.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteValueText));
        check.setBackground(OriSettingsMosaic.flatRipple(getThemedColor(Theme.key_windowBackgroundGray), 0x22000000, 12));
        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(buttons, new LinearLayout.LayoutParams(-1, dp(46)));
        buttons.addView(check, new LinearLayout.LayoutParams(0, dp(46), 1f));
        TextView install = new TextView(context);
        install.setGravity(Gravity.CENTER);
        install.setTypeface(AndroidUtilities.bold());
        install.setTextSize(15);
        install.setText(ogText("update"));
        install.setTextColor(getThemedColor(Theme.key_featuredStickers_buttonText));
        install.setBackground(OriSettingsMosaic.flatRipple(getThemedColor(Theme.key_featuredStickers_addButton), 0x22000000, 12));
        buttons.addView(install, new LinearLayout.LayoutParams(0, dp(46), 1f));
        android.widget.ScrollView scroll = new org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView(context);
        scroll.addView(panel);
        builder.setCustomView(scroll);
        builder.setApplyBottomPadding(false);
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setOriGramModalHostRequested(true);
        Runnable refresh = () -> {
            int state = OriGramSystemIconInstaller.getUpdateState(currentAccount);
            boolean available = state == OriGramSystemIconInstaller.UPDATE_AVAILABLE;
            String value;
            if (available) {
                value = (ogText("update_available") + ": ") + OriGramSystemIconInstaller.getAvailableVersion(currentAccount);
            } else if (state == OriGramSystemIconInstaller.UPDATE_CHECKING) value = ogText("update_checking");
            else if (state == OriGramSystemIconInstaller.UPDATE_CURRENT) value = ogText("update_current");
            else if (state == OriGramSystemIconInstaller.UPDATE_ERROR) value = ogText("updates_not_found");
            else value = ogText("unchecked");
            status.setText(value);
            check.setText(ogText("check_updates"));
            check.setVisibility(available ? View.GONE : View.VISIBLE);
            check.setEnabled(state != OriGramSystemIconInstaller.UPDATE_CHECKING);
            check.setAlpha(check.isEnabled() ? 1f : .5f);
            install.setVisibility(available ? View.VISIBLE : View.GONE);
        };
        check.setOnClickListener(v -> {
            OriGramSystemIconInstaller.refreshUpdateStatus(this, currentAccount, true);
            refresh.run();
        });
        install.setOnClickListener(v -> {
            sheet.dismiss();
            AndroidUtilities.runOnUIThread(() -> OriGramSystemIconInstaller.openAvailableUpdate(this, currentAccount, origramStatusChanged), 300);
        });
        OriGramSystemIconInstaller.addUpdateListener(refresh);
        if (showDialog(sheet, dialog -> OriGramSystemIconInstaller.removeUpdateListener(refresh)) == null) {
            OriGramSystemIconInstaller.removeUpdateListener(refresh);
            return;
        }
        refresh.run();
        OriGramSystemIconInstaller.refreshUpdateStatus(this, currentAccount, false);
    }

    private void openMosaicHelp() {
        if (getParentActivity() == null) return;
        BottomSheet.Builder builder = new BottomSheet.Builder(getParentActivity(), false, getResourceProvider());
        builder.setTitle(getString(R.string.SettingsHelp));
        builder.setItems(new CharSequence[] {
            getString(R.string.AskAQuestion), getString(R.string.TelegramFAQ),
            getString(R.string.TelegramFeatures), getString(R.string.PrivacyPolicy)
        }, new int[] { R.drawable.settings_ask, R.drawable.settings_faq,
            R.drawable.settings_features, R.drawable.settings_policy }, (dialog, which) -> {
            switch (which) {
                case 0:
                    showDialog(AlertsCreator.createSupportAlert(this, resourceProvider));
                    break;
                case 1:
                    Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.TelegramFaqUrl));
                    break;
                case 2:
                    if (MessagesController.getInstance(currentAccount).isFrozen()) {
                        AccountFrozenAlert.show(currentAccount);
                    } else {
                        Browser.openUrl(getContext(), LocaleController.getString(R.string.TelegramFeaturesUrl));
                    }
                    break;
                case 3:
                    Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.PrivacyPolicyUrl));
                    break;
            }
        });
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramModalHostRequested(true);
        showDialog(sheet);
    }

    private void updateMosaicProfileBackground() {
        if (topView == null || oriSettingsMosaic == null) return;
        int color1 = getThemedColor(Theme.key_actionBarDefault);
        int color2 = color1;
        int patternColor = PeerColorActivity.adaptProfileEmojiColor(color1);
        int headerButtonColor = getThemedColor(Theme.key_windowBackgroundWhite);
        int headerIconColor = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
        boolean hasPeerColor = false;
        long emojiId = 0;
        // Resolve the same account-scoped user as the native ProfileActivity.
        TLRPC.User user = getMessagesController().getUser(getUserConfig().getClientUserId());
        if (user == null) user = getUserConfig().getCurrentUser();
        boolean dark = getResourceProvider() != null ? getResourceProvider().isDark() : Theme.isCurrentThemeDark();
        if (user != null) {
            MessagesController.PeerColor peerColor = MessagesController.PeerColor.fromCollectible(user.emoji_status);
            if (peerColor == null && getMessagesController().profilePeerColors != null) {
                peerColor = getMessagesController().profilePeerColors.getColor(UserObject.getProfileColorId(user));
            }
            if (peerColor != null) {
                color1 = peerColor.getBgColor1(dark);
                color2 = peerColor.getBgColor2(dark);
                patternColor = peerColor.patternColor != 0 ? peerColor.patternColor : PeerColorActivity.adaptProfileEmojiColor(color1);
                hasPeerColor = true;
                // Keep the native translucent tint: ProfileButtonsGlass
                // composites it with the captured header, not a solid color.
                headerButtonColor = Theme.multAlpha(patternColor, peerColor.patternColor != 0 ? .45f : .15f);
                headerIconColor = 0xFFFFFFFF;
            } else {
                // Match the native profile's uncolored header tint as well.
                float brightness = AndroidUtilities.computePerceivedBrightness(color1);
                int tint = brightness > .8f ? 0xFFFFFFFF : brightness < .2f
                    ? Theme.multAlpha(Theme.adaptHSV(color1, +0.02f, +0.25f), .35f)
                    : Theme.multAlpha(PeerColorActivity.adaptProfileEmojiColor(color1), .15f);
                headerButtonColor = tint;
                headerIconColor = getThemedColor(Theme.key_actionBarDefaultIcon);
            }
            emojiId = user.emoji_status instanceof TLRPC.TL_emojiStatusCollectible
                ? ((TLRPC.TL_emojiStatusCollectible) user.emoji_status).pattern_document_id
                : UserObject.getOnlyProfileEmojiId(user);
        }
        topView.setProfile(true, color1, color2, patternColor, emojiId, headerButtonColor, headerIconColor, hasPeerColor);
        updateMosaicHeaderButtons();
    }

    private final class MosaicProfileHeader extends FrameLayout {
        private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable pattern =
            new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(this, true, dp(20),
                AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW_STATIC);
        private AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable outgoingPattern;
        private final AnimatedFloat patternReady = new AnimatedFloat(listView, 220, CubicBezierInterpolator.DEFAULT);
        private boolean transitionRequested;
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float cachedGradientStart, cachedGradientEnd;
        private int cachedGradientTop, cachedGradientCenter, cachedGradientBase;
        private final android.graphics.RectF avatarRect = new android.graphics.RectF();
        private boolean enabled;
        private int color1, color2, patternColor;
        private int headerButtonColor, headerIconColor;
        private boolean headerHasPeerColor;
        private int[] transitionFrom;
        private float colorProgress = 1f;
        private ValueAnimator colorAnimator;
        private long emojiId;

        MosaicProfileHeader(Context context) {
            super(context);
            setWillNotDraw(false);
            pattern.setCurrentAccount(currentAccount);
            // The pattern is drawn by the recycler, not by this header view.
            pattern.setSecondParent(listView);
            patternReady.force(0f);
        }

        void setProfile(boolean enabled, int color1, int color2, int patternColor, long emojiId,
                        int headerButtonColor, int headerIconColor, boolean hasPeerColor) {
            this.headerHasPeerColor = hasPeerColor;
            this.headerButtonColor = headerButtonColor;
            this.headerIconColor = headerIconColor;
            this.enabled = enabled;
            this.color1 = color1;
            this.color2 = color2;
            this.patternColor = patternColor;
            if (incomingProfileColors != null) {
                transitionFrom = incomingProfileColors;
                incomingProfileColors = null;
                colorProgress = 0f;
                final long outgoingEmojiId = incomingProfileEmojiId;
                incomingProfileEmojiId = 0;
                if (outgoingEmojiId != 0) {
                    outgoingPattern = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(this, true, dp(20),
                        AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW_STATIC);
                    outgoingPattern.setCurrentAccount(incomingProfileEmojiAccount);
                    outgoingPattern.setSecondParent(listView);
                    outgoingPattern.set(outgoingEmojiId, false);
                    outgoingPattern.setColor(transitionFrom[2]);
                    if (isAttachedToWindow()) outgoingPattern.attach();
                }
            }
            final long newEmojiId = enabled && emojiId > 0 ? emojiId : 0;
            if (this.emojiId != newEmojiId) {
                this.emojiId = newEmojiId;
                patternReady.force(0f);
                if (newEmojiId == 0) pattern.set((Drawable) null, false);
                else pattern.set(newEmojiId, false);
            }
            // Each pattern retains the tint of its own account during the crossfade.
            pattern.setColor(patternColor);
            invalidate();
            if (listView != null) listView.invalidate();
            if (contentView != null) contentView.invalidate();
        }

        int[] visibleProfileColors() {
            if (transitionFrom == null || colorProgress >= 1f) return new int[] {color1, color2, patternColor, headerButtonColor, headerIconColor, headerHasPeerColor ? 1 : 0};
            return new int[] {
                OriSettingsMosaic.mix(transitionFrom[0] | 0xFF000000, color1 | 0xFF000000, colorProgress),
                OriSettingsMosaic.mix(transitionFrom[1] | 0xFF000000, color2 | 0xFF000000, colorProgress),
                OriSettingsMosaic.mix(transitionFrom[2], patternColor, colorProgress),
                OriSettingsMosaic.mix(transitionFrom[3], headerButtonColor, colorProgress),
                OriSettingsMosaic.mix(transitionFrom[4], headerIconColor, colorProgress),
                colorProgress < .5f ? transitionFrom[5] : (headerHasPeerColor ? 1 : 0)
            };
        }

        void animateIncomingProfileColors() {
            transitionRequested = true;
            if (transitionFrom == null || colorAnimator != null || !isAttachedToWindow()) return;
            colorAnimator = ValueAnimator.ofFloat(colorProgress, 1f);
            colorAnimator.setDuration(420);
            colorAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
            colorAnimator.addUpdateListener(a -> {
                colorProgress = (float) a.getAnimatedValue();
                updateMosaicHeaderButtons();
                invalidate();
                if (listView != null) listView.invalidate();
                if (contentView != null) contentView.invalidate();
            });
            colorAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    colorAnimator = null;
                    transitionFrom = null;
                    transitionRequested = false;
                    colorProgress = 1f;
                    updateMosaicHeaderButtons();
                    pattern.setColor(patternColor);
                    releaseOutgoingPattern();
                    invalidate();
                    if (listView != null) listView.invalidate();
                }
            });
            colorAnimator.start();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            pattern.attach();
            if (outgoingPattern != null) outgoingPattern.attach();
            if (transitionRequested) postOnAnimation(this::animateIncomingProfileColors);
        }

        private void releaseOutgoingPattern() {
            if (outgoingPattern != null) {
                outgoingPattern.detach();
                outgoingPattern = null;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (colorAnimator != null) colorAnimator.cancel();
            releaseOutgoingPattern();
            transitionFrom = null;
            transitionRequested = false;
            colorProgress = 1f;
            pattern.detach();
            super.onDetachedFromWindow();
        }

        private boolean isPatternReady(AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable drawable) {
            if (!(drawable.getDrawable() instanceof AnimatedEmojiDrawable)) return false;
            org.telegram.messenger.ImageReceiver receiver =
                ((AnimatedEmojiDrawable) drawable.getDrawable()).getImageReceiver();
            return receiver != null && receiver.hasImageLoaded();
        }

        void drawProfileBackground(Canvas canvas, int width, float headerY, float capsuleTop) {
            if (!enabled || width == 0 || getHeight() == 0) return;
            // Recycler attachment can occur after the first reveal callback.
            if (transitionRequested && transitionFrom != null && colorAnimator == null) {
                animateIncomingProfileColors();
            }
            final float start = headerY - mosaicStatusBarInset - dp(12);
            final float end = capsuleTop;
            if (end <= 0 || end <= start) return;
            final boolean dark = getResourceProvider() != null ? getResourceProvider().isDark() : Theme.isCurrentThemeDark();
            final int base = getThemedColor(Theme.key_windowBackgroundGray);
            final int[] visible = visibleProfileColors();
            final int top = OriSettingsMosaic.mix(base, visible[0] | 0xFF000000, dark ? .85f : .55f);
            final int center = OriSettingsMosaic.mix(base, visible[1] | 0xFF000000, dark ? .70f : .46f);
            // Reuse the shader when the visible colors and geometry have not changed.
            if (backgroundPaint.getShader() == null || cachedGradientStart != start || cachedGradientEnd != end
                    || cachedGradientTop != top || cachedGradientCenter != center || cachedGradientBase != base) {
                int[] colors = new int[33];
                float[] positions = new float[33];
                for (int i = 0; i < colors.length; i++) {
                    float t = i / 32f;
                    positions[i] = t;
                    float local = t < .38f ? t / .38f : (t - .38f) / .62f;
                    // Preserve the existing curve until the final quarter, then smoothly
                    // reduce its slope to zero at the exact background color.
                    if (t >= .38f && local > .60f) {
                        float u = (local - .60f) / .40f;
                        local = .60f + .40f * (u + u * u * (1f - u));
                    }
                    float eased = local * local * (3f - 2f * local);
                    float fade = .45f * eased + .55f * local;
                    colors[i] = t < .38f ? OriSettingsMosaic.mix(top, center, eased)
                        : OriSettingsMosaic.mix(center, base, fade);
                }
                colors[colors.length - 1] = base;
                backgroundPaint.setDither(true);
                backgroundPaint.setShader(new LinearGradient(0, start, 0, end, colors, positions, Shader.TileMode.CLAMP));
                cachedGradientStart = start;
                cachedGradientEnd = end;
                cachedGradientTop = top;
                cachedGradientCenter = center;
                cachedGradientBase = base;
            }
            canvas.drawRect(0, Math.max(0, start), width, end, backgroundPaint);
            if ((emojiId != 0 || outgoingPattern != null) && avatarTouchView != null && avatarTouchView.getWidth() > 0) {
                float cx = avatarTouchView.getLeft() + avatarTouchView.getWidth() / 2f;
                float cy = avatarTouchView.getTop() + avatarTouchView.getHeight() / 2f + headerY;
                float half = dp(45);
                avatarRect.set(cx - half, cy - half, cx + half, cy + half);
                canvas.save();
                canvas.clipRect(0, 0, width, Math.max(0, headerY + getHeight()));
                if (outgoingPattern != null && colorProgress < 1f && isPatternReady(outgoingPattern)) {
                    org.telegram.ui.Stars.StarGiftPatterns.drawProfileAnimatedPattern(canvas, outgoingPattern,
                        width, cy * 2f, 1f, avatarRect, .75f * (1f - colorProgress));
                }
                if (emojiId != 0) {
                    // A late document/bitmap must fade in, not pop in after the gradient settles.
                    float alpha = patternReady.set(isPatternReady(pattern)) *
                        (transitionFrom != null ? colorProgress : 1f);
                    if (alpha > 0f) {
                        org.telegram.ui.Stars.StarGiftPatterns.drawProfileAnimatedPattern(canvas, pattern,
                            width, cy * 2f, 1f, avatarRect, .75f * alpha);
                    }
                }
                canvas.restore();
            }
        }
    }

    private int lastNavigationBarColor;

    public void updateColors() {
        titleView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        updateTitleStatus(getUserConfig().getCurrentUser());
        updateTitleRating();
        final int identityText = getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
        for (TextView view : new TextView[] { subtitleView, usernameView }) {
            view.setTextColor(identityText);
            view.setBackground(null);
            view.setPadding(dp(3), 0, dp(3), 0);
        }
        searchItem.updateColor();
        if (otherItem != null) otherItem.updateColor();
        if (oriSettingsMosaic != null) {
            oriSettingsMosaic.updateColors();
            updateMosaicProfileBackground();
        }

        final int navigationBarColor = getThemedColor(Theme.key_windowBackgroundWhite);
        if (navigationBar.getBackground() == null || navigationBarColor != lastNavigationBarColor) {
            lastNavigationBarColor = navigationBarColor;
            navigationBar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { Theme.multAlpha(navigationBarColor, 0.0f), navigationBarColor }));
        }

        listView.invalidate();
    }

    private boolean actionBarVisible;
    private ValueAnimator actionBarVisibleAnimator;
    private float top() {
        if (listView.getChildCount() > 0) {
            final View firstChild = listView.getChildAt(0);
            if (listView.getChildAdapterPosition(firstChild) > 0)
                return 0;
            return Math.max(0, firstChild.getY() + firstChild.getHeight());
        }
        return 0;
    }
    private void updateActionBarVisible() {
        updateActionBarVisible(false, true);
    }
    private void updateActionBarVisible(boolean force, boolean animated) {
        final boolean visible;
        if (searchItem.isSearchFieldVisible2()) {
            visible = true;
        } else if (listView.getChildCount() > 0) {
            final View firstChild = listView.getChildAt(0);
            visible = (
                listView.getChildAdapterPosition(firstChild) > 0 ||
                firstChild.getY() + firstChild.getHeight() < simpleActionBar.getHeight()
            );
        } else {
            visible = false;
        }
        if (actionBarVisible == visible && !force) return;

        actionBarVisible = visible;
        if (actionBarVisibleAnimator != null) {
            actionBarVisibleAnimator.cancel();
            actionBarVisibleAnimator = null;
        }
        if (!animated) {
            setActionBarVisibilityFactor(visible ? 1f : 0f);
        } else {
            actionBarVisibleAnimator = ValueAnimator.ofFloat(simpleActionBar.getTitlesAlpha(), visible ? 1.0f : 0.0f);
            actionBarVisibleAnimator.addUpdateListener(a -> {
                final float t = (float) a.getAnimatedValue();
                setActionBarVisibilityFactor(t);
            });
            actionBarVisibleAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            actionBarVisibleAnimator.setDuration(420);
            actionBarVisibleAnimator.start();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (settingsButtonsGlass != null) {
            simpleActionBar.setMenuGlassStroke(false);
            simpleActionBar.setMenuGlass(settingsButtonsGlass.menuFactory, settingsButtonsGlass.menuSource);
        }
        setInfo(getUserConfig().getCurrentUser());
        getMessagesController().loadFullUser(getUserConfig().getCurrentUser(), classGuid, true);
        if (accountCarousel != null) accountCarousel.refreshAccounts();
        getMessagesController().checkPeerColors(false);
        updateMosaicProfileBackground();
        origramStatusVisible = true;
        updateMosaicDeviceCount();
        refreshMosaicDevices();
        refreshMosaicMusic();
        if (getMessagesController().totalBlockedCount < 0) getMessagesController().getBlockedPeers(true);
        if (oriSettingsMosaic != null) {
            oriSettingsMosaic.refreshStorage(true);
            oriSettingsMosaic.refreshAccountDetails(currentAccount);
            getMediaDataController().checkStickers(MediaDataController.TYPE_IMAGE);
            getMediaDataController().checkStickers(MediaDataController.TYPE_EMOJIPACKS);
            getMediaDataController().loadRecents(MediaDataController.TYPE_IMAGE, true, true, false);
            getMediaDataController().loadPremiumPromo(false);
            oriSettingsMosaic.refreshStars(currentAccount);
            StarsController controller = StarsController.getInstance(currentAccount);
            if (!controller.balanceAvailable()) controller.getBalance(() -> {
                if (oriSettingsMosaic != null) oriSettingsMosaic.refreshStars(currentAccount);
            });
        }
        OriGramSystemIconInstaller.addUpdateListener(origramStatusChanged);
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
        AndroidUtilities.cancelRunOnUIThread(origramStatusPoll);
        AndroidUtilities.runOnUIThread(origramStatusPoll);
        AndroidUtilities.cancelRunOnUIThread(mosaicMetricsPoll);
        AndroidUtilities.runOnUIThread(mosaicMetricsPoll, 30_000L);
    }

    @Override
    public void onPause() {
        dismissTitleStatusPopup();
        stopOrigramStatus();
        super.onPause();
    }

    private int lastMosaicHeaderIconColor;
    private boolean mosaicHeaderIconColorSet;

    private void updateMosaicHeaderButtons() {
        if (topView == null || simpleActionBar == null || otherItem == null) return;
        int[] colors = topView.visibleProfileColors();
        float factor = simpleActionBar.getTitlesAlpha();
        int icon = OriSettingsMosaic.mix(colors[4], getThemedColor(Theme.key_windowBackgroundWhiteBlackText), factor);
        if (settingsButtonsGlass != null) {
            settingsButtonsGlass.setButtonColor(colors[3], colors[5] != 0);
            settingsButtonsGlass.setSimpleProgress(factor);
            if (settingsGlassProgress != factor) {
                settingsGlassProgress = factor;
                simpleActionBar.updateButtonsGlassColors();
            }
        }
        if (!mosaicHeaderIconColorSet || lastMosaicHeaderIconColor != icon) {
            mosaicHeaderIconColorSet = true;
            lastMosaicHeaderIconColor = icon;
            simpleActionBar.setItemsColor(icon, false);
        }
        // The independent left anchor isn't a child of the native menu.
        otherItem.getIconView().setColorFilter(icon, android.graphics.PorterDuff.Mode.SRC_IN);
        otherItem.setBackground(OriSettingsMosaic.flatRipple(0x00000000, (icon & 0x00FFFFFF) | 0x24000000, 23));
    }

    private void setActionBarVisibilityFactor(float factor) {
        simpleActionBar.setTitlesAlpha(factor);
        updateMosaicHeaderButtons();
        if (actionBarFadeView != null) {
            actionBarFadeView.setAlpha(factor);
        }
    }

    /**
     * Moves the avatar after its place in the list and hides it into the camera cutout while the list
     * scrolls it up, as the profile does with its collapsing header.
     */
    private void updateAvatarHide() {
        if (avatarGooey == null || avatarContainer == null) {
            return;
        }
        if (accountCarousel != null && accountCarousel.isCarouselVisible()) {
            avatarHideShown = -1;
            return;
        }
        float y = avatarTouchView.getHeight() / 2f;
        float alpha = 1f;
        View view = avatarTouchView;
        while (view != null && view != fragmentView && view.getParent() instanceof View) {
            y += view.getY();
            alpha *= view.getAlpha();
            view = (View) view.getParent();
        }
        if (view != fragmentView || !avatarTouchView.isAttachedToWindow() || avatarTouchView.getHeight() == 0) {
            if (avatarHideShown != 0) {
                avatarHideShown = 0;
                avatarGooey.setHideProgress(1f);
            }
            return;
        }
        // the center of the avatar: with the list at its top, and in the cutout
        final float shownY = y - getListItemTop(topView) + listView.getPaddingTop();
        final float hiddenY = avatarGooey.getHiddenAvatarCenterY(-dp(16));
        // the avatar goes with the list, it must not run into the name below it
        final float shown = MathUtils.clamp((y - hiddenY) / Math.max(1, shownY - hiddenY), 0f, 1f);
        final float centerY = Math.max(y, hiddenY);
        avatarListY = y;
        avatarShownY = shownY;
        avatarHiddenY = hiddenY;

        final float size = dp(90);
        final float scale = AndroidUtilities.lerp(dp(avatarGooey.getHiddenAvatarSizeDp()), size, shown) / size * avatarTouchView.getScaleX();
        final float translationX = avatarGooey.getWidth() / 2f - size * scale / 2f;
        if (centerY == avatarHideCenterY && scale == avatarHideScale && shown == avatarHideShown && alpha == avatarGooey.getAlpha() && translationX == avatarContainer.getTranslationX()) {
            return; // called on each draw: no invalidation without changes
        }
        avatarHideCenterY = centerY;
        avatarHideScale = scale;
        avatarHideShown = shown;
        avatarGooey.setAlpha(alpha);
        avatarContainer.setScaleX(scale);
        avatarContainer.setScaleY(scale);
        avatarContainer.setTranslationX(translationX);
        avatarContainer.setTranslationY(centerY - size * scale / 2f);
        avatarGooey.setHideProgress(1f - shown);
    }

    private float avatarHideCenterY, avatarHideScale, avatarHideShown = -1;
    /** The center of the avatar in the list, at the top of the list and in the cutout, from the last update. */
    private float avatarListY, avatarShownY, avatarHiddenY;

    /** The list does not stop with the avatar half hidden: it scrolls on to the shown or the hidden avatar. */
    private void snapAvatarHide() {
        if (avatarGooey == null || accountCarousel != null && accountCarousel.isCarouselVisible() || searchItem != null && searchItem.isSearchFieldVisible2() || avatarHideShown <= 0 || avatarHideShown >= 1) {
            return;
        }
        if (avatarHideShown >= 0.5f) {
            listView.smoothScrollBy(0, (int) -(avatarShownY - avatarListY), CubicBezierInterpolator.EASE_OUT_QUINT);
        } else {
            listView.smoothScrollBy(0, (int) Math.ceil(avatarListY - avatarHiddenY), CubicBezierInterpolator.EASE_OUT_QUINT);
        }
    }

    /** Top of the list item holding {@code view}, in the list. */
    private float getListItemTop(View view) {
        float top = 0;
        while (view != null && view != listView && view.getParent() instanceof View) {
            top += view.getY();
            view = (View) view.getParent();
        }
        return top;
    }

    private void updateActionBarFadeHeight(int insetTop) {
        if (actionBarFadeView == null) return;
        int height = insetTop + ActionBar.getCurrentActionBarHeight();
        ViewGroup.LayoutParams params = actionBarFadeView.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            actionBarFadeView.setLayoutParams(params);
        }
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (searchItem.isSearchFieldVisible2()) {
            items.add(UItem.asSpace(ActionBar.getCurrentActionBarHeight()));
            String term = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            if (!term.isEmpty()) {
                addOriSearchItem(items, term, 2813, OriSettingsMosaic.reportsTitle());
                addOriSearchItem(items, term, 2810, ogText("recording"));
                addOriSearchItem(items, term, 26, getString(R.string.AudioRecorderSettings));
                addOriSearchItem(items, term, 24, getString(R.string.RoundVideoSettings));
                addOriSearchItem(items, term, 27, getString(R.string.HeaderSettings));
                addOriSearchItem(items, term, 2811, OriSettingsMosaic.dividerLabels()[0]);
                addOriSearchItem(items, term, 2812, ogText("power_saving"));
            }
            search.fillItems(items);
            return;
        }

        items.add(UItem.asCustomShadow(topView, SETTINGS_PROFILE_HEIGHT));
        oriSettingsMosaic.updateVersionStatus(currentAccount);
        oriSettingsMosaic.refreshAccountDetails(currentAccount);
        oriSettingsMosaic.refreshStars(currentAccount);
        // A wrap-content item lets the five inter-capsule gaps absorb spare
        // viewport height without changing the tap targets inside any capsule.
        items.add(UItem.asCustomShadow(oriSettingsMosaic, LayoutHelper.WRAP_CONTENT));

        final Set<String> suggestions = getMessagesController().pendingSuggestions;
        if (suggestions.contains("PREMIUM_GRACE")) {
            items.add(SuggestionCell.Factory.of(
                getString(R.string.GraceSuggestionTitle),
                getString(R.string.GraceSuggestionMessage),
                null, null,
                getString(R.string.GraceSuggestionButton), v -> {
                    Browser.openUrl(getContext(), getMessagesController().config.premiumManageSubscriptionUrl.get());
                    getMessagesController().removeSuggestion(0, "PREMIUM_GRACE");
                }
            ));
            items.add(UItem.asShadow(null));
        } else if (suggestions.contains("VALIDATE_PHONE_NUMBER") && getUserConfig().getCurrentUser() != null) {
            items.add(SuggestionCell.Factory.of(
                formatString(R.string.CheckPhoneNumber, PhoneFormat.getInstance().format("+" + getUserConfig().getCurrentUser().phone)),
                replaceSingleTag(getString(R.string.CheckPhoneNumberInfo), () -> {
                    Browser.openUrl(getContext(), getString(R.string.CheckPhoneNumberLearnMoreUrl));
                }),
                getString(R.string.CheckPhoneNumberNo), v -> {
                    presentFragment(new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_CHANGE_PHONE_NUMBER));
                },
                replaceUnderstood(getString(R.string.CheckPhoneNumberYes2)), v -> {
                    getMessagesController().removeSuggestion(0, "VALIDATE_PHONE_NUMBER");
                }
            ));
            items.add(UItem.asShadow(null));
        } else if (suggestions.contains("VALIDATE_PASSWORD")) {
            items.add(SuggestionCell.Factory.of(
                getString(R.string.YourPasswordHeader),
                getString(R.string.YourPasswordRemember),
                getString(R.string.YourPasswordRememberNo), v -> {
                    presentFragment(new TwoStepVerificationSetupActivity(TwoStepVerificationSetupActivity.TYPE_VERIFY, null));
                },
                getString(R.string.YourPasswordRememberYes), v -> {
                    getMessagesController().removeSuggestion(0, "VALIDATE_PASSWORD");
                }
            ));
            items.add(UItem.asShadow(null));
        }

        final boolean walletAbove = getConnectionsManager().getCurrentTime() - 1791538462 < 4 * 7 * 24 * 60 * 60;
        if (walletAbove && getMessagesController().config.walletAvailable.get()) {
            final GramWallet wallet = GramWallet.getInstance(currentAccount);
            items.add(SettingCell.Factory.of(25, 0, 0, Theme.isCurrentThemeDark() ? R.drawable.settings_wallet_dark : R.drawable.settings_wallet, TextCell.applyNewSpanTimed(getString(R.string.WalletAttachMoney), 1790679020), null, wallet.getBalance() > 0 ? GramWallet.formatGrams(wallet.getBalance()) : null));
            items.add(UItem.asShadow(null));
        }

        if (!walletAbove && getMessagesController().config.walletAvailable.get()) {
            final GramWallet wallet = GramWallet.getInstance(currentAccount);
            items.add(SettingCell.Factory.of(25, 0, 0, Theme.isCurrentThemeDark() ? R.drawable.settings_wallet_dark : R.drawable.settings_wallet, TextCell.applyNewSpanTimed(getString(R.string.WalletAttachMoney), 1790679020), null, wallet.getBalance() > 0 ? GramWallet.formatGrams(wallet.getBalance()) : null));
            items.add(UItem.asShadow(null));
        }

        final StarsController tonEarnings = StarsController.getTonInstance(currentAccount);
        final TL_stars.StarsAmount tonBalance = tonEarnings.getBalance();
        if (tonEarnings.balanceAvailable() && tonBalance.positive()) {
            items.add(SettingCell.Factory.of(13, 0xFF1BA4ED, 0xFF1488E1, R.drawable.filled_gram_earnings, getString(R.string.GramEarnings), null, StarsIntroActivity.formatStarsAmount(tonBalance, 0.85f, ' ')));
        }

        if (items.get(items.size() - 1).viewType != UniversalAdapter.VIEW_TYPE_SHADOW &&
                items.get(items.size() - 1).viewType != UniversalAdapter.VIEW_TYPE_CUSTOM_SHADOW)
            items.add(UItem.asShadow(null));

        items.add(UItem.asCustomShadow(versionView));
    }

    private void updateSettingsSpacing(int width, int viewport) {
        if (versionView == null || oriSettingsMosaic == null
                || searchItem == null || searchItem.isSearchFieldVisible2()) return;
        if (width <= 0 || viewport <= 0) return;
        // Account-specific suggestions, wallet and earnings are below the
        // mosaic. They must never change the positions of its six capsules.
        // Measure the actual localized footer, including its padding. The
        // list viewport excludes system bars, main tabs and overscan already.
        versionView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int available = viewport - dp(SETTINGS_PROFILE_HEIGHT) - versionView.getMeasuredHeight() - dp(2);
        oriSettingsMosaic.setAvailableHeight(available);
    }

    private void addOriSearchItem(ArrayList<UItem> items, String term, int id, String label) {
        if (label.toLowerCase(Locale.ROOT).contains(term)) {
            items.add(UItem.asButton(id, label));
        }
    }

    private void presentSettingFragment(BaseFragment fragment) {
        if (AndroidUtilities.isTablet() && LaunchActivity.instance != null && LaunchActivity.instance.getRightActionBarLayout() != null) {
            final INavigationLayout layout = LaunchActivity.instance.getRightActionBarLayout();
            if (!layout.getFragmentStack().isEmpty()) {
                for (int a = 0; a < layout.getFragmentStack().size() - 1; a++) {
                    layout.removeFragmentFromStack(layout.getFragmentStack().get(0));
                    a--;
                }
                layout.closeLastFragment(false);
            }
            layout.presentFragment(new INavigationLayout.NavigationParams(fragment).setNoAnimation(true).forceRightLayout());
        } else {
            presentFragment(fragment);
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof TLRPC.TL_attachMenuBot) {
            TLRPC.TL_attachMenuBot attachMenuBot = (TLRPC.TL_attachMenuBot) item.object;
            if (attachMenuBot.inactive || attachMenuBot.side_menu_disclaimer_needed) {
                WebAppDisclaimerAlert.show(getContext(), (allowSendMessage) -> {
                    TLRPC.TL_messages_toggleBotInAttachMenu botRequest = new TLRPC.TL_messages_toggleBotInAttachMenu();
                    botRequest.bot = MessagesController.getInstance(currentAccount).getInputUser(attachMenuBot.bot_id);
                    botRequest.enabled = true;
                    botRequest.write_allowed = true;
                    ConnectionsManager.getInstance(currentAccount).sendRequest(botRequest, (response2, error2) -> AndroidUtilities.runOnUIThread(() -> {
                        attachMenuBot.inactive = attachMenuBot.side_menu_disclaimer_needed = false;
                        LaunchActivity.showAttachMenuBot(LaunchActivity.instance, currentAccount, attachMenuBot, null, true);
                        MediaDataController.getInstance(currentAccount).updateAttachMenuBotsInCache();
                    }), ConnectionsManager.RequestFlagInvokeAfter | ConnectionsManager.RequestFlagFailOnServerErrors);
                }, null, null);
            } else {
                LaunchActivity.showAttachMenuBot(LaunchActivity.instance, currentAccount, attachMenuBot, null, true);
            }
            return;
        }
        if (item.instanceOf(AccountCell.Factory.class)) {
            final int account = item.intValue;
            if (LaunchActivity.instance != null) {
                LaunchActivity.instance.switchToAccount(account, true);
            }
            return;
        } else if (item.instanceOf(SettingsSearchCell.Factory.class)) {
            if (item.object instanceof ProfileActivity.SearchAdapter.SearchResult) {
                final ProfileActivity.SearchAdapter.SearchResult r = (ProfileActivity.SearchAdapter.SearchResult) item.object;
                r.open(getParentLayout());
            } else if (item.object instanceof MessagesController.FaqSearchResult) {
                final MessagesController.FaqSearchResult r = (MessagesController.FaqSearchResult) item.object;
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.openArticle, search.faqWebPage, r.url);
            }
            if (item.object != null) {
                search.addRecent(item.object);
            }
            return;
        }
        switch (item.id) {
            case 2810:
                openMosaicRecording();
                break;
            case 2811:
                if (oriSettingsMosaic != null) oriSettingsMosaic.showDividerChoices();
                break;
            case 2812:
                presentSettingFragment(new LiteModeSettingsActivity());
                break;
            case 2813:
                if (oriSettingsMosaic != null) {
                    oriSettingsMosaic.showFutureSection(OriSettingsMosaic.reportsTitle(), ogText("coming_soon"));
                }
                break;
            case 2801:
                openOrigramUpdate();
                break;
            case 1:
                presentSettingFragment(new UserInfoActivity());
                break;
            case 2:
                presentSettingFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC));
                break;
            case 3:
                presentSettingFragment(new PrivacySettingsActivity());
                break;
            case 5:
                presentSettingFragment(new NotificationsSettingsActivity());
                break;
            case 6:
                presentSettingFragment(new DataSettingsActivity());
                break;
            case 7:
                presentSettingFragment(new FiltersSetupActivity());
                break;
            case 8:
                presentSettingFragment(new SessionsActivity(0));
                break;
            case 9:
                presentSettingFragment(new LiteModeSettingsActivity());
                break;
            case 10:
                presentSettingFragment(new LanguageSelectActivity());
                break;

            case 11:
                presentSettingFragment(new PremiumPreviewFragment("settings"));
                break;
            case 12:
                presentSettingFragment(new StarsIntroActivity());
                break;
            case 13:
                presentSettingFragment(new TONIntroActivity());
                break;
            case 25:
                presentSettingFragment(new WalletActivity());
                break;
            case 15:
                presentSettingFragment(new PremiumPreviewFragment(PremiumPreviewFragment.FEATURES_BUSINESS, "settings"));
                break;
            case 16:
                GiftRecipientSheet.open(BirthdayController.getInstance(UserConfig.selectedAccount).getState());
                break;

            case 17:
                showDialog(AlertsCreator.createSupportAlert(this, resourceProvider));
                break;
            case 18:
                Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.TelegramFaqUrl));
                break;
            case 19:
                Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.PrivacyPolicyUrl));
                break;

            case 20:
                ProfileActivity.sendLogs(getParentActivity(), false);
                break;
            case 21:
                ProfileActivity.sendLogs(getParentActivity(), true);
                break;
            case 22:
                FileLog.cleanupLogs();
                break;
            case 23: {
                if (MessagesController.getInstance(currentAccount).isFrozen()) {
                    AccountFrozenAlert.show(currentAccount);
                } else {
                    Browser.openUrl(getContext(), LocaleController.getString(R.string.TelegramFeaturesUrl));
                }
                break;
            }
            case 24: {
                presentSettingFragment(new OriGramRecordingSettingsActivity().showVideoSettings());
                break;
            }
            case 26: {
                openMosaicRecording();
                break;
            }
            case 27: {
                presentSettingFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC).showHeaderSettings());
                break;
            }
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof TLRPC.TL_attachMenuBot) {
            TLRPC.TL_attachMenuBot attachMenuBot = (TLRPC.TL_attachMenuBot) item.object;
            BotWebViewSheet.deleteBot(currentAccount, attachMenuBot.bot_id, () -> listView.adapter.update(true));
            return true;
        }

        if (item.instanceOf(SettingsSearchCell.Factory.class)) {
            String link = null;
            if (item.object instanceof ProfileActivity.SearchAdapter.SearchResult) {
                final ProfileActivity.SearchAdapter.SearchResult r = (ProfileActivity.SearchAdapter.SearchResult) item.object;
                link = r.link;
            } else if (item.object instanceof MessagesController.FaqSearchResult) {
                final MessagesController.FaqSearchResult r = (MessagesController.FaqSearchResult) item.object;
                link = r.url;
            }
            if (!TextUtils.isEmpty(link)) {
                final String finalLink = link;
                ItemOptions.makeOptions(this, view)
                    .add(R.drawable.msg_link2, getString(R.string.CopyLink), () -> {
                        AndroidUtilities.addToClipboard(finalLink);
                        BulletinFactory.of(this).createCopyLinkBulletin().show();
                    })
                    .setScrimViewBackground(listView.getClipBackground(view))
                    .show();
                return true;
            }
        }
        return false;
    }

    public String getVersionName() {
        try {
            PackageInfo pInfo = ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(ApplicationLoader.applicationContext.getPackageName(), 0);
            int code = pInfo.versionCode / 10;
            String abi = "";
            switch (pInfo.versionCode % 10) {
                case 1:
                case 2:
                    abi = "store bundled " + Build.CPU_ABI + " " + Build.CPU_ABI2;
                    break;
                default:
                case 9:
                    if (ApplicationLoader.isStandaloneBuild()) {
                        abi = "direct " + Build.CPU_ABI + " " + Build.CPU_ABI2;
                    } else {
                        abi = "universal " + Build.CPU_ABI + " " + Build.CPU_ABI2;
                    }
                    break;
            }
            return "OriGram v" + BuildVars.ORIGRAM_VERSION + "\n" + formatString(R.string.TelegramVersion, String.format(Locale.US, "v%s (%d)\n%s", pInfo.versionName, code, abi));
        } catch (Exception e) {
            FileLog.e(e);
        }
        return null;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }
    @Override
    public boolean drawEdgeNavigationBar() {
        return false;
    }

    private int navigationBarHeight;
    private int additionNavigationBarHeight;

    @NonNull
    private WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
        final Insets systemInsets = AndroidUtilities.getDefaultWindowInsets(insets, false);
        navigationBarHeight = systemInsets.bottom;
        mosaicStatusBarInset = systemInsets.top;
        updateActionBarFadeHeight(systemInsets.top);
        BaseFragmentSimpleGlass.setListViewParams(listView, systemInsets.top, systemInsets.bottom, dp(12), additionNavigationBarHeight);
        return WindowInsetsCompat.CONSUMED;
    }

    // Settings mosaic: categories migrate here as their destinations become available.
    private static final class OriSettingsMosaic extends LinearLayout {
        // Capsule heights stay fixed; only the inter-capsule gaps adapt.
        private static final int FREE_FEATURES_HEIGHT = 44;
        private static final int PREMIUM_HEIGHT = 108;
        private static final int PERSONALIZATION_HEIGHT = 108;
        private static final int SHORTCUT_HEIGHT = 48;
        private static final int SIDE_WIDTH = 64;
        private static final int GLYPH_SIZE = 24;
        // Keep persisted wide = 2; migrate the former short option to wide.
        private static final int DIVIDER_NONE = 0, DIVIDER_WIDE = 2;
        private static final int GAP = 6;
        private final Theme.ResourcesProvider resourcesProvider;
        private final ArrayList<Tile> tiles = new ArrayList<>();
        private final ArrayList<TextView> headings = new ArrayList<>();
        private final ArrayList<LinearLayout> sections = new ArrayList<>();
        private LinearLayout currentSection;
        private final ArrayList<CornerButton> cornerButtons = new ArrayList<>();
        private final ArrayList<CapsuleDivider> dividers = new ArrayList<>();
        private final ArrayList<FrameLayout> snowCapsules = new ArrayList<>();
        private final android.graphics.Rect snowBounds = new android.graphics.Rect();
        private CornerButton deviceButton, blockedButton, foldersButton, starsButton, languageButton, musicButton, batteryButton, autoUpdateButton;
        private CornerButton notificationsButton, stickersButton, emojiButton, gifButton;
        private TextView premiumInfo, freeFeaturesButton;
        private int batteryPercent = -1;
        private boolean batteryReceiverRegistered;
        private final android.content.BroadcastReceiver batteryReceiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context context, android.content.Intent intent) {
                readBattery(intent);
            }
        };
        private final Runnable openDevices;
        private TextView storageInfo;
        private StorageMeter storageMeter;
        private long storageFree, storageTotal;
        // Device-wide package statistics are shared across account switches.
        // All cache fields below are accessed on the UI thread.
        private static long appStorageBytes = -1;
        private static long appStorageLastQuery = -1;
        private static boolean appStorageQueryRunning;
        private static boolean appStorageRefreshPending;
        private static final ArrayList<java.lang.ref.WeakReference<OriSettingsMosaic>> appStorageListeners = new ArrayList<>();
        private TextView versionStatus;
        private TextView updateBadge;
        private static final String DIVIDER_MODE = "settings_divider_mode";
        private static final String APPEARANCE_PREFS = "origram_settings_appearance";
        private int dividerMode;

        OriSettingsMosaic(Context context, Theme.ResourcesProvider resourcesProvider, Runnable openLanguage,
                          Runnable openData, Runnable openNotifications, Runnable openFolders,
                          Runnable openPremium, Runnable openBusiness, Runnable openStars, Runnable openDevices,
                          Runnable openPrivacy, Runnable openPerformance, Runnable openUpdate, Runnable openAutoUpdate, Runnable openHelp,
                          Runnable openInterface, Runnable openMusic, Runnable openLogic, Runnable openUtilities, Runnable openFun, Runnable openBlocked,
                          Runnable openEmoji, Runnable openStickers) {
            super(context);
            this.resourcesProvider = resourcesProvider;
            this.openDevices = openDevices;
            dividerMode = context.getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
                    .getInt(DIVIDER_MODE, DIVIDER_WIDE);
            if (dividerMode != DIVIDER_NONE) dividerMode = DIVIDER_WIDE;
            setOrientation(VERTICAL);
            // The mosaic uses physical screen positions independently of language.
            // Text retains its normal bidirectional rendering.
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setWillNotDraw(false);
            setPadding(dp(12), dp(10), dp(12), dp(6));

            // A single visual level: the capsule is the main action and the
            // gradients mark secondary actions without separate circular backgrounds.
            currentSection = this;
            Tile appearance = tile(personalizationTitle(), 19, 0xFF9B78D0, false);
            appearance.setOnClickListener(v -> openInterface.run());
            CornerButton sounds = cornerButton(2, 0xFFC47992, ogText("sounds"), true, false,
                () -> showFutureSection(ogText("sounds"), ogText("sounds_description")));
            sounds.setValue("0");
            foldersButton = cornerButton(16, 0xFF85A9D0, getString(R.string.Filters), true, false, openFolders);
            musicButton = cornerButton(22, 0xFFC47992, ogText("playlist"), true, false, openMusic);
            CornerButton albums = cornerButton(24, 0xFF5C9CD1, ogText("albums"), true, false,
                () -> android.widget.Toast.makeText(context, ogText("coming_soon"), android.widget.Toast.LENGTH_SHORT).show());
            albums.setValue("0");
            emojiButton = cornerButton(29, 0xFFE0B66A, getString(R.string.Emoji), true, false, openEmoji);
            stickersButton = cornerButton(30, 0xFFB098E0, getString(R.string.StickersName), true, false, openStickers);
            gifButton = cornerButton(31, 0xFF5C9CD1, "GIF", true, false,
                () -> showFutureSection("GIF", ogText("coming_soon")));
            FrameLayout appearanceGroup = withBottomActions(appearance, sounds, albums, gifButton, musicButton, foldersButton);
            int upperHeight = PERSONALIZATION_HEIGHT - SHORTCUT_HEIGHT - 5;
            appearanceGroup.addView(emojiButton, LayoutHelper.createFrame(SIDE_WIDTH, upperHeight, Gravity.TOP | Gravity.LEFT, 0, 0, 0, 0));
            appearanceGroup.addView(stickersButton, LayoutHelper.createFrame(SIDE_WIDTH, upperHeight, Gravity.TOP | Gravity.RIGHT, 0, 0, 0, 0));
            addDivider(appearanceGroup, true, LayoutHelper.createFrame(1, upperHeight, Gravity.TOP | Gravity.LEFT, SIDE_WIDTH, 0, 0, 0));
            addDivider(appearanceGroup, true, LayoutHelper.createFrame(1, upperHeight, Gravity.TOP | Gravity.RIGHT, 0, 0, SIDE_WIDTH, 0));
            addWeighted(row(PERSONALIZATION_HEIGHT), appearanceGroup, 1f, false);

            Tile logicTile = tile(ogText("behavior"), 5, 0xFFB2A35D, false);
            logicTile.setOnClickListener(v -> openLogic.run());
            CornerButton fun = cornerButton(21, 0xFFD6B66C, ogText("fun"), false, true,
                openFun);
            CornerButton tools = cornerButton(6, 0xFF88A6BA, utilitiesTitle(), false, true,
                openUtilities);
            addWeighted(row(54), withSides(logicTile, fun, tools, false), 1f, false);

            Tile dataTile = tile(systemTitle(), 9, 0xFF8599CB, false);
            dataTile.setOnClickListener(v -> openData.run());
            notificationsButton = cornerButton(10, 0xFFC47992, ogText("alerts"), true, false, openNotifications);
            batteryButton = cornerButton(23, 0xFF4CA9A3, ogText("power_saving"), true, false, openPerformance);
            languageButton = cornerButton(11, 0xFF70AE94, getString(R.string.Language), true, false, openLanguage);
            CornerButton reports = cornerButton(28, 0xFF8599CB, reportsTitle(), false, true,
                () -> showFutureSection(reportsTitle(), ogText("coming_soon")));
            addWeighted(row(114), withBottomActions(dataTile, languageButton, reports, notificationsButton, batteryButton), 1f, false);

            Tile securityTile = tile(ogText("security"), 4, 0xFF62A583, false);
            securityTile.setOnClickListener(v -> openPrivacy.run());
            blockedButton = cornerButton(27, 0xFFB098E0, getString(R.string.BlockedUsers), true, false, openBlocked);
            deviceButton = cornerButton(8, 0xFF62A583, getString(R.string.Devices), true, false, openDevices);
            addWeighted(row(54), withSides(securityTile, blockedButton, deviceButton, false), 1f, false);

            Tile premiumTile = tile("Premium", 14, 0xFFB098E0, false);
            premiumTile.setOnClickListener(v -> openPremium.run());
            CornerButton business = cornerButton(17, 0xFF85A9D0, ogText("business"), false, true, openBusiness);
            starsButton = cornerButton(18, 0xFFE0B66A, getString(R.string.BotBalanceStars), true, false, openStars);
            FrameLayout premiumGroup = withSides(premiumTile, business, starsButton, true);
            freeFeaturesButton = new TextView(context);
            freeFeaturesButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            freeFeaturesButton.setIncludeFontPadding(false);
            freeFeaturesButton.setMaxLines(2);
            freeFeaturesButton.setPadding(dp(8), 0, dp(8), 0);
            if (Build.VERSION.SDK_INT >= 26) freeFeaturesButton.setAutoSizeTextTypeUniformWithConfiguration(10, 13, 1, TypedValue.COMPLEX_UNIT_SP);
            freeFeaturesButton.setGravity(Gravity.CENTER);
            freeFeaturesButton.setTypeface(AndroidUtilities.bold());
            freeFeaturesButton.setText(ogText("free_features"));
            freeFeaturesButton.setClickable(true);
            freeFeaturesButton.setFocusable(true);
            freeFeaturesButton.setOnClickListener(v -> showFutureSection(ogText("free_features"), ogText("features_description")));
            // Keep the upper area and divider at their original positions.
            // Expand the lower action downward by extending the entire capsule.
            premiumGroup.addView(freeFeaturesButton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, FREE_FEATURES_HEIGHT, Gravity.BOTTOM));
            addDivider(premiumGroup, false, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 1,
                Gravity.BOTTOM, 0, 0, 0, FREE_FEATURES_HEIGHT));
            addWeighted(row(PREMIUM_HEIGHT), premiumGroup, 1f, false);

            Tile origramTile = tile("OriGram", 13, 0xFF659FCB, false);
            origramTile.setOnClickListener(v -> openUpdate.run());
            autoUpdateButton = cornerButton(25, 0xFF659FCB, ogText("auto_update_title"), true, false, openAutoUpdate);
            CornerButton help = cornerButton(15, 0xFF8DA8BA, getString(R.string.SettingsHelp), false, true, openHelp);
            updateAutoUpdateButton();
            addWeighted(row(64), withSides(origramTile, help, autoUpdateButton, false), 1f, false);
            refreshStorage();
            updateColors();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (!batteryReceiverRegistered) {
                android.content.IntentFilter filter = new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED);
                android.content.Intent sticky;
                if (Build.VERSION.SDK_INT >= 33) {
                    sticky = getContext().registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    sticky = getContext().registerReceiver(batteryReceiver, filter);
                }
                batteryReceiverRegistered = true;
                readBattery(sticky);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (batteryReceiverRegistered) {
                getContext().unregisterReceiver(batteryReceiver);
                batteryReceiverRegistered = false;
            }
            super.onDetachedFromWindow();
        }

        private void readBattery(android.content.Intent intent) {
            if (intent == null) return;
            int level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
            batteryPercent = level < 0 || scale <= 0 ? -1 : Math.max(0, Math.min(100, Math.round(level * 100f / scale)));
            updateBatteryButton();
        }

        static String[] dividerLabels() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return new String[] {"Разделители", "Без разделителей", "Короткие", "Широкие"};
                case "uk": return new String[] {"Роздільники", "Без роздільників", "Короткі", "Широкі"};
                case "be": return new String[] {"Падзельнікі", "Без падзельнікаў", "Кароткія", "Шырокія"};
                case "de": return new String[] {"Trennlinien", "Keine", "Kurz", "Breit"};
                case "fr": return new String[] {"Séparateurs", "Sans séparateurs", "Courts", "Larges"};
                case "es": return new String[] {"Separadores", "Sin separadores", "Cortos", "Anchos"};
                case "it": return new String[] {"Separatori", "Nessuno", "Corti", "Larghi"};
                case "pt": return new String[] {"Separadores", "Sem separadores", "Curtos", "Largos"};
                case "nl": return new String[] {"Scheidingslijnen", "Geen", "Kort", "Breed"};
                case "ar": return new String[] {"الفواصل", "بدون فواصل", "قصيرة", "عريضة"};
                case "fa": return new String[] {"جداکننده‌ها", "بدون جداکننده", "کوتاه", "بلند"};
                case "he": return new String[] {"מפרידים", "ללא מפרידים", "קצרים", "רחבים"};
                case "tr": return new String[] {"Ayırıcılar", "Yok", "Kısa", "Geniş"};
                case "ja": return new String[] {"区切り線", "なし", "短い", "長い"};
                case "ko": return new String[] {"구분선", "없음", "짧게", "길게"};
                case "zh": return new String[] {"分隔线", "无", "短", "长"};
                case "zh_tw": return new String[] {"分隔線", "無", "短", "長"};
                case "pl": return new String[] {"Separatory", "Brak", "Krótkie", "Szerokie"};
                case "id": return new String[] {"Pemisah", "Tanpa pemisah", "Pendek", "Lebar"};
                case "ms": return new String[] {"Pemisah", "Tiada", "Pendek", "Lebar"};
                case "vi": return new String[] {"Đường phân cách", "Không", "Ngắn", "Dài"};
                case "fi": return new String[] {"Erotinviivat", "Ei viivoja", "Lyhyet", "Leveät"};
                case "sv": return new String[] {"Avdelare", "Inga", "Korta", "Breda"};
                case "nb": return new String[] {"Skillelinjer", "Ingen", "Korte", "Brede"};
                case "cs": return new String[] {"Oddělovače", "Bez oddělovačů", "Krátké", "Široké"};
                case "sk": return new String[] {"Oddeľovače", "Bez oddeľovačov", "Krátke", "Široké"};
                case "ro": return new String[] {"Separatoare", "Fără", "Scurte", "Largi"};
                case "uz": return new String[] {"Ajratgichlar", "Ajratgichsiz", "Qisqa", "Keng"};
                case "kk": return new String[] {"Бөлгіштер", "Бөлгішсіз", "Қысқа", "Кең"};
                case "ca": return new String[] {"Separadors", "Sense separadors", "Curts", "Amples"};
                case "hr": return new String[] {"Razdjelnici", "Bez razdjelnika", "Kratki", "Široki"};
                case "sr": return new String[] {"Разделници", "Без разделника", "Кратки", "Широки"};
                case "fil": return new String[] {"Mga separator", "Wala", "Maikli", "Malapad"};
                case "hu": return new String[] {"Elválasztók", "Nincsenek", "Rövid", "Széles"};
                case "ga": return new String[] {"Deighilteoirí", "Gan deighilteoirí", "Gearr", "Leathan"};
                case "ta": return new String[] {"பிரிப்பான்கள்", "இல்லை", "குறுகிய", "அகலமான"};
                default: return new String[] {"Dividers", "No dividers", "Short", "Wide"};
            }
        }

        void showDividerChoices() {
            String[] labels = dividerLabels();
            CharSequence[] choices = {labels[1], labels[3]};
            int selected = dividerMode == DIVIDER_NONE ? 0 : 1;
            choices[selected] = "✓  " + choices[selected];
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext(), resourcesProvider);
            builder.setTitle(labels[0]);
            builder.setItems(choices, (dialog, index) -> {
                dividerMode = index == 0 ? DIVIDER_NONE : DIVIDER_WIDE;
                getContext().getSharedPreferences(APPEARANCE_PREFS, Context.MODE_PRIVATE)
                    .edit().putInt(DIVIDER_MODE, dividerMode).apply();
                for (CapsuleDivider divider : dividers) divider.invalidate();
            });
            builder.show();
        }

        private void updateBatteryButton() {
            if (batteryButton == null) return;
            batteryButton.setValue(batteryPercent < 0 ? "" : batteryPercent + "%");
            batteryButton.icon.setBatteryLevel(batteryPercent);
        }

        // The enclosing RecyclerView may press its custom row. Do not propagate
        // that state to unrelated tiles or shortcuts.
        @Override
        protected void dispatchSetPressed(boolean pressed) {
        }

        private void showFutureSection(String title, String message) {
            new org.telegram.ui.ActionBar.AlertDialog.Builder(getContext(), resourcesProvider)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                .show();
        }

        private void heading(String title) {
            currentSection = new LinearLayout(getContext());
            currentSection.setOrientation(VERTICAL);
            LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (!sections.isEmpty()) sectionParams.topMargin = dp(6);
            addView(currentSection, sectionParams);
            sections.add(currentSection);
            TextView heading = new TextView(getContext());
            heading.setText(title);
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            heading.setTypeface(AndroidUtilities.bold());
            heading.setSingleLine(true);
            heading.setEllipsize(TextUtils.TruncateAt.END);
            heading.setIncludeFontPadding(false);
            heading.setGravity(Gravity.CENTER);
            heading.setPadding(dp(12), 0, dp(12), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                heading.setAccessibilityHeading(true);
                heading.setAutoSizeTextTypeUniformWithConfiguration(10, 13, 1, TypedValue.COMPLEX_UNIT_SP);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(22));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            currentSection.addView(heading, lp);
            headings.add(heading);
        }

        void setAvailableHeight(int available) {
            int count = getChildCount();
            if (count < 2) return;
            int fixed = getPaddingTop() + getPaddingBottom();
            for (int i = 0; i < count; i++) {
                fixed += getChildAt(i).getLayoutParams().height;
            }
            int gaps = count - 1;
            // Keep the compact minimum on small displays, and avoid enormous
            // empty gaps on tablets. Divide remaining pixels evenly.
            int space = Math.max(dp(GAP) * gaps,
                Math.min(dp(24) * gaps, available - fixed));
            for (int i = 1; i < count; i++) {
                View child = getChildAt(i);
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                int margin = space / gaps + (i <= space % gaps ? 1 : 0);
                if (lp.topMargin != margin) {
                    lp.topMargin = margin;
                    child.setLayoutParams(lp);
                }
            }
        }

        private LinearLayout row(int height) {
            LinearLayout row = new LinearLayout(getContext());
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setOrientation(HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(height));
            if (currentSection.getChildCount() > 0) {
                lp.topMargin = currentSection.getChildAt(currentSection.getChildCount() - 1) instanceof TextView ? dp(2) : dp(GAP);
            }
            currentSection.addView(row, lp);
            return row;
        }

        private LinearLayout column() {
            LinearLayout column = new LinearLayout(getContext());
            column.setOrientation(VERTICAL);
            return column;
        }

        private void addWeighted(LinearLayout row, View view, float weight, boolean gapAfter) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, weight);
            if (gapAfter) lp.rightMargin = dp(GAP);
            row.addView(view, lp);
        }

        private void addStacked(LinearLayout column, View view, int height, boolean gapAfter) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(height));
            if (gapAfter) lp.bottomMargin = dp(GAP);
            column.addView(view, lp);
        }

        private Tile tile(String title, int type, int hue, boolean compact) {
            Tile tile = new Tile(getContext(), title, type, hue, compact);
            tiles.add(tile);
            return tile;
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            // The rounded capsule clips its own contents. Paint its snow from
            // the enclosing mosaic so the upper half can extend into the gap.
            org.telegram.ui.Components.OriGramSnowEngine.watch(this);
            for (int i = 0; i < snowCapsules.size(); i++) {
                final FrameLayout group = snowCapsules.get(i);
                if (!group.isShown() || group.getWidth() <= 0 || group.getHeight() <= 0) continue;
                org.telegram.ui.Components.OriGramSnowEngine.registerFallOccluder(group, group,
                        0, 0, group.getWidth(), group.getHeight(), dp(19), dp(19), null);
                if (!org.telegram.ui.Components.OriGramSnowEngine.capsEnabled()
                        && !org.telegram.ui.Components.OriGramSnowEngine.garlandCapsulesEnabled()
                        && !org.telegram.ui.Components.OriGramSnowEngine.pineCapsulesEnabled()) continue;
                snowBounds.set(0, 0, group.getWidth(), group.getHeight());
                offsetDescendantRectToMyCoords(group, snowBounds);
                final int snowSave = canvas.save();
                canvas.translate(snowBounds.left, snowBounds.top);
                if (org.telegram.ui.Components.OriGramSnowEngine.decorationsBelowSnow())
                    org.telegram.ui.Components.OriGramSnowEngine.drawCapsuleDecor(canvas, this,
                            0, 0, group.getWidth(), group.getHeight(), dp(19), group.getAlpha(), false, null, null, false);
                org.telegram.ui.Components.OriGramSnowEngine.drawSurfaceCap(canvas, group, this,
                        0, 0, group.getWidth(), group.getHeight(), dp(19), group.getAlpha());
                if (!org.telegram.ui.Components.OriGramSnowEngine.decorationsBelowSnow())
                    org.telegram.ui.Components.OriGramSnowEngine.drawCapsuleDecor(canvas, this,
                            0, 0, group.getWidth(), group.getHeight(), dp(19), group.getAlpha(), false, null, null, false);
                canvas.restoreToCount(snowSave);
            }
        }

        private FrameLayout actionGroup(Tile main) {
            FrameLayout group = new FrameLayout(getContext());
            snowCapsules.add(group);
            group.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(19));
                }
            });
            group.setClipToOutline(true);
            // The common capsule owns the surface, not the main clickable tile.
            // Each action receives only its own portion of the capsule.
            return group;
        }

        private FrameLayout withBottomActions(Tile main, CornerButton... buttons) {
            FrameLayout group = actionGroup(main);
            int side = main.type == 19 ? SIDE_WIDTH : 0;
            group.addView(main, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT,
                Gravity.TOP, side, 0, side, SHORTCUT_HEIGHT + (main.type == 9 ? 0 : 5)));
            LinearLayout strip = new LinearLayout(getContext());
            strip.setOrientation(HORIZONTAL);
            strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (CornerButton button : buttons) {
                strip.addView(button, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
            }
            group.addView(strip, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, SHORTCUT_HEIGHT, Gravity.BOTTOM));
            // The storage meter already separates the two regions in System.
            if (main.type != 9) addDivider(group, false,
                LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 1, Gravity.BOTTOM, 0, 0, 0, SHORTCUT_HEIGHT + 5));
            return group;
        }

        private FrameLayout withSides(Tile main, CornerButton start, CornerButton end, boolean top) {
            FrameLayout group = actionGroup(main);
            group.addView(main, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT,
                Gravity.TOP, SIDE_WIDTH, 0, SIDE_WIDTH, top ? FREE_FEATURES_HEIGHT : 0));
            int height = top ? 58 : LayoutHelper.MATCH_PARENT;
            int vertical = top ? Gravity.TOP : Gravity.CENTER_VERTICAL;
            group.addView(start, LayoutHelper.createFrame(SIDE_WIDTH, height, Gravity.LEFT | vertical, 0, 0, 0, 0));
            group.addView(end, LayoutHelper.createFrame(SIDE_WIDTH, height, Gravity.RIGHT | vertical, 0, 0, 0, 0));
            addDivider(group, true, LayoutHelper.createFrame(1, height, Gravity.LEFT | vertical, SIDE_WIDTH, 0, 0, 0));
            addDivider(group, true, LayoutHelper.createFrame(1, height, Gravity.RIGHT | vertical, 0, 0, SIDE_WIDTH, 0));
            return group;
        }

        private void addDivider(FrameLayout group, boolean vertical, FrameLayout.LayoutParams params) {
            CapsuleDivider divider = new CapsuleDivider(getContext(), vertical);
            dividers.add(divider);
            group.addView(divider, params);
        }

        private final class CapsuleDivider extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final boolean vertical;
            CapsuleDivider(Context context, boolean vertical) {
                super(context);
                this.vertical = vertical;
                setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                setClickable(false);
                setFocusable(false);
            }
            void setColor(int color) {
                paint.setColor(color);
                invalidate();
            }
            @Override protected void onDraw(Canvas canvas) {
                if (dividerMode == DIVIDER_NONE) return;
                float length = vertical ? getHeight() : getWidth();
                float inset = Math.min(dp(8), length * .20f);
                if (vertical) {
                    canvas.drawRect(0, inset, getWidth(), length - inset, paint);
                } else {
                    canvas.drawRect(inset, 0, length - inset, getHeight(), paint);
                }
            }
        }

        static String reportsTitle() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return "Отчёты";
                case "uk": return "Звіти";
                case "be": return "Справаздачы";
                case "de": return "Berichte";
                case "fr": return "Rapports";
                case "es": case "ca": return "Informes";
                case "it": return "Rapporti";
                case "pt": return "Relatórios";
                case "nl": return "Rapporten";
                case "ar": return "التقارير";
                case "fa": return "گزارش‌ها";
                case "he": return "דוחות";
                case "tr": return "Raporlar";
                case "ja": return "レポート";
                case "ko": return "보고서";
                case "zh": return "报告";
                case "zh_tw": return "報告";
                case "pl": return "Raporty";
                case "id": case "ms": return "Laporan";
                case "vi": return "Báo cáo";
                case "fi": return "Raportit";
                case "sv": case "nb": return "Rapporter";
                case "cs": return "Přehledy";
                case "sk": return "Prehľady";
                case "ro": return "Rapoarte";
                case "uz": return "Hisobotlar";
                case "kk": return "Есептер";
                case "hr": return "Izvješća";
                case "sr": return "Извештаји";
                case "fil": return "Mga ulat";
                case "hu": return "Jelentések";
                case "ga": return "Tuairiscí";
                case "ta": return "அறிக்கைகள்";
                default: return "Reports";
            }
        }

        private static String slogan() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return "Сложи по-своему";
                case "uk": return "Склади по-своєму";
                case "be": return "Складзі па-свойму";
                case "de": return "Falte auf deine Art";
                case "fr": return "Plie à ta façon";
                case "es": return "Pliega a tu manera";
                case "it": return "Piega a modo tuo";
                case "pt": return "Dobra à tua maneira";
                case "nl": return "Vouw op jouw manier";
                case "ar": return "اطوِه على طريقتك";
                case "fa": return "به سبک خودت تا بزن";
                case "he": return "קפל בדרך שלך";
                case "tr": return "Kendi tarzında katla";
                case "ja": return "自分らしく折ろう";
                case "ko": return "나만의 방식으로 접다";
                case "zh": return "折出你的风格";
                case "zh_tw": return "摺出你的風格";
                case "pl": return "Złóż po swojemu";
                case "id": return "Lipat sesukamu";
                case "ms": return "Lipat ikut caramu";
                case "vi": return "Gấp theo cách của bạn";
                case "fi": return "Taita omalla tavallasi";
                case "sv": return "Vik på ditt sätt";
                case "nb": return "Brett på din måte";
                case "cs": return "Slož si to po svém";
                case "sk": return "Zlož si to po svojom";
                case "ro": return "Pliază în felul tău";
                case "uz": return "O‘z uslubingda bukla";
                case "kk": return "Өз қалауыңша бүкте";
                case "ca": return "Plega a la teva manera";
                case "hr": return "Presavij po svome";
                case "sr": return "Савиј по своме";
                case "fil": return "Tiklupin sa sarili mong paraan";
                case "hu": return "Hajtsd a magad módján";
                case "ga": return "Fill ar do bhealach féin";
                case "ta": return "உன் வழியில் மடி";
                default: return "Fold it your way";
            }
        }

        private static String utilitiesTitle() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return "Утилиты";
                case "uk": return "Утиліти";
                case "be": return "Утыліты";
                default: return ogText("tools");
            }
        }

        private static String systemTitle() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return "Система";
                case "uk": return "Система";
                case "be": return "Сістэма";
                case "de": return "System";
                case "fr": return "Système";
                case "es": case "it": case "pt": case "ca": return "Sistema";
                case "nl": return "Systeem";
                case "ar": return "النظام";
                case "fa": return "سیستم";
                case "he": return "מערכת";
                case "tr": return "Sistem";
                case "ja": return "システム";
                case "ko": return "시스템";
                case "zh": return "系统";
                case "zh_tw": return "系統";
                case "pl": return "System";
                case "id": case "ms": return "Sistem";
                case "vi": return "Hệ thống";
                case "fi": return "Järjestelmä";
                case "sv": case "nb": return "System";
                case "cs": case "sk": return "Systém";
                case "ro": return "Sistem";
                case "uz": return "Tizim";
                case "kk": return "Жүйе";
                case "hr": return "Sustav";
                case "fil": return "Sistema";
                case "hu": return "Rendszer";
                case "ga": return "Córas";
                case "sr": return "Систем";
                case "ta": return "அமைப்பு";
                default: return "System";
            }
        }

        static String personalizationTitle() {
            switch (org.telegram.messenger.OriGramSettingsStrings.language()) {
                case "ru": return "Персонализация";
                case "uk": return "Персоналізація";
                case "be": return "Персаналізацыя";
                case "de": return "Personalisierung";
                case "fr": return "Personnalisation";
                case "es": return "Personalización";
                case "it": return "Personalizzazione";
                case "pt": return "Personalização";
                case "nl": return "Personalisatie";
                case "ar": return "التخصيص";
                case "fa": return "شخصی‌سازی";
                case "he": return "התאמה אישית";
                case "tr": return "Kişiselleştirme";
                case "ja": return "カスタマイズ";
                case "ko": return "개인화";
                case "zh": return "个性化";
                case "zh_tw": return "個人化";
                case "pl": return "Personalizacja";
                case "id": return "Personalisasi";
                case "ms": return "Pemperibadian";
                case "vi": return "Cá nhân hóa";
                case "fi": return "Mukauttaminen";
                case "sv": return "Anpassning";
                case "cs": return "Přizpůsobení";
                case "ro": return "Personalizare";
                case "uz": return "Moslashtirish";
                case "kk": return "Даралау";
                case "ca": return "Personalització";
                case "hr": return "Personalizacija";
                case "fil": return "Personalization";
                case "hu": return "Személyre szabás";
                case "ga": return "Pearsanú";
                case "nb": return "Tilpasning";
                case "sr": return "Персонализација";
                case "sk": return "Prispôsobenie";
                case "ta": return "தனிப்பயனாக்கம்";
                case "en": return "Personalization";
                default: return ogText("interface");
            }
        }

        private CornerButton cornerButton(int type, int hue, String title, boolean count, boolean named, Runnable action) {
            CornerButton button = new CornerButton(getContext(), type, hue, title, count, named);
            button.setOnClickListener(v -> action.run());
            cornerButtons.add(button);
            return button;
        }

        private final class CornerButton extends FrameLayout {
            final int hue;
            final String name;
            final Glyph icon;
            final TextView value;
            CornerButton(Context context, int type, int hue, String name, boolean count, boolean named) {
                super(context);
                this.hue = hue;
                this.name = name;
                setClickable(true);
                setFocusable(true);
                setContentDescription(name);
                icon = new Glyph(context, type);
                icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                boolean hasValue = count || named;
                if (hasValue) {
                    addView(icon, LayoutHelper.createFrame(GLYPH_SIZE, GLYPH_SIZE, Gravity.CENTER, 0, 0, 0, 0));
                    icon.setTranslationY(-dp(8));
                } else {
                    addView(icon, LayoutHelper.createFrame(GLYPH_SIZE, GLYPH_SIZE, Gravity.CENTER));
                }
                value = new TextView(context);
                value.setTextSize(TypedValue.COMPLEX_UNIT_SP, named ? 8 : 10);
                value.setTypeface(AndroidUtilities.bold());
                value.setIncludeFontPadding(false);
                value.setGravity(Gravity.CENTER);
                value.setSingleLine(true);
                value.setText(named ? name : "");
                value.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                if (Build.VERSION.SDK_INT >= 26) value.setAutoSizeTextTypeUniformWithConfiguration(7, named ? 9 : 11, 1, TypedValue.COMPLEX_UNIT_SP);
                if (hasValue) {
                    addView(value, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 14, Gravity.CENTER, 3, 0, 3, 0));
                    value.setTranslationY(dp(12));
                }
            }
            void setValue(CharSequence text) {
                setMetricText(value, text);
                setContentDescription(TextUtils.isEmpty(text) ? name : name + ": " + text);
            }
            void updateColors(int fill, int text, boolean dark) {
                setBackground(shortcutRipple(text));
                icon.setColor(text);
                value.setTextColor(mix(text, fill, .30f));
            }
        }

        // Only a neutral press ripple; the normal background is transparent.
        private static Drawable shortcutRipple(int text) {
            return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((text & 0x00FFFFFF) | 0x20000000),
                null, round(0xFFFFFFFF, 14));
        }

        void setMusicCount(int count) {
            if (musicButton != null) musicButton.setValue(count < 0 ? "" : Integer.toString(count));
        }

        void setDeviceCount(int established, int recent) {
            if (deviceButton == null) return;
            String value = established < 0 ? "" : recent > 0
                ? established + "+" + recent : Integer.toString(established);
            deviceButton.setValue(value);
        }

        private TextView[] accountMetricViews() {
            return new TextView[] {
                foldersButton == null ? null : foldersButton.value,
                musicButton == null ? null : musicButton.value,
                emojiButton == null ? null : emojiButton.value,
                stickersButton == null ? null : stickersButton.value,
                gifButton == null ? null : gifButton.value,
                deviceButton == null ? null : deviceButton.value,
                starsButton == null ? null : starsButton.value,
                blockedButton == null ? null : blockedButton.value, notificationsButton == null ? null : notificationsButton.value, premiumInfo, versionStatus
            };
        }

        String[] accountMetrics() {
            TextView[] views = accountMetricViews();
            String[] values = new String[views.length];
            for (int i = 0; i < views.length; i++) {
                if (views[i] != null) values[i] = views[i].getText().toString();
            }
            return values;
        }

        private static void setMetricText(TextView view, CharSequence value) {
            if (TextUtils.equals(view.getText(), value)) return;
            view.animate().cancel();
            view.setText(value);
            if (!TextUtils.isEmpty(value) && view.isAttachedToWindow() && view.isShown()) {
                animateMetric(view);
            } else {
                view.setAlpha(1f);
            }
        }

        private static void animateMetric(TextView view) {
            view.animate().cancel();
            view.setAlpha(.30f);
            view.animate().alpha(1f).setDuration(280).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
        }

        void revealAccountMetrics(String[] old) {
            if (old == null) return;
            TextView[] views = accountMetricViews();
            for (int i = 0; i < views.length && i < old.length; i++) {
                TextView view = views[i];
                if (view == null || TextUtils.isEmpty(view.getText()) || TextUtils.equals(old[i], view.getText())) continue;
                // Show only the new account's value; don't overlay stale account data.
                animateMetric(view);
            }
        }

        void refreshMediaCounts(int account) {
            MediaDataController media = MediaDataController.getInstance(account);
            if (emojiButton != null) emojiButton.setValue(media.areStickersLoaded(MediaDataController.TYPE_EMOJIPACKS)
                ? Integer.toString(media.getStickerSets(MediaDataController.TYPE_EMOJIPACKS).size()) : "");
            if (stickersButton != null) stickersButton.setValue(media.areStickersLoaded(MediaDataController.TYPE_IMAGE)
                ? Integer.toString(media.getStickerSets(MediaDataController.TYPE_IMAGE).size()) : "");
            if (gifButton != null) gifButton.setValue(Integer.toString(media.getRecentGifs().size()));
        }

        void refreshAccountDetails(int account) {
            refreshMediaCounts(account);
            if (blockedButton != null) {
                int count = MessagesController.getInstance(account).totalBlockedCount;
                blockedButton.setValue(count < 0 ? "" : Integer.toString(count));
            }
            if (foldersButton != null) {
                MessagesController controller = MessagesController.getInstance(account);
                int count = 0;
                for (MessagesController.DialogFilter filter : controller.getDialogFilters()) {
                    if (!filter.isDefault()) count++;
                }
                foldersButton.setValue(controller.dialogFiltersLoaded ? Integer.toString(count) : "");
            }
            if (languageButton != null) {
                Locale locale = LocaleController.getInstance().getCurrentLocale();
                languageButton.setValue(locale == null ? "" : locale.getLanguage().toUpperCase(Locale.ROOT));
            }
            if (notificationsButton != null) {
                NotificationsController controller = NotificationsController.getInstance(account);
                ArrayList<String> enabled = new ArrayList<>();
                if (controller.isGlobalNotificationsEnabled(NotificationsController.TYPE_PRIVATE)) enabled.add(getString(R.string.PrivateChats));
                if (controller.isGlobalNotificationsEnabled(NotificationsController.TYPE_GROUP)) enabled.add(getString(R.string.NotificationsGroups));
                if (controller.isGlobalNotificationsEnabled(NotificationsController.TYPE_CHANNEL)) enabled.add(getString(R.string.NotificationsChannels));
                SharedPreferences preferences = MessagesController.getNotificationsSettings(account);
                if (preferences.getBoolean("EnableAllStories", false)) enabled.add(getString(R.string.NotificationsStories));
                if (controller.isGlobalNotificationsEnabled(NotificationsController.TYPE_REACTIONS_MESSAGES)
                    || controller.isGlobalNotificationsEnabled(NotificationsController.TYPE_REACTIONS_STORIES)) enabled.add(getString(R.string.Reactions));
                if (preferences.getBoolean("EnableContactJoined", true)) enabled.add(ogText("new_contacts"));
                notificationsButton.setValue(Integer.toString(enabled.size()));
                notificationsButton.setContentDescription(ogText("alerts") + ": " +
                    (enabled.isEmpty() ? getString(R.string.NotificationDisabled) : TextUtils.join(", ", enabled)));
            }
            refreshPremium(account);
        }

        void refreshPremium(int account) {
            if (premiumInfo != null) {
                TLRPC.TL_help_premiumPromo promo = MediaDataController.getInstance(account).getPremiumPromo();
                boolean active = UserConfig.getInstance(account).isPremium();
                String summary = promo == null ? "" : promo.status_text;
                setMetricText(premiumInfo, active
                    ? org.telegram.messenger.OriGramSettingsStrings.premiumStatus(summary).replace('\n', ' ')
                    : ogText("no_subscription"));
                fitPremiumSummary();
            }
        }

        void updateColors() {
            int surface = Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
            int text = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
            boolean dark = resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
            // RecyclerListView uses windowBackgroundWhite for its native section capsules.
            int capsule = surface;
            setBackground(null);
            setPadding(dp(12), dp(10), dp(12), dp(6));
            for (LinearLayout section : sections) {
                section.setBackground(round(capsule, 24));
                section.setPadding(dp(6), dp(4), dp(6), dp(6));
            }
            int tileColor = mix(capsule, text, .025f);
            int secondary = mix(text, tileColor, .30f);
            for (TextView heading : headings) {
                heading.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText4, resourcesProvider));
                heading.setBackground(null);
                heading.setPadding(dp(12), 0, dp(12), 0);
            }
            for (Tile tile : tiles) tile.updateColors(tileColor, text, dark);
            for (CornerButton button : cornerButtons) button.updateColors(tileColor, text, dark);
            for (CapsuleDivider divider : dividers) divider.setColor(mix(tileColor, text, .10f));
            if (freeFeaturesButton != null) {
                freeFeaturesButton.setBackground(shortcutRipple(text));
                freeFeaturesButton.setTextColor(text);
            }
            updateBatteryButton();
            if (premiumInfo != null) premiumInfo.setTextColor(secondary);
        }

        private void fitPremiumSummary() {
            if (premiumInfo == null || premiumInfo.getWidth() <= 0) return;
            android.text.TextPaint measure = new android.text.TextPaint(premiumInfo.getPaint());
            measure.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 9,
                getResources().getDisplayMetrics()));
            int available = premiumInfo.getWidth() - premiumInfo.getCompoundPaddingLeft() - premiumInfo.getCompoundPaddingRight();
            int lines = measure.measureText(premiumInfo.getText().toString()) <= available ? 1 : 2;
            if (premiumInfo.getMaxLines() != lines) premiumInfo.setMaxLines(lines);
        }

        private void updateAutoUpdateButton() {
            if (autoUpdateButton != null) autoUpdateButton.setValue(ogText(OriGramSystemIconInstaller.isAutoUpdateEnabled() ? "auto_update_on" : "auto_update_off"));
        }

        void updateVersionStatus(int account) {
            updateAutoUpdateButton();
            if (versionStatus == null) return;
            String value = slogan();
            boolean downloading = OriGramSystemIconInstaller.isDownloading(account);
            boolean ready = OriGramSystemIconInstaller.isUpdateReady(account);
            boolean availableUpdate = OriGramSystemIconInstaller.getUpdateState(account) == OriGramSystemIconInstaller.UPDATE_AVAILABLE;
            if (downloading || ready || availableUpdate) {
                String available = OriGramSystemIconInstaller.getDownloadingVersion(account);
                if (TextUtils.isEmpty(available)) available = OriGramSystemIconInstaller.getAvailableVersion(account);
                if (!TextUtils.isEmpty(available)) {
                    value = BuildVars.ORIGRAM_VERSION + " → " + available;
                    if (ready) value += " · " + ogText("ready");
                    else if (downloading) value += " · " + OriGramSystemIconInstaller.getDownloadPercent(account) + "%";
                } else if (ready) {
                    value = ogText("ready");
                } else if (downloading) {
                    value = OriGramSystemIconInstaller.getDownloadPercent(account) + "%";
                } else {
                    value = ogText("update_available");
                }
            }
            if (downloading) {
                // Frequent percentage notifications must not restart the metric fade.
                versionStatus.animate().cancel();
                versionStatus.setAlpha(1f);
                if (!TextUtils.equals(versionStatus.getText(), value)) versionStatus.setText(value);
            } else {
                setMetricText(versionStatus, value);
            }
            if (updateBadge != null) updateBadge.setVisibility(OriGramSystemIconInstaller.hasUnseenUpdate(account) ? View.VISIBLE : View.GONE);
        }

        void refreshStars(int account) {
            if (starsButton == null) return;
            StarsController controller = StarsController.getInstance(account);
            TL_stars.StarsAmount balance = controller.getBalance();
            String value = "";
            if (controller.balanceAvailable() && balance != null) {
                value = java.math.BigDecimal.valueOf(balance.amount)
                    .add(java.math.BigDecimal.valueOf(balance.nanos, 9)).stripTrailingZeros().toPlainString();
            }
            starsButton.setValue(value);
        }

        private String formatStorageSize(long bytes) {
            return org.telegram.messenger.OriGramSettingsStrings.formatFileSize(bytes);
        }

        void refreshStorage() {
            refreshStorage(false);
        }

        void refreshStorage(boolean force) {
            if (storageInfo == null || storageMeter == null) return;
            try {
                android.os.StatFs stat = new android.os.StatFs(getContext().getFilesDir().getAbsolutePath());
                long total = stat.getTotalBytes();
                long free = stat.getAvailableBytes();
                if (total <= 0) throw new IllegalStateException();
                storageMeter.setFraction(Math.max(0f, Math.min(1f, 1f - (float) free / total)));
                storageFree = free;
                storageTotal = total;
                updateStorageSummary();
                storageInfo.setVisibility(View.VISIBLE);
                storageMeter.setVisibility(View.VISIBLE);
                refreshAppStorage(force);
            } catch (Exception e) {
                // Keep the last valid measurement if a refresh temporarily fails.
                if (storageTotal <= 0) {
                    storageInfo.setVisibility(View.INVISIBLE);
                    storageMeter.setVisibility(View.INVISIBLE);
                }
            }
        }

        private void updateStorageSummary() {
            if (storageInfo == null || storageTotal <= 0) return;
            String value = ogText("storage_free", formatStorageSize(storageFree), formatStorageSize(storageTotal));
            if (appStorageBytes >= 0) value += " (OriGram " + formatStorageSize(appStorageBytes) + ")";
            // Storage is a live metric, not an account-switch reveal. Avoid
            // dropping its alpha on periodic background refreshes.
            if (!TextUtils.equals(storageInfo.getText(), value)) {
                storageInfo.setText(value);
            }
        }

        private void refreshAppStorage(boolean force) {
            if (Build.VERSION.SDK_INT < 26) return;
            long now = android.os.SystemClock.elapsedRealtime();
            if (!force && !appStorageQueryRunning && appStorageLastQuery >= 0 && now - appStorageLastQuery < 30_000L) return;
            for (int i = appStorageListeners.size() - 1; i >= 0; i--) {
                OriSettingsMosaic listener = appStorageListeners.get(i).get();
                if (listener == null || listener == this) appStorageListeners.remove(i);
            }
            appStorageListeners.add(new java.lang.ref.WeakReference<>(this));
            if (appStorageQueryRunning) {
                if (force) appStorageRefreshPending = true;
                return;
            }
            appStorageQueryRunning = true;
            appStorageLastQuery = now;
            Context context = getContext().getApplicationContext();
            // The OS knows the installed package's code and data sizes. Query
            // our own package, which does not require usage-access permission.
            // dataBytes already includes cacheBytes, so do not add cache twice.
            org.telegram.messenger.Utilities.cacheClearQueue.postRunnable(() -> {
                long measured = -1;
                try {
                    android.os.storage.StorageManager storage = context.getSystemService(android.os.storage.StorageManager.class);
                    android.app.usage.StorageStatsManager stats = context.getSystemService(android.app.usage.StorageStatsManager.class);
                    if (storage != null && stats != null) {
                        java.util.UUID volume = storage.getUuidForPath(context.getFilesDir());
                        android.app.usage.StorageStats result = stats.queryStatsForPackage(volume,
                            context.getPackageName(), android.os.Process.myUserHandle());
                        measured = result.getAppBytes() + result.getDataBytes();
                    }
                } catch (Exception e) {
                    // Unsupported volumes or unavailable stats: keep the
                    // free-space meter usable without inventing a package size.
                    FileLog.e(e);
                }
                final long bytes = measured;
                AndroidUtilities.runOnUIThread(() -> {
                    appStorageQueryRunning = false;
                    if (bytes >= 0) appStorageBytes = bytes;
                    boolean refreshPending = appStorageRefreshPending;
                    appStorageRefreshPending = false;
                    ArrayList<java.lang.ref.WeakReference<OriSettingsMosaic>> listeners = new ArrayList<>(appStorageListeners);
                    appStorageListeners.clear();
                    for (java.lang.ref.WeakReference<OriSettingsMosaic> reference : listeners) {
                        OriSettingsMosaic listener = reference.get();
                        if (listener != null) {
                            if (refreshPending) {
                                listener.refreshStorage(true);
                                refreshPending = false;
                            } else if (appStorageQueryRunning) {
                                listener.refreshAppStorage(false);
                            } else {
                                listener.updateStorageSummary();
                            }
                        }
                    }
                });
            });
        }

        private static final class StorageMeter extends View {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private float fraction, targetFraction;
            private boolean hasFraction;
            private ValueAnimator fractionAnimator;
            private int track, fill;

            StorageMeter(Context context) {
                super(context);
            }
            void setFraction(float value) {
                if (hasFraction && Float.compare(targetFraction, value) == 0) return;
                if (fractionAnimator != null) {
                    fractionAnimator.cancel();
                    fractionAnimator = null;
                }
                targetFraction = value;
                boolean animate = hasFraction && isAttachedToWindow() && isShown()
                        && getWidth() > 0 && Math.abs(fraction - value) * getWidth() >= 0.5f;
                hasFraction = true;
                if (!animate) {
                    fraction = value;
                    invalidate();
                    return;
                }
                fractionAnimator = ValueAnimator.ofFloat(fraction, value);
                fractionAnimator.setDuration(250);
                fractionAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                fractionAnimator.addUpdateListener(animator -> {
                    fraction = (float) animator.getAnimatedValue();
                    invalidate();
                });
                fractionAnimator.start();
            }

            @Override
            protected void onDetachedFromWindow() {
                if (fractionAnimator != null) {
                    fractionAnimator.cancel();
                    fractionAnimator = null;
                }
                fraction = targetFraction;
                super.onDetachedFromWindow();
            }
            void setColors(int track, int fill) {
                this.track = track;
                this.fill = fill;
                invalidate();
            }
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float r = getHeight() / 2f;
                paint.setColor(track);
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), r, r, paint);
                paint.setColor(fill);
                float w = getWidth() * fraction;
                if (w > 0) {
                    canvas.drawRoundRect(0, 0, w, getHeight(), r, r, paint);
                }
            }
        }

        private static int mix(int a, int b, float t) {
            return androidx.core.graphics.ColorUtils.blendARGB(a, b, t);
        }

        private static GradientDrawable round(int color, int radius) {
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(color);
            shape.setCornerRadius(dp(radius));
            return shape;
        }

        private static Drawable flatRipple(int fill, int ink, int radius) {
            return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ink), round(fill, radius), round(0xFFFFFFFF, radius));
        }

        private TextView metric(Context context, int size) {
            TextView view = new TextView(context);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
            view.setGravity(LayoutHelper.getAbsoluteGravityStart() | Gravity.CENTER_VERTICAL);
            view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
            view.setIncludeFontPadding(false);
            return view;
        }

        private final class Tile extends FrameLayout {
            final int hue, type;
            final TextView label;

            Tile(Context context, String title, int type, int hue, boolean compact) {
                super(context);
                this.hue = hue;
                this.type = type;
                setClickable(true);
                setFocusable(true);
                setContentDescription(title);
                setOnClickListener(v -> android.widget.Toast.makeText(context,
                    ogText("coming_soon"), android.widget.Toast.LENGTH_SHORT).show());
                label = new TextView(context);
                label.setText(title);
                label.setTypeface(AndroidUtilities.bold());
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                label.setMaxLines(2);
                label.setEllipsize(TextUtils.TruncateAt.END);
                label.setIncludeFontPadding(false);
                label.setGravity(Gravity.CENTER);
                label.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
                label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                if (Build.VERSION.SDK_INT >= 26) label.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);
                boolean fullWidth = type == 9 || type == 19;
                boolean upperLabel = fullWidth || type == 13 || type == 14;
                int inset = type == 9 ? 10 : 4;
                int titleHeight = type == 19 ? PERSONALIZATION_HEIGHT - SHORTCUT_HEIGHT - 5 : 32;
                addView(label, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, titleHeight,
                    (upperLabel ? Gravity.TOP : Gravity.CENTER_VERTICAL) | Gravity.CENTER_HORIZONTAL,
                    inset, upperLabel && type != 19 ? 3 : 0, inset, 0));

                if (type == 9) {
                    storageInfo = metric(context, 11);
                    if (Build.VERSION.SDK_INT >= 26) storageInfo.setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, TypedValue.COMPLEX_UNIT_SP);
                    storageInfo.setGravity(Gravity.CENTER);
                    addView(storageInfo, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 17,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL, 10, 32, 10, 0));
                    storageMeter = new StorageMeter(context);
                    addView(storageMeter, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 5,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL, 10, 52, 10, 0));
                } else if (type == 14) {
                    premiumInfo = metric(context, 12);
                    premiumInfo.setSingleLine(false);
                    premiumInfo.setMaxLines(1);
                    premiumInfo.setGravity(Gravity.CENTER);
                    if (Build.VERSION.SDK_INT >= 26) premiumInfo.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, TypedValue.COMPLEX_UNIT_SP);
                    premiumInfo.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, orr, ob) -> {
                        if (rr - l != orr - ol) fitPremiumSummary();
                    });
                    addView(premiumInfo, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 26,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL, inset, 33, inset, 0));
                } else if (type == 13) {
                    versionStatus = metric(context, 12);
                    versionStatus.setGravity(Gravity.CENTER);
                    versionStatus.setText(slogan());
                    if (Build.VERSION.SDK_INT >= 26) versionStatus.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, TypedValue.COMPLEX_UNIT_SP);
                    addView(versionStatus, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 18,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL, inset, 36, inset, 0));
                    updateBadge = metric(context, 10);
                    updateBadge.setText("!");
                    updateBadge.setTypeface(AndroidUtilities.bold());
                    updateBadge.setGravity(Gravity.CENTER);
                    updateBadge.setTextColor(0xFFFFFFFF);
                    updateBadge.setBackground(round(Theme.getColor(Theme.key_telegram_color, resourcesProvider), 10));
                    updateBadge.setVisibility(View.GONE);
                    updateBadge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                    addView(updateBadge, LayoutHelper.createFrame(15, 15, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 0, 0, 0));
                    updateBadge.setTranslationX(dp(46));
                    updateBadge.setTranslationY(dp(7));
                }
            }

            void updateColors(int surface, int text, boolean dark) {
                if (getParent() instanceof FrameLayout) {
                    ((FrameLayout) getParent()).setBackground(round(surface, 19));
                }
                setBackground(shortcutRipple(text));
                label.setTextColor(text);
                if (type == 9 && storageInfo != null) {
                    storageInfo.setTextColor(mix(text, surface, .30f));
                    int meterColor = mix(surface, text, .72f);
                    storageMeter.setColors(mix(surface, text, .14f), meterColor);
                } else if (type == 13 && versionStatus != null) {
                    versionStatus.setTextColor(mix(text, surface, .30f));
                    if (updateBadge != null) {
                        Theme.setDrawableColor(updateBadge.getBackground(), Theme.getColor(Theme.key_telegram_color, resourcesProvider));
                    }
                }
            }
        }

        /*
         * Lucide SVG artwork: https://github.com/lucide-icons/lucide
         * ISC License
         * 
         * Copyright (c) 2026 Lucide Icons and Contributors
         * 
         * Permission to use, copy, modify, and/or distribute this software for any
         * purpose with or without fee is hereby granted, provided that the above
         * copyright notice and this permission notice appear in all copies.
         * 
         * THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
         * WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
         * MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
         * ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
         * WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
         * ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
         * OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
         * 
         * ---
         * 
         * The following Lucide icons are derived from the Feather project:
         * 
         * airplay, alert-circle, alert-octagon, alert-triangle, aperture, arrow-down-circle, arrow-down-left, arrow-down-right, arrow-down, arrow-left-circle, arrow-left, arrow-right-circle, arrow-right, arrow-up-circle, arrow-up-left, arrow-up-right, arrow-up, at-sign, calendar, cast, check, chevron-down, chevron-left, chevron-right, chevron-up, chevrons-down, chevrons-left, chevrons-right, chevrons-up, circle, clipboard, clock, code, columns, command, compass, corner-down-left, corner-down-right, corner-left-down, corner-left-up, corner-right-down, corner-right-up, corner-up-left, corner-up-right, crosshair, database, divide-circle, divide-square, dollar-sign, download, external-link, feather, frown, hash, headphones, help-circle, info, italic, key, layout, life-buoy, link-2, link, loader, lock, log-in, log-out, maximize, meh, minimize, minimize-2, minus-circle, minus-square, minus, monitor, moon, more-horizontal, more-vertical, move, music, navigation-2, navigation, octagon, pause-circle, percent, plus-circle, plus-square, plus, power, radio, rss, search, server, share, shopping-bag, sidebar, smartphone, smile, square, table-2, tablet, target, terminal, trash-2, trash, triangle, tv, type, upload, x-circle, x-octagon, x-square, x, zoom-in, zoom-out
         * 
         * The MIT License (MIT) (for the icons listed above)
         * 
         * Copyright (c) 2013-present Cole Bemis
         * 
         * Permission is hereby granted, free of charge, to any person obtaining a copy
         * of this software and associated documentation files (the "Software"), to deal
         * in the Software without restriction, including without limitation the rights
         * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
         * copies of the Software, and to permit persons to whom the Software is
         * furnished to do so, subject to the following conditions:
         * 
         * The above copyright notice and this permission notice shall be included in all
         * copies or substantial portions of the Software.
         * 
         * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
         * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
         * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
         * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
         * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
         * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
         * SOFTWARE.
         */
        private static final class Glyph extends View {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path outlines = new android.graphics.Path();
            private final android.graphics.Path fills = new android.graphics.Path();
            private Drawable crane;
            private int batteryLevel = -1;

            void setBatteryLevel(int level) {
                batteryLevel = level;
                fills.reset();
                if (batteryLevel > 0) fills.addRoundRect(4.5f, 9.5f, 4.5f + 11f * Math.min(batteryLevel, 100) / 100f, 14.5f, 1f, 1f, android.graphics.Path.Direction.CW);
                invalidate();
            }

            Glyph(Context context, int type) {
                super(context);
                if (type == 13) {
                    crane = context.getDrawable(R.drawable.origram_icon_sky_foreground);
                    return;
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                // Original SVG geometry from Lucide v0.456.0 (24x24, stroke-width 2).
                // https://github.com/lucide-icons/lucide/tree/0.456.0/icons
                switch (type) {
                    case 0: // palette
                        addCircle(13.5f, 6.5f, .5f, true);
                        addCircle(17.5f, 10.5f, .5f, true);
                        addCircle(8.5f, 7.5f, .5f, true);
                        addCircle(6.5f, 12.5f, .5f, true);
                        addPath("M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z");
                        break;
                    case 1: // list
                        addPath("M3 12h.01");
                        addPath("M3 18h.01");
                        addPath("M3 6h.01");
                        addPath("M8 12h13");
                        addPath("M8 18h13");
                        addPath("M8 6h13");
                        break;
                    case 2: // volume-2
                        addPath("M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z");
                        addPath("M16 9a5 5 0 0 1 0 6");
                        addPath("M19.364 18.364a9 9 0 0 0 0-12.728");
                        break;
                    case 3: // images
                        addPath("M18 22H4a2 2 0 0 1-2-2V6");
                        addPath("m22 13-1.296-1.296a2.41 2.41 0 0 0-3.408 0L11 18");
                        addCircle(12f, 8f, 2f, false);
                        addRect(6f, 2f, 22f, 18f, 2f);
                        break;
                    case 4: // shield-check
                        addPath("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z");
                        addPath("m9 12 2 2 4-4");
                        break;
                    case 5: // workflow
                        addRect(3f, 3f, 11f, 11f, 2f);
                        addPath("M7 11v4a2 2 0 0 0 2 2h4");
                        addRect(13f, 13f, 21f, 21f, 2f);
                        break;
                    case 6: // wrench
                        addPath("M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z");
                        break;
                    case 7: // gauge
                        addPath("m12 14 4-4");
                        addPath("M3.34 19a10 10 0 1 1 17.32 0");
                        break;
                    case 8: // monitor-smartphone
                        addPath("M18 8V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h8");
                        addPath("M10 19v-3.96 3.15");
                        addPath("M7 19h5");
                        addRect(16f, 12f, 22f, 22f, 2f);
                        break;
                    case 9: // hard-drive
                        addPath("M22 12H2");
                        addPath("M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z");
                        addPath("M6 16h.01");
                        addPath("M10 16h.01");
                        break;
                    case 10: // bell
                        addPath("M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9");
                        addPath("M10.3 21a1.94 1.94 0 0 0 3.4 0");
                        break;
                    case 11: // languages
                        addPath("m5 8 6 6");
                        addPath("m4 14 6-6 2-3");
                        addPath("M2 5h12");
                        addPath("M7 2h1");
                        addPath("m22 22-5-10-5 10");
                        addPath("M14 18h6");
                        break;
                    case 12: // compass
                        addPath("m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z");
                        addCircle(12f, 12f, 10f, false);
                        break;
                    case 14: // star
                        addPath("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z");
                        break;
                    case 15: // circle-help
                        addCircle(12f, 12f, 10f, false);
                        addPath("M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3");
                        addPath("M12 17h.01");
                        break;
                    case 16: // folder
                        addPath("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z");
                        break;
                    case 17: // briefcase-business
                        addPath("M12 12h.01");
                        addPath("M16 6V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2");
                        addPath("M22 13a18.15 18.15 0 0 1-20 0");
                        addRect(2f, 6f, 22f, 20f, 2f);
                        break;
                    case 18: // sparkles
                        addPath("M9.937 15.5A2 2 0 0 0 8.5 14.063l-6.135-1.582a.5.5 0 0 1 0-.962L8.5 9.936A2 2 0 0 0 9.937 8.5l1.582-6.135a.5.5 0 0 1 .963 0L14.063 8.5A2 2 0 0 0 15.5 9.937l6.135 1.581a.5.5 0 0 1 0 .964L15.5 14.063a2 2 0 0 0-1.437 1.437l-1.582 6.135a.5.5 0 0 1-.963 0z");
                        addPath("M20 3v4");
                        addPath("M22 5h-4");
                        addPath("M4 17v2");
                        addPath("M5 18H3");
                        break;
                    case 19: // panels-top-left
                        addRect(3f, 3f, 21f, 21f, 2f);
                        addPath("M3 9h18");
                        addPath("M9 21V9");
                        break;
                    case 20: // music
                        addPath("M9 18V5l12-2v13");
                        addCircle(6f, 18f, 3f, false);
                        addCircle(18f, 16f, 3f, false);
                        break;
                    case 21: // laugh
                        addCircle(12f, 12f, 10f, false);
                        addPath("M18 13a6 6 0 0 1-6 5 6 6 0 0 1-6-5h12Z");
                        addPath("M9 9h.01");
                        addPath("M15 9h.01");
                        break;
                    case 22: // list-music
                        addPath("M21 15V6");
                        addPath("M18.5 18a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z");
                        addPath("M12 12H3");
                        addPath("M16 6H3");
                        addPath("M12 18H3");
                        break;
                    case 23: // battery
                        addRect(2f, 7f, 18f, 17f, 2f);
                        addPath("M22 11v2");
                        break;
                    case 24: // gallery-horizontal-end
                        addPath("M2 7v10");
                        addPath("M6 5v14");
                        addRect(10f, 3f, 22f, 21f, 2f);
                        break;
                    case 25: // refresh-cw
                        addPath("M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8");
                        addPath("M21 3v5h-5");
                        addPath("M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16");
                        addPath("M8 16H3v5");
                        break;
                    case 26: // circle-dot (record)
                        addCircle(12f, 12f, 10f, false);
                        addCircle(12f, 12f, 1f, false);
                        break;
                    case 27: // user-round-x
                        addCircle(10f, 7f, 4f, false);
                        addPath("M2 21v-2a7 7 0 0 1 11-5.7 M17 15l5 5 M22 15l-5 5");
                        break;
                    case 28: // clipboard-list (Lucide v0.456.0)
                        addRect(8f, 2f, 16f, 6f, 1f);
                        addPath("M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2");
                        addPath("M12 11h4");
                        addPath("M12 16h4");
                        addPath("M8 11h.01");
                        addPath("M8 16h.01");
                        break;
                    case 29: // smile
                        addCircle(12f, 12f, 10f, false);
                        addPath("M8 14s1.5 2 4 2 4-2 4-2 M9 9h.01 M15 9h.01");
                        break;
                    case 30: // sticker
                        addPath("M15.5 22H5a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3h14a3 3 0 0 1 3 3v10.5L15.5 22z M15 22v-4a3 3 0 0 1 3-3h4 M8 13s1.5 2 4 2 M8 8h.01 M16 8h.01");
                        break;
                    case 31: // film
                        addRect(2f, 2f, 22f, 22f, 2f);
                        addPath("M7 2v20 M17 2v20 M2 7h5 M2 12h20 M2 17h5 M17 7h5 M17 17h5");
                        break;
                }
            }

            void setColor(int color) {
                p.setColor(color);
                invalidate();
            }

            private void addPath(String data) {
                android.graphics.Path path = androidx.core.graphics.PathParser.createPathFromPathData(data);
                if (path != null) outlines.addPath(path);
            }

            private void addCircle(float x, float y, float radius, boolean filled) {
                outlines.addCircle(x, y, radius, android.graphics.Path.Direction.CW);
                if (filled) fills.addCircle(x, y, radius, android.graphics.Path.Direction.CW);
            }

            private void addRect(float l, float t, float r, float b, float radius) {
                outlines.addRoundRect(l, t, r, b, radius, radius, android.graphics.Path.Direction.CW);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                float size = Math.min(getWidth(), getHeight());
                if (crane != null) {
                    // The launcher foreground has a transparent adaptive-icon safe zone.
                    // Fit its visible artwork into the same box as the line glyphs.
                    int half = Math.round(size * .90f);
                    int cx = Math.round(getWidth() / 2f - half * .057f);
                    int cy = Math.round(getHeight() / 2f + half * .019f);
                    crane.setBounds(cx - half, cy - half, cx + half, cy + half);
                    crane.draw(c);
                    return;
                }
                c.save();
                c.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
                c.scale(size / 24f, size / 24f);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2f);
                c.drawPath(outlines, p);
                p.setStyle(Paint.Style.FILL);
                c.drawPath(fills, p);
                c.restore();
            }
        }
    }

    public static class AccountCell extends LinearLayout implements Theme.Colorable {

        private final Theme.ResourcesProvider resourcesProvider;
        private AvatarDrawable avatarDrawable;
        private BackupImageView avatarView;
        private SimpleTextView textView;
        private TextView counterView;
        private ImageView arrowView;

        private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable botDrawable;
        private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable emojiStatusDrawable;

        public AccountCell(Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            setOrientation(HORIZONTAL);

            avatarDrawable = new AvatarDrawable();
            avatarView = new BackupImageView(context);
            avatarView.setRoundRadius(dp(14));

            textView = new SimpleTextView(context);
            textView.setTextSize(15);
            textView.setTypeface(AndroidUtilities.bold());
            ThemeBind.textColor(textView, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);

            botDrawable = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(textView, dp(24), AnimatedEmojiDrawable.CACHE_TYPE_EMOJI_STATUS);
            emojiStatusDrawable = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(textView, dp(24), AnimatedEmojiDrawable.CACHE_TYPE_EMOJI_STATUS);
            textView.addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    botDrawable.attach();
                    emojiStatusDrawable.attach();
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                    botDrawable.detach();
                    emojiStatusDrawable.detach();
                }
            });

            counterView = new TextView(context);
            counterView.setPadding(dp(6.66f), 0, dp(6.66f), 0);
            counterView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
            counterView.setTypeface(AndroidUtilities.bold());
            counterView.setGravity(Gravity.CENTER);
            ThemeBind.textColor(counterView, Theme.key_featuredStickers_buttonText, resourcesProvider);
            ThemeBind.fillBackground(counterView, Theme.createRoundRectDrawable(dp(10), Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider)), ThemeBind.of(Theme.key_featuredStickers_addButton), resourcesProvider);

            arrowView = new ImageView(context);
            arrowView.setImageResource(R.drawable.msg_arrowright);
            arrowView.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(arrowView, Theme.key_windowBackgroundWhiteGrayIcon, resourcesProvider, PorterDuff.Mode.SRC_IN);

            if (LocaleController.isRTL) {
                textView.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
                arrowView.setScaleX(-1);

                addView(arrowView, LayoutHelper.createLinear(24, 24, 0, Gravity.CENTER_VERTICAL | Gravity.LEFT, 12, 0, 0, 0));
                addView(counterView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 20, 0, Gravity.CENTER_VERTICAL, 0, 0, 0, 0));
                addView(textView, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f, Gravity.FILL, 18, 0, 0, 0));
                addView(avatarView, LayoutHelper.createLinear(28, 28, Gravity.CENTER_VERTICAL | Gravity.RIGHT, 18, 0, 18, 0));

            } else {
                textView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);

                addView(avatarView, LayoutHelper.createLinear(28, 28, Gravity.CENTER_VERTICAL | Gravity.LEFT, 18, 0, 18, 0));
                addView(textView, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f, Gravity.FILL, 0, 0, 18, 0));
                addView(counterView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 20, 0, Gravity.CENTER_VERTICAL, 0, 0, 0, 0));
                addView(arrowView, LayoutHelper.createLinear(24, 24, 0, Gravity.CENTER_VERTICAL | Gravity.RIGHT, 0, 0, 12, 0));
            }
        }

        private int lastArrowColor;

        @Override
        public void updateColors() {
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            Theme.setDrawableColor(counterView.getBackground(), Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider));
            counterView.invalidate();
            final int arrowColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon, resourcesProvider);
            if (arrowColor != lastArrowColor || arrowView.getColorFilter() == null) {
                lastArrowColor = arrowColor;
                arrowView.setColorFilter(new PorterDuffColorFilter(arrowColor, PorterDuff.Mode.SRC_IN));
            }
            emojiStatusDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
            updateBotDrawableColor();
        }

        private void updateBotDrawableColor() {
            try {
                if (botDrawable != null) {
                    botDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
                    if (textView != null) {
                        textView.invalidate();
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }

        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            colors.add(Theme.key_profile_verifiedBackground);
        }

        public void set(int account) {
            final TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();

            avatarDrawable.setInfo(account, user);
            avatarView.getImageReceiver().setCurrentAccount(account);
            avatarView.setForUserOrChat(user, avatarDrawable);
            textView.setText(UserObject.getUserName(user));

            botDrawable.setCurrentAccount(account);
            emojiStatusDrawable.setCurrentAccount(account);

            botDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
            if (user != null && user.bot_verification_icon != 0) {
                botDrawable.set(user.bot_verification_icon, false);
            } else {
                botDrawable.set((Drawable) null, false);
            }
            final Long emojiStatusId = UserObject.getEmojiStatusDocumentId(user);
            emojiStatusDrawable.setColor(Theme.getColor(Theme.key_profile_verifiedBackground, resourcesProvider));
            if (emojiStatusId != null) {
                emojiStatusDrawable.set(emojiStatusId, false);
            } else if (user != null && user.premium) {
                emojiStatusDrawable.set(getContext().getResources().getDrawable(R.drawable.msg_premium_liststar).mutate(), false);
            } else {
                emojiStatusDrawable.set((Drawable) null, false);
            }
            textView.setLeftDrawable(!botDrawable.isEmpty() ? botDrawable : null);
            textView.setRightDrawable(!emojiStatusDrawable.isEmpty() ? emojiStatusDrawable : null);

            int counter = MessagesStorage.getInstance(account).getMainUnreadCount();
            counterView.setVisibility(counter > 0 ? View.VISIBLE : View.GONE);
            counterView.setText(LocaleController.formatNumber(counter, ','));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(48), MeasureSpec.EXACTLY)
            );
        }

        public static class Factory extends UItem.UItemFactory<AccountCell> {
            static { setup(new Factory()); }

            @Override
            public AccountCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
                return new AccountCell(context, resourcesProvider);
            }

            @Override
            public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
                ((AccountCell) view).set(item.intValue);
            }

            public static UItem of(int id, int account) {
                final UItem item = UItem.ofFactory(AccountCell.Factory.class);
                item.id = id;
                item.intValue = account;
                return item;
            }

            @Override
            public boolean equals(UItem a, UItem b) {
                return a.id == b.id;
            }

            @Override
            public boolean contentsEquals(UItem a, UItem b) {
                return a.intValue == b.intValue;
            }
        }
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (simpleActionBar.isSearchFieldVisible()) {
            if (invoked) simpleActionBar.closeSearchField();
            return false;
        }
        return super.onBackPressed(invoked);
    }

    public static class SettingCell extends LinearLayout implements Theme.Colorable {

        private final Theme.ResourcesProvider resourcesProvider;
        private final Background iconBackground;
        private final FrameLayout iconLayout;
        private final ImageView iconView;
        private final LinearLayout textLayout;
        private final TextView titleView;
        private final TextView subtitleView;
        private final TextView valueView;
        private final boolean mini;
        private boolean hasBackground = true;

        public SettingCell(Context context, Theme.ResourcesProvider resourcesProvider) {
            this(context, resourcesProvider, false);
        }

        public SettingCell(Context context, Theme.ResourcesProvider resourcesProvider, boolean mini) {
            super(context);

            this.resourcesProvider = resourcesProvider;
            this.mini = mini;
            setOrientation(HORIZONTAL);

            iconLayout = new FrameLayout(context);
            iconLayout.setBackground(iconBackground = new Background());

            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconLayout.addView(iconView, LayoutHelper.createFrame(24, 24, Gravity.CENTER));

            textLayout = new LinearLayout(context);
            textLayout.setOrientation(VERTICAL);

            titleView = new TextView(context);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textLayout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 0));

            subtitleView = new TextView(context);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            textLayout.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));

            valueView = new TextView(context);
            valueView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            if (LocaleController.isRTL) {
                addView(valueView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 20, 0, 0, 0));
                addView(textLayout, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL, 20, 0, mini ? 12 : 18, 0));
                addView(iconLayout, LayoutHelper.createLinear(28, 28, Gravity.CENTER_VERTICAL | Gravity.RIGHT, 0, 0, mini ? 9 : 18, 0));
            } else {
                addView(iconLayout, LayoutHelper.createLinear(28, 28, Gravity.CENTER_VERTICAL | Gravity.LEFT, mini ? 9 : 18, 0, 0, 0));
                addView(textLayout, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL,  mini ? 12 : 18, 0, 20, 0));
                addView(valueView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 0, 0, 20, 0));
            }
            updateColors();
        }

        @Override
        public void updateColors() {
            titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
            valueView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider));
            iconBackground.setDrawBorder(hasBackground && (resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark()));
        }
        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            colors.add(Theme.key_windowBackgroundWhiteBlackText);
            colors.add(Theme.key_windowBackgroundWhiteGrayText);
            colors.add(Theme.key_windowBackgroundWhiteBlueText);
        }

        private boolean twoLines;

        public void set(
            int iconColorTop, int iconColorBottom, int icon,
            CharSequence title,
            CharSequence subtitle,
            CharSequence value
        ) {
            hasBackground = iconColorTop != 0 || iconColorBottom != 0;
            iconLayout.setVisibility(icon != 0 ? View.VISIBLE : View.GONE);
            titleView.setTranslationX(icon == 0 ? dp(2) : 0);
            subtitleView.setTranslationX(icon == 0 ? dp(2) : 0);

            iconBackground.setColor(iconColorTop, iconColorBottom);
            iconView.setImageResource(icon);
            titleView.setText(title);
            subtitleView.setVisibility((twoLines = !TextUtils.isEmpty(subtitle)) ? View.VISIBLE : View.GONE);
            subtitleView.setText(subtitle);
            setValue(value);
            updateColors();
        }

        public void setValue(CharSequence value) {
            valueView.setVisibility(!TextUtils.isEmpty(value) ? View.VISIBLE : View.GONE);
            valueView.setText(value);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(mini ? 44 : twoLines ? 60 : 50), MeasureSpec.EXACTLY)
            );
        }

        public static class Background extends Drawable {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private LinearGradient gradient, strokeGradient;
            private final Matrix matrix = new Matrix();

            public Background() {
                strokePaint.setStyle(Paint.Style.STROKE);
                strokeGradient = new LinearGradient(0, 0, 0, dp(28), new int[] { 0x4dffffff, 0, 0x1affffff }, new float[] { 0, 0.5f, 1 }, Shader.TileMode.CLAMP);
                strokePaint.setShader(strokeGradient);
            }

            public void setColor(int topColor, int bottomColor) {
                gradient = new LinearGradient(0, 0, 0, dp(28), new int[] { topColor, bottomColor }, new float[] { 0, 1 }, Shader.TileMode.CLAMP);
                paint.setShader(gradient);
            }

            private boolean border;
            public void setDrawBorder(boolean drawBorder) {
                this.border = drawBorder;
            }

            @Override
            public void draw(@NonNull Canvas canvas) {
                final float r = dp(10);
                AndroidUtilities.rectTmp.set(getBounds());
                matrix.reset();
                matrix.postTranslate(AndroidUtilities.rectTmp.left, AndroidUtilities.rectTmp.top);
                canvas.drawRoundRect(AndroidUtilities.rectTmp, r, r, paint);

                if (border) {
                    final float sw = dp(1);
                    strokePaint.setStrokeWidth(sw);
                    matrix.reset();
                    matrix.postTranslate(AndroidUtilities.rectTmp.left, AndroidUtilities.rectTmp.top);
                    AndroidUtilities.rectTmp.inset(sw / 2.0f, sw / 2.0f);
                    canvas.drawRoundRect(AndroidUtilities.rectTmp, r, r, strokePaint);
                }
            }

            @Override
            public void setAlpha(int alpha) {}
            @Override
            public void setColorFilter(@Nullable ColorFilter colorFilter) {}
            @Override
            public int getOpacity() {
                return PixelFormat.TRANSPARENT;
            }
        }

        public static class Factory extends UItem.UItemFactory<SettingCell> {
            static { setup(new Factory()); }

            @Override
            public SettingCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
                return new SettingCell(context, resourcesProvider);
            }

            @Override
            public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
                int iconColorTop    = (int) item.longValue;
                int iconColorBottom = (int) (item.longValue >>> 32);
                ((SettingCell) view).set(
                    iconColorTop, iconColorBottom, item.iconResId,
                    item.text,
                    item.subtext,
                    item.textValue
                );
            }

            public static UItem of(int id, int iconColorTop, int iconColorBottom, int icon, CharSequence title) {
                return of(id, iconColorTop, iconColorBottom, icon, title, null, null);
            }
            public static UItem of(int id, int iconColorTop, int iconColorBottom, int icon, CharSequence title, CharSequence subtitle) {
                return of(id, iconColorTop, iconColorBottom, icon, title, subtitle, null);
            }
            public static UItem of(int id, int iconColorTop, int iconColorBottom, int icon, CharSequence title, CharSequence subtitle, CharSequence value) {
                final UItem item = UItem.ofFactory(Factory.class);
                item.id = id;
                item.iconResId = icon;
                item.text = title;
                item.subtext = subtitle;
                item.textValue = value;
                item.longValue = ((long) iconColorBottom << 32) | (iconColorTop & 0xFFFFFFFFL);
                return item;
            }

            public static UItem ofBot(TLRPC.TL_attachMenuBot attachMenuBot, int iconColorTop, int iconColorBottom, int icon) {
                final UItem item = UItem.ofFactory(Factory.class);
                item.id = Long.hashCode(attachMenuBot.bot_id);
                item.object = attachMenuBot;
                item.iconResId = icon;
                item.text = attachMenuBot.short_name;
                item.longValue = ((long) iconColorBottom << 32) | (iconColorTop & 0xFFFFFFFFL);
                return item;
            }
        }
    }

    public static class SuggestionCell extends LinearLayout implements Theme.Colorable {

        private final Theme.ResourcesProvider resourcesProvider;
        private LinkSpanDrawable.LinksTextView titleView;
        private LinkSpanDrawable.LinksTextView textView;
        private ButtonWithCounterView no, yes;

        public SuggestionCell(Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            setOrientation(VERTICAL);

            titleView = TextHelper.makeLinkTextView(context, 15, Theme.key_windowBackgroundWhiteBlackText, true, resourcesProvider);
            titleView.setGravity(Gravity.CENTER);
            addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, 32, 20, 32, 0));

            textView = TextHelper.makeLinkTextView(context, 13, Theme.key_windowBackgroundWhiteBlackText, false, resourcesProvider);
            textView.setGravity(Gravity.CENTER);
            addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, 32, 9.33f, 32, 0));

            final LinearLayout buttons = new LinearLayout(context);
            buttons.setOrientation(HORIZONTAL);

            no = new ButtonWithCounterView(context, resourcesProvider).setRound();
            yes = new ButtonWithCounterView(context, resourcesProvider).setRound();
            buttons.addView(no, LayoutHelper.createLinear(0, 42, 1f, Gravity.FILL_VERTICAL, 0, 0, 12, 0));
            buttons.addView(yes, LayoutHelper.createLinear(0, 42, 1f, Gravity.FILL_VERTICAL, 0, 0, 0, 0));

            addView(buttons, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL | Gravity.TOP, 24, 18, 24, 16));
        }

        public void updateColors() {
            titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        }
        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            colors.add(Theme.key_windowBackgroundWhiteBlackText);
        }

        public void set(
            CharSequence title,
            CharSequence text,
            CharSequence noText, View.OnClickListener noListener,
            CharSequence yesText, View.OnClickListener yesListener
        ) {
            titleView.setText(Emoji.replaceEmoji(title, titleView.getPaint().getFontMetricsInt(), false));
            textView.setText(Emoji.replaceEmoji(text, textView.getPaint().getFontMetricsInt(), false));
            no.setVisibility(TextUtils.isEmpty(noText) ? View.GONE : View.VISIBLE);
            no.setText(noText);
            no.setOnClickListener(noListener);
            yes.setText(yesText);
            yes.setOnClickListener(yesListener);
        }

        public static class Factory extends UItem.UItemFactory<SuggestionCell> {
            static { setup(new Factory()); }

            @Override
            public SuggestionCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
                return new SuggestionCell(context, resourcesProvider);
            }

            @Override
            public boolean isClickable() {
                return false;
            }

            @Override
            public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
                ((SuggestionCell) view).set(
                    item.text, item.subtext,
                    item.textValue, item.clickCallback,
                    item.animatedText, item.clickCallback2
                );
            }

            public static UItem of(
                CharSequence title,
                CharSequence text,
                CharSequence noText, View.OnClickListener noListener,
                CharSequence yesText, View.OnClickListener yesListener
            ) {
                final UItem item = UItem.ofFactory(Factory.class);
                item.text = title;
                item.subtext = text;
                item.textValue = noText;
                item.clickCallback = noListener;
                item.animatedText = yesText;
                item.clickCallback2 = yesListener;
                return item;
            }
        }
    }

    // avatar image updater

    int avatarUploadingRequest = -1;

    @Override
    public void didUploadPhoto(final TLRPC.InputFile photo, final TLRPC.InputFile video, double videoStartTimestamp, String videoPath, TLRPC.PhotoSize bigSize, final TLRPC.PhotoSize smallSize, boolean isVideo, TLRPC.VideoSize emojiMarkup) {
        AndroidUtilities.runOnUIThread(() -> {
            if (photo != null || video != null || emojiMarkup != null) {
                if (avatar == null) {
                    return;
                }
                final TLRPC.TL_photos_uploadProfilePhoto req = new TLRPC.TL_photos_uploadProfilePhoto();
                if (photo != null) {
                    req.file = photo;
                    req.flags |= 1;
                }
                if (video != null) {
                    req.video = video;
                    req.flags |= 2;
                    req.video_start_ts = videoStartTimestamp;
                    req.flags |= 4;
                }
                if (emojiMarkup != null) {
                    req.video_emoji_markup = emojiMarkup;
                    req.flags |= 16;
                }
                avatarUploadingRequest = getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                    avatarUploadingRequest = -1;
                    if (error == null) {
                        TLRPC.User user = getMessagesController().getUser(getUserConfig().getClientUserId());
                        if (user == null) {
                            user = getUserConfig().getCurrentUser();
                            if (user == null) {
                                return;
                            }
                            getMessagesController().putUser(user, false);
                        } else {
                            getUserConfig().setCurrentUser(user);
                        }

                        final TLRPC.TL_photos_photo photos_photo = (TLRPC.TL_photos_photo) response;
                        final ArrayList<TLRPC.PhotoSize> sizes = photos_photo.photo.sizes;
                        final TLRPC.PhotoSize small = FileLoader.getClosestPhotoSizeWithSize(sizes, 150);
                        final TLRPC.PhotoSize big = FileLoader.getClosestPhotoSizeWithSize(sizes, 800);
                        final TLRPC.VideoSize videoSize = photos_photo.photo.video_sizes.isEmpty() ? null : FileLoader.getClosestVideoSizeWithSize(photos_photo.photo.video_sizes, 1000);
                        user.photo = new TLRPC.TL_userProfilePhoto();
                        user.photo.photo_id = photos_photo.photo.id;
                        if (small != null) {
                            user.photo.photo_small = small.location;
                        }
                        if (big != null) {
                            user.photo.photo_big = big.location;
                        }

                        if (small != null && avatar != null) {
                            final File destFile = FileLoader.getInstance(currentAccount).getPathToAttach(small, true);
                            final File src = FileLoader.getInstance(currentAccount).getPathToAttach(avatar, true);
                            src.renameTo(destFile);
                            final String oldKey = avatar.volume_id + "_" + avatar.local_id + "@90_90";
                            final String newKey = small.location.volume_id + "_" + small.location.local_id + "@90_90";
                            ImageLoader.getInstance().replaceImageInCache(oldKey, newKey, ImageLocation.getForUserOrChat(currentAccount, user, ImageLocation.TYPE_SMALL), false);
                        }

                        if (videoSize != null && videoPath != null) {
                            final File destFile = FileLoader.getInstance(currentAccount).getPathToAttach(videoSize, "mp4", true);
                            final File src = new File(videoPath);
                            src.renameTo(destFile);
                        } else if (big != null && avatarBig != null) {
                            final File destFile = FileLoader.getInstance(currentAccount).getPathToAttach(big, true);
                            final File src = FileLoader.getInstance(currentAccount).getPathToAttach(avatarBig, true);
                            src.renameTo(destFile);
                        }
                        getMessagesController().getDialogPhotos(user.id).addPhotoAtStart(((TLRPC.TL_photos_photo) response).photo);
                        final ArrayList<TLRPC.User> users = new ArrayList<>();
                        users.add(user);
                        getMessagesStorage().putUsersAndChats(users, null, false, true);
                        final TLRPC.UserFull userFull = getMessagesController().getUserFull(getUserConfig().getClientUserId());
                        if (userFull != null) {
                            userFull.profile_photo = photos_photo.photo;
                            getMessagesStorage().updateUserInfo(userFull, false);
                        }

                        setInfo(user);
                    }

                    avatar = null;
                    avatarBig = null;
                    showAvatarProgress(false, true);
                    getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
                    getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
                    getUserConfig().saveConfig(true);
                }));
            } else {
                avatar = smallSize.location;
                avatarBig = bigSize.location;
                avatarView.setImage(ImageLocation.getForLocal(avatar), "90_90", avatarDrawable, null);
                showAvatarProgress(true, false);
            }
            simpleActionBar.createMenu().requestLayout();
        });
    }

    private void showAvatarProgress(boolean show, boolean animated) {
        if (avatarProgressView == null) {
            return;
        }
        if (avatarAnimation != null) {
            avatarAnimation.cancel();
            avatarAnimation = null;
        }
        if (animated) {
            avatarAnimation = new AnimatorSet();
            if (show) {
                avatarProgressView.setVisibility(View.VISIBLE);
                avatarAnimation.playTogether(ObjectAnimator.ofFloat(avatarProgressView, View.ALPHA, 1.0f));
            } else {
                avatarAnimation.playTogether(ObjectAnimator.ofFloat(avatarProgressView, View.ALPHA, 0.0f));
            }
            avatarAnimation.setDuration(180);
            avatarAnimation.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (avatarAnimation == null || avatarProgressView == null) {
                        return;
                    }
                    if (!show) {
                        avatarProgressView.setVisibility(View.INVISIBLE);
                    }
                    avatarAnimation = null;
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    avatarAnimation = null;
                }
            });
            avatarAnimation.start();
        } else {
            if (show) {
                avatarProgressView.setAlpha(1.0f);
                avatarProgressView.setVisibility(View.VISIBLE);
            } else {
                avatarProgressView.setAlpha(0.0f);
                avatarProgressView.setVisibility(View.INVISIBLE);
            }
        }
    }

    @Override
    public void onUploadProgressChanged(float progress) {
        if (avatarProgressView == null) {
            return;
        }
        avatarProgressView.setProgress(progress);
//        avatarsViewPager.setUploadProgress(uploadingImageLocation, progress);
    }

    @Override
    public void didStartUpload(boolean fromAvatarConstructor, boolean isVideo) {
        if (avatarProgressView == null) {
            return;
        }
        avatarProgressView.setProgress(0.0f);
    }



    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
    }


    /* Blur */

    @Override
    public GlassSourceRenderNode getGlassSource() {
        return getBaseSimpleGlass().getGlassSource();
    }

    @Override
    public GlassSourceRenderNode getFrostedGlassSource() {
        return getBaseSimpleGlass().getFrostedGlassSource();
    }

    @Override
    public void onParentScrollToTop() {
        listView.smoothScrollToPosition(0);
    }

    @Override
    public boolean isSwipeBackEnabled(MotionEvent event) {
        return !animatorSearchPageVisible.getValue();
    }

    @Override
    public boolean canParentTabsSlide(MotionEvent ev, boolean forward) {
        return isSwipeBackEnabled(ev);
    }

    @Override
    protected boolean useFadeDrawableForActionBar() {
        return false;
    }

    @Nullable
    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    private interface ChoiceHandler {
        void onChoice(int index);
    }

    private void showChoice(String title, CharSequence[] choices, ChoiceHandler handler) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
        builder.setTitle(title);
        builder.setItems(choices, (dialog, index) -> {
            handler.onChoice(index);
            listView.adapter.update(true);
        });
        showDialog(builder.create());
    }
}
