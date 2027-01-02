/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import org.telegram.messenger.FileLog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.ImageView;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import androidx.recyclerview.widget.GridLayoutManager;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.CheckBox2;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramToggleButton;
import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.OriGramSettingsStrings;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.PhoneFormat.PhoneFormat;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import android.widget.EditText;
import java.util.Locale;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.ManageChatTextCell;
import org.telegram.ui.Cells.ManageChatUserCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.OriGramPressMotion;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.DefaultItemAnimator;

import java.util.ArrayList;
import java.util.HashSet;

public class PrivacyUsersActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private RecyclerListView listView;
    private LinearLayoutManager layoutManager;
    private ListAdapter listViewAdapter;
    private EmptyTextProgressView emptyView;
    private String blockedQuery = "";
    private final ArrayList<Long> blockedMatches = new ArrayList<>();
    private static final int ALL_BLOCKED_CATEGORIES = 31;
    private static final int TYPE_BLOCKED_FILTERS = 6, TYPE_BLOCKED_TILE = 7,
            TYPE_BLOCKED_CAPTION = 8, TYPE_BLOCKED_EMPTY = 10;
    private static final int MENU_UNBLOCK_SELECTED = 101;
    private int blockedCategories = ALL_BLOCKED_CATEGORIES;
    private int blockedFiltersRow = -1, blockedEmptyRow = -1;
    private final HashSet<Long> selectedBlocked = new HashSet<>();
    private boolean dispatchBlockedCategoryDiff;

    private int rowCount;
    private int blockUserRow;
    private int unblockAllRow = -1;
    private boolean bulkLoading, bulkRunning, bulkDestroyed;
    private final ArrayList<Long> bulkPeers = new ArrayList<>();
    private int bulkIndex, bulkSucceeded, bulkFailed;
    private int blockUserDetailRow;
    private int usersHeaderRow;
    private int usersStartRow;
    private int usersEndRow;
    private int usersDetailRow;
    private int deleteAllRow;

    private boolean blockedUsersActivity;

    private boolean isGroup;
    private ArrayList<Long> uidArray;
    private boolean isAlwaysShare;
    public int rulesType;

    private PrivacyActivityDelegate delegate;
    
    private int currentType;
    
    public static final int TYPE_PRIVACY = 0;
    public static final int TYPE_BLOCKED = 1;
    public static final int TYPE_FILTER = 2;

    public interface PrivacyActivityDelegate {
        void didUpdateUserList(ArrayList<Long> ids, boolean added);
    }

    public PrivacyUsersActivity() {
        super();
        currentType = TYPE_BLOCKED;
        blockedUsersActivity = true;
    }

    public PrivacyUsersActivity loadBlocked() {
        getMessagesController().getBlockedPeers(true);
        return this;
    }

    public PrivacyUsersActivity(int type, ArrayList<Long> users, boolean group, boolean always) {
        super();
        uidArray = users;
        isAlwaysShare = always;
        isGroup = group;
        blockedUsersActivity = false;
        currentType = type;
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.updateInterfaces);
        if (currentType == TYPE_BLOCKED) {
            NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.blockedUsersDidLoad);
        }
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        bulkDestroyed = true;
        bulkLoading = false;
        super.onFragmentDestroy();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.updateInterfaces);
        if (currentType == TYPE_BLOCKED) {
            NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.blockedUsersDidLoad);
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
        if (currentType == TYPE_BLOCKED) {
            simpleActionBar.setTitle(LocaleController.getString(R.string.BlockedUsers));
            ActionBarMenuItem search = simpleActionBar.createMenu()
                .addItem(0, R.drawable.outline_header_search, getResourceProvider())
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override public void onSearchCollapse() {
                        setBlockedQuery("");
                    }
                    @Override public void onTextChanged(EditText editText) {
                        setBlockedQuery(editText.getText().toString());
                    }
                });
            search.setSearchFieldHint(LocaleController.getString(R.string.Search));
            simpleActionBar.createActionMode().addItemWithWidth(MENU_UNBLOCK_SELECTED,
                    R.drawable.menu_unlock, dp(54), LocaleController.getString(R.string.Unblock));
        } else if (currentType == TYPE_FILTER) {
            if (isAlwaysShare) {
                simpleActionBar.setTitle(LocaleController.getString(R.string.FilterAlwaysShow));
            } else {
                simpleActionBar.setTitle(LocaleController.getString(R.string.FilterNeverShow));
            }
        } else {
            if (isGroup) {
                if (isAlwaysShare) {
                    simpleActionBar.setTitle(LocaleController.getString(R.string.AlwaysAllow));
                } else {
                    simpleActionBar.setTitle(LocaleController.getString(R.string.NeverAllow));
                }
            } else {
                if (isAlwaysShare) {
                    simpleActionBar.setTitle(LocaleController.getString(R.string.AlwaysShareWithTitle));
                } else {
                    simpleActionBar.setTitle(LocaleController.getString(R.string.NeverShareWithTitle));
                }
            }
        }
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1 && onBackPressed(true)) {
                    finishFragment();
                } else if (id == MENU_UNBLOCK_SELECTED && currentType == TYPE_BLOCKED) {
                    confirmSelectedBlocked();
                }
            }
        });

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;
        ThemeBind.backgroundColor(frameLayout, Theme.key_windowBackgroundGray);

        emptyView = new EmptyTextProgressView(context);
        if (currentType == TYPE_BLOCKED) {
            emptyView.setText(LocaleController.getString(R.string.NoBlocked));
        } else {
            emptyView.setText(LocaleController.getString(R.string.NoContacts));
        }

        listView = new RecyclerListView(context) {
            @Override protected boolean canHighlightChildAt(View child, float x, float y) {
                return currentType != TYPE_BLOCKED && super.canHighlightChildAt(child, x, y);
            }
            @Override protected void onChildPressed(View child, float x, float y, boolean pressed) {
                if (child instanceof BlockedTile) {
                    ((BlockedTile) child).card.setPressed(pressed && child.isEnabled());
                } else if (currentType != TYPE_BLOCKED) {
                    super.onChildPressed(child, x, y, pressed);
                }
            }
        };
        if (currentType != TYPE_BLOCKED) listView.setSections();
        listView.setItemSelectorColorProvider(position -> {
            if (position == deleteAllRow || position == unblockAllRow) {
                return Theme.multAlpha(Theme.getColor(Theme.key_text_RedRegular), .12f);
            }
            return null;
        });
        listView.setSectionsDrawBackground(currentType != TYPE_BLOCKED);
        listView.setEmptyView(emptyView);
        if (currentType == TYPE_BLOCKED) {
            GridLayoutManager grid = new GridLayoutManager(context, 3);
            grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override public int getSpanSize(int position) {
                    return position >= usersStartRow && position < usersEndRow ? 1 : grid.getSpanCount();
                }
            });
            layoutManager = grid;
            listView.setPadding(AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6), 0);
            listView.setClipToPadding(false);
            OriGramSettingsCapsules.installGridSection(listView, getResourceProvider(),
                    position -> (unblockAllRow >= 0 && position == unblockAllRow)
                            || (blockUserRow >= 0 && position == blockUserRow)
                            || (usersHeaderRow >= 0 && position >= usersHeaderRow
                            && (position < usersEndRow || position == blockedEmptyRow)),
                    position -> position >= usersStartRow && position < usersEndRow,
                    dp(OriGramSettingsCapsules.SECTION_SIDE_DP), dp(OriGramSettingsCapsules.GRID_SECTION_INNER_DP));
            listView.setDisableHighlightState(true);
            DefaultItemAnimator animator = new DefaultItemAnimator();
            animator.setSupportsChangeAnimations(false);
            animator.setAddDuration(180);
            animator.setRemoveDuration(180);
            animator.setMoveDuration(240);
            listView.setItemAnimator(animator);
        } else {
            layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false);
        }
        listView.setLayoutManager(layoutManager);
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(listViewAdapter = new ListAdapter(context));
        if (currentType == TYPE_BLOCKED) {
            org.telegram.ui.Components.OriGramSettingsGridZoom.install(listView, "blocked",
                    position -> position >= usersStartRow && position < usersEndRow);
        }
        listView.setVerticalScrollbarPosition(LocaleController.isRTL ? RecyclerListView.SCROLLBAR_POSITION_LEFT : RecyclerListView.SCROLLBAR_POSITION_RIGHT);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            if (bulkLoading || bulkRunning) return;
            if (position == unblockAllRow) {
                confirmBulkUnblock();
            } else if (position == deleteAllRow) {
                AlertDialog alert = AlertsCreator.createSimpleAlert(getContext(),
                        LocaleController.getString(R.string.NotificationsDeleteAllExceptionTitle), LocaleController.getString(R.string.NotificationsDeleteAllExceptionAlert), LocaleController.getString(R.string.Delete), () -> {
                            uidArray.clear();
                            updateRows();
                            finishFragment();
                            if (delegate != null) {
                                delegate.didUpdateUserList(uidArray, true);
                            }
                        }, null).create();
                alert.show();
                alert.redPositive();
            } else if (position == blockUserRow) {
                if (currentType == TYPE_BLOCKED) {
                    openBlockPeerPicker();
                } else {
                    Bundle args = new Bundle();
                    args.putBoolean(isAlwaysShare ? "isAlwaysShare" : "isNeverShare", true);
                    if (isGroup) {
                        args.putInt("chatAddType", 1);
                    } else if (currentType == TYPE_FILTER) {
                        args.putInt("chatAddType", 2);
                    }
                    if (isAlwaysShare && rulesType == PrivacyControlActivity.PRIVACY_RULES_TYPE_INVITE) {
                        args.putBoolean("allowPremium", true);
                    } else if (rulesType == PrivacyControlActivity.PRIVACY_RULES_TYPE_GIFTS) {
                        args.putBoolean("allowMiniapps", true);
                    }
                    GroupCreateActivity fragment = new GroupCreateActivity(args);
                    fragment.setDelegate((premium, miniapps, ids) -> {
                        for (Long id1 : ids) {
                            if (uidArray.contains(id1)) {
                                continue;
                            }
                            uidArray.add(id1);
                        }
                        updateRows();
                        if (delegate != null) {
                            delegate.didUpdateUserList(uidArray, true);
                        }
                    });
                    presentFragment(fragment);
                }
            } else if (position >= usersStartRow && position < usersEndRow) {
                if (currentType == TYPE_BLOCKED) {
                    Bundle args = new Bundle();
                    long uid = blockedPeerAt(position);
                    if (!selectedBlocked.isEmpty()) {
                        toggleBlockedSelection(uid);
                        return;
                    }
                    if (uid > 0) args.putLong("user_id", uid);
                    else args.putLong("chat_id", -uid);
                    presentFragment(new ProfileActivity(args));
                } else {
                    Bundle args = new Bundle();
                    long uid = uidArray.get(position - usersStartRow);
                    if (DialogObject.isUserDialog(uid)) {
                        args.putLong("user_id", uid);
                    } else {
                        args.putLong("chat_id", -uid);
                    }
                    presentFragment(new ProfileActivity(args));
                }
            }
        });

        listView.setOnItemLongClickListener((view, position) -> {
            if (bulkLoading || bulkRunning) return false;
            if (position >= usersStartRow && position < usersEndRow) {
                if (currentType == TYPE_BLOCKED) {
                    toggleBlockedSelection(blockedPeerAt(position));
                } else {
                    showUnblockAlert(uidArray.get(position - usersStartRow), view);
                }
                return true;
            }
            return false;
        });

        if (currentType == TYPE_BLOCKED) {
            listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                    if (bulkLoading || bulkRunning || !blockedQuery.isEmpty() || blockedCategories != ALL_BLOCKED_CATEGORIES || getMessagesController().blockedEndReached) {
                        return;
                    }
                    int firstVisibleItem = layoutManager.findFirstVisibleItemPosition();
                    int visibleItemCount = Math.abs(layoutManager.findLastVisibleItemPosition() - firstVisibleItem) + 1;
                    int totalItemCount = recyclerView.getAdapter().getItemCount();
                    if (visibleItemCount > 0) {
                        if (layoutManager.findLastVisibleItemPosition() >= totalItemCount - 10) {
                            getMessagesController().getBlockedPeers(false);
                        }
                    }
                }
            });

            if (getMessagesController().totalBlockedCount < 0) {
                emptyView.showProgress();
                if (!getMessagesController().loadingBlockedPeers) getMessagesController().getBlockedPeers(true);
            } else {
                emptyView.showTextView();
            }
        }

        updateRows();
        return fragmentView;
    }

    public void setDelegate(PrivacyActivityDelegate privacyActivityDelegate) {
        delegate = privacyActivityDelegate;
    }

    private void showUnblockAlert(Long uid, View view) {
        if (getParentActivity() == null || bulkLoading || bulkRunning) {
            return;
        }
        ItemOptions.makeOptions(this, view)
            .setScrimViewBackground(new ColorDrawable(Theme.getColor(Theme.key_windowBackgroundWhite)))
            .addIf(currentType == TYPE_BLOCKED, 0, LocaleController.getString(R.string.Unblock), () -> getMessagesController().unblockPeer(uid))
            .addIf(currentType != TYPE_BLOCKED, currentType == TYPE_PRIVACY ? R.drawable.msg_user_remove : 0, LocaleController.getString(R.string.Remove), true, () -> {
                uidArray.remove(uid);
                updateRows();
                if (delegate != null) {
                    delegate.didUpdateUserList(uidArray, false);
                }
                if (uidArray.isEmpty()) {
                    finishFragment();
                }
            })
            .setMinWidth(190)
            .show();
    }

    private static String bulkText(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    private String bulkTitle() {
        return bulkText("Разблокировать всех", "Unblock all");
    }

    /** Same folder-aware, local-only multi-chat selector as other OriGram peer pickers. */
    private void openBlockPeerPicker() {
        if (getParentActivity() == null || bulkLoading || bulkRunning) return;
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putBoolean("oriGramBlockPeerSelection", true);
        args.putBoolean("resetDelegate", false);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowGlobalSearch", true);
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
        args.putString("oriGramAvatarSelectionTitle", LocaleController.getString(R.string.BlockUser));
        DialogsActivity picker = new DialogsActivity(args);
        picker.setCurrentAccount(currentAccount);
        picker.setResourceProvider(getResourceProvider());
        final boolean[] confirming = {false};
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (confirming[0] || fragment.getParentActivity() == null) return false;
            java.util.LinkedHashSet<Long> eligible = new java.util.LinkedHashSet<>();
            for (org.telegram.messenger.MessagesStorage.TopicKey key : dids) {
                if (picker.canSelectOriGramBlockPeer(key.dialogId)) eligible.add(key.dialogId);
            }
            if (eligible.isEmpty()) return false;
            confirming[0] = true;
            AlertDialog alert = new AlertDialog.Builder(fragment.getParentActivity(), getResourceProvider())
                    .setTitle(LocaleController.getString(R.string.BlockUser))
                    .setMessage(bulkText("Заблокировать выбранные чаты? Количество: ",
                            "Block the selected chats? Count: ") + eligible.size())
                    .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                    .setPositiveButton(LocaleController.getString(R.string.BlockContact), (dialog, which) -> {
                        if (bulkDestroyed) return;
                        for (long id : eligible) {
                            if (picker.canSelectOriGramBlockPeer(id)) getMessagesController().blockPeer(id);
                        }
                        picker.finishFragment();
                    }).create();
            alert.setOnDismissListener(dialog -> confirming[0] = false);
            if (fragment.showDialog(alert) == null) alert.show();
            alert.redPositive();
            return false;
        });
        BaseFragment.BottomSheetParams params = new BaseFragment.BottomSheetParams();
        params.occupyNavigationBar = true;
        params.allowNestedScroll = false;
        showAsSheet(picker, params);
    }

    private void confirmBulkUnblock() {
        if (getParentActivity() == null || bulkLoading || bulkRunning) return;
        if (getMessagesController().totalBlockedCount == 0) {
            showBulkMessage(LocaleController.getString(R.string.NoBlocked));
            return;
        }
        AlertDialog alert = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
            .setTitle(bulkTitle())
            .setMessage(bulkText("Разблокировать всех из чёрного списка? Они снова смогут связываться с вами согласно настройкам приватности.",
                    "Unblock everyone on the list? They may contact you again, subject to your privacy settings."))
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .setPositiveButton(LocaleController.getString(R.string.Unblock), (dialog, which) -> {
                if (bulkDestroyed || bulkLoading || bulkRunning) return;
                selectedBlocked.clear();
                bulkLoading = true;
                updateRows();
                continueBulkLoad();
            }).create();
        showDialog(alert);
        alert.redPositive();
    }

    private void continueBulkLoad() {
        if (!bulkLoading || bulkDestroyed) return;
        MessagesController controller = getMessagesController();
        if (controller.loadingBlockedPeers) return;
        if (!controller.blockedEndReached && (controller.totalBlockedCount < 0 ||
                controller.blockePeers.size() < controller.totalBlockedCount)) {
            controller.getBlockedPeers(controller.totalBlockedCount < 0);
            return;
        }
        bulkPeers.clear();
        for (int i = 0; i < controller.blockePeers.size(); i++) {
            bulkPeers.add(controller.blockePeers.keyAt(i));
        }
        bulkLoading = false;
        if (bulkPeers.isEmpty()) {
            showBulkMessage(bulkText("Нет подходящих аккаунтов", "No matching accounts"));
            updateRows();
            return;
        }
        bulkRunning = true;
        bulkIndex = bulkSucceeded = bulkFailed = 0;
        updateRows();
        unblockNextPeer();
    }

    private void unblockNextPeer() {
        if (bulkDestroyed) { bulkRunning = false; return; }
        if (bulkIndex >= bulkPeers.size()) {
            bulkRunning = false;
            showBulkMessage(bulkText("Разблокировано: ", "Unblocked: ") + bulkSucceeded +
                (bulkFailed > 0 ? bulkText(" · Не удалось: ", " · Failed: ") + bulkFailed : ""));
            updateRows();
            getMessagesController().getBlockedPeers(true);
            return;
        }
        long id = bulkPeers.get(bulkIndex++);
        getMessagesController().unblockPeerConfirmed(id, ok -> {
            if (ok) bulkSucceeded++;
            else bulkFailed++;
            AndroidUtilities.runOnUIThread(this::unblockNextPeer, 100);
        });
    }

    private void showBulkMessage(String message) {
        if (!bulkDestroyed && getParentActivity() != null) {
            Toast.makeText(getParentActivity(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private long blockedPeerAt(int position) {
        return blockedMatches.get(position - usersStartRow);
    }

    private void setBlockedQuery(String query) {
        blockedQuery = query.trim().toLowerCase(Locale.ROOT);
        selectedBlocked.clear();
        if (emptyView == null) return;
        updateRows();
        if (layoutManager != null) layoutManager.scrollToPositionWithOffset(0, 0);
        loadMoreBlockedForSearch();
    }

    private void loadMoreBlockedForSearch() {
        MessagesController controller = getMessagesController();
        if (!bulkLoading && !bulkRunning && blockedCategories != 0 && (!blockedQuery.isEmpty() || blockedCategories != ALL_BLOCKED_CATEGORIES) && !controller.blockedEndReached && !controller.loadingBlockedPeers) {
            controller.getBlockedPeers(controller.totalBlockedCount < 0);
        }
    }

    private int blockedCategory(long id) {
        if (id > 0) {
            TLGen_User user = getMessagesController().getUser(id);
            if (user != null && UserObject.isDeleted(user)) return 4;
            if (user != null && user.bot) return 2;
            return 1;
        }
        TLGen_Chat chat = getMessagesController().getChat(-id);
        return chat != null && ChatObject.isChannel(chat) && !chat.megagroup ? 16 : 8;
    }

    private void toggleBlockedCategory(int category) {
        if (bulkLoading || bulkRunning) return;
        ArrayList<String> before = blockedRowKeys();
        blockedCategories ^= category;
        selectedBlocked.clear();
        // Keep the existing filter views attached so their color/press animations can finish.
        for (int i = 0; listView != null && i < listView.getChildCount(); i++) {
            View child = listView.getChildAt(i);
            if (child instanceof BlockedFilters) ((BlockedFilters) child).bind();
        }
        dispatchBlockedCategoryDiff = true;
        try {
            updateRows();
        } finally {
            dispatchBlockedCategoryDiff = false;
        }
        if (listViewAdapter != null) {
            ArrayList<String> after = blockedRowKeys();
            DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override public int getOldListSize() { return before.size(); }
                @Override public int getNewListSize() { return after.size(); }
                @Override public boolean areItemsTheSame(int oldPos, int newPos) {
                    return before.get(oldPos).equals(after.get(newPos));
                }
                @Override public boolean areContentsTheSame(int oldPos, int newPos) {
                    return !after.get(newPos).equals("header") && !after.get(newPos).startsWith("peer:");
                }
            }, true).dispatchUpdatesTo(listViewAdapter);
        }
        loadMoreBlockedForSearch();
    }

    private ArrayList<String> blockedRowKeys() {
        ArrayList<String> keys = new ArrayList<>();
        for (int i = 0; i < rowCount; i++) {
            if (i >= usersStartRow && i < usersEndRow) keys.add("peer:" + blockedPeerAt(i));
            else if (i == unblockAllRow) keys.add("all");
            else if (i == blockUserRow) keys.add("block");
            else if (i == blockUserDetailRow) keys.add("info");
            else if (i == blockedFiltersRow) keys.add("filters");
            else if (i == usersHeaderRow) keys.add("header");
            else if (i == blockedEmptyRow) keys.add("empty");
            else keys.add("detail:" + i);
        }
        return keys;
    }

    private void toggleBlockedSelection(long id) {
        if (bulkLoading || bulkRunning) return;
        if (!selectedBlocked.add(id)) selectedBlocked.remove(id);
        updateRows();
    }

    private void updateBlockedActionMode() {
        if (currentType != TYPE_BLOCKED || simpleActionBar == null || !simpleActionBar.actionModeIsExist()) return;
        int count = selectedBlocked.size();
        boolean shown = simpleActionBar.isActionModeShowed();
        if (count > 0 && !bulkLoading && !bulkRunning) {
            simpleActionBar.setActionModeCount(count, shown);
            if (!shown) simpleActionBar.showActionMode();
        } else if (shown) {
            simpleActionBar.hideActionMode();
        }
    }

    private void confirmSelectedBlocked() {
        if (selectedBlocked.isEmpty() || bulkLoading || bulkRunning || getParentActivity() == null) return;
        final ArrayList<Long> selected = new ArrayList<>(selectedBlocked);
        AlertDialog alert = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(bulkText("Разблокировать выбранных", "Unblock selected"))
                .setMessage(bulkText("Разблокировать выбранные аккаунты? ", "Unblock selected accounts? ") + selected.size())
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .setPositiveButton(LocaleController.getString(R.string.Unblock), (dialog, which) -> {
                    if (bulkDestroyed || bulkLoading || bulkRunning) return;
                    bulkPeers.clear();
                    bulkPeers.addAll(selected);
                    selectedBlocked.clear();
                    bulkRunning = true;
                    bulkIndex = bulkSucceeded = bulkFailed = 0;
                    updateRows();
                    unblockNextPeer();
                }).create();
        showDialog(alert);
        alert.redPositive();
    }

    private boolean matches(String text, String query) {
        if (text == null) return false;
        String value = text.toLowerCase(Locale.ROOT);
        return value.contains(query) || LocaleController.getInstance().getTranslitString(value).contains(query);
    }

    private boolean matchesBlockedPeer(long id) {
        String usernameQuery = blockedQuery.startsWith("@") ? blockedQuery.substring(1) : blockedQuery;
        if (usernameQuery.isEmpty()) return false;
        if (id > 0) {
            TLGen_User user = getMessagesController().getUser(id);
            if (user == null) return false;
            if (matches(UserObject.getUserName(user), blockedQuery) ||
                matches(UserObject.getPublicUsername(user), usernameQuery)) return true;
            if (user.usernames != null) {
                for (TLGen_Username name : user.usernames) {
                    if (matches(name.username, usernameQuery)) return true;
                }
            }
            String phone = blockedQuery.replaceAll("[^0-9]", "");
            return !phone.isEmpty() && blockedQuery.matches("[+0-9 ()-]+")
                && user.phone != null && user.phone.contains(phone);
        }
        TLGen_Chat chat = getMessagesController().getChat(-id);
        if (chat == null) return false;
        if (matches(chat.title, blockedQuery) || matches(ChatObject.getPublicUsername(chat), usernameQuery)) return true;
        if (chat.usernames != null) {
            for (TLGen_Username name : chat.usernames) {
                if (matches(name.username, usernameQuery)) return true;
            }
        }
        return false;
    }

    private void updateRows() {
        rowCount = 0;
        blockUserRow = -1;
        usersHeaderRow = -1;
        blockUserDetailRow = -1;
        deleteAllRow = -1;
        unblockAllRow = -1;
        usersStartRow = usersEndRow = usersDetailRow = -1;
        blockedFiltersRow = blockedEmptyRow = -1;
        if (currentType == TYPE_BLOCKED) {
            MessagesController controller = getMessagesController();
            blockedMatches.clear();
            for (int i = 0; i < controller.blockePeers.size(); i++) {
                long id = controller.blockePeers.keyAt(i);
                if ((blockedCategories & blockedCategory(id)) != 0 &&
                        (blockedQuery.isEmpty() || matchesBlockedPeer(id))) blockedMatches.add(id);
            }
            selectedBlocked.retainAll(blockedMatches);
            if (blockedQuery.isEmpty()) {
                unblockAllRow = rowCount++;
                blockUserRow = rowCount++;
                blockUserDetailRow = rowCount++;
            }
            blockedFiltersRow = rowCount++;
            usersHeaderRow = rowCount++;
            usersStartRow = rowCount;
            rowCount += blockedMatches.size();
            usersEndRow = rowCount;
            if (blockedMatches.isEmpty()) blockedEmptyRow = rowCount++;
            usersDetailRow = rowCount++;
            updateBlockedActionMode();
            if (listViewAdapter != null && !dispatchBlockedCategoryDiff) listViewAdapter.notifyDataSetChanged();
            return;
        }
        if (!blockedUsersActivity || getMessagesController().totalBlockedCount >= 0) {
            if (currentType == TYPE_BLOCKED) {
                unblockAllRow = rowCount++;
            }
            blockUserRow = rowCount++;
            if (currentType == TYPE_BLOCKED) {
                blockUserDetailRow = rowCount++;
            }

            int count;
            if (currentType == TYPE_BLOCKED) {
                count = getMessagesController().blockePeers.size();
            } else {
                count = uidArray.size();
            }
            if (count != 0) {
                if (currentType == TYPE_BLOCKED) {
                    usersHeaderRow = rowCount++;
                }
                usersStartRow = rowCount;
                rowCount += count;
                usersEndRow = rowCount;
                usersDetailRow = rowCount++;
                if (currentType != TYPE_BLOCKED) {
                    deleteAllRow = rowCount++;
                }
            } else {
                usersHeaderRow = -1;
                usersStartRow = -1;
                usersEndRow = -1;
                usersDetailRow = -1;
                deleteAllRow = -1;
            }


        }
        if (listViewAdapter != null) {
            listViewAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.updateInterfaces) {
            int mask = (Integer) args[0];
            if ((mask & MessagesController.UPDATE_MASK_AVATAR) != 0 || (mask & MessagesController.UPDATE_MASK_NAME) != 0) {
                if (currentType == TYPE_BLOCKED) updateRows();
                else updateVisibleRows(mask);
            }
        } else if (id == NotificationCenter.blockedUsersDidLoad) {
            if (emptyView == null) return;
            updateRows();
            boolean failed = args.length > 0 && Boolean.FALSE.equals(args[0]);
            if (bulkLoading) {
                if (failed) {
                    bulkLoading = false;
                    showBulkMessage(bulkText("Не удалось загрузить весь список", "Could not load the complete list"));
                    updateRows();
                } else {
                    continueBulkLoad();
                }
            } else if (failed) {
                emptyView.showTextView();
            } else {
                loadMoreBlockedForSearch();
            }
        }
    }

    private void updateVisibleRows(int mask) {
        if (listView == null) {
            return;
        }
        int count = listView.getChildCount();
        for (int a = 0; a < count; a++) {
            View child = listView.getChildAt(a);
            if (child instanceof ManageChatUserCell) {
                ((ManageChatUserCell) child).update(mask);
            }
        }
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (currentType == TYPE_BLOCKED && !selectedBlocked.isEmpty()) {
            if (invoked) {
                selectedBlocked.clear();
                updateRows();
            }
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listViewAdapter != null) {
            updateRows();
            loadMoreBlockedForSearch();
        }
    }

    private int dp(float value) {
        return AndroidUtilities.dp(value);
    }

    private TextView blockedCaption(Context context) {
        TextView text = new TextView(context);
        text.setGravity(Gravity.CENTER);
        text.setTextSize(12);
        text.setPadding(dp(12), dp(6), dp(12), dp(6));
        ThemeBind.textColor(text, Theme.key_windowBackgroundWhiteGrayText);
        text.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        return text;
    }

    private final class BlockedFilters extends LinearLayout {
        final OriGramToggleButton[] buttons = new OriGramToggleButton[5];
        BlockedFilters(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(OriGramSettingsCapsules.ROW_SIDE_DP), 0, dp(OriGramSettingsCapsules.ROW_SIDE_DP), 0);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            TextView title = OriGramSettingsCapsules.heading(context, getResourceProvider(), bulkText("Категории", "Categories"));
            title.setTextSize(12);
            String[] labels = {bulkText("Люди", "People"), bulkText("Боты", "Bots"),
                    bulkText("Удалённые", "Deleted"), bulkText("Группы", "Groups"), bulkText("Каналы", "Channels")};
            int[] icons = {R.drawable.msg_contacts, R.drawable.origram_filter_bots, R.drawable.msg_delete,
                    R.drawable.msg_groups, R.drawable.msg_channel};
            // Keep the longer category label in the wider two-button row.
            // Category indices remain unchanged for the persisted filter mask.
            int[][] layout = {{0, 1, 3}, {4, 2}};
            View[] rows = new View[layout.length];
            for (int line = 0; line < layout.length; line++) {
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(HORIZONTAL);
                rows[line] = row;
                addView(row, new LinearLayout.LayoutParams(-1, -2));
                for (int column = 0; column < layout[line].length; column++) {
                    int i = layout[line][column];
                    final int category = 1 << i;
                    OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(),
                            labels[i]);
                    button.setTextSize(12);
                    button.setLabelIcon(icons[i]);
                    button.setContentDescription(labels[i]);
                    button.setPadding(dp(4), dp(6), dp(4), dp(6));
                    button.setMinHeight(dp(40));
                    button.setOnClickListener(v -> toggleBlockedCategory(category));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    if (column > 0) lp.leftMargin = dp(OriGramSettingsCapsules.ROW_SIDE_DP);
                    row.addView(button, lp);
                    buttons[i] = button;
                }
            }
            OriGramSettingsCapsules.wrap(this, getResourceProvider(), title, rows);
        }
        void bind() {
            for (int i = 0; i < buttons.length; i++) {
                buttons[i].setChecked((blockedCategories & (1 << i)) != 0);
                buttons[i].setEnabled(!bulkLoading && !bulkRunning);
            }
        }
    }

    private final class BlockedAction extends FrameLayout {
        private OriGramActionButton button;
        private int boundPosition = -1;
        BlockedAction(Context context) {
            super(context);
            OriGramSettingsCapsules.applyRowInsets(this, OriGramSettingsCapsules.ROW_HALF_GAP_DP,
                    OriGramSettingsCapsules.ROW_HALF_GAP_DP);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        }
        void bind(int position) {
            if (button == null || boundPosition != position) {
                removeAllViews();
                boolean destructive = position == unblockAllRow;
                button = new OriGramActionButton(getContext(), getResourceProvider(), destructive
                        ? OriGramActionButton.Kind.DESTRUCTIVE : OriGramActionButton.Kind.ACTION, "");
                button.setTextSize(13);
                button.setOnClickListener(v -> {
                    if (bulkLoading || bulkRunning) return;
                    if (boundPosition == blockUserRow) openBlockPeerPicker();
                    else if (boundPosition == unblockAllRow) confirmBulkUnblock();
                });
                addView(button, new FrameLayout.LayoutParams(-1, -2));
            }
            boundPosition = position;
            boolean block = position == blockUserRow;
            button.setText(block ? LocaleController.getString(R.string.BlockUser) : bulkTitle());
            OriGramInlineLabelIcon.apply(button, block ? R.drawable.msg_contact_add : R.drawable.menu_unlock);
            button.setEnabled(!bulkLoading && !bulkRunning);
            button.setAlpha(bulkLoading || bulkRunning ? .5f : 1f);
        }
    }

    private final class BlockedTile extends FrameLayout {
        final LinearLayout card;
        final BackupImageView avatar;
        final AvatarDrawable placeholder;
        final TextView name;
        final ImageView status;
        final CheckBox2 checkBox;
        long peerId;
        boolean bound;
        BlockedTile(Context context) {
            super(context);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            card = new LinearLayout(context) {
                private final OriGramPressMotion press = new OriGramPressMotion(this);
                @Override public void setPressed(boolean value) {
                    super.setPressed(value);
                    if (press != null) press.setPressed(value && isEnabled());
                }
                @Override public void draw(android.graphics.Canvas canvas) {
                    if (press == null) { super.draw(canvas); return; }
                    int save = press.begin(canvas, .045f);
                    super.draw(canvas);
                    canvas.restoreToCount(save);
                }
                @Override protected void onDetachedFromWindow() {
                    press.reset();
                    super.onDetachedFromWindow();
                }
            };
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(5), dp(6), dp(5), dp(6));
            FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(-1, -1);
            int horizontal = dp(OriGramSettingsCapsules.GRID_CARD_HORIZONTAL_DP);
            int vertical = dp(OriGramSettingsCapsules.GRID_CARD_VERTICAL_DP);
            cardParams.setMargins(horizontal, vertical, horizontal, vertical);
            addView(card, cardParams);
            placeholder = new AvatarDrawable(getResourceProvider());
            avatar = new BackupImageView(context);
            avatar.setRoundRadius(dp(29));
            name = new TextView(context);
            name.setTextSize(12);
            name.setTypeface(AndroidUtilities.bold());
            OriGramSettingsCapsules.configureGridPreviewTitle(name);
            ThemeBind.textColor(name, Theme.key_windowBackgroundWhiteBlackText);
            card.addView(name, new LinearLayout.LayoutParams(-1, dp(34)));
            int gap = dp(OriGramSettingsCapsules.GRID_PREVIEW_GAP_DP);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(58), dp(58));
            ap.topMargin = ap.bottomMargin = gap;
            card.addView(avatar, ap);
            status = new ImageView(context);
            status.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(status, new LinearLayout.LayoutParams(dp(16), dp(16)));
            checkBox = new CheckBox2(context, 21);
            checkBox.setDrawUnchecked(false);
            checkBox.setDrawBackgroundAsArc(7);
            checkBox.setColor(Theme.key_checkbox, Theme.key_checkbox, Theme.key_checkboxCheck);
            checkBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP | Gravity.RIGHT);
            cp.topMargin = dp(7);
            cp.rightMargin = dp(7);
            addView(checkBox, cp);
        }
        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = View.MeasureSpec.getSize(widthSpec);
            int horizontal = dp(OriGramSettingsCapsules.GRID_CARD_HORIZONTAL_DP);
            int vertical = dp(OriGramSettingsCapsules.GRID_CARD_VERTICAL_DP);
            int gap = dp(OriGramSettingsCapsules.GRID_PREVIEW_GAP_DP);
            int size = Math.max(1, Math.min(dp(58), width - 2 * horizontal - card.getPaddingLeft() - card.getPaddingRight()));
            ViewGroup.LayoutParams avatarParams = avatar.getLayoutParams();
            avatarParams.width = avatarParams.height = size;
            avatar.setRoundRadius(size / 2);
            int titleHeight = OriGramSettingsCapsules.gridPreviewTitleHeight(name);
            name.getLayoutParams().height = titleHeight;
            FrameLayout.LayoutParams cp = (FrameLayout.LayoutParams) checkBox.getLayoutParams();
            cp.topMargin = vertical + card.getPaddingTop() + titleHeight + gap;
            int height = 2 * vertical + card.getPaddingTop() + card.getPaddingBottom()
                    + titleHeight + size + 2 * gap + dp(16);
            super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        }
        private void setPeerType(int icon, CharSequence label) {
            OriGramInlineLabelIcon.setImage(status, icon);
            status.setColorFilter(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
            status.setContentDescription(label);
        }
        void bind(long id) {
            boolean animate = bound && peerId == id;
            peerId = id;
            bound = true;
            boolean selected = selectedBlocked.contains(id);
            card.setBackground(OriGramSettingsCapsules.gridCardBackground(getResourceProvider()));
            checkBox.setColor(Theme.key_checkbox, Theme.key_checkbox, Theme.key_checkboxCheck);
            checkBox.setChecked(selected, animate);
            setSelected(selected);
            TLGen_User user = id > 0 ? getMessagesController().getUser(id) : null;
            TLGen_Chat chat = id < 0 ? getMessagesController().getChat(-id) : null;
            if (user != null) {
                placeholder.setInfo(currentAccount, user);
                avatar.setForUserOrChat(user, placeholder);
                name.setText(UserObject.getUserName(user));
                if (UserObject.isDeleted(user)) {
                    setPeerType(R.drawable.msg_delete, bulkText("Удалённый", "Deleted"));
                } else if (user.bot) {
                    setPeerType(R.drawable.origram_filter_bots, LocaleController.getString(R.string.Bot));
                } else {
                    setPeerType(R.drawable.msg_contacts, bulkText("Пользователь", "User"));
                }
            } else if (chat != null) {
                placeholder.setInfo(currentAccount, chat);
                avatar.setForUserOrChat(chat, placeholder);
                name.setText(chat.title);
                boolean channel = blockedCategory(id) == 16;
                setPeerType(channel ? R.drawable.msg_channel : R.drawable.msg_groups,
                        channel ? bulkText("Канал", "Channel") : bulkText("Группа", "Group"));
            } else {
                placeholder.setInfo(id);
                avatar.setImageDrawable(placeholder);
                name.setText(Long.toString(id));
                setPeerType(R.drawable.msg2_help, bulkText("Неизвестный", "Unknown"));
            }
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int viewType = holder.getItemViewType();
            return !bulkLoading && !bulkRunning && (viewType == 0 || viewType == 2 || viewType == 4 || viewType == 5 ||
                    viewType == TYPE_BLOCKED_TILE || viewType == TYPE_BLOCKED_FILTERS);
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case TYPE_BLOCKED_FILTERS:
                    view = new BlockedFilters(mContext);
                    break;
                case TYPE_BLOCKED_TILE:
                    view = new BlockedTile(mContext);
                    break;
                case TYPE_BLOCKED_CAPTION:
                case TYPE_BLOCKED_EMPTY:
                    view = blockedCaption(mContext);
                    break;
                case 0:
                    view = new ManageChatUserCell(mContext, 7, 6, true);
                    ((ManageChatUserCell) view).setDelegate((cell, click) -> {
                        if (click) {
                            showUnblockAlert((Long) cell.getTag(), cell);
                        }
                        return true;
                    });
                    break;
                case 1:
                    view = new TextInfoPrivacyCell(mContext);
                    break;
                case 2:
                    view = new ManageChatTextCell(mContext);
                    break;
                case 3:
                default:
                    HeaderCell headerCell = new HeaderCell(mContext, Theme.key_windowBackgroundWhiteBlueHeader, 21, 11, false);
                    headerCell.setHeight(43);
                    view = headerCell;
                    break;
                case 5:
                    view = new BlockedAction(mContext);
                    break;
                case 4:
                    TextCell textCell = new TextCell(parent.getContext());
                    textCell.setText(LocaleController.getString(R.string.NotificationsDeleteAllException), false);
                    textCell.setColors(-1, Theme.key_text_RedRegular);
                    view = textCell;
                    break;
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case TYPE_BLOCKED_FILTERS:
                    ((BlockedFilters) holder.itemView).bind();
                    break;
                case TYPE_BLOCKED_TILE:
                    ((BlockedTile) holder.itemView).bind(blockedPeerAt(position));
                    break;
                case TYPE_BLOCKED_CAPTION: {
                    TextView label = (TextView) holder.itemView;
                    if (position == blockUserDetailRow) {
                        label.setText(bulkText("Не могут писать вам, приглашать в группы и видеть фото, истории и время последнего захода.",
                                "Cannot message you, invite you to groups, or see your photo, stories and last seen."));
                    } else if (position == usersHeaderRow) {
                        int total = getMessagesController().totalBlockedCount;
                        if (blockedCategories == ALL_BLOCKED_CATEGORIES && blockedQuery.isEmpty() && total >= 0) {
                            label.setText(bulkText("Заблокировано: ", "Blocked: ") + total);
                        } else {
                            label.setText(bulkText("Показано: ", "Shown: ") + blockedMatches.size() + (total >= 0 ? " / " + total : ""));
                        }
                    } else {
                        label.setText("");
                    }
                    break;
                }
                case TYPE_BLOCKED_EMPTY: {
                    TextView label = (TextView) holder.itemView;
                    boolean loading = blockedCategories != 0 && !getMessagesController().blockedEndReached
                            && getMessagesController().loadingBlockedPeers;
                    label.setText(blockedCategories == 0 ? bulkText("Выберите категории", "Select categories")
                            : loading ? bulkText("Загрузка…", "Loading…")
                            : blockedCategories == ALL_BLOCKED_CATEGORIES && blockedQuery.isEmpty()
                            ? LocaleController.getString(R.string.NoBlocked) : LocaleController.getString(R.string.NoResult));
                    break;
                }
                case 5:
                    ((BlockedAction) holder.itemView).bind(position);
                    break;
                case 0:
                    ManageChatUserCell userCell = (ManageChatUserCell) holder.itemView;
                    long uid;
                    if (currentType == TYPE_BLOCKED) {
                        uid = blockedPeerAt(position);
                    } else {
                        uid = uidArray.get(position - usersStartRow);
                    }
                    userCell.setTag(uid);
                    if (uid > 0) {
                        TLGen_User user = getMessagesController().getUser(uid);
                        if (user != null) {
                            String number;
                            if (user.bot) {
                                number = LocaleController.getString(R.string.Bot).substring(0, 1).toUpperCase() + LocaleController.getString(R.string.Bot).substring(1);
                            } else if (user.phone != null && user.phone.length() != 0) {
                                number = PhoneFormat.getInstance().format("+" + user.phone);
                            } else {
                                number = LocaleController.getString(R.string.NumberUnknown);
                            }
                            userCell.setData(user, null, number, position != usersEndRow - 1);
                        }
                    } else {
                        TLGen_Chat chat = getMessagesController().getChat(-uid);
                        if (chat != null) {
                            String subtitle;
                            if (chat.participants_count != 0) {
                                subtitle = LocaleController.formatPluralString("Members", chat.participants_count);
                            } else if (chat.has_geo) {
                                subtitle = LocaleController.getString(R.string.MegaLocation);
                            } else if (!ChatObject.isPublic(chat)) {
                                subtitle = LocaleController.getString(R.string.MegaPrivate);
                            } else {
                                subtitle = LocaleController.getString(R.string.MegaPublic);
                            }
                            userCell.setData(chat, null, subtitle, position != usersEndRow - 1);
                        }
                    }
                    break;
                case 1:
                    TextInfoPrivacyCell privacyCell = (TextInfoPrivacyCell) holder.itemView;
                    if (position == blockUserDetailRow) {
                        if (currentType == TYPE_BLOCKED) {
                            privacyCell.setFixedSize(0);
                            privacyCell.setText(LocaleController.getString(R.string.BlockedUsersInfo));
                        } else {
                            privacyCell.setFixedSize(8);
                            privacyCell.setText(null);
                        }
                    } else if (position == usersDetailRow) {
                        privacyCell.setFixedSize(12);
                        privacyCell.setText("");
                    }
                    break;
                case 2:
                    ManageChatTextCell actionCell = (ManageChatTextCell) holder.itemView;
                    actionCell.setColors(Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteBlueButton);
                    if (currentType == TYPE_BLOCKED) {
                        actionCell.setText(LocaleController.getString(R.string.BlockUser), null, R.drawable.msg_contact_add, false);
                    } else {
                        actionCell.setText(LocaleController.getString(R.string.PrivacyAddAnException), null, R.drawable.msg_contact_add, uidArray.size() > 0);
                    }
                    break;
                case 3:
                    HeaderCell headerCell = (HeaderCell) holder.itemView;
                    if (position == usersHeaderRow) {
                        if (currentType == TYPE_BLOCKED) {
                            headerCell.setText(LocaleController.formatPluralString("BlockedUsersCount", getMessagesController().totalBlockedCount));
                        } else {
                            headerCell.setText(LocaleController.getString(R.string.PrivacyExceptions));
                        }
                    }
                    break;
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (currentType == TYPE_BLOCKED) {
                if (position == unblockAllRow || position == blockUserRow) return 5;
                if (position == blockedFiltersRow) return TYPE_BLOCKED_FILTERS;
                if (position == blockedEmptyRow) return TYPE_BLOCKED_EMPTY;
                if (position >= usersStartRow && position < usersEndRow) return TYPE_BLOCKED_TILE;
                return TYPE_BLOCKED_CAPTION;
            } else if (position == deleteAllRow) {
                return 4;
            } else if (position == usersHeaderRow) {
                return 3;
            } else if (position == blockUserRow) {
                return 2;
            } else if (position == blockUserDetailRow || position == usersDetailRow) {
                return 1;
            } else {
                return 0;
            }
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::cellDelegateThemeColors;



        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{ManageChatUserCell.class, ManageChatTextCell.class, HeaderCell.class, TextView.class}, null, null, null, Theme.key_windowBackgroundWhite));

