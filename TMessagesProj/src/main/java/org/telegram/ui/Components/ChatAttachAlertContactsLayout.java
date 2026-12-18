/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import org.telegram.messenger.FileLog;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.net.Uri;
import android.provider.ContactsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.EditText;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.PhoneFormat.PhoneFormat;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.support.LongSparseIntArray;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;


@SuppressLint("ViewConstructor")
public class ChatAttachAlertContactsLayout extends ChatAttachAlert.AttachAlertLayout implements ChatAttachAlert.SharedListHeight, Theme.Colorable, NotificationCenter.NotificationCenterDelegate {
    private final RecyclerListView listView;
    private final FillLastLinearLayoutManager layoutManager;
    private final HashMap<ListItemID, Object> selectedContacts = new HashMap<>();
    private final ArrayList<ListItemID> selectedContactsOrder = new ArrayList<>();
    private boolean sendPressed = false;
    private final ShareAdapter listAdapter;
    private final ShareSearchAdapter searchAdapter;
    private final EmptyTextProgressView emptyView;
    private final ActionBarMenuItem headerSearchItem;
    private boolean searching;
    private boolean returningFromFullscreen;
    // Temporary manual geometry also exists during an automatic-mode header drag.
    private int lockedItemTop = -1;
    private boolean heightLocked;
    private boolean openingHeightPending;
    private boolean automaticRestorePending;
    private int resizeAnchorPadding = -1;

    private PhonebookShareAlertDelegate delegate;

    private boolean multipleSelectionAllowed;

    public interface PhonebookShareAlertDelegate {
        void didSelectContact(TLRPC.User user, boolean notify, int scheduleDate, long effectId, boolean invertMedia, long payStars);

        default void didSelectContacts(ArrayList<TLRPC.User> users, String caption, boolean notify, int scheduleDate, long effectId, boolean invertMedia, long payStars) {

        }
    }

    public static class UserCell extends FrameLayout {

        private final Theme.ResourcesProvider resourcesProvider;
        private BackupImageView avatarImageView;
        private SimpleTextView nameTextView;
        private SimpleTextView statusTextView;
        private CheckBox2 checkBox;

        private AvatarDrawable avatarDrawable;
        private TLRPC.User currentUser;
        private int currentId;

        private CharSequence currentName;
        private CharSequence currentStatus;
        private TLRPC.User formattedPhoneNumberUser;
        private CharSequence formattedPhoneNumber;

        private String lastName;
        private int lastStatus;
        private TLRPC.FileLocation lastAvatar;

        private int currentAccount = UserConfig.selectedAccount;

        private boolean needDivider;

        public UserCell(Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            avatarDrawable = new AvatarDrawable(resourcesProvider);

            avatarImageView = new BackupImageView(context);
            avatarImageView.setRoundRadius(AndroidUtilities.dp(23));
            // The festive overlay extends beyond the portrait, not the contact row.
            setClipChildren(false);
            avatarImageView.getImageReceiver().setOriGramAvatarHatOverflowAllowed(true);
            addView(avatarImageView, LayoutHelper.createFrame(46, 46, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 0 : 14, 9, LocaleController.isRTL ? 14 : 0, 0));

            nameTextView = new SimpleTextView(context) {
                @Override
                public boolean setText(CharSequence value, boolean force) {
                    value = Emoji.replaceEmoji(value, getPaint().getFontMetricsInt(), false);
                    return super.setText(value, force);
                }
            };
            NotificationCenter.listenEmojiLoading(nameTextView);
            ThemeBind.textColor(nameTextView, Theme.key_dialogTextBlack, resourcesProvider);
            nameTextView.setTypeface(AndroidUtilities.bold());
            nameTextView.setTextSize(16);
            nameTextView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
            addView(nameTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 20, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 28 : 72, 12, LocaleController.isRTL ? 72 : 28, 0));

