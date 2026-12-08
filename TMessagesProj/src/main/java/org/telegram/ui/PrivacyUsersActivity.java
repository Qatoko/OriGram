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
import org.telegram.tgnet.TLRPC;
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

import java.util.ArrayList;
import java.util.HashSet;

public class PrivacyUsersActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private RecyclerListView listView;
    private LinearLayoutManager layoutManager;
    private ListAdapter listViewAdapter;
    private EmptyTextProgressView emptyView;
    private String blockedQuery = "";
    private final ArrayList<Long> blockedMatches = new ArrayList<>();

    private int rowCount;
    private int blockUserRow;
    private int unblockAllRow = -1, unblockDeletedRow = -1;
    private boolean bulkLoading, bulkRunning, bulkDeletedOnly, bulkDestroyed;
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
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        emptyView = new EmptyTextProgressView(context);
        if (currentType == TYPE_BLOCKED) {
            emptyView.setText(LocaleController.getString(R.string.NoBlocked));
        } else {
            emptyView.setText(LocaleController.getString(R.string.NoContacts));
        }

        listView = new RecyclerListView(context);
        listView.setSections();
        listView.setItemSelectorColorProvider(position -> {
            if (position == deleteAllRow || position == unblockAllRow || position == unblockDeletedRow) {
                return Theme.multAlpha(Theme.getColor(Theme.key_text_RedRegular), .12f);
            }
            return null;
        });
        listView.setSectionsDrawBackground(true);
        listView.setEmptyView(emptyView);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(listViewAdapter = new ListAdapter(context));
        listView.setVerticalScrollbarPosition(LocaleController.isRTL ? RecyclerListView.SCROLLBAR_POSITION_LEFT : RecyclerListView.SCROLLBAR_POSITION_RIGHT);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView.setOnItemClickListener((view, position) -> {
            if (bulkLoading || bulkRunning) return;
            if (position == unblockAllRow || position == unblockDeletedRow) {
                confirmBulkUnblock(position == unblockDeletedRow);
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
                    presentFragment(new DialogOrContactPickerActivity());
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
                    showUnblockAlert(blockedPeerAt(position), view);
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
                    if (bulkLoading || bulkRunning || !blockedQuery.isEmpty() || getMessagesController().blockedEndReached) {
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

    private String bulkTitle(boolean deletedOnly) {
        return deletedOnly ? bulkText("Разблокировать удалённые", "Unblock deleted accounts")
            : bulkText("Разблокировать всех", "Unblock all");
    }

    private void confirmBulkUnblock(boolean deletedOnly) {
        if (getParentActivity() == null || bulkLoading || bulkRunning) return;
        if (getMessagesController().totalBlockedCount == 0) {
            showBulkMessage(LocaleController.getString(R.string.NoBlocked));
            return;
        }
        AlertDialog alert = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
            .setTitle(bulkTitle(deletedOnly))
            .setMessage(deletedOnly
                ? bulkText("Разблокировать все удалённые аккаунты? Остальные останутся в чёрном списке.",
                    "Unblock all deleted accounts? Other accounts will remain blocked.")
                : bulkText("Разблокировать всех из чёрного списка? Они снова смогут связываться с вами согласно настройкам приватности.",
                    "Unblock everyone on the list? They may contact you again, subject to your privacy settings."))
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .setPositiveButton(LocaleController.getString(R.string.Unblock), (dialog, which) -> {
                if (bulkDestroyed || bulkLoading || bulkRunning) return;
                bulkDeletedOnly = deletedOnly;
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
            long id = controller.blockePeers.keyAt(i);
            TLRPC.User user = id > 0 ? controller.getUser(id) : null;
            if (!bulkDeletedOnly || (user != null && UserObject.isDeleted(user))) bulkPeers.add(id);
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
        int index = position - usersStartRow;
        return blockedQuery.isEmpty() ? getMessagesController().blockePeers.keyAt(index) : blockedMatches.get(index);
    }

    private void setBlockedQuery(String query) {
        blockedQuery = query.trim().toLowerCase(Locale.ROOT);
        if (emptyView == null) return;
        updateRows();
        if (layoutManager != null) layoutManager.scrollToPositionWithOffset(0, 0);
        loadMoreBlockedForSearch();
    }

    private void loadMoreBlockedForSearch() {
        MessagesController controller = getMessagesController();
        if (!bulkLoading && !bulkRunning && !blockedQuery.isEmpty() && !controller.blockedEndReached && !controller.loadingBlockedPeers) {
            controller.getBlockedPeers(controller.totalBlockedCount < 0);
        }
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
            TLRPC.User user = getMessagesController().getUser(id);
            if (user == null) return false;
            if (matches(UserObject.getUserName(user), blockedQuery) ||
                matches(UserObject.getPublicUsername(user), usernameQuery)) return true;
            if (user.usernames != null) {
                for (TLRPC.TL_username name : user.usernames) {
                    if (matches(name.username, usernameQuery)) return true;
                }
            }
            String phone = blockedQuery.replaceAll("[^0-9]", "");
            return !phone.isEmpty() && blockedQuery.matches("[+0-9 ()-]+")
                && user.phone != null && user.phone.contains(phone);
        }
        TLRPC.Chat chat = getMessagesController().getChat(-id);
        if (chat == null) return false;
        if (matches(chat.title, blockedQuery) || matches(ChatObject.getPublicUsername(chat), usernameQuery)) return true;
        if (chat.usernames != null) {
            for (TLRPC.TL_username name : chat.usernames) {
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
        unblockAllRow = unblockDeletedRow = -1;
        usersStartRow = usersEndRow = usersDetailRow = -1;
        if (currentType == TYPE_BLOCKED && !blockedQuery.isEmpty()) {
            blockedMatches.clear();
            MessagesController controller = getMessagesController();
            for (int i = 0; i < controller.blockePeers.size(); i++) {
                long id = controller.blockePeers.keyAt(i);
                if (matchesBlockedPeer(id)) blockedMatches.add(id);
            }
            if (!blockedMatches.isEmpty()) {
                usersStartRow = 0;
                usersEndRow = rowCount = blockedMatches.size();
            }
            if (emptyView != null) {
                emptyView.setText(LocaleController.getString(R.string.NoResult));
                if (!controller.blockedEndReached) emptyView.showProgress();
                else emptyView.showTextView();
            }
            if (listViewAdapter != null) listViewAdapter.notifyDataSetChanged();
            return;
        }
        if (currentType == TYPE_BLOCKED && emptyView != null) {
            emptyView.setText(LocaleController.getString(R.string.NoBlocked));
            if (getMessagesController().totalBlockedCount < 0) emptyView.showProgress();
            else emptyView.showTextView();
        }
        if (!blockedUsersActivity || getMessagesController().totalBlockedCount >= 0) {
            if (currentType == TYPE_BLOCKED) {
                unblockAllRow = rowCount++;
                unblockDeletedRow = rowCount++;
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
                if (!blockedQuery.isEmpty()) updateRows();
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
    public void onResume() {
        super.onResume();
        if (listViewAdapter != null) {
            updateRows();
            loadMoreBlockedForSearch();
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
            return !bulkLoading && !bulkRunning && (viewType == 0 || viewType == 2 || viewType == 4 || viewType == 5);
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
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
                    TextView centered = new TextView(mContext);
                    centered.setGravity(Gravity.CENTER);
                    centered.setTextSize(16);
                    centered.setPadding(AndroidUtilities.dp(16), 0, AndroidUtilities.dp(16), 0);
                    centered.setMinHeight(AndroidUtilities.dp(48));
                    centered.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    view = centered;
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
                case 5:
                    TextView centered = (TextView) holder.itemView;
                    boolean block = position == blockUserRow;
                    centered.setText(block ? LocaleController.getString(R.string.BlockUser)
                        : bulkTitle(position == unblockDeletedRow));
                    centered.setTextColor(getThemedColor(block ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_text_RedRegular));
                    centered.setAlpha(bulkLoading || bulkRunning ? .5f : 1f);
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
                        TLRPC.User user = getMessagesController().getUser(uid);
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
                        TLRPC.Chat chat = getMessagesController().getChat(-uid);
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
            if (currentType == TYPE_BLOCKED && (position == unblockAllRow || position == unblockDeletedRow || position == blockUserRow)) {
                return 5;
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
