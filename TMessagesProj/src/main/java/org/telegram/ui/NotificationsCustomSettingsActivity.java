/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.NotificationsController.TYPE_CHANNEL;
import static org.telegram.messenger.NotificationsController.TYPE_GROUP;
import static org.telegram.messenger.NotificationsController.TYPE_PRIVATE;
import static org.telegram.messenger.NotificationsController.TYPE_REACTIONS_MESSAGES;
import static org.telegram.messenger.NotificationsController.TYPE_REACTIONS_STORIES;
import static org.telegram.messenger.NotificationsController.TYPE_STORIES;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.LongSparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Adapters.SearchAdapterHelper;
import org.telegram.ui.Cells.GraySectionCell;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextColorCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Cells.UserCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ChatNotificationsPopupWrapper;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.ListView.AdapterWithDiffUtils;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

public class NotificationsCustomSettingsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private RecyclerListView listView;
    private ListAdapter adapter;
    private EmptyTextProgressView emptyView;
    private SearchAdapter searchAdapter;
    private AnimatorSet animatorSet;

    private boolean searchWas;
    private boolean searching;

    private final static int search_button = 0;

    private int settingsStart, settingsEnd;
    private int exceptionsStart, exceptionsEnd;

    private boolean showAutoExceptions = true;
    private Boolean storiesEnabled;
    private boolean storiesAuto;

    private int currentType;
    private ArrayList<NotificationsSettingsActivity.NotificationException> autoExceptions;
    private ArrayList<NotificationsSettingsActivity.NotificationException> exceptions;
    private HashMap<Long, NotificationsSettingsActivity.NotificationException> exceptionsDict = new HashMap<>();

    public void toggleShowAutoExceptions() {
        if (listView == null || adapter == null) {
            return;
        }
        showAutoExceptions = !showAutoExceptions;
        updateRows(true);
    }

    int topicId = 0;

    public NotificationsCustomSettingsActivity(int type, ArrayList<NotificationsSettingsActivity.NotificationException> notificationExceptions, ArrayList<NotificationsSettingsActivity.NotificationException> autoNotificationExceptions) {
        this(type, notificationExceptions, autoNotificationExceptions, false);
    }

    public NotificationsCustomSettingsActivity(int type, ArrayList<NotificationsSettingsActivity.NotificationException> notificationExceptions, ArrayList<NotificationsSettingsActivity.NotificationException> autoNotificationExceptions, boolean load) {
        super();
        currentType = type;
        autoExceptions = autoNotificationExceptions;
        exceptions = notificationExceptions;
        if (exceptions != null) {
            for (int a = 0, N = exceptions.size(); a < N; a++) {
                NotificationsSettingsActivity.NotificationException exception = exceptions.get(a);
                exceptionsDict.put(exception.did, exception);
            }
        }
        if (autoExceptions != null) {
            for (int a = 0, N = autoExceptions.size(); a < N; a++) {
                NotificationsSettingsActivity.NotificationException exception = autoExceptions.get(a);
                exceptionsDict.put(exception.did, exception);
            }
        }
        if (load) {
            loadExceptions();
        }
    }

    @Override
    public boolean onFragmentCreate() {
        if (currentType == TYPE_STORIES) {
            if (getNotificationsSettings().contains("EnableAllStories")) {
                storiesEnabled = getNotificationsSettings().getBoolean("EnableAllStories", true);
                storiesAuto = false;
                showAutoExceptions = false;
            } else {
                storiesEnabled = null;
                storiesAuto = true;
                showAutoExceptions = true;
            }
        }
        updateRows(true);
        return super.onFragmentCreate();
    }

    private static boolean isTop5Peer(int currentAccount, long did) {
        ArrayList<TLGen_TopPeer> topPeers = new ArrayList<>(MediaDataController.getInstance(currentAccount).hints);
        Collections.sort(topPeers, Comparator.comparingDouble(a -> a.rating));
        int index = -1;
        for (int i = 0; i < topPeers.size(); ++i) {
            long did2 = DialogObject.getPeerDialogId(topPeers.get(i).peer);
            if (did2 == did) {
                index = i;
            }
        }
        return index >= 0 && index >= topPeers.size() - 5;
    }

    public static boolean areStoriesNotMuted(int currentAccount, long did) {
        SharedPreferences prefs = MessagesController.getNotificationsSettings(currentAccount);
        if (prefs.contains("stories_" + did)) {
            return prefs.getBoolean("stories_" + did, true);
        }
        if (prefs.contains("EnableAllStories")) {
            return prefs.getBoolean("EnableAllStories", true);
        }
        return isTop5Peer(currentAccount, did);
    }

    private void deleteException(NotificationsSettingsActivity.NotificationException exception, View view, int position) {
        final String key = NotificationsController.getSharedPrefKey(exception.did, 0);
        final SharedPreferences prefs = getNotificationsSettings();
        prefs.edit().remove("stories_" + key).commit();
        if (autoExceptions != null) {
            autoExceptions.remove(exception);
        }
        if (exceptions != null) {
            exceptions.remove(exception);
        }
        if (isTop5Peer(currentAccount, exception.did)) {
            exception.auto = true;
            exception.notify = 0;
            autoExceptions.add(exception);
        }
        if (view instanceof UserCell) {
            ((UserCell) view).setException(exception, null, ((UserCell) view).needDivider);
        }
        getNotificationsController().updateServerNotificationsSettings(exception.did, 0, false);
        updateRows(true);
    }

    private void updateMute(NotificationsSettingsActivity.NotificationException exception, View view, int position, boolean isNew, boolean mute) {
        final String key = NotificationsController.getSharedPrefKey(exception.did, 0);
        final SharedPreferences prefs = getNotificationsSettings();
        final SharedPreferences.Editor edit = prefs.edit();

        boolean isTopPeer = isTop5Peer(currentAccount, exception.did);
        exception.notify = mute ? Integer.MAX_VALUE : 0;
        if (exception.auto) {
            exception.auto = false;
            edit.putBoolean("stories_" + key, !mute).commit();
            if (autoExceptions != null) {
                autoExceptions.remove(exception);
            }
            if (exceptions == null) {
                exceptions = new ArrayList<>();
            }
            exceptions.add(0, exception);
            // autoExceptions -> exceptions
            // auto = false
            // (un)mute
        } else if (isTopPeer) {
            edit.putBoolean("stories_" + key, !mute).commit();
        } else if (mute ? (storiesEnabled == null || !storiesEnabled) : (storiesEnabled != null && storiesEnabled)) {
            deleteException(exception, view, position);
            return;
        } else {
            edit.putBoolean("stories_" + key, !mute).commit();
        }

        if (view instanceof UserCell) {
            ((UserCell) view).setException(exception, null, ((UserCell) view).needDivider);
        }
        getNotificationsController().updateServerNotificationsSettings(exception.did, 0, false);
        updateRows(true);
    }

    private String ledPreferenceKey() {
        switch (currentType) {
            case TYPE_PRIVATE: return "MessagesLed";
            case TYPE_GROUP: return "GroupLed";
            case TYPE_STORIES: return "StoriesLed";
            case TYPE_REACTIONS_MESSAGES:
            case TYPE_REACTIONS_STORIES: return "ReactionsLed";
            default: return "ChannelLed";
        }
    }

    private int getLedColor() {
        return getNotificationsSettings().getInt(ledPreferenceKey(), 0xff0000ff);
    }

    private void setLedColor(int color) {
        if (getLedColor() == color) return;
        getNotificationsSettings().edit().putInt(ledPreferenceKey(), color).commit();
        getNotificationsController().deleteNotificationChannelGlobal(currentType);
    }

    private String getPopupOption() {
        int option = 0;
        switch (currentType) {
            case TYPE_PRIVATE: option = getNotificationsSettings().getInt("popupAll", 0); break;
            case TYPE_GROUP:   option = getNotificationsSettings().getInt("popupGroup", 0); break;
            case TYPE_CHANNEL: option = getNotificationsSettings().getInt("popupChannel", 0); break;
        }
        return getString(popupOptions[Utilities.clamp(option, popupOptions.length - 1, 0)]);
    }

    private String getSound() {
        final SharedPreferences prefs = getNotificationsSettings();
        String value = getString("SoundDefault", R.string.SoundDefault);
        long documentId;
        switch (currentType) {
            case TYPE_PRIVATE:
                value = prefs.getString("GlobalSound", value);
                documentId = prefs.getLong("GlobalSoundDocId", 0);
                break;
            case TYPE_GROUP:
                value = prefs.getString("GroupSound", value);
                documentId = prefs.getLong("GroupSoundDocId", 0);
                break;
            case TYPE_REACTIONS_MESSAGES:
            case TYPE_REACTIONS_STORIES:
                value = prefs.getString("ReactionSound", value);
                documentId = prefs.getLong("ReactionSoundDocId", 0);
                break;
            case TYPE_STORIES:
                value = prefs.getString("StoriesSound", value);
                documentId = prefs.getLong("StoriesSoundDocId", 0);
                break;
            case TYPE_CHANNEL:
            default:
                value = prefs.getString("ChannelSound", value);
                documentId = prefs.getLong("ChannelDocId", 0);
        }
        if (documentId != 0) {
            TLRPC.Document document = getMediaDataController().ringtoneDataStore.getDocument(documentId);
            if (document == null) {
                return getString("CustomSound", R.string.CustomSound);
            } else {
                return NotificationsSoundActivity.trimTitle(document, FileLoader.getDocumentFileName(document));
            }
        } else if (value.equals("NoSound")) {
            return getString("NoSound", R.string.NoSound);
        } else if (value.equals("Default")) {
            return getString("SoundDefault", R.string.SoundDefault);
        }
        return value;
    }

    private String getPriorityOption() {
        int option = 1;
        switch (currentType) {
            case TYPE_PRIVATE: option = getNotificationsSettings().getInt("priority_messages", 1); break;
            case TYPE_GROUP:   option = getNotificationsSettings().getInt("priority_group", 1); break;
            case TYPE_STORIES: option = getNotificationsSettings().getInt("priority_stories", 1); break;
            case TYPE_CHANNEL: option = getNotificationsSettings().getInt("priority_channel", 1); break;
            case TYPE_REACTIONS_MESSAGES:
            case TYPE_REACTIONS_STORIES: option = getNotificationsSettings().getInt("priority_react", 1); break;
        }
        return getString(priorityOptions[Utilities.clamp(option, priorityOptions.length - 1, 0)]);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        searching = false;
        searchWas = false;

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        if (currentType == -1) {
            simpleActionBar.setTitle(getString("NotificationsExceptions", R.string.NotificationsExceptions));
        } else {
            simpleActionBar.setTitle(getString("Notifications", R.string.Notifications));
        }
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        if (exceptions != null && !exceptions.isEmpty()) {
            SimpleActionBarMenu menu = simpleActionBar.createMenu();
            ActionBarMenuItem searchItem = menu.addItem(search_button, R.drawable.outline_header_search).setIsSearchField(true).setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                @Override
                public void onSearchExpand() {
                    searching = true;
                    emptyView.setShowAtCenter(true);
                }

                @Override
                public void onSearchCollapse() {
                    searchAdapter.searchDialogs(null);
                    searching = false;
                    searchWas = false;
                    emptyView.setText(getString("NoExceptions", R.string.NoExceptions));
                    listView.setAdapter(adapter);
                    adapter.notifyDataSetChanged();
                    listView.setFastScrollVisible(true);
                    listView.setVerticalScrollBarEnabled(false);
                    emptyView.setShowAtCenter(false);
                }

                @Override
                public void onTextChanged(EditText editText) {
                    if (searchAdapter == null) {
                        return;
                    }
                    String text = editText.getText().toString();
                    if (text.length() != 0) {
                        searchWas = true;
                        if (listView != null) {
                            emptyView.setText(getString("NoResult", R.string.NoResult));
                            emptyView.showProgress();
                            listView.setAdapter(searchAdapter);
                            searchAdapter.notifyDataSetChanged();
                            listView.setFastScrollVisible(false);
                            listView.setVerticalScrollBarEnabled(true);
                        }
                    }
                    searchAdapter.searchDialogs(text);
                }
            });
            searchItem.setSearchFieldHint(getString("Search", R.string.Search));
        }

        searchAdapter = new SearchAdapter(context);

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        emptyView = new EmptyTextProgressView(context);
        emptyView.setTextSize(18);
        emptyView.setText(getString("NoExceptions", R.string.NoExceptions));
        emptyView.showTextView();

        listView = new RecyclerListView(context);
