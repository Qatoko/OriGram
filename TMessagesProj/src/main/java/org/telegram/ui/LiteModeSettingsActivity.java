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
        if (item.viewType == VIEW_TYPE_SWITCH || item.viewType == VIEW_TYPE_CHECKBOX) {
            if (LiteMode.isPowerSaverApplied()) {
                restrictBulletin = BulletinFactory.of(this).createSimpleBulletin(
                        new BatteryDrawable(.1f, Color.WHITE, Theme.getColor(Theme.key_dialogSwipeRemove), 1.3f),
                        LocaleController.getString(R.string.LiteBatteryRestricted)).show();
                return;
            }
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

    private void toggleExpanded(Item item) {
        if (item == null) return;
        int index = getExpandedIndex(item.flags);
        if (index >= 0) setExpanded(item.flags, !expanded[index]);
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        LiteMode.addOnPowerSaverAppliedListener(onPowerAppliedChange);
    }

    @Override
    public void onBecomeFullyHidden() {
        super.onBecomeFullyHidden();
        LiteMode.removeOnPowerSaverAppliedListener(onPowerAppliedChange);
    }

    private Utilities.Callback<Boolean> onPowerAppliedChange = applied -> updateValues();

    private boolean[] expanded = new boolean[3];
    private int getExpandedIndex(int flags) {
        if (flags == LiteMode.FLAGS_ANIMATED_STICKERS) {
            return 0;
        } else if (flags == LiteMode.FLAGS_ANIMATED_EMOJI) {
            return 1;
        } else if (flags == FLAGS_CHAT) {
            return 2;
        }
        return -1;
    }

    public void setExpanded(int flags, boolean expand) {
        int i = getExpandedIndex(flags);
        if (i == -1) {
            return;
        }
        expanded[i] = expand;
        updateValues();
        updateItems();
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
            if (item.flags == flags) {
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
        items.add(Item.asSwitch(R.drawable.msg2_sticker, LocaleController.getString(R.string.LiteOptionsStickers), LiteMode.FLAGS_ANIMATED_STICKERS));
        if (expanded[0]) {
            items.add(Item.asCheckbox(LocaleController.getString(R.string.LiteOptionsAutoplayKeyboard), LiteMode.FLAG_ANIMATED_STICKERS_KEYBOARD));
            items.add(Item.asCheckbox(LocaleController.getString(R.string.LiteOptionsAutoplayChat), LiteMode.FLAG_ANIMATED_STICKERS_CHAT));
        }
        items.add(Item.asSwitch(R.drawable.msg2_smile_status, LocaleController.getString(R.string.LiteOptionsEmoji), LiteMode.FLAGS_ANIMATED_EMOJI));
        if (expanded[1]) {
            items.add(Item.asCheckbox(LocaleController.getString(R.string.LiteOptionsAutoplayKeyboard), LiteMode.FLAG_ANIMATED_EMOJI_KEYBOARD));
            items.add(Item.asCheckbox(LocaleController.getString(R.string.LiteOptionsAutoplayReactions), LiteMode.FLAG_ANIMATED_EMOJI_REACTIONS));
            items.add(Item.asCheckbox(LocaleController.getString(R.string.LiteOptionsAutoplayChat), LiteMode.FLAG_ANIMATED_EMOJI_CHAT));
        }
        items.add(Item.asSwitch(R.drawable.msg2_ask_question, LocaleController.getString(R.string.LiteOptionsChat), FLAGS_CHAT));
        if (expanded[2]) {
            items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsBackground"), LiteMode.FLAG_CHAT_BACKGROUND));
            if (!AndroidUtilities.isTablet()) {
                items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsTopics"), LiteMode.FLAG_CHAT_FORUM_TWOCOLUMN));
            }
            items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsSpoiler"), LiteMode.FLAG_CHAT_SPOILER));
            if (SharedConfig.canBlurChat()) {
                items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsBlur2"), LiteMode.FLAG_CHAT_BLUR));
            }
            if (Build.VERSION.SDK_INT >= 33 && (SharedConfig.getDevicePerformanceClass() >= SharedConfig.PERFORMANCE_CLASS_AVERAGE || BuildVars.DEBUG_PRIVATE_VERSION)) {
                items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsLiquidGlass"), LiteMode.FLAG_LIQUID_GLASS));
            }
            items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsScale"), LiteMode.FLAG_CHAT_SCALE));
            if (ThanosEffect.supports()) {
                items.add(Item.asCheckbox(LocaleController.getString("LiteOptionsThanos"), LiteMode.FLAG_CHAT_THANOS));
            }
        }
        items.add(Item.asSwitch(R.drawable.msg2_call_earpiece, LocaleController.getString(R.string.LiteOptionsCalls), LiteMode.FLAG_CALLS_ANIMATIONS));
        items.add(Item.asSwitch(R.drawable.msg2_videocall, LocaleController.getString(R.string.LiteOptionsAutoplayVideo), LiteMode.FLAG_AUTOPLAY_VIDEOS));
        items.add(Item.asSwitch(R.drawable.msg2_gif, LocaleController.getString(R.string.LiteOptionsAutoplayGifs), LiteMode.FLAG_AUTOPLAY_GIFS));
        items.add(Item.asSwitch(R.drawable.photo_star, LocaleController.getString(R.string.LiteOptionsParticles), LiteMode.FLAG_PARTICLES));
        items.add(Item.asGap());
        items.add(Item.asHeader(LocaleController.getString(R.string.NotificationsOther)));
        items.add(Item.asSwitch(LocaleController.getString(R.string.LiteSmoothTransitions), SWITCH_TYPE_SMOOTH_TRANSITIONS));
        items.add(Item.asSwitch(LocaleController.getString(R.string.OriGramBackgroundDownloads), SWITCH_TYPE_BACKGROUND_DOWNLOADS));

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
            if (item.viewType == VIEW_TYPE_SWITCH || item.viewType == VIEW_TYPE_CHECKBOX || item.viewType == VIEW_TYPE_SWITCH2) {
                ((SwitchCell) child).update(item);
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
    private static final int VIEW_TYPE_CHECKBOX = 4;
    private static final int VIEW_TYPE_SWITCH2 = 5;
    private static final int VIEW_TYPE_GAP = 6;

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
            } else if (viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_CHECKBOX || viewType == VIEW_TYPE_SWITCH2) {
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

    private class SwitchCell extends LinearLayout {
        private final OriGramToggleButton button;
        private final OriGramPressMotion.Text expand;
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

            expand = new OriGramPressMotion.Text(context);
            expand.setGravity(Gravity.CENTER);
            expand.setTextSize(13);
            expand.setTypeface(AndroidUtilities.bold());
            expand.setMinHeight(dp(48));
            expand.setPadding(dp(4), dp(6), dp(4), dp(6));
            expand.setClickable(true);
            expand.setFocusable(true);
            expand.setOnClickListener(v -> toggleExpanded(item));
            LinearLayout.LayoutParams detail = new LinearLayout.LayoutParams(dp(64), -1);
            detail.leftMargin = dp(6);
            addView(expand, detail);
        }

        void set(Item next) {
            item = next;
            int inset = dp(next.viewType == VIEW_TYPE_CHECKBOX ? 18 : 6);
            setPadding(inset, dp(3), inset, dp(3));
            button.setText(next.text);
            button.setTypeface(AndroidUtilities.bold());
            button.setContentDescription(next.text);
            if (next.iconResId != 0) button.setLabelIcon(next.iconResId);
            if (next.viewType == VIEW_TYPE_SWITCH2) {
                CharSequence description = next.type == SWITCH_TYPE_SMOOTH_TRANSITIONS
                        ? LocaleController.getString("LiteSmoothTransitionsInfo")
                        : LocaleController.getString(R.string.OriGramBackgroundDownloadInfo);
                SpannableStringBuilder label = new SpannableStringBuilder(next.text);
                label.append('\n');
                int start = label.length();
                label.append(description);
                label.setSpan(new android.text.style.RelativeSizeSpan(.83f), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                label.setSpan(new android.text.style.CharacterStyle() {
                    @Override public void updateDrawState(android.text.TextPaint paint) {
                        paint.setAlpha(Math.round(paint.getAlpha() * .75f));
                    }
                }, start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                label.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, next.text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                button.setTypeface(android.graphics.Typeface.DEFAULT);
                button.setText(label);
                button.setContentDescription(label);
            }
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
            int index = getExpandedIndex(next.flags);
            boolean group = next.viewType == VIEW_TYPE_SWITCH && index >= 0;
            expand.setVisibility(group ? VISIBLE : GONE);
            if (group) {
                int enabled = preprocessFlagsCount(LiteMode.getValue(true) & next.flags);
                int all = preprocessFlagsCount(next.flags);
                expand.setText(enabled + "/" + all + (expanded[index] ? "  ⌃" : "  ⌄"));
                expand.setContentDescription(next.text + ", " + LocaleController.formatString("Of", R.string.Of, enabled, all));
                expand.setSelected(expanded[index]);
                int base = Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider());
                if (base == Theme.getColor(Theme.key_dialogBackground, getResourceProvider()))
                    base = Theme.getColor(Theme.key_windowBackgroundGray, getResourceProvider());
                int accent = Theme.getColor(Theme.key_featuredStickers_addButton, getResourceProvider());
                expand.setTextColor(expanded[index] ? accent : Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
                expand.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), base,
                        Theme.getColor(Theme.key_listSelector, getResourceProvider()), 0xFF000000));
            }
        }

        private int preprocessFlagsCount(int flags) {
            boolean isPremium = getUserConfig().isPremium();
            int count = Integer.bitCount(flags);
            if (isPremium) {
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_CHAT_NOT_PREMIUM) > 0)
                    count--;
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_REACTIONS_NOT_PREMIUM) > 0)
                    count--;
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_KEYBOARD_NOT_PREMIUM) > 0)
                    count--;
            } else {
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_CHAT_PREMIUM) > 0)
                    count--;
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_REACTIONS_PREMIUM) > 0)
                    count--;
                if ((flags & LiteMode.FLAG_ANIMATED_EMOJI_KEYBOARD_PREMIUM) > 0)
                    count--;
            }
            if (!SharedConfig.canBlurChat() && (flags & LiteMode.FLAG_CHAT_BLUR) > 0) {
                count--;
            }
            if (!(Build.VERSION.SDK_INT >= 33 && (SharedConfig.getDevicePerformanceClass() >= SharedConfig.PERFORMANCE_CLASS_AVERAGE || BuildVars.DEBUG_PRIVATE_VERSION)) && (flags & LiteMode.FLAG_LIQUID_GLASS) > 0) {
                count--;
            }
            if (!ThanosEffect.supports() && (flags & LiteMode.FLAG_CHAT_THANOS) > 0) {
                count--;
            }
            return count;
        }

    }

    private class PowerSaverSlider extends LinearLayout {
        private final OriGramCapsuleSlider slider;

        PowerSaverSlider(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(6), dp(8), dp(6), dp(3));
            setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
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
            slider.setStepButtonsVisible(false);
            addView(slider, new LinearLayout.LayoutParams(-1, -2));
            update();
        }

        void update() {
            if (!slider.isDragging()) slider.setState(0, 100, LiteMode.getPowerSaverLevel());
            slider.setCaption(LocaleController.getString(R.string.PowerUsage) + " · "
                    + LocaleController.getString(LiteMode.isPowerSaverApplied() ? R.string.LiteBatteryEnabled : R.string.LiteBatteryDisabled));
        }
    }

    private static class Item extends AdapterWithDiffUtils.Item {
        public CharSequence text;
        public int iconResId;
        public int flags;
        public int type;

        private Item(int viewType, CharSequence text, int iconResId, int flags, int type) {
            super(viewType, false);
            this.text = text;
            this.iconResId = iconResId;
            this.flags = flags;
            this.type = type;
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
        public static Item asCheckbox(CharSequence text, int flags) {
            return new Item(VIEW_TYPE_CHECKBOX, text, 0, flags, 0);
        }
        public static Item asSwitch(CharSequence text, int type) {
            return new Item(VIEW_TYPE_SWITCH2, text, 0, 0, type);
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
            if (viewType == VIEW_TYPE_SWITCH) {
                if (item.iconResId != iconResId) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_SWITCH2) {
                if (item.type != type) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_CHECKBOX) {
                if (item.flags != flags) {
                    return false;
                }
            }
            if (viewType == VIEW_TYPE_HEADER || viewType == VIEW_TYPE_INFO || viewType == VIEW_TYPE_SWITCH || viewType == VIEW_TYPE_CHECKBOX || viewType == VIEW_TYPE_SWITCH2) {
                if (!TextUtils.equals(item.text, text)) {
                    return false;
                }
            }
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
