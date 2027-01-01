/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.EditText;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.utils.TextWatcherImpl;
import org.telegram.utils.OriGramStableOrder;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.SharedAudioCell;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.impl.BlurredBackgroundProviderImpl;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;

import androidx.recyclerview.widget.RecyclerView;

import me.vkryl.android.animator.BoolAnimator;
import me.vkryl.android.animator.FactorAnimator;

@SuppressLint("ViewConstructor")
public class ChatAttachAlertAudioLayout extends ChatAttachAlert.AttachAlertLayout implements NotificationCenter.NotificationCenterDelegate, FactorAnimator.Target, ChatAttachAlert.SharedListHeight {
    private static final int ANIMATOR_ID_FADE_VISIBLE = 0;

    private final BoolAnimator animatorFadeVisible = new BoolAnimator(ANIMATOR_ID_FADE_VISIBLE, this, CubicBezierInterpolator.EASE_OUT_QUINT, 380);

    private final boolean sharedSheet;
    private final ActionBarMenuItem headerSearchItem;
    private boolean headerSearching, returningFromFullscreen, heightLocked, openingHeightPending, automaticRestorePending;
    private int lockedItemTop = -1, resizeAnchorPadding = -1;
    // Loading/profile callbacks may rebuild the list before its first stable layout.
    // Keep the opening anchor until the user actually interacts with the picker.
    private boolean keepOpeningAnchor;
    private final FrameLayout frameLayout;
    private final ChatAttachAlert.AttachSearchField searchField;
    private UniversalRecyclerView listView;
    private final ChatAttachAlert.LayoutTopFadeView fadeView;

    private DialogsActivityTopPanelLayout topPanelLayout;

    private String query;

    private int maxSelectedFiles = -1;

    private boolean sendPressed;

    private boolean loadingAudio;

    private ArrayList<MediaController.AudioEntry> audioEntries = new ArrayList<>();
    private final HashSet<MediaController.AudioEntry> selectedAudios;
    private boolean oriGramRestoredAudio, oriGramCheckingAudio;
    private final java.util.HashMap<String, OriGramDraftDocumentCodec.Source> oriGramRestoredSources = new java.util.HashMap<>();
    private long oriGramSendEpoch;
    private static final String MUSIC_ORDER_SCOPE = "local_music";
    private boolean updateAfterMusicDrag;
    private static final String PROFILE_ORDER_SCOPE = "profile_music";
    private static final String CHAT_ORDER_SCOPE = "chat_music";
    private static final String GLOBAL_ORDER_SCOPE = "global_music";
    private final java.util.HashMap<Integer, String> musicOrderSections = new java.util.HashMap<>();
    private String musicOrderQuery;

    private MessagesController.SavedMusicList savedMusicList;
    private ArrayList<MediaController.AudioEntry> profileEntries = new ArrayList<>();
    private ArrayList<MediaController.AudioEntry> foundInChats = new ArrayList<>();
    private ArrayList<MediaController.AudioEntry> foundGlobal = new ArrayList<>();

    private AudioSelectDelegate delegate;

    private MessageObject playingAudio;

    public interface AudioSelectDelegate {
        void didSelectAudio(ArrayList<MessageObject> audios, CharSequence caption, boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia, long payStars);
        default boolean didSelectArticleAudio(ArrayList<MessageObject> audios, CharSequence caption) { return false; }
    }

    public ChatAttachAlertAudioLayout(ChatAttachAlert alert, Context context, Theme.ResourcesProvider resourcesProvider) {
        super(alert, context, resourcesProvider);
        // Keep native chat behavior; articles need the order of selection rather than hash order.
        selectedAudios = new LinkedHashSet<>();
        sharedSheet = parentAlert.usesSharedAttachmentSheet() && !parentAlert.isStoryAudioPicker && !parentAlert.isPollAttach;

        NotificationCenter.getInstance(parentAlert.currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingDidReset);
        NotificationCenter.getInstance(parentAlert.currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(parentAlert.currentAccount).addWeakObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(parentAlert.currentAccount).addWeakObserver(this, NotificationCenter.musicListLoaded);
        loadAudio();

        frameLayout = new FrameLayout(context);
        searchField = new ChatAttachAlert.AttachSearchField(context, parentAlert, resourcesProvider);
        // under the search field and the player's panel when it is shown
        fadeView = new ChatAttachAlert.LayoutTopFadeView(context, parentAlert, () -> {
            final float search = searchField.getBottom();
            if (topPanelLayout == null) {
                return search;
            }
            // the panel's glass, as DialogsActivityTopPanelLayout places it
            final float panelBottom = topPanelLayout.getTop() + topPanelLayout.getPaddingTop() + topPanelLayout.getPaddingBottom() + topPanelLayout.getMetadata().getTotalHeight() - dp(14);
            return Math.max(search, AndroidUtilities.lerp(search, panelBottom, topPanelLayout.getMetadata().getTotalVisibility()));
        });
        searchField.setPadding(dp(4), dp(4), dp(4), dp(4));
        searchField.editText.addTextChangedListener(new TextWatcherImpl() {
            @Override
            public void afterTextChanged(Editable s) {
                final boolean wasEmpty = TextUtils.isEmpty(query);
                query = s.toString().trim();

                AndroidUtilities.cancelRunOnUIThread(searchChatsRunnable);
                if (!TextUtils.isEmpty(query)) {
                    loadingSearchChats = query != null && query.length() >= 0;
                    if (!TextUtils.equals(lastSearchChatsQuery, query)) {
                        foundInChats.clear();
                        searchChatsNextRate = 0;
                        searchChatsHasMore = false;
                    }
                    AndroidUtilities.runOnUIThread(searchChatsRunnable, 1500);
                }

                AndroidUtilities.cancelRunOnUIThread(searchGlobalRunnable);
                if (!TextUtils.isEmpty(query)) {
                    loadingSearchGlobal = query != null && query.length() >= 3 && !TextUtils.isEmpty(MessagesController.getInstance(parentAlert.currentAccount).config.musicSearchUsername.get());
                    if (!TextUtils.equals(lastSearchGlobalQuery, query)) {
                        foundGlobal.clear();
                        searchGlobalHasMore = false;
                    }
                    AndroidUtilities.runOnUIThread(searchGlobalRunnable, 1500);
                }

                updateWithSavingScroll();
            }
        });
        searchField.editText.setHint(LocaleController.getString(R.string.SearchMusic));
        frameLayout.addView(fadeView, LayoutHelper.createFrameMatchParent());
        MarginLayoutParams lp = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP | Gravity.LEFT, 7, 8, 7, 4);
        lp.topMargin += parentAlert.getSafeInsetTop();
        frameLayout.addView(searchField, lp);
        if (sharedSheet) {
            searchField.setVisibility(GONE);
            fadeView.setVisibility(GONE);
            headerSearchItem = parentAlert.getHeaderMenu().addItem(19002, R.drawable.outline_header_search)
                    .setIsSearchField(true)
                    .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                        @Override
                        public void onSearchExpand() {
                            keepOpeningAnchor = false;
                            headerSearching = true;
                            requestLayout();
                            parentAlert.makeFocusable(headerSearchItem.getSearchField(), true);
                        }

                        @Override
                        public void onSearchCollapse() {
                            headerSearching = false;
                            searchField.editText.setText("");
                            parentAlert.endSharedHeaderSearch(ChatAttachAlertAudioLayout.this);
                            requestLayout();
                        }

                        @Override
                        public void onTextChanged(EditText editText) {
                            if (headerSearching) searchField.editText.setText(editText.getText().toString());
                        }
                    });
            headerSearchItem.setVisibility(GONE);
            headerSearchItem.setSearchFieldHint(getString(R.string.SearchMusic));
            headerSearchItem.setContentDescription(getString(R.string.Search));
            ThemeBind.textColor(headerSearchItem.getSearchField(), Theme.key_dialogTextBlack, resourcesProvider);
            ThemeBind.cursorColor(headerSearchItem.getSearchField(), Theme.key_dialogTextBlack, resourcesProvider);
            ThemeBind.hintTextColor(headerSearchItem.getSearchField(), Theme.key_chat_messagePanelHint, resourcesProvider);
        } else {
            headerSearchItem = null;
        }

        topPanelLayout = new DialogsActivityTopPanelLayout(context);
        topPanelLayout.setPadding(dp(11), dp(21), dp(11), dp(21));
        topPanelLayout.setOnAnimatedHeightChangedListener(() -> {
            checkUi_listViewPadding();
            fadeView.invalidate();

            parentAlert.updateLayout(ChatAttachAlertAudioLayout.this, true, 0);
        });

        if (alert != null && alert.baseFragment != null) {
            FrameLayout fragmentContextViewWrapper = new FrameLayout(context);
            topPanelLayout.addView(fragmentContextViewWrapper);
            topPanelLayout.setViewVisible(fragmentContextViewWrapper, true, false);
            FragmentContextView fragmentContextView = new FragmentContextView(context, alert.baseFragment, frameLayout, false, resourcesProvider) {
                @Override
                public void setVisibility(int visibility) {
                    topPanelLayout.setViewVisible(fragmentContextViewWrapper, visibility == VISIBLE);
                }
            };
            fragmentContextViewWrapper.addView(fragmentContextView);
            topPanelLayout.setCallFragmentContextView(fragmentContextView);
        }
        lp = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 0, 8, 0, 4);
        lp.topMargin += parentAlert.getSafeInsetTop() + (sharedSheet ? parentAlert.getHeaderRowHeight() - dp(21) : dp(48 - 21));
        frameLayout.addView(topPanelLayout, lp);

        listView = new UniversalRecyclerView(context, alert.currentAccount, 0, this::fillItems, this::onItemClick, this::onItemLongClick, resourcesProvider) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if (sharedSheet && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    keepOpeningAnchor = false;
                    parentAlert.computeSheetMetrics();
                    AttachSheetMetrics m = parentAlert.getSheetMetrics();
                    RecyclerView.ViewHolder first = findViewHolderForAdapterPosition(0);
                    returningFromFullscreen = !headerSearching && !hasManualHeight()
                            && m.sheetTop <= m.insetTop + dp(1)
                            && (first == null || first.itemView.getTop() < fullscreenFirstRowTop() - 1);
                }
                if (isReordering()) return super.dispatchTouchEvent(event);
                if (sharedSheet && parentAlert.onOriGramSharedListGesture(ChatAttachAlertAudioLayout.this,
                        this, event, cancel -> super.dispatchTouchEvent(cancel), returningFromFullscreen, 0)) return true;
                return super.dispatchTouchEvent(event);
            }

            @Override
            protected void onReorderStart(RecyclerView.ViewHolder holder) {
                requestDisallowInterceptTouchEvent(true);
            }

            @Override
            protected void onReorderEnd(RecyclerView.ViewHolder holder) {
                requestDisallowInterceptTouchEvent(false);
                if (updateAfterMusicDrag) {
                    updateAfterMusicDrag = false;
                    post(ChatAttachAlertAudioLayout.this::updateWithSavingScroll);
                }
            }

            @Override
            protected boolean allowSelectChildAtPosition(float x, float y) {
                if (sharedSheet) {
                    AttachSheetMetrics m = parentAlert.getSheetMetrics();
                    return y >= m.headerRowTop + m.headerRowHeight - ChatAttachAlertAudioLayout.this.getY();
                }
                return y >= parentAlert.getSheetMetrics().itemTop[0] + AndroidUtilities.dp(30) + (!parentAlert.inBubbleMode ? parentAlert.getSafeInsetTop() : 0);
            }
            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                parentAlert.updateLayout(ChatAttachAlertAudioLayout.this, true, 0);
            }
            @Override
            protected void onLayoutUpdate() {
                parentAlert.updateLayout(ChatAttachAlertAudioLayout.this, true, 0);
            }
        };
        if (sharedSheet) {
            FillLastLinearLayoutManager manager = new FillLastLinearLayoutManager(context,
                    androidx.recyclerview.widget.LinearLayoutManager.VERTICAL, false, dp(9), listView) {
            };
            // Audio cells require a bound MessageObject even during measurement.
            // Measure the real row (including any highlighted caption), not an empty cell.
            manager.setBind(true);
            listView.setLayoutManager(listView.layoutManager = manager);
        }
        if (sharedSheet && parentAlert.isOriGramChatAttachment()) {
            listView.listenReorder(this::saveMusicOrder);
            listView.setReorderLongPressEnabled(false);
            listView.allowReorder(true);
        }
        listView.adapter.setApplyBackground(false);
        listView.setSections();
        setBlur3Capture(listView);
        occupyStatusBar = true;
        occupyNavigationBar = true;
        listView.setClipToPadding(false);
        listView.setHorizontalScrollBarEnabled(false);
        listView.setVerticalScrollBarEnabled(false);
        addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT, 0, 0, 0, 0));
        ThemeBind.listGlowColor(listView, Theme.key_dialogScrollGlow, resourcesProvider);
        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (sharedSheet && newState == RecyclerView.SCROLL_STATE_IDLE && !headerSearching && !hasManualHeight()) {
                    parentAlert.onOriGramAttachmentListIdle(ChatAttachAlertAudioLayout.this, recyclerView);
                }
            }

            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                parentAlert.updateLayout(ChatAttachAlertAudioLayout.this, true, dy);
