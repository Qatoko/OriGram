/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatNumber;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.MediaDataController.TYPE_EMOJIPACKS;
import static org.telegram.messenger.MediaDataController.TYPE_IMAGE;
import static org.telegram.messenger.MediaDataController.TYPE_MASK;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Canvas;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.LongSparseArray;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListUpdateCallback;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.SvgHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Business.QuickRepliesController;
import org.telegram.ui.Cells.FeaturedStickerSetCell2;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.StickerSetCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EmojiPacksAlert;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ReorderingBulletinLayout;
import org.telegram.ui.Components.ReorderingHintDrawable;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.Components.StickersAlert;
import org.telegram.ui.Components.TrendingStickersAlert;
import org.telegram.ui.Components.TrendingStickersLayout;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.URLSpanNoUnderline;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public class StickersActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private static final int MENU_ARCHIVE = 0;
    private static final int MENU_DELETE = 1;
    private static final int MENU_SHARE = 2;
    private static final int MENU_COPY = 3;
    private static final int MENU_REORDER = 4;
    private static final int MENU_SEARCH = 100;
    private String packQuery = "";

    private UniversalRecyclerView listView;
    private TrendingStickersAlert trendingStickersAlert;

    private ArrayList<TLRPC.TL_messages_stickerSet> sets;
    private ArrayList<TLRPC.StickerSetCovered> featured;
    private final List<Long> loadingFeaturedStickerSets = new ArrayList<>();

    private ActionBarMenuItem archiveMenuItem;
    private ActionBarMenuItem deleteMenuItem;
    private ActionBarMenuItem shareMenuItem;

    private int activeReorderingRequests;
    private boolean needReorder;
    private int currentType;

    @Keep
    private int dynamicPackOrder;
    private int dynamicPackOrderInfo;
    @Keep
    private int suggestRow;
    private int suggestAnimatedEmojiRow;
    private int suggestAnimatedEmojiInfoRow;
    private int loopRow;
    private int loopInfoRow;
    @Keep
    private int largeEmojiRow;
    private int reactionsDoubleTapRow;
    private int stickersBotInfo;
    @Keep
    private int featuredRow;
    private int masksRow;
    private int emojiPacksRow;
    private int masksInfoRow;
    @Keep
    private int archivedRow;
    private int archivedInfoRow;

    ArrayList<TLRPC.TL_messages_stickerSet> frozenEmojiPacks;

    private ArrayList<TLRPC.TL_messages_stickerSet> emojiPacks;
    private ArrayList<TLRPC.StickerSetCovered> getFeaturedSets() {
        final MediaDataController mediaDataController = MediaDataController.getInstance(currentAccount);
        ArrayList<TLRPC.StickerSetCovered> featuredStickerSets;
        if (currentType == TYPE_EMOJIPACKS) {
            featuredStickerSets = new ArrayList<>(mediaDataController.getFeaturedEmojiSets());
            for (int i = 0; i < featuredStickerSets.size(); ++i) {
                if (featuredStickerSets.get(i) == null || mediaDataController.isStickerPackInstalled(featuredStickerSets.get(i).set.id, false)) {
                    featuredStickerSets.remove(i--);
                }
            }
        } else {
            featuredStickerSets = mediaDataController.getFeaturedStickerSets();
        }
        return featuredStickerSets;
    }

    public StickersActivity(int type, ArrayList<TLRPC.TL_messages_stickerSet> frozenEmojiPacks) {
        super();
        currentType = type;
        this.frozenEmojiPacks = frozenEmojiPacks;
    }

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        MediaDataController.getInstance(currentAccount).checkStickers(currentType);
        if (currentType == TYPE_IMAGE) {
            if (!SharedConfig.MessageOption.HIDE_TRENDING.enabled()) {
                MediaDataController.getInstance(currentAccount).checkFeaturedStickers();
            }
            MediaDataController.getInstance(currentAccount).checkStickers(TYPE_MASK);
            MediaDataController.getInstance(currentAccount).checkStickers(TYPE_EMOJIPACKS);
        } else if (currentType == TYPE_EMOJIPACKS || currentType == MediaDataController.TYPE_FEATURED_EMOJIPACKS) {
            if (currentType == TYPE_EMOJIPACKS) MediaDataController.getInstance(currentAccount).checkStickers(TYPE_IMAGE);
            MediaDataController.getInstance(currentAccount).checkFeaturedEmoji();
            NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.featuredEmojiDidLoad);
        }
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.stickersDidLoad);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.archivedStickersCountDidLoad);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.featuredStickersDidLoad);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        if (quickReactionPicker != null) quickReactionPicker.dismissDirectPicker();
        quickReactionPicker = null;
        super.onFragmentDestroy();
        if (currentType == TYPE_EMOJIPACKS || currentType == MediaDataController.TYPE_FEATURED_EMOJIPACKS) {
            NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.featuredEmojiDidLoad);
        }
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.stickersDidLoad);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.archivedStickersCountDidLoad);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.featuredStickersDidLoad);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonDrawable(new BackDrawable(false));
        if (currentType == TYPE_IMAGE) {
            simpleActionBar.setTitle(getString(R.string.AccDescrStickers));
        } else if (currentType == TYPE_MASK) {
            simpleActionBar.setTitle(getString(R.string.Masks));
        } else if (currentType == TYPE_EMOJIPACKS) {
            simpleActionBar.setTitle(getString(R.string.Emoji));
        }
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (onBackPressed(true)) {
                        finishFragment();
                    }
                } else if (id != MENU_SEARCH) {
                    processSelectionMenu(id);
                }
            }
        });


        if (currentType == TYPE_IMAGE || currentType == TYPE_EMOJIPACKS) {
            ActionBarMenuItem search = simpleActionBar.createMenu()
                    .addItem(MENU_SEARCH, R.drawable.outline_header_search, getResourceProvider())
                    .setIsSearchField(true)
                    .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                        @Override public void onSearchCollapse() {
                            setPackQuery("");
                        }

                        @Override public void onTextChanged(EditText editText) {
                            setPackQuery(editText.getText().toString());
                        }
                    });
            search.setSearchFieldHint(getString(R.string.Search));
        }

        SimpleActionBarMenu actionMode = simpleActionBar.createActionMode();
        shareMenuItem = actionMode.addItemWithWidth(MENU_SHARE, R.drawable.msg_share, dp(54));
        archiveMenuItem = actionMode.addItemWithWidth(MENU_ARCHIVE, R.drawable.msg_archive, dp(54));
        deleteMenuItem = actionMode.addItemWithWidth(MENU_DELETE, R.drawable.msg_delete, dp(54));

        if (currentType == TYPE_EMOJIPACKS && frozenEmojiPacks != null) {
            sets = frozenEmojiPacks;
        } else {
            sets = new ArrayList<>(MessagesController.getInstance(currentAccount).filterPremiumStickers(MediaDataController.getInstance(currentAccount).getStickerSets(currentType)));
        }
        featured = getFeaturedSets();

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick);
        listView.setSpanCount(3);
        // Full-width settings use native section decoration. Pack cards have
        // their own rounded surface; never merge individual grid cells into
        // the list section bitmap (that assumes one column).
        final int gridType = StickerSetCell.GridFactory.gridViewType();
        final int gridHeaderType = StickerGridHeaderFactory.gridViewType();
        org.telegram.ui.Components.OriGramSettingsCapsules.install(listView, getResourceProvider(),
                view -> !(view instanceof TextInfoPrivacyCell) && !(view instanceof ShadowSectionCell),
                type -> type != gridType && type != gridHeaderType && !UniversalAdapter.isShadow(type));
        listView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(android.graphics.Rect out, View view, RecyclerView parent, RecyclerView.State state) {
                RecyclerView.ViewHolder holder = parent.getChildViewHolder(view);
                if (holder == null || holder.getItemViewType() != gridType || !(view.getLayoutParams() instanceof androidx.recyclerview.widget.GridLayoutManager.LayoutParams)) return;
                int column = ((androidx.recyclerview.widget.GridLayoutManager.LayoutParams) view.getLayoutParams()).getSpanIndex();
                if (column < 0 || column >= 3) return;
                // Match the section's 12dp outer edge (4dp is inside each card).
                out.left += dp(8 - 4 * column);
                out.right += dp(4 * column);
            }
        });
        listView.setFocusable(true);
        listView.setTag(7);
        // Reorder with the dedicated handle in selection mode, not a long press.
        listView.listenReorder(this::whenReordered, true);
        listView.setReorderLongPressEnabled(false);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        getSimpleMenuOverlay();
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (!selectedSets.isEmpty()) {
            if (invoked) clearSelected();
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (listView == null) return;
        if (id == NotificationCenter.stickersDidLoad) {
            int type = (int) args[0];
            if (type == currentType) {
                loadingFeaturedStickerSets.clear();
            }
            listView.adapter.update(true);
        } else if (id == NotificationCenter.featuredStickersDidLoad || id == NotificationCenter.featuredEmojiDidLoad) {
            listView.adapter.update(true);
        } else if (id == NotificationCenter.archivedStickersCountDidLoad) {
            if ((Integer) args[0] == currentType) {
                listView.adapter.update(true);
            }
        } else if (id == NotificationCenter.currentUserPremiumStatusChanged) {

        }
    }

    private String suggestStickersName() {
        switch (SharedConfig.suggestStickers) {
            case 0: return getString(R.string.SuggestStickersAll);
            case 1: return getString(R.string.SuggestStickersInstalled);
            default:
            case 2: return getString(R.string.SuggestStickersNone);
        }
    }

    private final HashSet<Long> selectedSets = new HashSet<>();

    private static final int ID_FEATURED = 1;
    private static final int ID_ARCHIVED = 2;
    private static final int ID_EMOJI = 3;
    private static final int ID_QUICK_REACTION = 4;
    private ReactionsDoubleTapManageActivity quickReactionPicker;
    private static final int ID_SUGGEST_STICKERS = 5;
    private static final int ID_LARGE_EMOJI = 6;
    private static final int ID_DYNAMIC_PACK_ORDER = 7;
    private static final int ID_SHOW_MORE_FEATURED = 8;
    private static final int ID_SUGGEST_EMOJI = 9;
    private static final int ID_STICKERS = 10;

    private void setPackQuery(String query) {
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals(packQuery)) return;
        if (listView != null && !selectedSets.isEmpty()) clearSelected();
        packQuery = normalized;
        if (listView != null) {
            listView.allowReorder(false);
            listView.adapter.update(false);
            RecyclerView.LayoutManager manager = listView.getLayoutManager();
            if (manager instanceof LinearLayoutManager) {
                ((LinearLayoutManager) manager).scrollToPositionWithOffset(0, 0);
            }
        }
    }

    private boolean matchesPackText(String value, String query) {
        if (value == null) return false;
        String normalized = value.toLowerCase(Locale.ROOT);
        return normalized.contains(query) ||
                LocaleController.getInstance().getTranslitString(normalized).contains(query);
    }

    private boolean matchesPack(TLRPC.TL_messages_stickerSet pack) {
        if (pack == null || pack.set == null) return false;
        String query = packQuery.startsWith("@") ? packQuery.substring(1) : packQuery;
        // A pasted t.me/addstickers or t.me/addemoji link can find its installed pack too.
        int link = query.indexOf("/addstickers/");
        int prefixLength = 13;
        if (link < 0) {
            link = query.indexOf("/addemoji/");
            prefixLength = 10;
        }
        if (link >= 0) {
            query = query.substring(link + prefixLength).split("[/?#]", 2)[0];
        }
        return !query.isEmpty() && (matchesPackText(pack.set.title, query) ||
                matchesPackText(pack.set.short_name, query));
    }

    private void addPackTile(ArrayList<UItem> items, TLRPC.TL_messages_stickerSet set) {
        items.add(StickerSetCell.GridFactory.of(set)
                .setClickCallback(this::openStickerSetOptions)
                .setClickCallback2(this::onStickerSetButtonClick)
                .setChecked(selectedSets.contains(set.set.id)));
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        MediaDataController mediaDataController = MediaDataController.getInstance(currentAccount);
        if (listView == null || !listView.isReorderAllowed() && !needReorder && activeReorderingRequests <= 0) {
            if (currentType == TYPE_EMOJIPACKS) {
                if (true || frozenEmojiPacks == null) {
                    frozenEmojiPacks = new ArrayList<>(MessagesController.getInstance(currentAccount).filterPremiumStickers(mediaDataController.getStickerSets(currentType)));
                }
                sets = frozenEmojiPacks;
            } else {
                sets = new ArrayList<>(MessagesController.getInstance(currentAccount).filterPremiumStickers(mediaDataController.getStickerSets(currentType)));
            }
        }

        if (!packQuery.isEmpty()) {
            int matches = 0;
            for (TLRPC.TL_messages_stickerSet set : sets) {
                if (matchesPack(set)) matches++;
            }
            if (matches == 0) {
                items.add(StickerGridHeaderFactory.of(getString(R.string.NoResult)));
            } else {
                items.add(StickerGridHeaderFactory.of(getString(currentType == TYPE_EMOJIPACKS
                        ? R.string.ChooseStickerMyEmojiPacks : R.string.ChooseStickerMyStickerSets)
                        + " (" + LocaleController.formatNumber(matches, ',') + ")"));
                for (TLRPC.TL_messages_stickerSet set : sets) {
                    if (matchesPack(set)) addPackTile(items, set);
                }
            }
            return;
        }

        final boolean hideTrending = SharedConfig.MessageOption.HIDE_TRENDING.enabled();
        featured = hideTrending ? new ArrayList<>() : new ArrayList<>(getFeaturedSets());
        for (int i = 0; i < featured.size(); ++i) {
            if (loadingFeaturedStickerSets.contains(featured.get(i).set.id)) {
                featured.remove(i);
                i--;
            }
        }

        final int featuredCount = featured.size();
        final int archivedCount = mediaDataController.getArchivedStickersCount(currentType);
        final int emojiCount    = mediaDataController.getStickerSets(TYPE_EMOJIPACKS).size();
        final int stickerCount = mediaDataController.getStickerSets(TYPE_IMAGE).size();

        if (currentType == TYPE_IMAGE) {
            if (!hideTrending) {
                featuredRow = items.size();
                items.add(settingItem(ID_FEATURED, R.drawable.msg2_trending, getString(R.string.FeaturedStickers), formatNumber(featuredCount, ',')));
            } else {
                featuredRow = -1;
            }
            if (archivedCount > 0) {
                archivedRow = items.size();
                if (currentType == TYPE_IMAGE) {
                    items.add(settingItem(ID_ARCHIVED, R.drawable.msg2_archived_stickers, getString(R.string.ArchivedStickers), formatNumber(archivedCount, ',')));
                } else {
                    items.add(settingItem(ID_ARCHIVED, R.drawable.msg2_archived_stickers, getString(currentType == TYPE_EMOJIPACKS ? R.string.ArchivedEmojiPacks : R.string.ArchivedMasks), formatNumber(archivedCount, ',')));
                }
            }
            emojiPacksRow = items.size();
            items.add(settingItem(ID_EMOJI, R.drawable.msg2_smile_status, getString(R.string.Emoji), LocaleController.formatNumber(emojiCount, ',')));
        } else {
            if (currentType == TYPE_EMOJIPACKS) {
                if (!hideTrending) {
                    featuredRow = items.size();
                    items.add(settingItem(ID_FEATURED, R.drawable.msg2_trending, getString(R.string.FeaturedEmojiPacks), formatNumber(featuredCount, ',')));
                } else {
                    featuredRow = -1;
                }
                items.add(settingItem(ID_STICKERS, R.drawable.msg2_sticker, getString(R.string.AccDescrStickers), formatNumber(stickerCount, ',')));
            }
            if (archivedCount > 0) {
                archivedRow = items.size();
                if (currentType == TYPE_IMAGE) {
                    items.add(settingItem(ID_ARCHIVED, R.drawable.msg2_archived_stickers, getString(R.string.ArchivedStickers), formatNumber(archivedCount, ',')));
                } else {
                    items.add(settingItem(ID_ARCHIVED, R.drawable.msg2_archived_stickers, getString(currentType == TYPE_EMOJIPACKS ? R.string.ArchivedEmojiPacks : R.string.ArchivedMasks), formatNumber(archivedCount, ',')));
                }
                if (currentType == TYPE_MASK) {
                    items.add(UItem.asShadow(getString(R.string.ArchivedMasksInfo)));
                }
            }
        }

        if (currentType == TYPE_IMAGE) {
            reactionsDoubleTapRow = items.size();
            items.add(settingItem(ID_QUICK_REACTION, R.drawable.msg2_reactions2, getString(R.string.DoubleTapSetting), null));
            items.add(UItem.asShadow(null));

            items.add(StickerHeaderFactory.of(getString(R.string.StickersSettings)));
            dynamicPackOrder = items.size();
            items.add(settingItem(ID_DYNAMIC_PACK_ORDER, R.drawable.msg_reorder, getString(R.string.DynamicPackOrder), getString(R.string.DynamicPackOrderInfo)).setChecked(SharedConfig.updateStickersOrderOnSend));
        }

        if (currentType == TYPE_EMOJIPACKS) {
            items.add(UItem.asShadow(null));
            items.add(StickerHeaderFactory.of(getString(R.string.StickersSettings)));
            suggestRow = items.size();
            items.add(settingItem(ID_SUGGEST_STICKERS, R.drawable.msg2_smile_status, getString(R.string.SuggestStickers), suggestStickersName()));
            largeEmojiRow = items.size();
            items.add(settingItem(ID_LARGE_EMOJI, R.drawable.msg2_smile_status, getString(R.string.LargeEmoji), null).setChecked(SharedConfig.allowBigEmoji));
            suggestAnimatedEmojiRow = items.size();
            items.add(settingItem(ID_SUGGEST_EMOJI, R.drawable.msg2_smile_status, getString(R.string.SuggestAnimatedEmoji), getString(R.string.SuggestAnimatedEmojiInfo)).setChecked(SharedConfig.suggestAnimatedEmoji));
        }

        if (sets.size() > 0) {
            items.add(StickerGridHeaderFactory.of(getString(currentType == TYPE_EMOJIPACKS
                    ? R.string.ChooseStickerMyEmojiPacks : R.string.ChooseStickerMyStickerSets)
                    + " (" + LocaleController.formatNumber(sets.size(), ',') + ")"));

            adapter.reorderSectionStart();
            for (TLRPC.TL_messages_stickerSet set : sets) {
                addPackTile(items, set);
            }
            adapter.reorderSectionEnd();

            if (currentType != TYPE_MASK && currentType != TYPE_EMOJIPACKS) {
                items.add(UItem.asShadow(null));
            } else if (currentType == TYPE_MASK) {
                items.add(UItem.asShadow(getString(R.string.MasksInfo)));
            }
        }

        if (currentType == TYPE_IMAGE || currentType == TYPE_EMOJIPACKS) {
            items.add(StickerBotFooterFactory.of(addStickersBotSpan(getString(
                    currentType == TYPE_EMOJIPACKS ? R.string.EmojiBotInfo : R.string.StickersBotInfo))));
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof TLRPC.TL_messages_stickerSet) {
            final TLRPC.TL_messages_stickerSet set = (TLRPC.TL_messages_stickerSet) item.object;
            if (selectedSets.isEmpty()) {
                final ArrayList<TLRPC.Document> stickers = set.documents;
                if (stickers == null || stickers.isEmpty()) {
                    return;
                }
                if (set.set != null && set.set.emojis) {
                    final ArrayList<TLRPC.InputStickerSet> inputs = new ArrayList<>();
                    final TLRPC.TL_inputStickerSetID inputId = new TLRPC.TL_inputStickerSetID();
                    inputId.id = set.set.id;
                    inputId.access_hash = set.set.access_hash;
                    inputs.add(inputId);
                    showDialog(new EmojiPacksAlert(StickersActivity.this, getParentActivity(), getResourceProvider(), inputs));
                } else {
                    showDialog(new StickersAlert(getParentActivity(), StickersActivity.this, null, set, null, false));
                }
            } else {
                toggleSelected((StickerSetCell) view);
            }
            return;
        }
        if (item.object instanceof TLRPC.StickerSetCovered) {
            final TLRPC.StickerSetCovered set = (TLRPC.StickerSetCovered) item.object;
            final TLRPC.TL_inputStickerSetID inputStickerSetID = new TLRPC.TL_inputStickerSetID();
            inputStickerSetID.id = set.set.id;
            inputStickerSetID.access_hash = set.set.access_hash;
            if (currentType == TYPE_EMOJIPACKS) {
                final ArrayList<TLRPC.InputStickerSet> inputStickerSets = new ArrayList<>(1);
                inputStickerSets.add(inputStickerSetID);
                showDialog(new EmojiPacksAlert(StickersActivity.this, getParentActivity(), getResourceProvider(), inputStickerSets));
            } else {
                showDialog(new StickersAlert(getParentActivity(), StickersActivity.this, inputStickerSetID, null, null, false));
            }
            return;
        }
        switch (item.id) {
            case ID_ARCHIVED:
                presentFragment(new ArchivedStickersActivity(currentType));
                break;
            case ID_EMOJI:
            case ID_STICKERS: {
                int target = item.id == ID_EMOJI ? TYPE_EMOJIPACKS : TYPE_IMAGE;
                BaseFragment previous = getFragmentForAlert(0);
                if (previous != this && previous instanceof StickersActivity && ((StickersActivity) previous).currentType == target) {
                    finishFragment();
                } else {
                    StickersActivity next = new StickersActivity(target, null);
                    next.setCurrentAccount(currentAccount);
                    presentFragment(next);
                }
                break;
            }
            case ID_QUICK_REACTION:
                if (quickReactionPicker == null) quickReactionPicker = new ReactionsDoubleTapManageActivity();
                quickReactionPicker.showFromAnchor(this, view, () -> {
                    if (listView != null) listView.adapter.update(true);
                    if (view instanceof StickerSettingRow && ((StickerSettingRow) view).boundId == ID_QUICK_REACTION) {
                        BackupImageView preview = ((StickerSettingRow) view).reactionPreview;
                        if (preview != null) setQuickReactionImage(preview);
                    }
                });
                break;
            case ID_DYNAMIC_PACK_ORDER:
                SharedConfig.toggleUpdateStickersOrderOnSend();
                listView.adapter.update(true);
                break;
            case ID_SUGGEST_EMOJI:
                SharedConfig.toggleSuggestAnimatedEmoji();
                listView.adapter.update(true);
                break;
            case ID_LARGE_EMOJI:
                SharedConfig.toggleBigEmoji();
                listView.adapter.update(true);
                break;
            case ID_SUGGEST_STICKERS:
                // The dropdown owns selection and updates SharedConfig directly.
                break;
            case ID_FEATURED:
            case ID_SHOW_MORE_FEATURED:
                if (currentType == TYPE_EMOJIPACKS) {
                    ArrayList<TLRPC.InputStickerSet> inputStickerSets = new ArrayList<>();
                    List<TLRPC.StickerSetCovered> featuredStickerSets = getFeaturedSets();
                    if (featuredStickerSets != null) {
                        for (int i = 0; featuredStickerSets != null && i < featuredStickerSets.size(); ++i) {
                            TLRPC.StickerSetCovered set = featuredStickerSets.get(i);
                            if (set != null && set.set != null) {
                                TLRPC.TL_inputStickerSetID inputStickerSet = new TLRPC.TL_inputStickerSetID();
                                inputStickerSet.id = set.set.id;
                                inputStickerSet.access_hash = set.set.access_hash;
                                inputStickerSets.add(inputStickerSet);
                            }
                        }
                    }
                    MediaDataController.getInstance(currentAccount).markFeaturedStickersAsRead(true, true);
                    showDialog(new EmojiPacksAlert(StickersActivity.this, getParentActivity(), getResourceProvider(), inputStickerSets));
                } else {
                    TrendingStickersLayout.Delegate trendingDelegate = new TrendingStickersLayout.Delegate() {
                        @Override
                        public void onStickerSetAdd(TLRPC.StickerSetCovered stickerSet, boolean primary) {
                            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), stickerSet, 2, StickersActivity.this, false, false);
                        }

                        @Override
                        public void onStickerSetRemove(TLRPC.StickerSetCovered stickerSet) {
                            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), stickerSet, 0, StickersActivity.this, false, false);
                        }
                    };
                    trendingStickersAlert = new TrendingStickersAlert(getContext(), this, new TrendingStickersLayout(getContext(), trendingDelegate), null);
                    trendingStickersAlert.show();
                }
                break;