//        listView.setTranslateSelector(true);
        listView.setEmptyView(emptyView);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setVerticalScrollBarEnabled(false);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setAdapter(adapter = new ListAdapter(context));
        OriGramSettingsCapsules.install(listView, resourceProvider, type ->
                listView.getAdapter() == searchAdapter ? type == 0 : type != VIEW_TYPE_SHADOW);
        getSimpleMenuOverlay();
        listView.setOnItemClickListener((view, position, x, y) -> {
            // Capsule children dispatch their own clicks. Only legacy rows use list clicks.
            if (!(view instanceof SettingsRow)) onRowClick(context, view, position, x, y);
        });
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator() {
            @Override
            protected void onMoveAnimationUpdate(RecyclerView.ViewHolder holder) {
                listView.invalidate();
            }
        };
        itemAnimator.setAddDuration(220);
        itemAnimator.setMoveDuration(260);
        itemAnimator.setChangeDuration(0);
        itemAnimator.setRemoveDuration(220);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setMoveInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setTranslationInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);
        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING && getParentActivity() != null) {
                    AndroidUtilities.hideKeyboard(getParentActivity().getCurrentFocus());
                }
            }
        });
        return fragmentView;
    }

    private void onRowClick(Context context, View view, int position, float x, float y) {
            boolean enabled = false;
            if (getParentActivity() == null) {
                return;
            }
            ItemInner item = null;
            if (listView.getAdapter() == adapter && position >= 0 && position < items.size()) {
                item = items.get(position);
            }
            if (item != null && item.viewType == VIEW_TYPE_EXPAND) {
                toggleAdditionalOptions();
                return;
            }
            if (currentType == TYPE_STORIES && item != null && item.exception != null) {
                NotificationsSettingsActivity.NotificationException exception = item.exception;
                ItemOptions.makeOptions(NotificationsCustomSettingsActivity.this, view)
                    .setGravity(Gravity.LEFT)
                    .addIf(exception.notify <= 0 || exception.auto, R.drawable.msg_mute, getString(R.string.NotificationsStoryMute), false, () -> {
                        updateMute(exception, view, position, false, true);
                    })
                    .addIf(exception.notify > 0 || exception.auto, R.drawable.msg_unmute, getString(R.string.NotificationsStoryUnmute), false, () -> {
                        updateMute(exception, view, position, false, false);
                    })
                    .addIf(!exception.auto, R.drawable.msg_delete, getString("DeleteException", R.string.DeleteException), true, () -> {
                        deleteException(exception, view, position);
                    })
                    .setScrimViewBackground(listView.getClipBackground(view))
                    .show();
                return;
            }
            if (currentType == TYPE_STORIES && listView.getAdapter() == searchAdapter) {
                NotificationsSettingsActivity.NotificationException exception;
                boolean newException;
                Object object = searchAdapter.getObject(position);
                if (object instanceof NotificationsSettingsActivity.NotificationException) {
                    exception = (NotificationsSettingsActivity.NotificationException) object;
                    newException = false;
                } else {
                    long did;
                    if (object instanceof TLGen_User) {
                        TLGen_User user = (TLGen_User) object;
                        did = user.id;
                    } else {
                        TLGen_Chat chat = (TLGen_Chat) object;
                        did = -chat.id;
                    }
                    if (exceptionsDict.containsKey(did)) {
                        exception = exceptionsDict.get(did);
                        newException = false;
                    } else {
                        newException = true;
                        exception = new NotificationsSettingsActivity.NotificationException();
                        exception.story = true;
                        exception.did = did;
                        if (object instanceof TLGen_User) {
                            TLGen_User user = (TLGen_User) object;
                            exception.did = user.id;
                        } else {
                            TLGen_Chat chat = (TLGen_Chat) object;
                            exception.did = -chat.id;
                        }
                    }
                }
                if (exception == null) {
                    return;
                }

                ItemOptions.makeOptions(NotificationsCustomSettingsActivity.this, view)
                    .setGravity(Gravity.LEFT)
                    .addIf(exception.notify <= 0 || exception.auto, R.drawable.msg_mute, getString(R.string.NotificationsStoryMute), false, () -> {
                        simpleActionBar.closeSearchField();
                        updateMute(exception, view, -1, newException, true);
                    })
                    .addIf(exception.notify > 0 || exception.auto, R.drawable.msg_unmute, getString(R.string.NotificationsStoryUnmute), false, () -> {
                        simpleActionBar.closeSearchField();
                        updateMute(exception, view, -1, newException, false);
                    })
                    .addIf(!newException && !exception.auto, R.drawable.msg_delete, getString("DeleteException", R.string.DeleteException), true, () -> {
                        deleteException(exception, view, position);
                    })
                    .setScrimViewBackground(listView.getClipBackground(view))
                    .show();
                return;
            }
            if (listView.getAdapter() == searchAdapter || item != null && item.exception != null) {
                ArrayList<NotificationsSettingsActivity.NotificationException> arrayList;
                NotificationsSettingsActivity.NotificationException exception;
                boolean newException;
                if (listView.getAdapter() == searchAdapter) {
                    Object object = searchAdapter.getObject(position);
                    if (object instanceof NotificationsSettingsActivity.NotificationException) {
                        arrayList = searchAdapter.searchResult;
                        exception = (NotificationsSettingsActivity.NotificationException) object;
                        newException = false;
                    } else {
                        long did;
                        if (object instanceof TLGen_User) {
                            TLGen_User user = (TLGen_User) object;
                            did = user.id;
                        } else {
                            TLGen_Chat chat = (TLGen_Chat) object;
                            did = -chat.id;
                        }
                        if (exceptionsDict.containsKey(did)) {
                            exception = exceptionsDict.get(did);
                            newException = false;
                        } else {
                            newException = true;
                            exception = new NotificationsSettingsActivity.NotificationException();
                            exception.did = did;
                            if (object instanceof TLGen_User) {
                                TLGen_User user = (TLGen_User) object;
                                exception.did = user.id;
                            } else {
                                TLGen_Chat chat = (TLGen_Chat) object;
                                exception.did = -chat.id;
                            }
                        }
                        arrayList = exceptions;
                    }
                } else {
                    if (item.exception.auto) {
                        return;
                    }
                    arrayList = exceptions;
                    exception = item.exception;
                    newException = false;
                }
                if (exception == null) {
                    return;
                }

                long did = exception.did;
                boolean defaultEnabled = NotificationsController.getInstance(currentAccount).isGlobalNotificationsEnabled(did, false, false);
                ChatNotificationsPopupWrapper chatNotificationsPopupWrapper = new ChatNotificationsPopupWrapper(context, currentAccount, null, true, true, new ChatNotificationsPopupWrapper.Callback() {
                    @Override
                    public void toggleSound() {
                        String key = NotificationsController.getSharedPrefKey(did, topicId);
                        SharedPreferences preferences = MessagesController.getNotificationsSettings(currentAccount);
                        boolean enabled = !preferences.getBoolean("sound_enabled_" + key, true);
                        preferences.edit().putBoolean("sound_enabled_" + key, enabled).apply();
                        if (BulletinFactory.canShowBulletin(NotificationsCustomSettingsActivity.this)) {
                            BulletinFactory.createSoundEnabledBulletin(NotificationsCustomSettingsActivity.this, enabled ? NotificationsController.SETTING_SOUND_ON : NotificationsController.SETTING_SOUND_OFF, getResourceProvider()).show();
                        }
                    }

                    @Override
                    public void muteFor(int timeInSeconds) {
                        if (timeInSeconds == 0) {
                            if (getMessagesController().isDialogMuted(did, topicId)) {
                                toggleMute();
                            }
                            if (BulletinFactory.canShowBulletin(NotificationsCustomSettingsActivity.this)) {
                                BulletinFactory.createMuteBulletin(NotificationsCustomSettingsActivity.this, NotificationsController.SETTING_MUTE_UNMUTE, timeInSeconds, getResourceProvider()).show();
                            }
                        } else {
                            getNotificationsController().muteUntil(did, topicId, timeInSeconds);
                            if (BulletinFactory.canShowBulletin(NotificationsCustomSettingsActivity.this)) {
                                BulletinFactory.createMuteBulletin(NotificationsCustomSettingsActivity.this, NotificationsController.SETTING_MUTE_CUSTOM, timeInSeconds, getResourceProvider()).show();
                            }
                        }
                        update();
                    }

                    @Override
                    public void showCustomize() {
                        if (did != 0) {
                            Bundle args = new Bundle();
                            args.putLong("dialog_id", did);
                            ProfileNotificationsActivity fragment = new ProfileNotificationsActivity(args);
                            fragment.setDelegate(new ProfileNotificationsActivity.ProfileNotificationsActivityDelegate() {
                                @Override
                                public void didCreateNewException(NotificationsSettingsActivity.NotificationException exception) {}

                                @Override
                                public void didRemoveException(long dialog_id) {
                                    setDefault();
                                }
                            });
                            presentFragment(fragment);
                        }
                    }

                    @Override
                    public void toggleMute() {
                        boolean muted = getMessagesController().isDialogMuted(did, topicId);
                        getNotificationsController().muteDialog(did, topicId, !muted);
                        BulletinFactory.createMuteBulletin(NotificationsCustomSettingsActivity.this, getMessagesController().isDialogMuted(did, topicId), null).show();
                        update();
                    }

                    private void update() {
                        if (getMessagesController().isDialogMuted(did, topicId) != defaultEnabled) {
                            setDefault();
                        } else {
                            setNotDefault();
                        }
                    }

                    private void setNotDefault() {
                        SharedPreferences preferences = getNotificationsSettings();
                        exception.hasCustom = preferences.getBoolean("custom_" + exception.did, false);
                        exception.notify = preferences.getInt("notify2_" + exception.did, 0);
                        if (exception.notify != 0) {
                            int time = preferences.getInt("notifyuntil_" + exception.did, -1);
                            if (time != -1) {
                                exception.muteUntil = time;
                            }
                        }
                        if (newException) {
                            exceptions.add(exception);
                            exceptionsDict.put(exception.did, exception);
                            updateRows(true);
                        } else {
                            listView.getAdapter().notifyItemChanged(position);
                        }
                        simpleActionBar.closeSearchField();
                    }

                    private void setDefault() {
                        if (newException) {
                            return;
                        }
                        if (arrayList != exceptions) {
                            int idx = exceptions.indexOf(exception);
                            if (idx >= 0) {
                                exceptions.remove(idx);
                                exceptionsDict.remove(exception.did);
                            }
                        }
                        arrayList.remove(exception);
                        if (arrayList == exceptions) {
                            updateRows(true);
                            checkRowsEnabled();
                        } else {
                            updateRows(true);
                            searchAdapter.notifyItemChanged(position);
                        }
                        simpleActionBar.closeSearchField();
                    }
                }, getResourceProvider());
                chatNotificationsPopupWrapper.update(did, topicId, null);
                chatNotificationsPopupWrapper.showAsOptions(NotificationsCustomSettingsActivity.this, view, x, y, false);
                return;
            }
            if (item == null) {
                return;
            }

            if (item.id == 6) {
                Bundle args = new Bundle();
                args.putBoolean("onlySelect", true);
                args.putBoolean("checkCanWrite", false);
                if (currentType == TYPE_GROUP) {
                    args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_GROUPS_ONLY);
                } else if (currentType == TYPE_CHANNEL) {
                    args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_CHANNELS_ONLY);
                } else {
                    args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_USERS_ONLY);
                }
                DialogsActivity activity = new DialogsActivity(args);
                activity.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
                    long did = dids.get(0).dialogId;
                    if (currentType == TYPE_STORIES) {
                        if (autoExceptions != null) {
                            Iterator<NotificationsSettingsActivity.NotificationException> i = autoExceptions.iterator();
                            while (i.hasNext()) {
                                NotificationsSettingsActivity.NotificationException n = i.next();
                                if (n.did == did) {
                                    i.remove();
                                }
                            }
                        }
                        if (exceptions != null) {
                            Iterator<NotificationsSettingsActivity.NotificationException> i = exceptions.iterator();
                            while (i.hasNext()) {
                                NotificationsSettingsActivity.NotificationException n = i.next();
                                if (n.did == did) {
                                    i.remove();
                                }
                            }
                        }
                        NotificationsSettingsActivity.NotificationException n = new NotificationsSettingsActivity.NotificationException();
                        n.did = did;
                        n.story = true;
                        n.notify = storiesEnabled != null && storiesEnabled ? Integer.MAX_VALUE : 0;
                        if (exceptions == null) {
                            exceptions = new ArrayList<>();
                        }
                        exceptions.add(n);
                        updateRows(true);
                    } else {
                        Bundle args2 = new Bundle();
                        args2.putLong("dialog_id", did);
                        args2.putBoolean("exception", true);
                        ProfileNotificationsActivity profileNotificationsActivity = new ProfileNotificationsActivity(args2, getResourceProvider());
                        profileNotificationsActivity.setDelegate(exception -> {
                            exceptions.add(0, exception);
                            updateRows(true);
                        });
                        presentFragment(profileNotificationsActivity, true);
                    }
                    return true;
                });
                presentFragment(activity);
            } else if (item.id == 7) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
                builder.setTitle(getString("NotificationsDeleteAllExceptionTitle", R.string.NotificationsDeleteAllExceptionTitle));
                builder.setMessage(getString("NotificationsDeleteAllExceptionAlert", R.string.NotificationsDeleteAllExceptionAlert));
                builder.setPositiveButton(getString("Delete", R.string.Delete), (dialogInterface, i) -> {
                    SharedPreferences preferences = getNotificationsSettings();
                    SharedPreferences.Editor editor = preferences.edit();
                    for (int a = 0, N = exceptions.size(); a < N; a++) {
                        NotificationsSettingsActivity.NotificationException exception = exceptions.get(a);
                        if (currentType == TYPE_STORIES) {
                            editor.remove("stories_" + exception.did);
                        } else {
                            editor.remove("notify2_" + exception.did).remove("custom_" + exception.did);
                        }
                        getMessagesStorage().setDialogFlags(exception.did, 0);
                        TLGen_Dialog dialog = getMessagesController().dialogs_dict.get(exception.did);
                        if (dialog != null) {
                            dialog.notify_settings = new TLGen_PeerNotifySettings_peerNotifySettings();
                        }
                    }
                    editor.commit();
                    for (int a = 0, N = exceptions.size(); a < N; a++) {
                        NotificationsSettingsActivity.NotificationException exception = exceptions.get(a);
                        getNotificationsController().updateServerNotificationsSettings(exception.did, topicId, false);
                    }

                    exceptions.clear();
                    exceptionsDict.clear();
                    updateRows(true);
                    getNotificationCenter().postNotificationName(NotificationCenter.notificationsSettingsUpdated);
                });
                builder.setNegativeButton(getString("Cancel", R.string.Cancel), null);
                AlertDialog alertDialog = builder.create();
                showDialog(alertDialog);
                TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (button != null) {
                    ThemeBind.textColor(button, Theme.key_text_RedBold);
                }
            } else if (item.id == BUTTON_ENABLE || item.id == BUTTON_NEW_STORIES) {
                enabled = getNotificationsController().isGlobalNotificationsEnabled(currentType);

                if (currentType == TYPE_STORIES) {
                    SharedPreferences preferences = getNotificationsSettings();
                    SharedPreferences.Editor editor = preferences.edit();
                    enabled = storiesEnabled != null && storiesEnabled;
                    if (storiesAuto && enabled) {
                        editor.remove("EnableAllStories");
                        storiesEnabled = null;
                    } else {
                        editor.putBoolean("EnableAllStories", !enabled);
                        storiesEnabled = !enabled;
                    }
                    editor.apply();
                    getNotificationsController().updateServerNotificationsSettings(currentType);
                    updateRows(true);
                    if (showAutoExceptions != (storiesEnabled == null)) {
                        toggleShowAutoExceptions();
                    }
                    checkRowsEnabled();
                    return;
                }

                if (!enabled) {
                    getNotificationsController().setGlobalNotificationsEnabled(currentType, 0);
                    updateRows(true);
                } else {
                    AlertsCreator.showCustomNotificationsDialog(NotificationsCustomSettingsActivity.this, 0, 0, currentType, exceptions, autoExceptions, currentAccount, param -> {
                        updateRows(true);
                    });
                }
            } else if (item.id == 3) {
                if (!view.isEnabled()) {
                    return;
                }
                try {
                    Bundle bundle = new Bundle();
                    bundle.putInt("type", currentType);
                    presentFragment(new NotificationsSoundActivity(bundle, getResourceProvider()));
                } catch (Exception e) {
                    FileLog.e(e);
                }
            } else if (item.viewType == VIEW_TYPE_COLOR) {
                if (view instanceof SettingsRow && ((SettingsRow) view).dropdown != null) {
                    ((SettingsRow) view).dropdown.open();
                }
            } else if (item.id == BUTTON_IMPORTANT_STORIES) {
                if (!view.isEnabled()) {
                    return;
                }
                SharedPreferences preferences = getNotificationsSettings();
                if (preferences.getBoolean("EnableAllStories", false)) {
                    return;
                }
                SharedPreferences.Editor editor = preferences.edit();
                if (storiesEnabled != null) {
                    editor.remove("EnableAllStories");
                    storiesEnabled = null;
                    item.checked = storiesAuto = true;
                } else {
                    editor.putBoolean("EnableAllStories", false);
                    storiesEnabled = false;
                    item.checked = storiesAuto = false;
                }
                if (view instanceof SettingsRow) ((SettingsRow) view).toggle.setChecked(storiesAuto);
                editor.commit();
                if (storiesAuto != showAutoExceptions) {
                    toggleShowAutoExceptions();
                }
                getNotificationsController().updateServerNotificationsSettings(currentType);
                checkRowsEnabled();
            } else if (item.id == 0) {
                if (!view.isEnabled()) {
                    return;
                }
                SharedPreferences preferences = getNotificationsSettings();
                SharedPreferences.Editor editor = preferences.edit();
                if (currentType == TYPE_PRIVATE) {
                    enabled = preferences.getBoolean("EnablePreviewAll", true);
                    editor.putBoolean("EnablePreviewAll", !enabled);
                } else if (currentType == TYPE_GROUP) {
                    enabled = preferences.getBoolean("EnablePreviewGroup", true);
                    editor.putBoolean("EnablePreviewGroup", !enabled);
                } else if (currentType == TYPE_STORIES) {
                    enabled = !preferences.getBoolean("EnableHideStoriesSenders", false);
                    editor.putBoolean("EnableHideStoriesSenders", enabled);
                } else if (currentType == TYPE_REACTIONS_MESSAGES || currentType == TYPE_REACTIONS_STORIES) {
                    enabled = preferences.getBoolean("EnableReactionsPreview", true);
                    editor.putBoolean("EnableReactionsPreview", !enabled);
                } else {
                    enabled = preferences.getBoolean("EnablePreviewChannel", true);
                    editor.putBoolean("EnablePreviewChannel", !enabled);
                }
                editor.commit();
                getNotificationsController().updateServerNotificationsSettings(currentType);
                item.checked = !enabled;
                if (view instanceof SettingsRow) ((SettingsRow) view).toggle.setChecked(!enabled);
            }

    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    private boolean rowEnabled(ItemInner item) {
        if (isAdditionalOption(item) && (!expanded || additionalOptionsProgress < 1f)) return false;
        if (item.id == BUTTON_IMPORTANT_STORIES || item.id == BUTTON_NEW_STORIES
                || item.id == BUTTON_ENABLE || item.viewType == VIEW_TYPE_CHECK2
                || item.viewType == VIEW_TYPE_BUTTON || item.viewType == VIEW_TYPE_EXPAND) return true;
        if (currentType == -1 || currentType != TYPE_STORIES && (exceptions == null || !exceptions.isEmpty())) return true;
        if (currentType == TYPE_STORIES) {
            return storiesEnabled == null || storiesEnabled || exceptions != null && !exceptions.isEmpty();
        }
        return getNotificationsController().isGlobalNotificationsEnabled(currentType);
    }

    private void checkRowsEnabled() {
        if (listView == null || listView.getAdapter() != adapter) return;
        for (int i = 0; i < listView.getChildCount(); i++) {
            View child = listView.getChildAt(i);
            int position = listView.getChildAdapterPosition(child);
            if (child instanceof SettingsRow && position >= 0 && position < items.size()) {
                ((SettingsRow) child).setControlsEnabled(rowEnabled(items.get(position)));
            }
        }
    }

    private void loadExceptions() {
        final ArrayList<TLGen_TopPeer> topPeers;
        if (currentType == TYPE_STORIES) {
            MediaDataController.getInstance(currentAccount).loadHints(true);
            topPeers = new ArrayList<>(MediaDataController.getInstance(currentAccount).hints);
        } else {
            topPeers = null;
        }
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            ArrayList<NotificationsSettingsActivity.NotificationException> usersResult = new ArrayList<>();
            ArrayList<NotificationsSettingsActivity.NotificationException> chatsResult = new ArrayList<>();
            ArrayList<NotificationsSettingsActivity.NotificationException> storiesResult = new ArrayList<>();
            ArrayList<NotificationsSettingsActivity.NotificationException> storiesAutoResult = new ArrayList<>();
            ArrayList<NotificationsSettingsActivity.NotificationException> channelsResult = new ArrayList<>();
            LongSparseArray<NotificationsSettingsActivity.NotificationException> waitingForLoadExceptions = new LongSparseArray<>();

            ArrayList<Long> usersToLoad = new ArrayList<>();
            ArrayList<Long> chatsToLoad = new ArrayList<>();
            ArrayList<Integer> encryptedChatsToLoad = new ArrayList<>();

            ArrayList<TLGen_User> users = new ArrayList<>();
            ArrayList<TLGen_Chat> chats = new ArrayList<>();
            ArrayList<TLRPC.EncryptedChat> encryptedChats = new ArrayList<>();
            long selfId = getUserConfig().clientUserId;

            SharedPreferences preferences = getNotificationsSettings();
            Map<String, ?> values = preferences.getAll();
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                String key = entry.getKey();
                if (key.startsWith("notify2_")) {
                    key = key.replace("notify2_", "");

                    long did = Utilities.parseLong(key);
                    if (did != 0 && did != selfId) {
                        NotificationsSettingsActivity.NotificationException exception = new NotificationsSettingsActivity.NotificationException();
                        exception.did = did;
                        exception.hasCustom = preferences.getBoolean("custom_" + did, false);
                        exception.notify = (Integer) entry.getValue();
                        if (exception.notify != 0) {
                            Integer time = (Integer) values.get("notifyuntil_" + key);
                            if (time != null) {
                                exception.muteUntil = time;
                            }
                        }

                        if (DialogObject.isEncryptedDialog(did)) {
                            int encryptedChatId = DialogObject.getEncryptedChatId(did);
                            TLRPC.EncryptedChat encryptedChat = getMessagesController().getEncryptedChat(encryptedChatId);
                            if (encryptedChat == null) {
                                encryptedChatsToLoad.add(encryptedChatId);
                                waitingForLoadExceptions.put(did, exception);
                            } else {
                                TLGen_User user = getMessagesController().getUser(encryptedChat.user_id);
                                if (user == null) {
                                    usersToLoad.add(encryptedChat.user_id);
                                    waitingForLoadExceptions.put(encryptedChat.user_id, exception);
                                } else if (user.deleted) {
                                    continue;
                                }
                            }
                            usersResult.add(exception);
                        } else if (DialogObject.isUserDialog(did)) {
                            TLGen_User user = getMessagesController().getUser(did);
                            if (user == null) {
                                usersToLoad.add(did);
                                waitingForLoadExceptions.put(did, exception);
                            } else if (user.deleted) {
                                continue;
                            }
                            usersResult.add(exception);
                        } else {
                            TLGen_Chat chat = getMessagesController().getChat(-did);
                            if (chat == null) {
                                chatsToLoad.add(-did);
                                waitingForLoadExceptions.put(did, exception);
                                continue;
                            } else if (chat.left || chat.kicked || chat.migrated_to != null) {
                                continue;
                            }
                            if (ChatObject.isChannel(chat) && !chat.megagroup) {
                                channelsResult.add(exception);
                            } else {
                                chatsResult.add(exception);
                            }
                        }
                    }
                }
            }
            final HashSet<Long> customStories = new HashSet<>();
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                String key = entry.getKey();
                if (key.startsWith("stories_")) {
                    key = key.substring(8);
                    try {
                        long did = Utilities.parseLong(key);
                        if (did != 0 && did != selfId) {
                            NotificationsSettingsActivity.NotificationException exception = new NotificationsSettingsActivity.NotificationException();
                            exception.did = did;
                            exception.story = true;
                            exception.notify = ((Boolean) entry.getValue()) ? 0 : Integer.MAX_VALUE;
                            if (DialogObject.isUserDialog(did)) {
                                TLGen_User user = getMessagesController().getUser(did);
                                if (user == null) {
                                    usersToLoad.add(did);
                                    waitingForLoadExceptions.put(did, exception);
                                } else if (user.deleted) {
                                    continue;
                                }
                                storiesResult.add(exception);
                                customStories.add(did);
                            }
                        }
                    } catch (Exception ignore) {}
                }
            }
            if (topPeers != null) {
                Collections.sort(topPeers, Comparator.comparingDouble(a -> a.rating));
                for (int i = Math.max(0, topPeers.size() - 6); i < topPeers.size(); ++i) {
                    TLGen_TopPeer topPeer = topPeers.get(i);
                    final long did = DialogObject.getPeerDialogId(topPeer.peer);
                    if (!customStories.contains(did)) {
                        NotificationsSettingsActivity.NotificationException exception = new NotificationsSettingsActivity.NotificationException();
                        exception.did = did;
                        exception.story = true;
                        exception.notify = 0;
                        exception.auto = true;
                        if (DialogObject.isUserDialog(did)) {
                            TLGen_User user = getMessagesController().getUser(did);
                            if (user == null) {
                                usersToLoad.add(did);
                                waitingForLoadExceptions.put(did, exception);
                            } else if (user.deleted) {
                                continue;
                            }
                            storiesAutoResult.add(0, exception);
                            customStories.add(did);
                        }
                    }
                }
            }
            if (waitingForLoadExceptions.size() != 0) {
                try {
                    if (!encryptedChatsToLoad.isEmpty()) {
                        getMessagesStorage().getEncryptedChatsInternal(TextUtils.join(",", encryptedChatsToLoad), encryptedChats, usersToLoad);
                    }
                    if (!usersToLoad.isEmpty()) {
                        getMessagesStorage().getUsersInternal(usersToLoad, users);
                    }
                    if (!chatsToLoad.isEmpty()) {
                        getMessagesStorage().getChatsInternal(TextUtils.join(",", chatsToLoad), chats);
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                }
                for (int a = 0, size = chats.size(); a < size; a++) {
                    TLGen_Chat chat = chats.get(a);
                    if (chat.left || chat.kicked || chat.migrated_to != null) {
                        continue;
                    }
                    NotificationsSettingsActivity.NotificationException exception = waitingForLoadExceptions.get(-chat.id);
                    waitingForLoadExceptions.remove(-chat.id);

                    if (exception != null) {
                        if (ChatObject.isChannel(chat) && !chat.megagroup) {
                            channelsResult.add(exception);
                        } else {
                            chatsResult.add(exception);
                        }
                    }
                }
                for (int a = 0, size = users.size(); a < size; a++) {
                    TLGen_User user = users.get(a);
                    if (user.deleted) {
                        continue;
                    }
                    waitingForLoadExceptions.remove(user.id);
                }
                for (int a = 0, size = encryptedChats.size(); a < size; a++) {
                    TLRPC.EncryptedChat encryptedChat = encryptedChats.get(a);
                    waitingForLoadExceptions.remove(DialogObject.makeEncryptedDialogId(encryptedChat.id));
                }
                for (int a = 0, size = waitingForLoadExceptions.size(); a < size; a++) {
                    long did = waitingForLoadExceptions.keyAt(a);
                    if (DialogObject.isChatDialog(did)) {
                        chatsResult.remove(waitingForLoadExceptions.valueAt(a));
                        channelsResult.remove(waitingForLoadExceptions.valueAt(a));
                    } else {
                        usersResult.remove(waitingForLoadExceptions.valueAt(a));
                    }
                }
            }
            AndroidUtilities.runOnUIThread(() -> {
                getMessagesController().putUsers(users, true);
                getMessagesController().putChats(chats, true);
                getMessagesController().putEncryptedChats(encryptedChats, true);
                if (currentType == TYPE_PRIVATE) {
                    exceptions = usersResult;
                } else if (currentType == TYPE_GROUP) {
                    exceptions = chatsResult;
                } else if (currentType == TYPE_STORIES) {
                    exceptions = storiesResult;
                    autoExceptions = storiesAutoResult;
                } else {
                    exceptions = channelsResult;
                }
                updateRows(true);
            });
        });
    }

    private final int[] vibrateLabels = new int[] {
        R.string.VibrationDefault,
        R.string.Short,
        R.string.VibrationDisabled,
        R.string.Long,
        R.string.OnlyIfSilent
    };

    private final int[] popupOptions = new int[] {
        R.string.NoPopup,
        R.string.OnlyWhenScreenOn,
        R.string.OnlyWhenScreenOff,
        R.string.AlwaysShowPopup
    };

    private final int[] priorityOptions = new int[] {
        R.string.NotificationsPriorityHigh,
        R.string.NotificationsPriorityUrgent,
        R.string.NotificationsPriorityUrgent,
        R.string.NotificationsPriorityMedium,
        R.string.NotificationsPriorityLow,
        R.string.NotificationsPriorityMedium
    };

    private static final int BUTTON_ENABLE = 100;
    private static final int BUTTON_NEW_STORIES = 101;
    private static final int BUTTON_IMPORTANT_STORIES = 102;
    private static final int BUTTON_MESSAGES_REACTIONS = 103;
    private static final int BUTTON_STORIES_REACTIONS = 104;

    @Keep
    public int newRow = -1;
    @Keep
    public int showRow = -1;
    @Keep
    public int importantRow = -1;
    @Keep
    public int messagesRow = -1;
    @Keep
    public int storiesRow = -1;
    @Keep
    public int previewRow = -1;
    @Keep
    public int showSenderRow = -1;
    @Keep
    public int soundRow = -1;
    @Keep
    public int addExceptionRow = -1;
    @Keep
    public int deleteExceptionsRow = -1;
    @Keep
    public int lightColorRow = -1;
    @Keep
    public int vibrateRow = -1;
    @Keep
    public int popupRow = -1;
    @Keep
    public int priorityRow = -1;

    public boolean expanded;
    private float additionalOptionsProgress;
    private android.animation.ValueAnimator additionalOptionsAnimator;

    private boolean isAdditionalOption(ItemInner item) {
        return item != null && (item.viewType == VIEW_TYPE_COLOR
                || item.viewType == VIEW_TYPE_SETTING && item.id != 3);
    }

    private void updateAdditionalOptionRows() {
        if (listView == null || listView.getAdapter() != adapter) return;
        for (int i = 0; i < listView.getChildCount(); i++) {
            View child = listView.getChildAt(i);
            if (child instanceof SettingsRow) {
                SettingsRow row = (SettingsRow) child;
                if (isAdditionalOption(row.item)) row.updateAdditionalVisibility();
            }
        }
        listView.requestLayout();
        listView.invalidate();
    }

    private void toggleAdditionalOptions() {
        if (listView == null || listView.getAdapter() != adapter) return;
        if (listView.getItemAnimator() != null) listView.getItemAnimator().endAnimations();
        expanded = !expanded;
        if (settingsEnd >= 0 && settingsEnd < items.size()) {
            ItemInner next = ItemInner.asExpand(getString(expanded ? R.string.NotifyLessOptions : R.string.NotifyMoreOptions), !expanded);
            items.set(settingsEnd, next);
            RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(settingsEnd);
            if (holder != null && holder.itemView instanceof SettingsRow) {
                ((SettingsRow) holder.itemView).bind(next, true);
            }
        }
        android.animation.ValueAnimator previous = additionalOptionsAnimator;
        additionalOptionsAnimator = null;
        if (previous != null) previous.cancel();
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(
                additionalOptionsProgress, expanded ? 1f : 0f);
        additionalOptionsAnimator = animator;
        animator.setDuration(org.telegram.ui.Components.OriGramSheetMotion.HEIGHT_DURATION);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(animation -> {
            if (additionalOptionsAnimator != animator) return;
            additionalOptionsProgress = (Float) animation.getAnimatedValue();
            updateAdditionalOptionRows();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (additionalOptionsAnimator != animator) return;
                additionalOptionsAnimator = null;
                additionalOptionsProgress = expanded ? 1f : 0f;
                updateAdditionalOptionRows();
            }
        });
        updateAdditionalOptionRows();
        animator.start();
    }

    public void updateRows(boolean animated) {
        if (additionalOptionsAnimator == null) additionalOptionsProgress = expanded ? 1f : 0f;
        newRow = -1;
        showRow = -1;
        importantRow = -1;
        messagesRow = -1;
        storiesRow = -1;
        previewRow = -1;
        showSenderRow = -1;
        soundRow = -1;
        addExceptionRow = -1;
        deleteExceptionsRow = -1;
        lightColorRow = -1;
        popupRow = -1;
        vibrateRow = -1;
        priorityRow = -1;

        oldItems.clear();
        oldItems.addAll(items);
        items.clear();

        SharedPreferences prefs = getNotificationsSettings();
        boolean enabled = false;
        if (currentType != -1) {
            items.add(ItemInner.asHeader(getString(R.string.NotifyMeAbout)));
            if (currentType == TYPE_STORIES) {
                newRow = items.size();
                items.add(ItemInner.asCheck(BUTTON_NEW_STORIES, getString(R.string.NotifyMeAboutNewStories), prefs.getBoolean("EnableAllStories", false)));
                if (!prefs.getBoolean("EnableAllStories", false)) {
                    importantRow = items.size();
                    items.add(ItemInner.asCheck(BUTTON_IMPORTANT_STORIES, getString(R.string.NotifyMeAboutImportantStories), storiesAuto && (storiesEnabled == null || !storiesEnabled)));
                }
                items.add(ItemInner.asShadow(-1, getString(R.string.StoryAutoExceptionsInfo)));
            } else if (currentType == TYPE_REACTIONS_MESSAGES || currentType == TYPE_REACTIONS_STORIES) {
                messagesRow = items.size();
                items.add(ItemInner.asCheck2(
                    BUTTON_MESSAGES_REACTIONS,
                    R.drawable.msg_markunread,
                    getString(R.string.NotifyMeAboutMessagesReactions),
                    getString(
                        !prefs.getBoolean("EnableReactionsMessages", true) ?
                            R.string.NotifyFromNobody :
                        prefs.getBoolean("EnableReactionsMessagesContacts", false) ?
                            R.string.NotifyFromContacts :
                            R.string.NotifyFromEveryone
                    ),
                    prefs.getBoolean("EnableReactionsMessages", true)
                ));
                storiesRow = items.size();
                items.add(ItemInner.asCheck2(
                    BUTTON_STORIES_REACTIONS,
                    R.drawable.msg_stories_saved,
                    getString(R.string.NotifyMeAboutStoriesReactions),
                    getString(
                        !prefs.getBoolean("EnableReactionsStories", true) ?
                            R.string.NotifyFromNobody :
                        prefs.getBoolean("EnableReactionsStoriesContacts", false) ?
                            R.string.NotifyFromContacts :
                            R.string.NotifyFromEveryone
                    ),
                    prefs.getBoolean("EnableReactionsStories", true)
                ));
                items.add(ItemInner.asShadow(-1, null));
            } else {
                int text;
                if (currentType == TYPE_PRIVATE) {
                    text = R.string.NotifyMeAboutPrivate;
                } else if (currentType == TYPE_GROUP) {
                    text = R.string.NotifyMeAboutGroups;
                } else {
                    text = R.string.NotifyMeAboutChannels;
                }
                showRow = items.size();
                items.add(ItemInner.asCheck(BUTTON_ENABLE, getString(text), getNotificationsController().isGlobalNotificationsEnabled(currentType)));
                items.add(ItemInner.asShadow(-1, null));
            }
            items.add(ItemInner.asHeader(getString(R.string.SETTINGS)));
            settingsStart = items.size() - 1;

            if (currentType == TYPE_STORIES) {
                showSenderRow = items.size();
                items.add(ItemInner.asCheck(0, getString(R.string.NotificationShowSenderNames), !prefs.getBoolean("EnableHideStoriesSenders", false)));
            } else if (currentType == TYPE_REACTIONS_MESSAGES || currentType == TYPE_REACTIONS_STORIES) {
                showSenderRow = items.size();
                items.add(ItemInner.asCheck(0, getString(R.string.NotificationShowSenderNames), prefs.getBoolean("EnableReactionsPreview", true)));
            } else {
                switch (currentType) {
                    case TYPE_PRIVATE: enabled = prefs.getBoolean("EnablePreviewAll", true); break;
                    case TYPE_GROUP:   enabled = prefs.getBoolean("EnablePreviewGroup", true); break;
                    case TYPE_CHANNEL: enabled = prefs.getBoolean("EnablePreviewChannel", true); break;
                }
                previewRow = items.size();
                items.add(ItemInner.asCheck(0, getString(R.string.MessagePreview), enabled));
            }

            soundRow = items.size();
            items.add(ItemInner.asSetting(3, getString("Sound", R.string.Sound), getSound()));

            {
                // Keep options in the adapter and animate their measured height.
                lightColorRow = items.size();
                items.add(ItemInner.asColor(getString("LedColor", R.string.LedColor), getLedColor()));

                int vibrate = 0;
                switch (currentType) {
                    case TYPE_PRIVATE:
                        vibrate = prefs.getInt("vibrate_messages", 0);
                        break;
                    case TYPE_GROUP:
                        vibrate = prefs.getInt("vibrate_group", 0);
                        break;
                    case TYPE_STORIES:
                        vibrate = prefs.getInt("vibrate_stories", 0);
                        break;
                    case TYPE_CHANNEL:
                        vibrate = prefs.getInt("vibrate_channel", 0);
                        break;
                    case TYPE_REACTIONS_MESSAGES:
                    case TYPE_REACTIONS_STORIES:
                        vibrate = prefs.getInt("vibrate_react", 0);
                        break;
                }

                vibrateRow = items.size();
                items.add(ItemInner.asSetting(1, getString("Vibrate", R.string.Vibrate), getString(vibrateLabels[Utilities.clamp(vibrate, vibrateLabels.length - 1, 0)])));

                if (currentType == TYPE_PRIVATE || currentType == TYPE_GROUP) {
                    popupRow = items.size();
                    items.add(ItemInner.asSetting(2, getString("PopupNotification", R.string.PopupNotification), getPopupOption()));
                }

                if (Build.VERSION.SDK_INT >= 21) {
                    priorityRow = items.size();
                    items.add(ItemInner.asSetting(4, getString("NotificationsImportance", R.string.NotificationsImportance), getPriorityOption()));
                }

            }
            items.add(ItemInner.asExpand(getString(expanded ? R.string.NotifyLessOptions : R.string.NotifyMoreOptions), !expanded));
            settingsEnd = items.size() - 1;

            items.add(ItemInner.asShadow(-2, null));
        }
        if (currentType != TYPE_REACTIONS_MESSAGES && currentType != TYPE_REACTIONS_STORIES) {
            if (currentType != -1) {
                addExceptionRow = items.size();
                items.add(ItemInner.asButton(6, R.drawable.msg_contact_add, getString("NotificationsAddAnException", R.string.NotificationsAddAnException)));
            }
            exceptionsStart = items.size() - 1;
            if (autoExceptions != null && showAutoExceptions) {
                for (int i = 0; i < autoExceptions.size(); ++i) {
                    items.add(ItemInner.asException(autoExceptions.get(i)));
                }
            }
            if (exceptions != null) {
                for (int i = 0; i < exceptions.size(); ++i) {
                    items.add(ItemInner.asException(exceptions.get(i)));
                }
            }
            exceptionsEnd = items.size() - 1;
            if (currentType != -1 || exceptions != null && !exceptions.isEmpty()) {
                items.add(ItemInner.asShadow(-3, null));
            }
            if (exceptions != null && !exceptions.isEmpty()) {
                deleteExceptionsRow = items.size();
                items.add(ItemInner.asButton(7, 0, getString("NotificationsDeleteAllException", R.string.NotificationsDeleteAllException)));
            }
        } else {
            exceptionsStart = -1;
            exceptionsEnd = -1;
        }
        if (adapter != null) {
            if (animated) {
                adapter.setItems(oldItems, items);
            } else {
                adapter.notifyDataSetChanged();
            }
        }
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        updateRows(true);
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (resultCode == Activity.RESULT_OK) {
            Uri ringtone = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            String name = null;
            if (ringtone != null) {
                Ringtone rng = RingtoneManager.getRingtone(getParentActivity(), ringtone);
                if (rng != null) {
                    if (ringtone.equals(Settings.System.DEFAULT_NOTIFICATION_URI)) {
                        name = getString("SoundDefault", R.string.SoundDefault);
                    } else {
                        name = rng.getTitle(getParentActivity());
                    }
                    rng.stop();
                }
            }

            SharedPreferences preferences = getNotificationsSettings();
            SharedPreferences.Editor editor = preferences.edit();

            if (currentType == TYPE_PRIVATE) {
                if (name != null && ringtone != null) {
                    editor.putString("GlobalSound", name);
                    editor.putString("GlobalSoundPath", ringtone.toString());
                } else {
                    editor.putString("GlobalSound", "NoSound");
                    editor.putString("GlobalSoundPath", "NoSound");
                }
            } else if (currentType == TYPE_GROUP) {
                if (name != null && ringtone != null) {
                    editor.putString("GroupSound", name);
                    editor.putString("GroupSoundPath", ringtone.toString());
                } else {
                    editor.putString("GroupSound", "NoSound");
                    editor.putString("GroupSoundPath", "NoSound");
                }
            } else if (currentType == TYPE_CHANNEL) {
                if (name != null && ringtone != null) {
                    editor.putString("ChannelSound", name);
                    editor.putString("ChannelSoundPath", ringtone.toString());
                } else {
                    editor.putString("ChannelSound", "NoSound");
                    editor.putString("ChannelSoundPath", "NoSound");
                }
            } else if (currentType == TYPE_STORIES) {
                if (name != null && ringtone != null) {
                    editor.putString("StoriesSound", name);
                    editor.putString("StoriesSoundPath", ringtone.toString());
                } else {
                    editor.putString("StoriesSound", "NoSound");
                    editor.putString("StoriesSoundPath", "NoSound");
                }
            }
            getNotificationsController().deleteNotificationChannelGlobal(currentType);
            editor.commit();
            getNotificationsController().updateServerNotificationsSettings(currentType);
            RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(requestCode);
            if (holder != null) {
                adapter.onBindViewHolder(holder, requestCode);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        getNotificationCenter().addWeakObserver(this, NotificationCenter.notificationsSettingsUpdated);
        getNotificationCenter().addWeakObserver(this, NotificationCenter.reloadHints);
    }

    @Override
    public void onPause() {
        super.onPause();
        if (additionalOptionsAnimator != null) {
            android.animation.ValueAnimator previous = additionalOptionsAnimator;
            additionalOptionsAnimator = null;
            previous.cancel();
            additionalOptionsProgress = expanded ? 1f : 0f;
            updateAdditionalOptionRows();
        }
        getNotificationCenter().removeObserver(this, NotificationCenter.notificationsSettingsUpdated);
        getNotificationCenter().removeObserver(this, NotificationCenter.reloadHints);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.notificationsSettingsUpdated) {
            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }
        } else if (id == NotificationCenter.reloadHints) {
            loadExceptions();
        }
    }

    private class SearchAdapter extends RecyclerListView.SelectionAdapter {

        private Context mContext;
        private ArrayList<NotificationsSettingsActivity.NotificationException> searchResult = new ArrayList<>();
        private ArrayList<CharSequence> searchResultNames = new ArrayList<>();
        private Runnable searchRunnable;
        private SearchAdapterHelper searchAdapterHelper;

        public SearchAdapter(Context context) {
            mContext = context;
            searchAdapterHelper = new SearchAdapterHelper(true);
            searchAdapterHelper.setDelegate((searchId) -> {
                if (searchRunnable == null && !searchAdapterHelper.isSearchInProgress()) {
                    emptyView.showTextView();
                }
                notifyDataSetChanged();
            });
        }

        public void searchDialogs(final String query) {
            if (searchRunnable != null) {
                Utilities.searchQueue.cancelRunnable(searchRunnable);
                searchRunnable = null;
            }
            if (query == null) {
                searchResult.clear();
                searchResultNames.clear();
                searchAdapterHelper.mergeResults(null);
                searchAdapterHelper.queryServerSearch(null, true, currentType != TYPE_PRIVATE && currentType != TYPE_STORIES, true, false, false, 0, false, 0, 0);
                notifyDataSetChanged();
            } else {
                Utilities.searchQueue.postRunnable(searchRunnable = () -> processSearch(query), 300);
            }
        }

        private void processSearch(final String query) {
            AndroidUtilities.runOnUIThread(() -> {
                searchAdapterHelper.queryServerSearch(query, true, currentType != TYPE_PRIVATE && currentType != TYPE_STORIES, true, false, false, 0, false, 0, 0);
                final ArrayList<NotificationsSettingsActivity.NotificationException> contactsCopy = new ArrayList<>(exceptions);
                Utilities.searchQueue.postRunnable(() -> {
                    String search1 = query.trim().toLowerCase();
                    if (search1.length() == 0) {
                        updateSearchResults(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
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
                    ArrayList<NotificationsSettingsActivity.NotificationException> exceptionsArray = new ArrayList<>();
                    ArrayList<CharSequence> resultArrayNames = new ArrayList<>();

                    String[] names = new String[2];
                    for (int a = 0; a < contactsCopy.size(); a++) {
                        NotificationsSettingsActivity.NotificationException exception = contactsCopy.get(a);

                        TLObject object = null;

                        if (DialogObject.isEncryptedDialog(exception.did)) {
                            TLRPC.EncryptedChat encryptedChat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(exception.did));
                            if (encryptedChat != null) {
                                TLGen_User user = getMessagesController().getUser(encryptedChat.user_id);
                                if (user != null) {
                                    names[0] = ContactsController.formatName(user.first_name, user.last_name);
                                    names[1] = UserObject.getPublicUsername(user);
                                }
                            }
                        } else if (DialogObject.isUserDialog(exception.did)) {
                            TLGen_User user = getMessagesController().getUser(exception.did);
                            if (user == null || user.deleted) {
                                continue;
                            }
                            names[0] = ContactsController.formatName(user.first_name, user.last_name);
                            names[1] = UserObject.getPublicUsername(user);
                            object = user;
                        } else {
                            TLGen_Chat chat = getMessagesController().getChat(-exception.did);
                            if (chat != null) {
                                if (chat.left || chat.kicked || chat.migrated_to != null) {
                                    continue;
                                }
                                names[0] = chat.title;
                                names[1] = ChatObject.getPublicUsername(chat);
                                object = chat;
                            }
                        }

                        String originalName = names[0];
                        names[0] = names[0].toLowerCase();
                        String tName = LocaleController.getInstance().getTranslitString(names[0]);
                        if (names[0] != null && names[0].equals(tName)) {
                            tName = null;
                        }

                        int found = 0;
                        for (int b = 0; b < search.length; b++) {
                            String q = search[b];
                            if (names[0] != null && (names[0].startsWith(q) || names[0].contains(" " + q)) || tName != null && (tName.startsWith(q) || tName.contains(" " + q))) {
                                found = 1;
                            } else if (names[1] != null && names[1].startsWith(q)) {
                                found = 2;
                            }

                            if (found != 0) {
                                if (found == 1) {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName(originalName, null, q));
                                } else {
                                    resultArrayNames.add(AndroidUtilities.generateSearchName("@" + names[1], null, "@" + q));
                                }
                                exceptionsArray.add(exception);
                                if (object != null) {
                                    resultArray.add(object);
                                }
                                break;
                            }
                        }
                    }
                    updateSearchResults(resultArray, exceptionsArray, resultArrayNames);
                });
            });
        }

        private void updateSearchResults(final ArrayList<Object> result, final ArrayList<NotificationsSettingsActivity.NotificationException> exceptions, final ArrayList<CharSequence> names) {
            AndroidUtilities.runOnUIThread(() -> {
                if (!searching) {
                    return;
                }
                searchRunnable = null;
                searchResult = exceptions;
                searchResultNames = names;
                searchAdapterHelper.mergeResults(result);
                if (searching && !searchAdapterHelper.isSearchInProgress()) {
                    emptyView.showTextView();
                }
                notifyDataSetChanged();
            });
        }

        public Object getObject(int position) {
            if (position >= 0 && position < searchResult.size()) {
                return searchResult.get(position);
            } else {
                position -= searchResult.size() + 1;
                ArrayList<TLObject> globalSearch = searchAdapterHelper.getGlobalSearch();
                if (position >= 0 && position < globalSearch.size()) {
                    return searchAdapterHelper.getGlobalSearch().get(position);
                }
            }
            return null;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return true;
        }

        @Override
        public int getItemCount() {
            int count = searchResult.size();
            ArrayList<TLObject> globalSearch = searchAdapterHelper.getGlobalSearch();
            if (!globalSearch.isEmpty()) {
                count += 1 + globalSearch.size();
            }
            return count;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0: {
                    view = new UserCell(mContext, 4, 0, false, true);
                    break;
                }
                case 1:
                default: {
                    view = new GraySectionCell(mContext);
                    view.setBackgroundColor(0);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                }
            }

            // The section decoration uses row bounds. WRAP_CONTENT headers shrink the
            // entire background capsule to the width of the title.
            view.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case 0: {
                    UserCell cell = (UserCell) holder.itemView;
                    if (position < searchResult.size()) {
                        cell.setException(searchResult.get(position), searchResultNames.get(position), position != searchResult.size() - 1);
                        cell.setAddButtonVisible(false);
                    } else {
                        position -= searchResult.size() + 1;
                        ArrayList<TLObject> globalSearch = searchAdapterHelper.getGlobalSearch();
                        TLObject object = globalSearch.get(position);
                        cell.setData(object, null, getString("NotificationsOn", R.string.NotificationsOn), 0, position != globalSearch.size() - 1);
                        cell.setAddButtonVisible(true);
                    }
                    break;
                }
                case 1: {
                    GraySectionCell cell = (GraySectionCell) holder.itemView;
                    cell.setText(getString("AddToExceptions", R.string.AddToExceptions));
                    break;
                }
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == searchResult.size()) {
                return 1;
            }
            return 0;
        }
    }

    private static final int VIEW_TYPE_HEADER = 0;
    private static final int VIEW_TYPE_CHECK = 1;
    private static final int VIEW_TYPE_USER = 2;
    private static final int VIEW_TYPE_COLOR = 3;
    private static final int VIEW_TYPE_SHADOW = 4;
    private static final int VIEW_TYPE_SETTING = 5;
    private static final int VIEW_TYPE_CHECK2 = 6;
    private static final int VIEW_TYPE_BUTTON = 7;
    private static final int VIEW_TYPE_EXPAND = 8;

    private static class ItemInner extends AdapterWithDiffUtils.Item {

        public int id;
        public int resId;
        public CharSequence text, text2;
        public NotificationsSettingsActivity.NotificationException exception;
        public int color;
        public boolean checked;

        private ItemInner(int viewType) {
            super(viewType, true);
        }

        public static ItemInner asHeader(CharSequence text) {
            ItemInner item = new ItemInner(VIEW_TYPE_HEADER);
            item.text = text;
            return item;
        }
        public static ItemInner asCheck(int id, CharSequence text, boolean checked) {
            ItemInner item = new ItemInner(VIEW_TYPE_CHECK);
            item.id = id;
            item.text = text;
            item.checked = checked;
            return item;
        }
        public static ItemInner asCheck2(int id, int icon, CharSequence text, CharSequence subtext, boolean checked) {
            ItemInner item = new ItemInner(VIEW_TYPE_CHECK2);
            item.id = id;
            item.resId = icon;
            item.text = text;
            item.text2 = subtext;
            item.checked = checked;
            return item;
        }
        public static ItemInner asException(NotificationsSettingsActivity.NotificationException exception) {
            ItemInner item = new ItemInner(VIEW_TYPE_USER);
            item.exception = exception;
            return item;
        }
        public static ItemInner asColor(CharSequence text, int color) {
            ItemInner item = new ItemInner(VIEW_TYPE_COLOR);
            item.text = text;
            item.color = color;
            return item;
        }
        public static ItemInner asShadow(int id, CharSequence text) {
            ItemInner item = new ItemInner(VIEW_TYPE_SHADOW);
            item.id = id;
            item.text = text;
            return item;
        }
        public static ItemInner asSetting(int id, CharSequence text, CharSequence value) {
            ItemInner item = new ItemInner(VIEW_TYPE_SETTING);
            item.id = id;
            item.text = text;
            item.text2 = value;
            return item;
        }
        public static ItemInner asButton(int id, int resId, CharSequence text) {
            ItemInner item = new ItemInner(VIEW_TYPE_BUTTON);
            item.id = id;
            item.resId = resId;
            item.text = text;
            return item;
        }
        public static ItemInner asExpand(CharSequence text, boolean expand) {
            ItemInner item = new ItemInner(VIEW_TYPE_EXPAND);
            item.text = text;
            item.resId = expand ? 1 : 0;
            return item;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ItemInner itemInner = (ItemInner) o;
            return id == itemInner.id && (viewType == VIEW_TYPE_COLOR || color == itemInner.color) && (viewType == VIEW_TYPE_EXPAND || resId == itemInner.resId && Objects.equals(text, itemInner.text) && (viewType == VIEW_TYPE_CHECK2 || Objects.equals(text2, itemInner.text2))) && exception == itemInner.exception;
        }

        @Override
        protected boolean contentsEquals(AdapterWithDiffUtils.Item o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ItemInner itemInner = (ItemInner) o;
            return id == itemInner.id && resId == itemInner.resId && color == itemInner.color && checked == itemInner.checked && Objects.equals(text, itemInner.text) && Objects.equals(text2, itemInner.text2) && exception == itemInner.exception;
        }
    }

    private final ArrayList<ItemInner> oldItems = new ArrayList<>();
    private final ArrayList<ItemInner> items = new ArrayList<>();

    private String categorySuffix() {
        if (currentType == TYPE_PRIVATE) return "messages";
        if (currentType == TYPE_GROUP) return "group";
        if (currentType == TYPE_STORIES) return "stories";
        if (currentType == TYPE_REACTIONS_MESSAGES || currentType == TYPE_REACTIONS_STORIES) return "react";
        return "channel";
    }

    private CharSequence settingLabel(CharSequence title, CharSequence value) {
        if (TextUtils.isEmpty(value)) return title;
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder(title);
        label.append('\n');
        int start = label.length();
        label.append(value);
        int flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        label.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, title.length(), flags);
        label.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, label.length(), flags);
        label.setSpan(new android.text.style.CharacterStyle() {
            @Override public void updateDrawState(android.text.TextPaint paint) {
                paint.setColor(OriGramSettingsCapsules.secondaryTextColor(resourceProvider));
            }
        }, start, label.length(), flags);
        return label;
    }

    private int settingIcon(ItemInner item) {
        if (item.viewType == VIEW_TYPE_CHECK2 || item.viewType == VIEW_TYPE_BUTTON && item.resId != 0) return item.resId;
        if (item.viewType == VIEW_TYPE_COLOR) return R.drawable.msg_colors;
        if (item.viewType == VIEW_TYPE_SETTING) {
            switch (item.id) {
                case 1: return R.drawable.msg_newphone;
                case 2: return R.drawable.msg_notifications;
                case 3: return R.drawable.settings_sounds;
                case 4: return R.drawable.msg_speed;
            }
        }
        if (item.viewType == VIEW_TYPE_CHECK) {
            if (item.id == BUTTON_NEW_STORIES) return R.drawable.msg_menu_stories;
            if (item.id == BUTTON_IMPORTANT_STORIES) return R.drawable.photo_star;
            if (item.id == BUTTON_ENABLE) return R.drawable.msg_notifications;
            if (item.id == 0) return currentType == TYPE_STORIES || currentType == TYPE_REACTIONS_MESSAGES || currentType == TYPE_REACTIONS_STORIES
                    ? R.drawable.msg_openprofile : R.drawable.msg_message;
        }
        if (item.viewType == VIEW_TYPE_BUTTON && item.id == 7) return R.drawable.msg_delete;
        return 0;
    }

    private final class SettingsRow extends LinearLayout {
        final int type;
        OriGramToggleButton toggle;
        OriGramActionButton action;
        OriGramDropdown dropdown;
        ItemInner item;
        int choiceId = -1;

        SettingsRow(Context context, int type) {
            super(context);
            this.type = type;
            setOrientation(VERTICAL);
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, false);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            if (type == VIEW_TYPE_CHECK || type == VIEW_TYPE_CHECK2) {
                toggle = new OriGramToggleButton(context, resourceProvider, "");
                toggle.setMaxLines(6);
                toggle.setMinHeight(dp(48));
                toggle.setOnClickListener(v -> {
                    if (item == null || !isEnabled()) return;
                    if (type == VIEW_TYPE_CHECK2) {
                        String key = reactionKey(false);
                        SharedPreferences prefs = getNotificationsSettings();
                        prefs.edit().putBoolean(key, !prefs.getBoolean(key, true)).apply();
                        updateRows(true);
                        getNotificationsController().updateServerNotificationsSettings(currentType);
                    } else click();
                });
                addView(toggle, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            if (isAdditionalOption(item)) {
                setMeasuredDimension(getMeasuredWidth(), Math.round(getMeasuredHeight() * additionalOptionsProgress));
            }
        }

        @Override protected void dispatchDraw(android.graphics.Canvas canvas) {
            if (!isAdditionalOption(item) || additionalOptionsProgress >= 1f) {
                super.dispatchDraw(canvas);
                return;
            }
            if (additionalOptionsProgress <= 0f) return;
            int save = canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }

        void updateAdditionalVisibility() {
            boolean additional = isAdditionalOption(item);
            setImportantForAccessibility(additional && (!expanded || additionalOptionsProgress < 1f)
                    ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            if (dropdown != null) dropdown.setAlpha(additional ? additionalOptionsProgress : 1f);
            if (additional) {
                boolean enabled = rowEnabled(item);
                if (isEnabled() != enabled) setControlsEnabled(enabled);
                requestLayout();
            }
        }

        String reactionKey(boolean contacts) {
            return (item.id == BUTTON_MESSAGES_REACTIONS ? "EnableReactionsMessages" : "EnableReactionsStories")
                    + (contacts ? "Contacts" : "");
        }

        void click() {
            int position = listView.getChildAdapterPosition(this);
            if (position >= 0 && item != null && rowEnabled(item) && listView.getAdapter() == adapter) {
                onRowClick(getContext(), this, position, getWidth() / 2f, getHeight() / 2f);
            }
        }

        void setControlsEnabled(boolean enabled) {
            super.setEnabled(enabled);
            setAlpha(enabled ? 1f : .52f);
            if (toggle != null) toggle.setEnabled(enabled);
            if (action != null) action.setEnabled(enabled);
            if (dropdown != null) {
                boolean available = enabled && (type != VIEW_TYPE_CHECK2 ||
                        getNotificationsSettings().getBoolean(reactionKey(false), true));
                dropdown.setEnabled(available);
            }
        }

        void ensureDropdown() {
            if (dropdown != null && choiceId == item.id) return;
            if (dropdown != null) removeView(dropdown);
            if (action != null) { removeView(action); action = null; }
            choiceId = item.id;
            if (type == VIEW_TYPE_COLOR) {
                String[] options = {getString(R.string.ColorRed), getString(R.string.ColorOrange),
                        getString(R.string.ColorYellow), getString(R.string.ColorGreen),
                        getString(R.string.ColorCyan), getString(R.string.ColorBlue),
                        getString(R.string.ColorViolet), getString(R.string.ColorPink),
                        getString(R.string.ColorWhite), getString(R.string.LedDisabled)};
                int[] values = java.util.Arrays.copyOf(TextColorCell.colorsToSave, options.length);
                int[] swatches = java.util.Arrays.copyOf(TextColorCell.colors, options.length);
                dropdown = new OriGramDropdown(getContext(), resourceProvider, item.text.toString(), options,
                        i -> getLedColor() == values[i],
                        i -> setLedColor(values[i]), false, null);
                dropdown.setLabelIcon(R.drawable.msg_colors);
                dropdown.setChoiceColors(swatches);
                dropdown.setUniformSecondaryColor(true);
                dropdown.setMenuMaxHeightDp(320);
                dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
                addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
                return;
            }
            final String key;
            final int[] values;
            final int[] labels;
            final int def;
            if (type == VIEW_TYPE_CHECK2) {
                dropdown = new OriGramDropdown(getContext(), resourceProvider, getString(R.string.NotifyAboutReactionsFrom),
                        new String[]{getString(R.string.NotifyAboutReactionsFromEveryone), getString(R.string.NotifyAboutReactionsFromContacts)},
                        i -> getNotificationsSettings().getBoolean(reactionKey(true), false) == (i == 1),
                        i -> {
                            getNotificationsSettings().edit().putBoolean(reactionKey(true), i == 1).apply();
                            getNotificationsController().updateServerNotificationsSettings(currentType);
                        }, false, null);
                dropdown.setLabelIcon(R.drawable.msg_reactions);
                dropdown.setChoiceIcons(R.drawable.msg_groups, R.drawable.msg_contacts);
                dropdown.setUniformSecondaryColor(true);
                dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(6);
                addView(dropdown, lp);
                return;
            }
            if (item.id == 1) {
                key = "vibrate_" + categorySuffix();
                values = new int[]{2, 0, 1, 3, 4};
                labels = new int[]{R.string.VibrationDisabled, R.string.VibrationDefault, R.string.Short, R.string.Long, R.string.OnlyIfSilent};
                def = 0;
            } else if (item.id == 2) {
                key = currentType == TYPE_PRIVATE ? "popupAll" : currentType == TYPE_GROUP ? "popupGroup" : "popupChannel";
                values = new int[]{0, 1, 2, 3};
                labels = popupOptions;
                def = 0;
            } else {
                key = "priority_" + categorySuffix();
                values = new int[]{4, 5, 0, 1};
                labels = new int[]{R.string.NotificationsPriorityLow, R.string.NotificationsPriorityMedium,
                        R.string.NotificationsPriorityHigh, R.string.NotificationsPriorityUrgent};
                def = 1;
            }
            final int setting = item.id;
            String[] options = new String[labels.length];
            for (int i = 0; i < labels.length; i++) options[i] = getString(labels[i]);
            dropdown = new OriGramDropdown(getContext(), resourceProvider, item.text.toString(), options,
                    i -> {
                        int value = getNotificationsSettings().getInt(key, def);
                        if (setting == 4) {
                            if (value == 2) value = 1;
                            if (value == 3) value = 5;
                        }
                        return value == values[i];
                    }, i -> {
                        getNotificationsSettings().edit().putInt(key, values[i]).commit();
                        if (setting != 2) getNotificationsController().deleteNotificationChannelGlobal(currentType);
                    }, false, null);
            dropdown.setLabelIcon(settingIcon(item));
            dropdown.setUniformSecondaryColor(true);
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
        }

        void bind(ItemInner next, boolean last) {
            item = next;
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, last);
            if (type == VIEW_TYPE_CHECK || type == VIEW_TYPE_CHECK2) {
                toggle.setText(next.text);
                int icon = settingIcon(next);
                if (icon != 0) toggle.setLabelIcon(icon);
                toggle.setContentDescription(next.text);
                toggle.setChecked(next.checked);
                if (type == VIEW_TYPE_CHECK2) {
                    ensureDropdown();
                    dropdown.refresh();
                }
            } else if (type == VIEW_TYPE_COLOR || type == VIEW_TYPE_SETTING && next.id != 3) {
                ensureDropdown();
                dropdown.refresh();
            } else {
                if (dropdown != null) { removeView(dropdown); dropdown = null; choiceId = -1; }
                OriGramActionButton.Kind kind = type == VIEW_TYPE_EXPAND ? OriGramActionButton.Kind.EXPAND
                        : type == VIEW_TYPE_SETTING ? OriGramActionButton.Kind.PAGE
                        : type == VIEW_TYPE_BUTTON && next.id == 7 ? OriGramActionButton.Kind.DESTRUCTIVE
                        : OriGramActionButton.Kind.ACTION;
                if (action == null || choiceId != next.id) {
                    if (action != null) removeView(action);
                    action = new OriGramActionButton(getContext(), resourceProvider, kind, "");
                    action.setExceptionStyle(type == VIEW_TYPE_BUTTON && next.id == 6);
                    action.setOnClickListener(v -> click());
                    addView(action, new LinearLayout.LayoutParams(-1, -2));
                    choiceId = next.id;
                }
                CharSequence label = settingLabel(next.text, next.text2);
                if (type == VIEW_TYPE_EXPAND) {
                    action.setExpanded(next.resId == 0);
                    action.setTypeface(AndroidUtilities.bold());
                }
                action.setText(label);
                int icon = settingIcon(next);
                if (icon != 0) OriGramInlineLabelIcon.apply(action, icon);
                action.setContentDescription(label);
            }
            setControlsEnabled(rowEnabled(next));
            updateAdditionalVisibility();
        }
    }

    private class ListAdapter extends AdapterWithDiffUtils {

        private Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            if (holder.itemView instanceof SettingsRow) {
                ItemInner item = ((SettingsRow) holder.itemView).item;
                return item != null && rowEnabled(item);
            }
            return holder.getItemViewType() == VIEW_TYPE_USER;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case VIEW_TYPE_HEADER: {
                    TextView header = new TextView(mContext);
                    header.setGravity(Gravity.CENTER);
                    header.setTextSize(14);
                    header.setTypeface(AndroidUtilities.bold());
                    header.setPadding(dp(10), dp(12), dp(10), dp(6));
                    ThemeBind.textColor(header, Theme.key_windowBackgroundWhiteGrayText);
                    view = header;
                    break;
                }
                case VIEW_TYPE_USER:
                    view = new UserCell(mContext, 6, 0, false);
                    break;
                case VIEW_TYPE_SHADOW:
                    view = new TextInfoPrivacyCell(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                default:
                    view = new SettingsRow(mContext, viewType);
                    break;
            }
            // The section decoration uses row bounds. WRAP_CONTENT headers shrink the
            // entire background capsule to the width of the title.
            view.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (position < 0 || position >= items.size()) {
                return;
            }
            final ItemInner item = items.get(position);
            boolean last = position + 1 >= items.size() || items.get(position + 1).viewType == VIEW_TYPE_SHADOW;
            switch (holder.getItemViewType()) {
                case VIEW_TYPE_HEADER:
                    ((TextView) holder.itemView).setText(item.text);
                    break;
                case VIEW_TYPE_USER:
                    ((UserCell) holder.itemView).setException(item.exception, null, false);
                    break;
                case VIEW_TYPE_SHADOW: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    cell.setFixedSize(item.text == null ? 8 : 0);
                    cell.setText(item.text);
                    break;
                }
                default:
                    ((SettingsRow) holder.itemView).bind(item, last);
                    break;
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            super.onViewAttachedToWindow(holder);
            if (holder.itemView instanceof SettingsRow) ((SettingsRow) holder.itemView).updateAdditionalVisibility();
        }

        @Override
        public int getItemViewType(int position) {
            if (position < 0 || position >= items.size()) {
                return 5;
            }
            return items.get(position).viewType;
        }
    }

    public class ExpandView extends TextCell {
        public ImageView imageView;
        public ExpandView(Context context) {
            super(context);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            ThemeBind.colorFilter(imageView, Theme.key_windowBackgroundWhiteBlueIcon, NotificationsCustomSettingsActivity.this.getResourceProvider(), PorterDuff.Mode.SRC_IN);
            imageView.setImageResource(R.drawable.msg_expand);
            addView(imageView, LayoutHelper.createFrame(24, 24, Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT), 17, 0, 17,0));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            imageView.measure(widthMeasureSpec, heightMeasureSpec);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);

            int w = right - left;
            int l = LocaleController.isRTL ? dp(17) : w - dp(17 + 24);
            int t = (bottom - top - dp(24)) / 2;
            imageView.layout(l, t, l + dp(24), t + dp(24));
        }

        public void set(CharSequence text, boolean expand, boolean divider) {
            setArrow(expand, true);
            setText(text, divider);
        }

        public void setArrow(boolean expand, boolean animated) {
            if (animated) {
                imageView.animate().rotation(expand ? 0 : 180).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).setDuration(340).start();
            } else {
                imageView.setRotation(expand ? 0 : 180);
            }
        }

    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        ThemeDescription.ThemeDescriptionDelegate cellDelegate = this::cellDelegateThemeColors;

        // The grouped surface owns its background; exception rows remain transparent.

