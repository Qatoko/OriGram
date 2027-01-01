/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Keep;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DownloadController;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SaveToGallerySettingsHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.StatsController;
import org.telegram.messenger.voip.Instance;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.LanguageCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.voip.VoIPHelper;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;

public class DataSettingsActivity extends BaseFragment {

    private ListAdapter listAdapter;
    private RecyclerListView listView;
    @SuppressWarnings("FieldCanBeLocal")
    private LinearLayoutManager layoutManager;

    private ArrayList<File> storageDirs;

    private int mediaDownloadSectionRow;
    private int mobileRow;
    private int roamingRow;
    private int wifiRow;
    private int storageNumRow;
    @Keep
    private int resetDownloadRow = -1;
    private int mediaDownloadSection2Row;
    private int usageSectionRow;
    private int storageUsageRow;
    private int dataUsageRow;
    private int usageSection2Row;
    private int streamSectionRow;
    private int enableStreamRow;
    private int enableCacheStreamRow;
    private int enableAllStreamRow;
    private int enableMkvRow;
    private int autoplayHeaderRow = -1;
    private int autoplayGifsRow = -1;
    private int autoplayVideoRow = -1;
    private int autoplaySectionRow = -1;
    private int callsSectionRow;
    @Keep
    private int useLessDataForCallsRow;
    private int callsSection2Row;
    private int proxySectionRow;
    @Keep
    private int proxyRow;
    private int proxySection2Row;
    @Keep
    private int clearDraftsRow;
    private int clearDraftsSectionRow;
    private int saveToGallerySectionRow;
    @Keep
    private int saveToGalleryPeerRow;
    @Keep
    private int saveToGalleryChannelsRow;
    @Keep
    private int saveToGalleryGroupsRow;
    private int saveToGalleryDividerRow;

    private int rowCount;

    private boolean storageUsageLoading;
    private long storageUsageSize = -1;
    private Runnable cancelStorageRefresh;
    private int storageRefreshGeneration;

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();

        DownloadController.getInstance(currentAccount).loadAutoDownloadConfig(true);
        updateRows(true);

