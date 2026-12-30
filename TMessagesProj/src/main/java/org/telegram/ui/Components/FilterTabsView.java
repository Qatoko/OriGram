/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.util.Log;
import android.util.Property;
import android.util.SparseIntArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.OriGramFolderLayout;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Stories.recorder.HintView2;

import java.util.ArrayList;
import java.util.Map;

@SuppressLint("ViewConstructor")
public class FilterTabsView extends FrameLayout {

    private final Theme.ResourcesProvider resourcesProvider;

    public int getCurrentTabStableId() {
        return positionToStableId.get(currentPosition, -1);
    }

    public int getStableId(int selectedType) {
        return positionToStableId.get(idToPosition.get(selectedType, -1), -1);
    }

    public int getPositionForTabId(int id) {
        return idToPosition.get(id, -1);
    }

    public boolean selectTabWithStableId(int stableId) {
        for (int i = 0; i < tabs.size(); i++) {
            if (positionToStableId.get(i, -1) == stableId) {
                currentPosition = i;
                selectedTabId = positionToId.get(i);
                return true;
            }
        }
        return false;
    }

    public interface FilterTabsViewDelegate {
        void onPageSelected(Tab tab, boolean forward);

        void onPageScrolled(float progress);

        default boolean onPageSelectionReversed(Tab tab) { return false; }

        void onSamePageSelected();

        int getTabCounter(int tabId);

        default int getUnmutedTabCounter(int tabId) { return -1; }

        boolean didSelectTab(TabView tabView, boolean selected);

        boolean isTabMenuVisible();

        void onDeletePressed(int id);

        void onPageReorder(int fromId, int toId);

        boolean canPerformActions();
    }

    public class Tab {
        public int id;
        public CharSequence title;
        public int titleWidth;
        public int counter;
        private int unmutedCounter = -1;
        public boolean isDefault;
        public boolean isLocked;
        public boolean noanimate;
        private int oriGramIconRes = R.drawable.msg_folders;
        private String oriGramIconChoice = "";
        private int compactPadding;
        private int lastMeasuredContentWidth = -1;
        private CharSequence renderedTitle, renderedSource, renderedIcon;
        private String renderedIconChoice;
        private int renderedIconRes, renderedIconSize;
        private int renderedMode = -1;
        private OriGramFolderLayout.Geometry cachedGeometry;
        private CharSequence geometryName, geometryIcon;
        private int geometryMode, geometryCounter, geometryNamePosition, geometryCounterPosition;
        private boolean geometryCounterVisible;

        private int iconWidth(int mode) {
            return mode == OriGramFolderLayout.TEXT ? 0
                    : folderIconSize() + (mode == OriGramFolderLayout.TEXT_AND_ICONS ? dp(4) : 0);
        }