//                if (listView.scrollingByUser) {
//                    AndroidUtilities.hideKeyboard(searchField.editText);
//                }
            }
        });

        lp = LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 200, Gravity.LEFT | Gravity.TOP);
        addView(frameLayout, lp);

        listView.adapter.update(false);
        checkUi_listViewPadding();

        savedMusicList = new MessagesController.SavedMusicList(parentAlert.currentAccount, UserConfig.getInstance(parentAlert.currentAccount).getClientUserId());
    }

    /** The player panel changes height while another tab is shown: the sheet's scrolling is that tab's. */
    private void setAllowNestedScrollIfShown(boolean allow) {
        if (parentAlert.getCurrentAttachLayout() == this || parentAlert.getNextAttachLayout() == this) {
            parentAlert.setAllowNestedScroll(allow);
        }
    }

    private void checkUi_listViewPadding() {
        if (sharedSheet) {
            requestLayout();
            return;
        }
        int padding;
        if (parentAlert.sizeNotifierFrameLayout.measureKeyboardHeight() > AndroidUtilities.dp(20)) {
            padding = AndroidUtilities.dp(8);
            setAllowNestedScrollIfShown(false);
        } else {
            if (parentAlert.isLandscapeSheet()) {
                padding = (int) (preMeasuredAvailableHeight / 3.5f);
            } else {
                padding = (preMeasuredAvailableHeight / 5 * 2);
            }
            setAllowNestedScrollIfShown(true);
        }
        padding += parentAlert.getSafeInsetTop();
        padding += dp(56);
        padding += topPanelLayout.getAnimatedHeightWithPadding(0);
        listView.setPadding/*WithoutRequestLayout*/(0, padding, 0, listPaddingBottom);
    }

    private void convertProfileMusicToEntries() {
        if (savedMusicList == null) return;
        // Reuse entries by message identity, not display index. Reordering or
        // paging the profile must never change an already-selected track.
        java.util.IdentityHashMap<MessageObject, MediaController.AudioEntry> existing =
                new java.util.IdentityHashMap<>();
        for (MediaController.AudioEntry entry : profileEntries) existing.put(entry.messageObject, entry);
        ArrayList<MediaController.AudioEntry> next = new ArrayList<>();
        for (MessageObject messageObject : savedMusicList.list) {
            MediaController.AudioEntry entry = existing.get(messageObject);
            if (entry == null) {
                entry = new MediaController.AudioEntry();
                entry.id = globalAudioMessageId--;
                entry.messageObject = messageObject;
            }
            next.add(entry);
        }
        profileEntries = next;
    }

    private boolean canReorderMusicLibrary() {
        return sharedSheet && parentAlert.isOriGramChatAttachment()
                && !sendPressed && !oriGramCheckingAudio;
    }

    private String musicOrderPreference(String scope) {
        if (MUSIC_ORDER_SCOPE.equals(scope)) return scope;
        // Cloud order is local to this Telegram account; account slots can be reused.
        return scope + ":" + UserConfig.getInstance(parentAlert.currentAccount).getClientUserId();
    }

    private static String musicOrderKey(String scope, MediaController.AudioEntry entry) {
        if (MUSIC_ORDER_SCOPE.equals(scope)) return entry.path;
        if (entry.messageObject == null) return null;
        if (CHAT_ORDER_SCOPE.equals(scope)) {
            return entry.messageObject.getDialogId() + ":" + entry.messageObject.getId();
        }
        TLRPC.Document document = entry.messageObject.getDocument();
        return document == null || document.id == 0 ? null : Long.toString(document.id);
    }

    private ArrayList<MediaController.AudioEntry> musicOrderSource(String scope) {
        if (MUSIC_ORDER_SCOPE.equals(scope)) return audioEntries;
        if (PROFILE_ORDER_SCOPE.equals(scope)) return profileEntries;
        if (CHAT_ORDER_SCOPE.equals(scope)) return foundInChats;
        if (GLOBAL_ORDER_SCOPE.equals(scope)) return foundGlobal;
        return null;
    }

    private ArrayList<MediaController.AudioEntry> orderedMusicCopy(
            String scope, ArrayList<MediaController.AudioEntry> source) {
        ArrayList<MediaController.AudioEntry> copy = new ArrayList<>(source);
        if (sharedSheet && parentAlert.isOriGramChatAttachment() && !MUSIC_ORDER_SCOPE.equals(scope)) {
            OriGramPickerOrder.apply(musicOrderPreference(scope), copy, entry -> musicOrderKey(scope, entry));
        }
        return copy;
    }

    private void appendMusicRows(ArrayList<UItem> items, UniversalAdapter adapter,
                                 String scope, ArrayList<MediaController.AudioEntry> visible,
                                 boolean updateQuery, int itemId) {
        if (oriGramRestoredAudio) visible.removeIf(entry -> findSelectedAudio(entry) != null);
        boolean reorder = canReorderMusicLibrary() && visible.size() >= 2
                && (!MUSIC_ORDER_SCOPE.equals(scope) || !loadingAudio);
        if (reorder) {
            HashSet<String> keys = new HashSet<>();
            for (MediaController.AudioEntry entry : visible) {
                String key = musicOrderKey(scope, entry);
                if (TextUtils.isEmpty(key) || !keys.add(key)) {
                    reorder = false;
                    break;
                }
            }
        }
        if (reorder) musicOrderSections.put(adapter.reorderSectionStart(), scope);
        for (MediaController.AudioEntry entry : visible) {
            if (updateQuery) entry.messageObject.setQuery(TextUtils.isEmpty(query) ? null : query);
            UItem item = SharedAudioCell.Factory.as(entry, this::needPlayMessage)
                    .setChecked(findSelectedAudio(entry) != null);
            if (itemId != 0) item.setId(itemId);
            items.add(item);
        }
        if (reorder) adapter.reorderSectionEnd();
    }

    private void saveMusicOrder(Integer section, ArrayList<UItem> rows) {
        String scope = musicOrderSections.get(section);
        if (scope == null || !TextUtils.equals(musicOrderQuery, query)) {
            updateAfterMusicDrag = true;
            return;
        }
        ArrayList<MediaController.AudioEntry> source = musicOrderSource(scope);
        if (source == null) return;
        ArrayList<MediaController.AudioEntry> reordered = new ArrayList<>();
        for (UItem row : rows) {
            if (!(row.object instanceof MediaController.AudioEntry)) return;
            reordered.add((MediaController.AudioEntry) row.object);
        }
        ArrayList<MediaController.AudioEntry> full = orderedMusicCopy(scope, source);
        if (!OriGramStableOrder.replaceSubset(full, reordered)) {
            updateAfterMusicDrag = true;
            return;
        }
        // Keep server response order untouched: search pagination depends on its last item.
        if (MUSIC_ORDER_SCOPE.equals(scope)) audioEntries = full;
        OriGramPickerOrder.save(musicOrderPreference(scope), full, entry -> musicOrderKey(scope, entry));
    }

    private boolean needPlayMessage(MessageObject messageObject) {
        playingAudio = messageObject;
        ArrayList<MessageObject> arrayList = new ArrayList<>();
        arrayList.add(messageObject);
        return MediaController.getInstance().setPlaylist(arrayList, messageObject, 0);
    }

    private int LOAD_MORE_SEARCH_CHATS = 1;
    private int LOAD_MORE_SEARCH_GLOBAL = 2;
    private int LOAD_MORE_SEARCH_PROFILE = 3;

    private MediaController.AudioEntry findSelectedAudio(MediaController.AudioEntry entry) {
        if (selectedAudios.contains(entry)) return entry;
        if (!parentAlert.isOriGramChatAttachment() || entry.messageObject == null) return null;
        MessageObject object = entry.messageObject;
        for (MediaController.AudioEntry selected : selectedAudios) {
            if (selected.messageObject == null) continue;
            if (entry.path != null && entry.path.equals(selected.path)) return selected;
            if (object.getId() > 0 && object.getId() == selected.messageObject.getId()
                    && object.getDialogId() == selected.messageObject.getDialogId()) return selected;
        }
        return null;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        musicOrderSections.clear();
        musicOrderQuery = query;
        // The leading row is the shared header's real spacer, as in contacts.
        // A one-pixel row can disappear during the initial negative scroll offset.
        items.add(UItem.asSpace(-100, sharedSheet ? parentAlert.getHeaderRowHeight() : dp(1)));
        int firstIndex = items.size();
        if (oriGramRestoredAudio && !selectedAudios.isEmpty()) {
            adapter.whiteSectionStart();
            items.add(UItem.asHeader(46, LocaleController.formatPluralString("MessagesSelected", selectedAudios.size())));
            for (MediaController.AudioEntry entry : selectedAudios) {
                items.add(SharedAudioCell.Factory.as(entry, this::needPlayMessage).setChecked(true));
            }
            adapter.whiteSectionEnd();
        }
        if (TextUtils.isEmpty(query)) {
            adapter.whiteSectionStart();
            appendMusicRows(items, adapter, MUSIC_ORDER_SCOPE,
                    new ArrayList<>(audioEntries), true, -1);
            if (loadingAudio) {
                items.add(UItem.asFlicker(11, FlickerLoadingView.AUDIO_TYPE));
                items.add(UItem.asFlicker(12, FlickerLoadingView.AUDIO_TYPE));
                items.add(UItem.asFlicker(13, FlickerLoadingView.AUDIO_TYPE));
            }
            adapter.whiteSectionEnd();

            convertProfileMusicToEntries();
            if (savedMusicList != null && profileEntries != null && !profileEntries.isEmpty()) {
                if (items.size() > firstIndex) {
                    items.add(UItem.asShadow(-98, null));
                }

                adapter.whiteSectionStart();
                items.add(UItem.asHeader(45, getString(R.string.AudioSearchProfile)));
                appendMusicRows(items, adapter, PROFILE_ORDER_SCOPE,
                        orderedMusicCopy(PROFILE_ORDER_SCOPE, profileEntries), false, 0);
                if (savedMusicList.loading) {
                    items.add(UItem.asFlicker(41, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(42, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(43, FlickerLoadingView.AUDIO_TYPE));
                }
                if (!savedMusicList.loading && !savedMusicList.endReached) {
                    items.add(UItem.asButton(LOAD_MORE_SEARCH_PROFILE, R.drawable.arrow_more, getString(R.string.ShowMore)).accent());
                }
                adapter.whiteSectionEnd();
            }

            if (foundInChats != null && (!foundInChats.isEmpty() || searchChatsRequestId >= 0 || loadingSearchChats)) {
                if (items.size() > firstIndex) {
                    items.add(UItem.asShadow(-98, null));
                }
                adapter.whiteSectionStart();
                items.add(UItem.asHeader((searchChatsRequestId >= 0 || loadingSearchChats) && foundInChats.isEmpty() ? 25 : 20, getString(R.string.AudioSearchChats)));
                appendMusicRows(items, adapter, CHAT_ORDER_SCOPE,
                        orderedMusicCopy(CHAT_ORDER_SCOPE, foundInChats), true, 0);
                if (searchChatsRequestId >= 0 || loadingSearchChats) {
                    items.add(UItem.asFlicker(21, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(22, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(23, FlickerLoadingView.AUDIO_TYPE));
                }
                if (searchChatsHasMore) {
                    items.add(UItem.asButton(LOAD_MORE_SEARCH_CHATS, R.drawable.arrow_more, getString(R.string.ShowMore)).accent());
                }
                adapter.whiteSectionEnd();
            }
        } else {
            final String q = query.toLowerCase();
            final String tq = AndroidUtilities.translitSafe(q);

            ArrayList<MediaController.AudioEntry> matching = new ArrayList<>();
            for (int i = 0; i < audioEntries.size(); ++i) {
                final MediaController.AudioEntry audioEntry = audioEntries.get(i);
                if (oriGramRestoredAudio && findSelectedAudio(audioEntry) != null) continue;

                boolean matches = false;
                if (audioEntry.author != null) {
                    final String a = audioEntry.author.toLowerCase();
                    final String ta = AndroidUtilities.translitSafe(a);
                    matches = matches || a.startsWith(q) || a.contains(" " + q) || ta.startsWith(tq) || ta.contains(" " + tq);
                }
                if (audioEntry.title != null) {
                    final String t =  audioEntry.title.toLowerCase();
                    final String tt = AndroidUtilities.translitSafe(t);
                    matches = matches || t.startsWith(q) || t.contains(" " + q) || tt.startsWith(tq) || tt.contains(" " + tq);
                }

                if (matches) matching.add(audioEntry);
            }
            if (!matching.isEmpty()) {
                if (items.size() > firstIndex) items.add(UItem.asShadow(-97, null));
                adapter.whiteSectionStart();
                items.add(UItem.asHeader(10, getString(R.string.AudioSearchLocal)));
                appendMusicRows(items, adapter, MUSIC_ORDER_SCOPE, matching, true, 10);
                adapter.whiteSectionEnd();
            }

            if (foundInChats != null && (!foundInChats.isEmpty() || searchChatsRequestId >= 0 || loadingSearchChats)) {
                if (items.size() > firstIndex) {
                    items.add(UItem.asShadow(-98, null));
                }
                adapter.whiteSectionStart();
                items.add(UItem.asHeader((searchChatsRequestId >= 0 || loadingSearchChats) && foundInChats.isEmpty() ? 25 : 20, getString(R.string.AudioSearchChats)));
                appendMusicRows(items, adapter, CHAT_ORDER_SCOPE,
                        orderedMusicCopy(CHAT_ORDER_SCOPE, foundInChats), true, 0);
                if (searchChatsRequestId >= 0 || loadingSearchChats) {
                    items.add(UItem.asFlicker(21, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(22, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(23, FlickerLoadingView.AUDIO_TYPE));
                }
                if (searchChatsHasMore) {
                    items.add(UItem.asButton(LOAD_MORE_SEARCH_CHATS, R.drawable.arrow_more, getString(R.string.ShowMore)).accent());
                }
                adapter.whiteSectionEnd();
            }

            if (foundGlobal != null && (!foundGlobal.isEmpty() || searchGlobalRequestId >= 0 || loadingSearchGlobal)) {
                if (items.size() > firstIndex) {
                    items.add(UItem.asShadow(-96, null));
                }
                adapter.whiteSectionStart();
                items.add(UItem.asHeader((searchGlobalRequestId >= 0 || loadingSearchGlobal) && foundGlobal.isEmpty() ? 35 : 30, getString(R.string.AudioSearchGlobal)));
                appendMusicRows(items, adapter, GLOBAL_ORDER_SCOPE,
                        orderedMusicCopy(GLOBAL_ORDER_SCOPE, foundGlobal), true, 0);
                if (searchGlobalRequestId >= 0 || loadingSearchGlobal) {
                    items.add(UItem.asFlicker(31, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(32, FlickerLoadingView.AUDIO_TYPE));
                    items.add(UItem.asFlicker(33, FlickerLoadingView.AUDIO_TYPE));
                }
                if (searchGlobalHasMore) {
                    items.add(UItem.asButton(LOAD_MORE_SEARCH_GLOBAL, R.drawable.arrow_more, getString(R.string.ShowMore)).accent());
                }
                adapter.whiteSectionEnd();
            }
        }
        if (items.size() <= firstIndex && !loadingAudio) {
            if (isSearching()) {
                items.add(EmptyView.Factory.as(getString(R.string.NoAudioFound), AndroidUtilities.replaceTags(formatString(query.length() >= 3 ? R.string.NoAudioFoundInfo2 : R.string.NoAudioFoundInfo, query))));
            } else {
                items.add(EmptyView.Factory.as(getString(R.string.NoAudioFiles), getString(R.string.NoAudioFilesInfo)));
            }
        }
        items.add(UItem.asShadow(-99, null));
    }

    private void updateWithSavingScroll() {
        AndroidUtilities.cancelRunOnUIThread(updateWithSavingScrollRunnable);
        AndroidUtilities.runOnUIThread(updateWithSavingScrollRunnable);
    }

    private final Runnable updateWithSavingScrollRunnable = this::updateWithSavingScrollInternal;

    private void updateWithSavingScrollInternal() {
        if (listView == null) return;
        if (listView.isReordering()) {
            updateAfterMusicDrag = true;
            return;
        }
        if (listView.isComputingLayout()) {
            listView.post(updateWithSavingScrollRunnable);
            return;
        }
        boolean atTop = !listView.canScrollVertically(-1);
        int position = -1, top = -1;
        for (int i = 0; i < listView.getChildCount(); ++i) {
            final View child = listView.getChildAt(i);
            position = listView.getChildAdapterPosition(child);
            top = child.getTop();
            if (position >= 0) break;
        }
        // In a partially expanded sheet, row zero is the real edge anchor.
        // Do not let a diff choose one of the loading cells that is about to disappear.
        if (sharedSheet && !headerSearching) {
            final View spacer = listView.layoutManager.findViewByPosition(0);
            if (spacer != null && spacer.getTop() > fullscreenFirstRowTop()) {
                position = 0;
                top = spacer.getTop();
            }
        }
        listView.adapter.update(true);
        if (sharedSheet && !headerSearching) {
            if (keepOpeningAnchor && !hasManualHeight()) {
                openingHeightPending = true;
                requestLayout();
            } else if (!openingHeightPending && position >= 0
                    && position < listView.adapter.getItemCount()) {
                listView.layoutManager.scrollToPositionWithOffset(position, top - listView.getPaddingTop());
            }
        } else if (atTop) {
            listView.layoutManager.scrollToPositionWithOffset(0, 0);
        } else if (position >= 0) {
            final int savedPosition = position;
            final int savedTop = top;
//            listView.post(() -> {
                listView.layoutManager.scrollToPositionWithOffset(savedPosition, savedTop - listView.getPaddingTop());
//            });
        }
    }

    private void onItemClick(UItem item, View view, int position, float x, float y) {
        if (item != null && item.id == LOAD_MORE_SEARCH_PROFILE) {
            savedMusicList.load();
            return;
        } else if (item != null && item.id == LOAD_MORE_SEARCH_CHATS) {
            searchChats();
            return;
        } else if (item != null && item.id == LOAD_MORE_SEARCH_GLOBAL) {
            searchGlobal();
            return;
        }
        if (!(view instanceof SharedAudioCell)) {
            return;
        }
        SharedAudioCell audioCell = (SharedAudioCell) view;
        MediaController.AudioEntry audioEntry = (MediaController.AudioEntry) audioCell.getTag();
        oriGramSendEpoch++;
        boolean add;
        MediaController.AudioEntry alreadySelected = findSelectedAudio(audioEntry);
        if (parentAlert.isStoryAudioPicker || parentAlert.isPollAttach) {
            sendPressed = true;
            ArrayList<MessageObject> audios = new ArrayList<>();
            audios.add(audioEntry.messageObject);
            delegate.didSelectAudio(audios, parentAlert.getCommentView().getText(), false, 0, 0, 0, false, 0);
            add = true;
        } else if (alreadySelected != null) {
            selectedAudios.remove(alreadySelected);
            if (alreadySelected.path != null) oriGramRestoredSources.remove(alreadySelected.path);
            item.checked = false;
            audioCell.setChecked(false, true);
            add = false;
        } else {
            if (maxSelectedFiles >= 0 && selectedAudios.size() >= maxSelectedFiles) {
                showErrorBox(LocaleController.formatString(R.string.PassportUploadMaxReached, LocaleController.formatPluralString("Files", maxSelectedFiles)));
                return;
            }
            item.checked = true;
            selectedAudios.add(audioEntry);
            audioCell.setChecked(true, true);
            add = true;
        }
        parentAlert.updateCountButton(add ? 1 : 2);
        if (oriGramRestoredAudio) updateWithSavingScroll();
    }

    private boolean onItemLongClick(UItem item, View view, int position, float x, float y) {
        if (listView.itemTouchHelper != null && listView.isReorderAllowed()
                && canReorderMusicLibrary() && listView.adapter.isReorderItem(position)
                && TextUtils.equals(musicOrderQuery, query)) {
            RecyclerView.ViewHolder holder = listView.findContainingViewHolder(view);
            if (holder != null && holder.getAdapterPosition() != RecyclerView.NO_POSITION) {
                listView.itemTouchHelper.startDrag(holder);
                return true;
            }
        }
        onItemClick(item, view, position, x, y);
        return true;
    }

    public void setupBlurredSearchField(BlurredBackgroundDrawableViewFactory factory) {
        if (!sharedSheet && searchField != null) {
            searchField.setupBlurredBackground(factory.create(searchField, BlurredBackgroundProviderImpl.topPanel(resourcesProvider)));
        }
        if (topPanelLayout != null) {
            final BlurredBackgroundDrawable topPanelLayoutBackground = factory.create(topPanelLayout, BlurredBackgroundProviderImpl.topPanel(resourcesProvider));
            topPanelLayoutBackground.setRadius(dp(24));
            topPanelLayoutBackground.setPadding(dp(7));
            topPanelLayout.setBlurredBackground(topPanelLayoutBackground);
        }
    }

    @Override
    public void onDestroy() {
        onHide();
        if (headerSearchItem != null) parentAlert.getHeaderMenu().removeView(headerSearchItem);
        NotificationCenter.getInstance(parentAlert.currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidReset);
        NotificationCenter.getInstance(parentAlert.currentAccount).removeObserver(this, NotificationCenter.messagePlayingDidStart);
        NotificationCenter.getInstance(parentAlert.currentAccount).removeObserver(this, NotificationCenter.messagePlayingPlayStateChanged);
        NotificationCenter.getInstance(parentAlert.currentAccount).removeObserver(this, NotificationCenter.musicListLoaded);
    }

    @Override
    public void onHide() {
        oriGramSendEpoch++;
        if (playingAudio != null && MediaController.getInstance().isPlayingMessage(playingAudio)) {
            MediaController.getInstance().cleanupPlayer(true, true);
        }
        playingAudio = null;
    }

    private boolean isSearching() {
        return !TextUtils.isEmpty(query);
    }

    public void setMaxSelectedFiles(int value) {
        maxSelectedFiles = value;
    }

    @Override
    public void scrollToTop() {
        keepOpeningAnchor = false;
        listView.smoothScrollToPosition(0);
    }

    @Override
    public int getCurrentItemTop() {
        if (sharedSheet && (headerSearching || lockedItemTop >= 0)) {
            int top = headerSearching ? dp(22) : lockedItemTop;
            frameLayout.setTranslationY(Math.max(0, top - dp(22)));
            return top;
        }
        if (listView.getChildCount() <= 0) {
            return Integer.MAX_VALUE;
        }
        boolean hadFirstChild = false;
        int top = Integer.MAX_VALUE;
        for (int i = 0; i < listView.getChildCount(); ++i) {
            final View child = listView.getChildAt(i);
            final int position = listView.getChildAdapterPosition(child);
            if (position == 0) {
                hadFirstChild = true;
            }
            if (position >= 0 && (int) child.getTop() < top) {
                top = (int) child.getTop();
            }
        }
        if (top == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        top = top - (sharedSheet ? sharedPlayerReserve() : dp(56) + (int) topPanelLayout.getAnimatedHeightWithPadding(0)) - parentAlert.getSafeInsetTop() - dp(8);
        int newOffset = top > 0 && hadFirstChild ? top : 0;
        if (top >= 0 && hadFirstChild) {
            newOffset = top;
            animatorFadeVisible.setValue(false, true);
        } else {
            animatorFadeVisible.setValue(true, true);
        }
        frameLayout.setTranslationY(newOffset);
        return newOffset + dp(12);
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
    public boolean onDismiss() {
        if (playingAudio != null && MediaController.getInstance().isPlayingMessage(playingAudio)) {
            MediaController.getInstance().cleanupPlayer(true, true);
        }
        return super.onDismiss();
    }

    @Override
    public int getListTopPadding() {
        return listView.getPaddingTop() - (sharedSheet ? sharedPlayerReserve() : dp(56) + (int) topPanelLayout.getAnimatedHeightWithPadding(0));
    }

    boolean usesOriGramAudioSheet() {
        return sharedSheet;
    }

    private int sharedPlayerReserve() {
        // The header itself is now represented by row zero, not by padding.
        return (int) topPanelLayout.getAnimatedHeightWithPadding(0);
    }

    @Override
    public ChatAttachAlert.HeaderSpec getHeaderSpec() {
        ChatAttachAlert.HeaderSpec spec = super.getHeaderSpec();
        if (sharedSheet) spec.title = spec.halfTitle = getString(R.string.AttachMusic);
        if (canOriGramReorderMusic()) {
            spec.title = spec.halfTitle = OriGramAttachmentOrderDialog.headerTitle(selectedAudios.size());
            spec.titleClick = spec.halfTitleClick = oriGramReorderMusic;
            spec.halfTitleArrow = org.telegram.ui.ActionBar.SimpleActionBar.TITLE_ARROW_MENU;
        }
        return spec;
    }

    private final Runnable oriGramReorderMusic = this::showOriGramMusicOrder;

    private boolean canOriGramReorderMusic() {
        return sharedSheet && parentAlert.isOriGramChatAttachment() && !parentAlert.isPollAttach
                && !parentAlert.isStoryAudioPicker && !sendPressed && !oriGramCheckingAudio
                && selectedAudios.size() >= 2;
    }

    private void showOriGramMusicOrder() {
        if (!canOriGramReorderMusic() || parentAlert.getCurrentAttachLayout() != this
                || parentAlert.getNextAttachLayout() != null) return;
        final ArrayList<MediaController.AudioEntry> before = new ArrayList<>(selectedAudios);
        final long epoch = oriGramSendEpoch;
        OriGramAttachmentOrderDialog.show(getContext(), resourcesProvider, before, entry -> {
            String title = !TextUtils.isEmpty(entry.title) ? entry.title
                    : !TextUtils.isEmpty(entry.path) ? new File(entry.path).getName() : getString(R.string.AttachMusic);
            return TextUtils.isEmpty(entry.author) ? title : entry.author + " — " + title;
        }, after -> {
            if (!canOriGramReorderMusic() || epoch != oriGramSendEpoch
                    || !parentAlert.isShowing() || parentAlert.isDismissed()
                    || parentAlert.getCurrentAttachLayout() != this || parentAlert.getNextAttachLayout() != null
                    || !before.equals(new ArrayList<>(selectedAudios)) || before.equals(after)) return;
            oriGramSendEpoch++;
            selectedAudios.clear();
            selectedAudios.addAll(after);
            if (oriGramRestoredAudio) updateWithSavingScroll();
        });
    }

    @Override
    public int needsActionBar() {
        return sharedSheet ? 1 : super.needsActionBar();
    }

    @Override
    protected void onHeaderOwned(boolean owned) {
        if (headerSearchItem != null) headerSearchItem.setVisibility(owned ? VISIBLE : GONE);
    }

    private int fullscreenFirstRowTop() {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        final int margin = lp == null ? 0 : lp.topMargin;
        // The inverse of getCurrentItemTop and the shared contacts edge calculation.
        return sharedPlayerReserve() + parentAlert.getSafeInsetTop() + dp(8) + Math.max(0, dp(22) - margin - dp(12));
    }

    @Override
    public boolean isHeightLocked() {
        return heightLocked;
    }

    @Override
    public boolean hasManualHeight() {
        return lockedItemTop >= 0 && !headerSearching;
    }

    ActionBarMenuItem getHeaderSearchItem() {
        return headerSearchItem;
    }

    @Override
    public void toggleHeightMode() {
        if (headerSearching) return;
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
        keepOpeningAnchor = false;
        listView.stopScroll();
        automaticRestorePending = false;
        if (lockedItemTop < 0) {
            // Remember the visible edge, not the much larger automatic padding.
            resizeAnchorPadding = Math.round(top) + dp(18) + sharedPlayerReserve();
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

    private void measureSharedList(int availableHeight) {
        final int inset = parentAlert.getSafeInsetTop();
        final int extra = sharedPlayerReserve();
        final int oldPadding = listView.getPaddingTop();
        final int minimumPadding = parentAlert.getContactsMinimumTop(availableHeight) + dp(18);
        final boolean keyboard = parentAlert.sizeNotifierFrameLayout.measureKeyboardHeight() > dp(20);
        final boolean restoringSearch = parentAlert.isRestoringSharedSearchHeight(this);
        final boolean manual = lockedItemTop >= 0 && !automaticRestorePending && !headerSearching;
        final int manualPadding = Math.min(minimumPadding, Math.max(inset + dp(18), lockedItemTop + inset - dp(4)));
        final int padding = extra + (headerSearching || keyboard && !restoringSearch ? inset + dp(18) : manual ? manualPadding : minimumPadding);
        final View first = listView.getChildCount() == 0 ? null : listView.getChildAt(0);
        final int firstPosition = first == null ? RecyclerView.NO_POSITION : listView.getChildAdapterPosition(first);
        final int anchorPadding = resizeAnchorPadding >= 0 ? resizeAnchorPadding : oldPadding;
        final int firstOffset = first == null ? 0 : first.getTop() - anchorPadding;
        listView.setPaddingWithoutRequestLayout(0, padding, 0, listPaddingBottom);
        setAllowNestedScrollIfShown(!keyboard && !headerSearching && !manual);
        if (headerSearching || keyboard && !restoringSearch) return;
        if (openingHeightPending) {
            if (availableHeight <= inset + dp(112)) return;
            openingHeightPending = false;
            final int opening = inset + (int) ((availableHeight - inset) * (parentAlert.isLandscapeSheet() ? 1f / 3.5f : .4f));
            listView.layoutManager.scrollToPositionWithOffset(0, Math.min(0, opening + dp(18) + extra - padding));
        } else if (automaticRestorePending) {
            // A partial automatic sheet must return ownership to row zero.
            // At full height a scrolled-away first row can stay in place.
            if (manualPadding > inset + dp(19) || firstPosition <= 0) {
                listView.layoutManager.scrollToPositionWithOffset(0, manualPadding + extra - padding);
            } else if (firstPosition != RecyclerView.NO_POSITION) {
                listView.layoutManager.scrollToPositionWithOffset(firstPosition, first.getTop() - padding);
            }
        } else if (!manual && oldPadding != padding && firstPosition == 0) {
            // The embedded player's height can change while the sheet is visible.
            // Keep the first row's offset relative to the list padding.
            listView.layoutManager.scrollToPositionWithOffset(0, firstOffset);
        } else if (manual && (oldPadding != padding || resizeAnchorPadding >= 0)
                && firstPosition != RecyclerView.NO_POSITION) {
            listView.layoutManager.scrollToPositionWithOffset(firstPosition, firstPosition == 0
                    && resizeAnchorPadding >= 0 && anchorPadding > inset + dp(19) + extra ? 0 : firstOffset);
        }
        resizeAnchorPadding = -1;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (sharedSheet && automaticRestorePending && !headerSearching) {
            automaticRestorePending = false;
            lockedItemTop = -1;
            parentAlert.updateLayout(this, false, 0);
        }
    }

    private int preMeasuredAvailableHeight;
    @Override
    public void onPreMeasure(int availableWidth, int availableHeight) {
        preMeasuredAvailableHeight = availableHeight;
        if (sharedSheet) measureSharedList(availableHeight); else checkUi_listViewPadding();
    }

    @Override
    public void onShow(ChatAttachAlert.AttachAlertLayout previousLayout) {
        if (sharedSheet) {
            returningFromFullscreen = false;
            keepOpeningAnchor = true;
            lockedItemTop = -1;
            heightLocked = automaticRestorePending = false;
            openingHeightPending = true;
            resizeAnchorPadding = -1;
        }
        searchChats();
        savedMusicList.load();

        listView.adapter.update(false);
        if (!sharedSheet) listView.layoutManager.scrollToPositionWithOffset(0, 0);
        else requestLayout();
    }

    @Override
    public void onHidden() {
        if (!parentAlert.canKeepOriGramMusicSelection()) {
            selectedAudios.clear();
            oriGramRestoredSources.clear();
            oriGramRestoredAudio = false;
            sendPressed = false;
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.messagePlayingDidReset || id == NotificationCenter.messagePlayingDidStart || id == NotificationCenter.messagePlayingPlayStateChanged) {
            if (id == NotificationCenter.messagePlayingDidReset || id == NotificationCenter.messagePlayingPlayStateChanged) {
                int count = listView.getChildCount();
                for (int a = 0; a < count; a++) {
                    View view = listView.getChildAt(a);
                    if (view instanceof SharedAudioCell) {
                        SharedAudioCell cell = (SharedAudioCell) view;
                        MessageObject messageObject = cell.getMessage();
                        if (messageObject != null) {
                            cell.updateButtonState(false, true);
                        }
                    }
                }
            } else if (id == NotificationCenter.messagePlayingDidStart) {
                MessageObject messageObject = (MessageObject) args[0];
                if (messageObject.eventId != 0) {
                    return;
                }
                int count = listView.getChildCount();
                for (int a = 0; a < count; a++) {
                    View view = listView.getChildAt(a);
                    if (view instanceof SharedAudioCell) {
                        SharedAudioCell cell = (SharedAudioCell) view;
                        MessageObject messageObject1 = cell.getMessage();
                        if (messageObject1 != null) {
                            cell.updateButtonState(false, true);
                        }
                    }
                }
            }
        } else if (id == NotificationCenter.musicListLoaded) {
            if (args[0] == savedMusicList) {
                if (listView != null) {
                    if (sharedSheet) updateWithSavingScroll();
                    else listView.adapter.update(true);
                }
            }
        }
    }

    private void showErrorBox(String error) {
        new AlertDialog.Builder(getContext(), resourcesProvider).setTitle(LocaleController.getString(R.string.AppName)).setMessage(error).setPositiveButton(LocaleController.getString(R.string.OK), null).show();
    }

    @Override
    public int getSelectedItemsCount() {
        return selectedAudios.size();
    }

    boolean hasOriGramMusicSelection() {
        return !selectedAudios.isEmpty() && !sendPressed;
    }

    OriGramDraftMusicCodec.Snapshot captureOriGramMusicDraft(CharSequence caption) {
        return hasOriGramMusicSelection() ? OriGramDraftMusicCodec.capture(selectedAudios, caption, parentAlert.currentAccount, oriGramRestoredSources) : null;
    }

    boolean canRestoreOriGramMusicDraft(OriGramDraftMusicCodec.Snapshot snapshot) {
        if (snapshot == null || !snapshot.available()
                || maxSelectedFiles >= 0 && snapshot.tracks.size() > maxSelectedFiles) return false;
        boolean premium = UserConfig.getInstance(parentAlert.currentAccount).isPremium();
        for (OriGramDraftMusicCodec.Track track : snapshot.tracks) {
            if (track.local != null && (track.local.size > FileLoader.DEFAULT_MAX_FILE_SIZE_PREMIUM
                    || !premium && track.local.size > FileLoader.DEFAULT_MAX_FILE_SIZE)) return false;
        }
        return true;
    }

    private MediaController.AudioEntry buildOriGramLocalAudio(OriGramDraftMusicCodec.Track track) {
        MediaController.AudioEntry entry = new MediaController.AudioEntry();
        entry.path = track.local.path;
        entry.author = track.artist;
        entry.title = track.title;
        entry.duration = track.duration;
        entry.id = globalAudioMessageId--;
        TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = globalAudioMessageId--;
        message.out = true;
        message.peer_id = new TLGen_Peer_peerUser();
        message.from_id = new TLGen_Peer_peerUser();
        message.peer_id.user_id = message.from_id.user_id = UserConfig.getInstance(parentAlert.currentAccount).getClientUserId();
        message.date = (int) (System.currentTimeMillis() / 1000);
        message.message = "";
        message.attachPath = entry.path;
        message.media = new TLRPC.TL_messageMediaDocument();
        message.media.flags |= 3;
        message.media.document = new TLRPC.TL_document();
        message.flags |= TLRPC.MESSAGE_FLAG_HAS_MEDIA | TLRPC.MESSAGE_FLAG_HAS_FROM_ID;
        TLRPC.Document document = message.media.document;
        String ext = FileLoader.getFileExtension(new File(entry.path));
        document.mime_type = "audio/" + (ext.isEmpty() ? "mp3" : ext);
        document.file_reference = new byte[0];
        document.date = message.date;
        document.size = track.local.size;
        TLRPC.TL_documentAttributeAudio audio = new TLRPC.TL_documentAttributeAudio();
        audio.duration = entry.duration;
        audio.title = entry.title;
        audio.performer = entry.author;
        audio.flags |= 3;
        document.attributes.add(audio);
        TLRPC.TL_documentAttributeFilename filename = new TLRPC.TL_documentAttributeFilename();
        filename.file_name = track.local.name();
        document.attributes.add(filename);
        entry.messageObject = new MessageObject(parentAlert.currentAccount, message, false, true);
        return entry;
    }

    boolean restoreOriGramMusicDraft(OriGramDraftMusicCodec.Snapshot snapshot, ArrayList<MessageObject> remote) {
        if (!canRestoreOriGramMusicDraft(snapshot) || !selectedAudios.isEmpty() || remote == null
                || remote.size() != snapshot.remotes().size()) return false;
        ArrayList<MediaController.AudioEntry> restored = new ArrayList<>();
        int index = 0;
        for (OriGramDraftMusicCodec.Track track : snapshot.tracks) {
            if (track.local != null) {
                restored.add(buildOriGramLocalAudio(track));
            } else {
                MessageObject object = remote.get(index++);
                if (!track.remote.matches(object, parentAlert.currentAccount, true)) return false;
                MediaController.AudioEntry entry = new MediaController.AudioEntry();
                entry.messageObject = object;
                entry.id = globalAudioMessageId--;
                entry.title = track.title;
                entry.author = track.artist;
                entry.duration = track.duration;
                restored.add(entry);
            }
        }
        selectedAudios.addAll(restored);
        oriGramRestoredAudio = true;
        oriGramRestoredSources.clear();
        for (OriGramDraftMusicCodec.Track track : snapshot.tracks) {
            if (track.local != null) oriGramRestoredSources.put(track.local.path, track.local);
        }
        updateWithSavingScroll();
        return true;
    }

    private boolean restoredLocalAudioAvailable() {
        for (OriGramDraftDocumentCodec.Source source : oriGramRestoredSources.values()) {
            if (!source.available()) return false;
        }
        return true;
    }

    private boolean checkOriGramRestoredAudio(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (oriGramCheckingAudio) return true;
        OriGramDraftMusicCodec.Snapshot request = captureOriGramMusicDraft(null);
        if (!restoredLocalAudioAvailable() || request == null || !canRestoreOriGramMusicDraft(request)) {
            showErrorBox(getString(R.string.AccessError));
            return true;
        }
        if (request.remotes().isEmpty()) return sendSelectedItemsInternal(notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia);
        ArrayList<MediaController.AudioEntry> selection = new ArrayList<>(selectedAudios);
        long user = UserConfig.getInstance(parentAlert.currentAccount).getClientUserId();
        String caption = parentAlert.getCommentView().getText().toString();
        oriGramCheckingAudio = true;
        final long epoch = ++oriGramSendEpoch;
        OriGramDraftDocumentResolver.resolve(parentAlert.currentAccount, request.remotes(), true, resolved -> {
            oriGramCheckingAudio = false;
            if (epoch != oriGramSendEpoch || !parentAlert.isShowing() || parentAlert.isDismissed()
                    || parentAlert.getCurrentAttachLayout() != this || parentAlert.getNextAttachLayout() != null
                    || UserConfig.getInstance(parentAlert.currentAccount).getClientUserId() != user
                    || !selection.equals(new ArrayList<>(selectedAudios))
                    || !caption.contentEquals(parentAlert.getCommentView().getText())) return;
            if (resolved == null || !restoredLocalAudioAvailable() || !canRestoreOriGramMusicDraft(request)) {
                showErrorBox(getString(R.string.AccessError));
                return;
            }
            int index = 0;
            for (int i = 0; i < selection.size(); i++) {
                if (request.tracks.get(i).remote != null) selection.get(i).messageObject = resolved.get(index++);
            }
            sendSelectedItemsInternal(notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia);
        });
        return true;
    }

    @Override
    public boolean sendSelectedItems(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (sendPressed) return true;
        if (oriGramRestoredAudio && hasOriGramMusicSelection()) {
            return checkOriGramRestoredAudio(notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia);
        }
        return sendSelectedItemsInternal(notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia);
    }

    private boolean sendSelectedItemsInternal(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (selectedAudios.size() == 0 || delegate == null || sendPressed) {
            return false;
        }
        ArrayList<MessageObject> audios = new ArrayList<>();
        for (MediaController.AudioEntry entry : selectedAudios) {
            audios.add(entry.messageObject);
        }
        if (parentAlert.articlePicker) {
            sendPressed = true;
            if (delegate.didSelectArticleAudio(audios, parentAlert.getCommentView().getText())) {
                parentAlert.dismiss(true);
            } else {
                sendPressed = false;
                showErrorBox(LocaleController.getString(R.string.AccessError));
            }
            return true;
        }
        final long epoch = ++oriGramSendEpoch;
        final long user = UserConfig.getInstance(parentAlert.currentAccount).getClientUserId();
        final ArrayList<MediaController.AudioEntry> selection = new ArrayList<>(selectedAudios);
        final CharSequence caption = new android.text.SpannableStringBuilder(parentAlert.getCommentView().getText());
        AlertsCreator.ensurePaidMessageConfirmation(parentAlert.currentAccount, parentAlert.getDialogId(), audios.size() + parentAlert.getAdditionalMessagesCount(), payStars -> {
            if (sendPressed || epoch != oriGramSendEpoch || !parentAlert.isShowing() || parentAlert.isDismissed()
                    || parentAlert.getCurrentAttachLayout() != this || parentAlert.getNextAttachLayout() != null
                    || user != UserConfig.getInstance(parentAlert.currentAccount).getClientUserId()
                    || !selection.equals(new ArrayList<>(selectedAudios))
                    || !caption.toString().contentEquals(parentAlert.getCommentView().getText())) return;
            if (oriGramRestoredAudio && (!restoredLocalAudioAvailable()
                    || !canRestoreOriGramMusicDraft(captureOriGramMusicDraft(null)))) {
                showErrorBox(getString(R.string.AccessError));
                return;
            }
            sendPressed = true;
            delegate.didSelectAudio(audios, caption, notify, scheduleDate, scheduleRepeatPeriod, effectId, invertMedia, payStars);
            parentAlert.dismiss(true);
        });
        return true;
    }

    public ArrayList<MessageObject> getSelected() {
        ArrayList<MessageObject> audios = new ArrayList<>();
        for (MediaController.AudioEntry entry : selectedAudios) {
            audios.add(entry.messageObject);
        }
        return audios;
    }

    public void setDelegate(AudioSelectDelegate audioSelectDelegate) {
        delegate = audioSelectDelegate;
    }

    private void loadAudio() {
        loadingAudio = true;
        Utilities.globalQueue.postRunnable(() -> {
            String[] projection = {
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.ALBUM
            };

            final ArrayList<MediaController.AudioEntry> newAudioEntries = new ArrayList<>();
            try (Cursor cursor = ApplicationLoader.applicationContext.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, MediaStore.Audio.Media.IS_MUSIC + " != 0", null, MediaStore.Audio.Media.TITLE)) {
                int id = -2000000000;
                while (cursor.moveToNext()) {
                    final MediaController.AudioEntry audioEntry = new MediaController.AudioEntry();
                    audioEntry.id = cursor.getInt(0);
                    audioEntry.author = cursor.getString(1);
                    audioEntry.title = cursor.getString(2);
                    audioEntry.path = cursor.getString(3);
                    audioEntry.duration = (int) (cursor.getLong(4) / 1000);
                    audioEntry.genre = cursor.getString(5);

                    final File file = new File(audioEntry.path);

                    final TLRPC.TL_message message = new TLRPC.TL_message();
                    message.out = true;
                    message.id = id;
                    message.peer_id = new TLGen_Peer_peerUser();
                    message.from_id = new TLGen_Peer_peerUser();
                    message.peer_id.user_id = message.from_id.user_id = UserConfig.getInstance(parentAlert.currentAccount).getClientUserId();
                    message.date = (int) (System.currentTimeMillis() / 1000);
                    message.message = "";
                    message.attachPath = audioEntry.path;
                    message.media = new TLRPC.TL_messageMediaDocument();
                    message.media.flags |= 3;
                    message.media.document = new TLRPC.TL_document();
                    message.flags |= TLRPC.MESSAGE_FLAG_HAS_MEDIA | TLRPC.MESSAGE_FLAG_HAS_FROM_ID;

                    final String ext = FileLoader.getFileExtension(file);

                    message.media.document.id = 0;
                    message.media.document.access_hash = 0;
                    message.media.document.file_reference = new byte[0];
                    message.media.document.date = message.date;
                    message.media.document.mime_type = "audio/" + (ext.length() > 0 ? ext : "mp3");
                    message.media.document.size = (int) file.length();
                    message.media.document.dc_id = 0;

                    final TLRPC.TL_documentAttributeAudio attributeAudio = new TLRPC.TL_documentAttributeAudio();
                    attributeAudio.duration = audioEntry.duration;
                    attributeAudio.title = audioEntry.title;
                    attributeAudio.performer = audioEntry.author;
                    attributeAudio.flags |= 3;
                    message.media.document.attributes.add(attributeAudio);

                    final TLRPC.TL_documentAttributeFilename fileName = new TLRPC.TL_documentAttributeFilename();
                    fileName.file_name = file.getName();
                    message.media.document.attributes.add(fileName);

                    audioEntry.messageObject = new MessageObject(parentAlert.currentAccount, message, false, true);

                    final AudioInfo info = AudioInfo.getAudioInfo(file);
                    if (info != null && info.getCover() != null) {
                        final int size = dp(44);
                        final Bitmap bitmap = info.getCover();
                        if (bitmap.getWidth() > size || bitmap.getHeight() > size) {
                            final float scale = Math.min((float) size / bitmap.getWidth(), (float) size / bitmap.getHeight());
                            audioEntry.messageObject.audioCover = Bitmap.createScaledBitmap(bitmap, (int) (bitmap.getWidth() * scale), (int) (bitmap.getHeight() * scale), true);
                        } else {
                            audioEntry.messageObject.audioCover = bitmap;
                        }
                    }

                    newAudioEntries.add(audioEntry);
                    id--;
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                loadingAudio = false;
                if (sharedSheet && parentAlert.isOriGramChatAttachment()) {
                    OriGramPickerOrder.apply(MUSIC_ORDER_SCOPE, newAudioEntries, entry -> entry.path);
                }
                audioEntries = newAudioEntries;
                updateWithSavingScroll();
            });
        });
    }

    private int searchChatsRequestId = -1;
    private String lastSearchChatsQuery;
    private boolean loadingSearchChats;
    private final Runnable searchChatsRunnable = this::searchChats;
    private int searchChatsNextRate;
    private boolean searchChatsHasMore;
    private void searchChats() {
        AndroidUtilities.cancelRunOnUIThread(searchChatsRunnable);

        if (query != null && query.length() > 0 && query.length() < 3) {
            if (loadingSearchChats) {
                loadingSearchChats = false;
                updateWithSavingScroll();
            }
            return;
        }
        if (!TextUtils.equals(lastSearchChatsQuery, query)) {
            foundInChats.clear();
            searchChatsNextRate = 0;
            searchChatsHasMore = false;
        }
        if (!foundInChats.isEmpty() && !searchChatsHasMore) {
            if (loadingSearchChats) {
                loadingSearchChats = false;
                updateWithSavingScroll();
            }
            return;
        }

        final int account = parentAlert.currentAccount;
        final MessagesController messagesController = MessagesController.getInstance(account);
        final ConnectionsManager connectionsManager = ConnectionsManager.getInstance(account);

        if (searchChatsRequestId >= 0) {
            connectionsManager.cancelRequest(searchChatsRequestId, true);
            searchChatsRequestId = -1;
        }

        final TLMethod_messages_searchGlobal req = new TLMethod_messages_searchGlobal();
        req.filter = new TLGen_MessagesFilter_inputMessagesFilterMusic();
        lastSearchChatsQuery = query;
        req.q = query == null ? "" : query;
        req.limit = foundInChats.isEmpty() ? 3 : 15;
        if (foundInChats.size() > 0) {
            final MessageObject lastMessage = foundInChats.get(foundInChats.size() - 1).messageObject;
            req.offset_id = lastMessage.getId();
            req.offset_rate = searchChatsNextRate;
            req.offset_peer = messagesController.getInputPeer(MessageObject.getPeerId(lastMessage.messageOwner.peer_id));
        } else {
            req.offset_rate = 0;
            req.offset_id = 0;
            req.offset_peer = new TLGen_InputPeer_inputPeerEmpty();
        }

        searchChatsRequestId = connectionsManager.sendRequestTyped(req, AndroidUtilities::runOnUIThread, (res, err) -> {
            searchChatsRequestId = -1;
            loadingSearchChats = false;
            if (res != null) {
                messagesController.putUsers(res.users, false);
                messagesController.putChats(res.chats, false);

                for (TLRPC.Message message : res.messages) {
                    final MediaController.AudioEntry audioEntry = new MediaController.AudioEntry();
                    audioEntry.messageObject = new MessageObject(account, message, false, true);

                    final TLRPC.Document document = audioEntry.messageObject.getDocument();
                    if (document == null) continue;

                    TLRPC.TL_documentAttributeAudio attr = null;
                    for (int i = 0; i < document.attributes.size(); ++i) {
                        if (document.attributes.get(i) instanceof TLRPC.TL_documentAttributeAudio) {
                            attr = (TLRPC.TL_documentAttributeAudio) document.attributes.get(i);
                            break;
                        }
                    }
                    if (attr == null) continue;

                    audioEntry.author = attr.performer;
                    audioEntry.title = attr.title;
                    audioEntry.duration = (int) attr.duration;

                    foundInChats.add(audioEntry);
                }

                searchChatsNextRate = res.next_rate;
                searchChatsHasMore = res.next_rate != 0 || (res.count > 0 && foundInChats.size() < res.count);

                updateWithSavingScroll();
            }
        });

        updateWithSavingScroll();
    }

    private int searchGlobalRequestId = -1;
    private String lastSearchGlobalQuery;
    private final Runnable searchGlobalRunnable = this::searchGlobal;
    private boolean searchGlobalHasMore;
    private TLGen_User globalAudioBot;
    private boolean resolvingGlobalAudioBot;
    private boolean failedToResolveGlobalAudioBot;
    private String globalAudioOffset;
    private int globalAudioMessageId = -1000000000;
    private boolean loadingSearchGlobal;
    private void searchGlobal() {
        AndroidUtilities.cancelRunOnUIThread(searchGlobalRunnable);

        if (TextUtils.isEmpty(query) || query.length() < 3) {
            if (loadingSearchGlobal) {
                loadingSearchGlobal = false;
                updateWithSavingScroll();
            }
            return;
        }
        if (!TextUtils.equals(lastSearchGlobalQuery, query)) {
            foundGlobal.clear();
            searchGlobalHasMore = false;
        }

        final int account = parentAlert.currentAccount;
        final MessagesController messagesController = MessagesController.getInstance(account);
        final ConnectionsManager connectionsManager = ConnectionsManager.getInstance(account);

        if (searchGlobalRequestId >= 0) {
            connectionsManager.cancelRequest(searchGlobalRequestId, true);
            searchGlobalRequestId = -1;
        }

        final String botUsername = messagesController.config.musicSearchUsername.get();
        if (TextUtils.isEmpty(botUsername)) {
            return;
        }
        if (globalAudioBot == null) {
            globalAudioBot = messagesController.getUser(botUsername);
        }
        if (globalAudioBot == null) {
            if (resolvingGlobalAudioBot || failedToResolveGlobalAudioBot) return;
            resolvingGlobalAudioBot = true;
            messagesController.getUserNameResolver().resolve(botUsername, botId -> {
                resolvingGlobalAudioBot = false;
                globalAudioBot = botId == null ? null : messagesController.getUser(botId);
                failedToResolveGlobalAudioBot = globalAudioBot == null;
                if (globalAudioBot != null) {
                    searchGlobal();
                }
            });
            return;
        }

        final TLGen_User self = UserConfig.getInstance(account).getCurrentUser();
        final TLMethod_messages_getInlineBotResults req = new TLMethod_messages_getInlineBotResults();
        req.bot = messagesController.getInputUser(globalAudioBot);
        req.peer = MessagesController.getInputPeer(self);
        req.offset = foundGlobal.isEmpty() || globalAudioOffset == null ? "" : globalAudioOffset;
        req.query = lastSearchGlobalQuery = query == null ? "" : query;
        searchGlobalRequestId = connectionsManager.sendRequestTyped(req, AndroidUtilities::runOnUIThread, (res, err) -> {
            searchGlobalRequestId = -1;
            loadingSearchGlobal = false;
            if (res != null) {
                messagesController.putUsers(res.users, false);
                for (TLGen_BotInlineResult r : res.results) {
                    if (r instanceof TLGen_BotInlineResult_botInlineMediaResult) {
                        final TLGen_BotInlineResult_botInlineMediaResult rMedia = (TLGen_BotInlineResult_botInlineMediaResult) r;
                        if (rMedia.document != null) {
                            final TLRPC.TL_message message = new TLRPC.TL_message();
                            message.out = true;
                            message.id = globalAudioMessageId--;
                            message.peer_id = new TLGen_Peer_peerUser();
                            message.from_id = new TLGen_Peer_peerUser();
                            message.peer_id.user_id = message.from_id.user_id = UserConfig.getInstance(account).getClientUserId();
                            message.date = (int) (System.currentTimeMillis() / 1000);
                            message.message = "";
                            message.media = new TLRPC.TL_messageMediaDocument();
                            message.media.flags |= 3;
                            message.media.document = rMedia.document;
                            message.flags |= TLRPC.MESSAGE_FLAG_HAS_MEDIA | TLRPC.MESSAGE_FLAG_HAS_FROM_ID;

                            final MediaController.AudioEntry audioEntry = new MediaController.AudioEntry();
                            audioEntry.messageObject = new MessageObject(account, message, false, true);

                            final TLRPC.Document document = audioEntry.messageObject.getDocument();
                            if (document == null) continue;

                            TLRPC.TL_documentAttributeAudio attr = null;
                            for (int i = 0; i < document.attributes.size(); ++i) {
                                if (document.attributes.get(i) instanceof TLRPC.TL_documentAttributeAudio) {
                                    attr = (TLRPC.TL_documentAttributeAudio) document.attributes.get(i);
                                    break;
                                }
                            }
                            if (attr == null) continue;

                            audioEntry.author = attr.performer;
                            audioEntry.title = attr.title;
                            audioEntry.duration = (int) attr.duration;

                            foundGlobal.add(audioEntry);
                        }
                    }
                }
                globalAudioOffset = res.next_offset;
                searchGlobalHasMore = !TextUtils.isEmpty(globalAudioOffset);

                updateWithSavingScroll();
            }
        });

        updateWithSavingScroll();
    }

    @Override
    public void onContainerTranslationUpdated() {
        super.onContainerTranslationUpdated();
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
        if (id == ANIMATOR_ID_FADE_VISIBLE) {
            fadeView.setFadeAlpha(factor);
        }
    }

    public static final class EmptyView extends FrameLayout implements Theme.Colorable {

        private final Theme.ResourcesProvider resourcesProvider;

        public LinearLayout layout;
        public BackupImageView imageView;
        public TextView titleView;
        public TextView subtitleView;

        public EmptyView(Context context, Theme.ResourcesProvider resourcesProvider) {
            super(context);
            this.resourcesProvider = resourcesProvider;

            setPadding(0, dp(42), 0, dp(42));
            setTag(RecyclerListView.TAG_NOT_SECTION);

            layout = new LinearLayout(context);
            layout.setOrientation(LinearLayout.VERTICAL);
            addView(layout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));

            imageView = new BackupImageView(context);
            imageView.setImageDrawable(new RLottieDrawable(R.raw.utyan_empty, dp(120), dp(120)));
            layout.addView(imageView, LayoutHelper.createLinear(120, 120, Gravity.CENTER, 0, 0, 0, 0));

            titleView = new TextView(context);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
            titleView.setTypeface(AndroidUtilities.bold());
            titleView.setGravity(Gravity.CENTER);
            layout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 32, 12, 32, 8));

            subtitleView = new TextView(context);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            subtitleView.setGravity(Gravity.CENTER);
            layout.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 32, 0, 32, 0));

            updateColors();
        }

        public void set(CharSequence title, CharSequence subtitle) {
            titleView.setText(title);
            subtitleView.setText(subtitle);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), heightMeasureSpec);
        }

        @Override
        public void updateColors() {
            titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
        }
        @Override
        public void addColorKeys(HashSet<Integer> colors) {
            colors.add(Theme.key_windowBackgroundWhiteBlackText);
            colors.add(Theme.key_windowBackgroundWhiteGrayText);
        }

        public static final class Factory extends UItem.UItemFactory<EmptyView> {
            static { setup(new Factory()); }

            @Override
            public boolean isShadow() {
                return true;
            }

            @Override
            public boolean isClickable() {
                return false;
            }

            @Override
            public EmptyView createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
                return new EmptyView(context, resourcesProvider);
            }

            @Override
            public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
                ((EmptyView) view).set(item.text, item.subtext);
            }

            public static UItem as(CharSequence title, CharSequence subtitle) {
                final UItem item = UItem.ofFactory(Factory.class);
                item.text = title;
                item.subtext = subtitle;
                return item;
            }
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_LISTGLOWCOLOR, null, null, null, null, Theme.key_dialogScrollGlow));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_SELECTOR, null, null, null, null, Theme.key_listSelector));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{View.class}, Theme.dividerPaint, null, null, Theme.key_divider));

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKBOX, new Class[]{SharedAudioCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_checkbox));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKBOXCHECK, new Class[]{SharedAudioCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_checkboxCheck));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_TEXTCOLOR, new Class[]{SharedAudioCell.class}, Theme.chat_contextResult_titleTextPaint, null, null, Theme.key_windowBackgroundWhiteBlackText));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_TEXTCOLOR, new Class[]{SharedAudioCell.class}, Theme.chat_contextResult_descriptionTextPaint, null, null, Theme.key_windowBackgroundWhiteGrayText2));

        return themeDescriptions;
    }

    @Override
    public boolean hasLocalBackAction() {
        return headerSearching || !sharedSheet && searchField.editText.length() > 0;
    }

    @Override
    public boolean onBackPressed() {
        if (!sharedSheet && searchField.leaveSearch()) {
            return true;
        }
        return super.onBackPressed();
    }

    @Override
    public boolean tabsFollowKeyboard() {
        // the keyboard is for the search: the tabs stay behind it
        return false;
    }
}