//            case ID_MASKS:
//                presentFragment(new StickersActivity(MediaDataController.TYPE_MASK, null));
//                break;
//            case ID_LOOP:
//                SharedConfig.toggleLoopStickers();
//                listAdapter.notifyItemChanged(loopRow, ListAdapter.UPDATE_LOOP_STICKERS);
//                break;
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof TLRPC.TL_messages_stickerSet) {
            toggleSelected((StickerSetCell) view);
            return true;
        }
        return false;
    }

    private void whenReordered(int sectionId, ArrayList<UItem> items) {
        if (!packQuery.isEmpty()) return;
        final ArrayList<TLRPC.TL_messages_stickerSet> newSets = new ArrayList<>();
        for (UItem item : items) {
            if (item.object instanceof TLRPC.TL_messages_stickerSet) {
                newSets.add((TLRPC.TL_messages_stickerSet) item.object);
            }
        }
        sets = newSets;
        needReorder = true;

        Collections.sort(MediaDataController.getInstance(currentAccount).getStickerSets(currentType), (o1, o2) -> {
            int i1 = sets.indexOf(o1);
            int i2 = sets.indexOf(o2);
            if (i1 >= 0 && i2 >= 0) {
                return i1 - i2;
            }
            return 0;
        });

        AndroidUtilities.cancelRunOnUIThread(sendReorderRunnable);
        AndroidUtilities.runOnUIThread(sendReorderRunnable, 1000);
    }

    private Runnable sendReorderRunnable = () -> sendReorder();
    private void sendReorder() {
        if (!needReorder) return;

        needReorder = false;

        MediaDataController.getInstance(currentAccount).calcNewHash(currentType);
        activeReorderingRequests++;

        final TLRPC.TL_messages_reorderStickerSets req = new TLRPC.TL_messages_reorderStickerSets();
        req.masks = currentType == TYPE_MASK;
        req.emojis = currentType == TYPE_EMOJIPACKS;
        for (int a = 0; a < sets.size(); a++) {
            req.order.add(sets.get(a).set.id);
        }
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> activeReorderingRequests--));
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.stickersDidLoad, currentType, true);

        if (SharedConfig.updateStickersOrderOnSend) {
            SharedConfig.toggleUpdateStickersOrderOnSend();
            BulletinFactory.of(StickersActivity.this).createSimpleBulletin(R.raw.filter_reorder, getString(R.string.DynamicPackOrderOff), getString(R.string.DynamicPackOrderOffInfo)).show();
            listView.adapter.update(true);
        }
    }

    private void openStickerSetOptions(View view) {
        if (view == null || !(view.getParent() instanceof StickerSetCell)) return;
        final StickerSetCell cell = (StickerSetCell) view.getParent();
        final TLRPC.TL_messages_stickerSet set = cell.getStickersSet();
        ItemOptions.makeOptions(StickersActivity.this, view)
            .add(R.drawable.msg_archive, LocaleController.getString(R.string.StickersHide), () -> {
                MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), set, !set.set.archived ? 1 : 2, StickersActivity.this, true, true);
            })
            .addIf(!set.set.official, R.drawable.msg_link, LocaleController.getString(R.string.StickersCopy), () -> {
                try {
                    final android.content.ClipboardManager clipboard = (android.content.ClipboardManager) ApplicationLoader.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE);
                    final android.content.ClipData clip = android.content.ClipData.newPlainText("label", getLinkForSet(set));
                    clipboard.setPrimaryClip(clip);
                    BulletinFactory.createCopyLinkBulletin(StickersActivity.this).show();
                } catch (Exception e) {
                    FileLog.e(e);
                }
            })
            .addIf(packQuery.isEmpty(), R.drawable.msg_reorder, LocaleController.getString(R.string.StickersReorder), () -> {
                toggleSelected(cell);
            })
            .addIf(!set.set.official, R.drawable.msg_share, LocaleController.getString(R.string.StickersShare), () -> {
                try {
                    final Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("text/plain");
                    intent.putExtra(Intent.EXTRA_TEXT, getLinkForSet(set));
                    getParentActivity().startActivityForResult(Intent.createChooser(intent, LocaleController.getString(R.string.StickersShare)), 500);
                } catch (Exception e) {
                    FileLog.e(e);
                }
            })
            .addIf(!set.set.official || set.set.emojis, R.drawable.msg_delete, LocaleController.getString(R.string.StickersRemove), true, () -> {
                MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), set, 0, StickersActivity.this, true, true);
            })
            .setMinWidth(190)
            .show();
    }

    private void onStickerSetButtonClick(View view) {
        if (view == null || !(view.getParent() instanceof ViewGroup)) return;
        final ViewGroup parent = (ViewGroup) view.getParent();
        if (!(parent.getParent() instanceof StickerSetCell)) return;
        final StickerSetCell cell = (StickerSetCell) parent.getParent();

        final TLRPC.TL_messages_stickerSet set = cell.getStickersSet();
        if (set == null || set.set == null)
            return;

        if (cell.addButtonView == view) {
            final ArrayList<TLRPC.StickerSetCovered> featured = getMediaDataController().getFeaturedEmojiSets();
            TLRPC.StickerSetCovered covered = null;
            for (int i = 0; i < featured.size(); ++i) {
                if (set.set.id == featured.get(i).set.id) {
                    covered = featured.get(i);
                    break;
                }
            }
            if (covered != null) {
                if (loadingFeaturedStickerSets.contains(covered.set.id))
                    return;
                loadingFeaturedStickerSets.add(covered.set.id);
            }
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), covered == null ? set : covered, 2, this, false, false);
        } else if (cell.removeButtonView == view) {
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), set, 0, this, false, true);
        } else if (cell.premiumButtonView == view) {
            showDialog(new PremiumFeatureBottomSheet(this, PremiumPreviewFragment.PREMIUM_FEATURE_ANIMATED_EMOJI, false));
        }
    }

    private void onFeaturedAddClick(View view) {
        final FeaturedStickerSetCell2 cell = (FeaturedStickerSetCell2) view.getParent();
        final TLRPC.StickerSetCovered pack = cell.getStickerSet();
        if (loadingFeaturedStickerSets.contains(pack.set.id)) {
            return;
        }
        loadingFeaturedStickerSets.add(pack.set.id);
        cell.setDrawProgress(true, true);
        if (cell.isInstalled()) {
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), pack, 0, StickersActivity.this, false, false);
        } else {
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), pack, 2, StickersActivity.this, false, false);
        }
    }

    private void toggleSelected(StickerSetCell cell) {
        final TLRPC.TL_messages_stickerSet set = cell.getStickersSet();
        if (set == null) return;
        if (selectedSets.contains(set.set.id)) {
            selectedSets.remove(set.set.id);
            cell.setChecked(false, true);
        } else {
            selectedSets.add(set.set.id);
            cell.setChecked(true, true);
        }
        listView.adapter.update(true);
        checkActionMode();
    }

    private void toggleSelected(TLRPC.TL_messages_stickerSet set) {
        if (set == null) return;
        if (selectedSets.contains(set.set.id)) {
            selectedSets.remove(set.set.id);
        } else {
            selectedSets.add(set.set.id);
        }
        listView.adapter.update(true);
        checkActionMode();
    }

    private void setQuickReactionImage(BackupImageView preview) {
        preview.setAnimatedEmojiDrawable(null);
        preview.setImageDrawable(null);
        final String reaction = MediaDataController.getInstance(currentAccount).getDoubleTapReaction();
        if (reaction == null) return;
        if (reaction.startsWith("animated_")) {
            try {
                long id = Long.parseLong(reaction.substring(9));
                preview.setAnimatedEmojiDrawable(AnimatedEmojiDrawable.make(currentAccount,
                        AnimatedEmojiDrawable.CACHE_TYPE_KEYBOARD, id));
            } catch (Exception e) {
                FileLog.e(e);
            }
        } else {
            TLRPC.TL_availableReaction available = MediaDataController.getInstance(currentAccount)
                    .getReactionsMap().get(reaction);
            if (available != null && available.center_icon != null && available.static_icon != null) {
                SvgHelper.SvgDrawable thumb = DocumentObject.getSvgThumb(available.static_icon.thumbs,
                        Theme.key_windowBackgroundGray, 1.0f);
                preview.getImageReceiver().setImage(ImageLocation.getForDocument(available.center_icon),
                        "100_100_lastreactframe", thumb, "webp", available, 1);
            } else {
                preview.setImageDrawable(org.telegram.messenger.Emoji.getEmojiDrawable(reaction));
            }
        }
    }

    private UItem settingItem(int id, int icon, CharSequence label, CharSequence value) {
        if ((id == ID_FEATURED || id == ID_EMOJI || id == ID_STICKERS) && !TextUtils.isEmpty(value)) {
            label = TextUtils.concat(label, " (", value, ")");
            value = null;
        }
        UItem item = StickerSettingFactory.of(id, icon, label, value);
        // Include the reaction identity in diffing, so returning from the editor refreshes it.
        if (id == ID_QUICK_REACTION)
            item.object2 = MediaDataController.getInstance(currentAccount).getDoubleTapReaction();
        item.setClickCallback(view -> onClick(item, view, -1, 0, 0));
        item.onBind(view -> {
            StickerSettingRow row = (StickerSettingRow) view;
            if (row.dropdown != null) row.dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            if (row.reactionPreview != null) setQuickReactionImage(row.reactionPreview);
        });
        return item;
    }

    private static final class StickerSettingRow extends FrameLayout implements Theme.Colorable {
        private final Theme.ResourcesProvider provider;
        private UItem item;
        private int boundId = -1;
        private OriGramToggleButton toggle;
        private OriGramActionButton action;
        private OriGramDropdown dropdown;
        private BackupImageView reactionPreview;
        private TextView reactionTitle;

        StickerSettingRow(Context context, Theme.ResourcesProvider provider) {
            super(context);
            this.provider = provider;
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            setPadding(dp(6), dp(3), dp(6), dp(3));
        }

        private void clicked() {
            if (item != null && item.clickCallback != null) item.clickCallback.onClick(this);
        }

        void bind(UItem next) {
            item = next;
            if (boundId != next.id) {
                boundId = next.id;
                removeAllViews();
                toggle = null;
                action = null;
                dropdown = null;
                reactionPreview = null;
                reactionTitle = null;
                if (next.id == ID_SUGGEST_STICKERS) {
                    dropdown = new OriGramDropdown(getContext(), provider, next.text.toString(),
                            new String[]{getString(R.string.SuggestStickersAll), getString(R.string.SuggestStickersInstalled),
                                    getString(R.string.SuggestStickersNone)},
                            i -> SharedConfig.suggestStickers == i, SharedConfig::setSuggestStickers, false, null);
                    dropdown.setLabelIcon(next.iconResId);
                    addView(dropdown, LayoutHelper.createFrame(-1, -2));
                } else if (next.id == ID_LARGE_EMOJI || next.id == ID_DYNAMIC_PACK_ORDER || next.id == ID_SUGGEST_EMOJI) {
                    toggle = new OriGramToggleButton(getContext(), provider, "");
                    toggle.setMinHeight(dp(48));
                    toggle.setOnClickListener(v -> clicked());
                    addView(toggle, LayoutHelper.createFrame(-1, -2));
                } else {
                    action = new OriGramActionButton(getContext(), provider,
                            next.id == ID_QUICK_REACTION ? OriGramActionButton.Kind.ACTION : OriGramActionButton.Kind.PAGE, "");
                    action.setTypeface(AndroidUtilities.bold());
                    action.setOnClickListener(v -> clicked());
                    addView(action, LayoutHelper.createFrame(-1, -2));
                    if (next.id == ID_QUICK_REACTION) {
                        LinearLayout labelRow = new LinearLayout(getContext());
                        labelRow.setOrientation(LinearLayout.HORIZONTAL);
                        labelRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                        labelRow.setGravity(Gravity.CENTER);
                        labelRow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                        reactionPreview = new BackupImageView(getContext());
                        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(dp(22), dp(22));
                        previewParams.rightMargin = dp(5);
                        labelRow.addView(reactionPreview, previewParams);
                        reactionTitle = new TextView(getContext());
                        reactionTitle.setTextSize(15);
                        reactionTitle.setTypeface(AndroidUtilities.bold());
                        reactionTitle.setGravity(Gravity.CENTER);
                        labelRow.addView(reactionTitle, new LinearLayout.LayoutParams(-2, -2));
                        addView(labelRow, LayoutHelper.createFrame(-2, -2, Gravity.CENTER));
                    }
                }
            }
            if (dropdown != null) {
                dropdown.refresh();
            } else if (toggle != null) {
                toggle.setTypeface(TextUtils.isEmpty(next.textValue) ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
                toggle.setText(settingLabel(next.text, next.textValue));
                if (next.iconResId != 0) toggle.setLabelIcon(next.iconResId);
                toggle.setContentDescription(settingLabel(next.text, next.textValue));
                toggle.setChecked(next.checked);
            } else if (action != null) {
                CharSequence label = settingLabel(next.text, next.textValue);
                if (reactionPreview != null) {
                    action.setText("");
                    reactionTitle.setText(label);
                    reactionTitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
                } else {
                    action.setText(label);
                    if (next.iconResId != 0) OriGramInlineLabelIcon.apply(action, next.iconResId);
                }
                action.setContentDescription(label);
            }
        }

        private static CharSequence settingLabel(CharSequence title, CharSequence value) {
            if (TextUtils.isEmpty(value)) return title;
            SpannableStringBuilder text = new SpannableStringBuilder(title);
            text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.append('\n');
            int start = text.length();
            text.append(value);
            text.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new android.text.style.CharacterStyle() {
                @Override public void updateDrawState(android.text.TextPaint paint) {
                    paint.setAlpha(Math.round(paint.getAlpha() * .75f));
                }
            }, start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return text;
        }

        @Override public void updateColors() {
            if (toggle != null) toggle.updateColors();
            if (dropdown != null) dropdown.updateColors();
            if (action != null) {
                action.updateColors();
                if (reactionTitle != null) reactionTitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
            }
        }

        @Override public void addColorKeys(HashSet<Integer> keys) {
            if (toggle != null) toggle.addColorKeys(keys);
            if (dropdown != null) dropdown.addColorKeys(keys);
            if (action != null) action.addColorKeys(keys);
        }
    }

    private static class StickerHeaderFactory extends UItem.UItemFactory<TextView> {
        static { setup(new StickerHeaderFactory()); }

        static UItem of(CharSequence label) {
            UItem item = UItem.ofFactory(StickerHeaderFactory.class);
            item.text = label;
            return item;
        }

        @Override public TextView createView(Context context, RecyclerListView listView, int account,
                                             int classGuid, Theme.ResourcesProvider provider) {
            TextView title = org.telegram.ui.Components.OriGramSettingsCapsules.heading(context, provider, "");
            title.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            title.setTypeface(AndroidUtilities.bold());
            title.setPadding(dp(6), dp(12), dp(6), dp(6));
            return title;
        }

        @Override public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter,
                                       UniversalRecyclerView listView) {
            ((TextView) view).setText(item.text);
        }

        @Override public boolean isClickable() { return false; }
        @Override public boolean contentsEquals(UItem a, UItem b) { return TextUtils.equals(a.text, b.text); }
    }

    private static final class StickerGridHeaderFactory extends StickerHeaderFactory {
        static { setup(new StickerGridHeaderFactory()); }

        static int gridViewType() { return UItem.getFactory(StickerGridHeaderFactory.class).viewType; }

        static UItem of(CharSequence label) {
            UItem item = UItem.ofFactory(StickerGridHeaderFactory.class);
            item.text = label;
            return item;
        }

        @Override public TextView createView(Context context, RecyclerListView listView, int account,
                                             int classGuid, Theme.ResourcesProvider provider) {
            TextView title = super.createView(context, listView, account, classGuid, provider);
            title.setTag(RecyclerListView.TAG_NOT_SECTION);
            title.setPadding(dp(12), dp(12), dp(12), dp(8));
            return title;
        }
    }

    private static final class StickerBotFooterFactory extends UItem.UItemFactory<TextInfoPrivacyCell> {
        static { setup(new StickerBotFooterFactory()); }

        static UItem of(CharSequence text) {
            UItem item = UItem.ofFactory(StickerBotFooterFactory.class);
            item.text = text;
            return item;
        }

        @Override public TextInfoPrivacyCell createView(Context context, RecyclerListView listView, int account,
                                                         int classGuid, Theme.ResourcesProvider provider) {
            TextInfoPrivacyCell footer = new TextInfoPrivacyCell(context, provider);
            footer.setTextGravity(Gravity.CENTER);
            footer.setTag(RecyclerListView.TAG_NOT_SECTION);
            footer.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return footer;
        }

        @Override public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            ((TextInfoPrivacyCell) view).setText(item.text);
        }

        @Override public boolean isShadow() { return true; }
        @Override public boolean isClickable() { return false; }
        @Override public boolean contentsEquals(UItem a, UItem b) { return TextUtils.equals(a.text, b.text); }
    }

    private static final class StickerSettingFactory extends UItem.UItemFactory<StickerSettingRow> {
        static { setup(new StickerSettingFactory()); }

        static UItem of(int id, int icon, CharSequence label, CharSequence value) {
            UItem item = UItem.ofFactory(StickerSettingFactory.class);
            item.id = id;
            item.iconResId = icon;
            item.text = label;
            item.textValue = value;
            return item;
        }

        @Override public StickerSettingRow createView(Context context, RecyclerListView listView, int account,
                                                       int classGuid, Theme.ResourcesProvider provider) {
            return new StickerSettingRow(context, provider);
        }

        @Override public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter,
                                       UniversalRecyclerView listView) {
            ((StickerSettingRow) view).bind(item);
        }

        @Override public boolean isClickable() { return false; }

        @Override public boolean equals(UItem a, UItem b) { return a.id == b.id; }

        @Override public boolean contentsEquals(UItem a, UItem b) {
            return a.itemEquals(b) && a.checked == b.checked;
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    public void clearSelected() {
        selectedSets.clear();
        listView.adapter.update(true);
        checkActionMode();
    }

    public boolean hasSelected() {
        return selectedSets.size() > 0;
    }

    public int getSelectedCount() {
        return selectedSets.size();
    }

    private void checkActionMode() {
        final int selectedCount = getSelectedCount();
        final boolean actionModeShowed = simpleActionBar.isActionModeShowed();
        if (selectedCount > 0) {
            checkActionModeIcons();
            simpleActionBar.setActionModeCount(selectedCount, actionModeShowed);
            if (!actionModeShowed) {
                simpleActionBar.showActionMode();
                listView.allowReorder(packQuery.isEmpty());
                if (packQuery.isEmpty() && !SharedConfig.stickersReorderingHintUsed && currentType != MediaDataController.TYPE_EMOJIPACKS) {
                    SharedConfig.setStickersReorderingHintUsed(true);
                    String stickersReorderHint = LocaleController.getString(R.string.StickersReorderHint);
                    Bulletin.make(this, new ReorderingBulletinLayout(getContext(), stickersReorderHint, null), ReorderingHintDrawable.DURATION * 2 + 250).show();
                }
            }
        } else if (actionModeShowed) {
            simpleActionBar.hideActionMode();
            listView.allowReorder(false);
            sendReorder();
        }
    }

    private void checkActionModeIcons() {
        if (hasSelected()) {
            boolean canDelete = true;
            for (TLRPC.TL_messages_stickerSet set : sets) {
                if (selectedSets.contains(set.set.id) && set.set.official && !set.set.emojis) {
                    canDelete = false;
                    break;
                }
            }
            int visibility = canDelete ? View.VISIBLE : View.GONE;
            if (deleteMenuItem.getVisibility() != visibility) {
                deleteMenuItem.setVisibility(visibility);
            }
        }
    }

    private CharSequence addStickersBotSpan(String text) {
        String botName = "@stickers";
        int index = text.indexOf(botName);
        if (index != -1) {
            try {
                SpannableStringBuilder stringBuilder = new SpannableStringBuilder(text);
                URLSpanNoUnderline urlSpan = new URLSpanNoUnderline("@stickers") {
                    @Override
                    public void onClick(View widget) {
                        MessagesController.getInstance(currentAccount).openByUserName("stickers", StickersActivity.this, 3);
                    }
                };
                stringBuilder.setSpan(urlSpan, index, index + botName.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
                return stringBuilder;
            } catch (Exception e) {
                FileLog.e(e);
                return text;
            }
        } else {
            return text;
        }
    }

    private void checkPack(TLRPC.TL_messages_stickerSet set) {
        if (set == null) {
            return;
        }
        if (emojiPacks == null) {
            emojiPacks = new ArrayList<>();
            emojiPacks.add(set);
            return;
        }
        boolean found = false;
        for (int i = 0; i < emojiPacks.size(); ++i) {
            if (emojiPacks.get(i).set.id == set.set.id) {
                found = true;
                break;
            }
        }
        if (!found) {
            emojiPacks.add(set);
        }
    }
    private void checkPack(TLRPC.StickerSetCovered covered) {
        if (covered == null) {
            return;
        }
        if (emojiPacks == null) {
            emojiPacks = new ArrayList<>();
            emojiPacks.add(convertFeatured(covered));
            return;
        }
        boolean found = false;
        for (int i = 0; i < emojiPacks.size(); ++i) {
            if (emojiPacks.get(i).set.id == covered.set.id) {
                found = true;
                break;
            }
        }
        if (!found) {
            emojiPacks.add(convertFeatured(covered));
        }
    }
    private TLRPC.TL_messages_stickerSet convertFeatured(TLRPC.StickerSetCovered covered) {
        if (covered == null) {
            return null;
        }
        TLRPC.TL_messages_stickerSet stickerSet = new TLRPC.TL_messages_stickerSet();
        stickerSet.set = covered.set;
        if (covered instanceof TLRPC.TL_stickerSetFullCovered) {
            stickerSet.documents = ((TLRPC.TL_stickerSetFullCovered) covered).documents;
            stickerSet.packs = ((TLRPC.TL_stickerSetFullCovered) covered).packs;
        } else {
            stickerSet.documents = covered.covers;
        }
        return stickerSet;
    }

    private String getLinkForSet(TLRPC.TL_messages_stickerSet stickerSet) {
        return String.format(Locale.US, "https://" + MessagesController.getInstance(currentAccount).linkPrefix + "/" + (stickerSet.set.emojis ? "addemoji" : "addstickers") + "/%s", stickerSet.set.short_name);
    }

    private void processSelectionMenu(int which) {
        if (which == MENU_SHARE) {
            StringBuilder stringBuilder = new StringBuilder();
            for (int i = 0, size = sets.size(); i < size; i++) {
                final TLRPC.TL_messages_stickerSet stickerSet = sets.get(i);
                if (selectedSets.contains(stickerSet.set.id)) {
                    if (stringBuilder.length() != 0) {
                        stringBuilder.append("\n");
                    }
                    stringBuilder.append(getLinkForSet(stickerSet));
                }
            }
            String link = stringBuilder.toString();
            ShareAlert shareAlert = ShareAlert.createShareAlert(fragmentView.getContext(), null, link, false, link, false);
            shareAlert.setDelegate(new ShareAlert.ShareAlertDelegate() {
                @Override
                public void didShare() {
                    clearSelected();
                }

                @Override
                public boolean didCopy() {
                    clearSelected();
                    return true;
                }
            });
            shareAlert.show();
        } else if (which == MENU_ARCHIVE || which == MENU_DELETE) {
            ArrayList<TLRPC.StickerSet> stickerSetList = new ArrayList<>(selectedSets.size());
            for (int i = 0, size = sets.size(); i < size; i++) {
                final TLRPC.TL_messages_stickerSet stickerSet = sets.get(i);
                if (selectedSets.contains(stickerSet.set.id)) {
                    stickerSetList.add(stickerSet.set);
                }
            }

            final int count = stickerSetList.size();

            switch (count) {
                case MENU_ARCHIVE:
                    break;
                case MENU_DELETE:
                    for (int i = 0, size = sets.size(); i < size; i++) {
                        final TLRPC.TL_messages_stickerSet stickerSet = sets.get(i);
                        if (selectedSets.contains(stickerSet.set.id)) {
                            processSelectionOption(which, stickerSet);
                            break;
                        }
                    }
                    clearSelected();
                    break;
                default:
                    final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());

                    String buttonText;
                    if (which == MENU_DELETE) {
                        builder.setTitle(LocaleController.formatString(R.string.DeleteStickerSetsAlertTitle, LocaleController.formatPluralString("StickerSets", count)));
                        builder.setMessage(LocaleController.formatString(R.string.DeleteStickersAlertMessage, count));
                        buttonText = LocaleController.getString(R.string.Delete);
                    } else {
                        builder.setTitle(LocaleController.formatString(R.string.ArchiveStickerSetsAlertTitle, LocaleController.formatPluralString("StickerSets", count)));
                        builder.setMessage(LocaleController.formatString(R.string.ArchiveStickersAlertMessage, count));
                        buttonText = LocaleController.getString(R.string.Archive);
                    }
                    builder.setPositiveButton(buttonText, (dialog, which1) -> {
                        clearSelected();
                        MediaDataController.getInstance(currentAccount).toggleStickerSets(stickerSetList, currentType, which == MENU_DELETE ? 0 : 1, StickersActivity.this, true);
                    });
                    builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);

                    final AlertDialog dialog = builder.create();
                    showDialog(dialog);
                    if (which == MENU_DELETE) {
                        TextView button = (TextView) dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                        if (button != null) {
                            ThemeBind.textColor(button, Theme.key_text_RedBold);
                        }
                    }
                    break;
            }
        }
    }

    private void processSelectionOption(int which, TLRPC.TL_messages_stickerSet stickerSet) {
        if (which == MENU_ARCHIVE) {
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), stickerSet, !stickerSet.set.archived ? 1 : 2, StickersActivity.this, true, true);
        } else if (which == MENU_DELETE) {
            MediaDataController.getInstance(currentAccount).toggleStickerSet(getParentActivity(), stickerSet, 0, StickersActivity.this, true, true);
        } else if (which == MENU_SHARE) {
            try {
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TEXT, getLinkForSet(stickerSet));
                getParentActivity().startActivityForResult(Intent.createChooser(intent, LocaleController.getString(R.string.StickersShare)), 500);
            } catch (Exception e) {
                FileLog.e(e);
            }
        } else if (which == MENU_COPY) {
            try {
                final android.content.ClipboardManager clipboard = (android.content.ClipboardManager) ApplicationLoader.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE);
                final android.content.ClipData clip = android.content.ClipData.newPlainText("label", getLinkForSet(stickerSet));
                clipboard.setPrimaryClip(clip);
                BulletinFactory.createCopyLinkBulletin(StickersActivity.this).show();
            } catch (Exception e) {
                FileLog.e(e);
            }
        } else if (which == MENU_REORDER) {
            toggleSelected(stickerSet);
        }
    }


    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> themeDescriptions = new ArrayList<>();

        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR, new Class[]{TextSettingsCell.class, TextCheckCell.class}, null, null, null, Theme.key_windowBackgroundWhite));





        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrack));
        themeDescriptions.add(new ThemeDescription(listView, 0, new Class[]{TextCheckCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_switchTrackChecked));



        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKBOX, new Class[]{StickerSetCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_windowBackgroundWhite));
        themeDescriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CHECKBOXCHECK, new Class[]{StickerSetCell.class}, new String[]{"checkBox"}, null, null, null, Theme.key_checkboxCheck));

        if (trendingStickersAlert != null) {
            themeDescriptions.addAll(trendingStickersAlert.getThemeDescriptions());
        }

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
        keys.add(Theme.key_stickers_menu);
        keys.add(Theme.key_stickers_menuSelector);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
        keys.add(Theme.key_windowBackgroundWhiteValueText);
        keys.add(Theme.key_windowBackgroundWhiteLinkText);
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_divider);
        keys.add(Theme.key_listSelector);
        keys.add(Theme.key_actionBarActionModeDefaultSelector);
        keys.add(Theme.key_actionBarActionModeDefaultIcon);
        keys.add(Theme.key_actionBarDefaultSelector);
        keys.add(Theme.key_actionBarDefaultTitle);
        keys.add(Theme.key_actionBarDefaultIcon);
        keys.add(Theme.key_actionBarDefault);
    }
}
