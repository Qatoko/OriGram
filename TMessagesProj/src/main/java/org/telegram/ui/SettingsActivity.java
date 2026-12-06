package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.replaceSingleTag;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;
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
import android.graphics.RectF;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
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
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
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
import androidx.core.graphics.ColorUtils;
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
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SharedPrefsHelper;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Wallet.GramWallet;
import org.telegram.ui.Wallet.WalletActivity;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stars;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.SettingsSearchCell;
import org.telegram.ui.Business.BusinessChatbotController;
import org.telegram.ui.Business.ChatbotsActivity;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Stars.StarGiftPatterns;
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
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.Components.SizeNotifierFrameLayout;
import org.telegram.ui.Components.TextHelper;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.spoilers.SpoilersTextView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.utils.glass.source.GlassSourceRenderNode;
import org.telegram.ui.Components.voip.VoIPHelper;
import org.telegram.ui.Stars.StarsController;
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
    private final Runnable origramStatusChanged = () -> {
        if (origramStatusVisible && listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    };
    private final Runnable origramStatusPoll = new Runnable() {
        @Override
        public void run() {
            if (!origramStatusVisible) return;
            OriGramSystemIconInstaller.refreshUpdateStatus(SettingsActivity.this, currentAccount, false);
            AndroidUtilities.runOnUIThread(this, 60000);
        }
    };

    private void stopOrigramStatus() {
        origramStatusVisible = false;
        OriGramSystemIconInstaller.removeUpdateListener(origramStatusChanged);
        AndroidUtilities.cancelRunOnUIThread(origramStatusPoll);
    }

    private ActionBarMenuItem searchItem, profileMenuItem;
    private String query;
    private ProfileActivity.SearchAdapter search;

    private ImageUpdater imageUpdater;
    private AnimatorSet avatarAnimation;
    private RadialProgressView avatarProgressView;
    private TLRPC.FileLocation avatar;
    private TLRPC.FileLocation avatarBig;
    private ImageLocation uploadingImageLocation;

    private SettingsProfileHeader topView;
    private int profileHeaderTopColor, profileHeaderCenterColor, profileHeaderBaseColor;
    private boolean hasPersonalHeader;
    private int profileCapsuleColor, profileCapsulePressedColor;
    private FrameLayout avatarContainer;
    private FrameLayout avatarTouchView;
    private AvatarDrawable avatarDrawable;
    private BackupImageView avatarView;
    private TextView titleView;
    private ProfileCapsuleRow nameRow;
    private LinearLayout nameEditor;
    private EditText firstNameEdit, lastNameEdit;
    private TextView nameSave, nameCancel;
    private boolean nameSaving;
    private SpoilersTextView phoneView;
    private TextView usernameView;
    private BackupImageView personalChannelAvatar;
    private AvatarDrawable personalChannelDrawable;
    private long personalChannelId;
    private long requestedPersonalChannelId;
    private static final String HIDE_PROFILE_PHONE = "origram_settings_hide_phone";
    private TextView birthdayView;
    private TextView personalChannelView, personalChannelCount, automationUsername;
    private FrameLayout automationButton;
    private BackupImageView automationAvatar;
    private AvatarDrawable automationDrawable;
    private View automationPlaceholder;
    private TextView bioView;
    private LinearLayout bioEditor;
    private EditText bioEdit;
    private TextView bioSave, bioCancel;
    private boolean bioSaving, birthdaySaving, channelSaving;
    private TextView versionView;
    public boolean hasMainTabs;

    private View navigationBar;
    private View actionBarFadeView;

    private int versionViewPressCount = 0;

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
            .add(NotificationCenter.userInfoDidLoad)
            .add(NotificationCenter.chatInfoDidLoad)
            .add(NotificationCenter.updatedChatbot)
            .add(NotificationCenter.mainUserInfoChanged)
            .add(NotificationCenter.starBalanceUpdated)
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

        simpleActionBar.setBackButtonImage(hasMainTabs ? 0 : R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.Settings));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (!hasMainTabs) finishFragment();
                } else if (id == 1) {
                    showProfileHeaderMenu();
                }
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
                if (!bioSaving) closeBioEditor();
                if (!nameSaving) closeNameEditor();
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

        // Keep the registered native search handler, but use the central glass prompt as its entry point.
        searchItem.setVisibility(View.GONE);
        profileMenuItem = menu.addItem(1, R.drawable.ic_ab_other);
        profileMenuItem.setContentDescription(getString(R.string.AccDescrMoreOptions));
        simpleActionBar.setCenteredSearchPrompt(getString(R.string.Search), R.drawable.outline_header_search);

        search = new ProfileActivity.SearchAdapter(this, context) {
            @Override
            public void notifyDataSetChanged() {
                listView.adapter.update(true);
            }
        };
        search.loadFaqWebPage();

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick) {
            private final Paint profileTopPaint = new Paint();

            @Override
            protected void dispatchDraw(Canvas canvas) {
                // Extend the scrolling header into the inset behind the glass search bar.
                if (hasPersonalHeader && topView != null && topView.isAttachedToWindow()
                        && !simpleActionBar.isSearchFieldVisible()) {
                    final RecyclerView.ViewHolder holder = findViewHolderForAdapterPosition(0);
                    if (holder != null && topView.getParent() == holder.itemView) {
                        final float y = holder.itemView.getY();
                        if (y > 0) {
                            profileTopPaint.setColor(profileHeaderTopColor);
                            canvas.drawRect(0, Math.max(0, y - getPaddingTop()), getWidth(), y, profileTopPaint);
                        }
                    }
                }
                super.dispatchDraw(canvas);
            }
        };
        listView.setCaptureSectionsDecoratorAllowed(true);
        listView.adapter.setApplyBackground(false);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        // Tint the real settings surface, after its section decoration but before
        // text and icons. This extends the profile gradient without adding a spacer.
        listView.addItemDecoration(new RecyclerView.ItemDecoration() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private int cachedColor, cachedLength;
            private LinearGradient gradient;

            @Override
            public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                if (!hasPersonalHeader || simpleActionBar.isSearchFieldVisible()) return;
                RecyclerView.ViewHolder header = parent.findViewHolderForAdapterPosition(0);
                if (header == null || topView == null || topView.getParent() != header.itemView) return;
                final float start = header.itemView.getY() + header.itemView.getHeight();
                RecyclerView.ViewHolder first = parent.findViewHolderForAdapterPosition(1);
                final int length = first != null
                        ? Math.max(dp(48), Math.round(first.itemView.getY() + first.itemView.getHeight() - start))
                        : dp(70);
                if (start >= parent.getHeight() || start + length <= 0) return;
                if (gradient == null || cachedColor != profileHeaderCenterColor || cachedLength != length) {
                    cachedColor = profileHeaderCenterColor;
                    cachedLength = length;
                    gradient = new LinearGradient(0, 0, 0, length,
                            new int[] { cachedColor, ColorUtils.setAlphaComponent(cachedColor, 0) },
                            null, Shader.TileMode.CLAMP);
                    paint.setShader(gradient);
                }
                canvas.save();
                canvas.translate(0, start);
                canvas.drawRect(0, 0, parent.getWidth(), length, paint);
                canvas.restore();
            }
        });
        BaseFragmentSimpleGlass.setListViewParams(listView, 0, 0, dp(12), additionNavigationBarHeight);
        listView.setClipToPadding(false);
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                updateActionBarVisible();
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING
                        && simpleActionBar.isSearchFieldVisible()
                        && (bioEditor == null || bioEditor.getVisibility() != View.VISIBLE)) {
                    AndroidUtilities.hideKeyboard(fragmentView);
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

        // A single, naturally scrolling profile header. The old cutout animation
        // assumed a centered avatar and conflicts with a left-aligned profile.
        topView = new SettingsProfileHeader(context);
        topView.setOrientation(LinearLayout.VERTICAL);
        topView.setPadding(dp(18), Math.max(0, ActionBar.getCurrentActionBarHeight() - dp(4)), dp(18), dp(12));

        LinearLayout profileRow = new LinearLayout(context);
        profileRow.setOrientation(LinearLayout.HORIZONTAL);
        profileRow.setGravity(Gravity.CENTER_VERTICAL);
        topView.addView(profileRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        avatarTouchView = new FrameLayout(context);
        profileRow.addView(avatarTouchView, LayoutHelper.createLinear(94, 94, Gravity.CENTER_VERTICAL));
        avatarTouchView.setOnClickListener(v -> showAvatarMenu(v));
        ScaleStateListAnimator.apply(avatarTouchView);
        avatarContainer = new FrameLayout(context);
        avatarTouchView.addView(avatarContainer, LayoutHelper.createFrame(94, 94, Gravity.TOP | Gravity.LEFT));

        avatarDrawable = new AvatarDrawable();
        avatarView = new BackupImageView(context);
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

        LinearLayout profileDetails = new LinearLayout(context);
        profileDetails.setOrientation(LinearLayout.VERTICAL);
        profileDetails.setGravity(Gravity.CENTER_VERTICAL);
        profileRow.addView(profileDetails, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL, 12, 0, 0, 0));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 19);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        titleView.setSingleLine();
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        nameRow = new ProfileCapsuleRow(context, true, false);
        profileDetails.addView(nameRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        nameRow.addView(titleView);
        titleView.setOnClickListener(v -> showProfileFieldMenu(v, 0));

        automationUsername = newProfileDetail(context);
        automationUsername.setVisibility(View.GONE);
        automationUsername.setOnClickListener(v -> openChatAutomation());
        nameRow.addView(automationUsername);
        automationButton = new FrameLayout(context);
        automationButton.setContentDescription(getString(R.string.EditProfileChatAutomation));
        automationButton.setOnClickListener(v -> openChatAutomation());
        ScaleStateListAnimator.apply(automationButton);
        nameRow.addView(automationButton, new ViewGroup.LayoutParams(dp(40), dp(40)));
        automationDrawable = new AvatarDrawable();
        automationAvatar = new BackupImageView(context);
        automationAvatar.setRoundRadius(dp(20));
        automationAvatar.setVisibility(View.GONE);
        automationButton.addView(automationAvatar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        automationPlaceholder = new View(context) {
            private final Paint robotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                final float cx = getWidth() / 2f, cy = getHeight() / 2f;
                robotPaint.setColor(automationUsername.getCurrentTextColor());
                robotPaint.setStrokeWidth(dp(1.5f));
                robotPaint.setStrokeCap(Paint.Cap.ROUND);
                robotPaint.setStrokeJoin(Paint.Join.ROUND);
                robotPaint.setStyle(Paint.Style.STROKE);
                canvas.drawRoundRect(cx - dp(9), cy - dp(6), cx + dp(9), cy + dp(7), dp(3), dp(3), robotPaint);
                canvas.drawLine(cx, cy - dp(6), cx, cy - dp(10), robotPaint);
                canvas.drawLine(cx - dp(12), cy - dp(2), cx - dp(12), cy + dp(3), robotPaint);
                canvas.drawLine(cx + dp(12), cy - dp(2), cx + dp(12), cy + dp(3), robotPaint);
                robotPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx - dp(3.5f), cy, dp(1.3f), robotPaint);
                canvas.drawCircle(cx + dp(3.5f), cy, dp(1.3f), robotPaint);
                canvas.drawCircle(cx, cy - dp(11), dp(1.3f), robotPaint);
            }
        };
        automationButton.addView(automationPlaceholder, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        nameEditor = new LinearLayout(context);
        nameEditor.setOrientation(LinearLayout.VERTICAL);
        nameEditor.setVisibility(View.GONE);
        profileDetails.addView(nameEditor, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        LinearLayout nameFields = new LinearLayout(context);
        nameFields.setOrientation(LinearLayout.HORIZONTAL);
        nameEditor.addView(nameFields, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        firstNameEdit = newNameField(context, R.string.EditProfileFirstName);
        lastNameEdit = newNameField(context, R.string.EditProfileLastName);
        nameFields.addView(firstNameEdit, LayoutHelper.createLinear(0, 40, 1f));
        LinearLayout.LayoutParams lastParams = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lastParams.leftMargin = dp(5);
        nameFields.addView(lastNameEdit, lastParams);
        firstNameEdit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        lastNameEdit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        firstNameEdit.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_NEXT) return false;
            lastNameEdit.requestFocus();
            lastNameEdit.setSelection(lastNameEdit.length());
            return true;
        });
        lastNameEdit.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            saveName();
            return true;
        });
        LinearLayout nameActions = new LinearLayout(context);
        nameActions.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        nameEditor.addView(nameActions, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        nameCancel = newBioAction(context, R.string.Cancel, this::closeNameEditor);
        nameSave = newBioAction(context, R.string.Save, this::saveName);
        nameCancel.setPadding(dp(4), 0, dp(4), 0);
        nameSave.setPadding(dp(4), 0, dp(4), 0);
        nameActions.addView(nameCancel, LayoutHelper.createLinear(0, 36, 1f));
        nameActions.addView(nameSave, LayoutHelper.createLinear(0, 36, 1f));

        ProfileCapsuleRow contactsRow = new ProfileCapsuleRow(context, false, false);
        profileDetails.addView(contactsRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 3, 0, 0));

        phoneView = new SpoilersTextView(context, false, getResourceProvider());
        phoneView.allowClickSpoilers = false;
        phoneView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        phoneView.setSingleLine(true);
        phoneView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        phoneView.setEllipsize(TextUtils.TruncateAt.END);
        contactsRow.addView(phoneView);
        phoneView.setOnClickListener(v -> showProfileFieldMenu(v, 1));

        usernameView = newProfileDetail(context);
        contactsRow.addView(usernameView);
        usernameView.setOnClickListener(v -> showProfileFieldMenu(v, 2));

        LinearLayout additionalRow = new LinearLayout(context);
        additionalRow.setOrientation(LinearLayout.HORIZONTAL);
        additionalRow.setGravity(Gravity.CENTER_VERTICAL);
        profileDetails.addView(additionalRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 4, 0, 0));

        LinearLayout additionalText = new LinearLayout(context);
        additionalText.setOrientation(LinearLayout.VERTICAL);
        additionalRow.addView(additionalText, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        birthdayView = newProfileDetail(context);
        additionalText.addView(birthdayView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        birthdayView.setVisibility(View.GONE);
        birthdayView.setOnClickListener(v -> showBirthdayMenu(v));

        ProfileCapsuleRow channelRow = new ProfileCapsuleRow(context, false, true);
        additionalText.addView(channelRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 4, 0, 0));
        personalChannelView = newProfileDetail(context);
        channelRow.addView(personalChannelView);
        personalChannelView.setVisibility(View.GONE);
        personalChannelView.setOnClickListener(v -> showPersonalChannelMenu(v));
        personalChannelCount = newProfileDetail(context);
        personalChannelCount.setVisibility(View.GONE);
        personalChannelCount.setOnClickListener(v -> showPersonalChannelMenu(v));
        channelRow.addView(personalChannelCount);
        personalChannelDrawable = new AvatarDrawable();
        personalChannelAvatar = new BackupImageView(context);
        personalChannelAvatar.setRoundRadius(dp(20));
        additionalRow.addView(personalChannelAvatar, LayoutHelper.createLinear(40, 40, Gravity.CENTER_VERTICAL, 6, 0, 0, 0));
        personalChannelAvatar.setVisibility(View.GONE);
        personalChannelAvatar.setOnClickListener(v -> showPersonalChannelMenu(v));

        bioView = new TextView(context);
        bioView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        bioView.setGravity(Gravity.LEFT | Gravity.TOP);
        bioView.setVisibility(View.GONE);
        topView.addView(bioView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 10, 0, 0));
        bioView.setOnClickListener(v -> showBioMenu(v));
        for (TextView field : new TextView[] { titleView, phoneView, usernameView, birthdayView, personalChannelView, personalChannelCount, automationUsername, bioView }) {
            field.setPadding(dp(6), dp(2), dp(6), dp(2));
            if (field != bioView) enableCapsuleScrolling(field);
        }

        bioEditor = new LinearLayout(context);
        bioEditor.setOrientation(LinearLayout.VERTICAL);
        bioEditor.setVisibility(View.GONE);
        topView.addView(bioEditor, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, 10, 0, 0));
        bioEdit = new EditText(context);
        bioEdit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        bioEdit.setGravity(Gravity.TOP | Gravity.LEFT);
        bioEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        bioEdit.setHint(getString(R.string.EditProfileBioHint2));
        bioEdit.setPadding(dp(10), dp(8), dp(10), dp(8));
        bioEdit.setMaxLines(6);
        bioEditor.addView(bioEdit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        LinearLayout bioActions = new LinearLayout(context);
        bioActions.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        bioEditor.addView(bioActions, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        bioCancel = newBioAction(context, R.string.Cancel, () -> closeBioEditor());
        bioSave = newBioAction(context, R.string.Save, () -> saveBio());
        bioActions.addView(bioCancel, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 40));
        bioActions.addView(bioSave, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 40));

        versionView = new TextView(context);
        versionView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        ThemeBind.textColor(versionView, Theme.key_windowBackgroundWhiteGrayText4, getResourceProvider());
        versionView.setPadding(dp(21), dp(10), dp(21), dp(10));
        versionView.setGravity(Gravity.CENTER);
        ThemeBind.selectorBackground(versionView, Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL), null, ThemeBind.of(Theme.key_listSelector), getResourceProvider());
        versionView.setOnClickListener(v -> {
            versionViewPressCount++;
            if (versionViewPressCount < 2 && !BuildVars.DEBUG_PRIVATE_VERSION) {
                try {
                    Toast.makeText(getParentActivity(), getString(R.string.DebugMenuLongPress), Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    FileLog.e(e);
                }
                return;
            }
            presentFragment(new DebugSettingsActivity());
        });

        navigationBar = new View(context);
//        fragmentView.addView(navigationBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL));

        updateActionBarVisible();
        listView.adapter.update(false);
        setInfo();
        updateColors();
        simpleActionBar.setBackground(null);
        updateActionBarFadeHeight(mSystemInsets.top);
        updateActionBarVisible();

        ViewCompat.setOnApplyWindowInsetsListener(contentView, this::onApplyWindowInsets);
        return fragmentView = contentView;
    }

    @Override
    public void onFragmentDestroy() {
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
            setInfo();
            if (listView != null) {
                listView.adapter.update(true);
            }
        } else if (id == NotificationCenter.updateInterfaces || id == NotificationCenter.mainUserInfoChanged
                || id == NotificationCenter.userInfoDidLoad) {
            setInfo();
        } else if (id == NotificationCenter.updatedChatbot) {
            updateAutomationBot();
        } else if (id == NotificationCenter.chatInfoDidLoad) {
            if (args.length > 0 && args[0] instanceof TLRPC.ChatFull && ((TLRPC.ChatFull) args[0]).id == personalChannelId) setInfo();
        } else if (id == NotificationCenter.newSuggestionsAvailable) {
            if (listView != null) {
                listView.adapter.update(true);
            }
        }
    }

    private void showProfileHeaderMenu() {
        ItemOptions.makeOptions(this, profileMenuItem)
                .setGravity(Gravity.RIGHT)
                .setDrawScrim(false)
                .add(R.drawable.settings_account, getString(R.string.SettingsAccount), () -> presentSettingFragment(new UserInfoActivity()))
                .add(R.drawable.outline_header_qr_24, getString(R.string.QrCode), () -> {
                    Bundle args = new Bundle();
                    args.putLong("user_id", getUserConfig().getClientUserId());
                    args.putBoolean(QrShareActivity.ARG_IMMEDIATE, true);
                    presentFragment(new QrShareActivity(args));
                })
                .addIf(!getMessagesController().premiumPurchaseBlocked(), R.drawable.menu_gift,
                        getString(R.string.SendAGift), () -> GiftRecipientSheet.open(BirthdayController.getInstance(currentAccount).getState()))
                .show();
    }

    private boolean isProfilePhoneHidden() {
        return MessagesController.getMainSettings(currentAccount).getBoolean(HIDE_PROFILE_PHONE, false);
    }

    private void showProfileFieldMenu(View anchor, int field) {
        final TLRPC.User user = getUserConfig().getCurrentUser();
        if (user == null) return;
        final String username = UserObject.getPublicUsername(user);
        final String value = field == 0 ? UserObject.getUserName(user)
                : field == 1 ? PhoneFormat.getInstance().format("+" + user.phone)
                : TextUtils.isEmpty(username) ? "" : "@" + username;
        if (field == 2 && TextUtils.isEmpty(username)) {
            presentSettingFragment(new ChangeUsernameActivity());
            return;
        }
        ItemOptions options = profileFieldOptions(anchor);
        options.add(R.drawable.msg_copy, getString(R.string.Copy), () -> AndroidUtilities.addToClipboard(value))
                .add(R.drawable.msg_edit, getString(R.string.Edit), () -> {
                    if (field == 1) {
                        presentSettingFragment(new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_CHANGE_PHONE_NUMBER));
                    } else if (field == 2) {
                        presentSettingFragment(new ChangeUsernameActivity());
                    } else {
                        AndroidUtilities.runOnUIThread(this::openNameEditor, 120);
                    }
                });
        if (field == 1) {
            options.add(R.drawable.formatting_spoiler, getString(isProfilePhoneHidden() ? R.string.Show : R.string.Hide), () -> {
                MessagesController.getMainSettings(currentAccount).edit()
                        .putBoolean(HIDE_PROFILE_PHONE, !isProfilePhoneHidden()).apply();
                setInfo();
            });
        }
        options.show();
    }

    private ItemOptions profileFieldOptions(View anchor) {
        final boolean avatar = anchor == avatarTouchView || anchor == personalChannelAvatar;
        final int offset = avatar ? dp(3) : 0;
        final int color = avatar || !hasPersonalHeader
                ? getThemedColor(Theme.key_windowBackgroundWhite)
                : ColorUtils.compositeColors(profileCapsuleColor, profileHeaderCenterColor);
        return ItemOptions.makeOptions(this, anchor)
                .setViewAdditionalOffsets(offset, offset, offset, offset)
                .setScrimViewBackground(Theme.createRoundRectDrawable(
                        avatar ? anchor.getWidth() / 2 + dp(3) : dp(12), color));
    }

    private void showAvatarMenu(View anchor) {
        profileFieldOptions(anchor)
                .add(R.drawable.msg_edit, getString(R.string.SetProfilePhoto), () -> AndroidUtilities.runOnUIThread(this::editProfileAvatar, 120))
                .add(R.drawable.menu_profile_colors, getString(R.string.ProfileColorEdit), () ->
                        presentSettingFragment(new PeerColorActivity(0).startOnProfile().setOnApplied(this)))
                .show();
    }

    private void editProfileAvatar() {
        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(UserConfig.getInstance(currentAccount).getClientUserId());
        if (user == null) {
            user = UserConfig.getInstance(currentAccount).getCurrentUser();
        }
        if (user == null) {
            return;
        }
        imageUpdater.openMenu(user.photo != null && user.photo.photo_big != null && !(user.photo instanceof TLRPC.TL_userProfilePhotoEmpty), () -> {
            MessagesController.getInstance(currentAccount).deleteUserPhoto(null);
        }, dialog -> {

        }, 0);
    }

    private void showPersonalChannelMenu(View anchor) {
        if (personalChannelId == 0) {
            editPersonalChannel();
            return;
        }
        profileFieldOptions(anchor)
                .add(R.drawable.msg_openin, getString(R.string.Open), this::openPersonalChannel)
                .add(R.drawable.msg_edit, getString(R.string.Edit), this::editPersonalChannel)
                .show();
    }

    private void editPersonalChannel() {
        if (channelSaving) return;
        presentSettingFragment(new ChooseChannelFragment(new UserInfoActivity.AdminedChannelsFetcher(currentAccount, true),
                personalChannelId, channel -> {
            final long id = channel == null ? 0 : channel.id;
            if (channelSaving || id == personalChannelId) return;
            final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
            if (full == null) return;
            TL_account.updatePersonalChannel req = new TL_account.updatePersonalChannel();
            req.channel = channel == null ? new TLRPC.TL_inputChannelEmpty() : MessagesController.getInputChannel(channel);
            channelSaving = true;
            getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                channelSaving = false;
                if (!(res instanceof TLRPC.TL_boolTrue)) {
                    showProfileUpdateError(err);
                    return;
                }
                final TLRPC.UserFull latest = getMessagesController().getUserFull(getUserConfig().getClientUserId());
                if (latest != null) {
                    if (latest.personal_channel_id != id) latest.personal_channel_message = 0;
                    latest.personal_channel_id = id;
                    latest.flags2 = id == 0 ? latest.flags2 & ~64 : latest.flags2 | 64;
                    publishProfileUpdate(latest);
                }
            }), ConnectionsManager.RequestFlagDoNotWaitFloodWait);
        }));
    }

    private void showBirthdayMenu(View anchor) {
        final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        if (full == null) return;
        if (full.birthday == null) {
            editBirthday();
            return;
        }
        profileFieldOptions(anchor)
                .add(R.drawable.msg_copy, getString(R.string.Copy), () -> AndroidUtilities.addToClipboard(UserInfoActivity.birthdayString(full.birthday)))
                .add(R.drawable.msg_edit, getString(R.string.Edit), this::editBirthday)
                .show();
    }

    private void editBirthday() {
        final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        if (full == null || birthdaySaving || getContext() == null) return;
        showDialog(AlertsCreator.createBirthdayPickerDialog(getContext(),
                getString(R.string.EditProfileBirthdayTitle), getString(R.string.EditProfileBirthdayButton),
                full.birthday, birthday -> {
                    if (birthdaySaving || UserInfoActivity.birthdaysEqual(full.birthday, birthday)) return;
                    TL_account.updateBirthday req = new TL_account.updateBirthday();
                    if (birthday != null) {
                        req.flags |= 1;
                        req.birthday = birthday;
                    }
                    birthdaySaving = true;
                    getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
                        birthdaySaving = false;
                        if (!(res instanceof TLRPC.TL_boolTrue)) {
                            if (err != null && err.text != null && err.text.startsWith("FLOOD_WAIT_") && getContext() != null) {
                                showDialog(new AlertDialog.Builder(getContext(), resourceProvider)
                                        .setTitle(getString(R.string.PrivacyBirthdayTooOftenTitle))
                                        .setMessage(getString(R.string.PrivacyBirthdayTooOftenMessage))
                                        .setPositiveButton(getString(R.string.OK), null).create());
                            } else {
                                showProfileUpdateError(err);
                            }
                            return;
                        }
                        final TLRPC.UserFull latest = getMessagesController().getUserFull(getUserConfig().getClientUserId());
                        if (latest != null) {
                            latest.birthday = birthday;
                            latest.flags2 = birthday == null ? latest.flags2 & ~32 : latest.flags2 | 32;
                            getMessagesController().invalidateContentSettings();
                            publishProfileUpdate(latest);
                            getNotificationCenter().postNotificationName(NotificationCenter.premiumPromoUpdated);
                        }
                    }), ConnectionsManager.RequestFlagDoNotWaitFloodWait);
                }, null, false, full.birthday != null, getResourceProvider()).create());
    }

    private void showBioMenu(View anchor) {
        final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        if (full == null) return;
        if (TextUtils.isEmpty(full.about)) {
            openBioEditor();
            return;
        }
        profileFieldOptions(anchor)
                .addIf(!TextUtils.isEmpty(full.about), R.drawable.msg_copy, getString(R.string.Copy), () -> AndroidUtilities.addToClipboard(full.about))
                .add(R.drawable.msg_edit, getString(R.string.Edit), () -> AndroidUtilities.runOnUIThread(this::openBioEditor, 120))
                .show();
    }

    private TextView newBioAction(Context context, int label, Runnable action) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setText(getString(label));
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private EditText newNameField(Context context, int hint) {
        EditText field = new EditText(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(64) });
        field.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        field.setHint(getString(hint));
        field.setPadding(dp(8), dp(2), dp(8), dp(2));
        return field;
    }

    private void openNameEditor() {
        TLRPC.User user = getUserConfig().getCurrentUser();
        if (user == null || nameEditor == null || nameSaving || bioSaving
                || !topView.isAttachedToWindow() || simpleActionBar.isSearchFieldVisible()) return;
        closeBioEditor();
        firstNameEdit.setText(user.first_name == null ? "" : user.first_name);
        lastNameEdit.setText(user.last_name == null ? "" : user.last_name);
        nameRow.setVisibility(View.GONE);
        nameEditor.setVisibility(View.VISIBLE);
        firstNameEdit.requestFocus();
        firstNameEdit.setSelection(firstNameEdit.length());
        firstNameEdit.post(() -> {
            if (nameEditor.getVisibility() == View.VISIBLE && firstNameEdit.hasFocus())
                AndroidUtilities.showKeyboard(firstNameEdit);
        });
    }

    private void closeNameEditor() {
        if (nameEditor == null || nameSaving || nameEditor.getVisibility() != View.VISIBLE) return;
        AndroidUtilities.hideKeyboard(firstNameEdit);
        firstNameEdit.clearFocus();
        lastNameEdit.clearFocus();
        nameEditor.setVisibility(View.GONE);
        nameRow.setVisibility(View.VISIBLE);
        setInfo();
    }

    private void saveName() {
        if (nameSaving || nameEditor == null || nameEditor.getVisibility() != View.VISIBLE) return;
        final TLRPC.User user = getUserConfig().getCurrentUser();
        if (user == null) return;
        final String first = firstNameEdit.getText().toString().trim();
        final String last = lastNameEdit.getText().toString().trim();
        if (TextUtils.isEmpty(first)) {
            firstNameEdit.requestFocus();
            firstNameEdit.setError(getString(R.string.EditProfileFirstName));
            return;
        }
        if (TextUtils.equals(first, user.first_name == null ? "" : user.first_name)
                && TextUtils.equals(last, user.last_name == null ? "" : user.last_name)) {
            closeNameEditor();
            return;
        }
        TL_account.updateProfile req = new TL_account.updateProfile();
        req.flags = 3;
        req.first_name = first;
        req.last_name = last;
        nameSaving = true;
        firstNameEdit.setEnabled(false);
        lastNameEdit.setEnabled(false);
        nameSave.setEnabled(false);
        nameCancel.setEnabled(false);
        nameSave.setAlpha(.5f);
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            nameSaving = false;
            firstNameEdit.setEnabled(true);
            lastNameEdit.setEnabled(true);
            nameSave.setEnabled(true);
            nameCancel.setEnabled(true);
            nameSave.setAlpha(1f);
            if (!(res instanceof TLRPC.User)) {
                showProfileUpdateError(err);
                return;
            }
            final TLRPC.User updated = (TLRPC.User) res;
            // Keep the self user and controller cache consistent with the server.
            getMessagesController().putUser(updated, false);
            getUserConfig().setCurrentUser(updated);
            getUserConfig().saveConfig(true);
            closeNameEditor();
            setInfo();
            getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
            getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_NAME);
        }), ConnectionsManager.RequestFlagDoNotWaitFloodWait);
    }

    private void openBioEditor() {
        final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        if (full == null || bioEditor == null || bioSaving || nameSaving || !topView.isAttachedToWindow()) return;
        closeNameEditor();
        bioView.setVisibility(View.GONE);
        bioEditor.setVisibility(View.VISIBLE);
        bioEdit.setFilters(new InputFilter[] { new InputFilter.LengthFilter(getMessagesController().getAboutLimit()) });
        bioEdit.setText(full.about == null ? "" : full.about);
        bioEdit.setSelection(bioEdit.length());
        bioEdit.requestFocus();
        bioEdit.post(() -> {
            if (bioEditor.getVisibility() == View.VISIBLE && bioEdit.hasFocus()) AndroidUtilities.showKeyboard(bioEdit);
        });
    }

    private void closeBioEditor() {
        if (bioEditor == null || bioSaving || bioEditor.getVisibility() != View.VISIBLE) return;
        AndroidUtilities.hideKeyboard(bioEdit);
        bioEdit.clearFocus();
        bioEditor.setVisibility(View.GONE);
        setInfo();
    }

    private void saveBio() {
        if (bioSaving || bioEditor.getVisibility() != View.VISIBLE) return;
        final TLRPC.UserFull full = getMessagesController().getUserFull(getUserConfig().getClientUserId());
        if (full == null) return;
        final String value = bioEdit.getText().toString();
        if (TextUtils.equals(value, full.about == null ? "" : full.about)) {
            closeBioEditor();
            return;
        }
        TL_account.updateProfile req = new TL_account.updateProfile();
        req.flags = 4;
        req.about = value;
        bioSaving = true;
        bioEdit.setEnabled(false);
        bioSave.setEnabled(false);
        bioCancel.setEnabled(false);
        bioSave.setAlpha(.5f);
        getConnectionsManager().sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            bioSaving = false;
            if (bioEdit != null) {
                bioEdit.setEnabled(true);
                bioSave.setEnabled(true);
                bioCancel.setEnabled(true);
                bioSave.setAlpha(1f);
            }
            if (!(res instanceof TLRPC.User)) {
                showProfileUpdateError(err);
                return;
            }
            final TLRPC.UserFull latest = getMessagesController().getUserFull(getUserConfig().getClientUserId());
            if (latest != null) {
                latest.about = value;
                latest.flags = TextUtils.isEmpty(value) ? latest.flags & ~2 : latest.flags | 2;
                publishProfileUpdate(latest);
            }
            closeBioEditor();
        }), ConnectionsManager.RequestFlagDoNotWaitFloodWait);
    }

    private void publishProfileUpdate(TLRPC.UserFull full) {
        getMessagesStorage().updateUserInfo(full, false);
        setInfo();
        getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
        getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_NAME);
    }

    private void showProfileUpdateError(TLRPC.TL_error error) {
        if (getParentActivity() == null) return;
        if (error != null) BulletinFactory.showError(error);
        else BulletinFactory.of(this).createErrorBulletin(getString(R.string.UnknownError)).show();
    }

    private void openPersonalChannel() {
        if (personalChannelId == 0 || getMessagesController().getChat(personalChannelId) == null) return;
        Bundle args = new Bundle();
        args.putLong("chat_id", personalChannelId);
        presentFragment(new ChatActivity(args));
    }

    private void openChatAutomation() {
        presentSettingFragment(new ChatbotsActivity());
    }

    private void updateAutomationBot() {
        if (automationAvatar == null) return;
        final TL_account.connectedBots bots = BusinessChatbotController.getInstance(currentAccount).getValue();
        TLRPC.User bot = null;
        if (bots != null && bots.connected_bots != null) {
            for (TL_account.TL_connectedBot connected : bots.connected_bots) {
                bot = getMessagesController().getUser(connected.bot_id);
                if (bot != null) break;
            }
        }
        automationAvatar.setVisibility(bot == null ? View.GONE : View.VISIBLE);
        automationPlaceholder.setVisibility(bot == null ? View.VISIBLE : View.GONE);
        if (bot != null) {
            automationDrawable.setInfo(bot);
            automationAvatar.setForUserOrChat(bot, automationDrawable);
            final String username = UserObject.getPublicUsername(bot);
            setOptionalProfileDetail(automationUsername, TextUtils.isEmpty(username)
                    ? UserObject.getUserName(bot) : "@" + username);
            automationButton.setContentDescription(getString(R.string.EditProfileChatAutomation) + ", " + UserObject.getUserName(bot));
        } else {
            setOptionalProfileDetail(automationUsername, null);
            automationButton.setContentDescription(getString(R.string.EditProfileChatAutomation));
        }
    }

    // A horizontal gesture pans just the text; a tap still opens the native menu.
    private void enableCapsuleScrolling(TextView view) {
        view.setHorizontallyScrolling(true);
        view.setEllipsize(null);
        view.setOnTouchListener(new View.OnTouchListener() {
            private final int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
            private float downX, downY;
            private int startScroll;
            private boolean dragging;

            private int maxScroll() {
                android.text.Layout layout = view.getLayout();
                return layout == null || layout.getLineCount() == 0 ? 0 :
                        Math.max(0, (int) Math.ceil(layout.getLineWidth(0))
                                - view.getWidth() + view.getTotalPaddingLeft() + view.getTotalPaddingRight());
            }

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dragging = false;
                        downX = event.getX();
                        downY = event.getY();
                        startScroll = Math.min(view.getScrollX(), maxScroll());
                        break;
                    case MotionEvent.ACTION_MOVE:
                        final float dx = event.getX() - downX;
                        final float dy = event.getY() - downY;
                        if (!dragging && maxScroll() > 0 && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                            dragging = true;
                            view.getParent().requestDisallowInterceptTouchEvent(true);
                            MotionEvent cancel = MotionEvent.obtain(event);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            view.onTouchEvent(cancel);
                            cancel.recycle();
                            view.setPressed(false);
                        }
                        if (dragging) {
                            view.scrollTo(Math.max(0, Math.min(maxScroll(), startScroll - Math.round(dx))), 0);
                            return true;
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragging) {
                            dragging = false;
                            view.getParent().requestDisallowInterceptTouchEvent(false);
                            return true;
                        }
                        break;
                }
                return false;
            }
        });
        view.addOnLayoutChangeListener((v, l, t, right, bottom, oldL, oldT, oldRight, oldBottom) -> {
            android.text.Layout layout = view.getLayout();
            if (layout != null && layout.getLineCount() > 0) {
                final int max = Math.max(0, (int) Math.ceil(layout.getLineWidth(0))
                        - view.getWidth() + view.getTotalPaddingLeft() + view.getTotalPaddingRight());
                if (view.getScrollX() > max || view.getScrollX() < 0) {
                    view.scrollTo(Math.max(0, Math.min(max, view.getScrollX())), 0);
                }
            }
        });
    }

    // Measure both capsules at their natural width, then share only the overflow.
    // The optional third child (bot avatar) is pinned at the trailing edge.
    private static class ProfileCapsuleRow extends ViewGroup {
        private final boolean alignSecondRight, prioritizeSecond;

        ProfileCapsuleRow(Context context, boolean alignSecondRight, boolean prioritizeSecond) {
            super(context);
            this.alignSecondRight = alignSecondRight;
            this.prioritizeSecond = prioritizeSecond;
        }

        @Override
        protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
            return new ViewGroup.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        }

        private boolean visible(View child) {
            return child != null && child.getVisibility() != GONE;
        }

        private void measureCapsule(View child, int width, int heightSpec) {
            if (visible(child)) child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width), MeasureSpec.AT_MOST),
                    getChildMeasureSpec(heightSpec, 0, LayoutParams.WRAP_CONTENT));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            final int width = MeasureSpec.getSize(widthSpec);
            final View first = getChildAt(0), second = getChildAt(1), avatar = getChildAt(2);
            final boolean hasFirst = visible(first), hasSecond = visible(second), hasAvatar = visible(avatar);
            final int gap = dp(5);
            int room = width;
            if (hasAvatar) {
                final int avatarSize = Math.min(width, dp(40));
                avatar.measure(MeasureSpec.makeMeasureSpec(avatarSize, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(avatarSize, MeasureSpec.EXACTLY));
                room -= avatarSize + (hasFirst || hasSecond ? gap : 0);
            }
            if (hasFirst && hasSecond) room -= gap;
            room = Math.max(0, room);
            measureCapsule(first, room, heightSpec);
            measureCapsule(second, room, heightSpec);
            if (hasFirst && hasSecond && first.getMeasuredWidth() + second.getMeasuredWidth() > room) {
                if (prioritizeSecond) {
                    final int secondWidth = Math.min(second.getMeasuredWidth(), room / 2);
                    measureCapsule(second, secondWidth, heightSpec);
                    measureCapsule(first, room - second.getMeasuredWidth(), heightSpec);
                } else {
                    final int preferred = Math.min(first.getMeasuredWidth(), alignSecondRight ? room / 2 : room * 2 / 3);
                    final int firstWidth = Math.max(preferred, room - second.getMeasuredWidth());
                    measureCapsule(first, firstWidth, heightSpec);
                    measureCapsule(second, room - first.getMeasuredWidth(), heightSpec);
                }
            }
            int height = 0;
            for (int i = 0; i < getChildCount(); i++) {
                final View child = getChildAt(i);
                if (visible(child)) height = Math.max(height, child.getMeasuredHeight());
            }
            setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(height, heightSpec));
        }

        private void place(View child, int x, int height) {
            if (!visible(child)) return;
            final int top = (height - child.getMeasuredHeight()) / 2;
            child.layout(x, top, x + child.getMeasuredWidth(), top + child.getMeasuredHeight());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            final int width = r - l, height = b - t, gap = dp(5);
            final View first = getChildAt(0), second = getChildAt(1), avatar = getChildAt(2);
            int end = width;
            if (visible(avatar)) {
                end -= avatar.getMeasuredWidth();
                place(avatar, end, height);
                end -= gap;
            }
            place(first, 0, height);
            if (visible(second)) {
                final int x = alignSecondRight ? end - second.getMeasuredWidth()
                        : visible(first) ? first.getMeasuredWidth() + gap : 0;
                place(second, Math.max(0, x), height);
            }
        }
    }

    private TextView newProfileDetail(Context context) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        view.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private void setOptionalProfileDetail(TextView view, CharSequence value) {
        if (!TextUtils.equals(view.getText(), value)) {
            view.setText(value);
            view.scrollTo(0, 0);
        }
        final int visibility = TextUtils.isEmpty(value) ? View.GONE : View.VISIBLE;
        if (view.getVisibility() != visibility) view.setVisibility(visibility);
    }

    private void setEditableProfileDetail(TextView view, CharSequence value, int hint) {
        final boolean empty = TextUtils.isEmpty(value);
        setOptionalProfileDetail(view, empty ? "+ " + getString(hint) : value);
        final float alpha = empty ? .68f : 1f;
        if (view.getAlpha() != alpha) view.setAlpha(alpha);
    }

    public void setInfo() {
        setInfo(getUserConfig().getCurrentUser());
    }

    public void setInfo(TLRPC.User user) {
        if (avatarView == null || user == null) return;
        if (avatarUploadingRequest == -1) {
            avatarDrawable.setInfo(user);
            avatarView.setForUserOrChat(user, avatarDrawable);
        }
        if (!TextUtils.equals(titleView.getText(), UserObject.getUserName(user))) {
            titleView.setText(UserObject.getUserName(user));
            titleView.scrollTo(0, 0);
        }
        final String number = TextUtils.isEmpty(user.phone) ? "" : PhoneFormat.getInstance().format("+" + user.phone);
        final String username = UserObject.getPublicUsername(user);
        if (isProfilePhoneHidden() && !TextUtils.isEmpty(number)) {
            // Mask the actual digits before creating the spoiler: neither accessibility
            // nor an intermediate text layout contains the real phone number.
            SpannableString mask = new SpannableString(number.replaceAll("[0-9]", "•"));
            TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
            run.flags = TextStyleSpan.FLAG_STYLE_SPOILER;
            mask.setSpan(new TextStyleSpan(run), 0, mask.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            setOptionalProfileDetail(phoneView, mask);
            phoneView.setContentDescription(getString(R.string.PhoneNumber));
        } else {
            setOptionalProfileDetail(phoneView, number);
            phoneView.setContentDescription(null);
        }
        setEditableProfileDetail(usernameView, TextUtils.isEmpty(username) ? null : "@" + username, R.string.Username);
        updateAutomationBot();
        updateProfileHeaderAppearance(user);

        final TLRPC.UserFull full = getMessagesController().getUserFull(user.id);
        String birthdayText = null;
        if (full != null && full.birthday != null) {
            birthdayText = UserInfoActivity.birthdayString(full.birthday);
            if ((full.birthday.flags & 1) != 0) {
                java.util.Calendar now = java.util.Calendar.getInstance();
                int age = now.get(java.util.Calendar.YEAR) - full.birthday.year;
                int month = now.get(java.util.Calendar.MONTH) + 1;
                if (month < full.birthday.month || month == full.birthday.month && now.get(java.util.Calendar.DAY_OF_MONTH) < full.birthday.day) age--;
                if (age >= 0) birthdayText = LocaleController.formatPluralString("ProfileBirthdayValueYear", age, birthdayText);
            }
        }
        if (full != null) setEditableProfileDetail(birthdayView, birthdayText, R.string.ContactBirthday);
        else setOptionalProfileDetail(birthdayView, null);
        personalChannelId = full != null ? full.personal_channel_id : 0;
        final TLRPC.Chat channel = personalChannelId != 0 ? getMessagesController().getChat(personalChannelId) : null;
        personalChannelAvatar.setVisibility(channel == null ? View.GONE : View.VISIBLE);
        if (channel != null) {
            personalChannelDrawable.setInfo(channel);
            personalChannelAvatar.setForUserOrChat(channel, personalChannelDrawable);
            personalChannelAvatar.setContentDescription(channel.title);
        }
        if (personalChannelId == 0) requestedPersonalChannelId = 0;
        CharSequence channelText = null, countText = null;
        int channelCount = 0;
        if (channel != null) {
            final TLRPC.ChatFull channelFull = getMessagesController().getChatFull(personalChannelId);
            final int count = channelFull != null && (channelFull.flags & 1) != 0
                    ? channelFull.participants_count : channel.participants_count;
            channelCount = count;
            if (count > 0 || channelFull != null && (channelFull.flags & 1) != 0) {
                countText = java.text.NumberFormat.getIntegerInstance().format(count);
            }
            channelText = Emoji.replaceEmoji(channel.title, personalChannelView.getPaint().getFontMetricsInt(), false);
            if (requestedPersonalChannelId != personalChannelId) {
                requestedPersonalChannelId = personalChannelId;
                getMessagesController().loadFullChat(personalChannelId, classGuid, true);
            }
        }
        if (full != null) {
            if (personalChannelId != 0 && channelText == null) channelText = getString(R.string.Loading);
            setEditableProfileDetail(personalChannelView, channelText, R.string.EditProfileChannelTitle);
        } else {
            setOptionalProfileDetail(personalChannelView, null);
        }
        setOptionalProfileDetail(personalChannelCount, countText);
        personalChannelCount.setContentDescription(countText == null ? null : LocaleController.formatPluralString("Subscribers", channelCount));
        if (bioEditor.getVisibility() != View.VISIBLE) {
            if (full != null) {
                setEditableProfileDetail(bioView, !TextUtils.isEmpty(full.about)
                        ? Emoji.replaceEmoji(full.about, bioView.getPaint().getFontMetricsInt(), false) : null, R.string.UserBio);
            } else {
                setOptionalProfileDetail(bioView, null);
            }
        }

        versionView.setText(getVersionName());
    }


    private void updateProfileHeaderAppearance(TLRPC.User user) {
        if (topView == null || bioView == null) return;
        final TLRPC.EmojiStatus status = user == null || getMessagesController().isSuspiciousPeer(user.id)
                ? null : user.emoji_status;
        MessagesController.PeerColor color = MessagesController.PeerColor.fromCollectible(status);
        if (color == null && user != null && getMessagesController().profilePeerColors != null) {
            color = getMessagesController().profilePeerColors.getColor(UserObject.getProfileColorId(user));
        }
        final long pattern = status instanceof TLRPC.TL_emojiStatusCollectible
                ? ((TLRPC.TL_emojiStatusCollectible) status).pattern_document_id
                : user == null ? 0 : UserObject.getOnlyProfileEmojiId(user);
        hasPersonalHeader = color != null || pattern > 0;
        profileHeaderBaseColor = getThemedColor(Theme.key_windowBackgroundGray);
        profileHeaderTopColor = color != null ? color.getBgColor1(Theme.isCurrentThemeDark())
                : hasPersonalHeader ? getThemedColor(Theme.key_actionBarDefault) : profileHeaderBaseColor;
        profileHeaderCenterColor = color != null ? color.getBgColor2(Theme.isCurrentThemeDark()) : profileHeaderTopColor;
        final int patternColor = color != null && color.patternColor != 0 ? color.patternColor
                : PeerColorActivity.adaptProfileEmojiColor(profileHeaderTopColor);
        final boolean bright = AndroidUtilities.computePerceivedBrightness(profileHeaderCenterColor) > .65f;
        final int foreground = hasPersonalHeader ? (bright ? 0xff17212b : 0xffffffff)
                : getThemedColor(Theme.key_windowBackgroundWhiteBlackText);
        final int detail = hasPersonalHeader ? ColorUtils.blendARGB(foreground, profileHeaderCenterColor, .18f)
                : getThemedColor(Theme.key_windowBackgroundWhiteGrayText);
        final boolean lightCapsules = AndroidUtilities.computePerceivedBrightness(
                hasPersonalHeader ? profileHeaderCenterColor : profileHeaderBaseColor) < .35f;
        // Use the same profile-color recipe as ProfileActivity's large action buttons.
        final int nativeTint = color != null && color.patternColor != 0
                ? Theme.multAlpha(color.patternColor, .45f)
                : Theme.multAlpha(PeerColorActivity.adaptProfileEmojiColor(profileHeaderTopColor), .15f);
        if (hasPersonalHeader) {
            final int shaded = ColorUtils.compositeColors(nativeTint, profileHeaderCenterColor);
            profileCapsuleColor = AndroidUtilities.computePerceivedBrightness(shaded)
                    < AndroidUtilities.computePerceivedBrightness(profileHeaderCenterColor) ? nativeTint : 0x30000000;
            profileCapsulePressedColor = lightCapsules ? 0x30ffffff : 0x26000000;
        } else {
            profileCapsuleColor = lightCapsules ? 0x18ffffff : 0x14000000;
            profileCapsulePressedColor = lightCapsules ? 0x30ffffff : 0x26000000;
        }

        titleView.setTextColor(foreground);
        phoneView.setTextColor(detail);
        usernameView.setTextColor(detail);
        birthdayView.setTextColor(detail);
        personalChannelView.setTextColor(detail);
        personalChannelCount.setTextColor(detail);
        automationUsername.setTextColor(detail);
        bioView.setTextColor(detail);
        automationButton.setBackground(new RippleDrawable(ColorStateList.valueOf(profileCapsulePressedColor),
                Theme.createRoundRectDrawable(dp(20), profileCapsuleColor),
                Theme.createRoundRectDrawable(dp(20), 0xffffffff)));
        automationPlaceholder.invalidate();
        for (TextView field : new TextView[] { titleView, phoneView, usernameView, birthdayView, personalChannelView, personalChannelCount, automationUsername, bioView }) {
            final int fill = profileCapsuleColor;
            final int pressed = profileCapsulePressedColor;
            field.setBackground(new RippleDrawable(ColorStateList.valueOf(pressed),
                    Theme.createRoundRectDrawable(dp(12), fill),
                    Theme.createRoundRectDrawable(dp(12), 0xffffffff)));
            field.setPadding(dp(6), dp(2), dp(6), dp(2));
        }
        if (firstNameEdit != null) {
            for (EditText field : new EditText[] { firstNameEdit, lastNameEdit }) {
                field.setTextColor(foreground);
                field.setHintTextColor(detail);
                field.setBackground(Theme.createRoundRectDrawable(dp(12), profileCapsuleColor));
                field.setPadding(dp(8), dp(2), dp(8), dp(2));
            }
            nameSave.setTextColor(foreground);
            nameCancel.setTextColor(detail);
        }
        updateActionBarVisible();
        topView.setPattern(pattern, patternColor);
        topView.invalidate();
        if (listView != null) listView.invalidate();
    }

    private class SettingsProfileHeader extends LinearLayout {
        private final Paint profilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF patternAnchor = new RectF();
        private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable pattern =
                new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(this, false, dp(20),
                        AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW_STATIC);
        private long patternId;
        private int cachedWidth, cachedHeight, cachedEnd, cachedTop, cachedCenter, cachedBase;

        SettingsProfileHeader(Context context) {
            super(context);
            setWillNotDraw(false);
        }

        void setPattern(long id, int color) {
            id = Math.max(0, id);
            if (patternId != id) {
                patternId = id;
                pattern.set(id, false);
            }
            pattern.setColor(color);
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            pattern.attach();
        }

        @Override
        protected void onDetachedFromWindow() {
            pattern.detach();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!hasPersonalHeader || getWidth() <= 0 || getHeight() <= 0) return;
            final int w = getWidth(), h = getHeight();
            // Keep the entire profile, including the bio, in its own color.
            final int end = Math.max(1, h - getPaddingBottom());
            if (cachedWidth != w || cachedHeight != h || cachedEnd != end
                    || cachedTop != profileHeaderTopColor || cachedCenter != profileHeaderCenterColor
                    || cachedBase != profileHeaderBaseColor) {
                cachedWidth = w;
                cachedHeight = h;
                cachedEnd = end;
                cachedTop = profileHeaderTopColor;
                cachedCenter = profileHeaderCenterColor;
                cachedBase = profileHeaderBaseColor;
                profilePaint.setShader(new LinearGradient(0, 0, 0, Math.max(1, end),
                        new int[] { cachedTop, cachedCenter }, null, Shader.TileMode.CLAMP));
            }
            canvas.drawRect(0, 0, w, h, profilePaint);
            if (patternId > 0 && pattern.getDrawable() != null) {
                final float center = w / 2f, y = getPaddingTop() + dp(32);
                patternAnchor.set(center - dp(48), y - dp(48), center + dp(48), y + dp(48));
                StarGiftPatterns.drawProfileAnimatedPattern(canvas, pattern, w, end, 1f, patternAnchor, .8f);
            }
        }
    }

    private int lastNavigationBarColor;

    public void updateColors() {
        updateProfileHeaderAppearance(getUserConfig().getCurrentUser());
        bioEdit.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
        bioEdit.setHintTextColor(getThemedColor(Theme.key_windowBackgroundWhiteHintText));
        bioEdit.setBackground(Theme.createRoundRectDrawable(dp(12), getThemedColor(Theme.key_windowBackgroundWhite)));
        bioSave.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlueText));
        bioCancel.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        searchItem.updateColor();
        if (profileMenuItem != null) profileMenuItem.updateColor();
        updateActionBarVisible();

        final int navigationBarColor = getThemedColor(Theme.key_windowBackgroundWhite);
        if (navigationBar.getBackground() == null || navigationBarColor != lastNavigationBarColor) {
            lastNavigationBarColor = navigationBarColor;
            navigationBar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { Theme.multAlpha(navigationBarColor, 0.0f), navigationBarColor }));
        }

        listView.invalidate();
    }

    private void updateActionBarVisible() {
        if (listView == null || actionBarFadeView == null) return;
        final float factor;
        if (simpleActionBar.isSearchFieldVisible()) {
            factor = 1f;
        } else if (listView.getChildCount() == 0) {
            factor = 0f;
        } else {
            // Derive the fade from the actual header position, not a threshold
            // that starts a new animation whenever the scroll direction changes.
            final RecyclerView.ViewHolder header = listView.findViewHolderForAdapterPosition(0);
            final float bottom = header == null ? 0f : header.itemView.getY() + header.itemView.getHeight();
            factor = Math.max(0f, Math.min(1f, 1f - (bottom - simpleActionBar.getHeight()) / dp(48)));
        }
        // Start switching as soon as the profile moves toward the search controls.
        final RecyclerView.ViewHolder header = listView.findViewHolderForAdapterPosition(0);
        final float scrolled = simpleActionBar.isSearchFieldVisible() ? 1f
                : header == null ? (listView.getChildCount() == 0 ? 0f : 1f)
                : Math.max(0f, Math.min(1f, (listView.getPaddingTop() - header.itemView.getY()) / dp(28)));
        final float glass = hasPersonalHeader ? Math.max(factor, scrolled) : 1f;
        final float fade = hasPersonalHeader ? glass : factor;
        if (actionBarFadeView.getAlpha() != fade) actionBarFadeView.setAlpha(fade);
        final int detail = usernameView == null ? getThemedColor(Theme.key_windowBackgroundWhiteHintText) : usernameView.getCurrentTextColor();
        final int searchFill = ColorUtils.compositeColors(profileCapsuleColor, profileHeaderTopColor);
        simpleActionBar.setCenteredSearchProfileStyle(glass, searchFill, detail);
        if (profileMenuItem != null) {
            final int foreground = titleView == null ? getThemedColor(Theme.key_windowBackgroundWhiteBlackText) : titleView.getCurrentTextColor();
            profileMenuItem.setIconColor(ColorUtils.blendARGB(foreground, getThemedColor(Theme.key_windowBackgroundWhiteBlackText), glass));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        setInfo();
        BusinessChatbotController.getInstance(currentAccount).load(null);
        TLRPC.User self = getUserConfig().getCurrentUser();
        if (self != null && getMessagesController().getUserFull(self.id) == null) {
            getMessagesController().loadUserInfo(self, true, getClassGuid());
        }
        origramStatusVisible = true;
        OriGramSystemIconInstaller.addUpdateListener(origramStatusChanged);
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(false);
        }
        AndroidUtilities.cancelRunOnUIThread(origramStatusPoll);
        AndroidUtilities.runOnUIThread(origramStatusPoll);
    }

    @Override
    public void onPause() {
        stopOrigramStatus();
        super.onPause();
    }

    private UItem origramUpdateItem() {
        int state = OriGramSystemIconInstaller.getUpdateState(currentAccount);
        int title = R.string.OriGramUpdateCheck;
        int icon = R.drawable.msg_retry;
        int top = IconBackgroundColors.BLUE.top, bottom = IconBackgroundColors.BLUE.bottom;
        String subtitle = String.format(OriGramSystemIconInstaller.text(R.string.OriGramUpdateInstalledVersion), BuildVars.ORIGRAM_VERSION);
        switch (state) {
            case OriGramSystemIconInstaller.UPDATE_CURRENT:
                title = R.string.OriGramUpdateCurrent;
                icon = R.drawable.msg_check_s;
                top = IconBackgroundColors.GREEN.top;
                bottom = IconBackgroundColors.GREEN.bottom;
                break;
            case OriGramSystemIconInstaller.UPDATE_AVAILABLE:
                title = R.string.OriGramUpdateAvailable;
                icon = R.drawable.msg_download;
                subtitle = BuildVars.ORIGRAM_VERSION + " → " + OriGramSystemIconInstaller.getAvailableVersion(currentAccount);
                break;
            case OriGramSystemIconInstaller.UPDATE_CHECKING:
                title = R.string.OriGramUpdateChecking;
                break;
            case OriGramSystemIconInstaller.UPDATE_ERROR:
                title = R.string.OriGramUpdateStatusError;
                break;
        }
        return SettingCell.Factory.of(2801, top, bottom, icon, OriGramSystemIconInstaller.text(title), subtitle);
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

    private ArrayList<Integer> accountNumbers = new ArrayList<>();
    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (searchItem.isSearchFieldVisible2()) {
            items.add(UItem.asSpace(ActionBar.getCurrentActionBarHeight()));
            search.fillItems(items);
            return;
        }

        items.add(UItem.asCustomShadow(topView, LayoutHelper.WRAP_CONTENT));

        accountNumbers.clear();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated() && currentAccount != a) {
                accountNumbers.add(a);
            }
        }
        Collections.sort(accountNumbers, (o1, o2) -> {
            long l1 = UserConfig.getInstance(o1).loginTime;
            long l2 = UserConfig.getInstance(o2).loginTime;
            if (l1 > l2) {
                return 1;
            } else if (l1 < l2) {
                return -1;
            }
            return 0;
        });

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

        if (accountNumbers.size() > 0) {
            items.add(UItem.asHeader(getString(R.string.SettingsAccounts)));
            for (int i = 0; i < accountNumbers.size(); ++i) {
                items.add(AccountCell.Factory.of(i, accountNumbers.get(i)));
            }
            items.add(UItem.asShadow(null));
        }

        final boolean walletAbove = getConnectionsManager().getCurrentTime() - 1791538462 < 4 * 7 * 24 * 60 * 60;
        if (walletAbove && getMessagesController().config.walletAvailable.get()) {
            final GramWallet wallet = GramWallet.getInstance(currentAccount);
            items.add(SettingCell.Factory.of(25, 0, 0, Theme.isCurrentThemeDark() ? R.drawable.settings_wallet_dark : R.drawable.settings_wallet, TextCell.applyNewSpanTimed(getString(R.string.WalletAttachMoney), 1790679020), null, wallet.getBalance() > 0 ? GramWallet.formatGrams(wallet.getBalance()) : null));
            items.add(UItem.asShadow(null));
        }

        items.add(SettingCell.Factory.of(2, IconBackgroundColors.ORANGE.top, IconBackgroundColors.ORANGE.bottom, R.drawable.settings_chat, getString(R.string.SettingsChat), getString(R.string.SettingsChatInfo)));
        items.add(SettingCell.Factory.of(3, IconBackgroundColors.GREEN.top, IconBackgroundColors.GREEN.bottom, R.drawable.settings_privacy, getString(R.string.SettingsPrivacySecurity), getString(R.string.SettingsPrivacySecurityInfo)));
        items.add(SettingCell.Factory.of(8, IconBackgroundColors.CYAN.top, IconBackgroundColors.CYAN.bottom, R.drawable.settings_devices, getString(R.string.SettingsDevices), getString(R.string.SettingsDevicesInfo)));
        items.add(SettingCell.Factory.of(5, IconBackgroundColors.RED.top, IconBackgroundColors.RED.bottom, R.drawable.settings_sounds, getString(R.string.SettingsNotifications), getString(R.string.SettingsNotificationsInfo)));
        items.add(SettingCell.Factory.of(6, IconBackgroundColors.BLUE_DEEP.top, IconBackgroundColors.BLUE_DEEP.bottom, R.drawable.settings_data, getString(R.string.SettingsData), getString(R.string.SettingsDataInfo)));
        items.add(SettingCell.Factory.of(7, IconBackgroundColors.BLUE_ALT.top, IconBackgroundColors.BLUE_ALT.bottom, R.drawable.settings_folders, getString(R.string.SettingsFolders), getString(R.string.SettingsFoldersInfo)));
        items.add(SettingCell.Factory.of(9, IconBackgroundColors.ORANGE_DEEP.top, IconBackgroundColors.ORANGE_DEEP.bottom, R.drawable.settings_power, getString(R.string.SettingsPowerSaving), getString(R.string.SettingsPowerSavingInfo)));
        items.add(SettingCell.Factory.of(10, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom, R.drawable.settings_language, getString(R.string.SettingsLanguage), LocaleController.getCurrentLanguageName()));

        items.add(UItem.asShadow(null));
        if (!walletAbove && getMessagesController().config.walletAvailable.get()) {
            final GramWallet wallet = GramWallet.getInstance(currentAccount);
            items.add(SettingCell.Factory.of(25, 0, 0, Theme.isCurrentThemeDark() ? R.drawable.settings_wallet_dark : R.drawable.settings_wallet, TextCell.applyNewSpanTimed(getString(R.string.WalletAttachMoney), 1790679020), null, wallet.getBalance() > 0 ? GramWallet.formatGrams(wallet.getBalance()) : null));
            items.add(UItem.asShadow(null));
        }

        if (!getMessagesController().premiumFeaturesBlocked()) {
            items.add(SettingCell.Factory.of(11, 0xFFB659FF, 0xFF617CFF, R.drawable.settings_premium, getString(R.string.TelegramPremium)));
        }
        if (getMessagesController().starsPurchaseAvailable()) {
            StarsController c = StarsController.getInstance(currentAccount);
            long balance = c.getBalance().amount;
            items.add(SettingCell.Factory.of(12, 0xFFEFA612, 0xFFE77512, R.drawable.settings_stars, getString(R.string.TelegramStars), null, c.balanceAvailable() && balance > 0 ? StarsIntroActivity.formatStarsAmount(c.getBalance(), 0.85f, ' ') : ""));
        }
        final StarsController tonEarnings = StarsController.getTonInstance(currentAccount);
        final TL_stars.StarsAmount tonBalance = tonEarnings.getBalance();
        if (tonEarnings.balanceAvailable() && tonBalance.positive()) {
            items.add(SettingCell.Factory.of(13, 0xFF1BA4ED, 0xFF1488E1, R.drawable.filled_gram_earnings, getString(R.string.GramEarnings), null, StarsIntroActivity.formatStarsAmount(tonBalance, 0.85f, ' ')));
        }

        if (!getMessagesController().premiumFeaturesBlocked()) {
            items.add(SettingCell.Factory.of(15, 0xFFF45255, 0xFFDF3955, R.drawable.settings_business, getString(R.string.TelegramBusiness)));
        }
        if (items.get(items.size() - 1).viewType != UniversalAdapter.VIEW_TYPE_SHADOW)
            items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("OriGram"));
        items.add(origramUpdateItem());
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(getString(R.string.SettingsHelp)));
        items.add(SettingCell.Factory.of(17, IconBackgroundColors.ORANGE.top, IconBackgroundColors.ORANGE.bottom, R.drawable.settings_ask, getString(R.string.AskAQuestion)));
        items.add(SettingCell.Factory.of(18, IconBackgroundColors.BLUE_LIGHT.top, IconBackgroundColors.BLUE_LIGHT.bottom, R.drawable.settings_faq, getString(R.string.TelegramFAQ)));
        items.add(SettingCell.Factory.of(23, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom, R.drawable.settings_features, getString(R.string.TelegramFeatures)));
        items.add(SettingCell.Factory.of(19, IconBackgroundColors.GREEN.top, IconBackgroundColors.GREEN.bottom, R.drawable.settings_policy, getString(R.string.PrivacyPolicy)));

        if (SharedSettings.experimentalSettingsAllowed.get()) {
            items.add(UItem.asShadow(null));
            items.add(UItem.asHeader(getString(R.string.SettingsExperimental)));
            items.add(SettingCell.Factory.of(24, 0xFFF45255, 0xFFDF3955, 0, getString(R.string.RoundVideoSettings)));
            items.add(SettingCell.Factory.of(26, 0xFF55CA47, 0xFF27B434, 0, getString(R.string.AudioRecorderSettings)));
            items.add(SettingCell.Factory.of(27, 0xFF3D8BEB, 0xFF2A6FD9, 0, getString(R.string.HeaderSettings)));
        }

        items.add(UItem.asShadow(null));
        UItem logout = UItem.asButton(2802, R.drawable.msg_leave, getString(R.string.LogOut));
        logout.red = true;
        items.add(logout);
        items.add(UItem.asCustomShadow(versionView));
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
            case 2801:
                if (OriGramSystemIconInstaller.getUpdateState(currentAccount) == OriGramSystemIconInstaller.UPDATE_AVAILABLE) {
                    OriGramSystemIconInstaller.openAvailableUpdate(this, currentAccount, origramStatusChanged);
                } else {
                    OriGramSystemIconInstaller.refreshUpdateStatus(this, currentAccount, true);
                }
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

            case 17:
                showDialog(AlertsCreator.createSupportAlert(this, resourceProvider));
                break;
            case 18:
                Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.TelegramFaqUrl));
                break;
            case 19:
                Browser.openUrl(getParentActivity(), LocaleController.getString(R.string.PrivacyPolicyUrl));
                break;

            case 2802:
                LogoutActivity.showLogOutDialog(this);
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
                presentFragment(new RoundVideoSettingsActivity());
                break;
            }
            case 26: {
                presentFragment(new AudioRecorderSettingsActivity());
                break;
            }
            case 27: {
                presentFragment(new HeaderSettingsActivity());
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
        updateActionBarFadeHeight(systemInsets.top);
        BaseFragmentSimpleGlass.setListViewParams(listView, systemInsets.top, systemInsets.bottom, dp(12), additionNavigationBarHeight);
        listView.post(this::updateActionBarVisible);
        return WindowInsetsCompat.CONSUMED;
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
        if (nameEditor != null && nameEditor.getVisibility() == View.VISIBLE && !simpleActionBar.isSearchFieldVisible()) {
            if (invoked && !nameSaving) closeNameEditor();
            return false;
        }
        if (bioEditor != null && bioEditor.getVisibility() == View.VISIBLE && !simpleActionBar.isSearchFieldVisible()) {
            if (invoked && !bioSaving) closeBioEditor();
            return false;
        }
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
        // Search transitions are managed by SimpleActionBar.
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
