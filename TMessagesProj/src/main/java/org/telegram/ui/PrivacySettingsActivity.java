/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.DynamicDrawableSpan;
import android.text.style.ImageSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Keep;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.PremiumGradient;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.blur3.BlurredBackgroundWithFadeDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;
import org.telegram.ui.bots.BotBiometry;
import org.telegram.ui.bots.BotBiometrySettings;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;
import java.util.HashSet;

public class PrivacySettingsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    private AlertDialog progressDialog;
    @SuppressWarnings("FieldCanBeLocal")
    private LinearLayoutManager layoutManager;

    private TLGen_account_Password currentPassword;
    public ArrayList<TLGen_Passkey> currentPasskeys;

    private int privacySectionRow;
    @Keep
    private int phoneNumberRow;
    @Keep
    private int lastSeenRow;
    @Keep
    private int profilePhotoRow;
    @Keep
    private int bioRow;
    @Keep
    private int musicRow;
    @Keep
    private int giftsRow;
    @Keep
    private int birthdayRow;
    @Keep
    private int forwardsRow;
    @Keep
    private int callsRow;
    @Keep
    private int voicesRow;
    @Keep
    private int noncontactsRow;
    @Keep
    private int emailLoginRow;
    private int privacyShadowRow;
    private int groupsRow;
    private int groupsDetailRow;
    private int securitySectionRow;
    private int controlSectionRow, loginSpacerRow, controlSpacerRow;
    @Keep
    private int passwordRow;
    @Keep
    private int passcodeRow;
    @Keep
    private int autoDeleteMesages;
    @Keep
    private int passkeysRow;
    private int newChatsHeaderRow;
    @Keep
    private int newChatsRow;
    private int newChatsSectionRow;
    private int advancedSectionRow;
    @Keep
    private int deleteAccountRow;
    private int deleteAccountDetailRow;
    private int botsSectionRow;
    private int passportRow;
    @Keep
    private int paymentsClearRow;
    @Keep
    private int webSessionsRow;
    private int botsBiometryRow;
    private int botsDetailRow;
    private int botsAndWebsitesShadowRow;
    private int contactsSectionRow;
    @Keep
    private int contactsDeleteRow;
    @Keep
    private int contactsSuggestRow;
    @Keep
    private int contactsSyncRow;
    private int contactsDetailRow;
    private int secretSectionRow;
    @Keep
    private int secretMapRow;
    @Keep
    private int secretWebpageRow;
    private int secretDetailRow;
    private int sensitiveContentRow = -1;
    private int sensitiveContentShadowRow = -1;
    private boolean highlightSensitiveContent;

    public PrivacySettingsActivity highlightSensitiveRow() {
        highlightSensitiveContent = true;
        return this;
    }

    private void refreshSensitiveContent() {
        updateRows();
        if (highlightSensitiveContent && sensitiveContentRow >= 0 && listView != null) {
            highlightSensitiveContent = false;
            listView.scrollToPosition(sensitiveContentRow);
            AndroidUtilities.runOnUIThread(() -> {
                if (listView != null && sensitiveContentRow >= 0) listView.highlightRow(() -> sensitiveContentRow);
            }, 200);
        }
    }
    private int rowCount;

    private final ArrayList<BotBiometry.Bot> biometryBots = new ArrayList<>();

    private boolean deleteAccountUpdate;
    private boolean secretMapUpdate;
    private boolean currentSync;
    private boolean newSync;
    private boolean currentSuggest;
    private boolean newSuggest;
    private boolean archiveChats;
    private boolean noncontactsValue;
    private boolean feeValue;

    private SessionsActivity webSessionsActivityPreload;

    private boolean privacyRefreshPosted;
    private final Runnable privacyRefresh = () -> {
        privacyRefreshPosted = false;
        if (!isFinished && listAdapter != null) {
            // Privacy-rule responses arrive independently. Update their
            // existing rows together instead of rebinding the entire screen.
            int end = privacyShadowRow;
            if (phoneNumberRow >= 0 && end > phoneNumberRow)
                listAdapter.notifyItemRangeChanged(phoneNumberRow, end - phoneNumberRow);
            if (deleteAccountRow >= 0) listAdapter.notifyItemChanged(deleteAccountRow);
            if (newChatsRow >= 0) listAdapter.notifyItemChanged(newChatsRow);
        }
    };

    private void schedulePrivacyRefresh() {
        if (listAdapter == null || privacyRefreshPosted || isFinished) return;
        privacyRefreshPosted = true;
        AndroidUtilities.runOnUIThread(privacyRefresh, 16);
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        getContactsController().loadPrivacySettings();
        currentSync = newSync = getUserConfig().syncContacts;
        currentSuggest = newSuggest = getUserConfig().suggestContacts;
        TLGen_GlobalPrivacySettings privacySettings = getContactsController().getGlobalPrivacySettings();
        if (privacySettings != null) {
            archiveChats = privacySettings.archive_and_mute_new_noncontact_peers;
            noncontactsValue = privacySettings.new_noncontact_peers_require_premium;
            feeValue = (privacySettings.flags & 32) != 0;
        }

        updateRows();
        loadPasswordSettings();
        if (Build.VERSION.SDK_INT >= 28 && BuildVars.SUPPORTS_PASSKEYS) loadPasskeys();

        getNotificationCenter().addWeakObserver(this, NotificationCenter.privacyRulesUpdated);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.didSetOrRemoveTwoStepPassword);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.didUpdateGlobalAutoDeleteTimer);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.contentSettingsLoaded);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.appConfigUpdated);
        if (getMessagesController().getContentSettings() == null) {
            getMessagesController().getContentSettings(settings -> refreshSensitiveContent());
        }

        getUserConfig().loadGlobalTTl();

        webSessionsActivityPreload = new SessionsActivity(SessionsActivity.TYPE_WEB_SESSIONS);
        webSessionsActivityPreload.setDelegate(() -> {
            if (isFinished || listAdapter == null) return;
            boolean hasSessions = webSessionsActivityPreload.getSessionsCount() > 0;
            if ((webSessionsRow >= 0) != hasSessions) updateRows();
        });
        webSessionsActivityPreload.loadSessions(false);

        return true;
    }

    @Override
    public void onFragmentDestroy() {
        AndroidUtilities.cancelRunOnUIThread(privacyRefresh);
        privacyRefreshPosted = false;
        super.onFragmentDestroy();
        getNotificationCenter().removeObserver(this, NotificationCenter.privacyRulesUpdated);
        getNotificationCenter().removeObserver(this, NotificationCenter.didSetOrRemoveTwoStepPassword);
        getNotificationCenter().removeObserver(this, NotificationCenter.didUpdateGlobalAutoDeleteTimer);
        getNotificationCenter().removeObserver(this, NotificationCenter.contentSettingsLoaded);
        getNotificationCenter().removeObserver(this, NotificationCenter.appConfigUpdated);
        boolean save = false;
        if (currentSync != newSync) {
            getUserConfig().syncContacts = newSync;
            save = true;
            if (newSync && ContactsController.hasContactsPermission()) {
                getContactsController().forceImportContacts();
                if (getParentActivity() != null) {
                    Toast.makeText(getParentActivity(), getString("SyncContactsAdded", R.string.SyncContactsAdded), Toast.LENGTH_SHORT).show();
                }
            }
        }
        if (newSuggest != currentSuggest) {
            if (!newSuggest) {
                getMediaDataController().clearTopPeers();
            }
            getUserConfig().suggestContacts = newSuggest;
            save = true;
            TLMethod_contacts_toggleTopPeers req = new TLMethod_contacts_toggleTopPeers();
            req.enabled = newSuggest;
            getConnectionsManager().sendRequest(req, (response, error) -> {

            });
        }
        TLGen_GlobalPrivacySettings globalPrivacySettings = getContactsController().getGlobalPrivacySettings();
        if (globalPrivacySettings != null && globalPrivacySettings.archive_and_mute_new_noncontact_peers != archiveChats) {
            globalPrivacySettings.archive_and_mute_new_noncontact_peers = archiveChats;
            save = true;
            TLMethod_account_setGlobalPrivacySettings req = new TLMethod_account_setGlobalPrivacySettings();
            req.settings = getContactsController().getGlobalPrivacySettings();
            if (req.settings == null) {
                req.settings = new TLGen_GlobalPrivacySettings_globalPrivacySettings();
            }
            req.settings.archive_and_mute_new_noncontact_peers = archiveChats;
            getConnectionsManager().sendRequest(req, (response, error) -> {

            });
        }
        if (save) {
            getUserConfig().saveConfig(false);
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.PrivacySettings));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) {
                    finishFragment();
                }
            }
        });
        if (parentLayout != null && parentLayout.isRightLayout()) {
            simpleActionBar.setBackButtonImage(R.drawable.ic_ab_close);
        }

        listAdapter = new ListAdapter(context);

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new RecyclerListView(context) {
            @Override protected boolean canHighlightChildAt(View child, float x, float y) {
                if (child instanceof PrivacyActionRow || child instanceof PrivacyToggleRow || child instanceof PrivacyDropdownRow) return false;
                return super.canHighlightChildAt(child, x, y);
            }
            @Override protected void onChildPressed(View child, float x, float y, boolean pressed) {
                if (child instanceof PrivacyActionRow) {
                    OriGramActionButton button = ((PrivacyActionRow) child).button;
                    if (button != null) button.setPressed(pressed && child.isEnabled());
                } else if (child instanceof PrivacyToggleRow) {
                    ((PrivacyToggleRow) child).button.setPressed(pressed && child.isEnabled());
                } else {
                    super.onChildPressed(child, x, y, pressed);
                }
            }
        };
        OriGramSettingsCapsules.install(listView, getResourceProvider(), type -> type != 1 && type != 4);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        });
        listView.setVerticalScrollBarEnabled(false);
        listView.setLayoutAnimation(null);
        listView.setItemAnimator(null);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setAdapter(listAdapter);
        listView.setOnItemClickListener((view, position) -> {
            if (!view.isEnabled()) {
                return;
            }
            if (position == sensitiveContentRow) {
                if (!getMessagesController().showSensitiveContent()) {
                    showDialog(new AlertDialog.Builder(context, getResourceProvider())
                        .setTitle(getString(R.string.ConfirmSensitiveContentTitle))
                        .setMessage(getString(R.string.ConfirmSensitiveContentText))
                        .setPositiveButton(getString(R.string.Confirm), (di, w) -> {
                            ThemeActivity.verifyAge(getContext(), currentAccount, passed -> {
                                if (passed) {
                                    getMessagesController().setContentSettings(true);
                                    refreshSensitiveContent();
                                } else {
                                    BulletinFactory.of(this).createSimpleBulletin(R.raw.error,
                                        getString(R.string.AgeVerificationFailedTitle), getString(R.string.AgeVerificationFailedText)).show();
                                }
                            }, getResourceProvider());
                        })
                        .setNegativeButton(getString(R.string.Cancel), null).create());
                } else {
                    getMessagesController().setContentSettings(false);
                    refreshSensitiveContent();
                }
            } else if (position == autoDeleteMesages) {
                if (getUserConfig().getGlobalTTl() >= 0) {
                    AutoDeleteMessagesActivity.showPanel(this);
                }
            } else if (position == webSessionsRow) {
                webSessionsActivityPreload.resetFragment();
                presentFragment(webSessionsActivityPreload);
            } else if (position == lastSeenRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN), privacyIcon(position));
            } else if (position == phoneNumberRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_PHONE), privacyIcon(position));
            } else if (position == groupsRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_INVITE), privacyIcon(position));
            } else if (position == callsRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_CALLS), privacyIcon(position));
            } else if (position == profilePhotoRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_PHOTO), privacyIcon(position));
            } else if (position == bioRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_BIO), privacyIcon(position));
            } else if (position == musicRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_MUSIC), privacyIcon(position));
            } else if (position == birthdayRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_BIRTHDAY), privacyIcon(position));
            } else if (position == giftsRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_GIFTS), privacyIcon(position));
            } else if (position == forwardsRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_FORWARDS), privacyIcon(position));
            } else if (position == voicesRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_VOICE_MESSAGES), privacyIcon(position));
            } else if (position == noncontactsRow) {
                showSettingsSectionPanel(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_MESSAGES), privacyIcon(position));
            } else if (position == emailLoginRow) {
                if (currentPassword == null || currentPassword.login_email_pattern == null) {
                    return;
                }

                SpannableStringBuilder spannable = SpannableStringBuilder.valueOf(currentPassword.login_email_pattern);
                int startIndex = currentPassword.login_email_pattern.indexOf('*');
                int endIndex = currentPassword.login_email_pattern.lastIndexOf('*');
                if (startIndex != endIndex && startIndex != -1 && endIndex != -1) {
                    TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
                    run.flags |= TextStyleSpan.FLAG_STYLE_SPOILER;
                    run.start = startIndex;
                    run.end = endIndex + 1;
                    spannable.setSpan(new TextStyleSpan(run), startIndex, endIndex + 1, 0);
                }

                new AlertDialog.Builder(context)
                        .setTitle(spannable)
                        .setMessage(getString(R.string.EmailLoginChangeMessage))
                        .setPositiveButton(getString(R.string.ChangeEmail), (dialog, which) -> presentFragment(new LoginActivity().changeEmail(() -> {
                            Bulletin.LottieLayout layout = new Bulletin.LottieLayout(getContext(), null);
                            layout.setAnimation(R.raw.email_check_inbox);
                            layout.textView.setText(getString(R.string.YourLoginEmailChangedSuccess));
                            int duration = Bulletin.DURATION_SHORT;
                            Bulletin.make(PrivacySettingsActivity.this, layout, duration).show();

                            try {
                                fragmentView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                            } catch (Exception ignored) {}

                            loadPasswordSettings();
                        })))
                        .setNegativeButton(getString(R.string.Cancel), null)
                        .show();
            } else if (position == passwordRow) {
                if (currentPassword == null) {
                    return;
                }
                if (!TwoStepVerificationActivity.canHandleCurrentPassword(currentPassword, false)) {
                    AlertsCreator.showUpdateAppAlert(getParentActivity(), getString("UpdateAppAlert", R.string.UpdateAppAlert), true);
                }
                if (currentPassword.has_password) {
                    TwoStepVerificationActivity fragment = new TwoStepVerificationActivity();
                    fragment.setPassword(currentPassword);
                    presentFragment(fragment);
                } else {
                    int type;
                    if (TextUtils.isEmpty(currentPassword.email_unconfirmed_pattern)) {
                        type = TwoStepVerificationSetupActivity.TYPE_INTRO;
                    } else {
                        type = TwoStepVerificationSetupActivity.TYPE_EMAIL_CONFIRM;
                    }
                    presentFragment(new TwoStepVerificationSetupActivity(type, currentPassword));
                }
            } else if (position == passkeysRow) {
                if (Build.VERSION.SDK_INT < 28 || !BuildVars.SUPPORTS_PASSKEYS) return;
                if (currentPasskeys != null && currentPasskeys.size() > 0) {
                    presentFragment(new PasskeysActivity(currentPasskeys));
                } else {
                    PasskeysActivity.showLearnSheet(context, currentAccount, resourceProvider, true);
                }
            } else if (position == passcodeRow) {
                presentFragment(PasscodeActivity.determineOpenFragment());
            } else if (position == secretWebpageRow) {
                if (getMessagesController().secretWebpagePreview == 1) {
                    getMessagesController().secretWebpagePreview = 0;
                } else {
                    getMessagesController().secretWebpagePreview = 1;
                }
                MessagesController.getGlobalMainSettings().edit().putInt("secretWebpage2", getMessagesController().secretWebpagePreview).commit();
                if (view instanceof PrivacyToggleRow) {
                    ((PrivacyToggleRow) view).setChecked(getMessagesController().secretWebpagePreview == 1);
                }
            } else if (position == contactsDeleteRow) {
                if (getParentActivity() == null) {
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(getString("SyncContactsDeleteTitle", R.string.SyncContactsDeleteTitle));
                builder.setMessage(AndroidUtilities.replaceTags(getString("SyncContactsDeleteText", R.string.SyncContactsDeleteText)));
                builder.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                builder.setPositiveButton(getString("Delete", R.string.Delete), (dialogInterface, i) -> {
                    AlertDialog.Builder builder12 = new AlertDialog.Builder(getParentActivity(), 3, null);
                    progressDialog = builder12.show();
                    progressDialog.setCanCancel(false);

                    if (currentSync != newSync) {
                        currentSync = getUserConfig().syncContacts = newSync;
                        getUserConfig().saveConfig(false);
                    }
                    getContactsController().deleteAllContacts(() -> progressDialog.dismiss());
                });
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            } else if (position == contactsSuggestRow) {
                final PrivacyToggleRow cell = (PrivacyToggleRow) view;
                if (newSuggest) {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                    builder.setTitle(getString("SuggestContactsTitle", R.string.SuggestContactsTitle));
                    builder.setMessage(getString("SuggestContactsAlert", R.string.SuggestContactsAlert));
                    builder.setPositiveButton(getString("MuteDisable", R.string.MuteDisable), (dialogInterface, i) -> {
                        newSuggest = false;
                        if (listAdapter != null) listAdapter.notifyDataSetChanged();
                    });
                    builder.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                    AlertDialog alertDialog = builder.create();
                    showDialog(alertDialog);
                    TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (button != null) {
                        ThemeBind.textColor(button, Theme.key_text_RedBold);
                    }
                } else {
                    cell.setChecked(newSuggest = true);
                }
            } else if (position == newChatsRow) {
                final PrivacyToggleRow cell = (PrivacyToggleRow) view;
                archiveChats = !archiveChats;
                cell.setChecked(archiveChats);
            } else if (position == contactsSyncRow) {
                newSync = !newSync;
                if (view instanceof PrivacyToggleRow) {
                    ((PrivacyToggleRow) view).setChecked(newSync);
                }
            } else if (position == paymentsClearRow) {
                showClearPaymentPanel();
            } else if (position == passportRow) {
                presentFragment(new PassportActivity(PassportActivity.TYPE_PASSWORD, 0, "", "", null, null, null, null, null));
            } else if (position == botsBiometryRow) {
                BotBiometrySettings.showPanel(this);
            }
        });

        BotBiometry.getBots(getContext(), currentAccount, bots -> {
            if (isFinished) return;
            boolean hadBots = !biometryBots.isEmpty();
            biometryBots.clear();
            biometryBots.addAll(bots);
            if (hadBots != !biometryBots.isEmpty()) updateRows(true);
        });

        return fragmentView;
    }

    private void showClearPaymentPanel() {
        if (getParentActivity() == null) return;
        final Context context = getParentActivity();
        final Theme.ResourcesProvider provider = getResourceProvider();
        final org.telegram.ui.ActionBar.BottomSheet sheet = new org.telegram.ui.ActionBar.BottomSheet(context, false, provider);
        final org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView scroll =
                new org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(8));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        OriGramSettingsCapsules.FloatingSheetHeader header = new OriGramSettingsCapsules.FloatingSheetHeader(
                scroll, provider, getString(R.string.PrivacyPaymentsClearAlertTitle));
        final boolean[] selected = {true, true};
        final boolean[] confirm = {false};
        OriGramActionButton clearButton = new OriGramActionButton(context, provider, OriGramActionButton.Kind.DESTRUCTIVE,
                getString(R.string.ClearButton));
        OriGramToggleButton shipping = new OriGramToggleButton(context, provider, getString(R.string.PrivacyClearShipping));
        OriGramToggleButton payment = new OriGramToggleButton(context, provider, getString(R.string.PrivacyClearPayment));
        OriGramToggleButton[] toggles = {shipping, payment};
        for (int i = 0; i < toggles.length; i++) {
            final int index = i;
            OriGramToggleButton toggle = toggles[i];
            toggle.setChecked(true);
            toggle.setOnClickListener(v -> {
                selected[index] = !selected[index];
                toggle.setChecked(selected[index]);
                clearButton.setEnabled(selected[0] || selected[1]);
            });
            content.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
        }
        clearButton.setOnClickListener(v -> {
            if (!selected[0] && !selected[1]) return;
            confirm[0] = true;
            sheet.dismiss();
        });
        boolean paired = OriGramSettingsCapsules.compactRow(content, shipping, payment);
        View choices = content.getChildAt(0);
        content.addView(clearButton, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, provider, null,
                paired ? new View[]{choices, clearButton} : new View[]{shipping, payment, clearButton});
        TextView info = new TextView(context);
        info.setText(getString(R.string.PrivacyPaymentsClearAlertText));
        info.setTextSize(13);
        info.setGravity(android.view.Gravity.CENTER);
        info.setTextColor(org.telegram.ui.Components.OriGramSettingsCapsules.secondaryTextColor(provider));
        info.setPadding(dp(8), dp(4), dp(8), dp(8));
        content.addView(info, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        header.install(sheet);
        sheet.setAllowNestedScroll(true);
        showDialog(sheet, dialog -> {
            if (!confirm[0] || isFinished) return;
            final boolean clearShipping = selected[0], clearPayment = selected[1];
            AndroidUtilities.runOnUIThread(() -> {
                if (isFinished || getParentActivity() == null) return;
                AlertDialog alert = new AlertDialog.Builder(getParentActivity(), provider)
                        .setTitle(getString(R.string.PrivacyPaymentsClearAlertTitle))
                        .setMessage(getString(R.string.PrivacyPaymentsClearAlert))
                        .setNegativeButton(getString(R.string.Cancel), null)
                        .setPositiveButton(getString(R.string.ClearButton), (d, which) -> {
                            TLMethod_payments_clearSavedInfo req = new TLMethod_payments_clearSavedInfo();
                            req.credentials = clearPayment;
                            req.info = clearShipping;
                            getUserConfig().tmpPassword = null;
                            getUserConfig().saveConfig(false);
                            getConnectionsManager().sendRequest(req, (response, error) -> {});
                            String text = getString(clearShipping && clearPayment ? R.string.PrivacyPaymentsPaymentShippingCleared
                                    : clearShipping ? R.string.PrivacyPaymentsShippingInfoCleared
                                    : R.string.PrivacyPaymentsPaymentInfoCleared);
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, text).show();
                        }).create();
                showDialog(alert);
                TextView button = (TextView) alert.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) ThemeBind.textColor(button, Theme.key_text_RedBold);
            });
        });
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.contentSettingsLoaded || id == NotificationCenter.appConfigUpdated) {
            refreshSensitiveContent();
        } else if (id == NotificationCenter.privacyRulesUpdated) {
            TLGen_GlobalPrivacySettings privacySettings = getContactsController().getGlobalPrivacySettings();
            if (privacySettings != null) {
                archiveChats = privacySettings.archive_and_mute_new_noncontact_peers;
                noncontactsValue = privacySettings.new_noncontact_peers_require_premium;
                feeValue = (privacySettings.flags & 32) != 0;
            }
            schedulePrivacyRefresh();
        } else if (id == NotificationCenter.didSetOrRemoveTwoStepPassword) {
            if (args.length > 0) {
                currentPassword = (TLGen_account_Password) args[0];
                if (listAdapter != null) {
                    listAdapter.notifyItemChanged(passwordRow);
                }
            } else {
                currentPassword = null;
                loadPasswordSettings();
                updateRows();
            }
        } if (id == NotificationCenter.didUpdateGlobalAutoDeleteTimer) {
            if (listAdapter != null) {
                listAdapter.notifyItemChanged(autoDeleteMesages);
            }
        }
    }

    private void updateRows() {
        updateRows(true);
    }

    public void updateRows(boolean notify) {
        passkeysRow = -1;
        rowCount = 0;

        securitySectionRow = rowCount++;
        passwordRow = rowCount++;
        passcodeRow = rowCount++;
        if (getMessagesController().config.settingsDisplayPasskeys.get() && Build.VERSION.SDK_INT >= 28 && BuildVars.SUPPORTS_PASSKEYS) {
            passkeysRow = rowCount++;
        }
        if (currentPassword != null ? currentPassword.login_email_pattern != null : SharedConfig.hasEmailLogin) {
            emailLoginRow = rowCount++;
        } else {
            emailLoginRow = -1;
        }
        if (currentPassword != null) {
            boolean hasEmail = currentPassword.login_email_pattern != null;
            if (SharedConfig.hasEmailLogin != hasEmail) {
                SharedConfig.hasEmailLogin = hasEmail;
                SharedConfig.saveConfig();
            }
        }
        loginSpacerRow = rowCount++;
        controlSectionRow = rowCount++;
        autoDeleteMesages = rowCount++;
        controlSpacerRow = rowCount++;

        privacySectionRow = rowCount++;
        phoneNumberRow = rowCount++;
        lastSeenRow = rowCount++;
        profilePhotoRow = rowCount++;
        forwardsRow = rowCount++;
        callsRow = rowCount++;
        groupsDetailRow = -1;
        if (!getMessagesController().premiumFeaturesBlocked() || getUserConfig().isPremium()) {
            voicesRow = rowCount++;
            noncontactsRow = rowCount++;
        } else {
            voicesRow = -1;
            noncontactsRow = -1;
        }
        birthdayRow = rowCount++;
        giftsRow = rowCount++;
        bioRow = rowCount++;
        musicRow = rowCount++;
        groupsRow = rowCount++;
        privacyShadowRow = rowCount++;

        if (getMessagesController().config.autoarchiveAvailable.get() || getUserConfig().isPremium()) {
            newChatsHeaderRow = rowCount++;
            newChatsRow = rowCount++;
            newChatsSectionRow = rowCount++;
        } else {
            newChatsHeaderRow = -1;
            newChatsRow = -1;
            newChatsSectionRow = -1;
        }
        advancedSectionRow = rowCount++;
        deleteAccountRow = rowCount++;
        deleteAccountDetailRow = rowCount++;
        botsSectionRow = rowCount++;
        if (getUserConfig().hasSecureData) {
            passportRow = rowCount++;
        } else {
            passportRow = -1;
        }
        paymentsClearRow = rowCount++;
        if (!biometryBots.isEmpty()) {
            botsBiometryRow = rowCount++;
        } else {
            botsBiometryRow = -1;
        }
        if (webSessionsActivityPreload != null && webSessionsActivityPreload.getSessionsCount() > 0) {
            webSessionsRow = rowCount++;
            botsDetailRow = -1;
            botsAndWebsitesShadowRow = rowCount++;
        } else {
            webSessionsRow = -1;
            botsDetailRow = -1;
            botsAndWebsitesShadowRow = rowCount++;
        }
        contactsSectionRow = rowCount++;
        contactsDeleteRow = rowCount++;
        contactsSyncRow = rowCount++;
        contactsSuggestRow = rowCount++;
        contactsDetailRow = rowCount++;
        secretSectionRow = rowCount++;
        secretMapRow = rowCount++;
        secretWebpageRow = rowCount++;
        secretDetailRow = rowCount++;
        sensitiveContentRow = sensitiveContentShadowRow = -1;
        TLGen_account_ContentSettings contentSettings = getMessagesController().getContentSettings();
        if (contentSettings != null && contentSettings.sensitive_can_change) {
            sensitiveContentRow = rowCount++;
            sensitiveContentShadowRow = rowCount++;
        }
        if (listAdapter != null && notify) {
            listAdapter.notifyDataSetChanged();
        }
    }

    public PrivacySettingsActivity setCurrentPassword(TLGen_account_Password currentPassword) {
        this.currentPassword = currentPassword;
        if (currentPassword != null) {
            initPassword();
        }
        return this;
    }

    private void initPassword() {
        TwoStepVerificationActivity.initPasswordNewAlgo(currentPassword);
        if (!getUserConfig().hasSecureData && currentPassword.has_secure_values) {
            getUserConfig().hasSecureData = true;
            getUserConfig().saveConfig(false);
            updateRows();
        } else {
            if (currentPassword != null) {
                int wasEmailRow = emailLoginRow;
                boolean appear = currentPassword.login_email_pattern != null && emailLoginRow == -1;
                boolean disappear = currentPassword.login_email_pattern == null && emailLoginRow != -1;

                if (appear || disappear) {
                    updateRows(false);

                    if (listAdapter != null) {
                        if (appear) {
                            listAdapter.notifyItemInserted(emailLoginRow);
                        } else {
                            listAdapter.notifyItemRemoved(wasEmailRow);
                        }
                    }
                }
            }

            if (listAdapter != null) {
                listAdapter.notifyItemChanged(passwordRow);
            }
        }
    }

    private void loadPasswordSettings() {
        TLMethod_account_getPassword req = new TLMethod_account_getPassword();
        getConnectionsManager().sendRequest(req, (response, error) -> {
            if (response != null) {
                TLGen_account_Password password = (TLGen_account_Password) response;
                AndroidUtilities.runOnUIThread(() -> {
                    if (isFinished) return;
                    currentPassword = password;
                    initPassword();
                });
            }
        }, ConnectionsManager.RequestFlagFailOnServerErrors | ConnectionsManager.RequestFlagWithoutLogin);
    }

    private void loadPasskeys() {
        getConnectionsManager().sendRequestTyped(new TLMethod_account_getPasskeys(), AndroidUtilities::runOnUIThread, (passkeys, error) -> {
            if (passkeys != null) {
                if (isFinished) return;
                currentPasskeys = passkeys.passkeys;
                if (listAdapter != null && passkeysRow >= 0) listAdapter.notifyItemChanged(passkeysRow);
            }
        });
    }

    public static String formatRulesString(AccountInstance accountInstance, int rulesType) {
        final ArrayList<TLGen_PrivacyRule> privacyRules = accountInstance.getContactsController().getPrivacyRules(rulesType);
        final TLGen_GlobalPrivacySettings global = accountInstance.getContactsController().getGlobalPrivacySettings();
        if (privacyRules == null || privacyRules.size() == 0) {
            if (rulesType == ContactsController.PRIVACY_RULES_TYPE_P2P) {
                return getString(R.string.P2PNobody);
            } else {
                return getString(R.string.LastSeenNobody);
            }
        }
        int type = -1;
        int plus = 0;
        int minus = 0;
        boolean premium = false;
        Boolean miniapps = null;
        for (int a = 0; a < privacyRules.size(); a++) {
            TLGen_PrivacyRule rule = privacyRules.get(a);
            if (rule instanceof TLGen_PrivacyRule_privacyValueAllowChatParticipants) {
                TLGen_PrivacyRule_privacyValueAllowChatParticipants participants = (TLGen_PrivacyRule_privacyValueAllowChatParticipants) rule;
                for (int b = 0, N = participants.chats.size(); b < N; b++) {
                    TLGen_Chat chat = accountInstance.getMessagesController().getChat(participants.chats.get(b));
                    if (chat == null) {
                        continue;
                    }
                    plus += chat.participants_count;
                }
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueDisallowChatParticipants) {
                TLGen_PrivacyRule_privacyValueDisallowChatParticipants participants = (TLGen_PrivacyRule_privacyValueDisallowChatParticipants) rule;
                for (int b = 0, N = participants.chats.size(); b < N; b++) {
                    TLGen_Chat chat = accountInstance.getMessagesController().getChat(participants.chats.get(b));
                    if (chat == null) {
                        continue;
                    }
                    minus += chat.participants_count;
                }
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueAllowUsers) {
                TLGen_PrivacyRule_privacyValueAllowUsers privacyValueAllowUsers = (TLGen_PrivacyRule_privacyValueAllowUsers) rule;
                plus += privacyValueAllowUsers.users.size();
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueDisallowUsers) {
                TLGen_PrivacyRule_privacyValueDisallowUsers privacyValueDisallowUsers = (TLGen_PrivacyRule_privacyValueDisallowUsers) rule;
                minus += privacyValueDisallowUsers.users.size();
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueAllowPremium) {
                premium = true;
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueAllowBots) {
                miniapps = true;
            } else if (rule instanceof TLGen_PrivacyRule_privacyValueDisallowBots) {
                miniapps = false;
            } else if (type == -1) {
                if (rule instanceof TLGen_PrivacyRule_privacyValueAllowAll) {
                    type = 0;
                } else if (rule instanceof TLGen_PrivacyRule_privacyValueDisallowAll) {
                    type = 1;
                } else {
                    type = 2;
                }
            }
        }
        if (rulesType == ContactsController.PRIVACY_RULES_TYPE_GIFTS && global != null && global.disallowed_stargifts != null && (global.disallowed_stargifts.disallow_unique_stargifts && global.disallowed_stargifts.disallow_unlimited_stargifts && global.disallowed_stargifts.disallow_limited_stargifts && !global.disallowed_stargifts.disallow_premium_gifts)) {
            return getString(R.string.PrivacyValueGiftsOnlyPremium);
        } else if (rulesType == ContactsController.PRIVACY_RULES_TYPE_GIFTS && global != null && global.disallowed_stargifts != null && (global.disallowed_stargifts.disallow_unique_stargifts && global.disallowed_stargifts.disallow_unlimited_stargifts && global.disallowed_stargifts.disallow_limited_stargifts && global.disallowed_stargifts.disallow_premium_gifts)) {
            return getString(R.string.PrivacyValueGiftsNone);
        } else if (type == 0 || type == -1 && minus > 0) {
            if (rulesType == ContactsController.PRIVACY_RULES_TYPE_P2P) {
                if (minus == 0) {
                    return getString(R.string.P2PEverybody);
                } else {
                    return LocaleController.formatString(R.string.P2PEverybodyMinus, minus);
                }
            } else if (rulesType == ContactsController.PRIVACY_RULES_TYPE_GIFTS) {
                if (minus == 0) {
                    return getString(miniapps != null && !miniapps ? R.string.PrivacyValueEveryoneExceptBots : R.string.LastSeenEverybody);
                } else {
                    return LocaleController.formatString(miniapps != null && !miniapps ? R.string.PrivacyValueEveryoneExceptBotsMinus : R.string.LastSeenEverybodyMinus, minus);
                }
            } else {
                if (minus == 0) {
                    return getString(R.string.LastSeenEverybody);
                } else {
                    return LocaleController.formatString(R.string.LastSeenEverybodyMinus, minus);
                }
            }
        } else if (type == 2 || type == -1 && minus > 0 && plus > 0) {
            if (rulesType == PrivacyControlActivity.PRIVACY_RULES_TYPE_P2P) {
                if (plus == 0 && minus == 0) {
                    return getString("P2PContacts", R.string.P2PContacts);
                } else {
                    if (plus != 0 && minus != 0) {
                        return LocaleController.formatString(R.string.P2PContactsMinusPlus, minus, plus);
                    } else if (minus != 0) {
                        return LocaleController.formatString(R.string.P2PContactsMinus, minus);
                    } else {
                        return LocaleController.formatString(R.string.P2PContactsPlus, plus);
                    }
                }
            } else {
                if (plus == 0 && minus == 0) {
                    if (premium) {
                        return getString(R.string.LastSeenContactsPremium);
                    } else if (miniapps != null && miniapps) {
                        return LocaleController.getString(R.string.PrivacyContactsAndBotUsers);
                    }
                    return getString(R.string.LastSeenContacts);
                } else {
                    if (plus != 0 && minus != 0) {
                        return LocaleController.formatString(miniapps != null && miniapps ? R.string.PrivacyContactsAndBotUsersMinusPlus : premium ? R.string.LastSeenContactsPremiumMinusPlus : R.string.LastSeenContactsMinusPlus, minus, plus);
                    } else if (minus != 0) {
                        return LocaleController.formatString(miniapps != null && miniapps ? R.string.PrivacyContactsAndBotUsersMinus :premium ? R.string.LastSeenContactsPremiumMinus : R.string.LastSeenContactsMinus, minus);
                    } else {
                        return LocaleController.formatString(miniapps != null && miniapps ? R.string.PrivacyContactsAndBotUsersPlus :premium ? R.string.LastSeenContactsPremiumPlus : R.string.LastSeenContactsPlus, plus);
                    }
                }
            }
        } else if (type == 1 || plus > 0) {
            if (rulesType == PrivacyControlActivity.PRIVACY_RULES_TYPE_P2P) {
                if (plus == 0) {
                    return getString(R.string.P2PNobody);
                } else {
                    return LocaleController.formatString(R.string.P2PNobodyPlus, plus);
                }
            } else {
                if (plus == 0) {
                    if (premium) {
                        return getString(R.string.LastSeenNobodyPremium);
                    }
                    if (miniapps != null && miniapps) {
                        return LocaleController.getString(R.string.PrivacyValueOnlyBots);
                    }
                    return getString(R.string.LastSeenNobody);
                } else {
                    return LocaleController.formatString(premium ? R.string.LastSeenNobodyPremiumPlus : R.string.LastSeenNobodyPlus, plus);
                }
            }
        } else if (miniapps != null) {
            if (miniapps) {
                return LocaleController.getString(R.string.PrivacyValueOnlyBots);
            }
        }
        return "unknown";
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSensitiveContent();
    }

    private CharSequence privacyLabel(CharSequence title, CharSequence value) {
        return OriGramSettingsCapsules.labelWithHint(title, value, getResourceProvider());
    }
    private int privacyIcon(int position) {
        if (position == phoneNumberRow) return R.drawable.msg_newphone;
        if (position == lastSeenRow) return R.drawable.msg_stories_timer;
        if (position == profilePhotoRow) return R.drawable.msg_camera;
        if (position == forwardsRow) return R.drawable.msg_forward;
        if (position == callsRow) return R.drawable.msg2_call_earpiece;
        if (position == voicesRow) return R.drawable.input_mic;
        if (position == groupsRow || position == contactsSuggestRow) return R.drawable.msg_groups;
        if (position == bioRow || position == noncontactsRow || position == newChatsRow) return R.drawable.msg_message;
        if (position == musicRow) return R.drawable.msg_filled_data_music;
        if (position == birthdayRow) return R.drawable.msg_calendar;
        if (position == giftsRow) return R.drawable.photo_star;
        if (position == webSessionsRow) return R.drawable.msg2_devices;
        if (position == passportRow) return R.drawable.msg2_permissions;
        if (position == deleteAccountRow) return R.drawable.msg2_autodelete;
        if (position == paymentsClearRow || position == contactsDeleteRow) return R.drawable.msg_delete;
        if (position == botsBiometryRow) return R.drawable.msg2_permissions;
        if (position == secretMapRow) return R.drawable.filled_access_location;
        if (position == secretWebpageRow) return R.drawable.msg_link;
        if (position == contactsSyncRow) return R.drawable.msg_contacts;
        if (position == sensitiveContentRow) return R.drawable.msg_disable;
        return R.drawable.msg2_secret;
    }

    private static final int[] ACCOUNT_TTL_DAYS = {30, 90, 182, 365, 548, 730};

    private int selectedAccountTtl() {
        int ttl = getContactsController().getDeleteAccountTTL();
        if (ttl <= 31) return 0;
        if (ttl <= 93) return 1;
        if (ttl <= 182) return 2;
        if (ttl == 548) return 4;
        if (ttl == 730) return 5;
        return 3;
    }

    private void updateAccountTtl(int index) {
        if (getParentActivity() == null || getContactsController().getLoadingDeleteInfo() ||
                index < 0 || index >= ACCOUNT_TTL_DAYS.length) return;
        int value = ACCOUNT_TTL_DAYS[index];
        if (getContactsController().getDeleteAccountTTL() == value) return;
        final AlertDialog progressDialog = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progressDialog.setCanCancel(false);
        progressDialog.show();
        final TLMethod_account_setAccountTTL req = new TLMethod_account_setAccountTTL();
        req.ttl = new TLGen_AccountDaysTTL();
        req.ttl.days = value;
        getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            try { progressDialog.dismiss(); } catch (Exception e) { FileLog.e(e); }
            if (TLGen_Bool.boolTrue.is(response)) {
                deleteAccountUpdate = true;
                getContactsController().setDeleteAccountTTL(req.ttl.days);
                if (listAdapter != null) listAdapter.notifyDataSetChanged();
            }
        }));
    }

    private final class PrivacyDropdownRow extends LinearLayout {
        private OriGramDropdown dropdown;
        private int boundPosition = -1;
        private int mapProviders = -1;
        PrivacyDropdownRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
        }

        void bind(int position, boolean last) {
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, last);
            int providers = getMessagesController().availableMapProviders;
            if (dropdown == null || position != boundPosition || position == secretMapRow && providers != mapProviders) {
                removeAllViews();
                boundPosition = position;
                mapProviders = providers;
                if (position == deleteAccountRow) {
                    String[] labels = {formatPluralString("Months", 1), formatPluralString("Months", 3),
                            formatPluralString("Months", 6), formatPluralString("Months", 12),
                            formatPluralString("Months", 18), formatPluralString("Months", 24)};
                    dropdown = new OriGramDropdown(getContext(), getResourceProvider(),
                            getString(R.string.DeleteAccountIfAwayFor3), labels,
                            index -> selectedAccountTtl() == index, PrivacySettingsActivity.this::updateAccountTtl,
                            false, null);
                } else {
                    ArrayList<String> labels = new ArrayList<>();
                    ArrayList<Integer> values = new ArrayList<>();
                    if ((providers & 1) != 0) { labels.add(getString(R.string.MapPreviewProviderTelegram)); values.add(0); }
                    if ((providers & 2) != 0) { labels.add(getString(R.string.MapPreviewProviderGoogle)); values.add(1); }
                    if ((providers & 4) != 0) { labels.add(getString(R.string.MapPreviewProviderYandex)); values.add(3); }
                    labels.add(getString(R.string.MapPreviewProviderNobody)); values.add(2);
                    dropdown = new OriGramDropdown(getContext(), getResourceProvider(),
                            getString(R.string.MapPreviewProvider), labels.toArray(new String[0]),
                            index -> SharedConfig.mapPreviewType == values.get(index), index -> {
                                SharedConfig.setSecretMapPreviewType(values.get(index));
                                secretMapUpdate = true;
                            }, false, null);
                }
                dropdown.setLabelIcon(privacyIcon(position));
                addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
            }
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            dropdown.setEnabled(position != deleteAccountRow || !getContactsController().getLoadingDeleteInfo());
            dropdown.refresh();
            if (!dropdown.isEnabled()) dropdown.setDisplayedValue(getString(R.string.Loading));
        }
    }

    private class PrivacyActionRow extends LinearLayout {
        OriGramActionButton button;
        private OriGramActionButton.Kind kind;
        private CharSequence title, value;
        private int icon;

        PrivacyActionRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
        }

        void begin(int position, boolean last) {
            icon = privacyIcon(position);
            title = value = null;
            boolean destructive = position == contactsDeleteRow;
            boolean panel = position == botsBiometryRow || position == autoDeleteMesages || position == paymentsClearRow
                    || position == phoneNumberRow || position == lastSeenRow || position == profilePhotoRow
                    || position == forwardsRow || position == callsRow || position == voicesRow || position == groupsRow
                    || position == bioRow || position == musicRow || position == birthdayRow || position == giftsRow
                    || position == noncontactsRow;
            OriGramActionButton.Kind nextKind = destructive ? OriGramActionButton.Kind.DESTRUCTIVE
                    : panel ? OriGramActionButton.Kind.PANEL : OriGramActionButton.Kind.PAGE;
            if (button == null || kind != nextKind) {
                removeAllViews();
                kind = nextKind;
                button = new OriGramActionButton(getContext(), getResourceProvider(), kind, "");
                button.setMinHeight(dp(48));
                button.setMaxLines(8);
                // Keep the existing RecyclerListView click handling and loading checks.
                button.setClickable(false);
                button.setFocusable(false);
                button.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                addView(button, new LinearLayout.LayoutParams(-1, -2));
            }
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, last);
        }

        void setText(CharSequence text, boolean divider) {
            setTextAndValue(text, null, divider);
        }

        void setTextAndValue(CharSequence text, CharSequence value, boolean divider) {
            title = text;
            this.value = value;
        }

        void setTextAndValue(CharSequence text, CharSequence value, boolean animate, boolean divider) {
            setTextAndValue(text, value, divider);
        }

        void setTextAndValueAndIcon(CharSequence text, CharSequence value, boolean animate, int icon, boolean divider) {
            this.icon = icon;
            setTextAndValue(text, value, divider);
        }

        void setTextAndSpoilersValueAndIcon(CharSequence text, CharSequence value, int icon, boolean divider) {
            // The server provides a masked pattern; never render any spoiler span as clear text.
            setTextAndValueAndIcon(text, value == null ? null : value.toString(), false, icon, divider);
        }

        void setDrawLoading(boolean loading, int len, boolean animate) {
            CharSequence shown = loading ? getString(R.string.Loading) : value;
            button.setTypeface(TextUtils.isEmpty(shown) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
            button.setText(privacyLabel(title == null ? "" : title, shown));
            OriGramInlineLabelIcon.apply(button, icon);
            button.updateColors();
            button.setAlpha(loading ? .65f : 1f);
            setContentDescription(TextUtils.isEmpty(shown) ? title : TextUtils.concat(title, ", ", shown));
        }
    }

    private class PrivacyToggleRow extends LinearLayout {
        final OriGramToggleButton button;
        int position;

        PrivacyToggleRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
            button = new OriGramToggleButton(context, getResourceProvider(), "");
            button.setMinHeight(dp(48));
            button.setMaxLines(12);
            button.setClickable(false);
            button.setFocusable(false);
            button.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(button, new LinearLayout.LayoutParams(-1, -2));
        }

        void begin(int position, boolean last) {
            this.position = position;
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, last);
        }

        void setTextAndCheck(CharSequence text, boolean checked, boolean divider) {
            setTextAndValueAndCheck(text, null, checked, false, divider);
        }

        void setTextAndValueAndCheck(CharSequence text, CharSequence value, boolean checked, boolean multiline, boolean divider) {
            button.setTypeface(TextUtils.isEmpty(value) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
            button.setText(privacyLabel(text, value));
            OriGramInlineLabelIcon.apply(button, privacyIcon(position));
            setContentDescription(TextUtils.isEmpty(value) ? text : TextUtils.concat(text, ", ", value));
            setChecked(checked);
        }

        void setChecked(boolean checked) {
            button.setChecked(checked);
        }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Switch");
            info.setCheckable(true);
            info.setChecked(button.isChecked());
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            return position == sensitiveContentRow || position == passcodeRow || position == passwordRow || position == passkeysRow || position == secretWebpageRow || position == webSessionsRow ||
                    position == groupsRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_INVITE) ||
                    position == lastSeenRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN) ||
                    position == callsRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_CALLS) ||
                    position == profilePhotoRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_PHOTO) ||
                    position == bioRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_BIO) ||
                    position == musicRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_MUSIC) ||
                    position == birthdayRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_BIRTHDAY) ||
                    position == giftsRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_GIFTS) ||
                    position == forwardsRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_FORWARDS) ||
                    position == phoneNumberRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_PHONE) ||
                    position == voicesRow && !getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_VOICE_MESSAGES) ||
                    position == noncontactsRow ||
                    position == deleteAccountRow && !getContactsController().getLoadingDeleteInfo() ||
                    position == newChatsRow && !getContactsController().getLoadingGlobalSettings() ||
                    position == emailLoginRow || position == paymentsClearRow || position == secretMapRow ||
                    position == contactsSyncRow || position == passportRow || position == contactsDeleteRow ||
                    position == contactsSuggestRow || position == autoDeleteMesages || position == botsBiometryRow;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 6:
                    view = new PrivacyDropdownRow(mContext);
                    break;
                case 0:
                    view = new PrivacyActionRow(mContext);
                    break;
                case 2:
                    view = new org.telegram.ui.Components.OriGramIllustratedHeading(mContext, getResourceProvider());
                    break;
                case 4:
                    view = new View(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                case 5:
                    view = new PrivacyActionRow(mContext);
                    break;
                case 3:
                default:
                    view = new PrivacyToggleRow(mContext);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(-1, viewType == 4 ? dp(8) : -2));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            boolean lastInGroup = position + 1 >= rowCount || getItemViewType(position + 1) == 1 || getItemViewType(position + 1) == 4 || getItemViewType(position + 1) == 2;
            if (holder.itemView instanceof PrivacyActionRow) ((PrivacyActionRow) holder.itemView).begin(position, lastInGroup);
            if (holder.itemView instanceof PrivacyToggleRow) ((PrivacyToggleRow) holder.itemView).begin(position, lastInGroup);
            switch (holder.getItemViewType()) {
                case 6:
                    ((PrivacyDropdownRow) holder.itemView).bind(position, lastInGroup);
                    break;
                case 0:
                    boolean showLoading = false;
                    CharSequence value = null;
                    int loadingLen = 16;
                    boolean animated = holder.itemView.getTag() != null && ((Integer) holder.itemView.getTag()) == position;
                    holder.itemView.setTag(position);
                    PrivacyActionRow textCell = (PrivacyActionRow) holder.itemView;
                    if (position == webSessionsRow) {
                        textCell.setText(getString("WebSessionsTitle", R.string.WebSessionsTitle), false);
                    } else if (position == phoneNumberRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_PHONE)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_PHONE);
                        }
                        textCell.setTextAndValue(getString("PrivacyPhone", R.string.PrivacyPhone), value, true);
                    } else if (position == lastSeenRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_LASTSEEN);
                        }
                        textCell.setTextAndValue(getString("PrivacyLastSeen", R.string.PrivacyLastSeen), value, true);
                    } else if (position == groupsRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_INVITE)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_INVITE);
                        }
                        textCell.setTextAndValue(getString(R.string.PrivacyInvites), value, false);
                    } else if (position == callsRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_CALLS)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_CALLS);
                        }
                        textCell.setTextAndValue(getString("Calls", R.string.Calls), value, true);
                    } else if (position == profilePhotoRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_PHOTO)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_PHOTO);
                        }
                        textCell.setTextAndValue(getString("PrivacyProfilePhoto", R.string.PrivacyProfilePhoto), value, true);
                    } else if (position == bioRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_BIO)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_BIO);
                        }
                        textCell.setTextAndValue(getString("PrivacyBio", R.string.PrivacyBio), value, true);
                    } else if (position == musicRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_MUSIC)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_MUSIC);
                        }
                        textCell.setTextAndValue(getString(R.string.PrivacyMusic), value, true);
                    } else if (position == birthdayRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_BIRTHDAY)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_BIRTHDAY);
                        }
                        textCell.setTextAndValue(getString(R.string.PrivacyBirthday), value, true);
                    } else if (position == giftsRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_GIFTS)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_GIFTS);
                        }
                        textCell.setTextAndValue(getString(R.string.PrivacyGifts), value, true);
                    } else if (position == forwardsRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_FORWARDS)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_FORWARDS);
                        }
                        textCell.setTextAndValue(getString("PrivacyForwards", R.string.PrivacyForwards), value, true);
                    } else if (position == voicesRow) {
                        if (getContactsController().getLoadingPrivacyInfo(ContactsController.PRIVACY_RULES_TYPE_VOICE_MESSAGES)) {
                            showLoading = true;
                            loadingLen = 30;
                        } else if (!getUserConfig().isPremium()) {
                            value = getString(R.string.P2PEverybody);
                        } else {
                            value = formatRulesString(getAccountInstance(), ContactsController.PRIVACY_RULES_TYPE_VOICE_MESSAGES);
                        }
                        textCell.setTextAndValue(addPremiumStar(getString(R.string.PrivacyVoiceMessages)), value, noncontactsRow != -1);

                    } else if (position == noncontactsRow) {
                        value = getString(feeValue ? R.string.ContactsAndFee : noncontactsValue ? R.string.ContactsAndPremium : R.string.P2PEverybody);
                        textCell.setTextAndValue(getMessagesController().config.newNoncontactPeersRequirePremiumWithoutOwnpremium.get() && !getMessagesController().config.starsPaidMessagesAvailable.get() ? getString(R.string.PrivacyMessages) : addPremiumStar(getString(R.string.PrivacyMessages)), value, musicRow != -1);
                    } else if (position == passportRow) {
                        textCell.setText(getString("TelegramPassport", R.string.TelegramPassport), true);
                    } else if (position == deleteAccountRow) {
                        if (getContactsController().getLoadingDeleteInfo()) {
                            showLoading = true;
                        } else {
                            int ttl = getContactsController().getDeleteAccountTTL();
                            if (ttl <= 182) {
                                value = formatPluralString("Months", ttl / 30);
                            } else if (ttl == 365) {
                                value = formatPluralString("Months", 12);
                            } else if (ttl == 548) {
                                value = formatPluralString("Months", 18);
                            } else if (ttl == 730) {
                                value = formatPluralString("Months", 24);
                            } else if (ttl > 30) {
                                value = formatPluralString("Months", (int) Math.round(ttl / 30.0));
                            } else {
                                value = formatPluralString("Days", ttl);
                            }
                        }
                        textCell.setTextAndValue(getString("DeleteAccountIfAwayFor3", R.string.DeleteAccountIfAwayFor3), value, deleteAccountUpdate, false);
                        deleteAccountUpdate = false;
                    } else if (position == paymentsClearRow) {
                        textCell.setText(getString("PrivacyPaymentsClear", R.string.PrivacyPaymentsClear), true);
                    } else if (position == botsBiometryRow) {
                        textCell.setText(getString(R.string.PrivacyBiometryBotsButton), true);
                    } else if (position == secretMapRow) {
                        switch (SharedConfig.mapPreviewType) {
                            case 0:
                                value = getString("MapPreviewProviderTelegram", R.string.MapPreviewProviderTelegram);
                                break;
                            case 1:
                                value = getString("MapPreviewProviderGoogle", R.string.MapPreviewProviderGoogle);
                                break;
                            case 2:
                                value = getString("MapPreviewProviderNobody", R.string.MapPreviewProviderNobody);
                                break;
                            case 3:
                            default:
                                value = getString("MapPreviewProviderYandex", R.string.MapPreviewProviderYandex);
                                break;
                        }
                        textCell.setTextAndValue(getString("MapPreviewProvider", R.string.MapPreviewProvider), value, secretMapUpdate, true);
                        secretMapUpdate = false;
                    } else if (position == contactsDeleteRow) {
                        textCell.setText(getString("SyncContactsDelete", R.string.SyncContactsDelete), true);
                    }
                    textCell.setDrawLoading(showLoading, loadingLen, animated);
                    break;
                case 2:
                    org.telegram.ui.Components.OriGramIllustratedHeading headerCell = (org.telegram.ui.Components.OriGramIllustratedHeading) holder.itemView;
                    headerCell.setIcon(position == securitySectionRow ? R.drawable.msg2_secret
                            : position == privacySectionRow ? R.drawable.msg2_permissions
                            : position == contactsSectionRow ? R.drawable.msg_contacts
                            : position == botsSectionRow ? R.drawable.msg2_permissions : 0);
                    if (position == privacySectionRow) {
                        headerCell.setText(getString("PrivacyTitle", R.string.PrivacyTitle));
                    } else if (position == securitySectionRow) {
                        headerCell.setText(getString("SecurityTitle", R.string.SecurityTitle));
                    } else if (position == controlSectionRow) {
                        headerCell.setText("ru".equals(OriGramSettingsStrings.language()) ? "Ограничения и контроль" : "Restrictions and controls");
                    } else if (position == advancedSectionRow) {
                        headerCell.setText(getString("DeleteMyAccount", R.string.DeleteMyAccount));
                    } else if (position == secretSectionRow) {
                        headerCell.setText(getString("SecretChat", R.string.SecretChat));
                    } else if (position == botsSectionRow) {
                        headerCell.setText(getString("PrivacyBots", R.string.PrivacyBots));
                    } else if (position == contactsSectionRow) {
                        headerCell.setText(getString("Contacts", R.string.Contacts));
                    } else if (position == newChatsHeaderRow) {
                        headerCell.setText(getString("NewChatsFromNonContacts", R.string.NewChatsFromNonContacts));
                    }
                    break;
                case 3:
                    PrivacyToggleRow textCheckCell = (PrivacyToggleRow) holder.itemView;
                    if (position == sensitiveContentRow) {
                        textCheckCell.setTextAndCheck(getString(R.string.ShowSensitiveContent), getMessagesController().showSensitiveContent(), true);
                    } else if (position == secretWebpageRow) {
                        textCheckCell.setTextAndCheck(getString("SecretWebPage", R.string.SecretWebPage), getMessagesController().secretWebpagePreview == 1, false);
                    } else if (position == contactsSyncRow) {
                        textCheckCell.setTextAndCheck(getString("SyncContacts", R.string.SyncContacts), newSync, true);
                    } else if (position == contactsSuggestRow) {
                        textCheckCell.setTextAndValueAndCheck(getString("SuggestContacts", R.string.SuggestContacts), getString("SuggestContactsInfo", R.string.SuggestContactsInfo), newSuggest, true, false);
                    } else if (position == newChatsRow) {
                        textCheckCell.setTextAndCheck(getString("ArchiveAndMute", R.string.ArchiveAndMute), archiveChats, false);
                    }
                    break;
                case 5:
                    PrivacyActionRow textCell2 = (PrivacyActionRow) holder.itemView;
                    animated = holder.itemView.getTag() != null && ((Integer) holder.itemView.getTag()) == position;
                    holder.itemView.setTag(position);
                    showLoading = false;
                    loadingLen = 16;
                    value = null;
                    if (position == autoDeleteMesages) {
                        int ttl = getUserConfig().getGlobalTTl();
                        if (ttl == -1) {
                            showLoading = true;
                        } else if (ttl > 0) {
                            value = LocaleController.formatTTLString(ttl * 60);
                        } else {
                            value = getString("PasswordOff", R.string.PasswordOff);
                        }
                        textCell2.setTextAndValueAndIcon(getString("AutoDeleteMessages", R.string.AutoDeleteMessages), value, true, R.drawable.msg2_autodelete, true);
                    } else if (position == emailLoginRow) {
                        CharSequence val = "";
                        if (currentPassword == null) {
                            showLoading = true;
                        } else {
                            SpannableStringBuilder spannable = SpannableStringBuilder.valueOf(currentPassword.login_email_pattern);
                            int startIndex = currentPassword.login_email_pattern.indexOf('*');
                            int endIndex = currentPassword.login_email_pattern.lastIndexOf('*');
                            if (startIndex != endIndex && startIndex != -1 && endIndex != -1) {
                                TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
                                run.flags |= TextStyleSpan.FLAG_STYLE_SPOILER;
                                run.start = startIndex;
                                run.end = endIndex + 1;
                                spannable.setSpan(new TextStyleSpan(run), startIndex, endIndex + 1, 0);
                            }
                            val = spannable;
                        }
                        textCell2.setTextAndSpoilersValueAndIcon(getString(R.string.EmailLogin), val, R.drawable.msg2_email, true);
                    } else if (position == passwordRow) {
                        value = "";
                        int icon = R.drawable.menu_2sv;
                        if (currentPassword == null) {
                            showLoading = true;
                        } else if (currentPassword.has_password) {
                            icon = R.drawable.menu_2sv_on;
                            value = getString(R.string.PasswordOn);
                        } else {
                            value = getString(R.string.PasswordOff);
                        }
                        textCell2.setTextAndValueAndIcon(getString(R.string.TwoStepVerification), value, true, icon, true);
                    } else if (position == passkeysRow) {
                        value = "";
                        if (currentPasskeys == null) {
                            showLoading = true;
                        } else if (currentPasskeys.size() == 1 && textCell2.button.getPaint().measureText(currentPasskeys.get(0).name) < AndroidUtilities.displaySize.x / 3f) {
                            value = currentPasskeys.get(0).name;
                        } else if (currentPasskeys.size() > 0) {
                            value = currentPasskeys.size() + "";
                        } else {
                            value = getString(R.string.PasswordOff);
                        }
                        textCell2.setTextAndValueAndIcon(getString(R.string.Passkey), value, true, R.drawable.msg2_permissions, true);
                    } else if (position == passcodeRow) {
                        int icon;
                        if (SharedConfig.passcodeHash.length() != 0) {
                            value = getString(R.string.PasswordOn);
                            icon = R.drawable.msg2_secret;
                        } else {
                            value = getString(R.string.PasswordOff);
                            icon = R.drawable.msg2_secret;
                        }
                        textCell2.setTextAndValueAndIcon(getString(R.string.Passcode), value, true, icon, true);
                    }
                    textCell2.setDrawLoading(showLoading, loadingLen, animated);
                    break;
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == deleteAccountRow || position == secretMapRow) return 6;
            if (position == passportRow || position == lastSeenRow || position == phoneNumberRow ||
                    position == webSessionsRow || position == groupsRow || position == paymentsClearRow ||
                    position == contactsDeleteRow || position == botsBiometryRow) {
                return 0;
            } else if (position == privacyShadowRow || position == deleteAccountDetailRow || position == groupsDetailRow || position == secretDetailRow || position == botsDetailRow || position == contactsDetailRow || position == newChatsSectionRow || position == loginSpacerRow || position == controlSpacerRow) {
                return 4;
            } else if (position == securitySectionRow || position == controlSectionRow || position == advancedSectionRow || position == privacySectionRow || position == secretSectionRow || position == botsSectionRow || position == contactsSectionRow || position == newChatsHeaderRow) {
                return 2;
            } else if (position == sensitiveContentRow || position == secretWebpageRow || position == contactsSyncRow || position == contactsSuggestRow || position == newChatsRow) {
                return 3;
            } else if (position == sensitiveContentShadowRow || position == botsAndWebsitesShadowRow) {
                return 4;
            } else if (position == autoDeleteMesages || position == emailLoginRow || position == passwordRow || position == passkeysRow || position == passcodeRow) {
                return 5;
            }
            return 0;
        }
    }

    private SpannableString premiumStar;
    private CharSequence addPremiumStar(String text) {
//        if (getUserConfig().isPremium()) {
//            return text;
//        }
        if (premiumStar == null) {
            premiumStar = new SpannableString("★");
            Drawable drawable = new AnimatedEmojiDrawable.WrapSizeDrawable(PremiumGradient.getInstance().premiumStarMenuDrawable, dp(18), dp(18));
            drawable.setBounds(0, 0, dp(18), dp(18));
            premiumStar.setSpan(new ImageSpan(drawable, DynamicDrawableSpan.ALIGN_CENTER), 0, premiumStar.length(), Spanned.SPAN_INCLUSIVE_EXCLUSIVE);
        }
        return new SpannableStringBuilder(text).append("  ").append(premiumStar);
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();


//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));



        return themeDescriptions;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }


    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_windowBackgroundGrayShadow);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_windowBackgroundWhiteValueText);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
