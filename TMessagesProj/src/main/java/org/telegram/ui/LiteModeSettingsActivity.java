package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.DynamicDrawableSpan;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.OriGramBackgroundDownloadService;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.BatteryDrawable;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CheckBox2;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.IntSeekBarAccessibilityDelegate;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramCapsuleSlider;
import org.telegram.ui.Components.OriGramPressMotion;
import org.telegram.ui.Components.ListView.AdapterWithDiffUtils;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SeekBarAccessibilityDelegate;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.Components.Switch;
import org.telegram.ui.Components.ThanosEffect;
import org.telegram.utils.glass.BaseFragmentSimpleGlass;
import org.telegram.utils.glass.GlassEngine;

import java.util.ArrayList;

public class LiteModeSettingsActivity extends BaseFragment {

    FrameLayout contentView;

    RecyclerListView listView;
    LinearLayoutManager layoutManager;
    Adapter adapter;

    Bulletin restrictBulletin;

    private int FLAGS_CHAT;
    private int requestedGroupFlags;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.PowerUsage));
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

        contentView = new FrameLayout(context);

        listView = new RecyclerListView(context);
        listView.setVerticalScrollBarEnabled(false);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context));
        listView.setAdapter(adapter = new Adapter());
        OriGramSettingsCapsules.install(listView, getResourceProvider(), type -> type != VIEW_TYPE_GAP);
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setDurations(350);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));


        fragmentView = contentView;
        FLAGS_CHAT = AndroidUtilities.isTablet() ? (LiteMode.FLAGS_CHAT & ~LiteMode.FLAG_CHAT_FORUM_TWOCOLUMN) : LiteMode.FLAGS_CHAT;

        updateItems();

        return fragmentView;
    }

    private void toggleItem(Item item) {
        if (item == null) return;
        if (item.viewType == VIEW_TYPE_SWITCH) {
            if (isRestricted()) return;
            LiteMode.toggleFlag(item.flags, !LiteMode.isEnabledSetting(item.flags));
        } else if (item.type == SWITCH_TYPE_SMOOTH_TRANSITIONS) {
            SharedPreferences preferences = MessagesController.getGlobalMainSettings();
            boolean enabled = !preferences.getBoolean("view_animations", true);
            SharedConfig.setAnimationsEnabled(enabled);
            preferences.edit().putBoolean("view_animations", enabled).commit();
        } else if (item.type == SWITCH_TYPE_BACKGROUND_DOWNLOADS) {
            OriGramBackgroundDownloadService.setEnabled(!OriGramBackgroundDownloadService.isEnabled());
        }
        updateValues();
        GlassEngine.getCurrentGlassSettings();
    }

    private boolean isRestricted() {
        if (!LiteMode.isPowerSaverApplied()) return false;
        restrictBulletin = BulletinFactory.of(this).createSimpleBulletin(
                new BatteryDrawable(.1f, Color.WHITE, Theme.getColor(Theme.key_dialogSwipeRemove), 1.3f),
                LocaleController.getString(R.string.LiteBatteryRestricted)).show();
        return true;
    }

    private void toggleChoice(int flag) {
        if (isRestricted()) return;
        LiteMode.toggleFlag(flag, !LiteMode.isEnabled(flag));
        updateValues();
        GlassEngine.getCurrentGlassSettings();
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        LiteMode.addOnPowerSaverAppliedListener(onPowerAppliedChange);
        if (requestedGroupFlags != 0) {
            int flags = requestedGroupFlags;
            requestedGroupFlags = 0;
            scrollToFlags(flags);
        }
    }

    @Override
    public void onBecomeFullyHidden() {
        super.onBecomeFullyHidden();
        LiteMode.removeOnPowerSaverAppliedListener(onPowerAppliedChange);
    }

    private Utilities.Callback<Boolean> onPowerAppliedChange = applied -> {
        org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay overlay = getSimpleMenuOverlay();
        if (overlay != null && overlay.isOpened()) overlay.close(false);
        updateValues();
    };

    /** Settings search previously expanded inline rows; now highlight their group. */
    public void setExpanded(int flags, boolean expand) {
        requestedGroupFlags = expand ? flags : 0;
    }

    public void scrollToType(int type) {
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            if (item.type == type) {
                highlightRow(i);
                break;
            }
        }
    }

    public void scrollToFlags(int flags) {
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            if (item.matchesFlags(flags)) {
                requestedGroupFlags = 0;
                highlightRow(i);
                break;
            }
        }
    }

    private void highlightRow(int index) {
        RecyclerListView.IntReturnCallback callback = () -> {
            layoutManager.scrollToPositionWithOffset(index, AndroidUtilities.dp(60));
            return index;
        };
        listView.highlightRow(callback);
    }

    private ArrayList<Item> oldItems = new ArrayList<>();
    private ArrayList<Item> items = new ArrayList<>();

    private void updateItems() {
        oldItems.clear();
        oldItems.addAll(items);

        items.clear();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            items.add(Item.asSlider());
            items.add(Item.asInfo(
                LiteMode.getPowerSaverLevel() <= 0 ?
                    LocaleController.getString(R.string.LiteBatteryInfoDisabled) :
                LiteMode.getPowerSaverLevel() >= 100 ?
                    LocaleController.getString(R.string.LiteBatteryInfoEnabled) :
                    LocaleController.formatString(R.string.LiteBatteryInfoBelow, String.format("%d%%", LiteMode.getPowerSaverLevel()))
            ));
            items.add(Item.asGap());
        }

        items.add(Item.asHeader(LocaleController.getString(R.string.LiteOptionsTitle)));
        items.add(Item.asGroup(R.drawable.msg2_sticker, LocaleController.getString(R.string.LiteOptionsStickers),
                LiteMode.FLAGS_ANIMATED_STICKERS,
                new Choice(R.string.LiteOptionsAutoplayKeyboard, LiteMode.FLAG_ANIMATED_STICKERS_KEYBOARD, R.drawable.input_smile),
                new Choice(R.string.LiteOptionsAutoplayChat, LiteMode.FLAG_ANIMATED_STICKERS_CHAT, R.drawable.msg_message)));
        items.add(Item.asGroup(R.drawable.msg2_smile_status, LocaleController.getString(R.string.LiteOptionsEmoji),
                LiteMode.FLAGS_ANIMATED_EMOJI,
                new Choice(R.string.LiteOptionsAutoplayKeyboard, LiteMode.FLAG_ANIMATED_EMOJI_KEYBOARD, R.drawable.input_smile),
                new Choice(R.string.LiteOptionsAutoplayReactions, LiteMode.FLAG_ANIMATED_EMOJI_REACTIONS, R.drawable.msg_reactions),
                new Choice(R.string.LiteOptionsAutoplayChat, LiteMode.FLAG_ANIMATED_EMOJI_CHAT, R.drawable.msg_message)));

        ArrayList<Choice> chatChoices = new ArrayList<>();
        chatChoices.add(new Choice(R.string.LiteOptionsBackground, LiteMode.FLAG_CHAT_BACKGROUND, R.drawable.msg_background));
        if (!AndroidUtilities.isTablet()) {
            chatChoices.add(new Choice(R.string.LiteOptionsTopics, LiteMode.FLAG_CHAT_FORUM_TWOCOLUMN, R.drawable.msg_topics));
        }
        chatChoices.add(new Choice(R.string.LiteOptionsSpoiler, LiteMode.FLAG_CHAT_SPOILER, R.drawable.msg_disable));
        if (SharedConfig.canBlurChat()) {
            chatChoices.add(new Choice(R.string.LiteOptionsBlur2, LiteMode.FLAG_CHAT_BLUR, R.drawable.msg_colors));
        }
        if (Build.VERSION.SDK_INT >= 33 && (SharedConfig.getDevicePerformanceClass() >= SharedConfig.PERFORMANCE_CLASS_AVERAGE || BuildVars.DEBUG_PRIVATE_VERSION)) {
            chatChoices.add(new Choice(R.string.LiteOptionsLiquidGlass, LiteMode.FLAG_LIQUID_GLASS, R.drawable.msg_theme));
        }
        chatChoices.add(new Choice(R.string.LiteOptionsScale, LiteMode.FLAG_CHAT_SCALE, R.drawable.media_crop));
        if (ThanosEffect.supports()) {
            chatChoices.add(new Choice(R.string.LiteOptionsThanos, LiteMode.FLAG_CHAT_THANOS, R.drawable.msg_delete));
        }
        items.add(Item.asGroup(R.drawable.msg2_ask_question, LocaleController.getString(R.string.LiteOptionsChat),
                FLAGS_CHAT, chatChoices.toArray(new Choice[0])));
        items.add(Item.asPair(
                Item.asSwitch(R.drawable.msg2_videocall, LocaleController.getString(R.string.LiteOptionsAutoplayVideo), LiteMode.FLAG_AUTOPLAY_VIDEOS),
                Item.asSwitch(R.drawable.msg2_gif, LocaleController.getString(R.string.LiteOptionsAutoplayGifs), LiteMode.FLAG_AUTOPLAY_GIFS)));
        items.add(Item.asPair(
                Item.asSwitch(R.drawable.msg2_call_earpiece, LocaleController.getString(R.string.LiteOptionsCalls), LiteMode.FLAG_CALLS_ANIMATIONS),
                Item.asSwitch(R.drawable.photo_star, LocaleController.getString(R.string.LiteOptionsParticles), LiteMode.FLAG_PARTICLES)));
        items.add(Item.asGap());
        items.add(Item.asHeader(LocaleController.getString(R.string.NotificationsOther)));
        items.add(Item.asIndependentSwitch(R.drawable.msg2_animations, org.telegram.messenger.OriGramSettingsStrings.ogText("smooth_section_transitions"), SWITCH_TYPE_SMOOTH_TRANSITIONS));
        items.add(Item.asIndependentSwitch(R.drawable.msg_download, LocaleController.getString(R.string.OriGramBackgroundDownloads), SWITCH_TYPE_BACKGROUND_DOWNLOADS));

        adapter.setItems(oldItems, items);
    }

    private void updateInfo() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return;
        }

        if (items.isEmpty()) {
            updateItems();
        } else if (items.size() >= 2) {
            items.set(1, Item.asInfo(
                LiteMode.getPowerSaverLevel() <= 0 ?
                    LocaleController.getString(R.string.LiteBatteryInfoDisabled) :
                LiteMode.getPowerSaverLevel() >= 100 ?
                    LocaleController.getString(R.string.LiteBatteryInfoEnabled) :
                    LocaleController.formatString(R.string.LiteBatteryInfoBelow, String.format("%d%%", LiteMode.getPowerSaverLevel()))
            ));
            adapter.notifyItemChanged(1);
        }
    }

    private void updateValues() {
        if (listView == null) {
            return;
        }
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            if (child == null) {
                continue;
            }
            int position = listView.getChildAdapterPosition(child);
            if (position < 0 || position >= items.size()) {
                continue;
            }
            Item item = items.get(position);
            if (item.viewType == VIEW_TYPE_SWITCH || item.viewType == VIEW_TYPE_SWITCH2) {
                ((SwitchCell) child).update(item);
            } else if (item.viewType == VIEW_TYPE_PAIR) {
                ((PairCell) child).refresh();
            } else if (item.viewType == VIEW_TYPE_GROUP) {
                ((GroupCell) child).refresh();
            } else if (item.viewType == VIEW_TYPE_SLIDER) {
                ((PowerSaverSlider) child).update();
            }
        }

        if (restrictBulletin != null && !LiteMode.isPowerSaverApplied()) {
            restrictBulletin.hide();
            restrictBulletin = null;
        }
    }

    private static final int VIEW_TYPE_HEADER = 0;
    private static final int VIEW_TYPE_SLIDER = 1;
    private static final int VIEW_TYPE_INFO = 2;
    private static final int VIEW_TYPE_SWITCH = 3;
    private static final int VIEW_TYPE_GROUP = 4;
    private static final int VIEW_TYPE_SWITCH2 = 5;
    private static final int VIEW_TYPE_GAP = 6;
    private static final int VIEW_TYPE_PAIR = 7;

    public static final int SWITCH_TYPE_SMOOTH_TRANSITIONS = 1;
    private static final int SWITCH_TYPE_BACKGROUND_DOWNLOADS = 2;

    private class Adapter extends AdapterWithDiffUtils {

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            final Context context = parent.getContext();
            View view = null;
            if (viewType == VIEW_TYPE_GAP) {
                view = new View(context);
                view.setTag(RecyclerListView.TAG_NOT_SECTION);
                view.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(8)));
            } else if (viewType == VIEW_TYPE_HEADER || viewType == VIEW_TYPE_INFO) {
                TextView text = new TextView(context);
                text.setGravity(Gravity.CENTER);
                text.setTextSize(viewType == VIEW_TYPE_HEADER ? 14 : 13);
                if (viewType == VIEW_TYPE_HEADER) text.setTypeface(AndroidUtilities.bold());
                ThemeBind.textColor(text, Theme.key_windowBackgroundWhiteGrayText);
                text.setPadding(dp(10), dp(viewType == VIEW_TYPE_HEADER ? 12 : 4), dp(10), dp(viewType == VIEW_TYPE_HEADER ? 6 : 10));
                text.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                view = text;
            } else if (viewType == VIEW_TYPE_SLIDER) {
                view = new PowerSaverSlider(context);
            } else if (viewType == VIEW_TYPE_PAIR) {
                view = new PairCell(context);
            } else if (viewType == VIEW_TYPE_GROUP) {
                view = new GroupCell(context);
            } else if (viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_SWITCH2) {
                view = new SwitchCell(context);
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position < 0 || position >= items.size()) {
                return;
            }

            final LiteModeSettingsActivity.Item item = items.get(position);
            final int viewType = holder.getItemViewType();
            if (viewType == VIEW_TYPE_HEADER || viewType == VIEW_TYPE_INFO) {
                ((TextView) holder.itemView).setText(item.text);
            } else if (viewType == VIEW_TYPE_SLIDER) {
                ((PowerSaverSlider) holder.itemView).update();
            } else if (viewType == VIEW_TYPE_PAIR) {
                ((PairCell) holder.itemView).set(item);
            } else if (viewType == VIEW_TYPE_GROUP) {
                ((GroupCell) holder.itemView).set(item);
            } else if (viewType != VIEW_TYPE_GAP) {
                SwitchCell row = (SwitchCell) holder.itemView;
                row.set(item);
                boolean last = position + 1 >= items.size() || getItemViewType(position + 1) == VIEW_TYPE_GAP;
                row.setPadding(row.getPaddingLeft(), dp(3), row.getPaddingRight(), dp(last ? 8 : 3));
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position < 0 || position >= items.size()) {
                return VIEW_TYPE_INFO;
            }
            return items.get(position).viewType;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false; // Each capsule is its own accessible click target.
        }
    }

    /** Keep the actual shared controls in the adaptive row, not nested recycler cells. */
    private class PairCell extends LinearLayout {
        private Item item;
        private final View[] controls = new View[2];

        PairCell(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            OriGramSettingsCapsules.applyRowInsets(this, false);
        }

        void set(Item next) {
            if (item == null || !item.equals(next)) {
                item = next;
                removeAllViews();
                for (int i = 0; i < controls.length; i++) {
                    Item child = next.pair[i];
                    if (child.viewType == VIEW_TYPE_GROUP) {
                        OriGramDropdown dropdown = new OriGramDropdown(getContext(), getResourceProvider(), child.text.toString(),
                                child.choiceLabels, index -> LiteMode.isEnabled(child.choiceFlags[index]),
                                index -> toggleChoice(child.choiceFlags[index]), true, null);
                        dropdown.setLabelIcon(child.iconResId);
                        dropdown.setChoiceIcons(child.choiceIcons);
                        controls[i] = dropdown;
                    } else {
                        OriGramToggleButton button = new OriGramToggleButton(getContext(), getResourceProvider(), child.text);
                        button.setLabelIcon(child.iconResId);
                        button.setOnClickListener(v -> toggleItem(child));
                        controls[i] = button;
                    }
                    addView(controls[i], new LinearLayout.LayoutParams(-1, -2));
                }
                OriGramSettingsCapsules.compactRow(this, controls);
            }
            refresh();
        }

        void refresh() {
            if (item == null) return;
            boolean restricted = LiteMode.isPowerSaverApplied();
            for (int i = 0; i < controls.length; i++) {
                View control = controls[i];
                if (control instanceof OriGramDropdown) {
                    OriGramDropdown dropdown = (OriGramDropdown) control;
                    dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
                    dropdown.refresh();
                } else {
                    ((OriGramToggleButton) control).setChecked(LiteMode.isEnabled(item.pair[i].flags));
                }
                control.setAlpha(restricted ? .55f : 1f);
            }
        }
    }

    private class GroupCell extends LinearLayout {
        private OriGramDropdown dropdown;
        private Item item;

        GroupCell(Context context) {
            super(context);
            setOrientation(VERTICAL);
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, false);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        }

        void set(Item next) {
            if (dropdown == null || item == null || !item.equals(next)) {
                removeAllViews();
                item = next;
                dropdown = new OriGramDropdown(getContext(), getResourceProvider(), next.text.toString(),
                        next.choiceLabels, i -> LiteMode.isEnabled(next.choiceFlags[i]),
                        i -> toggleChoice(next.choiceFlags[i]), true, null);
                dropdown.setLabelIcon(next.iconResId);
                dropdown.setChoiceIcons(next.choiceIcons);
                addView(dropdown, new LinearLayout.LayoutParams(-1, -2));
            }
            refresh();
        }

        void refresh() {
            if (dropdown == null) return;
            dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
            dropdown.refresh();
            // The menu remains inspectable while automatic power saving locks editing.
            dropdown.setAlpha(LiteMode.isPowerSaverApplied() ? .55f : 1f);
        }
    }

    private class SwitchCell extends LinearLayout {
        private final OriGramToggleButton button;
        private Item item;

        SwitchCell(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setLayoutDirection(LAYOUT_DIRECTION_LTR);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            button = new OriGramToggleButton(context, getResourceProvider(), "");
            button.setMinHeight(dp(48));
            button.setMaxLines(12);
            button.setOnClickListener(v -> toggleItem(item));
            addView(button, new LinearLayout.LayoutParams(0, -2, 1f));
        }

        void set(Item next) {
            item = next;
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, false);
            button.setTypeface(AndroidUtilities.bold());
            if (next.viewType == VIEW_TYPE_SWITCH2 && next.type == SWITCH_TYPE_BACKGROUND_DOWNLOADS) {
                CharSequence description = LocaleController.getString(R.string.OriGramBackgroundDownloadInfo);
                button.setTypeface(android.graphics.Typeface.DEFAULT);
                button.setText(OriGramSettingsCapsules.labelWithHint(next.text, description, getResourceProvider()));
            } else {
                button.setText(next.text);
            }
            button.setContentDescription(button.getText());
            if (next.iconResId != 0) button.setLabelIcon(next.iconResId);
            update(next);
        }

        void update(Item next) {
            item = next;
            boolean restricted = next.viewType != VIEW_TYPE_SWITCH2 && LiteMode.isPowerSaverApplied();
            boolean checked = next.viewType == VIEW_TYPE_SWITCH2
                    ? next.type == SWITCH_TYPE_SMOOTH_TRANSITIONS
                        ? MessagesController.getGlobalMainSettings().getBoolean("view_animations", true)
                        : OriGramBackgroundDownloadService.isEnabled()
                    : LiteMode.isEnabled(next.flags);
            button.setChecked(checked);
            button.setAlpha(restricted ? .55f : 1f);
        }
    }

    private class PowerSaverSlider extends LinearLayout implements Theme.Colorable {
        private final OriGramCapsuleSlider slider;
        private final ImageView batteryIcon;

        PowerSaverSlider(Context context) {
            super(context);
            setOrientation(VERTICAL);
            org.telegram.ui.Components.OriGramSettingsCapsules.applyRowInsets(this, 8, 3);
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            batteryIcon = new ImageView(context) {
                private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                private final android.graphics.RectF fillBounds = new android.graphics.RectF();

                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    final float level = Math.max(0f, Math.min(1f, LiteMode.getPowerSaverLevel() / 100f));
                    Drawable outline = getDrawable();
                    if (level <= 0f || outline == null) return;
                    android.graphics.Rect bounds = outline.getBounds();
                    if (bounds.isEmpty()) return;
                    final int save = canvas.save();
                    canvas.translate(getPaddingLeft(), getPaddingTop());
                    canvas.concat(getImageMatrix());
                    canvas.translate(bounds.left, bounds.top);
                    canvas.scale(bounds.width() / 72f, bounds.height() / 72f);
                    fillPaint.setColor(OriGramSettingsCapsules.selectionLabelColor(
                            getResourceProvider(), LiteMode.isPowerSaverApplied()));
                    // Match the existing vector outline and reveal the fill from left to right.
                    fillBounds.set(16f, 25f, 49.8f, 47f);
                    canvas.clipRect(fillBounds.left, fillBounds.top,
                            fillBounds.left + fillBounds.width() * level, fillBounds.bottom);
                    canvas.drawRoundRect(fillBounds, 3f, 3f, fillPaint);
                    canvas.restoreToCount(save);
                }
            };
            batteryIcon.setImageResource(R.drawable.ori_settings_battery_outline);
            batteryIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            batteryIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(88), dp(64));
            iconParams.gravity = Gravity.CENTER_HORIZONTAL;
            iconParams.topMargin = dp(4);
            iconParams.bottomMargin = dp(4);
            addView(batteryIcon, iconParams);
            slider = new OriGramCapsuleSlider(context, getResourceProvider(),
                    LocaleController.getString(R.string.PowerUsage),
                    value -> value <= 0 ? LocaleController.getString(R.string.LiteBatteryAlwaysDisabled)
                            : value >= 100 ? LocaleController.getString(R.string.LiteBatteryAlwaysEnabled)
                            : AndroidUtilities.replaceCharSequence("%s", LocaleController.getString(R.string.LiteBatteryWhenBelow), value + "%"),
                    value -> {
                        if (value == LiteMode.getPowerSaverLevel()) return;
                        LiteMode.setPowerSaverLevel(value);
                        updateValues();
                        updateInfo();
                    }, true, false);
            addView(slider, new LinearLayout.LayoutParams(-1, -2));
            update();
        }

        void update() {
            if (!slider.isDragging()) slider.setState(0, 100, LiteMode.getPowerSaverLevel());
            slider.setCaption(LocaleController.getString(R.string.PowerUsage) + " · "
                    + LocaleController.getString(LiteMode.isPowerSaverApplied() ? R.string.LiteBatteryEnabled : R.string.LiteBatteryDisabled));
            updateColors();
        }

        @Override public void updateColors() {
            if (batteryIcon != null) {
                batteryIcon.setColorFilter(OriGramSettingsCapsules.selectionLabelColor(
                        getResourceProvider(), LiteMode.isPowerSaverApplied()), PorterDuff.Mode.SRC_IN);
                batteryIcon.invalidate();
            }
            if (slider != null) slider.updateColors();
        }

        @Override public void addColorKeys(java.util.HashSet<Integer> keys) {
            keys.add(Theme.key_featuredStickers_addButton);
            keys.add(Theme.key_windowBackgroundWhiteBlackText);
            keys.add(Theme.key_windowBackgroundWhite);
            keys.add(Theme.key_windowBackgroundGray);
            if (slider != null) slider.addColorKeys(keys);
        }
    }

    private static final class Choice {
        final String label;
        final int flag, icon;

        Choice(int stringRes, int flag, int icon) {
            this.label = LocaleController.getString(stringRes);
            this.flag = flag;
            this.icon = icon;
        }
    }

    private static class Item extends AdapterWithDiffUtils.Item {
        public CharSequence text;
        public int iconResId;
        public int flags;
        public int type;
        String[] choiceLabels;
        int[] choiceFlags, choiceIcons;
        Item[] pair;

        private Item(int viewType, CharSequence text, int iconResId, int flags, int type) {
            super(viewType, false);
            this.text = text;
            this.iconResId = iconResId;
            this.flags = flags;
            this.type = type;
        }

        public static Item asPair(Item first, Item second) {
            Item item = new Item(VIEW_TYPE_PAIR, null, 0, 0, 0);
            item.pair = new Item[]{first, second};
            return item;
        }

        boolean matchesFlags(int value) {
            if (viewType == VIEW_TYPE_PAIR) return pair[0].matchesFlags(value) || pair[1].matchesFlags(value);
            return flags == value || viewType == VIEW_TYPE_GROUP && value != 0 && (flags & value) == value;
        }

        public static Item asGap() {
            return new Item(VIEW_TYPE_GAP, null, 0, 0, 0);
        }
        public static Item asHeader(CharSequence text) {
            return new Item(VIEW_TYPE_HEADER, text, 0, 0, 0);
        }
        public static Item asSlider() {
            return new Item(VIEW_TYPE_SLIDER, null, 0, 0, 0);
        }
        public static Item asInfo(CharSequence text) {
            return new Item(VIEW_TYPE_INFO, text, 0, 0, 0);
        }
        public static Item asSwitch(int iconResId, CharSequence text, int flags) {
            return new Item(VIEW_TYPE_SWITCH, text, iconResId, flags, 0);
        }
        public static Item asGroup(int iconResId, CharSequence text, int flags, Choice... choices) {
            Item item = new Item(VIEW_TYPE_GROUP, text, iconResId, flags, 0);
            item.choiceLabels = new String[choices.length];
            item.choiceFlags = new int[choices.length];
            item.choiceIcons = new int[choices.length];
            for (int i = 0; i < choices.length; i++) {
                item.choiceLabels[i] = choices[i].label;
                item.choiceFlags[i] = choices[i].flag;
                item.choiceIcons[i] = choices[i].icon;
            }
            return item;
        }
        public static Item asIndependentSwitch(int iconResId, CharSequence text, int type) {
            return new Item(VIEW_TYPE_SWITCH2, text, iconResId, 0, type);
        }

        public int getFlagsCount() {
            return Integer.bitCount(flags);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Item)) {
                return false;
            }
            Item item = (Item) o;
            if (item.viewType != viewType) {
                return false;
            }
            if (viewType == VIEW_TYPE_PAIR) return java.util.Arrays.equals(pair, item.pair);
            if (viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_GROUP || viewType == VIEW_TYPE_SWITCH2) {
                if (item.iconResId != iconResId) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_SWITCH2) {
                if (item.type != type) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_GROUP) {
                if (item.flags != flags) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_HEADER || viewType == VIEW_TYPE_INFO || viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_GROUP || viewType == VIEW_TYPE_SWITCH2) {
                if (!TextUtils.equals(item.text, text)) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_GROUP && (!java.util.Arrays.equals(choiceFlags, item.choiceFlags)
                    || !java.util.Arrays.equals(choiceLabels, item.choiceLabels)
                    || !java.util.Arrays.equals(choiceIcons, item.choiceIcons))) return false;
            return true;
        }
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        LiteMode.savePreference();
        AnimatedEmojiDrawable.updateAll();
        Theme.reloadWallpaper(true);
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }
}
