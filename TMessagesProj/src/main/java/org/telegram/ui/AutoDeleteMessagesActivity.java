package org.telegram.ui;

import android.content.Context;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.RadioCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;
import org.telegram.ui.Components.StickerImageView;

import java.util.ArrayList;

public class AutoDeleteMessagesActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {

    private final static int ONE_DAY = 60 * 24;
    private final static int ONE_WEEK = 60 * 24 * 7;
    private final static int ONE_MONTH = 60 * 24 * 31;

    /** Compact entry from Privacy settings; the standalone route remains available to other callers. */
    public static void showPanel(BaseFragment owner) {
        if (owner == null || owner.isFinished || owner.getParentActivity() == null) return;
        final Context context = owner.getParentActivity();
        final Theme.ResourcesProvider provider = owner.getResourceProvider();
        final int current = owner.getUserConfig().getGlobalTTl();
        if (current < 0) return;

        // Same supported periods as Telegram's custom auto-delete picker.
        final java.util.TreeSet<Integer> periods = new java.util.TreeSet<>();
        periods.add(0);
        for (int day = 1; day <= 7; day++) periods.add(day * ONE_DAY);
        periods.add(2 * ONE_WEEK);
        periods.add(3 * ONE_WEEK);
        for (int month = 1; month <= 6; month++) periods.add(month * ONE_MONTH);
        periods.add(365 * ONE_DAY);
        periods.add(current);
        final Integer[] values = periods.toArray(new Integer[0]);
        final String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] == 0 ? LocaleController.getString(R.string.ShortMessageLifetimeForever)
                    : LocaleController.formatTTLString(values[i] * 60);
        }
        final org.telegram.ui.ActionBar.BottomSheet sheet = new org.telegram.ui.ActionBar.BottomSheet(context, false, provider);
        final org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView scroll =
                new org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(4), AndroidUtilities.dp(12), AndroidUtilities.dp(8));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        org.telegram.ui.Components.OriGramSettingsCapsules.FloatingSheetHeader header =
                new org.telegram.ui.Components.OriGramSettingsCapsules.FloatingSheetHeader(
                        scroll, provider, LocaleController.getString(R.string.AutoDeleteMessages));

        final org.telegram.ui.Components.OriGramDropdown[] timer = new org.telegram.ui.Components.OriGramDropdown[1];
        timer[0] = new org.telegram.ui.Components.OriGramDropdown(context, provider,
                LocaleController.getString(R.string.MessageLifetime), labels,
                i -> values[i] == owner.getUserConfig().getGlobalTTl(), i -> {
            int period = values[i];
            int previous = owner.getUserConfig().getGlobalTTl();
            if (previous < 0 || previous == period) return;
            Runnable save = () -> {
                if (owner.isFinished) return;
                saveGlobalTimer(owner, period);
                timer[0].refresh();
            };
            if (previous == 0 && period > 0) {
                new AlertDialog.Builder(context, provider)
                        .setTitle(LocaleController.getString(R.string.MessageLifetime))
                        .setMessage(LocaleController.formatString("AutoDeleteConfirmMessage", R.string.AutoDeleteConfirmMessage,
                                LocaleController.formatTTLString(period * 60)))
                        .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                        .setPositiveButton(LocaleController.getString(R.string.Enable), (dialog, which) -> save.run())
                        .show();
            } else {
                save.run();
            }
        }, false, sheet);
        timer[0].setLabelIcon(R.drawable.msg2_autodelete);
        content.addView(timer[0], new LinearLayout.LayoutParams(-1, -2));

        final Runnable[] afterClose = new Runnable[1];
        org.telegram.ui.Components.OriGramActionButton apply = new org.telegram.ui.Components.OriGramActionButton(
                context, provider, org.telegram.ui.Components.OriGramActionButton.Kind.PAGE,
                org.telegram.messenger.OriGramSettingsStrings.ogText("auto_delete_apply_existing"));
        apply.setOnClickListener(v -> {
            final int period = owner.getUserConfig().getGlobalTTl();
            if (period < 0) return;
            afterClose[0] = () -> {
                if (owner.isFinished) return;
                UsersSelectActivity picker = new UsersSelectActivity(UsersSelectActivity.TYPE_AUTO_DELETE_EXISTING_CHATS);
                picker.setCurrentAccount(owner.getCurrentAccount());
                picker.setTtlPeriod(period);
                picker.setDelegate((ids, flags) -> AndroidUtilities.runOnUIThread(() -> {
                    if (ids.isEmpty()) return;
                    for (int i = 0; i < ids.size(); i++) owner.getMessagesController().setDialogHistoryTTL(ids.get(i), period * 60);
                    if (period > 0) {
                        BulletinFactory.of(owner).createSimpleBulletin(R.raw.fire_on,
                                AndroidUtilities.replaceTags(LocaleController.formatString("AutodeleteTimerEnabledForChats",
                                        R.string.AutodeleteTimerEnabledForChats, LocaleController.formatTTLString(period * 60),
                                        LocaleController.formatPluralString("Chats", ids.size(), ids.size())))).show();
                    } else {
                        BulletinFactory.of(owner).createSimpleBulletin(R.raw.fire_off,
                                LocaleController.formatString("AutodeleteTimerDisabledForChats",
                                        R.string.AutodeleteTimerDisabledForChats,
                                        LocaleController.formatPluralString("Chats", ids.size(), ids.size()))).show();
                    }
                }, 100));
                owner.presentFragment(picker);
            };
            sheet.dismiss();
        });
        content.addView(apply, new LinearLayout.LayoutParams(-1, -2));
        org.telegram.ui.Components.OriGramSettingsCapsules.wrap(content, provider, null, timer[0], apply);
        android.widget.TextView info = new android.widget.TextView(context);
        info.setText(org.telegram.messenger.OriGramSettingsStrings.ogText("auto_delete_global_hint"));
        info.setTextSize(13);
        info.setGravity(Gravity.CENTER);
        info.setTextColor(org.telegram.ui.Components.OriGramSettingsCapsules.secondaryTextColor(provider));
        info.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(4), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        content.addView(info, new LinearLayout.LayoutParams(-1, -2));
        org.telegram.ui.Components.OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        header.install(sheet);
        sheet.setAllowNestedScroll(true);
        owner.showDialog(sheet, dialog -> {
            Runnable next = afterClose[0];
            afterClose[0] = null;
            if (next != null) AndroidUtilities.runOnUIThread(next);
        });
    }

    private static void saveGlobalTimer(BaseFragment owner, int period) {
        if (owner.getUserConfig().getGlobalTTl() == period) return;
        TLMethod_messages_setDefaultHistoryTTL request = new TLMethod_messages_setDefaultHistoryTTL();
        request.period = period * 60;
        owner.getConnectionsManager().sendRequest(request, (response, error) -> {});
        owner.getUserConfig().setGlobalTtl(period);
        owner.getNotificationCenter().postNotificationName(NotificationCenter.didUpdateGlobalAutoDeleteTimer);
    }

    RadioCellInternal offCell;
    RadioCellInternal afterOneDay;
    RadioCellInternal afterOneWeek;
    RadioCellInternal afterOneMonth;
    RadioCellInternal customTimeButton;
    LinearLayout checkBoxContainer;

    ArrayList<RadioCellInternal> arrayList = new ArrayList<>();

    public int startFromTtl = 0;

    @Override
    public boolean onFragmentCreate() {
        startFromTtl = getUserConfig().getGlobalTTl();
        if (startFromTtl < 0) {
            startFromTtl = 0;
        }
        getUserConfig().loadGlobalTTl();
        getNotificationCenter().addWeakObserver(this, NotificationCenter.didUpdateGlobalAutoDeleteTimer);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        getNotificationCenter().removeObserver(this, NotificationCenter.didUpdateGlobalAutoDeleteTimer);
    }

    private SectionsScrollView scrollView;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.AutoDeleteMessages));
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

        LinearLayout mainContainer = new SectionsScrollView.SectionsLinearLayout(getContext());
        scrollView = new SectionsScrollView(getContext(), mainContainer, resourceProvider);
        scrollView.setDrawBackground(true);
        scrollView.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        mainContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(mainContainer);
        frameLayout.addView(scrollView);

        FrameLayout stickerHeaderCell = new FrameLayout(context);
        StickerImageView backupImageView = new StickerImageView(context, currentAccount);
        backupImageView.setStickerNum(10);
        stickerHeaderCell.addView(backupImageView, LayoutHelper.createFrame(130, 130, Gravity.CENTER));
        stickerHeaderCell.setTag(RecyclerListView.TAG_NOT_SECTION);

        mainContainer.addView(stickerHeaderCell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 170));

        checkBoxContainer = new LinearLayout(getContext());
        checkBoxContainer.setOrientation(LinearLayout.VERTICAL);
        ThemeBind.backgroundColor(checkBoxContainer, Theme.key_windowBackgroundWhite);
        mainContainer.addView(checkBoxContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        HeaderCell headerCell = new HeaderCell(getContext());
        headerCell.setText(LocaleController.getString(R.string.MessageLifetime));
        checkBoxContainer.addView(headerCell);

        offCell = new RadioCellInternal(getContext());
        offCell.setText(LocaleController.getString(R.string.ShortMessageLifetimeForever), false, true);
        offCell.time = 0;
        checkBoxContainer.addView(offCell);

        afterOneDay = new RadioCellInternal(getContext());
        afterOneDay.setText(LocaleController.getString(R.string.AutoDeleteAfter1Day), false, true);
        afterOneDay.time = ONE_DAY;
        checkBoxContainer.addView(afterOneDay);

        afterOneWeek = new RadioCellInternal(getContext());
        afterOneWeek.setText(LocaleController.getString(R.string.AutoDeleteAfter1Week), false, true);
        afterOneWeek.time = ONE_WEEK;
        checkBoxContainer.addView(afterOneWeek);

        afterOneMonth = new RadioCellInternal(getContext());
        afterOneMonth.setText(LocaleController.getString(R.string.AutoDeleteAfter1Month), false, true);
        afterOneMonth.time = ONE_MONTH;
        checkBoxContainer.addView(afterOneMonth);

        customTimeButton = new RadioCellInternal(getContext());
        customTimeButton.setText(LocaleController.getString(R.string.SetCustomTime), false, false);
        customTimeButton.hideRadioButton();
        checkBoxContainer.addView(customTimeButton);

        arrayList.add(offCell);
        arrayList.add(afterOneDay);
        arrayList.add(afterOneWeek);
        arrayList.add(afterOneMonth);
        arrayList.add(customTimeButton);

        updateItems();

        TextInfoPrivacyCell textInfoPrivacyCell = new TextInfoPrivacyCell(context, 12, resourceProvider);
        CharSequence infoText = AndroidUtilities.replaceSingleTag(LocaleController.getString(R.string.GlobalAutoDeleteInfo), new Runnable() {
            @Override
            public void run() {
                UsersSelectActivity usersSelectActivity = new UsersSelectActivity(UsersSelectActivity.TYPE_AUTO_DELETE_EXISTING_CHATS);
                usersSelectActivity.setTtlPeriod(getSelectedTime());
                usersSelectActivity.setDelegate((ids, flags) -> {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!ids.isEmpty()) {
                            for (int i = 0; i < ids.size(); i++) {
                                getMessagesController().setDialogHistoryTTL(ids.get(i), getSelectedTime() * 60);
                            }
                            if (getSelectedTime() > 0) {
                                BulletinFactory.of(AutoDeleteMessagesActivity.this).createSimpleBulletin(R.raw.fire_on, AndroidUtilities.replaceTags(LocaleController.formatString("AutodeleteTimerEnabledForChats", R.string.AutodeleteTimerEnabledForChats,
                                        LocaleController.formatTTLString(getSelectedTime() * 60),
                                        LocaleController.formatPluralString("Chats", ids.size(), ids.size())
                                ))).show();
                            } else {
                                BulletinFactory.of(AutoDeleteMessagesActivity.this).createSimpleBulletin(R.raw.fire_off, LocaleController.formatString("AutodeleteTimerDisabledForChats", R.string.AutodeleteTimerDisabledForChats,
                                        LocaleController.formatPluralString("Chats", ids.size(), ids.size())
                                )).show();
                            }
                        }
                    }, 100);


                });
                presentFragment(usersSelectActivity);
            }
        });
        textInfoPrivacyCell.setText(infoText);
        mainContainer.addView(textInfoPrivacyCell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        selectDate(startFromTtl, false);
        return fragmentView;
    }

    private void updateItems() {
        for (int i = 0; i < arrayList.size(); i++) {
            ThemeBind.selectorBackground(arrayList.get(i), Theme.createSelectorWithBackgroundDrawable(Theme.getColor(Theme.key_windowBackgroundWhite), Theme.getColor(Theme.key_listSelector)), ThemeBind.of(Theme.key_windowBackgroundWhite), ThemeBind.of(Theme.key_listSelector));
            arrayList.get(i).setOnClickListener(v -> {
                if (v == customTimeButton) {
                    AlertsCreator.createAutoDeleteDatePickerDialog(getContext(), 1, null, new AlertsCreator.ScheduleDatePickerDelegate() {
                        @Override
                        public void didSelectDate(boolean notify, int scheduleDate, int scheduleRepeatPeriod) {
                            AndroidUtilities.runOnUIThread(() -> {
                                selectDate(scheduleDate, true);
                            }, 50);

                        }
                    });
                } else {
                    int time = ((RadioCellInternal)v).time;
                    int selctedTime = getSelectedTime();
                    if (selctedTime == 0 && time > 0) {
                        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                        builder.setTitle(LocaleController.getString(R.string.MessageLifetime));
                        builder.setMessage(LocaleController.formatString("AutoDeleteConfirmMessage", R.string.AutoDeleteConfirmMessage, LocaleController.formatTTLString(time * 60)));
                        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), (dialog, which) -> {
                            dialog.dismiss();
                        });
                        builder.setPositiveButton(LocaleController.getString(R.string.Enable), (dialog, which) -> {
                            dialog.dismiss();
                            selectRadioButton(v, true);
                        });
                        builder.show();
                    } else {
                        selectRadioButton(v, true);
                    }
                }
            });
        }
    }

    private int getSelectedTime() {
        for (int i = 0; i < arrayList.size(); i++) {
            if (arrayList.get(i).isChecked()) {
                return arrayList.get(i).time;
            }
        }
        return startFromTtl;
    }

    private void selectDate(int scheduleDate, boolean showBulletin) {
        TransitionSet transition = new TransitionSet();
        ChangeBounds changeBounds = new ChangeBounds();
        changeBounds.setDuration(150);
        Fade in = new Fade(Fade.IN);
        in.setDuration(150);
        transition
                .addTransition(new Fade(Fade.OUT).setDuration(150))
                .addTransition(changeBounds)
                .addTransition(in);
        transition.setOrdering(TransitionSet.ORDERING_TOGETHER);
        transition.setInterpolator(CubicBezierInterpolator.DEFAULT);
        TransitionManager.beginDelayedTransition(checkBoxContainer, transition);

        for (int i = 0; i < arrayList.size(); i++) {
            if (arrayList.get(i).time == scheduleDate) {
                selectRadioButton(arrayList.get(i), showBulletin);
                return;
            }
        }

        for (int i = 0; i < arrayList.size(); i++) {
            if (arrayList.get(i).custom) {
                checkBoxContainer.removeView(arrayList.get(i));
                arrayList.remove(i);
                i--;
            }
        }

        int position = arrayList.size();
        for (int i = 0; i < arrayList.size(); i++) {
            if (scheduleDate < arrayList.get(i).time) {
                position = i + 1;
                break;
            }
        }
        RadioCellInternal customTimeButton = new RadioCellInternal(getContext());
        customTimeButton.custom = true;
        customTimeButton.time = scheduleDate;

        customTimeButton.setText(LocaleController.formatString("AutoDeleteAfterShort", R.string.AutoDeleteAfterShort, LocaleController.formatTTLString(scheduleDate * 60)), false, true);
        arrayList.add(position, customTimeButton);
        checkBoxContainer.addView(customTimeButton, position);
        updateItems();
        selectRadioButton(customTimeButton, showBulletin);
    }

    private void selectRadioButton(View v, boolean showBulletin) {
        for (int i = 0; i < arrayList.size(); i++) {
            if (arrayList.get(i) == v) {
                arrayList.get(i).setChecked(true, fragmentBeginToShow);
            } else {
                arrayList.get(i).setChecked(false, fragmentBeginToShow);
            }
        }
        if (showBulletin) {
            int time = ((RadioCellInternal) v).time;
            if (time > 0) {
                String text = LocaleController.formatString("AutoDeleteGlobalTimerEnabled", R.string.AutoDeleteGlobalTimerEnabled, LocaleController.formatTTLString(time * 60));
                BulletinFactory.of(this).createSimpleBulletin(R.raw.fire_on, AndroidUtilities.replaceTags(text)).show();
            } else {
//                String text = LocaleController.formatString("AutoDeleteGlobalTimerDisabled", R.string.AutoDeleteGlobalTimerDisabled);
//                BulletinFactory.of(this).createSimpleBulletin(R.raw.fire_off, text).show();
            }
        }
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Nullable
    @Override
    protected SectionsScrollView getScrollViewForSimpleGlass() {
        return scrollView;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
//        int newTTl = getUserConfig().getGlobalTTl();
//        if (newTTl != startFromTtl) {
//            startFromTtl = newTTl;
//            selectDate(startFromTtl, false);
//        }
    }

    private class RadioCellInternal extends RadioCell {

        boolean custom;
        int time;

        public RadioCellInternal(Context context) {
            super(context);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        for (int i = 0; i < arrayList.size(); i++) {
            if (arrayList.get(i).isChecked()) {
                if (arrayList.get(i).time != startFromTtl) {
                    startFromTtl = arrayList.get(i).time;
                    saveGlobalTimer(this, startFromTtl);
                }
                break;
            }
        }
    }
}