        private CharSequence iconTitle() {
            final int iconSize = folderIconSize();
            if (renderedIcon != null && oriGramIconChoice.equals(renderedIconChoice) && renderedIconRes == oriGramIconRes
                    && renderedIconSize == iconSize) return renderedIcon;
            SpannableStringBuilder builder = new SpannableStringBuilder();
            if (oriGramIconChoice.startsWith("custom:")) {
                builder.append("\uFFFC");
                builder.setSpan(new AnimatedEmojiSpan(folderEmojiDocumentId(oriGramIconChoice), textPaint.getFontMetricsInt()).setSize(iconSize),
                        0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (oriGramIconChoice.startsWith("emoji:")) {
                builder.append(Emoji.replaceEmoji(oriGramIconChoice.substring(6), textPaint.getFontMetricsInt(), true));
                for (Emoji.EmojiSpan span : builder.getSpans(0, builder.length(), Emoji.EmojiSpan.class)) {
                    span.replaceFontMetrics(textPaint.getFontMetricsInt(), iconSize);
                }
            } else {
                builder.append("\uFFFC");
                Drawable icon = ContextCompat.getDrawable(getContext(), folderIconResource(oriGramIconChoice, oriGramIconRes));
                if (icon != null) builder.setSpan(new FolderIconSpan(icon.mutate(), iconSize, 0),
                        0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            renderedIconChoice = oriGramIconChoice;
            renderedIconRes = oriGramIconRes;
            renderedIconSize = iconSize;
            return renderedIcon = builder;
        }

        private CharSequence displayTitle() {
            int mode = effectiveFolderMode();
            if (mode == OriGramFolderLayout.TEXT) return title;
            if (renderedTitle == null || renderedSource != title || renderedMode != mode) {
                SpannableStringBuilder builder = new SpannableStringBuilder(iconTitle());
                if (mode == OriGramFolderLayout.TEXT_AND_ICONS) builder.append(' ').append(title);
                renderedTitle = builder;
                renderedSource = title;
                renderedMode = mode;
            }
            return renderedTitle;
        }

        private String badgeText() {
            return counter > 999 && compactBadge() ? "999+" : Integer.toString(counter);
        }

        private OriGramFolderLayout.Geometry customGeometry() {
            int mode = effectiveFolderMode();
            boolean icon = OriGramFolderLayout.hasIcon(mode);
            boolean name = OriGramFolderLayout.hasName(mode);
            boolean badge = oriGramCounterVisible && counter > 0;
            CharSequence iconText = icon ? iconTitle() : null, nameText = name ? title : null;
            if (cachedGeometry != null && geometryName == nameText && geometryIcon == iconText
                    && geometryMode == mode && geometryCounter == counter && geometryCounterVisible == oriGramCounterVisible
                    && geometryNamePosition == oriGramNamePosition && geometryCounterPosition == oriGramCounterPosition) {
                return cachedGeometry;
            }
            geometryName = nameText;
            geometryIcon = iconText;
            geometryMode = mode;
            geometryCounter = counter;
            geometryCounterVisible = oriGramCounterVisible;
            geometryNamePosition = oriGramNamePosition;
            geometryCounterPosition = oriGramCounterPosition;
            TextPaint paint = compactBadge() ? compactCounterPaint : textCounterPaint;
            float badgeWidth = badge ? Math.max(dp(compactBadge() ? 13 : TAB_COUNTER_HEIGHT - 10),
                    (float) Math.ceil(paint.measureText(badgeText())) + dp(compactBadge() ? 5 : 10)) : 0f;
            return cachedGeometry = OriGramFolderLayout.arrange(
                    icon ? (float) Math.ceil(HintView2.measureCorrectly(iconText, textPaint)) : 0f,
                    icon ? folderIconSize() : 0f,
                    name ? (float) Math.ceil(HintView2.measureCorrectly(title, textPaint)) : 0f,
                    name ? dp(17) : 0f, badgeWidth, badge ? dp(compactBadge() ? 13 : TAB_COUNTER_HEIGHT) : 0f,
                    dp(icon ? 2 : 4), oriGramNamePosition, oriGramCounterPosition);
        }

        public Tab(int i, CharSequence title, boolean noanimate) {
            this.id = i;
            this.title = title;
            this.noanimate = noanimate;
        }

        public int getWidth(boolean store) {
            int c;
            if (store) {
                c = displayedCounter(id);
                unmutedCounter = delegate.getUnmutedTabCounter(id);
                if (c < 0) {
                    c = 0;
                }
                if (store) {
                    counter = c;
                }
            } else {
                c = counter;
            }

            if (usesCustomFolderArrangement()) {
                titleWidth = (int) Math.ceil(customGeometry().width);
                return Math.max(dp(16), titleWidth);
            }
            int mode = effectiveFolderMode();
            int width = titleWidth = (mode == OriGramFolderLayout.ICONS ? 0
                    : (int) Math.ceil(HintView2.measureCorrectly(title, textPaint))) + iconWidth(mode);
            if (mode != OriGramFolderLayout.TEXT && (oriGramIconChoice.startsWith("emoji:") || oriGramIconChoice.startsWith("custom:"))) {
                width = titleWidth = (int) Math.ceil(HintView2.measureCorrectly(displayTitle(), textPaint));
            }

            final int counterResultWidth;
            if (c > 0) {
                String counterText = String.format("%d", c);
                int counterWidth = (int) Math.ceil(textCounterPaint.measureText(counterText));
                int countWidth = Math.max(dp(TAB_COUNTER_HEIGHT - 10), counterWidth) + dp(10);
                counterResultWidth = countWidth + dp(usesOriGramFolderGeometry() ? 5 : -2);
            } else {
                counterResultWidth = !isDefault && isEditing ? dp(TAB_COUNTER_HEIGHT - 5) : 0;
            }
            width += counterResultWidth;

            return Math.max(dp(16), width);
        }

        public boolean setTitle(String newTitle, ArrayList<TLRPC.MessageEntity> newEntities, boolean noanimate) {
            if (TextUtils.equals(title, newTitle)) {
                return false;
            }
            title = new SpannableStringBuilder(newTitle);
            title = Emoji.replaceEmoji(title, textPaint.getFontMetricsInt(), false);
//            MessageObject.addEntitiesToText(title, newEntities, false, false, false, true);
            title = MessageObject.replaceAnimatedEmoji(title, newEntities, textPaint.getFontMetricsInt());
            this.noanimate = noanimate;
            return true;
        }
    }

    private static final class FolderIconSpan extends ReplacementSpan {
        private final Drawable icon;
        private final int size, gap;
        private int lastColor;
        private boolean colorSet;

        FolderIconSpan(Drawable icon, int size, int gap) {
            this.icon = icon;
            this.size = size;
            this.gap = gap;
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return size + gap;
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end,
                                   float x, int top, int baseline, int bottom, Paint paint) {
            int color = paint.getColor() | 0xff000000;
            if (!colorSet || lastColor != color) {
                colorSet = true;
                lastColor = color;
                icon.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            }
            icon.setAlpha(paint.getAlpha());
            int left = Math.round(x + (LocaleController.isRTL ? gap : 0));
            int y = Math.round(baseline + (paint.ascent() + paint.descent() - size) / 2f);
            icon.setBounds(left, y, left + size, y + size);
            icon.draw(canvas);
        }
    }

    // Telegram folder emoticons shared by exteraGram and Nagram X.
    // Keep existing symbolic keys stable for local preferences.
    private static final String[] FOLDER_ICON_KEYS = {"cat", "book", "money", "game", "ideas", "like", "music", "art", "travel", "sport", "favorite", "study", "airplane", "personal", "groups", "all", "unread", "bots", "crown", "flower", "home", "love", "mask", "party", "trade", "work", "unmuted", "channels", "folder", "setup", "cinema", "code", "camera", "food", "shopping"};
    private static final String[] FOLDER_EMOTICONS = {"🐱", "📕", "💰", "🎮", "💡", "👌", "🎵", "🎨", "✈", "⚽", "⭐", "🎓", "🛫", "👤", "👥", "💬", "✅", "🤖", "👑", "🌹", "🏠", "❤", "🎭", "🍸", "📈", "💼", "🔔", "📣", "📁", "📋", "🎬", "💻", "📷", "🍴", "🛍"};
    private static final int[] FOLDER_ICON_RES = {R.drawable.origram_filter_cat, R.drawable.origram_filter_book, R.drawable.origram_filter_money, R.drawable.origram_filter_game, R.drawable.origram_filter_light, R.drawable.origram_filter_like, R.drawable.origram_filter_note, R.drawable.origram_filter_palette, R.drawable.origram_filter_travel, R.drawable.origram_filter_sport, R.drawable.origram_filter_favorite, R.drawable.origram_filter_study, R.drawable.origram_filter_airplane, R.drawable.origram_filter_private, R.drawable.origram_filter_group, R.drawable.origram_filter_all, R.drawable.origram_filter_unread, R.drawable.origram_filter_bots, R.drawable.origram_filter_crown, R.drawable.origram_filter_flower, R.drawable.origram_filter_home, R.drawable.origram_filter_love, R.drawable.origram_filter_mask, R.drawable.origram_filter_party, R.drawable.origram_filter_trade, R.drawable.origram_filter_work, R.drawable.origram_filter_unmuted, R.drawable.origram_filter_channels, R.drawable.origram_filter_custom, R.drawable.origram_filter_setup, R.drawable.origram_filter_cinema, R.drawable.origram_filter_code, R.drawable.origram_filter_camera, R.drawable.origram_filter_food, R.drawable.origram_filter_shopping};
    private static final String[] FOLDER_ICON_NAMES_RU = {"Кот", "Книга", "Деньги", "Игры", "Идеи", "Одобрение", "Музыка", "Искусство", "Путешествия", "Спорт", "Избранное", "Учёба", "Самолёт", "Личные", "Группы", "Все чаты", "Непрочитанные", "Боты", "Корона", "Цветок", "Дом", "Любовь", "Маска", "Бокал", "Торговля", "Работа", "Со звуком", "Каналы", "Папка", "Список", "Кино", "Программирование", "Фотография", "Еда", "Покупки"};
    private static final String[] FOLDER_ICON_NAMES_EN = {"Cat", "Book", "Money", "Games", "Ideas", "Like", "Music", "Art", "Travel", "Sport", "Favorites", "Study", "Airplane", "Personal", "Groups", "All chats", "Unread", "Bots", "Crown", "Flower", "Home", "Love", "Mask", "Party", "Trade", "Work", "Unmuted", "Channels", "Folder", "Checklist", "Cinema", "Programming", "Photography", "Food", "Shopping"};

    public static int nativeFolderIconCount() {
        return FOLDER_ICON_KEYS.length;
    }

    public static String nativeFolderIconName(int index, boolean russian) {
        return (russian ? FOLDER_ICON_NAMES_RU : FOLDER_ICON_NAMES_EN)[index];
    }

    private static String nativeChoiceForEmoticon(String emoticon) {
        if (emoticon == null || emoticon.isEmpty()) return "";
        String normalized = emoticon.replace("\uFE0F", "").replace("\uFE0E", "");
        // Older OriGram releases used the loudspeaker rather than the megaphone.
        if ("📢".equals(normalized)) normalized = "📣";
        for (int i = 0; i < FOLDER_EMOTICONS.length; i++) {
            if (FOLDER_EMOTICONS[i].equals(normalized)) return nativeFolderIconChoice(i);
        }
        return "";
    }

    public static String nativeFolderIconChoice(int index) {
        return index >= 0 && index < FOLDER_ICON_KEYS.length ? "native:" + FOLDER_ICON_KEYS[index] : "";
    }

    public static int folderIconResource(String choice, int automatic) {
        for (int i = 0; i < FOLDER_ICON_KEYS.length; i++) {
            if (nativeFolderIconChoice(i).equals(choice)) return FOLDER_ICON_RES[i];
        }
        return automatic;
    }

    public static long folderEmojiDocumentId(String choice) {
        if (choice == null || !choice.startsWith("custom:")) return 0;
        try { return Math.max(0, Long.parseLong(choice.substring(7))); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private static String validFolderIconChoice(String choice) {
        if (choice == null || choice.isEmpty() || choice.length() > 128) return "";
        for (int i = 0; i < FOLDER_ICON_KEYS.length; i++) {
            if (nativeFolderIconChoice(i).equals(choice)) return choice;
        }
        if (folderEmojiDocumentId(choice) > 0) return choice;
        if (choice.startsWith("emoji:")) {
            String emoji = choice.substring(6);
            String nativeChoice = nativeChoiceForEmoticon(emoji);
            if (!nativeChoice.isEmpty()) return nativeChoice;
            if (!emoji.isEmpty() && Emoji.fullyConsistsOfEmojis(emoji) && Emoji.parseEmojis(emoji).size() == 1) return choice;
        }
        return "";
    }

    private static String folderIconKey(int filterId) {
        return "origram_folder_icon_" + filterId;
    }

    public static String getFolderIconChoice(int account, int filterId) {
        String local = validFolderIconChoice(MessagesController.getMainSettings(account).getString(folderIconKey(filterId), ""));
        // A synchronized standard icon takes precedence over stale local choices.
        String remote = MessagesController.getInstance(account).folderEmoticon(filterId);
        if (local.startsWith("custom:")) return local; // Legacy local-only custom emoji.
        if (remote.isEmpty()) return local;
        String nativeChoice = nativeChoiceForEmoticon(remote);
        if (!nativeChoice.isEmpty()) return nativeChoice;
        return validFolderIconChoice("emoji:" + remote);
    }

    public static String folderEmoticon(String choice, String previous) {
        choice = validFolderIconChoice(choice);
        if (choice.startsWith("custom:")) return previous;
        if (choice.startsWith("emoji:")) return choice.substring(6);
        for (int i = 0; i < FOLDER_ICON_KEYS.length; i++) {
            if (nativeFolderIconChoice(i).equals(choice)) return FOLDER_EMOTICONS[i];
        }
        return "";
    }

    public static void setFolderIconChoice(int account, int filterId, String choice) {
        String valid = validFolderIconChoice(choice);
        android.content.SharedPreferences.Editor edit = MessagesController.getMainSettings(account).edit();
        if (valid.isEmpty()) edit.remove(folderIconKey(filterId));
        else edit.putString(folderIconKey(filterId), valid);
        edit.apply();
    }

    /** Infer a native category icon from filter rules, not from its localized name. */
    public static int oriGramFolderIcon(int flags, boolean isDefault) {
        if (isDefault) return R.drawable.origram_filter_all;
        int types = flags & MessagesController.DIALOG_FILTER_FLAG_ALL_CHATS;
        if (types == MessagesController.DIALOG_FILTER_FLAG_GROUPS) return R.drawable.origram_filter_group;
        if (types == MessagesController.DIALOG_FILTER_FLAG_CHANNELS) return R.drawable.origram_filter_channels;
        if (types == MessagesController.DIALOG_FILTER_FLAG_BOTS) return R.drawable.origram_filter_bots;
        int people = MessagesController.DIALOG_FILTER_FLAG_CONTACTS | MessagesController.DIALOG_FILTER_FLAG_NON_CONTACTS;
        if (types != 0 && (types & ~people) == 0) return R.drawable.origram_filter_private;
        if ((flags & MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_READ) != 0) return R.drawable.origram_filter_unread;
        if ((flags & MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_MUTED) != 0) return R.drawable.origram_filter_unmuted;
        return R.drawable.origram_filter_custom;
    }

    private static final float TAB_PADDING_WIDTH = 24;
    // Compact fitting changes padding and counters, never the icon artwork.
    private static final int FOLDER_ICON_SIZE_DP = 29;
    private static final float FOLDER_TAB_PADDING_WIDTH = 16;
    private static final float TAB_INTERNAL_PADDING = 12.5f;
    private static final float TAB_COUNTER_HEIGHT = 17.333f;

    public class TabView extends View {

        public ValueAnimator changeAnimator;
        private Tab currentTab;
        private int textHeight;
        private int tabWidth;
        private float tabCounterVisible;
        private int currentPosition;
        private final RectF rect = new RectF();
        private CharSequence currentText;
        private boolean currentNoanimate;
        private AnimatedEmojiSpan.EmojiGroupedSpans textLayoutEmojis;
        private StaticLayout textLayout;
        private int textOffsetX;
        private CharSequence customNameText, customIconText;
        private StaticLayout customNameLayout, customIconLayout;
        private AnimatedEmojiSpan.EmojiGroupedSpans customNameEmojis, customIconEmojis;

        public boolean animateChange;
        public float changeProgress;

        public boolean animateCounterChange;
        private float locIconXOffset;


        float lastTextX;
        float animateFromTextX;
        boolean animateTextX;

        boolean animateTabCounter;
        int lastTabCount = -1;
        int animateFromTabCount;
        StaticLayout inCounter;
        StaticLayout outCounter;
        StaticLayout stableCounter;

        StaticLayout lastTitleLayout;
        CharSequence lastTitle;
        private AnimatedEmojiSpan.EmojiGroupedSpans titleAnimateInLayoutEmojis;
        private StaticLayout titleAnimateInLayout;
        private AnimatedEmojiSpan.EmojiGroupedSpans titleAnimateOutLayoutEmojis;
        private StaticLayout titleAnimateOutLayout;
        private AnimatedEmojiSpan.EmojiGroupedSpans titleAnimateStableLayoutEmojis;
        private StaticLayout titleAnimateStableLayout;
        private boolean animateTextChange;
        private boolean animateTextChangeOut;
        private boolean animateTabWidth;
        private float animateFromWidth;
        private float titleXOffset;
        private int lastTitleWidth;
        private int animateFromTitleWidth;
        private int lastCountWidth;
        private float lastCounterWidth;
        private float animateFromCountWidth;
        private float animateFromCounterWidth;
        private float lastTabWidth;
        private float animateFromTabWidth;
        private float lastWidth;
        private float rotation;
        private float progressToLocked;

        public TabView(Context context) {
            super(context);
        }

        public void setTab(Tab tab, int position) {
            currentTab = tab;
            currentPosition = position;
            setContentDescription(tab.title);
            requestLayout();

            if (currentNoanimate != (currentTab != null && currentTab.noanimate)) {
                releaseCustomFolderLayouts();
                AnimatedEmojiSpan.release(this, textLayoutEmojis);
                AnimatedEmojiSpan.release(this, titleAnimateInLayoutEmojis);
                AnimatedEmojiSpan.release(this, titleAnimateOutLayoutEmojis);
                AnimatedEmojiSpan.release(this, titleAnimateStableLayoutEmojis);
                if (attached) {
                    textLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, textLayoutEmojis, textLayout);
                    titleAnimateInLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateInLayoutEmojis, titleAnimateInLayout);
                    titleAnimateOutLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateOutLayoutEmojis, titleAnimateOutLayout);
                    titleAnimateStableLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateStableLayoutEmojis, titleAnimateStableLayout);
                }
                currentNoanimate = currentTab.noanimate;
            }
        }

        public int getId() {
            return currentTab.id;
        }

        @Override
        protected void onDetachedFromWindow() {
            attached = false;
            releaseCustomFolderLayouts();
            super.onDetachedFromWindow();
            animateChange = false;
            animateTabCounter = false;
            animateCounterChange = false;
            animateTextChange = false;
            animateTextX = false;
            animateTabWidth = false;
            if (changeAnimator != null) {
                changeAnimator.removeAllListeners();
                changeAnimator.removeAllUpdateListeners();
                changeAnimator.cancel();
                changeAnimator = null;
            }
            invalidate();
            AnimatedEmojiSpan.release(this, textLayoutEmojis);
            AnimatedEmojiSpan.release(this, titleAnimateInLayoutEmojis);
            AnimatedEmojiSpan.release(this, titleAnimateOutLayoutEmojis);
            AnimatedEmojiSpan.release(this, titleAnimateStableLayoutEmojis);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = currentTab.getWidth(false) + horizontalTabPadding(currentTab);
            setMeasuredDimension(w, MeasureSpec.getSize(heightMeasureSpec));
        }

        @SuppressLint("DrawAllocation")
        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            boolean reorderEnabled = true;
            boolean showRemove = !currentTab.isDefault && reorderEnabled;
            if (reorderEnabled && editingAnimationProgress != 0) {
                canvas.save();
                float p = editingAnimationProgress * (currentPosition % 2 == 0 ? 1.0f : -1.0f);
                float s = (float) Math.sin((p + (currentPosition % 2)) * Math.PI * 2.5f);
                float a = (float) (SystemClock.elapsedRealtime() / 400f * Math.PI * (currentPosition % 2 == 0 ? 1.0f : -1.0f));
                canvas.translate(
                    (float) (Math.cos(a) * dp(0.33f) * (currentPosition % 2 == 0 ? 1.0f : -1.0f)),
                    (float) (Math.sin(a) * -dp(0.33f))
                );
                canvas.rotate(1.4f * s, getMeasuredWidth() / 2f, getMeasuredHeight() / 2f);
            }
            int key;
            int animateToKey;
            int otherKey;
            int animateToOtherKey;
            int unreadKey;
            int unreadOtherKey;
            int id1;
            int id2;
            if (manualScrollingToId != -1) {
                id1 = manualScrollingToId;
                id2 = selectedTabId;
            } else {
                id1 = selectedTabId;
                id2 = previousId;
            }
            if (currentTab.id == id1) {
                key = activeTextColorKey;
                animateToKey = aActiveTextColorKey;
                otherKey = unactiveTextColorKey;
                animateToOtherKey = aUnactiveTextColorKey;
                unreadKey = Theme.key_chats_tabUnreadActiveBackground;
                unreadOtherKey = Theme.key_chats_tabUnreadUnactiveBackground;
            } else {
                key = unactiveTextColorKey;
                animateToKey = aUnactiveTextColorKey;
                otherKey = activeTextColorKey;
                animateToOtherKey = aUnactiveTextColorKey;
                unreadKey = Theme.key_chats_tabUnreadUnactiveBackground;
                unreadOtherKey = Theme.key_chats_tabUnreadActiveBackground;
            }
            if (animateToKey < 0) {
                if ((animatingIndicator || manualScrollingToId != -1) && (currentTab.id == id1 || currentTab.id == id2)) {
                    textPaint.setColor(ColorUtils.blendARGB(Theme.getColor(otherKey, resourcesProvider), Theme.getColor(key, resourcesProvider), animatingIndicatorProgress));
                } else {
                    textPaint.setColor(Theme.getColor(key, resourcesProvider));
                }
            } else {
                int color1 = Theme.getColor(key, resourcesProvider);
                int color2 = Theme.getColor(animateToKey, resourcesProvider);
                if ((animatingIndicator || manualScrollingToPosition != -1) && (currentTab.id == id1 || currentTab.id == id2)) {
                    int color3 = Theme.getColor(otherKey, resourcesProvider);
                    int color4 = Theme.getColor(animateToOtherKey, resourcesProvider);
                    textPaint.setColor(ColorUtils.blendARGB(ColorUtils.blendARGB(color3, color4, animationValue), ColorUtils.blendARGB(color1, color2, animationValue), animatingIndicatorProgress));
                } else {
                    textPaint.setColor(ColorUtils.blendARGB(color1, color2, animationValue));
                }
            }
            emojiColorFilter = new PorterDuffColorFilter(textPaint.getColor(), PorterDuff.Mode.SRC_IN);
            if (usesCustomFolderArrangement()) {
                drawCustomFolder(canvas, unreadKey, unreadOtherKey, id1, id2);
                if (reorderEnabled && editingAnimationProgress != 0) canvas.restore();
                return;
            }

            float counterWidth;
            int countWidth;
            String counterText;

            boolean animateCounterEnter = animateFromTabCount == 0 && animateTabCounter;
            boolean animateCounterRemove = animateFromTabCount > 0 && currentTab.counter == 0 && animateTabCounter;
            boolean animateCounterReplace = animateFromTabCount > 0 && currentTab.counter > 0 && animateTabCounter;

            if (currentTab.counter > 0 || animateCounterRemove) {
                if (animateCounterRemove) {
                    counterText = String.format("%d", animateFromTabCount);
                } else {
                    counterText = String.format("%d", currentTab.counter);
                }
                counterWidth = (int) Math.ceil(textCounterPaint.measureText(counterText));
                countWidth = (int) Math.max(dp(TAB_COUNTER_HEIGHT - 10), counterWidth) + dp(10);
            } else {
                counterText = null;
                counterWidth = 0;
                countWidth = 0;
            }


            if (showRemove && (isEditing || editingStartAnimationProgress != 0)) {
                countWidth = (int) (countWidth + (dp(TAB_COUNTER_HEIGHT) - countWidth) * editingStartAnimationProgress);
            }

            tabCounterVisible = (countWidth != 0 && !animateCounterRemove) ? (counterText != null ? 1.0f : editingStartAnimationProgress) : 0;
            final boolean badgeCounter = usesCompactIconCounter();
            tabWidth = currentTab.titleWidth + ((!badgeCounter && countWidth != 0 && !animateCounterRemove)
                    ? countWidth + dp((usesOriGramFolderGeometry() ? 5 : -2)
                    * (counterText != null ? 1.0f : editingStartAnimationProgress)) : 0);
            float textX = (getMeasuredWidth() - tabWidth) / 2f;
            if (animateTextX) {
                textX = textX * changeProgress + animateFromTextX * (1f - changeProgress);
            }

            CharSequence displayTitle = currentTab.displayTitle();
            if (effectiveFolderMode() == OriGramFolderLayout.TEXT
                    ? !TextUtils.equals(displayTitle, currentText) : displayTitle != currentText) {
                currentText = displayTitle;
                textLayout = new StaticLayout(currentText, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0, false);
                textLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, textLayoutEmojis, textLayout);
                textHeight = textLayout.getHeight();
                textOffsetX = (int) -textLayout.getLineLeft(0);
            }


            float titleOffsetX = 0;
            if (animateTextChange) {
                titleOffsetX = titleXOffset * (animateTextChangeOut ? changeProgress : 1f - changeProgress);
                if (titleAnimateStableLayout != null) {
                    canvas.save();
                    canvas.translate(textX + textOffsetX + titleOffsetX, (getMeasuredHeight() - textHeight) / 2f + 1);
                    titleAnimateStableLayout.draw(canvas);
                    AnimatedEmojiSpan.drawAnimatedEmojis(canvas, titleAnimateStableLayout, titleAnimateStableLayoutEmojis, 0, null, computeVerticalScrollOffset() - dp(6), computeVerticalScrollOffset() + computeVerticalScrollExtent(), 0, 1.0f, emojiColorFilter);
                    canvas.restore();
                }
                if (titleAnimateInLayout != null) {
                    canvas.save();
                    int alpha = textPaint.getAlpha();
                    textPaint.setAlpha((int) (alpha * (animateTextChangeOut ? 1f - changeProgress : changeProgress)));
                    canvas.translate(textX + textOffsetX + titleOffsetX, (getMeasuredHeight() - textHeight) / 2f + 1);
                    titleAnimateInLayout.draw(canvas);
                    AnimatedEmojiSpan.drawAnimatedEmojis(canvas, titleAnimateInLayout, titleAnimateInLayoutEmojis, 0, null, computeVerticalScrollOffset() - dp(6), computeVerticalScrollOffset() + computeVerticalScrollExtent(), 0, (animateTextChangeOut ? 1f - changeProgress : changeProgress), emojiColorFilter);
                    canvas.restore();
                    textPaint.setAlpha(alpha);
                }
                if (titleAnimateOutLayout != null) {
                    canvas.save();
                    int alpha = textPaint.getAlpha();
                    textPaint.setAlpha((int) (alpha * (animateTextChangeOut ? changeProgress : 1f - changeProgress)));
                    canvas.translate(textX + textOffsetX + titleOffsetX, (getMeasuredHeight() - textHeight) / 2f + 1);
                    titleAnimateOutLayout.draw(canvas);
                    AnimatedEmojiSpan.drawAnimatedEmojis(canvas, titleAnimateOutLayout, titleAnimateOutLayoutEmojis, 0, null, computeVerticalScrollOffset() - dp(6), computeVerticalScrollOffset() + computeVerticalScrollExtent(), 0, (animateTextChangeOut ? changeProgress : 1f - changeProgress), emojiColorFilter);
                    canvas.restore();
                    textPaint.setAlpha(alpha);
                }
            } else {
                if (textLayout != null) {
                    canvas.save();
                    canvas.translate(textX + textOffsetX, (getMeasuredHeight() - textHeight) / 2f + 1);
                    textLayout.draw(canvas);
                    AnimatedEmojiSpan.drawAnimatedEmojis(canvas, textLayout, textLayoutEmojis, 0, null, computeVerticalScrollOffset() - dp(6), computeVerticalScrollOffset() + computeVerticalScrollExtent(), 0, 1.0f, emojiColorFilter);
                    canvas.restore();
                }
            }

            if (animateCounterEnter || counterText != null || showRemove && (isEditing || editingStartAnimationProgress != 0)) {
                if (aBackgroundColorKey < 0) {
                    textCounterPaint.setColor(Theme.getColor(backgroundColorKey, resourcesProvider));
                } else {
                    int color1 = Theme.getColor(backgroundColorKey, resourcesProvider);
                    int color2 = Theme.getColor(aBackgroundColorKey, resourcesProvider);
                    textCounterPaint.setColor(ColorUtils.blendARGB(color1, color2, animationValue));
                }
                if (Theme.hasThemeKey(unreadKey) && Theme.hasThemeKey(unreadOtherKey)) {
                    int color1 = Theme.getColor(unreadKey, resourcesProvider);
                    if ((animatingIndicator || manualScrollingToPosition != -1) && (currentTab.id == id1 || currentTab.id == id2)) {
                        int color3 = Theme.getColor(unreadOtherKey, resourcesProvider);
                        counterPaint.setColor(ColorUtils.blendARGB(color3, color1, animatingIndicatorProgress));
                    } else {
                        counterPaint.setColor(color1);
                    }
                } else {
                    counterPaint.setColor(textPaint.getColor());
                }

                counterPaint.setColor(folderBadgeColor(currentTab, counterPaint.getColor()));
                if (badgeCounter) {
                    if (currentTab.counter > 0) {
                        final String badge = currentTab.counter > 999 ? "999+" : Integer.toString(currentTab.counter);
                        compactCounterPaint.setColor(textCounterPaint.getColor());
                        final float badgeWidth = Math.max(dp(13), compactCounterPaint.measureText(badge) + dp(5));
                        final float badgeHeight = dp(13);
                        final float iconEdge = LocaleController.isRTL
                                ? textX + currentTab.titleWidth - folderIconSize() : textX + folderIconSize();
                        // Anchor at the lower outside corner instead of covering the upper half
                        // of the full-size icon. Keep the badge inside the compact touch target.
                        final float anchor = iconEdge + (LocaleController.isRTL ? -dp(5) : dp(5));
                        final float left = Math.max(dp(1), Math.min(getMeasuredWidth() - badgeWidth - dp(1), anchor - badgeWidth / 2f));
                        final float top = Math.max(dp(1), getMeasuredHeight() - badgeHeight - dp(1));
                        rect.set(left, top, left + badgeWidth, top + badgeHeight);
                        counterPaint.setAlpha(255);
                        canvas.drawRoundRect(rect, badgeHeight / 2f, badgeHeight / 2f, counterPaint);
                        canvas.drawText(badge, rect.centerX() - compactCounterPaint.measureText(badge) / 2f,
                                rect.centerY() - (compactCounterPaint.ascent() + compactCounterPaint.descent()) / 2f, compactCounterPaint);
                    }
                } else {
                float x;
                float titleWidth = currentTab.titleWidth;
                if (animateTextChange) {
                    titleWidth = animateFromTitleWidth * (1f - changeProgress) + currentTab.titleWidth * changeProgress;
                }
                if (animateTextChange && titleAnimateOutLayout == null) {
                    x = textX - titleXOffset + titleOffsetX + titleWidth + dp(5);
                } else {
                    x = textX + titleWidth + dp(5);
                }
                int countTop = (getMeasuredHeight() - dp(TAB_COUNTER_HEIGHT)) / 2;

                if (showRemove && (isEditing || editingStartAnimationProgress != 0) && counterText == null) {
                    counterPaint.setAlpha((int) (editingStartAnimationProgress * 255));
                } else {
                    counterPaint.setAlpha(255);
                }


                float w = (animateCounterReplace && animateFromCountWidth != countWidth) ? animateFromCountWidth * (1f - changeProgress) + countWidth * changeProgress : countWidth;
                if (animateCounterReplace) {
                    counterWidth = animateFromCounterWidth * (1f - changeProgress) + counterWidth * changeProgress;
                }
                rect.set(x, countTop, x + w, countTop + dp(TAB_COUNTER_HEIGHT));
                if (animateCounterEnter || animateCounterRemove) {
                    canvas.save();
                    float s = animateCounterEnter ? changeProgress : 1f - changeProgress;
                    canvas.scale(s, s, rect.centerX(), rect.centerY());
                }
                canvas.drawRoundRect(rect, 11.5f * AndroidUtilities.density, 11.5f * AndroidUtilities.density, counterPaint);

                if (animateCounterReplace) {
                    float y = countTop;
                    if (inCounter != null) {
                        y += (dp(TAB_COUNTER_HEIGHT) - (inCounter.getLineBottom(0) - inCounter.getLineTop(0))) / 2f;
                    } else if (outCounter != null) {
                        y += (dp(TAB_COUNTER_HEIGHT) - (outCounter.getLineBottom(0) - outCounter.getLineTop(0))) / 2f;
                    } else if (stableCounter != null) {
                        y += (dp(TAB_COUNTER_HEIGHT) - (stableCounter.getLineBottom(0) - stableCounter.getLineTop(0))) / 2f;
                    }
                    y -= dp(0.5f);

                    float alpha = 1f;
                    if (showRemove) {
                        alpha = (1.0f - editingStartAnimationProgress);
                    }
                    if (inCounter != null) {
                        canvas.save();
                        textCounterPaint.setAlpha((int) (255 * alpha * changeProgress));
                        canvas.translate(rect.left + (rect.width() - counterWidth) / 2, (1f - changeProgress) * dp(15) + y);
                        inCounter.draw(canvas);
                        canvas.restore();
                    }
                    if (outCounter != null) {
                        canvas.save();
                        textCounterPaint.setAlpha((int) (255 * alpha * (1f - changeProgress)));
                        canvas.translate(rect.left + (rect.width() - counterWidth) / 2, changeProgress * -dp(15) + y);
                        outCounter.draw(canvas);
                        canvas.restore();
                    }

                    if (stableCounter != null) {
                        canvas.save();
                        textCounterPaint.setAlpha((int) (255 * alpha));
                        canvas.translate(rect.left + (rect.width() - counterWidth) / 2, y);
                        stableCounter.draw(canvas);
                        canvas.restore();
                    }
                    textCounterPaint.setAlpha(255);
                } else {
                    if (counterText != null) {
                        if (showRemove) {
                            textCounterPaint.setAlpha((int) (255 * (1.0f - editingStartAnimationProgress)));
                        }
                        canvas.drawText(counterText, rect.left + (rect.width() - counterWidth) / 2, countTop + dp(12.5f), textCounterPaint);
                    }
                }

                if (animateCounterEnter || animateCounterRemove) {
                    canvas.restore();
                }
                if (showRemove && (isEditing || editingStartAnimationProgress != 0)) {
                    deletePaint.setColor(textCounterPaint.getColor());
                    deletePaint.setAlpha((int) (255 * editingStartAnimationProgress));
                    int side = dp(3);
                    canvas.drawLine(rect.centerX() - side, rect.centerY() - side, rect.centerX() + side, rect.centerY() + side, deletePaint);
                    canvas.drawLine(rect.centerX() - side, rect.centerY() + side, rect.centerX() + side, rect.centerY() - side, deletePaint);
                }
                }
            }
            if (reorderEnabled && editingAnimationProgress != 0) {
                canvas.restore();
            }

            lastTextX = textX;
            lastTabCount = currentTab.counter;
            lastTitleLayout = textLayout;
            lastTitle = currentText;
            lastTitleWidth = currentTab.titleWidth;
            lastCountWidth = countWidth;
            lastCounterWidth = counterWidth;
            lastTabWidth = tabWidth;
            lastWidth = getMeasuredWidth();

            if (currentTab.isLocked || progressToLocked != 0) {
                if (lockDrawable == null) {
                    lockDrawable = ContextCompat.getDrawable(getContext(), R.drawable.other_lockedfolders);
                }
                if (currentTab.isLocked && progressToLocked != 1f) {
                    progressToLocked += 16 / 150f;
                } else if (!currentTab.isLocked){
                    progressToLocked -= 16 / 150f;
                }
                progressToLocked = Utilities.clamp(progressToLocked, 1f, 0);
                int unactiveColor = Theme.getColor(unactiveTextColorKey, resourcesProvider);
                if (aUnactiveTextColorKey >= 0) {
                    unactiveColor = ColorUtils.blendARGB(unactiveColor, Theme.getColor(aUnactiveTextColorKey, resourcesProvider), animationValue);
                }
                if (lockDrawableColor != unactiveColor) {
                    lockDrawableColor = unactiveColor;
                    lockDrawable.setColorFilter(new PorterDuffColorFilter(unactiveColor, PorterDuff.Mode.MULTIPLY));
                }
                int iconX = (int) ((getMeasuredWidth() - lockDrawable.getIntrinsicWidth()) / 2f + locIconXOffset);
                int iconY = getMeasuredHeight() - dp(12);
                lockDrawable.setBounds(iconX, iconY, iconX + lockDrawable.getIntrinsicWidth(), iconY + lockDrawable.getIntrinsicHeight());
                if (progressToLocked != 1f) {
                    canvas.save();
                    canvas.scale(progressToLocked, progressToLocked, lockDrawable.getBounds().centerX(), lockDrawable.getBounds().centerY());
                    lockDrawable.draw(canvas);
                    canvas.restore();
                } else {
                    lockDrawable.draw(canvas);
                }

            }
        }