        return true;
    }

    /** Snapshot only ordinary, individually addressable cloud drafts. Local slots,
     * voice recordings and topic drafts never enter this destructive operation. */
    private static final class CloudDraftChoice {
        final long dialogId;
        final TLGen_DraftMessage draft;
        final String title;
        CloudDraftChoice(long dialogId, TLGen_DraftMessage draft, String title) {
            this.dialogId = dialogId;
            this.draft = draft;
            this.title = title;
        }
    }

    private boolean isCloudDraftChoice(long dialogId, TLGen_DraftMessage draft) {
        if (draft == null || draft instanceof TLGen_DraftMessage_draftMessageEmpty) return false;
        if (!org.telegram.messenger.DialogObject.isUserDialog(dialogId)
                && !org.telegram.messenger.DialogObject.isChatDialog(dialogId)) return false;
        if (getMessagesController().isForum(dialogId)
                || (dialogId < 0 && org.telegram.messenger.ChatObject.isMonoForum(getMessagesController().getChat(-dialogId)))) return false;
        TLGen_InputPeer peer = getMessagesController().getInputPeer(dialogId);
        return peer != null && !(peer instanceof TLGen_InputPeer_inputPeerEmpty);
    }

    private void showCloudDraftCleanup() {
        if (getParentActivity() == null || getParentActivity().isFinishing()) return;
        Context context = getParentActivity();
        final long owner = getUserConfig().getClientUserId();
        ArrayList<CloudDraftChoice> choices = new ArrayList<>();
        androidx.collection.LongSparseArray<androidx.collection.LongSparseArray<TLGen_DraftMessage>> drafts =
                getMediaDataController().getDrafts();
        for (int i = 0; i < drafts.size(); i++) {
            long did = drafts.keyAt(i);
            TLGen_DraftMessage draft = drafts.valueAt(i) == null ? null : drafts.valueAt(i).get(0);
            if (!isCloudDraftChoice(did, draft)) continue;
            String name = null;
            if (did > 0) {
                TLGen_User user = getMessagesController().getUser(did);
                if (user != null) name = org.telegram.messenger.UserObject.getUserName(user);
            } else {
                TLGen_Chat chat = getMessagesController().getChat(-did);
                if (chat != null) name = chat.title;
            }
            // Do not present an unidentified destination as a deletable choice.
            if (!TextUtils.isEmpty(name)) choices.add(new CloudDraftChoice(did, draft, name));
        }
        choices.sort((a, b) -> a.title.compareToIgnoreCase(b.title));
        java.util.HashMap<String, Integer> titleCounts = new java.util.HashMap<>();
        for (CloudDraftChoice choice : choices) {
            String name = choice.title;
            titleCounts.put(name, titleCounts.containsKey(name) ? titleCounts.get(name) + 1 : 1);
        }

        org.telegram.ui.ActionBar.BottomSheet.Builder builder =
                new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        TextView heading = OriGramSettingsCapsules.heading(context, getResourceProvider(), tr(R.string.OriGramDraftCleanupTitle));
        heading.setPadding(0, 0, 0, AndroidUtilities.dp(8));
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        final Runnable[] afterDismiss = {null};
        final org.telegram.ui.ActionBar.BottomSheet[] sheetRef = {null};
        if (!getUserConfig().draftsLoaded) {
            getMediaDataController().loadDraftsIfNeed();
        }
        if (choices.isEmpty()) {
            TextView empty = OriGramSettingsCapsules.heading(context, getResourceProvider(),
                    tr(getUserConfig().draftsLoaded ? R.string.OriGramDraftCleanupEmpty : R.string.OriGramDraftCleanupLoading));
            empty.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(12));
            panel.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        } else {
            android.widget.ScrollView scroll = new android.widget.ScrollView(context);
            scroll.setFillViewport(false);
            scroll.setVerticalScrollBarEnabled(false);
            LinearLayout rows = new LinearLayout(context);
            rows.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(rows, new android.widget.ScrollView.LayoutParams(-1, -2));
            panel.addView(scroll, new LinearLayout.LayoutParams(-1,
                    Math.min(AndroidUtilities.dp(280), AndroidUtilities.dp(56) * choices.size())));
            ArrayList<CloudDraftChoice> selected = new ArrayList<>();
            OriGramActionButton remove = new OriGramActionButton(context, getResourceProvider(),
                    OriGramActionButton.Kind.DESTRUCTIVE, tr(R.string.Delete));
            remove.setEnabled(false);
            remove.setAlpha(.45f);
            for (CloudDraftChoice choice : choices) {
                String name = choice.title;
                if (titleCounts.get(name) > 1) name += " · " + choice.dialogId;
                OriGramToggleButton button = new OriGramToggleButton(context, getResourceProvider(), name);
                button.setChecked(false);
                button.setOnClickListener(v -> {
                    boolean checked = !button.isChecked();
                    button.setChecked(checked);
                    if (checked) selected.add(choice); else selected.remove(choice);
                    remove.setEnabled(!selected.isEmpty());
                    remove.setAlpha(selected.isEmpty() ? .45f : 1f);
                    remove.setText(selected.isEmpty() ? tr(R.string.Delete)
                            : tr(R.string.Delete) + " · " + selected.size());
                });
                addInlineControl(rows, button);
            }
            addInlineControl(panel, remove);
            remove.setOnClickListener(v -> {
                if (selected.isEmpty() || owner == 0 || getUserConfig().getClientUserId() != owner
                        || sheetRef[0] == null || afterDismiss[0] != null) return;
                ArrayList<CloudDraftChoice> snapshot = new ArrayList<>(selected);
                afterDismiss[0] = () -> confirmCloudDraftCleanup(owner, snapshot);
                sheetRef[0].dismiss();
            });
        }
        builder.setCustomView(panel);
        org.telegram.ui.ActionBar.BottomSheet sheet = createDataPanel(builder);
        sheetRef[0] = sheet;
        showDialog(sheet, dialog -> {
            Runnable next = afterDismiss[0];
            afterDismiss[0] = null;
            if (next != null) AndroidUtilities.runOnUIThread(next);
        });
    }

    private void confirmCloudDraftCleanup(long owner, ArrayList<CloudDraftChoice> selected) {
        if (getParentActivity() == null || isPaused() || selected.isEmpty() || getUserConfig().getClientUserId() != owner) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle(tr(R.string.OriGramDraftCleanupConfirm));
        builder.setMessage(tr(R.string.OriGramDraftCleanupScope) + " (" + selected.size() + ")");
        builder.setNegativeButton(tr(R.string.Cancel), null);
        builder.setPositiveButton(tr(R.string.Delete), (dialog, which) -> deleteCloudDrafts(owner, selected));
        AlertDialog confirmation = builder.create();
        showDialog(confirmation);
        TextView positive = (TextView) confirmation.getButton(DialogInterface.BUTTON_POSITIVE);
        if (positive != null) ThemeBind.textColor(positive, Theme.key_text_RedBold);
    }

    private void deleteCloudDrafts(long owner, ArrayList<CloudDraftChoice> selected) {
        if (owner == 0 || getUserConfig().getClientUserId() != owner) return;
        final int[] remaining = {selected.size()}, removed = {0};
        Runnable finished = () -> {
            if (--remaining[0] != 0 || getParentActivity() == null || getUserConfig().getClientUserId() != owner) return;
            android.widget.Toast.makeText(getParentActivity(), tr(R.string.OriGramDraftCleanupRemoved)
                    + " " + removed[0] + "/" + selected.size(), android.widget.Toast.LENGTH_SHORT).show();
        };
        for (CloudDraftChoice choice : selected) {
            long did = choice.dialogId;
            TLGen_DraftMessage current = getMediaDataController().getDraft(did, 0);
            // A changed draft must be selected again. Never clear a topic or all drafts.
            if (current != choice.draft || !isCloudDraftChoice(did, current)) {
                finished.run();
                continue;
            }
            TLMethod_messages_saveDraft req = new TLMethod_messages_saveDraft();
            req.peer = getMessagesController().getInputPeer(did);
            req.message = "";
            getConnectionsManager().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (error == null && TLGen_Bool.boolTrue.is(response) && getUserConfig().getClientUserId() == owner) {
                    if (getMediaDataController().getDraft(did, 0) == choice.draft) {
                        getMediaDataController().cleanDraft(did, 0, false);
                        removed[0]++;
                    } else if (getMediaDataController().getDraft(did, 0) == null) {
                        removed[0]++;
                    }
                }
                finished.run();
            }));
        }
    }

    private void updateRows(boolean fullNotify) {

        rowCount = 0;
        usageSectionRow = rowCount++;
        storageUsageRow = rowCount++;
        dataUsageRow = rowCount++;
        storageNumRow = -1;
        storageDirs = AndroidUtilities.getRootDirs();
        if (storageDirs.size() > 1) {
            storageNumRow = rowCount++;
        }
        usageSection2Row = rowCount++;
        mediaDownloadSectionRow = rowCount++;
        mobileRow = rowCount++;
        wifiRow = rowCount++;
        roamingRow = rowCount++;
        DownloadController dc = getDownloadController();
        boolean isDefault = !(
            !dc.lowPreset.equals(dc.getCurrentRoamingPreset()) || dc.lowPreset.isEnabled() != dc.roamingPreset.enabled ||
            !dc.mediumPreset.equals(dc.getCurrentMobilePreset()) || dc.mediumPreset.isEnabled() != dc.mobilePreset.enabled ||
            !dc.highPreset.equals(dc.getCurrentWiFiPreset()) || dc.highPreset.isEnabled() != dc.wifiPreset.enabled
        );
        int wasResetDownloadRow = resetDownloadRow;
        resetDownloadRow = isDefault ? -1 : rowCount++;
        if (listAdapter != null && !fullNotify) {
            if (wasResetDownloadRow < 0 && resetDownloadRow >= 0) {
                listAdapter.notifyItemChanged(roamingRow);
                listAdapter.notifyItemInserted(resetDownloadRow);
            } else if (wasResetDownloadRow >= 0 && resetDownloadRow < 0) {
                listAdapter.notifyItemChanged(roamingRow);
                listAdapter.notifyItemRemoved(wasResetDownloadRow);
            } else {
                fullNotify = true;
            }
        }
        mediaDownloadSection2Row = rowCount++;

        saveToGallerySectionRow = rowCount++;
        saveToGalleryPeerRow = rowCount++;
        saveToGalleryGroupsRow = rowCount++;
        saveToGalleryChannelsRow = rowCount++;
        saveToGalleryDividerRow = rowCount++;

//        autoplayHeaderRow = rowCount++;
//        autoplayGifsRow = rowCount++;
//        autoplayVideoRow = rowCount++;
//        autoplaySectionRow = rowCount++;
        streamSectionRow = rowCount++;
        enableStreamRow = rowCount++;
        if (SharedConfig.isOriGramDeveloperMode()) {
            enableMkvRow = rowCount++;
            enableAllStreamRow = rowCount++;
        } else {
            enableAllStreamRow = -1;
            enableMkvRow = -1;
        }
        // The streaming explanation is part of the shared toggle label.

        enableCacheStreamRow = -1;//rowCount++;
        callsSectionRow = rowCount++;
        useLessDataForCallsRow = rowCount++;
//        quickRepliesRow = rowCount++;
        callsSection2Row = rowCount++;
        proxySectionRow = rowCount++;
        proxyRow = rowCount++;
        proxySection2Row = rowCount++;
        clearDraftsRow = rowCount++;
        clearDraftsSectionRow = rowCount++;

        if (listAdapter != null && fullNotify) {
            listAdapter.notifyDataSetChanged();
        }
    }

    private void cancelStorageRefresh() {
        storageRefreshGeneration++;
        if (cancelStorageRefresh != null) {
            cancelStorageRefresh.run();
            cancelStorageRefresh = null;
        }
    }

    private void loadCacheSize() {
        cancelStorageRefresh();
        final int generation = storageRefreshGeneration;
        final Long cached = CacheControlActivity.getCachedTotalSize();
        if (cached != null) storageUsageSize = cached;
        storageUsageLoading = storageUsageSize < 0;
        if (listAdapter != null && storageUsageRow >= 0) rebind(storageUsageRow);
        cancelStorageRefresh = runAfterNavigationIdle(() -> {
            cancelStorageRefresh = null;
            CacheControlActivity.calculateTotalSize(size -> {
                if (generation != storageRefreshGeneration || isFinished || isPaused()) return;
                if (storageUsageSize == size && !storageUsageLoading) return;
                storageUsageSize = size;
                storageUsageLoading = false;
                if (listAdapter != null && storageUsageRow >= 0) rebind(storageUsageRow);
            });
        });
    }

    private void rebind(int position) {
        if (listView == null || listAdapter == null) {
            return;
        }
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            RecyclerView.ViewHolder holder = listView.getChildViewHolder(child);
            if (holder != null && holder.getAdapterPosition() == position) {
                listAdapter.onBindViewHolder(holder, position);
                return;
            }
        }
    }

    private void rebindAll() {
        if (listView == null || listAdapter == null) {
            return;
        }
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            RecyclerView.ViewHolder holder = listView.getChildViewHolder(child);
            int position = listView.getChildAdapterPosition(child);
            if (holder != null && position >= 0 && position < listAdapter.getItemCount()) {
                listAdapter.onBindViewHolder(holder, position);
            }
        }
    }

    @Override
    public void onFragmentDestroy() {
        cancelStorageRefresh();
        super.onFragmentDestroy();
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.DataSettings));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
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
            @Override
            public Integer getSelectorColor(int position) {
                if (position == resetDownloadRow) {
                    return Theme.multAlpha(getThemedColor(Theme.key_text_RedRegular), .1f);
                }
                return getThemedColor(Theme.key_listSelector);
            }
        };
        OriGramSettingsCapsules.install(listView, getResourceProvider(), type -> type != 0 && type != 4);
        listView.setVerticalScrollBarEnabled(false);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT));
        listView.setAdapter(listAdapter);
        listView.setSectionsDrawBackground(true);
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setDurations(350);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);
        return fragmentView;
    }

    private void onSettingClick(View view, int position, boolean toggleArea) {
        if (position < 0 || getParentActivity() == null) return;
        Context context = view.getContext();
        if (position == saveToGalleryGroupsRow || position == saveToGalleryChannelsRow || position == saveToGalleryPeerRow) {
            int flag;
            if (position == saveToGalleryGroupsRow) {
                flag = SharedConfig.SAVE_TO_GALLERY_FLAG_GROUP;
            } else if (position == saveToGalleryChannelsRow) {
                flag = SharedConfig.SAVE_TO_GALLERY_FLAG_CHANNELS;
            } else {
                flag = SharedConfig.SAVE_TO_GALLERY_FLAG_PEER;
            }
            showGallerySettingsPanel(flag);
        } else if (position == mobileRow || position == roamingRow || position == wifiRow) {
            showDownloadSettingsPanel(networkType(position));
        } else if (position == resetDownloadRow) {
            showResetDownloadPanel();
        } else if (position == storageUsageRow) {
            showSettingsSectionPanel(new CacheControlActivity(), R.drawable.msg_filled_storageusage);
        } else if (position == dataUsageRow) {
            showSettingsSectionPanel(new DataUsage2Activity(), R.drawable.msg_filled_datausage);
        } else if (position == storageNumRow) {
            AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity());
            builder.setTitle(LocaleController.getString(R.string.StoragePath));
            final LinearLayout linearLayout = new LinearLayout(getParentActivity());
            linearLayout.setOrientation(LinearLayout.VERTICAL);
            builder.setView(linearLayout);

            String dir = storageDirs.get(0).getAbsolutePath();
            if (!TextUtils.isEmpty(SharedConfig.storageCacheDir)) {
                for (int a = 0, N = storageDirs.size(); a < N; a++) {
                    String path = storageDirs.get(a).getAbsolutePath();
                    if (path.startsWith(SharedConfig.storageCacheDir)) {
                        dir = path;
                        break;
                    }
                }
            }

            boolean fullString = true;
            try {
                fullString = storageDirs.size() != 2 || storageDirs.get(0).getAbsolutePath().contains("/storage/emulated/") == storageDirs.get(1).getAbsolutePath().contains("/storage/emulated/");
            } catch (Exception ignore) {}

            for (int a = 0, N = storageDirs.size(); a < N; a++) {
                File file = storageDirs.get(a);
                String storageDir = file.getAbsolutePath();
                LanguageCell cell = new LanguageCell(context);
                cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
                cell.setTag(a);
                String description;
                boolean isInternal = storageDir.contains("/storage/emulated/");
                if (fullString && !isInternal) {
                    description = LocaleController.formatString(R.string.StoragePathFreeValueExternal, AndroidUtilities.formatFileSize(file.getFreeSpace()), storageDir);
                } else {
                    if (isInternal) {
                        description = LocaleController.formatString(R.string.StoragePathFreeInternal, AndroidUtilities.formatFileSize(file.getFreeSpace()));
                    } else {
                        description = LocaleController.formatString(R.string.StoragePathFreeExternal, AndroidUtilities.formatFileSize(file.getFreeSpace()));
                    }
                }

                cell.setValue(
                        isInternal ? LocaleController.getString(R.string.InternalStorage) : LocaleController.getString(R.string.SdCard),
                        description
                );
                cell.setLanguageSelected(storageDir.startsWith(dir), false);
                cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_dialogButtonSelector), 2));
                linearLayout.addView(cell);
                cell.setOnClickListener(v -> {
                    if (!TextUtils.equals(SharedConfig.storageCacheDir, storageDir)) {
                        if (!isInternal) {
                            AlertDialog.Builder confirAlert = new AlertDialog.Builder(getContext());
                            confirAlert.setTitle(LocaleController.getString(R.string.DecreaseSpeed));
                            confirAlert.setMessage(LocaleController.getString(R.string.SdCardAlert));
                            confirAlert.setPositiveButton(LocaleController.getString(R.string.Proceed), (dialog, which) -> {
                               setStorageDirectory(storageDir);
                               builder.getDismissRunnable().run();
                            });
                            confirAlert.setNegativeButton(LocaleController.getString(R.string.Back), null);
                            confirAlert.show();
                        } else {
                            setStorageDirectory(storageDir);
                            builder.getDismissRunnable().run();
                        }

                    }
                });
            }
            builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
            showDialog(builder.create());
        } else if (position == proxyRow) {
            showSettingsSectionPanel(new ProxyListActivity(), R.drawable.msg_link);
        } else if (position == enableStreamRow) {
            SharedConfig.toggleStreamMedia();
            DataRow textCheckCell = (DataRow) view;
            textCheckCell.setChecked(SharedConfig.streamMedia);
        } else if (position == enableAllStreamRow) {
            SharedConfig.toggleStreamAllVideo();
            DataRow textCheckCell = (DataRow) view;
            textCheckCell.setChecked(SharedConfig.streamAllVideo);
        } else if (position == enableMkvRow) {
            SharedConfig.toggleStreamMkv();
            DataRow textCheckCell = (DataRow) view;
            textCheckCell.setChecked(SharedConfig.streamMkv);
        } else if (position == enableCacheStreamRow) {
            SharedConfig.toggleSaveStreamMedia();
            DataRow textCheckCell = (DataRow) view;
            textCheckCell.setChecked(SharedConfig.saveStreamMedia);
        } else if (position == autoplayGifsRow) {
            SharedConfig.toggleAutoplayGifs();
            if (view instanceof DataRow) {
                ((DataRow) view).setChecked(SharedConfig.isAutoplayGifs());
            }
        } else if (position == autoplayVideoRow) {
            SharedConfig.toggleAutoplayVideo();
            if (view instanceof DataRow) {
                ((DataRow) view).setChecked(SharedConfig.isAutoplayVideo());
            }
        } else if (position == clearDraftsRow) {
            showCloudDraftCleanup();
        }
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    private void setStorageDirectory(String storageDir) {
        SharedConfig.storageCacheDir = storageDir;
        SharedConfig.saveConfig();
        if (storageDir != null) {
            SharedConfig.readOnlyStorageDirAlertShowed = false;
        }
        rebind(storageNumRow);
        ImageLoader.getInstance().checkMediaPaths(() -> {
            CacheControlActivity.resetCalculatedTotalSIze();
            storageUsageSize = -1;
            loadCacheSize();
        });
    }

    @Override
    protected void onDialogDismiss(Dialog dialog) {
        DownloadController.getInstance(currentAccount).checkAutodownloadSettings();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateRows(false);
        loadCacheSize();
        rebindAll();
    }

    @Override
    public void onPause() {
        cancelStorageRefresh();
        super.onPause();
    }

    private int dataIcon(int position) {
        if (position == storageUsageRow) return R.drawable.msg_filled_storageusage;
        if (position == dataUsageRow) return R.drawable.msg_filled_datausage;
        if (position == storageNumRow) return R.drawable.msg_filled_sdcard;
        if (position == mobileRow || position == roamingRow) return R.drawable.msg_newphone;
        if (position == wifiRow) return R.drawable.msg_link;
        if (position == saveToGalleryPeerRow) return R.drawable.msg_openprofile;
        if (position == saveToGalleryGroupsRow) return R.drawable.msg_groups;
        if (position == saveToGalleryChannelsRow) return R.drawable.msg_channel;
        if (position == resetDownloadRow) return R.drawable.msg_reset;
        if (position == clearDraftsRow) return R.drawable.msg_delete;
        if (position == proxyRow) return R.drawable.msg_link;
        if (position == autoplayGifsRow) return R.drawable.msg2_animations;
        return R.drawable.msg_filled_data_videos;
    }

    private CharSequence dataLabel(CharSequence title, CharSequence value) {
        return OriGramSettingsCapsules.labelWithHint(title, value, getResourceProvider(), true);
    }
    private class DataRow extends LinearLayout {
        private final int type;
        private final OriGramToggleButton toggle;
        private OriGramActionButton action;
        private OriGramActionButton.Kind kind;
        private int position;

        DataRow(Context context, int type) {
            super(context);
            this.type = type;
            setOrientation(VERTICAL);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            if (type == 3) {
                toggle = new OriGramToggleButton(context, getResourceProvider(), "");
                toggle.setTypeface(android.graphics.Typeface.DEFAULT);
                toggle.setMaxLines(10);
                toggle.setMinHeight(AndroidUtilities.dp(48));
                toggle.setOnClickListener(v -> click(true));
                addView(toggle, new LinearLayout.LayoutParams(-1, -2));
            } else {
                toggle = null;
            }
        }

        private void click(boolean toggleArea) {
            int p = listView.getChildAdapterPosition(this);
            if (p >= 0 && listAdapter.isRowEnabled(p)) onSettingClick(this, p, toggleArea);
        }

        void begin(int position, boolean last) {
            this.position = position;
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, last);
            if (toggle != null) return;
            OriGramActionButton.Kind next = type == 5 || position == storageNumRow || position == clearDraftsRow || position == storageUsageRow || position == dataUsageRow || position == proxyRow ? OriGramActionButton.Kind.PANEL
                    : position == resetDownloadRow ? OriGramActionButton.Kind.DESTRUCTIVE
                    : OriGramActionButton.Kind.PAGE;
            if (action == null || next != kind) {
                if (action != null) removeView(action);
                kind = next;
                action = new OriGramActionButton(getContext(), getResourceProvider(), kind, "");
                action.setTypeface(android.graphics.Typeface.DEFAULT);
                action.setMaxLines(8);
                action.setOnClickListener(v -> click(false));
                addView(action, 0, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        void setAction(CharSequence title, CharSequence value) {
            action.setText(dataLabel(title, value));
            OriGramInlineLabelIcon.apply(action, dataIcon(position));
            action.setContentDescription(TextUtils.isEmpty(value) ? title : TextUtils.concat(title, ", ", value));
        }

        void setTextAndCheck(CharSequence title, boolean checked, boolean divider) {
            setToggle(title, null, checked);
        }

        void setToggle(CharSequence title, CharSequence value, boolean checked) {
            toggle.setText(dataLabel(title, value));
            toggle.setLabelIcon(dataIcon(position));
            toggle.setContentDescription(TextUtils.isEmpty(value) ? title : TextUtils.concat(title, ", ", value));
            setChecked(checked);
        }

        boolean isChecked() { return toggle != null && toggle.isChecked(); }
        void setChecked(boolean value) { if (toggle != null) toggle.setChecked(value); }
    }

    private boolean isNetworkRow(int position) {
        return position == mobileRow || position == wifiRow || position == roamingRow;
    }

    private int networkType(int position) {
        return position == mobileRow ? 0 : position == wifiRow ? 1 : 2;
    }

    private int networkRow(int type) {
        return type == 0 ? mobileRow : type == 1 ? wifiRow : roamingRow;
    }

    private DownloadController.Preset networkPreset(int type) {
        DownloadController dc = getDownloadController();
        return type == 0 ? dc.mobilePreset : type == 1 ? dc.wifiPreset : dc.roamingPreset;
    }

    private DownloadController.Preset selectedNetworkPreset(int type) {
        DownloadController dc = getDownloadController();
        return type == 0 ? dc.getCurrentMobilePreset() : type == 1 ? dc.getCurrentWiFiPreset() : dc.getCurrentRoamingPreset();
    }

    private void saveNetworkPreset(int type, int number) {
        DownloadController dc = getDownloadController();
        String key = type == 0 ? "mobilePreset" : type == 1 ? "wifiPreset" : "roamingPreset";
        String currentKey = type == 0 ? "currentMobilePreset" : type == 1 ? "currentWifiPreset" : "currentRoamingPreset";
        if (type == 0) dc.currentMobilePreset = number;
        else if (type == 1) dc.currentWifiPreset = number;
        else dc.currentRoamingPreset = number;
        MessagesController.getMainSettings(currentAccount).edit()
                .putString(key, networkPreset(type).toString()).putInt(currentKey, number).commit();
        dc.checkAutodownloadSettings();
        dc.savePresetToServer(type);
        updateRows(true);
    }

    private void editNetworkPreset(int type, java.util.function.Consumer<DownloadController.Preset> edit) {
        DownloadController.Preset local = networkPreset(type);
        DownloadController.Preset selected = selectedNetworkPreset(type);
        if (local != selected) local.set(selected);
        edit.accept(local);
        saveNetworkPreset(type, 3);
    }

    private void addInlineControl(LinearLayout parent, View control) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = AndroidUtilities.dp(6);
        parent.addView(control, lp);
    }

    private OriGramToggleButton inlineToggle(LinearLayout parent, CharSequence label, boolean checked, Runnable change) {
        OriGramToggleButton button = new OriGramToggleButton(parent.getContext(), getResourceProvider(), label);
        button.setChecked(checked);
        button.setOnClickListener(v -> change.run());
        addInlineControl(parent, button);
        return button;
    }

    private void inlineAction(LinearLayout parent, CharSequence label, OriGramActionButton.Kind kind, Runnable action) {
        OriGramActionButton button = new OriGramActionButton(parent.getContext(), getResourceProvider(), kind, label);
        button.setOnClickListener(v -> action.run());
        addInlineControl(parent, button);
    }

    private OriGramSettingsCapsules.Group groupPanelRows(LinearLayout parent, int first) {
        int count = parent.getChildCount() - first;
        if (count <= 0) return null;
        View[] children = new View[count];
        for (int i = 0; i < count; i++) children[i] = parent.getChildAt(first + i);
        return OriGramSettingsCapsules.wrap(parent, getResourceProvider(), null, children);
    }

    private String tr(int res) { return LocaleController.getString(res); }

    private org.telegram.ui.ActionBar.BottomSheet createDataPanel(org.telegram.ui.ActionBar.BottomSheet.Builder builder) {
        builder.setApplyTopPadding(false);
        builder.setApplyBottomPadding(true);
        org.telegram.ui.ActionBar.BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        return sheet;
    }

    private void addDataPanelTitle(LinearLayout content, int resId) {
        TextView title = new TextView(content.getContext());
        title.setGravity(Gravity.CENTER);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextSize(20);
        title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        title.setText(tr(resId));
        addInlineControl(content, title);
    }

    private void showResetDownloadPanel() {
        Context context = getParentActivity();
        if (context == null) return;
        org.telegram.ui.ActionBar.BottomSheet.Builder builder =
                new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8),
                AndroidUtilities.dp(12), AndroidUtilities.dp(12));

        addDataPanelTitle(content, R.string.ResetAutomaticMediaDownloadAlertTitle);

        TextView message = new TextView(context);
        message.setGravity(Gravity.CENTER);
        message.setTextSize(14);
        message.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        message.setText(tr(R.string.ResetAutomaticMediaDownloadAlert));
        message.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(4),
                AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        addInlineControl(content, message);

        builder.setCustomView(content);
        org.telegram.ui.ActionBar.BottomSheet sheet = createDataPanel(builder);
        sheet.setOriGramModalHostRequested(true);

        OriGramActionButton reset = new OriGramActionButton(context, getResourceProvider(),
                OriGramActionButton.Kind.DESTRUCTIVE, tr(R.string.Reset));
        reset.setOnClickListener(v -> {
            reset.setEnabled(false);
            resetDownloadPresets();
            sheet.dismiss();
        });
        addInlineControl(content, reset);
        inlineAction(content, tr(R.string.Cancel), OriGramActionButton.Kind.PAGE, sheet::dismiss);
        groupPanelRows(content, 2);
        showDialog(sheet);
    }

    private void resetDownloadPresets() {
        DownloadController dc = getDownloadController();
        DownloadController.Preset[] local = {dc.mobilePreset, dc.wifiPreset, dc.roamingPreset};
        DownloadController.Preset[] defaults = {dc.mediumPreset, dc.highPreset, dc.lowPreset};
        String[] keys = {"mobilePreset", "wifiPreset", "roamingPreset"};
        SharedPreferences.Editor editor = MessagesController.getMainSettings(currentAccount).edit();
        for (int i = 0; i < local.length; i++) {
            local[i].set(defaults[i]);
            local[i].enabled = defaults[i].isEnabled();
            editor.putString(keys[i], local[i].toString());
        }
        // Keep local copies of the defaults so each network can be edited independently.
        dc.currentMobilePreset = dc.currentWifiPreset = dc.currentRoamingPreset = 3;
        editor.putInt("currentMobilePreset", 3);
        editor.putInt("currentWifiPreset", 3);
        editor.putInt("currentRoamingPreset", 3);
        editor.commit();
        dc.checkAutodownloadSettings();
        for (int i = 0; i < local.length; i++) dc.savePresetToServer(i);
        updateRows(true);
    }

    private void showDownloadSettingsPanel(int network) {
        Context context = getParentActivity();
        if (context == null) return;
        org.telegram.ui.ActionBar.BottomSheet.Builder builder =
                new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8),
                AndroidUtilities.dp(12), AndroidUtilities.dp(16));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        builder.setCustomView(scroll);
        org.telegram.ui.ActionBar.BottomSheet sheet = createDataPanel(builder);
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setOriGramModalHostRequested(true);
        // Keep subcategory navigation local to the panel, not the RecyclerView.
        int[] mediaPage = {-1};
        Runnable refresh = new Runnable() {
            @Override public void run() {
                int oldScroll = scroll.getScrollY();
                content.removeAllViews();
                addDataPanelTitle(content, network == 0 ? R.string.WhenUsingMobileData
                        : network == 1 ? R.string.WhenConnectedOnWiFi : R.string.WhenRoaming);
                populateDownloadControls(content, network, mediaPage, this);
                scroll.post(() -> {
                    if (content.isAttachedToWindow()) scroll.scrollTo(0, oldScroll);
                });
            }
        };
        refresh.run();
        showDialog(sheet);
    }

    private void populateDownloadControls(LinearLayout content, int network, int[] mediaPage,
                                          Runnable refresh) {
        DownloadController dc = getDownloadController();
        DownloadController.Preset local = networkPreset(network);
        DownloadController.Preset preset = selectedNetworkPreset(network);
        inlineToggle(content, tr(R.string.AutoDownloadMedia), local.enabled, () -> {
            editNetworkPreset(network, p -> p.enabled = !p.enabled);
            mediaPage[0] = -1;
            refresh.run();
        });
        if (!local.enabled) {
            groupPanelRows(content, 1);
            return;
        }
        String[] presetLabels = {tr(R.string.AutoDownloadLow), tr(R.string.AutoDownloadMedium),
                tr(R.string.AutoDownloadHigh), tr(R.string.AutoDownloadCustom)};
        int selected = preset.equals(dc.lowPreset) ? 0 : preset.equals(dc.mediumPreset) ? 1
                : preset.equals(dc.highPreset) ? 2 : 3;
        org.telegram.ui.Components.OriGramCapsuleSlider traffic =
                new org.telegram.ui.Components.OriGramCapsuleSlider(content.getContext(), getResourceProvider(),
                        tr(R.string.AutoDownloadDataUsage), i -> presetLabels[i], i -> {
                    if (i == 3) return;
                    DownloadController.Preset chosen = i == 0 ? dc.lowPreset : i == 1 ? dc.mediumPreset : dc.highPreset;
                    networkPreset(network).set(chosen);
                    saveNetworkPreset(network, i);
                    content.post(() -> { if (content.isAttachedToWindow()) refresh.run(); });
                }, false, true);
        traffic.setState(0, selected == 3 ? 3 : 2, selected);
        addInlineControl(content, traffic);
        groupPanelRows(content, 1);
        int mediaStart = content.getChildCount();
        addInlineControl(content, OriGramSettingsCapsules.heading(content.getContext(), getResourceProvider(), tr(R.string.AutoDownloadTypes)));
        int[] types = {DownloadController.AUTODOWNLOAD_TYPE_PHOTO, DownloadController.AUTODOWNLOAD_TYPE_VIDEO,
                DownloadController.AUTODOWNLOAD_TYPE_DOCUMENT};
        int[] titles = {R.string.AutoDownloadPhotos, R.string.AutoDownloadVideos, R.string.AutoDownloadFiles};
        int[] chats = {R.string.AutodownloadContacts, R.string.AutodownloadPrivateChats, R.string.AutodownloadGroupChats, R.string.AutodownloadChannels};
        OriGramActionButton[] expandButtons = new OriGramActionButton[types.length];
        View[][] mediaRows = new View[types.length][];
        OriGramSettingsCapsules.Dependency[] sections = new OriGramSettingsCapsules.Dependency[types.length];
        for (int i = 0; i < types.length; i++) {
            final int media = types[i];
            int enabled = 0;
            for (int mask : preset.mask) if ((mask & media) != 0) enabled++;
            CharSequence info = enabled == 0 ? tr(R.string.AutoDownloadOff) : enabled == 4 ? tr(R.string.AutoDownloadOnAllChats)
                    : enabled + " / 4";
            if (media != DownloadController.AUTODOWNLOAD_TYPE_PHOTO && enabled > 0) {
                info = TextUtils.concat(info, " · ", AndroidUtilities.formatFileSize(preset.sizes[DownloadController.typeToIndex(media)], true, false));
            }
            OriGramActionButton expand = new OriGramActionButton(content.getContext(), getResourceProvider(), OriGramActionButton.Kind.EXPAND,
                    dataLabel(tr(titles[i]), info));
            expandButtons[i] = expand;
            expand.setExpanded(mediaPage[0] == media);
            addInlineControl(content, expand);
            final int firstDetail = content.getChildCount();
            final boolean allOff = enabled == 0;
            inlineToggle(content, tr(titles[i]), !allOff, () -> {
                editNetworkPreset(network, p -> {
                    for (int j = 0; j < p.mask.length; j++) {
                        if (allOff) p.mask[j] |= media; else p.mask[j] &= ~media;
                    }
                });
                refresh.run();
            });
            View[] chatControls = new View[chats.length];
            for (int j = 0; j < chats.length; j++) {
                final int chatIndex = j;
                chatControls[j] = inlineToggle(content, tr(chats[j]), (preset.mask[j] & media) != 0,
                        () -> {
                            editNetworkPreset(network, p -> p.mask[chatIndex] ^= media);
                            refresh.run();
                        });
            }
            OriGramSettingsCapsules.compactRow(content, chatControls[0], chatControls[1]);
            OriGramSettingsCapsules.compactRow(content, chatControls[2], chatControls[3]);
            if (media != DownloadController.AUTODOWNLOAD_TYPE_PHOTO) {
                final int index = DownloadController.typeToIndex(media);
                final boolean video = media == DownloadController.AUTODOWNLOAD_TYPE_VIDEO;
                if (!allOff) addSizeControl(content, tr(video ? R.string.AutoDownloadMaxVideoSize : R.string.AutoDownloadMaxFileSize),
                        preset.sizes[index], 2L * 1024 * 1024 * 1024 - 1, true,
                        value -> {
                            editNetworkPreset(network, p -> p.sizes[index] = value);
                            content.post(() -> { if (content.isAttachedToWindow()) refresh.run(); });
                        });
                // Music preloading is independent of the file auto-download mask.
                if (!video || !allOff) inlineToggle(content, tr(video ? R.string.AutoDownloadPreloadVideo : R.string.AutoDownloadPreloadMusic),
                        video ? preset.preloadVideo : preset.preloadMusic, () -> {
                            editNetworkPreset(network, p -> {
                                if (video) p.preloadVideo = !p.preloadVideo; else p.preloadMusic = !p.preloadMusic;
                            });
                            refresh.run();
                        });
            }
            mediaRows[i] = new View[content.getChildCount() - firstDetail];
            for (int j = 0; j < mediaRows[i].length; j++) {
                mediaRows[i][j] = content.getChildAt(firstDetail + j);
            }
        }
        inlineToggle(content, tr(R.string.AutoDownloadStories), preset.preloadStories, () -> {
            editNetworkPreset(network, p -> p.preloadStories = !p.preloadStories);
            refresh.run();
        });
        OriGramSettingsCapsules.Group mediaGroup = groupPanelRows(content, mediaStart);
        for (int i = 0; i < types.length; i++) {
            final int media = types[i];
            sections[i] = OriGramSettingsCapsules.dependentRows(mediaGroup, expandButtons[i], false, mediaRows[i]);
            sections[i].setExpanded(mediaPage[0] == media, false);
            expandButtons[i].setOnClickListener(v -> {
                mediaPage[0] = mediaPage[0] == media ? -1 : media;
                // Keep the original controls alive. The shared dependency drives
                // height and opacity while the chevron follows the same timing.
                for (int j = 0; j < types.length; j++) {
                    boolean opened = mediaPage[0] == types[j];
                    expandButtons[j].setExpanded(opened);
                    sections[j].setExpanded(opened, true);
                }
            });
        }
    }

    // Keep an existing exact limit selectable as well as sensible common sizes.
    private void addSizeControl(LinearLayout parent, String title, long current, long max, boolean panel,
                                java.util.function.LongConsumer change) {
        long mb = 1024L * 1024L;
        java.util.TreeSet<Long> values = new java.util.TreeSet<>();
        for (long value : new long[]{mb / 2, mb, 2 * mb, 3 * mb, 5 * mb, 10 * mb, 15 * mb, 20 * mb, 30 * mb,
                50 * mb, 75 * mb, 100 * mb, 150 * mb, 200 * mb, 300 * mb, 500 * mb, 750 * mb, 1024 * mb, 1536 * mb, 2048 * mb, 3072 * mb, max}) {
            if (value <= max) values.add(value);
        }
        long selected = Math.max(mb / 2, Math.min(max, current < 0 ? max : current));
        values.add(selected);
        ArrayList<Long> sizes = new ArrayList<>(values);
        org.telegram.ui.Components.OriGramCapsuleSlider slider = new org.telegram.ui.Components.OriGramCapsuleSlider(
                parent.getContext(), getResourceProvider(), title,
                i -> AndroidUtilities.formatFileSize(sizes.get(i), true, false),
                i -> change.accept(sizes.get(i)), false, panel);
        slider.setState(0, sizes.size() - 1, sizes.indexOf(selected));
        addInlineControl(parent, slider);
    }

    private void showGallerySettingsPanel(int flag) {
        Context context = getParentActivity();
        if (context == null) return;
        org.telegram.ui.ActionBar.BottomSheet.Builder builder = new org.telegram.ui.ActionBar.BottomSheet.Builder(context, false, getResourceProvider());
        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(16));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        builder.setCustomView(scroll);
        org.telegram.ui.ActionBar.BottomSheet sheet = createDataPanel(builder);
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setOriGramModalHostRequested(true);
        populateGalleryPanel(content, flag, sheet);
        showDialog(sheet);
    }

    private void populateGalleryPanel(LinearLayout content, int flag, org.telegram.ui.ActionBar.BottomSheet sheet) {
        content.removeAllViews();
        addDataPanelTitle(content, flag == SharedConfig.SAVE_TO_GALLERY_FLAG_PEER ? R.string.SaveToGalleryPrivate
                : flag == SharedConfig.SAVE_TO_GALLERY_FLAG_GROUP ? R.string.SaveToGalleryGroups : R.string.SaveToGalleryChannels);
        SaveToGallerySettingsHelper.Settings settings = SaveToGallerySettingsHelper.getSettings(flag);
        final OriGramToggleButton[] mediaToggles = new OriGramToggleButton[2];
        final OriGramSettingsCapsules.Dependency[] videoDetails = new OriGramSettingsCapsules.Dependency[1];
        mediaToggles[0] = inlineToggle(content, tr(R.string.SaveToGalleryPhotos), settings.savePhoto, () -> {
            settings.savePhoto = !settings.savePhoto;
            SaveToGallerySettingsHelper.saveSettings(flag);
            mediaToggles[0].setChecked(settings.savePhoto);
            rebindAll();
        });
        mediaToggles[1] = inlineToggle(content, tr(R.string.SaveToGalleryVideos), settings.saveVideo, () -> {
            settings.saveVideo = !settings.saveVideo;
            SaveToGallerySettingsHelper.saveSettings(flag);
            mediaToggles[1].setChecked(settings.saveVideo);
            if (videoDetails[0] != null) videoDetails[0].setExpanded(settings.saveVideo, true);
            rebindAll();
        });
        OriGramSettingsCapsules.compactRow(content, mediaToggles[0], mediaToggles[1]);
        View mediaRow = content.getChildAt(1);
        addSizeControl(content, tr(R.string.MaxVideoSize), settings.limitVideo,
                SaveToGallerySettingsHelper.MAX_VIDEO_LIMIT, true, value -> {
                    settings.limitVideo = value;
                    SaveToGallerySettingsHelper.saveSettings(flag);
                    rebindAll();
                });
        View sizeControl = content.getChildAt(content.getChildCount() - 1);
        // Keep the original controls alive when changing a media type.
        OriGramSettingsCapsules.Group mediaGroup = groupPanelRows(content, 1);
        videoDetails[0] = OriGramSettingsCapsules.dependentRows(mediaGroup, mediaRow, false, sizeControl);
        videoDetails[0].setExpanded(settings.saveVideo, false);
        int exceptionsStart = content.getChildCount();
        inlineAction(content, tr(R.string.AddException), OriGramActionButton.Kind.PANEL, () -> {
            sheet.dismiss();
            Bundle args = new Bundle();
            args.putBoolean("onlySelect", true);
            args.putBoolean("checkCanWrite", false);
            args.putBoolean("allowGlobalSearch", false);
            args.putInt("dialogsType", flag == SharedConfig.SAVE_TO_GALLERY_FLAG_GROUP ? DialogsActivity.DIALOGS_TYPE_GROUPS_ONLY
                    : flag == SharedConfig.SAVE_TO_GALLERY_FLAG_CHANNELS ? DialogsActivity.DIALOGS_TYPE_CHANNELS_ONLY : DialogsActivity.DIALOGS_TYPE_USERS_ONLY);
            DialogsActivity picker = new DialogsActivity(args);
            picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
                Bundle edit = new Bundle();
                edit.putInt("type", flag);
                edit.putLong("dialog_id", dids.get(0).dialogId);
                presentFragment(new SaveToGallerySettingsActivity(edit), true);
                return true;
            });
            presentFragment(picker);
        });
        android.util.LongSparseArray<SaveToGallerySettingsHelper.DialogException> exceptions = getUserConfig().getSaveGalleryExceptions(flag);
        for (int i = 0; i < exceptions.size(); i++) {
            SaveToGallerySettingsHelper.DialogException exception = exceptions.valueAt(i);
            org.telegram.tgnet.TLObject peer = getMessagesController().getUserOrChat(exception.dialogId);
            String name = peer instanceof TLGen_User ? (((TLGen_User) peer).self ? tr(R.string.SavedMessages)
                    : org.telegram.messenger.ContactsController.formatName(((TLGen_User) peer).first_name, ((TLGen_User) peer).last_name))
                    : peer instanceof TLGen_Chat ? ((TLGen_Chat) peer).title : Long.toString(exception.dialogId);
            OriGramActionButton row = new OriGramActionButton(content.getContext(), getResourceProvider(), OriGramActionButton.Kind.PAGE,
                    dataLabel(name, exception.createDescription(currentAccount)));
            row.setOnClickListener(v -> {
                sheet.dismiss();
                Bundle edit = new Bundle();
                edit.putInt("type", flag);
                edit.putLong("dialog_id", exception.dialogId);
                presentFragment(new SaveToGallerySettingsActivity(edit));
            });
            row.setOnLongClickListener(v -> {
                exceptions.remove(exception.dialogId);
                getUserConfig().updateSaveGalleryExceptions(flag, exceptions);
                rebindAll();
                populateGalleryPanel(content, flag, sheet);
                return true;
            });
            addInlineControl(content, row);
        }
        if (exceptions.size() > 0) inlineAction(content, tr(R.string.NotificationsDeleteAllExceptionTitle), OriGramActionButton.Kind.DESTRUCTIVE, () -> {
            AlertDialog dialog = AlertsCreator.createSimpleAlert(getContext(), tr(R.string.NotificationsDeleteAllExceptionTitle),
                    tr(R.string.NotificationsDeleteAllExceptionAlert), tr(R.string.Delete), () -> {
                        exceptions.clear();
                        getUserConfig().updateSaveGalleryExceptions(flag, exceptions);
                        rebindAll();
                        populateGalleryPanel(content, flag, sheet);
                    }, null).create();
            dialog.show();
            dialog.redPositive();
        });
        groupPanelRows(content, exceptionsStart);
    }

    private static final int TYPE_CALL_DATA = 8;
    private static final int[] CALL_DATA_VALUES = {Instance.DATA_SAVING_NEVER, Instance.DATA_SAVING_ROAMING, Instance.DATA_SAVING_MOBILE, Instance.DATA_SAVING_ALWAYS};

    private class CallDataRow extends LinearLayout {
        final OriGramDropdown dropdown;
        CallDataRow(Context context) {
            super(context);
            setOrientation(VERTICAL);
            dropdown = new OriGramDropdown(context, getResourceProvider(), LocaleController.getString(R.string.VoipUseLessData),
                    new String[]{LocaleController.getString(R.string.UseLessDataNever), LocaleController.getString(R.string.UseLessDataOnRoaming),
                        LocaleController.getString(R.string.UseLessDataOnMobile), LocaleController.getString(R.string.UseLessDataAlways)},
                    i -> MessagesController.getGlobalMainSettings().getInt("VoipDataSaving", VoIPHelper.getDataSavingDefault()) == CALL_DATA_VALUES[i],
                    i -> MessagesController.getGlobalMainSettings().edit().putInt("VoipDataSaving", CALL_DATA_VALUES[i]).commit(), false, null);
            dropdown.setLabelIcon(R.drawable.msg2_call_earpiece);
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
        }
        void bind() {
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, true);
            dropdown.refresh();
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
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            boolean last = position + 1 >= rowCount || getItemViewType(position + 1) == 0;
            if (holder.itemView instanceof DataRow) ((DataRow) holder.itemView).begin(position, last);
            switch (holder.getItemViewType()) {
                case TYPE_CALL_DATA: {
                    ((CallDataRow) holder.itemView).bind();
                    break;
                }
                case 0: {
                    break;
                }
                case 6: {
                    DataRow textCell = (DataRow) holder.itemView;
                    if (position == storageUsageRow) {
                        if (storageUsageLoading || storageUsageSize < 0) {
                            textCell.setAction(LocaleController.getString(R.string.StorageUsage), LocaleController.getString(R.string.Loading));
                        } else {
                            textCell.setAction(LocaleController.getString(R.string.StorageUsage), AndroidUtilities.formatFileSize(Math.max(0L, storageUsageSize)));
                        }
                    } else if (position == dataUsageRow) {
                        StatsController statsController = StatsController.getInstance(currentAccount);
                        long size = (
                            statsController.getReceivedBytesCount(0, StatsController.TYPE_TOTAL) +
                            statsController.getReceivedBytesCount(1, StatsController.TYPE_TOTAL) +
                            statsController.getReceivedBytesCount(2, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(0, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(1, StatsController.TYPE_TOTAL) +
                            statsController.getSentBytesCount(2, StatsController.TYPE_TOTAL)
                        );
                        textCell.setAction(LocaleController.getString(R.string.NetworkUsage), AndroidUtilities.formatFileSize(size));
                    } else if (position == storageNumRow) {
                        String dir = storageDirs.get(0).getAbsolutePath();
                        if (!TextUtils.isEmpty(SharedConfig.storageCacheDir)) {
                            for (int a = 0, N = storageDirs.size(); a < N; a++) {
                                String path = storageDirs.get(a).getAbsolutePath();
                                if (path.startsWith(SharedConfig.storageCacheDir)) {
                                    dir = path;
                                    break;
                                }
                            }
                        }
                        final String value = dir == null || dir.contains("/storage/emulated/") ? LocaleController.getString(R.string.InternalStorage) : LocaleController.getString(R.string.SdCard);
                        textCell.setAction(LocaleController.getString(R.string.StoragePath), value);
                    }
                    break;
                }
                case 1: {
                    DataRow row = (DataRow) holder.itemView;
                    if (position == proxyRow) row.setAction(LocaleController.getString(R.string.ProxySettings), null);
                    else if (position == resetDownloadRow) row.setAction(LocaleController.getString(R.string.ResetAutomaticMediaDownload), null);
                    else if (position == clearDraftsRow) row.setAction(tr(R.string.OriGramDraftCleanupTitle), null);
                    break;
                }
                case 2: {
                    org.telegram.ui.Components.OriGramIllustratedHeading headerCell = (org.telegram.ui.Components.OriGramIllustratedHeading) holder.itemView;
                    headerCell.setIcon(position == usageSectionRow ? R.drawable.msg2_data
                            : position == mediaDownloadSectionRow ? R.drawable.msg_filled_storageusage
                            : position == saveToGallerySectionRow ? R.drawable.msg_camera
                            : position == proxySectionRow ? R.drawable.msg_link : 0);
                    if (position == mediaDownloadSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.AutomaticMediaDownload));
                    } else if (position == usageSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.DataUsage));
                    } else if (position == callsSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Calls));
                    } else if (position == proxySectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Proxy));
                    } else if (position == streamSectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.Streaming));
                    } else if (position == autoplayHeaderRow) {
                        headerCell.setText(LocaleController.getString(R.string.AutoplayMedia));
                    } else if (position == saveToGallerySectionRow) {
                        headerCell.setText(LocaleController.getString(R.string.SaveToGallerySettings));
                    }
                    break;
                }
                case 3: {
                    DataRow checkCell = (DataRow) holder.itemView;
                    if (position == enableStreamRow) {
                        checkCell.setToggle(tr(R.string.EnableStreaming), tr(R.string.OriGramStreamCompactHint), SharedConfig.streamMedia);
                    } else if (position == enableCacheStreamRow) {
                        //checkCell.setTextAndCheck(LocaleController.getString(R.string.CacheStreamFile), SharedConfig.saveStreamMedia, true);
                    } else if (position == enableMkvRow) {
                        checkCell.setTextAndCheck("(beta only) Show MKV as Video", SharedConfig.streamMkv, true);
                    } else if (position == enableAllStreamRow) {
                        checkCell.setTextAndCheck("(beta only) Stream All Videos", SharedConfig.streamAllVideo, false);
                    } else if (position == autoplayGifsRow) {
                        checkCell.setTextAndCheck(LocaleController.getString(R.string.AutoplayGIF), SharedConfig.isAutoplayGifs(), true);
                    } else if (position == autoplayVideoRow) {
                        checkCell.setTextAndCheck(LocaleController.getString(R.string.AutoplayVideo), SharedConfig.isAutoplayVideo(), false);
                    }
                    break;
                }
                case 5: {
                    DataRow checkCell = (DataRow) holder.itemView;

                    String text;
                    CharSequence description = null;
                    DownloadController.Preset preset = null;
                    boolean enabled, divider = true;
                    if (position == saveToGalleryPeerRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryPrivate);
                        description = SaveToGallerySettingsHelper.user.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.user.enabled();
                    } else if (position == saveToGalleryGroupsRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryGroups);
                        description = SaveToGallerySettingsHelper.groups.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.groups.enabled();
                    } else if (position == saveToGalleryChannelsRow) {
                        text = LocaleController.getString(R.string.SaveToGalleryChannels);
                        description = SaveToGallerySettingsHelper.channels.createDescription(currentAccount);
                        enabled = SaveToGallerySettingsHelper.channels.enabled();
                        divider = false;
                    } else if (position == mobileRow) {
                        text = LocaleController.getString(R.string.WhenUsingMobileData);
                        enabled = DownloadController.getInstance(currentAccount).mobilePreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentMobilePreset();
                    } else if (position == wifiRow) {
                        text = LocaleController.getString(R.string.WhenConnectedOnWiFi);
                        enabled = DownloadController.getInstance(currentAccount).wifiPreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentWiFiPreset();
                    } else {
                        text = LocaleController.getString(R.string.WhenRoaming);
                        enabled = DownloadController.getInstance(currentAccount).roamingPreset.enabled;
                        preset = DownloadController.getInstance(currentAccount).getCurrentRoamingPreset();
                        divider = resetDownloadRow >= 0;
                    }
                    if (preset != null) {
                        StringBuilder builder = new StringBuilder();
                        boolean photos = false;
                        boolean videos = false;
                        boolean files = false;
                        int count = 0;
                        for (int a = 0; a < preset.mask.length; a++) {
                            if (!photos && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_PHOTO) != 0) {
                                photos = true;
                                count++;
                            }
                            if (!videos && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_VIDEO) != 0) {
                                videos = true;
                                count++;
                            }
                            if (!files && (preset.mask[a] & DownloadController.AUTODOWNLOAD_TYPE_DOCUMENT) != 0) {
                                files = true;
                                count++;
                            }
                        }
                        if (enabled && count != 0) {
                            if (photos) {
                                builder.append(LocaleController.getString(R.string.AutoDownloadPhotosOn));
                            }
                            if (videos) {
                                if (builder.length() > 0) {
                                    builder.append(", ");
                                }
                                builder.append(LocaleController.getString(R.string.AutoDownloadVideosOn));
                                builder.append(String.format(" (%1$s)", AndroidUtilities.formatFileSize(preset.sizes[DownloadController.typeToIndex(DownloadController.AUTODOWNLOAD_TYPE_VIDEO)], true, false)));
                            }
                            if (files) {
                                if (builder.length() > 0) {
                                    builder.append(", ");
                                }
                                builder.append(LocaleController.getString(R.string.AutoDownloadFilesOn));
                                builder.append(String.format(" (%1$s)", AndroidUtilities.formatFileSize(preset.sizes[DownloadController.typeToIndex(DownloadController.AUTODOWNLOAD_TYPE_DOCUMENT)], true, false)));
                            }
                        } else {
                            builder.append(LocaleController.getString(R.string.NoMediaAutoDownload));
                        }
                        description = builder;
                    }
                    checkCell.setAction(text, description);
                    break;
                }
            }
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            int viewType = holder.getItemViewType();
            if (viewType == 3) {
                DataRow checkCell = (DataRow) holder.itemView;
                int position = holder.getAdapterPosition();
                if (position == enableCacheStreamRow) {
                    checkCell.setChecked(SharedConfig.saveStreamMedia);
                } else if (position == enableStreamRow) {
                    checkCell.setChecked(SharedConfig.streamMedia);
                } else if (position == enableAllStreamRow) {
                    checkCell.setChecked(SharedConfig.streamAllVideo);
                } else if (position == enableMkvRow) {
                    checkCell.setChecked(SharedConfig.streamMkv);
                } else if (position == autoplayGifsRow) {
                    checkCell.setChecked(SharedConfig.isAutoplayGifs());
                } else if (position == autoplayVideoRow) {
                    checkCell.setChecked(SharedConfig.isAutoplayVideo());
                }
            }
        }

        public boolean isRowEnabled(int position) {
            return position == mobileRow || position == roamingRow || position == wifiRow || position == storageUsageRow || position == useLessDataForCallsRow || position == dataUsageRow || position == proxyRow || position == clearDraftsRow ||
                    position == enableCacheStreamRow || position == enableStreamRow || position == enableAllStreamRow || position == enableMkvRow || position == autoplayVideoRow || position == autoplayGifsRow ||
                    position == storageNumRow || position == saveToGalleryGroupsRow || position == saveToGalleryPeerRow || position == saveToGalleryChannelsRow || position == resetDownloadRow;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false; // Individual capsules own their touch and accessibility actions.
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case 0:
                    view = new View(mContext);
                    view.setTag(RecyclerListView.TAG_NOT_SECTION);
                    break;
                case 1:
                    view = new DataRow(mContext, viewType);
                    break;
                case 2:
                    view = new org.telegram.ui.Components.OriGramIllustratedHeading(mContext, getResourceProvider());
                    break;
                case 3:
                    view = new DataRow(mContext, viewType);
                    break;
                case 5:
                    view = new DataRow(mContext, viewType);
                    break;
                case TYPE_CALL_DATA:
                    view = new CallDataRow(mContext);
                    break;
                case 6:
                default:
                    view = new DataRow(mContext, viewType);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(-1, viewType == 0 ? AndroidUtilities.dp(8) : -2));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == useLessDataForCallsRow) return TYPE_CALL_DATA;
            if (position == mediaDownloadSection2Row || position == usageSection2Row || position == callsSection2Row || position == proxySection2Row || position == autoplaySectionRow || position == clearDraftsSectionRow || position == saveToGalleryDividerRow) {
                return 0;
            } else if (position == mediaDownloadSectionRow || position == streamSectionRow || position == callsSectionRow || position == usageSectionRow || position == proxySectionRow || position == autoplayHeaderRow || position == saveToGallerySectionRow) {
                return 2;
            } else if (position == enableCacheStreamRow || position == enableStreamRow || position == enableAllStreamRow || position == enableMkvRow || position == autoplayGifsRow || position == autoplayVideoRow) {
                return 3;
            } else if (position == mobileRow || position == wifiRow || position == roamingRow || position == saveToGalleryGroupsRow || position == saveToGalleryPeerRow || position == saveToGalleryChannelsRow) {
                return 5;
            } else if (position == storageUsageRow || position == dataUsageRow || position == storageNumRow) {
                return 6;
            } else {
                return 1;
            }
        }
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
        keys.add(Theme.key_windowBackgroundWhiteGrayText4);
        keys.add(Theme.key_windowBackgroundWhiteGrayText2);
        keys.add(Theme.key_windowBackgroundWhiteBlackText);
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
