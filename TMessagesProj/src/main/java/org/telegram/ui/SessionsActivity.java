/*
 * This is the source code of Telegram for Android v. 5.x.x
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatSpannable;
import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.Components.OriGramSliderStyle;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramIllustratedHeading;
import org.telegram.ui.Components.OriGramPressMotion;
import org.telegram.ui.Components.RadialProgressView;
import android.net.Uri;
import android.os.Build;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.URLSpan;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SvgHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Business.BusinessChatbotController;
import org.telegram.ui.Business.ChatbotSheet;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.SessionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ColoredImageSpan;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.ui.Components.FlickerLoadingView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.URLSpanNoUnderline;
import org.telegram.ui.Components.UndoView;
import org.telegram.ui.Components.voip.CellFlickerDrawable;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;

public class SessionsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    public static final int TYPE_DEVICES = 0;
    public static final int TYPE_WEB_SESSIONS = 1;

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    private EmptyTextProgressView emptyView;
    private FlickerLoadingView globalFlickerLoadingView;

    private ArrayList<TLObject> sessions = new ArrayList<>();
    private ArrayList<TLObject> passwordSessions = new ArrayList<>();
    private ArrayList<TLGen_ConnectedBot> bots = new ArrayList<>();
    private TLGen_Authorization currentSession;
    private boolean loading;
    private boolean sessionsLoaded;

    // In-memory only, scoped to the logged-in user (not merely the account slot).
    // Settings already requests this same response for its device counter.
    private static final long AUTH_CACHE_MS = 60_000L;
    private static final android.util.SparseArray<AuthorizationSnapshot> AUTH_CACHE = new android.util.SparseArray<>();
    private static final class AuthorizationSnapshot {
        final long userId, loadedAt;
        final TLGen_account_Authorizations data;
        AuthorizationSnapshot(long userId, TLGen_account_Authorizations data) {
            this.userId = userId;
            this.data = data;
            loadedAt = android.os.SystemClock.elapsedRealtime();
        }
    }

    public static void rememberAuthorizations(int account, long userId, TLGen_account_Authorizations data) {
        if (userId != 0 && UserConfig.getInstance(account).getClientUserId() == userId) {
            AUTH_CACHE.put(account, new AuthorizationSnapshot(userId, data));
        }
    }

    private void invalidateAuthorizationCache() {
        if (currentType == TYPE_DEVICES) AUTH_CACHE.remove(currentAccount);
    }

    private void restoreAuthorizations() {
        if (currentType != TYPE_DEVICES) return;
        AuthorizationSnapshot snapshot = AUTH_CACHE.get(currentAccount);
        if (snapshot == null) return;
        if (snapshot.userId != getUserConfig().getClientUserId()
                || android.os.SystemClock.elapsedRealtime() - snapshot.loadedAt > AUTH_CACHE_MS) {
            AUTH_CACHE.remove(currentAccount);
            return;
        }
        applyAuthorizations(snapshot.data);
    }

    private void applyAuthorizations(TLGen_account_Authorizations data) {
        sessionsLoaded = true;
        currentSession = null;
        sessions.clear();
        passwordSessions.clear();
        for (TLGen_Authorization authorization : data.authorizations) {
            if ((authorization.flags & 1) != 0) currentSession = authorization;
            else if (authorization.password_pending) passwordSessions.add(authorization);
            else sessions.add(authorization);
        }
        ttlDays = data.authorization_ttl_days;
    }
    private UndoView undoView;
//    private RecyclerItemsEnterAnimator itemsEnterAnimator;
    private int ttlDays;

    private int currentType;

    private int currentSessionSectionRow;
    private int currentSessionRow;
    @Keep
    private int terminateAllSessionsRow;
    private int terminateAllSessionsDetailRow;
    private int passwordSessionsSectionRow;
    private int passwordSessionsStartRow;
    private int passwordSessionsEndRow;
    private int passwordSessionsDetailRow;
    private int otherSessionsSectionRow;
    private int otherSessionsStartRow;
    private int otherSessionsEndRow;
    private int botSessionsStartRow;
    private int botSessionsEndRow;
    private int otherSessionsTerminateDetail;
    private int noOtherSessionsRow;
    private int qrCodeRow;
    private int qrCodeDividerRow;
    private int qrCodeEndDividerRow;
    private int rowCount;
    private int ttlHeaderRow;
    @Keep
    private int ttlRow;
    private int ttlDivideRow;
    private int recentSessionRow = -1;

    private int repeatLoad = 0;

    private boolean highlightLinkDesktopDevice;
    private boolean fragmentOpened;
    private Delegate delegate;

    public SessionsActivity(int type) {
        currentType = type;
    }

    public SessionsActivity setHighlightLinkDesktopDevice() {
        this.highlightLinkDesktopDevice = true;
        return this;
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        restoreAuthorizations();
        updateRows();
        loadSessions(sessionsLoaded);
        if (currentType == 0) {
            BusinessChatbotController.getInstance(currentAccount).load(bots -> {
                if (bots == null) return;
                this.bots = bots.connected_bots;
                if (listAdapter != null) {
                    updateRows();
                    listAdapter.notifyDataSetChanged();
                }
            });
        }
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.newSessionReceived);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.newSessionReceived);
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        super.onTransitionAnimationEnd(isOpen, backward);

        if (isOpen && !backward) {
            fragmentOpened = true;
            for (int i = 0; i < listView.getChildCount(); i++) {
                View ch = listView.getChildAt(i);
                if (ch instanceof ScanQRCodeView) {
                    ((ScanQRCodeView) ch).buttonTextView.invalidate();
                    ch.invalidate();
                }
            }
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        globalFlickerLoadingView = new FlickerLoadingView(context);
        globalFlickerLoadingView.setIsSingleCell(true);

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        if (currentType == 0) {
            simpleActionBar.setTitle(getString(R.string.Devices));
        } else {
            simpleActionBar.setTitle(getString(R.string.WebSessionsTitle));
        }
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (onBackPressed(true)) finishFragment();
                }
            }
        });
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        listAdapter = new ListAdapter(context);

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;
        ThemeBind.backgroundColor(frameLayout, Theme.key_windowBackgroundGray);

        emptyView = new EmptyTextProgressView(context);
        emptyView.showProgress();

        listView = new RecyclerListView(context) {
            @Override
            protected boolean canHighlightChildAt(View child, float x, float y) {
                if (child instanceof SessionCard || child instanceof SessionActionRow || child instanceof SessionTtlRow || child instanceof RecentSessionControl || child instanceof ScanQRCodeView) return false;
                return super.canHighlightChildAt(child, x, y);
            }
            @Override
            protected void onChildPressed(View child, float x, float y, boolean pressed) {
                if (child instanceof SessionCard) {
                    ((SessionCard) child).surface.setPressed(pressed && child.isEnabled());
                } else if (child instanceof SessionActionRow) {
                    ((SessionActionRow) child).button.setPressed(pressed && child.isEnabled());
                } else {
                    super.onChildPressed(child, x, y, pressed);
                }
            }
            @Override
            public Integer getSelectorColor(int position) {
                if (position == terminateAllSessionsRow) {
                    return Theme.multAlpha(getThemedColor(Theme.key_text_RedRegular), .1f);
                }
                return getThemedColor(Theme.key_listSelector);
            }
        };
        // Loading/retry must not change the outline of a neighboring capsule.
        OriGramSettingsCapsules.install(listView, getResourceProvider(),
                type -> type != VIEW_TYPE_INFO && type != VIEW_TYPE_SESSION_STATUS);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return true;
            }
        });
        listView.setSectionsDrawBackground(true);
        listView.setVerticalScrollBarEnabled(false);
        listView.setEmptyView(emptyView);
        listView.setAnimateEmptyView(true, RecyclerListView.EMPTY_VIEW_ANIMATION_TYPE_ALPHA);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.CENTER));
        listView.setAdapter(listAdapter);
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setDurations(350);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);
        listView.setOnItemClickListener((view, position) -> {
            if (position == noOtherSessionsRow) {
                if (!loading && !sessionsLoaded) loadSessions(false);
                return;
            }
            if (position == recentSessionRow) return;
            if (position == ttlRow || position == qrCodeRow) {
                return; // the dropdown and QR capsule own their clicks
            } else if (position == terminateAllSessionsRow) {
                if (getParentActivity() == null) {
                    return;
                }
                if (bots != null && !bots.isEmpty()) {
                    SpannableStringBuilder chatbots = new SpannableStringBuilder();
                    for (final TLGen_ConnectedBot bot : bots) {
                        final TLGen_User botUser = MessagesController.getInstance(currentAccount).getUser(bot.bot_id);
                        if (botUser == null) continue;
                        final String username = UserObject.getPublicUsername(botUser);
                        if (!TextUtils.isEmpty(username)) {
                            if (chatbots.length() > 0) chatbots.append(", ");
                            SpannableStringBuilder link = new SpannableStringBuilder("@").append(username);
                            link.setSpan(new URLSpanNoUnderline("https://t.me/" + username), 0, link.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            chatbots.append(link);
                        } else {
                            chatbots.append(UserObject.getUserName(botUser));
                        }
                    }

                    AlertsCreator.showAlertWithCheckbox(
                        getContext(),
                        getString(R.string.AreYouSureSessionsTitle),
                        getString(R.string.AreYouSureSessions),
                        formatSpannable(R.string.AlsoTerminateChatbot, chatbots),
                        getString(R.string.Terminate),
                        alsoTerminate -> {
                            if (alsoTerminate != null && alsoTerminate && bots != null && !bots.isEmpty()) {
                                final TLMethod_account_updateConnectedBot req = new TLMethod_account_updateConnectedBot();
                                req.bot = MessagesController.getInstance(currentAccount).getInputUser(bots.get(0).bot_id);
                                req.deleted = true;
                                req.recipients = new TLGen_InputBusinessBotRecipients();
                                ConnectionsManager.getInstance(currentAccount).sendRequest(req, (res, err) -> {
                                    AndroidUtilities.runOnUIThread(() -> {
                                        BusinessChatbotController.getInstance(currentAccount).invalidate(true);
                                    });
                                });
                            }
                            ConnectionsManager.getInstance(currentAccount).sendRequest(new TLMethod_auth_resetAuthorizations(), (response, error) -> {
                                AndroidUtilities.runOnUIThread(() -> {
                                    if (getParentActivity() == null) {
                                        return;
                                    }
                                    if (error == null && TLGen_Bool.boolTrue.is(response)) {
                                        invalidateAuthorizationCache();
                                        BulletinFactory.of(SessionsActivity.this).createSimpleBulletin(R.raw.contact_check, getString(R.string.AllSessionsTerminated)).show();
                                        loadSessions(false);
                                    }
                                });

                                for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                                    UserConfig userConfig = UserConfig.getInstance(a);
                                    if (!userConfig.isClientActivated()) {
                                        continue;
                                    }
                                    userConfig.registeredForPush = false;
                                    userConfig.saveConfig(false);
                                    MessagesController.getInstance(a).registerForPush(SharedConfig.pushType, SharedConfig.pushString);
                                    ConnectionsManager.getInstance(a).setUserId(userConfig.getClientUserId());
                                }
                            });
                        },
                        resourceProvider
                    );
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                String buttonText;
                if (currentType == 0) {
                    builder.setMessage(getString(R.string.AreYouSureSessions));
                    builder.setTitle(getString(R.string.AreYouSureSessionsTitle));
                    buttonText = getString(R.string.Terminate);
                } else {
                    builder.setMessage(getString(R.string.AreYouSureWebSessions));
                    builder.setTitle(getString(R.string.TerminateWebSessionsTitle));
                    buttonText = getString(R.string.Disconnect);
                }
                builder.setPositiveButton(buttonText, (dialogInterface, i) -> {
                    if (currentType == 0) {
                        ConnectionsManager.getInstance(currentAccount).sendRequest(new TLMethod_auth_resetAuthorizations(), (response, error) -> {
                            AndroidUtilities.runOnUIThread(() -> {
                                if (getParentActivity() == null) {
                                    return;
                                }
                                if (error == null && TLGen_Bool.boolTrue.is(response)) {
                                    invalidateAuthorizationCache();
                                    BulletinFactory.of(SessionsActivity.this).createSimpleBulletin(R.raw.contact_check, getString(R.string.AllSessionsTerminated)).show();
                                    loadSessions(false);
                                }
                            });

                            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                                UserConfig userConfig = UserConfig.getInstance(a);
                                if (!userConfig.isClientActivated()) {
                                    continue;
                                }
                                userConfig.registeredForPush = false;
                                userConfig.saveConfig(false);
                                MessagesController.getInstance(a).registerForPush(SharedConfig.pushType, SharedConfig.pushString);
                                ConnectionsManager.getInstance(a).setUserId(userConfig.getClientUserId());
                            }
                        });
                    } else {
                        TLMethod_account_resetWebAuthorizations req = new TLMethod_account_resetWebAuthorizations();
                        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            if (getParentActivity() == null) {
                                return;
                            }
                            if (error == null && TLGen_Bool.boolTrue.is(response)) {
                                BulletinFactory.of(SessionsActivity.this).createSimpleBulletin(R.raw.contact_check, getString(R.string.AllWebSessionsTerminated)).show();
                            } else {
                                BulletinFactory.of(SessionsActivity.this).createSimpleBulletin(R.raw.error, getString(R.string.UnknownError)).show();
                            }
                            loadSessions(false);
                        }));
                    }
                });
                builder.setNegativeButton(getString(R.string.Cancel), null);
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            } else if (position >= botSessionsStartRow && position < botSessionsEndRow) {
                if (getParentActivity() == null) return;
                if (bots == null || bots.isEmpty()) return;
                final int index = position - botSessionsStartRow;
                final TLGen_ConnectedBot bot = bots.get(index);
                new ChatbotSheet(getContext(), bot, () -> {
                    bots.remove(index);
                    updateRows();
                    if (listAdapter != null) {
                        listAdapter.notifyDataSetChanged();
                    }
                }, resourceProvider).show();
            } else if (position >= otherSessionsStartRow && position < otherSessionsEndRow || position >= passwordSessionsStartRow && position < passwordSessionsEndRow || position == currentSessionRow) {
                if (getParentActivity() == null) {
                    return;
                }
                if (currentType == 0) {
                    final TLGen_Authorization authorization;
                    boolean isCurrentSession = false;
                    if (position == currentSessionRow) {
                        if (currentSession == null) return;
                        authorization = currentSession;
                        isCurrentSession = true;
                    } else if (position >= otherSessionsStartRow && position < otherSessionsEndRow) {
                        authorization = (TLGen_Authorization) sessions.get(position - otherSessionsStartRow);
                    } else {
                        authorization = (TLGen_Authorization) passwordSessions.get(position - passwordSessionsStartRow);
                    }
                    showSessionBottomSheet(authorization, isCurrentSession);
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                final boolean[] param = new boolean[1];
                String buttonText;
                if (currentType == 0) {
                    builder.setMessage(getString(R.string.TerminateSessionText));
                    builder.setTitle(getString(R.string.AreYouSureSessionTitle));
                    buttonText = getString(R.string.Terminate);
                } else {
                    final TLGen_WebAuthorization authorization = (TLGen_WebAuthorization) sessions.get(position - otherSessionsStartRow);

                    builder.setMessage(LocaleController.formatString("TerminateWebSessionText", R.string.TerminateWebSessionText, authorization.domain));
                    builder.setTitle(getString(R.string.TerminateWebSessionTitle));
                    buttonText = getString(R.string.Disconnect);

                    FrameLayout frameLayout1 = new FrameLayout(getParentActivity());

                    TLGen_User user = MessagesController.getInstance(currentAccount).getUser(authorization.bot_id);
                    String name;
                    if (user != null) {
                        name = UserObject.getFirstName(user);
                    } else {
                        name = "";
                    }

                    CheckBoxCell cell = new CheckBoxCell(getParentActivity(), 1);
                    cell.setBackgroundDrawable(Theme.getSelectorDrawable(false));
                    cell.setText(LocaleController.formatString("TerminateWebSessionStop", R.string.TerminateWebSessionStop, name), "", false, false);
                    cell.setPadding(LocaleController.isRTL ? AndroidUtilities.dp(16) : AndroidUtilities.dp(8), 0, LocaleController.isRTL ? AndroidUtilities.dp(8) : AndroidUtilities.dp(16), 0);
                    frameLayout1.addView(cell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP | Gravity.LEFT, 0, 0, 0, 0));
                    cell.setOnClickListener(v -> {
                        if (!v.isEnabled()) {
                            return;
                        }
                        CheckBoxCell cell1 = (CheckBoxCell) v;
                        param[0] = !param[0];
                        cell1.setChecked(param[0], true);
                    });
                    builder.setCustomViewOffset(16);
                    builder.setView(frameLayout1);
                }
                builder.setPositiveButton(buttonText, (dialogInterface, option) -> {
                    if (getParentActivity() == null) {
                        return;
                    }
                    final AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
                    progressDialog.setCanCancel(false);
                    progressDialog.show();

                    if (currentType == 0) {
                        final TLGen_Authorization authorization;
                        if (position >= otherSessionsStartRow && position < otherSessionsEndRow) {
                            authorization = (TLGen_Authorization) sessions.get(position - otherSessionsStartRow);
                        } else {
                            authorization = (TLGen_Authorization) passwordSessions.get(position - passwordSessionsStartRow);
                        }
                        TLMethod_account_resetAuthorization req = new TLMethod_account_resetAuthorization();
                        req.hash = authorization.hash;
                        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            try {
                                progressDialog.dismiss();
                            } catch (Exception e) {
                                FileLog.e(e);
                            }
                            if (error == null) {
                                invalidateAuthorizationCache();
                                sessions.remove(authorization);
                                passwordSessions.remove(authorization);
                                updateRows();
                                if (listAdapter != null) {
                                    listAdapter.notifyDataSetChanged();
                                }
                            }
                        }));
                    } else {
                        final TLGen_WebAuthorization authorization = (TLGen_WebAuthorization) sessions.get(position - otherSessionsStartRow);
                        TLMethod_account_resetWebAuthorization req = new TLMethod_account_resetWebAuthorization();
                        req.hash = authorization.hash;
                        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            try {
                                progressDialog.dismiss();
                            } catch (Exception e) {
                                FileLog.e(e);
                            }
                            if (error == null) {
                                invalidateAuthorizationCache();
                                sessions.remove(authorization);
                                updateRows();
                                if (listAdapter != null) {
                                    listAdapter.notifyDataSetChanged();
                                }
                            }
                        }));
                        if (param[0]) {
                            MessagesController.getInstance(currentAccount).blockPeer(authorization.bot_id);
                        }
                    }
                });
                builder.setNegativeButton(getString(R.string.Cancel), null);
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            }
        });

        if (currentType == 0) {
            undoView = new UndoView(context) {
                @Override
                public void hide(boolean apply, int animated) {
                    if (!apply && getCurrentInfoObject() != null) {
                        TLGen_Authorization authorization = (TLGen_Authorization) getCurrentInfoObject();
                        TLMethod_account_resetAuthorization req = new TLMethod_account_resetAuthorization();
                        req.hash = authorization.hash;
                        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            if (error == null) {
                                invalidateAuthorizationCache();
                                sessions.remove(authorization);
                                passwordSessions.remove(authorization);
                                updateRows();
                                if (listAdapter != null) {
                                    listAdapter.notifyDataSetChanged();
                                }
                                loadSessions(true);
                            }
                        }));
                    }
                    super.hide(apply, animated);
                }
            };
            frameLayout.addView(undoView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT, 8, 0, 8, 8));
        }

        updateRows();

        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    private void showSessionBottomSheet(TLGen_Authorization authorization, boolean isCurrentSession) {
        if (authorization == null) {
            return;
        }
        final SessionBottomSheet bottomSheet = new SessionBottomSheet(this, authorization, isCurrentSession, new SessionBottomSheet.Callback() {
            @Override
            public void onSessionTerminated(TLGen_Authorization authorization) {
                TLMethod_account_resetAuthorization req = new TLMethod_account_resetAuthorization();
                req.hash = authorization.hash;
                ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                    if (error == null) {
                        invalidateAuthorizationCache();
                        sessions.remove(authorization);
                        passwordSessions.remove(authorization);
                        updateRows();
                        if (listAdapter != null) {
                            listAdapter.notifyDataSetChanged();
                        }
                    }
                }));
            }
        });
        bottomSheet.show();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (undoView != null) {
            undoView.hide(true, 0);
        }
    }

    @Override
    public void onBecomeFullyHidden() {
        if (undoView != null) {
            undoView.hide(true, 0);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.newSessionReceived) {
            invalidateAuthorizationCache();
            loadSessions(true);
        }
    }

    private long[] snapshotRowIds() {
        if (listAdapter == null) return null;
        long[] ids = new long[rowCount];
        for (int i = 0; i < rowCount; i++) ids[i] = listAdapter.getItemId(i);
        return ids;
    }

    private void updateLoadedRows(long[] before) {
        updateRows();
        if (listAdapter == null) return;
        if (before == null) {
            listAdapter.notifyDataSetChanged();
            return;
        }
        final long[] after = snapshotRowIds();
        androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
            @Override public int getOldListSize() { return before.length; }
            @Override public int getNewListSize() { return after.length; }
            @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                return before[oldPosition] == after[newPosition];
            }
            @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                // Rebind session details and status; retained rows do not flash.
                return false;
            }
        }).dispatchUpdatesTo(listAdapter);
        if (listView != null) listView.invalidateItemDecorations();
    }

    public void loadSessions(boolean silent) {
        if (loading) {
            return;
        }
        loading = true;
        if (!sessionsLoaded) {
            updateRows();
            if (listAdapter != null) listAdapter.notifyDataSetChanged();
        } else if (listAdapter != null && noOtherSessionsRow >= 0) {
            listAdapter.notifyItemChanged(noOtherSessionsRow);
        }
        if (currentType == 0) {
            final long requestedUser = getUserConfig().getClientUserId();
            TLMethod_account_getAuthorizations req = new TLMethod_account_getAuthorizations();
            int reqId = ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                final long[] before = snapshotRowIds();
                loading = false;
                if (error == null && response instanceof TLGen_account_Authorizations) {
                    if (requestedUser == getUserConfig().getClientUserId()) {
                        TLGen_account_Authorizations res = (TLGen_account_Authorizations) response;
                        rememberAuthorizations(currentAccount, requestedUser, res);
                        applyAuthorizations(res);
                    }
                }
                updateLoadedRows(before);

                if (delegate != null) {
                    delegate.sessionsLoaded();
                }

                if (repeatLoad > 0) {
                    repeatLoad--;
                    if (repeatLoad > 0) {
                        AndroidUtilities.runOnUIThread(() -> loadSessions(silent), 2500);
                    }
                }
            }));
            ConnectionsManager.getInstance(currentAccount).bindRequestToGuid(reqId, classGuid);
        } else {
            TLMethod_account_getWebAuthorizations req = new TLMethod_account_getWebAuthorizations();
            int reqId = ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                final long[] before = snapshotRowIds();
                loading = false;
                if (error == null && response instanceof TLGen_account_WebAuthorizations) {
                    sessionsLoaded = true;
                    sessions.clear();
                    TLGen_account_WebAuthorizations res = (TLGen_account_WebAuthorizations) response;
                    MessagesController.getInstance(currentAccount).putUsers(res.users, false);
                    sessions.addAll(res.authorizations);
                }
                updateLoadedRows(before);

                if (delegate != null) {
                    delegate.sessionsLoaded();
                }

                if (repeatLoad > 0) {
                    repeatLoad--;
                    if (repeatLoad > 0) {
                        AndroidUtilities.runOnUIThread(() -> loadSessions(silent), 2500);
                    }
                }
            }));
            ConnectionsManager.getInstance(currentAccount).bindRequestToGuid(reqId, classGuid);
        }
    }

    private static TLGen_Authorization createLocalSession() {
        final TLGen_Authorization session = new TLGen_Authorization();
        session.flags = 1;
        session.current = true;
        session.platform = "Android";
        session.device_model = Build.MANUFACTURER + " " + Build.MODEL;
        session.system_version = "SDK " + Build.VERSION.SDK_INT;
        session.app_name = "OriGram";
        session.app_version = BuildVars.getSessionAppVersion();
        session.country = "";
        session.region = "";
        session.ip = "";
        return session;
    }

    private void updateRows() {
        rowCount = 0;
        currentSessionSectionRow = -1;
        currentSessionRow = -1;
        terminateAllSessionsRow = -1;
        terminateAllSessionsDetailRow = -1;
        passwordSessionsSectionRow = -1;
        passwordSessionsStartRow = -1;
        passwordSessionsEndRow = -1;
        passwordSessionsDetailRow = -1;
        otherSessionsSectionRow = -1;
        otherSessionsStartRow = -1;
        otherSessionsEndRow = -1;
        botSessionsStartRow = -1;
        botSessionsEndRow = -1;
        otherSessionsTerminateDetail = -1;
        noOtherSessionsRow = -1;
        qrCodeRow = -1;
        qrCodeDividerRow = -1;
        qrCodeEndDividerRow = -1;
        ttlHeaderRow = -1;
        ttlRow = -1;
        ttlDivideRow = -1;
        recentSessionRow = -1;

        final boolean showQr = currentType == TYPE_DEVICES && getMessagesController().config.qrLoginCamera.get();
        if (!sessionsLoaded) {
            if (currentType == TYPE_DEVICES) {
                currentSessionSectionRow = rowCount++;
                currentSessionRow = rowCount++;
            }
            if (currentType == TYPE_DEVICES) qrCodeDividerRow = rowCount++;
            if (showQr) {
                qrCodeRow = rowCount++;
                qrCodeEndDividerRow = rowCount++;
            }
            noOtherSessionsRow = rowCount++;
            return;
        }
        if (currentSession != null) {
            currentSessionSectionRow = rowCount++;
            currentSessionRow = rowCount++;
        }
        if (currentType == TYPE_DEVICES) qrCodeDividerRow = rowCount++;
        final boolean canTerminateAll = !passwordSessions.isEmpty() || !sessions.isEmpty();
        if (showQr) {
            qrCodeRow = rowCount++;
            if (!canTerminateAll) qrCodeEndDividerRow = rowCount++;
        }

        if (canTerminateAll) {
            terminateAllSessionsRow = rowCount++;
            terminateAllSessionsDetailRow = rowCount++;
            noOtherSessionsRow = -1;
        } else {
            terminateAllSessionsRow = -1;
            terminateAllSessionsDetailRow = -1;
            if ((currentType == 1 || currentSession != null) && (bots == null || bots.isEmpty())) {
                noOtherSessionsRow = rowCount++;
            } else {
                noOtherSessionsRow = -1;
            }
        }
        if (!passwordSessions.isEmpty()) {
            passwordSessionsSectionRow = rowCount++;
            passwordSessionsStartRow = rowCount;
            rowCount += passwordSessions.size();
            passwordSessionsEndRow = rowCount;
            passwordSessionsDetailRow = rowCount++;
        }
        if (!sessions.isEmpty()) {
            otherSessionsSectionRow = rowCount++;
            if (bots != null && !bots.isEmpty()) {
                botSessionsStartRow = rowCount;
                rowCount += bots.size();
                botSessionsEndRow = rowCount;
            }
            otherSessionsStartRow = rowCount;
            otherSessionsEndRow = rowCount + sessions.size();
            rowCount += sessions.size();
            otherSessionsTerminateDetail = rowCount++;
        } else if (bots != null && !bots.isEmpty()) {
            otherSessionsSectionRow = rowCount++;
            botSessionsStartRow = rowCount;
            rowCount += bots.size();
            botSessionsEndRow = rowCount;
            otherSessionsTerminateDetail = rowCount++;
        }

        if (ttlDays > 0) {
            ttlHeaderRow = rowCount++;
            ttlRow = rowCount++;
            ttlDivideRow = rowCount++;
        }
        if (currentType == TYPE_DEVICES) recentSessionRow = rowCount++;
    }

    private final int VIEW_TYPE_TEXT = 0;
    private final int VIEW_TYPE_INFO = 1;
    private final int VIEW_TYPE_HEADER = 2;
    private final int VIEW_TYPE_SESSION = 4;
    private final int VIEW_TYPE_SCANQR = 5;
    private final int VIEW_TYPE_SETTINGS = 6;
    private final int VIEW_TYPE_RECENT_SESSION = 7;
    private final int VIEW_TYPE_SESSION_STATUS = 8;

    private final class SessionStatusRow extends FrameLayout implements Theme.Colorable {
        final LinearLayout surface;
        final RadialProgressView progress;
        final TextView label;

        SessionStatusRow(Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, false);
            surface = new LinearLayout(context);
            surface.setOrientation(LinearLayout.HORIZONTAL);
            surface.setGravity(Gravity.CENTER);
            surface.setPadding(dp(12), dp(14), dp(12), dp(14));
            surface.setMinimumHeight(dp(56));
            progress = new RadialProgressView(context, getResourceProvider());
            progress.setSize(dp(24));
            progress.setStrokeWidth(2f);
            progress.setNoProgress(true);
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(28), dp(28));
            progressParams.rightMargin = dp(10);
            surface.addView(progress, progressParams);
            label = new TextView(context);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            label.setGravity(Gravity.CENTER);
            surface.addView(label, new LinearLayout.LayoutParams(-2, -2));
            addView(surface, new FrameLayout.LayoutParams(-1, -2));
            updateColors();
        }

        void bind() {
            boolean pending = loading;
            progress.setVisibility(pending ? View.VISIBLE : View.GONE);
            label.setText(getString(pending ? (currentType == TYPE_DEVICES ? R.string.OriGramLoadingDevices : R.string.OriGramLoadingWebSessions) : !sessionsLoaded ? R.string.OriGramSessionsLoadFailed : currentType == TYPE_DEVICES ? R.string.OriGramNoOtherDevices : R.string.OriGramNoWebSessions));
            updateColors();
        }

        @Override public void updateColors() {
            int base = OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider());
            surface.setBackground(!sessionsLoaded && !loading
                    ? Theme.createSimpleSelectorRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), base, getThemedColor(Theme.key_listSelector), 0xFF000000)
                    : Theme.createRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), base));
            label.setTextColor(getThemedColor(!sessionsLoaded && !loading ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_windowBackgroundWhiteGrayText));
            progress.setProgressColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        }

        @Override public void addColorKeys(HashSet<Integer> keys) {
            keys.add(Theme.key_windowBackgroundWhite);
            keys.add(Theme.key_dialogBackground);
            keys.add(Theme.key_windowBackgroundGray);
            keys.add(Theme.key_listSelector);
            keys.add(Theme.key_windowBackgroundWhiteBlueText);
            keys.add(Theme.key_windowBackgroundWhiteGrayText);
        }
    }

    private final class SessionCard extends FrameLayout implements Theme.Colorable {
        final OriGramPressMotion.Frame surface;
        final SessionCell cell;
        SessionCard(Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, false);
            surface = new OriGramPressMotion.Frame(context) {
                @Override protected boolean pressWholeSurface() { return true; }
            };
            cell = new SessionCell(context, currentType);
            surface.addView(cell, new FrameLayout.LayoutParams(-1, -2));
            addView(surface, new FrameLayout.LayoutParams(-1, -2));
            updateColors();
        }
        @Override public void updateColors() {
            int base = OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider());
            surface.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(OriGramSettingsCapsules.CONTROL_RADIUS_DP), base,
                    getThemedColor(Theme.key_listSelector), 0xFF000000));
        }
        @Override public void addColorKeys(HashSet<Integer> keys) {
            keys.add(Theme.key_windowBackgroundWhite);
            keys.add(Theme.key_dialogBackground);
            keys.add(Theme.key_windowBackgroundGray);
            keys.add(Theme.key_listSelector);
        }
    }

    private final class SessionActionRow extends FrameLayout {
        final OriGramActionButton button;
        SessionActionRow(Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, true);
            button = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.DESTRUCTIVE, "");
            button.setTypeface(AndroidUtilities.bold());
            button.setMaxLines(3);
            // RecyclerListView dispatches the existing confirmation logic.
            button.setClickable(false);
            button.setFocusable(false);
            addView(button, new FrameLayout.LayoutParams(-1, -2));
        }
        void bind() {
            button.setText(getString(currentType == 0 ? R.string.TerminateAllSessions : R.string.TerminateAllWebSessions));
            OriGramInlineLabelIcon.apply(button, R.drawable.msg_block2);
            button.updateColors();
        }
    }

    private int selectedTtlIndex() {
        return ttlDays <= 7 ? 0 : ttlDays <= 93 ? 1 : ttlDays <= 183 ? 2 : 3;
    }

    private final class SessionTtlRow extends FrameLayout {
        final OriGramDropdown dropdown;
        SessionTtlRow(Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, true);
            String[] labels = {LocaleController.formatPluralString("Weeks", 1),
                    LocaleController.formatPluralString("Months", 3),
                    LocaleController.formatPluralString("Months", 6),
                    LocaleController.formatPluralString("Years", 1)};
            int[] days = {7, 90, 183, 365};
            dropdown = new OriGramDropdown(context, getResourceProvider(), getString(R.string.IfInactiveFor),
                    labels, i -> selectedTtlIndex() == i, i -> {
                        if (i < 0 || i >= days.length || getParentActivity() == null) return;
                        int old = ttlDays;
                        int value = days[i];
                        if (old == value) return;
                        final TLMethod_account_setAuthorizationTTL req = new TLMethod_account_setAuthorizationTTL();
                        req.authorization_ttl_days = value;
                        invalidateAuthorizationCache();
                         ttlDays = value;
                        getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            if (error != null && ttlDays == value) {
                                ttlDays = old;
                                if (listAdapter != null && ttlRow >= 0) listAdapter.notifyItemChanged(ttlRow);
                            }
                        }));
                    }, false, null);
            dropdown.setLabelIcon(R.drawable.msg_stories_timer);
            addView(dropdown, new FrameLayout.LayoutParams(-1, -2));
        }
        void bind() {
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            dropdown.refresh();
            dropdown.updateColors();
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
            setHasStableIds(true);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            if (position == noOtherSessionsRow) return !loading && !sessionsLoaded;
            if (position == currentSessionRow && currentSession == null) return false;
            return position == qrCodeRow || position == recentSessionRow || position == terminateAllSessionsRow || position >= otherSessionsStartRow && position < otherSessionsEndRow || position >= botSessionsStartRow && position < botSessionsEndRow || position >= passwordSessionsStartRow && position < passwordSessionsEndRow || position == currentSessionRow || position == ttlRow;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_TYPE_TEXT:
                    view = new SessionActionRow(mContext);
                    break;
                case VIEW_TYPE_INFO:
                    view = new TextInfoPrivacyCell(mContext);
                    break;
                case VIEW_TYPE_HEADER:
                    OriGramIllustratedHeading heading = new OriGramIllustratedHeading(mContext, getResourceProvider());
                    heading.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                    view = heading;
                    break;
                case VIEW_TYPE_SCANQR:
                    view = new ScanQRCodeView(mContext);
                    break;
                case VIEW_TYPE_SETTINGS:
                    view = new SessionTtlRow(mContext);
                    break;
                case VIEW_TYPE_SESSION_STATUS:
                    view = new SessionStatusRow(mContext);
                    break;
                case VIEW_TYPE_RECENT_SESSION:
                    view = new RecentSessionControl(mContext);
                    break;
                case VIEW_TYPE_SESSION:
                default:
                    view = new SessionCard(mContext);
                    break;
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case VIEW_TYPE_SESSION_STATUS:
                    ((SessionStatusRow) holder.itemView).bind();
                    break;
                case VIEW_TYPE_RECENT_SESSION:
                    ((RecentSessionControl) holder.itemView).reload();
                    break;
                case VIEW_TYPE_TEXT:
                    ((SessionActionRow) holder.itemView).bind();
                    break;
                case VIEW_TYPE_INFO:
                    TextInfoPrivacyCell privacyCell = (TextInfoPrivacyCell) holder.itemView;
                    privacyCell.setFixedSize(0);
                    privacyCell.setTextGravity(Gravity.CENTER);
                    if (position == terminateAllSessionsDetailRow || position == otherSessionsTerminateDetail && currentType == 0) {
                        privacyCell.setText("");
                        privacyCell.setFixedSize(8);
                    } else if (position == otherSessionsTerminateDetail) {
                        privacyCell.setText(getString(R.string.TerminateWebSessionInfo));
                    } else if (position == passwordSessionsDetailRow) {
                        privacyCell.setText(getString(R.string.LoginAttemptsInfo));
                    } else if (position == qrCodeDividerRow || position == qrCodeEndDividerRow || position == ttlDivideRow) {
                        privacyCell.setText("");
                        privacyCell.setFixedSize(12);
                    }
                    break;
                case VIEW_TYPE_HEADER:
                    OriGramIllustratedHeading headerCell = (OriGramIllustratedHeading) holder.itemView;
                    headerCell.setIcon(position == currentSessionSectionRow ? R.drawable.menu_devices
                            : position == otherSessionsSectionRow && currentSessionSectionRow < 0 ? R.drawable.menu_devices : 0);
                    if (position == currentSessionSectionRow) {
                        headerCell.setText(getString(R.string.CurrentSession));
                    } else if (position == otherSessionsSectionRow) {
                        if (currentType == 0) {
                            headerCell.setText(getString(R.string.OtherSessions));
                        } else {
                            headerCell.setText(getString(R.string.OtherWebSessions));
                        }
                    } else if (position == passwordSessionsSectionRow) {
                        headerCell.setText(getString(R.string.LoginAttempts));
                    } else if (position == ttlHeaderRow) {
                        headerCell.setText(getString(R.string.TerminateOldSessionHeader));
                    }
                    break;
                case VIEW_TYPE_SCANQR:
                    OriGramSettingsCapsules.applyRowInsets(holder.itemView, 8,
                            terminateAllSessionsRow == position + 1 ? OriGramSettingsCapsules.ROW_HALF_GAP_DP : 8);
                    break;
                case VIEW_TYPE_SETTINGS:
                    ((SessionTtlRow) holder.itemView).bind();
                    break;
                case VIEW_TYPE_SESSION:
                default:
                    SessionCard card = (SessionCard) holder.itemView;
                    card.updateColors();
                    SessionCell sessionCell = card.cell;
                    if (position == currentSessionRow) {
                        sessionCell.setSession(currentSession != null ? currentSession : createLocalSession(), false);
                    } else if (position >= otherSessionsStartRow && position < otherSessionsEndRow) {
                        sessionCell.setSession(sessions.get(position - otherSessionsStartRow), false);
                    } else if (position >= botSessionsStartRow && position < botSessionsEndRow) {
                        final int index = position - botSessionsStartRow;
                        if (bots == null || index < 0 || index >= bots.size()) return;
                        final TLGen_ConnectedBot bot = bots.get(index);
                        sessionCell.setSession(bot, false);
                    } else if (position >= passwordSessionsStartRow && position < passwordSessionsEndRow) {
                        sessionCell.setSession(passwordSessions.get(position - passwordSessionsStartRow), false);
                    }
                    break;
            }
        }

        @Override
        public long getItemId(int position) {
            if (position == recentSessionRow) return Objects.hash(0, 14);
            if (position == terminateAllSessionsRow) {
                return Objects.hash(0, 0);
            } else if (position == terminateAllSessionsDetailRow) {
                return Objects.hash(0, 1);
            } else if (position == otherSessionsTerminateDetail) {
                return Objects.hash(0, 2);
            } else if (position == passwordSessionsDetailRow) {
                return Objects.hash(0, 3);
            } else if (position == qrCodeEndDividerRow) {
                return Objects.hash(0, 15);
            } else if (position == qrCodeDividerRow) {
                return Objects.hash(0, 4);
            } else if (position == ttlDivideRow) {
                return Objects.hash(0, 5);
            } else if (position == noOtherSessionsRow) {
                return Objects.hash(0, 6);
            } else if (position == currentSessionSectionRow) {
                return Objects.hash(0, 7);
            } else if (position == otherSessionsSectionRow) {
                return Objects.hash(0, 8);
            } else if (position == passwordSessionsSectionRow) {
                return Objects.hash(0, 9);
            } else if (position == ttlHeaderRow) {
                return Objects.hash(0, 10);
            } else if (position == currentSessionRow) {
                return Objects.hash(0, 11);
            } else if (position >= otherSessionsStartRow && position < otherSessionsEndRow) {
                TLObject session = sessions.get(position - otherSessionsStartRow);
                if (session instanceof TLGen_Authorization) {
                    return Objects.hash(1, ((TLGen_Authorization) session).hash);
                } else if (session instanceof TLGen_WebAuthorization) {
                    return Objects.hash(1, ((TLGen_WebAuthorization) session).hash);
                }
            } else if (position >= botSessionsStartRow && position < botSessionsEndRow) {
                TLGen_ConnectedBot bot = bots.get(position - botSessionsStartRow);
                return Objects.hash(3, bot.bot_id);
            } else if (position >= passwordSessionsStartRow && position < passwordSessionsEndRow) {
                TLObject session = passwordSessions.get(position - passwordSessionsStartRow);
                if (session instanceof TLGen_Authorization) {
                    return Objects.hash(2, ((TLGen_Authorization) session).hash);
                } else if (session instanceof TLGen_WebAuthorization) {
                    return Objects.hash(2, ((TLGen_WebAuthorization) session).hash);
                }
            } else if (position == qrCodeRow) {
                return Objects.hash(0, 12);
            } else if (position == ttlRow) {
                return Objects.hash(0, 13);
            }
            return Objects.hash(0, -1);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == noOtherSessionsRow) return VIEW_TYPE_SESSION_STATUS;
            if (position == recentSessionRow) return VIEW_TYPE_RECENT_SESSION;
            if (position == terminateAllSessionsRow) {
                return VIEW_TYPE_TEXT;
            } else if (position == terminateAllSessionsDetailRow || position == otherSessionsTerminateDetail || position == passwordSessionsDetailRow || position == qrCodeDividerRow || position == qrCodeEndDividerRow || position == ttlDivideRow) {
                return VIEW_TYPE_INFO;
            } else if (position == currentSessionSectionRow || position == otherSessionsSectionRow || position == passwordSessionsSectionRow || position == ttlHeaderRow) {
                return VIEW_TYPE_HEADER;
            } else if (position == currentSessionRow || position >= otherSessionsStartRow && position < otherSessionsEndRow || position >= botSessionsStartRow && position < botSessionsEndRow || position >= passwordSessionsStartRow && position < passwordSessionsEndRow) {
                return VIEW_TYPE_SESSION;
            } else if (position == qrCodeRow) {
                return VIEW_TYPE_SCANQR;
            } else if (position == ttlRow) {
                return VIEW_TYPE_SETTINGS;
            }
            return VIEW_TYPE_TEXT;
        }
    }

    // Global interface preference, shared by every account. This only changes
    // the recent-session counter, never the server's session expiration policy.
    private static final String RECENT_SESSION_PREF = "recent_session_seconds";
    private static final int[] RECENT_SESSION_STEPS = createRecentSessionSteps();

    private static int[] createRecentSessionSteps() {
        ArrayList<Integer> steps = new ArrayList<>();
        steps.add(0);
        for (int min = 1; min <= 10; min++) steps.add(min * 60);
        for (int min = 15; min <= 60; min += 5) steps.add(min * 60);
        for (int min = 90; min <= 360; min += 30) steps.add(min * 60);
        for (int hour = 7; hour <= 24; hour++) steps.add(hour * 3600);
        for (int day = 2; day <= 7; day++) steps.add(day * 86400);
        int[] values = new int[steps.size()];
        for (int i = 0; i < values.length; i++) values[i] = steps.get(i);
        return values;
    }

    private static android.content.SharedPreferences recentSessionPrefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_settings_appearance", Context.MODE_PRIVATE);
    }

    public static int getRecentSessionSeconds() {
        return Math.max(0, Math.min(7 * 86400, recentSessionPrefs().getInt(RECENT_SESSION_PREF, 86400)));
    }

    private static String recentSessionTitle() {
        return "ru".equals(OriGramSettingsStrings.language()) ? "Период недавней сессии" : "Recent session period";
    }

    private static String recentSessionLabel(int seconds) {
        if (seconds == 0) return OriGramSettingsStrings.ogText("auto_update_off");
        if ("ru".equals(OriGramSettingsStrings.language())) {
            // Use full words even when a downloaded language pack abbreviates
            // Telegram's ordinary duration labels.
            if (seconds == 7 * 86400) return "Неделя";
            if (seconds == 86400) return "Сутки";
            if (seconds >= 86400) return seconds / 86400 + " суток";
            int hours = seconds / 3600;
            int minutes = seconds % 3600 / 60;
            String h = hours == 0 ? "" : fullRussianDuration(hours, "час", "часа", "часов");
            String m = minutes == 0 ? "" : fullRussianDuration(minutes, "минута", "минуты", "минут");
            return h.isEmpty() ? m : m.isEmpty() ? h : h + " " + m;
        }
        if (seconds == 7 * 86400) return LocaleController.formatPluralString("Weeks", 1);
        if (seconds >= 86400) return LocaleController.formatPluralString("Days", seconds / 86400);
        if (seconds >= 3600) {
            String hours = LocaleController.formatPluralString("Hours", seconds / 3600);
            int minutes = seconds % 3600 / 60;
            return minutes == 0 ? hours : hours + " " + LocaleController.formatPluralString("Minutes", minutes);
        }
        return LocaleController.formatPluralString("Minutes", seconds / 60);
    }

    private static String fullRussianDuration(int count, String one, String few, String many) {
        int last = count % 10, lastTwo = count % 100;
        String unit = lastTwo >= 11 && lastTwo <= 14 ? many
            : last == 1 ? one : last >= 2 && last <= 4 ? few : many;
        return count + " " + unit;
    }

    private final class RecentSessionControl extends LinearLayout implements Theme.Colorable {
        private final org.telegram.ui.Components.OriGramCapsuleSlider slider;

        RecentSessionControl(Context context) {
            super(context);
            setOrientation(VERTICAL);
            OriGramSettingsCapsules.applyRowInsets(this, false);
            setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            slider = new org.telegram.ui.Components.OriGramCapsuleSlider(context, getResourceProvider(), recentSessionTitle(),
                    i -> recentSessionLabel(RECENT_SESSION_STEPS[i]),
                    i -> recentSessionPrefs().edit().putInt(RECENT_SESSION_PREF, RECENT_SESSION_STEPS[i]).apply(),
                    false, false);
            slider.setLabelIcon(R.drawable.msg_stories_timer);
            addView(slider, new LinearLayout.LayoutParams(-1, -2));
            reload();
        }

        void reload() {
            if (slider.isDragging()) return;
            int seconds = getRecentSessionSeconds();
            int nearest = 0;
            for (int i = 1; i < RECENT_SESSION_STEPS.length; i++) {
                if (Math.abs(RECENT_SESSION_STEPS[i] - seconds) < Math.abs(RECENT_SESSION_STEPS[nearest] - seconds)) nearest = i;
            }
            slider.setState(0, RECENT_SESSION_STEPS.length - 1, nearest);
            updateColors();
        }

        @Override public void updateColors() { if (slider != null) slider.updateColors(); }
        @Override public void addColorKeys(HashSet<Integer> colors) { if (slider != null) slider.addColorKeys(colors); }
    }

    private class ScanQRCodeView extends FrameLayout implements Theme.Colorable {
        final OriGramActionButton buttonTextView;
        final TextView textView;
        final CellFlickerDrawable flickerDrawable = new CellFlickerDrawable();

        public ScanQRCodeView(@NonNull Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, 8, 8);
            flickerDrawable.repeatEnabled = false;
            flickerDrawable.animationSpeedScale = 1.2f;
            LinearLayout content = new LinearLayout(context) {
                @Override protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    if (buttonTextView != null && flickerDrawable.progress <= 1f && highlightLinkDesktopDevice && fragmentOpened) {
                        canvas.save();
                        canvas.translate(buttonTextView.getX(), buttonTextView.getY());
                        AndroidUtilities.rectTmp.set(0, 0, buttonTextView.getWidth(), buttonTextView.getHeight());
                        flickerDrawable.setParentWidth(buttonTextView.getMeasuredWidth());
                        flickerDrawable.draw(canvas, AndroidUtilities.rectTmp, dp(16), null);
                        canvas.restore();
                        invalidate();
                    }
                }
            };
            content.setOrientation(LinearLayout.VERTICAL);
            addView(content, new FrameLayout.LayoutParams(-1, -2));
            buttonTextView = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, getString(R.string.LinkDesktopDevice));
            buttonTextView.setTypeface(AndroidUtilities.bold());
            OriGramInlineLabelIcon.apply(buttonTextView, R.drawable.msg_qrcode);
            buttonTextView.setOnClickListener(v -> {
                if (getParentActivity() == null) return;
                if (Build.VERSION.SDK_INT >= 23 && getParentActivity().checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    getParentActivity().requestPermissions(new String[]{Manifest.permission.CAMERA}, ActionIntroActivity.CAMERA_PERMISSION_REQUEST_CODE);
                    return;
                }
                openCameraScanActivity();
            });
            textView = new LinkSpanDrawable.LinksTextView(context);
            textView.setGravity(Gravity.CENTER);
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            ThemeBind.textColor(textView, Theme.key_windowBackgroundWhiteGrayText);
            ThemeBind.linkTextColor(textView, Theme.key_windowBackgroundWhiteLinkText);
            ThemeBind.highlightColor(textView, Theme.key_windowBackgroundWhiteLinkSelection);
            textView.setPadding(dp(8), dp(2), dp(8), dp(6));
            content.addView(textView, new LinearLayout.LayoutParams(-1, -2));
            content.addView(buttonTextView, new LinearLayout.LayoutParams(-1, -2));
            String text = getString(R.string.AuthAnotherClientInfo4);
            SpannableStringBuilder spanned = new SpannableStringBuilder(text);
            int index1 = text.indexOf('*');
            int index2 = text.indexOf('*', index1 + 1);

            if (index1 != -1 && index2 != -1 && index1 != index2) {
                textView.setMovementMethod(new AndroidUtilities.LinkMovementMethodMy());
                spanned.replace(index2, index2 + 1, "");
                spanned.replace(index1, index1 + 1, "");
                spanned.setSpan(new URLSpanNoUnderline(getString(R.string.AuthAnotherClientDownloadClientUrl)), index1, index2 - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            text = spanned.toString();
            index1 = text.indexOf('*');
            index2 = text.indexOf('*', index1 + 1);

            if (index1 != -1 && index2 != -1 && index1 != index2) {
                textView.setMovementMethod(new AndroidUtilities.LinkMovementMethodMy());
                spanned.replace(index2, index2 + 1, "");
                spanned.replace(index1, index1 + 1, "");
                spanned.setSpan(new URLSpanNoUnderline(getString(R.string.AuthAnotherWebClientUrl)), index1, index2 - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            textView.setText(spanned);
        }

        @Override public void updateColors() { buttonTextView.updateColors(); invalidate(); }
        @Override public void addColorKeys(HashSet<Integer> keys) { buttonTextView.addColorKeys(keys); }
    }

    private void openCameraScanActivity() {
        CameraScanActivity.showAsSheet(SessionsActivity.this, false, CameraScanActivity.TYPE_QR_LOGIN, new CameraScanActivity.CameraScanActivityDelegate() {

            private TLObject response = null;
            private TLRPC.TL_error error = null;

            @Override
            public void didFindQr(String link) {
                if (response instanceof TLGen_Authorization) {
                    TLGen_Authorization authorization = (TLGen_Authorization) response;
                    invalidateAuthorizationCache();
                    if (((TLGen_Authorization) response).password_pending) {
                        passwordSessions.add(0, authorization);
                        repeatLoad = 4;
                        loadSessions(false);
                    } else {
                        sessions.add(0, authorization);
                    }
                    updateRows();
                    listAdapter.notifyDataSetChanged();
                    undoView.showWithAction(0, UndoView.ACTION_QR_SESSION_ACCEPTED, response);
                } else if (error != null) {
                    AndroidUtilities.runOnUIThread(() -> {
                        final String text;
                        if (error.text != null && error.text.equals("AUTH_TOKEN_EXCEPTION")) {
                            text = getString(R.string.AccountAlreadyLoggedIn);
                        } else {
                            text = getString(R.string.ErrorOccurred) + "\n" + error.text;
                        }
                        AlertsCreator.showSimpleAlert(SessionsActivity.this, getString(R.string.AuthAnotherClient), text);
                    });
                }
            }

            @Override
            public boolean processQr(String link, Runnable onLoadEnd) {
                this.response = null;
                this.error = null;
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        String code = link.substring("tg://login?token=".length());
                        code = code.replaceAll("\\/", "_");
                        code = code.replaceAll("\\+", "-");
                        byte[] token = Base64.decode(code, Base64.URL_SAFE);
                        TLMethod_auth_acceptLoginToken req = new TLMethod_auth_acceptLoginToken();
                        req.token = token;
                        getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                            this.response = response;
                            this.error = error;
                            onLoadEnd.run();
                        }));
                    } catch (Exception e) {
                        FileLog.e("Failed to pass qr code auth", e);
                        AndroidUtilities.runOnUIThread(() -> {
                            AlertsCreator.showSimpleAlert(SessionsActivity.this, getString(R.string.AuthAnotherClient), getString(R.string.ErrorOccurred));
                        });
                        onLoadEnd.run();
                    }
                }, 750);
                return true;
            }
        });
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        // Session cards own their themed rounded surfaces.

//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));



        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_PROGRESSBAR, null, null, null, null, Theme.key_progressCircle));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_TEXTCOLOR | ThemeDescription.FLAG_CHECKTAG, new Class[]{TextSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_text_RedRegular));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_TEXTCOLOR | ThemeDescription.FLAG_CHECKTAG, new Class[]{TextSettingsCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueText4));



        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{SessionCell.class}, new String[]{"onlineTextView"}, null, null, null, Theme.key_windowBackgroundWhiteValueText));

        themeDescriptions.add(new ThemeDescription(undoView, 0, new Class[]{UndoView.class}, new String[]{"undoImageView"}, null, null, null, Theme.key_text_RedRegular));

        return themeDescriptions;
    }

    @Override
    public void onRequestPermissionsResultFragment(int requestCode, String[] permissions, int[] grantResults) {
        if (getParentActivity() == null) {
            return;
        }
        if (requestCode == ActionIntroActivity.CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCameraScanActivity();
            } else {
                new AlertDialog.Builder(getParentActivity())
                        .setMessage(AndroidUtilities.replaceTags(getString(R.string.QRCodePermissionNoCameraWithHint)))
                        .setPositiveButton(getString(R.string.PermissionOpenSettings), (dialogInterface, i) -> {
                            try {
                                Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                intent.setData(Uri.parse("package:" + ApplicationLoader.applicationContext.getPackageName()));
                                getParentActivity().startActivity(intent);
                            } catch (Exception e) {
                                FileLog.e(e);
                            }
                        })
                        .setNegativeButton(getString(R.string.ContactsPermissionAlertNotNow), null)
                        .setTopAnimation(R.raw.permission_request_camera, 72, false, Theme.getColor(Theme.key_dialogTopBackground)).setTopBackgroundColorKey(Theme.key_dialogTopBackground, null)
                        .show();
            }
        }
    }

    public int getSessionsCount() {
        if (sessions.size() == 0 && loading) {
            return 0;
        }
        return sessions.size() + (currentType == TYPE_DEVICES ? 1 : 0);
    }

    public void setDelegate(Delegate delegate) {
        this.delegate = delegate;
    }

    public interface Delegate {
        void sessionsLoaded();
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        if (undoView != null) {
            undoView.setTranslationY(-bottom);
        }
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_undo_infoColor);
        keys.add(Theme.key_text_RedRegular);
        keys.add(Theme.key_undo_background);
        keys.add(Theme.key_windowBackgroundWhiteGrayText3);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_windowBackgroundGrayShadow);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