//        themeDescriptions.add(new ThemeDescription(actionBar, ThemeDescription.FLAG_BACKGROUND, null, null, null, null, Theme.key_actionBarDefault));





        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{UserCell.class}, new String[]{"statusOnlineColor"}, null, null, cellDelegate, Theme.key_windowBackgroundWhiteBlueText));




        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{TextCell.class}, new String[]{"textView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueButton));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{TextCell.class}, new String[]{"textView"}, null, null, null, Theme.key_text_RedRegular));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKTAG, new Class[]{TextCell.class}, new String[]{"imageView"}, null, null, null, Theme.key_windowBackgroundWhiteBlueIcon));

        return themeDescriptions;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }


    @Override
    public void onThemeColorsChanged() {
        try {
            super.onThemeColorsChanged();
            updateUserCellStatusColors();
            cellDelegateThemeColors();
            if (adapter != null) adapter.notifyDataSetChanged();

        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void updateUserCellStatusColors() {
        try {
            if (listView == null) {
                return;
            }
            final int statusColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText);
            final int statusOnlineColor = Theme.getColor(Theme.key_telegram_color_text);
            for (int list = 0; list < 4; list++) {
                final int count = list == 0 ? listView.getChildCount() : list == 1 ? listView.getHiddenChildCount() : list == 2 ? listView.getCachedChildCount() : listView.getAttachedScrapChildCount();
                for (int a = 0; a < count; a++) {
                    final View child = list == 0 ? listView.getChildAt(a) : list == 1 ? listView.getHiddenChildAt(a) : list == 2 ? listView.getCachedChildAt(a) : listView.getAttachedScrapChildAt(a);
                    if (child instanceof UserCell) {
                        ((UserCell) child).setStatusColors(statusColor, statusOnlineColor);
                        if (list != 0) {
                            ((UserCell) child).update(0);
                        }
                    }
                }
            }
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
        keys.add(Theme.key_windowBackgroundWhiteValueText);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_graySectionText);
        keys.add(Theme.key_avatar_backgroundPink);
        keys.add(Theme.key_avatar_backgroundBlue);
        keys.add(Theme.key_avatar_backgroundCyan);
        keys.add(Theme.key_avatar_backgroundGreen);
        keys.add(Theme.key_avatar_backgroundViolet);
        keys.add(Theme.key_avatar_backgroundOrange);
        keys.add(Theme.key_avatar_backgroundRed);
        keys.add(Theme.key_avatar_text);
        keys.add(Theme.key_windowBackgroundWhiteGrayText);
        keys.add(Theme.key_windowBackgroundWhiteGrayIcon);
        keys.add(Theme.key_windowBackgroundWhiteBlueHeader);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