//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));


        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_TEXTCOLOR, null, null, null, null, Theme.key_emptyListPlaceholder));
        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_PROGRESSBAR, null, null, null, null, Theme.key_progressCircle));


        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{ManageChatUserCell.class}, new String[]{"statusColor"}, null, null, cellDelegate, Theme.key_windowBackgroundWhiteGrayText));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{ManageChatUserCell.class}, new String[]{"statusOnlineColor"}, null, null, cellDelegate, Theme.key_windowBackgroundWhiteBlueText));



        return themeDescriptions;
    }

    @Nullable
    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onThemeColorsChanged() {
        try {
            if (emptyView != null) {
                emptyView.setProgressBarColor(Theme.getColor(Theme.key_progressCircle));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        try {
            super.onThemeColorsChanged();
            cellDelegateThemeColors();
            if (currentType == TYPE_BLOCKED && listViewAdapter != null) listViewAdapter.notifyDataSetChanged();
    
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void cellDelegateThemeColors() {
    }

    /** theme editor: colors this page shows (former ThemeDescription keys) */
    @Override
    public void addThemeColorKeys(HashSet<Integer> keys) {
        super.addThemeColorKeys(keys);
        keys.add(Theme.key_windowBackgroundWhiteBlueIcon);
        keys.add(Theme.key_windowBackgroundWhiteBlueButton);
        keys.add(Theme.key_windowBackgroundWhiteGrayIcon);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_avatar_backgroundPink);
        keys.add(Theme.key_avatar_backgroundBlue);
        keys.add(Theme.key_avatar_backgroundCyan);
        keys.add(Theme.key_avatar_backgroundGreen);
        keys.add(Theme.key_avatar_backgroundViolet);
        keys.add(Theme.key_avatar_backgroundOrange);
        keys.add(Theme.key_avatar_backgroundRed);
        keys.add(Theme.key_avatar_text);
        keys.add(Theme.key_windowBackgroundGrayShadow);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