        private void releaseCustomFolderLayouts() {
            AnimatedEmojiSpan.release(this, customNameEmojis);
            AnimatedEmojiSpan.release(this, customIconEmojis);
            customNameEmojis = customIconEmojis = null;
            customNameText = customIconText = null;
            customNameLayout = customIconLayout = null;
        }

        private void drawCustomFolder(Canvas canvas, int unreadKey, int unreadOtherKey, int id1, int id2) {
            OriGramFolderLayout.Geometry g = currentTab.customGeometry();
            final float x = (getWidth() - g.width) / 2f, y = (getHeight() - g.height) / 2f;
            int cache = currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES;
            if (g.icon.visible()) {
                CharSequence icon = currentTab.iconTitle();
                if (customIconText != icon) {
                    customIconText = icon;
                    customIconLayout = new StaticLayout(icon, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
                    customIconEmojis = AnimatedEmojiSpan.update(cache, this, customIconEmojis, customIconLayout);
                }
                drawFolderElement(canvas, g.icon, x, y, customIconLayout, customIconEmojis);
            }
            if (g.name.visible()) {
                CharSequence name = currentTab.title;
                if (customNameText != name) {
                    customNameText = name;
                    customNameLayout = new StaticLayout(name, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false);
                    customNameEmojis = AnimatedEmojiSpan.update(cache, this, customNameEmojis, customNameLayout);
                }
                drawFolderElement(canvas, g.name, x, y, customNameLayout, customNameEmojis);
            }
            if (g.counter.visible()) {
                int badgeColor = Theme.hasThemeKey(unreadKey) ? Theme.getColor(unreadKey, resourcesProvider) : textPaint.getColor();
                if (Theme.hasThemeKey(unreadOtherKey) && (animatingIndicator || manualScrollingToPosition != -1)
                        && (currentTab.id == id1 || currentTab.id == id2)) {
                    badgeColor = ColorUtils.blendARGB(Theme.getColor(unreadOtherKey, resourcesProvider), badgeColor, animatingIndicatorProgress);
                }
                counterPaint.setColor(folderBadgeColor(currentTab, badgeColor));
                counterPaint.setAlpha(255);
                TextPaint paint = compactBadge() ? compactCounterPaint : textCounterPaint;
                paint.setColor(aBackgroundColorKey < 0 ? Theme.getColor(backgroundColorKey, resourcesProvider)
                        : ColorUtils.blendARGB(Theme.getColor(backgroundColorKey, resourcesProvider),
                            Theme.getColor(aBackgroundColorKey, resourcesProvider), animationValue));
                OriGramFolderLayout.Element badge = g.counter;
                rect.set(x + badge.x, y + badge.y, x + badge.x + badge.width, y + badge.y + badge.height);
                // A lower corner badge must not protrude below the selector capsule.
                if (compactBadge() && (oriGramCounterPosition == OriGramFolderLayout.BOTTOM_LEFT
                        || oriGramCounterPosition == OriGramFolderLayout.BOTTOM_RIGHT)) {
                    final int halfHeight = folderSelectorHalfHeight();
                    final float capsuleBottom = listView.getMeasuredHeight() / 2 - getTop()
                            + (usesOriGramFolderGeometry() && oriGramCompact ? halfHeight : dp(28) - dp(14));
                    rect.offset(0, Math.min(0f, capsuleBottom - rect.bottom));
                }
                canvas.drawRoundRect(rect, badge.height / 2f, badge.height / 2f, counterPaint);
                String number = currentTab.badgeText();
                canvas.drawText(number, rect.centerX() - paint.measureText(number) / 2f,
                        rect.centerY() - (paint.ascent() + paint.descent()) / 2f, paint);
            }
            tabWidth = (int) Math.ceil(g.width);
            tabCounterVisible = g.counter.visible() ? 1f : 0f;
            lastTabCount = currentTab.counter;
            lastTabWidth = tabWidth;
            lastWidth = getWidth();
            if (currentTab.isLocked) {
                if (lockDrawable == null) lockDrawable = ContextCompat.getDrawable(getContext(), R.drawable.other_lockedfolders);
                if (lockDrawable != null) {
                    lockDrawable.setColorFilter(new PorterDuffColorFilter(textPaint.getColor(), PorterDuff.Mode.MULTIPLY));
                    int ix = (getWidth() - lockDrawable.getIntrinsicWidth()) / 2;
                    int iy = getHeight() - dp(12);
                    lockDrawable.setBounds(ix, iy, ix + lockDrawable.getIntrinsicWidth(), iy + lockDrawable.getIntrinsicHeight());
                    lockDrawable.draw(canvas);
                }
            }
        }

        private void drawFolderElement(Canvas canvas, OriGramFolderLayout.Element element, float x, float y,
                                       StaticLayout layout, AnimatedEmojiSpan.EmojiGroupedSpans emojis) {
            if (layout == null) return;
            canvas.save();
            canvas.translate(x + element.x - layout.getLineLeft(0),
                    y + element.y + (element.height - layout.getHeight()) / 2f);
            layout.draw(canvas);
            AnimatedEmojiSpan.drawAnimatedEmojis(canvas, layout, emojis, 0, null,
                    -dp(6), layout.getHeight() + dp(6), 0, 1f, emojiColorFilter);
            canvas.restore();
        }

        private boolean attached;
        @Override
        protected void onAttachedToWindow() {
            attached = true;
            super.onAttachedToWindow();
            textLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, textLayoutEmojis, textLayout);
            titleAnimateInLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateInLayoutEmojis, titleAnimateInLayout);
            titleAnimateOutLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateOutLayoutEmojis, titleAnimateOutLayout);
            titleAnimateStableLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateStableLayoutEmojis, titleAnimateStableLayout);
        }

        public boolean animateChange() {
            if (usesCustomFolderArrangement()) {
                invalidate();
                return false;
            }
            boolean changed = false;
            if (usesCompactIconCounter() && currentTab.counter != lastTabCount) {
                // The badge has fixed geometry, so no native side-counter layout animation.
                invalidate();
            } else if (currentTab.counter != lastTabCount) {
                animateTabCounter = true;
                animateFromTabCount = lastTabCount;
                animateFromCountWidth = lastCountWidth;
                animateFromCounterWidth = lastCounterWidth;
                if (animateFromTabCount > 0 && currentTab.counter > 0) {
                    String oldStr = String.valueOf(animateFromTabCount);
                    String newStr = String.valueOf(currentTab.counter);

                    if (oldStr.length() == newStr.length()) {
                        SpannableStringBuilder oldSpannableStr = new SpannableStringBuilder(oldStr);
                        SpannableStringBuilder newSpannableStr = new SpannableStringBuilder(newStr);
                        SpannableStringBuilder stableStr = new SpannableStringBuilder(newStr);
                        for (int i = 0; i < oldStr.length(); i++) {
                            if (oldStr.charAt(i) == newStr.charAt(i)) {
                                oldSpannableStr.setSpan(new EmptyStubSpan(), i, i + 1, 0);
                                newSpannableStr.setSpan(new EmptyStubSpan(), i, i + 1, 0);
                            } else {
                                stableStr.setSpan(new EmptyStubSpan(), i, i + 1, 0);
                            }
                        }

                        int countOldWidth = (int) Math.ceil(Theme.dialogs_countTextPaint.measureText(oldStr));
                        outCounter = new StaticLayout(oldSpannableStr, textCounterPaint, countOldWidth, Layout.Alignment.ALIGN_CENTER, 1.0f, 0.0f, false);
                        stableCounter = new StaticLayout(stableStr, textCounterPaint, countOldWidth, Layout.Alignment.ALIGN_CENTER, 1.0f, 0.0f, false);
                        inCounter = new StaticLayout(newSpannableStr, textCounterPaint, countOldWidth, Layout.Alignment.ALIGN_CENTER, 1.0f, 0.0f, false);
                    } else {
                        int countOldWidth = (int) Math.ceil(Theme.dialogs_countTextPaint.measureText(oldStr));
                        outCounter = new StaticLayout(oldStr, textCounterPaint, countOldWidth, Layout.Alignment.ALIGN_CENTER, 1.0f, 0.0f, false);
                        int countNewWidth = (int) Math.ceil(Theme.dialogs_countTextPaint.measureText(newStr));
                        inCounter = new StaticLayout(newStr, textCounterPaint, countNewWidth, Layout.Alignment.ALIGN_CENTER, 1.0f, 0.0f, false);
                    }
                }
                changed = true;
            }

            int countWidth;
            String counterText = null;
            if (currentTab.counter > 0) {
                counterText = String.format("%d", currentTab.counter);
                int counterWidth = (int) Math.ceil(textCounterPaint.measureText(counterText));
                countWidth = Math.max(dp(TAB_COUNTER_HEIGHT - 10), counterWidth) + dp(10);
            } else {
                countWidth = 0;
            }
            int tabWidth = currentTab.titleWidth + (!usesCompactIconCounter() && countWidth != 0
                    ? countWidth + dp((usesOriGramFolderGeometry() ? 5 : 6)
                    * (counterText != null ? 1.0f : editingStartAnimationProgress)) : 0);
            int textX = (getMeasuredWidth() - tabWidth) / 2;

            if (!compactActive && textX != lastTextX) {
                animateTextX = true;
                animateFromTextX = lastTextX;
                changed = true;
            }

            // The native substring animation compares characters, not replacement icons.
            // Keep counter/width transitions, but rebuild the icon title atomically.
            if (!compactActive && effectiveFolderMode() == OriGramFolderLayout.TEXT
                    && lastTitle != null && !currentTab.title.equals(lastTitle)) {
                boolean animateOut;
                CharSequence maxStr;
                CharSequence substring;
                if (lastTitle.length() > currentTab.title.length()) {
                    animateOut = true;
                    maxStr = lastTitle;
                    substring = currentTab.title;
                } else {
                    animateOut = false;
                    maxStr = currentTab.title;
                    substring = lastTitle;
                }
                int startFrom = AndroidUtilities.charSequenceIndexOf(maxStr, substring);
                if (startFrom >= 0) {
                    CharSequence text = Emoji.replaceEmoji(maxStr, textPaint.getFontMetricsInt(), false);
                    SpannableStringBuilder inStr = new SpannableStringBuilder(text);
                    SpannableStringBuilder stabeStr = new SpannableStringBuilder(text);
                    if (startFrom != 0) {
                        stabeStr.setSpan(new EmptyStubSpan(), 0, startFrom, 0);
                    }
                    if (startFrom + substring.length() != maxStr.length()) {
                        stabeStr.setSpan(new EmptyStubSpan(), startFrom + substring.length(), maxStr.length(), 0);
                    }
                    inStr.setSpan(new EmptyStubSpan(), startFrom, startFrom + substring.length(), 0);

                    titleAnimateInLayout = new StaticLayout(inStr, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0, false);
                    if (attached) titleAnimateInLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateInLayoutEmojis, titleAnimateInLayout);
                    titleAnimateStableLayout = new StaticLayout(stabeStr, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0, false);
                    if (attached) titleAnimateStableLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateStableLayoutEmojis, titleAnimateStableLayout);
                    animateTextChange = true;
                    animateTextChangeOut = animateOut;
                    titleXOffset = startFrom == 0 ? 0 : -titleAnimateStableLayout.getPrimaryHorizontal(startFrom);
                    animateFromTitleWidth = lastTitleWidth;
                    titleAnimateOutLayout = null;
                    AnimatedEmojiSpan.release(this, titleAnimateOutLayoutEmojis);
                    changed = true;
                } else {
                    titleAnimateInLayout = new StaticLayout(currentTab.title, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0, false);
                    if (attached) titleAnimateInLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateInLayoutEmojis, titleAnimateInLayout);
                    titleAnimateOutLayout = new StaticLayout(lastTitle, textPaint, dp(400), Layout.Alignment.ALIGN_NORMAL, 1.0f, 0, false);
                    if (attached) titleAnimateOutLayoutEmojis = AnimatedEmojiSpan.update(currentTab.noanimate ? AnimatedEmojiDrawable.CACHE_TYPE_NOANIMATE_FOLDER : AnimatedEmojiDrawable.CACHE_TYPE_MESSAGES, this, titleAnimateOutLayoutEmojis, titleAnimateOutLayout);
                    titleAnimateStableLayout = null;
                    AnimatedEmojiSpan.release(this, titleAnimateStableLayoutEmojis);
                    animateTextChange = true;
                    titleXOffset = 0;
                    animateFromTitleWidth = lastTitleWidth;
                    changed = true;
                }
            }

            if (!compactActive && (tabWidth != lastTabWidth || getMeasuredWidth() != lastWidth)) {
                animateTabWidth = true;
                animateFromTabWidth = lastTabWidth;
                animateFromWidth = lastWidth;
                changed = true;
            }

            return changed;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setSelected(currentTab != null && selectedTabId != -1 && currentTab.id == selectedTabId);
            info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, LocaleController.getString(R.string.AccDescrOpenMenu2)));
            if (currentTab != null) {
                StringBuilder sb = new StringBuilder();
                sb.append(currentTab.title);
                int unread = currentTab != null ? currentTab.counter : 0;
                if (unread > 0) {
                    sb.append("\n");
                    sb.append(LocaleController.formatPluralString("AccDescrUnreadCount", unread));
                }
                info.setContentDescription(sb);
            }
        }

        public void clearTransitionParams() {
            animateChange = false;
            animateTabCounter = false;
            animateCounterChange = false;
            animateTextChange = false;
            animateTextX = false;
            animateTabWidth = false;
            changeAnimator = null;
            invalidate();
        }

        public void shakeLockIcon(float x, int num) {
            if (num == 6) {
                locIconXOffset = 0;
                return;
            }
            AnimatorSet animatorSet = new AnimatorSet();
            ValueAnimator animator = ValueAnimator.ofFloat(0, dp(x));
            animator.addUpdateListener(animation -> {
                locIconXOffset = (float) animation.getAnimatedValue();
                invalidate();
            });
            animatorSet.playTogether(animator);
            animatorSet.setDuration(50);
            animatorSet.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    shakeLockIcon(num == 5 ? 0 : -x, num + 1);
                    locIconXOffset = 0;
                    invalidate();
                }
            });
            animatorSet.start();
        }
    }

    public final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textCounterPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint compactCounterPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint deletePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint counterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ColorFilter emojiColorFilter = new PorterDuffColorFilter(0, PorterDuff.Mode.SRC_IN);

    private final ArrayList<Tab> tabs = new ArrayList<>();

    private boolean isEditing;
    private long lastEditingAnimationTime;
    private boolean editingForwardAnimation;
    private float editingAnimationProgress;
    private float editingStartAnimationProgress;

    private AnimatorSet colorChangeAnimator;

    private boolean orderChanged;

    private boolean ignoreLayout;

    private final RecyclerListView listView;
    private final int listViewPaddingH;
    private final LinearLayoutManager layoutManager;
    private final ListAdapter adapter;

    private FilterTabsViewDelegate delegate;

    private int currentPosition;
    private int selectedTabId = -1;
    private int allTabsWidth;

    private int additionalTabWidth;
    private int extraTabWidth;
    private boolean oriGramFolderPresentationEnabled, oriGramCompact, compactActive;
    private int oriGramMode;
    private boolean oriGramCounterVisible = true, oriGramCounterUnmutedOnly;
    private int oriGramNamePosition = OriGramFolderLayout.RIGHT, oriGramCounterPosition = OriGramFolderLayout.RIGHT;

    private boolean usesCustomFolderArrangement() {
        return oriGramFolderPresentationEnabled && !isEditing
                && (oriGramMode != OriGramFolderLayout.TEXT || !oriGramCounterVisible
                || oriGramCounterPosition != OriGramFolderLayout.RIGHT);
    }

    private int displayedCounter(int id) {
        int total = delegate.getTabCounter(id);
        int unmuted = delegate.getUnmutedTabCounter(id);
        if (total < 0 || unmuted < 0 || !oriGramFolderPresentationEnabled || isEditing || !oriGramCounterUnmutedOnly) return total;
        return Math.max(0, Math.min(total, unmuted));
    }

    private int folderBadgeColor(Tab tab, int fallback) {
        if (!oriGramFolderPresentationEnabled || isEditing || tab.unmutedCounter < 0) return fallback;
        return Theme.getColor(tab.unmutedCounter > 0 ? Theme.key_chats_tabUnreadActiveBackground
                : Theme.key_chats_tabUnreadUnactiveBackground, resourcesProvider);
    }

    private boolean compactBadge() {
        return oriGramMode != OriGramFolderLayout.TEXT && oriGramCounterPosition >= OriGramFolderLayout.TOP_LEFT;
    }

    public int getFolderBarHeightDp() {
        return oriGramFolderPresentationEnabled && !isEditing && oriGramMode == OriGramFolderLayout.TEXT_AND_ICONS
                && (oriGramNamePosition == OriGramFolderLayout.TOP || oriGramNamePosition == OriGramFolderLayout.BOTTOM)
                ? 50 : TABS_HEIGHT_DP;
    }

    private int effectiveFolderMode() {
        return oriGramFolderPresentationEnabled && !isEditing ? oriGramMode : OriGramFolderLayout.TEXT;
    }

    private boolean usesCompactIconCounter() {
        return false; // Legacy counter branch; independent geometry handles all corner badges.
    }

    private boolean usesOriGramFolderGeometry() {
        return oriGramFolderPresentationEnabled && !isEditing
                && (oriGramMode != OriGramFolderLayout.TEXT || oriGramCompact);
    }

    private int folderIconSize() {
        // A corner counter is an overlay, not part of the icon's measurement.
        return dp(FOLDER_ICON_SIZE_DP);
    }

    private boolean hasOriGramFolderIcons() {
        return oriGramFolderPresentationEnabled && effectiveFolderMode() != OriGramFolderLayout.TEXT;
    }

    private float regularTabPaddingDp() {
        return hasOriGramFolderIcons() ? FOLDER_TAB_PADDING_WIDTH : TAB_PADDING_WIDTH;
    }

    private int horizontalTabPadding(Tab tab) {
        return compactActive ? tab.compactPadding : dp(regularTabPaddingDp()) + additionalTabWidth;
    }

    public void setOriGramFolderPresentationEnabled(boolean enabled) {
        if (oriGramFolderPresentationEnabled == enabled) return;
        oriGramFolderPresentationEnabled = enabled;
        refreshOriGramFolderPresentation();
    }

    public void refreshOriGramFolderPresentation() {
        int mode = oriGramFolderPresentationEnabled ? SharedConfig.getOriGramFolderMode() : OriGramFolderLayout.TEXT;
        boolean compact = oriGramFolderPresentationEnabled;
        boolean counter = SharedConfig.isOriGramFolderCounterVisible();
        boolean unmutedOnly = SharedConfig.isOriGramFolderCounterUnmutedOnly();
        int namePosition = SharedConfig.getOriGramFolderNamePosition();
        int counterPosition = SharedConfig.getOriGramFolderCounterPosition();
        if (oriGramMode == mode && oriGramCompact == compact && oriGramCounterVisible == counter
                && oriGramNamePosition == namePosition && oriGramCounterPosition == counterPosition
                && oriGramCounterUnmutedOnly == unmutedOnly) {
            invalidate(); // Selector style changes do not affect tab geometry.
            return;
        }
        oriGramMode = mode;
        oriGramCompact = compact;
        oriGramCounterVisible = counter;
        oriGramCounterUnmutedOnly = unmutedOnly;
        oriGramNamePosition = namePosition;
        oriGramCounterPosition = counterPosition;
        invalidateOriGramFolderPresentation();
    }

    private void invalidateOriGramFolderPresentation() {
        Tab first = findDefaultTab();
        if (first != null) first.setTitle(LocaleController.getString(R.string.FilterAllChats), null, false);
        allTabsWidth = 0;
        for (Tab tab : tabs) {
            tab.cachedGeometry = null;
            allTabsWidth += tab.getWidth(true) + dp(regularTabPaddingDp());
        }
        for (int i = 0; i < listView.getChildCount(); i++) {
            if (!(listView.getChildAt(i) instanceof TabView)) continue;
            TabView view = (TabView) listView.getChildAt(i);
            if (view.changeAnimator != null) {
                view.changeAnimator.removeAllListeners();
                view.changeAnimator.removeAllUpdateListeners();
                view.changeAnimator.cancel();
            }
            view.clearTransitionParams();
            view.currentText = null;
            view.lastTitle = null;
            view.releaseCustomFolderLayouts();
        }
        adapter.notifyDataSetChanged();
        requestLayout();
        invalidate();
    }

    /** Recalculate on measured width, counter changes and screen rotation. */
    private void measureOriGramTabs(int available) {
        Tab first = findDefaultTab();
        if (first != null) first.setTitle(LocaleController.getString(R.string.FilterAllChats), null, false);
        int[] widths = new int[tabs.size()];
        int regularTotal = 0;
        for (int i = 0; i < widths.length; i++) {
            widths[i] = tabs.get(i).getWidth(false);
            regularTotal += widths[i] + dp(regularTabPaddingDp());
        }
        allTabsWidth = regularTotal;
        boolean tryCompact = oriGramFolderPresentationEnabled && oriGramCompact && !isEditing;
        int[] fitted = tryCompact ? OriGramFolderLayout.fit(available, widths, dp(hasOriGramFolderIcons() ? 8 : 12), dp(44)) : null;
        if (first != null && effectiveFolderMode() != OriGramFolderLayout.ICONS
                && fitted == null && regularTotal > available) {
            int index = tabs.indexOf(first);
            first.setTitle(LocaleController.getString(R.string.FilterAllChatsShort), null, false);
            int shortWidth = first.getWidth(false);
            regularTotal += shortWidth - widths[index];
            widths[index] = shortWidth;
            if (tryCompact) fitted = OriGramFolderLayout.fit(available, widths, dp(hasOriGramFolderIcons() ? 8 : 12), dp(44));
        }
        boolean wasCompact = compactActive;
        compactActive = fitted != null;
        int prevExtra = additionalTabWidth;
        additionalTabWidth = compactActive ? 0
                : first != null ? Math.max(0, (available - regularTotal) / tabs.size()) : extraTabWidth;
        boolean changed = wasCompact != compactActive || prevExtra != additionalTabWidth;
        for (int i = 0; i < widths.length; i++) {
            Tab tab = tabs.get(i);
            changed |= tab.lastMeasuredContentWidth != widths[i];
            tab.lastMeasuredContentWidth = widths[i];
            if (compactActive) {
                changed |= tab.compactPadding != fitted[i];
                tab.compactPadding = fitted[i];
            }
        }
        if (changed) {
            ignoreLayout = true;
            RecyclerView.ItemAnimator animator = listView.getItemAnimator();
            listView.setItemAnimator(null);
            adapter.notifyDataSetChanged();
            listView.setItemAnimator(animator);
            ignoreLayout = false;
        }
        if (wasCompact != compactActive) {
            scrollingToChild = -1;
            listView.stopScroll();
            layoutManager.scrollToPositionWithOffset(compactActive ? 0
                    : Math.max(0, Math.min(currentPosition, tabs.size() - 1)), 0);
        }
        updateTabsWidths();
        invalidated = false;
    }

    /** extra width added to every tab (and its selector) when there is no "All Chats" tab to spread them */
    public void setExtraTabWidth(int width) {
        if (extraTabWidth != width) {
            extraTabWidth = width;
            requestLayout();
        }
    }

    // When every folder fits, the list is a fixed tab strip rather than a scroll surface.
    private boolean fixedFolderStrip, folderTouchCandidate, folderTouchDragging, folderTouchSettling;
    private float folderTouchX, folderTouchY;
    private int folderTouchPointer = -1;
    private final OriGramGestureFollow folderTouchFollow = new OriGramGestureFollow(0f, .002f, value -> invalidate());

    private boolean canDragFixedFolderStrip() {
        return fixedFolderStrip && isEnabled() && !isEditing && tabs.size() > 1
                && delegate != null && delegate.canPerformActions() && !delegate.isTabMenuVisible()
                && manualScrollingToPosition == -1;
    }

    private float fixedFolderCenter(int index) {
        return folderSelectorCenter(index, 0f);
    }

    private float fixedFolderPosition(float x) {
        x -= listView.getLeft();
        int last = tabs.size() - 1;
        if (last <= 0 || x <= fixedFolderCenter(0)) return 0f;
        for (int i = 0; i < last; i++) {
            float a = fixedFolderCenter(i), b = fixedFolderCenter(i + 1);
            if (x <= b) return i + (x - a) / Math.max(1f, b - a);
        }
        return last;
    }

    private void endFixedFolderTouch(boolean commit, float x) {
        final boolean wasDragging = folderTouchDragging;
        folderTouchCandidate = folderTouchDragging = false;
        folderTouchPointer = -1;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (!wasDragging) return;
        int target = commit && canDragFixedFolderStrip()
                ? Math.round(fixedFolderPosition(x)) : currentPosition;
        if (target >= 0 && target < tabs.size() && target != currentPosition && commit
                && canDragFixedFolderStrip()) {
            scrollToTab(tabs.get(target), target);
        }
        folderTouchSettling = true;
        folderTouchFollow.setTarget(currentPosition);
        invalidate();
    }

    private void clearFixedFolderTouch() {
        if (folderTouchCandidate || folderTouchDragging) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }
        folderTouchCandidate = folderTouchDragging = folderTouchSettling = false;
        folderTouchPointer = -1;
        folderTouchFollow.stop();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            folderTouchCandidate = canDragFixedFolderStrip()
                    && event.getY() >= listView.getTop() && event.getY() < listView.getBottom();
            folderTouchDragging = false;
            if (folderTouchCandidate) {
                folderTouchPointer = event.getPointerId(0);
                folderTouchX = event.getX();
                folderTouchY = event.getY();
                // The outer DialogsActivity also recognizes horizontal page swipes.
                // A gesture begun on this fitted strip belongs to the strip.
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            }
        }
        if (folderTouchCandidate && action == MotionEvent.ACTION_MOVE) {
            int index = event.findPointerIndex(folderTouchPointer);
            if (index >= 0 && canDragFixedFolderStrip()) {
                float x = event.getX(index), y = event.getY(index);
                float dx = Math.abs(x - folderTouchX), dy = Math.abs(y - folderTouchY);
                int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (!folderTouchDragging && dx > slop && dx > dy) {
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    listView.stopScroll();
                    listView.hideSelector(true);
                    if (!folderTouchSettling) {
                        float start = animatingIndicator
                                ? lerp(previousPosition, currentPosition, animatingIndicatorProgress) : currentPosition;
                        folderTouchFollow.snap(Math.max(0, start));
                    }
                    folderTouchSettling = false;
                    folderTouchDragging = true;
                } else if (!folderTouchDragging && dy > slop && dy >= dx) {
                    endFixedFolderTouch(false, x);
                }
                if (folderTouchDragging) {
                    folderTouchFollow.setTarget(fixedFolderPosition(x));
                    return true;
                }
            } else {
                boolean handled = folderTouchDragging;
                endFixedFolderTouch(false, 0f);
                if (handled) return true;
            }
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_POINTER_DOWN) {
            boolean handled = folderTouchDragging;
            if (folderTouchCandidate || handled) endFixedFolderTouch(action == MotionEvent.ACTION_UP, event.getX());
            if (handled) return true;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onDetachedFromWindow() {
        clearFixedFolderTouch();
        super.onDetachedFromWindow();
    }

    private boolean animatingIndicator;
    private long folderSelectorFrameTime;
    private float folderSelectorCenter, folderSelectorStretch;
    private float animatingIndicatorProgress;
    private int manualScrollingToPosition = -1;
    private int manualScrollingToId = -1;

    private int scrollingToChild = -1;
    private final GradientDrawable selectorDrawable;
    private final Paint folderSelectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int tabLineColorKey = Theme.key_actionBarTabLine;
    private int activeTextColorKey = Theme.key_actionBarTabActiveText;
    private int unactiveTextColorKey = Theme.key_actionBarTabUnactiveText;
    private int selectorColorKey = Theme.key_actionBarTabSelector;
    private int backgroundColorKey = Theme.key_actionBarDefault;
    private int aTabLineColorKey = -1;
    private int aActiveTextColorKey = -1;
    private int aUnactiveTextColorKey = -1;
    private int aBackgroundColorKey = -1;

    private int prevLayoutWidth;

    private boolean invalidated;

    private final CubicBezierInterpolator interpolator = CubicBezierInterpolator.EASE_OUT_QUINT;

    private final SparseIntArray positionToId = new SparseIntArray(5);
    private final SparseIntArray positionToStableId = new SparseIntArray(5);
    private final SparseIntArray idToPosition = new SparseIntArray(5);
    private final SparseIntArray positionToWidth = new SparseIntArray(5);
    private final SparseIntArray positionToCount = new SparseIntArray(5);
    private final SparseIntArray positionToX = new SparseIntArray(5);

    private boolean animationRunning;
    private long lastAnimationTime;
    private float animationTime;
    private float animationStartProgress;
    private float indicatorDuration = 320f;
    private int pendingFolderStableId = -1;
    private int previousPosition;
    private int previousId;
    DefaultItemAnimator itemAnimator;
    private Drawable lockDrawable;
    private int lockDrawableColor;

    private final Runnable animationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!animatingIndicator) {
                return;
            }
            long newTime = SystemClock.elapsedRealtime();
            long dt = (newTime - lastAnimationTime);
            if (dt > 17) {
                dt = 17;
            }
            lastAnimationTime = newTime;
            animationTime = Math.min(1f, animationTime + Math.max(0, dt)
                    / (pendingFolderStableId != -1 ? 75f : indicatorDuration));
            final float progress = lerp(animationStartProgress, 1f, interpolator.getInterpolation(animationTime));
            setAnimationIdicatorProgress(progress);
            if (animationTime < 1f && animatingIndicator) {
                AndroidUtilities.runOnUIThread(animationRunnable);
            } else {
                // Progress 1 already commits the destination in the delegate.
                // Do not call it again after starting a pending transition.
                if (animatingIndicator && progress < 1f) setAnimationIdicatorProgress(1f);
                animatingIndicator = false;
                setEnabled(true);
                runPendingFolderSelection();
            }
        }
    };

    private float animationValue;
    private final Property<FilterTabsView, Float> COLORS = new AnimationProperties.FloatProperty<FilterTabsView>("animationValue") {
        @Override
        public void setValue(FilterTabsView object, float value) {
            animationValue = value;

            int color1 = Theme.getColor(tabLineColorKey, resourcesProvider);
            int color2 = Theme.getColor(aTabLineColorKey, resourcesProvider);
            selectorDrawable.setColor(ColorUtils.blendARGB(color1, color2, value));

            listView.invalidateViews();
            listView.invalidate();
            object.invalidate();
        }

        @Override
        public Float get(FilterTabsView object) {
            return animationValue;
        }
    };

    public FilterTabsView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        textCounterPaint.setTextSize(dpf2(11f));
        textCounterPaint.setTypeface(AndroidUtilities.bold());
        compactCounterPaint.setTextSize(dpf2(10f));
        compactCounterPaint.setTypeface(AndroidUtilities.bold());
        textPaint.setTextSize(dpf2(14f));
        textPaint.setTypeface(AndroidUtilities.bold());
        deletePaint.setStyle(Paint.Style.STROKE);
        deletePaint.setStrokeCap(Paint.Cap.ROUND);
        deletePaint.setStrokeWidth(dp(1.5f));

        selectorDrawable = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, null);
        float rad = AndroidUtilities.dpf2(14);
        selectorDrawable.setCornerRadii(new float[]{rad, rad, rad, rad, rad, rad, rad, rad});
        selectorDrawable.setColor(Theme.getColor(tabLineColorKey, resourcesProvider));

        setHorizontalScrollBarEnabled(false);
        listView = new RecyclerListView(context) {
            @Override
            public void setOverScrollMode(int mode) {
                super.setOverScrollMode(fixedFolderStrip ? View.OVER_SCROLL_NEVER : mode);
            }

            @Override
            public void setAlpha(float alpha) {
                super.setAlpha(alpha);
                FilterTabsView.this.invalidate();
            }

            @Override
            protected boolean allowSelectChildAtPosition(View child) {
                return FilterTabsView.this.isEnabled() && delegate.canPerformActions();
            }

            @Override
            protected void dispatchDraw(@NonNull Canvas canvas) {
                // drawSelector(canvas);
                super.dispatchDraw(canvas);
            }

            @Override
            protected boolean canHighlightChildAt(View child, float x, float y) {
                if (isEditing) {
                    TabView tabView = (TabView) child;
                    int side = dp(6);
                    if (tabView.rect.left - side < x && tabView.rect.right + side > x) {
                        return false;
                    }
                }
                return super.canHighlightChildAt(child, x, y);
            }
        };
        listView.setClipChildren(false);
        itemAnimator = new DefaultItemAnimator() {

            @Override
            public void runPendingAnimations() {
                boolean removalsPending = !mPendingRemovals.isEmpty();
                boolean movesPending = !mPendingMoves.isEmpty();
                boolean changesPending = !mPendingChanges.isEmpty();
                boolean additionsPending = !mPendingAdditions.isEmpty();
                if (removalsPending || movesPending || additionsPending || changesPending) {
                    ValueAnimator valueAnimator = ValueAnimator.ofFloat(0.1f);
                    valueAnimator.addUpdateListener(valueAnimator12 -> {
                        listView.invalidate();
                        invalidate();
                    });
                    valueAnimator.setDuration(getMoveDuration());
                    valueAnimator.start();
                }
                super.runPendingAnimations();
            }

            @Override
            public boolean animateMove(RecyclerView.ViewHolder holder, ItemHolderInfo info, int fromX, int fromY, int toX, int toY) {
                if (holder.itemView instanceof TabView) {
                    final View view = holder.itemView;
                    fromX += (int) holder.itemView.getTranslationX();
                    fromY += (int) holder.itemView.getTranslationY();
                    resetAnimation(holder);
                    int deltaX = toX - fromX;
                    int deltaY = toY - fromY;
                    if (deltaX != 0) {
                        view.setTranslationX(-deltaX);
                    }
                    if (deltaY != 0) {
                        view.setTranslationY(-deltaY);
                    }

                    TabView tabView = (TabView) holder.itemView;
                    boolean animateChange = tabView.animateChange();
                    if (animateChange) {
                        tabView.changeProgress = 0;
                        tabView.animateChange = true;
                        listView.invalidate();
                        invalidate();
                    }

                    if (deltaX == 0 && deltaY == 0 && !animateChange) {
                        dispatchMoveFinished(holder);
                        return false;
                    }

                    mPendingMoves.add(new MoveInfo(holder, fromX, fromY, toX, toY));
                    return true;
                }
                return super.animateMove(holder, info, fromX, fromY, toX, toY);
            }

            @Override
            protected void animateMoveImpl(RecyclerView.ViewHolder holder, MoveInfo moveInfo) {
                super.animateMoveImpl(holder, moveInfo);
                if (holder.itemView instanceof TabView) {
                    TabView tabView = (TabView) holder.itemView;
                    if (tabView.animateChange) {
                        if (tabView.changeAnimator != null) {
                            tabView.changeAnimator.removeAllListeners();
                            tabView.changeAnimator.removeAllUpdateListeners();
                            tabView.changeAnimator.cancel();
                        }
                        ValueAnimator valueAnimator = ValueAnimator.ofFloat(0, 1f);
                        valueAnimator.addUpdateListener(valueAnimator1 -> {
                            tabView.changeProgress = (float) valueAnimator1.getAnimatedValue();
                            tabView.invalidate();
                        });
                        valueAnimator.addListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                tabView.clearTransitionParams();
                            }
                        });
                        tabView.changeAnimator = valueAnimator;
                        valueAnimator.setDuration(getMoveDuration());
                        valueAnimator.start();
                    }
                }
            }

            @Override
            public void onMoveFinished(RecyclerView.ViewHolder item) {
                super.onMoveFinished(item);
                item.itemView.setTranslationX(0);
                if (item.itemView instanceof TabView) {
                    ((TabView) item.itemView).clearTransitionParams();
                }
            }

            @Override
            public void endAnimation(RecyclerView.ViewHolder item) {
                super.endAnimation(item);
                item.itemView.setTranslationX(0);
                if (item.itemView instanceof TabView) {
                    ((TabView) item.itemView).clearTransitionParams();
                }
            }
        };
        itemAnimator.setDelayAnimations(false);
        listView.setItemAnimator(itemAnimator);
        listView.setSelectorType(9);
        listView.setSelectorRadius(6);
        ThemeBind.listSelectorColor(listView, selectorColorKey, resourcesProvider);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false) {

            @Override
            public boolean supportsPredictiveItemAnimations() {
                return true;
            }

            @Override
            public void smoothScrollToPosition(RecyclerView recyclerView, RecyclerView.State state, int position) {
                LinearSmoothScroller linearSmoothScroller = new LinearSmoothScroller(recyclerView.getContext()) {
                    @Override
                    protected void onTargetFound(View targetView, RecyclerView.State state, Action action) {
                        int dx = calculateDxToMakeVisible(targetView, getHorizontalSnapPreference());
                        if (dx > 0 || dx == 0 && targetView.getLeft() - dp(21) < 0) {
                            dx += dp(60);
                        } else if (dx < 0 || dx == 0 && targetView.getRight() + dp(21) > getMeasuredWidth()) {
                            dx -= dp(60);
                        }

                        final int dy = calculateDyToMakeVisible(targetView, getVerticalSnapPreference());
                        final int distance = (int) Math.sqrt(dx * dx + dy * dy);
                        final int time = Math.max(180, calculateTimeForDeceleration(distance));
                        if (time > 0) {
                            action.update(-dx, -dy, time, mDecelerateInterpolator);
                        }
                    }
                };
                linearSmoothScroller.setTargetPosition(position);
                startSmoothScroll(linearSmoothScroller);
            }

            @Override
            public int scrollHorizontallyBy(int dx, RecyclerView.Recycler recycler, RecyclerView.State state) {
                if (compactActive || fixedFolderStrip || delegate.isTabMenuVisible()) {
                    dx = 0;
                }
                return super.scrollHorizontallyBy(dx, recycler, state);
            }
        });
        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(new TouchHelperCallback());
        itemTouchHelper.attachToRecyclerView(listView);
        listViewPaddingH = Math.max(0, dp(23.5f - TAB_PADDING_WIDTH / 2f));
        listView.setPadding(listViewPaddingH, 0, listViewPaddingH, 0);
        listView.setClipToPadding(false);
        listView.setDrawSelectorBehind(true);
        adapter = new ListAdapter(context);
        adapter.setHasStableIds(true);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((view, position, x, y) -> {
            if (!delegate.canPerformActions()) {
                return;
            }
            TabView tabView = (TabView) view;
            if (isEditing) {
                if (position != 0) {
                    int side = dp(6);
                    if (tabView.rect.left - side < x && tabView.rect.right + side > x) {
                        delegate.onDeletePressed(tabView.currentTab.id);
                    }
                }
                return;
            }
            if (position == currentPosition && delegate != null) {
                pendingFolderStableId = -1;
                if (animatingIndicator) return;
                delegate.onSamePageSelected();
                return;
            }
            scrollToTab(tabView.currentTab, position);
        });
        listView.setOnItemLongClickListener((view, position) -> {
            if (!delegate.canPerformActions() || isEditing || !delegate.didSelectTab((TabView) view, position == currentPosition)) {
                return false;
            }
            listView.hideSelector(true);
            return true;
        });
        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                listView.invalidate();
                invalidate();
            }
        });
        listView.setAdaptiveOverScroll();
        addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, TABS_HEIGHT_DP, Gravity.TOP));
    }

    // "Show All Chats" banner under the tabs, in the same glass pill, while a tab shows only unread chats
    public static final int TABS_HEIGHT_DP = 36;
    public static final int UNREAD_ONLY_BANNER_HEIGHT_DP = 48;

    private UnreadOnlyBanner unreadOnlyBanner;
    private boolean unreadOnlyBannerVisible;
    private float unreadOnlyBannerProgress;
    private ValueAnimator unreadOnlyBannerAnimator;
    private Runnable onUnreadOnlyBannerClick;
    private Runnable onUnreadOnlyBannerHeightChanged;

    private class UnreadOnlyBanner extends FrameLayout {
        private final ImageView iconView;
        private final TextView titleView;
        private final TextView subtitleView;

        UnreadOnlyBanner(Context context) {
            super(context);
            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER);
            iconView.setImageResource(R.drawable.msg_markunread);
            addView(iconView, LayoutHelper.createFrame(48, 48, Gravity.LEFT | Gravity.CENTER_VERTICAL, 6, 0, 0, 0));

            final LinearLayout textLayout = new LinearLayout(context);
            textLayout.setOrientation(LinearLayout.VERTICAL);
            textLayout.setGravity(Gravity.CENTER_HORIZONTAL);

            titleView = new TextView(context);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            titleView.setTypeface(AndroidUtilities.bold());
            titleView.setSingleLine();
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            titleView.setText(LocaleController.getString(R.string.FilterShowAllChats));
            textLayout.addView(titleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));

            subtitleView = new TextView(context);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            subtitleView.setSingleLine();
            subtitleView.setEllipsize(TextUtils.TruncateAt.END);
            subtitleView.setText(LocaleController.getString(R.string.FilterUnreadOnlyShown));
            textLayout.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 1, 0, 0));

            addView(textLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 56, 0, 56, 0));

            setContentDescription(LocaleController.getString(R.string.FilterShowAllChats) + ", " + LocaleController.getString(R.string.FilterUnreadOnlyShown));
            setOnClickListener(v -> {
                if (unreadOnlyBannerVisible && onUnreadOnlyBannerClick != null) {
                    onUnreadOnlyBannerClick.run();
                }
            });
            updateColors();
        }

        void updateColors() {
            final int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
            iconView.setColorFilter(new PorterDuffColorFilter(textColor, PorterDuff.Mode.SRC_IN));
            titleView.setTextColor(textColor);
            subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
            setBackground(Theme.getSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), false));
        }
    }

    public void setOnUnreadOnlyBannerListeners(Runnable onClick, Runnable onHeightChanged) {
        onUnreadOnlyBannerClick = onClick;
        onUnreadOnlyBannerHeightChanged = onHeightChanged;
    }

    public void setUnreadOnlyBannerVisible(boolean visible, boolean animated) {
        if (unreadOnlyBannerVisible == visible && (animated || unreadOnlyBannerAnimator == null)) {
            return;
        }
        unreadOnlyBannerVisible = visible;
        if (visible && unreadOnlyBanner == null) {
            unreadOnlyBanner = new UnreadOnlyBanner(getContext());
            addView(unreadOnlyBanner, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, UNREAD_ONLY_BANNER_HEIGHT_DP, Gravity.TOP, 0, TABS_HEIGHT_DP, 0, 0));
        }
        if (unreadOnlyBannerAnimator != null) {
            unreadOnlyBannerAnimator.cancel();
            unreadOnlyBannerAnimator = null;
        }
        final float to = visible ? 1f : 0f;
        if (!animated || unreadOnlyBannerProgress == to) {
            setUnreadOnlyBannerProgress(to);
            return;
        }
        unreadOnlyBannerAnimator = ValueAnimator.ofFloat(unreadOnlyBannerProgress, to);
        unreadOnlyBannerAnimator.addUpdateListener(a -> setUnreadOnlyBannerProgress((float) a.getAnimatedValue()));
        unreadOnlyBannerAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (unreadOnlyBannerAnimator == animation) {
                    unreadOnlyBannerAnimator = null;
                }
            }
        });
        unreadOnlyBannerAnimator.setDuration(320);
        unreadOnlyBannerAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        unreadOnlyBannerAnimator.start();
    }

    private void setUnreadOnlyBannerProgress(float progress) {
        if (unreadOnlyBannerProgress == progress) {
            return;
        }
        unreadOnlyBannerProgress = progress;
        if (unreadOnlyBanner != null) {
            unreadOnlyBanner.setAlpha(progress);
            unreadOnlyBanner.setVisibility(progress > 0 ? VISIBLE : GONE);
            unreadOnlyBanner.setClickable(unreadOnlyBannerVisible);
        }
        requestLayout();
        invalidate();
        if (onUnreadOnlyBannerHeightChanged != null) {
            onUnreadOnlyBannerHeightChanged.run();
        }
    }

    public boolean isUnreadOnlyBannerVisible() {
        return unreadOnlyBannerVisible;
    }

    /** the animated extra height of the pill taken by the banner, px */
    public float getUnreadOnlyBannerHeight() {
        return dp(UNREAD_ONLY_BANNER_HEIGHT_DP) * unreadOnlyBannerProgress;
    }

    public void setDelegate(FilterTabsViewDelegate filterTabsViewDelegate) {
        delegate = filterTabsViewDelegate;
    }

    public boolean isAnimatingIndicator() {
        return animatingIndicator;
    }

    public void stopAnimatingIndicator() {
        animatingIndicator = false;
        AndroidUtilities.cancelRunOnUIThread(animationRunnable);
        setEnabled(true);
        // Keep any remaining deformation for its short, continuous settle.
        invalidate();
    }

    BlurredBackgroundDrawable blurredBackgroundDrawable;

    public void setBlurredBackground(BlurredBackgroundDrawable drawable) {
        setBackground(blurredBackgroundDrawable = drawable);
    }

    public void scrollToTab(Tab tab, int position) {
        if (tab.isLocked) {
            if (delegate != null) {
                delegate.onPageSelected(tab, false);
            }
            return;
        }
        if (animatingIndicator && oriGramFolderPresentationEnabled && !isEditing) {
            if (position == currentPosition) {
                pendingFolderStableId = -1;
                return;
            }
            if (position == previousPosition && delegate != null && delegate.onPageSelectionReversed(tab)) {
                pendingFolderStableId = -1;
                previousPosition = currentPosition;
                previousId = selectedTabId;
                currentPosition = position;
                selectedTabId = tab.id;
                animationStartProgress = 1f - animatingIndicatorProgress;
                animationTime = 0f;
                indicatorDuration = Math.max(90f, 320f * (1f - animationStartProgress));
                lastAnimationTime = SystemClock.elapsedRealtime();
                setAnimationIdicatorProgress(animationStartProgress);
                scrollToChild(position);
                return;
            }
            // Only two live list pages exist. Finish their handoff quickly
            // before recycling the now hidden page for the latest target.
            pendingFolderStableId = positionToStableId.get(position, -1);
            scrollToChild(position);
            return;
        }
        boolean scrollingForward = currentPosition < position;
        scrollingToChild = -1;
        previousPosition = currentPosition;
        previousId = selectedTabId;
        currentPosition = position;
        selectedTabId = tab.id;

        if (animatingIndicator) {
            AndroidUtilities.cancelRunOnUIThread(animationRunnable);
            animatingIndicator = false;
        }

        animationTime = 0;
        animationStartProgress = 0f;
        indicatorDuration = 320f;
        pendingFolderStableId = -1;
        lastAnimationTime = SystemClock.elapsedRealtime();
        animatingIndicatorProgress = 0;
        animatingIndicator = true;
        setEnabled(oriGramFolderPresentationEnabled && !isEditing);

        AndroidUtilities.runOnUIThread(animationRunnable, 16);

        if (delegate != null) {
            delegate.onPageSelected(tab, scrollingForward);
        }
        scrollToChild(position);
    }

    private void runPendingFolderSelection() {
        final int stableId = pendingFolderStableId;
        pendingFolderStableId = -1;
        if (stableId == -1 || isEditing || delegate == null || !delegate.canPerformActions()) return;
        for (int i = 0; i < tabs.size(); i++) {
            if (positionToStableId.get(i, -1) == stableId && i != currentPosition) {
                scrollToTab(tabs.get(i), i);
                return;
            }
        }
    }

    public void selectFirstTab() {
        if (tabs.isEmpty()) {
            return;
        }
        scrollToTab(tabs.get(0), 0);
    }

    public boolean isFirstTab() {
        return currentPosition <= 0;
    }

    public void selectLastTab() {
        if (tabs.isEmpty()) {
            return;
        }
        scrollToTab(tabs.get(tabs.size() - 1), tabs.size() - 1);
    }

    public void setAnimationIdicatorProgress(float value) {
        animatingIndicatorProgress = value;
        listView.invalidateViews();
        listView.invalidate();
        invalidate();
        if (delegate != null) {
            delegate.onPageScrolled(value);
        }
    }

    public Drawable getSelectorDrawable() {
        return selectorDrawable;
    }

    public RecyclerListView getTabsContainer() {
        return listView;
    }

    public int getNextPageId(boolean forward) {
        return getNextPageId(forward, false);
    }

    public int getNextPageId(boolean forward, boolean loop) {
        int position = currentPosition + (forward ? 1 : -1);
        if (loop && tabs.size() > 1 && currentPosition >= 0 && currentPosition < tabs.size()) {
            if (position < 0) position = tabs.size() - 1;
            else if (position >= tabs.size()) position = 0;
        }
        return positionToId.get(position, -1);
    }

    public void removeTabs() {
        pendingFolderStableId = -1;
        resetFolderSelectorMotion();
        tabs.clear();
        positionToId.clear();
        positionToStableId.clear();
        idToPosition.clear();
        positionToWidth.clear();
        positionToCount.clear();
        positionToX.clear();
        allTabsWidth = 0;
    }

    public boolean hasTab(int id) {
        return idToPosition.get(id, -1) != -1;
    }

    public void resetTabId() {
        selectedTabId = -1;
    }

    public CharSequence text(String t, ArrayList<TLRPC.MessageEntity> e)  {
        CharSequence title = new SpannableStringBuilder(t);
        title = Emoji.replaceEmoji(title, textPaint.getFontMetricsInt(), false);
        title = MessageObject.replaceAnimatedEmoji(title, e, textPaint.getFontMetricsInt());
        return title;
    }

    public void addTab(int id, int stableId, String text, ArrayList<TLRPC.MessageEntity> entities, boolean noanimate, boolean isDefault, boolean isLocked) {
        addTab(id, stableId, text, entities, noanimate, isDefault, isLocked, oriGramFolderIcon(0, isDefault));
    }

    public void addTab(int id, int stableId, String text, ArrayList<TLRPC.MessageEntity> entities, boolean noanimate, boolean isDefault, boolean isLocked, int iconRes) {
        addTab(id, stableId, text, entities, noanimate, isDefault, isLocked, iconRes, "");
    }

    public void addTab(int id, int stableId, String text, ArrayList<TLRPC.MessageEntity> entities, boolean noanimate, boolean isDefault, boolean isLocked, int iconRes, String iconChoice) {
        int position = tabs.size();
        if (position == 0 && selectedTabId == -1) {
            selectedTabId = id;
        }
        positionToId.put(position, id);
        positionToStableId.put(position, stableId);
        idToPosition.put(id, position);
        if (selectedTabId != -1 && selectedTabId == id) {
            currentPosition = position;
        }

        Tab tab = new Tab(id, text(text, entities), noanimate);
        tab.oriGramIconRes = isDefault ? R.drawable.origram_filter_all : iconRes;
        tab.oriGramIconChoice = isDefault ? "" : validFolderIconChoice(iconChoice);
        tab.isDefault = isDefault;
        tab.isLocked = isLocked;
        allTabsWidth += tab.getWidth(true) + dp(regularTabPaddingDp());
        tabs.add(tab);
    }

    public void addTab(int id, int stableId, CharSequence text, boolean noanimate, boolean isDefault, boolean isLocked) {
        int position = tabs.size();
        if (position == 0 && selectedTabId == -1) {
            selectedTabId = id;
        }
        positionToId.put(position, id);
        positionToStableId.put(position, stableId);
        idToPosition.put(id, position);
        if (selectedTabId != -1 && selectedTabId == id) {
            currentPosition = position;
        }

        Tab tab = new Tab(id, text, noanimate);
        tab.oriGramIconRes = oriGramFolderIcon(0, isDefault);
        tab.isDefault = isDefault;
        tab.isLocked = isLocked;
        allTabsWidth += tab.getWidth(true) + dp(regularTabPaddingDp());
        tabs.add(tab);
    }

    public int getTabsCount() {
        return tabs.size();
    }

    public Tab getTab(int i) {
        if (i < 0 || i >= getTabsCount()) {
            return null;
        }
        return tabs.get(i);
    }

    public void finishAddingTabs(boolean animated) {
        listView.setItemAnimator(animated ? itemAnimator : null);
        adapter.notifyDataSetChanged();
    }

    public void setColors(int line, int active, int unactive, int selector, int background) {
        tabLineColorKey = line;
        backgroundColorKey = background;
        activeTextColorKey = active;
        unactiveTextColorKey = unactive;
        selectorDrawable.setColor(Theme.getColor(tabLineColorKey, resourcesProvider));
        ThemeBind.listSelectorColor(listView, selector, resourcesProvider);

        listView.invalidateViews();
        listView.invalidate();
        invalidate();
    }

    public void animateColorsTo(int line, int active, int unactive, int selector, int background) {
        if (colorChangeAnimator != null) {
            colorChangeAnimator.cancel();
        }
        aTabLineColorKey = line;
        aActiveTextColorKey = active;
        aUnactiveTextColorKey = unactive;
        aBackgroundColorKey = background;
        selectorColorKey = selector;
        ThemeBind.listSelectorColor(listView, selectorColorKey, resourcesProvider);

        colorChangeAnimator = new AnimatorSet();
        colorChangeAnimator.playTogether(ObjectAnimator.ofFloat(this, COLORS, 0.0f, 1.0f));
        colorChangeAnimator.setDuration(320);
        colorChangeAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                tabLineColorKey = aTabLineColorKey;
                backgroundColorKey = aBackgroundColorKey;
                activeTextColorKey = aActiveTextColorKey;
                unactiveTextColorKey = aUnactiveTextColorKey;
                aTabLineColorKey = -1;
                aActiveTextColorKey = -1;
                aUnactiveTextColorKey = -1;
                aBackgroundColorKey = -1;
            }
        });
        colorChangeAnimator.start();
    }

    public int getCurrentTabId() {
        return selectedTabId;
    }

    public int getFirstTabId() {
        return positionToId.get(0, 0);
    }

    public int getLastTabId() {
        return positionToId.get(getTabsCount() - 1, 0);
    }

    public int getSelectorColorKey() {
        return selectorColorKey;
    }

    private void updateTabsWidths() {
        positionToX.clear();
        positionToWidth.clear();
        positionToCount.clear();
        int xOffset = listViewPaddingH;
        for (int a = 0, N = tabs.size(); a < N; a++) {
            int tabWidth = tabs.get(a).getWidth(false);
            positionToWidth.put(a, tabWidth);
            positionToCount.put(a, tabs.get(a).counter);
            Tab tab = tabs.get(a);
            positionToX.put(a, xOffset + (compactActive ? tab.compactPadding / 2 : additionalTabWidth / 2));
            xOffset += tabWidth + horizontalTabPadding(tab);
        }
    }

    @Override
    protected boolean drawChild(@NonNull Canvas canvas, View child, long drawingTime) {
        boolean result = super.drawChild(canvas, child, drawingTime);
        if (child == listView) {
            drawSelector(canvas);
        }
        long newTime = SystemClock.elapsedRealtime();
        long dt = Math.min(17, newTime - lastEditingAnimationTime);
        lastEditingAnimationTime = newTime;
        boolean invalidate = false;
        if (isEditing || editingAnimationProgress != 0.0f) {
            if (editingForwardAnimation) {
                boolean lessZero = editingAnimationProgress <= 0;
                editingAnimationProgress += dt / 420.0f;
                if (!isEditing && lessZero && editingAnimationProgress >= 0) {
                    editingAnimationProgress = 0;
                }
                if (editingAnimationProgress >= 1.0f) {
                    editingAnimationProgress = 1.0f;
                    editingForwardAnimation = false;
                }
            } else {
                boolean greaterZero = editingAnimationProgress >= 0;
                editingAnimationProgress -= dt / 420.0f;
                if (!isEditing && greaterZero && editingAnimationProgress <= 0) {
                    editingAnimationProgress = 0;
                }
                if (editingAnimationProgress <= -1.0f) {
                    editingAnimationProgress = -1.0f;
                    editingForwardAnimation = true;
                }
            }
            invalidate = true;
        }
        if (isEditing) {
            if (editingStartAnimationProgress < 1.0f) {
                editingStartAnimationProgress += dt / 180.0f;
                if (editingStartAnimationProgress > 1.0f) {
                    editingStartAnimationProgress = 1.0f;
                }
                invalidate = true;
            }
        } else if (!isEditing) {
            if (editingStartAnimationProgress > 0.0f) {
                editingStartAnimationProgress -= dt / 180.0f;
                if (editingStartAnimationProgress < 0.0f) {
                    editingStartAnimationProgress = 0.0f;
                }
                invalidate = true;
            }
        }
        if (invalidate) {
            listView.invalidateViews();
            listView.invalidate();
            invalidate();
        }
        return result;
    }

    private void resetFolderSelectorMotion() {
        folderSelectorFrameTime = 0;
        folderSelectorStretch = 0f;
    }

    private float folderSelectorWidth(int position) {
        Tab tab = tabs.get(position);
        // The extra minimum touch width (32dp) is not part of the icon artwork.
        float content = positionToWidth.get(position);
        float padding = compactActive ? tab.compactPadding : (hasOriGramFolderIcons() ? dp(FOLDER_TAB_PADDING_WIDTH) : 2f * dp(TAB_INTERNAL_PADDING)) + additionalTabWidth;
        return content + padding;
    }

    private float folderSelectorCenter(int position, float offset) {
        RecyclerView.ViewHolder holder = listView.findViewHolderForAdapterPosition(position);
        if (holder != null && holder.itemView.getWidth() > 0) {
            return holder.itemView.getX() + holder.itemView.getWidth() / 2f;
        }
        Tab tab = tabs.get(position);
        float left = positionToX.get(position) - (compactActive ? tab.compactPadding / 2 : additionalTabWidth / 2);
        return left - offset + (positionToWidth.get(position) + horizontalTabPadding(tab)) / 2f;
    }

    private int folderSelectorHalfHeight() {
        return dp(getFolderBarHeightDp() == TABS_HEIGHT_DP ? 14 : 23);
    }

    /** All selection paths share the same interpolated bounds. Only the paint changes. */
    private void drawFolderSelection(Canvas canvas, int left, int top, int right, int bottom) {
        if (right <= left || bottom <= top) return;
        int style = oriGramFolderPresentationEnabled && !isEditing
                ? SharedConfig.getOriGramFolderSelectorStyle() : SharedConfig.FOLDER_SELECTOR_FILL;
        if (style == SharedConfig.FOLDER_SELECTOR_FILL || style == SharedConfig.FOLDER_SELECTOR_FILL_OUTLINE) {
            selectorDrawable.setBounds(left, top, right, bottom);
            selectorDrawable.setAlpha(31);
            selectorDrawable.draw(canvas);
            if (style == SharedConfig.FOLDER_SELECTOR_FILL) return;
        }
        int color = Theme.getColor(tabLineColorKey, resourcesProvider);
        if (aTabLineColorKey != -1) {
            color = ColorUtils.blendARGB(color, Theme.getColor(aTabLineColorKey, resourcesProvider), animationValue);
        }
        folderSelectorPaint.setColor(color);
        if (style == SharedConfig.FOLDER_SELECTOR_OUTLINE || style == SharedConfig.FOLDER_SELECTOR_FILL_OUTLINE) {
            float stroke = dpf2(1.5f);
            float inset = stroke / 2f;
            if (right - left <= stroke || bottom - top <= stroke) return;
            float radius = Math.max(0, Math.min(dpf2(14), (Math.min(right - left, bottom - top) - stroke) / 2f));
            folderSelectorPaint.setStyle(Paint.Style.STROKE);
            folderSelectorPaint.setStrokeWidth(stroke);
            canvas.drawRoundRect(left + inset, top + inset, right - inset, bottom - inset,
                    radius, radius, folderSelectorPaint);
        } else {
            float height = Math.min(dpf2(2), bottom - top);
            float inset = Math.min(dpf2(5), (right - left) / 4f);
            folderSelectorPaint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(left + inset, bottom - height, right - inset, bottom,
                    height / 2f, height / 2f, folderSelectorPaint);
        }
    }

    private void drawFolderSelector(Canvas canvas) {
        boolean moving = animatingIndicator || manualScrollingToPosition != -1;
        int from = animatingIndicator ? previousPosition : currentPosition;
        int to = animatingIndicator ? currentPosition : moving ? manualScrollingToPosition : currentPosition;
        if (from < 0 || from >= tabs.size() || to < 0 || to >= tabs.size()) {
            resetFolderSelectorMotion();
            return;
        }
        int anchor = layoutManager.findFirstVisibleItemPosition();
        RecyclerView.ViewHolder holder = anchor < 0 ? null : listView.findViewHolderForAdapterPosition(anchor);
        if (holder == null || anchor >= tabs.size()) {
            resetFolderSelectorMotion();
            return;
        }
        Tab anchorTab = tabs.get(anchor);
        float offset = positionToX.get(anchor) - (compactActive ? anchorTab.compactPadding / 2 : additionalTabWidth / 2) - holder.itemView.getLeft();
        float progress = moving ? Math.max(0f, Math.min(1f, animatingIndicatorProgress)) : 0f;
        float center = lerp(folderSelectorCenter(from, offset), folderSelectorCenter(to, offset), progress);
        float width = lerp(folderSelectorWidth(from), folderSelectorWidth(to), progress);
        if (width <= 0f) return;
        long now = SystemClock.uptimeMillis();
        long dt = folderSelectorFrameTime == 0 ? 0 : now - folderSelectorFrameTime;
        float limit = Math.min(dpf2(18), width * .4f);
        if (dt > 0) {
            float target = moving && dt <= 80 ? Math.max(-limit, Math.min(limit, (center - folderSelectorCenter) * 32f / dt)) : 0f;
            float blend = 1f - (float) Math.exp(-Math.min(dt, 80) / 45f);
            folderSelectorStretch = lerp(folderSelectorStretch, target, blend);
        }
        folderSelectorStretch = Math.max(-limit, Math.min(limit, folderSelectorStretch));
        folderSelectorCenter = center;
        folderSelectorFrameTime = now;
        if (Math.abs(folderSelectorStretch) < .25f && !moving) resetFolderSelectorMotion();
        else if (Math.abs(folderSelectorStretch) >= .25f) postInvalidateOnAnimation();
        float stretch = Math.abs(folderSelectorStretch);
        float left = center - width / 2f - stretch * (folderSelectorStretch < 0 ? .65f : .35f);
        float right = center + width / 2f + stretch * (folderSelectorStretch > 0 ? .65f : .35f);
        canvas.save();
        canvas.translate(listView.getTranslationX(), 0);
        canvas.scale(listView.getScaleX(), 1f, listView.getPivotX() + listView.getX(), listView.getPivotY());
        int halfHeight = folderSelectorHalfHeight();
        int y = listView.getTop() + listView.getMeasuredHeight() / 2 - halfHeight;
        drawFolderSelection(canvas, Math.round(left), y, Math.round(right), y + 2 * halfHeight);
        canvas.restore();
    }

    private void drawFixedFolderTouchSelector(Canvas canvas) {
        float position = Math.max(0f, Math.min(tabs.size() - 1, folderTouchFollow.get()));
        int a = (int) position, b = Math.min(tabs.size() - 1, a + 1);
        float fraction = position - a;
        float center = lerp(fixedFolderCenter(a), fixedFolderCenter(b), fraction);
        float width = lerp(folderSelectorWidth(a), folderSelectorWidth(b), fraction);
        long now = SystemClock.uptimeMillis();
        long dt = folderSelectorFrameTime == 0 ? 0 : now - folderSelectorFrameTime;
        float limit = Math.min(dpf2(18), width * .4f);
        if (dt > 0) {
            float target = dt <= 80 ? Math.max(-limit, Math.min(limit, (center - folderSelectorCenter) * 32f / dt)) : 0f;
            folderSelectorStretch = lerp(folderSelectorStretch, target, 1f - (float)Math.exp(-Math.min(dt, 80) / 45f));
        }
        folderSelectorFrameTime = now;
        folderSelectorCenter = center;
        float stretch = Math.abs(folderSelectorStretch);
        float left = Math.max(listView.getPaddingLeft(), center - width / 2f - stretch * (folderSelectorStretch < 0 ? .65f : .35f));
        float right = Math.min(listView.getWidth() - listView.getPaddingRight(), center + width / 2f + stretch * (folderSelectorStretch > 0 ? .65f : .35f));
        int halfHeight = folderSelectorHalfHeight();
        int y = listView.getTop() + listView.getMeasuredHeight() / 2 - halfHeight;
        drawFolderSelection(canvas, Math.round(left), y, Math.round(right), y + 2 * halfHeight);
        if (stretch > .25f) postInvalidateOnAnimation();
    }

    private void drawSelector(Canvas canvas) {
        if (fixedFolderStrip && (folderTouchDragging || folderTouchSettling) && !tabs.isEmpty()) {
            if (folderTouchSettling) {
                folderTouchFollow.setTarget(currentPosition);
                if (!animatingIndicator && Math.abs(folderTouchFollow.get() - currentPosition) <= .002f) {
                    folderTouchSettling = false;
                    resetFolderSelectorMotion();
                }
            }
            if (folderTouchDragging || folderTouchSettling) {
                drawFixedFolderTouchSelector(canvas);
                return;
            }
        }
        if (usesOriGramFolderGeometry() && oriGramCompact) {
            drawFolderSelector(canvas);
            return;
        }
        resetFolderSelectorMotion();
        final int height = getMeasuredHeight();
        selectorDrawable.setAlpha((int) (255 * listView.getAlpha()));
        float indicatorX = 0;
        float indicatorWidth = 0;
        float counterVisible = 0;
        float compactSelectorPadding = 0;
        if (animatingIndicator || manualScrollingToPosition != -1) {
            int position = layoutManager.findFirstVisibleItemPosition();
            if (position != RecyclerListView.NO_POSITION) {
                RecyclerListView.ViewHolder holder = listView.findViewHolderForAdapterPosition(position);
                if (holder != null) {
                    int idx1;
                    int idx2;
                    if (animatingIndicator) {
                        idx1 = previousPosition;
                        idx2 = currentPosition;
                    } else {
                        idx1 = currentPosition;
                        idx2 = manualScrollingToPosition;
                    }
                    int prevX = positionToX.get(idx1);
                    int newX = positionToX.get(idx2);
                    int prevW = positionToWidth.get(idx1);
                    int newW = positionToWidth.get(idx2);
                    float prevH = positionToCount.get(idx1) != 0 ? 1 : 0;
                    float newH = positionToCount.get(idx2) != 0 ? 1 : 0;
                    if (compactActive && idx1 >= 0 && idx1 < tabs.size() && idx2 >= 0 && idx2 < tabs.size()) {
                        float scrollOffset = positionToX.get(position) - tabs.get(position).compactPadding / 2 - holder.itemView.getLeft();
                        indicatorX = lerp(prevX, newX, animatingIndicatorProgress) - scrollOffset;
                        compactSelectorPadding = lerp(tabs.get(idx1).compactPadding,
                                tabs.get(idx2).compactPadding, animatingIndicatorProgress) / 2f;
                    } else if (additionalTabWidth != 0) {
                        indicatorX = lerp(prevX, newX, animatingIndicatorProgress) + dp(TAB_PADDING_WIDTH / 2f);
                    } else {
                        int x = positionToX.get(position);
                        indicatorX = lerp(prevX, newX, animatingIndicatorProgress) - (x - holder.itemView.getLeft()) + dp(TAB_PADDING_WIDTH / 2f);
                    }
                    indicatorWidth = lerp(prevW, newW, animatingIndicatorProgress);
                    counterVisible = lerp(prevH, newH, animatingIndicatorProgress);
                }
            }
        } else {
            RecyclerListView.ViewHolder holder = listView.findViewHolderForAdapterPosition(currentPosition);
            if (holder != null) {
                final TabView tabView = (TabView) holder.itemView;
                final float indicatorWidthC = tabView.animateTabWidth ?
                        lerp(tabView.animateFromTabWidth, tabView.tabWidth, tabView.changeProgress):
                        tabView.tabWidth;

                indicatorWidth = Math.max(dp(16), indicatorWidthC);

                float viewWidth = tabView.animateTabWidth ?
                        lerp(usesOriGramFolderGeometry() ? tabView.animateFromWidth
                                : tabView.animateFromTabWidth + dp(20), tabView.getMeasuredWidth(), tabView.changeProgress):
                        tabView.getMeasuredWidth();
                indicatorX = (int) (tabView.getX() + (viewWidth - indicatorWidth) / 2);

                counterVisible = tabView.tabCounterVisible;
                if (compactActive) compactSelectorPadding = tabView.currentTab.compactPadding / 2f;
            }
        }
        if (indicatorWidth != 0) {
            canvas.save();
            canvas.translate(listView.getTranslationX(), 0);
            canvas.scale(listView.getScaleX(), 1f, listView.getPivotX() + listView.getX(), listView.getPivotY());

            final float padding = compactActive ? compactSelectorPadding : dp(TAB_INTERNAL_PADDING) + additionalTabWidth / 2f;

            final int y = listView.getTop() + listView.getMeasuredHeight() / 2 - dp(14);
            drawFolderSelection(canvas, (int) (indicatorX - padding), y, (int) (indicatorX + indicatorWidth + padding), y + dp(28));
            canvas.restore();
        }
    }

    private final Path clipPath = new Path();

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clipPath.rewind();
        clipPath.addRoundRect(dp(9), dp(9), w - dp(9), h - dp(9),
            dp(16), dp(16), Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        canvas.save();
        canvas.clipPath(clipPath);
        super.dispatchDraw(canvas);
        if (unreadOnlyBannerProgress > 0 && unreadOnlyBanner != null) {
            final int wasAlpha = Theme.dividerPaint.getAlpha();
            Theme.dividerPaint.setAlpha((int) (wasAlpha * unreadOnlyBannerProgress));
            final float y = unreadOnlyBanner.getTop();
            canvas.drawLine(dp(9), y, getMeasuredWidth() - dp(9), y, Theme.dividerPaint);
            Theme.dividerPaint.setAlpha(wasAlpha);
        }
        canvas.restore();
    }

    public void updateColors() {
        if (blurredBackgroundDrawable != null) {
            blurredBackgroundDrawable.updateColors();
        }
        if (unreadOnlyBanner != null) {
            unreadOnlyBanner.updateColors();
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!tabs.isEmpty()) {
            final int width = MeasureSpec.getSize(widthMeasureSpec) - listViewPaddingH * 2;
            if (usesOriGramFolderGeometry() || compactActive
                    || oriGramFolderPresentationEnabled && isEditing
                    && (oriGramMode != OriGramFolderLayout.TEXT || oriGramCompact)) {
                measureOriGramTabs(width);
            } else {
                measureNativeTabs(width);
            }
        } else {
            compactActive = false;
        }
        int availableWidth = Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - listViewPaddingH * 2);
        int occupiedWidth = 0;
        for (int i = 0; i < tabs.size(); i++) {
            occupiedWidth += positionToWidth.get(i) + horizontalTabPadding(tabs.get(i));
        }
        boolean fits = oriGramFolderPresentationEnabled && !isEditing && !tabs.isEmpty() && occupiedWidth <= availableWidth;
        if (fixedFolderStrip != fits) {
            clearFixedFolderTouch();
            fixedFolderStrip = fits;
            listView.stopScroll();
            listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
            scrollingToChild = -1;
            if (fits) layoutManager.scrollToPositionWithOffset(0, 0);
        }
        final int rowHeight = dp(getFolderBarHeightDp());
        listView.getLayoutParams().height = rowHeight;
        if (unreadOnlyBanner != null) ((FrameLayout.LayoutParams) unreadOnlyBanner.getLayoutParams()).topMargin = rowHeight;
        final int height = getPaddingTop() + rowHeight + getPaddingBottom() + (int) getUnreadOnlyBannerHeight();
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    private void measureNativeTabs(int width) {
        Tab firstTab = findDefaultTab();
        if (firstTab != null) {
            firstTab.setTitle(LocaleController.getString(R.string.FilterAllChats), null, false);
            int tabWidth = firstTab.getWidth(false);
            firstTab.setTitle(allTabsWidth > width ? LocaleController.getString(R.string.FilterAllChatsShort) : LocaleController.getString(R.string.FilterAllChats), null, false);
            int trueTabsWidth = allTabsWidth - tabWidth;
            trueTabsWidth += firstTab.getWidth(false);
            int prevWidth = additionalTabWidth;
            additionalTabWidth = trueTabsWidth < width ? (width - trueTabsWidth) / tabs.size() : 0;
            if (prevWidth != additionalTabWidth) {
                ignoreLayout = true;
                RecyclerView.ItemAnimator animator = listView.getItemAnimator();
                listView.setItemAnimator(null);
                adapter.notifyDataSetChanged();
                listView.setItemAnimator(animator);
                ignoreLayout = false;
            }
            updateTabsWidths();
            invalidated = false;
        } else {
            // Tabs without an "All Chats" tab still need their positions for the swipe indicator.
            if (additionalTabWidth != extraTabWidth) {
                additionalTabWidth = extraTabWidth;
                ignoreLayout = true;
                RecyclerView.ItemAnimator animator = listView.getItemAnimator();
                listView.setItemAnimator(null);
                adapter.notifyDataSetChanged();
                listView.setItemAnimator(animator);
                ignoreLayout = false;
            }
            updateTabsWidths();
        }
    }

    private Tab findDefaultTab() {
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).isDefault) {
                return tabs.get(i);
            }
        }
        return null;
    }

    @Override
    public void requestLayout() {
        if (ignoreLayout) {
            return;
        }
        super.requestLayout();
    }

    private void scrollToChild(int position) {
        if (compactActive || fixedFolderStrip || tabs.isEmpty() || scrollingToChild == position || position < 0 || position >= tabs.size()) {
            return;
        }
        scrollingToChild = position;
        listView.smoothScrollToPosition(position);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);

        if (prevLayoutWidth != r - l) {
            prevLayoutWidth = r - l;
            scrollingToChild = -1;
            if (animatingIndicator) {
                AndroidUtilities.cancelRunOnUIThread(animationRunnable);
                animatingIndicator = false;
                setEnabled(true);
                if (delegate != null) {
                    delegate.onPageScrolled(1.0f);
                }
                post(this::runPendingFolderSelection);
            }
        }
    }

    public void selectTabWithId(int id, float progress) {
        int position = idToPosition.get(id, -1);
        if (position < 0) {
            return;
        }
        if (progress < 0) {
            progress = 0;
        } else if (progress > 1.0f) {
            progress = 1.0f;
        }

        if (progress > 0) {
            manualScrollingToPosition = position;
            manualScrollingToId = id;
        } else {
            manualScrollingToPosition = -1;
            manualScrollingToId = -1;
        }
        animatingIndicatorProgress = progress;
        listView.invalidateViews();
        listView.invalidate();
        invalidate();
        scrollToChild(position);

        if (progress >= 1.0f) {
            manualScrollingToPosition = -1;
            manualScrollingToId = -1;
            currentPosition = position;
            selectedTabId = id;
        }
    }

    private int getChildWidth(TextView child) {
        Layout layout = child.getLayout();
        if (layout != null) {
            int w = (int) Math.ceil(layout.getLineWidth(0)) + dp(2);
            if (child.getCompoundDrawables()[2] != null) {
                w += child.getCompoundDrawables()[2].getIntrinsicWidth() + dp(6);
            }
            return w;
        } else {
            return child.getMeasuredWidth();
        }
    }

    public void onPageScrolled(int position, int first) {
        if (currentPosition == position) {
            return;
        }
        currentPosition = position;
        if (position >= tabs.size()) {
            return;
        }
        if (first == position && position > 1) {
            scrollToChild(position - 1);
        } else {
            scrollToChild(position);
        }
        listView.invalidate();
        invalidate();
    }

    public boolean isEditing() {
        return isEditing;
    }

    public void setIsEditing(boolean value) {
        boolean presentationChanges = isEditing != value && oriGramFolderPresentationEnabled
                && (oriGramMode != OriGramFolderLayout.TEXT || oriGramCompact);
        isEditing = value;
        if (value) clearFixedFolderTouch();
        if (presentationChanges) invalidateOriGramFolderPresentation();
        editingForwardAnimation = true;
        listView.invalidateViews();
        listView.invalidate();
        adapter.notifyDataSetChanged();
        invalidate();
        if (!isEditing && orderChanged) {
            MessagesStorage.getInstance(UserConfig.selectedAccount).saveDialogFiltersOrder();
            TLMethod_messages_updateDialogFiltersOrder req = new TLMethod_messages_updateDialogFiltersOrder();
            ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(UserConfig.selectedAccount).getDialogFilters();
            for (int a = 0, N = filters.size(); a < N; a++) {
                MessagesController.DialogFilter filter = filters.get(a);
                if (filter.isDefault()) {
                    req.order.add(0);
                } else {
                    req.order.add(filter.id);
                }
            }
            MessagesController.getInstance(UserConfig.selectedAccount).lockFiltersInternal();
            ConnectionsManager.getInstance(UserConfig.selectedAccount).sendRequest(req, (response, error) -> {
            });
            orderChanged = false;
        }
    }

    public void checkTabsCounter() {
        boolean changed = false;
        for (int a = 0, N = tabs.size(); a < N; a++) {
            Tab tab = tabs.get(a);
            if ((tab.counter == displayedCounter(tab.id) && tab.unmutedCounter == delegate.getUnmutedTabCounter(tab.id)) || displayedCounter(tab.id) < 0) {
                continue;
            }
            changed = true;
            int oldWidth = positionToWidth.get(a);
            int width = tab.getWidth(true);
            if (oldWidth != width || invalidated) {
                invalidated = true;
                requestLayout();
                allTabsWidth = 0;
                final FilterTabsView.Tab defaultTab = findDefaultTab();
                if (defaultTab != null) {
                    defaultTab.setTitle(LocaleController.getString(R.string.FilterAllChats), null, false);
                }
                for (int b = 0; b < N; b++) {
                    allTabsWidth += tabs.get(b).getWidth(true) + dp(regularTabPaddingDp());
                }
                break;
            }
        }
        if (changed) {
            listView.invalidateViews();
            listView.setItemAnimator(itemAnimator);
            adapter.notifyDataSetChanged();
        }
    }

    public void notifyTabCounterChanged(int id) {
        int position = idToPosition.get(id, -1);
        if (position < 0 || position >= tabs.size()) {
            return;
        }
        Tab tab = tabs.get(position);
        if ((tab.counter == displayedCounter(tab.id) && tab.unmutedCounter == delegate.getUnmutedTabCounter(tab.id)) || displayedCounter(tab.id) < 0) {
            return;
        }
        listView.invalidateViews();
        int oldWidth = positionToWidth.get(position);
        int width = tab.getWidth(true);
        if (oldWidth != width || invalidated) {
            invalidated = true;
            requestLayout();
            listView.setItemAnimator(itemAnimator);
            if (adapter != null) {
                adapter.notifyDataSetChanged();
            }
            allTabsWidth = 0;
            final FilterTabsView.Tab defaultTab = findDefaultTab();
            if (defaultTab != null) {
                defaultTab.setTitle(LocaleController.getString(R.string.FilterAllChats), null, false);
            }
            for (int b = 0, N = tabs.size(); b < N; b++) {
                allTabsWidth += tabs.get(b).getWidth(true) + dp(regularTabPaddingDp());
            }
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private final Context mContext;

        public ListAdapter(Context context) {
            mContext = context;
        }

        @Override
        public int getItemCount() {
            return tabs.size();
        }

        @Override
        public long getItemId(int position) {
            return positionToStableId.get(position);
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return true;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new RecyclerListView.Holder(new TabView(mContext));
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            TabView tabView = (TabView) holder.itemView;
            int oldId = tabView.currentTab != null ? tabView.getId() : -1;
            tabView.setTab(tabs.get(position), position);
            if (oldId != tabView.getId()) {
                tabView.progressToLocked = tabView.currentTab.isLocked ? 1f : 0;
            }
        }

        @Override
        public int getItemViewType(int i) {
            return 0;
        }

        public void swapElements(int fromIndex, int toIndex) {
            int idx1 = fromIndex;
            int idx2 = toIndex;
            int count = tabs.size();
            if (idx1 < 0 || idx2 < 0 || idx1 >= count || idx2 >= count) {
                return;
            }
            ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(UserConfig.selectedAccount).getDialogFilters();
            // Visible positions can differ from controller indices when All Chats is hidden.
            idx1 = tabs.get(fromIndex).id;
            idx2 = tabs.get(toIndex).id;
            if (idx1 < 0 || idx2 < 0 || idx1 >= filters.size() || idx2 >= filters.size()) return;
            MessagesController.DialogFilter filter1 = filters.get(idx1);
            MessagesController.DialogFilter filter2 = filters.get(idx2);
            int temp = filter1.order;
            filter1.order = filter2.order;
            filter2.order = temp;
            filters.set(idx1, filter2);
            filters.set(idx2, filter1);

            Tab tab1 = tabs.get(fromIndex);
            Tab tab2 = tabs.get(toIndex);
            temp = tab1.id;
            tab1.id = tab2.id;
            tab2.id = temp;

            int fromStableId = positionToStableId.get(fromIndex);
            int toStableId = positionToStableId.get(toIndex);

            positionToStableId.put(fromIndex, toStableId);
            positionToStableId.put(toIndex, fromStableId);

            delegate.onPageReorder(tab2.id, tab1.id);

            if (currentPosition == fromIndex) {
                currentPosition = toIndex;
                selectedTabId = tab1.id;
            } else if (currentPosition == toIndex) {
                currentPosition = fromIndex;
                selectedTabId = tab2.id;
            }

            if (previousPosition == fromIndex) {
                previousPosition = toIndex;
                previousId = tab1.id;
            } else if (previousPosition == toIndex) {
                previousPosition = fromIndex;
                previousId = tab2.id;
            }

            tabs.set(fromIndex, tab2);
            tabs.set(toIndex, tab1);

            updateTabsWidths();

            orderChanged = true;
            listView.setItemAnimator(itemAnimator);
            notifyItemMoved(fromIndex, toIndex);
        }

        public void moveElementToStart(int theIndex) {
            int count = tabs.size();
            if (theIndex < 0 || theIndex >= count) {
                return;
            }
            ArrayList<MessagesController.DialogFilter> filters = MessagesController.getInstance(UserConfig.selectedAccount).getDialogFilters();
            int temp = positionToStableId.get(theIndex),
                temp2 = tabs.get(theIndex).id;
            for (int i = theIndex - 1; i >= 0; --i) {
//                notifyItemMoved(i, i + 1);
                positionToStableId.put(i + 1, positionToStableId.get(i));
            }
            MessagesController.DialogFilter filter = filters.remove(theIndex);
            filter.order = 0;
            filters.add(0, filter);
            positionToStableId.put(0, temp);
            tabs.add(0, tabs.remove(theIndex));
            tabs.get(0).id = temp2;
            for (int i = 0; i <= theIndex; ++i) {
                tabs.get(i).id = i;
                filters.get(i).order = i;
            }
            for (int i = 0; i <= theIndex; ++i) {
                if (currentPosition == i) {
                    currentPosition = selectedTabId = i == theIndex ? 0 : i + 1;
                }
                if (previousPosition == i) {
                    previousPosition = previousId = i == theIndex ? 0 : i + 1;
                }
            }
            notifyItemMoved(theIndex, 0);

            delegate.onPageReorder(tabs.get(theIndex).id, temp2);

            updateTabsWidths();

            orderChanged = true;
            listView.setItemAnimator(itemAnimator);
        }
    }

    public class TouchHelperCallback extends ItemTouchHelper.Callback {
        private final OriGramReorderFollow reorderFollow = new OriGramReorderFollow();

        @Override
        public void onChildDraw(Canvas canvas, RecyclerView recycler, RecyclerView.ViewHolder holder,
                float dx, float dy, int state, boolean active) {
            super.onChildDraw(canvas, recycler, holder, dx, dy, state, active);
            reorderFollow.draw(recycler, holder, dx, dy, state, active);
        }

        @Override
        public boolean isLongPressDragEnabled() {
            return isEditing;
        }

        @Override
        public int getMovementFlags(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            if (MessagesController.getInstance(UserConfig.selectedAccount).premiumFeaturesBlocked() && (!isEditing || (viewHolder.getAdapterPosition() == 0 && tabs.get(0).isDefault && !UserConfig.getInstance(UserConfig.selectedAccount).isPremium()))) {
                return makeMovementFlags(0, 0);
            }
            return makeMovementFlags(ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0);
        }

        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder source, @NonNull RecyclerView.ViewHolder target) {
            if (MessagesController.getInstance(UserConfig.selectedAccount).premiumFeaturesBlocked() && ((source.getAdapterPosition() == 0 || target.getAdapterPosition() == 0) && !tabs.isEmpty() && tabs.get(0).isDefault && !UserConfig.getInstance(UserConfig.selectedAccount).isPremium())) {
                return false;
            }
            adapter.swapElements(source.getAdapterPosition(), target.getAdapterPosition());
            return true;
        }

        private final Runnable resetDefaultPosition = () ->  {
            if (UserConfig.getInstance(UserConfig.selectedAccount).isPremium()) {
                return;
            }
            for (int i = 0; i < tabs.size(); ++i) {
                if (tabs.get(i).isDefault && i != 0) {
                    adapter.moveElementToStart(i);
                    listView.scrollToPosition(0);
                    onDefaultTabMoved();
                    break;
                }
            }
        };

        @Override
        public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
            if (actionState != ItemTouchHelper.ACTION_STATE_IDLE) {
                listView.cancelClickRunnables(false);
                viewHolder.itemView.setPressed(true);
                ThemeBind.backgroundColor(viewHolder.itemView, backgroundColorKey, resourcesProvider);
            } else {
                AndroidUtilities.cancelRunOnUIThread(resetDefaultPosition);
                AndroidUtilities.runOnUIThread(resetDefaultPosition, 320);
            }
            super.onSelectedChanged(viewHolder, actionState);
            if (viewHolder != null) {
                viewHolder.itemView.setTag(R.id.dragging, actionState == ItemTouchHelper.ACTION_STATE_DRAG ? true : null);
            }
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {

        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
            reorderFollow.clear(viewHolder);
            super.clearView(recyclerView, viewHolder);
            viewHolder.itemView.setPressed(false);
            viewHolder.itemView.setBackground(null);
            viewHolder.itemView.setTag(R.id.dragging, null);
        }
    }

    public RecyclerListView getListView() {
        return listView;
    }

    public boolean currentTabIsDefault() {
        Tab defaultTab = findDefaultTab();
        if (defaultTab == null) {
            return false;
        }
        return defaultTab.id == selectedTabId;
    }

    public int getDefaultTabId() {
        Tab defaultTab = findDefaultTab();
        if (defaultTab == null) {
            return -1;
        }
        return defaultTab.id;
    }

    public boolean isEmpty() {
        return tabs.isEmpty();
    }

    public boolean isFirstTabSelected() {
        if (tabs.isEmpty()) {
            return true;
        }
        return selectedTabId == tabs.get(0).id;
    }

    public boolean isLocked(int id) {
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).id == id) {
                return tabs.get(i).isLocked;
            }
        }
        return false;
    }

    public void shakeLock(int id) {
        for (int i = 0; i < listView.getChildCount(); i++) {
            if (listView.getChildAt(i) instanceof TabView) {
                TabView tabView = (TabView) listView.getChildAt(i);
                if (tabView.currentTab.id == id) {
                    tabView.shakeLockIcon(1, 0);
                    try {
                        tabView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    } catch (Exception ignore) {}
                    break;
                }
            }
        }
    }

    protected void onDefaultTabMoved() {

    }

}