            statusTextView = new SimpleTextView(context);
            statusTextView.setTextSize(13);
            ThemeBind.textColor(statusTextView, Theme.key_dialogTextGray2, resourcesProvider);
            statusTextView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP);
            addView(statusTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 20, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 28 : 72, 36, LocaleController.isRTL ? 72 : 28, 0));

            checkBox = new CheckBox2(context, 21, resourcesProvider);
            checkBox.setColor(-1, Theme.key_windowBackgroundWhite, Theme.key_checkboxCheck);
            checkBox.setDrawUnchecked(false);
            checkBox.setDrawBackgroundAsArc(3);
            addView(checkBox, LayoutHelper.createFrame(24, 24, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? 0 : 44, 37, LocaleController.isRTL ? 44 : 0, 0));
        }

        public void setCurrentId(int id) {
            currentId = id;
        }

        public void setData(TLRPC.User user, CharSequence name, CharSequence status, boolean divider) {
            if (user == null && name == null && status == null) {
                currentStatus = null;
                currentName = null;
                nameTextView.setText("");
                statusTextView.setText("");
                OriGramAvatarShape.applyTo(avatarImageView.getImageReceiver(), null, AndroidUtilities.dp(23), AndroidUtilities.dp(23));
                avatarImageView.setImageDrawable(null);
                return;
            }
            currentStatus = status;
            currentName = name;
            currentUser = user;
            needDivider = divider;
            setWillNotDraw(!needDivider);
            update(0);
        }

        public interface CharSequenceCallback {
            CharSequence run();
        }

        public void setData(TLRPC.User user, CharSequence name, CharSequenceCallback status, boolean divider) {
            setData(user, name, (CharSequence) null, divider);
            Utilities.globalQueue.postRunnable(() -> {
                final CharSequence newCurrentStatus = status.run();
                AndroidUtilities.runOnUIThread(() -> {
                    setStatus(newCurrentStatus);
                });
            });
        }

        public void setChecked(boolean checked, boolean animated) {
            if (checkBox.getVisibility() != VISIBLE) {
                checkBox.setVisibility(VISIBLE);
            }
            checkBox.setChecked(checked, animated);
        }

        public void setStatus(CharSequence status) {
            currentStatus = status;
            if (currentStatus != null) {
                statusTextView.setText(currentStatus);
            } else if (currentUser != null) {
                if (TextUtils.isEmpty(currentUser.phone)) {
                    statusTextView.setText(LocaleController.getString(R.string.NumberUnknown));
                } else {
                    if (formattedPhoneNumberUser != currentUser && formattedPhoneNumber != null) {
                        statusTextView.setText(formattedPhoneNumber);
                    } else {
                        statusTextView.setText("");
                        Utilities.globalQueue.postRunnable(() -> {
                            if (currentUser != null) {
                                formattedPhoneNumber = PhoneFormat.getInstance().format("+" + currentUser.phone);
                                formattedPhoneNumberUser = currentUser;
                                AndroidUtilities.runOnUIThread(() -> statusTextView.setText(formattedPhoneNumber));
                            }
                        });
                    }
                }
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(64) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY)
            );
        }

        public void update(int mask) {
            TLRPC.FileLocation photo = null;
            String newName = null;
            if (currentUser != null && currentUser.photo != null) {
                photo = currentUser.photo.photo_small;
            }

            if (mask != 0) {
                boolean continueUpdate = false;
                if ((mask & MessagesController.UPDATE_MASK_AVATAR) != 0) {
                    if (lastAvatar != null && photo == null || lastAvatar == null && photo != null || lastAvatar != null && photo != null && (lastAvatar.volume_id != photo.volume_id || lastAvatar.local_id != photo.local_id)) {
                        continueUpdate = true;
                    }
                }
                if (currentUser != null && !continueUpdate && (mask & MessagesController.UPDATE_MASK_STATUS) != 0) {
                    int newStatus = 0;
                    if (currentUser.status != null) {
                        newStatus = currentUser.status.expires;
                    }
                    if (newStatus != lastStatus) {
                        continueUpdate = true;
                    }
                }
                if (!continueUpdate && currentName == null && lastName != null && (mask & MessagesController.UPDATE_MASK_NAME) != 0) {
                    if (currentUser != null) {
                        newName = UserObject.getUserName(currentUser);
                    }
                    if (!newName.equals(lastName)) {
                        continueUpdate = true;
                    }
                }
                if (!continueUpdate) {
                    return;
                }
            }

            if (currentUser != null) {
                avatarDrawable.setInfo(currentAccount, currentUser);
                if (currentUser.status != null) {
                    lastStatus = currentUser.status.expires;
                } else {
                    lastStatus = 0;
                }
            } else if (currentName != null) {
                avatarDrawable.setInfo(currentId, currentName.toString(), null);
            } else {
                avatarDrawable.setInfo(currentId, "#", null);
            }

            if (currentName != null) {
                lastName = null;
                nameTextView.setText(currentName);
            } else {
                if (currentUser != null) {
                    lastName = newName == null ? UserObject.getUserName(currentUser) : newName;
                } else {
                    lastName = "";
                }
                nameTextView.setText(lastName);
            }

            setStatus(currentStatus);

            lastAvatar = photo;
            OriGramAvatarShape.applyTo(avatarImageView.getImageReceiver(), currentUser, AndroidUtilities.dp(23), AndroidUtilities.dp(23));
            if (currentUser != null) {
                avatarImageView.setForUserOrChat(currentUser, avatarDrawable);
            } else {
                avatarImageView.setImageDrawable(avatarDrawable);
            }
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (needDivider) {
                canvas.drawLine(LocaleController.isRTL ? 0 : AndroidUtilities.dp(70), getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? AndroidUtilities.dp(70) : 0), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        }

        protected int getThemedColor(int key) {
            return Theme.getColor(key, resourcesProvider);
        }
    }

    private static class ListItemID {
        public enum Type {
            USER,
            CONTACT
        }

        private final Type type;
        private final long id;

        public static ListItemID of(Object object) {
            if (object instanceof ContactsController.Contact) {
                return new ListItemID(Type.CONTACT, ((ContactsController.Contact) object).contact_id);
            } else if (object instanceof TLRPC.User) {
                return new ListItemID(Type.USER, ((TLRPC.User) object).id);
            }
            return null;
        }

        public ListItemID(Type type, long id) {
            this.type = type;
            this.id = id;
        }

        public Type getType() {
            return type;
        }

        public long getId() {
            return id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ListItemID listItemID = (ListItemID) o;
            return id == listItemID.id && type == listItemID.type;
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, id);
        }
    }

    public ChatAttachAlertContactsLayout(ChatAttachAlert alert, Context context, Theme.ResourcesProvider resourcesProvider) {
        super(alert, context, resourcesProvider);

        searchAdapter = new ShareSearchAdapter(context);

        headerSearchItem = parentAlert.getHeaderMenu().addItem(19001, R.drawable.outline_header_search)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchExpand() {
                        searching = true;
                        requestLayout();
                        parentAlert.makeFocusable(headerSearchItem.getSearchField(), true);
                    }

                    @Override
                    public void onSearchCollapse() {
                        searching = false;
                        updateContactSearch("");
                        parentAlert.endSharedHeaderSearch(ChatAttachAlertContactsLayout.this);
                        requestLayout();
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        if (searching) {
                            updateContactSearch(editText.getText().toString());
                        }
                    }
                });
        headerSearchItem.setVisibility(GONE);
        headerSearchItem.setSearchFieldHint(LocaleController.getString(R.string.SearchFriends));
        headerSearchItem.setContentDescription(LocaleController.getString(R.string.Search));
        ThemeBind.textColor(headerSearchItem.getSearchField(), Theme.key_dialogTextBlack, resourcesProvider);
        ThemeBind.cursorColor(headerSearchItem.getSearchField(), Theme.key_dialogTextBlack, resourcesProvider);
        ThemeBind.hintTextColor(headerSearchItem.getSearchField(), Theme.key_chat_messagePanelHint, resourcesProvider);

        emptyView = new EmptyTextProgressView(context, null, resourcesProvider);
        emptyView.showTextView();
        emptyView.setText(LocaleController.getString(R.string.NoContacts));
        addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 0, 52, 0, 0));

        listView = new RecyclerListView(context, resourcesProvider) {
            @Override
            public boolean dispatchTouchEvent(android.view.MotionEvent event) {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    parentAlert.computeSheetMetrics();
                    final AttachSheetMetrics m = parentAlert.getSheetMetrics();
                    final RecyclerView.ViewHolder first = findViewHolderForAdapterPosition(0);
                    returningFromFullscreen = parentAlert.isOriGramChatAttachment()
                            && !searching && !hasManualHeight() && m.sheetTop <= m.insetTop + dp(1)
                            && (first == null || first.itemView.getTop() < fullscreenFirstRowTop() - 1);
                }
                if (parentAlert.isOriGramChatAttachment() && parentAlert.onOriGramSharedListGesture(ChatAttachAlertContactsLayout.this,
                        this, event, cancel -> super.dispatchTouchEvent(cancel), returningFromFullscreen, 0)) return true;
                return super.dispatchTouchEvent(event);
            }

            @Override
            protected boolean allowSelectChildAtPosition(float x, float y) {
                AttachSheetMetrics m = parentAlert.getSheetMetrics();
                return y >= m.headerRowTop + m.headerRowHeight - ChatAttachAlertContactsLayout.this.getY();
            }
        };
        setBlur3Capture(listView);
        occupyStatusBar = true;
        occupyNavigationBar = true;

        listView.setSections();
        listView.setClipToPadding(false);
        listView.setLayoutManager(layoutManager = new FillLastLinearLayoutManager(getContext(), LinearLayoutManager.VERTICAL, false, AndroidUtilities.dp(9), listView) {

            @Override
            public void smoothScrollToPosition(RecyclerView recyclerView, RecyclerView.State state, int position) {
                LinearSmoothScroller linearSmoothScroller = new LinearSmoothScroller(recyclerView.getContext()) {
                    @Override
                    public int calculateDyToMakeVisible(View view, int snapPreference) {
                        int dy = super.calculateDyToMakeVisible(view, snapPreference);
                        dy -= (listView.getPaddingTop() - parentAlert.getSafeInsetTop() - AndroidUtilities.dp(8));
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
        });
        layoutManager.setBind(false);
        listView.setHorizontalScrollBarEnabled(false);
        listView.setVerticalScrollBarEnabled(false);
        listView.setClipToPadding(false);
        addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 0, 0, 0, 0));
        listView.setAdapter(listAdapter = new ShareAdapter(context));
        ThemeBind.listGlowColor(listView, Theme.key_dialogScrollGlow, resourcesProvider);
        listView.setOnItemClickListener((view, position) -> {
            Object object;
            if (listView.getAdapter() == searchAdapter) {
                object = searchAdapter.getItem(position);
            } else {
                int section = listAdapter.getSectionForPosition(position);
                int row = listAdapter.getPositionInSectionForPosition(position);
                if (row < 0 || section < 0) {
                    return;
                }
                object = listAdapter.getItem(section, row);

            }
            if (object != null) {
                if (!selectedContacts.isEmpty()) {
                    addOrRemoveSelectedContact((UserCell) view, object);
                    return;
                }

                ContactsController.Contact contact;
                String firstName;
                String lastName;
                if (object instanceof ContactsController.Contact) {
                    contact = (ContactsController.Contact) object;
                    if (contact.user != null) {
                        firstName = contact.user.first_name;
                        lastName = contact.user.last_name;
                    } else {
                        firstName = contact.first_name;
                        lastName = contact.last_name;
                    }
                } else {
                    TLRPC.User user = (TLRPC.User) object;
                    contact = new ContactsController.Contact();
                    firstName = contact.first_name = user.first_name;
                    lastName = contact.last_name = user.last_name;
                    contact.phones.add(user.phone);
                    contact.user = user;
                }

                PhonebookShareAlert phonebookShareAlert = new PhonebookShareAlert(parentAlert.baseFragment, contact, null, null, null, firstName, lastName, resourcesProvider);
                phonebookShareAlert.setDelegate((user, notify, scheduleDate, effectId, invertMedia, payStars) -> {
                    parentAlert.dismiss(true);
                    delegate.didSelectContact(user, notify, scheduleDate, effectId, invertMedia, payStars);
                });
                phonebookShareAlert.show();
            }
        });
        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE && !searching && !hasManualHeight()) {
                    parentAlert.onOriGramAttachmentListIdle(ChatAttachAlertContactsLayout.this, recyclerView);
                }
            }

            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                parentAlert.updateLayout(ChatAttachAlertContactsLayout.this, true, dy);
                updateEmptyViewPosition();
            }
        });

        listView.setOnItemLongClickListener((view, position) -> {
            Object object;
            if (listView.getAdapter() == searchAdapter) {
                object = searchAdapter.getItem(position);
            } else {
                object = listAdapter.getItem(position);
            }

            if (object != null) {
                addOrRemoveSelectedContact((UserCell) view, object);
                return true;
            }

            return false;
        });

        NotificationCenter.getInstance(parentAlert.currentAccount).addWeakObserver(this, NotificationCenter.contactsDidLoad);
        updateEmptyView();
    }

    public void addOrRemoveSelectedContact(UserCell cell, Object object) {
        if (selectedContacts.isEmpty() && !multipleSelectionAllowed) {
            showErrorBox(LocaleController.formatString("AttachContactsSlowMode", R.string.AttachContactsSlowMode));
            return;
        }

        boolean checked;
        ListItemID id = ListItemID.of(object);
        if (selectedContacts.containsKey(id)) {
            selectedContacts.remove(id);
            selectedContactsOrder.remove(id);
            checked = false;
        } else {
            selectedContacts.put(id, object);
            selectedContactsOrder.add(id);
            checked = true;
        }
        cell.setChecked(checked, true);
        parentAlert.updateCountButton(checked ? 1 : 2);
    }

    private void updateContactSearch(String query) {
        if (query.trim().isEmpty()) {
            searchAdapter.search(null);
            if (listView.getAdapter() != listAdapter) {
                int top = getCurrentTop();
                listView.setAdapter(listAdapter);
                if (top > 0) {
                    layoutManager.scrollToPositionWithOffset(0, -top);
                }
            }
            emptyView.setText(LocaleController.getString(R.string.NoContacts));
            listAdapter.notifyDataSetChanged();
        } else {
            emptyView.setText(LocaleController.getString(R.string.NoResult));
            searchAdapter.search(query);
        }
    }

    @Override
    public ChatAttachAlert.HeaderSpec getHeaderSpec() {
        ChatAttachAlert.HeaderSpec spec = super.getHeaderSpec();
        spec.title = spec.halfTitle = LocaleController.getString(parentAlert.isOriGramChatAttachment() ? R.string.AttachContact : R.string.Contacts);
        return spec;
    }

    @Override
    public int needsActionBar() {
        return 1;
    }

    @Override
    protected void onHeaderOwned(boolean owned) {
        headerSearchItem.setVisibility(owned ? VISIBLE : GONE);
    }

    public void setMultipleSelectionAllowed(boolean multipleSelectionAllowed) {
        this.multipleSelectionAllowed = multipleSelectionAllowed;
    }

    @Override
    public int getSelectedItemsCount() {
        return selectedContacts.size();
    }

    private void showErrorBox(String error) {
        new AlertDialog.Builder(getContext(), resourcesProvider).setTitle(LocaleController.getString(R.string.AppName)).setMessage(error).setPositiveButton(LocaleController.getString(R.string.OK), null).show();
    }

    static final class OriGramContactsDraft {
        final ArrayList<Object> contacts;
        final CharSequence caption;

        OriGramContactsDraft(ArrayList<Object> contacts, CharSequence caption) {
            this.contacts = contacts;
            this.caption = caption;
        }
    }

    OriGramContactsDraft captureOriGramContactsDraft(CharSequence caption) {
        if (selectedContactsOrder.isEmpty()) return null;
        final ArrayList<Object> contacts = new ArrayList<>(selectedContactsOrder.size());
        for (ListItemID id : selectedContactsOrder) {
            final Object item = selectedContacts.get(id);
            if (item != null) contacts.add(item);
        }
        if (contacts.isEmpty()) return null;
        return new OriGramContactsDraft(contacts, caption == null ? "" : new android.text.SpannableString(caption));
    }

    /**
     * Rebind persisted phonebook rows to today's in-memory contact index.
     * A stale process-local id is never used to select a different person.
     * Do not silently drop one member of a mixed selection.
     * No ContentResolver query is performed on the UI thread here.
     */
    static OriGramContactsDraft resolveOriGramContactsDraft(OriGramContactsDraft draft, int account) {
        if (draft == null || draft.contacts.isEmpty()) return null;
        final ArrayList<Object> resolved = new ArrayList<>(draft.contacts.size());
        final java.util.HashSet<ListItemID> ids = new java.util.HashSet<>();
        final ContactsController controller = ContactsController.getInstance(account);
        for (Object item : draft.contacts) {
            Object current = item;
            if (item instanceof ContactsController.Contact) {
                if (org.telegram.messenger.ApplicationLoader.applicationContext.checkCallingOrSelfPermission(
                        android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    return null;
                }
                final ContactsController.Contact saved = (ContactsController.Contact) item;
                if (TextUtils.isEmpty(saved.key) || saved.shortPhones.isEmpty()) return null;
                final ContactsController.Contact live = controller.contactsBook.get(saved.key);
                if (live == null || !saved.key.equals(live.key)
                        || !new java.util.HashSet<>(saved.shortPhones).equals(new java.util.HashSet<>(live.shortPhones))) {
                    // The contact is missing, the book is still loading, or its
                    // numbers changed. Keep the saved selection for a retry.
                    return null;
                }
                final long savedUser = saved.user == null ? 0 : saved.user.id;
                final long liveUser = live.user == null ? 0 : live.user.id;
                if (savedUser != liveUser) return null;
                current = live;
            } else if (!(item instanceof TLRPC.User)) {
                return null;
            }
            final ListItemID id = ListItemID.of(current);
            if (id == null || !ids.add(id)) return null;
            resolved.add(current);
        }
        return new OriGramContactsDraft(resolved, draft.caption);
    }

    boolean restoreOriGramContactsDraft(OriGramContactsDraft draft) {
        if (draft == null || draft.contacts.isEmpty() || !multipleSelectionAllowed) return false;
        final java.util.HashSet<ListItemID> ids = new java.util.HashSet<>();
        for (Object item : draft.contacts) {
            final ListItemID id = ListItemID.of(item);
            if (id == null || !ids.add(id)) return false;
        }
        selectedContacts.clear();
        selectedContactsOrder.clear();
        for (Object item : draft.contacts) {
            final ListItemID id = ListItemID.of(item);
            selectedContacts.put(id, item);
            selectedContactsOrder.add(id);
        }
        sendPressed = false;
        listAdapter.notifyDataSetChanged();
        searchAdapter.notifyDataSetChanged();
        return !selectedContactsOrder.isEmpty();
    }

    static ArrayList<TLRPC.User> getOriGramDraftPreviewUsers(OriGramContactsDraft draft, int account) {
        final ArrayList<TLRPC.User> users = new ArrayList<>(draft.contacts.size());
        for (Object item : draft.contacts) {
            users.add(prepareContact(item, account));
        }
        return users;
    }

    private TLRPC.User prepareContact(Object object) {
        return prepareContact(object, parentAlert.currentAccount);
    }

    private static TLRPC.User prepareContact(Object object, int account) {
        ContactsController.Contact contact;
        String firstName;
        String lastName;
        if (object instanceof ContactsController.Contact) {
            contact = (ContactsController.Contact) object;
            if (contact.user != null) {
                firstName = contact.user.first_name;
                lastName = contact.user.last_name;
            } else {
                firstName = contact.first_name;
                lastName = contact.last_name;
            }
        } else {
            TLRPC.User user = (TLRPC.User) object;
            contact = new ContactsController.Contact();
            firstName = contact.first_name = user.first_name;
            lastName = contact.last_name = user.last_name;
            contact.phones.add(user.phone);
            contact.user = user;
        }

        String name = ContactsController.formatName(firstName, lastName);
        ArrayList<TLRPC.User> result = null;
        ArrayList<AndroidUtilities.VcardItem> items = new ArrayList<>();
        ArrayList<AndroidUtilities.VcardItem> phones = new ArrayList<>();
        ArrayList<AndroidUtilities.VcardItem> other = new ArrayList<>();
        ArrayList<TLRPC.RestrictionReason> vcard = null;
        if (contact.key != null) {
            Uri uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_VCARD_URI, contact.key);
            result = AndroidUtilities.loadVCardFromStream(uri, account, true, items, name);
        } else {
            AndroidUtilities.VcardItem item = new AndroidUtilities.VcardItem();
            item.type = 0;
            item.vcardData.add(item.fullData = "TEL;MOBILE:+" + contact.user.phone);
            phones.add(item);
        }
        TLRPC.User user = contact.user;
        if (result != null) {
            for (int a = 0; a < items.size(); a++) {
                AndroidUtilities.VcardItem item = items.get(a);
                if (item.type == 0) {
                    boolean exists = false;
                    for (int b = 0; b < phones.size(); b++) {
                        if (phones.get(b).getValue(false).equals(item.getValue(false))) {
                            exists = true;
                            break;
                        }
                    }
                    if (exists) {
                        item.checked = false;
                        continue;
                    }
                    phones.add(item);
                } else {
                    other.add(item);
                }
            }
            if (!result.isEmpty()) {
                TLRPC.User u = result.get(0);
                vcard = u.restriction_reason;
                if (TextUtils.isEmpty(firstName)) {
                    firstName = u.first_name;
                    lastName = u.last_name;
                }
            }
        }

        TLRPC.User currentUser = new TLRPC.TL_userContact_old2();

        if (user != null) {
            currentUser.id = user.id;
            currentUser.access_hash = user.access_hash;
            currentUser.photo = user.photo;
            currentUser.status = user.status;
            currentUser.first_name = user.first_name;
            currentUser.last_name = user.last_name;
            currentUser.phone = user.phone;
            if (vcard != null) {
                currentUser.restriction_reason = vcard;
            }
        } else {
            currentUser.first_name = firstName;
            currentUser.last_name = lastName;
        }

        StringBuilder builder;
        if (!currentUser.restriction_reason.isEmpty()) {
            builder = new StringBuilder(currentUser.restriction_reason.get(0).text);
        } else {
            builder = new StringBuilder(String.format(Locale.US, "BEGIN:VCARD\nVERSION:3.0\nFN:%1$s\nEND:VCARD", ContactsController.formatName(currentUser.first_name, currentUser.last_name)));
        }
        int idx = builder.lastIndexOf("END:VCARD");
        if (idx >= 0) {
            currentUser.phone = null;
            for (int a = phones.size() - 1; a >= 0; a--) {
                AndroidUtilities.VcardItem item = phones.get(a);
                if (!item.checked) {
                    continue;
                }
                if (currentUser.phone == null) {
                    currentUser.phone = item.getValue(false);
                }
                for (int b = 0; b < item.vcardData.size(); b++) {
                    builder.insert(idx, item.vcardData.get(b) + "\n");
                }
            }
            for (int a = other.size() - 1; a >= 0; a--) {
                AndroidUtilities.VcardItem item = other.get(a);
                if (!item.checked) {
                    continue;
                }
                for (int b = item.vcardData.size() - 1; b >= 0; b--) {
                    builder.insert(idx, item.vcardData.get(b) + "\n");
                }
            }
            currentUser.restriction_reason.clear();
            TLRPC.RestrictionReason reason = new TLRPC.RestrictionReason();
            reason.text = builder.toString();
            reason.reason = "";
            reason.platform = "";
            currentUser.restriction_reason.add(reason);
        }

        return currentUser;
    }

    @Override
    public boolean sendSelectedItems(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (selectedContacts.size() == 0 && delegate == null || sendPressed) {
            return false;
        }
        sendPressed = true;

        ArrayList<TLRPC.User> users = new ArrayList<>(selectedContacts.size());
        for (ListItemID id : selectedContactsOrder) {
            Object object = selectedContacts.get(id);
            users.add(prepareContact(object));
        }
        return AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), users.size() + parentAlert.getAdditionalMessagesCount(), payStars -> {
            delegate.didSelectContacts(users, parentAlert.getCommentView().getText().toString(), notify, scheduleDate, effectId, invertMedia, payStars);
            parentAlert.dismiss(true);
        });
    }

    public ArrayList<TLRPC.User> getSelected() {
        ArrayList<TLRPC.User> users = new ArrayList<>(selectedContacts.size());
        for (ListItemID id : selectedContactsOrder) {
            Object object = selectedContacts.get(id);
            users.add(prepareContact(object));
        }
        return users;
    }

    @Override
    public void scrollToTop() {
        listView.smoothScrollToPosition(0);
    }

    private int fullscreenFirstRowTop() {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        final int margin = lp == null ? 0 : lp.topMargin;
        // The inverse of getCurrentItemTop and the shared contacts edge calculation.
        return parentAlert.getSafeInsetTop() + dp(8) + Math.max(0, dp(22) - margin - dp(12));
    }

    @Override
    public boolean isHeightLocked() {
        return heightLocked;
    }

    @Override
    public boolean hasManualHeight() {
        return lockedItemTop >= 0 && !searching;
    }

    ActionBarMenuItem getHeaderSearchItem() {
        return headerSearchItem;
    }

    @Override
    public void toggleHeightMode() {
        if (searching) return;
        if (heightLocked) {
            heightLocked = false;
            restoreAutomaticHeight();
        } else {
            beginHeaderResize(parentAlert.getSheetMetrics().sheetTop);
            heightLocked = true;
        }
        parentAlert.getSheetContainer().invalidate();
    }

    @Override
    public void beginHeaderResize(float top) {
        listView.stopScroll();
        automaticRestorePending = false;
        if (lockedItemTop < 0) {
            // Remember the visible edge, not the much larger automatic padding.
            resizeAnchorPadding = Math.round(top) + dp(18);
        }
        resizeHeader(top);
    }

    @Override
    public void resizeHeader(float top) {
        final AttachSheetMetrics m = parentAlert.getSheetMetrics();
        final int edge = Math.round(Math.max(m.insetTop,
                Math.min(top, Math.max(m.insetTop, m.containerHeight - dp(8)))));
        final int itemTop = edge - m.insetTop + dp(22);
        if (lockedItemTop == itemTop) return;
        lockedItemTop = itemTop;
        requestLayout();
        parentAlert.updateLayout(this, false, 0);
    }

    @Override
    public void finishHeaderResize() {
        if (!heightLocked) restoreAutomaticHeight();
    }

    private void restoreAutomaticHeight() {
        if (lockedItemTop < 0) return;
        listView.stopScroll();
        // Keep the edge until the native RecyclerView anchor is laid out.
        automaticRestorePending = true;
        requestLayout();
    }

    @Override
    public int getCurrentItemTop() {
        if (searching) return dp(22);
        if (lockedItemTop >= 0) return lockedItemTop;
        if (listView.getChildCount() <= 0) {
            return Integer.MAX_VALUE;
        }
        View child = listView.getChildAt(0);
        RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.findContainingViewHolder(child);
        int top = child.getTop() - parentAlert.getSafeInsetTop() - AndroidUtilities.dp(8);
        int newOffset = top > 0 && holder != null && holder.getAdapterPosition() == 0 ? top : 0;
        return newOffset + AndroidUtilities.dp(12);
    }

    @Override
    public int getFirstOffset() {
        return getListTopPadding() + AndroidUtilities.dp(4);
    }

    @Override
    public void setTranslationY(float translationY) {
        super.setTranslationY(translationY);
        parentAlert.getSheetContainer().invalidate();
    }

    @Override
    public int getListTopPadding() {
        return listView.getPaddingTop();
    }

    @Override
    public void onPreMeasure(int availableWidth, int availableHeight) {
        final int inset = parentAlert.getSafeInsetTop();
        final int oldPadding = listView.getPaddingTop();
        final int minimumPadding = parentAlert.getContactsMinimumTop(availableHeight) + dp(18);
        final boolean keyboard = parentAlert.sizeNotifierFrameLayout.measureKeyboardHeight() > dp(20);
        final boolean restoringSearch = parentAlert.isRestoringSharedSearchHeight(this);
        final boolean manual = lockedItemTop >= 0 && !automaticRestorePending && !searching;
        final int manualPadding = Math.min(minimumPadding, Math.max(inset + dp(18), lockedItemTop + inset - dp(4)));
        final int padding = searching || keyboard && !restoringSearch ? inset + dp(18) : manual ? manualPadding : minimumPadding;
        final View first = listView.getChildCount() == 0 ? null : listView.getChildAt(0);
        final int firstPosition = first == null ? RecyclerView.NO_POSITION : listView.getChildAdapterPosition(first);
        final int anchorPadding = resizeAnchorPadding >= 0 ? resizeAnchorPadding : oldPadding;
        final int firstOffset = first == null ? 0 : first.getTop() - anchorPadding;
        listView.setPaddingWithoutRequestLayout(0, padding, 0, listPaddingBottom);
        parentAlert.setAllowNestedScroll(!keyboard && !searching && !manual);
        if (searching || keyboard && !restoringSearch) return;
        if (openingHeightPending) {
            openingHeightPending = false;
            final int opening = inset + (int) ((availableHeight - inset) * (parentAlert.isLandscapeSheet() ? 1f / 3.5f : .4f));
            layoutManager.scrollToPositionWithOffset(0, Math.min(0, opening + dp(18) - padding));
        } else if (automaticRestorePending) {
            // A partial automatic sheet must return ownership to row zero.
            // At full height a scrolled-away first row can stay in place.
            if (manualPadding > inset + dp(19) || firstPosition <= 0) {
                layoutManager.scrollToPositionWithOffset(0, manualPadding - padding);
            } else if (firstPosition != RecyclerView.NO_POSITION) {
                layoutManager.scrollToPositionWithOffset(firstPosition, first.getTop() - padding);
            }
        } else if (manual && (oldPadding != padding || resizeAnchorPadding >= 0)
                && firstPosition != RecyclerView.NO_POSITION) {
            layoutManager.scrollToPositionWithOffset(firstPosition, firstPosition == 0
                    && resizeAnchorPadding >= 0 && anchorPadding > inset + dp(19) ? 0 : firstOffset);
        }
        resizeAnchorPadding = -1;
    }

    private int getCurrentTop() {
        if (listView.getChildCount() != 0) {
            View child = listView.getChildAt(0);
            RecyclerListView.Holder holder = (RecyclerListView.Holder) listView.findContainingViewHolder(child);
            if (holder != null) {
                return listView.getPaddingTop() - (holder.getAdapterPosition() == 0 && child.getTop() >= 0 ? child.getTop() : 0);
            }
        }
        return -1000;
    }

    public void setDelegate(PhonebookShareAlertDelegate phonebookShareAlertDelegate) {
        delegate = phonebookShareAlertDelegate;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.contactsDidLoad) {
            if (listAdapter != null) {
                listAdapter.notifyDataSetChanged();
            }
        }
    }

    @Override
    protected void collectCaptureViews(ArrayList<View> out) {
        // The shared header owns the search field; capture only the content.
        out.add(emptyView);
        super.collectCaptureViews(out);
    }

    @Override
    public void onDestroy() {
        searchAdapter.search(null);
        parentAlert.getHeaderMenu().removeView(headerSearchItem);
        NotificationCenter.getInstance(parentAlert.currentAccount).removeObserver(this, NotificationCenter.contactsDidLoad);
    }

    @Override
    public void onShow(ChatAttachAlert.AttachAlertLayout previousLayout) {
        lockedItemTop = -1;
        heightLocked = automaticRestorePending = returningFromFullscreen = false;
        openingHeightPending = true;
        resizeAnchorPadding = -1;
        layoutManager.scrollToPositionWithOffset(0, 0);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (automaticRestorePending && !searching) {
            automaticRestorePending = false;
            lockedItemTop = -1;
            parentAlert.updateLayout(this, false, 0);
        }
        updateEmptyViewPosition();
    }

    private void updateEmptyViewPosition() {
        if (emptyView.getVisibility() != VISIBLE) {
            return;
        }
        View child = listView.getChildAt(0);
        if (child == null) {
            return;
        }
        emptyView.setTranslationY((emptyView.getMeasuredHeight() - getMeasuredHeight() + child.getTop()) / 2);
    }

    private void updateEmptyView() {
        boolean visible = listView.getAdapter().getItemCount() == 2;
        emptyView.setVisibility(visible ? VISIBLE : GONE);
        updateEmptyViewPosition();
    }

    public class ShareAdapter extends RecyclerListView.SectionsAdapter {

        private int currentAccount = UserConfig.selectedAccount;
        private Context mContext;

        public ShareAdapter(Context context) {
            mContext = context;
        }

        public Object getItem(int section, int position) {
            if (section == 0) {
                return null;
            }
            section--;
            HashMap<String, ArrayList<Object>> usersSectionsDict = ContactsController.getInstance(currentAccount).phoneBookSectionsDict;
            ArrayList<String> sortedUsersSectionsArray = ContactsController.getInstance(currentAccount).phoneBookSectionsArray;
            if (section < sortedUsersSectionsArray.size()) {
                ArrayList<Object> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section));
                if (position < arr.size()) {
                    return arr.get(position);
                }
            }
            return null;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder, int section, int row) {
            if (section == 0 || section == getSectionCount() - 1) {
                return false;
            }
            section--;
            HashMap<String, ArrayList<Object>> usersSectionsDict = ContactsController.getInstance(currentAccount).phoneBookSectionsDict;
            ArrayList<String> sortedUsersSectionsArray = ContactsController.getInstance(currentAccount).phoneBookSectionsArray;
            return row < usersSectionsDict.get(sortedUsersSectionsArray.get(section)).size();
        }

        @Override
        public int getSectionCount() {
            ArrayList<String> sortedUsersSectionsArray = ContactsController.getInstance(currentAccount).phoneBookSectionsArray;
            return sortedUsersSectionsArray.size() + 2;
        }

        @Override
        public int getCountForSection(int section) {
            if (section == 0 || section == getSectionCount() - 1) {
                return 1;
            }
            section--;
            HashMap<String, ArrayList<Object>> usersSectionsDict = ContactsController.getInstance(currentAccount).phoneBookSectionsDict;
            ArrayList<String> sortedUsersSectionsArray = ContactsController.getInstance(currentAccount).phoneBookSectionsArray;
            if (section < sortedUsersSectionsArray.size()) {
                return usersSectionsDict.get(sortedUsersSectionsArray.get(section)).size();
            }
            return 0;
        }

        @Override
        public View getSectionHeaderView(int section, View view) {
            return null;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0: {
                    view = new UserCell(mContext, resourcesProvider);
                    break;
                }
                case 1: {
                    view = new View(mContext);
                    view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, parentAlert.getHeaderRowHeight()));
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                }
                case 2:
                default: {
                    view = new View(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                }
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(int section, int position, RecyclerView.ViewHolder holder) {
            if (holder.getItemViewType() == 0) {
                UserCell userCell = (UserCell) holder.itemView;
                Object object = getItem(section, position);
                TLRPC.User user = null;
                boolean divider = section != getSectionCount() - 2 || position != getCountForSection(section) - 1;
                if (object instanceof ContactsController.Contact) {
                    ContactsController.Contact contact = (ContactsController.Contact) object;
                    if (contact.user != null) {
                        user = contact.user;
                    } else {
                        userCell.setCurrentId(contact.contact_id);
                        userCell.setData(null, ContactsController.formatName(contact.first_name, contact.last_name), () -> contact.phones.isEmpty() ? "" : PhoneFormat.getInstance().format(contact.phones.get(0)), divider);
                    }
                } else {
                    user = (TLRPC.User) object;
                }
                if (user != null) {
                    final TLRPC.User finalUser = user;
                    userCell.setData(user, null, () -> PhoneFormat.getInstance().format("+" + finalUser.phone), divider);
                }

                userCell.setChecked(selectedContacts.containsKey(ListItemID.of(object)), false);
            }
        }

        @Override
        public int getItemViewType(int section, int position) {
            if (section == 0) {
                return 1;
            } else if (section == getSectionCount() - 1) {
                return 2;
            }
            return 0;
        }

        @Override
        public String getLetter(int position) {
            return null;
        }

        @Override
        public void getPositionForScrollProgress(RecyclerListView listView, float progress, int[] position) {
            position[0] = 0;
            position[1] = 0;
        }

        @Override
        public void notifyDataSetChanged() {
            super.notifyDataSetChanged();
            updateEmptyView();
        }
    }

    public class ShareSearchAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;
        private ArrayList<Object> searchResult = new ArrayList<>();
        private ArrayList<CharSequence> searchResultNames = new ArrayList<>();
        private Runnable searchRunnable;
        private int lastSearchId;

        public ShareSearchAdapter(Context context) {
            mContext = context;
        }

        public void search(final String query) {
            if (searchRunnable != null) {
                Utilities.searchQueue.cancelRunnable(searchRunnable);
                searchRunnable = null;
            }
            if (query == null) {
                ++lastSearchId;
                searchResult.clear();
                searchResultNames.clear();
                notifyDataSetChanged();
            } else {
                int searchId = ++lastSearchId;
                Utilities.searchQueue.postRunnable(searchRunnable = () -> processSearch(query, searchId), 300);
            }
        }

        private void processSearch(final String query, final int searchId) {
            AndroidUtilities.runOnUIThread(() -> {
                final int currentAccount = UserConfig.selectedAccount;
                final ArrayList<ContactsController.Contact> contactsCopy = new ArrayList<>(ContactsController.getInstance(currentAccount).contactsBook.values());
                final ArrayList<TLRPC.TL_contact> contactsCopy2 = new ArrayList<>(ContactsController.getInstance(currentAccount).contacts);
                Utilities.searchQueue.postRunnable(() -> {
                    String search1 = query.trim().toLowerCase();
                    if (search1.length() == 0) {
                        lastSearchId = -1;
                        updateSearchResults(query, new ArrayList<>(), new ArrayList<>(), lastSearchId);
                        return;
                    }
                    String search2 = LocaleController.getInstance().getTranslitString(search1);
                    if (search1.equals(search2) || search2.length() == 0) {
                        search2 = null;
                    }
                    String[] search = new String[1 + (search2 != null ? 1 : 0)];
                    search[0] = search1;
                    if (search2 != null) {
                        search[1] = search2;
                    }

                    ArrayList<Object> resultArray = new ArrayList<>();
                    ArrayList<CharSequence> resultArrayNames = new ArrayList<>();
                    LongSparseIntArray foundUids = new LongSparseIntArray();

                    for (int a = 0; a < contactsCopy.size(); a++) {
                        ContactsController.Contact contact = contactsCopy.get(a);
                        String name = ContactsController.formatName(contact.first_name, contact.last_name).toLowerCase();
                        String tName = LocaleController.getInstance().getTranslitString(name);
                        String name2;
                        String tName2;
                        if (contact.user != null) {
                            name2 = ContactsController.formatName(contact.user.first_name, contact.user.last_name).toLowerCase();
                            tName2 = LocaleController.getInstance().getTranslitString(name);
                        } else {
                            name2 = null;
                            tName2 = null;
                        }
                        if (name.equals(tName)) {
                            tName = null;
                        }

                        int found = 0;
                        String username;
                        for (String q : search) {
                            if (name2 != null && (name2.startsWith(q) || name2.contains(" " + q)) || tName2 != null && (tName2.startsWith(q) || tName2.contains(" " + q))) {
                                found = 1;
                            } else if (contact.user != null && (username = UserObject.getPublicUsername(contact.user)) != null && username.startsWith(q)) {
                                found = 2;
                            } else if (name.startsWith(q) || name.contains(" " + q) || tName != null && (tName.startsWith(q) || tName.contains(" " + q))) {
                                found = 3;
                            }
                            if (found != 0 && (!contact.phones.isEmpty() || !contact.shortPhones.isEmpty())) {
                                if (found == 3) {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName(contact.first_name, contact.last_name, q));
                                } else if (found == 1) {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName(contact.user.first_name, contact.user.last_name, q));
                                } else {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName("@" + UserObject.getPublicUsername(contact.user), null, "@" + q));
                                }
                                if (contact.user != null) {
                                    foundUids.put(contact.user.id, 1);
                                }
                                resultArray.add(contact);
                                break;
                            }
                        }
                    }

                    for (int a = 0; a < contactsCopy2.size(); a++) {
                        TLRPC.TL_contact contact = contactsCopy2.get(a);
                        if (foundUids.indexOfKey(contact.user_id) >= 0) {
                            continue;
                        }
                        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(contact.user_id);
                        String name = ContactsController.formatName(user.first_name, user.last_name).toLowerCase();
                        String tName = LocaleController.getInstance().getTranslitString(name);
                        if (name.equals(tName)) {
                            tName = null;
                        }

                        int found = 0;
                        String username;
                        for (String q : search) {
                            if (name.startsWith(q) || name.contains(" " + q) || tName != null && (tName.startsWith(q) || tName.contains(" " + q))) {
                                found = 1;
                            } else if ((username = UserObject.getPublicUsername(user)) != null && username.startsWith(q)) {
                                found = 2;
                            }

                            if (found != 0 && user.phone != null) {
                                if (found == 1) {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName(user.first_name, user.last_name, q));
                                } else {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName("@" + UserObject.getPublicUsername(user), null, "@" + q));
                                }
                                resultArray.add(user);
                                break;
                            }
                        }
                    }

                    updateSearchResults(query, resultArray, resultArrayNames, searchId);
                });
            });
        }

        private void updateSearchResults(final String query, final ArrayList<Object> users, final ArrayList<CharSequence> names, final int searchId) {
            AndroidUtilities.runOnUIThread(() -> {
                if (!searching || searchId != lastSearchId) {
                    return;
                }
                if (searchId != -1 && listView.getAdapter() != searchAdapter) {
                    listView.setAdapter(searchAdapter);
                }
                searchResult = users;
                searchResultNames = names;
                notifyDataSetChanged();
            });
        }

        @Override
        public int getItemCount() {
            return searchResult.size() + 2;
        }

        public Object getItem(int position) {
            position--;
            if (position < 0 || position >= searchResult.size()) {
                return null;
            }
            return searchResult.get(position);
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0:
                    view = new UserCell(mContext, resourcesProvider);
                    break;
                case 1:
                    view = new View(mContext);
                    view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, parentAlert.getHeaderRowHeight()));
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                case 2:
                default:
                    view = new View(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (holder.getItemViewType() == 0) {
                UserCell userCell = (UserCell) holder.itemView;

                boolean divider = position != getItemCount() - 2;
                Object object = getItem(position);
                TLRPC.User user = null;
                if (object instanceof ContactsController.Contact) {
                    ContactsController.Contact contact = (ContactsController.Contact) object;
                    if (contact.user != null) {
                        user = contact.user;
                    } else {
                        userCell.setCurrentId(contact.contact_id);
                        userCell.setData(null, searchResultNames.get(position - 1), () -> contact.phones.isEmpty() ? "" : PhoneFormat.getInstance().format(contact.phones.get(0)), divider);
                    }
                } else {
                    user = (TLRPC.User) object;
                }
                if (user != null) {
                    final TLRPC.User finalUser = user;
                    userCell.setData(user, searchResultNames.get(position - 1), () -> PhoneFormat.getInstance().format("+" + finalUser.phone), divider);
                }

                userCell.setChecked(selectedContacts.containsKey(ListItemID.of(object)), false);
            }
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getItemViewType() == 0;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == 0) {
                return 1;
            } else if (position == getItemCount() - 1) {
                return 2;
            }
            return 0;
        }

        @Override
        public void notifyDataSetChanged() {
            super.notifyDataSetChanged();
            updateEmptyView();
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::cellDelegateThemeColors;

        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_TEXTCOLOR, null, null, null, null, Theme.key_emptyListPlaceholder));
        themeDescriptions.add(new ThemeDescription(emptyView, ThemeDescription.FLAG_PROGRESSBAR, null, null, null, null, Theme.key_progressCircle));



        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{UserCell.class}, new String[]{"nameTextView"}, null, null, null, Theme.key_dialogTextGray2));

        return themeDescriptions;
    }

    @Override
    public void updateColors() {
        try {
            cellDelegateThemeColors();
    
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void cellDelegateThemeColors() {
        headerSearchItem.getSearchField().setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
    }

    /** theme editor: colors this view shows (former ThemeDescription keys) */
    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_avatar_backgroundPink);
        colors.add(Theme.key_avatar_backgroundBlue);
        colors.add(Theme.key_avatar_backgroundCyan);
        colors.add(Theme.key_avatar_backgroundGreen);
        colors.add(Theme.key_avatar_backgroundViolet);
        colors.add(Theme.key_avatar_backgroundOrange);
        colors.add(Theme.key_avatar_backgroundRed);
        colors.add(Theme.key_avatar_text);
        colors.add(Theme.key_dialogTextGray2);
        colors.add(Theme.key_divider);
        colors.add(Theme.key_listSelector);
    }

    @Override
    public boolean tabsFollowKeyboard() {
        // the keyboard is for the search: the tabs stay behind it
        return false;
    }
}
